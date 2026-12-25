
import { createSlice, createAsyncThunk } from "@reduxjs/toolkit";
import authService from "./authService";
import { getApiErrorMessage } from "../../utils/getApiErrorMessage";

// Restore authentication data when the application starts
const storedAuth = authService.getAuthData();

const initialState = {
    user: storedAuth?.user || null,
    accessToken: storedAuth?.accessToken || null,
    isAuthenticated: Boolean(
        storedAuth?.accessToken && storedAuth?.user
    ),
    isLoading: false,
    error: null,
    sessionMessage: null,
};

// Login API operation
export const loginUser = createAsyncThunk(
    "auth/login",
    async (credentials, { rejectWithValue }) => {
        try {
            return await authService.login(credentials);
        } catch (error) {
            return rejectWithValue(
                getApiErrorMessage(error, "Login failed. Please try again.")
            );
        }
    }
);

// Registration API operation
export const registerUser = createAsyncThunk(
    "auth/register",
    async (userData, { rejectWithValue }) => {
        try {
            return await authService.register(userData);
        } catch (error) {
            return rejectWithValue(
                getApiErrorMessage(error, "Registration failed. Please try again.")
            );
        }
    }
);

// Authentication slice
const authSlice = createSlice({
    name: "auth",
    initialState,

    reducers: {
        logout: (state) => {
            state.user = null;
            state.accessToken = null;
            state.isAuthenticated = false;
            state.isLoading = false;
            state.error = null;
            state.sessionMessage = null;
        },

        expireSession: (state, action) => {
            state.user = null;
            state.accessToken = null;
            state.isAuthenticated = false;
            state.isLoading = false;
            state.error = null;
            state.sessionMessage =
                action.payload || "Your session has expired. Please sign in again.";
        },

        clearAuthError: (state) => {
            state.error = null;
        },

        clearSessionMessage: (state) => {
            state.sessionMessage = null;
        },
    },

    extraReducers: (builder) => {
        builder
            // Login pending
            .addCase(loginUser.pending, (state) => {
                state.isLoading = true;
                state.error = null;
            })

            // Login successful
            .addCase(loginUser.fulfilled, (state, action) => {
                state.isLoading = false;

                state.user = {
                    userId: action.payload.userId,
                    username: action.payload.username,
                    email: action.payload.email,
                    role: action.payload.role,
                };

                state.accessToken = action.payload.accessToken;
                state.isAuthenticated = true;
                state.error = null;
                state.sessionMessage = null;
            })

            // Login failed
            .addCase(loginUser.rejected, (state, action) => {
                state.isLoading = false;
                state.user = null;
                state.accessToken = null;
                state.isAuthenticated = false;
                state.error = action.payload;
            })

            // Registration pending
            .addCase(registerUser.pending, (state) => {
                state.isLoading = true;
                state.error = null;
            })

            // Registration successful
            .addCase(registerUser.fulfilled, (state) => {
                state.isLoading = false;
                state.error = null;
            })

            // Registration failed
            .addCase(registerUser.rejected, (state, action) => {
                state.isLoading = false;
                state.error = action.payload;
            });
    },
});

export const { logout, expireSession, clearAuthError, clearSessionMessage } = authSlice.actions;

export default authSlice.reducer;
