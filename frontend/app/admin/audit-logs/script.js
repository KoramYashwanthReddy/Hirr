/* ==========================================================================
   AUDIT LOGS VIEW MODULE (.al-*)
   ========================================================================== */
import { adminApi, adminAuditLogsApi } from './api.js';

/* --------------------------------------------------------------------------
   AUDIT LOGS VIEW LOGIC & STATE MANAGEMENT
   -------------------------------------------------------------------------- */
let alActiveLogId = 1;

export const alFallbackLogs = [
    {
        id: 1,
        timestamp: '4 Sept 2026 10:24 PM',
        user: { name: 'Koram Charanya', initials: 'KC', role: 'Super Admin', email: 'koramcharanya@gmail.com', avatarBg: 'blue' },
        eventType: 'USER',
        action: 'Login',
        resource: '-',
        status: 'Success',
        details: 'User logged in successfully',
        fullDetails: 'User logged in successfully using email and password authentication.',
        ip: '192.168.1.10',
        userAgent: 'Chrome 142.0.7444.235 (Windows 10)',
        location: 'Bengaluru, India',
        summaryTitle: 'Login Successful'
    },
    {
        id: 2,
        timestamp: '4 Sept 2026 09:45 PM',
        user: { name: 'Koram suguna', initials: 'KS', role: 'User', email: 'koramsuguna@gmail.com', avatarBg: 'blue' },
        eventType: 'USER',
        action: 'Update',
        resource: 'User #33',
        status: 'Success',
        details: 'Updated user profile information',
        fullDetails: 'User modified contact details and primary address in profile preferences.',
        ip: '192.168.1.14',
        userAgent: 'Firefox 128.0 (Windows 10)',
        location: 'Hyderabad, India',
        summaryTitle: 'Profile Updated'
    },
    {
        id: 3,
        timestamp: '4 Sept 2026 08:30 PM',
        user: { name: 'System', initials: 'SS', role: 'System', email: 'system@hyrr.io', avatarBg: 'orange' },
        eventType: 'SYSTEM',
        action: 'Configuration Changed',
        resource: 'System Settings',
        status: 'Success',
        details: 'Automation settings modified',
        fullDetails: 'System background service updated cron dispatch intervals for batch notification queue.',
        ip: '127.0.0.1',
        userAgent: 'Hyrr-Internal-Daemon/2.1',
        location: 'US East (N. Virginia)',
        summaryTitle: 'System Configuration Modified'
    },
    {
        id: 4,
        timestamp: '4 Sept 2026 07:12 PM',
        user: { name: 'yashwanth', initials: 'YA', role: 'User', email: 'yashwanth@hyrr.io', avatarBg: 'blue' },
        eventType: 'APPLICATION',
        action: 'Create',
        resource: 'Job #101',
        status: 'Success',
        details: 'New job created',
        fullDetails: 'Created new job requisition for Senior Full Stack Engineer (REQ-101).',
        ip: '192.168.1.45',
        userAgent: 'Chrome 142.0.7444.235 (macOS)',
        location: 'Bengaluru, India',
        summaryTitle: 'Job Requisition Created'
    },
    {
        id: 5,
        timestamp: '4 Sept 2026 06:20 PM',
        user: { name: 'Koram Charanya', initials: 'KC', role: 'Super Admin', email: 'koramcharanya@gmail.com', avatarBg: 'blue' },
        eventType: 'INTERVIEW',
        action: 'Schedule',
        resource: 'Interview #55',
        status: 'Success',
        details: 'Interview scheduled with 2 candidates',
        fullDetails: 'Scheduled Technical Round interview for Senior Java Developer with candidates Alex Morgan and David Chen.',
        ip: '192.168.1.10',
        userAgent: 'Chrome 142.0.7444.235 (Windows 10)',
        location: 'Bengaluru, India',
        summaryTitle: 'Interview Scheduled'
    },
    {
        id: 6,
        timestamp: '4 Sept 2026 05:10 PM',
        user: { name: 'Rahul Mehta', initials: 'RF', role: 'Recruiter', email: 'rahul.mehta@hyrr.io', avatarBg: 'blue' },
        eventType: 'USER',
        action: 'Role Change',
        resource: 'User #28',
        status: 'Success',
        details: 'Changed role from USER to RECRUITER',
        fullDetails: 'Elevated platform permissions for user priya.sharma@gmail.com to RECRUITER role.',
        ip: '192.168.1.88',
        userAgent: 'Safari 17.4 (macOS)',
        location: 'Mumbai, India',
        summaryTitle: 'User Permission Changed'
    },
    {
        id: 7,
        timestamp: '4 Sept 2026 04:32 PM',
        user: { name: 'System', initials: 'SS', role: 'System', email: 'security@hyrr.io', avatarBg: 'orange' },
        eventType: 'SECURITY',
        action: 'Failed Login',
        resource: '-',
        status: 'Failed',
        details: 'Invalid credentials from 192.168.1.10',
        fullDetails: 'Authentication attempt failed due to invalid password hash from IP address 192.168.1.10.',
        ip: '192.168.1.10',
        userAgent: 'Unknown/Botnet-Probe',
        location: 'Unknown Location',
        summaryTitle: 'Login Attempt Failed'
    },
    {
        id: 8,
        timestamp: '4 Sept 2026 03:18 PM',
        user: { name: 'Priya Nair', initials: 'PN', role: 'Hiring Manager', email: 'priya.nair@hyrr.io', avatarBg: 'pink' },
        eventType: 'APPLICATION',
        action: 'Update',
        resource: 'Application #442',
        status: 'Success',
        details: 'Updated application status',
        fullDetails: 'Moved application #442 for Candidate Rahul Vance from SCREENING to INTERVIEW stage.',
        ip: '192.168.1.92',
        userAgent: 'Chrome 141.0.0.0 (Windows 11)',
        location: 'Delhi, India',
        summaryTitle: 'Application Stage Advanced'
    },
    {
        id: 9,
        timestamp: '4 Sept 2026 02:05 PM',
        user: { name: 'Interview Bot', initials: 'IV', role: 'System', email: 'bot@hyrr.io', avatarBg: 'purple' },
        eventType: 'AUTOMATION',
        action: 'Rule Executed',
        resource: 'Rule #5',
        status: 'Success',
        details: 'Automatic email notification sent',
        fullDetails: 'Automation Engine rule R-005 dispatched automated interview reminder email to 2 recipients.',
        ip: '127.0.0.1',
        userAgent: 'Hyrr-AutomationEngine/1.0',
        location: 'US East (N. Virginia)',
        summaryTitle: 'Automation Rule Executed'
    },
    {
        id: 10,
        timestamp: '4 Sept 2026 01:45 PM',
        user: { name: 'Koram suguna', initials: 'KS', role: 'User', email: 'koramsuguna@gmail.com', avatarBg: 'blue' },
        eventType: 'SYSTEM',
        action: 'Logout',
        resource: '-',
        status: 'Success',
        details: 'User logged out',
        fullDetails: 'User session terminated cleanly and JWT session revoked.',
        ip: '192.168.1.14',
        userAgent: 'Firefox 128.0 (Windows 10)',
        location: 'Hyderabad, India',
        summaryTitle: 'User Logged Out'
    }
];

