import { initSupportNav, announceToScreenReader } from '../common/support-nav.js';
import * as api from './dashboard.api.js';

let state = {
    currentTab: 'reviews',
    reviews: [],
    forms: [],
    disputes: [],
    calibrations: [],
    activeReview: null,
    activeFormVersion: null,
    criterionResponses: {}, // criterionId -> { score, comment, isNotApplicable, criticalFailureTriggered }
    metrics: null
};

// Initialize on DOMContentLoaded
document.addEventListener('DOMContentLoaded', async () => {
    try {
        initSupportNav([
            'SUPPORT_AGENT', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD',
            'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR',
            'SUPPORT_QUALITY_AUDITOR', 'ADMIN', 'SUPER_ADMIN'
        ], 'quality-management');
    } catch (e) {
        console.warn('Navigation init warning:', e);
    }

    setupEventListeners();
    await loadInitialData();
});

function setupEventListeners() {
    // Top action buttons
    document.getElementById('btn-assign-review-top')?.addEventListener('click', () => openModal('modal-assign-review'));
    document.getElementById('btn-create-form-top')?.addEventListener('click', () => openModal('modal-create-form'));
    document.getElementById('btn-create-calibration-top')?.addEventListener('click', () => openModal('modal-create-calibration'));
    document.getElementById('btn-refresh-sq')?.addEventListener('click', () => refreshCurrentView());

    // Navigation sub-tabs
    document.getElementById('btn-tab-reviews')?.addEventListener('click', () => switchTab('reviews'));
    document.getElementById('btn-tab-forms')?.addEventListener('click', () => switchTab('forms'));
    document.getElementById('btn-tab-scorecards')?.addEventListener('click', () => switchTab('scorecards'));
    document.getElementById('btn-tab-disputes')?.addEventListener('click', () => switchTab('disputes'));
    document.getElementById('btn-tab-calibration')?.addEventListener('click', () => switchTab('calibration'));

    // Filters for review queue
    document.getElementById('input-review-search')?.addEventListener('input', () => renderReviewsTable());
    document.getElementById('select-review-status-filter')?.addEventListener('change', () => renderReviewsTable());
    document.getElementById('select-review-accuracy-filter')?.addEventListener('change', () => renderReviewsTable());

    // Scorecard trigger
    document.getElementById('btn-fetch-scorecard')?.addEventListener('click', () => loadAgentScorecard());

    // Dispute filter
    document.getElementById('select-dispute-status-filter')?.addEventListener('change', () => renderDisputesTable());

    // Review drawer controls
    document.getElementById('btn-close-review-drawer')?.addEventListener('click', () => closeReviewDrawer());
    document.getElementById('btn-save-review-draft')?.addEventListener('click', () => handleSaveDraft());
    document.getElementById('btn-submit-review')?.addEventListener('click', () => handleSubmitReview());

    // Modals cancel buttons
    document.getElementById('btn-cancel-assign')?.addEventListener('click', () => closeModal('modal-assign-review'));
    document.getElementById('btn-cancel-create-form')?.addEventListener('click', () => closeModal('modal-create-form'));
    document.getElementById('btn-cancel-dispute')?.addEventListener('click', () => closeModal('modal-submit-dispute'));
    document.getElementById('btn-cancel-adj')?.addEventListener('click', () => closeModal('modal-adjudicate-dispute'));
    document.getElementById('btn-cancel-cal')?.addEventListener('click', () => closeModal('modal-create-calibration'));

    // Form Submissions
    document.getElementById('form-assign-review')?.addEventListener('submit', handleAssignReviewSubmit);
    document.getElementById('form-create-form')?.addEventListener('submit', handleCreateFormSubmit);
    document.getElementById('form-submit-dispute')?.addEventListener('submit', handleDisputeSubmit);
    document.getElementById('form-adjudicate-dispute')?.addEventListener('submit', handleAdjudicateSubmit);
    document.getElementById('form-create-calibration')?.addEventListener('submit', handleCreateCalibrationSubmit);

    // Dynamic field toggle in Adjudication Modal
    document.getElementById('adj-outcome-select')?.addEventListener('change', (e) => {
        const group = document.getElementById('adj-revised-score-group');
        if (group) {
            group.style.display = e.target.value === 'REVISED' ? 'block' : 'none';
        }
    });
}

async function loadInitialData() {
    await Promise.allSettled([
        loadDashboardMetrics(),
        loadReviews(),
        loadForms(),
        loadDisputes(),
        loadCalibrations()
    ]);
}

async function refreshCurrentView() {
    showToast('Refreshing quality management data...', 'info');
    await loadInitialData();
    if (state.currentTab === 'scorecards') {
        await loadAgentScorecard();
    }
}

function switchTab(tabKey) {
    state.currentTab = tabKey;
    const tabBtns = ['reviews', 'forms', 'scorecards', 'disputes', 'calibration'];
    tabBtns.forEach(t => {
        const btn = document.getElementById(`btn-tab-${t}`);
        const sec = document.getElementById(`section-${t}`);
        if (btn) btn.classList.toggle('active', t === tabKey);
        if (sec) sec.classList.toggle('active', t === tabKey);
    });

    if (tabKey === 'reviews') renderReviewsTable();
    else if (tabKey === 'forms') renderFormsGrid();
    else if (tabKey === 'disputes') renderDisputesTable();
    else if (tabKey === 'calibration') renderCalibrationTable();
    else if (tabKey === 'scorecards') {
        const container = document.getElementById('scorecard-container');
        if (container && (!container.children.length || container.innerText.includes('Select an agent ID'))) {
            loadAgentScorecard();
        }
    }
}

