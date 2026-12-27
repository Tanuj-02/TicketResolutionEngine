import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import TicketSlaPanel from '../TicketSlaPanel';

const mockRefetch = vi.fn();
let mockSlaQueryState = {};

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useTicketSlaQuery: () => mockSlaQueryState,
  };
});

const ACTIVE_TICKET = { id: 42, status: 'IN_PROGRESS' };

describe('TicketSlaPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockSlaQueryState = {
      data: undefined,
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockRefetch,
    };
  });

  it('shows loading state while SLA details load', () => {
    mockSlaQueryState = { ...mockSlaQueryState, isLoading: true };
    render(<TicketSlaPanel ticket={ACTIVE_TICKET} />);
    expect(screen.getByText('Loading SLA details…')).toBeInTheDocument();
  });

  it('handles missing SLA record (404) without crashing', () => {
    mockSlaQueryState = { ...mockSlaQueryState, error: { status: 404 } };
    render(<TicketSlaPanel ticket={ACTIVE_TICKET} />);
    expect(screen.getByText('No SLA record is available for this ticket yet.')).toBeInTheDocument();
  });

  it('handles unauthorized (403) response safely', () => {
    mockSlaQueryState = { ...mockSlaQueryState, error: { status: 403 } };
    render(<TicketSlaPanel ticket={ACTIVE_TICKET} />);
    expect(screen.getByRole('alert')).toHaveTextContent('You do not have permission to view SLA details');
  });

  it('renders error with retry action on server failure', async () => {
    const user = userEvent.setup();
    mockSlaQueryState = {
      ...mockSlaQueryState,
      error: { status: 500, data: { message: 'Server error' } },
    };

    render(<TicketSlaPanel ticket={ACTIVE_TICKET} />);
    await user.click(screen.getByRole('button', { name: 'Retry SLA' }));
    expect(mockRefetch).toHaveBeenCalledTimes(1);
  });

  it('displays On track, deadline, and remaining duration', () => {
    mockSlaQueryState = {
      ...mockSlaQueryState,
      data: {
        ticketId: 42,
        priority: 'HIGH',
        warnAt: '2026-12-27T11:30:00Z',
        dueAt: '2026-12-27T12:00:00Z',
        resolvedAt: null,
        alerts: [],
      },
    };

    render(
      <TicketSlaPanel
        ticket={ACTIVE_TICKET}
        nowMs={Date.parse('2026-12-27T09:45:00Z')}
      />
    );

    expect(screen.getByText('On track')).toBeInTheDocument();
    expect(screen.getByText('2h 15m remaining')).toBeInTheDocument();
    expect(screen.getByText('HIGH')).toBeInTheDocument();
  });

  it('displays provisional notice for Due soon and Breached states without persisted alerts', () => {
    mockSlaQueryState = {
      ...mockSlaQueryState,
      data: {
        ticketId: 42,
        priority: 'HIGH',
        warnAt: '2026-12-27T11:30:00Z',
        dueAt: '2026-12-27T12:00:00Z',
        resolvedAt: null,
        alerts: [],
      },
    };

    const { rerender } = render(
      <TicketSlaPanel
        ticket={ACTIVE_TICKET}
        nowMs={Date.parse('2026-12-27T11:45:00Z')}
      />
    );
    expect(screen.getByText('Due soon')).toBeInTheDocument();
    expect(screen.getByText(/Provisional status based on current time/i)).toBeInTheDocument();

    rerender(
      <TicketSlaPanel
        ticket={ACTIVE_TICKET}
        nowMs={Date.parse('2026-12-27T12:45:00Z')}
      />
    );
    expect(screen.getByText('Breached')).toBeInTheDocument();
    expect(screen.getByText('45m overdue')).toBeInTheDocument();
  });

  it('displays persisted breach alert without provisional banner', () => {
    mockSlaQueryState = {
      ...mockSlaQueryState,
      data: {
        ticketId: 42,
        priority: 'CRITICAL',
        warnAt: '2026-12-27T11:50:00Z',
        dueAt: '2026-12-27T12:00:00Z',
        resolvedAt: null,
        alerts: [{ kind: 'BREACH', triggeredAt: '2026-12-27T12:00:00Z' }],
      },
    };

    render(
      <TicketSlaPanel
        ticket={ACTIVE_TICKET}
        nowMs={Date.parse('2026-12-27T12:10:00Z')}
      />
    );
    expect(screen.getByText('Breached')).toBeInTheDocument();
    expect(screen.getByText('Breach recorded')).toBeInTheDocument();
    expect(screen.queryByText(/Provisional status/i)).not.toBeInTheDocument();
  });

  it('stops countdown and shows final on-time or late outcome when resolved', () => {
    mockSlaQueryState = {
      ...mockSlaQueryState,
      data: {
        ticketId: 42,
        priority: 'HIGH',
        dueAt: '2026-12-27T12:00:00Z',
        resolvedAt: '2026-12-27T12:00:00Z',
        alerts: [],
      },
    };

    const { rerender } = render(
      <TicketSlaPanel
        ticket={{ id: 42, status: 'RESOLVED' }}
        nowMs={Date.parse('2026-12-27T15:00:00Z')}
      />
    );
    expect(screen.getAllByText('Resolved')).toHaveLength(2);
    expect(screen.getByText('Resolved on time')).toBeInTheDocument();
    expect(screen.queryByText(/remaining|overdue/i)).not.toBeInTheDocument();

    mockSlaQueryState = {
      ...mockSlaQueryState,
      data: {
        ticketId: 42,
        priority: 'HIGH',
        dueAt: '2026-12-27T12:00:00Z',
        resolvedAt: '2026-12-27T12:20:00Z',
        alerts: [{ kind: 'BREACH', triggeredAt: '2026-12-27T12:00:00Z' }],
      },
    };

    rerender(
      <TicketSlaPanel
        ticket={{ id: 42, status: 'RESOLVED' }}
        nowMs={Date.parse('2026-12-27T15:00:00Z')}
      />
    );
    expect(screen.getByText('Resolved late')).toBeInTheDocument();
    expect(screen.queryByText(/remaining|overdue/i)).not.toBeInTheDocument();
  });

  it('returns null when ticket ID is invalid', () => {
    const { container } = render(<TicketSlaPanel ticket={{ id: null, status: 'IN_PROGRESS' }} />);
    expect(container).toBeEmptyDOMElement();
  });
});
