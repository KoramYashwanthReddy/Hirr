/**
 * Admin Job Operations & Company-Scoped Controls (Module 15)
 * Dynamic view controller for /app/admin/#view-jobs
 */
import { adminJobApi } from './jobs.api.js';

let state = {
    companyId: null,
    status: 'ALL',
    query: '',
    department: '',
    jobType: 'ALL',
    page: 0,
    size: 15,
    totalPages: 0,
    totalElements: 0,
    activeTab: 'panel-jobs',
    selectedJob: null,
    pendingAction: null // { type: 'CLOSE'|'REJECT'|'SUSPEND'|'RESTORE', jobId: 123, title: '...' }
};

export async function loadAdminJobsView() {
    setupEventListeners();
    await loadCompanyScopeSelector();
    await refreshDashboardAndTable();
}

if (typeof window !== 'undefined') {
    window.loadAdminJobsView = loadAdminJobsView;
    window.ensureJobsViewLoaded = async function() {
        const container = document.getElementById('view-jobs');
        if (!container) return;
        if (container.children.length === 0 || !document.getElementById('admin-jobs-table')) {
            try {
                let res = await fetch('/app/admin/jobs/index.html').catch(() => null);
                if (res && res.ok) {
                    const text = await res.text();
                    const parser = new DOMParser();
                    const doc = parser.parseFromString(text, 'text/html');
                    const viewEl = doc.querySelector('#view-jobs');
                    container.innerHTML = viewEl ? viewEl.innerHTML : text;
                }
            } catch (e) {
                console.warn('Could not fetch jobs template:', e);
            }
        }
        await loadAdminJobsView();
    };
}

let eventsBound = false;
function setupEventListeners() {
    if (eventsBound) return;
    eventsBound = true;

    // Refresh button
    const btnRefresh = document.getElementById('btn-refresh-jobs');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => refreshDashboardAndTable());
    }

    // Company scope selector
    const companySelect = document.getElementById('admin-job-company-select');
    if (companySelect) {
        companySelect.addEventListener('change', (e) => {
            state.companyId = e.target.value ? Number(e.target.value) : null;
            state.page = 0;
            refreshDashboardAndTable();
        });
    }

    // Tabs
    const tabJobs = document.getElementById('tab-btn-jobs');
    const tabMod = document.getElementById('tab-btn-moderation');
    if (tabJobs && tabMod) {
        tabJobs.addEventListener('click', () => switchTab('panel-jobs'));
        tabMod.addEventListener('click', () => switchTab('panel-moderation'));
    }

    // KPI Card filter triggers
    const kpiCards = document.querySelectorAll('.admin-kpi-card');
    kpiCards.forEach(card => {
        card.addEventListener('click', () => {
            const filter = card.getAttribute('data-filter');
            const tab = card.getAttribute('data-tab');
            if (tab === 'moderation') {
                switchTab('panel-moderation');
                return;
            }
            if (filter) {
                switchTab('panel-jobs');
                state.status = filter;
                const statusSelect = document.getElementById('admin-job-status-filter');
                if (statusSelect) statusSelect.value = filter;
                state.page = 0;
                loadJobsTable();
            }
        });
    });

    // Search & Filter Toolbar
    const searchInput = document.getElementById('admin-job-search-input');
    if (searchInput) {
        let debounceTimer;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                state.query = e.target.value.trim();
                state.page = 0;
                loadJobsTable();
            }, 300);
        });
    }

    const statusFilter = document.getElementById('admin-job-status-filter');
    if (statusFilter) {
        statusFilter.addEventListener('change', (e) => {
            state.status = e.target.value;
            state.page = 0;
            loadJobsTable();
        });
    }

    const deptFilter = document.getElementById('admin-job-dept-filter');
    if (deptFilter) {
        let debounceTimer;
        deptFilter.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                state.department = e.target.value.trim();
                state.page = 0;
                loadJobsTable();
            }, 300);
        });
    }

    const typeFilter = document.getElementById('admin-job-type-filter');
    if (typeFilter) {
        typeFilter.addEventListener('change', (e) => {
            state.jobType = e.target.value;
            state.page = 0;
            loadJobsTable();
        });
    }

    const btnReset = document.getElementById('btn-reset-filters');
    if (btnReset) {
        btnReset.addEventListener('click', () => {
            state.query = '';
            state.status = 'ALL';
            state.department = '';
            state.jobType = 'ALL';
            state.page = 0;
            if (searchInput) searchInput.value = '';
            if (statusFilter) statusFilter.value = 'ALL';
            if (deptFilter) deptFilter.value = '';
            if (typeFilter) typeFilter.value = 'ALL';
            loadJobsTable();
        });
    }

    // Pagination buttons
    const btnPrev = document.getElementById('btn-prev-page');
    const btnNext = document.getElementById('btn-next-page');
    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (state.page > 0) {
                state.page--;
                loadJobsTable();
            }
        });
    }
    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if (state.page < state.totalPages - 1) {
                state.page++;
                loadJobsTable();
            }
        });
    }

    // Moderation Queue controls
    const modSearch = document.getElementById('admin-moderation-search-input');
    const modStatus = document.getElementById('admin-moderation-status-filter');
    const btnRefreshMod = document.getElementById('btn-refresh-moderation');
    if (modSearch) {
        let timer;
        modSearch.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => loadModerationQueue(), 300);
        });
    }
    if (modStatus) {
        modStatus.addEventListener('change', () => loadModerationQueue());
    }
    if (btnRefreshMod) {
        btnRefreshMod.addEventListener('click', () => loadModerationQueue());
    }

    // Drawer close button & overlay click
    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    const drawerOverlay = document.getElementById('admin-job-drawer-overlay');
    if (btnCloseDrawer) {
        btnCloseDrawer.addEventListener('click', closeJobDrawer);
    }
    if (drawerOverlay) {
        drawerOverlay.addEventListener('click', (e) => {
            if (e.target === drawerOverlay) closeJobDrawer();
        });
    }

    // Action Confirmation Modal buttons
    const btnModalCancel = document.getElementById('btn-modal-cancel');
    const btnModalConfirm = document.getElementById('btn-modal-confirm');
    const modalOverlay = document.getElementById('admin-action-modal-overlay');
    if (btnModalCancel) {
        btnModalCancel.addEventListener('click', closeModal);
    }
    if (modalOverlay) {
        modalOverlay.addEventListener('click', (e) => {
            if (e.target === modalOverlay) closeModal();
        });
    }
    if (btnModalConfirm) {
        btnModalConfirm.addEventListener('click', confirmPendingAction);
    }
}

