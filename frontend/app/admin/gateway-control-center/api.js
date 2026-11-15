export const GatewayControlCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/gateway/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch gateway summary: ${res.status}`);
    return res.json();
  },

  getAllRoutes: async (group = '') => {
    const url = group ? `/api/v1/support/gateway/routes?group=${encodeURIComponent(group)}` : '/api/v1/support/gateway/routes';
    const res = await fetch(url, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch routes: ${res.status}`);
    return res.json();
  },

  getRouteById: async (id) => {
    const res = await fetch(`/api/v1/support/gateway/routes/${encodeURIComponent(id)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch route ${id}: ${res.status}`);
    return res.json();
  },

  getRateLimitingPolicies: async () => {
    const res = await fetch('/api/v1/support/gateway/policies/rate-limiting', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch rate limiting policies: ${res.status}`);
    return res.json();
  },

  getHttpSecurityPolicy: async () => {
    const res = await fetch('/api/v1/support/gateway/policies/http-security', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch HTTP security policy: ${res.status}`);
    return res.json();
  },

  validateGatewayGovernance: async () => {
    const res = await fetch('/api/v1/support/gateway/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate gateway governance: ${res.status}`);
    return res.json();
  }
};

