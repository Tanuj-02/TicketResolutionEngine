import { describe, expect, it } from 'vitest';
import { formatSlaDueSummary } from '../slaHelpers';

describe('formatSlaDueSummary', () => {
  const nowMs = Date.parse('2026-12-31T12:00:00Z');

  it('formats valid unresolved deadline with UTC title and remaining duration', () => {
    const summary = formatSlaDueSummary(
      { dueAt: '2026-12-31T14:15:00Z', warnAt: '2026-12-31T13:45:00Z', status: 'ON_TRACK' },
      'IN_PROGRESS',
      nowMs
    );

    expect(summary.isMissing).toBe(false);
    expect(summary.isResolved).toBe(false);
    expect(summary.iso).toBe('2026-12-31T14:15:00.000Z');
    expect(summary.utcTitle).toBe('Due (UTC): 2026-12-31T14:15:00.000Z');
    expect(summary.detail).toBe('2h 15m remaining');
  });

  it('stops countdown for resolved tickets and shows resolved timestamp', () => {
    const summary = formatSlaDueSummary(
      { dueAt: '2026-12-31T14:00:00Z', resolvedAt: '2026-12-31T13:30:00Z', status: 'RESOLVED_ON_TIME' },
      'RESOLVED',
      nowMs
    );

    expect(summary.isMissing).toBe(false);
    expect(summary.isResolved).toBe(true);
    expect(summary.detail).toMatch(/^Resolved /);
    expect(summary.detail).not.toMatch(/remaining|overdue/i);
  });

  it('does not substitute warnAt when dueAt is missing or invalid', () => {
    const missing = formatSlaDueSummary(
      { warnAt: '2026-12-31T13:45:00Z', dueAt: null },
      'ASSIGNED',
      nowMs
    );
    expect(missing).toEqual({
      label: 'No deadline yet',
      detail: 'SLA record pending',
      utcTitle: null,
      iso: null,
      isMissing: true,
      isResolved: false,
    });

    const invalid = formatSlaDueSummary({ dueAt: 'invalid-timestamp' }, 'ASSIGNED', nowMs);
    expect(invalid.isMissing).toBe(true);
    expect(invalid.iso).toBeNull();
  });
});
