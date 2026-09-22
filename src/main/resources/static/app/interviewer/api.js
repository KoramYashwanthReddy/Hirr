import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';



export const interviewerApi = {
    async getDashboard() {
        return await apiClient.request('/api/interviewer/dashboard', { method: 'GET' });
    },

    async getMyInterviews(page = 0, size = 10) {
        return await apiClient.request(`/api/interviewer/interviews?page=${page}&size=${size}`, { method: 'GET' });
    },

    async getInterviewDetails(id) {
        return await apiClient.request(`/api/interviewer/interviews/${id}`, { method: 'GET' });
    },

    async submitEvaluation(interviewId, evaluationData) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, {
            method: 'POST',
            body: evaluationData
        });
    },

    async getEvaluation(interviewId) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, { method: 'GET' });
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
