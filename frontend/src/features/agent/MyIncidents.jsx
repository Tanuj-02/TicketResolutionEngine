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
import {
    MAX_NOTE_LENGTH,
    MAX_RESOLUTION_LENGTH,
    validateInvestigationNote,
    validateResolutionText
} from './responderValidation';

function statusLabel(status) {
    return status?.replaceAll('_', ' ') || 'UNKNOWN';
}

export default function MyIncidents() {
    const [page, setPage] = useState(0);
    const [notes, setNotes] = useState({});
    const [noteErrors, setNoteErrors] = useState({});
    const [resolutions, setResolutions] = useState({});
    const [resolutionErrors, setResolutionErrors] = useState({});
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

    async function handleMutationError(err) {
        const status = err?.status ?? err?.response?.status;

        if (status === 403) {
            setActionError('You do not have permission to perform this action.');
            return;
        }

        if (status === 409) {
            setActionError(
                'This incident was updated by another user. The latest details have been refreshed. Please review and try again.'
            );
            await refetch();
            return;
        }

        setActionError(getApiErrorMessage(err));
    }

    async function runAction(action, incidentId) {
        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await action();
            await refetch();
        } catch (err) {
            await handleMutationError(err);
        } finally {
            setActiveIncidentId(null);
        }
    }

    function updateValidatedField(incidentId, value, maxLength, validator, setValues, setErrors) {
        setValues(current => ({ ...current, [incidentId]: value }));

        const validationError = validator(value);
        setErrors(current => {
            const hadError = Boolean(current[incidentId]);
            if (value.length > maxLength) {
                return { ...current, [incidentId]: validationError };
            }
            if (hadError && !validationError) {
                const next = { ...current };
                delete next[incidentId];
                return next;
            }
            if (hadError) {
                return { ...current, [incidentId]: validationError };
            }
            return current;
        });
    }

    function handleNoteChange(incidentId, value) {
        updateValidatedField(incidentId, value, MAX_NOTE_LENGTH, validateInvestigationNote, setNotes, setNoteErrors);
    }

    async function handleNote(incidentId) {
        const rawNote = notes[incidentId] || '';
        const validationError = validateInvestigationNote(rawNote);

        if (validationError) {
            setNoteErrors(current => ({ ...current, [incidentId]: validationError }));
            return;
        }

        const note = rawNote.trim();
        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await addNote({ incidentId, note }).unwrap();
            setNotes(current => ({ ...current, [incidentId]: '' }));
            setNoteErrors(current => {
                const next = { ...current };
                delete next[incidentId];
                return next;
            });
            await refetch();
        } catch (err) {
            await handleMutationError(err);
        } finally {
            setActiveIncidentId(null);
        }
    }

    function handleResolutionChange(incidentId, value) {
        updateValidatedField(incidentId, value, MAX_RESOLUTION_LENGTH, validateResolutionText, setResolutions, setResolutionErrors);
    }

    async function handleResolve(incidentId) {
        const rawResolution = resolutions[incidentId] || '';
        const validationError = validateResolutionText(rawResolution);

        if (validationError) {
            setResolutionErrors(current => ({ ...current, [incidentId]: validationError }));
            return;
        }

        const resolution = rawResolution.trim();
        setActionError('');
        setActiveIncidentId(incidentId);

        try {
            await resolveIncident({ incidentId, resolution }).unwrap();
            setResolutions(current => ({ ...current, [incidentId]: '' }));
            setResolutionErrors(current => {
                const next = { ...current };
                delete next[incidentId];
                return next;
            });
            await refetch();
        } catch (err) {
            await handleMutationError(err);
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
                                const noteError = noteErrors[incident.id] || '';
                                const resolution = resolutions[incident.id] || '';
                                const resolutionError = resolutionErrors[incident.id] || '';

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
                                                        rows={3}
                                                        className="input w-full"
                                                        aria-invalid={Boolean(noteError)}
                                                        aria-describedby={noteError ? `note-error-${incident.id}` : `note-count-${incident.id}`}
                                                        placeholder="Record your investigation findings..."
                                                        onChange={event => handleNoteChange(incident.id, event.target.value)}
                                                    />
                                                    <div className="flex items-center justify-between gap-2 mt-1">
                                                        <p
                                                            id={`note-count-${incident.id}`}
                                                            className={`text-sm ${note.length > MAX_NOTE_LENGTH ? 'font-semibold text-red-600' : 'muted'}`}
                                                        >
                                                            {note.length} / {MAX_NOTE_LENGTH} characters
                                                        </p>
                                                    </div>
                                                    {noteError && (
                                                        <p
                                                            id={`note-error-${incident.id}`}
                                                            role="alert"
                                                            className="alert mt-2 mb-2"
                                                        >
                                                            {noteError}
                                                        </p>
                                                    )}
                                                    <button
                                                        type="button"
                                                        className="button button-secondary mt-2"
                                                        disabled={isIncidentBusy(incident.id)}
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
                                                        rows={3}
                                                        className="input w-full"
                                                        aria-invalid={Boolean(resolutionError)}
                                                        aria-describedby={resolutionError ? `resolution-error-${incident.id}` : `resolution-count-${incident.id}`}
                                                        placeholder="Explain how the incident was resolved..."
                                                        onChange={event => handleResolutionChange(incident.id, event.target.value)}
                                                    />
                                                    <div className="flex items-center justify-between gap-2 mt-1">
                                                        <p
                                                            id={`resolution-count-${incident.id}`}
                                                            className={`text-sm ${resolution.length > MAX_RESOLUTION_LENGTH ? 'font-semibold text-red-600' : 'muted'}`}
                                                        >
                                                            {resolution.length} / {MAX_RESOLUTION_LENGTH} characters
                                                        </p>
                                                    </div>
                                                    {resolutionError && (
                                                        <p
                                                            id={`resolution-error-${incident.id}`}
                                                            role="alert"
                                                            className="alert mt-2 mb-2"
                                                        >
                                                            {resolutionError}
                                                        </p>
                                                    )}
                                                    <button
                                                        type="button"
                                                        className="button button-primary mt-2"
                                                        disabled={isIncidentBusy(incident.id)}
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
