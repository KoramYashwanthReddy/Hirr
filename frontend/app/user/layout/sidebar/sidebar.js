import { sidebarApi } from './sidebar.api.js';

export function initSidebar() {
    renderSidebar();
    highlightActiveNav();
    loadSidebarData();
    setupEventListeners();
}

function renderSidebar() {
    const container = document.getElementById('user-sidebar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.usr-sidebar-header')) {
        return;
    }

    container.innerHTML = `
        <aside class="usr-sidebar" id="usr-sidebar-component" aria-label="User Workspace Navigation">
            <div class="usr-sidebar-header">
                <div class="usr-brand-row">
                    <a href="/app/user/dashboard/dashboard.html" class="usr-brand-logo">
                        <img src="/assets/logo-icon-dark.svg" alt="Hirr Logo" class="usr-brand-icon logo-dark-mode">
                        <img src="/assets/logo-icon.svg" alt="Hirr Logo" class="usr-brand-icon logo-light-mode">
                        <div class="usr-brand-text">
                            <span class="usr-brand-name">HIRRAPP</span>
                            <span class="usr-brand-role">CANDIDATE WORKSPACE</span>
                        </div>
                    </a>
                    <button type="button" class="usr-sidebar-toggle-btn" id="usr-sidebar-toggle-btn" aria-label="Toggle Sidebar" title="Collapse / Expand Sidebar">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
                    </button>
                </div>
            </div>

            <div class="usr-sidebar-scrollable">
                <nav class="usr-sidebar-nav" aria-label="Candidate Navigation">
                    
                    <div class="usr-nav-section">
                        <div class="usr-nav-section-title">OVERVIEW</div>
                        <ul class="usr-nav-menu">
                            <li class="usr-nav-item" data-path="/dashboard/">
                                <a href="/app/user/dashboard/dashboard.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg></span>
                                        <span class="usr-nav-label">Dashboard</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/jobs/">
                                <a href="/app/user/jobs/jobs.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg></span>
                                        <span class="usr-nav-label">Browse Jobs</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="usr-nav-section">
                        <div class="usr-nav-section-title">MY CAREER</div>
                        <ul class="usr-nav-menu">
                            <li class="usr-nav-item" data-path="/applications/">
                                <a href="/app/user/applications/applications.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg></span>
                                        <span class="usr-nav-label">My Applications</span>
                                    </span>
                                    <span class="usr-nav-badge primary" id="sb-apps-badge">0</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/planner/">
                                <a href="/app/user/planner/planner.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg></span>
                                        <span class="usr-nav-label">Application Planner</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/passport/">
                                <a href="/app/user/passport/passport.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="9" cy="10" r="2"/><line x1="15" y1="8" x2="17" y2="8"/><line x1="15" y1="12" x2="17" y2="12"/><line x1="7" y1="16" x2="17" y2="16"/></svg></span>
                                        <span class="usr-nav-label">Career Passport</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/calendar/">
                                <a href="/app/user/calendar/calendar.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg></span>
                                        <span class="usr-nav-label">Interview Calendar</span>
                                    </span>
                                    <span class="usr-nav-badge warning">3</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/interviews/">
                                <a href="/app/user/interviews/interviews.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg></span>
                                        <span class="usr-nav-label">Interviews Prep</span>
                                    </span>
                                    <span class="usr-nav-badge warning" id="sb-interviews-badge">0</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/analytics/">
                                <a href="/app/user/analytics/analytics.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg></span>
                                        <span class="usr-nav-label">Career Analytics</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/resume-intelligence/">
                                <a href="/app/user/resume-intelligence/resume-intelligence.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><polyline points="10 9 9 9 8 9"/></svg></span>
                                        <span class="usr-nav-label">Resume Intelligence</span>
                                    </span>
                                    <span class="usr-nav-badge primary" style="background:#2563eb;color:#fff;">AI</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="usr-nav-section">
                        <div class="usr-nav-section-title">REFERRALS & BOUNTIES</div>
                        <ul class="usr-nav-menu">
                            <li class="usr-nav-item" data-path="/credits-wallet/">
                                <a href="/app/user/credits-wallet/credits-wallet.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="20" height="16" rx="2"/><line x1="2" y1="10" x2="22" y2="10"/><circle cx="16" cy="15" r="1.5"/></svg></span>
                                        <span class="usr-nav-label">Credits Wallet</span>
                                    </span>
                                    <span class="usr-nav-badge primary" style="background:#059669;color:#fff;">Wallet</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/redemption-center/">
                                <a href="/app/user/redemption-center/redemption-center.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg></span>
                                        <span class="usr-nav-label">Redemption Center</span>
                                    </span>
                                    <span class="usr-nav-badge primary" style="background:#4F46E5;color:#fff;">Redeem</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/referral-center/">
                                <a href="/app/user/referral-center/referral-center.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polygon points="12 8 8 12 12 16 16 12 12 8"/></svg></span>
                                        <span class="usr-nav-label">Referral Center</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/referral-lifecycle/">
                                <a href="/app/user/referral-lifecycle/referral-lifecycle.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg></span>
                                        <span class="usr-nav-label">Referrals Lifecycle Hub</span>
                                    </span>
                                    <span class="usr-nav-badge primary">New</span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/referral-consent-evidence/">
                                <a href="/app/user/referral-consent-evidence/referral-consent-evidence.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg></span>
                                        <span class="usr-nav-label">Consent & Evidence</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/referral-interview-rewards/">
                                <a href="/app/user/referral-interview-rewards/referral-interview-rewards.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="7"/><polyline points="8.21 13.89 7 23 12 20 17 23 15.79 13.88"/></svg></span>
                                        <span class="usr-nav-label">Interview Rewards</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/referral-hiring/">
                                <a href="/app/user/referral-hiring/referral-hiring.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></span>
                                        <span class="usr-nav-label">Verified Hiring</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/recruitment-events/">
                                <a href="/app/user/recruitment-events/recruitment-events.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg></span>
                                        <span class="usr-nav-label">Recruitment Events</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="usr-nav-section">
                        <div class="usr-nav-section-title">POST JOBS (DIRECT HIRE)</div>
                        <ul class="usr-nav-menu">
                            <li class="usr-nav-item" data-path="/individual-poster/">
                                <a href="/app/individual-poster/dashboard/dashboard.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg></span>
                                        <span class="usr-nav-label">Individual Poster Workspace</span>
                                    </span>
                                    <span class="usr-nav-badge primary">Employer</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="usr-nav-section">
                        <div class="usr-nav-section-title">ACCOUNT & SETTINGS</div>
                        <ul class="usr-nav-menu">
                            <li class="usr-nav-item" data-path="/profile/">
                                <a href="/app/user/profile/profile.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></span>
                                        <span class="usr-nav-label">My Profile</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/notifications/">
                                <a href="/app/user/notifications/notifications.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg></span>
                                        <span class="usr-nav-label">Notifications</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/workflows/">
                                <a href="/app/user/workflows/" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="6" cy="6" r="3"/><circle cx="18" cy="18" r="3"/><path d="M8.5 8.5l7 7M18 6h.01"/></svg></span>
                                        <span class="usr-nav-label">My Workflows</span>
                                    </span>
                                </a>
                            </li>
                            <li class="usr-nav-item" data-path="/settings/">
                                <a href="/app/user/settings/settings.html" class="usr-nav-link">
                                    <span class="usr-nav-link-left">
                                        <span class="usr-nav-icon"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg></span>
                                        <span class="usr-nav-label">Settings</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                </nav>
            </div>
        </aside>
    `;
}

