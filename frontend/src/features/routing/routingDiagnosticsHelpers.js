import { getApiErrorMessage } from '../../utils/getApiErrorMessage';

const ASSIGNMENT_FAILURE_REASONS = {
  CATEGORY_UNMAPPED: {
    label: 'Category unmapped',
    description: 'No active routing skill is mapped to this ticket category.',
  },
  NO_AGENT_ON_SHIFT: {
    label: 'No agent on shift',
    description: 'No qualified agent was within an active UTC shift window when routing ran.',
  },
  ALL_AGENTS_AT_CAPACITY: {
    label: 'All agents at capacity',
    description: 'All eligible agents were already at their maximum active ticket capacity.',
  },
  NO_SKILL_MATCH: {
    label: 'No skill match',
    description: 'No enabled agent held the required active skill for this category.',
  },
  AGENT_NOT_FOUND: {
    label: 'Selected agent unavailable',
    description: 'The agent selected by routing was not found in the ticket backend.',
  },
  AGENT_DISABLED: {
    label: 'Selected agent disabled',
    description: 'The selected agent account is currently disabled.',
  },
  AGENT_AT_CAPACITY: {
    label: 'Agent at capacity',
    description: 'The selected agent reached maximum active ticket capacity before assignment completed.',
  },
};

const ROUTING_OUTCOMES = {
  SELECTED: {
    label: 'Agent selected',
    description: 'Routing selected an eligible agent for assignment.',
  },
  CATEGORY_UNMAPPED: {
    label: 'Category unmapped',
    description: 'Category is not mapped to an active routing skill.',
  },
  NO_SKILL_MATCH: {
    label: 'No skill match',
    description: 'No agent matched the required skill for this category.',
  },
  OFF_SHIFT: {
    label: 'Agents off shift',
    description: 'Eligible agents were outside active UTC shift windows.',
  },
  AT_CAPACITY: {
    label: 'Agents at capacity',
    description: 'Eligible agents had zero remaining active-ticket capacity.',
  },
};

function sanitizeReasonFallback(rawCode, knownDescription) {
  const safe = getApiErrorMessage(rawCode, 'Routing reason unavailable');
  if (safe !== rawCode.trim()) {
    return {
      code: null,
      label: 'Routing reason unavailable',
      description: safe,
    };
  }

  const trimmed = rawCode.trim();
  const formatted = /^[A-Z0-9_]+$/.test(trimmed)
    ? (() => {
        const sentence = trimmed.toLowerCase().replaceAll('_', ' ');
        return sentence.charAt(0).toUpperCase() + sentence.slice(1);
      })()
    : trimmed;

  return {
    code: trimmed,
    label: formatted,
    description: knownDescription || 'Unrecognized routing reason returned by the server.',
  };
}

export function formatFailureReason(reasonCode) {
  if (typeof reasonCode !== 'string' || !reasonCode.trim()) {
    return {
      code: null,
      label: 'Not provided',
      description: 'No failure reason recorded for this ticket.',
    };
  }

  const normalized = reasonCode.trim().toUpperCase();
  const known = ASSIGNMENT_FAILURE_REASONS[normalized];
  if (known) {
    return {
      code: normalized,
      label: known.label,
      description: known.description,
    };
  }

  return sanitizeReasonFallback(reasonCode);
}

export function formatRoutingOutcome(outcome) {
  if (typeof outcome !== 'string' || !outcome.trim()) {
    return {
      code: null,
      label: 'Not provided',
      description: 'No outcome recorded for this attempt.',
    };
  }

  const normalized = outcome.trim().toUpperCase();
  const known = ROUTING_OUTCOMES[normalized];
  if (known) {
    return {
      code: normalized,
      label: known.label,
      description: known.description,
    };
  }

  return sanitizeReasonFallback(outcome);
}

/**
 * Reflects AdminService#retryRouting backend eligibility:
 * only OPEN and unassigned tickets can be queued for automatic routing retry.
 */
export function getRetryEligibility(ticket) {
  if (!ticket) {
    return { eligible: false, reason: 'Select a ticket to evaluate retry eligibility.' };
  }
  if (ticket.status !== 'OPEN' || ticket.assignedAgentId != null) {
    return {
      eligible: false,
      reason: 'Only OPEN, unassigned tickets are eligible for automatic routing retry.',
    };
  }
  if (ticket.routingRetryPending === true) {
    return {
      eligible: false,
      reason: 'A routing retry is already pending for this ticket.',
    };
  }
  return { eligible: true, reason: null };
}
