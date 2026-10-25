import { apiClient } from '/js/core/api-client.js';

export const applicationDetailsApi = {
    async getApplicationDetails(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/applications/${id}`);
            return (res && res.data) ? res.data : res;
        } catch (e) {
            console.warn('Falling back to local application details data:', e);
            return {
                id: id || 101,
                applicantName: 'Rahul Kumar',
                applicantEmail: 'rahul.kumar@gmail.com',
                location: 'Hyderabad, India',
                experienceYears: '2.4 Years',
                jobTitle: 'Java Backend Developer',
                department: 'Engineering',
                stage: 'Interview',
                status: 'INTERVIEW',
                appliedDate: '2026-10-02',
                aiFitScore: 87,
                skills: ['Java', 'Spring Boot', 'SQL', 'PostgreSQL'],
                notes: 'Strong core Java fundamentals and database optimization knowledge.'
            };
        }
    },

    async getStatusHistory(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/applications/${id}/history`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            return [];
        }
    },

    async getEvaluations(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${id}/evaluations`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            return [];
        }
    },

    async submitEvaluation(id, evaluation) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${id}/evaluations`, {
                method: 'POST',
                body: evaluation
            });
        } catch (e) {
            console.error('Error submitting evaluation:', e);
            throw e;
        }
    }
};
