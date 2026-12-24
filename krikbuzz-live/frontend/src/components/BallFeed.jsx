import { formatBallLabel, ballVariant } from "./BallChip";
import EmptyState from "./EmptyState";
import ErrorState from "./ErrorState";

export default function BallFeed({ balls = [], commentary = {}, loaded = false, error = null, onRetry }) {
  if (error) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary">
        <h2 className="card-title">Ball-by-ball</h2>
        <ErrorState message={error.message || "Could not load balls."} onRetry={onRetry} />
      </section>
    );
  }

  if (!loaded) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary" aria-busy="true">
        <h2 className="card-title">Ball-by-ball</h2>
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
      </section>
    );
  }

  if (balls.length === 0) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary">
        <h2 className="card-title">Ball-by-ball</h2>
        <EmptyState
          title="No balls yet"
          description="Deliveries will appear here the moment play begins."
        />
      </section>
    );
  }

  const newestFirst = [...balls].reverse();
  const latestBall = newestFirst[0];
  const latestText = commentary[latestBall.seq] ?? latestBall.commentary ?? "";

  return (
    <section className="card" aria-label="Ball-by-ball commentary">
      <div className="card-title">
        <h2>Ball-by-ball</h2>
        <span className="muted" style={{ fontSize: "0.82rem", fontWeight: 600 }}>
          {balls.length} recent
        </span>
      </div>

      <p className="visually-hidden" aria-live="polite">
        {latestText ? `Over ${latestBall.over}.${latestBall.ball}: ${latestText}` : ""}
      </p>

      <ol className="feed-list">
        {newestFirst.map((b) => {
          const text = commentary[b.seq] ?? b.commentary ?? "";
          const label = formatBallLabel(b);
          const variant = ballVariant(b);
          const runWord = b.runs === 1 ? "run" : "runs";

          return (
            <li key={b.seq} className="feed-item">
              <div className="feed-meta">
                <span className="feed-over">
                  {b.over}.{b.ball}
                </span>
                <span className={`ball-chip ball-chip--${variant}`}>{label}</span>
              </div>

              <div className="feed-body">
                <p className="feed-headline">
                  {b.bowler} to {b.batter},{" "}
                  {b.wicket ? (
                    <span className="feed-dismissal">
                      OUT{b.dismissal ? ` (${b.dismissal})` : ""}
                    </span>
                  ) : (
                    <span>
                      {b.runs} {runWord}
                    </span>
                  )}
                </p>
                {text ? <p className="feed-commentary">{text}</p> : null}
              </div>
            </li>
          );
        })}
      </ol>
    </section>
  );
}
