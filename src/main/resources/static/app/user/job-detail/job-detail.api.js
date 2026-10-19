import { storage } from '/js/core/storage.js';

export const jobDetailApi = {
    async getJobDetail(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/user/jobs/${jobId}`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            return await response.json();
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job detail:', err);
            return null;
        }
    },

    async getJobCompatibility(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/v1/recommendations/match/jobs/${jobId}`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job compatibility:', err);
            return null;
        }
    }
};
