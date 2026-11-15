/* ==========================================================================
   HYRR ADMIN CONSOLE - CORE CONTROLLER
   ========================================================================== */
import { adminApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
import './navigation/script.js';
import './dashboard/script.js';
import './users/script.js';
import './companies/script.js';
import './jobs/jobs.js';
import './applications/script.js';
import './interviews/script.js';
import './automation/script.js';
import './billing/script.js';
import './reports/script.js';
import './roles-permissions/script.js';
import './features/script.js';
import './system-health/script.js';
import './security/script.js';
import './integrations/script.js';
import './support/script.js';
import './support-audit/script.js';
import './communications/script.js';
import './profile/script.js';
import './settings/script.js';
import './audit-logs/script.js';
import './api-docs/script.js';
import '/js/core/logout-guard.js';

if (typeof window !== 'undefined') {
    window.storage = storage;
    window.authApi = authApi;
}

// Immediate Auth Verification
function verifyAdminAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyAdminAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyAdminAuth();
    }
});

async function initAdminModule() {
    if (!verifyAdminAuth()) return;

    const safeRun = async (fn, name) => {
        try {
            if (typeof fn === 'function') await fn();
        } catch (e) {
            console.warn(`Initial call to ${name} caught error:`, e);
        }
    };

    // Initialize all view templates dynamically
    await safeRun(async () => { if (typeof window.loadNavigationTemplates === 'function') await window.loadNavigationTemplates(); }, 'loadNavigationTemplates');
    await safeRun(async () => { if (typeof window.ensureDashboardViewLoaded === 'function') await window.ensureDashboardViewLoaded(); }, 'ensureDashboardViewLoaded');
    await safeRun(async () => { if (typeof window.ensureUsersViewLoaded === 'function') await window.ensureUsersViewLoaded(); }, 'ensureUsersViewLoaded');
    await safeRun(async () => { if (typeof window.ensureCompaniesViewLoaded === 'function') await window.ensureCompaniesViewLoaded(); }, 'ensureCompaniesViewLoaded');
    await safeRun(async () => { if (typeof window.ensureJobsViewLoaded === 'function') await window.ensureJobsViewLoaded(); }, 'ensureJobsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureApplicationsViewLoaded === 'function') await window.ensureApplicationsViewLoaded(); }, 'ensureApplicationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureInterviewsViewLoaded === 'function') await window.ensureInterviewsViewLoaded(); }, 'ensureInterviewsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureAutomationsViewLoaded === 'function') await window.ensureAutomationsViewLoaded(); }, 'ensureAutomationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureReportsViewLoaded === 'function') await window.ensureReportsViewLoaded(); }, 'ensureReportsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureAuditLogsViewLoaded === 'function') await window.ensureAuditLogsViewLoaded(); }, 'ensureAuditLogsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureIntegrationsViewLoaded === 'function') await window.ensureIntegrationsViewLoaded(); }, 'ensureIntegrationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureBillingViewLoaded === 'function') await window.ensureBillingViewLoaded(); }, 'ensureBillingViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSupportViewLoaded === 'function') await window.ensureSupportViewLoaded(); }, 'ensureSupportViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSupportTicketsViewLoaded === 'function') await window.ensureSupportTicketsViewLoaded(); }, 'ensureSupportTicketsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureFeaturesViewLoaded === 'function') await window.ensureFeaturesViewLoaded(); }, 'ensureFeaturesViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSystemHealthViewLoaded === 'function') await window.ensureSystemHealthViewLoaded(); }, 'ensureSystemHealthViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSecurityViewLoaded === 'function') await window.ensureSecurityViewLoaded(); }, 'ensureSecurityViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSettingsViewLoaded === 'function') await window.ensureSettingsViewLoaded(); }, 'ensureSettingsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureRolesPermissionsViewLoaded === 'function') await window.ensureRolesPermissionsViewLoaded(); }, 'ensureRolesPermissionsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureCommunicationsViewLoaded === 'function') await window.ensureCommunicationsViewLoaded(); }, 'ensureCommunicationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureProfileViewLoaded === 'function') await window.ensureProfileViewLoaded(); }, 'ensureProfileViewLoaded');
    await safeRun(async () => { if (typeof window.ensureApiDocsViewLoaded === 'function') await window.ensureApiDocsViewLoaded(); }, 'ensureApiDocsViewLoaded');
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAdminModule);
} else {
    initAdminModule();
}


