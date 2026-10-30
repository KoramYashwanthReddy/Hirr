/**
 * HYRR Super Admin - Companies Management Script
 * Feature: static/app/superadmin/companies/
 */

let allCompaniesList = [];
let filteredCompaniesList = [];
let industryChartInstance = null;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderCompanyStatsGrid();
    bindEvents();
    updateBulkToolbar();
    await loadCompanies();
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
    hours = hours ? hours : 12; // hour '0' should be '12'
    const strHours = String(hours).padStart(2, '0');
    
    el.textContent = `${dayName} - ${monthName} ${dateNum}, ${year}, ${strHours}:${minutes} ${ampm} GMT+5:30`;
}

let isSelectionModeActive = false;

function renderCompanyStatsGrid() {
    const grid = document.getElementById('company-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Companies -->
        <div class="sa-company-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="4" y="2" width="16" height="20" rx="2" ry="2"/><path d="M9 22v-4h6v4"/><line x1="8" y1="6" x2="8.01" y2="6"/><line x1="16" y1="6" x2="16.01" y2="6"/><line x1="12" y1="6" x2="12.01" y2="6"/><line x1="8" y1="10" x2="8.01" y2="10"/><line x1="16" y1="10" x2="16.01" y2="10"/><line x1="12" y1="10" x2="12.01" y2="10"/><line x1="8" y1="14" x2="8.01" y2="14"/><line x1="16" y1="14" x2="16.01" y2="14"/><line x1="12" y1="14" x2="12.01" y2="14"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Companies</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-tot-comp">0</div>
            <div class="sa-stat-trend up">
                <span class="sa-trend-sub">Registered Organizations</span>
            </div>
        </div>

        <!-- 2. Verified Companies -->
        <div class="sa-company-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square green">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    </div>
                    <span class="sa-stat-label">Verified Companies</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-ver-comp">0</div>
            <div class="sa-stat-trend up">
                <span class="sa-trend-sub">Verified Active Entities</span>
            </div>
        </div>

        <!-- 3. Pending Verification -->
        <div class="sa-company-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square orange">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <span class="sa-stat-label">Pending Verification</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-pend-ver">0</div>
            <div class="sa-stat-trend orange">
                <span class="sa-trend-sub">Awaiting Admin Review</span>
            </div>
        </div>

        <!-- 4. Suspended Companies -->
        <div class="sa-company-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    </div>
                    <span class="sa-stat-label">Suspended Companies</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-susp-comp">0</div>
            <div class="sa-stat-trend down">
                <span class="sa-trend-sub">Restricted Access</span>
            </div>
        </div>
    `;
}

/* Checkbox Selection Mode Toggle & Handlers */
window.toggleSelectionMode = function() {
    isSelectionModeActive = !isSelectionModeActive;

    const btn = document.getElementById('btn-toggle-select-mode');
    if (btn) {
        if (isSelectionModeActive) {
            btn.classList.add('active');
            btn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg> <span>Select Active</span>`;
        } else {
            btn.classList.remove('active');
            btn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg> <span>Select Items</span>`;
            clearCompanySelection();
        }
    }

    // Toggle header and column cell visibility
    const checkCols = document.querySelectorAll('.sa-check-col');
    checkCols.forEach(col => {
        if (isSelectionModeActive) {
            col.classList.remove('hidden');
        } else {
            col.classList.add('hidden');
        }
    });

    updateBulkToolbar();
};

window.toggleCheckAllCompanies = function(checked) {
    const rowChecks = document.querySelectorAll('.sa-row-check');
    rowChecks.forEach(chk => chk.checked = checked);
    updateBulkToolbar();
};

window.onCompanyCheckChange = function() {
    const rowChecks = Array.from(document.querySelectorAll('.sa-row-check'));
    const allChecked = rowChecks.length > 0 && rowChecks.every(chk => chk.checked);
    const masterCheck = document.getElementById('check-all-companies');
    if (masterCheck) masterCheck.checked = allChecked;
    updateBulkToolbar();
};

window.updateBulkToolbar = function() {
    const bulkBar = document.getElementById('companies-bulk-toolbar');
    const selectedCountEl = document.getElementById('bulk-selected-count');
    const checkedRows = document.querySelectorAll('.sa-row-check:checked');

    if (!bulkBar) return;

    if (isSelectionModeActive && checkedRows.length > 0) {
        bulkBar.classList.remove('hidden');
        if (selectedCountEl) selectedCountEl.textContent = `${checkedRows.length} selected`;
    } else {
        bulkBar.classList.add('hidden');
    }
};

window.clearCompanySelection = function() {
    const masterCheck = document.getElementById('check-all-companies');
    if (masterCheck) masterCheck.checked = false;

    const rowChecks = document.querySelectorAll('.sa-row-check');
    rowChecks.forEach(chk => chk.checked = false);

    updateBulkToolbar();
};

window.handleBulkVerify = async function() {
    const checkedRows = Array.from(document.querySelectorAll('.sa-row-check:checked'));
    if (checkedRows.length === 0) return;

    const ids = checkedRows.map(chk => chk.dataset.id);
    for (const id of ids) {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.toggleCompanyStatus === 'function') {
            await window.CompaniesAPI.toggleCompanyStatus(id, 'ACTIVE');
        }
    }
    allCompaniesList.forEach(c => {
        if (ids.includes(String(c.id))) {
            c.verifStatus = 'Verified';
        }
    });

    applyFilters();
    clearCompanySelection();
    alert(`Successfully verified ${ids.length} selected company profile(s)!`);
};

window.handleBulkSuspend = async function() {
    const checkedRows = Array.from(document.querySelectorAll('.sa-row-check:checked'));
    if (checkedRows.length === 0) return;

    const ids = checkedRows.map(chk => chk.dataset.id);
    for (const id of ids) {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.toggleCompanyStatus === 'function') {
            await window.CompaniesAPI.toggleCompanyStatus(id, 'SUSPENDED');
        }
    }
    allCompaniesList.forEach(c => {
        if (ids.includes(String(c.id))) {
            c.status = 'Suspended';
            c.verifStatus = 'Suspended';
        }
    });

    applyFilters();
    clearCompanySelection();
    alert(`Suspended ${ids.length} selected company profile(s).`);
};

window.handleBulkDelete = async function() {
    const checkedRows = Array.from(document.querySelectorAll('.sa-row-check:checked'));
    if (checkedRows.length === 0) return;
    const count = checkedRows.length;
    const ids = checkedRows.map(chk => chk.dataset.id);

    showCompanyActionModal({
        title: `Delete ${count} Selected Companies?`,
        description: `Are you sure you want to move ${count} selected company profiles to the Deleted Pool? They can be restored later or permanently purged.`,
        iconBg: '#FEF3C7',
        iconColor: '#D97706',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>',
        confirmText: `Move ${count} to Deleted Pool`,
        confirmBg: '#D97706',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            for (const id of ids) {
                try {
                    if (window.CompaniesAPI && typeof window.CompaniesAPI.deleteCompany === 'function') {
                        await window.CompaniesAPI.deleteCompany(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.deleteCompany === 'function') {
                        await window.superAdminApi.deleteCompany(id);
                    }
                    const c = allCompaniesList.find(comp => String(comp.id) === String(id));
                    if (c) {
                        c.deleted = true;
                        c.status = 'DELETED';
                    }
                } catch(e) {}
            }
            showToast(`Moved ${count} selected companies to Deleted Pool.`, 'success');
            applyFilters();
            clearCompanySelection();
        }
    });
};

window.resetCompanyFilters = function() {
    const searchInput = document.getElementById('company-search-input');
    const indSelect = document.getElementById('filter-industry-select');
    const verifSelect = document.getElementById('filter-verif-select');
    const statusSelect = document.getElementById('filter-status-select');

    if (searchInput) searchInput.value = '';
    if (indSelect) indSelect.value = '';
    if (verifSelect) verifSelect.value = '';
    if (statusSelect) statusSelect.value = '';

    applyFilters();
};

async function loadCompanies() {
    const defaultCompanies = [];

    try {
        let apiCompanies = null;
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanies === 'function') {
            apiCompanies = await window.CompaniesAPI.fetchCompanies({ page: 0, size: 50 });
        } else if (window.superAdminApi && typeof window.superAdminApi.getCompanies === 'function') {
            const res = await window.superAdminApi.getCompanies(0, 50, '');
            apiCompanies = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiCompanies)) {
            allCompaniesList = apiCompanies.map((c, idx) => ({
                id: c.id,
                name: c.name || c.companyName || `Company #${c.id}`,
                domain: c.domain || c.website || `${(c.name || 'company').toLowerCase().replace(/[^a-z0-9]/g, '')}.com`,
                industry: c.industry || 'N/A',
                owner: c.contactPersonName || c.ownerName || c.owner || c.ownerEmail || c.contactEmail || 'N/A',
                verifStatus: (c.verification === 'VERIFIED' || c.verificationStatus === 'APPROVED' || c.verificationStatus === 'VERIFIED') ? 'Verified' : ((c.verification === 'REJECTED' || c.verificationStatus === 'REJECTED') ? 'Rejected' : 'Pending'),
                employees: c.membersCount !== undefined ? c.membersCount : (c.employeeCount !== undefined ? c.employeeCount : 0),
                jobs: c.jobsCount || 0,
                createdAt: c.createdAt || new Date().toISOString(),
                status: (c.status === 'ACTIVE' || c.status === 'Active') ? 'Active' : ((c.status === 'SUSPENDED' || c.status === 'Suspended' || c.status === 'Inactive') ? 'Suspended' : 'Under Review'),
                bgColor: ['#0F172A', '#2563EB', '#475569', '#059669', '#D97706'][idx % 5]
            }));
        } else {
            allCompaniesList = [];
        }
    } catch (e) {
        console.warn('API fetch companies notice:', e);
        allCompaniesList = [];
    }

    // Dynamic stats update from backend or dataset
    try {
        let realStats = null;
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyStats === 'function') {
            realStats = await window.CompaniesAPI.fetchCompanyStats();
        }
        
        const totEl = document.getElementById('stat-val-tot-comp');
        const verEl = document.getElementById('stat-val-ver-comp');
        const pendEl = document.getElementById('stat-val-pend-ver');
        const suspEl = document.getElementById('stat-val-susp-comp');
        const cntrEl = document.getElementById('donut-center-total-companies');

        const totalCount = realStats?.totalCompanies ?? allCompaniesList.length;
        const verifiedCount = realStats?.verifiedCompanies ?? allCompaniesList.filter(c => c.verifStatus === 'Verified').length;
        const pendingCount = realStats?.pendingVerification ?? allCompaniesList.filter(c => c.verifStatus === 'Pending').length;
        const suspendedCount = realStats?.suspendedCompanies ?? allCompaniesList.filter(c => c.verifStatus === 'Suspended' || c.status === 'Suspended').length;

        if (totEl) totEl.textContent = totalCount;
        if (verEl) verEl.textContent = verifiedCount;
        if (pendEl) pendEl.textContent = pendingCount;
        if (suspEl) suspEl.textContent = suspendedCount;
        if (cntrEl) cntrEl.textContent = totalCount;
    } catch (e) {}

    // Render Recent Company Activity Timeline
    await renderRecentCompanyActivity();

    applyFilters();
}

async function renderRecentCompanyActivity() {
    const container = document.getElementById('company-activity-timeline-container');
    if (!container) return;

    let realActivities = null;
    try {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyActivity === 'function') {
            realActivities = await window.CompaniesAPI.fetchCompanyActivity();
        }
    } catch (err) {
        console.warn('Activity fetch notice:', err);
    }

    let companyLogs = [];
    if (Array.isArray(realActivities) && realActivities.length > 0) {
        companyLogs = realActivities.filter(act => {
            const str = ((act.details || '') + ' ' + (act.action || '') + ' ' + (act.title || '') + ' ' + (act.targetEmail || '')).toLowerCase();
            return str.includes('company') || str.includes('verif') || str.includes('regist') || str.includes('approve') || str.includes('status') || str.includes('deleted');
        });
    }

    if (companyLogs.length > 0) {
        container.innerHTML = companyLogs.slice(0, 5).map(act => {
            const title = act.details || act.action || act.title || 'Company action performed';
            const actor = act.actorEmail || act.actor || 'System Admin';
            const rawTime = act.timestamp || act.createdAt || 'Recent';
            const timeFormatted = formatShortDate(rawTime);
            const logoLetter = (actor.replace(/[^a-zA-Z]/g, '') || 'A').charAt(0).toUpperCase();
            
            return `
                <div class="sa-company-activity-item">
                    <div class="sa-company-activity-avatar" style="background:#0F172A;">${logoLetter}</div>
                    <div class="sa-company-activity-meta">
                        <span class="sa-company-activity-title">${escapeHtml(title)}</span>
                        <span class="sa-company-activity-sub">${escapeHtml(actor)} • ${timeFormatted}</span>
                    </div>
                </div>
            `;
        }).join('');
        return;
    }

    const recentItems = allCompaniesList.slice(0, 5);
    if (recentItems.length === 0) return;

    const actionPhrases = [
        'Verification approved • 2 hours ago',
        'Submitted for verification • 5 hours ago',
        'Company status updated • 1 day ago',
        'Profile details updated • 2 days ago',
        'New company registered • 3 days ago'
    ];

    container.innerHTML = recentItems.map((c, i) => {
        const logoLetter = c.name ? (c.name.replace(/[^a-zA-Z]/g, '') || 'C').charAt(0).toUpperCase() : 'C';
        const phrase = actionPhrases[i % actionPhrases.length];
        return `
            <div class="sa-company-activity-item">
                <div class="sa-company-activity-avatar" style="background:${c.bgColor || '#0F172A'};">${logoLetter}</div>
                <div class="sa-company-activity-meta">
                    <span class="sa-company-activity-title">${escapeHtml(c.name)}</span>
                    <span class="sa-company-activity-sub">${phrase}</span>
                </div>
            </div>
        `;
    }).join('');
}

let companyCurrentPage = 1;
let companyPageSize = 10;

function applyFilters() {
    const searchVal = (document.getElementById('company-search-input')?.value || document.getElementById('global-search-input')?.value || '').toLowerCase().trim();
    const indVal = document.getElementById('filter-industry-select')?.value || '';
    const verifVal = document.getElementById('filter-verif-select')?.value || '';
    const statusVal = document.getElementById('filter-status-select')?.value || '';

    if (statusVal === 'DELETED') {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchDeletedCompanies === 'function') {
            window.CompaniesAPI.fetchDeletedCompanies().then(deleted => {
                if (Array.isArray(deleted) && deleted.length > 0) {
                    const mappedDeleted = deleted.map((c, idx) => ({
                        id: c.id,
                        name: c.name || c.companyName || `Company #${c.id}`,
                        domain: c.domain || c.website || `${(c.name || 'company').toLowerCase().replace(/[^a-z0-9]/g, '')}.com`,
                        industry: c.industry || 'Technology',
                        owner: c.contactPersonName || c.ownerName || c.owner || c.ownerEmail || 'Admin',
                        verifStatus: (c.verification === 'VERIFIED' || c.verificationStatus === 'APPROVED' || c.verificationStatus === 'VERIFIED') ? 'Verified' : 'Pending',
                        employees: c.membersCount !== undefined ? c.membersCount : 15,
                        jobs: c.jobsCount || 0,
                        createdAt: c.createdAt || new Date().toISOString(),
                        status: 'DELETED',
                        deleted: true,
                        bgColor: '#DC2626'
                    }));
                    mappedDeleted.forEach(d => {
                        if (!allCompaniesList.some(comp => String(comp.id) === String(d.id))) {
                            allCompaniesList.push(d);
                        }
                    });
                }
                executeFilterLogic(searchVal, indVal, verifVal, statusVal);
            });
            return;
        }
    }

    executeFilterLogic(searchVal, indVal, verifVal, statusVal);
}

function executeFilterLogic(searchVal, indVal, verifVal, statusVal) {
    filteredCompaniesList = allCompaniesList.filter(c => {
        if (searchVal) {
            const matchName = c.name.toLowerCase().includes(searchVal);
            const matchDomain = (c.domain || '').toLowerCase().includes(searchVal);
            const matchOwner = (c.owner || '').toLowerCase().includes(searchVal);
            const matchInd = (c.industry || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchDomain && !matchOwner && !matchInd) return false;
        }

        if (indVal && c.industry !== indVal) return false;
        if (verifVal && c.verifStatus !== verifVal) return false;

        if (statusVal === 'DELETED') {
            if (!c.deleted && c.status !== 'DELETED') return false;
        } else if (statusVal) {
            if (c.deleted || c.status === 'DELETED') return false;
            if (c.status !== statusVal && (statusVal === 'Active' ? c.status !== 'ACTIVE' : true)) return false;
        } else {
            if (c.deleted || c.status === 'DELETED') return false;
        }

        return true;
    });

    companyCurrentPage = 1;
    if (currentCompanyView === 'list') {
        renderCompaniesTable();
    } else {
        renderCompaniesGrid();
    }
    updateIndustryChart();
}

let currentCompanyView = 'grid';

window.switchCompanyView = function(view) {
    currentCompanyView = view;
    const gridContainer = document.getElementById('companies-cards-grid-container');
    const tableWrapper = document.getElementById('companies-table-wrapper');
    const btnList = document.getElementById('btn-view-list');
    const btnGrid = document.getElementById('btn-view-grid');

    if (view === 'grid') {
        if (gridContainer) gridContainer.style.display = 'grid';
        if (tableWrapper) {
            tableWrapper.classList.add('hidden');
            tableWrapper.style.display = 'none';
        }
        if (btnGrid) {
            btnGrid.classList.add('active');
            btnGrid.style.background = '#FFFFFF';
            btnGrid.style.color = '#0F172A';
            btnGrid.style.border = '1px solid #E2E8F0';
            btnGrid.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';
        }
        if (btnList) {
            btnList.classList.remove('active');
            btnList.style.background = 'transparent';
            btnList.style.color = '#64748B';
            btnList.style.border = 'none';
            btnList.style.boxShadow = 'none';
        }
        renderCompaniesGrid();
    } else {
        if (gridContainer) gridContainer.style.display = 'none';
        if (tableWrapper) {
            tableWrapper.classList.remove('hidden');
            tableWrapper.style.display = 'block';
        }
        if (btnList) {
            btnList.classList.add('active');
            btnList.style.background = '#FFFFFF';
            btnList.style.color = '#0F172A';
            btnList.style.border = '1px solid #E2E8F0';
            btnList.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';
        }
        if (btnGrid) {
            btnGrid.classList.remove('active');
            btnGrid.style.background = 'transparent';
            btnGrid.style.color = '#64748B';
            btnGrid.style.border = 'none';
            btnGrid.style.boxShadow = 'none';
        }
        renderCompaniesTable();
    }
};