// -------------------------------------------------------------
// 1. Dashboard Metrics
// -------------------------------------------------------------
async function loadDashboardMetrics() {
    try {
        const metrics = await api.getQualityDashboard();
        state.metrics = metrics;
        document.getElementById('metric-awaiting-assignment').textContent = metrics.awaitingAssignmentCount ?? 0;
        document.getElementById('metric-in-progress').textContent = metrics.inProgressCount ?? 0;
        document.getElementById('metric-awaiting-approval').textContent = metrics.awaitingApprovalCount ?? 0;
        document.getElementById('metric-disputed').textContent = metrics.disputedCount ?? 0;
        document.getElementById('metric-approved').textContent = metrics.approvedCount ?? 0;
        document.getElementById('metric-avg-score').textContent = metrics.averageQualityScore != null ? `${metrics.averageQualityScore}%` : '--';
        document.getElementById('metric-critical-failures').textContent = metrics.criticalFailureCount ?? 0;
        document.getElementById('metric-active-calibrations').textContent = metrics.activeCalibrationSessionsCount ?? 0;

        const badgeReviews = document.getElementById('badge-reviews-count');
        if (badgeReviews) {
            const count = (metrics.awaitingAssignmentCount || 0) + (metrics.inProgressCount || 0) + (metrics.awaitingApprovalCount || 0);
            badgeReviews.textContent = count;
            badgeReviews.style.display = count > 0 ? 'inline-block' : 'none';
        }

        const badgeDisputes = document.getElementById('badge-disputes-count');
        if (badgeDisputes) {
            badgeDisputes.textContent = metrics.disputedCount || 0;
            badgeDisputes.style.display = (metrics.disputedCount || 0) > 0 ? 'inline-block' : 'none';
        }
    } catch (e) {
        console.error('Error loading dashboard metrics:', e);
    }
}

// -------------------------------------------------------------
// 2. Reviews Queue
// -------------------------------------------------------------
async function loadReviews() {
    try {
        const reviews = await api.listQualityReviews();
        state.reviews = Array.isArray(reviews) ? reviews : [];
        renderReviewsTable();
    } catch (e) {
        console.error('Error loading reviews:', e);
        const tbody = document.getElementById('table-reviews-body');
        if (tbody) tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; color:#f87171; padding:20px;">Failed to load reviews: ${escapeHtml(e.message)}</td></tr>`;
    }
}

