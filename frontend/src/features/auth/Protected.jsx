
import { useSelector } from "react-redux";
import { Navigate, Outlet } from "react-router-dom";

function ProtectedRoute({ allowedRoles }) {
    const { isAuthenticated, user } = useSelector(
        (state) => state.auth
    );

    // Redirect unauthenticated users to Login
    if (!isAuthenticated) {
        return <Navigate to="/login" replace />;
    }

    // Check whether the user's role is authorized
    if (
        allowedRoles &&
        !allowedRoles.includes(user?.role)
    ) {
        return <Navigate to="/unauthorized" replace />;
    }

    return <Outlet />;
}

export default ProtectedRoute;
