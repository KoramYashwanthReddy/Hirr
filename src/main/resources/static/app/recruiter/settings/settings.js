import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { settingsApi } from './settings.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadSettings();
    setupEventListeners();
});

async function loadSettings() {
    const data = await settingsApi.getSettings();
    if (!data) return;

    document.getElementById('set-notif-apps').checked = !!data.notifyApplications;
    document.getElementById('set-notif-interviews').checked = !!data.notifyInterviews;
    document.getElementById('set-notif-feedback').checked = !!data.notifyFeedback;
    document.getElementById('set-hours').value = data.workingHours || '09:00 AM - 06:00 PM';
}

function setupEventListeners() {
    document.getElementById('form-recruiter-settings')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const settings = {
            notifyApplications: document.getElementById('set-notif-apps').checked,
            notifyInterviews: document.getElementById('set-notif-interviews').checked,
            notifyFeedback: document.getElementById('set-notif-feedback').checked,
            workingHours: document.getElementById('set-hours').value,
            timezone: document.getElementById('set-tz').value
        };
        await settingsApi.saveSettings(settings);
        alert('Recruiter settings saved successfully!');
    });
}
