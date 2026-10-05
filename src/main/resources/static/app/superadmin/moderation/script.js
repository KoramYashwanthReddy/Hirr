/**
 * HYRR Super Admin - Moderation Queue Script
 * Feature: static/app/superadmin/moderation/
 */

let allModReports = [];
let filteredModReports = [];
let modStatusChartInstance = null;

// Filter State
let drawerSelectedModFilters = {
    status: '',
    severity: '',
    entity: '',
    category: ''
};

// Checkbox Selection State
let selectedModIds = new Set();

// Pagination State
let modCurrentPage = 1;
let modPageSize = 10;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderModStatsGrid();
    initModStatusChart();
    bindEvents();
    await loadReports();
});

function updateDateTimeDisplay() {
    const el = document.getElementById('header-current-datetime');
    if (!el) return;
    const now = new Date();
    const days = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    
    const dayName = days[now.getDay()];
    const monthName = months[now.getMonth()];
    const dateNum = String(now.getDate()).padStart(2, '0');
    const year = now.getFullYear();
    
    let hours = now.getHours();
    const minutes = String(now.getMinutes()).padStart(2, '0');
    const ampm = hours >= 12 ? 'PM' : 'AM';
    hours = hours % 12;
    hours = hours ? hours : 12;
    const strHours = String(hours).padStart(2, '0');
    
    el.textContent = `${dayName}, ${monthName} ${dateNum}, ${year}, ${strHours}:${minutes} ${ampm} (IST)`;
}

