import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import CategorySkillForm from '../CategorySkillForm';

const mockRefetch = vi.fn();
let mockCategoriesState = {};

vi.mock('../../../app/api', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    useCategoriesQuery: () => mockCategoriesState,
  };
});

const SAMPLE_CATEGORIES = [
  { id: 1, name: 'Network', description: 'Wi-Fi and VPN issues' },
  { id: 2, name: 'Hardware', description: 'Laptops and peripherals' },
];

const SAMPLE_SKILLS = [
  { id: 10, name: 'NETWORK' },
  { id: 20, name: 'HARDWARE' },
];

describe('CategorySkillForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockCategoriesState = {
      data: SAMPLE_CATEGORIES,
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockRefetch,
    };
  });

  it('shows loading state while categories load', () => {
    mockCategoriesState = {
      data: [],
      isLoading: true,
      isFetching: true,
      error: null,
      refetch: mockRefetch,
    };

    render(<CategorySkillForm />);
    expect(screen.getByText('Loading categories and skill mappings…')).toBeInTheDocument();
  });

  it('shows empty state when no categories exist', () => {
    mockCategoriesState = {
      data: [],
      isLoading: false,
      isFetching: false,
      error: null,
      refetch: mockRefetch,
    };

    render(<CategorySkillForm />);
    expect(screen.getByText('No ticket categories available.')).toBeInTheDocument();
  });

  it('shows retry state on categories API error and calls refetch', async () => {
    const user = userEvent.setup();
    mockCategoriesState = {
      data: [],
      isLoading: false,
      isFetching: false,
      error: { status: 500, data: { message: 'Internal error' } },
      refetch: mockRefetch,
    };

    render(<CategorySkillForm />);
    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(mockRefetch).toHaveBeenCalledTimes(1);
  });

  it('displays real categories and keeps saving disabled while routing API is unavailable', () => {
    render(<CategorySkillForm />);
    expect(screen.getByRole('heading', { level: 3, name: 'Network' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 3, name: 'Hardware' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save mapping' })).toBeDisabled();
    expect(screen.getByText(/Skills API not yet available/i)).toBeInTheDocument();
  });

  it('validates required fields and saves a mapping when API handler is provided', async () => {
    const user = userEvent.setup();
    const onSaveMapping = vi.fn().mockResolvedValue({});

    render(
      <CategorySkillForm
        skills={SAMPLE_SKILLS}
        mappings={[{ categoryId: 1, skillId: 10 }]}
        onSaveMapping={onSaveMapping}
      />
    );

    await user.click(screen.getByRole('button', { name: 'Save mapping' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Please select a ticket category.');
    expect(onSaveMapping).not.toHaveBeenCalled();

    // Pre-populates existing mapping when choosing an already mapped category.
    await user.selectOptions(screen.getByLabelText('Ticket category'), '1');
    expect(screen.getByLabelText('Required skill')).toHaveValue('10');
    expect(screen.getByRole('button', { name: 'Update mapping' })).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Required skill'), '20');
    await user.click(screen.getByRole('button', { name: 'Update mapping' }));

    await waitFor(() => {
      expect(onSaveMapping).toHaveBeenCalledWith({ categoryId: 1, skillId: 20 });
    });
    expect(screen.getByText('Mapped "Network" to "HARDWARE".')).toBeInTheDocument();
  });

  it('preserves selections and shows safe error when saving fails', async () => {
    const user = userEvent.setup();
    const onSaveMapping = vi.fn().mockRejectedValue({
      status: 409,
      data: { message: 'Mapping conflict. Please refresh and try again.' },
    });

    render(
      <CategorySkillForm
        skills={SAMPLE_SKILLS}
        mappings={[]}
        onSaveMapping={onSaveMapping}
      />
    );

    await user.selectOptions(screen.getByLabelText('Ticket category'), '2');
    await user.selectOptions(screen.getByLabelText('Required skill'), '20');
    await user.click(screen.getByRole('button', { name: 'Save mapping' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Mapping conflict. Please refresh and try again.');
    expect(screen.getByLabelText('Ticket category')).toHaveValue('2');
    expect(screen.getByLabelText('Required skill')).toHaveValue('20');
    expect(screen.queryByText(/Mapped "Hardware"/)).not.toBeInTheDocument();
  });

  it('disables submit while save is in progress', () => {
    render(
      <CategorySkillForm
        skills={SAMPLE_SKILLS}
        mappings={[]}
        onSaveMapping={vi.fn()}
        isSaving
      />
    );

    expect(screen.getByRole('button', { name: 'Saving mapping…' })).toBeDisabled();
  });
});
