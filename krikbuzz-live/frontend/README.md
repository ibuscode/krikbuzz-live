# Krikbuzz Live — Frontend

Mobile-first, accessible React (Vite) client for the Krikbuzz Live Spring Boot backend.

## Features

- **Live Scoreboard & Ball-by-Ball Feed**: Shows runs/wickets, overs, run rate (`toFixed(2)`), connection status (`Live`, `Connecting...`, `Reconnecting...`, `Offline`), last 6 ball chips with text labels, and AI commentary lines attached by `seq`.
- **Resilient WebSocket Replay (`useMatchSocket`)**: Connects to `/ws?matchId={id}&since={lastSeq}` using a single ref-backed socket per match page. Reconnects with exponential backoff + jitter and listens for the browser `online` event. Duplicate/older `seq` values are ignored by the pure `matchReducer`.
- **Authentication**: Signup, login, logout, persistent session restore, automatic logout on `401`, and admin-only Simulate control.
- **Next-Over Predictions & Live Leaderboard**: Large touch-friendly bucket buttons (`0-5`, `6-10`, `11+`), friendly `409`/`400`/`401` errors, and a semantic `<table>` leaderboard highlighting your row with `(you)`.
- **Fan Chat**: Real-time messages (no optimistic duplication — deduped by `id`), `429` countdown from `Retry-After`, `422` moderation notice keeping your draft, smart auto-scroll with a `New messages` button, Enter to send / Shift+Enter for newline, and 500-char counter.
- **Ask the Match**: Suggestion chips, grounded plain-text answers (never HTML), graceful refusals, short history, and optional feature-detected voice input (`SpeechRecognition`) / read aloud (`speechSynthesis`).
- **Offline Snapshot & Wicket Alerts**: Caches the latest score and last ~50 balls to `localStorage` for offline display, and offers optional browser notifications for wickets when the tab is in the background.

## Token Storage Trade-off

Auth tokens are stored in `localStorage` (`kb_auth`) for simplicity in this assignment. Because any script injected into the page can read `localStorage`, a production deployment should use an `httpOnly`, `Secure`, `SameSite` cookie set by the server. Passwords are never stored anywhere on the client.

## Known Scale Improvements (100,000 Fans)

- Lists are already capped in memory (`200` balls, `100` chat messages) with stable keys, and reconnects use jittered backoff to avoid reconnect storms.
- In a very busy chat, batching incoming chat messages every ~250 ms would further reduce re-render cost.

## Development

Ensure the Spring Boot backend is running on `http://localhost:8080`, then:

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/api` and `/ws` to `http://localhost:8080` so development works without CORS issues.

## Tests & Production Build

```bash
npm test
npm run build
npm run preview
```

## Deployment

- **Option A (recommended — single URL)**: Build `frontend/dist`, copy its contents to `src/main/resources/static`, and ensure `SpaController` + `SecurityConfig` permit `/`, `/index.html`, `/assets/**`, `/favicon.svg`, `/matches`, `/login`, `/signup`, and `/match/**`.
- **Option B (separate static host)**: Set `VITE_API_BASE` and `VITE_WS_BASE` at build time (using `https://` and `wss://`) and add the frontend origin to `CORS_ALLOWED_ORIGINS` on the backend.
