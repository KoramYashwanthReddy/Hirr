import { apiClient } from '/js/core/api-client.js';

export const candidateProfileApi = {
    async getCandidateProfile(id) {
        try {
            const res = await apiClient.request(`/api/interviewer/candidates/${id}`, { method: 'GET' });
            return res;
        } catch (e) {
            console.error(`Failed to fetch candidate profile #${id}:`, e);
            return {
                success: false,
                data: null,
                error: e.message || 'Failed to load candidate profile'
            };
        }
    }
};
