/**
 * Referral Pipeline Monitoring & Candidate Progress Management (Module 79)
 * Production controller for /app/recruiter/referrals/pipeline.html
 */

import { pipelineApi } from './pipeline.api.js';

// Application State
const state = {
    companyId: null,
    currentPage: 0,
    pageSize: 20,
    totalPages: 1,
    totalElements: 0,
    currentStage: 'ALL',
    searchQuery: '',
    attentionOnly: false,
    selectedSubmissionId: null
};

// DOM Elements
const dom = {};
let untrapPipelineDrawer = null;

document.addEventListener('DOMContentLoaded', () => {
    initDomReferences();
    setupEventListeners();
    loadPipelineData();
});

function initDomReferences() {
    dom.kpiTotal = document.getElementById('kpi-total-referrals');
    dom.kpiReview = document.getElementById('kpi-awaiting-review');
    dom.kpiEvaluation = document.getElementById('kpi-in-evaluation');
    dom.kpiHired = document.getElementById('kpi-hired');
    dom.kpiInactive = document.getElementById('kpi-inactive');
    dom.kpiAttention = document.getElementById('kpi-attention-required');

    dom.badgeAll = document.getElementById('badge-all');
    dom.badgeReview = document.getElementById('badge-review');
    dom.badgeEvaluation = document.getElementById('badge-evaluation');
    dom.badgeHired = document.getElementById('badge-hired');
    dom.badgeInactive = document.getElementById('badge-inactive');
    dom.badgeAttention = document.getElementById('badge-attention');

    dom.stageTabs = document.getElementById('stage-tabs');
    dom.inputSearch = document.getElementById('input-search');
    dom.checkAttentionOnly = document.getElementById('check-attention-only');
    dom.btnClearFilters = document.getElementById('btn-clear-filters');
    dom.btnRefresh = document.getElementById('btn-refresh-pipeline');

    dom.tableBody = document.getElementById('pipeline-tbody');
    dom.pagination = document.getElementById('pipe-pagination');
    dom.pageInfo = document.getElementById('pipe-page-info');
    dom.pageCurrent = document.getElementById('pipe-page-current');
    dom.btnPagePrev = document.getElementById('btn-page-prev');
    dom.btnPageNext = document.getElementById('btn-page-next');

    dom.drawer = document.getElementById('pipe-drawer');
    dom.drawerBackdrop = document.getElementById('pipe-drawer-backdrop');
    dom.btnDrawerClose = document.getElementById('btn-drawer-close');
    dom.drawerCandidateName = document.getElementById('drawer-candidate-name');
    dom.drawerCandidateMeta = document.getElementById('drawer-candidate-meta');
    dom.drawerAttentionAlert = document.getElementById('drawer-attention-alert');
    dom.drawerAttentionText = document.getElementById('drawer-attention-text');

    dom.btnDrawerProfile = document.getElementById('btn-drawer-candidate-profile');
    dom.btnDrawerApp = document.getElementById('btn-drawer-application-details');
    dom.btnDrawerJob = document.getElementById('btn-drawer-job-requisition');

    dom.drawerEmail = document.getElementById('drawer-info-email');
    dom.drawerPhone = document.getElementById('drawer-info-phone');
    dom.drawerReferrer = document.getElementById('drawer-info-referrer');
    dom.drawerCampaign = document.getElementById('drawer-info-campaign');
    dom.drawerJob = document.getElementById('drawer-info-job');
    dom.drawerReferralStage = document.getElementById('drawer-info-referral-stage');
    dom.drawerSubmitted = document.getElementById('drawer-info-submitted');
    dom.drawerEligibility = document.getElementById('drawer-info-eligibility');

    dom.drawerAppSection = document.getElementById('drawer-app-section');
    dom.drawerAppStatus = document.getElementById('drawer-info-app-status');
    dom.drawerRecruiter = document.getElementById('drawer-info-recruiter');
    dom.drawerHm = document.getElementById('drawer-info-hm');
    dom.drawerNextAction = document.getElementById('drawer-info-next-action');
    dom.drawerNextActionDue = document.getElementById('drawer-info-next-action-due');

    dom.drawerNotesSection = document.getElementById('drawer-notes-section');
    dom.drawerNotesText = document.getElementById('drawer-notes-text');
    dom.timelineContainer = document.getElementById('pipe-timeline');
}

