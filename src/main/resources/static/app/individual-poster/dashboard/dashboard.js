/**
 * Individual Poster Dashboard Controller
 * Module 34 — Complete Role-Based UI Integration
 */

import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { individualPosterApi } from '../api.js';
import { JobFormEngine } from '/js/components/job-form/job-form.js';

let jobFormEngine = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar('Dashboard');

    await initJobForm();
    await loadVerificationStatus();
    await loadEntitlements();
    await loadJobStats();
    await loadRecentJobs();

    setupDashboardEvents();
});

async function initJobForm() {
    try {
        jobFormEngine = new JobFormEngine({
            companyId: null, // Individual poster mode
            containerId: 'jf-modal-mount',
            onPublishSuccess: async () => {
                await Promise.all([loadJobStats(), loadEntitlements(), loadRecentJobs()]);
            },
            onDraftSaved: async () => {
                await Promise.all([loadJobStats(), loadRecentJobs()]);
            }
        });
        await jobFormEngine.init();
    } catch (err) {
        console.warn('Could not initialize JobFormEngine:', err);
    }
}

async function loadVerificationStatus() {
    try {
        const res = await individualPosterApi.getEligibility();
        const elig = res && res.data ? res.data : null;
        if (!elig) return;

        const banner = document.getElementById('ip-verif-banner');
        const titleEl = document.getElementById('ip-vb-title');
        const descEl = document.getElementById('ip-vb-desc');
        const btnEl = document.getElementById('ip-vb-btn');

        if (elig.verificationStatus === 'NOT_REQUESTED') {
            banner.style.display = 'flex';
            titleEl.textContent = 'Identity Verification Required';
            descEl.textContent = 'To publish job advertisements to candidate feeds, complete your quick poster identity verification.';
            btnEl.textContent = 'Submit Verification';
        } else if (elig.verificationStatus === 'PENDING_REVIEW') {
            banner.style.display = 'flex';
            titleEl.textContent = 'Verification Application Under Review';
            descEl.textContent = 'Your verification request has been submitted. Our compliance team will review it shortly. You can still create drafts.';
            btnEl.textContent = 'View Application';
        } else if (elig.verificationStatus === 'REJECTED') {
            banner.style.display = 'flex';
            banner.style.borderColor = '#FECACA';
            banner.style.backgroundColor = '#FEF2F2';
            titleEl.textContent = 'Verification Request Needs Revision';
            descEl.textContent = elig.rejectionReason || 'Please review compliance feedback and update your identity details.';
            btnEl.textContent = 'Resubmit';
        } else if (elig.verificationStatus === 'VERIFIED') {
            banner.style.display = 'none'; // Verified, no banner needed
        }
    } catch (err) {
        console.warn('Could not load poster eligibility:', err);
    }
}

async function loadEntitlements() {
    try {
        const res = await individualPosterApi.getEntitlements();
        const ent = res && res.data ? res.data : null;
        if (!ent) return;

        const planName = ent.planType || 'FREE';
        const isFree = planName === 'FREE';

        // Remaining Posts KPI
        const remainingPostsEl = document.getElementById('kpi-remaining-posts');
        const planTypeMetaEl = document.getElementById('kpi-plan-type-meta');
        const remaining = isFree ? (ent.remainingLifetimePosts != null ? ent.remainingLifetimePosts : 1)
                                : (ent.remainingMonthlyPosts != null ? ent.remainingMonthlyPosts : 0);
        const totalAllowance = isFree ? (ent.lifetimePostsLimit || 1) : (ent.monthlyPostsLimit || 5);

        if (remainingPostsEl) remainingPostsEl.textContent = remaining;
        if (planTypeMetaEl) planTypeMetaEl.textContent = isFree ? 'Lifetime allowance' : `${planName} monthly allowance`;

        // Active Slots KPI
        const activeUsed = ent.activeJobsCount || 0;
        const activeMax = ent.maxActiveJobsLimit || (isFree ? 1 : 3);
        const activeMetaEl = document.getElementById('kpi-active-meta');
        if (activeMetaEl) activeMetaEl.textContent = `${activeUsed} of ${activeMax} slots used`;

        // Quota Card
        const qcPlanEl = document.getElementById('ip-qc-plan-name');
        const qcBadgeEl = document.getElementById('ip-qc-badge');
        const qcPostsRatio = document.getElementById('ip-qc-posts-ratio');
        const qcPostsBar = document.getElementById('ip-qc-posts-bar');
        const qcActiveRatio = document.getElementById('ip-qc-active-ratio');
        const qcActiveBar = document.getElementById('ip-qc-active-bar');
        const qcExplanation = document.getElementById('ip-qc-explanation');

        if (qcPlanEl) qcPlanEl.textContent = `${planName} PLAN`;
        if (qcBadgeEl) qcBadgeEl.textContent = isFree ? 'Free Tier' : 'Subscriber';
        if (qcPostsRatio) qcPostsRatio.textContent = `${remaining} / ${totalAllowance}`;
        if (qcPostsBar) {
            const pct = totalAllowance > 0 ? Math.min(100, Math.max(0, Math.round((remaining / totalAllowance) * 100))) : 0;
            qcPostsBar.style.width = `${pct}%`;
        }

        if (qcActiveRatio) qcActiveRatio.textContent = `${activeUsed} / ${activeMax}`;
        if (qcActiveBar) {
            const pctActive = activeMax > 0 ? Math.min(100, Math.max(0, Math.round((activeUsed / activeMax) * 100))) : 0;
            qcActiveBar.style.width = `${pctActive}%`;
        }

        if (qcExplanation) {
            if (isFree) {
                qcExplanation.textContent = 'Free plan includes 1 lifetime post credit and 1 concurrent active job.';
            } else if (planName === 'PREMIUM') {
                qcExplanation.textContent = 'Premium plan includes 5 monthly posts and 3 concurrent active jobs.';
            } else if (planName === 'PRO') {
                qcExplanation.textContent = 'Pro plan includes 10 monthly posts and 7 concurrent active jobs.';
            }
        }
    } catch (err) {
        console.warn('Could not load entitlements on dashboard:', err);
    }
}

