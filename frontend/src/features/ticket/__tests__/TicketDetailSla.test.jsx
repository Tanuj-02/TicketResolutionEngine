import { render, screen } from '@testing-library/react';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import authReducer from '../../auth/authSlice';
import { api } from '../../../app/api';
import TicketDetail from '../TicketDetail';

const mockUseTicketSlaQuery = vi.fn();
let mockTicketData = null;

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useTicketQuery: () => ({ data: mockTicketData, isLoading: false, error: null, refetch: vi.fn() }),
    useSuggestionQuery: () => ({ data: { suggestion: 'Check logs', relatedTicketCount: 1 }, isLoading: false, isFetching: false, error: null, refetch: vi.fn() }),
    useCategoriesQuery: () => ({ data: [], error: null }),
    useAssignTicketMutation: () => [vi.fn(), { isLoading: false, error: null }],
    useUpdateStatusMutation: () => [vi.fn(), { isLoading: false, error: null }],
    useResolveTicketMutation: () => [vi.fn(), { isLoading: false, error: null }],
    useDeleteTicketMutation: () => [vi.fn(), { isLoading: false, error: null }],
    useChangeCategoryMutation: () => [vi.fn(), { isLoading: false, error: null }],
    useTicketSlaQuery: (...args) => mockUseTicketSlaQuery(...args),
  };
});

function renderTicketDetail(user) {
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
        user,
        sessionMessage: '',
      },
    },
  });

  return render(
    <Provider store={store}>
      <MemoryRouter initialEntries={['/tickets/42']}>
        <Routes>
          <Route path="/tickets/:ticketId" element={<TicketDetail />} />
        </Routes>
      </MemoryRouter>
    </Provider>
  );
}

describe('TicketDetail SLA visibility', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockTicketData = {
      id: 42,
      ticketCode: 'IT-42',
      title: 'VPN disconnect',
      description: 'Drops every 10 minutes',
      categoryId: 1,
      categoryName: 'Network',
      priority: 'HIGH',
      status: 'IN_PROGRESS',
      createdById: 2,
      createdByName: 'rohan_desai',
      assignedAgentId: 7,
      assignedAgentName: 'arjun_rao',
      createdAt: '2026-12-27T10:00:00Z',
      updatedAt: '2026-12-27T10:15:00Z',
      resolution: null,
    };
    mockUseTicketSlaQuery.mockReturnValue({
      data: {
        ticketId: 42,
        priority: 'HIGH',
        dueAt: '2099-12-27T12:00:00Z',
        warnAt: '2099-12-27T11:30:00Z',
        resolvedAt: null,
        alerts: [],
      },
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    });
  });

  it('shows SLA panel for assigned AGENT and queries SLA using numeric ticket ID', () => {
    renderTicketDetail({ userId: 7, username: 'arjun_rao', email: 'a@x.com', role: 'AGENT' });
    expect(mockUseTicketSlaQuery).toHaveBeenCalledWith(42, { skip: false });
    expect(screen.getByRole('heading', { name: /SLA status/i })).toBeInTheDocument();
    expect(screen.getByText('On track')).toBeInTheDocument();
  });

  it('does not show SLA panel or fetch SLA for another unassigned AGENT or USER', () => {
    const { unmount } = renderTicketDetail({ userId: 99, username: 'other_agent', email: 'o@x.com', role: 'AGENT' });
    expect(mockUseTicketSlaQuery).not.toHaveBeenCalled();
    expect(screen.queryByRole('heading', { name: /SLA status/i })).not.toBeInTheDocument();
    unmount();

    renderTicketDetail({ userId: 2, username: 'rohan_desai', email: 'u@x.com', role: 'USER' });
    expect(mockUseTicketSlaQuery).not.toHaveBeenCalled();
    expect(screen.queryByRole('heading', { name: /SLA status/i })).not.toBeInTheDocument();
  });

  it('keeps ticket detail and resolution form usable when SLA API fails', () => {
    mockUseTicketSlaQuery.mockReturnValue({
      data: undefined,
      isLoading: false,
      isFetching: false,
      error: { status: 500, data: { message: 'Internal error' } },
      refetch: vi.fn(),
    });

    renderTicketDetail({ userId: 7, username: 'arjun_rao', email: 'a@x.com', role: 'AGENT' });
    expect(screen.getByRole('heading', { level: 1, name: 'VPN disconnect' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save resolution & resolve' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Retry SLA' })).toBeInTheDocument();
  });
});
