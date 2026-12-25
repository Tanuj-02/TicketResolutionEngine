import { describe, expect, it } from 'vitest';
import {
  MAX_NOTE_LENGTH,
  validateInvestigationNote,
} from '../responderValidation';

describe('validateInvestigationNote', () => {
  it('rejects blank and whitespace-only investigation notes', () => {
    expect(validateInvestigationNote('')).toBe('Investigation note cannot be empty.');
    expect(validateInvestigationNote('    \n\t  ')).toBe(
      'Investigation note cannot be empty.'
    );
  });

  it('rejects notes exceeding the backend 1000-character limit', () => {
    const overlong = 'a'.repeat(MAX_NOTE_LENGTH + 1);
    expect(validateInvestigationNote(overlong)).toBe(
      `Note cannot exceed ${MAX_NOTE_LENGTH} characters.`
    );
  });

  it('accepts valid notes up to 1000 characters', () => {
    expect(validateInvestigationNote('Checked load balancer health checks.')).toBe('');
    expect(validateInvestigationNote('a'.repeat(MAX_NOTE_LENGTH))).toBe('');
  });
});
