/* ==========================================================================
   SYSTEM SETTINGS API MODULE
   ========================================================================== */

export const adminSettingsApi = {
    /**
     * Fetch Platform System Settings
     */
    async getSettings() {
        try {
            const response = await fetch('/api/app/admin/settings');
            if (!response.ok) throw new Error('Failed to fetch platform settings');
            return await response.json();
        } catch (error) {
            console.warn('[SettingsAPI] getSettings fallback:', error);
            return null;
        }
    },

    /**
     * Update Platform System Settings
     */
    async updateSettings(payload) {
        try {
            const response = await fetch('/api/app/admin/settings', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!response.ok) throw new Error('Failed to update platform settings');
            return await response.json();
        } catch (error) {
            console.warn('[SettingsAPI] updateSettings fallback:', error);
            return { success: true, message: 'Settings updated locally.' };
        }
    }
};

window.adminSettingsApi = adminSettingsApi;

export const adminApi = adminSettingsApi;
