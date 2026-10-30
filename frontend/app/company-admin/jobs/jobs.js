import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { jobsApi } from './jobs.api.js';
import { JobFormEngine } from '/js/components/job-form/job-form.js';
import { storage } from '/js/core/storage.js';

let allJobs = [];
let activeTab = 'All';
let currentPage = 0;
let pageSize = 12;
let totalPages = 1;
let totalElements = 0;
let activeCompanyId = 1;
let jobFormEngine = null;
let selectedJobForEdit = null;
let searchDebounceTimeout = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    // 1. Resolve Company Context
    try {
        const companyCtx = await jobsApi.getActiveCompanyContext();
        activeCompanyId = companyCtx.companyId;

        // Initialize Dynamic Job Creation Form Engine (Module 05)
        try {
            jobFormEngine = new JobFormEngine({
                companyId: activeCompanyId,
                onPublishSuccess: () => {
                    showToast('Job requisition published successfully!', 'success');
                    loadJobsData();
                    loadDashboardKPIs();
                }
            });
            await jobFormEngine.init();

            const createJobBtn = document.getElementById('ca-btn-create-job');
            if (createJobBtn) {
                createJobBtn.addEventListener('click', () => {
                    jobFormEngine.open();
                });
            }
        } catch (err) {
            console.error('Job form engine initialization failed:', err);
        }
    } catch (e) {
        console.warn('Failed to resolve active company context:', e);
    }

    // 2. Load KPIs and Jobs Grid
    await Promise.all([
        loadDashboardKPIs(),
        loadJobsData()
    ]);

    // 3. Setup All Event Listeners
    setupEventListeners();
});

export async function loadDashboardKPIs() {
    try {
        const metrics = await jobsApi.getJobsMetrics();

        // Update Stat Cards
        const totalEl = document.getElementById('ca-stat-total-jobs');
        const activeEl = document.getElementById('ca-stat-active-jobs');
        const draftEl = document.getElementById('ca-stat-draft-jobs');
        const pendingEl = document.getElementById('ca-stat-pending-jobs');
        const closedEl = document.getElementById('ca-stat-closed-jobs');
        const appsEl = document.getElementById('ca-stat-applications');

        if (totalEl) totalEl.textContent = metrics.totalJobs;
        if (activeEl) activeEl.textContent = metrics.activeJobs;
        if (draftEl) draftEl.textContent = metrics.drafts;
        if (pendingEl) pendingEl.textContent = metrics.pendingApproval;
        if (closedEl) closedEl.textContent = metrics.closedJobs;
        if (appsEl) appsEl.textContent = Number(metrics.totalApplications).toLocaleString();

        // Update Tab Badges
        const badgeAll = document.getElementById('ca-tab-badge-all');
        const badgeActive = document.getElementById('ca-tab-badge-active');
        const badgeDraft = document.getElementById('ca-tab-badge-draft');
        const badgePending = document.getElementById('ca-tab-badge-pending');
        const badgeClosed = document.getElementById('ca-tab-badge-closed');
        const badgeArchived = document.getElementById('ca-tab-badge-archived');

        if (badgeAll) badgeAll.textContent = metrics.totalJobs;
        if (badgeActive) badgeActive.textContent = metrics.activeJobs;
        if (badgeDraft) badgeDraft.textContent = metrics.drafts;
        if (badgePending) badgePending.textContent = metrics.pendingApproval;
        if (badgeClosed) badgeClosed.textContent = metrics.closedJobs;
        if (badgeArchived) badgeArchived.textContent = '0';
    } catch (err) {
        console.error('Failed to load dashboard KPIs:', err);
    }
}

