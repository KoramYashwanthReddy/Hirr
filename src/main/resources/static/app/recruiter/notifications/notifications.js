import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { notificationsApi } from './notifications.api.js';

let notifList = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadNotifications();
    setupEventListeners();
});

async function loadNotifications() {
    notifList = await notificationsApi.getNotifications();
    renderNotifications();
}

function renderNotifications() {
    const container = document.getElementById('notif-list-container');
    if (!container) return;

    if (!notifList.length) {
        container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">No notifications.</div>`;
        return;
    }

    container.innerHTML = notifList.map(n => `
        <a href="${n.link}" class="rc-notif-item ${n.unread ? 'unread' : ''}">
            <div>
                <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0;">${n.title}</h4>
                <p style="font-size:0.85rem; color:#475569; margin-top:2px;">${n.desc}</p>
            </div>
            <div style="font-size:0.75rem; color:#94A3B8;">${n.time}</div>
        </a>
    `).join('');
}

function setupEventListeners() {
    document.getElementById('btn-mark-all-read')?.addEventListener('click', async () => {
        await notificationsApi.markAllRead();
        notifList.forEach(n => n.unread = false);
        renderNotifications();
    });
}
