import { useRef } from "react";

export function useSwipe(onLeft, onRight, threshold = 60) {
  const x0 = useRef(null);
  const y0 = useRef(null);

  return {
    onTouchStart: (e) => {
      const touch = e.touches?.[0];
      if (!touch) return;
      x0.current = touch.clientX;
      y0.current = touch.clientY;
    },
    onTouchEnd: (e) => {
      if (x0.current === null || y0.current === null) return;
      const touch = e.changedTouches?.[0];
      if (!touch) return;
      const dx = touch.clientX - x0.current;
      const dy = touch.clientY - y0.current;
      x0.current = null;
      y0.current = null;
      if (Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy) * 1.4) {
        if (dx < 0) onLeft?.();
        else onRight?.();
      }
    },
  };
}
