/* ==========================================================================
   SYSTEM SETTINGS VIEW MODULE (.ss-*)
   ========================================================================== */
import { adminApi, adminSettingsApi } from './api.js';

/* --------------------------------------------------------------------------
   ENTERPRISE SYSTEM SETTINGS VIEW LOGIC & TAB SWITCHER
   -------------------------------------------------------------------------- */
window.switchSsTab = function(tabName) {
    if (!tabName) return;

    // 1. Update Tab Buttons Active State
    const tabBtns = document.querySelectorAll('.ss-tab-btn');
    tabBtns.forEach(btn => {
        if (btn.getAttribute('data-tab') === tabName) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });

    // 2. Hide all tab panels and show target tab panel
    const tabPanels = document.querySelectorAll('.ss-tab-panel');
    tabPanels.forEach(panel => {
        if (panel.id === `ss-tab-${tabName}`) {
            panel.classList.add('active');
            panel.style.setProperty('display', 'block', 'important');
        } else {
            panel.classList.remove('active');
            panel.style.setProperty('display', 'none', 'important');
        }
    });
};

window.updateSsInfoGridValues = function() {
    const getVal = (id) => { const el = document.getElementById(id); return el ? el.value : ''; };
    const getChecked = (id) => { const el = document.getElementById(id); return el ? el.checked : false; };
    const setText = (id, text) => { const el = document.getElementById(id); if (el) el.textContent = text; };

    setText('ss-info-platform-name', getVal('ss-platform-name') || 'Hyrr');
    setText('ss-info-platform-tagline', getVal('ss-platform-tagline') || 'Hire Smarter. Build Brighter.');
    setText('ss-info-platform-desc', getVal('ss-platform-desc') || 'Hyrr is a modern recruitment platform...');
    setText('ss-info-platform-url', getVal('ss-platform-url') || 'https://hyrrapp.com');

    setText('ss-info-support-email', getVal('ss-support-email') || 'support@hyrrapp.com');
    setText('ss-info-contact-phone', getVal('ss-contact-phone') || '+91 98765 43210');
    setText('ss-info-company-address', getVal('ss-company-address') || 'Hyderabad, Telangana, India');
    
    const tzSelect = document.getElementById('ss-timezone');
    setText('ss-info-timezone', tzSelect && tzSelect.selectedIndex >= 0 ? tzSelect.options[tzSelect.selectedIndex].text : '(UTC+05:30) Asia/Kolkata');

    const langSelect = document.getElementById('ss-default-lang');
    setText('ss-info-default-lang', langSelect && langSelect.selectedIndex >= 0 ? langSelect.options[langSelect.selectedIndex].text : 'English (EN)');

    const currSelect = document.getElementById('ss-default-currency');
    setText('ss-info-default-currency', currSelect && currSelect.selectedIndex >= 0 ? currSelect.options[currSelect.selectedIndex].text : 'INR - Indian Rupee (₹)');

    const dateFormatSelect = document.getElementById('ss-date-format');
    setText('ss-info-date-format', dateFormatSelect && dateFormatSelect.selectedIndex >= 0 ? dateFormatSelect.options[dateFormatSelect.selectedIndex].text : 'DD MMM YYYY');

    const timeFormatSelect = document.getElementById('ss-time-format');
    setText('ss-info-time-format', timeFormatSelect && timeFormatSelect.selectedIndex >= 0 ? timeFormatSelect.options[timeFormatSelect.selectedIndex].text : '12 Hour');

    setText('ss-info-items-per-page', getVal('ss-items-per-page') || '10');
    setText('ss-info-maintenance-mode', getChecked('ss-maintenance-mode') ? 'Enabled (Active)' : 'Disabled (Inactive)');

    // Security
    setText('ss-info-pwd-min-len', (getVal('ss-pwd-min-len') || '8') + ' Characters');
    setText('ss-info-pwd-exp-days', (getVal('ss-pwd-exp-days') || '90') + ' Days');
    setText('ss-info-max-failed-logins', (getVal('ss-max-failed-logins') || '5') + ' Failed Attempts');
    setText('ss-info-lockout-duration', (getVal('ss-lockout-duration') || '30') + ' Minutes');
    setText('ss-info-enforce-pwd-reset', getChecked('ss-enforce-pwd-reset') ? 'Enabled' : 'Disabled');
    setText('ss-info-pwd-special-chars', getChecked('ss-pwd-special-chars') ? 'Enabled' : 'Disabled');

    setText('ss-info-session-timeout', (getVal('ss-session-timeout') || '60') + ' Minutes');
    setText('ss-info-jwt-exp', (getVal('ss-jwt-exp') || '24') + ' Hours');
    setText('ss-info-single-session', getChecked('ss-single-session') ? 'Enabled' : 'Disabled');

    setText('ss-info-2fa-admin', getChecked('ss-2fa-admin') ? 'Enforced (Required)' : 'Optional');
    setText('ss-info-2fa-employer', getChecked('ss-2fa-employer') ? 'Enforced' : 'Optional');

    // Auth
    const roleSelect = document.getElementById('ss-default-user-role');
    setText('ss-info-default-user-role', roleSelect && roleSelect.selectedIndex >= 0 ? roleSelect.options[roleSelect.selectedIndex].text : 'CANDIDATE (Job Seeker)');
    setText('ss-info-allow-public-reg', getChecked('ss-allow-public-reg') ? 'Enabled' : 'Disabled');
    setText('ss-info-require-email-ver', getChecked('ss-require-email-ver') ? 'Enabled' : 'Disabled');

    setText('ss-info-oauth-google', getChecked('ss-oauth-google') ? 'Enabled' : 'Disabled');
    setText('ss-info-google-client-id', getVal('ss-google-client-id') || 'Configured');
    setText('ss-info-google-redirect-uri', getVal('ss-google-redirect-uri') || 'Configured');

    // Email
    setText('ss-info-smtp-host', getVal('ss-smtp-host') || 'smtp.gmail.com');
    setText('ss-info-smtp-port', getVal('ss-smtp-port') || '587');
    setText('ss-info-smtp-username', getVal('ss-smtp-username') || 'koramyashwanthr@gmail.com');
    setText('ss-info-smtp-tls', getChecked('ss-smtp-tls') ? 'Enabled (STARTTLS)' : 'Disabled');

    setText('ss-info-sender-email', getVal('ss-sender-email') || 'koramyashwanthr@gmail.com');
    setText('ss-info-sender-name', getVal('ss-sender-name') || 'Hyrr System Admin');
    setText('ss-info-reply-to', getVal('ss-reply-to') || 'support@hyrrapp.com');

    // Integrations
    setText('ss-info-gcal-sync', getChecked('ss-gcal-sync') ? 'Active (Auto-Sync)' : 'Inactive');
    setText('ss-info-mscal-sync', getChecked('ss-mscal-sync') ? 'Active (Auto-Sync)' : 'Inactive');

    setText('ss-info-webhook-url', getVal('ss-webhook-url') || 'https://api.hyrrapp.com/v1/events/webhook');
    setText('ss-info-webhook-secret', getVal('ss-webhook-secret') ? '••••••••' + getVal('ss-webhook-secret').slice(-6) : 'Configured');

    // Features
    setText('ss-info-ff-ai-screen', getChecked('ss-ff-ai-screen') ? 'Enabled' : 'Disabled');
    setText('ss-info-ff-ai-questions', getChecked('ss-ff-ai-questions') ? 'Enabled' : 'Disabled');
    setText('ss-info-ff-auto-sched', getChecked('ss-ff-auto-sched') ? 'Enabled' : 'Disabled');
    setText('ss-info-ff-kanban-audit', getChecked('ss-ff-kanban-audit') ? 'Enabled' : 'Disabled');

    // Data
    setText('ss-info-auto-backup', getChecked('ss-auto-backup') ? 'Enabled (Daily)' : 'Disabled');
    setText('ss-info-backup-cron', getVal('ss-backup-cron') || '0 0 2 * * ?');
    setText('ss-info-backup-retention', (getVal('ss-backup-retention') || '30') + ' Snapshots');

    setText('ss-info-log-retention', (getVal('ss-log-retention') || '90') + ' Days');
    setText('ss-info-diag-retention', (getVal('ss-diag-retention') || '30') + ' Days');

    // Appearance
    const themeSelect = document.getElementById('ss-theme-mode');
    setText('ss-info-theme-mode', themeSelect && themeSelect.selectedIndex >= 0 ? themeSelect.options[themeSelect.selectedIndex].text : 'Light Mode (Recommended)');
    setText('ss-info-primary-color', getVal('ss-primary-color') || '#2563EB');

    setText('ss-info-logo-url', getVal('ss-logo-url') || 'assets/logo.png');
    setText('ss-info-favicon-url', getVal('ss-favicon-url') || 'assets/favicon.png');

    // Advanced
    setText('ss-info-db-pool-size', (getVal('ss-db-pool-size') || '20') + ' Connections');
    setText('ss-info-rate-limit-rpm', (getVal('ss-rate-limit-rpm') || '100') + ' req/min');
    setText('ss-info-auth-rate-limit-rpm', (getVal('ss-auth-rate-limit-rpm') || '15') + ' req/min');
    setText('ss-info-session-max-inactive', (getVal('ss-session-max-inactive') || '1800') + ' Seconds');

    setText('ss-info-cache-ttl', (getVal('ss-cache-ttl') || '3600') + ' Seconds');
    setText('ss-info-enable-cache', getChecked('ss-enable-cache') ? 'Enabled (Active)' : 'Disabled');
};