function switchTab(targetId) {
    state.activeTab = targetId;
    const tabJobs = document.getElementById('tab-btn-jobs');
    const tabMod = document.getElementById('tab-btn-moderation');
    const panelJobs = document.getElementById('panel-jobs');
    const panelMod = document.getElementById('panel-moderation');

    if (targetId === 'panel-jobs') {
        if (tabJobs) tabJobs.classList.add('active');
        if (tabMod) tabMod.classList.remove('active');
        if (panelJobs) panelJobs.style.display = 'block';
        if (panelMod) panelMod.style.display = 'none';
        loadJobsTable();
    } else {
        if (tabJobs) tabJobs.classList.remove('active');
        if (tabMod) tabMod.classList.add('active');
        if (panelJobs) panelJobs.style.display = 'none';
        if (panelMod) panelMod.style.display = 'block';
        loadModerationQueue();
    }
}

async function loadCompanyScopeSelector() {
    const select = document.getElementById('admin-job-company-select');
    if (!select) return;

    try {
        const companies = await adminJobApi.getAuthorizedCompanies();
        select.innerHTML = '<option value="">All Authorized Companies</option>';
        if (companies && companies.length > 0) {
            companies.forEach(c => {
                const opt = document.createElement('option');
                opt.value = c.id;
                opt.textContent = `${c.name} (${c.totalJobs} jobs)`;
                select.appendChild(opt);
            });
        }
    } catch (e) {
        console.warn('Failed to load authorized companies:', e);
    }
}

async function refreshDashboardAndTable() {
    await loadDashboardStats();
    if (state.activeTab === 'panel-jobs') {
        await loadJobsTable();
    } else {
        await loadModerationQueue();
    }
}