/* DYNAMIC TEMPLATE LOADER HELPERS */
export async function ensureDashboardViewLoaded() {
    const container = document.getElementById('view-dashboard');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('stat-total-users')) {
        try {
            let res = await fetch('dashboard/index.html').then(r => r && r.ok ? r : fetch('admin/dashboard/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/dashboard/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-dashboard');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
                if (typeof window.initDashboardCharts === 'function') window.initDashboardCharts();
                if (typeof window.loadDashboardData === 'function') window.loadDashboardData();
            }
        } catch (e) {
            console.warn('Could not fetch dashboard template:', e);
        }
    } else {
        if (typeof window.initDashboardCharts === 'function') window.initDashboardCharts();
        if (typeof window.loadDashboardData === 'function') window.loadDashboardData();
    }
}
window.ensureDashboardViewLoaded = ensureDashboardViewLoaded;

export async function ensureUsersViewLoaded() {
    const container = document.getElementById('view-users');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-users-directory')) {
        try {
            let res = await fetch('users/index.html').then(r => r && r.ok ? r : fetch('admin/users/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/users/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-users');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch users template:', e);
        }
    }
}
window.ensureUsersViewLoaded = ensureUsersViewLoaded;

export async function ensureCompaniesViewLoaded() {
    const container = document.getElementById('view-companies');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('cm-table-body')) {
        try {
            let res = await fetch('companies/index.html').then(r => r && r.ok ? r : fetch('admin/companies/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/companies/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-companies');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch companies template:', e);
        }
    }
    if (typeof window.loadCompaniesView === 'function') {
        await window.loadCompaniesView();
    }
}
window.ensureCompaniesViewLoaded = ensureCompaniesViewLoaded;

export async function ensureApplicationsViewLoaded() {
    const container = document.getElementById('view-applications');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-admin-apps')) {
        try {
            let res = await fetch('applications/index.html').then(r => r && r.ok ? r : fetch('admin/applications/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/applications/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-applications');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch applications template:', e);
        }
    }
    if (typeof window.loadApplicationsView === 'function') {
        await window.loadApplicationsView();
    }
}
window.ensureApplicationsViewLoaded = ensureApplicationsViewLoaded;

export async function ensureInterviewsViewLoaded() {
    const container = document.getElementById('view-interviews');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-admin-interviews')) {
        try {
            let res = await fetch('interviews/index.html').then(r => r && r.ok ? r : fetch('admin/interviews/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/interviews/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-interviews');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch interviews template:', e);
        }
    }
    if (typeof window.loadInterviewsView === 'function') {
        await window.loadInterviewsView();
    }
}
window.ensureInterviewsViewLoaded = ensureInterviewsViewLoaded;

export async function ensureAutomationsViewLoaded() {
    const container = document.getElementById('view-automations');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-automation-rules')) {
        try {
            let res = await fetch('automation/index.html').then(r => r && r.ok ? r : fetch('admin/automation/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/automation/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-automations');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch automation template:', e);
        }
    }
    if (typeof window.loadAutomationsView === 'function') {
        await window.loadAutomationsView();
    }
}
window.ensureAutomationsViewLoaded = ensureAutomationsViewLoaded;

export async function ensureReportsViewLoaded() {
    const container = document.getElementById('view-reports');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('ra-stat-users')) {
        try {
            let res = await fetch('reports/index.html').then(r => r && r.ok ? r : fetch('admin/reports/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/reports/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-reports');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch reports template:', e);
        }
    }
    if (typeof window.loadReportsView === 'function') {
        await window.loadReportsView();
    }
}
window.ensureReportsViewLoaded = ensureReportsViewLoaded;

export async function ensureAuditLogsViewLoaded() {
    const container = document.getElementById('view-audit-logs');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-al-logs')) {
        try {
            let res = await fetch('audit-logs/index.html').then(r => r && r.ok ? r : fetch('admin/audit-logs/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/audit-logs/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-audit-logs');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch audit-logs template:', e);
        }
    }
    if (typeof window.loadAuditLogsView === 'function') {
        await window.loadAuditLogsView();
    }
}
window.ensureAuditLogsViewLoaded = ensureAuditLogsViewLoaded;

