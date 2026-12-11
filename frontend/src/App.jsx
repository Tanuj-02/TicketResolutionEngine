
import {
    BrowserRouter,
    Routes,
    Route,
    Navigate,
} from "react-router";

import Login from "./features/auth/Login";
import Register from "./features/auth/Register";
import ProtectedRoute from "./features/auth/Protected.jsx";
import TicketList from "./features/ticket/TicketList";
import TicketDetail from "./features/ticket/TicketDetail";

function App() {
    return (
        <BrowserRouter>
            <Routes>

                {/* Public routes */}
                <Route
                    path="/"
                    element={<Navigate to="/login" replace />}
                />

                <Route path="/login" element={<Login />} />

                <Route path="/register" element={<Register />} />

                {/* Protected routes */}
                <Route element={<ProtectedRoute />}>
                    <Route
                        path="/dashboard"
                        element={<TicketList />}
                    />
                    <Route path="/tickets/:ticketId" element={<TicketDetail />} />
                </Route>

                {/* Unknown routes */}
                <Route
                    path="*"
                    element={<Navigate to="/login" replace />}
                />

            </Routes>
        </BrowserRouter>
    );
}

export default App;
