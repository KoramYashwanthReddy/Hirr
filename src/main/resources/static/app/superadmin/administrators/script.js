/**
 * HYRR Super Admin - Administrators Feature Script
 * Feature Location: static/app/superadmin/administrators/script.js
 */
let allAdminsList = [];
let filteredAdminsList = [];
let activeTab = 'all';
let isSelectionModeActive = false;
let selectedAdminIds = new Set();
let roleDistributionChartInstance = null;

document.addEventListener('DOMContentLoaded', async () => {
    loadUserProfile();
    await loadAdminsData();
    await loadRecentActivity();
    bindEvents();
});

function loadUserProfile() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const user = JSON.parse(userStr);
            const nameEl = document.querySelector('.sa-user-name');
            const emailEl = document.querySelector('.sa-user-role');
            const avatarEl = document.querySelector('.sa-user-avatar');

            if (nameEl && user.fullName) nameEl.textContent = user.fullName;
            if (emailEl && user.email) emailEl.textContent = user.email;
            if (avatarEl && (user.fullName || user.username)) {
                const initials = (user.fullName || user.username).split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                avatarEl.textContent = initials;
            }
        }
    } catch (e) { }
}

async function loadAdminsData() {
    const tbody = document.getElementById('admin-table-body');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2rem; color:#64748B;">Loading administrators...</td></tr>`;
    }

    let fetched = null;
    if (window.AdministratorsAPI) {
        try {
            const res = await window.AdministratorsAPI.fetchAdministrators();
            if (Array.isArray(res)) fetched = res;
            else if (res && Array.isArray(res.content)) fetched = res.content;
            else if (res && res.data && Array.isArray(res.data.content)) fetched = res.data.content;
        } catch (e) {
            console.warn('API fetch warning:', e);
        }
    }

    if (fetched && Array.isArray(fetched) && fetched.length > 0) {
        allAdminsList = fetched.map((item, idx) => ({
            id: item.id || (idx + 1),
            name: item.name || item.fullName || 'Admin User',
            email: item.email || '',
            role: (item.role || 'ADMIN').toString().replace('ROLE_', ''),
            status: (item.active !== false && item.status !== 'SUSPENDED' && item.status !== 'INACTIVE') ? 'ACTIVE' : (item.status || 'INACTIVE'),
            lastLogin: item.lastLogin || null,
            createdAt: item.createdAt || new Date().toISOString()
        }));
    } else {
        allAdminsList = [
            {
                id: 1,
                name: 'Koram suguna',
                email: 'koramsuguna@gmail.com',
                role: 'MODERATOR',
                status: 'ACTIVE',
                lastLogin: null,
                createdAt: '2026-09-07T19:40:00Z',
                scope: ['Content Moderation', 'Flagged Reports', 'User Notes']
            },
            {
                id: 2,
                name: 'System Super Admin',
                email: 'superadmin@hyrrapp.com',
                role: 'SUPER_ADMIN',
                status: 'ACTIVE',
                lastLogin: 'ACTIVE_NOW',
                createdAt: '2026-09-04T22:21:00Z',
                scope: ['Full Root Access (Unrestricted)']
            },
            {
                id: 3,
                name: 'Alex Rivera',
                email: 'alex.rivera@hyrrapp.com',
                role: 'ADMIN',
                status: 'ACTIVE',
                lastLogin: '2026-09-28T16:30:00Z',
                createdAt: '2026-08-15T09:12:00Z',
                scope: ['Companies', 'Verification Center', 'Billing']
            },
            {
                id: 4,
                name: 'Sarah Jenkins',
                email: 'sarah.j@hyrrapp.com',
                role: 'MODERATOR',
                status: 'PENDING',
                lastLogin: null,
                createdAt: '2026-09-28T14:15:00Z',
                scope: ['Job Posts Moderation', 'User Compliance']
            }
        ];
    }

    applyFilters();
}

function applyFilters() {
    const searchVal = (document.getElementById('admin-search-input')?.value || document.getElementById('global-search-input')?.value || '').toLowerCase().trim();
    const roleVal = document.getElementById('filter-role-select')?.value || '';
    const statusVal = document.getElementById('filter-status-select')?.value || '';
    const sortVal = document.getElementById('filter-sort-select')?.value || 'newest';

    filteredAdminsList = allAdminsList.filter(admin => {
        // Tab Filter
        if (activeTab === 'active' && admin.status !== 'ACTIVE') return false;
        if (activeTab === 'inactive' && admin.status === 'ACTIVE') return false;

        // Search Filter
        if (searchVal) {
            const matchName = admin.name.toLowerCase().includes(searchVal);
            const matchEmail = admin.email.toLowerCase().includes(searchVal);
            const matchRole = admin.role.toLowerCase().includes(searchVal);
            if (!matchName && !matchEmail && !matchRole) return false;
        }

        // Role Select Filter
        if (roleVal && admin.role !== roleVal) return false;

        // Status Select Filter
        if (statusVal && admin.status !== statusVal) return false;

        return true;
    });

    // Sorting
    if (sortVal === 'newest') {
        filteredAdminsList.sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));
    } else if (sortVal === 'oldest') {
        filteredAdminsList.sort((a, b) => new Date(a.createdAt) - new Date(b.createdAt));
    } else if (sortVal === 'name') {
        filteredAdminsList.sort((a, b) => a.name.localeCompare(b.name));
    }

    renderTable();
    updateMetricsAndChart();
}

window.currentAdminViewMode = 'grid';

window.switchAdminViewMode = function(mode) {
    window.currentAdminViewMode = mode;
    const gridContainer = document.getElementById('admin-cards-grid-container');
    const tableWrapper = document.getElementById('admin-table-wrapper');
    const btnGrid = document.getElementById('btn-view-grid');
    const btnList = document.getElementById('btn-view-list');

    if (mode === 'grid') {
        if (gridContainer) gridContainer.classList.remove('hidden');
        if (tableWrapper) tableWrapper.classList.add('hidden');
        if (btnGrid) { btnGrid.style.background = '#EFF6FF'; btnGrid.style.color = '#2563EB'; }
        if (btnList) { btnList.style.background = 'transparent'; btnList.style.color = '#64748B'; }
    } else {
        if (gridContainer) gridContainer.classList.add('hidden');
        if (tableWrapper) tableWrapper.classList.remove('hidden');
        if (btnGrid) { btnGrid.style.background = 'transparent'; btnGrid.style.color = '#64748B'; }
        if (btnList) { btnList.style.background = '#EFF6FF'; btnList.style.color = '#2563EB'; }
    }
};