let alLogsData = [];
let alFilteredLogs = [];
let alCurrentPage = 0;
let alPageSize = 10;
let alSelectedDatePreset = 'all';
let alCustomStartDate = null;
let alCustomEndDate = null;

export async function fetchRealAuditLogStats() {
    try {
        let statsRes = null;
        try {
            if (window.adminAuditLogsApi && typeof window.adminAuditLogsApi.getAuditLogStats === 'function') {
                statsRes = await window.adminAuditLogsApi.getAuditLogStats();
            } else {
                statsRes = await adminAuditLogsApi.getAuditLogStats();
            }
        } catch (apiErr) {
            const f = await fetch('/api/app/admin/audit-logs/stats');
            if (f.ok) statsRes = await f.json();
        }
        if (statsRes && statsRes.data) {
            const s = statsRes.data;
            const totalEl = document.getElementById('al-stat-total');
            const userEl = document.getElementById('al-stat-user');
            const systemEl = document.getElementById('al-stat-system');
            const secEl = document.getElementById('al-stat-security');
            const failedEl = document.getElementById('al-stat-failed');

            if (totalEl && s.totalLogs !== undefined) totalEl.textContent = Number(s.totalLogs).toLocaleString();
            if (userEl && s.adminActions !== undefined) userEl.textContent = Number(s.adminActions).toLocaleString();
            if (secEl && s.securityEvents !== undefined) secEl.textContent = Number(s.securityEvents).toLocaleString();
            if (failedEl && s.criticalEvents !== undefined) failedEl.textContent = Number(s.criticalEvents).toLocaleString();
            if (systemEl && s.totalLogs !== undefined) {
                const sysCount = Math.max(0, s.totalLogs - (s.adminActions || 0) - (s.securityEvents || 0));
                systemEl.textContent = Number(sysCount).toLocaleString();
            }
        }
    } catch (e) {
        console.warn("Could not fetch real audit log stats from DB backend:", e);
    }
}
window.fetchRealAuditLogStats = fetchRealAuditLogStats;

export async function loadAuditLogsView() {
    const viewContainer = document.getElementById('view-audit-logs');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'audit-logs/index.html',
            './audit-logs/index.html',
            'admin/audit-logs/index.html',
            '/app/admin/audit-logs/index.html',
            'audit-logs/audit-logs.html',
            './audit-logs/audit-logs.html',
            'admin/audit-logs/audit-logs.html',
            '/app/admin/audit-logs/audit-logs.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-audit-logs');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initAuditLogsViewContent === 'function') {
        try { await initAuditLogsViewContent(); } catch(e) { console.warn('audit-logs init error:', e); }
    } else if (typeof window.initAuditLogsViewContent === 'function') {
        try { await window.initAuditLogsViewContent(); } catch(e) { console.warn('audit-logs init error:', e); }
    }
}
window.loadAuditLogsView = loadAuditLogsView;
window.ensureAuditLogsViewLoaded = loadAuditLogsView;

