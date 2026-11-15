export const PersistenceGovernanceCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/persistence/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch persistence summary: ${res.status}`);
    return res.json();
  },

  getAllDomains: async (isolation = '') => {
    const url = isolation ? `/api/v1/support/persistence/domains?isolation=${encodeURIComponent(isolation)}` : '/api/v1/support/persistence/domains';
    const res = await fetch(url, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch persistence domains: ${res.status}`);
    return res.json();
  },

  getDomainById: async (id) => {
    const res = await fetch(`/api/v1/support/persistence/domains/${encodeURIComponent(id)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch domain ${id}: ${res.status}`);
    return res.json();
  },

  getCrossDomainDependencies: async () => {
    const res = await fetch('/api/v1/support/persistence/dependencies', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch dependencies: ${res.status}`);
    return res.json();
  },

  validatePersistenceGovernance: async () => {
    const res = await fetch('/api/v1/support/persistence/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate persistence: ${res.status}`);
    return res.json();
  }
};

