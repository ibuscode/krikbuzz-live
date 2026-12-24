export const MAX_BALLS = 200;
export const MAX_CHAT = 100;

export const initialMatch = {
  match: null,
  balls: [],
  score: null,
  commentary: {},
  leaderboard: [],
  chat: [],
  loaded: false,
  leaderboardLoaded: false,
  chatLoaded: false,
};

export function matchReducer(state, action) {
  switch (action.type) {
    case "snapshot": {
      const sorted = [...(action.balls ?? [])].sort((a, b) => a.seq - b.seq);
      const deduped = [];
      for (const b of sorted) {
        const prev = deduped.at(-1);
        if (!prev || b.seq > prev.seq) {
          deduped.push(b);
        }
      }
      const balls = deduped.slice(-MAX_BALLS);
      const score = balls.at(-1)?.score ?? action.match?.score ?? state.score;
      return {
        ...state,
        match: action.match ?? state.match,
        balls,
        score,
        loaded: true,
      };
    }

    case "leaderboard_snapshot": {
      return {
        ...state,
        leaderboard: Array.isArray(action.entries) ? action.entries : [],
        leaderboardLoaded: true,
      };
    }

    case "chat_snapshot": {
      const seen = new Set();
      const chat = [];
      for (const c of action.messages ?? []) {
        if (!seen.has(c.id)) {
          seen.add(c.id);
          chat.push(c);
        }
      }
      return {
        ...state,
        chat: chat.slice(-MAX_CHAT),
        chatLoaded: true,
      };
    }

    case "reset": {
      return initialMatch;
    }

    case "ws": {
      const m = action.msg;
      if (!m || typeof m !== "object") return state;

      if (m.type === "ball") {
        const lastSeq = state.balls.at(-1)?.seq ?? 0;
        if (m.seq <= lastSeq) return state; // duplicate or older: ignore
        return {
          ...state,
          balls: [...state.balls, m].slice(-MAX_BALLS),
          score: m.score ?? state.score,
          loaded: true,
        };
      }

      if (m.type === "commentary") {
        return {
          ...state,
          commentary: { ...state.commentary, [m.seq]: m.text },
        };
      }

      if (m.type === "leaderboard") {
        return {
          ...state,
          leaderboard: Array.isArray(m.entries) ? m.entries : [],
          leaderboardLoaded: true,
        };
      }

      if (m.type === "chat") {
        if (state.chat.some((c) => c.id === m.id)) return state;
        return {
          ...state,
          chat: [...state.chat, m].slice(-MAX_CHAT),
          chatLoaded: true,
        };
      }

      return state;
    }

    default:
      return state;
  }
}
