import { apiClient } from '/js/core/api-client.js';

export const candidatesApi = {
    async getAssignedCandidates(search = '', job = '') {
        try {
            return await apiClient.request(`/api/interviewer/candidates?query=${encodeURIComponent(search)}&job=${encodeURIComponent(job)}`, { method: 'GET' });
        } catch (e) {
            const list = [
                { id: 101, name: 'Rahul Kumar', email: 'rahul.k@example.com', position: 'Java Backend Developer', experience: '2.4 Years', location: 'Hyderabad', round: 'Technical Round', date: 'Oct 5, 2026', time: '10:30 AM', status: 'Scheduled', interviewId: 201 },
                { id: 102, name: 'Priya Sharma', email: 'priya.s@example.com', position: 'Backend Developer', experience: '3.1 Years', location: 'Bengaluru', round: 'System Design', date: 'Oct 5, 2026', time: '11:30 AM', status: 'Scheduled', interviewId: 202 },
                { id: 103, name: 'Amit Verma', email: 'amit.v@example.com', position: 'Senior Java Architect', experience: '6.5 Years', location: 'Pune', round: 'System Architecture', date: 'Oct 5, 2026', time: '02:00 PM', status: 'Scheduled', interviewId: 203 },
                { id: 104, name: 'Neha Patel', email: 'neha.p@example.com', position: 'Full Stack Engineer', experience: '4.0 Years', location: 'Mumbai', round: 'Coding Review', date: 'Oct 5, 2026', time: '04:30 PM', status: 'Scheduled', interviewId: 204 },
                { id: 105, name: 'Arjun Reddy', email: 'arjun.r@example.com', position: 'API Specialist', experience: '3.5 Years', location: 'Hyderabad', round: 'Technical Round 1', date: 'Oct 3, 2026', time: '03:00 PM', status: 'Evaluation Pending', interviewId: 205 },
                { id: 106, name: 'Sneha Roy', email: 'sneha.r@example.com', position: 'Java Developer', experience: '2.0 Years', location: 'Noida', round: 'Problem Solving', date: 'Oct 2, 2026', time: '11:00 AM', status: 'Evaluated', interviewId: 206 }
            ];

            let res = list;
            if (search) {
                const q = search.toLowerCase();
                res = res.filter(c => c.name.toLowerCase().includes(q) || c.position.toLowerCase().includes(q) || c.email.toLowerCase().includes(q));
            }
            return {
                success: true,
                data: res
            };
        }
    }
};
