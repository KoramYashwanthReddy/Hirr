(() => {
  const token = () => localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
  async function request(path, options = {}) {
    const headers = {'Content-Type': 'application/json', ...(options.headers || {})};
    const t = token(); if (t) headers.Authorization = `Bearer ${t}`;
    const response = await fetch(`/api/webhooks${path}`, {...options, headers});
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || 'Webhook request failed');
    return body.data;
  }
  window.WebhookAPI = {
    catalog: () => request('/events'), list: (page = 0) => request(`?page=${page}&size=50`),
    create: value => request('', {method:'POST', body: JSON.stringify(value)}),
    update: (id, value) => request(`/${id}`, {method:'PUT', body: JSON.stringify(value)}),
    activate: id => request(`/${id}/activate`, {method:'POST'}),
    disable: id => request(`/${id}/disable`, {method:'POST'}),
    rotate: id => request(`/${id}/rotate-secret`, {method:'POST'}),
    archive: id => request(`/${id}`, {method:'DELETE'}),
    deliveries: id => request(`/${id}/deliveries?page=0&size=50`),
    failed: id => request(`/${id}/recovery/failed?page=0&size=50`),
    recoveryHistory: id => request(`/${id}/recovery/history?page=0&size=50`),
    replay: (id, deliveryId) => request(`/${id}/recovery/${encodeURIComponent(deliveryId)}/replay`, {method:'POST'})
  };
})();
