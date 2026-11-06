import { apiClient } from '../../../js/core/api-client.js';

/**
 * Recruiter Candidate Discovery & Recommendation Engine API Client (Module 17).
 * Connects directly to backend /api/v1/recommendations/candidates endpoints with zero fake data.
 */
export const candidatesApi = {
    /**
     * Resolves the recruiter's active company metadata and selectable active job requisitions.
     */
    async getDiscoveryContext() {
        try {
            const res = await apiClient.request('/api/v1/recommendations/candidates/context');
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error('Failed to load candidate discovery context:', e);
            throw e;
        }
    },

    /**
     * Discovers personalized candidate recommendations matching job requirements and discovery filters.
     * Supports Module 20 canonical skill filtering, matching modes, education levels, and explainable scoring.
     * @param {Object} params - Query and filter criteria
     */
    async discoverCandidates(params = {}) {
        try {
            const cleanParams = {};
            for (const [key, value] of Object.entries(params)) {
                if (value !== undefined && value !== null && value !== '') {
                    if (Array.isArray(value)) {
                        if (value.length > 0) {
                            cleanParams[key] = value.join(',');
                        }
                    } else {
                        cleanParams[key] = value;
                    }
                }
            }
            const query = new URLSearchParams(cleanParams).toString();
            const url = `/api/v1/recommendations/candidates${query ? '?' + query : ''}`;
            const res = await apiClient.request(url);
            if (res && res.data) {
                return res.data;
            }
            return res;
        } catch (e) {
            console.error('Failed to discover candidates:', e);
            throw e;
        }
    },

    /**
     * Searches canonical skills via taxonomy reference data (Module 10 / Module 20).
     * @param {string} query - Skill name or prefix
     * @param {number} limit - Maximum number of suggestions (default 10)
     */
    async searchCanonicalSkills(query, limit = 10) {
        try {
            if (!query || !query.trim()) return [];
            const encoded = encodeURIComponent(query.trim());
            const res = await apiClient.request(`/api/v1/reference-data/skills/search?q=${encoded}&limit=${limit}`);
            if (res && res.data) return res.data;
            return res || [];
        } catch (e) {
            console.error('Failed to search canonical skills:', e);
            return [];
        }
    },

    /**
     * Retrieves ranked, compatible candidate talent pool for a specific requisition.
     */
    async getRecommendedCandidatesForJob(jobId, params = {}) {
        try {
            const cleanParams = {};
            for (const [key, value] of Object.entries(params)) {
                if (value !== undefined && value !== null && value !== '') {
                    cleanParams[key] = value;
                }
            }
            const query = new URLSearchParams(cleanParams).toString();
            const url = `/api/v1/jobs/${jobId}/recommended-candidates${query ? '?' + query : ''}`;
            const res = await apiClient.request(url);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error(`Failed to get recommended candidates for job #${jobId}:`, e);
            throw e;
        }
    },

    /**
     * Retrieves an in-depth compatibility and profile breakdown for a specific candidate.
     */
    async getCandidateDetail(candidateId, jobId = null) {
        try {
            const query = jobId ? `?jobId=${jobId}` : '';
            const res = await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}${query}`);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error(`Failed to get candidate #${candidateId} detail:`, e);
            throw e;
        }
    },

    /**
     * Dismisses a candidate recommendation from future discovery feeds.
     */
    async dismissCandidate(candidateId, body = {}) {
        try {
            return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(body)
            });
        } catch (e) {
            console.error(`Failed to dismiss candidate #${candidateId}:`, e);
            throw e;
        }
    },

    /**
     * Reverts a prior candidate recommendation dismissal.
     */
    async undoDismissCandidate(candidateId) {
        try {
            return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
                method: 'DELETE'
            });
        } catch (e) {
            console.error(`Failed to undo dismissal for candidate #${candidateId}:`, e);
            throw e;
        }
    },

    /**
     * Retrieves dynamic talent pool archetypes with live candidate counts (Module 18).
     */
    async getTalentPools() {
        try {
            const res = await apiClient.request('/api/v1/recommendations/talent-pools');
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error('Failed to load talent pools:', e);
            throw e;
        }
    },

    /**
     * Retrieves specific talent pool detail and criteria metadata (Module 18).
     */
    async getTalentPoolDetail(poolId) {
        try {
            const res = await apiClient.request(`/api/v1/recommendations/talent-pools/${poolId}`);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error(`Failed to load talent pool #${poolId}:`, e);
            throw e;
        }
    },

    /**
     * Saves or bookmarks a candidate recommendation for future review and shortlisting.
     */
    async saveCandidate(candidateId, jobId = null) {
        try {
            const query = jobId ? `?jobId=${jobId}` : '';
            return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save${query}`, {
                method: 'POST'
            });
        } catch (e) {
            console.error(`Failed to save candidate #${candidateId}:`, e);
            throw e;
        }
    },

    /**
     * Removes a candidate recommendation from the recruiter's saved collection.
     */
    async unsaveCandidate(candidateId) {
        try {
            return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save`, {
                method: 'DELETE'
            });
        } catch (e) {
            console.error(`Failed to unsave candidate #${candidateId}:`, e);
            throw e;
        }
    },

    /**
     * Retrieves the paginated list of saved/shortlisted candidates for the recruiter.
     */
    async getSavedCandidates(params = {}) {
        try {
            const cleanParams = {};
            for (const [key, value] of Object.entries(params)) {
                if (value !== undefined && value !== null && value !== '') {
                    cleanParams[key] = value;
                }
            }
            const query = new URLSearchParams(cleanParams).toString();
            const url = `/api/v1/recommendations/candidates/saved${query ? '?' + query : ''}`;
            const res = await apiClient.request(url);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error('Failed to load saved candidates:', e);
            throw e;
        }
    },

    /**
     * Records explicit recruiter feedback on recommendation quality (Module 10).
     */
    async recordFeedback(candidateId, feedbackType, reason = '', jobId = null) {
        try {
            return await apiClient.request('/api/v1/recommendations/feedback', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    category: 'CANDIDATES',
                    targetId: Number(candidateId),
                    feedbackType: feedbackType,
                    reason: reason || undefined,
                    metadata: jobId ? { jobId: Number(jobId) } : {}
                })
            });
        } catch (e) {
            console.error(`Failed to record feedback on candidate #${candidateId}:`, e);
            throw e;
        }
    },

    /**
     * Discovers candidates within a specific or dynamic talent pool (Module 18).
     */
    async discoverTalentPoolCandidates(params = {}) {
        try {
            const cleanParams = {};
            for (const [key, value] of Object.entries(params)) {
                if (value !== undefined && value !== null && value !== '') {
                    cleanParams[key] = value;
                }
            }
            const query = new URLSearchParams(cleanParams).toString();
            const url = `/api/v1/recommendations/talent-pools/candidates${query ? '?' + query : ''}`;
            const res = await apiClient.request(url);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error('Failed to discover talent pool candidates:', e);
            throw e;
        }
    }
};
