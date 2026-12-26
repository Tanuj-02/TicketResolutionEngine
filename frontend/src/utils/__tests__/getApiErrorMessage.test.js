import { describe, expect, it } from 'vitest';
import { getApiErrorMessage } from '../getApiErrorMessage';

describe('getApiErrorMessage', () => {
  it('extracts message from RTK Query FetchBaseQueryError with data.message', () => {
    const err = { status: 404, data: { message: 'Incident not found' } };
    expect(getApiErrorMessage(err)).toBe('Incident not found');
  });

  it('extracts error field from RTK Query FetchBaseQueryError when data.message is missing', () => {
    const err = { status: 403, data: { error: 'Forbidden' } };
    expect(getApiErrorMessage(err)).toBe('Forbidden');
  });

  it('extracts message from RTK Query SerializedError and custom errors', () => {
    expect(getApiErrorMessage({ name: 'Error', message: 'Validation failed' })).toBe(
      'Validation failed'
    );
    expect(getApiErrorMessage({ status: 'CUSTOM_ERROR', error: 'Custom service failure' })).toBe(
      'Custom service failure'
    );
  });

  it('extracts message from Axios error.response.data.message and error.response.data.error', () => {
    const withMessage = {
      isAxiosError: true,
      response: { status: 403, data: { message: 'Access denied' } },
    };
    expect(getApiErrorMessage(withMessage)).toBe('Access denied');

    const withError = {
      isAxiosError: true,
      response: { status: 409, data: { error: 'Conflict detected' } },
    };
    expect(getApiErrorMessage(withError)).toBe('Conflict detected');

    const withAxiosMessage = {
      response: { status: 400 },
      message: 'Bad request payload',
    };
    expect(getApiErrorMessage(withAxiosMessage)).toBe('Bad request payload');
  });

  it('returns friendly network failure message for RTK Query and Axios network errors', () => {
    expect(
      getApiErrorMessage({ status: 'FETCH_ERROR', error: 'TypeError: Failed to fetch' })
    ).toBe('Unable to connect to the server. Please try again.');

    expect(
      getApiErrorMessage({ isAxiosError: true, message: 'Network Error', code: 'ERR_NETWORK' })
    ).toBe('Unable to connect to the server. Please try again.');

    expect(
      getApiErrorMessage({ isNetworkError: true, message: 'Unable to reach the server.' })
    ).toBe('Unable to connect to the server. Please try again.');
  });

  it('handles standard JS Errors, null/undefined, and unknown error objects safely', () => {
    expect(getApiErrorMessage(new Error('Unexpected state'))).toBe('Unexpected state');
    expect(getApiErrorMessage(null)).toBe('Something went wrong. Please try again.');
    expect(getApiErrorMessage(undefined)).toBe('Something went wrong. Please try again.');
    expect(getApiErrorMessage({})).toBe('Something went wrong. Please try again.');
  });

  it('does not expose raw stack traces or internal server exception details', () => {
    const stackErr = new Error(
      'java.lang.NullPointerException: Cannot invoke method\n\tat com.runtimerangers.Service.run(Service.java:42)'
    );
    expect(getApiErrorMessage(stackErr)).toBe('Something went wrong. Please try again.');

    const server500 = {
      status: 500,
      data: { message: 'org.springframework.dao.DataAccessResourceFailureException: JDBC fail' },
    };
    expect(getApiErrorMessage(server500)).toBe('Something went wrong. Please try again.');
  });
});
