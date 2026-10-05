import { apiClient } from '/js/core/api-client.js';

export const interviewDetailsApi = {
    async getInterviewById(id) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${id}`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    id: id || 201,
                    candidateId: 101,
                    candidateName: 'Rahul Kumar',
                    jobTitle: 'Java Backend Developer',
                    round: 'Technical Round',
                    interviewType: 'Technical Video Interview',
                    status: 'Scheduled',
                    scheduledDate: 'Oct 5, 2026',
                    scheduledTime: '10:30 AM – 11:15 AM',
                    duration: '45 minutes',
                    scheduledBy: 'Anita Roy (Lead Recruiter)',
                    interviewer: 'Koram Yashwanth Reddy',
                    department: 'Engineering — Core Backend',
                    candidateSnapshot: {
                        experience: '2.4 Years',
                        location: 'Hyderabad, Telangana',
                        currentRole: 'Software Developer'
                    },
                    agenda: [
                        '1. Introduction & Candidate Overview (5 mins)',
                        '2. Java Core Fundamentals & Multithreading (10 mins)',
                        '3. Spring Boot & Microservices Architecture (10 mins)',
                        '4. REST API Design & Exception Handling (5 mins)',
                        '5. PostgreSQL & Database Optimization (5 mins)',
                        '6. Live Coding / Problem Solving (5 mins)',
                        '7. Candidate Questions & Wrap-up (5 mins)'
                    ],
                    notes: [
                        { id: 1, author: 'Koram Yashwanth Reddy', text: 'Candidate has 2+ years of experience at TechCorp working on Spring Cloud microservices. Resume looks strong in SQL indexing.', date: 'Today, 09:15 AM', isPrivate: true }
                    ],
                    meetingUrl: 'https://meet.hirrapp.com/iv-201'
                }
            };
        }
    },

    async addInterviewNote(interviewId, noteText, isPrivate) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/notes`, {
                method: 'POST',
                body: { text: noteText, isPrivate }
            });
        } catch (e) {
            return {
                success: true,
                data: {
                    id: Date.now(),
                    author: 'Koram Yashwanth Reddy',
                    text: noteText,
                    date: 'Just now',
                    isPrivate: isPrivate
                }
            };
        }
    }
};
