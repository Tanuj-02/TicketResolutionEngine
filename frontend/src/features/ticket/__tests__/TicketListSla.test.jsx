import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import authReducer from '../../auth/authSlice';
import { api } from '../../../app/api';
import TicketList from '../TicketList';

const mockTicketsRefetch = vi.fn();
const mockSlaRefetch = vi.fn();
let mockTicketsState = {};
let mockSlaState = {};
const mockUseAgentSlaQueueQuery = vi.fn();

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useTicketsQuery: () => mockTicketsState,
    useAgentSlaQueueQuery: (...args) => {
      mockUseAgentSlaQueueQuery(...args);
      return mockSlaState;
    },
  };
});

function renderTicketList(role = 'AGENT') {
  const store = configureStore({
    reducer: {
      auth: authReducer,
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
    preloadedState: {
      auth: {
        isAuthenticated: true,
        token: 'test-token',
        user: { userId: 7, username: 'arjun_rao', email: 'a@x.com', role },
        sessionMessage: '',
      },
    },
  });

  return render(
    <Provider store={store}>
      <MemoryRouter>
        <TicketList />
      </MemoryRouter>
    </Provider>
  );
}

describe('TicketList agent SLA queue integration', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockTicketsState = {
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockTicketsRefetch,
    };
    mockSlaState = {
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockSlaRefetch,
    };
  });

  it('renders SLA badges and sorts agent queue by urgency (breached, due soon, on track, pending, resolved)', () => {
    mockTicketsState.data = [
      { id: 1, ticketCode: 'IT-1', title: 'Resolved on time', status: 'RESOLVED', createdAt: '2026-12-30T08:00:00Z' },
      { id: 2, ticketCode: 'IT-2', title: 'On track issue', status: 'IN_PROGRESS', createdAt: '2026-12-30T09:00:00Z' },
      { id: 3, ticketCode: 'IT-3', title: 'Missing SLA issue', status: 'ASSIGNED', createdAt: '2026-12-30T09:30:00Z' },
      { id: 4, ticketCode: 'IT-4', title: 'Breached issue', status: 'IN_PROGRESS', createdAt: '2026-12-30T07:00:00Z' },
      { id: 5, ticketCode: 'IT-5', title: 'Due soon issue', status: 'IN_PROGRESS', createdAt: '2026-12-30T08:30:00Z' },
      { id: 6, ticketCode: 'IT-6', title: 'Resolved late issue', status: 'RESOLVED', createdAt: '2026-12-30T06:00:00Z' },
    ];
    mockSlaState.data = [
      { ticketId: 1, dueAt: '2099-12-30T11:00:00Z', resolvedAt: '2099-12-30T11:00:00Z', status: 'RESOLVED_ON_TIME', outcome: 'ON_TIME' },
      { ticketId: 2, warnAt: '2099-12-30T14:00:00Z', dueAt: '2099-12-30T15:00:00Z', status: 'ON_TRACK' },
      { ticketId: 4, warnAt: '2020-12-30T11:00:00Z', dueAt: '2020-12-30T11:30:00Z', status: 'BREACHED', alerts: [{ kind: 'BREACH', triggeredAt: '2020-12-30T11:30:00Z' }] },
      { ticketId: 5, warnAt: '2020-12-30T11:50:00Z', dueAt: '2099-12-30T12:20:00Z', status: 'DUE_SOON', alerts: [{ kind: 'WARNING', triggeredAt: '2020-12-30T11:50:00Z' }] },
      { ticketId: 6, dueAt: '2020-12-30T10:00:00Z', resolvedAt: '2020-12-30T10:20:00Z', status: 'RESOLVED_LATE', outcome: 'LATE' },
    ];

    renderTicketList('AGENT');

    const rows = screen.getAllByRole('row').slice(1);
    const titles = rows.map(row => within(row).getAllByRole('cell')[0].textContent);

    expect(titles[0]).toContain('Breached issue');
    expect(titles[1]).toContain('Due soon issue');
    expect(titles[2]).toContain('On track issue');
    expect(titles[3]).toContain('Missing SLA issue');
    expect(titles[4]).toContain('Resolved late issue');
    expect(titles[5]).toContain('Resolved on time');

    const slaBadges = rows.map(row => within(row).getAllByRole('cell')[2].textContent.trim());
    expect(slaBadges).toEqual([
      'Breached',
      'Due soon',
      'On track',
      'SLA pending',
      'Resolved late',
      'Resolved on time',
    ]);
  });

  it('shows empty state when agent has no assigned tickets', () => {
    renderTicketList('AGENT');
    expect(screen.getByText('No tickets assigned yet.')).toBeInTheDocument();
  });

  it('keeps tickets visible and provides retry when live SLA request fails', async () => {
    const user = userEvent.setup();
    mockTicketsState.data = [
      { id: 4, ticketCode: 'IT-4', title: 'VPN outage', status: 'IN_PROGRESS', createdAt: '2026-12-30T07:00:00Z' },
    ];
    mockSlaState.error = { status: 503, data: { message: 'SLA unavailable' } };

    renderTicketList('AGENT');

    expect(screen.getByRole('alert')).toHaveTextContent('SLA unavailable');
    expect(screen.getByText(/Unable to load live SLA data/i)).toBeInTheDocument();
    expect(screen.getByText('VPN outage')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Retry SLA' }));
    expect(mockSlaRefetch).toHaveBeenCalledTimes(1);
  });

  it('skips bulk SLA query and omits SLA columns for USER and ADMIN roles', () => {
    mockTicketsState.data = {
      content: [{ id: 1, ticketCode: 'IT-1', title: 'Printer issue', status: 'OPEN', priority: 'LOW', createdAt: '2026-12-30T09:00:00Z' }],
      totalElements: 1,
      totalPages: 1,
      last: true,
    };

    const { unmount } = renderTicketList('USER');
    expect(mockUseAgentSlaQueueQuery).toHaveBeenCalledWith(undefined, { skip: true });
    expect(screen.queryByRole('columnheader', { name: 'SLA' })).not.toBeInTheDocument();
    unmount();

    renderTicketList('ADMIN');
    expect(mockUseAgentSlaQueueQuery).toHaveBeenCalledWith(undefined, { skip: true });
    expect(screen.queryByRole('columnheader', { name: 'SLA' })).not.toBeInTheDocument();
  });

  it('filters by Due soon and Breached while keeping full-queue counts consistent and excluding resolved tickets', async () => {
    const user = userEvent.setup();
    mockTicketsState.data = [
      { id: 1, ticketCode: 'IT-1', title: 'On track', status: 'IN_PROGRESS', createdAt: '2026-12-31T08:00:00Z' },
      { id: 2, ticketCode: 'IT-2', title: 'Warning ticket', status: 'IN_PROGRESS', createdAt: '2026-12-31T08:30:00Z' },
      { id: 3, ticketCode: 'IT-3', title: 'Active breach', status: 'IN_PROGRESS', createdAt: '2026-12-31T07:00:00Z' },
      { id: 4, ticketCode: 'IT-4', title: 'Late solved', status: 'RESOLVED', createdAt: '2026-12-31T06:00:00Z' },
      { id: 5, ticketCode: 'IT-5', title: 'No SLA row', status: 'ASSIGNED', createdAt: '2026-12-31T09:00:00Z' },
    ];
    mockSlaState.data = [
      { ticketId: 1, warnAt: '2099-12-31T14:00:00Z', dueAt: '2099-12-31T15:00:00Z', status: 'ON_TRACK' },
      { ticketId: 2, warnAt: '2020-12-31T11:50:00Z', dueAt: '2099-12-31T12:20:00Z', status: 'DUE_SOON' },
      { ticketId: 3, warnAt: '2020-12-31T10:30:00Z', dueAt: '2020-12-31T11:00:00Z', status: 'BREACHED' },
      { ticketId: 4, dueAt: '2020-12-31T10:00:00Z', resolvedAt: '2020-12-31T10:20:00Z', status: 'RESOLVED_LATE', outcome: 'LATE' },
    ];

    renderTicketList('AGENT');

    const countsRegion = screen.getByLabelText('Assigned queue SLA counts');
    expect(countsRegion).toHaveTextContent('Assigned tickets5');
    expect(countsRegion).toHaveTextContent('Due soon1');
    expect(countsRegion).toHaveTextContent('Active breached1');
    expect(countsRegion).toHaveTextContent('1 awaiting SLA');
    expect(screen.getByText('No deadline yet')).toBeInTheDocument();

    // Filter to Due soon
    await user.click(screen.getByRole('button', { name: 'Due soon (1)' }));
    expect(screen.getByText('Warning ticket')).toBeInTheDocument();
    expect(screen.queryByText('Active breach')).not.toBeInTheDocument();
    expect(screen.queryByText('On track')).not.toBeInTheDocument();
    // Full-queue counts stay unchanged
    expect(countsRegion).toHaveTextContent('Assigned tickets5');

    // Filter to Breached (excludes Late solved)
    await user.click(screen.getByRole('button', { name: 'Breached (1)' }));
    expect(screen.getByText('Active breach')).toBeInTheDocument();
    expect(screen.queryByText('Late solved')).not.toBeInTheDocument();

    // Combine with search that yields no matches -> filtered empty state + Clear filters
    await user.type(screen.getByLabelText('Search tickets on this page'), 'nonexistent');
    expect(screen.getByText('No tickets match the current filters.')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Clear filters' }));
    expect(screen.getAllByRole('row')).toHaveLength(6); // header + 5 rows
  });

  it('hides misleading zero counts and disables SLA filters during loading and error states', () => {
    mockTicketsState.data = [
      { id: 1, ticketCode: 'IT-1', title: 'Alpha', status: 'IN_PROGRESS', createdAt: '2026-12-31T08:00:00Z' },
    ];
    mockSlaState.isLoading = true;

    const { rerender } = renderTicketList('AGENT');
    const countsRegion = screen.getByLabelText('Assigned queue SLA counts');
    expect(countsRegion).toHaveTextContent('Due soon—');
    expect(countsRegion).toHaveTextContent('Active breached—');
    expect(screen.getByRole('button', { name: 'Due soon' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Breached' })).toBeDisabled();

    // Initial ticket loading state
    mockTicketsState.isLoading = true;
    mockSlaState.isLoading = false;
    rerender(
      <Provider store={configureStore({
        reducer: { auth: authReducer, [api.reducerPath]: api.reducer },
        middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
        preloadedState: {
          auth: {
            isAuthenticated: true,
            token: 'test-token',
            user: { userId: 7, username: 'arjun_rao', email: 'a@x.com', role: 'AGENT' },
            sessionMessage: '',
          },
        },
      })}>
        <MemoryRouter>
          <TicketList />
        </MemoryRouter>
      </Provider>
    );
    expect(screen.getByText('Loading assigned tickets…')).toBeInTheDocument();
  });

  it('restores SLA badges and counts after retrying a failed SLA request', async () => {
    const user = userEvent.setup();
    mockTicketsState.data = [
      { id: 3, ticketCode: 'IT-3', title: 'Gateway issue', status: 'IN_PROGRESS', createdAt: '2026-12-31T07:00:00Z' },
    ];
    mockSlaState.error = { status: 503, data: { message: 'SLA temporarily down' } };

    const store = configureStore({
      reducer: { auth: authReducer, [api.reducerPath]: api.reducer },
      middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
      preloadedState: {
        auth: {
          isAuthenticated: true,
          token: 'test-token',
          user: { userId: 7, username: 'arjun_rao', email: 'a@x.com', role: 'AGENT' },
          sessionMessage: '',
        },
      },
    });

    const { rerender } = render(
      <Provider store={store}>
        <MemoryRouter>
          <TicketList />
        </MemoryRouter>
      </Provider>
    );

    expect(screen.getByRole('button', { name: 'Breached' })).toBeDisabled();
    expect(screen.getByLabelText('Assigned queue SLA counts')).toHaveTextContent('Active breached—');

    await user.click(screen.getByRole('button', { name: 'Retry SLA' }));
    expect(mockSlaRefetch).toHaveBeenCalledTimes(1);

    mockSlaState = {
      data: [{ ticketId: 3, warnAt: '2020-12-31T10:30:00Z', dueAt: '2020-12-31T11:00:00Z', status: 'BREACHED' }],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockSlaRefetch,
    };
    rerender(
      <Provider store={store}>
        <MemoryRouter>
          <TicketList />
        </MemoryRouter>
      </Provider>
    );

    expect(screen.getByRole('button', { name: 'Breached (1)' })).toBeEnabled();
    expect(screen.getByLabelText('Assigned queue SLA counts')).toHaveTextContent('Active breached1');
    expect(screen.getByText('Breached')).toBeInTheDocument();
  });
});
