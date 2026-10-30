import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { settingsApi } from './settings.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const settings = await settingsApi.getSettings();
        populateSettings(settings);
    } catch (e) {
        console.error('Failed to load settings:', e);
    }
});

function populateSettings(settings) {
    if (!settings) return;
    const emailNotif = document.getElementById('ca-sett-email');
    const selfSched = document.getElementById('ca-sett-sched');
    const req2fa = document.getElementById('ca-sett-2fa');

    if (emailNotif) emailNotif.checked = settings.emailNotifications;
    if (selfSched) selfSched.checked = settings.candidateSelfSchedule;
    if (req2fa) req2fa.checked = settings.require2FA;
}
