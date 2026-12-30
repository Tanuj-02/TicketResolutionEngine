import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { useTicketsQuery, useAgentSlaQueueQuery } from '../../app/api';
import { PageTitle, Badge, Alert, Loading, Empty } from '../../components/UI';
import { dateLabel } from '../../components/format';
import Icon from '../../components/Icon';
import { formatLocalDateTime, parseUtcInstant } from '../sla/slaHelpers';
export default function TicketList() {
  const role = useSelector(state => state.auth.user.role);
  const isAgent = role === 'AGENT';
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');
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
  const filtered = tickets.filter(ticket => (status === 'ALL' || ticket.status === status) && `${ticket.title} ${ticket.ticketCode}`.toLowerCase().includes(search.toLowerCase()));
  function refreshAll() {
    refetch();
    if (isAgent) refetchSla();
  }
  const refreshing = isFetching || (isAgent && isSlaFetching);
  return <>
    <PageTitle eyebrow="EVERY ISSUE, A PATH FORWARD" title={role === 'AGENT' ? 'Assigned tickets' : 'Tickets'} description={role === 'ADMIN' ? 'A shared view of what needs attention.' : role === 'AGENT' ? 'Your queue. Your next opportunity to help.' : 'Follow your requests from the first report to the final fix.'} action={role === 'USER' && <Link to="/tickets/new" className="button button-primary"><Icon name="plus" />New ticket</Link>} />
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
      <Alert error={error} />
      {isAgent && slaError && (
        <div className="alert flex flex-wrap items-center justify-between gap-3 mx-6 mb-4" role="alert">
          <span>Unable to load live SLA data. Assigned tickets are still available below.</span>
          <button type="button" className="button button-secondary button-small" disabled={isSlaFetching} onClick={refetchSla}>
            {isSlaFetching ? 'Retrying…' : 'Retry SLA'}
          </button>
        </div>
      )}
      {isLoading ? <Loading /> : filtered.length === 0 ? <Empty title={search || status !== 'ALL' ? 'No matches on this page.' : 'No tickets yet.'} text={search || status !== 'ALL' ? 'Try another search, status, or page.' : 'A clear description is the first step toward a fix.'} action={role === 'USER' && <Link to="/tickets/new" className="button button-primary mt-4">Create a ticket</Link>} /> : <div className="table-scroll">
        <table className="ticket-table">
          <thead>
            <tr>
              <th>Ticket</th>
              <th>Status</th>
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
              {isAgent && <td className="date-cell">
                {isSlaLoading ? 'Loading…' : slaError ? 'Unavailable' : parseUtcInstant(slaByTicketId.get(ticket.id)?.dueAt) !== null ? formatLocalDateTime(slaByTicketId.get(ticket.id).dueAt) : 'Pending'}
              </td>}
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
        <span>
          {refreshing ? 'Updating…' : `${filtered.length} shown · ${total} total`}
          {role !== 'AGENT' && <small>Search and status filters apply to this page.</small>}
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
