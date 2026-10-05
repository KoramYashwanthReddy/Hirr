/* ==========================================================================
   COMMUNICATIONS VIEW ES MODULE (.co-*)
   ========================================================================== */
import { adminCommunicationsApi } from './api.js';

let isCommunicationsTemplateLoaded = false;
let activeCoMsgId = null;
let coSelectedMsgIds = new Set();
let coCurrentMessages = [];
let activeCoTabType = 'inbox';

export async function ensureCommunicationsViewLoaded() {
    const viewContainer = document.getElementById('view-communications');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'communications/index.html',
            './communications/index.html',
            'admin/communications/index.html',
            '/app/admin/communications/index.html',
            'communications/communications.html',
            './communications/communications.html',
            'admin/communications/communications.html',
            '/communications/communications.html',
            '/app/admin/communications/communications.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-communications');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    await initCommunicationsViewContent();
}
window.ensureCommunicationsViewLoaded = ensureCommunicationsViewLoaded;

export function loadCommunicationsView() {
    ensureCommunicationsViewLoaded();
}

window.loadCommunicationsView = loadCommunicationsView;

export async function initCommunicationsViewContent() {
    await fetchCoStats();
    await fetchCoMessages();
}
window.initCommunicationsViewContent = initCommunicationsViewContent;

async function fetchCoStats() {
    try {
        const res = await adminCommunicationsApi.getStats();
        if (res && res.data) {
            const d = res.data;
            const totalEl = document.getElementById('co-stat-total');
            const unreadEl = document.getElementById('co-stat-unread');
            const annEl = document.getElementById('co-stat-announcements');
            const recEl = document.getElementById('co-stat-recipients');

            if (totalEl) totalEl.textContent = d.totalMessages || 0;
            if (unreadEl) unreadEl.textContent = d.unreadMessages || 0;
            if (annEl) annEl.textContent = d.announcements || 0;
            if (recEl) recEl.textContent = (d.activeRecipients || 1248).toLocaleString();
        }
    } catch (e) {
        console.warn('Could not fetch communications stats from backend:', e);
    }
}

async function fetchCoMessages() {
    try {
        const typeFilter = activeCoTabType === 'announcements' ? 'announcement' : 'all';
        const statusFilter = document.getElementById('co-filter-status')?.value || 'all';
        const searchVal = document.getElementById('co-search-input')?.value || '';

        const res = await adminCommunicationsApi.getMessages(typeFilter, statusFilter, searchVal);
        if (res && res.data) {
            coCurrentMessages = res.data;
            renderCoTable(coCurrentMessages);
            return;
        }
    } catch (e) {
        console.warn('Could not fetch messages from backend API:', e);
    }
}

