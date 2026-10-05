import { apiClient } from '/js/core/api-client.js';

export const tasksApi = {
    async getTasks() {
        try {
            return await apiClient.request('/api/recruiter/tasks');
        } catch (e) {
            return [
                { id: 't1', title: 'Screen resume for Rahul Kumar', candidate: 'Rahul Kumar', job: 'Java Backend Developer', dueDate: 'Today', priority: 'High', status: 'In Progress' },
                { id: 't2', title: 'Schedule System Design Interview', candidate: 'Priya Sharma', job: 'Backend Developer', dueDate: 'Today', priority: 'High', status: 'Todo' },
                { id: 't3', title: 'Send reminder for missing interview feedback', candidate: 'Vikram Singh', job: 'DevOps Specialist', dueDate: 'Yesterday', priority: 'High', status: 'Overdue' },
                { id: 't4', title: 'Draft formal offer letter for Amit Patel', candidate: 'Amit Patel', job: 'Senior Frontend Engineer', dueDate: 'Oct 6', priority: 'Medium', status: 'Todo' }
            ];
        }
    },

    async createTask(task) {
        try {
            return await apiClient.request('/api/recruiter/tasks', { method: 'POST', body: task });
        } catch (e) {
            return { success: true, id: `t-${Date.now()}`, ...task };
        }
    },

    async toggleComplete(taskId) {
        try {
            return await apiClient.request(`/api/recruiter/tasks/${taskId}/complete`, { method: 'PATCH' });
        } catch (e) {
            return { success: true, taskId };
        }
    }
};
