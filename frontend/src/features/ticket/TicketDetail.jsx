import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import axiosInstance from "../../app/axiosInstance";

export default function TicketDetail() {
    const { ticketId } = useParams();
    return <TicketDetailContent key={ticketId} ticketId={ticketId} />;
}

function TicketDetailContent({ ticketId }) {
    const [ticket, setTicket] = useState(null);
    const [suggestion, setSuggestion] = useState(null);
    const [ticketError, setTicketError] = useState("");
    const [suggestionError, setSuggestionError] = useState("");
    const [loadingTicket, setLoadingTicket] = useState(true);
    const [loadingSuggestion, setLoadingSuggestion] = useState(true);

    useEffect(() => {
        let active = true;
        axiosInstance.get(`/api/tickets/${ticketId}`)
            .then(async ({ data }) => {
                if (!active) return;
                setTicket(data);
                setLoadingTicket(false);
                try {
                    const response = await axiosInstance.request({
                        method: "QUERY",
                        url: `/api/tickets/${ticketId}/suggestion`,
                        data: { categoryId: data.categoryId },
                    });
                    if (active) setSuggestion(response.data);
                } catch {
                    if (active) setSuggestionError("Suggestions are temporarily unavailable.");
                } finally {
                    if (active) setLoadingSuggestion(false);
                }
            })
            .catch((error) => {
                if (active) setTicketError(error.response?.status === 403
                    ? "You cannot view this ticket."
                    : "This ticket could not be loaded.");
            })
            .finally(() => { if (active) setLoadingTicket(false); });
        return () => { active = false; };
    }, [ticketId]);

    return <div className="min-h-screen bg-gray-100 p-6">
        <div className="mx-auto max-w-3xl">
            <Link to="/dashboard" className="text-blue-700 hover:underline">← Back to tickets</Link>
            {loadingTicket && <p className="mt-6">Loading ticket…</p>}
            {ticketError && <p role="alert" className="mt-6 text-red-700">{ticketError}</p>}
            {ticket && <main className="mt-6 rounded-xl bg-white p-6 shadow-sm">
                <p className="text-sm text-gray-500">{ticket.ticketCode} · {ticket.status}</p>
                <h1 className="mt-2 text-2xl font-bold">{ticket.title}</h1>
                <p className="mt-4 whitespace-pre-wrap">{ticket.description}</p>
                <section aria-labelledby="suggestion-heading" className="mt-8 rounded-lg border border-blue-100 bg-blue-50 p-5">
                    <h2 id="suggestion-heading" className="text-lg font-semibold">Suggested solution</h2>
                    <p className="mt-1 text-sm text-gray-600">Based on previously solved tickets. Review before applying.</p>
                    {loadingSuggestion && <p className="mt-3">Finding related solutions…</p>}
                    {suggestionError && <p role="alert" className="mt-3 text-red-700">{suggestionError}</p>}
                    {suggestion && <p className="mt-3 whitespace-pre-wrap">{suggestion.suggestion}</p>}
                </section>
            </main>}
        </div>
    </div>;
}
