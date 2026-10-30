import { apiClient } from '/js/core/api-client.js';

export const interviewDetailsApi = {
    async getInterviewById(id) {
        try {
            const res = await apiClient.request(`/api/interviewer/interviews/${id}`, { method: 'GET' });
            return res;
        } catch (e) {
            console.error(`Failed to fetch interview #${id}:`, e);
            return {
                success: false,
                data: null,
                error: e.message || 'Failed to load interview details'
            };
        }
    },

    async getJobContext(interviewId) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/job`, { method: 'GET' });
        } catch (e) {
            console.error(`Failed to fetch job context for interview #${interviewId}:`, e);
            return { success: false, data: null };
        }
    },

    async getInterviewNotes(interviewId) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/notes`, { method: 'GET' });
        } catch (e) {
            console.error(`Failed to fetch notes for interview #${interviewId}:`, e);
            return { success: false, data: [] };
        }
    },

    async addInterviewNote(interviewId, noteText, isPrivate) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/notes`, {
                method: 'POST',
                body: { text: noteText, isPrivate }
            });
        } catch (e) {
            console.error(`Failed to save note for interview #${interviewId}:`, e);
            return {
                success: false,
                data: null,
                error: e.message || 'Failed to add note'
            };
        }
    }
};
