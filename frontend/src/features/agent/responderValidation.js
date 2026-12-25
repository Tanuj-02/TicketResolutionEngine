export const MAX_NOTE_LENGTH = 1000;
export const MAX_RESOLUTION_LENGTH = 5000;

function validateRequiredText(value, { maxLength, emptyMessage, maxLengthMessage }) {
  const raw = typeof value === 'string' ? value : '';
  const trimmed = raw.trim();

  if (!trimmed) {
    return emptyMessage;
  }

  if (raw.length > maxLength || trimmed.length > maxLength) {
    return maxLengthMessage;
  }

  return '';
}

/**
 * Validates an investigation note against AddNoteRequest (@NotBlank, @Size(max = 1000)).
 */
export function validateInvestigationNote(value) {
  return validateRequiredText(value, {
    maxLength: MAX_NOTE_LENGTH,
    emptyMessage: 'Investigation note cannot be empty.',
    maxLengthMessage: `Note cannot exceed ${MAX_NOTE_LENGTH} characters.`,
  });
}

/**
 * Validates resolution text against ResolveIncidentRequest (@NotBlank, @Size(max = 5000)).
 */
export function validateResolutionText(value) {
  return validateRequiredText(value, {
    maxLength: MAX_RESOLUTION_LENGTH,
    emptyMessage: 'Resolution details are required.',
    maxLengthMessage: `Resolution exceeds the maximum allowed length (${MAX_RESOLUTION_LENGTH} characters).`,
  });
}
