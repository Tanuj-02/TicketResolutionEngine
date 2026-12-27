import { useEffect, useState } from 'react';
import { useTicketSlaQuery } from '../../app/api';
import { Alert, Loading } from '../../components/UI';
import Icon from '../../components/Icon';
import {
  deriveSlaState,
  formatLocalDateTime,
  formatRemainingDuration,
  parseUtcInstant,
} from './slaHelpers';

const STATE_STYLES = {
  ON_TRACK: {
    icon: 'check',
    className: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
  DUE_SOON: {
    icon: 'clock',
    className: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  BREACHED: {
    icon: 'shield',
    className: 'bg-red-50 text-red-800 border-red-200',
  },
  RESOLVED: {
    icon: 'check',
    className: 'bg-slate-100 text-slate-800 border-slate-200',
  },
};

export default function TicketSlaPanel({ ticket, nowMs: controlledNowMs }) {
  const hasValidTicketId =
    typeof ticket?.id === 'number' && Number.isInteger(ticket.id) && ticket.id > 0;

  const {
    data: sla,
    isLoading,
    isFetching,
    error,
    refetch,
  } = useTicketSlaQuery(ticket?.id, { skip: !hasValidTicketId });

  const [tickNowMs, setTickNowMs] = useState(() => Date.now());
  const effectiveNowMs = controlledNowMs ?? tickNowMs;

  const slaState = deriveSlaState(sla, ticket?.status, effectiveNowMs);
  const hasDueAt = parseUtcInstant(sla?.dueAt) !== null;
  const hasWarnAt = parseUtcInstant(sla?.warnAt) !== null;
  const hasResolvedAt = parseUtcInstant(sla?.resolvedAt) !== null;
  const shouldTick = controlledNowMs === undefined && hasDueAt && slaState.isCountdownActive;

  useEffect(() => {
    if (!shouldTick) {
      return undefined;
    }

    const timer = window.setInterval(() => {
      setTickNowMs(Date.now());
    }, 30000);

    return () => window.clearInterval(timer);
  }, [shouldTick]);

  if (!hasValidTicketId) {
    return null;
  }

  const badgeStyle = STATE_STYLES[slaState.key] || null;

  return (
    <section className="panel" aria-labelledby="ticket-sla-heading">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 id="ticket-sla-heading" className="flex items-center gap-2">
          <Icon name="clock" size={18} />
          SLA status
        </h2>
        {!isLoading && !error && badgeStyle && (
          <span
            className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${badgeStyle.className}`}
          >
            <Icon name={badgeStyle.icon} size={13} />
            {slaState.label}
          </span>
        )}
      </div>

      {isLoading ? (
        <div className="mt-3">
          <Loading text="Loading SLA details…" />
        </div>
      ) : error?.status === 404 ? (
        <p className="field-hint mt-3">
          No SLA record is available for this ticket yet.
        </p>
      ) : error?.status === 403 ? (
        <div className="mt-3">
          <Alert>You do not have permission to view SLA details for this ticket.</Alert>
        </div>
      ) : error ? (
        <div className="mt-3">
          <Alert error={error} />
          <button
            type="button"
            className="button button-secondary button-small mt-3"
            onClick={refetch}
            disabled={isFetching}
          >
            <Icon name="refresh" size={14} />
            {isFetching ? 'Retrying…' : 'Retry SLA'}
          </button>
        </div>
      ) : !sla ? (
        <p className="field-hint mt-3">
          SLA deadline is not yet available for this ticket.
        </p>
      ) : slaState.key === 'UNAVAILABLE' ? (
        <p className="field-hint mt-3">
          SLA deadline is pending creation for this ticket.
        </p>
      ) : (
        <div className="mt-3">
          {slaState.isProvisional && (
            <p className="info-note mb-3 text-xs" role="status">
              Provisional status based on current time. Awaiting persisted backend alert update.
            </p>
          )}

          {slaState.key === 'RESOLVED' && (
            <p
              className="mb-3 rounded-md border border-(--line) bg-(--soft) px-3 py-2 text-sm font-medium"
              role="status"
            >
              {slaState.outcomeLabel}
            </p>
          )}

          <dl className="ticket-metadata">
            {hasDueAt && (
              <div>
                <dt>Due</dt>
                <dd>{formatLocalDateTime(sla.dueAt)}</dd>
              </div>
            )}

            {slaState.isCountdownActive && hasDueAt && (
              <div>
                <dt>Time</dt>
                <dd>{formatRemainingDuration(sla.dueAt, effectiveNowMs)}</dd>
              </div>
            )}

            {hasResolvedAt && (
              <div>
                <dt>Resolved</dt>
                <dd>{formatLocalDateTime(sla.resolvedAt)}</dd>
              </div>
            )}

            {slaState.isCountdownActive && hasWarnAt && (
              <div>
                <dt>Warning threshold</dt>
                <dd>{formatLocalDateTime(sla.warnAt)}</dd>
              </div>
            )}

            {slaState.warningAlert?.triggeredAt && (
              <div>
                <dt>Warning recorded</dt>
                <dd>{formatLocalDateTime(slaState.warningAlert.triggeredAt)}</dd>
              </div>
            )}

            {slaState.breachAlert?.triggeredAt && (
              <div>
                <dt>Breach recorded</dt>
                <dd>{formatLocalDateTime(slaState.breachAlert.triggeredAt)}</dd>
              </div>
            )}

            {sla.priority && (
              <div>
                <dt>Policy priority</dt>
                <dd>{sla.priority}</dd>
              </div>
            )}
          </dl>
        </div>
      )}
    </section>
  );
}
