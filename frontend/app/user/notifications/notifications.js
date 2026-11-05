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
    initRealtimeStream();
    setupPushOptIn();
}

async function loadNotifications() {
    const container = document.getElementById('nt-feed-container');
    if (!container) return;

    try {
        let statusParam = null;
        let categoryParam = null;

        if (currentFilter === 'unread') {
            statusParam = 'UNREAD';
        } else if (currentFilter !== 'all') {
            categoryParam = currentFilter;
        }

        const res = await notificationsApi.getNotifications(0, 50, 'desc', statusParam, categoryParam);
        if (res && res.data && res.data.content) {
            notificationsList = res.data.content;
            renderNotifications(notificationsList);
            await updateAuthoritativeUnreadCount();
        } else {
            renderEmptyFeedState();
        }
    } catch (err) {
        console.error('[Notifications] Failed to fetch notifications:', err);
        renderEmptyFeedState();
    }
}

async function updateAuthoritativeUnreadCount() {
    try {
        const countRes = await notificationsApi.getUnreadCount();
        const unreadCount = (countRes && countRes.data && typeof countRes.data.count === 'number')
                ? countRes.data.count
                : notificationsList.filter(n => n.status === 'UNREAD').length;

        const totalCount = notificationsList.length;

        const allChip = document.querySelector('.nt-chip[data-filter="all"]');
        if (allChip) allChip.textContent = `All (${totalCount})`;

        const unreadChip = document.querySelector('.nt-chip[data-filter="unread"]');
        if (unreadChip) unreadChip.textContent = `Unread (${unreadCount})`;

        // Update Topbar badge
        const topbarBadge = document.getElementById('topbar-notif-badge') || document.querySelector('.usr-topbar-nav-item[href*="notifications"] .usr-nav-count-badge');
        if (topbarBadge) {
            if (unreadCount > 0) {
                topbarBadge.textContent = unreadCount > 99 ? '99+' : unreadCount;
                topbarBadge.style.display = 'inline-flex';
            } else {
                topbarBadge.style.display = 'none';
            }
        }
    } catch (err) {
        console.warn('[Notifications] Error fetching authoritative unread count:', err);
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
    item.id = `notif-item-${notif.id}`;
    item.setAttribute('data-category', category);
    item.setAttribute('data-id', notif.id);

    const avatarInfo = getAvatarForNotif(notif);
    const timeAgoStr = formatRelativeTime(notif.createdAt);
    const actionBtnHtml = getActionBtnHtml(notif);

    item.innerHTML = `
        <div class="nt-item-avatar ${avatarInfo.bgClass}">${escapeHtml(avatarInfo.initials)}</div>
        <div class="nt-item-content">
            <div class="nt-item-header" style="display:flex; justify-content:space-between; align-items:flex-start;">
                <div>
                    <span class="nt-item-text">${formatNotifMessage(notif)}</span>
                    <span class="nt-item-time" style="margin-left:8px;">${escapeHtml(timeAgoStr)}</span>
                </div>
                <div class="nt-item-controls" style="display:flex; align-items:center; gap:6px;">
                    <button class="nt-btn-toggle-read" type="button" style="background:transparent; border:none; cursor:pointer; font-size:11px; color:#64748B; padding:2px 6px; border-radius:4px; text-decoration:underline;">
                        ${isUnread ? 'Mark read' : 'Mark unread'}
                    </button>
                </div>
            </div>
            ${actionBtnHtml ? `<div class="nt-item-actions">${actionBtnHtml}</div>` : ''}
        </div>
        ${isUnread ? '<span class="nt-unread-dot"></span>' : ''}
    `;

    // Toggle button handler
    const toggleBtn = item.querySelector('.nt-btn-toggle-read');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', async (e) => {
            e.stopPropagation();
            if (notif.status === 'UNREAD') {
                try {
                    await notificationsApi.markAsRead(notif.id);
                    notif.status = 'READ';
                    item.classList.remove('unread');
                    const dot = item.querySelector('.nt-unread-dot');
                    if (dot) dot.remove();
                    toggleBtn.textContent = 'Mark unread';
                    await updateAuthoritativeUnreadCount();
                } catch (err) {
                    console.warn('[Notifications] Error marking as read:', err);
                }
            } else {
                try {
                    await notificationsApi.markAsUnread(notif.id);
                    notif.status = 'UNREAD';
                    item.classList.add('unread');
                    if (!item.querySelector('.nt-unread-dot')) {
                        const dot = document.createElement('span');
                        dot.className = 'nt-unread-dot';
                        item.appendChild(dot);
                    }
                    toggleBtn.textContent = 'Mark read';
                    await updateAuthoritativeUnreadCount();
                } catch (err) {
                    console.warn('[Notifications] Error marking as unread:', err);
                }
            }
        });
    }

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
                if (toggleBtn) toggleBtn.textContent = 'Mark unread';
                await updateAuthoritativeUnreadCount();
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
    if (t.includes('INTERVIEW')) return 'interviews';
    if (t.includes('VERIFICATION')) return 'verification';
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

