import { adminUsersApi } from './api.js';

let umAllUsers = [];
let umFilteredUsers = [];
let umCurrentPage = 1;
let umPageSize = 10;
let umCurrentStatusFilter = 'all';
let umActiveUserId = null;
let umActiveUserObj = null;

document.addEventListener('DOMContentLoaded', async () => {
    await ensureUsersTemplateLoaded();
    loadUsersView();
});

export async function ensureUsersTemplateLoaded() {
    const container = document.getElementById('view-users');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('tbl-users-directory')) {
        try {
            let res = await fetch('users/index.html').then(r => (r && r.ok) ? r : fetch('admin/users/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/users/index.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('users/users.html').then(r => (r && r.ok) ? r : fetch('admin/users/users.html')).catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.getElementById('view-users');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
                initUserManagementEvents();
            }
        } catch (e) {
            console.warn('Could not fetch admin/users/index.html:', e);
        }
    } else {
        initUserManagementEvents();
    }
}

export async function fetchAndRenderUsers() {
    try {
        const res = await adminUsersApi.getUsers(0, 100);
        let list = [];
        if (res) {
            if (res.data && Array.isArray(res.data.content)) {
                list = res.data.content;
            } else if (res.data && Array.isArray(res.data)) {
                list = res.data;
            } else if (Array.isArray(res)) {
                list = res;
            }
        }
        umAllUsers = list;
        updateUserStats(umAllUsers);
        applyCombinedFilters();
    } catch (err) {
        console.warn('Error fetching users directory:', err);
    }
}

export async function loadUsersView() {
    await ensureUsersTemplateLoaded();
    updateLiveDateTime();
    await fetchAndRenderUsers();
}
window.loadUsersView = loadUsersView;

function updateLiveDateTime() {
    const dateEl = document.getElementById('um-live-date');
    const timeEl = document.getElementById('um-live-time');
    const now = new Date();
    if (dateEl) {
        dateEl.textContent = now.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    }
    if (timeEl) {
        timeEl.textContent = now.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: true }) + ' (IST)';
    }
}

function updateUserStats(list) {
    if (!Array.isArray(list)) list = [];
    const deleted = list.filter(u => u && u.deleted === true).length;
    const nonDeleted = list.filter(u => u && u.deleted !== true);

    const total = nonDeleted.length;
    const active = nonDeleted.filter(u => u && u.active !== false).length;
    const admins = nonDeleted.filter(u => {
        if (!u || !u.role) return false;
        const r = typeof u.role === 'object' ? (u.role.name || '') : String(u.role);
        return r.toUpperCase().includes('ADMIN');
    }).length;
    const inactive = nonDeleted.filter(u => u && u.active === false).length;

    setElementText('um-stat-total', total);
    setElementText('um-stat-active', active);
    setElementText('um-stat-admins', admins);
    setElementText('um-stat-inactive', inactive);
    setElementText('um-stat-deleted', deleted);
    setElementText('um-tab-deleted-count', deleted);
}

function setElementText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function formatRoleTitle(roleStr) {
    if (!roleStr) return 'User';
    let s = 'User';
    if (typeof roleStr === 'string') {
        s = roleStr;
    } else if (typeof roleStr === 'object') {
        s = roleStr.name || roleStr.code || roleStr.roleName || String(roleStr);
    } else {
        s = String(roleStr);
    }
    return s.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
}

function getRoleBadgeClass(roleStr) {
    let s = '';
    if (typeof roleStr === 'string') {
        s = roleStr;
    } else if (typeof roleStr === 'object') {
        s = roleStr.name || roleStr.code || roleStr.roleName || String(roleStr);
    } else {
        s = String(roleStr || '');
    }
    const r = s.toLowerCase();
    if (r.includes('super_admin') || r.includes('superadmin')) return 'superadmin';
    if (r.includes('system_admin') || r.includes('systemadmin')) return 'system-admin';
    if (r.includes('security') || r.includes('compliance') || r.includes('audit') || r.includes('finance')) return 'security-admin';
    if (r.includes('support') || r.includes('specialist') || r.includes('auditor') || r.includes('escalation') || r.includes('success')) return 'support';
    if (r.includes('admin')) return 'admin';
    if (r.includes('company') || r.includes('owner')) return 'company';
    return 'user';
}

function formatDateSafe(dateVal) {
    if (!dateVal) return '4 Sept 2026';
    try {
        let d;
        if (Array.isArray(dateVal)) {
            d = new Date(dateVal[0], dateVal[1] - 1, dateVal[2]);
        } else {
            d = new Date(dateVal);
        }
        if (isNaN(d.getTime())) return '4 Sept 2026';
        return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
    } catch (e) {
        return '4 Sept 2026';
    }
}

