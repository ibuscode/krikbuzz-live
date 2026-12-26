# Krikbuzz Live — Backend

Spring Boot 4 + Java 21 + PostgreSQL + WebSocket + LLM backend for real-time cricket ball-by-ball commentary, predictions, fan chat, and grounded match Q&A.

## Architecture

```mermaid
flowchart LR
    Sim["BallSimulator / Admin Simulate"] --> BS["BallService (SELECT ... FOR UPDATE)"]
    BS --> PG[("PostgreSQL (Flyway V1)")]
    BS -. "AFTER_COMMIT event" .-> Broadcaster["BallBroadcaster (Virtual Threads)"]
    BS -. "AFTER_COMMIT event" .-> Scorer["ScoringService (REQUIRES_NEW)"]
    BS -. "AFTER_COMMIT event" .-> Comm["CommentaryService (@Async queue=200)"]
    Broadcaster --> WS["WebSocket Hub (/ws?matchId=&since=)"]
    Scorer --> PG
    Scorer --> Broadcaster
    Comm --> LLM["LlmClient (Groq/OpenAI-compat)"]
    Comm --> PG
    Comm --> Broadcaster
    API["REST Controllers + JWT Security"] --> PG
    API --> LLM
```

## Key Design Decisions

- **Over numbering**: **1-based** everywhere (`balls.over_no` and `predictions.over_no`). Over `1` consists of legal balls `1..6`; when a legal ball reaches `ball_no = 6`, the over completes, predictions for that over are scored, and the next delivery starts over `2`. Before any ball exists in an innings, predictions are open for over `1`.
- **Single write path for balls**: Only `BallService.appendBall` inserts deliveries. It locks the `matches` row (`PESSIMISTIC_WRITE`) to guarantee gap-free, strictly increasing `seq` values.
- **Over runs calculation**: Sum of `runs_bat + extra_runs` across all deliveries in the over (wides, no-balls, byes, and leg-byes included).
- **Leaderboard tie-break**: Total points descending, then fan name ascending (alphabetical), computed with a single `GROUP BY` query.
- **Chat moderation failure mode**: Local blocklist runs first (instant, never skipped). If the LLM is unconfigured, times out, or errors, chat **fails open on LLM errors** (never on the local blocklist) so live fan chat remains responsive.
- **Chat rate limit**: In-memory sliding window of **5 attempts per 10 seconds per user**. Every attempt (including rejected ones) is recorded so spam cannot probe the filter for free. Rejected requests return HTTP `429` with a `Retry-After` header.

## Reconnect Replay Algorithm

When a fan opens `WS /ws?matchId=demo&since=N`:
1. Wrap the session in `ConcurrentWebSocketSessionDecorator` and create a `ClientSession` with `lastSent = N` and `replaying = true`.
2. **Register first** in `SessionRegistry` so no ball committed during the database read can be missed.
3. Read all balls with `seq > N` from PostgreSQL in ascending `seq` order (with cumulative score snapshots).
4. Under the client's lock: send the DB backlog in order (`lastSent = ball.seq`), drain any live balls buffered while reading (skipping any `seq <= lastSent`), and flip `replaying = false`.
5. Live broadcasts fire on `@TransactionalEventListener(phase = AFTER_COMMIT)`, serialize JSON once per ball, and fan out concurrently on Java 21 virtual threads.

## AI Guardrails (Anti-Hallucination)

- **Commentary**: Runs asynchronously on a bounded executor (queue capacity `200`) with a 4-second timeout and deterministic template fallback. Receives **only that single ball's facts** plus the score snapshot — never the whole match history.
- **Ask the match**:
  1. Rejects out-of-scope / prediction / prompt-injection questions immediately.
  2. Answers common queries (`score`, `top scorer`, `most wickets`, `run rate`, `extras`) deterministically from DB facts with zero LLM calls.
  3. Sends compact DB-computed `MatchFacts` JSON to the LLM at temperature `0.0` with a strict `UNANSWERABLE` instruction.
  4. Runs `FactVerifier` to verify every numeric token in the LLM's response exists in the facts JSON or question; otherwise returns the fixed refusal (`"I can only answer from this match's recorded data."`).

## How to Run

### 1. Start PostgreSQL
Option A (Docker):
```bash
docker compose up -d
```
Option B (local PostgreSQL): ensure a database named `krikbuzz` exists on `localhost:5432` and set `DB_USERNAME` / `DB_PASSWORD`.

### 2. Environment Variables
Copy `.env.example` to `.env` (or export variables in your shell):
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET` (at least 32 characters)
- `JWT_EXPIRY_MINUTES` (default `1440`)
- `ADMIN_EMAIL` (default `admin@krikbuzz.com`), `ADMIN_PASSWORD` (default `Admin@12345`)
- `SIMULATOR_ENABLED` (default `true`), `SIMULATOR_INTERVAL_MS` (default `2500`), `SIMULATOR_OVERS_PER_INNINGS` (default `5`)
- `LLM_API_KEY` (optional; falls back to templates / deterministic Ask answers when empty)
- `LLM_BASE_URL` (default `https://api.groq.com/openai/v1`), `LLM_MODEL` (default `llama-3.1-8b-instant`), `LLM_TIMEOUT_MS` (default `4000`)
- `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173`)

