import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import EmptyState from "./EmptyState";
import Spinner from "./Spinner";

const BUCKETS = [
  { id: "0-5", label: "0-5", hint: "Tight over" },
  { id: "6-10", label: "6-10", hint: "Steady over" },
  { id: "11+", label: "11+", hint: "Big over" },
];

export default function Predictions({ matchId, last }) {
  const { token } = useAuth();
  const location = useLocation();
  const [mine, setMine] = useState({});
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  if (!last) {
    return (
      <section className="card" aria-label="Next over prediction">
        <h2 className="card-title">Predict next over</h2>
        <EmptyState
          title="Waiting for the first ball"
          description="Over predictions open once the match is underway."
        />
      </section>
    );
  }

  const target = { innings: last.innings, over: last.over + 1 };
  const key = `${target.innings}:${target.over}`;
  const myPick = mine[key] ?? null;

  async function pick(bucket) {
    if (!token) return;
    setBusy(true);
    setError("");
    try {
      await api(`/matches/${matchId}/predictions`, {
        method: "POST",
        token,
        body: { ...target, bucket },
      });
      setMine((prev) => ({ ...prev, [key]: bucket }));
    } catch (e) {
      if (e.status === 409) {
        setError("This over has already started, or you already predicted it.");
      } else if (e.status === 400) {
        setError("Pick one of the three options.");
      } else if (e.status === 401) {
        setError("Log in to submit a prediction.");
      } else {
        setError(e.message || "Could not save prediction.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card" aria-label="Next over prediction">
      <div className="card-title">
        <h2>Predict over {target.over}</h2>
        <span className="muted" style={{ fontSize: "0.82rem", fontWeight: 600 }}>
          Innings {target.innings}
        </span>
      </div>

      {!token ? (
        <p className="muted" style={{ marginBottom: 0 }}>
          <Link to="/login" state={{ from: location }}>
            Log in to predict
          </Link>{" "}
          runs in the upcoming over and climb the leaderboard.
        </p>
      ) : (
        <>
          <p className="muted" style={{ fontSize: "0.9rem", marginBottom: 4 }}>
            How many runs will be scored in over {target.over}?
          </p>

          <div
            className="bucket-group"
            role="radiogroup"
            aria-label="Predict runs in the next over"
          >
            {BUCKETS.map((b) => {
              const selected = myPick === b.id;
              return (
                <button
                  key={b.id}
                  type="button"
                  className="bucket-btn"
                  aria-pressed={selected}
                  disabled={busy || Boolean(myPick)}
                  onClick={() => pick(b.id)}
                >
                  {b.label}
                  <span>{b.hint}</span>
                </button>
              );
            })}
          </div>

          {busy ? (
            <p style={{ marginBottom: 0 }}>
              <Spinner label="Submitting prediction..." />
            </p>
          ) : null}

          {myPick ? (
            <p className="alert alert-success" role="status" style={{ marginBottom: 0 }}>
              Locked in: <strong>{myPick}</strong> runs for over {target.over}. Points score when
              the over finishes.
            </p>
          ) : null}

          {error ? (
            <p className="alert alert-error" role="alert" style={{ marginTop: 8, marginBottom: 0 }}>
              {error}
            </p>
          ) : null}
        </>
      )}
    </section>
  );
}
