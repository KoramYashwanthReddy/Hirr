/* ==========================================================================
   HYRR ADMIN CONSOLE - CORE CONTROLLER
   ========================================================================== */
import { adminApi } from '../js/api/admin-api.js';
import { storage } from '../js/core/storage.js';
import { authApi } from '../js/api/auth-api.js';

document.addEventListener('DOMContentLoaded', async () => {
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
    await safeRun(async () => { if (typeof window.ensureApplicationsViewLoaded === 'function') await window.ensureApplicationsViewLoaded(); }, 'ensureApplicationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureInterviewsViewLoaded === 'function') await window.ensureInterviewsViewLoaded(); }, 'ensureInterviewsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureAutomationsViewLoaded === 'function') await window.ensureAutomationsViewLoaded(); }, 'ensureAutomationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureReportsViewLoaded === 'function') await window.ensureReportsViewLoaded(); }, 'ensureReportsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureAuditLogsViewLoaded === 'function') await window.ensureAuditLogsViewLoaded(); }, 'ensureAuditLogsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureIntegrationsViewLoaded === 'function') await window.ensureIntegrationsViewLoaded(); }, 'ensureIntegrationsViewLoaded');
    await safeRun(async () => { if (typeof window.ensureBillingViewLoaded === 'function') await window.ensureBillingViewLoaded(); }, 'ensureBillingViewLoaded');
    await safeRun(async () => { if (typeof window.ensureSupportViewLoaded === 'function') await window.ensureSupportViewLoaded(); }, 'ensureSupportViewLoaded');
    await safeRun(async () => { if (typeof window.ensureFeaturesViewLoaded === 'function') await window.ensureFeaturesViewLoaded(); }, 'ensureFeaturesViewLoaded');
});

/* DYNAMIC TEMPLATE LOADER HELPERS */
export async function ensureDashboardViewLoaded() {
    const container = document.getElementById('view-dashboard');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('stat-total-users')) {
        try {
            let res = await fetch('dashboard/dashboard.html').then(r => r && r.ok ? r : fetch('admin/dashboard/dashboard.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/dashboard/dashboard.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-dashboard');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
                if (typeof window.initDashboardCharts === 'function') window.initDashboardCharts();
            }
        } catch (e) {
            console.warn('Could not fetch dashboard template:', e);
        }
    }
}
window.ensureDashboardViewLoaded = ensureDashboardViewLoaded;

export async function ensureUsersViewLoaded() {
    const container = document.getElementById('view-users');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-users-directory')) {
        try {
            let res = await fetch('users/users.html').then(r => r && r.ok ? r : fetch('admin/users/users.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/users/users.html').catch(() => null);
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
            let res = await fetch('companies/companies.html').then(r => r && r.ok ? r : fetch('admin/companies/companies.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/companies/companies.html').catch(() => null);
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
            let res = await fetch('applications/applications.html').then(r => r && r.ok ? r : fetch('admin/applications/applications.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/applications/applications.html').catch(() => null);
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
            let res = await fetch('interviews/interviews.html').then(r => r && r.ok ? r : fetch('admin/interviews/interviews.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/interviews/interviews.html').catch(() => null);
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
            let res = await fetch('automation/automation.html').then(r => r && r.ok ? r : fetch('admin/automation/automation.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/automation/automation.html').catch(() => null);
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
            let res = await fetch('reports/reports.html').then(r => r && r.ok ? r : fetch('admin/reports/reports.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/reports/reports.html').catch(() => null);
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
            let res = await fetch('audit-logs/audit-logs.html').then(r => r && r.ok ? r : fetch('admin/audit-logs/audit-logs.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/audit-logs/audit-logs.html').catch(() => null);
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
            let res = await fetch('integrations/integrations.html').then(r => r && r.ok ? r : fetch('admin/integrations/integrations.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/integrations/integrations.html').catch(() => null);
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
            let res = await fetch('support/support.html').then(r => r && r.ok ? r : fetch('admin/support/support.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/support/support.html').catch(() => null);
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
export async function ensureBillingViewLoaded() {
    const container = document.getElementById('view-billing');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('bs-table-tbody')) {
        try {
            let res = await fetch('billing/billing.html').then(r => r && r.ok ? r : fetch('admin/billing/billing.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/billing/billing.html').catch(() => null);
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
            let res = await fetch('features/features.html').then(r => r && r.ok ? r : fetch('admin/features/features.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/admin/features/features.html').catch(() => null);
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




