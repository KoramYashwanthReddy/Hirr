/**
 * HirrApp Resume Intelligence Module 18 — Explainable Match Scoring API Client
 * Manages communication with /api/v1/recommendations/match/jobs endpoints.
 */

const BASE_MATCH_URL = '/api/v1/recommendations/match/jobs';

function getAuthHeaders() {
    let token = null;
    try {
        if (typeof localStorage !== 'undefined') {
            token = localStorage.getItem('token') || localStorage.getItem('auth_token');
        } else if (typeof sessionStorage !== 'undefined') {
            token = sessionStorage.getItem('token');
        }
    } catch (_) {}
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

async function handleResponse(response) {
    if (!response.ok) {
        let errorMsg = `HTTP Error ${response.status}: ${response.statusText}`;
        try {
            const errData = await response.json();
            if (errData && errData.message) {
                errorMsg = errData.message;
            }
        } catch (_) {}
        throw new Error(errorMsg);
    }
    const json = await response.json();
    return json.data !== undefined ? json.data : json;
}

export const MatchExplanationApi = {
    /**
     * Fetch deterministic explainable match scoring breakdown for a target job
     */
    async getExplainableMatch(jobId) {
        const res = await fetch(`${BASE_MATCH_URL}/${jobId}/explanation`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Force deterministic recalculation of match score and explanations
     */
    async recomputeMatch(jobId) {
        const res = await fetch(`${BASE_MATCH_URL}/${jobId}/recompute`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve job posting details for context header
     */
    async getJobDetail(jobId) {
        const res = await fetch(`/api/jobs/${jobId}/details`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (res.ok) {
            return handleResponse(res);
        }
        // Fallback to /api/jobs/${jobId}
        const fallbackRes = await fetch(`/api/jobs/${jobId}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(fallbackRes);
    }
};

export default MatchExplanationApi;

