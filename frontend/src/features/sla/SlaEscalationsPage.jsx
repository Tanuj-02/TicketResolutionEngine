import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useSlaEscalationsQuery } from '../../app/api';
import { PageTitle } from '../../components/UI';
import EmptyState from '../../components/common/EmptyState';
import LoadingState from '../../components/common/LoadingState';
import RetryState from '../../components/common/RetryState';
import Icon from '../../components/Icon';
import { formatLocalDateTime, formatOverdueMinutes } from './slaHelpers';

const PRIORITY_OPTIONS = [
  { value: 'CRITICAL', label: 'Critical' },
  { value: 'HIGH', label: 'High' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'LOW', label: 'Low' },
];

const STATUS_OPTIONS = [
  { value: 'ACTIVE', label: 'Active Breaches' },
  { value: 'RESOLVED_LATE', label: 'Resolved Late' },
];

const PAGE_SIZE_OPTIONS = [10, 20, 50];

function formatPriorityLabel(priority) {
  if (!priority) return 'Unknown';
  return priority.charAt(0).toUpperCase() + priority.slice(1).toLowerCase();
}

function getStatusBadge(status) {
  if (status === 'ACTIVE') {
    return {
      label: 'Active',
      className: 'bg-red-50 text-red-800 border-red-200',
    };
  }
  return {
    label: 'Resolved Late',
    className: 'bg-amber-50 text-amber-800 border-amber-200',
  };
}

function getEmptyStateCopy(status, priority) {
  const hasFilters = Boolean(status || priority);

  if (status === 'ACTIVE') {
    return {
      title: 'No active SLA breaches',
      description: priority
        ? `No unresolved ${formatPriorityLabel(priority)} tickets are currently past their SLA deadline. Changing filters may show other records.`
        : 'All monitored unresolved tickets are currently within their SLA deadlines. Changing filters may show other records.',
      hasFilters,
    };
  }

  if (status === 'RESOLVED_LATE') {
    return {
      title: 'No resolved-late history found',
      description: priority
        ? `No resolved ${formatPriorityLabel(priority)} tickets missed their SLA deadline. Changing filters may show other records.`
        : 'No resolved tickets were completed after their SLA deadline. Changing filters may show other records.',
      hasFilters,
    };
  }

  return {
    title: 'No SLA escalations found',
    description: hasFilters
      ? 'No escalations match your current filter selection. Changing or clearing filters may show other records.'
      : 'There are currently no active SLA breaches or resolved-late tickets.',
    hasFilters,
  };
}

