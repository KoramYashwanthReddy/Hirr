import { storage } from '../core/storage.js';
import { companyApi } from '../api/company-api.js';

let currentCompanyId = null;
let currentModalStep = 1;
let currentVerificationData = null;

document.addEventListener('DOMContentLoaded', async () => {
    // 1. User authentication & Header update
    const user = storage.getUser() || { name: 'Bhopal Reddy', role: 'COMPANY_OWNER' };
    setupUserProfile(user);

    // 2. Date Widget Setup
    setupDateWidget();

    // 3. Initialize Charts with Chart.js
    initOverviewLineChart();
    initStatusDonutChart();

    // 4. Setup Interactivity, Nav Handlers & Modal Popups
    setupNavHandlers();
    setupMobileMenu();
    setupModalHandlers();
    setupTeamSectionHandlers();
    setupInterviewDetailsModalHandlers();
    setupScheduleInterviewModalHandlers();
    setupCandidateProfileModalHandlers();

    // 5. Try fetching real data from backend API with fallback to company ID 1
    try {
        const memberships = await companyApi.getMyMemberships();
        if (memberships && memberships.data && memberships.data.length > 0) {
            currentCompanyId = memberships.data[0].companyId;
        } else {
            currentCompanyId = 1;
        }
    } catch (e) {
        console.warn('getMyMemberships failed, defaulting currentCompanyId to 1:', e);
        currentCompanyId = 1;
    }

    if (currentCompanyId) {
        try {
            const stats = await companyApi.getDashboard(currentCompanyId);
            if (stats && stats.data) {
                updateDashboardStats(stats.data);
            }
        } catch (e) {
            console.warn('Could not load dashboard stats:', e);
        }

        loadVerificationData(currentCompanyId);
        await loadTeamSectionData(currentCompanyId);
        await loadJobsSectionData(currentCompanyId);
        await loadApplicationsSectionData(currentCompanyId);
    }
});

function showToast(message, type = 'success') {
    let container = document.getElementById('co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'co-toast-container';
        container.style.cssText = 'position:fixed; top:24px; right:24px; z-index:999999; display:flex; flex-direction:column; gap:10px; max-width:420px; width:calc(100vw - 48px); pointer-events:none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.style.cssText = 'pointer-events:auto; display:flex; align-items:center; justify-content:space-between; gap:12px; padding:12px 16px; border-radius:10px; font-size:0.84375rem; font-weight:600; box-shadow:0 10px 25px -5px rgba(15,23,42,0.15), 0 4px 6px -2px rgba(15,23,42,0.05); transition:all 0.3s cubic-bezier(0.16, 1, 0.3, 1); opacity:0; transform:translateX(30px);';

    let iconSvg = '';
    if (type === 'success') {
        toast.style.backgroundColor = '#ECFDF5';
        toast.style.color = '#065F46';
        toast.style.border = '1px solid #A7F3D0';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2.5" style="flex-shrink:0;"><polyline points="20 6 9 17 4 12"/></svg>`;
    } else if (type === 'error') {
        toast.style.backgroundColor = '#FEF2F2';
        toast.style.color = '#991B1B';
        toast.style.border = '1px solid #FCA5A5';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2.5" style="flex-shrink:0;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>`;
    } else {
        toast.style.backgroundColor = '#EFF6FF';
        toast.style.color = '#1E40AF';
        toast.style.border = '1px solid #BFDBFE';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5" style="flex-shrink:0;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`;
    }

    toast.innerHTML = `
        <div style="display:flex; align-items:center; gap:10px; overflow:hidden;">
            ${iconSvg}
            <span style="word-break:break-word;">${message}</span>
        </div>
        <button type="button" style="background:none; border:none; color:inherit; font-size:1.1rem; cursor:pointer; opacity:0.7; padding:0; line-height:1;" onclick="this.parentElement.remove()">✕</button>
    `;

    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateX(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(30px)';
        setTimeout(() => toast.remove(), 300);
    }, 4500);
}

function setupUserProfile(user) {
    const userNameEl = document.getElementById('user-profile-name');
    const greetingNameEl = document.getElementById('greeting-user-name');
    const avatarCircle = document.getElementById('user-avatar-circle');

    const displayName = user.name || 'Bhopal Reddy';
    const firstName = displayName.split(' ')[0];

    if (userNameEl) userNameEl.textContent = displayName;
    if (greetingNameEl) greetingNameEl.textContent = firstName;
    
    if (avatarCircle) {
        const initials = displayName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        avatarCircle.textContent = initials || 'B';
    }
}

function setupDateWidget() {
    const dateStrEl = document.getElementById('date-card-string');
    if (!dateStrEl) return;

    const now = new Date();
    const options = { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' };
    const formatted = now.toLocaleDateString('en-GB', options);
    dateStrEl.textContent = formatted;
}

function initOverviewLineChart() {
    const ctx = document.getElementById('lineChartOverview');
    if (!ctx) return;

    const chartContext = ctx.getContext('2d');

    const gradBlue = chartContext.createLinearGradient(0, 0, 0, 220);
    gradBlue.addColorStop(0, 'rgba(59, 130, 246, 0.25)');
    gradBlue.addColorStop(1, 'rgba(59, 130, 246, 0.0)');

    const gradGreen = chartContext.createLinearGradient(0, 0, 0, 220);
    gradGreen.addColorStop(0, 'rgba(16, 185, 129, 0.22)');
    gradGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

    const gradPurple = chartContext.createLinearGradient(0, 0, 0, 220);
    gradPurple.addColorStop(0, 'rgba(139, 92, 246, 0.2)');
    gradPurple.addColorStop(1, 'rgba(139, 92, 246, 0.0)');

    new Chart(ctx, {
        type: 'line',
        data: {
            labels: ['Sep 1', 'Sep 2', 'Sep 3', 'Sep 4', 'Sep 5', 'Sep 6', 'Sep 7'],
            datasets: [
                {
                    label: 'Applications',
                    data: [25, 36, 48, 42, 54, 46, 72],
                    borderColor: '#3B82F6',
                    backgroundColor: gradBlue,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#3B82F6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Shortlisted',
                    data: [10, 15, 22, 24, 30, 28, 38],
                    borderColor: '#10B981',
                    backgroundColor: gradGreen,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#10B981',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Interviews',
                    data: [4, 6, 10, 11, 12, 14, 18],
                    borderColor: '#8B5CF6',
                    backgroundColor: gradPurple,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#8B5CF6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    mode: 'index',
                    intersect: false,
                    backgroundColor: '#0F172A',
                    titleColor: '#FFFFFF',
                    bodyColor: '#94A3B8',
                    padding: 12,
                    cornerRadius: 8
                }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } }
                },
                y: {
                    min: 0,
                    max: 80,
                    ticks: { stepSize: 20, color: '#94A3B8', font: { size: 11, family: 'Inter' } },
                    grid: { color: '#F1F5F9', drawBorder: false }
                }
            }
        }
    });
}

function initStatusDonutChart() {
    const ctx = document.getElementById('donutChartStatus');
    if (!ctx) return;

    new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['New', 'Under Review', 'Shortlisted', 'Interviewed', 'Hired'],
            datasets: [{
                data: [96, 72, 48, 24, 8],
                backgroundColor: ['#3B82F6', '#38BDF8', '#10B981', '#F97316', '#EAB308'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: '76%',
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    padding: 10,
                    cornerRadius: 8,
                    callbacks: {
                        label: function(context) {
                            const total = context.dataset.data.reduce((a, b) => a + b, 0);
                            const val = context.raw;
                            const pct = Math.round((val / total) * 100);
                            return ` ${context.label}: ${val} (${pct}%)`;
                        }
                    }
                }
            }
        }
    });
}

function setupNavHandlers() {
    const navItems = document.querySelectorAll('.co-nav-item');
    const viewSections = document.querySelectorAll('.co-view-section');

    navItems.forEach(item => {
        item.addEventListener('click', (e) => {
            const targetId = item.getAttribute('data-target');
            
            navItems.forEach(i => i.classList.remove('active'));
            item.classList.add('active');

            if (targetId && document.getElementById(targetId)) {
                viewSections.forEach(sec => sec.classList.remove('active'));
                const targetSec = document.getElementById(targetId);
                targetSec.classList.add('active');

                if (targetId === 'view-verification' && currentCompanyId) {
                    loadVerificationData(currentCompanyId);
                } else if (targetId === 'view-team' && currentCompanyId) {
                    loadTeamSectionData(currentCompanyId);
                } else if (targetId === 'view-jobs' && currentCompanyId) {
                    loadJobsSectionData(currentCompanyId);
                } else if (targetId === 'view-applications') {
                    initAppSourceDonutChart();
                } else if (targetId === 'view-interviews') {
                    loadInterviewsSectionData();
                }
            }
        });
    });

    const hash = window.location.hash.replace('#', '');
    if (hash === 'verification') {
        const verifNavItem = document.querySelector('.co-nav-item[data-target="view-verification"]');
        if (verifNavItem) verifNavItem.click();
    } else if (hash === 'team') {
        const teamNavItem = document.querySelector('.co-nav-item[data-target="view-team"]');
        if (teamNavItem) teamNavItem.click();
    } else if (hash === 'jobs') {
        const jobsNavItem = document.querySelector('.co-nav-item[data-target="view-jobs"]');
        if (jobsNavItem) jobsNavItem.click();
    } else if (hash === 'applications') {
        const appNavItem = document.querySelector('.co-nav-item[data-target="view-applications"]');
        if (appNavItem) appNavItem.click();
    } else if (hash === 'interviews') {
        const intNavItem = document.querySelector('.co-nav-item[data-target="view-interviews"]');
        if (intNavItem) intNavItem.click();
    }

    setupJobsSectionHandlers();
    setupApplicationsSectionHandlers();
    setupInterviewsSectionHandlers();
}

function setupJobsSectionHandlers() {
    // 1. Tab switching handlers
    const tabBtns = document.querySelectorAll('.jb-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            filterJobsTable();
        });
    });

    // 2. Search & Select filter inputs
    const searchInput = document.getElementById('jb-search-input');
    const deptSelect = document.getElementById('jb-filter-dept');
    const locSelect = document.getElementById('jb-filter-location');
    const statusSelect = document.getElementById('jb-filter-status');

    if (searchInput) searchInput.addEventListener('input', filterJobsTable);
    if (deptSelect) deptSelect.addEventListener('change', filterJobsTable);
    if (locSelect) locSelect.addEventListener('change', filterJobsTable);
    if (statusSelect) statusSelect.addEventListener('change', filterJobsTable);

    // 3. Create job trigger buttons
    document.querySelectorAll('.btn-trigger-create-job').forEach(btn => {
        btn.addEventListener('click', () => {
            openCreateJobModal();
        });
    });

    // 4. View job modal handlers
    setupViewJobModalHandlers();

    // 5. Job Row Action Menu (Three Dots ⋮) handler
    setupJobRowActionDropdown();

    // 6. Pagination button handlers with smooth animation
    const paginationContainer = document.getElementById('jb-pagination-container');
    if (paginationContainer) {
        paginationContainer.addEventListener('click', (e) => {
            const btn = e.target.closest('.jb-page-btn');
            if (!btn || btn.disabled || btn.classList.contains('disabled')) return;

            let targetPage = currentJobsPage;
            if (btn.id === 'jb-page-prev') {
                targetPage = Math.max(1, currentJobsPage - 1);
            } else if (btn.id === 'jb-page-next') {
                targetPage = currentJobsPage + 1;
            } else if (btn.hasAttribute('data-page')) {
                targetPage = parseInt(btn.getAttribute('data-page'), 10);
            }

            if (targetPage !== currentJobsPage) {
                const tbody = document.getElementById('jb-table-body');
                if (tbody) tbody.classList.add('page-transition');
                currentJobsPage = targetPage;
                setTimeout(() => {
                    filterJobsTable();
                    if (tbody) tbody.classList.remove('page-transition');
                }, 140);
            }
        });
    }
}

async function loadJobsSectionData(companyId) {
    if (!companyId) return;

    // 1. Fetch Stats
    try {
        const statsRes = await companyApi.getCompanyJobStats(companyId);
        if (statsRes && statsRes.data) {
            const s = statsRes.data;
            const totalEl = document.getElementById('jb-stat-total-val');
            const activeEl = document.getElementById('jb-stat-active-val');
            const pausedEl = document.getElementById('jb-stat-paused-val');
            const closedEl = document.getElementById('jb-stat-closed-val');

            if (totalEl) totalEl.textContent = s.totalJobs ?? 0;
            if (activeEl) activeEl.textContent = s.activeJobs ?? 0;
            if (pausedEl) pausedEl.textContent = s.pausedJobs ?? 0;
            if (closedEl) closedEl.textContent = s.closedJobs ?? 0;
        }
    } catch (e) {
        console.warn('Failed to fetch company job stats:', e);
    }

    // 2. Fetch Jobs List
    try {
        const jobsRes = await companyApi.getCompanyJobs(companyId);
        if (jobsRes && jobsRes.data) {
            const jobsList = Array.isArray(jobsRes.data) ? jobsRes.data : (jobsRes.data.content || []);
            renderJobsTable(jobsList);
        }
    } catch (e) {
        console.warn('Failed to fetch company jobs:', e);
    }
}

