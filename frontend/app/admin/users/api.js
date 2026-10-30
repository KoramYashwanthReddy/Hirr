import { apiClient } from '/js/core/api-client.js';

export const adminUsersApi = {
    async getUsers(page = 0, size = 10, query = '') {
        let url = `/api/app/admin/users?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        return await apiClient.request(url, { method: 'GET' });
    },
    async getUserById(id) {
        return await apiClient.request(`/api/app/admin/users/${id}`, { method: 'GET' });
    },
    async getUserDetail(id) {
        return await apiClient.request(`/api/app/admin/users/${id}/detail`, { method: 'GET' });
    },
    async createUser(data) {
        return await apiClient.request('/api/app/admin/users', { method: 'POST', body: data });
    },
    async updateUser(id, data) {
        return await apiClient.request(`/api/app/admin/users/${id}`, { method: 'PUT', body: data });
    },
    async deleteUser(id) {
        return await apiClient.request(`/api/app/admin/users/${id}`, { method: 'DELETE' });
    },
    async restoreUser(id) {
        return await apiClient.request(`/api/app/admin/users/${id}/restore`, { method: 'POST' });
    },
    async purgeUser(id) {
        return await apiClient.request(`/api/app/admin/users/${id}/purge`, { method: 'DELETE' });
    },
    async sendEmail(id, subject, message) {
        return await apiClient.request(`/api/app/admin/users/${id}/send-email`, {
            method: 'POST',
            body: { subject, message }
        });
    },
    async impersonateUser(id) {
        return await apiClient.request(`/api/app/admin/users/${id}/impersonate`, { method: 'POST' });
    },
    async resetPassword(id, password) {
        return await apiClient.request(`/api/app/admin/users/${id}/reset-password`, {
            method: 'POST',
            body: password ? { password } : {}
        });
    },
    async updateStatus(id, active, reason = '') {
        return await apiClient.request(`/api/app/admin/users/${id}/status`, {
            method: 'PUT',
            body: { active, reason }
        });
    },
    async exportUsers(format = 'csv') {
        const token = (typeof localStorage !== 'undefined' && localStorage.getItem('hyrr_auth_token')) || '';
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;
        
        const response = await fetch(`/api/app/admin/users/export?format=${encodeURIComponent(format)}`, {
            method: 'GET',
            headers: headers
        });

        if (!response.ok) {
            throw new Error(`Export failed with status ${response.status}`);
        }

        return await response.blob();
    }
};

if (typeof window !== 'undefined') {
    window.adminUsersApi = adminUsersApi;
}
