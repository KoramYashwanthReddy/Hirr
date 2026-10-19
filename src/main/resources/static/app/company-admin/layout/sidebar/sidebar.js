import { sidebarApi } from './sidebar.api.js';
import { profileMenuApi } from '../profile-menu/profile-menu.api.js';

export function initSidebar() {
    renderSidebar();
    populateUserInfo();
    setupEventListeners();
}

function renderSidebar() {
    const mount = document.getElementById('ca-sidebar');
    if (!mount) return;
    if (mount.querySelector('#ca-sidebar-component')) return;

    const user = sidebarApi.getUserFromStorage();
    const path = window.location.pathname;
    const isDashboard = path === '/app/company-admin/' || path === '/app/company-admin/index.html' || path.endsWith('/company-admin') || path.includes('/company-admin/dashboard');
    const isIntelligence = path.includes('/company-admin/intelligence');
    const isTeam = path.includes('/company-admin/team');
    const isJobs = path.includes('/company-admin/jobs');
    const isApps = path.includes('/company-admin/applications');
    const isInterviews = path.includes('/company-admin/interviews');
    const isCalendar = path.includes('/company-admin/calendar');
    const isPipeline = path.includes('/company-admin/pipeline');
    const isProfile = path.includes('/company-admin/profile');
    const isReports = path.includes('/company-admin/reports');
    const isAudit = path.includes('/company-admin/audit');
    const isSettings = path.includes('/company-admin/settings');

    mount.innerHTML = `
        <aside class="ca-sidebar" id="ca-sidebar-component" aria-label="Company Admin Navigation">
            <div class="ca-sidebar-header">
                <a href="/app/company-admin/dashboard/" class="ca-brand-logo">
                    <div class="ca-brand-icon">
                        <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                            <rect width="24" height="24" rx="6" fill="#2563EB"/>
                            <path d="M7 17V10M12 17V7M17 17V13" stroke="white" stroke-width="2.5" stroke-linecap="round"/>
                        </svg>
                    </div>
                    <span class="ca-brand-name">HirrApp</span>
                </a>
                <button type="button" class="ca-sidebar-collapse-btn" id="ca-sidebar-collapse-toggle" title="Toggle sidebar">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <polyline points="11 17 6 12 11 7"></polyline>
                        <polyline points="18 17 13 12 18 7"></polyline>
                    </svg>
                </button>
            </div>

            <div class="ca-sidebar-scrollable">
                <nav class="ca-sidebar-nav">
                    <ul class="ca-nav-menu">
                        <li class="ca-nav-item ${isDashboard ? 'active' : ''}" data-path="/dashboard">
                            <a href="/app/company-admin/dashboard/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg>
                                </span>
                                <span class="ca-nav-label">Dashboard</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isIntelligence ? 'active' : ''}" data-path="/intelligence">
                            <a href="/app/company-admin/intelligence/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                                </span>
                                <span class="ca-nav-label">Hiring Intelligence</span>
                                <span style="background:var(--ca-blue-primary, #2563EB);color:#fff;font-size:10px;padding:2px 6px;border-radius:10px;margin-left:auto;">AI</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isTeam ? 'active' : ''}" data-path="/team">
                            <a href="/app/company-admin/team/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                                </span>
                                <span class="ca-nav-label">Team &amp; Access</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isJobs ? 'active' : ''}" data-path="/jobs">
                            <a href="/app/company-admin/jobs/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                                </span>
                                <span class="ca-nav-label">Job Management</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isApps ? 'active' : ''}" data-path="/applications">
                            <a href="/app/company-admin/applications/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                                </span>
                                <span class="ca-nav-label">Applications</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isInterviews ? 'active' : ''}" data-path="/interviews">
                            <a href="/app/company-admin/interviews/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                </span>
                                <span class="ca-nav-label">Interviews</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isCalendar ? 'active' : ''}" data-path="/calendar">
                            <a href="/app/company-admin/calendar/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                </span>
                                <span class="ca-nav-label">Calendar</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isPipeline ? 'active' : ''}" data-path="/pipeline">
                            <a href="/app/company-admin/pipeline/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                                </span>
                                <span class="ca-nav-label">Hiring Pipeline</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isProfile ? 'active' : ''}" data-path="/profile">
                            <a href="/app/company-admin/profile/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M9 8h1"/><path d="M9 12h1"/><path d="M9 16h1"/><path d="M14 8h1"/><path d="M14 12h1"/><path d="M14 16h1"/><path d="M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16"/></svg>
                                </span>
                                <span class="ca-nav-label">Company Profile</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isReports ? 'active' : ''}" data-path="/reports">
                            <a href="/app/company-admin/reports/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                                </span>
                                <span class="ca-nav-label">Reports &amp; Analytics</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isAudit ? 'active' : ''}" data-path="/audit">
                            <a href="/app/company-admin/audit/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                </span>
                                <span class="ca-nav-label">Audit &amp; Activity</span>
                            </a>
                        </li>
                        <li class="ca-nav-item ${isSettings ? 'active' : ''}" data-path="/settings">
                            <a href="/app/company-admin/settings/" class="ca-nav-link">
                                <span class="ca-nav-icon">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                                </span>
                                <span class="ca-nav-label">Settings</span>
                            </a>
                        </li>
                    </ul>
                </nav>
            </div>

            <div class="ca-sidebar-footer">
                <div class="ca-sidebar-user-card" id="ca-sidebar-user-trigger" role="button" tabindex="0" title="Account Menu">
                    <div class="ca-avatar-circle" id="ca-sidebar-avatar">${user.initials}</div>
                    <div class="ca-user-meta">
                        <span class="ca-user-name" id="ca-sidebar-name">${user.name}</span>
                        <span class="ca-user-role" id="ca-sidebar-role">${user.role}</span>
                    </div>
                    <button type="button" class="ca-user-logout-btn" id="ca-sidebar-quick-logout" title="Log out of account">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
                            <polyline points="16 17 21 12 16 7"/>
                            <line x1="21" y1="12" x2="9" y2="12"/>
                        </svg>
                    </button>
                </div>
            </div>
        </aside>
    `;
}

