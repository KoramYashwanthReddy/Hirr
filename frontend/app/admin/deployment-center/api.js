export const DeploymentManagementCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/deployment/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch deployment summary: ${res.status}`);
    return res.json();
  },

  getAllDeployableUnits: async () => {
    const res = await fetch('/api/v1/support/deployment/units', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch deployable units: ${res.status}`);
    return res.json();
  },

  getDeployableUnitById: async (id) => {
    const res = await fetch(`/api/v1/support/deployment/units/${encodeURIComponent(id)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch deployable unit ${id}: ${res.status}`);
    return res.json();
  },

  getInfrastructureDependencies: async () => {
    const res = await fetch('/api/v1/support/deployment/infrastructure', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch infrastructure dependencies: ${res.status}`);
    return res.json();
  },

  getEnvironments: async () => {
    const res = await fetch('/api/v1/support/deployment/environments', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch environments: ${res.status}`);
    return res.json();
  },

  validateDeploymentConfiguration: async () => {
    const res = await fetch('/api/v1/support/deployment/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate deployment configuration: ${res.status}`);
    return res.json();
  }
};