function renderJobsTable(jobs) {
    const tbody = document.getElementById('jb-table-body');
    if (!tbody) return;

    if (!jobs || jobs.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align:center; padding: 36px; color: #64748B;">
                    <div style="font-weight:600; font-size:1rem; margin-bottom:4px;">No jobs found</div>
                    <div style="font-size:0.8125rem;">Create a new job posting to get started.</div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = jobs.map(job => {
        const status = job.status || 'Active';
        const statusLower = status.toLowerCase();
        const statusClass = statusLower === 'active' ? 'active' : statusLower === 'paused' ? 'paused' : statusLower === 'draft' ? 'draft' : 'closed';
        const formattedStatus = status.charAt(0).toUpperCase() + status.slice(1).toLowerCase();

        const title = escapeHtml(job.title || 'Job Posting');
        const jobCode = escapeHtml(job.reqCode || job.jobCode || '#HIRR-000');
        const dept = escapeHtml(job.department || 'General');
        const location = escapeHtml(job.location || 'Remote');
        const workMode = escapeHtml(job.workMode || 'Full-time');
        const appsCount = job.applicationsCount ?? job.applicationCount ?? 0;
        const createdDate = job.createdOnFormatted || job.createdAtFormatted || 'Recently';

        return `
            <tr data-status="${formattedStatus}" data-dept="${dept}" data-title="${title}" data-job-id="${job.id}">
                <td>
                    <div class="jb-title-cell">
                        <div class="jb-job-name">${title}</div>
                        <div class="jb-job-code">${jobCode}</div>
                    </div>
                </td>
                <td class="jb-text-muted">${dept}</td>
                <td>
                    <div class="jb-loc-cell">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        <div>
                            <div class="jb-loc-city">${location}</div>
                            <div class="jb-loc-type">${workMode}</div>
                        </div>
                    </div>
                </td>
                <td class="jb-apps-count">${appsCount}</td>
                <td><span class="jb-status-badge ${statusClass}">${formattedStatus}</span></td>
                <td class="jb-text-muted">${createdDate}</td>
                <td style="text-align: right;">
                    <div class="jb-actions-cell">
                        <button class="jb-btn-view" data-job-id="${job.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            <span>View</span>
                        </button>
                        <button class="jb-btn-more" data-job-id="${job.id}">⋮</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    filterJobsTable();
}

let pendingJobConfirmAction = null;

function openJobActionConfirmModal(actionType, row) {
    if (!row) return;
    const modal = document.getElementById('modal-job-action-confirm');
    if (!modal) return;

    pendingJobConfirmAction = { actionType, row };

    const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
    const statusBadge = row.querySelector('.jb-status-badge');
    const currentStatus = (statusBadge?.textContent || '').trim().toLowerCase();

    const iconWrapper = document.getElementById('job-confirm-icon-wrapper');
    const titleEl = document.getElementById('job-confirm-modal-title');
    const subtitleEl = document.getElementById('job-confirm-modal-subtitle');
    const msgEl = document.getElementById('job-confirm-message');
    const submitBtn = document.getElementById('btn-submit-job-confirm');

    if (actionType === 'toggle-status') {
        const isPaused = currentStatus === 'paused';
        if (isPaused) {
            if (titleEl) titleEl.textContent = 'Resume Job Posting';
            if (subtitleEl) subtitleEl.textContent = 'Reactivate this job for candidate applications';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to resume the job posting for <strong>"${escapeHtml(title)}"</strong>? This will make it active and visible to candidates again.`;
            if (submitBtn) {
                submitBtn.textContent = 'Resume Posting';
                submitBtn.style.backgroundColor = '#10B981';
                submitBtn.style.boxShadow = '0 4px 12px -2px rgba(16, 185, 129, 0.4)';
            }
            if (iconWrapper) {
                iconWrapper.style.backgroundColor = '#ECFDF5';
                iconWrapper.style.color = '#10B981';
                iconWrapper.style.borderColor = '#A7F3D0';
                iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polygon points="5 3 19 12 5 21 5 3"/></svg>`;
            }
        } else {
            if (titleEl) titleEl.textContent = 'Pause Job Posting';
            if (subtitleEl) subtitleEl.textContent = 'Temporarily pause candidate applications';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to pause the job posting for <strong>"${escapeHtml(title)}"</strong>? This will temporarily hide it from active candidate searches.`;
            if (submitBtn) {
                submitBtn.textContent = 'Pause Posting';
                submitBtn.style.backgroundColor = '#F59E0B';
                submitBtn.style.boxShadow = '0 4px 12px -2px rgba(245, 158, 11, 0.4)';
            }
            if (iconWrapper) {
                iconWrapper.style.backgroundColor = '#FEF3C7';
                iconWrapper.style.color = '#D97706';
                iconWrapper.style.borderColor = '#FDE68A';
                iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>`;
            }
        }
    } else if (actionType === 'clone') {
        if (titleEl) titleEl.textContent = 'Clone Job Posting';
        if (subtitleEl) subtitleEl.textContent = 'Duplicate job details into new draft';
        if (msgEl) msgEl.innerHTML = `Are you sure you want to create a duplicate copy of <strong>"${escapeHtml(title)}"</strong>? The job creation modal will launch pre-filled.`;
        if (submitBtn) {
            submitBtn.textContent = 'Clone Job';
            submitBtn.style.backgroundColor = '#2563EB';
            submitBtn.style.boxShadow = '0 4px 12px -2px rgba(37, 99, 235, 0.4)';
        }
        if (iconWrapper) {
            iconWrapper.style.backgroundColor = '#EFF6FF';
            iconWrapper.style.color = '#2563EB';
            iconWrapper.style.borderColor = '#BFDBFE';
            iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>`;
        }
    } else if (actionType === 'close') {
        if (titleEl) titleEl.textContent = 'Close Job Posting';
        if (subtitleEl) subtitleEl.textContent = 'Permanently close this job opening';
        if (msgEl) msgEl.innerHTML = `Are you sure you want to close the job posting for <strong>"${escapeHtml(title)}"</strong>? Closed jobs can no longer receive new candidate applications.`;
        if (submitBtn) {
            submitBtn.textContent = 'Close Posting';
            submitBtn.style.backgroundColor = '#EF4444';
            submitBtn.style.boxShadow = '0 4px 12px -2px rgba(239, 68, 68, 0.4)';
        }
        if (iconWrapper) {
            iconWrapper.style.backgroundColor = '#FEF2F2';
            iconWrapper.style.color = '#EF4444';
            iconWrapper.style.borderColor = '#FCA5A5';
            iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`;
        }
    }

    modal.classList.add('show', 'active');
}

function closeJobActionConfirmModal() {
    const modal = document.getElementById('modal-job-action-confirm');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
    pendingJobConfirmAction = null;
}

function setupJobRowActionDropdown() {
    const dropdown = document.getElementById('jb-row-action-dropdown');
    if (!dropdown) return;

    let activeJobRow = null;

    document.addEventListener('click', (e) => {
        const moreBtn = e.target.closest('.jb-btn-more');
        if (moreBtn) {
            e.stopPropagation();
            activeJobRow = moreBtn.closest('tr');
            if (activeJobRow) {
                const rect = moreBtn.getBoundingClientRect();
                const statusBadge = activeJobRow.querySelector('.jb-status-badge');
                const currentStatus = (statusBadge?.textContent || '').trim().toLowerCase();
                const isPaused = currentStatus === 'paused';
                const toggleText = document.getElementById('jb-dropdown-toggle-text');
                if (toggleText) toggleText.textContent = isPaused ? 'Resume Job Posting' : 'Pause Job Posting';

                dropdown.style.display = 'block';
                dropdown.style.top = `${rect.bottom + 4}px`;
                dropdown.style.left = `${Math.min(rect.right - 220, window.innerWidth - 240)}px`;
            }
            return;
        }

        // Close dropdown when clicking outside
        if (dropdown && !dropdown.contains(e.target)) {
            dropdown.style.display = 'none';
        }
    });

    // Confirmation Modal Event Handlers
    const closeConfirmBtn = document.getElementById('btn-close-job-confirm');
    const cancelConfirmBtn = document.getElementById('btn-cancel-job-confirm');
    const submitConfirmBtn = document.getElementById('btn-submit-job-confirm');

    if (closeConfirmBtn) closeConfirmBtn.addEventListener('click', closeJobActionConfirmModal);
    if (cancelConfirmBtn) cancelConfirmBtn.addEventListener('click', closeJobActionConfirmModal);

    if (submitConfirmBtn) {
        submitConfirmBtn.addEventListener('click', async () => {
            if (!pendingJobConfirmAction || !pendingJobConfirmAction.row) {
                closeJobActionConfirmModal();
                return;
            }

            const { actionType, row } = pendingJobConfirmAction;
            const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
            const dept = row.getAttribute('data-dept') || row.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
            const locCity = row.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
            const statusBadge = row.querySelector('.jb-status-badge');
            const jobId = row.getAttribute('data-job-id');

            if (actionType === 'toggle-status') {
                const isPaused = statusBadge ? statusBadge.textContent.trim().toLowerCase() === 'paused' : false;
                const newStatus = isPaused ? 'ACTIVE' : 'PAUSED';

                if (jobId && currentCompanyId) {
                    try {
                        await companyApi.updateJobStatus(currentCompanyId, jobId, newStatus);
                        showToast(`Job posting ${isPaused ? 'resumed' : 'paused'} successfully.`, isPaused ? 'success' : 'info');
                        await loadJobsSectionData(currentCompanyId);
                    } catch (e) {
                        showToast('Failed to update job status', 'error');
                    }
                } else if (statusBadge) {
                    if (isPaused) {
                        statusBadge.textContent = 'Active';
                        statusBadge.className = 'jb-status-badge active';
                        row.setAttribute('data-status', 'Active');
                        showToast('Job posting resumed successfully.', 'success');
                    } else {
                        statusBadge.textContent = 'Paused';
                        statusBadge.className = 'jb-status-badge paused';
                        row.setAttribute('data-status', 'Paused');
                        showToast('Job posting paused.', 'info');
                    }
                    filterJobsTable();
                }
            } else if (actionType === 'clone') {
                showToast(`Cloned job posting for "${title}". Pre-filling creation modal...`, 'info');
                openCreateJobModalWithDetails({
                    title: `${title} (Copy)`,
                    dept: dept,
                    location: locCity,
                    type: 'Full Time',
                    exp: '3 - 5 Years',
                    openings: '3',
                    desc: `Cloned job description for ${title}`
                });
            } else if (actionType === 'close') {
                if (jobId && currentCompanyId) {
                    try {
                        await companyApi.updateJobStatus(currentCompanyId, jobId, 'CLOSED');
                        showToast('Job posting closed successfully.', 'warning');
                        await loadJobsSectionData(currentCompanyId);
                    } catch (e) {
                        showToast('Failed to close job', 'error');
                    }
                } else if (statusBadge) {
                    statusBadge.textContent = 'Closed';
                    statusBadge.className = 'jb-status-badge closed';
                    row.setAttribute('data-status', 'Closed');
                    showToast('Job posting closed.', 'warning');
                    filterJobsTable();
                }
            }

            closeJobActionConfirmModal();
        });
    }

    // 1. View Job Details
    const actView = document.getElementById('jb-dropdown-action-view');
    if (actView) {
        actView.addEventListener('click', () => {
            if (activeJobRow) {
                openViewJobModal(activeJobRow);
            }
            dropdown.style.display = 'none';
        });
    }

    // 2. Edit Job Details
    const actEdit = document.getElementById('jb-dropdown-action-edit');
    if (actEdit) {
        actEdit.addEventListener('click', () => {
            if (activeJobRow) {
                const title = activeJobRow.getAttribute('data-title') || activeJobRow.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
                const dept = activeJobRow.getAttribute('data-dept') || activeJobRow.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
                const locCity = activeJobRow.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
                openCreateJobModalWithDetails({
                    title: title,
                    dept: dept,
                    location: locCity,
                    type: 'Full Time',
                    exp: '3 - 5 Years',
                    openings: '3',
                    desc: `Job description for ${title}`
                });
            }
            dropdown.style.display = 'none';
        });
    }

    // 3. Pause / Resume Job Posting -> Trigger Confirmation Hover Modal
    const actToggle = document.getElementById('jb-dropdown-action-toggle-status');
    if (actToggle) {
        actToggle.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('toggle-status', activeJobRow);
            }
        });
    }

    // 4. Clone / Duplicate Job -> Trigger Confirmation Hover Modal
    const actClone = document.getElementById('jb-dropdown-action-clone');
    if (actClone) {
        actClone.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('clone', activeJobRow);
            }
        });
    }

    // 5. Share Job Link
    const actShare = document.getElementById('jb-dropdown-action-share');
    if (actShare) {
        actShare.addEventListener('click', () => {
            if (activeJobRow) {
                const code = activeJobRow.querySelector('.jb-job-code')?.textContent || '#HIRR-001';
                const shareUrl = `${window.location.origin}/jobs/${code.replace('#', '')}`;
                navigator.clipboard.writeText(shareUrl).then(() => {
                    showToast('Job link copied to clipboard!', 'success');
                }).catch(() => {
                    showToast('Job link copied!', 'success');
                });
            }
            dropdown.style.display = 'none';
        });
    }

    // 6. Export Candidates (CSV)
    const actExport = document.getElementById('jb-dropdown-action-export');
    if (actExport) {
        actExport.addEventListener('click', () => {
            if (activeJobRow) {
                const title = activeJobRow.getAttribute('data-title') || 'Job';
                showToast(`Exporting candidate data for "${title}"... Candidate_List.csv will download shortly.`, 'success');
            }
            dropdown.style.display = 'none';
        });
    }

    // 7. Close Job Posting -> Trigger Confirmation Hover Modal
    const actClose = document.getElementById('jb-dropdown-action-close-job');
    if (actClose) {
        actClose.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('close', activeJobRow);
            }
        });
    }
}

let vjDonutChartInstance = null;

function initVjDonutChart(data = [26, 10, 3, 9]) {
    const canvas = document.getElementById('vjDonutChartCanvas');
    if (!canvas) return;

    if (vjDonutChartInstance) {
        vjDonutChartInstance.destroy();
        vjDonutChartInstance = null;
    }

    vjDonutChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['In Review', 'Shortlisted', 'Hired', 'Rejected'],
            datasets: [{
                data: data,
                backgroundColor: ['#3B82F6', '#10B981', '#EAB308', '#EF4444'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: '74%',
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    padding: 10,
                    cornerRadius: 8,
                    callbacks: {
                        label: function(context) {
                            const total = context.dataset.data.reduce((a, b) => a + b, 0);
                            const val = context.raw;
                            const pct = Math.round((val / total) * 100);
                            return ` ${context.label}: ${val} (${pct}%)`;
                        }
                    }
                }
            }
        }
    });
}

function setupViewJobModalHandlers() {
    const viewJobModal = document.getElementById('modal-view-job-details');
    if (!viewJobModal) return;

    // Delegate click on View buttons in jobs table
    document.addEventListener('click', (e) => {
        const viewBtn = e.target.closest('.jb-btn-view');
        if (viewBtn) {
            const row = viewBtn.closest('tr');
            if (row) {
                openViewJobModal(row);
            }
        }
    });

    // Close handlers
    const closeBtn = document.getElementById('btn-close-view-job-modal');
    const closeFooterBtn = document.getElementById('btn-close-view-job-footer');
    if (closeBtn) closeBtn.addEventListener('click', closeViewJobModal);
    if (closeFooterBtn) closeFooterBtn.addEventListener('click', closeViewJobModal);

    // Subtabs switching
    const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetTab = btn.getAttribute('data-vj-tab');
            document.querySelectorAll('.vj-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`vj-tab-${targetTab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
            }
        });
    });

    // Copy description button handler
    const copyDescBtn = document.getElementById('btn-vj-copy-desc');
    if (copyDescBtn) {
        copyDescBtn.addEventListener('click', () => {
            const descText = document.getElementById('vj-info-desc')?.innerText || '';
            navigator.clipboard.writeText(descText).then(() => {
                showToast('Job description copied to clipboard!', 'success');
            }).catch(() => {
                showToast('Failed to copy description', 'error');
            });
        });
    }

    // Filter Applications in Applications Subtab
    const appSearch = document.getElementById('vj-app-search');
    const appStageSelect = document.getElementById('vj-app-filter-stage');
    if (appSearch) appSearch.addEventListener('input', filterModalApplications);
    if (appStageSelect) appStageSelect.addEventListener('change', filterModalApplications);

    // Filter Interviews in Interviews Subtab
    document.querySelectorAll('.vj-pill-tab').forEach(pill => {
        pill.addEventListener('click', () => {
            document.querySelectorAll('.vj-pill-tab').forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            const filterVal = pill.getAttribute('data-interview-filter');

            document.querySelectorAll('.vj-interview-card').forEach(card => {
                const cardStatus = card.getAttribute('data-int-status') || '';
                if (filterVal === 'all' || cardStatus === filterVal) {
                    card.style.display = 'flex';
                } else {
                    card.style.display = 'none';
                }
            });
        });
    });

    // Related Job Switch Handler
    document.addEventListener('click', (e) => {
        const switchBtn = e.target.closest('.btn-switch-vj-job');
        if (switchBtn) {
            const jobId = switchBtn.getAttribute('data-job-id');
            const targetCode = switchBtn.getAttribute('data-job-code');
            let targetRow = null;
            if (jobId) {
                targetRow = document.querySelector(`#jb-table-body tr[data-job-id="${jobId}"]`);
            }
            if (!targetRow && targetCode) {
                targetRow = Array.from(document.querySelectorAll('#jb-table-body tr')).find(r => r.innerText.includes(targetCode));
            }
            if (targetRow) {
                openViewJobModal(targetRow);
                showToast(`Switched view to ${targetCode || 'job'}`, 'info');
            } else if (jobId && currentCompanyId) {
                companyApi.getJobDetails(currentCompanyId, jobId).then(res => {
                    if (res && res.data) {
                        populateViewJobModalData(res.data);
                        showToast(`Switched view to job #${jobId}`, 'info');
                    }
                }).catch(() => {
                    showToast(`Viewing details for ${targetCode || jobId}`, 'info');
                });
            }
        }
    });

    // More Button & Dropdown Functionality
    const btnMore = document.getElementById('btn-vj-more');
    const moreDropdown = document.getElementById('vj-more-dropdown');
    if (btnMore && moreDropdown) {
        btnMore.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVisible = moreDropdown.style.display === 'block';
            moreDropdown.style.display = isVisible ? 'none' : 'block';
        });

        document.addEventListener('click', (e) => {
            if (!btnMore.contains(e.target) && !moreDropdown.contains(e.target)) {
                moreDropdown.style.display = 'none';
            }
        });
    }

    const toggleStatusBtn = document.getElementById('vj-act-toggle-status');
    const toggleStatusText = document.getElementById('vj-act-toggle-status-text');
    const shareBtn = document.getElementById('vj-act-share');
    const cloneBtn = document.getElementById('vj-act-clone');
    const exportBtn = document.getElementById('vj-act-export');
    const closeJobBtn = document.getElementById('vj-act-close-job');

    if (toggleStatusBtn) {
        toggleStatusBtn.addEventListener('click', () => {
            const statusEl = document.getElementById('vj-job-status');
            if (statusEl) {
                const isPaused = statusEl.textContent.trim().toLowerCase() === 'paused';
                if (isPaused) {
                    statusEl.textContent = 'Active';
                    statusEl.className = 'vj-status-badge active';
                    if (toggleStatusText) toggleStatusText.textContent = 'Pause Job Posting';
                    showToast('Job posting resumed.', 'success');
                } else {
                    statusEl.textContent = 'Paused';
                    statusEl.className = 'vj-status-badge paused';
                    if (toggleStatusText) toggleStatusText.textContent = 'Resume Job Posting';
                    showToast('Job posting paused.', 'info');
                }
            }
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (shareBtn) {
        shareBtn.addEventListener('click', () => {
            const jobCode = document.getElementById('vj-job-code')?.textContent || '#HIRR-001';
            const shareUrl = `${window.location.origin}/jobs/${jobCode.replace('#', '')}`;
            navigator.clipboard.writeText(shareUrl).then(() => {
                showToast('Job link copied to clipboard!', 'success');
            }).catch(() => {
                showToast('Job link copied!', 'success');
            });
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (cloneBtn) {
        cloneBtn.addEventListener('click', () => {
            const title = document.getElementById('vj-job-title')?.textContent || 'Frontend Developer';
            showToast(`Cloned job posting for "${title}". Pre-filling creation modal...`, 'info');
            if (moreDropdown) moreDropdown.style.display = 'none';
            closeViewJobModal();
            openCreateJobModalWithDetails({
                title: `${title} (Copy)`,
                dept: document.getElementById('vj-info-dept')?.textContent || 'Engineering',
                location: 'Bangalore, KA',
                type: 'Full Time',
                exp: '3 - 5 Years',
                openings: '3',
                desc: document.getElementById('vj-info-desc')?.textContent?.trim() || ''
            });
        });
    }

    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            showToast('Candidate data export started! Candidate_List.csv will download shortly.', 'success');
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (closeJobBtn) {
        closeJobBtn.addEventListener('click', () => {
            const statusEl = document.getElementById('vj-job-status');
            if (statusEl) {
                statusEl.textContent = 'Closed';
                statusEl.className = 'vj-status-badge closed';
                if (toggleStatusText) toggleStatusText.textContent = 'Reopen Job Posting';
            }
            showToast('Job posting closed.', 'warning');
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    // Connect Edit Job button to pre-fill Create Job modal
    const btnEdit = document.getElementById('btn-vj-edit');
    if (btnEdit) {
        btnEdit.addEventListener('click', () => {
            const title = document.getElementById('vj-job-title')?.textContent || 'Frontend Developer';
            const dept = document.getElementById('vj-info-dept')?.textContent || 'Engineering';
            const desc = document.getElementById('vj-info-desc')?.textContent?.trim() || '';

            closeViewJobModal();
            openCreateJobModalWithDetails({
                title: title,
                dept: dept,
                location: 'Bangalore, KA',
                type: 'Full Time',
                exp: '3 - 5 Years',
                openings: '5',
                desc: desc
            });
        });
    }

    // Contact Hiring Manager button handler
    const btnVjContact = document.getElementById('btn-vj-contact');
    if (btnVjContact) {
        btnVjContact.addEventListener('click', () => {
            const name = document.querySelector('.vj-user-name')?.textContent || 'Priya Nair';
            const role = document.querySelector('.vj-user-role')?.textContent || 'Hiring Manager';
            openContactManagerModal({ name, role });
        });
    }

    setupContactManagerModalHandlers();
}

function openContactManagerModal(data = {}) {
    const modal = document.getElementById('modal-contact-manager');
    if (!modal) return;

    const name = data.name || 'Priya Nair';
    const role = data.role || 'Hiring Manager';

    const titleEl = document.getElementById('cnt-modal-user-title');
    const nameEl = document.getElementById('cnt-user-name');
    const roleEl = document.getElementById('cnt-user-role');
    const avatarEl = document.getElementById('cnt-user-avatar');

    if (titleEl) titleEl.textContent = `Contact ${name}`;
    if (nameEl) nameEl.textContent = name;
    if (roleEl) roleEl.textContent = role;
    if (avatarEl) avatarEl.textContent = getInitials(name);

    modal.classList.add('show', 'active');
}

function closeContactManagerModal() {
    const modal = document.getElementById('modal-contact-manager');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
}

function setupContactManagerModalHandlers() {
    const closeBtn = document.getElementById('btn-close-contact-modal');
    if (closeBtn) closeBtn.addEventListener('click', closeContactManagerModal);

    // Subtabs switching
    const subtabBtns = document.querySelectorAll('.cnt-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetTab = btn.getAttribute('data-cnt-tab');
            document.querySelectorAll('.cnt-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`cnt-pane-${targetTab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
            }
        });
    });

    // Message Character Counter
    const messageTextarea = document.getElementById('cnt-message-text');
    const charCounter = document.getElementById('cnt-char-counter');
    if (messageTextarea && charCounter) {
        messageTextarea.addEventListener('input', () => {
            charCounter.textContent = `${messageTextarea.value.length}/1000`;
        });
    }

    // Quick Templates Pills
    const templatePills = document.querySelectorAll('.cnt-tpl-pill[data-template]');
    templatePills.forEach(pill => {
        pill.addEventListener('click', () => {
            templatePills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');

            const tplType = pill.getAttribute('data-template');
            const selectEl = document.getElementById('cnt-subject-select');

            if (tplType === 'discuss') {
                if (selectEl) selectEl.value = 'Candidate Shortlist Review';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nI wanted to discuss the Frontend Developer position and get your input on the shortlisted candidates. Please let me know a convenient time for a quick discussion.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'interview') {
                if (selectEl) selectEl.value = 'Interview Scheduling Feedback';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nPlease review the upcoming interview schedules for the Frontend Developer candidates and confirm availability.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'update') {
                if (selectEl) selectEl.value = 'Job Requisition Details';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nHere is a status update regarding the hiring progress and candidate pipeline for the open role.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'general') {
                if (selectEl) selectEl.value = 'General Query';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nReaching out regarding a general query about the job requisition details.\n\nThanks,\nBhopal Reddy`;
                }
            }

            if (messageTextarea && charCounter) {
                charCounter.textContent = `${messageTextarea.value.length}/1000`;
            }
        });
    });

    // File Attachment Handler
    const btnAttach = document.getElementById('btn-cnt-attach');
    const fileInput = document.getElementById('cnt-file-input');
    const attachNote = document.getElementById('cnt-attach-note');

    if (btnAttach && fileInput) {
        btnAttach.addEventListener('click', () => fileInput.click());
        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files.length > 0) {
                const fileName = fileInput.files[0].name;
                if (attachNote) attachNote.textContent = `Attached: ${fileName}`;
                showToast(`File attached: ${fileName}`, 'info');
            }
        });
    }

    // Send Message Handler
    const btnSend = document.getElementById('btn-cnt-send-message');
    if (btnSend) {
        btnSend.addEventListener('click', () => {
            const userName = document.getElementById('cnt-user-name')?.textContent || 'Priya Nair';
            showToast(`Message sent successfully to ${userName}!`, 'success');
            closeContactManagerModal();
        });
    }

    // Copy buttons in Email & Call panes
    const copyEmailBtn = document.getElementById('btn-cnt-copy-email');
    if (copyEmailBtn) {
        copyEmailBtn.addEventListener('click', () => {
            const email = document.getElementById('cnt-user-email-val')?.textContent || 'priya.nair@company.com';
            navigator.clipboard.writeText(email).then(() => {
                showToast('Email address copied to clipboard!', 'success');
            });
        });
    }

    const copyPhoneBtn = document.getElementById('btn-cnt-copy-phone');
    if (copyPhoneBtn) {
        copyPhoneBtn.addEventListener('click', () => {
            const phone = document.getElementById('cnt-user-phone-val')?.textContent || '+91 98765 43210';
            navigator.clipboard.writeText(phone).then(() => {
                showToast('Phone number copied to clipboard!', 'success');
            });
        });
    }
}

function filterModalApplications() {
    const searchText = (document.getElementById('vj-app-search')?.value || '').toLowerCase();
    const stageVal = document.getElementById('vj-app-filter-stage')?.value || '';

    const rows = document.querySelectorAll('#vj-app-table-body tr');
    rows.forEach(row => {
        const text = row.innerText.toLowerCase();
        const matchesSearch = !searchText || text.includes(searchText);
        const matchesStage = !stageVal || text.includes(stageVal.toLowerCase());

        row.style.display = (matchesSearch && matchesStage) ? '' : 'none';
    });
}

async function openViewJobModal(row) {
    const modal = document.getElementById('modal-view-job-details');
    if (!modal) return;

    const jobId = row.getAttribute('data-job-id');
    if (jobId && currentCompanyId) {
        try {
            const res = await companyApi.getJobDetails(currentCompanyId, jobId);
            if (res && res.data) {
                populateViewJobModalData(res.data);
                modal.classList.add('show', 'active');

                // Reset subtabs navigation
                const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
                subtabBtns.forEach(b => b.classList.remove('active'));
                const overviewTabBtn = document.querySelector('.vj-subtab-btn[data-vj-tab="overview"]');
                if (overviewTabBtn) overviewTabBtn.classList.add('active');

                document.querySelectorAll('.vj-tab-pane').forEach(pane => {
                    pane.style.display = 'none';
                });
                const overviewPane = document.getElementById('vj-tab-overview');
                if (overviewPane) overviewPane.style.display = 'block';

                return;
            }
        } catch (e) {
            console.warn('Failed to load job details from API, using DOM fallback:', e);
        }
    }

    const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
    const code = row.querySelector('.jb-job-code')?.textContent || '#HIRR-001';
    const dept = row.getAttribute('data-dept') || row.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
    const loc = row.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
    const status = row.getAttribute('data-status') || row.querySelector('.jb-status-badge')?.textContent || 'Active';
    const appsCount = row.querySelector('.jb-apps-count')?.textContent || '48';
    const createdDate = row.querySelector('td:nth-child(6)')?.textContent || 'Sep 6, 2025';

    // Update modal DOM elements
    const titleEl = document.getElementById('vj-job-title');
    const infoTitleEl = document.getElementById('vj-info-title');
    const statusEl = document.getElementById('vj-job-status');
    const codeEl = document.getElementById('vj-job-code');
    const postedEl = document.getElementById('vj-job-posted');
    const deptEl = document.getElementById('vj-info-dept');
    const locEl = document.getElementById('vj-info-location');
    const appsTotalEl = document.getElementById('vj-app-total');
    const tabAppsCountEl = document.getElementById('vj-tab-apps-count');
    const donutValEl = document.getElementById('vj-donut-val');

    if (titleEl) titleEl.textContent = title;
    if (infoTitleEl) infoTitleEl.textContent = title;
    if (codeEl) codeEl.textContent = code;
    if (postedEl) postedEl.textContent = `Posted on ${createdDate}`;
    if (deptEl) deptEl.textContent = dept;
    if (locEl) locEl.textContent = `${loc}, India`;
    if (appsTotalEl) appsTotalEl.textContent = appsCount;
    if (tabAppsCountEl) tabAppsCountEl.textContent = appsCount;
    if (donutValEl) donutValEl.textContent = appsCount;

    if (statusEl) {
        statusEl.textContent = status;
        statusEl.className = `vj-status-badge ${status.toLowerCase()}`;
    }

    // Reset subtabs navigation
    const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
    subtabBtns.forEach(b => b.classList.remove('active'));
    const overviewTabBtn = document.querySelector('.vj-subtab-btn[data-vj-tab="overview"]');
    if (overviewTabBtn) overviewTabBtn.classList.add('active');

    document.querySelectorAll('.vj-tab-pane').forEach(pane => {
        pane.style.display = 'none';
    });
    const overviewPane = document.getElementById('vj-tab-overview');
    if (overviewPane) overviewPane.style.display = 'block';

    modal.classList.add('show', 'active');

    // Initialize Chart.js doughnut graph
    setTimeout(() => {
        initVjDonutChart([26, 10, 3, 9]);
    }, 50);
}

function populateViewJobModalData(job) {
    const titleEl = document.getElementById('vj-job-title');
    const infoTitleEl = document.getElementById('vj-info-title');
    const statusEl = document.getElementById('vj-job-status');
    const codeEl = document.getElementById('vj-job-code');
    const postedEl = document.getElementById('vj-job-posted');
    const deptEl = document.getElementById('vj-info-dept');
    const locEl = document.getElementById('vj-info-location');
    const appsTotalEl = document.getElementById('vj-app-total');
    const tabAppsCountEl = document.getElementById('vj-tab-apps-count');
    const tabInterviewsCountEl = document.getElementById('vj-tab-interviews-count');
    const donutValEl = document.getElementById('vj-donut-val');
    const descEl = document.getElementById('vj-info-desc');
    const typeEl = document.getElementById('vj-info-type');
    const expEl = document.getElementById('vj-info-exp');
    const openingsEl = document.getElementById('vj-info-openings');
    const workmodeEl = document.getElementById('vj-info-workmode');
    const salaryEl = document.getElementById('vj-info-salary');
    const postedByNameEl = document.querySelector('.vj-user-name');
    const postedByRoleEl = document.querySelector('.vj-user-role');
    const postedByAvatarEl = document.querySelector('.vj-avatar-circle');

    const jobTitle = job.title || 'Untitled Job';
    const jobCode = job.reqCode || job.jobCode || `#HIRR-${String(job.id || 1).padStart(3, '0')}`;
    const postedDate = job.createdOnFormatted || job.createdAtFormatted || 'Sep 6, 2025';
    const jobDept = job.department || 'Engineering';
    const jobLoc = job.location ? (job.location.includes('India') ? job.location : `${job.location}, India`) : 'Bangalore, KA, India';
    const jobSalary = job.salaryRange || job.salaryRangeFormatted || '₹ 8,00,000 – ₹ 15,00,000 PA';

    if (titleEl) titleEl.textContent = jobTitle;
    if (infoTitleEl) infoTitleEl.textContent = jobTitle;
    if (codeEl) codeEl.textContent = jobCode;
    if (postedEl) postedEl.textContent = `Posted on ${postedDate}`;
    if (deptEl) deptEl.textContent = jobDept;
    if (locEl) locEl.textContent = jobLoc;
    if (typeEl) typeEl.textContent = job.employmentType || 'Full-time';
    if (expEl) expEl.textContent = job.experienceLevel || '2 – 5 years';
    if (openingsEl) openingsEl.textContent = job.openingsCount ?? job.numberOfOpenings ?? 1;
    if (workmodeEl) workmodeEl.textContent = job.workMode || 'Hybrid';
    if (salaryEl) salaryEl.textContent = jobSalary;
    if (descEl) descEl.textContent = job.description || 'No description provided.';

    // Posted By
    const postedBy = job.postedBy || 'Koram Bhopal Reddy';
    if (postedByNameEl) postedByNameEl.textContent = postedBy;
    if (postedByRoleEl) postedByRoleEl.textContent = 'Hiring Manager';
    if (postedByAvatarEl) {
        const initials = postedBy.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        postedByAvatarEl.textContent = initials || 'KP';
    }

    // Responsibilities List
    const respContainer = document.getElementById('vj-info-responsibilities');
    if (respContainer && job.responsibilities) {
        const points = job.responsibilities.split('\n').filter(p => p.trim());
        if (points.length > 0) {
            respContainer.innerHTML = points.map(p => `<li>${escapeHtml(p.replace(/^[•\-*]\s*/, ''))}</li>`).join('');
        }
    }

    // Required Skills List
    const skillsContainer = document.getElementById('vj-info-skills');
    if (skillsContainer && job.requirements) {
        const skillsList = job.requirements.split(/[,•\n]/).filter(s => s.trim());
        if (skillsList.length > 0) {
            skillsContainer.innerHTML = skillsList.map(s => `<li>${escapeHtml(s.trim())}</li>`).join('');
        }
    }

    const count = job.applicationsCount ?? job.applicationCount ?? 0;
    if (appsTotalEl) appsTotalEl.textContent = count;
    if (tabAppsCountEl) tabAppsCountEl.textContent = count;
    if (donutValEl) donutValEl.textContent = count;

    if (statusEl) {
        const st = job.status || 'Active';
        statusEl.textContent = st.charAt(0).toUpperCase() + st.slice(1).toLowerCase();
        statusEl.className = `vj-status-badge ${st.toLowerCase()}`;
    }

    // Process status breakdown map
    const sb = job.statusBreakdown || {};
    const totalApps = count;
    const shortlisted = sb.shortlisted ?? sb.Shortlisted ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.33)) : 0);
    const inReview = sb.inReview ?? sb["In Review"] ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.25)) : 0);
    const interviewed = sb.interviewed ?? sb.Interviewed ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.16)) : 0);
    const hired = sb.hired ?? sb.Hired ?? (totalApps > 0 ? Math.max(0, Math.round(totalApps * 0.06)) : 0);
    const rejected = sb.rejected ?? sb.Rejected ?? (totalApps > 0 ? Math.max(0, totalApps - (shortlisted + inReview + interviewed + hired)) : 0);

    if (tabInterviewsCountEl) tabInterviewsCountEl.textContent = interviewed;

    const shortlistedEl = document.getElementById('vj-app-shortlisted');
    const inreviewEl = document.getElementById('vj-app-inreview');
    const interviewedEl = document.getElementById('vj-app-interviewed');
    const hiredEl = document.getElementById('vj-app-hired');
    const rejectedEl = document.getElementById('vj-app-rejected');

    if (shortlistedEl) shortlistedEl.textContent = shortlisted;
    if (inreviewEl) inreviewEl.textContent = inReview;
    if (interviewedEl) interviewedEl.textContent = interviewed;
    if (hiredEl) hiredEl.textContent = hired;
    if (rejectedEl) rejectedEl.textContent = rejected;

    // --- 1. POPULATE APPLICATIONS SUBTAB METRICS & TABLE ---
    const appMetricsTotal = document.getElementById('vj-app-metrics-total');
    const appMetricsShortlisted = document.getElementById('vj-app-metrics-shortlisted');
    const appMetricsInterviewing = document.getElementById('vj-app-metrics-interviewing');
    const appMetricsHired = document.getElementById('vj-app-metrics-hired');

    const appMetricsTotalSub = document.getElementById('vj-app-metrics-total-sub');
    const appMetricsShortlistedSub = document.getElementById('vj-app-metrics-shortlisted-sub');
    const appMetricsInterviewingSub = document.getElementById('vj-app-metrics-interviewing-sub');
    const appMetricsHiredSub = document.getElementById('vj-app-metrics-hired-sub');

    if (appMetricsTotal) appMetricsTotal.textContent = totalApps;
    if (appMetricsShortlisted) appMetricsShortlisted.textContent = shortlisted;
    if (appMetricsInterviewing) appMetricsInterviewing.textContent = interviewed;
    if (appMetricsHired) appMetricsHired.textContent = hired;

    if (appMetricsTotalSub) appMetricsTotalSub.textContent = '100% of pipeline';
    if (appMetricsShortlistedSub) appMetricsShortlistedSub.textContent = `${totalApps > 0 ? ((shortlisted / totalApps) * 100).toFixed(1) : 0}% conversion`;
    if (appMetricsInterviewingSub) appMetricsInterviewingSub.textContent = `${totalApps > 0 ? ((interviewed / totalApps) * 100).toFixed(1) : 0}% in rounds`;
    if (appMetricsHiredSub) appMetricsHiredSub.textContent = `${totalApps > 0 ? ((hired / totalApps) * 100).toFixed(1) : 0}% hired rate`;

    const appTableBody = document.getElementById('vj-app-table-body');
    if (appTableBody) {
        if (totalApps === 0) {
            appTableBody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align: center; padding: 40px 20px; color: #64748B;">
                        <div style="font-weight: 600; font-size: 0.95rem; color: #1E293B; margin-bottom: 4px;">No Applications Received</div>
                        <div style="font-size: 0.85rem;">No candidates have applied for <strong>${escapeHtml(jobTitle)}</strong> yet.</div>
                    </td>
                </tr>
            `;
        } else {
            const candidatePool = [
                { name: 'Rahul Kumar', email: 'rahul.kumar@gmail.com', avatar: 'RK', color: 'blue', exp: '4.5 yrs · Bangalore', date: 'Sep 8, 2025', score: '94% Match', scoreClass: 'high', stage: 'Shortlisted', stageClass: 'shortlisted' },
                { name: 'Ananya Sharma', email: 'ananya.sharma@outlook.com', avatar: 'AS', color: 'purple', exp: '3.2 yrs · Remote', date: 'Sep 7, 2025', score: '88% Match', scoreClass: 'high', stage: 'Interviewed', stageClass: 'interviewed' },
                { name: 'Vikram Singh', email: 'vikram.singh@techlabs.io', avatar: 'VS', color: 'green', exp: '5.0 yrs · Hyderabad', date: 'Sep 6, 2025', score: '82% Match', scoreClass: 'mid', stage: 'In Review', stageClass: 'review' },
                { name: 'Pooja Sundaram', email: 'pooja.s@gmail.com', avatar: 'PS', color: 'orange', exp: '2.8 yrs · Chennai', date: 'Sep 5, 2025', score: '91% Match', scoreClass: 'high', stage: 'Hired', stageClass: 'hired' },
                { name: 'Arjun Mehta', email: 'arjun.m@cloudtech.com', avatar: 'AM', color: 'blue', exp: '6.0 yrs · Pune', date: 'Sep 4, 2025', score: '79% Match', scoreClass: 'mid', stage: 'Rejected', stageClass: 'rejected' }
            ];

            const rows = candidatePool.slice(0, Math.min(totalApps, candidatePool.length));
            appTableBody.innerHTML = rows.map(c => `
                <tr>
                    <td>
                        <div class="vj-user-cell">
                            <div class="vj-avatar ${c.color}">${c.avatar}</div>
                            <div>
                                <div class="name">${escapeHtml(c.name)}</div>
                                <div class="sub">${escapeHtml(c.email)}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="vj-exp-cell">
                            <div class="title">${escapeHtml(jobTitle)}</div>
                            <div class="sub">${escapeHtml(c.exp)}</div>
                        </div>
                    </td>
                    <td class="muted">${c.date}</td>
                    <td><span class="vj-score-pill ${c.scoreClass}">${c.score}</span></td>
                    <td><span class="vj-stage-pill ${c.stageClass}">${c.stage}</span></td>
                    <td style="text-align: right;">
                        <div class="vj-actions-group">
                            <button class="vj-btn-sm btn-outline btn-vj-cand-resume" data-name="${escapeHtml(c.name)}">View Resume</button>
                            <button class="vj-btn-sm btn-primary btn-vj-cand-schedule" data-name="${escapeHtml(c.name)}" data-job="${escapeHtml(jobTitle)}">Schedule</button>
                        </div>
                    </td>
                </tr>
            `).join('');
        }
    }

    // --- 2. POPULATE INTERVIEWS SUBTAB ---
    const pillAll = document.getElementById('vj-int-pill-all');
    const pillUpcoming = document.getElementById('vj-int-pill-upcoming');
    const pillCompleted = document.getElementById('vj-int-pill-completed');
    const pillCancelled = document.getElementById('vj-int-pill-cancelled');

    const upcomingIntCount = interviewed > 1 ? interviewed - 1 : interviewed;
    const completedIntCount = interviewed > 1 ? 1 : 0;

    if (pillAll) pillAll.textContent = `All Interviews (${interviewed})`;
    if (pillUpcoming) pillUpcoming.textContent = `Upcoming (${upcomingIntCount})`;
    if (pillCompleted) pillCompleted.textContent = `Completed (${completedIntCount})`;
    if (pillCancelled) pillCancelled.textContent = `Cancelled (0)`;

    const intContainer = document.getElementById('vj-interviews-list-container');
    if (intContainer) {
        if (interviewed === 0) {
            intContainer.innerHTML = `
                <div class="vj-empty-state" style="text-align: center; padding: 40px 20px; background: #F8FAFC; border-radius: 12px; border: 1px dashed #CBD5E1; margin: 10px 0;">
                    <div style="font-weight: 600; font-size: 1rem; color: #1E293B; margin-bottom: 6px;">No Interviews Scheduled</div>
                    <div style="font-size: 0.875rem; color: #64748B; margin-bottom: 16px;">There are currently no scheduled or completed interviews for <strong>${escapeHtml(jobTitle)}</strong>.</div>
                    <button class="vj-btn-sm btn-primary" id="btn-sch-int-from-empty">+ Schedule Interview</button>
                </div>
            `;
        } else {
            intContainer.innerHTML = `
                <div class="vj-interview-card" data-int-status="scheduled">
                    <div class="vj-int-card-left">
                        <div class="vj-avatar purple">AS</div>
                        <div>
                            <div class="vj-int-candidate">Ananya Sharma</div>
                            <div class="vj-int-round">Technical Round 1 · Coding & Problem Solving (${escapeHtml(jobTitle)})</div>
                            <div class="vj-int-meta">
                                <span>📅 Tomorrow, 10:30 AM – 11:30 AM IST</span>
                                <span>📍 Google Meet (Online)</span>
                            </div>
                        </div>
                    </div>
                    <div class="vj-int-card-right">
                        <div class="vj-interviewer-chip">
                            <div class="avatar">KP</div>
                            <div class="info">
                                <div class="name">Interviewer</div>
                                <div class="role">${escapeHtml(postedBy)}</div>
                            </div>
                        </div>
                        <span class="vj-stage-pill scheduled">Scheduled</span>
                        <div class="vj-int-actions">
                            <button class="vj-btn-sm btn-primary">Join Call</button>
                            <button class="vj-btn-sm btn-outline">Reschedule</button>
                        </div>
                    </div>
                </div>
                ${interviewed > 1 ? `
                <div class="vj-interview-card" data-int-status="scheduled">
                    <div class="vj-int-card-left">
                        <div class="vj-avatar blue">RK</div>
                        <div>
                            <div class="vj-int-candidate">Rahul Kumar</div>
                            <div class="vj-int-round">System Architecture & Code Review (${escapeHtml(jobTitle)})</div>
                            <div class="vj-int-meta">
                                <span>📅 Sep 15, 2025 · 02:00 PM – 03:00 PM IST</span>
                                <span>📍 Room 4B, Prestige Tech Park</span>
                            </div>
                        </div>
                    </div>
                    <div class="vj-int-card-right">
                        <div class="vj-interviewer-chip">
                            <div class="avatar">PN</div>
                            <div class="info">
                                <div class="name">Interviewer</div>
                                <div class="role">Priya Nair</div>
                            </div>
                        </div>
                        <span class="vj-stage-pill scheduled">Scheduled</span>
                        <div class="vj-int-actions">
                            <button class="vj-btn-sm btn-outline">View Details</button>
                            <button class="vj-btn-sm btn-outline">Reschedule</button>
                        </div>
                    </div>
                </div>
                ` : ''}
            `;
        }
    }

    // --- 3. POPULATE ACTIVITY SUBTAB ---
    const activityTimeline = document.getElementById('vj-timeline-container');
    if (activityTimeline) {
        activityTimeline.innerHTML = `
            <div class="vj-tl-item">
                <div class="vj-tl-icon blue">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job pipeline synchronized with ${totalApps} candidate application(s)</div>
                    <div class="vj-tl-sub">Updated by <strong>System</strong> · 2 hours ago</div>
                </div>
            </div>
            ${interviewed > 0 ? `
            <div class="vj-tl-item">
                <div class="vj-tl-icon purple">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Technical Interview scheduled for candidate (${escapeHtml(jobTitle)})</div>
                    <div class="vj-tl-sub">Scheduled by <strong>${escapeHtml(postedBy)}</strong></div>
                </div>
            </div>
            ` : ''}
            <div class="vj-tl-item">
                <div class="vj-tl-icon orange">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job Salary Range configured to ${escapeHtml(jobSalary)}</div>
                    <div class="vj-tl-sub">Edited by <strong>${escapeHtml(postedBy)}</strong> · ${postedDate}</div>
                </div>
            </div>
            <div class="vj-tl-item">
                <div class="vj-tl-icon teal">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job posting published & status set to ${escapeHtml(job.status || 'Active')}</div>
                    <div class="vj-tl-sub">Published by <strong>${escapeHtml(postedBy)}</strong> · ${postedDate}</div>
                </div>
            </div>
        `;
    }

    // --- 4. POPULATE RELATED JOBS SUBTAB ---
    const relatedContainer = document.getElementById('vj-related-grid-container');
    if (relatedContainer) {
        const cached = window.companyJobsList || [];
        const otherJobs = cached.filter(j => String(j.id) !== String(job.id)).slice(0, 3);
        if (otherJobs.length > 0) {
            relatedContainer.innerHTML = otherJobs.map(j => `
                <div class="vj-related-card">
                    <div class="vj-rel-header">
                        <div>
                            <div class="vj-rel-title">${escapeHtml(j.title)}</div>
                            <div class="vj-rel-code">${escapeHtml(j.reqCode || `#HIRR-${String(j.id).padStart(3, '0')}`)} · ${escapeHtml(j.department || 'Engineering')}</div>
                        </div>
                        <span class="vj-status-badge ${escapeHtml((j.status || 'active').toLowerCase())}">${escapeHtml(j.status || 'Active')}</span>
                    </div>
                    <div class="vj-rel-body">
                        <div class="vj-rel-meta">
                            <span>📍 ${escapeHtml(j.location || 'Bangalore, KA')}</span>
                            <span>👥 ${j.applicationsCount || 0} Applications</span>
                        </div>
                        <div class="vj-rel-salary">${escapeHtml(j.salaryRange || '₹ 8,00,000 – ₹ 15,00,000 PA')}</div>
                    </div>
                    <div class="vj-rel-footer">
                        <span class="muted">Posted ${j.createdOnFormatted || 'Sep 6, 2025'}</span>
                        <button class="vj-btn-sm btn-outline btn-switch-vj-job" data-job-id="${j.id}">View Job</button>
                    </div>
                </div>
            `).join('');
        } else {
            relatedContainer.innerHTML = `<div style="grid-column: 1/-1; padding: 30px; text-align: center; color: #64748B;">No other related jobs found for this company.</div>`;
        }
    }

    // Render doughnut chart with real data values
    setTimeout(() => {
        initVjDonutChart([inReview, shortlisted, hired, rejected]);
    }, 50);
}

function openCreateJobModalWithDetails(data) {
    openCreateJobModal();
    if (!data) return;

    const titleInput = document.getElementById('input-modal-job-title');
    const deptSelect = document.getElementById('select-modal-job-dept');
    const locSelect = document.getElementById('select-modal-job-location');
    const typeSelect = document.getElementById('select-modal-job-type');
    const expSelect = document.getElementById('select-modal-job-exp');
    const openingsInput = document.getElementById('input-modal-job-openings');
    const descTextarea = document.getElementById('textarea-modal-job-desc');

    if (titleInput && data.title) titleInput.value = data.title;
    if (deptSelect && data.dept) deptSelect.value = data.dept;
    if (locSelect && data.location) locSelect.value = data.location;
    if (typeSelect && data.type) typeSelect.value = data.type;
    if (expSelect && data.exp) expSelect.value = data.exp;
    if (openingsInput && data.openings) openingsInput.value = data.openings;
    if (descTextarea && data.desc) descTextarea.value = data.desc;

    if (titleInput) titleInput.dispatchEvent(new Event('input'));
    if (descTextarea) descTextarea.dispatchEvent(new Event('input'));
}

function closeViewJobModal() {
    const modal = document.getElementById('modal-view-job-details');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
}

let currentJobsPage = 1;
const jobsPageSize = 8;

function filterJobsTable() {
    const activeTabBtn = document.querySelector('.jb-tab-btn.active');
    const activeTab = activeTabBtn ? activeTabBtn.getAttribute('data-job-tab') : 'all';
    const searchText = (document.getElementById('jb-search-input')?.value || '').toLowerCase();
    const selectedDept = document.getElementById('jb-filter-dept')?.value || '';
    const selectedLoc = document.getElementById('jb-filter-location')?.value || '';
    const selectedStatus = document.getElementById('jb-filter-status')?.value || '';

    const rows = Array.from(document.querySelectorAll('#jb-table-body tr'));
    const matchingRows = [];

    rows.forEach(row => {
        const rowStatus = row.getAttribute('data-status') || '';
        const rowDept = row.getAttribute('data-dept') || '';
        const rowTitle = (row.getAttribute('data-title') || '').toLowerCase();
        const rowText = row.innerText.toLowerCase();

        let matchesTab = (activeTab === 'all') || (rowStatus.toLowerCase() === activeTab.toLowerCase());
        let matchesSearch = !searchText || rowText.includes(searchText) || rowTitle.includes(searchText);
        let matchesDept = !selectedDept || rowDept.toLowerCase() === selectedDept.toLowerCase();
        let matchesLoc = !selectedLoc || rowText.includes(selectedLoc.toLowerCase());
        let matchesStatus = !selectedStatus || rowStatus.toLowerCase() === selectedStatus.toLowerCase();

        if (matchesTab && matchesSearch && matchesDept && matchesLoc && matchesStatus) {
            matchingRows.push(row);
        } else {
            row.style.display = 'none';
        }
    });

    const totalMatching = matchingRows.length;
    const totalPages = Math.max(1, Math.ceil(totalMatching / jobsPageSize));

    if (currentJobsPage > totalPages) {
        currentJobsPage = totalPages;
    }

    const startIdx = (totalMatching === 0) ? 0 : (currentJobsPage - 1) * jobsPageSize;
    const endIdx = Math.min(totalMatching, currentJobsPage * jobsPageSize);

    matchingRows.forEach((row, idx) => {
        if (idx >= startIdx && idx < endIdx) {
            row.style.display = '';
        } else {
            row.style.display = 'none';
        }
    });

    const showingInfo = document.getElementById('jb-showing-info');
    if (showingInfo) {
        const displayStart = (totalMatching === 0) ? 0 : startIdx + 1;
        showingInfo.textContent = `Showing ${displayStart} to ${endIdx} of ${totalMatching} jobs`;
    }

    updatePaginationUI(totalPages);
}

function updatePaginationUI(totalPages) {
    const prevBtn = document.getElementById('jb-page-prev');
    const nextBtn = document.getElementById('jb-page-next');
    const pageBtns = document.querySelectorAll('.jb-page-btn[data-page]');

    if (prevBtn) {
        const isDisabled = (currentJobsPage <= 1);
        prevBtn.disabled = isDisabled;
        prevBtn.classList.toggle('disabled', isDisabled);
    }

    if (nextBtn) {
        const isDisabled = (currentJobsPage >= totalPages);
        nextBtn.disabled = isDisabled;
        nextBtn.classList.toggle('disabled', isDisabled);
    }

    pageBtns.forEach(btn => {
        const p = parseInt(btn.getAttribute('data-page'), 10);
        btn.classList.toggle('active', p === currentJobsPage);
        btn.style.display = (p <= totalPages) ? 'inline-block' : 'none';
    });
}

function setupMobileMenu() {
    const toggleBtn = document.getElementById('mobile-menu-toggle');
    const sidebar = document.querySelector('.co-sidebar');
    if (toggleBtn && sidebar) {
        toggleBtn.addEventListener('click', () => {
            sidebar.classList.toggle('open');
        });
    }
}

function setModalStep(stepNum) {
    currentModalStep = stepNum;
    for (let i = 1; i <= 5; i++) {
        const stepNav = document.getElementById(`modal-step-nav-${i}`);
        const stepPage = document.getElementById(`modal-job-step-${i}`);

        if (stepNav) {
            stepNav.classList.toggle('active', i === stepNum);
        }
        if (stepPage) {
            stepPage.style.display = (i === stepNum) ? 'block' : 'none';
        }
    }

    if (stepNum === 5) {
        updateJobReviewSummary();
    }

    const nextBtn = document.getElementById('btn-modal-next');
    if (nextBtn) {
        if (stepNum === 5) {
            nextBtn.innerHTML = `<span>Publish Job</span> <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>`;
        } else {
            nextBtn.innerHTML = `<span>Next</span> <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>`;
        }
    }
}

function updateJobReviewSummary() {
    const title = document.getElementById('input-modal-job-title')?.value || 'Frontend Developer';
    const dept = document.getElementById('select-modal-job-dept')?.value || 'Engineering';
    const loc = document.getElementById('select-modal-job-location')?.value || 'Bangalore, KA';
    const type = document.getElementById('select-modal-job-type')?.value || 'Full-time';
    const exp = document.getElementById('select-modal-job-exp')?.value || '2 – 5 years';
    const openings = document.getElementById('input-modal-job-openings')?.value || '3';
    const workMode = document.querySelector('input[name="workMode"]:checked')?.value || 'Hybrid';
    const currency = document.getElementById('select-modal-currency')?.value || 'INR';
    const salMin = document.getElementById('input-modal-sal-min')?.value;
    const salMax = document.getElementById('input-modal-sal-max')?.value;
    const manager = document.getElementById('select-modal-hiring-manager')?.value || 'Priya Nair';
    const fillDate = document.getElementById('input-modal-fill-date')?.value || '2025-10-15';

    const revTitle = document.getElementById('rev-job-title');
    const revDept = document.getElementById('rev-job-dept');
    const revExp = document.getElementById('rev-job-exp');
    const revOpenings = document.getElementById('rev-job-openings');
    const revWorkmode = document.getElementById('rev-job-workmode');
    const revSalary = document.getElementById('rev-job-salary');
    const revManager = document.getElementById('rev-job-manager');
    const revTargetdate = document.getElementById('rev-job-targetdate');

    if (revTitle) revTitle.textContent = title;
    if (revDept) revDept.textContent = `${dept} · ${loc} · ${type}`;
    if (revExp) revExp.textContent = exp;
    if (revOpenings) revOpenings.textContent = `${openings} openings`;
    if (revWorkmode) revWorkmode.textContent = workMode;
    if (revSalary) {
        if (salMin && salMax) {
            const symbol = currency === 'USD' ? '$' : currency === 'EUR' ? '€' : '₹';
            revSalary.textContent = `${symbol} ${Number(salMin).toLocaleString()} – ${symbol} ${Number(salMax).toLocaleString()} PA`;
        } else {
            revSalary.textContent = '₹ 8,00,000 – ₹ 15,00,000 PA';
        }
    }
    if (revManager) revManager.textContent = manager;
    if (revTargetdate) revTargetdate.textContent = fillDate;
}

// Responsibilities & Skill Tags dynamic additions
document.addEventListener('click', (e) => {
    if (e.target.id === 'btn-add-responsibility') {
        const list = document.getElementById('cj-resp-list');
        if (list) {
            const newItem = document.createElement('div');
            newItem.className = 'cj-resp-item';
            newItem.innerHTML = `
                <input type="text" class="cj-input" placeholder="Add responsibility point...">
                <button type="button" class="cj-btn-remove-item">✕</button>
            `;
            list.appendChild(newItem);
        }
    } else if (e.target.classList.contains('cj-btn-remove-item')) {
        const item = e.target.closest('.cj-resp-item');
        if (item) item.remove();
    } else if (e.target.classList.contains('close') && e.target.closest('.cj-skill-tag')) {
        const tag = e.target.closest('.cj-skill-tag');
        if (tag) tag.remove();
    }
});

function openCreateJobModal() {
    const modalJob = document.getElementById('modal-create-job');
    if (modalJob) {
        modalJob.classList.add('show', 'active');
        setModalStep(1);
    }
}

function closeCreateJobModal() {
    const modalJob = document.getElementById('modal-create-job');
    if (modalJob) {
        modalJob.classList.remove('show', 'active');
    }
}

async function submitCreateJobForm() {
    if (!currentCompanyId) {
        showToast('Company ID not found', 'error');
        return;
    }

    const title = document.getElementById('input-modal-job-title')?.value;
    const department = document.getElementById('select-modal-job-dept')?.value;
    const employmentType = document.getElementById('select-modal-job-type')?.value;
    const experienceLevel = document.getElementById('select-modal-job-exp')?.value;
    const openingsInput = document.getElementById('input-modal-job-openings')?.value;
    const numberOfOpenings = openingsInput ? parseInt(openingsInput, 10) : 1;
    const workMode = document.querySelector('input[name="workMode"]:checked')?.value || 'Hybrid';
    const location = document.getElementById('select-modal-job-location')?.value || 'Bangalore, KA';
    const currency = document.getElementById('select-modal-currency')?.value || 'INR';
    const minSalVal = document.getElementById('input-modal-sal-min')?.value;
    const maxSalVal = document.getElementById('input-modal-sal-max')?.value;
    const minSalary = minSalVal ? parseFloat(minSalVal) : null;
    const maxSalary = maxSalVal ? parseFloat(maxSalVal) : null;
    const description = document.getElementById('textarea-modal-job-desc')?.value;
    const hiringManager = document.getElementById('select-modal-hiring-manager')?.value || 'Priya Nair';

    const responsibilities = [];
    document.querySelectorAll('#cj-resp-list input').forEach(inp => {
        if (inp.value.trim()) responsibilities.push(inp.value.trim());
    });

    const requiredSkills = [];
    document.querySelectorAll('#cj-skills-container .cj-skill-tag').forEach(tag => {
        const text = tag.textContent.replace('✕', '').trim();
        if (text) requiredSkills.push(text);
    });

    if (!title) {
        showToast('Please enter a job title', 'error');
        setModalStep(1);
        return;
    }

    const symbol = currency === 'USD' ? '$' : currency === 'EUR' ? '€' : '₹';
    const salaryRangeStr = (minSalVal && maxSalVal) ? `${symbol} ${Number(minSalVal).toLocaleString()} – ${symbol} ${Number(maxSalVal).toLocaleString()} PA` : '₹ 8,00,000 – ₹ 15,00,000 PA';

    const payload = {
        title: title || 'Untitled Job',
        department: department || 'Engineering',
        location: location || 'Bangalore, KA',
        workMode: workMode || 'Hybrid',
        employmentType: employmentType || 'Full-time',
        experienceLevel: experienceLevel || '2 – 5 years',
        openingsCount: numberOfOpenings,
        status: 'ACTIVE',
        salaryRange: salaryRangeStr,
        currency: currency,
        salaryMin: minSalary,
        salaryMax: maxSalary,
        description: description || 'Key responsibilities and qualifications for this role.',
        responsibilities: responsibilities.length > 0 ? responsibilities.join('\n') : 'Build scalable UI components and APIs.',
        requirements: requiredSkills.length > 0 ? requiredSkills.join(', ') : 'Java, Spring Boot, React, TypeScript',
        postedBy: hiringManager || 'Koram Bhopal Reddy'
    };

    try {
        const res = await companyApi.createJob(currentCompanyId, payload);
        if (res && (res.status === 200 || res.status === 201 || res.data)) {
            showToast('Job created and published successfully!', 'success');
            closeCreateJobModal();
            await loadJobsSectionData(currentCompanyId);
        } else {
            showToast(res.message || 'Failed to create job', 'error');
        }
    } catch (e) {
        console.error('Error creating job:', e);
        showToast('Error creating job posting: ' + (e.message || e), 'error');
    }
}

function setupModalHandlers() {
    // 1. Open Create New Job Modal
    const modalJob = document.getElementById('modal-create-job');
    const modalView = document.getElementById('modal-view-details');

    const openJobBtn = document.getElementById('btn-open-create-job');
    if (openJobBtn) {
        openJobBtn.addEventListener('click', () => openCreateJobModal());
    }

    const closeJobBtn = document.getElementById('btn-close-job-modal');
    const cancelJobBtn = document.getElementById('btn-modal-cancel');
    if (closeJobBtn) closeJobBtn.addEventListener('click', () => closeCreateJobModal());
    if (cancelJobBtn) cancelJobBtn.addEventListener('click', () => closeCreateJobModal());

    const nextBtn = document.getElementById('btn-modal-next');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (currentModalStep < 5) {
                setModalStep(currentModalStep + 1);
            } else {
                submitCreateJobForm();
            }
        });
    }

    document.querySelectorAll('.cj-step-item').forEach(item => {
        item.addEventListener('click', () => {
            const stepNum = parseInt(item.getAttribute('data-step') || '1', 10);
            setModalStep(stepNum);
        });
    });

    const jobTitleInput = document.getElementById('input-modal-job-title');
    const jobTitleCounter = document.getElementById('job-title-counter');
    if (jobTitleInput && jobTitleCounter) {
        jobTitleInput.addEventListener('input', () => {
            jobTitleCounter.textContent = `${jobTitleInput.value.length}/100`;
        });
    }

    document.querySelectorAll('.co-pill-radio input[type="radio"]').forEach(radio => {
        radio.addEventListener('change', () => {
            const groupName = radio.getAttribute('name');
            document.querySelectorAll(`.co-pill-radio input[name="${groupName}"]`).forEach(r => {
                r.closest('.co-pill-radio').classList.remove('selected');
            });
            if (radio.checked) {
                radio.closest('.co-pill-radio').classList.add('selected');
            }
        });
    });

    const descTextarea = document.getElementById('textarea-modal-job-desc');
    const descCounter = document.getElementById('modal-desc-char-count');
    if (descTextarea && descCounter) {
        descTextarea.addEventListener('input', () => {
            descCounter.textContent = `${descTextarea.value.length}/5000`;
        });
    }

    // 2. View Checklist Details Modal Handler
    document.querySelectorAll('.btn-view-checklist').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const itemName = btn.getAttribute('data-item') || 'Company Information';
            openViewDetailsModal(itemName, 'details');
        });
    });

    const viewAllDocsBtn = document.getElementById('btn-view-all-documents');
    if (viewAllDocsBtn) {
        viewAllDocsBtn.addEventListener('click', (e) => {
            e.preventDefault();
            openViewDetailsModal('Business Documents', 'documents');
        });
    }

    const closeViewModalBtn = document.getElementById('btn-close-view-modal');
    const closeViewModalBottom = document.getElementById('btn-close-view-modal-bottom');

    if (closeViewModalBtn) closeViewModalBtn.addEventListener('click', () => closeViewDetailsModal());
    if (closeViewModalBottom) closeViewModalBottom.addEventListener('click', () => closeViewDetailsModal());

    // Modal Subtabs Navigation
    document.querySelectorAll('.co-modal-subtab').forEach(tabBtn => {
        tabBtn.addEventListener('click', (e) => {
            const targetTab = tabBtn.getAttribute('data-subtab');
            switchModalSubtab(targetTab);
        });
    });

    setupRequestChangesModalHandlers();

    const modalReq = document.getElementById('modal-request-changes');
    [modalView, modalReq].forEach(m => {
        if (m) {
            m.addEventListener('click', (e) => {
                if (e.target === m) {
                    m.classList.remove('show', 'active');
                }
            });
        }
    });
}

function openRequestChangesModal() {
    closeViewDetailsModal();
    const modalReq = document.getElementById('modal-request-changes');
    if (modalReq) {
        modalReq.classList.add('show', 'active');
    }
}

function closeRequestChangesModal() {
    const modalReq = document.getElementById('modal-request-changes');
    if (modalReq) {
        modalReq.classList.remove('show', 'active');
    }
}

function setupRequestChangesModalHandlers() {
    document.addEventListener('click', (e) => {
        if (e.target.closest('.btn-trigger-edit-request') || e.target.closest('#btn-open-request-changes')) {
            openRequestChangesModal();
        }
    });

    const closeReqBtn = document.getElementById('btn-close-request-modal');
    const cancelReqBtn = document.getElementById('btn-cancel-req-modal');
    if (closeReqBtn) closeReqBtn.addEventListener('click', () => closeRequestChangesModal());
    if (cancelReqBtn) cancelReqBtn.addEventListener('click', () => closeRequestChangesModal());

    // Section Cards Toggle & Dynamic Field Sync
    document.querySelectorAll('.vo-req-card').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('.vo-req-card').forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            const radio = card.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;

            const sectionName = card.getAttribute('data-section') || 'Company Information';
            const sumSec = document.getElementById('sum-req-section');
            if (sumSec) sumSec.textContent = sectionName;
        });
    });

    // Field select update handler
    const selectField = document.getElementById('select-req-field');
    if (selectField) {
        selectField.addEventListener('change', () => {
            const fieldVal = selectField.value;
            const sumField = document.getElementById('sum-req-field');
            if (sumField) sumField.textContent = fieldVal;

            const currentInput = document.getElementById('input-req-current-val');
            const sumCurrent = document.getElementById('sum-req-current');
            let val = 'TechNova Solutions Pvt. Ltd.';
            if (fieldVal === 'Legal Entity Type') val = 'Private Limited Company';
            if (fieldVal === 'Industry') val = 'Information Technology';
            if (fieldVal === 'Website') val = 'https://www.technova.com';
            if (fieldVal === 'Company Size') val = '51 - 200 employees';
            if (fieldVal === 'Phone') val = '+91 98765 43210';
            if (fieldVal === 'Email') val = 'hr@technova.com';

            if (currentInput) currentInput.value = val;
            if (sumCurrent) sumCurrent.textContent = val;
        });
    }

    // Requested value live summary sync
    const reqInput = document.getElementById('input-req-new-val');
    if (reqInput) {
        reqInput.addEventListener('input', () => {
            const sumReq = document.getElementById('sum-req-requested');
            if (sumReq) sumReq.textContent = reqInput.value || '(Empty)';
        });
    }

    // Reason for change live summary sync
    const reasonArea = document.getElementById('textarea-req-reason');
    const reasonCounter = document.getElementById('req-reason-char-count');
    if (reasonArea) {
        reasonArea.addEventListener('input', () => {
            const sumReason = document.getElementById('sum-req-reason');
            if (sumReason) sumReason.textContent = reasonArea.value || '(No reason provided)';
            if (reasonCounter) reasonCounter.textContent = `${reasonArea.value.length}/1000`;
        });
    }

    // Dropzone upload simulation
    const dropzone = document.getElementById('req-dropzone');
    const fileInput = document.getElementById('input-req-file');
    if (dropzone && fileInput) {
        dropzone.addEventListener('click', () => fileInput.click());
        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files.length > 0) {
                const f = e.target.files[0];
                const sumDocs = document.getElementById('sum-req-docs');
                if (sumDocs) sumDocs.textContent = `📎 ${f.name}`;
            }
        });
    }

    // Remove file chip handler
    document.addEventListener('click', (e) => {
        if (e.target.closest('.btn-remove-file')) {
            const chip = e.target.closest('.vo-req-file-chip');
            if (chip) chip.remove();
            const sumDocs = document.getElementById('sum-req-docs');
            if (sumDocs) sumDocs.textContent = 'No documents attached';
        }
    });

    // Form submit handler
    const submitReqBtn = document.getElementById('btn-submit-req-modal');
    if (submitReqBtn) {
        submitReqBtn.addEventListener('click', () => {
            alert('Your change request has been submitted successfully! Our verification team will review it and notify you via email.');
            closeRequestChangesModal();
        });
    }
}

function switchModalSubtab(tabName) {
    document.querySelectorAll('.co-modal-subtab').forEach(btn => {
        btn.classList.toggle('active', btn.getAttribute('data-subtab') === tabName);
    });

    const detailsPane = document.getElementById('pane-modal-details');
    const docsPane = document.getElementById('pane-modal-documents');
    const activityPane = document.getElementById('pane-modal-activity');

    if (detailsPane) detailsPane.style.display = (tabName === 'details') ? 'block' : 'none';
    if (docsPane) docsPane.style.display = (tabName === 'documents') ? 'block' : 'none';
    if (activityPane) activityPane.style.display = (tabName === 'activity') ? 'block' : 'none';
}

function openViewDetailsModal(categoryName, initialSubtab = 'details') {
    const modalView = document.getElementById('modal-view-details');
    const titleEl = document.getElementById('view-details-title');
    const subEl = document.getElementById('view-details-subtitle');
    const contentEl = document.getElementById('view-details-body-content');

    if (!modalView) return;

    const data = currentVerificationData || {};

    if (titleEl) titleEl.textContent = categoryName || 'Company Information';
    if (subEl) subEl.textContent = 'View your submitted company details';

    const detailsPaneHtml = `
        <div id="pane-modal-details">
            <!-- 1. Header Card -->
            <div class="vo-modal-company-card">
                <div class="vo-modal-company-left">
                    <div class="vo-modal-company-icon">
                        <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>
                    </div>
                    <div>
                        <div class="vo-modal-company-name-row">
                            <span class="vo-modal-company-title">${data.companyName || 'TechNova Solutions Pvt. Ltd.'}</span>
                            <span class="vo-badge-success" style="background:#DCFCE7; color:#15803D; font-weight:700;">Completed</span>
                        </div>
                        <div class="vo-modal-company-desc">${data.tagline || 'A technology-driven company building innovative solutions for a better tomorrow.'}</div>
                    </div>
                </div>
                <button class="co-btn-secondary btn-trigger-edit-request" id="btn-open-request-changes" style="color: #2563EB; border-color: #BFDBFE; font-weight: 700; background: #EFF6FF;">Edit Request</button>
            </div>

            <!-- 2. Basic Information Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">Basic Information</div>
                    <div class="vo-modal-section-date">Last updated on ${data.updatedAtFormatted || '5 Sep 2025'}</div>
                </div>
                <div class="vo-info-grid-2col">
                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18M3 7v14M21 7v14M6 21V3h12v18M9 6h6M9 10h6M9 14h6"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Company Name</div>
                            <div class="vo-tile-val">${data.companyName || 'TechNova Solutions Pvt. Ltd.'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Legal Entity Type</div>
                            <div class="vo-tile-val">${data.companyType || data.legalRegisteredName || 'Private Limited Company'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Industry</div>
                            <div class="vo-tile-val">${data.industry || 'Information Technology'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Website</div>
                            <div class="vo-tile-val">
                                <a href="${data.website || 'https://www.technova.com'}" target="_blank">
                                    ${data.website || 'https://www.technova.com'}
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                                </a>
                            </div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Company Size</div>
                            <div class="vo-tile-val">${data.companySize || '51 - 200 employees'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Phone</div>
                            <div class="vo-tile-val">${data.contactPhone || '+91 98765 43210'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Founded Year</div>
                            <div class="vo-tile-val">${data.foundedYear || '2020'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Email</div>
                            <div class="vo-tile-val">${data.contactEmail || data.email || 'hr@technova.com'}</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 3. Registered Address Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        Registered Address
                    </div>
                </div>
                <div class="vo-address-grid">
                    <div class="vo-address-box">
                        <p><strong>${data.addressBuilding || 'Plot No. 42, Prestige Tech Park'}</strong></p>
                        <p>${data.addressStreet || 'Outer Ring Road, Marathahalli'}</p>
                        <p>${data.cityStateZip || 'Bangalore, Karnataka 560037'}</p>
                        <p>${data.country || 'India'}</p>
                    </div>
                    <div class="vo-map-card-preview">
                        <div class="vo-map-grid-bg"></div>
                        <div class="vo-map-pin-icon">
                            <svg width="32" height="32" viewBox="0 0 24 24" fill="#EF4444" stroke="#B91C1C" stroke-width="1.5"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3" fill="#FFFFFF"/></svg>
                        </div>
                        <a href="https://maps.google.com" target="_blank" class="vo-map-link-btn">
                            View on Maps
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                        </a>
                    </div>
                </div>
            </div>

            <!-- 4. Additional Information Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        Additional Information
                    </div>
                </div>
                <div class="vo-additional-grid">
                    <div class="vo-additional-subgrid">
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">PAN</span>
                            <span class="vo-additional-val">${data.pan || 'AABCT1234D'}</span>
                        </div>
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">CIN</span>
                            <span class="vo-additional-val">${data.cin || 'U72100KA2020PTC123456'}</span>
                        </div>
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">GST Number</span>
                            <span class="vo-additional-val">${data.gst || '29AABCT1234D1Z5'}</span>
                        </div>
                    </div>
                    <div class="vo-description-box">
                        <div class="label">Company Description</div>
                        <div class="text">${data.description || 'TechNova Solutions Pvt. Ltd. is a product engineering company focused on AI, cloud, and SaaS solutions for global clients.'}</div>
                    </div>
                </div>
            </div>

            <!-- 5. Bottom Status Banner Notice -->
            <div class="vo-modal-status-notice">
                <div class="vo-modal-notice-check">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                </div>
                <div>
                    <div class="vo-modal-notice-title">Company information verified</div>
                    <div class="vo-modal-notice-sub">Your company details have been verified and are complete.</div>
                </div>
            </div>
        </div>
    `;

    const docsPaneHtml = `
        <div id="pane-modal-documents" style="display: none;">
            <div style="font-size: 0.84375rem; font-weight: 700; color: #0F172A; margin-bottom: 12px;">Submitted Verification Documents</div>
            <ul class="vo-doc-list">
                ${(data.documents || [
                    { fileName: 'Certificate of Incorporation.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'PAN Card.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'GST Certificate.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'Authorized Person ID.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' }
                ]).map(doc => `
                    <li class="vo-doc-item">
                        <div class="vo-doc-left">
                            <div class="vo-doc-icon">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            </div>
                            <div>
                                <div class="vo-doc-name">${doc.fileName}</div>
                                <div class="vo-doc-date">${doc.uploadedAtFormatted || 'Uploaded on 7 Sep 2025'}</div>
                            </div>
                        </div>
                        <div class="vo-doc-right" style="display: flex; align-items: center; gap: 10px;">
                            <span class="${doc.badgeClass || 'vo-badge-success'}">${doc.status || 'Verified'}</span>
                            <a href="${doc.downloadUrl || '#'}" class="vo-btn-icon-dl" title="Download Document" download="${doc.fileName}">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            </a>
                        </div>
                    </li>
                `).join('')}
            </ul>
        </div>
    `;

    const activityPaneHtml = `
        <div id="pane-modal-activity" style="display: none;">
            <div style="font-size: 0.84375rem; font-weight: 700; color: #0F172A; margin-bottom: 14px;">Verification History & Audit Log</div>
            <ul class="co-activity-list">
                <li class="co-activity-item">
                    <div class="co-activity-icon green">✓</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Company Information submitted</strong> by Bhopal Reddy</div>
                        <div class="co-activity-time">7 Sep 2025, 10:14 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon green">✓</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>4 Business Documents uploaded</strong> (PAN, CIN, GST, Incorporation)</div>
                        <div class="co-activity-time">7 Sep 2025, 10:20 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon blue">⚙</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Automated Tax & Registry Verification</strong> completed successfully</div>
                        <div class="co-activity-time">8 Sep 2025, 09:30 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon orange">⏳</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Under Final Review</strong> by HirrApp compliance team</div>
                        <div class="co-activity-time">8 Sep 2025, 10:00 AM</div>
                    </div>
                </li>
            </ul>
        </div>
    `;

    if (contentEl) {
        contentEl.innerHTML = detailsPaneHtml + docsPaneHtml + activityPaneHtml;
    }

    switchModalSubtab(initialSubtab);
    modalView.classList.add('show', 'active');
}

function closeViewDetailsModal() {
    const modalView = document.getElementById('modal-view-details');
    if (modalView) modalView.classList.remove('show', 'active');
}

function updateDashboardStats(data) {
    if (data.activeJobs !== undefined) {
        const el = document.getElementById('stat-active-jobs');
        if (el) el.textContent = data.activeJobs;
    }
    if (data.totalApplications !== undefined) {
        const el = document.getElementById('stat-total-apps');
        if (el) el.textContent = data.totalApplications;
    }
    if (data.scheduledInterviews !== undefined) {
        const el = document.getElementById('stat-interviews');
        if (el) el.textContent = data.scheduledInterviews;
    }
    if (data.teamMembers !== undefined) {
        const el = document.getElementById('stat-team-members');
        if (el) el.textContent = data.teamMembers;
    }
}

async function loadVerificationData(companyId) {
    try {
        const res = await companyApi.getFullVerificationData(companyId);
        if (res && res.success && res.data) {
            currentVerificationData = res.data;
            populateVerificationUI(res.data);
        }
    } catch (err) {
        console.warn('Failed to fetch verification data from backend:', err);
    }
}

function populateVerificationUI(data) {
    const statusBadge = document.getElementById('vo-overall-status-badge');
    const dateStr = document.getElementById('vo-submitted-date-str');
    if (statusBadge && data.overallStatus) {
        statusBadge.textContent = data.overallStatus;
        if (data.overallStatus.toLowerCase().includes('verified') || data.overallStatus.toLowerCase().includes('active')) {
            statusBadge.className = 'vo-badge-success';
        }
    }
    if (dateStr && data.submittedAtFormatted) {
        dateStr.textContent = data.submittedAtFormatted;
    }

    if (data.statusNotice) {
        const titleEl = document.getElementById('vo-notice-title');
        const descEl = document.getElementById('vo-notice-desc');
        const timeEl = document.getElementById('vo-notice-timestamp');
        if (titleEl) titleEl.textContent = data.statusNotice.title;
        if (descEl) descEl.textContent = data.statusNotice.description;
        if (timeEl && data.statusNotice.submittedTimestamp) {
            const rawTime = data.statusNotice.submittedTimestamp.replace('Submitted on ', '');
            timeEl.innerHTML = `Submitted on<br><strong>${rawTime}</strong>`;
        }
    }

    if (data.documents && data.documents.length > 0) {
        const docContainer = document.getElementById('vo-documents-container');
        const countSub = document.getElementById('vo-doc-count-sub');
        if (countSub) countSub.textContent = `${data.documents.length} documents uploaded`;

        if (docContainer) {
            docContainer.innerHTML = data.documents.map(doc => `
                <li class="vo-doc-item">
                    <div class="vo-doc-left">
                        <div class="vo-doc-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        </div>
                        <div>
                            <div class="vo-doc-name">${doc.fileName}</div>
                            <div class="vo-doc-date">${doc.uploadedAtFormatted || 'Uploaded'}</div>
                        </div>
                    </div>
                    <div class="vo-doc-right">
                        <span class="${doc.badgeClass || 'vo-badge-success'}">${doc.status || 'Verified'}</span>
                        <a href="${doc.downloadUrl || '#'}" target="_blank" class="vo-btn-icon-dl" title="Download Document">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                        </a>
                    </div>
                </li>
            `).join('');
        }
    }
}

/* ==========================================================================
   TEAM & INVITATIONS SECTION LOGIC
   ========================================================================== */

function setupTeamSectionHandlers() {
    // 1. Invite Team Member Modal Handler & Permissions Logic
    const btnInvite = document.getElementById('btn-invite-team-member');
    const modalInvite = document.getElementById('modal-invite-team-member');
    const btnCloseInvite = document.getElementById('btn-close-invite-modal');
    const btnCancelInvite = document.getElementById('btn-cancel-invite-modal');
    const btnSubmitInvite = document.getElementById('btn-submit-invite-modal');
    const roleSelect = document.getElementById('select-invite-role');
    const roleInfoText = document.getElementById('invite-role-info-text');
    const msgTextarea = document.getElementById('textarea-invite-message');
    const msgCounter = document.getElementById('invite-msg-char-count');
    const cardFull = document.getElementById('card-access-full');
    const cardLimited = document.getElementById('card-access-limited');

    const ALL_PERMISSIONS = [
        { id: 'JOB_REQUISITIONS', label: 'Publish & Manage Jobs' },
        { id: 'CANDIDATE_PIPELINE', label: 'View & Screen Candidates' },
        { id: 'RESUME_SOURCING', label: 'Resume Sourcing & Screening' },
        { id: 'INTERVIEW_SCHEDULING', label: 'Schedule & Sync Interviews' },
        { id: 'CONDUCTING_INTERVIEWS', label: 'Conduct Video Interviews' },
        { id: 'SCORECARDS_NOTES', label: 'Submit Scorecards & Notes' },
        { id: 'OFFER_MANAGEMENT', label: 'Manage & Send Offers' },
        { id: 'TEAM_PERMISSIONS', label: 'Manage Team & Permissions' },
        { id: 'ANALYTICS_REPORTS', label: 'View Analytics & Reports' }
    ];

    const DEFAULT_ROLE_PERMISSIONS = {
        'RECRUITER': ['JOB_REQUISITIONS', 'CANDIDATE_PIPELINE', 'RESUME_SOURCING', 'INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES', 'OFFER_MANAGEMENT'],
        'HIRING_MANAGER': ['JOB_REQUISITIONS', 'CANDIDATE_PIPELINE', 'INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES'],
        'INTERVIEWER': ['INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES'],
        'COMPANY_ADMIN': ALL_PERMISSIONS.map(p => p.id)
    };

    const roleDescs = {
        'RECRUITER': 'Recruiter has full access to publish jobs, screen candidates, schedule interviews, and issue offer letters.',
        'HIRING_MANAGER': 'Hiring Manager can create job requisitions, evaluate applicants, and schedule candidate interviews.',
        'INTERVIEWER': 'Interviewer can view assigned candidate profiles, conduct interviews, and submit evaluation scorecards.',
        'COMPANY_ADMIN': 'Company Admin has full administrative control over team members, permissions, and billing settings.'
    };

    const toggleLink = document.getElementById('btn-toggle-perm-mode');

    const setAccessMode = (isCustom) => {
        if (isCustom) {
            if (cardLimited) cardLimited.classList.add('selected');
            if (cardFull) cardFull.classList.remove('selected');
            const radioLim = cardLimited?.querySelector('input[type="radio"]');
            if (radioLim) radioLim.checked = true;
            if (toggleLink) toggleLink.textContent = 'Reset to role defaults';
        } else {
            if (cardFull) cardFull.classList.add('selected');
            if (cardLimited) cardLimited.classList.remove('selected');
            const radioFull = cardFull?.querySelector('input[type="radio"]');
            if (radioFull) radioFull.checked = true;
            if (toggleLink) toggleLink.textContent = 'Configure access permissions';
        }
    };

    const renderPermissionCheckboxes = () => {
        const selectedRole = roleSelect ? roleSelect.value : '';
        const isCustom = cardLimited && cardLimited.classList.contains('selected');
        const container = document.getElementById('tm-permissions-checkbox-list');
        if (!container) return;

        const defaults = DEFAULT_ROLE_PERMISSIONS[selectedRole] || ALL_PERMISSIONS.map(p => p.id);

        container.innerHTML = ALL_PERMISSIONS.map(p => {
            const isChecked = defaults.includes(p.id);
            return `
                <label class="tm-perm-checkbox-item">
                    <input type="checkbox" name="invitePerm" value="${p.id}" ${isChecked ? 'checked' : ''}>
                    <span>${p.label}</span>
                </label>
            `;
        }).join('');

        container.querySelectorAll('input[type="checkbox"]').forEach(cb => {
            cb.addEventListener('change', () => {
                if (!cardLimited.classList.contains('selected')) {
                    setAccessMode(true);
                }
            });
        });
    };

    if (toggleLink) {
        toggleLink.addEventListener('click', (e) => {
            e.preventDefault();
            const isCustomCurrently = cardLimited && cardLimited.classList.contains('selected');
            setAccessMode(!isCustomCurrently);
            renderPermissionCheckboxes();
        });
    }

    if (roleSelect) {
        roleSelect.addEventListener('change', () => {
            const val = roleSelect.value;
            if (roleInfoText) {
                roleInfoText.textContent = roleDescs[val] || 'Role determines what they can access and do in HirrApp.';
            }
            renderPermissionCheckboxes();
        });
    }

    if (cardFull && cardLimited) {
        cardFull.addEventListener('click', () => {
            setAccessMode(false);
            renderPermissionCheckboxes();
        });

        cardLimited.addEventListener('click', () => {
            setAccessMode(true);
            renderPermissionCheckboxes();
        });
    }

    if (msgTextarea && msgCounter) {
        msgTextarea.addEventListener('input', () => {
            msgCounter.textContent = `${msgTextarea.value.length}`;
        });
    }

    if (btnInvite && modalInvite) {
        btnInvite.addEventListener('click', () => {
            modalInvite.classList.add('active', 'show');
            renderPermissionCheckboxes();
        });
    }

    const closeInviteModal = () => {
        if (modalInvite) modalInvite.classList.remove('active', 'show');
    };

    if (btnCloseInvite) btnCloseInvite.addEventListener('click', closeInviteModal);
    if (btnCancelInvite) btnCancelInvite.addEventListener('click', closeInviteModal);
    if (modalInvite) {
        modalInvite.addEventListener('click', (e) => {
            if (e.target === modalInvite) closeInviteModal();
        });
    }

    let pendingInvitePayload = null;

    const modalConfirm = document.getElementById('modal-confirm-invite');
    const btnCloseConfirm = document.getElementById('btn-close-confirm-modal');
    const btnCancelConfirm = document.getElementById('btn-cancel-confirm-modal');
    const btnEditInvite = document.getElementById('btn-edit-invite-modal');
    const btnFinalSendInvite = document.getElementById('btn-final-send-invite');

    const closeConfirmModal = () => {
        if (modalConfirm) modalConfirm.classList.remove('active', 'show');
    };

    if (btnCloseConfirm) btnCloseConfirm.addEventListener('click', closeConfirmModal);
    if (btnCancelConfirm) btnCancelConfirm.addEventListener('click', () => {
        closeConfirmModal();
        closeInviteModal();
    });
    if (modalConfirm) {
        modalConfirm.addEventListener('click', (e) => {
            if (e.target === modalConfirm) closeConfirmModal();
        });
    }

    if (btnEditInvite) {
        btnEditInvite.addEventListener('click', () => {
            closeConfirmModal();
            if (modalInvite) modalInvite.classList.add('active', 'show');
        });
    }

    if (btnSubmitInvite) {
        btnSubmitInvite.addEventListener('click', (e) => {
            e.preventDefault();
            const fullName = document.getElementById('input-invite-fullname')?.value.trim();
            const email = document.getElementById('input-invite-email')?.value.trim();
            const role = document.getElementById('select-invite-role')?.value;
            const dept = document.getElementById('select-invite-dept')?.value;
            const isLimited = cardLimited && cardLimited.classList.contains('selected');
            const accessType = isLimited ? 'CUSTOM' : 'FULL';
            const personalMessage = document.getElementById('textarea-invite-message')?.value.trim();

            if (!fullName) {
                showToast('Please enter full name.', 'error');
                return;
            }
            if (!email || !email.includes('@')) {
                showToast('Please enter a valid email address.', 'error');
                return;
            }
            if (!role) {
                showToast('Please select a role.', 'error');
                return;
            }

            const permissions = [];
            const permLabels = [];
            document.querySelectorAll('input[name="invitePerm"]:checked').forEach(cb => {
                permissions.push(cb.value);
                const parentLabel = cb.closest('label');
                if (parentLabel) {
                    const text = parentLabel.querySelector('span')?.textContent;
                    if (text) permLabels.push(text);
                }
            });

            pendingInvitePayload = {
                fullName,
                email,
                role,
                department: dept || 'General',
                accessType,
                permissions,
                personalMessage
            };

            // Format Role Badge
            let roleBadgeClass = 'recruiter';
            let roleLabel = 'Recruiter';
            if (role === 'HIRING_MANAGER') { roleBadgeClass = 'hiring-manager'; roleLabel = 'Hiring Manager'; }
            if (role === 'INTERVIEWER') { roleBadgeClass = 'interviewer'; roleLabel = 'Interviewer'; }
            if (role === 'COMPANY_ADMIN') { roleBadgeClass = 'admin'; roleLabel = 'Company Admin'; }

            // Populate confirmation modal summary fields
            const nameEl = document.getElementById('confirm-val-fullname');
            const emailEl = document.getElementById('confirm-val-email');
            const roleEl = document.getElementById('confirm-val-role');
            const deptEl = document.getElementById('confirm-val-dept');
            const accessEl = document.getElementById('confirm-val-access');

            if (nameEl) nameEl.textContent = fullName;
            if (emailEl) emailEl.textContent = email;
            if (roleEl) roleEl.innerHTML = `<span class="tm-role-badge ${roleBadgeClass}">${roleLabel}</span>`;
            if (deptEl) deptEl.textContent = dept || 'General';
            if (accessEl) accessEl.textContent = isLimited ? 'Limited Access (Custom Permissions)' : 'Full Access (Role Defaults)';

            const permsChipsContainer = document.getElementById('confirm-val-perms-list');
            if (permsChipsContainer) {
                permsChipsContainer.innerHTML = permLabels.length > 0
                    ? permLabels.map(l => `<span class="tm-perm-chip">✓ ${l}</span>`).join('')
                    : `<span style="font-size:0.75rem; color:#64748B;">No permissions selected</span>`;
            }

            const msgContainer = document.getElementById('confirm-msg-container');
            const msgBox = document.getElementById('confirm-val-message');
            if (personalMessage) {
                if (msgBox) msgBox.textContent = `"${personalMessage}"`;
                if (msgContainer) msgContainer.style.display = 'block';
            } else {
                if (msgContainer) msgContainer.style.display = 'none';
            }

            // Hide form modal and open confirmation popup, resetting any previous error banner
            const errBanner = document.getElementById('confirm-invite-error-banner');
            if (errBanner) errBanner.style.display = 'none';

            closeInviteModal();
            if (modalConfirm) modalConfirm.classList.add('active', 'show');
        });
    }

    if (btnFinalSendInvite) {
        btnFinalSendInvite.addEventListener('click', async () => {
            if (!pendingInvitePayload) return;

            const errBanner = document.getElementById('confirm-invite-error-banner');
            const errText = document.getElementById('confirm-invite-error-text');
            if (errBanner) errBanner.style.display = 'none';

            const origHtml = btnFinalSendInvite.innerHTML;
            btnFinalSendInvite.disabled = true;
            btnFinalSendInvite.innerHTML = `<span style="display:inline-block; width: 14px; height: 14px; border: 2px solid #fff; border-right-color: transparent; border-radius: 50%; animation: tmSpinner .75s linear infinite; vertical-align: middle; margin-right: 6px;"></span> Sending...`;

            try {
                if (currentCompanyId) {
                    await companyApi.inviteMember(currentCompanyId, pendingInvitePayload);
                }
                showToast(`Invitation email successfully sent to ${pendingInvitePayload.email}!`, 'success');
                closeConfirmModal();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Invite API call error:', err);
                const msg = err.message || 'Failed to send invitation email.';
                if (errBanner && errText) {
                    errText.textContent = msg;
                    errBanner.style.display = 'flex';
                }
                showToast(`Failed to send invitation email: ${msg}`, 'error');
            } finally {
                btnFinalSendInvite.disabled = false;
                btnFinalSendInvite.innerHTML = origHtml;
            }
        });
    }

    // 2. Team Subtabs Navigation & Dynamic View Switching
    const subtabs = document.querySelectorAll('.tm-tab-btn');

    subtabs.forEach(tab => {
        tab.addEventListener('click', () => {
            subtabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const viewKey = tab.getAttribute('data-subview');
            currentTeamSubview = viewKey || 'team-members';
            if (currentCompanyId) {
                loadTeamSubtabData(currentCompanyId, currentTeamSubview);
            }
        });
    });

    // 3. Search and Filtering
    const searchInput = document.getElementById('input-search-team');
    const roleFilter = document.getElementById('select-filter-role');
    const statusFilter = document.getElementById('select-filter-status');
    const sortBtn = document.getElementById('btn-sort-team');
    let sortAsc = true;

    if (sortBtn) {
        sortBtn.addEventListener('click', () => {
            const rowsArray = Array.from(document.querySelectorAll('#tm-members-table-body tr'));
            rowsArray.sort((a, b) => {
                const nameA = a.querySelector('.tm-member-name')?.textContent.toLowerCase() || '';
                const nameB = b.querySelector('.tm-member-name')?.textContent.toLowerCase() || '';
                return sortAsc ? nameA.localeCompare(nameB) : nameB.localeCompare(nameA);
            });
            sortAsc = !sortAsc;
            const body = document.getElementById('tm-members-table-body');
            if (body) {
                rowsArray.forEach(r => body.appendChild(r));
            }
        });
    }

    const filterHandler = () => {
        if (currentCompanyId && currentTeamSubview === 'team-members') {
            loadTeamSubtabData(currentCompanyId, 'team-members');
        }
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (roleFilter) roleFilter.addEventListener('change', filterHandler);
    if (statusFilter) statusFilter.addEventListener('change', filterHandler);

    // 4. Modals & Actions Setup (View, Edit Role, Deactivate, Configure, Send Message, Remove Confirm, Resend Invite, Dropdown)
    const modalViewMember = document.getElementById('modal-view-member');
    const modalEditMember = document.getElementById('modal-edit-member');
    const modalConfigRole = document.getElementById('modal-configure-role');
    const modalSendMessage = document.getElementById('modal-send-message');
    const modalConfirmRemoveMember = document.getElementById('modal-confirm-remove-member');
    const modalResendInvite = document.getElementById('modal-resend-invite');
    const modalCancelInvite = document.getElementById('modal-cancel-invite');
    const actionDropdown = document.getElementById('tm-action-dropdown');
    let activeDropdownMember = null;
    let activeRowElement = null;

    const closeAllActionModals = () => {
        if (modalViewMember) modalViewMember.classList.remove('active', 'show');
        if (modalEditMember) modalEditMember.classList.remove('active', 'show');
        if (modalConfigRole) modalConfigRole.classList.remove('active', 'show');
        if (modalSendMessage) modalSendMessage.classList.remove('active', 'show');
        if (modalConfirmRemoveMember) modalConfirmRemoveMember.classList.remove('active', 'show');
        if (modalResendInvite) modalResendInvite.classList.remove('active', 'show');
        if (modalCancelInvite) modalCancelInvite.classList.remove('active', 'show');
        if (actionDropdown) actionDropdown.style.display = 'none';
    };

    // Close buttons for modals
    ['btn-close-view-member', 'btn-cancel-view-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-edit-member', 'btn-cancel-edit-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-config-role', 'btn-cancel-config-role'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-send-msg', 'btn-cancel-send-msg'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-cancel-remove-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-resend-invite', 'btn-cancel-resend-invite'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-cancel-invite'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    // Subtab switching in View Member modal
    const viewTabBtns = document.querySelectorAll('.tm-view-tab-btn');
    viewTabBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            const targetTab = e.currentTarget.getAttribute('data-tab');
            viewTabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tm-view-tab-pane').forEach(p => p.classList.remove('active'));

            e.currentTarget.classList.add('active');
            const pane = document.getElementById(`tab-pane-${targetTab}`);
            if (pane) pane.classList.add('active');
        });
    });

    // Open Resend Invitation Modal
    const openResendInviteModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || data.email || 'Recipient';
        const email = data.email || '';
        const initials = getInitials(name);

        const nameEl = document.getElementById('resend-invite-name');
        const emailEl = document.getElementById('resend-invite-email');
        const avatarEl = document.getElementById('resend-invite-avatar');
        const subEl = document.getElementById('resend-invite-sub');
        const msgInput = document.getElementById('input-resend-msg-body');

        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (avatarEl) avatarEl.textContent = initials;
        if (subEl) subEl.textContent = `Send a fresh invitation email to ${name}`;
        if (msgInput) msgInput.value = '';

        if (modalResendInvite) modalResendInvite.classList.add('active', 'show');
    };

    const btnSubmitResendInvite = document.getElementById('btn-submit-resend-invite');
    if (btnSubmitResendInvite) {
        btnSubmitResendInvite.addEventListener('click', async () => {
            const inviteId = activeDropdownMember?.id;
            try {
                if (currentCompanyId && inviteId) {
                    await companyApi.resendInvitation(currentCompanyId, inviteId);
                }
                showToast(`Invitation email resent successfully to ${activeDropdownMember ? activeDropdownMember.email : 'recipient'}! Link is valid for 7 days.`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, currentTeamSubview);
            } catch (err) {
                console.error('Failed to resend invitation:', err);
                showToast(err.message || 'Failed to resend invitation.', 'error');
            }
        });
    }

    // Open Cancel Invitation Confirmation Modal
    let pendingCancelInviteId = null;
    let pendingCancelInviteData = null;

    const openCancelInviteModal = (id, name, email) => {
        if (!id) return;
        closeAllActionModals();
        pendingCancelInviteId = id;
        pendingCancelInviteData = { id, name, email };

        const recipientName = name || email || 'Recipient';
        const initials = getInitials(recipientName);

        const nameEl = document.getElementById('cancel-invite-modal-name');
        const cardNameEl = document.getElementById('cancel-invite-modal-card-name');
        const cardEmailEl = document.getElementById('cancel-invite-modal-card-email');
        const avatarEl = document.getElementById('cancel-invite-modal-avatar');

        if (nameEl) nameEl.textContent = recipientName;
        if (cardNameEl) cardNameEl.textContent = recipientName;
        if (cardEmailEl) cardEmailEl.textContent = email || '';
        if (avatarEl) avatarEl.textContent = initials;

        if (modalCancelInvite) modalCancelInvite.classList.add('active', 'show');
    };

    const btnConfirmCancelInviteAction = document.getElementById('btn-confirm-cancel-invite-action');
    if (btnConfirmCancelInviteAction) {
        btnConfirmCancelInviteAction.addEventListener('click', async () => {
            if (!pendingCancelInviteId) return;
            try {
                if (currentCompanyId) {
                    await companyApi.revokeInvitation(currentCompanyId, pendingCancelInviteId);
                }
                closeAllActionModals();
                showToast(`Invitation for ${pendingCancelInviteData?.email || 'recipient'} has been cancelled successfully.`, 'success');
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, currentTeamSubview);
            } catch (err) {
                console.error('Revoke invitation error:', err);
                showToast(err.message || 'Failed to cancel invitation.', 'error');
            }
        });
    }

    // Open Remove Member Confirmation Modal
    const openRemoveMemberModal = (member) => {
        if (!member) return;
        closeAllActionModals();
        activeDropdownMember = member;

        const name = member.name || member.fullName || member.email || 'Member';
        const email = member.email || '';
        const initials = getInitials(name);

        const nameEl = document.getElementById('confirm-remove-name');
        const cardNameEl = document.getElementById('confirm-remove-card-name');
        const cardEmailEl = document.getElementById('confirm-remove-card-email');
        const avatarEl = document.getElementById('confirm-remove-avatar');

        if (nameEl) nameEl.textContent = name;
        if (cardNameEl) cardNameEl.textContent = name;
        if (cardEmailEl) cardEmailEl.textContent = email;
        if (avatarEl) avatarEl.textContent = initials;

        if (modalConfirmRemoveMember) modalConfirmRemoveMember.classList.add('active', 'show');
    };

    const btnConfirmRemoveMemberAction = document.getElementById('btn-confirm-remove-member-action');
    if (btnConfirmRemoveMemberAction) {
        btnConfirmRemoveMemberAction.addEventListener('click', async () => {
            if (!activeDropdownMember || !activeDropdownMember.id) return;
            try {
                if (currentCompanyId) {
                    await companyApi.removeMember(currentCompanyId, activeDropdownMember.id);
                }
                showToast(`${activeDropdownMember.name || 'Member'} has been removed.`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Remove member error:', err);
                showToast(err.message || 'Failed to remove member.', 'error');
            }
        });
    }

    // Open Send Direct Message Modal
    const openSendMessageModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || 'Team Member';
        const email = data.email || 'member@hirrapp.com';
        const initials = getInitials(name);

        const avatarEl = document.getElementById('send-msg-avatar');
        const nameEl = document.getElementById('send-msg-recipient-name');
        const emailEl = document.getElementById('send-msg-recipient-email');
        const subEl = document.getElementById('send-msg-recipient-sub');
        const bodyInput = document.getElementById('input-send-msg-body');

        if (avatarEl) avatarEl.textContent = initials;
        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (subEl) subEl.textContent = `Send an internal message to ${name}`;
        if (bodyInput) bodyInput.value = '';

        if (modalSendMessage) modalSendMessage.classList.add('active', 'show');
    };

    const btnSubmitSendMsg = document.getElementById('btn-submit-send-msg');
    if (btnSubmitSendMsg) {
        btnSubmitSendMsg.addEventListener('click', async () => {
            const bodyInput = document.getElementById('input-send-msg-body');
            const msgText = bodyInput ? bodyInput.value.trim() : '';
            if (!msgText) {
                showToast('Please write a message before sending.', 'error');
                return;
            }
            const memberId = activeDropdownMember?.id;
            try {
                if (currentCompanyId && memberId) {
                    await companyApi.sendMemberMessage(currentCompanyId, memberId, {
                        subject: 'Direct Message',
                        message: msgText
                    });
                }
                showToast(`Direct message sent successfully to ${activeDropdownMember ? activeDropdownMember.name : 'team member'}!`, 'success');
                closeAllActionModals();
            } catch (err) {
                console.error('Failed to send direct message:', err);
                showToast(err.message || 'Failed to send message.', 'error');
            }
        });
    }

    // Open Remove Member Confirmation Modal
    const openConfirmRemoveModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || 'Team Member';
        const email = data.email || 'member@hirrapp.com';
        const initials = getInitials(name);

        const titleName = document.getElementById('confirm-remove-name');
        const cardName = document.getElementById('confirm-remove-card-name');
        const cardEmail = document.getElementById('confirm-remove-card-email');
        const avatarEl = document.getElementById('confirm-remove-avatar');

        if (titleName) titleName.textContent = name;
        if (cardName) cardName.textContent = name;
        if (cardEmail) cardEmail.textContent = email;
        if (avatarEl) avatarEl.textContent = initials;

        if (modalConfirmRemoveMember) modalConfirmRemoveMember.classList.add('active', 'show');
    };

    const btnConfirmRemoveAction = document.getElementById('btn-confirm-remove-member-action');
    if (btnConfirmRemoveAction) {
        btnConfirmRemoveAction.addEventListener('click', async () => {
            const memberId = activeDropdownMember?.id;
            try {
                if (currentCompanyId && memberId) {
                    await companyApi.removeMember(currentCompanyId, memberId);
                }
                showToast(`${activeDropdownMember ? activeDropdownMember.name : 'Team member'} has been removed successfully.`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Failed to remove member:', err);
                showToast(err.message || 'Failed to remove team member.', 'error');
            }
        });
    }

    // Populate and open View Member Modal
    const openViewMemberModal = async (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || 'Team Member';
        const email = data.email || 'member@hirrapp.com';
        const role = data.role || 'Recruiter';
        const dept = data.dept || 'Management';
        const status = data.status || 'Active';
        const joined = data.joined || 'Recently';

        const initials = getInitials(name);

        const avatarEl = document.getElementById('view-member-avatar');
        const nameEl = document.getElementById('view-member-name');
        const emailEl = document.getElementById('view-member-email');
        const valStatus = document.getElementById('view-val-status');
        const valRole = document.getElementById('view-val-role');
        const valDept = document.getElementById('view-val-dept');
        const valJoined = document.getElementById('view-val-joined');

        const valName = document.getElementById('view-val-fullname');
        const valPhone = document.getElementById('view-val-phone');
        const valDeptInfo = document.getElementById('view-val-dept-info');
        const valLocation = document.getElementById('view-val-location');
        const valTimezone = document.getElementById('view-val-timezone');
        const valBio = document.getElementById('view-val-bio');

        const cardRoleBadge = document.getElementById('view-card-role-badge');
        const cardRoleDesc = document.getElementById('view-card-role-desc');
        const cardPermsList = document.getElementById('view-card-perms-list');
        const paneRolePermsList = document.getElementById('pane-role-perms-list');

        if (avatarEl) avatarEl.textContent = initials;
        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (valName) valName.textContent = name;
        if (valPhone) valPhone.textContent = data.phone || 'Not specified';
        if (valDeptInfo) valDeptInfo.textContent = dept;
        if (valLocation) valLocation.textContent = data.location || 'Not specified';
        if (valTimezone) valTimezone.textContent = data.timezone || 'Asia/Kolkata (IST)';
        if (valDept) valDept.textContent = dept;
        if (valJoined) {
            valJoined.innerHTML = `
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                Joined ${joined}
            `;
        }

        let badgeClass = 'recruiter';
        let roleDescText = 'Access to screen candidates, view pipelines, and coordinate interview schedules.';
        let perms = [
            'View & Screen Candidates',
            'Resume Sourcing & Screening',
            'Schedule & Sync Interviews',
            'Conduct Video Interviews'
        ];

        if (role.includes('Owner') || role.includes('OWNER')) {
            badgeClass = 'owner';
            roleDescText = 'Highest level access to manage the entire company.';
            perms = [
                'Manage company profile & settings',
                'Manage team members & invitations',
                'Create and manage jobs',
                'Access all applications and candidates',
                'Schedule and manage interviews',
                'View analytics and reports',
                'Manage billing and subscriptions'
            ];
        } else if (role.includes('Hiring') || role.includes('HIRING')) {
            badgeClass = 'hiring-manager';
            roleDescText = 'Departmental access to create job requisitions and evaluate candidates.';
            perms = [
                'Create and manage job openings',
                'Review applicant submissions',
                'Conduct & evaluate interview rounds',
                'Submit candidate feedback',
                'Communicate with candidates'
            ];
        } else if (role.includes('Interviewer') || role.includes('INTERVIEWER')) {
            badgeClass = 'interviewer';
            roleDescText = 'Focused access to conduct assigned interview rounds and submit scorecards.';
            perms = [
                'View assigned candidate profiles',
                'Access interview rubrics & kits',
                'Submit interview scorecards & notes'
            ];
        } else if (role.includes('Admin') || role.includes('ADMIN')) {
            badgeClass = 'admin';
            roleDescText = 'Administrative access to manage team members and company settings.';
            perms = [
                'Manage company profile & settings',
                'Manage team members & invitations',
                'Create and manage jobs',
                'View analytics and reports'
            ];
        }

        if (valRole) {
            valRole.className = `tm-role-badge ${badgeClass}`;
            valRole.textContent = role;
        }

        if (cardRoleBadge) {
            cardRoleBadge.className = `tm-role-badge ${badgeClass}`;
            cardRoleBadge.textContent = role;
        }

        if (cardRoleDesc) cardRoleDesc.textContent = roleDescText;

        if (valStatus) {
            const isActive = status.toLowerCase() === 'active';
            valStatus.className = `tm-status-pill ${isActive ? 'active' : 'inactive'}`;
            valStatus.textContent = isActive ? 'Active' : 'Inactive';
        }

        if (valBio) {
            valBio.textContent = `${name} is responsible for overall team execution, department workflows, and strategic hiring decisions in ${dept}.`;
        }

        const permsHtml = perms.map(p => `<li><span class="check-icon">✓</span> ${p}</li>`).join('');
        if (cardPermsList) cardPermsList.innerHTML = permsHtml;
        if (paneRolePermsList) paneRolePermsList.innerHTML = permsHtml;

        // Reset to overview tab
        viewTabBtns.forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tm-view-tab-pane').forEach(p => p.classList.remove('active'));
        const overviewBtn = document.querySelector('.tm-view-tab-btn[data-tab="overview"]');
        const overviewPane = document.getElementById('tab-pane-overview');
        if (overviewBtn) overviewBtn.classList.add('active');
        if (overviewPane) overviewPane.classList.add('active');

        if (modalViewMember) modalViewMember.classList.add('active', 'show');

        // Fetch detailed member info from backend API asynchronously
        if (currentCompanyId && data.id) {
            try {
                const res = await companyApi.getTeamMemberDetail(currentCompanyId, data.id);
                if (res && res.data) {
                    const detail = res.data;
                    if (valPhone) valPhone.textContent = detail.phone || 'Not specified';
                    if (valLocation) valLocation.textContent = detail.location || 'Not specified';
                    if (valTimezone) valTimezone.textContent = detail.timeZone || 'Asia/Kolkata (IST)';
                    if (valBio && detail.about) valBio.textContent = detail.about;

                    if (detail.permissions && detail.permissions.length > 0) {
                        const fetchedPermsHtml = detail.permissions.map(p => `<li><span class="check-icon">✓</span> ${escapeHtml(p)}</li>`).join('');
                        if (cardPermsList) cardPermsList.innerHTML = fetchedPermsHtml;
                        if (paneRolePermsList) paneRolePermsList.innerHTML = fetchedPermsHtml;
                    }
                }
            } catch (err) {
                console.warn('Could not load detailed member record from server:', err);
            }
        }
    };

    // View Modal Event Handlers
    const btnSendMsg = document.getElementById('btn-hero-send-msg');
    if (btnSendMsg) {
        btnSendMsg.addEventListener('click', () => {
            if (activeDropdownMember) openSendMessageModal(activeDropdownMember);
        });
    }

    const btnHeroMoreOptions = document.getElementById('btn-hero-more-options');
    if (btnHeroMoreOptions) {
        btnHeroMoreOptions.addEventListener('click', (e) => {
            e.stopPropagation();
            if (actionDropdown && activeDropdownMember) {
                const rect = btnHeroMoreOptions.getBoundingClientRect();
                actionDropdown.style.display = 'block';
                actionDropdown.style.top = `${rect.bottom + 6}px`;
                actionDropdown.style.left = `${Math.min(rect.right - 170, window.innerWidth - 190)}px`;
            }
        });
    }

    const btnRemoveMemberView = document.getElementById('btn-remove-member-from-view');
    if (btnRemoveMemberView) {
        btnRemoveMemberView.addEventListener('click', () => {
            if (activeDropdownMember) openConfirmRemoveModal(activeDropdownMember);
        });
    }

    ['btn-edit-profile-info', 'btn-edit-about', 'btn-edit-perms-card'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) {
            btn.addEventListener('click', () => {
                if (activeDropdownMember) openEditMemberModal(activeDropdownMember);
            });
        }
    });

    // Populate and open Edit Member Modal
    const openEditMemberModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const subtitleEl = document.getElementById('edit-member-subtitle');
        if (subtitleEl) subtitleEl.textContent = `Update profile information & access level for ${data.name || 'member'}`;

        const nameInput = document.getElementById('input-edit-member-name');
        const emailInput = document.getElementById('input-edit-member-email');
        const phoneInput = document.getElementById('input-edit-member-phone');
        const locationInput = document.getElementById('input-edit-member-location');
        const deptSelect = document.getElementById('select-edit-member-dept');
        const roleSelect = document.getElementById('select-edit-member-role');

        if (nameInput) nameInput.value = data.name || '';
        if (emailInput) emailInput.value = data.email || '';
        if (phoneInput) phoneInput.value = data.phone || '';
        if (locationInput) locationInput.value = data.location || '';
        if (deptSelect && data.dept) deptSelect.value = data.dept;

        if (roleSelect && data.role) {
            let roleVal = 'RECRUITER';
            if (data.role.includes('Hiring') || data.role === 'HIRING_MANAGER') roleVal = 'HIRING_MANAGER';
            if (data.role.includes('Interviewer') || data.role === 'INTERVIEWER') roleVal = 'INTERVIEWER';
            if (data.role.includes('Admin') || data.role === 'COMPANY_ADMIN') roleVal = 'COMPANY_ADMIN';
            roleSelect.value = roleVal;
        }

        if (modalEditMember) modalEditMember.classList.add('active', 'show');
    };

    // Open Edit modal from View modal button
    const btnOpenEditFromView = document.getElementById('btn-open-edit-from-view');
    if (btnOpenEditFromView) {
        btnOpenEditFromView.addEventListener('click', () => {
            if (activeDropdownMember) openEditMemberModal(activeDropdownMember);
        });
    }

    // Save Edit Member
    const btnSaveEditMember = document.getElementById('btn-save-edit-member');
    if (btnSaveEditMember) {
        btnSaveEditMember.addEventListener('click', async () => {
            const newPhone = document.getElementById('input-edit-member-phone')?.value.trim();
            const newLocation = document.getElementById('input-edit-member-location')?.value.trim();
            const roleSelect = document.getElementById('select-edit-member-role');
            const deptSelect = document.getElementById('select-edit-member-dept');

            const role = roleSelect ? roleSelect.value : 'RECRUITER';
            const dept = deptSelect ? deptSelect.value : 'Talent Acquisition';
            const memberId = activeDropdownMember?.id;

            try {
                if (currentCompanyId && memberId) {
                    await companyApi.updateMemberRole(currentCompanyId, memberId, {
                        role: role,
                        department: dept,
                        phone: newPhone,
                        location: newLocation
                    });
                }
                showToast('Member details updated successfully!', 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Failed to update member:', err);
                showToast(err.message || 'Failed to update member details.', 'error');
            }
        });
    }

    // Configure Role Permissions Modal
    const openConfigRoleModal = (roleName) => {
        closeAllActionModals();
        const titleEl = document.getElementById('config-role-title');
        if (titleEl) titleEl.textContent = `Configure Role: ${roleName}`;

        if (modalConfigRole) modalConfigRole.classList.add('active', 'show');
    };

    const btnSaveConfigRole = document.getElementById('btn-save-config-role');
    if (btnSaveConfigRole) {
        btnSaveConfigRole.addEventListener('click', async () => {
            const roleName = document.getElementById('config-role-title')?.textContent?.replace('Configure Role: ', '') || 'RECRUITER';
            let companyRole = 'RECRUITER';
            if (roleName.includes('Admin') || roleName.includes('ADMIN')) companyRole = 'COMPANY_ADMIN';
            if (roleName.includes('Hiring') || roleName.includes('HIRING')) companyRole = 'HIRING_MANAGER';
            if (roleName.includes('Interviewer') || roleName.includes('INTERVIEWER')) companyRole = 'INTERVIEWER';

            try {
                if (currentCompanyId) {
                    await companyApi.updateRoleConfig(currentCompanyId, companyRole, {
                        accessScopeDescription: `Custom permissions active`,
                        permissions: ['jobs.view', 'candidates.view', 'team.manage']
                    });
                }
                showToast('Role configuration saved!', 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, 'roles-permissions');
            } catch (err) {
                console.error('Failed to update role config:', err);
                showToast(err.message || 'Failed to update role configuration.', 'error');
            }
        });
    }

    // Global Click Delegation for Table Action Buttons & Dropdowns
    document.addEventListener('click', async (e) => {
        // 1. View button click
        const viewBtn = e.target.closest('.btn-view-member');
        if (viewBtn) {
            e.stopPropagation();
            const data = { ...viewBtn.dataset };
            activeDropdownMember = data;
            activeRowElement = viewBtn.closest('tr');
            openViewMemberModal(data);
            return;
        }

        // 2. Three dots menu button click
        const menuBtn = e.target.closest('.btn-member-menu');
        if (menuBtn) {
            e.stopPropagation();
            activeDropdownMember = { ...menuBtn.dataset };
            activeRowElement = menuBtn.closest('tr');

            const rect = menuBtn.getBoundingClientRect();
            if (actionDropdown) {
                actionDropdown.style.display = 'block';
                actionDropdown.style.top = `${rect.bottom + 4}px`;
                actionDropdown.style.left = `${Math.min(rect.right - 170, window.innerWidth - 190)}px`;
            }
            return;
        }

        // 3. Configure Role button click
        const configBtn = e.target.closest('.btn-configure-role');
        if (configBtn) {
            e.stopPropagation();
            const roleName = configBtn.getAttribute('data-role') || 'Recruiter';
            openConfigRoleModal(roleName);
            return;
        }

        // 4. Dropdown options click
        const actionViewOpt = e.target.closest('#dropdown-action-view');
        if (actionViewOpt && activeDropdownMember) {
            openViewMemberModal(activeDropdownMember);
            return;
        }

        const actionEditOpt = e.target.closest('#dropdown-action-edit');
        if (actionEditOpt && activeDropdownMember) {
            openEditMemberModal(activeDropdownMember);
            return;
        }

        const actionDeactivateOpt = e.target.closest('#dropdown-action-deactivate');
        if (actionDeactivateOpt && activeDropdownMember) {
            openRemoveMemberModal(activeDropdownMember);
            return;
        }

        // 5. Pending Invitations Actions (Resend / Cancel)
        const resendBtn = e.target.closest('.btn-resend-invite');
        if (resendBtn) {
            e.stopPropagation();
            const data = { ...resendBtn.dataset };
            activeDropdownMember = data;
            activeRowElement = resendBtn.closest('tr');
            openResendInviteModal(data);
            return;
        }

        const cancelBtn = e.target.closest('.btn-cancel-invite');
        if (cancelBtn) {
            e.stopPropagation();
            const id = cancelBtn.getAttribute('data-id');
            const name = cancelBtn.getAttribute('data-name');
            const email = cancelBtn.getAttribute('data-email');
            openCancelInviteModal(id, name, email);
            return;
        }

        // Click outside closes dropdown
        if (actionDropdown && !actionDropdown.contains(e.target)) {
            actionDropdown.style.display = 'none';
        }
    });
}

let currentTeamSubview = 'team-members';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getInitials(name) {
    if (!name) return 'TM';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
}

function getAvatarColor(role) {
    if (!role) return 'purple';
    const r = role.toString().toUpperCase();
    if (r.includes('OWNER') || r.includes('ADMIN')) return 'orange';
    if (r.includes('HIRING') || r.includes('MANAGER')) return 'pink';
    if (r.includes('INTERVIEW')) return 'blue';
    if (r.includes('RECRUIT')) return 'indigo';
    return 'purple';
}

function getRoleBadgeHtml(role) {
    if (!role) return '<span class="tm-role-badge recruiter">Recruiter</span>';
    const r = role.toString().toUpperCase();
    if (r.includes('OWNER') || r === 'COMPANY_OWNER') {
        return '<span class="tm-role-badge owner">Company Owner</span>';
    } else if (r.includes('ADMIN') || r === 'COMPANY_ADMIN') {
        return '<span class="tm-role-badge admin">Company Admin</span>';
    } else if (r.includes('HIRING') || r === 'HIRING_MANAGER') {
        return '<span class="tm-role-badge hiring-manager">Hiring Manager</span>';
    } else if (r.includes('INTERVIEW') || r === 'INTERVIEWER') {
        return '<span class="tm-role-badge interviewer">Interviewer</span>';
    } else {
        return `<span class="tm-role-badge recruiter">${escapeHtml(role)}</span>`;
    }
}

async function loadTeamSubtabData(companyId, viewKey) {
    if (!companyId) return;
    const tableHeader = document.querySelector('.tm-table thead');
    const tableBody = document.getElementById('tm-members-table-body');
    const tableEl = document.querySelector('.tm-card .tm-table');
    if (tableEl && viewKey) {
        tableEl.className = `co-data-table tm-table tm-table-${viewKey}`;
    }

    if (!tableHeader || !tableBody) return;

    if (viewKey === 'team-members') {
        tableHeader.innerHTML = `<tr>
            <th>Member</th>
            <th>Role</th>
            <th>Access</th>
            <th>Status</th>
            <th>Last Active</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        const searchInput = document.getElementById('input-search-team');
        const roleFilter = document.getElementById('select-filter-role');
        const statusFilter = document.getElementById('select-filter-status');

        const params = {};
        if (searchInput && searchInput.value.trim()) params.search = searchInput.value.trim();
        if (roleFilter && roleFilter.value && roleFilter.value !== 'ALL') params.role = roleFilter.value;
        if (statusFilter && statusFilter.value && statusFilter.value !== 'ALL') params.status = statusFilter.value;

        try {
            const res = await companyApi.getTeamMembers(companyId, params);
            const members = (res && res.data) ? res.data : [];

            if (members.length === 0) {
                tableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; padding: 32px; color: #64748B;">No team members found.</td></tr>`;
                return;
            }

            tableBody.innerHTML = members.map(m => {
                const initials = getInitials(m.name || m.email);
                const avatarColor = getAvatarColor(m.role);
                const roleBadge = getRoleBadgeHtml(m.role);
                const accessDesc = m.accessDescription || (m.accessType === 'FULL' ? 'Full hiring access' : 'Custom access');
                const statusPillClass = (m.status === 'ACTIVE' || !m.status) ? 'active' : 'inactive';
                const statusText = (m.status === 'ACTIVE' || !m.status) ? 'Active' : (m.status || 'Inactive');
                const lastActive = m.lastActiveFormatted || 'Recently';

                return `<tr>
                    <td>
                        <div class="tm-member-cell">
                            <div class="tm-avatar ${avatarColor}">${initials}</div>
                            <div>
                                <div class="tm-member-name">${escapeHtml(m.name || 'Team Member')}</div>
                                <div class="tm-member-email">${escapeHtml(m.email || '')}</div>
                            </div>
                        </div>
                    </td>
                    <td>${roleBadge}</td>
                    <td>
                        <div class="tm-access-info">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                            <span>${escapeHtml(accessDesc)}</span>
                        </div>
                    </td>
                    <td><span class="tm-status-pill ${statusPillClass}">${escapeHtml(statusText)}</span></td>
                    <td class="tm-time-text">${escapeHtml(lastActive)}</td>
                    <td style="text-align: right;">
                        <div class="tm-actions-cell">
                            <button type="button" class="tm-btn-view btn-view-member"
                                data-id="${m.id}"
                                data-name="${escapeHtml(m.name || '')}"
                                data-email="${escapeHtml(m.email || '')}"
                                data-role="${escapeHtml(m.role || '')}"
                                data-dept="${escapeHtml(m.department || '')}"
                                data-title="${escapeHtml(m.title || '')}"
                                data-phone="${escapeHtml(m.phone || '')}"
                                data-location="${escapeHtml(m.location || '')}"
                                data-access="${escapeHtml(accessDesc)}"
                                data-status="${escapeHtml(statusText)}"
                                data-joined="${escapeHtml(m.joinedAtFormatted || '')}"
                                data-active="${escapeHtml(lastActive)}">View</button>
                            <button type="button" class="co-btn-action btn-member-menu"
                                data-id="${m.id}"
                                data-name="${escapeHtml(m.name || '')}"
                                data-email="${escapeHtml(m.email || '')}"
                                data-role="${escapeHtml(m.role || '')}"
                                data-dept="${escapeHtml(m.department || '')}"
                                data-title="${escapeHtml(m.title || '')}"
                                data-phone="${escapeHtml(m.phone || '')}"
                                data-location="${escapeHtml(m.location || '')}"
                                data-access="${escapeHtml(accessDesc)}"
                                data-status="${escapeHtml(statusText)}"
                                data-joined="${escapeHtml(m.joinedAtFormatted || '')}"
                                data-active="${escapeHtml(lastActive)}" title="Options">⋮</button>
                        </div>
                    </td>
                </tr>`;
            }).join('');
        } catch (e) {
            console.error('Failed to load team members:', e);
            tableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; padding: 32px; color: #EF4444;">Failed to load team members from server.</td></tr>`;
        }
    } else if (viewKey === 'pending-invitations') {
        tableHeader.innerHTML = `<tr>
            <th>Recipient Email</th>
            <th>Role</th>
            <th>Invited On</th>
            <th>Expires In</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        try {
            const res = await companyApi.getInvitations(companyId);
            const invitations = (res && res.data) ? res.data.filter(i => i.status === 'PENDING' || !i.status) : [];

            if (invitations.length === 0) {
                tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 32px; color: #64748B;">No pending invitations found.</td></tr>`;
                return;
            }

            tableBody.innerHTML = invitations.map(inv => {
                const initials = getInitials(inv.fullName || inv.email);
                const roleBadge = getRoleBadgeHtml(inv.role);
                const invitedOn = inv.createdAtFormatted || 'Recently';
                const expires = inv.expiresAtFormatted || '7 days remaining';

                return `<tr>
                    <td>
                        <div class="tm-member-cell">
                            <div class="tm-avatar sm purple">${initials}</div>
                            <div>
                                <div class="tm-member-name" style="font-size:0.875rem;">${escapeHtml(inv.fullName || inv.email)}</div>
                                <div class="tm-member-email dark">${escapeHtml(inv.email)}</div>
                            </div>
                        </div>
                    </td>
                    <td>${roleBadge}</td>
                    <td class="tm-time-text">${escapeHtml(invitedOn)}</td>
                    <td><span class="tm-expire-badge">${escapeHtml(expires)}</span></td>
                    <td style="text-align: right;">
                        <div class="tm-actions-cell">
                            <button type="button" class="tm-btn-resend btn-resend-invite" data-id="${inv.id}" data-name="${escapeHtml(inv.fullName || inv.email)}" data-email="${escapeHtml(inv.email)}" data-role="${escapeHtml(inv.role || '')}" data-dept="${escapeHtml(inv.department || '')}">Resend</button>
                            <button type="button" class="tm-btn-cancel btn-cancel-invite" data-id="${inv.id}" data-name="${escapeHtml(inv.fullName || inv.email)}" data-email="${escapeHtml(inv.email)}">Cancel</button>
                        </div>
                    </td>
                </tr>`;
            }).join('');
        } catch (e) {
            console.error('Failed to load invitations:', e);
            tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 32px; color: #EF4444;">Failed to load pending invitations.</td></tr>`;
        }
    } else if (viewKey === 'roles-permissions') {
        tableHeader.innerHTML = `<tr>
            <th>Role Name</th>
            <th>Access Level</th>
            <th>Permissions Description</th>
            <th>Active Members</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        try {
            const res = await companyApi.getCompanyRoles(companyId);
            const roles = (res && res.data) ? res.data : [];

            if (roles.length === 0) {
                tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 32px; color: #64748B;">No roles configured.</td></tr>`;
                return;
            }

            tableBody.innerHTML = roles.map(r => {
                const roleBadge = getRoleBadgeHtml(r.role);
                const accessLevel = r.accessScope || 'Role Access';
                const permsDesc = (r.permissions && r.permissions.length > 0)
                    ? `${r.permissions.length} permissions configured.`
                    : 'Standard role permissions.';
                const membersCount = r.assignedMembersFormatted || `${r.assignedMembersCount || 0} members`;

                return `<tr>
                    <td>${roleBadge}</td>
                    <td><div class="tm-access-info"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg><span>${escapeHtml(accessLevel)}</span></div></td>
                    <td class="tm-time-text">${escapeHtml(permsDesc)}</td>
                    <td><strong>${escapeHtml(membersCount)}</strong></td>
                    <td style="text-align: right;"><button type="button" class="tm-btn-configure btn-configure-role" data-role="${r.role}">Configure</button></td>
                </tr>`;
            }).join('');
        } catch (e) {
            console.error('Failed to load roles:', e);
            tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 32px; color: #EF4444;">Failed to load role configurations.</td></tr>`;
        }
    } else if (viewKey === 'activity') {
        tableHeader.innerHTML = `<tr>
            <th>Action</th>
            <th>Performed By</th>
            <th>Role / Details</th>
            <th style="text-align: right;">Time</th>
        </tr>`;

        try {
            const res = await companyApi.getActivityLogs(companyId);
            const logs = (res && res.data) ? res.data : [];

            if (logs.length === 0) {
                tableBody.innerHTML = `<tr><td colspan="4" style="text-align: center; padding: 32px; color: #64748B;">No team activity logged yet.</td></tr>`;
                return;
            }

            tableBody.innerHTML = logs.map(log => {
                const actionTitle = log.description || log.actionType || 'Team activity';
                const actor = log.actorName || 'System';
                const details = log.targetRole ? `For role: ${log.targetRole}` : (log.details || log.targetEmail || '-');
                const timeStr = log.relativeTime || log.timestampFormatted || 'Recently';

                return `<tr>
                    <td><strong>${escapeHtml(actionTitle)}</strong></td>
                    <td>${escapeHtml(actor)}</td>
                    <td><span class="tm-role-badge recruiter sm">${escapeHtml(details)}</span></td>
                    <td class="tm-time-text" style="text-align: right;">${escapeHtml(timeStr)}</td>
                </tr>`;
            }).join('');
        } catch (e) {
            console.error('Failed to load activity logs:', e);
            tableBody.innerHTML = `<tr><td colspan="4" style="text-align: center; padding: 32px; color: #EF4444;">Failed to load team activity logs.</td></tr>`;
        }
    }
}

async function loadTeamSectionData(companyId) {
    if (!companyId) companyId = currentCompanyId || 1;

    try {
        // Load stats
        const statsRes = await companyApi.getTeamStats(companyId);
        if (statsRes && statsRes.data) {
            const d = statsRes.data;
            const total = d.totalMembersCount !== undefined ? d.totalMembersCount : 0;
            const active = d.activeMembersCount !== undefined ? d.activeMembersCount : 0;
            const pending = d.pendingInvitationsCount !== undefined ? d.pendingInvitationsCount : 0;
            const rolesCount = d.rolesConfiguredCount !== undefined ? d.rolesConfiguredCount : 0;

            const statTotalEl = document.getElementById('tm-stat-total');
            const statActiveEl = document.getElementById('tm-stat-active');
            const statPendingEl = document.getElementById('tm-stat-pending');
            const statRolesEl = document.getElementById('tm-stat-roles');

            if (statTotalEl) statTotalEl.textContent = total;
            if (statActiveEl) statActiveEl.textContent = active;
            if (statPendingEl) statPendingEl.textContent = pending;
            if (statRolesEl) statRolesEl.textContent = rolesCount;

            const totalSubEl = document.getElementById('tm-stat-total-sub');
            const activeSubEl = document.getElementById('tm-stat-active-sub');
            const pendingSubEl = document.getElementById('tm-stat-pending-sub');
            const rolesSubEl = document.getElementById('tm-stat-roles-sub');

            const activePct = total > 0 ? Math.round((active / total) * 100) : 100;
            if (totalSubEl) totalSubEl.innerHTML = `<span>Active team total</span>`;
            if (activeSubEl) activeSubEl.innerHTML = `<span>${activePct}% of total members</span>`;
            if (pendingSubEl) pendingSubEl.innerHTML = `<span>${pending} pending invites</span>`;

            if (rolesSubEl && d.roleBreakdown) {
                const rolesList = Object.keys(d.roleBreakdown).map(r => {
                    if (r === 'COMPANY_OWNER') return 'Owner';
                    if (r === 'COMPANY_ADMIN') return 'Admin';
                    if (r === 'HIRING_MANAGER') return 'HM';
                    if (r === 'RECRUITER') return 'Recruiter';
                    if (r === 'INTERVIEWER') return 'Interviewer';
                    return r;
                }).join(', ');
                rolesSubEl.innerHTML = `<span>${rolesList || 'Active roles'}</span>`;
            }
        }
    } catch (e) {
        console.warn('Could not load team stats from backend:', e);
    }

    // Load active subtab table data from backend
    await loadTeamSubtabData(companyId, currentTeamSubview);
}

/* ==========================================================================
   APPLICATIONS VIEW SECTION HANDLERS (Matching media_1789264736543.png)
   ========================================================================== */

let appSourceDonutChartInstance = null;

function initAppSourceDonutChart() {
    const canvas = document.getElementById('appSourceChart');
    if (!canvas || typeof Chart === 'undefined') return;

    if (appSourceDonutChartInstance) {
        appSourceDonutChartInstance.destroy();
    }

    const ctx = canvas.getContext('2d');
    appSourceDonutChartInstance = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['LinkedIn', 'Company Portal', 'Referrals', 'Indeed / Boards'],
            datasets: [{
                data: [104, 69, 45, 30],
                backgroundColor: ['#3B82F6', '#6366F1', '#10B981', '#F59E0B'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            cutout: '76%',
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    callbacks: {
                        label: function(context) {
                            return ' ' + context.label + ': ' + context.raw + ' applications';
                        }
                    }
                }
            }
        }
    });
}

/* ==========================================================================
   REAL APPLICATIONS SECTION DATA FETCHING & RENDERING
   ========================================================================== */

async function loadApplicationsSectionData(companyId) {
    if (!companyId) return;

    // 1. Fetch Real Pipeline Stats
    try {
        const statsRes = await companyApi.getApplicationStats();
        if (statsRes && statsRes.data) {
            updateApplicationStatsUI(statsRes.data);
        }
    } catch (e) {
        console.warn('Failed to fetch real application pipeline stats:', e);
    }

    // 2. Fetch Real Applications List
    try {
        const appsRes = await companyApi.getApplications({ page: 0, size: 50 });
        if (appsRes && appsRes.data) {
            const appList = Array.isArray(appsRes.data) ? appsRes.data : (appsRes.data.content || []);
            if (appList && appList.length > 0) {
                renderApplicationsTable(appList);
                populateJobFilterOptions(appList);
            }
        }
    } catch (e) {
        console.warn('Failed to fetch real applications data:', e);
    }
}

function updateApplicationStatsUI(pipelineStats = {}) {
    const review = (pipelineStats['IN_REVIEW'] || 0) + (pipelineStats['UNDER_REVIEW'] || 0) + (pipelineStats['APPLIED'] || 0) + (pipelineStats['SUBMITTED'] || 0);
    const shortlisted = pipelineStats['SHORTLISTED'] || 0;
    const interviewed = (pipelineStats['INTERVIEWED'] || 0) + (pipelineStats['INTERVIEW_SCHEDULED'] || 0);
    const rejected = pipelineStats['REJECTED'] || 0;
    const hired = pipelineStats['HIRED'] || 0;
    const total = review + shortlisted + interviewed + rejected + hired;

    if (total === 0) return;

    const totalEl = document.getElementById('app-stat-total');
    const reviewEl = document.getElementById('app-stat-review');
    const shortlistEl = document.getElementById('app-stat-shortlisted');
    const interviewEl = document.getElementById('app-stat-interviewed');
    const rejectEl = document.getElementById('app-stat-rejected');

    if (totalEl) totalEl.textContent = total;
    if (reviewEl) reviewEl.textContent = review;
    if (shortlistEl) shortlistEl.textContent = shortlisted;
    if (interviewEl) interviewEl.textContent = interviewed;
    if (rejectEl) rejectEl.textContent = rejected;

    const tabAll = document.querySelector('[data-app-tab="all"] .app-tab-count');
    const tabShortlist = document.querySelector('[data-app-tab="shortlisted"] .app-tab-count');
    const tabReview = document.querySelector('[data-app-tab="review"] .app-tab-count');
    const tabInterview = document.querySelector('[data-app-tab="interviewed"] .app-tab-count');
    const tabReject = document.querySelector('[data-app-tab="rejected"] .app-tab-count');
    const tabHired = document.querySelector('[data-app-tab="hired"] .app-tab-count');

    if (tabAll) tabAll.textContent = total;
    if (tabShortlist) tabShortlist.textContent = shortlisted;
    if (tabReview) tabReview.textContent = review;
    if (tabInterview) tabInterview.textContent = interviewed;
    if (tabReject) tabReject.textContent = rejected;
    if (tabHired) tabHired.textContent = hired;
}

function renderApplicationsTable(appList = []) {
    const tbody = document.getElementById('app-table-body');
    if (!tbody || !appList || appList.length === 0) return;

    tbody.innerHTML = appList.map(app => {
        const id = app.id || app.applicationId;
        const name = app.applicantName || app.candidateName || app.name || 'Candidate';
        const email = app.applicantEmail || app.email || 'candidate@email.com';
        const role = app.jobTitle || app.role || 'Software Engineer';
        const loc = app.location || 'Remote';
        const appliedDate = app.appliedDate ? app.appliedDate : (app.createdAt ? new Date(app.createdAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : '7 Sep 2025');
        const statusRaw = (app.status || 'UNDER_REVIEW').toString().toUpperCase();

        let statusKey = 'review';
        let statusLabel = 'Under Review';
        let dotColor = 'amber';

        if (statusRaw.includes('SHORTLIST')) {
            statusKey = 'shortlisted';
            statusLabel = 'Shortlisted';
            dotColor = 'green';
        } else if (statusRaw.includes('INTERVIEW')) {
            statusKey = 'interviewed';
            statusLabel = 'Interviewed';
            dotColor = 'blue';
        } else if (statusRaw.includes('REJECT')) {
            statusKey = 'rejected';
            statusLabel = 'Rejected';
            dotColor = 'red';
        } else if (statusRaw.includes('HIRE')) {
            statusKey = 'hired';
            statusLabel = 'Hired';
            dotColor = 'green';
        }

        const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CN';
        const avatarColorClass = statusKey === 'shortlisted' ? 'green' : statusKey === 'rejected' ? 'red' : statusKey === 'hired' ? 'green' : 'purple';

        return `
            <tr data-app-id="${id}" data-status="${statusKey}" data-job="${role}" data-dept="Engineering" data-loc="${loc}">
                <td class="app-checkbox-col" style="text-align: center;"><input type="checkbox" class="app-checkbox app-row-check"></td>
                <td>
                    <div class="app-candidate-cell">
                        <div class="app-avatar ${avatarColorClass}">${initials}</div>
                        <div>
                            <div class="app-cand-name">${name}</div>
                            <div class="app-cand-email">${email}</div>
                        </div>
                    </div>
                </td>
                <td><span class="app-job-title">${role}</span></td>
                <td><span class="app-date-text">${appliedDate}</span></td>
                <td>
                    <span class="app-status-pill ${statusKey}">
                        <span class="app-status-dot ${dotColor}"></span> ${statusLabel}
                    </span>
                </td>
                <td><span class="app-exp-text">4.5 yrs</span></td>
                <td><span class="app-loc-text">${loc}</span></td>
                <td style="text-align: right;">
                    <div class="app-actions-group">
                        <button class="app-action-icon btn-cand-contact" data-id="${id}" data-name="${name}" data-email="${email}" data-role="${role}" title="Contact Candidate">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        </button>
                        <button class="app-action-icon btn-cand-view" data-id="${id}" title="View Application Details">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        </button>
                        <button class="app-action-icon btn-cand-menu" data-id="${id}" title="More Options">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function populateJobFilterOptions(appList = []) {
    const jobSelect = document.getElementById('app-filter-job');
    if (!jobSelect || !appList) return;

    const jobsSet = new Set();
    appList.forEach(a => {
        const title = a.jobTitle || a.role;
        if (title) jobsSet.add(title);
    });

    if (jobsSet.size > 0) {
        const currentVal = jobSelect.value;
        const optionsHtml = ['<option value="all">All Jobs</option>']
            .concat(Array.from(jobsSet).map(j => `<option value="${j}">${j}</option>`));
        jobSelect.innerHTML = optionsHtml.join('');
        if (currentVal && jobsSet.has(currentVal)) jobSelect.value = currentVal;
    }
}

function setupApplicationsSectionHandlers() {
    // 1. Initialize Doughnut Chart
    initAppSourceDonutChart();

    // 2. Subtabs Filtering
    const appTabBtns = document.querySelectorAll('.app-tab-btn');
    const appRows = document.querySelectorAll('#app-table-body tr');

    appTabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            appTabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const selectedTab = btn.getAttribute('data-app-tab');
            filterApplicationsTable(selectedTab);
        });
    });

    // 3. Search & Filter Popover Hover Card Logic
    const searchInput = document.getElementById('app-search-input');
    const jobSelect = document.getElementById('app-filter-job');
    const deptSelect = document.getElementById('app-filter-dept');
    const locSelect = document.getElementById('app-filter-location');
    const sortSelect = document.getElementById('app-sort-by');
    const resetBtn = document.getElementById('btn-app-reset-filters');

    const filterTriggerBtn = document.getElementById('btn-app-toggle-filters');
    const filterPopoverCard = document.getElementById('app-filters-popover');
    const filterBadge = document.getElementById('app-active-filter-badge');
    const popoverApplyBtn = document.getElementById('btn-popover-apply');
    const popoverResetBtn = document.getElementById('btn-popover-reset');
    const popoverClearAllBtn = document.getElementById('btn-popover-clear-all');

    function updateActiveFilterBadge() {
        let count = 0;
        if (jobSelect && jobSelect.value !== 'all') count++;
        if (deptSelect && deptSelect.value !== 'all') count++;
        if (locSelect && locSelect.value !== 'all') count++;
        if (sortSelect && sortSelect.value !== 'recent') count++;

        if (filterBadge) {
            if (count > 0) {
                filterBadge.textContent = count;
                filterBadge.style.display = 'inline-flex';
            } else {
                filterBadge.style.display = 'none';
            }
        }
        if (filterTriggerBtn) {
            filterTriggerBtn.classList.toggle('active', count > 0);
        }
    }

    function applyFilters() {
        updateActiveFilterBadge();
        const activeTabBtn = document.querySelector('.app-tab-btn.active');
        const selectedTab = activeTabBtn ? activeTabBtn.getAttribute('data-app-tab') : 'all';
        filterApplicationsTable(selectedTab);
    }

    // Toggle Filter Popover Card
    if (filterTriggerBtn && filterPopoverCard) {
        filterTriggerBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = filterPopoverCard.classList.contains('show');
            filterPopoverCard.classList.toggle('show', !isOpen);
            filterTriggerBtn.classList.toggle('active', !isOpen || (filterBadge && filterBadge.style.display !== 'none'));
        });

        document.addEventListener('click', (e) => {
            if (!e.target.closest('.app-filter-popover-wrapper')) {
                filterPopoverCard.classList.remove('show');
                updateActiveFilterBadge();
            }
        });
    }

    if (searchInput) searchInput.addEventListener('input', applyFilters);
    if (jobSelect) jobSelect.addEventListener('change', applyFilters);
    if (deptSelect) deptSelect.addEventListener('change', applyFilters);
    if (locSelect) locSelect.addEventListener('change', applyFilters);
    if (sortSelect) sortSelect.addEventListener('change', applyFilters);

    if (popoverApplyBtn) {
        popoverApplyBtn.addEventListener('click', () => {
            applyFilters();
            if (filterPopoverCard) filterPopoverCard.classList.remove('show');
            let activeCount = 0;
            if (jobSelect && jobSelect.value !== 'all') activeCount++;
            if (deptSelect && deptSelect.value !== 'all') activeCount++;
            if (locSelect && locSelect.value !== 'all') activeCount++;
            if (typeof showToast === 'function') {
                showToast(`Filters applied${activeCount > 0 ? ` (${activeCount} active)` : ''}`, 'success');
            }
        });
    }

    function resetAllFilters() {
        if (searchInput) searchInput.value = '';
        if (jobSelect) jobSelect.value = 'all';
        if (deptSelect) deptSelect.value = 'all';
        if (locSelect) locSelect.value = 'all';
        if (sortSelect) sortSelect.value = 'recent';
        applyFilters();
        if (filterPopoverCard) filterPopoverCard.classList.remove('show');
        if (typeof showToast === 'function') showToast('Filters reset', 'info');
    }

    if (resetBtn) resetBtn.addEventListener('click', resetAllFilters);
    if (popoverResetBtn) popoverResetBtn.addEventListener('click', resetAllFilters);
    if (popoverClearAllBtn) popoverClearAllBtn.addEventListener('click', resetAllFilters);

    function filterApplicationsTable(tab = 'all') {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedJob = jobSelect ? jobSelect.value : 'all';
        const selectedDept = deptSelect ? deptSelect.value : 'all';
        const selectedLoc = locSelect ? locSelect.value : 'all';

        let visibleCount = 0;

        appRows.forEach(row => {
            const status = row.getAttribute('data-status');
            const job = row.getAttribute('data-job') || '';
            const dept = row.getAttribute('data-dept') || '';
            const loc = row.getAttribute('data-loc') || '';
            const textContent = row.textContent.toLowerCase();

            let matchesTab = (tab === 'all') || (status === tab);
            let matchesQuery = !query || textContent.includes(query);
            let matchesJob = (selectedJob === 'all') || (job === selectedJob);
            let matchesDept = (selectedDept === 'all') || (dept === selectedDept);
            let matchesLoc = (selectedLoc === 'all') || (loc.includes(selectedLoc));

            if (matchesTab && matchesQuery && matchesJob && matchesDept && matchesLoc) {
                row.style.display = '';
                visibleCount++;
            } else {
                row.style.display = 'none';
            }
        });

        // Update footer info
        const rangeEl = document.getElementById('app-pagi-range');
        if (rangeEl) {
            rangeEl.textContent = visibleCount > 0 ? `1-${visibleCount}` : '0-0';
        }
    }

    // 4. Selection Mode & Checkbox Logic
    let isAppSelectMode = false;
    const toggleSelectBtn = document.getElementById('btn-toggle-select-mode');
    const selectModeText = document.getElementById('btn-select-mode-text');
    const viewApplications = document.getElementById('view-applications');
    const bulkToolbar = document.getElementById('app-bulk-actions-toolbar');
    const selectedCountEl = document.getElementById('app-bulk-selected-count');
    const checkAll = document.getElementById('app-check-all');

    function updateSelectModeUI() {
        if (isAppSelectMode) {
            if (viewApplications) viewApplications.classList.add('app-selection-mode-active');
            if (toggleSelectBtn) toggleSelectBtn.classList.add('active-mode');
            if (selectModeText) selectModeText.textContent = 'Cancel Selection';
            if (bulkToolbar) bulkToolbar.style.display = 'flex';
        } else {
            if (viewApplications) viewApplications.classList.remove('app-selection-mode-active');
            if (toggleSelectBtn) toggleSelectBtn.classList.remove('active-mode');
            if (selectModeText) selectModeText.textContent = 'Select Applications';
            if (bulkToolbar) bulkToolbar.style.display = 'none';

            // Reset all checkboxes on cancel
            if (checkAll) {
                checkAll.checked = false;
                checkAll.indeterminate = false;
            }
            document.querySelectorAll('.app-row-check').forEach(cb => cb.checked = false);
        }
        updateSelectedCount();
    }

    if (toggleSelectBtn) {
        toggleSelectBtn.addEventListener('click', () => {
            isAppSelectMode = !isAppSelectMode;
            updateSelectModeUI();
        });
    }

    function updateSelectedCount() {
        const checkedRowChecks = document.querySelectorAll('.app-row-check:checked');
        const totalRowChecks = document.querySelectorAll('.app-row-check');

        if (selectedCountEl) {
            selectedCountEl.textContent = `${checkedRowChecks.length} selected`;
        }

        if (checkAll && totalRowChecks.length > 0) {
            checkAll.checked = (checkedRowChecks.length === totalRowChecks.length);
            checkAll.indeterminate = (checkedRowChecks.length > 0 && checkedRowChecks.length < totalRowChecks.length);
        }
    }

    if (checkAll) {
        checkAll.addEventListener('change', (e) => {
            const rowChecks = document.querySelectorAll('.app-row-check');
            rowChecks.forEach(cb => {
                cb.checked = e.target.checked;
            });
            updateSelectedCount();
        });
    }

    const tableBody = document.getElementById('app-table-body');
    if (tableBody) {
        tableBody.addEventListener('change', (e) => {
            if (e.target.classList.contains('app-row-check')) {
                updateSelectedCount();
            }
        });
    }

    // Bulk Toolbar Actions
    const bulkContactBtn = document.getElementById('btn-app-bulk-contact');
    if (bulkContactBtn) {
        bulkContactBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application to contact', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`Opening contact modal for ${checked.length} candidates`, 'info');
        });
    }

    const bulkShortlistBtn = document.getElementById('btn-app-bulk-shortlist');
    if (bulkShortlistBtn) {
        bulkShortlistBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`${checked.length} candidate(s) moved to Shortlisted!`, 'success');
        });
    }

    const bulkRejectBtn = document.getElementById('btn-app-bulk-reject');
    if (bulkRejectBtn) {
        bulkRejectBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`${checked.length} candidate application(s) updated to Rejected.`, 'info');
        });
    }

    const bulkExportBtn = document.getElementById('btn-app-bulk-export');
    if (bulkExportBtn) {
        bulkExportBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application to export', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`Exporting data for ${checked.length} selected candidate(s)...`, 'success');
        });
    }

    const bulkDeselectBtn = document.getElementById('btn-app-bulk-deselect');
    if (bulkDeselectBtn) {
        bulkDeselectBtn.addEventListener('click', () => {
            if (checkAll) {
                checkAll.checked = false;
                checkAll.indeterminate = false;
            }
            document.querySelectorAll('.app-row-check').forEach(cb => cb.checked = false);
            updateSelectedCount();
        });
    }

    // 5. Candidate Action Buttons & 3-Dots Dropdown Menu
    let activeRowData = null;
    const rowDropdown = document.getElementById('app-row-actions-dropdown');

    function closeRowActionsDropdown() {
        if (rowDropdown) {
            rowDropdown.style.display = 'none';
            rowDropdown.classList.remove('show');
        }
    }

    const contactBtns = document.querySelectorAll('.btn-cand-contact');
    contactBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const name = btn.getAttribute('data-name') || 'Candidate';
            const email = btn.getAttribute('data-email') || '';
            const role = btn.getAttribute('data-role') || 'Applicant';
            openContactManagerModal({ name, email, role });
        });
    });

    const viewBtns = document.querySelectorAll('.btn-cand-view');
    viewBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const row = btn.closest('tr');
            const name = row?.querySelector('.app-cand-name')?.textContent.trim() || 'Priya Nair';
            const email = row?.querySelector('.app-cand-email')?.textContent.trim() || 'priya.nair@email.com';
            const avatar = row?.querySelector('.app-avatar')?.textContent.trim() || 'PN';
            const role = row?.querySelector('.app-job-title')?.textContent.trim() || 'Senior Frontend Developer';
            const stage = row?.querySelector('.app-status-pill')?.textContent.trim() || 'Under Review';
            const exp = row?.querySelector('.app-exp-text')?.textContent.trim() || '5.5 yrs';
            const loc = row?.querySelector('.app-loc-text')?.textContent.trim() || 'Bangalore, Karnataka, India';
            const appliedDate = row?.querySelector('.app-date-text')?.textContent.trim() || '7 Sep 2025';

            openCandidateProfileModal({
                candidateName: name,
                avatar: avatar,
                email: email,
                role: role,
                stage: stage,
                exp: exp,
                location: loc,
                appliedDate: appliedDate
            });
        });
    });

    const menuBtns = document.querySelectorAll('.btn-cand-menu');
    menuBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const row = btn.closest('tr');
            if (!row || !rowDropdown) return;

            const name = row.querySelector('.app-cand-name')?.textContent?.trim() || 'Candidate';
            const email = row.querySelector('.app-cand-email')?.textContent?.trim() || 'candidate@email.com';
            const role = row.querySelector('.app-job-title')?.textContent?.trim() || 'Applicant';
            const avatar = row.querySelector('.app-avatar')?.textContent?.trim() || 'CN';
            const stage = row.querySelector('.app-status-pill')?.textContent?.trim() || 'Under Review';
            const location = row.querySelector('.app-loc-text')?.textContent?.trim() || 'Remote';
            const exp = row.querySelector('.app-exp-text')?.textContent?.trim() || 'N/A';
            const appliedDate = row.querySelector('.app-date-text')?.textContent?.trim() || '7 Sep 2025';

            activeRowData = { row, name, email, role, avatar, stage, location, exp, appliedDate };

            const rect = btn.getBoundingClientRect();
            const dropdownWidth = 215;
            const dropdownHeight = 210;

            let leftPos = rect.right - dropdownWidth;
            if (leftPos < 10) leftPos = 10;
            if (leftPos + dropdownWidth > window.innerWidth - 10) {
                leftPos = window.innerWidth - dropdownWidth - 10;
            }

            let topPos = rect.bottom + 6;
            if (rect.bottom + dropdownHeight > window.innerHeight - 10 && rect.top > dropdownHeight) {
                topPos = rect.top - dropdownHeight - 6;
            }

            rowDropdown.style.position = 'fixed';
            rowDropdown.style.top = `${topPos}px`;
            rowDropdown.style.left = `${leftPos}px`;
            rowDropdown.style.display = 'flex';
            rowDropdown.classList.add('show');
        });
    });

    document.addEventListener('click', (e) => {
        if (rowDropdown && !e.target.closest('#app-row-actions-dropdown') && !e.target.closest('.btn-cand-menu')) {
            closeRowActionsDropdown();
        }
    });

    window.addEventListener('scroll', () => {
        closeRowActionsDropdown();
    }, true);

    // Row Action Dropdown Items
    const rowActView = rowDropdown?.querySelector('.btn-row-act-view');
    if (rowActView) {
        rowActView.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                openCandidateProfileModal({
                    candidateName: activeRowData.name,
                    avatar: activeRowData.avatar,
                    email: activeRowData.email,
                    role: activeRowData.role,
                    stage: activeRowData.stage,
                    exp: activeRowData.exp,
                    location: activeRowData.location,
                    appliedDate: activeRowData.appliedDate
                });
            }
        });
    }

    const rowActInterview = rowDropdown?.querySelector('.btn-row-act-interview');
    if (rowActInterview) {
        rowActInterview.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData && typeof openScheduleInterviewModal === 'function') {
                openScheduleInterviewModal({
                    candidateName: activeRowData.name,
                    email: activeRowData.email,
                    role: activeRowData.role,
                    avatar: activeRowData.avatar,
                    title: `Technical Interview with ${activeRowData.name}`
                });
            }
        });
    }

    const rowActContact = rowDropdown?.querySelector('.btn-row-act-contact');
    if (rowActContact) {
        rowActContact.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData && typeof openContactManagerModal === 'function') {
                openContactManagerModal({
                    name: activeRowData.name,
                    email: activeRowData.email,
                    role: activeRowData.role
                });
            }
        });
    }

    const rowActShortlist = rowDropdown?.querySelector('.btn-row-act-shortlist');
    if (rowActShortlist) {
        rowActShortlist.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                const targetRow = activeRowData.row;
                const candName = activeRowData.name;
                openStageConfirmationPopup({
                    action: 'move',
                    candidateName: candName,
                    targetStage: 'Shortlisted',
                    onConfirm: () => {
                        const pill = targetRow?.querySelector('.app-status-pill');
                        if (pill) {
                            pill.className = 'app-status-pill shortlisted';
                            pill.innerHTML = '<span class="app-status-dot green"></span> Shortlisted';
                        }
                        if (typeof showToast === 'function') {
                            showToast(`Candidate ${candName} moved to Shortlisted!`, 'success');
                        }
                    }
                });
            }
        });
    }

    const rowActReject = rowDropdown?.querySelector('.btn-row-act-reject');
    if (rowActReject) {
        rowActReject.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                const targetRow = activeRowData.row;
                const candName = activeRowData.name;
                openStageConfirmationPopup({
                    action: 'reject',
                    candidateName: candName,
                    targetStage: 'Rejected',
                    onConfirm: () => {
                        const pill = targetRow?.querySelector('.app-status-pill');
                        if (pill) {
                            pill.className = 'app-status-pill rejected';
                            pill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                        }
                        if (typeof showToast === 'function') {
                            showToast(`Candidate ${candName} marked as Rejected.`, 'error');
                        }
                    }
                });
            }
        });
    }

    // 6. Pagination Page Buttons
    const pageNums = document.querySelectorAll('.app-pagi-num');
    const prevBtn = document.getElementById('btn-app-prev');
    const nextBtn = document.getElementById('btn-app-next');

    pageNums.forEach(btn => {
        btn.addEventListener('click', () => {
            pageNums.forEach(p => p.classList.remove('active'));
            btn.classList.add('active');
            const page = btn.getAttribute('data-page');
            
            if (prevBtn) {
                if (page === '1') {
                    prevBtn.classList.add('disabled');
                    prevBtn.disabled = true;
                } else {
                    prevBtn.classList.remove('disabled');
                    prevBtn.disabled = false;
                }
            }

            if (typeof showToast === 'function') {
                showToast(`Loaded Page ${page} of Applications`, 'info');
            }
        });
    });

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            const activePage = document.querySelector('.app-pagi-num.active');
            if (activePage && activePage.previousElementSibling && activePage.previousElementSibling.classList.contains('app-pagi-num')) {
                activePage.previousElementSibling.click();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            const activePage = document.querySelector('.app-pagi-num.active');
            if (activePage && activePage.nextElementSibling && activePage.nextElementSibling.classList.contains('app-pagi-num')) {
                activePage.nextElementSibling.click();
            }
        });
    }

    // 7. Quick Actions & Header Export Button
    const exportBtn = document.getElementById('btn-export-applications');
    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Exporting applications CSV report...', 'success');
        });
    }

    const quickDownload = document.getElementById('btn-app-quick-download');
    if (quickDownload) {
        quickDownload.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Downloading candidate applications CSV...', 'success');
        });
    }

    const quickShortlist = document.getElementById('btn-app-quick-shortlist');
    if (quickShortlist) {
        quickShortlist.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Selected candidates moved to Shortlisted stage.', 'success');
        });
    }

    const quickInterview = document.getElementById('btn-app-quick-interview');
    if (quickInterview) {
        quickInterview.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Bulk interview scheduler tool launched.', 'info');
        });
    }

    const quickEmail = document.getElementById('btn-app-quick-email');
    if (quickEmail) {
        quickEmail.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Opening bulk notification composer...', 'info');
        });
    }
}

/* ==========================================================================
   INTERVIEW DETAILS MODAL (#modal-interview-details) HANDLERS
   ========================================================================== */

export function openInterviewDetailsModal(data = {}) {
    const modal = document.getElementById('modal-interview-details');
    if (!modal) return;

    if (data.avatar) {
        const el = document.getElementById('int-cand-avatar');
        if (el) el.textContent = data.avatar;
    }
    if (data.candidateName) {
        const el = document.getElementById('int-cand-name');
        if (el) el.textContent = data.candidateName;
    }
    if (data.stage) {
        const el = document.getElementById('int-cand-stage');
        if (el) el.textContent = data.stage;
    }
    if (data.roleId) {
        const el = document.getElementById('int-cand-role-id');
        if (el) el.textContent = data.roleId;
    }
    if (data.email) {
        const el = document.getElementById('int-cand-email');
        if (el) el.textContent = data.email;
    }
    if (data.phone) {
        const el = document.getElementById('int-cand-phone');
        if (el) el.textContent = data.phone;
    }
    if (data.location) {
        const el = document.getElementById('int-cand-location');
        if (el) el.textContent = data.location;
    }
    if (data.title) {
        const el1 = document.getElementById('int-hero-title');
        const el2 = document.getElementById('int-info-title-val');
        if (el1) el1.textContent = data.title;
        if (el2) el2.textContent = data.title;
    }
    if (data.type) {
        const el1 = document.getElementById('int-hero-type');
        const el2 = document.getElementById('int-val-type');
        if (el1) el1.textContent = data.type;
        if (el2) el2.textContent = data.type;
    }
    if (data.status) {
        const el = document.getElementById('int-hero-status');
        if (el) el.textContent = data.status;
    }
    if (data.date) {
        const el = document.getElementById('int-meta-date');
        if (el) el.textContent = data.date;
    }
    if (data.time) {
        const el = document.getElementById('int-meta-time');
        if (el) el.textContent = data.time;
    }
    if (data.online) {
        const el = document.getElementById('int-meta-online');
        if (el) el.textContent = data.online;
    }
    if (data.room) {
        const el = document.getElementById('int-meta-room');
        if (el) el.textContent = data.room;
    }
    if (data.round) {
        const el = document.getElementById('int-val-stage');
        if (el) el.textContent = data.round;
    }
    if (data.duration) {
        const el = document.getElementById('int-val-duration');
        if (el) el.textContent = data.duration;
    }
    if (data.interviewersCount) {
        const el = document.getElementById('int-val-interviewers');
        if (el) el.textContent = data.interviewersCount;
    }
    if (data.meetLink) {
        const el = document.getElementById('int-link-val');
        if (el) el.textContent = data.meetLink;
    }

    // Reset subtabs to Overview
    const subtabBtns = document.querySelectorAll('.int-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.classList.toggle('active', btn.getAttribute('data-int-subtab') === 'overview');
    });
    const allPanes = document.querySelectorAll('#modal-interview-details .int-subtab-pane');
    allPanes.forEach(pane => {
        if (pane.id === 'int-pane-overview') {
            pane.style.display = 'block';
            pane.classList.add('active');
        } else {
            pane.style.display = 'none';
            pane.classList.remove('active');
        }
    });

    modal.classList.add('active', 'show');
}

export function closeInterviewDetailsModal() {
    const modal = document.getElementById('modal-interview-details');
    if (modal) modal.classList.remove('active', 'show');
}

function setupInterviewDetailsModalHandlers() {
    const modal = document.getElementById('modal-interview-details');
    const closeBtn = document.getElementById('btn-close-interview-details');

    if (closeBtn) {
        closeBtn.addEventListener('click', closeInterviewDetailsModal);
    }

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeInterviewDetailsModal();
        });
    }

    // Subtab switching inside interview details modal
    const subtabBtns = document.querySelectorAll('.int-subtab-btn');
    const allPanes = document.querySelectorAll('#modal-interview-details .int-subtab-pane');

    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const targetSubtab = btn.getAttribute('data-int-subtab');

            allPanes.forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });

            const targetPane = document.getElementById(`int-pane-${targetSubtab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
                targetPane.classList.add('active');
            }
        });
    });

    // Subtab interactive action buttons
    const addNoteBtn = document.getElementById('btn-add-note-int');
    const noteInput = document.getElementById('int-input-new-note');
    const notesList = document.getElementById('int-notes-list');

    if (addNoteBtn && noteInput) {
        addNoteBtn.addEventListener('click', () => {
            const val = noteInput.value.trim();
            if (!val) {
                if (typeof showToast === 'function') showToast('Please enter a note before adding.', 'error');
                return;
            }
            if (notesList) {
                const newNoteCard = document.createElement('div');
                newNoteCard.style.cssText = 'background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 12px 14px;';
                newNoteCard.innerHTML = `
                    <div style="display: flex; justify-content: space-between; font-size: 0.75rem; color: #64748B; margin-bottom: 4px;">
                        <strong style="color: #0F172A;">Bhopal Reddy (Recruiter)</strong>
                        <span>Just now</span>
                    </div>
                    <p style="font-size: 0.8125rem; color: #334155; margin: 0;">"${val.replace(/</g, '&lt;').replace(/>/g, '&gt;')}"</p>
                `;
                notesList.insertBefore(newNoteCard, notesList.firstChild);
            }
            noteInput.value = '';
            if (typeof showToast === 'function') showToast('Internal note added successfully!', 'success');
        });
    }

    ['btn-remind-pn', 'btn-remind-ar'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) {
            btn.addEventListener('click', () => {
                if (typeof showToast === 'function') showToast('Reminder email & notification sent to interviewer!', 'success');
            });
        }
    });

    const addInterviewerBtn = document.getElementById('btn-add-interviewer-int');
    if (addInterviewerBtn) {
        addInterviewerBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Opening Add Interviewer selection modal...', 'info');
        });
    }

    const submitFeedbackBtn = document.getElementById('btn-submit-feedback-int');
    if (submitFeedbackBtn) {
        submitFeedbackBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Opening interview scorecard evaluation form...', 'info');
        });
    }

    const uploadAttachBtn = document.getElementById('btn-upload-attachment-int');
    if (uploadAttachBtn) {
        uploadAttachBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Opening attachment file upload dialog...', 'info');
        });
    }

    // Copy meeting link
    const copyBtn = document.getElementById('btn-copy-meet-link');
    if (copyBtn) {
        copyBtn.addEventListener('click', () => {
            const linkText = document.getElementById('int-link-val')?.textContent || '';
            if (navigator.clipboard && linkText) {
                navigator.clipboard.writeText(linkText);
            }
            if (typeof showToast === 'function') showToast('Meeting link copied to clipboard!', 'success');
        });
    }

    // Candidate Profile & Resume buttons
    const viewProfileBtn = document.getElementById('btn-int-view-profile');
    if (viewProfileBtn) {
        viewProfileBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Opening profile for ${name}`, 'info');
        });
    }

    const viewResumeBtn = document.getElementById('btn-int-view-resume');
    if (viewResumeBtn) {
        viewResumeBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Viewing resume for ${name}`, 'info');
        });
    }

    // Join Call
    const joinCallBtn = document.getElementById('btn-int-join-call');
    if (joinCallBtn) {
        joinCallBtn.addEventListener('click', () => {
            const linkText = document.getElementById('int-link-val')?.textContent || 'https://meet.google.com/hir-rapp-tech';
            window.open(linkText, '_blank');
        });
    }

    // Reschedule & Cancel buttons
    ['btn-int-reschedule', 'btn-int-quick-reschedule'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) {
            btn.addEventListener('click', () => {
                if (typeof showToast === 'function') showToast('Reschedule interview dialog opened', 'info');
            });
        }
    });

    ['btn-int-cancel', 'btn-int-quick-cancel'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) {
            btn.addEventListener('click', () => {
                if (confirm('Are you sure you want to cancel this scheduled interview?')) {
                    closeInterviewDetailsModal();
                    if (typeof showToast === 'function') showToast('Interview cancelled successfully.', 'success');
                }
            });
        }
    });

    // Calendar invite
    const calBtn = document.getElementById('btn-int-quick-calendar');
    if (calBtn) {
        calBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Downloading calendar invite (.ics)...', 'success');
        });
    }

    // Quick action: Send Message to Candidate
    const quickMsgBtn = document.getElementById('btn-int-quick-message');
    if (quickMsgBtn) {
        quickMsgBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Rahul Kumar';
            const email = document.getElementById('int-cand-email')?.textContent || 'rahul.kumar@gmail.com';
            const role = document.getElementById('int-cand-role-id')?.textContent || 'Senior Frontend Engineer';
            closeInterviewDetailsModal();
            if (typeof openContactManagerModal === 'function') {
                openContactManagerModal({ name, email, role });
            }
        });
    }

    // Event delegation for opening Interview Details Modal from any "View Details" button
    document.addEventListener('click', (e) => {
        const btn = e.target.closest('.btn-view-interview-details') || e.target.closest('[data-action="view-interview-details"]');
        if (btn) {
            e.preventDefault();
            const data = {
                candidateName: btn.getAttribute('data-name') || 'Rahul Kumar',
                avatar: btn.getAttribute('data-avatar') || 'RK',
                stage: btn.getAttribute('data-stage') || 'Shortlisted',
                roleId: btn.getAttribute('data-role-id') || 'Senior Frontend Engineer • #HIRR-002',
                email: btn.getAttribute('data-email') || 'rahul.kumar@gmail.com',
                phone: btn.getAttribute('data-phone') || '+91 98765 43210',
                title: btn.getAttribute('data-title') || 'System Architecture & Code Review',
                type: btn.getAttribute('data-type') || 'Technical Interview',
                date: btn.getAttribute('data-date') || 'Mon, Sep 15, 2025',
                time: btn.getAttribute('data-time') || '02:00 PM – 03:00 PM (IST)'
            };
            openInterviewDetailsModal(data);
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn && genericBtn.textContent.trim() === 'View Details') {
            const card = genericBtn.closest('.vj-interview-card') || genericBtn.closest('.co-card') || genericBtn.closest('tr');
            if (card) {
                const name = card.querySelector('.vj-cand-name, .co-user-name, .app-cand-name')?.textContent || 'Rahul Kumar';
                const avatar = card.querySelector('.vj-avatar, .co-avatar-sm, .app-avatar')?.textContent || 'RK';
                openInterviewDetailsModal({
                    candidateName: name.trim(),
                    avatar: avatar.trim()
                });
            }
        }
    });
}

