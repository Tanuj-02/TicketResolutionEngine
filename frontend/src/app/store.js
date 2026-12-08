import { configureStore } from '@reduxjs/toolkit';
import authReducer, { clearSession } from '../features/auth/authSlice';
import { registerUnauthorizedHandler } from '../services/apiClient';

export const store = configureStore({
  reducer: {
    auth: authReducer,
  },
});

registerUnauthorizedHandler((message) => {
  store.dispatch(clearSession(message));
});