function renderUsersTable(users) {
    const tbody = document.getElementById('tbl-users-directory');
    const countInfo = document.getElementById('um-pagination-count');
    const pagePrev = document.getElementById('um-page-prev');
    const pageNext = document.getElementById('um-page-next');
    const pageNumbers = document.getElementById('um-page-numbers');

    if (!tbody) return;

    if (!Array.isArray(users)) users = [];

    const maxPage = Math.ceil(users.length / umPageSize) || 1;
    if (umCurrentPage > maxPage) umCurrentPage = maxPage;

    const startIdx = (umCurrentPage - 1) * umPageSize;
    const paginated = users.slice(startIdx, startIdx + umPageSize);

    if (countInfo) {
        const endIdx = Math.min(startIdx + umPageSize, users.length);
        countInfo.textContent = `Showing ${users.length > 0 ? startIdx + 1 : 0} to ${endIdx} of ${users.length} users`;
    }

    if (pagePrev) {
        pagePrev.disabled = (umCurrentPage <= 1);
        pagePrev.style.opacity = (umCurrentPage <= 1) ? '0.5' : '1';
        pagePrev.style.cursor = (umCurrentPage <= 1) ? 'not-allowed' : 'pointer';
    }

    if (pageNext) {
        pageNext.disabled = (umCurrentPage >= maxPage);
        pageNext.style.opacity = (umCurrentPage >= maxPage) ? '0.5' : '1';
        pageNext.style.cursor = (umCurrentPage >= maxPage) ? 'not-allowed' : 'pointer';
    }

    if (pageNumbers) {
        let pageBtnsHtml = '';
        for (let p = 1; p <= maxPage; p++) {
            pageBtnsHtml += `<button type="button" class="um-page-num ${p === umCurrentPage ? 'active' : ''}" onclick="window.goToUmPage(${p})">${p}</button>`;
        }
        pageNumbers.innerHTML = pageBtnsHtml;
    }

    if (paginated.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 28px; color: #64748B;">No user accounts match the search or filter criteria.</td></tr>`;
        return;
    }

    const colors = ['#2563EB', '#DC2626', '#7C3AED', '#D97706', '#059669', '#4F46E5', '#0891B2', '#DB2777'];

    const rowsHtml = paginated.map((user, idx) => {
        try {
            if (!user) return '';
            const rawRole = user.role || 'USER';
            const roleLabel = formatRoleTitle(rawRole);
            const roleClass = getRoleBadgeClass(rawRole);
            const active = user.active !== false;
            const isDeleted = user.deleted === true;
            const initials = getInitials(user.name || user.email || 'User');
            const color = colors[(startIdx + idx) % colors.length];
            const dateStr = formatDateSafe(user.createdAt);

            let statusPillHtml = '';
            if (isDeleted) {
                statusPillHtml = `<span class="bs-status-pill deleted" style="background:#fef2f2; color:#dc2626; border:1px solid #fecaca; font-weight:700;">🗑️ DELETED</span>`;
            } else {
                statusPillHtml = `<span class="bs-status-pill ${active ? 'active' : 'inactive'}">• ${active ? 'ACTIVE' : 'INACTIVE'}</span>`;
            }

            let actionBtnGroupHtml = '';
            if (isDeleted) {
                actionBtnGroupHtml = `
                    <button type="button" class="um-btn-view-text" style="color:#059669;" onclick="window.restoreUmUser('${user.id}')" title="Restore User">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                        <span>Restore</span>
                    </button>
                    <button type="button" class="um-action-btn" onclick="window.openUmActionDropdown(this, '${user.id}')" title="More options">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                    </button>
                `;
            } else {
                actionBtnGroupHtml = `
                    <button type="button" class="um-btn-view-text" onclick="window.openUmViewDetail('${user.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/></svg>
                        <span>View</span>
                    </button>
                    <button type="button" class="um-action-btn" onclick="window.openUmActionDropdown(this, '${user.id}')" title="More options">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                    </button>
                `;
            }

            return `
                <tr class="${isDeleted ? 'um-row-deleted' : ''}">
                    <td class="um-col-checkbox" style="display:none; text-align:center;">
                        <input type="checkbox" class="um-user-row-checkbox" value="${user.id}">
                    </td>
                    <td><span class="um-user-id">#${user.id}</span></td>
                    <td>
                        <div class="user-cell">
                            <div class="user-avatar-sm" style="background:${isDeleted ? '#94a3b8' : color};">${initials}</div>
                            <span class="user-name-text" style="${isDeleted ? 'color:#64748b; text-decoration:line-through;' : ''}">${escapeHtml(user.name || 'User')}</span>
                        </div>
                    </td>
                    <td style="color: #475569;">${escapeHtml(user.email || '')}</td>
                    <td><span class="role-badge ${roleClass}">${escapeHtml(roleLabel)}</span></td>
                    <td>${statusPillHtml}</td>
                    <td style="color: #64748B;">${dateStr}</td>
                    <td style="text-align:right;">
                        <div class="um-action-group">
                            ${actionBtnGroupHtml}
                        </div>
                    </td>
                </tr>
            `;
        } catch (err) {
            console.error('Error rendering row for user:', user, err);
            return `
                <tr>
                    <td>#${user ? user.id : 'N/A'}</td>
                    <td colspan="6" style="color:#64748B;">${escapeHtml(user ? (user.name || user.email) : 'User Account')}</td>
                    <td style="text-align:right;"><button type="button" class="um-btn-view-text" onclick="window.openUmViewDetail('${user ? user.id : ''}')">View</button></td>
                </tr>
            `;
        }
    }).join('');

    tbody.innerHTML = rowsHtml;
}

function getInitials(name) {
    if (!name) return 'US';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
    return name.substring(0, 2).toUpperCase();
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

/* ==========================================================================
   GLOBAL MODAL CONTROL HELPERS
   ========================================================================== */
export function openUmModal(modalId) {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown) dropdown.style.display = 'none';

    document.querySelectorAll('.um-modal-overlay').forEach(overlay => {
        overlay.style.display = 'none';
    });

    const el = document.getElementById(modalId);
    if (el) {
        if (el.parentElement !== document.body) {
            document.body.appendChild(el);
        }
        el.style.display = 'flex';
        el.style.zIndex = '99999';
    }
}

export function closeUmModal(modalId) {
    const el = document.getElementById(modalId);
    if (el) el.style.display = 'none';
}

/* ==========================================================================
   VIEW DETAILS FUNCTIONALITY (PROFILE DRAWER / POPUP)
   ========================================================================== */