function renderTable() {
    const gridContainer = document.getElementById('admin-cards-grid-container');
    const tbody = document.getElementById('admin-table-body');
    const footerText = document.getElementById('showing-admins-text');
    const table = document.getElementById('admins-main-table');

    if (table) {
        if (isSelectionModeActive) table.classList.add('selection-mode-active');
        else table.classList.remove('selection-mode-active');
    }

    if (filteredAdminsList.length === 0) {
        if (gridContainer) {
            gridContainer.innerHTML = `<div style="grid-column:1/-1; text-align:center; padding:3rem; color:#64748B; background:#FFFFFF; border:1px solid #E2E8F0; border-radius:12px;">No administrators match the specified filters.</div>`;
        }
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2rem; color:#64748B;">No administrators match the specified filters.</td></tr>`;
        }
        if (footerText) footerText.textContent = `Showing 0 of ${allAdminsList.length} administrators`;
        return;
    }

    // 1. Render Cards Grid View
    if (gridContainer) {
        gridContainer.innerHTML = filteredAdminsList.map(admin => {
            const initials = getInitials(admin.name);
            
            // Status Badge
            let statusBadgeHtml = `<span class="sa-badge-status-active"><span style="font-size:0.5rem;">●</span> Active</span>`;
            if (admin.status === 'PENDING') {
                statusBadgeHtml = `<span class="sa-badge-status-pending"><span style="font-size:0.5rem;">●</span> Invited (Pending)</span>`;
            } else if (admin.status === 'INACTIVE' || admin.status === 'SUSPENDED') {
                statusBadgeHtml = `<span class="sa-status-pill-red"><span style="font-size:0.5rem;">●</span> Inactive</span>`;
            }

            // Role Badge
            let roleBadgeClass = 'sa-badge-role-admin';
            if (admin.role === 'SUPER_ADMIN') roleBadgeClass = 'sa-badge-role-superadmin';
            else if (admin.role === 'MODERATOR') roleBadgeClass = 'sa-badge-role-moderator';

            // Last Login
            let lastLoginHtml = `<span class="sa-meta-col-val muted">Never</span>`;
            if (admin.lastLogin === 'ACTIVE_NOW') {
                lastLoginHtml = `<span class="sa-meta-col-val active-now">● Active Now</span>`;
            } else if (admin.status === 'PENDING') {
                lastLoginHtml = `<span class="sa-meta-col-val muted">Pending Acceptance</span>`;
            } else if (admin.lastLogin) {
                lastLoginHtml = `<span class="sa-meta-col-val">${formatDate(admin.lastLogin)}</span>`;
            }

            // Scope Pills
            let scopePillsHtml = '';
            if (admin.role === 'SUPER_ADMIN' || (admin.scope && admin.scope.includes('Full Root Access (Unrestricted)'))) {
                scopePillsHtml = `<span class="sa-scope-pill root-access"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg> Full Root Access (Unrestricted)</span>`;
            } else if (admin.scope && Array.isArray(admin.scope)) {
                scopePillsHtml = admin.scope.map(s => `<span class="sa-scope-pill">${escapeHtml(s)}</span>`).join('');
            } else {
                scopePillsHtml = `<span class="sa-scope-pill">Platform Controls</span>`;
            }

            // Footer Action Buttons
            let footerBtnsHtml = `
                <div class="sa-card-btn-group">
                    <button class="sa-card-btn-outline" onclick="openEditModal(${admin.id})">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Edit
                    </button>
                    <button class="sa-card-btn-outline" onclick="openPermissionsModal(${admin.id})">Permissions</button>
                </div>
            `;
            if (admin.status === 'PENDING') {
                footerBtnsHtml = `
                    <div class="sa-card-btn-group">
                        <button class="sa-card-btn-blue" onclick="resendAdminInvite(${admin.id})">Resend Invite</button>
                        <button class="sa-card-btn-revoke" onclick="revokeAdminInvite(${admin.id})">Revoke</button>
                    </div>
                `;
            }

            const dateLabel = admin.status === 'PENDING' ? 'Invited Date' : 'Created Date';

            return `
                <div class="sa-admin-card-item">
                    <div>
                        <div class="sa-admin-card-header">
                            <div class="sa-admin-card-user">
                                <div class="sa-admin-card-avatar">${initials}</div>
                                <div class="sa-admin-card-name-wrap">
                                    <div class="sa-admin-card-name-row">
                                        <span class="sa-admin-card-name">${escapeHtml(admin.name)}</span>
                                        ${statusBadgeHtml}
                                    </div>
                                    <span class="sa-admin-card-email">${escapeHtml(admin.email)}</span>
                                </div>
                            </div>
                            <span class="${roleBadgeClass}">${escapeHtml(admin.role)}</span>
                        </div>

                        <div class="sa-admin-card-meta-grid">
                            <div>
                                <div class="sa-meta-col-lbl">${dateLabel}</div>
                                <div class="sa-meta-col-val">${formatDateTime(admin.createdAt)}</div>
                            </div>
                            <div>
                                <div class="sa-meta-col-lbl">Last Login</div>
                                ${lastLoginHtml}
                            </div>
                        </div>

                        <div class="sa-admin-card-scope-wrap">
                            <div class="sa-scope-lbl">Assigned Scope</div>
                            <div class="sa-scope-pills-flex">
                                ${scopePillsHtml}
                            </div>
                        </div>
                    </div>

                    <div class="sa-admin-card-footer">
                        ${footerBtnsHtml}
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleRowContextMenu(event, ${admin.id})" title="More Actions">...</button>
                            <div id="row-context-menu-${admin.id}" class="sa-action-dropdown-menu hidden">
                                <div class="sa-dropdown-item" onclick="viewAdminDetails(${admin.id})">View Details</div>
                                <div class="sa-dropdown-item" onclick="openEditModal(${admin.id})">Edit Details</div>
                                <div class="sa-dropdown-item" onclick="resetAdminPassword(${admin.id})">Reset Password</div>
                                <div class="sa-dropdown-divider"></div>
                                <div class="sa-dropdown-item danger" onclick="deleteAdminItem(${admin.id})">Delete Account</div>
                            </div>
                        </div>
                    </div>
                </div>
            `;
        }).join('');
    }

    // 2. Render Table View
    if (tbody) {
        const bgColors = ['#0F172A', '#7C3AED', '#2563EB', '#059669', '#DC2626'];
        tbody.innerHTML = filteredAdminsList.map((admin, idx) => {
            const initials = getInitials(admin.name);
            const bgColor = bgColors[idx % bgColors.length];
            const isChecked = selectedAdminIds.has(admin.id) || selectedAdminIds.has(String(admin.id)) || selectedAdminIds.has(Number(admin.id));

            let roleBadgeClass = 'role-admin';
            if (admin.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
            else if (admin.role === 'MODERATOR') roleBadgeClass = 'role-moderator';

            const statusHtml = admin.status === 'ACTIVE'
                ? `<span class="sa-status-pill-green"><span style="font-size:0.6rem;">●</span> Active</span>`
                : (admin.status === 'PENDING'
                    ? `<span class="sa-badge-status-pending"><span style="font-size:0.5rem;">●</span> Invited (Pending)</span>`
                    : `<span class="sa-status-pill-red"><span style="font-size:0.6rem;">●</span> Inactive</span>`);

            return `
                <tr class="${isChecked ? 'sa-row-selected' : ''}">
                    <td class="sa-col-checkbox"><input type="checkbox" class="sa-row-check" data-id="${admin.id}" ${isChecked ? 'checked' : ''} style="cursor:pointer;"></td>
                    <td style="font-weight:500; color:#64748B;">${idx + 1}</td>
                    <td>
                        <div class="sa-user-cell-flex">
                            <div class="sa-user-avatar-circle" style="background:${bgColor};">${initials}</div>
                            <div class="sa-user-name-meta">
                                <span class="sa-user-display-name">${escapeHtml(admin.name)}</span>
                                <span class="sa-user-display-email">${escapeHtml(admin.email)}</span>
                            </div>
                        </div>
                    </td>
                    <td><span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(admin.role)}</span></td>
                    <td>${statusHtml}</td>
                    <td style="color:#64748B;">${admin.lastLogin === 'ACTIVE_NOW' ? 'Active Now' : (admin.lastLogin ? formatDate(admin.lastLogin) : 'Never')}</td>
                    <td style="color:#64748B;">${formatDateTime(admin.createdAt)}</td>
                    <td style="text-align:right;">
                        <div style="display:inline-flex; gap:6px; align-items:center;">
                            <button class="sa-action-btn-edit" onclick="openEditModal(${admin.id})" title="Edit Details">Edit</button>
                            <button class="sa-action-btn-more" onclick="toggleRowContextMenu(event, ${admin.id})" title="More Actions">...</button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    }

    if (footerText) {
        footerText.textContent = `Showing 1 to ${filteredAdminsList.length} of ${allAdminsList.length} administrators`;
    }

    updateSelectionUI();
}

function updateMetricsAndChart() {
    const total = allAdminsList.length;
    const active = allAdminsList.filter(a => a.status === 'ACTIVE').length;
    const inactive = total - active;

    setVal('val-total-admins', total);
    setVal('val-active-admins', active);
    setVal('val-inactive-admins', inactive);
    setVal('val-security-alerts', 0);

    const tabActiveEl = document.querySelector('.sa-admin-tab-item[data-tab="active"]');
    const tabInactiveEl = document.querySelector('.sa-admin-tab-item[data-tab="inactive"]');
    if (tabActiveEl) tabActiveEl.textContent = `Active (${active})`;
    if (tabInactiveEl) tabInactiveEl.textContent = `Inactive (${inactive})`;

    const superAdminCount = allAdminsList.filter(a => a.role === 'SUPER_ADMIN').length;
    const adminCount = allAdminsList.filter(a => a.role === 'ADMIN').length;
    const moderatorCount = allAdminsList.filter(a => a.role === 'MODERATOR').length;

    const saPct = total > 0 ? Math.round((superAdminCount / total) * 100) : 0;
    const adPct = total > 0 ? Math.round((adminCount / total) * 100) : 0;
    const moPct = total > 0 ? Math.round((moderatorCount / total) * 100) : 0;

    setVal('lbl-role-total', total);
    setVal('lbl-role-total-pill', `${total} Admins Total`);
    setVal('lbl-superadmin-count', `${superAdminCount} (${saPct}%)`);
    setVal('lbl-admin-count', `${adminCount} (${adPct}%)`);
    setVal('lbl-moderator-count', `${moderatorCount} (${moPct}%)`);

    const barSa = document.getElementById('bar-superadmin-pct');
    const barAd = document.getElementById('bar-admin-pct');
    const barMo = document.getElementById('bar-moderator-pct');
    if (barSa) barSa.style.width = `${saPct}%`;
    if (barAd) barAd.style.width = `${adPct}%`;
    if (barMo) barMo.style.width = `${moPct}%`;

    // Render Doughnut Chart
    const canvas = document.getElementById('roleDistributionChart');
    if (!canvas) return;

    if (roleDistributionChartInstance) {
        roleDistributionChartInstance.destroy();
    }

    roleDistributionChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['SUPER_ADMIN', 'ADMIN', 'MODERATOR'],
            datasets: [{
                data: [superAdminCount, adminCount, moderatorCount],
                backgroundColor: ['#EF4444', '#2563EB', '#7C3AED'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            responsive: false,
            maintainAspectRatio: false,
            cutout: '76%',
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    titleFont: { size: 12, weight: '600' },
                    bodyFont: { size: 11 },
                    padding: 8,
                    cornerRadius: 6
                }
            }
        }
    });
}

async function loadRecentActivity() {
    const timeline = document.getElementById('admin-recent-activity-timeline');
    if (!timeline) return;

    let logs = [];
    if (window.AdministratorsAPI && window.AdministratorsAPI.fetchRecentActivity) {
        logs = await window.AdministratorsAPI.fetchRecentActivity();
    }

    if (Array.isArray(logs) && logs.length > 0) {
        timeline.innerHTML = logs.slice(0, 5).map(log => {
            const title = formatActionTitle(log.action, log.details);
            const actor = log.actorEmail || 'System Super Admin';
            const timeStr = formatDateTime(log.timestamp || log.createdAt);
            const iconConfig = getActionIconConfig(log.action);

            return `
                <div class="sa-activity-item">
                    <div class="sa-activity-icon-circle" style="background:${iconConfig.bg}; color:${iconConfig.color};">
                        ${iconConfig.svg}
                    </div>
                    <div class="sa-activity-meta">
                        <span class="sa-activity-title">${escapeHtml(title)}</span>
                        <span class="sa-activity-sub">${escapeHtml(actor)} • ${timeStr}</span>
                    </div>
                </div>
            `;
        }).join('');
    } else if (allAdminsList.length > 0) {
        const activityItems = allAdminsList.slice(0, 4).map((admin, idx) => {
            const timeStr = formatDateTime(admin.createdAt);
            if (idx === 0) {
                return {
                    title: `Administrator ${admin.name} created`,
                    sub: `System Super Admin • ${timeStr}`,
                    bg: '#ECFDF5', color: '#059669',
                    svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg>`
                };
            } else if (idx === 1) {
                return {
                    title: `Role assigned (${admin.role})`,
                    sub: `${admin.name} • ${timeStr}`,
                    bg: '#F3E8FF', color: '#7C3AED',
                    svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg>`
                };
            } else {
                return {
                    title: `Administrator ${admin.name} activated`,
                    sub: `System Super Admin • ${timeStr}`,
                    bg: '#ECFDF5', color: '#059669',
                    svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>`
                };
            }
        });

        timeline.innerHTML = activityItems.map(item => `
            <div class="sa-activity-item">
                <div class="sa-activity-icon-circle" style="background:${item.bg}; color:${item.color};">
                    ${item.svg}
                </div>
                <div class="sa-activity-meta">
                    <span class="sa-activity-title">${escapeHtml(item.title)}</span>
                    <span class="sa-activity-sub">${escapeHtml(item.sub)}</span>
                </div>
            </div>
        `).join('');
    }
}

function formatActionTitle(action, details) {
    if (!action) return 'Administrator action logged';
    const act = action.toUpperCase();
    if (act === 'ADMIN_CREATED') return 'Administrator created';
    if (act === 'ADMIN_ENABLED') return 'Administrator activated';
    if (act === 'ADMIN_DISABLED') return 'Administrator deactivated';
    if (act === 'ADMIN_ROLE_REMOVED') return 'Role demoted / removed';
    if (act === 'USER_UPDATED') return 'Administrator details updated';
    if (act === 'USER_CREATED') return 'Account created';
    if (details) return details;
    return action.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
}