function renderReviewsTable() {
    const tbody = document.getElementById('table-reviews-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('input-review-search')?.value || '').toLowerCase();
    const statusFilter = document.getElementById('select-review-status-filter')?.value || 'ALL';
    const accuracyFilter = document.getElementById('select-review-accuracy-filter')?.value || 'ALL';

    const filtered = state.reviews.filter(r => {
        const matchSearch = !searchTerm ||
            (r.reviewReference && r.reviewReference.toLowerCase().includes(searchTerm)) ||
            (r.ticketReference && r.ticketReference.toLowerCase().includes(searchTerm)) ||
            (r.agentName && r.agentName.toLowerCase().includes(searchTerm)) ||
            (r.reviewerName && r.reviewerName.toLowerCase().includes(searchTerm));
        const matchStatus = statusFilter === 'ALL' || r.reviewStatus === statusFilter;
        const matchAccuracy = accuracyFilter === 'ALL' || r.resolutionAccuracy === accuracyFilter;
        return matchSearch && matchStatus && matchAccuracy;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:32px; color:#64748b;">No quality reviews matching current filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(r => {
        const statusBadge = getStatusBadge(r.reviewStatus);
        const accuracyPill = getAccuracyPill(r.resolutionAccuracy);
        const scoreDisplay = r.finalScore != null ? `<span class="sq-score-badge ${r.passed ? 'pass' : 'fail'}">${r.finalScore}%</span>` : '<span style="color:#64748b;">Pending</span>';
        const criticalBadge = r.criticalFailure ? '<span title="Critical Failure Triggered" style="color:#f43f5e; font-weight:bold; margin-left:4px;">&#9888; CRIT</span>' : '';

        return `
            <tr style="border-bottom: 1px solid #1e293b;">
                <td style="padding: 10px; font-weight: 600; color: #f8fafc;">${escapeHtml(r.reviewReference || r.id)}</td>
                <td style="padding: 10px;"><a href="#" class="ticket-link" onclick="event.preventDefault(); window.openDrawerForReview(${r.id});">${escapeHtml(r.ticketReference)}</a></td>
                <td style="padding: 10px; color: #cbd5e1;">${escapeHtml(r.agentName || ('Agent #' + r.agentId))}</td>
                <td style="padding: 10px; color: #cbd5e1;">${escapeHtml(r.reviewerName || ('Reviewer #' + (r.reviewerId || '--')))}</td>
                <td style="padding: 10px; font-size: 11px; color: #94a3b8;">${escapeHtml(r.formCode || '')} v${r.formVersionNumber || 1}</td>
                <td style="padding: 10px;">${scoreDisplay}${criticalBadge}</td>
                <td style="padding: 10px;">${accuracyPill}</td>
                <td style="padding: 10px;">${statusBadge}</td>
                <td style="padding: 10px; text-align: right; white-space: nowrap;">
                    ${renderReviewActions(r)}
                </td>
            </tr>
        `;
    }).join('');
}

function renderReviewActions(review) {
    let actions = `<button type="button" class="ticket-btn ticket-btn-secondary" style="padding:3px 8px; font-size:11px;" onclick="window.openDrawerForReview(${review.id})">Evaluate</button>`;
    if (review.reviewStatus === 'SUBMITTED') {
        actions += ` <button type="button" class="ticket-btn ticket-btn-primary" style="padding:3px 8px; font-size:11px; background:#10b981;" onclick="window.handleApproveReview(${review.id})">Approve</button>`;
    }
    if (review.reviewStatus === 'APPROVED') {
        actions += ` <button type="button" class="ticket-btn ticket-btn-secondary" style="padding:3px 8px; font-size:11px; color:#fb923c;" onclick="window.openDisputeModal(${review.id})">Dispute</button>`;
    }
    return actions;
}

function getStatusBadge(status) {
    const map = {
        'DRAFT': 'sq-status-draft',
        'ASSIGNED': 'sq-status-assigned',
        'IN_PROGRESS': 'sq-status-inprogress',
        'SUBMITTED': 'sq-status-submitted',
        'APPROVED': 'sq-status-approved',
        'REJECTED': 'sq-status-rejected',
        'DISPUTED': 'sq-status-disputed',
        'CANCELLED': 'sq-status-rejected'
    };
    const cls = map[status] || 'sq-status-draft';
    return `<span class="sq-status-pill ${cls}">${escapeHtml(status || 'UNKNOWN')}</span>`;
}

function getAccuracyPill(acc) {
    if (!acc) return '<span style="color:#64748b; font-size:11px;">Not assessed</span>';
    const map = {
        'ACCURATE': 'sq-accuracy-accurate',
        'PARTIALLY_ACCURATE': 'sq-accuracy-partial',
        'INACCURATE': 'sq-accuracy-inaccurate',
        'INCONCLUSIVE': 'sq-accuracy-inconclusive'
    };
    const cls = map[acc] || 'sq-accuracy-inconclusive';
    return `<span class="sq-accuracy-pill ${cls}">${escapeHtml(acc)}</span>`;
}

// -------------------------------------------------------------
// 3. Review Workspace Drawer
// -------------------------------------------------------------
window.openDrawerForReview = async function(reviewId) {
    try {
        const review = await api.getQualityReview(reviewId);
        state.activeReview = review;
        state.criterionResponses = {};

        // Populate drawer header and context
        document.getElementById('drawer-review-title').textContent = `Quality Review: ${review.reviewReference || ('#' + review.id)}`;
        document.getElementById('drawer-review-subtitle').textContent = `Ticket ${review.ticketReference} • Form: ${review.formCode} v${review.formVersionNumber}`;

        document.getElementById('ctx-ticket-subject').textContent = review.ticketSubject || `Ticket ${review.ticketReference}`;
        document.getElementById('ctx-ticket-description').textContent = review.ticketDescription || 'No description provided for ticket.';
        document.getElementById('ctx-ticket-agent').textContent = review.agentName || `User #${review.agentId}`;
        document.getElementById('ctx-ticket-status').textContent = review.ticketStatus || 'RESOLVED';
        document.getElementById('ctx-ticket-priority').textContent = review.ticketPriority || 'NORMAL';

        // Prepopulate accuracy and notes
        const accuracySelect = document.getElementById('review-resolution-accuracy');
        if (accuracySelect) accuracySelect.value = review.resolutionAccuracy || 'ACCURATE';
        document.getElementById('review-accuracy-notes').value = review.resolutionAccuracyNotes || '';
        document.getElementById('review-summary-input').value = review.summary || '';
        document.getElementById('reviewer-notes-input').value = review.reviewerNotes || '';

        // Map existing criterion responses
        if (Array.isArray(review.criterionResponses)) {
            review.criterionResponses.forEach(r => {
                state.criterionResponses[r.criterionId] = {
                    score: r.scoreAwarded,
                    comment: r.comments,
                    isNotApplicable: !!r.isNotApplicable,
                    criticalFailureTriggered: !!r.criticalFailureTriggered
                };
            });
        }

        // Fetch form version criteria to render rubric
        let formVersion = null;
        if (review.formVersionId) {
            // Find form in state.forms
            for (const f of state.forms) {
                if (f.versions) {
                    const match = f.versions.find(v => v.id === review.formVersionId);
                    if (match) { formVersion = match; break; }
                }
            }
        }

        renderCriteriaQuestionnaire(formVersion);
        updateScorePreview();

        const drawer = document.getElementById('drawer-review-workspace');
        if (drawer) {
            drawer.style.display = 'flex';
            drawer.classList.add('open');
        }
    } catch (e) {
        showToast(`Failed to open review drawer: ${e.message}`, 'error');
    }
};

function closeReviewDrawer() {
    const drawer = document.getElementById('drawer-review-workspace');
    if (drawer) {
        drawer.style.display = 'none';
        drawer.classList.remove('open');
    }
    state.activeReview = null;
}

function renderCriteriaQuestionnaire(version) {
    const container = document.getElementById('review-criteria-container');
    if (!container) return;

    if (!version || !Array.isArray(version.criteria) || version.criteria.length === 0) {
        container.innerHTML = `<div style="padding:16px; color:#94a3b8; font-size:12px; background:#1e293b; border-radius:6px;">No dynamic criteria rubrics attached to this form version.</div>`;
        return;
    }

    container.innerHTML = `
        <h4 style="font-size: 13px; font-weight: 700; color: #f8fafc; margin: 12px 0 8px 0;">Evaluation Criteria Rubric</h4>
        <div style="display:flex; flex-direction:column; gap:12px;">
            ${version.criteria.map(c => {
                const existing = state.criterionResponses[c.id] || { score: c.maxPoints, comment: '', isNotApplicable: false, criticalFailureTriggered: false };
                const isCritFail = c.criticalFailure;
                return `
                    <div class="sq-criterion-card ${isCritFail ? 'crit-failure-border' : ''}" id="crit-card-${c.id}" style="background:#1e293b; border:1px solid ${isCritFail ? '#f43f5e' : '#334155'}; border-radius:8px; padding:12px;">
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:6px;">
                            <div>
                                <span style="font-size:11px; font-weight:700; color:#38bdf8; text-transform:uppercase;">${escapeHtml(c.category || 'GENERAL')}</span>
                                <span style="font-size:12px; font-weight:700; color:#f1f5f9; margin-left:6px;">${escapeHtml(c.title)}</span>
                                ${isCritFail ? '<span class="sq-status-pill sq-status-rejected" style="font-size:10px; margin-left:6px;">CRITICAL FAILURE CRITERION</span>' : ''}
                            </div>
                            <div style="font-size:11px; color:#94a3b8;">
                                Max: <strong style="color:#f8fafc;">${c.maxPoints} pts</strong> • Weight: <strong style="color:#f8fafc;">${c.weight}x</strong>
                            </div>
                        </div>
                        <p style="font-size:11px; color:#94a3b8; margin:0 0 10px 0;">${escapeHtml(c.description || '')}</p>

                        <div style="display:flex; align-items:center; gap:12px; flex-wrap:wrap; margin-bottom:8px;">
                            <label style="display:flex; align-items:center; gap:6px; font-size:12px; color:#cbd5e1;">
                                Score Awarded:
                                <input type="number" min="0" max="${c.maxPoints}" step="0.5" value="${existing.score ?? c.maxPoints}"
                                    id="score-input-${c.id}" class="ticket-input" style="width:70px; padding:4px 8px; font-size:12px;"
                                    onchange="window.onCriterionScoreChange(${c.id}, ${c.maxPoints}, ${isCritFail})">
                            </label>

                            <label style="display:flex; align-items:center; gap:6px; font-size:12px; color:#94a3b8; cursor:pointer;">
                                <input type="checkbox" id="na-check-${c.id}" ${existing.isNotApplicable ? 'checked' : ''}
                                    onchange="window.onCriterionNAChange(${c.id})">
                                Not Applicable (Exclude from Denominator)
                            </label>

                            ${isCritFail ? `
                                <label style="display:flex; align-items:center; gap:6px; font-size:12px; color:#f43f5e; cursor:pointer;">
                                    <input type="checkbox" id="crit-fail-check-${c.id}" ${existing.criticalFailureTriggered ? 'checked' : ''}
                                        onchange="window.onCriterionCritFailChange(${c.id})">
                                    Trigger Critical Failure
                                </label>
                            ` : ''}
                        </div>

                        <div>
                            <input type="text" id="crit-comment-${c.id}" class="ticket-input" placeholder="Feedback or citation for this criterion..."
                                value="${escapeHtml(existing.comment || '')}" style="width:100%; font-size:11px; padding:4px 8px;"
                                oninput="window.onCriterionCommentChange(${c.id}, this.value)">
                        </div>
                    </div>
                `;
            }).join('')}
        </div>
    `;
}

window.onCriterionScoreChange = function(critId, maxPoints, isCritFail) {
    const input = document.getElementById(`score-input-${critId}`);
    let val = parseFloat(input?.value) || 0;
    if (val < 0) val = 0;
    if (val > maxPoints) val = maxPoints;
    if (input) input.value = val;

    if (!state.criterionResponses[critId]) {
        state.criterionResponses[critId] = { score: val, comment: '', isNotApplicable: false, criticalFailureTriggered: false };
    } else {
        state.criterionResponses[critId].score = val;
    }

    // If score is 0 on a critical failure criterion, automatically flag critical failure
    if (isCritFail && val === 0) {
        const check = document.getElementById(`crit-fail-check-${critId}`);
        if (check) check.checked = true;
        state.criterionResponses[critId].criticalFailureTriggered = true;
    }
    updateScorePreview();
};

window.onCriterionNAChange = function(critId) {
    const check = document.getElementById(`na-check-${critId}`);
    const isNA = check?.checked || false;
    if (!state.criterionResponses[critId]) {
        state.criterionResponses[critId] = { score: 0, comment: '', isNotApplicable: isNA, criticalFailureTriggered: false };
    } else {
        state.criterionResponses[critId].isNotApplicable = isNA;
    }
    const scoreInput = document.getElementById(`score-input-${critId}`);
    if (scoreInput) scoreInput.disabled = isNA;
    updateScorePreview();
};

window.onCriterionCritFailChange = function(critId) {
    const check = document.getElementById(`crit-fail-check-${critId}`);
    const isCrit = check?.checked || false;
    if (!state.criterionResponses[critId]) {
        state.criterionResponses[critId] = { score: 0, comment: '', isNotApplicable: false, criticalFailureTriggered: isCrit };
    } else {
        state.criterionResponses[critId].criticalFailureTriggered = isCrit;
    }
    updateScorePreview();
};

window.onCriterionCommentChange = function(critId, comment) {
    if (!state.criterionResponses[critId]) {
        state.criterionResponses[critId] = { score: 0, comment, isNotApplicable: false, criticalFailureTriggered: false };
    } else {
        state.criterionResponses[critId].comment = comment;
    }
};

function updateScorePreview() {
    let earnedWeighted = 0;
    let maxWeighted = 0;
    let hasCriticalFailure = false;

    // Inspect active form version
    const review = state.activeReview;
    let criteria = [];
    if (review && review.formVersionId) {
        for (const f of state.forms) {
            if (f.versions) {
                const match = f.versions.find(v => v.id === review.formVersionId);
                if (match) { criteria = match.criteria || []; break; }
            }
        }
    }

    criteria.forEach(c => {
        const resp = state.criterionResponses[c.id];
        if (resp && resp.isNotApplicable) {
            return; // Exclude N/A entirely
        }
        const weight = c.weight || 1.0;
        const maxPts = c.maxPoints || 10;
        const score = resp ? (resp.score ?? maxPts) : maxPts;

        earnedWeighted += (score * weight);
        maxWeighted += (maxPts * weight);

        if (resp && resp.criticalFailureTriggered) {
            hasCriticalFailure = true;
        }
    });

    const previewEl = document.getElementById('review-score-preview');
    if (!previewEl) return;

    if (hasCriticalFailure) {
        previewEl.innerHTML = `<span style="color:#f43f5e; font-weight:800;">0.00% (CRITICAL FAILURE)</span>`;
        return;
    }

    if (maxWeighted === 0) {
        previewEl.innerHTML = `<span style="color:#94a3b8;">N/A (All Excluded)</span>`;
        return;
    }

    const calculated = (earnedWeighted / maxWeighted) * 100;
    const rounded = Math.round(calculated * 100) / 100;
    const pass = rounded >= 85.0; // standard default threshold
    previewEl.innerHTML = `<span style="color:${pass ? '#34d399' : '#f87171'}; font-weight:800;">${rounded.toFixed(2)}% (${pass ? 'PASSED' : 'FAILED'})</span>`;
}

async function handleSaveDraft() {
    if (!state.activeReview) return;
    try {
        const req = buildReviewPayload();
        await api.saveReviewDraft(state.activeReview.id, req);
        showToast('Review draft saved successfully', 'success');
        await loadReviews();
    } catch (e) {
        showToast(`Draft save failed: ${e.message}`, 'error');
    }
}

async function handleSubmitReview() {
    if (!state.activeReview) return;
    try {
        const req = buildReviewPayload();
        await api.submitQualityReview(state.activeReview.id, req);
        showToast('Quality review submitted for independent approval', 'success');
        closeReviewDrawer();
        await loadInitialData();
    } catch (e) {
        showToast(`Review submission failed: ${e.message}`, 'error');
    }
}

function buildReviewPayload() {
    const accuracy = document.getElementById('review-resolution-accuracy')?.value || 'ACCURATE';
    const accuracyNotes = document.getElementById('review-accuracy-notes')?.value || '';
    const summary = document.getElementById('review-summary-input')?.value || '';
    const reviewerNotes = document.getElementById('reviewer-notes-input')?.value || '';

    const responses = Object.keys(state.criterionResponses).map(critId => {
        const r = state.criterionResponses[critId];
        return {
            criterionId: parseInt(critId, 10),
            scoreAwarded: r.isNotApplicable ? 0 : (r.score ?? 0),
            comments: r.comment || '',
            isNotApplicable: !!r.isNotApplicable,
            criticalFailureTriggered: !!r.criticalFailureTriggered
        };
    });

    return {
        resolutionAccuracy: accuracy,
        resolutionAccuracyNotes: accuracyNotes,
        summary,
        reviewerNotes,
        criterionResponses: responses
    };
}

window.handleApproveReview = async function(reviewId) {
    if (!confirm('Approve this submitted quality review as an independent supervisor/lead?')) return;
    try {
        await api.approveQualityReview(reviewId, { notes: 'Approved by quality lead.' });
        showToast('Review approved successfully', 'success');
        await loadInitialData();
    } catch (e) {
        showToast(`Approval failed: ${e.message}`, 'error');
    }
};

// -------------------------------------------------------------
// 4. Forms & Rubrics Builder
// -------------------------------------------------------------
async function loadForms() {
    try {
        const forms = await api.listQualityForms();
        state.forms = Array.isArray(forms) ? forms : [];
        renderFormsGrid();
        populateFormSelect();
    } catch (e) {
        console.error('Error loading forms:', e);
    }
}

function renderFormsGrid() {
    const grid = document.getElementById('forms-grid');
    if (!grid) return;

    if (state.forms.length === 0) {
        grid.innerHTML = `<div style="grid-column: 1/-1; padding:32px; text-align:center; color:#64748b;">No evaluation forms configured. Click "+ Create Form" above.</div>`;
        return;
    }

    grid.innerHTML = state.forms.map(f => {
        const latestVer = Array.isArray(f.versions) && f.versions.length > 0 ? f.versions[f.versions.length - 1] : null;
        const verNum = latestVer ? latestVer.versionNumber : 1;
        const critCount = latestVer && Array.isArray(latestVer.criteria) ? latestVer.criteria.length : 0;
        const statusClass = f.status === 'PUBLISHED' ? 'sq-status-approved' : 'sq-status-draft';

        return `
            <div class="ticket-card" style="margin-bottom:0; display:flex; flex-direction:column; justify-content:space-between;">
                <div>
                    <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:8px;">
                        <div>
                            <span class="sq-status-pill ${statusClass}">${escapeHtml(f.status || 'DRAFT')}</span>
                            <h3 style="font-size:15px; font-weight:700; color:#f8fafc; margin:6px 0 2px 0;">${escapeHtml(f.name)}</h3>
                            <span style="font-size:11px; color:#38bdf8;">Code: ${escapeHtml(f.code)} &bull; v${verNum}</span>
                        </div>
                        <div style="font-size:12px; font-weight:700; color:#34d399; background:#064e3b; padding:2px 8px; border-radius:4px;">
                            ${f.passThresholdPercentage || 85}% Threshold
                        </div>
                    </div>
                    <p style="font-size:12px; color:#94a3b8; margin:0 0 12px 0;">${escapeHtml(f.description || 'Standard quality scorecard rubric.')}</p>
                    <div style="font-size:11px; color:#cbd5e1; margin-bottom:12px;">
                        Criteria count: <strong style="color:#f8fafc;">${critCount} rubrics</strong> &bull; Scope: ${escapeHtml(f.categoryScope || 'ALL')}
                    </div>
                </div>
                <div style="display:flex; gap:8px; border-top:1px solid #334155; padding-top:12px; margin-top:8px;">
                    ${f.status !== 'PUBLISHED' ? `
                        <button type="button" class="ticket-btn ticket-btn-primary" style="padding:4px 10px; font-size:11px;" onclick="window.handlePublishForm('${f.code}')">Publish v${verNum}</button>
                    ` : `
                        <button type="button" class="ticket-btn ticket-btn-secondary" style="padding:4px 10px; font-size:11px; color:#94a3b8;" disabled>Immutable Snapshot</button>
                    `}
                </div>
            </div>
        `;
    }).join('');
}

function populateFormSelect() {
    const sel = document.getElementById('assign-form-select');
    if (!sel || state.forms.length === 0) return;
    sel.innerHTML = state.forms.map(f => `
        <option value="${escapeHtml(f.code)}">${escapeHtml(f.name)} (${f.code})</option>
    `).join('');
}

window.handlePublishForm = async function(formCode) {
    if (!confirm(`Publish form ${formCode}? Published form versions are strictly immutable to guarantee audit integrity.`)) return;
    try {
        await api.publishQualityForm(formCode);
        showToast(`Form ${formCode} published successfully`, 'success');
        await loadForms();
    } catch (e) {
        showToast(`Publish failed: ${e.message}`, 'error');
    }
};

// -------------------------------------------------------------
// 5. Agent Scorecards
// -------------------------------------------------------------
async function loadAgentScorecard() {
    const agentIdInput = document.getElementById('input-scorecard-agent-id');
    const periodSelect = document.getElementById('select-scorecard-period');
    const container = document.getElementById('scorecard-container');
    if (!container) return;

    const agentId = parseInt(agentIdInput?.value, 10);
    const period = periodSelect?.value || 'LAST_30_DAYS';

    if (!agentId || isNaN(agentId)) {
        showToast('Please enter a valid agent user ID', 'error');
        return;
    }

    container.innerHTML = `<div style="text-align:center; padding:32px; color:#94a3b8;">Loading agent quality scorecard...</div>`;

    try {
        const sc = await api.getAgentScorecard(agentId, period);
        renderScorecardView(sc, container);
    } catch (e) {
        container.innerHTML = `<div style="text-align:center; padding:32px; color:#f87171;">Failed to load scorecard: ${escapeHtml(e.message)}</div>`;
    }
}

function renderScorecardView(sc, container) {
    const hasData = sc.hasSufficientData;
    const avgScoreDisplay = sc.averageScore != null ? `${sc.averageScore}%` : '--';
    const passRateDisplay = sc.passRate != null ? `${sc.passRate}%` : '--';

    container.innerHTML = `
        <div style="background:#0f172a; border:1px solid #334155; border-radius:8px; padding:20px; margin-bottom:16px;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px; flex-wrap:wrap; gap:10px;">
                <div>
                    <h3 style="font-size:16px; font-weight:700; color:#f8fafc; margin:0 0 4px 0;">${escapeHtml(sc.agentName || ('Support Agent #' + sc.agentId))}</h3>
                    <div style="font-size:12px; color:#94a3b8;">Period: <strong style="color:#38bdf8;">${escapeHtml(sc.reportingPeriod || 'LAST_30_DAYS')}</strong> &bull; Total Assigned: ${sc.totalReviewsAssigned || 0} cases</div>
                </div>
                ${!hasData ? `
                    <div style="background:#7c2d12; border:1px solid #f97316; padding:6px 12px; border-radius:6px; color:#ffedd5; font-size:12px; font-weight:600;">
                        &#9888; Insufficient Data for Statistically Valid Scoring (Min: 3 evaluated reviews)
                    </div>
                ` : `
                    <div style="background:#064e3b; border:1px solid #10b981; padding:6px 12px; border-radius:6px; color:#d1fae5; font-size:12px; font-weight:600;">
                        &#10003; Evaluated Sample Size Valid (${sc.totalReviewsEvaluated} reviews)
                    </div>
                `}
            </div>

            <!-- Scorecard KPIs -->
            <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(140px, 1fr)); gap:12px; margin-bottom:20px;">
                <div style="background:#1e293b; padding:12px; border-radius:6px; text-align:center;">
                    <div style="font-size:11px; color:#94a3b8; margin-bottom:4px;">Evaluated Reviews</div>
                    <div style="font-size:20px; font-weight:800; color:#f8fafc;">${sc.totalReviewsEvaluated || 0}</div>
                </div>
                <div style="background:#1e293b; padding:12px; border-radius:6px; text-align:center;">
                    <div style="font-size:11px; color:#94a3b8; margin-bottom:4px;">Average Quality Score</div>
                    <div style="font-size:20px; font-weight:800; color:#34d399;">${avgScoreDisplay}</div>
                </div>
                <div style="background:#1e293b; padding:12px; border-radius:6px; text-align:center;">
                    <div style="font-size:11px; color:#94a3b8; margin-bottom:4px;">Pass Rate</div>
                    <div style="font-size:20px; font-weight:800; color:#38bdf8;">${passRateDisplay}</div>
                </div>
                <div style="background:#1e293b; padding:12px; border-radius:6px; text-align:center;">
                    <div style="font-size:11px; color:#94a3b8; margin-bottom:4px;">Critical Failures</div>
                    <div style="font-size:20px; font-weight:800; color:#f43f5e;">${sc.criticalFailureCount || 0}</div>
                </div>
                <div style="background:#1e293b; padding:12px; border-radius:6px; text-align:center;">
                    <div style="font-size:11px; color:#94a3b8; margin-bottom:4px;">Accurate Rate</div>
                    <div style="font-size:20px; font-weight:800; color:#10b981;">${sc.accurateResolutionRate != null ? `${sc.accurateResolutionRate}%` : '--'}</div>
                </div>
            </div>

            <!-- Resolution Accuracy Distribution -->
            <div style="background:#1e293b; border-radius:6px; padding:14px; margin-bottom:16px;">
                <h4 style="font-size:12px; font-weight:700; color:#f8fafc; margin:0 0 10px 0;">Resolution Accuracy Distribution</h4>
                <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(130px, 1fr)); gap:10px;">
                    <div style="padding:8px; border-radius:4px; background:#064e3b;">
                        <div style="font-size:10px; color:#a7f3d0;">Accurate</div>
                        <div style="font-size:16px; font-weight:700; color:#6ee7b7;">${sc.accurateCount || 0}</div>
                    </div>
                    <div style="padding:8px; border-radius:4px; background:#713f12;">
                        <div style="font-size:10px; color:#fde68a;">Partially Accurate</div>
                        <div style="font-size:16px; font-weight:700; color:#fcd34d;">${sc.partiallyAccurateCount || 0}</div>
                    </div>
                    <div style="padding:8px; border-radius:4px; background:#881337;">
                        <div style="font-size:10px; color:#fecdd3;">Inaccurate</div>
                        <div style="font-size:16px; font-weight:700; color:#fda4af;">${sc.inaccurateCount || 0}</div>
                    </div>
                    <div style="padding:8px; border-radius:4px; background:#334155;">
                        <div style="font-size:10px; color:#cbd5e1;">Inconclusive</div>
                        <div style="font-size:16px; font-weight:700; color:#f1f5f9;">${sc.inconclusiveCount || 0}</div>
                    </div>
                </div>
            </div>

            <!-- Category Performance Breakdown -->
            <div style="background:#1e293b; border-radius:6px; padding:14px;">
                <h4 style="font-size:12px; font-weight:700; color:#f8fafc; margin:0 0 10px 0;">Rubric Category Breakdown</h4>
                ${renderCategoryBreakdown(sc.categoryScores)}
            </div>
        </div>
    `;
}

function renderCategoryBreakdown(categoryScores) {
    if (!categoryScores || Object.keys(categoryScores).length === 0) {
        return `<div style="font-size:11px; color:#64748b;">No category breakdowns recorded yet.</div>`;
    }
    return `
        <div style="display:flex; flex-direction:column; gap:8px;">
            ${Object.entries(categoryScores).map(([cat, score]) => `
                <div style="display:flex; justify-content:space-between; align-items:center; font-size:12px; border-bottom:1px solid #334155; padding-bottom:4px;">
                    <span style="color:#cbd5e1; font-weight:600;">${escapeHtml(cat)}</span>
                    <span style="color:#38bdf8; font-weight:700;">${score != null ? `${score}%` : '--'}</span>
                </div>
            `).join('')}
        </div>
    `;
}

// -------------------------------------------------------------
// 6. Review Disputes
// -------------------------------------------------------------
async function loadDisputes() {
    try {
        const disputes = await api.listReviewDisputes();
        state.disputes = Array.isArray(disputes) ? disputes : [];
        renderDisputesTable();
    } catch (e) {
        console.error('Error loading disputes:', e);
    }
}

function renderDisputesTable() {
    const tbody = document.getElementById('table-disputes-body');
    if (!tbody) return;

    const filter = document.getElementById('select-dispute-status-filter')?.value || 'ALL';
    const filtered = state.disputes.filter(d => filter === 'ALL' || d.disputeStatus === filter);

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#64748b;">No review disputes found.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(d => {
        const statusBadge = getDisputeStatusBadge(d.disputeStatus);
        return `
            <tr style="border-bottom: 1px solid #1e293b;">
                <td style="padding:10px; font-weight:600; color:#f8fafc;">#${d.id}</td>
                <td style="padding:10px;"><a href="#" class="ticket-link" onclick="event.preventDefault(); window.openDrawerForReview(${d.reviewId});">Review #${d.reviewId}</a></td>
                <td style="padding:10px; color:#38bdf8;">${escapeHtml(d.ticketReference || '--')}</td>
                <td style="padding:10px; color:#cbd5e1;">${escapeHtml(d.disputingAgentName || ('Agent #' + d.disputingAgentId))}</td>
                <td style="padding:10px; font-size:12px; color:#94a3b8; max-width:240px; text-overflow:ellipsis; overflow:hidden; white-space:nowrap;">${escapeHtml(d.groundsReason || '')}</td>
                <td style="padding:10px;">${statusBadge}</td>
                <td style="padding:10px; color:#cbd5e1;">${escapeHtml(d.adjudicatorName || (d.adjudicatorId ? 'User #' + d.adjudicatorId : '--'))}</td>
                <td style="padding:10px; text-align:right;">
                    ${d.disputeStatus === 'SUBMITTED' ? `
                        <button type="button" class="ticket-btn ticket-btn-primary" style="padding:3px 8px; font-size:11px;" onclick="window.openAdjudicateModal(${d.id})">Adjudicate</button>
                    ` : `
                        <span style="font-size:11px; color:#64748b;">Closed</span>
                    `}
                </td>
            </tr>
        `;
    }).join('');
}