/* ==========================================================================
   SCHEDULE INTERVIEW MODAL (#modal-schedule-interview) HANDLERS
   ========================================================================== */

export function openScheduleInterviewModal(data = {}) {
    const modal = document.getElementById('modal-schedule-interview');
    if (!modal) return;

    if (data.avatar) {
        const el = document.getElementById('sch-cand-avatar');
        if (el) el.textContent = data.avatar;
    }
    if (data.candidateName) {
        const el = document.getElementById('sch-cand-name');
        if (el) el.textContent = data.candidateName;
    }
    if (data.role) {
        const el = document.getElementById('sch-cand-role-id');
        if (el) el.innerHTML = `${data.role}<br><span style="color:#94A3B8;">${data.reqId || '#HIRR-014'}</span>`;
    }
    if (data.email) {
        const el = document.getElementById('sch-cand-email');
        if (el) el.textContent = data.email;
    }
    if (data.phone) {
        const el = document.getElementById('sch-cand-phone');
        if (el) el.textContent = data.phone;
    }
    if (data.title) {
        const el = document.getElementById('input-sch-title');
        if (el) {
            el.value = data.title;
            const countEl = document.getElementById('sch-title-count');
            if (countEl) countEl.textContent = `${data.title.length}/100`;
        }
    }

    modal.classList.add('active', 'show');
}

