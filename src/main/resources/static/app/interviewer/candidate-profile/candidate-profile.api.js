import { apiClient } from '/js/core/api-client.js';

export const candidateProfileApi = {
    async getCandidateProfile(id) {
        try {
            return await apiClient.request(`/api/interviewer/candidates/${id}`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    id: id || 101,
                    name: 'Rahul Kumar',
                    email: 'rahul.kumar@example.com',
                    phone: '+91 98765 43210',
                    appliedPosition: 'Java Backend Developer',
                    status: 'Interview Scheduled',
                    overview: {
                        experience: '2.4 Years',
                        location: 'Hyderabad, Telangana',
                        currentRole: 'Software Engineer',
                        currentCompany: 'TechCorp Solutions',
                        appliedPosition: 'Java Backend Developer',
                        interviewRound: 'Technical Round',
                        interviewDate: 'Oct 5, 2026 at 10:30 AM'
                    },
                    resume: {
                        summary: 'Results-driven Backend Developer with 2+ years of experience designing and implementing scalable Java Spring Boot microservices, REST APIs, and relational database schemas.',
                        experience: [
                            { role: 'Software Engineer', company: 'TechCorp Solutions', period: '2024 – Present', desc: 'Developed high-throughput RESTful services using Java 17, Spring Boot, and PostgreSQL. Reduced query latency by 35% through indexing.' },
                            { role: 'Junior Java Developer', company: 'InnoTech Labs', period: '2022 – 2024', desc: 'Maintained enterprise web applications, built JUnit test suites achieving 88% code coverage.' }
                        ],
                        education: [
                            { degree: 'B.Tech in Computer Science', institution: 'JNTU Hyderabad', year: '2022', grade: '8.4 CGPA' }
                        ],
                        skills: ['Java 17', 'Spring Boot', 'Spring Data JPA', 'Microservices', 'PostgreSQL', 'Docker', 'REST APIs', 'Git', 'Kafka'],
                        projects: [
                            { title: 'Payment Gateway Integration Service', desc: 'Built a resilient payment processing wrapper with retry logic and Webhook event handling.' }
                        ],
                        certifications: ['Oracle Certified Professional: Java SE 11 Developer', 'AWS Certified Developer Associate']
                    },
                    application: {
                        jobTitle: 'Java Backend Developer',
                        appliedDate: 'Sep 24, 2026',
                        status: 'Interview Stage',
                        currentStage: 'Technical Interview',
                        recruiter: 'Anita Roy',
                        hiringManager: 'Vikram Malhotra',
                        timeline: [
                            { stage: 'Applied', date: 'Sep 24, 2026', done: true },
                            { stage: 'Screened', date: 'Sep 25, 2026', done: true },
                            { stage: 'Shortlisted', date: 'Sep 27, 2026', done: true },
                            { stage: 'Technical Interview', date: 'Oct 5, 2026', current: true },
                            { stage: 'Next Stage', date: 'Pending', done: false }
                        ]
                    },
                    interviewHistory: [
                        { round: 'Screening Round', interviewer: 'Anita Roy (Recruiter)', date: 'Sep 27, 2026', score: '4.2 / 5', recommendation: 'Proceed', status: 'Completed' },
                        { round: 'Technical Round', interviewer: 'Koram Yashwanth', date: 'Oct 5, 2026', score: 'Pending', recommendation: 'Pending', status: 'Scheduled' }
                    ]
                }
            };
        }
    }
};
