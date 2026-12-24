import { Routes, Route, Navigate } from "react-router-dom";
import { MATCH_ID } from "./config";
import Header from "./components/Header";
import LoginPage from "./pages/LoginPage";
import SignupPage from "./pages/SignupPage";
import MatchListPage from "./pages/MatchListPage";
import MatchPage from "./pages/MatchPage";

export default function App() {
  return (
    <>
      <a href="#main" className="visually-hidden skip-link">
        Skip to content
      </a>
      <Header />
      <main id="main">
        <Routes>
          <Route path="/" element={<Navigate to={`/match/${MATCH_ID}`} replace />} />
          <Route path="/matches" element={<MatchListPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />
          <Route path="/match/:id" element={<MatchPage />} />
          <Route path="*" element={<Navigate to={`/match/${MATCH_ID}`} replace />} />
        </Routes>
      </main>
    </>
  );
}