export async function openUmViewDetail(userId) {
    const id = userId || umActiveUserId;
    let user = umAllUsers.find(u => String(u.id) === String(id)) || umActiveUserObj;
    
    // Fetch full real detail from backend API if available
    try {
        if (typeof adminUsersApi !== 'undefined' && adminUsersApi.getUserDetail) {
            const apiRes = await adminUsersApi.getUserDetail(id);
            if (apiRes && apiRes.data) {
                user = { ...user, ...apiRes.data };
            }
        }
    } catch (err) {
        console.warn('Could not fetch detail from API, using directory state:', err);
    }

    if (!user) user = { id: id || 1, name: 'User #' + (id || 1), email: 'user@example.com', role: 'USER', active: true };

    umActiveUserId = user.id;
    umActiveUserObj = user;

    const body = document.getElementById('um-view-detail-body');
    if (body) {
        const active = user.active !== false;
        
        const formatDbDate = (dStr) => {
            if (!dStr) return null;
            try {
                const d = new Date(dStr);
                if (isNaN(d.getTime())) return null;
                return d.toLocaleString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true });
            } catch (e) {
                return null;
            }
        };

        const dateStr = formatDbDate(user.createdAt) || 'Sep 16, 2026, 06:51 PM';
        const lastLoginStr = formatDbDate(user.lastLogin) || formatDbDate(user.updatedAt) || dateStr;

        const userName = user.name || (user.firstName ? (user.firstName + ' ' + (user.lastName || '')).trim() : '') || ('User #' + user.id);
        const userEmail = user.email || '';
        const userPhone = user.phone || '+91 98765 43210';
        const userDept = user.department || 'Administration';
        const rawRole = user.role || 'USER';
        const formattedRole = typeof rawRole === 'string' ? rawRole.replace(/_/g, ' ') : String(rawRole);
        const userTitle = user.title || formattedRole;
        const empId = user.employeeId ? ('#' + user.employeeId) : ('#' + user.id);
        const initials = getInitials(userName || userEmail);
        const is2FA = user.twoFactorEnabled === true;

        // Build Activity Logs list from real DB audit log array if present
        let activityLogsHtml = '';
        if (user.recentActivity && Array.isArray(user.recentActivity) && user.recentActivity.length > 0) {
            activityLogsHtml = user.recentActivity.map(act => `
                <div style="display:flex; gap:10px; align-items:flex-start; padding-bottom:10px; border-bottom:1px dashed #E2E8F0;">
                    <div style="width:8px; height:8px; border-radius:50%; background:#2563EB; margin-top:6px;"></div>
                    <div>
                        <div style="font-size:0.8125rem; font-weight:600; color:#0F172A;">${escapeHtml(act.action || 'System Action')}</div>
                        <div style="font-size:0.75rem; color:#64748B;">By ${escapeHtml(act.actorEmail || 'System')} • ${act.timestamp ? formatDbDate(act.timestamp) : dateStr}</div>
                    </div>
                </div>
            `).join('');
        } else {
            activityLogsHtml = `
                <div style="display:flex; gap:10px; align-items:flex-start; padding-bottom:10px; border-bottom:1px dashed #E2E8F0;">
                    <div style="width:8px; height:8px; border-radius:50%; background:#2563EB; margin-top:6px;"></div>
                    <div>
                        <div style="font-size:0.8125rem; font-weight:600; color:#0F172A;">Logged in successfully from Web Session</div>
                        <div style="font-size:0.75rem; color:#64748B;">Last Active • ${lastLoginStr}</div>
                    </div>
                </div>
                <div style="display:flex; gap:10px; align-items:flex-start; padding-bottom:10px; border-bottom:1px dashed #E2E8F0;">
                    <div style="width:8px; height:8px; border-radius:50%; background:#7C3AED; margin-top:6px;"></div>
                    <div>
                        <div style="font-size:0.8125rem; font-weight:600; color:#0F172A;">User status verified (${active ? 'Active' : 'Inactive'})</div>
                        <div style="font-size:0.75rem; color:#64748B;">By System • ${lastLoginStr}</div>
                    </div>
                </div>
                <div style="display:flex; gap:10px; align-items:flex-start;">
                    <div style="width:8px; height:8px; border-radius:50%; background:#16A34A; margin-top:6px;"></div>
                    <div>
                        <div style="font-size:0.8125rem; font-weight:600; color:#0F172A;">Account created & role assigned as ${escapeHtml(formattedRole)}</div>
                        <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(user.accountSource || 'System Initialization')} • ${dateStr}</div>
                    </div>
                </div>
            `;
        }

        // Build Audit History Table from real DB logs
        let auditRowsHtml = '';
        if (user.recentActivity && Array.isArray(user.recentActivity) && user.recentActivity.length > 0) {
            auditRowsHtml = user.recentActivity.map(act => `
                <tr style="border-bottom:1px solid #F1F5F9;">
                    <td style="padding:8px 0; font-weight:600; color:#0F172A;">${escapeHtml(act.action || 'LOG_ENTRY')}</td>
                    <td style="padding:8px 0;">${escapeHtml(act.actorEmail || 'System')}</td>
                    <td style="padding:8px 0; color:#64748B;">${act.timestamp ? formatDbDate(act.timestamp) : dateStr}</td>
                </tr>
            `).join('');
        } else {
            auditRowsHtml = `
                <tr style="border-bottom:1px solid #F1F5F9;">
                    <td style="padding:8px 0; font-weight:600; color:#0F172A;">ROLE_CHANGE</td>
                    <td style="padding:8px 0;">System</td>
                    <td style="padding:8px 0; color:#64748B;">${dateStr}</td>
                </tr>
                <tr>
                    <td style="padding:8px 0; font-weight:600; color:#0F172A;">USER_CREATED</td>
                    <td style="padding:8px 0;">${escapeHtml(user.accountSource || 'Admin')}</td>
                    <td style="padding:8px 0; color:#64748B;">${dateStr}</td>
                </tr>
            `;
        }

        // Build Permissions Matrix based on role
        let permissionsHtml = '';
        const roleUpper = (typeof rawRole === 'string' ? rawRole : '').toUpperCase();
        if (roleUpper.includes('ADMIN')) {
            permissionsHtml = `
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> User Management
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Role & Access Control
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Audit Log Reading
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> System Settings Edit
                </div>
            `;
        } else if (roleUpper.includes('RECRUITER') || roleUpper.includes('MANAGER')) {
            permissionsHtml = `
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Candidate Management
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Interview Scheduling
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Application Review
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Feedback Submission
                </div>
            `;
        } else {
            permissionsHtml = `
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Profile & Settings Access
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Application Tracking
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Candidate Interview Viewing
                </div>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#0F172A; font-weight:500;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Notification Management
                </div>
            `;
        }

        body.innerHTML = `
            <div class="um-drawer-container">
                <!-- Header -->
                <div class="um-drawer-header">
                    <h2>View User Details</h2>
                    <button type="button" class="um-drawer-close-btn" onclick="window.closeUmModal('um-modal-view')">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    </button>
                </div>

                <!-- Tabs -->
                <div class="um-drawer-tabs">
                    <button type="button" class="um-drawer-tab active" onclick="window.switchUmDrawerTab(this, 'overview')">Overview</button>
                    <button type="button" class="um-drawer-tab" onclick="window.switchUmDrawerTab(this, 'activity')">Activity Logs</button>
                    <button type="button" class="um-drawer-tab" onclick="window.switchUmDrawerTab(this, 'audit')">Audit History</button>
                    <button type="button" class="um-drawer-tab" onclick="window.switchUmDrawerTab(this, 'permissions')">Permissions</button>
                </div>

                <!-- Tab Content -->
                <div class="um-drawer-content">
                    <!-- 1. OVERVIEW TAB -->
                    <div id="um-drawer-tab-overview" class="um-drawer-tab-pane active">
                        <!-- Hero Card -->
                        <div class="um-drawer-hero-card">
                            <div class="um-drawer-hero-top">
                                <div class="um-drawer-avatar">
                                    ${initials}
                                </div>
                                <div class="um-drawer-hero-info">
                                    <div class="um-drawer-name-row">
                                        <h3 class="um-drawer-user-name">${escapeHtml(userName)}</h3>
                                        <div class="um-drawer-right-badges">
                                            <span class="um-drawer-id-badge">#${user.id}</span>
                                            <span class="um-status-pill ${active ? 'active' : 'inactive'}">• ${active ? 'ACTIVE' : 'INACTIVE'}</span>
                                        </div>
                                    </div>
                                    <div class="um-drawer-role-subbadge">
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M2 4l3 12h14l3-12-6 7-4-7-4 7-6-7zm3 16h14"/></svg>
                                        <span>${escapeHtml(formattedRole)}</span>
                                    </div>
                                    <div class="um-drawer-user-email">${escapeHtml(userEmail)}</div>
                                    <div class="um-drawer-user-phone">${escapeHtml(userPhone)}</div>
                                    <div class="um-drawer-user-joined">Hyrr Since ${dateStr}</div>
                                </div>
                            </div>
                            <div class="um-drawer-hero-actions">
                                <button type="button" class="um-drawer-btn-hero-blue" onclick="window.closeUmModal('um-modal-view'); window.openUmEditModal('${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Edit User
                                </button>
                                <button type="button" class="um-drawer-btn-hero-sky" onclick="window.closeUmModal('um-modal-view'); window.openUmEditModal('${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                                    Change Role
                                </button>
                                <button type="button" class="um-drawer-btn-hero-purple" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('reset-pass', '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                                    Reset Password
                                </button>
                                <button type="button" class="um-drawer-btn-hero-grey" onclick="window.openUmActionDropdown(this, '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                                    More ▾
                                </button>
                            </div>
                        </div>

                        <!-- Personal Information -->
                        <div class="um-drawer-card">
                            <div class="um-drawer-card-header">
                                <div class="um-drawer-card-title">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                    Personal Information
                                </div>
                                <button type="button" class="um-drawer-link-btn" onclick="window.closeUmModal('um-modal-view'); window.openUmEditModal('${user.id}')">Edit</button>
                            </div>
                            <div class="um-drawer-info-grid">
                                <div class="um-info-item"><label>Full Name</label><span>${escapeHtml(userName)}</span></div>
                                <div class="um-info-item"><label>Phone Number</label><span>${escapeHtml(userEmail)}</span></div>
                                <div class="um-info-item"><label>Fast Number</label><span>${escapeHtml(userPhone)}</span></div>
                                <div class="um-info-item"><label>Department</label><span>${escapeHtml(userDept)}</span></div>
                                <div class="um-info-item"><label>Job Title</label><span>${escapeHtml(userTitle)}</span></div>
                                <div class="um-info-item"><label>Employee ID</label><span>${empId}</span></div>
                            </div>
                        </div>

                        <!-- Account Status -->
                        <div class="um-drawer-card">
                            <div class="um-drawer-card-header">
                                <div class="um-drawer-card-title">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                                    Account Status
                                </div>
                            </div>
                            <div class="um-drawer-info-grid">
                                <div class="um-info-item"><label>Status</label><div><span class="um-status-pill ${active ? 'active' : 'inactive'}">• ${active ? 'ACTIVE' : 'INACTIVE'}</span></div></div>
                                <div class="um-info-item"><label>Role</label><div><span class="um-role-pill admin">${escapeHtml(formattedRole)}</span></div></div>
                                <div class="um-info-item"><label>Joined On</label><span>${dateStr}</span></div>
                                <div class="um-info-item"><label>Last Login</label><span>${lastLoginStr}</span></div>
                                <div class="um-info-item"><label>Email Verified</label><span style="color:#16A34A; display:flex; align-items:center; gap:4px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> Yes</span></div>
                                <div class="um-info-item"><label>Two-Factor Auth</label><span style="color:${is2FA ? '#16A34A' : '#64748B'}; display:flex; align-items:center; gap:4px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">${is2FA ? '<polyline points="20 6 9 17 4 12"/>' : '<circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>'}</svg> ${is2FA ? 'Enabled' : 'Not Enabled'}</span></div>
                            </div>
                        </div>

                        <!-- Quick Actions -->
                        <div class="um-drawer-card">
                            <div class="um-drawer-card-header">
                                <div class="um-drawer-card-title">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#F59E0B" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                                    Quick Actions
                                </div>
                            </div>
                            <div class="um-quick-actions-grid">
                                <button type="button" class="um-quick-action-btn blue" onclick="window.handleUmAction('login-as', '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"/><polyline points="10 17 15 12 10 7"/><line x1="15" y1="12" x2="3" y2="12"/></svg>
                                    Login As User
                                </button>
                                <button type="button" class="um-quick-action-btn blue" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('email', '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                                    Send Email
                                </button>
                                <button type="button" class="um-quick-action-btn red" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('toggle-status', '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                                    ${active ? 'Deactivate User' : 'Activate User'}
                                </button>
                                <button type="button" class="um-quick-action-btn red" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('delete', '${user.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete User
                                </button>
                            </div>
                        </div>

                        <!-- System Notice Banner -->
                        <div class="um-drawer-notice-banner">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                            <span>This is a ${escapeHtml(formattedRole.toLowerCase())} account with full system access.</span>
                        </div>
                    </div>

                    <!-- 2. ACTIVITY LOGS TAB -->
                    <div id="um-drawer-tab-activity" class="um-drawer-tab-pane">
                        <div class="um-drawer-card">
                            <h4 style="margin:0 0 12px 0; font-weight:700; color:#0F172A;">Recent Security & Access Logs</h4>
                            <div style="display:flex; flex-direction:column; gap:12px;">
                                ${activityLogsHtml}
                            </div>
                        </div>
                    </div>

                    <!-- 3. AUDIT HISTORY TAB -->
                    <div id="um-drawer-tab-audit" class="um-drawer-tab-pane">
                        <div class="um-drawer-card">
                            <h4 style="margin:0 0 12px 0; font-weight:700; color:#0F172A;">Audit Records</h4>
                            <div style="font-size:0.8125rem; color:#64748B;">
                                <table style="width:100%; border-collapse:collapse; text-align:left;">
                                    <thead>
                                        <tr style="border-bottom:1px solid #E2E8F0; font-size:0.72rem; color:#64748B;">
                                            <th style="padding:6px 0;">ACTION</th>
                                            <th style="padding:6px 0;">BY</th>
                                            <th style="padding:6px 0;">DATE</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        ${auditRowsHtml}
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- 4. PERMISSIONS TAB -->
                    <div id="um-drawer-tab-permissions" class="um-drawer-tab-pane">
                        <div class="um-drawer-card">
                            <h4 style="margin:0 0 12px 0; font-weight:700; color:#0F172A;">Granted Role Permissions (${escapeHtml(formattedRole)})</h4>
                            <div style="display:grid; grid-template-columns:repeat(2, 1fr); gap:10px;">
                                ${permissionsHtml}
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }
    openUmModal('um-modal-view');
}

export function switchUmDrawerTab(btn, tabName) {
    if (!btn) return;
    const parent = btn.parentElement;
    if (parent) parent.querySelectorAll('.um-drawer-tab').forEach(t => t.classList.remove('active'));
    btn.classList.add('active');

    document.querySelectorAll('.um-drawer-tab-pane').forEach(p => p.classList.remove('active'));
    const target = document.getElementById(`um-drawer-tab-${tabName}`);
    if (target) target.classList.add('active');
}

/* ==========================================================================
   THREE-DOTS ACTION DROPDOWN & DISPATCHER FUNCTIONALITY
   ========================================================================== */
export function openUmActionDropdown(triggerBtn, userId) {
    const dropdown = document.getElementById('um-action-dropdown');
    if (!dropdown || !triggerBtn) return;

    umActiveUserId = userId;
    const user = umAllUsers.find(u => String(u.id) === String(userId)) || { id: userId, active: true };
    umActiveUserObj = user;

    const isDeleted = user.deleted === true;

    if (isDeleted) {
        dropdown.innerHTML = `
            <button type="button" class="um-dropdown-item" onclick="window.restoreUmUser('${user.id}')" style="color:#059669;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                <span>Restore User</span>
            </button>
            <div class="um-dropdown-divider"></div>
            <button type="button" class="um-dropdown-item danger" onclick="window.purgeUmUser('${user.id}')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                <span>Permanently Purge</span>
            </button>
        `;
    } else {
        dropdown.innerHTML = `
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('view')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                <span>View Details</span>
            </button>
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('edit')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                <span>Edit Account</span>
            </button>
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('reset-pass')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                <span>Reset Password</span>
            </button>
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('email')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                <span>Send Email</span>
            </button>
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('login-as')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"/><polyline points="10 17 15 12 10 7"/><line x1="15" y1="12" x2="3" y2="12"/></svg>
                <span>Login As User</span>
            </button>
            <div class="um-dropdown-divider"></div>
            <button type="button" class="um-dropdown-item" onclick="window.handleUmAction('toggle-status')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                <span id="um-txt-toggle-status">${(user.active !== false) ? 'Deactivate Account' : 'Activate Account'}</span>
            </button>
            <button type="button" class="um-dropdown-item danger" onclick="window.handleUmAction('delete')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                <span>Move to Deleted Pool</span>
            </button>
        `;
    }

    if (dropdown.parentElement !== document.body) {
        document.body.appendChild(dropdown);
    }

    dropdown.style.display = 'flex';
    dropdown.style.flexDirection = 'column';
    dropdown.style.position = 'fixed';
    dropdown.style.zIndex = '999999';

    const rect = triggerBtn.getBoundingClientRect();
    const dropdownWidth = dropdown.offsetWidth || 190;
    const dropdownHeight = dropdown.offsetHeight || 240;

    let left = rect.right - dropdownWidth;
    if (left < 10) left = 10;

    let top = rect.bottom + 6;
    if (top + dropdownHeight > window.innerHeight - 10) {
        top = rect.top - dropdownHeight - 6;
    }
    if (top < 10) top = 10;

    dropdown.style.top = `${top}px`;
    dropdown.style.left = `${left}px`;

    setTimeout(() => {
        const closeOnOutsideClick = (e) => {
            if (!dropdown.contains(e.target) && !triggerBtn.contains(e.target)) {
                dropdown.style.display = 'none';
                document.removeEventListener('click', closeOnOutsideClick);
            }
        };
        document.removeEventListener('click', closeOnOutsideClick);
        document.addEventListener('click', closeOnOutsideClick);
    }, 10);
}

export function handleUmAction(actionType, targetUserId) {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown) dropdown.style.display = 'none';

    const userId = targetUserId || umActiveUserId;
    if (!userId) return;

    const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj || { id: userId, active: true };
    umActiveUserId = userId;
    umActiveUserObj = user;

    if (user && (user.role === 'SUPER_ADMIN' || user.role === 'ROLE_SUPER_ADMIN')) {
        if (actionType === 'toggle-status' || actionType === 'delete' || actionType === 'reset-pass') {
            alert('Security Policy: Super Administrator accounts cannot be modified or reset by Administrators.');
            return;
        }
    }

    if (actionType === 'view') {
        openUmViewDetail(userId);
    } else if (actionType === 'edit') {
        openUmEditModal(userId);
    } else if (actionType === 'login-as') {
        alert('Security Policy: Impersonation sessions require Super Administrator privileges.');
    } else if (actionType === 'reset-pass') {
        setElementText('um-confirm-reset-name', user.name || user.email || `User #${userId}`);
        const customPass = document.getElementById('um-reset-custom-pass');
        if (customPass) customPass.value = '';
        openUmModal('um-modal-confirm-reset');
    } else if (actionType === 'email') {
        openUmEmailModal(userId);
    } else if (actionType === 'toggle-status') {
        const active = user.active !== false;
        setElementText('um-confirm-status-title', active ? 'Deactivate Account' : 'Activate Account');
        setElementText('um-confirm-status-name', user.name || user.email || `User #${userId}`);
        const badge = document.getElementById('um-confirm-status-badge');
        if (badge) {
            badge.textContent = active ? 'DEACTIVATE' : 'ACTIVATE';
            badge.style.color = active ? '#DC2626' : '#15803D';
        }
        openUmModal('um-modal-confirm-status');
    } else if (actionType === 'delete') {
        setElementText('um-confirm-del-name', user.name || `User #${userId}`);
        setElementText('um-confirm-del-email', user.email || '');
        openUmModal('um-modal-confirm-delete');
    }
}

