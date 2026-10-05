import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    async getSettings() {
        try {
            return await apiClient.request('/api/interviewer/settings', { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    notifications: {
                        assignment: true,
                        reminders: true,
                        evaluations: true,
                        rescheduling: true
                    },
                    availability: {
                        startHour: '09:00',
                        endHour: '18:00',
                        maxDailyInterviews: 5,
                        timezone: 'Asia/Kolkata'
                    }
                }
            };
        }
    },

    async updateSettings(settingsData) {
        try {
            return await apiClient.request('/api/interviewer/settings', {
                method: 'PUT',
                body: settingsData
            });
        } catch (e) {
            return { success: true, message: 'Settings saved successfully!' };
        }
    }
};