function getActionIconConfig(action) {
    const act = (action || '').toUpperCase();
    if (act.includes('CREATE')) {
        return {
            bg: '#ECFDF5', color: '#059669',
            svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg>`
        };
    }
    if (act.includes('UPDATE') || act.includes('ROLE')) {
        return {
            bg: '#EFF6FF', color: '#2563EB',
            svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>`
        };
    }
    if (act.includes('ENABLE') || act.includes('ACTIVATE')) {
        return {
            bg: '#ECFDF5', color: '#059669',
            svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>`
        };
    }
    return {
        bg: '#F3E8FF', color: '#7C3AED',
        svg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg>`
    };
}

/* ==========================================================================
   Selection Mode & Checkbox Logic
   ========================================================================== */
function toggleSelectionMode(forceState) {
    if (typeof forceState === 'boolean') {
        isSelectionModeActive = forceState;
    } else {
        isSelectionModeActive = !isSelectionModeActive;
    }

    const table = document.getElementById('admins-main-table');
    const bulkBar = document.getElementById('sa-bulk-actions-bar');
    const toggleBtn = document.getElementById('btn-toggle-select-mode');
    const lblSelect = document.getElementById('lbl-select-mode');

    if (isSelectionModeActive) {
        if (table) table.classList.add('selection-mode-active');
        if (bulkBar) bulkBar.classList.remove('hidden');
        if (toggleBtn) toggleBtn.classList.add('active');
        if (lblSelect) lblSelect.textContent = 'Selection Active';
    } else {
        if (table) table.classList.remove('selection-mode-active');
        if (bulkBar) bulkBar.classList.add('hidden');
        if (toggleBtn) toggleBtn.classList.remove('active');
        if (lblSelect) lblSelect.textContent = 'Select Items';
        selectedAdminIds.clear();
    }

    updateSelectionUI();
}
window.toggleSelectionMode = toggleSelectionMode;

function updateSelectionUI() {
    const checkAll = document.getElementById('check-all-admins');
    const countBadge = document.getElementById('bulk-selected-count');
    const totalCount = filteredAdminsList.length;
    const selectedCount = selectedAdminIds.size;

    // Check header checkbox state
    if (checkAll) {
        if (totalCount > 0 && selectedCount === totalCount) {
            checkAll.checked = true;
            checkAll.indeterminate = false;
        } else if (selectedCount > 0) {
            checkAll.checked = false;
            checkAll.indeterminate = true;
        } else {
            checkAll.checked = false;
            checkAll.indeterminate = false;
        }
    }

    if (countBadge) {
        countBadge.textContent = `${selectedCount} of ${totalCount} selected`;
    }

    // Enable/disable bulk buttons
    const bulkButtons = ['btn-bulk-activate', 'btn-bulk-deactivate', 'btn-bulk-role', 'btn-bulk-delete', 'btn-bulk-export'];
    bulkButtons.forEach(btnId => {
        const btn = document.getElementById(btnId);
        if (btn) btn.disabled = (selectedCount === 0);
    });

    // Update row checkboxes & row highlight class
    const tbody = document.getElementById('admin-table-body');
    if (tbody) {
        const rows = tbody.querySelectorAll('tr');
        rows.forEach(row => {
            const rowCheck = row.querySelector('.sa-row-check');
            if (rowCheck) {
                const id = rowCheck.dataset.id;
                const isChecked = selectedAdminIds.has(Number(id)) || selectedAdminIds.has(String(id));
                rowCheck.checked = isChecked;
                if (isChecked) row.classList.add('sa-row-selected');
                else row.classList.remove('sa-row-selected');
            }
        });
    }
}

/* ==========================================================================
   Bulk Actions Implementation
   ========================================================================== */
async function handleBulkActivate() {
    if (selectedAdminIds.size === 0) return;
    const ids = Array.from(selectedAdminIds);
    let count = 0;
    for (const id of ids) {
        try {
            if (window.AdministratorsAPI) {
                await window.AdministratorsAPI.toggleAdminStatus(id, 'ACTIVE');
                count++;
            }
        } catch (e) {
            console.error('Bulk activate error:', e);
        }
    }
    showToast(`Activated ${count} administrator(s)`, 'success');
    selectedAdminIds.clear();
    await loadAdminsData();
    await loadRecentActivity();
}

async function handleBulkDeactivate() {
    if (selectedAdminIds.size === 0) return;
    const ids = Array.from(selectedAdminIds);
    let count = 0;
    for (const id of ids) {
        try {
            if (window.AdministratorsAPI) {
                await window.AdministratorsAPI.toggleAdminStatus(id, 'INACTIVE');
                count++;
            }
        } catch (e) {
            console.error('Bulk deactivate error:', e);
        }
    }
    showToast(`Deactivated ${count} administrator(s)`, 'warning');
    selectedAdminIds.clear();
    await loadAdminsData();
    await loadRecentActivity();
}

async function handleBulkDelete() {
    if (selectedAdminIds.size === 0) return;
    const count = selectedAdminIds.size;
    if (!confirm(`Are you sure you want to permanently delete ${count} selected administrator(s)?`)) return;

    const ids = Array.from(selectedAdminIds);
    let deletedCount = 0;
    for (const id of ids) {
        try {
            if (window.AdministratorsAPI) {
                await window.AdministratorsAPI.deleteAdmin(id);
                deletedCount++;
            }
        } catch (e) {
            console.error('Bulk delete error:', e);
        }
    }
    showToast(`Deleted ${deletedCount} administrator(s)`, 'error');
    selectedAdminIds.clear();
    await loadAdminsData();
    await loadRecentActivity();
}

function handleBulkExport() {
    openExportModal();
}

window.handleBulkChangeRole = async function (newRole) {
    closeAllDropdowns();
    if (selectedAdminIds.size === 0) return;

    const ids = Array.from(selectedAdminIds);
    let count = 0;
    for (const id of ids) {
        const admin = allAdminsList.find(a => String(a.id) === String(id));
        if (admin) {
            try {
                if (window.AdministratorsAPI) {
                    await window.AdministratorsAPI.updateAdministrator(id, {
                        name: admin.name,
                        email: admin.email,
                        role: newRole,
                        active: admin.status === 'ACTIVE'
                    });
                    count++;
                }
            } catch (e) {
                console.error('Bulk role change error:', e);
            }
        }
    }

    showToast(`Updated role to ${newRole} for ${count} administrator(s)`, 'success');
    selectedAdminIds.clear();
    await loadAdminsData();
    await loadRecentActivity();
};

/* ==========================================================================
   Centered Executive Export Modal & Multi-Format Download Functions
   ========================================================================== */
let selectedExportFormat = 'csv';

window.openExportModal = function () {
    closeAllDropdowns();
    const modal = document.getElementById('export-modal-backdrop');
    if (!modal) return;

    const dataToExport = selectedAdminIds.size > 0
        ? allAdminsList.filter(a => selectedAdminIds.has(a.id) || selectedAdminIds.has(String(a.id)) || selectedAdminIds.has(Number(a.id)))
        : (filteredAdminsList.length > 0 ? filteredAdminsList : allAdminsList);

    const recordsCountEl = document.getElementById('export-meta-records-count');
    const filtersEl = document.getElementById('export-meta-filters');

    if (recordsCountEl) recordsCountEl.textContent = `${dataToExport.length} Record(s)`;
    if (filtersEl) {
        const roleVal = document.getElementById('filter-role-select')?.value || 'All Roles';
        const statusVal = document.getElementById('filter-status-select')?.value || 'All Status';
        filtersEl.textContent = `${roleVal} • ${statusVal}${selectedAdminIds.size > 0 ? ' (Selected Only)' : ''}`;
    }

    // Reset progress container
    const progressContainer = document.getElementById('sa-modal-download-progress');
    if (progressContainer) progressContainer.classList.add('hidden');

    const fillEl = document.getElementById('modal-download-progress-fill');
    if (fillEl) fillEl.style.width = '0%';

    const confirmBtn = document.getElementById('btn-confirm-export-download');
    if (confirmBtn) {
        confirmBtn.disabled = false;
        confirmBtn.innerHTML = `
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            <span>Confirm & Download</span>
        `;
    }

    // Default select CSV format
    selectExportFormatCard('csv');

    modal.classList.remove('hidden');
    modal.classList.add('show', 'active');
};

window.closeExportModal = function () {
    const modal = document.getElementById('export-modal-backdrop');
    if (modal) {
        modal.classList.add('hidden');
        modal.classList.remove('show', 'active');
    }
};

window.selectExportFormatCard = function (format) {
    selectedExportFormat = format;
    const cards = document.querySelectorAll('.sa-export-card');
    cards.forEach(card => {
        if (card.dataset.format === format) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });
};

window.openConfirmDialog = function () {
    closeExportModal();

    const dialog = document.getElementById('export-confirm-dialog-backdrop');
    if (!dialog) return;

    const dataToExport = selectedAdminIds.size > 0
        ? allAdminsList.filter(a => selectedAdminIds.has(a.id) || selectedAdminIds.has(String(a.id)) || selectedAdminIds.has(Number(a.id)))
        : (filteredAdminsList.length > 0 ? filteredAdminsList : allAdminsList);

    const recordCount = dataToExport ? dataToExport.length : 0;
    const format = selectedExportFormat || 'csv';

    let formatLabel = 'CSV Document (.csv)';
    let formatBadge = 'CSV Document (.csv)';
    let iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>';
    let ringBg = '#ECFDF5';

    if (format === 'excel') {
        formatLabel = 'Excel Spreadsheet (.xls)';
        formatBadge = 'Excel Spreadsheet (.xls)';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#137333" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><line x1="3" y1="9" x2="21" y2="9"/><line x1="3" y1="15" x2="21" y2="15"/><line x1="9" y1="3" x2="9" y2="21"/><line x1="15" y1="3" x2="15" y2="21"/></svg>';
        ringBg = '#E6F4EA';
    } else if (format === 'json') {
        formatLabel = 'JSON Dataset (.json)';
        formatBadge = 'JSON Dataset (.json)';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>';
        ringBg = '#EFF6FF';
    } else if (format === 'pdf') {
        formatLabel = 'Print / PDF Document';
        formatBadge = 'Print / PDF Summary';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><path d="M6 9V2h12v7"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8"/></svg>';
        ringBg = '#FEF2F2';
    }

    const titleSub = document.getElementById('sa-confirm-dialog-sub');
    const badgeEl = document.getElementById('sa-confirm-format-badge');
    const countEl = document.getElementById('sa-confirm-count-val');
    const scopeEl = document.getElementById('sa-confirm-scope-val');
    const iconRing = document.getElementById('sa-confirm-format-icon');

    if (titleSub) titleSub.textContent = `Are you sure you want to download ${recordCount} record(s) as ${formatLabel}?`;
    if (badgeEl) badgeEl.textContent = formatBadge;
    if (countEl) countEl.textContent = `${recordCount} Record(s)`;
    if (scopeEl) scopeEl.textContent = `${activeTab === 'all' ? 'All Roles' : activeTab.toUpperCase()} • All Statuses`;

    if (iconRing) {
        iconRing.style.background = ringBg;
        iconRing.innerHTML = iconHtml;
    }

    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    if (promptStep) promptStep.classList.remove('hidden');
    if (animStep) animStep.classList.add('hidden');

    dialog.classList.remove('hidden');
    dialog.classList.add('show', 'active');
};

window.closeConfirmDialog = function () {
    const dialog = document.getElementById('export-confirm-dialog-backdrop');
    if (dialog) {
        dialog.classList.add('hidden');
        dialog.classList.remove('show', 'active');
    }
};

window.startAnimatedDownload = function () {
    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    const fillEl = document.getElementById('sa-anim-progress-fill');
    const pctEl = document.getElementById('sa-anim-progress-pct');
    const titleEl = document.getElementById('sa-anim-status-title');
    const subEl = document.getElementById('sa-anim-status-sub');
    const spinnerRing = document.getElementById('sa-anim-ring-spinner');
    const checkSvg = document.getElementById('sa-anim-check-svg');

    if (promptStep) promptStep.classList.add('hidden');
    if (animStep) animStep.classList.remove('hidden');

    if (spinnerRing) spinnerRing.classList.remove('hidden');
    if (checkSvg) checkSvg.classList.add('hidden');

    let percent = 0;
    const formatName = (selectedExportFormat || 'CSV').toUpperCase();

    if (titleEl) titleEl.textContent = `Preparing ${formatName} Export...`;
    if (subEl) subEl.textContent = `Compiling dataset columns...`;

    const interval = setInterval(() => {
        percent += 10;
        if (fillEl) fillEl.style.width = `${percent}%`;
        if (pctEl) pctEl.textContent = `${percent}%`;

        if (percent === 30 && subEl) subEl.textContent = `Formatting records for ${formatName}...`;
        if (percent === 70 && subEl) subEl.textContent = `Finalizing report payload...`;

        if (percent >= 100) {
            clearInterval(interval);
            if (titleEl) titleEl.textContent = `Export Downloaded Successfully!`;
            if (subEl) subEl.textContent = `${formatName} file downloaded to computer.`;
            if (spinnerRing) spinnerRing.classList.add('hidden');
            if (checkSvg) checkSvg.classList.remove('hidden');

            setTimeout(() => {
                exportDataAsFormat(selectedExportFormat || 'csv');
                setTimeout(() => {
                    closeConfirmDialog();
                }, 500);
            }, 300);
        }
    }, 90);
};

window.exportDataAsFormat = function (format) {
    closeAllDropdowns();

    const dataToExport = selectedAdminIds.size > 0
        ? allAdminsList.filter(a => selectedAdminIds.has(a.id) || selectedAdminIds.has(String(a.id)) || selectedAdminIds.has(Number(a.id)))
        : (filteredAdminsList.length > 0 ? filteredAdminsList : allAdminsList);

    if (!dataToExport || dataToExport.length === 0) {
        showToast('No administrator records available to export', 'warning');
        return;
    }

    const now = new Date();
    const formattedExportDate = now.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }) + ', ' +
        now.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: true });

    let exportedByStr = "System Super Admin (superadmin@hyrrapp.com)";
    let currentActorName = "System Super Admin";
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const u = JSON.parse(userStr);
            if (u.fullName && u.email) {
                exportedByStr = `${u.fullName} (${u.email})`;
                currentActorName = u.fullName;
            } else if (u.fullName) {
                currentActorName = u.fullName;
            }
        }
    } catch (e) { }

    const totalRecords = dataToExport.length;
    const activeCount = dataToExport.filter(a => a.status === 'ACTIVE' || a.active !== false).length;
    const inactiveCount = dataToExport.filter(a => a.status === 'INACTIVE').length;
    const suspendedCount = dataToExport.filter(a => a.status === 'SUSPENDED').length;

    const superAdminCount = dataToExport.filter(a => a.role === 'SUPER_ADMIN').length;
    const adminCount = dataToExport.filter(a => a.role === 'ADMIN').length;
    const moderatorCount = dataToExport.filter(a => a.role === 'MODERATOR').length;
    const viewerCount = dataToExport.filter(a => a.role === 'VIEWER').length;

    if (format === 'csv') {
        let csv = '\uFEFF'; // UTF-8 BOM for Microsoft Excel compatibility
        csv += `HirrApp,,,,,,,,,,Exported On,"${formattedExportDate}"\n`;
        csv += `Platform Administrators Export,,,,,,,,,,Exported By,"${exportedByStr}"\n`;
        csv += `"This file contains all platform administrators with their account details, roles, permissions, and security information.",,,,,,,,,,Total Records,"${totalRecords}"\n`;
        csv += `,,,,,,,,,,File Format,"CSV (UTF-8)"\n`;
        csv += `,,,,,,,,,,Application,"HirrApp Platform Control"\n\n`;

        csv += `#,"Administrator ID","Full Name","Email Address","Role","Status","Last Login","Created At","Created By","2FA Status","2FA Timeout","Session Timeout (Minutes)","Password Expiry (Days)","Failed Login Attempts","Permissions","Last Updated","Last Updated By"\n`;

        dataToExport.forEach((a, idx) => {
            const num = idx + 1;
            const adminId = `ADM-${String(a.id).padStart(3, '0')}`;
            const name = a.name || 'Admin User';
            const email = a.email || '';
            const role = a.role || 'ADMIN';
            const status = (a.status === 'ACTIVE' || a.active !== false) ? '● Active' : (a.status === 'SUSPENDED' ? '● Suspended' : '● Inactive');
            const lastLogin = a.lastLogin ? formatDateTimeCsv(a.lastLogin) : 'Never';
            const createdAt = formatDateTimeCsv(a.createdAt || '2026-09-04T22:21:00Z');
            const createdBy = a.createdBy || (role === 'SUPER_ADMIN' ? 'System' : 'System Super Admin');
            const twoFa = 'Enabled';
            const twoFaTimeout = '60';
            const sessionTimeout = '90';
            const pwdExpiry = '0';
            const failedAttempts = '0';

            let perms = 'Manage Administrators; Manage Companies; Manage Jobs & Applications';
            if (role === 'SUPER_ADMIN') perms = 'All Platform Permissions';
            else if (role === 'MODERATOR') perms = 'Moderation & Content Control; View Security Audit Logs';

            const lastUpdated = createdAt;
            const lastUpdatedBy = createdBy;

            csv += `"${num}","${adminId}","${escapeCsv(name)}","${escapeCsv(email)}","${role}","${status}","${lastLogin}","${createdAt}","${createdBy}","${twoFa}","${twoFaTimeout}","${sessionTimeout}","${pwdExpiry}","${failedAttempts}","${escapeCsv(perms)}","${lastUpdated}","${lastUpdatedBy}"\n`;
        });

        csv += `\nSummary,,,,Role Distribution,,,,Status Distribution\n\n`;
        csv += `Metric,,,Count,Role,,,Count,Status,,,Count\n`;
        csv += `"Total Administrators",,,"${totalRecords}",,"SUPER_ADMIN",,,"${superAdminCount}",,"● Active",,,"${activeCount}"\n`;
        csv += `"Active Administrators",,,"${activeCount}",,"ADMIN",,,"${adminCount}",,"● Inactive",,,"${inactiveCount}"\n`;
        csv += `"Inactive Administrators",,,"${inactiveCount}",,"MODERATOR",,,"${moderatorCount}",,"● Suspended",,,"${suspendedCount}"\n`;
        csv += `"Suspended Administrators",,,"${suspendedCount}",,"VIEWER",,,"${viewerCount}",,,\n`;

        const filename = `hirr-platform-administrators-${new Date().toISOString().slice(0, 10)}.csv`;
        triggerDownloadAnimation('CSV Document', filename, () => {
            downloadBlob(csv, filename, 'text/csv;charset=utf-8');
            showToast(`Exported ${totalRecords} administrator(s) as CSV`, 'success');
        });

    } else if (format === 'excel') {
        const dateStamp = now.toISOString().slice(0, 10);

        const rowsHtml = dataToExport.map((a, idx) => {
            const num = idx + 1;
            const adminId = `ADM-${String(a.id).padStart(3, '0')}`;
            const name = a.name || 'Admin User';
            const email = a.email || '';
            const role = a.role || 'ADMIN';
            const statusStr = (a.status === 'ACTIVE' || a.active !== false) ? 'Active' : (a.status === 'SUSPENDED' ? 'Suspended' : 'Inactive');
            const lastLogin = a.lastLogin ? formatDateTime(a.lastLogin) : 'Never';
            const createdAt = formatDateTime(a.createdAt || '2026-09-04T22:21:00Z');
            const createdBy = a.createdBy || (role === 'SUPER_ADMIN' ? 'System' : 'System Super Admin');

            let rolePill = `<span style="background-color:#EFF6FF; color:#2563EB; border:1px solid #BFDBFE; padding:3px 10px; border-radius:12px; font-weight:bold; font-size:10px;">ADMIN</span>`;
            if (role === 'SUPER_ADMIN') {
                rolePill = `<span style="background-color:#FEF2F2; color:#DC2626; border:1px solid #FCA5A5; padding:3px 10px; border-radius:12px; font-weight:bold; font-size:10px;">SUPER_ADMIN</span>`;
            } else if (role === 'MODERATOR') {
                rolePill = `<span style="background-color:#F3E8FF; color:#7C3AED; border:1px solid #DDD6FE; padding:3px 10px; border-radius:12px; font-weight:bold; font-size:10px;">MODERATOR</span>`;
            }

            let perms = 'Manage Administrators; Manage Companies; Manage Jobs & Applications';
            if (role === 'SUPER_ADMIN') perms = 'All Platform Permissions';
            else if (role === 'MODERATOR') perms = 'Moderation & Content Control; View Security Audit Logs';

            return `
                <tr>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;">${num}</td>
                    <td style="font-weight:bold; color:#0F172A; border:1px solid #E2E8F0; padding:8px; mso-number-format:'\\@';">${adminId}</td>
                    <td style="font-weight:bold; color:#0F172A; border:1px solid #E2E8F0; padding:8px;">${escapeHtml(name)}</td>
                    <td style="color:#475569; border:1px solid #E2E8F0; padding:8px;">${escapeHtml(email)}</td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;">${rolePill}</td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;"><span style="background-color:#ECFDF5; color:#059669; border:1px solid #A7F3D0; padding:3px 10px; border-radius:12px; font-weight:bold; font-size:10px;">● ${statusStr}</span></td>
                    <td style="border:1px solid #E2E8F0; padding:8px; mso-number-format:'\\@';">${lastLogin}</td>
                    <td style="border:1px solid #E2E8F0; padding:8px; mso-number-format:'\\@';">${createdAt}</td>
                    <td style="border:1px solid #E2E8F0; padding:8px;">${escapeHtml(createdBy)}</td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;"><span style="background-color:#ECFDF5; color:#059669; border:1px solid #A7F3D0; padding:3px 10px; border-radius:12px; font-weight:bold; font-size:10px;">Enabled</span></td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;">60</td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;">90</td>
                    <td style="text-align:center; border:1px solid #E2E8F0; padding:8px;">0</td>
                    <td style="border:1px solid #E2E8F0; padding:8px; font-size:10px;">${escapeHtml(perms)}</td>
                    <td style="border:1px solid #E2E8F0; padding:8px; mso-number-format:'\\@';">${createdAt}</td>
                    <td style="border:1px solid #E2E8F0; padding:8px;">${escapeHtml(createdBy)}</td>
                </tr>
            `;
        }).join('');

        const superAdminPct = totalRecords > 0 ? Math.round((superAdminCount / totalRecords) * 100) : 0;
        const adminPct = totalRecords > 0 ? Math.round((adminCount / totalRecords) * 100) : 0;
        const moderatorPct = totalRecords > 0 ? Math.round((moderatorCount / totalRecords) * 100) : 0;
        const activePct = totalRecords > 0 ? Math.round((activeCount / totalRecords) * 100) : 0;

        const excelDoc = `
            <html xmlns:v="urn:schemas-microsoft-com:vml"
                  xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:x="urn:schemas-microsoft-com:office:excel"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head>
                <meta http-equiv="Content-Type" content="text/html; charset=utf-8">
                <meta name="ProgId" content="Excel.Sheet">
                <!--[if gte mso 9]>
                <xml>
                 <x:ExcelWorkbook>
                  <x:ExcelWorksheets>
                   <x:ExcelWorksheet>
                    <x:Name>Administrators</x:Name>
                    <x:WorksheetOptions><x:DisplayGridlines/></x:WorksheetOptions>
                   </x:ExcelWorksheet>
                   <x:ExcelWorksheet>
                    <x:Name>Role Distribution</x:Name>
                    <x:WorksheetOptions><x:DisplayGridlines/></x:WorksheetOptions>
                   </x:ExcelWorksheet>
                   <x:ExcelWorksheet>
                    <x:Name>Status Distribution</x:Name>
                    <x:WorksheetOptions><x:DisplayGridlines/></x:WorksheetOptions>
                   </x:ExcelWorksheet>
                   <x:ExcelWorksheet>
                    <x:Name>Summary</x:Name>
                    <x:WorksheetOptions><x:DisplayGridlines/></x:WorksheetOptions>
                   </x:ExcelWorksheet>
                  </x:ExcelWorksheets>
                 </x:ExcelWorkbook>
                </xml>
                <![endif]-->
                <style>
                    body { font-family: 'Segoe UI', Arial, sans-serif; font-size: 11px; color: #1E293B; }
                    table { border-collapse: collapse; width: 100%; table-layout: auto; }
                    td, th { white-space: nowrap; mso-number-format: "\\@"; }
                    .header-title { font-size: 18px; font-weight: bold; color: #0F172A; }
                    .header-sub { font-size: 11px; color: #64748B; }
                    .meta-box { background-color: #F8FAFC; border: 1px solid #E2E8F0; padding: 10px; font-size: 11px; }
                    .meta-lbl { font-weight: bold; color: #64748B; }
                    .meta-val { font-weight: bold; color: #0F172A; }
                    .th-navy { background-color: #0F172A; color: #FFFFFF; font-weight: bold; font-size: 11px; padding: 10px; border: 1px solid #1E293B; text-align: left; }
                    .notes-bg { background-color: #EFF6FF; border: 1px solid #BFDBFE; padding: 12px; }
                </style>
            </head>
            <body>
                <!-- HEADER & METADATA -->
                <table>
                    <tr>
                        <td colspan="2" style="background:#0F172A; color:#FFF; font-weight:bold; font-size:20px; text-align:center; vertical-align:middle; width:50px; height:50px;">H</td>
                        <td colspan="8" style="padding-left:12px;">
                            <div class="header-title">HirrApp</div>
                            <div class="header-sub">Recruitment Platform</div>
                        </td>
                        <td colspan="6" class="meta-box" rowspan="3">
                            <table>
                                <tr><td class="meta-lbl">Generated On</td><td>:</td><td class="meta-val">${formattedExportDate}</td></tr>
                                <tr><td class="meta-lbl">Generated By</td><td>:</td><td class="meta-val">${escapeHtml(exportedByStr)}</td></tr>
                                <tr><td class="meta-lbl">Total Records</td><td>:</td><td class="meta-val">${totalRecords}</td></tr>
                                <tr><td class="meta-lbl">File Format</td><td>:</td><td class="meta-val">Excel (.xlsx)</td></tr>
                                <tr><td class="meta-lbl">Application</td><td>:</td><td class="meta-val">HirrApp Platform Control</td></tr>
                            </table>
                        </td>
                    </tr>
                    <tr>
                        <td colspan="10" style="padding-left:12px; padding-top:4px;">
                            <span style="font-size:16px; font-weight:bold; color:#0F172A;">Platform Administrators</span><br>
                            <span style="font-size:14px; font-weight:bold; color:#1E293B;">Export Report</span><br>
                            <span style="font-size:11px; color:#64748B;">Complete list of platform administrators with their account details, roles, permissions, and security information.</span>
                        </td>
                    </tr>
                </table>

                <br>

                <!-- TOP 4 METRIC CARDS -->
                <table>
                    <tr>
                        <td colspan="4" style="background:#EFF6FF; border:1px solid #BFDBFE; padding:12px;">
                            <span style="color:#64748B; font-weight:bold; font-size:11px;">Total Administrators</span><br>
                            <span style="font-size:20px; font-weight:bold; color:#0F172A;">${totalRecords}</span>
                        </td>
                        <td></td>
                        <td colspan="4" style="background:#ECFDF5; border:1px solid #A7F3D0; padding:12px;">
                            <span style="color:#64748B; font-weight:bold; font-size:11px;">Active Administrators</span><br>
                            <span style="font-size:20px; font-weight:bold; color:#0F172A;">${activeCount}</span>
                        </td>
                        <td></td>
                        <td colspan="4" style="background:#FFFBEB; border:1px solid #FDE68A; padding:12px;">
                            <span style="color:#64748B; font-weight:bold; font-size:11px;">Inactive Administrators</span><br>
                            <span style="font-size:20px; font-weight:bold; color:#0F172A;">${inactiveCount}</span>
                        </td>
                        <td></td>
                        <td colspan="3" style="background:#FEF2F2; border:1px solid #FCA5A5; padding:12px;">
                            <span style="color:#64748B; font-weight:bold; font-size:11px;">Suspended Administrators</span><br>
                            <span style="font-size:20px; font-weight:bold; color:#0F172A;">${suspendedCount}</span>
                        </td>
                    </tr>
                </table>

                <br>

                <!-- MAIN DATA TABLE -->
                <table>
                    <thead>
                        <tr>
                            <th class="th-navy">#</th>
                            <th class="th-navy">Administrator ID</th>
                            <th class="th-navy">Full Name</th>
                            <th class="th-navy">Email Address</th>
                            <th class="th-navy">Role</th>
                            <th class="th-navy">Status</th>
                            <th class="th-navy">Last Login</th>
                            <th class="th-navy">Created At</th>
                            <th class="th-navy">Created By</th>
                            <th class="th-navy">2FA Status</th>
                            <th class="th-navy">Session Timeout</th>
                            <th class="th-navy">Password Expiry (Days)</th>
                            <th class="th-navy">Failed Login Attempts</th>
                            <th class="th-navy">Permissions</th>
                            <th class="th-navy">Last Updated</th>
                            <th class="th-navy">Last Updated By</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${rowsHtml}
                    </tbody>
                </table>

                <br>

                <!-- BOTTOM WIDGETS -->
                <table>
                    <tr>
                        <td colspan="5" style="border:1px solid #E2E8F0; padding:12px; vertical-align:top;">
                            <strong style="font-size:12px; color:#0F172A;">🍰 Role Distribution</strong><br><br>
                            <table>
                                <tr><td><span style="color:#DC2626; font-weight:bold;">● SUPER_ADMIN</span></td><td style="text-align:right; font-weight:bold;">${superAdminCount} (${superAdminPct}%)</td></tr>
                                <tr><td><span style="color:#2563EB; font-weight:bold;">● ADMIN</span></td><td style="text-align:right; font-weight:bold;">${adminCount} (${adminPct}%)</td></tr>
                                <tr><td><span style="color:#7C3AED; font-weight:bold;">● MODERATOR</span></td><td style="text-align:right; font-weight:bold;">${moderatorCount} (${moderatorPct}%)</td></tr>
                                <tr><td><span style="color:#94A3B8; font-weight:bold;">● VIEWER</span></td><td style="text-align:right; font-weight:bold;">${viewerCount} (0%)</td></tr>
                            </table>
                        </td>
                        <td></td>
                        <td colspan="5" style="border:1px solid #E2E8F0; padding:12px; vertical-align:top;">
                            <strong style="font-size:12px; color:#0F172A;">🟢 Status Distribution</strong><br><br>
                            <table>
                                <tr><td><span style="color:#059669; font-weight:bold;">● Active</span></td><td style="text-align:right; font-weight:bold;">${activeCount} (${activePct}%)</td></tr>
                                <tr><td><span style="color:#D97706; font-weight:bold;">● Inactive</span></td><td style="text-align:right; font-weight:bold;">${inactiveCount} (0%)</td></tr>
                                <tr><td><span style="color:#DC2626; font-weight:bold;">● Suspended</span></td><td style="text-align:right; font-weight:bold;">${suspendedCount} (0%)</td></tr>
                            </table>
                        </td>
                        <td></td>
                        <td colspan="4" style="border:1px solid #E2E8F0; padding:12px; vertical-align:top;">
                            <strong style="font-size:12px; color:#0F172A;">📊 Key Metrics</strong><br><br>
                            <table>
                                <tr><td>Total Administrators</td><td style="text-align:right; font-weight:bold;">${totalRecords}</td></tr>
                                <tr><td>Active Administrators</td><td style="text-align:right; font-weight:bold;">${activeCount}</td></tr>
                                <tr><td>Inactive Administrators</td><td style="text-align:right; font-weight:bold;">${inactiveCount}</td></tr>
                                <tr><td>Suspended Administrators</td><td style="text-align:right; font-weight:bold;">${suspendedCount}</td></tr>
                                <tr><td>Unique Roles</td><td style="text-align:right; font-weight:bold;">3</td></tr>
                            </table>
                        </td>
                    </tr>
                </table>

                <br>

                <!-- IMPORTANT NOTES -->
                <div class="notes-bg">
                    <strong style="color:#1E40AF; font-size:12px;">🛡 Important Notes</strong><br>
                    <ul style="color:#1E3A8A; font-size:11px; margin-top:4px; padding-left:18px;">
                        <li>This file contains all platform administrators with their account details, roles, permissions, and security information.</li>
                        <li>Sensitive information such as passwords, MFA codes, and secret keys are not included.</li>
                        <li>This export was generated by ${escapeHtml(currentActorName)} on ${formattedExportDate}.</li>
                        <li>The data is accurate as of the export time. For real-time information, please check the platform.</li>
                    </ul>
                </div>
            </body>
            </html>
        `;

        const filename = `hirr-platform-administrators-${dateStamp}.xls`;
        triggerDownloadAnimation('Excel Spreadsheet', filename, () => {
            downloadBlob(excelDoc, filename, 'application/vnd.ms-excel;charset=utf-8');
            showToast(`Exported ${totalRecords} administrator(s) as Excel`, 'success');
        });

    } else if (format === 'json') {
        const dateStamp = now.toISOString().slice(0, 10);
        const isoNow = now.toISOString();

        let exportedByEmail = "superadmin@hyrrapp.com";
        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const u = JSON.parse(userStr);
                if (u.email) exportedByEmail = u.email;
            }
        } catch (e) { }

        const jsonObject = {
            "exportInfo": {
                "fileName": `hirr-platform-administrators-${dateStamp}.json`,
                "generatedOn": isoNow,
                "generatedBy": {
                    "id": "ADM-003",
                    "name": currentActorName,
                    "email": exportedByEmail
                },
                "totalRecords": totalRecords,
                "filters": {
                    "roles": (document.getElementById('filter-role-select')?.value || "ALL").toUpperCase(),
                    "status": (document.getElementById('filter-status-select')?.value || "ALL").toUpperCase(),
                    "searchKeyword": document.getElementById('admin-search-input')?.value || null
                },
                "application": "HirrApp Platform Control",
                "description": "List of platform administrators with account details, roles, permissions, and security information."
            },
            "summary": {
                "totalAdministrators": totalRecords,
                "activeAdministrators": activeCount,
                "inactiveAdministrators": inactiveCount,
                "suspendedAdministrators": suspendedCount,
                "roleDistribution": {
                    "SUPER_ADMIN": superAdminCount,
                    "ADMIN": adminCount,
                    "MODERATOR": moderatorCount,
                    "VIEWER": viewerCount
                },
                "statusDistribution": {
                    "ACTIVE": activeCount,
                    "INACTIVE": inactiveCount,
                    "SUSPENDED": suspendedCount
                }
            },
            "administrators": dataToExport.map((a) => {
                const adminId = `ADM-${String(a.id).padStart(3, '0')}`;
                const role = a.role || 'ADMIN';
                let permsArr = ["Manage Administrators", "Manage Companies", "Manage Jobs & Applications"];
                if (role === 'SUPER_ADMIN') permsArr = ["ALL_PLATFORM_PERMISSIONS"];
                else if (role === 'MODERATOR') permsArr = ["Moderation & Content Control", "View Security Audit Logs"];

                const isSuper = role === 'SUPER_ADMIN';

                return {
                    "id": adminId,
                    "fullName": a.name || 'Admin User',
                    "email": a.email || '',
                    "role": role,
                    "status": (a.status === 'ACTIVE' || a.active !== false) ? "ACTIVE" : (a.status || "INACTIVE"),
                    "lastLogin": a.lastLogin || null,
                    "createdAt": a.createdAt || isoNow,
                    "createdBy": {
                        "id": isSuper ? null : "ADM-003",
                        "name": isSuper ? "System" : "System Super Admin"
                    },
                    "twoFactorAuth": {
                        "enabled": true,
                        "method": "AUTHENTICATOR_APP"
                    },
                    "sessionTimeoutMinutes": 60,
                    "passwordExpiryDays": 90,
                    "failedLoginAttempts": 0,
                    "permissions": permsArr,
                    "lastUpdated": a.createdAt || isoNow,
                    "lastUpdatedBy": isSuper ? "System" : "System Super Admin"
                };
            })
        };

        const filename = `hirr-platform-administrators-${dateStamp}.json`;
        triggerDownloadAnimation('JSON Data', filename, () => {
            const jsonStr = JSON.stringify(jsonObject, null, 2);
            downloadBlob(jsonStr, filename, 'application/json');
            showToast(`Exported ${totalRecords} administrator(s) as JSON`, 'success');
        });

    } else if (format === 'pdf') {
        triggerDownloadAnimation('Print / PDF Summary', 'Printable Document', () => {
            generatePdfPrintableDocument(dataToExport, {
                formattedExportDate,
                currentActorName,
                totalRecords,
                activeCount,
                inactiveCount,
                suspendedCount,
                superAdminCount,
                adminCount,
                moderatorCount,
                viewerCount
            });
        });
    }
};

