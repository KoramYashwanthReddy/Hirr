// ==================================================
// COMPANY OWNER SIDEBAR COMPONENT JS (STITCH DESIGN SYSTEM)
// Location: company-owner/layout/sidebar/sidebar.js
// ==================================================

import { sidebarApi } from './sidebar.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export function initSidebar() {
    restoreSidebarState();
    renderSidebar();
    restoreSidebarState();
    highlightActiveNav();
    populateUserInfo();
    setupEventListeners();
}

// Auto-initialize when DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSidebar);
} else {
    initSidebar();
}

// ==================================================
// UI RENDERING & TEMPLATE
// ==================================================
function renderSidebar() {
    const container = document.getElementById('co-sidebar');
    if (!container) return;

    // Insert backdrop for mobile if not present
    if (!document.getElementById('co-sidebar-backdrop')) {
        const backdrop = document.createElement('div');
        backdrop.id = 'co-sidebar-backdrop';
        backdrop.className = 'co-sidebar-backdrop';
        document.body.appendChild(backdrop);
    }

    const cachedBadge = localStorage.getItem('co_active_jobs_count') || sessionStorage.getItem('co_active_jobs_count') || '1';

    // If sidebar is already rendered in the container, just update badge and return without re-rendering innerHTML
    if (container.children.length > 0 && container.querySelector('.co-sidebar-header')) {
        const existingBadge = container.querySelector('.co-sidebar .co-nav-item[data-path="/recruitment/jobs"] .co-nav-badge');
        if (existingBadge) existingBadge.textContent = cachedBadge;
        return;
    }

    container.innerHTML = `
        <!-- 1. FIXED TOP HEADER -->
        <div class="co-sidebar-header">
            <div class="co-brand-row">
                <a href="/app/company-owner/dashboard/" class="co-brand-logo">
                    <div class="co-brand-icon">
                        <span class="co-brand-dot"></span>
                        <span class="co-brand-dot"></span>
                        <span class="co-brand-dot"></span>
                        <span class="co-brand-dot"></span>
                    </div>
                    <span class="co-brand-name">HIRRAPP</span>
                </a>
                <button type="button" class="co-sidebar-toggle-btn" id="co-sidebar-toggle-btn" aria-label="Toggle Navigation Sidebar" title="Collapse / Expand Sidebar">
                    <svg class="toggle-icon-expanded" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M11 19l-7-7 7-7"/><path d="M18 19l-7-7 7-7"/></svg>
                    <svg class="toggle-icon-collapsed" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M13 5l7 7-7 7"/><path d="M6 5l7 7-7 7"/></svg>
                </button>
            </div>
        </div>

        <!-- 2. SCROLLABLE MIDDLE NAVIGATION -->
        <div class="co-sidebar-scrollable">
            <nav class="co-sidebar-nav" aria-label="Company Owner Navigation">
                <!-- MAIN -->
                <div class="co-nav-section">
                    <div class="co-nav-section-title">MAIN</div>
                    <ul class="co-nav-menu">
                        <li class="co-nav-item" data-path="/dashboard">
                            <a href="/app/company-owner/dashboard/" class="co-nav-link" data-tooltip="Dashboard">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg>
                                    </span>
                                    <span class="co-nav-label">Dashboard</span>
                                </span>
                            </a>
                        </li>
                    </ul>
                </div>

                <!-- RECRUITMENT -->
                <div class="co-nav-section">
                    <div class="co-nav-section-title">RECRUITMENT</div>
                    <ul class="co-nav-menu">
                        <li class="co-nav-item" data-path="/recruitment/jobs">
                            <a href="/app/company-owner/recruitment/jobs/" class="co-nav-link" data-tooltip="Jobs">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                                    </span>
                                    <span class="co-nav-label">Jobs</span>
                                </span>
                                <span class="co-nav-badge" id="co-sidebar-jobs-badge">${cachedBadge}</span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/recruitment/applications">
                            <a href="/app/company-owner/recruitment/applications/" class="co-nav-link" data-tooltip="Applications">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                                    </span>
                                    <span class="co-nav-label">Applications</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/recruitment/interviews">
                            <a href="/app/company-owner/recruitment/interviews/" class="co-nav-link" data-tooltip="Interviews">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                    </span>
                                    <span class="co-nav-label">Interviews</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/calendar">
                            <a href="/app/company-owner/calendar/" class="co-nav-link" data-tooltip="Calendar">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                    </span>
                                    <span class="co-nav-label">Calendar</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/recruitment/candidates">
                            <a href="/app/company-owner/recruitment/candidates/" class="co-nav-link" data-tooltip="Candidates">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                    </span>
                                    <span class="co-nav-label">Candidates</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/recruiter/referrals">
                            <a href="/app/recruiter/referrals/referrals.html" class="co-nav-link" data-tooltip="Referral Campaigns">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><polyline points="17 11 19 13 23 9"/></svg>
                                    </span>
                                    <span class="co-nav-label">Referral Campaigns</span>
                                </span>
                            </a>
                        </li>
                    </ul>
                </div>

                <!-- INSIGHTS -->
                <div class="co-nav-section">
                    <div class="co-nav-section-title">INSIGHTS</div>
                    <ul class="co-nav-menu">
                        <li class="co-nav-item" data-path="/intelligence">
                            <a href="/app/company-owner/intelligence/" class="co-nav-link" data-tooltip="Hiring Intelligence">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                                    </span>
                                    <span class="co-nav-label">Hiring Intelligence</span>
                                </span>
                                <span class="co-nav-badge" style="background:#2563EB;color:#fff;font-size:10px;padding:2px 6px;border-radius:10px;">AI</span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/analytics">
                            <a href="/app/company-owner/analytics/" class="co-nav-link" data-tooltip="Analytics">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                                    </span>
                                    <span class="co-nav-label">Analytics</span>
                                </span>
                            </a>
                        </li>
                    </ul>
                </div>

                <!-- ORGANIZATION -->
                <div class="co-nav-section">
                    <div class="co-nav-section-title">ORGANIZATION</div>
                    <ul class="co-nav-menu">
                        <li class="co-nav-item" data-path="/organization/team-invitations">
                            <a href="/app/company-owner/organization/team-invitations/" class="co-nav-link" data-tooltip="Team &amp; Invitations">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                                    </span>
                                    <span class="co-nav-label">Team &amp; Invitations</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/organization/departments">
                            <a href="/app/company-owner/organization/departments/" class="co-nav-link" data-tooltip="Departments">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>
                                    </span>
                                    <span class="co-nav-label">Departments</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/organization/company-profile">
                            <a href="/app/company-owner/organization/company-profile/" class="co-nav-link" data-tooltip="Company Profile">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M9 8h1"/><path d="M9 12h1"/><path d="M9 16h1"/><path d="M14 8h1"/><path d="M14 12h1"/><path d="M14 16h1"/><path d="M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16"/></svg>
                                    </span>
                                    <span class="co-nav-label">Company Profile</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/profile">
                            <a href="/app/company-owner/profile/" class="co-nav-link" data-tooltip="Owner Profile">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                    </span>
                                    <span class="co-nav-label">Owner Profile</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/audit-logs">
                            <a href="/app/company-owner/audit-logs/" class="co-nav-link" data-tooltip="Audit Logs">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                                    </span>
                                    <span class="co-nav-label">Audit Logs</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/verification">
                            <a href="/app/company-owner/verification/verification.html" class="co-nav-link" data-tooltip="Verification Architecture">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M9 12l2 2 4-4"/></svg>
                                    </span>
                                    <span class="co-nav-label">Verification Architecture</span>
                                </span>
                            </a>
                        </li>
                    </ul>
                </div>

                <!-- BUSINESS -->
                <div class="co-nav-section">
                    <div class="co-nav-section-title">BUSINESS</div>
                    <ul class="co-nav-menu">
                        <li class="co-nav-item" data-path="/business/subscription-billing">
                            <a href="/app/company-owner/business/subscription-billing/" class="co-nav-link" data-tooltip="Subscription &amp; Billing">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>
                                    </span>
                                    <span class="co-nav-label">Subscription &amp; Billing</span>
                                </span>
                            </a>
                        </li>
                        <li class="co-nav-item" data-path="/business/referral-funding">
                            <a href="/app/company-owner/business/referral-funding/referral-funding.html" class="co-nav-link" data-tooltip="Referral Funding &amp; Balances">
                                <span class="co-nav-link-left">
                                    <span class="co-nav-icon">
                                        <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v12M15 9.5a3.5 3.5 0 0 0-5 0 3.5 3.5 0 0 0 0 5 3.5 3.5 0 0 0 5 0"/></svg>
                                    </span>
                                    <span class="co-nav-label">Referral Funding</span>
                                </span>
                                <span class="co-nav-badge" style="background:#16a34a; color:#fff; font-size:10px; font-weight:700; padding:1px 6px; border-radius:6px;">NEW</span>
                            </a>
                        </li>
                    </ul>
                </div>
            </nav>
        </div>

        <!-- 3. FIXED BOTTOM OWNER PROFILE SECTION -->
        <div class="co-sidebar-footer">
            <div class="co-sidebar-user-card" id="co-sidebar-profile-trigger" role="button" tabindex="0" aria-haspopup="true" aria-expanded="false" title="Account settings &amp; actions">
                <div class="co-avatar-circle" id="co-sidebar-user-avatar">CO</div>
                <div class="co-user-meta">
                    <span class="co-user-name" id="co-sidebar-user-name">Company Owner</span>
                    <span class="co-user-role-label">Company Owner</span>
                </div>
                <svg class="co-user-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
            </div>
        </div>
    `;
}

