/**
 * HirrApp Module 80 — Post-Incident Reviews, Root Cause Reports & Preventive Action Management
 * Dashboard Interaction Controller
 */

import { PostIncidentReviewApi } from './dashboard.api.js';

const state = {
    activeTab: 'all-reviews',
    activeSubtab: 'overview',
    selectedReview: null,
    selectedActionId: null,
    reviews: [],
    actions: [],
    metrics: {},
    currentRole: 'ROLE_SUPPORT_MANAGER'
};

document.addEventListener('DOMContentLoaded', () => {
    initEventListeners();
    loadDashboard();
});

function initEventListeners() {
    // Role switcher
    const roleSelector = document.getElementById('role-selector');
    if (roleSelector) {
        roleSelector.addEventListener('change', (e) => {
            state.currentRole = e.target.value;
            applyRolePermissions();
        });
    }

    // Tabs
    document.querySelectorAll('.tab-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
            e.currentTarget.classList.add('active');
            state.activeTab = e.currentTarget.dataset.tab;
            handleTabSwitch(state.activeTab);
        });
    });

    // Drawer subtabs
    document.querySelectorAll('.drawer-subtab').forEach(subtab => {
        subtab.addEventListener('click', (e) => {
            document.querySelectorAll('.drawer-subtab').forEach(s => s.classList.remove('active'));
            document.querySelectorAll('.subtab-content').forEach(c => c.style.display = 'none');

            e.currentTarget.classList.add('active');
            const target = e.currentTarget.dataset.subtab;
            state.activeSubtab = target;
            const contentEl = document.getElementById(`content-${target}`);
            if (contentEl) contentEl.style.display = 'block';

            if (state.selectedReview) {
                loadSubtabContent(target, state.selectedReview.id);
            }
        });
    });

    // Drawer close
    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    const drawerBackdrop = document.getElementById('drawer-backdrop');
    if (btnCloseDrawer) btnCloseDrawer.addEventListener('click', closeDrawer);
    if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

    // Filters
    const searchInput = document.getElementById('search-input');
    const filterStatus = document.getElementById('filter-status');
    const filterSeverity = document.getElementById('filter-severity');
    const btnRefresh = document.getElementById('btn-refresh');

    if (searchInput) searchInput.addEventListener('input', debounce(filterData, 300));
    if (filterStatus) filterStatus.addEventListener('change', filterData);
    if (filterSeverity) filterSeverity.addEventListener('change', filterData);
    if (btnRefresh) btnRefresh.addEventListener('click', loadDashboard);

    // Modal Triggers
    const btnCreateReview = document.getElementById('btn-create-review');
    if (btnCreateReview) {
        btnCreateReview.addEventListener('click', () => openModal('modal-create-review'));
    }

    const btnAddFinding = document.getElementById('btn-add-finding');
    if (btnAddFinding) {
        btnAddFinding.addEventListener('click', () => openModal('modal-create-finding'));
    }

    const btnAddTimelineAnnotation = document.getElementById('btn-add-timeline-annotation');
    if (btnAddTimelineAnnotation) {
        btnAddTimelineAnnotation.addEventListener('click', () => {
            const tsInput = document.getElementById('annotation-timestamp');
            if (tsInput) tsInput.value = new Date().toISOString().slice(0, 16);
            openModal('modal-add-annotation');
        });
    }

    const btnAddAction = document.getElementById('btn-add-action');
    if (btnAddAction) {
        btnAddAction.addEventListener('click', () => openModal('modal-create-action'));
    }

    // Modal close buttons
    document.querySelectorAll('.close-modal').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const modal = e.currentTarget.closest('.modal-overlay');
            if (modal) modal.classList.remove('open');
        });
    });

    // Modal Form Submissions
    setupFormSubmissions();

    // Report Actions
    const btnSaveReportDraft = document.getElementById('btn-save-report-draft');
    if (btnSaveReportDraft) btnSaveReportDraft.addEventListener('click', handleSaveReportDraft);

    const btnSubmitReport = document.getElementById('btn-submit-report');
    if (btnSubmitReport) btnSubmitReport.addEventListener('click', handleSubmitReport);

    const btnApproveReport = document.getElementById('btn-approve-report');
    if (btnApproveReport) btnApproveReport.addEventListener('click', () => openModal('modal-report-approval'));

    // Approval Decision change
    const approvalDecisionSelect = document.getElementById('approval-decision-select');
    if (approvalDecisionSelect) {
        approvalDecisionSelect.addEventListener('change', (e) => {
            const groupRejection = document.getElementById('group-rejection-reason');
            if (groupRejection) {
                groupRejection.style.display = (e.target.value === 'REJECT') ? 'block' : 'none';
            }
        });
    }

    // Verify Action Requires Rework checkbox
    const chkVerifyRework = document.getElementById('verify-requires-rework');
    if (chkVerifyRework) {
        chkVerifyRework.addEventListener('change', (e) => {
            const groupRework = document.getElementById('group-rework-guidance');
            if (groupRework) {
                groupRework.style.display = e.target.checked ? 'block' : 'none';
            }
        });
    }

    // Review Closure Button
    const btnCloseReview = document.getElementById('btn-close-review');
    if (btnCloseReview) {
        btnCloseReview.addEventListener('click', handleCloseReview);
    }
}

