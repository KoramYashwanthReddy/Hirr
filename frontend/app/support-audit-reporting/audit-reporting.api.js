/**
 * HirrApp Enterprise Audit Integrity, Evidence Retention & Compliance Reporting API Client
 * Module 134 - Phase 30
 */
const AuditReportingApi = (() => {
  const BASE_URL = '/api/v1/audit';

  const getHeaders = () => {
    const token = localStorage.getItem('token') || localStorage.getItem('jwt');
    return {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
      ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };
  };

  async function fetchJson(endpoint, options = {}) {
    try {
      const res = await fetch(`${BASE_URL}${endpoint}`, {
        headers: getHeaders(),
        ...options
      });
      if (!res.ok) {
        const errorData = await res.json().catch(() => ({}));
        throw new Error(errorData.message || `Request failed with status ${res.status}`);
      }
      return await res.json();
    } catch (err) {
      console.warn(`Audit API error at ${endpoint}:`, err.message);
      throw err;
    }
  }

  return {
    async getCatalog() {
      return fetchJson('/catalog');
    },

    async getSummary(companyScope = 'GLOBAL') {
      return fetchJson(`/summary?companyScope=${encodeURIComponent(companyScope)}`);
    },

    async searchEvents(params = {}) {
      const qs = new URLSearchParams(params).toString();
      return fetchJson(`/events${qs ? `?${qs}` : ''}`);
    },

    async getEvent(eventId) {
      return fetchJson(`/events/${encodeURIComponent(eventId)}`);
    },

    async recordEvent(eventData) {
      return fetchJson('/events', {
        method: 'POST',
        body: JSON.stringify(eventData)
      });
    },

    async verifyIntegrity(payload = { partitionKey: 'GLOBAL' }) {
      return fetchJson('/integrity/verify', {
        method: 'POST',
        body: JSON.stringify(payload)
      });
    },

    async listCheckpoints(partitionKey = 'GLOBAL') {
      return fetchJson(`/checkpoints?partitionKey=${encodeURIComponent(partitionKey)}`);
    },

    async createCheckpoint(data) {
      return fetchJson('/checkpoints', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    async listEvidence(companyScope = 'GLOBAL') {
      return fetchJson(`/evidence?companyScope=${encodeURIComponent(companyScope)}`);
    },

    async registerEvidence(data) {
      return fetchJson('/evidence', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    async verifyEvidence(evidenceId) {
      return fetchJson(`/evidence/${encodeURIComponent(evidenceId)}/verify`, {
        method: 'POST'
      });
    },

    async listRetentionPolicies() {
      return fetchJson('/retention/policies');
    },

    async createRetentionPolicy(data) {
      return fetchJson('/retention/policies', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    async approveRetentionPolicy(policyId) {
      return fetchJson(`/retention/policies/${encodeURIComponent(policyId)}/approve`, {
        method: 'PUT'
      });
    },

    async executeRetention(data) {
      return fetchJson('/retention/execute', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    async listRetentionRuns() {
      return fetchJson('/retention/runs');
    },

    async listLegalHolds(companyScope = 'GLOBAL') {
      return fetchJson(`/legal-holds?companyScope=${encodeURIComponent(companyScope)}`);
    },

    async createLegalHold(data) {
      return fetchJson('/legal-holds', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    async releaseLegalHold(holdId, data) {
      return fetchJson(`/legal-holds/${encodeURIComponent(holdId)}/release`, {
        method: 'PUT',
        body: JSON.stringify(data)
      });
    },

    async listReports(companyScope = 'GLOBAL') {
      return fetchJson(`/reports?companyScope=${encodeURIComponent(companyScope)}`);
    },

    async generateReport(data) {
      return fetchJson('/reports/generate', {
        method: 'POST',
        body: JSON.stringify(data)
      });
    },

    getExportUrl(reportId, format = 'JSON') {
      return `${BASE_URL}/reports/${encodeURIComponent(reportId)}/export?format=${encodeURIComponent(format)}`;
    }
  };
})();

if (typeof window !== 'undefined') {
  window.AuditReportingApi = AuditReportingApi;
}

