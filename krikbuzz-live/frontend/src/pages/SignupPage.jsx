import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { MATCH_ID } from "../config";
import Spinner from "../components/Spinner";

export default function SignupPage() {
  const { signup } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from?.pathname || `/match/${MATCH_ID}`;

  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      await signup(email.trim(), password, name.trim());
      navigate(from, { replace: true });
    } catch (err) {
      if (err.status === 409) {
        setError("That email is already registered.");
      } else {
        setError(err.message || "Could not create account. Please try again.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page-narrow">
      <section className="card" aria-labelledby="signup-heading">
        <h1 id="signup-heading" style={{ fontSize: "1.4rem", marginBottom: 4 }}>
          Create your account
        </h1>
        <p className="muted" style={{ fontSize: "0.92rem", marginBottom: 16 }}>
          Join Krikbuzz Live to predict overs and chat with fans.
        </p>

        <form className="form-stack" onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="signup-name">Display name</label>
            <input
              id="signup-name"
              type="text"
              className="input"
              autoComplete="name"
              required
              minLength={2}
              maxLength={100}
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="signup-email">Email</label>
            <input
              id="signup-email"
              type="email"
              className="input"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="signup-password">Password</label>
            <input
              id="signup-password"
              type="password"
              className="input"
              autoComplete="new-password"
              required
              minLength={6}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
            {busy ? <Spinner label="Creating account..." /> : "Sign up"}
          </button>

          {error ? (
            <p className="alert alert-error" role="alert" style={{ marginBottom: 0 }}>
              {error}
            </p>
          ) : null}
        </form>

        <p className="muted" style={{ fontSize: "0.9rem", margin: "16px 0 0", textAlign: "center" }}>
          Already have an account? <Link to="/login" state={{ from: location.state?.from }}>Log in</Link>
        </p>
      </section>
    </div>
  );
}
