import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';



export const interviewerApi = {
    async getDashboard(companyId) {
        const url = companyId ? `/api/interviewer/dashboard?companyId=${companyId}` : '/api/interviewer/dashboard';
        return await apiClient.request(url, { method: 'GET' });
    },

    async getSidebarSummary() {
        return await apiClient.request('/api/interviewer/sidebar-summary', { method: 'GET' });
    },

    async getMyInterviews({ page = 0, size = 10, filter = '', status = '', search = '' } = {}) {
        const params = new URLSearchParams();
        params.append('page', String(page));
        params.append('size', String(size));
        if (filter) params.append('filter', filter);
        if (status) params.append('status', status);
        if (search) params.append('search', search);
        return await apiClient.request(`/api/interviewer/interviews?${params.toString()}`, { method: 'GET' });
    },

    async getInterviewDetails(id) {
        return await apiClient.request(`/api/interviewer/interviews/${id}`, { method: 'GET' });
    },

    async getJobContext(id) {
        return await apiClient.request(`/api/interviewer/interviews/${id}/job`, { method: 'GET' });
    },

    async getAssignedCandidates({ page = 0, size = 20, search = '', job = '' } = {}) {
        const params = new URLSearchParams();
        params.append('page', String(page));
        params.append('size', String(size));
        if (search) params.append('search', search);
        if (job) params.append('job', job);
        return await apiClient.request(`/api/interviewer/candidates?${params.toString()}`, { method: 'GET' });
    },

    async getCandidateProfile(id) {
        return await apiClient.request(`/api/interviewer/candidates/${id}`, { method: 'GET' });
    },

    async getEvaluations(tab = 'all') {
        return await apiClient.request(`/api/interviewer/evaluations?tab=${encodeURIComponent(tab)}`, { method: 'GET' });
    },

    async getEvaluationDraft(interviewId) {
        return await apiClient.request(`/api/interviewer/evaluations/${interviewId}/draft`, { method: 'GET' });
    },

    async saveEvaluationDraft(interviewId, draftData) {
        return await apiClient.request(`/api/interviewer/evaluations/${interviewId}/draft`, {
            method: 'POST',
            body: draftData
        });
    },

    async submitEvaluation(interviewId, evaluationData) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, {
            method: 'POST',
            body: evaluationData
        });
    },

    async getEvaluation(interviewId) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, { method: 'GET' });
    },

    async getInterviewNotes(interviewId) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/notes`, { method: 'GET' });
    },

    async addInterviewNote(interviewId, noteData) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/notes`, {
            method: 'POST',
            body: noteData
        });
    }
};

export const authApi = {
    async getOnboardingStatus() {
        try {
            return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
        } catch { return null; }
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};
