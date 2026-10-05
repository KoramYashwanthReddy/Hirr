import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    async getNotifications(category = 'all') {
        try {
            return await apiClient.request(`/api/interviewer/notifications?category=${category}`, { method: 'GET' });
        } catch (e) {
            const list = [
                { id: 1, title: 'New Interview Assigned', body: 'You have been assigned a Technical Interview for Rahul Kumar.', time: '2 hours ago', category: 'Interviews', read: false, link: '/app/interviewer/interview-details/interview-details.html?id=201' },
                { id: 2, title: 'Interview Rescheduled', body: "Priya Sharma's interview has been moved to 11:30 AM.", time: 'Yesterday', category: 'Interviews', read: false, link: '/app/interviewer/interview-details/interview-details.html?id=202' },
                { id: 3, title: 'Evaluation Pending', body: 'Your evaluation for Arjun Reddy is waiting for submission.', time: 'Yesterday', category: 'Evaluations', read: false, link: '/app/interviewer/evaluation-form/evaluation-form.html?id=205' },
                { id: 4, title: 'System Notification', body: 'Interviewer Workbench updated with new evaluation metrics.', time: '3 days ago', category: 'System', read: true, link: '#' }
            ];

            let res = list;
            if (category !== 'all') res = list.filter(n => n.category.toLowerCase() === category.toLowerCase());

            return {
                success: true,
                data: res
            };
        }
    },

    async markAsRead(id) {
        try {
            return await apiClient.request(`/api/interviewer/notifications/${id}/read`, { method: 'POST' });
        } catch (e) {
            return { success: true };
        }
    },

    async markAllAsRead() {
        try {
            return await apiClient.request('/api/interviewer/notifications/read-all', { method: 'POST' });
        } catch (e) {
            return { success: true };
        }
    }
};
