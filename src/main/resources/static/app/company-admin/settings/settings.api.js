export const settingsApi = {
    async getSettings() {
        return {
            emailNotifications: true,
            candidateSelfSchedule: true,
            require2FA: false
        };
    },
    async saveSettings(settings) {
        return { success: true, settings };
    }
};
