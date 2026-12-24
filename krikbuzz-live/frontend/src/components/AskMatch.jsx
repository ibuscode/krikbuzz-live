import { useState, useRef } from "react";
import { Link, useLocation } from "react-router-dom";
import { Sparkles, Mic, MicOff, Volume2, ShieldCheck, Send } from "lucide-react";
import { api } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { useTypewriter } from "../hooks/useTypewriter";
import Spinner from "./Spinner";

const SUGGESTIONS = [
  "Who is the top scorer?",
  "How many wickets have fallen?",
  "What is the current run rate?",
  "Who will win the World Cup?",
];

export default function AskMatch({ matchId }) {
  const { token } = useAuth();
  const location = useLocation();
  const [question, setQuestion] = useState("");
  const [status, setStatus] = useState("idle");
  const [answer, setAnswer] = useState("");
  const [lastAsked, setLastAsked] = useState("");
  const [error, setError] = useState("");
  const [history, setHistory] = useState([]);
  const [listening, setListening] = useState(false);
  const recognitionRef = useRef(null);

  const typedAnswer = useTypewriter(status === "done" ? answer : "", 28);

  const SpeechRecognition =
    typeof window !== "undefined"
      ? window.SpeechRecognition || window.webkitSpeechRecognition
      : null;
  const canSpeak = typeof window !== "undefined" && "speechSynthesis" in window;

  async function ask(rawQuestion) {
    const q = (rawQuestion ?? question).trim();
    if (!q || !token || status === "loading") return;
    setQuestion(q);
    setLastAsked(q);
    setStatus("loading");
    setAnswer("");
    setError("");
    try {
      const data = await api(`/matches/${matchId}/ask`, {
        method: "POST",
        token,
        body: { question: q },
      });
      const text = data?.answer ?? "";
      setAnswer(text);
      setStatus("done");
      setHistory((prev) => [{ id: Date.now(), question: q, answer: text }, ...prev].slice(0, 5));
    } catch (e) {
      setError(e.message || "Could not get an answer right now.");
      setStatus("error");
    }
  }

  function handleSubmit(e) {
    e.preventDefault();
    ask(question);
  }

  function startVoice() {
    if (!SpeechRecognition) return;
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }
    const recognition = new SpeechRecognition();
    recognition.lang = "en-US";
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    recognitionRef.current = recognition;
    setListening(true);
    recognition.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript ?? "";
      if (transcript) {
        setQuestion(transcript);
        ask(transcript);
      }
    };
    recognition.onerror = () => setListening(false);
    recognition.onend = () => setListening(false);
    recognition.start();
  }

  function speakAnswer(text) {
    if (!canSpeak || !text) return;
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(new SpeechSynthesisUtterance(text));
  }

  return (
    <section className="card" aria-label="Ask the match">
      <div className="card-title">
        <h2>
          <Sparkles size={18} className="card-title-icon" aria-hidden="true" />
          Ask the match
        </h2>
      </div>

      {!token ? (
        <p className="muted" style={{ marginBottom: 0 }}>
          <Link to="/login" state={{ from: location }}>
            Log in to ask
          </Link>{" "}
          questions grounded strictly in this match&apos;s data.
        </p>
      ) : (
        <>
          {history.length === 0 ? (
            <div className="suggestion-chips" aria-label="Suggested questions">
              {SUGGESTIONS.map((s, idx) => (
                <button
                  key={s}
                  type="button"
                  className="chip-btn"
                  style={{ animationDelay: `${idx * 60}ms` }}
                  disabled={status === "loading"}
                  onClick={() => ask(s)}
                >
                  {s}
                </button>
              ))}
            </div>
          ) : null}

          <form className="form-stack" onSubmit={handleSubmit}>
            <div className="field">
              <label htmlFor={`ask-input-${matchId}`}>Your question</label>
              <div className="ask-input-row">
                <input
                  id={`ask-input-${matchId}`}
                  type="text"
                  className="input"
                  maxLength={300}
                  placeholder="Ask about scores, batters, wickets..."
                  value={question}
                  onChange={(e) => setQuestion(e.target.value)}
                />
                {SpeechRecognition ? (
                  <button
                    type="button"
                    className={`btn btn-sm mic-btn${listening ? " mic-btn--listening" : ""}`}
                    onClick={startVoice}
                    aria-pressed={listening}
                    aria-label={listening ? "Stop voice input" : "Ask by voice"}
                    title={listening ? "Stop listening" : "Voice input"}
                  >
                    {listening ? (
                      <MicOff size={18} aria-hidden="true" />
                    ) : (
                      <Mic size={18} aria-hidden="true" />
                    )}
                  </button>
                ) : null}
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={status === "loading" || !question.trim()}
                >
                  <Send size={15} aria-hidden="true" />
                  <span>Ask</span>
                </button>
              </div>
            </div>
          </form>

          {status === "loading" ? (
            <div className="ask-answer" role="status" aria-live="polite">
              <Spinner label="Thinking..." />
            </div>
          ) : null}

          {status === "done" && answer ? (
            <div className="ask-answer">
              <p
                aria-hidden="true"
                style={{ margin: "0 0 8px", whiteSpace: "pre-wrap", wordBreak: "break-word" }}
              >
                {typedAnswer}
              </p>
              <p className="visually-hidden" role="status" aria-live="polite">
                {answer}
              </p>
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: 8,
                  flexWrap: "wrap",
                }}
              >
                <span className="ask-source-label">
                  <ShieldCheck size={14} aria-hidden="true" />
                  Answered from match data
                </span>
                {canSpeak ? (
                  <button
                    type="button"
                    className="btn btn-sm btn-ghost"
                    onClick={() => speakAnswer(answer)}
                  >
                    <Volume2 size={15} aria-hidden="true" />
                    Read aloud
                  </button>
                ) : null}
              </div>
            </div>
          ) : null}

          {status === "error" ? (
            <div className="alert alert-error error-state" role="alert" style={{ marginTop: 12 }}>
              <span>{error}</span>
              <button type="button" className="btn btn-sm" onClick={() => ask(lastAsked)}>
                Retry
              </button>
            </div>
          ) : null}

          {history.length > 1 ? (
            <ul className="ask-history" aria-label="Recent questions">
              {history.slice(1).map((item) => (
                <li key={item.id} className="ask-history-item">
                  <p className="ask-q">{item.question}</p>
                  <p className="ask-a">{item.answer}</p>
                </li>
              ))}
            </ul>
          ) : null}
        </>
      )}
    </section>
  );
}