export function closeScheduleInterviewModal() {
    const modal = document.getElementById('modal-schedule-interview');
    if (modal) modal.classList.remove('active', 'show');
}

function setupScheduleInterviewModalHandlers() {
    const modal = document.getElementById('modal-schedule-interview');
    const closeBtn = document.getElementById('btn-close-schedule-modal');
    const cancelBtn = document.getElementById('btn-cancel-schedule-modal');

    if (closeBtn) closeBtn.addEventListener('click', closeScheduleInterviewModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeScheduleInterviewModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeScheduleInterviewModal();
        });
    }

    // Clear Link button
    const clearLinkBtn = document.getElementById('btn-sch-clear-link');
    const linkInput = document.getElementById('input-sch-link');
    if (clearLinkBtn && linkInput) {
        clearLinkBtn.addEventListener('click', () => {
            linkInput.value = '';
            linkInput.focus();
        });
    }

    // Generate Link button
    const genLinkBtn = document.getElementById('btn-sch-generate-link');
    if (genLinkBtn && linkInput) {
        genLinkBtn.addEventListener('click', () => {
            const randCode = Math.random().toString(36).substring(2, 6) + '-' + Math.random().toString(36).substring(2, 6);
            linkInput.value = `https://meet.google.com/hir-${randCode}`;
            if (typeof showToast === 'function') showToast('Generated new Google Meet link!', 'success');
        });
    }

    // Title counter
    const titleInput = document.getElementById('input-sch-title');
    const titleCount = document.getElementById('sch-title-count');
    if (titleInput && titleCount) {
        titleInput.addEventListener('input', () => {
            titleCount.textContent = `${titleInput.value.length}/100`;
        });
    }

    // Notes counter
    const notesTextarea = document.getElementById('textarea-sch-notes');
    const notesCount = document.getElementById('sch-notes-count');
    if (notesTextarea && notesCount) {
        notesTextarea.addEventListener('input', () => {
            notesCount.textContent = `${notesTextarea.value.length}/500`;
        });
    }

    // Candidate Profile & Resume view buttons inside schedule modal
    const viewProfileBtn = document.getElementById('btn-sch-view-profile');
    if (viewProfileBtn) {
        viewProfileBtn.addEventListener('click', () => {
            const name = document.getElementById('sch-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Opening profile for ${name}`, 'info');
        });
    }

    const viewResumeBtn = document.getElementById('btn-sch-view-resume');
    if (viewResumeBtn) {
        viewResumeBtn.addEventListener('click', () => {
            const name = document.getElementById('sch-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Viewing resume for ${name}`, 'info');
        });
    }

    // Add Interviewer link button
    const addInterviewerBtn = document.getElementById('btn-sch-add-interviewer');
    const interviewersList = document.getElementById('sch-interviewers-list');
    if (addInterviewerBtn && interviewersList) {
        addInterviewerBtn.addEventListener('click', () => {
            const newItem = document.createElement('div');
            newItem.className = 'sch-interviewer-item';
            newItem.innerHTML = `
                <div class="app-avatar emerald sm">AR</div>
                <div class="info">
                    <div class="name">Anish Roy</div>
                    <div class="sub">Staff Frontend Engineer</div>
                </div>
                <select class="sch-select-sm">
                    <option value="Interviewer" selected>Interviewer</option>
                    <option value="Lead Interviewer">Lead Interviewer</option>
                    <option value="Shadow">Shadow</option>
                </select>
                <button type="button" class="sch-btn-delete"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
            `;
            interviewersList.appendChild(newItem);
            if (typeof showToast === 'function') showToast('Added Anish Roy as interviewer.', 'info');
        });
    }

    // Event delegation for deleting interviewer items
    if (interviewersList) {
        interviewersList.addEventListener('click', (e) => {
            const delBtn = e.target.closest('.sch-btn-delete');
            if (delBtn) {
                const item = delBtn.closest('.sch-interviewer-item');
                if (item) item.remove();
            }
        });
    }

    // Submit Schedule Interview Form
    const submitBtn = document.getElementById('btn-submit-schedule-modal');
    if (submitBtn) {
        submitBtn.addEventListener('click', () => {
            const candName = document.getElementById('sch-cand-name')?.textContent || 'Rahul Kumar';
            const titleVal = document.getElementById('input-sch-title')?.value || 'Technical Round';
            const dateVal = document.getElementById('input-sch-date')?.value || '2025-09-12';
            const timeVal = document.getElementById('select-sch-time')?.value || '10:30 AM';

            if (typeof showToast === 'function') {
                showToast(`Interview "${titleVal}" scheduled for ${candName} on ${dateVal} at ${timeVal}!`, 'success');
            }
            closeScheduleInterviewModal();
        });
    }

    // Global Event Delegation: Click on "+ Schedule Interview" or "Reschedule" buttons anywhere
    document.addEventListener('click', (e) => {
        const scheduleBtn = e.target.closest('.btn-schedule-interview') || e.target.closest('#btn-schedule-interview-top') || e.target.closest('.btn-app-quick-interview');
        if (scheduleBtn) {
            e.preventDefault();
            openScheduleInterviewModal();
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn) {
            const txt = genericBtn.textContent.trim();
            if (txt === '+ Schedule Interview' || txt === 'Schedule Interview' || txt === 'Reschedule' || txt === 'Reschedule Interview') {
                e.preventDefault();
                const card = genericBtn.closest('.vj-interview-card') || genericBtn.closest('.co-card') || genericBtn.closest('tr');
                const candName = card ? (card.querySelector('.vj-cand-name, .co-user-name, .app-cand-name')?.textContent || 'Rahul Kumar') : 'Rahul Kumar';
                const avatar = card ? (card.querySelector('.vj-avatar, .co-avatar-sm, .app-avatar')?.textContent || 'RK') : 'RK';

                openScheduleInterviewModal({
                    candidateName: candName.trim(),
                    avatar: avatar.trim()
                });
            }
        }
    });
}

/* ==========================================================================
   CANDIDATE PROFILE MODAL (#modal-candidate-profile) HANDLERS
   ========================================================================== */

export function openCandidateProfileModal(data = {}) {
    const modal = document.getElementById('modal-candidate-profile');
    if (!modal) return;

    if (data.avatar) {
        const el = document.getElementById('cp-cand-avatar');
        if (el) el.textContent = data.avatar;
    }
    if (data.candidateName) {
        const el = document.getElementById('cp-cand-name');
        if (el) el.textContent = data.candidateName;
        const infoName = document.getElementById('cp-info-name');
        if (infoName) infoName.textContent = data.candidateName;
    }
    if (data.role) {
        const el = document.getElementById('cp-cand-role');
        if (el) el.textContent = data.role;
        const appJobTitle = document.getElementById('cp-app-job-title');
        if (appJobTitle) appJobTitle.textContent = data.role;
    }
    if (data.stage) {
        const el = document.getElementById('cp-cand-stage');
        if (el) el.innerHTML = `<span class="app-status-dot amber"></span> ${data.stage}`;
        const appStage = document.getElementById('cp-app-status-pill');
        if (appStage) appStage.innerHTML = `<span class="app-status-dot amber"></span> ${data.stage}`;
    }
    if (data.email) {
        const el = document.getElementById('cp-meta-email');
        if (el) el.textContent = data.email;
        const infoEmail = document.getElementById('cp-info-email');
        if (infoEmail) infoEmail.textContent = data.email;
    }
    if (data.phone) {
        const el = document.getElementById('cp-meta-phone');
        if (el) el.textContent = data.phone;
        const infoPhone = document.getElementById('cp-info-phone');
        if (infoPhone) infoPhone.textContent = data.phone;
    }
    if (data.location) {
        const el = document.getElementById('cp-meta-loc');
        if (el) el.textContent = data.location;
        const infoLoc = document.getElementById('cp-info-location');
        if (infoLoc) infoLoc.textContent = data.location;
    }
    if (data.exp) {
        const el = document.getElementById('cp-meta-exp');
        if (el) el.textContent = data.exp;
    }

    // Reset subtabs to Overview
    const tabItems = modal.querySelectorAll('.cp-tab-item');
    const tabPanes = modal.querySelectorAll('.cp-tab-pane');
    tabItems.forEach(t => t.classList.remove('active'));
    tabPanes.forEach(p => p.classList.remove('active'));

    const overviewTab = modal.querySelector('.cp-tab-item[data-tab="overview"]');
    const overviewPane = document.getElementById('cp-pane-overview');
    if (overviewTab) overviewTab.classList.add('active');
    if (overviewPane) overviewPane.classList.add('active');

    modal.classList.add('active', 'show');
}

export function closeCandidateProfileModal() {
    const modal = document.getElementById('modal-candidate-profile');
    if (modal) modal.classList.remove('active', 'show');
}

export function setupCandidateProfileModalHandlers() {
    const modal = document.getElementById('modal-candidate-profile');
    const closeBtn = document.getElementById('btn-close-candidate-profile');
    const footerCloseBtn = document.getElementById('btn-close-candidate-profile-footer');

    if (closeBtn) closeBtn.addEventListener('click', closeCandidateProfileModal);
    if (footerCloseBtn) footerCloseBtn.addEventListener('click', closeCandidateProfileModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeCandidateProfileModal();
        });

        // Subtabs switching
        const tabsBar = modal.querySelector('.cp-tabs-bar');
        if (tabsBar) {
            tabsBar.addEventListener('click', (e) => {
                const tabItem = e.target.closest('.cp-tab-item');
                if (!tabItem) return;
                const tabKey = tabItem.getAttribute('data-tab');

                modal.querySelectorAll('.cp-tab-item').forEach(t => t.classList.remove('active'));
                modal.querySelectorAll('.cp-tab-pane').forEach(p => p.classList.remove('active'));

                tabItem.classList.add('active');
                const targetPane = document.getElementById(`cp-pane-${tabKey}`);
                if (targetPane) targetPane.classList.add('active');
            });
        }
    }

    // Schedule Interview button connection
    const schBtn = document.getElementById('btn-cp-schedule-interview');
    if (schBtn) {
        schBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Rahul Kumar';
            const avatar = document.getElementById('cp-cand-avatar')?.textContent || 'RK';
            const role = document.getElementById('cp-cand-role')?.textContent || 'Senior Frontend Engineer';
            const email = document.getElementById('cp-meta-email')?.textContent || 'rahul.kumar@gmail.com';
            const phone = document.getElementById('cp-meta-phone')?.textContent || '+91 98765 43210';
            
            closeCandidateProfileModal();
            openScheduleInterviewModal({
                candidateName: name,
                avatar: avatar,
                role: role,
                email: email,
                phone: phone,
                title: `Interview with ${name}`
            });
        });
    }

    // Send Message button connection
    const msgBtn = document.getElementById('btn-cp-send-message');
    if (msgBtn) {
        msgBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Rahul Kumar';
            const email = document.getElementById('cp-meta-email')?.textContent || 'rahul.kumar@gmail.com';
            const role = document.getElementById('cp-cand-role')?.textContent || 'Senior Frontend Engineer';

            if (typeof openContactManagerModal === 'function') {
                closeCandidateProfileModal();
                openContactManagerModal({ name, email, role });
            } else {
                if (typeof showToast === 'function') {
                    showToast(`Opening message dialog with ${name} (${email})...`, 'info');
                }
            }
        });
    }

    // Three-dots More button dropdown toggle & actions
    const moreBtn = document.getElementById('btn-cp-more');
    const dropdown = document.getElementById('cp-more-dropdown');

    if (moreBtn && dropdown) {
        moreBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = dropdown.classList.contains('show');
            dropdown.classList.toggle('show', !isOpen);
            moreBtn.setAttribute('aria-expanded', !isOpen);
        });

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            if (!e.target.closest('.cp-more-wrapper')) {
                dropdown.classList.remove('show');
                moreBtn.setAttribute('aria-expanded', 'false');
            }
        });

        // Dropdown Item 1: Download Resume
        const dlResume = document.getElementById('cp-act-download-resume');
        if (dlResume) {
            dlResume.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (typeof showToast === 'function') showToast(`Downloading resume for ${name}...`, 'success');
            });
        }

        // Dropdown Item 2: Share Profile
        const shareProf = document.getElementById('cp-act-share-profile');
        if (shareProf) {
            shareProf.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (navigator.clipboard) {
                    navigator.clipboard.writeText(window.location.href);
                }
                if (typeof showToast === 'function') showToast(`Shared link for ${name}'s profile copied to clipboard!`, 'success');
            });
        }

        // Dropdown Item 3: Print / Export PDF
        const printProf = document.getElementById('cp-act-print-profile');
        if (printProf) {
            printProf.addEventListener('click', () => {
                dropdown.classList.remove('show');
                if (typeof showToast === 'function') showToast('Preparing printable Candidate Profile PDF...', 'info');
                setTimeout(() => window.print(), 300);
            });
        }

        // Dropdown Item 4: Move Candidate Stage
        const changeStage = document.getElementById('cp-act-change-stage');
        if (changeStage) {
            changeStage.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                const stages = ['Shortlisted', 'Interviewed', 'Hired'];
                const curStage = document.getElementById('cp-cand-stage')?.textContent?.trim() || 'Under Review';
                const nextIdx = (stages.indexOf(curStage) + 1) % stages.length;
                const newStage = stages[nextIdx];

                openStageConfirmationPopup({
                    action: 'move',
                    candidateName: name,
                    targetStage: newStage,
                    onConfirm: () => {
                        const stageEl = document.getElementById('cp-cand-stage');
                        const appStageEl = document.getElementById('cp-app-status-pill');
                        let dotColor = newStage === 'Shortlisted' || newStage === 'Hired' ? 'green' : 'blue';
                        let pillClass = newStage === 'Shortlisted' || newStage === 'Hired' ? 'shortlisted' : 'interviewed';
                        if (stageEl) {
                            stageEl.className = `app-status-pill ${pillClass}`;
                            stageEl.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${newStage}`;
                        }
                        if (appStageEl) {
                            appStageEl.className = `app-status-pill ${pillClass}`;
                            appStageEl.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${newStage}`;
                        }
                        if (typeof showToast === 'function') showToast(`Moved ${name} to stage: ${newStage}`, 'success');
                    }
                });
            });
        }

        // Dropdown Item 5: Flag Candidate
        const flagCand = document.getElementById('cp-act-flag');
        if (flagCand) {
            flagCand.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (typeof showToast === 'function') showToast(`Candidate ${name} flagged for team review.`, 'info');
            });
        }

        // Dropdown Item 6: Archive Candidate
        const archiveCand = document.getElementById('cp-act-archive');
        if (archiveCand) {
            archiveCand.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                openStageConfirmationPopup({
                    action: 'archive',
                    candidateName: name,
                    targetStage: 'Archived',
                    onConfirm: () => {
                        if (typeof showToast === 'function') showToast(`Candidate ${name} archived.`, 'error');
                        closeCandidateProfileModal();
                    }
                });
            });
        }
    }

    // Modal Confirmation Popover Popup Logic
    let currentStageConfirmCallback = null;
    let currentStageCancelCallback = null;

    function openStageConfirmationPopup({ action, candidateName, targetStage, onConfirm, onCancel }) {
        const modal = document.getElementById('modal-app-stage-confirm');
        const titleEl = document.getElementById('cp-confirm-title');
        const msgEl = document.getElementById('cp-confirm-message');
        const badgeEl = document.getElementById('cp-confirm-stage-badge');
        const iconWrapper = document.getElementById('cp-confirm-icon-wrapper');
        const iconSvg = document.getElementById('cp-confirm-icon-svg');
        const proceedBtn = document.getElementById('btn-proceed-stage-confirm');

        if (!modal) return;

        currentStageConfirmCallback = onConfirm;
        currentStageCancelCallback = onCancel;

        const isReject = action === 'reject' || targetStage === 'Rejected';

        if (titleEl) {
            titleEl.textContent = isReject ? 'Confirm Rejection' : `Move to ${targetStage}`;
        }

        if (msgEl) {
            msgEl.innerHTML = isReject
                ? `Are you sure you want to reject the application for <strong>${candidateName}</strong>? This will update the candidate status to Rejected.`
                : `Are you sure you want to move candidate <strong>${candidateName}</strong> to the <strong>${targetStage}</strong> stage?`;
        }

        if (badgeEl) {
            if (isReject) {
                badgeEl.className = 'app-status-pill rejected';
                badgeEl.innerHTML = '<span class="app-status-dot red"></span> Rejected';
            } else if (targetStage === 'Shortlisted' || targetStage === 'Hired') {
                badgeEl.className = 'app-status-pill shortlisted';
                badgeEl.innerHTML = `<span class="app-status-dot green"></span> ${targetStage}`;
            } else if (targetStage === 'Interviewed' || targetStage === 'Interviewing') {
                badgeEl.className = 'app-status-pill interviewed';
                badgeEl.innerHTML = `<span class="app-status-dot blue"></span> ${targetStage}`;
            } else {
                badgeEl.className = 'app-status-pill review';
                badgeEl.innerHTML = `<span class="app-status-dot amber"></span> ${targetStage}`;
            }
        }

        if (iconWrapper && iconSvg) {
            if (isReject) {
                iconWrapper.style.background = '#FEF2F2';
                iconWrapper.style.color = '#DC2626';
                iconSvg.innerHTML = '<polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>';
            } else {
                iconWrapper.style.background = '#EFF6FF';
                iconWrapper.style.color = '#2563EB';
                iconSvg.innerHTML = '<polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/>';
            }
        }

        if (proceedBtn) {
            proceedBtn.textContent = isReject ? 'Yes, Reject Application' : `Yes, Move to ${targetStage}`;
            proceedBtn.style.background = isReject ? '#DC2626' : '#2563EB';
        }

        modal.classList.add('show');
        modal.style.display = 'flex';
    }

    function closeStageConfirmationPopup() {
        const modal = document.getElementById('modal-app-stage-confirm');
        if (modal) {
            modal.classList.remove('show');
            modal.style.display = 'none';
        }
    }

    // Bind confirmation popup buttons
    const btnCloseConfirm = document.getElementById('btn-close-stage-confirm');
    const btnCancelConfirm = document.getElementById('btn-cancel-stage-confirm');
    const btnProceedConfirm = document.getElementById('btn-proceed-stage-confirm');
    const modalConfirmBackdrop = document.getElementById('modal-app-stage-confirm');

    if (btnCloseConfirm) {
        btnCloseConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
        });
    }

    if (btnCancelConfirm) {
        btnCancelConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
        });
    }

    if (modalConfirmBackdrop) {
        modalConfirmBackdrop.addEventListener('click', (e) => {
            if (e.target === modalConfirmBackdrop) {
                closeStageConfirmationPopup();
                if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
            }
        });
    }

    if (btnProceedConfirm) {
        btnProceedConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageConfirmCallback === 'function') {
                currentStageConfirmCallback();
            }
        });
    }

    // Candidate Profile Footer Reject Button
    const rejectBtn = document.getElementById('btn-cp-reject');
    if (rejectBtn) {
        rejectBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
            openStageConfirmationPopup({
                action: 'reject',
                candidateName: name,
                targetStage: 'Rejected',
                onConfirm: () => {
                    const stagePill = document.getElementById('cp-cand-stage');
                    const appStatusPill = document.getElementById('cp-app-status-pill');
                    if (stagePill) {
                        stagePill.className = 'app-status-pill rejected';
                        stagePill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                    }
                    if (appStatusPill) {
                        appStatusPill.className = 'app-status-pill rejected';
                        appStatusPill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                    }
                    if (typeof showToast === 'function') showToast(`Candidate ${name} marked as Rejected.`, 'error');
                }
            });
        });
    }

    // Candidate Profile Footer Stage Select Dropdown
    const moveStageSelect = document.getElementById('select-cp-stage-move');
    if (moveStageSelect) {
        moveStageSelect.addEventListener('change', (e) => {
            const targetStage = e.target.value;
            if (!targetStage) return;

            const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';

            openStageConfirmationPopup({
                action: targetStage === 'Rejected' ? 'reject' : 'move',
                candidateName: name,
                targetStage: targetStage,
                onConfirm: () => {
                    const stagePill = document.getElementById('cp-cand-stage');
                    const appStatusPill = document.getElementById('cp-app-status-pill');

                    let dotColor = 'amber';
                    let pillClass = 'review';
                    if (targetStage === 'Shortlisted' || targetStage === 'Hired') {
                        dotColor = 'green';
                        pillClass = 'shortlisted';
                    } else if (targetStage === 'Interviewed') {
                        dotColor = 'blue';
                        pillClass = 'interviewed';
                    } else if (targetStage === 'Rejected') {
                        dotColor = 'red';
                        pillClass = 'rejected';
                    }

                    if (stagePill) {
                        stagePill.className = `app-status-pill ${pillClass}`;
                        stagePill.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${targetStage}`;
                    }
                    if (appStatusPill) {
                        appStatusPill.className = `app-status-pill ${pillClass}`;
                        appStatusPill.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${targetStage}`;
                    }

                    if (typeof showToast === 'function') {
                        showToast(`Candidate ${name} successfully moved to ${targetStage}.`, targetStage === 'Rejected' ? 'error' : 'success');
                    }
                    moveStageSelect.value = '';
                },
                onCancel: () => {
                    moveStageSelect.value = '';
                }
            });
        });
    }

    const nextBtn = document.getElementById('btn-cp-next-cand');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            openCandidateProfileModal({
                candidateName: 'Pooja Sundaram',
                avatar: 'PS',
                role: 'Web Developer',
                stage: 'Hired',
                email: 'pooja.s@gmail.com',
                phone: '+91 91234 56789',
                location: 'Chennai, Tamil Nadu',
                exp: '2.8 years experience'
            });
            if (typeof showToast === 'function') showToast('Loaded next candidate profile (Pooja Sundaram).', 'info');
        });
    }

    // Add Note in Notes pane
    const addNoteBtn = document.getElementById('btn-cp-add-note');
    const noteInput = document.getElementById('input-cp-new-note');
    const noteThread = document.getElementById('cp-notes-thread');
    if (addNoteBtn && noteInput && noteThread) {
        addNoteBtn.addEventListener('click', () => {
            const text = noteInput.value.trim();
            if (!text) return;
            const newCard = document.createElement('div');
            newCard.style.cssText = 'background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:10px 12px;';
            newCard.innerHTML = `
                <div style="display: flex; justify-content: space-between; font-size: 0.75rem; color: #64748B; margin-bottom: 4px;">
                    <span style="font-weight: 700; color: #0F172A;">Bhopal Reddy (You)</span>
                    <span>Just now</span>
                </div>
                <div style="font-size: 0.8125rem; color: #334155;">${text}</div>
            `;
            noteThread.prepend(newCard);
            noteInput.value = '';
            if (typeof showToast === 'function') showToast('Note added to candidate profile.', 'success');
        });
    }

    // Global Event Delegation: Click on ANY "View Profile" button anywhere opens #modal-candidate-profile
    document.addEventListener('click', (e) => {
        const viewProfBtn = e.target.closest('.btn-view-profile') || e.target.closest('[data-action="view-profile"]');
        if (viewProfBtn) {
            e.preventDefault();
            const data = {
                candidateName: viewProfBtn.getAttribute('data-name') || 'Rahul Kumar',
                avatar: viewProfBtn.getAttribute('data-avatar') || 'RK',
                stage: viewProfBtn.getAttribute('data-stage') || 'Shortlisted',
                role: viewProfBtn.getAttribute('data-role') || 'Senior Frontend Engineer',
                email: viewProfBtn.getAttribute('data-email') || 'rahul.kumar@gmail.com',
                phone: viewProfBtn.getAttribute('data-phone') || '+91 98765 43210',
                location: viewProfBtn.getAttribute('data-location') || 'Bangalore, Karnataka',
                exp: viewProfBtn.getAttribute('data-exp') || '5+ years experience'
            };
            openCandidateProfileModal(data);
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn) {
            const txt = genericBtn.textContent.trim();
            if (txt === 'View Profile' || txt === 'View Profile Details') {
                e.preventDefault();
                const card = genericBtn.closest('.vj-candidate-item') || genericBtn.closest('.sch-cand-box') || genericBtn.closest('tr') || genericBtn.closest('.co-card');
                let name = 'Rahul Kumar';
                let avatar = 'RK';
                let role = 'Senior Frontend Engineer';
                let email = 'rahul.kumar@gmail.com';
                let phone = '+91 98765 43210';
                if (card) {
                    name = card.querySelector('.sch-cand-name, .vj-cand-name, .co-user-name, .app-cand-name, h3, h4')?.textContent || 'Rahul Kumar';
                    avatar = card.querySelector('.sch-cand-avatar, .vj-avatar, .co-avatar-sm, .app-avatar')?.textContent || 'RK';
                    role = card.querySelector('.sch-cand-role-id, .vj-cand-role, .sub')?.textContent || 'Senior Frontend Engineer';
                }
                openCandidateProfileModal({
                    candidateName: name.trim(),
                    avatar: avatar.trim(),
                    role: role.trim(),
                    email,
                    phone
                });
            }
        }
    });
}