async function loadDashboard() {
    try {
        await Promise.all([loadMetrics(), loadReviews()]);
        applyRolePermissions();
    } catch (err) {
        console.error('Error loading PIR dashboard:', err);
    }
}

async function loadMetrics() {
    try {
        const metrics = await PostIncidentReviewApi.fetchWorkspaceMetrics();
        state.metrics = metrics || {};

        setText('kpi-total-reviews', metrics.totalReviews || 0);
        setText('kpi-active-reviews', metrics.activeReviews || 0);
        setText('kpi-pending-approval', metrics.reviewsPendingApproval || 0);
        setText('kpi-completed-reviews', metrics.completedReviews || 0);
        setText('kpi-total-root-causes', metrics.totalRootCauses || 0);
        setText('kpi-open-actions', metrics.openActions || 0);
        setText('kpi-overdue-actions', metrics.overdueActions || 0);
        setText('kpi-action-effectiveness', `${metrics.actionEffectivenessRatePercent || 0}%`);
    } catch (err) {
        console.warn('Failed to load metrics:', err);
    }
}

async function loadReviews() {
    try {
        const data = await PostIncidentReviewApi.fetchReviews({ size: 100 });
        state.reviews = (data && data.content) ? data.content : (Array.isArray(data) ? data : []);
        renderReviewsTable(state.reviews);
    } catch (err) {
        console.error('Failed to load reviews:', err);
    }
}

async function loadActions() {
    try {
        const data = await PostIncidentReviewApi.fetchAllActions({ size: 100 });
        state.actions = (data && data.content) ? data.content : (Array.isArray(data) ? data : []);
        renderActionsTable(state.actions);
    } catch (err) {
        console.error('Failed to load actions:', err);
    }
}

function handleTabSwitch(tabName) {
    const reviewsContainer = document.getElementById('container-reviews-table');
    const actionsContainer = document.getElementById('container-actions-table');

    if (tabName === 'all-capas' || tabName === 'overdue-capas') {
        if (reviewsContainer) reviewsContainer.style.display = 'none';
        if (actionsContainer) actionsContainer.style.display = 'block';

        loadActions().then(() => {
            if (tabName === 'overdue-capas') {
                const overdue = state.actions.filter(a => a.isOverdue);
                renderActionsTable(overdue);
            }
        });
    } else {
        if (reviewsContainer) reviewsContainer.style.display = 'block';
        if (actionsContainer) actionsContainer.style.display = 'none';

        let filtered = state.reviews;
        if (tabName === 'active-investigations') {
            filtered = state.reviews.filter(r => r.status === 'INITIATED' || r.status === 'INVESTIGATING');
        } else if (tabName === 'report-drafts') {
            filtered = state.reviews.filter(r => r.status === 'REPORT_DRAFT');
        } else if (tabName === 'awaiting-approval') {
            filtered = state.reviews.filter(r => r.status === 'PENDING_APPROVAL');
        } else if (tabName === 'capa-in-progress') {
            filtered = state.reviews.filter(r => r.status === 'ACTIONS_IN_PROGRESS' || r.status === 'APPROVED');
        } else if (tabName === 'completed-reviews') {
            filtered = state.reviews.filter(r => r.status === 'COMPLETED');
        }
        renderReviewsTable(filtered);
    }
}

function renderReviewsTable(reviews) {
    const tbody = document.getElementById('reviews-tbody');
    if (!tbody) return;

    if (!reviews || reviews.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" class="empty-state">No post-incident reviews found for the selected view.</td></tr>`;
        return;
    }

    tbody.innerHTML = reviews.map(r => {
        const sevClass = r.severitySnapshot === 'P1' ? 'badge-p1' : (r.severitySnapshot === 'P2' ? 'badge-p2' : 'badge-p3');
        const statusBadge = getStatusBadge(r.status);
        const targetDate = r.targetCompletionDate ? new Date(r.targetCompletionDate).toLocaleDateString() : '-';

        return `
            <tr data-review-id="${r.id}">
                <td style="font-family: var(--font-mono); font-weight: 600; color: var(--accent-cyan);">${escapeHtml(r.reviewReference)}</td>
                <td><span class="badge badge-medium">${escapeHtml(r.incidentReference)}</span></td>
                <td><span class="badge ${sevClass}">${escapeHtml(r.severitySnapshot || 'P2')}</span></td>
                <td><strong style="cursor: pointer;" onclick="window.openReviewDrawer(${r.id})">${escapeHtml(r.title)}</strong></td>
                <td>${escapeHtml(r.reviewLeadName || 'Unassigned')}</td>
                <td>${targetDate}</td>
                <td>${statusBadge}</td>
                <td>${r.openActionCount || 0} open / ${r.actionCount || 0} total</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.openReviewDrawer(${r.id})">Open Review</button>
                </td>
            </tr>
        `;
    }).join('');
}

