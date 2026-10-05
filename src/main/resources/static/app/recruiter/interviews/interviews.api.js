import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    async getInterviews(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/interviews?${query}`);
        } catch (e) {
            return [
                { id: 'int-101', candidate: 'Rahul Kumar', job: 'Java Backend Developer', round: 'Technical Round 1', interviewer: 'Koram Yashwanth Reddy', date: '2026-10-04', time: '10:00 AM - 11:00 AM', type: 'Video', status: 'Scheduled' },
                { id: 'int-102', candidate: 'Priya Sharma', job: 'Backend Developer', round: 'System Design', interviewer: 'Anand Kumar', date: '2026-10-04', time: '11:30 AM - 12:30 PM', type: 'Video', status: 'Scheduled' },
                { id: 'int-103', candidate: 'Amit Patel', job: 'Senior Frontend Engineer', round: 'Culture Fit', interviewer: 'Suresh Raina', date: '2026-10-05', time: '02:00 PM - 03:00 PM', type: 'Phone', status: 'Needs Scheduling' },
                { id: 'int-104', candidate: 'Vikram Singh', job: 'DevOps Specialist', round: 'Technical Round 2', interviewer: 'Koram Yashwanth Reddy', date: '2026-10-03', time: '04:00 PM - 05:00 PM', type: 'Video', status: 'Completed' }
            ];
        }
    }
};