async function loadDashboardStats() {
    try {
        const data = await adminJobApi.getDashboard(state.companyId);
        if (!data) return;

        setText('val-total-jobs', data.totalJobs);
        setText('val-active-jobs', data.activeJobs);
        setText('val-pending-jobs', data.pendingApprovalJobs);
        setText('val-draft-jobs', data.draftJobs);
        setText('val-paused-jobs', data.pausedJobs);
        setText('val-closed-jobs', data.closedJobs);
        setText('val-expired-jobs', data.expiredJobs);
        setText('val-suspended-jobs', data.suspendedJobs);
        setText('val-moderation-jobs', data.moderationQueueCount);

        const badge = document.getElementById('tab-moderation-badge');
        if (badge) {
            badge.textContent = data.moderationQueueCount;
            badge.style.display = data.moderationQueueCount > 0 ? 'inline-block' : 'none';
        }

        const scopeBadge = document.getElementById('admin-jobs-scope-badge');
        if (scopeBadge) {
            if (data.platformScope) {
                scopeBadge.textContent = 'Platform-Wide (Super Admin)';
                scopeBadge.style.background = 'rgba(16, 185, 129, 0.15)';
                scopeBadge.style.color = '#059669';
            } else if (data.selectedCompanyName) {
                scopeBadge.textContent = `Company: ${data.selectedCompanyName}`;
                scopeBadge.style.background = 'rgba(99, 102, 241, 0.15)';
                scopeBadge.style.color = '#4f46e5';
            } else {
                scopeBadge.textContent = 'Authorized Companies Scope';
                scopeBadge.style.background = 'rgba(99, 102, 241, 0.12)';
                scopeBadge.style.color = '#4f46e5';
            }
        }
    } catch (e) {
        console.warn('Failed to load dashboard statistics:', e);
    }
}

async function loadJobsTable() {
    const tbody = document.getElementById('admin-jobs-tbody');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="7">
                <div class="admin-loading-state">
                    <div class="admin-spinner"></div>
                    <span>Loading authorized jobs...</span>
                </div>
            </td>
        </tr>`;

    try {
        const res = await adminJobApi.listJobs({
            companyId: state.companyId,
            query: state.query,
            status: state.status,
            department: state.department,
            jobType: state.jobType,
            page: state.page,
            size: state.size
        });

        const jobs = res.content || [];
        state.totalPages = res.totalPages || 0;
        state.totalElements = res.totalElements || 0;

        renderJobsTable(jobs);
        updatePaginationInfo();
    } catch (e) {
        console.error('Failed to list jobs:', e);
        tbody.innerHTML = `
            <tr>
                <td colspan="7">
                    <div class="admin-error-state">
                        <svg class="admin-error-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                        <span>${escapeHtml(e.message || 'Error loading job postings')}</span>
                        <button class="admin-btn admin-btn-secondary admin-btn-sm" onclick="window.loadAdminJobsView()">Retry</button>
                    </div>
                </td>
            </tr>`;
    }
}

function renderJobsTable(jobs) {
    const tbody = document.getElementById('admin-jobs-tbody');
    if (!tbody) return;

    if (!jobs || jobs.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7">
                    <div class="admin-empty-state">
                        <svg class="admin-empty-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        <span style="font-weight: 600; font-size: 14px;">No job postings found</span>
                        <span style="font-size: 12px; color: #64748b;">No requisitions match your search and company criteria.</span>
                    </div>
                </td>
            </tr>`;
        return;
    }

    tbody.innerHTML = jobs.map(job => {
        const badgeClass = getStatusBadgeClass(job.status);
        const reportBadge = job.reportCount > 0
            ? `<span class="flag-alert" title="${job.reportCount} reports recorded">${job.reportCount} Reports</span>`
            : `<span style="color: #94a3b8; font-size: 11px;">Clean</span>`;

        const published = job.publishedAt ? formatDate(job.publishedAt) : '<span style="color:#94a3b8;">Unpublished</span>';
        const expires = job.expiresAt ? formatDate(job.expiresAt) : '<span style="color:#94a3b8;">No expiry</span>';

        return `
            <tr data-job-id="${job.id}">
                <td>
                    <div style="font-weight: 600; color: #0f172a; font-size: 14px;">${escapeHtml(job.title)}</div>
                    <div style="font-size: 11px; color: #64748b; margin-top: 2px;">
                        ID: #${job.id} &bull; ${job.openingsCount || 1} open &bull; ${job.applicationsCount || 0} applicants
                    </div>
                </td>
                <td>
                    <div style="font-weight: 600; color: #334155;">${escapeHtml(job.companyName || 'Unknown Company')}</div>
                    <div style="font-size: 11px; color: #94a3b8;">${escapeHtml(job.companyDomain || '')}</div>
                </td>
                <td>
                    <div style="color: #0f172a;">${escapeHtml(job.department || 'General')}</div>
                    <div style="font-size: 11px; color: #64748b;">${escapeHtml(job.location || 'Remote')}</div>
                </td>
                <td>
                    <span class="admin-status-badge ${badgeClass}">${escapeHtml(job.status || 'UNKNOWN')}</span>
                </td>
                <td>
                    <div style="font-size: 11px; color: #475569;">Pub: ${published}</div>
                    <div style="font-size: 11px; color: #64748b;">Exp: ${expires}</div>
                </td>
                <td>
                    ${reportBadge}
                </td>
                <td style="text-align: right; white-space: nowrap;">
                    <button class="admin-btn admin-btn-secondary admin-btn-sm btn-inspect-job" data-id="${job.id}">
                        Inspect
                    </button>
                    <button class="admin-btn admin-btn-primary admin-btn-sm btn-quick-ops" data-id="${job.id}" data-status="${job.status}">
                        Actions &darr;
                    </button>
                </td>
            </tr>`;
    }).join('');

    // Attach inspect listeners
    tbody.querySelectorAll('.btn-inspect-job').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = Number(btn.getAttribute('data-id'));
            openJobDrawer(id);
        });
    });

    tbody.querySelectorAll('.btn-quick-ops').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const id = Number(btn.getAttribute('data-id'));
            openJobDrawer(id);
        });
    });
}

