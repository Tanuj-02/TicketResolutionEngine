import axios from "axios";

const SESSION_EXPIRED_MESSAGE = "Your session has expired. Please sign in again.";

let unauthorizedHandler = null;
let isHandlingUnauthorized = false;

export function registerUnauthorizedHandler(handler) {
    unauthorizedHandler = handler;
}

export function resetUnauthorizedHandling() {
    isHandlingUnauthorized = false;
}

function clearStoredSession() {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("user");
    localStorage.removeItem("expiresAt");
}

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
                isHandlingUnauthorized = false;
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
        const status = error.response?.status;
        const isAuthRequest = error.config?.url?.startsWith("/api/auth/");

        if (status === 401 && !isAuthRequest && !isHandlingUnauthorized) {
            isHandlingUnauthorized = true;
            clearStoredSession();

            if (typeof unauthorizedHandler === "function") {
                unauthorizedHandler(SESSION_EXPIRED_MESSAGE);
            } else if (window.location.pathname !== "/login") {
                window.location.assign("/login");
            }
        }

        return Promise.reject(error);
    }
);

export default axiosInstance;
