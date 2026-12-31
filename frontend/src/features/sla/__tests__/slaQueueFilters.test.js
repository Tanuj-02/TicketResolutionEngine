import { describe, expect, it } from 'vitest';
import { filterTicketsBySla } from '../slaHelpers';

describe('filterTicketsBySla', () => {
  const nowMs = Date.parse('2026-12-31T12:00:00Z');

  const tickets = [
    { id: 1, status: 'IN_PROGRESS' }, // On track
    { id: 2, status: 'IN_PROGRESS' }, // Due soon
    { id: 3, status: 'IN_PROGRESS' }, // Active breached
    { id: 4, status: 'RESOLVED' },    // Resolved late (must NOT be in active BREACHED)
    { id: 5, status: 'CLOSED' },      // Closed after dueAt (must NOT be in active BREACHED)
    { id: 6, status: 'ASSIGNED' },    // Missing SLA record
  ];

  const slaByTicketId = new Map([
    [1, { ticketId: 1, warnAt: '2026-12-31T14:00:00Z', dueAt: '2026-12-31T15:00:00Z', status: 'ON_TRACK' }],
    [2, { ticketId: 2, warnAt: '2026-12-31T11:50:00Z', dueAt: '2026-12-31T12:20:00Z', status: 'DUE_SOON' }],
    [3, { ticketId: 3, warnAt: '2026-12-31T10:30:00Z', dueAt: '2026-12-31T11:00:00Z', status: 'BREACHED' }],
    [4, { ticketId: 4, warnAt: '2026-12-31T09:00:00Z', dueAt: '2026-12-31T10:00:00Z', resolvedAt: '2026-12-31T10:30:00Z', status: 'RESOLVED_LATE', outcome: 'LATE' }],
    [5, { ticketId: 5, warnAt: '2026-12-31T09:00:00Z', dueAt: '2026-12-31T10:00:00Z', status: 'BREACHED' }],
  ]);

  it('returns all tickets without mutating input for ALL filter', () => {
    const result = filterTicketsBySla(tickets, slaByTicketId, 'ALL', nowMs);
    expect(result.map(t => t.id)).toEqual([1, 2, 3, 4, 5, 6]);
    expect(result).not.toBe(tickets);
  });

  it('selects only unresolved due-soon tickets for DUE_SOON filter', () => {
    const result = filterTicketsBySla(tickets, slaByTicketId, 'DUE_SOON', nowMs);
    expect(result.map(t => t.id)).toEqual([2]);
  });

  it('selects only active breached tickets and excludes resolved, closed, and missing-SLA tickets', () => {
    const result = filterTicketsBySla(tickets, slaByTicketId, 'BREACHED', nowMs);
    expect(result.map(t => t.id)).toEqual([3]);
  });

  it('handles empty or null inputs safely', () => {
    expect(filterTicketsBySla([], slaByTicketId, 'BREACHED', nowMs)).toEqual([]);
    expect(filterTicketsBySla(null, slaByTicketId, 'DUE_SOON', nowMs)).toEqual([]);
  });
});
