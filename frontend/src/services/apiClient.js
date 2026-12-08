export class ApiError extends Error {
  constructor({ status, error, message, details = null, path = null, isNetworkError = false }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.error = error;
    this.details = details;
    this.path = path;
    this.isNetworkError = isNetworkError;
  }
}

let unauthorizedHandler = null;

export function registerUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

const DEFAULT_ERROR_MESSAGES = {
  400: 'Please check your input and try again.',
  401: 'Your session has expired or you are not authenticated. Please log in.',
  403: 'You do not have permission to perform this action.',
  404: 'The requested resource could not be found.',
  405: 'This action is not supported.',
  409: 'This request conflicts with existing data.',
  415: 'Unsupported request format.',
  422: 'The requested operation cannot be completed.',
  500: 'Something went wrong on the server. Please try again later.',
};

function getStoredToken() {
  try {
    return sessionStorage.getItem('auth_token');
  } catch {
    return null;
  }
}

async function parseJsonSafely(response) {
  const contentType = response.headers.get('content-type') || '';
  if (!contentType.includes('application/json')) {
    return null;
  }
  try {
    return await response.json();
  } catch {
    return null;
  }
}

export async function apiRequest(endpoint, options = {}) {
  const { method = 'GET', body, headers = {}, skipAuthRedirect = false } = options;

  const requestHeaders = {
    Accept: 'application/json',
    ...headers,
  };

  if (body !== undefined) {
    requestHeaders['Content-Type'] = 'application/json';
  }

  const token = getStoredToken();
  if (token) {
    requestHeaders.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(endpoint, {
      method,
      headers: requestHeaders,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError({
      status: 0,
      error: 'NETWORK_ERROR',
      message: 'Unable to reach the server. Please check your connection and try again.',
      isNetworkError: true,
    });
  }

  const payload = await parseJsonSafely(response);

  if (!response.ok) {
    const status = response.status;
    const message =
      (payload && typeof payload.message === 'string' && payload.message.trim()) ||
      DEFAULT_ERROR_MESSAGES[status] ||
      'An unexpected error occurred.';

    if (status === 401 && !skipAuthRedirect && typeof unauthorizedHandler === 'function') {
      unauthorizedHandler(message);
    }

    throw new ApiError({
      status,
      error: (payload && payload.error) || `HTTP_${status}`,
      message,
      details: payload && payload.details ? payload.details : null,
      path: payload && payload.path ? payload.path : endpoint,
    });
  }

  return payload;
}
