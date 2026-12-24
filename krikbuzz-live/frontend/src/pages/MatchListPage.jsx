import { useEffect, useState, useCallback } from "react";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import EmptyState from "../components/EmptyState";
import ErrorState from "../components/ErrorState";

export default function MatchListPage() {
  const [matches, setMatches] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setError(null);
    setLoaded(false);
    try {
      const data = await api("/matches");
      setMatches(Array.isArray(data) ? data : []);
    } catch (e) {
      setError(e);
    } finally {
      setLoaded(true);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div className="page">
      <h1 style={{ fontSize: "1.4rem", marginBottom: 16 }}>Matches</h1>

      {error ? (
        <ErrorState message={error.message || "Could not load matches."} onRetry={load} />
      ) : !loaded ? (
        <div className="match-grid" aria-busy="true" aria-label="Loading matches">
          <div className="card skeleton skeleton-card" />
          <div className="card skeleton skeleton-card" />
        </div>
      ) : matches.length === 0 ? (
        <section className="card">
          <EmptyState title="No matches available" description="Check back shortly." />
        </section>
      ) : (
        <div className="match-grid">
          {matches.map((m) => (
            <Link key={m.id} to={`/match/${m.id}`} className="match-card-link">
              <article className="card">
                <div className="score-top">
                  <div>
                    <p className="score-teams">
                      {m.teamA} vs {m.teamB}
                    </p>
                    <p className="score-main" style={{ fontSize: "1.6rem" }}>
                      {m.score?.runs ?? 0}/{m.score?.wickets ?? 0}
                    </p>
                    <p className="score-meta">
                      Overs {m.score?.overs ?? "0.0"} &middot; RR{" "}
                      {Number(m.score?.runRate ?? 0).toFixed(2)}
                    </p>
                  </div>
                  <span className="conn-badge conn-live">
                    <span className="conn-dot" aria-hidden="true" />
                    <span>{m.status || "LIVE"}</span>
                  </span>
                </div>
              </article>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
