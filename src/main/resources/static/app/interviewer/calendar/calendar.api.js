import { apiClient } from '/js/core/api-client.js';

export const calendarApi = {
    async getCalendarEvents(view = 'month', date = '2026-10-01') {
        try {
            return await apiClient.request(`/api/interviewer/calendar?view=${view}&date=${date}`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: [
                    { id: 201, candidateId: 101, candidateName: 'Rahul Kumar', position: 'Java Backend Developer', round: 'Technical Round', date: '2026-10-05', time: '10:30 AM', duration: '45m', type: 'Video', status: 'Upcoming' },
                    { id: 202, candidateId: 102, candidateName: 'Priya Sharma', position: 'Backend Developer', round: 'System Design', date: '2026-10-05', time: '11:30 AM', duration: '60m', type: 'Video', status: 'Upcoming' },
                    { id: 203, candidateId: 103, candidateName: 'Amit Verma', position: 'Senior Java Architect', round: 'Architecture Review', date: '2026-10-05', time: '02:00 PM', duration: '45m', type: 'Video', status: 'Today' },
                    { id: 204, candidateId: 104, candidateName: 'Neha Patel', position: 'Full Stack Engineer', round: 'Coding Review', date: '2026-10-05', time: '04:30 PM', duration: '45m', type: 'Video', status: 'Today' },
                    { id: 205, candidateId: 105, candidateName: 'Arjun Reddy', position: 'API Specialist', round: 'Technical Round 1', date: '2026-10-03', time: '03:00 PM', duration: '45m', type: 'Video', status: 'Completed' },
                    { id: 206, candidateId: 106, candidateName: 'Sneha Roy', position: 'Java Developer', round: 'Problem Solving', date: '2026-10-02', time: '11:00 AM', duration: '45m', type: 'Video', status: 'Completed' },
                    { id: 207, candidateId: 107, candidateName: 'Vikram Singh', position: 'DevOps Engineer', round: 'Technical Screening', date: '2026-09-29', time: '04:00 PM', duration: '30m', type: 'Video', status: 'Cancelled' },
                    { id: 208, candidateId: 108, candidateName: 'Rohan Mehta', position: 'Software Engineer', round: 'Technical Round 2', date: '2026-10-08', time: '10:00 AM', duration: '45m', type: 'Video', status: 'Upcoming' },
                    { id: 209, candidateId: 109, candidateName: 'Ananya Deshmukh', position: 'Database Admin', round: 'Database Deep Dive', date: '2026-10-12', time: '02:30 PM', duration: '60m', type: 'Video', status: 'Upcoming' }
                ]
            };
        }
    }
};
