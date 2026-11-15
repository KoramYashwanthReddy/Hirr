export const SupportIdentityCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/identity/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch support identity summary: ${res.status}`);
    return res.json();
  },

  getRolesCatalog: async () => {
    const res = await fetch('/api/v1/support/identity/roles', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch support roles catalog: ${res.status}`);
    return res.json();
  },

  getAssignments: async (status = '', role = '', scopeType = '') => {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (role) params.append('role', role);
    if (scopeType) params.append('scopeType', scopeType);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/identity/assignments${qs}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch support role assignments: ${res.status}`);
    return res.json();
  },

  getAssignmentById: async (assignmentId) => {
    const res = await fetch(`/api/v1/support/identity/assignments/${encodeURIComponent(assignmentId)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch assignment ${assignmentId}: ${res.status}`);
    return res.json();
  },

  createAssignment: async (payload) => {
    const res = await fetch('/api/v1/support/identity/assignments', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const errData = await res.json().catch(() => ({}));
      throw new Error(errData.message || `Failed to create assignment: ${res.status}`);
    }
    return res.json();
  },

  updateAssignmentStatus: async (assignmentId, status, reason) => {
    const res = await fetch(`/api/v1/support/identity/assignments/${encodeURIComponent(assignmentId)}/status`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify({ status, reason })
    });
    if (!res.ok) {
      const errData = await res.json().catch(() => ({}));
      throw new Error(errData.message || `Failed to update status: ${res.status}`);
    }
    return res.json();
  },

  getAuditHistory: async (assignmentId) => {
    const res = await fetch(`/api/v1/support/identity/assignments/${encodeURIComponent(assignmentId)}/audit`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch audit history: ${res.status}`);
    return res.json();
  }
};

