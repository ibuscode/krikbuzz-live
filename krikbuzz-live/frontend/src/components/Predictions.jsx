import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { Target, Check, Lock, Clock, Trophy } from "lucide-react";
import { toast } from "sonner";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import EmptyState from "./EmptyState";
import Spinner from "./Spinner";

const BUCKETS = [
  { id: "0-5", label: "0-5", hint: "Quiet over" },
  { id: "6-10", label: "6-10", hint: "Solid over" },
  { id: "11+", label: "11+", hint: "Big over" },
];

export default function Predictions({ matchId, last, myEntry = null }) {
  const { token } = useAuth();
  const location = useLocation();
  const [mine, setMine] = useState({});
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  if (!last) {
    return (
      <section className="card" aria-label="Next over prediction">
        <div className="card-title">
          <h2>
            <Target size={18} className="card-title-icon" aria-hidden="true" />
            Predict next over
          </h2>
        </div>
        <EmptyState
          icon="ball"
          title="Make the first call"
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
      toast.success(`Prediction locked in: ${bucket}`);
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
        <h2>
          <Target size={18} className="card-title-icon" aria-hidden="true" />
          Predict over {target.over}
        </h2>
        <span className="card-pill">Innings {target.innings}</span>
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
          <div className="predict-stats">
            <span>How many runs in over {target.over}?</span>
            {myEntry ? (
              <span className="card-pill" title="Your current leaderboard points">
                <Trophy size={12} aria-hidden="true" />
                {myEntry.points} pts
              </span>
            ) : null}
          </div>

          <div
            className={`predict-lock-banner${myPick ? " predict-lock-banner--locked" : ""}`}
          >
            {myPick ? (
              <>
                <Lock size={13} aria-hidden="true" />
                <span>Locked in for over {target.over}</span>
              </>
            ) : (
              <>
                <Clock size={13} aria-hidden="true" />
                <span>Locks when the next ball is bowled</span>
              </>
            )}
          </div>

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
                  {selected ? (
                    <Check size={16} className="bucket-check" aria-hidden="true" />
                  ) : null}
                  <span>{b.label}</span>
                  <span className="bucket-hint">{b.hint}</span>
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
            <p className="alert alert-success notice-slide" role="status" style={{ marginBottom: 0 }}>
              Locked in: <strong>{myPick}</strong> runs for over {target.over}. Points score when
              the over finishes.
            </p>
          ) : null}

          {error ? (
            <p className="alert alert-error notice-slide" role="alert" style={{ marginTop: 8, marginBottom: 0 }}>
              {error}
            </p>
          ) : null}
        </>
      )}
    </section>
  );
}
