export default function ErrorState({ message = "Something went wrong.", onRetry }) {
  return (
    <div className="alert alert-error error-state" role="alert">
      <span>{message}</span>
      {onRetry ? (
        <button type="button" className="btn btn-sm" onClick={onRetry}>
          Retry
        </button>
      ) : null}
    </div>
  );
}
