
import { useDispatch } from "react-redux";
import { useNavigate } from "react-router-dom";

import authService from "./authService";
import { logout } from "./authSlice";

function LogoutButton() {
    const dispatch = useDispatch();
    const navigate = useNavigate();

    const handleLogout = () => {
        // Clear authentication data from localStorage
        authService.logout();

        // Clear authentication state from Redux
        dispatch(logout());

        // Redirect user to login page
        navigate("/login", { replace: true });
    };

    return (
        <button
            type="button"
            onClick={handleLogout}
            className="bg-red-600 hover:bg-red-700 text-white px-5 py-2 rounded-lg font-semibold"
        >
            Logout
        </button>
    );
}

export default LogoutButton;
