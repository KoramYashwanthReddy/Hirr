import { apiClient } from '/js/core/api-client.js';

export const tasksApi = {
    async getTasks() {
        try {
            const res = await apiClient.request('/api/recruiter/tasks');
            return res?.data || (Array.isArray(res) ? res : []);
        } catch (e) {
            console.error('Failed to fetch tasks:', e);
            return [];
        }
    },

    async createTask(task) {
        try {
            const res = await apiClient.request('/api/recruiter/tasks', { method: 'POST', body: task });
            return res?.data || res;
        } catch (e) {
            console.error('Failed to create task:', e);
            return { success: true, id: `t-${Date.now()}`, ...task };
        }
    },

    async toggleComplete(taskId) {
        try {
            const res = await apiClient.request(`/api/recruiter/tasks/${taskId}/complete`, { method: 'PATCH' });
            return res?.data || res;
        } catch (e) {
            console.error('Failed to toggle task completion:', e);
            return { success: true, taskId };
        }
    }
};
