# Krikbuzz Live: Architecture

This document explains how Krikbuzz Live is put together, why it is built this way, and what it costs us. For setup and API usage see [README.md](README.md).

## Contents

1. [Goals and constraints](#1-goals-and-constraints)
2. [System diagram](#2-system-diagram)
3. [Components](#3-components)
4. [Key flows](#4-key-flows)
5. [Data model](#5-data-model)
6. [Consistency and concurrency](#6-consistency-and-concurrency)
7. [Security model](#7-security-model)
8. [Trade-offs and decisions](#8-trade-offs-and-decisions)
9. [Failure modes](#9-failure-modes)
10. [Scaling: what breaks first](#10-scaling-what-breaks-first)
11. [Deployment](#11-deployment)
12. [Known limitations and future work](#12-known-limitations-and-future-work)

---

## 1. Goals and constraints

**What the system must do**

| Goal | Consequence for the design |
|---|---|
| Every ball reaches every fan of a match within 1 second | Push over WebSocket. Serialize a ball once and send it to all sockets of that match in parallel |
| A fan who loses the network misses nothing | Every ball has a gap-free `seq`. The server can replay "everything after N" from the database |
| Scoreboard correct to the ball | Scoreboard is computed from stored balls with explicit rules (legal balls only), never from client state |
| Predictions cannot be cheated | Locking, one-per-over and scoring are enforced on the server and by database constraints |
| AI can never block or corrupt the live feed | AI work is asynchronous, time-limited, has a fallback, and its output is verified against stored data |
| A demo match is always live | A built-in simulator generates balls forever for match `demo` |

**Constraints that shaped the choices**

- Small team, fixed time: prefer boring, well-known tools over clever ones.
- One deployable unit on a small always-on host, so the app is a single Spring Boot process plus PostgreSQL.
- A free-tier LLM with request limits, so the live path must not depend on it.

---

## 2. System diagram

```mermaid
flowchart TD
    Client["React client<br/>(mobile-first)"]

    subgraph Backend["Spring Boot backend"]
        REST["REST API<br/>auth, matches, predictions, chat, ask"]
        SIM["Ball simulator"]
        SVC["Domain services<br/>scoreboard, predictions, rate limit"]
        AI["AI service<br/>commentary, moderation, ask"]
        WS["WebSocket hub<br/>fan-out and replay"]
    end

    DB[("PostgreSQL 16")]
    LLM["Groq LLM API"]

    Client -->|"REST + JWT"| REST
    Client <-->|"WebSocket"| WS
    REST --> SVC
    SIM --> SVC
    SVC <--> DB
    SVC -->|"after commit"| WS
    SVC -->|"async"| AI
    AI -->|"commentary"| WS
    AI --> LLM
```

Reading the diagram:

- **Everything that changes state goes through the domain services.** The REST API and the simulator are just two callers of the same code. That is what keeps sequence numbers, scoring and broadcasts consistent.
- **The database is written first, the broadcast comes second** (the "after commit" arrow). The WebSocket hub never sends something that is not already durable.
- **The AI service is off to the side.** It is triggered asynchronously, and its output reaches fans through the hub as a separate message. It reads match facts through the domain services, never directly from user input.

---

## 3. Components

| Component | Responsibility | Notes |
|---|---|---|
| **React client** | Renders scoreboard, feed, predictions, leaderboard, chat, Ask. Holds the last seen `seq` and reconnects with it | Served as static files from the Spring Boot jar |
| **REST API** | Auth, matches, balls (`since=`), predictions, leaderboard, chat, ask, admin simulate | Stateless. JWT bearer auth. Roles `FAN` and `ADMIN` |
| **Domain services** | `BallService` (the only writer of balls), scoreboard maths, prediction rules and scoring, leaderboard, chat rate limiter | All business rules live here, not in controllers |
| **Ball simulator** | Scheduled job that appends a weighted random delivery every few seconds. Rebuilds its state from the last ball on startup | Calls `BallService`, so it is indistinguishable from a real feed |
| **WebSocket hub** | Keeps a registry of sockets per match, replays missed balls on connect, then fans out live messages | Native Spring WebSocket. Each session is wrapped for thread-safe, bounded sends |
| **AI service** | Per-ball commentary, chat moderation, grounded "Ask the match" | One `LlmClient` interface, Groq implementation. Template fallbacks everywhere |
| **PostgreSQL 16** | Source of truth for users, balls, predictions and chat | Schema managed by Flyway migrations |
| **Groq LLM API** | Text generation and classification | Treated as unreliable and rate-limited |

---

## 4. Key flows

### 4.1 Life of one ball

```mermaid
sequenceDiagram
    autonumber
    participant Sim as Simulator
    participant BS as BallService
    participant DB as PostgreSQL
    participant Hub as WebSocket hub
    participant AI as AI service
    participant LLM as Groq
    participant Fans as Connected fans

    Sim->>BS: appendBall(demo, delivery)
    BS->>DB: lock match row, seq = last_seq + 1, INSERT ball
    DB-->>BS: commit
    BS-->>Hub: BallSaved (after commit)
    Hub-->>Fans: {"type":"ball","seq":N,...}
    BS-)AI: generate commentary (async)
    AI->>LLM: ball facts only, short timeout
    alt LLM answers in time
        LLM-->>AI: one line
    else slow or failing
        AI->>AI: template line
    end
    AI->>DB: save commentary on the ball
    AI-->>Hub: commentary for seq N
    Hub-->>Fans: {"type":"commentary","seq":N,...}
    opt ball completes an over
        BS->>DB: score predictions for the over
        BS-->>Hub: leaderboard update
        Hub-->>Fans: {"type":"leaderboard",...}
    end
```

The ball is on every screen before the AI is even asked. Commentary is an enhancement that arrives a moment later.

### 4.2 Reconnect and replay

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant Hub as WebSocket hub
    participant DB as PostgreSQL

    C->>Hub: connect /ws?matchId=demo&since=N
    Hub->>Hub: register socket (buffering live balls)
    Hub->>DB: balls with seq greater than N, ordered
    DB-->>Hub: missed balls
    Hub-->>C: missed balls in order
    Hub-->>C: buffered live balls with seq greater than last sent
    Hub->>Hub: switch socket to live mode
    Hub-->>C: new balls as they happen
```

Why the order matters: registering **before** reading the database closes the gap in which a ball could be saved and broadcast between "read" and "register". Buffering and the `seq > lastSent` check close the opposite gap, duplicates. The client also ignores any `seq` it has already shown, so the protocol is safe even if a rare overlap happens.

### 4.3 Prediction lifecycle

1. The client targets the **next over** (latest ball's over + 1).
2. `POST /predictions` runs in a transaction that locks the match row. It rejects the request if any ball of that over already exists (locked) or the over is not the next one.
3. The unique constraint `(user_id, match_id, innings, over_no)` rejects a second prediction from the same fan (409).
4. When a legal ball completes the over (6th legal ball), the service sums the over's runs (extras included), maps them to a bucket, awards 10 points (exact) or 3 (adjacent bucket), sets `scored = true`, and broadcasts the new leaderboard.

### 4.4 Chat pipeline

`auth` → `rate limit (5 per 10 s, sliding window)` → `validate` → `moderate (blocklist, then LLM)` → `save` → `broadcast`.

- Rate limit rejection: **429** with `Retry-After`.
- Moderation rejection: **422**. The message is neither stored nor broadcast.

### 4.5 Ask the match (grounded answers)

```mermaid
flowchart LR
    Q["Question"] --> F{"Common question?<br/>top scorer, score,<br/>wickets, run rate"}
    F -->|yes| SQL["Plain SQL answer<br/>no LLM"]
    F -->|no| FACTS["Build facts JSON<br/>from the database"]
    FACTS --> LLM["LLM: answer only<br/>from FACTS or UNANSWERABLE"]
    LLM --> V{"Every number in the<br/>answer appears in FACTS?"}
    V -->|yes| A["Return answer"]
    V -->|no| R["Return refusal"]
    SQL --> A
    LLM -->|UNANSWERABLE| R
```

The model is never trusted with facts. It only phrases facts we hand it, and its output is checked before a fan sees it.

---

## 5. Data model

```mermaid
erDiagram
    USERS ||--o{ PREDICTIONS : makes
    USERS ||--o{ CHAT_MESSAGES : sends
    MATCHES ||--o{ BALLS : contains
    MATCHES ||--o{ PREDICTIONS : "has predictions for"
    MATCHES ||--o{ CHAT_MESSAGES : hosts

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar role "FAN or ADMIN"
        timestamptz created_at
    }
    MATCHES {
        varchar id PK "string id, e.g. demo"
        varchar team_a
        varchar team_b
        varchar status
        int last_seq "sequence counter"
        timestamptz created_at
    }
    BALLS {
        bigint id PK
        varchar match_id FK
        int seq "UNIQUE with match_id"
        int innings
        int over_no
        int ball_no "legal balls so far in the over"
        varchar batter
        varchar bowler
        int runs_bat
        varchar extra_type "NONE WIDE NOBALL BYE LEGBYE"
        int extra_runs
        boolean is_legal
        boolean is_wicket
        varchar dismissal
        text commentary
        timestamptz created_at
    }
    PREDICTIONS {
        bigint id PK
        bigint user_id FK
        varchar match_id FK
        int innings
        int over_no
        varchar bucket "0-5, 6-10, 11+"
        int points
        boolean scored
        timestamptz created_at
    }
    CHAT_MESSAGES {
        bigint id PK
        varchar match_id FK
        bigint user_id FK
        varchar text
        timestamptz created_at
    }
```

### Constraints and indexes that carry real weight

| Constraint | Purpose |
|---|---|
| `UNIQUE (match_id, seq)` on `balls` | Guarantees one ball per sequence number. Its index also serves the replay query (`seq > N` ordered) |
| `UNIQUE (user_id, match_id, innings, over_no)` on `predictions` | One prediction per fan per over, enforced by the database even under races |
| `UNIQUE (email)` on `users` | No duplicate accounts |
| `INDEX (match_id, innings, over_no)` on `balls` | Fast per-over sums for prediction scoring |
| `INDEX (match_id, id)` on `chat_messages` | Fast "last N messages" |

### Derived, not stored

- **Scoreboard** (runs, wickets, overs, run rate) is computed from balls: runs are `runs_bat + extra_runs`, overs come from legal balls only, run rate is `runs * 6 / legal_balls`. A snapshot is attached to each ball message so clients do not recompute.
- **Leaderboard** is a `SUM(points) GROUP BY user` over scored predictions.

### Data lifecycle

The demo match produces roughly 35,000 balls a day. A scheduled job keeps the most recent ~2,000 balls of the `demo` match and deletes older ones. Predictions and chat are not affected. Replay and `GET /balls` responses are capped so a stray `since=0` cannot return an unbounded result.

---

## 6. Consistency and concurrency

| Concern | Mechanism |
|---|---|
| Gap-free, strictly increasing `seq` | `SELECT ... FOR UPDATE` on the match row, increment `last_seq` in the same transaction as the ball insert |
| No broadcast of uncommitted data | `@TransactionalEventListener(AFTER_COMMIT)` triggers the hub |
| Prediction racing the first ball of an over | Prediction check and insert run under the same match row lock that ball insertion takes |
| Double scoring of an over | `scored` flag, and scoring is a single transaction |
| Thread-safe socket sends | Each session wrapped in a concurrent decorator with a send time limit and buffer limit, plus a per-client lock for the replay-to-live handoff |
| Slow client stalling everyone | Per-session buffer limit. A client that cannot keep up is disconnected and will replay on reconnect |

There is one writer path for balls, which is a deliberate simplification: correctness arguments only have to be made in one place.

---

## 7. Security model

- **Authentication:** email and password. Passwords hashed with BCrypt. Login returns a signed JWT (subject = user id, claim = role).
- **Authorization on the server:** a filter sets the role from the token. `POST /simulate` requires `ADMIN` (401 without token, 403 for a fan). Signup always creates a `FAN` and ignores any role in the request.
- **Public reads:** health, matches, balls, leaderboard and the WebSocket are readable without login, which matches a "watch first, log in to play" product. Writes (predict, chat, ask) require a token.
- **Input handling:** bean validation on requests, length limits, parameterized queries through JPA.
- **AI safety:** chat text is moderated before storage. LLM prompts never include secrets. Ask answers are verified against stored data, which also neutralises prompt-injection attempts. Client renders answers as plain text, never HTML.
- **Secrets:** JWT secret, admin password and LLM key come from environment variables, never from the repository.
- **Known trade-off:** the token is kept in `localStorage`. It is simple but readable by injected scripts. The production alternative is an httpOnly cookie.

---

## 8. Trade-offs and decisions

| # | Decision | Alternatives considered | Why we chose it | What it costs |
|---|---|---|---|---|
| 1 | **PostgreSQL is the source of truth for balls** and replay reads from it | Keep recent balls only in memory or Redis | Simple, durable, survives restarts, replay is a plain indexed query | Replay load hits the DB. Mitigated by the retention cap, and cacheable later |
| 2 | **`seq` assigned under a row lock** (`last_seq` on `matches`) | Postgres `SEQUENCE`, `MAX(seq)+1`, UUIDs | Sequences can leave gaps on rollback. A locked counter gives gap-free numbers, which the replay contract needs | Writes to one match serialise. Fine for one ball every few seconds |
| 3 | **Broadcast after commit** | Broadcast inside the transaction | Fans never see a ball that is not replayable | Slightly later than the earliest possible moment (milliseconds) |
| 4 | **Native Spring WebSocket** with a small JSON protocol | STOMP over SockJS, Socket.IO, Server-Sent Events | Matches the spec (`/ws?matchId=&since=`), no extra client library, full control over replay | We write the registry and handoff logic ourselves |
| 5 | **In-memory socket registry** (single instance) | Redis pub/sub across instances from day one | Fewer moving parts, one process on a small host | Does not scale past one instance. Redis pub/sub is the designed next step (section 10) |
| 6 | **Simulator inside the backend process** | Separate worker service, external script | One deployable, no coordination, shares `BallService` | Cannot scale independently. Must be disabled when several instances run |
| 7 | **Commentary is asynchronous with a template fallback** | Generate before broadcasting the ball | The live feed never waits on a third party | Commentary may arrive after the ball. Every ball is guaranteed a line |
| 8 | **Ask the match: SQL fast paths, facts JSON, number verification** | Let the LLM query the database, retrieval over raw rows | Numbers can never be invented. Common questions work even if the LLM is down | Less flexible than free-form querying. Some questions are refused |
| 9 | **Moderation: blocklist first, then LLM; fail open on LLM errors** | Fail closed, LLM only, no AI | Obvious abuse is blocked instantly and certainly. Chat stays usable if the LLM is down | A subtle abusive message could pass during an LLM outage |
| 10 | **Rate limiter in memory** (sliding window per user) | Redis-based, token bucket library | No dependency, exact 5 per 10 s | Per instance, and resets on restart |
| 11 | **Stateless JWT in `localStorage`** | Server sessions, httpOnly cookies | Simple for a SPA plus WebSocket, no server session store | Exposed to XSS. Tokens cannot be revoked before they expire |
| 12 | **Flyway migrations with `ddl-auto=validate`** | Hibernate auto-DDL | Reproducible, reviewable schema changes | Every change needs a new migration file |
| 13 | **Single deployment: React served from Spring Boot** | Separate static host for the frontend | One URL, no CORS, one thing to monitor | UI changes need a backend redeploy |
| 14 | **Retention job for demo balls** | Keep everything | Prevents unbounded growth and slow replays during a month-long run | Old balls of the demo match are gone, so historical stats are limited to recent play |
| 15 | **Plain CSS and a small set of libraries on the frontend** | Component framework, heavy state library | Fast load, fewer upgrades to chase, easy accessibility | More hand-written styling |

---

## 9. Failure modes

| Failure | What happens | Why that is acceptable |
|---|---|---|
| LLM down or slow | Commentary uses a template. Ask answers from SQL fast paths or refuses. Moderation falls back to the blocklist | The product stays usable. AI is an enhancement |
| LLM quota exhausted | Same as above | Same |
| Client loses network | Reconnect with backoff and `since=lastSeq`. Missed balls are replayed in order | Core requirement, covered in section 4.2 |
| Backend restarts | Sockets drop and clients reconnect. The simulator rebuilds its state from the last ball and continues | State lives in PostgreSQL, not memory |
| Database unavailable | Writes fail, API returns errors, hub cannot replay. Live fan-out of already committed balls stops with new writes | Single database is a known single point of failure |
| Slow WebSocket client | Its send buffer overflows and it is disconnected | Protects all other fans. The client replays on reconnect |
| Duplicate prediction or race at over start | Database constraint and row lock reject it (409) | Correctness does not depend on timing |
| Abusive chat message | 422, not stored or broadcast | Moderation requirement |

---

## 10. Scaling: what breaks first

At 100,000 simultaneous fans the order of failure is roughly:

1. **One JVM holding every socket.** Memory per connection and the cost of sending each ball 100,000 times. *Fix:* run several instances behind a load balancer. Each instance publishes new balls to Redis pub/sub and every instance fans out to its own sockets (the "scale the hub across 2 instances" extension). Serialize each ball once. Disconnect slow clients.
2. **Reconnect storms.** After a network blip, many clients ask the database for replay at once. *Fix:* keep the last few hundred balls of each live match in memory or Redis. Clients already use jittered backoff.
3. **Chat volume and moderation cost.** Chat can outpace the ball feed, and every message is an LLM call. *Fix:* queue and batch chat writes, stronger local filters, a cheaper model, and per-match sharding of the chat stream.
4. **LLM limits.** Commentary scales (one call per ball, not per fan). Moderation and Ask do not. *Fix:* queues, per-user limits, caching frequent questions.
5. **PostgreSQL.** Hot reads are small and indexed. Add read replicas for leaderboard and history if needed.

The deliberate choice to have one writer path for balls (`BallService`) means this scaling work is mostly about the **delivery** side. The write side does not need to change.

---

## 11. Deployment

```mermaid
flowchart LR
    Dev["GitHub repository"] -->|"deploy on push"| Build["Docker build<br/>React build + Maven package"]
    Build --> App["Spring Boot service<br/>(always on)"]
    App <--> PG[("Managed PostgreSQL")]
    App --> Groq["Groq LLM API"]
    Fans["Browsers and phones"] -->|"HTTPS and WSS"| App
    Mon["Uptime monitor"] -->|"GET /api/health"| App
```

- **Host:** Railway. A paid always-on plan is used because free tiers either sleep (which would stop the simulator) or expire databases.
- **Build:** a multi-stage Dockerfile builds the React app, copies it into the Spring Boot static resources, and packages one jar.
- **Configuration:** environment variables for database connection, `JWT_SECRET`, admin credentials and `LLM_API_KEY`. The port comes from `PORT`.
- **Observability:** `/api/health`, application logs on the host, an external uptime monitor with email alerts.
- **Transport:** HTTPS for the site and API, WSS for the live feed.

---

## 12. Known limitations and future work

- Single backend instance. Redis pub/sub for the hub and a distributed rate limiter are designed but not part of the current deployment.
- Rate limiting and the socket registry live in memory, so they reset on restart.
- Tokens cannot be revoked before they expire, and live in `localStorage`.
- Demo-match history is intentionally short because of the retention job.
- Moderation can miss subtle abuse when the LLM is unavailable.
- Possible additions: AI innings summary with three highlights, a PWA with an offline scorecard, wicket push notifications, voice "Ask the match".
