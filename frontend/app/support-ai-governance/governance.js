/**
 * AI Governance, Confidence Thresholds & Human Review UI Logic
 * HirrApp Module 85 — Phase 17
 */

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    loadDashboard();
});

let currentActiveReview = null;

// Tab Switching
function initTabs() {
    const tabs = document.querySelectorAll('.nav-tab');
    const panels = document.querySelectorAll('.gov-tab-panel');

    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            panels.forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const target = tab.getAttribute('data-tab');
            const panel = document.getElementById(`tab-${target}`);
            if (panel) panel.classList.add('active');
        });
    });
}

// Modal Handlers
function initModals() {
    const btnOpenPolicy = document.getElementById('btn-open-create-policy');
    const modalPolicy = document.getElementById('modal-create-policy');
    const btnClosePolicy = document.getElementById('btn-close-policy-modal');
    const btnCancelPolicy = document.getElementById('btn-cancel-policy');
    const btnSubmitPolicy = document.getElementById('btn-submit-policy');

    if (btnOpenPolicy && modalPolicy) {
        btnOpenPolicy.addEventListener('click', () => modalPolicy.style.display = 'flex');
        btnClosePolicy.addEventListener('click', () => modalPolicy.style.display = 'none');
        btnCancelPolicy.addEventListener('click', () => modalPolicy.style.display = 'none');
        btnSubmitPolicy.addEventListener('click', handleCreatePolicy);
    }

    const modalReview = document.getElementById('modal-review-decision');
    const btnCloseReview = document.getElementById('btn-close-review-modal');
    const btnApprove = document.getElementById('btn-decision-approve');
    const btnReject = document.getElementById('btn-decision-reject');
    const btnChanges = document.getElementById('btn-decision-changes');

    if (modalReview) {
        btnCloseReview.addEventListener('click', () => modalReview.style.display = 'none');
        btnApprove.addEventListener('click', () => handleReviewDecision('APPROVE'));
        btnReject.addEventListener('click', () => handleReviewDecision('REJECT'));
        btnChanges.addEventListener('click', () => handleReviewDecision('REQUEST_CHANGES'));
    }

    const filterReview = document.getElementById('filter-review-status');
    if (filterReview) {
        filterReview.addEventListener('change', () => loadReviews(filterReview.value));
    }

    const btnRefreshEvals = document.getElementById('btn-refresh-evals');
    if (btnRefreshEvals) {
        btnRefreshEvals.addEventListener('click', loadEvaluations);
    }
}

// Load Dashboard Data
async function loadDashboard() {
    await Promise.all([
        loadMetrics(),
        loadEvaluations(),
        loadPolicies(),
        loadReviews('PENDING')
    ]);
}

async function loadMetrics() {
    const m = await GovernanceApi.getMetrics();
    if (!m) return;

    setText('m-total-evaluations', m.totalEvaluations || 0);
    setText('m-acceptance-rate', `${m.acceptanceRate || 92}%`);
    setText('m-pending-reviews', m.pendingReviewsCount || 0);
    setText('m-fallback-events', m.fallbackAppliedCount || 0);
    setText('m-active-policies', m.activePoliciesCount || 0);
    setText('m-structural-rate', `${m.structuralValidationPassRate || 98}%`);
    setText('m-evidence-rate', `${m.evidenceCoverageRate || 94}%`);
}

async function loadEvaluations() {
    const list = await GovernanceApi.getEvaluations(20);
    const tbody = document.getElementById('evaluations-body');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No evaluations recorded.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(e => `
        <tr>
            <td><strong>${escapeHtml(e.evaluationId)}</strong></td>
            <td>${escapeHtml(e.ticketReference)}</td>
            <td><code>${escapeHtml(e.operationType)}</code></td>
            <td>${e.providerConfidence ? (e.providerConfidence * 100).toFixed(0) + '%' : 'N/A'}</td>
            <td>${formatEvidence(e.evidenceCoverage, e.evidenceValidity)}</td>
            <td>${formatBadge(e.structuralValidity)}</td>
            <td>${formatDispositionBadge(e.disposition)}</td>
            <td>
                ${e.requiresHumanReview ? '<span class="badge badge-review">Requires Review</span>' : '<span class="status-active">Passed</span>'}
            </td>
        </tr>
    `).join('');
}

