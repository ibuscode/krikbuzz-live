import { describe, it, expect } from "vitest";
import { initialMatch, matchReducer, MAX_BALLS, MAX_CHAT } from "../context/matchReducer";

function makeBall(seq, runs = 1) {
  return {
    type: "ball",
    seq,
    innings: 1,
    over: Math.floor((seq - 1) / 6) + 1,
    ball: ((seq - 1) % 6) + 1,
    batter: "Batter A",
    bowler: "Bowler B",
    runs,
    runsBat: runs,
    extraType: "NONE",
    extraRuns: 0,
    legal: true,
    wicket: false,
    score: { runs: seq * runs, wickets: 0, overs: `0.${seq}`, runRate: 6.0 },
  };
}

describe("matchReducer", () => {
  it("ignores duplicate and older ball sequence numbers", () => {
    let state = matchReducer(initialMatch, { type: "snapshot", balls: [makeBall(1), makeBall(2)] });
    expect(state.balls).toHaveLength(2);

    state = matchReducer(state, { type: "ws", msg: makeBall(2) });
    expect(state.balls).toHaveLength(2);

    state = matchReducer(state, { type: "ws", msg: makeBall(1) });
    expect(state.balls).toHaveLength(2);

    state = matchReducer(state, { type: "ws", msg: makeBall(3, 4) });
    expect(state.balls).toHaveLength(3);
    expect(state.score.runs).toBe(12);
  });

  it("attaches commentary by seq", () => {
    const state = matchReducer(initialMatch, {
      type: "ws",
      msg: { type: "commentary", seq: 7, text: "Cracked through covers!" },
    });
    expect(state.commentary[7]).toBe("Cracked through covers!");
  });

  it("deduplicates chat messages by id and caps list sizes", () => {
    let state = initialMatch;
    for (let i = 1; i <= MAX_BALLS + 25; i++) {
      state = matchReducer(state, { type: "ws", msg: makeBall(i) });
    }
    expect(state.balls).toHaveLength(MAX_BALLS);
    expect(state.balls[0].seq).toBe(26);

    for (let i = 1; i <= MAX_CHAT + 15; i++) {
      state = matchReducer(state, {
        type: "ws",
        msg: { type: "chat", id: i, name: "Fan", text: `msg ${i}`, createdAt: "2026-12-23T12:00:00Z" },
      });
    }
    // Duplicate id is ignored
    state = matchReducer(state, {
      type: "ws",
      msg: { type: "chat", id: MAX_CHAT + 15, name: "Fan", text: "dup", createdAt: "2026-12-23T12:00:00Z" },
    });
    expect(state.chat).toHaveLength(MAX_CHAT);
    expect(state.chat[0].id).toBe(16);
  });

  it("replaces leaderboard entries on leaderboard message", () => {
    const state = matchReducer(initialMatch, {
      type: "ws",
      msg: {
        type: "leaderboard",
        entries: [{ rank: 1, userId: 10, name: "Asha", points: 10 }],
      },
    });
    expect(state.leaderboardLoaded).toBe(true);
    expect(state.leaderboard).toEqual([{ rank: 1, userId: 10, name: "Asha", points: 10 }]);
  });
});
