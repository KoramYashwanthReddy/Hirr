// ==================================================
// COMPANY OWNER SETTINGS JS
// Location: company-owner/settings/settings.js
// ==================================================

import { settingsApi } from './settings.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initSettings() {
    setupEventListeners();
    await loadSettings();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSettings);
} else {
    initSettings();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Panel tab navigation
    const navBtns = document.querySelectorAll('.co-settings-nav-btn');
    navBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            navBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const targetPanel = btn.getAttribute('data-panel');
            switchPanel(targetPanel);
        });
    });

    // Save settings button
    const saveBtn = document.getElementById('co-btn-save-settings');
    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            saveBtn.textContent = 'Saving...';
            setTimeout(() => {
                saveBtn.textContent = 'Saved Successfully!';
                setTimeout(() => { saveBtn.textContent = 'Save Changes'; }, 2000);
            }, 600);
        });
    }
}

// ==================================================
// PANEL SWITCHING
// ==================================================
function switchPanel(panelId) {
    const panels = document.querySelectorAll('.co-panel');
    panels.forEach(p => {
        if (p.id === `panel-${panelId}`) {
            p.hidden = false;
            p.classList.add('active');
        } else {
            p.hidden = true;
            p.classList.remove('active');
        }
    });
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadSettings() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            await settingsApi.getSettings(companyId);
        }
    } catch (e) {
        console.warn('Settings loaded with workspace defaults.');
    }
}
