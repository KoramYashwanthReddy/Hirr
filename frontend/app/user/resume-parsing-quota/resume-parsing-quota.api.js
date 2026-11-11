/**
 * HirrApp Resume Intelligence Module 17 — Parsing Quotas & Usage Accounting API Client
 * Manages communication with /api/v1/resume-parsing endpoints.
 */

const BASE_QUOTA_URL = '/api/v1/resume-parsing';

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

export const ResumeParsingQuotaApi = {
    /**
     * Fetch user's subscription tier and parsing entitlement limits
     */
    async getEntitlement() {
        const res = await fetch(`${BASE_QUOTA_URL}/entitlement`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch current period usage summary (allocated, consumed, reserved, remaining)
     */
    async getUsageSummary() {
        const res = await fetch(`${BASE_QUOTA_URL}/usage`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch paginated list of usage operations (RESERVED, CONSUMED, RELEASED, REVERSED)
     */
    async getUsageHistory(page = 0, size = 10) {
        const res = await fetch(`${BASE_QUOTA_URL}/usage/history?page=${page}&size=${size}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Fetch details of a specific usage operation
     */
    async getUsageOperation(usageId) {
        const res = await fetch(`${BASE_QUOTA_URL}/usage/${usageId}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Explicitly reserve a parsing quota unit
     */
    async reserveQuota(documentId, quantity = 1, operationType = 'STANDARD_PARSE') {
        const res = await fetch(`${BASE_QUOTA_URL}/reserve`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                documentId: Number(documentId),
                quantity: Number(quantity),
                operationType: operationType
            })
        });
        return handleResponse(res);
    },

    /**
     * Module 68: Preview parsing operation eligibility across included quota, add-on, and Hirr Credits
     */
    async previewCreditParseOperation(documentId, operationType = 'RESUME_STANDARD_PARSE') {
        const res = await fetch('/api/v1/credit-resume-operations/preview', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                documentId: Number(documentId),
                operationType
            })
        });
        return handleResponse(res);
    },

    /**
     * Module 68: Execute parsing operation using included quota or Hirr Credits
     */
    async executeCreditParseOperation(payload) {
        const res = await fetch('/api/v1/credit-resume-operations/execute', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    }
};

export default ResumeParsingQuotaApi;

