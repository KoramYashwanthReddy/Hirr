/**
 * Module 137 — Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting
 * Frontend API Client (portal.api.js)
 */

const BASE_URL = '/api/v1/support/self-service-portal';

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

export const SelfServicePortalApi = {
    getCatalog() {
        return requestJson(`${BASE_URL}/catalog`, {
            method: 'GET',
            headers: buildHeaders()
        });
    },

    getPortalHome(companyScope) {
        return requestJson(`${BASE_URL}/home`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    searchArticles({ query = '', category = '', tag = '', audience = '', page = 0, size = 10, companyScope = '' } = {}) {
        const params = new URLSearchParams();
        if (query) params.set('query', query);
        if (category) params.set('category', category);
        if (tag) params.set('tag', tag);
        if (audience) params.set('audience', audience);
        params.set('page', String(page));
        params.set('size', String(size));
        return requestJson(`${BASE_URL}/articles/search?${params.toString()}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    getArticleDetail(identifier, companyScope) {
        return requestJson(`${BASE_URL}/articles/${encodeURIComponent(identifier)}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    getRelatedArticles(articleId, companyScope) {
        return requestJson(`${BASE_URL}/articles/${encodeURIComponent(articleId)}/related`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    submitArticleFeedback(articleId, payload, companyScope) {
        return requestJson(`${BASE_URL}/articles/${encodeURIComponent(articleId)}/feedback`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    getContextualHelp(featureContext, companyScope) {
        const params = new URLSearchParams({ featureContext: featureContext || 'SUPPORT_TROUBLESHOOTING' });
        return requestJson(`${BASE_URL}/contextual-help?${params.toString()}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    startTroubleshootingSession(flowId, companyScope) {
        return requestJson(`${BASE_URL}/troubleshooting/sessions`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify({ flowId, companyId: companyScope || null })
        });
    },

    getTroubleshootingSession(sessionId, companyScope) {
        return requestJson(`${BASE_URL}/troubleshooting/sessions/${encodeURIComponent(sessionId)}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    submitTroubleshootingAnswer(sessionId, optionKey, notes, companyScope) {
        return requestJson(`${BASE_URL}/troubleshooting/sessions/${encodeURIComponent(sessionId)}/answers`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify({ optionKey, notes: notes || '' })
        });
    },

    recordTroubleshootingResolution(sessionId, resolved, feedbackNotes, companyScope) {
        return requestJson(`${BASE_URL}/troubleshooting/sessions/${encodeURIComponent(sessionId)}/resolution`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify({ resolved: Boolean(resolved), feedbackNotes: feedbackNotes || '' })
        });
    },

    escalateToSupportTicket(payload, companyScope) {
        return requestJson(`${BASE_URL}/escalations`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    listGovernanceArticles(lifecycleState, companyScope) {
        const params = new URLSearchParams();
        if (lifecycleState) params.set('lifecycleState', lifecycleState);
        return requestJson(`${BASE_URL}/governance/articles?${params.toString()}`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    },

    manageArticleLifecycle(payload, companyScope) {
        return requestJson(`${BASE_URL}/governance/articles/lifecycle`, {
            method: 'POST',
            headers: buildHeaders(companyScope),
            body: JSON.stringify(payload)
        });
    },

    getEffectivenessReport(companyScope) {
        return requestJson(`${BASE_URL}/governance/effectiveness`, {
            method: 'GET',
            headers: buildHeaders(companyScope)
        });
    }
};

