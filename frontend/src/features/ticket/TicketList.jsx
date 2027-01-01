import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { useTicketsQuery, useAgentSlaQueueQuery } from '../../app/api';
import { PageTitle, Badge, Alert, Loading, Empty } from '../../components/UI';
import RetryState from '../../components/common/RetryState';
import { dateLabel } from '../../components/format';
import Icon from '../../components/Icon';
import {
  computeAgentSlaCounts,
  deriveSlaState,
  filterTicketsBySla,
  formatSlaDueSummary,
  sortAgentTicketsBySla
} from '../sla/slaHelpers';

const SLA_FILTERS = [
  { value: 'ALL', label: 'All' },
  { value: 'DUE_SOON', label: 'Due soon' },
  { value: 'BREACHED', label: 'Breached' },
];

const SLA_BADGE_STYLES = {
  BREACHED: { icon: 'shield', className: 'bg-red-50 text-red-800 border-red-200' },
  DUE_SOON: { icon: 'clock', className: 'bg-amber-50 text-amber-800 border-amber-200' },
  ON_TRACK: { icon: 'check', className: 'bg-emerald-50 text-emerald-800 border-emerald-200' },
  RESOLVED: { icon: 'check', className: 'bg-slate-100 text-slate-800 border-slate-200' },
  UNAVAILABLE: { icon: 'clock', className: 'bg-slate-50 text-slate-700 border-slate-200' },
};

