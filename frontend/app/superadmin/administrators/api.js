/**
 * HYRR Super Admin - Administrators API Layer
 * Feature: static/app/superadmin/administrators/
 */
window.AdministratorsAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchAdministrators(params = {}) {
            try {
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/admins?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch administrators');
                const data = await res.json();
                const payload = data.data || data;
                if (payload && Array.isArray(payload.content)) return payload.content;
                if (Array.isArray(payload)) return payload;
                return [];
            } catch (err) {
                console.warn('Administrators API fetch notice:', err);
                return null;
            }
        },

        async createAdministrator(adminData) {
            const res = await fetch(`${BASE_URL}/admins`, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify(adminData)
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.message || 'Failed to create administrator');
            }
            return await res.json();
        },

        async updateAdministrator(id, adminData) {
            let res = await fetch(`${BASE_URL}/admins/${id}`, {
                method: 'PUT',
                headers: getHeaders(),
                body: JSON.stringify(adminData)
            });
            if (!res.ok) {
                res = await fetch(`${BASE_URL}/users/${id}`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(adminData)
                });
            }
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.message || 'Failed to update administrator');
            }
            return await res.json();
        },

        async toggleAdminStatus(id, newStatus) {
            const res = await fetch(`${BASE_URL}/admins/${id}/status`, {
                method: 'PATCH',
                headers: getHeaders(),
                body: JSON.stringify({ status: newStatus, resolvedStatus: newStatus })
            });
            if (!res.ok) {
                const res2 = await fetch(`${BASE_URL}/users/${id}/status`, {
                    method: 'PATCH',
                    headers: getHeaders(),
                    body: JSON.stringify({ status: newStatus, resolvedStatus: newStatus })
                });
                if (!res2.ok) throw new Error('Failed to update admin status');
                return await res2.json();
            }
            return await res.json();
        },

        async deleteAdmin(id) {
            const res = await fetch(`${BASE_URL}/admins/${id}`, {
                method: 'DELETE',
                headers: getHeaders()
            });
            if (!res.ok) throw new Error('Failed to delete administrator');
            return await res.json();
        },

        async fetchRecentActivity() {
            try {
                const res = await fetch(`${BASE_URL}/audit-logs?size=6`, { headers: getHeaders() });
                if (!res.ok) return [];
                const data = await res.json();
                const payload = data.data || data;
                if (payload && Array.isArray(payload.content)) return payload.content;
                if (Array.isArray(payload)) return payload;
                return [];
            } catch (err) {
                console.warn('Audit logs fetch notice:', err);
                return [];
            }
        },

        async checkEmailExists(email) {
            try {
                const res = await fetch(`${BASE_URL}/users/check-email?email=${encodeURIComponent(email)}`, { headers: getHeaders() });
                if (!res.ok) return false;
                const data = await res.json();
                return data?.data?.exists || false;
            } catch (err) {
                console.warn('Check email notice:', err);
                return false;
            }
        }
    };
})();
