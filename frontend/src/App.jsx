import { useDispatch, useSelector } from 'react-redux';
import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router';
import { clearSession } from './features/auth/authSlice';
import { LoginPage } from './features/auth/LoginPage';
import { RegisterPage } from './features/auth/RegisterPage';
import { TicketListPage } from './features/ticket/TicketListPage';
import { TicketDetailsPage } from './features/ticket/TicketDetailsPage';
import { formatRoleLabel } from './utils/roleUtils';

function ProtectedRoute({ children }) {
  const token = useSelector((state) => state.auth.token);
  if (!token) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

function Navbar() {
  const dispatch = useDispatch();
  const { user, token } = useSelector((state) => state.auth);

  return (
    <header className="border-b border-slate-200 bg-white">
      <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-3">
        <Link to={token ? '/tickets' : '/login'} className="text-base sm:text-lg font-bold text-slate-900">
          IT Ticket Resolution Engine
        </Link>

        {token && user ? (
          <div className="flex items-center gap-3 text-sm">
            <span className="hidden sm:inline text-slate-600">
              <strong className="text-slate-900">{user.username}</strong> ({formatRoleLabel(user.role)})
            </span>
            <button
              type="button"
              onClick={() => dispatch(clearSession())}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Logout
            </button>
          </div>
        ) : (
          <div className="flex items-center gap-3 text-sm font-medium">
            <Link to="/login" className="text-slate-600 hover:text-slate-900">
              Login
            </Link>
            <Link
              to="/register"
              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              Register
            </Link>
          </div>
        )}
      </div>
    </header>
  );
}

export function App() {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-slate-50 text-slate-900">
        <Navbar />
        <main>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route
              path="/tickets"
              element={
                <ProtectedRoute>
                  <TicketListPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/tickets/:ticketId"
              element={
                <ProtectedRoute>
                  <TicketDetailsPage />
                </ProtectedRoute>
              }
            />
            <Route path="*" element={<Navigate to="/tickets" replace />} />
          </Routes>
        </main>
      </div>
    </BrowserRouter>
  );
}

export default App;
