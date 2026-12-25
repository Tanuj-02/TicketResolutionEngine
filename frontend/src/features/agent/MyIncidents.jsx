import { useState } from 'react';
import {
    useAssignedIncidentsQuery,
    useAcknowledgeIncidentMutation,
    useStartInvestigationMutation,
    useAddInvestigationNoteMutation,
    useResolveIncidentMutation
} from '../../app/api';
import { getApiErrorMessage } from '../../utils/getApiErrorMessage';
import LoadingState from '../../components/common/LoadingState';
import EmptyState from '../../components/common/EmptyState';
import RetryState from '../../components/common/RetryState';

function statusLabel(status) {
    return status?.replaceAll('_', ' ') || 'UNKNOWN';
}

export default function MyIncidents() {
    const [page, setPage] = useState(0);
    const [notes, setNotes] = useState({});
    const [resolutions, setResolutions] = useState({});
    const [actionError, setActionError] = useState('');
    const [activeIncidentId, setActiveIncidentId] = useState(null);

    const {
        data,
        isLoading,
        isFetching,
        error,
        refetch
    } = useAssignedIncidentsQuery({ page, size: 10 });

    const [acknowledge, { isLoading: acknowledging }] =
        useAcknowledgeIncidentMutation();
    const [startInvestigation, { isLoading: investigating }] =
        useStartInvestigationMutation();
    const [addNote, { isLoading: savingNote }] =
        useAddInvestigationNoteMutation();
    const [resolveIncident, { isLoading: resolving }] =
        useResolveIncidentMutation();

    const incidents = data?.content || [];
    const totalElements = data?.totalElements || 0;
    const pageSize = data?.size || 10;
    const totalPages = Math.max(1, Math.ceil(totalElements / pageSize));
    const busy = acknowledging || investigating || savingNote || resolving;
    const isIncidentBusy = (incidentId) =>
        busy && activeIncidentId === incidentId;

    async function runAction(action, incidentId) {
        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await action();
            await refetch();
        } catch (err) {
            setActionError(getApiErrorMessage(err));
        } finally {
            setActiveIncidentId(null);
        }
    }

    async function handleNote(incidentId) {
        const note = (notes[incidentId] || '').trim();

        if (!note || note.length > 1000) return;

        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await addNote({ incidentId, note }).unwrap();
            setNotes(current => ({ ...current, [incidentId]: '' }));
            await refetch();
        } catch (err) {
            setActionError(getApiErrorMessage(err));
        } finally {
            setActiveIncidentId(null);
        }
    }

    async function handleResolve(incidentId) {
        const resolution = (resolutions[incidentId] || '').trim();

        if (!resolution) {
            setActionError('Enter a resolution before resolving an incident.');
            return;
        }

        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await resolveIncident({ incidentId, resolution }).unwrap();
            await refetch();
        } catch (err) {
            setActionError(getApiErrorMessage(err));
        } finally {
            setActiveIncidentId(null);
        }
    }

    const showInitialLoading = isLoading || (isFetching && !data);

    if (showInitialLoading) {
        return <section className="page">
            <div className="mb-4">
                <h1>My Incidents</h1>
                <p>Review, investigate, and resolve incidents assigned to you.</p>
            </div>
            <LoadingState
                message="Loading assigned incidents..."
                subtext="Fetching your responder queue."
            />
        </section>;
    }

    return (
        <section className="page">
            <div className="flex items-center justify-between gap-3 flex-wrap">
                <div>
                    <h1>My Incidents</h1>
                    <p>Review, investigate, and resolve incidents assigned to you.</p>
                </div>
                <button
                    type="button"
                    className="button button-secondary"
                    onClick={() => refetch()}
                    disabled={isFetching}
                >
                    {isFetching ? 'Refreshing...' : 'Refresh'}
                </button>
            </div>

            {error && !data ? (
                <RetryState
                    title="Could not load assigned incidents"
                    error={error}
                    onRetry={refetch}
                    isRetrying={isFetching}
                />
            ) : (
                <>
                    {error && (
                        <RetryState
                            error={error}
                            onRetry={refetch}
                            isRetrying={isFetching}
                            compact
                        />
                    )}

                    {actionError && (
                        <div className="alert alert-error" role="alert">
                            {actionError}
                        </div>
                    )}

                    {!error && incidents.length === 0 ? (
                        <EmptyState
                            title="No incidents assigned to you."
                            description="Incidents assigned to you will appear here."
                        />
                    ) : (
                        <div className="flex flex-col gap-4">
                            {incidents.map(incident => {
                                const status = incident.status;
                                const note = notes[incident.id] || '';
                                const resolution = resolutions[incident.id] || '';

                                return (
                                    <article className="panel" key={incident.id}>
                                        <div className="flex items-start justify-between gap-3 flex-wrap">
                                            <div>
                                                <p className="text-sm">{incident.code}</p>
                                                <h2>{incident.title}</h2>
                                            </div>
                                            <div className="flex items-center gap-2 flex-wrap">
                            <span className="badge">
                              {statusLabel(incident.severity)}
                            </span>
                                                <span className="badge">
                              {statusLabel(status)}
                            </span>
                                            </div>
                                        </div>

                                        {incident.description && (
                                            <p className="mt-3">{incident.description}</p>
                                        )}

                                        <div className="mt-4 flex flex-wrap gap-2">
                                            {status === 'OPEN' && (
                                                <button
                                                    type="button"
                                                    className="button button-primary"
                                                    disabled={isIncidentBusy(incident.id)}
                                                    onClick={() => runAction(
                                                        () => acknowledge(incident.id).unwrap(),
                                                        incident.id
                                                    )}
                                                >
                                                    Acknowledge
                                                </button>
                                            )}

                                            {status === 'ACKNOWLEDGED' && (
                                                <button
                                                    type="button"
                                                    className="button button-primary"
                                                    disabled={isIncidentBusy(incident.id)}
                                                    onClick={() => runAction(
                                                        () => startInvestigation(incident.id).unwrap(),
                                                        incident.id
                                                    )}
                                                >
                                                    Start investigation
                                                </button>
                                            )}
                                        </div>

                                        {status === 'INVESTIGATING' && (
                                            <div className="mt-4 flex flex-col gap-4">
                                                <div>
                                                    <label htmlFor={`note-${incident.id}`}>
                                                        Investigation note
                                                    </label>
                                                    <textarea
                                                        id={`note-${incident.id}`}
                                                        value={note}
                                                        maxLength={1000}
                                                        rows={3}
                                                        className="input w-full"
                                                        placeholder="Record your investigation findings..."
                                                        onChange={event => setNotes(current => ({
                                                            ...current,
                                                            [incident.id]: event.target.value
                                                        }))}
                                                    />
                                                    <p className="text-sm">
                                                        {note.length}/1000 characters
                                                    </p>
                                                    <button
                                                        type="button"
                                                        className="button button-secondary"
                                                        disabled={isIncidentBusy(incident.id) || !note.trim() || note.trim().length > 1000}
                                                        onClick={() => handleNote(incident.id)}
                                                    >
                                                        Save note
                                                    </button>
                                                </div>

                                                <div>
                                                    <label htmlFor={`resolution-${incident.id}`}>
                                                        Resolution <span aria-hidden="true">*</span>
                                                    </label>
                                                    <textarea
                                                        id={`resolution-${incident.id}`}
                                                        value={resolution}
                                                        maxLength={5000}
                                                        rows={3}
                                                        className="input w-full"
                                                        placeholder="Explain how the incident was resolved..."
                                                        onChange={event => setResolutions(current => ({
                                                            ...current,
                                                            [incident.id]: event.target.value
                                                        }))}
                                                    />
                                                    <p className="text-sm">
                                                        {resolution.length}/5000 characters
                                                    </p>
                                                    <button
                                                        type="button"
                                                        className="button button-primary"
                                                        disabled={isIncidentBusy(incident.id) || !resolution.trim()}
                                                        onClick={() => handleResolve(incident.id)}
                                                    >
                                                        Resolve incident
                                                    </button>
                                                </div>
                                            </div>
                                        )}

                                        {(status === 'RESOLVED' || status === 'CLOSED') && (
                                            <div className="mt-4">
                                                <h3>Saved resolution</h3>
                                                <p>{incident.resolution || 'No resolution details provided.'}</p>
                                            </div>
                                        )}
                                    </article>
                                );
                            })}
                        </div>
                    )}

                    <div className="flex items-center justify-between gap-3 mt-4">
                        <p className="text-sm">
                            {isFetching
                                ? 'Updating assigned incidents...'
                                : totalElements === 0
                                    ? '0 incidents'
                                    : `Showing ${page * pageSize + 1}–${Math.min(
                                        (page + 1) * pageSize,
                                        totalElements
                                    )} of ${totalElements} incidents`}
                        </p>
                        <div className="flex gap-2">
                            <button
                                type="button"
                                className="button button-secondary"
                                disabled={page === 0 || isFetching}
                                onClick={() => setPage(current => Math.max(0, current - 1))}
                            >
                                Previous
                            </button>
                            <button
                                type="button"
                                className="button button-secondary"
                                disabled={page + 1 >= totalPages || isFetching}
                                onClick={() => setPage(current => current + 1)}
                            >
                                Next
                            </button>
                        </div>
                    </div>
                </>
            )}
        </section>
    );
}
