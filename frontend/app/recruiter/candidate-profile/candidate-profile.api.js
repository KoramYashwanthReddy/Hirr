import { apiClient } from '/js/core/api-client.js';

export const candidateProfileApi = {
    async getCandidateProfile(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/candidates/${id}`);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            try {
                const alt = await apiClient.request(`/api/v1/candidates/${id}/profile`);
                if (alt && alt.data) return alt.data;
                return alt;
            } catch (err2) {
                console.error(`Failed to load candidate #${id}:`, e);
                throw e;
            }
        }
    },

    /**
     * Retrieves professionals similar to this candidate (Module 18).
     */
    async getSimilarCandidates(id, page = 0, size = 5) {
        try {
            const res = await apiClient.request(`/api/v1/recommendations/candidates/${id}/similar?page=${page}&size=${size}`);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error(`Failed to load similar candidates for #${id}:`, e);
            return { content: [] };
        }
    }
};
