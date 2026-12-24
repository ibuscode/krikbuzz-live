export function runsPerOver(balls = [], innings) {
  if (!balls.length) return [];
  const activeInnings = innings ?? balls.at(-1)?.innings;
  const map = new Map();

  for (const b of balls) {
    if (activeInnings !== undefined && b.innings !== activeInnings) continue;
    const overNum = Number(b.over);
    if (!Number.isFinite(overNum)) continue;
    const prev = map.get(overNum) ?? { over: overNum, runs: 0, wickets: 0 };
    prev.runs += Number(b.runs ?? 0);
    if (b.wicket) prev.wickets += 1;
    map.set(overNum, prev);
  }

  return [...map.values()].sort((a, b) => a.over - b.over);
}

export function currentOverBalls(balls = [], innings) {
  if (!balls.length) return { overNumber: 1, deliveries: [], legalCount: 0 };
  const last = balls.at(-1);
  const activeInnings = innings ?? last.innings;
  const activeOver = last.over;

  const deliveries = balls.filter(
    (b) => b.innings === activeInnings && b.over === activeOver
  );
  const legalCount = deliveries.filter(
    (b) => b.extraType !== "WIDE" && b.extraType !== "NOBALL"
  ).length;

  return {
    overNumber: activeOver,
    deliveries,
    legalCount: Math.min(6, legalCount),
  };
}
