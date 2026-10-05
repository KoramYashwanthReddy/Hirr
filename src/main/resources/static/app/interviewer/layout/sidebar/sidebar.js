import { sidebarApi } from './sidebar.api.js';
import { storage } from '/js/core/storage.js';

export function initSidebar() {
    renderSidebar();
    highlightActiveNav();
    loadSidebarData();
    setupEventListeners();
}

function renderSidebar() {
    const container = document.getElementById('iv-sidebar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.iv-sidebar-header')) {
        return;
    }

    container.innerHTML = `
        <aside class="iv-sidebar" id="iv-sidebar-component" aria-label="Interviewer Main Navigation">
            <div class="iv-sidebar-header">
                <div class="iv-brand-row">
                    <a href="/app/interviewer/dashboard/dashboard.html" class="iv-brand-logo">
                        <div class="iv-brand-icon">
                            <span class="iv-brand-dot"></span>
                            <span class="iv-brand-dot"></span>
                            <span class="iv-brand-dot"></span>
                            <span class="iv-brand-dot"></span>
                        </div>
                        <div class="iv-brand-text">
                            <span class="iv-brand-name">HIRRAPP</span>
                            <span class="iv-brand-role">INTERVIEWER</span>
                        </div>
                    </a>
                    <button type="button" class="iv-sidebar-toggle-btn" id="iv-sidebar-toggle-btn" aria-label="Toggle Sidebar" title="Collapse / Expand Sidebar">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
                    </button>
                </div>
            </div>

            <div class="iv-sidebar-scrollable">
                <nav class="iv-sidebar-nav" aria-label="Interviewer Navigation">
                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">MAIN</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/dashboard/">
                                <a href="/app/interviewer/dashboard/dashboard.html" class="iv-nav-link" data-tooltip="Dashboard">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Dashboard</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">INTERVIEWS</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/interviews/">
                                <a href="/app/interviewer/interviews/interviews.html" class="iv-nav-link" data-tooltip="My Interviews">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                        </span>
                                        <span class="iv-nav-label">My Interviews</span>
                                    </span>
                                    <span class="iv-nav-badge blue" id="sidebar-today-count">4</span>
                                </a>
                            </li>
                            <li class="iv-nav-item" data-path="/calendar/">
                                <a href="/app/interviewer/calendar/calendar.html" class="iv-nav-link" data-tooltip="Calendar">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8 2v4M16 2v4M3 10h18M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Calendar</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">CANDIDATES</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/candidates/">
                                <a href="/app/interviewer/candidates/candidates.html" class="iv-nav-link" data-tooltip="Candidates">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Candidates</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">EVALUATIONS</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/evaluations/">
                                <a href="/app/interviewer/evaluations/evaluations.html" class="iv-nav-link" data-tooltip="Evaluations">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Evaluations</span>
                                    </span>
                                    <span class="iv-nav-badge amber" id="sidebar-pending-count">3</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">COMMUNICATION</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/notifications/">
                                <a href="/app/interviewer/notifications/notifications.html" class="iv-nav-link" data-tooltip="Notifications">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Notifications</span>
                                    </span>
                                    <span class="iv-nav-badge red" id="sidebar-unread-count">5</span>
                                </a>
                            </li>
                        </ul>
                    </div>

                    <div class="iv-nav-section">
                        <div class="iv-nav-section-title">ACCOUNT</div>
                        <ul class="iv-nav-menu">
                            <li class="iv-nav-item" data-path="/profile/">
                                <a href="/app/interviewer/profile/profile.html" class="iv-nav-link" data-tooltip="Profile">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Profile</span>
                                    </span>
                                </a>
                            </li>
                            <li class="iv-nav-item" data-path="/settings/">
                                <a href="/app/interviewer/settings/settings.html" class="iv-nav-link" data-tooltip="Settings">
                                    <span class="iv-nav-link-left">
                                        <span class="iv-nav-icon">
                                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                                        </span>
                                        <span class="iv-nav-label">Settings</span>
                                    </span>
                                </a>
                            </li>
                        </ul>
                    </div>
                </nav>
            </div>

            <div class="iv-sidebar-footer">
                <div class="iv-user-pill">
                    <div class="iv-avatar-sm" id="iv-user-avatar">KY</div>
                    <div class="iv-user-info-text">
                        <span class="iv-user-name" id="iv-user-name">Koram Yashwanth</span>
                        <span class="iv-user-role-title">Technical Interviewer</span>
                    </div>
                </div>
            </div>
        </aside>
    `;
}

export function highlightActiveNav() {
    const currentPath = window.location.pathname;
    const items = document.querySelectorAll('.iv-nav-item');

    items.forEach(item => {
        const path = item.getAttribute('data-path');
        if (path && currentPath.includes(path)) {
            item.classList.add('active');
        } else {
            item.classList.remove('active');
        }
    });

    // Populate user info
    try {
        const user = storage.getUser();
        if (user) {
            const nameEl = document.getElementById('iv-user-name');
            const avatarEl = document.getElementById('iv-user-avatar');
            if (nameEl) nameEl.textContent = user.fullName || user.name || user.email || 'Interviewer';
            if (avatarEl) {
                const initials = (user.fullName || user.name || 'KY').split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                avatarEl.textContent = initials;
            }
        }
    } catch (e) {}
}

async function loadSidebarData() {
    try {
        const res = await sidebarApi.getSidebarSummary();
        if (res && res.success && res.data) {
            const todayEl = document.getElementById('sidebar-today-count');
            const pendingEl = document.getElementById('sidebar-pending-count');
            const unreadEl = document.getElementById('sidebar-unread-count');
            if (todayEl) todayEl.textContent = res.data.todayInterviews || '4';
            if (pendingEl) pendingEl.textContent = res.data.pendingEvaluations || '3';
            if (unreadEl) unreadEl.textContent = res.data.unreadNotifications || '5';
        }
    } catch (e) {}
}

function setupEventListeners() {
    const toggleBtn = document.getElementById('iv-sidebar-toggle-btn');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', () => {
            document.body.classList.toggle('sidebar-collapsed');
        });
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSidebar);
} else {
    initSidebar();
}
