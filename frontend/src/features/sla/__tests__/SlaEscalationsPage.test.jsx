import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import authReducer from '../../auth/authSlice';
import { api } from '../../../app/api';
import SlaEscalationsPage from '../SlaEscalationsPage';

const mockUseSlaEscalationsQuery = vi.fn();

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useSlaEscalationsQuery: (...args) => mockUseSlaEscalationsQuery(...args),
  };
});

function renderPage() {
  const store = configureStore({
    reducer: {
      auth: authReducer,
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
    preloadedState: {
      auth: {
        isAuthenticated: true,
        token: 'admin-token',
        user: { userId: 1, username: 'admin', email: 'admin@example.com', role: 'ADMIN' },
        sessionMessage: '',
      },
    },
  });

  return render(
    <Provider store={store}>
      <MemoryRouter initialEntries={['/admin/sla-escalations']}>
        <Routes>
          <Route path="/admin/sla-escalations" element={<SlaEscalationsPage />} />
          <Route path="/tickets/:ticketId" element={<div>Ticket detail page</div>} />
        </Routes>
      </MemoryRouter>
    </Provider>
  );
}

describe('SlaEscalationsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows loading skeleton state without misleading empty state', () => {
    mockUseSlaEscalationsQuery.mockReturnValue({
      data: undefined,
      error: undefined,
      isError: false,
      isLoading: true,
      isFetching: true,
      refetch: vi.fn(),
    });

    renderPage();

    expect(screen.getByText('Loading SLA escalations…')).toBeInTheDocument();
    expect(screen.queryByText('No active SLA breaches')).not.toBeInTheDocument();
    expect(screen.queryByText('No SLA escalations found')).not.toBeInTheDocument();
  });

  it('renders summary counts, escalation rows, and navigates to existing ticket detail page', async () => {
    const user = userEvent.setup();
    mockUseSlaEscalationsQuery.mockReturnValue({
      data: {
        content: [
          {
            ticketId: 1042,
            ticketReference: 'TKT-1042',
            priority: 'CRITICAL',
            status: 'ACTIVE',
            slaDeadline: '2026-12-27T08:00:00Z',
            resolvedAt: null,
            overdueDurationMinutes: 260,
          },
          {
            ticketId: 1025,
            ticketReference: 'TKT-1025',
            priority: 'MEDIUM',
            status: 'RESOLVED_LATE',
            slaDeadline: '2026-12-27T07:00:00Z',
            resolvedAt: '2026-12-27T07:45:00Z',
            overdueDurationMinutes: 45,
          },
        ],
        page: 0,
        size: 10,
        totalElements: 2,
        totalPages: 1,
        summary: {
          activeBreaches: 12,
          resolvedLateTickets: 5,
        },
      },
      error: undefined,
      isError: false,
      isLoading: false,
      isFetching: false,
      refetch: vi.fn(),
    });

    renderPage();

    expect(screen.getByText('12')).toBeInTheDocument();
    expect(screen.getByText('5')).toBeInTheDocument();
    expect(screen.getByText('TKT-1042')).toBeInTheDocument();
    expect(screen.getByText('4h 20m')).toBeInTheDocument();
    expect(screen.getByText('TKT-1025')).toBeInTheDocument();
    expect(screen.getByText('Resolved Late', { selector: 'span' })).toBeInTheDocument();
    expect(screen.getByText('45m')).toBeInTheDocument();

    await user.click(screen.getAllByRole('link', { name: 'View Details' })[0]);
    expect(screen.getByText('Ticket detail page')).toBeInTheDocument();
  });

  it('updates API query parameters on filter and pagination changes and resets page when filters change', async () => {
    const user = userEvent.setup();
    mockUseSlaEscalationsQuery.mockReturnValue({
      data: {
        content: [
          {
            ticketId: 1042,
            ticketReference: 'TKT-1042',
            priority: 'HIGH',
            status: 'ACTIVE',
            slaDeadline: '2026-12-27T08:00:00Z',
            resolvedAt: null,
            overdueDurationMinutes: 130,
          },
        ],
        page: 0,
        size: 10,
        totalElements: 15,
        totalPages: 2,
        summary: { activeBreaches: 15, resolvedLateTickets: 0 },
      },
      error: undefined,
      isError: false,
      isLoading: false,
      isFetching: false,
      refetch: vi.fn(),
    });

    renderPage();

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(mockUseSlaEscalationsQuery).toHaveBeenLastCalledWith({
      page: 1,
      size: 10,
      priority: undefined,
      status: undefined,
    });

    await user.selectOptions(screen.getByLabelText('Filter by priority'), 'HIGH');
    expect(mockUseSlaEscalationsQuery).toHaveBeenLastCalledWith({
      page: 0,
      size: 10,
      priority: 'HIGH',
      status: undefined,
    });

    await user.selectOptions(screen.getByLabelText('Filter by status'), 'ACTIVE');
    expect(mockUseSlaEscalationsQuery).toHaveBeenLastCalledWith({
      page: 0,
      size: 10,
      priority: 'HIGH',
      status: 'ACTIVE',
    });

    await user.click(screen.getByRole('button', { name: 'Clear filters' }));
    expect(mockUseSlaEscalationsQuery).toHaveBeenLastCalledWith({
      page: 0,
      size: 10,
      priority: undefined,
      status: undefined,
    });
  });

  it('shows distinct empty messages for active breaches and resolved-late history', async () => {
    const user = userEvent.setup();
    mockUseSlaEscalationsQuery.mockReturnValue({
      data: {
        content: [],
        page: 0,
        size: 10,
        totalElements: 0,
        totalPages: 0,
        summary: { activeBreaches: 0, resolvedLateTickets: 0 },
      },
      error: undefined,
      isError: false,
      isLoading: false,
      isFetching: false,
      refetch: vi.fn(),
    });

    renderPage();

    await user.selectOptions(screen.getByLabelText('Filter by status'), 'ACTIVE');
    expect(screen.getByText('No active SLA breaches')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Filter by status'), 'RESOLVED_LATE');
    expect(screen.getByText('No resolved-late history found')).toBeInTheDocument();
  });

  it('shows readable error without stack traces and invokes retry', async () => {
    const user = userEvent.setup();
    const refetch = vi.fn();
    mockUseSlaEscalationsQuery.mockReturnValue({
      data: undefined,
      error: {
        status: 400,
        data: { message: 'Unsupported priority filter' },
      },
      isError: true,
      isLoading: false,
      isFetching: false,
      refetch,
    });

    renderPage();

    expect(screen.getByRole('heading', { name: 'Unable to load SLA escalations' })).toBeInTheDocument();
    expect(screen.getByText('Unsupported priority filter')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(refetch).toHaveBeenCalledTimes(1);
  });
});