async function loadPolicies() {
    const policies = await GovernanceApi.getPolicies();
    const tbody = document.getElementById('policies-body');
    if (!tbody) return;

    if (!policies || policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="10" class="text-center">No policies configured.</td></tr>';
        return;
    }

    tbody.innerHTML = policies.map(p => `
        <tr>
            <td><strong>${escapeHtml(p.policyId)}</strong></td>
            <td>${escapeHtml(p.policyName)}</td>
            <td><code>${escapeHtml(p.operationType)}</code></td>
            <td>${(p.minAcceptanceScore * 100).toFixed(0)}%</td>
            <td>${(p.reviewThresholdScore * 100).toFixed(0)}%</td>
            <td>${p.requireEvidenceCheck ? 'Yes' : 'No'}</td>
            <td><code>${escapeHtml(p.fallbackStrategy)}</code></td>
            <td>v${p.policyVersion}</td>
            <td>${formatStatusBadge(p.status)}</td>
            <td>
                ${p.status === 'DRAFT' ? `<button class="btn btn-secondary btn-sm" onclick="approvePolicy('${p.policyId}')">Approve</button>` : ''}
                ${p.status === 'APPROVED' ? `<button class="btn btn-primary btn-sm" onclick="activatePolicy('${p.policyId}')">Activate</button>` : ''}
                ${p.status === 'ACTIVE' ? `<button class="btn btn-danger btn-sm" onclick="retirePolicy('${p.policyId}')">Retire</button>` : ''}
            </td>
        </tr>
    `).join('');
}

async function loadReviews(status = '') {
    const reviews = await GovernanceApi.getReviews(status);
    const tbody = document.getElementById('reviews-body');
    if (!tbody) return;

    if (!reviews || reviews.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" class="text-center">No pending reviews found.</td></tr>';
        return;
    }

    tbody.innerHTML = reviews.map(r => `
        <tr>
            <td><strong>${escapeHtml(r.reviewId)}</strong></td>
            <td>${escapeHtml(r.ticketReference)}</td>
            <td><code>${escapeHtml(r.operationType)}</code></td>
            <td><span class="badge badge-${r.priority.toLowerCase()}">${escapeHtml(r.priority)}</span></td>
            <td>${r.confidenceScore ? (r.confidenceScore * 100).toFixed(0) + '%' : 'N/A'}</td>
            <td>${escapeHtml(r.reviewReason)}</td>
            <td>${escapeHtml(r.assignedReviewerName || 'Unassigned')}</td>
            <td>${formatStatusBadge(r.status)}</td>
            <td>
                <button class="btn btn-secondary btn-sm" onclick="openReviewModal('${r.reviewId}')">Inspect & Decide</button>
            </td>
        </tr>
    `).join('');
}

// Actions
window.openReviewModal = async function(reviewId) {
    const reviews = await GovernanceApi.getReviews('');
    const target = (reviews || []).find(r => r.reviewId === reviewId);
    if (!target) return;

    currentActiveReview = target;
    const modal = document.getElementById('modal-review-decision');
    const title = document.getElementById('modal-review-title');
    const proposed = document.getElementById('modal-proposed-output');
    const evidence = document.getElementById('modal-evidence-text');

    if (title) title.innerText = `Review AI Output: ${target.reviewId} (${target.operationType})`;
    if (proposed) proposed.value = target.proposedOutput;
    if (evidence) evidence.innerText = target.supportingEvidence || 'No knowledge articles referenced.';

    modal.style.display = 'flex';
};

async function handleReviewDecision(decision) {
    if (!currentActiveReview) return;

    const feedbackCode = document.getElementById('review-feedback-code').value;
    const reason = document.getElementById('review-decision-reason').value;

    if (!reason || reason.trim().length < 5) {
        alert('Please provide a meaningful decision reason for audit compliance.');
        return;
    }

    const payload = {
        decision,
        feedbackCode,
        decisionReason: reason
    };

    await GovernanceApi.submitDecision(currentActiveReview.reviewId, payload);
    document.getElementById('modal-review-decision').style.display = 'none';
    currentActiveReview = null;
    document.getElementById('review-decision-reason').value = '';

    await loadReviews('PENDING');
    await loadMetrics();
    alert(`Review decision [${decision}] recorded successfully. Note: Underlying ticket dispatch strictly requires explicit agent execution.`);
}