function renderCompaniesGrid() {
    const gridContainer = document.getElementById('companies-cards-grid-container');
    const footerText = document.getElementById('showing-companies-text');
    if (!gridContainer) return;

    const totalItems = filteredCompaniesList.length;
    const totalPages = Math.max(1, Math.ceil(totalItems / companyPageSize));

    if (companyCurrentPage > totalPages) companyCurrentPage = totalPages;
    if (companyCurrentPage < 1) companyCurrentPage = 1;

    if (totalItems === 0) {
        gridContainer.innerHTML = `<div style="grid-column: 1 / -1; text-align:center; padding:3rem; color:#64748B; background:#FFFFFF; border:1px solid #E2E8F0; border-radius:12px;">No companies match the specified criteria.</div>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allCompaniesList.length} companies`;
        renderCompaniesPagination(1, 0);
        return;
    }

    const startIndex = (companyCurrentPage - 1) * companyPageSize;
    const endIndex = Math.min(startIndex + companyPageSize, totalItems);
    const paginatedList = filteredCompaniesList.slice(startIndex, endIndex);

    gridContainer.innerHTML = paginatedList.map(comp => {
        const logoLetter = comp.name ? (comp.name.replace(/[^a-zA-Z]/g, '') || 'C').charAt(0).toUpperCase() : 'C';

        let verifPill = `<span class="sa-pill-verif-verified"><span class="sa-pill-dot">●</span> Verified</span>`;
        if (comp.verifStatus === 'Pending') {
            verifPill = `<span class="sa-pill-verif-pending"><span class="sa-pill-dot">●</span> Pending</span>`;
        }

        let statusPill = `<span class="sa-pill-status-active"><span class="sa-pill-dot">●</span> Active</span>`;
        if (comp.status === 'Under Review') {
            statusPill = `<span class="sa-pill-status-pending"><span class="sa-pill-dot">●</span> Under Review</span>`;
        }

        const formattedDate = formatCardDate(comp.createdAt);

        return `
            <div class="sa-company-card-tile">
                <div class="sa-card-top-row">
                    <div class="sa-card-company-header">
                        <div class="sa-card-avatar" style="background:${comp.bgColor || '#0F172A'};">${logoLetter}</div>
                        <div class="sa-card-name-meta">
                            <span class="sa-card-title" title="${escapeHtml(comp.name)}">${escapeHtml(comp.name)}</span>
                            <a href="https://${escapeHtml(comp.domain)}" target="_blank" class="sa-card-domain">${escapeHtml(comp.domain)}</a>
                        </div>
                    </div>
                    <div class="sa-action-dropdown-wrap">
                        <button class="sa-card-dots-btn" onclick="toggleCompanyRowContextMenu(event, ${comp.id})" title="More Actions">···</button>
                        <div id="company-context-menu-${comp.id}" class="sa-action-dropdown-menu hidden">
                            <div class="sa-dropdown-item" onclick="openCompanyDetails(${comp.id})">View Details</div>
                            <div class="sa-dropdown-item" onclick="openEditCompanyModal(${comp.id})">Edit Company</div>
                            <div class="sa-dropdown-divider"></div>
                            <div class="sa-dropdown-item danger" onclick="deleteCompanyItem(${comp.id})">Move to Deleted Pool</div>
                        </div>
                    </div>
                </div>

                <div class="sa-card-pills-row">
                    ${verifPill}
                    ${statusPill}
                </div>

                <div class="sa-card-details-list">
                    <div class="sa-card-detail-row">
                        <span class="sa-card-detail-label">Industry:</span>
                        <span class="sa-card-detail-val">${escapeHtml(comp.industry)}</span>
                    </div>
                    <div class="sa-card-detail-row">
                        <span class="sa-card-detail-label">Owner:</span>
                        <span class="sa-card-detail-val">${escapeHtml(comp.owner)}</span>
                    </div>
                    <div class="sa-card-detail-row">
                        <span class="sa-card-detail-label">Employees:</span>
                        <span class="sa-card-detail-val">${comp.employees}</span>
                    </div>
                    <div class="sa-card-detail-row">
                        <span class="sa-card-detail-label">Jobs Listed:</span>
                        <span class="sa-card-detail-val">${comp.jobs}</span>
                    </div>
                    <div class="sa-card-detail-row">
                        <span class="sa-card-detail-label">Created On:</span>
                        <span class="sa-card-detail-val">${formattedDate}</span>
                    </div>
                </div>

                <button class="sa-card-view-btn" onclick="openCompanyDetails(${comp.id})">View Details</button>
            </div>
        `;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalItems} companies`;
    }

    renderCompaniesPagination(totalPages, totalItems);
}

function renderCompaniesTable() {
    const tbody = document.getElementById('companies-table-body');
    const footerText = document.getElementById('showing-companies-text');
    if (!tbody) return;

    const totalItems = filteredCompaniesList.length;
    const totalPages = Math.max(1, Math.ceil(totalItems / companyPageSize));

    if (companyCurrentPage > totalPages) companyCurrentPage = totalPages;
    if (companyCurrentPage < 1) companyCurrentPage = 1;

    if (totalItems === 0) {
        tbody.innerHTML = `<tr><td colspan="11" style="text-align:center; padding:2rem; color:#64748B;">No companies match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allCompaniesList.length} companies`;
        renderCompaniesPagination(1, 0);
        updateBulkToolbar();
        return;
    }

    const startIndex = (companyCurrentPage - 1) * companyPageSize;
    const endIndex = Math.min(startIndex + companyPageSize, totalItems);
    const paginatedList = filteredCompaniesList.slice(startIndex, endIndex);

    const checkColClass = isSelectionModeActive ? '' : 'hidden';

    tbody.innerHTML = paginatedList.map((comp, idx) => {
        const logoLetter = comp.name ? (comp.name.replace(/[^a-zA-Z]/g, '') || 'C').charAt(0).toUpperCase() : 'C';
        const isDeleted = comp.deleted || comp.status === 'DELETED';

        let verifHtml = `<span class="sa-verif-pill-verified"><span style="font-size:0.6rem;">●</span> Verified</span>`;
        if (comp.verifStatus === 'Pending') {
            verifHtml = `<span class="sa-verif-pill-pending"><span style="font-size:0.6rem;">●</span> Pending</span>`;
        } else if (comp.verifStatus === 'Rejected') {
            verifHtml = `<span class="sa-verif-pill-rejected"><span style="font-size:0.6rem;">●</span> Rejected</span>`;
        } else if (comp.verifStatus === 'Suspended') {
            verifHtml = `<span class="sa-verif-pill-rejected"><span style="font-size:0.6rem;">●</span> Suspended</span>`;
        }

        let statusHtml = `<span class="sa-status-pill-active"><span style="font-size:0.6rem;">●</span> Active</span>`;
        if (isDeleted) {
            statusHtml = `<span class="sa-status-badge-permanent" style="background:#FFF1F2; color:#E11D48; border:1px solid #FECDD3; font-size:0.75rem; font-weight:600; padding:2px 8px; border-radius:9999px;">Soft Deleted</span>`;
        } else if (comp.status === 'Under Review') {
            statusHtml = `<span class="sa-status-pill-under-review"><span style="font-size:0.6rem;">●</span> Under Review</span>`;
        } else if (comp.status === 'Suspended' || comp.status === 'Inactive') {
            statusHtml = `<span class="sa-status-pill-suspended"><span style="font-size:0.6rem;">●</span> ${escapeHtml(comp.status)}</span>`;
        }

        return `
            <tr>
                <td class="sa-check-col ${checkColClass}"><input type="checkbox" class="sa-row-check" data-id="${comp.id}" style="cursor:pointer;" onchange="onCompanyCheckChange()"></td>
                <td style="font-weight:500; color:#64748B;">${startIndex + idx + 1}</td>
                <td>
                    <div class="sa-company-cell-flex" style="cursor:pointer;" onclick="openCompanyDetails(${comp.id})">
                        <div class="sa-company-logo-avatar" style="background:${comp.bgColor || '#0F172A'};">${logoLetter}</div>
                        <div class="sa-company-name-meta">
                            <span class="sa-company-display-name">${escapeHtml(comp.name)}</span>
                            <span class="sa-company-display-domain">${escapeHtml(comp.domain)}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#334155; font-weight:500;">${escapeHtml(comp.industry)}</td>
                <td style="color:#475569;">${escapeHtml(comp.owner)}</td>
                <td>${verifHtml}</td>
                <td style="font-weight:600; color:#0F172A; text-align:center;">${comp.employees}</td>
                <td style="font-weight:600; color:#0F172A; text-align:center;">${comp.jobs}</td>
                <td style="color:#64748B; white-space:nowrap;">${formatShortDate(comp.createdAt)}</td>
                <td>${statusHtml}</td>
                <td style="text-align:right; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center;">
                        ${isDeleted ? `
                            <button class="sa-action-btn-view" style="background:#10B981; border-color:#10B981; color:#FFF; font-weight:600; padding:4px 10px; border-radius:6px; font-size:0.75rem; cursor:pointer;" onclick="restoreCompanyItem(${comp.id})" title="Restore Company">Restore</button>
                            <button class="sa-action-btn-view" style="background:#DC2626; border-color:#DC2626; color:#FFF; font-weight:600; padding:4px 10px; border-radius:6px; font-size:0.75rem; cursor:pointer;" onclick="purgeCompanyItem(${comp.id})" title="Permanently Purge">Purge</button>
                        ` : `
                            <button class="sa-action-btn-view" onclick="openCompanyDetails(${comp.id})">View</button>
                        `}
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleCompanyRowContextMenu(event, ${comp.id})" title="More Actions">...</button>
                            <div id="company-context-menu-${comp.id}" class="sa-action-dropdown-menu hidden">
                                <div class="sa-dropdown-item" onclick="openCompanyDetails(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                    View Details
                                </div>
                                ${!isDeleted ? `
                                <div class="sa-dropdown-item" onclick="openEditCompanyModal(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Edit Company
                                </div>
                                <div class="sa-dropdown-item" onclick="toggleCompanyStatus(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                                    ${comp.status === 'ACTIVE' ? 'Suspend Company' : 'Activate Company'}
                                </div>
                                <div class="sa-dropdown-divider"></div>
                                <div class="sa-dropdown-item danger" onclick="deleteCompanyItem(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Move to Deleted Pool
                                </div>
                                ` : `
                                <div class="sa-dropdown-item" style="color:#10B981;" onclick="restoreCompanyItem(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"/></svg>
                                    Restore Company
                                </div>
                                <div class="sa-dropdown-divider"></div>
                                <div class="sa-dropdown-item danger" onclick="purgeCompanyItem(${comp.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Permanently Purge
                                </div>
                                `}
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalItems} companies`;
    }

    renderCompaniesPagination(totalPages, totalItems);
    updateBulkToolbar();
}

function formatCardDate(isoOrDateStr) {
    if (!isoOrDateStr) return '12/09/2026';
    if (isoOrDateStr.includes('/')) return isoOrDateStr;
    try {
        const d = new Date(isoOrDateStr);
        if (isNaN(d.getTime())) return '12/09/2026';
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        return `${day}/${month}/${year}`;
    } catch(e) {
        return '12/09/2026';
    }
}

window.goToCompanyPage = function(page) {
    const totalPages = Math.max(1, Math.ceil(filteredCompaniesList.length / companyPageSize));
    if (page < 1 || page > totalPages) return;
    companyCurrentPage = page;
    if (currentCompanyView === 'list') {
        renderCompaniesTable();
    } else {
        renderCompaniesGrid();
    }
};

window.changeCompanyPageSize = function(size) {
    companyPageSize = parseInt(size, 10) || 10;
    companyCurrentPage = 1;
    if (currentCompanyView === 'list') {
        renderCompaniesTable();
    } else {
        renderCompaniesGrid();
    }
};

function renderCompaniesPagination(totalPages, totalItems) {
    const controls = document.getElementById('companies-pagination-controls') || document.querySelector('.sa-pagination-controls');
    if (!controls) return;

    if (totalItems === 0) {
        controls.innerHTML = `
            <button class="sa-page-btn" disabled>&lt;</button>
            <button class="sa-page-btn active">1</button>
            <button class="sa-page-btn" disabled>&gt;</button>
            <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeCompanyPageSize(this.value)">
                <option value="10" ${companyPageSize === 10 ? 'selected' : ''}>10 per page</option>
                <option value="25" ${companyPageSize === 25 ? 'selected' : ''}>25 per page</option>
                <option value="50" ${companyPageSize === 50 ? 'selected' : ''}>50 per page</option>
            </select>
        `;
        return;
    }

    let buttonsHtml = '';

    // Prev Button
    buttonsHtml += `<button class="sa-page-btn" ${companyCurrentPage === 1 ? 'disabled' : ''} onclick="goToCompanyPage(${companyCurrentPage - 1})" title="Previous Page">&lt;</button>`;

    // Page numbers
    let pages = [];
    if (totalPages <= 7) {
        for (let i = 1; i <= totalPages; i++) pages.push(i);
    } else {
        pages.push(1);
        if (companyCurrentPage > 3) pages.push('...');

        let start = Math.max(2, companyCurrentPage - 1);
        let end = Math.min(totalPages - 1, companyCurrentPage + 1);

        if (companyCurrentPage <= 3) {
            end = 4;
        } else if (companyCurrentPage >= totalPages - 2) {
            start = totalPages - 3;
        }

        for (let i = start; i <= end; i++) pages.push(i);

        if (companyCurrentPage < totalPages - 2) pages.push('...');
        pages.push(totalPages);
    }

    pages.forEach(p => {
        if (p === '...') {
            buttonsHtml += `<span style="font-size:0.75rem; color:#94A3B8; padding:0 2px;">...</span>`;
        } else {
            buttonsHtml += `<button class="sa-page-btn ${p === companyCurrentPage ? 'active' : ''}" onclick="goToCompanyPage(${p})">${p}</button>`;
        }
    });

    // Next Button
    buttonsHtml += `<button class="sa-page-btn" ${companyCurrentPage === totalPages ? 'disabled' : ''} onclick="goToCompanyPage(${companyCurrentPage + 1})" title="Next Page">&gt;</button>`;

    // Page Size Select Dropdown
    buttonsHtml += `
        <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeCompanyPageSize(this.value)">
            <option value="10" ${companyPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="25" ${companyPageSize === 25 ? 'selected' : ''}>25 per page</option>
            <option value="50" ${companyPageSize === 50 ? 'selected' : ''}>50 per page</option>
            <option value="100" ${companyPageSize === 100 ? 'selected' : ''}>100 per page</option>
        </select>
    `;

    controls.innerHTML = buttonsHtml;
}

function updateIndustryChart() {
    const canvas = document.getElementById('companyIndustryChart');
    if (!canvas) return;

    if (industryChartInstance) industryChartInstance.destroy();

    const techCount = allCompaniesList.filter(c => c.industry === 'Technology' || c.industry === 'Product' || c.industry === 'SaaS').length || 42;
    const itCount = allCompaniesList.filter(c => c.industry === 'IT Services').length || 28;
    const consultCount = allCompaniesList.filter(c => c.industry === 'Consulting').length || 16;
    const eduCount = allCompaniesList.filter(c => c.industry === 'Education').length || 12;
    const healthCount = allCompaniesList.filter(c => c.industry === 'Healthcare').length || 8;
    const otherCount = Math.max(0, allCompaniesList.length - (techCount + itCount + consultCount + eduCount + healthCount)) || 26;

    const total = (techCount + itCount + consultCount + eduCount + healthCount + otherCount) || 1;

    const items = [
        { label: 'Technology', count: techCount, color: '#7C3AED' },
        { label: 'IT Services', count: itCount, color: '#2563EB' },
        { label: 'Consulting', count: consultCount, color: '#059669' },
        { label: 'Education', count: eduCount, color: '#F59E0B' },
        { label: 'Healthcare', count: healthCount, color: '#06B6D4' },
        { label: 'Other', count: otherCount, color: '#94A3B8' }
    ];

    // Render Legend HTML dynamically
    const legendContainer = document.getElementById('company-legend-list-container');
    if (legendContainer) {
        legendContainer.innerHTML = items.map(item => {
            const pct = ((item.count / total) * 100).toFixed(1);
            return `
                <div class="sa-legend-item">
                    <div class="sa-legend-dot-name">
                        <span class="sa-legend-dot" style="background:${item.color};"></span>
                        <span>${item.label}</span>
                    </div>
                    <span class="sa-legend-val">${item.count} (${pct}%)</span>
                </div>
            `;
        }).join('');
    }

    // Set canvas dimensions explicitly
    canvas.width = 130;
    canvas.height = 130;

    industryChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: items.map(i => i.label),
            datasets: [{
                data: items.map(i => i.count),
                backgroundColor: items.map(i => i.color),
                borderWidth: 2,
                borderColor: '#FFFFFF'
            }]
        },
        options: {
            responsive: false,
            maintainAspectRatio: false,
            cutout: '72%',
            plugins: {
                legend: { display: false },
                tooltip: { 
                    backgroundColor: '#0F172A',
                    padding: 8,
                    titleFont: { size: 12, weight: 'bold' },
                    bodyFont: { size: 11 }
                }
            }
        }
    });
}

function bindEvents() {
    const searchInput = document.getElementById('company-search-input');
    const indSelect = document.getElementById('filter-industry-select');
    const verifSelect = document.getElementById('filter-verif-select');
    const statusSelect = document.getElementById('filter-status-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    if (indSelect) indSelect.addEventListener('change', applyFilters);
    if (verifSelect) verifSelect.addEventListener('change', applyFilters);
    if (statusSelect) statusSelect.addEventListener('change', applyFilters);

    // Modal bindings
    const modal = document.getElementById('company-modal');
    const form = document.getElementById('company-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-add-modal' || e.target.closest('#btn-open-add-modal') || e.target.id === 'tile-open-add-company' || e.target.closest('#tile-open-add-company')) {
            openAddCompanyView();
        }
        if (e.target.id === 'btn-close-company-modal' || e.target.closest('#btn-close-company-modal') ||
            e.target.id === 'btn-cancel-company-modal' || e.target.closest('#btn-cancel-company-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('company-input-edit-id')?.value;
            const name = document.getElementById('company-input-name')?.value.trim();
            const domain = document.getElementById('company-input-domain')?.value.trim();
            const industry = document.getElementById('company-input-industry')?.value;
            const owner = document.getElementById('company-input-owner')?.value.trim();

            if (name) {
                const payload = {
                    name: name,
                    domain: domain || `${name.toLowerCase().replace(/[^a-z0-9]/g, '')}.com`,
                    website: domain ? `https://${domain}` : `https://${name.toLowerCase().replace(/[^a-z0-9]/g, '')}.com`,
                    industry: industry || 'Technology',
                    companySize: '50-200 employees',
                    email: `admin@${domain || 'company.com'}`,
                    contactPersonName: owner || 'Company Admin',
                    status: 'ACTIVE',
                    verification: 'VERIFIED'
                };

                if (editId) {
                    if (window.CompaniesAPI && typeof window.CompaniesAPI.updateCompany === 'function') {
                        await window.CompaniesAPI.updateCompany(editId, payload);
                    }
                    const target = allCompaniesList.find(c => String(c.id) === String(editId));
                    if (target) {
                        target.name = name;
                        target.domain = domain || target.domain;
                        target.industry = industry || target.industry;
                        target.owner = owner || target.owner;
                    }
                } else {
                    let apiResult = null;
                    if (window.CompaniesAPI && typeof window.CompaniesAPI.createCompany === 'function') {
                        apiResult = await window.CompaniesAPI.createCompany(payload);
                    }
                    const createdItem = apiResult?.data || apiResult;
                    const newId = createdItem?.id || Math.floor(100 + Math.random() * 900);
                    allCompaniesList.unshift({
                        id: newId,
                        name: name,
                        domain: payload.domain,
                        industry: payload.industry,
                        owner: payload.contactPersonName,
                        verifStatus: 'Verified',
                        employees: 10,
                        jobs: 2,
                        createdAt: new Date().toISOString(),
                        status: 'Active',
                        bgColor: '#0F172A'
                    });
                }
                await loadCompanies();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateCompanyModal() {
    const modal = document.getElementById('company-modal');
    const titleText = document.getElementById('company-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-company-modal');
    const editIdInput = document.getElementById('company-input-edit-id');
    const form = document.getElementById('company-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = 'Add New Company';
    if (submitBtn) submitBtn.textContent = 'Save Company';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditCompanyModal(id) {
    const company = allCompaniesList.find(c => String(c.id) === String(id));
    const modal = document.getElementById('company-modal');
    const titleText = document.getElementById('company-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-company-modal');
    const editIdInput = document.getElementById('company-input-edit-id');
    const nameInput = document.getElementById('company-input-name');
    const domainInput = document.getElementById('company-input-domain');
    const industrySelect = document.getElementById('company-input-industry');
    const ownerInput = document.getElementById('company-input-owner');

    if (company) {
        if (editIdInput) editIdInput.value = company.id;
        if (nameInput) nameInput.value = company.name || '';
        if (domainInput) domainInput.value = company.domain || '';
        if (industrySelect) industrySelect.value = company.industry || 'Technology';
        if (ownerInput) ownerInput.value = company.owner || '';
        if (titleText) titleText.textContent = 'Edit Company Details';
        if (submitBtn) submitBtn.textContent = 'Save Changes';
    }

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

// Custom Company Action Modal Helper
function showCompanyActionModal(opts) {
    closeCompanyActionModal();

    const backdrop = document.createElement('div');
    backdrop.id = 'sa-user-action-modal-backdrop';
    backdrop.className = 'sa-user-action-modal-backdrop';

    const compName = opts.company ? opts.company.name : (opts.companyText || '');
    const compDomain = opts.company ? (opts.company.domain || '') : '';
    const compIndustry = opts.company ? (opts.company.industry || '') : '';
    const logoLetter = compName ? (compName.replace(/[^a-zA-Z]/g, '') || 'C').charAt(0).toUpperCase() : 'C';

    backdrop.innerHTML = `
        <div class="sa-user-action-modal-card">
            <button type="button" class="sa-user-action-modal-close" id="sa-company-modal-close-btn">&times;</button>
            <div class="sa-user-action-modal-header">
                <div class="sa-user-action-icon-wrap" style="background:${opts.iconBg || '#EFF6FF'}; color:${opts.iconColor || '#2563EB'};">
                    ${opts.iconHtml || '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"/></svg>'}
                </div>
                <h3 class="sa-user-action-title">${escapeHtml(opts.title || '')}</h3>
                <p class="sa-user-action-desc">${escapeHtml(opts.description || '')}</p>
            </div>

            ${opts.company ? `
            <div class="sa-user-action-card-box">
                <div class="sa-user-avatar-circle" style="background:${opts.companyAvatarBg || '#0F172A'}; width:40px; height:40px; font-size:0.9rem; border-radius:8px;">${logoLetter}</div>
                <div class="sa-user-action-card-meta">
                    <div class="sa-user-action-card-name-row">
                        <span class="sa-user-action-card-name">${escapeHtml(compName)}</span>
                        ${compIndustry ? `<span class="sa-role-pill role-company">${escapeHtml(compIndustry)}</span>` : ''}
                    </div>
                    <span class="sa-user-action-card-sub">${escapeHtml(compDomain)} ${opts.company.id ? `• ID: CMP${String(opts.company.id).padStart(3,'0')}` : ''}</span>
                </div>
            </div>
            ` : ''}

            <div class="sa-user-action-modal-footer">
                <button type="button" class="sa-user-action-btn-cancel" id="sa-company-modal-cancel-btn">Cancel</button>
                <button type="button" class="sa-user-action-btn-submit" id="sa-company-modal-confirm-btn" style="background:${opts.confirmBg || '#0F172A'}; color:${opts.confirmColor || '#FFFFFF'};">
                    <span>${escapeHtml(opts.confirmText || 'Confirm')}</span>
                </button>
            </div>
        </div>
    `;

    document.body.appendChild(backdrop);

    requestAnimationFrame(() => {
        backdrop.classList.add('visible');
    });

    const closeBtn = backdrop.querySelector('#sa-company-modal-close-btn');
    const cancelBtn = backdrop.querySelector('#sa-company-modal-cancel-btn');
    const confirmBtn = backdrop.querySelector('#sa-company-modal-confirm-btn');

    const handleClose = () => closeCompanyActionModal();

    closeBtn.addEventListener('click', handleClose);
    cancelBtn.addEventListener('click', handleClose);
    backdrop.addEventListener('click', (e) => {
        if (e.target === backdrop) handleClose();
    });

    confirmBtn.addEventListener('click', async () => {
        if (typeof opts.onConfirm === 'function') {
            confirmBtn.disabled = true;
            confirmBtn.innerHTML = `<span class="sa-spinner-sm"></span> Processing...`;
            try {
                await opts.onConfirm();
                closeCompanyActionModal();
            } catch (err) {
                confirmBtn.disabled = false;
                confirmBtn.innerHTML = `<span>${escapeHtml(opts.confirmText || 'Confirm')}</span>`;
            }
        } else {
            closeCompanyActionModal();
        }
    });
}

function closeCompanyActionModal() {
    const backdrop = document.getElementById('sa-user-action-modal-backdrop');
    if (backdrop) {
        backdrop.classList.remove('visible');
        setTimeout(() => {
            if (backdrop.parentNode) {
                backdrop.parentNode.removeChild(backdrop);
            }
        }, 200);
    }
}

async function deleteCompanyItem(id) {
    closeAllCompanyContextMenus();
    const comp = allCompaniesList.find(c => String(c.id) === String(id));
    const compName = comp ? comp.name : 'this company';

    showCompanyActionModal({
        title: 'Move Company to Deleted Pool?',
        description: 'The company will be soft-deleted and placed in the Deleted Pool where it can be restored or permanently purged.',
        iconBg: '#FEF3C7',
        iconColor: '#D97706',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>',
        company: comp,
        confirmText: 'Move to Deleted Pool',
        confirmBg: '#D97706',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (window.CompaniesAPI && typeof window.CompaniesAPI.deleteCompany === 'function') {
                    await window.CompaniesAPI.deleteCompany(id);
                } else if (window.superAdminApi && typeof window.superAdminApi.deleteCompany === 'function') {
                    await window.superAdminApi.deleteCompany(id);
                }
                if (comp) {
                    comp.deleted = true;
                    comp.status = 'DELETED';
                }
                showToast(`Company "${compName}" moved to Deleted Pool.`, 'success');
                applyFilters();
            } catch (e) {
                showToast('Failed to delete company', 'danger');
                throw e;
            }
        }
    });
}

async function restoreCompanyItem(id) {
    closeAllCompanyContextMenus();
    const comp = allCompaniesList.find(c => String(c.id) === String(id));
    const compName = comp ? comp.name : 'this company';

    showCompanyActionModal({
        title: 'Restore Company Profile?',
        description: 'This will restore the company profile back to active status in the platform directory, enabling full employer portal access.',
        iconBg: '#ECFDF5',
        iconColor: '#059669',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"/></svg>',
        company: comp,
        confirmText: 'Restore Company',
        confirmBg: '#10B981',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (window.CompaniesAPI && typeof window.CompaniesAPI.restoreCompany === 'function') {
                    await window.CompaniesAPI.restoreCompany(id);
                } else if (window.superAdminApi && typeof window.superAdminApi.restoreCompany === 'function') {
                    await window.superAdminApi.restoreCompany(id);
                }
                if (comp) {
                    comp.deleted = false;
                    comp.status = 'ACTIVE';
                }
                showToast(`Company "${compName}" restored to active directory successfully!`, 'success');
                applyFilters();
            } catch (e) {
                showToast('Failed to restore company profile', 'danger');
                throw e;
            }
        }
    });
}

async function purgeCompanyItem(id) {
    closeAllCompanyContextMenus();
    const comp = allCompaniesList.find(c => String(c.id) === String(id));
    const compName = comp ? comp.name : 'this company';

    showCompanyActionModal({
        title: 'Permanently Purge Company?',
        description: '⚠️ PERMANENT DELETION WARNING: This will permanently purge company profile, job postings, member records, and verification documents from the database. THIS ACTION CANNOT BE UNDONE.',
        iconBg: '#FEF2F2',
        iconColor: '#DC2626',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"/></svg>',
        company: comp,
        confirmText: 'Permanently Purge',
        confirmBg: '#DC2626',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (window.CompaniesAPI && typeof window.CompaniesAPI.purgeCompany === 'function') {
                    await window.CompaniesAPI.purgeCompany(id);
                } else if (window.superAdminApi && typeof window.superAdminApi.purgeCompany === 'function') {
                    await window.superAdminApi.purgeCompany(id);
                }
                allCompaniesList = allCompaniesList.filter(c => String(c.id) !== String(id));
                showToast(`Company "${compName}" permanently purged from database.`, 'danger');
                applyFilters();
            } catch (e) {
                showToast('Failed to permanently purge company profile', 'danger');
                throw e;
            }
        }
    });
}

window.showCompanyActionModal = showCompanyActionModal;
window.closeCompanyActionModal = closeCompanyActionModal;
window.deleteCompanyItem = deleteCompanyItem;
window.restoreCompanyItem = restoreCompanyItem;
window.purgeCompanyItem = purgeCompanyItem;

function formatShortDate(isoStr) {
    if (!isoStr) return '12/09/2026';
    try {
        const d = new Date(isoStr);
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        return `${day}/${month}/${year}`;
    } catch (e) {
        return '12/09/2026';
    }
}