function renderModStatsGrid() {
    const grid = document.getElementById('mod-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Reports -->
        <div class="sa-mod-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square blue">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Total Reports</span>
                    <span class="sa-stat-val" id="stat-val-tot-rep">48</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 12%</span>
                        <span style="color:#64748B; font-weight:400;">+5 this week</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 2. Pending Review -->
        <div class="sa-mod-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square orange">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Pending Review</span>
                    <span class="sa-stat-val" id="stat-val-pend-rev">12</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 33%</span>
                        <span style="color:#64748B; font-weight:400;">+3 this week</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 3. Resolved -->
        <div class="sa-mod-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square green">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Resolved</span>
                    <span class="sa-stat-val" id="stat-val-resolved">32</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 23%</span>
                        <span style="color:#64748B; font-weight:400;">+7 this week</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 4. Escalated -->
        <div class="sa-mod-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square red">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Escalated</span>
                    <span class="sa-stat-val" id="stat-val-escalated">4</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 100%</span>
                        <span style="color:#64748B; font-weight:400;">+2 this week</span>
                    </div>
                </div>
            </div>
        </div>
    `;
}

async function loadReports() {
    const defaultReports = [
        { id: '#MOD-001', entityName: 'Alice Walker', entityType: 'User', initials: 'AW', targetItem: 'Inappropriate message', reporter: 'Reported by user', category: 'Harassment', severity: 'High', status: 'Pending' },
        { id: '#MOD-002', entityName: 'Bob Miller', entityType: 'Recruiter', initials: 'BM', targetItem: 'Job posting content', reporter: 'Auto-detected', category: 'Inappropriate Content', severity: 'Medium', status: 'Pending' },
        { id: '#MOD-003', entityName: 'Charlie Davis', entityType: 'User', initials: 'CD', targetItem: 'Profile photo', reporter: 'Reported by user', category: 'Explicit Content', severity: 'High', status: 'In Review' },
        { id: '#MOD-004', entityName: 'Sophia Patel', entityType: 'User', initials: 'SP', targetItem: 'Abusive comment', reporter: 'Reported by user', category: 'Harassment', severity: 'High', status: 'Pending' },
        { id: '#MOD-005', entityName: 'Rohan Jain', entityType: 'Recruiter', initials: 'RJ', targetItem: 'Job description', reporter: 'Auto-detected', category: 'Misleading Information', severity: 'Medium', status: 'Resolved' },
        { id: '#MOD-006', entityName: 'Neha Thomas', entityType: 'User', initials: 'NT', targetItem: 'Profile text', reporter: 'Reported by user', category: 'Hate Speech', severity: 'High', status: 'Escalated' },
        { id: '#MOD-007', entityName: 'Vikram Kumar', entityType: 'Recruiter', initials: 'VK', targetItem: 'Company information', reporter: 'Auto-detected', category: 'Spam', severity: 'Low', status: 'Resolved' },
        { id: '#MOD-008', entityName: 'Priya Singh', entityType: 'User', initials: 'PS', targetItem: 'Message content', reporter: 'Reported by user', category: 'Harassment', severity: 'Medium', status: 'Pending' },
        { id: '#MOD-009', entityName: 'Arjun Mehta', entityType: 'User', initials: 'AM', targetItem: 'Resume attachment', reporter: 'Auto-detected', category: 'Malware / Security', severity: 'High', status: 'In Review' },
        { id: '#MOD-010', entityName: 'Karan Lal', entityType: 'Recruiter', initials: 'KL', targetItem: 'External link', reporter: 'Reported by user', category: 'Phishing', severity: 'High', status: 'Pending' },
        { id: '#MOD-011', entityName: 'Meera Nair', entityType: 'User', initials: 'MN', targetItem: 'Suspicious link in chat', reporter: 'Reported by user', category: 'Phishing', severity: 'High', status: 'Pending' },
        { id: '#MOD-012', entityName: 'Rahul Verma', entityType: 'Recruiter', initials: 'RV', targetItem: 'Offensive language in email', reporter: 'Auto-detected', category: 'Harassment', severity: 'Medium', status: 'In Review' }
    ];

    let statsData = null;

    try {
        let apiReports = null;
        if (window.ModerationAPI) {
            if (typeof window.ModerationAPI.fetchReports === 'function') {
                apiReports = await window.ModerationAPI.fetchReports({ page: 0, size: 50 });
            }
            if (typeof window.ModerationAPI.fetchStats === 'function') {
                statsData = await window.ModerationAPI.fetchStats();
            }
        } else if (window.superAdminApi && typeof window.superAdminApi.getModerationReports === 'function') {
            const res = await window.superAdminApi.getModerationReports(0, 50);
            apiReports = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiReports) && apiReports.length > 0) {
            allModReports = apiReports.map((r, idx) => {
                let status = 'Pending';
                const st = String(r.status || '').toUpperCase();
                if (st === 'RESOLVED' || st === 'PASSED' || st === 'CLOSED') {
                    status = 'Resolved';
                } else if (st === 'INVESTIGATING' || st === 'IN_REVIEW' || st === 'IN REVIEW') {
                    status = 'In Review';
                } else if (st === 'ESCALATED' || st === 'HIGH_PRIORITY') {
                    status = 'Escalated';
                } else {
                    status = 'Pending';
                }

                let severity = 'High';
                const sev = String(r.severity || '').toUpperCase();
                if (sev === 'LOW') severity = 'Low';
                else if (sev === 'MEDIUM') severity = 'Medium';

                const entityName = r.entityName || r.targetTitle || r.targetEmail || r.target || `User #${r.id || idx + 1}`;
                const entityType = r.entityType || r.type || (idx % 2 === 0 ? 'User' : 'Recruiter');
                const targetItem = r.targetItem || r.targetTitle || r.details || r.reason || 'Inappropriate content';
                const reporter = r.reporter || (idx % 2 === 0 ? 'Reported by user' : 'Auto-detected');
                const category = r.category || r.reason || 'Harassment';

                return {
                    id: r.id ? (String(r.id).startsWith('#') ? r.id : `#MOD-${String(r.id).padStart(3, '0')}`) : `#MOD-0${idx + 1}`,
                    entityName: entityName,
                    entityType: entityType,
                    initials: getInitials(entityName),
                    targetItem: targetItem,
                    reporter: reporter,
                    category: category,
                    severity: severity,
                    status: status
                };
            });
        } else {
            allModReports = defaultReports;
        }
    } catch (e) {
        console.warn('API fetch moderation notice:', e);
        allModReports = defaultReports;
    }

    updateModMetricsAndWidgets(statsData);
    applyFilters();
}

