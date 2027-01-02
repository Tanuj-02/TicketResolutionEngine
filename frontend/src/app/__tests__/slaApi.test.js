import { configureStore } from '@reduxjs/toolkit';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const mockAxios = vi.fn();

vi.mock('../axiosInstance', () => ({
  default: (...args) => mockAxios(...args),
}));

const { api } = await import('../api');

function createTestStore() {
  return configureStore({
    reducer: {
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
  });
}

describe('SLA RTK Query endpoint', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('requests /api/sla/tickets/{ticketId} using the shared Axios client', async () => {
    const slaPayload = {
      ticketId: 42,
      priority: 'HIGH',
      dueAt: '2026-12-27T14:00:00Z',
      warnAt: '2026-12-27T13:30:00Z',
      resolvedAt: null,
      alerts: [],
    };
    mockAxios.mockResolvedValueOnce({ data: slaPayload });

    const store = createTestStore();
    const result = await store.dispatch(api.endpoints.ticketSla.initiate(42));

    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/sla/tickets/42',
      method: 'GET',
      data: undefined,
      params: undefined,
    });
    expect(result.data).toEqual(slaPayload);
  });

  it('invalidates the ticket SLA cache after resolving a ticket', async () => {
    const initialSla = {
      ticketId: 42,
      priority: 'HIGH',
      dueAt: '2026-12-27T14:00:00Z',
      resolvedAt: null,
    };
    const resolvedSla = {
      ...initialSla,
      resolvedAt: '2026-12-27T13:50:00Z',
    };

    mockAxios
      .mockResolvedValueOnce({ data: initialSla })
      .mockResolvedValueOnce({ data: { id: 42, status: 'RESOLVED' } })
      .mockResolvedValueOnce({ data: resolvedSla });

    const store = createTestStore();
    const sub = store.dispatch(api.endpoints.ticketSla.initiate(42));
    await sub;

    await store.dispatch(
      api.endpoints.resolveTicket.initiate({ id: 42, resolution: 'Fixed issue' })
    );

    // Wait for invalidated subscribed query to refetch.
    await vi.waitFor(() => {
      const state = api.endpoints.ticketSla.select(42)(store.getState());
      expect(state.data?.resolvedAt).toBe('2026-12-27T13:50:00Z');
    });

    expect(mockAxios).toHaveBeenCalledTimes(3);
    sub.unsubscribe();
  });

  it('requests /api/sla/escalations with pagination and optional filters', async () => {
    const escalationPage = {
      content: [],
      page: 1,
      size: 20,
      totalElements: 0,
      totalPages: 0,
      summary: { activeBreaches: 0, resolvedLateTickets: 0 },
    };
    mockAxios.mockResolvedValueOnce({ data: escalationPage });

    const store = createTestStore();
    const result = await store.dispatch(
      api.endpoints.slaEscalations.initiate({ page: 1, size: 20, priority: 'HIGH', status: 'ACTIVE' })
    );

    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/sla/escalations',
      method: 'GET',
      data: undefined,
      params: { page: 1, size: 20, priority: 'HIGH', status: 'ACTIVE' },
    });
    expect(result.data).toEqual(escalationPage);
  });

  it('requests /api/sla/agents/me/tickets and invalidates queue cache on resolve', async () => {
    const initialQueue = [{ ticketId: 42, status: 'DUE_SOON', resolvedAt: null }];
    const updatedQueue = [{ ticketId: 42, status: 'RESOLVED_ON_TIME', resolvedAt: '2026-12-30T11:55:00Z' }];

    mockAxios
      .mockResolvedValueOnce({ data: initialQueue })
      .mockResolvedValueOnce({ data: { id: 42, status: 'RESOLVED' } })
      .mockResolvedValueOnce({ data: updatedQueue });

    const store = createTestStore();
    const sub = store.dispatch(api.endpoints.agentSlaQueue.initiate());
    await sub;

    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/sla/agents/me/tickets',
      method: 'GET',
      data: undefined,
      params: undefined,
    });

    await store.dispatch(
      api.endpoints.resolveTicket.initiate({ id: 42, resolution: 'Fixed' })
    );

    await vi.waitFor(() => {
      const state = api.endpoints.agentSlaQueue.select()(store.getState());
      expect(state.data?.[0]?.status).toBe('RESOLVED_ON_TIME');
    });

    expect(mockAxios).toHaveBeenCalledTimes(3);
    sub.unsubscribe();
  });
});