function setupEventListeners() {
    // Stage Tabs
    if (dom.stageTabs) {
        dom.stageTabs.addEventListener('click', (e) => {
            const tab = e.target.closest('.rc-tab');
            if (!tab) return;
            const stage = tab.getAttribute('data-stage');
            if (stage && stage !== state.currentStage) {
                state.currentStage = stage;
                state.currentPage = 0;
                dom.stageTabs.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
                tab.classList.add('active');
                loadList();
            }
        });
    }

    // Search Input (Debounced)
    let searchTimeout;
    if (dom.inputSearch) {
        dom.inputSearch.addEventListener('input', (e) => {
            clearTimeout(searchTimeout);
            searchTimeout = setTimeout(() => {
                state.searchQuery = e.target.value.trim();
                state.currentPage = 0;
                loadList();
            }, 300);
        });
    }

    // Attention Only Checkbox
    if (dom.checkAttentionOnly) {
        dom.checkAttentionOnly.addEventListener('change', (e) => {
            state.attentionOnly = e.target.checked;
            state.currentPage = 0;
            loadList();
        });
    }

    // Clear Filters
    if (dom.btnClearFilters) {
        dom.btnClearFilters.addEventListener('click', () => {
            state.searchQuery = '';
            state.attentionOnly = false;
            state.currentStage = 'ALL';
            state.currentPage = 0;
            if (dom.inputSearch) dom.inputSearch.value = '';
            if (dom.checkAttentionOnly) dom.checkAttentionOnly.checked = false;
            if (dom.stageTabs) {
                dom.stageTabs.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
                const allTab = document.getElementById('tab-stage-all');
                if (allTab) allTab.classList.add('active');
            }
            loadList();
        });
    }

    // Refresh Button
    if (dom.btnRefresh) {
        dom.btnRefresh.addEventListener('click', () => {
            loadPipelineData();
        });
    }

    // Pagination
    if (dom.btnPagePrev) {
        dom.btnPagePrev.addEventListener('click', () => {
            if (state.currentPage > 0) {
                state.currentPage--;
                loadList();
            }
        });
    }

    if (dom.btnPageNext) {
        dom.btnPageNext.addEventListener('click', () => {
            if (state.currentPage < state.totalPages - 1) {
                state.currentPage++;
                loadList();
            }
        });
    }

    // Drawer Close
    if (dom.btnDrawerClose) dom.btnDrawerClose.addEventListener('click', closeDrawer);
    if (dom.drawerBackdrop) dom.drawerBackdrop.addEventListener('click', closeDrawer);

    window.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeDrawer();
    });

    // Delegated click for table view buttons
    if (dom.tableBody) {
        dom.tableBody.addEventListener('click', (e) => {
            const btn = e.target.closest('[data-action="view-detail"]');
            if (btn) {
                const subId = btn.getAttribute('data-submission-id');
                if (subId) openDrawer(subId);
            }
        });
    }
}

async function loadPipelineData() {
    await Promise.all([loadSummary(), loadList()]);
}

