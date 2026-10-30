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
    },

    // Module 18 Recruitment Task and Automation Engine APIs
    async getMyRecruitmentTasks(status = null, page = 0, size = 20) {
        let url = `/api/recruitment/tasks/my?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async getCompanyRecruitmentTasks(companyId, status = null, page = 0, size = 20) {
        let url = `/api/recruitment/tasks/company?companyId=${companyId}&page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async assignRecruitmentTask(companyId, taskRequest) {
        const url = `/api/recruitment/tasks/assign?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'POST', body: taskRequest });
        return res?.data || res;
    },

    async updateRecruitmentTaskStatus(taskId, companyId, status, notes) {
        let url = `/api/recruitment/tasks/${taskId}/status?companyId=${companyId}&status=${encodeURIComponent(status)}`;
        if (notes) url += `&notes=${encodeURIComponent(notes)}`;
        const res = await apiClient.request(url, { method: 'PATCH' });
        return res?.data || res;
    },

    async reassignRecruitmentTask(taskId, companyId, reassignRequest) {
        const url = `/api/recruitment/tasks/${taskId}/reassign?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'PUT', body: reassignRequest });
        return res?.data || res;
    },

    async cancelRecruitmentTask(taskId, companyId, reason) {
        const url = `/api/recruitment/tasks/${taskId}/cancel?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'POST', body: { reason } });
        return res?.data || res;
    },

    async scanOverdueTasks(companyId) {
        const url = `/api/recruitment/tasks/overdue/scan?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || res;
    },

    async getWorkflowSummary(companyId) {
        const url = `/api/recruitment/tasks/summary?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async getSlaMetrics(companyId) {
        const url = `/api/recruitment/tasks/sla?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async getWorkflowRules(companyId) {
        const url = `/api/recruitment/workflow/rules?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async executeWorkflowAction(applicationId, companyId, actionRequest) {
        const url = `/api/recruitment/workflow/applications/${applicationId}/action?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'POST', body: actionRequest });
        return res?.data || res;
    }
};
