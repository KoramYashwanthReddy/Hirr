/**
 * HYRR Super Admin - Shared Left Navigation Sidebar Component
 * Location: static/app/superadmin/components/sidebar/sidebar.js
 */
window.SuperAdminSidebar = {
    render() {
        const currentPath = window.location.pathname;
        const currentSearch = window.location.search;
        const currentHash = window.location.hash;

        let userName = 'System Super Admin';
        let userEmail = 'superadmin@hyrrapp.com';
        let userInitials = 'SA';

        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const user = JSON.parse(userStr);
                if (user.fullName) userName = user.fullName;
                if (user.email) userEmail = user.email;
                if (user.fullName || user.username) {
                    userInitials = (user.fullName || user.username).split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                }
            }
        } catch (e) { }

        const isDashboard = currentPath.includes('/dashboard') || currentPath === '/app/superadmin/' || currentPath === '/app/superadmin';
        const isAdmins = currentPath.includes('/administrators');
        const isSuspended = currentSearch.includes('status=SUSPENDED') || currentPath.includes('/suspended') || currentHash.includes('suspended');
        const isDeleted = currentSearch.includes('status=DELETED') || currentPath.includes('/deleted') || currentHash.includes('deleted');
        const isUsers = (currentPath.includes('/users') || currentHash.includes('users-directory')) && !isSuspended && !isDeleted;
        const isCompanies = currentPath.includes('/companies') || currentHash.includes('companies');
        const isVerification = currentPath.includes('/verification') || currentHash.includes('verification');
        const isJobs = currentPath.includes('/jobs') || currentHash.includes('jobs');
        const isApps = currentPath.includes('/applications') || currentHash.includes('applications');
        const isInterviews = currentPath.includes('/interviews') || currentHash.includes('interviews');
        const isModeration = currentPath.includes('/moderation') || currentHash.includes('moderation');
        const isAutomation = currentPath.includes('/automation') || currentHash.includes('automation');
        const isAnalytics = currentPath.includes('/analytics') || currentHash.includes('analytics');
        const isReports = currentPath.includes('/reports') || currentHash.includes('reports');
        const isAudit = currentPath.includes('/audit-logs') || currentHash.includes('audit-logs');
        const isDiagnostics = currentPath.includes('/system-diagnostics') || currentHash.includes('diagnostics');
        const isBilling = currentPath.includes('/billing') || currentHash.includes('billing');
        const isComms = currentPath.includes('/communications') || currentHash.includes('communications');
        const isFeatures = currentPath.includes('/features') || currentHash.includes('features');
        const isIntegrations = currentPath.includes('/integrations') || currentHash.includes('integrations');
        const isApiDocs = currentPath.includes('/api-docs') || currentHash.includes('api-docs');
        const isSettings = currentPath.includes('/settings') || currentHash.includes('settings');

        const html = `
            <div class="sa-sidebar-header">
                <div class="sa-brand-logo" style="background:#0F172A; border-radius:8px; width:32px; height:32px; display:flex; align-items:center; justify-content:center;">
                    <span style="color:#FFFFFF; font-weight:700; font-size:1rem; line-height:1;">H</span>
                </div>
                <div class="sa-brand-meta">
                    <div class="sa-brand-title-row">
                        <span class="sa-brand-name">Hyrr</span>
                        <span class="sa-brand-badge">SUPER ADMIN</span>
                    </div>
                    <span class="sa-brand-subtitle">Platform Control</span>
                </div>
            </div>

            <nav class="sa-sidebar-nav">
                <!-- DASHBOARD -->
                <div class="sa-nav-group">
                    <a class="sa-nav-item ${isDashboard ? 'active' : ''}" id="nav-dashboard" data-view="dashboard" href="/app/superadmin/dashboard/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/></svg>
                        Dashboard
                    </a>
                </div>

                <!-- USER MANAGEMENT -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">USER MANAGEMENT</div>
                    <a class="sa-nav-item ${isAdmins ? 'active' : ''}" id="nav-administrators" data-view="administrators" href="/app/superadmin/administrators/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Administrators
                    </a>
                    <a class="sa-nav-item ${isUsers ? 'active' : ''}" id="nav-users-directory" data-view="users-directory" href="/app/superadmin/users/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                        Users Directory
                    </a>
                    <a class="sa-nav-item ${isSuspended ? 'active' : ''}" id="nav-suspended-users" data-view="suspended-users" href="/app/superadmin/users/?status=SUSPENDED" style="display:flex; justify-content:space-between; align-items:center;">
                        <span style="display:flex; align-items:center; gap:10px;">
                            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                            Suspended Users
                        </span>
                        <span id="sidebar-suspended-badge" style="background:#FEF2F2; color:#DC2626; font-size:0.68rem; font-weight:600; padding:2px 7px; border-radius:9999px;">0</span>
                    </a>
                    <a class="sa-nav-item ${isDeleted ? 'active' : ''}" id="nav-deleted-users" data-view="deleted-users" href="/app/superadmin/users/?status=DELETED" style="display:flex; justify-content:space-between; align-items:center;">
                        <span style="display:flex; align-items:center; gap:10px;">
                            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            Deleted Users Pool
                        </span>
                        <span id="sidebar-deleted-badge" style="background:#FFF1F2; color:#E11D48; font-size:0.68rem; font-weight:600; padding:2px 7px; border-radius:9999px;">0</span>
                    </a>
                </div>

                <!-- ORGANIZATION MANAGEMENT -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">ORGANIZATION MANAGEMENT</div>
                    <a class="sa-nav-item ${isCompanies ? 'active' : ''}" id="nav-companies" data-view="companies" href="/app/superadmin/companies/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>
                        Companies
                    </a>
                    <a class="sa-nav-item ${isVerification ? 'active' : ''}" id="nav-company-verifications" data-view="company-verifications" href="/app/superadmin/verification/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        Verification Center
                    </a>
                </div>

                <!-- PLATFORM OPERATIONS -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">PLATFORM OPERATIONS</div>
                    <a class="sa-nav-item ${isJobs ? 'active' : ''}" id="nav-jobs" data-view="jobs" href="/app/superadmin/jobs/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2"/></svg>
                        Jobs
                    </a>
                    <a class="sa-nav-item ${isApps ? 'active' : ''}" id="nav-applications" data-view="applications" href="/app/superadmin/applications/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/></svg>
                        Applications
                    </a>
                    <a class="sa-nav-item ${isInterviews ? 'active' : ''}" id="nav-interviews" data-view="interviews" href="/app/superadmin/interviews/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        Interviews
                    </a>
                    <a class="sa-nav-item ${isModeration ? 'active' : ''}" id="nav-moderation" data-view="moderation" href="/app/superadmin/moderation/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Moderation
                    </a>
                    <a class="sa-nav-item ${isAutomation ? 'active' : ''}" id="nav-automation" data-view="automation" href="/app/superadmin/automation/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v4M12 18v4M4.93 4.93l2.83 2.83M16.24 16.24l2.83 2.83M2 12h4M18 12h4"/></svg>
                        Automation
                    </a>
                </div>

                <!-- ANALYTICS & REPORTING -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">ANALYTICS & REPORTING</div>
                    <a class="sa-nav-item ${isAnalytics ? 'active' : ''}" id="nav-analytics" data-view="analytics" href="/app/superadmin/analytics/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                        Analytics
                    </a>
                    <a class="sa-nav-item ${isReports ? 'active' : ''}" id="nav-reports" data-view="reports" href="/app/superadmin/reports/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/></svg>
                        Reports
                    </a>
                </div>

                <!-- SECURITY & MONITORING -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">SECURITY & MONITORING</div>
                    <a class="sa-nav-item ${isAudit ? 'active' : ''}" id="nav-audit-logs" data-view="audit-logs" href="/app/superadmin/audit-logs/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Security Audit Logs
                    </a>
                    <a class="sa-nav-item ${isDiagnostics ? 'active' : ''}" id="nav-diagnostics" data-view="diagnostics" href="/app/superadmin/system-diagnostics/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                        System Health
                    </a>
                </div>

                <!-- PLATFORM MANAGEMENT -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">PLATFORM MANAGEMENT</div>
                    <a class="sa-nav-item ${isBilling ? 'active' : ''}" id="nav-billing" data-view="billing" href="/app/superadmin/billing/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>
                        Billing &amp; Subscriptions
                    </a>
                    <a class="sa-nav-item ${isComms ? 'active' : ''}" id="nav-communications" data-view="communications" href="/app/superadmin/communications/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        Communications
                    </a>
                    <a class="sa-nav-item ${isFeatures ? 'active' : ''}" id="nav-features" data-view="features" href="/app/superadmin/features/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/></svg>
                        Features
                    </a>
                    <a class="sa-nav-item ${isIntegrations ? 'active' : ''}" id="nav-integrations" data-view="integrations" href="/app/superadmin/integrations/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/></svg>
                        Integrations
                    </a>
                    <a class="sa-nav-item ${isApiDocs ? 'active' : ''}" id="nav-api-docs" data-view="api-docs" href="/app/superadmin/api-docs/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/></svg>
                        API Documentation
                    </a>
                </div>

                <!-- PLATFORM SETTINGS -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">PLATFORM SETTINGS</div>
                    <a class="sa-nav-item ${isSettings ? 'active' : ''}" id="nav-settings" data-view="settings" href="/app/superadmin/settings/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 1 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                        Platform Settings
                    </a>
                </div>
            </nav>

            <div class="sa-sidebar-footer">
                <div class="sa-user-profile-group" title="${userName} (${userEmail})">
                    <div class="sa-user-avatar">${userInitials}</div>
                    <div class="sa-user-info">
                        <span class="sa-user-name">${userName}</span>
                        <span class="sa-user-role">${userEmail}</span>
                    </div>
                </div>
                <button class="sa-sidebar-signout-btn" id="btn-sa-signout" title="Sign Out">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
                        <polyline points="16 17 21 12 16 7"></polyline>
                        <line x1="21" y1="12" x2="9" y2="12"></line>
                    </svg>
                </button>
            </div>
        `;

        let sidebarEl = document.querySelector('.sa-sidebar');
        if (sidebarEl) {
            sidebarEl.innerHTML = html;
            this.bindEvents();
        }
    },

    bindEvents() {
        const signoutBtn = document.getElementById('btn-sa-signout');
        if (signoutBtn) {
            signoutBtn.addEventListener('click', () => {
                localStorage.removeItem('hyrr_access_token');
                localStorage.removeItem('auth_token');
                localStorage.removeItem('token');
                localStorage.removeItem('hyrr_user');
                localStorage.removeItem('user');
                window.location.replace('/auth/login/');
            });
        }
    }
};
