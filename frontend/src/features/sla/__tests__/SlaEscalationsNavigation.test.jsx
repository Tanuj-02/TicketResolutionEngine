import { render, screen } from '@testing-library/react';
import { configureStore } from '@reduxjs/toolkit';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import authReducer from '../../auth/authSlice';
import ProtectedRoute from '../../auth/Protected';
import Layout from '../../../components/Layout';
import ThemeProvider from '../../../context/ThemeProvider';
import { api } from '../../../app/api';
import SlaEscalationsPage from '../SlaEscalationsPage';

function renderWithRole(role, initialEntry = '/admin/sla-escalations', isAuthenticated = true) {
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
                  <Route path="/admin/sla-escalations" element={<SlaEscalationsPage />} />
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

describe('SLA Escalations admin navigation and route guard', () => {
  it('redirects unauthenticated visitors to login', () => {
    renderWithRole(null, '/admin/sla-escalations', false);
    expect(screen.getByText('Login page')).toBeInTheDocument();
  });

  it('hides SLA Escalations link and blocks route for USER role', () => {
    renderWithRole('USER', '/admin/sla-escalations');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'SLA Escalations' })).not.toBeInTheDocument();
  });

  it('hides SLA Escalations link and blocks route for AGENT role', () => {
    renderWithRole('AGENT', '/admin/sla-escalations');
    expect(screen.getByText('Unauthorized page')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'SLA Escalations' })).not.toBeInTheDocument();
  });

  it('shows active SLA Escalations navigation link and page header for ADMIN role', () => {
    renderWithRole('ADMIN', '/admin/sla-escalations');
    expect(screen.getByRole('heading', { level: 1, name: 'SLA Escalations' })).toBeInTheDocument();
    const navLink = screen.getByRole('link', { name: 'SLA Escalations' });
    expect(navLink).toBeInTheDocument();
    expect(navLink).toHaveClass('active');
    expect(screen.getByText(/Workspace/).closest('.breadcrumb')).toHaveTextContent('SLA Escalations');
  });
});
