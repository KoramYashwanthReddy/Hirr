// Permission-Aware Enterprise Support Navigation & Route Guard
import { storage } from '../../js/core/storage.js';

export function getEffectiveUser() {
    const user = storage.getUser();
    if (!user) return null;
    return {
        id: user.id || user.userId,
        email: user.email,
        name: user.name || user.fullName || user.email,
        role: (user.role || '').toUpperCase(),
        companyId: storage.getActiveCompanyId()
    };
}

const SUPPORT_NAV_ROUTES = [
    {
        key: 'agent',
        title: 'Agent Workspace',
        href: '/app/support-agent/',
        roles: ['SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN']
    },
    {
        key: 'specialist',
        title: 'Specialist Hub',
        href: '/app/support-specialist/',
        roles: ['SUPPORT_SPECIALIST', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN']
    },
    {
        key: 'lead',
        title: 'Lead / Queues',
        href: '/app/support-lead/',
        roles: ['SUPPORT_SPECIALIST', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN']
    },
    {
        key: 'manager',
        title: 'Manager / Roster',
        href: '/app/support-manager/',
        roles: ['SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN']
    },
    {
        key: 'admin',
        title: 'Administration',
        href: '/app/support-admin/',
        roles: ['SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN']
    },
    {
        key: 'auditor',
        title: 'Compliance & Audit',
        href: '/app/support-auditor/',
        roles: ['SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN']
    }
];

export function canAccessWorkspace(workspaceKey, userRole) {
    if (!userRole) return false;
    const target = SUPPORT_NAV_ROUTES.find(r => r.key === workspaceKey);
    if (!target) return false;
    return target.roles.includes(userRole);
}

export function initSupportNav(requiredRoles = [], currentKey = '') {
    ensureStylesheetLoaded();

    const token = storage.getToken();
    if (!token) {
        window.location.replace('/auth/login/?returnUrl=' + encodeURIComponent(window.location.pathname));
        return false;
    }

    const user = getEffectiveUser();
    const userRole = user ? user.role : 'USER';

    // Route Guard: Verify authorization for this workspace
    if (requiredRoles.length > 0 && !requiredRoles.includes(userRole)) {
        renderAccessDenied(userRole, requiredRoles);
        return false;
    }

    // Render permission-aware navigation bar in header
    renderNavigationTabs(userRole, currentKey);
    injectAccessibilityEnhancements();
    initSupportNotifications();
    setupLogoutHandlers();
    return true;
}

function injectAccessibilityEnhancements() {
    // 1. Inject Skip-To-Content Link if not already present
    if (!document.getElementById('support-skip-link')) {
        const skipLink = document.createElement('a');
        skipLink.id = 'support-skip-link';
        skipLink.href = '#main-content';
        skipLink.className = 'support-skip-link';
        skipLink.textContent = 'Skip to main content';
        document.body.insertBefore(skipLink, document.body.firstChild);
    }

    // 2. Ensure main landmark has id="main-content" for skip target
    const main = document.querySelector('main');
    if (main && !main.id) {
        main.id = 'main-content';
        main.tabIndex = -1;
    }

    // 3. Inject global ARIA live announcement region for screen readers
    if (!document.getElementById('support-live-announcer')) {
        const liveRegion = document.createElement('div');
        liveRegion.id = 'support-live-announcer';
        liveRegion.className = 'support-sr-only';
        liveRegion.setAttribute('role', 'status');
        liveRegion.setAttribute('aria-live', 'polite');
        liveRegion.setAttribute('aria-atomic', 'true');
        document.body.appendChild(liveRegion);
    }
}

/**
 * Announces a dynamic state update to assistive technologies.
 */
export function announceToScreenReader(message) {
    const el = document.getElementById('support-live-announcer');
    if (el) {
        el.textContent = '';
        setTimeout(() => { el.textContent = String(message || ''); }, 50);
    }
}

function ensureStylesheetLoaded() {
    if (!document.querySelector('link[href*="support-nav.css"]')) {
        const link = document.createElement('link');
        link.rel = 'stylesheet';
        link.href = '/app/common/support-nav.css';
        document.head.appendChild(link);
    }
}

function renderNavigationTabs(userRole, currentKey) {
    const header = document.querySelector('.ticket-portal-header');
    if (!header) return;

    // Filter permitted navigation routes
    const permittedRoutes = SUPPORT_NAV_ROUTES.filter(r => r.roles.includes(userRole));

    // Do not show navigation switcher if user only has access to a single route
    if (permittedRoutes.length <= 1) return;

    let navContainer = document.getElementById('support-role-nav-tabs');
    if (!navContainer) {
        navContainer = document.createElement('nav');
        navContainer.id = 'support-role-nav-tabs';
        navContainer.className = 'support-nav-tabs';
        navContainer.setAttribute('aria-label', 'Support Workspaces');

        // Insert after the title/brand element in header
        const brandArea = header.firstElementChild;
        if (brandArea && brandArea.nextSibling) {
            header.insertBefore(navContainer, brandArea.nextSibling);
        } else {
            header.appendChild(navContainer);
        }
    }

    navContainer.innerHTML = permittedRoutes.map(r => `
        <a href="${r.href}" class="support-nav-tab-link ${r.key === currentKey ? 'active' : ''}">
            ${escapeHtml(r.title)}
        </a>
    `).join('');
}

function renderAccessDenied(currentRole, requiredRoles) {
    const main = document.querySelector('main');
    if (main) {
        main.innerHTML = `
            <div class="support-access-denied-container">
                <div class="support-access-denied-title">403 &mdash; Access Restricted</div>
                <div class="support-access-denied-desc">
                    Your current identity role (<strong style="color: #f87171;">${escapeHtml(currentRole || 'UNKNOWN')}</strong>)
                    does not possess the required authorization to view this workspace.
                    <br>Required roles: <span style="color: #94a3b8;">${escapeHtml(requiredRoles.join(', '))}</span>
                </div>
                <div>
                    <a href="${getAuthorizedHome(currentRole)}" class="ticket-btn ticket-btn-primary" style="padding: 8px 18px; text-decoration: none;">
                        Return to Authorized Workspace
                    </a>
                </div>
            </div>
        `;
    }
}

function getAuthorizedHome(role) {
    switch (role) {
        case 'SUPPORT_AGENT':                return '/app/support-agent/';
        case 'SUPPORT_TEAM_LEAD':           return '/app/support-team-lead/';
        case 'SUPPORT_LEAD':                return '/app/support-lead/';
        case 'SUPPORT_MANAGER':             return '/app/support-manager/';
        case 'SUPPORT_ADMIN':               return '/app/support-admin/';
        case 'TECHNICAL_SUPPORT_SPECIALIST':return '/app/technical-support-specialist/';
        case 'BILLING_SUPPORT_SPECIALIST':  return '/app/billing-support-specialist/';
        case 'TRUST_SAFETY_SPECIALIST':     return '/app/trust-safety-specialist/';
        case 'ESCALATION_MANAGER':          return '/app/escalation-manager/';
        case 'CUSTOMER_SUCCESS_MANAGER':    return '/app/customer-success-manager/';
        case 'SUPPORT_QUALITY_AUDITOR':     return '/app/support-quality-auditor/';
        case 'SUPPORT_AUDITOR':             return '/app/support-auditor/';
        case 'SUPPORT_SPECIALIST':          return '/app/support-specialist/';
        default:                            return '/app/user/';
    }
}

function setupLogoutHandlers() {
    const logoutBtns = document.querySelectorAll('#btn-agent-logout, #btn-auditor-logout, .ticket-btn-logout');
    logoutBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            cleanupNotifications();
            storage.clearAuth();
            window.location.replace('/auth/login/');
        });
    });
}

