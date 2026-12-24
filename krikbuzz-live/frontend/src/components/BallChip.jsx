export function formatBallLabel(ball) {
  if (!ball) return "";
  if (ball.wicket) return "W";
  switch (ball.extraType) {
    case "WIDE":
      return ball.extraRuns > 1 ? `${ball.extraRuns}Wd` : "Wd";
    case "NOBALL":
      return ball.runsBat > 0 ? `${ball.runsBat}+Nb` : "Nb";
    case "BYE":
      return `${ball.extraRuns || ball.runs}B`;
    case "LEGBYE":
      return `${ball.extraRuns || ball.runs}Lb`;
    default:
      return String(ball.runs ?? ball.runsBat ?? 0);
  }
}

export function ballVariant(ball) {
  if (!ball) return "normal";
  if (ball.wicket) return "wicket";
  if (ball.extraType && ball.extraType !== "NONE") return "extra";
  if (ball.runsBat === 6 || ball.runs === 6) return "six";
  if (ball.runsBat === 4 || ball.runs === 4) return "four";
  return "normal";
}

export default function BallChip({ ball }) {
  const label = formatBallLabel(ball);
  const variant = ballVariant(ball);
  const prefix =
    ball.over !== undefined && ball.ball !== undefined ? `Ball ${ball.over}.${ball.ball}: ` : "";
  const described = ball.wicket
    ? `${prefix}Wicket${ball.dismissal ? `, ${ball.dismissal}` : ""}`
    : `${prefix}${label} run${ball.runs === 1 ? "" : "s"}`;

  return (
    <li className={`ball-chip ball-chip--${variant}`} title={described} aria-label={described}>
      {label}
    </li>
  );
}