function getDisputeStatusBadge(status) {
    const map = {
        'SUBMITTED': 'sq-status-disputed',
        'UPHELD': 'sq-status-approved',
        'REVISED': 'sq-status-inprogress',
        'OVERTURNED': 'sq-status-rejected'
    };
    const cls = map[status] || 'sq-status-draft';
    return `<span class="sq-status-pill ${cls}">${escapeHtml(status || 'PENDING')}</span>`;
}

window.openDisputeModal = function(reviewId) {
    document.getElementById('dispute-review-id').value = reviewId;
    document.getElementById('dispute-reason-input').value = '';
    document.getElementById('dispute-evidence-input').value = '';
    openModal('modal-submit-dispute');
};

window.openAdjudicateModal = function(disputeId) {
    document.getElementById('adj-dispute-id').value = disputeId;
    document.getElementById('adj-notes-input').value = '';
    openModal('modal-adjudicate-dispute');
};

// -------------------------------------------------------------
// 7. Reviewer Calibration Sessions
// -------------------------------------------------------------
async function loadCalibrations() {
    try {
        const cals = await api.listCalibrationSessions();
        state.calibrations = Array.isArray(cals) ? cals : [];
        renderCalibrationTable();
    } catch (e) {
        console.error('Error loading calibrations:', e);
    }
}

