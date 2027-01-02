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

describe('Routing configuration RTK Query endpoints', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('requests routing skills and category-to-skill mappings via discovered contracts', async () => {
    mockAxios
      .mockResolvedValueOnce({ data: [{ id: 1, name: 'Java', description: null, active: true }] })
      .mockResolvedValueOnce({ data: [{ categoryId: 3, skillId: 1, skillName: 'Java', skillActive: true }] })
      .mockResolvedValueOnce({ data: { categoryId: 3, skillId: 2, skillName: 'Network', skillActive: true } });

    const store = createTestStore();

    await store.dispatch(api.endpoints.routingSkills.initiate(true));
    expect(mockAxios).toHaveBeenNthCalledWith(1, {
      url: '/api/routing/skills',
      method: 'GET',
      data: undefined,
      params: { active: true },
    });

    await store.dispatch(api.endpoints.categorySkillMappings.initiate());
    expect(mockAxios).toHaveBeenNthCalledWith(2, {
      url: '/api/routing/categories',
      method: 'GET',
      data: undefined,
      params: undefined,
    });

    await store.dispatch(api.endpoints.saveCategorySkill.initiate({ categoryId: 3, skillId: 2 }));
    expect(mockAxios).toHaveBeenNthCalledWith(3, {
      url: '/api/routing/categories/3/skill',
      method: 'PUT',
      data: { skillId: 2 },
      params: undefined,
    });
  });

  it('loads and updates agent skills, shifts, and capacity and invalidates agent configuration cache', async () => {
    const initialConfig = {
      agentId: 7,
      skillIds: [1],
      skills: [{ id: 1, name: 'Java', description: null, active: true }],
      shifts: [{ id: 10, startsAt: '2026-12-30T09:00:00Z', endsAt: '2026-12-30T17:00:00Z' }],
      maxActive: 4,
      categoryMappings: [],
    };
    const updatedConfig = {
      ...initialConfig,
      maxActive: 8,
    };

    mockAxios
      .mockResolvedValueOnce({ data: initialConfig })
      .mockResolvedValueOnce({ data: { agentId: 7, skills: [{ id: 1, name: 'Java', active: true }] } })
      .mockResolvedValueOnce({ data: updatedConfig })
      .mockResolvedValueOnce({ data: { agentId: 7, shifts: [] } })
      .mockResolvedValueOnce({ data: updatedConfig })
      .mockResolvedValueOnce({ data: { agentId: 7, maxActive: 8 } })
      .mockResolvedValueOnce({ data: updatedConfig });

    const store = createTestStore();
    const sub = store.dispatch(api.endpoints.agentRoutingConfiguration.initiate(7));
    await sub;

    await store.dispatch(api.endpoints.saveAgentSkills.initiate({ agentId: 7, skillIds: [1] }));
    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/routing/agents/7/skills',
      method: 'PUT',
      data: { skillIds: [1] },
      params: undefined,
    });

    await store.dispatch(api.endpoints.saveAgentShifts.initiate({ agentId: 7, shifts: [] }));
    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/routing/agents/7/shift',
      method: 'PUT',
      data: { shifts: [] },
      params: undefined,
    });

    await store.dispatch(api.endpoints.saveAgentCapacity.initiate({ agentId: 7, maxActive: 8 }));
    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/routing/agents/7/capacity',
      method: 'PUT',
      data: { maxActive: 8 },
      params: undefined,
    });

    await vi.waitFor(() => {
      const state = api.endpoints.agentRoutingConfiguration.select(7)(store.getState());
      expect(state.data?.maxActive).toBe(8);
    });

    sub.unsubscribe();
  });

  it('requests routing attempts for a ticket with pagination parameters', async () => {
    const attemptsPage = {
      content: [
        {
          eventId: 'evt-100',
          ticketId: 100,
          outcome: 'AT_CAPACITY',
          selectedAgentId: null,
          decidedAt: '2027-01-02T10:00:00Z',
        },
      ],
      totalElements: 1,
      totalPages: 1,
      size: 5,
      number: 0,
    };
    mockAxios.mockResolvedValueOnce({ data: attemptsPage });

    const store = createTestStore();
    const result = await store.dispatch(
      api.endpoints.ticketRoutingAttempts.initiate({ ticketId: 100, page: 0, size: 5 })
    );

    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/routing/admin/tickets/100/attempts',
      method: 'GET',
      data: undefined,
      params: { page: 0, size: 5 },
    });
    expect(result.data).toEqual(attemptsPage);
  });

  it('posts routing retry to /api/admin/tickets/{ticketId}/routing-retry and invalidates caches', async () => {
    const retryResponse = {
      ticketId: 100,
      ticketCode: 'IT-100',
      status: 'OPEN',
      assignedAgentId: null,
      retryAccepted: true,
      retryEventId: 'retry-evt-1',
      routingRetryPending: true,
      assignmentFailureReason: 'ALL_AGENTS_AT_CAPACITY',
    };
    const emptyPage = { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 };

    mockAxios
      .mockResolvedValueOnce({ data: emptyPage })
      .mockResolvedValueOnce({ data: retryResponse })
      .mockResolvedValueOnce({ data: emptyPage });

    const store = createTestStore();
    const sub = store.dispatch(api.endpoints.ticketRoutingAttempts.initiate({ ticketId: 100, page: 0, size: 10 }));
    await sub;

    const retryResult = await store.dispatch(api.endpoints.retryTicketRouting.initiate(100));

    expect(mockAxios).toHaveBeenCalledWith({
      url: '/api/admin/tickets/100/routing-retry',
      method: 'POST',
      data: undefined,
      params: undefined,
    });
    expect(retryResult.data).toEqual(retryResponse);

    await vi.waitFor(() => {
      expect(mockAxios).toHaveBeenCalledTimes(3);
    });
    sub.unsubscribe();
  });
});
