import { apiClient } from '/js/core/api-client.js';

export const screeningApi = {
    async getScreeningQueue(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/screening?${query}`);
        } catch (e) {
            return [
                {
                    id: 'scr-1',
                    appId: 'HIR-10291',
                    candidateName: 'Rahul Kumar',
                    jobTitle: 'Java Backend Developer',
                    exp: '2.4 Years',
                    location: 'Hyderabad',
                    skills: ['Java', 'Spring Boot', 'SQL', 'PostgreSQL'],
                    matchScore: 87,
                    appliedDate: '2026-10-02'
                },
                {
                    id: 'scr-2',
                    appId: 'HIR-10294',
                    candidateName: 'Sneha Reddy',
                    jobTitle: 'QA Automation Engineer',
                    exp: '1.8 Years',
                    location: 'Hyderabad',
                    skills: ['Selenium', 'Java', 'TestNG', 'API Testing'],
                    matchScore: 79,
                    appliedDate: '2026-09-28'
                }
            ];
        }
    },

    async submitScreening(data) {
        try {
            return await apiClient.request('/api/recruiter/screening/submit', { method: 'POST', body: data });
        } catch (e) {
            return { success: true, ...data };
        }
    }
};
