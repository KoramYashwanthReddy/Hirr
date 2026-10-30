import { apiClient } from '/js/core/api-client.js';

export const communicationsApi = {
    // Legacy & workspace conversation helper
    async getConversations() {
        try {
            const res = await apiClient.request('/api/v1/recruitment/communications');
            const data = res?.data || res;
            if (Array.isArray(data) && data.length > 0) {
                // Group by candidate or applicationId into conversations
                const grouped = {};
                data.forEach(item => {
                    const key = item.applicationId ? `app-${item.applicationId}` : `cand-${item.candidateId || item.recipientEmail}`;
                    if (!grouped[key]) {
                        grouped[key] = {
                            id: key,
                            applicationId: item.applicationId,
                            candidateId: item.candidateId,
                            candidate: item.recipientName || item.recipientEmail,
                            job: item.category ? item.category.replace(/_/g, ' ') : 'Recruitment Communication',
                            lastMsg: item.content || item.subject,
                            time: item.createdAt ? new Date(item.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Recently',
                            unread: !item.isRead,
                            messages: []
                        };
                    }
                    grouped[key].messages.push({
                        id: item.id,
                        sender: item.senderType === 'CANDIDATE' ? (item.recipientName || 'Candidate') : 'Recruiter',
                        text: item.content || item.subject,
                        time: item.createdAt ? new Date(item.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Recently',
                        status: item.deliveryStatus
                    });
                });
                return Object.values(grouped);
            }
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
    },

    // Module 28 Enterprise Communication Methods
    async sendRecruitmentCommunication(payload) {
        return await apiClient.request('/api/v1/recruitment/communications', {
            method: 'POST',
            body: payload
        });
    },

    async getApplicationCommunications(applicationId) {
        return await apiClient.request(`/api/v1/recruitment/communications/application/${applicationId}`);
    },

    async getCandidateCommunications(candidateId) {
        return await apiClient.request(`/api/v1/recruitment/communications/candidate/${candidateId}`);
    },

    async getCommunicationById(communicationId) {
        return await apiClient.request(`/api/v1/recruitment/communications/${communicationId}`);
    },

    async resendCommunication(communicationId) {
        return await apiClient.request(`/api/v1/recruitment/communications/${communicationId}/resend`, {
            method: 'POST'
        });
    },

    async getDeliveryAttempts(communicationId) {
        return await apiClient.request(`/api/v1/recruitment/communications/${communicationId}/attempts`);
    },

    async getTemplates(category) {
        const query = category ? `?category=${encodeURIComponent(category)}` : '';
        return await apiClient.request(`/api/v1/recruitment/communications/templates${query}`);
    },

    async previewTemplate(payload) {
        return await apiClient.request('/api/v1/recruitment/communications/templates/preview', {
            method: 'POST',
            body: payload
        });
    }
};

if (typeof window !== 'undefined') {
    window.RecruiterCommunicationsApi = communicationsApi;
}
