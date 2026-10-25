import { apiClient } from '/js/core/api-client.js';

function cmGetAuthToken() {
    return localStorage.getItem('hyrr_auth_token') || 
           localStorage.getItem('auth_token') || 
           localStorage.getItem('token') || 
           localStorage.getItem('careertrack_token') || 
           sessionStorage.getItem('token') || 
           sessionStorage.getItem('careertrack_token') || '';
}

export const adminCompaniesApi = {
    async getCompanies(size = 1000) {
        const token = cmGetAuthToken();
        const headers = { 'Content-Type': 'application/json' };
        if (token) headers['Authorization'] = `Bearer ${token}`;

        try {
            let res = await fetch(`/api/app/admin/companies?size=${size}`, { headers });
            if (!res.ok) {
                res = await fetch(`/api/super-admin/companies?size=${size}`, { headers });
            }
            if (res.ok) {
                return await res.json();
            }
            return { success: true, data: { content: [] } };
        } catch (e) {
            console.error('Error fetching companies API:', e);
            return { success: true, data: { content: [] } };
        }
        }
        return null;
    },

    async getStats() {
        const token = cmGetAuthToken();
        const headers = { 'Content-Type': 'application/json' };
        if (token) headers['Authorization'] = `Bearer ${token}`;

        try {
            let res = await fetch('/api/super-admin/companies/stats', { headers });
            if (!res.ok) {
                res = await fetch('/api/app/admin/companies/stats', { headers });
            }
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('Could not fetch company stats from API:', e);
        }
        return null;
    },

    async createCompany(formData) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;

        let res = await fetch('/api/super-admin/companies', {
            method: 'POST',
            headers: headers,
            body: formData
        });

        if (!res.ok) {
            res = await fetch('/api/app/admin/companies', {
                method: 'POST',
                headers: headers,
                body: formData
            });
        }

        if (res.ok) {
            return await res.json();
        }
        throw new Error(`Failed to create company (HTTP ${res.status})`);
    },

    async getTeam(dbId) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${dbId}/team`, { headers });
        if (res.ok) return await res.json();
        return null;
    },

    async getJobs(dbId) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${dbId}/jobs`, { headers });
        if (res.ok) return await res.json();
        return null;
    },

    async getActivity(dbId) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${dbId}/activity`, { headers });
        if (res.ok) return await res.json();
        return null;
    },

    async deleteCompany(id) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${id}`, { method: 'DELETE', headers });
        if (res.ok) return await res.json();
        throw new Error(`Failed to delete company (HTTP ${res.status})`);
    },

    async restoreCompany(id) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${id}/restore`, { method: 'POST', headers });
        if (res.ok) return await res.json();
        throw new Error(`Failed to restore company (HTTP ${res.status})`);
    },

    async purgeCompany(id) {
        const token = cmGetAuthToken();
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(`/api/app/admin/companies/${id}/purge`, { method: 'DELETE', headers });
        if (res.ok) return await res.json();
        throw new Error(`Failed to purge company (HTTP ${res.status})`);
    }
};

if (typeof window !== 'undefined') {
    window.adminCompaniesApi = adminCompaniesApi;
}
