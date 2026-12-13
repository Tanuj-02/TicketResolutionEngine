
import axiosInstance from "../../app/axiosInstance";

// Save authentication information in localStorage
const saveAuthData = (data) => {
    const authData = {
        accessToken: data.accessToken,
        user: {
            userId: data.userId,
            username: data.username,
            email: data.email,
            role: data.role,
        },
        expiresAt: Date.now() + data.expiresIn * 1000,
    };

    localStorage.setItem("accessToken", authData.accessToken);
    localStorage.setItem("user", JSON.stringify(authData.user));
    localStorage.setItem("expiresAt", String(authData.expiresAt));
};

// Retrieve authentication information
const getAuthData = () => {
    const accessToken = localStorage.getItem("accessToken");
    const user = localStorage.getItem("user");
    const expiresAt = Number(localStorage.getItem("expiresAt"));

    if (!accessToken || !user || !expiresAt || Date.now() >= expiresAt) {
        logout();
        return null;
    }

    try {
        return {
            accessToken,
            user: JSON.parse(user),
            expiresAt,
        };
    } catch {
        logout();
        return null;
    }
};

// Clear authentication information
const logout = () => {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("user");
    localStorage.removeItem("expiresAt");
};

// Login API
const login = async (credentials) => {
    const response = await axiosInstance.post(
        "/api/auth/login",
        credentials
    );

    saveAuthData(response.data);

    return response.data;
};

// Registration API
const register = async (userData) => {
    const response = await axiosInstance.post(
        "/api/auth/register",
        userData
    );

    return response.data;
};

const authService = {
    login,
    register,
    logout,
    getAuthData,
};

export default authService;
