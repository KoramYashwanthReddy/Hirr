export const TenantIsolationAPI = {
  getSummary: async () => {
    try {
      const res = await fetch('/api/v1/support/tenant-isolation/summary', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      console.warn('Backend unavailable, loading local tenant security boundary catalog', e);
      const fallback = await fetch('/src/main/resources/architecture/tenant-security-boundary-catalog.json').then(r => r.json());
      return {
        boundaryStatus: 'STRICT_ISOLATION_ACTIVE',
        ...fallback.summary,
        tenantSecurityModel: fallback.tenantSecurityModel || {},
        securityGuarantees: fallback.securityGuarantees || []
      };
    }
  },

  getPolicies: async () => {
    try {
      const res = await fetch('/api/v1/support/tenant-isolation/policies', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/tenant-security-boundary-catalog.json').then(r => r.json());
      return fallback.policies || [];
    }
  },

  getContracts: async () => {
    try {
      const res = await fetch('/api/v1/support/tenant-isolation/contracts', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/tenant-security-boundary-catalog.json').then(r => r.json());
      return fallback.crossServiceContracts || [];
    }
  },

  getAudits: async (targetTenantId = '', result = '') => {
    const params = new URLSearchParams();
    if (targetTenantId) params.append('targetTenantId', targetTenantId);
    if (result) params.append('result', result);

    const qs = params.toString() ? `?${params.toString()}` : '';
    try {
      const res = await fetch(`/api/v1/support/tenant-isolation/audits${qs}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/tenant-security-boundary-catalog.json').then(r => r.json());
      let list = fallback.audits || [];
      if (targetTenantId) list = list.filter(a => a.targetTenantId === targetTenantId);
      if (result) list = list.filter(a => a.result === result);
      return list;
    }
  },

  getKnownScopes: async () => {
    try {
      const res = await fetch('/api/v1/support/tenant-isolation/scopes', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      return [
        { companyId: 'COMP-ACME-CORP', companyName: 'Acme Corporation', numericCompanyId: 1, status: 'ACTIVE', authorizedSupportTeams: ['STM-ENTERPRISE-ACME'], activeMemberships: ['user-2', 'user-4'], isPlatformAdminScope: false },
        { companyId: 'COMP-BETA-INC', companyName: 'Beta Innovations Inc', numericCompanyId: 2, status: 'ACTIVE', authorizedSupportTeams: ['STM-ENTERPRISE-BETA'], activeMemberships: ['user-5', 'user-6'], isPlatformAdminScope: false },
        { companyId: 'GLOBAL', companyName: 'Global Platform Support Administration', numericCompanyId: 0, status: 'ACTIVE', authorizedSupportTeams: ['STM-GLOBAL-TIER1', 'STM-GLOBAL-TIER2'], activeMemberships: ['user-1', 'user-2'], isPlatformAdminScope: true }
      ];
    }
  },

  verifyBoundary: async (payload) => {
    const res = await fetch('/api/v1/support/tenant-isolation/verify', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(payload)
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `HTTP ${res.status}`);
    }
    return await res.json();
  },

  executeCrossServiceCall: async (payload) => {
    const res = await fetch('/api/v1/support/tenant-isolation/cross-service/invoke', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(payload)
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.statusMessage || `HTTP ${res.status}`);
    }
    return data;
  }
};