async function loadSummary() {
    try {
        const summary = await pipelineApi.getPipelineSummary(state.companyId);
        if (!summary) return;

        if (dom.kpiTotal) dom.kpiTotal.textContent = summary.totalReferrals || 0;
        if (dom.kpiReview) dom.kpiReview.textContent = summary.awaitingReviewCount || 0;
        if (dom.kpiEvaluation) dom.kpiEvaluation.textContent = summary.inEvaluationCount || 0;
        if (dom.kpiHired) dom.kpiHired.textContent = summary.hiredCount || 0;
        if (dom.kpiInactive) dom.kpiInactive.textContent = summary.terminalInactiveCount || 0;
        if (dom.kpiAttention) dom.kpiAttention.textContent = summary.attentionRequiredCount || 0;

        if (dom.badgeAll) dom.badgeAll.textContent = summary.totalReferrals || 0;
        if (dom.badgeReview) dom.badgeReview.textContent = summary.awaitingReviewCount || 0;
        if (dom.badgeEvaluation) dom.badgeEvaluation.textContent = summary.inEvaluationCount || 0;
        if (dom.badgeHired) dom.badgeHired.textContent = summary.hiredCount || 0;
        if (dom.badgeInactive) dom.badgeInactive.textContent = summary.terminalInactiveCount || 0;
        if (dom.badgeAttention) dom.badgeAttention.textContent = summary.attentionRequiredCount || 0;
    } catch (err) {
        console.error('Error loading pipeline summary:', err);
    }
}

async function loadList() {
    if (!dom.tableBody) return;
    dom.tableBody.innerHTML = `
        <tr>
            <td colspan="9" style="text-align: center; padding: 48px; color: #6B7280;">
                Loading referrals...
            </td>
        </tr>
    `;

    try {
        const pageData = await pipelineApi.listPipeline({
            companyId: state.companyId,
            search: state.searchQuery,
            stage: state.currentStage,
            attentionOnly: state.attentionOnly,
            page: state.currentPage,
            size: state.pageSize,
            sortBy: 'submittedAt',
            direction: 'DESC'
        });

        const items = pageData.content || [];
        state.totalPages = pageData.totalPages || 1;
        state.totalElements = pageData.totalElements || 0;

        renderTable(items);
        renderPagination();
    } catch (err) {
        console.error('Error loading pipeline list:', err);
        dom.tableBody.innerHTML = `
            <tr>
                <td colspan="9" style="text-align: center; padding: 48px; color: #DC2626;">
                    Failed to load referrals: ${escapeHtml(err.message)}
                </td>
            </tr>
        `;
    }
}