/* ==========================================================================
   Real-Time Notifications, Alerts & Interactive UI Integration (SRUI-29)
   ========================================================================== */

let notificationState = {
    unreadCount: 0,
    items: [],
    isOpen: false,
    sse: null,
    pollTimer: null,
    initialized: false
};

export function getNotificationState() {
    return { ...notificationState };
}

export function initSupportNotifications() {
    if (typeof window === 'undefined' || typeof document === 'undefined') return;
    if (notificationState.initialized) return;

    injectNotificationMarkup();
    bindNotificationEvents();
    fetchUnreadCount();
    connectRealtimeNotifications();

    window.addEventListener('beforeunload', cleanupNotifications);
    notificationState.initialized = true;
}

function injectNotificationMarkup() {
    const header = document.querySelector('.ticket-portal-header');
    if (!header) return;

    if (document.getElementById('support-notification-bell-wrapper')) return;

    const wrapper = document.createElement('div');
    wrapper.id = 'support-notification-bell-wrapper';
    wrapper.className = 'support-notification-bell-wrapper';

    wrapper.innerHTML = `
        <button id="btn-support-notifications" class="support-notification-btn" aria-label="Notifications" aria-expanded="false" aria-haspopup="true" title="Support Notifications">
            <svg class="support-bell-icon" viewBox="0 0 24 24" aria-hidden="true">
                <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path>
                <path d="M13.73 21a2 2 0 0 1-3.46 0"></path>
            </svg>
            <span id="badge-support-notifications-count" class="support-notification-badge" style="display: none;" aria-live="polite">0</span>
        </button>
        <div id="panel-support-notifications" class="support-notification-panel" style="display: none;" role="region" aria-label="Notifications panel">
            <div class="support-notification-header">
                <div class="support-notification-header-title">
                    <span>Notifications</span>
                    <span id="support-notification-header-count" class="support-notification-header-pill">0 unread</span>
                </div>
                <div class="support-notification-header-actions">
                    <button type="button" id="btn-support-mark-all-read" class="support-notification-action-btn" title="Mark all notifications as read">Mark all read</button>
                    <button type="button" id="btn-support-refresh-notifications" class="support-notification-action-btn" title="Refresh notifications" aria-label="Refresh">↻</button>
                </div>
            </div>
            <div id="support-notification-list" class="support-notification-list" role="feed" aria-busy="false">
                <div class="support-notification-empty">No notifications</div>
            </div>
            <div class="support-notification-footer">
                <span id="support-realtime-status-indicator" class="support-realtime-status-indicator" title="Real-time SSE active">
                    <span class="support-realtime-dot"></span> Live
                </span>
                <button type="button" id="btn-support-close-notifications" class="support-notification-action-btn">Close</button>
            </div>
        </div>
    `;

    // Insert into right-hand control area
    const logoutBtn = header.querySelector('#btn-agent-logout, #btn-auditor-logout, .ticket-btn-logout, button[id*="logout"]');
    if (logoutBtn && logoutBtn.parentElement) {
        logoutBtn.parentElement.insertBefore(wrapper, logoutBtn);
    } else {
        const lastChild = header.lastElementChild;
        if (lastChild && lastChild !== header.firstElementChild) {
            lastChild.insertBefore(wrapper, lastChild.firstChild);
        } else {
            header.appendChild(wrapper);
        }
    }
}