export async function loadJobsData() {
    const container = document.getElementById('ca-jobs-grid-container');
    const showingCount = document.getElementById('ca-showing-count');

    if (container) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px 24px; text-align: center; color: #64748B;">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" class="spin" style="margin: 0 auto 10px auto; display: block;"><circle cx="12" cy="12" r="10"/><path d="M12 2a10 10 0 0 1 10 10"/></svg>
                <p style="font-size: 0.875rem; margin: 0;">Loading job requisitions...</p>
            </div>
        `;
    }

    try {
        const searchInput = document.getElementById('ca-jobs-search');
        const filterDept = document.getElementById('filter-department');
        const filterSort = document.getElementById('filter-sort');

        const params = {
            page: currentPage,
            size: pageSize,
            search: searchInput ? searchInput.value.trim() : '',
            sort: filterSort ? filterSort.value : 'latest'
        };

        if (activeTab !== 'All') {
            if (activeTab === 'Active') params.status = 'ACTIVE';
            else if (activeTab === 'Draft') params.status = 'DRAFT';
            else if (activeTab === 'Pending') params.status = 'PENDING_APPROVAL';
            else if (activeTab === 'Closed') params.status = 'CLOSED';
            else if (activeTab === 'Archived') params.status = 'ARCHIVED';
        }

        if (filterDept && filterDept.value !== 'All') {
            params.department = filterDept.value;
        }

        const res = await jobsApi.getJobs(params);
        allJobs = res.jobs || [];
        totalElements = res.totalElements || allJobs.length;
        totalPages = res.totalPages || 1;

        if (showingCount) {
            const start = totalElements === 0 ? 0 : currentPage * pageSize + 1;
            const end = Math.min((currentPage + 1) * pageSize, totalElements);
            showingCount.textContent = `${start}-${end} of ${totalElements}`;
        }

        renderJobsGrid(allJobs);
        renderPagination();
    } catch (e) {
        console.error('Failed to load jobs data:', e);
        if (container) {
            container.innerHTML = `
                <div style="grid-column: 1 / -1; padding: 48px 24px; text-align: center; background: #FEF2F2; border-radius: 10px; border: 1px solid #FCA5A5; color: #991B1B;">
                    <h3 style="font-size: 0.9375rem; font-weight: 600; margin: 0 0 4px 0;">Unable to connect to recruitment server</h3>
                    <p style="font-size: 0.8125rem; margin: 0 0 12px 0;">An error occurred while loading your company's requisitions.</p>
                    <button type="button" id="ca-btn-retry" style="padding: 6px 14px; background: #DC2626; color: #FFF; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Retry Request</button>
                </div>
            `;
            const retryBtn = document.getElementById('ca-btn-retry');
            if (retryBtn) retryBtn.addEventListener('click', () => loadJobsData());
        }
    }
}

export function renderJobsGrid(jobs) {
    const container = document.getElementById('ca-jobs-grid-container');
    if (!container) return;

    if (!jobs || jobs.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px 24px; text-align: center; background: #FFFFFF; border-radius: 10px; border: 1px solid #E2E8F0; color: #64748B;">
                <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="margin: 0 auto 10px auto; display: block;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <h3 style="font-size: 0.9375rem; font-weight: 600; color: #0F172A; margin: 0 0 4px 0;">No matching jobs found</h3>
                <p style="font-size: 0.8125rem; margin: 0;">Try adjusting your search terms, status tabs, or filters.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = jobs.map(j => `
        <div class="ca-job-card" data-id="${j.id}">
            <!-- Top Row -->
            <div class="ca-job-card-top">
                <span class="ca-job-code-pill">${j.code}</span>
                <div style="display: flex; align-items: center; gap: 6px; position: relative;">
                    <span class="ca-job-status-pill ${j.statusClass}">● ${j.statusLabel}</span>
                    <button type="button" class="ca-action-menu-btn" data-id="${j.id}" title="Requisition Actions">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                    </button>
                    <!-- Quick Actions Popover -->
                    <div class="ca-card-popover" id="popover-${j.id}" style="display: none; position: absolute; right: 0; top: 28px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; box-shadow: 0 4px 12px rgba(0,0,0,0.1); width: 170px; z-index: 50; padding: 4px 0;">
                        <button type="button" class="popover-item btn-pop-duplicate" data-id="${j.id}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                            Duplicate Draft
                        </button>
                        <button type="button" class="popover-item btn-pop-edit" data-id="${j.id}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>
                            Edit Requisition
                        </button>
                        <button type="button" class="popover-item btn-pop-assign" data-id="${j.id}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="23" y1="11" x2="17" y2="11"/></svg>
                            Assign Team
                        </button>
                        <div style="height: 1px; background: #F1F5F9; margin: 4px 0;"></div>
                        <button type="button" class="popover-item btn-pop-delete text-danger" data-id="${j.id}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            Delete Requisition
                        </button>
                    </div>
                </div>
            </div>

            <!-- Main Content -->
            <div class="ca-job-card-main">
                <h3 class="ca-job-card-title">${escapeHtml(j.title)}</h3>
                <div class="ca-job-card-dept">
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M9 8h1"/><path d="M9 12h1"/><path d="M9 16h1"/><path d="M14 8h1"/><path d="M14 12h1"/><path d="M14 16h1"/><path d="M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16"/></svg>
                    <span>${escapeHtml(j.department)}</span>
                </div>
                <div class="ca-job-pills-row">
                    <span class="ca-pill-type ${String(j.type).toLowerCase()}">${escapeHtml(j.type)}</span>
                    <span class="ca-pill-mode ${String(j.mode).toLowerCase().replace('-', '')}">${escapeHtml(j.mode)}</span>
                    <span class="ca-pill-loc">
                        <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        ${escapeHtml(j.location)}
                    </span>
                </div>
            </div>

            <!-- Stats & Progress -->
            <div class="ca-job-card-stats">
                <div class="ca-job-stats-meta">
                    <span style="display: flex; align-items: center; gap: 5px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                        <strong style="font-weight: 600;">${j.applications}</strong> applicants
                    </span>
                    <span style="font-size: 0.725rem; color: #64748B; display: flex; align-items: center; gap: 4px;">
                        <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        ${escapeHtml(j.deadline)}
                    </span>
                </div>
                <div class="ca-job-progress-track">
                    <div class="ca-job-progress-bar" style="width: ${j.progressPct}%; background-color: ${j.progressColor};"></div>
                </div>
                <div class="ca-job-stats-sub">
                    <span>Posted: ${escapeHtml(j.postedDate)}</span>
                    <span class="status-sub-text ${j.statusClass}">${escapeHtml(j.statusText)}</span>
                </div>
            </div>

            <!-- Team Assignment Info Pill -->
            ${(j.assignedRecruiterName || j.assignedHiringManagerName) ? `
                <div style="padding: 6px 14px; background: #F8FAFC; border-top: 1px solid #F1F5F9; font-size: 0.75rem; color: #475569; display: flex; gap: 10px; align-items: center;">
                    ${j.assignedRecruiterName ? `<span><strong>Recruiter:</strong> ${escapeHtml(j.assignedRecruiterName)}</span>` : ''}
                    ${j.assignedHiringManagerName ? `<span><strong>HM:</strong> ${escapeHtml(j.assignedHiringManagerName)}</span>` : ''}
                </div>
            ` : ''}

            <!-- Footer Owner & Action Buttons Group -->
            <div class="ca-job-card-footer">
                <div class="ca-job-owner">
                    <div class="ca-job-owner-avatar">${escapeHtml(j.ownerAvatar)}</div>
                    <div class="ca-job-owner-info">
                        <span class="ca-job-owner-name">${escapeHtml(j.ownerName)}</span>
                        <span class="ca-job-owner-role">${escapeHtml(j.ownerRole)}</span>
                    </div>
                </div>
                <div class="ca-card-actions-group">
                    <button type="button" class="ca-btn-view-details" data-id="${j.id}">View Details</button>
                    <button type="button" class="ca-btn-card-action btn-card-quick-toggle" data-id="${j.id}">
                        ${j.status === 'DRAFT' ? 'Publish' : j.status === 'ACTIVE' ? 'Pause' : j.status === 'PAUSED' ? 'Resume' : 'View'}
                    </button>
                </div>
            </div>
        </div>
    `).join('');

    // Attach Click Listeners
    container.querySelectorAll('.ca-btn-view-details').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            const job = allJobs.find(item => item.id === jobId);
            if (job) openJobModal(job);
        });
    });

    // Popover Toggle Listeners
    container.querySelectorAll('.ca-action-menu-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const jobId = e.currentTarget.getAttribute('data-id');
            const popover = document.getElementById(`popover-${jobId}`);
            // Close other popovers
            document.querySelectorAll('.ca-card-popover').forEach(p => {
                if (p !== popover) p.style.display = 'none';
            });
            if (popover) {
                popover.style.display = popover.style.display === 'none' ? 'block' : 'none';
            }
        });
    });

    // Popover Duplicate Action
    container.querySelectorAll('.btn-pop-duplicate').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            try {
                btn.disabled = true;
                await jobsApi.duplicateJob(jobId);
                showToast('Requisition duplicated into draft successfully!', 'success');
                await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            } catch (err) {
                showToast('Failed to duplicate job: ' + (err.message || 'Server error'), 'error');
            }
        });
    });

    // Popover Edit Action
    container.querySelectorAll('.btn-pop-edit').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            const job = allJobs.find(item => item.id === jobId);
            if (job && jobFormEngine) {
                jobFormEngine.open(job);
            }
        });
    });

    // Popover Assign Team Action
    container.querySelectorAll('.btn-pop-assign').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            promptAssignTeam(jobId);
        });
    });

    // Popover Delete Action
    container.querySelectorAll('.btn-pop-delete').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            if (confirm('Are you sure you want to delete this job requisition? This operation cannot be undone.')) {
                try {
                    await jobsApi.deleteJob(jobId);
                    showToast('Job requisition deleted', 'success');
                    await Promise.all([loadJobsData(), loadDashboardKPIs()]);
                } catch (err) {
                    showToast('Deletion failed: ' + (err.message || 'Server error'), 'error');
                }
            }
        });
    });

    // Quick Toggle Action
    container.querySelectorAll('.btn-card-quick-toggle').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const jobId = Number(e.currentTarget.getAttribute('data-id'));
            const job = allJobs.find(item => item.id === jobId);
            if (!job) return;

            try {
                if (job.status === 'DRAFT') {
                    await jobsApi.publishJob(job.id, job.version);
                    showToast('Job published successfully!', 'success');
                } else if (job.status === 'ACTIVE') {
                    await jobsApi.pauseJob(job.id, job.version);
                    showToast('Job paused', 'success');
                } else if (job.status === 'PAUSED') {
                    await jobsApi.resumeJob(job.id, job.version);
                    showToast('Job resumed and active', 'success');
                } else {
                    openJobModal(job);
                    return;
                }
                await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            } catch (err) {
                showToast('Action failed: ' + (err.message || 'Server error'), 'error');
            }
        });
    });
}

function promptAssignTeam(jobId) {
    const roleChoice = prompt('Assign (1) Recruiter or (2) Hiring Manager? Enter 1 or 2:');
    if (!roleChoice) return;
    const userIdStr = prompt('Enter Member User ID to assign (or leave blank to unassign):');
    const userId = userIdStr ? Number(userIdStr) : null;

    if (roleChoice === '1') {
        jobsApi.assignRecruiter(jobId, userId)
            .then(() => {
                showToast('Recruiter assignment updated successfully', 'success');
                loadJobsData();
            })
            .catch(err => showToast('Assignment failed: ' + (err.message || 'Error'), 'error'));
    } else if (roleChoice === '2') {
        jobsApi.assignHiringManager(jobId, userId)
            .then(() => {
                showToast('Hiring Manager assignment updated successfully', 'success');
                loadJobsData();
            })
            .catch(err => showToast('Assignment failed: ' + (err.message || 'Error'), 'error'));
    }
}

export function openJobModal(job) {
    selectedJobForEdit = job;
    const backdrop = document.getElementById('ca-job-modal-backdrop');
    const modalCode = document.getElementById('modal-job-code');
    const modalTitle = document.getElementById('modal-job-title');
    const modalBody = document.getElementById('modal-job-body');

    if (modalCode) modalCode.textContent = job.code;
    if (modalTitle) modalTitle.textContent = job.title;

    const statusNorm = (job.status || '').toUpperCase();
    let actionButtonsHtml = '';

    const currentUser = storage.getUser();
    const isInterviewer = currentUser && (currentUser.role === 'INTERVIEWER' || currentUser.companyRole === 'INTERVIEWER');

    if (isInterviewer) {
        actionButtonsHtml = '<span style="font-size: 0.75rem; color: #64748B;">Read-only view for Interviewer role. Requisition mutations are restricted to Recruiters and Company Admins.</span>';
    } else {
        if (statusNorm === 'DRAFT') {
            actionButtonsHtml += `
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-publish" style="padding: 6px 12px; background: #10B981; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Publish Now</button>
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-submit" style="padding: 6px 12px; background: #2563EB; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Submit For Approval</button>
            `;
        }
        if (statusNorm === 'PENDING' || statusNorm === 'PENDING_APPROVAL') {
            actionButtonsHtml += `
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-approve" style="padding: 6px 12px; background: #2563EB; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Approve Requisition</button>
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-reject" style="padding: 6px 12px; background: #DC2626; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Reject Requisition</button>
            `;
        }
        if (statusNorm === 'ACTIVE' || statusNorm === 'PUBLISHED') {
            actionButtonsHtml += `
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-pause" style="padding: 6px 12px; background: #F59E0B; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Pause Job</button>
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-close" style="padding: 6px 12px; background: #475569; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Close Job</button>
            `;
        }
        if (statusNorm === 'PAUSED') {
            actionButtonsHtml += `
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-resume" style="padding: 6px 12px; background: #10B981; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Resume Job</button>
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-close" style="padding: 6px 12px; background: #475569; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Close Job</button>
            `;
        }
        if (statusNorm === 'CLOSED' || statusNorm === 'EXPIRED') {
            actionButtonsHtml += `
                <button type="button" class="ca-btn-lifecycle" id="ca-lc-reopen" style="padding: 6px 12px; background: #2563EB; color: #fff; border: none; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Reopen / Renew Job</button>
            `;
        }
        actionButtonsHtml += `
            <button type="button" class="ca-btn-lifecycle" id="ca-lc-duplicate" style="padding: 6px 12px; background: #F1F5F9; color: #1E293B; border: 1px solid #CBD5E1; border-radius: 6px; font-size: 0.8125rem; font-weight: 500; cursor: pointer;">Duplicate Draft</button>
        `;
    }

    if (modalBody) {
        modalBody.innerHTML = `
            <div class="ca-job-detail-grid">
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Department</span>
                    <span class="ca-detail-val">${escapeHtml(job.department)}</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Status</span>
                    <span class="ca-detail-val">${escapeHtml(job.statusLabel)}</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Employment Type</span>
                    <span class="ca-detail-val">${escapeHtml(job.type)} (${escapeHtml(job.mode)})</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Location</span>
                    <span class="ca-detail-val">${escapeHtml(job.location)}</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Applications</span>
                    <span class="ca-detail-val">${job.applications} Total Applicants</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Assigned Recruiter</span>
                    <span class="ca-detail-val">${escapeHtml(job.assignedRecruiterName || 'Unassigned')}</span>
                </div>
            </div>
            <div style="margin-top: 14px; background-color: #F8FAFC; border-radius: 8px; padding: 12px 14px; font-size: 0.8125rem; color: #475569; line-height: 1.5;">
                <strong style="color: #0F172A; display: block; margin-bottom: 4px;">Requisition Overview:</strong>
                Seeking an experienced ${escapeHtml(job.title)} to join the ${escapeHtml(job.department)} team. Applications accepted until ${escapeHtml(job.deadline)}.
            </div>
            <div class="ca-lifecycle-panel" style="margin-top: 14px; padding: 12px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px;">
                <span style="font-size: 0.8125rem; font-weight: 600; color: #1E293B; display: block; margin-bottom: 8px;">Lifecycle Management Actions:</span>
                <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                    ${actionButtonsHtml}
                </div>
            </div>
            <!-- Audit Activity History Section -->
            <div style="margin-top: 14px;">
                <button type="button" id="ca-btn-load-activity" style="background: none; border: none; color: #2563EB; font-size: 0.8125rem; font-weight: 500; cursor: pointer; padding: 0;">▶ View Job Audit History</button>
                <div id="ca-activity-container" style="display: none; margin-top: 8px; padding: 10px; background: #F8FAFC; border-radius: 6px; font-size: 0.75rem;"></div>
            </div>
        `;

        // Bind Lifecycle Handlers
        bindModalAction('ca-lc-publish', async () => {
            await jobsApi.publishJob(job.id, job.version);
            showToast('Job requisition published successfully!', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-submit', async () => {
            await jobsApi.submitForApproval(job.id, 'Submitted via Company Admin Workspace', job.version);
            showToast('Job submitted for approval', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-approve', async () => {
            await jobsApi.approveJob(job.id, 'Approved by Company Admin', job.version);
            showToast('Job requisition approved and active!', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-reject', async () => {
            const reason = prompt('Please enter rejection reason:', 'Requisition does not meet department requirements');
            if (reason) {
                await jobsApi.rejectJob(job.id, reason, job.version);
                showToast('Job requisition rejected', 'warning');
                await Promise.all([loadJobsData(), loadDashboardKPIs()]);
                closeModal();
            }
        });

        bindModalAction('ca-lc-pause', async () => {
            await jobsApi.pauseJob(job.id, job.version);
            showToast('Job paused', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-resume', async () => {
            await jobsApi.resumeJob(job.id, job.version);
            showToast('Job resumed and active', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-close', async () => {
            const reason = prompt('Enter closure reason:', 'Position filled');
            if (reason) {
                await jobsApi.closeJob(job.id, reason, job.version);
                showToast('Job closed', 'success');
                await Promise.all([loadJobsData(), loadDashboardKPIs()]);
                closeModal();
            }
        });

        bindModalAction('ca-lc-reopen', async () => {
            await jobsApi.reopenJob(job.id, job.version);
            showToast('Job reopened and active', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        bindModalAction('ca-lc-duplicate', async () => {
            await jobsApi.duplicateJob(job.id);
            showToast('Requisition duplicated into draft', 'success');
            await Promise.all([loadJobsData(), loadDashboardKPIs()]);
            closeModal();
        });

        const btnActivity = document.getElementById('ca-btn-load-activity');
        if (btnActivity) {
            btnActivity.addEventListener('click', async () => {
                const actContainer = document.getElementById('ca-activity-container');
                if (!actContainer) return;
                if (actContainer.style.display === 'block') {
                    actContainer.style.display = 'none';
                    btnActivity.textContent = '▶ View Job Audit History';
                    return;
                }
                actContainer.style.display = 'block';
                actContainer.innerHTML = 'Loading audit history...';
                btnActivity.textContent = '▼ Hide Job Audit History';

                try {
                    const activities = await jobsApi.getJobActivity(job.id);
                    if (!activities || activities.length === 0) {
                        actContainer.innerHTML = '<span style="color: #64748B;">No recorded activity events for this requisition yet.</span>';
                        return;
                    }
                    actContainer.innerHTML = activities.map(a => `
                        <div style="padding: 4px 0; border-bottom: 1px solid #E2E8F0;">
                            <strong>${escapeHtml(a.action)}</strong> by ${escapeHtml(a.actor)} &bull; <span style="color: #64748B;">${escapeHtml(a.timestamp ? String(a.timestamp).replace('T', ' ').substring(0, 19) : '')}</span>
                            <div style="color: #475569;">${escapeHtml(a.details || '')}</div>
                        </div>
                    `).join('');
                } catch (e) {
                    actContainer.innerHTML = '<span style="color: #DC2626;">Failed to load activity logs.</span>';
                }
            });
        }
    }

    if (backdrop) backdrop.style.display = 'flex';
}

function bindModalAction(btnId, handler) {
    const btn = document.getElementById(btnId);
    if (!btn) return;
    btn.addEventListener('click', async () => {
        try {
            btn.disabled = true;
            btn.style.opacity = '0.6';
            await handler();
        } catch (err) {
            showToast('Action failed: ' + (err.message || 'Server error'), 'error');
        } finally {
            btn.disabled = false;
            btn.style.opacity = '1';
        }
    });
}

export function renderPagination() {
    const paginationInfo = document.getElementById('ca-pagination-info');
    const buttonsContainer = document.getElementById('ca-pagination-buttons');
    if (!paginationInfo || !buttonsContainer) return;

    const start = totalElements === 0 ? 0 : currentPage * pageSize + 1;
    const end = Math.min((currentPage + 1) * pageSize, totalElements);
    paginationInfo.innerHTML = `Showing <strong>${start}-${end}</strong> of <strong>${totalElements}</strong> jobs`;

    let html = '';
    html += `<button type="button" class="ca-page-btn" id="ca-page-prev" ${currentPage === 0 ? 'disabled' : ''} aria-label="Previous Page">&lt;</button>`;

    for (let p = 0; p < totalPages; p++) {
        if (p === 0 || p === totalPages - 1 || (p >= currentPage - 1 && p <= currentPage + 1)) {
            html += `<button type="button" class="ca-page-btn ${p === currentPage ? 'active' : ''}" data-page="${p}">${p + 1}</button>`;
        } else if (p === currentPage - 2 || p === currentPage + 2) {
            html += `<span style="padding: 0 4px; color: #94A3B8;">...</span>`;
        }
    }

    html += `<button type="button" class="ca-page-btn" id="ca-page-next" ${currentPage >= totalPages - 1 ? 'disabled' : ''} aria-label="Next Page">&gt;</button>`;
    buttonsContainer.innerHTML = html;

    const prevBtn = document.getElementById('ca-page-prev');
    if (prevBtn && currentPage > 0) {
        prevBtn.addEventListener('click', () => {
            currentPage--;
            loadJobsData();
        });
    }

    const nextBtn = document.getElementById('ca-page-next');
    if (nextBtn && currentPage < totalPages - 1) {
        nextBtn.addEventListener('click', () => {
            currentPage++;
            loadJobsData();
        });
    }

    buttonsContainer.querySelectorAll('.ca-page-btn[data-page]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const pageNum = Number(e.currentTarget.getAttribute('data-page'));
            if (pageNum !== currentPage) {
                currentPage = pageNum;
                loadJobsData();
            }
        });
    });
}

function exportJobsCsv() {
    if (!allJobs || allJobs.length === 0) {
        showToast('No jobs available to export', 'warning');
        return;
    }
    const headers = ['ID', 'Req Code', 'Title', 'Department', 'Location', 'Type', 'Work Mode', 'Status', 'Applications', 'Deadline', 'Posted Date'];
    const rows = allJobs.map(j => [
        j.id,
        `"${j.code}"`,
        `"${(j.title || '').replace(/"/g, '""')}"`,
        `"${(j.department || '').replace(/"/g, '""')}"`,
        `"${(j.location || '').replace(/"/g, '""')}"`,
        `"${j.type || ''}"`,
        `"${j.mode || ''}"`,
        `"${j.status || ''}"`,
        j.applications || 0,
        `"${j.deadline || ''}"`,
        `"${j.postedDate || ''}"`
    ]);

    const csvContent = 'data:text/csv;charset=utf-8,' + [headers.join(','), ...rows.map(e => e.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', `company-jobs-${new Date().toISOString().split('T')[0]}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    showToast('Export file generated successfully', 'success');
}

export function setupEventListeners() {
    const searchInput = document.getElementById('ca-jobs-search');
    const filterDept = document.getElementById('filter-department');
    const filterSort = document.getElementById('filter-sort');
    const clearBtn = document.getElementById('ca-btn-clear-filters');
    const tabBtns = document.querySelectorAll('#ca-jobs-tabs .ca-tab-btn');
    const exportBtn = document.getElementById('ca-btn-export-jobs');
    const rowsPerPageSelect = document.getElementById('ca-rows-per-page');

    // Drawer Elements
    const openDrawerBtn = document.getElementById('ca-btn-open-filters');
    const closeDrawerBtn = document.getElementById('ca-close-filter-drawer');
    const drawerBackdrop = document.getElementById('ca-filter-drawer-backdrop');
    const drawerPanel = document.getElementById('ca-filter-drawer');
    const drawerSearch = document.getElementById('drawer-search-input');
    const drawerDept = document.getElementById('drawer-filter-dept');
    const drawerLoc = document.getElementById('drawer-filter-loc');
    const drawerType = document.getElementById('drawer-filter-type');
    const drawerMode = document.getElementById('drawer-filter-mode');
    const drawerStatus = document.getElementById('drawer-filter-status');
    const drawerResetBtn = document.getElementById('ca-btn-drawer-reset');
    const drawerApplyBtn = document.getElementById('ca-btn-drawer-apply');

    // Modal Close Elements
    const closeJobModalBtn1 = document.getElementById('ca-close-job-modal');
    const closeJobModalBtn2 = document.getElementById('ca-close-job-modal-btn');
    const jobModalBackdrop = document.getElementById('ca-job-modal-backdrop');

    // Search with debounce
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            clearTimeout(searchDebounceTimeout);
            searchDebounceTimeout = setTimeout(() => {
                currentPage = 0;
                loadJobsData();
            }, 300);
        });
    }

    if (filterDept) {
        filterDept.addEventListener('change', () => {
            currentPage = 0;
            loadJobsData();
        });
    }

    if (filterSort) {
        filterSort.addEventListener('change', () => {
            currentPage = 0;
            loadJobsData();
        });
    }

    if (rowsPerPageSelect) {
        rowsPerPageSelect.addEventListener('change', (e) => {
            pageSize = Number(e.target.value) || 12;
            currentPage = 0;
            loadJobsData();
        });
    }

    if (exportBtn) {
        exportBtn.addEventListener('click', exportJobsCsv);
    }

    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            activeTab = btn.getAttribute('data-status') || 'All';
            currentPage = 0;
            loadJobsData();
        });
    });

    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (filterDept) filterDept.value = 'All';
            if (filterSort) filterSort.value = 'latest';

            if (drawerSearch) drawerSearch.value = '';
            if (drawerDept) drawerDept.value = 'All';
            if (drawerLoc) drawerLoc.value = 'All';
            if (drawerType) drawerType.value = 'All';
            if (drawerMode) drawerMode.value = 'All';
            if (drawerStatus) drawerStatus.value = 'All';

            tabBtns.forEach(b => b.classList.remove('active'));
            const firstTab = document.querySelector('#ca-jobs-tabs .ca-tab-btn[data-status="All"]');
            if (firstTab) firstTab.classList.add('active');
            activeTab = 'All';
            currentPage = 0;

            loadJobsData();
        });
    }

    // Drawer Logic
    function openDrawer() {
        if (drawerBackdrop) drawerBackdrop.classList.add('open');
        if (drawerPanel) drawerPanel.classList.add('open');
    }

    function closeDrawer() {
        if (drawerBackdrop) drawerBackdrop.classList.remove('open');
        if (drawerPanel) drawerPanel.classList.remove('open');
    }

    if (openDrawerBtn) openDrawerBtn.addEventListener('click', openDrawer);
    if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeDrawer);
    if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

    if (drawerApplyBtn) {
        drawerApplyBtn.addEventListener('click', () => {
            if (filterDept && drawerDept) filterDept.value = drawerDept.value;
            if (searchInput && drawerSearch) searchInput.value = drawerSearch.value;
            currentPage = 0;
            loadJobsData();
            closeDrawer();
        });
    }

    if (drawerResetBtn) {
        drawerResetBtn.addEventListener('click', () => {
            if (drawerSearch) drawerSearch.value = '';
            if (drawerDept) drawerDept.value = 'All';
            if (drawerLoc) drawerLoc.value = 'All';
            if (drawerType) drawerType.value = 'All';
            if (drawerMode) drawerMode.value = 'All';
            if (drawerStatus) drawerStatus.value = 'All';
            if (filterDept) filterDept.value = 'All';
            if (searchInput) searchInput.value = '';
            currentPage = 0;
            loadJobsData();
        });
    }

    // Close Modal
    if (closeJobModalBtn1) closeJobModalBtn1.addEventListener('click', closeModal);
    if (closeJobModalBtn2) closeJobModalBtn2.addEventListener('click', closeModal);

    const modalEditJobBtn = document.getElementById('modal-edit-job-btn');
    if (modalEditJobBtn) {
        modalEditJobBtn.addEventListener('click', () => {
            closeModal();
            if (selectedJobForEdit && jobFormEngine) {
                jobFormEngine.open(selectedJobForEdit);
            }
        });
    }

    if (jobModalBackdrop) {
        jobModalBackdrop.addEventListener('click', (e) => {
            if (e.target === jobModalBackdrop) closeModal();
        });
    }

    // Close Popovers on window click
    document.addEventListener('click', () => {
        document.querySelectorAll('.ca-card-popover').forEach(p => {
            p.style.display = 'none';
        });
    });
}

