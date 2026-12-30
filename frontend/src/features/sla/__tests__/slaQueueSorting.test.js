import { describe, expect, it } from 'vitest';
import { sortAgentTicketsBySla } from '../slaHelpers';

describe('sortAgentTicketsBySla', () => {
  const nowMs = Date.parse('2026-12-30T12:00:00Z');

  it('orders breached, due soon, on track, pending/unavailable, then resolved (late before on time)', () => {
    const tickets = [
      { id: 1, status: 'RESOLVED' },
      { id: 2, status: 'IN_PROGRESS' },
      { id: 3, status: 'ASSIGNED' },
      { id: 4, status: 'IN_PROGRESS' },
      { id: 5, status: 'RESOLVED' },
      { id: 6, status: 'IN_PROGRESS' },
      { id: 7, status: 'IN_PROGRESS' },
    ];
    const originalIds = tickets.map(t => t.id);

    const slaByTicketId = new Map([
      // Ticket 1: resolved on time (exact boundary resolvedAt === dueAt)
      [1, { ticketId: 1, dueAt: '2026-12-30T11:00:00Z', resolvedAt: '2026-12-30T11:00:00Z', status: 'RESOLVED_ON_TIME', outcome: 'ON_TIME' }],
      // Ticket 2: on track
      [2, { ticketId: 2, warnAt: '2026-12-30T14:00:00Z', dueAt: '2026-12-30T15:00:00Z', status: 'ON_TRACK' }],
      // Ticket 3: missing SLA record (not in map)
      // Ticket 4: breached (later dueAt)
      [4, { ticketId: 4, warnAt: '2026-12-30T11:00:00Z', dueAt: '2026-12-30T11:30:00Z', status: 'BREACHED' }],
      // Ticket 5: resolved late
      [5, { ticketId: 5, dueAt: '2026-12-30T10:00:00Z', resolvedAt: '2026-12-30T10:15:00Z', status: 'RESOLVED_LATE', outcome: 'LATE' }],
      // Ticket 6: breached (earlier dueAt -> should sort before ticket 4)
      [6, { ticketId: 6, warnAt: '2026-12-30T10:00:00Z', dueAt: '2026-12-30T10:30:00Z', status: 'BREACHED' }],
      // Ticket 7: due soon
      [7, { ticketId: 7, warnAt: '2026-12-30T11:50:00Z', dueAt: '2026-12-30T12:20:00Z', status: 'DUE_SOON' }],
    ]);

    const sorted = sortAgentTicketsBySla(tickets, slaByTicketId, nowMs);

    expect(sorted.map(t => t.id)).toEqual([6, 4, 7, 2, 3, 5, 1]);
    // Input array must not be mutated.
    expect(tickets.map(t => t.id)).toEqual(originalIds);
  });

  it('breaks ties deterministically by ticket id', () => {
    const tickets = [
      { id: 20, status: 'IN_PROGRESS' },
      { id: 10, status: 'IN_PROGRESS' },
    ];
    const slaByTicketId = new Map([
      [20, { ticketId: 20, warnAt: '2026-12-30T11:00:00Z', dueAt: '2026-12-30T11:30:00Z', status: 'BREACHED' }],
      [10, { ticketId: 10, warnAt: '2026-12-30T11:00:00Z', dueAt: '2026-12-30T11:30:00Z', status: 'BREACHED' }],
    ]);

    expect(sortAgentTicketsBySla(tickets, slaByTicketId, nowMs).map(t => t.id)).toEqual([10, 20]);
  });

  it('handles empty or missing inputs safely', () => {
    expect(sortAgentTicketsBySla([], new Map(), nowMs)).toEqual([]);
    expect(sortAgentTicketsBySla(null, new Map(), nowMs)).toEqual([]);
  });
});
