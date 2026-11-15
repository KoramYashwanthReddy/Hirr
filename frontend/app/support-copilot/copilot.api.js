/**
 * Module 136 — AI-Assisted Support Resolution & Intelligent Case Copilot
 * API Client (frontend/app/support-copilot/copilot.api.js)
 */

const API_BASE = '/api/v1/support';
const DEFAULT_TIMEOUT_MS = 12000;

function getHeaders(companyScope) {
  const token = localStorage.getItem('hirrapp_access_token') || sessionStorage.getItem('hirrapp_access_token') || '';
  const headers = {
    'Content-Type': 'application/json',
    'Accept': 'application/json'
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  if (companyScope) {
    headers['X-Company-Scope'] = companyScope;
  }
  return headers;
}

async function fetchWithTimeout(url, options = {}, timeoutMs = DEFAULT_TIMEOUT_MS) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(url, {
      ...options,
      signal: controller.signal
    });
    clearTimeout(timer);
    const body = await response.json().catch(() => null);
    if (!response.ok) {
      const errMessage = (body && (body.message || body.error)) || `HTTP ${response.status}`;
      const err = new Error(errMessage);
      err.status = response.status;
      err.category = response.status === 429 ? 'RATE_LIMITED'
        : response.status === 403 ? 'ACCESS_DENIED'
        : response.status >= 500 ? 'PROVIDER_UNAVAILABLE'
        : 'VALIDATION_FAILED';
      throw err;
    }
    return body && body.data !== undefined ? body.data : body;
  } catch (err) {
    clearTimeout(timer);
    if (err.name === 'AbortError') {
      const timeoutErr = new Error('AI Copilot request timed out. You can continue working manually or retry.');
      timeoutErr.category = 'TIMEOUT';
      throw timeoutErr;
    }
    throw err;
  }
}

export const CopilotApi = {
  async getCatalog() {
    return fetchWithTimeout(`${API_BASE}/copilot/catalog`, {
      method: 'GET',
      headers: getHeaders()
    });
  },

  async getWorkspaceOverview(ticketReference, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/overview`, {
      method: 'GET',
      headers: getHeaders(companyScope)
    });
  },

  async generateSummary(ticketReference, forceRefresh = true, companyScope) {
    return fetchWithTimeout(
      `${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/summary?forceRefresh=${Boolean(forceRefresh)}`,
      {
        method: 'POST',
        headers: getHeaders(companyScope)
      }
    );
  },

  async generateRecommendations(ticketReference, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/recommendations`, {
      method: 'POST',
      headers: getHeaders(companyScope)
    });
  },

  async decideRecommendation(ticketReference, recommendationId, decision, notes, companyScope) {
    return fetchWithTimeout(
      `${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/recommendations/${encodeURIComponent(recommendationId)}/decision`,
      {
        method: 'POST',
        headers: getHeaders(companyScope),
        body: JSON.stringify({ decision, notes })
      }
    );
  },

  async generateDraft(ticketReference, payload, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/drafts`, {
      method: 'POST',
      headers: getHeaders(companyScope),
      body: JSON.stringify(payload || {})
    });
  },

  async reviewDraft(ticketReference, draftId, payload, companyScope) {
    return fetchWithTimeout(
      `${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/drafts/${encodeURIComponent(draftId)}/review`,
      {
        method: 'POST',
        headers: getHeaders(companyScope),
        body: JSON.stringify(payload)
      }
    );
  },

  async detectMissingInfo(ticketReference, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/missing-info`, {
      method: 'POST',
      headers: getHeaders(companyScope)
    });
  },

  async dismissMissingInfo(ticketReference, findingId, reason, companyScope) {
    return fetchWithTimeout(
      `${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/missing-info/${encodeURIComponent(findingId)}/dismiss`,
      {
        method: 'POST',
        headers: getHeaders(companyScope),
        body: JSON.stringify({ reason })
      }
    );
  },

  async recommendClassification(ticketReference, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/classification`, {
      method: 'POST',
      headers: getHeaders(companyScope)
    });
  },

  async decideClassification(ticketReference, classificationId, payload, companyScope) {
    return fetchWithTimeout(
      `${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/classification/${encodeURIComponent(classificationId)}/decision`,
      {
        method: 'POST',
        headers: getHeaders(companyScope),
        body: JSON.stringify(payload)
      }
    );
  },

  async submitFeedback(ticketReference, payload, companyScope) {
    return fetchWithTimeout(`${API_BASE}/tickets/${encodeURIComponent(ticketReference)}/copilot/feedback`, {
      method: 'POST',
      headers: getHeaders(companyScope),
      body: JSON.stringify(payload)
    });
  },

  async getUsageMetrics(companyId, companyScope) {
    const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    return fetchWithTimeout(`${API_BASE}/copilot/usage${query}`, {
      method: 'GET',
      headers: getHeaders(companyScope)
    });
  }
};