function highlightActiveNav() {
    const currentPath = window.location.pathname;
    const items = document.querySelectorAll('.usr-nav-item');
    items.forEach(item => {
        const pathAttr = item.getAttribute('data-path');
        if (pathAttr && currentPath.includes(pathAttr)) {
            item.classList.add('active');
        } else {
            item.classList.remove('active');
        }
    });
}

async function loadSidebarData() {
    const data = await sidebarApi.getSidebarCounts();
    const appsBadge = document.getElementById('sb-apps-badge');
    const interviewsBadge = document.getElementById('sb-interviews-badge');

    if (appsBadge) appsBadge.textContent = data.activeApplications || '0';
    if (interviewsBadge) interviewsBadge.textContent = data.upcomingInterviews || '0';
}

function setupEventListeners() {
    const toggleBtn = document.getElementById('usr-sidebar-toggle-btn');
    const sidebarEl = document.getElementById('usr-sidebar-component');

    if (toggleBtn && sidebarEl) {
        toggleBtn.addEventListener('click', () => {
            sidebarEl.classList.toggle('collapsed');
            const isCollapsed = sidebarEl.classList.contains('collapsed');
            localStorage.setItem('usr_sidebar_collapsed', isCollapsed);
        });

        if (localStorage.getItem('usr_sidebar_collapsed') === 'true') {
            sidebarEl.classList.add('collapsed');
        }
    }
}
