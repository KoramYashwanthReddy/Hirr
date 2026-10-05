import { apiClient } from '/js/core/api-client.js';

export const interviewDetailsApi = {
    async getInterviewDetails(id) {
        try {
            return await apiClient.request(`/api/recruiter/interviews/${id}`);
        } catch (e) {
            return {
                id: id || 'int-101',
                candidate: 'Rahul Kumar',
                job: 'Java Backend Developer',
                round: 'Technical Round 1',
                interviewer: 'Koram Yashwanth Reddy',
                date: '2026-10-04',
                time: '10:30 AM - 11:15 AM',
                type: 'Video Call (Google Meet)',
                status: 'Scheduled',
                meetingUrl: 'https://meet.google.com/abc-defg-hij',
                agenda: 'Assess core Java 17 features, Spring Boot dependency injection, database queries, and REST API design patterns.',
                feedbackStatus: 'Pending'
            };
        }
    }
};
