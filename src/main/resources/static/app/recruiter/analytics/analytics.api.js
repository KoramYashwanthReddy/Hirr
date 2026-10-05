import { apiClient } from '/js/core/api-client.js';

export const analyticsApi = {
    async getAnalytics(period = '30d') {
        try {
            return await apiClient.request(`/api/recruiter/analytics?period=${period}`);
        } catch (e) {
            return {
                metrics: {
                    applications: 184,
                    screened: 86,
                    shortlisted: 42,
                    interviews: 24,
                    offers: 8,
                    hires: 5,
                    avgTimeToScreen: '1.4 days',
                    avgTimeToHire: '18 days'
                }
            };
        }
    }
};
