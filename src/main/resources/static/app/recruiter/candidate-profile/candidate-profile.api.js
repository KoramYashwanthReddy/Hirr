import { apiClient } from '/js/core/api-client.js';

export const candidateProfileApi = {
    async getCandidateProfile(id) {
        try {
            return await apiClient.request(`/api/recruiter/candidates/${id}`);
        } catch (e) {
            return {
                id: id || 'c1',
                name: 'Rahul Kumar',
                title: 'Java Backend Developer',
                exp: '2.4 Years Experience',
                location: 'Hyderabad, India',
                email: 'rahul.kumar@gmail.com',
                phone: '+91 98765 43210',
                skills: ['Java 17', 'Spring Boot 3', 'PostgreSQL', 'Docker', 'Redis', 'REST APIs'],
                summary: 'Backend Engineer with 2+ years of hands-on experience building high-throughput microservices, SQL performance tuning, and Spring Cloud integrations.',
                applications: [
                    { id: 'HIR-10291', job: 'Java Backend Developer', applied: '2026-10-02', stage: 'Technical Interview', status: 'In Progress' }
                ],
                interviews: [
                    { round: 'Technical Round 1', date: '2026-10-04 10:00 AM', interviewer: 'Koram', status: 'Scheduled' }
                ],
                notes: [
                    { date: '2026-10-03', author: 'Koram Yashwanth Reddy', text: 'Performed well on Java stream API questions during screening.' }
                ]
            };
        }
    },

    /**
     * Retrieves professionals similar to this candidate (Module 18).
     */
    async getSimilarCandidates(id, page = 0, size = 5) {
        try {
            const res = await apiClient.request(`/api/v1/recommendations/candidates/${id}/similar?page=${page}&size=${size}`);
            if (res && res.data) return res.data;
            return res;
        } catch (e) {
            console.error(`Failed to load similar candidates for #${id}:`, e);
            return { content: [] };
        }
    }
};