function triggerDownloadAnimation(formatLabel, fileName, callback) {
    const toast = document.getElementById('sa-download-anim-toast');
    const titleEl = document.getElementById('sa-download-anim-title');
    const subEl = document.getElementById('sa-download-anim-sub');
    const fillEl = document.getElementById('sa-download-anim-fill');
    const iconBox = document.getElementById('sa-download-anim-icon');

    if (!toast) {
        if (callback) callback();
        return;
    }

    if (titleEl) titleEl.textContent = `Preparing ${formatLabel} Export...`;
    if (subEl) subEl.textContent = `Generating ${fileName}...`;
    if (fillEl) {
        fillEl.style.width = '15%';
        fillEl.style.background = '#2563EB';
    }
    if (iconBox) {
        iconBox.className = 'sa-download-icon-box spinning';
        iconBox.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>`;
    }

    toast.classList.remove('hidden', 'slide-out');
    toast.classList.add('show');

    setTimeout(() => {
        if (fillEl) fillEl.style.width = '75%';
    }, 120);

    setTimeout(() => {
        if (fillEl) {
            fillEl.style.width = '100%';
            fillEl.style.background = '#059669';
        }
        if (iconBox) {
            iconBox.className = 'sa-download-icon-box success';
            iconBox.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>`;
        }
        if (titleEl) titleEl.textContent = `Export Downloaded Successfully!`;
        if (subEl) subEl.textContent = `${fileName} saved`;

        if (callback) callback();

        setTimeout(() => {
            toast.classList.add('slide-out');
            setTimeout(() => {
                toast.classList.remove('show', 'slide-out');
                toast.classList.add('hidden');
            }, 300);
        }, 2000);
    }, 500);
}

