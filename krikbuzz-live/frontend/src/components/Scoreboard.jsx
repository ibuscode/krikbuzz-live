import { useEffect, useRef, useState } from "react";
import { Bell, BellOff, Share2 } from "lucide-react";
import { toast } from "sonner";
import ConnectionStatus from "./ConnectionStatus";
import BallChip, { formatBallLabel, ballVariant } from "./BallChip";
import { useCountUp } from "../hooks/useCountUp";
import { currentOverBalls } from "../lib/overs";

export default function Scoreboard({
  match,
  score,
  status,
  recent = [],
  balls = [],
  lastWicketAnnouncement = "",
  notificationsSupported = false,
  notificationsEnabled = false,
  onToggleNotifications,
  heroRef,
}) {
  const runsValue = Number(score?.runs ?? 0);
  const shownRuns = useCountUp(runsValue);
  const [flashKey, setFlashKey] = useState(0);
  const prevRunsRef = useRef(score ? runsValue : null);

  useEffect(() => {
    if (!score) return;
    if (prevRunsRef.current !== null && prevRunsRef.current !== runsValue) {
      setFlashKey((k) => k + 1);
    }
    prevRunsRef.current = runsValue;
  }, [score, runsValue]);

  if (!score) {
    return (
      <div className="skeleton skeleton-hero" aria-busy="true" aria-label="Loading score" />
    );
  }

  const batting = match?.battingTeam || match?.teamA || "";
  const bowling = match?.bowlingTeam || match?.teamB || "";
  const teamsLine = batting && bowling ? `${batting} vs ${bowling}` : "Live Match";
  const inningsNum = recent.at(-1)?.innings ?? match?.innings;

  const sourceBalls = balls.length > 0 ? balls : recent;
  const { overNumber, deliveries } = currentOverBalls(sourceBalls, inningsNum);
  const legalBalls = deliveries.filter(
    (b) => b.extraType !== "WIDE" && b.extraType !== "NOBALL"
  );
  const extras = deliveries.filter(
    (b) => b.extraType === "WIDE" || b.extraType === "NOBALL"
  );

  async function handleShare() {
    const text = `${teamsLine}: ${score.runs}/${score.wickets} (${score.overs} ov, RR ${Number(
      score.runRate ?? 0
    ).toFixed(2)}) on Krikbuzz Live`;
    const url = typeof window !== "undefined" ? window.location.href : "";

    if (typeof navigator !== "undefined" && navigator.share) {
      try {
        await navigator.share({ title: "Krikbuzz Live", text, url });
        return;
      } catch (e) {
        if (e?.name === "AbortError") return;
      }
    }

    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      try {
        await navigator.clipboard.writeText(`${text} ${url}`.trim());
        toast.success("Score copied to clipboard");
        return;
      } catch {
        // Fallback below
      }
    }
    toast.info(text);
  }

  return (
    <section ref={heroRef} className="hero" aria-label="Scoreboard">
      <div className="hero-top">
        <div>
          <p className="hero-teams">
            {teamsLine}
            {inningsNum ? ` · Innings ${inningsNum}` : ""}
          </p>
          <div className="hero-score-wrap">
            <p
              key={flashKey}
              className={`score num${flashKey > 0 ? " flash" : ""}`}
            >
              {shownRuns}/{score.wickets}
            </p>
            <div className="hero-stats">
              <span>Overs {score.overs}</span>
              <span>Run rate {Number(score.runRate ?? 0).toFixed(2)}</span>
            </div>
          </div>
        </div>

        <div className="hero-actions">
          <ConnectionStatus status={status} />
        </div>
      </div>

      {sourceBalls.length > 0 ? (
        <div className="over-progress" aria-label={`Over ${overNumber} progress`}>
          <span className="over-progress-label">Over {overNumber}</span>
          <ul className="over-dots">
            {Array.from({ length: 6 }, (_, i) => {
              const delivery = legalBalls[i];
              const variant = delivery ? ballVariant(delivery) : null;
              const dotClass = delivery
                ? `over-dot over-dot--filled${
                    variant === "wicket"
                      ? " over-dot--wicket"
                      : variant === "six"
                      ? " over-dot--six"
                      : variant === "four"
                      ? " over-dot--four"
                      : ""
                  }`
                : "over-dot";
              return (
                <li
                  key={i}
                  className={dotClass}
                  title={delivery ? `Ball ${i + 1}: ${formatBallLabel(delivery)}` : `Ball ${i + 1} to come`}
                  aria-label={delivery ? `Ball ${i + 1}: ${formatBallLabel(delivery)}` : `Ball ${i + 1} remaining`}
                />
              );
            })}
          </ul>
          {extras.map((ex) => (
            <span key={ex.seq} className="over-extra-tag" title="Extra delivery">
              {formatBallLabel(ex)}
            </span>
          ))}
        </div>
      ) : null}

      <div className="hero-chips-row">
        <ol className="chips" aria-label="Last six balls">
          {recent.length === 0 ? (
            <li className="hero-waiting">Waiting for the first ball</li>
          ) : (
            recent.map((b) => <BallChip key={b.seq} ball={b} />)
          )}
        </ol>

        <div className="hero-actions">
          <button
            type="button"
            className="hero-icon-btn"
            aria-label="Share current score"
            title="Share score"
            onClick={handleShare}
          >
            <Share2 size={16} aria-hidden="true" />
          </button>

          {notificationsSupported && onToggleNotifications ? (
            <button
              type="button"
              className="hero-icon-btn"
              aria-pressed={notificationsEnabled}
              aria-label={notificationsEnabled ? "Turn off wicket alerts" : "Turn on wicket alerts"}
              title={notificationsEnabled ? "Wicket alerts on" : "Wicket alerts"}
              onClick={onToggleNotifications}
            >
              {notificationsEnabled ? (
                <Bell size={16} aria-hidden="true" />
              ) : (
                <BellOff size={16} aria-hidden="true" />
              )}
            </button>
          ) : null}
        </div>
      </div>

      <p className="visually-hidden" aria-live="polite">
        {lastWicketAnnouncement}
      </p>
    </section>
  );
}
