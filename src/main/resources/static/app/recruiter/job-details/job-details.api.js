import { apiClient } from '/js/core/api-client.js';

export const jobDetailsApi = {
    async getJobDetails(id) {
        try {
            return await apiClient.request(`/api/recruiter/jobs/${id}`);
        } catch (e) {
            return {
                id: id || 'JOB-101',
                title: 'Java Backend Developer',
                department: 'Engineering',
                location: 'Hyderabad',
                type: 'Full-time',
                status: 'Active',
                created: '2026-09-15',
                hiringManager: 'Rajesh Varma',
                assignedRecruiter: 'Koram Yashwanth Reddy',
                description: 'We are seeking an experienced Java Backend Developer to build scalable enterprise APIs, microservices, and high-performance databases for HirrApp platform.',
                requirements: [
                    '3+ years Java, Spring Boot, Hibernate experience',
                    'Strong REST API design and PostgreSQL database skills',
                    'Experience with Docker, Microservices, and Redis caching',
                    'Solid understanding of authentication protocols and Git workflows'
                ],
                stats: {
                    totalApplications: 42,
                    screening: 14,
                    interviewing: 6,
                    offered: 2,
                    hired: 1
                },
                hiringTeam: [
                    { name: 'Koram Yashwanth Reddy', role: 'Lead Recruiter' },
                    { name: 'Rajesh Varma', role: 'Hiring Manager' },
                    { name: 'Anand Kumar', role: 'Technical Interviewer' }
                ]
            };
        }
    }
};