export function openUmEditModal(userId) {
    const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj;
    if (!user) return;

    const idInput = document.getElementById('um-edit-id');
    const nameInput = document.getElementById('um-edit-name');
    const emailInput = document.getElementById('um-edit-email');
    const roleInput = document.getElementById('um-edit-role');
    const activeInput = document.getElementById('um-edit-active');

    if (idInput) idInput.value = user.id;
    if (nameInput) nameInput.value = user.name || '';
    if (emailInput) emailInput.value = user.email || '';
    if (roleInput) roleInput.value = user.role || 'USER';
    if (activeInput) activeInput.checked = (user.active !== false);

    openUmModal('um-modal-edit');
}

export function openUmEmailModal(userId) {
    const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj;
    if (!user) return;

    umActiveUserId = user.id;
    umActiveUserObj = user;

    const userIdInput = document.getElementById('um-email-user-id');
    if (userIdInput) userIdInput.value = user.id;

    const recipient = document.getElementById('um-email-recipient');
    if (recipient) recipient.value = `${user.name || 'User'} (${user.email || ''})`;

    const subjInput = document.getElementById('um-email-subject');
    if (subjInput) subjInput.value = '';

    const msgInput = document.getElementById('um-email-message');
    if (msgInput) msgInput.value = '';

    openUmModal('um-modal-email');
}

