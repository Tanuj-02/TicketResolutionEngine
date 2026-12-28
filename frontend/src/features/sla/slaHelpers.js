/**
 * Pure UTC timestamp and SLA duration formatting helpers.
 * All backend SLA timestamps are UTC ISO-8601 instants.
 */

export function parseUtcInstant(value) {
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  if (!trimmed) return null;

  // Treat ISO timestamps without an explicit offset as UTC so they never drift by local timezone.
  const hasZone = /([zZ]|[+-]\d{2}:\d{2})$/.test(trimmed);
  const normalized = hasZone ? trimmed : `${trimmed}Z`;
  const timestamp = Date.parse(normalized);
  return Number.isNaN(timestamp) ? null : timestamp;
}

export function formatLocalDateTime(value) {
  const timestamp = parseUtcInstant(value);
  if (timestamp === null) return 'Unavailable';

  return new Intl.DateTimeFormat(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZoneName: 'short',
  }).format(new Date(timestamp));
}

export function formatDurationParts(absMs) {
  const totalMinutes = Math.floor(absMs / 60000);
  if (totalMinutes <= 0) {
    return absMs > 0 ? '< 1m' : '0m';
  }

  const days = Math.floor(totalMinutes / 1440);
  const hours = Math.floor((totalMinutes % 1440) / 60);
  const minutes = totalMinutes % 60;

  const parts = [];
  if (days > 0) parts.push(`${days}d`);
  if (hours > 0) parts.push(`${hours}h`);
  if (days === 0 && minutes > 0) parts.push(`${minutes}m`);
  return parts.join(' ');
}

export function formatRemainingDuration(dueAt, nowMs = Date.now()) {
  const dueMs = parseUtcInstant(dueAt);
  if (dueMs === null || !Number.isFinite(nowMs)) {
    return 'Deadline unavailable';
  }

  const diffMs = dueMs - nowMs;
  if (diffMs === 0) {
    return 'Due now';
  }

  if (diffMs > 0) {
    const label = formatDurationParts(diffMs);
    return `${label} remaining`;
  }

  const overdueMs = Math.abs(diffMs);
  const overdueMinutes = Math.floor(overdueMs / 60000);
  const label = overdueMinutes <= 0 ? '< 1m' : formatDurationParts(overdueMs);
  return `${label} overdue`;
}

/**
 * Derives the agent-facing SLA display state from backend SLA fields and
 * confirmed sla-service semantics (exact boundary: resolvedAt <= dueAt is on time).
 *
 * Clearly distinguishes persisted backend alerts/statuses from provisional
 * client-derived countdown states.
 */
export function deriveSlaState(sla, ticketStatus, nowMs = Date.now()) {
  const isTicketSolved = ticketStatus === 'RESOLVED' || ticketStatus === 'CLOSED';
  const resolvedMs = parseUtcInstant(sla?.resolvedAt);
  const dueMs = parseUtcInstant(sla?.dueAt);
  const warnMs = parseUtcInstant(sla?.warnAt);

  const alerts = Array.isArray(sla?.alerts) ? sla.alerts : [];
  const breachAlert = alerts.find(alert => alert?.kind === 'BREACH') || null;
  const warningAlert = alerts.find(alert => alert?.kind === 'WARNING') || null;

  const backendStatus = typeof sla?.status === 'string' ? sla.status.toUpperCase() : null;
  const backendOutcome = typeof sla?.outcome === 'string' ? sla.outcome.toUpperCase() : null;

  // Resolved or closed tickets always stop active countdowns.
  if (resolvedMs !== null || isTicketSolved) {
    let outcome = null;
    if (backendOutcome === 'ON_TIME' || backendOutcome === 'RESOLVED_ON_TIME') {
      outcome = 'ON_TIME';
    } else if (backendOutcome === 'LATE' || backendOutcome === 'RESOLVED_LATE') {
      outcome = 'LATE';
    } else if (resolvedMs !== null && dueMs !== null) {
      outcome = resolvedMs <= dueMs ? 'ON_TIME' : 'LATE';
    } else if (breachAlert) {
      outcome = 'LATE';
    }

    return {
      key: 'RESOLVED',
      label: 'Resolved',
      outcome,
      outcomeLabel:
        outcome === 'ON_TIME'
          ? 'Resolved on time'
          : outcome === 'LATE'
            ? 'Resolved late'
            : 'Resolved (SLA outcome unavailable)',
      isProvisional: false,
      isCountdownActive: false,
      warningAlert,
      breachAlert,
    };
  }

  // No deadline recorded yet (e.g., SLA record missing or pending creation event).
  if (dueMs === null) {
    return {
      key: 'UNAVAILABLE',
      label: 'SLA pending',
      outcome: null,
      outcomeLabel: null,
      isProvisional: false,
      isCountdownActive: false,
      warningAlert,
      breachAlert,
    };
  }

  // Persisted backend breach takes precedence.
  if (backendStatus === 'BREACHED' || breachAlert) {
    return {
      key: 'BREACHED',
      label: 'Breached',
      outcome: null,
      outcomeLabel: null,
      isProvisional: false,
      isCountdownActive: true,
      warningAlert,
      breachAlert,
    };
  }

  // Past dueAt without a persisted backend breach record: mark as provisional.
  if (Number.isFinite(nowMs) && nowMs > dueMs) {
    return {
      key: 'BREACHED',
      label: 'Breached',
      outcome: null,
      outcomeLabel: null,
      isProvisional: true,
      isCountdownActive: true,
      warningAlert,
      breachAlert,
    };
  }

  // Persisted warning alert or explicit warning status takes precedence.
  if (backendStatus === 'DUE_SOON' || backendStatus === 'WARNING' || warningAlert) {
    return {
      key: 'DUE_SOON',
      label: 'Due soon',
      outcome: null,
      outcomeLabel: null,
      isProvisional: false,
      isCountdownActive: true,
      warningAlert,
      breachAlert,
    };
  }

  // Inside warning window (inclusive start and end) without a persisted warning alert yet.
  if (warnMs !== null && Number.isFinite(nowMs) && nowMs >= warnMs && nowMs <= dueMs) {
    return {
      key: 'DUE_SOON',
      label: 'Due soon',
      outcome: null,
      outcomeLabel: null,
      isProvisional: true,
      isCountdownActive: true,
      warningAlert,
      breachAlert,
    };
  }

  return {
    key: 'ON_TRACK',
    label: 'On track',
    outcome: null,
    outcomeLabel: null,
    isProvisional: false,
    isCountdownActive: true,
    warningAlert,
    breachAlert,
  };
}

export function formatOverdueMinutes(minutes) {
  if (typeof minutes !== 'number' || !Number.isFinite(minutes) || minutes < 0) {
    return '—';
  }
  if (minutes === 0) {
    return '< 1m';
  }
  return formatDurationParts(minutes * 60000);
}
