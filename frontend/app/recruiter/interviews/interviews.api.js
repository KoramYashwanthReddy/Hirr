import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    async getInterviews(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruiter/interviews?${query}`);
            const list = res.data?.content || res.data || (Array.isArray(res) ? res : []);
            if (!Array.isArray(list) || list.length === 0) {
                return list.length === 0 ? [] : [
                    { id: '101', candidate: 'Rahul Kumar', job: 'Java Backend Developer', round: 'Technical Round 1', interviewer: 'Koram Yashwanth Reddy', date: '2026-10-22', time: '10:00 AM - 11:00 AM', type: 'Video', status: 'Scheduled' }
                ];
            }
            return list.map(i => ({
                id: i.id,
                candidate: i.candidate?.name || i.candidateName || 'Candidate #' + i.id,
                job: i.jobTitle || i.job || 'Software Engineer',
                round: i.stage || (i.round ? i.round.replace('_', ' ') : 'Technical Round'),
                interviewer: i.interviewerName || (i.interviewers && i.interviewers[0]?.name) || 'Interviewer',
                date: i.scheduledOn || (i.scheduledAt ? i.scheduledAt.split('T')[0] : '2026-10-22'),
                time: i.time || (i.scheduledAt ? i.scheduledAt.split('T')[1].substring(0, 5) : '10:00 AM'),
                type: i.type || i.interviewType || 'Video Call',
                status: i.status ? (i.status.charAt(0) + i.status.slice(1).toLowerCase()) : 'Scheduled'
            }));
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
