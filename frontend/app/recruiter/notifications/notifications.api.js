import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    async getNotifications() {
        try {
            return await apiClient.request('/api/recruiter/notifications');
        } catch (e) {
            return [
                { id: 'n1', title: 'New application received', desc: 'Rahul Kumar applied for Java Backend Developer', time: '2 hours ago', unread: true, link: '/app/recruiter/application-details/application-details.html?id=HIR-10291' },
                { id: 'n2', title: 'Interview feedback pending', desc: 'Feedback pending for Priya Sharma System Design round', time: '4 hours ago', unread: true, link: '/app/recruiter/feedback/feedback.html' },
                { id: 'n3', title: 'Candidate accepted offer', desc: 'Rohan Gupta has accepted the formal offer letter! 🎉', time: 'Yesterday', unread: false, link: '/app/recruiter/offer-details/offer-details.html?id=off-102' }
            ];
        }
    },

    async markAllRead() {
        try {
            return await apiClient.request('/api/recruiter/notifications/mark-read', { method: 'POST' });
        } catch (e) {
            return { success: true };
        }
    }
};
