import { apiClient } from '/js/core/api-client.js';

export const pipelineApi = {
    async getPipeline(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruiter/pipeline/board?${query}`);
            const data = (res && res.data) ? res.data : res;
            if (data && Array.isArray(data.stages)) {
                return data;
            }
            throw new Error('Invalid pipeline board format');
        } catch (e) {
            console.error('Failed to load recruitment pipeline board from server:', e);
            throw e;
        }
    },

    async moveCandidateStage(applicationId, newStage, reason = '', notes = '', expectedVersion = null) {
        try {
            const body = { applicationId, toStage: newStage, reason, notes };
            if (expectedVersion !== null && expectedVersion !== undefined && expectedVersion !== '') {
                body.expectedVersion = Number(expectedVersion);
            }
            return await apiClient.request(`/api/recruiter/pipeline/move`, {
                method: 'POST',
                body
            });
        } catch (e) {
            console.error('Error moving application stage:', e);
            throw e;
        }
    },

    async assignRecruiter(applicationId, recruiterUserId, notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/assign`, {
                method: 'POST',
                body: { recruiterUserId, notes }
            });
        } catch (e) {
            console.error('Error assigning recruiter:', e);
            throw e;
        }
    },

    async getEvaluations(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/evaluations`);
            return (res && res.data) ? res.data : res;
        } catch (e) {
            return [];
        }
    },

    async addEvaluation(applicationId, evaluation) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/evaluations`, {
                method: 'POST',
                body: evaluation
            });
        } catch (e) {
            console.error('Error submitting candidate evaluation:', e);
            throw e;
        }
    }
};