function renderCalibrationTable() {
    const tbody = document.getElementById('table-calibration-body');
    if (!tbody) return;

    if (state.calibrations.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#64748b;">No calibration sessions recorded. Click "+ New Calibration" to start one.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.calibrations.map(c => {
        const agreementDisplay = c.agreementPercentage != null ? `<strong style="color:#34d399;">${c.agreementPercentage}%</strong>` : '<span style="color:#64748b;">In Flight</span>';
        return `
            <tr style="border-bottom: 1px solid #1e293b;">
                <td style="padding:10px; font-weight:600; color:#f8fafc;">#${c.id}</td>
                <td style="padding:10px; color:#f8fafc; font-weight:600;">${escapeHtml(c.title)}</td>
                <td style="padding:10px; color:#38bdf8;">${escapeHtml(c.sampleTicketReference)}</td>
                <td style="padding:10px; font-size:11px; color:#cbd5e1;">${escapeHtml(c.formCode || '')}</td>
                <td style="padding:10px;">${agreementDisplay}</td>
                <td style="padding:10px;"><span class="sq-status-pill ${c.status === 'COMPLETED' ? 'sq-status-approved' : 'sq-status-assigned'}">${escapeHtml(c.status || 'SCHEDULED')}</span></td>
                <td style="padding:10px; text-align:right;">
                    <button type="button" class="ticket-btn ticket-btn-secondary" style="padding:3px 8px; font-size:11px;" onclick="window.viewCalibrationDetails(${c.id})">Details</button>
                </td>
            </tr>
        `;
    }).join('');
}

