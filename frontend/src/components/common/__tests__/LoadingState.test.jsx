import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import LoadingState from '../LoadingState';

describe('LoadingState', () => {
  it('renders the provided loading message with status semantics', () => {
    render(<LoadingState message="Loading assigned incidents..." />);
    expect(screen.getByRole('status')).toHaveTextContent('Loading assigned incidents...');
  });

  it('supports compact inline loading mode without skeleton cards', () => {
    const { container } = render(<LoadingState message="Refreshing..." compact />);
    expect(screen.getByRole('status')).toHaveTextContent('Refreshing...');
    expect(container.querySelector('.animate-pulse')).toBeNull();
  });
});
