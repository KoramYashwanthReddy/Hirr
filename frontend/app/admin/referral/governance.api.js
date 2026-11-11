/**
 * Module 27: Fraud Rule Versioning, Threshold Calibration & Monitoring API Client
 */

const BASE_URL = '/api/v1/admin/referral-fraud-governance';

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

export const fraudGovernanceApi = {
  /**
   * Retrieves paginated list of governed fraud rules.
   */
  async getRules({ category, status, page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (category) params.append('category', category);
    if (status) params.append('status', status);
    params.append('page', page);
    params.append('size', size);

    const res = await fetch(`${BASE_URL}/rules?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch rules (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves single rule definition.
   */
  async getRule(ruleCode) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch rule ${ruleCode} (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Creates a new fraud rule definition with initial baseline version.
   */
  async createRule(request) {
    const res = await fetch(`${BASE_URL}/rules`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to create rule (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Creates a new draft version for an existing rule.
   */
  async createDraftVersion(ruleCode, request) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to create draft version (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves full version detail with history, validation runs, approvals, and activations.
   */
  async getVersionDetail(ruleCode, versionNumber) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions/${versionNumber}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch version detail (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Compares two versions of a rule and computes field-by-field differences.
   */
  async compareVersions(ruleCode, baseVersion, targetVersion) {
    const params = new URLSearchParams({ baseVersion, targetVersion });
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/compare?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to compare versions (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Executes structural, semantic, or non-mutating dry-run validation on a version.
   */
  async validateVersion(ruleCode, versionNumber, request = {}) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions/${versionNumber}/validate`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Validation failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Submits a draft version for approval.
   */
  async submitVersionForApproval(ruleCode, versionNumber) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions/${versionNumber}/submit`, {
      method: 'POST',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to submit version (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Approves or rejects a version (enforces dual-control separation of duties).
   */
  async approveVersion(ruleCode, versionNumber, request = {}) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions/${versionNumber}/approve`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Approval failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Atomically promotes an approved version to ACTIVE.
   */
  async activateVersion(ruleCode, versionNumber, request = {}) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/versions/${versionNumber}/activate`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Activation failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Safely rolls back a rule to an earlier version with auditable reason.
   */
  async rollbackRule(ruleCode, request) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/rollback`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Rollback failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Executes a risk threshold calibration experiment.
   */
  async calibrateThreshold(ruleCode, request) {
    const res = await fetch(`${BASE_URL}/rules/${encodeURIComponent(ruleCode)}/calibrate`, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(request)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Calibration failed (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves detection effectiveness analytics and outcome distributions.
   */
  async getEffectiveness(companyId, lookbackDays = 30) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    params.append('lookbackDays', lookbackDays);

    const res = await fetch(`${BASE_URL}/effectiveness?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch effectiveness analytics (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves detection degradation and operational monitoring events.
   */
  async getMonitoringEvents({ page = 0, size = 20 } = {}) {
    const params = new URLSearchParams({ page, size });
    const res = await fetch(`${BASE_URL}/monitoring-events?${params.toString()}`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch monitoring events (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  /**
   * Retrieves governance telemetry metrics.
   */
  async getMetrics() {
    const res = await fetch(`${BASE_URL}/metrics`, {
      method: 'GET',
      headers: getAuthHeaders()
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `Failed to fetch governance metrics (${res.status})`);
    }
    const data = await res.json();
    return data.data;
  },

  // Aliases for interface compatibility
  listRules(companyId, category, status) {
    return this.getRules({ category, status, companyId });
  },
  getRuleByCode(ruleCode, companyId) {
    return this.getRule(ruleCode, companyId);
  },
  submitForReview(versionId, companyId) {
    return this.submitVersionForApproval(versionId, companyId);
  },
  runCalibration(data, companyId) {
    return this.calibrateThreshold(data);
  },
  listMonitoringEvents(companyId, limit) {
    return this.getMonitoringEvents({ size: limit });
  },
  rollbackRule(ruleId, data, companyId) {
    return this.rollback(ruleId, data);
  }
};

export const governanceApi = fraudGovernanceApi;