function generatePdfPrintableDocument(dataToExport, meta) {
    const printWin = window.open('', '_blank');
    if (!printWin) {
        showToast('Please allow popups to generate PDF report view', 'error');
        return;
    }

    const rowsHtml = dataToExport.map((a, idx) => {
        const num = idx + 1;
        const adminId = `ADM-${String(a.id).padStart(3, '0')}`;
        const name = a.name || 'Admin User';
        const email = a.email || '';
        const role = a.role || 'ADMIN';
        const status = (a.status === 'ACTIVE' || a.active !== false) ? 'Active' : (a.status || 'Inactive');
        const lastLogin = a.lastLogin ? formatDateTime(a.lastLogin) : 'Never';
        const createdAt = formatDateTime(a.createdAt || '2026-09-04T22:21:00Z');
        const createdBy = a.createdBy || (role === 'SUPER_ADMIN' ? 'System' : 'System Super Admin');

        let roleBadgeStyle = 'background:#EFF6FF; color:#2563EB; border:1px solid #BFDBFE;';
        if (role === 'SUPER_ADMIN') roleBadgeStyle = 'background:#FEF2F2; color:#DC2626; border:1px solid #FCA5A5;';
        else if (role === 'MODERATOR') roleBadgeStyle = 'background:#F3E8FF; color:#7C3AED; border:1px solid #DDD6FE;';

        let perms = 'Manage Administrators; Manage Companies; Manage Jobs & Applications';
        if (role === 'SUPER_ADMIN') perms = 'All Platform Permissions';
        else if (role === 'MODERATOR') perms = 'Moderation & Content Control; View Security Audit Logs';

        return `
            <tr>
                <td>${num}</td>
                <td><strong style="color:#0F172A;">${adminId}</strong></td>
                <td><strong style="color:#0F172A;">${escapeHtml(name)}</strong></td>
                <td style="color:#475569;">${escapeHtml(email)}</td>
                <td><span style="padding:2px 8px; border-radius:12px; font-size:0.7rem; font-weight:700; ${roleBadgeStyle}">${role}</span></td>
                <td><span style="padding:2px 8px; border-radius:12px; font-size:0.7rem; font-weight:600; background:#ECFDF5; color:#059669; border:1px solid #A7F3D0;">● ${status}</span></td>
                <td>${lastLogin}</td>
                <td>${createdAt}</td>
                <td>${escapeHtml(createdBy)}</td>
                <td><span style="padding:2px 8px; border-radius:12px; font-size:0.7rem; font-weight:600; background:#ECFDF5; color:#059669;">Enabled</span></td>
                <td>60</td>
                <td>90</td>
                <td>0</td>
                <td style="font-size:0.72rem; max-width:220px;">${escapeHtml(perms)}</td>
            </tr>
        `;
    }).join('');

    const superAdminPct = meta.totalRecords > 0 ? Math.round((meta.superAdminCount / meta.totalRecords) * 100) : 0;
    const adminPct = meta.totalRecords > 0 ? Math.round((meta.adminCount / meta.totalRecords) * 100) : 0;
    const moderatorPct = meta.totalRecords > 0 ? Math.round((meta.moderatorCount / meta.totalRecords) * 100) : 0;
    const activePct = meta.totalRecords > 0 ? Math.round((meta.activeCount / meta.totalRecords) * 100) : 0;

    printWin.document.write(`
        <!DOCTYPE html>
        <html>
        <head>
            <title>Platform Administrators Report - HirrApp</title>
            <style>
                @page { size: A4 landscape; margin: 12mm; }
                body { font-family: Inter, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: #FFF; color: #1E293B; margin: 0; padding: 20px; font-size: 12px; }
                .report-container { max-width: 1200px; margin: 0 auto; background: #FFF; }
                .report-header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #F1F5F9; padding-bottom: 16px; margin-bottom: 20px; }
                .brand-flex { display: flex; align-items: center; gap: 14px; }
                .logo-square { background: #0F172A; color: #FFF; font-weight: 900; font-size: 1.5rem; width: 44px; height: 44px; border-radius: 10px; display: flex; align-items: center; justify-content: center; }
                .brand-title { font-size: 1.25rem; font-weight: 800; color: #0F172A; margin: 0; }
                .brand-sub { font-size: 0.75rem; color: #64748B; margin: 0; }
                .divider-v { width: 1px; height: 36px; background: #E2E8F0; margin: 0 4px; }
                .rep-title { font-size: 1.2rem; font-weight: 800; color: #0F172A; margin: 0; }
                .rep-sub { font-size: 0.75rem; color: #64748B; margin: 0; }
                
                .meta-card { background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px 16px; font-size: 0.78rem; }
                .meta-table { border-collapse: collapse; }
                .meta-table td { padding: 2px 8px; }
                .meta-table td.lbl { color: #64748B; font-weight: 600; text-align: right; }
                .meta-table td.val { color: #0F172A; font-weight: 700; }

                .top-metrics-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 20px; }
                .metric-card { background: #FFF; border: 1px solid #E2E8F0; border-radius: 10px; padding: 14px 16px; display: flex; align-items: center; justify-content: space-between; }
                .metric-label { font-size: 0.78rem; color: #64748B; font-weight: 600; }
                .metric-value { font-size: 1.6rem; font-weight: 800; color: #0F172A; margin-top: 4px; }
                .icon-square { width: 36px; height: 36px; border-radius: 8px; display: flex; align-items: center; justify-content: center; font-size: 1rem; }
                .icon-square.blue { background: #EFF6FF; color: #2563EB; }
                .icon-square.green { background: #ECFDF5; color: #059669; }
                .icon-square.yellow { background: #FFFBEB; color: #D97706; }
                .icon-square.red { background: #FEF2F2; color: #DC2626; }

                .section-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
                .sec-title-flex { display: flex; align-items: center; gap: 10px; }
                .sec-icon-box { background: #0F172A; color: #FFF; width: 28px; height: 28px; border-radius: 6px; display: flex; align-items: center; justify-content: center; font-size: 0.85rem; }
                .sec-title { font-size: 1rem; font-weight: 800; color: #0F172A; margin: 0; }
                .sec-sub { font-size: 0.75rem; color: #64748B; margin: 0; }
                .filter-tag { font-size: 0.75rem; background: #F1F5F9; color: #475569; padding: 4px 10px; border-radius: 6px; font-weight: 600; }

                .main-table { width: 100%; border-collapse: collapse; font-size: 0.75rem; margin-bottom: 24px; }
                .main-table th { background: #F8FAFC; border: 1px solid #E2E8F0; color: #475569; font-weight: 700; text-align: left; padding: 8px 10px; }
                .main-table td { border: 1px solid #E2E8F0; padding: 8px 10px; vertical-align: middle; }

                .bottom-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; margin-bottom: 24px; }
                .bottom-card { background: #FFF; border: 1px solid #E2E8F0; border-radius: 10px; padding: 16px; }
                .bottom-card-title { font-size: 0.9rem; font-weight: 800; color: #0F172A; margin-bottom: 4px; display: flex; align-items: center; gap: 8px; }
                .bottom-card-sub { font-size: 0.72rem; color: #64748B; margin-bottom: 12px; }

                .summary-table { width: 100%; border-collapse: collapse; font-size: 0.78rem; }
                .summary-table td { padding: 6px 4px; border-bottom: 1px dashed #E2E8F0; }
                .summary-table td.val { font-weight: 700; text-align: right; color: #0F172A; }

                .chart-flex { display: flex; align-items: center; gap: 16px; }
                .donut-wrap { position: relative; width: 80px; height: 80px; flex-shrink: 0; }
                .donut-wrap svg { transform: rotate(-90deg); width: 80px; height: 80px; }
                .donut-text { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; font-size: 0.68rem; font-weight: 800; color: #0F172A; text-align: center; }

                .legend-list { list-style: none; padding: 0; margin: 0; font-size: 0.74rem; width: 100%; }
                .legend-item { display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }
                .legend-dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; margin-right: 6px; }

                .notes-box { background: #EFF6FF; border: 1px solid #BFDBFE; border-radius: 10px; padding: 14px 18px; margin-bottom: 20px; }
                .notes-title { font-size: 0.85rem; font-weight: 800; color: #1E40AF; margin-bottom: 6px; display: flex; align-items: center; gap: 6px; }
                .notes-list { margin: 0; padding-left: 18px; font-size: 0.73rem; color: #1E3A8A; line-height: 1.5; }

                .report-footer { display: flex; justify-content: space-between; border-top: 1px solid #E2E8F0; padding-top: 12px; font-size: 0.72rem; color: #94A3B8; font-weight: 600; }
            </style>
        </head>
        <body>
            <div class="report-container">
                <!-- HEADER BANNER -->
                <div class="report-header">
                    <div class="brand-flex">
                        <div class="logo-square">H</div>
                        <div>
                            <h1 class="brand-title">HirrApp</h1>
                            <p class="brand-sub">Recruitment Platform</p>
                        </div>
                        <div class="divider-v"></div>
                        <div>
                            <h2 class="rep-title">Platform Administrators Report</h2>
                            <p class="rep-sub">Complete list of platform administrators with roles, permissions, and security details.</p>
                        </div>
                    </div>
                    <div class="meta-card">
                        <table class="meta-table">
                            <tr><td class="lbl">Generated On</td><td>:</td><td class="val">${meta.formattedExportDate}</td></tr>
                            <tr><td class="lbl">Generated By</td><td>:</td><td class="val">${escapeHtml(meta.currentActorName)}</td></tr>
                            <tr><td class="lbl">Total Records</td><td>:</td><td class="val">${meta.totalRecords}</td></tr>
                            <tr><td class="lbl">File Format</td><td>:</td><td class="val">PDF</td></tr>
                            <tr><td class="lbl">Application</td><td>:</td><td class="val">HirrApp Platform Control</td></tr>
                        </table>
                    </div>
                </div>

                <!-- TOP 4 METRIC CARDS -->
                <div class="top-metrics-grid">
                    <div class="metric-card">
                        <div>
                            <div class="metric-label">Total Administrators</div>
                            <div class="metric-value">${meta.totalRecords}</div>
                        </div>
                        <div class="icon-square blue">👥</div>
                    </div>
                    <div class="metric-card">
                        <div>
                            <div class="metric-label">Active Administrators</div>
                            <div class="metric-value">${meta.activeCount}</div>
                        </div>
                        <div class="icon-square green">✓</div>
                    </div>
                    <div class="metric-card">
                        <div>
                            <div class="metric-label">Inactive Administrators</div>
                            <div class="metric-value">${meta.inactiveCount}</div>
                        </div>
                        <div class="icon-square yellow">⏱</div>
                    </div>
                    <div class="metric-card">
                        <div>
                            <div class="metric-label">Suspended Administrators</div>
                            <div class="metric-value">${meta.suspendedCount}</div>
                        </div>
                        <div class="icon-square red">🛡</div>
                    </div>
                </div>

                <!-- SECTION HEADER -->
                <div class="section-header">
                    <div class="sec-title-flex">
                        <div class="sec-icon-box">📊</div>
                        <div>
                            <h3 class="sec-title">Platform Administrators</h3>
                            <p class="sec-sub">All platform-level administrative accounts</p>
                        </div>
                    </div>
                    <div class="filter-tag">Exported Filters | All Roles | All Statuses</div>
                </div>

                <!-- MAIN TABLE -->
                <table class="main-table">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>Administrator ID</th>
                            <th>Full Name</th>
                            <th>Email Address</th>
                            <th>Role</th>
                            <th>Status</th>
                            <th>Last Login</th>
                            <th>Created At</th>
                            <th>Created By</th>
                            <th>2FA</th>
                            <th>Session Timeout (min)</th>
                            <th>Password Expiry (days)</th>
                            <th>Failed Attempts</th>
                            <th>Permissions</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${rowsHtml}
                    </tbody>
                </table>

                <!-- BOTTOM 3 CARDS -->
                <div class="bottom-grid">
                    <!-- CARD 1: SUMMARY -->
                    <div class="bottom-card">
                        <div class="bottom-card-title">📊 Summary</div>
                        <div class="bottom-card-sub">Key statistics of platform administrators</div>
                        <table class="summary-table">
                            <tr><td>Total Administrators</td><td class="val">${meta.totalRecords}</td></tr>
                            <tr><td>Active Administrators</td><td class="val">${meta.activeCount}</td></tr>
                            <tr><td>Inactive Administrators</td><td class="val">${meta.inactiveCount}</td></tr>
                            <tr><td>Suspended Administrators</td><td class="val">${meta.suspendedCount}</td></tr>
                        </table>
                    </div>

                    <!-- CARD 2: ROLE DISTRIBUTION -->
                    <div class="bottom-card">
                        <div class="bottom-card-title">🍰 Role Distribution</div>
                        <div class="bottom-card-sub">Administrators by role</div>
                        <div class="chart-flex">
                            <div class="donut-wrap">
                                <svg viewBox="0 0 36 36">
                                    <path d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831" fill="none" stroke="#DC2626" stroke-width="4" stroke-dasharray="${superAdminPct}, 100" />
                                    <path d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831" fill="none" stroke="#2563EB" stroke-width="4" stroke-dasharray="${adminPct}, 100" stroke-dashoffset="-${superAdminPct}" />
                                    <path d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831" fill="none" stroke="#7C3AED" stroke-width="4" stroke-dasharray="${moderatorPct}, 100" stroke-dashoffset="-${superAdminPct + adminPct}" />
                                </svg>
                                <div class="donut-text">${meta.totalRecords}<br><span style="font-size:0.55rem; font-weight:600; color:#64748B;">Admins</span></div>
                            </div>
                            <ul class="legend-list">
                                <li class="legend-item"><span><span class="legend-dot" style="background:#DC2626;"></span>SUPER_ADMIN</span> <strong>${meta.superAdminCount} (${superAdminPct}%)</strong></li>
                                <li class="legend-item"><span><span class="legend-dot" style="background:#2563EB;"></span>ADMIN</span> <strong>${meta.adminCount} (${adminPct}%)</strong></li>
                                <li class="legend-item"><span><span class="legend-dot" style="background:#7C3AED;"></span>MODERATOR</span> <strong>${meta.moderatorCount} (${moderatorPct}%)</strong></li>
                                <li class="legend-item"><span><span class="legend-dot" style="background:#94A3B8;"></span>VIEWER</span> <strong>${meta.viewerCount} (0%)</strong></li>
                            </ul>
                        </div>
                    </div>

                    <!-- CARD 3: STATUS DISTRIBUTION -->
                    <div class="bottom-card">
                        <div class="bottom-card-title">🟢 Status Distribution</div>
                        <div class="bottom-card-sub">Administrators by status</div>
                        <div class="chart-flex">
                            <div class="donut-wrap">
                                <svg viewBox="0 0 36 36">
                                    <path d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831" fill="none" stroke="#059669" stroke-width="4" stroke-dasharray="${activePct}, 100" />
                                </svg>
                                <div class="donut-text">${meta.totalRecords}<br><span style="font-size:0.55rem; font-weight:600; color:#64748B;">Admins</span></div>
                            </div>
                            <ul class="legend-list">
                                <li class="legend-item"><span><span class="legend-dot" style="background:#059669;"></span>Active</span> <strong>${meta.activeCount} (${activePct}%)</strong></li>
                                <li class="legend-item"><span><span class="legend-dot" style="background:#D97706;"></span>Inactive</span> <strong>${meta.inactiveCount} (0%)</strong></li>
                                <li class="legend-item"><span><span class="legend-dot" style="background:#DC2626;"></span>Suspended</span> <strong>${meta.suspendedCount} (0%)</strong></li>
                            </ul>
                        </div>
                    </div>
                </div>

                <!-- IMPORTANT NOTES -->
                <div class="notes-box">
                    <div class="notes-title">🛡 Important Notes</div>
                    <ul class="notes-list">
                        <li>This report contains all platform administrators with their account details, roles, permissions, and security information.</li>
                        <li>Sensitive information such as passwords, MFA codes, and secret keys are not included.</li>
                        <li>This export was generated by ${escapeHtml(meta.currentActorName)} on ${meta.formattedExportDate}.</li>
                        <li>The data is accurate as of the export time. For real-time information, please check the platform.</li>
                    </ul>
                </div>

                <!-- FOOTER -->
                <div class="report-footer">
                    <div>HirrApp Recruitment Platform</div>
                    <div>Confidential | For Authorized Use Only</div>
                    <div>Page 1 of 1</div>
                </div>
            </div>
            <script>
                window.onload = function() {
                    setTimeout(function() { window.print(); }, 400);
                };
            </script>
        </body>
        </html>
    `);
    printWin.document.close();
}

