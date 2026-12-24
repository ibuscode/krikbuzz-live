export default function Spinner({ label = "Loading..." }) {
  return (
    <span role="status" aria-live="polite" style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
      <span className="spinner" aria-hidden="true" />
      <span>{label}</span>
    </span>
  );
}