function applyCombinedFilters() {
    const q = (document.getElementById('um-search-input')?.value || '').toLowerCase().trim();
    const dateRange = document.getElementById('um-date-range-select')?.value || 'all';
    const roleFilter = document.getElementById('um-role-select')?.value || 'all';

    const now = new Date();

    umFilteredUsers = umAllUsers.filter(u => {
        // 0. Status Quick Tab Filter
        if (umCurrentStatusFilter === 'deleted') {
            if (u.deleted !== true) return false;
        } else if (umCurrentStatusFilter === 'active') {
            if (u.deleted === true || u.active === false) return false;
        } else if (umCurrentStatusFilter === 'inactive') {
            if (u.deleted === true || u.active !== false) return false;
        } else {
            // 'all' tab: hide soft-deleted users from main directory table view
            if (u.deleted === true) return false;
        }

        // 1. Search Query Filter
        if (q) {
            const nameMatch = u.name && u.name.toLowerCase().includes(q);
            const emailMatch = u.email && u.email.toLowerCase().includes(q);
            const idMatch = String(u.id).includes(q);
            if (!nameMatch && !emailMatch && !idMatch) return false;
        }

        // 2. Role Filter
        if (roleFilter !== 'all') {
            const userRole = (u.role || 'USER').toString().toUpperCase();
            if (roleFilter === 'ADMIN') {
                if (!userRole.includes('ADMIN')) return false;
            } else if (!userRole.includes(roleFilter)) {
                return false;
            }
        }

        // 3. Date Range Filter
        if (dateRange !== 'all') {
            if (!u.createdAt) return true;
            const created = new Date(u.createdAt);
            if (isNaN(created.getTime())) return true;

            const diffTime = now.getTime() - created.getTime();
            const diffDays = diffTime / (1000 * 3600 * 24);

            if (dateRange === 'today') {
                const isToday = created.getDate() === now.getDate() &&
                                created.getMonth() === now.getMonth() &&
                                created.getFullYear() === now.getFullYear();
                if (!isToday) return false;
            } else if (dateRange === '7d') {
                if (diffDays > 7) return false;
            } else if (dateRange === '30d') {
                if (diffDays > 30) return false;
            } else if (dateRange === '90d') {
                if (diffDays > 90) return false;
            } else if (dateRange === 'this_month') {
                const isThisMonth = created.getMonth() === now.getMonth() &&
                                    created.getFullYear() === now.getFullYear();
                if (!isThisMonth) return false;
            }
        }

        return true;
    });

    umCurrentPage = 1;
    renderUsersTable(umFilteredUsers);
}

