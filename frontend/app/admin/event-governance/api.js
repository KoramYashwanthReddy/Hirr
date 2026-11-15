export const EventGovernanceCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/events/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch event governance summary: ${res.status}`);
    return res.json();
  },

  getAllEvents: async (domain = '') => {
    const url = domain ? `/api/v1/support/events?domain=${encodeURIComponent(domain)}` : '/api/v1/support/events';
    const res = await fetch(url, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch events: ${res.status}`);
    return res.json();
  },

  getEventByCode: async (code) => {
    const res = await fetch(`/api/v1/support/events/${encodeURIComponent(code)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch event ${code}: ${res.status}`);
    return res.json();
  },

  validateEventGovernance: async () => {
    const res = await fetch('/api/v1/support/events/validate', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to validate event governance: ${res.status}`);
    return res.json();
  },

  checkEventCompatibility: async (type) => {
    const res = await fetch(`/api/v1/support/events/${encodeURIComponent(type)}/compatibility`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to check event compatibility for ${type}: ${res.status}`);
    return res.json();
  }
};

