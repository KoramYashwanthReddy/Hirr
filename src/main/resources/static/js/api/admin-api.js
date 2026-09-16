import { apiClient } from '../core/api-client.js';

export const adminApi = {
    // Dashboard Stats Aggregator
    async getDashboardStats() {
        return await apiClient.request('/api/admin/dashboard/stats', { method: 'GET' });
    },

    // User Management
    async getUsers(page = 0, size = 10, query = '') {
        let url = `/api/admin/users?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getUserById(id) {
        return await apiClient.request(`/api/admin/users/${id}`, { method: 'GET' });
    },

    async getUserDetail(id) {
        return await apiClient.request(`/api/admin/users/${id}/detail`, { method: 'GET' });
    },

    async createUser(data) {
        return await apiClient.request('/api/admin/users', {
            method: 'POST',
            body: data
        });
    },

    async updateUser(id, data) {
        return await apiClient.request(`/api/admin/users/${id}`, {
            method: 'PUT',
            body: data
        });
    },

    async updateUserStatus(id, active) {
        return await apiClient.request(`/api/admin/users/${id}/status`, {
            method: 'PUT',
            body: { active }
        });
    },

    async updateUserRole(id, role) {
        return await apiClient.request(`/api/admin/users/${id}/role`, {
            method: 'PATCH',
            body: { role }
        });
    },

    async resetUserPassword(id, password = '') {
        return await apiClient.request(`/api/admin/users/${id}/reset-password`, {
            method: 'POST',
            body: { password }
        });
    },

    async sendUserEmail(id, subject, message) {
        return await apiClient.request(`/api/admin/users/${id}/send-email`, {
            method: 'POST',
            body: { subject, message }
        });
    },

    async deleteUser(id) {
        return await apiClient.request(`/api/admin/users/${id}`, {
            method: 'DELETE'
        });
    },

    // Applications Audit
    async getAdminApplications(page = 0, size = 10, status = '') {
        let url = `/api/admin/applications?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getAdminPipeline() {
        return await apiClient.request('/api/admin/applications/pipeline', { method: 'GET' });
    },

    async getAdminApplicationStats() {
        return await apiClient.request('/api/admin/applications/summary', { method: 'GET' });
    },

    // Interviews Audit
    async getAdminInterviews(page = 0, size = 10) {
        return await apiClient.request(`/api/admin/interviews?page=${page}&size=${size}`, { method: 'GET' });
    },

    async getAdminInterviewStats() {
        return await apiClient.request('/api/admin/interviews/summary', { method: 'GET' });
    },

    // Automation Rules Engine
    async getAutomationRules() {
        return await apiClient.request('/api/admin/automations', { method: 'GET' });
    },

    async createAutomationRule(data) {
        return await apiClient.request('/api/admin/automations', {
            method: 'POST',
            body: data
        });
    },

    async toggleAutomationRule(id, enabled) {
        return await apiClient.request(`/api/admin/automations/${id}/${enabled ? 'enable' : 'disable'}`, {
            method: 'POST'
        });
    },

    async retryAutomationExecution(id) {
        return await apiClient.request(`/api/admin/automations/executions/${id}/retry`, {
            method: 'POST'
        });
    },

    async getAutomationRuleLogs(status = '') {
        let url = '/api/admin/automations/executions';
        if (status) url += `?status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    // System Health & Actuator
    async getSystemHealth() {
        return await apiClient.request('/actuator/health', { method: 'GET' });
    },

    async getSystemInfo() {
        return await apiClient.request('/actuator/info', { method: 'GET' });
    }
};
