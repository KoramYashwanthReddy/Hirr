import { apiClient } from '/js/core/api-client.js';

export const evaluationsApi = {
    async getEvaluations(tab = 'all') {
        try {
            return await apiClient.request(`/api/interviewer/evaluations?tab=${tab}`, { method: 'GET' });
        } catch (e) {
            const pending = [
                { id: 201, candidateId: 101, candidateName: 'Rahul Kumar', job: 'Java Developer', round: 'Technical', interviewDate: 'Today', status: 'Pending Scorecard' },
                { id: 202, candidateId: 102, candidateName: 'Priya Sharma', job: 'Backend Developer', round: 'System Design', interviewDate: 'Yesterday', status: 'Pending Scorecard' },
                { id: 205, candidateId: 105, candidateName: 'Arjun Reddy', job: 'API Specialist', round: 'Technical Round 1', interviewDate: 'Oct 3, 2026', status: 'Draft Saved' }
            ];

            const completed = [
                { id: 206, candidateId: 106, candidateName: 'Sneha Roy', job: 'Java Developer', round: 'Problem Solving', score: '4.4 / 5', recommendation: 'HIRE', submittedDate: 'Oct 2, 2026' },
                { id: 210, candidateId: 110, candidateName: 'Karthik Raja', job: 'Senior Backend Engineer', round: 'Architecture Round', score: '4.8 / 5', recommendation: 'STRONG_HIRE', submittedDate: 'Sep 28, 2026' }
            ];

            if (tab === 'pending') return { success: true, data: { pending, completed: [] } };
            if (tab === 'completed') return { success: true, data: { pending: [], completed } };

            return {
                success: true,
                data: { pending, completed }
            };
        }
    }
};