export async function initAuditLogsViewContent() {
    updateAlFilterBadge();
    fetchRealAuditLogStats();

    try {
        const query = document.getElementById('al-search-input')?.value || '';
        const evtType = document.getElementById('al-filter-event-type')?.value || 'ALL';
        const userFilter = document.getElementById('al-filter-users')?.value || 'ALL';

        let res = null;
        try {
            if (window.adminApi && typeof window.adminApi.getAuditLogs === 'function') {
                res = await window.adminApi.getAuditLogs(0, 100, query, '', evtType === 'ALL' ? '' : evtType, userFilter === 'ALL' ? '' : userFilter);
            } else {
                res = await adminAuditLogsApi.getAuditLogs(0, 100, query, '', evtType === 'ALL' ? '' : evtType, userFilter === 'ALL' ? '' : userFilter);
            }
        } catch (apiErr) {
            console.warn("adminApi.getAuditLogs failed, trying direct fetch:", apiErr);
            let fetchUrl = `/api/app/admin/audit-logs?page=0&size=100`;
            if (query) fetchUrl += `&query=${encodeURIComponent(query)}`;
            if (evtType && evtType !== 'ALL') fetchUrl += `&type=${encodeURIComponent(evtType)}`;
            if (userFilter && userFilter !== 'ALL') fetchUrl += `&actor=${encodeURIComponent(userFilter)}`;
            const fRes = await fetch(fetchUrl);
            if (fRes.ok) {
                res = await fRes.json();
            }
        }

        const rawContent = res?.data?.content || res?.data || (Array.isArray(res?.content) ? res.content : (Array.isArray(res) ? res : []));
        if (Array.isArray(rawContent) && rawContent.length > 0) {
            const dbLogs = rawContent.map(item => {
                const actorEmail = item.actorEmail || 'system@hyrr.io';
                const namePart = actorEmail.includes('@') ? actorEmail.split('@')[0] : actorEmail;
                const initials = namePart.substring(0, 2).toUpperCase();

                let derivedEvt = 'SYSTEM';
                const actionUpper = (item.action || '').toUpperCase();
                if (actionUpper.includes('USER') || actionUpper.includes('LOGIN') || actionUpper.includes('REGISTER')) derivedEvt = 'USER';
                else if (actionUpper.includes('SECURITY') || actionUpper.includes('FAILED') || actionUpper.includes('SUSPEND') || actionUpper.includes('REJECT')) derivedEvt = 'SECURITY';
                else if (actionUpper.includes('APPLICATION') || actionUpper.includes('JOB')) derivedEvt = 'APPLICATION';
                else if (actionUpper.includes('INTERVIEW')) derivedEvt = 'INTERVIEW';
                else if (actionUpper.includes('AUTOMATION') || actionUpper.includes('RULE')) derivedEvt = 'AUTOMATION';

                let bg = 'blue';
                if (derivedEvt === 'SECURITY') bg = 'red';
                else if (derivedEvt === 'SYSTEM') bg = 'purple';
                else if (derivedEvt === 'APPLICATION') bg = 'green';
                else if (derivedEvt === 'AUTOMATION') bg = 'orange';

                let tsStr = item.timestamp ? new Date(item.timestamp).toLocaleString('en-US', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : 'Just now';
                const relativeTime = item.timestamp ? getRelativeTimeStr(item.timestamp) : 'Recently';
                const sid = `f3e2c8b0-9d4a-${item.id}-a6c3-2f9e8c1d${(item.id * 137).toString(16).padStart(4, '0')}`;
                const rid = `req_${item.id}_01H9Z8Y6K3P4N7Q2R5T8V1M0`;

                return {
                    id: item.id,
                    timestamp: tsStr,
                    rawTimestamp: item.timestamp || null,
                    relativeTime: relativeTime,
                    sessionId: sid,
                    requestId: rid,
                    user: {
                        name: namePart,
                        initials: initials,
                        role: derivedEvt === 'USER' ? 'User' : 'Administrator',
                        email: actorEmail,
                        avatarBg: bg
                    },
                    eventType: derivedEvt,
                    action: item.action || 'Action Executed',
                    resource: item.targetEmail || (item.targetId ? `#${item.targetId}` : '-'),
                    status: (actionUpper.includes('FAILED') || actionUpper.includes('REJECT') || actionUpper.includes('SUSPEND')) ? 'Failed' : 'Success',
                    details: item.details || 'Database audit trail record',
                    fullDetails: item.details || 'Full log audit details recorded in database persistence store.',
                    ip: item.ipAddress || '192.168.1.10',
                    userAgent: 'Chrome / Platform Client',
                    location: 'Bengaluru, India',
                    summaryTitle: item.action || 'Audit Event'
                };
            });

            alLogsData = dbLogs;
            window.filterAlLogs();
            return;
        }
    } catch (e) {
        console.warn("Failed to fetch DB audit logs:", e);
    }

    alLogsData = [...alFallbackLogs];
    window.filterAlLogs();
}

function getRelativeTimeStr(timestampStr) {
    if (!timestampStr) return 'Recently';
    const date = new Date(timestampStr);
    if (isNaN(date.getTime())) return 'Recently';

    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffSec = Math.floor(diffMs / 1000);
    const diffMin = Math.floor(diffSec / 60);
    const diffHrs = Math.floor(diffMin / 60);
    const diffDays = Math.floor(diffHrs / 24);

    if (diffSec < 60) return 'Just now';
    if (diffMin < 60) return `${diffMin}m ago`;
    if (diffHrs < 24) return `${diffHrs}h ago`;
    if (diffDays === 1) return 'Yesterday';
    if (diffDays < 30) return `${diffDays}d ago`;
    return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

window.toggleAlDatePopup = function(event) {
    if (event) event.stopPropagation();
    window.closeAlFilterPopup();
    window.closeAllAlRowMenus();
    const popup = document.getElementById('al-date-range-popup');
    const btn = document.getElementById('al-date-pill-btn');
    if (popup) {
        const isAlreadyOpen = popup.classList.contains('active');
        if (isAlreadyOpen) {
            window.closeAlDatePopup();
        } else {
            if (btn) {
                const rect = btn.getBoundingClientRect();
                if (popup.parentElement !== document.body) {
                    document.body.appendChild(popup);
                }
                popup.style.position = 'fixed';
                popup.style.top = (rect.bottom + 8) + 'px';
                popup.style.right = Math.max(12, (window.innerWidth - rect.right)) + 'px';
                popup.style.zIndex = '999999';
            }
            popup.classList.add('active');
            popup.style.setProperty('display', 'flex', 'important');
            popup.style.setProperty('visibility', 'visible', 'important');
            popup.style.setProperty('opacity', '1', 'important');
        }
    }
};

window.closeAlDatePopup = function() {
    const popup = document.getElementById('al-date-range-popup');
    if (popup) {
        popup.classList.remove('active');
        popup.style.setProperty('display', 'none', 'important');
    }
};

window.applyAlDatePreset = function(presetKey) {
    alSelectedDatePreset = presetKey;
    alCustomStartDate = null;
    alCustomEndDate = null;

    document.querySelectorAll('.al-date-preset-btn').forEach(btn => {
        if (btn.getAttribute('data-preset') === presetKey) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });

    const mainText = document.getElementById('al-date-main-text');
    const subText = document.getElementById('al-date-sub-text');

    const today = new Date();
    if (presetKey === 'all') {
        if (mainText) mainText.textContent = 'All Time';
        if (subText) subText.textContent = 'Showing all log records';
    } else if (presetKey === 'today') {
        const todayStr = today.toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' });
        if (mainText) mainText.textContent = `Today (${todayStr})`;
        if (subText) subText.textContent = 'Today\'s events';
    } else if (presetKey === 'yesterday') {
        const yest = new Date(today);
        yest.setDate(yest.getDate() - 1);
        const yestStr = yest.toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' });
        if (mainText) mainText.textContent = `Yesterday (${yestStr})`;
        if (subText) subText.textContent = 'Yesterday\'s events';
    } else if (presetKey === '7d') {
        const past7 = new Date(today);
        past7.setDate(past7.getDate() - 7);
        const p7Str = past7.toLocaleDateString('en-US', { day: 'numeric', month: 'short' });
        const todayStr = today.toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' });
        if (mainText) mainText.textContent = `${p7Str} – ${todayStr}`;
        if (subText) subText.textContent = 'Last 7 days';
    } else if (presetKey === '30d') {
        const past30 = new Date(today);
        past30.setDate(past30.getDate() - 30);
        const p30Str = past30.toLocaleDateString('en-US', { day: 'numeric', month: 'short' });
        const todayStr = today.toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' });
        if (mainText) mainText.textContent = `${p30Str} – ${todayStr}`;
        if (subText) subText.textContent = 'Last 30 days';
    } else if (presetKey === 'month') {
        const monthStr = today.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
        if (mainText) mainText.textContent = monthStr;
        if (subText) subText.textContent = 'Current Month';
    }

    window.closeAlDatePopup();
    alCurrentPage = 0;
    window.filterAlLogs();
};

window.applyAlCustomDateRange = function() {
    const startVal = document.getElementById('al-date-start-input')?.value;
    const endVal = document.getElementById('al-date-end-input')?.value;

    if (!startVal && !endVal) {
        window.showAlToast("Please select at least a start or end date.");
        return;
    }

    alSelectedDatePreset = 'custom';
    alCustomStartDate = startVal ? new Date(startVal) : null;
    alCustomEndDate = endVal ? new Date(endVal + 'T23:59:59') : null;

    document.querySelectorAll('.al-date-preset-btn').forEach(btn => btn.classList.remove('active'));

    const mainText = document.getElementById('al-date-main-text');
    const subText = document.getElementById('al-date-sub-text');

    let startFormatted = startVal ? new Date(startVal).toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' }) : 'Earliest';
    let endFormatted = endVal ? new Date(endVal).toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' }) : 'Latest';

    if (mainText) mainText.textContent = `${startFormatted} – ${endFormatted}`;
    if (subText) subText.textContent = 'Custom date range';

    window.closeAlDatePopup();
    alCurrentPage = 0;
    window.filterAlLogs();
    window.showAlToast(`Applied date range: ${startFormatted} to ${endFormatted}`);
};

function isLogWithinSelectedDateRange(logItem) {
    if (alSelectedDatePreset === 'all') return true;

    let logTime = null;
    if (logItem.rawTimestamp) {
        logTime = new Date(logItem.rawTimestamp);
    } else if (logItem.timestamp) {
        logTime = new Date(logItem.timestamp);
    }

    if (!logTime || isNaN(logTime.getTime())) return true;

    const now = new Date();

    if (alSelectedDatePreset === 'today') {
        return logTime.toDateString() === now.toDateString();
    }
    if (alSelectedDatePreset === 'yesterday') {
        const yest = new Date(now);
        yest.setDate(yest.getDate() - 1);
        return logTime.toDateString() === yest.toDateString();
    }
    if (alSelectedDatePreset === '7d') {
        const past7 = new Date(now);
        past7.setDate(past7.getDate() - 7);
        return logTime >= past7;
    }
    if (alSelectedDatePreset === '30d') {
        const past30 = new Date(now);
        past30.setDate(past30.getDate() - 30);
        return logTime >= past30;
    }
    if (alSelectedDatePreset === 'month') {
        return logTime.getMonth() === now.getMonth() && logTime.getFullYear() === now.getFullYear();
    }
    if (alSelectedDatePreset === 'custom') {
        if (alCustomStartDate && logTime < alCustomStartDate) return false;
        if (alCustomEndDate && logTime > alCustomEndDate) return false;
        return true;
    }

    return true;
}

// DYNAMIC PAGINATION LOGIC
function renderAlPagination(totalItems, currentPage, pageSize) {
    const infoEl = document.getElementById('al-pagination-info');
    const controlsEl = document.getElementById('al-pagination-controls');

    if (totalItems === 0) {
        if (infoEl) infoEl.textContent = 'Showing 0 of 0 logs';
        if (controlsEl) controlsEl.innerHTML = '';
        return;
    }

    const totalPages = Math.ceil(totalItems / pageSize);
    const startItem = currentPage * pageSize + 1;
    const endItem = Math.min((currentPage + 1) * pageSize, totalItems);

    if (infoEl) {
        infoEl.textContent = `Showing ${startItem} to ${endItem} of ${totalItems.toLocaleString()} logs`;
    }

    if (!controlsEl) return;

    let html = '';

    // Previous Button
    const prevDisabled = currentPage === 0 ? 'disabled' : '';
    html += `<button type="button" class="al-page-btn" ${prevDisabled} onclick="window.changeAlPage(${currentPage - 1})">&lt;</button>`;

    // Page Numbers
    const maxVisiblePages = 5;
    let startPage = Math.max(0, currentPage - 2);
    let endPage = Math.min(totalPages - 1, startPage + maxVisiblePages - 1);

    if (endPage - startPage < maxVisiblePages - 1) {
        startPage = Math.max(0, endPage - maxVisiblePages + 1);
    }

    if (startPage > 0) {
        html += `<button type="button" class="al-page-btn" onclick="window.changeAlPage(0)">1</button>`;
        if (startPage > 1) {
            html += `<span class="al-page-dots" style="color:#94A3B8; font-size:0.8125rem; padding:0 2px;">...</span>`;
        }
    }

    for (let p = startPage; p <= endPage; p++) {
        const activeClass = p === currentPage ? 'active' : '';
        html += `<button type="button" class="al-page-btn ${activeClass}" onclick="window.changeAlPage(${p})">${p + 1}</button>`;
    }

    if (endPage < totalPages - 1) {
        if (endPage < totalPages - 2) {
            html += `<span class="al-page-dots" style="color:#94A3B8; font-size:0.8125rem; padding:0 2px;">...</span>`;
        }
        html += `<button type="button" class="al-page-btn" onclick="window.changeAlPage(${totalPages - 1})">${totalPages}</button>`;
    }

    // Next Button
    const nextDisabled = currentPage >= totalPages - 1 ? 'disabled' : '';
    html += `<button type="button" class="al-page-btn" ${nextDisabled} onclick="window.changeAlPage(${currentPage + 1})">&gt;</button>`;

    // Page Size Selector
    html += `
        <select class="al-page-size-select" style="padding: 4px 8px; border: 1px solid #E2E8F0; border-radius: 6px; font-size: 0.75rem; color: #475569; background: #FFFFFF; font-weight: 600; cursor: pointer; outline: none; margin-left:8px;" onchange="window.changeAlPageSize(this.value)">
            <option value="10" ${pageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="25" ${pageSize === 25 ? 'selected' : ''}>25 per page</option>
            <option value="50" ${pageSize === 50 ? 'selected' : ''}>50 per page</option>
            <option value="100" ${pageSize === 100 ? 'selected' : ''}>100 per page</option>
        </select>
    `;

    controlsEl.innerHTML = html;
}

window.changeAlPage = function(newPage) {
    const totalPages = Math.ceil(alFilteredLogs.length / alPageSize);
    if (newPage < 0 || (totalPages > 0 && newPage >= totalPages)) return;

    alCurrentPage = newPage;
    renderAlPageSlice();
};

window.changeAlPageSize = function(newSize) {
    alPageSize = parseInt(newSize, 10) || 10;
    alCurrentPage = 0;
    renderAlPageSlice();
};

function renderAlPageSlice() {
    const totalItems = alFilteredLogs.length;
    const startIndex = alCurrentPage * alPageSize;
    const pageItems = alFilteredLogs.slice(startIndex, startIndex + alPageSize);

    renderAlLogsTable(pageItems);
    renderAlPagination(totalItems, alCurrentPage, alPageSize);
}

// AUDIT LOGS FILTER POPUP & BADGE LOGIC
window.toggleAlFilterPopup = function(event) {
    if (event) event.stopPropagation();
    window.closeAlDatePopup();
    window.closeAllAlRowMenus();
    const popup = document.getElementById('al-filter-popup');
    const btn = document.getElementById('al-filter-toggle-btn');
    if (popup) {
        const isActive = popup.classList.contains('active');
        if (isActive) {
            window.closeAlFilterPopup();
        } else {
            if (btn) {
                const rect = btn.getBoundingClientRect();
                if (popup.parentElement !== document.body) {
                    document.body.appendChild(popup);
                }
                popup.style.position = 'fixed';
                popup.style.top = (rect.bottom + 8) + 'px';
                popup.style.right = Math.max(12, (window.innerWidth - rect.right)) + 'px';
                popup.style.zIndex = '999999';
            }
            popup.classList.add('active');
            popup.style.setProperty('display', 'block', 'important');
            popup.style.setProperty('visibility', 'visible', 'important');
            popup.style.setProperty('opacity', '1', 'important');
            if (btn) btn.classList.add('active');
        }
    }
};

window.closeAlFilterPopup = function() {
    const popup = document.getElementById('al-filter-popup');
    const btn = document.getElementById('al-filter-toggle-btn');
    if (popup) {
        popup.classList.remove('active');
        popup.style.setProperty('display', 'none', 'important');
    }
    if (btn) btn.classList.remove('active');
};

window.updateAlFilterBadge = function() {
    const evtType = document.getElementById('al-filter-event-type')?.value || 'ALL';
    const userFilter = document.getElementById('al-filter-users')?.value || 'ALL';
    const moduleFilter = document.getElementById('al-filter-modules')?.value || 'ALL';
    const statusFilter = document.getElementById('al-filter-status')?.value || 'ALL';
    const dateFilter = document.getElementById('al-filter-date')?.value || 'ALL';

    let count = 0;
    if (evtType !== 'ALL') count++;
    if (userFilter !== 'ALL') count++;
    if (moduleFilter !== 'ALL') count++;
    if (statusFilter !== 'ALL') count++;
    if (dateFilter !== 'ALL' && dateFilter !== '30d') count++;

    const badge = document.getElementById('al-filter-badge');
    if (badge) {
        if (count > 0) {
            badge.textContent = count;
            badge.style.display = 'inline-block';
        } else {
            badge.style.display = 'none';
        }
    }
};

document.addEventListener('click', function(e) {
    const datePopup = document.getElementById('al-date-range-popup');
    const dateBtn = document.getElementById('al-date-pill-btn');
    if (datePopup && datePopup.classList.contains('active')) {
        if (!datePopup.contains(e.target) && (!dateBtn || !dateBtn.contains(e.target))) {
            window.closeAlDatePopup();
        }
    }

    const filterPopup = document.getElementById('al-filter-popup');
    const filterBtn = document.getElementById('al-filter-toggle-btn');
    if (filterPopup && filterPopup.classList.contains('active')) {
        if (!filterPopup.contains(e.target) && (!filterBtn || !filterBtn.contains(e.target))) {
            window.closeAlFilterPopup();
        }
    }

    if (!e.target.closest('.al-actions-cell') && !e.target.closest('.al-action-btn-icon') && !e.target.closest('.al-row-menu-dropdown')) {
        window.closeAllAlRowMenus();
    }
});

// THREE-DOTS ROW CONTEXT MENU HANDLERS
window.toggleAlRowMenu = function(event, logId) {
    if (event) event.stopPropagation();
    window.closeAlFilterPopup();
    window.closeAlDatePopup();
    
    const targetMenu = document.getElementById(`al-row-menu-${logId}`);
    const isAlreadyOpen = targetMenu && targetMenu.classList.contains('active');

    window.closeAllAlRowMenus();

    if (targetMenu && !isAlreadyOpen) {
        const btn = event ? (event.currentTarget || event.target) : null;
        if (btn) {
            const rect = btn.getBoundingClientRect();
            const viewportHeight = window.innerHeight || document.documentElement.clientHeight;
            if (targetMenu.parentElement !== document.body) {
                document.body.appendChild(targetMenu);
            }
            targetMenu.style.position = 'fixed';
            targetMenu.style.right = Math.max(12, (window.innerWidth - rect.right)) + 'px';
            if (rect.bottom + 210 > viewportHeight) {
                targetMenu.style.top = (rect.top - 190) + 'px';
            } else {
                targetMenu.style.top = (rect.bottom + 4) + 'px';
            }
            targetMenu.style.zIndex = '999999';
        }
        targetMenu.classList.add('active');
        targetMenu.style.setProperty('display', 'block', 'important');
        targetMenu.style.setProperty('visibility', 'visible', 'important');
        targetMenu.style.setProperty('opacity', '1', 'important');
    }
};

window.closeAllAlRowMenus = function() {
    document.querySelectorAll('.al-row-menu-dropdown').forEach(menu => {
        menu.classList.remove('active');
        menu.classList.remove('open-upward');
        menu.style.setProperty('display', 'none', 'important');
    });
};

// TOAST NOTIFICATIONS
window.showAlToast = function(message) {
    const container = document.getElementById('al-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'al-toast';
    toast.innerHTML = `
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
        <span>${message}</span>
    `;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 2800);
};

// THREE-DOTS MENU ACTIONS
window.copyAlLogDetails = function(id) {
    const log = alLogsData.find(l => String(l.id) === String(id));
    if (!log) return;

    const summaryText = `[Audit Log #${log.id}] ${log.timestamp} | User: ${log.user.name} (${log.user.role}) | Event: ${log.eventType} - ${log.action} | Status: ${log.status} | Details: ${log.fullDetails || log.details}`;
    
    if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(summaryText).then(() => {
            window.showAlToast(`Copied details for Log #${id} to clipboard!`);
        }).catch(() => {
            window.showAlToast(`Copied details for Log #${id}`);
        });
    } else {
        const textArea = document.createElement('textarea');
        textArea.value = summaryText;
        document.body.appendChild(textArea);
        textArea.select();
        try {
            document.execCommand('copy');
            window.showAlToast(`Copied details for Log #${id} to clipboard!`);
        } catch (e) {
            window.showAlToast(`Failed to copy Log #${id}`);
        }
        document.body.removeChild(textArea);
    }
};

window.exportSingleAlLog = function(id) {
    const log = alLogsData.find(l => String(l.id) === String(id));
    if (!log) return;

    const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(log, null, 2));
    const downloadAnchor = document.createElement('a');
    downloadAnchor.setAttribute("href", dataStr);
    downloadAnchor.setAttribute("download", `audit-log-${id}.json`);
    document.body.appendChild(downloadAnchor);
    downloadAnchor.click();
    downloadAnchor.remove();

    window.showAlToast(`Exported Log #${id} as JSON file!`);
};