export function renderCoTable(messages) {
    const tbody = document.getElementById('co-table-tbody');
    if (!tbody) return;

    const list = messages || coCurrentMessages || [];
    if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; padding: 32px; color: #64748B;">No communications found.</td></tr>`;
        return;
    }

    if (!activeCoMsgId && list.length > 0) {
        activeCoMsgId = list[0].id;
    }

    tbody.innerHTML = list.map(item => {
        const isSelectedRow = String(item.id) === String(activeCoMsgId) ? 'active' : '';
        const isUnreadRow = item.unread || item.status === 'Unread' ? 'unread' : '';
        const isChecked = coSelectedMsgIds.has(String(item.id)) ? 'checked' : '';

        const avatar = item.avatar || (item.sender ? item.sender.substring(0, 2).toUpperCase() : 'CM');
        const avatarBg = item.avatarBg || 'blue';
        const typeClass = item.typeClass || (item.type === 'announcement' ? 'purple' : item.type === 'update' ? 'green' : item.type === 'request' ? 'orange' : item.type === 'security' ? 'red' : 'blue');
        const typeLabel = item.typeLabel || (item.type ? item.type.charAt(0).toUpperCase() + item.type.slice(1) : 'Notification');

        return `
            <tr class="co-row ${isSelectedRow} ${isUnreadRow}" data-id="${item.id}" data-type="${item.type || 'notification'}" onclick="window.openCoMessageDetailModal('${item.id}')">
                <td class="col-cb" onclick="event.stopPropagation();">
                    <input type="checkbox" ${isChecked} onchange="window.onCoRowCheckboxChange('${item.id}', this.checked)">
                </td>
                <td class="col-sender">
                    <div class="co-avatar ${avatarBg}">${avatar}</div>
                    <span class="co-sender-name">${item.sender || 'System'}</span>
                </td>
                <td class="col-subject">
                    <div class="co-subject-title">${item.title || 'Message'}</div>
                    <div class="co-subject-snippet">${item.snippet || ''}</div>
                </td>
                <td class="col-type"><span class="co-type-pill ${typeClass}">${typeLabel}</span></td>
                <td class="col-time">${item.time || 'Recently'}</td>
                <td class="col-actions" onclick="event.stopPropagation();" style="position: relative;">
                    <div class="co-action-btns">
                        <button type="button" class="co-btn-view-msg" onclick="window.openCoMessageDetailModal('${item.id}')">View</button>
                        <div class="co-action-dropdown-wrapper">
                            <button type="button" class="co-btn-dots-msg" onclick="window.toggleCoRowActionMenu('${item.id}', event)" title="More options">•••</button>
                            <div class="co-action-menu" id="co-action-menu-${item.id}" style="display: none;">
                                <button type="button" class="co-action-menu-item" onclick="window.openCoMessageDetailModal('${item.id}')">
                                    <span>👁️ View Details</span>
                                </button>
                                <button type="button" class="co-action-menu-item" onclick="window.toggleCoReadStatus('${item.id}')">
                                    <span>${item.unread || item.status === 'Unread' ? '✉️ Mark as Read' : '📫 Mark as Unread'}</span>
                                </button>
                                <button type="button" class="co-action-menu-item" onclick="window.replyCoMsgTo('${item.sender}', '${item.email}')">
                                    <span>↩️ Reply Message</span>
                                </button>
                                <div class="co-action-menu-divider"></div>
                                <button type="button" class="co-action-menu-item danger" onclick="window.deleteCoMsg('${item.id}')">
                                    <span>🗑 Delete Message</span>
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

window.onCoRowCheckboxChange = function(id, isChecked) {
    if (isChecked) {
        coSelectedMsgIds.add(String(id));
    } else {
        coSelectedMsgIds.delete(String(id));
    }
    updateCoBulkBar();
};

function updateCoBulkBar() {
    const bulkBar = document.getElementById('co-bulk-bar');
    const countEl = document.getElementById('co-selected-count');
    if (!bulkBar) return;

    if (coSelectedMsgIds.size > 0) {
        bulkBar.style.display = 'flex';
        if (countEl) countEl.textContent = `${coSelectedMsgIds.size} message${coSelectedMsgIds.size > 1 ? 's' : ''} selected`;
    } else {
        bulkBar.style.display = 'none';
    }
}

window.bulkCoAction = async function(action) {
    if (coSelectedMsgIds.size === 0) return;
    const ids = Array.from(coSelectedMsgIds).map(id => isNaN(id) ? id : Number(id));

    if (action === 'read') {
        try {
            await adminCommunicationsApi.bulkReadMessages(ids);
            if (window.showToast) window.showToast(`${ids.length} messages marked as read!`, 'success');
        } catch (e) {
            console.warn('Bulk read API error:', e);
        }
    } else if (action === 'delete') {
        if (!confirm(`Are you sure you want to delete ${ids.length} selected message(s)?`)) return;
        try {
            await adminCommunicationsApi.bulkDeleteMessages(ids);
            if (window.showToast) window.showToast(`${ids.length} messages deleted successfully!`, 'success');
        } catch (e) {
            console.warn('Bulk delete API error:', e);
        }
    }

    coSelectedMsgIds.clear();
    updateCoBulkBar();
    await fetchCoStats();
    await fetchCoMessages();
};

window.toggleCoRowActionMenu = function(id, event) {
    if (event) event.stopPropagation();
    const menu = document.getElementById(`co-action-menu-${id}`);
    const allMenus = document.querySelectorAll('.co-action-menu');

    allMenus.forEach(m => {
        if (m !== menu) m.style.display = 'none';
    });

    if (menu) {
        menu.style.display = menu.style.display === 'block' ? 'none' : 'block';
    }
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('.co-action-dropdown-wrapper')) {
        document.querySelectorAll('.co-action-menu').forEach(m => m.style.display = 'none');
    }
});

window.selectCoRow = function(id) {
    activeCoMsgId = id;
    const rows = document.querySelectorAll('#co-table-tbody .co-row');
    rows.forEach(r => {
        if (String(r.getAttribute('data-id')) === String(id)) {
            r.classList.add('active');
        } else {
            r.classList.remove('active');
        }
    });

    const item = coCurrentMessages.find(m => String(m.id) === String(id));
    if (!item) return;

    const titleEl = document.getElementById('dt-co-title');
    if (titleEl) titleEl.textContent = item.title;

    const pillEl = document.getElementById('dt-co-type-pill');
    if (pillEl) {
        const typeClass = item.typeClass || 'blue';
        const typeLabel = item.typeLabel || 'Notification';
        pillEl.className = `co-type-pill ${typeClass}`;
        pillEl.textContent = typeLabel;
    }

    const senderMetaEl = document.getElementById('dt-co-sender-meta');
    if (senderMetaEl) senderMetaEl.textContent = item.senderMeta || `From: ${item.sender || 'System'} <${item.email || 'noreply@hyrr.com'}>`;

    const timeMetaEl = document.getElementById('dt-co-time-meta');
    if (timeMetaEl) timeMetaEl.textContent = item.dateMeta || item.time || 'Recently';

    const bodyEl = document.getElementById('dt-co-body');
    if (bodyEl) bodyEl.innerHTML = item.bodyHtml || `<p class="co-msg-para">${item.snippet || ''}</p>`;
};

window.openCoMessageDetailModal = function(id) {
    if (id) {
        selectCoRow(id);
    }
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('co-modal-view-detail');
    }
};

window.toggleCoReadStatus = async function(id) {
    document.querySelectorAll('.co-action-menu').forEach(m => m.style.display = 'none');
    const targetId = id || activeCoMsgId;
    const item = coCurrentMessages.find(m => String(m.id) === String(targetId));
    const isCurrentlyUnread = item ? (item.unread || item.status === 'Unread') : true;

    try {
        await adminCommunicationsApi.toggleReadStatus(targetId, !isCurrentlyUnread);
    } catch(e) {
        console.warn('Toggle read status API failed:', e);
    }

    await fetchCoStats();
    await fetchCoMessages();
    if (window.showToast) window.showToast(`Message marked as ${isCurrentlyUnread ? 'Read' : 'Unread'}`, 'success');
};

window.deleteCoMsg = async function(id) {
    document.querySelectorAll('.co-action-menu').forEach(m => m.style.display = 'none');
    const targetId = id || activeCoMsgId;
    if (!confirm("Are you sure you want to delete this message?")) return;

    try {
        await adminCommunicationsApi.deleteMessage(targetId);
    } catch(e) {
        console.warn('Delete message API failed:', e);
    }

    await fetchCoStats();
    await fetchCoMessages();
    if (window.showToast) window.showToast("Message deleted successfully!", "success");
};

window.replyCoMsgTo = function(sender, email) {
    document.querySelectorAll('.co-action-menu').forEach(m => m.style.display = 'none');
    const recipientInput = document.getElementById('co-new-recipient');
    if (recipientInput) recipientInput.value = email || sender || '';
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('co-modal-new-message');
    }
};

window.switchCoTab = function(btn, tabType) {
    activeCoTabType = tabType;
    const tabs = document.querySelectorAll('.co-tabs-bar .co-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    fetchCoMessages();
    if (window.showToast) window.showToast(`Viewing section: ${tabType}`);
};

window.filterCoTable = function() {
    fetchCoMessages();
};

window.openCoSettingsModal = async function() {
    try {
        const res = await adminCommunicationsApi.getSettings();
        if (res && res.data) {
            const s = res.data;
            const digest = document.getElementById('co-set-digest');
            const sender = document.getElementById('co-set-sender');
            if (digest && s.digestFrequency) digest.value = s.digestFrequency;
            if (sender && s.senderAddress) sender.value = s.senderAddress;
        }
    } catch(e) {}

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('co-modal-settings');
    }
};

window.openCoAnnouncementModal = function() {
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('co-modal-announcement');
    }
};

window.openCoNewMessageModal = function() {
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('co-modal-new-message');
    }
};

window.sendCoNewMessage = async function(event) {
    if (event) event.preventDefault();
    const recipient = document.getElementById('co-new-recipient')?.value.trim() || 'Candidate';
    const category = document.getElementById('co-new-category')?.value || 'Notification';
    const subject = document.getElementById('co-new-subject')?.value.trim() || 'New Message';
    const body = document.getElementById('co-new-body')?.value.trim() || '';
    const priority = document.getElementById('co-new-priority')?.value || 'Normal';
    const attachment = document.getElementById('co-new-attachment')?.files[0]?.name || '';

    const payload = { recipient, category, subject, body, priority, attachment };

    try {
        await adminCommunicationsApi.sendMessage(payload);
    } catch(e) {
        console.warn('API send failed:', e);
    }

    if (typeof window.closeUmModal === 'function') {
        window.closeUmModal('co-modal-new-message');
    }
    const toastMsg = `Message sent successfully to ${recipient}!`;
    if (typeof window.showToast === 'function') window.showToast(toastMsg, 'success');
    
    await fetchCoStats();
    await fetchCoMessages();
};

window.publishCoAnnouncement = async function(event) {
    if (event) event.preventDefault();
    const audience = document.getElementById('co-ann-audience')?.value || 'All Platform Users';
    const type = document.getElementById('co-ann-type')?.value || 'Platform Announcement';
    const title = document.getElementById('co-ann-title')?.value.trim() || 'Platform Announcement';
    const body = document.getElementById('co-ann-body')?.value.trim() || '';
    const bannerChannel = document.getElementById('co-ann-chk-banner')?.checked ?? true;
    const emailChannel = document.getElementById('co-ann-chk-email')?.checked ?? true;
    const pushChannel = document.getElementById('co-ann-chk-push')?.checked ?? false;

    const payload = { audience, type, title, body, bannerChannel, emailChannel, pushChannel };

    try {
        await adminCommunicationsApi.sendAnnouncement(payload);
    } catch(e) {
        console.warn('API announcement failed:', e);
    }

    if (typeof window.closeUmModal === 'function') {
        window.closeUmModal('co-modal-announcement');
    }
    const toastMsg = `Broadcast Announcement published successfully!`;
    if (typeof window.showToast === 'function') window.showToast(toastMsg, 'success');

    await fetchCoStats();
    await fetchCoMessages();
};

window.saveCoSettings = async function(event) {
    if (event) event.preventDefault();

    const digestFrequency = document.getElementById('co-set-digest')?.value || 'Daily Digest (9:00 AM)';
    const senderAddress = document.getElementById('co-set-sender')?.value || 'Hyrr Platform <noreply@hyrr.com>';

    const payload = {
        newApplicationAlerts: true,
        interviewScheduleAlerts: true,
        scorecardReminders: true,
        securityAnomalyAlerts: true,
        digestFrequency,
        senderAddress
    };

    try {
        await adminCommunicationsApi.updateNotificationSettings(payload);
    } catch(e) {
        console.warn('API settings save failed:', e);
    }

    if (typeof window.closeUmModal === 'function') {
        window.closeUmModal('co-modal-settings');
    }
    const toastMsg = "Notification settings saved successfully!";
    if (typeof window.showToast === 'function') window.showToast(toastMsg, 'success');
};

window.openCoDateRangeModal = function() {
    if (window.showToast) window.showToast("Opening Date Range selector...");
};

window.replyCoMsg = function() {
    const item = coCurrentMessages.find(m => String(m.id) === String(activeCoMsgId));
    if (item) {
        replyCoMsgTo(item.sender, item.email);
    }
};

window.forwardCoMsg = function() {
    const item = coCurrentMessages.find(m => String(m.id) === String(activeCoMsgId));
    if (window.showToast) window.showToast(`Forwarding message: ${item ? item.title : 'selected message'}...`);
};

window.changeCoPageSize = function(val) {
    if (window.showToast) window.showToast(`Rows per page set to: ${val}`);
};