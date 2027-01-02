import { useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import {
  useRetryTicketRoutingMutation,
  useTicketQuery,
  useTicketRoutingAttemptsQuery,
  useTicketsQuery,
} from '../../app/api';
import { Alert, Badge, PageTitle } from '../../components/UI';
import EmptyState from '../../components/common/EmptyState';
import LoadingState from '../../components/common/LoadingState';
import RetryState from '../../components/common/RetryState';
import Icon from '../../components/Icon';
import { displayName } from '../../components/format';
import { formatLocalDateTime } from '../sla/slaHelpers';
import {
  formatFailureReason,
  formatRoutingOutcome,
  getRetryEligibility,
} from './routingDiagnosticsHelpers';

const ATTEMPT_PAGE_SIZES = [5, 10, 20];

const OUTCOME_BADGE_CLASSES = {
  SELECTED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  CATEGORY_UNMAPPED: 'bg-amber-50 text-amber-800 border-amber-200',
  NO_SKILL_MATCH: 'bg-amber-50 text-amber-800 border-amber-200',
  OFF_SHIFT: 'bg-slate-100 text-slate-800 border-slate-200',
  AT_CAPACITY: 'bg-red-50 text-red-800 border-red-200',
};

function getOutcomeBadgeClass(outcome) {
  return OUTCOME_BADGE_CLASSES[outcome] || 'bg-slate-100 text-slate-800 border-slate-200';
}

export default function RoutingDiagnostics() {
  const role = useSelector((state) => state.auth.user?.role);
  const [ticketPage, setTicketPage] = useState(0);
  const [ticketStatusFilter, setTicketStatusFilter] = useState('ALL');
  const [lookupInput, setLookupInput] = useState('');
  const [lookupError, setLookupError] = useState('');
  const [selectedTicketId, setSelectedTicketId] = useState(null);
  const [attemptsPage, setAttemptsPage] = useState(0);
  const [attemptsSize, setAttemptsSize] = useState(10);
  const [retryFeedback, setRetryFeedback] = useState(null);
  const [pendingRetryByTicketId, setPendingRetryByTicketId] = useState({});
  const retryInFlightRef = useRef(false);

  const {
    data: ticketsData,
    isLoading: isLoadingTickets,
    isFetching: isFetchingTickets,
    error: ticketsError,
    refetch: refetchTickets,
  } = useTicketsQuery(
    { role, page: ticketPage },
    { skip: role !== 'ADMIN' }
  );

  const tickets = ticketsData?.content || [];
  const totalTicketPages = ticketsData?.totalPages ?? 0;

  const filteredTickets = tickets.filter((ticket) => (
    ticketStatusFilter === 'ALL' || ticket.status === ticketStatusFilter
  ));

  const effectiveTicketId = selectedTicketId ?? filteredTickets[0]?.id ?? tickets[0]?.id ?? null;

  const {
    currentData: ticketDetail,
    isLoading: isLoadingTicketDetail,
    isFetching: isFetchingTicketDetail,
    error: ticketDetailError,
    refetch: refetchTicketDetail,
  } = useTicketQuery(effectiveTicketId, {
    skip: !effectiveTicketId,
  });

  const {
    currentData: attemptsData,
    isLoading: isLoadingAttempts,
    isFetching: isFetchingAttempts,
    error: attemptsError,
    refetch: refetchAttempts,
  } = useTicketRoutingAttemptsQuery(
    { ticketId: effectiveTicketId, page: attemptsPage, size: attemptsSize },
    { skip: !effectiveTicketId }
  );

  const [retryTicketRouting, { isLoading: isRetryingRouting }] =
    useRetryTicketRoutingMutation();

  const rawActiveTicket =
    ticketDetail ||
    tickets.find((ticket) => ticket.id === effectiveTicketId) ||
    null;

  const isLocalRetryPending = Boolean(
    effectiveTicketId && pendingRetryByTicketId[effectiveTicketId]
  );
  const activeTicket = rawActiveTicket
    ? {
        ...rawActiveTicket,
        routingRetryPending:
          rawActiveTicket.routingRetryPending === true || isLocalRetryPending,
      }
    : null;

  const activeFailureReason = formatFailureReason(activeTicket?.assignmentFailureReason);
  const retryEligibility = getRetryEligibility(activeTicket);
  const canAdminRetry = role === 'ADMIN' && activeTicket?.status === 'OPEN' && activeTicket?.assignedAgentId == null;
  const activeRetryFeedback =
    retryFeedback && retryFeedback.ticketId === effectiveTicketId ? retryFeedback : null;

  const attempts = attemptsData?.content || [];
  const totalAttempts = attemptsData?.totalElements ?? 0;
  const totalAttemptPages = attemptsData?.totalPages ?? 0;

  function selectTicket(ticketId) {
    setSelectedTicketId(ticketId);
    setAttemptsPage(0);
    setLookupError('');
  }

  function handleLookupSubmit(event) {
    event.preventDefault();
    const trimmed = lookupInput.trim();
    if (!/^\d+$/.test(trimmed) || Number(trimmed) <= 0) {
      setLookupError('Enter a positive numeric ticket ID.');
      return;
    }
    setLookupError('');
    setSelectedTicketId(Number(trimmed));
    setAttemptsPage(0);
  }

  function clearPendingRetryForTicket(ticketId) {
    setPendingRetryByTicketId((prev) => {
      if (!prev[ticketId]) return prev;
      const next = { ...prev };
      delete next[ticketId];
      return next;
    });
  }

  function handleRefreshDiagnostics() {
    if (!effectiveTicketId) return;
    clearPendingRetryForTicket(effectiveTicketId);
    refetchAttempts();
    refetchTicketDetail();
    refetchTickets();
  }

  async function handleRetryRouting() {
    if (
      role !== 'ADMIN' ||
      !retryEligibility.eligible ||
      !effectiveTicketId ||
      isRetryingRouting ||
      retryInFlightRef.current
    ) {
      return;
    }

    const targetTicketId = effectiveTicketId;
    retryInFlightRef.current = true;
    setRetryFeedback(null);

    try {
      const response = await retryTicketRouting(targetTicketId).unwrap();
      if (response?.routingRetryPending) {
        setPendingRetryByTicketId((prev) => ({
          ...prev,
          [targetTicketId]: true,
        }));
      }

      if (response?.retryAccepted) {
        setRetryFeedback({
          ticketId: targetTicketId,
          type: 'success',
          message: response.retryEventId
            ? `Routing retry queued (Event ${response.retryEventId}).`
            : 'Routing retry queued for automatic assignment.',
          error: null,
        });
      }

      refetchTicketDetail();
      refetchAttempts();
      refetchTickets();
    } catch (error) {
      if (
        error?.status === 409 &&
        typeof error?.data?.message === 'string' &&
        error.data.message.toLowerCase().includes('already pending')
      ) {
        setPendingRetryByTicketId((prev) => ({
          ...prev,
          [targetTicketId]: true,
        }));
      }

      setRetryFeedback({
        ticketId: targetTicketId,
        type: 'error',
        message: '',
        error,
      });

      // Refresh ticket and attempt state so stale retry controls stay in sync with the server.
      refetchTicketDetail();
      refetchAttempts();
      refetchTickets();
    } finally {
      retryInFlightRef.current = false;
    }
  }

  function handleAttemptSizeChange(event) {
    setAttemptsSize(Number(event.target.value));
    setAttemptsPage(0);
  }

  const isLoadingSelectedAttempts =
    Boolean(effectiveTicketId) && (isLoadingAttempts || (isFetchingAttempts && !attemptsData));

  return (
    <>
      <PageTitle
        eyebrow="AUTOMATIC TICKET ROUTING"
        title="Routing diagnostics"
        description="Inspect automatic routing attempt outcomes, unassigned failure reasons, and retry eligibility."
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="panel p-6 lg:col-span-5" aria-labelledby="diagnostics-tickets-heading">
          <div className="ticket-toolbar">
            <div className="flex items-center gap-3">
              <h2 id="diagnostics-tickets-heading">Tickets</h2>
              <span className="count-pill">{ticketsData?.totalElements ?? 0}</span>
            </div>
            <button
              type="button"
              className="icon-button"
              aria-label="Refresh tickets list"
              disabled={isFetchingTickets}
              onClick={refetchTickets}
            >
              <Icon name="refresh" />
            </button>
          </div>

          <form className="admin-form mt-3" onSubmit={handleLookupSubmit} noValidate>
            <label htmlFor="diagnostics-ticket-id-input">Inspect by ticket ID</label>
            <div className="flex gap-2">
              <input
                id="diagnostics-ticket-id-input"
                type="text"
                inputMode="numeric"
                value={lookupInput}
                onChange={(event) => {
                  setLookupInput(event.target.value);
                  setLookupError('');
                }}
                placeholder="e.g. 100"
              />
              <button type="submit" className="button button-secondary button-small">
                Inspect
              </button>
            </div>
            {lookupError && (
              <p className="alert mt-2" role="alert">
                {lookupError}
              </p>
            )}
          </form>

          <div className="admin-form mt-3">
            <label htmlFor="diagnostics-ticket-status-filter">Filter current page status</label>
            <select
              id="diagnostics-ticket-status-filter"
              value={ticketStatusFilter}
              onChange={(event) => setTicketStatusFilter(event.target.value)}
            >
              <option value="ALL">All statuses</option>
              {['OPEN', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'].map((statusValue) => (
                <option key={statusValue} value={statusValue}>
                  {statusValue.replaceAll('_', ' ')}
                </option>
              ))}
            </select>
          </div>

          <div className="mt-4">
            {isLoadingTickets ? (
              <LoadingState message="Loading tickets…" compact />
            ) : ticketsError ? (
              <RetryState
                error={ticketsError}
                onRetry={refetchTickets}
                isRetrying={isFetchingTickets}
                title="Unable to load tickets"
                compact
              />
            ) : !filteredTickets.length ? (
              <EmptyState
                iconName="ticket"
                title="No tickets on this page"
                description="Try another status filter or ticket page, or inspect a ticket ID directly."
              />
            ) : (
              <ul className="flex flex-col gap-2" aria-label="Selectable tickets">
                {filteredTickets.map((ticket) => {
                  const isSelected = ticket.id === effectiveTicketId;
                  return (
                    <li key={ticket.id}>
                      <button
                        type="button"
                        onClick={() => selectTicket(ticket.id)}
                        aria-pressed={isSelected}
                        className={`w-full text-left rounded-lg border px-3 py-2.5 transition ${
                          isSelected
                            ? 'border-(--accent) bg-(--soft)'
                            : 'border-(--line) hover:border-(--accent)'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <strong className="text-sm">{ticket.ticketCode || `Ticket #${ticket.id}`}</strong>
                          <Badge value={ticket.status} />
                        </div>
                        <p className="mt-1 text-sm truncate">{ticket.title}</p>
                        <small className="muted block">
                          #{ticket.id} · {ticket.priority}
                          {ticket.assignmentFailureReason
                            ? ` · ${formatFailureReason(ticket.assignmentFailureReason).label}`
                            : ''}
                        </small>
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>

          <div className="table-footer mt-4">
            <span>
              Page {ticketPage + 1} of {Math.max(totalTicketPages, 1)}
            </span>
            <div className="pagination">
              <button
                type="button"
                className="button button-secondary button-small"
                disabled={ticketPage === 0 || isFetchingTickets}
                onClick={() => setTicketPage(ticketPage - 1)}
              >
                Prev tickets
              </button>
              <button
                type="button"
                className="button button-secondary button-small"
                disabled={
                  isFetchingTickets || totalTicketPages === 0 || ticketPage + 1 >= totalTicketPages
                }
                onClick={() => setTicketPage(ticketPage + 1)}
              >
                Next tickets
              </button>
            </div>
          </div>
        </section>

        <section className="panel p-6 lg:col-span-7" aria-labelledby="diagnostics-attempts-heading">
          {!effectiveTicketId ? (
            <EmptyState
              iconName="search"
              title="No ticket selected"
              description="Choose a ticket from the list or enter a ticket ID to inspect its routing attempts."
            />
          ) : (
            <>
              <div className="flex flex-wrap items-start justify-between gap-3 border-b border-(--line) pb-4">
                <div>
                  <p className="eyebrow">
                    {activeTicket?.ticketCode || `Ticket #${effectiveTicketId}`}
                  </p>
                  <h2 id="diagnostics-attempts-heading" className="mt-1">
                    {activeTicket?.title || `Routing attempts for ticket #${effectiveTicketId}`}
                  </h2>
                  {activeTicket && (
                    <div className="mt-2 flex flex-wrap items-center gap-3 text-sm">
                      <Badge value={activeTicket.status} />
                      <span>Priority: {activeTicket.priority}</span>
                      <span>
                        Assigned agent:{' '}
                        {activeTicket.assignedAgentName
                          ? displayName(activeTicket.assignedAgentName)
                          : 'Unassigned'}
                      </span>
                    </div>
                  )}
                  {activeTicket && (
                    <div className="mt-3 rounded-lg border border-(--line) bg-(--soft) px-3 py-2 text-sm">
                      <span className="font-semibold">Failure reason: </span>
                      <span>{activeFailureReason.label}</span>
                      {activeFailureReason.code && (
                        <code className="ml-2 text-xs">({activeFailureReason.code})</code>
                      )}
                      <p className="muted mt-1 text-xs">{activeFailureReason.description}</p>
                    </div>
                  )}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {canAdminRetry && (
                    <button
                      type="button"
                      className="button button-primary button-small"
                      disabled={isRetryingRouting || !retryEligibility.eligible}
                      onClick={handleRetryRouting}
                    >
                      {isRetryingRouting ? 'Retrying…' : 'Retry routing'}
                    </button>
                  )}
                  <Link
                    to={`/tickets/${effectiveTicketId}`}
                    className="button button-secondary button-small"
                  >
                    Open ticket
                  </Link>
                  <button
                    type="button"
                    className="icon-button"
                    aria-label="Refresh routing attempts"
                    disabled={isFetchingAttempts}
                    onClick={handleRefreshDiagnostics}
                  >
                    <Icon name="refresh" />
                  </button>
                </div>
              </div>

              {activeTicket && !retryEligibility.eligible && retryEligibility.reason && (
                <p className="field-hint mt-3">{retryEligibility.reason}</p>
              )}

              {activeRetryFeedback?.type === 'error' && (
                <div className="mt-3">
                  <Alert error={activeRetryFeedback.error} />
                </div>
              )}

              {activeRetryFeedback?.type === 'success' && (
                <div className="mt-3">
                  <Alert success>{activeRetryFeedback.message}</Alert>
                </div>
              )}

              {isLoadingTicketDetail && !activeTicket && (
                <div className="mt-3">
                  <LoadingState message="Loading ticket summary…" compact />
                </div>
              )}

              {ticketDetailError && (
                <div className="mt-3">
                  <RetryState
                    error={ticketDetailError}
                    onRetry={refetchTicketDetail}
                    isRetrying={isFetchingTicketDetail}
                    title="Unable to load ticket details"
                    compact
                  />
                </div>
              )}

              <div className="ticket-toolbar mt-4">
                <div className="flex items-center gap-3">
                  <h3>Routing attempts</h3>
                  <span className="count-pill">{totalAttempts}</span>
                </div>
                <div className="toolbar-controls">
                  <select
                    aria-label="Attempts page size"
                    value={attemptsSize}
                    onChange={handleAttemptSizeChange}
                  >
                    {ATTEMPT_PAGE_SIZES.map((option) => (
                      <option key={option} value={option}>
                        {option} / page
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              {isLoadingSelectedAttempts ? (
                <LoadingState
                  message="Loading routing attempts…"
                  subtext="Fetching recorded routing decisions for this ticket."
                />
              ) : attemptsError ? (
                <div className="mt-3">
                  <RetryState
                    error={attemptsError}
                    onRetry={refetchAttempts}
                    isRetrying={isFetchingAttempts}
                    title="Unable to load routing attempts"
                  />
                </div>
              ) : !attempts.length ? (
                <EmptyState
                  iconName="search"
                  title="No routing attempts recorded"
                  description="Automatic routing has not logged any attempt for this ticket yet."
                />
              ) : (
                <div className="table-scroll">
                  <table className="ticket-table">
                    <thead>
                      <tr>
                        <th>Event ID</th>
                        <th>Ticket ID</th>
                        <th>Outcome</th>
                        <th>Selected agent</th>
                        <th>Decided at</th>
                      </tr>
                    </thead>
                    <tbody>
                      {attempts.map((attempt) => {
                        const outcomeInfo = formatRoutingOutcome(attempt.outcome);
                        return (
                          <tr key={attempt.eventId}>
                            <td>
                              <code className="text-xs">{attempt.eventId}</code>
                            </td>
                            <td>#{attempt.ticketId}</td>
                            <td>
                              <span
                                className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getOutcomeBadgeClass(
                                  attempt.outcome
                                )}`}
                              >
                                {outcomeInfo.label}
                              </span>
                              {outcomeInfo.code && (
                                <div className="mt-1">
                                  <code className="text-xs">{outcomeInfo.code}</code>
                                </div>
                              )}
                              <p className="muted mt-0.5 text-xs">{outcomeInfo.description}</p>
                            </td>
                            <td>
                              {attempt.selectedAgentId != null
                                ? `Agent #${attempt.selectedAgentId}`
                                : 'None'}
                            </td>
                            <td className="date-cell">
                              {formatLocalDateTime(attempt.decidedAt)}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}

              <div className="table-footer mt-4">
                <span>
                  {isFetchingAttempts
                    ? 'Updating…'
                    : `${attempts.length} shown · ${totalAttempts} total`}
                </span>
                <div className="pagination">
                  <button
                    type="button"
                    className="button button-secondary button-small"
                    disabled={attemptsPage === 0 || isFetchingAttempts || isLoadingSelectedAttempts}
                    onClick={() => setAttemptsPage(attemptsPage - 1)}
                  >
                    Previous
                  </button>
                  <span>
                    Page {attemptsPage + 1} of {Math.max(totalAttemptPages, 1)}
                  </span>
                  <button
                    type="button"
                    className="button button-secondary button-small"
                    disabled={
                      isFetchingAttempts ||
                      isLoadingSelectedAttempts ||
                      totalAttemptPages === 0 ||
                      attemptsPage + 1 >= totalAttemptPages
                    }
                    onClick={() => setAttemptsPage(attemptsPage + 1)}
                  >
                    Next
                  </button>
                </div>
              </div>
            </>
          )}
        </section>
      </div>
    </>
  );
}