function downloadBlob(content, fileName, mimeType) {
    const blob = new Blob([content], { type: mimeType });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    window.URL.revokeObjectURL(url);
}

function escapeCsv(str) {
    if (!str) return '';
    return String(str).replace(/"/g, '""');
}

/* ==========================================================================
   Three Dots Context Menu & Modals
   ========================================================================== */
window.toggleRowContextMenu = function (e, adminId) {
    if (e) e.stopPropagation();
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        if (menu.id !== `row-context-menu-${adminId}`) {
            menu.classList.add('hidden');
        }
    });

    const targetMenu = document.getElementById(`row-context-menu-${adminId}`);
    if (!targetMenu) return;

    const isHidden = targetMenu.classList.contains('hidden');
    if (isHidden) {
        const btn = e ? (e.currentTarget || e.target) : null;
        if (btn) {
            const rect = btn.getBoundingClientRect();
            const menuWidth = 185;
            const menuHeight = targetMenu.offsetHeight || 210;
            const spaceBelow = window.innerHeight - rect.bottom;
            const spaceAbove = rect.top;

            let topPos;
            if (spaceBelow < menuHeight + 10 && spaceAbove > spaceBelow) {
                topPos = rect.top - menuHeight - 4;
                if (topPos < 10) topPos = 10;
            } else {
                topPos = rect.bottom + 4;
            }

            let leftPos = rect.right - menuWidth;
            if (leftPos < 10) leftPos = 10;

            targetMenu.style.position = 'fixed';
            targetMenu.style.top = `${topPos}px`;
            targetMenu.style.left = `${leftPos}px`;
            targetMenu.style.right = 'auto';
            targetMenu.style.bottom = 'auto';
            targetMenu.style.zIndex = '999999';
        }
        targetMenu.classList.remove('hidden');
    } else {
        targetMenu.classList.add('hidden');
    }
};

