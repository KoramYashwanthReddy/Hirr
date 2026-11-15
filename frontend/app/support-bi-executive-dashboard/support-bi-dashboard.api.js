const API_BASE = '/api/v1/support/analytics/bi';

async function requestJson(url, options = {}) {
  const headers = {
    'Accept': 'application/json',
    'Content-Type': 'application/json',
    ...(options.headers || {})
  };
  const response = await fetch(url, { ...options, headers });
  if (!response.ok) {
    let errorMessage = `HTTP ${response.status}`;
    try {
      const errBody = await response.json();
      if (errBody && errBody.message) {
        errorMessage = errBody.message;
      }
    } catch (_) {
      // ignore parse error
    }
    throw new Error(errorMessage);
  }
  return response.json();
}

function toQueryString(params = {}) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      search.set(key, String(value).trim());
    }
  });
  const qs = search.toString();
  return qs ? `?${qs}` : '';
}

export async function fetchBiCatalog() {
  return requestJson(`${API_BASE}/catalog`, { method: 'GET' });
}

export async function fetchRoleSpecificDashboard(filterParams = {}) {
  return requestJson(`${API_BASE}/dashboard${toQueryString(filterParams)}`, { method: 'GET' });
}

export async function fetchSlaAndResponseAnalytics(filterParams = {}) {
  return requestJson(`${API_BASE}/sla-and-response${toQueryString(filterParams)}`, { method: 'GET' });
}

export async function fetchBacklogAgingAnalytics(filterParams = {}) {
  return requestJson(`${API_BASE}/backlog-aging${toQueryString(filterParams)}`, { method: 'GET' });
}

export async function fetchCrossModuleEffectiveness(filterParams = {}) {
  return requestJson(`${API_BASE}/cross-module-effectiveness${toQueryString(filterParams)}`, { method: 'GET' });
}

export async function createBiAnalyticsExport(exportPayload) {
  return requestJson(`${API_BASE}/exports`, {
    method: 'POST',
    body: JSON.stringify(exportPayload)
  });
}

export async function fetchBiAuditLedger(companyId) {
  return requestJson(`${API_BASE}/audit-ledger${toQueryString({ companyId })}`, { method: 'GET' });
}

