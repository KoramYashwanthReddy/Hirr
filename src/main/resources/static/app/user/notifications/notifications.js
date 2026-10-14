import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { notificationsApi } from './notifications.api.js';

let notificationsList = [];
let currentFilter = 'all';

async function initNotificationsPage() {
    initTopbar();
    initFooter();
    setupDOMEventListeners();
    await loadNotifications();
    await loadPreferences();
}

async function loadNotifications() {
    const container = document.getElementById('nt-feed-container');
    if (!container) return;

    try {
        const res = await notificationsApi.getNotifications(0, 50, 'desc');
        if (res && res.data && res.data.content) {
            notificationsList = res.data.content;
            renderNotifications(notificationsList);
            updateFilterCounters(notificationsList);
        } else {
            renderEmptyFeedState();
        }
    } catch (err) {
        console.error('[Notifications] Failed to fetch notifications:', err);
        renderEmptyFeedState();
    }
}

function renderNotifications(items) {
    const container = document.getElementById('nt-feed-container');
    if (!container) return;

    if (!items || items.length === 0) {
        renderEmptyFeedState();
        return;
    }

    container.innerHTML = '';

    items.forEach((notif, index) => {
        const itemEl = createNotificationItemElement(notif);
        container.appendChild(itemEl);

        if (index < items.length - 1) {
            const divider = document.createElement('div');
            divider.className = 'nt-divider';
            container.appendChild(divider);
        }
    });

    applyCurrentFilter();
}

function createNotificationItemElement(notif) {
    const item = document.createElement('div');
    const isUnread = notif.status === 'UNREAD';
    const category = getCategoryFromType(notif.type);

    item.className = `nt-feed-item ${isUnread ? 'unread' : ''}`;
    item.setAttribute('data-category', category);
    item.setAttribute('data-id', notif.id);

    const avatarInfo = getAvatarForNotif(notif);

    const timeAgoStr = formatRelativeTime(notif.createdAt);
    const actionBtnHtml = getActionBtnHtml(notif);

    item.innerHTML = `
        <div class="nt-item-avatar ${avatarInfo.bgClass}">${escapeHtml(avatarInfo.initials)}</div>
        <div class="nt-item-content">
            <div class="nt-item-header">
                <span class="nt-item-text">${formatNotifMessage(notif)}</span>
                <span class="nt-item-time">${escapeHtml(timeAgoStr)}</span>
            </div>
            ${actionBtnHtml ? `<div class="nt-item-actions">${actionBtnHtml}</div>` : ''}
        </div>
        ${isUnread ? '<span class="nt-unread-dot"></span>' : ''}
    `;

    // Click on unread notification marks it as read
    item.addEventListener('click', async (e) => {
        if (e.target.tagName === 'A' || e.target.tagName === 'BUTTON') return;
        if (item.classList.contains('unread')) {
            try {
                await notificationsApi.markAsRead(notif.id);
                notif.status = 'READ';
                item.classList.remove('unread');
                const dot = item.querySelector('.nt-unread-dot');
                if (dot) dot.remove();
                updateFilterCounters(notificationsList);
            } catch (err) {
                console.warn('[Notifications] Error marking as read:', err);
            }
        }
    });

    return item;
}

function getCategoryFromType(type) {
    if (!type) return 'network';
    const t = type.toString().toUpperCase();
    if (t.includes('APPLICATION')) return 'applications';
    if (t.includes('JOB') || t.includes('ALERT')) return 'jobs';
    return 'network';
}

function getAvatarForNotif(notif) {
    const title = notif.title || '';
    const msg = notif.message || '';
    const type = (notif.type || '').toString();
    
    let initials = '';
    const colors = ['blue-bg', 'green-bg', 'purple-bg', 'orange-bg', 'teal-bg'];
    const hashStr = (title + msg + type);
    let hash = 0;
    for (let i = 0; i < hashStr.length; i++) {
        hash = (hash << 5) - hash + hashStr.charCodeAt(i);
        hash |= 0;
    }
    const bgClass = colors[Math.abs(hash) % colors.length];

    if (title) {
        const words = title.trim().split(/\s+/);
        if (words.length >= 2) {
            initials = (words[0][0] + words[1][0]).toUpperCase();
        } else if (words[0].length >= 2) {
            initials = words[0].substring(0, 2).toUpperCase();
        } else {
            initials = words[0][0].toUpperCase();
        }
    } else {
        initials = 'NT';
    }

    return { initials, bgClass };
}

