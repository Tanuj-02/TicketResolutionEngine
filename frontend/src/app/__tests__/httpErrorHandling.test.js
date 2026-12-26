import { beforeEach, describe, expect, it, vi } from 'vitest';
import axiosInstance, {
  registerUnauthorizedHandler,
  resetUnauthorizedHandling,
} from '../axiosInstance';
import authReducer, { expireSession, logout } from '../../features/auth/authSlice';

describe('HTTP 401 and 403 interceptor handling', () => {
  beforeEach(() => {
    localStorage.clear();
    resetUnauthorizedHandling();
  });

  it('handles HTTP 401 once per burst, clears localStorage, and notifies session expiration handler', async () => {
    localStorage.setItem('accessToken', 'expired-token');
    localStorage.setItem('user', JSON.stringify({ username: 'agent' }));
    localStorage.setItem('expiresAt', String(Date.now() + 10000));

    const handler = vi.fn();
    registerUnauthorizedHandler(handler);

    const responseReject = axiosInstance.interceptors.response.handlers[0].rejected;

    await expect(
      responseReject({ response: { status: 401 }, config: { url: '/api/incidents/assigned-to-me' } })
    ).rejects.toBeDefined();

    await expect(
      responseReject({ response: { status: 401 }, config: { url: '/api/incidents/2/acknowledge' } })
    ).rejects.toBeDefined();

    expect(handler).toHaveBeenCalledTimes(1);
    expect(handler).toHaveBeenCalledWith('Your session has expired. Please sign in again.');
    expect(localStorage.getItem('accessToken')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
  });

  it('does not trigger sign-in redirect/logout on HTTP 403 Forbidden', async () => {
    localStorage.setItem('accessToken', 'valid-token');
    const handler = vi.fn();
    registerUnauthorizedHandler(handler);

    const responseReject = axiosInstance.interceptors.response.handlers[0].rejected;

    await expect(
      responseReject({ response: { status: 403 }, config: { url: '/api/incidents/1/resolve' } })
    ).rejects.toBeDefined();

    expect(handler).not.toHaveBeenCalled();
    expect(localStorage.getItem('accessToken')).toBe('valid-token');
  });

  it('updates authSlice cleanly on expireSession and clears sessionMessage on logout', () => {
    const expired = authReducer(
      {
        user: { username: 'arjun' },
        accessToken: 'tok',
        isAuthenticated: true,
        isLoading: false,
        error: null,
        sessionMessage: null,
      },
      expireSession('Your session has expired. Please sign in again.')
    );

    expect(expired.isAuthenticated).toBe(false);
    expect(expired.accessToken).toBeNull();
    expect(expired.sessionMessage).toBe('Your session has expired. Please sign in again.');

    const cleared = authReducer(expired, logout());
    expect(cleared.sessionMessage).toBeNull();
  });
});
