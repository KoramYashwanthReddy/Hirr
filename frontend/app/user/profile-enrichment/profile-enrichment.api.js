/**
 * HirrApp Resume Intelligence Module 16 — Profile Auto-Enrichment API Client
 * Manages communication with /api/v1/candidate-profile/enrichment endpoints.
 */

const BASE_ENRICHMENT_URL = '/api/v1/candidate-profile/enrichment';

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

export const ProfileEnrichmentApi = {
    /**
     * Trigger auto-enrichment from an approved review staging ID
     */
    async triggerEnrichment(stagingId) {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/trigger`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ stagingId: Number(stagingId) })
        });
        return handleResponse(res);
    },

    /**
     * Fetch the most recent profile enrichment operation
     */
    async getLatestEnrichment() {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/latest`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch an enrichment operation by ID
     */
    async getEnrichmentById(enrichmentId) {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/${enrichmentId}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * List all enrichment operations for the current candidate
     */
    async listEnrichmentHistory() {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/history`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch field-level changes for an enrichment operation
     */
    async getFieldChanges(enrichmentId) {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/${enrichmentId}/changes`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch all unresolved conflicts for the current candidate
     */
    async getUnresolvedConflicts() {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/conflicts`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch single conflict by ID
     */
    async getConflictById(conflictId) {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/conflicts/${conflictId}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Resolve a detected conflict
     * @param {number} conflictId
     * @param {{ action: string, resolutionNotes?: string, customValue?: string }} payload
     */
    async resolveConflict(conflictId, payload) {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/conflicts/${conflictId}/resolve`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Fetch summary metrics
     */
    async getSummary() {
        const res = await fetch(`${BASE_ENRICHMENT_URL}/summary`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Module 68: Preview profile enrichment operation quota/credit requirements
     */
    async previewCreditEnrichment(documentId, stagingId) {
        const res = await fetch('/api/v1/credit-resume-operations/preview', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                operationType: 'PROFILE_ENRICHMENT',
                documentId: Number(documentId),
                stagingId: Number(stagingId)
            })
        });
        return handleResponse(res);
    },

    /**
     * Module 68: Execute profile enrichment operation with credit/entitlement coordination
     */
    async executeCreditEnrichment(payload) {
        const res = await fetch('/api/v1/credit-resume-operations/execute', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    }
};

export default ProfileEnrichmentApi;
