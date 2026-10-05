/**
 * HYRR Super Admin - Dashboard API Connector
 * Static Location: static/app/superadmin/dashboard/api.js
 */
window.DashboardAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        let token = null;
        try {
            if (window.storage && typeof window.storage.getToken === 'function') {
                token = window.storage.getToken();
            }
        } catch (e) {}

        if (!token) {
            token = localStorage.getItem('hyrr_token') || 
                    localStorage.getItem('hyrr_auth_token') || 
                    localStorage.getItem('hyrr_access_token') || 
                    localStorage.getItem('auth_token') || 
                    localStorage.getItem('token') || 
                    localStorage.getItem('careertrack_token') || 
                    localStorage.getItem('jwt') || 
                    sessionStorage.getItem('token');
        }

        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchDashboardMetrics() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getDashboardMetrics === 'function') {
                    const res = await window.superAdminApi.getDashboardMetrics();
                    return res?.data || res;
                }
                const res = await fetch(`${BASE_URL}/dashboard`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch dashboard metrics`);
                const json = await res.json();
                return json.data || json;
            } catch (err) {
                console.warn('Backend metrics fetch error:', err.message);
                return null;
            }
        },

        async fetchRecentAuditLogs() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getAuditLogs === 'function') {
                    const res = await window.superAdminApi.getAuditLogs(0, 5);
                    return res?.data?.content || res?.data || res?.content || [];
                }
                const res = await fetch(`${BASE_URL}/audit-logs?page=0&size=5`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch audit logs`);
                const json = await res.json();
                return json.data?.content || json.data || [];
            } catch (err) {
                console.warn('Audit logs fetch error:', err.message);
                return null;
            }
        },

        async fetchTopCompanies() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getCompanies === 'function') {
                    const res = await window.superAdminApi.getCompanies(0, 5);
                    return res?.data?.content || res?.data || res?.content || [];
                }
                const res = await fetch(`${BASE_URL}/companies?page=0&size=5`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch top companies`);
                const json = await res.json();
                return json.data?.content || json.data || [];
            } catch (err) {
                console.warn('Companies fetch error:', err.message);
                return null;
            }
        },

        async fetchCompanyStats() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getCompanyStats === 'function') {
                    const res = await window.superAdminApi.getCompanyStats();
                    return res?.data || res;
                }
                const res = await fetch(`${BASE_URL}/companies/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch company stats`);
                const json = await res.json();
                return json.data || json;
            } catch (err) {
                console.warn('Company stats fetch error:', err.message);
                return null;
            }
        },

        async fetchSystemDiagnostics() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getSystemDiagnostics === 'function') {
                    const res = await window.superAdminApi.getSystemDiagnostics();
                    return res?.data || res;
                }
                const res = await fetch(`${BASE_URL}/diagnostics`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch diagnostics`);
                const json = await res.json();
                return json.data || json;
            } catch (err) {
                console.warn('Diagnostics fetch error:', err.message);
                return null;
            }
        }
    };
})();
