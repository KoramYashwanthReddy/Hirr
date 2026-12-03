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
        const isWorkflow = currentPath.includes('/verification-workflow');
        const isVerification = (currentPath.includes('/verification') || currentHash.includes('verification')) && !isWorkflow;
        const isJobs = currentPath.includes('/jobs') || currentHash.includes('jobs');
        const isApps = currentPath.includes('/applications') || currentHash.includes('applications');
        const isInterviews = currentPath.includes('/interviews') || currentHash.includes('interviews');
        const isCalendar = currentPath.includes('/calendar') || currentHash.includes('calendar');
        const isModeration = currentPath.includes('/moderation') || currentHash.includes('moderation');
        const isAutomation = (currentPath.includes('/automation') || currentHash.includes('automation')) && !currentPath.includes('workflow-automation') && !currentHash.includes('workflow-automation');
        const isWfAutomation = currentPath.includes('/workflow-automation') || currentHash.includes('workflow-automation');
        const isAnalytics = (currentPath.includes('/analytics') || currentHash.includes('analytics')) && !currentPath.includes('feature-analytics') && !currentHash.includes('feature-analytics');
        const isRecGov = currentPath.includes('/recommendation-governance') || currentHash.includes('recommendation-governance');
        const isReports = currentPath.includes('/reports') || currentHash.includes('reports');
        const isAudit = currentPath.includes('/audit-logs') || currentHash.includes('audit-logs');
        const isDiagnostics = currentPath.includes('/system-diagnostics') || currentHash.includes('diagnostics');
        const isObservability = currentPath.includes('/observability') || currentHash.includes('observability');
        const isOperations = currentPath.includes('/operations') || currentHash.includes('operations');
        const isMessaging = currentPath.includes('/messaging') || currentHash.includes('messaging');
        const isCache = currentPath.includes('/cache') || currentHash.includes('cache');
        const isSearchGov = currentPath.includes('/search-governance') || currentHash.includes('search-governance');
        const isBilling = currentPath.includes('/billing') || currentHash.includes('billing');
        const isNotifControl = currentPath.includes('/notification-control-center') || currentHash.includes('notification-control-center');
        const isEmailStudio = currentPath.includes('/email-template-studio') || currentHash.includes('email-template-studio');
        const isComms = (currentPath.includes('/communications') || currentHash.includes('communications')) && !isNotifControl && !isEmailStudio;
        const isFeatures = currentPath.includes('/features') || currentHash.includes('features');
        const isEnvironments = currentPath.includes('/environments') || currentHash.includes('environments');
        const isTargeting = currentPath.includes('/targeting') || currentHash.includes('targeting');
        const isRollouts = currentPath.includes('/rollouts') || currentHash.includes('rollouts');
        const isSchedules = currentPath.includes('/schedules') || currentHash.includes('schedules');
        const isOverrides = currentPath.includes('/company-overrides') || currentHash.includes('company-overrides');
        const isDependencies = currentPath.includes('/dependencies') || currentHash.includes('dependencies');
        const isFeatureAnalytics = currentPath.includes('/feature-analytics') || currentHash.includes('feature-analytics');
        const isFeatureAudit = currentPath.includes('/feature-audit') || currentHash.includes('feature-audit');
        const isIntegrations = currentPath.includes('/integrations') || currentHash.includes('integrations');
        const isApiDocs = currentPath.includes('/api-docs') || currentHash.includes('api-docs');
        const isSettings = currentPath.includes('/settings') || currentHash.includes('settings');
        const isAuditExplorer = currentPath.includes('/superadmin/referrals/audit') || currentHash.includes('referrals-audit');
        const isReferralAnalytics = currentPath.includes('/superadmin/referrals/analytics') || currentHash.includes('referrals-analytics');
        const isDualControl = currentPath.includes('/superadmin/governance/dual-control') || currentHash.includes('governance-dual-control');
        const isFinancialDashboard = currentPath.includes('/superadmin/referrals/financial') || currentHash.includes('referrals-financial');
        const isDisputes = currentPath.includes('/superadmin/referrals/disputes') || currentHash.includes('referrals-disputes');
        const isKillSwitchConsole = currentPath.includes('/superadmin/referrals/killswitch') || currentHash.includes('referrals-killswitch');
        const isPolicyConsole = (currentPath.includes('/superadmin/referrals/policies') || currentHash.includes('referrals-policies')) && !isKillSwitchConsole && !isFinancialDashboard && !isDisputes && !isAuditExplorer && !isReferralAnalytics;
        const isFraudInvestigations = (currentPath.includes('/superadmin/referrals/investigations') || currentHash.includes('referrals-fraud-investigations')) && !isPolicyConsole && !isKillSwitchConsole && !isFinancialDashboard && !isDisputes && !isAuditExplorer && !isReferralAnalytics;
        const isReferralCommandCenter = (currentPath.includes('/superadmin/referrals') || currentHash.includes('referrals-command-center')) && !isFraudInvestigations && !isPolicyConsole && !isKillSwitchConsole && !isFinancialDashboard && !isDisputes && !isAuditExplorer && !isReferralAnalytics;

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
                    <a class="sa-nav-item ${isWorkflow ? 'active' : ''}" id="nav-workflow-configuration" data-view="workflow-configuration" href="/app/superadmin/verification-workflow/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>
                        Workflow Engine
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
                    <a class="sa-nav-item ${isCalendar ? 'active' : ''}" id="nav-calendar" data-view="calendar" href="/app/superadmin/calendar/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        Calendar
                    </a>
                    <a class="sa-nav-item ${isModeration ? 'active' : ''}" id="nav-moderation" data-view="moderation" href="/app/superadmin/moderation/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Moderation
                    </a>
                    <a class="sa-nav-item ${isAutomation ? 'active' : ''}" id="nav-automation" data-view="automation" href="/app/superadmin/automation/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v4M12 18v4M4.93 4.93l2.83 2.83M16.24 16.24l2.83 2.83M2 12h4M18 12h4"/></svg>
                        Automation
                    </a>
                    <a class="sa-nav-item ${isWfAutomation ? 'active' : ''}" id="nav-workflow-automation" data-view="workflow-automation" href="/app/superadmin/workflow-automation/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>
                        Workflow Rules &amp; Kill Switch
                    </a>
                    <a class="sa-nav-item ${isReferralCommandCenter ? 'active' : ''}" id="nav-referral-command-center" data-view="referral-command-center" href="/app/superadmin/referrals/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        Referral Command Center
                    </a>
                    <a class="sa-nav-item ${isPolicyConsole ? 'active' : ''}" id="nav-referral-policies" data-view="referral-policies" href="/app/superadmin/referrals/policies/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M7 8h10"/><path d="M7 12h10"/><path d="M7 16h6"/></svg>
                        Referral Policies &amp; Governance
                    </a>
                    <a class="sa-nav-item ${isFraudInvestigations ? 'active' : ''}" id="nav-referral-investigations" data-view="referral-investigations" href="/app/superadmin/referrals/investigations/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                        Fraud &amp; Risk Queue
                    </a>
                    <a class="sa-nav-item ${isKillSwitchConsole ? 'active' : ''}" id="nav-referral-killswitch" data-view="referral-killswitch" href="/app/superadmin/referrals/killswitch/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                        Emergency Kill Switch
                    </a>
                    <a class="sa-nav-item ${isFinancialDashboard ? 'active' : ''}" id="nav-referral-financial" data-view="referral-financial" href="/app/superadmin/referrals/financial/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                        Financial &amp; Liability
                    </a>
                    <a class="sa-nav-item ${isDisputes ? 'active' : ''}" id="nav-referral-disputes" data-view="referral-disputes" href="/app/superadmin/referrals/disputes/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                        Disputes &amp; Adjustments
                    </a>
                    <a class="sa-nav-item ${isAuditExplorer ? 'active' : ''}" id="nav-referral-audit" data-view="referral-audit" href="/app/superadmin/referrals/audit/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/><path d="M11 8v6"/><path d="M8 11h6"/></svg>
                        Audit Explorer &amp; Reports
                    </a>
                    <a class="sa-nav-item ${isReferralAnalytics ? 'active' : ''}" id="nav-referral-analytics" data-view="referral-analytics" href="/app/superadmin/referrals/analytics/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/></svg>
                        Referral Analytics
                    </a>
                    <a class="sa-nav-item ${isDualControl ? 'active' : ''}" id="nav-dual-control" data-view="dual-control" href="/app/superadmin/governance/dual-control/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg>
                        Dual-Control Approvals
                    </a>
                </div>

                <!-- ANALYTICS & REPORTING -->
                <div class="sa-nav-group">
                    <div class="sa-nav-header">ANALYTICS & REPORTING</div>
                    <a class="sa-nav-item ${isAnalytics ? 'active' : ''}" id="nav-analytics" data-view="analytics" href="/app/superadmin/analytics/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                        Analytics
                    </a>
                    <a class="sa-nav-item ${isRecGov ? 'active' : ''}" id="nav-recommendation-governance" data-view="recommendation-governance" href="/app/superadmin/recommendation-governance/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><circle cx="12" cy="11" r="3"/></svg>
                        Recommendation Governance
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
                    <a class="sa-nav-item ${isObservability ? 'active' : ''}" id="nav-observability" data-view="observability" href="/app/superadmin/observability/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M3 12h3M18 12h3M12 3v3M12 18v3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M5.6 18.4l2.1-2.1M16.3 7.7l2.1-2.1"/></svg>
                        Observability &amp; Tracing
                    </a>
                    <a class="sa-nav-item ${isOperations ? 'active' : ''}" id="nav-operations" data-view="operations" href="/app/superadmin/operations/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><circle cx="12" cy="11" r="3"/></svg>
                        Operations &amp; Governance
                    </a>
                    <a class="sa-nav-item ${isMessaging ? 'active' : ''}" id="nav-messaging" data-view="messaging" href="/app/superadmin/messaging/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/><line x1="9" y1="10" x2="15" y2="10"/></svg>
                        Messaging Reliability &amp; DLQ
                    </a>
                    <a class="sa-nav-item ${isCache ? 'active' : ''}" id="nav-cache" data-view="cache" href="/app/superadmin/cache/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/></svg>
                        Distributed Cache &amp; Redis
                    </a>
                    <a class="sa-nav-item ${isSearchGov ? 'active' : ''}" id="nav-search-governance" data-view="search-governance" href="/app/superadmin/search-governance/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        Search Platform Governance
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
                    <a class="sa-nav-item ${isNotifControl ? 'active' : ''}" id="nav-notification-control-center" data-view="notification-control-center" href="/app/superadmin/notification-control-center/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                        Notification Control
                    </a>
                    <a class="sa-nav-item ${isEmailStudio ? 'active' : ''}" id="nav-email-template-studio" data-view="email-template-studio" href="/app/superadmin/email-template-studio/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        Email Template Studio
                    </a>
                    <a class="sa-nav-item ${isFeatures ? 'active' : ''}" id="nav-features" data-view="features" href="/app/superadmin/features/">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/></svg>
                        Features
                    </a>
                    <a class="sa-nav-item ${isEnvironments ? 'active' : ''}" id="nav-environments" data-view="environments" href="/app/superadmin/environments/environment.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="8" rx="2" ry="2"/><rect x="2" y="14" width="20" height="8" rx="2" ry="2"/><line x1="6" y1="6" x2="6.01" y2="6"/><line x1="6" y1="18" x2="6.01" y2="18"/></svg>
                        Environments
                    </a>
                    <a class="sa-nav-item ${isTargeting ? 'active' : ''}" id="nav-targeting" data-view="targeting" href="/app/superadmin/targeting/targeting.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><circle cx="12" cy="12" r="6"/><circle cx="12" cy="12" r="2"/></svg>
                        Targeting &amp; Scope
                    </a>
                    <a class="sa-nav-item ${isRollouts ? 'active' : ''}" id="nav-rollouts" data-view="rollouts" href="/app/superadmin/rollouts/rollout.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20V10M18 20V4M6 20v-4"/></svg>
                        Rollouts
                    </a>
                    <a class="sa-nav-item ${isSchedules ? 'active' : ''}" id="nav-schedules" data-view="schedules" href="/app/superadmin/schedules/schedule.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        Feature Schedules
                    </a>
                    <a class="sa-nav-item ${isOverrides ? 'active' : ''}" id="nav-company-overrides" data-view="company-overrides" href="/app/superadmin/company-overrides/company-overrides.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        Company Overrides
                    </a>
                    <a class="sa-nav-item ${isDependencies ? 'active' : ''}" id="nav-feature-dependencies" data-view="feature-dependencies" href="/app/superadmin/dependencies/dependencies.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="6" cy="6" r="3"/><circle cx="18" cy="18" r="3"/><line x1="8.5" y1="8.5" x2="15.5" y2="15.5"/><line x1="8.5" y1="6" x2="15.5" y2="6"/><line x1="18" y1="8.5" x2="18" y2="15.5"/></svg>
                        Dependencies
                    </a>
                    <a class="sa-nav-item ${isFeatureAnalytics ? 'active' : ''}" id="nav-feature-analytics" data-view="feature-analytics" href="/app/superadmin/feature-analytics/analytics.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/><path d="M2 20h20"/></svg>
                        Feature Analytics
                    </a>
                    <a class="sa-nav-item ${isFeatureAudit ? 'active' : ''}" id="nav-feature-audit" data-view="feature-audit" href="/app/superadmin/feature-audit/audit.html">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Feature Audit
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

        let sidebarEl = document.querySelector('.sa-sidebar, .sa-sidebar-container, #sidebar-container');
        if (sidebarEl) {
            sidebarEl.innerHTML = html;
            this.bindEvents();
        }
        return html;
    },

    async logout() {
        const signoutBtn = document.getElementById('btn-sa-signout');
        if (signoutBtn) {
            signoutBtn.disabled = true;
            signoutBtn.style.opacity = '0.5';
            signoutBtn.style.cursor = 'wait';
        }

        try {
            // 1. Fetch CSRF token for secure state-changing POST /api/auth/logout
            let csrfToken = null;
            try {
                const csrfRes = await fetch('/api/auth/csrf', {
                    method: 'GET',
                    headers: { 'Accept': 'application/json' },
                    credentials: 'include'
                });
                if (csrfRes.ok) {
                    const csrfData = await csrfRes.json().catch(() => null);
                    csrfToken = csrfData?.data?.token || csrfData?.token;
                }
            } catch (e) {
                // Non-blocking fallback
            }

            // 2. Call backend to invalidate refresh token & expire HYRR_REFRESH_TOKEN cookie
            const token = localStorage.getItem('hyrr_access_token') ||
                          localStorage.getItem('token') ||
                          localStorage.getItem('auth_token') ||
                          localStorage.getItem('jwt');
            const headers = { 'Accept': 'application/json' };
            if (csrfToken) {
                headers['X-XSRF-TOKEN'] = csrfToken;
                headers['X-CSRF-TOKEN'] = csrfToken;
            }
            if (token) {
                headers['Authorization'] = `Bearer ${token}`;
            }

            await fetch('/api/auth/logout', {
                method: 'POST',
                headers,
                credentials: 'include'
            }).catch(() => null);
        } catch (e) {
            // Client cleanup must always proceed
        } finally {
            // 3. Clear all authentication, user, and session artifacts from localStorage
            const KEYS_TO_REMOVE = [
                'hyrr_access_token',
                'auth_token',
                'token',
                'hyrr_auth_token',
                'hyrr_token',
                'careertrack_token',
                'jwt',
                'hyrr_refresh_token',
                'refresh_token',
                'hyrr_user_data',
                'user',
                'hyrr_user',
                'user_info',
                'user_email',
                'user_role',
                'current_company_id',
                'active_company_id',
                'company_id',
                'current_company_name',
                'company_name',
                'current_company_role',
                'hyrr_company_role',
                'hyrr_company_status',
                'role',
                'roles',
                'hyrr_trusted_device_choice'
            ];

            KEYS_TO_REMOVE.forEach(k => {
                try { localStorage.removeItem(k); } catch (e) {}
            });
            try { sessionStorage.clear(); } catch (e) {}

            // 4. Invalidate shared storage & authManager if present in memory
            if (window.storage && typeof window.storage.clearAuth === 'function') {
                try { window.storage.clearAuth(); } catch (e) {}
            }
            if (window.HIRR_AUTH_MANAGER && typeof window.HIRR_AUTH_MANAGER.logout === 'function') {
                try { await window.HIRR_AUTH_MANAGER.logout(); } catch (e) {}
            }

            // 5. Hard redirect to login page
            window.location.replace('/auth/login/');
        }
    },

    bindEvents() {
        const signoutBtn = document.getElementById('btn-sa-signout');
        if (signoutBtn) {
            signoutBtn.onclick = (e) => {
                e.preventDefault();
                e.stopPropagation();
                this.logout();
            };
        }
    }
};

// Document-level fallback listener so signout always works regardless of dynamic re-rendering
if (typeof document !== 'undefined' && !window._saSignoutListenerAttached) {
    window._saSignoutListenerAttached = true;
    document.addEventListener('click', (e) => {
        const btn = e.target.closest('#btn-sa-signout, .sa-sidebar-signout-btn');
        if (btn) {
            e.preventDefault();
            e.stopPropagation();
            if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.logout === 'function') {
                window.SuperAdminSidebar.logout();
            }
        }
    });
}
