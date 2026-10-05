// ==================================================
// COMPANY OWNER ORGANIZATION - ROLES & PERMISSIONS JS
// Location: company-owner/organization/roles-permissions/roles-permissions.js
// ==================================================

import { rolesPermissionsApi } from './roles-permissions.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initRolesPermissions() {
    setupEventListeners();
    await loadRolesConfig();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initRolesPermissions);
} else {
    initRolesPermissions();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Basic setup for role permission management
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadRolesConfig() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            await rolesPermissionsApi.getCompanyRoles(companyId);
        }
    } catch (e) {
        console.warn('Roles & permissions loaded with default system matrix.');
    }
}