function bindNotificationEvents() {
    const triggerBtn = document.getElementById('btn-support-notifications');
    const panel = document.getElementById('panel-support-notifications');
    const markAllBtn = document.getElementById('btn-support-mark-all-read');
    const refreshBtn = document.getElementById('btn-support-refresh-notifications');
    const closeBtn = document.getElementById('btn-support-close-notifications');

    if (triggerBtn) {
        triggerBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleNotificationPanel();
        });
    }

    if (markAllBtn) {
        markAllBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            markAllNotificationsRead();
        });
    }

    if (refreshBtn) {
        refreshBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            fetchNotificationList();
            fetchUnreadCount();
        });
    }

    if (closeBtn) {
        closeBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            closeNotificationPanel();
        });
    }

    // Close on outside click
    document.addEventListener('click', (e) => {
        if (!notificationState.isOpen) return;
        const wrapper = document.getElementById('support-notification-bell-wrapper');
        if (wrapper && !wrapper.contains(e.target)) {
            closeNotificationPanel();
        }
    });

    // Close on Escape key and return focus to bell button
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && notificationState.isOpen) {
            closeNotificationPanel();
            triggerBtn?.focus();
        }
    });
}

export function toggleNotificationPanel() {
    if (notificationState.isOpen) {
        closeNotificationPanel();
    } else {
        openNotificationPanel();
    }
}

