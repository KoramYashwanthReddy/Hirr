// Support Quality Auditor API Client (Zero-Mock Real Spring Boot Backend)
import { storage } from '../../js/core/storage.js';

export function getAuthToken() {
    return storage.getToken() ||
           localStorage.getItem('hyrr_access_token') ||
           localStorage.getItem('hyrr_auth_token') ||
           localStorage.getItem('auth_token') ||
           localStorage.getItem('token') ||
           sessionStorage.getItem('token') || '';
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Accept': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

export async function getReviewQueue(page = 0, size = 50) {
    const res = await fetch(`/api/v1/support/tickets/agent?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to load quality review queue`);
    }
    const data = await res.json();
    return Array.isArray(data) ? data : (data.content || data.tickets || []);
}

export async function getTicketDetails(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load ticket details for ${reference}`);
    return await res.json();
}

export async function getTicketHistory(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/ownership-history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getAuditRuns() {
    const res = await fetch('/api/v1/support/audit/runs', {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to fetch audit runs`);
    }
    const result = await res.json();
    return result.data || result.content || result || [];
}

export async function getAuditSummary() {
    const res = await fetch('/api/v1/support/audit/summary', {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to fetch audit summary`);
    }
    const result = await res.json();
    return result.data || result;
}

export async function verifyAttachmentIntegrity(attachmentId) {
    const res = await fetch(`/api/v1/support/attachments/${encodeURIComponent(attachmentId)}/integrity/verify`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to verify integrity: HTTP ${res.status}`);
    }
    return await res.json();
}

export const qualityAuditorApi = {
    getReviewQueue,
    getTicketDetails,
    getTicketHistory,
    getAuditRuns,
    getAuditSummary,
    verifyAttachmentIntegrity
};

export default qualityAuditorApi;
