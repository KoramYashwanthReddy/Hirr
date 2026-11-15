/**
 * Module 138 — Omnichannel Support Communication & Conversation Continuity
 * Frontend API Client (omnichannel.api.js)
 */

const BASE_URL = '/api/v1/support/omnichannel';

function buildHeaders(companyScope) {
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };
    const token = localStorage.getItem('hirrapp_access_token') || sessionStorage.getItem('hirrapp_access_token');
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    if (companyScope) {
        headers['X-Company-Scope'] = String(companyScope).trim();
    }
    return headers;
}

async function requestJson(url, options = {}) {
    const response = await fetch(url, options);
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) {
        const message = payload.message || payload.error || `Request failed with status ${response.status}`;
        const err = new Error(message);
        err.status = response.status;
        err.payload = payload;
        throw err;
    }
    return payload.data !== undefined ? payload.data : payload;
}

export const OmnichannelSupportApi = {
    getCatalog() {
        return requestJson(`${BASE_URL}/catalog`, {
            method: 'GET',
            headers: buildHeaders()
        });
    },

    getChannels() {
        return requestJson(`${BASE_URL}/channels`, {
            method: 'GET',
            headers: buildHeaders()
        });
    },

    getConversationContinuity(ticketReference, companyScope) {
        return requestJson(`${BASE_URL}/conversations/${encodeURIComponent(ticketReference)}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    sendOutboundMessage(ticketReference, payload, companyScope) {
        return requestJson(`${BASE_URL}/conversations/${encodeURIComponent(ticketReference)}/messages`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    initiateChannelHandoff(ticketReference, payload, companyScope) {
        return requestJson(`${BASE_URL}/conversations/${encodeURIComponent(ticketReference)}/handoff`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    retryOrReconcileDelivery(messageId, providerConfirmedNotReceived, companyScope) {
        const params = new URLSearchParams({ providerConfirmedNotReceived: String(Boolean(providerConfirmedNotReceived)) });
        return requestJson(`${BASE_URL}/messages/${encodeURIComponent(messageId)}/retry?${params.toString()}`, {
            method: 'POST',
            headers: buildHeaders(companyScope)
        });
    },

    getPreferences(targetUserId, companyScope) {
        const params = new URLSearchParams();
        if (targetUserId) params.set('targetUserId', String(targetUserId));
        return requestJson(`${BASE_URL}/preferences?${params.toString()}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    updatePreferences(payload, companyScope) {
        return requestJson(`${BASE_URL}/preferences`, {
            method: 'PUT',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    registerVerifiedIdentity(payload, companyScope) {
        return requestJson(`${BASE_URL}/identities`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    getOperationalMetrics(companyScope) {
        return requestJson(`${BASE_URL}/metrics`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    }
};

