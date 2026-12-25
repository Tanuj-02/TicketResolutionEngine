import { useRef, useState } from 'react';
import {
    useAssignedIncidentsQuery,
    useAcknowledgeIncidentMutation,
    useStartInvestigationMutation,
    useAddInvestigationNoteMutation,
    useResolveIncidentMutation
} from '../../app/api';
import { getApiErrorMessage } from '../../utils/getApiErrorMessage';
import { Alert } from '../../components/UI';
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

function ActionButtonLabel({ pending, pendingText, idleText }) {
    if (!pending) {
        return idleText;
    }

    return (
        <>
            <span className="spinner" aria-hidden="true" />
            <span>{pendingText}</span>
        </>
    );
}

export default function MyIncidents() {
    const [page, setPage] = useState(0);
    const [notes, setNotes] = useState({});
    const [noteErrors, setNoteErrors] = useState({});
    const [resolutions, setResolutions] = useState({});
    const [resolutionErrors, setResolutionErrors] = useState({});
    const [actionError, setActionError] = useState('');
    const [successMessage, setSuccessMessage] = useState('');
    const [pendingActions, setPendingActions] = useState({});
    const inFlightRef = useRef(new Set());

    const {
        data,
        isLoading,
        isFetching,
        error,
        refetch
    } = useAssignedIncidentsQuery({ page, size: 10 });

    const [acknowledge] = useAcknowledgeIncidentMutation();
    const [startInvestigation] = useStartInvestigationMutation();
    const [addNote] = useAddInvestigationNoteMutation();
    const [resolveIncident] = useResolveIncidentMutation();

    const incidents = data?.content || [];
    const totalElements = data?.totalElements || 0;
    const pageSize = data?.size || 10;
    const totalPages = Math.max(1, Math.ceil(totalElements / pageSize));

    function actionKey(incidentId, actionName) {
        return `${incidentId}:${actionName}`;
    }

    function isActionPending(incidentId, actionName) {
        return Boolean(pendingActions[actionKey(incidentId, actionName)]);
    }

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

    async function executeResponderAction({ incidentId, actionName, mutationFn, successText, onSuccess }) {
        const key = actionKey(incidentId, actionName);
        if (inFlightRef.current.has(key)) {
            return;
        }

        inFlightRef.current.add(key);
        setActionError('');
        setSuccessMessage('');
        setPendingActions(current => ({ ...current, [key]: true }));

        try {
            await mutationFn();
            if (typeof onSuccess === 'function') {
                onSuccess();
            }
            await refetch();
            setSuccessMessage(successText);
        } catch (err) {
            await handleMutationError(err);
        } finally {
            inFlightRef.current.delete(key);
            setPendingActions(current => {
                const next = { ...current };
                delete next[key];
                return next;
            });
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
        await executeResponderAction({
            incidentId,
            actionName: 'note',
            mutationFn: () => addNote({ incidentId, note }).unwrap(),
            successText: 'Investigation note added successfully.',
            onSuccess: () => {
                setNotes(current => ({ ...current, [incidentId]: '' }));
                setNoteErrors(current => {
                    const next = { ...current };
                    delete next[incidentId];
                    return next;
                });
            },
        });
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
        await executeResponderAction({
            incidentId,
            actionName: 'resolve',
            mutationFn: () => resolveIncident({ incidentId, resolution }).unwrap(),
            successText: 'Incident resolved successfully.',
            onSuccess: () => {
                setResolutions(current => ({ ...current, [incidentId]: '' }));
                setResolutionErrors(current => {
                    const next = { ...current };
                    delete next[incidentId];
                    return next;
                });
            },
        });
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

                    <Alert success>{successMessage}</Alert>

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

                                const acknowledging = isActionPending(incident.id, 'acknowledge');
                                const starting = isActionPending(incident.id, 'investigate');
                                const savingNote = isActionPending(incident.id, 'note');
                                const resolving = isActionPending(incident.id, 'resolve');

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
                                                    disabled={acknowledging}
                                                    onClick={() => executeResponderAction({
                                                        incidentId: incident.id,
                                                        actionName: 'acknowledge',
                                                        mutationFn: () => acknowledge(incident.id).unwrap(),
                                                        successText: 'Incident acknowledged successfully.',
                                                    })}
                                                >
                                                    <ActionButtonLabel
                                                        pending={acknowledging}
                                                        pendingText="Acknowledging..."
                                                        idleText="Acknowledge"
                                                    />
                                                </button>
                                            )}

                                            {status === 'ACKNOWLEDGED' && (
                                                <button
                                                    type="button"
                                                    className="button button-primary"
                                                    disabled={starting}
                                                    onClick={() => executeResponderAction({
                                                        incidentId: incident.id,
                                                        actionName: 'investigate',
                                                        mutationFn: () => startInvestigation(incident.id).unwrap(),
                                                        successText: 'Investigation started successfully.',
                                                    })}
                                                >
                                                    <ActionButtonLabel
                                                        pending={starting}
                                                        pendingText="Starting..."
                                                        idleText="Start investigation"
                                                    />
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
                                                        disabled={savingNote}
                                                        onClick={() => handleNote(incident.id)}
                                                    >
                                                        <ActionButtonLabel
                                                            pending={savingNote}
                                                            pendingText="Saving note..."
                                                            idleText="Save note"
                                                        />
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
                                                        disabled={resolving}
                                                        onClick={() => handleResolve(incident.id)}
                                                    >
                                                        <ActionButtonLabel
                                                            pending={resolving}
                                                            pendingText="Resolving..."
                                                            idleText="Resolve incident"
                                                        />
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