function renderActionsTable(actions) {
    const tbody = document.getElementById('actions-tbody');
    if (!tbody) return;

    if (!actions || actions.length === 0) {
        tbody.innerHTML = `<tr><td colspan="10" class="empty-state">No corrective/preventive actions found.</td></tr>`;
        return;
    }

    tbody.innerHTML = actions.map(a => {
        const priClass = a.priority === 'CRITICAL' ? 'badge-critical' : (a.priority === 'HIGH' ? 'badge-high' : 'badge-medium');
        const dueDate = a.dueDate ? new Date(a.dueDate).toLocaleDateString() : '-';
        const overdueBadge = a.isOverdue ? `<span class="badge badge-overdue">OVERDUE</span>` : '';

        return `
            <tr data-action-id="${a.id}">
                <td style="font-family: var(--font-mono); font-weight: 600; color: var(--accent-purple);">${escapeHtml(a.actionReference)}</td>
                <td><span class="badge badge-low">Review #${a.reviewId}</span></td>
                <td><span class="badge badge-medium">${escapeHtml(a.actionType)}</span></td>
                <td><strong>${escapeHtml(a.title)}</strong></td>
                <td><span class="badge ${priClass}">${escapeHtml(a.priority)}</span></td>
                <td>${escapeHtml(a.ownerName || 'Unassigned')}</td>
                <td>${dueDate} ${overdueBadge}</td>
                <td>${getActionStatusBadge(a.status)}</td>
                <td>${getEffectivenessBadge(a.effectiveness)}</td>
                <td>
                    ${a.status === 'IN_PROGRESS' || a.status === 'REWORK_REQUIRED' ?
                        `<button class="btn btn-secondary btn-sm" onclick="window.openSubmitVerificationModal(${a.id})">Submit</button>` : ''}
                    ${a.status === 'COMPLETED_PENDING_VERIFICATION' ?
                        `<button class="btn btn-success btn-sm" onclick="window.openVerifyActionModal(${a.id}, '${escapeHtml(a.ownerUserId || '')}')">Verify</button>` : ''}
                </td>
            </tr>
        `;
    }).join('');
}

window.openReviewDrawer = async function(reviewId) {
    try {
        const review = await PostIncidentReviewApi.fetchReviewById(reviewId);
        state.selectedReview = review;

        setText('drawer-review-ref', review.reviewReference);
        setText('drawer-incident-ref', review.incidentReference);
        setText('drawer-review-title', review.title);

        const statusBadge = document.getElementById('drawer-status-badge');
        if (statusBadge) {
            statusBadge.textContent = review.status;
            statusBadge.className = `badge badge-${review.status.toLowerCase()}`;
        }

        // Overview tab fields
        setText('detail-lead-name', review.reviewLeadName || 'Unassigned');
        setText('detail-lead-email', review.reviewLeadEmail || '-');
        setText('detail-target-date', review.targetCompletionDate ? new Date(review.targetCompletionDate).toLocaleString() : '-');
        setText('detail-severity-snapshot', `Incident Severity: ${review.severitySnapshot || 'P2'}`);
        setText('detail-summary', review.summary || 'No summary provided.');
        setText('detail-scope', review.scopeDescription || 'No explicit scope defined.');
        setText('detail-meeting-scheduled', review.meetingScheduledAt ? new Date(review.meetingScheduledAt).toLocaleString() : 'Not scheduled');
        setText('detail-meeting-conducted', review.meetingConductedAt ? new Date(review.meetingConductedAt).toLocaleString() : 'Not conducted');
        setText('detail-meeting-notes', review.meetingNotes || 'None');

        // Evaluate closure gate
        await evaluateClosureGate(reviewId);

        // Open drawer
        const drawer = document.getElementById('drawer-review');
        const backdrop = document.getElementById('drawer-backdrop');
        if (drawer) drawer.classList.add('open');
        if (backdrop) backdrop.classList.add('open');

        // Load active subtab
        loadSubtabContent(state.activeSubtab, reviewId);
    } catch (err) {
        console.error('Failed to open review drawer:', err);
    }
};

function closeDrawer() {
    const drawer = document.getElementById('drawer-review');
    const backdrop = document.getElementById('drawer-backdrop');
    if (drawer) drawer.classList.remove('open');
    if (backdrop) backdrop.classList.remove('open');
    state.selectedReview = null;
}

async function loadSubtabContent(subtab, reviewId) {
    if (subtab === 'timeline') {
        loadTimeline(reviewId);
    } else if (subtab === 'findings') {
        loadFindings(reviewId);
    } else if (subtab === 'report') {
        loadReport(reviewId);
    } else if (subtab === 'actions') {
        loadReviewActions(reviewId);
    } else if (subtab === 'audit') {
        loadParticipantsAndAudit(reviewId);
    }
}