function applyFilters() {
    const searchVal = (document.getElementById('mod-search-input')?.value || '').toLowerCase().trim();

    filteredModReports = allModReports.filter(r => {
        if (searchVal) {
            const matchEntity = (r.entityName || '').toLowerCase().includes(searchVal);
            const matchTarget = (r.targetItem || '').toLowerCase().includes(searchVal);
            const matchReporter = (r.reporter || '').toLowerCase().includes(searchVal);
            const matchCat = (r.category || '').toLowerCase().includes(searchVal);
            const matchId = (r.id || '').toLowerCase().includes(searchVal);
            if (!matchEntity && !matchTarget && !matchReporter && !matchCat && !matchId) return false;
        }

        if (drawerSelectedModFilters.status && r.status !== drawerSelectedModFilters.status) return false;
        if (drawerSelectedModFilters.severity && r.severity !== drawerSelectedModFilters.severity) return false;
        if (drawerSelectedModFilters.entity && r.entityType !== drawerSelectedModFilters.entity) return false;
        if (drawerSelectedModFilters.category && r.category !== drawerSelectedModFilters.category) return false;

        return true;
    });

    modCurrentPage = 1;
    renderModerationTable();
}

function renderModerationTable() {
    const tbody = document.getElementById('moderation-table-body');
    const footerText = document.getElementById('showing-reports-text');
    if (!tbody) return;

    if (filteredModReports.length === 0) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center; padding:2.5rem; color:#64748B; font-weight:500;">No moderation reports match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allModReports.length} reports`;
        renderModPagination();
        updateBulkBarUI();
        return;
    }

    const totalItems = filteredModReports.length;
    const totalPages = Math.ceil(totalItems / modPageSize);
    if (modCurrentPage > totalPages) modCurrentPage = totalPages;

    const startIdx = (modCurrentPage - 1) * modPageSize;
    const endIdx = Math.min(startIdx + modPageSize, totalItems);
    const pagedItems = filteredModReports.slice(startIdx, endIdx);

    tbody.innerHTML = pagedItems.map((report, idx) => {
        const isSelected = selectedModIds.has(String(report.id));
        const globalIdx = startIdx + idx + 1;

        let sevClass = 'sa-sev-badge-high';
        if (report.severity === 'Medium') sevClass = 'sa-sev-badge-medium';
        else if (report.severity === 'Low') sevClass = 'sa-sev-badge-low';

        let statusClass = 'sa-status-pill-pending';
        let actionText = 'Review';

        if (report.status === 'In Review') {
            statusClass = 'sa-status-pill-in-review';
            actionText = 'Review';
        } else if (report.status === 'Resolved') {
            statusClass = 'sa-status-pill-resolved';
            actionText = 'View';
        } else if (report.status === 'Escalated') {
            statusClass = 'sa-status-pill-escalated';
            actionText = 'Review';
        }

        return `
            <tr id="mod-row-${report.id.replace('#', '')}" style="${isSelected ? 'background-color:#F1F5F9;' : ''}">
                <td>
                    <input type="checkbox" class="sa-row-check" data-id="${report.id}" ${isSelected ? 'checked' : ''} onchange="toggleModRowSelection('${report.id}', this.checked)" style="cursor:pointer;">
                </td>
                <td style="font-weight:500; color:#64748B;">${globalIdx}</td>
                <td style="font-weight:700; color:#0F172A;">${report.id}</td>
                <td>
                    <div class="sa-cand-cell-flex">
                        <div class="sa-cand-avatar">${report.initials}</div>
                        <div class="sa-cand-meta">
                            <span class="sa-cand-name">${escapeHtml(report.entityName)}</span>
                            <span class="sa-cand-sub">${report.entityType}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#334155; font-weight:500;">${escapeHtml(report.targetItem)}</td>
                <td style="color:#64748B;">${escapeHtml(report.reporter)}</td>
                <td style="color:#334155; font-weight:500;">${escapeHtml(report.category)}</td>
                <td><span class="${sevClass}">${report.severity}</span></td>
                <td><span class="${statusClass}">${report.status}</span></td>
                <td style="text-align:right; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center;">
                        <button class="sa-action-btn-review" onclick="openEditModModal('${report.id}')">${actionText}</button>
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleModActionMenu('${report.id}', event)" title="More Actions">...</button>
                            <div id="mod-action-menu-${report.id.replace('#', '')}" class="sa-action-dropdown-menu hidden">
                                <button onclick="openEditModModal('${report.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Review Details
                                </button>
                                <button onclick="updateSingleModStatus('${report.id}', 'Resolved')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                                    Mark Resolved
                                </button>
                                <button onclick="updateSingleModStatus('${report.id}', 'In Review')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                    Mark In Review
                                </button>
                                <button onclick="updateSingleModStatus('${report.id}', 'Escalated')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                                    Mark Escalated
                                </button>
                                <div class="sa-dropdown-divider"></div>
                                <button class="danger" onclick="deleteSingleModRecord('${report.id}')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete Case
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing ${startIdx + 1} to ${endIdx} of ${totalItems} reports`;
    }

    renderModPagination();
    updateBulkBarUI();
}

