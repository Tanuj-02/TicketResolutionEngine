import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { useCategoriesQuery, useCreateTicketMutation, useEditTicketMutation, useTicketQuery } from '../../app/api';
import { PageTitle, Alert, Loading } from '../../components/UI';
import Icon from '../../components/Icon';
export default function TicketForm() {
  const {
    ticketId
  } = useParams();
  const {
    data,
    isLoading,
    error
  } = useTicketQuery(ticketId, {
    skip: !ticketId
  });
  if (ticketId && isLoading) return <Loading />;
  if (error) return <Alert error={error} />;
  return <TicketFormFields key={ticketId || 'new'} ticket={data} />;
}
function TicketFormFields({
  ticket
}) {
  const user = useSelector(state => state.auth.user);
  const [form, setForm] = useState({
    title: ticket?.title || '',
    description: ticket?.description || '',
    categoryId: ticket?.categoryId || '',
    priority: ticket?.priority || 'MEDIUM'
  });
  const {
    data: categories = [],
    error: categoryError
  } = useCategoriesQuery();
  const [create, createState] = useCreateTicketMutation();
  const [edit, editState] = useEditTicketMutation();
  const navigate = useNavigate();
  const saving = createState.isLoading || editState.isLoading;
  const canEdit = !ticket || ticket.createdById === user.userId && ticket.status === 'OPEN' && !ticket.assignedAgentId;
  function change(event) {
    setForm({
      ...form,
      [event.target.name]: event.target.value
    });
  }
  async function submit(event) {
    event.preventDefault();
    try {
      const body = {
        ...form,
        title: form.title.trim(),
        description: form.description.trim(),
        categoryId: Number(form.categoryId)
      };
      const saved = ticket ? await edit({
        id: ticket.id,
        ...body
      }).unwrap() : await create(body).unwrap();
      navigate(`/tickets/${saved.id}`, {
        replace: true
      });
    } catch {/* The mutation error is displayed below the form. */}
  }
  if (user.role !== 'USER' || !canEdit) return <Alert>Only the owner can edit an open, unassigned ticket.</Alert>;
  return <>
    <Link to={ticket ? `/tickets/${ticket.id}` : '/tickets'} className="back-link">← Back to {ticket ? 'ticket' : 'tickets'}</Link>
    <PageTitle eyebrow="LET’S FIND A WAY FORWARD" title={ticket ? 'Edit ticket' : 'Create a ticket'} description="A few details now can make the next step much easier." />
    <div className="form-layout">
      <form className="panel ticket-form" onSubmit={submit}>
        <h2>
          {ticket ? 'Update the details' : 'What’s getting in the way?'}
        </h2>
        <label htmlFor="title">Ticket title<span>Give the issue a short, specific name.</span></label>
        <input id="title" name="title" value={form.title} onChange={change} required maxLength={150} placeholder="e.g. Unable to sign in to the employee portal" />
        <div className="form-row">
          <div>
            <label htmlFor="categoryId">Category</label>
            <select id="categoryId" name="categoryId" value={form.categoryId} onChange={change} required>
              <option value="">Choose a category</option>
              {categories.map(category => <option key={category.id} value={category.id}>
                {category.name.toLowerCase() === 'other' ? 'Other / not listed' : category.name}
              </option>)}
            </select>
            <p className="field-hint">Nothing fits? Choose Other / not listed and explain the issue below. An admin can categorize it later.</p>
          </div>
          <div>
            <label htmlFor="priority">Priority</label>
            <select id="priority" name="priority" value={form.priority} onChange={change}>
              {['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map(value => <option key={value}>
                {value}
              </option>)}
            </select>
          </div>
        </div>
        <label htmlFor="description">Description<span>What happened? What did you expect? Include any error messages.</span></label>
        <textarea id="description" name="description" rows={7} maxLength={5000} required value={form.description} onChange={change} placeholder="Tell us a little more about the issue…" />
        <p className="muted text-xs text-right">{form.description.length} / 5000 characters</p>
        <Alert error={categoryError || createState.error || editState.error} />
        {!categoryError && !categories.length && <Alert>No categories are available yet. Ask your administrator to create one.</Alert>}
        <div className="form-actions">
          <Link to={ticket ? `/tickets/${ticket.id}` : '/tickets'} className="button button-secondary">Cancel</Link>
          <button disabled={saving || !categories.length} className="button button-primary">
            {saving ? 'Saving…' : ticket ? 'Save changes' : 'Submit ticket'}
            <Icon name="arrow" size={17} />
          </button>
        </div>
      </form>
      <aside className="help-card">
        <Icon name="book" size={25} />
        <h3>A good report goes a long way.</h3>
        <p>Include the steps that led to the problem, how it affects your work, and what you’ve already tried.</p>
        <hr />
        <h3>Keep it safe.</h3>
        <p>Never include passwords, access tokens, or sensitive personal information in your ticket.</p>
        <span className="eyebrow">WE’LL TAKE IT FROM HERE ↗</span>
      </aside>
    </div>
  </>;
}
