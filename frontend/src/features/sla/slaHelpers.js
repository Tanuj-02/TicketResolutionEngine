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
