import { configureStore } from "@reduxjs/toolkit";
import authReducer, { expireSession } from "../features/auth/authSlice";
import { api } from './api';
import { registerUnauthorizedHandler } from './axiosInstance';

const store = configureStore({
  reducer: {
    auth: authReducer,
    [api.reducerPath]: api.reducer
  },
  middleware: getDefaultMiddleware => getDefaultMiddleware().concat(api.middleware)
});

registerUnauthorizedHandler((message) => {
  store.dispatch(expireSession(message));
  store.dispatch(api.util.resetApiState());
});

export default store;