window.closeAllDropdowns = function () {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => menu.classList.add('hidden'));
    document.getElementById('export-format-menu')?.classList.add('hidden');
    document.getElementById('bulk-role-dropdown')?.classList.add('hidden');
};

window.viewAdminDetails = function (adminId) {
    closeAllDropdowns();
    const admin = allAdminsList.find(a => String(a.id) === String(adminId));
    if (!admin) return;

    const drawerBackdrop = document.getElementById('view-admin-drawer-backdrop');
    const drawerBody = document.getElementById('admin-drawer-body');
    if (!drawerBackdrop || !drawerBody) return;

    const initials = getInitials(admin.name);
    let roleBadgeClass = 'role-admin';
    if (admin.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
    else if (admin.role === 'MODERATOR') roleBadgeClass = 'role-moderator';

    const statusPill = admin.status === 'ACTIVE'
        ? `<span class="sa-status-pill-green"><span style="font-size:0.55rem;">●</span> Active</span>`
        : `<span class="sa-status-pill-red"><span style="font-size:0.55rem;">●</span> Inactive</span>`;

    drawerBody.innerHTML = `
        <!-- HERO PROFILE HEADER -->
        <div class="sa-drawer-hero">
            <div class="sa-drawer-avatar">${initials}</div>
            <div class="sa-drawer-hero-meta">
                <div class="sa-drawer-hero-name-flex">
                    <h4 class="sa-drawer-hero-name">${escapeHtml(admin.name)}</h4>
                    ${statusPill}
                </div>
                <div class="sa-drawer-hero-email">${escapeHtml(admin.email)}</div>
                <div style="margin-top:4px;">
                    <span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(admin.role)}</span>
                </div>
            </div>
        </div>

        <!-- ACTION BUTTONS ROW -->
        <div class="sa-drawer-actions-row">
            <button type="button" class="sa-drawer-act-btn" onclick="closeAdminDrawer(); openEditModal('${admin.id}')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                Edit
            </button>
            <button type="button" class="sa-drawer-act-btn" onclick="resetAdminPassword('${admin.id}')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                Reset Password
            </button>
            <button type="button" class="sa-drawer-act-btn danger" onclick="toggleAdminStatus('${admin.id}')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                ${admin.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
            </button>
        </div>

        <!-- CARD 1: ACCOUNT INFORMATION -->
        <div class="sa-drawer-card">
            <div class="sa-drawer-card-header">
                <div class="sa-drawer-card-title-group">
                    <div class="sa-drawer-card-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                    </div>
                    <h4 class="sa-drawer-card-title">Account Information</h4>
                </div>
                <button type="button" class="sa-drawer-card-link" onclick="closeAdminDrawer(); openEditModal('${admin.id}')">Edit</button>
            </div>
            <div class="sa-drawer-grid-2">
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Full Name</span>
                    <span class="sa-drawer-field-value">${escapeHtml(admin.name)}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Email Address</span>
                    <span class="sa-drawer-field-value">${escapeHtml(admin.email)}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Role</span>
                    <span class="sa-drawer-field-value">${escapeHtml(admin.role)}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Status</span>
                    <span class="sa-drawer-field-value" style="color:${admin.status === 'ACTIVE' ? '#059669' : '#DC2626'};">● ${escapeHtml(admin.status)}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Created</span>
                    <span class="sa-drawer-field-value">${formatDateTime(admin.createdAt)}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Last Login</span>
                    <span class="sa-drawer-field-value">${admin.lastLogin ? formatDate(admin.lastLogin) : 'Never'}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Account ID</span>
                    <span class="sa-drawer-field-value">ADM_${String(admin.id).padStart(3, '0')}</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Joined By</span>
                    <span class="sa-drawer-field-value">System Super Admin</span>
                </div>
            </div>
        </div>

        <!-- CARD 2: ROLE & PERMISSIONS -->
        <div class="sa-drawer-card">
            <div class="sa-drawer-card-header">
                <div class="sa-drawer-card-title-group">
                    <div class="sa-drawer-card-icon" style="background:#F3E8FF; color:#7C3AED;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    </div>
                    <div>
                        <h4 class="sa-drawer-card-title">Role & Permissions</h4>
                        <p class="sa-drawer-card-sub">Permissions assigned to this administrator.</p>
                    </div>
                </div>
                <button type="button" class="sa-drawer-card-link">View All</button>
            </div>
            <div class="sa-drawer-perms-grid">
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Manage Administrators</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Manage Platform Settings</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Manage Companies</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Manage Billing & Subscriptions</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Manage Jobs & Applications</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>Access API & Integrations</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" checked disabled class="sa-drawer-perm-checkbox">
                    <span>View Analytics & Reports</span>
                </label>
                <label class="sa-drawer-perm-item">
                    <input type="checkbox" ${admin.role === 'SUPER_ADMIN' ? 'checked' : ''} disabled class="sa-drawer-perm-checkbox">
                    <span>Moderation & Content Control</span>
                </label>
            </div>
        </div>

        <!-- CARD 3: SECURITY SETTINGS -->
        <div class="sa-drawer-card">
            <div class="sa-drawer-card-header">
                <div class="sa-drawer-card-title-group">
                    <div class="sa-drawer-card-icon" style="background:#ECFDF5; color:#059669;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                    </div>
                    <h4 class="sa-drawer-card-title">Security Settings</h4>
                </div>
                <button type="button" class="sa-drawer-card-link">Edit</button>
            </div>
            <div class="sa-drawer-grid-2">
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Two-Factor Authentication</span>
                    <span class="sa-drawer-field-value" style="color:#059669;">● Enabled</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Session Timeout</span>
                    <span class="sa-drawer-field-value">60 minutes</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Password Expiry</span>
                    <span class="sa-drawer-field-value">90 days</span>
                </div>
                <div class="sa-drawer-field">
                    <span class="sa-drawer-field-label">Maximum Login Attempts</span>
                    <span class="sa-drawer-field-value">5</span>
                </div>
                <div class="sa-drawer-field" style="grid-column: span 2;">
                    <span class="sa-drawer-field-label">Last Password Change</span>
                    <span class="sa-drawer-field-value">12/08/2026, 11:20 AM</span>
                </div>
            </div>
        </div>

        <!-- CARD 4: RECENT ACTIVITY -->
        <div class="sa-drawer-card">
            <div class="sa-drawer-card-header">
                <div class="sa-drawer-card-title-group">
                    <div class="sa-drawer-card-icon" style="background:#FFFBEB; color:#D97706;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <h4 class="sa-drawer-card-title">Recent Activity</h4>
                </div>
                <button type="button" class="sa-drawer-card-link">View All</button>
            </div>
            <div class="sa-activity-timeline" style="gap:12px;">
                <div class="sa-activity-item">
                    <div class="sa-activity-icon-circle" style="background:#ECFDF5; color:#059669; width:28px; height:28px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/></svg>
                    </div>
                    <div class="sa-activity-meta">
                        <span class="sa-activity-title">Account created</span>
                        <span class="sa-activity-sub">04 Sep 2026, 06:42 PM • System Super Admin</span>
                    </div>
                </div>
                <div class="sa-activity-item">
                    <div class="sa-activity-icon-circle" style="background:#EFF6FF; color:#2563EB; width:28px; height:28px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg>
                    </div>
                    <div class="sa-activity-meta">
                        <span class="sa-activity-title">Role assigned (${escapeHtml(admin.role)})</span>
                        <span class="sa-activity-sub">04 Sep 2026, 06:42 PM • System Super Admin</span>
                    </div>
                </div>
                <div class="sa-activity-item">
                    <div class="sa-activity-icon-circle" style="background:#ECFDF5; color:#059669; width:28px; height:28px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                    </div>
                    <div class="sa-activity-meta">
                        <span class="sa-activity-title">Administrator activated</span>
                        <span class="sa-activity-sub">04 Sep 2026, 06:42 PM • System Super Admin</span>
                    </div>
                </div>
                <div class="sa-activity-item">
                    <div class="sa-activity-icon-circle" style="background:#F3E8FF; color:#7C3AED; width:28px; height:28px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    </div>
                    <div class="sa-activity-meta">
                        <span class="sa-activity-title">Profile updated</span>
                        <span class="sa-activity-sub">09 Aug 2026, 02:17 AM • System Super Admin</span>
                    </div>
                </div>
            </div>
        </div>
    `;

    drawerBackdrop.classList.remove('hidden');
};

window.closeAdminDrawer = function () {
    const drawerBackdrop = document.getElementById('view-admin-drawer-backdrop');
    if (drawerBackdrop) drawerBackdrop.classList.add('hidden');
};

window.resetAdminPassword = function (adminId) {
    closeAllDropdowns();
    const admin = allAdminsList.find(a => String(a.id) === String(adminId));
    if (!admin) return;

    if (confirm(`Send password reset email to ${admin.name} (${admin.email})?`)) {
        showToast(`Password reset link sent to ${admin.email}`, 'info');
    }
};

window.toggleAdminStatus = async function (adminId) {
    closeAllDropdowns();
    const admin = allAdminsList.find(a => String(a.id) === String(adminId));
    if (!admin) return;

    const newStatus = admin.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
        if (window.AdministratorsAPI) {
            await window.AdministratorsAPI.toggleAdminStatus(adminId, newStatus);
        }
        showToast(`Administrator ${admin.name} is now ${newStatus.toLowerCase()}`, 'success');
    } catch (e) {
        console.error('API status toggle notice:', e);
        showToast(e.message || 'Failed to update admin status', 'error');
    }

    await loadAdminsData();
    await loadRecentActivity();
};

