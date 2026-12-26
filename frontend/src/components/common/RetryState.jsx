import Icon from '../Icon';
import { getApiErrorMessage } from '../../utils/getApiErrorMessage';

export default function RetryState({
  error,
  onRetry,
  isRetrying = false,
  title = 'Unable to load data',
  retryLabel = 'Retry',
  compact = false,
}) {
  const message = getApiErrorMessage(error);

  if (compact) {
    return (
      <div
        className="alert flex flex-wrap items-center justify-between gap-3"
        role="alert"
      >
        <div className="flex items-center gap-2">
          <Icon name="shield" size={18} />
          <span>{message}</span>
        </div>
        {typeof onRetry === 'function' && (
          <button
            type="button"
            className="button button-secondary button-small"
            onClick={onRetry}
            disabled={isRetrying}
          >
            <Icon name="refresh" size={14} />
            {isRetrying ? 'Retrying...' : retryLabel}
          </button>
        )}
      </div>
    );
  }

  return (
    <div className="panel" role="alert">
      <div className="empty-state">
        <div className="empty-icon" aria-hidden="true">
          <Icon name="shield" size={30} />
        </div>
        <h3>{title}</h3>
        <p>{message}</p>
        {typeof onRetry === 'function' && (
          <button
            type="button"
            className="button button-primary mt-5"
            onClick={onRetry}
            disabled={isRetrying}
          >
            <Icon name="refresh" size={16} />
            {isRetrying ? 'Retrying...' : retryLabel}
          </button>
        )}
      </div>
    </div>
  );
}
