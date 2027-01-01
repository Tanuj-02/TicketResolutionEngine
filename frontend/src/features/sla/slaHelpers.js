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

const SLA_QUEUE_GROUP_RANK = {
  BREACHED: 0,
  DUE_SOON: 1,
  ON_TRACK: 2,
  UNAVAILABLE: 3,
  RESOLVED: 4,
};

function resolvedOutcomeRank(outcome) {
  if (outcome === 'LATE') return 0;
  if (outcome === 'ON_TIME') return 1;
  return 2;
}

/**
 * Returns a new deterministically sorted array for the agent queue:
 * 1. Breached (unresolved) — earliest dueAt first
 * 2. Due soon (unresolved) — earliest dueAt first
 * 3. On track (unresolved) — earliest dueAt first
 * 4. Pending / unavailable SLA (unresolved) — ticket id asc
 * 5. Resolved/closed — late before on-time, most recently resolved first
 *
 * Does not mutate the input array or Redux/RTK Query state.
 */
export function sortAgentTicketsBySla(tickets, slaByTicketId, nowMs = Date.now()) {
  if (!Array.isArray(tickets)) return [];
  const lookup = slaByTicketId instanceof Map ? slaByTicketId : new Map();

  return tickets
    .map(ticket => {
      const sla = lookup.get(ticket.id) || null;
      const state = deriveSlaState(sla, ticket.status, nowMs);
      return { ticket, sla, state };
    })
    .sort((a, b) => {
      const rankDiff = (SLA_QUEUE_GROUP_RANK[a.state.key] ?? 3) - (SLA_QUEUE_GROUP_RANK[b.state.key] ?? 3);
      if (rankDiff !== 0) return rankDiff;

      if (a.state.key === 'RESOLVED') {
        const outcomeDiff = resolvedOutcomeRank(a.state.outcome) - resolvedOutcomeRank(b.state.outcome);
        if (outcomeDiff !== 0) return outcomeDiff;

        const aResolved = parseUtcInstant(a.sla?.resolvedAt) ?? -Infinity;
        const bResolved = parseUtcInstant(b.sla?.resolvedAt) ?? -Infinity;
        if (bResolved !== aResolved) return bResolved - aResolved;
      } else {
        const aDue = parseUtcInstant(a.sla?.dueAt) ?? Infinity;
        const bDue = parseUtcInstant(b.sla?.dueAt) ?? Infinity;
        if (aDue !== bDue) return aDue - bDue;
      }

      return (a.ticket.id ?? 0) - (b.ticket.id ?? 0);
    })
    .map(entry => entry.ticket);
}

/**
 * Filters assigned agent tickets by authoritative SLA state.
 * Supported filters: 'ALL', 'DUE_SOON', 'BREACHED'.
 *
 * Resolved/closed tickets and tickets missing SLA records are never included
 * in active 'DUE_SOON' or 'BREACHED' filters.
 * Does not mutate the input array or Redux/RTK Query state.
 */
export function filterTicketsBySla(tickets, slaByTicketId, slaFilter = 'ALL', nowMs = Date.now()) {
  if (!Array.isArray(tickets)) return [];
  if (!slaFilter || slaFilter === 'ALL') {
    return [...tickets];
  }

  const lookup = slaByTicketId instanceof Map ? slaByTicketId : new Map();
  return tickets.filter(ticket => {
    const sla = lookup.get(ticket.id) || null;
    const state = deriveSlaState(sla, ticket.status, nowMs);
    if (slaFilter === 'BREACHED') {
      return state.key === 'BREACHED';
    }
    if (slaFilter === 'DUE_SOON') {
      return state.key === 'DUE_SOON';
    }
    return true;
  });
}

/**
 * Computes full-queue SLA counts for an agent's assigned tickets.
 * Each unique ticket is counted at most once.
 * Resolved/closed tickets are excluded from active dueSoon and breached counts.
 * Tickets missing SLA records are counted under unavailable.
 */
export function computeAgentSlaCounts(tickets, slaByTicketId, nowMs = Date.now()) {
  const counts = { total: 0, dueSoon: 0, breached: 0, unavailable: 0 };
  if (!Array.isArray(tickets) || !tickets.length) {
    return counts;
  }

  const lookup = slaByTicketId instanceof Map ? slaByTicketId : new Map();
  const seenIds = new Set();

  for (const ticket of tickets) {
    if (!ticket) continue;
    if (ticket.id != null) {
      if (seenIds.has(ticket.id)) continue;
      seenIds.add(ticket.id);
    }

    counts.total += 1;
    const sla = lookup.get(ticket.id) || null;
    const state = deriveSlaState(sla, ticket.status, nowMs);

    if (state.key === 'BREACHED') {
      counts.breached += 1;
    } else if (state.key === 'DUE_SOON') {
      counts.dueSoon += 1;
    } else if (state.key === 'UNAVAILABLE') {
      counts.unavailable += 1;
    }
  }

  return counts;
}

/**
 * Formats an explicit, unambiguous SLA deadline summary for the agent queue.
 * Never substitutes warnAt for a missing dueAt deadline.
 */
export function formatSlaDueSummary(sla, ticketStatus, nowMs = Date.now()) {
  const state = deriveSlaState(sla, ticketStatus, nowMs);
  const dueMs = parseUtcInstant(sla?.dueAt);
  const isResolved = state.key === 'RESOLVED';

  if (dueMs === null) {
    return {
      label: 'No deadline yet',
      detail: isResolved ? 'No SLA deadline recorded' : 'SLA record pending',
      utcTitle: null,
      iso: null,
      isMissing: true,
      isResolved,
    };
  }

  const iso = new Date(dueMs).toISOString();
  const label = formatLocalDateTime(iso);
  const resolvedMs = parseUtcInstant(sla?.resolvedAt);

  if (isResolved) {
    return {
      label,
      detail: resolvedMs !== null
        ? `Resolved ${formatLocalDateTime(new Date(resolvedMs).toISOString())}`
        : 'Countdown stopped',
      utcTitle: `Due (UTC): ${iso}`,
      iso,
      isMissing: false,
      isResolved: true,
    };
  }

  return {
    label,
    detail: formatRemainingDuration(iso, nowMs),
    utcTitle: `Due (UTC): ${iso}`,
    iso,
    isMissing: false,
    isResolved: false,
  };
}
