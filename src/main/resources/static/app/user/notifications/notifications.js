import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { notificationsApi } from './notifications.api.js';

async function initNotificationsPage() {
    initSidebar();
    initTopbar();

    const container = document.getElementById('notif-list-container');
    try {
        const res = await notificationsApi.getNotifications();
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            container.innerHTML = res.data.content.map(n => `
                <div class="usr-notif-item">
                    <div class="usr-notif-icon">🔔</div>
                    <div>
                        <div style="font-size:0.9rem; font-weight:600; color:#0F172A;">${n.title || 'System Notification'}</div>
                        <div style="font-size:0.82rem; color:#475569; margin-top:2px;">${n.message || n.content || 'Your application status was updated.'}</div>
                        <div style="font-size:0.75rem; color:#94A3B8; margin-top:4px;">${n.createdAt ? new Date(n.createdAt).toLocaleString() : 'Recent'}</div>
                    </div>
                </div>
            `).join('');
        } else {
            container.innerHTML = `
                <div style="padding:40px; text-align:center; color:#64748B;">
                    <p style="margin:0;">No notifications at this time.</p>
                </div>
            `;
        }
    } catch (e) {
        container.innerHTML = `<div style="padding:40px; text-align:center; color:#DC2626;">Failed to load notifications.</div>`;
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNotificationsPage);
} else {
    initNotificationsPage();
}
