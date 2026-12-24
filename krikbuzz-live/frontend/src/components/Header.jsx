import { Link, useNavigate } from "react-router-dom";
import { Moon, Sun, LogOut, Calendar } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { useTheme } from "../hooks/useTheme";
import { MATCH_ID } from "../config";

export default function Header() {
  const { user, logout, isAdmin } = useAuth();
  const [theme, toggleTheme] = useTheme();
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
            <Calendar size={16} aria-hidden="true" />
            <span>Matches</span>
          </Link>

          <button
            type="button"
            className="theme-toggle"
            aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
            aria-pressed={theme === "dark"}
            title={theme === "dark" ? "Light mode" : "Dark mode"}
            onClick={toggleTheme}
          >
            {theme === "dark" ? (
              <Sun size={18} aria-hidden="true" />
            ) : (
              <Moon size={18} aria-hidden="true" />
            )}
          </button>

          {user ? (
            <>
              <span className="nav-user">
                <span>{user.name}</span>
                {isAdmin ? <span className="role-badge">Admin</span> : null}
              </span>
              <button type="button" className="btn btn-sm" onClick={handleLogout}>
                <LogOut size={15} aria-hidden="true" />
                <span>Logout</span>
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