function formatNotifMessage(notif) {
    const title = notif.title ? escapeHtml(notif.title) : '';
    const msg = notif.message ? escapeHtml(notif.message) : '';

    if (title && msg) {
        if (msg.toLowerCase().includes(title.toLowerCase())) {
            return `<span>${msg}</span>`;
        }
        return `<strong>${title}:</strong> <span>${msg}</span>`;
    }
    return title ? `<strong>${title}</strong>` : `<span>${msg}</span>`;
}

function getActionBtnHtml(notif) {
    const type = (notif.type || '').toString().toUpperCase();
    const resType = (notif.relatedResourceType || '').toString().toUpperCase();
    const title = (notif.title || '').toLowerCase();
    const msg = (notif.message || '').toLowerCase();

    if (type === 'NETWORK_COMPANY_FOLLOWER') {
        return `<a href="/app/user/network/network.html?tab=followers" class="nt-btn-action">View Followers</a>`;
    }
    if (type === 'NETWORK_NEW_FOLLOWER' || resType === 'NETWORK_PROFILE') {
        const actorId = notif.relatedResourceId;
        if (actorId) {
            return `<a href="/app/user/view-profile/view-profile.html?id=${encodeURIComponent(actorId)}" class="nt-btn-action">View Profile</a>`;
        }
        return `<a href="/app/user/network/network.html?tab=followers" class="nt-btn-action">View Network</a>`;
    }
    if (resType === 'APPLICATION' || type.includes('APPLICATION') || msg.includes('application')) {
        return `<a href="/app/user/applications/applications.html" class="nt-btn-action">View Application</a>`;
    }
    if (resType === 'INTERVIEW' || type.includes('INTERVIEW') || msg.includes('inmail') || title.includes('inmail')) {
        return `<a href="/app/user/interviews/interviews.html" class="nt-btn-action">View Message</a>`;
    }
    if (resType === 'JOB_POSTING' || type.includes('JOB') || title.includes('job alert') || msg.includes('matching your alert')) {
        return `<a href="/app/user/jobs/jobs.html" class="nt-btn-action">View Job</a>`;
    }
    if (title.includes('follower') || msg.includes('following') || title.includes('network')) {
        return `<a href="/app/user/network/network.html?tab=followers" class="nt-btn-action">View Network</a>`;
    }
    if (title.includes('profile') || msg.includes('profile')) {
        return `<a href="/app/user/profile/profile.html" class="nt-btn-action">View Profile</a>`;
    }
    return '';
}

function formatRelativeTime(dateStr) {
    if (!dateStr) return 'Recently';
    const date = new Date(dateStr);
    if (isNaN(date.getTime())) return 'Recently';

    const now = new Date();
    const diffMs = now - date;
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMs / 3600000);
    const diffDays = Math.floor(diffMs / 86400000);

    if (diffMins < 60) return `${Math.max(1, diffMins)}m ago`;
    if (diffHours < 24) return `${diffHours} hours ago`;
    if (diffDays === 1) return '1 day ago';
    if (diffDays < 30) return `${diffDays} days ago`;
    return date.toLocaleDateString();
}

function updateFilterCounters(items) {
    const totalCount = items.length;
    const unreadCount = items.filter(n => n.status === 'UNREAD').length;

    const allChip = document.querySelector('.nt-chip[data-filter="all"]');
    if (allChip) allChip.textContent = `All (${totalCount})`;

    const unreadChip = document.querySelector('.nt-chip[data-filter="unread"]');
    if (unreadChip) unreadChip.textContent = `Unread (${unreadCount})`;

    // Update Topbar badge count if unread badge exists
    const topbarBadge = document.getElementById('topbar-notif-badge') || document.querySelector('.usr-topbar-nav-item[href*="notifications"] .usr-nav-count-badge');
    if (topbarBadge) {
        if (unreadCount > 0) {
            topbarBadge.textContent = unreadCount > 99 ? '99+' : unreadCount;
            topbarBadge.style.display = 'inline-flex';
        } else {
            topbarBadge.style.display = 'none';
        }
    }
}

