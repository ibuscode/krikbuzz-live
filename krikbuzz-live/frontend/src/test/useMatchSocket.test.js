import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { renderHook, act } from "@testing-library/react";
import { useMatchSocket } from "../hooks/useMatchSocket";

describe("useMatchSocket", () => {
  let instances;

  class FakeWebSocket {
    static OPEN = 1;
    static CLOSED = 3;
    constructor(url) {
      this.url = url;
      this.readyState = FakeWebSocket.OPEN;
      instances.push(this);
    }
    close() {
      this.readyState = FakeWebSocket.CLOSED;
      this.onclose?.();
    }
  }

  beforeEach(() => {
    instances = [];
    vi.useFakeTimers();
    vi.stubGlobal("WebSocket", FakeWebSocket);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it("reconnects with the latest ball seq in since=", () => {
    const dispatch = vi.fn();
    renderHook(() => useMatchSocket("demo", 10, dispatch));

    expect(instances).toHaveLength(1);
    expect(instances[0].url).toContain("matchId=demo&since=10");

    act(() => {
      instances[0].onopen?.();
      instances[0].onmessage?.({
        data: JSON.stringify({ type: "ball", seq: 11, score: { runs: 4, wickets: 0, overs: "1.5", runRate: 2.18 } }),
      });
      instances[0].onclose?.();
      vi.advanceTimersByTime(1500);
    });

    expect(dispatch).toHaveBeenCalledWith({
      type: "ws",
      msg: { type: "ball", seq: 11, score: { runs: 4, wickets: 0, overs: "1.5", runRate: 2.18 } },
    });
    expect(instances.length).toBeGreaterThanOrEqual(2);
    expect(instances[1].url).toContain("matchId=demo&since=11");
  });
});
