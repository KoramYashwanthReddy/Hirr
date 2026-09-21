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

    async getAuditAnalytics() {
        return await apiClient.request('/api/admin/applications/analytics', { method: 'GET' });
    },

    async getAdminApplicationFullDetails(id) {
        return await apiClient.request(`/api/admin/applications/${id}/full-details`, { method: 'GET' });
    },

    async advanceAdminApplicationStage(id) {
        return await apiClient.request(`/api/admin/applications/${id}/advance-stage`, { method: 'POST' });
    },

    async rejectAdminApplication(id) {
        return await apiClient.request(`/api/admin/applications/${id}/reject`, { method: 'POST' });
    },

    async addAdminApplicationNote(id, noteText) {
        return await apiClient.request(`/api/admin/applications/${id}/add-note?noteText=${encodeURIComponent(noteText)}`, { method: 'POST' });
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

    async getAutomationStats() {
        return await apiClient.request('/api/admin/automations/stats', { method: 'GET' });
    },

    async createAutomationRule(data) {
        return await apiClient.request('/api/admin/automations', {
            method: 'POST',
            body: data
        });
    },

    async updateAutomationRule(id, data) {
        return await apiClient.request(`/api/admin/automations/${id}`, {
            method: 'PUT',
            body: data
        });
    },

    async toggleAutomationRule(id, enabled) {
        return await apiClient.request(`/api/admin/automations/${id}/${enabled ? 'enable' : 'disable'}`, {
            method: 'POST'
        });
    },

    async toggleAutomationRuleStatus(id) {
        return await apiClient.request(`/api/admin/automations/${id}/toggle`, {
            method: 'POST'
        });
    },

    async deleteAutomationRule(id) {
        return await apiClient.request(`/api/admin/automations/${id}`, {
            method: 'DELETE'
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
    },

    // Audit Logs
    async getAuditLogs(page = 0, size = 50, query = '', action = '', type = '', actor = '') {
        let url = `/api/admin/audit-logs?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        if (action) url += `&action=${encodeURIComponent(action)}`;
        if (type) url += `&type=${encodeURIComponent(type)}`;
        if (actor) url += `&actor=${encodeURIComponent(actor)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getAuditLogStats() {
        return await apiClient.request('/api/admin/audit-logs/stats', { method: 'GET' });
    },

    // API Documentation & Integrations
    async getApiDocumentation(topicKey = 'overview') {
        const key = topicKey || 'overview';
        return await apiClient.request(`/api/v1/superadmin/integrations/docs/${encodeURIComponent(key)}`, { method: 'GET' });
    },

    // System Settings
    async getPlatformSettings() {
        return await apiClient.request('/api/super-admin/settings', { method: 'GET' });
    },

    async updatePlatformSettings(data) {
        return await apiClient.request('/api/super-admin/settings', {
            method: 'PUT',
            body: data
        });
    }
};
