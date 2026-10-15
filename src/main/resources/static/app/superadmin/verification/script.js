/**
 * HYRR Super Admin - Verification Center Script
 * Feature: static/app/superadmin/verification/script.js
 */
let verifRawList = [];
let activeVerifTab = 'ALL';
let activeSearchQuery = '';
let statusDonutChartInstance = null;
let isSelectionModeActive = false;
let activeSlaFilter = 'ALL';
let activeEscalateCaseId = null;
let adminPermissions = null;

document.addEventListener('DOMContentLoaded', async () => {
    initLiveClock();
    initDonutChart();
    if (window.VerificationAPI && window.VerificationAPI.fetchEffectivePermissions) {
        adminPermissions = await window.VerificationAPI.fetchEffectivePermissions().catch(() => null);
    }
    await loadQueue();

    // Close any open popover menu when clicking outside
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.sa-action-dropdown-wrapper')) {
            closeAllPopoverMenus();
        }
    });
});

function initLiveClock() {
    const el = document.getElementById('verif-live-time');
    if (!el) return;
    const update = () => {
        const now = new Date();
        const options = { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true };
        el.textContent = `${now.toLocaleDateString('en-US', options)} (IST)`;
    };
    update();
    setInterval(update, 30000);
}

function initDonutChart() {
    const canvas = document.getElementById('verifStatusChart');
    if (!canvas) return;

    if (statusDonutChartInstance) {
        statusDonutChartInstance.destroy();
    }

    canvas.width = 130;
    canvas.height = 130;

    statusDonutChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['Pending Review', 'Under Review', 'Approved', 'Rejected', 'Changes Requested'],
            datasets: [{
                data: [28, 12, 52, 6, 8],
                backgroundColor: ['#F59E0B', '#3B82F6', '#10B981', '#EF4444', '#F97316'],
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
                    titleFont: { size: 12, weight: '600' },
                    bodyFont: { size: 11 },
                    cornerRadius: 6,
                    padding: 8
                }
            }
        }
    });
}

async function loadQueue() {
    const tbody = document.getElementById('verif-table-body');
    if (!tbody) return;

    try {
        let apiData = null;
        if (window.VerificationAPI && typeof window.VerificationAPI.fetchVerifications === 'function') {
            apiData = await window.VerificationAPI.fetchVerifications();
        } else if (window.superAdminApi && typeof window.superAdminApi.getVerificationRequests === 'function') {
            const res = await window.superAdminApi.getVerificationRequests(0, 50);
            apiData = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiData?.content) && apiData.content.length > 0) {
            verifRawList = apiData.content.map(mapApiVerificationToItem);
        } else if (Array.isArray(apiData) && apiData.length > 0) {
            verifRawList = apiData.map(mapApiVerificationToItem);
        } else {
            verifRawList = getSampleVerifQueue();
        }
    } catch (err) {
        console.warn('API fetch verifications notice:', err);
        verifRawList = getSampleVerifQueue();
    }

    await loadSlaSummary();
    await loadDuplicateSummary();
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

function updateVerifMetricsAndCharts() {
    const totalCount = verifRawList.length;
    const pendingCount = verifRawList.filter(i => {
        const st = (i.status || '').toUpperCase();
        return st === 'PENDING' || st === 'PENDING_REVIEW';
    }).length;
    const underReviewCount = verifRawList.filter(i => (i.status || '').toUpperCase() === 'UNDER_REVIEW').length;
    const changesCount = verifRawList.filter(i => (i.status || '').toUpperCase() === 'CHANGES_REQUESTED').length;
    const approvedCount = verifRawList.filter(i => {
        const st = (i.status || '').toUpperCase();
        return st === 'APPROVED' || st === 'VERIFIED';
    }).length;
    const rejectedCount = verifRawList.filter(i => (i.status || '').toUpperCase() === 'REJECTED').length;

    // 1. Top KPI Metric Cards
    const kpiTotal = document.getElementById('kpi-total-val');
    const kpiPending = document.getElementById('kpi-pending-val');
    const kpiApproved = document.getElementById('kpi-approved-val');
    const kpiRejected = document.getElementById('kpi-rejected-val');

    if (kpiTotal) kpiTotal.textContent = totalCount;
    if (kpiPending) kpiPending.textContent = pendingCount;
    if (kpiApproved) kpiApproved.textContent = approvedCount;
    if (kpiRejected) kpiRejected.textContent = rejectedCount;

    // 2. Tab Strip Badges
    const tabAll = document.querySelector('.sa-tab-item[data-tab="ALL"]');
    const tabPending = document.querySelector('.sa-tab-item[data-tab="PENDING"]');
    const tabUnderReview = document.querySelector('.sa-tab-item[data-tab="UNDER_REVIEW"]');
    const tabChanges = document.querySelector('.sa-tab-item[data-tab="CHANGES_REQUESTED"]');
    const tabApproved = document.querySelector('.sa-tab-item[data-tab="APPROVED"]');
    const tabRejected = document.querySelector('.sa-tab-item[data-tab="REJECTED"]');

    if (tabAll) tabAll.textContent = `All Requests (${totalCount})`;
    if (tabPending) tabPending.textContent = `Pending (${pendingCount})`;
    if (tabUnderReview) tabUnderReview.textContent = `Under Review (${underReviewCount})`;
    if (tabChanges) tabChanges.textContent = `Changes Requested (${changesCount})`;
    if (tabApproved) tabApproved.textContent = `Approved (${approvedCount})`;
    if (tabRejected) tabRejected.textContent = `Rejected (${rejectedCount})`;

    // 3. Donut Chart Center Value & Datasets
    const donutCenter = document.getElementById('donut-center-total');
    if (donutCenter) donutCenter.textContent = totalCount;

    if (statusDonutChartInstance) {
        statusDonutChartInstance.data.datasets[0].data = [
            pendingCount,
            underReviewCount,
            approvedCount,
            rejectedCount,
            changesCount
        ];
        statusDonutChartInstance.update();
    }

    // 4. Donut Legend List Percentage Calculations
    const calcPct = (cnt) => totalCount > 0 ? ((cnt / totalCount) * 100).toFixed(1) : '0.0';

    const legendList = document.querySelector('.sa-legend-list');
    if (legendList) {
        legendList.innerHTML = `
            <div class="sa-legend-item">
                <div class="sa-legend-left">
                    <div class="sa-legend-dot" style="background:#F59E0B;"></div>
                    <span>Pending Review</span>
                </div>
                <div>
                    <span class="sa-legend-val">${pendingCount}</span>
                    <span class="sa-legend-pct">(${calcPct(pendingCount)}%)</span>
                </div>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-left">
                    <div class="sa-legend-dot" style="background:#3B82F6;"></div>
                    <span>Under Review</span>
                </div>
                <div>
                    <span class="sa-legend-val">${underReviewCount}</span>
                    <span class="sa-legend-pct">(${calcPct(underReviewCount)}%)</span>
                </div>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-left">
                    <div class="sa-legend-dot" style="background:#10B981;"></div>
                    <span>Approved</span>
                </div>
                <div>
                    <span class="sa-legend-val">${approvedCount}</span>
                    <span class="sa-legend-pct">(${calcPct(approvedCount)}%)</span>
                </div>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-left">
                    <div class="sa-legend-dot" style="background:#EF4444;"></div>
                    <span>Rejected</span>
                </div>
                <div>
                    <span class="sa-legend-val">${rejectedCount}</span>
                    <span class="sa-legend-pct">(${calcPct(rejectedCount)}%)</span>
                </div>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-left">
                    <div class="sa-legend-dot" style="background:#F97316;"></div>
                    <span>Changes Requested</span>
                </div>
                <div>
                    <span class="sa-legend-val">${changesCount}</span>
                    <span class="sa-legend-pct">(${calcPct(changesCount)}%)</span>
                </div>
            </div>
        `;
    }

    // 5. Recent Activity List Widget
    const activityList = document.querySelector('.sa-activity-list');
    if (activityList) {
        const recentItems = verifRawList.slice(0, 5);
        activityList.innerHTML = recentItems.map(item => {
            const st = (item.status || 'PENDING').toUpperCase();
            let icon = '🏢';
            let bg = '#EFF6FF';
            let color = '#2563EB';
            let text = 'Submitted verification request';

            if (st === 'APPROVED' || st === 'VERIFIED') {
                icon = '✓'; bg = '#ECFDF5'; color = '#059669'; text = 'Verification approved';
            } else if (st === 'REJECTED') {
                icon = '🚫'; bg = '#FEF2F2'; color = '#DC2626'; text = 'Verification rejected';
            } else if (st === 'UNDER_REVIEW') {
                icon = '⏱'; bg = '#FFF7ED'; color = '#EA580C'; text = 'Moved to under review';
            } else if (st === 'CHANGES_REQUESTED') {
                icon = '⚠️'; bg = '#FEF3C7'; color = '#B45309'; text = 'Requested changes';
            }

            return `
                <div class="sa-activity-item">
                    <div class="sa-activity-icon" style="background:${bg}; color:${color};">${icon}</div>
                    <div>
                        <div class="sa-activity-title">${escapeHtml(item.companyName)}</div>
                        <div class="sa-activity-sub">${text} • ${escapeHtml(item.submittedOn || '22/09/2026 10:24 AM')}</div>
                    </div>
                </div>
            `;
        }).join('');
    }
}

