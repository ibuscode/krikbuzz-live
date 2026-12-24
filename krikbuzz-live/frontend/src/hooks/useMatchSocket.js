import { useEffect, useRef, useState } from "react";
import { WS_BASE } from "../config";

export function useMatchSocket(matchId, startSeq, dispatch, onWicket) {
  const [status, setStatus] = useState("connecting"); // connecting | live | reconnecting | offline
  const lastSeq = useRef(0);
  const onWicketRef = useRef(onWicket);

  useEffect(() => {
    onWicketRef.current = onWicket;
  }, [onWicket]);

  useEffect(() => {
    if (!matchId || startSeq == null) return undefined;

    lastSeq.current = startSeq;
    let ws = null;
    let timer = null;
    let retry = 0;
    let closedByUs = false;

    const connect = () => {
      if (closedByUs) return;
      if (typeof navigator !== "undefined" && navigator.onLine === false) {
        setStatus("offline");
        return;
      }
      setStatus(retry === 0 ? "connecting" : "reconnecting");
      ws = new WebSocket(`${WS_BASE}/ws?matchId=${encodeURIComponent(matchId)}&since=${lastSeq.current}`);

      ws.onopen = () => {
        retry = 0;
        setStatus("live");
      };

      ws.onmessage = (e) => {
        let msg;
        try {
          msg = JSON.parse(e.data);
        } catch {
          return;
        }
        if (msg.type === "ball") {
          if (msg.seq <= lastSeq.current) return;
          lastSeq.current = msg.seq;
          if (msg.wicket && typeof onWicketRef.current === "function") {
            onWicketRef.current(msg);
          }
        }
        dispatch({ type: "ws", msg });
      };

      ws.onerror = () => {
        ws?.close();
      };

      ws.onclose = () => {
        if (closedByUs) return;
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          setStatus("offline");
          return;
        }
        setStatus("reconnecting");
        const delay = Math.min(10000, 500 * 2 ** retry) * (0.5 + Math.random() / 2);
        retry += 1;
        timer = setTimeout(connect, delay);
      };
    };

    const onOnline = () => {
      if (!ws || ws.readyState !== WebSocket.OPEN) {
        clearTimeout(timer);
        retry = 0;
        connect();
      }
    };

    const onOffline = () => {
      clearTimeout(timer);
      setStatus("offline");
    };

    window.addEventListener("online", onOnline);
    window.addEventListener("offline", onOffline);
    connect();

    return () => {
      closedByUs = true;
      clearTimeout(timer);
      window.removeEventListener("online", onOnline);
      window.removeEventListener("offline", onOffline);
      ws?.close();
    };
  }, [matchId, startSeq, dispatch]);

  return status;
}
