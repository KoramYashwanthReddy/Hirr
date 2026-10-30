/**
 * HYRR Super Admin - Applications Directory Script
 * Feature: static/app/superadmin/applications/
 */

let allAppsList = [];
let filteredAppsList = [];
let appStatusChartInstance = null;
let appCurrentPage = 1;
let appPageSize = 10;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderAppStatsGrid();
    initAppStatusChart();
    bindEvents();
    await loadApplications();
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

function renderAppStatsGrid() {
    const grid = document.getElementById('app-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Applications -->
        <div class="sa-app-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Applications</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-tot-apps">3,482</div>
            <div class="sa-stat-trend up">
                <span>↑ 18%</span>
                <span class="sa-trend-sub">+534 this month</span>
            </div>
        </div>

        <!-- 2. In Review -->
        <div class="sa-app-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square orange">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                    </div>
                    <span class="sa-stat-label">In Review</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-in-rev">1,120</div>
            <div class="sa-stat-trend up">
                <span>↑ 12%</span>
                <span class="sa-trend-sub">+120 this month</span>
            </div>
        </div>

        <!-- 3. Interview -->
        <div class="sa-app-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square green">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    </div>
                    <span class="sa-stat-label">Interview</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-interview">986</div>
            <div class="sa-stat-trend up">
                <span>↑ 28%</span>
                <span class="sa-trend-sub">+215 this month</span>
            </div>
        </div>

        <!-- 4. Offers -->
        <div class="sa-app-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    </div>
                    <span class="sa-stat-label">Offers</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-offers">342</div>
            <div class="sa-stat-trend up">
                <span>↑ 16%</span>
                <span class="sa-trend-sub">+48 this month</span>
            </div>
        </div>
    `;
}

async function loadApplications() {
    const defaultApps = [
        { id: 1, candidateName: 'Alice Walker', candidateEmail: 'alice.walker@email.com', initials: 'AW', jobTitle: 'Senior Java Backend Engineer', company: 'Acme Tech', companyInitial: 'A', companyBg: '#0F172A', status: 'IN_REVIEW', appliedDate: '10/03/2026' },
        { id: 2, candidateName: 'Bob Miller', candidateEmail: 'bob.miller@email.com', initials: 'BM', jobTitle: 'Lead Product Manager', company: 'Global Logistics', companyInitial: 'G', companyBg: '#1E3A8A', status: 'INTERVIEW', appliedDate: '12/03/2026' },
        { id: 3, candidateName: 'Charlie Davis', candidateEmail: 'charlie.davis@email.com', initials: 'CD', jobTitle: 'DevOps Architect', company: 'Starlight Financial', companyInitial: 'S', companyBg: '#2563EB', status: 'OFFER', appliedDate: '01/03/2026' },
        { id: 4, candidateName: 'Sophia Patel', candidateEmail: 'sophia.patel@email.com', initials: 'SP', jobTitle: 'Frontend Developer', company: 'NextGen Solutions', companyInitial: 'N', companyBg: '#7C3AED', status: 'IN_REVIEW', appliedDate: '28/02/2026' },
        { id: 5, candidateName: 'Rohan Jain', candidateEmail: 'rohan.jain@email.com', initials: 'RJ', jobTitle: 'Data Analyst', company: 'Bright Minds', companyInitial: 'B', companyBg: '#475569', status: 'INTERVIEW', appliedDate: '25/02/2026' },
        { id: 6, candidateName: 'Neha Thomas', candidateEmail: 'neha.thomas@email.com', initials: 'NT', jobTitle: 'UI/UX Designer', company: 'CloudMatrix', companyInitial: 'C', companyBg: '#64748B', status: 'REJECTED', appliedDate: '22/02/2026' },
        { id: 7, candidateName: 'Vikram Kumar', candidateEmail: 'vikram.kumar@email.com', initials: 'VK', jobTitle: 'QA Engineer', company: 'GreenEnergy', companyInitial: 'G', companyBg: '#059669', status: 'OFFER', appliedDate: '20/02/2026' },
        { id: 8, candidateName: 'Priya Singh', candidateEmail: 'priya.singh@email.com', initials: 'PS', jobTitle: 'Product Designer', company: 'UrbanBuild Infra', companyInitial: 'U', companyBg: '#DC2626', status: 'IN_REVIEW', appliedDate: '18/02/2026' },
        { id: 9, candidateName: 'Arjun Mehta', candidateEmail: 'arjun.mehta@email.com', initials: 'AM', jobTitle: 'Machine Learning Engineer', company: 'DataNest', companyInitial: 'D', companyBg: '#1D4ED8', status: 'INTERVIEW', appliedDate: '15/02/2026' },
        { id: 10, candidateName: 'Karan Lal', candidateEmail: 'karan.lal@email.com', initials: 'KL', jobTitle: 'Business Analyst', company: 'TalentBridge', companyInitial: 'T', companyBg: '#2563EB', status: 'OFFER', appliedDate: '12/02/2026' },
        { id: 11, candidateName: 'Maya Sharma', candidateEmail: 'maya.sharma@email.com', initials: 'MS', jobTitle: 'Senior Java Backend Engineer', company: 'Acme Tech', companyInitial: 'A', companyBg: '#0F172A', status: 'IN_REVIEW', appliedDate: '11/02/2026' },
        { id: 12, candidateName: 'David Kim', candidateEmail: 'david.kim@email.com', initials: 'DK', jobTitle: 'Lead Product Manager', company: 'Global Logistics', companyInitial: 'G', companyBg: '#1E3A8A', status: 'INTERVIEW', appliedDate: '10/02/2026' },
        { id: 13, candidateName: 'Elena Rostova', candidateEmail: 'elena.rostova@email.com', initials: 'ER', jobTitle: 'DevOps Architect', company: 'Starlight Financial', companyInitial: 'S', companyBg: '#2563EB', status: 'WITHDRAWN', appliedDate: '08/02/2026' },
        { id: 14, candidateName: 'Frank Wright', candidateEmail: 'frank.wright@email.com', initials: 'FW', jobTitle: 'Frontend Developer', company: 'NextGen Solutions', companyInitial: 'N', companyBg: '#7C3AED', status: 'REJECTED', appliedDate: '05/02/2026' },
        { id: 15, candidateName: 'Grace Hopper', candidateEmail: 'grace.hopper@email.com', initials: 'GH', jobTitle: 'Data Analyst', company: 'Bright Minds', companyInitial: 'B', companyBg: '#475569', status: 'INTERVIEW', appliedDate: '03/02/2026' },
        { id: 16, candidateName: 'Henry Zhang', candidateEmail: 'henry.zhang@email.com', initials: 'HZ', jobTitle: 'UI/UX Designer', company: 'CloudMatrix', companyInitial: 'C', companyBg: '#64748B', status: 'OFFER', appliedDate: '01/02/2026' },
        { id: 17, candidateName: 'Irene Adler', candidateEmail: 'irene.adler@email.com', initials: 'IA', jobTitle: 'QA Engineer', company: 'GreenEnergy', companyInitial: 'G', companyBg: '#059669', status: 'IN_REVIEW', appliedDate: '28/01/2026' },
        { id: 18, candidateName: 'Jack Vance', candidateEmail: 'jack.vance@email.com', initials: 'JV', jobTitle: 'Product Designer', company: 'UrbanBuild Infra', companyInitial: 'U', companyBg: '#DC2626', status: 'INTERVIEW', appliedDate: '25/01/2026' },
        { id: 19, candidateName: 'Kavita Rao', candidateEmail: 'kavita.rao@email.com', initials: 'KR', jobTitle: 'Machine Learning Engineer', company: 'DataNest', companyInitial: 'D', companyBg: '#1D4ED8', status: 'OFFER', appliedDate: '22/01/2026' },
        { id: 20, candidateName: 'Liam O\'Connor', candidateEmail: 'liam.oconnor@email.com', initials: 'LO', jobTitle: 'Business Analyst', company: 'TalentBridge', companyInitial: 'T', companyBg: '#2563EB', status: 'REJECTED', appliedDate: '20/01/2026' },
        { id: 21, candidateName: 'Nadia Ali', candidateEmail: 'nadia.ali@email.com', initials: 'NA', jobTitle: 'Senior Java Backend Engineer', company: 'Acme Tech', companyInitial: 'A', companyBg: '#0F172A', status: 'IN_REVIEW', appliedDate: '18/01/2026' },
        { id: 22, candidateName: 'Oliver Twist', candidateEmail: 'oliver.twist@email.com', initials: 'OT', jobTitle: 'Frontend Developer', company: 'NextGen Solutions', companyInitial: 'N', companyBg: '#7C3AED', status: 'INTERVIEW', appliedDate: '15/01/2026' },
        { id: 23, candidateName: 'Penny Chen', candidateEmail: 'penny.chen@email.com', initials: 'PC', jobTitle: 'Lead Product Manager', company: 'Global Logistics', companyInitial: 'G', companyBg: '#1E3A8A', status: 'OFFER', appliedDate: '12/01/2026' },
        { id: 24, candidateName: 'Quentin Tarantino', candidateEmail: 'quentin.t@email.com', initials: 'QT', jobTitle: 'DevOps Architect', company: 'Starlight Financial', companyInitial: 'S', companyBg: '#2563EB', status: 'IN_REVIEW', appliedDate: '10/01/2026' },
        { id: 25, candidateName: 'Rachel Green', candidateEmail: 'rachel.green@email.com', initials: 'RG', jobTitle: 'UI/UX Designer', company: 'CloudMatrix', companyInitial: 'C', companyBg: '#64748B', status: 'INTERVIEW', appliedDate: '08/01/2026' }
    ];

    try {
        let apiAppsRes = null;
        if (window.ApplicationsAPI && typeof window.ApplicationsAPI.fetchApplications === 'function') {
            apiAppsRes = await window.ApplicationsAPI.fetchApplications({ page: 0, size: 100 });
        }
        let apiApps = apiAppsRes?.list || apiAppsRes;
        if (!Array.isArray(apiApps) && window.superAdminApi && typeof window.superAdminApi.getApplications === 'function') {
            const res = await window.superAdminApi.getApplications(0, 100);
            apiApps = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiApps) && apiApps.length > 0) {
            allAppsList = apiApps.map((a, idx) => ({
                id: a.id || (idx + 1),
                candidateName: a.candidateName || a.candidate || `Candidate #${a.id}`,
                candidateEmail: a.candidateEmail || a.email || `${(a.candidateName || 'user').toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`,
                initials: getInitials(a.candidateName || 'Candidate'),
                jobTitle: a.jobTitle || a.title || 'Senior Software Engineer',
                company: a.companyName || a.company || 'Acme Tech',
                companyInitial: (a.companyName || 'A').charAt(0).toUpperCase(),
                companyBg: ['#0F172A', '#1E3A8A', '#2563EB', '#7C3AED', '#475569'][idx % 5],
                status: a.status || (idx % 2 === 0 ? 'IN_REVIEW' : 'INTERVIEW'),
                appliedDate: a.appliedAt ? formatShortDate(a.appliedAt) : '10/03/2026'
            }));
        } else {
            allAppsList = defaultApps;
        }
    } catch (e) {
        console.warn('API fetch applications notice:', e);
        allAppsList = defaultApps;
    }

    updateAppMetricsAndWidgets();
    applyFilters();
}

