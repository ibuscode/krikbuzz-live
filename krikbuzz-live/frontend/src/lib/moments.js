function prefersReducedMotion() {
  return (
    typeof window !== "undefined" &&
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches
  );
}

let confettiPromise = null;
function loadConfetti() {
  if (!confettiPromise) {
    confettiPromise = import("canvas-confetti").then((m) => m.default ?? m);
  }
  return confettiPromise;
}

export function celebrate(ball) {
  if (!ball) return;
  if (typeof document !== "undefined" && document.hidden) return;
  const reduced = prefersReducedMotion();

  if (ball.wicket) {
    if (!reduced && typeof document !== "undefined") {
      document.body.classList.remove("shake");
      // Force reflow so back-to-back wickets replay cleanly
      void document.body.offsetWidth;
      document.body.classList.add("shake");
      setTimeout(() => document.body.classList.remove("shake"), 500);
    }
    if (!reduced && typeof navigator !== "undefined" && "vibrate" in navigator) {
      try {
        navigator.vibrate([80, 40, 80]);
      } catch {
        // Ignore vibration failures
      }
    }
    return;
  }

  const isSix = ball.runsBat === 6 || (ball.runs === 6 && (!ball.extraType || ball.extraType === "NONE"));
  const isFour = ball.runsBat === 4 || (ball.runs === 4 && (!ball.extraType || ball.extraType === "NONE"));

  if (!reduced && (isSix || isFour)) {
    loadConfetti()
      .then((confetti) => {
        confetti({
          particleCount: isSix ? 110 : 40,
          spread: isSix ? 78 : 58,
          origin: { y: 0.28 },
          zIndex: 100,
          disableForReducedMotion: true,
          colors: isSix ? ["#f5b800", "#ffd04d", "#ffffff"] : ["#0f7a52", "#3ecf9e", "#ffffff"],
        });
      })
      .catch(() => {
        // Ignore optional confetti load failure
      });
  }
}

export function celebrateRankOne() {
  if (typeof document !== "undefined" && document.hidden) return;
  if (prefersReducedMotion()) return;
  try {
    if (sessionStorage.getItem("kb_rank1_celebrated") === "1") return;
    sessionStorage.setItem("kb_rank1_celebrated", "1");
  } catch {
    // Ignore storage errors
  }

  loadConfetti()
    .then((confetti) => {
      confetti({
        particleCount: 90,
        spread: 85,
        origin: { y: 0.35 },
        zIndex: 100,
        disableForReducedMotion: true,
        colors: ["#f5b800", "#0f6e56", "#3ecf9e", "#ffffff"],
      });
    })
    .catch(() => {
      // Ignore
    });
}
