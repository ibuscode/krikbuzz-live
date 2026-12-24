const STATUS_LABELS = {
  live: "Live",
  connecting: "Connecting...",
  reconnecting: "Reconnecting...",
  offline: "Offline",
};

export default function ConnectionStatus({ status = "connecting" }) {
  const label = STATUS_LABELS[status] ?? "Connecting...";
  const modifier = status in STATUS_LABELS ? status : "connecting";

  return (
    <span className={`conn-badge conn-${modifier}`} role="status" aria-live="polite">
      <span className="conn-dot" aria-hidden="true" />
      <span>{label}</span>
    </span>
  );
}
