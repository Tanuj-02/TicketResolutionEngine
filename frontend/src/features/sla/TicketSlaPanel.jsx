import { useEffect, useState } from 'react';
import { useTicketSlaQuery } from '../../app/api';
import { Alert, Loading } from '../../components/UI';
import Icon from '../../components/Icon';
import {
  formatLocalDateTime,
  formatRemainingDuration,
  parseUtcInstant,
} from './slaHelpers';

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

  const hasDueAt = parseUtcInstant(sla?.dueAt) !== null;

  useEffect(() => {
    if (controlledNowMs !== undefined || !hasDueAt) {
      return undefined;
    }

    const timer = window.setInterval(() => {
      setTickNowMs(Date.now());
    }, 30000);

    return () => window.clearInterval(timer);
  }, [controlledNowMs, hasDueAt]);

  if (!hasValidTicketId) {
    return null;
  }

  return (
    <section className="panel" aria-labelledby="ticket-sla-heading">
      <div className="flex items-center justify-between gap-2">
        <h2 id="ticket-sla-heading" className="flex items-center gap-2">
          <Icon name="clock" size={18} />
          SLA deadline
        </h2>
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
      ) : !sla || !hasDueAt ? (
        <p className="field-hint mt-3">
          SLA deadline is not yet available for this ticket.
        </p>
      ) : (
        <dl className="ticket-metadata mt-3">
          <div>
            <dt>Due</dt>
            <dd>
              <span>{formatLocalDateTime(sla.dueAt)}</span>
            </dd>
          </div>
          <div>
            <dt>Time</dt>
            <dd>
              <span>{formatRemainingDuration(sla.dueAt, effectiveNowMs)}</span>
            </dd>
          </div>
          {sla.priority && (
            <div>
              <dt>Policy priority</dt>
              <dd>{sla.priority}</dd>
            </div>
          )}
        </dl>
      )}
    </section>
  );
}
