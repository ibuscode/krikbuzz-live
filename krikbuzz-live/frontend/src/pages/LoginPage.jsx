import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { MATCH_ID } from "../config";
import Spinner from "../components/Spinner";

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from?.pathname || `/match/${MATCH_ID}`;

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      await login(email.trim(), password);
      navigate(from, { replace: true });
    } catch (err) {
      if (err.status === 401) {
        setError("Wrong email or password.");
      } else {
        setError(err.message || "Could not sign in. Please try again.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page-narrow">
      <section className="card" aria-labelledby="login-heading">
        <h1 id="login-heading" style={{ fontSize: "1.4rem", marginBottom: 4 }}>
          Log in
        </h1>
        <p className="muted" style={{ fontSize: "0.92rem", marginBottom: 16 }}>
          Sign in to predict overs, join fan chat, and ask the match.
        </p>

        <form className="form-stack" onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="login-email">Email</label>
            <input
              id="login-email"
              type="email"
              className="input"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="login-password">Password</label>
            <input
              id="login-password"
              type="password"
              className="input"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
            {busy ? <Spinner label="Signing in..." /> : "Sign in"}
          </button>

          {error ? (
            <p className="alert alert-error" role="alert" style={{ marginBottom: 0 }}>
              {error}
            </p>
          ) : null}
        </form>

        <p className="muted" style={{ fontSize: "0.9rem", margin: "16px 0 0", textAlign: "center" }}>
          New here? <Link to="/signup" state={{ from: location.state?.from }}>Create an account</Link>
        </p>
      </section>
    </div>
  );
}
