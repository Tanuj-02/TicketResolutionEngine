import { apiRequest } from '../../services/apiClient';

export function fetchTickets() {
  return apiRequest('/api/tickets');
}

export function fetchTicketById(ticketId) {
  return apiRequest(`/api/tickets/${ticketId}`);
}

export function fetchTicketCategories() {
  return apiRequest('/api/tickets/categories');
}

export function createTicket(payload) {
  return apiRequest('/api/tickets', {
    method: 'POST',
    body: payload,
  });
}
