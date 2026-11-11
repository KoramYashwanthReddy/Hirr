/**
 * Module 25: Coordinated Fraud Ring Detection & Referral Abuse Analysis API Client
 */

const BASE_URL = '/api/v1/admin/referral-fraud-rings';

function getAuthHeaders() {
  const token = localStorage.getItem('token') || localStorage.getItem('jwt');
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
}

export const fraudRingsApi = {
  /**
   * Triggers a bounded graph build and fraud ring analysis.
   */
  async triggerAnalysis(companyId, request = {}) {
    const url = companyId ? `${BASE_URL}/analyze?companyId=${companyId}` : `${BASE_URL}/analyze`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Analysis failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves paginated, filterable fraud ring clusters.
   */
  async getClusters(companyId, { severity, status, pattern, page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (severity) params.append('severity', severity);
    if (status) params.append('status', status);
    if (pattern) params.append('pattern', pattern);
    params.append('page', page);
    params.append('size', size);

    const res = await fetch(`${BASE_URL}/clusters?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch clusters (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves detailed cluster record with members, evidence, and graph payload.
   */
  async getClusterDetail(companyId, clusterId) {
    const url = companyId
      ? `${BASE_URL}/clusters/${clusterId}?companyId=${companyId}`
      : `${BASE_URL}/clusters/${clusterId}`;
    const res = await fetch(url, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch cluster detail (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Updates cluster lifecycle review status.
   */
  async updateClusterStatus(companyId, clusterId, request) {
    const url = companyId
      ? `${BASE_URL}/clusters/${clusterId}/status?companyId=${companyId}`
      : `${BASE_URL}/clusters/${clusterId}/status`;
    const res = await fetch(url, {
      method: 'PATCH',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to update cluster status (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Lists past analysis runs.
   */
  async getAnalysisRuns(companyId, page = 0, size = 10) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    params.append('page', page);
    params.append('size', size);

    const res = await fetch(`${BASE_URL}/runs?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch analysis runs (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves aggregated KPI metrics.
   */
  async getMetrics(companyId) {
    const url = companyId ? `${BASE_URL}/metrics?companyId=${companyId}` : `${BASE_URL}/metrics`;
    const res = await fetch(url, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch metrics (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  }
};

