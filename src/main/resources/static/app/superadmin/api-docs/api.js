/**
 * HYRR Super Admin - API Documentation API Layer
 * Feature: static/app/superadmin/api-docs/
 */
window.ApiDocsAPI = (function() {
    const BASE_URL = '/api/super-admin/docs';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchEndpoints(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.append('page', params.page);
            if (params.size !== undefined) queryParams.append('size', params.size);
            if (params.query) queryParams.append('query', params.query);
            if (params.method && params.method !== 'ALL') queryParams.append('method', params.method);
            if (params.resource && params.resource !== 'ALL') queryParams.append('resource', params.resource);
            if (params.auth && params.auth !== 'ALL') queryParams.append('auth', params.auth);

            const queryString = queryParams.toString() ? `?${queryParams.toString()}` : '';

            try {
                const res = await fetch(`${BASE_URL}${queryString}`, { headers: getHeaders() });
                if (res.ok) {
                    const json = await res.json();
                    const pageData = json.data || json;
                    return {
                        content: pageData.content || (Array.isArray(pageData) ? pageData : []),
                        totalElements: pageData.totalElements !== undefined ? pageData.totalElements : (pageData.content ? pageData.content.length : 0),
                        totalPages: pageData.totalPages !== undefined ? pageData.totalPages : 1,
                        page: pageData.page !== undefined ? pageData.page : (params.page || 0),
                        size: pageData.size !== undefined ? pageData.size : (params.size || 10)
                    };
                }
            } catch (err) {
                console.warn('Fetch API endpoints failed:', err);
            }
            return { content: [], totalElements: 0, totalPages: 1, page: 0, size: 10 };
        },

        async fetchStats() {
            try {
                const res = await fetch(`${BASE_URL}/stats`, { headers: getHeaders() });
                if (res.ok) {
                    const json = await res.json();
                    return json.data || json;
                }
            } catch (err) {
                console.warn('Fetch API docs stats failed:', err);
            }
            return null;
        },

        async fetchRecentActivity() {
            try {
                const res = await fetch(`${BASE_URL}/activity`, { headers: getHeaders() });
                if (res.ok) {
                    const json = await res.json();
                    return json.data || [];
                }
            } catch (err) {
                console.warn('Fetch recent API activity failed:', err);
            }
            return [];
        }
    };
})();