function updateAppMetricsAndWidgets() {
    const totalCount = allAppsList.length;
    const inReviewCount = allAppsList.filter(a => (a.status || '').toUpperCase().includes('REVIEW')).length;
    const interviewCount = allAppsList.filter(a => (a.status || '').toUpperCase().includes('INTERVIEW')).length;
    const offerCount = allAppsList.filter(a => (a.status || '').toUpperCase().includes('OFFER')).length;
    const rejectedCount = allAppsList.filter(a => (a.status || '').toUpperCase().includes('REJECT')).length;
    const withdrawnCount = allAppsList.filter(a => (a.status || '').toUpperCase().includes('WITHDRAW')).length;

    const totEl = document.getElementById('stat-val-tot-apps');
    const inRevEl = document.getElementById('stat-val-in-rev');
    const intEl = document.getElementById('stat-val-interview');
    const offerEl = document.getElementById('stat-val-offers');
    const centerTotEl = document.getElementById('donut-center-total-apps');

    if (totEl) totEl.textContent = totalCount.toLocaleString();
    if (inRevEl) inRevEl.textContent = inReviewCount.toLocaleString();
    if (intEl) intEl.textContent = interviewCount.toLocaleString();
    if (offerEl) offerEl.textContent = offerCount.toLocaleString();
    if (centerTotEl) centerTotEl.textContent = totalCount.toLocaleString();

    initAppStatusChart(inReviewCount, interviewCount, offerCount, rejectedCount, withdrawnCount);

    const legendContainer = document.getElementById('app-legend-list-container');
    if (legendContainer) {
        const calcPct = (cnt) => totalCount > 0 ? ((cnt / totalCount) * 100).toFixed(1) : '0.0';
        legendContainer.innerHTML = `
            <div class="sa-legend-item">
                <div class="sa-legend-dot-name">
                    <span class="sa-legend-dot" style="background:#3B82F6;"></span>
                    <span>In Review</span>
                </div>
                <span class="sa-legend-val">${inReviewCount} (${calcPct(inReviewCount)}%)</span>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-dot-name">
                    <span class="sa-legend-dot" style="background:#8B5CF6;"></span>
                    <span>Interview</span>
                </div>
                <span class="sa-legend-val">${interviewCount} (${calcPct(interviewCount)}%)</span>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-dot-name">
                    <span class="sa-legend-dot" style="background:#10B981;"></span>
                    <span>Offer</span>
                </div>
                <span class="sa-legend-val">${offerCount} (${calcPct(offerCount)}%)</span>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-dot-name">
                    <span class="sa-legend-dot" style="background:#EF4444;"></span>
                    <span>Rejected</span>
                </div>
                <span class="sa-legend-val">${rejectedCount} (${calcPct(rejectedCount)}%)</span>
            </div>
            <div class="sa-legend-item">
                <div class="sa-legend-dot-name">
                    <span class="sa-legend-dot" style="background:#F59E0B;"></span>
                    <span>Withdrawn</span>
                </div>
                <span class="sa-legend-val">${withdrawnCount} (${calcPct(withdrawnCount)}%)</span>
            </div>
        `;
    }

    const recentContainer = document.getElementById('recent-apps-timeline-container');
    if (recentContainer && allAppsList.length > 0) {
        const recentSlice = allAppsList.slice(0, 5);
        recentContainer.innerHTML = recentSlice.map(a => `
            <div class="sa-app-activity-item">
                <div class="sa-app-activity-avatar" style="background:${a.companyBg || '#3B82F6'}; color:#FFFFFF;">${a.initials}</div>
                <div class="sa-app-activity-meta">
                    <span class="sa-app-activity-title">${escapeHtml(a.candidateName)}</span>
                    <span class="sa-app-activity-sub">Applied for ${escapeHtml(a.jobTitle)} • ${a.appliedDate}</span>
                </div>
            </div>
        `).join('');
    }
}

