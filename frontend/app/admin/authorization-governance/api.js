export const AuthorizationGovernanceAPI = {
  getSummary: async () => {
    try {
      const res = await fetch('/api/v1/support/authorization/summary', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      console.warn('Backend unavailable, loading local authorization registry catalog', e);
      const fallback = await fetch('/src/main/resources/architecture/support-authorization-policy-registry.json').then(r => r.json());
      return {
        ...fallback.summary,
        defaultDecision: fallback.policyModel.defaultDecision,
        registryVersion: fallback.registryVersion
      };
    }
  },

  getPermissions: async () => {
    try {
      const res = await fetch('/api/v1/support/authorization/permissions', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-authorization-policy-registry.json').then(r => r.json());
      return fallback.permissions || [];
    }
  },

  getRoleMatrix: async () => {
    try {
      const res = await fetch('/api/v1/support/authorization/matrix', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-authorization-policy-registry.json').then(r => r.json());
      return fallback.roleMappings || [];
    }
  },

  getScopes: async () => {
    try {
      const res = await fetch('/api/v1/support/authorization/scopes', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-authorization-policy-registry.json').then(r => r.json());
      return fallback.scopes || [];
    }
  },

  getRecentDenials: async () => {
    try {
      const res = await fetch('/api/v1/support/authorization/denials', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-authorization-policy-registry.json').then(r => r.json());
      return fallback.recentAccessDenials || [];
    }
  },

  simulate: async (simulationRequest) => {
    const res = await fetch('/api/v1/support/authorization/simulate', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(simulationRequest)
    });
    if (!res.ok) throw new Error(`Simulation request failed: ${res.status}`);
    return await res.json();
  },

  evictCache: async (userId = null) => {
    const qs = userId ? `?userId=${encodeURIComponent(userId)}` : '';
    const res = await fetch(`/api/v1/support/authorization/cache/evict${qs}`, {
      method: 'POST',
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to evict decision cache: ${res.status}`);
    return await res.json();
  }
};

