import { apiClient } from '/js/core/api-client.js';

export const offerDetailsApi = {
    async getOfferDetails(id) {
        try {
            return await apiClient.request(`/api/recruiter/offers/${id}`);
        } catch (e) {
            return {
                id: id || 'off-101',
                candidate: 'Amit Patel',
                job: 'Senior Frontend Engineer',
                salary: '₹22,00,000 / yr',
                joiningDate: '2026-11-01',
                status: 'Sent to Candidate',
                approvalChain: 'Approved by Hiring Manager & HR',
                benefits: [
                    'Health & Dental Insurance for employee & dependents',
                    'Flexible remote working policy',
                    'Annual learning stipend ₹50,000'
                ]
            };
        }
    }
};
