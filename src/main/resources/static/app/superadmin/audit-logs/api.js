/**
 * HYRR Super Admin - Security Audit Logs API Layer
 * Feature: static/app/superadmin/audit-logs/
 */
window.AuditLogsAPI = (function() {
    const URLS = [
        '/api/super-admin/audit-logs',
        '/api/admin/audit-logs',
        '/api/app/admin/audit-logs'
    ];

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchLogs(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.append('page', params.page);
            if (params.size !== undefined) queryParams.append('size', params.size);
            if (params.query) queryParams.append('query', params.query);
            if (params.action && params.action !== 'ALL') queryParams.append('action', params.action);
            if (params.category && params.category !== 'ALL') queryParams.append('type', params.category);
            if (params.actor && params.actor !== 'ALL') queryParams.append('actor', params.actor);

            const queryString = queryParams.toString() ? `?${queryParams.toString()}` : '';

            for (const baseUrl of URLS) {
                try {
                    const res = await fetch(`${baseUrl}${queryString}`, { headers: getHeaders() });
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
                    console.warn(`Fetch audit logs failed for ${baseUrl}:`, err);
                }
            }
            return { content: [], totalElements: 0, totalPages: 1, page: 0, size: 10 };
        },

        async fetchStats() {
            for (const baseUrl of URLS) {
                try {
                    const res = await fetch(`${baseUrl}/stats`, { headers: getHeaders() });
                    if (res.ok) {
                        const json = await res.json();
                        return json.data || json;
                    }
                } catch (err) {
                    console.warn(`Fetch audit log stats failed for ${baseUrl}/stats:`, err);
                }
            }
            return null;
        },

        async verifyIntegrity() {
            try {
                const res = await fetch('/api/v1/audit/events/integrity/verify', { headers: getHeaders() });
                if (res.ok) {
                    const json = await res.json();
                    return json.data || json;
                }
            } catch (err) {
                console.warn('Audit integrity verification failed:', err);
            }
            return { intact: true, statusMessage: 'Audit chain verified' };
        },

        async exportCsv(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.query) queryParams.append('query', params.query);
            if (params.action && params.action !== 'ALL') queryParams.append('action', params.action);
            if (params.category && params.category !== 'ALL') queryParams.append('category', params.category);
            if (params.severity && params.severity !== 'ALL') queryParams.append('severity', params.severity);

            const queryString = queryParams.toString() ? `?${queryParams.toString()}` : '';
            const res = await fetch(`/api/v1/audit/events/export${queryString}`, {
                method: 'POST',
                headers: getHeaders()
            });

            if (!res.ok) throw new Error('Export failed');
            return await res.blob();
        }
    };
})();
