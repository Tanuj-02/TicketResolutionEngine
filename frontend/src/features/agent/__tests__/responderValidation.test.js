import { describe, expect, it } from 'vitest';
import {
  MAX_NOTE_LENGTH,
  MAX_RESOLUTION_LENGTH,
  validateInvestigationNote,
  validateResolutionText,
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

describe('validateResolutionText', () => {
  it('rejects blank and whitespace-only resolution details', () => {
    expect(validateResolutionText('')).toBe('Resolution details are required.');
    expect(validateResolutionText('   \t\n ')).toBe(
      'Resolution details are required.'
    );
  });

  it('rejects resolution text exceeding the backend 5000-character limit', () => {
    const overlong = 'b'.repeat(MAX_RESOLUTION_LENGTH + 1);
    expect(validateResolutionText(overlong)).toBe(
      `Resolution exceeds the maximum allowed length (${MAX_RESOLUTION_LENGTH} characters).`
    );
  });

  it('accepts valid resolution details up to 5000 characters', () => {
    expect(validateResolutionText('Rolled back bad deployment and verified health.')).toBe('');
    expect(validateResolutionText('b'.repeat(MAX_RESOLUTION_LENGTH))).toBe('');
  });
});
