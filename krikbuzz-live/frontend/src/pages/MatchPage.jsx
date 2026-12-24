import { lazy, Suspense, useEffect, useMemo, useReducer, useState, useCallback, useRef } from "react";
import { useParams } from "react-router-dom";
import { BarChart3, WifiOff } from "lucide-react";
import { toast } from "sonner";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { initialMatch, matchReducer } from "../context/matchReducer";
import { useMatchSocket } from "../hooks/useMatchSocket";
import { useSwipe } from "../hooks/useSwipe";
import { runsPerOver } from "../lib/overs";
import { celebrate, celebrateRankOne } from "../lib/moments";
import Scoreboard from "../components/Scoreboard";
import BallFeed from "../components/BallFeed";
import Predictions from "../components/Predictions";
import Leaderboard from "../components/Leaderboard";
import Chat from "../components/Chat";
import AskMatch from "../components/AskMatch";
import AdminPanel from "../components/AdminPanel";
import Tabs from "../components/Tabs";
import ConnectionStatus from "../components/ConnectionStatus";
import ErrorState from "../components/ErrorState";

const RunsChart = lazy(() => import("../components/RunsChart"));

const TABS = [
  { id: "feed", label: "Live" },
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
  const { user } = useAuth();
  const [state, dispatch] = useReducer(matchReducer, initialMatch);
  const [startSeq, setStartSeq] = useState(null);
  const [activeTab, setActiveTab] = useState("feed");
  const [loadError, setLoadError] = useState(null);
  const [leaderboardError, setLeaderboardError] = useState(null);
  const [chatError, setChatError] = useState(null);
  const [offlineInfo, setOfflineInfo] = useState(null);
  const [wicketText, setWicketText] = useState("");
  const [notificationsEnabled, setNotificationsEnabled] = useState(false);
  const [compactScore, setCompactScore] = useState(false);

  const heroRef = useRef(null);
  const seenSeqRef = useRef(null);
  const prevPointsRef = useRef(null);
  const prevSocketRef = useRef("connecting");
  const reconnectToastId = useRef(null);

  const notificationsSupported =
    typeof window !== "undefined" && "Notification" in window;
  const notificationsRef = useRef(false);

  useEffect(() => {
    notificationsRef.current = notificationsEnabled;
  }, [notificationsEnabled]);

  // Sticky mini scoreboard via IntersectionObserver (no scroll listeners)
  useEffect(() => {
    const el = heroRef.current;
    if (!el || typeof IntersectionObserver === "undefined") {
      setCompactScore(false);
      return;
    }
    const io = new IntersectionObserver(
      ([entry]) => setCompactScore(!entry.isIntersecting),
      { threshold: 0 }
    );
    io.observe(el);
    return () => io.disconnect();
  }, [state.score !== null]);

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
      toast.info("Wicket alerts turned off");
      return;
    }
    if (Notification.permission === "granted") {
      setNotificationsEnabled(true);
      toast.success("Wicket alerts turned on");
      return;
    }
    if (Notification.permission !== "denied") {
      const permission = await Notification.requestPermission();
      if (permission === "granted") {
        setNotificationsEnabled(true);
        toast.success("Wicket alerts turned on");
      }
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
      const seq = balls?.at(-1)?.seq ?? match?.lastSeq ?? from;
      seenSeqRef.current = seq;
      setStartSeq(seq);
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
    seenSeqRef.current = null;
    prevPointsRef.current = null;
    loadMatch();
    loadLeaderboard();
    loadChat();
  }, [id, loadMatch, loadLeaderboard, loadChat]);

  const socketStatus = useMatchSocket(id, startSeq, dispatch, handleWicket);

  // Toast feedback on disconnect / reconnect recovery
  useEffect(() => {
    const prev = prevSocketRef.current;
    if (socketStatus === "reconnecting" && prev !== "reconnecting") {
      reconnectToastId.current = toast.warning("Reconnecting...", { duration: Infinity });
    } else if (socketStatus === "live" && (prev === "reconnecting" || prev === "offline")) {
      if (reconnectToastId.current != null) {
        toast.dismiss(reconnectToastId.current);
        reconnectToastId.current = null;
      }
      toast.success("Back online, caught up", { duration: 2200 });
    }
    prevSocketRef.current = socketStatus;
  }, [socketStatus]);

  // Replay-guarded boundary/wicket celebrations (latest ball only)
  const lastBall = state.balls.at(-1) ?? null;
  useEffect(() => {
    if (!lastBall || seenSeqRef.current === null) return;
    if (lastBall.seq <= seenSeqRef.current) return;
    seenSeqRef.current = lastBall.seq;
    celebrate(lastBall);
  }, [lastBall?.seq]);

  // Points earned toast & rank-1 celebration
  const myEntry = useMemo(
    () =>
      user
        ? state.leaderboard.find((r) => r.userId === user.id || r.name === user.name) ?? null
        : null,
    [state.leaderboard, user]
  );

  useEffect(() => {
    if (!myEntry) return;
    if (prevPointsRef.current !== null && myEntry.points > prevPointsRef.current) {
      const gained = myEntry.points - prevPointsRef.current;
      toast.success(`+${gained} points`);
      if (myEntry.rank === 1) {
        celebrateRankOne();
      }
    }
    prevPointsRef.current = myEntry.points;
  }, [myEntry]);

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

  const recentBalls = state.balls.slice(-6);
  const activeInnings = lastBall?.innings ?? state.match?.innings;
  const chartData = useMemo(
    () => runsPerOver(state.balls, activeInnings),
    [state.balls, activeInnings]
  );

  const showOfflineBanner = socketStatus === "offline" || offlineInfo !== null;
  const offlineTime = formatUpdatedTime(offlineInfo?.updatedAt);

  const stepTab = useCallback((delta) => {
    setActiveTab((current) => {
      const idx = TABS.findIndex((t) => t.id === current);
      if (idx === -1) return current;
      return TABS[(idx + delta + TABS.length) % TABS.length].id;
    });
  }, []);

  const swipeHandlers = useSwipe(
    () => stepTab(1),
    () => stepTab(-1)
  );

  const batting = state.match?.battingTeam || state.match?.teamA || "";
  const bowling = state.match?.bowlingTeam || state.match?.teamB || "";
  const shortTeams = batting && bowling ? `${batting} v ${bowling}` : "Live Match";

  return (
    <div className="page" {...swipeHandlers}>
      <h1 className="visually-hidden">
        {state.match ? `${state.match.teamA} vs ${state.match.teamB}` : `Match ${id}`}
      </h1>

      {compactScore && state.score ? (
        <div className="mini-score" role="status" aria-label="Compact scoreboard">
          <div className="mini-score-left">
            <span className="mini-score-teams">{shortTeams}</span>
            <span className="mini-score-num">
              {state.score.runs}/{state.score.wickets}
            </span>
            <span className="mini-score-meta">{state.score.overs} ov</span>
          </div>
          <ConnectionStatus status={socketStatus} />
        </div>
      ) : null}

      {showOfflineBanner ? (
        <div className="status-banner" role="status" aria-live="polite">
          <WifiOff size={18} aria-hidden="true" />
          <span>
            Offline{offlineTime ? `. Last updated ${offlineTime}` : ". Showing last known score."}
          </span>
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
          <Scoreboard
            match={state.match}
            score={state.score}
            status={socketStatus}
            recent={recentBalls}
            balls={state.balls}
            lastWicketAnnouncement={wicketText}
            notificationsSupported={notificationsSupported}
            notificationsEnabled={notificationsEnabled}
            onToggleNotifications={toggleNotifications}
            heroRef={heroRef}
          />

          <AdminPanel matchId={id} />

          <div
            role="tabpanel"
            id="panel-feed"
            aria-labelledby="tab-feed"
            className={`desktop-primary-panel ${activeTab === "feed" ? "" : "panel-hidden"}`}
            style={{ display: activeTab === "feed" ? "grid" : undefined, gap: 16 }}
          >
            {state.loaded && chartData.length > 0 ? (
              <section className="card" aria-label="Runs per over chart" style={{ marginBottom: 16 }}>
                <div className="card-title">
                  <h2>
                    <BarChart3 size={18} className="card-title-icon" aria-hidden="true" />
                    Runs per over
                  </h2>
                  <span className="card-pill">Innings {activeInnings ?? 1}</span>
                </div>
                <Suspense fallback={<div className="skeleton skeleton-chart" />}>
                  <RunsChart data={chartData} />
                </Suspense>
              </section>
            ) : null}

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
            <Predictions matchId={id} last={lastBall} myEntry={myEntry} />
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

      <Tabs tabs={TABS} active={activeTab} onChange={setActiveTab} />
    </div>
  );
}
