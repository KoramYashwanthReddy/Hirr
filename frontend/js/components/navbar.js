import { storage } from '../core/storage.js';
import { authApi } from '/auth/login/api.js';

function getRoleWorkspaceUrl(role) {
    switch (role) {
        case 'SUPER_ADMIN':        return '/app/superadmin/';
        case 'ADMIN':              return '/app/admin/';
        case 'COMPANY_OWNER':      return '/app/company-owner/dashboard/';
        case 'COMPANY_ADMIN':      return '/app/company-admin/';
        case 'RECRUITER':          return '/app/recruiter/';
        case 'HIRING_MANAGER':     return '/app/hiring-manager/';
        case 'INTERVIEWER':        return '/app/interviewer/';
        case 'SUPPORT_AGENT':      return '/app/support-agent/';
        case 'SUPPORT_SPECIALIST': return '/app/support-specialist/';
        case 'SUPPORT_LEAD':       return '/app/support-lead/';
        case 'SUPPORT_MANAGER':    return '/app/support-manager/';
        case 'SUPPORT_ADMIN':      return '/app/support-admin/';
        case 'SUPPORT_AUDITOR':    return '/app/support-auditor/';
        case 'TECHNICAL_SUPPORT_SPECIALIST': return '/app/technical-support-specialist/';
        case 'BILLING_SUPPORT_SPECIALIST':   return '/app/billing-support-specialist/';
        case 'TRUST_SAFETY_SPECIALIST':      return '/app/trust-safety-specialist/';
        case 'SUPPORT_TEAM_LEAD':            return '/app/support-team-lead/';
        case 'ESCALATION_MANAGER':           return '/app/escalation-manager/';
        case 'CUSTOMER_SUCCESS_MANAGER':     return '/app/customer-success-manager/';
        case 'SUPPORT_QUALITY_AUDITOR':      return '/app/support-quality-auditor/';
        case 'USER':               return '/app/user/';
        case 'CANDIDATE':          return '/app/user/';
        default:                   return '/app/user/';
    }
}

export function initNavbar() {
    const navbar = document.querySelector('.navbar');
    if (!navbar) return;

    window.addEventListener('scroll', () => {
        if (window.scrollY > 20) {
            navbar.classList.add('scrolled');
        } else {
            navbar.classList.remove('scrolled');
        }
    });

    updateAuthNav();

    window.addEventListener('pageshow', () => {
        updateAuthNav();
    });
}

export async function updateAuthNav() {
    const navActions = document.querySelector('.nav-actions');
    const mobileActions = document.querySelector('.mobile-nav-actions');
    if (!navActions) return;

    const token = storage.getToken();
    let currentUser = storage.getUser();

    if (token && !currentUser) {
        try {
            const res = await authApi.getCurrentUser();
            if (res && res.data) {
                currentUser = res.data;
            }
        } catch {
            storage.clearAuth();
            currentUser = null;
        }
    }

    if (token && currentUser) {
        const workspaceUrl = getRoleWorkspaceUrl(currentUser.role);
        const authHtml = `
            <a href="/app/user/help/help.html" class="btn btn-ghost btn-sm" style="color:var(--color-text-secondary);margin-right:4px;">Support</a>
            <a href="${workspaceUrl}" class="btn btn-primary btn-sm" style="display:inline-flex;align-items:center;gap:6px;font-weight:600;">
                <span>Go to Workspace</span>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
            </a>
            <button id="btn-signout" class="btn btn-ghost btn-sm" style="color:var(--color-text-secondary);">Sign Out</button>
        `;
        navActions.innerHTML = authHtml;
        if (mobileActions) mobileActions.innerHTML = authHtml;

        document.querySelectorAll('#btn-signout').forEach(btn => {
            btn.addEventListener('click', async () => {
                try { await authApi.logout(); } catch(e){}
                storage.clearAuth();
                window.location.reload();
            });
        });
    } else {
        const unauthHtml = `
            <a href="/app/user/help/help.html" class="btn btn-ghost btn-sm" style="color:var(--color-text-secondary);">Support</a>
            <a href="/auth/login/" class="btn btn-ghost btn-sm">Log In</a>
            <a href="/auth/register/" class="btn btn-primary btn-sm">Get Started</a>
        `;
        navActions.innerHTML = unauthHtml;
        if (mobileActions) mobileActions.innerHTML = unauthHtml;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}