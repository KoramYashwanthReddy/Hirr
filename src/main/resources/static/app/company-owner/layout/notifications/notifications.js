// ==================================================
// COMPANY OWNER NOTIFICATIONS COMPONENT JS
// Location: company-owner/layout/notifications/notifications.js
// Enterprise In-App Notification Center for Company Verification & Workspace (Module 24)
// ==================================================

import { notificationsApi } from './notifications.api.js';

let currentTab = 'all';
let currentNotifications = [];
let isLoading = false;
let unreadCount = 0;

// ==================================================
// INITIALIZATION
// ==================================================
export function initNotifications() {
    renderNotifications();
    setupEventListeners();
    loadUnreadCount();
    loadNotifications();

    // Periodic count refresh every 60 seconds
    setInterval(loadUnreadCount, 60000);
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
                    <span class="co-notif-count-pill" id="co-notif-count">0 new</span>
                </div>
                <button class="co-notif-mark-read-btn" id="co-notif-mark-read" type="button" aria-label="Mark all notifications as read">Mark all as read</button>
            </div>

            <div class="co-notif-tabs" role="tablist" aria-label="Notification categories">
                <button class="co-notif-tab active" role="tab" aria-selected="true" data-tab="all" id="tab-all">All</button>
                <button class="co-notif-tab" role="tab" aria-selected="false" data-tab="unread" id="tab-unread">Unread</button>
                <button class="co-notif-tab" role="tab" aria-selected="false" data-tab="verification" id="tab-verification">Verification</button>
                <button class="co-notif-tab" role="tab" aria-selected="false" data-tab="recruitment" id="tab-recruitment">Recruitment</button>
            </div>

            <div class="co-notif-body" id="co-notif-list" role="region" aria-live="polite">
                <div class="co-notif-state-box" id="co-notif-loading">
                    <div class="co-notif-spinner" aria-hidden="true"></div>
                    <span>Loading your notifications…</span>
                </div>
            </div>

            <div class="co-notif-footer">
                <a href="/app/company-owner/verification/" class="co-notif-view-all">Go to Verification Center &rarr;</a>
            </div>
        </div>
    `;
}

// ==================================================
// DATA FETCHING & STATE
// ==================================================
async function loadNotifications() {
    isLoading = true;
    const listEl = document.getElementById('co-notif-list');
    if (listEl) {
        listEl.innerHTML = `
            <div class="co-notif-state-box">
                <div class="co-notif-spinner" aria-hidden="true"></div>
                <span>Loading notifications…</span>
            </div>
        `;
    }

    try {
        let res;
        if (currentTab === 'unread') {
            res = await notificationsApi.getUnreadNotifications({ page: 0, size: 25 });
        } else {
            res = await notificationsApi.getNotifications({ page: 0, size: 30, sortDirection: 'desc' });
        }

        const items = res?.data?.content || res?.content || (Array.isArray(res?.data) ? res.data : []);
        currentNotifications = items;
        renderItems(currentNotifications);
    } catch (err) {
        if (listEl) {
            listEl.innerHTML = `
                <div class="co-notif-state-box error">
                    <p>Unable to load notifications.</p>
                    <button type="button" class="co-notif-retry-btn" id="co-notif-retry">Try Again</button>
                </div>
            `;
            const retryBtn = document.getElementById('co-notif-retry');
            if (retryBtn) retryBtn.addEventListener('click', loadNotifications);
        }
    } finally {
        isLoading = false;
    }
}

async function loadUnreadCount() {
    try {
        const res = await notificationsApi.getUnreadCount();
        unreadCount = res?.data?.count !== undefined ? res.data.count : (res?.count !== undefined ? res.count : 0);
        updateBadges(unreadCount);
    } catch (err) {
        // quiet fallback
    }
}

function updateBadges(count) {
    const countPill = document.getElementById('co-notif-count');
    if (countPill) {
        countPill.textContent = count > 0 ? `${count} new` : '0 new';
        countPill.style.display = count > 0 ? 'inline-block' : 'none';
    }

    const topbarDot = document.getElementById('co-topbar-notif-dot');
    if (topbarDot) {
        topbarDot.style.display = count > 0 ? 'inline-block' : 'none';
        topbarDot.setAttribute('aria-label', `${count} unread notifications`);
    }
}

// ==================================================
// ITEM RENDERING & CATEGORIZATION
// ==================================================
function categorizeNotification(item) {
    const type = item.type || '';
    if (type.startsWith('VERIFICATION_') || type.startsWith('COMPANY_') || type.startsWith('CORRECTION_') || type.startsWith('CLARIFICATION_')) {
        return 'verification';
    }
    if (type.startsWith('APPLICATION_') || type.startsWith('INTERVIEW_')) {
        return 'recruitment';
    }
    return 'system';
}

function renderItems(items) {
    const listEl = document.getElementById('co-notif-list');
    if (!listEl) return;

    let filtered = items;
    if (currentTab === 'unread') {
        filtered = items.filter(n => n.status === 'UNREAD');
    } else if (currentTab === 'verification') {
        filtered = items.filter(n => categorizeNotification(n) === 'verification');
    } else if (currentTab === 'recruitment') {
        filtered = items.filter(n => categorizeNotification(n) === 'recruitment');
    }

    if (!filtered || filtered.length === 0) {
        listEl.innerHTML = `
            <div class="co-notif-state-box empty">
                <div class="co-notif-empty-icon" aria-hidden="true">🔔</div>
                <p class="co-notif-empty-title">All caught up!</p>
                <p class="co-notif-empty-desc">No ${currentTab !== 'all' ? currentTab : ''} notifications to show.</p>
            </div>
        `;
        return;
    }

    listEl.innerHTML = filtered.map(item => {
        const isUnread = item.status === 'UNREAD';
        const category = categorizeNotification(item);
        const iconInfo = getCategoryIcon(category, item.type);
        const timeAgo = formatTimeAgo(item.createdAt);

        return `
            <div class="co-notif-item ${isUnread ? 'unread' : ''}" 
                 data-id="${item.id}" 
                 data-category="${category}" 
                 data-resource-type="${escapeHtml(item.relatedResourceType || '')}"
                 data-resource-id="${escapeHtml(item.relatedResourceId ? String(item.relatedResourceId) : '')}"
                 tabindex="0"
                 role="article"
                 aria-label="${escapeHtml(item.title)}">
                <div class="co-notif-icon-circle ${iconInfo.colorClass}">
                    ${iconInfo.svg}
                </div>
                <div class="co-notif-content">
                    <div class="co-notif-item-title">${escapeHtml(item.title)}</div>
                    <div class="co-notif-msg">${escapeHtml(item.message)}</div>
                    <div class="co-notif-meta">${escapeHtml(timeAgo)} &bull; ${escapeHtml(category.toUpperCase())}</div>
                </div>
                ${isUnread ? '<div class="co-notif-unread-dot" aria-label="Unread"></div>' : ''}
            </div>
        `;
    }).join('');

    // Attach item click listeners
    listEl.querySelectorAll('.co-notif-item').forEach(el => {
        const id = el.getAttribute('data-id');
        const resType = el.getAttribute('data-resource-type');
        const resId = el.getAttribute('data-resource-id');

        const handleClick = async () => {
            await handleNotificationClick(id, resType, resId, el);
        };

        el.addEventListener('click', handleClick);
        el.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                handleClick();
            }
        });
    });
}

function getCategoryIcon(category, type = '') {
    if (category === 'verification') {
        if (type.includes('APPROVED')) {
            return {
                colorClass: 'green',
                svg: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>'
            };
        }
        if (type.includes('REJECTED') || type.includes('BREACHED') || type.includes('ESCALATED')) {
            return {
                colorClass: 'orange',
                svg: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>'
            };
        }
        return {
            colorClass: 'blue',
            svg: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>'
        };
    }
    if (category === 'recruitment') {
        return {
            colorClass: 'green',
            svg: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>'
        };
    }
    return {
        colorClass: 'blue',
        svg: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>'
    };
}

// ==================================================
// ACTIONS & NAVIGATION
// ==================================================
async function handleNotificationClick(id, resourceType, resourceId, element) {
    if (!id) return;

    // Mark visually as read immediately
    if (element && element.classList.contains('unread')) {
        element.classList.remove('unread');
        const dot = element.querySelector('.co-notif-unread-dot');
        if (dot) dot.remove();
        if (unreadCount > 0) {
            unreadCount--;
            updateBadges(unreadCount);
        }
    }

    try {
        await notificationsApi.markAsRead(id);
    } catch (e) {
        // silent sync
    }

    // Deep link navigation
    if (resourceType === 'VERIFICATION_CASE' || resourceType === 'VERIFICATION_CONVERSATION') {
        window.location.href = '/app/company-owner/verification/';
    } else if (resourceType === 'APPLICATION') {
        window.location.href = '/app/company-owner/recruitment/candidates/';
    } else if (resourceType === 'INTERVIEW') {
        window.location.href = '/app/company-owner/recruitment/interviews/';
    }
}

async function markAllAsRead() {
    const unreadDots = document.querySelectorAll('.co-notif-unread-dot');
    unreadDots.forEach(dot => dot.remove());

    const items = document.querySelectorAll('.co-notif-item.unread');
    items.forEach(item => item.classList.remove('unread'));

    unreadCount = 0;
    updateBadges(0);

    try {
        await notificationsApi.markAllAsRead();
    } catch (e) {
        // quiet
    }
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

    // Mark all as read button
    const markReadBtn = document.getElementById('co-notif-mark-read');
    if (markReadBtn) {
        markReadBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            markAllAsRead();
        });
    }

    // Tabs filter
    const tabs = document.querySelectorAll('.co-notif-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => {
                t.classList.remove('active');
                t.setAttribute('aria-selected', 'false');
            });
            tab.classList.add('active');
            tab.setAttribute('aria-selected', 'true');
            currentTab = tab.getAttribute('data-tab');
            renderItems(currentNotifications);
        });
    });
}

export function toggleNotifications() {
    const panel = document.getElementById('co-notifications-panel');
    if (!panel) return;
    if (panel.hidden) {
        window.dispatchEvent(new CustomEvent('co:close-profile-menu'));
        panel.hidden = false;
        loadNotifications();
        loadUnreadCount();
    } else {
        panel.hidden = true;
    }
}

export function closeNotifications() {
    const panel = document.getElementById('co-notifications-panel');
    if (panel) panel.hidden = true;
}

// ==================================================
// UTILITY HELPERS
// ==================================================
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatTimeAgo(isoDate) {
    if (!isoDate) return 'Recently';
    const date = new Date(isoDate);
    const now = new Date();
    const diffSec = Math.floor((now - date) / 1000);

    if (diffSec < 60) return 'Just now';
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m ago`;
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h ago`;
    if (diffSec < 172800) return 'Yesterday';
    return date.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
}