// ==================================================
// ACTIVE NAVIGATION HIGHLIGHTING
// ==================================================
function highlightActiveNav() {
    const currentPath = window.location.pathname;
    const navItems = document.querySelectorAll('.co-sidebar .co-nav-item');

    navItems.forEach(item => {
        const itemPath = item.getAttribute('data-path');
        if (!itemPath) return;

        // Exact or prefix matching
        if (currentPath.includes(itemPath)) {
            item.classList.add('active');
        } else {
            item.classList.remove('active');
        }
    });

    // Default to dashboard if root company-owner
    if (currentPath.endsWith('/company-owner/') || currentPath.endsWith('/company-owner')) {
        const dashItem = document.querySelector('.co-sidebar .co-nav-item[data-path="/dashboard"]');
        if (dashItem) dashItem.classList.add('active');
    }
}

// ==================================================
// USER & COMPANY INFO POPULATION
// ==================================================
async function populateUserInfo() {
    const user = sidebarApi.getUserFromStorage();
    const nameEl = document.getElementById('co-sidebar-user-name');
    const avatarEl = document.getElementById('co-sidebar-user-avatar');
    const companyEl = document.getElementById('co-sidebar-company-name');
    const jobsBadge = document.querySelector('.co-sidebar .co-nav-item[data-path="/recruitment/jobs"] .co-nav-badge');

    if (nameEl) {
        if (user.name && user.name !== 'Company Owner' && user.name !== 'COMPANY_OWNER') {
            nameEl.textContent = user.name;
        } else {
            const rawUser = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
            let resolved = 'Company Owner';
            if (rawUser) {
                try {
                    const parsed = JSON.parse(rawUser);
                    resolved = parsed.fullName || parsed.name || parsed.email || resolved;
                } catch (e) {}
            }
            nameEl.textContent = resolved;
        }
    }
    if (avatarEl) {
        let initials = user.initials;
        if (!initials || initials === 'CO' || initials === 'BR') {
            const name = (nameEl ? nameEl.textContent : user.name || '') || '';
            const parts = name.trim().split(/\s+/);
            if (parts.length >= 2 && parts[0] && parts[1]) {
                initials = (parts[0][0] + parts[1][0]).toUpperCase();
            } else if (parts.length === 1 && parts[0].length > 0) {
                initials = parts[0].substring(0, 2).toUpperCase();
            } else {
                initials = 'CO';
            }
        }
        avatarEl.textContent = initials;
    }

    // 1. Immediately update from cached count if present
    const cachedJobsCount = localStorage.getItem('co_active_jobs_count') || sessionStorage.getItem('co_active_jobs_count');
    if (jobsBadge && cachedJobsCount !== null && cachedJobsCount !== undefined) {
        jobsBadge.textContent = cachedJobsCount;
    }

    try {
        const activeCompany = localStorage.getItem('current_company_name') || localStorage.getItem('company_name');
        if (activeCompany && companyEl) {
            companyEl.textContent = activeCompany;
        }

        const context = await sidebarApi.getCompanyContext();
        if (context && context.data) {
            const resolvedName = context.data.companyName || (Array.isArray(context.data) && context.data.length > 0 ? (context.data.find(m => m.isCurrentContext) || context.data[0]).companyName : null);
            if (resolvedName && companyEl) {
                companyEl.textContent = resolvedName;
            }
        }
    } catch (e) {}

    // 2. Fetch real active jobs count from backend and sync badge across all pages
    try {
        let companyId = (window.storage ? window.storage.getActiveCompanyId() : null) || localStorage.getItem('current_company_id');
        if (companyId) {
            const statsRes = await sidebarApi.getJobStats(companyId);
            if (statsRes && statsRes.data) {
                const activeCount = statsRes.data.activeJobs !== undefined ? statsRes.data.activeJobs : (statsRes.data.totalJobs !== undefined ? statsRes.data.totalJobs : 0);
                if (jobsBadge) jobsBadge.textContent = activeCount;
                localStorage.setItem('co_active_jobs_count', activeCount);
                sessionStorage.setItem('co_active_jobs_count', activeCount);
            }
        }
    } catch (e) {}
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Collapse / Expand toggle button in sidebar header
    const toggleBtn = document.getElementById('co-sidebar-toggle-btn');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleSidebarCollapse();
        });
    }

    // Profile trigger in sidebar footer opens profile menu
    const profileTrigger = document.getElementById('co-sidebar-profile-trigger');
    if (profileTrigger) {
        profileTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            window.dispatchEvent(new CustomEvent('co:toggle-profile-menu', {
                detail: { source: 'sidebar', targetElement: profileTrigger }
            }));
        });

        profileTrigger.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                profileTrigger.click();
            }
        });
    }

    // Company Switcher click
    const companySelector = document.getElementById('co-sidebar-company-selector');
    if (companySelector) {
        companySelector.addEventListener('click', () => {
            window.location.href = '/app/company-owner/organization/company-profile/';
        });
    }

    // Mobile backdrop dismiss
    const backdrop = document.getElementById('co-sidebar-backdrop');
    if (backdrop) {
        backdrop.addEventListener('click', () => {
            closeMobileSidebar();
        });
    }

    // Listen for mobile sidebar toggle from topbar
    window.addEventListener('co:toggle-sidebar', () => {
        toggleMobileSidebar();
    });

    // Keyboard shortcut (Ctrl+\) for toggling sidebar
    document.addEventListener('keydown', (e) => {
        if (e.ctrlKey && e.key === '\\') {
            e.preventDefault();
            toggleSidebarCollapse();
        }
    });
}