function updatePaginationInfo() {
    const info = document.getElementById('admin-jobs-page-info');
    const pageNum = document.getElementById('admin-current-page-num');
    const btnPrev = document.getElementById('btn-prev-page');
    const btnNext = document.getElementById('btn-next-page');

    if (info) {
        const start = state.totalElements === 0 ? 0 : (state.page * state.size) + 1;
        const end = Math.min((state.page + 1) * state.size, state.totalElements);
        info.textContent = `Showing ${start}-${end} of ${state.totalElements} jobs`;
    }
    if (pageNum) {
        pageNum.textContent = state.totalPages === 0 ? '1' : `${state.page + 1} / ${state.totalPages}`;
    }
    if (btnPrev) btnPrev.disabled = state.page <= 0;
    if (btnNext) btnNext.disabled = state.page >= state.totalPages - 1;
}

/* ==========================================================================
   MODERATION QUEUE
   ========================================================================== */
async function loadModerationQueue() {
    const tbody = document.getElementById('admin-moderation-tbody');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="7">
                <div class="admin-loading-state">
                    <div class="admin-spinner"></div>
                    <span>Loading moderation queue...</span>
                </div>
            </td>
        </tr>`;

    const searchInput = document.getElementById('admin-moderation-search-input');
    const statusSelect = document.getElementById('admin-moderation-status-filter');

    try {
        const res = await adminJobApi.getModerationQueue({
            companyId: state.companyId,
            status: statusSelect ? statusSelect.value : 'ALL',
            query: searchInput ? searchInput.value.trim() : ''
        });

        const reports = res.content || [];
        renderModerationQueue(reports);
    } catch (e) {
        console.error('Failed to load moderation queue:', e);
        tbody.innerHTML = `
            <tr>
                <td colspan="7">
                    <div class="admin-error-state">
                        <svg class="admin-error-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                        <span>${escapeHtml(e.message || 'Error loading moderation queue')}</span>
                    </div>
                </td>
            </tr>`;
    }
}

function renderModerationQueue(reports) {
    const tbody = document.getElementById('admin-moderation-tbody');
    if (!tbody) return;

    if (!reports || reports.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7">
                    <div class="admin-empty-state">
                        <svg class="admin-empty-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        <span style="font-weight: 600; font-size: 14px;">Moderation Queue Clean</span>
                        <span style="font-size: 12px; color: #64748b;">No active flags or policy violation reports in this scope.</span>
                    </div>
                </td>
            </tr>`;
        return;
    }

    tbody.innerHTML = reports.map(r => {
        const badgeClass = r.status === 'RESOLVED' ? 'badge-active' : (r.status === 'UNDER_REVIEW' ? 'badge-pending' : 'badge-suspended');

        return `
            <tr>
                <td>
                    <span style="font-family: monospace; font-weight: 600; color: #0f172a;">${escapeHtml(r.id || String(r.numericId))}</span>
                </td>
                <td>
                    <div style="font-weight: 600; color: #0f172a;">${escapeHtml(r.targetTitle || 'Job #' + r.targetId)}</div>
                    <div style="font-size: 11px; color: #64748b;">Target ID: #${r.targetId}</div>
                </td>
                <td>
                    <div style="font-size: 13px; color: #334155;">${escapeHtml(r.reporter || 'Anonymous')}</div>
                </td>
                <td>
                    <div style="font-weight: 600; color: #be123c;">${escapeHtml(r.reason || 'Unspecified')}</div>
                    <div style="font-size: 11px; color: #64748b; max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                        ${escapeHtml(r.details || '')}
                    </div>
                </td>
                <td>
                    <span class="admin-status-badge ${badgeClass}">${escapeHtml(r.status || 'PENDING')}</span>
                </td>
                <td>
                    <div style="font-size: 11px; color: #64748b;">${formatDate(r.createdAt)}</div>
                </td>
                <td style="text-align: right; white-space: nowrap;">
                    <button class="admin-btn admin-btn-secondary admin-btn-sm btn-mod-action" data-id="${r.numericId}" data-action="UNDER_REVIEW">
                        Review
                    </button>
                    <button class="admin-btn admin-btn-danger admin-btn-sm btn-mod-action" data-id="${r.numericId}" data-action="SUSPEND_JOB">
                        Suspend Job
                    </button>
                    <button class="admin-btn admin-btn-success admin-btn-sm btn-mod-action" data-id="${r.numericId}" data-action="RESOLVED">
                        Resolve
                    </button>
                    <button class="admin-btn admin-btn-warning admin-btn-sm btn-mod-action" data-id="${r.numericId}" data-action="ESCALATE">
                        Escalate
                    </button>
                </td>
            </tr>`;
    }).join('');

    tbody.querySelectorAll('.btn-mod-action').forEach(btn => {
        btn.addEventListener('click', async () => {
            const reportId = Number(btn.getAttribute('data-id'));
            const action = btn.getAttribute('data-action');
            await handleModerationAction(reportId, action);
        });
    });
}

