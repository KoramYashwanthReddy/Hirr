import { apiClient } from '/js/core/api-client.js';

export const calendarApi = {
    async getEvents(month, year) {
        try {
            return await apiClient.request(`/api/recruiter/calendar?month=${month}&year=${year}`);
        } catch (e) {
            return [
                { id: '1', title: 'Interview: Rahul Kumar', date: '2026-10-04', time: '10:00 AM', type: 'Interview', link: '/app/recruiter/interview-details/interview-details.html?id=int-101' },
                { id: '2', title: 'Interview: Priya Sharma', date: '2026-10-04', time: '11:30 AM', type: 'Interview', link: '/app/recruiter/interview-details/interview-details.html?id=int-102' },
                { id: '3', title: 'Screening: Sneha Reddy', date: '2026-10-05', time: '02:00 PM', type: 'Screening', link: '/app/recruiter/screening/screening.html' },
                { id: '4', title: 'Offer Followup: Amit Patel', date: '2026-10-06', time: '04:00 PM', type: 'Offer', link: '/app/recruiter/offers/offers.html' }
            ];
        }
    }
};
