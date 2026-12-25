export const MAX_NOTE_LENGTH = 1000;
export const MAX_RESOLUTION_LENGTH = 5000;

/**
 * Validates an investigation note against AddNoteRequest (@NotBlank, @Size(max = 1000)).
 */
export function validateInvestigationNote(value) {
  const raw = typeof value === 'string' ? value : '';
  const trimmed = raw.trim();

  if (!trimmed) {
    return 'Investigation note cannot be empty.';
  }

  if (raw.length > MAX_NOTE_LENGTH || trimmed.length > MAX_NOTE_LENGTH) {
    return `Note cannot exceed ${MAX_NOTE_LENGTH} characters.`;
  }

  return '';
}
