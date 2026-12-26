import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import EmptyState from '../EmptyState';
import RetryState from '../RetryState';

describe('EmptyState and RetryState', () => {
  it('renders EmptyState with default empty message and icon', () => {
    render(<EmptyState />);
    expect(screen.getByText('No incidents assigned to you.')).toBeInTheDocument();
    expect(screen.getByText('Incidents assigned to you will appear here.')).toBeInTheDocument();
  });

  it('renders RetryState with extracted error message and calls onRetry on click', async () => {
    const user = userEvent.setup();
    const onRetry = vi.fn();

    render(
      <RetryState
        error={{ status: 503, data: { message: 'Incident service temporarily unavailable' } }}
        onRetry={onRetry}
      />
    );

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Incident service temporarily unavailable'
    );
    await user.click(screen.getByRole('button', { name: /retry/i }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});
