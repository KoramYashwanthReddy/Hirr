export const MigrationGovernanceCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/migrations/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch migration summary: ${res.status}`);
    return res.json();
  },

  getCatalog: async (domain = '', status = '', phase = '') => {
    const params = new URLSearchParams();
    if (domain) params.append('domain', domain);
    if (status) params.append('status', status);
    if (phase) params.append('phase', phase);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/migrations/catalog${qs}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch migration catalog: ${res.status}`);
    return res.json();
  },

  getMigrationById: async (id) => {
    const res = await fetch(`/api/v1/support/migrations/${encodeURIComponent(id)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch migration ${id}: ${res.status}`);
    return res.json();
  },

  getCompatibilityMatrix: async () => {
    const res = await fetch('/api/v1/support/migrations/compatibility', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch compatibility matrix: ${res.status}`);
    return res.json();
  },

  validateSchemaParity: async () => {
    const res = await fetch('/api/v1/support/migrations/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate schema parity: ${res.status}`);
    return res.json();
  },

  verifyMigrationsSafety: async () => {
    const res = await fetch('/api/v1/support/migrations/verify', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to verify migrations safety: ${res.status}`);
    return res.json();
  }
};

