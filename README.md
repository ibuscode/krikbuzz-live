# Krikbuzz Live

A real-time cricket match centre. Fans get a live scoreboard, a ball-by-ball feed with AI commentary, over-by-over predictions with a leaderboard, fan chat, and an "Ask the match" assistant that answers only from stored match data.

A built-in simulator keeps a demo match (`id = demo`) live around the clock, so the app always has something happening.

- **Live app:** `https://krikbuzz-live-production-073778b3.up.railway.app/match/demo`
- **API base:** `https://krikbuzz-live-production-073778b3.up.railway.app/match/demo/api`
- **WebSocket:** `wss://<your-railway-host>/ws?matchId=demo&since=0`
- **Demo accounts:**

  | Role | Email | Password |
  |---|---|---|
  | Admin | `admin@krikbuzz.com` | `Admin@12345` |
  | Fan | sign up in the app | your choice |

---

## Table of contents

1. [Features](#1-features)
2. [Architecture](#2-architecture)
3. [Tech stack](#3-tech-stack)
4. [Run locally](#4-run-locally)
5. [Configuration](#5-configuration)
6. [API reference](#6-api-reference)
7. [WebSocket protocol](#7-websocket-protocol)
8. [Design decisions](#8-design-decisions)
9. [Testing](#9-testing)
10. [Scaling and limitations](#10-scaling-and-limitations)
11. [Project structure](#11-project-structure)

---

## 1. Features

| Requirement | Status | Summary |
|---|---|---|
| M1 Auth and roles | Done | Signup and login, JWT bearer tokens, `FAN` and `ADMIN` roles enforced on the server |
| M2 Live feed | Done | Every delivery stored with a per-match sequence number. Scoreboard shows runs, wickets, overs (legal balls only) and run rate |
| M3 Realtime | Done | WebSocket fan-out to all fans of a match. Reconnecting clients send their last `seq` and receive every missed ball in order before live ones |
| M4 Predictions | Done | One prediction per fan per over, locked when the over starts, scored after the over (10 points exact, 3 adjacent), live leaderboard |
| M5 Fan chat | Done | Realtime chat, rate limit of 5 messages per 10 seconds, AI moderation returning HTTP 422 on abuse, last 50 messages loaded on connect |
| M6 AI | Done | One commentary line per ball (never blocks the feed). "Ask the match" answers from stored data and refuses what it cannot answer |
| M7 Product quality | Done | Responsive mobile-first React UI with loading, empty and error states, keyboard and screen-reader basics |
| Simulator | Done | Always-live match `demo`, a ball every 2.5 seconds, loops forever across alternating innings |

---

## 2. Architecture

```mermaid
flowchart TD
    Client["React client (mobile-first)"]
    subgraph Backend["Spring Boot backend"]
        REST["REST API<br/>auth, matches, predictions, chat, ask"]
        WS["WebSocket hub<br/>fan-out and replay"]
        SVC["Domain services<br/>scoreboard, predictions, rate limit"]
        SIM["Ball simulator"]
        AI["AI service<br/>commentary, moderation, ask"]
    end
    DB[("PostgreSQL 16")]
    LLM["Groq LLM API"]

    Client -- "REST + JWT" --> REST
    Client <-- "WebSocket" --> WS
    REST --> SVC
    SIM --> SVC
    SVC <--> DB
    SVC -- "after commit" --> WS
    SVC -- "async" --> AI
    AI --> LLM
    AI -- "commentary" --> WS
```

### The life of one ball

1. The simulator (or the admin `simulate` endpoint) asks `BallService` to append a delivery.
2. In one transaction the match row is locked (`SELECT ... FOR UPDATE`), `seq = last_seq + 1` is assigned, and the ball is inserted.
3. After the transaction **commits**, a `BallSaved` event fires (`@TransactionalEventListener(phase = AFTER_COMMIT)`).
4. The WebSocket hub serializes the ball once and sends `{"type":"ball", "seq": N, ...}` to every fan watching that match using virtual threads.
5. If the ball completes an over (`legal && ballNo == 6`), predictions for that over are scored in a `REQUIRES_NEW` transaction and a `leaderboard` update is broadcast.
6. In parallel, an asynchronous job on a bounded executor (queue capacity `200`) asks the LLM for one commentary line using only that ball's data. The line is saved on the ball row and broadcast as a `commentary` message. If the LLM is slow, unconfigured, or down, a template line is used, so the feed is never delayed.

---

## 3. Tech stack

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite 6, React Router 7, Recharts, native browser WebSocket |
| Backend | Java 21, Spring Boot 4.0.11, Spring Web MVC, Spring WebSocket, Spring Security |
| Auth | JWT (`jjwt` 0.13.0), BCrypt password hashing |
| Database | PostgreSQL 16, Spring Data JPA (Hibernate 7), Flyway migrations |
| AI | Groq (`llama-3.1-8b-instant`) over OpenAI-compatible HTTP using Spring `RestClient` |
| Tests | JUnit 5, Mockito, Spring MockMvc (`@WebMvcTest`) |
| Packaging | Maven (wrapper included), multi-stage Docker (Node 20 + Maven/JDK 21 + Alpine JRE 21), Railway |

---

## 4. Run locally

### Prerequisites

- JDK 21
- Docker Desktop (for PostgreSQL) or a local PostgreSQL 16
- Node.js 20 or newer (for the frontend and load-test script)

### Steps

```bash
# 1. Start PostgreSQL
docker compose up -d

# 2. Configure environment (see section 5)
cp .env.example .env        # then edit the values

# 3. Start the backend  (http://localhost:8080)
./mvnw spring-boot:run      # on Windows: mvnw.cmd spring-boot:run

# 4. Start the frontend  (http://localhost:5173)
cd frontend
npm install
npm run dev
```

Flyway creates all tables and seeds the `demo` match (`Chennai Kings` vs `Mumbai Strikers`) on first start. The admin user is created from `ADMIN_EMAIL` and `ADMIN_PASSWORD` if it does not exist. The simulator starts automatically and the first ball appears within a few seconds.

Quick check:

```bash
curl http://localhost:8080/api/health
# {"status":"ok"}
```

> On Windows PowerShell use `curl.exe`, not `curl`.

---

## 5. Configuration

All settings live in `src/main/resources/application.properties` and can be overridden with environment variables (`.env` is loaded automatically via `spring.config.import=optional:file:.env[.properties]`).

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | HTTP server port (injected automatically by Railway) |
| `DB_URL` | `jdbc:postgresql://${PGHOST:localhost}:${PGPORT:5432}/${PGDATABASE:krikbuzz}` | Full JDBC URL override |
| `DB_USERNAME` | `${PGUSER:postgres}` | Database user |
| `DB_PASSWORD` | `${PGPASSWORD:<local-default>}` | Database password |
| `PGHOST` / `PGPORT` / `PGDATABASE` / `PGUSER` / `PGPASSWORD` | local defaults | Standard Railway PostgreSQL variables (used automatically if `DB_*` are unset) |
| `DB_POOL_SIZE` | `10` | Maximum HikariCP connection pool size |
| `JWT_SECRET` | dev placeholder | HMAC signing key (at least 32 characters in production) |
| `JWT_EXPIRY_MINUTES` | `1440` | Token lifetime in minutes (24 hours) |
| `ADMIN_EMAIL` | `admin@krikbuzz.com` | Seeded admin account email |
| `ADMIN_PASSWORD` | dev placeholder | Seeded admin account password (change in production) |
| `LLM_API_KEY` | empty | Groq API key. If empty, commentary falls back to templates, moderation uses the local blocklist, and Ask uses deterministic DB queries only |
| `LLM_BASE_URL` | `https://api.groq.com/openai/v1` | OpenAI-compatible chat completions base URL |
| `LLM_MODEL` | `llama-3.1-8b-instant` | LLM model name |
| `LLM_TIMEOUT_MS` | `4000` | HTTP timeout for LLM calls (capped at 3000 ms for moderation) |
| `SIMULATOR_ENABLED` | `true` | Turn the scheduled ball simulator on or off |
| `SIMULATOR_INTERVAL_MS` | `2500` | Delay between simulated deliveries in ms |
| `SIMULATOR_OVERS_PER_INNINGS` | `5` | Length of each simulated innings before rotating teams |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated allowed origins (only needed when hosting frontend separately) |

Never commit real secrets. `.env` is listed in both `.gitignore` and `.dockerignore`, and `.env.example` documents all keys.

### Deploy to Railway

The repo ships with a single-service Railway setup (`Dockerfile`, `.dockerignore`, and `railway.toml`) that builds both the React frontend and the Spring Boot backend into one image and serves them on the same origin with automatic `wss://` WebSockets:

1. Push the repository to GitHub (verify `.env` is not committed).
2. In Railway, create a project → **+ Create** → **Database** → **Add PostgreSQL**.
3. Add a service from your GitHub repo.
4. Set Variables on the app service:
   - `PGHOST=${{Postgres.PGHOST}}`
   - `PGPORT=${{Postgres.PGPORT}}`
   - `PGDATABASE=${{Postgres.PGDATABASE}}`
   - `PGUSER=${{Postgres.PGUSER}}`
   - `PGPASSWORD=${{Postgres.PGPASSWORD}}`
   - `JWT_SECRET=<random 32+ char string>`
   - `ADMIN_EMAIL=<your admin email>`
   - `ADMIN_PASSWORD=<strong password>`
   - `LLM_API_KEY=<your Groq API key>`
5. Under **Settings → Networking**, click **Generate Domain**. Railway checks `/api/health` before routing traffic.

---

## 6. API reference

All request and response bodies are JSON. Authenticated endpoints need the header `Authorization: Bearer <token>`.

### Error format

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "human readable explanation",
  "timestamp": "2026-12-26T16:30:00Z"
}
```

| Status | Meaning |
|---|---|
| 400 | Invalid input (bad bucket, blank text, malformed body) |
| 401 | Missing or invalid token |
| 403 | Authenticated but not allowed (for example a fan calling an admin route) |
| 404 | Match not found |
| 409 | Conflict (duplicate email, duplicate prediction, over already started) |
| 422 | Chat message blocked by moderation, or prediction submitted for a non-next over |
| 429 | Chat rate limit exceeded (includes a `Retry-After` header) |

### Endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/health` | none | Returns `{"status":"ok"}` |
| POST | `/api/auth/signup` | none | Create a fan account (`201`) |
| POST | `/api/auth/login` | none | Log in (`200`) |
| GET | `/api/matches` | none | List matches with their current scoreboard |
| GET | `/api/matches/{id}` | none | Get a single match with its current scoreboard |
| GET | `/api/matches/{id}/balls?since={seq}` | none | Every ball after `seq`, ordered |
| POST | `/api/matches/{id}/predictions` | fan / admin | Predict the runs bucket for the next over (`201`) |
| GET | `/api/matches/{id}/leaderboard` | none | Ranked prediction points |
| POST | `/api/matches/{id}/chat` | fan / admin | Send a chat message (`201`) |
| GET | `/api/matches/{id}/chat` | none | Last 50 chat messages (chronological) |
| POST | `/api/matches/{id}/ask` | fan / admin | Ask a question about the match (max 300 chars) |
| POST | `/api/matches/{id}/simulate` | admin | Generate 1–60 balls immediately |

### Auth

```bash
curl -X POST http://localhost:8080/api/auth/signup \
  -H "Content-Type: application/json" \
  -d '{"email":"fan@example.com","password":"Secret123","name":"Asha"}'
```

```json
{
  "token": "eyJhbGciOi...",
  "user": { "id": 2, "email": "fan@example.com", "name": "Asha", "role": "FAN" }
}
```

Signup always creates a `FAN`. The role can never be sent by the client. `login` takes `{email, password}` and returns the same shape. Wrong credentials return `401` with the same message for an unknown email and a wrong password.

### Balls

```bash
curl "http://localhost:8080/api/matches/demo/balls?since=100"
```

```json
{
  "balls": [
    {
      "type": "ball", "matchId": "demo", "seq": 101,
      "innings": 3, "over": 4, "ball": 2,
      "batter": "R. Sharma", "bowler": "D. Chahar",
      "runs": 4, "runsBat": 4, "extraType": "NONE", "extraRuns": 0,
      "legal": true, "wicket": false, "dismissal": null,
      "commentary": "Sharma drives it through cover for four.",
      "score": { "runs": 38, "wickets": 1, "overs": "3.2", "runRate": 11.4 }
    }
  ]
}
```

A missing, negative, or invalid `since` is treated as `0`.

### Predictions

```bash
curl -X POST http://localhost:8080/api/matches/demo/predictions \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"innings": 3, "over": 5, "bucket": "6-10"}'
```

`bucket` must be exactly `0-5`, `6-10` or `11+`. See [Predictions and scoring](#predictions-and-scoring) for the rules.

### Chat

```bash
curl -X POST http://localhost:8080/api/matches/demo/chat \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"text":"What a shot!"}'
```

Blocked message: `422`. Sixth attempt within 10 seconds: `429` with `Retry-After`.

### Ask the match

```bash
curl -X POST http://localhost:8080/api/matches/demo/ask \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"question":"Who is the top scorer?"}'
```

```json
{ "answer": "R. Sharma is the top scorer with 31 runs off 18 balls." }
```

### Simulate (admin)

```bash
curl -X POST http://localhost:8080/api/matches/demo/simulate \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"balls": 6}'
```

No token returns `401`, a fan token returns `403`, an admin token returns `200`.

---

## 7. WebSocket protocol

Connect to:

```text
wss://<your-railway-host>/ws?matchId=demo&since=<lastSeq>
```

(Locally: `ws://localhost:8080/ws?matchId=demo&since=0`.)

- `matchId` is required (missing closes the socket with a policy violation).
- `since` is the highest `seq` the client has already seen. Use `0` on a first visit. The server first sends every ball with a greater `seq`, in order, then continues live.

### Message types

Every message has a `type` field.

| `type` | When | Key fields |
|---|---|---|
| `ball` | A delivery was recorded | `seq` (increasing integer), ball data, `score` snapshot |
| `commentary` | The AI (or fallback) line for a ball is ready | `matchId`, `seq`, `text` |
| `leaderboard` | An over finished and predictions were scored | `matchId`, `innings`, `over`, `entries` |
| `chat` | A fan message passed moderation | `id`, `matchId`, `userId`, `name`, `text`, `createdAt` |
| `ping` | Every 25 seconds (keep-alive) | `type` |

### Client rules

1. Remember the highest `ball` `seq` received.
2. On disconnect, reconnect with exponential backoff and jitter, sending `since=<lastSeq>`.
3. Ignore any `ball` whose `seq` is not greater than the last one processed (de-duplicate).
4. The backlog arrives before live balls, so the feed stays in order.

---

## 8. Design decisions

### Ball sequence numbers

Every ball gets `seq = match.last_seq + 1`, assigned inside the same transaction that locks the match row (`SELECT ... FOR UPDATE`). Sequence numbers are therefore strictly increasing and have no gaps, even if the simulator and the admin endpoint run at the same moment. A `UNIQUE (match_id, seq)` constraint is the final safety net.

### Reconnect and replay

A reconnecting fan gets every missed ball, in order, with no duplicates:

1. The server wraps the socket in `ConcurrentWebSocketSessionDecorator` and **registers it first**, so no live ball can be missed.
2. It reads all balls with `seq > since` from PostgreSQL and sends them in order (with cumulative score snapshots).
3. Live balls that arrived during the replay were buffered under the client lock. The server sorts and drains those with `seq` greater than `lastSent`.
4. The socket switches to live mode.

Broadcast only happens **after the database commit**, so a ball can never appear on screen without being replayable from the database. The REST endpoint `GET /api/matches/{id}/balls?since=` provides the same catch-up without a socket.

### Scoreboard

- **Runs:** off-the-bat runs plus extras (`runs_bat + extra_runs`).
- **Wickets:** count of deliveries where `is_wicket` is true.
- **Overs:** counted from **legal balls only** (wides and no-balls are not legal), formatted as `overs.balls`, for example `4.3` for 27 legal balls.
- **Run rate:** `runs * 6 / legalBalls`, rounded to two decimals, `0.00` before the first legal ball.

### Predictions and scoring

- A fan can predict only the **next over** (the latest ball's over + 1, or over `1` if no balls exist yet in that innings).
- The prediction is **locked as soon as any ball of that over exists**. The check and the insert run under the same match row lock, so a prediction cannot slip in as the over starts.
- **One prediction per fan per over** is enforced by a database unique constraint (`user_id, match_id, innings, over_no`), not only by application code.
- Over numbering is **1-based** everywhere (balls and predictions). Over `1` consists of legal balls `1..6`.
- Over runs include extras (wides, no-balls, byes, and leg-byes).
- **Scoring**, after the sixth legal ball of the over: `10` points for the right bucket, `3` points for an adjacent bucket (`0-5` next to `6-10`, `6-10` next to both, `11+` next to `6-10`), `0` otherwise. A `scored` flag makes scoring idempotent.
- **Leaderboard** ranks by total points descending. Ties are broken **alphabetically by fan name (ascending)** using a single `GROUP BY` query.

### Fan chat

- **Rate limit:** 5 messages per 10 seconds per user, using an in-memory sliding window. Every attempt counts, including rejected ones, so spam cannot probe the filter for free. Over the limit returns `429` with `Retry-After`.
- **Moderation:** a fast local blocklist runs first, then a Groq LLM classifier returns `{"allowed": true|false, "reason": "..."}`. Blocked messages return `422` and are neither stored nor broadcast.
- **If the LLM is unavailable:** **fail open on LLM errors** (only the local blocklist applies). The blocklist always applies and is never skipped.

### AI that does not invent facts

- **Commentary** is generated from a single ball's stored data plus the score snapshot and nothing else. The prompt forbids adding names, numbers or events. It runs asynchronously on a bounded executor (queue `200`) with a 4-second timeout, and a template line is used if the LLM fails or is unconfigured, so every ball gets a line and the live feed is never blocked.
- **Ask the match** never lets the model look anything up:
  1. Common questions (`score`, `top scorer`, `most wickets`, `run rate`, `extras`, `how many wickets`) are answered deterministically from database facts with no LLM call.
  2. Obvious off-topic, forecasting (`who will win`, `predict`), and prompt-injection (`ignore the rules`) prompts are refused immediately.
  3. For other questions the backend builds a compact `MatchFacts` JSON from the database and gives only that to the LLM at temperature `0.0`, with instructions to reply `UNANSWERABLE` if facts cannot answer.
  4. **Every numeric token in the model's answer is normalized and checked against the facts JSON and question** (`FactVerifier`). If any number is missing, the answer is replaced with the fixed refusal: `"I can only answer from this match's recorded data."`.

### Simulator

A scheduled job appends a weighted random delivery every `interval-ms` (dot 35%, one 25%, two 8%, three 2%, four 12%, six 6%, wicket 5%, wide 4%, no-ball 3%). Its state is rebuilt from the last ball in the database on startup, so restarts continue the same match. Innings numbers keep increasing forever with teams alternating, giving an endless match and keeping prediction keys unique. Each innings lasts `overs-per-innings` overs or ten wickets.

### Security

- Passwords are hashed with BCrypt. The JWT secret comes from the environment.
- Roles are checked on the server for every protected route. Signup cannot set a role.
- Missing token returns `401` (via `HttpStatusEntryPoint`), wrong role returns `403`.
- Non-health Actuator endpoints are denied.
- Input is validated, and PostgreSQL enforces uniqueness for email, `(match_id, seq)`, and predictions.

---

## 9. Testing

```bash
# Backend unit, replay, and MockMvc contract tests
./mvnw test

# Include full Spring Boot context test (requires running PostgreSQL)
RUN_DB_TESTS=true ./mvnw test

# Frontend tests
cd frontend && npm test
```

| Type | Covers |
|---|---|
| Unit | `ScoreboardServiceTest` (wides/no-balls, `4.3` overs, zero-ball run rate, `since` parsing), `ScoringServiceTest` (bucket boundaries, scoring table, idempotent scoring), `PredictionServiceTest` (invalid bucket, locked over, next-over enforcement, duplicate constraint), `RateLimiterTest` (5/10s sliding window), `FactVerifierTest` (grounding and decimal normalization), `ModerationServiceTest` (blocklist and fail-open behavior) |
| Contract (MockMvc) | `ApiContractTest`: health, signup (201/409), login (401), matches, `balls?since=`, predictions (401/201/409), leaderboard, chat (429 with `Retry-After` and 422), ask (401/200), simulate (401/403/200) |
| Realtime | `MatchSocketHandlerReplayTest`: reconnect replay delivers missed balls first in order, then buffered live balls, with no duplicates |
| Integration (opt-in) | `KrikbuzzLiveApplicationTests`: full context load against PostgreSQL when `RUN_DB_TESTS=true` |

Load check: `test-ws.js` opens 50 WebSocket clients and verifies every client receives balls with strictly increasing `seq` and zero errors:

```bash
node test-ws.js "wss://<your-railway-host>/ws?matchId=demo&since=0" 50 30000
```

---

## 10. Scaling and limitations

### What breaks first at 100,000 fans

1. **A single WebSocket node.** Open connections use memory, and every ball must be sent 100,000 times. Each ball is serialized once and sent on virtual threads, but one JVM will still run out of capacity. *Fix:* run several instances behind a load balancer and share balls between them with Redis pub/sub, so each instance fans out to its own sockets. Slow clients are dropped by the send buffer limit (`512 KB`).
2. **Reconnect storms.** After a network blip, 100,000 clients ask the database for replay at once. *Fix:* keep the last few hundred balls of the live match in memory or Redis, and use backoff with jitter on the client.
3. **Chat volume.** Chat can be far busier than the ball feed, and moderation costs one LLM call per message. *Fix:* queue and batch chat writes, stronger local filters, cheaper models, caching.
4. **LLM limits.** Commentary is one call per ball, not per fan, so it scales. Moderation and Ask do not. *Fix:* queues, per-user rate limits, caching common questions.
5. **PostgreSQL.** Hot-path fan-out is in memory; writes (balls, chat, predictions) are modest. Add read replicas and partition chat if needed.

### Current limitations

- A single backend instance is deployed. Redis pub/sub multi-instance scaling is designed, not implemented.
- Rate limiting is held in memory, so it is per instance.
- Chat history is limited to the last 50 messages via `GET /api/matches/{id}/chat`.
- AI innings highlight summaries (`summary` WebSocket event) are not implemented.
- Full database integration tests are opt-in (`RUN_DB_TESTS=true`) rather than Testcontainers-based.

---

## 11. Project structure

```text
krikbuzz-live/
├── Dockerfile                  Multi-stage build (React + Spring Boot + JRE 21)
├── .dockerignore
├── railway.toml                Railway build & /api/health check config
├── docker-compose.yml          Local PostgreSQL 16
├── .env.example                Environment variable template
├── pom.xml
├── mvnw / mvnw.cmd
├── test-ws.js                  50-client WebSocket load & ordering test
├── README.md
├── src/
│   ├── main/java/com/krikbuzz/live/
│   │   ├── KrikbuzzLiveApplication.java
│   │   ├── config/             Security, WebSocket, async, CORS, admin seeder
│   │   ├── common/             Error model, exception handler, health, SPA forwarding
│   │   ├── auth/               Signup, login, JWT service and filter, DTOs
│   │   ├── user/               User entity, Role enum, repository
│   │   ├── match/              Match entity, repository, DTO, controller
│   │   ├── ball/               Ball entity, BallService, scoreboard, controller
│   │   ├── simulator/          BallSimulator, state, admin simulate endpoint
│   │   ├── realtime/           WebSocket handler, client session, registry, broadcaster
│   │   ├── prediction/         Predictions, scoring, leaderboard
│   │   ├── chat/               Chat entity, service, sliding-window rate limiter, controller
│   │   └── ai/                 LLM client (Groq), commentary, moderation, facts & Ask
│   ├── main/resources/
│   │   ├── application.properties
│   │   └── db/migration/V1__init.sql
│   └── test/java/com/krikbuzz/live/
│       ├── ApiContractTest.java
│       ├── KrikbuzzLiveApplicationTests.java
│       ├── ai/                 FactVerifierTest, ModerationServiceTest
│       ├── ball/               ScoreboardServiceTest
│       ├── chat/               RateLimiterTest
│       ├── prediction/         PredictionServiceTest, ScoringServiceTest
│       └── realtime/           MatchSocketHandlerReplayTest
└── frontend/                   React 19 + Vite 6 client
```