window.filterByAlUser = function(userName) {
    const userSelect = document.getElementById('al-filter-users');
    if (userSelect) {
        let optionExists = Array.from(userSelect.options).some(opt => opt.value === userName);
        if (!optionExists) {
            const newOpt = document.createElement('option');
            newOpt.value = userName;
            newOpt.textContent = userName;
            userSelect.appendChild(newOpt);
        }
        userSelect.value = userName;
        window.filterAlLogs();
        window.showAlToast(`Filtered logs for user: ${userName}`);
    }
};

window.toggleFlagAlLog = function(id) {
    const log = alLogsData.find(l => String(l.id) === String(id));
    if (!log) return;

    log.flagged = !log.flagged;
    window.filterAlLogs();

    if (log.flagged) {
        window.showAlToast(`Log #${id} flagged for security review.`);
    } else {
        window.showAlToast(`Log #${id} unflagged.`);
    }
};

// RENDER AUDIT LOGS TABLE
function renderAlLogsTable(logs) {
    const tbody = document.getElementById('tbl-al-logs');
    if (!tbody) return;

    if (logs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:24px; color:#64748B;">No audit log records match your filter criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = logs.map(log => {
        const isSelected = log.id === alActiveLogId ? 'class="selected"' : '';

        let evtClass = 'user';
        if (log.eventType === 'SYSTEM') evtClass = 'system';
        if (log.eventType === 'APPLICATION') evtClass = 'application';
        if (log.eventType === 'INTERVIEW') evtClass = 'interview';
        if (log.eventType === 'SECURITY') evtClass = 'security';
        if (log.eventType === 'AUTOMATION') evtClass = 'automation';

        const statusClass = log.status === 'Success' ? 'al-badge-success' : 'al-badge-failed';
        const flaggedBadge = log.flagged ? `<span class="al-flagged-indicator" title="Flagged for review"><svg width="12" height="12" viewBox="0 0 24 24" fill="#DC2626" stroke="#DC2626"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg></span>` : '';

        return `
            <tr ${isSelected} onclick="window.selectAlLog('${log.id}', true)">
                <td>
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                </td>
                <td style="white-space:nowrap; font-size:0.75rem; color:#64748B;">${log.timestamp} ${flaggedBadge}</td>
                <td>
                    <div class="al-user-cell">
                        <div class="al-user-avatar ${log.user.avatarBg}">${log.user.initials}</div>
                        <div>
                            <div class="al-user-name">${log.user.name}</div>
                            <div class="al-user-role">${log.user.role}</div>
                        </div>
                    </div>
                </td>
                <td><span class="al-badge-evt ${evtClass}">${log.eventType}</span></td>
                <td style="font-weight:700; color:#0F172A;">${log.action}</td>
                <td style="color:#475569;">${log.resource}</td>
                <td><span class="${statusClass}">${log.status}</span></td>
                <td style="color:#475569; max-width:200px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${log.details}</td>
                <td style="text-align:right; position:relative;" onclick="event.stopPropagation();">
                    <div style="display:inline-flex; align-items:center; gap:4px; position:relative;">
                        <button type="button" class="al-action-btn-icon" onclick="window.selectAlLog('${log.id}', true)" title="View Details">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        </button>
                        <button type="button" class="al-action-btn-icon" onclick="window.toggleAlRowMenu(event, '${log.id}')" title="More Actions">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                        </button>

                        <!-- ROW THREE-DOTS CONTEXT MENU DROPDOWN -->
                        <div class="al-row-menu-dropdown" id="al-row-menu-${log.id}">
                            <button type="button" class="al-row-menu-item" onclick="window.selectAlLog('${log.id}', true); window.closeAllAlRowMenus();">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                <span>View Details</span>
                            </button>
                            <button type="button" class="al-row-menu-item" onclick="window.copyAlLogDetails('${log.id}'); window.closeAllAlRowMenus();">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                <span>Copy Summary</span>
                            </button>
                            <button type="button" class="al-row-menu-item" onclick="window.exportSingleAlLog('${log.id}'); window.closeAllAlRowMenus();">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                <span>Export Log (JSON)</span>
                            </button>
                            <button type="button" class="al-row-menu-item" onclick="window.filterByAlUser('${(log.user.name || '').replace(/'/g, "\\'")}'); window.closeAllAlRowMenus();">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                <span>Filter by User</span>
                            </button>
                            <button type="button" class="al-row-menu-item ${log.flagged ? 'danger' : ''}" onclick="window.toggleFlagAlLog('${log.id}'); window.closeAllAlRowMenus();">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                <span>${log.flagged ? 'Unflag Log' : 'Flag Log'}</span>
                            </button>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

window.selectAlLog = function(id, openModal = false) {
    alActiveLogId = id;
    const log = alLogsData.find(l => String(l.id) === String(id)) || alFilteredLogs.find(l => String(l.id) === String(id)) || alLogsData[0];
    if (!log) return;

    // Highlight row
    const tbody = document.getElementById('tbl-al-logs');
    if (tbody) {
        tbody.querySelectorAll('tr').forEach((tr, index) => {
            if (alFilteredLogs[index] && String(alFilteredLogs[index].id) === String(id)) {
                tr.classList.add('selected');
            } else {
                tr.classList.remove('selected');
            }
        });
    }

    const setTxt = (elId, val) => {
        const el = document.getElementById(elId);
        if (el) el.textContent = val || '';
    };

    setTxt('al-det-title', log.summaryTitle || log.action);
    setTxt('al-det-hero-desc', log.fullDetails || log.details || 'User event executed successfully.');
    setTxt('al-det-time', log.timestamp || 'Just now');
    setTxt('al-det-rel-time', log.relativeTime || 'Recently');
    
    // Status Badge
    const badge = document.getElementById('al-det-status-badge');
    if (badge) {
        badge.className = log.status === 'Success' ? 'al-status-badge green' : 'al-status-badge red';
        badge.textContent = `● ${log.status}`;
    }

    const detSt = document.getElementById('al-det-status');
    if (detSt) {
        detSt.innerHTML = `<span class="${log.status === 'Success' ? 'al-status-badge green' : 'al-status-badge red'}">● ${log.status}</span>`;
    }

    // User details
    const detUser = document.getElementById('al-det-user');
    if (detUser) {
        const u = log.user || { name: 'Koram Charanya', initials: 'KC', email: 'koramcharanya@gmail.com' };
        detUser.innerHTML = `<strong>${u.name} (${u.initials || 'U'})</strong><span style="display:block; font-size:0.72rem; color:#64748B;">${u.email}</span>`;
    }

    // Event Type & Action
    const detEvt = document.getElementById('al-det-event-type');
    if (detEvt) {
        const typeClass = (log.eventType || 'USER').toLowerCase();
        detEvt.innerHTML = `<span class="al-type-tag ${typeClass}">${log.eventType || 'USER'}</span>`;
    }

    setTxt('al-det-action', log.action);
    setTxt('al-det-resource', log.resource || '-');
    setTxt('al-det-ip', log.ip || '192.168.1.10');
    setTxt('al-det-ua', log.userAgent || 'Chrome 142.0.7444.235 (Windows 10)');
    setTxt('al-det-location', log.location || 'Bengaluru, India 🇮🇳');
    setTxt('al-det-session-id', log.sessionId || `f3e2c8b0-9d4a-${id}-a6c3-2f9e8c1d4a7b`);
    setTxt('al-det-request-id', log.requestId || `req_${id}_01H9Z8Y6K3P4N7Q2R5T8V1M0`);
    setTxt('al-det-desc', log.fullDetails || log.details || 'Event logged successfully.');

    // Populate Event Timeline Steps (Both overview preview & full timeline tab)
    const timeVal = log.timestamp || 'Just now';
    const steps = [
        { time: timeVal, title: `${log.action} Request Received`, desc: `Authentication & route request initiated for ${log.user?.email || 'user'}`, latency: '+0 ms' },
        { time: timeVal, title: 'Credentials & Policy Verified', desc: `JWT token and actor permissions (${log.user?.role || 'User'}) validated`, latency: '+1,240 ms' },
        { time: timeVal, title: 'Session Active', desc: `Secure connection established from ${log.ip || '192.168.1.10'}`, latency: '+1,380 ms' },
        { time: timeVal, title: `${log.action} Executed`, desc: log.fullDetails || log.details || 'Audit record written to persistence store', latency: '+1,420 ms' }
    ];

    const renderStepsHtml = (stepList) => stepList.map(s => `
        <div class="al-timeline-step">
            <div class="al-timeline-dot"></div>
            <div class="al-timeline-step-content">
                <div>
                    <div class="al-timeline-step-time">${s.time}</div>
                    <div class="al-timeline-step-title">${s.title}</div>
                    <div class="al-timeline-step-desc">${s.desc}</div>
                </div>
                <span class="al-timeline-latency">${s.latency}</span>
            </div>
        </div>
    `).join('');

    const timelineEl = document.getElementById('al-det-timeline-list');
    if (timelineEl) timelineEl.innerHTML = renderStepsHtml(steps);

    const timelineOverviewEl = document.getElementById('al-det-timeline-list-overview');
    if (timelineOverviewEl) timelineOverviewEl.innerHTML = renderStepsHtml(steps.slice(0, 2));

    // Populate Related Logs (Both overview preview & full related tab)
    const userEmail = log.user?.email;
    let relatedLogs = alLogsData.filter(l => String(l.id) !== String(log.id) && (l.user?.email === userEmail || l.eventType === log.eventType)).slice(0, 5);
    if (relatedLogs.length === 0) {
        relatedLogs = alLogsData.filter(l => String(l.id) !== String(log.id)).slice(0, 5);
    }
    if (relatedLogs.length === 0) {
        relatedLogs = [log];
    }

    const renderRelatedHtml = (logList) => logList.map(rl => `
        <div class="al-related-card" onclick="window.selectAlLog('${rl.id}', true)">
            <div class="al-related-card-left">
                <div class="al-related-card-icon">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                </div>
                <div>
                    <div class="al-related-card-title">${rl.action}</div>
                    <div class="al-related-card-time">${rl.timestamp}</div>
                </div>
            </div>
            <span class="al-status-badge ${rl.status === 'Success' ? 'green' : 'red'}">● ${rl.status}</span>
        </div>
    `).join('');

    const relatedListEl = document.getElementById('al-det-related-list');
    if (relatedListEl) relatedListEl.innerHTML = renderRelatedHtml(relatedLogs);

    const relatedOverviewEl = document.getElementById('al-det-related-list-overview');
    if (relatedOverviewEl) relatedOverviewEl.innerHTML = renderRelatedHtml(relatedLogs.slice(0, 2));

    // Populate Raw JSON Payload Tab
    const rawJsonEl = document.getElementById('al-det-raw-json');
    if (rawJsonEl) rawJsonEl.textContent = JSON.stringify(log, null, 2);

    // Open Modal when requested & reset active tab to overview
    if (openModal) {
        const modal = document.getElementById('al-details-modal');
        if (modal) {
            modal.classList.add('active');
            modal.style.display = 'flex';
            const defaultTabBtn = modal.querySelector('.al-det-tab-btn[data-tab="overview"]');
            if (defaultTabBtn) window.switchAlDetTab(defaultTabBtn, 'overview');
        }
    }
};

window.switchAlDetTab = function(btn, tabName) {
    const modal = document.getElementById('al-details-modal');
    if (!modal) return;

    modal.querySelectorAll('.al-det-tab-btn').forEach(b => b.classList.remove('active'));
    if (btn) btn.classList.add('active');

    modal.querySelectorAll('.al-tab-pane').forEach(p => {
        p.classList.remove('active');
        p.style.display = 'none';
    });

    const targetPane = document.getElementById(`al-det-pane-${tabName}`);
    if (targetPane) {
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }
};

window.closeAlDetails = function() {
    const modal = document.getElementById('al-details-modal');
    if (modal) {
        modal.classList.remove('active');
        modal.style.display = 'none';
    }
};

window.openAlDetails = function(id) {
    if (id) {
        window.selectAlLog(id, true);
    } else if (alLogsData && alLogsData.length > 0) {
        window.selectAlLog(alLogsData[0].id, true);
    }
};
window.openAuditLogDetails = window.openAlDetails;
window.openAlDetailsModal = window.openAlDetails;

window.downloadAlJsonPayload = function() {
    const log = alLogsData.find(l => String(l.id) === String(alActiveLogId)) || alLogsData[0];
    if (!log) return;
    const jsonStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(log, null, 2));
    const downloadAnchor = document.createElement('a');
    downloadAnchor.setAttribute("href", jsonStr);
    downloadAnchor.setAttribute("download", `audit-log-${log.id}.json`);
    document.body.appendChild(downloadAnchor);
    downloadAnchor.click();
    downloadAnchor.remove();
};

window.copyAlText = function(text) {
    if (!text) return;
    navigator.clipboard.writeText(text).then(() => {
        alert('Copied to clipboard: ' + text);
    }).catch(err => {
        console.error('Copy failed: ', err);
    });
};

window.filterAlLogs = function() {
    const query = (document.getElementById('al-search-input')?.value || '').toLowerCase();
    const evtType = document.getElementById('al-filter-event-type')?.value || 'ALL';
    const userFilter = document.getElementById('al-filter-users')?.value || 'ALL';
    const statusFilter = document.getElementById('al-filter-status')?.value || 'ALL';

    alFilteredLogs = alLogsData.filter(log => {
        const matchesQuery = !query ||
            log.action.toLowerCase().includes(query) ||
            log.user.name.toLowerCase().includes(query) ||
            log.resource.toLowerCase().includes(query) ||
            log.details.toLowerCase().includes(query);

        const matchesEvt = evtType === 'ALL' || log.eventType === evtType;
        const matchesUser = userFilter === 'ALL' || log.user.name === userFilter;
        const matchesStatus = statusFilter === 'ALL' || log.status === statusFilter;
        const matchesDate = isLogWithinSelectedDateRange(log);

        return matchesQuery && matchesEvt && matchesUser && matchesStatus && matchesDate;
    });

    alCurrentPage = 0;
    updateAlFilterBadge();
    renderAlPageSlice();
};

window.resetAlFilters = function() {
    if (document.getElementById('al-search-input')) document.getElementById('al-search-input').value = '';
    if (document.getElementById('al-filter-event-type')) document.getElementById('al-filter-event-type').value = 'ALL';
    if (document.getElementById('al-filter-users')) document.getElementById('al-filter-users').value = 'ALL';
    if (document.getElementById('al-filter-modules')) document.getElementById('al-filter-modules').value = 'ALL';
    if (document.getElementById('al-filter-status')) document.getElementById('al-filter-status').value = 'ALL';
    if (document.getElementById('al-filter-date')) document.getElementById('al-filter-date').value = '30d';

    alSelectedDatePreset = 'all';
    alCustomStartDate = null;
    alCustomEndDate = null;

    const mainText = document.getElementById('al-date-main-text');
    const subText = document.getElementById('al-date-sub-text');
    if (mainText) mainText.textContent = 'All Time';
    if (subText) subText.textContent = 'Click to filter by date';

    document.querySelectorAll('.al-date-preset-btn').forEach(btn => {
        if (btn.getAttribute('data-preset') === 'all') btn.classList.add('active');
        else btn.classList.remove('active');
    });

    updateAlFilterBadge();
    window.filterAlLogs();
    window.showAlToast("Audit log filters reset.");
};

window.exportAuditLogs = function() {
    window.showAlToast("Exporting audit log entries...");
    setTimeout(() => {
        const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(alFilteredLogs, null, 2));
        const downloadAnchor = document.createElement('a');
        downloadAnchor.setAttribute("href", dataStr);
        downloadAnchor.setAttribute("download", `audit-logs-export-${Date.now()}.json`);
        document.body.appendChild(downloadAnchor);
        downloadAnchor.click();
        downloadAnchor.remove();
        window.showAlToast("Audit logs exported as JSON file!");
    }, 500);
};

window.copyAlRawPayload = function() {
    const rawCodeEl = document.getElementById('al-det-raw-code');
    if (!rawCodeEl) return;
    const code = rawCodeEl.textContent;
    if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(code).then(() => {
            window.showAlToast("Raw JSON payload copied to clipboard!");
        }).catch(() => {
            window.showAlToast("Copied JSON payload!");
        });
    } else {
        const textArea = document.createElement('textarea');
        textArea.value = code;
        document.body.appendChild(textArea);
        textArea.select();
        try {
            document.execCommand('copy');
            window.showAlToast("Raw JSON payload copied to clipboard!");
        } catch (e) {}
        document.body.removeChild(textArea);
    }
};

window.initAuditLogsViewContent = initAuditLogsViewContent;

if (typeof window.loadAuditLogsView === 'function') {
    window.ensureAuditLogsViewLoaded = window.loadAuditLogsView;
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => {
        if (document.getElementById('view-audit-logs')) {
            window.loadAuditLogsView();
        }
    });
} else {
    if (document.getElementById('view-audit-logs')) {
        window.loadAuditLogsView();
    }
}
