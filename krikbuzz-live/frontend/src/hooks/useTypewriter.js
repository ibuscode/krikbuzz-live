import { useEffect, useState } from "react";

function prefersReducedMotion() {
  return (
    typeof window !== "undefined" &&
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches
  );
}

export function useTypewriter(text, speed = 30) {
  const [out, setOut] = useState(() => (prefersReducedMotion() ? text : ""));

  useEffect(() => {
    if (!text) {
      setOut("");
      return;
    }
    if (prefersReducedMotion()) {
      setOut(text);
      return;
    }

    const words = text.split(" ");
    let i = 0;
    setOut("");

    const id = setInterval(() => {
      i += 1;
      setOut(words.slice(0, i).join(" "));
      if (i >= words.length) {
        clearInterval(id);
      }
    }, speed);

    return () => clearInterval(id);
  }, [text, speed]);

  return out;
}
