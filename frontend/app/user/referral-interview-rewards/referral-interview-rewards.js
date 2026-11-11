/**
 * UI controller for Module 33: Interview Scheduling Events & Conditional Micro-Reward Eligibility
 */
const ReferralInterviewRewardsApp = (() => {
    let api = null;

    function init(apiClient) {
        api = apiClient || (typeof ReferralInterviewRewardsApi !== 'undefined' ? ReferralInterviewRewardsApi : null);
        setupEventListeners();
        loadPendingReviews();
    }

    function setupEventListeners() {
        const btnLookup = document.getElementById('btn-lookup-interview');
        if (btnLookup) {
            btnLookup.addEventListener('click', () => {
                const interviewId = document.getElementById('input-interview-id').value;
                if (interviewId) {
                    lookupInterview(interviewId);
                }
            });
        }

        const btnRefresh = document.getElementById('btn-refresh');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => {
                loadPendingReviews();
            });
        }

        const btnCloseExp = document.getElementById('btn-close-explanation');
        if (btnCloseExp) {
            btnCloseExp.addEventListener('click', () => {
                const section = document.getElementById('explanation-section');
                if (section) section.style.display = 'none';
            });
        }
    }

    async function lookupInterview(interviewId) {
        const container = document.getElementById('lookup-result');
        if (!container) return;

        try {
            container.style.display = 'block';
            container.innerHTML = '<p style="color: #64748b;">Evaluating interview reward eligibility...</p>';

            const data = await api.getEligibilityForInterview(interviewId);
            if (!data) {
                container.innerHTML = '<p style="color: #64748b;">No referral reward eligibility record found for this interview.</p>';
                return;
            }

            renderEligibilityDetail(container, data);
        } catch (err) {
            container.innerHTML = `<p style="color: #dc2626;">Error: ${err.message}</p>`;
        }
    }

    function formatMicroRewardCredits(item) {
        if (!item) return '0.00 Hirr Credits';
        const isLegacyMonetary = item.rewardUnitType === 'LEGACY_MONETARY' ||
            (!item.rewardUnitType && (item.creditRewardQuantity === undefined || item.creditRewardQuantity === null || Number(item.creditRewardQuantity) === 0) && Number(item.rewardAmount) > 0);
        if (isLegacyMonetary) {
            const amt = Number(item.rewardAmount ?? 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
            return `${item.currency || 'USD'} ${amt} (Legacy Monetary)`;
        }
        const credits = item.creditRewardQuantity !== undefined && item.creditRewardQuantity !== null && Number(item.creditRewardQuantity) > 0
            ? Number(item.creditRewardQuantity)
            : Number(item.rewardAmount ?? 0);
        return `${credits.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} Hirr Credits`;
    }

    function resolveCreditLifecycleState(item) {
        if (!item) return 'EVALUATING';
        if (item.creditLifecycleState) return item.creditLifecycleState;
        if (item.status === 'ELIGIBLE') return 'PENDING';
        if (item.status === 'REVOKED') return 'REVERSED';
        if (item.status === 'INELIGIBLE') return 'CANCELLED';
        if (item.status === 'REQUIRES_REVIEW') return 'SUSPENDED_FRAUD_REVIEW';
        return 'EVALUATING';
    }

    function renderEligibilityDetail(container, item) {
        const badgeClass = getBadgeClass(item.status);
        const creditState = resolveCreditLifecycleState(item);
        const creditDisplay = formatMicroRewardCredits(item);
        container.innerHTML = `
            <div class="reward-grid" style="margin-top: 16px;">
                <div class="reward-stat-card">
                    <span class="reward-stat-label">Recruitment Eligibility Status</span>
                    <span class="reward-stat-value"><span class="status-badge ${badgeClass}">${item.status}</span></span>
                </div>
                <div class="reward-stat-card">
                    <span class="reward-stat-label">Hirr Credits Lifecycle</span>
                    <span class="reward-stat-value" style="font-size: 15px;">${creditState}${item.creditAwardReference ? ` (${item.creditAwardReference})` : ''}</span>
                </div>
                <div class="reward-stat-card">
                    <span class="reward-stat-label">Milestone</span>
                    <span class="reward-stat-value" style="font-size: 16px;">${item.qualifyingMilestone}</span>
                </div>
                <div class="reward-stat-card">
                    <span class="reward-stat-label">Conditional Reward (Hirr Credits)</span>
                    <span class="reward-stat-value">${creditDisplay}</span>
                </div>
            </div>
            <div style="margin-top: 12px; font-size: 14px;">
                <strong>Decision Reason:</strong> ${item.decisionReason || 'N/A'}
            </div>
            <div class="action-bar">
                <button class="btn btn-secondary" onclick="ReferralInterviewRewardsApp.viewExplanation(${item.id})">View Explainable Checklist</button>
                <button class="btn btn-primary" onclick="ReferralInterviewRewardsApp.triggerReevaluation(${item.id})">Re-Evaluate</button>
            </div>
        `;
    }

    async function viewExplanation(eligibilityId) {
        const section = document.getElementById('explanation-section');
        const content = document.getElementById('explanation-content');
        if (!section || !content) return;

        try {
            section.style.display = 'block';
            content.innerHTML = '<p style="color: #64748b;">Loading decision breakdown...</p>';

            const exp = await api.getDecisionExplanation(eligibilityId);
            renderExplanation(content, exp);
        } catch (err) {
            content.innerHTML = `<p style="color: #dc2626;">Error: ${err.message}</p>`;
        }
    }

    function renderExplanation(container, exp) {
        const checklistHtml = (exp.checklist || []).map(item => `
            <div class="checklist-item">
                <div class="checklist-icon ${item.passed ? 'pass' : 'fail'}">
                    ${item.passed ? '✓' : '✗'}
                </div>
                <div class="checklist-body">
                    <div class="checklist-title">${item.checkName}</div>
                    <div class="checklist-desc">${item.details}</div>
                </div>
            </div>
        `).join('');

        container.innerHTML = `
            <div style="margin-bottom: 16px;">
                <p><strong>Overall Determination:</strong> <span class="status-badge ${getBadgeClass(exp.finalStatus)}">${exp.finalStatus}</span></p>
                <p><strong>Rationale:</strong> ${exp.overallRationale || 'N/A'}</p>
                <p style="font-size: 12px; color: #64748b;">Evaluated at: ${exp.evaluatedAt || 'N/A'}</p>
            </div>
            <div class="checklist-container">
                <h4 style="margin: 0 0 10px 0;">Validation Criteria</h4>
                ${checklistHtml}
            </div>
        `;
    }

    async function triggerReevaluation(eligibilityId) {
        try {
            const updated = await api.reevaluateEligibility(eligibilityId);
            alert(`Re-evaluation complete. New status: ${updated.status}`);
            loadPendingReviews();
            if (updated.interviewId) {
                lookupInterview(updated.interviewId);
            }
        } catch (err) {
            alert(`Failed to re-evaluate: ${err.message}`);
        }
    }

    async function loadPendingReviews() {
        const tbody = document.getElementById('pending-table-body');
        const badge = document.getElementById('pending-count-badge');
        if (!tbody) return;

        try {
            const pageData = await api.listPendingReview();
            const items = pageData.content || [];

            if (badge) {
                badge.textContent = `${pageData.totalElements || items.length} Pending`;
            }

            if (items.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #64748b;">No pending review cases.</td></tr>';
                return;
            }

            tbody.innerHTML = items.map(item => `
                <tr>
                    <td>${item.id}</td>
                    <td>${item.interviewId}</td>
                    <td>${item.referralSubmissionId}</td>
                    <td>${item.qualifyingMilestone}</td>
                    <td><strong>${formatMicroRewardCredits(item)}</strong></td>
                    <td><span class="status-badge">${resolveCreditLifecycleState(item)}</span></td>
                    <td>${item.decisionReason || 'Flagged for review'}</td>
                    <td>
                        <button class="btn btn-success" style="padding: 4px 8px; font-size: 11px;" onclick="ReferralInterviewRewardsApp.resolveCase(${item.id}, 'ELIGIBLE')">Approve</button>
                        <button class="btn btn-danger" style="padding: 4px 8px; font-size: 11px;" onclick="ReferralInterviewRewardsApp.resolveCase(${item.id}, 'INELIGIBLE')">Reject</button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="color: #dc2626;">Failed to load pending queue: ${err.message}</td></tr>`;
        }
    }

    async function resolveCase(eligibilityId, targetStatus) {
        const reason = prompt(`Enter resolution notes for marking this record ${targetStatus}:`);
        if (!reason) return;

        try {
            await api.resolvePendingEligibility(eligibilityId, {
                status: targetStatus,
                resolutionReason: reason
            });
            alert(`Eligibility record ${eligibilityId} resolved as ${targetStatus}.`);
            loadPendingReviews();
        } catch (err) {
            alert(`Failed to resolve case: ${err.message}`);
        }
    }

    function getBadgeClass(status) {
        switch ((status || '').toUpperCase()) {
            case 'ELIGIBLE': return 'eligible';
            case 'INELIGIBLE': return 'ineligible';
            case 'REQUIRES_REVIEW': return 'requires-review';
            case 'REVOKED': return 'revoked';
            default: return '';
        }
    }

    return {
        init,
        lookupInterview,
        viewExplanation,
        triggerReevaluation,
        loadPendingReviews,
        resolveCase,
        getBadgeClass,
        formatMicroRewardCredits,
        resolveCreditLifecycleState
    };
})();

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        ReferralInterviewRewardsApp.init();
    });
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ReferralInterviewRewardsApp };
}

export default ReferralInterviewRewardsApp;
export { ReferralInterviewRewardsApp };
