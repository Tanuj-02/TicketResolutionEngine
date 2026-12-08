import { createSlice } from '@reduxjs/toolkit';

function loadStoredUser() {
  try {
    const raw = sessionStorage.getItem('auth_user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

function loadStoredToken() {
  try {
    return sessionStorage.getItem('auth_token');
  } catch {
    return null;
  }
}

const initialState = {
  user: loadStoredUser(),
  token: loadStoredToken(),
  sessionMessage: null,
};

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    setCredentials(state, action) {
      const { user, token } = action.payload;
      state.user = user;
      state.token = token;
      state.sessionMessage = null;
      try {
        sessionStorage.setItem('auth_user', JSON.stringify(user));
        sessionStorage.setItem('auth_token', token);
      } catch {
        // Storage unavailable; keep in-memory state
      }
    },
    clearSession(state, action) {
      state.user = null;
      state.token = null;
      state.sessionMessage = action.payload || null;
      try {
        sessionStorage.removeItem('auth_user');
        sessionStorage.removeItem('auth_token');
      } catch {
        // Ignore storage error
      }
    },
    clearSessionMessage(state) {
      state.sessionMessage = null;
    },
  },
});

export const { setCredentials, clearSession, clearSessionMessage } = authSlice.actions;
export default authSlice.reducer;
