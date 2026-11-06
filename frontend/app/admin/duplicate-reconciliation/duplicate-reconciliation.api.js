/**
 * Resume Duplicate Detection & Candidate Record Reconciliation API Client (Module 23)
 * Provides authenticated REST calls for admin/recruiter duplicate review and candidate pre-upload duplicate checks.
 */

function getAuthHeaders() {
    const token = (typeof localStorage !== 'undefined' ? (
        localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('jwt')
    ) : '') || '';

    const headers = {
        'Accept': 'application/json',
        'Content-Type': 'application/json'
    };

    if (token) {
        headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }

    return headers;
}

async function handleResponse(res) {
    if (res.status === 401) {
        if (typeof window !== 'undefined' && window.location) {
            window.location.replace('/auth/login/');
        }
        throw new Error('Unauthorized session. Please log in again.');
    }
    if (res.status === 403) {
        throw new Error('Access denied. Administrator or Recruiter privileges required.');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        const errorMsg = data.message || data.error || (data.errors ? JSON.stringify(data.errors) : `HTTP ${res.status}`);
        const err = new Error(errorMsg);
        err.status = res.status;
        err.response = data;
        throw err;
    }
    return data.data !== undefined ? data.data : data;
}

export const DuplicateReconciliationApi = {
    /**
     * List duplicate detection cases for admin/recruiter review.
     */
    async listCases(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.status) queryParams.append('status', params.status);
        if (params.category) queryParams.append('category', params.category);
        if (params.search && params.search.trim()) queryParams.append('search', params.search.trim());
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);

        const url = `/api/v1/admin/duplicate-cases${queryParams.toString() ? '?' + queryParams.toString() : ''}`;
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve detailed duplicate case by ID, including side-by-side comparison data.
     */
    async getCaseDetail(caseId) {
        const res = await fetch(`/api/v1/admin/duplicate-cases/${encodeURIComponent(caseId)}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Submit an authorized review action (CONFIRM_DUPLICATE, RESOLVED_NOT_DUPLICATE, DEFERRED, etc.)
     */
    async reviewCase(caseId, payload) {
        const res = await fetch(`/api/v1/admin/duplicate-cases/${encodeURIComponent(caseId)}/review`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Execute transactional, safe, non-destructive candidate reconciliation.
     */
    async reconcileCandidates(caseId, payload) {
        const res = await fetch(`/api/v1/admin/duplicate-cases/${encodeURIComponent(caseId)}/reconcile`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Retrieve immutable audit history for a duplicate case.
     */
    async getCaseAudit(caseId) {
        const res = await fetch(`/api/v1/admin/duplicate-cases/${encodeURIComponent(caseId)}/audit`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Candidate self-service pre-upload duplicate check (privacy-safe, non-enumerating).
     */
    async preUploadCheck(payload = {}) {
        const res = await fetch('/api/v1/candidates/me/resumes/duplicate-check', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Candidate check on existing document for duplicate evaluation.
     */
    async checkDocumentDuplicate(documentId) {
        const res = await fetch(`/api/v1/candidates/me/resumes/${encodeURIComponent(documentId)}/duplicate-check`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    }
};

// Expose on global window object for standard script tags
if (typeof window !== 'undefined') {
    window.DuplicateReconciliationApi = DuplicateReconciliationApi;
    window.duplicateReconciliationApi = DuplicateReconciliationApi;
}

