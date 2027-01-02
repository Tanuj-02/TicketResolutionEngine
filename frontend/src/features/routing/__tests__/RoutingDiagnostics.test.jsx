import { render, screen } from '@testing-library/react';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import authReducer from '../../auth/authSlice';
import ProtectedRoute from '../../auth/Protected';
import Layout from '../../../components/Layout';
import ThemeProvider from '../../../context/ThemeProvider';
import { api } from '../../../app/api';
import RoutingDiagnostics from '../RoutingDiagnostics';

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useTicketsQuery: () => ({
      data: { content: [], totalElements: 0, totalPages: 0 },
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useTicketQuery: () => ({
      currentData: undefined,
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useTicketRoutingAttemptsQuery: () => ({
      currentData: undefined,
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useRetryTicketRoutingMutation: () => [vi.fn(), { isLoading: false }],
  };
});

function renderWithRole(role, initialEntry = '/admin/routing-diagnostics', isAuthenticated = true) {
  const store = configureStore({
    reducer: {
      auth: authReducer,
      [api.reducerPath]: api.reducer,
    },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(api.middleware),
    preloadedState: {
      auth: {
        isAuthenticated,
        token: isAuthenticated ? 'test-token' : null,
        user: isAuthenticated
          ? { userId: 1, username: 'test_user', email: 'test@example.com', role }
          : null,
        sessionMessage: '',
      },
    },
  });

  return render(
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
  );
}

describe('RoutingDiagnostics admin navigation and route guard', () => {
  it('redirects unauthenticated visitors to login', () => {
    renderWithRole(null, '/admin/routing-diagnostics', false);
    expect(screen.getByText('Login page')).toBeInTheDocument();
  });

  it('hides Routing diagnostics nav link and blocks direct access for USER role', () => {
    renderWithRole('USER', '/admin/routing-diagnostics');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Routing diagnostics' })).not.toBeInTheDocument();
  });

  it('hides Routing diagnostics nav link and blocks direct access for AGENT role', () => {
    renderWithRole('AGENT', '/admin/routing-diagnostics');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Routing diagnostics' })).not.toBeInTheDocument();
  });

  it('renders active Routing diagnostics link and page header for ADMIN role', () => {
    renderWithRole('ADMIN', '/admin/routing-diagnostics');
    expect(screen.getByRole('heading', { level: 1, name: 'Routing diagnostics' })).toBeInTheDocument();
    const navLink = screen.getByRole('link', { name: 'Routing diagnostics' });
    expect(navLink).toBeInTheDocument();
    expect(navLink).toHaveClass('active');
    expect(screen.getByText(/Workspace/).closest('.breadcrumb')).toHaveTextContent('Routing diagnostics');
  });
});
