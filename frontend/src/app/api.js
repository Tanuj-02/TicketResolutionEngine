import { createApi } from '@reduxjs/toolkit/query/react';
import axios from './axiosInstance';
import { getApiErrorMessage } from '../utils/getApiErrorMessage';
export const api = createApi({
  reducerPath: 'api',
  baseQuery: async ({
    url,
    method = 'GET',
    data,
    params
  }) => {
    try {
      const response = await axios({
        url,
        method,
        data,
        params
      });
      return {
        data: response.data
      };
    } catch (error) {
      if (!error.response) {
        return {
          error: {
            status: error.code === 'ECONNABORTED' ? 'TIMEOUT_ERROR' : 'FETCH_ERROR',
            code: error.code,
            isNetworkError: true,
            message: 'Unable to connect to the server. Please try again.'
          }
        };
      }
      return {
        error: {
          status: error.response.status,
          data: error.response.data,
          message: getApiErrorMessage(error)
        }
      };
    }
  },
  tagTypes: ['Tickets', 'Categories', 'Users', 'Incidents', 'Sla', 'Routing'],
  endpoints: builder => ({
    users: builder.query({
      query: ({ search = '', role, enabled, page = 0 }) => ({
        url: '/api/admin/users', params: { search, role, enabled, page, size: 10 }
      }),
      providesTags: ['Users'],
    }),
    changeCategory: builder.mutation({
      query: ({ id, categoryId }) => ({ url: `/api/tickets/${id}/category`, method: 'PATCH', data: { categoryId } }),
      invalidatesTags: ['Tickets'],
    }),
    tickets: builder.query({
      query: ({
        role,
        page = 0
      }) => ({
        url: role === 'ADMIN' ? '/api/tickets' : role === 'AGENT' ? '/api/agents/tickets' : '/api/tickets/my',
        params: role === 'AGENT' ? undefined : {
          page,
          size: 10,
          sort: 'createdAt,desc'
        }
      }),
      providesTags: ['Tickets']
    }),
    ticket: builder.query({
      query: id => ({
        url: `/api/tickets/${id}`
      }),
      providesTags: ['Tickets']
    }),
    categories: builder.query({
      query: () => ({
        url: '/api/categories'
      }),
      providesTags: ['Categories']
    }),
    createTicket: builder.mutation({
      query: data => ({
        url: '/api/tickets',
        method: 'POST',
        data
      }),
      invalidatesTags: ['Tickets']
    }),
    editTicket: builder.mutation({
      query: ({
        id,
        ...data
      }) => ({
        url: `/api/tickets/${id}`,
        method: 'PUT',
        data
      }),
      invalidatesTags: ['Tickets']
    }),
    deleteTicket: builder.mutation({
      query: id => ({
        url: `/api/tickets/${id}`,
        method: 'DELETE'
      }),
      invalidatesTags: ['Tickets']
    }),
    suggestion: builder.query({
      query: ({
        id,
        categoryId
      }) => ({
        url: `/api/tickets/${id}/suggestion`,
        method: 'QUERY',
        data: {
          categoryId
        }
      }),
      providesTags: ['Tickets']
    }),
    assignTicket: builder.mutation({
      query: data => ({
        url: '/api/admin/tickets/assign',
        method: 'PUT',
        data
      }),
      invalidatesTags: ['Tickets']
    }),
    updateStatus: builder.mutation({
      query: ({
        id,
        status
      }) => ({
        url: `/api/agents/tickets/${id}/status`,
        method: 'PATCH',
        data: {
          status
        }
      }),
      invalidatesTags: (_result, _error, { id }) => ['Tickets', { type: 'Sla', id }, { type: 'Sla', id: 'AGENT_QUEUE' }]
    }),
    resolveTicket: builder.mutation({
      query: ({
        id,
        resolution
      }) => ({
        url: `/api/agents/tickets/${id}/resolution`,
        method: 'PUT',
        data: {
          resolution
        }
      }),
      invalidatesTags: (_result, _error, { id }) => ['Tickets', { type: 'Sla', id }, { type: 'Sla', id: 'AGENT_QUEUE' }]
    }),
    updateRole: builder.mutation({
      query: ({
        id,
        role
      }) => ({
        url: `/api/admin/users/${id}/role`,
        method: 'PATCH',
        data: {
          role
        }
      }),
      invalidatesTags: ['Users', 'Tickets'],
    }),
    createCategory: builder.mutation({
      query: data => ({
        url: '/api/categories',
        method: 'POST',
        data
      }),
      invalidatesTags: ['Categories']
    }),
    solvedTickets: builder.query({
      query: ({
        categoryId,
        page = 0
      }) => ({
        url: '/api/tickets/solved',
        method: 'QUERY',
        data: {
          categoryId
        },
        params: {
          page,
          size: 10
        }
      }),
      providesTags: ['Tickets']
    }),
    // Responder: get assigned incidents with pagination
    assignedIncidents: builder.query({
      query: ({ page = 0, size = 10 } = {}) => ({
        url: '/api/incidents/assigned-to-me',
        params: { page, size }
      }),
      providesTags: result => [
        { type: 'Incidents', id: 'LIST' },
        ...(result?.content || []).map(incident => ({
          type: 'Incidents',
          id: incident.id
        }))
      ]
    }),

    // Responder: acknowledge an incident
    acknowledgeIncident: builder.mutation({
      query: incidentId => ({
        url: `/api/incidents/${incidentId}/acknowledge`,
        method: 'POST'
      }),
      invalidatesTags: ['Incidents']
    }),

    // Responder: start investigation
    startInvestigation: builder.mutation({
      query: incidentId => ({
        url: `/api/incidents/${incidentId}/investigate`,
        method: 'POST'
      }),
      invalidatesTags: ['Incidents']
    }),

    // Responder: add investigation note
    addInvestigationNote: builder.mutation({
      query: ({ incidentId, note }) => ({
        url: `/api/incidents/${incidentId}/notes`,
        method: 'POST',
        data: { note }
      }),
      invalidatesTags: ['Incidents']
    }),

    // Responder: resolve an incident
    resolveIncident: builder.mutation({
      query: ({ incidentId, resolution }) => ({
        url: `/api/incidents/${incidentId}/resolve`,
        method: 'POST',
        data: { resolution }
      }),
      invalidatesTags: ['Incidents']
    }),

    // Agent ticket SLA details (served by sla-service on port 8083)
    ticketSla: builder.query({
      query: ticketId => ({
        url: `/api/sla/tickets/${ticketId}`
      }),
      providesTags: (_result, _error, ticketId) => [{ type: 'Sla', id: ticketId }]
    }),

    // Authenticated agent's bulk SLA queue (served by sla-service on port 8083)
    agentSlaQueue: builder.query({
      query: () => ({
        url: '/api/sla/agents/me/tickets'
      }),
      providesTags: [{ type: 'Sla', id: 'AGENT_QUEUE' }]
    }),

    // Admin SLA escalation queue (served by sla-service on port 8083)
    slaEscalations: builder.query({
      query: ({ page = 0, size = 10, priority, status } = {}) => ({
        url: '/api/sla/escalations',
        params: {
          page,
          size,
          ...(priority ? { priority } : {}),
          ...(status ? { status } : {})
        }
      }),
      providesTags: [{ type: 'Sla', id: 'ESCALATIONS' }]
    }),

    // Routing configuration endpoints (served by routing-service on port 8082)
    routingSkills: builder.query({
      query: (active) => ({
        url: '/api/routing/skills',
        params: active === undefined ? undefined : { active }
      }),
      providesTags: [{ type: 'Routing', id: 'SKILLS' }]
    }),

    createRoutingSkill: builder.mutation({
      query: (data) => ({
        url: '/api/routing/skills',
        method: 'POST',
        data
      }),
      invalidatesTags: [{ type: 'Routing', id: 'SKILLS' }]
    }),

    updateRoutingSkill: builder.mutation({
      query: ({ skillId, ...data }) => ({
        url: `/api/routing/skills/${skillId}`,
        method: 'PUT',
        data
      }),
      invalidatesTags: [
        { type: 'Routing', id: 'SKILLS' },
        { type: 'Routing', id: 'CATEGORY_MAPPINGS' }
      ]
    }),

    categorySkillMappings: builder.query({
      query: () => ({
        url: '/api/routing/categories'
      }),
      providesTags: [{ type: 'Routing', id: 'CATEGORY_MAPPINGS' }]
    }),

    saveCategorySkill: builder.mutation({
      query: ({ categoryId, skillId }) => ({
        url: `/api/routing/categories/${categoryId}/skill`,
        method: 'PUT',
        data: { skillId }
      }),
      invalidatesTags: [{ type: 'Routing', id: 'CATEGORY_MAPPINGS' }]
    }),

    agentRoutingConfiguration: builder.query({
      query: (agentId) => ({
        url: `/api/routing/agents/${agentId}/configuration`
      }),
      providesTags: (_result, _error, agentId) => [{ type: 'Routing', id: `AGENT_${agentId}` }]
    }),

    saveAgentSkills: builder.mutation({
      query: ({ agentId, skillIds }) => ({
        url: `/api/routing/agents/${agentId}/skills`,
        method: 'PUT',
        data: { skillIds }
      }),
      invalidatesTags: (_result, _error, { agentId }) => [{ type: 'Routing', id: `AGENT_${agentId}` }]
    }),

    saveAgentShifts: builder.mutation({
      query: ({ agentId, shifts }) => ({
        url: `/api/routing/agents/${agentId}/shift`,
        method: 'PUT',
        data: { shifts }
      }),
      invalidatesTags: (_result, _error, { agentId }) => [{ type: 'Routing', id: `AGENT_${agentId}` }]
    }),

    saveAgentCapacity: builder.mutation({
      query: ({ agentId, maxActive }) => ({
        url: `/api/routing/agents/${agentId}/capacity`,
        method: 'PUT',
        data: { maxActive }
      }),
      invalidatesTags: (_result, _error, { agentId }) => [{ type: 'Routing', id: `AGENT_${agentId}` }]
    }),

    saveAgentRoutingConfiguration: builder.mutation({
      query: ({ agentId, ...data }) => ({
        url: `/api/routing/agents/${agentId}/configuration`,
        method: 'PUT',
        data
      }),
      invalidatesTags: (_result, _error, { agentId }) => [{ type: 'Routing', id: `AGENT_${agentId}` }]
    }),

    ticketRoutingAttempts: builder.query({
      query: ({ ticketId, page = 0, size = 10 }) => ({
        url: `/api/routing/admin/tickets/${ticketId}/attempts`,
        params: { page, size }
      }),
      providesTags: (_result, _error, { ticketId }) => [
        { type: 'Routing', id: `ATTEMPTS_${ticketId}` }
      ]
    }),

    retryTicketRouting: builder.mutation({
      query: (ticketId) => ({
        url: `/api/admin/tickets/${ticketId}/routing-retry`,
        method: 'POST'
      }),
      invalidatesTags: (_result, _error, ticketId) => [
        'Tickets',
        { type: 'Routing', id: `ATTEMPTS_${ticketId}` }
      ]
    })
  })
});
export const {
  useUsersQuery,
  useChangeCategoryMutation,
  useTicketsQuery,
  useTicketQuery,
  useCategoriesQuery,
  useCreateTicketMutation,
  useEditTicketMutation,
  useDeleteTicketMutation,
  useSuggestionQuery,
  useAssignTicketMutation,
  useUpdateStatusMutation,
  useResolveTicketMutation,
  useUpdateRoleMutation,
  useCreateCategoryMutation,
  useSolvedTicketsQuery,
  useAssignedIncidentsQuery,
  useAcknowledgeIncidentMutation,
  useStartInvestigationMutation,
  useAddInvestigationNoteMutation,
  useResolveIncidentMutation,
  useTicketSlaQuery,
  useAgentSlaQueueQuery,
  useSlaEscalationsQuery,
  useRoutingSkillsQuery,
  useCreateRoutingSkillMutation,
  useUpdateRoutingSkillMutation,
  useCategorySkillMappingsQuery,
  useSaveCategorySkillMutation,
  useAgentRoutingConfigurationQuery,
  useSaveAgentSkillsMutation,
  useSaveAgentShiftsMutation,
  useSaveAgentCapacityMutation,
  useSaveAgentRoutingConfigurationMutation,
  useTicketRoutingAttemptsQuery,
  useRetryTicketRoutingMutation
} = api;
export function errorMessage(error) {
  return getApiErrorMessage(error);
}
