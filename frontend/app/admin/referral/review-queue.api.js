/**
 * Module 26: Fraud Review Queue, False-Positive Resolution & Enforcement Policies API Client
 */

const BASE_URL = '/api/v1/admin/referral-fraud-queue';

function getAuthHeaders() {
  const token = typeof localStorage !== 'undefined'
    ? (localStorage.getItem('token') || localStorage.getItem('jwt'))
    : null;
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
}

export const reviewQueueApi = {
  /**
   * Initializes a new formal investigation case.
   */
  async createCase(companyId, request) {
    const url = companyId ? `${BASE_URL}/cases?companyId=${companyId}` : `${BASE_URL}/cases`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to create case (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves paginated, filterable investigation cases.
   */
  async getCases(companyId, { status, priority, page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (status) params.append('status', status);
    if (priority) params.append('priority', priority);
    params.append('page', page);
    params.append('size', size);

    const res = await fetch(`${BASE_URL}/cases?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch cases (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves full investigation dossier for a case.
   */
  async getCaseDetail(companyId, caseRef) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}`;
    const res = await fetch(url, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch case detail (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Assigns an investigation case to an investigator.
   */
  async assignCase(companyId, caseRef, request) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/assign?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/assign`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to assign case (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Updates lifecycle status or priority of a case.
   */
  async updateCaseStatus(companyId, caseRef, request) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/status?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/status`;
    const res = await fetch(url, {
      method: 'PATCH',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to update status (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Appends an investigation note to an active case.
   */
  async addNote(companyId, caseRef, request) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/notes?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/notes`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to add note (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Records a formal adjudication decision (False Positive, Violation, etc.).
   */
  async recordDecision(companyId, caseRef, request) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/decisions?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/decisions`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to record decision (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Proposes an enforcement action requiring secondary authorization.
   */
  async proposeEnforcement(companyId, caseRef, request) {
    const url = companyId
      ? `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/enforcements?companyId=${companyId}`
      : `${BASE_URL}/cases/${encodeURIComponent(caseRef)}/enforcements`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to propose enforcement (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Approves an enforcement action with dual-control separation of duties.
   */
  async approveEnforcement(companyId, actionRef, request = {}) {
    const url = companyId
      ? `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/approve?companyId=${companyId}`
      : `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/approve`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to approve enforcement (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Rejects a proposed enforcement action.
   */
  async rejectEnforcement(companyId, actionRef, request) {
    const url = companyId
      ? `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/reject?companyId=${companyId}`
      : `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/reject`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to reject enforcement (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Revokes an active or executed enforcement action.
   */
  async revokeEnforcement(companyId, actionRef, request) {
    const url = companyId
      ? `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/revoke?companyId=${companyId}`
      : `${BASE_URL}/enforcements/${encodeURIComponent(actionRef)}/revoke`;
    const res = await fetch(url, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to revoke enforcement (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves paginated enforcement actions.
   */
  async getEnforcementActions(companyId, { status, page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);

    const res = await fetch(`${BASE_URL}/enforcements?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch enforcement actions (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves telemetry and metrics for review queue.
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
  },

  /**
   * Retrieves active fraud queue and dual-control policies.
   */
  async getPolicies() {
    const res = await fetch(`${BASE_URL}/policies`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch policies (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  }
};

