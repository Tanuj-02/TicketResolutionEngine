/**
 * Validation helpers aligned with routing-service V1 schema and README contracts:
 * - agent_shifts: UTC instants with CHECK (ends_at > starts_at)
 * - agent_capacities: integer max_active with CHECK (max_active >= 0)
 *
 * Re-verify against Ankit's HTTP DTO validation annotations once those endpoints land.
 */

export function toUtcDateTimeInput(isoString) {
  if (!isoString || typeof isoString !== 'string') return '';
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return '';
  return date.toISOString().slice(0, 16);
}

export function toUtcIsoInstant(dateTimeValue) {
  if (!dateTimeValue || typeof dateTimeValue !== 'string') return null;
  const trimmed = dateTimeValue.trim();
  if (!trimmed) return null;

  // Treat datetime-local inputs ("YYYY-MM-DDTHH:mm" or with seconds) explicitly as UTC.
  const hasZone = /([zZ]|[+-]\d{2}:\d{2})$/.test(trimmed);
  const normalized = hasZone ? trimmed : `${trimmed}${trimmed.length === 16 ? ':00' : ''}Z`;
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) return null;
  return date.toISOString();
}

export function validateMaxActive(rawValue) {
  const stringValue = rawValue == null ? '' : String(rawValue).trim();
  if (!stringValue) {
    return 'Maximum active tickets is required.';
  }
  if (!/^-?\d+$/.test(stringValue)) {
    return 'Maximum active tickets must be a whole number.';
  }
  const numericValue = Number(stringValue);
  if (!Number.isSafeInteger(numericValue) || numericValue < 0) {
    return 'Maximum active tickets must be 0 or greater.';
  }
  return null;
}

export function validateShiftWindow(shift) {
  const startsRaw = shift?.startsAt ?? '';
  const endsRaw = shift?.endsAt ?? '';

  if (!String(startsRaw).trim() || !String(endsRaw).trim()) {
    return 'Both shift start and end times (UTC) are required.';
  }

  const startsIso = toUtcIsoInstant(startsRaw);
  const endsIso = toUtcIsoInstant(endsRaw);

  if (!startsIso || !endsIso) {
    return 'Shift times must be valid UTC date-time values.';
  }

  if (Date.parse(endsIso) <= Date.parse(startsIso)) {
    return 'Shift end time must be after the start time.';
  }

  return null;
}

export function validateAgentShiftCapacity(shifts, maxActive) {
  const maxActiveError = validateMaxActive(maxActive);
  const shiftErrors = (shifts || []).map(shift => validateShiftWindow(shift));
  const hasShiftErrors = shiftErrors.some(Boolean);

  return {
    isValid: !maxActiveError && !hasShiftErrors,
    maxActiveError,
    shiftErrors,
  };
}
