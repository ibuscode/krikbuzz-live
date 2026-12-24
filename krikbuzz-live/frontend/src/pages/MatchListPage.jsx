import { useEffect, useState, useCallback } from "react";
import { Link } from "react-router-dom";
import { ChevronRight } from "lucide-react";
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
      <div className="page-heading">
        <h1>Matches</h1>
        {loaded && matches.length > 0 ? (
          <span className="card-pill">{matches.length} live</span>
        ) : null}
      </div>

      {error ? (
        <ErrorState message={error.message || "Could not load matches."} onRetry={load} />
      ) : !loaded ? (
        <div className="match-grid" aria-busy="true" aria-label="Loading matches">
          <div className="card skeleton skeleton-card" />
          <div className="card skeleton skeleton-card" />
        </div>
      ) : matches.length === 0 ? (
        <section className="card">
          <EmptyState
            icon="stumps"
            title="No matches available"
            description="Check back shortly for live cricket action."
          />
        </section>
      ) : (
        <div className="match-grid">
          {matches.map((m) => (
            <Link key={m.id} to={`/match/${m.id}`} className="match-card-link">
              <article className="card">
                <div
                  style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "flex-start",
                    gap: 12,
                  }}
                >
                  <div>
                    <p className="match-card-teams">
                      {m.teamA} vs {m.teamB}
                    </p>
                    <p className="match-card-score num">
                      {m.score?.runs ?? 0}/{m.score?.wickets ?? 0}
                    </p>
                    <p className="muted num" style={{ fontSize: "0.88rem", margin: 0 }}>
                      Overs {m.score?.overs ?? "0.0"} &middot; RR{" "}
                      {Number(m.score?.runRate ?? 0).toFixed(2)}
                    </p>
                  </div>
                  <div style={{ display: "grid", justifyItems: "end", gap: 10 }}>
                    <span className="conn-badge conn-live">
                      <span className="conn-dot" aria-hidden="true" />
                      <span>{m.status || "LIVE"}</span>
                    </span>
                    <ChevronRight size={18} className="muted" aria-hidden="true" />
                  </div>
                </div>
              </article>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
