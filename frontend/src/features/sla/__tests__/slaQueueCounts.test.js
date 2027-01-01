import { describe, expect, it } from 'vitest';
import { computeAgentSlaCounts } from '../slaHelpers';

describe('computeAgentSlaCounts', () => {
  const nowMs = Date.parse('2026-12-31T12:00:00Z');

  it('counts total, active due-soon, active breached, and unavailable SLA without double-counting', () => {
    const tickets = [
      { id: 1, status: 'IN_PROGRESS' }, // On track
      { id: 2, status: 'IN_PROGRESS' }, // Due soon
      { id: 3, status: 'IN_PROGRESS' }, // Active breached
      { id: 3, status: 'IN_PROGRESS' }, // Duplicate id must not double count
      { id: 4, status: 'RESOLVED' },    // Resolved late (excluded from active breached)
      { id: 5, status: 'CLOSED' },      // Closed after dueAt (excluded from active breached)
      { id: 6, status: 'ASSIGNED' },    // Missing SLA (counted in unavailable)
    ];

    const slaByTicketId = new Map([
      [1, { ticketId: 1, warnAt: '2026-12-31T14:00:00Z', dueAt: '2026-12-31T15:00:00Z', status: 'ON_TRACK' }],
      [2, { ticketId: 2, warnAt: '2026-12-31T11:50:00Z', dueAt: '2026-12-31T12:20:00Z', status: 'DUE_SOON' }],
      [3, { ticketId: 3, warnAt: '2026-12-31T10:30:00Z', dueAt: '2026-12-31T11:00:00Z', status: 'BREACHED' }],
      [4, { ticketId: 4, dueAt: '2026-12-31T10:00:00Z', resolvedAt: '2026-12-31T10:30:00Z', status: 'RESOLVED_LATE', outcome: 'LATE' }],
      [5, { ticketId: 5, dueAt: '2026-12-31T10:00:00Z', status: 'BREACHED' }],
    ]);

    expect(computeAgentSlaCounts(tickets, slaByTicketId, nowMs)).toEqual({
      total: 6,
      dueSoon: 1,
      breached: 1,
      unavailable: 1,
    });
  });

  it('returns zeroes for an empty or null queue', () => {
    expect(computeAgentSlaCounts([], new Map(), nowMs)).toEqual({
      total: 0,
      dueSoon: 0,
      breached: 0,
      unavailable: 0,
    });
    expect(computeAgentSlaCounts(null, new Map(), nowMs)).toEqual({
      total: 0,
      dueSoon: 0,
      breached: 0,
      unavailable: 0,
    });
  });
});
