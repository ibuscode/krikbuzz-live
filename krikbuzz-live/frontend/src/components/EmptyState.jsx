function Illustration({ icon }) {
  if (icon === "stumps") {
    return (
      <svg
        width="44"
        height="44"
        viewBox="0 0 48 48"
        fill="none"
        className="empty-illustration"
        aria-hidden="true"
      >
        <rect x="13" y="10" width="4" height="32" rx="2" stroke="currentColor" strokeWidth="2.5" />
        <rect x="22" y="10" width="4" height="32" rx="2" stroke="currentColor" strokeWidth="2.5" />
        <rect x="31" y="10" width="4" height="32" rx="2" stroke="currentColor" strokeWidth="2.5" />
        <path d="M12 10h11M25 10h11" stroke="#f5b800" strokeWidth="3" strokeLinecap="round" />
      </svg>
    );
  }
  if (icon === "trophy") {
    return (
      <svg
        width="44"
        height="44"
        viewBox="0 0 48 48"
        fill="none"
        className="empty-illustration"
        aria-hidden="true"
      >
        <path d="M16 10h16v12a8 8 0 0 1-16 0V10Z" stroke="currentColor" strokeWidth="2.5" />
        <path d="M16 14h-5a4 4 0 0 0 4 6M32 14h5a4 4 0 0 1-4 6" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" />
        <path d="M24 30v7M17 37h14" stroke="#f5b800" strokeWidth="3" strokeLinecap="round" />
      </svg>
    );
  }
  if (icon === "chat") {
    return (
      <svg
        width="44"
        height="44"
        viewBox="0 0 48 48"
        fill="none"
        className="empty-illustration"
        aria-hidden="true"
      >
        <path
          d="M10 12h28a4 4 0 0 1 4 4v14a4 4 0 0 1-4 4H22l-8 7v-7h-4a4 4 0 0 1-4-4V16a4 4 0 0 1 4-4Z"
          stroke="currentColor"
          strokeWidth="2.5"
          strokeLinejoin="round"
        />
        <circle cx="18" cy="23" r="2" fill="currentColor" />
        <circle cx="24" cy="23" r="2" fill="currentColor" />
        <circle cx="30" cy="23" r="2" fill="currentColor" />
      </svg>
    );
  }
  return (
    <svg
      width="44"
      height="44"
      viewBox="0 0 48 48"
      fill="none"
      className="empty-illustration"
      aria-hidden="true"
    >
      <circle cx="24" cy="24" r="15" stroke="currentColor" strokeWidth="2.5" />
      <path d="M13 15c7 6 15 12 22 18" stroke="#d92d20" strokeWidth="2.5" strokeLinecap="round" strokeDasharray="3 3" />
    </svg>
  );
}

export default function EmptyState({ title, description, action, icon = "ball" }) {
  return (
    <div className="empty-state">
      <Illustration icon={icon} />
      <h3>{title}</h3>
      {description ? <p>{description}</p> : null}
      {action ? <div style={{ marginTop: 8 }}>{action}</div> : null}
    </div>
  );
}
