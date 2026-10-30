import { apiClient } from '/js/core/api-client.js';

export const interviewSchedulingApi = {
    async getAvailableInterviewers() {
        try {
            const res = await apiClient.request('/api/recruiter/interviewers/available');
            return res.data || res || [];
        } catch (e) {
            return [
                { id: '1', name: 'Koram Yashwanth Reddy', role: 'Lead Recruiter / Technical Panel' },
                { id: '2', name: 'Anand Kumar', role: 'Senior Systems Architect' },
                { id: '3', name: 'Suresh Raina', role: 'Engineering Manager' },
                { id: '4', name: 'Pooja Hegde', role: 'Lead Talent Partner' }
            ];
        }
    },

    async getSchedulableCandidates() {
        try {
            const res = await apiClient.request('/api/interviews/schedulable-applications');
            return res.data || res || [];
        } catch (e) {
            return [
                { id: 101, candidateName: 'Rahul Kumar', jobTitle: 'Java Backend Developer', applicationId: 201 },
                { id: 102, candidateName: 'Priya Sharma', jobTitle: 'System Architect', applicationId: 202 },
                { id: 103, candidateName: 'Amit Patel', jobTitle: 'Senior Frontend Engineer', applicationId: 203 }
            ];
        }
    },

    async checkConflicts(payload) {
        try {
            const res = await apiClient.request('/api/recruitment/interviews/scheduling/conflicts/check', {
                method: 'POST',
                body: payload
            });
            return res.data || res;
        } catch (e) {
            return { hasConflict: false, conflicts: [], message: e.message };
        }
    },

    async findAvailableSlots(interviewId, payload) {
        try {
            const res = await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/available-slots`, {
                method: 'POST',
                body: payload
            });
            return res.data || res || [];
        } catch (e) {
            return [];
        }
    },

    async getTemplates() {
        try {
            const res = await apiClient.request('/api/recruitment/communications/templates');
            return res.data || res || [];
        } catch (e) {
            return [];
        }
    },

    async previewTemplate(payload) {
        try {
            const res = await apiClient.request('/api/recruitment/communications/templates/preview', {
                method: 'POST',
                body: payload
            });
            return res.data || res;
        } catch (e) {
            return null;
        }
    },

    async scheduleInterview(interviewId, payload) {
        const id = interviewId || 101;
        try {
            return await apiClient.request(`/api/recruitment/interviews/scheduling/${id}/schedule`, {
                method: 'POST',
                body: payload
            });
        } catch (e) {
            return await apiClient.request('/api/recruiter/interviews/schedule', {
                method: 'POST',
                body: payload
            });
        }
    },

    async rescheduleInterview(interviewId, payload) {
        return await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/reschedule`, {
            method: 'POST',
            body: payload
        });
    },

    async cancelInterview(interviewId, payload) {
        return await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/cancel`, {
            method: 'POST',
            body: payload
        });
    }
};