export function openNotificationPanel() {
    const panel = document.getElementById('panel-support-notifications');
    const triggerBtn = document.getElementById('btn-support-notifications');
    if (!panel) return;

    panel.style.display = 'flex';
    notificationState.isOpen = true;
    triggerBtn?.setAttribute('aria-expanded', 'true');

    fetchNotificationList();
}

export function closeNotificationPanel() {
    const panel = document.getElementById('panel-support-notifications');
    const triggerBtn = document.getElementById('btn-support-notifications');
    if (!panel) return;

    panel.style.display = 'none';
    notificationState.isOpen = false;
    triggerBtn?.setAttribute('aria-expanded', 'false');
}

export async function fetchUnreadCount() {
    const token = storage.getToken();
    if (!token) return 0;

    try {
        const res = await fetch('/api/v1/notifications/unread-count', {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });
        if (!res.ok) return notificationState.unreadCount;
        const body = await res.json();
        const count = body?.data?.unreadCount ?? 0;
        updateUnreadBadge(count);
        return count;
    } catch (err) {
        console.warn('Unable to retrieve unread notification count:', err);
        return notificationState.unreadCount;
    }
}

export function updateUnreadBadge(count) {
    const prevCount = notificationState.unreadCount;
    notificationState.unreadCount = Math.max(0, count);

    const badge = document.getElementById('badge-support-notifications-count');
    const headerCount = document.getElementById('support-notification-header-count');
    const triggerBtn = document.getElementById('btn-support-notifications');

    if (badge) {
        if (notificationState.unreadCount > 0) {
            badge.textContent = notificationState.unreadCount > 99 ? '99+' : String(notificationState.unreadCount);
            badge.style.display = 'block';
        } else {
            badge.textContent = '0';
            badge.style.display = 'none';
        }
    }

    if (headerCount) {
        headerCount.textContent = `${notificationState.unreadCount} unread`;
    }

    if (triggerBtn) {
        triggerBtn.setAttribute('aria-label', `Notifications (${notificationState.unreadCount} unread)`);
    }

    if (notificationState.unreadCount > prevCount) {
        announceToScreenReader(`You have ${notificationState.unreadCount} unread support notifications.`);
    }
}

export async function fetchNotificationList() {
    const listEl = document.getElementById('support-notification-list');
    if (!listEl) return;

    listEl.setAttribute('aria-busy', 'true');
    listEl.innerHTML = '<div class="support-notification-loading">Loading notifications...</div>';

    const token = storage.getToken();
    try {
        const res = await fetch('/api/v1/notifications?page=0&size=15&sortDirection=desc', {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });

        if (!res.ok) {
            listEl.innerHTML = `
                <div class="support-notification-error">
                    <div>Unable to load notifications.</div>
                    <button type="button" id="btn-support-retry-notifs" class="support-notification-retry-btn">Retry</button>
                </div>
            `;
            document.getElementById('btn-support-retry-notifs')?.addEventListener('click', fetchNotificationList);
            return;
        }

        const body = await res.json();
        const items = body?.data?.content || [];
        notificationState.items = items;
        renderNotificationItems(items);
    } catch (err) {
        listEl.innerHTML = '<div class="support-notification-error">Network error loading notifications.</div>';
    } finally {
        listEl.setAttribute('aria-busy', 'false');
    }
}

