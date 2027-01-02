import { render, screen } from '@testing-library/react';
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
const { default: RoutingDiagnostics } = await import('../RoutingDiagnostics');

function renderGuardedDiagnostics(role, initialEntry = '/admin/routing-diagnostics', isAuthenticated = true) {
  const store = configureStore({
    reducer: {
      auth: authReducer,
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
    preloadedState: {
      auth: {
        isAuthenticated,
        token: isAuthenticated ? 'jwt-token' : null,
        user: isAuthenticated
          ? { userId: 1, username: 'test_user', email: 'test@example.com', role }
          : null,
        sessionMessage: '',
      },
    },
  });

  return {
    store,
    ...render(
      <Provider store={store}>
        <ThemeProvider>
          <MemoryRouter initialEntries={[initialEntry]}>
            <Routes>
              <Route path="/login" element={<div>Login page</div>} />
              <Route element={<ProtectedRoute />}>
                <Route element={<Layout />}>
                  <Route path="/dashboard" element={<div>Dashboard page</div>} />
                  <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
                    <Route path="/admin/routing-diagnostics" element={<RoutingDiagnostics />} />
                  </Route>
                  <Route path="/unauthorized" element={<div>Unauthorized page</div>} />
                </Route>
              </Route>
            </Routes>
          </MemoryRouter>
        </ThemeProvider>
      </Provider>
    ),
  };
}

describe('RoutingDiagnostics access control & 401/403 security boundaries', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('prevents USER and AGENT roles from accessing route, seeing nav link, or invoking diagnostic APIs', () => {
    renderGuardedDiagnostics('USER');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Routing diagnostics' })).not.toBeInTheDocument();
    expect(mockAxios).not.toHaveBeenCalled();

    renderGuardedDiagnostics('AGENT');
    expect(screen.getAllByText('Unauthorized page').length).toBeGreaterThanOrEqual(1);
    expect(screen.queryByRole('link', { name: 'Routing diagnostics' })).not.toBeInTheDocument();
    expect(mockAxios).not.toHaveBeenCalled();
  });

  it('allows ADMIN to access diagnostics, execute retry action, handle 403, and handle 401 expiry', async () => {
    const user = userEvent.setup();
    let failForbidden = false;

    mockAxios.mockImplementation(async ({ url, method = 'GET' }) => {
      const ticket = {
        id: 100,
        ticketCode: 'IT-100',
        title: 'Escalated VPN issue',
        priority: 'HIGH',
        status: 'OPEN',
        assignedAgentId: null,
        assignmentFailureReason: 'NO_SKILL_MATCH',
      };

      if (url === '/api/tickets') {
        return { data: { content: [ticket], totalElements: 1, totalPages: 1 } };
      }
      if (url === '/api/tickets/100') {
        return { data: ticket };
      }
      if (url === '/api/routing/admin/tickets/100/attempts') {
        if (failForbidden) {
          throw {
            response: {
              status: 403,
              data: { message: 'You do not have permission to perform this action' },
            },
          };
        }
        return { data: { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 } };
      }
      if (url === '/api/admin/tickets/100/routing-retry' && method === 'POST') {
        return {
          data: {
            ticketId: 100,
            ticketCode: 'IT-100',
            status: 'OPEN',
            assignedAgentId: null,
            retryAccepted: true,
            retryEventId: 'evt-admin-retry',
            routingRetryPending: true,
            assignmentFailureReason: 'NO_SKILL_MATCH',
          },
        };
      }
      return { data: {} };
    });

    const { store } = renderGuardedDiagnostics('ADMIN');

    expect(await screen.findByRole('button', { name: 'Retry routing' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Retry routing' }));

    expect(
      await screen.findByText(/Routing retry queued \(Event evt-admin-retry\)/)
    ).toBeInTheDocument();

    failForbidden = true;
    await user.click(screen.getByRole('button', { name: 'Refresh routing attempts' }));

    expect(
      await screen.findByText('You do not have permission to perform this action')
    ).toBeInTheDocument();

    store.dispatch(expireSession('Your session has expired. Please sign in again.'));
    expect(await screen.findByText('Login page')).toBeInTheDocument();
  });
});
