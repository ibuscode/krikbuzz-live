import { useAuth } from "../context/AuthContext";
import EmptyState from "./EmptyState";
import ErrorState from "./ErrorState";

export default function Leaderboard({ entries = [], loaded = false, error = null, onRetry }) {
  const { user } = useAuth();

  if (error) {
    return (
      <section className="card" aria-label="Leaderboard">
        <h2 className="card-title">Leaderboard</h2>
        <ErrorState message={error.message || "Could not load leaderboard."} onRetry={onRetry} />
      </section>
    );
  }

  if (!loaded) {
    return (
      <section className="card" aria-label="Leaderboard" aria-busy="true">
        <h2 className="card-title">Leaderboard</h2>
        <div className="skeleton skeleton-row" />
        <div className="skeleton skeleton-row" />
      </section>
    );
  }

  if (entries.length === 0) {
    return (
      <section className="card" aria-label="Leaderboard">
        <h2 className="card-title">Leaderboard</h2>
        <EmptyState
          title="No scores yet"
          description="Predictions are scored when an over ends."
        />
      </section>
    );
  }

  return (
    <section className="card" aria-label="Leaderboard">
      <h2 className="card-title">Leaderboard</h2>
      <div className="table-wrap">
        <table className="lb-table">
          <caption>Live fan prediction rankings</caption>
          <thead>
            <tr>
              <th scope="col">Rank</th>
              <th scope="col">Fan</th>
              <th scope="col">Points</th>
            </tr>
          </thead>
          <tbody>
            {entries.map((entry) => {
              const isMe = user && (entry.userId === user.id || entry.name === user.name);
              return (
                <tr key={entry.userId ?? `${entry.rank}-${entry.name}`} className={isMe ? "is-me" : ""}>
                  <td>{entry.rank}</td>
                  <td>
                    {entry.name}
                    {isMe ? " (you)" : ""}
                  </td>
                  <td>{entry.points}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}
