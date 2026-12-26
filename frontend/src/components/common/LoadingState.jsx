export default function LoadingState({
  message = 'Loading…',
  subtext,
  skeletonCount = 3,
  compact = false,
}) {
  if (compact) {
    return (
      <div className="loading" role="status" aria-live="polite">
        <span className="spinner" aria-hidden="true" />
        <span>{message}</span>
      </div>
    );
  }

  return (
    <div className="panel" role="status" aria-live="polite" aria-busy="true">
      <div className="loading">
        <span className="spinner" aria-hidden="true" />
        <div>
          <p>{message}</p>
          {subtext && <p className="muted mt-1">{subtext}</p>}
        </div>
      </div>

      {skeletonCount > 0 && (
        <div className="flex flex-col gap-3 px-6 pb-6" aria-hidden="true">
          {Array.from({ length: skeletonCount }).map((_, index) => (
            <div
              key={index}
              className="h-16 rounded-lg border border-(--line) bg-(--soft) animate-pulse"
            />
          ))}
        </div>
      )}
    </div>
  );
}
