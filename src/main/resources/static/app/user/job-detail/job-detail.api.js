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
    }
};