export default function SlaEscalationsPage() {
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [priority, setPriority] = useState('');
  const [status, setStatus] = useState('');

  const {
    data,
    error,
    isError,
    isLoading,
    isFetching,
    refetch,
  } = useSlaEscalationsQuery({
    page,
    size,
    priority: priority || undefined,
    status: status || undefined,
  });

  const rows = data?.content || [];
  const totalElements = data?.totalElements ?? 0;
  const totalPages = data?.totalPages ?? 0;
  const summary = data?.summary;
  const hasFilters = Boolean(priority || status);
  const emptyCopy = getEmptyStateCopy(status, priority);

  function handlePriorityChange(event) {
    setPriority(event.target.value);
    setPage(0);
  }

  function handleStatusChange(event) {
    setStatus(event.target.value);
    setPage(0);
  }

  function handleSizeChange(event) {
    setSize(Number(event.target.value));
    setPage(0);
  }

  function handleClearFilters() {
    setPriority('');
    setStatus('');
    setPage(0);
  }

  function openTicket(ticketId) {
    navigate(`/tickets/${ticketId}`);
  }

  return (
    <>
      <PageTitle
        eyebrow="SLA MONITORING"
        title="SLA Escalations"
        description="Monitor unresolved SLA breaches and review tickets resolved after their deadlines."
      />

      {summary && !isError && (
        <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div className="panel">
            <p className="eyebrow">ACTIVE BREACHES</p>
            <p className="mt-2 text-3xl font-semibold">{summary.activeBreaches}</p>
            <p className="muted mt-1 text-sm">
              Unresolved tickets currently past their SLA deadline.
            </p>
          </div>
          <div className="panel">
            <p className="eyebrow">RESOLVED LATE</p>
            <p className="mt-2 text-3xl font-semibold">{summary.resolvedLateTickets}</p>
            <p className="muted mt-1 text-sm">
              Resolved tickets completed after their SLA deadline.
            </p>
          </div>
        </div>
      )}

      <div className="panel">
        <div className="ticket-toolbar">
          <div className="flex items-center gap-3">
            <h2>Escalation queue</h2>
            <span className="count-pill">{isLoading ? '…' : totalElements}</span>
          </div>

          <div className="toolbar-controls">
            <select
              aria-label="Filter by priority"
              value={priority}
              onChange={handlePriorityChange}
            >
              <option value="">All priorities</option>
              {PRIORITY_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>

            <select
              aria-label="Filter by status"
              value={status}
              onChange={handleStatusChange}
            >
              <option value="">All escalations</option>
              {STATUS_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>

            <select
              aria-label="Page size"
              value={size}
              onChange={handleSizeChange}
            >
              {PAGE_SIZE_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {option} / page
                </option>
              ))}
            </select>

            {hasFilters && (
              <button
                type="button"
                className="button button-secondary button-small"
                onClick={handleClearFilters}
              >
                Clear filters
              </button>
            )}

            <button
              type="button"
              className="icon-button"
              aria-label="Refresh escalations"
              disabled={isFetching}
              onClick={refetch}
            >
              <Icon name="refresh" />
            </button>
          </div>
        </div>

        {isLoading ? (
          <LoadingState
            message="Loading SLA escalations…"
            subtext="Fetching active breaches and resolved-late history."
          />
        ) : isError ? (
          <div className="p-4">
            <RetryState
              error={error}
              onRetry={refetch}
              isRetrying={isFetching}
              title="Unable to load SLA escalations"
            />
          </div>
        ) : rows.length === 0 ? (
          <EmptyState
            iconName="clock"
            title={emptyCopy.title}
            description={emptyCopy.description}
            action={
              emptyCopy.hasFilters ? (
                <button
                  type="button"
                  className="button button-secondary"
                  onClick={handleClearFilters}
                >
                  Clear filters
                </button>
              ) : null
            }
          />
        ) : (
          <div className="table-scroll">
            <table className="ticket-table">
              <thead>
                <tr>
                  <th>Ticket</th>
                  <th>Priority</th>
                  <th>Status</th>
                  <th>SLA Deadline</th>
                  <th>Overdue</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((item) => {
                  const statusBadge = getStatusBadge(item.status);
                  return (
                    <tr
                      key={item.ticketId}
                      className="cursor-pointer"
                      onClick={(event) => {
                        if (event.target.closest('a, button')) return;
                        openTicket(item.ticketId);
                      }}
                    >
                      <td>
                        <Link
                          className="table-title"
                          to={`/tickets/${item.ticketId}`}
                          onClick={(event) => event.stopPropagation()}
                        >
                          <span className="ticket-glyph">
                            <Icon name="ticket" size={18} />
                          </span>
                          <span>
                            <strong>{item.ticketReference}</strong>
                            <small>Ticket #{item.ticketId}</small>
                          </span>
                        </Link>
                      </td>
                      <td>
                        <span className={`priority priority-${item.priority?.toLowerCase()}`}>
                          <i />
                          {formatPriorityLabel(item.priority)}
                        </span>
                      </td>
                      <td>
                        <span
                          className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${statusBadge.className}`}
                        >
                          {statusBadge.label}
                        </span>
                      </td>
                      <td className="date-cell">
                        {formatLocalDateTime(item.slaDeadline)}
                      </td>
                      <td>
                        <span className="font-medium">
                          {formatOverdueMinutes(item.overdueDurationMinutes)}
                        </span>
                      </td>
                      <td>
                        <Link
                          to={`/tickets/${item.ticketId}`}
                          className="button button-secondary button-small"
                          onClick={(event) => event.stopPropagation()}
                        >
                          View Details
                        </Link>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        <div className="table-footer">
          <span>
            {isFetching ? 'Updating…' : `${rows.length} shown · ${totalElements} total`}
          </span>
          <div className="pagination">
            <button
              type="button"
              className="button button-secondary button-small"
              disabled={page === 0 || isFetching || isLoading}
              onClick={() => setPage(page - 1)}
            >
              Previous
            </button>
            <span>
              Page {page + 1} of {Math.max(totalPages, 1)}
            </span>
            <button
              type="button"
              className="button button-secondary button-small"
              disabled={isFetching || isLoading || totalPages === 0 || page + 1 >= totalPages}
              onClick={() => setPage(page + 1)}
            >
              Next
            </button>
          </div>
        </div>
      </div>
    </>
  );
}