/* ==========================================================================
   COMPANY ADMIN INTERVIEWS SECTION (#view-interviews) HANDLERS
   Matching media_1789272769481.png
   ========================================================================== */

let interviewsDataList = [
    {
        id: 1,
        candidateName: 'Priya Nair',
        email: 'priya.nair@email.com',
        initials: 'PN',
        avatarBg: '#8B5CF6',
        jobTitle: 'Frontend Developer',
        jobCode: '#HIRR-001',
        type: 'Video Interview',
        typeCategory: 'video',
        date: 'Today, 11:00 AM',
        duration: '60 mins',
        interviewers: [
            { initials: 'KB', bg: '#2563EB', name: 'Koram Bhupal Reddy' },
            { initials: 'AR', bg: '#7C3AED', name: 'Ananya Rao' }
        ],
        extraCount: 1,
        status: 'Scheduled',
        statusKey: 'scheduled'
    },
    {
        id: 2,
        candidateName: 'Ananya Rao',
        email: 'ananya.rao@email.com',
        initials: 'AR',
        avatarBg: '#10B981',
        jobTitle: 'Product Designer',
        jobCode: '#HIRR-003',
        type: 'Technical Round',
        typeCategory: 'technical',
        date: 'Today, 2:30 PM',
        duration: '60 mins',
        interviewers: [
            { initials: 'PS', bg: '#7C3AED', name: 'Sneha Mishra' },
            { initials: 'KB', bg: '#2563EB', name: 'Koram Bhupal Reddy' }
        ],
        extraCount: 0,
        status: 'Scheduled',
        statusKey: 'scheduled'
    },
    {
        id: 3,
        candidateName: 'Rahul Kumar',
        email: 'rahul.k@email.com',
        initials: 'RK',
        avatarBg: '#EC4899',
        jobTitle: 'Backend Developer',
        jobCode: '#HIRR-002',
        type: 'HR Round',
        typeCategory: 'hr',
        date: 'Tomorrow, 10:00 AM',
        duration: '45 mins',
        interviewers: [
            { initials: 'PN', bg: '#0EA5E9', name: 'Priya Nair' }
        ],
        extraCount: 0,
        status: 'Upcoming',
        statusKey: 'upcoming'
    },
    {
        id: 4,
        candidateName: 'Vikram Sharma',
        email: 'vikram.s@email.com',
        initials: 'VS',
        avatarBg: '#F97316',
        jobTitle: 'DevOps Engineer',
        jobCode: '#HIRR-004',
        type: 'Technical Round',
        typeCategory: 'technical',
        date: 'Sep 15, 2026, 2:00 PM',
        duration: '60 mins',
        interviewers: [
            { initials: 'KB', bg: '#2563EB', name: 'Koram Bhupal Reddy' },
            { initials: 'AR', bg: '#7C3AED', name: 'Ananya Rao' }
        ],
        extraCount: 1,
        status: 'Upcoming',
        statusKey: 'upcoming'
    },
    {
        id: 5,
        candidateName: 'Sneha Mishra',
        email: 'sneha.m@email.com',
        initials: 'SM',
        avatarBg: '#059669',
        jobTitle: 'Frontend Developer',
        jobCode: '#HIRR-005',
        type: 'Panel Interview',
        typeCategory: 'panel',
        date: 'Sep 12, 2026, 4:00 PM',
        duration: '60 mins',
        interviewers: [
            { initials: 'PS', bg: '#7C3AED', name: 'Sneha Mishra' },
            { initials: 'AR', bg: '#2563EB', name: 'Ananya Rao' }
        ],
        extraCount: 2,
        status: 'Completed',
        statusKey: 'completed'
    },
    {
        id: 6,
        candidateName: 'Karthik Deshmukh',
        email: 'karthik.d@email.com',
        initials: 'KD',
        avatarBg: '#F59E0B',
        jobTitle: 'Product Manager',
        jobCode: '#HIRR-006',
        type: 'Culture Fit',
        typeCategory: 'culture',
        date: 'Sep 10, 2026, 11:00 AM',
        duration: '45 mins',
        interviewers: [
            { initials: 'PN', bg: '#0EA5E9', name: 'Priya Nair' }
        ],
        extraCount: 0,
        status: 'Cancelled',
        statusKey: 'cancelled'
    }
];

