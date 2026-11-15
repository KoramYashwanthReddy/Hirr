// Technical Support Specialist API Client (Zero-Mock Real Spring Boot Backend)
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

export async function getTechnicalTickets(page = 0, size = 50) {
    const res = await fetch(`/api/v1/support/tickets/agent?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to fetch technical ticket queue`);
    }
    const data = await res.json();
    const list = Array.isArray(data) ? data : (data.content || data.tickets || []);
    // Technical specialization: categories or subjects matching technical, system, bug, integration, api, performance
    return list.filter(t => {
        const cat = (t.category || '').toUpperCase();
        const sub = (t.subject || '').toUpperCase();
        return cat.includes('TECH') || cat.includes('BUG') || cat.includes('API') || cat.includes('INTEGRATION')
            || cat.includes('SYSTEM') || sub.includes('ERROR') || sub.includes('FAIL') || sub.includes('BUG')
            || cat === 'GENERAL' || !cat;
    });
}

export async function getTicketDetails(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load ticket details for ${reference}`);
    return await res.json();
}

export async function getTicketHistory(reference) {
    const res = await fetch(`/api/v1/support/agent/workspace/tickets/${encodeURIComponent(reference)}/history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        // Fallback to ownership history if workspace history endpoint unavailable
        const alt = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/ownership-history`, {
            headers: getAuthHeaders()
        });
        if (!alt.ok) return [];
        return await alt.json();
    }
    return await res.json();
}

export async function postInternalTechnicalNote(reference, noteText) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
            content: noteText,
            noteType: 'TECHNICAL_INVESTIGATION',
            isInternal: true
        })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record technical note: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function postCustomerResponse(reference, messageText) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
            content: messageText,
            messageType: 'AGENT_REPLY'
        })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to post customer message: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function transitionTicketStatus(reference, targetStatus, reason) {
    const res = await fetch(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(reference)}/transitions`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
            targetStatus,
            reason: reason || 'Technical specialist lifecycle transition'
        })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to transition ticket: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getAttachmentEvidence(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments/evidence`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export const technicalSupportApi = {
    getTechnicalTickets,
    getTicketDetails,
    getTicketHistory,
    postInternalTechnicalNote,
    postCustomerResponse,
    transitionTicketStatus,
    getAttachmentEvidence
};

export default technicalSupportApi;
