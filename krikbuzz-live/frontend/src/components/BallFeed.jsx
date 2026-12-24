import { memo } from "react";
import { Radio } from "lucide-react";
import { formatBallLabel, ballVariant } from "./BallChip";
import EmptyState from "./EmptyState";
import ErrorState from "./ErrorState";

const FeedRow = memo(function FeedRow({ ball, text }) {
  const label = formatBallLabel(ball);
  const variant = ballVariant(ball);
  const runWord = ball.runs === 1 ? "run" : "runs";
  const highlightClass =
    variant === "wicket"
      ? "feed-item--wicket"
      : variant === "six"
      ? "feed-item--six"
      : variant === "four"
      ? "feed-item--four"
      : "";

  return (
    <li className={`feed-item ${highlightClass}`}>
      <div className="feed-meta">
        <span className="feed-over">
          {ball.over}.{ball.ball}
        </span>
        <span className={`ball-chip ball-chip--${variant}`}>{label}</span>
      </div>

      <div className="feed-body">
        <p className="feed-headline">
          {ball.bowler} to {ball.batter},{" "}
          {ball.wicket ? (
            <span className="feed-dismissal">
              OUT{ball.dismissal ? ` (${ball.dismissal})` : ""}
            </span>
          ) : (
            <span>
              {ball.runs} {runWord}
            </span>
          )}
        </p>
        <div className="feed-commentary-slot">
          {text ? (
            <p className="feed-commentary" key={text}>
              {text}
            </p>
          ) : null}
        </div>
      </div>
    </li>
  );
});

export default function BallFeed({
  balls = [],
  commentary = {},
  loaded = false,
  error = null,
  onRetry,
}) {
  if (error) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary">
        <div className="card-title">
          <h2>
            <Radio size={18} className="card-title-icon" aria-hidden="true" />
            Ball-by-ball
          </h2>
        </div>
        <ErrorState message={error.message || "Could not load balls."} onRetry={onRetry} />
      </section>
    );
  }

  if (!loaded) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary" aria-busy="true">
        <div className="card-title">
          <h2>
            <Radio size={18} className="card-title-icon" aria-hidden="true" />
            Ball-by-ball
          </h2>
        </div>
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
      </section>
    );
  }

  if (balls.length === 0) {
    return (
      <section className="card" aria-label="Ball-by-ball commentary">
        <div className="card-title">
          <h2>
            <Radio size={18} className="card-title-icon" aria-hidden="true" />
            Ball-by-ball
          </h2>
        </div>
        <EmptyState
          icon="stumps"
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
        <h2>
          <Radio size={18} className="card-title-icon" aria-hidden="true" />
          Ball-by-ball
        </h2>
        <span className="card-pill">{balls.length} recent</span>
      </div>

      <p className="visually-hidden" aria-live="polite">
        {latestText ? `Over ${latestBall.over}.${latestBall.ball}: ${latestText}` : ""}
      </p>

      <ol className="feed-list">
        {newestFirst.map((b) => (
          <FeedRow key={b.seq} ball={b} text={commentary[b.seq] ?? b.commentary ?? ""} />
        ))}
      </ol>
    </section>
  );
}
