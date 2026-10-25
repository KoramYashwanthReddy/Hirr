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
            console.warn('Falling back to local pipeline data due to error:', e.message);
            return {
                stages: ['Applied', 'Screening', 'Shortlisted', 'Interview', 'Offer', 'Hired'],
                candidates: [
                    { id: 101, appId: 'HIR-101', name: 'Sneha Reddy', job: 'QA Engineer', experience: '1.8Y', location: 'Hyderabad', stage: 'Applied' },
                    { id: 102, appId: 'HIR-102', name: 'Rahul Kumar', job: 'Java Backend Developer', experience: '2.4Y', location: 'Hyderabad', stage: 'Screening' },
                    { id: 103, appId: 'HIR-103', name: 'Ananya Verma', job: 'Product Designer', experience: '4.0Y', location: 'Delhi', stage: 'Shortlisted' },
                    { id: 104, appId: 'HIR-104', name: 'Vikram Singh', job: 'DevOps Specialist', experience: '5.2Y', location: 'Bangalore', stage: 'Interview', interviewStatus: 'SCHEDULED' },
                    { id: 105, appId: 'HIR-105', name: 'Amit Patel', job: 'Senior Frontend Engineer', experience: '6.0Y', location: 'Mumbai', stage: 'Offer' },
                    { id: 106, appId: 'HIR-106', name: 'Rohan Gupta', job: 'Java Backend Developer', experience: '3.1Y', location: 'Hyderabad', stage: 'Hired' }
                ],
                columns: []
            };
        }
    },

    async moveCandidateStage(applicationId, newStage, reason = '', notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/move`, {
                method: 'POST',
                body: { applicationId, toStage: newStage, reason, notes }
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
