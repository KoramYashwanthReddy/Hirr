/**
 * Module 30 — Candidate Application Attribution & Recruitment Record Linking Frontend Component
 */
const ReferralApplicationLinkingUI = (() => {

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function getLinkageStatusBadgeClass(status) {
        switch (status) {
            case 'LINKED': return 'status-badge-linked';
            case 'UNRESOLVED': return 'status-badge-unresolved';
            case 'CONFLICT': return 'status-badge-conflict';
            case 'SUPERSEDED': return 'status-badge-superseded';
            case 'REVOKED': return 'status-badge-revoked';
            default: return 'status-badge-default';
        }
    }

    function getSourceLabel(source) {
        switch (source) {
            case 'REFERRAL_SUBMISSION': return 'Direct Referral';
            case 'REFERRAL_LINK_CLICK': return 'Referral Link Claim';
            case 'APPLICATION_SUBMISSION': return 'Auto-Linked on Application';
            case 'RECRUITER_MANUAL': return 'Recruiter Linked';
            case 'ADMIN_OVERRIDE': return 'Admin Override';
            default: return source || 'Unknown';
        }
    }

    function renderAttributionBadge(summary) {
        if (!summary) {
            return `
                <div class="attribution-card direct-application" data-test="attribution-card">
                    <span class="attribution-pill direct-pill" data-test="direct-pill">
                        Direct Application (No Referral)
                    </span>
                </div>
            `;
        }

        if (!summary.hasReferral) {
            let conflictBanner = '';
            if (summary.hasPendingConflict) {
                conflictBanner = `
                    <div class="conflict-alert-banner" data-test="conflict-banner">
                        <span class="conflict-icon">⚠️</span>
                        <span class="conflict-msg">${escapeHtml(summary.conflictSummary || 'Pending attribution conflict requires review')}</span>
                        ${summary.canResolveConflict ? '<button class="btn btn-sm btn-outline-warning btn-review-conflict" data-test="btn-review-conflict">Review Conflict</button>' : ''}
                    </div>
                `;
            }

            return `
                <div class="attribution-card direct-application" data-test="attribution-card">
                    <span class="attribution-pill direct-pill" data-test="direct-pill">
                        Direct Application (No Referral)
                    </span>
                    ${conflictBanner}
                </div>
            `;
        }

        const linkage = summary.linkage || {};
        const isAuth = summary.isAuthoritative;
        const sourceLabel = getSourceLabel(summary.attributionSource || linkage.attributionSource);
        const referrerName = linkage.referrerName ? escapeHtml(linkage.referrerName) : 'Employee Referrer';

        let conflictBanner = '';
        if (summary.hasPendingConflict) {
            conflictBanner = `
                <div class="conflict-alert-banner" data-test="conflict-banner">
                    <span class="conflict-icon">⚠️</span>
                    <span class="conflict-msg">${escapeHtml(summary.conflictSummary || 'Conflicting referral claims detected')}</span>
                    ${summary.canResolveConflict ? '<button class="btn btn-sm btn-outline-warning btn-review-conflict" data-test="btn-review-conflict">Resolve Conflict</button>' : ''}
                </div>
            `;
        }

        return `
            <div class="attribution-card attributed-application" data-test="attribution-card">
                <div class="attribution-header">
                    <span class="attribution-pill referral-pill ${isAuth ? 'authoritative' : 'secondary'}" data-test="referral-pill">
                        🤝 Referred by ${referrerName}
                    </span>
                    <span class="attribution-source-tag" data-test="source-tag">${escapeHtml(sourceLabel)}</span>
                    ${isAuth ? '<span class="authoritative-badge" data-test="authoritative-badge">★ Authoritative Attribution</span>' : ''}
                </div>
                <div class="attribution-details">
                    <span class="detail-item"><strong>Ref:</strong> <code>${escapeHtml(linkage.linkageReference || 'N/A')}</code></span>
                    ${linkage.jobTitle ? `<span class="detail-item"><strong>Role:</strong> ${escapeHtml(linkage.jobTitle)}</span>` : ''}
                    ${linkage.companyName ? `<span class="detail-item"><strong>Company:</strong> ${escapeHtml(linkage.companyName)}</span>` : ''}
                </div>
                ${conflictBanner}
            </div>
        `;
    }

    function renderValidationResult(valResult) {
        if (!valResult) return '';

        const isValid = valResult.valid;
        const alertClass = isValid ? 'alert-success' : 'alert-danger';
        const icon = isValid ? '✓' : '⚠️';

        return `
            <div class="alert ${alertClass} validation-result-banner" data-test="validation-result-banner">
                <div class="validation-result-header">
                    <span class="validation-icon">${icon}</span>
                    <strong class="validation-code" data-test="validation-code">${escapeHtml(valResult.validationCode)}</strong>:
                    <span class="validation-msg" data-test="validation-msg">${escapeHtml(valResult.validationMessage)}</span>
                </div>
                ${valResult.conflict ? `
                    <div class="validation-conflict-details mt-2" data-test="validation-conflict-details">
                        <small>Existing Linkage ID: ${valResult.conflict.existingLinkageId || 'N/A'} | Status: ${escapeHtml(valResult.conflict.conflictStatus || 'PENDING')}</small>
                    </div>
                ` : ''}
            </div>
        `;
    }

    function renderConflictResolutionModal(conflict) {
        if (!conflict) return '';

        return `
            <div class="modal-dialog-backdrop" id="conflict-modal-backdrop" data-test="conflict-modal">
                <div class="modal-dialog-content">
                    <div class="modal-dialog-header">
                        <h4 class="modal-title">Resolve Attribution Conflict (${escapeHtml(conflict.conflictReference || 'CNF')})</h4>
                        <button class="btn-close" id="btn-close-conflict-modal">&times;</button>
                    </div>
                    <div class="modal-dialog-body">
                        <div class="conflict-meta-box">
                            <p><strong>Conflict Type:</strong> <span class="badge badge-warning" data-test="conflict-type">${escapeHtml(conflict.conflictType)}</span></p>
                            <p><strong>Job Application ID:</strong> <code>${conflict.jobApplicationId}</code></p>
                            <p><strong>Existing Linkage ID:</strong> <code>${conflict.existingLinkageId || 'None'}</code></p>
                            <p><strong>Competing Submission ID:</strong> <code>${conflict.competingReferralSubmissionId || 'None'}</code></p>
                            <p><strong>Details:</strong> <em>${escapeHtml(conflict.conflictDetails || 'None')}</em></p>
                        </div>
                        <div class="form-group mt-3">
                            <label for="resolution-decision-select"><strong>Resolution Decision:</strong></label>
                            <select id="resolution-decision-select" class="form-control" data-test="decision-select">
                                <option value="PRESERVE_EXISTING">PRESERVE_EXISTING — Keep current authoritative attribution</option>
                                <option value="REASSIGN_TO_COMPETING">REASSIGN_TO_COMPETING — Reassign to competing referral</option>
                                <option value="REJECT_BOTH">REJECT_BOTH — Mark direct application without referral</option>
                            </select>
                        </div>
                        <div class="form-group mt-3">
                            <label for="resolution-reason-input"><strong>Resolution Reason / Justification:</strong></label>
                            <textarea id="resolution-reason-input" class="form-control" rows="3" placeholder="Provide reason for resolution decision..." data-test="resolution-reason"></textarea>
                        </div>
                    </div>
                    <div class="modal-dialog-footer mt-3">
                        <button class="btn btn-secondary" id="btn-cancel-conflict">Cancel</button>
                        <button class="btn btn-primary" id="btn-submit-conflict-resolution" data-test="btn-submit-resolution">Submit Decision</button>
                    </div>
                </div>
            </div>
        `;
    }

    function renderLinkageHistory(historyList) {
        if (!historyList || historyList.length === 0) {
            return '<div class="empty-history" data-test="empty-history"><p>No linkage history records found.</p></div>';
        }

        return `
            <div class="linkage-history-table-wrapper" data-test="history-table">
                <table class="table table-sm table-striped">
                    <thead>
                        <tr>
                            <th>Time</th>
                            <th>Event</th>
                            <th>Actor</th>
                            <th>Status Change</th>
                            <th>Notes</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${historyList.map(item => `
                            <tr class="history-row" data-test="history-row">
                                <td>${escapeHtml(item.createdAt || 'N/A')}</td>
                                <td><span class="badge badge-info">${escapeHtml(item.eventType)}</span></td>
                                <td>${escapeHtml(item.actorRole || 'SYSTEM')} (${item.actorUserId || 'Auto'})</td>
                                <td><code>${escapeHtml(item.previousStatus || '-')}</code> &rarr; <code>${escapeHtml(item.newStatus || '-')}</code></td>
                                <td>${escapeHtml(item.notes || '-')}</td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    }

    return {
        escapeHtml,
        getLinkageStatusBadgeClass,
        getSourceLabel,
        renderAttributionBadge,
        renderValidationResult,
        renderConflictResolutionModal,
        renderLinkageHistory
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralApplicationLinkingUI;
}

export default ReferralApplicationLinkingUI;

