import { useEffect, useState } from "react";
import { Link } from "react-router";
import { useSelector } from "react-redux";
import axiosInstance from "../../app/axiosInstance";
import LogoutButton from "../auth/LogoutButton";

const listEndpoint = {
    ADMIN: "/api/tickets",
    AGENT: "/api/agents/tickets",
    USER: "/api/tickets/my",
};

export default function TicketList() {
    const role = useSelector((state) => state.auth.user?.role);
    const [tickets, setTickets] = useState([]);
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        let active = true;
        const endpoint = listEndpoint[role];
        if (!endpoint) return;
        axiosInstance.get(endpoint)
            .then(({ data }) => { if (active) setTickets(Array.isArray(data) ? data : data.content || []); })
            .catch(() => { if (active) setError("Tickets could not be loaded. Please try again."); })
            .finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [role]);

    return <div className="min-h-screen bg-gray-100 p-6">
        <div className="mx-auto max-w-4xl">
            <header className="flex items-center justify-between rounded-xl bg-white p-6 shadow-sm">
                <div>
                    <h1 className="text-2xl font-bold text-gray-800">IT Ticket Resolution Engine</h1>
                    <p className="text-gray-500">Your ticket dashboard</p>
                </div>
                <LogoutButton />
            </header>
            <main className="mt-6 rounded-xl bg-white p-6 shadow-sm">
                <h2 className="mb-4 text-xl font-semibold">Tickets</h2>
                {!listEndpoint[role] && <p role="alert" className="text-red-700">Your account role cannot list tickets.</p>}
                {loading && listEndpoint[role] && <p>Loading tickets…</p>}
                {error && <p role="alert" className="text-red-700">{error}</p>}
                {!loading && !error && tickets.length === 0 && <p>No tickets to show.</p>}
                {!loading && tickets.map((ticket) =>
                    <Link key={ticket.id} to={`/tickets/${ticket.id}`}
                        className="mb-3 block rounded-lg border border-gray-200 p-4 hover:bg-gray-50">
                        <span className="font-medium">{ticket.title}</span>
                        <span className="ml-3 text-sm text-gray-500">{ticket.ticketCode} · {ticket.status}</span>
                    </Link>)}
            </main>
        </div>
    </div>;
}
