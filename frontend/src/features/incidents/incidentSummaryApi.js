import { api } from '../../app/api';

export const incidentSummaryApi = api.injectEndpoints({
    endpoints: (builder) => ({

        incidentSummary: builder.query({

            query: ({
                status,
                severity,
                applicationServiceId,
                assignedResponderId,
                page = 0,
                size = 20
            } = {}) => {

                const params = { page, size };

                if (status) {
                    params.status = status;
                }

                if (severity) {
                    params.severity = severity;
                }

                if (applicationServiceId) {
                    params.applicationServiceId =
                        applicationServiceId;
                }

                if (assignedResponderId) {
                    params.assignedResponderId =
                        assignedResponderId;
                }

                return {
                    url: '/api/incidents/summary',
                    params
                };
            },

            providesTags: (result) => [
                { type: 'Incidents', id: 'SUMMARY' },

                ...(result?.content || []).map(
                    (incident) => ({
                        type: 'Incidents',
                        id: incident.id
                    })
                )
            ]
        })

    }),

    overrideExisting: false
});

export const {
    useIncidentSummaryQuery
} = incidentSummaryApi;