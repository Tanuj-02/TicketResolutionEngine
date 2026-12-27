import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import AgentSkillForm from '../AgentSkillForm';

const SAMPLE_AGENT = {
  id: 17,
  username: 'arjun_rao',
  email: 'arjun.rao@example.com',
  role: 'AGENT',
  enabled: true,
};

const SAMPLE_SKILLS = [
  { id: 1, name: 'NETWORK' },
  { id: 2, name: 'DATABASE' },
  { id: 3, name: 'CLOUD' },
];

let mockUsersState = {};

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useUsersQuery: () => mockUsersState,
  };
});

function StatefulWrapper(props) {
  const [selectedAgent, setSelectedAgent] = useState(props.initialAgent || null);
  return (
    <AgentSkillForm
      {...props}
      selectedAgent={selectedAgent}
      onSelectAgent={setSelectedAgent}
    />
  );
}

describe('AgentSkillForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUsersState = {
      data: { content: [SAMPLE_AGENT], totalPages: 1, last: true },
      isFetching: false,
      error: null,
    };
  });

  it('reuses UserSelect to search and select an agent and shows blocked API notice', async () => {
    const user = userEvent.setup();
    render(<StatefulWrapper />);

    expect(screen.getByText(/Select an enabled agent above/i)).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Select an agent'), '17');

    expect(screen.getByText(/Configuring skills for/i)).toHaveTextContent('arjun.rao@example.com');
    expect(screen.getByRole('button', { name: 'Save agent skills' })).toBeDisabled();
  });

  it('loads existing skills without duplicates and saves updated selection', async () => {
    const user = userEvent.setup();
    const onSaveSkills = vi.fn().mockResolvedValue({});

    render(
      <StatefulWrapper
        initialAgent={SAMPLE_AGENT}
        skills={SAMPLE_SKILLS}
        initialSkillIds={[1, 1, 2]}
        onSaveSkills={onSaveSkills}
      />
    );

    expect(screen.getByLabelText('NETWORK')).toBeChecked();
    expect(screen.getByLabelText('DATABASE')).toBeChecked();
    expect(screen.getByLabelText('CLOUD')).not.toBeChecked();

    await user.click(screen.getByLabelText('DATABASE'));
    await user.click(screen.getByLabelText('CLOUD'));
    await user.click(screen.getByRole('button', { name: 'Save agent skills' }));

    await waitFor(() => {
      expect(onSaveSkills).toHaveBeenCalledWith({
        agentId: 17,
        skillIds: [1, 3],
      });
    });
    expect(screen.getByText('Updated skills for arjun rao.')).toBeInTheDocument();
  });

  it('preserves selected skills and displays error when save fails', async () => {
    const user = userEvent.setup();
    const onSaveSkills = vi.fn().mockRejectedValue({
      status: 503,
      data: { message: 'Routing service is unavailable.' },
    });

    render(
      <StatefulWrapper
        initialAgent={SAMPLE_AGENT}
        skills={SAMPLE_SKILLS}
        initialSkillIds={[1]}
        onSaveSkills={onSaveSkills}
      />
    );

    await user.click(screen.getByLabelText('CLOUD'));
    await user.click(screen.getByRole('button', { name: 'Save agent skills' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Routing service is unavailable.');
    expect(screen.getByLabelText('NETWORK')).toBeChecked();
    expect(screen.getByLabelText('CLOUD')).toBeChecked();
    expect(screen.queryByText(/Updated skills/)).not.toBeInTheDocument();
  });

  it('shows retry state when loading agent configuration fails', async () => {
    const user = userEvent.setup();
    const onRetryConfig = vi.fn();

    render(
      <StatefulWrapper
        initialAgent={SAMPLE_AGENT}
        skills={SAMPLE_SKILLS}
        configError={{ status: 500, data: { message: 'Internal error' } }}
        onRetryConfig={onRetryConfig}
        onSaveSkills={vi.fn()}
      />
    );

    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(onRetryConfig).toHaveBeenCalledTimes(1);
  });

  it('disables submit while save is in progress', () => {
    render(
      <StatefulWrapper
        initialAgent={SAMPLE_AGENT}
        skills={SAMPLE_SKILLS}
        initialSkillIds={[1]}
        onSaveSkills={vi.fn()}
        isSaving
      />
    );

    expect(screen.getByRole('button', { name: 'Saving skills…' })).toBeDisabled();
  });
});