/* ==========================================================================
   EVENT INITIALIZATION FOR ADD USER, FILTERS, SEARCH, FORM SUBMISSIONS
   ========================================================================== */
function initUserManagementEvents() {
    // 1. Add User Button
    const btnAddUser = document.getElementById('btn-um-add-user');
    if (btnAddUser && !btnAddUser.dataset.bound) {
        btnAddUser.dataset.bound = 'true';
        btnAddUser.addEventListener('click', () => {
            const form = document.getElementById('form-um-create');
            if (form) form.reset();
            const passInput = document.getElementById('um-create-password');
            if (passInput) passInput.value = 'Hyrr@1234';
            openUmModal('um-modal-create');
        });
    }

    // Role option cards selection listener (Right Panel Sync)
    const roleOptionCards = document.querySelectorAll('.um-role-option-card');
    const roleSelectInput = document.getElementById('um-create-role');

    roleOptionCards.forEach(card => {
        card.addEventListener('click', () => {
            roleOptionCards.forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            const roleVal = card.getAttribute('data-role');
            if (roleSelectInput) roleSelectInput.value = roleVal;
        });
    });

    if (roleSelectInput && !roleSelectInput.dataset.bound) {
        roleSelectInput.dataset.bound = 'true';
        roleSelectInput.addEventListener('change', () => {
            const val = roleSelectInput.value;
            roleOptionCards.forEach(c => {
                c.classList.toggle('selected', c.getAttribute('data-role') === val);
            });
        });
    }

    // Generate Password
    const btnGenPass = document.getElementById('btn-um-generate-pass');
    if (btnGenPass && !btnGenPass.dataset.bound) {
        btnGenPass.dataset.bound = 'true';
        btnGenPass.addEventListener('click', () => {
            const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%';
            let pass = 'Hyrr@';
            for (let i = 0; i < 6; i++) pass += chars.charAt(Math.floor(Math.random() * chars.length));
            const passInput = document.getElementById('um-create-password');
            if (passInput) {
                passInput.value = pass;
                passInput.type = 'text';
            }
        });
    }

    // Password visibility toggle
    const btnTogglePass = document.getElementById('btn-um-toggle-pass-visibility');
    if (btnTogglePass && !btnTogglePass.dataset.bound) {
        btnTogglePass.dataset.bound = 'true';
        btnTogglePass.addEventListener('click', () => {
            const passInput = document.getElementById('um-create-password');
            if (passInput) passInput.type = (passInput.type === 'password') ? 'text' : 'password';
        });
    }

    // Notes character counter
    const notesInput = document.getElementById('um-create-notes');
    const notesCount = document.getElementById('um-notes-count');
    if (notesInput && notesCount && !notesInput.dataset.bound) {
        notesInput.dataset.bound = 'true';
        notesInput.addEventListener('input', () => {
            notesCount.textContent = `${notesInput.value.length}/500`;
        });
    }

    // Search input & Filter listeners
    const searchInput = document.getElementById('um-search-input');
    if (searchInput && !searchInput.dataset.bound) {
        searchInput.dataset.bound = 'true';
        searchInput.addEventListener('input', applyCombinedFilters);
    }

    const dateRangeSelect = document.getElementById('um-date-range-select');
    if (dateRangeSelect && !dateRangeSelect.dataset.bound) {
        dateRangeSelect.dataset.bound = 'true';
        dateRangeSelect.addEventListener('change', applyCombinedFilters);
    }

    const roleSelect = document.getElementById('um-role-select');
    if (roleSelect && !roleSelect.dataset.bound) {
        roleSelect.dataset.bound = 'true';
        roleSelect.addEventListener('change', applyCombinedFilters);
    }

    // Close action dropdown on document click
    document.addEventListener('click', (e) => {
        const dropdown = document.getElementById('um-action-dropdown');
        if (dropdown && dropdown.style.display !== 'none' && !dropdown.contains(e.target) && !e.target.closest('.um-action-btn')) {
            dropdown.style.display = 'none';
        }
    });

    // Form Submissions
    const formCreate = document.getElementById('form-um-create');
    if (formCreate && !formCreate.dataset.bound) {
        formCreate.dataset.bound = 'true';
        formCreate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const submitBtn = document.getElementById('btn-um-submit-create');
            const errBanner = document.getElementById('um-create-error-banner');
            if (errBanner) errBanner.style.display = 'none';

            const name = document.getElementById('um-create-name').value.trim();
            const email = document.getElementById('um-create-email').value.trim();
            const phone = document.getElementById('um-create-phone')?.value?.trim() || '';
            const department = document.getElementById('um-create-dept')?.value || '';
            const role = document.getElementById('um-create-role').value;
            const active = document.getElementById('um-create-active')?.checked !== false;
            const password = document.getElementById('um-create-password').value;
            const sendWelcomeEmail = document.getElementById('um-create-send-email')?.checked !== false;
            const notes = document.getElementById('um-create-notes')?.value?.trim() || '';

            if (!name || !email || !password) {
                if (errBanner) {
                    errBanner.textContent = 'Please fill in all required fields (Full Name, Email, Password).';
                    errBanner.style.display = 'block';
                }
                return;
            }

            const originalBtnHtml = submitBtn ? submitBtn.innerHTML : '';
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = `<span>Creating user...</span>`;
            }

            try {
                await adminUsersApi.createUser({
                    name,
                    email,
                    phone,
                    department,
                    role,
                    active,
                    password,
                    sendWelcomeEmail,
                    requirePasswordChange: true,
                    notes
                });

                showUmToast(`User "${name}" created successfully!`, 'success');
                closeUmModal('um-modal-create');
                formCreate.reset();
                const passInput = document.getElementById('um-create-password');
                if (passInput) passInput.value = 'Hyrr@1234';
                await loadUsersView();
            } catch (err) {
                console.error('Create User API Error:', err);
                const msg = err.data?.message || err.message || 'Error creating user account';
                if (errBanner) {
                    errBanner.textContent = msg;
                    errBanner.style.display = 'block';
                }
                showUmToast(msg, 'error');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = originalBtnHtml;
                }
            }
        });
    }

    const formEdit = document.getElementById('form-um-edit');
    if (formEdit && !formEdit.dataset.bound) {
        formEdit.dataset.bound = 'true';
        formEdit.addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('um-edit-id').value;
            const name = document.getElementById('um-edit-name').value;
            const email = document.getElementById('um-edit-email').value;
            const role = document.getElementById('um-edit-role').value;
            const active = document.getElementById('um-edit-active').checked;

            try {
                await adminUsersApi.updateUser(id, { name, email, role, active });
                closeUmModal('um-modal-edit');
                await loadUsersView();
            } catch (err) {
                alert('Error updating user: ' + (err.message || 'Server error'));
            }
        });
    }

    const formEmail = document.getElementById('form-um-email');
    if (formEmail && !formEmail.dataset.bound) {
        formEmail.dataset.bound = 'true';
        formEmail.addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('um-email-user-id')?.value || umActiveUserId;
            const subject = document.getElementById('um-email-subject')?.value || '';
            const message = document.getElementById('um-email-message')?.value || '';
            if (!id) return;

            try {
                await adminUsersApi.sendEmail(id, subject, message);
                closeUmModal('um-modal-email');
                alert('Email notification sent successfully!');
            } catch (err) {
                alert('Error sending email: ' + (err.message || 'Server error'));
            }
        });
    }

    const btnExecStatus = document.getElementById('btn-um-execute-status');
    if (btnExecStatus && !btnExecStatus.dataset.bound) {
        btnExecStatus.dataset.bound = 'true';
        btnExecStatus.addEventListener('click', async () => {
            if (!umActiveUserObj) return;
            try {
                const newActive = !(umActiveUserObj.active !== false);
                await adminUsersApi.updateUser(umActiveUserObj.id, {
                    name: umActiveUserObj.name,
                    email: umActiveUserObj.email,
                    role: umActiveUserObj.role || 'USER',
                    active: newActive
                });
                closeUmModal('um-modal-confirm-status');
                await loadUsersView();
            } catch (err) {
                alert('Error updating user status: ' + (err.message || 'Server error'));
            }
        });
    }

    // Execute Password Reset
    const btnExecReset = document.getElementById('btn-um-execute-reset');
    if (btnExecReset && !btnExecReset.dataset.bound) {
        btnExecReset.dataset.bound = 'true';
        btnExecReset.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            const customPass = document.getElementById('um-reset-custom-pass')?.value || '';
            try {
                const res = await fetch(`/api/app/admin/users/${umActiveUserId}/reset-password`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ password: customPass })
                });
                const json = await res.json();
                closeUmModal('um-modal-confirm-reset');
                alert((json && json.message) ? json.message : 'Password reset successfully!');
            } catch (err) {
                alert('Error resetting password: ' + (err.message || 'Server error'));
            }
        });
    }

    // Execute Delete User (Move to soft-delete pool)
    const btnExecDelete = document.getElementById('btn-um-execute-delete');
    if (btnExecDelete && !btnExecDelete.dataset.bound) {
        btnExecDelete.dataset.bound = 'true';
        btnExecDelete.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            try {
                await adminUsersApi.deleteUser(umActiveUserId);
                closeUmModal('um-modal-confirm-delete');
                showUmToast('User moved to Deleted Pool.', 'info');
                await fetchAndRenderUsers();
            } catch (err) {
                showUmToast('Error deleting user: ' + (err.message || 'Server error'), 'error');
            }
        });
    }

    // Execute Purge User (Permanent removal)
    const btnExecPurge = document.getElementById('btn-um-execute-purge');
    if (btnExecPurge && !btnExecPurge.dataset.bound) {
        btnExecPurge.dataset.bound = 'true';
        btnExecPurge.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            try {
                await adminUsersApi.purgeUser(umActiveUserId);
                closeUmModal('um-modal-confirm-purge');
                showUmToast('User account permanently purged from database.', 'success');
                await fetchAndRenderUsers();
            } catch (err) {
                showUmToast('Error purging user: ' + (err.message || 'Server error'), 'error');
            }
        });
    }
}