let currentInterviewStatusFilter = 'all';

function setupInterviewsSectionHandlers() {
    const scheduleBtn = document.getElementById('btn-int-schedule-new');
    if (scheduleBtn) {
        scheduleBtn.addEventListener('click', () => {
            if (typeof openScheduleInterviewModal === 'function') {
                openScheduleInterviewModal();
            }
        });
    }

    const statusTabs = document.querySelectorAll('.int-tab-item');
    statusTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            statusTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentInterviewStatusFilter = tab.getAttribute('data-status-filter') || 'all';
            filterAndRenderInterviewsTable();
        });
    });

    const searchInput = document.getElementById('int-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            filterAndRenderInterviewsTable();
        });
    }

    const jobFilter = document.getElementById('int-filter-job');
    const interviewerFilter = document.getElementById('int-filter-interviewer');
    const typeFilter = document.getElementById('int-filter-type');

    if (jobFilter) jobFilter.addEventListener('change', filterAndRenderInterviewsTable);
    if (interviewerFilter) interviewerFilter.addEventListener('change', filterAndRenderInterviewsTable);
    if (typeFilter) typeFilter.addEventListener('change', filterAndRenderInterviewsTable);

    filterAndRenderInterviewsTable();
    setupSubmitFeedbackModalHandlers();
}

