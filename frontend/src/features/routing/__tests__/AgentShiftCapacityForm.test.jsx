import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import AgentShiftCapacityForm from '../AgentShiftCapacityForm';
import {
  toUtcDateTimeInput,
  toUtcIsoInstant,
  validateAgentShiftCapacity,
  validateMaxActive,
  validateShiftWindow,
} from '../routingValidation';

const SAMPLE_AGENT = {
  id: 17,
  username: 'arjun_rao',
  email: 'arjun.rao@example.com',
  role: 'AGENT',
  enabled: true,
};

describe('routingValidation', () => {
  it('validates maxActive against routing schema rules (integer >= 0)', () => {
    expect(validateMaxActive('0')).toBeNull();
    expect(validateMaxActive('5')).toBeNull();
    expect(validateMaxActive('')).toBe('Maximum active tickets is required.');
    expect(validateMaxActive('-1')).toBe('Maximum active tickets must be 0 or greater.');
    expect(validateMaxActive('2.5')).toBe('Maximum active tickets must be a whole number.');
  });

  it('validates shift windows with UTC conversion and endsAt > startsAt', () => {
    expect(toUtcDateTimeInput('2026-12-27T09:00:00Z')).toBe('2026-12-27T09:00');
    expect(toUtcIsoInstant('2026-12-27T09:00')).toBe('2026-12-27T09:00:00.000Z');
    expect(validateShiftWindow({ startsAt: '2026-12-27T09:00', endsAt: '2026-12-27T17:00' })).toBeNull();
    expect(validateShiftWindow({ startsAt: '2026-12-27T17:00', endsAt: '2026-12-27T17:00' }))
      .toBe('Shift end time must be after the start time.');
    expect(validateShiftWindow({ startsAt: '2026-12-27T09:00', endsAt: '' }))
      .toBe('Both shift start and end times (UTC) are required.');
  });

  it('aggregates shift and capacity validation', () => {
    const result = validateAgentShiftCapacity(
      [{ startsAt: '2026-12-27T12:00', endsAt: '2026-12-27T10:00' }],
      '-2'
    );
    expect(result.isValid).toBe(false);
    expect(result.maxActiveError).toBeTruthy();
    expect(result.shiftErrors[0]).toBeTruthy();
  });
});

