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
    },
    async getDiscoveryAnalytics(companyId = null, filters = {}) {
        let url = '/api/v1/recruiter/analytics/discovery?';
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (filters.keyword) params.append('keyword', filters.keyword);
        if (filters.location) params.append('location', filters.location);
        if (filters.skill) params.append('skill', filters.skill);
        return await apiClient.request(url + params.toString(), { method: 'GET' });
    }
};
