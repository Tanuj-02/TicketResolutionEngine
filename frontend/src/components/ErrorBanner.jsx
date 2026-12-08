export function ErrorBanner({ error, onDismiss, className = '' }) {
  if (!error) return null;

  const message = typeof error === 'string' ? error : error.message;
  const details =
    typeof error === 'object' && error !== null && error.details && typeof error.details === 'object'
      ? Object.entries(error.details)
      : [];

  return (
    <div
      role="alert"
      className={`rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800 ${className}`}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="space-y-1">
          <p className="font-medium">{message}</p>
          {details.length > 0 && (
            <ul className="list-disc pl-5 text-xs text-red-700 space-y-0.5">
              {details.map(([field, msg]) => (
                <li key={field}>
                  <span className="font-semibold capitalize">{field}:</span> {msg}
                </li>
              ))}
            </ul>
          )}
        </div>
        {onDismiss && (
          <button
            type="button"
            onClick={onDismiss}
            className="text-red-500 hover:text-red-700 font-medium text-xs shrink-0 cursor-pointer"
            aria-label="Dismiss error"
          >
            Dismiss
          </button>
        )}
      </div>
    </div>
  );
}