function renderModPagination() {
    const container = document.querySelector('.sa-pagination-controls');
    if (!container) return;

    const totalItems = filteredModReports.length;
    const totalPages = Math.ceil(totalItems / modPageSize) || 1;

    let html = `
        <button class="sa-page-btn" ${modCurrentPage <= 1 ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToModPage(${modCurrentPage - 1})">&lt;</button>
    `;

    for (let p = 1; p <= totalPages; p++) {
        if (p === 1 || p === totalPages || (p >= modCurrentPage - 1 && p <= modCurrentPage + 1)) {
            html += `<button class="sa-page-btn ${p === modCurrentPage ? 'active' : ''}" onclick="goToModPage(${p})">${p}</button>`;
        } else if (p === modCurrentPage - 2 || p === modCurrentPage + 2) {
            html += `<span style="color:#94A3B8; font-size:0.75rem;">...</span>`;
        }
    }

    html += `
        <button class="sa-page-btn" ${modCurrentPage >= totalPages ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToModPage(${modCurrentPage + 1})">&gt;</button>
        <select class="sa-filter-select-pill" style="margin-left:8px; padding:4px 8px; font-size:0.75rem;" onchange="changeModPageSize(Number(this.value))">
            <option value="10" ${modPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${modPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${modPageSize === 50 ? 'selected' : ''}>50 per page</option>
        </select>
    `;

    container.innerHTML = html;
}

function goToModPage(p) {
    const totalPages = Math.ceil(filteredModReports.length / modPageSize) || 1;
    if (p < 1 || p > totalPages) return;
    modCurrentPage = p;
    renderModerationTable();
}

function changeModPageSize(size) {
    modPageSize = size;
    modCurrentPage = 1;
    renderModerationTable();
}

/* ==========================================================================
   POP-UP SIDE FILTER DRAWER FUNCTIONS
   ========================================================================== */

