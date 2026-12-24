import { useEffect, useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { MessageCircle, Send, ArrowDown } from "lucide-react";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { useCountdown } from "../hooks/useCountdown";
import EmptyState from "./EmptyState";
import ErrorState from "./ErrorState";
import Spinner from "./Spinner";

const MAX_LEN = 500;

function avatarHue(name = "Fan") {
  return [...name].reduce((h, c) => (h * 31 + c.charCodeAt(0)) % 360, 0);
}

function formatTime(iso) {
  if (!iso) return "";
  try {
    return new Date(iso).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  } catch {
    return "";
  }
}

export default function Chat({ matchId, messages = [], loaded = false, error = null, onRetry }) {
  const { token, user } = useAuth();
  const location = useLocation();
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [noticeKind, setNoticeKind] = useState("error");
  const [hasUnread, setHasUnread] = useState(false);
  const { remaining: cooldown, start: startCountdown } = useCountdown();

  const logRef = useRef(null);
  const atBottomRef = useRef(true);
  const prevCountRef = useRef(0);

  const handleScroll = () => {
    const el = logRef.current;
    if (!el) return;
    const distance = el.scrollHeight - el.scrollTop - el.clientHeight;
    const isBottom = distance < 40;
    atBottomRef.current = isBottom;
    if (isBottom) setHasUnread(false);
  };

  const scrollToBottom = () => {
    const el = logRef.current;
    if (!el) return;
    el.scrollTop = el.scrollHeight;
    atBottomRef.current = true;
    setHasUnread(false);
  };

  useEffect(() => {
    if (messages.length > prevCountRef.current) {
      if (atBottomRef.current) {
        scrollToBottom();
      } else {
        setHasUnread(true);
      }
    }
    prevCountRef.current = messages.length;
  }, [messages.length]);

  async function send(e) {
    e?.preventDefault();
    const body = text.trim();
    if (!body || busy || cooldown > 0 || !token) return;
    setBusy(true);
    setNotice("");
    try {
      await api(`/matches/${matchId}/chat`, {
        method: "POST",
        token,
        body: { text: body },
      });
      setText("");
    } catch (err) {
      if (err.status === 429) {
        startCountdown(err.retryAfter ?? 10);
      } else if (err.status === 422) {
        setNoticeKind("warn");
        setNotice("Your message was blocked by moderation. Please keep it friendly.");
      } else if (err.status === 401) {
        setNoticeKind("info");
        setNotice("Log in to join the chat.");
      } else {
        setNoticeKind("error");
        setNotice("Could not send. Try again.");
      }
    } finally {
      setBusy(false);
    }
  }

  function handleKeyDown(e) {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      send();
    }
  }

  return (
    <section className="card chat-wrap" aria-label="Fan chat">
      <div className="card-title">
        <h2>
          <MessageCircle size={18} className="card-title-icon" aria-hidden="true" />
          Fan chat
        </h2>
        <span className="card-pill">{messages.length}</span>
      </div>

      {error ? (
        <ErrorState message={error.message || "Could not load chat."} onRetry={onRetry} />
      ) : (
        <div className="chat-log-container">
          <div
            ref={logRef}
            className="chat-log"
            role="log"
            aria-live="polite"
            aria-label="Chat messages"
            onScroll={handleScroll}
          >
            {!loaded ? (
              <div style={{ margin: "auto" }}>
                <Spinner label="Loading messages..." />
              </div>
            ) : messages.length === 0 ? (
              <EmptyState
                icon="chat"
                title="Be the first to cheer"
                description="Share your reaction to every boundary and wicket."
              />
            ) : (
              messages.map((m) => {
                const sender = m.name ?? m.user ?? "Fan";
                const isMe = user && (m.userId === user.id || sender === user.name);
                return (
                  <div key={m.id} className={`chat-row${isMe ? " chat-row--mine" : ""}`}>
                    {!isMe ? (
                      <span
                        className="chat-avatar"
                        style={{ background: `hsl(${avatarHue(sender)} 55% 38%)` }}
                        aria-hidden="true"
                      >
                        {sender[0]?.toUpperCase() || "F"}
                      </span>
                    ) : null}
                    <article className={`chat-bubble${isMe ? " chat-bubble--mine" : ""}`}>
                      <div className="chat-bubble-meta">
                        <span className="chat-bubble-name">
                          {sender}
                          {isMe ? " (you)" : ""}
                        </span>
                        <time className="chat-bubble-time" dateTime={m.createdAt}>
                          {formatTime(m.createdAt)}
                        </time>
                      </div>
                      <p className="chat-bubble-text">{m.text}</p>
                    </article>
                  </div>
                );
              })
            )}
          </div>

          {hasUnread ? (
            <button
              type="button"
              className="btn btn-sm btn-primary chat-new-pill"
              onClick={scrollToBottom}
            >
              <ArrowDown size={14} aria-hidden="true" />
              New messages
            </button>
          ) : null}
        </div>
      )}

      {!token ? (
        <p className="muted" style={{ marginBottom: 0, fontSize: "0.9rem" }}>
          <Link to="/login" state={{ from: location }}>
            Log in to join the chat
          </Link>
          . Reading is open to everyone.
        </p>
      ) : (
        <form className="form-stack" onSubmit={send}>
          <div className="field">
            <label htmlFor={`chat-input-${matchId}`} className="visually-hidden">
              Chat message
            </label>
            <textarea
              id={`chat-input-${matchId}`}
              className="textarea"
              placeholder="Say something about the match..."
              maxLength={MAX_LEN}
              value={text}
              onChange={(e) => setText(e.target.value)}
              onKeyDown={handleKeyDown}
              aria-describedby={`chat-count-${matchId}`}
            />
          </div>

          <div className="chat-footer">
            <span id={`chat-count-${matchId}`} className="char-count">
              {text.length}/{MAX_LEN}
            </span>
            <button
              type="submit"
              className="btn btn-primary btn-sm"
              disabled={busy || cooldown > 0 || !text.trim()}
            >
              {busy ? (
                <Spinner label="Sending..." />
              ) : cooldown > 0 ? (
                `Wait ${cooldown}s`
              ) : (
                <>
                  <Send size={14} aria-hidden="true" />
                  Send
                </>
              )}
            </button>
          </div>

          {cooldown > 0 ? (
            <p className="alert alert-warn notice-slide" role="status" style={{ marginBottom: 0 }}>
              Slow down, you can send again in {cooldown} s.
            </p>
          ) : null}

          {notice ? (
            <p
              className={`alert alert-${noticeKind} notice-slide`}
              role="alert"
              style={{ marginBottom: 0 }}
            >
              {notice}
            </p>
          ) : null}
        </form>
      )}
    </section>
  );
}
