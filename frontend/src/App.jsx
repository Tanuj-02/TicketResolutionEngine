import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import ProtectedRoute from './features/auth/Protected';
import Login from './features/auth/Login';
import Register from './features/auth/Register';
import Layout from './components/Layout';
import Home from './pages/Home';
import Dashboard from './pages/Dashboard';
import Profile from './pages/Profile';
import Appearance from './pages/Appearance';
import Administration from './pages/Administration';
import RoutingSetup from './features/routing/RoutingSetup';
import RoutingDiagnostics from './features/routing/RoutingDiagnostics';
import SlaEscalationsPage from './features/sla/SlaEscalationsPage';
import Knowledge from './pages/Knowledge';
import NotFound from './pages/NotFound';
import TicketList from './features/ticket/TicketList';
import TicketDetail from './features/ticket/TicketDetail';
import TicketForm from './features/ticket/TicketForm';
import MyIncidents from './features/agent/MyIncidents';
export default function App() {
  return <BrowserRouter>
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route path="/dashboard" element={<Dashboard />} />
          <Route element={<ProtectedRoute allowedRoles={['AGENT']} />}>
            <Route path="/incidents" element={<MyIncidents />} />
          </Route>
          <Route path="/tickets" element={<TicketList />} />
          <Route path="/tickets/:ticketId" element={<TicketDetail />} />
          <Route path="/profile" element={<Profile />} />
          <Route path="/settings" element={<Navigate to="/settings/appearance" replace />} />
          <Route path="/settings/appearance" element={<Appearance />} />
          <Route element={<ProtectedRoute allowedRoles={['USER']} />}>
            <Route path="/tickets/new" element={<TicketForm />} />
            <Route path="/tickets/:ticketId/edit" element={<TicketForm />} />
          </Route>
          <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
            <Route path="/admin" element={<Administration />} />
            <Route path="/admin/routing" element={<RoutingSetup />} />
            <Route path="/admin/routing-diagnostics" element={<RoutingDiagnostics />} />
            <Route path="/admin/sla-escalations" element={<SlaEscalationsPage />} />
            <Route path="/knowledge" element={<Knowledge />} />
          </Route>
          <Route path="/unauthorized" element={<NotFound denied />} />
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  </BrowserRouter>;
}