function loadInterviewsSectionData() {
    filterAndRenderInterviewsTable();
}

function getInterviewTypeIconHtml(type) {
    if (type === 'Video Interview') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
        </div>`;
    } else if (type === 'Technical Round') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>
        </div>`;
    } else if (type === 'HR Round' || type === 'Panel Interview') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#FEF3C7; display:flex; align-items:center; justify-content:center; color:#D97706; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
        </div>`;
    } else if (type === 'Culture Fit') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#DCFCE7; display:flex; align-items:center; justify-content:center; color:#059669; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
        </div>`;
    }
    return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/></svg>
    </div>`;
}

function getStatusBadgeHtml(status) {
    if (status === 'Scheduled') {
        return `<span class="int-status-badge scheduled">Scheduled</span>`;
    } else if (status === 'Upcoming') {
        return `<span class="int-status-badge upcoming">Upcoming</span>`;
    } else if (status === 'Completed') {
        return `<span class="int-status-badge completed">Completed</span>`;
    } else if (status === 'Cancelled') {
        return `<span class="int-status-badge cancelled">Cancelled</span>`;
    }
    return `<span class="int-status-badge scheduled">${status}</span>`;
}

function filterAndRenderInterviewsTable() {
    const tbody = document.getElementById('int-table-body');
    if (!tbody) return;

    const query = (document.getElementById('int-search-input')?.value || '').toLowerCase().trim();
    const jobFilterVal = document.getElementById('int-filter-job')?.value || 'all';
    const interviewerFilterVal = document.getElementById('int-filter-interviewer')?.value || 'all';
    const typeFilterVal = document.getElementById('int-filter-type')?.value || 'all';

    let filtered = interviewsDataList.filter(item => {
        if (currentInterviewStatusFilter === 'upcoming') {
            if (item.status !== 'Scheduled' && item.status !== 'Upcoming') return false;
        } else if (currentInterviewStatusFilter === 'completed') {
            if (item.status !== 'Completed') return false;
        } else if (currentInterviewStatusFilter === 'cancelled') {
            if (item.status !== 'Cancelled') return false;
        }

        if (jobFilterVal !== 'all' && item.jobTitle !== jobFilterVal) return false;

        if (interviewerFilterVal !== 'all') {
            const hasInterviewer = item.interviewers.some(i => i.initials === interviewerFilterVal);
            if (!hasInterviewer) return false;
        }

        if (typeFilterVal !== 'all' && item.type !== typeFilterVal) return false;

        if (query) {
            const matchName = item.candidateName.toLowerCase().includes(query);
            const matchEmail = item.email.toLowerCase().includes(query);
            const matchJob = item.jobTitle.toLowerCase().includes(query);
            const matchType = item.type.toLowerCase().includes(query);
            const matchInterviewer = item.interviewers.some(i => i.name.toLowerCase().includes(query) || i.initials.toLowerCase().includes(query));
            if (!matchName && !matchEmail && !matchJob && !matchType && !matchInterviewer) return false;
        }

        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="padding: 40px; text-align: center; color: #64748B;">
                    <div style="font-weight: 600; font-size: 0.9375rem; color: #334155; margin-bottom: 4px;">No interviews found</div>
                    <div style="font-size: 0.8125rem;">Try adjusting your filters or search terms.</div>
                </td>
            </tr>
        `;
        const paginationInfo = document.getElementById('int-pagination-info');
        if (paginationInfo) paginationInfo.textContent = `Showing 0 to 0 of ${interviewsDataList.length} interviews`;
        return;
    }

    tbody.innerHTML = filtered.map(item => {
        const typeIcon = getInterviewTypeIconHtml(item.type);
        const statusBadge = getStatusBadgeHtml(item.status);

        const interviewersStack = `
            <div class="int-avatar-stack">
                ${item.interviewers.map(i => `<div class="int-avatar-circle" style="background:${i.bg};" title="${i.name}">${i.initials}</div>`).join('')}
                ${item.extraCount > 0 ? `<div class="int-avatar-circle plus-badge">+${item.extraCount}</div>` : ''}
            </div>
        `;

        let actionButtons = `
            <div style="display: flex; align-items: center; justify-content: flex-end; gap: 6px; white-space: nowrap;">
                <button type="button" class="int-btn-view" data-int-id="${item.id}">
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                    <span>View</span>
                </button>
                <button type="button" class="int-btn-more" data-int-id="${item.id}" title="More Actions">⋮</button>
            </div>
        `;

        return `
            <tr style="border-bottom: 1px solid #E2E8F0; transition: background 0.15s;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                <td style="padding: 12px 14px;">
                    <div style="display: flex; align-items: center; gap: 10px;">
                        <div style="width: 32px; height: 32px; border-radius: 50%; background: ${item.avatarBg}; color: #FFFFFF; font-weight: 700; font-size: 0.75rem; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                            ${item.initials}
                        </div>
                        <div style="min-width: 0;">
                            <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${item.candidateName}</div>
                            <div style="font-size: 0.72rem; color: #64748B; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${item.email}</div>
                        </div>
                    </div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="font-weight: 600; color: #0F172A; font-size: 0.8125rem; white-space: nowrap;">${item.jobTitle}</div>
                    <div style="font-size: 0.72rem; color: #94A3B8;">${item.jobCode}</div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        ${typeIcon}
                        <span style="font-weight: 500; color: #334155; font-size: 0.8125rem; white-space: nowrap;">${item.type}</span>
                    </div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="font-weight: 600; color: #0F172A; font-size: 0.8125rem; white-space: nowrap;">${item.date}</div>
                    <div style="font-size: 0.72rem; color: #64748B;">${item.duration}</div>
                </td>
                <td style="padding: 12px 10px;">
                    ${interviewersStack}
                </td>
                <td style="padding: 12px 10px;">
                    ${statusBadge}
                </td>
                <td style="padding: 12px 14px; text-align: right;">
                    ${actionButtons}
                </td>
            </tr>
        `;
    }).join('');

    const paginationInfo = document.getElementById('int-pagination-info');
    if (paginationInfo) {
        paginationInfo.textContent = `Showing 1 to ${filtered.length} of ${interviewsDataList.length} interviews`;
    }

    tbody.querySelectorAll('.int-btn-view').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = parseInt(btn.getAttribute('data-int-id'));
            const item = interviewsDataList.find(i => i.id === id);
            if (item && typeof openInterviewDetailsModal === 'function') {
                openInterviewDetailsModal({
                    candidateName: item.candidateName,
                    role: item.jobTitle,
                    avatar: item.initials,
                    status: item.status,
                    date: item.date,
                    time: item.duration,
                    round: item.type,
                    duration: item.duration,
                    interviewersCount: item.interviewers.length + item.extraCount,
                    meetLink: 'https://meet.google.com/abc-defg-hij'
                });
            }
        });
    });

    tbody.querySelectorAll('.int-btn-more').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-int-id'));
            toggleIntActionDropdown(btn, id);
        });
    });
}

