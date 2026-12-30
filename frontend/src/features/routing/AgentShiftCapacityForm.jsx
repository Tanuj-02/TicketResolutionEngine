import { useState } from 'react';
import { Alert } from '../../components/UI';
import LoadingState from '../../components/common/LoadingState';
import RetryState from '../../components/common/RetryState';
import { displayName } from '../../components/format';
import Icon from '../../components/Icon';
import {
  toUtcDateTimeInput,
  toUtcIsoInstant,
  validateAgentShiftCapacity,
  validateMaxActive,
  validateShiftWindow,
} from './routingValidation';

function createShiftRow(startsAt = '', endsAt = '') {
  return {
    startsAt: toUtcDateTimeInput(startsAt),
    endsAt: toUtcDateTimeInput(endsAt),
  };
}

function toShiftPayload(shifts) {
  return shifts.map(shift => ({
    startsAt: toUtcIsoInstant(shift.startsAt),
    endsAt: toUtcIsoInstant(shift.endsAt),
  }));
}

function AgentShiftCapacityEditor({
  selectedAgent,
  initialShifts,
  initialMaxActive,
  shiftSignature,
  capacitySignature,
  onSaveShifts,
  isSavingShifts,
  onSaveCapacity,
  isSavingCapacity,
  onSaveConfig,
  isSaving,
}) {
  const hasSplitHandlers = typeof onSaveShifts === 'function' || typeof onSaveCapacity === 'function';
  const isCombinedApiAvailable = typeof onSaveConfig === 'function';
  const canSaveShifts = typeof onSaveShifts === 'function';
  const canSaveCapacity = typeof onSaveCapacity === 'function';

  const [shifts, setShifts] = useState(() => (
    initialShifts.map(shift => createShiftRow(shift.startsAt, shift.endsAt))
  ));
  const [maxActive, setMaxActive] = useState(() => (
    initialMaxActive === null || initialMaxActive === undefined ? '' : String(initialMaxActive)
  ));
  const [syncedShiftSig, setSyncedShiftSig] = useState(shiftSignature);
  const [syncedCapacitySig, setSyncedCapacitySig] = useState(capacitySignature);
  const [maxActiveError, setMaxActiveError] = useState('');
  const [shiftErrors, setShiftErrors] = useState([]);

  if (shiftSignature !== syncedShiftSig) {
    setSyncedShiftSig(shiftSignature);
    setShifts(initialShifts.map(shift => createShiftRow(shift.startsAt, shift.endsAt)));
    setShiftErrors([]);
  }

  if (capacitySignature !== syncedCapacitySig) {
    setSyncedCapacitySig(capacitySignature);
    setMaxActive(
      initialMaxActive === null || initialMaxActive === undefined ? '' : String(initialMaxActive)
    );
    setMaxActiveError('');
  }

  const [saveError, setSaveError] = useState(null);
  const [successMessage, setSuccessMessage] = useState('');
  const [shiftSaveError, setShiftSaveError] = useState(null);
  const [shiftSuccessMessage, setShiftSuccessMessage] = useState('');
  const [capacitySaveError, setCapacitySaveError] = useState(null);
  const [capacitySuccessMessage, setCapacitySuccessMessage] = useState('');

  const busy = isSaving || isSavingShifts || isSavingCapacity;

  function addShiftRow() {
    setShifts(prev => [...prev, { startsAt: '', endsAt: '' }]);
    setShiftErrors(prev => [...prev, null]);
    setSaveError(null);
    setSuccessMessage('');
    setShiftSaveError(null);
    setShiftSuccessMessage('');
  }

  function removeShiftRow(index) {
    setShifts(prev => prev.filter((_, rowIndex) => rowIndex !== index));
    setShiftErrors(prev => prev.filter((_, rowIndex) => rowIndex !== index));
    setSaveError(null);
    setSuccessMessage('');
    setShiftSaveError(null);
    setShiftSuccessMessage('');
  }

  function updateShiftRow(index, field, value) {
    setShifts(prev => prev.map((row, rowIndex) => (
      rowIndex === index ? { ...row, [field]: value } : row
    )));
    setShiftErrors(prev => prev.map((err, rowIndex) => (rowIndex === index ? null : err)));
    setSaveError(null);
    setSuccessMessage('');
    setShiftSaveError(null);
    setShiftSuccessMessage('');
  }

  function handleMaxActiveChange(event) {
    setMaxActive(event.target.value);
    setMaxActiveError('');
    setSaveError(null);
    setSuccessMessage('');
    setCapacitySaveError(null);
    setCapacitySuccessMessage('');
  }

  async function handleCombinedSubmit(event) {
    event.preventDefault();
    if (isSaving) return;

    setSaveError(null);
    setSuccessMessage('');

    const validation = validateAgentShiftCapacity(shifts, maxActive);
    setMaxActiveError(validation.maxActiveError || '');
    setShiftErrors(validation.shiftErrors);

    if (!validation.isValid || !isCombinedApiAvailable) {
      return;
    }

    try {
      await onSaveConfig({
        agentId: selectedAgent.id,
        shifts: toShiftPayload(shifts),
        maxActive: Number(String(maxActive).trim()),
      });
      setSuccessMessage(`Saved shifts and capacity for ${displayName(selectedAgent.username)}.`);
    } catch (error) {
      setSaveError(error);
    }
  }

  async function handleShiftsSubmit(event) {
    event.preventDefault();
    if (!canSaveShifts || isSavingShifts) return;

    setShiftSaveError(null);
    setShiftSuccessMessage('');

    const nextShiftErrors = shifts.map(shift => validateShiftWindow(shift));
    setShiftErrors(nextShiftErrors);
    if (nextShiftErrors.some(Boolean)) {
      return;
    }

    try {
      await onSaveShifts({
        agentId: selectedAgent.id,
        shifts: toShiftPayload(shifts),
      });
      setShiftSuccessMessage(`Saved shift windows for ${displayName(selectedAgent.username)}.`);
    } catch (error) {
      setShiftSaveError(error);
    }
  }

  async function handleCapacitySubmit(event) {
    event.preventDefault();
    if (!canSaveCapacity || isSavingCapacity) return;

    setCapacitySaveError(null);
    setCapacitySuccessMessage('');

    const validationError = validateMaxActive(maxActive);
    setMaxActiveError(validationError || '');
    if (validationError) {
      return;
    }

    try {
      await onSaveCapacity({
        agentId: selectedAgent.id,
        maxActive: Number(String(maxActive).trim()),
      });
      setCapacitySuccessMessage(`Saved capacity for ${displayName(selectedAgent.username)}.`);
    } catch (error) {
      setCapacitySaveError(error);
    }
  }

  const capacityFieldBlock = (
    <div>
      <label htmlFor="routing-max-active">Maximum active tickets</label>
      <input
        id="routing-max-active"
        type="number"
        min={0}
        step={1}
        value={maxActive}
        onChange={handleMaxActiveChange}
        disabled={hasSplitHandlers ? (!canSaveCapacity || isSavingCapacity) : busy}
        placeholder="e.g. 5 (0 means no available slots)"
        aria-invalid={Boolean(maxActiveError)}
        aria-describedby={maxActiveError ? 'routing-max-active-error' : 'routing-max-active-hint'}
      />
      <p id="routing-max-active-hint" className="field-hint mt-1">
        Schema constraint: whole number &gt;= 0 (0 means no available slots).
      </p>
      {maxActiveError && (
        <p id="routing-max-active-error" className="alert mt-2" role="alert">
          {maxActiveError}
        </p>
      )}
    </div>
  );

  const shiftsFieldBlock = (
    <div className={hasSplitHandlers ? '' : 'mt-5'}>
      <div className="flex items-center justify-between gap-3">
        <h3>Shift windows (UTC)</h3>
        <button
          type="button"
          className="button button-secondary button-small"
          onClick={addShiftRow}
          disabled={hasSplitHandlers ? isSavingShifts : busy}
        >
          <Icon name="plus" size={14} />
          Add shift
        </button>
      </div>
      <p className="field-hint mt-1">
        Inclusive start, exclusive end. End time must be after start time.
      </p>

      {!shifts.length ? (
        <p className="muted mt-3">No shift windows configured.</p>
      ) : (
        <div className="flex flex-col gap-3 mt-3">
          {shifts.map((shift, index) => (
            <div key={index} className="rounded-lg border border-(--line) p-3">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label htmlFor={`shift-start-${index}`}>Shift {index + 1} start (UTC)</label>
                  <input
                    id={`shift-start-${index}`}
                    type="datetime-local"
                    value={shift.startsAt}
                    onChange={event => updateShiftRow(index, 'startsAt', event.target.value)}
                    disabled={hasSplitHandlers ? isSavingShifts : busy}
                  />
                </div>
                <div>
                  <label htmlFor={`shift-end-${index}`}>Shift {index + 1} end (UTC)</label>
                  <input
                    id={`shift-end-${index}`}
                    type="datetime-local"
                    value={shift.endsAt}
                    onChange={event => updateShiftRow(index, 'endsAt', event.target.value)}
                    disabled={hasSplitHandlers ? isSavingShifts : busy}
                  />
                </div>
              </div>
              {shiftErrors[index] && (
                <p className="alert mt-2" role="alert">
                  {shiftErrors[index]}
                </p>
              )}
              <button
                type="button"
                className="button button-secondary button-small mt-3"
                onClick={() => removeShiftRow(index)}
                disabled={hasSplitHandlers ? isSavingShifts : busy}
              >
                Remove shift {index + 1}
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );

  if (hasSplitHandlers) {
    return (
      <div className="admin-form mt-4">
        <p className="field-hint mb-3">
          Configuring shifts (UTC) and capacity for{' '}
          <strong>{displayName(selectedAgent.username)}</strong> (Agent #{selectedAgent.id}).
        </p>

        <form onSubmit={handleCapacitySubmit} noValidate>
          {capacityFieldBlock}
          {!canSaveCapacity && (
            <p className="field-hint mt-2">
              Capacity saving will be enabled once wired to the capacity API.
            </p>
          )}
          <Alert error={capacitySaveError} />
          <Alert success>{capacitySuccessMessage}</Alert>
          <button
            type="submit"
            className="button button-primary mt-4"
            disabled={!canSaveCapacity || isSavingCapacity}
          >
            {isSavingCapacity ? 'Saving capacity…' : 'Save capacity'}
          </button>
        </form>

        <form className="mt-6 pt-5 border-t border-(--line)" onSubmit={handleShiftsSubmit} noValidate>
          {shiftsFieldBlock}
          <Alert error={shiftSaveError} />
          <Alert success>{shiftSuccessMessage}</Alert>
          <button
            type="submit"
            className="button button-primary mt-4"
            disabled={!canSaveShifts || isSavingShifts}
          >
            {isSavingShifts ? 'Saving shifts…' : 'Save shifts'}
          </button>
        </form>
      </div>
    );
  }

  return (
    <form className="admin-form mt-4" onSubmit={handleCombinedSubmit} noValidate>
      <p className="field-hint mb-3">
        Configuring shifts (UTC) and capacity for{' '}
        <strong>{displayName(selectedAgent.username)}</strong> (Agent #{selectedAgent.id}).
      </p>

      {capacityFieldBlock}
      {shiftsFieldBlock}

      <Alert error={saveError} />
      <Alert success>{successMessage}</Alert>

      <button
        type="submit"
        className="button button-primary mt-5"
        disabled={!isCombinedApiAvailable || isSaving}
      >
        {isSaving ? 'Saving configuration…' : 'Save shifts & capacity'}
      </button>
    </form>
  );
}

export default function AgentShiftCapacityForm({
  selectedAgent = null,
  initialShifts = [],
  initialMaxActive = null,
  isLoadingConfig = false,
  configError = null,
  onRetryConfig,
  onSaveShifts,
  isSavingShifts = false,
  onSaveCapacity,
  isSavingCapacity = false,
  onSaveConfig,
  isSaving = false,
}) {
  const isAnyApiAvailable =
    typeof onSaveConfig === 'function' ||
    typeof onSaveShifts === 'function' ||
    typeof onSaveCapacity === 'function';
  const shiftSignature = initialShifts
    .map(shift => `${shift.startsAt || ''}-${shift.endsAt || ''}`)
    .join('|');
  const capacitySignature = String(initialMaxActive ?? '');
  const editorKey = String(selectedAgent?.id || 'none');

  return (
    <section className="panel p-6" aria-labelledby="routing-shift-capacity-heading">
      <div className="panel-heading">
        <div>
          <span className="form-icon">
            <Icon name="clock" />
          </span>
          <h2 id="routing-shift-capacity-heading">Shifts &amp; capacity</h2>
          <p>
            Define UTC shift windows and the maximum number of active tickets an agent can hold.
          </p>
        </div>
      </div>

      {!isAnyApiAvailable && (
        <div className="info-note mb-4" role="status">
          Client validation reflects <code>V1__routing_foundation.sql</code> (
          <code>ends_at &gt; starts_at</code> UTC, <code>max_active &gt;= 0</code>). Loading and
          saving require Ankit&apos;s agent configuration API (not yet implemented in{' '}
          <code>routing-service</code>).
        </div>
      )}

      {!selectedAgent ? (
        <p className="field-hint">
          Select an enabled agent in Agent skill assignment to configure shifts and capacity.
        </p>
      ) : configError ? (
        <RetryState
          error={configError}
          onRetry={onRetryConfig}
          title="Unable to load shifts and capacity"
          compact
        />
      ) : isLoadingConfig ? (
        <LoadingState message="Loading shift and capacity configuration…" compact />
      ) : (
        <AgentShiftCapacityEditor
          key={editorKey}
          selectedAgent={selectedAgent}
          initialShifts={initialShifts}
          initialMaxActive={initialMaxActive}
          shiftSignature={shiftSignature}
          capacitySignature={capacitySignature}
          onSaveShifts={onSaveShifts}
          isSavingShifts={isSavingShifts}
          onSaveCapacity={onSaveCapacity}
          isSavingCapacity={isSavingCapacity}
          onSaveConfig={onSaveConfig}
          isSaving={isSaving}
        />
      )}
    </section>
  );
}
