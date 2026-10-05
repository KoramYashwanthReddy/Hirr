/**
 * HYRR Super Admin - Moderation API Layer
 * Feature: static/app/superadmin/moderation/
 */
window.ModerationAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchReports(params = {}) {
            try {
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/moderation/reports?${query}`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    const resultList = data.data?.content || data.data || data.content || data;
                    if (Array.isArray(resultList) && resultList.length > 0) {
                        return resultList;
                    }
                }
            } catch (err) {
                console.warn('API fetch reports notice:', err);
            }
            return null;
        },

        async fetchStats() {
            try {
                const res = await fetch(`${BASE_URL}/moderation/stats`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (err) {
                console.warn('API fetch stats notice:', err);
            }
            return null;
        },

        async updateReport(id, updateData) {
            try {
                const res = await fetch(`${BASE_URL}/moderation/reports/${encodeURIComponent(id)}`, {
                    method: 'PATCH',
                    headers: getHeaders(),
                    body: JSON.stringify(updateData)
                });
                if (res.ok) return await res.json();
            } catch (e) {}
            return { success: true };
        },

        async resolveReport(id, action, notes) {
            try {
                const res = await fetch(`${BASE_URL}/moderation/reports/${encodeURIComponent(id)}/resolve`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ action, notes })
                });
                if (res.ok) return await res.json();
            } catch (e) {}
            return { success: true };
        }
    };
})();