function populateUserInfo(userData) {
    const user = userData || sidebarApi.getUserFromStorage();
    const avatar = document.getElementById('ca-sidebar-avatar');
    const name = document.getElementById('ca-sidebar-name');
    const role = document.getElementById('ca-sidebar-role');

    if (avatar) avatar.textContent = user.initials;
    if (name) name.textContent = user.name;
    if (role) role.textContent = user.role;
}

function setupEventListeners() {
    const toggle = document.getElementById('ca-sidebar-collapse-toggle');
    const sidebar = document.getElementById('ca-sidebar-component');
    const userCard = document.getElementById('ca-sidebar-user-trigger');
    const quickLogout = document.getElementById('ca-sidebar-quick-logout');

    if (toggle && sidebar) {
        toggle.addEventListener('click', () => {
            sidebar.classList.toggle('collapsed');
            document.body.classList.toggle('sidebar-collapsed');
        });
    }

    if (userCard) {
        userCard.addEventListener('click', (e) => {
            // Prevent opening popover if clicking directly on quick logout button
            if (e.target.closest('#ca-sidebar-quick-logout')) {
                return;
            }
            e.stopPropagation();
            window.dispatchEvent(new CustomEvent('ca:toggle-profile-popover', {
                detail: { source: 'sidebar', triggerEl: userCard }
            }));
        });
    }

    if (quickLogout) {
        quickLogout.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            profileMenuApi.logout();
        });
    }

    window.addEventListener('ca:user-profile-updated', (e) => {
        if (e.detail) {
            populateUserInfo(e.detail);
        }
    });
}


if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSidebar);
} else {
    initSidebar();
}