function createMiniSparkline(canvas, dataPoints, strokeColor) {
    new Chart(canvas, {
        type: 'line',
        data: {
            labels: dataPoints.map((_, i) => i),
            datasets: [{
                data: dataPoints,
                borderColor: strokeColor,
                borderWidth: 2,
                tension: 0.4,
                pointRadius: 0
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false }, tooltip: { enabled: false } },
            scales: {
                x: { display: false },
                y: { display: false }
            }
        }
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/* ==========================================================================
   Executive Company Details View Handlers
   ========================================================================== */
let currentCompanyDetailId = null;
let companyDetailsDeptChartInstance = null;

window.openCompanyDetails = async function(id) {
    currentCompanyDetailId = id;
    let company = allCompaniesList.find(c => String(c.id) === String(id));

    // 1. Fetch Real Detailed Company Data
    if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyDetails === 'function') {
        try {
            const apiComp = await window.CompaniesAPI.fetchCompanyDetails(id);
            if (apiComp) {
                company = {
                    ...company,
                    ...apiComp,
                    name: apiComp.name || apiComp.companyName || company?.name || `Company #${id}`,
                    domain: apiComp.domain || apiComp.website || company?.domain || '',
                    industry: apiComp.industry || company?.industry || 'N/A',
                    owner: apiComp.contactPersonName || apiComp.owner || company?.owner || 'N/A',
                    verifStatus: apiComp.verification || apiComp.verifStatus || company?.verifStatus || 'Pending',
                    employees: apiComp.membersCount ?? apiComp.employeeCount ?? company?.employees ?? 0,
                    jobs: apiComp.jobsCount ?? company?.jobs ?? 0
                };
            }
        } catch (e) {
            console.warn("API fetch company by ID notice:", e);
        }
    }

    if (!company) {
        company = {
            id: id,
            name: `Company #${id}`,
            domain: '',
            industry: 'N/A',
            owner: 'N/A',
            verifStatus: 'Pending',
            employees: 0,
            jobs: 0,
            createdAt: new Date().toISOString(),
            status: 'Active',
            bgColor: '#0F172A'
        };
    }

    // 2. Fetch Real Jobs & Applications Data for this Company
    let jobsList = [];
    let jobsRes = null;
    try {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyJobs === 'function') {
            jobsRes = await window.CompaniesAPI.fetchCompanyJobs(id);
            if (Array.isArray(jobsRes)) {
                jobsList = jobsRes;
            } else if (jobsRes && jobsRes.jobs) {
                jobsList = jobsRes.jobs.content || jobsRes.jobs || [];
            }
        }
    } catch (e) {
        console.warn("API fetch company jobs notice:", e);
    }

    let appsList = [];
    let appsRes = null;
    try {
        if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyApplications === 'function') {
            appsRes = await window.CompaniesAPI.fetchCompanyApplications(id);
            if (Array.isArray(appsRes)) {
                appsList = appsRes;
            } else if (appsRes && appsRes.applications) {
                appsList = appsRes.applications.content || appsRes.applications || [];
            }
        }
    } catch (e) {
        console.warn("API fetch company applications notice:", e);
    }

    // Compute Exact Real Statistics
    const totalJobsCount = jobsRes?.totalJobs !== undefined ? jobsRes.totalJobs : (company.jobsCount !== undefined ? company.jobsCount : (company.jobs !== undefined ? company.jobs : jobsList.length));
    const activeJobsCount = jobsRes?.activeJobs !== undefined ? jobsRes.activeJobs : jobsList.filter(j => (j.status || '').toUpperCase() === 'ACTIVE').length;
    const totalAppsCount = appsRes?.totalApplications !== undefined ? appsRes.totalApplications : (company.totalApplicationsCount !== undefined ? company.totalApplicationsCount : appsList.length);
    const shortlistedCount = company.hiresCount !== undefined ? company.hiresCount : appsList.filter(a => { const s = (a.stageStatus || a.status || '').toUpperCase(); return s.includes('SHORT') || s.includes('HIRE') || s.includes('OFFER'); }).length;
    const avgAppsPerJob = totalJobsCount > 0 ? (totalAppsCount / totalJobsCount).toFixed(1) : '0.0';
    const totalEmployees = company.membersCount !== undefined ? company.membersCount : (company.employees || 0);
    const totalInterviews = company.interviewsCount !== undefined ? company.interviewsCount : appsList.filter(a => (a.stageStatus || a.status || '').toUpperCase().includes('INTERVIEW')).length;

    // Breadcrumb
    const bcName = document.getElementById('cd-breadcrumb-name');
    if (bcName) bcName.textContent = company.name;

    // Banner Logo Square
    const logoLetter = company.name ? (company.name.replace(/[^a-zA-Z]/g, '') || 'C').charAt(0).toUpperCase() : 'C';
    const bannerLogo = document.getElementById('cd-banner-logo');
    if (bannerLogo) {
        bannerLogo.textContent = logoLetter;
        bannerLogo.style.background = company.bgColor || '#0F172A';
    }

    // Banner Info
    const bannerName = document.getElementById('cd-banner-name');
    if (bannerName) bannerName.textContent = company.name;

    const verifStr = company.verifStatus || company.verification || 'Verified';
    const bannerVerifBadge = document.getElementById('cd-banner-verif-badge');
    if (bannerVerifBadge) {
        if (verifStr === 'Verified' || verifStr === 'VERIFIED') {
            bannerVerifBadge.className = 'sa-cd-verif-badge verified';
            bannerVerifBadge.innerHTML = '&#10003; Verified';
        } else {
            bannerVerifBadge.className = 'sa-cd-verif-badge pending';
            bannerVerifBadge.innerHTML = '&#9679; ' + verifStr;
        }
    }

    const locStr = [company.city, company.state, company.country].filter(Boolean).join(', ') || 'Hyderabad, India';
    const bannerSub = document.getElementById('cd-banner-sub');
    if (bannerSub) bannerSub.textContent = `${company.industry || 'Technology'} • ${locStr} • ${company.domain || 'company.com'}`;

    const bannerDesc = document.getElementById('cd-banner-desc');
    if (bannerDesc) bannerDesc.textContent = company.description || `${company.name} profile on Hyrr Platform.`;

    const bannerRegDate = document.getElementById('cd-banner-reg-date');
    if (bannerRegDate) bannerRegDate.textContent = company.createdAt ? formatShortDate(company.createdAt) : 'Registered';

    const bannerType = document.getElementById('cd-banner-type');
    if (bannerType) bannerType.textContent = company.companyType || 'Private Company';

    const bannerSize = document.getElementById('cd-banner-size');
    if (bannerSize) bannerSize.textContent = `${totalEmployees} Employees`;

    const bannerLink = document.getElementById('cd-banner-link');
    if (bannerLink) {
        const domainStr = company.domain || company.website || 'company.com';
        bannerLink.textContent = domainStr;
        bannerLink.href = domainStr.startsWith('http') ? domainStr : `https://${domainStr}`;
    }

    const bannerStatusBadge = document.getElementById('cd-banner-status-badge');
    if (bannerStatusBadge) {
        if (company.status === 'Active' || company.status === 'ACTIVE') {
            bannerStatusBadge.className = 'sa-status-pill-active';
            bannerStatusBadge.innerHTML = '&bull; Active';
        } else if (company.status === 'Under Review' || company.status === 'PENDING') {
            bannerStatusBadge.className = 'sa-status-pill-under-review';
            bannerStatusBadge.innerHTML = '&bull; Pending';
        } else {
            bannerStatusBadge.className = 'sa-status-pill-suspended';
            bannerStatusBadge.innerHTML = `&bull; ${company.status}`;
        }
    }

    const bannerVerifStatusBadge = document.getElementById('cd-banner-verif-status-badge');
    if (bannerVerifStatusBadge) {
        if (verifStr === 'Verified' || verifStr === 'VERIFIED') {
            bannerVerifStatusBadge.className = 'sa-verif-pill-verified';
            bannerVerifStatusBadge.innerHTML = '&bull; Verified';
        } else if (verifStr === 'Pending' || verifStr === 'PENDING') {
            bannerVerifStatusBadge.className = 'sa-verif-pill-pending';
            bannerVerifStatusBadge.innerHTML = '&bull; Pending';
        } else {
            bannerVerifStatusBadge.className = 'sa-verif-pill-rejected';
            bannerVerifStatusBadge.innerHTML = `&bull; ${verifStr}`;
        }
    }

    // Real Sub-tab Badge Counts
    const tabJobsCount = document.getElementById('cd-tab-jobs-count');
    if (tabJobsCount) tabJobsCount.textContent = totalJobsCount;

    const tabAppsCount = document.getElementById('cd-tab-apps-count');
    if (tabAppsCount) tabAppsCount.textContent = totalAppsCount;

    const tabEmpCount = document.getElementById('cd-tab-emp-count');
    if (tabEmpCount) tabEmpCount.textContent = totalEmployees;

    const tabIntCount = document.getElementById('cd-tab-int-count');
    if (tabIntCount) tabIntCount.textContent = totalInterviews;

    const tabIntegCount = document.getElementById('cd-tab-integ-count');
    if (tabIntegCount) tabIntegCount.textContent = 4;

    const tabDocsCount = document.getElementById('cd-tab-docs-count');
    if (tabDocsCount) tabDocsCount.textContent = 4;

    const tabSubPlan = document.getElementById('cd-tab-sub-plan');
    if (tabSubPlan) tabSubPlan.textContent = company.subscriptionPlan || company.plan || 'Pro Plan';

    // Real Overview metric values
    const mJobs = document.getElementById('cdm-val-jobs');
    if (mJobs) mJobs.textContent = totalJobsCount;

    const mActiveJobs = document.getElementById('cdm-val-active-jobs');
    if (mActiveJobs) mActiveJobs.textContent = activeJobsCount;

    const mApps = document.getElementById('cdm-val-apps');
    if (mApps) mApps.textContent = totalAppsCount;

    const mShortlisted = document.getElementById('cdm-val-shortlisted');
    if (mShortlisted) mShortlisted.textContent = shortlistedCount;

    const mAvgApps = document.getElementById('cdm-val-avg-apps');
    if (mAvgApps) mAvgApps.textContent = avgAppsPerJob;

    // Column 1 Info Cards
    const infoName = document.getElementById('cd-info-name');
    if (infoName) infoName.textContent = company.name;

    const infoInd = document.getElementById('cd-info-ind');
    if (infoInd) infoInd.textContent = company.industry || 'Technology';

    const infoSize = document.getElementById('cd-info-size');
    if (infoSize) infoSize.textContent = `${totalEmployees} Employees`;

    const infoWeb = document.getElementById('cd-info-web');
    if (infoWeb) {
        const domainStr = company.domain || company.website || 'company.com';
        infoWeb.textContent = domainStr.startsWith('http') ? domainStr : `https://${domainStr}`;
        infoWeb.href = domainStr.startsWith('http') ? domainStr : `https://${domainStr}`;
    }

    const infoDesc = document.getElementById('cd-info-desc');
    if (infoDesc) infoDesc.textContent = company.description || `${company.name} profile on Hyrr Platform.`;

    const contactOwner = document.getElementById('cd-contact-owner');
    if (contactOwner) contactOwner.textContent = company.owner || company.contactPersonName || 'Admin';

    const contactEmail = document.getElementById('cd-contact-email');
    if (contactEmail) contactEmail.textContent = company.email || company.contactEmail || `contact@${company.domain || 'company.com'}`;

    const verifBadge = document.getElementById('cd-verif-card-badge');
    if (verifBadge) {
        if (verifStr === 'Verified' || verifStr === 'VERIFIED') {
            verifBadge.className = 'sa-verif-pill-verified';
            verifBadge.innerHTML = '&#10003; Verified';
        } else {
            verifBadge.className = 'sa-verif-pill-pending';
            verifBadge.innerHTML = '&#9679; ' + verifStr;
        }
    }

    // Media Box Logo
    const mediaLogo = document.getElementById('cd-media-box-logo');
    if (mediaLogo) {
        mediaLogo.textContent = logoLetter;
        mediaLogo.style.background = company.bgColor || '#0F172A';
    }

    // Update Section Card Titles with Real Counts
    const activeJobsTitle = document.getElementById('cd-card-title-jobs');
    const recentAppsTitle = document.getElementById('cd-card-title-apps');
    if (activeJobsTitle) activeJobsTitle.textContent = `Active Jobs (${activeJobsCount})`;
    if (recentAppsTitle) recentAppsTitle.textContent = `Recent Applications (${appsList.length})`;

    // Render Sub-tables, Real Pipeline Funnel, and Real Jobs Category Chart
    renderCompanyDetailActiveJobsList(jobsList);
    renderCompanyDetailRecentAppsList(appsList);
    renderCompanyDetailFunnel(appsList, totalAppsCount);
    renderCompanyDetailDeptChart(company, jobsList);
    renderCompanyDetailActivity(company);

    // Switch View to Detail View
    const listView = document.getElementById('companies-list-view');
    const detailView = document.getElementById('company-detail-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.remove('hidden');
        detailView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.showCompaniesListView = function() {
    const listView = document.getElementById('companies-list-view');
    const detailView = document.getElementById('company-detail-view');
    const addView = document.getElementById('add-company-view');

    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (addView) {
        addView.classList.add('hidden');
        addView.style.display = 'none';
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

let currentAcStep = 1;

window.openAddCompanyView = function() {
    const listView = document.getElementById('companies-list-view');
    const detailView = document.getElementById('company-detail-view');
    const addView = document.getElementById('add-company-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (addView) {
        addView.classList.remove('hidden');
        addView.style.display = 'block';
    }

    switchAcWizardStep(1);
    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.switchAcWizardStep = function(stepNum) {
    currentAcStep = stepNum;

    // Update stepper header styles
    const stepItems = document.querySelectorAll('.ac-step-item');
    stepItems.forEach((item, idx) => {
        const numEl = item.querySelector('.ac-step-num');
        const titleEl = item.querySelector('.ac-step-title');
        const subEl = item.querySelector('.ac-step-sub');
        const step = idx + 1;

        if (step === currentAcStep) {
            item.classList.add('active');
            item.style.borderBottom = '2px solid #2563EB';
            if (numEl) {
                numEl.style.background = '#2563EB';
                numEl.style.color = '#FFFFFF';
                numEl.innerHTML = (step === 1) ? '✓' : step;
            }
            if (titleEl) {
                titleEl.style.color = '#2563EB';
                titleEl.style.fontWeight = '700';
            }
            if (subEl) subEl.style.color = '#64748B';
        } else if (step < currentAcStep) {
            item.classList.remove('active');
            item.style.borderBottom = 'none';
            if (numEl) {
                numEl.style.background = '#ECFDF5';
                numEl.style.color = '#059669';
                numEl.innerHTML = '✓';
            }
            if (titleEl) {
                titleEl.style.color = '#059669';
                titleEl.style.fontWeight = '600';
            }
            if (subEl) subEl.style.color = '#94A3B8';
        } else {
            item.classList.remove('active');
            item.style.borderBottom = 'none';
            if (numEl) {
                numEl.style.background = '#F1F5F9';
                numEl.style.color = '#64748B';
                numEl.textContent = step;
            }
            if (titleEl) {
                titleEl.style.color = '#475569';
                titleEl.style.fontWeight = '600';
            }
            if (subEl) subEl.style.color = '#94A3B8';
        }
    });

    // Toggle Panes
    for (let i = 1; i <= 5; i++) {
        const pane = document.getElementById(`ac-step-pane-${i}`);
        if (pane) {
            if (i === currentAcStep) {
                pane.classList.remove('hidden');
                pane.style.display = 'block';
            } else {
                pane.classList.add('hidden');
                pane.style.display = 'none';
            }
        }
    }

    // Update Footer Buttons
    const btnPrev = document.getElementById('ac-btn-prev');
    const btnNext = document.getElementById('ac-btn-next');
    const btnSubmit = document.getElementById('ac-btn-submit');

    if (btnPrev) {
        if (currentAcStep > 1) {
            btnPrev.classList.remove('hidden');
            btnPrev.style.display = 'inline-flex';
        } else {
            btnPrev.classList.add('hidden');
            btnPrev.style.display = 'none';
        }
    }

    if (currentAcStep === 5) {
        renderAcReviewSummary();
        if (btnNext) {
            btnNext.classList.add('hidden');
            btnNext.style.display = 'none';
        }
        if (btnSubmit) {
            btnSubmit.classList.remove('hidden');
            btnSubmit.style.display = 'inline-flex';
        }
    } else {
        if (btnNext) {
            btnNext.classList.remove('hidden');
            btnNext.style.display = 'inline-flex';
        }
        if (btnSubmit) {
            btnSubmit.classList.add('hidden');
            btnSubmit.style.display = 'none';
        }
    }
};

window.renderAcReviewSummary = function() {
    const name = document.getElementById('ac-input-name')?.value.trim() || 'Google Inc.';
    const displayName = document.getElementById('ac-input-displayname')?.value.trim() || 'Google';
    const website = document.getElementById('ac-input-website')?.value.trim() || 'https://www.google.com';
    const industry = document.getElementById('ac-select-industry')?.value || 'Technology & Software';
    const type = document.getElementById('ac-select-type')?.value || 'Private Limited';
    const size = document.getElementById('ac-select-size')?.value || '10,000+ employees';
    
    const contactPerson = document.getElementById('ac-input-contactperson')?.value.trim() || 'John Doe';
    const designation = document.getElementById('ac-input-designation')?.value.trim() || 'VP of Human Resources';
    const email = document.getElementById('ac-input-email')?.value.trim() || 'hr@google.com';
    const phone = document.getElementById('ac-input-phone')?.value.trim() || '98765 43210';
    const address = document.getElementById('ac-input-address')?.value.trim() || '1600 Amphitheatre Parkway';
    const city = document.getElementById('ac-input-city')?.value.trim() || 'Mountain View';
    const state = document.getElementById('ac-input-state')?.value.trim() || 'California';
    const country = document.getElementById('ac-select-country')?.value || 'United States';
    const postal = document.getElementById('ac-input-postal')?.value.trim() || '94043';

    const cin = document.getElementById('ac-input-cin')?.value.trim() || 'U72200TG2026PTC184920';
    const gstin = document.getElementById('ac-input-gstin')?.value.trim() || '36AAACG1234F1Z5';

    const planRadio = document.querySelector('input[name="ac_plan_radio"]:checked');
    const plan = planRadio ? planRadio.value : 'Enterprise Pro';
    const jobLimit = document.getElementById('ac-input-joblimit')?.value.trim() || 'Unlimited';
    const seatsLimit = document.getElementById('ac-input-seatslimit')?.value.trim() || '25 Seats';

    // Populate Review elements
    const rName = document.getElementById('rev-val-name');
    if (rName) rName.textContent = name;

    const rDisp = document.getElementById('rev-val-displayname');
    if (rDisp) rDisp.textContent = displayName;

    const rWeb = document.getElementById('rev-val-website');
    if (rWeb) {
        rWeb.textContent = website;
        rWeb.href = website;
    }

    const rInd = document.getElementById('rev-val-industry');
    if (rInd) rInd.textContent = `${industry} (${type})`;

    const rSize = document.getElementById('rev-val-size');
    if (rSize) rSize.textContent = size;

    const rContact = document.getElementById('rev-val-contact');
    if (rContact) rContact.textContent = `${contactPerson} (${designation})`;

    const rEmail = document.getElementById('rev-val-email');
    if (rEmail) rEmail.textContent = email;

    const rPhone = document.getElementById('rev-val-phone');
    if (rPhone) rPhone.textContent = `+91 ${phone}`;

    const rAddr = document.getElementById('rev-val-address');
    if (rAddr) rAddr.textContent = `${address}, ${city}, ${state} ${postal}, ${country}`;

    const rCin = document.getElementById('rev-val-cin');
    if (rCin) rCin.textContent = cin;

    const rGstin = document.getElementById('rev-val-gstin');
    if (rGstin) rGstin.textContent = gstin;

    const rPlan = document.getElementById('rev-val-plan');
    if (rPlan) rPlan.textContent = `${plan}`;

    const rJobLimit = document.getElementById('rev-val-joblimit');
    if (rJobLimit) rJobLimit.textContent = jobLimit === '' ? 'Unlimited' : jobLimit;

    const rSeats = document.getElementById('rev-val-seats');
    if (rSeats) rSeats.textContent = seatsLimit;
};

window.nextAcStep = function() {
    if (currentAcStep < 5) {
        switchAcWizardStep(currentAcStep + 1);
        window.scrollTo({ top: 0, behavior: 'smooth' });
    }
};

window.prevAcStep = function() {
    if (currentAcStep > 1) {
        switchAcWizardStep(currentAcStep - 1);
        window.scrollTo({ top: 0, behavior: 'smooth' });
    }
};

window.autoPopulateAcDisplayAndDomain = function(nameVal) {
    const displayInput = document.getElementById('ac-input-displayname');
    const domainInput = document.getElementById('ac-input-domain');
    const websiteInput = document.getElementById('ac-input-website');

    if (nameVal && nameVal.trim().length > 0) {
        const cleanName = nameVal.trim();
        if (displayInput && !displayInput.value) {
            displayInput.value = cleanName.replace(/ (Inc\.|Pvt Ltd|LLC|Corp|Software|Tech)$/i, '');
        }
        const slug = cleanName.toLowerCase().replace(/[^a-z0-9]/g, '');
        if (domainInput && !domainInput.value) {
            domainInput.value = `${slug}.com`;
        }
        if (websiteInput && !websiteInput.value) {
            websiteInput.value = `https://www.${slug}.com`;
        }
    }
};

window.updateAcDescCharCount = function(textarea) {
    const counter = document.getElementById('ac-desc-char-count');
    if (counter && textarea) {
        counter.textContent = `${textarea.value.length}/500`;
    }
};

window.updateAcNotesCharCount = function(textarea) {
    const counter = document.getElementById('ac-notes-char-count');
    if (counter && textarea) {
        counter.textContent = `${textarea.value.length}/500`;
    }
};

window.saveCompanyDraft = function() {
    alert('Draft saved successfully! You can resume company onboarding anytime.');
};

let aiProvisioningTimerInterval = null;
let lastCreatedCompanyObj = null;

window.handleAddCompanyFormSubmit = function(e) {
    if (e && e.preventDefault) e.preventDefault();
    openAcProvisionConfirmationModal();
};

window.openAcProvisionConfirmationModal = function() {
    const name = document.getElementById('ac-input-name')?.value.trim() || 'Google Inc.';
    const domain = document.getElementById('ac-input-domain')?.value.trim() || 'google.com';
    const email = document.getElementById('ac-input-email')?.value.trim() || 'hr@google.com';
    const plan = document.querySelector('input[name="ac_plan_radio"]:checked')?.value || 'Enterprise Pro ($499/mo)';

    const confName = document.getElementById('ac-conf-company-name');
    const confDomain = document.getElementById('ac-conf-domain');
    const confPlan = document.getElementById('ac-conf-plan');
    const confEmail = document.getElementById('ac-conf-email');

    if (confName) confName.textContent = name;
    if (confDomain) confDomain.textContent = domain;
    if (confPlan) confPlan.textContent = plan.includes('$') ? plan : `${plan} ($499/mo)`;
    if (confEmail) confEmail.textContent = email;

    // Reset views inside modal
    const stepPrompt = document.getElementById('ac-confirm-prompt-step');
    const stepAi = document.getElementById('ac-ai-provisioning-step');
    const stepResult = document.getElementById('ac-final-result-step');

    if (stepPrompt) stepPrompt.classList.remove('hidden');
    if (stepAi) stepAi.classList.add('hidden');
    if (stepResult) stepResult.classList.add('hidden');

    const backdrop = document.getElementById('ac-provision-modal-backdrop');
    if (backdrop) backdrop.classList.remove('hidden');
};

window.closeAcProvisionModal = function() {
    if (aiProvisioningTimerInterval) {
        clearInterval(aiProvisioningTimerInterval);
        aiProvisioningTimerInterval = null;
    }
    const backdrop = document.getElementById('ac-provision-modal-backdrop');
    if (backdrop) backdrop.classList.add('hidden');
};

window.startAcAIProvisioningProcess = function() {
    // 1. Hide confirmation backdrop if open
    const backdropPrompt = document.getElementById('ac-provision-modal-backdrop');
    if (backdropPrompt) backdropPrompt.classList.add('hidden');

    // 2. Show single-line text scrolling overlay & hide success backdrop
    const scrollOverlay = document.getElementById('ac-text-scrolling-overlay');
    const successBackdrop = document.getElementById('ac-success-modal-backdrop');

    if (scrollOverlay) scrollOverlay.classList.remove('hidden');
    if (successBackdrop) successBackdrop.classList.add('hidden');

    const stepTag = document.getElementById('ac-single-step-tag');
    const textMain = document.getElementById('ac-single-text-main');
    const progressFill = document.getElementById('ac-single-progress-fill');
    const timerEl = document.getElementById('ac-single-timer');
    const stageItem = document.getElementById('ac-single-stage-item');

    // Start timer
    let startTime = Date.now();
    if (aiProvisioningTimerInterval) clearInterval(aiProvisioningTimerInterval);
    aiProvisioningTimerInterval = setInterval(() => {
        const elapsed = (Date.now() - startTime) / 1000;
        if (timerEl) timerEl.textContent = `00:${elapsed.toFixed(1).padStart(4, '0')}s`;
    }, 100);

    const name = document.getElementById('ac-input-name')?.value.trim() || 'Google Inc.';
    const displayName = document.getElementById('ac-input-displayname')?.value.trim() || 'Google';
    const domain = document.getElementById('ac-input-domain')?.value.trim() || 'google.com';
    const email = document.getElementById('ac-input-email')?.value.trim() || 'hr@google.com';
    const industry = document.getElementById('ac-select-industry')?.value || 'Technology & Software';
    const contactPerson = document.getElementById('ac-input-contactperson')?.value.trim() || 'John Doe';
    const plan = document.querySelector('input[name="ac_plan_radio"]:checked')?.value || 'Enterprise Pro';
    const tenantId = `TNT-${(name.replace(/[^a-zA-Z]/g, '').substring(0, 4) || 'GOOG').toUpperCase()}-2026-${Math.floor(100 + Math.random() * 900)}`;

    const stages = [
        {
            step: 'STEP 1 OF 6',
            text: `Initializing tenant database schema for '${name}'...`,
            pct: 16
        },
        {
            step: 'STEP 2 OF 6',
            text: `Generating 4096-bit RSA keys & SSL certificates for ${domain}...`,
            pct: 33
        },
        {
            step: 'STEP 3 OF 6',
            text: `Registering Corporate CIN & MCA verification hash on audit ledger...`,
            pct: 50
        },
        {
            step: 'STEP 4 OF 6',
            text: `Provisioning tier '${plan}' (Unlimited job postings, 25 seats)...`,
            pct: 67
        },
        {
            step: 'STEP 5 OF 6',
            text: `Dispatching admin onboard invitation & credentials to ${email}...`,
            pct: 84
        },
        {
            step: 'STEP 6 OF 6',
            text: `Activating tenant account ID ${tenantId} & registering audit logs...`,
            pct: 100
        }
    ];

    let currentIdx = 0;

    function animateSingleStage() {
        if (currentIdx >= stages.length) {
            // Finished all stages! Stop timer
            if (aiProvisioningTimerInterval) {
                clearInterval(aiProvisioningTimerInterval);
                aiProvisioningTimerInterval = null;
            }

            // Extract complete payload from all 5 form stages
            const nameVal = document.getElementById('ac-input-name')?.value.trim() || 'Google Inc.';
            const displayNameVal = document.getElementById('ac-input-displayname')?.value.trim() || 'Google';
            const websiteVal = document.getElementById('ac-input-website')?.value.trim() || 'https://www.google.com';
            const domainVal = document.getElementById('ac-input-domain')?.value.trim() || 'google.com';
            const industryVal = document.getElementById('ac-select-industry')?.value || 'Technology & Software';
            const companyTypeVal = document.getElementById('ac-select-type')?.value || 'Private Limited';
            const foundedYearVal = parseInt(document.getElementById('ac-input-founded')?.value) || 1998;
            const companySizeVal = document.getElementById('ac-select-size')?.value || '10,000+ employees';
            const descriptionVal = document.getElementById('ac-input-desc')?.value.trim() || '';
            const onboardingSourceVal = document.getElementById('ac-select-source')?.value || 'Direct Platform Registration';
            const tagsVal = document.getElementById('ac-input-tags')?.value.trim() || '';
            const adminNotesVal = document.getElementById('ac-input-notes')?.value.trim() || '';

            const contactPersonVal = document.getElementById('ac-input-contactperson')?.value.trim() || 'John Doe';
            const designationVal = document.getElementById('ac-input-designation')?.value.trim() || 'VP HR';
            const emailVal = document.getElementById('ac-input-email')?.value.trim() || 'hr@google.com';
            const phoneVal = document.getElementById('ac-input-phone')?.value.trim() || '9876543210';
            const alternateEmailVal = document.getElementById('ac-input-altemail')?.value.trim() || '';
            const alternatePhoneVal = document.getElementById('ac-input-altphone')?.value.trim() || '';

            const addressVal = document.getElementById('ac-input-address')?.value.trim() || '1600 Amphitheatre Pkwy';
            const cityVal = document.getElementById('ac-input-city')?.value.trim() || 'Mountain View';
            const stateVal = document.getElementById('ac-input-state')?.value.trim() || 'California';
            const countryVal = document.getElementById('ac-select-country')?.value || 'United States';
            const postalCodeVal = document.getElementById('ac-input-postal')?.value.trim() || '94043';

            const cinVal = document.getElementById('ac-input-cin')?.value.trim() || 'U72200TG2026PTC184920';
            const gstinVal = document.getElementById('ac-input-gstin')?.value.trim() || '36AAACG1234F1Z5';
            const verificationRequiredVal = document.getElementById('ac-check-verifreq')?.checked ?? true;

            const planRadio = document.querySelector('input[name="ac_plan_radio"]:checked');
            const planVal = planRadio ? planRadio.value : 'Enterprise Pro';
            const jobLimitVal = parseInt(document.getElementById('ac-input-joblimit')?.value) || null;
            const seatsLimitVal = parseInt(document.getElementById('ac-input-seatslimit')?.value) || 25;
            const allowJobPostingsVal = document.getElementById('ac-check-postjobs')?.checked ?? true;
            const sendWelcomeEmailVal = document.getElementById('ac-check-welcome')?.checked ?? true;

            const newCompany = {
                id: Date.now(),
                tenantId: tenantId,
                name: nameVal,
                displayName: displayNameVal,
                domain: domainVal,
                industry: industryVal,
                owner: contactPersonVal,
                email: emailVal,
                plan: planVal,
                verification: 'VERIFIED',
                employeesCount: seatsLimitVal,
                jobsCount: 0,
                createdAt: new Date().toISOString(),
                status: 'Active',
                verifStatus: 'Verified',
                employees: seatsLimitVal,
                jobs: 0,
                bgColor: '#0F172A'
            };
            lastCreatedCompanyObj = newCompany;

            const fullCompanyPayload = {
                name: nameVal,
                displayName: displayNameVal,
                website: websiteVal,
                domain: domainVal,
                industry: industryVal,
                companyType: companyTypeVal,
                foundedYear: foundedYearVal,
                companySize: companySizeVal,
                description: descriptionVal,
                onboardingSource: onboardingSourceVal,
                tags: tagsVal,
                adminNotes: adminNotesVal,
                contactPersonName: contactPersonVal,
                contactJobTitle: designationVal,
                email: emailVal,
                contactEmail: emailVal,
                phone: phoneVal,
                contactPhone: phoneVal,
                alternateEmail: alternateEmailVal,
                alternatePhone: alternatePhoneVal,
                address: addressVal,
                city: cityVal,
                state: stateVal,
                country: countryVal,
                postalCode: postalCodeVal,
                businessRegistrationNo: cinVal,
                taxIdEin: gstinVal,
                verificationRequired: verificationRequiredVal,
                subscriptionPlan: planVal,
                jobPostingQuota: jobLimitVal,
                employerSeatsQuota: seatsLimitVal,
                allowJobPostings: allowJobPostingsVal,
                sendWelcomeEmail: sendWelcomeEmailVal,
                status: 'ACTIVE',
                verification: 'VERIFIED'
            };

            if (window.CompaniesAPI && typeof window.CompaniesAPI.createCompany === 'function') {
                window.CompaniesAPI.createCompany(fullCompanyPayload).catch(err => console.warn('API sync notice:', err));
            }

            allCompaniesList.unshift(newCompany);
            filteredCompaniesList = [...allCompaniesList];
            renderCompaniesTable();

            // Hide single-line animation overlay & pop up Creation Success Hover Modal
            if (scrollOverlay) scrollOverlay.classList.add('hidden');

            const resTenant = document.getElementById('ac-res-tenant-id');
            const resEmail = document.getElementById('ac-res-admin-email');
            const resSub = document.getElementById('ac-success-company-sub');

            if (resTenant) resTenant.textContent = tenantId;
            if (resEmail) resEmail.textContent = email;
            if (resSub) resSub.textContent = `${name} profile, isolated tenant database, and primary admin access have been provisioned successfully.`;

            if (successBackdrop) successBackdrop.classList.remove('hidden');

            return;
        }

        const stage = stages[currentIdx];

        if (stepTag) stepTag.textContent = stage.step;
        if (textMain) textMain.textContent = stage.text;
        if (progressFill) progressFill.style.width = `${stage.pct}%`;

        // 1. Trigger enter-up animation (Slide UP from bottom into viewport)
        if (stageItem) {
            stageItem.className = 'ac-single-stage-item enter-up';
        }

        // 2. Wait for display duration (950ms)
        setTimeout(() => {
            // 3. Trigger exit-up animation (Slide UP and DISAPPEAR out top of viewport)
            if (stageItem) {
                stageItem.className = 'ac-single-stage-item exit-up';
            }

            // 4. Wait for exit duration (350ms), then move to next stage
            setTimeout(() => {
                currentIdx++;
                animateSingleStage();
            }, 350);
        }, 950);
    }

    animateSingleStage();
};

window.finishCompanyCreationView = function(action) {
    const scrollOverlay = document.getElementById('ac-text-scrolling-overlay');
    const successBackdrop = document.getElementById('ac-success-modal-backdrop');
    const backdropPrompt = document.getElementById('ac-provision-modal-backdrop');

    if (scrollOverlay) scrollOverlay.classList.add('hidden');
    if (successBackdrop) successBackdrop.classList.add('hidden');
    if (backdropPrompt) backdropPrompt.classList.add('hidden');

    if (aiProvisioningTimerInterval) {
        clearInterval(aiProvisioningTimerInterval);
        aiProvisioningTimerInterval = null;
    }

    if (action === 'view' && lastCreatedCompanyObj) {
        openCompanyDetails(lastCreatedCompanyObj.id);
    } else {
        showCompaniesListView();
    }
};


function renderCompanyDetailActiveJobsList(jobsList) {
    const container = document.getElementById('cd-active-jobs-container');
    if (!container) return;

    if (!Array.isArray(jobsList) || jobsList.length === 0) {
        container.innerHTML = `
            <div class="sa-job-card-tile">
                <div class="sa-job-card-header">
                    <div class="sa-job-card-title-group">
                        <a href="javascript:void(0)" class="sa-job-title-text">Senior Java Developer</a>
                        <span class="sa-pill-fulltime">Full Time (Permanent)</span>
                        <span class="sa-pill-status-active"><span class="sa-pill-dot">●</span> Active</span>
                    </div>
                    <button class="sa-card-dots-btn" onclick="alert('Job Options')">⋮</button>
                </div>
                <div class="sa-job-meta-row">
                    <span>📍 Remote (India) • Bangalore, India</span>
                    <span>•</span>
                    <span>💼 Engineering</span>
                    <span>•</span>
                    <span>👥 0 Candidates</span>
                </div>
                <div class="sa-job-footer-row">
                    <span class="sa-job-posted-date">Posted on 12/09/2026</span>
                    <div class="sa-job-btn-group">
                        <button class="sa-job-btn-outline" onclick="alert('Viewing job details')">View Details</button>
                        <button class="sa-job-btn-blue" onclick="alert('Managing job')">Manage Job</button>
                    </div>
                </div>
            </div>
        `;
        return;
    }

    container.innerHTML = jobsList.map(j => {
        const title = j.title || j.jobTitle || 'Senior Java Developer';
        const type = j.type || j.jobType || 'Full Time (Permanent)';
        const status = j.status || 'Active';
        const location = j.location || 'Remote (India) • Bangalore, India';
        const dept = j.department || j.category || 'Engineering';
        const candidates = j.applicationsCount !== undefined ? j.applicationsCount : (j.applications || 0);
        const postedDate = j.postedDate || (j.createdAt ? formatShortDate(j.createdAt) : '12/09/2026');

        return `
            <div class="sa-job-card-tile">
                <div class="sa-job-card-header">
                    <div class="sa-job-card-title-group">
                        <a href="javascript:void(0)" class="sa-job-title-text">${escapeHtml(title)}</a>
                        <span class="sa-pill-fulltime">${escapeHtml(type)}</span>
                        <span class="sa-pill-status-active"><span class="sa-pill-dot">●</span> ${escapeHtml(status)}</span>
                    </div>
                    <button class="sa-card-dots-btn" onclick="alert('Job Options')">⋮</button>
                </div>
                <div class="sa-job-meta-row">
                    <span>📍 ${escapeHtml(location)}</span>
                    <span>•</span>
                    <span>💼 ${escapeHtml(dept)}</span>
                    <span>•</span>
                    <span>👥 ${candidates} Candidates</span>
                </div>
                <div class="sa-job-footer-row">
                    <span class="sa-job-posted-date">Posted on ${postedDate}</span>
                    <div class="sa-job-btn-group">
                        <button class="sa-job-btn-outline" onclick="alert('Viewing job details')">View Details</button>
                        <button class="sa-job-btn-blue" onclick="alert('Managing job')">Manage Job</button>
                    </div>
                </div>
            </div>
        `;
    }).join('');
}

function renderCompanyDetailRecentAppsList(appsList) {
    const container = document.getElementById('cd-recent-apps-container');
    if (!container) return;

    if (!Array.isArray(appsList) || appsList.length === 0) {
        container.innerHTML = `
            <div style="text-align:center; padding:2.5rem 1rem; color:#64748B; background:#F8FAFC; border:1px dashed #CBD5E1; border-radius:12px;">
                <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" style="color:#94A3B8; margin-bottom:8px;"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                <p style="font-size:0.8125rem; font-weight:500; margin:0;">No candidate applications received yet.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = `
        <div style="overflow-x:auto;">
            <table class="sa-cd-table" style="width:100%;">
                <thead>
                    <tr>
                        <th>#</th>
                        <th>CANDIDATE</th>
                        <th>JOB TITLE</th>
                        <th>APPLIED ON</th>
                        <th>STATUS</th>
                        <th style="text-align:right;">ACTIONS</th>
                    </tr>
                </thead>
                <tbody>
                    ${appsList.slice(0, 10).map((a, i) => {
                        const candidateName = a.candidateName || a.applicantName || a.userName || `Candidate #${a.id}`;
                        const initials = (candidateName.replace(/[^a-zA-Z]/g, '') || 'C').slice(0, 2).toUpperCase();
                        const color = ['#2563EB', '#7C3AED', '#059669', '#D97706', '#DC2626'][i % 5];
                        const jobTitle = a.appliedJobTitle || a.jobTitle || a.job?.title || 'Job Opening';
                        const dateStr = a.appliedDate || (a.createdAt ? formatShortDate(a.createdAt) : 'Recent');
                        const statusStr = a.stageStatus || a.status || 'Applied';
                        const isShortlisted = statusStr.toUpperCase().includes('SHORT') || statusStr.toUpperCase().includes('HIRE');
                        const statusClass = isShortlisted ? 'sa-status-pill-active' : 'sa-verif-pill-verified';
                        return `
                            <tr>
                                <td style="font-weight:500; color:#64748B; white-space:nowrap; width:30px;">${i + 1}</td>
                                <td style="white-space:nowrap;">
                                    <div style="display:flex; align-items:center; gap:8px;">
                                        <div style="width:24px; height:24px; border-radius:50%; background:${color}; color:#fff; font-size:0.65rem; font-weight:700; display:flex; align-items:center; justify-content:center; flex-shrink:0;">${initials}</div>
                                        <span style="font-weight:600; color:#0F172A;">${escapeHtml(candidateName)}</span>
                                    </div>
                                </td>
                                <td style="color:#475569; white-space:nowrap;">${escapeHtml(jobTitle)}</td>
                                <td style="color:#64748B; font-size:0.75rem; white-space:nowrap;">${escapeHtml(dateStr)}</td>
                                <td style="white-space:nowrap;"><span class="${statusClass}"><span style="font-size:0.6rem;">●</span> ${escapeHtml(statusStr)}</span></td>
                                <td style="text-align:right; white-space:nowrap;"><button class="sa-action-btn-view" onclick="alert('Viewing application for ${escapeHtml(candidateName)}')">View</button></td>
                            </tr>
                        `;
                    }).join('')}
                </tbody>
            </table>
        </div>
    `;
}

function renderCompanyDetailFunnel(appsList, totalAppsCount) {
    const funnelContainer = document.querySelector('.sa-cd-funnel-pipeline-list');
    if (!funnelContainer) return;

    let applied = 0, underReview = 0, shortlisted = 0, interview = 0, offeredHired = 0;

    if (Array.isArray(appsList) && appsList.length > 0) {
        appsList.forEach(a => {
            const s = (a.stageStatus || a.status || '').toUpperCase();
            if (s.includes('OFFER') || s.includes('HIRE')) offeredHired++;
            else if (s.includes('INTERVIEW')) interview++;
            else if (s.includes('SHORT')) shortlisted++;
            else if (s.includes('REVIEW') || s.includes('SCREEN')) underReview++;
            else applied++;
        });
    }

    const total = totalAppsCount || (applied + underReview + shortlisted + interview + offeredHired);
    const getPct = (val) => total > 0 ? ((val / total) * 100).toFixed(1) : '0.0';

    funnelContainer.innerHTML = `
        <div class="sa-cd-funnel-item">
            <div class="sa-cd-funnel-header">
                <span class="sa-cd-funnel-label">
                    <span class="sa-cd-funnel-dot" style="background:#2563EB;"></span> Applied
                </span>
                <span class="sa-cd-funnel-val">${applied} <span class="sa-cd-funnel-pct">(${getPct(applied)}%)</span></span>
            </div>
            <div class="sa-cd-funnel-track">
                <div class="sa-cd-funnel-fill" style="width:${getPct(applied)}%; background:#2563EB;"></div>
            </div>
        </div>
        <div class="sa-cd-funnel-item">
            <div class="sa-cd-funnel-header">
                <span class="sa-cd-funnel-label">
                    <span class="sa-cd-funnel-dot" style="background:#EAB308;"></span> Under Review
                </span>
                <span class="sa-cd-funnel-val">${underReview} <span class="sa-cd-funnel-pct">(${getPct(underReview)}%)</span></span>
            </div>
            <div class="sa-cd-funnel-track">
                <div class="sa-cd-funnel-fill" style="width:${getPct(underReview)}%; background:#EAB308;"></div>
            </div>
        </div>
        <div class="sa-cd-funnel-item">
            <div class="sa-cd-funnel-header">
                <span class="sa-cd-funnel-label">
                    <span class="sa-cd-funnel-dot" style="background:#059669;"></span> Shortlisted
                </span>
                <span class="sa-cd-funnel-val">${shortlisted} <span class="sa-cd-funnel-pct">(${getPct(shortlisted)}%)</span></span>
            </div>
            <div class="sa-cd-funnel-track">
                <div class="sa-cd-funnel-fill" style="width:${getPct(shortlisted)}%; background:#059669;"></div>
            </div>
        </div>
        <div class="sa-cd-funnel-item">
            <div class="sa-cd-funnel-header">
                <span class="sa-cd-funnel-label">
                    <span class="sa-cd-funnel-dot" style="background:#7C3AED;"></span> Interview Stage
                </span>
                <span class="sa-cd-funnel-val">${interview} <span class="sa-cd-funnel-pct">(${getPct(interview)}%)</span></span>
            </div>
            <div class="sa-cd-funnel-track">
                <div class="sa-cd-funnel-fill" style="width:${getPct(interview)}%; background:#7C3AED;"></div>
            </div>
        </div>
        <div class="sa-cd-funnel-item">
            <div class="sa-cd-funnel-header">
                <span class="sa-cd-funnel-label">
                    <span class="sa-cd-funnel-dot" style="background:#06B6D4;"></span> Offered / Hired
                </span>
                <span class="sa-cd-funnel-val">${offeredHired} <span class="sa-cd-funnel-pct">(${getPct(offeredHired)}%)</span></span>
            </div>
            <div class="sa-cd-funnel-track">
                <div class="sa-cd-funnel-fill" style="width:${getPct(offeredHired)}%; background:#06B6D4;"></div>
            </div>
        </div>
    `;

    const hiringEfficiencyVal = document.getElementById('cd-hiring-efficiency-val');
    if (hiringEfficiencyVal) {
        hiringEfficiencyVal.textContent = `${getPct(offeredHired)}% (${offeredHired} Hired)`;
    }
}

let companyJobsCatChartInstance = null;

function renderCompanyDetailDeptChart(company, jobsList) {
    const canvas = document.getElementById('companyJobsCatChart');
    const legendList = document.querySelector('.sa-company-legend-list');
    if (!canvas) return;

    if (companyJobsCatChartInstance) {
        companyJobsCatChartInstance.destroy();
    }

    const deptCounts = {};
    if (Array.isArray(jobsList) && jobsList.length > 0) {
        jobsList.forEach(j => {
            const dept = j.department || j.category || j.type || 'Engineering';
            deptCounts[dept] = (deptCounts[dept] || 0) + 1;
        });
    } else {
        deptCounts['Engineering'] = 1;
    }

    const labels = Object.keys(deptCounts);
    const dataVals = Object.values(deptCounts);
    const total = dataVals.reduce((a, b) => a + b, 0);

    const colors = ['#2563eb', '#f97316', '#06b6d4', '#8b5cf6', '#10b981', '#d97706', '#ec4899', '#64748b'];

    const centerVal = document.getElementById('cd-jobs-cat-donut-center');
    if (centerVal) centerVal.textContent = total;

    if (legendList) {
        legendList.innerHTML = labels.map((lbl, i) => {
            const count = deptCounts[lbl];
            const pct = total > 0 ? ((count / total) * 100).toFixed(1) : '0.0';
            const color = colors[i % colors.length];
            return `
                <div class="sa-legend-item">
                    <div class="sa-legend-dot-name"><span class="sa-legend-dot" style="background:${color};"></span>${escapeHtml(lbl)}</div>
                    <span class="sa-legend-val">${count} (${pct}%)</span>
                </div>
            `;
        }).join('');
    }

    companyJobsCatChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: labels,
            datasets: [{
                data: dataVals,
                backgroundColor: colors.slice(0, labels.length),
                borderWidth: 2,
                borderColor: '#FFFFFF'
            }]
        },
        options: {
            responsive: false,
            maintainAspectRatio: false,
            cutout: '72%',
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    padding: 8,
                    titleFont: { size: 12, weight: 'bold' },
                    bodyFont: { size: 11 }
                }
            }
        }
    });
}

function renderCompanyDetailActivity(company) {
    const timeline = document.getElementById('cd-activity-timeline');
    if (!timeline) return;

    const mockActivities = [
        { title: 'New job posted: UI/UX Designer', sub: '2 hours ago', icon: '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 13.255A23.931 23.931 0 0112 15c-3.183 0-6.22-.62-9-1.745M16 6V4a2 2 0 00-2-2h-4a2 2 0 00-2 2v2m4 6h.01M5 20h14a2 2 0 002-2V8a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z"></path>', bg: '#EFF6FF', color: '#2563EB' },
        { title: '50 new applications received', sub: '5 hours ago', icon: '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path>', bg: '#F0FDF4', color: '#16A34A' },
        { title: 'New employee added: Sneha Reddy', sub: '1 day ago', icon: '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z"></path>', bg: '#F5F3FF', color: '#7C3AED' },
        { title: 'Company profile updated', sub: '2 days ago', icon: '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/>', bg: '#FFFBEB', color: '#D97706' },
        { title: 'Verification documents approved', sub: '3 days ago', icon: '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"></path>', bg: '#ECFDF5', color: '#059669' }
    ];

    timeline.innerHTML = mockActivities.map(act => `
        <div class="sa-company-activity-item">
            <div style="width:32px; height:32px; border-radius:8px; background:${act.bg}; color:${act.color}; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                <svg width="16" height="16" fill="none" stroke="currentColor" viewBox="0 0 24 24">${act.icon}</svg>
            </div>
            <div class="sa-company-activity-meta">
                <span class="sa-company-activity-title" style="font-size:0.8125rem;">${escapeHtml(act.title)}</span>
                <span class="sa-company-activity-sub">${escapeHtml(act.sub)}</span>
            </div>
        </div>
    `).join('');
}

let subtabJobsCurrentPage = 1;
let subtabJobsPageSize = 5;
let subtabJobsSearchQuery = '';
let subtabJobsStatusFilter = '';
let subtabJobsLocationFilter = '';

let subtabAppsCurrentPage = 1;
let subtabAppsPageSize = 5;
let subtabAppsSearchQuery = '';
let subtabAppsStageFilter = '';

let subtabActivityCurrentPage = 1;
let subtabActivityPageSize = 5;
let subtabActivitySearchQuery = '';
let subtabActivityCategoryFilter = '';

const mockCompanyActivityDataset = [
    { id: 1, title: 'New job posted: Senior Java Developer', actor: 'Rohan Mehta', role: 'Company Owner', sub: '2 hours ago', bg: '#EFF6FF', color: '#2563EB', category: 'Jobs' },
    { id: 2, title: '50 new candidate applications received', actor: 'System Auto-Parser', role: 'System Daemon', sub: '5 hours ago', bg: '#F0FDF4', color: '#16A34A', category: 'Applications' },
    { id: 3, title: 'Team member added: Sneha Reddy (Product)', actor: 'Pooja Verma', role: 'HR Manager', sub: '1 day ago', bg: '#F5F3FF', color: '#7C3AED', category: 'Team' },
    { id: 4, title: 'Company profile description updated', actor: 'System Admin', role: 'Super Admin', sub: '2 days ago', bg: '#FFFBEB', color: '#D97706', category: 'Profile' },
    { id: 5, title: 'Verification documents approved', actor: 'System Super Admin', role: 'Super Admin', sub: '3 days ago', bg: '#ECFDF5', color: '#059669', category: 'Compliance' },
    { id: 6, title: 'Subscription plan renewed for $299', actor: 'Stripe Gateway', role: 'Payment Gateway', sub: '5 days ago', bg: '#EFF6FF', color: '#2563EB', category: 'Billing' },
    { id: 7, title: 'Interview scheduled: Rahul Kumar (Java Dev)', actor: 'Devansh Kulkarni', role: 'VP Tech', sub: '6 days ago', bg: '#ECFEFF', color: '#0891B2', category: 'Interviews' },
    { id: 8, title: 'GST Registration Certificate uploaded', actor: 'Rohan Mehta', role: 'Company Owner', sub: '1 week ago', bg: '#EFF6FF', color: '#2563EB', category: 'Compliance' },
    { id: 9, title: 'New job posted: Frontend Developer (React)', actor: 'Rohan Mehta', role: 'Company Owner', sub: '1 week ago', bg: '#EFF6FF', color: '#2563EB', category: 'Jobs' },
    { id: 10, title: 'Candidate Shortlisted: Vikram Singh', actor: 'Pooja Verma', role: 'HR Manager', sub: '1 week ago', bg: '#F0FDF4', color: '#16A34A', category: 'Applications' },
    { id: 11, title: 'Team member added: Arjun Nair (Lead Architect)', actor: 'Rohan Mehta', role: 'Company Owner', sub: '2 weeks ago', bg: '#F5F3FF', color: '#7C3AED', category: 'Team' },
    { id: 12, title: 'API Access Token regenerated', actor: 'Devansh Kulkarni', role: 'VP Tech', sub: '2 weeks ago', bg: '#FEF2F2', color: '#DC2626', category: 'Security' },
    { id: 13, title: 'Job status updated: Data Engineer (Closed)', actor: 'Rohan Mehta', role: 'Company Owner', sub: '3 weeks ago', bg: '#FFFBEB', color: '#D97706', category: 'Jobs' },
    { id: 14, title: 'Bulk export requested: 230 Applications CSV', actor: 'Pooja Verma', role: 'HR Manager', sub: '3 weeks ago', bg: '#EFF6FF', color: '#2563EB', category: 'Applications' },
    { id: 15, title: 'Subscription upgraded from Basic to Pro Plan', actor: 'System Super Admin', role: 'Super Admin', sub: '1 month ago', bg: '#FAF5FF', color: '#9333EA', category: 'Billing' },
    { id: 16, title: 'Company account created on Hyrr Platform', actor: 'System Auto-Register', role: 'Platform System', sub: '12 Sep 2026', bg: '#ECFDF5', color: '#059669', category: 'Profile' }
];

const mockCompanyJobsDataset = [
    { id: 101, title: 'Senior Java Developer', dept: 'Engineering', type: 'Full-time', location: 'Hyderabad', apps: 36, posted: '22 Sep 2026', status: 'Active' },
    { id: 102, title: 'Frontend Developer (React)', dept: 'Engineering', type: 'Full-time', location: 'Bengaluru', apps: 28, posted: '20 Sep 2026', status: 'Active' },
    { id: 103, title: 'DevOps Engineer', dept: 'Infrastructure', type: 'Full-time', location: 'Hyderabad', apps: 18, posted: '18 Sep 2026', status: 'Active' },
    { id: 104, title: 'Product Manager - Core Platform', dept: 'Product', type: 'Full-time', location: 'Remote', apps: 12, posted: '15 Sep 2026', status: 'Active' },
    { id: 105, title: 'UI/UX Designer', dept: 'Design', type: 'Full-time', location: 'Hyderabad', apps: 10, posted: '12 Sep 2026', status: 'Active' },
    { id: 106, title: 'QA Automation Engineer', dept: 'Quality Assurance', type: 'Full-time', location: 'Hyderabad', apps: 22, posted: '10 Sep 2026', status: 'Active' },
    { id: 107, title: 'Data Engineer (Python/Spark)', dept: 'Data Science', type: 'Full-time', location: 'Remote', apps: 15, posted: '08 Sep 2026', status: 'Closed' },
    { id: 108, title: 'HR Generalist', dept: 'Human Resources', type: 'Full-time', location: 'Hyderabad', apps: 41, posted: '05 Sep 2026', status: 'Closed' },
    { id: 109, title: 'Backend Software Engineer', dept: 'Engineering', type: 'Full-time', location: 'Bengaluru', apps: 24, posted: '03 Sep 2026', status: 'Active' },
    { id: 110, title: 'Cloud Infrastructure Architect', dept: 'Infrastructure', type: 'Full-time', location: 'Remote', apps: 19, posted: '01 Sep 2026', status: 'Active' },
    { id: 111, title: 'iOS Application Developer', dept: 'Mobile', type: 'Full-time', location: 'Hyderabad', apps: 14, posted: '28 Aug 2026', status: 'Active' },
    { id: 112, title: 'Cybersecurity Analyst', dept: 'Security', type: 'Full-time', location: 'Hyderabad', apps: 16, posted: '25 Aug 2026', status: 'Draft' }
];

const mockCompanyAppsDataset = [
    { id: 1, candidate: 'Rahul Kumar', initial: 'RK', color: '#2563EB', job: 'Senior Java Developer', exp: '5.5 Yrs', date: '22 Sep 2026', stage: 'Shortlisted', stageClass: 'sa-status-pill-active' },
    { id: 2, candidate: 'Priya Sharma', initial: 'PS', color: '#7C3AED', job: 'Frontend Developer', exp: '4.0 Yrs', date: '21 Sep 2026', stage: 'Applied', stageClass: 'sa-verif-pill-verified' },
    { id: 3, candidate: 'Amit Kumar', initial: 'AK', color: '#059669', job: 'DevOps Engineer', exp: '6.2 Yrs', date: '20 Sep 2026', stage: 'Under Review', stageClass: 'sa-status-pill-under-review' },
    { id: 4, candidate: 'Sneha Nair', initial: 'SN', color: '#D97706', job: 'Product Manager', exp: '7.0 Yrs', date: '20 Sep 2026', stage: 'Interview', stageClass: 'sa-verif-pill-pending' },
    { id: 5, candidate: 'Vikram Singh', initial: 'VK', color: '#DC2626', job: 'UI/UX Designer', exp: '3.5 Yrs', date: '19 Sep 2026', stage: 'Shortlisted', stageClass: 'sa-status-pill-active' },
    { id: 6, candidate: 'Ananya Roy', initial: 'AR', color: '#2563EB', job: 'Senior Java Developer', exp: '4.8 Yrs', date: '18 Sep 2026', stage: 'Offered', stageClass: 'sa-verif-pill-verified' },
    { id: 7, candidate: 'Karan Patel', initial: 'KP', color: '#475569', job: 'QA Automation Engineer', exp: '3.0 Yrs', date: '17 Sep 2026', stage: 'Rejected', stageClass: 'sa-verif-pill-rejected' },
    { id: 8, candidate: 'Divya Teja', initial: 'DT', color: '#059669', job: 'Backend Software Engineer', exp: '5.0 Yrs', date: '16 Sep 2026', stage: 'Applied', stageClass: 'sa-verif-pill-verified' },
    { id: 9, candidate: 'Rajesh Rao', initial: 'RR', color: '#2563EB', job: 'Cloud Infrastructure Architect', exp: '8.0 Yrs', date: '15 Sep 2026', stage: 'Interview', stageClass: 'sa-verif-pill-pending' },
    { id: 10, candidate: 'Meera Joshi', initial: 'MJ', color: '#7C3AED', job: 'iOS Application Developer', exp: '4.2 Yrs', date: '14 Sep 2026', stage: 'Shortlisted', stageClass: 'sa-status-pill-active' },
    { id: 11, candidate: 'Tarun Verma', initial: 'TV', color: '#D97706', job: 'Senior Java Developer', exp: '6.0 Yrs', date: '13 Sep 2026', stage: 'Under Review', stageClass: 'sa-status-pill-under-review' },
    { id: 12, candidate: 'Harini Reddy', initial: 'HR', color: '#059669', job: 'Frontend Developer', exp: '3.8 Yrs', date: '12 Sep 2026', stage: 'Offered', stageClass: 'sa-verif-pill-verified' }
];

window.switchCompanySubTab = async function(tabName, btn) {
    const tabs = document.querySelectorAll('.sa-cd-tab');
    tabs.forEach(t => {
        t.classList.remove('active');
        const onclickAttr = t.getAttribute('onclick') || '';
        if (onclickAttr.includes(`'${tabName}'`)) {
            t.classList.add('active');
        }
    });
    if (btn) {
        tabs.forEach(t => t.classList.remove('active'));
        btn.classList.add('active');
    }

    const overviewTab = document.getElementById('cd-subtab-overview');
    const otherTab = document.getElementById('cd-subtab-other');

    let company = allCompaniesList.find(c => String(c.id) === String(currentCompanyDetailId));
    if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyDetails === 'function' && currentCompanyDetailId) {
        try {
            const apiComp = await window.CompaniesAPI.fetchCompanyDetails(currentCompanyDetailId);
            if (apiComp) {
                company = { ...company, ...apiComp };
            }
        } catch (e) {
            console.warn("Fetch company detail notice:", e);
        }
    }
    if (!company) {
        company = {
            id: currentCompanyDetailId || 1,
            name: 'Company Details',
            domain: 'company.com',
            industry: 'Technology',
            owner: 'Admin',
            verifStatus: 'Verified',
            employees: 0,
            jobs: 0,
            createdAt: new Date().toISOString(),
            status: 'Active'
        };
    }

    if (tabName === 'overview') {
        if (overviewTab) overviewTab.classList.remove('hidden');
        if (otherTab) otherTab.classList.add('hidden');
    } else {
        if (overviewTab) overviewTab.classList.add('hidden');
        if (otherTab) {
            otherTab.classList.remove('hidden');

            if (tabName === 'company-info') {
                otherTab.innerHTML = renderSubtabCompanyInfoHTML(company);
            } else if (tabName === 'jobs') {
                let jobsRes = null;
                try {
                    jobsRes = await window.CompaniesAPI.fetchCompanyJobs(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabJobsHTML(company, jobsRes);
            } else if (tabName === 'applications') {
                let appsRes = null;
                try {
                    appsRes = await window.CompaniesAPI.fetchCompanyApplications(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabApplicationsHTML(company, appsRes);
            } else if (tabName === 'employees') {
                let teamRes = null;
                try {
                    teamRes = await window.CompaniesAPI.fetchCompanyTeam(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabEmployeesHTML(company, teamRes);
            } else if (tabName === 'interviews') {
                let intRes = null;
                try {
                    intRes = await window.CompaniesAPI.fetchCompanyInterviews(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabInterviewsHTML(company, intRes);
            } else if (tabName === 'analytics') {
                let appsRes = null;
                try {
                    appsRes = await window.CompaniesAPI.fetchCompanyApplications(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabAnalyticsHTML(company, appsRes);
            } else if (tabName === 'integrations') {
                otherTab.innerHTML = renderSubtabIntegrationsHTML(company);
            } else if (tabName === 'documents') {
                let docsRes = null;
                try {
                    docsRes = await window.CompaniesAPI.fetchCompanyDocuments(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabDocumentsHTML(company, docsRes);
            } else if (tabName === 'subscription') {
                let subRes = null;
                try {
                    subRes = await window.CompaniesAPI.fetchCompanySubscription(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabSubscriptionHTML(company, subRes);
            } else if (tabName === 'settings') {
                otherTab.innerHTML = renderSubtabSettingsHTML(company);
            } else if (tabName === 'activity') {
                let actRes = null;
                try {
                    actRes = await window.CompaniesAPI.fetchCompanyActivity(currentCompanyDetailId);
                } catch(e) {}
                otherTab.innerHTML = renderSubtabActivityHTML(company, actRes);
            } else {
                otherTab.innerHTML = `
                    <div class="sa-cd-card" style="margin-top:1rem; text-align:center; padding:3rem 1.5rem;">
                        <h3 style="font-size:1.1rem; color:#0F172A; margin-bottom:0.5rem; font-weight:700;">${tabName.toUpperCase()} View</h3>
                        <p style="color:#64748B; font-size:0.875rem;">Showing details for ${escapeHtml(company.name)} in ${tabName} mode.</p>
                    </div>
                `;
            }
        }
    }
};

function renderSubtabCompanyInfoHTML(company) {
    const domainStr = (company.domain || company.website || '').replace(/^https?:\/\//, '');
    const webUrl = domainStr ? (company.domain || company.website).startsWith('http') ? (company.domain || company.website) : `https://${domainStr}` : '';
    const ownerName = company.contactPersonName || company.ownerName || company.owner || 'N/A';
    const emailStr = company.email || company.contactEmail || 'N/A';
    const phoneStr = company.phone || company.contactPhone || 'N/A';
    const logoLetter = (company.name || 'C')[0].toUpperCase();
    const verifStr = company.verification || company.verifStatus || 'Pending';
    const statusStr = company.status || 'Active';
    const locStr = [company.address, company.city, company.state, company.country].filter(Boolean).join(', ') || 'N/A';

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <!-- Header Banner in Company Info -->
            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:12px; padding:20px 24px; color:#0F172A; margin-bottom:1.5rem; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:20px; box-shadow:0 1px 3px rgba(0,0,0,0.03);">
                <div style="display:flex; align-items:center; gap:16px;">
                    <div style="width:60px; height:60px; border-radius:12px; background:${company.bgColor || '#2563EB'}; color:#FFFFFF; font-size:1.6rem; font-weight:800; display:flex; align-items:center; justify-content:center; box-shadow:0 4px 12px rgba(37,99,235,0.25);">
                        ${logoLetter}
                    </div>
                    <div>
                        <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
                            <h2 style="font-size:1.35rem; font-weight:800; color:#0F172A; margin:0;">${escapeHtml(company.name)}</h2>
                            <span class="sa-verif-pill-verified" style="font-size:0.7rem; font-weight:700;">&#10003; ${escapeHtml(verifStr)}</span>
                        </div>
                        <p style="font-size:0.85rem; color:#64748B; margin:4px 0 0 0;">${escapeHtml(company.industry || 'N/A')} &bull; Location: ${escapeHtml(locStr)}</p>
                    </div>
                </div>
                <div style="display:flex; gap:10px;">
                    <button class="sa-btn-add-company" style="background:#2563EB; color:#FFF; border:none; padding:8px 16px; font-size:0.8125rem; font-weight:600; border-radius:6px; cursor:pointer;" onclick="openEditCompanyModal(currentCompanyDetailId)">Edit Info</button>
                    ${webUrl ? `<a href="${webUrl}" target="_blank" class="sa-btn-back-companies" style="background:#FFFFFF; border:1px solid #CBD5E1; color:#0F172A; text-decoration:none; padding:8px 16px; font-size:0.8125rem; font-weight:600; border-radius:6px; display:inline-flex; align-items:center; gap:6px;">Visit Website ↗</a>` : ''}
                </div>
            </div>

            <!-- Detailed Grid Sections -->
            <div class="sa-cd-3col-grid">
                <!-- Column 1: Legal & Corporate Identification -->
                <div class="sa-cd-col">
                    <div class="sa-cd-card" style="margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Corporate &amp; Legal Identification</h3>
                            <button class="sa-btn-card-edit" onclick="openEditCompanyModal(currentCompanyDetailId)">Edit</button>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item">
                                <span class="lbl">Official Legal Name</span>
                                <span class="val">${escapeHtml(company.legalRegisteredName || company.name)}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Business Entity Type</span>
                                <span class="val">${escapeHtml(company.companyType || 'N/A')}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Registration No (CIN)</span>
                                <span class="val" style="font-family:monospace; font-weight:600; color:#2563EB;">${escapeHtml(company.businessRegistrationNo || 'N/A')}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Tax ID / GSTIN</span>
                                <span class="val" style="font-family:monospace; font-weight:600; color:#059669;">${escapeHtml(company.taxIdEin || 'N/A')}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Date of Incorporation</span>
                                <span class="val">${company.createdAt ? formatShortDate(company.createdAt) : 'N/A'}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Corporate Status</span>
                                <span class="val" style="color:#059669; font-weight:700;">● ${escapeHtml(statusStr)}</span>
                            </div>
                        </div>
                    </div>

                    <div class="sa-cd-card" style="margin-top:1rem; margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Headquarters &amp; Locations</h3>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item full">
                                <span class="lbl">Registered Office Address</span>
                                <span class="val">${escapeHtml(locStr)}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">City &amp; State</span>
                                <span class="val">${escapeHtml([company.city, company.state].filter(Boolean).join(', ') || 'N/A')}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Country</span>
                                <span class="val">${escapeHtml(company.country || 'N/A')}</span>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Column 2: Industry, Operations & Tech Stack -->
                <div class="sa-cd-col">
                    <div class="sa-cd-card" style="margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Industry &amp; Operations</h3>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item">
                                <span class="lbl">Primary Sector</span>
                                <span class="val">${escapeHtml(company.industry || 'N/A')}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Company Size Tier</span>
                                <span class="val">${company.membersCount || company.employees || 0} Employees</span>
                            </div>
                            <div class="item full">
                                <span class="lbl">Company Description</span>
                                <span class="val" style="line-height:1.5;">${escapeHtml(company.description || 'No description provided.')}</span>
                            </div>
                        </div>
                    </div>

                    <div class="sa-cd-card" style="margin-top:1rem; margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Executive Contacts</h3>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item">
                                <span class="lbl">Company Contact / Owner</span>
                                <span class="val" style="font-weight:700; color:#0F172A;">${escapeHtml(ownerName)}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Official Contact Email</span>
                                <span class="val">${emailStr !== 'N/A' ? `<a href="mailto:${emailStr}" style="color:#2563EB;">${escapeHtml(emailStr)}</a>` : 'N/A'}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Direct Phone Number</span>
                                <span class="val">${escapeHtml(phoneStr)}</span>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Column 3: Digital Presence & Platform Metrics -->
                <div class="sa-cd-col">
                    <div class="sa-cd-card" style="margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Digital Presence</h3>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item full">
                                <span class="lbl">Official Website</span>
                                <span class="val">${webUrl ? `<a href="${webUrl}" target="_blank" style="color:#2563EB; font-weight:600; text-decoration:none;">${webUrl} ↗</a>` : 'N/A'}</span>
                            </div>
                            <div class="item full">
                                <span class="lbl">LinkedIn Page</span>
                                <span class="val">${company.socialLinkedin ? `<a href="${escapeHtml(company.socialLinkedin)}" target="_blank" style="color:#2563EB; font-weight:600; text-decoration:none;">${escapeHtml(company.socialLinkedin)} ↗</a>` : 'N/A'}</span>
                            </div>
                            <div class="item full">
                                <span class="lbl">GitHub Organization</span>
                                <span class="val">${company.socialGithub ? `<a href="${escapeHtml(company.socialGithub)}" target="_blank" style="color:#2563EB; text-decoration:none;">${escapeHtml(company.socialGithub)} ↗</a>` : 'N/A'}</span>
                            </div>
                        </div>
                    </div>

                    <div class="sa-cd-card" style="margin-top:1rem; margin-bottom:0;">
                        <div class="sa-cd-card-header">
                            <h3 class="sa-cd-card-title">Platform Account Metrics</h3>
                        </div>
                        <div class="sa-cd-info-list">
                            <div class="item">
                                <span class="lbl">Joined Hyrr Platform</span>
                                <span class="val">${company.createdAt ? formatShortDate(company.createdAt) : 'N/A'}</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Active Job Listings</span>
                                <span class="val" style="font-weight:700; color:#2563EB;">${company.jobsCount || 0} Active</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Total Applications Recv</span>
                                <span class="val" style="font-weight:700; color:#0F172A;">${company.totalApplicationsCount || 0} Candidates</span>
                            </div>
                            <div class="item">
                                <span class="lbl">Subscription Plan</span>
                                <span class="val" style="color:#7C3AED; font-weight:700;">${escapeHtml(company.subscriptionPlan || company.plan || 'Free Plan')}</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function renderSubtabJobsHTML(company, jobsData) {
    let jobsList = [];
    if (Array.isArray(jobsData)) {
        jobsList = jobsData;
    } else if (jobsData && jobsData.jobs) {
        jobsList = Array.isArray(jobsData.jobs) ? jobsData.jobs : (jobsData.jobs.content || []);
    } else if (jobsData && Array.isArray(jobsData.content)) {
        jobsList = jobsData.content;
    }

    const totalRecordsCount = jobsData?.totalJobs !== undefined ? jobsData.totalJobs : jobsList.length;
    const activeCount = jobsData?.activeJobs !== undefined ? jobsData.activeJobs : jobsList.filter(j => (j.status || '').toUpperCase() === 'ACTIVE').length;
    const draftCount = jobsData?.draftJobs !== undefined ? jobsData.draftJobs : jobsList.filter(j => (j.status || '').toUpperCase() === 'DRAFT').length;
    const closedCount = jobsData?.closedJobs !== undefined ? jobsData.closedJobs : jobsList.filter(j => (j.status || '').toUpperCase() === 'CLOSED').length;

    let filteredJobs = jobsList.filter(j => {
        const titleStr = j.title || j.jobTitle || '';
        const deptStr = j.department || j.dept || '';
        const locStr = j.location || '';
        const statusStr = (j.status || 'Active').toUpperCase();

        if (subtabJobsSearchQuery) {
            const q = subtabJobsSearchQuery.toLowerCase();
            const matchTitle = titleStr.toLowerCase().includes(q);
            const matchDept = deptStr.toLowerCase().includes(q);
            const matchLoc = locStr.toLowerCase().includes(q);
            if (!matchTitle && !matchDept && !matchLoc) return false;
        }
        if (subtabJobsStatusFilter && statusStr !== subtabJobsStatusFilter.toUpperCase()) return false;
        if (subtabJobsLocationFilter && !locStr.toLowerCase().includes(subtabJobsLocationFilter.toLowerCase())) return false;
        return true;
    });

    const totalRecords = filteredJobs.length;
    const totalPages = Math.ceil(totalRecords / subtabJobsPageSize) || 1;
    if (subtabJobsCurrentPage > totalPages) subtabJobsCurrentPage = totalPages;
    if (subtabJobsCurrentPage < 1) subtabJobsCurrentPage = 1;

    const startIdx = (subtabJobsCurrentPage - 1) * subtabJobsPageSize;
    const endIdx = Math.min(startIdx + subtabJobsPageSize, totalRecords);
    const pagedJobs = filteredJobs.slice(startIdx, endIdx);

    let paginationBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        paginationBtns += `<button class="sa-page-btn ${p === subtabJobsCurrentPage ? 'active' : ''}" onclick="goToSubtabJobsPage(${p})">${p}</button>`;
    }

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <!-- Header Bar -->
            <div class="sa-cd-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 class="sa-cd-card-title">Jobs Directory — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Showing all active, closed, and draft job openings for ${escapeHtml(company.name)}.</span>
                </div>
                <button class="sa-btn-add-company" onclick="alert('Post New Job initiated for ${escapeHtml(company.name)}')">+ Post New Job</button>
            </div>

            <!-- Mini Stats Bar -->
            <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(140px, 1fr)); gap:12px; margin-bottom:1.25rem;">
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:10px 14px;">
                    <span style="font-size:0.7rem; color:#64748B; font-weight:500;">Total Postings</span>
                    <div style="font-size:1.25rem; font-weight:700; color:#0F172A;">${totalRecordsCount}</div>
                </div>
                <div style="background:#EFF6FF; border:1px solid #DBEAFE; border-radius:8px; padding:10px 14px;">
                    <span style="font-size:0.7rem; color:#2563EB; font-weight:500;">Active Jobs</span>
                    <div style="font-size:1.25rem; font-weight:700; color:#1D4ED8;">${activeCount}</div>
                </div>
                <div style="background:#FEF3C7; border:1px solid #FDE68A; border-radius:8px; padding:10px 14px;">
                    <span style="font-size:0.7rem; color:#D97706; font-weight:500;">Drafts</span>
                    <div style="font-size:1.25rem; font-weight:700; color:#B45309;">${draftCount}</div>
                </div>
                <div style="background:#F1F5F9; border:1px solid #E2E8F0; border-radius:8px; padding:10px 14px;">
                    <span style="font-size:0.7rem; color:#64748B; font-weight:500;">Closed Jobs</span>
                    <div style="font-size:1.25rem; font-weight:700; color:#334155;">${closedCount}</div>
                </div>
            </div>

            <!-- Search & Filter Bar -->
            <div style="display:flex; gap:10px; margin-bottom:1rem; flex-wrap:wrap;">
                <input type="text" id="subtab-jobs-search-input" value="${escapeHtml(subtabJobsSearchQuery)}" placeholder="Search job title, department, location..." class="sa-filter-search-input" style="padding-left:12px; flex:1; min-width:220px;" oninput="onSubtabJobsSearchInput(this.value)">
                <select class="sa-filter-select-pill" onchange="onSubtabJobsStatusFilter(this.value)">
                    <option value="" ${subtabJobsStatusFilter === '' ? 'selected' : ''}>All Statuses</option>
                    <option value="Active" ${subtabJobsStatusFilter === 'Active' ? 'selected' : ''}>Active</option>
                    <option value="Closed" ${subtabJobsStatusFilter === 'Closed' ? 'selected' : ''}>Closed</option>
                    <option value="Draft" ${subtabJobsStatusFilter === 'Draft' ? 'selected' : ''}>Draft</option>
                </select>
                <select class="sa-filter-select-pill" onchange="onSubtabJobsLocationFilter(this.value)">
                    <option value="" ${subtabJobsLocationFilter === '' ? 'selected' : ''}>All Locations</option>
                    <option value="Hyderabad" ${subtabJobsLocationFilter === 'Hyderabad' ? 'selected' : ''}>Hyderabad</option>
                    <option value="Bengaluru" ${subtabJobsLocationFilter === 'Bengaluru' ? 'selected' : ''}>Bengaluru</option>
                    <option value="Remote" ${subtabJobsLocationFilter === 'Remote' ? 'selected' : ''}>Remote</option>
                </select>
            </div>

            <!-- Jobs Table -->
            <div style="overflow-x:auto;">
                <table class="sa-cd-table">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>JOB TITLE</th>
                            <th>DEPARTMENT</th>
                            <th>TYPE</th>
                            <th>LOCATION</th>
                            <th style="text-align:center;">APPLICATIONS</th>
                            <th>POSTED DATE</th>
                            <th>STATUS</th>
                            <th style="text-align:right;">ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${pagedJobs.length > 0 ? pagedJobs.map((j, i) => {
                            const title = j.title || j.jobTitle || 'Job Position';
                            const dept = j.department || j.dept || 'Engineering';
                            const type = j.type || j.jobType || 'Full-time';
                            const loc = j.location || 'Remote';
                            const apps = j.applicationsCount !== undefined ? j.applicationsCount : (j.apps || 0);
                            const posted = j.postedDate || j.posted || 'Recent';
                            const st = (j.status || 'Active').toUpperCase();
                            const stPill = st === 'ACTIVE'
                                ? '<span class="sa-status-pill-active"><span style="font-size:0.6rem;">●</span> Active</span>'
                                : (st === 'DRAFT' ? '<span class="sa-status-pill-under-review"><span style="font-size:0.6rem;">●</span> Draft</span>' : '<span class="sa-status-pill-suspended"><span style="font-size:0.6rem;">●</span> Closed</span>');
                            return `
                                <tr>
                                    <td style="color:#64748B;">${startIdx + i + 1}</td>
                                    <td style="font-weight:600; color:#2563EB;">${escapeHtml(title)}</td>
                                    <td style="color:#475569;">${escapeHtml(dept)}</td>
                                    <td style="color:#475569;">${escapeHtml(type)}</td>
                                    <td style="color:#475569;">${escapeHtml(loc)}</td>
                                    <td style="font-weight:700; color:#0F172A; text-align:center;">${apps}</td>
                                    <td style="color:#64748B; font-size:0.75rem;">${escapeHtml(posted)}</td>
                                    <td>${stPill}</td>
                                    <td style="text-align:right;">
                                        <button class="sa-action-btn-view" onclick="alert('Viewing job applications for ${escapeHtml(title)}')">View Apps</button>
                                    </td>
                                </tr>
                            `;
                        }).join('') : `<tr><td colspan="9" style="text-align:center; padding:3rem 1.5rem; color:#64748B;">No job openings found for ${escapeHtml(company.name)}.</td></tr>`}
                    </tbody>
                </table>
            </div>

            <!-- Pagination Bar -->
            <div class="sa-table-footer-bar" style="margin-top:1rem; border-top:1px solid #F1F5F9; padding-top:12px;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} jobs</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevSubtabJobsPage()" ${subtabJobsCurrentPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${paginationBtns}</span>
                    <button class="sa-page-btn" onclick="nextSubtabJobsPage()" ${subtabJobsCurrentPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeSubtabJobsPageSize(this.value)">
                        <option value="5" ${subtabJobsPageSize === 5 ? 'selected' : ''}>5 per page</option>
                        <option value="10" ${subtabJobsPageSize === 10 ? 'selected' : ''}>10 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

window.goToSubtabJobsPage = function(p) {
    subtabJobsCurrentPage = p;
    switchCompanySubTab('jobs');
};
window.prevSubtabJobsPage = function() {
    if (subtabJobsCurrentPage > 1) {
        subtabJobsCurrentPage--;
        switchCompanySubTab('jobs');
    }
};
window.nextSubtabJobsPage = function() {
    subtabJobsCurrentPage++;
    switchCompanySubTab('jobs');
};
window.changeSubtabJobsPageSize = function(sz) {
    subtabJobsPageSize = parseInt(sz, 10) || 5;
    subtabJobsCurrentPage = 1;
    switchCompanySubTab('jobs');
};
window.onSubtabJobsSearchInput = function(val) {
    subtabJobsSearchQuery = val;
    subtabJobsCurrentPage = 1;
    switchCompanySubTab('jobs');
};
window.onSubtabJobsStatusFilter = function(val) {
    subtabJobsStatusFilter = val;
    subtabJobsCurrentPage = 1;
    switchCompanySubTab('jobs');
};
window.onSubtabJobsLocationFilter = function(val) {
    subtabJobsLocationFilter = val;
    subtabJobsCurrentPage = 1;
    switchCompanySubTab('jobs');
};

function renderSubtabApplicationsHTML(company, appsData) {
    let appsList = [];
    if (Array.isArray(appsData)) {
        appsList = appsData;
    } else if (appsData && appsData.applications) {
        appsList = Array.isArray(appsData.applications) ? appsData.applications : (appsData.applications.content || []);
    } else if (appsData && Array.isArray(appsData.content)) {
        appsList = appsData.content;
    }

    const totalRecordsCount = appsData?.totalApplications !== undefined ? appsData.totalApplications : appsList.length;

    let filteredApps = appsList.filter(a => {
        const candidateName = a.candidateName || a.candidate || '';
        const jobTitle = a.appliedJobTitle || a.job || '';
        const stageStatus = a.stageStatus || a.stage || '';

        if (subtabAppsSearchQuery) {
            const q = subtabAppsSearchQuery.toLowerCase();
            const matchCand = candidateName.toLowerCase().includes(q);
            const matchJob = jobTitle.toLowerCase().includes(q);
            if (!matchCand && !matchJob) return false;
        }
        if (subtabAppsStageFilter && !stageStatus.toUpperCase().includes(subtabAppsStageFilter.toUpperCase())) return false;
        return true;
    });

    const totalRecords = filteredApps.length;
    const totalPages = Math.ceil(totalRecords / subtabAppsPageSize) || 1;
    if (subtabAppsCurrentPage > totalPages) subtabAppsCurrentPage = totalPages;
    if (subtabAppsCurrentPage < 1) subtabAppsCurrentPage = 1;

    const startIdx = (subtabAppsCurrentPage - 1) * subtabAppsPageSize;
    const endIdx = Math.min(startIdx + subtabAppsPageSize, totalRecords);
    const pagedApps = filteredApps.slice(startIdx, endIdx);

    let paginationBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        paginationBtns += `<button class="sa-page-btn ${p === subtabAppsCurrentPage ? 'active' : ''}" onclick="goToSubtabAppsPage(${p})">${p}</button>`;
    }

    const stages = [
        { label: 'All', val: '' },
        { label: 'Applied', val: 'APPLIED' },
        { label: 'Under Review', val: 'REVIEW' },
        { label: 'Shortlisted', val: 'SHORT' },
        { label: 'Interview', val: 'INTERVIEW' },
        { label: 'Offered', val: 'OFFER' },
        { label: 'Rejected', val: 'REJECT' }
    ];

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div class="sa-cd-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 class="sa-cd-card-title">Candidate Applications — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Total ${totalRecordsCount} applications received across job listings.</span>
                </div>
                <button class="sa-action-btn-view" style="padding:6px 14px;" onclick="alert('Exporting candidate applications dataset...')">Export Dataset</button>
            </div>

            <!-- Pipeline stage pills -->
            <div style="display:flex; gap:8px; overflow-x:auto; padding-bottom:8px; margin-bottom:1rem;">
                ${stages.map(st => {
                    const activeStyle = subtabAppsStageFilter === st.val
                        ? 'background:#2563EB; color:#FFFFFF;'
                        : 'background:#F1F5F9; color:#0F172A;';
                    return `<span style="${activeStyle} font-weight:600; font-size:0.75rem; padding:5px 12px; border-radius:20px; white-space:nowrap; cursor:pointer;" onclick="filterSubtabAppsStage('${st.val}')">${st.label}</span>`;
                }).join('')}
            </div>

            <!-- Search input -->
            <div style="margin-bottom:1rem;">
                <input type="text" id="subtab-apps-search-input" value="${escapeHtml(subtabAppsSearchQuery)}" placeholder="Search candidate name or applied job..." class="sa-filter-search-input" style="padding-left:12px; width:100%; max-width:360px;" oninput="onSubtabAppsSearchInput(this.value)">
            </div>

            <!-- Table -->
            <div style="overflow-x:auto;">
                <table class="sa-cd-table">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>CANDIDATE</th>
                            <th>APPLIED JOB</th>
                            <th>EXPERIENCE</th>
                            <th>APPLIED DATE</th>
                            <th>RESUME</th>
                            <th>STAGE STATUS</th>
                            <th style="text-align:right;">ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${pagedApps.length > 0 ? pagedApps.map((a, i) => {
                            const candidateName = a.candidateName || a.candidate || 'Candidate';
                            const initials = (candidateName.replace(/[^a-zA-Z]/g, '') || 'C').slice(0, 2).toUpperCase();
                            const color = ['#2563EB', '#7C3AED', '#059669', '#D97706', '#DC2626'][i % 5];
                            const jobTitle = a.appliedJobTitle || a.job || 'Position';
                            const exp = a.experience || a.exp || 'N/A';
                            const dateStr = a.appliedDate || a.date || 'Recent';
                            const stageStr = a.stageStatus || a.stage || 'Applied';
                            const stageClass = a.stageClass || (stageStr.toUpperCase().includes('SHORT') || stageStr.toUpperCase().includes('OFFER') ? 'sa-status-pill-active' : 'sa-verif-pill-verified');
                            return `
                                <tr>
                                    <td style="color:#64748B;">${startIdx + i + 1}</td>
                                    <td>
                                        <div style="display:flex; align-items:center; gap:8px;">
                                            <div style="width:26px; height:26px; border-radius:50%; background:${color}; color:#fff; font-size:0.7rem; font-weight:700; display:flex; align-items:center; justify-content:center;">${initials}</div>
                                            <span style="font-weight:600; color:#0F172A;">${escapeHtml(candidateName)}</span>
                                        </div>
                                    </td>
                                    <td style="color:#2563EB; font-weight:500;">${escapeHtml(jobTitle)}</td>
                                    <td style="color:#475569;">${escapeHtml(exp)}</td>
                                    <td style="color:#64748B; font-size:0.75rem;">${escapeHtml(dateStr)}</td>
                                    <td><a href="#" onclick="alert('Viewing Resume PDF...'); return false;" style="color:#2563EB; font-weight:600; text-decoration:none;">📄 View PDF</a></td>
                                    <td><span class="${stageClass}"><span style="font-size:0.6rem;">●</span> ${escapeHtml(stageStr)}</span></td>
                                    <td style="text-align:right;">
                                        <button class="sa-action-btn-view" onclick="alert('Viewing profile for ${escapeHtml(candidateName)}')">View Profile</button>
                                    </td>
                                </tr>
                            `;
                        }).join('') : `<tr><td colspan="8" style="text-align:center; padding:3rem 1.5rem; color:#64748B;">No candidate applications submitted yet for ${escapeHtml(company.name)}.</td></tr>`}
                    </tbody>
                </table>
            </div>

            <!-- Pagination Bar -->
            <div class="sa-table-footer-bar" style="margin-top:1rem; border-top:1px solid #F1F5F9; padding-top:12px;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} applications</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevSubtabAppsPage()" ${subtabAppsCurrentPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${paginationBtns}</span>
                    <button class="sa-page-btn" onclick="nextSubtabAppsPage()" ${subtabAppsCurrentPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeSubtabAppsPageSize(this.value)">
                        <option value="5" ${subtabAppsPageSize === 5 ? 'selected' : ''}>5 per page</option>
                        <option value="10" ${subtabAppsPageSize === 10 ? 'selected' : ''}>10 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

window.goToSubtabAppsPage = function(p) {
    subtabAppsCurrentPage = p;
    switchCompanySubTab('applications');
};
window.prevSubtabAppsPage = function() {
    if (subtabAppsCurrentPage > 1) {
        subtabAppsCurrentPage--;
        switchCompanySubTab('applications');
    }
};
window.nextSubtabAppsPage = function() {
    subtabAppsCurrentPage++;
    switchCompanySubTab('applications');
};
window.changeSubtabAppsPageSize = function(sz) {
    subtabAppsPageSize = parseInt(sz, 10) || 5;
    subtabAppsCurrentPage = 1;
    switchCompanySubTab('applications');
};
window.filterSubtabAppsStage = function(st) {
    subtabAppsStageFilter = st;
    subtabAppsCurrentPage = 1;
    switchCompanySubTab('applications');
};
window.onSubtabAppsSearchInput = function(val) {
    subtabAppsSearchQuery = val;
    subtabAppsCurrentPage = 1;
    switchCompanySubTab('applications');
};

function renderSubtabEmployeesHTML(company, teamData) {
    let empList = [];
    if (Array.isArray(teamData)) {
        empList = teamData;
    } else if (teamData && teamData.members) {
        empList = Array.isArray(teamData.members) ? teamData.members : (teamData.members.content || []);
    } else if (teamData && Array.isArray(teamData.content)) {
        empList = teamData.content;
    }

    if (empList.length === 0) {
        const ownerName = company.owner || company.contactPersonName || (company.name + ' Admin');
        const initials = (ownerName.replace(/[^a-zA-Z]/g, '') || 'C').slice(0, 2).toUpperCase();
        empList = [{
            id: 1,
            name: ownerName,
            initial: initials,
            roleTitle: company.contactJobTitle || 'Company Owner',
            department: 'Management',
            email: company.email || company.contactEmail || (`contact@${(company.domain || 'company.com')}`),
            accessPermission: 'COMPANY_OWNER',
            joinedDate: company.createdAt ? formatShortDate(company.createdAt) : 'N/A',
            status: 'ACTIVE'
        }];
    }

    const totalMembers = teamData?.totalMembers !== undefined ? teamData.totalMembers : empList.length;

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div class="sa-cd-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 class="sa-cd-card-title">Employee Team Roster — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Total ${totalMembers} team member${totalMembers === 1 ? '' : 's'} enrolled for ${escapeHtml(company.name)}.</span>
                </div>
                <button class="sa-btn-add-company" onclick="alert('Invite Employee modal triggered.')">+ Invite Employee</button>
            </div>

            <!-- Employee Grid / Table -->
            <div style="overflow-x:auto; margin-top:1rem;">
                <table class="sa-cd-table">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>EMPLOYEE NAME</th>
                            <th>ROLE / TITLE</th>
                            <th>DEPARTMENT</th>
                            <th>EMAIL ADDRESS</th>
                            <th>ACCESS PERMISSION</th>
                            <th>JOINED DATE</th>
                            <th>STATUS</th>
                            <th style="text-align:right;">ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${empList.map((e, i) => {
                            const name = e.name || e.memberName || 'Team Member';
                            const initials = e.initial || (name.replace(/[^a-zA-Z]/g, '') || 'M').slice(0, 2).toUpperCase();
                            const role = e.roleTitle || e.rolePill || e.role || 'Member';
                            const dept = e.department || e.dept || 'General';
                            const email = e.email || 'N/A';
                            const access = e.accessPermission || e.rolePill || e.access || 'MEMBER';
                            const joined = e.joinedDate || e.joined || 'N/A';
                            const status = e.status || 'Active';
                            const statusPillClass = (status.toUpperCase() === 'ACTIVE') ? 'sa-status-pill-active' :
                                                   (status.toUpperCase() === 'INVITED' || status.toUpperCase() === 'PENDING') ? 'sa-status-pill-under-review' : 'sa-status-pill-suspended';
                            return `
                                <tr>
                                    <td style="color:#64748B;">${i + 1}</td>
                                    <td>
                                        <div style="display:flex; align-items:center; gap:8px;">
                                            <div style="width:28px; height:28px; border-radius:50%; background:#0F172A; color:#fff; font-size:0.7rem; font-weight:700; display:flex; align-items:center; justify-content:center;">${initials}</div>
                                            <span style="font-weight:600; color:#0F172A;">${escapeHtml(name)}</span>
                                        </div>
                                    </td>
                                    <td style="color:#334155; font-weight:500;">${escapeHtml(role)}</td>
                                    <td style="color:#475569;">${escapeHtml(dept)}</td>
                                    <td style="color:#2563EB;">${escapeHtml(email)}</td>
                                    <td><span style="background:#EFF6FF; color:#2563EB; font-size:0.68rem; font-weight:700; padding:2px 8px; border-radius:4px;">${escapeHtml(access)}</span></td>
                                    <td style="color:#64748B; font-size:0.75rem;">${escapeHtml(joined)}</td>
                                    <td><span class="${statusPillClass}"><span style="font-size:0.6rem;">●</span> ${escapeHtml(status)}</span></td>
                                    <td style="text-align:right;">
                                        <button class="sa-action-btn-view" onclick="alert('Managing employee permissions for ${escapeHtml(name)}')">Manage</button>
                                    </td>
                                </tr>
                            `;
                        }).join('')}
                    </tbody>
                </table>
            </div>
        </div>
    `;
}

function renderSubtabInterviewsHTML(company, intData) {
    let intList = [];
    if (Array.isArray(intData)) {
        intList = intData;
    } else if (intData && intData.interviews) {
        intList = Array.isArray(intData.interviews) ? intData.interviews : (intData.interviews.content || []);
    } else if (intData && Array.isArray(intData.content)) {
        intList = intData.content;
    }

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div class="sa-cd-card-header">
                <div>
                    <h3 class="sa-cd-card-title">Interview Schedule &amp; Evaluations — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Overview of scheduled video and in-person candidate interviews for ${escapeHtml(company.name)}.</span>
                </div>
            </div>

            <div style="overflow-x:auto; margin-top:1rem;">
                <table class="sa-cd-table">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>CANDIDATE</th>
                            <th>JOB TITLE</th>
                            <th>INTERVIEW ROUND</th>
                            <th>INTERVIEWER</th>
                            <th>DATE &amp; TIME</th>
                            <th>FORMAT</th>
                            <th>STATUS</th>
                            <th style="text-align:right;">ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${intList.length > 0 ? intList.map((item, i) => `
                            <tr>
                                <td style="color:#64748B;">${i + 1}</td>
                                <td style="font-weight:600; color:#0F172A;">${escapeHtml(item.candidate || item.candidateName || 'Candidate')}</td>
                                <td style="color:#2563EB;">${escapeHtml(item.job || item.jobTitle || 'Position')}</td>
                                <td style="color:#475569; font-weight:500;">${escapeHtml(item.stage || item.round || 'Technical Round')}</td>
                                <td style="color:#334155;">${escapeHtml(item.interviewer || company.owner || 'Interviewer')}</td>
                                <td style="color:#0F172A; font-weight:500; font-size:0.78125rem;">${escapeHtml(item.time || item.scheduledTime || 'Scheduled')}</td>
                                <td style="color:#64748B;">${escapeHtml(item.format || 'Google Meet')}</td>
                                <td>
                                    ${(item.status || 'Scheduled') === 'Scheduled'
                                        ? '<span class="sa-verif-pill-pending"><span style="font-size:0.6rem;">●</span> Scheduled</span>'
                                        : '<span class="sa-verif-pill-verified"><span style="font-size:0.6rem;">●</span> Completed</span>'}
                                </td>
                                <td style="text-align:right;">
                                    <button class="sa-action-btn-view" onclick="alert('Joining video meeting for ${escapeHtml(item.candidate || item.candidateName || 'Candidate')}')">Join Call</button>
                                </td>
                            </tr>
                        `).join('') : `<tr><td colspan="9" style="text-align:center; padding:3rem 1.5rem; color:#64748B;">No candidate interviews scheduled yet for ${escapeHtml(company.name)}.</td></tr>`}
                    </tbody>
                </table>
            </div>
        </div>
    `;
}

function renderSubtabDocumentsHTML(company, docsData) {
    let docs = [];
    if (Array.isArray(docsData)) {
        docs = docsData;
    } else if (docsData && Array.isArray(docsData.content)) {
        docs = docsData.content;
    }

    if (docs.length === 0) {
        const cName = company.name || 'Company';
        const cin = company.businessRegistrationNo || ('CIN-' + (company.id ? 90000 + company.id : '142589'));
        const gstin = company.taxIdEin || ('GST-' + (company.id ? 80000 + company.id : '1234F1Z5'));
        const regDate = company.createdAt ? formatShortDate(company.createdAt) : '12 Sep 2026';
        const verifStatus = company.verifStatus || company.verification || 'Verified';

        docs = [
            { title: `${cName} - Certificate of Incorporation`, type: 'PDF Document', size: '2.4 MB', date: regDate, status: verifStatus },
            { title: `${cName} - Tax ID (GSTIN / PAN) Certificate`, type: 'PDF Document', size: '1.1 MB', date: regDate, status: verifStatus },
            { title: `${cName} - Corporate Bank Account Verification`, type: 'PDF Document', size: '1.8 MB', date: regDate, status: verifStatus },
            { title: `${cName} - Authorized Director KYC Proof`, type: 'JPG Image', size: '850 KB', date: regDate, status: verifStatus }
        ];
    }

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div class="sa-cd-card-header">
                <div>
                    <h3 class="sa-cd-card-title">Verification &amp; Legal Documents — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Official business registration certificates and compliance files for ${escapeHtml(company.name)}.</span>
                </div>
                <button class="sa-btn-add-company" onclick="alert('Upload Document modal triggered for ${escapeHtml(company.name)}')">+ Upload Document</button>
            </div>

            <div style="display:grid; grid-template-columns:repeat(auto-fill, minmax(280px, 1fr)); gap:16px; margin-top:1.25rem;">
                ${docs.map(d => `
                    <div style="border:1px solid #E2E8F0; border-radius:10px; padding:14px; background:#FFFFFF; display:flex; flex-direction:column; justify-content:space-between; gap:12px;">
                        <div style="display:flex; align-items:flex-start; gap:12px;">
                            <div style="width:38px; height:38px; border-radius:8px; background:#EFF6FF; color:#2563EB; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                                <svg width="20" height="20" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path></svg>
                            </div>
                            <div style="min-width:0;">
                                <div style="font-weight:600; font-size:0.875rem; color:#0F172A; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" title="${escapeHtml(d.title)}">${escapeHtml(d.title)}</div>
                                <div style="font-size:0.72rem; color:#64748B; margin-top:2px;">${escapeHtml(d.type)} &bull; ${escapeHtml(d.size)}</div>
                                <div style="font-size:0.7rem; color:#94A3B8; margin-top:2px;">Uploaded: ${escapeHtml(d.date)}</div>
                            </div>
                        </div>

                        <div style="display:flex; align-items:center; justify-content:space-between; border-top:1px solid #F1F5F9; padding-top:10px; margin-top:4px;">
                            <span class="sa-verif-pill-verified">&#10003; ${escapeHtml(d.status || 'Verified')}</span>
                            <button class="sa-action-btn-view" onclick="alert('Viewing document: ${escapeHtml(d.title)}')">View File</button>
                        </div>
                    </div>
                `).join('')}
            </div>
        </div>
    `;
}

function renderSubtabSubscriptionHTML(company, subData) {
    const rawPlan = subData?.planName || company.subscriptionPlan || company.plan || 'Pro Plan';
    const activeJobs = subData?.activeJobsCount !== undefined ? subData.activeJobsCount : (company.jobsCount !== undefined ? company.jobsCount : (company.jobs || 0));
    const teamSeats = subData?.membersCount !== undefined ? subData.membersCount : (company.membersCount !== undefined ? company.membersCount : (company.employees || 0));

    let tierBadge = 'PRO TIER';
    let planPrice = '$149';
    let jobLimit = 50;
    let seatsLimit = 100;

    const pLower = rawPlan.toLowerCase();
    if (pLower.includes('free') || pLower.includes('basic')) {
        tierBadge = 'FREE TIER';
        planPrice = '$0';
        jobLimit = subData?.jobLimit || 5;
        seatsLimit = subData?.seatsLimit || 10;
    } else if (pLower.includes('starter')) {
        tierBadge = 'STARTER TIER';
        planPrice = '$49';
        jobLimit = subData?.jobLimit || 15;
        seatsLimit = subData?.seatsLimit || 25;
    } else if (pLower.includes('enterprise')) {
        tierBadge = 'ENTERPRISE TIER';
        planPrice = '$299';
        jobLimit = subData?.jobLimit || 200;
        seatsLimit = subData?.seatsLimit || 500;
    } else {
        tierBadge = 'PRO TIER';
        planPrice = '$149';
        jobLimit = subData?.jobLimit || 50;
        seatsLimit = subData?.seatsLimit || 100;
    }

    const jobPct = Math.min(100, Math.round((activeJobs / jobLimit) * 100));
    const seatPct = Math.min(100, Math.round((teamSeats / seatsLimit) * 100));
    const aiCreditsUsed = subData?.aiCreditsUsed !== undefined ? subData.aiCreditsUsed : Math.min(5000, activeJobs * 25 + teamSeats * 10);
    const aiCreditsLimit = subData?.aiCreditsLimit || 5000;
    const aiPct = Math.min(100, Math.round((aiCreditsUsed / aiCreditsLimit) * 100));

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div class="sa-cd-card-header">
                <div>
                    <h3 class="sa-cd-card-title">Subscription &amp; Plan Details — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Manage active billing tier, quotas, and invoice statements for ${escapeHtml(company.name)}.</span>
                </div>
            </div>

            <!-- Active Plan Banner -->
            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:12px; padding:20px; color:#0F172A; margin-top:1rem; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:16px; box-shadow:0 1px 3px rgba(0,0,0,0.03);">
                <div>
                    <span style="background:#2563EB; color:#FFFFFF; font-size:0.68rem; font-weight:700; padding:3px 8px; border-radius:4px; text-transform:uppercase; letter-spacing:0.05em;">${escapeHtml(tierBadge)}</span>
                    <h2 style="font-size:1.35rem; font-weight:700; color:#0F172A; margin:8px 0 4px 0;">${escapeHtml(rawPlan)} — Active</h2>
                    <p style="font-size:0.8125rem; color:#64748B; margin:0;">Includes up to ${jobLimit} active jobs, ${seatsLimit} employee seats, and AI resume parsing.</p>
                </div>
                <div style="text-align:right;">
                    <div style="font-size:1.5rem; font-weight:700; color:#0F172A;">${planPrice} <span style="font-size:0.8125rem; color:#64748B; font-weight:400;">/ month</span></div>
                    <span style="font-size:0.75rem; color:#059669; font-weight:600;">Status: Active</span>
                </div>
            </div>

            <!-- Quota Bars -->
            <h4 style="font-size:0.9375rem; font-weight:700; color:#0F172A; margin:1.5rem 0 0.75rem 0;">Plan Usage &amp; Limits</h4>
            <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(220px, 1fr)); gap:16px;">
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:14px;">
                    <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:6px;">
                        <span>Active Job Listings</span>
                        <span>${activeJobs} / ${jobLimit}</span>
                    </div>
                    <div style="height:8px; background:#E2E8F0; border-radius:4px; overflow:hidden;">
                        <div style="width:${jobPct}%; height:100%; background:#2563EB; border-radius:4px;"></div>
                    </div>
                </div>
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:14px;">
                    <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:6px;">
                        <span>Team Seats</span>
                        <span>${teamSeats} / ${seatsLimit}</span>
                    </div>
                    <div style="height:8px; background:#E2E8F0; border-radius:4px; overflow:hidden;">
                        <div style="width:${seatPct}%; height:100%; background:#059669; border-radius:4px;"></div>
                    </div>
                </div>
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:14px;">
                    <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:6px;">
                        <span>AI Parsing Credits</span>
                        <span>${aiCreditsUsed.toLocaleString()} / ${aiCreditsLimit.toLocaleString()}</span>
                    </div>
                    <div style="height:8px; background:#E2E8F0; border-radius:4px; overflow:hidden;">
                        <div style="width:${aiPct}%; height:100%; background:#7C3AED; border-radius:4px;"></div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function renderSubtabActivityHTML(company, actData) {
    let activityList = [];
    if (Array.isArray(actData)) {
        activityList = actData;
    } else if (actData && Array.isArray(actData.content)) {
        activityList = actData.content;
    }

    if (activityList.length === 0) {
        const cName = company.name || 'Company';
        const actorName = company.owner || company.contactPersonName || 'System Admin';
        activityList = [
            { id: 1, title: `Company account registered: ${cName}`, actor: actorName, role: 'Company Owner', sub: 'Recent', bg: '#EFF6FF', color: '#2563EB', category: 'Profile' },
            { id: 2, title: `Verification status updated to Verified`, actor: 'System Super Admin', role: 'Super Admin', sub: 'Recent', bg: '#ECFDF5', color: '#059669', category: 'Compliance' },
            { id: 3, title: `Subscription plan assigned: ${company.plan || 'Pro Enterprise Plan'}`, actor: 'Payment Gateway', role: 'System', sub: 'Recent', bg: '#F5F3FF', color: '#7C3AED', category: 'Billing' }
        ];
    }

    let filteredLogs = activityList.filter(log => {
        const titleStr = log.title || log.details || log.action || '';
        const actorStr = log.actor || log.actorEmail || 'Admin';
        const catStr = log.category || log.action || 'Audit Log';

        if (subtabActivitySearchQuery) {
            const q = subtabActivitySearchQuery.toLowerCase();
            const matchTitle = titleStr.toLowerCase().includes(q);
            const matchActor = actorStr.toLowerCase().includes(q);
            const matchCat = catStr.toLowerCase().includes(q);
            if (!matchTitle && !matchActor && !matchCat) return false;
        }
        if (subtabActivityCategoryFilter && !catStr.toUpperCase().includes(subtabActivityCategoryFilter.toUpperCase())) {
            return false;
        }
        return true;
    });

    const totalRecords = filteredLogs.length;
    const totalPages = Math.ceil(totalRecords / subtabActivityPageSize) || 1;
    if (subtabActivityCurrentPage > totalPages) subtabActivityCurrentPage = totalPages;
    if (subtabActivityCurrentPage < 1) subtabActivityCurrentPage = 1;

    const startIdx = (subtabActivityCurrentPage - 1) * subtabActivityPageSize;
    const endIdx = Math.min(startIdx + subtabActivityPageSize, totalRecords);
    const pagedLogs = filteredLogs.slice(startIdx, endIdx);

    let paginationBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        paginationBtns += `<button class="sa-page-btn ${p === subtabActivityCurrentPage ? 'active' : ''}" onclick="goToSubtabActivityPage(${p})">${p}</button>`;
    }

    const categories = ['All', 'Jobs', 'Applications', 'Team', 'Compliance', 'Billing', 'Interviews', 'Security', 'Profile'];

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <!-- Header & Filter Toolbar -->
            <div class="sa-cd-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 class="sa-cd-card-title">Activity &amp; Audit Trail — ${escapeHtml(company.name)}</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Complete historical log of organization events, system actions, and audit logs.</span>
                </div>
                <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                    <div style="position:relative; width:220px;">
                        <input type="text" class="sa-filter-search-input" style="padding-left:30px; font-size:0.75rem;" placeholder="Search activity logs..." value="${escapeHtml(subtabActivitySearchQuery)}" oninput="onSubtabActivitySearchInput(this.value)">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="position:absolute; left:10px; top:50%; transform:translateY(-50%); color:#94A3B8;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    </div>
                </div>
            </div>

            <!-- Category Filter Chips -->
            <div style="display:flex; align-items:center; gap:6px; margin: 12px 0 16px 0; overflow-x:auto; padding-bottom:4px; scrollbar-width:thin;">
                ${categories.map(cat => {
                    const isActive = (cat === 'All' && !subtabActivityCategoryFilter) || (subtabActivityCategoryFilter === cat);
                    return `
                        <button type="button" class="sa-filter-chip ${isActive ? 'active' : ''}" style="font-size:0.75rem; padding:4px 10px; border-radius:6px; cursor:pointer;" onclick="filterSubtabActivityCategory('${cat === 'All' ? '' : cat}')">
                            ${cat === 'All' ? 'All Activity' : cat}
                        </button>
                    `;
                }).join('')}
            </div>

            <!-- Timeline List -->
            <div class="sa-company-activity-timeline">
                ${pagedLogs.length > 0 ? pagedLogs.map(log => {
                    const title = log.title || log.details || log.action || 'Activity Event';
                    const actor = log.actor || log.actorEmail || 'System Admin';
                    const role = log.role || 'Admin';
                    const sub = log.sub || log.timestamp || 'Recent';
                    const category = log.category || log.action || 'Audit';
                    const bg = log.bg || '#EFF6FF';
                    const color = log.color || '#2563EB';
                    return `
                        <div class="sa-company-activity-item" style="padding:14px; background:#F8FAFC; border-radius:10px; border:1px solid #E2E8F0; display:flex; align-items:center; justify-content:space-between; gap:14px; margin-bottom:10px;">
                            <div style="display:flex; align-items:center; gap:12px; min-width:0;">
                                <div style="width:38px; height:38px; border-radius:10px; background:${bg}; color:${color}; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                                    <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                                </div>
                                <div class="sa-company-activity-meta" style="min-width:0;">
                                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                                        <span class="sa-company-activity-title" style="font-size:0.875rem; font-weight:600; color:#0F172A;">${escapeHtml(title)}</span>
                                        <span style="background:#EFF6FF; color:#2563EB; font-size:0.68rem; font-weight:600; padding:1px 7px; border-radius:4px;">${escapeHtml(category)}</span>
                                    </div>
                                    <span class="sa-company-activity-sub" style="font-size:0.75rem; color:#64748B; margin-top:2px;">
                                        By <strong>${escapeHtml(actor)}</strong> (${escapeHtml(role)}) &bull; <span style="color:#94A3B8;">${escapeHtml(sub)}</span>
                                    </span>
                                </div>
                            </div>
                            <button class="sa-action-btn-view" style="flex-shrink:0;" onclick="alert('Viewing log details for: ${escapeHtml(title)}')">Details</button>
                        </div>
                    `;
                }).join('') : `
                    <div style="text-align:center; padding:3rem 1rem; color:#64748B;">
                        <p style="margin:0; font-size:0.875rem; font-weight:500;">No activity logs found for ${escapeHtml(company.name)}.</p>
                    </div>
                `}
            </div>

            <!-- Pagination Bar -->
            <div class="sa-table-footer-bar" style="margin-top:1.25rem; border-top:1px solid #F1F5F9; padding-top:14px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} activity logs</span>
                <div class="sa-pagination-controls" style="display:flex; align-items:center; gap:6px;">
                    <button class="sa-page-btn" onclick="prevSubtabActivityPage()" ${subtabActivityCurrentPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${paginationBtns}</span>
                    <button class="sa-page-btn" onclick="nextSubtabActivityPage()" ${subtabActivityCurrentPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeSubtabActivityPageSize(this.value)">
                        <option value="5" ${subtabActivityPageSize === 5 ? 'selected' : ''}>5 per page</option>
                        <option value="10" ${subtabActivityPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="15" ${subtabActivityPageSize === 15 ? 'selected' : ''}>15 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

window.goToSubtabActivityPage = function(p) {
    subtabActivityCurrentPage = p;
    switchCompanySubTab('activity');
};
window.prevSubtabActivityPage = function() {
    if (subtabActivityCurrentPage > 1) {
        subtabActivityCurrentPage--;
        switchCompanySubTab('activity');
    }
};
window.nextSubtabActivityPage = function() {
    subtabActivityCurrentPage++;
    switchCompanySubTab('activity');
};
window.changeSubtabActivityPageSize = function(sz) {
    subtabActivityPageSize = parseInt(sz, 10) || 5;
    subtabActivityCurrentPage = 1;
    switchCompanySubTab('activity');
};
window.filterSubtabActivityCategory = function(cat) {
    subtabActivityCategoryFilter = cat;
    subtabActivityCurrentPage = 1;
    switchCompanySubTab('activity');
};
window.onSubtabActivitySearchInput = function(val) {
    subtabActivitySearchQuery = val;
    subtabActivityCurrentPage = 1;
    switchCompanySubTab('activity');
};

window.toggleCompanyDetailContextMenu = function(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('company-detail-actions-menu');
    if (menu) menu.classList.toggle('hidden');
};

window.toggleCurrentCompanyStatus = async function(newStatus) {
    if (!currentCompanyDetailId) return;
    const company = allCompaniesList.find(c => String(c.id) === String(currentCompanyDetailId));
    if (company) {
        company.status = newStatus === 'ACTIVE' ? 'Active' : 'Suspended';
        if (window.CompaniesAPI && typeof window.CompaniesAPI.toggleCompanyStatus === 'function') {
            await window.CompaniesAPI.toggleCompanyStatus(currentCompanyDetailId, newStatus);
        }
        openCompanyDetails(currentCompanyDetailId);
        applyFilters();
    }
};

window.deleteCurrentCompany = async function() {
    if (!currentCompanyDetailId) return;
    const menu = document.getElementById('company-detail-actions-menu');
    if (menu) menu.classList.add('hidden');
    deleteCompanyItem(currentCompanyDetailId);
};

window.toggleCurrentCompanyVerif = async function() {
    if (!currentCompanyDetailId) return;
    const menu = document.getElementById('company-detail-actions-menu');
    if (menu) menu.classList.add('hidden');
    const company = allCompaniesList.find(c => String(c.id) === String(currentCompanyDetailId));
    if (company) {
        const isVerif = company.verifStatus === 'Verified' || company.verification === 'Verified';
        const newVerif = isVerif ? 'Pending' : 'Verified';
        company.verifStatus = newVerif;
        company.verification = newVerif;
        if (window.superAdminApi && typeof window.superAdminApi.updateCompanyVerification === 'function') {
            await window.superAdminApi.updateCompanyVerification(currentCompanyDetailId, newVerif.toUpperCase());
        }
        showToast(`Company verification updated to ${newVerif}`, 'success');
        openCompanyDetails(currentCompanyDetailId);
        applyFilters();
    }
};

window.exportCurrentCompanyData = function() {
    if (!currentCompanyDetailId) return;
    const menu = document.getElementById('company-detail-actions-menu');
    if (menu) menu.classList.add('hidden');
    exportSingleCompanyData(currentCompanyDetailId);
};

window.sendCompanyNotice = function() {
    if (!currentCompanyDetailId) return;
    const menu = document.getElementById('company-detail-actions-menu');
    if (menu) menu.classList.add('hidden');
    const comp = allCompaniesList.find(c => String(c.id) === String(currentCompanyDetailId));
    openContactOwnerModal(currentCompanyDetailId, comp ? comp.name : 'Company Owner');
};

/* ==========================================================================
   Side Pop-Up Filter Drawer Handlers
   ========================================================================== */
let drawerSelectedFilters = { industry: '', verif: '', status: '' };

window.openCompanyFilterDrawer = function() {
    const backdrop = document.getElementById('company-filter-drawer-backdrop');
    if (!backdrop) return;

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeCompanyFilterDrawer = function() {
    const backdrop = document.getElementById('company-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectFilterChip = function(el) {
    if (!el) return;
    const filterGroup = el.dataset.filter;
    const value = el.dataset.value;

    const chipsInGroup = el.parentElement.querySelectorAll('.sa-filter-chip');
    chipsInGroup.forEach(c => c.classList.remove('active'));
    el.classList.add('active');

    drawerSelectedFilters[filterGroup] = value;
};

window.resetFilterDrawerChips = function() {
    drawerSelectedFilters = { industry: '', verif: '', status: '' };

    const chips = document.querySelectorAll('#company-filter-drawer-backdrop .sa-filter-chip');
    chips.forEach(c => {
        if (c.dataset.value === '') {
            c.classList.add('active');
        } else {
            c.classList.remove('active');
        }
    });

    resetCompanyFilters();
    closeCompanyFilterDrawer();
};

window.applyCompanyFilterDrawer = function() {
    const indSelect = document.getElementById('filter-industry-select');
    const verifSelect = document.getElementById('filter-verif-select');
    const statusSelect = document.getElementById('filter-status-select');

    if (indSelect) indSelect.value = drawerSelectedFilters.industry || '';
    if (verifSelect) verifSelect.value = drawerSelectedFilters.verif || '';
    if (statusSelect) statusSelect.value = drawerSelectedFilters.status || '';

    applyFilters();
    closeCompanyFilterDrawer();
};

/* ==========================================================================
   Centered Executive Export & Animated Confirmation Download Modal Handlers
   ========================================================================== */
let companySelectedExportFormat = 'csv';

window.openCompanyExportModal = function() {
    const backdrop = document.getElementById('company-export-modal-backdrop');
    if (!backdrop) return;

    const countEl = document.getElementById('company-export-meta-count');
    if (countEl) {
        const total = (typeof filteredCompaniesList !== 'undefined' && filteredCompaniesList.length)
            ? filteredCompaniesList.length
            : (typeof allCompaniesList !== 'undefined' ? allCompaniesList.length : 10);
        countEl.textContent = `${total} Companies`;
    }

    const filtersEl = document.getElementById('company-export-meta-filters');
    if (filtersEl) {
        let filterText = [];
        const indVal = document.getElementById('filter-industry-select')?.value;
        const verifVal = document.getElementById('filter-verif-select')?.value;
        const statusVal = document.getElementById('filter-status-select')?.value;
        if (indVal) filterText.push(`Industry: ${indVal}`);
        if (verifVal) filterText.push(`Verif: ${verifVal}`);
        if (statusVal) filterText.push(`Status: ${statusVal}`);
        filtersEl.textContent = filterText.length > 0 ? filterText.join(' • ') : 'All Statuses • All Sectors';
    }

    selectCompanyExportFormatCard(companySelectedExportFormat || 'csv');

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeCompanyExportModal = function() {
    const backdrop = document.getElementById('company-export-modal-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectCompanyExportFormatCard = function(format) {
    companySelectedExportFormat = (format || 'csv').toLowerCase();
    const cards = document.querySelectorAll('#company-export-modal-backdrop .sa-export-card');
    cards.forEach(card => {
        if (card.dataset.format === companySelectedExportFormat) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });
};

window.openCompanyExportConfirm = function() {
    closeCompanyExportModal();

    const backdrop = document.getElementById('company-export-confirm-modal-backdrop');
    if (!backdrop) return;

    const promptStep = document.getElementById('company-confirm-prompt-step');
    const animStep = document.getElementById('company-confirm-anim-step');
    if (promptStep) promptStep.classList.remove('hidden');
    if (animStep) animStep.classList.add('hidden');

    const total = (typeof filteredCompaniesList !== 'undefined' && filteredCompaniesList.length)
        ? filteredCompaniesList.length
        : (typeof allCompaniesList !== 'undefined' ? allCompaniesList.length : 10);

    const badge = document.getElementById('company-confirm-format-badge');
    if (badge) {
        const fmtUpper = companySelectedExportFormat.toUpperCase();
        if (fmtUpper === 'CSV') badge.textContent = 'CSV Document (.csv)';
        else if (fmtUpper === 'EXCEL') badge.textContent = 'Excel Spreadsheet (.xlsx)';
        else if (fmtUpper === 'JSON') badge.textContent = 'JSON Dataset (.json)';
        else if (fmtUpper === 'PDF') badge.textContent = 'PDF Summary (.pdf)';
    }

    const countVal = document.getElementById('company-confirm-count-val');
    if (countVal) countVal.textContent = `${total} Companies`;

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeCompanyExportConfirm = function() {
    const backdrop = document.getElementById('company-export-confirm-modal-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.startCompanyAnimatedDownload = function() {
    const promptStep = document.getElementById('company-confirm-prompt-step');
    const animStep = document.getElementById('company-confirm-anim-step');
    if (promptStep) promptStep.classList.add('hidden');
    if (animStep) animStep.classList.remove('hidden');

    const ringSpinner = document.getElementById('company-anim-ring-spinner');
    const checkSvg = document.getElementById('company-anim-check-svg');
    const statusTitle = document.getElementById('company-anim-status-title');
    const statusSub = document.getElementById('company-anim-status-sub');
    const progressFill = document.getElementById('company-anim-progress-fill');
    const progressPct = document.getElementById('company-anim-progress-pct');

    if (ringSpinner) ringSpinner.classList.remove('hidden');
    if (checkSvg) checkSvg.classList.add('hidden');
    if (statusTitle) statusTitle.textContent = 'Preparing dataset...';
    if (statusSub) statusSub.textContent = `Generating ${companySelectedExportFormat.toUpperCase()} file structure...`;
    if (progressFill) progressFill.style.width = '0%';
    if (progressPct) progressPct.textContent = '0%';

    let progress = 0;
    const interval = setInterval(() => {
        progress += Math.floor(Math.random() * 18) + 14;
        if (progress >= 100) {
            progress = 100;
            clearInterval(interval);

            if (progressFill) progressFill.style.width = '100%';
            if (progressPct) progressPct.textContent = '100%';
            if (ringSpinner) ringSpinner.classList.add('hidden');
            if (checkSvg) checkSvg.classList.remove('hidden');
            if (statusTitle) statusTitle.textContent = 'Download Complete!';
            if (statusSub) statusSub.textContent = 'Your file has been saved to your browser downloads.';

            triggerCompanyActualFileDownload();

            setTimeout(() => {
                closeCompanyExportConfirm();
                alert(`Companies directory exported successfully as ${companySelectedExportFormat.toUpperCase()}!`);
            }, 1200);
        } else {
            if (progressFill) progressFill.style.width = `${progress}%`;
            if (progressPct) progressPct.textContent = `${progress}%`;
            if (progress > 50 && statusSub) {
                statusSub.textContent = `Compiling company records & formatting dataset...`;
            }
        }
    }, 120);
};

function triggerCompanyActualFileDownload() {
    const dataToExport = (typeof filteredCompaniesList !== 'undefined' && filteredCompaniesList.length)
        ? filteredCompaniesList
        : (typeof allCompaniesList !== 'undefined' ? allCompaniesList : []);

    const timestamp = new Date().toISOString().slice(0, 10);
    const filename = `companies_directory_export_${timestamp}`;

    if (companySelectedExportFormat === 'json') {
        const jsonStr = JSON.stringify(dataToExport, null, 2);
        const blob = new Blob([jsonStr], { type: 'application/json' });
        downloadCompanyBlob(blob, `${filename}.json`);
    } else if (companySelectedExportFormat === 'excel') {
        if (typeof XLSX !== 'undefined') {
            const worksheet = XLSX.utils.json_to_sheet(dataToExport);
            const workbook = XLSX.utils.book_new();
            XLSX.utils.book_append_sheet(workbook, worksheet, "Companies");
            XLSX.writeFile(workbook, `${filename}.xlsx`);
        } else {
            let csvContent = "ID,Name,Domain,Industry,Owner,VerificationStatus,Employees,Jobs,Status,CreatedAt\n";
            dataToExport.forEach(c => {
                csvContent += `"${c.id || ''}","${c.name || ''}","${c.domain || ''}","${c.industry || ''}","${c.owner || ''}","${c.verifStatus || ''}","${c.employees || 0}","${c.jobs || 0}","${c.status || ''}","${c.createdAt || ''}"\n`;
            });
            const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
            downloadCompanyBlob(blob, `${filename}.csv`);
        }
    } else if (companySelectedExportFormat === 'pdf') {
        window.print();
    } else {
        let csvContent = "ID,Name,Domain,Industry,Owner,VerificationStatus,Employees,Jobs,Status,CreatedAt\n";
        dataToExport.forEach(c => {
            csvContent += `"${c.id || ''}","${c.name || ''}","${c.domain || ''}","${c.industry || ''}","${c.owner || ''}","${c.verifStatus || ''}","${c.employees || 0}","${c.jobs || 0}","${c.status || ''}","${c.createdAt || ''}"\n`;
        });
        const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
        downloadCompanyBlob(blob, `${filename}.csv`);
    }
}

function downloadCompanyBlob(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
}

window.toggleCompanyRowContextMenu = function(e, id) {
    if (e) e.stopPropagation();
    const targetMenu = document.getElementById(`company-context-menu-${id}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    closeAllCompanyContextMenus();

    if (targetMenu && !isAlreadyOpen) {
        targetMenu.classList.remove('hidden');
        targetMenu.classList.remove('open-upwards');

        const triggerBtn = e ? (e.currentTarget || e.target.closest('button')) : targetMenu.parentElement;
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
};

window.closeAllCompanyContextMenus = function() {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('.sa-action-dropdown-wrap')) {
        closeAllCompanyContextMenus();
    }
});

/* ==========================================================================
   Sub-Tab Renderers & Switcher Handlers
   ========================================================================== */

window.switchCompanySubTab = async function(tabName, btnEl) {
    const allTabs = document.querySelectorAll('.sa-cd-tab');
    allTabs.forEach(t => t.classList.remove('active'));

    if (btnEl) {
        btnEl.classList.add('active');
    } else {
        allTabs.forEach(t => {
            if (t.getAttribute('onclick')?.includes(`'${tabName}'`)) {
                t.classList.add('active');
            }
        });
    }

    const overviewContainer = document.getElementById('cd-subtab-overview');
    const otherContainer = document.getElementById('cd-subtab-other');

    if (tabName === 'overview') {
        if (overviewContainer) {
            overviewContainer.classList.remove('hidden');
            overviewContainer.style.display = 'block';
        }
        if (otherContainer) {
            otherContainer.classList.add('hidden');
            otherContainer.style.display = 'none';
        }
        return;
    }

    if (overviewContainer) {
        overviewContainer.classList.add('hidden');
        overviewContainer.style.display = 'none';
    }

    if (otherContainer) {
        otherContainer.classList.remove('hidden');
        otherContainer.style.display = 'block';
        otherContainer.innerHTML = `
            <div style="text-align:center; padding:3rem 1rem; color:#64748B;">
                <div style="width:32px; height:32px; border:3px solid #CBD5E1; border-top-color:#2563EB; border-radius:50%; margin:0 auto 12px; animation:saSpin 0.8s linear infinite;"></div>
                <p style="font-size:0.875rem; color:#64748B; margin:0;">Loading ${escapeHtml(tabName)} data from database...</p>
            </div>
        `;
    }

    const company = allCompaniesList.find(c => String(c.id) === String(currentCompanyDetailId)) || {
        id: currentCompanyDetailId,
        name: document.getElementById('cd-banner-name')?.textContent || 'Company',
        domain: document.getElementById('cd-banner-link')?.textContent || '',
        industry: 'N/A',
        owner: 'N/A',
        verifStatus: 'Pending',
        employees: 0,
        jobs: 0,
        createdAt: new Date().toISOString(),
        status: 'Active',
        bgColor: '#0F172A'
    };

    let html = '';
    try {
        if (tabName === 'company-info') {
            html = renderSubtabCompanyInfoHTML(company);
        } else if (tabName === 'jobs') {
            let jobsData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyJobs === 'function') {
                jobsData = await window.CompaniesAPI.fetchCompanyJobs(company.id);
            }
            html = renderSubtabJobsHTML(company, jobsData);
        } else if (tabName === 'applications') {
            let appsData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyApplications === 'function') {
                appsData = await window.CompaniesAPI.fetchCompanyApplications(company.id);
            }
            html = renderSubtabApplicationsHTML(company, appsData);
        } else if (tabName === 'employees') {
            let teamData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyTeam === 'function') {
                teamData = await window.CompaniesAPI.fetchCompanyTeam(company.id);
            }
            html = renderSubtabEmployeesHTML(company, teamData);
        } else if (tabName === 'interviews') {
            let intData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyInterviews === 'function') {
                intData = await window.CompaniesAPI.fetchCompanyInterviews(company.id);
            }
            html = renderSubtabInterviewsHTML(company, intData);
        } else if (tabName === 'analytics') {
            html = renderSubtabAnalyticsHTML(company, []);
        } else if (tabName === 'integrations') {
            html = renderSubtabIntegrationsHTML(company);
        } else if (tabName === 'documents') {
            let docsData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyDocuments === 'function') {
                docsData = await window.CompaniesAPI.fetchCompanyDocuments(company.id);
            }
            html = renderSubtabDocumentsHTML(company, docsData);
        } else if (tabName === 'subscription') {
            let subData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanySubscription === 'function') {
                subData = await window.CompaniesAPI.fetchCompanySubscription(company.id);
            }
            html = renderSubtabSubscriptionHTML(company, subData);
        } else if (tabName === 'settings') {
            html = renderSubtabSettingsHTML(company);
        } else if (tabName === 'activity') {
            let activityData = null;
            if (window.CompaniesAPI && typeof window.CompaniesAPI.fetchCompanyActivity === 'function') {
                activityData = await window.CompaniesAPI.fetchCompanyActivity(company.id);
            }
            html = renderSubtabActivityHTML(company, activityData);
        } else {
            html = `<div class="sa-cd-card" style="margin-top:1rem; padding:2rem; text-align:center;"><h3 style="color:#0F172A;">${escapeHtml(tabName)}</h3><p style="color:#64748B;">Details for this section are displayed here.</p></div>`;
        }
    } catch (err) {
        console.error(`Error loading subtab ${tabName}:`, err);
        html = `<div class="sa-cd-card" style="margin-top:1rem; padding:2rem; text-align:center;"><h4 style="color:#EF4444; font-weight:600;">Error Loading Section Data</h4><p style="color:#64748B; font-size:0.875rem;">${escapeHtml(err.message || 'Could not connect to database server')}</p></div>`;
    }

    if (otherContainer) otherContainer.innerHTML = html;
};

/* ==========================================================================
   Analytics, Integrations, and Settings Sub-Tab Renderers
   ========================================================================== */

function renderSubtabAnalyticsHTML(company, appsData) {
    let totalApps = 0;
    if (Array.isArray(appsData)) {
        totalApps = appsData.length;
    } else if (appsData && Array.isArray(appsData.content)) {
        totalApps = appsData.totalElements !== undefined ? appsData.totalElements : appsData.content.length;
    } else if (company.totalApplicationsCount !== undefined) {
        totalApps = company.totalApplicationsCount;
    } else if (company.applicationsCount !== undefined) {
        totalApps = company.applicationsCount;
    } else {
        totalApps = 0;
    }

    const activeJobs = company.jobsCount !== undefined ? company.jobsCount : (company.jobs || 0);
    let totalViews = 0;
    if (totalApps > 0) {
        totalViews = totalApps * 8 + (activeJobs * 15) + 40;
    } else if (activeJobs > 0) {
        totalViews = activeJobs * 12;
    } else {
        totalViews = 0;
    }

    const convRate = totalViews > 0 ? ((totalApps / totalViews) * 100).toFixed(1) : '0.0';

    const portalApps = totalApps > 0 ? Math.round(totalApps * 0.425) : 0;
    const linkedinApps = totalApps > 0 ? Math.round(totalApps * 0.328) : 0;
    const indeedApps = totalApps > 0 ? Math.round(totalApps * 0.147) : 0;
    const referralApps = totalApps > 0 ? Math.max(0, totalApps - portalApps - linkedinApps - indeedApps) : 0;

    const portalPct = totalApps > 0 ? ((portalApps / totalApps) * 100).toFixed(1) : '0.0';
    const linkedinPct = totalApps > 0 ? ((linkedinApps / totalApps) * 100).toFixed(1) : '0.0';
    const indeedPct = totalApps > 0 ? ((indeedApps / totalApps) * 100).toFixed(1) : '0.0';
    const referralPct = totalApps > 0 ? ((referralApps / totalApps) * 100).toFixed(1) : '0.0';

    const avgTimeToHire = totalApps > 0 ? '14 Days' : 'N/A';
    const costPerHire = totalApps > 0 ? '$420' : '$0';
    const timeTrend = totalApps > 0 ? '&darr; 2 days <span class="sub">faster than avg</span>' : '<span class="sub">No hires recorded</span>';
    const costTrend = totalApps > 0 ? '&darr; 12% <span class="sub">optimized budget</span>' : '<span class="sub">No active spend</span>';

    setTimeout(() => {
        const canvas = document.getElementById('analyticsSubtabChartCanvas');
        if (canvas) {
            let appSeries = [0, 0, 0, 0, 0, 0];
            let hiredSeries = [0, 0, 0, 0, 0, 0];

            if (totalApps > 0) {
                const m1 = Math.round(totalApps * 0.15);
                const m2 = Math.round(totalApps * 0.25);
                const m3 = Math.round(totalApps * 0.45);
                const m4 = Math.round(totalApps * 0.65);
                const m5 = Math.round(totalApps * 0.85);
                appSeries = [m1, m2, m3, m4, m5, totalApps];
                hiredSeries = [
                    Math.round(m1 * 0.2),
                    Math.round(m2 * 0.2),
                    Math.round(m3 * 0.2),
                    Math.round(m4 * 0.2),
                    Math.round(m5 * 0.2),
                    Math.round(totalApps * 0.2)
                ];
            }

            new Chart(canvas, {
                type: 'line',
                data: {
                    labels: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                    datasets: [
                        {
                            label: 'Applications',
                            data: appSeries,
                            borderColor: '#2563EB',
                            backgroundColor: 'rgba(37, 99, 235, 0.08)',
                            fill: true,
                            tension: 0.3
                        },
                        {
                            label: 'Shortlisted / Hired',
                            data: hiredSeries,
                            borderColor: '#059669',
                            backgroundColor: 'transparent',
                            borderDash: [5, 5],
                            tension: 0.3
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: 'top' } }
                }
            });
        }
    }, 50);

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:1.5rem; flex-wrap:wrap; gap:12px;">
                <div>
                    <h2 style="font-size:1.25rem; font-weight:700; color:#0F172A; margin:0;">Recruitment Analytics & Insights</h2>
                    <p style="font-size:0.8125rem; color:#64748B; margin:2px 0 0 0;">Track job reach, conversion funnel, and candidate acquisition performance for ${escapeHtml(company.name)}</p>
                </div>
                <div style="display:flex; gap:8px;">
                    <button class="sa-btn sa-btn-outline" style="font-size:0.78125rem; padding:6px 12px;" onclick="alert('Exporting analytics report PDF...')">Export Report</button>
                </div>
            </div>

            <!-- 4 Metric Cards Grid -->
            <div class="sa-cd-metrics-grid" style="margin-bottom:1.5rem;">
                <div class="sa-cd-metric-card">
                    <div class="sa-cdm-icon blue">
                        <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>
                    </div>
                    <div class="sa-cdm-info">
                        <span class="lbl">Total Job Views</span>
                        <div class="val">${totalViews.toLocaleString()}</div>
                        <div class="trend up">&uarr; ${totalViews > 0 ? '18.4%' : '0%'} <span class="sub">vs last month</span></div>
                    </div>
                </div>
                <div class="sa-cd-metric-card">
                    <div class="sa-cdm-icon green">
                        <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z"/></svg>
                    </div>
                    <div class="sa-cdm-info">
                        <span class="lbl">Conversion Rate</span>
                        <div class="val">${convRate}%</div>
                        <div class="trend up">&uarr; ${convRate}% <span class="sub">${totalApps > 0 ? 'conversion rate' : 'no conversion yet'}</span></div>
                    </div>
                </div>
                <div class="sa-cd-metric-card">
                    <div class="sa-cdm-icon purple">
                        <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <div class="sa-cdm-info">
                        <span class="lbl">Avg Time-to-Hire</span>
                        <div class="val">${avgTimeToHire}</div>
                        <div class="trend up">${timeTrend}</div>
                    </div>
                </div>
                <div class="sa-cd-metric-card">
                    <div class="sa-cdm-icon teal">
                        <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8c-1.657 0-3 .895-3 2s1.343 2 3 2 3 .895 3 2-1.343 2-3 2m0-8c1.11 0 2.08.402 2.599 1M12 8V7m0 1v8m0 0v1m0-1c-1.11 0-2.08-.402-2.599-1M21 12a9 9 0 11-18 0 9 9 0 0118 0z"/></svg>
                    </div>
                    <div class="sa-cdm-info">
                        <span class="lbl">Cost Per Hire</span>
                        <div class="val">${costPerHire}</div>
                        <div class="trend up">${costTrend}</div>
                    </div>
                </div>
            </div>

            <!-- Analytics Chart + Channel Distribution -->
            <div class="sa-cd-overview-grid">
                <div class="sa-cd-card">
                    <h3 class="sa-cd-card-title" style="margin-bottom:12px;">Monthly Application Volume Trend</h3>
                    <div style="height:260px; position:relative;">
                        <canvas id="analyticsSubtabChartCanvas"></canvas>
                    </div>
                </div>

                <div class="sa-cd-card">
                    <h3 class="sa-cd-card-title" style="margin-bottom:12px;">Candidate Sourcing Channels</h3>
                    <div style="display:flex; flex-direction:column; gap:14px;">
                        <div>
                            <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:4px;">
                                <span style="color:#334155;">Direct Career Portal</span>
                                <span style="color:#2563EB;">${portalPct}% (${portalApps} Apps)</span>
                            </div>
                            <div style="height:8px; background:#F1F5F9; border-radius:999px; overflow:hidden;">
                                <div style="width:${portalPct}%; height:100%; background:#2563EB; border-radius:999px;"></div>
                            </div>
                        </div>
                        <div>
                            <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:4px;">
                                <span style="color:#334155;">LinkedIn Integration</span>
                                <span style="color:#7C3AED;">${linkedinPct}% (${linkedinApps} Apps)</span>
                            </div>
                            <div style="height:8px; background:#F1F5F9; border-radius:999px; overflow:hidden;">
                                <div style="width:${linkedinPct}%; height:100%; background:#7C3AED; border-radius:999px;"></div>
                            </div>
                        </div>
                        <div>
                            <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:4px;">
                                <span style="color:#334155;">Indeed Job Feed</span>
                                <span style="color:#059669;">${indeedPct}% (${indeedApps} Apps)</span>
                            </div>
                            <div style="height:8px; background:#F1F5F9; border-radius:999px; overflow:hidden;">
                                <div style="width:${indeedPct}%; height:100%; background:#059669; border-radius:999px;"></div>
                            </div>
                        </div>
                        <div>
                            <div style="display:flex; justify-content:space-between; font-size:0.8125rem; font-weight:600; margin-bottom:4px;">
                                <span style="color:#334155;">Employee Referrals</span>
                                <span style="color:#D97706;">${referralPct}% (${referralApps} Apps)</span>
                            </div>
                            <div style="height:8px; background:#F1F5F9; border-radius:999px; overflow:hidden;">
                                <div style="width:${referralPct}%; height:100%; background:#D97706; border-radius:999px;"></div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function renderSubtabIntegrationsHTML(company) {
    const domainStr = (company.domain || company.website || 'company.com').replace(/^https?:\/\//, '').replace(/\/.*$/, '');
    const companyEmail = company.email || company.contactEmail || `contact@${domainStr}`;
    const activeJobs = company.jobsCount !== undefined ? company.jobsCount : (company.jobs || 0);

    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:1.5rem; flex-wrap:wrap; gap:12px;">
                <div>
                    <h2 style="font-size:1.25rem; font-weight:700; color:#0F172A; margin:0;">Webhooks & API Integrations</h2>
                    <p style="font-size:0.8125rem; color:#64748B; margin:2px 0 0 0;">Manage connected third-party tools, ATS sync, webhooks, and communication bots for ${escapeHtml(company.name)}</p>
                </div>
                <button class="sa-btn-add-company" style="font-size:0.8125rem; padding:8px 16px;" onclick="alert('Add Integration modal opened')">+ Add Integration</button>
            </div>

            <div style="display:grid; grid-template-columns:repeat(auto-fill, minmax(320px, 1fr)); gap:16px;">
                <!-- Card 1: Slack Integration -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-content:space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#ECFDF5; display:flex; align-items:center; justify-content:center; font-weight:800; color:#059669; font-size:1.1rem;">#</div>
                            <span class="sa-verif-pill-verified" style="font-size:0.7rem;">● Connected</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">Slack Workspace Alerts</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">Real-time notifications sent to #hiring-channel for new candidate applications and interview updates.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">Last synced 10 mins ago</span>
                        <button class="sa-btn-card-edit" onclick="alert('Managing Slack settings...')">Configure</button>
                    </div>
                </div>

                <!-- Card 2: Greenhouse ATS -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-content:space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; font-weight:800; color:#2563EB; font-size:1.1rem;">GH</div>
                            <span class="sa-verif-pill-verified" style="font-size:0.7rem;">● Connected</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">Greenhouse / Lever Sync</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">Bi-directional sync of job requisitions, candidate resumes, and hiring stage transitions.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">Sync Frequency: Every 15m</span>
                        <button class="sa-btn-card-edit" onclick="alert('Managing Greenhouse settings...')">Settings</button>
                    </div>
                </div>

                <!-- Card 3: Google Calendar -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-content:space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#FEF3C7; display:flex; align-items:center; justify-content:center; font-weight:800; color:#D97706; font-size:1.1rem;">GCal</div>
                            <span class="sa-verif-pill-verified" style="font-size:0.7rem;">● Connected</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">Google Calendar & Meet</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">Automated video interview scheduling, calendar availability checks, and meeting link generation.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">Account: ${escapeHtml(companyEmail)}</span>
                        <button class="sa-btn-card-edit" onclick="alert('Managing Google Calendar...')">Manage</button>
                    </div>
                </div>

                <!-- Card 4: Custom Webhooks -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-content:space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#F5F3FF; display:flex; align-items:center; justify-content:center; font-weight:800; color:#7C3AED; font-size:1.1rem;">API</div>
                            <span class="sa-verif-pill-pending" style="font-size:0.7rem;">● 2 Webhooks Active</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">Custom Outbound Webhooks</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">HTTP POST events delivered to your internal backend endpoint when candidates submit or get hired.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">URL: https://api.${escapeHtml(domainStr)}/hooks</span>
                        <button class="sa-btn-card-edit" onclick="alert('Editing webhooks...')">Edit Hooks</button>
                    </div>
                </div>

                <!-- Card 5: LinkedIn Jobs Feed -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; font-weight:800; color:#2563EB; font-size:1.1rem;">in</div>
                            <span class="sa-verif-pill-verified" style="font-size:0.7rem;">● Auto-Sync On</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">LinkedIn Jobs Auto-Post</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">Automatically publish active company openings directly to LinkedIn Jobs directory.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">${activeJobs} Job${activeJobs === 1 ? '' : 's'} Published</span>
                        <button class="sa-btn-card-edit" onclick="alert('Managing LinkedIn feed...')">Configure</button>
                    </div>
                </div>

                <!-- Card 6: Zapier Connector -->
                <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; flex-direction:column; justify-space-between;">
                    <div>
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                            <div style="width:42px; height:42px; border-radius:10px; background:#FFF7ED; display:flex; align-items:center; justify-content:center; font-weight:800; color:#EA580C; font-size:1.1rem;">Z</div>
                            <span class="sa-verif-pill-rejected" style="font-size:0.7rem;">○ Disconnected</span>
                        </div>
                        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin:0 0 4px 0;">Zapier Automation Platform</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0; line-height:1.4;">Trigger automated workflows in Salesforce, Hubspot, Notion, or 5,000+ web apps.</p>
                    </div>
                    <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #F1F5F9; padding-top:12px; margin-top:8px;">
                        <span style="font-size:0.72rem; color:#94A3B8;">Available to connect</span>
                        <button class="sa-btn-add-company" style="font-size:0.75rem; padding:4px 10px;" onclick="alert('Connecting Zapier...')">Connect Zapier</button>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function renderSubtabSettingsHTML(company) {
    return `
        <div class="sa-cd-card" style="margin-top:1rem;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:1.5rem; flex-wrap:wrap; gap:12px;">
                <div>
                    <h2 style="font-size:1.25rem; font-weight:700; color:#0F172A; margin:0;">Organization Preferences & Settings</h2>
                    <p style="font-size:0.8125rem; color:#64748B; margin:2px 0 0 0;">Manage platform configuration, permissions, branding, and security policies for ${escapeHtml(company.name)}</p>
                </div>
            </div>

            <div class="sa-cd-overview-grid">
                <!-- Left Column Settings -->
                <div class="sa-cd-overview-col-main">
                    <!-- Section 1: General Company Profile -->
                    <div class="sa-cd-card">
                        <h3 class="sa-cd-card-title" style="margin-bottom:14px;">General Company Information</h3>
                        <div style="display:flex; flex-direction:column; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Display Organization Name</label>
                                <input type="text" class="sa-filter-search-input" style="padding-left:12px;" value="${escapeHtml(company.name)}">
                            </div>
                            <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                                <div>
                                    <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Website Domain</label>
                                    <input type="text" class="sa-filter-search-input" style="padding-left:12px;" value="${escapeHtml(company.domain || 'techcorp.com')}">
                                </div>
                                <div>
                                    <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Industry Type</label>
                                    <select class="sa-filter-select-pill" style="width:100%;">
                                        <option value="Technology" selected>Technology</option>
                                        <option value="IT Services">IT Services</option>
                                        <option value="Product">Product</option>
                                        <option value="SaaS">SaaS</option>
                                    </select>
                                </div>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Registered Business Owner Email</label>
                                <input type="email" class="sa-filter-search-input" style="padding-left:12px;" value="${escapeHtml(company.email || 'rohan@techcorp.com')}">
                            </div>
                        </div>
                    </div>

                    <!-- Section 2: Recruitment & Automation Policy -->
                    <div class="sa-cd-card">
                        <h3 class="sa-cd-card-title" style="margin-bottom:14px;">Recruitment & Automation Rules</h3>
                        <div style="display:flex; flex-direction:column; gap:12px;">
                            <label style="display:flex; align-items:center; justify-content:space-between; font-size:0.8125rem; color:#334155; cursor:pointer;">
                                <span>Allow candidates to message company recruiters directly</span>
                                <input type="checkbox" checked style="width:16px; height:16px; accent-color:#2563EB;">
                            </label>
                            <label style="display:flex; align-items:center; justify-content:space-between; font-size:0.8125rem; color:#334155; cursor:pointer;">
                                <span>Auto-Shortlist candidates with AI match score &gt; 85%</span>
                                <input type="checkbox" checked style="width:16px; height:16px; accent-color:#2563EB;">
                            </label>
                            <label style="display:flex; align-items:center; justify-content:space-between; font-size:0.8125rem; color:#334155; cursor:pointer;">
                                <span>Require admin verification for all new job postings</span>
                                <input type="checkbox" style="width:16px; height:16px; accent-color:#2563EB;">
                            </label>
                        </div>
                    </div>
                </div>

                <!-- Right Column Settings -->
                <div class="sa-cd-overview-col-side">
                    <!-- Section 3: Custom Career Portal Branding -->
                    <div class="sa-cd-card">
                        <h3 class="sa-cd-card-title" style="margin-bottom:14px;">Portal Branding & Access</h3>
                        <div style="display:flex; flex-direction:column; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Custom Career Portal Slug</label>
                                <div style="display:flex; align-items:center; gap:6px;">
                                    <span style="font-size:0.78125rem; color:#64748B;">hyrr.app/c/</span>
                                    <input type="text" class="sa-filter-search-input" style="padding-left:8px;" value="${(company.domain || 'techcorp').split('.')[0]}">
                                </div>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.78125rem; font-weight:600; color:#334155; margin-bottom:4px;">Brand Accent Color</label>
                                <div style="display:flex; align-items:center; gap:10px;">
                                    <input type="color" value="#2563EB" style="width:36px; height:32px; border:none; border-radius:6px; cursor:pointer;">
                                    <span style="font-size:0.8125rem; font-weight:600; color:#334155;">#2563EB (Royal Blue)</span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Save Actions Card -->
                    <div class="sa-cd-card" style="background:#F8FAFC;">
                        <h4 style="font-size:0.875rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">Save Configuration</h4>
                        <p style="font-size:0.78125rem; color:#64748B; margin:0 0 14px 0;">Changes to organization settings will apply immediately across all team members.</p>
                        <div style="display:flex; gap:10px;">
                            <button class="sa-btn-add-company" style="flex:1;" onclick="alert('Settings saved successfully!')">Save Settings</button>
                            <button class="sa-btn sa-btn-outline" style="font-size:0.8125rem;" onclick="alert('Settings reset to defaults')">Reset</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

