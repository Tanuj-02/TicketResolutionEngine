import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { useTicketQuery, useSuggestionQuery, useAssignTicketMutation, useUpdateStatusMutation, useResolveTicketMutation, useDeleteTicketMutation, useCategoriesQuery, useChangeCategoryMutation } from '../../app/api';
import { Badge, Alert, Loading } from '../../components/UI';
import { dateLabel, displayName } from '../../components/format';
import Icon from '../../components/Icon';
import UserSelect from '../../components/UserSelect';
import TicketSlaPanel from '../sla/TicketSlaPanel';
export default function TicketDetail() {
  const {
    ticketId
  } = useParams();
  const {
    data: ticket,
    isLoading,
    error,
    refetch
  } = useTicketQuery(ticketId);
  if (isLoading) return <Loading text="Opening your ticket…" />;
  if (error) return <>
    <Link to="/tickets" className="back-link">← Back to tickets</Link>
    <Alert error={error} />
    <button className="button button-secondary" onClick={refetch}>Try again</button>
  </>;
  if (!ticket) return null;
  return <TicketContent key={ticketId} ticket={ticket} />;
}
function Suggestion({
  ticket
}) {
  const {
    data,
    isLoading,
    isFetching,
    error,
    refetch
  } = useSuggestionQuery({
    id: ticket.id,
    categoryId: ticket.categoryId
  });
  return <section className="suggestion-card">
    <div className="suggestion-heading">
      <div className="flex items-center gap-3">
        <span className="suggestion-icon">
          <Icon name="spark" />
        </span>
        <div>
          <h2>A suggested next step</h2>
          <p>Informed by related solved tickets</p>
        </div>
      </div>
      <span className="ai-label">AI SUGGESTION</span>
    </div>
    {isLoading || isFetching ? <Loading text="Looking through past solutions…" /> : error ? <>
      <Alert error={error} />
      <button className="text-link" onClick={refetch}>Try again <Icon name="refresh" size={15} /></button>
    </> : <>
      <p className="suggestion-text">
        {data?.suggestion?.replaceAll('**', '')}
      </p>
      <div className="suggestion-footnote">
        <Icon name="book" size={16} />
        <span>{data?.relatedTicketCount || 0} related solved tickets · Review these steps before applying.</span>
      </div>
    </>}
  </section>;
}
function TicketContent({
  ticket
}) {
  const user = useSelector(state => state.auth.user);
  const navigate = useNavigate();
  const [selectedAgent, setSelectedAgent] = useState(null);
  const [categoryId, setCategoryId] = useState(String(ticket.categoryId));
  const { data: categories = [], error: categoryError } = useCategoriesQuery(undefined, { skip: user.role !== 'ADMIN' });
  const [changeCategory, categoryState] = useChangeCategoryMutation();
  const [resolution, setResolution] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [notice, setNotice] = useState('');
  const [assign, assignState] = useAssignTicketMutation();
  const [updateStatus, statusState] = useUpdateStatusMutation();
  const [resolve, resolveState] = useResolveTicketMutation();
  const [remove, removeState] = useDeleteTicketMutation();
  const assigned = user.role === 'AGENT' && user.userId === ticket.assignedAgentId;
  const savedResolution = ticket.resolution;
  const solved = ['RESOLVED', 'CLOSED'].includes(ticket.status);
  const editable = ticket.status === 'OPEN' && !ticket.assignedAgentId;
  const owner = ticket.createdById === user.userId && user.role === 'USER';
  const busy = assignState.isLoading || statusState.isLoading || resolveState.isLoading || removeState.isLoading || categoryState.isLoading;
  async function action(request, message) {
    setNotice('');
    try {
      await request.unwrap();
      setNotice(message);
    } catch {/* Mutation errors are shown below. */}
  }
  async function deleteTicket() {
    try {
      await remove(ticket.id).unwrap();
      navigate('/tickets', {
        replace: true
      });
    } catch {/* Displayed below. */}
  }
  return <>
    <Link to="/tickets" className="back-link">← All tickets</Link>
    <div className="detail-title">
      <div>
        <div className="flex flex-wrap items-center gap-3 mb-4">
          <span className="eyebrow">
            {ticket.ticketCode}
          </span>
          <Badge value={ticket.status} />
        </div>
        <h1>
          {ticket.title}
        </h1>
        <p className="muted mt-3">Opened by {displayName(ticket.createdByName)} · {dateLabel(ticket.createdAt, true)}</p>
      </div>
      {editable && owner && <Link to={`/tickets/${ticket.id}/edit`} className="button button-secondary">Edit ticket</Link>}
    </div>
    <div className="detail-grid">
      <div className="detail-main">
        <section className="panel detail-description">
          <div className="section-label"><Icon name="ticket" size={18} />THE ISSUE</div>
          <h2>What’s happening</h2>
          <p>
            {ticket.description}
          </p>
        </section>
        {!solved && <Suggestion ticket={ticket} />}
        {savedResolution && <section className="panel detail-description">
          <div className="section-label"><Icon name="check" />THE RESOLUTION</div>
          <h2>What worked</h2>
          <p>
            {savedResolution}
          </p>
        </section>}
        {assigned && <section className="panel action-panel">
          <h2>Move this ticket forward</h2>
          <p className="muted mt-2">Record your progress so everyone knows what happens next.</p>
          {ticket.status === 'ASSIGNED' && <button className="button button-primary mt-5" disabled={busy} onClick={() => action(updateStatus({
            id: ticket.id,
            status: 'IN_PROGRESS'
          }), 'Ticket is now in progress.')}>Start working <Icon name="arrow" size={17} /></button>}
          {ticket.status === 'IN_PROGRESS' && <form onSubmit={event => {
            event.preventDefault();
            action(resolve({
              id: ticket.id,
              resolution: resolution.trim()
            }), 'Resolution saved. Ticket resolved.');
          }}>
            <label htmlFor="resolution">Resolution<span>Explain the fix clearly so it can help with similar issues.</span></label>
            <textarea id="resolution" value={resolution} onChange={event => setResolution(event.target.value)} rows={5} required maxLength={5000} />
            <button className="button button-primary mt-4" disabled={busy || !resolution.trim()}>
              {busy ? 'Saving…' : 'Save resolution & resolve'}
            </button>
          </form>}
          {ticket.status === 'RESOLVED' && <button disabled={busy} className="button button-primary mt-5" onClick={() => action(updateStatus({
            id: ticket.id,
            status: 'CLOSED'
          }), 'Ticket closed.')}>Close ticket <Icon name="check" size={17} /></button>}
          {ticket.status === 'CLOSED' && <p className="info-note mt-4">This ticket is closed. Thank you for seeing it through.</p>}
        </section>}
      <Alert error={assignState.error || statusState.error || resolveState.error || removeState.error || categoryState.error} />
        <Alert success>
          {notice}
        </Alert>
      </div>
      <aside className="detail-sidebar">
        <section className="panel">
          <h2>Ticket details</h2>
          <dl className="ticket-metadata">
            <div>
              <dt>Status</dt>
              <dd>
                <Badge value={ticket.status} />
              </dd>
            </div>
            <div>
              <dt>Priority</dt>
              <dd>
                <span className={`priority priority-${ticket.priority?.toLowerCase()}`}>
                  <i />
                  {ticket.priority}
                </span>
              </dd>
            </div>
            <div>
              <dt>Category</dt>
              <dd>
                {ticket.categoryName}
              </dd>
            </div>
            <div>
              <dt>Assigned to</dt>
              <dd>
                {ticket.assignedAgentName ? displayName(ticket.assignedAgentName) : 'Awaiting assignment'}
              </dd>
            </div>
            <div>
              <dt>Created</dt>
              <dd>
                {dateLabel(ticket.createdAt)}
              </dd>
            </div>
            <div>
              <dt>Last updated</dt>
              <dd>
                {dateLabel(ticket.updatedAt, true)}
              </dd>
            </div>
          </dl>
        </section>
        {assigned && <TicketSlaPanel ticket={ticket} />}
        {user.role === 'ADMIN' && !['RESOLVED', 'CLOSED'].includes(ticket.status) && <form className="panel assignment-form" onSubmit={event => {
          event.preventDefault();
          if (!selectedAgent) return;
          action(assign({
            ticketId: ticket.id,
            assigneeId: selectedAgent.id
          }), 'Ticket assigned successfully.');
        }}>
          <h2>Assign an agent</h2>
          <p className="muted text-sm mt-2">Search by name or email. Only enabled agents are listed.</p>
          <div className="mt-4"><UserSelect agentsOnly value={selectedAgent} onChange={setSelectedAgent} /></div>
          <button className="button button-primary w-full mt-4" disabled={busy || !selectedAgent}>Assign ticket<Icon name="arrow" size={17} /></button>
        </form>}
        {user.role === 'ADMIN' && <form className="panel" onSubmit={event => {
          event.preventDefault();
          action(changeCategory({ id: ticket.id, categoryId: Number(categoryId) }), 'Ticket category updated.');
        }}>
          <h2>Update category</h2>
          <p className="muted text-sm mt-2">Move uncategorized issues to the right home. Create a new category in Administration if needed.</p>
          <label htmlFor="ticketCategory">Category</label>
          <select id="ticketCategory" value={categoryId} onChange={event => setCategoryId(event.target.value)} required>
            {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
          </select>
          <Alert error={categoryError} />
          <button className="button button-secondary w-full mt-4" disabled={busy || !categories.length || Number(categoryId) === ticket.categoryId}>Update category</button>
        </form>}
        {editable && (owner || user.role === 'ADMIN') && <section className="panel danger-panel">
          <h3>Remove this ticket</h3>
          <p>Only open, unassigned tickets can be deleted.</p>
          {confirmDelete ? <div>
            <p className="mt-3">Delete this ticket permanently?</p>
            <div className="flex gap-2 mt-3">
              <button disabled={busy} className="button button-danger button-small" onClick={deleteTicket}>Delete</button>
              <button className="button button-secondary button-small" onClick={() => setConfirmDelete(false)}>Cancel</button>
            </div>
          </div> : <button className="danger-link" onClick={() => setConfirmDelete(true)}>Delete ticket</button>}
        </section>}
      </aside>
    </div>
  </>;
}
