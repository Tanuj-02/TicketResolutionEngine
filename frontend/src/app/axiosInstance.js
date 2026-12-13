
import axios from "axios";

const axiosInstance = axios.create({
    baseURL: "",
    timeout: 45000,
    headers: {
        "Content-Type": "application/json",
    },
});

// Request interceptor
axiosInstance.interceptors.request.use(
    (config) => {
        const isAuthRequest = config.url?.startsWith("/api/auth/");

        if (!isAuthRequest) {
            const token = localStorage.getItem("accessToken");

            if (token) {
                config.headers.Authorization = `Bearer ${token}`;
            }
        }

        return config;
    },
    (error) => {
        return Promise.reject(error);
    }
);

// Response interceptor
axiosInstance.interceptors.response.use(
    (response) => response,
    (error) => {
        if (
            error.response?.status === 401 &&
            !error.config?.url?.startsWith("/api/auth/")
        ) {
            localStorage.removeItem("accessToken");
            localStorage.removeItem("user");
            localStorage.removeItem("expiresAt");

            window.location.href = "/login";
        }

        return Promise.reject(error);
    }
);

export default axiosInstance;
