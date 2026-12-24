import ConnectionStatus from "./ConnectionStatus";
import BallChip from "./BallChip";

export default function Scoreboard({
  match,
  score,
  status,
  recent = [],
  lastWicketAnnouncement = "",
  notificationsSupported = false,
  notificationsEnabled = false,
  onToggleNotifications,
}) {
  if (!score) {
    return (
      <div className="card skeleton skeleton-card" aria-busy="true" aria-label="Loading score" />
    );
  }

  const batting = match?.battingTeam || match?.teamA || "";
  const bowling = match?.bowlingTeam || match?.teamB || "";
  const teamsLine = batting && bowling ? `${batting} vs ${bowling}` : "Live Match";
  const inningsNum = recent.at(-1)?.innings ?? match?.innings;

  return (
    <section className="card score-card" aria-label="Scoreboard">
      <div className="score-top">
        <div>
          <p className="score-teams">
            {teamsLine}
            {inningsNum ? ` · Innings ${inningsNum}` : ""}
          </p>
          <p className="score-main">
            {score.runs}/{score.wickets}
          </p>
          <p className="score-meta">
            Overs {score.overs} &middot; Run rate {Number(score.runRate ?? 0).toFixed(2)}
          </p>
        </div>

        <div className="score-badges">
          <ConnectionStatus status={status} />
        </div>
      </div>

      <div className="chips-row">
        <ol className="chips" aria-label="Last six balls">
          {recent.length === 0 ? (
            <li className="muted" style={{ fontSize: "0.85rem" }}>
              Waiting for the first ball
            </li>
          ) : (
            recent.map((b) => <BallChip key={b.seq} ball={b} />)
          )}
        </ol>

        {notificationsSupported && onToggleNotifications ? (
          <button
            type="button"
            className="btn btn-sm notify-btn"
            aria-pressed={notificationsEnabled}
            onClick={onToggleNotifications}
          >
            {notificationsEnabled ? "Wicket alerts on" : "Wicket alerts"}
          </button>
        ) : null}
      </div>

      <p className="visually-hidden" aria-live="polite">
        {lastWicketAnnouncement}
      </p>
    </section>
  );
}