describe('AgentShiftCapacityForm', () => {
  it('prompts for agent selection when none is selected', () => {
    render(<AgentShiftCapacityForm />);
    expect(screen.getByText(/Select an enabled agent in Agent skill assignment/i)).toBeInTheDocument();
  });

  it('keeps saving disabled while routing API is unavailable', () => {
    render(<AgentShiftCapacityForm selectedAgent={SAMPLE_AGENT} />);
    expect(screen.getByRole('button', { name: 'Save shifts & capacity' })).toBeDisabled();
  });

  it('loads saved shifts and capacity, allows editing, and saves UTC payload', async () => {
    const user = userEvent.setup();
    const onSaveConfig = vi.fn().mockResolvedValue({});

    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[{ startsAt: '2026-12-27T09:00:00Z', endsAt: '2026-12-27T17:00:00Z' }]}
        initialMaxActive={4}
        onSaveConfig={onSaveConfig}
      />
    );

    expect(screen.getByLabelText('Maximum active tickets')).toHaveValue(4);
    expect(screen.getByLabelText('Shift 1 start (UTC)')).toHaveValue('2026-12-27T09:00');
    expect(screen.getByLabelText('Shift 1 end (UTC)')).toHaveValue('2026-12-27T17:00');

    await user.clear(screen.getByLabelText('Maximum active tickets'));
    await user.type(screen.getByLabelText('Maximum active tickets'), '6');
    await user.click(screen.getByRole('button', { name: 'Add shift' }));
    await user.type(screen.getByLabelText('Shift 2 start (UTC)'), '2026-12-28T09:00');
    await user.type(screen.getByLabelText('Shift 2 end (UTC)'), '2026-12-28T17:00');
    await user.click(screen.getByRole('button', { name: 'Save shifts & capacity' }));

    await waitFor(() => {
      expect(onSaveConfig).toHaveBeenCalledWith({
        agentId: 17,
        maxActive: 6,
        shifts: [
          { startsAt: '2026-12-27T09:00:00.000Z', endsAt: '2026-12-27T17:00:00.000Z' },
          { startsAt: '2026-12-28T09:00:00.000Z', endsAt: '2026-12-28T17:00:00.000Z' },
        ],
      });
    });
    expect(screen.getByText('Saved shifts and capacity for arjun rao.')).toBeInTheDocument();
  });

  it('shows validation errors and blocks invalid submission', async () => {
    const user = userEvent.setup();
    const onSaveConfig = vi.fn();

    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[{ startsAt: '2026-12-27T17:00:00Z', endsAt: '2026-12-27T09:00:00Z' }]}
        initialMaxActive={-1}
        onSaveConfig={onSaveConfig}
      />
    );

    await user.click(screen.getByRole('button', { name: 'Save shifts & capacity' }));

    expect(screen.getByText('Maximum active tickets must be 0 or greater.')).toBeInTheDocument();
    expect(screen.getByText('Shift end time must be after the start time.')).toBeInTheDocument();
    expect(onSaveConfig).not.toHaveBeenCalled();
  });

  it('preserves user input and displays error when save fails', async () => {
    const user = userEvent.setup();
    const onSaveConfig = vi.fn().mockRejectedValue({
      status: 400,
      data: { message: 'Shifts cannot overlap.' },
    });

    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[{ startsAt: '2026-12-27T09:00:00Z', endsAt: '2026-12-27T17:00:00Z' }]}
        initialMaxActive={3}
        onSaveConfig={onSaveConfig}
      />
    );

    await user.clear(screen.getByLabelText('Maximum active tickets'));
    await user.type(screen.getByLabelText('Maximum active tickets'), '8');
    await user.click(screen.getByRole('button', { name: 'Save shifts & capacity' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Shifts cannot overlap.');
    expect(screen.getByLabelText('Maximum active tickets')).toHaveValue(8);
  });

  it('disables submit while save is in progress', () => {
    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[]}
        initialMaxActive={2}
        onSaveConfig={vi.fn()}
        isSaving
      />
    );

    expect(screen.getByRole('button', { name: 'Saving configuration…' })).toBeDisabled();
  });

  it('saves shifts and capacity independently when split handlers are provided', async () => {
    const user = userEvent.setup();
    const onSaveShifts = vi.fn().mockResolvedValue({});
    const onSaveCapacity = vi.fn().mockResolvedValue({});

    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[{ startsAt: '2026-12-30T09:00:00Z', endsAt: '2026-12-30T17:00:00Z' }]}
        initialMaxActive={3}
        onSaveShifts={onSaveShifts}
        onSaveCapacity={onSaveCapacity}
      />
    );

    await user.clear(screen.getByLabelText('Maximum active tickets'));
    await user.type(screen.getByLabelText('Maximum active tickets'), '0');
    await user.click(screen.getByRole('button', { name: 'Save capacity' }));

    await waitFor(() => {
      expect(onSaveCapacity).toHaveBeenCalledWith({ agentId: 17, maxActive: 0 });
    });
    expect(screen.getByText('Saved capacity for arjun rao.')).toBeInTheDocument();
    expect(onSaveShifts).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: 'Save shifts' }));
    await waitFor(() => {
      expect(onSaveShifts).toHaveBeenCalledWith({
        agentId: 17,
        shifts: [{ startsAt: '2026-12-30T09:00:00.000Z', endsAt: '2026-12-30T17:00:00.000Z' }],
      });
    });
    expect(screen.getByText('Saved shift windows for arjun rao.')).toBeInTheDocument();
  });

  it('disables independent shift and capacity save buttons while their respective requests are pending', () => {
    render(
      <AgentShiftCapacityForm
        selectedAgent={SAMPLE_AGENT}
        initialShifts={[]}
        initialMaxActive={2}
        onSaveShifts={vi.fn()}
        isSavingShifts
        onSaveCapacity={vi.fn()}
        isSavingCapacity
      />
    );

    expect(screen.getByRole('button', { name: 'Saving shifts…' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Saving capacity…' })).toBeDisabled();
  });
});
