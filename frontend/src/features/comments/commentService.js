import { apiRequest } from '../../services/apiClient';

export const MAX_COMMENT_LENGTH = 2000;

export function fetchTicketComments(ticketId, page = 0, size = 20) {
  return apiRequest(`/api/tickets/${ticketId}/comments?page=${page}&size=${size}`);
}

export function createTicketComment(ticketId, content) {
  return apiRequest(`/api/tickets/${ticketId}/comments`, {
    method: 'POST',
    body: { content },
  });
}

export function replyToTicketComment(ticketId, commentId, content) {
  return apiRequest(`/api/tickets/${ticketId}/comments/${commentId}/replies`, {
    method: 'POST',
    body: { content },
  });
}

export function updateTicketComment(ticketId, commentId, content) {
  return apiRequest(`/api/tickets/${ticketId}/comments/${commentId}`, {
    method: 'PUT',
    body: { content },
  });
}

export function deleteTicketComment(ticketId, commentId) {
  return apiRequest(`/api/tickets/${ticketId}/comments/${commentId}`, {
    method: 'DELETE',
  });
}