export function renderNotificationItems(items) {
    const listEl = document.getElementById('support-notification-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<div class="support-notification-empty">No notifications</div>';
        return;
    }

    listEl.innerHTML = items.map(item => {
        const isUnread = item.status === 'UNREAD';
        const formattedDate = formatNotificationTime(item.createdAt);
        const resourceLink = getResourceDeepLink(item);

        return `
            <div class="support-notification-item ${isUnread ? 'unread' : ''}" id="notif-item-${item.id}" data-id="${item.id}">
                <div class="support-notification-item-top">
                    <span class="support-notification-type-tag">${escapeHtml(item.type || 'ALERT')}</span>
                    <span class="support-notification-item-time">${escapeHtml(formattedDate)}</span>
                </div>
                <div class="support-notification-item-title">${escapeHtml(item.title || 'Notification')}</div>
                <div class="support-notification-item-msg">${escapeHtml(item.message || '')}</div>
                <div class="support-notification-item-footer">
                    <div>
                        ${resourceLink}
                    </div>
                    <div>
                        <button type="button" class="support-notification-action-btn btn-toggle-read" data-id="${item.id}" data-action="${isUnread ? 'read' : 'unread'}">
                            ${isUnread ? 'Mark read' : 'Mark unread'}
                        </button>
                    </div>
                </div>
            </div>
        `;
    }).join('');

    // Attach item action handlers
    listEl.querySelectorAll('.btn-toggle-read').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = btn.getAttribute('data-id');
            const action = btn.getAttribute('data-action');
            if (action === 'read') {
                markNotificationRead(id);
            } else {
                markNotificationUnread(id);
            }
        });
    });
}

function getResourceDeepLink(item) {
    if (item.relatedResourceId) {
        if (item.relatedResourceType === 'TICKET' || !item.relatedResourceType) {
            return `<a href="#ticket-${item.relatedResourceId}" class="support-notification-action-btn" style="text-decoration: none; color: #38bdf8;">Ticket #${item.relatedResourceId}</a>`;
        }
    }
    return '';
}

function formatNotificationTime(isoDateStr) {
    if (!isoDateStr) return '';
    try {
        const d = new Date(isoDateStr);
        if (isNaN(d.getTime())) return isoDateStr;
        const diffMs = Date.now() - d.getTime();
        const diffMins = Math.floor(diffMs / 60000);
        if (diffMins < 1) return 'Just now';
        if (diffMins < 60) return `${diffMins}m ago`;
        const diffHours = Math.floor(diffMins / 60);
        if (diffHours < 24) return `${diffHours}h ago`;
        const diffDays = Math.floor(diffHours / 24);
        if (diffDays < 7) return `${diffDays}d ago`;
        return d.toLocaleDateString();
    } catch (_) {
        return isoDateStr;
    }
}

export async function markNotificationRead(id) {
    const token = storage.getToken();
    if (!token) return false;

    try {
        const res = await fetch(`/api/v1/notifications/${id}/read`, {
            method: 'PATCH',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });
        if (res.ok) {
            // Update local state
            const target = notificationState.items.find(i => String(i.id) === String(id));
            if (target && target.status === 'UNREAD') {
                target.status = 'READ';
                updateUnreadBadge(notificationState.unreadCount - 1);
            }
            renderNotificationItems(notificationState.items);
            return true;
        }
    } catch (err) {
        console.warn('Failed to mark notification read:', err);
    }
    return false;
}

export async function markNotificationUnread(id) {
    const token = storage.getToken();
    if (!token) return false;

    try {
        const res = await fetch(`/api/v1/notifications/${id}/unread`, {
            method: 'PATCH',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });
        if (res.ok) {
            const target = notificationState.items.find(i => String(i.id) === String(id));
            if (target && target.status !== 'UNREAD') {
                target.status = 'UNREAD';
                updateUnreadBadge(notificationState.unreadCount + 1);
            }
            renderNotificationItems(notificationState.items);
            return true;
        }
    } catch (err) {
        console.warn('Failed to mark notification unread:', err);
    }
    return false;
}