export async function ensureIntegrationsViewLoaded() {
    const container = document.getElementById('view-integrations');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('it-cards-container')) {
        try {
            let res = await fetch('integrations/index.html').then(r => r && r.ok ? r : fetch('admin/integrations/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/integrations/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-integrations');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch integrations template:', e);
        }
    }
    if (typeof window.loadIntegrationsView === 'function') {
        window.loadIntegrationsView();
    }
}
window.ensureIntegrationsViewLoaded = ensureIntegrationsViewLoaded;

export async function ensureSupportViewLoaded() {
    const container = document.getElementById('view-support');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('hs-tickets-table-body')) {
        try {
            let res = await fetch('support/index.html').then(r => r && r.ok ? r : fetch('admin/support/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-support');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch support template:', e);
        }
    }
    if (typeof window.loadSupportView === 'function') {
        await window.loadSupportView();
    }
}
window.ensureSupportViewLoaded = ensureSupportViewLoaded;

export async function ensureSupportAuditViewLoaded() {
    const container = document.getElementById('view-support-audit');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('support-audit-root')) {
        try {
            let res = await fetch('support-audit/index.html').then(r => r && r.ok ? r : fetch('admin/support-audit/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-audit/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-support-audit') || doc.querySelector('#support-audit-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-support-audit' ? viewEl.innerHTML : viewEl.outerHTML) : text;
            }
        } catch (e) {
            console.warn('Could not fetch support audit template:', e);
        }
    }
    if (typeof window.loadSupportAuditView === 'function') {
        await window.loadSupportAuditView();
    }
}
window.ensureSupportAuditViewLoaded = ensureSupportAuditViewLoaded;