function renderTable(items) {
    if (!dom.tableBody) return;

    if (items.length === 0) {
        dom.tableBody.innerHTML = `
            <tr>
                <td colspan="9" style="text-align: center; padding: 64px 24px; color: #6B7280;">
                    <div style="font-size: 15px; font-weight: 600; color: #374151; margin-bottom: 4px;">No referred candidates found</div>
                    <div style="font-size: 13px;">Try adjusting your search query, filter criteria, or selected stage tab.</div>
                </td>
            </tr>
        `;
        return;
    }

    dom.tableBody.innerHTML = items.map(item => {
        const candidateName = escapeHtml(item.candidateName || 'Unknown');
        const candidateEmail = escapeHtml(item.candidateEmail || '—');
        const candidatePhone = escapeHtml(item.candidatePhone || '');

        const jobTitle = escapeHtml(item.jobTitle || 'Job #' + item.jobId);
        const campaignName = escapeHtml(item.campaignName || 'Campaign #' + item.campaignId);
        const referrerName = escapeHtml(item.referrerName || 'Referrer #' + item.referrerUserId);

        const referralStageBadge = getReferralStageBadge(item.lifecycleStatus, item.referralStageLabel);
        const appStageBadge = getAppStageBadge(item.applicationStatus, item.applicationStageLabel);

        const lastUpdateStr = formatDateTime(item.latestUpdateAt || item.submittedAt);

        let attentionBadge = '<span style="color: #9CA3AF; font-size: 12px;">—</span>';
        if (item.attentionRequired) {
            const reason = escapeHtml(item.attentionReason || 'Attention Required');
            attentionBadge = `<span class="pipe-badge pipe-badge-attention" title="${reason}">⚠️ ${reason}</span>`;
        }

        return `
            <tr>
                <td>
                    <div class="candidate-cell-name">
                        ${candidateName}
                    </div>
                    <div class="candidate-cell-sub">${candidateEmail}${candidatePhone ? ' • ' + candidatePhone : ''}</div>
                </td>
                <td>
                    <span style="font-family: monospace; font-size: 12px; font-weight: 600; color: #4B5563;">#${item.submissionId}</span>
                </td>
                <td>
                    <div style="font-weight: 500; color: #111827;">${jobTitle}</div>
                    <div style="font-size: 12px; color: #6B7280;">${campaignName}</div>
                </td>
                <td>
                    <div style="font-weight: 500; color: #374151;">${referrerName}</div>
                </td>
                <td>
                    ${referralStageBadge}
                </td>
                <td>
                    ${appStageBadge}
                </td>
                <td style="font-size: 12px; color: #6B7280; white-space: nowrap;">
                    ${lastUpdateStr}
                </td>
                <td>
                    ${attentionBadge}
                </td>
                <td>
                    <button class="rc-btn-sm rc-btn-secondary" data-action="view-detail" data-submission-id="${item.submissionId}">
                        View Details
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPagination() {
    if (!dom.pagination) return;
    if (state.totalElements <= state.pageSize) {
        dom.pagination.style.display = 'none';
        return;
    }

    dom.pagination.style.display = 'flex';
    const start = state.currentPage * state.pageSize + 1;
    const end = Math.min((state.currentPage + 1) * state.pageSize, state.totalElements);

    if (dom.pageInfo) dom.pageInfo.textContent = `Showing ${start}–${end} of ${state.totalElements}`;
    if (dom.pageCurrent) dom.pageCurrent.textContent = (state.currentPage + 1);

    if (dom.btnPagePrev) dom.btnPagePrev.disabled = state.currentPage === 0;
    if (dom.btnPageNext) dom.btnPageNext.disabled = state.currentPage >= state.totalPages - 1;
}

async function openDrawer(submissionId) {
    state.selectedSubmissionId = submissionId;
    if (dom.drawer && dom.drawerBackdrop) {
        dom.drawerBackdrop.classList.add('open');
        dom.drawer.classList.add('open');
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapPipelineDrawer) untrapPipelineDrawer();
            untrapPipelineDrawer = window.ReferralI18n.trapFocus(dom.drawer, closeDrawer);
        }
    }

    // Reset drawer state
    if (dom.drawerCandidateName) dom.drawerCandidateName.textContent = 'Loading details...';
    if (dom.drawerCandidateMeta) dom.drawerCandidateMeta.textContent = 'Submission #' + submissionId;
    if (dom.drawerAttentionAlert) dom.drawerAttentionAlert.style.display = 'none';
    if (dom.timelineContainer) {
        dom.timelineContainer.innerHTML = '<div style="color: #6B7280; font-size: 13px;">Loading progress history...</div>';
    }

    try {
        const detail = await pipelineApi.getPipelineDetail(submissionId, state.companyId);
        renderDrawerDetail(detail);
    } catch (err) {
        console.error('Error fetching detail:', err);
        if (dom.drawerCandidateName) dom.drawerCandidateName.textContent = 'Error';
        if (dom.timelineContainer) {
            dom.timelineContainer.innerHTML = `<div style="color: #DC2626; font-size: 13px;">Failed to load detail: ${escapeHtml(err.message)}</div>`;
        }
    }
}

function renderDrawerDetail(detail) {
    if (!detail || !detail.referral) return;
    const ref = detail.referral;

    // Header
    if (dom.drawerCandidateName) dom.drawerCandidateName.textContent = ref.candidateName || 'Candidate';
    if (dom.drawerCandidateMeta) dom.drawerCandidateMeta.textContent = `Referral #${ref.submissionId} • ${ref.referralStageLabel}`;

    // Attention Banner
    if (ref.attentionRequired && dom.drawerAttentionAlert && dom.drawerAttentionText) {
        dom.drawerAttentionAlert.style.display = 'block';
        dom.drawerAttentionText.textContent = `⚠️ Attention Required: ${ref.attentionReason}`;
    } else if (dom.drawerAttentionAlert) {
        dom.drawerAttentionAlert.style.display = 'none';
    }

    // Deep Action Links
    if (dom.btnDrawerProfile) {
        const candidateParam = ref.candidateUserId || ref.submissionId;
        dom.btnDrawerProfile.href = `/app/recruiter/candidate-profile/candidate-profile.html?id=${encodeURIComponent(candidateParam)}`;
    }
    if (dom.btnDrawerApp) {
        if (ref.jobApplicationId) {
            dom.btnDrawerApp.style.display = 'inline-flex';
            dom.btnDrawerApp.href = `/app/recruiter/application-details/application-details.html?id=${encodeURIComponent(ref.jobApplicationId)}`;
        } else {
            dom.btnDrawerApp.style.display = 'none';
        }
    }
    if (dom.btnDrawerJob) {
        dom.btnDrawerJob.href = `/app/recruiter/job-details/job-details.html?id=${encodeURIComponent(ref.jobId)}`;
    }

    // Referral Information
    if (dom.drawerEmail) dom.drawerEmail.textContent = ref.candidateEmail || '—';
    if (dom.drawerPhone) dom.drawerPhone.textContent = ref.candidatePhone || '—';
    if (dom.drawerReferrer) dom.drawerReferrer.textContent = ref.referrerName + (ref.referrerEmail ? ` (${ref.referrerEmail})` : '');
    if (dom.drawerCampaign) dom.drawerCampaign.textContent = ref.campaignName + (ref.campaignCode ? ` [${ref.campaignCode}]` : '');
    if (dom.drawerJob) dom.drawerJob.textContent = ref.jobTitle;
    if (dom.drawerReferralStage) dom.drawerReferralStage.textContent = ref.referralStageLabel;
    if (dom.drawerSubmitted) dom.drawerSubmitted.textContent = formatDateTime(ref.submittedAt);
    if (dom.drawerEligibility) dom.drawerEligibility.textContent = ref.eligibilityStatus || 'ELIGIBLE';

    // Application Linkage
    if (ref.jobApplicationId && dom.drawerAppSection) {
        dom.drawerAppSection.style.display = 'block';
        if (dom.drawerAppStatus) dom.drawerAppStatus.textContent = ref.applicationStageLabel || '—';
        if (dom.drawerRecruiter) dom.drawerRecruiter.textContent = detail.assignedRecruiterName || 'Unassigned';
        if (dom.drawerHm) dom.drawerHm.textContent = detail.assignedHiringManagerName || 'Unassigned';
        if (dom.drawerNextAction) dom.drawerNextAction.textContent = detail.nextAction || 'None scheduled';
        if (dom.drawerNextActionDue) dom.drawerNextActionDue.textContent = detail.nextActionDueAt ? formatDateTime(detail.nextActionDueAt) : '—';
    } else if (dom.drawerAppSection) {
        dom.drawerAppSection.style.display = 'none';
    }

    // Notes or Disqualification
    if (dom.drawerNotesSection && dom.drawerNotesText) {
        let notesContent = '';
        if (ref.disqualificationReason) {
            notesContent += `<strong>Disqualification Reason:</strong> ${escapeHtml(ref.disqualificationReason)}<br>`;
        }
        if (detail.notes) {
            notesContent += `<strong>Notes:</strong> ${escapeHtml(detail.notes)}`;
        }
        if (notesContent) {
            dom.drawerNotesSection.style.display = 'block';
            dom.drawerNotesText.innerHTML = notesContent;
        } else {
            dom.drawerNotesSection.style.display = 'none';
        }
    }

    // Authoritative Timeline
    renderTimeline(detail.timeline || []);
}

function renderTimeline(events) {
    if (!dom.timelineContainer) return;
    if (!events || events.length === 0) {
        dom.timelineContainer.innerHTML = '<div style="color: #6B7280; font-size: 13px;">No events recorded in timeline.</div>';
        return;
    }

    dom.timelineContainer.innerHTML = events.map(ev => {
        const isApp = ev.sourceType === 'APPLICATION';
        const dotClass = isApp ? 'app-dot' : '';
        const badgeSource = isApp ? '<span style="background: #EDE9FE; color: #6D28D9; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 600;">APPLICATION</span>'
                                  : '<span style="background: #DBEAFE; color: #1D4ED8; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 600;">REFERRAL</span>';

        const actorInfo = ev.actorName ? `${escapeHtml(ev.actorName)} (${escapeHtml(ev.actorRole || 'Actor')})`
                                       : escapeHtml(ev.actorRole || 'SYSTEM');

        return `
            <div class="pipe-timeline-item">
                <div class="pipe-timeline-dot ${dotClass}"></div>
                <div class="pipe-timeline-header">
                    <span class="pipe-timeline-title">${escapeHtml(ev.title)}</span>
                    <span class="pipe-timeline-time">${formatDateTime(ev.occurredAt)}</span>
                </div>
                <div class="pipe-timeline-desc">${escapeHtml(ev.description || '')}</div>
                <div class="pipe-timeline-meta">
                    ${badgeSource}
                    <span>• by ${actorInfo}</span>
                </div>
            </div>
        `;
    }).join('');
}

function closeDrawer() {
    if (untrapPipelineDrawer) {
        untrapPipelineDrawer();
        untrapPipelineDrawer = null;
    }
    if (dom.drawer && dom.drawerBackdrop) {
        dom.drawer.classList.remove('open');
        dom.drawerBackdrop.classList.remove('open');
    }
    state.selectedSubmissionId = null;
}

// Badge Helpers
function getReferralStageBadge(status, label) {
    if (!status) return `<span class="stage-badge">${escapeHtml(label || 'Unknown')}</span>`;
    switch (status) {
        case 'SUBMITTED':
            return `<span class="stage-badge stage-submitted">${escapeHtml(label || 'Submitted')}</span>`;
        case 'PENDING_CANDIDATE_ACTION':
            return `<span class="stage-badge stage-candidate">${escapeHtml(label || 'Pending Candidate')}</span>`;
        case 'CANDIDATE_ACCEPTED':
        case 'ELIGIBLE':
            return `<span class="stage-badge stage-accepted">${escapeHtml(label || 'Eligible')}</span>`;
        case 'APPLICATION_LINKED':
        case 'IN_RECRUITMENT':
            return `<span class="stage-badge stage-evaluation">${escapeHtml(label || 'In Recruitment')}</span>`;
        case 'REQUIRES_REVIEW':
            return `<span class="stage-badge stage-requires-review">⚠️ ${escapeHtml(label || 'Needs Review')}</span>`;
        case 'COMPLETED':
            return `<span class="stage-badge stage-hired">✓ ${escapeHtml(label || 'Completed')}</span>`;
        case 'DISQUALIFIED':
        case 'EXPIRED':
        case 'CANCELLED':
            return `<span class="stage-badge stage-terminal">${escapeHtml(label || status)}</span>`;
        default:
            return `<span class="stage-badge">${escapeHtml(label || status)}</span>`;
    }
}

function getAppStageBadge(status, label) {
    if (!status) {
        return `<span style="font-size: 12px; color: #9CA3AF;">Not Applied</span>`;
    }
    switch (status) {
        case 'APPLIED':
        case 'SCREENING':
            return `<span class="stage-badge stage-submitted">${escapeHtml(label || status)}</span>`;
        case 'SHORTLISTED':
        case 'INTERVIEW':
            return `<span class="stage-badge stage-evaluation">${escapeHtml(label || status)}</span>`;
        case 'OFFER':
            return `<span class="stage-badge stage-candidate">${escapeHtml(label || status)}</span>`;
        case 'HIRED':
            return `<span class="stage-badge stage-hired">🎉 ${escapeHtml(label || status)}</span>`;
        case 'REJECTED':
        case 'WITHDRAWN':
            return `<span class="stage-badge stage-terminal">${escapeHtml(label || status)}</span>`;
        default:
            return `<span class="stage-badge">${escapeHtml(label || status)}</span>`;
    }
}

function formatDateTime(isoString) {
    if (!isoString) return '—';
    try {
        const date = new Date(isoString);
        if (isNaN(date.getTime())) return isoString;
        return date.toLocaleDateString('en-US', {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
            hour: 'numeric',
            minute: '2-digit',
            hour12: true
        });
    } catch {
        return isoString;
    }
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