export async function markAllNotificationsRead() {
    const token = storage.getToken();
    if (!token) return false;

    try {
        const res = await fetch('/api/v1/notifications/read-all', {
            method: 'PATCH',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Accept': 'application/json'
            }
        });
        if (res.ok) {
            notificationState.items.forEach(i => { i.status = 'READ'; });
            updateUnreadBadge(0);
            renderNotificationItems(notificationState.items);
            announceToScreenReader('All notifications have been marked as read.');
            return true;
        }
    } catch (err) {
        console.warn('Failed to mark all notifications read:', err);
    }
    return false;
}

export async function connectRealtimeNotifications() {
    if (typeof window === 'undefined') return;
    const token = storage.getToken();
    if (!token) return;

    // 1. Attempt Server-Sent Events (SSE) connection with secure stream ticket
    if (typeof EventSource !== 'undefined') {
        try {
            const ticketRes = await fetch('/api/v1/notifications/stream-ticket', {
                method: 'POST',
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Accept': 'application/json'
                }
            });

            if (ticketRes.ok) {
                const ticketBody = await ticketRes.json();
                const ticket = ticketBody?.data?.ticket;
                if (ticket) {
                    notificationState.sse = new EventSource(`/api/v1/notifications/stream?ticket=${encodeURIComponent(ticket)}`);

                    notificationState.sse.addEventListener('connected', () => {
                        setRealtimeStatus(true);
                    });

                    notificationState.sse.addEventListener('notification', (e) => {
                        try {
                            const data = JSON.parse(e.data);
                            handleIncomingNotification(data);
                        } catch (_) {}
                    });

                    notificationState.sse.onmessage = (e) => {
                        try {
                            const data = JSON.parse(e.data);
                            handleIncomingNotification(data);
                        } catch (_) {}
                    };

                    notificationState.sse.onerror = () => {
                        setRealtimeStatus(false);
                        if (notificationState.sse) {
                            notificationState.sse.close();
                            notificationState.sse = null;
                        }
                        startFallbackPolling();
                    };
                    return;
                }
            }
        } catch (e) {
            console.warn('Real-time SSE initiation failed, falling back to polling:', e);
        }
    }

    // 2. Fallback Polling
    startFallbackPolling();
}

function handleIncomingNotification(notification) {
    if (!notification) return;

    // Increment count
    updateUnreadBadge(notificationState.unreadCount + 1);

    // Announce to screen reader
    const title = notification.title || 'Support notification received';
    announceToScreenReader(`New alert: ${title}`);

    // If panel is populated, prepend
    if (notificationState.items) {
        notificationState.items.unshift({
            id: notification.id || Date.now(),
            type: notification.type || 'SUPPORT_ALERT',
            title: notification.title || 'Support Update',
            message: notification.message || '',
            status: 'UNREAD',
            relatedResourceId: notification.relatedResourceId,
            relatedResourceType: notification.relatedResourceType,
            createdAt: notification.createdAt || new Date().toISOString()
        });
        if (notificationState.isOpen) {
            renderNotificationItems(notificationState.items);
        }
    }
}

function setRealtimeStatus(isLive) {
    const indicator = document.getElementById('support-realtime-status-indicator');
    if (!indicator) return;

    const dot = indicator.querySelector('.support-realtime-dot');
    if (isLive) {
        dot?.classList.remove('offline');
        indicator.title = 'Real-time SSE active';
    } else {
        dot?.classList.add('offline');
        indicator.title = 'Polling fallback active';
    }
}

function startFallbackPolling() {
    if (notificationState.pollTimer) return;
    notificationState.pollTimer = setInterval(() => {
        fetchUnreadCount();
        if (notificationState.isOpen) {
            fetchNotificationList();
        }
    }, 30000);
}

export function cleanupNotifications() {
    if (notificationState.sse) {
        notificationState.sse.close();
        notificationState.sse = null;
    }
    if (notificationState.pollTimer) {
        clearInterval(notificationState.pollTimer);
        notificationState.pollTimer = null;
    }
    notificationState.initialized = false;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}