function SlaQueueBadge({ slaState }) {
  const style = SLA_BADGE_STYLES[slaState.key] || SLA_BADGE_STYLES.UNAVAILABLE;
  const text = slaState.key === 'RESOLVED'
    ? (slaState.outcome === 'LATE' ? 'Resolved late' : slaState.outcome === 'ON_TIME' ? 'Resolved on time' : 'Resolved')
    : slaState.label;

  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${style.className}`}>
      <Icon name={style.icon} size={13} />
      {text}
    </span>
  );
}

export default function TicketList() {
  const role = useSelector(state => state.auth.user.role);
  const isAgent = role === 'AGENT';
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');
  const [slaFilter, setSlaFilter] = useState('ALL');
  const [nowMs, setNowMs] = useState(() => Date.now());
  useEffect(() => {
    if (!isAgent) return undefined;
    const timer = window.setInterval(() => setNowMs(Date.now()), 30000);
    return () => window.clearInterval(timer);
  }, [isAgent]);
  const {
    data,
    isLoading,
    isFetching,
    error,
    refetch
  } = useTicketsQuery({
    role,
    page
  });
  const {
    data: slaQueue = [],
    isLoading: isSlaLoading,
    isFetching: isSlaFetching,
    error: slaError,
    refetch: refetchSla
  } = useAgentSlaQueueQuery(undefined, {
    skip: !isAgent
  });
  const slaByTicketId = useMemo(() => {
    const map = new Map();
    if (!Array.isArray(slaQueue)) return map;
    for (const item of slaQueue) {
      if (item?.ticketId != null) {
        map.set(item.ticketId, item);
      }
    }
    return map;
  }, [slaQueue]);
  const tickets = useMemo(() => (Array.isArray(data) ? data : data?.content || []), [data]);
  const total = Array.isArray(data) ? data.length : data?.totalElements || 0;
  const slaReady = isAgent && !isSlaLoading && !slaError;
  const slaCounts = useMemo(
    () => (isAgent ? computeAgentSlaCounts(tickets, slaByTicketId, nowMs) : { total: 0, dueSoon: 0, breached: 0, unavailable: 0 }),
    [isAgent, tickets, slaByTicketId, nowMs]
  );
  const filtered = useMemo(() => {
    const matches = tickets.filter(ticket => (status === 'ALL' || ticket.status === status) && `${ticket.title} ${ticket.ticketCode}`.toLowerCase().includes(search.toLowerCase()));
    if (!isAgent || isSlaLoading || slaError) {
      return matches;
    }
    const slaMatches = filterTicketsBySla(matches, slaByTicketId, slaFilter, nowMs);
    return sortAgentTicketsBySla(slaMatches, slaByTicketId, nowMs);
  }, [tickets, status, search, slaFilter, isAgent, isSlaLoading, slaError, slaByTicketId, nowMs]);
  function refreshAll() {
    refetch();
    if (isAgent) refetchSla();
  }
  function clearFilters() {
    setSearch('');
    setStatus('ALL');
    setSlaFilter('ALL');
  }
  const hasActiveFilters = Boolean(search) || status !== 'ALL' || (isAgent && slaFilter !== 'ALL');
  const refreshing = isFetching || (isAgent && isSlaFetching);
  return <>
    <PageTitle eyebrow="EVERY ISSUE, A PATH FORWARD" title={role === 'AGENT' ? 'Assigned tickets' : 'Tickets'} description={role === 'ADMIN' ? 'A shared view of what needs attention.' : role === 'AGENT' ? 'Your queue. Your next opportunity to help.' : 'Follow your requests from the first report to the final fix.'} action={role === 'USER' && <Link to="/tickets/new" className="button button-primary"><Icon name="plus" />New ticket</Link>} />
    {isAgent && (
      <div className="stats-grid mb-6" aria-label="Assigned queue SLA counts">
        <article className="stat-card">
          <div className="stat-label">
            Assigned tickets
            <span><Icon name="ticket" size={18} /></span>
          </div>
          <strong>{isLoading ? '—' : slaCounts.total}</strong>
          <p>Full assigned queue</p>
        </article>
        <article className="stat-card">
          <div className="stat-label">
            Due soon
            <span><Icon name="clock" size={18} /></span>
          </div>
          <strong>{isLoading || !slaReady ? '—' : slaCounts.dueSoon}</strong>
          <p>{slaError ? 'SLA data unavailable' : isSlaLoading ? 'Loading SLA status…' : 'Active warning window'}</p>
        </article>
        <article className="stat-card">
          <div className="stat-label">
            Active breached
            <span><Icon name="shield" size={18} /></span>
          </div>
          <strong>{isLoading || !slaReady ? '—' : slaCounts.breached}</strong>
          <p>
            {slaError
              ? 'SLA data unavailable'
              : isSlaLoading
                ? 'Loading SLA status…'
                : slaCounts.unavailable > 0
                  ? `Excludes resolved · ${slaCounts.unavailable} awaiting SLA`
                  : 'Excludes resolved tickets'}
          </p>
        </article>
      </div>
    )}
    <div className="panel">
      <div className="ticket-toolbar">
        <div className="flex items-center gap-3">
          <h2>
            {role === 'ADMIN' ? 'All tickets' : 'Your tickets'}
          </h2>
          <span className="count-pill">
            {total}
          </span>
        </div>
        <div className="toolbar-controls">
          <div className="search-field">
            <Icon name="search" size={17} />
            <input aria-label="Search tickets on this page" placeholder="Search this page…" value={search} onChange={event => setSearch(event.target.value)} />
          </div>
          <select aria-label="Filter status on this page" value={status} onChange={event => setStatus(event.target.value)}>
            <option value="ALL">All statuses</option>
            {['OPEN', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'].map(value => <option key={value} value={value}>
              {value.replaceAll('_', ' ')}
            </option>)}
          </select>
          <button className="icon-button" aria-label="Refresh tickets" disabled={refreshing} onClick={refreshAll}>
            <Icon name="refresh" />
          </button>
        </div>
      </div>
      {isAgent && (
        <div className="flex flex-wrap items-center gap-2 px-6 pb-4" role="group" aria-label="Filter assigned tickets by SLA status">
          {SLA_FILTERS.map(option => {
            const active = slaFilter === option.value;
            const filterCount = !slaReady
              ? null
              : option.value === 'ALL'
                ? slaCounts.total
                : option.value === 'DUE_SOON'
                  ? slaCounts.dueSoon
                  : slaCounts.breached;
            return (
              <button
                key={option.value}
                type="button"
                aria-pressed={active}
                onClick={() => setSlaFilter(option.value)}
                disabled={option.value !== 'ALL' && (isSlaLoading || Boolean(slaError))}
                className={`button button-small ${active ? 'button-primary' : 'button-secondary'}`}
              >
                {option.label}{filterCount !== null ? ` (${filterCount})` : ''}
              </button>
            );
          })}
          {slaFilter !== 'ALL' && (
            <button
              type="button"
              className="text-link text-xs ml-1"
              onClick={() => setSlaFilter('ALL')}
            >
              Reset SLA filter
            </button>
          )}
        </div>
      )}
      <Alert error={error} />
      {isAgent && slaError && (
        <div className="mx-6 mb-4">
          <RetryState
            compact
            error={slaError}
            onRetry={refetchSla}
            isRetrying={isSlaFetching}
            retryLabel="Retry SLA"
          />
          <p className="field-hint mt-2">
            Unable to load live SLA data. Assigned tickets remain visible below.
          </p>
        </div>
      )}
      {isLoading ? (
        <Loading text={isAgent ? 'Loading assigned tickets…' : undefined} />
      ) : filtered.length === 0 ? (
        <Empty
          title={
            hasActiveFilters
              ? (isAgent ? 'No tickets match the current filters.' : 'No matches on this page.')
              : (isAgent ? 'No tickets assigned yet.' : 'No tickets yet.')
          }
          text={
            hasActiveFilters
              ? (isAgent ? 'Try adjusting your search, ticket status, or SLA filter.' : 'Try another search, status, or page.')
              : (isAgent ? 'Tickets assigned to you will appear here with their SLA status and deadline.' : 'A clear description is the first step toward a fix.')
          }
          action={
            hasActiveFilters
              ? <button type="button" className="button button-secondary mt-4" onClick={clearFilters}>Clear filters</button>
              : role === 'USER' && <Link to="/tickets/new" className="button button-primary mt-4">Create a ticket</Link>
          }
        />
      ) : <div className="table-scroll">
        <table className="ticket-table">
          <thead>
            <tr>
              <th>Ticket</th>
              <th>Status</th>
              {isAgent && <th>SLA</th>}
              {isAgent && <th>SLA Due</th>}
              {role !== 'AGENT' && <th>Priority</th>}
              <th>Created</th>
              <th>
                <span className="sr-only">Open</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {filtered.map(ticket => <tr key={ticket.id}>
              <td>
                <Link className="table-title" to={`/tickets/${ticket.id}`}>
                  <span className="ticket-glyph">
                    <Icon name="ticket" size={18} />
                  </span>
                  <span>
                    <small>
                      {ticket.ticketCode}
                    </small>
                    <strong>
                      {ticket.title}
                    </strong>
                    {ticket.categoryName && <em>
                      {ticket.categoryName}
                    </em>}
                  </span>
                </Link>
              </td>
              <td>
                <Badge value={ticket.status} />
              </td>
              {isAgent && (() => {
                const sla = slaByTicketId.get(ticket.id) || null;
                const slaState = deriveSlaState(sla, ticket.status, nowMs);
                const dueSummary = formatSlaDueSummary(sla, ticket.status, nowMs);
                return (
                  <>
                    <td>
                      {isSlaLoading ? 'Loading…' : slaError ? 'Unavailable' : <SlaQueueBadge slaState={slaState} />}
                    </td>
                    <td className="date-cell">
                      {isSlaLoading ? 'Loading…' : slaError ? 'Unavailable' : dueSummary.isMissing ? (
                        <div>
                          <div className="muted">{dueSummary.label}</div>
                          <small className="block text-xs muted">{dueSummary.detail}</small>
                        </div>
                      ) : (
                        <div>
                          <time dateTime={dueSummary.iso} title={dueSummary.utcTitle}>{dueSummary.label}</time>
                          {dueSummary.detail && (
                            <small className="block text-xs muted">{dueSummary.detail}</small>
                          )}
                        </div>
                      )}
                    </td>
                  </>
                );
              })()}
              {role !== 'AGENT' && <td>
                <span className={`priority priority-${ticket.priority?.toLowerCase()}`}>
                  <i />
                  {ticket.priority}
                </span>
              </td>}
              <td className="date-cell">
                {dateLabel(ticket.createdAt)}
              </td>
              <td>
                <Link to={`/tickets/${ticket.id}`} className="icon-button" aria-label={`Open ${ticket.ticketCode}`}>
                  <Icon name="chevron" size={17} />
                </Link>
              </td>
            </tr>)}
          </tbody>
        </table>
      </div>}
      <div className="table-footer">
        <span aria-live="polite">
          {refreshing ? 'Updating…' : `${filtered.length} shown · ${total} total`}
          {isAgent ? <small>Sorted by SLA urgency (breached, due soon, on track, pending, resolved).</small> : <small>Search and status filters apply to this page.</small>}
        </span>
        {role !== 'AGENT' && <div className="pagination">
          <button className="button button-secondary button-small" disabled={page === 0 || isFetching} onClick={() => setPage(page - 1)}>Previous</button>
          <span>Page {page + 1} of {Math.max(data?.totalPages || 1, 1)}</span>
          <button className="button button-secondary button-small" disabled={!data || data.last || isFetching} onClick={() => setPage(page + 1)}>Next</button>
        </div>}
      </div>
    </div>
  </>;
}
