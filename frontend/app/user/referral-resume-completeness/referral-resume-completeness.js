/**
 * Module 29 — Resume Completeness Validation & Referral Eligibility Gate Frontend Component
 */
const ReferralResumeCompletenessUI = (() => {

    function getCompletenessBadgeClass(status) {
        switch (status) {
            case 'COMPLETE': return 'status-badge-complete';
            case 'INCOMPLETE': return 'status-badge-incomplete';
            case 'PENDING': return 'status-badge-pending';
            case 'REQUIRES_REVIEW': return 'status-badge-review';
            case 'ERROR': return 'status-badge-error';
            default: return 'status-badge-default';
        }
    }

    function getEligibilityBadgeClass(status) {
        switch (status) {
            case 'ELIGIBLE': return 'status-badge-eligible';
            case 'INELIGIBLE': return 'status-badge-ineligible';
            case 'PENDING': return 'status-badge-pending';
            case 'REQUIRES_REVIEW': return 'status-badge-review';
            default: return 'status-badge-default';
        }
    }

    function renderCompletenessBadge(validation) {
        if (!validation) return '<span class="status-badge status-badge-default">Not Evaluated</span>';

        const compClass = getCompletenessBadgeClass(validation.completenessStatus);
        const eligClass = getEligibilityBadgeClass(validation.eligibilityStatus);

        return `
            <div class="completeness-badges-wrapper">
                <span class="status-badge ${compClass}" data-test="completeness-badge">
                    ${escapeHtml(validation.completenessStatus)}
                </span>
                <span class="status-badge ${eligClass}" data-test="eligibility-badge">
                    ${escapeHtml(validation.eligibilityStatus)}
                </span>
            </div>
        `;
    }

    function renderRemediationBanner(remediation) {
        if (!remediation) return '';

        const canSubmit = remediation.canSubmitReferral;
        const bannerType = canSubmit ? 'success' : (remediation.completenessStatus === 'PENDING' ? 'info' : 'warning');

        let blockingHtml = '';
        if (remediation.blockingIssues && remediation.blockingIssues.length > 0) {
            blockingHtml = `
                <div class="remediation-section blocking-section" data-test="blocking-issues">
                    <h4 class="section-title text-danger">Required to Submit (${remediation.blockingIssues.length})</h4>
                    <ul class="remediation-list">
                        ${remediation.blockingIssues.map(item => `
                            <li class="remediation-item blocking-item">
                                <span class="rule-title font-weight-bold">${escapeHtml(item.ruleName)}</span>:
                                <span class="guidance-text">${escapeHtml(item.guidance)}</span>
                            </li>
                        `).join('')}
                    </ul>
                </div>
            `;
        }

        let warningsHtml = '';
        if (remediation.warnings && remediation.warnings.length > 0) {
            warningsHtml = `
                <div class="remediation-section warning-section" data-test="warning-issues">
                    <h4 class="section-title text-warning">Recommended Improvements (${remediation.warnings.length})</h4>
                    <ul class="remediation-list">
                        ${remediation.warnings.map(item => `
                            <li class="remediation-item warning-item">
                                <span class="rule-title font-weight-bold">${escapeHtml(item.ruleName)}</span>:
                                <span class="guidance-text">${escapeHtml(item.guidance)}</span>
                            </li>
                        `).join('')}
                    </ul>
                </div>
            `;
        }

        return `
            <div class="alert-banner banner-${bannerType}" data-test="remediation-banner">
                <div class="banner-header">
                    <span class="banner-icon">${canSubmit ? '✓' : '⚠️'}</span>
                    <strong class="banner-summary" data-test="remediation-summary">${escapeHtml(remediation.summaryMessage)}</strong>
                </div>
                ${blockingHtml}
                ${warningsHtml}
                <div class="banner-action-gate mt-3">
                    <button class="btn btn-primary" id="btn-submit-referral" ${canSubmit ? '' : 'disabled'} data-test="btn-submit-referral">
                        ${canSubmit ? 'Submit Referral Now' : 'Complete Required Items to Submit'}
                    </button>
                </div>
            </div>
        `;
    }

    function renderRuleChecklist(ruleResults) {
        if (!ruleResults || ruleResults.length === 0) {
            return '<div class="empty-rules">No rule results evaluated yet.</div>';
        }

        return `
            <div class="rule-checklist-container" data-test="rule-checklist">
                <table class="table rule-checklist-table">
                    <thead>
                        <tr>
                            <th>Rule Name</th>
                            <th>Severity</th>
                            <th>Outcome</th>
                            <th>Condition</th>
                            <th>Found Value</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${ruleResults.map(r => {
                            const outcomeClass = r.outcome === 'PASS' ? 'outcome-pass' : (r.outcome === 'WARNING' ? 'outcome-warn' : 'outcome-fail');
                            return `
                                <tr class="rule-row" data-rule="${escapeHtml(r.ruleCode)}">
                                    <td class="rule-name-cell font-weight-bold">${escapeHtml(r.ruleName)}</td>
                                    <td><span class="badge severity-badge severity-${escapeHtml(r.severity ? r.severity.toLowerCase() : 'blocking')}">${escapeHtml(r.severity)}</span></td>
                                    <td><span class="badge outcome-badge ${outcomeClass}">${escapeHtml(r.outcome)}</span></td>
                                    <td class="condition-cell text-muted">${escapeHtml(r.expectedCondition || '-')}</td>
                                    <td class="actual-cell">${escapeHtml(r.actualValue || '-')}</td>
                                </tr>
                            `;
                        }).join('')}
                    </tbody>
                </table>
            </div>
        `;
    }

    function renderPolicyProvenance(validation) {
        if (!validation) return '';
        return `
            <div class="provenance-metadata text-muted small" data-test="policy-provenance">
                <span>Policy: <strong>${escapeHtml(validation.policyName || 'Default')} (v${validation.policyVersion})</strong></span> |
                <span>Validation Ref: <code>${escapeHtml(validation.validationReference)}</code></span> |
                <span>Evaluated: ${new Date(validation.evaluatedAt).toLocaleString()}</span>
                ${validation.isStale ? '<span class="badge badge-warning ml-2">STALE (Re-evaluation recommended)</span>' : ''}
            </div>
        `;
    }

    function escapeHtml(text) {
        if (text === null || text === undefined) return '';
        return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    return {
        getCompletenessBadgeClass,
        getEligibilityBadgeClass,
        renderCompletenessBadge,
        renderRemediationBanner,
        renderRuleChecklist,
        renderPolicyProvenance,
        escapeHtml
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralResumeCompletenessUI;
}

export default ReferralResumeCompletenessUI;

