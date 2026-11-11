import { sidebarApi } from './sidebar.api.js';

export function initSidebar() {
    renderSidebar();
    highlightActiveNav();
    loadSidebarData();
    setupEventListeners();
}

function renderSidebar() {
    const container = document.getElementById('rc-sidebar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.rc-sidebar-header')) {
        return;
    }

    container.innerHTML = `
        <aside class="rc-sidebar" id="rc-sidebar-component" aria-label="Recruiter Workspace Navigation">
            <div class="rc-sidebar-header">
                <div class="rc-brand-row">
                    <a href="/app/recruiter/dashboard/dashboard.html" class="rc-brand-logo">
                        <div class="rc-brand-icon">H</div>
                        <div class="rc-brand-text">
                            <span class="rc-brand-name">HIRRAPP</span>
                            <span class="rc-brand-role">RECRUITER</span>
                        </div>
                    </a>
                    <button type="button" class="rc-sidebar-toggle-btn" id="rc-sidebar-toggle-btn" aria-label="Toggle Sidebar" title="Collapse / Expand Sidebar">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
                    </button>
                </div>
            </div>

            <div class="rc-sidebar-scrollable">
                <nav class="rc-sidebar-nav" aria-label="Recruiter Navigation">
                    
                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">MAIN</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/dashboard/">
                                <a href="/app/recruiter/dashboard/dashboard.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg></span>
                                        <span class="rc-nav-label">Dashboard</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">RECRUITMENT</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/jobs/">
                                <a href="/app/recruiter/jobs/jobs.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg></span>
                                        <span class="rc-nav-label">Jobs</span>
                                    </span>
                                    <span class="rc-nav-badge primary" id="sb-jobs-count">24</span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/applications/">
                                <a href="/app/recruiter/applications/applications.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg></span>
                                        <span class="rc-nav-label">Applications</span>
                                    </span>
                                    <span class="rc-nav-badge warning" id="sb-apps-count">48</span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/candidates/">
                                <a href="/app/recruiter/candidates/candidates.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg></span>
                                        <span class="rc-nav-label">Candidates</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/talent-pools/">
                                <a href="/app/recruiter/talent-pools/talent-pools.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg></span>
                                        <span class="rc-nav-label">Talent Pools</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/screening/">
                                <a href="/app/recruiter/screening/screening.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/><line x1="11" y1="8" x2="11" y2="14"/><line x1="8" y1="11" x2="14" y2="11"/></svg></span>
                                        <span class="rc-nav-label">Screening</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/pipeline/">
                                <a href="/app/recruiter/pipeline/pipeline.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg></span>
                                        <span class="rc-nav-label">Pipeline</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/referrals/">
                                <a href="/app/recruiter/referrals/referrals.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><polyline points="17 11 19 13 23 9"/></svg></span>
                                        <span class="rc-nav-label">Referral Campaigns</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/referrals/pipeline">
                                <a href="/app/recruiter/referrals/pipeline.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 12h-4l-3 9L9 3l-3 9H2"/></svg></span>
                                        <span class="rc-nav-label">Referral Pipeline</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/referrals/budget-analytics">
                                <a href="/app/recruiter/referrals/budget-analytics.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg></span>
                                        <span class="rc-nav-label">Budget &amp; Analytics</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">INTERVIEWS</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/interviews/">
                                <a href="/app/recruiter/interviews/interviews.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg></span>
                                        <span class="rc-nav-label">Interviews</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/calendar/">
                                <a href="/app/recruiter/calendar/calendar.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg></span>
                                        <span class="rc-nav-label">Calendar</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/feedback/">
                                <a href="/app/recruiter/feedback/feedback.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg></span>
                                        <span class="rc-nav-label">Feedback</span>
                                    </span>
                                    <span class="rc-nav-badge danger" id="sb-feedback-count">6</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">HIRING</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/calibration/">
                                <a href="/app/recruiter/calibration/calibration.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="18" r="3"/><circle cx="6" cy="6" r="3"/><path d="M13 6h3a2 2 0 0 1 2 2v7"/><line x1="6" y1="9" x2="6" y2="21"/></svg></span>
                                        <span class="rc-nav-label">Calibration</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/offers/">
                                <a href="/app/recruiter/offers/offers.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 8h-6a2 2 0 1 0 0 4h4a2 2 0 1 1 0 4H8"/><line x1="12" y1="6" x2="12" y2="18"/></svg></span>
                                        <span class="rc-nav-label">Offers</span>
                                    </span>
                                    <span class="rc-nav-badge warning" id="sb-offers-count">5</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">WORKSPACE</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/tasks/">
                                <a href="/app/recruiter/tasks/tasks.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg></span>
                                        <span class="rc-nav-label">Tasks</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/communications/">
                                <a href="/app/recruiter/communications/communications.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg></span>
                                        <span class="rc-nav-label">Communications</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/workflows/">
                                <a href="/app/recruiter/workflows/workflows.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="18" r="3"/><circle cx="6" cy="6" r="3"/><path d="M13 6h3a2 2 0 0 1 2 2v7"/><line x1="6" y1="9" x2="6" y2="21"/></svg></span>
                                        <span class="rc-nav-label">Workflows</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">INSIGHTS</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/analytics/">
                                <a href="/app/recruiter/analytics/analytics.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg></span>
                                        <span class="rc-nav-label">Analytics</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="rc-nav-section">
                        <div class="rc-nav-section-title">ACCOUNT</div>
                        <ul class="rc-nav-menu">
                            <li class="rc-nav-item" data-path="/notifications/">
                                <a href="/app/recruiter/notifications/notifications.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg></span>
                                        <span class="rc-nav-label">Notifications</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/profile/">
                                <a href="/app/recruiter/profile/profile.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></span>
                                        <span class="rc-nav-label">Profile</span>
                                    </span>
                                </a>
                            </li>
                            <li class="rc-nav-item" data-path="/settings/">
                                <a href="/app/recruiter/settings/settings.html" class="rc-nav-link">
                                    <span class="rc-nav-link-left">
                                        <span class="rc-nav-icon"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg></span>
                                        <span class="rc-nav-label">Settings</span>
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
    const items = document.querySelectorAll('.rc-nav-item');
    let matchedItem = null;
    let maxMatchLen = -1;
    
    items.forEach(item => {
        const itemPath = item.getAttribute('data-path');
        if (itemPath && currentPath.includes(itemPath) && itemPath.length > maxMatchLen) {
            maxMatchLen = itemPath.length;
            matchedItem = item;
        }
        item.classList.remove('active');
    });

    if (matchedItem) {
        matchedItem.classList.add('active');
    }
}

async function loadSidebarData() {
    const stats = await sidebarApi.getSidebarStats();
    if (!stats) return;

    const jEl = document.getElementById('sb-jobs-count');
    if (jEl) jEl.textContent = stats.openJobs || 24;

    const aEl = document.getElementById('sb-apps-count');
    if (aEl) aEl.textContent = stats.pendingApps || 48;

    const fEl = document.getElementById('sb-feedback-count');
    if (fEl) fEl.textContent = stats.pendingFeedback || 6;

    const oEl = document.getElementById('sb-offers-count');
    if (oEl) oEl.textContent = stats.pendingOffers || 5;
}

function setupEventListeners() {
    const toggleBtn = document.getElementById('rc-sidebar-toggle-btn');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', () => {
            document.body.classList.toggle('rc-sidebar-collapsed');
            const isCollapsed = document.body.classList.contains('rc-sidebar-collapsed');
            localStorage.setItem('rc_sidebar_collapsed', isCollapsed);
        });
    }

    if (localStorage.getItem('rc_sidebar_collapsed') === 'true') {
        document.body.classList.add('rc-sidebar-collapsed');
    }
}