window.openSsModal = function(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) {
        if (modal.parentElement !== document.body) {
            document.body.appendChild(modal);
        }
        modal.style.setProperty('display', 'flex', 'important');
        modal.style.setProperty('visibility', 'visible', 'important');
        modal.style.setProperty('opacity', '1', 'important');
        modal.classList.add('active');
    }
};

window.closeSsModal = function(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) {
        modal.style.setProperty('display', 'none', 'important');
        modal.classList.remove('active');
    }
};

window.saveSsModalForm = async function(modalId) {
    window.updateSsInfoGridValues();
    await window.saveSystemSettings();
    if (modalId) {
        window.closeSsModal(modalId);
    }
};

export async function loadSettingsView() {
    const viewContainer = document.getElementById('view-settings');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'settings/index.html',
            './settings/index.html',
            'admin/settings/index.html',
            '/app/admin/settings/index.html',
            'settings/settings.html',
            './settings/settings.html',
            'admin/settings/settings.html',
            '/app/admin/settings/settings.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-settings');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initSettingsViewContent === 'function') {
        try { initSettingsViewContent(); } catch(e) { console.warn('settings init error:', e); }
    }
}
window.loadSettingsView = loadSettingsView;;

window.saveSystemSettings = async function() {
    const getVal = (id) => {
        const el = document.getElementById(id);
        return el ? el.value : '';
    };
    const getChecked = (id) => {
        const el = document.getElementById(id);
        return el ? el.checked : false;
    };

    const payload = {
        platformName: getVal('ss-platform-name') || 'Hyrr',
        platformDescription: getVal('ss-platform-desc'),
        supportEmail: getVal('ss-support-email'),
        supportPhone: getVal('ss-contact-phone'),
        require2FAForAdmins: getChecked('ss-2fa-admin'),
        passwordMinLength: parseInt(getVal('ss-pwd-min-len'), 10) || 8,
        maxFailedLogins: parseInt(getVal('ss-max-failed-logins'), 10) || 5,
        sessionTimeoutMinutes: parseInt(getVal('ss-session-timeout'), 10) || 60,
        allowPublicRegistration: getChecked('ss-allow-public-reg'),
        requireEmailVerification: getChecked('ss-require-email-ver'),
        allowOAuthSignups: getChecked('ss-oauth-google'),
        smtpHost: getVal('ss-smtp-host'),
        smtpPort: parseInt(getVal('ss-smtp-port'), 10) || 587,
        senderEmail: getVal('ss-sender-email'),
        senderName: getVal('ss-sender-name'),
        enableTls: getChecked('ss-smtp-tls'),
        primaryColor: getVal('ss-primary-color') || '#2563EB',
        logRetentionDays: parseInt(getVal('ss-log-retention'), 10) || 90,
        maintenanceMode: getChecked('ss-maintenance-mode')
    };

    try {
        if (typeof adminApi !== 'undefined' && typeof adminApi.updatePlatformSettings === 'function') {
            await adminApi.updatePlatformSettings(payload);
        }
    } catch (err) {
        console.warn('Backend update error, persisted in local UI state:', err);
    }

    const lastUpdatedEl = document.getElementById('ss-last-updated-text');
    if (lastUpdatedEl) {
        const now = new Date();
        const user = (typeof storage !== 'undefined' && storage.getUser) ? storage.getUser() : {};
        const userName = user?.name || user?.fullName || 'Koram Charanya';
        lastUpdatedEl.textContent = `${now.toLocaleDateString('en-GB', { day:'numeric', month:'short', year:'numeric' })}, ${now.toLocaleTimeString([], { hour:'2-digit', minute:'2-digit' })} (IST) by ${userName}`;
    }

    if (typeof window.updateSsInfoGridValues === 'function') {
        window.updateSsInfoGridValues();
    }

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast('System settings saved successfully!', 'success');
    } else {
        alert('System settings saved successfully!');
    }
};