async function handleModerationAction(reportId, decision) {
    let reason = '';
    if (decision === 'SUSPEND_JOB' || decision === 'ESCALATE' || decision === 'RESOLVED') {
        reason = prompt(`Enter reason or notes for moderation decision [${decision}]:`);
        if (reason === null) return;
        if (decision === 'SUSPEND_JOB' && !reason.trim()) {
            alert('A reason is required to suspend a job.');
            return;
        }
    }

    try {
        await adminJobApi.takeModerationDecision(reportId, decision, reason);
        alert(`Moderation decision [${decision}] recorded successfully.`);
        await refreshDashboardAndTable();
    } catch (e) {
        alert(`Error executing moderation decision: ${e.message}`);
    }
}

/* ==========================================================================
   JOB DETAILS DRAWER
   ========================================================================== */
async function openJobDrawer(jobId) {
    const overlay = document.getElementById('admin-job-drawer-overlay');
    const body = document.getElementById('drawer-job-body');
    const footer = document.getElementById('drawer-job-footer');
    const titleEl = document.getElementById('drawer-job-title');

    if (!overlay || !body) return;

    overlay.classList.add('open');
    body.innerHTML = `
        <div class="admin-loading-state">
            <div class="admin-spinner"></div>
            <span>Loading job details...</span>
        </div>`;
    if (footer) footer.innerHTML = '';

    try {
        const job = await adminJobApi.getJobDetail(jobId);
        state.selectedJob = job;
        if (titleEl) titleEl.textContent = job.title;

        body.innerHTML = `
            <div class="admin-detail-section">
                <div class="admin-detail-title">Requisition Overview</div>
                <div class="admin-detail-grid">
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Status</span>
                        <span class="admin-status-badge ${getStatusBadgeClass(job.status)}">${escapeHtml(job.status)}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Approval</span>
                        <span class="admin-detail-val">${escapeHtml(job.approvalStatus || 'APPROVED')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Company</span>
                        <span class="admin-detail-val">${escapeHtml(job.companyName || 'Unknown')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Company Domain</span>
                        <span class="admin-detail-val">${escapeHtml(job.companyDomain || '-')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Department</span>
                        <span class="admin-detail-val">${escapeHtml(job.department || 'General')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Location</span>
                        <span class="admin-detail-val">${escapeHtml(job.location || 'Remote')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Employment Type</span>
                        <span class="admin-detail-val">${escapeHtml(job.employmentType || 'Full-Time')}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Experience Level</span>
                        <span class="admin-detail-val">${escapeHtml(job.experienceLevel || 'Mid-Level')}</span>
                    </div>
                </div>
            </div>

            <div class="admin-detail-section">
                <div class="admin-detail-title">Performance & Candidate Engagement</div>
                <div class="admin-detail-grid">
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Total Applications</span>
                        <span class="admin-detail-val" style="font-weight: 700; color: #4f46e5;">${job.applicationsCount || 0}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Views Count</span>
                        <span class="admin-detail-val">${job.viewsCount || 0}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Openings Available</span>
                        <span class="admin-detail-val">${job.openingsCount || 1}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Public Discoverable</span>
                        <span class="admin-detail-val">${job.publiclyDiscoverable ? '<span style="color:#16a34a; font-weight:700;">YES</span>' : '<span style="color:#dc2626; font-weight:700;">NO</span>'}</span>
                    </div>
                </div>
            </div>

            <div class="admin-detail-section">
                <div class="admin-detail-title">Lifecycle Timestamps</div>
                <div class="admin-detail-grid">
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Published At</span>
                        <span class="admin-detail-val">${formatDate(job.publishedAt)}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Expires At</span>
                        <span class="admin-detail-val">${formatDate(job.expiresAt)}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Created At</span>
                        <span class="admin-detail-val">${formatDate(job.createdAt)}</span>
                    </div>
                    <div class="admin-detail-item">
                        <span class="admin-detail-label">Last Updated</span>
                        <span class="admin-detail-val">${formatDate(job.updatedAt)}</span>
                    </div>
                </div>
                ${job.closeReason ? `<div style="margin-top: 8px; font-size: 12px; color: #b91c1c; background: #fee2e2; padding: 8px 12px; border-radius: 6px;"><strong>Close / Suspension Reason:</strong> ${escapeHtml(job.closeReason)}</div>` : ''}
            </div>

            <div class="admin-detail-section">
                <div class="admin-detail-title">Description & Requirements</div>
                <div style="font-size: 13px; line-height: 1.5; color: #334155; max-height: 140px; overflow-y: auto; background: #f8fafc; padding: 12px; border-radius: 6px; border: 1px solid #e2e8f0;">
                    ${escapeHtml(job.description || 'No description provided.')}
                </div>
            </div>

            <div class="admin-detail-section">
                <div class="admin-detail-title">Moderation & Safety Reports (${job.reportCount || 0})</div>
                ${renderJobReportsList(job.reports)}
            </div>

            <div class="admin-detail-section">
                <div class="admin-detail-title" style="display:flex; justify-content:space-between; align-items:center;">
                    <span>Audit Trail & Observability</span>
                    <button class="admin-btn admin-btn-secondary admin-btn-sm" id="btn-refresh-job-audit" style="font-size:11px; padding:2px 8px;">Refresh</button>
                </div>
                <div id="job-audit-trail-container">
                    <div class="admin-loading-state" style="padding:10px 0;"><div class="admin-spinner" style="width:16px; height:16px;"></div><span style="font-size:12px;">Loading audit trail...</span></div>
                </div>
            </div>
        `;

        renderDrawerActionButtons(job);
        loadJobAuditTrail(job.id);
        const btnAuditRefresh = document.getElementById('btn-refresh-job-audit');
        if (btnAuditRefresh) {
            btnAuditRefresh.addEventListener('click', () => loadJobAuditTrail(job.id));
        }
    } catch (e) {
        body.innerHTML = `
            <div class="admin-error-state">
                <svg class="admin-error-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <span>${escapeHtml(e.message || 'Error loading job details')}</span>
            </div>`;
    }
}