function showToast(msg, type = 'success') {
    const container = document.getElementById('sa-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `sa-toast ${type}`;

    let iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>`;
    if (type === 'error') iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>`;
    if (type === 'info') iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`;
    if (type === 'warning') iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`;

    toast.innerHTML = `${iconSvg}<span>${escapeHtml(msg)}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(10px)';
        setTimeout(() => toast.remove(), 250);
    }, 3500);
}

function bindEvents() {
    // Search input event
    const searchInput = document.getElementById('admin-search-input') || document.getElementById('global-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', () => applyFilters());
    }

    // Select filters
    const roleSelect = document.getElementById('filter-role-select');
    const statusSelect = document.getElementById('filter-status-select');
    const sortSelect = document.getElementById('filter-sort-select');

    if (roleSelect) roleSelect.addEventListener('change', () => applyFilters());
    if (statusSelect) statusSelect.addEventListener('change', () => applyFilters());
    if (sortSelect) sortSelect.addEventListener('change', () => applyFilters());

    // Toggle Select Mode Button
    const toggleSelectBtn = document.getElementById('btn-toggle-select-mode');
    if (toggleSelectBtn) {
        toggleSelectBtn.addEventListener('click', () => toggleSelectionMode());
    }

    // Close Selection Done button
    const closeSelectionBtn = document.getElementById('btn-close-selection');
    if (closeSelectionBtn) {
        closeSelectionBtn.addEventListener('click', () => toggleSelectionMode(false));
    }

    // Export Button Popup Toggle & Hover listeners
    const exportToggleBtn = document.getElementById('btn-export-dropdown-toggle');
    const exportWrap = document.querySelector('.sa-export-dropdown-wrap');
    let exportHoverTimer = null;

    if (exportToggleBtn) {
        exportToggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const menu = document.getElementById('export-format-menu');
            const isHidden = menu?.classList.contains('hidden');
            closeAllDropdowns();
            if (isHidden && menu) menu.classList.remove('hidden');
        });
    }

    if (exportWrap) {
        exportWrap.addEventListener('mouseenter', () => {
            clearTimeout(exportHoverTimer);
            const menu = document.getElementById('export-format-menu');
            if (menu) menu.classList.remove('hidden');
        });

        exportWrap.addEventListener('mouseleave', () => {
            exportHoverTimer = setTimeout(() => {
                const menu = document.getElementById('export-format-menu');
                if (menu) menu.classList.add('hidden');
            }, 180);
        });
    }

    // Bulk Buttons
    document.getElementById('btn-bulk-activate')?.addEventListener('click', handleBulkActivate);
    document.getElementById('btn-bulk-deactivate')?.addEventListener('click', handleBulkDeactivate);
    document.getElementById('btn-bulk-delete')?.addEventListener('click', handleBulkDelete);
    document.getElementById('btn-bulk-export')?.addEventListener('click', handleBulkExport);

    document.getElementById('btn-bulk-role')?.addEventListener('click', (e) => {
        e.stopPropagation();
        document.getElementById('bulk-role-dropdown')?.classList.toggle('hidden');
    });

    // Navigation Tabs
    const tabItems = document.querySelectorAll('.sa-admin-tab-item');
    tabItems.forEach(tab => {
        tab.addEventListener('click', () => {
            tabItems.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            activeTab = tab.dataset.tab || 'all';
            applyFilters();
        });
    });

    // Check All Checkbox
    const checkAll = document.getElementById('check-all-admins');
    if (checkAll) {
        checkAll.addEventListener('change', (e) => {
            if (e.target.checked) {
                filteredAdminsList.forEach(a => selectedAdminIds.add(a.id));
            } else {
                filteredAdminsList.forEach(a => selectedAdminIds.delete(a.id));
            }
            updateSelectionUI();
        });
    }

    // Row Checkbox delegation
    const tbody = document.getElementById('admin-table-body');
    if (tbody) {
        tbody.addEventListener('change', (e) => {
            if (e.target.classList.contains('sa-row-check')) {
                const id = Number(e.target.dataset.id) || e.target.dataset.id;
                if (e.target.checked) {
                    selectedAdminIds.add(id);
                } else {
                    selectedAdminIds.delete(id);
                    selectedAdminIds.delete(Number(id));
                    selectedAdminIds.delete(String(id));
                }
                updateSelectionUI();
            }
        });
    }

    // View Drawer close buttons & backdrop click
    document.getElementById('btn-close-admin-drawer')?.addEventListener('click', () => {
        closeAdminDrawer();
    });
    document.getElementById('view-admin-drawer-backdrop')?.addEventListener('click', (e) => {
        if (e.target.id === 'view-admin-drawer-backdrop') closeAdminDrawer();
    });
    document.getElementById('export-modal-backdrop')?.addEventListener('click', (e) => {
        if (e.target.id === 'export-modal-backdrop') closeExportModal();
    });

    // Global document click, scroll, and resize listeners for popovers/dropdowns
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.sa-action-dropdown-wrap') && !e.target.closest('.sa-bulk-dropdown-wrap') && !e.target.closest('.sa-export-dropdown-wrap')) {
            closeAllDropdowns();
        }
    });

    window.addEventListener('scroll', () => closeAllDropdowns(), true);
    window.addEventListener('resize', () => closeAllDropdowns());

    // Role card selector initialization
    initRoleCardSelectors();

    // Modal controls (Create / Edit)
    const modal = document.getElementById('create-admin-modal');
    const form = document.getElementById('create-admin-form');

    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-create-modal' || e.target.closest('#btn-open-create-modal')) {
            openCreateModal();
        }
        if (e.target.id === 'btn-close-modal' || e.target.closest('#btn-close-modal') ||
            e.target.id === 'btn-cancel-modal' || e.target.closest('#btn-cancel-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('input-edit-id').value;
            const name = document.getElementById('input-name').value.trim();
            const email = document.getElementById('input-email').value.trim();
            const password = document.getElementById('input-password').value;
            const role = document.getElementById('input-role').value || 'SUPER_ADMIN';
            const status = document.getElementById('input-status')?.value || 'ACTIVE';

            if (isEmailAlreadyTaken) {
                showToast('Email address already exists.', 'error');
                return;
            }

            if (editId) {
                // Edit mode
                try {
                    if (window.AdministratorsAPI) {
                        await window.AdministratorsAPI.updateAdministrator(editId, {
                            name: name,
                            email: email,
                            role: role,
                            active: status === 'ACTIVE'
                        });
                    }
                    showToast(`Updated details for ${name}`, 'success');
                } catch (err) {
                    console.error('API edit error:', err);
                    showToast(err.message || 'Failed to update administrator', 'error');
                }
                closeModalFunc();
                await loadAdminsData();
                await loadRecentActivity();
            } else {
                // Create mode
                try {
                    if (window.AdministratorsAPI) {
                        await window.AdministratorsAPI.createAdministrator({
                            name: name,
                            email: email,
                            password: password,
                            role: role,
                            active: status === 'ACTIVE'
                        });
                    }
                    showToast(`Administrator ${name} created successfully`, 'success');
                } catch (err) {
                    console.error('API create error:', err);
                    showToast(err.message || 'Failed to create administrator', 'error');
                }
                closeModalFunc();
                form.reset();
                await loadAdminsData();
                await loadRecentActivity();
            }
        });
    }
}

window.togglePasswordVisibility = function(inputId, btn) {
    const input = document.getElementById(inputId);
    if (!input) return;
    const eyeOpen = btn.querySelector('.eye-open');
    const eyeClosed = btn.querySelector('.eye-closed');
    if (input.type === 'password') {
        input.type = 'text';
        if (eyeOpen) eyeOpen.classList.add('hidden');
        if (eyeClosed) eyeClosed.classList.remove('hidden');
    } else {
        input.type = 'password';
        if (eyeOpen) eyeOpen.classList.remove('hidden');
        if (eyeClosed) eyeClosed.classList.add('hidden');
    }
};

let emailCheckDebounceTimer = null;
let isEmailAlreadyTaken = false;

function setupRealtimeEmailCheck() {
    const inputEmail = document.getElementById('input-email');
    const feedback = document.getElementById('email-validation-feedback');
    if (!inputEmail) return;

    inputEmail.addEventListener('input', () => {
        clearTimeout(emailCheckDebounceTimer);
        const email = inputEmail.value.trim().toLowerCase();
        const editId = document.getElementById('input-edit-id')?.value;

        if (!email) {
            isEmailAlreadyTaken = false;
            inputEmail.style.borderColor = '#CBD5E1';
            if (feedback) feedback.innerHTML = '';
            return;
        }

        const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        if (!emailRegex.test(email)) {
            isEmailAlreadyTaken = false;
            inputEmail.style.borderColor = '#CBD5E1';
            if (feedback) feedback.innerHTML = '';
            return;
        }

        // Check if editing existing admin and email matches current account email
        if (editId) {
            const currentAdmin = allAdminsList.find(a => String(a.id) === String(editId));
            if (currentAdmin && (currentAdmin.email || '').toLowerCase() === email) {
                isEmailAlreadyTaken = false;
                inputEmail.style.borderColor = '#10B981';
                if (feedback) {
                    feedback.style.color = '#059669';
                    feedback.innerHTML = `✓ Current account email address`;
                }
                return;
            }
        }

        if (feedback) {
            feedback.style.color = '#64748B';
            feedback.innerHTML = `Checking email availability...`;
        }

        emailCheckDebounceTimer = setTimeout(async () => {
            let exists = false;
            const localMatch = allAdminsList.some(a => (a.email || '').toLowerCase() === email && String(a.id) !== String(editId));
            if (localMatch) {
                exists = true;
            } else if (window.AdministratorsAPI && typeof window.AdministratorsAPI.checkEmailExists === 'function') {
                exists = await window.AdministratorsAPI.checkEmailExists(email);
            }

            if (exists) {
                isEmailAlreadyTaken = true;
                inputEmail.style.borderColor = '#EF4444';
                if (feedback) {
                    feedback.style.color = '#EF4444';
                    feedback.innerHTML = `⚠️ Already exists`;
                }
            } else {
                isEmailAlreadyTaken = false;
                inputEmail.style.borderColor = '#10B981';
                if (feedback) {
                    feedback.style.color = '#059669';
                    feedback.innerHTML = `✓ Available`;
                }
            }
        }, 300);
    });
}

function initRoleCardSelectors() {
    setupRealtimeEmailCheck();
}

function resetEmailValidationState() {
    isEmailAlreadyTaken = false;
    clearTimeout(emailCheckDebounceTimer);
    const inputEmail = document.getElementById('input-email');
    const feedback = document.getElementById('email-validation-feedback');
    if (inputEmail) inputEmail.style.borderColor = '#CBD5E1';
    if (feedback) feedback.innerHTML = '';
}

function openCreateModal() {
    const modal = document.getElementById('create-admin-modal');
    const modalTitle = document.getElementById('modal-title-text');
    const modalSub = document.getElementById('modal-subtitle-text');
    const submitBtn = document.getElementById('btn-submit-modal');
    const passGroup = document.getElementById('password-field-group');
    const editIdInput = document.getElementById('input-edit-id');
    const form = document.getElementById('create-admin-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    resetEmailValidationState();

    if (modalTitle) modalTitle.textContent = 'Create Administrator';
    if (modalSub) modalSub.textContent = 'Add a new platform administrator with specific role, permissions, and access settings.';
    if (submitBtn) submitBtn.textContent = 'Create Administrator';
    if (passGroup) passGroup.style.display = 'block';

    const pwdInput = document.getElementById('input-password');
    if (pwdInput) pwdInput.type = 'password';

    const roleSelect = document.getElementById('input-role');
    if (roleSelect) roleSelect.value = 'SUPER_ADMIN';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditModal(id) {
    closeAllDropdowns();
    const admin = allAdminsList.find(a => String(a.id) === String(id));
    if (!admin) return;

    const modal = document.getElementById('create-admin-modal');
    const modalTitle = document.getElementById('modal-title-text');
    const modalSub = document.getElementById('modal-subtitle-text');
    const submitBtn = document.getElementById('btn-submit-modal');
    const passGroup = document.getElementById('password-field-group');
    const editIdInput = document.getElementById('input-edit-id');

    resetEmailValidationState();

    if (editIdInput) editIdInput.value = admin.id;
    if (modalTitle) modalTitle.textContent = 'Edit Administrator Details';
    if (modalSub) modalSub.textContent = `Update account details, role permissions, and access status for ${admin.name}.`;
    if (submitBtn) submitBtn.textContent = 'Save Changes';
    if (passGroup) passGroup.style.display = 'none';

    if (document.getElementById('input-name')) document.getElementById('input-name').value = admin.name;
    if (document.getElementById('input-email')) document.getElementById('input-email').value = admin.email;
    if (document.getElementById('input-role')) document.getElementById('input-role').value = admin.role;
    if (document.getElementById('input-status')) document.getElementById('input-status').value = admin.status || 'ACTIVE';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

async function deleteAdminItem(id) {
    closeAllDropdowns();
    const admin = allAdminsList.find(a => String(a.id) === String(id));
    const name = admin ? admin.name : 'this administrator';
    if (!confirm(`Are you sure you want to remove ${name}?`)) return;

    try {
        if (window.AdministratorsAPI) {
            await window.AdministratorsAPI.deleteAdmin(id);
        }
        showToast(`Removed administrator ${name}`, 'success');
    } catch (e) {
        console.error('API delete notice:', e);
        showToast(e.message || 'Failed to delete administrator', 'error');
    }

    await loadAdminsData();
    await loadRecentActivity();
}

function getInitials(name) {
    if (!name) return 'A';
    const parts = name.trim().split(' ');
    if (parts.length >= 2) return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    return name.substring(0, 2).toUpperCase();
}

function setVal(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function formatDate(isoStr) {
    if (!isoStr) return 'Never';
    try {
        return new Date(isoStr).toLocaleDateString('en-US', { month: '2-digit', day: '2-digit', year: 'numeric' });
    } catch (e) {
        return 'Never';
    }
}

function formatDateTime(isoStr) {
    if (!isoStr) return '09/07/2026 08:47 PM';
    try {
        const d = new Date(isoStr);
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const day = String(d.getDate()).padStart(2, '0');
        const year = d.getFullYear();
        let hours = d.getHours();
        const minutes = String(d.getMinutes()).padStart(2, '0');
        const ampm = hours >= 12 ? 'PM' : 'AM';
        hours = hours % 12;
        hours = hours ? hours : 12;
        const strHours = String(hours).padStart(2, '0');
        return `${month}/${day}/${year} ${strHours}:${minutes} ${ampm}`;
    } catch (e) {
        return '09/07/2026 08:47 PM';
    }
}

function formatDateTimeCsv(isoStr) {
    if (!isoStr) return '2026-09-04 10:21 PM';
    try {
        const d = new Date(isoStr);
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const day = String(d.getDate()).padStart(2, '0');
        const year = d.getFullYear();
        let hours = d.getHours();
        const minutes = String(d.getMinutes()).padStart(2, '0');
        const ampm = hours >= 12 ? 'PM' : 'AM';
        hours = hours % 12;
        hours = hours ? hours : 12;
        const strHours = String(hours).padStart(2, '0');
        return `${year}-${month}-${day} ${strHours}:${minutes} ${ampm}`;
    } catch (e) {
        return '2026-09-04 10:21 PM';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

window.resendAdminInvite = function(id) {
    alert(`Invitation link resent to administrator #${id}.`);
};

window.revokeAdminInvite = function(id) {
    if (confirm('Are you sure you want to revoke this pending invitation?')) {
        allAdminsList = allAdminsList.filter(a => String(a.id) !== String(id));
        applyFilters();
    }
};

window.openPermissionsModal = function(id) {
    const admin = allAdminsList.find(a => String(a.id) === String(id));
    if (admin) {
        alert(`Permissions Matrix for ${admin.name} (${admin.role}):\n• Scope: ${(admin.scope || []).join(', ')}`);
    }
};