let drawerSelectedAppFilters = { company: '', status: '', title: '' };
let selectedAppIds = new Set();

window.openAppFilterDrawer = function() {
    const backdrop = document.getElementById('app-filter-drawer-backdrop');
    if (!backdrop) return;
    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeAppFilterDrawer = function() {
    const backdrop = document.getElementById('app-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectAppFilterChip = function(el) {
    if (!el) return;
    const filterGroup = el.dataset.filter;
    const value = el.dataset.value;

    const chipsInGroup = el.parentElement.querySelectorAll('.sa-filter-chip');
    chipsInGroup.forEach(c => c.classList.remove('active'));
    el.classList.add('active');

    drawerSelectedAppFilters[filterGroup] = value;
};

window.resetAppFilterDrawerChips = function() {
    drawerSelectedAppFilters = { company: '', status: '', title: '' };

    const chips = document.querySelectorAll('#app-filter-drawer-backdrop .sa-filter-chip');
    chips.forEach(c => {
        if (c.dataset.value === '') {
            c.classList.add('active');
        } else {
            c.classList.remove('active');
        }
    });

    resetAppFilters();
    closeAppFilterDrawer();
};

window.applyAppFilterDrawer = function() {
    applyFilters();
    closeAppFilterDrawer();
};

window.resetAppFilters = function() {
    const searchInput = document.getElementById('app-search-input');
    if (searchInput) searchInput.value = '';
    drawerSelectedAppFilters = { company: '', status: '', title: '' };
    applyFilters();
};

/* Bulk Checkbox Actions Handlers */
window.toggleSelectAllApps = function(masterCheckbox) {
    const isChecked = masterCheckbox.checked;
    const startIndex = (appCurrentPage - 1) * appPageSize;
    const paginatedItems = filteredAppsList.slice(startIndex, startIndex + appPageSize);

    paginatedItems.forEach(app => {
        if (isChecked) {
            selectedAppIds.add(String(app.id));
        } else {
            selectedAppIds.delete(String(app.id));
        }
    });

    updateBulkBarUI();
    renderApplicationsTable();
};

window.toggleAppRowSelection = function(id, checked) {
    const strId = String(id);
    if (checked) {
        selectedAppIds.add(strId);
    } else {
        selectedAppIds.delete(strId);
    }
    updateBulkBarUI();
};

window.updateBulkBarUI = function() {
    const bulkBar = document.getElementById('app-bulk-actions-bar');
    const countSpan = document.getElementById('bulk-selected-count');
    const masterCheck = document.getElementById('check-all-apps');

    const count = selectedAppIds.size;

    if (countSpan) {
        countSpan.textContent = `${count} application${count === 1 ? '' : 's'} selected`;
    }

    if (bulkBar) {
        if (count > 0) {
            bulkBar.classList.remove('hidden');
        } else {
            bulkBar.classList.add('hidden');
        }
    }

    if (masterCheck) {
        const startIndex = (appCurrentPage - 1) * appPageSize;
        const currentSlice = filteredAppsList.slice(startIndex, startIndex + appPageSize);
        if (currentSlice.length > 0) {
            const allSelected = currentSlice.every(app => selectedAppIds.has(String(app.id)));
            masterCheck.checked = allSelected;
        } else {
            masterCheck.checked = false;
        }
    }
};

window.clearAppSelections = function() {
    selectedAppIds.clear();
    const masterCheck = document.getElementById('check-all-apps');
    if (masterCheck) masterCheck.checked = false;
    updateBulkBarUI();
    renderApplicationsTable();
};

window.bulkUpdateAppStatus = function(newStatus) {
    if (selectedAppIds.size === 0) return;
    allAppsList.forEach(app => {
        if (selectedAppIds.has(String(app.id))) {
            app.status = newStatus;
        }
    });
    alert(`Successfully updated ${selectedAppIds.size} applications to status ${newStatus}!`);
    clearAppSelections();
    applyFilters();
};

window.bulkDeleteAppRecords = function() {
    if (selectedAppIds.size === 0) return;
    if (confirm(`Are you sure you want to delete ${selectedAppIds.size} selected application record(s)?`)) {
        allAppsList = allAppsList.filter(app => !selectedAppIds.has(String(app.id)));
        alert(`Deleted ${selectedAppIds.size} application record(s).`);
        clearAppSelections();
        applyFilters();
    }
};

function applyFilters() {
    const searchVal = (document.getElementById('app-search-input')?.value || '').toLowerCase().trim();
    const compVal = drawerSelectedAppFilters.company || '';
    const titleVal = drawerSelectedAppFilters.title || '';
    const statusVal = drawerSelectedAppFilters.status || '';

    filteredAppsList = allAppsList.filter(a => {
        if (searchVal) {
            const matchName = (a.candidateName || '').toLowerCase().includes(searchVal);
            const matchEmail = (a.candidateEmail || '').toLowerCase().includes(searchVal);
            const matchTitle = (a.jobTitle || '').toLowerCase().includes(searchVal);
            const matchComp = (a.company || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchEmail && !matchTitle && !matchComp) return false;
        }

        if (compVal && a.company !== compVal) return false;
        if (titleVal && a.jobTitle !== titleVal) return false;
        if (statusVal && a.status !== statusVal) return false;

        return true;
    });

    appCurrentPage = 1;
    renderApplicationsTable();
}

function renderApplicationsTable() {
    const tbody = document.getElementById('applications-table-body');
    const footerText = document.getElementById('showing-apps-text');
    if (!tbody) return;

    const totalItems = filteredAppsList.length;

    if (totalItems === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2rem; color:#64748B;">No applications match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 to 0 of 0 applications`;
        renderAppsPagination(0);
        updateBulkBarUI();
        return;
    }

    const startIndex = (appCurrentPage - 1) * appPageSize;
    const paginatedItems = filteredAppsList.slice(startIndex, startIndex + appPageSize);
    const endIndex = Math.min(startIndex + appPageSize, totalItems);

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalItems.toLocaleString()} applications`;
    }

    tbody.innerHTML = paginatedItems.map((app, idx) => {
        const itemNumber = startIndex + idx + 1;
        const isSelected = selectedAppIds.has(String(app.id));

        let statusPillClass = 'sa-status-pill-in-review';
        let statusLabel = 'IN_REVIEW';

        if (app.status === 'INTERVIEW') {
            statusPillClass = 'sa-status-pill-interview';
            statusLabel = 'INTERVIEW';
        } else if (app.status === 'OFFER') {
            statusPillClass = 'sa-status-pill-offer';
            statusLabel = 'OFFER';
        } else if (app.status === 'REJECTED') {
            statusPillClass = 'sa-status-pill-rejected';
            statusLabel = 'REJECTED';
        } else if (app.status === 'WITHDRAWN') {
            statusPillClass = 'sa-status-pill-withdrawn';
            statusLabel = 'WITHDRAWN';
        }

        return `
            <tr style="${isSelected ? 'background-color:#F1F5F9;' : ''}">
                <td><input type="checkbox" class="sa-row-check" ${isSelected ? 'checked' : ''} onchange="toggleAppRowSelection(${app.id}, this.checked)" style="cursor:pointer;"></td>
                <td style="font-weight:500; color:#64748B;">${itemNumber}</td>
                <td>
                    <div class="sa-cand-cell-flex">
                        <div class="sa-cand-avatar">${app.initials}</div>
                        <div class="sa-cand-meta">
                            <span class="sa-cand-name">${escapeHtml(app.candidateName)}</span>
                            <span class="sa-cand-email">${escapeHtml(app.candidateEmail)}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#334155; font-weight:500;">${escapeHtml(app.jobTitle)}</td>
                <td>
                    <div class="sa-comp-cell-flex">
                        <div class="sa-comp-avatar-square" style="background:${app.companyBg || '#0F172A'};">${app.companyInitial}</div>
                        <span style="color:#334155; font-weight:500;">${escapeHtml(app.company)}</span>
                    </div>
                </td>
                <td><span class="${statusPillClass}">${statusLabel}</span></td>
                <td style="color:#64748B; white-space:nowrap;">${app.appliedDate}</td>
                <td style="text-align:right; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center;">
                        <button class="sa-action-btn-view" onclick="openApplicationDetailView(${app.id})">View</button>
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleAppRowContextMenu(event, ${app.id})" title="More Actions">...</button>
                            <div id="app-context-menu-${app.id}" class="sa-action-dropdown-menu hidden">
                                <button onclick="openApplicationDetailView(${app.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    View Application Details
                                </button>
                                <button onclick="openEditAppModal(${app.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Edit Application
                                </button>
                                <button onclick="updateSingleAppStatus(${app.id}, 'IN_REVIEW')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                    Mark In Review
                                </button>
                                <button onclick="updateSingleAppStatus(${app.id}, 'INTERVIEW')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                                    Schedule Interview
                                </button>
                                <button onclick="updateSingleAppStatus(${app.id}, 'OFFER')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                                    Send Offer Letter
                                </button>
                                <button onclick="updateSingleAppStatus(${app.id}, 'REJECTED')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                    Reject Application
                                </button>
                                <div class="sa-dropdown-divider"></div>
                                <button class="danger" onclick="deleteAppPostingAction(${app.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete Record
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    renderAppsPagination(totalItems);
    updateBulkBarUI();
}

function renderAppsPagination(totalItems) {
    const container = document.getElementById('apps-pagination-controls') || document.querySelector('.sa-pagination-controls');
    if (!container) return;

    if (!totalItems || totalItems <= 0) {
        container.innerHTML = '';
        return;
    }

    const totalPages = Math.ceil(totalItems / appPageSize) || 1;
    if (appCurrentPage > totalPages) appCurrentPage = totalPages;
    if (appCurrentPage < 1) appCurrentPage = 1;

    let html = `
        <button class="sa-page-btn" ${appCurrentPage <= 1 ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToAppPage(${appCurrentPage - 1})" title="Previous Page">&lt;</button>
    `;

    for (let p = 1; p <= totalPages; p++) {
        if (p === 1 || p === totalPages || (p >= appCurrentPage - 1 && p <= appCurrentPage + 1)) {
            html += `<button class="sa-page-btn ${p === appCurrentPage ? 'active' : ''}" onclick="goToAppPage(${p})">${p}</button>`;
        } else if (p === appCurrentPage - 2 || p === appCurrentPage + 2) {
            html += `<span style="color:#94A3B8; font-size:0.75rem; padding:0 2px;">...</span>`;
        }
    }

    html += `
        <button class="sa-page-btn" ${appCurrentPage >= totalPages ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToAppPage(${appCurrentPage + 1})" title="Next Page">&gt;</button>
        <select class="sa-filter-select-pill" style="margin-left:8px; padding:4px 8px; font-size:0.75rem; cursor:pointer;" onchange="changeAppPageSize(Number(this.value))">
            <option value="10" ${appPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${appPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${appPageSize === 50 ? 'selected' : ''}>50 per page</option>
            <option value="100" ${appPageSize === 100 ? 'selected' : ''}>100 per page</option>
        </select>
    `;

    container.innerHTML = html;
}

window.goToAppPage = function(p) {
    const totalPages = Math.ceil(filteredAppsList.length / appPageSize) || 1;
    if (p < 1 || p > totalPages) return;
    appCurrentPage = p;
    renderApplicationsTable();
};

window.changeAppPageSize = function(size) {
    appPageSize = Number(size) || 10;
    appCurrentPage = 1;
    renderApplicationsTable();
};

function initAppStatusChart(inRev = 1120, intv = 986, off = 342, rej = 904, wd = 130) {
    const canvas = document.getElementById('appStatusChart');
    if (!canvas) return;

    if (appStatusChartInstance) appStatusChartInstance.destroy();

    appStatusChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['In Review', 'Interview', 'Offer', 'Rejected', 'Withdrawn'],
            datasets: [{
                data: [inRev, intv, off, rej, wd],
                backgroundColor: ['#3B82F6', '#8B5CF6', '#10B981', '#EF4444', '#F59E0B'],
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
    const searchInput = document.getElementById('app-search-input');
    const compSelect = document.getElementById('filter-company-select');
    const titleSelect = document.getElementById('filter-title-select');
    const statusSelect = document.getElementById('filter-status-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    if (compSelect) compSelect.addEventListener('change', applyFilters);
    if (titleSelect) titleSelect.addEventListener('change', applyFilters);
    if (statusSelect) statusSelect.addEventListener('change', applyFilters);

    // Modal bindings
    const modal = document.getElementById('app-modal');
    const form = document.getElementById('app-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-add-modal' || e.target.closest('#btn-open-add-modal')) {
            openCreateAppModal();
        }
        if (e.target.id === 'btn-close-app-modal' || e.target.closest('#btn-close-app-modal') ||
            e.target.id === 'btn-cancel-app-modal' || e.target.closest('#btn-cancel-app-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('app-input-edit-id')?.value;
            const cand = document.getElementById('app-input-candidate')?.value.trim();
            const email = document.getElementById('app-input-email')?.value.trim();
            const title = document.getElementById('app-input-title')?.value.trim();
            const comp = document.getElementById('app-input-company')?.value.trim();
            const status = document.getElementById('app-input-status')?.value;

            if (cand && title) {
                if (editId) {
                    const target = allAppsList.find(a => String(a.id) === String(editId));
                    if (target) {
                        target.candidateName = cand;
                        target.candidateEmail = email;
                        target.jobTitle = title;
                        target.company = comp;
                        target.status = status;
                    }
                } else {
                    allAppsList.unshift({
                        id: Math.floor(11 + Math.random() * 50),
                        candidateName: cand,
                        candidateEmail: email || `${cand.toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`,
                        initials: getInitials(cand),
                        jobTitle: title,
                        company: comp || 'Acme Tech',
                        companyInitial: (comp || 'A').charAt(0).toUpperCase(),
                        companyBg: '#0F172A',
                        status: status || 'IN_REVIEW',
                        appliedDate: formatShortDate(new Date().toISOString())
                    });
                }
                applyFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateAppModal() {
    const modal = document.getElementById('app-modal');
    const titleText = document.getElementById('app-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-app-modal');
    const editIdInput = document.getElementById('app-input-edit-id');
    const form = document.getElementById('app-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = 'Add New Candidate Application';
    if (submitBtn) submitBtn.textContent = 'Save Application';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditAppModal(id) {
    const app = allAppsList.find(a => String(a.id) === String(id));
    const modal = document.getElementById('app-modal');
    const titleText = document.getElementById('app-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-app-modal');
    const editIdInput = document.getElementById('app-input-edit-id');
    const candInput = document.getElementById('app-input-candidate');
    const emailInput = document.getElementById('app-input-email');
    const titleInput = document.getElementById('app-input-title');
    const compInput = document.getElementById('app-input-company');
    const statusSelect = document.getElementById('app-input-status');

    if (app) {
        if (editIdInput) editIdInput.value = app.id;
        if (candInput) candInput.value = app.candidateName || '';
        if (emailInput) emailInput.value = app.candidateEmail || '';
        if (titleInput) titleInput.value = app.jobTitle || '';
        if (compInput) compInput.value = app.company || '';
        if (statusSelect) statusSelect.value = app.status || 'IN_REVIEW';
        if (titleText) titleText.textContent = `Edit Application #${app.id}`;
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

function formatShortDate(isoStr) {
    if (!isoStr) return '10/03/2026';
    try {
        const d = new Date(isoStr);
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        return `${day}/${month}/${year}`;
    } catch (e) {
        return '10/03/2026';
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

window.toggleAppRowContextMenu = function(e, id) {
    if (e) e.stopPropagation();
    const targetMenu = document.getElementById(`app-context-menu-${id}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    closeAllAppContextMenus();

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

window.closeAllAppContextMenus = function() {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });
};

window.updateSingleAppStatus = function(id, newStatus) {
    closeAllAppContextMenus();
    const app = allAppsList.find(a => String(a.id) === String(id));
    if (app) {
        app.status = newStatus;
        applyFilters();
    }
};

window.deleteAppPostingAction = function(id) {
    closeAllAppContextMenus();
    if (confirm(`Are you sure you want to delete application record #${id}?`)) {
        allAppsList = allAppsList.filter(a => String(a.id) !== String(id));
        applyFilters();
    }
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('.sa-action-dropdown-wrap')) {
        closeAllAppContextMenus();
    }
    const adMenu = document.getElementById('ad-actions-dropdown-menu');
    if (adMenu && !e.target.closest('.sa-action-dropdown-wrap')) {
        adMenu.classList.add('hidden');
    }
});

/* Application Detail View Logic */
let currentAppDetailId = null;

window.openApplicationDetailView = async function(id) {
    closeAllAppContextMenus();
    const app = allAppsList.find(a => String(a.id) === String(id)) || allAppsList[0];
    if (!app) return;

    currentAppDetailId = app.id;

    // Async fetch application details from backend API
    let details = null;
    if (window.ApplicationsAPI && typeof window.ApplicationsAPI.fetchApplicationDetails === 'function') {
        try {
            details = await window.ApplicationsAPI.fetchApplicationDetails(app.id);
        } catch (e) {
            console.warn('API fetch application details notice:', e);
        }
    }

    const status = app.status || details?.overview?.applicationStatus || 'IN_REVIEW';
    let statusPillClass = 'sa-status-pill-in-review';
    if (status === 'INTERVIEW') statusPillClass = 'sa-status-pill-interview';
    else if (status === 'OFFER') statusPillClass = 'sa-status-pill-offer';
    else if (status === 'REJECTED') statusPillClass = 'sa-status-pill-rejected';
    else if (status === 'WITHDRAWN') statusPillClass = 'sa-status-pill-withdrawn';

    const candName = details?.candidate?.name || app.candidateName || `Candidate #${app.id}`;
    const candEmail = details?.candidate?.email || app.candidateEmail || `${candName.toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`;
    const initials = details?.candidate?.initials || app.initials || getInitials(candName);
    const jobTitle = details?.job?.title || app.jobTitle || 'Senior Software Engineer';
    const companyName = details?.company?.name || app.company || 'Acme Tech';
    const location = details?.candidate?.location || app.location || 'Hyderabad, Telangana, India';
    const appliedDateStr = details?.overview?.appliedOn || app.appliedDate || '10/03/2026';

    // Days in process calculation
    let daysInProcess = 10;
    try {
        let d = null;
        if (appliedDateStr.includes('/')) {
            const parts = appliedDateStr.split('/');
            if (parts.length === 3) d = new Date(parts[2], parts[1] - 1, parts[0]);
        } else {
            d = new Date(appliedDateStr);
        }
        if (d && !isNaN(d.getTime())) {
            const diffMs = Date.now() - d.getTime();
            daysInProcess = Math.max(1, Math.floor(diffMs / (1000 * 60 * 60 * 24)));
        }
    } catch (e) {}

    // 1. Candidate Hero Avatar & Header
    const heroAvatar = document.getElementById('ad-hero-avatar');
    const heroName = document.getElementById('ad-hero-name');
    const heroStatusPill = document.getElementById('ad-hero-status-pill');
    const heroContactLine = document.getElementById('ad-hero-contact-line');
    const heroAppId = document.getElementById('ad-hero-app-id');
    const heroAppliedDate = document.getElementById('ad-hero-applied-date');
    const heroJobTitle = document.getElementById('ad-hero-job-title');
    const heroCompany = document.getElementById('ad-hero-company');

    if (heroAvatar) heroAvatar.textContent = initials;
    if (heroName) heroName.textContent = candName;
    if (heroStatusPill) {
        heroStatusPill.className = statusPillClass;
        heroStatusPill.textContent = status;
    }
    if (heroContactLine) {
        heroContactLine.innerHTML = `${escapeHtml(candEmail)} &nbsp;•&nbsp; +91 98765 ${Math.floor(10000 + Math.random() * 89999)} &nbsp;•&nbsp; ${escapeHtml(location)}`;
    }
    if (heroAppId) heroAppId.textContent = details?.applicationCode || `APP-2026-${String(app.id).padStart(5, '0')}`;
    if (heroAppliedDate) heroAppliedDate.textContent = `${appliedDateStr} (${daysInProcess} days ago)`;
    if (heroJobTitle) heroJobTitle.textContent = jobTitle;
    if (heroCompany) heroCompany.textContent = companyName;

    // 2. Top 5 Stat Cards (Overview Tab)
    const statStatusPill = document.getElementById('ad-stat-status-pill');
    const statDaysVal = document.getElementById('ad-stat-days-val');
    const statDaysSub = document.getElementById('ad-stat-days-sub');
    const statInterviewsVal = document.getElementById('ad-stat-interviews-val');
    const statInterviewsSub = document.getElementById('ad-stat-interviews-sub');
    const statDocsVal = document.getElementById('ad-stat-docs-val');
    const statDocsSub = document.getElementById('ad-stat-docs-sub');
    const statLastUpdatedVal = document.getElementById('ad-stat-last-updated-val');
    const statLastUpdatedSub = document.getElementById('ad-stat-last-updated-sub');

    if (statStatusPill) {
        statStatusPill.className = statusPillClass;
        statStatusPill.textContent = status;
    }
    if (statDaysVal) statDaysVal.textContent = daysInProcess;
    if (statDaysSub) statDaysSub.textContent = `Days active in pipeline`;

    const interviewCount = (details?.interviews || []).length || (status === 'INTERVIEW' ? 1 : 0);
    if (statInterviewsVal) statInterviewsVal.textContent = interviewCount;
    if (statInterviewsSub) statInterviewsSub.textContent = interviewCount > 0 ? `${interviewCount} completed round(s)` : `No interviews scheduled`;

    const docCount = 2; // Resume & Cover Letter
    if (statDocsVal) statDocsVal.textContent = docCount;
    if (statDocsSub) statDocsSub.textContent = `Submitted candidate files`;

    if (statLastUpdatedVal) statLastUpdatedVal.textContent = appliedDateStr;
    if (statLastUpdatedSub) statLastUpdatedSub.textContent = `Updated by Recruitment Team`;

    // 3. Application Details Summary (Overview Tab)
    const appAppliedDateVal = document.getElementById('ad-app-applied-date-val');
    const appSourceVal = document.getElementById('ad-app-source-val');
    const appCurrentStageVal = document.getElementById('ad-app-current-stage-val');
    const appRecruiterVal = document.getElementById('ad-app-recruiter-val');
    const appHiringManagerVal = document.getElementById('ad-app-hiring-manager-val');
    const appCoverLetterText = document.getElementById('ad-app-cover-letter-text');

    if (appAppliedDateVal) appAppliedDateVal.textContent = `${appliedDateStr}, 09:30 AM`;
    if (appSourceVal) appSourceVal.textContent = 'Company Career Portal';
    if (appCurrentStageVal) {
        appCurrentStageVal.className = statusPillClass;
        appCurrentStageVal.textContent = status;
    }
    if (appRecruiterVal) appRecruiterVal.innerHTML = `Priya Sharma <span style="font-size:0.75rem; color:#64748B;">(priya@hyrrapp.com)</span>`;
    if (appHiringManagerVal) appHiringManagerVal.innerHTML = `Rohan Mehta <span style="font-size:0.75rem; color:#64748B;">(rohan@hyrrapp.com)</span>`;
    if (appCoverLetterText) {
        appCoverLetterText.textContent = `I am excited to apply for the ${jobTitle} position at ${companyName}. With proven hands-on experience building scalable backend microservices, optimizing database performance, and designing RESTful APIs, I am confident in my ability to add significant value to your team.`;
    }

    // Stage dropdown select
    const stageSelect = document.getElementById('ad-select-stage');
    if (stageSelect) stageSelect.value = status;

    // 4. Candidate Info Tab
    const infoName = document.getElementById('ad-info-fullname');
    const infoEmail = document.getElementById('ad-info-email');
    if (infoName) infoName.textContent = candName;
    if (infoEmail) {
        infoEmail.textContent = candEmail;
        infoEmail.href = `mailto:${candEmail}`;
    }

    // 5. Job & Company Tab
    const jobTitleVal = document.getElementById('ad-job-title-val');
    const compAvatarVal = document.getElementById('ad-comp-avatar-val');
    const compNameVal = document.getElementById('ad-comp-name-val');
    if (jobTitleVal) jobTitleVal.textContent = jobTitle;
    if (compAvatarVal) {
        compAvatarVal.textContent = (companyName || 'A').charAt(0).toUpperCase();
        compAvatarVal.style.background = app.companyBg || '#0F172A';
    }
    if (compNameVal) compNameVal.textContent = companyName;

    // 6. Audit Metadata Tab
    const auditAppId = document.getElementById('ad-audit-app-id');
    const auditCreatedBy = document.getElementById('ad-audit-created-by');
    if (auditAppId) auditAppId.textContent = details?.applicationCode || `APP-2026-${String(app.id).padStart(5, '0')}`;
    if (auditCreatedBy) auditCreatedBy.textContent = candEmail;

    // Toggle view containers
    const listView = document.getElementById('applications-list-view');
    const detailView = document.getElementById('application-detail-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.remove('hidden');
        detailView.style.display = 'block';
    }

    const firstTabBtn = document.querySelector('.ad-tab-btn');
    if (typeof window.switchAppSubTab === 'function') {
        window.switchAppSubTab('overview', firstTabBtn);
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.showApplicationsListView = function() {
    const listView = document.getElementById('applications-list-view');
    const detailView = document.getElementById('application-detail-view');

    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.switchAppSubTab = function(tabName, btnEl) {
    document.querySelectorAll('.ad-tab-btn').forEach(btn => btn.classList.remove('active'));
    if (btnEl) btnEl.classList.add('active');

    // Clear More tab menu active state
    document.querySelectorAll('.ad-tab-more-item').forEach(item => item.classList.remove('active'));
    const moreBtn = document.getElementById('ad-tab-more-btn');
    if (moreBtn) moreBtn.classList.remove('active');

    document.querySelectorAll('.ad-tab-pane').forEach(pane => {
        pane.classList.add('hidden');
        pane.classList.remove('active');
        pane.style.display = 'none';
    });

    const targetPane = document.getElementById(`ad-tab-content-${tabName}`);
    if (targetPane) {
        targetPane.classList.remove('hidden');
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }
};

window.toggleAdMoreTabMenu = function(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('ad-tab-more-menu');
    if (menu) menu.classList.toggle('hidden');
};

window.selectAdMoreTab = function(tabName, itemEl) {
    // Close the menu
    const menu = document.getElementById('ad-tab-more-menu');
    if (menu) menu.classList.add('hidden');

    // Clear all main tab active states
    document.querySelectorAll('.ad-tab-btn').forEach(btn => btn.classList.remove('active'));

    // Mark more menu item as active
    document.querySelectorAll('.ad-tab-more-item').forEach(item => item.classList.remove('active'));
    if (itemEl) itemEl.classList.add('active');

    // Mark the More button as active
    const moreBtn = document.getElementById('ad-tab-more-btn');
    if (moreBtn) moreBtn.classList.add('active');

    // Show the target pane
    document.querySelectorAll('.ad-tab-pane').forEach(pane => {
        pane.classList.add('hidden');
        pane.classList.remove('active');
        pane.style.display = 'none';
    });
    const targetPane = document.getElementById(`ad-tab-content-${tabName}`);
    if (targetPane) {
        targetPane.classList.remove('hidden');
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }
};

// Close More tab menu when clicking outside
document.addEventListener('click', function(e) {
    const wrap = document.getElementById('ad-tab-more-btn');
    const menu = document.getElementById('ad-tab-more-menu');
    if (menu && wrap && !wrap.contains(e.target) && !menu.contains(e.target)) {
        menu.classList.add('hidden');
    }
    // Also close actions dropdown
    const actionsMenu = document.getElementById('ad-actions-dropdown-menu');
    const actionsBtn = document.querySelector('[onclick="toggleAdActionsMenu(event)"]');
    if (actionsMenu && actionsBtn && !actionsBtn.contains(e.target) && !actionsMenu.contains(e.target)) {
        actionsMenu.classList.add('hidden');
    }
});

window.toggleAdActionsMenu = function(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('ad-actions-dropdown-menu');
    if (menu) menu.classList.toggle('hidden');
};

window.openEditAppModalFromDetail = function() {
    const menu = document.getElementById('ad-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (currentAppDetailId) {
        openEditAppModal(currentAppDetailId);
    }
};

window.updateCurrentAppStatus = async function(newStatus) {
    const menu = document.getElementById('ad-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (!currentAppDetailId) return;

    const app = allAppsList.find(a => String(a.id) === String(currentAppDetailId));
    if (app) {
        app.status = newStatus;
        if (window.ApplicationsAPI && typeof window.ApplicationsAPI.updateApplicationStatus === 'function') {
            try {
                await window.ApplicationsAPI.updateApplicationStatus(currentAppDetailId, newStatus);
            } catch (e) {}
        }
        applyFilters();
        await openApplicationDetailView(currentAppDetailId);
    }
};

window.updateCurrentAppStatusFromSelect = function() {
    const select = document.getElementById('ad-select-stage');
    if (select && select.value) {
        updateCurrentAppStatus(select.value);
    }
};

window.deleteCurrentApp = async function() {
    const menu = document.getElementById('ad-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (!currentAppDetailId) return;

    if (confirm(`Are you sure you want to delete application record #${currentAppDetailId}?`)) {
        if (window.ApplicationsAPI && typeof window.ApplicationsAPI.deleteApplication === 'function') {
            try {
                await window.ApplicationsAPI.deleteApplication(currentAppDetailId);
            } catch (e) {}
        }
        allAppsList = allAppsList.filter(a => String(a.id) !== String(currentAppDetailId));
        applyFilters();
        showApplicationsListView();
    }
};


