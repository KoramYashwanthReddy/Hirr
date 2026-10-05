import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    async getSettings() {
        try {
            return await apiClient.request('/api/recruiter/settings');
        } catch (e) {
            return {
                notifyApplications: true,
                notifyInterviews: true,
                notifyFeedback: true,
                workingHours: '09:00 - 18:00',
                timezone: 'Asia/Kolkata (IST)'
            };
        }
    },

    async saveSettings(settings) {
        try {
            return await apiClient.request('/api/recruiter/settings', { method: 'PUT', body: settings });
        } catch (e) {
            return { success: true, ...settings };
        }
    }
};