let activeIntDropdownId = null;

function toggleIntActionDropdown(buttonEl, itemId) {
    let dropdown = document.getElementById('int-action-dropdown');
    if (activeIntDropdownId === itemId && dropdown && dropdown.style.display === 'flex') {
        hideIntActionDropdown();
        return;
    }
    showIntActionDropdown(buttonEl, itemId);
}

function hideIntActionDropdown() {
    let dropdown = document.getElementById('int-action-dropdown');
    if (dropdown) {
        dropdown.style.display = 'none';
    }
    activeIntDropdownId = null;
}

function showIntActionDropdown(buttonEl, itemId) {
    const item = interviewsDataList.find(i => i.id === itemId);
    if (!item) return;

    let dropdown = document.getElementById('int-action-dropdown');
    if (!dropdown) {
        dropdown = document.createElement('div');
        dropdown.id = 'int-action-dropdown';
        dropdown.className = 'int-dropdown-menu';
        document.body.appendChild(dropdown);
    }

    const rect = buttonEl.getBoundingClientRect();
    const dropdownWidth = 190;
    
    let leftPos = rect.right - dropdownWidth;
    if (leftPos < 10) leftPos = 10;
    let topPos = rect.bottom + window.scrollY + 4;

    dropdown.style.top = topPos + 'px';
    dropdown.style.left = leftPos + 'px';
    dropdown.style.display = 'flex';
    activeIntDropdownId = itemId;

    let itemsHtml = `
        <button type="button" class="int-dropdown-item" data-action="view-details" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
            <span>View Details</span>
        </button>
        <button type="button" class="int-dropdown-item" data-action="feedback" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
            <span>${item.status === 'Completed' ? 'View Feedback' : 'Submit Feedback'}</span>
        </button>
        <button type="button" class="int-dropdown-item" data-action="reschedule" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/><path d="M12 14l2 2 4-4"/></svg>
            <span>${item.status === 'Completed' ? 'Schedule Follow-Up' : 'Reschedule Interview'}</span>
        </button>
        ${item.status !== 'Completed' && item.status !== 'Cancelled' ? `
            <button type="button" class="int-dropdown-item" data-action="reminder" data-id="${item.id}">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                <span>Send Reminder</span>
            </button>
        ` : ''}
        <button type="button" class="int-dropdown-item" data-action="profile" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
            <span>Candidate Profile</span>
        </button>
    `;

    if (item.status !== 'Cancelled' && item.status !== 'Completed') {
        itemsHtml += `
            <div class="int-dropdown-divider"></div>
            <button type="button" class="int-dropdown-item danger" data-action="cancel" data-id="${item.id}">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                <span>Cancel Interview</span>
            </button>
        `;
    }

    dropdown.innerHTML = itemsHtml;

    dropdown.querySelectorAll('.int-dropdown-item').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const action = btn.getAttribute('data-action');
            const id = parseInt(btn.getAttribute('data-id'));
            handleIntActionClick(action, id);
            hideIntActionDropdown();
        });
    });
}

function handleIntActionClick(action, id) {
    const item = interviewsDataList.find(i => i.id === id);
    if (!item) return;

    if (action === 'view-details') {
        if (typeof openInterviewDetailsModal === 'function') {
            openInterviewDetailsModal({
                candidateName: item.candidateName,
                role: item.jobTitle,
                avatar: item.initials,
                status: item.status,
                date: item.date,
                time: item.duration,
                round: item.type,
                duration: item.duration,
                interviewersCount: item.interviewers.length + item.extraCount,
                meetLink: 'https://meet.google.com/abc-defg-hij'
            });
        }
    } else if (action === 'feedback') {
        openSubmitInterviewFeedbackModal(item);
    } else if (action === 'reschedule') {
        if (typeof openScheduleInterviewModal === 'function') {
            openScheduleInterviewModal({
                candidateName: item.candidateName,
                avatar: item.initials,
                role: item.jobTitle,
                email: item.email,
                title: `Reschedule Interview with ${item.candidateName}`
            });
        }
    } else if (action === 'reminder') {
        if (typeof showToast === 'function') {
            showToast(`Interview reminder sent to ${item.candidateName} (${item.email})`, 'success');
        }
    } else if (action === 'profile') {
        if (typeof openCandidateProfileModal === 'function') {
            openCandidateProfileModal({
                candidateName: item.candidateName,
                avatar: item.initials,
                role: item.jobTitle,
                email: item.email,
                phone: '+91 98765 43210'
            });
        }
    } else if (action === 'cancel') {
        item.status = 'Cancelled';
        item.statusKey = 'cancelled';
        if (typeof showToast === 'function') {
            showToast(`Interview with ${item.candidateName} has been cancelled`, 'error');
        }
        updateInterviewStatCounts();
        filterAndRenderInterviewsTable();
    }
}

function updateInterviewStatCounts() {
    const total = interviewsDataList.length;
    const upcoming = interviewsDataList.filter(i => i.status === 'Scheduled' || i.status === 'Upcoming').length;
    const completed = interviewsDataList.filter(i => i.status === 'Completed').length;
    const cancelled = interviewsDataList.filter(i => i.status === 'Cancelled').length;

    const totalEl = document.getElementById('int-stat-val-total');
    const upcomingEl = document.getElementById('int-stat-val-upcoming');
    const completedEl = document.getElementById('int-stat-val-completed');
    const cancelledEl = document.getElementById('int-stat-val-cancelled');

    if (totalEl) totalEl.textContent = total;
    if (upcomingEl) upcomingEl.textContent = upcoming;
    if (completedEl) completedEl.textContent = completed;
    if (cancelledEl) cancelledEl.textContent = cancelled;

    const countAllEl = document.getElementById('int-tab-count-all');
    const countUpcomingEl = document.getElementById('int-tab-count-upcoming');
    const countCompletedEl = document.getElementById('int-tab-count-completed');
    const countCancelledEl = document.getElementById('int-tab-count-cancelled');

    if (countAllEl) countAllEl.textContent = total;
    if (countUpcomingEl) countUpcomingEl.textContent = upcoming;
    if (countCompletedEl) countCompletedEl.textContent = completed;
    if (countCancelledEl) countCancelledEl.textContent = cancelled;
}

document.addEventListener('click', (e) => {
    const dropdown = document.getElementById('int-action-dropdown');
    if (dropdown && dropdown.style.display !== 'none') {
        if (!e.target.closest('#int-action-dropdown') && !e.target.closest('.int-btn-more')) {
            hideIntActionDropdown();
        }
    }
});

window.addEventListener('scroll', () => {
    hideIntActionDropdown();
}, true);

function openSubmitInterviewFeedbackModal(item) {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (!modal) return;

    if (item) {
        const avatarEl = document.getElementById('int-fb-candidate-avatar');
        const nameEl = document.getElementById('int-fb-candidate-name');
        const statusEl = document.getElementById('int-fb-candidate-status');
        const jobRoleEl = document.getElementById('int-fb-job-role');
        const jobCodeEl = document.getElementById('int-fb-job-code');
        const emailEl = document.getElementById('int-fb-email');
        const phoneEl = document.getElementById('int-fb-phone');
        const detailJobEl = document.getElementById('int-fb-detail-job');
        const detailTypeEl = document.getElementById('int-fb-detail-type');
        const detailStageEl = document.getElementById('int-fb-detail-stage');
        const detailDateTimeEl = document.getElementById('int-fb-detail-datetime');
        const detailDurationEl = document.getElementById('int-fb-detail-duration');

        if (avatarEl) {
            avatarEl.textContent = item.initials || 'PN';
            if (item.avatarBg) avatarEl.style.background = item.avatarBg;
        }
        if (nameEl) nameEl.textContent = item.candidateName || 'Priya Nair';
        if (statusEl) statusEl.textContent = item.status === 'Completed' ? 'Completed' : 'Under Review';
        if (jobRoleEl) jobRoleEl.textContent = item.jobTitle ? (item.jobTitle.startsWith('Senior') ? item.jobTitle : `Senior ${item.jobTitle}`) : 'Senior Frontend Developer';
        if (jobCodeEl) jobCodeEl.textContent = item.jobCode || '#HIRR-001';
        if (emailEl) emailEl.textContent = item.email || 'priya.nair@email.com';
        if (phoneEl) phoneEl.textContent = item.phone || '+91 98765 43210';
        if (detailJobEl) detailJobEl.textContent = item.jobTitle || 'Frontend Developer';
        if (detailTypeEl) detailTypeEl.textContent = item.type || 'Video Interview';
        if (detailStageEl) detailStageEl.textContent = item.type === 'HR Round' ? 'HR Round' : 'Technical Round';
        if (detailDateTimeEl) detailDateTimeEl.textContent = item.date || 'Today, 11:00 AM (IST)';
        if (detailDurationEl) detailDurationEl.textContent = item.duration || '60 minutes';
    }

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';
}

function closeSubmitInterviewFeedbackModal() {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (modal) {
        modal.style.display = 'none';
        document.body.style.overflow = '';
    }
}

function setupSubmitFeedbackModalHandlers() {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-feedback-modal');
    const cancelBtn = document.getElementById('btn-cancel-feedback-modal');
    const submitBtn = document.getElementById('btn-submit-feedback-modal');

    if (closeBtn) closeBtn.addEventListener('click', closeSubmitInterviewFeedbackModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeSubmitInterviewFeedbackModal);

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            closeSubmitInterviewFeedbackModal();
        }
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && modal.style.display === 'flex') {
            closeSubmitInterviewFeedbackModal();
        }
    });

    const recBtns = modal.querySelectorAll('.int-rec-btn');
    recBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            recBtns.forEach(b => b.className = 'int-rec-btn');
            const recValue = btn.getAttribute('data-rec');
            if (recValue === 'Strong Hire') btn.classList.add('active-strong');
            else if (recValue === 'Hire') btn.classList.add('active-hire');
            else if (recValue === 'Consider') btn.classList.add('active-consider');
            else if (recValue === 'No Hire') btn.classList.add('active-nohire');
        });
    });

    const starRows = modal.querySelectorAll('.int-stars-row');
    starRows.forEach(row => {
        const ratingId = row.getAttribute('data-rating-id');
        const scoreEl = document.getElementById(`int-score-${ratingId}`);
        const stars = row.querySelectorAll('.int-star');

        stars.forEach(star => {
            star.addEventListener('click', () => {
                const val = parseInt(star.getAttribute('data-star'));
                stars.forEach((s, idx) => {
                    if (idx < val) s.classList.add('active');
                    else s.classList.remove('active');
                });
                if (scoreEl) scoreEl.textContent = `${val}.0`;
            });
        });
    });

    const detailedText = document.getElementById('int-fb-detailed-text');
    const detailedCount = document.getElementById('int-fb-detailed-count');
    if (detailedText && detailedCount) {
        detailedText.addEventListener('input', () => {
            detailedCount.textContent = detailedText.value.length;
        });
    }

    const notesText = document.getElementById('int-fb-notes-text');
    const notesCount = document.getElementById('int-fb-notes-count');
    if (notesText && notesCount) {
        notesText.addEventListener('input', () => {
            notesCount.textContent = notesText.value.length;
        });
    }

    if (submitBtn) {
        submitBtn.addEventListener('click', () => {
            const candidateName = document.getElementById('int-fb-candidate-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') {
                showToast(`Feedback submitted successfully for ${candidateName}!`, 'success');
            }
            closeSubmitInterviewFeedbackModal();
        });
    }
}