window.viewCalibrationDetails = async function(calId) {
    try {
        const session = await api.getCalibrationSession(calId);
        alert(`Calibration Session #${session.id}: "${session.title}"\nAgreement: ${session.agreementPercentage ?? 'Pending'}%\nStatus: ${session.status}\nParticipants: ${session.participants?.length || 0}`);
    } catch (e) {
        showToast(`Failed to load calibration details: ${e.message}`, 'error');
    }
};

// -------------------------------------------------------------
// Form Submissions
// -------------------------------------------------------------
async function handleAssignReviewSubmit(e) {
    e.preventDefault();
    const ticketRef = document.getElementById('assign-ticket-ref')?.value?.trim();
    const reviewerId = parseInt(document.getElementById('assign-reviewer-id')?.value, 10);
    const formCode = document.getElementById('assign-form-select')?.value;

    try {
        await api.assignQualityReview({
            ticketReference: ticketRef,
            reviewerId: reviewerId,
            formCode: formCode
        });
        showToast('Quality review assigned successfully', 'success');
        closeModal('modal-assign-review');
        await loadInitialData();
    } catch (err) {
        showToast(`Assignment failed: ${err.message}`, 'error');
    }
}

async function handleCreateFormSubmit(e) {
    e.preventDefault();
    const name = document.getElementById('form-name-input')?.value?.trim();
    const description = document.getElementById('form-desc-input')?.value?.trim();
    const categoryScope = document.getElementById('form-category-select')?.value;
    const passThreshold = parseFloat(document.getElementById('form-threshold-input')?.value) || 85.0;

    const code = 'SQF-' + name.toUpperCase().replace(/[^A-Z0-9]/g, '-').slice(0, 30);

    try {
        await api.createQualityForm({
            code,
            name,
            description,
            categoryScope,
            passThresholdPercentage: passThreshold
        });
        showToast('Quality form draft created successfully', 'success');
        closeModal('modal-create-form');
        await loadForms();
    } catch (err) {
        showToast(`Form creation failed: ${err.message}`, 'error');
    }
}