function closeModal() {
    const jobModalBackdrop = document.getElementById('ca-job-modal-backdrop');
    if (jobModalBackdrop) jobModalBackdrop.style.display = 'none';
    selectedJobForEdit = null;
}

function showToast(message, type = 'info') {
    const existing = document.getElementById('ca-toast');
    if (existing) existing.remove();

    const toast = document.createElement('div');
    toast.id = 'ca-toast';
    toast.style.position = 'fixed';
    toast.style.bottom = '24px';
    toast.style.right = '24px';
    toast.style.padding = '12px 18px';
    toast.style.borderRadius = '8px';
    toast.style.fontSize = '0.875rem';
    toast.style.fontWeight = '500';
    toast.style.zIndex = '9999';
    toast.style.boxShadow = '0 10px 15px -3px rgba(0, 0, 0, 0.1)';
    toast.style.transition = 'all 0.3s ease';

    if (type === 'success') {
        toast.style.background = '#10B981';
        toast.style.color = '#FFFFFF';
    } else if (type === 'error') {
        toast.style.background = '#EF4444';
        toast.style.color = '#FFFFFF';
    } else if (type === 'warning') {
        toast.style.background = '#F59E0B';
        toast.style.color = '#FFFFFF';
    } else {
        toast.style.background = '#1E293B';
        toast.style.color = '#FFFFFF';
    }

    toast.textContent = message;
    document.body.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