function setupDOMEventListeners() {
    // Filter Chips
    const chips = document.querySelectorAll('.nt-chip');
    chips.forEach(chip => {
        chip.addEventListener('click', async () => {
            chips.forEach(c => c.classList.remove('active'));
            chip.classList.add('active');

            currentFilter = chip.getAttribute('data-filter');
            await loadNotifications();
        });
    });

    // Sidebar Links
    const sidebarLinks = document.querySelectorAll('.nt-sidebar-link:not(.pref)');
    sidebarLinks.forEach(link => {
        link.addEventListener('click', async (e) => {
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

            await loadNotifications();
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
                    const toggleBtn = item.querySelector('.nt-btn-toggle-read');
                    if (toggleBtn) toggleBtn.textContent = 'Mark unread';
                });

                await updateAuthoritativeUnreadCount();
            } catch (err) {
                console.error('[Notifications] Failed to mark all as read:', err);
            }
        });
    }

    // Save Preferences Button
    const savePrefsBtn = document.getElementById('btn-save-preferences');
    if (savePrefsBtn) {
        savePrefsBtn.addEventListener('click', async () => {
            const feedbackEl = document.getElementById('nt-pref-feedback');
            try {
                savePrefsBtn.disabled = true;
                savePrefsBtn.textContent = 'Saving...';

                const emailChecked = document.getElementById('nt-toggle-email')?.checked ?? true;
                const digestChecked = document.getElementById('nt-toggle-digest')?.checked ?? false;
                const digestFreq = document.getElementById('nt-digest-frequency')?.value || 'DAILY';
                const quietChecked = document.getElementById('nt-toggle-quiet')?.checked ?? false;
                const quietStart = document.getElementById('nt-quiet-start')?.value || '22:00';
                const quietEnd = document.getElementById('nt-quiet-end')?.value || '08:00';
                const timezone = document.getElementById('nt-timezone')?.value || 'UTC';

                await notificationsApi.updatePreferences({
                    enabled: true,
                    generalNotificationsEnabled: true,
                    interviewNotificationsEnabled: true,
                    applicationStatusNotificationsEnabled: true,
                    applicationNotificationsEnabled: true,
                    interviewReminderNotificationsEnabled: true,
                    emailNotificationsEnabled: emailChecked,
                    inAppNotificationsEnabled: true,
                    digestEnabled: digestChecked,
                    digestFrequency: digestFreq,
                    quietHoursEnabled: quietChecked,
                    quietHoursStart: quietStart,
                    quietHoursEnd: quietEnd,
                    timezone: timezone
                });

                if (feedbackEl) {
                    feedbackEl.style.color = '#059669';
                    feedbackEl.textContent = 'Settings saved successfully!';
                    feedbackEl.style.display = 'block';
                    setTimeout(() => { feedbackEl.style.display = 'none'; }, 3000);
                }
            } catch (err) {
                console.error('[Notifications] Failed to save preferences:', err);
                if (feedbackEl) {
                    feedbackEl.style.color = '#DC2626';
                    feedbackEl.textContent = err.message || 'Failed to save settings';
                    feedbackEl.style.display = 'block';
                }
            } finally {
                savePrefsBtn.disabled = false;
                savePrefsBtn.textContent = 'Save Settings';
            }
        });
    }

    // Trigger Digest Now Button
    const triggerDigestBtn = document.getElementById('btn-trigger-digest');
    if (triggerDigestBtn) {
        triggerDigestBtn.addEventListener('click', async () => {
            const feedbackEl = document.getElementById('nt-pref-feedback');
            try {
                triggerDigestBtn.disabled = true;
                triggerDigestBtn.textContent = 'Generating...';

                const digestFreq = document.getElementById('nt-digest-frequency')?.value || 'DAILY';
                const res = await notificationsApi.triggerDigest(digestFreq);

                if (feedbackEl) {
                    feedbackEl.style.color = '#059669';
                    const items = res?.data?.itemCount ?? 0;
                    feedbackEl.textContent = `Digest processed (${items} items included)`;
                    feedbackEl.style.display = 'block';
                    setTimeout(() => { feedbackEl.style.display = 'none'; }, 4000);
                }
            } catch (err) {
                console.error('[Notifications] Failed to trigger digest:', err);
                if (feedbackEl) {
                    feedbackEl.style.color = '#DC2626';
                    feedbackEl.textContent = err.message || 'Digest generation failed';
                    feedbackEl.style.display = 'block';
                }
            } finally {
                triggerDigestBtn.disabled = false;
                triggerDigestBtn.textContent = 'Generate Digest Now';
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
            const emailToggle = document.getElementById('nt-toggle-email');
            const digestToggle = document.getElementById('nt-toggle-digest');
            const digestFreq = document.getElementById('nt-digest-frequency');
            const quietToggle = document.getElementById('nt-toggle-quiet');
            const quietStart = document.getElementById('nt-quiet-start');
            const quietEnd = document.getElementById('nt-quiet-end');
            const timezoneSelect = document.getElementById('nt-timezone');

            if (emailToggle) emailToggle.checked = prefs.emailNotificationsEnabled ?? true;
            if (digestToggle) digestToggle.checked = prefs.digestEnabled ?? false;
            if (digestFreq && prefs.digestFrequency) digestFreq.value = prefs.digestFrequency;
            if (quietToggle) quietToggle.checked = prefs.quietHoursEnabled ?? false;
            if (quietStart && prefs.quietHoursStart) quietStart.value = prefs.quietHoursStart;
            if (quietEnd && prefs.quietHoursEnd) quietEnd.value = prefs.quietHoursEnd;
            if (timezoneSelect && prefs.timezone) timezoneSelect.value = prefs.timezone;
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

// ==========================================
// Module 25: Real-time SSE & Browser Push
// ==========================================

let realtimeEventSource = null;
let sseReconnectAttempts = 0;
let sseReconnectTimer = null;
let fallbackPollingTimer = null;

async function initRealtimeStream() {
    if (!('EventSource' in window)) {
        console.warn('[Realtime] EventSource not supported by browser; starting fallback polling');
        startFallbackPolling();
        return;
    }

    try {
        const ticketRes = await notificationsApi.getStreamTicket();
        if (!ticketRes || !ticketRes.data || !ticketRes.data.ticket) {
            throw new Error('Unable to acquire SSE stream ticket');
        }

        const ticket = ticketRes.data.ticket;
        const streamUrl = `/api/notifications/stream?ticket=${encodeURIComponent(ticket)}`;

        if (realtimeEventSource) {
            realtimeEventSource.close();
        }

        realtimeEventSource = new EventSource(streamUrl);

        realtimeEventSource.addEventListener('connected', (event) => {
            console.log('[Realtime] Connected to SSE notification stream');
            sseReconnectAttempts = 0;
            stopFallbackPolling();
        });

        realtimeEventSource.addEventListener('notification.created', async (event) => {
            console.log('[Realtime] Received notification.created event');
            await loadNotifications();
        });

        realtimeEventSource.addEventListener('notification.read', async (event) => {
            try {
                const data = JSON.parse(event.data);
                if (data && data.notificationId) {
                    const item = notificationsList.find(n => n.id === data.notificationId);
                    if (item) item.status = 'READ';
                    const el = document.getElementById(`notif-item-${data.notificationId}`);
                    if (el) {
                        el.classList.remove('unread');
                        const dot = el.querySelector('.nt-unread-dot');
                        if (dot) dot.style.display = 'none';
                        const toggleBtn = el.querySelector('.nt-btn-toggle-read');
                        if (toggleBtn) toggleBtn.textContent = 'Mark unread';
                    }
                }
                if (data && typeof data.unreadCount === 'number') {
                    updateUnreadBadgesDirect(data.unreadCount);
                } else {
                    await updateAuthoritativeUnreadCount();
                }
            } catch (e) {
                await updateAuthoritativeUnreadCount();
            }
        });

        realtimeEventSource.addEventListener('notification.unread', async (event) => {
            try {
                const data = JSON.parse(event.data);
                if (data && data.notificationId) {
                    const item = notificationsList.find(n => n.id === data.notificationId);
                    if (item) item.status = 'UNREAD';
                    const el = document.getElementById(`notif-item-${data.notificationId}`);
                    if (el) {
                        el.classList.add('unread');
                        const dot = el.querySelector('.nt-unread-dot');
                        if (dot) dot.style.display = 'block';
                        const toggleBtn = el.querySelector('.nt-btn-toggle-read');
                        if (toggleBtn) toggleBtn.textContent = 'Mark read';
                    }
                }
                if (data && typeof data.unreadCount === 'number') {
                    updateUnreadBadgesDirect(data.unreadCount);
                } else {
                    await updateAuthoritativeUnreadCount();
                }
            } catch (e) {
                await updateAuthoritativeUnreadCount();
            }
        });

        realtimeEventSource.addEventListener('notification.unread-count.changed', (event) => {
            try {
                const data = JSON.parse(event.data);
                if (data && typeof data.unreadCount === 'number') {
                    updateUnreadBadgesDirect(data.unreadCount);
                }
            } catch (e) {
                updateAuthoritativeUnreadCount();
            }
        });

        realtimeEventSource.addEventListener('notification.inbox.changed', async () => {
            console.log('[Realtime] Received notification.inbox.changed event');
            await loadNotifications();
        });

        realtimeEventSource.addEventListener('ping', () => {
            // Heartbeat received
        });

        realtimeEventSource.onerror = (err) => {
            console.warn('[Realtime] SSE connection error or closed, scheduling reconnect...', err);
            if (realtimeEventSource) {
                realtimeEventSource.close();
                realtimeEventSource = null;
            }
            scheduleSseReconnect();
        };

    } catch (err) {
        console.error('[Realtime] Failed to initialize SSE stream:', err);
        scheduleSseReconnect();
    }
}

function updateUnreadBadgesDirect(unreadCount) {
    const unreadChip = document.querySelector('.nt-chip[data-filter="unread"]');
    if (unreadChip) unreadChip.textContent = `Unread (${unreadCount})`;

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

function scheduleSseReconnect() {
    if (sseReconnectTimer) return;

    sseReconnectAttempts++;
    if (sseReconnectAttempts > 5) {
        console.warn('[Realtime] Exceeded maximum SSE reconnect attempts. Switching to fallback polling.');
        startFallbackPolling();
        return;
    }

    const delayMs = Math.min(30000, 2000 * Math.pow(2, sseReconnectAttempts - 1));
    console.log(`[Realtime] Reconnecting SSE in ${delayMs}ms (attempt ${sseReconnectAttempts})...`);

    sseReconnectTimer = setTimeout(async () => {
        sseReconnectTimer = null;
        await initRealtimeStream();
    }, delayMs);
}

function startFallbackPolling() {
    if (fallbackPollingTimer) return;
    fallbackPollingTimer = setInterval(async () => {
        if (!document.hidden) {
            await updateAuthoritativeUnreadCount();
        }
    }, 30000);
}

function stopFallbackPolling() {
    if (fallbackPollingTimer) {
        clearInterval(fallbackPollingTimer);
        fallbackPollingTimer = null;
    }
}

async function setupPushOptIn() {
    if (!('serviceWorker' in navigator) || !('PushManager' in window)) {
        console.log('[Push] Service workers or PushManager not supported in this browser');
        return;
    }

    try {
        const keyRes = await notificationsApi.getVapidPublicKey();
        if (!keyRes || !keyRes.data || !keyRes.data.enabled || !keyRes.data.publicKey) {
            return;
        }

        const vapidPublicKey = keyRes.data.publicKey;
        const registration = await navigator.serviceWorker.register('/sw.js');

        let subscription = await registration.pushManager.getSubscription();
        if (!subscription && Notification.permission === 'granted') {
            const convertedKey = urlBase64ToUint8Array(vapidPublicKey);
            subscription = await registration.pushManager.subscribe({
                userVisibleOnly: true,
                applicationServerKey: convertedKey
            });
            await savePushSubscription(subscription);
        }
    } catch (err) {
        console.warn('[Push] Error initializing push notifications:', err);
    }
}

function urlBase64ToUint8Array(base64String) {
    const padding = '='.repeat((4 - base64String.length % 4) % 4);
    const base64 = (base64String + padding).replace(/\-/g, '+').replace(/_/g, '/');
    const rawData = window.atob(base64);
    const outputArray = new Uint8Array(rawData.length);
    for (let i = 0; i < rawData.length; ++i) {
        outputArray[i] = rawData.charCodeAt(i);
    }
    return outputArray;
}

async function savePushSubscription(sub) {
    if (!sub) return;
    const subJson = sub.toJSON();
    await notificationsApi.subscribePush({
        endpoint: sub.endpoint,
        p256dhKey: subJson.keys ? subJson.keys.p256dh : '',
        authKey: subJson.keys ? subJson.keys.auth : '',
        userAgent: navigator.userAgent,
        deviceType: 'DESKTOP'
    });
}

window.addEventListener('beforeunload', () => {
    if (realtimeEventSource) {
        realtimeEventSource.close();
        realtimeEventSource = null;
    }
    stopFallbackPolling();
});

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNotificationsPage);
} else {
    initNotificationsPage();
}