async function loadJobAuditTrail(jobId) {
    const container = document.getElementById('job-audit-trail-container');
    if (!container) return;

    container.innerHTML = `
        <div class="admin-loading-state" style="padding:10px 0;">
            <div class="admin-spinner" style="width:16px; height:16px;"></div>
            <span style="font-size:12px;">Loading audit trail...</span>
        </div>`;

    try {
        const pagedLogs = await adminJobApi.getJobAudit(jobId, 0, 50);
        const logs = pagedLogs && pagedLogs.content ? pagedLogs.content : (Array.isArray(pagedLogs) ? pagedLogs : []);

        if (!logs || logs.length === 0) {
            container.innerHTML = `
                <div style="font-size:12px; color:#64748b; padding:8px 0;">
                    No recorded audit events for this requisition.
                </div>`;
            return;
        }

        container.innerHTML = `
            <div style="display:flex; flex-direction:column; gap:8px; max-height:280px; overflow-y:auto; padding-right:4px;">
                ${logs.map(l => {
                    const actionClass = l.status === 'SUCCESS' ? 'badge-active' : (l.status === 'FAILURE' ? 'badge-suspended' : 'badge-pending');
                    return `
                        <div style="background:#f8fafc; border:1px solid #e2e8f0; border-radius:6px; padding:8px 10px; font-size:12px;">
                            <div style="display:flex; justify-content:space-between; align-items:center;">
                                <div style="display:flex; align-items:center; gap:6px;">
                                    <span class="admin-status-badge ${actionClass}" style="font-size:10px; padding:2px 6px;">${escapeHtml(l.action || 'EVENT')}</span>
                                    <span style="font-weight:600; color:#0f172a;">${escapeHtml(l.actorEmail || l.actorUsername || 'System')}</span>
                                </div>
                                <span style="color:#64748b; font-size:11px;">${formatDate(l.timestamp)}</span>
                            </div>
                            <div style="margin-top:4px; color:#334155; line-height:1.4;">
                                ${escapeHtml(l.details || l.description || '')}
                            </div>
                            ${l.correlationId ? `
                                <div style="margin-top:4px; font-size:10px; color:#64748b; font-family:monospace;">
                                    Trace / Correlation ID: ${escapeHtml(l.correlationId)}
                                </div>
                            ` : ''}
                        </div>
                    `;
                }).join('')}
            </div>
        `;
    } catch (err) {
        container.innerHTML = `
            <div style="font-size:12px; color:#dc2626; padding:8px 0;">
                Failed to load audit history: ${escapeHtml(err.message || 'Unknown error')}
            </div>`;
    }
}