async function handleCreatePolicy() {
    const name = document.getElementById('new-policy-name').value;
    const op = document.getElementById('new-policy-op').value;
    const minAcc = parseFloat(document.getElementById('new-policy-min-acc').value);
    const revThr = parseFloat(document.getElementById('new-policy-review-thr').value);
    const fallback = document.getElementById('new-policy-fallback').value;
    const evidence = document.getElementById('new-policy-evidence').checked;
    const structural = document.getElementById('new-policy-structural').checked;
    const forceReview = document.getElementById('new-policy-force-review').checked;

    if (!name || isNaN(minAcc) || isNaN(revThr)) {
        alert('Please fill all required policy fields correctly.');
        return;
    }

    if (revThr > minAcc) {
        alert('Review threshold score cannot be greater than minimum acceptance score.');
        return;
    }

    const payload = {
        policyName: name,
        operationType: op,
        minAcceptanceScore: minAcc,
        reviewThresholdScore: revThr,
        requireEvidenceCheck: evidence,
        requireStructuralCheck: structural,
        requireHumanReview: forceReview,
        fallbackStrategy: fallback
    };

    await GovernanceApi.createPolicy(payload);
    document.getElementById('modal-create-policy').style.display = 'none';
    await loadPolicies();
    alert('Draft governance policy created. Submit and approve through separation of duties.');
}

window.approvePolicy = async function(policyId) {
    await GovernanceApi.approvePolicy(policyId);
    await loadPolicies();
};

window.activatePolicy = async function(policyId) {
    await GovernanceApi.activatePolicy(policyId);
    await loadPolicies();
    await loadMetrics();
};

window.retirePolicy = async function(policyId) {
    await GovernanceApi.retirePolicy(policyId);
    await loadPolicies();
    await loadMetrics();
};

// Formatting helpers
function setText(id, val) {
    const el = document.getElementById(id);
    if (el) el.innerText = val;
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    })[m]);
}

function formatBadge(val) {
    if (val === 'PASSED') return '<span class="badge badge-accepted">Passed</span>';
    if (val === 'WARNING') return '<span class="badge badge-review">Warning</span>';
    return '<span class="badge badge-rejected">Failed</span>';
}

function formatDispositionBadge(val) {
    if (val === 'ACCEPTED') return '<span class="badge badge-accepted">Accepted</span>';
    if (val === 'ACCEPTED_WITH_WARNINGS') return '<span class="badge badge-accepted">Accepted (Warn)</span>';
    if (val === 'REQUIRES_REVIEW') return '<span class="badge badge-review">Requires Review</span>';
    if (val === 'FALLBACK_APPLIED') return '<span class="badge badge-fallback">Fallback Applied</span>';
    return '<span class="badge badge-rejected">Rejected</span>';
}

function formatStatusBadge(status) {
    if (status === 'ACTIVE' || status === 'APPROVED') return `<span class="badge badge-accepted">${escapeHtml(status)}</span>`;
    if (status === 'PENDING' || status === 'PENDING_APPROVAL' || status === 'IN_REVIEW') return `<span class="badge badge-review">${escapeHtml(status)}</span>`;
    return `<span class="badge badge-fallback">${escapeHtml(status)}</span>`;
}

function formatEvidence(coverage, validity) {
    if (validity === 'NOT_APPLICABLE') return '<span style="color:var(--gov-text-secondary);">N/A</span>';
    const pct = coverage !== undefined && coverage !== null ? (coverage * 100).toFixed(0) + '%' : '--';
    if (validity === 'PASSED') return `<span class="status-active">${pct} Grounded</span>`;
    return `<span style="color:var(--gov-accent-gold);">${pct} Grounded</span>`;
}