### 3. Run the App
```bash
mvn spring-boot:run
```
Flyway automatically applies `src/main/resources/db/migration/V1__init.sql` and seeds match `demo`. `AdminSeeder` creates the `ADMIN` account on startup if missing.

### 4. Verify WebSocket Fan-out (50 clients)
```bash
node test-ws.js "ws://localhost:8080/ws?matchId=demo&since=0" 50 30000
```

## API Reference

| Endpoint | Auth | Notes |
|---|---|---|
| `GET /api/health` | none | Returns `{"status":"ok"}` |
| `POST /api/auth/signup` | none | `{email,password,name}` -> `201` `{token,user}`, role forced to `FAN`, `409` on duplicate email |
| `POST /api/auth/login` | none | `{email,password}` -> `200` `{token,user}`, `401` on invalid credentials |
| `GET /api/matches` | none | Lists matches with current scoreboard |
| `GET /api/matches/{id}` | none | Single match with current scoreboard |
| `GET /api/matches/{id}/balls?since=0` | none | `{"balls":[...]}` ordered by `seq > since` |
| `WS /ws?matchId=&since=` | none | Replay then live (`ball`, `commentary`, `chat`, `leaderboard`, `ping`) |
| `POST /api/matches/{id}/predictions` | FAN/ADMIN | `{innings,over,bucket}` (`0-5`, `6-10`, `11+`), locked at over start (`409`), duplicate (`409`), wrong over (`422`) |
| `GET /api/matches/{id}/leaderboard` | none | Ranked `[{rank,userId,name,points}]` |
| `POST /api/matches/{id}/chat` | FAN/ADMIN | `{text}`, `429` rate limit (+ `Retry-After`), `422` moderation |
| `GET /api/matches/{id}/chat` | none | Last 50 chat messages (chronological) |
| `POST /api/matches/{id}/ask` | FAN/ADMIN | `{question}` (max 300 chars) -> `{answer}` |
| `POST /api/matches/{id}/simulate` | ADMIN | `{balls}` (1..60) -> `401` no token, `403` fan, `200` admin |

## Honest Limits (What Breaks First at 100,000 Fans?)

1. **Connections & fan-out on one JVM**: Memory per open socket and sending each ball 100,000 times from one process. *Fix*: horizontal scaling behind a load balancer with Redis pub/sub per match, serializing each event once, and disconnecting slow clients.
2. **Reconnect storms**: A brief network blip causes 100,000 clients to query Postgres simultaneously for replay. *Fix*: cache recent balls in memory/Redis and use randomized backoff + jitter on reconnect.
3. **Postgres writes & chat volume**: Fan chat can easily exceed ball write volume. *Fix*: queue and batch-insert chat messages, shard by match.
4. **LLM cost & rate limits**: Commentary scales O(1) per ball (not per fan), but moderation is per message. *Fix*: stronger local filters, async queues, cheaper models, and response caching.

## Deploy to Railway

The repo includes a multi-stage [Dockerfile](Dockerfile) (builds React frontend + Spring Boot backend into one non-root Alpine JRE image serving both on the same origin, with automatic `wss://` WebSockets), [.dockerignore](.dockerignore) (excludes `.env`, `node_modules`, `target`), and [railway.toml](railway.toml) (healthcheck on `/api/health`).

1. **Push to GitHub** (verify `.env` is NOT committed — it's listed in `.gitignore`).
2. **Create a Railway project** → Add a **PostgreSQL** service → Add a service **from your GitHub repo**.
3. **Set Variables** on the app service:
   - `PGHOST=${{Postgres.PGHOST}}`
   - `PGPORT=${{Postgres.PGPORT}}`
   - `PGDATABASE=${{Postgres.PGDATABASE}}`
   - `PGUSER=${{Postgres.PGUSER}}`
   - `PGPASSWORD=${{Postgres.PGPASSWORD}}`
   - `JWT_SECRET=<random 32+ char string>`
   - `ADMIN_EMAIL=<your admin email>`
   - `ADMIN_PASSWORD=<strong password>`
   - `LLM_API_KEY=<your Groq API key>`
   - *(Optional)* `CORS_ALLOWED_ORIGINS=https://your-frontend.vercel.app` if hosting the frontend separately.
4. **Generate a public domain** in Railway → Settings → Networking → Generate Domain.
5. **Verify**:
   - `https://<your-domain>/api/health` returns `{"status":"ok"}`
   - `https://<your-domain>/` loads the live React app
   - `node test-ws.js "wss://<your-domain>/ws?matchId=demo&since=0" 50 30000`

## Tests

```bash
mvn test
```
Note: `KrikbuzzLiveApplicationTests` requires a running PostgreSQL instance matching `application.properties`.