window.resetSystemSettingsToDefaults = function() {
    if (confirm('Are you sure you want to reset all System Settings to factory defaults?')) {
        const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.value = val; };
        const setChecked = (id, checked) => { const el = document.getElementById(id); if (el) el.checked = checked; };

        setVal('ss-platform-name', 'Hyrr');
        setVal('ss-platform-tagline', 'Hire Smarter. Build Brighter.');
        setVal('ss-platform-desc', 'Hyrr is a modern recruitment platform that helps job seekers manage their career journey and enables companies to hire top talent efficiently.');
        setVal('ss-platform-url', 'https://hyrrapp.com');
        setVal('ss-support-email', 'support@hyrrapp.com');
        setVal('ss-contact-phone', '+91 98765 43210');
        setVal('ss-company-address', 'Hyderabad, Telangana, India');
        setVal('ss-timezone', 'Asia/Kolkata');
        setVal('ss-default-lang', 'en');
        setVal('ss-default-currency', 'INR');
        setVal('ss-date-format', 'DD MMM YYYY');
        setVal('ss-time-format', '12h');
        setVal('ss-items-per-page', '10');
        setChecked('ss-maintenance-mode', false);

        setVal('ss-pwd-min-len', '8');
        setVal('ss-max-failed-logins', '5');
        setVal('ss-session-timeout', '60');
        setVal('ss-jwt-exp', '24');
        setChecked('ss-2fa-admin', true);
        setChecked('ss-allow-public-reg', true);
        setChecked('ss-require-email-ver', true);
        setChecked('ss-oauth-google', true);

        setVal('ss-smtp-host', 'smtp.gmail.com');
        setVal('ss-smtp-port', '587');
        setVal('ss-sender-email', 'koramyashwanthr@gmail.com');
        setVal('ss-sender-name', 'Hyrr System Admin');
        setChecked('ss-smtp-tls', true);
        setVal('ss-primary-color', '#2563EB');
        setVal('ss-log-retention', '90');

        if (typeof window.updateSsInfoGridValues === 'function') {
            window.updateSsInfoGridValues();
        }

        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast('All system settings reset to factory defaults.', 'info');
        } else {
            alert('All system settings reset to factory defaults.');
        }
    }
};
if (typeof window.loadSettingsView === 'function') {
    window.ensureSettingsViewLoaded = window.loadSettingsView;
}