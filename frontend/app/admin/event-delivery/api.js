export const ReliableDeliveryCenterAPI = {
  getSummary: async () => {
    const res = await fetch('/api/v1/support/delivery/summary', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch delivery summary: ${res.status}`);
    return res.json();
  },

  getOutboxEvents: async (status = '', eventType = '', tenantId = '') => {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (eventType) params.append('eventType', eventType);
    if (tenantId) params.append('tenantId', tenantId);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/delivery/outbox${qs}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch outbox events: ${res.status}`);
    return res.json();
  },

  getOutboxEventById: async (eventId) => {
    const res = await fetch(`/api/v1/support/delivery/outbox/${encodeURIComponent(eventId)}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch outbox event ${eventId}: ${res.status}`);
    return res.json();
  },

  getConsumerInboxRecords: async (consumerName = '', status = '') => {
    const params = new URLSearchParams();
    if (consumerName) params.append('consumerName', consumerName);
    if (status) params.append('status', status);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/delivery/inbox${qs}`, {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch consumer inbox: ${res.status}`);
    return res.json();
  },

  getDeliveryFailures: async () => {
    const res = await fetch('/api/v1/support/delivery/failures', {
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to fetch delivery failures: ${res.status}`);
    return res.json();
  },

  retryOutboxEvent: async (eventId) => {
    const res = await fetch(`/api/v1/support/delivery/retry/${encodeURIComponent(eventId)}`, {
      method: 'POST',
      headers: {
        'Accept': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token') || ''}`
      }
    });
    if (!res.ok) throw new Error(`Failed to trigger retry for ${eventId}: ${res.status}`);
    return res.json();
  }
};

