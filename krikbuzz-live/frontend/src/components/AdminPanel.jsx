import { useState } from "react";
import { Play, Shield } from "lucide-react";
import { toast } from "sonner";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import Spinner from "./Spinner";

export default function AdminPanel({ matchId }) {
  const { token, isAdmin } = useAuth();
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  if (!isAdmin) return null;

  async function simulate(balls) {
    setBusy(true);
    setMessage("");
    setError("");
    try {
      const res = await api(`/matches/${matchId}/simulate`, {
        method: "POST",
        token,
        body: { balls },
      });
      const text = `Simulated ${res.generated ?? balls} balls (latest seq #${res.lastSeq}).`;
      setMessage(text);
      toast.success(text);
    } catch (e) {
      setError(e.message || "Could not simulate balls.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card admin-card" aria-label="Admin controls">
      <div className="card-title">
        <h2>
          <Shield size={18} className="card-title-icon" aria-hidden="true" />
          Admin controls
        </h2>
        <span className="role-badge">Admin</span>
      </div>

      <div className="admin-row">
        <button
          type="button"
          className="btn btn-primary btn-sm"
          disabled={busy}
          onClick={() => simulate(6)}
        >
          {busy ? (
            <Spinner label="Simulating..." />
          ) : (
            <>
              <Play size={14} aria-hidden="true" />
              Simulate 6 balls
            </>
          )}
        </button>
      </div>

      {message ? (
        <p className="muted" role="status" style={{ fontSize: "0.85rem", margin: "8px 0 0" }}>
          {message}
        </p>
      ) : null}

      {error ? (
        <p className="alert alert-error" role="alert" style={{ margin: "8px 0 0" }}>
          {error}
        </p>
      ) : null}
    </section>
  );
}
