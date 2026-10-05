import { apiClient } from '/js/core/api-client.js';

export const applicationDetailsApi = {
    async getApplicationDetails(id) {
        try {
            return await apiClient.request(`/api/recruiter/applications/${id}`);
        } catch (e) {
            return {
                id: id || 'HIR-10291',
                candidate: {
                    id: 'c1',
                    name: 'Rahul Kumar',
                    email: 'rahul.kumar@gmail.com',
                    phone: '+91 98765 43210',
                    location: 'Hyderabad, India',
                    experience: '2.4 Years'
                },
                job: {
                    id: 'JOB-101',
                    title: 'Java Backend Developer',
                    department: 'Engineering'
                },
                stage: 'Technical Interview',
                status: 'Scheduled',
                appliedDate: '2026-10-02',
                screening: {
                    matchScore: '87%',
                    skills: ['Java', 'Spring Boot', 'SQL', 'PostgreSQL'],
                    status: 'Passed',
                    notes: 'Strong core Java fundamentals and database optimization knowledge.'
                },
                timeline: [
                    { stage: 'Applied', date: '2026-10-02 10:15 AM', actor: 'Rahul Kumar', note: 'Application submitted online' },
                    { stage: 'Reviewed', date: '2026-10-02 02:30 PM', actor: 'Koram Yashwanth Reddy', note: 'Resume shortlisted' },
                    { stage: 'Screened', date: '2026-10-03 11:00 AM', actor: 'Koram Yashwanth Reddy', note: 'Initial screening call completed' },
                    { stage: 'Interview Scheduled', date: '2026-10-04 09:00 AM', actor: 'Koram Yashwanth Reddy', note: 'Technical Round scheduled' }
                ]
            };
        }
    }
};