async function loadJobStats() {
    try {
        const res = await individualPosterApi.getStats();
        const stats = res && res.data ? res.data : {};

        const totalEl = document.getElementById('kpi-total-jobs');
        const activeEl = document.getElementById('kpi-active-jobs');
        const draftEl = document.getElementById('kpi-draft-jobs');

        const total = stats.TOTAL || stats.totalJobs || 0;
        const active = stats.PUBLISHED || stats.activeJobs || 0;
        const drafts = stats.DRAFT || stats.draftJobs || 0;

        if (totalEl) totalEl.textContent = total;
        if (activeEl) activeEl.textContent = active;
        if (draftEl) draftEl.textContent = drafts;
    } catch (err) {
        console.warn('Could not load individual job stats:', err);
    }
}

async function loadRecentJobs() {
    const tbody = document.getElementById('ip-recent-jobs-tbody');
    if (!tbody) return;

    try {
        const res = await individualPosterApi.getMyJobs(0, 5);
        const data = res && res.data ? res.data : null;
        const jobs = data && Array.isArray(data.content) ? data.content : (Array.isArray(data) ? data : []);

        if (jobs.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="5" class="ip-empty-state">
                        <div class="ip-empty-icon" aria-hidden="true">
                            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        </div>
                        <h3 class="ip-empty-title">No job requisitions created yet</h3>
                        <p class="ip-empty-desc">Create your first job advertisement to attract qualified candidates across HirrApp.</p>
                        <button type="button" class="ip-topbar-post-btn" id="btn-empty-create" style="margin: 0 auto;">
                            + Post Your First Job
                        </button>
                    </td>
                </tr>
            `;

            document.getElementById('btn-empty-create')?.addEventListener('click', openCreateJobWizard);
            return;
        }

        tbody.innerHTML = jobs.map(j => {
            const statusClass = (j.status || 'DRAFT').toLowerCase();
            const createdDate = j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently');
            const loc = [j.location, j.workMode].filter(Boolean).join(' • ') || 'Not specified';

            return `
                <tr>
                    <td>
                        <div style="font-weight:600; color:#0F172A;">${escapeHtml(j.title || 'Untitled Requisition')}</div>
                        <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(j.employmentType || 'Full-time')}</div>
                    </td>
                    <td>
                        <span class="ip-badge ${statusClass}">${escapeHtml(j.status || 'DRAFT')}</span>
                    </td>
                    <td style="color:#475569; font-size:0.8125rem;">${escapeHtml(loc)}</td>
                    <td style="color:#64748B; font-size:0.8125rem;">${escapeHtml(createdDate)}</td>
                    <td>
                        <div class="ip-actions-cell">
                            <button type="button" class="ip-btn-table-action primary" data-action="edit" data-id="${j.id}">
                                Edit
                            </button>
                            <a href="/app/individual-poster/jobs/jobs.html?highlight=${j.id}" class="ip-btn-table-action">
                                Manage
                            </a>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Attach edit listener
        tbody.querySelectorAll('button[data-action="edit"]').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                const job = jobs.find(item => String(item.id) === String(id));
                if (job && jobFormEngine) {
                    jobFormEngine.open(job);
                }
            });
        });

    } catch (err) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" class="ip-empty-state" style="color: #EF4444;">
                    <p>Failed to load recent job posts. Please reload or check your network.</p>
                </td>
            </tr>
        `;
    }
}

function openCreateJobWizard() {
    if (jobFormEngine) {
        jobFormEngine.open();
    } else {
        window.location.href = '/app/individual-poster/jobs/jobs.html?action=create';
    }
}
window.openJobCreationModal = openCreateJobWizard;

function setupDashboardEvents() {
    const createBtn = document.getElementById('ip-dash-create-btn');
    if (createBtn) {
        createBtn.addEventListener('click', openCreateJobWizard);
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
