import { Trophy } from "lucide-react";
import { motion } from "motion/react";
import { useAuth } from "../context/AuthContext";
import EmptyState from "./EmptyState";
import ErrorState from "./ErrorState";

export default function Leaderboard({ entries = [], loaded = false, error = null, onRetry }) {
  const { user } = useAuth();

  if (error) {
    return (
      <section className="card" aria-label="Leaderboard">
        <div className="card-title">
          <h2>
            <Trophy size={18} className="card-title-icon" aria-hidden="true" />
            Leaderboard
          </h2>
        </div>
        <ErrorState message={error.message || "Could not load leaderboard."} onRetry={onRetry} />
      </section>
    );
  }

  if (!loaded) {
    return (
      <section className="card" aria-label="Leaderboard" aria-busy="true">
        <div className="card-title">
          <h2>
            <Trophy size={18} className="card-title-icon" aria-hidden="true" />
            Leaderboard
          </h2>
        </div>
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
      </section>
    );
  }

  if (entries.length === 0) {
    return (
      <section className="card" aria-label="Leaderboard">
        <div className="card-title">
          <h2>
            <Trophy size={18} className="card-title-icon" aria-hidden="true" />
            Leaderboard
          </h2>
        </div>
        <EmptyState
          icon="trophy"
          title="No scores yet"
          description="Scores appear when an over ends."
        />
      </section>
    );
  }

  return (
    <section className="card" aria-label="Leaderboard">
      <div className="card-title">
        <h2>
          <Trophy size={18} className="card-title-icon" aria-hidden="true" />
          Leaderboard
        </h2>
        <span className="card-pill">{entries.length} fans</span>
      </div>

      <motion.ol layout className="board-list" aria-label="Live fan prediction rankings">
        {entries.map((entry, idx) => {
          const rank = entry.rank ?? idx + 1;
          const isMe = user && (entry.userId === user.id || entry.name === user.name);
          const key = entry.userId ?? `${entry.name}-${idx}`;
          return (
            <motion.li
              layout
              key={key}
              className={`board-row${isMe ? " is-me" : ""}`}
              transition={{ type: "spring", stiffness: 500, damping: 40 }}
            >
              <span
                className="rank-badge"
                data-rank={rank <= 3 ? rank : undefined}
                aria-label={`Rank ${rank}`}
              >
                {rank}
              </span>
              <span className="board-name">
                {entry.name}
                {isMe ? " (you)" : ""}
              </span>
              <span className="board-points num" aria-label={`${entry.points} points`}>
                {entry.points}
              </span>
            </motion.li>
          );
        })}
      </motion.ol>
    </section>
  );
}
