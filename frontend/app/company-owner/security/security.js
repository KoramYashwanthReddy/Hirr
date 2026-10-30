// ==================================================
// COMPANY OWNER SECURITY JS
// Location: company-owner/security/security.js
// ==================================================

import { securityApi } from './security.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initSecurity() {
    setupEventListeners();
    await loadSecurityOverview();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSecurity);
} else {
    initSecurity();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    const revokeBtn = document.getElementById('co-btn-revoke-sessions');
    if (revokeBtn) {
        revokeBtn.addEventListener('click', async () => {
            if (confirm('Are you sure you want to log out all other active devices?')) {
                await securityApi.revokeOtherSessions();
                alert('All other device sessions have been revoked.');
            }
        });
    }
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadSecurityOverview() {
    try {
        await securityApi.getSecurityOverview();
    } catch (e) {
        console.warn('Security overview loaded with default policies.');
    }
}
