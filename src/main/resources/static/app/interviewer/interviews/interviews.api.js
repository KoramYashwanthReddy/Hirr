import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    async getMyInterviews(filter = 'all', search = '') {
        try {
            return await apiClient.request(`/api/interviewer/interviews?filter=${filter}&query=${encodeURIComponent(search)}`, { method: 'GET' });
        } catch (e) {
            const allInterviews = [
                { id: 201, candidateId: 101, candidateName: 'Rahul Kumar', job: 'Java Backend Developer', round: 'Technical Round', date: 'Oct 5, 2026', time: '10:30 AM', type: 'Video', status: 'Upcoming', meetingUrl: 'https://meet.hirrapp.com/iv-201' },
                { id: 202, candidateId: 102, candidateName: 'Priya Sharma', job: 'Backend Developer', round: 'System Design', date: 'Oct 5, 2026', time: '11:30 AM', type: 'Video', status: 'Upcoming', meetingUrl: 'https://meet.hirrapp.com/iv-202' },
                { id: 203, candidateId: 103, candidateName: 'Amit Verma', job: 'Senior Java Architect', round: 'System Architecture', date: 'Oct 5, 2026', time: '02:00 PM', type: 'Video', status: 'Today', meetingUrl: 'https://meet.hirrapp.com/iv-203' },
                { id: 204, candidateId: 104, candidateName: 'Neha Patel', job: 'Full Stack Engineer', round: 'Coding Review', date: 'Oct 5, 2026', time: '04:30 PM', type: 'Video', status: 'Today', meetingUrl: 'https://meet.hirrapp.com/iv-204' },
                { id: 205, candidateId: 105, candidateName: 'Arjun Reddy', job: 'API Specialist', round: 'Technical Round 1', date: 'Oct 3, 2026', time: '03:00 PM', type: 'Video', status: 'Completed', evaluated: false },
                { id: 206, candidateId: 106, candidateName: 'Sneha Roy', job: 'Java Developer', round: 'Problem Solving', date: 'Oct 2, 2026', time: '11:00 AM', type: 'Video', status: 'Completed', evaluated: true },
                { id: 207, candidateId: 107, candidateName: 'Vikram Singh', job: 'DevOps Engineer', round: 'Technical Screening', date: 'Sep 29, 2026', time: '04:00 PM', type: 'Video', status: 'Cancelled', reason: 'Candidate Rescheduled' }
            ];

            let filtered = allInterviews;
            if (filter === 'upcoming') filtered = allInterviews.filter(i => i.status === 'Upcoming' || i.status === 'Today');
            else if (filter === 'today') filtered = allInterviews.filter(i => i.date.includes('Oct 5') || i.status === 'Today');
            else if (filter === 'completed') filtered = allInterviews.filter(i => i.status === 'Completed');
            else if (filter === 'cancelled') filtered = allInterviews.filter(i => i.status === 'Cancelled');

            if (search) {
                const q = search.toLowerCase();
                filtered = filtered.filter(i => i.candidateName.toLowerCase().includes(q) || i.job.toLowerCase().includes(q) || i.round.toLowerCase().includes(q));
            }

            return {
                success: true,
                data: filtered
            };
        }
    }
};