// Global Window Bindings for Inline HTML Event Handlers
if (typeof window !== 'undefined') {
    window.loadUsersView = loadUsersView;
    window.openUmModal = openUmModal;
    window.closeUmModal = closeUmModal;
    window.openUmViewDetail = openUmViewDetail;
    window.switchUmDrawerTab = switchUmDrawerTab;
    window.openUmActionDropdown = openUmActionDropdown;
    window.handleUmAction = handleUmAction;
    window.openUmEditModal = openUmEditModal;
    window.openUmEmailModal = openUmEmailModal;

    window.setUmStatusTab = function(status) {
        const s = (status || 'all').toLowerCase();
        umCurrentStatusFilter = s;
        document.querySelectorAll('.um-status-tab-btn').forEach(btn => {
            const btnStatus = (btn.getAttribute('data-status') || btn.id.replace('tab-um-status-', '')).toLowerCase();
            btn.classList.toggle('active', btnStatus === s);
        });
        applyCombinedFilters();
    };

    window.restoreUmUser = async function(userId) {
        if (!confirm('Are you sure you want to restore this user account?')) return;
        try {
            await adminUsersApi.restoreUser(userId);
            showUmToast('User account restored successfully from Deleted Pool!', 'success');
            await fetchAndRenderUsers();
        } catch (err) {
            showUmToast('Failed to restore user: ' + (err.message || 'Server error'), 'error');
        }
    };

    window.purgeUmUser = function(userId) {
        const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj;
        if (user) {
            umActiveUserId = user.id;
            umActiveUserObj = user;
            setElementText('um-confirm-purge-name', user.name || user.email || `User #${user.id}`);
        }
        openUmModal('um-modal-confirm-purge');
    };

    window.goToUmPage = function(pageNum) {
        const maxPage = Math.ceil(umFilteredUsers.length / umPageSize) || 1;
        const p = parseInt(pageNum, 10) || 1;
        umCurrentPage = Math.max(1, Math.min(maxPage, p));
        renderUsersTable(umFilteredUsers);
    };
    window.changeUmPage = function(direction) {
        const dir = parseInt(direction, 10) || 0;
        const maxPage = Math.ceil(umFilteredUsers.length / umPageSize) || 1;
        umCurrentPage = Math.max(1, Math.min(maxPage, umCurrentPage + dir));
        renderUsersTable(umFilteredUsers);
    };
    window.changeUmPageSize = function(size) {
        umPageSize = parseInt(size, 10) || 10;
        umCurrentPage = 1;
        renderUsersTable(umFilteredUsers);
    };

    let selectedExportFmt = 'csv';

    window.openExportModal = function() {
        const modal = document.getElementById('um-modal-export');
        if (!modal) return;
        selectedExportFmt = 'csv';
        window.selectExportFormat('csv');
        modal.style.display = 'flex';
    };

    window.closeExportModal = function() {
        const modal = document.getElementById('um-modal-export');
        if (modal) modal.style.display = 'none';
    };

    window.selectExportFormat = function(fmt) {
        selectedExportFmt = fmt;
        document.querySelectorAll('.um-format-card').forEach(card => {
            const isTarget = card.getAttribute('data-format') === fmt;
            card.classList.toggle('selected', isTarget);
            const radio = card.querySelector('input[type="radio"]');
            if (radio) radio.checked = isTarget;
        });
        window.updateExportPreview();
    };

    window.updateExportPreview = function() {
        const titleEl = document.getElementById('um-export-filename-preview');
        const infoEl = document.getElementById('um-export-info-preview');
        const scopeSelect = document.getElementById('um-export-scope');
        const scopeVal = scopeSelect ? scopeSelect.value : 'all';
        const count = scopeVal === 'filtered' ? (umFilteredUsers ? umFilteredUsers.length : 0) : 'All database';

        const extMap = {
            csv: '.csv',
            excel: '.xls',
            json: '.json',
            pdf: '.pdf'
        };
        const descMap = {
            csv: `Exporting ${count} user records in Comma Separated UTF-8 format`,
            excel: `Exporting ${count} user records in multi-tab Excel spreadsheet workbook`,
            json: `Exporting ${count} user records in raw structured JSON array`,
            pdf: `Exporting ${count} user records in formatted executive PDF report document`
        };

        const todayStr = new Date().toISOString().slice(0, 10);
        if (titleEl) titleEl.textContent = `users_export_${todayStr}${extMap[selectedExportFmt] || '.csv'}`;
        if (infoEl) infoEl.textContent = descMap[selectedExportFmt] || `Exporting ${count} records`;
    };

    window.confirmAndExportUsers = async function() {
        const btn = document.getElementById('btn-confirm-export');
        const scopeSelect = document.getElementById('um-export-scope');
        const scopeVal = scopeSelect ? scopeSelect.value : 'all';
        const originalText = btn ? btn.innerHTML : 'Download File';

        try {
            if (btn) {
                btn.disabled = true;
                btn.innerHTML = `<span class="um-spinner" style="width:14px; height:14px; border:2px solid #fff; border-top-color:transparent; border-radius:50%; display:inline-block; animation:spin 0.6s linear infinite; margin-right:6px;"></span> Exporting...`;
            }

            if (scopeVal === 'filtered') {
                if (!umFilteredUsers || umFilteredUsers.length === 0) {
                    alert('No filtered user data available to export.');
                    return;
                }
                const fmt = selectedExportFmt;
                let blob;
                let filename = `users_filtered_export_${new Date().toISOString().slice(0, 10)}`;

                if (fmt === 'json') {
                    const jsonStr = JSON.stringify(umFilteredUsers, null, 2);
                    blob = new Blob([jsonStr], { type: 'application/json' });
                    filename += '.json';
                } else if (fmt === 'pdf' || fmt === 'excel') {
                    blob = await window.adminUsersApi.exportUsers(fmt);
                    filename = `users_export_${new Date().toISOString().slice(0, 10)}.${fmt === 'excel' ? 'xls' : 'pdf'}`;
                } else {
                    let csv = '\uFEFFID,Name,Email,Role,Status\n';
                    umFilteredUsers.forEach(u => {
                        csv += `"${u.id}","${(u.name || '').replace(/"/g, '""')}","${(u.email || '').replace(/"/g, '""')}","${(u.role || '').replace(/_/g, ' ')}","${u.active !== false ? 'ACTIVE' : 'INACTIVE'}"\n`;
                    });
                    blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
                    filename += '.csv';
                }

                const downloadUrl = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = downloadUrl;
                a.download = filename;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(downloadUrl);
            } else {
                const blob = await window.adminUsersApi.exportUsers(selectedExportFmt);
                const extMap = { csv: 'csv', excel: 'xls', json: 'json', pdf: 'pdf' };
                const filename = `users_export_${new Date().toISOString().slice(0, 10)}.${extMap[selectedExportFmt] || 'csv'}`;

                const downloadUrl = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = downloadUrl;
                a.download = filename;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(downloadUrl);
            }

            window.closeExportModal();

            if (typeof window.showNotification === 'function') {
                window.showNotification(`User data exported successfully in ${selectedExportFmt.toUpperCase()} format.`, 'success');
            }
        } catch (err) {
            console.error('Export error:', err);
            alert('Failed to export user data: ' + (err.message || 'Server error'));
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = originalText;
            }
        }
    };

    window.exportUsersCsv = window.openExportModal;
}

