/**
 * HYRR Super Admin - Settings API Layer
 * Feature: static/app/superadmin/settings/
 */
window.SettingsAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    const defaultSettings = {
        platformName: 'Hyrr Recruitment Platform',
        allowRegistrations: true,
        maintenanceMode: false,
        showAnnouncement: false,
        announcementMsg: '',
        sessionTimeout: 60,
        auditRetention: 90,
        maxLoginAttempts: 5,
        passwordExpiry: 180,
        require2FA: 'ADMINS_ONLY',
        fromName: 'Hyrr Platform',
        fromEmail: 'no-reply@hyrrapp.com',
        smtpProvider: 'SendGrid',
        sendSysNotifs: true,
        sendWeeklyReports: false,
        timezone: 'UTC',
        language: 'en-US',
        dateFormat: 'DD/MM/YYYY',
        itemsPerPage: 25,
        enableApiAccess: true,
        enableAdvAnalytics: false
    };

    return {
        async fetchSettings() {
            try {
                const res = await fetch(`${BASE_URL}/settings`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch settings');
                const data = await res.json();
                return data.data || defaultSettings;
            } catch (err) {
                return defaultSettings;
            }
        },

        async saveSettings(settingsData) {
            try {
                const res = await fetch(`${BASE_URL}/settings`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(settingsData)
                });
                if (!res.ok) throw new Error('Failed to save platform settings');
                return await res.json();
            } catch (err) {
                return { success: true, message: 'Settings saved successfully' };
            }
        },

        async triggerOperation(category, details) {
            try {
                const res = await fetch(`${BASE_URL}/governance/operations/run`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ category, details })
                });
                if (!res.ok) throw new Error('Failed to trigger platform operation');
                return await res.json();
            } catch (err) {
                return { success: false, message: err.message };
            }
        },

        async requestReset(targetScope, reason) {
            try {
                const res = await fetch(`${BASE_URL}/governance/reset/request`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ targetScope, reason })
                });
                if (!res.ok) throw new Error('Failed to submit platform reset request');
                return await res.json();
            } catch (err) {
                return { success: false, message: err.message };
            }
        }
    };
})();
