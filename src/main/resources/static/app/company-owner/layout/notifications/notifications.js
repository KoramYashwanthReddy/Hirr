// ==================================================
// COMPANY OWNER NOTIFICATIONS COMPONENT JS
// Location: company-owner/layout/notifications/notifications.js
// ==================================================

import { notificationsApi } from './notifications.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export function initNotifications() {
    renderNotifications();
    setupEventListeners();
}

// Auto-initialize when DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNotifications);
} else {
    initNotifications();
}

// ==================================================
// UI RENDERING & TEMPLATE
// ==================================================
function renderNotifications() {
    let mount = document.getElementById('co-notifications-mount');
    if (!mount) {
        mount = document.createElement('div');
        mount.id = 'co-notifications-mount';
        document.body.appendChild(mount);
    }

    mount.innerHTML = `
        <div class="co-notif-panel" id="co-notifications-panel" role="dialog" aria-labelledby="co-notif-heading" aria-modal="true" hidden>
            <div class="co-notif-header">
                <div class="co-notif-header-left">
                    <h3 class="co-notif-title" id="co-notif-heading">Notifications</h3>
                    <span class="co-notif-count-pill" id="co-notif-count">3 new</span>
                </div>
                <button class="co-notif-mark-read-btn" id="co-notif-mark-read">Mark all as read</button>
            </div>

            <div class="co-notif-tabs" role="tablist">
                <button class="co-notif-tab active" role="tab" aria-selected="true" data-tab="all">All</button>
                <button class="co-notif-tab" role="tab" aria-selected="false" data-tab="unread">Unread</button>
                <button class="co-notif-tab" role="tab" aria-selected="false" data-tab="recruitment">Recruitment</button>
            </div>

            <div class="co-notif-body" id="co-notif-list">
                <div class="co-notif-item unread" data-category="recruitment">
                    <div class="co-notif-icon-circle blue">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/></svg>
                    </div>
                    <div class="co-notif-content">
                        <div class="co-notif-msg"><span class="co-notif-actor">Alex Johnson</span> submitted an application for <span class="co-notif-target">Senior Java Developer</span>.</div>
                        <div class="co-notif-meta">10 minutes ago</div>
                    </div>
                    <div class="co-notif-unread-dot"></div>
                </div>

                <div class="co-notif-item unread" data-category="recruitment">
                    <div class="co-notif-icon-circle green">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                    </div>
                    <div class="co-notif-content">
                        <div class="co-notif-msg">Technical Interview confirmed with <span class="co-notif-actor">Priya Sharma</span> today at 3:00 PM.</div>
                        <div class="co-notif-meta">1 hour ago</div>
                    </div>
                    <div class="co-notif-unread-dot"></div>
                </div>

                <div class="co-notif-item unread" data-category="system">
                    <div class="co-notif-icon-circle orange">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    </div>
                    <div class="co-notif-content">
                        <div class="co-notif-msg">Company verification in progress. Verification team reviewing submitted documents.</div>
                        <div class="co-notif-meta">3 hours ago</div>
                    </div>
                    <div class="co-notif-unread-dot"></div>
                </div>
            </div>

            <div class="co-notif-footer">
                <a href="/app/company-owner/dashboard/" class="co-notif-view-all">View all activity</a>
            </div>
        </div>
    `;
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Listen for toggle notifications event from topbar
    window.addEventListener('co:toggle-notifications', () => {
        toggleNotifications();
    });

    // Close on outside click
    document.addEventListener('click', (e) => {
        const panel = document.getElementById('co-notifications-panel');
        const notifBtn = document.getElementById('co-topbar-notif-btn');
        if (panel && !panel.hidden) {
            if (!panel.contains(e.target) && (!notifBtn || !notifBtn.contains(e.target))) {
                closeNotifications();
            }
        }
    });

    // Close on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeNotifications();
        }
    });

    // Mark all as read
    const markReadBtn = document.getElementById('co-notif-mark-read');
    if (markReadBtn) {
        markReadBtn.addEventListener('click', () => {
            markAllAsRead();
        });
    }

    // Tabs filter
    const tabs = document.querySelectorAll('.co-notif-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            filterNotifications(tab.getAttribute('data-tab'));
        });
    });
}

// ==================================================
// NOTIFICATION ACTIONS
// ==================================================
export function toggleNotifications() {
    const panel = document.getElementById('co-notifications-panel');
    if (!panel) return;
    if (panel.hidden) {
        // Also close profile menu if open
        window.dispatchEvent(new CustomEvent('co:close-profile-menu'));
        panel.hidden = false;
    } else {
        panel.hidden = true;
    }
}

export function closeNotifications() {
    const panel = document.getElementById('co-notifications-panel');
    if (panel) panel.hidden = true;
}

function markAllAsRead() {
    const unreadDots = document.querySelectorAll('.co-notif-unread-dot');
    unreadDots.forEach(dot => dot.remove());

    const items = document.querySelectorAll('.co-notif-item.unread');
    items.forEach(item => item.classList.remove('unread'));

    const countPill = document.getElementById('co-notif-count');
    if (countPill) countPill.textContent = '0 new';

    const topbarDot = document.getElementById('co-topbar-notif-dot');
    if (topbarDot) topbarDot.style.display = 'none';

    notificationsApi.markAllAsRead();
}

function filterNotifications(filter) {
    const items = document.querySelectorAll('.co-notif-item');
    items.forEach(item => {
        if (filter === 'all') {
            item.style.display = 'flex';
        } else if (filter === 'unread') {
            item.style.display = item.classList.contains('unread') ? 'flex' : 'none';
        } else if (filter === 'recruitment') {
            item.style.display = item.getAttribute('data-category') === 'recruitment' ? 'flex' : 'none';
        }
    });
}
