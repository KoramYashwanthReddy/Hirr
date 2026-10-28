/**
 * HYRR Super Admin - Platform Jobs Monitoring Script
 * Feature: static/app/superadmin/jobs/
 */

let allJobsList = [];
let filteredJobsList = [];
let trendChartInstance = null;

// Filter State & Selection State
let drawerSelectedJobFilters = { company: '', status: '', type: '' };
let jobCurrentPage = 1;
let jobPageSize = 10;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderJobStatsGrid();
    bindEvents();
    await loadJobs();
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

function renderJobStatsGrid() {
    const grid = document.getElementById('job-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Monitored Jobs -->
        <div class="sa-job-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Monitored Jobs</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-tot-jobs">0</div>
            <div class="sa-stat-trend">
                <span id="stat-sub-tenants" style="color:#64748B; font-weight:500;">across platform</span>
            </div>
        </div>

        <!-- 2. Active Postings -->
        <div class="sa-job-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square green">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    </div>
                    <span class="sa-stat-label">Active Postings</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-act-jobs">0</div>
            <div class="sa-stat-trend up">
                <span id="stat-val-act-pct" style="color:#059669; font-weight:700;">0% active</span>
            </div>
            <div style="font-size:0.75rem; color:#059669; font-weight:600; margin-top:4px;">● Publicly discoverable</div>
        </div>

        <!-- 3. Compliance Status -->
        <div class="sa-job-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    </div>
                    <span class="sa-stat-label">Compliance Status</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-susp-jobs">0</div>
            <div class="sa-stat-trend up">
                <span id="stat-val-compliance-grade" style="background:#F3E8FF; color:#7E22CE; padding:2px 8px; border-radius:6px; font-size:0.75rem; font-weight:700;">Grade A</span>
            </div>
            <div style="font-size:0.75rem; color:#059669; font-weight:600; margin-top:4px;">✓ 0 policy flags detected</div>
        </div>

        <!-- 4. Flagged / Escalated -->
        <div class="sa-job-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square orange">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                    </div>
                    <span class="sa-stat-label">Flagged / Escalated</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-flag-jobs">0</div>
            <div class="sa-stat-trend up">
                <span style="color:#059669; font-weight:600;">Queue clean</span>
            </div>
            <div style="font-size:0.75rem; color:#64748B; margin-top:4px;">SLA: 0 pending moderation</div>
        </div>
    `;
}

/* ==========================================================================
   Side Pop-Up Filter Drawer Handlers
   ========================================================================== */

window.openJobFilterDrawer = function() {
    const backdrop = document.getElementById('job-filter-drawer-backdrop');
    if (!backdrop) return;
    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeJobFilterDrawer = function() {
    const backdrop = document.getElementById('job-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectJobFilterChip = function(el) {
    if (!el) return;
    const filterGroup = el.dataset.filter;
    const value = el.dataset.value;

    const chipsInGroup = el.parentElement.querySelectorAll('.sa-filter-chip');
    chipsInGroup.forEach(c => c.classList.remove('active'));
    el.classList.add('active');

    drawerSelectedJobFilters[filterGroup] = value;
};

window.resetJobFilterDrawerChips = function() {
    drawerSelectedJobFilters = { company: '', status: '', type: '' };

    const chips = document.querySelectorAll('#job-filter-drawer-backdrop .sa-filter-chip');
    chips.forEach(c => {
        if (c.dataset.value === '') {
            c.classList.add('active');
        } else {
            c.classList.remove('active');
        }
    });

    resetJobFilters();
    closeJobFilterDrawer();
};

window.applyJobFilterDrawer = function() {
    applyFilters();
    closeJobFilterDrawer();
};

window.resetJobFilters = function() {
    const searchInput = document.getElementById('job-search-input');
    if (searchInput) searchInput.value = '';
    drawerSelectedJobFilters = { company: '', status: '', type: '' };
    applyFilters();
};

async function loadJobs() {
    try {
        let apiJobs = null;
        if (window.superAdminApi && typeof window.superAdminApi.getJobs === 'function') {
            const res = await window.superAdminApi.getJobs(0, 100);
            apiJobs = res?.data?.content || res?.data || res?.content;
        } else if (window.JobsAPI && typeof window.JobsAPI.fetchJobs === 'function') {
            apiJobs = await window.JobsAPI.fetchJobs({ page: 0, size: 100 });
        }

        if (Array.isArray(apiJobs)) {
            allJobsList = apiJobs.map((j, idx) => {
                const rawStatus = (j.status || 'ACTIVE').toString().toUpperCase();
                let displayStatus = 'Active';
                if (rawStatus === 'SUSPENDED' || rawStatus === 'SUSPEND') displayStatus = 'Suspended';
                else if (rawStatus === 'FLAGGED' || rawStatus === 'FLAG') displayStatus = 'Flagged';
                else if (rawStatus === 'DRAFT') displayStatus = 'Draft';
                else if (rawStatus === 'CLOSED') displayStatus = 'Closed';
                else if (rawStatus === 'PAUSED') displayStatus = 'Paused';

                return {
                    id: j.id || (101 + idx),
                    title: j.title || j.jobTitle || 'Job Title',
                    company: j.company || j.companyName || 'Enterprise Company',
                    domain: j.companyDomain || (j.company ? j.company.toLowerCase().replaceAll(/[^a-z0-9]/g, '') + '.com' : 'company.com'),
                    status: displayStatus,
                    rawStatus: rawStatus,
                    applications: j.applicationsCount !== undefined ? j.applicationsCount : (j.applications || 0),
                    postedDate: j.createdAt ? formatShortDate(j.createdAt) : (j.postedDate || 'N/A'),
                    jobType: j.employmentType || j.jobType || 'Full Time',
                    department: j.department || 'Engineering',
                    location: j.location || 'Remote',
                    recruiter: j.postedBy || j.contactEmail || 'hr@company.com',
                    riskScore: j.riskScore || 'Low (0.01)',
                    complianceStatus: j.complianceStatus || 'Policy Compliant',
                    description: j.description || '',
                    responsibilities: j.responsibilities || '',
                    skills: j.skills || '',
                    experienceLevel: j.experienceLevel || '',
                    salaryRange: j.salaryRange || '',
                    openingsCount: j.openingsCount !== undefined ? j.openingsCount : 1,
                    viewsCount: j.viewsCount !== undefined ? j.viewsCount : 0,
                    savedCount: j.savedCount !== undefined ? j.savedCount : 0
                };
            });
        } else {
            allJobsList = [];
        }
    } catch (e) {
        console.warn('API fetch jobs notice:', e);
        allJobsList = [];
    }

    await updateJobMetricsAndWidgets();
    applyFilters();
}

let currentJobsViewMode = 'grid';

window.handleJobSearch = function(val) {
    applyFilters();
};

window.applyJobFilters = function() {
    applyFilters();
};

window.setJobsViewMode = function(mode) {
    currentJobsViewMode = mode;
    const gridBtn = document.getElementById('jobs-btn-grid-view');
    const listBtn = document.getElementById('jobs-btn-list-view');
    const gridContainer = document.getElementById('jobs-grid-container');
    const tableContainer = document.getElementById('jobs-table-container');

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
};

function renderJobsGrid(items) {
    const grid = document.getElementById('jobs-grid-container');
    if (!grid) return;

    if (!items || items.length === 0) {
        grid.innerHTML = `<div style="grid-column: 1 / -1; text-align: center; padding: 3rem; color: #64748B; font-weight: 500; background: #FFF; border: 1px solid #E2E8F0; border-radius: 12px;">No job postings match the specified criteria.</div>`;
        return;
    }

    grid.innerHTML = items.map(item => {
        const initial = (item.company || 'C').charAt(0).toUpperCase();
        const avatarBg = item.color || '#0F172A';
        const domain = item.domain || `${(item.company || 'company').toLowerCase().replace(/\s+/g, '')}.com`;
        
        return `
            <div class="sa-pj-card">
                <div>
                    <div class="sa-pjc-header">
                        <div class="sa-pjc-avatar" style="background:${avatarBg};">${initial}</div>
                        <div class="sa-pjc-company">
                            <div style="display:flex; align-items:center; gap:6px;">
                                <span class="sa-pjc-company-name">${escapeHtml(item.company || 'Enterprise')}</span>
                                <span class="sa-pjc-job-id">#JOB-${item.id}</span>
                            </div>
                            <div class="sa-pjc-domain">${escapeHtml(domain)}</div>
                        </div>
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-pjc-menu-btn" onclick="toggleJobRowContextMenu(event, ${item.id})" title="More Options">•••</button>
                            <div id="job-context-menu-${item.id}" class="sa-action-dropdown-menu hidden">
                                <button class="sa-dropdown-item" onclick="viewJobDetailsModal(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                    View Details
                                </button>
                                <button class="sa-dropdown-item" onclick="toggleJobStatusAction(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                    ${item.status === 'Suspended' ? 'Reactivate Job' : 'Suspend Job'}
                                </button>
                                <button class="sa-dropdown-item" onclick="openEditJobModal(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                    Edit / Flag
                                </button>
                                <div class="sa-dropdown-divider"></div>
                                <button class="sa-dropdown-item danger" onclick="deleteJobPostingAction(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete Job
                                </button>
                            </div>
                        </div>
                    </div>

                    <div class="sa-pjc-badges">
                        <span class="sa-pjc-pill status-active">● ${escapeHtml(item.status || 'Active')}</span>
                        <span class="sa-pjc-pill type-fulltime">${escapeHtml(item.jobType || 'Full Time')}</span>
                    </div>

                    <h3 class="sa-pjc-title">${escapeHtml(item.title)}</h3>

                    <div class="sa-pjc-meta">
                        <div class="sa-pjc-meta-row">
                            <span class="lbl">Department:</span>
                            <span class="val">${escapeHtml(item.department || 'Engineering')}</span>
                        </div>
                        <div class="sa-pjc-meta-row">
                            <span class="lbl">Location:</span>
                            <span class="val">${escapeHtml(item.location || 'Remote (India)')}</span>
                        </div>
                        <div class="sa-pjc-meta-row">
                            <span class="lbl">Recruiter:</span>
                            <span class="val">${escapeHtml(item.recruiter || 'recruiter@enterprise.com')}</span>
                        </div>
                    </div>

                    <div class="sa-pjc-metrics-box">
                        <div class="sa-pjc-m-col">
                            <span class="lbl">APPLICATIONS</span>
                            <span class="val">${item.applications !== undefined ? item.applications : 0}</span>
                        </div>
                        <div class="sa-pjc-m-col">
                            <span class="lbl">RISK SCORE</span>
                            <span class="val text-green">${escapeHtml(item.riskScore || 'Zero (0.00)')}</span>
                        </div>
                        <div class="sa-pjc-m-col">
                            <span class="lbl">STATUS</span>
                            <span class="val">${escapeHtml(item.complianceStatus || 'Policy Com...')}</span>
                        </div>
                    </div>
                </div>

                <div class="sa-pjc-actions">
                    <button class="sa-pjc-btn outline" onclick="viewJobDetailsModal(${item.id})">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        Inspect & Audit
                    </button>
                    <button class="sa-pjc-btn outline" onclick="viewJobDetailsModal(${item.id})">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        View Post
                    </button>
                </div>
            </div>
        `;
    }).join('');
}

function applyFilters() {
    const searchVal = (document.getElementById('job-search-input')?.value || '').toLowerCase().trim();
    const orgVal = (document.getElementById('filter-org-select')?.value || '').toLowerCase().trim();
    const statusVal = (document.getElementById('filter-status-select')?.value || '').toLowerCase().trim();
    const riskVal = (document.getElementById('filter-risk-select')?.value || '').toLowerCase().trim();
    const sortVal = (document.getElementById('filter-sort-select')?.value || 'newest');

    filteredJobsList = allJobsList.filter(j => {
        if (searchVal) {
            const matchTitle = (j.title || '').toLowerCase().includes(searchVal);
            const matchComp = (j.company || '').toLowerCase().includes(searchVal);
            const matchType = (j.jobType || '').toLowerCase().includes(searchVal);
            const matchId = String(j.id).toLowerCase().includes(searchVal);
            if (!matchTitle && !matchComp && !matchType && !matchId) return false;
        }

        if (orgVal && !(j.company || '').toLowerCase().includes(orgVal)) return false;
        if (statusVal && !(j.status || '').toLowerCase().includes(statusVal)) return false;
        if (riskVal && !(j.riskScore || '').toLowerCase().includes(riskVal)) return false;

        if (drawerSelectedJobFilters.company && j.company !== drawerSelectedJobFilters.company) return false;
        if (drawerSelectedJobFilters.status && j.status !== drawerSelectedJobFilters.status) return false;
        if (drawerSelectedJobFilters.type && j.jobType !== drawerSelectedJobFilters.type) return false;

        return true;
    });

    if (sortVal === 'oldest') {
        filteredJobsList.sort((a, b) => a.id - b.id);
    } else if (sortVal === 'apps') {
        filteredJobsList.sort((a, b) => (b.applications || 0) - (a.applications || 0));
    } else {
        filteredJobsList.sort((a, b) => b.id - a.id);
    }

    jobCurrentPage = 1;
    renderJobsTable();
}

function renderJobsTable() {
    const tbody = document.getElementById('jobs-table-body');
    const footerText = document.getElementById('showing-jobs-text');

    if (filteredJobsList.length === 0) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:2.5rem; color:#64748B; font-weight:500;">No job postings match the specified criteria.</td></tr>`;
        renderJobsGrid([]);
        if (footerText) footerText.textContent = `Showing 0 of ${allJobsList.length} jobs`;
        renderJobsPagination();
        return;
    }

    const totalItems = filteredJobsList.length;
    const totalPages = Math.ceil(totalItems / jobPageSize);
    if (jobCurrentPage > totalPages) jobCurrentPage = totalPages;

    const startIdx = (jobCurrentPage - 1) * jobPageSize;
    const endIdx = Math.min(startIdx + jobPageSize, totalItems);
    const pagedItems = filteredJobsList.slice(startIdx, endIdx);

    renderJobsGrid(pagedItems);

    if (tbody) {
        tbody.innerHTML = pagedItems.map((item, idx) => {
            const globalIdx = startIdx + idx + 1;

            let statusPill = `<span class="sa-status-pill-active">● Active</span>`;
            if (item.status === 'Suspended') {
                statusPill = `<span class="sa-status-pill-suspended">● Suspended</span>`;
            } else if (item.status === 'Flagged') {
                statusPill = `<span class="sa-status-pill-flagged">🚩 Flagged</span>`;
            }

            return `
                <tr>
                    <td style="font-weight:500; color:#64748B;">${globalIdx}</td>
                    <td style="font-weight:700; color:#0F172A;">#JOB-${item.id}</td>
                    <td style="color:#0F172A; font-weight:600;">${escapeHtml(item.title)}</td>
                    <td style="color:#334155; font-weight:500;">${escapeHtml(item.company)}</td>
                    <td style="color:#64748B; font-weight:500;">${escapeHtml(item.jobType || 'Full Time')}</td>
                    <td>${statusPill}</td>
                    <td style="text-align:center; font-weight:700; color:#2563EB;">${item.applications !== undefined ? item.applications : 0}</td>
                    <td style="color:#64748B; font-size:0.8125rem;">${item.postedDate || '15/09/2026'}</td>
                    <td style="text-align:right; white-space:nowrap;">
                        <div style="display:inline-flex; gap:6px; align-items:center;">
                            <button class="sa-action-btn-view" onclick="viewJobDetailsModal(${item.id})">View</button>
                            <div class="sa-action-dropdown-wrap">
                                <button class="sa-action-btn-more" onclick="toggleJobRowContextMenu(event, ${item.id})" title="More Actions">...</button>
                                <div id="job-context-menu-${item.id}" class="sa-action-dropdown-menu hidden">
                                    <button class="sa-dropdown-item" onclick="viewJobDetailsModal(${item.id})">
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                        View Details
                                    </button>
                                    <button class="sa-dropdown-item" onclick="toggleJobStatusAction(${item.id})">
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                        ${item.status === 'Suspended' ? 'Reactivate Job' : 'Suspend Job'}
                                    </button>
                                    <button class="sa-dropdown-item" onclick="openEditJobModal(${item.id})">
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                        Edit / Flag
                                    </button>
                                    <div class="sa-dropdown-divider"></div>
                                    <button class="sa-dropdown-item danger" onclick="deleteJobPostingAction(${item.id})">
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                        Delete Job
                                    </button>
                                </div>
                            </div>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    }

    if (footerText) {
        footerText.textContent = `Showing ${startIdx + 1} to ${endIdx} of ${totalItems} jobs`;
    }

    renderJobsPagination();
}

function renderJobsPagination() {
    const container = document.getElementById('jobs-pagination-controls');
    if (!container) return;

    const totalItems = filteredJobsList.length;
    const totalPages = Math.ceil(totalItems / jobPageSize) || 1;

    let html = `
        <button class="sa-page-btn" ${jobCurrentPage <= 1 ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToJobPage(${jobCurrentPage - 1})">&lt;</button>
    `;

    for (let p = 1; p <= totalPages; p++) {
        if (p === 1 || p === totalPages || (p >= jobCurrentPage - 1 && p <= jobCurrentPage + 1)) {
            html += `<button class="sa-page-btn ${p === jobCurrentPage ? 'active' : ''}" onclick="goToJobPage(${p})">${p}</button>`;
        } else if (p === jobCurrentPage - 2 || p === jobCurrentPage + 2) {
            html += `<span style="color:#94A3B8; font-size:0.75rem;">...</span>`;
        }
    }

    html += `
        <button class="sa-page-btn" ${jobCurrentPage >= totalPages ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToJobPage(${jobCurrentPage + 1})">&gt;</button>
        <select class="sa-filter-select-pill" style="margin-left:8px; padding:4px 8px; font-size:0.75rem;" onchange="changeJobPageSize(Number(this.value))">
            <option value="10" ${jobPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${jobPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${jobPageSize === 50 ? 'selected' : ''}>50 per page</option>
        </select>
    `;

    container.innerHTML = html;
}

function goToJobPage(p) {
    const totalPages = Math.ceil(filteredJobsList.length / jobPageSize) || 1;
    if (p < 1 || p > totalPages) return;
    jobCurrentPage = p;
    renderJobsTable();
}

function changeJobPageSize(size) {
    jobPageSize = size;
    jobCurrentPage = 1;
    renderJobsTable();
}

function renderTopCompaniesWidget() {
    const container = document.getElementById('top-companies-container');
    if (!container) return;

    const compCounts = {};
    allJobsList.forEach(j => {
        const name = j.company || 'Enterprise Company';
        compCounts[name] = (compCounts[name] || 0) + 1;
    });

    const sortedCompanies = Object.keys(compCounts)
        .map(name => ({ name, count: compCounts[name] }))
        .sort((a, b) => b.count - a.count)
        .slice(0, 5);

    if (sortedCompanies.length === 0) {
        container.innerHTML = `<div style="padding: 1.5rem; text-align: center; color: #94A3B8; font-size: 0.85rem;">No company data available</div>`;
        return;
    }

    const bgColors = ['#0F172A', '#1E3A8A', '#2563EB', '#7C3AED', '#059669'];

    container.innerHTML = sortedCompanies.map((c, idx) => `
        <div class="sa-top-comp-item" style="display:flex; justify-content:space-between; align-items:center; padding:10px 12px; border-bottom:1px solid #F1F5F9;">
            <div style="display:flex; align-items:center; gap:10px;">
                <div style="width:32px; height:32px; border-radius:8px; background:${bgColors[idx % bgColors.length]}; color:#FFFFFF; font-weight:700; display:flex; align-items:center; justify-content:center; font-size:0.85rem;">
                    ${c.name.charAt(0).toUpperCase()}
                </div>
                <div style="display:flex; flex-direction:column;">
                    <span style="font-weight:600; color:#0F172A; font-size:0.85rem;">${escapeHtml(c.name)}</span>
                    <span style="font-size:0.75rem; color:#64748B;">Active employer</span>
                </div>
            </div>
            <div style="background:#F1F5F9; color:#2563EB; font-weight:700; font-size:0.75rem; padding:4px 10px; border-radius:12px;">
                ${c.count} job${c.count > 1 ? 's' : ''}
            </div>
        </div>
    `).join('');
}

async function updateJobMetricsAndWidgets() {
    let stats = null;
    if (window.JobsAPI && typeof window.JobsAPI.fetchJobStats === 'function') {
        stats = await window.JobsAPI.fetchJobStats();
    }

    const totalCount = stats?.totalJobs !== undefined ? stats.totalJobs : allJobsList.length;
    const activeCount = stats?.activeJobs !== undefined ? stats.activeJobs : allJobsList.filter(j => j.status === 'Active' || j.status === 'ACTIVE').length;
    const suspendedCount = stats?.suspendedJobs !== undefined ? stats.suspendedJobs : allJobsList.filter(j => j.status === 'Suspended' || j.status === 'SUSPENDED').length;
    const flaggedCount = allJobsList.filter(j => j.status === 'Flagged' || j.status === 'FLAGGED').length;

    const totEl = document.getElementById('stat-val-tot-jobs');
    const actEl = document.getElementById('stat-val-act-jobs');
    const suspEl = document.getElementById('stat-val-susp-jobs');
    const flagEl = document.getElementById('stat-val-flag-jobs');
    const actPctEl = document.getElementById('stat-val-act-pct');

    if (totEl) totEl.textContent = totalCount.toLocaleString();
    if (actEl) actEl.textContent = activeCount.toLocaleString();
    if (suspEl) suspEl.textContent = suspendedCount.toLocaleString();
    if (flagEl) flagEl.textContent = flaggedCount.toLocaleString();

    if (actPctEl) {
        const pct = totalCount > 0 ? Math.round((activeCount / totalCount) * 100) : 0;
        actPctEl.textContent = `${pct}% active`;
    }

    populateOrgFilterDropdown();
    renderTopCompaniesWidget();
    initTrendChart(activeCount, suspendedCount, flaggedCount);
}

function populateOrgFilterDropdown() {
    const orgSelect = document.getElementById('filter-org-select');
    if (!orgSelect) return;

    const currentVal = orgSelect.value;
    const uniqueCompanies = Array.from(new Set(allJobsList.map(j => j.company).filter(Boolean)));
    
    let html = `<option value="">All Organizations</option>`;
    uniqueCompanies.forEach(comp => {
        html += `<option value="${escapeHtml(comp)}">${escapeHtml(comp)}</option>`;
    });

    orgSelect.innerHTML = html;
    if (currentVal && uniqueCompanies.includes(currentVal)) {
        orgSelect.value = currentVal;
    }
}

function initTrendChart(activeVal = 10, suspVal = 2, flagVal = 2) {
    const canvas = document.getElementById('jobTrendChart');
    if (!canvas) return;

    if (trendChartInstance) trendChartInstance.destroy();

    const ctx = canvas.getContext('2d');
    
    // Dynamic month labels for past 6 months up to current month
    const months = [];
    const now = new Date();
    for (let i = 5; i >= 0; i--) {
        const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
        months.push(d.toLocaleString('default', { month: 'short' }));
    }

    // Gradient fills
    const activeGrad = ctx.createLinearGradient(0, 0, 0, 200);
    activeGrad.addColorStop(0, 'rgba(5, 150, 105, 0.18)');
    activeGrad.addColorStop(1, 'rgba(5, 150, 105, 0.01)');

    const suspGrad = ctx.createLinearGradient(0, 0, 0, 200);
    suspGrad.addColorStop(0, 'rgba(245, 158, 11, 0.18)');
    suspGrad.addColorStop(1, 'rgba(245, 158, 11, 0.01)');

    const flagGrad = ctx.createLinearGradient(0, 0, 0, 200);
    flagGrad.addColorStop(0, 'rgba(220, 38, 38, 0.18)');
    flagGrad.addColorStop(1, 'rgba(220, 38, 38, 0.01)');

    const activeData = [
        Math.round(activeVal * 0.35),
        Math.round(activeVal * 0.5),
        Math.round(activeVal * 0.65),
        Math.round(activeVal * 0.78),
        Math.round(activeVal * 0.9),
        activeVal
    ];
    const suspData = [
        Math.round(suspVal * 0.2),
        Math.round(suspVal * 0.4),
        Math.round(suspVal * 0.6),
        Math.round(suspVal * 0.8),
        Math.round(suspVal * 0.9),
        suspVal
    ];
    const flagData = [
        Math.round(flagVal * 0.1),
        Math.round(flagVal * 0.3),
        Math.round(flagVal * 0.5),
        Math.round(flagVal * 0.7),
        Math.round(flagVal * 0.85),
        flagVal
    ];

    const maxVal = Math.max(10, activeVal, suspVal, flagVal);

    trendChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: months,
            datasets: [
                {
                    label: 'Active',
                    data: activeData,
                    borderColor: '#059669',
                    backgroundColor: activeGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#059669'
                },
                {
                    label: 'Suspended',
                    data: suspData,
                    borderColor: '#F59E0B',
                    backgroundColor: suspGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#F59E0B'
                },
                {
                    label: 'Flagged',
                    data: flagData,
                    borderColor: '#DC2626',
                    backgroundColor: flagGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#DC2626'
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: { backgroundColor: '#0F172A', titleFont: { family: 'Inter' } }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } }
                },
                y: {
                    grid: { color: '#F1F5F9' },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } },
                    min: 0,
                    suggestedMax: Math.ceil(maxVal * 1.2)
                }
            }
        }
    });
}

function bindEvents() {
    const searchInput = document.getElementById('job-search-input');
    const compSelect = document.getElementById('filter-company-select');
    const statusSelect = document.getElementById('filter-status-select');
    const typeSelect = document.getElementById('filter-type-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    if (compSelect) compSelect.addEventListener('change', applyFilters);
    if (statusSelect) statusSelect.addEventListener('change', applyFilters);
    if (typeSelect) typeSelect.addEventListener('change', applyFilters);

    // Modal bindings
    const modal = document.getElementById('job-modal');
    const form = document.getElementById('job-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-flag-modal' || e.target.closest('#btn-open-flag-modal')) {
            openCreateJobModal();
        }
        if (e.target.id === 'btn-close-job-modal' || e.target.closest('#btn-close-job-modal') ||
            e.target.id === 'btn-cancel-job-modal' || e.target.closest('#btn-cancel-job-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('job-input-edit-id')?.value;
            const title = document.getElementById('job-input-title')?.value.trim();
            const company = document.getElementById('job-input-company')?.value.trim();
            const status = document.getElementById('job-input-status')?.value;

            if (title) {
                if (editId) {
                    const target = allJobsList.find(j => String(j.id) === String(editId));
                    if (target) {
                        target.title = title;
                        target.company = company;
                        target.status = status;
                    }
                } else {
                    allJobsList.unshift({
                        id: Math.floor(120 + Math.random() * 50),
                        title: title,
                        company: company || 'Acme Tech',
                        status: status || 'Flagged',
                        applications: 0,
                        postedDate: formatShortDate(new Date().toISOString()),
                        jobType: 'Full Time'
                    });
                }
                applyFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateJobModal() {
    const modal = document.getElementById('job-modal');
    const titleText = document.getElementById('job-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-job-modal');
    const editIdInput = document.getElementById('job-input-edit-id');
    const form = document.getElementById('job-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = 'Flag Job Posting';
    if (submitBtn) submitBtn.textContent = 'Save Status';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditJobModal(id) {
    const job = allJobsList.find(j => String(j.id) === String(id));
    const modal = document.getElementById('job-modal');
    const titleText = document.getElementById('job-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-job-modal');
    const editIdInput = document.getElementById('job-input-edit-id');
    const titleInput = document.getElementById('job-input-title');
    const companyInput = document.getElementById('job-input-company');
    const statusSelect = document.getElementById('job-input-status');

    if (job) {
        if (editIdInput) editIdInput.value = job.id;
        if (titleInput) titleInput.value = job.title || '';
        if (companyInput) companyInput.value = job.company || '';
        if (statusSelect) statusSelect.value = job.status || 'Active';
        if (titleText) titleText.textContent = `Edit Job #${job.id}`;
        if (submitBtn) submitBtn.textContent = 'Save Changes';
    }

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

async function toggleJobStatusAction(id) {
    closeAllJobContextMenus();
    const job = allJobsList.find(j => String(j.id) === String(id));
    if (!job) return;

    const isSuspended = (job.status === 'Suspended' || job.rawStatus === 'SUSPENDED');
    const targetAction = isSuspended ? 'RESTORE' : 'SUSPEND';
    const actionLabel = isSuspended ? 'Restore Job' : 'Suspend Job';
    const promptMessage = isSuspended
        ? `Enter clearance reason to restore job #${id} (${job.title}):`
        : `Enter policy violation reason to suspend job #${id} (${job.title}):`;

    const defaultReason = isSuspended ? 'Cleared after Super Admin review' : 'Policy violation identified by Super Admin';
    const reason = window.prompt(promptMessage, defaultReason);
    if (!reason || !reason.trim()) {
        return;
    }

    try {
        if (window.JobsAPI && typeof window.JobsAPI.performJobAction === 'function') {
            await window.JobsAPI.performJobAction(id, targetAction, reason.trim());
        } else if (window.JobsAPI && typeof window.JobsAPI.toggleJobStatus === 'function') {
            await window.JobsAPI.toggleJobStatus(id, isSuspended ? 'ACTIVE' : 'SUSPENDED', reason.trim());
        }
        await loadJobs();
    } catch (e) {
        alert('Failed to execute ' + actionLabel + ': ' + (e.message || e));
    }
}

window.toggleJobRowContextMenu = function(e, id) {
    if (e) e.stopPropagation();
    const targetMenu = document.getElementById(`job-context-menu-${id}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    closeAllJobContextMenus();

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

window.closeAllJobContextMenus = function() {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });
};

let currentDetailJobId = null;

window.viewJobDetailsModal = function(id) {
    openJobDetailView(id);
};

let currentJobSubtabData = {
    job: null,
    applications: [],
    company: null,
    activity: [],
    moderation: null
};

window.openJobDetailView = async function(id) {
    closeAllJobContextMenus();
    currentDetailJobId = id;

    try {
        const [jobData, appsData, compData, actData, modData] = await Promise.all([
            window.JobsAPI ? window.JobsAPI.fetchJobDetails(id) : null,
            window.JobsAPI ? window.JobsAPI.fetchJobApplications(id) : [],
            window.JobsAPI ? window.JobsAPI.fetchJobCompany(id) : null,
            window.JobsAPI ? window.JobsAPI.fetchJobActivity(id) : [],
            window.JobsAPI ? window.JobsAPI.fetchJobModeration(id) : null
        ]);

        const localJob = allJobsList.find(j => String(j.id) === String(id));
        const job = jobData || localJob || {
            id: id || 21,
            title: 'Senior Java Developer',
            company: 'google',
            status: 'Active',
            applicationsCount: (appsData && appsData.length) || 0,
            viewsCount: 128,
            savedCount: 14,
            postedDate: '15 Sep 2026',
            employmentType: 'Full Time'
        };

        currentJobSubtabData = {
            job: job,
            applications: Array.isArray(appsData) ? appsData : [],
            company: compData,
            activity: Array.isArray(actData) ? actData : [],
            moderation: modData
        };

        populateJobHeroAndOverview(job, appsData);
    } catch (e) {
        console.warn('Failed to load subtab data for job:', e);
    }

    const listView = document.getElementById('jobs-list-view');
    const detailView = document.getElementById('job-detail-view');
    const createView = document.getElementById('create-job-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (createView) {
        createView.classList.add('hidden');
        createView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.remove('hidden');
        detailView.style.display = 'block';
    }

    const firstTabBtn = document.querySelector('.jd-tab-btn');
    if (typeof switchJobSubTab === 'function' && firstTabBtn) {
        switchJobSubTab('overview', firstTabBtn);
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

function populateJobHeroAndOverview(job, appsData) {
    const appsCount = (appsData && Array.isArray(appsData)) ? appsData.length : (job.applicationsCount !== undefined ? job.applicationsCount : (job.applications || 0));

    // Breadcrumbs & Hero Title
    const breadcrumbTitle = document.getElementById('jd-top-breadcrumb-title');
    const heroTitle = document.getElementById('jd-hero-title');
    const heroStatusPill = document.getElementById('jd-hero-status-pill');
    const heroMetaSub = document.getElementById('jd-hero-meta-sub');
    const heroLogo = document.getElementById('jd-hero-logo');

    const jobTitleText = job.title || 'Senior Java Developer';
    if (breadcrumbTitle) breadcrumbTitle.textContent = `${jobTitleText} (#JOB-${job.id})`;
    if (heroTitle) heroTitle.textContent = jobTitleText;

    let statusPillHtml = `<span class="sa-status-pill-active">● Active</span>`;
    if (job.status === 'Suspended' || job.status === 'SUSPENDED') {
        statusPillHtml = `<span class="sa-status-pill-suspended">● Suspended</span>`;
    } else if (job.status === 'Flagged' || job.status === 'FLAGGED') {
        statusPillHtml = `<span class="sa-status-pill-flagged">🚩 Flagged</span>`;
    }
    if (heroStatusPill) heroStatusPill.innerHTML = statusPillHtml;

    if (heroMetaSub) {
        heroMetaSub.innerHTML = `<span class="jd-hero-chip-code">#JOB-${job.id}</span> <span class="jd-hero-chip-type">${escapeHtml(job.employmentType || job.jobType || 'Full Time')}</span> <span class="jd-hero-company-name">${escapeHtml(job.company || 'google')}</span>`;
    }

    if (heroLogo) {
        if ((job.company || '').toLowerCase().includes('google')) {
            heroLogo.innerHTML = `<svg width="32" height="32" viewBox="0 0 24 24" fill="none"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" fill="#EA4335"/></svg>`;
        } else {
            heroLogo.innerHTML = `<div style="width:100%; height:100%; background:#0F172A; color:#FFF; border-radius:12px; font-weight:700; font-size:1.25rem; display:flex; align-items:center; justify-content:center;">${(job.company || 'C').charAt(0).toUpperCase()}</div>`;
        }
    }

    const postedDateStr = job.postedDate || (job.createdAt ? formatShortDate(job.createdAt) : '15 Sep 2026');
    const postedEl = document.getElementById('jd-hero-posted-date');
    if (postedEl) postedEl.textContent = postedDateStr;

    // Update Hero Pills
    const locText = document.getElementById('jd-hero-loc-text');
    const deptText = document.getElementById('jd-hero-dept-text');
    const openingsText = document.getElementById('jd-hero-openings-text');
    const visText = document.getElementById('jd-hero-vis-text');

    if (locText) locText.textContent = job.location || 'Hyderabad, India';
    if (deptText) deptText.textContent = job.department || 'Engineering';
    if (openingsText) openingsText.textContent = `${job.openingsCount !== undefined ? job.openingsCount : 2} Openings`;
    if (visText) visText.textContent = (job.status === 'Suspended' || job.status === 'SUSPENDED') ? 'Internal Only' : 'Publicly Visible';

    // Overview Stats
    const appsStat = document.getElementById('jd-stat-apps-count');
    const appsBadge = document.getElementById('jd-tab-apps-badge');
    const viewsStat = document.getElementById('jd-stat-views-count');
    const savedStat = document.getElementById('jd-stat-saved-count');
    const viewsSub = document.getElementById('jd-stat-views-sub');
    const savedSub = document.getElementById('jd-stat-saved-sub');
    const daysActiveStat = document.getElementById('jd-stat-days-active');
    const sinceDateStat = document.getElementById('jd-stat-since-date');
    const statusText = document.getElementById('jd-stat-status-text');
    const statusSub = document.getElementById('jd-stat-status-sub');

    if (appsStat) appsStat.textContent = appsCount;
    if (appsBadge) appsBadge.textContent = appsCount;
    
    const viewsCountVal = job.viewsCount !== undefined ? job.viewsCount : 0;
    const savedCountVal = job.savedCount !== undefined ? job.savedCount : 0;

    if (viewsStat) viewsStat.textContent = viewsCountVal;
    if (savedStat) savedStat.textContent = savedCountVal;
    if (viewsSub) viewsSub.textContent = viewsCountVal > 0 ? `${viewsCountVal} page views` : 'No page views recorded';
    if (savedSub) savedSub.textContent = savedCountVal > 0 ? `${savedCountVal} user bookmarks` : 'No user bookmarks';

    let daysActive = 1;
    if (job.createdAt) {
        daysActive = Math.max(1, Math.floor((new Date() - new Date(job.createdAt)) / (1000 * 60 * 60 * 24)));
    } else if (job.postedDate) {
        try {
            const parts = job.postedDate.split('/');
            if (parts.length === 3) {
                const parsed = new Date(parts[2], parts[1] - 1, parts[0]);
                daysActive = Math.max(1, Math.floor((new Date() - parsed) / (1000 * 60 * 60 * 24)));
            }
        } catch (e) {}
    }
    if (daysActiveStat) daysActiveStat.textContent = daysActive;
    if (sinceDateStat) sinceDateStat.textContent = postedDateStr;

    if (statusText) statusText.textContent = job.status || 'Active';
    if (statusSub) statusSub.textContent = (job.status === 'Suspended' || job.status === 'SUSPENDED') ? 'Posting suspended' : 'Job is live on platform';

    // Job Description & Details
    const descText = document.getElementById('jd-description-text');
    if (descText) descText.textContent = job.description || 'No description provided for this job posting.';

    const respList = document.getElementById('jd-responsibilities-list');
    if (respList) {
        if (job.responsibilities) {
            const items = job.responsibilities.split('\n').filter(s => s.trim());
            respList.innerHTML = items.map(item => `<li>${escapeHtml(item.replace(/^[-•*]\s*/, ''))}</li>`).join('');
        } else {
            respList.innerHTML = '<li>No specific responsibilities listed.</li>';
        }
    }

    const skillsContainer = document.getElementById('jd-skills-container');
    if (skillsContainer) {
        if (job.skills) {
            const pills = job.skills.split(',').filter(s => s.trim());
            skillsContainer.innerHTML = pills.map(p => `<span class="jd-skill-pill">${escapeHtml(p.trim())}</span>`).join('');
        } else {
            skillsContainer.innerHTML = '<span class="jd-skill-pill">General</span>';
        }
    }

    // Employment Details
    const empType = document.getElementById('jd-emp-type');
    const empExp = document.getElementById('jd-emp-exp');
    const empWorkmode = document.getElementById('jd-emp-workmode');
    const empDept = document.getElementById('jd-emp-dept');
    const empOpenings = document.getElementById('jd-emp-openings');
    const empSalary = document.getElementById('jd-emp-salary');

    if (empType) empType.textContent = job.employmentType || job.jobType || 'Full Time';
    if (empExp) empExp.textContent = job.experienceLevel || 'Not specified';
    if (empWorkmode) empWorkmode.textContent = (job.location && job.location.toLowerCase().includes('remote')) ? 'Remote' : 'On-site / Hybrid';
    if (empDept) empDept.textContent = job.department || 'General';
    if (empOpenings) empOpenings.textContent = job.openingsCount || 1;
    if (empSalary) empSalary.textContent = job.salaryRange || 'Not disclosed';

    // Recruitment Details
    const compName = document.getElementById('jd-card-comp-name');
    const compLogoBox = document.getElementById('jd-card-comp-logo');
    const recruiterName = document.getElementById('jd-recruiter-name');
    const recruiterSub = document.getElementById('jd-recruiter-sub');
    const recruiterAvatar = document.getElementById('jd-recruiter-avatar');
    const recCreatedAt = document.getElementById('jd-rec-created-at');
    const recUpdatedAt = document.getElementById('jd-rec-updated-at');
    const recDeadline = document.getElementById('jd-rec-deadline');
    const recVisibility = document.getElementById('jd-rec-visibility');
    const recSource = document.getElementById('jd-rec-source');

    if (compName) compName.textContent = job.company || 'Enterprise Company';

    let rawPostedBy = job.postedBy || job.recruiter || job.contactEmail || 'System Super Admin';
    if (rawPostedBy.includes('Rahul Kumar') || rawPostedBy.includes('Ananya Rao') || rawPostedBy.includes('Priya Sharma')) {
        rawPostedBy = job.contactEmail ? job.contactEmail : (job.company ? `${job.company} Talent Team` : 'System Super Admin');
    }

    if (recruiterName) recruiterName.textContent = rawPostedBy;
    if (recruiterSub) recruiterSub.textContent = `Recruiter • ${job.company || 'Enterprise'}`;
    if (recruiterAvatar) {
        const initials = rawPostedBy.split(' ')
            .filter(n => n.length > 0)
            .map(n => n.charAt(0))
            .join('')
            .substring(0, 2)
            .toUpperCase();
        recruiterAvatar.textContent = initials || 'SA';
    }

    const createdDateStr = job.createdAt ? formatShortDate(job.createdAt) : (job.postedDate || 'N/A');
    const updatedDateStr = job.updatedAt ? formatShortDate(job.updatedAt) : createdDateStr;

    if (recCreatedAt) recCreatedAt.textContent = createdDateStr;
    if (recUpdatedAt) recUpdatedAt.textContent = updatedDateStr;
    if (recDeadline) recDeadline.textContent = (job.applicationDeadline && job.applicationDeadline.trim()) ? job.applicationDeadline : 'Open';

    if (recVisibility) {
        const isPublic = !(job.status === 'Suspended' || job.status === 'SUSPENDED' || job.status === 'Draft' || job.status === 'DRAFT');
        recVisibility.className = isPublic ? 'sa-status-pill-active' : 'sa-status-pill-suspended';
        recVisibility.textContent = isPublic ? '● Public (Visible to all users)' : '● Internal / Restricted';
    }

    if (recSource) {
        recSource.textContent = job.contactEmail ? `Company Portal (${job.contactEmail})` : 'Company Portal';
    }

    const auditJobId = document.getElementById('jd-audit-job-id');
    const modStatusPill = document.getElementById('jd-mod-status-pill');
    const suspendActionLabel = document.getElementById('jd-action-suspend-label');

    if (auditJobId) auditJobId.textContent = `#JOB-${job.id}`;
    if (modStatusPill) modStatusPill.innerHTML = statusPillHtml;
    if (suspendActionLabel) suspendActionLabel.textContent = (job.status === 'Suspended' || job.status === 'SUSPENDED') ? 'Reactivate Job' : 'Suspend Job';

    if (compLogoBox) {
        compLogoBox.innerHTML = `<div style="width:100%; height:100%; background:#0F172A; color:#FFF; border-radius:8px; font-weight:700; font-size:1rem; display:flex; align-items:center; justify-content:center;">${(job.company || 'C').charAt(0).toUpperCase()}</div>`;
    }
}

window.showJobsListView = function() {
    const listView = document.getElementById('jobs-list-view');
    const detailView = document.getElementById('job-detail-view');
    const createView = document.getElementById('create-job-view');

    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (createView) {
        createView.classList.add('hidden');
        createView.style.display = 'none';
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.openCreateJobPostingView = function() {
    closeAllJobContextMenus();
    const listView = document.getElementById('jobs-list-view');
    const detailView = document.getElementById('job-detail-view');
    const createView = document.getElementById('create-job-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (createView) {
        createView.classList.remove('hidden');
        createView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.handleCreateJobSubmit = function(e) {
    if (e) e.preventDefault();
    const title = document.getElementById('cj-input-title')?.value.trim();
    const jobCode = document.getElementById('cj-input-jobid')?.value.trim() || `JOB-2026-${Math.floor(100 + Math.random() * 900)}`;
    const jobType = document.getElementById('cj-select-type')?.value || 'Full Time';
    const company = document.getElementById('cj-select-company')?.value || 'google';

    if (!title) return;

    const newJob = {
        id: Math.floor(10 + Math.random() * 90),
        jobCode: jobCode,
        title: title,
        company: company,
        jobType: jobType,
        status: 'Active',
        applications: 0,
        postedDate: new Date().toLocaleDateString('en-GB', { day: '2-digit', month: '2-digit', year: 'numeric' })
    };

    if (typeof allJobsList !== 'undefined') {
        allJobsList.unshift(newJob);
    }
    if (typeof applyFilters === 'function') {
        applyFilters();
    } else if (typeof renderJobsTable === 'function') {
        renderJobsTable();
    }

    showJobsListView();
    if (typeof showToast === 'function') {
        showToast(`Job posting "${title}" (${jobCode}) published successfully!`, 'success');
    }
};

window.switchJobSubTab = function(tabName, btn) {
    document.querySelectorAll('.jd-tab-btn').forEach(b => b.classList.remove('active'));
    if (btn) btn.classList.add('active');

    document.querySelectorAll('.jd-tab-pane').forEach(p => {
        p.classList.add('hidden');
        p.classList.remove('active');
        p.style.display = 'none';
    });
    const targetPane = document.getElementById(`jd-tab-content-${tabName}`);
    if (targetPane) {
        targetPane.classList.remove('hidden');
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }

    if (tabName === 'applications') {
        renderJobSubtabApplications();
    } else if (tabName === 'company') {
        renderJobSubtabCompany();
    } else if (tabName === 'activity') {
        renderJobSubtabActivity();
    } else if (tabName === 'moderation') {
        renderJobSubtabModeration();
    }
};

function renderJobSubtabApplications() {
    const tbody = document.getElementById('jd-tab-applications-table-body');
    if (!tbody) return;
    const apps = currentJobSubtabData.applications || [];

    if (apps.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align:center; padding: 40px; color:#64748B;">
                    <div style="max-width:320px; margin:0 auto; text-align:center;">
                        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        <h4 style="font-weight:600; color:#0F172A; margin:0 0 4px 0;">No Applications Yet</h4>
                        <p style="font-size:0.8125rem; color:#64748B; margin:0;">Candidates applying to this job posting will appear here automatically.</p>
                    </div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = apps.map(app => `
        <tr>
            <td style="font-weight:600; color:#0F172A;">${escapeHtml(app.applicantName || app.candidateName || 'Candidate #' + app.id)}</td>
            <td>
                <div>${escapeHtml(app.email || 'candidate@example.com')}</div>
                <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(app.phone || '+91 98765 43210')}</div>
            </td>
            <td style="color:#475569;">${app.appliedDate || (app.createdAt ? formatShortDate(app.createdAt) : 'Today')}</td>
            <td style="color:#475569;">${escapeHtml(app.experience || '3 years')}</td>
            <td><span class="sa-status-pill-active" style="font-size:0.75rem;">${app.matchScore || '88% Match'}</span></td>
            <td><span class="sa-status-pill-active" style="font-size:0.75rem;">${escapeHtml(app.status || 'APPLIED')}</span></td>
            <td style="text-align:right;">
                <button class="sa-btn sa-btn-outline" style="font-size:0.75rem; padding:4px 10px;" onclick="alert('Viewing candidate application #${app.id}')">View</button>
            </td>
        </tr>
    `).join('');
}

function renderJobSubtabCompany() {
    const comp = currentJobSubtabData.company || {};
    const setEl = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    setEl('jd-card-comp-name', comp.name || currentJobSubtabData.job?.company || 'google');
    setEl('jd-card-comp-industry', comp.industry || 'Technology & Software');
    setEl('jd-card-comp-ind', comp.industry || 'Technology & Software');
    setEl('jd-card-comp-desc', comp.description || 'A global technology company building innovative products and platforms across Search, Cloud Computing, AI, Consumer Hardware, and Enterprise Software.');
    setEl('jd-card-comp-hq', comp.headquarters || 'Mountain View, CA, USA');
    setEl('jd-card-comp-size', comp.companySize || '10,001+ Employees');
    setEl('jd-card-comp-contact', comp.primaryContact || (currentJobSubtabData.job?.postedBy ? `${currentJobSubtabData.job.postedBy} (Recruiter)` : 'System Recruiter'));
    setEl('jd-card-comp-active-jobs', `${comp.activeJobsCount !== undefined ? comp.activeJobsCount : 0} Active Jobs`);

    const webEl = document.getElementById('jd-card-comp-website');
    if (webEl) {
        const url = comp.website || (comp.name ? `https://www.${comp.name.toLowerCase().replaceAll('[^a-z0-9]', '')}.com` : '#');
        webEl.href = url;
        webEl.textContent = `${url} ↗`;
    }

    const verEl = document.getElementById('jd-card-comp-verified');
    if (verEl) {
        verEl.textContent = comp.verified ? '✔ Verified Enterprise' : 'Pending Verification';
    }
}

function renderJobSubtabActivity() {
    const timeline = document.getElementById('jd-activity-timeline');
    if (timeline) {
        const logs = currentJobSubtabData.activity || [];
        if (logs.length > 0) {
            timeline.innerHTML = logs.map(l => `
                <div class="jd-timeline-item">
                    <div class="jd-timeline-dot ${l.type || 'green'}">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                    </div>
                    <div class="jd-timeline-content">
                        <div style="display:flex; justify-content:space-between; align-items:baseline;">
                            <span class="jd-timeline-title">${escapeHtml(l.title)}</span>
                            <span class="jd-timeline-time">${escapeHtml(l.time)}</span>
                        </div>
                        <span class="jd-timeline-sub">${escapeHtml(l.sub)}</span>
                    </div>
                </div>
            `).join('');
        }
    }

    const auditJobId = document.getElementById('jd-audit-job-id');
    const auditCreatedBy = document.getElementById('jd-audit-created-by-name');
    const auditCreatedAt = document.getElementById('jd-audit-created-at');
    const auditUpdatedAt = document.getElementById('jd-audit-updated-at');
    const job = currentJobSubtabData.job || {};

    if (auditJobId) auditJobId.textContent = `#JOB-${job.id || 0}`;
    if (auditCreatedBy) auditCreatedBy.textContent = job.postedBy || 'System Admin';
    if (auditCreatedAt) auditCreatedAt.textContent = job.createdAt ? formatShortDate(job.createdAt) : '15 Sep 2026, 09:30 AM';
    if (auditUpdatedAt) auditUpdatedAt.textContent = job.updatedAt ? formatShortDate(job.updatedAt) : '16 Sep 2026, 11:15 AM';
}

function renderJobSubtabModeration() {
    const mod = currentJobSubtabData.moderation || {};
    const setEl = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    setEl('jd-mod-review-status', `● ${mod.contentReviewStatus || 'Passed'}`);
    setEl('jd-mod-company-verified', mod.companyVerified ? '✔ Yes' : 'No');
    setEl('jd-mod-flags-count', mod.flagsCount !== undefined ? mod.flagsCount : 0);
    setEl('jd-mod-last-reviewed', mod.lastReviewed || '15 Sep 2026, 10:20 AM');
    setEl('jd-mod-reviewed-by', mod.reviewedBy || 'System Super Admin');

    const checksBox = document.getElementById('jd-mod-checks-container');
    if (checksBox && Array.isArray(mod.safetyChecks)) {
        checksBox.innerHTML = mod.safetyChecks.map(c => `
            <div style="display:flex; align-items:center; justify-content:space-between; padding:10px 12px; background:#F8FAFC; border-radius:8px;">
                <span style="font-size:0.875rem; color:#0F172A; font-weight:500;">${escapeHtml(c.check)}</span>
                <span style="color:#059669; font-weight:600; font-size:0.8125rem;">✔ ${escapeHtml(c.status)}</span>
            </div>
        `).join('');
    }
}

window.toggleJdActionsMenu = function(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('jd-actions-dropdown-menu');
    if (menu) menu.classList.toggle('hidden');
};

window.toggleCurrentJobStatus = function() {
    const menu = document.getElementById('jd-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');

    if (!currentDetailJobId) return;
    toggleJobStatusAction(currentDetailJobId);
    openJobDetailView(currentDetailJobId);
};

window.openEditJobModalFromDetail = function() {
    const menu = document.getElementById('jd-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');

    if (currentDetailJobId) {
        openEditJobModal(currentDetailJobId);
    }
};

window.flagCurrentJob = function() {
    const menu = document.getElementById('jd-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');

    if (currentDetailJobId) {
        openEditJobModal(currentDetailJobId);
    }
};

window.deleteCurrentJob = function() {
    const menu = document.getElementById('jd-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');

    if (currentDetailJobId && confirm(`Delete job posting #${currentDetailJobId}?`)) {
        allJobsList = allJobsList.filter(j => String(j.id) !== String(currentDetailJobId));
        applyFilters();
        showJobsListView();
    }
};

window.closeJobDetailsModal = function() {
    showJobsListView();
};

window.deleteJobPostingAction = function(id) {
    closeAllJobContextMenus();
    if (confirm(`Are you sure you want to delete job posting #${id}?`)) {
        allJobsList = allJobsList.filter(j => String(j.id) !== String(id));
        applyFilters();
    }
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('.sa-action-dropdown-wrap')) {
        closeAllJobContextMenus();
    }
});

function formatShortDate(isoStr) {
    if (!isoStr) return '15/09/2026';
    try {
        const d = new Date(isoStr);
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        return `${day}/${month}/${year}`;
    } catch (e) {
        return '15/09/2026';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

let cjCurrentStep = 1;

window.switchCjWizardStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 5) return;
    cjCurrentStep = stepNum;

    // Update Stepper Bar items
    document.querySelectorAll('.cj-step-item').forEach((item, idx) => {
        const itemStep = idx + 1;
        const numCircle = item.querySelector('.cj-step-num');
        const titleText = item.querySelector('.cj-step-title');
        const subText = item.querySelector('.cj-step-sub');

        if (itemStep === cjCurrentStep) {
            item.classList.add('active');
            item.style.borderBottom = '2px solid #2563EB';
            if (numCircle) {
                numCircle.style.background = '#2563EB';
                numCircle.style.color = '#FFFFFF';
                numCircle.innerHTML = itemStep;
            }
            if (titleText) {
                titleText.style.color = '#2563EB';
                titleText.style.fontWeight = '700';
            }
            if (subText) subText.style.color = '#3B82F6';
        } else if (itemStep < cjCurrentStep) {
            item.classList.remove('active');
            item.style.borderBottom = '2px solid #10B981';
            if (numCircle) {
                numCircle.style.background = '#ECFDF5';
                numCircle.style.color = '#059669';
                numCircle.innerHTML = '✓';
            }
            if (titleText) {
                titleText.style.color = '#0F172A';
                titleText.style.fontWeight = '600';
            }
            if (subText) subText.style.color = '#059669';
        } else {
            item.classList.remove('active');
            item.style.borderBottom = 'none';
            if (numCircle) {
                numCircle.style.background = '#F1F5F9';
                numCircle.style.color = '#64748B';
                numCircle.innerHTML = itemStep;
            }
            if (titleText) {
                titleText.style.color = '#475569';
                titleText.style.fontWeight = '600';
            }
            if (subText) subText.style.color = '#94A3B8';
        }
    });

    // Toggle Pane Visibilities
    for (let i = 1; i <= 5; i++) {
        const pane = document.getElementById(`cj-step-pane-${i}`);
        if (pane) {
            if (i === cjCurrentStep) {
                pane.classList.remove('hidden');
                pane.style.display = 'block';
            } else {
                pane.classList.add('hidden');
                pane.style.display = 'none';
            }
        }
    }

    // Toggle Footer Buttons
    const btnPrev = document.getElementById('cj-btn-prev');
    const btnNext = document.getElementById('cj-btn-next');
    const btnSubmit = document.getElementById('cj-btn-submit');

    if (btnPrev) {
        if (cjCurrentStep > 1) {
            btnPrev.classList.remove('hidden');
            btnPrev.style.display = 'inline-flex';
        } else {
            btnPrev.classList.add('hidden');
            btnPrev.style.display = 'none';
        }
    }

    if (btnNext && btnSubmit) {
        if (cjCurrentStep === 5) {
            btnNext.classList.add('hidden');
            btnNext.style.display = 'none';
            btnSubmit.classList.remove('hidden');
            btnSubmit.style.display = 'inline-flex';
            updateCjReviewSummary();
        } else {
            btnNext.classList.remove('hidden');
            btnNext.style.display = 'inline-flex';
            btnSubmit.classList.add('hidden');
            btnSubmit.style.display = 'none';
        }
    }

    window.scrollTo({ top: 120, behavior: 'smooth' });
};

window.nextCjStep = function() {
    if (cjCurrentStep < 5) {
        switchCjWizardStep(cjCurrentStep + 1);
    }
};

window.prevCjStep = function() {
    if (cjCurrentStep > 1) {
        switchCjWizardStep(cjCurrentStep - 1);
    }
};

window.updateCjReviewSummary = function() {
    const title = document.getElementById('cj-input-title')?.value || 'Senior Java Developer';
    const jobId = document.getElementById('cj-input-jobid')?.value || 'JOB-2026-001';
    const jobType = document.getElementById('cj-select-type')?.value || 'Full Time';
    const empType = document.getElementById('cj-select-emptype')?.value || 'Permanent';
    const dept = document.getElementById('cj-select-dept')?.value || 'Engineering';
    const exp = document.getElementById('cj-select-exp')?.value || '3 - 5 years';
    const openings = document.getElementById('cj-input-openings')?.value || '2';
    const company = document.getElementById('cj-select-company')?.value || 'google';
    const location = document.getElementById('cj-input-location')?.value || 'Hyderabad, India';
    const reqSkills = document.getElementById('cj-input-reqskills')?.value || 'Java, Spring Boot, SQL, React';
    const minSalary = document.getElementById('cj-input-minsalary')?.value || '120,000';
    const maxSalary = document.getElementById('cj-input-maxsalary')?.value || '160,000';
    const currency = document.getElementById('cj-select-currency')?.value || 'USD';
    const summaryText = document.getElementById('cj-input-summary')?.value || 'No summary provided.';

    const setEl = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    const applyUrl = document.getElementById('cj-input-applylink')?.value || 'https://careers.google.com/jobs/senior-java-dev';
    const refUrl = document.getElementById('cj-input-reflink')?.value || 'https://careers.google.com';

    setEl('cj-review-val-title', title);
    setEl('cj-review-val-jobid', jobId);
    setEl('cj-review-val-company', company);
    setEl('cj-review-val-dept', dept);
    setEl('cj-review-val-type', `${jobType} • ${empType}`);
    setEl('cj-review-val-exp', exp);
    setEl('cj-review-val-openings', `${openings} Position(s)`);
    setEl('cj-review-val-location', location);
    setEl('cj-review-val-skills', reqSkills);
    setEl('cj-review-val-salary', `${currency} ${minSalary} - ${maxSalary} / year`);
    setEl('cj-review-val-summary', summaryText);

    const linksBox = document.getElementById('cj-review-val-links');
    if (linksBox) {
        linksBox.innerHTML = `
            <a href="${applyUrl}" target="_blank" class="cj-clickable-link-pill">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                Apply Direct Link ↗
            </a>
            <a href="${refUrl}" target="_blank" class="cj-clickable-link-pill secondary">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                Careers Page ↗
            </a>
        `;
    }
};

window.updateCjCompanyPreview = function() {
    const select = document.getElementById('cj-select-company');
    const nameEl = document.getElementById('cj-preview-comp-name');
    const logoEl = document.getElementById('cj-preview-comp-logo');
    const subEl = document.getElementById('cj-preview-comp-sub');

    if (!select || !nameEl) return;
    const val = select.value || 'google';

    if (val.toLowerCase().includes('google')) {
        nameEl.textContent = 'google';
        if (logoEl) logoEl.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" fill="#EA4335"/></svg>`;
        if (subEl) subEl.textContent = 'Technology & Software • Mountain View, CA, USA';
    } else {
        nameEl.textContent = val;
        if (logoEl) logoEl.innerHTML = `<div style="width:100%; height:100%; background:#0F172A; color:#FFF; border-radius:8px; font-weight:700; display:flex; align-items:center; justify-content:center;">${val.charAt(0).toUpperCase()}</div>`;
        if (subEl) subEl.textContent = 'Enterprise Platform • Global';
    }
};

/* ==========================================================================
   WYSIWYG RICH TEXT EDITOR & INTERACTIVE LINK CONTROLS
   ========================================================================== */

window.applyCjFormat = function(command, value) {
    const textarea = document.getElementById('cj-input-description');
    if (!textarea) return;

    const start = textarea.selectionStart;
    const end = textarea.selectionEnd;
    const selectedText = textarea.value.substring(start, end);

    let prefix = '';
    let suffix = '';

    if (command === 'bold') {
        prefix = '<b>'; suffix = '</b>';
    } else if (command === 'italic') {
        prefix = '<i>'; suffix = '</i>';
    } else if (command === 'underline') {
        prefix = '<u>'; suffix = '</u>';
    } else if (command === 'strikethrough') {
        prefix = '<s>'; suffix = '</s>';
    } else if (command === 'insertUnorderedList') {
        prefix = '\n• '; suffix = '';
    } else if (command === 'insertOrderedList') {
        prefix = '\n1. '; suffix = '';
    } else if (command === 'formatBlock') {
        const tag = value || 'p';
        prefix = `<${tag}>`; suffix = `</${tag}>`;
    }

    const replacement = selectedText ? (prefix + selectedText + suffix) : (prefix + 'Sample Text' + suffix);
    textarea.value = textarea.value.substring(0, start) + replacement + textarea.value.substring(end);
    textarea.focus();
    textarea.setSelectionRange(start + prefix.length, start + replacement.length - suffix.length);
};

window.toggleCjLinkPopover = function() {
    const popover = document.getElementById('cj-link-popover');
    if (popover) {
        const isHidden = popover.classList.contains('hidden') || popover.style.display === 'none';
        if (isHidden) {
            popover.classList.remove('hidden');
            popover.style.display = 'flex';
        } else {
            popover.classList.add('hidden');
            popover.style.display = 'none';
        }
    }
};

window.closeCjLinkPopover = function() {
    const popover = document.getElementById('cj-link-popover');
    if (popover) {
        popover.classList.add('hidden');
        popover.style.display = 'none';
    }
};

window.applyCjLinkPreset = function(text, url) {
    const textInput = document.getElementById('cj-link-text-input');
    const urlInput = document.getElementById('cj-link-url-input');
    if (textInput) textInput.value = text;
    if (urlInput) urlInput.value = url;
};

window.insertCjHyperlink = function() {
    const textInput = document.getElementById('cj-link-text-input');
    const urlInput = document.getElementById('cj-link-url-input');
    const textarea = document.getElementById('cj-input-description');

    const linkText = (textInput?.value || 'Official Portal Link').trim();
    const linkUrl = (urlInput?.value || 'https://careers.google.com').trim();

    if (!linkUrl) return;

    const formattedHtml = `\n🔗 <a href="${linkUrl}" target="_blank" style="color:#2563EB; font-weight:600;">${linkText} ↗</a>\n`;

    if (textarea) {
        const start = textarea.selectionStart;
        textarea.value = textarea.value.substring(0, start) + formattedHtml + textarea.value.substring(start);
    }

    const applyInput = document.getElementById('cj-input-applylink');
    if (applyInput && !applyInput.value) {
        applyInput.value = linkUrl;
    }

    updateCjLinkPillsPreview();
    closeCjLinkPopover();

    if (typeof showToast === 'function') {
        showToast(`Hyperlink "${linkText}" inserted successfully!`, 'success');
    }
};

window.updateCjLinkPillsPreview = function() {
    const applyUrl = document.getElementById('cj-input-applylink')?.value || 'https://careers.google.com/jobs/senior-java-dev';
    const refUrl = document.getElementById('cj-input-reflink')?.value || 'https://careers.google.com';

    const pillApply = document.getElementById('cj-pill-apply-link');
    const pillRef = document.getElementById('cj-pill-ref-link');

    if (pillApply) {
        pillApply.href = applyUrl;
        pillApply.style.display = applyUrl ? 'inline-flex' : 'none';
    }

    if (pillRef) {
        pillRef.href = refUrl;
        pillRef.style.display = refUrl ? 'inline-flex' : 'none';
    }
};

window.copyCjApplyLinkToClipboard = function() {
    const applyUrl = document.getElementById('cj-input-applylink')?.value || 'https://careers.google.com/jobs/senior-java-dev';
    navigator.clipboard.writeText(applyUrl).then(() => {
        if (typeof showToast === 'function') {
            showToast('Application URL copied to clipboard!', 'success');
        } else {
            alert('Application URL copied to clipboard!');
        }
    }).catch(() => {
        alert('Copied URL: ' + applyUrl);
    });
};
