import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { ErrorBanner } from '../../components/ErrorBanner';
import { TicketComments } from '../comments/TicketComments';
import { fetchTicketById } from './ticketService';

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

export function TicketDetailsPage() {
  const { ticketId } = useParams();
  const [ticket, setTicket] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let active = true;
    async function loadTicket() {
      setLoading(true);
      setError(null);
      try {
        const data = await fetchTicketById(ticketId);
        if (active) setTicket(data);
      } catch (err) {
        if (active) setError(err);
      } finally {
        if (active) setLoading(false);
      }
    }
    loadTicket();
    return () => {
      active = false;
    };
  }, [ticketId]);

  return (
    <div className="mx-auto max-w-4xl px-4 py-8 space-y-6">
      <div>
        <Link
          to="/tickets"
          className="inline-flex items-center text-sm font-medium text-indigo-600 hover:text-indigo-700"
        >
          ← Back to Tickets
        </Link>
      </div>

      <ErrorBanner error={error} />

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading ticket details...
        </div>
      ) : (
        ticket && (
          <>
            <article className="rounded-xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-4">
              <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-4">
                <div className="space-y-1">
                  <p className="font-mono text-xs font-semibold text-slate-500">
                    Ticket ID: {ticket.ticketCode}
                  </p>
                  <h1 className="text-xl sm:text-2xl font-bold text-slate-900">
                    {ticket.title}
                  </h1>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className={`rounded-full border px-2.5 py-1 text-xs font-semibold ${
                      STATUS_BADGES[ticket.status] || STATUS_BADGES.OPEN
                    }`}
                  >
                    {ticket.status}
                  </span>
                  <span
                    className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                      PRIORITY_BADGES[ticket.priority] || PRIORITY_BADGES.MEDIUM
                    }`}
                  >
                    Priority: {ticket.priority}
                  </span>
                </div>
              </div>

              <div className="grid gap-3 text-xs text-slate-600 sm:grid-cols-3">
                <div>
                  <span className="font-semibold text-slate-700">Category:</span>{' '}
                  {ticket.categoryName}
                </div>
                <div>
                  <span className="font-semibold text-slate-700">Created by:</span>{' '}
                  {ticket.createdByName}
                </div>
                <div>
                  <span className="font-semibold text-slate-700">Assigned Agent:</span>{' '}
                  {ticket.assignedAgentName || 'Unassigned'}
                </div>
              </div>

              <div className="pt-2">
                <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Description
                </h2>
                <p className="mt-2 whitespace-pre-wrap break-words text-sm leading-relaxed text-slate-800">
                  {ticket.description}
                </p>
              </div>
            </article>

            <TicketComments key={ticket.id} ticketId={ticket.id} />
          </>
        )
      )}
    </div>
  );
}