async function handleDisputeSubmit(e) {
    e.preventDefault();
    const reviewId = parseInt(document.getElementById('dispute-review-id')?.value, 10);
    const groundsReason = document.getElementById('dispute-reason-input')?.value?.trim();
    const supportingEvidence = document.getElementById('dispute-evidence-input')?.value?.trim();

    try {
        await api.createReviewDispute(reviewId, {
            groundsReason,
            supportingEvidence
        });
        showToast('Review dispute submitted for manager adjudication', 'success');
        closeModal('modal-submit-dispute');
        await loadInitialData();
    } catch (err) {
        showToast(`Dispute submission failed: ${err.message}`, 'error');
    }
}

async function handleAdjudicateSubmit(e) {
    e.preventDefault();
    const disputeId = parseInt(document.getElementById('adj-dispute-id')?.value, 10);
    const outcome = document.getElementById('adj-outcome-select')?.value;
    const rationale = document.getElementById('adj-notes-input')?.value?.trim();
    const revisedScore = outcome === 'REVISED' ? parseFloat(document.getElementById('adj-revised-score-input')?.value) : null;

    try {
        await api.adjudicateDispute(disputeId, {
            outcome,
            adjudicationNotes: rationale,
            revisedScore
        });
        showToast('Dispute adjudicated successfully', 'success');
        closeModal('modal-adjudicate-dispute');
        await loadInitialData();
    } catch (err) {
        showToast(`Adjudication failed: ${err.message}`, 'error');
    }
}

