import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { MATCH_ID } from "../config";

export default function Header() {
  const { user, logout, isAdmin } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate(`/match/${MATCH_ID}`);
  }

  return (
    <header className="site-header">
      <div className="header-inner">
        <Link to={`/match/${MATCH_ID}`} className="brand">
          <span className="brand-mark" aria-hidden="true">
            KB
          </span>
          <span>Krikbuzz Live</span>
        </Link>

        <nav className="header-nav" aria-label="Main navigation">
          <Link to="/matches" className="nav-link">
            Matches
          </Link>
          {user ? (
            <>
              <span className="nav-user">
                <span>{user.name}</span>
                {isAdmin ? <span className="role-badge">Admin</span> : null}
              </span>
              <button type="button" className="btn btn-sm" onClick={handleLogout}>
                Logout
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="nav-link">
                Login
              </Link>
              <Link to="/signup" className="btn btn-primary btn-sm">
                Sign up
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
