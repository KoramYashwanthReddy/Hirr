/**
 * HirrApp Resume Intelligence Module 19 — Candidate Resume Intelligence API Client
 * Manages communication with /api/v1/candidates/me/resume-intelligence endpoints.
 */

const BASE_INTELLIGENCE_URL = '/api/v1/candidates/me/resume-intelligence';
const BASE_RESUMES_URL = '/api/v1/candidates/me/resumes';

function getAuthHeaders(isMultipart = false) {
    let token = null;
    try {
        if (typeof localStorage !== 'undefined') {
            token = localStorage.getItem('token') || localStorage.getItem('auth_token');
        } else if (typeof sessionStorage !== 'undefined') {
            token = sessionStorage.getItem('token');
        }
    } catch (_) {}

    const headers = {
        'Accept': 'application/json'
    };
    if (!isMultipart) {
        headers['Content-Type'] = 'application/json';
    }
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

export const ResumeIntelligenceApi = {
    /**
     * Retrieve candidate's unified Resume Intelligence dashboard metrics and list of resumes
     */
    async getDashboard() {
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/dashboard`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve aggregated intelligence detail for a selected resume document
     */
    async getResumeDetail(documentId) {
        if (!documentId) throw new Error('Document ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/resumes/${documentId}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Trigger retry for a failed resume processing job
     */
    async retryProcessing(documentId) {
        if (!documentId) throw new Error('Document ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/resumes/${documentId}/retry`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Create or retrieve extraction staging record for candidate review
     */
    async createOrGetStaging(documentId) {
        if (!documentId) throw new Error('Document ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/resumes/${documentId}/stages/create`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Save draft corrections to staged extraction
     */
    async saveDraft(stagingId, payload) {
        if (!stagingId) throw new Error('Staging ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/staging/${stagingId}/draft`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Submit staged review corrections for final validation
     */
    async submitReview(stagingId, payload) {
        if (!stagingId) throw new Error('Staging ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/staging/${stagingId}/submit`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Approve review and atomically enrich candidate profile
     */
    async approveReview(stagingId, payload = {}) {
        if (!stagingId) throw new Error('Staging ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/staging/${stagingId}/approve`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Upload new resume document using existing multipart API
     */
    async uploadResume(formData) {
        const res = await fetch(BASE_RESUMES_URL, {
            method: 'POST',
            headers: getAuthHeaders(true),
            body: formData
        });
        return handleResponse(res);
    },

    /**
     * Module 21: Retrieve all versions of a resume document
     */
    async getResumeVersions(documentId) {
        if (!documentId) throw new Error('Document ID is required');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/resumes/${documentId}/versions`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Module 21: Compare two resume versions deterministically
     */
    async compareResumeVersions(documentId, baselineVersion, comparisonVersion) {
        if (!documentId) throw new Error('Document ID is required');
        if (baselineVersion == null || comparisonVersion == null) {
            throw new Error('Baseline and comparison versions are required');
        }
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/resumes/${documentId}/compare`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                documentId: Number(documentId),
                baselineVersionNumber: Number(baselineVersion),
                comparisonVersionNumber: Number(comparisonVersion)
            })
        });
        return handleResponse(res);
    },

    /**
     * Module 22: Retrieve active jobs eligible for resume alignment evaluation
     */
    async getEligibleJobs(query = '', limit = 20) {
        const params = new URLSearchParams();
        if (query) params.append('query', query);
        if (limit) params.append('limit', limit);
        const url = `${BASE_INTELLIGENCE_URL}/jobs/eligible${params.toString() ? '?' + params.toString() : ''}`;
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Module 22: Analyze resume or profile against a specific job's requirements
     */
    async analyzeJobAlignment(jobId, documentId = null) {
        if (!jobId) throw new Error('Job ID is required for alignment analysis');
        const res = await fetch(`${BASE_INTELLIGENCE_URL}/jobs/${jobId}/alignment`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                jobId: Number(jobId),
                documentId: documentId ? Number(documentId) : null
            })
        });
        return handleResponse(res);
    }
};

