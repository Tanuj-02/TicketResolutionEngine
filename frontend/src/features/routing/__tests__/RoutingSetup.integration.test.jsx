import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import authReducer, { expireSession } from '../../auth/authSlice';
import ProtectedRoute from '../../auth/Protected';
import Layout from '../../../components/Layout';
import ThemeProvider from '../../../context/ThemeProvider';

const mockAxios = vi.fn();

vi.mock('../../../app/axiosInstance', () => ({
  default: (...args) => mockAxios(...args),
  registerUnauthorizedHandler: vi.fn(),
  resetUnauthorizedHandling: vi.fn(),
}));

const { api } = await import('../../../app/api');
const { default: RoutingSetup } = await import('../RoutingSetup');

function createTestStore(role = 'ADMIN') {
  return configureStore({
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
}

function renderRoutingApp(store) {
  return render(
    <Provider store={store}>
      <ThemeProvider>
        <MemoryRouter initialEntries={['/admin/routing']}>
          <Routes>
            <Route path="/login" element={<div>Login page</div>} />
            <Route element={<ProtectedRoute />}>
              <Route element={<Layout />}>
                <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
                  <Route path="/admin/routing" element={<RoutingSetup />} />
                </Route>
                <Route path="/unauthorized" element={<div>Unauthorized page</div>} />
              </Route>
            </Route>
          </Routes>
        </MemoryRouter>
      </ThemeProvider>
    </Provider>
  );
}

describe('RoutingSetup full RTK Query integration and error handling', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads categories, skills, mappings, and agent configuration and refreshes after mutations', async () => {
    const user = userEvent.setup();
    let currentMapping = [{ categoryId: 1, skillId: 10, skillName: 'Java', skillActive: true }];
    let currentAgentConfig = {
      agentId: 17,
      skillIds: [10],
      skills: [{ id: 10, name: 'Java', active: true }],
      shifts: [{ id: 1, startsAt: '2026-12-30T09:00:00Z', endsAt: '2026-12-30T17:00:00Z' }],
      maxActive: 4,
      categoryMappings: currentMapping,
    };

    mockAxios.mockImplementation(async ({ url, method = 'GET', data }) => {
      if (url === '/api/categories') {
        return { data: [{ id: 1, name: 'Backend' }, { id: 2, name: 'Network' }] };
      }
      if (url === '/api/routing/skills') {
        return {
          data: [
            { id: 10, name: 'Java', active: true },
            { id: 20, name: 'DNS', active: true },
          ],
        };
      }
      if (url === '/api/routing/categories' && method === 'GET') {
        return { data: currentMapping };
      }
      if (url === '/api/routing/categories/2/skill' && method === 'PUT') {
        currentMapping = [
          ...currentMapping,
          { categoryId: 2, skillId: data.skillId, skillName: 'DNS', skillActive: true },
        ];
        return { data: { categoryId: 2, skillId: 20, skillName: 'DNS', skillActive: true } };
      }
      if (url === '/api/admin/users') {
        return {
          data: {
            content: [
              { id: 17, username: 'arjun_rao', email: 'arjun@example.com', role: 'AGENT', enabled: true },
            ],
            totalPages: 1,
            last: true,
          },
        };
      }
      if (url === '/api/routing/agents/17/configuration') {
        return { data: currentAgentConfig };
      }
      if (url === '/api/routing/agents/17/skills' && method === 'PUT') {
        currentAgentConfig = {
          ...currentAgentConfig,
          skillIds: data.skillIds,
        };
        return { data: { agentId: 17, skills: [{ id: 10, name: 'Java', active: true }, { id: 20, name: 'DNS', active: true }] } };
      }
      if (url === '/api/routing/agents/17/capacity' && method === 'PUT') {
        currentAgentConfig = { ...currentAgentConfig, maxActive: data.maxActive };
        return { data: { agentId: 17, maxActive: data.maxActive } };
      }
      if (url === '/api/routing/agents/17/shift' && method === 'PUT') {
        currentAgentConfig = {
          ...currentAgentConfig,
          shifts: [{ id: 2, ...data.shifts[0] }],
        };
        return { data: { agentId: 17, shifts: currentAgentConfig.shifts } };
      }
      return { data: null };
    });

    const store = createTestStore('ADMIN');
    renderRoutingApp(store);

    expect(await screen.findByText('Required skill: Java')).toBeInTheDocument();
    expect(screen.getByText('Unmapped')).toBeInTheDocument();

    // Save category mapping and verify list refreshes
    await user.selectOptions(screen.getByLabelText('Ticket category'), '2');
    await user.selectOptions(screen.getByLabelText('Required skill'), '20');
    await user.click(screen.getByRole('button', { name: 'Save mapping' }));

    await waitFor(() => {
      expect(screen.getByText('Mapped "Network" to "DNS".')).toBeInTheDocument();
    });
    expect(await screen.findByText('Required skill: DNS')).toBeInTheDocument();

    // Select agent and verify config loads, then save skills, capacity, and shifts
    await user.selectOptions(screen.getByLabelText('Select an agent'), '17');
    expect(await screen.findByLabelText('Java')).toBeChecked();
    expect(screen.getByLabelText('Maximum active tickets')).toHaveValue(4);

    await user.click(screen.getByLabelText('DNS'));
    await user.click(screen.getByRole('button', { name: 'Save agent skills' }));
    expect(await screen.findByText('Updated skills for arjun rao.')).toBeInTheDocument();

    await user.clear(screen.getByLabelText('Maximum active tickets'));
    await user.type(screen.getByLabelText('Maximum active tickets'), '6');
    await user.click(screen.getByRole('button', { name: 'Save capacity' }));
    expect(await screen.findByText('Saved capacity for arjun rao.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Save shifts' }));
    expect(await screen.findByText('Saved shift windows for arjun rao.')).toBeInTheDocument();
  });

  it('handles recoverable 403/500 errors safely with Retry and handles 401 session expiry', async () => {
    const user = userEvent.setup();

    mockAxios.mockImplementation(async ({ url }) => {
      if (url === '/api/categories') {
        return { data: [{ id: 1, name: 'Backend' }] };
      }
      if (url === '/api/routing/skills') {
        throw {
          response: {
            status: 403,
            data: { message: 'You do not have permission to perform this action.' },
          },
        };
      }
      return { data: [] };
    });

    const store = createTestStore('ADMIN');
    renderRoutingApp(store);

    expect(
      await screen.findByText('You do not have permission to perform this action.')
    ).toBeInTheDocument();

    mockAxios.mockImplementation(async ({ url }) => {
      if (url === '/api/categories') {
        return { data: [{ id: 1, name: 'Backend' }] };
      }
      if (url === '/api/routing/skills') {
        return { data: [{ id: 10, name: 'Java', active: true }] };
      }
      return { data: [] };
    });

    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(await screen.findByRole('option', { name: 'Java' })).toBeInTheDocument();

    // Verify 401 session expiry redirects through ProtectedRoute
    store.dispatch(expireSession('Your session has expired. Please sign in again.'));
    expect(await screen.findByText('Login page')).toBeInTheDocument();
  });
});