function renderJobReportsList(reports) {
    if (!reports || reports.length === 0) {
        return `<div style="font-size: 12px; color: #64748b; padding: 6px 0;">No policy or fraud complaints recorded for this job.</div>`;
    }
    return `
        <div style="display: flex; flex-direction: column; gap: 8px;">
            ${reports.map(r => `
                <div style="background: #fff1f2; border: 1px solid #fecdd3; border-radius: 6px; padding: 10px; font-size: 12px;">
                    <div style="display: flex; justify-content: space-between; font-weight: 600; color: #be123c;">
                        <span>Code: ${escapeHtml(r.id)} (${escapeHtml(r.status)})</span>
                        <span>${formatDate(r.createdAt)}</span>
                    </div>
                    <div style="color: #0f172a; margin-top: 4px;"><strong>Reason:</strong> ${escapeHtml(r.reason || 'None')}</div>
                    <div style="color: #475569; margin-top: 2px;">${escapeHtml(r.details || '')}</div>
                </div>
            `).join('')}
        </div>
    `;
}

function renderDrawerActionButtons(job) {
    const footer = document.getElementById('drawer-job-footer');
    if (!footer) return;

    const status = (job.status || '').toUpperCase();
    const actions = [];

    if (status === 'ACTIVE') {
        actions.push(`<button class="admin-btn admin-btn-warning btn-action-trigger" data-action="PAUSE">Pause Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-secondary btn-action-trigger" data-action="CLOSE">Close Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-danger btn-action-trigger" data-action="SUSPEND">Suspend Job</button>`);
    } else if (status === 'PAUSED') {
        actions.push(`<button class="admin-btn admin-btn-success btn-action-trigger" data-action="RESUME">Resume Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-secondary btn-action-trigger" data-action="CLOSE">Close Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-danger btn-action-trigger" data-action="SUSPEND">Suspend Job</button>`);
    } else if (status === 'CLOSED' || status === 'EXPIRED') {
        actions.push(`<button class="admin-btn admin-btn-success btn-action-trigger" data-action="REOPEN">Reopen Job</button>`);
    } else if (status === 'PENDING_APPROVAL') {
        actions.push(`<button class="admin-btn admin-btn-success btn-action-trigger" data-action="APPROVE">Approve Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-danger btn-action-trigger" data-action="REJECT">Reject Requisition</button>`);
    } else if (status === 'DRAFT') {
        actions.push(`<button class="admin-btn admin-btn-primary btn-action-trigger" data-action="PUBLISH">Publish Requisition</button>`);
    } else if (status === 'SUSPENDED') {
        actions.push(`<button class="admin-btn admin-btn-success btn-action-trigger" data-action="RESTORE">Restore Job</button>`);
        actions.push(`<button class="admin-btn admin-btn-secondary btn-action-trigger" data-action="CLOSE">Close Job</button>`);
    }

    footer.innerHTML = actions.join('');

    footer.querySelectorAll('.btn-action-trigger').forEach(btn => {
        btn.addEventListener('click', () => {
            const action = btn.getAttribute('data-action');
            triggerJobAction(job.id, action, job.title, job.version);
        });
    });
}

