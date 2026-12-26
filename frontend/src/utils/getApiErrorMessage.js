const NETWORK_ERROR_MESSAGE = 'Unable to connect to the server. Please try again.';
const DEFAULT_ERROR_MESSAGE = 'Something went wrong. Please try again.';

const STATUS_FALLBACK_MESSAGES = {
  400: 'Invalid request. Please review your input and try again.',
  401: 'Your session has expired. Please sign in again.',
  403: 'You do not have permission to perform this action.',
  404: 'The requested resource was not found.',
  409: 'This resource was modified by another request. Please refresh and try again.',
  500: DEFAULT_ERROR_MESSAGE,
};

function sanitizeMessage(candidate) {
  if (typeof candidate !== 'string') {
    return null;
  }

  const trimmed = candidate.trim();
  if (!trimmed) {
    return null;
  }

  // Strip raw Java/JS stack traces or internal server/database diagnostics.
  const looksTechnical =
    /\n\s*at\s+[\w.$<>]+\(/.test(trimmed) ||
    /(java\.|org\.springframework\.|jakarta\.|SQLException|JDBC|Hibernate|NullPointerException|ECONNREFUSED\s+\d)/i.test(
      trimmed
    );

  if (looksTechnical) {
    return null;
  }

  // Use the first line if a multi-line message slipped through.
  const firstLine = trimmed.split(/\r?\n/)[0].trim();
  return firstLine || null;
}

function isNetworkFailure(error) {
  if (!error || typeof error !== 'object') {
    return false;
  }

  if (error.isNetworkError === true) {
    return true;
  }

  if (error.status === 'FETCH_ERROR' || error.status === 'TIMEOUT_ERROR') {
    return true;
  }

  if (error.isAxiosError && !error.response) {
    return true;
  }

  if (
    error.code === 'ERR_NETWORK' ||
    error.code === 'ECONNABORTED' ||
    error.code === 'ECONNREFUSED'
  ) {
    return true;
  }

  if (
    typeof error.message === 'string' &&
    /^(network error|failed to fetch|load failed|networkerror)/i.test(error.message.trim())
  ) {
    return true;
  }

  return false;
}

/**
 * Extracts a safe, user-friendly error message from RTK Query errors,
 * Axios errors, standard Error instances, or unknown values.
 */
export function getApiErrorMessage(error, fallback = DEFAULT_ERROR_MESSAGE) {
  if (error == null) {
    return fallback;
  }

  if (typeof error === 'string') {
    return sanitizeMessage(error) || fallback;
  }

  if (typeof error !== 'object') {
    return fallback;
  }

  if (isNetworkFailure(error)) {
    return NETWORK_ERROR_MESSAGE;
  }

  // Axios error shape: error.response.data.{message, error}
  const axiosData = error.response?.data;
  if (axiosData && typeof axiosData === 'object') {
    const axiosMessage =
      sanitizeMessage(axiosData.message) || sanitizeMessage(axiosData.error);
    if (axiosMessage) {
      return axiosMessage;
    }
  } else if (typeof axiosData === 'string') {
    const axiosStringMessage = sanitizeMessage(axiosData);
    if (axiosStringMessage) {
      return axiosStringMessage;
    }
  }

  // RTK Query FetchBaseQueryError / custom error shape: error.data.{message, error}
  const rtkData = error.data;
  if (rtkData && typeof rtkData === 'object') {
    const rtkMessage =
      sanitizeMessage(rtkData.message) || sanitizeMessage(rtkData.error);
    if (rtkMessage) {
      return rtkMessage;
    }
  } else if (typeof rtkData === 'string') {
    const rtkStringMessage = sanitizeMessage(rtkData);
    if (rtkStringMessage) {
      return rtkStringMessage;
    }
  }

  // HTTP status fallback before inspecting generic Error.message (e.g., "Request failed with status code 500")
  const httpStatus = error.response?.status ?? (typeof error.status === 'number' ? error.status : null);
  if (httpStatus === 500) {
    return DEFAULT_ERROR_MESSAGE;
  }

  // Direct message on SerializedError, custom error, or standard JS Error
  const directMessage = sanitizeMessage(error.message);
  if (directMessage && !/^request failed with status code \d+$/i.test(directMessage)) {
    return directMessage;
  }

  // RTK Query error string field (e.g., PARSING_ERROR / CUSTOM_ERROR)
  const rtkErrorField = sanitizeMessage(error.error);
  if (rtkErrorField) {
    return rtkErrorField;
  }

  if (httpStatus && STATUS_FALLBACK_MESSAGES[httpStatus]) {
    return STATUS_FALLBACK_MESSAGES[httpStatus];
  }

  return fallback;
}

export default getApiErrorMessage;
