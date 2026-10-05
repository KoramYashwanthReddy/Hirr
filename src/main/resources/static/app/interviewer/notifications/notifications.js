import { notificationsApi } from './notifications.api.js';

let activeCategory = 'all';

export async function initNotifications() {
    setupCategoryTabs();
    setupActions();
    await loadNotifications();
}

function setupCategoryTabs() {
    const tabs = document.querySelectorAll('.iv-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            activeCategory = tab.getAttribute('data-tab');
            loadNotifications();
        });
    });
}

function setupActions() {
    const markAllBtn = document.getElementById('btn-mark-all-read');
    if (markAllBtn) {
        markAllBtn.onclick = async () => {
            await notificationsApi.markAllAsRead();
            await loadNotifications();
        };
    }
}

async function loadNotifications() {
    const container = document.getElementById('notifications-list-container');
    if (!container) return;

    try {
        const res = await notificationsApi.getNotifications(activeCategory);
        if (res && res.success && res.data) {
            renderList(res.data);
        }
    } catch (e) {
        container.innerHTML = '<p style="padding:24px; text-align:center; color:#EF4444;">Failed to load notifications.</p>';
    }
}

function renderList(list) {
    const container = document.getElementById('notifications-list-container');
    if (!container) return;

    if (!list || list.length === 0) {
        container.innerHTML = '<p style="padding:32px; text-align:center; color:#64748B;">No notifications in this category.</p>';
        return;
    }

    container.innerHTML = list.map(item => `
        <a href="${item.link}" class="iv-notification-item ${!item.read ? 'unread' : ''}" onclick="window.markNotifRead(${item.id})">
            <div class="iv-notif-left">
                <div class="iv-notif-icon-box">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                </div>
                <div>
                    <h4 class="iv-notif-title">${item.title}</h4>
                    <p class="iv-notif-body">${item.body}</p>
                    <span class="iv-notif-time">${item.time}</span>
                </div>
            </div>
            ${!item.read ? '<span class="unread-dot"></span>' : ''}
        </a>
    `).join('');

    window.markNotifRead = (id) => {
        notificationsApi.markAsRead(id);
    };
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNotifications);
} else {
    initNotifications();
}