function openModFilterDrawer() {
    const backdrop = document.getElementById('mod-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
}

function closeModFilterDrawer() {
    const backdrop = document.getElementById('mod-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
}

function selectModFilterChip(chipEl) {
    if (!chipEl) return;
    const container = chipEl.parentElement;
    if (container) {
        container.querySelectorAll('.sa-filter-chip').forEach(c => c.classList.remove('active'));
    }
    chipEl.classList.add('active');
}

function resetModFilterDrawerChips() {
    const backdrop = document.getElementById('mod-filter-drawer-backdrop');
    if (!backdrop) return;
    backdrop.querySelectorAll('.sa-filter-chips-flex').forEach(flex => {
        const chips = flex.querySelectorAll('.sa-filter-chip');
        chips.forEach((c, idx) => {
            if (idx === 0) c.classList.add('active');
            else c.classList.remove('active');
        });
    });
}

function applyModFilterDrawer() {
    const backdrop = document.getElementById('mod-filter-drawer-backdrop');
    if (!backdrop) return;

    drawerSelectedModFilters = {
        status: '',
        severity: '',
        entity: '',
        category: ''
    };

    backdrop.querySelectorAll('.sa-filter-chip.active').forEach(chip => {
        const group = chip.getAttribute('data-filter');
        const val = chip.getAttribute('data-value') || '';
        if (group && drawerSelectedModFilters.hasOwnProperty(group)) {
            drawerSelectedModFilters[group] = val;
        }
    });

    closeModFilterDrawer();
    applyFilters();
}

function resetModFilters() {
    const searchInput = document.getElementById('mod-search-input');
    if (searchInput) searchInput.value = '';

    drawerSelectedModFilters = { status: '', severity: '', entity: '', category: '' };
    resetModFilterDrawerChips();
    applyFilters();
}

/* ==========================================================================
   CHECKBOX SELECTION & BULK ACTIONS FUNCTIONS
   ========================================================================== */

function toggleSelectAllModReports(masterEl) {
    const totalItems = filteredModReports.length;
    const startIdx = (modCurrentPage - 1) * modPageSize;
    const endIdx = Math.min(startIdx + modPageSize, totalItems);
    const currentPageItems = filteredModReports.slice(startIdx, endIdx);

    if (masterEl.checked) {
        currentPageItems.forEach(item => selectedModIds.add(String(item.id)));
    } else {
        currentPageItems.forEach(item => selectedModIds.delete(String(item.id)));
    }

    renderModerationTable();
}

function toggleModRowSelection(id, isChecked) {
    const strId = String(id);
    if (isChecked) {
        selectedModIds.add(strId);
    } else {
        selectedModIds.delete(strId);
    }

    const safeId = strId.replace('#', '');
    const rowEl = document.getElementById(`mod-row-${safeId}`);
    if (rowEl) {
        rowEl.style.backgroundColor = isChecked ? '#F1F5F9' : '';
    }

    updateBulkBarUI();
}

function updateBulkBarUI() {
    const bulkBar = document.getElementById('mod-bulk-actions-bar');
    const countBadge = document.getElementById('bulk-selected-count');
    const checkAllHeader = document.getElementById('check-all-reports');

    const selectedCount = selectedModIds.size;

    if (bulkBar && countBadge) {
        if (selectedCount > 0) {
            countBadge.textContent = `${selectedCount} report${selectedCount > 1 ? 's' : ''} selected`;
            bulkBar.classList.remove('hidden');
        } else {
            bulkBar.classList.add('hidden');
        }
    }

    if (checkAllHeader) {
        const totalItems = filteredModReports.length;
        if (totalItems === 0) {
            checkAllHeader.checked = false;
        } else {
            const startIdx = (modCurrentPage - 1) * modPageSize;
            const endIdx = Math.min(startIdx + modPageSize, totalItems);
            const currentPageItems = filteredModReports.slice(startIdx, endIdx);
            const allSelected = currentPageItems.length > 0 && currentPageItems.every(i => selectedModIds.has(String(i.id)));
            checkAllHeader.checked = allSelected;
        }
    }
}

function clearModSelections() {
    selectedModIds.clear();
    const checkAllHeader = document.getElementById('check-all-reports');
    if (checkAllHeader) checkAllHeader.checked = false;
    renderModerationTable();
}

function bulkUpdateModStatus(newStatus) {
    if (selectedModIds.size === 0) return;

    allModReports.forEach(item => {
        if (selectedModIds.has(String(item.id))) {
            item.status = newStatus;
        }
    });

    clearModSelections();
    applyFilters();
}

function bulkDeleteModRecords() {
    if (selectedModIds.size === 0) return;
    if (!confirm(`Are you sure you want to delete ${selectedModIds.size} selected report record(s)?`)) return;

    allModReports = allModReports.filter(item => !selectedModIds.has(String(item.id)));
    clearModSelections();
    applyFilters();
}

/* ==========================================================================
   ROW ACTION DROPDOWN & INDIVIDUAL ACTIONS
   ========================================================================== */

function toggleModActionMenu(id, event) {
    if (event) event.stopPropagation();

    const safeId = String(id).replace('#', '');
    const targetMenu = document.getElementById(`mod-action-menu-${safeId}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });

    if (targetMenu && !isAlreadyOpen) {
        targetMenu.classList.remove('hidden');
        targetMenu.classList.remove('open-upwards');

        const triggerBtn = event ? (event.currentTarget || event.target.closest('button')) : targetMenu.parentElement;
        const btnRect = triggerBtn ? triggerBtn.getBoundingClientRect() : targetMenu.parentElement.getBoundingClientRect();

        const spaceBelow = window.innerHeight - btnRect.bottom;
        const spaceAbove = btnRect.top;
        const menuHeight = targetMenu.offsetHeight || 190;

        const row = targetMenu.closest('tr');
        const parentTbody = row ? row.parentElement : null;
        const rows = parentTbody ? Array.from(parentTbody.children) : [];
        const rowIndex = row ? rows.indexOf(row) : -1;

        const isTopRow = (rowIndex === 0 || rowIndex === 1);
        const hasEnoughAboveSpace = spaceAbove > (menuHeight + 40);
        const isConstrainedBelow = spaceBelow < (menuHeight + 20);

        if (!isTopRow && isConstrainedBelow && hasEnoughAboveSpace) {
            targetMenu.classList.add('open-upwards');
        } else {
            targetMenu.classList.remove('open-upwards');
        }
    }
}

document.addEventListener('click', (e) => {
    if (!e.target.closest('.sa-action-dropdown-wrap')) {
        document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => menu.classList.add('hidden'));
    }
});

function updateSingleModStatus(id, newStatus) {
    const item = allModReports.find(i => String(i.id) === String(id));
    if (item) {
        item.status = newStatus;
        applyFilters();
    }
}

function deleteSingleModRecord(id) {
    if (!confirm(`Are you sure you want to delete report ${id}?`)) return;
    allModReports = allModReports.filter(i => String(i.id) !== String(id));
    selectedModIds.delete(String(id));
    applyFilters();
}

/* ==========================================================================
   MODAL & DONUT CHART RENDERING
   ========================================================================== */

function updateModMetricsAndWidgets(statsData = null) {
    const totEl = document.getElementById('stat-val-tot-rep');
    const pendEl = document.getElementById('stat-val-pend-rev');
    const resEl = document.getElementById('stat-val-resolved');
    const escEl = document.getElementById('stat-val-escalated');

    let pend = allModReports.filter(r => r.status === 'Pending').length;
    let review = allModReports.filter(r => r.status === 'In Review').length;
    let resolved = allModReports.filter(r => r.status === 'Resolved').length;
    let escalated = allModReports.filter(r => r.status === 'Escalated').length;
    let total = allModReports.length;

    if (statsData) {
        if (typeof statsData.totalReports === 'number' && statsData.totalReports > 0) {
            total = statsData.totalReports;
        }
        if (typeof statsData.pendingCount === 'number') pend = statsData.pendingCount;
        if (typeof statsData.inReviewCount === 'number') review = statsData.inReviewCount;
        if (typeof statsData.resolvedReports === 'number') resolved = statsData.resolvedReports;
        if (typeof statsData.escalatedCount === 'number') escalated = statsData.escalatedCount;
    }

    const pendingTotal = (pend + review);

    if (totEl) totEl.textContent = total;
    if (pendEl) pendEl.textContent = pendingTotal;
    if (resEl) resEl.textContent = resolved;
    if (escEl) escEl.textContent = escalated;

    // Donut Center Total
    const centerTotEl = document.getElementById('donut-center-total-reports');
    if (centerTotEl) centerTotEl.textContent = total;

    // Donut Legend Values
    const totForPct = total > 0 ? total : (pend + review + resolved + escalated || 1);
    const legPend = document.getElementById('legend-val-pending');
    const legRev = document.getElementById('legend-val-review');
    const legRes = document.getElementById('legend-val-resolved');
    const legEsc = document.getElementById('legend-val-escalated');

    if (legPend) legPend.textContent = `${pend} (${((pend / totForPct) * 100).toFixed(1)}%)`;
    if (legRev) legRev.textContent = `${review} (${((review / totForPct) * 100).toFixed(1)}%)`;
    if (legRes) legRes.textContent = `${resolved} (${((resolved / totForPct) * 100).toFixed(1)}%)`;
    if (legEsc) legEsc.textContent = `${escalated} (${((escalated / totForPct) * 100).toFixed(1)}%)`;

    initModStatusChart(pend, review, resolved, escalated);
    renderRecentActivityWidget();
}

function renderRecentActivityWidget() {
    const container = document.getElementById('recent-activity-container');
    if (!container) return;

    const list = allModReports.slice(0, 5);
    if (list.length === 0) {
        container.innerHTML = `<div style="padding: 1.5rem; text-align: center; color: #94A3B8; font-size: 0.85rem;">No recent moderation activity</div>`;
        return;
    }

    const timeAgoList = ['2 hours ago', '4 hours ago', '1 day ago', '1 day ago', '2 days ago'];

    container.innerHTML = list.map((item, idx) => {
        let title = 'New report submitted';
        let subText = `${escapeHtml(item.targetItem)} • ${timeAgoList[idx % 5]}`;
        let bg = '#FEF2F2';
        let color = '#DC2626';
        let iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>`;

        if (item.status === 'In Review') {
            title = 'Report status updated';
            subText = `${item.id} → In Review • ${timeAgoList[idx % 5]}`;
            bg = '#FFFBEB';
            color = '#D97706';
            iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>`;
        } else if (item.status === 'Resolved') {
            title = 'Report resolved';
            subText = `${item.id} • ${timeAgoList[idx % 5]}`;
            bg = '#ECFDF5';
            color = '#059669';
            iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>`;
        } else if (item.status === 'Escalated') {
            title = 'Report escalated';
            subText = `${item.id} • ${timeAgoList[idx % 5]}`;
            bg = '#FEF2F2';
            color = '#DC2626';
            iconSvg = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`;
        }

        return `
            <div class="sa-mod-activity-item">
                <div class="sa-mod-activity-avatar" style="background:${bg}; color:${color};">
                    ${iconSvg}
                </div>
                <div class="sa-mod-activity-meta">
                    <span class="sa-mod-activity-title">${title}</span>
                    <span class="sa-mod-activity-sub">${subText}</span>
                </div>
            </div>
        `;
    }).join('');
}

function initModStatusChart(pend = 12, rev = 8, res = 32, esc = 4) {
    const canvas = document.getElementById('modStatusChart');
    if (!canvas) return;

    if (modStatusChartInstance) modStatusChartInstance.destroy();

    modStatusChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['Pending', 'In Review', 'Resolved', 'Escalated'],
            datasets: [{
                data: [pend, rev, res, esc],
                backgroundColor: ['#F59E0B', '#3B82F6', '#10B981', '#EF4444'],
                borderWidth: 0
            }]
        },
        options: {
            responsive: false,
            cutout: '76%',
            plugins: {
                legend: { display: false },
                tooltip: { backgroundColor: '#0F172A' }
            }
        }
    });
}

function bindEvents() {
    const searchInput = document.getElementById('mod-search-input');
    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    // Modal bindings
    const modal = document.getElementById('mod-modal');
    const form = document.getElementById('mod-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-review-modal' || e.target.closest('#btn-open-review-modal')) {
            openCreateModModal();
        }
        if (e.target.id === 'btn-close-mod-modal' || e.target.closest('#btn-close-mod-modal') ||
            e.target.id === 'btn-cancel-mod-modal' || e.target.closest('#btn-cancel-mod-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('mod-input-edit-id')?.value;
            const entity = document.getElementById('mod-input-entity')?.value.trim();
            const target = document.getElementById('mod-input-target')?.value.trim();
            const category = document.getElementById('mod-input-category')?.value;
            const severity = document.getElementById('mod-input-severity')?.value;
            const status = document.getElementById('mod-input-status')?.value;

            if (entity && target) {
                if (editId) {
                    const report = allModReports.find(r => String(r.id) === String(editId));
                    if (report) {
                        report.entityName = entity;
                        report.targetItem = target;
                        report.category = category;
                        report.severity = severity;
                        report.status = status;
                    }
                } else {
                    allModReports.unshift({
                        id: `#MOD-0${Math.floor(11 + Math.random() * 50)}`,
                        entityName: entity,
                        entityType: 'User',
                        initials: getInitials(entity),
                        targetItem: target,
                        reporter: 'Reported by user',
                        category: category || 'Harassment',
                        severity: severity || 'High',
                        status: status || 'Pending'
                    });
                }
                applyFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateModModal() {
    const modal = document.getElementById('mod-modal');
    const titleText = document.getElementById('mod-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-mod-modal');
    const editIdInput = document.getElementById('mod-input-edit-id');
    const form = document.getElementById('mod-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = 'New Moderation Review';
    if (submitBtn) submitBtn.textContent = 'Save Review';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditModModal(id) {
    const report = allModReports.find(r => String(r.id) === String(id));
    const modal = document.getElementById('mod-modal');
    const titleText = document.getElementById('mod-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-mod-modal');
    const editIdInput = document.getElementById('mod-input-edit-id');
    const entityInput = document.getElementById('mod-input-entity');
    const targetInput = document.getElementById('mod-input-target');
    const catSelect = document.getElementById('mod-input-category');
    const sevSelect = document.getElementById('mod-input-severity');
    const statusSelect = document.getElementById('mod-input-status');

    if (report) {
        if (editIdInput) editIdInput.value = report.id;
        if (entityInput) entityInput.value = report.entityName || '';
        if (targetInput) targetInput.value = report.targetItem || '';
        if (catSelect) catSelect.value = report.category || 'Harassment';
        if (sevSelect) sevSelect.value = report.severity || 'High';
        if (statusSelect) statusSelect.value = report.status || 'Pending';
        if (titleText) titleText.textContent = `Review Report ${report.id}`;
        if (submitBtn) submitBtn.textContent = 'Save Changes';
    }

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function getInitials(name) {
    if (!name) return 'C';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }
    return parts[0].substring(0, 2).toUpperCase();
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