function closeJobDrawer() {
    const overlay = document.getElementById('admin-job-drawer-overlay');
    if (overlay) overlay.classList.remove('open');
    state.selectedJob = null;
}

/* ==========================================================================
   ACTION CONFIRMATION MODAL
   ========================================================================== */
function triggerJobAction(jobId, action, title, version) {
    const modalOverlay = document.getElementById('admin-action-modal-overlay');
    const modalTitle = document.getElementById('modal-action-title');
    const modalPrompt = document.getElementById('modal-action-prompt');
    const modalReason = document.getElementById('modal-action-reason');

    if (!modalOverlay) return;

    state.pendingAction = { jobId, action, title, version };
    if (modalReason) modalReason.value = '';

    if (action === 'SUSPEND') {
        if (modalTitle) modalTitle.textContent = 'Suspend Job Listing';
        if (modalPrompt) modalPrompt.textContent = `Are you sure you want to suspend "${title}"? Please provide a mandatory reason for compliance and policy records.`;
        if (modalReason) modalReason.placeholder = 'Mandatory reason for suspension (policy violation, report review, etc.)...';
    } else if (action === 'RESTORE') {
        if (modalTitle) modalTitle.textContent = 'Restore Suspended Job';
        if (modalPrompt) modalPrompt.textContent = `Restore "${title}" to active listing? Provide review notes.`;
        if (modalReason) modalReason.placeholder = 'Mandatory review and clearance notes...';
    } else if (action === 'REJECT') {
        if (modalTitle) modalTitle.textContent = 'Reject Job Requisition';
        if (modalPrompt) modalPrompt.textContent = `Reject requisition "${title}"? A reason is required for the hiring manager.`;
        if (modalReason) modalReason.placeholder = 'Mandatory rejection reason...';
    } else if (action === 'CLOSE') {
        if (modalTitle) modalTitle.textContent = 'Close Job Listing';
        if (modalPrompt) modalPrompt.textContent = `Close listing "${title}"? You may optionally provide closure notes.`;
        if (modalReason) modalReason.placeholder = 'Optional closure reason (position filled, cancelled, etc.)...';
    } else {
        if (modalTitle) modalTitle.textContent = `Confirm Action: ${action}`;
        if (modalPrompt) modalPrompt.textContent = `Proceed with ${action} on "${title}"?`;
        if (modalReason) modalReason.placeholder = 'Optional operational notes...';
    }

    modalOverlay.classList.add('open');
}

function closeModal() {
    const modalOverlay = document.getElementById('admin-action-modal-overlay');
    if (modalOverlay) modalOverlay.classList.remove('open');
    state.pendingAction = null;
}

async function confirmPendingAction() {
    if (!state.pendingAction) return;
    const { jobId, action, version } = state.pendingAction;
    const modalReason = document.getElementById('modal-action-reason');
    const reason = modalReason ? modalReason.value.trim() : '';

    if ((action === 'SUSPEND' || action === 'RESTORE' || action === 'REJECT') && !reason) {
        alert('A reason is mandatory for this administrative operation.');
        return;
    }

    try {
        await adminJobApi.executeAction(jobId, action, reason, reason, version);
        closeModal();
        closeJobDrawer();
        await refreshDashboardAndTable();
    } catch (e) {
        alert(`Failed to execute action: ${e.message}`);
    }
}

/* ==========================================================================
   HELPERS & FORMATTERS
   ========================================================================== */
function getStatusBadgeClass(status) {
    if (!status) return 'badge-draft';
    switch (status.toUpperCase()) {
        case 'ACTIVE':
        case 'PUBLISHED': return 'badge-active';
        case 'PENDING_APPROVAL': return 'badge-pending';
        case 'DRAFT': return 'badge-draft';
        case 'PAUSED': return 'badge-paused';
        case 'CLOSED': return 'badge-closed';
        case 'EXPIRED': return 'badge-expired';
        case 'SUSPENDED': return 'badge-suspended';
        case 'REJECTED': return 'badge-rejected';
        default: return 'badge-draft';
    }
}

function formatDate(dateStr) {
    if (!dateStr) return '<span style="color:#94a3b8;">-</span>';
    try {
        const d = new Date(dateStr);
        if (isNaN(d.getTime())) return escapeHtml(dateStr);
        return d.toLocaleDateString(undefined, {
            year: 'numeric',
            month: 'short',
            day: 'numeric'
        });
    } catch {
        return escapeHtml(dateStr);
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text !== null && text !== undefined ? text : '-';
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
