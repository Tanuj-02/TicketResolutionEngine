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
import RoutingSetup from '../RoutingSetup';

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useCategoriesQuery: () => ({
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useUsersQuery: () => ({
      data: { content: [], totalPages: 0, last: true },
      isFetching: false,
      error: null,
    }),
    useRoutingSkillsQuery: () => ({
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useCategorySkillMappingsQuery: () => ({
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useSaveCategorySkillMutation: () => [vi.fn(), { isLoading: false }],
    useAgentRoutingConfigurationQuery: () => ({
      currentData: undefined,
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: vi.fn(),
    }),
    useSaveAgentSkillsMutation: () => [vi.fn(), { isLoading: false }],
    useSaveAgentShiftsMutation: () => [vi.fn(), { isLoading: false }],
    useSaveAgentCapacityMutation: () => [vi.fn(), { isLoading: false }],
  };
});

function renderWithRole(role, initialEntry = '/admin/routing', isAuthenticated = true) {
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

describe('RoutingSetup access and admin navigation', () => {
  it('redirects unauthenticated users to login', () => {
    renderWithRole(null, '/admin/routing', false);
    expect(screen.getByText('Login page')).toBeInTheDocument();
  });

  it('prevents USER role from opening Routing setup directly or seeing nav link', () => {
    renderWithRole('USER', '/admin/routing');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Routing setup' })).not.toBeInTheDocument();
  });

  it('prevents AGENT role from opening Routing setup directly or seeing nav link', () => {
    renderWithRole('AGENT', '/admin/routing');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Routing setup' })).not.toBeInTheDocument();
  });

  it('allows ADMIN role to open Routing setup and shows active nav link and breadcrumb', () => {
    renderWithRole('ADMIN', '/admin/routing');
    expect(screen.getByRole('heading', { level: 1, name: 'Routing setup' })).toBeInTheDocument();
    const navLink = screen.getByRole('link', { name: 'Routing setup' });
    expect(navLink).toBeInTheDocument();
    expect(navLink).toHaveClass('active');
    expect(screen.getByRole('link', { name: 'Administration' })).not.toHaveClass('active');
    expect(screen.getByText(/Workspace/).closest('.breadcrumb')).toHaveTextContent('Routing setup');
  });
});