function setupDOMEventListeners() {
    // Filter Chips
    const chips = document.querySelectorAll('.nt-chip');
    chips.forEach(chip => {
        chip.addEventListener('click', () => {
            chips.forEach(c => c.classList.remove('active'));
            chip.classList.add('active');

            currentFilter = chip.getAttribute('data-filter');
            applyCurrentFilter();
        });
    });

    // Sidebar Links
    const sidebarLinks = document.querySelectorAll('.nt-sidebar-link:not(.pref)');
    sidebarLinks.forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            sidebarLinks.forEach(l => l.classList.remove('active'));
            link.classList.add('active');

            const text = link.textContent.trim().toLowerCase();
            if (text.includes('all')) currentFilter = 'all';
            else if (text.includes('application')) currentFilter = 'applications';
            else if (text.includes('job')) currentFilter = 'jobs';
            else if (text.includes('network')) currentFilter = 'network';

            // Sync with chip
            const matchingChip = document.querySelector(`.nt-chip[data-filter="${currentFilter}"]`);
            if (matchingChip) {
                chips.forEach(c => c.classList.remove('active'));
                matchingChip.classList.add('active');
            }

            applyCurrentFilter();
        });
    });

    // Mark All Read Button
    const markAllBtn = document.getElementById('btn-mark-all-read');
    if (markAllBtn) {
        markAllBtn.addEventListener('click', async () => {
            try {
                await notificationsApi.markAllAsRead();
                notificationsList.forEach(n => n.status = 'READ');

                const unreadItems = document.querySelectorAll('.nt-feed-item.unread');
                unreadItems.forEach(item => {
                    item.classList.remove('unread');
                    const dot = item.querySelector('.nt-unread-dot');
                    if (dot) dot.remove();
                });

                updateFilterCounters(notificationsList);
            } catch (err) {
                console.error('[Notifications] Failed to mark all as read:', err);
            }
        });
    }
}

function applyCurrentFilter() {
    const items = document.querySelectorAll('.nt-feed-item');
    items.forEach(item => {
        if (currentFilter === 'all') {
            item.style.display = 'flex';
        } else if (currentFilter === 'unread') {
            item.style.display = item.classList.contains('unread') ? 'flex' : 'none';
        } else {
            const cat = item.getAttribute('data-category');
            item.style.display = (cat === currentFilter) ? 'flex' : 'none';
        }
    });
}

async function loadPreferences() {
    try {
        const res = await notificationsApi.getPreferences();
        if (res && res.data) {
            const prefs = res.data;
            const checkboxes = document.querySelectorAll('.nt-col-right .nt-toggle-input');
            if (checkboxes.length >= 3) {
                checkboxes[0].checked = prefs.generalNotificationsEnabled ?? true;
                checkboxes[1].checked = prefs.interviewNotificationsEnabled ?? true;
                checkboxes[2].checked = prefs.applicationStatusNotificationsEnabled ?? true;

                checkboxes.forEach((cb) => {
                    cb.addEventListener('change', async () => {
                        try {
                            await notificationsApi.updatePreferences({
                                enabled: true,
                                generalNotificationsEnabled: checkboxes[0].checked,
                                interviewNotificationsEnabled: checkboxes[1].checked,
                                applicationStatusNotificationsEnabled: checkboxes[2].checked,
                                applicationNotificationsEnabled: true,
                                interviewReminderNotificationsEnabled: true
                            });
                        } catch (err) {
                            console.warn('[Notifications] Preferences update error:', err);
                        }
                    });
                });
            }
        }
    } catch (err) {
        console.warn('[Notifications] Could not load preferences:', err);
    }
}

function renderEmptyFeedState() {
    const container = document.getElementById('nt-feed-container');
    if (!container) return;

    container.innerHTML = `
        <div style="padding:40px 20px; text-align:center; color:#64748B;">
            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:10px;">
                <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>
            </svg>
            <div style="font-weight:700; font-size:1rem; color:#0F172A; margin-bottom:4px;">No notifications yet</div>
            <div style="font-size:0.82rem;">You are all caught up! New application updates and recruiter alerts will appear here.</div>
        </div>
    `;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNotificationsPage);
} else {
    initNotificationsPage();
}