async function loadTimeline(reviewId) {
    const container = document.getElementById('timeline-container');
    if (!container) return;
    try {
        const items = await PostIncidentReviewApi.fetchTimeline(reviewId);
        if (!items || items.length === 0) {
            container.innerHTML = `<div class="empty-state">No timeline events or annotations recorded.</div>`;
            return;
        }

        container.innerHTML = items.map(item => {
            const isMilestone = item.isMilestone ? 'milestone' : '';
            const isFact = item.annotationType === 'SYSTEM_FACT' ? 'fact' : 'observation';
            const timeStr = item.timestamp ? new Date(item.timestamp).toLocaleString() : '';

            return `
                <div class="timeline-entry">
                    <div class="timeline-dot ${isFact} ${isMilestone}"></div>
                    <div class="timeline-card">
                        <div class="timeline-meta">
                            <span><strong>${escapeHtml(item.annotationType)}</strong> &bull; ${escapeHtml(item.eventSource)}</span>
                            <span>${timeStr}</span>
                        </div>
                        <h4 style="font-size: 0.9rem; color: var(--text-primary); margin-bottom: 4px;">${escapeHtml(item.title)}</h4>
                        <p style="font-size: 0.825rem; color: var(--text-secondary);">${escapeHtml(item.description || '')}</p>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        console.error('Failed to load timeline:', err);
    }
}

async function loadFindings(reviewId) {
    const list = document.getElementById('findings-list');
    if (!list) return;
    try {
        const findings = await PostIncidentReviewApi.fetchFindings(reviewId);
        if (!findings || findings.length === 0) {
            list.innerHTML = `<div class="empty-state">No root causes or contributing factors documented.</div>`;
            return;
        }

        list.innerHTML = findings.map(f => {
            const primaryBadge = f.isPrimaryRootCause ? `<span class="badge badge-critical" style="margin-left: 6px;">PRIMARY ROOT CAUSE</span>` : '';
            return `
                <div style="background: var(--bg-card); border: 1px solid var(--border-color); border-radius: var(--radius-sm); padding: 14px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                        <div>
                            <span style="font-family: var(--font-mono); font-weight: 700; color: var(--accent-purple);">${escapeHtml(f.findingReference)}</span>
                            <span class="badge badge-medium" style="margin-left: 6px;">${escapeHtml(f.findingType)}</span>
                            <span class="badge badge-low" style="margin-left: 6px;">${escapeHtml(f.category)}</span>
                            ${primaryBadge}
                        </div>
                        <span style="font-size: 0.75rem; color: var(--text-muted);">${escapeHtml(f.confidenceLevel)}</span>
                    </div>
                    <h4 style="font-size: 0.95rem; margin-bottom: 6px;">${escapeHtml(f.description)}</h4>
                    <p style="font-size: 0.85rem; color: var(--text-secondary); margin-bottom: 8px;">${escapeHtml(f.detailedExplanation || '')}</p>
                    <div style="font-size: 0.775rem; color: var(--text-muted);">
                        ${f.associatedActionCount || 0} associated CAPAs
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        console.error('Failed to load findings:', err);
    }
}

async function loadReport(reviewId) {
    try {
        const report = await PostIncidentReviewApi.fetchLatestReport(reviewId);
        if (!report) return;

        setText('report-version-badge', `Version ${report.versionNumber} (${report.status})`);
        setText('report-approval-status', report.approvedAt ? `Approved by ${report.approvedByUserId} on ${new Date(report.approvedAt).toLocaleDateString()}` : `Authored by ${report.authoredByUserId || 'Reviewer'}`);

        setValue('report-title-input', report.reportTitle || '');
        setValue('report-exec-summary', report.executiveSummary || '');
        setValue('report-incident-overview', report.incidentOverview || '');
        setValue('report-root-cause-analysis', report.rootCauseAnalysis || '');
        setValue('report-impact-summary', report.impactSummary || '');
        setValue('report-response-evaluation', report.responseEvaluation || '');
        setValue('report-what-went-well', report.whatWentWell || '');
        setValue('report-what-went-wrong', report.whatWentWrong || '');
        setValue('report-where-lucky', report.whereWeGotLucky || '');
        setValue('report-lessons-learned', report.lessonsLearned || '');
    } catch (err) {
        console.warn('No existing report version found:', err);
    }
}

async function loadReviewActions(reviewId) {
    const list = document.getElementById('review-actions-list');
    if (!list) return;
    try {
        const actions = await PostIncidentReviewApi.fetchActionsForReview(reviewId);
        if (!actions || actions.length === 0) {
            list.innerHTML = `<div class="empty-state">No corrective actions logged for this review yet.</div>`;
            return;
        }

        list.innerHTML = actions.map(a => {
            const priBadge = a.priority === 'CRITICAL' ? 'badge-critical' : 'badge-medium';
            const mandatoryBadge = a.isMandatoryForReviewClosure ? `<span class="badge badge-p1" style="font-size: 0.7rem;">MANDATORY CLOSURE GATE</span>` : '';

            return `
                <div style="background: var(--bg-card); border: 1px solid var(--border-color); border-radius: var(--radius-sm); padding: 14px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                        <div>
                            <span style="font-family: var(--font-mono); font-weight: 700; color: var(--accent-purple);">${escapeHtml(a.actionReference)}</span>
                            <span class="badge ${priBadge}" style="margin-left: 6px;">${escapeHtml(a.priority)}</span>
                            <span class="badge badge-medium" style="margin-left: 6px;">${escapeHtml(a.actionType)}</span>
                            ${mandatoryBadge}
                        </div>
                        <div>
                            ${getActionStatusBadge(a.status)}
                            ${getEffectivenessBadge(a.effectiveness)}
                        </div>
                    </div>
                    <h4 style="font-size: 0.95rem; margin-bottom: 4px;">${escapeHtml(a.title)}</h4>
                    <p style="font-size: 0.85rem; color: var(--text-secondary); margin-bottom: 8px;">${escapeHtml(a.description || '')}</p>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 0.8rem; color: var(--text-muted);">
                        <span>Owner: <strong>${escapeHtml(a.ownerName || 'Unassigned')}</strong> (${escapeHtml(a.targetDepartment || 'General')})</span>
                        <div style="display: flex; gap: 8px;">
                            ${a.status === 'IN_PROGRESS' || a.status === 'REWORK_REQUIRED' ?
                                `<button class="btn btn-secondary btn-sm" onclick="window.openSubmitVerificationModal(${a.id})">Submit for Verification</button>` : ''}
                            ${a.status === 'COMPLETED_PENDING_VERIFICATION' ?
                                `<button class="btn btn-success btn-sm" onclick="window.openVerifyActionModal(${a.id}, '${escapeHtml(a.ownerUserId || '')}')">Verify Action</button>` : ''}
                        </div>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        console.error('Failed to load review actions:', err);
    }
}

async function loadParticipantsAndAudit(reviewId) {
    const pList = document.getElementById('participants-list');
    const aList = document.getElementById('audit-trail-list');

    try {
        const [participants, auditLogs] = await Promise.all([
            PostIncidentReviewApi.fetchParticipants(reviewId),
            PostIncidentReviewApi.fetchAuditLogs(reviewId)
        ]);

        if (pList) {
            pList.innerHTML = (!participants || participants.length === 0) ?
                `<div class="empty-state">No participants added.</div>` :
                participants.map(p => `
                    <div style="background: var(--bg-card); padding: 8px 12px; border-radius: var(--radius-sm); border: 1px solid var(--border-color); display: flex; justify-content: space-between; align-items: center;">
                        <div>
                            <strong>${escapeHtml(p.participantName)}</strong>
                            <span class="badge badge-low" style="margin-left: 6px;">${escapeHtml(p.roleName)}</span>
                            <span style="font-size: 0.775rem; color: var(--text-muted); margin-left: 6px;">${escapeHtml(p.department || '')}</span>
                        </div>
                        <span style="font-size: 0.75rem; color: var(--text-muted);">${escapeHtml(p.participantEmail || '')}</span>
                    </div>
                `).join('');
        }

        if (aList) {
            aList.innerHTML = (!auditLogs || auditLogs.length === 0) ?
                `<div class="empty-state">No audit logs recorded.</div>` :
                auditLogs.map(log => `
                    <div style="background: var(--bg-card); padding: 8px 12px; border-radius: var(--radius-sm); border: 1px solid var(--border-color);">
                        <div style="display: flex; justify-content: space-between; color: var(--text-muted); margin-bottom: 2px;">
                            <span><strong>${escapeHtml(log.action)}</strong> by ${escapeHtml(log.performedByUserId)}</span>
                            <span>${log.timestamp ? new Date(log.timestamp).toLocaleString() : ''}</span>
                        </div>
                        <div style="color: var(--text-secondary);">${escapeHtml(log.details || '')}</div>
                    </div>
                `).join('');
        }
    } catch (err) {
        console.error('Failed to load participants/audit:', err);
    }
}

async function evaluateClosureGate(reviewId) {
    const statusEl = document.getElementById('closure-gate-status');
    const btnClose = document.getElementById('btn-close-review');
    const overrideSection = document.getElementById('closure-override-section');
    const chkOverride = document.getElementById('closure-override-checkbox');

    if (!statusEl || !btnClose) return;

    try {
        const eligibility = await PostIncidentReviewApi.fetchClosureEligibility(reviewId);
        if (eligibility.eligible) {
            statusEl.innerHTML = `<span style="color: var(--accent-green); font-weight: 600;">✓ Review is eligible for formal closure. Report is approved and all mandatory actions are verified effective.</span>`;
            btnClose.disabled = false;
            if (overrideSection) overrideSection.style.display = 'none';
        } else {
            const reasonsHtml = (eligibility.blockingReasons || []).map(r => `<li>${escapeHtml(r)}</li>`).join('');
            statusEl.innerHTML = `
                <div style="color: #fca5a5; font-weight: 600; margin-bottom: 4px;">Closure Gate Blocked:</div>
                <ul style="padding-left: 20px; color: var(--text-secondary); font-size: 0.8rem;">${reasonsHtml}</ul>
            `;
            if (overrideSection) overrideSection.style.display = 'block';

            if (chkOverride) {
                chkOverride.addEventListener('change', () => {
                    btnClose.disabled = !chkOverride.checked;
                });
                btnClose.disabled = !chkOverride.checked;
            } else {
                btnClose.disabled = true;
            }
        }
    } catch (err) {
        console.error('Failed to evaluate closure eligibility:', err);
    }
}

async function handleCloseReview() {
    if (!state.selectedReview) return;
    const chkOverride = document.getElementById('closure-override-checkbox');
    const reasonInput = document.getElementById('closure-override-reason');

    const forceOverride = chkOverride && chkOverride.checked;
    const overrideReason = reasonInput ? reasonInput.value.trim() : '';

    if (forceOverride && !overrideReason) {
        alert('Please provide an override authorization reason.');
        return;
    }

    try {
        await PostIncidentReviewApi.closeReview(state.selectedReview.id, {
            closureSummary: 'Post-incident review completed and verified.',
            forceOverrideWithOpenActions: forceOverride,
            overrideAuthorizationReason: overrideReason
        });
        alert('Review closed successfully!');
        closeDrawer();
        loadDashboard();
    } catch (err) {
        alert(`Failed to close review: ${err.message}`);
    }
}

async function handleSaveReportDraft() {
    if (!state.selectedReview) return;
    const payload = {
        reportTitle: getValue('report-title-input') || 'Post-Incident Review Report',
        executiveSummary: getValue('report-exec-summary'),
        incidentOverview: getValue('report-incident-overview'),
        rootCauseAnalysis: getValue('report-root-cause-analysis'),
        impactSummary: getValue('report-impact-summary'),
        responseEvaluation: getValue('report-response-evaluation'),
        whatWentWell: getValue('report-what-went-well'),
        whatWentWrong: getValue('report-what-went-wrong'),
        whereWeGotLucky: getValue('report-where-lucky'),
        lessonsLearned: getValue('report-lessons-learned')
    };

    try {
        await PostIncidentReviewApi.saveReportDraft(state.selectedReview.id, payload);
        alert('Draft saved successfully!');
        loadReport(state.selectedReview.id);
    } catch (err) {
        alert(`Failed to save report draft: ${err.message}`);
    }
}

async function handleSubmitReport() {
    if (!state.selectedReview) return;
    try {
        await PostIncidentReviewApi.submitReportForApproval(state.selectedReview.id, {
            submissionNotes: 'Submitted for peer and management approval.'
        });
        alert('Report submitted for approval!');
        loadReport(state.selectedReview.id);
    } catch (err) {
        alert(`Failed to submit report: ${err.message}`);
    }
}

function setupFormSubmissions() {
    // Create Review
    const btnSubmitCreateReview = document.getElementById('btn-submit-create-review');
    if (btnSubmitCreateReview) {
        btnSubmitCreateReview.addEventListener('click', async () => {
            const incRef = getValue('create-review-incident-ref');
            const incId = parseInt(getValue('create-review-incident-id'), 10);
            const title = getValue('create-review-title');

            if (!incRef || !incId || !title) {
                alert('Please fill in all mandatory fields.');
                return;
            }

            try {
                await PostIncidentReviewApi.createReview({
                    incidentId: incId,
                    incidentReference: incRef,
                    title: title,
                    reviewLeadUserId: getValue('create-review-lead-id') || null,
                    reviewLeadName: getValue('create-review-lead-name') || null,
                    scopeDescription: getValue('create-review-scope') || null
                });
                closeModal('modal-create-review');
                loadDashboard();
            } catch (err) {
                alert(`Failed to create review: ${err.message}`);
            }
        });
    }

    // Create Finding
    const btnSubmitCreateFinding = document.getElementById('btn-submit-create-finding');
    if (btnSubmitCreateFinding) {
        btnSubmitCreateFinding.addEventListener('click', async () => {
            if (!state.selectedReview) return;
            const desc = getValue('create-finding-desc');
            if (!desc) {
                alert('Finding description is required.');
                return;
            }

            try {
                await PostIncidentReviewApi.createFinding(state.selectedReview.id, {
                    findingType: getValue('create-finding-type'),
                    category: getValue('create-finding-category'),
                    description: desc,
                    detailedExplanation: getValue('create-finding-details'),
                    confidenceLevel: getValue('create-finding-confidence'),
                    isPrimaryRootCause: document.getElementById('create-finding-is-primary')?.checked
                });
                closeModal('modal-create-finding');
                loadFindings(state.selectedReview.id);
            } catch (err) {
                alert(`Failed to save finding: ${err.message}`);
            }
        });
    }

    // Add Timeline Annotation
    const btnSubmitAddAnnotation = document.getElementById('btn-submit-add-annotation');
    if (btnSubmitAddAnnotation) {
        btnSubmitAddAnnotation.addEventListener('click', async () => {
            if (!state.selectedReview) return;
            const ts = getValue('annotation-timestamp');
            const title = getValue('annotation-title');

            if (!ts || !title) {
                alert('Timestamp and title are required.');
                return;
            }

            try {
                await PostIncidentReviewApi.addTimelineAnnotation(state.selectedReview.id, {
                    timestamp: ts,
                    annotationType: getValue('annotation-type'),
                    eventSource: getValue('annotation-source'),
                    title: title,
                    description: getValue('annotation-description'),
                    isMilestone: document.getElementById('annotation-is-milestone')?.checked
                });
                closeModal('modal-add-annotation');
                loadTimeline(state.selectedReview.id);
            } catch (err) {
                alert(`Failed to add annotation: ${err.message}`);
            }
        });
    }

    // Create Action
    const btnSubmitCreateAction = document.getElementById('btn-submit-create-action');
    if (btnSubmitCreateAction) {
        btnSubmitCreateAction.addEventListener('click', async () => {
            if (!state.selectedReview) return;
            const title = getValue('action-title-input');
            if (!title) {
                alert('Action title is required.');
                return;
            }

            try {
                await PostIncidentReviewApi.createAction(state.selectedReview.id, {
                    actionType: getValue('action-type-select'),
                    title: title,
                    description: getValue('action-desc-input'),
                    priority: getValue('action-priority-select'),
                    targetDepartment: getValue('action-dept-input'),
                    ownerUserId: getValue('action-owner-id-input') || null,
                    ownerName: getValue('action-owner-name-input') || null,
                    dueDate: getValue('action-due-date-input') || null,
                    isMandatoryForReviewClosure: document.getElementById('action-is-mandatory')?.checked
                });
                closeModal('modal-create-action');
                loadReviewActions(state.selectedReview.id);
                evaluateClosureGate(state.selectedReview.id);
            } catch (err) {
                alert(`Failed to create action: ${err.message}`);
            }
        });
    }

    // Submit Action for Verification
    const btnSubmitActionVerify = document.getElementById('btn-submit-action-verify');
    if (btnSubmitActionVerify) {
        btnSubmitActionVerify.addEventListener('click', async () => {
            if (!state.selectedActionId) return;
            const notes = getValue('submit-verify-notes');
            if (!notes) {
                alert('Implementation notes are required.');
                return;
            }

            try {
                await PostIncidentReviewApi.submitActionForVerification(state.selectedActionId, {
                    implementationNotes: notes,
                    evidenceOfCompletion: getValue('submit-verify-evidence')
                });
                closeModal('modal-submit-verification');
                if (state.selectedReview) {
                    loadReviewActions(state.selectedReview.id);
                } else {
                    loadActions();
                }
            } catch (err) {
                alert(`Failed to submit action: ${err.message}`);
            }
        });
    }

    // Verify Action
    const btnSubmitVerifyAction = document.getElementById('btn-submit-verify-action');
    if (btnSubmitVerifyAction) {
        btnSubmitVerifyAction.addEventListener('click', async () => {
            if (!state.selectedActionId) return;
            const notes = getValue('verify-notes-input');
            if (!notes) {
                alert('Verification notes are required.');
                return;
            }

            const requiresRework = document.getElementById('verify-requires-rework')?.checked;

            try {
                await PostIncidentReviewApi.verifyAction(state.selectedActionId, {
                    effectiveness: getValue('verify-effectiveness-select'),
                    verificationNotes: notes,
                    requiresRework: requiresRework,
                    reworkGuidance: getValue('verify-rework-guidance')
                });
                closeModal('modal-verify-action');
                if (state.selectedReview) {
                    loadReviewActions(state.selectedReview.id);
                    evaluateClosureGate(state.selectedReview.id);
                } else {
                    loadActions();
                }
            } catch (err) {
                alert(`Verification failed: ${err.message}`);
            }
        });
    }

    // Report Approval Modal Submit
    const btnSubmitReportApproval = document.getElementById('btn-submit-report-approval');
    if (btnSubmitReportApproval) {
        btnSubmitReportApproval.addEventListener('click', async () => {
            if (!state.selectedReview) return;
            const isApproved = getValue('approval-decision-select') === 'APPROVE';
            const notes = getValue('approval-notes-input');
            const rejReason = getValue('rejection-reason-input');

            if (!isApproved && !rejReason) {
                alert('Rejection reason is required.');
                return;
            }

            try {
                await PostIncidentReviewApi.processReportApproval(state.selectedReview.id, {
                    approved: isApproved,
                    reviewNotes: notes,
                    rejectionReason: rejReason
                });
                closeModal('modal-report-approval');
                loadReport(state.selectedReview.id);
                evaluateClosureGate(state.selectedReview.id);
            } catch (err) {
                alert(`Approval decision failed: ${err.message}`);
            }
        });
    }
}

window.openSubmitVerificationModal = function(actionId) {
    state.selectedActionId = actionId;
    openModal('modal-submit-verification');
};

window.openVerifyActionModal = function(actionId, ownerUserId) {
    // Role check: Action owner cannot verify their own action
    state.selectedActionId = actionId;
    openModal('modal-verify-action');
};

function applyRolePermissions() {
    const isAuditor = (state.currentRole === 'ROLE_SUPPORT_AUDITOR');

    const btnCreateReview = document.getElementById('btn-create-review');
    const btnAddFinding = document.getElementById('btn-add-finding');
    const btnAddTimeline = document.getElementById('btn-add-timeline-annotation');
    const btnAddAction = document.getElementById('btn-add-action');
    const btnSaveReport = document.getElementById('btn-save-report-draft');
    const btnSubmitReport = document.getElementById('btn-submit-report');
    const btnApproveReport = document.getElementById('btn-approve-report');
    const btnCloseReview = document.getElementById('btn-close-review');

    if (btnCreateReview) btnCreateReview.disabled = isAuditor;
    if (btnAddFinding) btnAddFinding.disabled = isAuditor;
    if (btnAddTimeline) btnAddTimeline.disabled = isAuditor;
    if (btnAddAction) btnAddAction.disabled = isAuditor;
    if (btnSaveReport) btnSaveReport.disabled = isAuditor;
    if (btnSubmitReport) btnSubmitReport.disabled = isAuditor;
    if (btnApproveReport) btnApproveReport.disabled = isAuditor;
    if (btnCloseReview && isAuditor) btnCloseReview.disabled = true;
}

function filterData() {
    const query = (document.getElementById('search-input')?.value || '').toLowerCase();
    const status = document.getElementById('filter-status')?.value || '';
    const severity = document.getElementById('filter-severity')?.value || '';

    const filtered = state.reviews.filter(r => {
        const matchesQuery = !query ||
            (r.title && r.title.toLowerCase().includes(query)) ||
            (r.reviewReference && r.reviewReference.toLowerCase().includes(query)) ||
            (r.incidentReference && r.incidentReference.toLowerCase().includes(query)) ||
            (r.reviewLeadName && r.reviewLeadName.toLowerCase().includes(query));

        const matchesStatus = !status || r.status === status;
        const matchesSeverity = !severity || r.severitySnapshot === severity;

        return matchesQuery && matchesStatus && matchesSeverity;
    });

    renderReviewsTable(filtered);
}

// Helpers
function openModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.add('open');
}

function closeModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.remove('open');
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function setValue(id, val) {
    const el = document.getElementById(id);
    if (el) el.value = val;
}

function getValue(id) {
    const el = document.getElementById(id);
    return el ? el.value.trim() : '';
}

function getStatusBadge(status) {
    const s = status ? status.toUpperCase() : 'UNKNOWN';
    if (s === 'COMPLETED') return `<span class="badge badge-completed">COMPLETED</span>`;
    if (s === 'ACTIONS_IN_PROGRESS') return `<span class="badge badge-medium">CAPA IN PROGRESS</span>`;
    if (s === 'APPROVED') return `<span class="badge badge-effective">APPROVED</span>`;
    if (s === 'PENDING_APPROVAL') return `<span class="badge badge-high">PENDING APPROVAL</span>`;
    if (s === 'REPORT_DRAFT') return `<span class="badge badge-low">REPORT DRAFT</span>`;
    if (s === 'INVESTIGATING') return `<span class="badge badge-medium">INVESTIGATING</span>`;
    return `<span class="badge badge-status">${escapeHtml(s)}</span>`;
}

function getActionStatusBadge(status) {
    const s = status ? status.toUpperCase() : 'UNKNOWN';
    if (s === 'VERIFIED_EFFECTIVE') return `<span class="badge badge-completed">VERIFIED EFFECTIVE</span>`;
    if (s === 'COMPLETED_PENDING_VERIFICATION') return `<span class="badge badge-high">AWAITING VERIFY</span>`;
    if (s === 'REWORK_REQUIRED') return `<span class="badge badge-rework">REWORK REQUIRED</span>`;
    if (s === 'IN_PROGRESS') return `<span class="badge badge-medium">IN PROGRESS</span>`;
    return `<span class="badge badge-low">${escapeHtml(s)}</span>`;
}

function getEffectivenessBadge(eff) {
    const e = eff ? eff.toUpperCase() : 'NOT_YET_VERIFIED';
    if (e === 'EFFECTIVE') return `<span class="badge badge-effective">EFFECTIVE</span>`;
    if (e === 'PARTIALLY_EFFECTIVE') return `<span class="badge badge-high">PARTIAL</span>`;
    if (e === 'INEFFECTIVE') return `<span class="badge badge-ineffective">INEFFECTIVE</span>`;
    return `<span class="badge badge-low">${escapeHtml(e)}</span>`;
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

function debounce(fn, delay) {
    let timer = null;
    return function(...args) {
        clearTimeout(timer);
        timer = setTimeout(() => fn.apply(this, args), delay);
    };
}

