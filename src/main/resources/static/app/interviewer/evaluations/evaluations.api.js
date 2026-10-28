import { apiClient } from '/js/core/api-client.js';

export const evaluationsApi = {
    async getEvaluations(tab = 'all') {
        try {
            const res = await apiClient.request(`/api/interviewer/evaluations?tab=${encodeURIComponent(tab)}`, { method: 'GET' });
            return res;
        } catch (e) {
            console.error('Failed to load evaluations:', e);
            return {
                success: false,
                data: { pending: [], completed: [] },
                error: e.message || 'Failed to fetch evaluations'
            };
        }
    }
};
