import { describe, expect, it } from 'vitest';
import {
  formatFailureReason,
  formatRoutingOutcome,
} from '../routingDiagnosticsHelpers';

describe('routingDiagnosticsHelpers failure reason & outcome mapping', () => {
  it('maps every confirmed AssignmentFailureReason enum value to a readable label and description', () => {
    expect(formatFailureReason('CATEGORY_UNMAPPED')).toMatchObject({
      code: 'CATEGORY_UNMAPPED',
      label: 'Category unmapped',
    });
    expect(formatFailureReason('NO_AGENT_ON_SHIFT')).toMatchObject({
      code: 'NO_AGENT_ON_SHIFT',
      label: 'No agent on shift',
    });
    expect(formatFailureReason('ALL_AGENTS_AT_CAPACITY')).toMatchObject({
      code: 'ALL_AGENTS_AT_CAPACITY',
      label: 'All agents at capacity',
    });
    expect(formatFailureReason('NO_SKILL_MATCH')).toMatchObject({
      code: 'NO_SKILL_MATCH',
      label: 'No skill match',
    });
    expect(formatFailureReason('AGENT_NOT_FOUND')).toMatchObject({
      code: 'AGENT_NOT_FOUND',
      label: 'Selected agent unavailable',
    });
    expect(formatFailureReason('AGENT_DISABLED')).toMatchObject({
      code: 'AGENT_DISABLED',
      label: 'Selected agent disabled',
    });
    expect(formatFailureReason('AGENT_AT_CAPACITY')).toMatchObject({
      code: 'AGENT_AT_CAPACITY',
      label: 'Agent at capacity',
    });
  });

  it('maps every confirmed RoutingOutcome enum value cleanly', () => {
    expect(formatRoutingOutcome('SELECTED').label).toBe('Agent selected');
    expect(formatRoutingOutcome('CATEGORY_UNMAPPED').label).toBe('Category unmapped');
    expect(formatRoutingOutcome('NO_SKILL_MATCH').label).toBe('No skill match');
    expect(formatRoutingOutcome('OFF_SHIFT').label).toBe('Agents off shift');
    expect(formatRoutingOutcome('AT_CAPACITY').label).toBe('Agents at capacity');
  });

  it('returns neutral fallback when empty and sanitizes unknown or technical inputs', () => {
    expect(formatFailureReason(null)).toEqual({
      code: null,
      label: 'Not provided',
      description: 'No failure reason recorded for this ticket.',
    });
    expect(formatFailureReason('   ').label).toBe('Not provided');

    expect(formatFailureReason('CUSTOM_ROUTING_CHECK')).toMatchObject({
      code: 'CUSTOM_ROUTING_CHECK',
      label: 'Custom routing check',
    });

    const sanitized = formatFailureReason(
      'java.lang.NullPointerException\n\tat com.runtimerangers.routing.Service(Line:12)'
    );
    expect(sanitized.label).toBe('Routing reason unavailable');
    expect(sanitized.description).not.toContain('NullPointerException');
  });
});
