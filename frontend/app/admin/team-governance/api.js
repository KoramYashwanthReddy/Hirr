export const TeamGovernanceAPI = {
  getSummary: async () => {
    try {
      const res = await fetch('/api/v1/support/teams/summary', {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      console.warn('Backend unavailable, loading local team catalog', e);
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      return {
        ...fallback.summary,
        availableDepartments: (fallback.departments || []).map(d => d.code)
      };
    }
  },

  getTeams: async (status = '', scopeType = '', department = '') => {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (scopeType) params.append('scopeType', scopeType);
    if (department) params.append('department', department);

    const qs = params.toString() ? `?${params.toString()}` : '';
    try {
      const res = await fetch(`/api/v1/support/teams${qs}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      let list = fallback.teams || [];
      if (status) list = list.filter(t => t.status === status);
      if (scopeType) list = list.filter(t => t.scopeType === scopeType);
      if (department) list = list.filter(t => t.department === department);
      return list;
    }
  },

  getTeamById: async (teamId) => {
    try {
      const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      return (fallback.teams || []).find(t => t.teamId === teamId) || null;
    }
  },

  createTeam: async (payload) => {
    const res = await fetch('/api/v1/support/teams', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(payload)
    });
    if (!res.ok) throw new Error(`Failed to create team: ${res.status}`);
    return await res.json();
  },

  updateTeamStatus: async (teamId, newStatus, reason) => {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/status`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify({ newStatus, reason })
    });
    if (!res.ok) throw new Error(`Failed to update team status: ${res.status}`);
    return await res.json();
  },

  getTeamMembers: async (teamId, status = '') => {
    const qs = status ? `?status=${encodeURIComponent(status)}` : '';
    try {
      const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members${qs}`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      let list = (fallback.memberships || []).filter(m => m.teamId === teamId);
      if (status) list = list.filter(m => m.status === status);
      return list;
    }
  },

  addTeamMember: async (teamId, payload) => {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify(payload)
    });
    if (!res.ok) throw new Error(`Failed to add team member: ${res.status}`);
    return await res.json();
  },

  updateMemberStatus: async (teamId, membershipId, newStatus, reason) => {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members/${encodeURIComponent(membershipId)}/status`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      },
      body: JSON.stringify({ newStatus, reason })
    });
    if (!res.ok) throw new Error(`Failed to update member status: ${res.status}`);
    return await res.json();
  },

  getTeamAuditHistory: async (teamId) => {
    try {
      const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/audit`, {
        headers: {
          'Accept': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
        }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (e) {
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      return (fallback.auditRecords || []).filter(a => a.teamId === teamId);
    }
  }
};

