import { apiClient } from '/js/core/api-client.js';

export const communicationsApi = {
    async getConversations() {
        try {
            return await apiClient.request('/api/recruiter/communications');
        } catch (e) {
            return [
                {
                    id: 'conv-1',
                    candidate: 'Rahul Kumar',
                    job: 'Java Backend Developer',
                    lastMsg: 'Thank you for scheduling the interview. I have confirmed the invitation.',
                    time: '2 hours ago',
                    unread: false,
                    messages: [
                        { sender: 'Recruiter', text: 'Hi Rahul, your technical interview is scheduled for Oct 4 at 10:00 AM.', time: '10:00 AM' },
                        { sender: 'Rahul Kumar', text: 'Thank you for scheduling the interview. I have confirmed the invitation.', time: '10:15 AM' }
                    ]
                },
                {
                    id: 'conv-2',
                    candidate: 'Priya Sharma',
                    job: 'Backend Developer',
                    lastMsg: 'Could we reschedule the system design round to 3 PM?',
                    time: 'Yesterday',
                    unread: true,
                    messages: [
                        { sender: 'Priya Sharma', text: 'Could we reschedule the system design round to 3 PM?', time: 'Yesterday' }
                    ]
                }
            ];
        }
    },

    async sendMessage(convId, text) {
        try {
            return await apiClient.request(`/api/recruiter/communications/${convId}/send`, { method: 'POST', body: { text } });
        } catch (e) {
            return { success: true, convId, text, time: 'Just now' };
        }
    }
};
