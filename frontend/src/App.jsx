
import {
    BrowserRouter,
    Routes,
    Route,
    Navigate,
} from "react-router";

import Login from "./features/auth/Login";
import Register from "./features/auth/Register";
import ProtectedRoute from "./features/auth/Protected.jsx";
import LogoutButton from "./features/auth/LogoutButton";

function Dashboard() {
    return (
        <div className="min-h-screen bg-gray-100 p-8">

            <header className="flex justify-between items-center bg-white p-6 rounded-xl shadow">

                <div>
                    <h1 className="text-2xl font-bold text-gray-800">
                        IT Ticket Resolution Engine
                    </h1>

                    <p className="text-gray-500">
                        Welcome to your Dashboard!
                    </p>
                </div>

                <LogoutButton />

            </header>

            <main className="mt-8">
                <h2 className="text-xl font-semibold">
                    Dashboard
                </h2>

                <p className="text-gray-600 mt-2">
                    You are successfully logged in.
                </p>
            </main>

        </div>
    );
}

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
                        element={<Dashboard />}
                    />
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
