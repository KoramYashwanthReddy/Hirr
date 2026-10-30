/**
 * HirrApp — Company Admin Intelligence API Client (Module 35)
 * Communicates with Recommendation Engine REST APIs (Modules 26, 30, and Unified Intelligence)
 */

function getAuthHeaders() {
    const token = localStorage.getItem('token') || sessionStorage.getItem('token') || '';
    return {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };
}

async function request(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        headers: {
            ...getAuthHeaders(),
            ...(options.headers || {})
        }
    });

    if (response.status === 401) {
        window.location.href = '/login?expired=true';
        throw new Error('Session expired');
    }

    if (!response.ok) {
        let errMessage = `HTTP error ${response.status}: ${response.statusText}`;
        try {
            const errData = await response.json();
            if (errData && (errData.message || errData.error)) {
                errMessage = errData.message || errData.error;
            }
        } catch (_) {}
        throw new Error(errMessage);
    }

    // 204 No Content
    if (response.status === 204) {
        return null;
    }

    return await response.json();
}

export const companyAdminIntelligenceApi = {
    /**
     * Retrieves aggregated hiring intelligence, candidate matches, pipeline metrics, and operational bottlenecks.
     */
    async getHiringIntelligence(companyId = null) {
        const endpoint = companyId
            ? `/api/v1/recommendations/unified/company/${encodeURIComponent(companyId)}/intelligence`
            : `/api/v1/recommendations/unified/company/intelligence`;
        return request(endpoint, { method: 'GET' });
    },

    /**
     * Retrieves candidate recommendations with compatibility scores, match reasons, and filters (Module 30).
     */
    async getCandidateRecommendations(params = {}) {
        const query = new URLSearchParams();
        if (params.jobId) query.append('jobId', params.jobId);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        if (params.sort) query.append('sort', params.sort);
        if (params.minScore) query.append('minScore', params.minScore);
        if (params.skills) query.append('skills', params.skills);
        if (params.experienceLevel) query.append('experienceLevel', params.experienceLevel);

        const qs = query.toString();
        const endpoint = `/api/v1/recommendations/candidates${qs ? `?${qs}` : ''}`;
        return request(endpoint, { method: 'GET' });
    },

    /**
     * Fetches recommendation analytics (impressions, clicks, CTR, attributed applications).
     */
    async getRecommendationAnalytics(companyId) {
        if (!companyId) return null;
        try {
            return await request(`/api/v1/recommendations/analytics/company/${encodeURIComponent(companyId)}`, {
                method: 'GET'
            });
        } catch (err) {
            console.warn('[Intelligence API] Analytics endpoint skipped:', err.message);
            return null;
        }
    },

    /**
     * Fetches requisition context for filter dropdowns.
     */
    async getRequisitionsContext() {
        try {
            return await request('/api/v1/recommendations/candidates/context', { method: 'GET' });
        } catch (e) {
            console.warn('[Intelligence API] Could not load candidate context requisitions:', e.message);
            return { activeJobs: [] };
        }
    },

    /**
     * Bookmarks or shortlists a recommended candidate.
     */
    async saveCandidate(candidateRecommendationId) {
        return request(`/api/v1/recommendations/candidates/${encodeURIComponent(candidateRecommendationId)}/save`, {
            method: 'POST'
        });
    },

    /**
     * Removes bookmark or shortlist.
     */
    async removeSavedCandidate(candidateRecommendationId) {
        return request(`/api/v1/recommendations/candidates/${encodeURIComponent(candidateRecommendationId)}/save`, {
            method: 'DELETE'
        });
    },

    /**
     * Dismisses a candidate recommendation.
     */
    async dismissCandidate(candidateRecommendationId) {
        return request(`/api/v1/recommendations/candidates/${encodeURIComponent(candidateRecommendationId)}/dismiss`, {
            method: 'POST'
        });
    },

    /**
     * Dismisses an actionable hiring recommendation item.
     */
    async dismissHiringAction(actionId) {
        return request(`/api/v1/recommendations/hiring-actions/${encodeURIComponent(actionId)}/dismiss`, {
            method: 'POST'
        });
    }
};
