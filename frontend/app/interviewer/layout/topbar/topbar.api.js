import { apiClient } from '/js/core/api-client.js';

export const topbarApi = {
    async searchInterviewerScope(query) {
        try {
            return await apiClient.request(`/api/interviewer/search?q=${encodeURIComponent(query)}`, { method: 'GET' });
        } catch (e) {
            // Mock scoped search response for interviewer
            const q = query.toLowerCase();
            const candidates = [
                { type: 'Candidate', title: 'Rahul Kumar', sub: 'Java Backend Developer — Assigned Oct 5', link: '/app/interviewer/candidate-profile/candidate-profile.html?id=101' },
                { type: 'Candidate', title: 'Priya Sharma', sub: 'Backend Developer — System Design Oct 5', link: '/app/interviewer/candidate-profile/candidate-profile.html?id=102' },
                { type: 'Interview', title: 'Technical Round — Rahul Kumar', sub: 'Today, 10:30 AM', link: '/app/interviewer/interview-details/interview-details.html?id=201' },
                { type: 'Evaluation', title: 'Pending Evaluation — Priya Sharma', sub: 'Backend System Design', link: '/app/interviewer/evaluation-form/evaluation-form.html?id=202' }
            ];
            return {
                success: true,
                data: candidates.filter(c => c.title.toLowerCase().includes(q) || c.sub.toLowerCase().includes(q) || c.type.toLowerCase().includes(q))
            };
        }
    }
};
