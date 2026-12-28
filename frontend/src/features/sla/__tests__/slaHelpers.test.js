import { describe, expect, it } from 'vitest';
import {
  deriveSlaState,
  formatLocalDateTime,
  formatOverdueMinutes,
  formatRemainingDuration,
  parseUtcInstant,
} from '../slaHelpers';

describe('slaHelpers', () => {
  it('parses valid UTC instants safely and rejects invalid values', () => {
    expect(parseUtcInstant('2026-12-27T12:00:00Z')).toBe(Date.parse('2026-12-27T12:00:00Z'));
    expect(parseUtcInstant('2026-12-27T12:00:00')).toBe(Date.parse('2026-12-27T12:00:00Z'));
    expect(parseUtcInstant('not-a-date')).toBeNull();
    expect(parseUtcInstant('')).toBeNull();
    expect(parseUtcInstant(null)).toBeNull();
  });

  it('formats local date-time and falls back safely when invalid', () => {
    expect(formatLocalDateTime('2026-12-27T12:00:00Z')).not.toBe('Unavailable');
    expect(formatLocalDateTime('bad-date')).toBe('Unavailable');
    expect(formatLocalDateTime(undefined)).toBe('Unavailable');
  });

  it('formats remaining and overdue durations accurately', () => {
    const dueAt = '2026-12-27T12:00:00Z';
    const dueMs = Date.parse(dueAt);

    expect(formatRemainingDuration(dueAt, dueMs - (2 * 60 + 15) * 60000)).toBe('2h 15m remaining');
    expect(formatRemainingDuration(dueAt, dueMs - 30000)).toBe('< 1m remaining');
    expect(formatRemainingDuration(dueAt, dueMs)).toBe('Due now');
    expect(formatRemainingDuration(dueAt, dueMs + 30000)).toBe('< 1m overdue');
    expect(formatRemainingDuration(dueAt, dueMs + 45 * 60000)).toBe('45m overdue');
    expect(formatRemainingDuration(dueAt, dueMs + (26 * 60) * 60000)).toBe('1d 2h overdue');
    expect(formatRemainingDuration(null, dueMs)).toBe('Deadline unavailable');
  });

  it('derives On track, Due soon, Breached (provisional vs persisted), and Resolved boundary states', () => {
    const baseSla = {
      ticketId: 10,
      priority: 'HIGH',
      createdAt: '2026-12-27T10:00:00Z',
      warnAt: '2026-12-27T11:30:00Z',
      dueAt: '2026-12-27T12:00:00Z',
      resolvedAt: null,
      alerts: [],
    };

    // On track before warnAt
    const onTrack = deriveSlaState(baseSla, 'IN_PROGRESS', Date.parse('2026-12-27T11:00:00Z'));
    expect(onTrack).toMatchObject({ key: 'ON_TRACK', label: 'On track', isProvisional: false, isCountdownActive: true });

    // Provisional Due soon inside warning window
    const dueSoonProvisional = deriveSlaState(baseSla, 'IN_PROGRESS', Date.parse('2026-12-27T11:45:00Z'));
    expect(dueSoonProvisional).toMatchObject({ key: 'DUE_SOON', label: 'Due soon', isProvisional: true, isCountdownActive: true });

    // Persisted warning alert
    const dueSoonPersisted = deriveSlaState(
      { ...baseSla, alerts: [{ kind: 'WARNING', triggeredAt: '2026-12-27T11:30:00Z' }] },
      'IN_PROGRESS',
      Date.parse('2026-12-27T11:45:00Z')
    );
    expect(dueSoonPersisted).toMatchObject({ key: 'DUE_SOON', label: 'Due soon', isProvisional: false, isCountdownActive: true });

    // Provisional breach after dueAt without persisted alert
    const breachedProvisional = deriveSlaState(baseSla, 'IN_PROGRESS', Date.parse('2026-12-27T12:05:00Z'));
    expect(breachedProvisional).toMatchObject({ key: 'BREACHED', label: 'Breached', isProvisional: true, isCountdownActive: true });

    // Persisted breach alert
    const breachedPersisted = deriveSlaState(
      { ...baseSla, alerts: [{ kind: 'BREACH', triggeredAt: '2026-12-27T12:00:00Z' }] },
      'IN_PROGRESS',
      Date.parse('2026-12-27T12:05:00Z')
    );
    expect(breachedPersisted).toMatchObject({ key: 'BREACHED', label: 'Breached', isProvisional: false, isCountdownActive: true });

    // Exact deadline boundary: resolvedAt === dueAt is ON_TIME
    const exactBoundary = deriveSlaState(
      { ...baseSla, resolvedAt: '2026-12-27T12:00:00Z' },
      'RESOLVED',
      Date.parse('2026-12-27T13:00:00Z')
    );
    expect(exactBoundary).toMatchObject({
      key: 'RESOLVED',
      outcome: 'ON_TIME',
      outcomeLabel: 'Resolved on time',
      isCountdownActive: false,
    });

    // 1 millisecond past dueAt is LATE
    const oneMsLate = deriveSlaState(
      { ...baseSla, resolvedAt: '2026-12-27T12:00:00.001Z' },
      'RESOLVED',
      Date.parse('2026-12-27T13:00:00Z')
    );
    expect(oneMsLate).toMatchObject({
      key: 'RESOLVED',
      outcome: 'LATE',
      outcomeLabel: 'Resolved late',
      isCountdownActive: false,
    });

    // Resolved ticket with stale SLA payload missing resolvedAt still stops countdown
    const stalePayload = deriveSlaState(baseSla, 'RESOLVED', Date.parse('2026-12-27T14:00:00Z'));
    expect(stalePayload).toMatchObject({
      key: 'RESOLVED',
      isCountdownActive: false,
    });

    // Missing deadline returns UNAVAILABLE
    expect(deriveSlaState({ ticketId: 10 }, 'IN_PROGRESS', Date.parse('2026-12-27T11:00:00Z'))).toMatchObject({
      key: 'UNAVAILABLE',
      isCountdownActive: false,
    });
  });

  it('formats overdue minutes safely across sub-minute, minutes, hours, days, and invalid inputs', () => {
    expect(formatOverdueMinutes(260)).toBe('4h 20m');
    expect(formatOverdueMinutes(45)).toBe('45m');
    expect(formatOverdueMinutes(1500)).toBe('1d 1h');
    expect(formatOverdueMinutes(0)).toBe('< 1m');
    expect(formatOverdueMinutes(-5)).toBe('—');
    expect(formatOverdueMinutes(null)).toBe('—');
  });
});
