import { useState, useEffect, useCallback } from "react";

export function useCountdown() {
  const [remaining, setRemaining] = useState(0);

  useEffect(() => {
    if (remaining <= 0) return undefined;
    const id = setInterval(() => {
      setRemaining((s) => (s > 1 ? s - 1 : 0));
    }, 1000);
    return () => clearInterval(id);
  }, [remaining > 0]);

  const start = useCallback((seconds) => {
    const safe = Math.max(1, Math.ceil(Number(seconds) || 1));
    setRemaining(safe);
  }, []);

  return { remaining, start };
}
