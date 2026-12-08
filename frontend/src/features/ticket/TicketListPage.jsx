import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ErrorBanner } from '../../components/ErrorBanner';
import { createTicket, fetchTicketCategories, fetchTickets } from './ticketService';

const STATUS_BADGES = {
  OPEN: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  ASSIGNED: 'bg-sky-50 text-sky-700 border-sky-200',
  IN_PROGRESS: 'bg-amber-50 text-amber-700 border-amber-200',
  RESOLVED: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  CLOSED: 'bg-slate-100 text-slate-600 border-slate-200',
};

const PRIORITY_BADGES = {
  LOW: 'bg-slate-100 text-slate-700',
  MEDIUM: 'bg-blue-100 text-blue-700',
  HIGH: 'bg-orange-100 text-orange-700',
  CRITICAL: 'bg-red-100 text-red-700',
};

export function TicketListPage() {
  const [tickets, setTickets] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [showForm, setShowForm] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [isCreating, setIsCreating] = useState(false);

  useEffect(() => {
    let active = true;
    async function loadInitial() {
      setLoading(true);
      setError(null);
      try {
        const [ticketList, categoryList] = await Promise.all([
          fetchTickets(),
          fetchTicketCategories(),
        ]);
        if (!active) return;
        setTickets(ticketList || []);
        setCategories(categoryList || []);
        if (categoryList && categoryList.length > 0) {
          setCategoryId(String(categoryList[0].id));
        }
      } catch (err) {
        if (active) setError(err);
      } finally {
        if (active) setLoading(false);
      }
    }
    loadInitial();
    return () => {
      active = false;
    };
  }, []);

  async function handleCreateTicket(e) {
    e.preventDefault();
    if (isCreating) return;
    setError(null);
    setIsCreating(true);
    try {
      const created = await createTicket({
        title: title.trim(),
        description: description.trim(),
        categoryId: Number(categoryId),
        priority,
      });
      setTickets((prev) => [created, ...prev]);
      setTitle('');
      setDescription('');
      setShowForm(false);
    } catch (err) {
      setError(err);
    } finally {
      setIsCreating(false);
    }
  }

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">IT Support Tickets</h1>
          <p className="text-sm text-slate-600">
            Select a ticket to view details and participate in the discussion.
          </p>
        </div>

        <button
          type="button"
          onClick={() => setShowForm((prev) => !prev)}
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 cursor-pointer"
        >
          {showForm ? 'Close Form' : 'New Ticket'}
        </button>
      </div>

      <ErrorBanner error={error} onDismiss={() => setError(null)} />

      {showForm && (
        <form
          onSubmit={handleCreateTicket}
          className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm space-y-4"
        >
          <h2 className="text-base font-semibold text-slate-900">Report a Technical Issue</h2>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label htmlFor="ticket-title" className="block text-sm font-medium text-slate-700">
                Title
              </label>
              <input
                id="ticket-title"
                type="text"
                required
                maxLength={150}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Unable to connect to Wi-Fi"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="ticket-category" className="block text-sm font-medium text-slate-700">
                Category
              </label>
              <select
                id="ticket-category"
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="ticket-priority" className="block text-sm font-medium text-slate-700">
                Priority
              </label>
              <select
                id="ticket-priority"
                value={priority}
                onChange={(e) => setPriority(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="LOW">LOW</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="HIGH">HIGH</option>
                <option value="CRITICAL">CRITICAL</option>
              </select>
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="ticket-description" className="block text-sm font-medium text-slate-700">
                Description
              </label>
              <textarea
                id="ticket-description"
                rows={3}
                required
                maxLength={5000}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Describe the issue in detail..."
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={isCreating}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
            >
              {isCreating ? 'Creating...' : 'Create Ticket'}
            </button>
          </div>
        </form>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading tickets...
        </div>
      ) : tickets.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <p className="text-sm font-medium text-slate-700">No tickets found</p>
          <p className="mt-1 text-xs text-slate-500">
            Create a ticket above to open a discussion thread.
          </p>
        </div>
      ) : (
        <div className="divide-y divide-slate-200 rounded-xl border border-slate-200 bg-white shadow-sm">
          {tickets.map((ticket) => (
            <Link
              key={ticket.id}
              to={`/tickets/${ticket.id}`}
              className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 px-5 py-4 hover:bg-slate-50 transition-colors"
            >
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-mono text-xs font-semibold text-slate-500">
                    {ticket.ticketCode}
                  </span>
                  <span
                    className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                      STATUS_BADGES[ticket.status] || STATUS_BADGES.OPEN
                    }`}
                  >
                    {ticket.status}
                  </span>
                  <span
                    className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                      PRIORITY_BADGES[ticket.priority] || PRIORITY_BADGES.MEDIUM
                    }`}
                  >
                    {ticket.priority}
                  </span>
                </div>
                <p className="truncate text-base font-semibold text-slate-900">
                  {ticket.title}
                </p>
                <p className="line-clamp-1 text-xs text-slate-500">
                  Category: {ticket.categoryName} · Created by {ticket.createdByName}
                </p>
              </div>

              <span className="text-xs font-semibold text-indigo-600 shrink-0">
                View Discussion →
              </span>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