// ==================================================
// DESKTOP COLLAPSE / EXPAND HANDLERS
// ==================================================
export function toggleSidebarCollapse() {
    const isCollapsed = document.body.classList.contains('co-sidebar-collapsed');
    setSidebarCollapsed(!isCollapsed);
}

export function setSidebarCollapsed(collapse) {
    const sidebar = document.getElementById('co-sidebar');
    const toggleBtn = document.getElementById('co-sidebar-toggle-btn');

    if (collapse) {
        document.body.classList.add('co-sidebar-collapsed');
        if (sidebar) sidebar.classList.add('collapsed');
        if (toggleBtn) toggleBtn.setAttribute('aria-expanded', 'false');
        localStorage.setItem('co_sidebar_collapsed', 'true');
    } else {
        document.body.classList.remove('co-sidebar-collapsed');
        if (sidebar) sidebar.classList.remove('collapsed');
        if (toggleBtn) toggleBtn.setAttribute('aria-expanded', 'true');
        localStorage.setItem('co_sidebar_collapsed', 'false');
    }

    window.dispatchEvent(new Event('resize'));
}

export function restoreSidebarState() {
    const isCollapsed = localStorage.getItem('co_sidebar_collapsed') === 'true';
    if (isCollapsed) {
        setSidebarCollapsed(true);
    }
}

// ==================================================
// MOBILE DRAWER HANDLERS
// ==================================================
export function toggleMobileSidebar() {
    const sidebar = document.getElementById('co-sidebar');
    const backdrop = document.getElementById('co-sidebar-backdrop');
    if (sidebar) sidebar.classList.toggle('open');
    if (backdrop) backdrop.classList.toggle('active');
}

export function closeMobileSidebar() {
    const sidebar = document.getElementById('co-sidebar');
    const backdrop = document.getElementById('co-sidebar-backdrop');
    if (sidebar) sidebar.classList.remove('open');
    if (backdrop) backdrop.classList.remove('active');
}