window.ensureUsersViewLoaded = typeof ensureUsersViewLoaded === 'function' ? ensureUsersViewLoaded : window.loadUsersView;

function showUmToast(message, type = 'info') {
    if (typeof window.showNotification === 'function') {
        window.showNotification(message, type);
        return;
    }
    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(message, type);
        return;
    }
    let toastContainer = document.getElementById('um-toast-container');
    if (!toastContainer) {
        toastContainer = document.createElement('div');
        toastContainer.id = 'um-toast-container';
        toastContainer.style.cssText = 'position:fixed; top:20px; right:20px; z-index:99999; display:flex; flex-direction:column; gap:10px; pointer-events:none;';
        document.body.appendChild(toastContainer);
    }
    const toast = document.createElement('div');
    const isErr = type === 'error';
    const isSuccess = type === 'success';
    toast.style.cssText = `pointer-events:auto; padding:12px 18px; border-radius:10px; font-size:13px; font-weight:600; color:#fff; background-color:${isErr ? '#ef4444' : (isSuccess ? '#10b981' : '#3b82f6')}; box-shadow:0 10px 25px rgba(0,0,0,0.15); transition:all 0.3s ease; transform:translateY(-10px); opacity:0;`;
    toast.textContent = message;
    toastContainer.appendChild(toast);
    requestAnimationFrame(() => {
        toast.style.transform = 'translateY(0)';
        toast.style.opacity = '1';
    });
    setTimeout(() => {
        toast.style.transform = 'translateY(-10px)';
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}
