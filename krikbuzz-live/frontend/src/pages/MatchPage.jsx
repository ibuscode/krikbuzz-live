import { useEffect, useReducer, useState, useCallback, useRef } from "react";
import { useParams } from "react-router-dom";
import { api } from "../api/client";
import { initialMatch, matchReducer } from "../context/matchReducer";
import { useMatchSocket } from "../hooks/useMatchSocket";
import Scoreboard from "../components/Scoreboard";
import BallFeed from "../components/BallFeed";
import Predictions from "../components/Predictions";
import Leaderboard from "../components/Leaderboard";
import Chat from "../components/Chat";
import AskMatch from "../components/AskMatch";
import AdminPanel from "../components/AdminPanel";
import Tabs from "../components/Tabs";
import ErrorState from "../components/ErrorState";

const TABS = [
  { id: "feed", label: "Feed" },
  { id: "predict", label: "Predict" },
  { id: "board", label: "Board" },
  { id: "chat", label: "Chat" },
  { id: "ask", label: "Ask" },
];

const CACHE_PREFIX = "kb_offline_";

function readCache(matchId) {
  try {
    const raw = localStorage.getItem(`${CACHE_PREFIX}${matchId}`);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

function writeCache(matchId, payload) {
  try {
    localStorage.setItem(`${CACHE_PREFIX}${matchId}`, JSON.stringify(payload));
  } catch {
    // Ignore storage quota errors
  }
}

function formatUpdatedTime(ts) {
  if (!ts) return "";
  try {
    return new Date(ts).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  } catch {
    return "";
  }
}

export default function MatchPage() {
  const { id } = useParams();
  const [state, dispatch] = useReducer(matchReducer, initialMatch);
  const [startSeq, setStartSeq] = useState(null);
  const [activeTab, setActiveTab] = useState("feed");
  const [loadError, setLoadError] = useState(null);
  const [leaderboardError, setLeaderboardError] = useState(null);
  const [chatError, setChatError] = useState(null);
  const [offlineInfo, setOfflineInfo] = useState(null);
  const [wicketText, setWicketText] = useState("");
  const [notificationsEnabled, setNotificationsEnabled] = useState(false);

  const notificationsSupported =
    typeof window !== "undefined" && "Notification" in window;
  const notificationsRef = useRef(false);

  useEffect(() => {
    notificationsRef.current = notificationsEnabled;
  }, [notificationsEnabled]);

  const handleWicket = useCallback((ball) => {
    const scoreStr = ball.score ? `${ball.score.runs} for ${ball.score.wickets}` : "";
    const msg = `Wicket! ${ball.batter} out${ball.dismissal ? ` (${ball.dismissal})` : ""}${
      scoreStr ? `. ${scoreStr}` : ""
    }`;
    setWicketText(msg);

    if (
      notificationsRef.current &&
      typeof document !== "undefined" &&
      document.hidden &&
      typeof window !== "undefined" &&
      "Notification" in window &&
      Notification.permission === "granted"
    ) {
      try {
        new Notification("Wicket!", { body: msg });
      } catch {
        // Ignore notification errors in restricted contexts
      }
    }
  }, []);

  const toggleNotifications = useCallback(async () => {
    if (!notificationsSupported) return;
    if (notificationsEnabled) {
      setNotificationsEnabled(false);
      return;
    }
    if (Notification.permission === "granted") {
      setNotificationsEnabled(true);
      return;
    }
    if (Notification.permission !== "denied") {
      const permission = await Notification.requestPermission();
      if (permission === "granted") setNotificationsEnabled(true);
    }
  }, [notificationsEnabled, notificationsSupported]);

  const loadMatch = useCallback(async () => {
    setLoadError(null);
    setLeaderboardError(null);
    setChatError(null);
    try {
      const matches = await api("/matches");
      const match = Array.isArray(matches) ? matches.find((x) => x.id === id) ?? null : null;
      const from = Math.max(0, (match?.lastSeq ?? 0) - 50);
      const { balls } = await api(`/matches/${encodeURIComponent(id)}/balls?since=${from}`);
      dispatch({ type: "snapshot", match, balls: balls ?? [] });
      setStartSeq(balls?.at(-1)?.seq ?? match?.lastSeq ?? from);
      setOfflineInfo(null);
    } catch (e) {
      const cached = readCache(id);
      if (cached?.score) {
        dispatch({ type: "snapshot", match: cached.match, balls: cached.balls ?? [] });
        setOfflineInfo({ updatedAt: cached.updatedAt });
      } else {
        setLoadError(e);
      }
    }
  }, [id]);

  const loadLeaderboard = useCallback(async () => {
    setLeaderboardError(null);
    try {
      const entries = await api(`/matches/${encodeURIComponent(id)}/leaderboard`);
      dispatch({ type: "leaderboard_snapshot", entries });
    } catch (e) {
      setLeaderboardError(e);
    }
  }, [id]);

  const loadChat = useCallback(async () => {
    setChatError(null);
    try {
      const messages = await api(`/matches/${encodeURIComponent(id)}/chat`);
      dispatch({ type: "chat_snapshot", messages });
    } catch (e) {
      setChatError(e);
    }
  }, [id]);

  useEffect(() => {
    dispatch({ type: "reset" });
    setStartSeq(null);
    loadMatch();
    loadLeaderboard();
    loadChat();
  }, [id, loadMatch, loadLeaderboard, loadChat]);

  const socketStatus = useMatchSocket(id, startSeq, dispatch, handleWicket);

  // Persist lightweight offline scorecard snapshot (last ~50 balls)
  useEffect(() => {
    if (!state.loaded || !state.score) return;
    writeCache(id, {
      match: state.match,
      score: state.score,
      balls: state.balls.slice(-50),
      updatedAt: Date.now(),
    });
  }, [id, state.loaded, state.match, state.score, state.balls]);

  const lastBall = state.balls.at(-1) ?? null;
  const recentBalls = state.balls.slice(-6);
  const showOfflineBanner = socketStatus === "offline" || offlineInfo !== null;
  const offlineTime = formatUpdatedTime(offlineInfo?.updatedAt);

  return (
    <div className="page">
      <h1 className="visually-hidden">
        {state.match ? `${state.match.teamA} vs ${state.match.teamB}` : `Match ${id}`}
      </h1>

      {showOfflineBanner ? (
        <div className="offline-banner" role="status" aria-live="polite">
          Offline{offlineTime ? `. Last updated ${offlineTime}` : ". Showing last known score."}
        </div>
      ) : null}

      {loadError && !state.loaded ? (
        <section className="card" style={{ marginBottom: 16 }}>
          <ErrorState
            message={loadError.message || "Could not load match data."}
            onRetry={loadMatch}
          />
        </section>
      ) : null}

      <div className="match-layout">
        <div className="match-primary">
          <div className="scoreboard-sticky">
            <Scoreboard
              match={state.match}
              score={state.score}
              status={socketStatus}
              recent={recentBalls}
              lastWicketAnnouncement={wicketText}
              notificationsSupported={notificationsSupported}
              notificationsEnabled={notificationsEnabled}
              onToggleNotifications={toggleNotifications}
            />
          </div>

          <AdminPanel matchId={id} />

          <Tabs tabs={TABS} active={activeTab} onChange={setActiveTab} />

          <div
            role="tabpanel"
            id="panel-feed"
            aria-labelledby="tab-feed"
            className={`desktop-primary-panel ${activeTab === "feed" ? "" : "panel-hidden"}`}
          >
            <BallFeed
              balls={state.balls}
              commentary={state.commentary}
              loaded={state.loaded}
              error={loadError}
              onRetry={loadMatch}
            />
          </div>
        </div>

        <div className="match-secondary desktop-secondary-stack">
          <div
            role="tabpanel"
            id="panel-predict"
            aria-labelledby="tab-predict"
            className={activeTab === "predict" ? "" : "panel-hidden"}
          >
            <Predictions matchId={id} last={lastBall} />
          </div>

          <div
            role="tabpanel"
            id="panel-board"
            aria-labelledby="tab-board"
            className={activeTab === "board" ? "" : "panel-hidden"}
          >
            <Leaderboard
              entries={state.leaderboard}
              loaded={state.leaderboardLoaded}
              error={leaderboardError}
              onRetry={loadLeaderboard}
            />
          </div>

          <div
            role="tabpanel"
            id="panel-chat"
            aria-labelledby="tab-chat"
            className={activeTab === "chat" ? "" : "panel-hidden"}
          >
            <Chat
              matchId={id}
              messages={state.chat}
              loaded={state.chatLoaded}
              error={chatError}
              onRetry={loadChat}
            />
          </div>

          <div
            role="tabpanel"
            id="panel-ask"
            aria-labelledby="tab-ask"
            className={activeTab === "ask" ? "" : "panel-hidden"}
          >
            <AskMatch matchId={id} />
          </div>
        </div>
      </div>
    </div>
  );
}
