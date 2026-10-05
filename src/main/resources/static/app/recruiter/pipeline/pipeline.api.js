import { apiClient } from '/js/core/api-client.js';

export const pipelineApi = {
    async getPipeline(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/pipeline?${query}`);
        } catch (e) {
            return {
                stages: ['New Applications', 'Screening', 'Shortlisted', 'Interview', 'Offer', 'Hired'],
                candidates: [
                    { id: 'c1', appId: 'HIR-10294', name: 'Sneha Reddy', job: 'QA Engineer', exp: '1.8Y', loc: 'Hyderabad', stage: 'New Applications' },
                    { id: 'c2', appId: 'HIR-10291', name: 'Rahul Kumar', job: 'Java Backend Developer', exp: '2.4Y', loc: 'Hyderabad', stage: 'Screening' },
                    { id: 'c3', appId: 'HIR-10292', name: 'Ananya Verma', job: 'Product Designer', exp: '4.0Y', loc: 'Delhi', stage: 'Shortlisted' },
                    { id: 'c4', appId: 'HIR-10293', name: 'Vikram Singh', job: 'DevOps Specialist', exp: '5.2Y', loc: 'Bangalore', stage: 'Interview', nextEvent: 'Tech Round Oct 5' },
                    { id: 'c5', appId: 'HIR-10295', name: 'Amit Patel', job: 'Senior Frontend Engineer', exp: '6.0Y', loc: 'Mumbai', stage: 'Offer' },
                    { id: 'c6', appId: 'HIR-10296', name: 'Rohan Gupta', job: 'Java Backend Developer', exp: '3.1Y', loc: 'Hyderabad', stage: 'Hired' }
                ]
            };
        }
    },

    async moveCandidateStage(candidateId, newStage) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/move`, { method: 'POST', body: { candidateId, stage: newStage } });
        } catch (e) {
            return { success: true, candidateId, stage: newStage };
        }
    }
};
