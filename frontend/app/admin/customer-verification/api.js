export const CustomerVerificationAPI = {
  getSummary: async () => {
    try {
      const res = await fetch('/api/v1/support/verification/summary', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      console.warn('Backend unavailable, loading local customer verification catalog', e);
      const fallback = await fetch('/src/main/resources/architecture/customer-verification-policy-catalog.json').then(r => r.json());
      return {
        ...fallback.summary,
        securityGuarantees: fallback.securityGuarantees || []
      };
    }
  },

  getPolicies: async () => {
    try {
      const res = await fetch('/api/v1/support/verification/policies', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/customer-verification-policy-catalog.json').then(r => r.json());
      return fallback.policies || [];
    }
  },

  getChallenges: async (status = '', operationId = '', subjectUserId = '') => {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (operationId) params.append('operationId', operationId);
    if (subjectUserId) params.append('subjectUserId', subjectUserId);

    const qs = params.toString() ? `?${params.toString()}` : '';
    try {
      const res = await fetch(`/api/v1/support/verification/challenges${qs}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/customer-verification-policy-catalog.json').then(r => r.json());
      let list = fallback.challenges || [];
      if (status) list = list.filter(c => c.status === status);
      if (operationId) list = list.filter(c => c.operationId === operationId);
      if (subjectUserId) list = list.filter(c => String(c.subjectUserId) === String(subjectUserId));
      return list;
    }
  },

  getChallengeById: async (challengeId) => {
    try {
      const res = await fetch(`/api/v1/support/verification/challenges/${encodeURIComponent(challengeId)}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/customer-verification-policy-catalog.json').then(r => r.json());
      return (fallback.challenges || []).find(c => c.challengeId === challengeId) || null;
    }
  },

  initiateChallenge: async (payload) => {
    const res = await fetch('/api/v1/support/verification/challenges/initiate', {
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

  verifyChallenge: async (challengeId, verificationCode) => {
    const res = await fetch('/api/v1/support/verification/challenges/verify', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify({ challengeId, verificationCode })
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.message || `HTTP ${res.status}`);
    }
    return await res.json();
  },

  revokeChallenge: async (challengeId, reason = 'Operator revoked') => {
    const res = await fetch(`/api/v1/support/verification/challenges/${encodeURIComponent(challengeId)}/revoke?reason=${encodeURIComponent(reason)}`, {
      method: 'POST',
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json();
  },

  executeSensitiveOperation: async (payload) => {
    const res = await fetch('/api/v1/support/verification/operations/execute', {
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
      throw new Error(data.outcomeMessage || `HTTP ${res.status}`);
    }
    return data;
  },

  getAuditLogs: async (challengeId = '', subjectUserId = '', operationId = '') => {
    const params = new URLSearchParams();
    if (challengeId) params.append('challengeId', challengeId);
    if (subjectUserId) params.append('subjectUserId', subjectUserId);
    if (operationId) params.append('operationId', operationId);

    const qs = params.toString() ? `?${params.toString()}` : '';
    try {
      const res = await fetch(`/api/v1/support/verification/audit${qs}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/customer-verification-policy-catalog.json').then(r => r.json());
      let list = fallback.auditRecords || [];
      if (challengeId) list = list.filter(a => a.challengeId === challengeId);
      if (subjectUserId) list = list.filter(a => String(a.subjectUserId) === String(subjectUserId));
      if (operationId) list = list.filter(a => a.operationId === operationId);
      return list;
    }
  }
};