export async function ensureSupportRequirementsViewLoaded() {
    const container = document.getElementById('view-support-requirements');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('support-requirements-root')) {
        try {
            let res = await fetch('support-requirements/index.html').then(r => r && r.ok ? r : fetch('admin/support-requirements/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-requirements/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-support-requirements') || doc.querySelector('#support-requirements-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-support-requirements' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.SupportRequirementsDashboard && typeof window.SupportRequirementsDashboard.init === 'function') {
                    window.SupportRequirementsDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch support requirements template:', e);
        }
    }
}
window.ensureSupportRequirementsViewLoaded = ensureSupportRequirementsViewLoaded;

export async function ensureBillingViewLoaded() {
    const container = document.getElementById('view-billing');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('bs-table-tbody')) {
        try {
            let res = await fetch('billing/index.html').then(r => r && r.ok ? r : fetch('admin/billing/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/billing/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-billing');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch billing template:', e);
        }
    }
    if (typeof window.loadBillingView === 'function') {
        await window.loadBillingView();
    }
}
window.ensureBillingViewLoaded = ensureBillingViewLoaded;

export async function ensureFeaturesViewLoaded() {
    const container = document.getElementById('view-features');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('fm-features-table')) {
        try {
            let res = await fetch('features/index.html').then(r => r && r.ok ? r : fetch('admin/features/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/features/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-features');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch features template:', e);
        }
    }
    if (typeof window.loadFeaturesView === 'function') {
        await window.loadFeaturesView();
    }
}
window.ensureFeaturesViewLoaded = ensureFeaturesViewLoaded;

export async function ensureSystemHealthViewLoaded() {
    const container = document.getElementById('view-system-health');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-sh-services')) {
        try {
            let res = await fetch('system-health/index.html').then(r => r && r.ok ? r : fetch('admin/system-health/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/system-health/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-system-health');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch system-health template:', e);
        }
    }
    if (typeof window.loadSystemHealthView === 'function') {
        await window.loadSystemHealthView();
    }
}
window.ensureSystemHealthViewLoaded = ensureSystemHealthViewLoaded;

export async function ensureSecurityViewLoaded() {
    const container = document.getElementById('view-security');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('sc-login-chart')) {
        try {
            let res = await fetch('security/index.html').then(r => r && r.ok ? r : fetch('admin/security/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/security/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-security');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch security template:', e);
        }
    }
    if (typeof window.loadSecurityView === 'function') {
        await window.loadSecurityView();
    }
}
window.ensureSecurityViewLoaded = ensureSecurityViewLoaded;

export async function ensureSettingsViewLoaded() {
    const container = document.getElementById('view-settings');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('ss-platform-name')) {
        try {
            let res = await fetch('settings/index.html').then(r => r && r.ok ? r : fetch('admin/settings/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/settings/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-settings');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch settings template:', e);
        }
    }
    if (typeof window.loadSettingsView === 'function') {
        await window.loadSettingsView();
    }
}
window.ensureSettingsViewLoaded = ensureSettingsViewLoaded;

export async function ensureRolesPermissionsViewLoaded() {
    const container = document.getElementById('view-roles-permissions');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('rp-stat-roles')) {
        try {
            let res = await fetch('roles-permissions/index.html').then(r => r && r.ok ? r : fetch('admin/roles-permissions/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/roles-permissions/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-roles-permissions');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch roles-permissions template:', e);
        }
    }
    if (typeof window.loadRolesPermissionsView === 'function') {
        await window.loadRolesPermissionsView();
    }
}
window.ensureRolesPermissionsViewLoaded = ensureRolesPermissionsViewLoaded;

export async function ensureApiDocsViewLoaded() {
    const container = document.getElementById('view-api-docs');
    if (!container) return;
    if (container.children.length === 0) {
        try {
            let res = await fetch('api-docs/index.html').then(r => r && r.ok ? r : fetch('admin/api-docs/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/api-docs/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-api-docs');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch api-docs template:', e);
        }
    }
    if (typeof window.loadApiDocsView === 'function') {
        await window.loadApiDocsView();
    }
}
window.ensureApiDocsViewLoaded = ensureApiDocsViewLoaded;

export async function ensureCommunicationsViewLoaded() {
    const container = document.getElementById('view-communications');
    if (!container) return;
    if (container.children.length === 0) {
        try {
            let res = await fetch('communications/index.html').then(r => r && r.ok ? r : fetch('admin/communications/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/communications/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-communications');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch communications template:', e);
        }
    }
    if (typeof window.loadCommunicationsView === 'function') {
        await window.loadCommunicationsView();
    }
}
window.ensureCommunicationsViewLoaded = ensureCommunicationsViewLoaded;

export async function ensureProfileViewLoaded() {
    const container = document.getElementById('view-profile');
    if (!container) return;
    if (container.children.length === 0) {
        try {
            let res = await fetch('profile/index.html').then(r => r && r.ok ? r : fetch('admin/profile/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/profile/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-profile');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch profile template:', e);
        }
    }
    if (typeof window.loadAdminProfileView === 'function') {
        await window.loadAdminProfileView();
    }
}
window.ensureProfileViewLoaded = ensureProfileViewLoaded;





export async function ensureSupportArchitectureViewLoaded() {
    const container = document.getElementById('view-support-architecture');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('support-architecture-root')) {
        try {
            let res = await fetch('support-architecture/index.html').then(r => r && r.ok ? r : fetch('admin/support-architecture/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-architecture/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-support-architecture') || doc.querySelector('#support-architecture-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-support-architecture' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.SupportArchitectureDashboard && typeof window.SupportArchitectureDashboard.init === 'function') {
                    window.SupportArchitectureDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch support architecture template:', e);
        }
    }
}
window.ensureSupportArchitectureViewLoaded = ensureSupportArchitectureViewLoaded;

export async function ensureServiceMatrixViewLoaded() {
    const container = document.getElementById('view-service-matrix');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('service-matrix-root')) {
        try {
            let res = await fetch('service-matrix/index.html').then(r => r && r.ok ? r : fetch('admin/service-matrix/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-matrix/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-service-matrix') || doc.querySelector('#service-matrix-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-service-matrix' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.ServiceMatrixDashboard && typeof window.ServiceMatrixDashboard.init === 'function') {
                    window.ServiceMatrixDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service matrix template:', e);
        }
    }
}
window.ensureServiceMatrixViewLoaded = ensureServiceMatrixViewLoaded;

export async function ensureArchitectureGovernanceViewLoaded() {
    const container = document.getElementById('view-architecture-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('architecture-governance-root')) {
        try {
            let res = await fetch('architecture-governance/index.html').then(r => r && r.ok ? r : fetch('admin/architecture-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/architecture-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-architecture-governance') || doc.querySelector('#architecture-governance-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-architecture-governance' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.ArchitectureGovernanceDashboard && typeof window.ArchitectureGovernanceDashboard.init === 'function') {
                    window.ArchitectureGovernanceDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch architecture governance template:', e);
        }
    }
}
window.ensureArchitectureGovernanceViewLoaded = ensureArchitectureGovernanceViewLoaded;

export async function ensureServiceBuildExplorerViewLoaded() {
    const container = document.getElementById('view-service-build-explorer');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.sbe-container')) {
        try {
            let res = await fetch('service-build-explorer/index.html').then(r => r && r.ok ? r : fetch('admin/service-build-explorer/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-build-explorer/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ServiceBuildExplorer && typeof window.ServiceBuildExplorer.init === 'function') {
                    window.ServiceBuildExplorer.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service build explorer template:', e);
        }
    }
}
window.ensureServiceBuildExplorerViewLoaded = ensureServiceBuildExplorerViewLoaded;

export async function ensureConfigurationGovernanceViewLoaded() {
    const container = document.getElementById('view-configuration-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.cgc-container')) {
        try {
            let res = await fetch('configuration-governance/index.html').then(r => r && r.ok ? r : fetch('admin/configuration-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/configuration-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ConfigurationGovernanceCenter && typeof window.ConfigurationGovernanceCenter.init === 'function') {
                    window.ConfigurationGovernanceCenter.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch configuration governance template:', e);
        }
    }
}
window.ensureConfigurationGovernanceViewLoaded = ensureConfigurationGovernanceViewLoaded;

export async function ensureServiceDiscoveryViewLoaded() {
    const container = document.getElementById('view-service-discovery');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.sdc-container')) {
        try {
            let res = await fetch('service-discovery/index.html').then(r => r && r.ok ? r : fetch('admin/service-discovery/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-discovery/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ServiceDiscoveryCenter && typeof window.ServiceDiscoveryCenter.init === 'function') {
                    window.ServiceDiscoveryCenter.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service discovery template:', e);
        }
    }
}
window.ensureServiceDiscoveryViewLoaded = ensureServiceDiscoveryViewLoaded;

export async function ensureGatewayControlCenterViewLoaded() {
    const container = document.getElementById('view-gateway-control-center');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.gateway-dashboard-container')) {
        try {
            let res = await fetch('gateway-control-center/index.html').then(r => r && r.ok ? r : fetch('admin/gateway-control-center/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/gateway-control-center/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initGatewayControlCenter } = await import('./gateway-control-center/script.js');
                if (typeof initGatewayControlCenter === 'function') {
                    initGatewayControlCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch gateway control center template:', e);
        }
    }
}
window.ensureGatewayControlCenterViewLoaded = ensureGatewayControlCenterViewLoaded;

export async function ensureDeploymentCenterViewLoaded() {
    const container = document.getElementById('view-deployment-center');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.deployment-container')) {
        try {
            let res = await fetch('deployment-center/index.html').then(r => r && r.ok ? r : fetch('admin/deployment-center/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/deployment-center/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initDeploymentCenter } = await import('./deployment-center/script.js');
                if (typeof initDeploymentCenter === 'function') {
                    initDeploymentCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch deployment center template:', e);
        }
    }
}
window.ensureDeploymentCenterViewLoaded = ensureDeploymentCenterViewLoaded;

export async function ensureContractGovernanceViewLoaded() {
    const container = document.getElementById('view-contract-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.contracts-container')) {
        try {
            let res = await fetch('contract-governance/index.html').then(r => r && r.ok ? r : fetch('admin/contract-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/contract-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initContractGovernanceCenter } = await import('./contract-governance/script.js');
                if (typeof initContractGovernanceCenter === 'function') {
                    initContractGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch contract governance template:', e);
        }
    }
}
window.ensureContractGovernanceViewLoaded = ensureContractGovernanceViewLoaded;

export async function ensureEventGovernanceViewLoaded() {
    const container = document.getElementById('view-event-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.events-container')) {
        try {
            let res = await fetch('event-governance/index.html').then(r => r && r.ok ? r : fetch('admin/event-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/event-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initEventGovernanceCenter } = await import('./event-governance/script.js');
                if (typeof initEventGovernanceCenter === 'function') {
                    initEventGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch event governance template:', e);
        }
    }
}
window.ensureEventGovernanceViewLoaded = ensureEventGovernanceViewLoaded;

export async function ensurePersistenceGovernanceViewLoaded() {
    const container = document.getElementById('view-persistence-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.persistence-container')) {
        try {
            let res = await fetch('persistence-governance/index.html').then(r => r && r.ok ? r : fetch('admin/persistence-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/persistence-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initPersistenceGovernanceCenter } = await import('./persistence-governance/script.js');
                if (typeof initPersistenceGovernanceCenter === 'function') {
                    initPersistenceGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch persistence governance template:', e);
        }
    }
}
window.ensurePersistenceGovernanceViewLoaded = ensurePersistenceGovernanceViewLoaded;

export async function ensureDatabaseMigrationsViewLoaded() {
    const container = document.getElementById('view-database-migrations');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.migration-container')) {
        try {
            let res = await fetch('database-migrations/index.html').then(r => r && r.ok ? r : fetch('admin/database-migrations/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/database-migrations/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initMigrationGovernanceCenter } = await import('./database-migrations/script.js');
                if (typeof initMigrationGovernanceCenter === 'function') {
                    initMigrationGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch database migrations template:', e);
        }
    }
}
window.ensureDatabaseMigrationsViewLoaded = ensureDatabaseMigrationsViewLoaded;

export async function ensureEventDeliveryViewLoaded() {
    const container = document.getElementById('view-event-delivery');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.delivery-container')) {
        try {
            let res = await fetch('event-delivery/index.html').then(r => r && r.ok ? r : fetch('admin/event-delivery/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/event-delivery/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initReliableDeliveryCenter } = await import('./event-delivery/script.js');
                if (typeof initReliableDeliveryCenter === 'function') {
                    initReliableDeliveryCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch event delivery template:', e);
        }
    }
}
window.ensureEventDeliveryViewLoaded = ensureEventDeliveryViewLoaded;

export async function ensureSupportIdentityViewLoaded() {
    const container = document.getElementById('view-support-identity');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.identity-container')) {
        try {
            let res = await fetch('support-identity/index.html').then(r => r && r.ok ? r : fetch('admin/support-identity/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-identity/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initSupportIdentityCenter } = await import('./support-identity/script.js');
                if (typeof initSupportIdentityCenter === 'function') {
                    initSupportIdentityCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch support identity template:', e);
        }
    }
}
window.ensureSupportIdentityViewLoaded = ensureSupportIdentityViewLoaded;

export async function ensureAuthorizationGovernanceViewLoaded() {
    const container = document.getElementById('view-authorization-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.auth-gov-container')) {
        try {
            let res = await fetch('authorization-governance/index.html').then(r => r && r.ok ? r : fetch('admin/authorization-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/authorization-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./authorization-governance/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch authorization governance template:', e);
        }
    }
}
window.ensureAuthorizationGovernanceViewLoaded = ensureAuthorizationGovernanceViewLoaded;

export async function ensureTeamGovernanceViewLoaded() {
    const container = document.getElementById('view-team-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.team-gov-container')) {
        try {
            let res = await fetch('team-governance/index.html').then(r => r && r.ok ? r : fetch('admin/team-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/team-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./team-governance/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch team governance template:', e);
        }
    }
}
window.ensureTeamGovernanceViewLoaded = ensureTeamGovernanceViewLoaded;

export async function ensureCustomerVerificationViewLoaded() {
    const container = document.getElementById('view-customer-verification');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.verification-container')) {
        try {
            let res = await fetch('customer-verification/index.html').then(r => r && r.ok ? r : fetch('admin/customer-verification/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/customer-verification/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./customer-verification/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch customer verification template:', e);
        }
    }
}
window.ensureCustomerVerificationViewLoaded = ensureCustomerVerificationViewLoaded;

export async function ensureTenantIsolationViewLoaded() {
    const container = document.getElementById('view-tenant-isolation');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.tenant-iso-container')) {
        try {
            let res = await fetch('tenant-isolation/index.html').then(r => r && r.ok ? r : fetch('admin/tenant-isolation/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/tenant-isolation/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./tenant-isolation/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch tenant isolation template:', e);
        }
    }
}
window.ensureTenantIsolationViewLoaded = ensureTenantIsolationViewLoaded;

export async function ensureSupportTicketsViewLoaded() {
    // Dedicated role workspace redirect - support tickets belong in /app/support-agent/
    window.location.replace('/app/support-agent/');
}
window.ensureSupportTicketsViewLoaded = ensureSupportTicketsViewLoaded;