function getSampleVerifQueue() {
    return [
        { id: 'HIRR-VER-107', companyName: 'google', domain: 'google.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'NORMAL', submittedOn: '13 Sept 2026, 01:54', documents: 'GSTIN, Certificate of Inc.', reviewer: 'Unassigned (Auto-triaged)', color: '#DC2626' },
        { id: 'HIRR-VER-106', companyName: 'TechCorp Solutions...', domain: 'techcorp.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'HIGH', submittedOn: '12 Sept 2026, 21:04', documents: 'Tax ID, Articles of Assoc.', reviewer: 'Assigned: System Admin', color: '#059669' },
        { id: 'HIRR-VER-105', companyName: 'TechCorp Solutions...', domain: 'techcorp.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'HIGH', submittedOn: '12 Sept 2026, 21:03', documents: 'Certificate of Inc.', reviewer: 'Unassigned', color: '#059669' },
        { id: 'HIRR-VER-104', companyName: 'TechCorp Solutions...', domain: 'techcorp.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'HIGH', submittedOn: '12 Sept 2026, 21:02', documents: 'PAN Card, Address Proof', reviewer: 'Unassigned', color: '#059669' },
        { id: 'HIRR-VER-103', companyName: 'TechCorp Solutions...', domain: 'techcorp.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'HIGH', submittedOn: '12 Sept 2026, 20:42', documents: 'Board Resolution, Tax Form', reviewer: 'Unassigned', color: '#059669' },
        { id: 'HIRR-VER-102', companyName: 'TechCorp Solutions...', domain: 'techcorp.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'NORMAL', submittedOn: '12 Sept 2026, 20:37', documents: 'Utility Bill, ID Proof', reviewer: 'Unassigned', color: '#059669' },
        { id: 'HIRR-VER-101', companyName: 'Google', domain: 'google.com', industry: 'Technology', status: 'UNDER_REVIEW', priority: 'HIGH', submittedOn: '09 Sept 2026, 22:41', documents: 'EIN verification, Cert.', reviewer: 'Unassigned', color: '#DC2626' }
    ];
}

let verifViewMode = 'grid';

window.setVerifViewMode = function(mode) {
    verifViewMode = mode;
    const gridBtn = document.getElementById('verif-btn-grid-view');
    const listBtn = document.getElementById('verif-btn-list-view');
    const gridContainer = document.getElementById('verif-grid-container');
    const tableContainer = document.getElementById('verif-table-container');

    if (mode === 'grid') {
        if (gridBtn) { gridBtn.classList.add('active'); gridBtn.style.background = '#F1F5F9'; gridBtn.style.color = '#0F172A'; }
        if (listBtn) { listBtn.classList.remove('active'); listBtn.style.background = 'transparent'; listBtn.style.color = '#64748B'; }
        if (gridContainer) gridContainer.style.display = 'grid';
        if (tableContainer) tableContainer.style.display = 'none';
    } else {
        if (listBtn) { listBtn.classList.add('active'); listBtn.style.background = '#F1F5F9'; listBtn.style.color = '#0F172A'; }
        if (gridBtn) { gridBtn.classList.remove('active'); gridBtn.style.background = 'transparent'; gridBtn.style.color = '#64748B'; }
        if (gridContainer) gridContainer.style.display = 'none';
        if (tableContainer) tableContainer.style.display = 'block';
    }
    renderVerifTable();
};

function renderVerifGrid(list) {
    const gridContainer = document.getElementById('verif-grid-container');
    if (!gridContainer) return;

    if (!list || list.length === 0) {
        gridContainer.innerHTML = `<div style="grid-column: 1 / -1; text-align:center; padding:3rem; color:#64748B; background:#FFF; border-radius:12px; border:1px solid #E2E8F0;">No verification requests match your filter.</div>`;
        return;
    }

    gridContainer.innerHTML = list.map(item => {
        const initial = (item.companyName || 'C').charAt(0).toUpperCase();
        const avatarBg = item.color || '#2563EB';
        const isHigh = (item.priority || 'NORMAL').toUpperCase() === 'HIGH';

        let stClass = 'under-review';
        let stLabel = 'Under Review';
        const st = (item.status || 'PENDING').toUpperCase();
        if (st === 'APPROVED' || st === 'VERIFIED') { stClass = 'approved'; stLabel = 'Approved'; }
        else if (st === 'REJECTED') { stClass = 'rejected'; stLabel = 'Rejected'; }
        else if (st === 'PENDING' || st === 'PENDING_REVIEW') { stClass = 'pending'; stLabel = 'Pending Review'; }
        else if (st === 'CHANGES_REQUESTED') { stClass = 'changes'; stLabel = 'Changes Requested'; }

        return `
            <div class="sa-verif-card">
                <div>
                    <div class="sa-vc-header">
                        <div class="sa-vc-avatar" style="background: ${avatarBg}">${initial}</div>
                        <div class="sa-vc-company-info">
                            <h3 class="sa-vc-company-name">${escapeHtml(item.companyName)}</h3>
                            <a href="https://${escapeHtml(item.domain)}" target="_blank" onclick="event.stopPropagation()" class="sa-vc-domain">
                                ${escapeHtml(item.domain)}
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                            </a>
                        </div>
                        <div class="sa-vc-header-right">
                            <span class="sa-vc-case-badge">${item.id}</span>
                            <button class="sa-vc-menu-btn" onclick="toggleVerifCardMenu(event, '${item.id}')" title="Actions">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                            </button>
                        </div>
                    </div>

                    <div class="sa-vc-badges-row">
                        <span class="sa-vc-pill status-${stClass}">● ${stLabel}</span>
                        <span class="sa-vc-pill industry">${escapeHtml(item.industry || 'Technology')}</span>
                        <span class="sa-vc-pill priority-${isHigh ? 'high' : 'normal'}">Priority: ${isHigh ? 'High' : 'Normal'}</span>
                        ${renderSlaBadgeHtml(item)}
                    </div>

                    <div class="sa-vc-meta-box">
                        <div class="sa-vc-meta-row">
                            <span class="lbl">Submitted:</span>
                            <span class="val bold">${escapeHtml(item.submittedOn || '13 Sept 2026, 01:54')}</span>
                        </div>
                        <div class="sa-vc-meta-row">
                            <span class="lbl">Documents:</span>
                            <span class="val">${escapeHtml(item.documents || 'GSTIN, Certificate of Inc.')}</span>
                        </div>
                        <div class="sa-vc-meta-row">
                            <span class="lbl">Reviewer:</span>
                            <span class="val italic">${escapeHtml(item.reviewer || 'Unassigned (Auto-triaged)')}</span>
                        </div>
                    </div>
                </div>

                <div class="sa-vc-footer-actions">
                    <button class="sa-vc-btn outline" onclick="viewVerificationDetails('${item.id}')">View Details</button>
                    <button class="sa-vc-btn primary" onclick="viewVerificationDetails('${item.id}')">Review</button>
                </div>
            </div>
        `;
    }).join('');
}

/* Checkbox Mode Toggle Handler */
function toggleSelectionMode(forceState) {
    if (typeof forceState === 'boolean') {
        isSelectionModeActive = forceState;
    } else {
        isSelectionModeActive = !isSelectionModeActive;
    }

    const btn = document.getElementById('btn-toggle-select-mode');
    if (isSelectionModeActive) {
        document.body.classList.add('selection-mode-active');
        if (btn) {
            btn.classList.add('active');
            btn.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg> Exit Selection`;
        }
    } else {
        document.body.classList.remove('selection-mode-active');
        if (btn) {
            btn.classList.remove('active');
            btn.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg> Select Items`;
        }
        // Uncheck all when exiting selection mode
        const master = document.getElementById('select-all-cases');
        if (master) master.checked = false;
        document.querySelectorAll('.verif-case-checkbox').forEach(cb => cb.checked = false);
    }

    updateSelectedCount();
}

function updateSelectedCount() {
    const selected = document.querySelectorAll('.verif-case-checkbox:checked');
    const countEl = document.getElementById('bulk-selected-count');
    if (countEl) {
        countEl.textContent = `${selected.length} item${selected.length === 1 ? '' : 's'} selected`;
    }

    const master = document.getElementById('select-all-cases');
    const allRowCbs = document.querySelectorAll('.verif-case-checkbox');
    if (master && allRowCbs.length > 0) {
        master.checked = selected.length === allRowCbs.length;
    }
}

function toggleSelectAllVerifCases(masterCheckbox) {
    document.querySelectorAll('.verif-case-checkbox').forEach(cb => {
        cb.checked = masterCheckbox.checked;
    });
    updateSelectedCount();
}

function switchVerifTab(tabKey) {
    activeVerifTab = tabKey;

    document.querySelectorAll('.sa-tab-item').forEach(el => {
        if (el.dataset.tab === tabKey) {
            el.classList.add('active');
        } else {
            el.classList.remove('active');
        }
    });

    if (tabKey === 'DUPLICATES') {
        renderDuplicateInvestigationsTable();
    } else {
        renderVerifTable();
    }
}

function handleVerifSearch(val) {
    activeSearchQuery = (val || '').toLowerCase().trim();
    renderVerifTable();
}

function openFilterDrawer() {
    const backdrop = document.getElementById('filter-drawer-backdrop');
    const panel = document.getElementById('filter-drawer-panel');
    if (backdrop) backdrop.classList.add('open');
    if (panel) panel.classList.add('open');
}

function closeFilterDrawer() {
    const backdrop = document.getElementById('filter-drawer-backdrop');
    const panel = document.getElementById('filter-drawer-panel');
    if (backdrop) backdrop.classList.remove('open');
    if (panel) panel.classList.remove('open');
}

function applyDrawerFilters() {
    closeFilterDrawer();
    renderVerifTable();
}

function resetDrawerFilters() {
    const ind = document.getElementById('drawer-filter-industry');
    const stat = document.getElementById('drawer-filter-status');
    const prio = document.getElementById('drawer-filter-priority');
    const time = document.getElementById('drawer-filter-time');
    if (ind) ind.value = 'ALL';
    if (stat) stat.value = 'ALL';
    if (prio) prio.value = 'ALL';
    if (time) time.value = 'ALL';
    closeFilterDrawer();
    renderVerifTable();
}

let verifCurrentPage = 1;
let verifPageSize = 10;

function applyVerifFilters() {
    verifCurrentPage = 1;
    renderVerifTable();
}

function renderVerifTable() {
    const tbody = document.getElementById('verif-table-body');
    const infoEl = document.getElementById('verif-pagination-info');
    if (!tbody) return;

    const indFilter = document.getElementById('drawer-filter-industry')?.value || document.getElementById('filter-industry')?.value || 'ALL';
    const prioFilter = document.getElementById('drawer-filter-priority')?.value || document.getElementById('filter-priority')?.value || 'ALL';
    const statFilter = document.getElementById('drawer-filter-status')?.value || document.getElementById('filter-status')?.value || 'ALL';

    let filtered = verifRawList.filter(item => {
        if (activeVerifTab === 'PENDING' && item.status !== 'PENDING' && item.status !== 'PENDING_REVIEW') return false;
        if (activeVerifTab === 'UNDER_REVIEW' && item.status !== 'UNDER_REVIEW') return false;
        if (activeVerifTab === 'CHANGES_REQUESTED' && item.status !== 'CHANGES_REQUESTED') return false;
        if (activeVerifTab === 'APPROVED' && item.status !== 'APPROVED' && item.status !== 'VERIFIED') return false;
        if (activeVerifTab === 'REJECTED' && item.status !== 'REJECTED') return false;

        if (indFilter !== 'ALL' && item.industry !== indFilter) return false;
        if (prioFilter !== 'ALL' && (item.priority || 'NORMAL').toUpperCase() !== prioFilter) return false;
        if (statFilter !== 'ALL' && !item.status.includes(statFilter)) return false;

        if (activeSlaFilter !== 'ALL') {
            const slaSt = (item.slaStatus || 'ON_TRACK').toUpperCase();
            if (slaSt !== activeSlaFilter) return false;
        }

        if (activeSearchQuery) {
            const matchName = (item.companyName || '').toLowerCase().includes(activeSearchQuery);
            const matchId = (item.id || '').toLowerCase().includes(activeSearchQuery);
            const matchDomain = (item.domain || '').toLowerCase().includes(activeSearchQuery);
            if (!matchName && !matchId && !matchDomain) return false;
        }

        return true;
    });

    const totalItems = filtered.length;
    const totalPages = Math.max(1, Math.ceil(totalItems / verifPageSize));

    if (verifCurrentPage > totalPages) verifCurrentPage = totalPages;
    if (verifCurrentPage < 1) verifCurrentPage = 1;

    if (totalItems === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 2.5rem; color:#64748B;">No matching verification applications found.</td></tr>`;
        if (infoEl) infoEl.textContent = `Showing 0 of ${verifRawList.length} verification requests`;
        renderVerifPagination(1, 0);
        updateSelectedCount();
        return;
    }

    const startIndex = (verifCurrentPage - 1) * verifPageSize;
    const endIndex = Math.min(startIndex + verifPageSize, totalItems);
    const paginatedList = filtered.slice(startIndex, endIndex);

    renderVerifGrid(paginatedList);

    tbody.innerHTML = paginatedList.map((item, idx) => {
        const initial = (item.companyName || 'C').charAt(0).toUpperCase();
        const avatarBg = item.color || '#2563EB';

        let statusHtml = '';
        const st = (item.status || 'PENDING').toUpperCase();
        if (st === 'APPROVED' || st === 'VERIFIED') {
            statusHtml = `<span class="sa-status-pill approved"><span style="font-size:0.6rem;">●</span> Approved</span>`;
        } else if (st === 'REJECTED') {
            statusHtml = `<span class="sa-status-pill rejected"><span style="font-size:0.6rem;">●</span> Rejected</span>`;
        } else if (st === 'UNDER_REVIEW') {
            statusHtml = `<span class="sa-status-pill under_review">Under Review</span>`;
        } else if (st === 'CHANGES_REQUESTED') {
            statusHtml = `<span class="sa-status-pill changes_requested">Changes Requested</span>`;
        } else {
            statusHtml = `<span class="sa-status-pill pending">Pending Review</span>`;
        }

        const isHigh = (item.priority || 'NORMAL').toUpperCase() === 'HIGH';
        const priorityHtml = isHigh 
            ? `<span class="sa-priority-pill high">High</span>`
            : `<span class="sa-priority-pill normal">Normal</span>`;

        // ONLY 1 visible View button + Three-Dots Popover Menu for all other actions
        const visibleBtnHtml = `<button class="sa-btn-action-view" onclick="viewVerificationDetails('${item.id}')">View</button>`;

        const popoverMenuHtml = `
            <div class="sa-action-dropdown-wrapper">
                <button class="sa-btn-action-dots" onclick="toggleActionPopover(event, '${item.id}')" title="More Actions">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><circle cx="5" cy="12" r="1.75"/><circle cx="12" cy="12" r="1.75"/><circle cx="19" cy="12" r="1.75"/></svg>
                </button>
                <div class="sa-action-popover-menu" id="popover-${item.id}">
                    <button class="sa-popover-item" style="color:#059669;" onclick="approveVerification('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                        Approve Verification
                    </button>
                    <button class="sa-popover-item" style="color:#D97706;" onclick="requestChanges('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Request Changes
                    </button>
                    <button class="sa-popover-item danger" onclick="rejectVerification('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                        Reject Verification
                    </button>
                    <button class="sa-popover-item" onclick="reopenReview('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/></svg>
                        Re-open Review
                    </button>
                    <div class="sa-popover-divider"></div>
                    <button class="sa-popover-item" onclick="viewLegalDocuments('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        View Legal Documents
                    </button>
                    <button class="sa-popover-item" onclick="downloadDossier('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                        Download Dossier (PDF)
                    </button>
                    <button class="sa-popover-item" onclick="assignReviewer('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                        Assign Reviewer
                    </button>
                    <button class="sa-popover-item" onclick="viewAuditTrail('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="12 8 12 12 14 14"/><circle cx="12" cy="12" r="10"/></svg>
                        View Audit History
                    </button>
                    <button class="sa-popover-item" onclick="contactCompanyAdmin('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        Send Email to Admin
                    </button>
                    <button class="sa-popover-item" onclick="togglePriorityFlag('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                        Toggle Priority Flag
                    </button>
                    <div class="sa-popover-divider"></div>
                    <button class="sa-popover-item" style="color:#9333EA;" onclick="openManualEscalateModal('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                        ⚡ Escalate Case (SLA)
                    </button>
                    <button class="sa-popover-item" onclick="openSlaHistoryModal('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        SLA & Escalation History
                    </button>
                    <div class="sa-popover-divider"></div>
                    <button class="sa-popover-item danger" onclick="deleteVerifCase('${item.id}')">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        Delete Request Case
                    </button>
                </div>
            </div>
        `;

        return `
            <tr>
                <td class="sa-checkbox-col"><input type="checkbox" class="verif-case-checkbox" value="${item.id}" onchange="updateSelectedCount()"></td>
                <td style="color:#64748B; font-weight:500;">${startIndex + idx + 1}</td>
                <td style="font-weight:500; color:#334155; font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size: 0.8125rem;">${escapeHtml(item.id)}</td>
                <td>
                    <div class="sa-company-cell-flex">
                        <div class="sa-company-avatar" style="background:${avatarBg};">${initial}</div>
                        <div class="sa-company-info">
                            <span class="sa-company-name">${escapeHtml(item.companyName)}</span>
                            <span class="sa-company-domain">${escapeHtml(item.domain || item.legalName || '')}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#475569;">${escapeHtml(item.industry || 'Technology')}</td>
                <td>
                    <div style="display:flex; flex-direction:column; gap:4px; align-items:flex-start;">
                        ${statusHtml}
                        ${renderSlaBadgeHtml(item)}
                    </div>
                </td>
                <td>${priorityHtml}</td>
                <td style="color:#64748B; font-size:0.75rem;">${escapeHtml(item.submittedOn || '22/09/2026 10:24 AM')}</td>
                <td style="text-align: right;">
                    <div class="sa-actions-flex" style="justify-content: flex-end;">
                        ${visibleBtnHtml}
                        ${popoverMenuHtml}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    if (infoEl) {
        infoEl.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalItems} verification requests`;
    }

    renderVerifPagination(totalPages, totalItems);
    updateSelectedCount();
}

function toggleActionPopover(e, id) {
    e.stopPropagation();
    const targetPopover = document.getElementById(`popover-${id}`);
    const isCurrentlyOpen = targetPopover && targetPopover.classList.contains('show');

    closeAllPopoverMenus();

    if (targetPopover && !isCurrentlyOpen) {
        targetPopover.classList.add('show');
        e.currentTarget.classList.add('active');
    }
}

function closeAllPopoverMenus() {
    document.querySelectorAll('.sa-action-popover-menu').forEach(el => el.classList.remove('show'));
    document.querySelectorAll('.sa-btn-action-dots').forEach(el => el.classList.remove('active'));
}

async function approveVerification(id) {
    closeAllPopoverMenus();
    if (adminPermissions && adminPermissions.canApprove === false) {
        alert('Permission Denied: Your assigned role lacks final approval authority (verification.decision.approve). Internal reviewers may record findings, recommend decisions, or request changes.');
        return;
    }
    if (!confirm(`Approve enterprise verification request for ${id}?`)) return;
    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(id, { action: 'APPROVE', notes: 'Verified by Super Admin' });
    }
    const item = verifRawList.find(x => x.id === id);
    if (item) item.status = 'APPROVED';
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

async function requestChanges(id) {
    closeAllPopoverMenus();
    const notes = prompt(`Specify requested documentation changes for ${id}:`, 'Tax ID document missing official seal.');
    if (!notes) return;
    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(id, { action: 'REQUEST_CHANGES', notes: notes });
    }
    const item = verifRawList.find(x => x.id === id);
    if (item) item.status = 'CHANGES_REQUESTED';
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

async function rejectVerification(id) {
    closeAllPopoverMenus();
    const reason = prompt(`Reason for rejecting verification request ${id}:`, 'Business registration number invalid.');
    if (!reason) return;
    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(id, { action: 'REJECT', notes: reason });
    }
    const item = verifRawList.find(x => x.id === id);
    if (item) item.status = 'REJECTED';
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

let activeDetailCaseId = 'HIRR-VER-106';

function mapApiVerificationToItem(item) {
    const companyName = item.companyName || item.name || 'Enterprise Company';
    const domain = item.domain || item.website || `${companyName.toLowerCase().replace(/[^a-z0-9]/g, '')}.com`;
    const st = (item.status || 'PENDING').toUpperCase();
    const score = item.riskScore !== undefined ? item.riskScore : 22;
    const rLvl = (item.riskLevel || (score > 60 ? 'HIGH' : score > 30 ? 'MEDIUM' : 'LOW')).toUpperCase();

    return {
        id: item.id ? (typeof item.id === 'number' ? `HIRR-VER-${100 + item.id}` : String(item.id)) : 'HIRR-VER-101',
        rawId: item.id || item.companyId,
        companyId: item.companyId || item.id,
        companyName: companyName,
        legalName: item.legalName || `${companyName} Inc.`,
        domain: domain,
        industry: item.industry || 'Technology',
        status: st,
        priority: (item.priority || (score > 50 ? 'HIGH' : 'NORMAL')).toUpperCase(),
        submittedOn: item.createdAt ? new Date(item.createdAt).toLocaleString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '22 Sep 2026, 10:24 AM',
        color: getColorForName(companyName),
        contactName: item.ownerName || item.contactName || 'Primary Executive',
        contactRole: item.ownerRole || 'Founder & CEO',
        contactEmail: item.ownerEmail || `contact@${domain}`,
        contactPhone: item.ownerPhone || '+1 (555) 019-2831',
        location: item.location || 'United States',
        riskLevel: rLvl,
        riskScore: score,
        ein: item.ein || '84-9842109',
        cin: item.cin || 'C1098234-US-2021',
        uboEquity: '51.0% Equity'
    };
}

function getColorForName(name) {
    const colors = ['#7C3AED', '#2563EB', '#0284C7', '#DC2626', '#059669', '#10B981', '#9333EA', '#E11D48'];
    let hash = 0;
    for (let i = 0; i < (name || '').length; i++) {
        hash = name.charCodeAt(i) + ((hash << 5) - hash);
    }
    return colors[Math.abs(hash) % colors.length];
}

async function viewVerificationDetails(id) {
    closeAllPopoverMenus();
    activeDetailCaseId = id;

    let item = verifRawList.find(x => x.id === id);

    // Attempt to fetch live workspace details from Backend API
    if (window.VerificationAPI && typeof window.VerificationAPI.fetchCaseDetails === 'function') {
        const liveData = await window.VerificationAPI.fetchCaseDetails(id);
        if (liveData) {
            item = Object.assign({}, item, mapApiVerificationToItem(liveData));
        }
    }

    if (!item) {
        item = {
            id: id,
            companyName: 'Google',
            domain: 'google.com',
            industry: 'Technology',
            status: 'UNDER_REVIEW',
            priority: 'HIGH',
            submittedOn: '09 Sept 2026, 22:41',
            color: '#DC2626',
            contactName: 'Koram Bhupal Reddy',
            contactRole: 'Founder & CEO',
            contactEmail: 'bhopalreddy71@gmail.com',
            contactPhone: '+919032044158',
            location: 'United States',
            legalName: 'Google LLC',
            riskLevel: 'HIGH',
            riskScore: 75,
            uboEquity: '51.0% Equity',
            ein: '84-9842109',
            cin: 'C1098234-US-2021'
        };
    }

    updateCaseDetailTabs(item);

    // Status Pill Class & Label Assignment
    const st = (item.status || 'PENDING').toUpperCase();
    let statusClass = 'pending';
    let statusText = 'Pending Review';
    if (st === 'APPROVED' || st === 'VERIFIED') { statusClass = 'approved'; statusText = 'Approved'; }
    else if (st === 'REJECTED') { statusClass = 'rejected'; statusText = 'Rejected'; }
    else if (st === 'UNDER_REVIEW') { statusClass = 'under_review'; statusText = 'Under Review'; }
    else if (st === 'CHANGES_REQUESTED') { statusClass = 'changes_requested'; statusText = 'Changes Requested'; }

    const statusPill = document.getElementById('detail-status-pill');
    const infoStatus = document.getElementById('detail-info-status');
    const infoPriority = document.getElementById('detail-info-priority');

    if (statusPill) {
        statusPill.className = `sa-status-pill ${statusClass}`;
        statusPill.textContent = statusText;
    }
    if (infoStatus) {
        infoStatus.className = `sa-status-pill ${statusClass}`;
        infoStatus.textContent = statusText;
    }

    const isHigh = (item.priority || 'NORMAL').toUpperCase() === 'HIGH';
    if (infoPriority) {
        infoPriority.className = `sa-priority-pill ${isHigh ? 'high' : 'normal'}`;
        infoPriority.textContent = isHigh ? 'High' : 'Normal';
    }

    // Toggle Views & Default to Overview Tab
    const queueView = document.getElementById('verif-queue-view-container');
    const detailView = document.getElementById('verif-detail-view-container');

    if (queueView) queueView.style.display = 'none';
    if (detailView) detailView.style.display = 'flex';

    const firstTab = document.querySelector('#verif-detail-view-container .sa-tab-item');
    switchDetailTab(firstTab, 'overview');

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function updateCaseDetailTabs(item) {
    if (!item) return;

    const companyName = item.companyName || 'Google';
    const domain = item.domain || `${companyName.toLowerCase().replace(/[^a-z0-9]/g, '')}.com`;
    const legalName = item.legalName || `${companyName} LLC`;
    const contactName = item.contactName || item.ownerName || 'Koram Bhupal Reddy';
    const contactRole = item.contactRole || 'Founder & CEO';
    const contactEmail = item.contactEmail || `contact@${domain}`;
    const cin = item.cin || `C1098234-US-2021`;
    const ein = item.ein || `84-9842109`;

    // 1. Header & Breadcrumbs
    const breadcrumbId = document.getElementById('detail-breadcrumb-id');
    const caseTitle = document.getElementById('detail-case-title');
    const submittedDesc = document.getElementById('detail-submitted-desc');

    if (breadcrumbId) breadcrumbId.textContent = item.id;
    if (caseTitle) caseTitle.textContent = item.id;
    if (submittedDesc) submittedDesc.textContent = `Submitted on ${item.submittedOn || '09 Sept 2026, 22:41'}`;

    // 2. Top Summary Cards
    const companyAvatar = document.getElementById('detail-company-avatar');
    const companyNameEl = document.getElementById('detail-company-name');
    const companyEmailEl = document.getElementById('detail-company-email');
    const companyDomainEl = document.getElementById('detail-company-domain');
    const companyDescEl = document.getElementById('detail-company-desc');
    const metaIndustryEl = document.getElementById('detail-meta-industry');

    if (companyAvatar) {
        companyAvatar.textContent = companyName.charAt(0).toUpperCase();
        companyAvatar.style.background = item.color || '#DC2626';
    }
    if (companyNameEl) companyNameEl.textContent = companyName;
    if (companyEmailEl) companyEmailEl.textContent = domain;
    if (companyDomainEl) companyDomainEl.href = `https://${domain}`;
    if (companyDescEl) companyDescEl.textContent = `${companyName} is an enterprise organization operating in the ${item.industry || 'Technology'} domain, undergoing verification compliance review.`;
    if (metaIndustryEl) metaIndustryEl.textContent = item.industry || 'Technology';

    // 3. Case Info Card
    const infoCaseId = document.getElementById('detail-info-case-id');
    const infoSubmitted = document.getElementById('detail-info-submitted');
    const infoUpdated = document.getElementById('detail-info-updated');
    const infoRiskLevel = document.getElementById('detail-info-risk-level');

    if (infoCaseId) infoCaseId.textContent = item.id;
    if (infoSubmitted) infoSubmitted.textContent = item.submittedOn || '09 Sept 2026, 22:41';
    if (infoUpdated) infoUpdated.textContent = item.submittedOn || '09 Sept 2026, 22:41';

    const rLvl = (item.riskLevel || 'HIGH').toUpperCase();
    if (infoRiskLevel) {
        infoRiskLevel.className = `sa-kv-val ${rLvl === 'HIGH' ? 'risk-high' : rLvl === 'MEDIUM' ? 'risk-medium' : 'risk-low'}`;
        infoRiskLevel.textContent = `● ${rLvl.charAt(0) + rLvl.slice(1).toLowerCase()}`;
    }

    // 4. Primary Contact Card
    const contactNameEl = document.getElementById('detail-contact-name');
    const contactRoleEl = document.getElementById('detail-contact-role');
    const contactEmailEl = document.getElementById('detail-contact-email');
    const contactPhoneEl = document.getElementById('detail-contact-phone');
    const contactLocationEl = document.getElementById('detail-contact-location');

    if (contactNameEl) contactNameEl.textContent = contactName;
    if (contactRoleEl) contactRoleEl.textContent = contactRole;
    if (contactEmailEl) contactEmailEl.textContent = contactEmail;
    if (contactPhoneEl) contactPhoneEl.textContent = item.contactPhone || '+919032044158';
    if (contactLocationEl) contactLocationEl.textContent = item.location || 'United States';

    // 5. Owner Information Tab (UBO Cards)
    const uboAvatar = document.getElementById('detail-ubo-avatar');
    const uboName = document.getElementById('detail-ubo-name');
    const uboRole = document.getElementById('detail-ubo-role');
    const uboEquity = document.getElementById('detail-ubo-equity');

    const ownerInitials = contactName.split(' ').map(n => n[0]).join('').toUpperCase().slice(0, 2) || 'KB';
    if (uboAvatar) uboAvatar.textContent = ownerInitials;
    if (uboName) uboName.textContent = contactName;
    if (uboRole) uboRole.textContent = contactRole;
    if (uboEquity) uboEquity.textContent = item.uboEquity || '51.0% Equity';

    // 6. Company Information Tab
    const tabCompLegal = document.getElementById('tab-comp-legal-name');
    const tabCompDomain = document.getElementById('tab-comp-domain');
    const tabCompEmail = document.getElementById('tab-comp-email');
    const tabCompCin = document.getElementById('tab-comp-cin');
    const tabCompEin = document.getElementById('tab-comp-ein');
    const tabCompGst = document.getElementById('tab-comp-gst');

    if (tabCompLegal) tabCompLegal.textContent = legalName;
    if (tabCompDomain) tabCompDomain.textContent = domain;
    if (tabCompEmail) tabCompEmail.textContent = `contact@${domain}`;
    if (tabCompCin) tabCompCin.textContent = cin;
    if (tabCompEin) tabCompEin.textContent = ein;
    if (tabCompGst) tabCompGst.textContent = `GSTIN-${ein.replace(/[^0-9]/g, '')}`;

    // 7. Business Profile Tab
    const tabProfIndustry = document.getElementById('tab-prof-industry');
    if (tabProfIndustry) tabProfIndustry.textContent = `${item.industry || 'Technology'} & SaaS`;

    // 8. Signals & Risk Assessment
    const signalEmail = document.getElementById('detail-signal-email');
    const signalDomain = document.getElementById('detail-signal-domain');
    if (signalEmail) signalEmail.textContent = contactEmail;
    if (signalDomain) signalDomain.textContent = `Domain: ${domain}`;
}

function backToVerifQueue(e) {
    if (e) e.preventDefault();
    const queueView = document.getElementById('verif-queue-view-container');
    const detailView = document.getElementById('verif-detail-view-container');

    if (detailView) detailView.style.display = 'none';
    if (queueView) queueView.style.display = 'flex';

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function switchDetailTab(el, tabName) {
    document.querySelectorAll('#verif-detail-view-container .sa-tab-item').forEach(item => item.classList.remove('active'));
    if (el) el.classList.add('active');

    document.querySelectorAll('.sa-tab-content-panel').forEach(panel => {
        panel.style.display = 'none';
        panel.classList.remove('active');
    });

    const targetPanel = document.getElementById(`detail-tab-${tabName}`);
    if (targetPanel) {
        targetPanel.style.display = 'block';
        targetPanel.classList.add('active');
    }
}

// Detail Action Modals
let selectedAssignReviewerEmail = 'sarah.jenkins@hyrrapp.com';
let selectedAssignPriorityValue = 'HIGH';

function selectReviewerCard(cardEl, reviewerEmail) {
    document.querySelectorAll('.sa-reviewer-card').forEach(card => {
        card.classList.remove('selected');
        const radio = card.querySelector('input[type="radio"]');
        if (radio) radio.checked = false;
    });
    if (cardEl) {
        cardEl.classList.add('selected');
        const radio = cardEl.querySelector('input[type="radio"]');
        if (radio) radio.checked = true;
    }
    selectedAssignReviewerEmail = reviewerEmail;
}

function selectAssignPriority(chipEl, priorityVal) {
    document.querySelectorAll('.sa-assign-priority-chip').forEach(chip => {
        chip.classList.remove('active');
    });
    if (chipEl) {
        chipEl.classList.add('active');
    }
    selectedAssignPriorityValue = priorityVal;
}

function assignReviewerFromDetail() {
    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    const companyEl = document.getElementById('assign-case-company');
    const caseIdEl = document.getElementById('assign-case-id');
    if (companyEl) companyEl.textContent = item?.companyName || 'HealthPlus Systems';
    if (caseIdEl) caseIdEl.textContent = activeDetailCaseId || 'HIRR-VER-106';

    const backdrop = document.getElementById('modal-assign-reviewer-backdrop');
    const panel = document.getElementById('modal-assign-reviewer');
    if (backdrop) backdrop.classList.add('open');
    if (panel) panel.classList.add('open');
}

function closeAssignReviewerModal() {
    const backdrop = document.getElementById('modal-assign-reviewer-backdrop');
    const panel = document.getElementById('modal-assign-reviewer');
    if (backdrop) backdrop.classList.remove('open');
    if (panel) panel.classList.remove('open');
}

async function submitAssignReviewer() {
    const notes = document.getElementById('assign-reviewer-notes')?.value || '';
    closeAssignReviewerModal();

    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(activeDetailCaseId, { 
            action: 'ASSIGN_REVIEWER', 
            reviewerEmail: selectedAssignReviewerEmail, 
            priority: selectedAssignPriorityValue,
            notes: notes 
        });
    }

    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    if (item) {
        const namePart = selectedAssignReviewerEmail.split('@')[0].replace('.', ' ');
        const reviewerNameFormatted = namePart.charAt(0).toUpperCase() + namePart.slice(1);
        item.reviewer = reviewerNameFormatted;
        item.priority = selectedAssignPriorityValue;
    }

    const reviewerValEl = document.getElementById('detail-info-reviewer');
    if (reviewerValEl) {
        const namePart = selectedAssignReviewerEmail.split('@')[0].replace('.', ' ');
        reviewerValEl.textContent = namePart.split(' ').map(w => w.charAt(0).toUpperCase() + w.slice(1)).join(' ');
        reviewerValEl.classList.remove('muted');
    }
    const priorityValEl = document.getElementById('detail-info-priority');
    if (priorityValEl) {
        priorityValEl.textContent = selectedAssignPriorityValue;
        priorityValEl.className = `sa-priority-pill ${selectedAssignPriorityValue.toLowerCase()}`;
    }

    updateVerifMetricsAndCharts();
}

function requestChangesFromDetail() {
    const backdrop = document.getElementById('modal-request-changes-backdrop');
    const panel = document.getElementById('modal-request-changes');
    if (backdrop) backdrop.classList.add('open');
    if (panel) panel.classList.add('open');
}

function closeRequestChangesModal() {
    const backdrop = document.getElementById('modal-request-changes-backdrop');
    const panel = document.getElementById('modal-request-changes');
    if (backdrop) backdrop.classList.remove('open');
    if (panel) panel.classList.remove('open');
}

async function submitRequestChanges() {
    const cat = document.getElementById('request-changes-category')?.value;
    const notes = document.getElementById('request-changes-notes')?.value || cat;
    closeRequestChangesModal();

    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(activeDetailCaseId, { action: 'REQUEST_CHANGES', notes: notes });
    }
    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    if (item) item.status = 'CHANGES_REQUESTED';
    updateVerifMetricsAndCharts();
    viewVerificationDetails(activeDetailCaseId);
}

function rejectFromDetail() {
    const backdrop = document.getElementById('modal-reject-backdrop');
    const panel = document.getElementById('modal-reject');
    if (backdrop) backdrop.classList.add('open');
    if (panel) panel.classList.add('open');
}

function closeRejectModal() {
    const backdrop = document.getElementById('modal-reject-backdrop');
    const panel = document.getElementById('modal-reject');
    if (backdrop) backdrop.classList.remove('open');
    if (panel) panel.classList.remove('open');
}

async function submitRejectVerification() {
    const cat = document.getElementById('reject-reason-category')?.value;
    const notes = document.getElementById('reject-notes')?.value || cat;
    closeRejectModal();

    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(activeDetailCaseId, { action: 'REJECT', notes: notes });
    }
    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    if (item) item.status = 'REJECTED';
    updateVerifMetricsAndCharts();
    viewVerificationDetails(activeDetailCaseId);
}

function approveFromDetail() {
    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    const companyNameEl = document.getElementById('approve-modal-company-name');
    if (companyNameEl) companyNameEl.textContent = item?.companyName || activeDetailCaseId;

    const backdrop = document.getElementById('modal-approve-backdrop');
    const panel = document.getElementById('modal-approve');
    if (backdrop) backdrop.classList.add('open');
    if (panel) panel.classList.add('open');
}

function closeApproveModal() {
    const backdrop = document.getElementById('modal-approve-backdrop');
    const panel = document.getElementById('modal-approve');
    if (backdrop) backdrop.classList.remove('open');
    if (panel) panel.classList.remove('open');
}

async function submitApproveVerification() {
    closeApproveModal();

    if (window.VerificationAPI) {
        await window.VerificationAPI.postReviewAction(activeDetailCaseId, { action: 'APPROVE', notes: 'Verified by Super Admin' });
    }
    const item = verifRawList.find(x => x.id === activeDetailCaseId);
    if (item) item.status = 'APPROVED';
    updateVerifMetricsAndCharts();
    viewVerificationDetails(activeDetailCaseId);
}

function reopenReview(id) {
    closeAllPopoverMenus();
    if (!confirm(`Re-open verification review for ${id}?`)) return;
    const item = verifRawList.find(x => x.id === id);
    if (item) item.status = 'UNDER_REVIEW';
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

function viewLegalDocuments(id) {
    closeAllPopoverMenus();
    alert(`Opening verified legal registration certificates, EIN, and tax documents for ${id}...`);
}

function downloadDossier(id) {
    closeAllPopoverMenus();
    alert(`Generating & downloading verification dossier PDF report for ${id}...`);
}

function assignReviewer(id) {
    closeAllPopoverMenus();
    const reviewer = prompt(`Assign compliance reviewer for ${id}:`, 'compliance.lead@hyrrapp.com');
    if (!reviewer) return;
    alert(`Assigned verification case ${id} to ${reviewer}.`);
}

function viewAuditTrail(id) {
    closeAllPopoverMenus();
    alert(`Loading historical audit logs & status change timeline for ${id}...`);
}

function contactCompanyAdmin(id) {
    closeAllPopoverMenus();
    const msg = prompt(`Send direct email notification to company admin for ${id}:`, 'Please provide updated Certificate of Incorporation.');
    if (!msg) return;
    alert(`Sent email notification to company admin for ${id}.`);
}

function togglePriorityFlag(id) {
    closeAllPopoverMenus();
    const item = verifRawList.find(x => x.id === id);
    if (item) {
        item.priority = item.priority === 'HIGH' ? 'NORMAL' : 'HIGH';
        renderVerifTable();
    }
}

function deleteVerifCase(id) {
    closeAllPopoverMenus();
    if (!confirm(`Are you sure you want to permanently delete verification request case ${id}?`)) return;
    verifRawList = verifRawList.filter(x => x.id !== id);
    updateVerifMetricsAndCharts();
    renderVerifTable();
}

function exportVerifData() {
    alert('Exporting Verification Queue report as CSV/PDF...');
}

function openNewVerificationModal() {
    alert('Opening New Company Verification Request dialog...');
}

/* ============================================================
   MODULE 19: VERIFICATION BULK ACTIONS, MULTI-SELECT & BATCH PROCESSING
   ============================================================ */

let activeBulkAction = null;
let lastBulkOperation = null;
let isSelectAllFilteredActive = false;
let bulkResultsFilter = 'ALL';

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function updateSelectedCount() {
    const selected = document.querySelectorAll('.verif-case-checkbox:checked');
    const countEl = document.getElementById('bulk-selected-count');
    const scopeEl = document.getElementById('bulk-selection-scope');
    const scopeBtn = document.getElementById('btn-select-all-filtered');

    if (countEl) {
        if (isSelectAllFilteredActive) {
            const filteredTotal = getFilteredCasesList().length;
            countEl.textContent = `${filteredTotal} items selected`;
            if (scopeEl) scopeEl.textContent = 'All matching';
            if (scopeBtn) scopeBtn.textContent = 'Limit to page';
        } else {
            countEl.textContent = `${selected.length} item${selected.length === 1 ? '' : 's'} selected`;
            if (scopeEl) scopeEl.textContent = 'Page selection';
            if (scopeBtn) scopeBtn.textContent = 'Select all matching';
        }
    }

    const master = document.getElementById('select-all-cases');
    const allRowCbs = document.querySelectorAll('.verif-case-checkbox');
    if (master && allRowCbs.length > 0) {
        master.checked = !isSelectAllFilteredActive && selected.length === allRowCbs.length;
        master.indeterminate = !isSelectAllFilteredActive && selected.length > 0 && selected.length < allRowCbs.length;
    }
}

function toggleSelectAllVerifCases(masterCheckbox) {
    isSelectAllFilteredActive = false;
    document.querySelectorAll('.verif-case-checkbox').forEach(cb => {
        cb.checked = masterCheckbox.checked;
    });
    updateSelectedCount();
}

function selectAllFilteredCases() {
    const filtered = getFilteredCasesList();
    if (isSelectAllFilteredActive) {
        isSelectAllFilteredActive = false;
        document.querySelectorAll('.verif-case-checkbox').forEach(cb => cb.checked = false);
    } else {
        isSelectAllFilteredActive = true;
        document.querySelectorAll('.verif-case-checkbox').forEach(cb => cb.checked = true);
    }
    updateSelectedCount();
}

function clearBulkSelection() {
    isSelectAllFilteredActive = false;
    const master = document.getElementById('select-all-cases');
    if (master) {
        master.checked = false;
        master.indeterminate = false;
    }
    document.querySelectorAll('.verif-case-checkbox').forEach(cb => cb.checked = false);
    updateSelectedCount();
}

function getSelectedCaseIds() {
    if (isSelectAllFilteredActive) {
        return getFilteredCasesList().map(item => item.id).filter(Boolean);
    }
    return Array.from(document.querySelectorAll('.verif-case-checkbox:checked'))
        .map(cb => {
            const val = cb.value;
            return typeof val === 'string' && /^\d+$/.test(val) ? parseInt(val, 10) : val;
        })
        .filter(Boolean);
}

function getFilteredCasesList() {
    const indFilter = document.getElementById('drawer-filter-industry')?.value || document.getElementById('filter-industry')?.value || 'ALL';
    const prioFilter = document.getElementById('drawer-filter-priority')?.value || document.getElementById('filter-priority')?.value || 'ALL';
    const statFilter = document.getElementById('drawer-filter-status')?.value || document.getElementById('filter-status')?.value || 'ALL';

    return verifRawList.filter(item => {
        if (activeVerifTab === 'PENDING' && item.status !== 'PENDING' && item.status !== 'PENDING_REVIEW') return false;
        if (activeVerifTab === 'UNDER_REVIEW' && item.status !== 'UNDER_REVIEW') return false;
        if (activeVerifTab === 'CHANGES_REQUESTED' && item.status !== 'CHANGES_REQUESTED') return false;
        if (activeVerifTab === 'APPROVED' && item.status !== 'APPROVED' && item.status !== 'VERIFIED') return false;
        if (activeVerifTab === 'REJECTED' && item.status !== 'REJECTED') return false;

        if (indFilter !== 'ALL' && item.industry !== indFilter) return false;
        if (prioFilter !== 'ALL' && (item.priority || 'NORMAL').toUpperCase() !== prioFilter) return false;
        if (statFilter !== 'ALL' && !item.status.includes(statFilter)) return false;

        if (activeSearchQuery) {
            const matchName = (item.companyName || '').toLowerCase().includes(activeSearchQuery);
            const matchId = (String(item.id) || '').toLowerCase().includes(activeSearchQuery);
            const matchDomain = (item.domain || '').toLowerCase().includes(activeSearchQuery);
            if (!matchName && !matchId && !matchDomain) return false;
        }
        return true;
    });
}

async function openBulkConfirmModal(action) {
    const selectedIds = getSelectedCaseIds();
    if (selectedIds.length === 0) {
        alert('Please select at least one verification application.');
        return;
    }
    if (selectedIds.length > 100) {
        alert('Maximum 100 verification applications permitted per bulk operation. Please narrow your selection.');
        return;
    }

    activeBulkAction = action;

    // Reset error & ack
    const errorEl = document.getElementById('bulk-confirm-error');
    if (errorEl) {
        errorEl.style.display = 'none';
        errorEl.textContent = '';
    }
    const ackCb = document.getElementById('bulk-policy-ack');
    if (ackCb) ackCb.checked = false;

    // Update count
    const countEl = document.getElementById('bulk-confirm-count');
    if (countEl) countEl.textContent = selectedIds.length;

    // Hide all dynamic groups
    document.getElementById('bulk-confirm-reviewer-group').style.display = 'none';
    document.getElementById('bulk-confirm-reject-group').style.display = 'none';
    document.getElementById('bulk-confirm-changes-group').style.display = 'none';
    document.getElementById('bulk-confirm-escalate-group').style.display = 'none';

    const titleEl = document.getElementById('bulk-confirm-title');
    const alertEl = document.getElementById('bulk-confirm-alert');

    if (action === 'ASSIGN_REVIEWER') {
        titleEl.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg> Assign Reviewer to Selected Cases`;
        alertEl.innerHTML = `You are about to assign <strong>${selectedIds.length}</strong> verification applications to a compliance reviewer. Previous reviewer assignments will be updated in audit history.`;
        document.getElementById('bulk-confirm-reviewer-group').style.display = 'block';
        await populateReviewerSelect();
    } else if (action === 'APPROVE') {
        titleEl.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg> Approve Selected Verification Cases`;
        alertEl.innerHTML = `You are approving <strong>${selectedIds.length}</strong> selected applications. Applications with unapproved prerequisite stages will be safely skipped to prevent bypassing approval compliance rules.`;
    } else if (action === 'REJECT') {
        titleEl.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg> Reject Selected Verification Cases`;
        alertEl.innerHTML = `You are rejecting <strong>${selectedIds.length}</strong> selected applications. Company owners will receive formal rejection notifications and emails with the provided justification.`;
        document.getElementById('bulk-confirm-reject-group').style.display = 'block';
    } else if (action === 'REQUEST_CORRECTIONS') {
        titleEl.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg> Request Changes on Selected Cases`;
        alertEl.innerHTML = `You are requesting corrections on <strong>${selectedIds.length}</strong> selected applications. Status will transition to CHANGES_REQUESTED and notify owners to supply additional evidence.`;
        document.getElementById('bulk-confirm-changes-group').style.display = 'block';
    } else if (action === 'ESCALATE') {
        titleEl.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg> Escalate Selected Cases`;
        alertEl.innerHTML = `You are escalating <strong>${selectedIds.length}</strong> verification applications for priority senior compliance oversight.`;
        document.getElementById('bulk-confirm-escalate-group').style.display = 'block';
    }

    document.getElementById('modal-bulk-confirm-backdrop').classList.add('active');
    document.getElementById('modal-bulk-confirm').classList.add('active');
}

function closeBulkConfirmModal() {
    document.getElementById('modal-bulk-confirm-backdrop')?.classList.remove('active');
    document.getElementById('modal-bulk-confirm')?.classList.remove('active');
}

function setRejectReasonPreset(text) {
    const el = document.getElementById('bulk-reject-reason');
    if (el) el.value = text;
}

async function populateReviewerSelect() {
    const select = document.getElementById('bulk-reviewer-select');
    if (!select) return;
    select.innerHTML = '<option value="" disabled selected>Loading authorized reviewers...</option>';
    try {
        const reviewers = await VerificationAPI.fetchEligibleReviewers();
        if (!reviewers || reviewers.length === 0) {
            select.innerHTML = '<option value="" disabled>No reviewers available</option>';
            return;
        }
        select.innerHTML = '<option value="" disabled selected>Select an authorized compliance reviewer...</option>' +
            reviewers.map(r => `<option value="${r.id}">${escapeHtml(r.name || r.email)} (${escapeHtml(r.role)}) - ${r.activeCasesCount} active cases</option>`).join('');
    } catch (e) {
        select.innerHTML = '<option value="" disabled>Failed to load reviewers</option>';
    }
}

async function submitBulkAction() {
    const ackCb = document.getElementById('bulk-policy-ack');
    const errEl = document.getElementById('bulk-confirm-error');
    if (errEl) errEl.style.display = 'none';

    if (!ackCb || !ackCb.checked) {
        if (errEl) {
            errEl.textContent = 'Please confirm policy acknowledgment before executing this bulk operation.';
            errEl.style.display = 'block';
        }
        return;
    }

    const selectedIds = getSelectedCaseIds();
    const payload = {
        action: activeBulkAction,
        caseIds: selectedIds,
        notes: document.getElementById('bulk-action-notes')?.value || null,
        idempotencyKey: 'IDEMP-' + Date.now() + '-' + Math.random().toString(36).substr(2, 9)
    };

    if (activeBulkAction === 'ASSIGN_REVIEWER') {
        const reviewerId = document.getElementById('bulk-reviewer-select')?.value;
        if (!reviewerId) {
            if (errEl) {
                errEl.textContent = 'Please select a target reviewer from the list.';
                errEl.style.display = 'block';
            }
            return;
        }
        payload.targetReviewerUserId = parseInt(reviewerId, 10);
    } else if (activeBulkAction === 'REJECT') {
        const reason = document.getElementById('bulk-reject-reason')?.value?.trim();
        if (!reason) {
            if (errEl) {
                errEl.textContent = 'A rejection reason is required for compliance audit logging.';
                errEl.style.display = 'block';
            }
            return;
        }
        payload.reason = reason;
    } else if (activeBulkAction === 'REQUEST_CORRECTIONS') {
        const reason = document.getElementById('bulk-changes-reason')?.value?.trim();
        if (!reason) {
            if (errEl) {
                errEl.textContent = 'Correction details are mandatory.';
                errEl.style.display = 'block';
            }
            return;
        }
        payload.reason = reason;
        payload.category = document.getElementById('bulk-changes-category')?.value || 'GENERAL';
    } else if (activeBulkAction === 'ESCALATE') {
        payload.reason = document.getElementById('bulk-escalate-reason')?.value?.trim() || 'Bulk escalation by compliance admin';
    }

    const confirmBtn = document.getElementById('btn-bulk-execute-confirm');
    const originalText = confirmBtn.textContent;
    confirmBtn.disabled = true;
    confirmBtn.textContent = 'Processing...';

    try {
        const response = await VerificationAPI.executeBulkAction(payload);
        closeBulkConfirmModal();
        clearBulkSelection();
        openBulkResultsModal(response);
    } catch (err) {
        if (errEl) {
            errEl.textContent = 'Execution failed: ' + err.message;
            errEl.style.display = 'block';
        }
    } finally {
        confirmBtn.disabled = false;
        confirmBtn.textContent = originalText;
    }
}

function openBulkResultsModal(operation) {
    lastBulkOperation = operation;
    bulkResultsFilter = 'ALL';

    const opIdEl = document.getElementById('bulk-results-op-id');
    if (opIdEl) opIdEl.textContent = operation.operationId || 'BATCH';

    document.getElementById('bulk-res-stat-total').textContent = operation.totalItems || 0;
    document.getElementById('bulk-res-stat-success').textContent = operation.successfulItems || 0;
    document.getElementById('bulk-res-stat-failed').textContent = operation.failedItems || 0;
    document.getElementById('bulk-res-stat-skipped').textContent = operation.skippedItems || 0;

    const banner = document.getElementById('bulk-res-status-banner');
    if (operation.status === 'COMPLETED') {
        banner.style.background = '#ECFDF5';
        banner.style.color = '#065F46';
        banner.style.border = '1px solid #A7F3D0';
        banner.textContent = `✓ All ${operation.totalItems} operations completed successfully.`;
    } else if (operation.status === 'PARTIALLY_COMPLETED') {
        banner.style.background = '#FFFBEB';
        banner.style.color = '#92400E';
        banner.style.border = '1px solid #FDE68A';
        banner.textContent = `⚠ Partial success: ${operation.successfulItems} succeeded, ${operation.failedItems} failed, ${operation.skippedItems} skipped. Review individual outcomes below.`;
    } else {
        banner.style.background = '#FEF2F2';
        banner.style.color = '#991B1B';
        banner.style.border = '1px solid #FECACA';
        banner.textContent = `✕ Bulk operation failed for all selected items.`;
    }

    // Tab counts
    const results = operation.results || [];
    document.getElementById('count-tab-all').textContent = results.length;
    document.getElementById('count-tab-failed').textContent = results.filter(r => r.status === 'FAILED').length;
    document.getElementById('count-tab-success').textContent = results.filter(r => r.status === 'SUCCESS').length;
    document.getElementById('count-tab-skipped').textContent = results.filter(r => r.status === 'SKIPPED').length;

    // Retry button
    const retryBtn = document.getElementById('btn-bulk-retry-failed');
    const eligibleRetryCount = results.filter(r => r.status === 'FAILED' && r.retryEligible).length;
    if (eligibleRetryCount > 0) {
        retryBtn.style.display = 'inline-block';
        document.getElementById('retry-eligible-count').textContent = eligibleRetryCount;
    } else {
        retryBtn.style.display = 'none';
    }

    renderBulkResultsTable(results);

    document.getElementById('modal-bulk-results-backdrop').classList.add('active');
    document.getElementById('modal-bulk-results').classList.add('active');
}

function filterBulkResultsTable(filterStatus) {
    bulkResultsFilter = filterStatus;
    ['all', 'failed', 'success', 'skipped'].forEach(key => {
        const btn = document.getElementById('btn-tab-res-' + key);
        if (btn) {
            if (key.toUpperCase() === filterStatus) btn.classList.add('active');
            else btn.classList.remove('active');
        }
    });

    if (!lastBulkOperation || !lastBulkOperation.results) return;
    let list = lastBulkOperation.results;
    if (filterStatus !== 'ALL') {
        list = list.filter(r => r.status === filterStatus);
    }
    renderBulkResultsTable(list);
}

function renderBulkResultsTable(results) {
    const tbody = document.getElementById('bulk-results-tbody');
    if (!tbody) return;

    if (!results || results.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 1.5rem; color: #64748B;">No matching results in this category.</td></tr>';
        return;
    }

    tbody.innerHTML = results.map(item => {
        let badgeColor = '#64748B';
        let badgeBg = '#F1F5F9';
        if (item.status === 'SUCCESS') {
            badgeColor = '#065F46';
            badgeBg = '#ECFDF5';
        } else if (item.status === 'FAILED') {
            badgeColor = '#991B1B';
            badgeBg = '#FEF2F2';
        } else if (item.status === 'SKIPPED') {
            badgeColor = '#92400E';
            badgeBg = '#FFFBEB';
        }

        return `<tr style="border-bottom: 1px solid #E2E8F0;">
            <td style="padding: 10px 12px; font-weight: 600; color: #1E293B;">${escapeHtml(item.caseNumber || 'CASE-' + item.caseId)}</td>
            <td style="padding: 10px 12px; color: #334155;">${escapeHtml(item.companyName || '—')}</td>
            <td style="padding: 10px 12px;">
                <span style="display: inline-block; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; background: ${badgeBg}; color: ${badgeColor};">
                    ${escapeHtml(item.status)}
                </span>
            </td>
            <td style="padding: 10px 12px; color: #475569; font-size: 0.82rem;">${escapeHtml(item.message || 'Completed')}</td>
        </tr>`;
    }).join('');
}

async function retryBulkFailedItems() {
    if (!lastBulkOperation || !lastBulkOperation.operationId) return;
    const retryBtn = document.getElementById('btn-bulk-retry-failed');
    retryBtn.disabled = true;
    retryBtn.textContent = 'Retrying eligible items...';

    try {
        const updatedOp = await VerificationAPI.retryBulkOperation(lastBulkOperation.operationId);
        openBulkResultsModal(updatedOp);
    } catch (e) {
        alert('Retry failed: ' + e.message);
    } finally {
        retryBtn.disabled = false;
    }
}

function closeBulkResultsModal() {
    document.getElementById('modal-bulk-results-backdrop')?.classList.remove('active');
    document.getElementById('modal-bulk-results')?.classList.remove('active');
    toggleSelectionMode(false);
    // Refresh table and metrics
    if (typeof loadVerificationsFromApi === 'function') {
        loadVerificationsFromApi();
    } else {
        renderVerifTable();
        updateVerifMetricsAndCharts();
    }
}

async function exportSelectedBulkCases() {
    const selectedIds = getSelectedCaseIds();
    try {
        await VerificationAPI.exportBulkCases({ caseIds: selectedIds.length > 0 ? selectedIds : null });
    } catch (e) {
        alert('Export failed: ' + e.message);
    }
}


window.goToVerifPage = function(page) {
    const indFilter = document.getElementById('drawer-filter-industry')?.value || document.getElementById('filter-industry')?.value || 'ALL';
    const prioFilter = document.getElementById('drawer-filter-priority')?.value || document.getElementById('filter-priority')?.value || 'ALL';
    const statFilter = document.getElementById('drawer-filter-status')?.value || document.getElementById('filter-status')?.value || 'ALL';

    let filtered = verifRawList.filter(item => {
        if (activeVerifTab === 'PENDING' && item.status !== 'PENDING' && item.status !== 'PENDING_REVIEW') return false;
        if (activeVerifTab === 'UNDER_REVIEW' && item.status !== 'UNDER_REVIEW') return false;
        if (activeVerifTab === 'CHANGES_REQUESTED' && item.status !== 'CHANGES_REQUESTED') return false;
        if (activeVerifTab === 'APPROVED' && item.status !== 'APPROVED' && item.status !== 'VERIFIED') return false;
        if (activeVerifTab === 'REJECTED' && item.status !== 'REJECTED') return false;

        if (indFilter !== 'ALL' && item.industry !== indFilter) return false;
        if (prioFilter !== 'ALL' && (item.priority || 'NORMAL').toUpperCase() !== prioFilter) return false;
        if (statFilter !== 'ALL' && !item.status.includes(statFilter)) return false;

        if (activeSearchQuery) {
            const matchName = (item.companyName || '').toLowerCase().includes(activeSearchQuery);
            const matchId = (item.id || '').toLowerCase().includes(activeSearchQuery);
            const matchDomain = (item.domain || '').toLowerCase().includes(activeSearchQuery);
            if (!matchName && !matchId && !matchDomain) return false;
        }

        return true;
    });

    const totalPages = Math.max(1, Math.ceil(filtered.length / verifPageSize));
    if (page < 1 || page > totalPages) return;
    verifCurrentPage = page;
    renderVerifTable();
};

window.changePageSize = function(sz) {
    verifPageSize = parseInt(sz, 10) || 10;
    verifCurrentPage = 1;
    renderVerifTable();
};

function renderVerifPagination(totalPages, totalItems) {
    const controls = document.getElementById('verif-pagination-controls') || document.querySelector('.sa-pagination-controls');
    if (!controls) return;

    if (totalItems === 0) {
        controls.innerHTML = `
            <button class="sa-page-btn" disabled>&lt;</button>
            <button class="sa-page-btn active">1</button>
            <button class="sa-page-btn" disabled>&gt;</button>
            <select class="sa-select-filter" style="margin-left: 0.5rem; padding-right: 1.5rem;" onchange="changePageSize(this.value)">
                <option value="10" ${verifPageSize === 10 ? 'selected' : ''}>10 per page</option>
                <option value="20" ${verifPageSize === 20 ? 'selected' : ''}>20 per page</option>
                <option value="50" ${verifPageSize === 50 ? 'selected' : ''}>50 per page</option>
            </select>
        `;
        return;
    }

    let buttonsHtml = '';

    // Prev Button
    buttonsHtml += `<button class="sa-page-btn" ${verifCurrentPage === 1 ? 'disabled' : ''} onclick="goToVerifPage(${verifCurrentPage - 1})" title="Previous Page">&lt;</button>`;

    // Page numbers
    let pages = [];
    if (totalPages <= 7) {
        for (let i = 1; i <= totalPages; i++) pages.push(i);
    } else {
        pages.push(1);
        if (verifCurrentPage > 3) pages.push('...');

        let start = Math.max(2, verifCurrentPage - 1);
        let end = Math.min(totalPages - 1, verifCurrentPage + 1);

        if (verifCurrentPage <= 3) {
            end = 4;
        } else if (verifCurrentPage >= totalPages - 2) {
            start = totalPages - 3;
        }

        for (let i = start; i <= end; i++) pages.push(i);

        if (verifCurrentPage < totalPages - 2) pages.push('...');
        pages.push(totalPages);
    }

    pages.forEach(p => {
        if (p === '...') {
            buttonsHtml += `<span style="font-size:0.75rem; color:#94A3B8; padding:0 2px;">...</span>`;
        } else {
            buttonsHtml += `<button class="sa-page-btn ${p === verifCurrentPage ? 'active' : ''}" onclick="goToVerifPage(${p})">${p}</button>`;
        }
    });

    // Next Button
    buttonsHtml += `<button class="sa-page-btn" ${verifCurrentPage === totalPages ? 'disabled' : ''} onclick="goToVerifPage(${verifCurrentPage + 1})" title="Next Page">&gt;</button>`;

    // Page Size Select
    buttonsHtml += `
        <select class="sa-select-filter" style="margin-left: 0.5rem; padding-right: 1.5rem;" onchange="changePageSize(this.value)">
            <option value="10" ${verifPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${verifPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${verifPageSize === 50 ? 'selected' : ''}>50 per page</option>
            <option value="100" ${verifPageSize === 100 ? 'selected' : ''}>100 per page</option>
        </select>
    `;

    controls.innerHTML = buttonsHtml;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/* ==========================================================================
   MODULE 20: SLA & ESCALATION MANAGEMENT HANDLERS
   ========================================================================== */

function renderSlaBadgeHtml(item) {
    const slaStatus = (item.slaStatus || 'ON_TRACK').toUpperCase();
    const escalationLevel = item.escalationLevel && item.escalationLevel !== 'NONE' ? item.escalationLevel : null;
    let badgeClass = 'badge-sla-ontrack';
    let label = 'On Track';
    let icon = '⏱';

    if (slaStatus === 'APPROACHING_DEADLINE') {
        badgeClass = 'badge-sla-warning';
        label = item.slaRemainingFormatted ? `Due in ${item.slaRemainingFormatted}` : 'Due Soon';
        icon = '⚠️';
    } else if (slaStatus === 'OVERDUE') {
        badgeClass = 'badge-sla-overdue';
        label = item.slaOverdueFormatted ? `${item.slaOverdueFormatted} Overdue` : 'Overdue';
        icon = '🔥';
    } else if (slaStatus === 'ESCALATED' || escalationLevel) {
        badgeClass = 'badge-sla-escalated';
        label = escalationLevel ? `Escalated (${escalationLevel})` : 'Escalated';
        icon = '⚡';
    } else if (slaStatus === 'PAUSED') {
        badgeClass = 'badge-sla-paused';
        label = 'SLA Paused';
        icon = '⏸';
    } else if (slaStatus === 'COMPLETED') {
        return `<span class="badge-sla badge-sla-ontrack" title="Completed within SLA">✓ SLA Met</span>`;
    }

    const titleText = item.slaDeadline ? `Deadline: ${new Date(item.slaDeadline).toLocaleString()}` : 'SLA Managed';
    return `<span class="badge-sla ${badgeClass}" title="${titleText}">${icon} ${label}</span>`;
}

window.filterBySla = function(slaStatus) {
    activeSlaFilter = slaStatus;
    document.querySelectorAll('.sla-filter-pill').forEach(btn => btn.classList.remove('active'));
    const targetMap = {
        'ALL': 'sla-pill-all',
        'ON_TRACK': 'sla-pill-ontrack',
        'APPROACHING_DEADLINE': 'sla-pill-approaching',
        'OVERDUE': 'sla-pill-overdue',
        'ESCALATED': 'sla-pill-escalated'
    };
    const pillId = targetMap[slaStatus];
    if (pillId) {
        const el = document.getElementById(pillId);
        if (el) el.classList.add('active');
    }
    applyVerifFilters();
};

async function loadSlaSummary() {
    try {
        if (!window.VerificationAPI || typeof window.VerificationAPI.fetchSlaDashboard !== 'function') return;
        const summary = await window.VerificationAPI.fetchSlaDashboard();
        if (!summary) return;

        const elOnTrack = document.getElementById('sla-badge-ontrack');
        const elApproaching = document.getElementById('sla-badge-approaching');
        const elOverdue = document.getElementById('sla-badge-overdue');
        const elEscalated = document.getElementById('sla-badge-escalated');

        if (elOnTrack) elOnTrack.textContent = summary.onTrackCount || 0;
        if (elApproaching) elApproaching.textContent = summary.approachingDeadlineCount || 0;
        if (elOverdue) elOverdue.textContent = summary.overdueCount || 0;
        if (elEscalated) elEscalated.textContent = summary.escalatedCount || 0;

        if (Array.isArray(summary.activeTrackers)) {
            summary.activeTrackers.forEach(tracker => {
                const item = verifRawList.find(x => x.id === tracker.caseNumber || String(x.companyId) === String(tracker.companyId) || String(x.rawId) === String(tracker.companyId));
                if (item) {
                    item.slaStatus = tracker.slaStatus;
                    item.escalationLevel = tracker.escalationLevel;
                    item.slaDeadline = tracker.deadline;
                    item.slaRemainingFormatted = tracker.remainingTimeFormatted;
                    item.slaOverdueFormatted = tracker.overdueTimeFormatted;
                    item.slaPolicyName = tracker.policyName;
                }
            });
        }
    } catch (e) {
        console.warn('Failed to load SLA dashboard summary:', e);
    }
}

window.openManualEscalateModal = async function(caseId) {
    closeAllPopoverMenus();
    activeEscalateCaseId = caseId;

    const modal = document.getElementById('modal-manual-escalate');
    const summaryBox = document.getElementById('escalate-modal-case-summary');
    const reasonInput = document.getElementById('escalate-reason-input');
    const reviewerSelect = document.getElementById('escalate-reviewer-select');

    if (reasonInput) reasonInput.value = '';

    const item = verifRawList.find(x => x.id === caseId);
    if (summaryBox) {
        summaryBox.innerHTML = `
            <strong>Target Case:</strong> ${escapeHtml(caseId)} (${escapeHtml(item?.companyName || 'Enterprise')})<br>
            <strong>Current Status:</strong> ${escapeHtml(item?.status || 'UNDER_REVIEW')} | 
            <strong>SLA State:</strong> ${escapeHtml(item?.slaStatus || 'ON_TRACK')}
        `;
    }

    if (reviewerSelect && window.VerificationAPI && typeof window.VerificationAPI.fetchReviewers === 'function') {
        try {
            const reviewers = await window.VerificationAPI.fetchReviewers();
            reviewerSelect.innerHTML = `<option value="">Keep current reviewer (${escapeHtml(item?.reviewer || 'Unassigned')})</option>`;
            if (Array.isArray(reviewers)) {
                reviewers.forEach(r => {
                    reviewerSelect.innerHTML += `<option value="${r.id}">${escapeHtml(r.name || r.fullName || r.username)} (${escapeHtml(r.role || 'Reviewer')})</option>`;
                });
            }
        } catch (e) {
            console.warn('Could not load reviewer list for escalation:', e);
        }
    }

    if (modal) modal.style.display = 'flex';
};

window.closeManualEscalateModal = function() {
    const modal = document.getElementById('modal-manual-escalate');
    if (modal) modal.style.display = 'none';
    activeEscalateCaseId = null;
};

window.submitManualEscalation = async function() {
    if (!activeEscalateCaseId) return;
    const reasonInput = document.getElementById('escalate-reason-input');
    const reviewerSelect = document.getElementById('escalate-reviewer-select');
    const btn = document.getElementById('btn-submit-manual-escalate');

    const reason = (reasonInput?.value || '').trim();
    if (!reason) {
        alert('Please provide a valid operational reason for manual escalation.');
        reasonInput?.focus();
        return;
    }

    const payload = {
        reason: reason,
        newReviewerId: reviewerSelect?.value ? parseInt(reviewerSelect.value, 10) : null
    };

    try {
        if (btn) { btn.disabled = true; btn.textContent = 'Escalating...'; }
        if (window.VerificationAPI && typeof window.VerificationAPI.manualEscalateCase === 'function') {
            await window.VerificationAPI.manualEscalateCase(activeEscalateCaseId, payload);
        }
        alert(`Verification case ${activeEscalateCaseId} escalated successfully.`);
        closeManualEscalateModal();
        const item = verifRawList.find(x => x.id === activeEscalateCaseId);
        if (item) {
            item.slaStatus = 'ESCALATED';
            item.escalationLevel = 'LEVEL_1';
            if (reviewerSelect?.value) {
                const opt = reviewerSelect.options[reviewerSelect.selectedIndex];
                item.reviewer = opt ? opt.text : item.reviewer;
            }
        }
        await loadSlaSummary();
        renderVerifTable();
    } catch (err) {
        alert('Failed to escalate case: ' + (err.message || err));
    } finally {
        if (btn) { btn.disabled = false; btn.textContent = 'Confirm Escalation'; }
    }
};

window.openSlaHistoryModal = async function(caseId) {
    closeAllPopoverMenus();
    const modal = document.getElementById('modal-sla-history');
    const title = document.getElementById('sla-history-title');
    const content = document.getElementById('sla-history-content');

    if (title) title.textContent = `SLA Timeline & Escalation History — ${caseId}`;
    if (content) content.innerHTML = '<div style="text-align:center; padding: 2rem; color:#64748B;">Loading SLA history...</div>';
    if (modal) modal.style.display = 'flex';

    try {
        let history = [];
        let slaDetail = null;
        if (window.VerificationAPI) {
            if (typeof window.VerificationAPI.fetchEscalationHistory === 'function') {
                history = await window.VerificationAPI.fetchEscalationHistory(caseId);
            }
            if (typeof window.VerificationAPI.fetchCaseSla === 'function') {
                slaDetail = await window.VerificationAPI.fetchCaseSla(caseId).catch(() => null);
            }
        }

        let html = '';
        if (slaDetail) {
            html += `
                <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 12px 16px; margin-bottom: 1.25rem;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                        <span style="font-weight: 700; color: #0F172A; font-size: 0.92rem;">Active SLA Policy: ${escapeHtml(slaDetail.policyName || 'Standard')}</span>
                        <span class="badge-sla ${slaDetail.slaStatus === 'OVERDUE' ? 'badge-sla-overdue' : slaDetail.slaStatus === 'ESCALATED' ? 'badge-sla-escalated' : 'badge-sla-ontrack'}">${escapeHtml(slaDetail.slaStatus)}</span>
                    </div>
                    <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 8px; font-size: 0.8rem; color: #475569;">
                        <div><strong>Deadline:</strong> ${slaDetail.deadline ? new Date(slaDetail.deadline).toLocaleString() : 'N/A'}</div>
                        <div><strong>Escalation Level:</strong> ${escapeHtml(slaDetail.escalationLevel || 'NONE')}</div>
                        <div><strong>Remaining:</strong> ${escapeHtml(slaDetail.remainingTimeFormatted || 'N/A')}</div>
                        <div><strong>Overdue:</strong> ${escapeHtml(slaDetail.overdueTimeFormatted || '0m')}</div>
                    </div>
                </div>
            `;
        }

        if (Array.isArray(history) && history.length > 0) {
            html += '<div style="position: relative; padding-left: 20px; border-left: 2px solid #E2E8F0;">';
            history.forEach(h => {
                const dateStr = h.createdAt ? new Date(h.createdAt).toLocaleString() : 'Timestamp unavailable';
                const isManual = h.triggerType === 'MANUAL';
                html += `
                    <div style="margin-bottom: 1.25rem; position: relative;">
                        <div style="position: absolute; left: -27px; top: 2px; width: 12px; height: 12px; border-radius: 50%; background: ${isManual ? '#9333EA' : '#DC2626'}; border: 2px solid #FFF;"></div>
                        <div style="font-size: 0.78rem; color: #64748B;">${dateStr} • <span style="font-weight:600; color:${isManual ? '#9333EA' : '#DC2626'}">${h.triggerType} ${h.escalationLevel}</span></div>
                        <div style="font-size: 0.88rem; font-weight: 600; color: #0F172A; margin: 2px 0;">Reason: ${escapeHtml(h.reason || 'SLA breached')}</div>
                        <div style="font-size: 0.8rem; color: #475569;">
                            Action: <strong>${escapeHtml(h.actionTaken || 'NOTIFIED')}</strong> | Actor: <strong>${escapeHtml(h.actorUsername || 'SYSTEM')}</strong>
                            ${h.previousReviewerName ? ` | Reassigned from: <em>${escapeHtml(h.previousReviewerName)}</em> to: <em>${escapeHtml(h.newReviewerName || 'Unassigned')}</em>` : ''}
                        </div>
                    </div>
                `;
            });
            html += '</div>';
        } else {
            html += '<div style="text-align: center; padding: 1.5rem; color: #64748B;">No escalations recorded for this verification case. Case is progressing normally.</div>';
        }

        if (content) content.innerHTML = html;
    } catch (err) {
        if (content) content.innerHTML = `<div style="text-align:center; padding: 2rem; color:#DC2626;">Failed to load SLA history: ${escapeHtml(err.message || String(err))}</div>`;
    }
};

window.closeSlaHistoryModal = function() {
    const modal = document.getElementById('modal-sla-history');
    if (modal) modal.style.display = 'none';
};

window.runSlaEvaluationNow = async function() {
    try {
        if (window.VerificationAPI && typeof window.VerificationAPI.triggerEvaluateSlaNow === 'function') {
            const res = await window.VerificationAPI.triggerEvaluateSlaNow();
            alert(`SLA evaluation complete.\nEvaluated: ${res.scannedCount || 0} active trackers.\nReminders Sent: ${res.remindersSent || 0}\nEscalations: ${res.escalationsTriggered || 0}`);
            await loadSlaSummary();
            renderVerifTable();
        }
    } catch (err) {
        alert('Failed to evaluate SLA: ' + (err.message || err));
    }
};

// ============================================================
// MODULE 21: DUPLICATE INVESTIGATION & CONFLICT RESOLUTION
// ============================================================
let duplicateInvestigationsList = [];
let activeDuplicateInvestigationId = null;

async function loadDuplicateSummary() {
    try {
        if (window.VerificationAPI && typeof window.VerificationAPI.fetchDuplicateInvestigations === 'function') {
            const data = await window.VerificationAPI.fetchDuplicateInvestigations({ size: 100 });
            duplicateInvestigationsList = data.content || (Array.isArray(data) ? data : []);
            const badge = document.getElementById('dup-count-badge');
            if (badge) badge.textContent = data.totalElements != null ? data.totalElements : duplicateInvestigationsList.length;
        }
    } catch (e) {
        console.warn('Could not load duplicate investigations summary:', e);
    }
}

async function renderDuplicateInvestigationsTable() {
    const tbody = document.getElementById('verif-table-body');
    const infoEl = document.getElementById('verif-pagination-info');
    if (!tbody) return;

    await loadDuplicateSummary();

    if (duplicateInvestigationsList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 2.5rem; color:#64748B;">No potential duplicate company applications detected.</td></tr>`;
        if (infoEl) infoEl.textContent = `Showing 0 duplicate investigations`;
        return;
    }

    if (infoEl) infoEl.textContent = `Showing ${duplicateInvestigationsList.length} duplicate investigations`;

    tbody.innerHTML = duplicateInvestigationsList.map(inv => {
        let confBg = '#EFF6FF';
        let confColor = '#1D4ED8';
        if (inv.confidence === 'EXACT_IDENTIFIER_MATCH' || inv.confidence === 'EXACT_ACTIVE_CASE_MATCH') {
            confBg = '#FEF2F2'; confColor = '#DC2626';
        } else if (inv.confidence === 'STRONG_MATCH') {
            confBg = '#FFFBEB'; confColor = '#D97706';
        }

        let stBg = '#F1F5F9';
        let stColor = '#475569';
        if (inv.status === 'DETECTED') {
            stBg = '#FEF3C7'; stColor = '#B45309';
        } else if (inv.status === 'CONFIRMED_DUPLICATE') {
            stBg = '#FEE2E2'; stColor = '#991B1B';
        } else if (inv.status === 'NOT_A_DUPLICATE' || inv.status === 'RESOLVED') {
            stBg = '#DCFCE7'; stColor = '#15803D';
        }

        return `
            <tr>
                <td style="padding: 12px 16px; font-weight: 600; color: #0F172A;">
                    ${escapeHtml(inv.investigationNumber)}
                </td>
                <td style="padding: 12px 16px;">
                    <div style="font-weight: 600; color: #0284C7;">${escapeHtml(inv.candidateCompanyName)}</div>
                    <div style="font-size: 0.75rem; color: #64748B;">Case: ${escapeHtml(inv.caseNumber || 'N/A')}</div>
                </td>
                <td style="padding: 12px 16px;">
                    <div style="font-weight: 600; color: #334155;">${escapeHtml(inv.matchedCompanyName)}</div>
                    <div style="font-size: 0.75rem; color: #64748B;">ID: #${inv.matchedCompanyId}</div>
                </td>
                <td style="padding: 12px 16px;">
                    <span style="background:${confBg}; color:${confColor}; padding:3px 8px; border-radius:4px; font-size:0.75rem; font-weight:600;">
                        ${escapeHtml((inv.confidence || '').replace(/_/g, ' '))}
                    </span>
                </td>
                <td style="padding: 12px 16px;">
                    <div style="display:flex; align-items:center; gap:6px;">
                        <span style="font-weight: 700; color: #2563EB;">${Math.round(inv.matchScore || 0)}%</span>
                        <span style="font-size: 0.75rem; color: #64748B;">(${escapeHtml(inv.matchedIdentifiers || 'Signals')})</span>
                    </div>
                </td>
                <td style="padding: 12px 16px;">
                    <span style="background:${stBg}; color:${stColor}; padding:3px 8px; border-radius:4px; font-size:0.75rem; font-weight:600;">
                        ${escapeHtml((inv.status || '').replace(/_/g, ' '))}
                    </span>
                </td>
                <td style="padding: 12px 16px; font-size: 0.8rem; color: #64748B;">
                    ${inv.assignedReviewerEmail ? escapeHtml(inv.assignedReviewerEmail) : '<span style="font-style:italic;">Unassigned</span>'}
                </td>
                <td style="padding: 12px 16px; text-align: right;">
                    <button class="sa-vc-btn primary" style="padding: 6px 12px; font-size: 0.8rem;" onclick="openDuplicateModal(${inv.id})">
                        Investigate & Resolve
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

window.openDuplicateModal = async function(id) {
    activeDuplicateInvestigationId = id;
    const modal = document.getElementById('modal-duplicate-investigation');
    if (!modal) return;
    modal.style.display = 'flex';

    try {
        const detail = await window.VerificationAPI.fetchDuplicateInvestigationDetails(id);
        document.getElementById('dup-modal-title').textContent = `Investigation ${detail.investigationNumber}`;
        document.getElementById('dup-modal-subtitle').textContent = `Opened on ${new Date(detail.createdAt).toLocaleDateString()}`;

        const confBadge = document.getElementById('dup-modal-confidence-badge');
        if (confBadge) {
            confBadge.textContent = (detail.confidence || '').replace(/_/g, ' ');
            confBadge.style.background = (detail.confidence || '').includes('EXACT') ? '#FEE2E2' : '#FEF3C7';
            confBadge.style.color = (detail.confidence || '').includes('EXACT') ? '#991B1B' : '#92400E';
        }

        const stBadge = document.getElementById('dup-modal-status-badge');
        if (stBadge) {
            stBadge.textContent = (detail.status || '').replace(/_/g, ' ');
            stBadge.style.background = '#EFF6FF';
            stBadge.style.color = '#1D4ED8';
        }

        document.getElementById('dup-modal-score').textContent = `${Math.round(detail.matchScore || 0)}%`;
        document.getElementById('dup-modal-score-bar').style.width = `${Math.min(100, Math.round(detail.matchScore || 0))}%`;

        const reasonsList = document.getElementById('dup-modal-reasons-list');
        if (reasonsList) {
            reasonsList.innerHTML = (detail.matchReasons && detail.matchReasons.length > 0)
                ? detail.matchReasons.map(r => `<div>• ${escapeHtml(r)}</div>`).join('')
                : `<div>• Match signals detected across business identifiers and names</div>`;
        }

        // Candidate details
        document.getElementById('dup-cand-name').textContent = detail.candidateCompanyName || '—';
        document.getElementById('dup-cand-legal').textContent = detail.candidateLegalName || '—';
        document.getElementById('dup-cand-domain').textContent = detail.candidateDomain || '—';
        document.getElementById('dup-cand-regno').textContent = detail.candidateRegistrationNo || '—';
        document.getElementById('dup-cand-taxid').textContent = detail.candidateTaxId || '—';
        document.getElementById('dup-cand-location').textContent = [detail.candidateCity, detail.candidateCountry].filter(Boolean).join(', ') || '—';
        document.getElementById('dup-cand-email').textContent = detail.candidateOwnerEmail || '—';
        document.getElementById('dup-cand-case-tag').textContent = detail.candidateCaseNumber ? `(${detail.candidateCaseNumber})` : '';

        // Matched details
        document.getElementById('dup-match-name').textContent = detail.matchedCompanyName || '—';
        document.getElementById('dup-match-legal').textContent = detail.matchedLegalName || '—';
        document.getElementById('dup-match-domain').textContent = detail.matchedDomain || '—';
        document.getElementById('dup-match-regno').textContent = detail.matchedRegistrationNo || '—';
        document.getElementById('dup-match-taxid').textContent = detail.matchedTaxId || '—';
        document.getElementById('dup-match-location').textContent = [detail.matchedCity, detail.matchedCountry].filter(Boolean).join(', ') || '—';
        document.getElementById('dup-match-status').textContent = detail.matchedVerificationStatus || detail.matchedCompanyStatus || '—';
        document.getElementById('dup-match-case-tag').textContent = detail.matchedCaseNumber ? `(${detail.matchedCaseNumber})` : '';

        // Action options
        const actionSelect = document.getElementById('dup-resolution-action');
        if (actionSelect && detail.permittedActions && detail.permittedActions.length > 0) {
            actionSelect.innerHTML = detail.permittedActions.map(a => {
                const label = a.replace(/_/g, ' ');
                return `<option value="${a}">${label}</option>`;
            }).join('');
        }

        document.getElementById('dup-resolution-notes').value = '';
    } catch (err) {
        alert('Failed to load investigation details: ' + (err.message || err));
        closeDuplicateModal();
    }
};

window.closeDuplicateModal = function() {
    const modal = document.getElementById('modal-duplicate-investigation');
    if (modal) modal.style.display = 'none';
    activeDuplicateInvestigationId = null;
};

window.submitDuplicateResolution = async function() {
    if (!activeDuplicateInvestigationId) return;
    const action = document.getElementById('dup-resolution-action')?.value;
    const notes = document.getElementById('dup-resolution-notes')?.value?.trim();
    const targetCaseIdVal = document.getElementById('dup-target-case-id')?.value?.trim();

    if (!notes || notes.length < 5) {
        alert('Please provide detailed justification notes (minimum 5 characters) for compliance audit history.');
        return;
    }

    const payload = {
        action: action,
        notes: notes,
        targetCaseId: targetCaseIdVal ? parseInt(targetCaseIdVal, 10) : null
    };

    const idempotencyKey = `dup-resolve-${activeDuplicateInvestigationId}-${Date.now()}`;
    const btn = document.getElementById('btn-submit-dup-resolve');
    if (btn) {
        btn.disabled = true;
        btn.textContent = 'Recording Resolution...';
    }

    try {
        const res = await window.VerificationAPI.resolveDuplicateInvestigation(activeDuplicateInvestigationId, payload, idempotencyKey);
        alert(`Resolution recorded successfully: ${res.message || 'Status updated to ' + res.newStatus}`);
        closeDuplicateModal();
        if (activeVerifTab === 'DUPLICATES') {
            await renderDuplicateInvestigationsTable();
        } else {
            await loadQueue();
        }
    } catch (err) {
        alert('Failed to record resolution: ' + (err.message || err));
    } finally {
        if (btn) {
            btn.disabled = false;
            btn.textContent = 'Confirm Resolution';
        }
    }
};

document.getElementById('dup-resolution-action')?.addEventListener('change', (e) => {
    const linkGroup = document.getElementById('dup-link-case-group');
    if (linkGroup) {
        linkGroup.style.display = e.target.value === 'LINK_TO_EXISTING_CASE' ? 'block' : 'none';
    }
});
