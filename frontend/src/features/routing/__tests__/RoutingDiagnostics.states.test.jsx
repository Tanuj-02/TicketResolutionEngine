import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import authReducer from '../../auth/authSlice';

const mockAxios = vi.fn();

vi.mock('../../../app/axiosInstance', () => ({
  default: (...args) => mockAxios(...args),
  registerUnauthorizedHandler: vi.fn(),
  resetUnauthorizedHandling: vi.fn(),
}));

const { api } = await import('../../../app/api');
const { default: RoutingDiagnostics } = await import('../RoutingDiagnostics');

function renderDiagnostics(role = 'ADMIN') {
  const store = configureStore({
    reducer: {
      auth: authReducer,
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
    preloadedState: {
      auth: {
        isAuthenticated: true,
        token: 'jwt-token',
        user: { userId: 1, username: 'admin_user', email: 'admin@example.com', role },
        sessionMessage: '',
      },
    },
  });

  return {
    store,
    ...render(
      <Provider store={store}>
        <MemoryRouter initialEntries={['/admin/routing-diagnostics']}>
          <Routes>
            <Route path="/admin/routing-diagnostics" element={<RoutingDiagnostics />} />
            <Route path="/tickets/:ticketId" element={<div>Ticket detail view</div>} />
          </Routes>
        </MemoryRouter>
      </Provider>
    ),
  };
}

describe('RoutingDiagnostics UI states, failure reasons, and retry lifecycle', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows loading state while routing attempts are loading without misleading empty state', async () => {
    mockAxios.mockImplementation(({ url }) => {
      if (url === '/api/tickets' || url === '/api/tickets/100') {
        return Promise.resolve({
          data: url === '/api/tickets'
            ? {
                content: [
                  {
                    id: 100,
                    ticketCode: 'IT-100',
                    title: 'VPN broken',
                    priority: 'HIGH',
                    status: 'OPEN',
                    assignedAgentId: null,
                    assignedAgentName: null,
                    assignmentFailureReason: 'NO_SKILL_MATCH',
                  },
                ],
                totalElements: 1,
                totalPages: 1,
              }
            : {
                id: 100,
                ticketCode: 'IT-100',
                title: 'VPN broken',
                priority: 'HIGH',
                status: 'OPEN',
                assignedAgentId: null,
                assignedAgentName: null,
                assignmentFailureReason: 'NO_SKILL_MATCH',
              },
        });
      }
      if (url === '/api/routing/admin/tickets/100/attempts') {
        return new Promise(() => {});
      }
      return Promise.resolve({ data: {} });
    });

    renderDiagnostics();

    expect(await screen.findByText('Loading routing attempts…')).toBeInTheDocument();
    expect(screen.queryByText('No routing attempts recorded')).not.toBeInTheDocument();
  });

  it('renders populated attempts, readable failure reasons, neutral fallback, and pagination', async () => {
    const user = userEvent.setup();
    const tickets = [
      {
        id: 100,
        ticketCode: 'IT-100',
        title: 'VPN outage',
        priority: 'CRITICAL',
        status: 'OPEN',
        assignedAgentId: null,
        assignedAgentName: null,
        assignmentFailureReason: 'ALL_AGENTS_AT_CAPACITY',
      },
      {
        id: 101,
        ticketCode: 'IT-101',
        title: 'Laptop setup',
        priority: 'LOW',
        status: 'ASSIGNED',
        assignedAgentId: 7,
        assignedAgentName: 'arjun_rao',
        assignmentFailureReason: null,
      },
    ];

    mockAxios.mockImplementation(async ({ url, params }) => {
      if (url === '/api/tickets') {
        return { data: { content: tickets, totalElements: 2, totalPages: 1 } };
      }
      if (url === '/api/tickets/100') return { data: tickets[0] };
      if (url === '/api/tickets/101') return { data: tickets[1] };
      if (url === '/api/routing/admin/tickets/100/attempts') {
        const page = params?.page ?? 0;
        return {
          data: {
            content: [
              {
                eventId: page === 0 ? 'evt-1' : 'evt-0',
                ticketId: 100,
                outcome: page === 0 ? 'AT_CAPACITY' : 'OFF_SHIFT',
                selectedAgentId: null,
                decidedAt: '2027-01-02T10:00:00Z',
              },
            ],
            totalElements: 2,
            totalPages: 2,
            size: 10,
            number: page,
          },
        };
      }
      if (url === '/api/routing/admin/tickets/101/attempts') {
        return {
          data: { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 },
        };
      }
      return { data: {} };
    });

    renderDiagnostics();

    expect(await screen.findByText('All agents at capacity')).toBeInTheDocument();
    expect(await screen.findByText('evt-1')).toBeInTheDocument();
    expect(screen.getByText('Agents at capacity')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Retry routing' })).toBeInTheDocument();

    // Paginate attempts
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('evt-0')).toBeInTheDocument();
    expect(screen.getByText('Agents off shift')).toBeInTheDocument();

    // Switch to ASSIGNED ticket -> empty attempts, "Not provided", Retry hidden
    await user.click(screen.getByRole('button', { name: /IT-101/i }));
    expect(await screen.findByText('Not provided')).toBeInTheDocument();
    expect(screen.getByText('No routing attempts recorded')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Retry routing' })).not.toBeInTheDocument();
    expect(screen.getByText(/Only OPEN, unassigned tickets are eligible/)).toBeInTheDocument();
  });

  it('shows safe error with Retry recovery when routing attempts fail to load', async () => {
    const user = userEvent.setup();
    let failAttempts = true;

    mockAxios.mockImplementation(async ({ url }) => {
      if (url === '/api/tickets' || url === '/api/tickets/100') {
        const ticket = {
          id: 100,
          ticketCode: 'IT-100',
          title: 'Network down',
          priority: 'HIGH',
          status: 'OPEN',
          assignedAgentId: null,
          assignmentFailureReason: 'CATEGORY_UNMAPPED',
        };
        return {
          data: url === '/api/tickets'
            ? { content: [ticket], totalElements: 1, totalPages: 1 }
            : ticket,
        };
      }
      if (url === '/api/routing/admin/tickets/100/attempts') {
        if (failAttempts) {
          throw { response: { status: 503, data: { message: 'Routing service unavailable.' } } };
        }
        return {
          data: {
            content: [
              {
                eventId: 'evt-recovered',
                ticketId: 100,
                outcome: 'CATEGORY_UNMAPPED',
                selectedAgentId: null,
                decidedAt: '2027-01-02T10:00:00Z',
              },
            ],
            totalElements: 1,
            totalPages: 1,
            size: 10,
            number: 0,
          },
        };
      }
      return { data: {} };
    });

    renderDiagnostics();

    expect(await screen.findByRole('heading', { name: 'Unable to load routing attempts' })).toBeInTheDocument();
    expect(screen.getByText('Routing service unavailable.')).toBeInTheDocument();

    failAttempts = false;
    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(await screen.findByText('evt-recovered')).toBeInTheDocument();
  });

  it('prevents duplicate retry requests while pending, shows success, and refreshes data', async () => {
    const user = userEvent.setup();
    let resolveRetry;
    let attemptCount = 1;
    let retryPostCalls = 0;

    mockAxios.mockImplementation(({ url, method = 'GET' }) => {
      if (url === '/api/tickets' || url === '/api/tickets/100') {
        const ticket = {
          id: 100,
          ticketCode: 'IT-100',
          title: 'VPN broken',
          priority: 'HIGH',
          status: 'OPEN',
          assignedAgentId: null,
          assignmentFailureReason: 'NO_AGENT_ON_SHIFT',
        };
        return Promise.resolve({
          data: url === '/api/tickets'
            ? { content: [ticket], totalElements: 1, totalPages: 1 }
            : ticket,
        });
      }
      if (url === '/api/routing/admin/tickets/100/attempts') {
        return Promise.resolve({
          data: {
            content: Array.from({ length: attemptCount }, (_, idx) => ({
              eventId: `evt-${idx + 1}`,
              ticketId: 100,
              outcome: 'OFF_SHIFT',
              selectedAgentId: null,
              decidedAt: '2027-01-02T10:00:00Z',
            })),
            totalElements: attemptCount,
            totalPages: 1,
            size: 10,
            number: 0,
          },
        });
      }
      if (url === '/api/admin/tickets/100/routing-retry' && method === 'POST') {
        retryPostCalls += 1;
        return new Promise((resolve) => {
          resolveRetry = resolve;
        });
      }
      return Promise.resolve({ data: {} });
    });

    renderDiagnostics();

    const retryButton = await screen.findByRole('button', { name: 'Retry routing' });
    await user.click(retryButton);
    await user.click(retryButton);

    expect(await screen.findByRole('button', { name: 'Retrying…' })).toBeDisabled();
    expect(retryPostCalls).toBe(1);

    attemptCount = 2;
    resolveRetry({
      data: {
        ticketId: 100,
        ticketCode: 'IT-100',
        status: 'OPEN',
        assignedAgentId: null,
        retryAccepted: true,
        retryEventId: 'evt-retry-2',
        routingRetryPending: true,
        assignmentFailureReason: 'NO_AGENT_ON_SHIFT',
      },
    });

    expect(await screen.findByText(/Routing retry queued \(Event evt-retry-2\)/)).toBeInTheDocument();
    expect(await screen.findByText('evt-2')).toBeInTheDocument();
    expect(screen.getByText(/A routing retry is already pending/)).toBeInTheDocument();
  });

  it('shows safe error and refreshes stale controls when retry returns 409 conflict', async () => {
    const user = userEvent.setup();
    let ticketAssigned = false;

    mockAxios.mockImplementation(async ({ url, method = 'GET' }) => {
      const currentTicket = ticketAssigned
        ? {
            id: 100,
            ticketCode: 'IT-100',
            title: 'VPN broken',
            priority: 'HIGH',
            status: 'ASSIGNED',
            assignedAgentId: 7,
            assignedAgentName: 'arjun_rao',
            assignmentFailureReason: null,
          }
        : {
            id: 100,
            ticketCode: 'IT-100',
            title: 'VPN broken',
            priority: 'HIGH',
            status: 'OPEN',
            assignedAgentId: null,
            assignmentFailureReason: 'ALL_AGENTS_AT_CAPACITY',
          };

      if (url === '/api/tickets') {
        return { data: { content: [currentTicket], totalElements: 1, totalPages: 1 } };
      }
      if (url === '/api/tickets/100') {
        return { data: currentTicket };
      }
      if (url === '/api/routing/admin/tickets/100/attempts') {
        return { data: { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 } };
      }
      if (url === '/api/admin/tickets/100/routing-retry' && method === 'POST') {
        ticketAssigned = true;
        throw {
          response: {
            status: 409,
            data: { message: 'Only OPEN and unassigned tickets can be retried for routing' },
          },
        };
      }
      return { data: {} };
    });

    renderDiagnostics();

    await user.click(await screen.findByRole('button', { name: 'Retry routing' }));

    expect(
      await screen.findByText('Only OPEN and unassigned tickets can be retried for routing')
    ).toBeInTheDocument();

    // After conflict refresh, ticket is ASSIGNED so stale Retry button is removed
    await waitFor(() => {
      expect(screen.queryByRole('button', { name: 'Retry routing' })).not.toBeInTheDocument();
    });
  });
});