async function handleCreateCalibrationSubmit(e) {
    e.preventDefault();
    const title = document.getElementById('cal-title-input')?.value?.trim();
    const ticketRef = document.getElementById('cal-ticket-ref-input')?.value?.trim();
    const reviewersRaw = document.getElementById('cal-reviewers-input')?.value?.trim();

    const reviewerIds = reviewersRaw.split(',')
        .map(s => parseInt(s.trim(), 10))
        .filter(n => !isNaN(n) && n > 0);

    try {
        await api.createCalibrationSession({
            title,
            sampleTicketReference: ticketRef,
            formCode: 'SQF-GENERAL-SUPPORT',
            formVersionId: 1,
            reviewerIds
        });
        showToast('Calibration session scheduled', 'success');
        closeModal('modal-create-calibration');
        await loadCalibrations();
        await loadDashboardMetrics();
    } catch (err) {
        showToast(`Calibration creation failed: ${err.message}`, 'error');
    }
}

// -------------------------------------------------------------
// UI Utilities (Modals, Toasts)
// -------------------------------------------------------------
function openModal(id) {
    const el = document.getElementById(id);
    if (el) el.style.display = 'block';
}

function closeModal(id) {
    const el = document.getElementById(id);
    if (el) el.style.display = 'none';
}

function showToast(message, type = 'info') {
    announceToScreenReader(message);
    const toast = document.createElement('div');
    toast.className = `ticket-toast ticket-toast-${type}`;
    toast.style.cssText = `
        position: fixed; bottom: 20px; right: 20px; z-index: 99999;
        padding: 10px 16px; border-radius: 6px; font-size: 13px; font-weight: 600;
        box-shadow: 0 4px 12px rgba(0,0,0,0.4);
        background: ${type === 'error' ? '#e11d48' : (type === 'success' ? '#059669' : '#0284c7')};
        color: #ffffff; transition: opacity 0.3s;
    `;
    toast.textContent = message;
    document.body.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 3500);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

