import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Provider } from 'react-redux';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import MyIncidents from '../MyIncidents';
import ProtectedRoute from '../../auth/Protected';
import AuthForm from '../../auth/AuthForm';
import store from '../../../app/store';
import { expireSession } from '../../auth/authSlice';

const mockRefetch = vi.fn();
const mockAcknowledge = vi.fn();
const mockStartInvestigation = vi.fn();
const mockAddNote = vi.fn();
const mockResolveIncident = vi.fn();

let mockQueryState = {};

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useAssignedIncidentsQuery: () => mockQueryState,
    useAcknowledgeIncidentMutation: () => [mockAcknowledge, { isLoading: false }],
    useStartInvestigationMutation: () => [mockStartInvestigation, { isLoading: false }],
    useAddInvestigationNoteMutation: () => [mockAddNote, { isLoading: false }],
    useResolveIncidentMutation: () => [mockResolveIncident, { isLoading: false }],
  };
});

function createDeferred() {
  let resolve;
  let reject;
  const promise = new Promise((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

function makeIncident(overrides = {}) {
  return {
    id: 1,
    code: 'INC-1001',
    title: 'Checkout API latency spike',
    description: 'P99 latency exceeded threshold',
    severity: 'HIGH',
    status: 'OPEN',
    resolution: null,
    ...overrides,
  };
}

describe('MyIncidents integration & responder UX', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockRefetch.mockResolvedValue({});
    mockQueryState = {
      data: { content: [], totalElements: 0, size: 10 },
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockRefetch,
    };
  });

  it('renders LoadingState during initial load without blank screen', () => {
    mockQueryState = {
      data: undefined,
      isLoading: true,
      isFetching: true,
      error: null,
      refetch: mockRefetch,
    };

    render(<MyIncidents />);
    expect(screen.getByRole('status')).toHaveTextContent('Loading assigned incidents...');
  });

  it('renders EmptyState when API succeeds with zero assigned incidents', () => {
    render(<MyIncidents />);
    expect(screen.getByText('No incidents assigned to you.')).toBeInTheDocument();
  });

  it('renders RetryState on API failure and triggers refetch on retry click', async () => {
    const user = userEvent.setup();
    mockQueryState = {
      data: undefined,
      isLoading: false,
      isFetching: false,
      error: { status: 'FETCH_ERROR', isNetworkError: true },
      refetch: mockRefetch,
    };

    render(<MyIncidents />);
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Unable to connect to the server. Please try again.'
    );
    expect(screen.queryByText('No incidents assigned to you.')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /retry/i }));
    expect(mockRefetch).toHaveBeenCalledTimes(1);
  });

  it('validates blank, whitespace, and overlong investigation notes inline and prevents invalid API calls', async () => {
    const user = userEvent.setup();
    mockQueryState.data = {
      content: [makeIncident({ id: 10, status: 'INVESTIGATING' })],
      totalElements: 1,
      size: 10,
    };

    render(<MyIncidents />);
    const noteInput = screen.getByLabelText(/investigation note/i);
    const saveButton = screen.getByRole('button', { name: /save note/i });

    await user.click(saveButton);
    expect(screen.getByText('Investigation note cannot be empty.')).toBeInTheDocument();
    expect(mockAddNote).not.toHaveBeenCalled();

    await user.type(noteInput, '   ');
    await user.click(saveButton);
    expect(screen.getByText('Investigation note cannot be empty.')).toBeInTheDocument();
    expect(mockAddNote).not.toHaveBeenCalled();

    fireEvent.change(noteInput, { target: { value: 'x'.repeat(1001) } });
    expect(screen.getByText('Note cannot exceed 1000 characters.')).toBeInTheDocument();
    await user.click(saveButton);
    expect(mockAddNote).not.toHaveBeenCalled();

    fireEvent.change(noteInput, { target: { value: '  Verified DB pool metrics.  ' } });
    expect(screen.queryByText(/cannot exceed|cannot be empty/i)).not.toBeInTheDocument();

    mockAddNote.mockReturnValue({ unwrap: () => Promise.resolve({}) });
    await user.click(saveButton);
    expect(mockAddNote).toHaveBeenCalledWith({
      incidentId: 10,
      note: 'Verified DB pool metrics.',
    });
  });

  it('validates blank and overlong resolution text and preserves text when API fails', async () => {
    const user = userEvent.setup();
    mockQueryState.data = {
      content: [makeIncident({ id: 11, status: 'INVESTIGATING' })],
      totalElements: 1,
      size: 10,
    };

    render(<MyIncidents />);
    const resolutionInput = screen.getByLabelText(/resolution/i);
    const resolveButton = screen.getByRole('button', { name: /resolve incident/i });

    await user.click(resolveButton);
    expect(screen.getByText('Resolution details are required.')).toBeInTheDocument();
    expect(mockResolveIncident).not.toHaveBeenCalled();

    fireEvent.change(resolutionInput, { target: { value: 'r'.repeat(5001) } });
    expect(
      screen.getByText('Resolution exceeds the maximum allowed length (5000 characters).')
    ).toBeInTheDocument();
    await user.click(resolveButton);
    expect(mockResolveIncident).not.toHaveBeenCalled();

    fireEvent.change(resolutionInput, { target: { value: 'Increased connection pool size.' } });
    mockResolveIncident.mockReturnValue({
      unwrap: () => Promise.reject({ status: 500, data: { message: 'Server busy' } }),
    });

    await user.click(resolveButton);
    expect(await screen.findByRole('alert')).toHaveTextContent('Server busy');
    expect(resolutionInput).toHaveValue('Increased connection pool size.');
    expect(resolveButton).not.toBeDisabled();
  });

  it('handles HTTP 403 without redirecting and HTTP 409 by refreshing latest incident data', async () => {
    const user = userEvent.setup();
    mockQueryState.data = {
      content: [makeIncident({ id: 12, status: 'OPEN' })],
      totalElements: 1,
      size: 10,
    };

    render(<MyIncidents />);
    const ackButton = screen.getByRole('button', { name: /^acknowledge$/i });

    mockAcknowledge.mockReturnValueOnce({
      unwrap: () => Promise.reject({ status: 403, data: { message: 'Forbidden' } }),
    });
    await user.click(ackButton);
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'You do not have permission to perform this action.'
    );
    expect(screen.getByText('INC-1001')).toBeInTheDocument();

    mockAcknowledge.mockReturnValueOnce({
      unwrap: () => Promise.reject({ status: 409, data: { message: 'Conflict' } }),
    });
    await user.click(ackButton);
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'This incident was updated by another user. The latest details have been refreshed. Please review and try again.'
    );
    expect(mockRefetch).toHaveBeenCalledTimes(1);
    expect(mockAcknowledge).toHaveBeenCalledTimes(2);
  });

  it('shows pending and post-confirmation success states for all responder actions and prevents rapid duplicate clicks', async () => {
    const user = userEvent.setup();

    const ackDeferred = createDeferred();
    mockAcknowledge.mockReturnValue({ unwrap: () => ackDeferred.promise });

    const invDeferred = createDeferred();
    mockStartInvestigation.mockReturnValue({ unwrap: () => invDeferred.promise });

    const noteDeferred = createDeferred();
    mockAddNote.mockReturnValue({ unwrap: () => noteDeferred.promise });

    const resolveDeferred = createDeferred();
    mockResolveIncident.mockReturnValue({ unwrap: () => resolveDeferred.promise });

    mockQueryState.data = {
      content: [
        makeIncident({ id: 1, code: 'INC-1', status: 'OPEN' }),
        makeIncident({ id: 2, code: 'INC-2', status: 'ACKNOWLEDGED' }),
        makeIncident({ id: 3, code: 'INC-3', status: 'INVESTIGATING' }),
        makeIncident({ id: 4, code: 'INC-4', status: 'INVESTIGATING' }),
      ],
      totalElements: 4,
      size: 10,
    };

    render(<MyIncidents />);

    // 1. Acknowledge + rapid double-click protection
    const ackBtn = screen.getByRole('button', { name: /^acknowledge$/i });
    await user.click(ackBtn);
    await user.click(screen.getByRole('button', { name: /acknowledging/i }));
    expect(mockAcknowledge).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('button', { name: /acknowledging/i })).toBeDisabled();
    // Unrelated incident actions stay enabled
    expect(screen.getByRole('button', { name: /start investigation/i })).not.toBeDisabled();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();

    await act(async () => {
      ackDeferred.resolve({});
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Incident acknowledged successfully.'
    );

    // 2. Start investigation
    const invBtn = screen.getByRole('button', { name: /start investigation/i });
    await user.click(invBtn);
    expect(screen.getByRole('button', { name: /starting\.\.\./i })).toBeDisabled();
    await act(async () => {
      invDeferred.resolve({});
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Investigation started successfully.'
    );

    // 3. Submit investigation note on INC-3 without blocking INC-4
    const noteInputs = screen.getAllByLabelText(/investigation note/i);
    const saveNoteButtons = screen.getAllByRole('button', { name: /save note/i });
    fireEvent.change(noteInputs[0], { target: { value: 'Checked pod logs' } });
    await user.click(saveNoteButtons[0]);
    expect(screen.getByRole('button', { name: /saving note\.\.\./i })).toBeDisabled();
    expect(saveNoteButtons[1]).not.toBeDisabled();

    await act(async () => {
      noteDeferred.resolve({});
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Investigation note added successfully.'
    );
    expect(noteInputs[0]).toHaveValue('');

    // 4. Resolve incident on INC-4
    const resolutionInputs = screen.getAllByLabelText(/resolution/i);
    const resolveButtons = screen.getAllByRole('button', { name: /resolve incident/i });
    fireEvent.change(resolutionInputs[1], { target: { value: 'Restarted worker nodes' } });
    await user.click(resolveButtons[1]);
    expect(screen.getByRole('button', { name: /resolving\.\.\./i })).toBeDisabled();

    await act(async () => {
      resolveDeferred.resolve({});
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Incident resolved successfully.'
    );
    expect(resolutionInputs[1]).toHaveValue('');
  });

  it('redirects to sign-in on expired session (401) and displays session expiration message', async () => {
    render(
      <Provider store={store}>
        <MemoryRouter initialEntries={['/incidents']}>
          <Routes>
            <Route path="/login" element={<AuthForm />} />
            <Route element={<ProtectedRoute allowedRoles={['AGENT']} />}>
              <Route path="/incidents" element={<div>Protected Incidents</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </Provider>
    );

    await act(async () => {
      store.dispatch(expireSession('Your session has expired. Please sign in again.'));
    });

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Your session has expired. Please sign in again.'
      );
    });
  });
});
