export const ContractGovernanceCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/contracts/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch contracts summary: ${res.status}`);
    return res.json();
  },

  getAllContracts: async (classification = '') => {
    const url = classification ? `/api/v1/support/contracts?classification=${encodeURIComponent(classification)}` : '/api/v1/support/contracts';
    const res = await fetch(url, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch contracts: ${res.status}`);
    return res.json();
  },

  getContractById: async (id) => {
    const res = await fetch(`/api/v1/support/contracts/${encodeURIComponent(id)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch contract ${id}: ${res.status}`);
    return res.json();
  },

  validateContractGovernance: async () => {
    const res = await fetch('/api/v1/support/contracts/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate contracts: ${res.status}`);
    return res.json();
  },

  checkCompatibility: async (id) => {
    const res = await fetch(`/api/v1/support/contracts/${encodeURIComponent(id)}/compatibility`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to check compatibility for ${id}: ${res.status}`);
    return res.json();
  }
};

