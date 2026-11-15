/**
 * HirrApp Module 102 — Privacy Requests, Retention, Redaction & Deletion
 * Frontend Controller
 */
import { SupportPrivacyApi } from './support-privacy.api.js';

let currentReviewRequestId = null;
let currentReleaseHoldId = null;
let currentDryRunPolicyId = null;

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    refreshAll();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const targetPane = document.getElementById(tabId);
            if (targetPane) {
                targetPane.classList.add('active');
            }
        });
    });
}

function initModals() {
    document.querySelectorAll('.modal-close').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.modal-overlay').forEach(m => m.classList.remove('open'));
        });
    });

    document.querySelectorAll('.modal-overlay').forEach(overlay => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) {
                overlay.classList.remove('open');
            }
        });
    });

    // Review decision toggle
    const reviewDecision = document.getElementById('reviewDecision');
    if (reviewDecision) {
        reviewDecision.addEventListener('change', () => {
            const group = document.getElementById('rejectionReasonGroup');
            if (group) {
                group.style.display = reviewDecision.value === 'REJECT' ? 'block' : 'none';
            }
        });
    }
}

function bindEvents() {
    // Refresh button
    const btnRefresh = document.getElementById('btnRefreshAll');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', refreshAll);
    }

    // New Request modal trigger
    const btnNewReq = document.getElementById('btnNewRequest');
    if (btnNewReq) {
        btnNewReq.addEventListener('click', () => {
            document.getElementById('modalNewRequest').classList.add('open');
        });
    }

    // Submit Request button
    const btnSubmitReq = document.getElementById('btnSubmitRequestConfirm');
    if (btnSubmitReq) {
        btnSubmitReq.addEventListener('click', handleCreateRequest);
    }

    // Submit Review button
    const btnSubmitRev = document.getElementById('btnSubmitReviewConfirm');
    if (btnSubmitRev) {
        btnSubmitRev.addEventListener('click', handleSubmitReview);
    }

    // New Hold modal trigger
    const btnNewHold = document.getElementById('btnNewHold');
    if (btnNewHold) {
        btnNewHold.addEventListener('click', () => {
            document.getElementById('modalNewHold').classList.add('open');
        });
    }

    // Submit Hold button
    const btnSubmitHold = document.getElementById('btnSubmitHoldConfirm');
    if (btnSubmitHold) {
        btnSubmitHold.addEventListener('click', handleCreateHold);
    }

    // Release Hold button
    const btnConfirmRel = document.getElementById('btnConfirmReleaseHold');
    if (btnConfirmRel) {
        btnConfirmRel.addEventListener('click', handleReleaseHold);
    }

    // Discovery button
    const btnDisc = document.getElementById('btnRunDiscovery');
    if (btnDisc) {
        btnDisc.addEventListener('click', handleRunDiscovery);
    }

    // Dismiss Dry Run
    const btnDismissDry = document.getElementById('btnDismissDryRun');
    if (btnDismissDry) {
        btnDismissDry.addEventListener('click', () => {
            document.getElementById('dryRunResultsContainer').style.display = 'none';
            currentDryRunPolicyId = null;
        });
    }

    // Confirm Execute Purge
    const btnExecutePurge = document.getElementById('btnConfirmExecutePurge');
    if (btnExecutePurge) {
        btnExecutePurge.addEventListener('click', handleExecutePurge);
    }

    // Filters
    const filterStatus = document.getElementById('filterRequestStatus');
    if (filterStatus) {
        filterStatus.addEventListener('change', loadRequests);
    }
}

async function refreshAll() {
    await Promise.all([
        loadRequests(),
        loadPolicies(),
        loadLegalHolds(),
        loadAuditTrail()
    ]);
}

async function loadRequests() {
    const tbody = document.getElementById('requestsTableBody');
    const status = document.getElementById('filterRequestStatus')?.value || '';
    const company = document.getElementById('filterRequestCompany')?.value || '';

    try {
        const requests = await SupportPrivacyApi.listPrivacyRequests({ status, companyScope: company });
        const activeCount = requests.filter(r => !['COMPLETED', 'REJECTED', 'CANCELLED'].includes(r.status)).length;
        
        const kpiActive = document.getElementById('kpiActiveRequests');
        if (kpiActive) kpiActive.textContent = activeCount;

        if (!requests || requests.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color: var(--text-muted);">No privacy requests found.</td></tr>';
            return;
        }

        tbody.innerHTML = requests.map(r => `
            <tr>
                <td><strong>${escapeHtml(r.requestId)}</strong></td>
                <td>${escapeHtml(r.subjectIdentifier)}</td>
                <td><span class="badge badge-module">${escapeHtml(r.category)}</span></td>
                <td><span class="status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml(r.status)}</span></td>
                <td>${escapeHtml(r.companyScope || 'GLOBAL')}</td>
                <td>${r.isIdentityVerified ? '<span style="color: #34d399;">✓ Yes</span>' : '<span style="color: #f87171;">✕ No</span>'}</td>
                <td>${r.processedRecordsCount} / ${r.discoveredRecordsCount}</td>
                <td>${formatDate(r.createdAt)}</td>
                <td>
                    <div style="display: flex; gap: 6px;">
                        ${!r.isIdentityVerified ? `<button class="btn btn-secondary btn-sm" onclick="window.verifyRequest('${escapeHtml(r.requestId)}')">Verify</button>` : ''}
                        ${['VERIFIED', 'UNDER_REVIEW'].includes(r.status) ? `<button class="btn btn-primary btn-sm" onclick="window.openReviewModal('${escapeHtml(r.requestId)}')">Review</button>` : ''}
                        ${r.status === 'APPROVED' ? `<button class="btn btn-danger btn-sm" onclick="window.processRequest('${escapeHtml(r.requestId)}')">Process</button>` : ''}
                    </div>
                </td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="color: var(--danger); text-align: center;">Error loading requests: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadPolicies() {
    const tbody = document.getElementById('policiesTableBody');
    try {
        const policies = await SupportPrivacyApi.listRetentionPolicies();
        const kpiPolicies = document.getElementById('kpiRetentionPolicies');
        if (kpiPolicies) kpiPolicies.textContent = policies.length;

        if (!policies || policies.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--text-muted);">No retention policies found.</td></tr>';
            return;
        }

        tbody.innerHTML = policies.map(p => `
            <tr>
                <td><strong>${escapeHtml(p.policyId)}</strong></td>
                <td>${escapeHtml(p.policyName)}</td>
                <td><span class="badge badge-module">${escapeHtml(p.resourceCategory)}</span></td>
                <td>${p.retentionDurationDays} days</td>
                <td>${escapeHtml(p.retentionAnchor)}</td>
                <td><span class="badge badge-phase">${escapeHtml(p.postRetentionAction)}</span></td>
                <td>${escapeHtml(p.companyScope)}</td>
                <td><span class="status-pill ${p.isActive ? 'status-active' : 'status-released'}">${p.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.runDryRunEvaluation('${escapeHtml(p.policyId)}')">Dry Run</button>
                </td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="color: var(--danger); text-align: center;">Error loading policies: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadLegalHolds() {
    const tbody = document.getElementById('holdsTableBody');
    try {
        const holds = await SupportPrivacyApi.listLegalHolds();
        const activeCount = holds.filter(h => h.status === 'ACTIVE').length;
        const kpiHolds = document.getElementById('kpiActiveHolds');
        if (kpiHolds) kpiHolds.textContent = activeCount;

        if (!holds || holds.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--text-muted);">No legal holds on file.</td></tr>';
            return;
        }

        tbody.innerHTML = holds.map(h => `
            <tr>
                <td><strong>${escapeHtml(h.holdId)}</strong></td>
                <td>${escapeHtml(h.holdName)}</td>
                <td><span class="badge badge-module">${escapeHtml(h.targetResourceType)}</span></td>
                <td><code>${escapeHtml(h.targetIdentifier)}</code></td>
                <td>${escapeHtml(h.companyScope)}</td>
                <td>${escapeHtml(h.reason)}</td>
                <td><span class="status-pill status-${h.status.toLowerCase()}">${escapeHtml(h.status)}</span></td>
                <td>${escapeHtml(h.initiatorEmail)}</td>
                <td>
                    ${h.status === 'ACTIVE' ? `<button class="btn btn-danger btn-sm" onclick="window.openReleaseHoldModal('${escapeHtml(h.holdId)}')">Release</button>` : '<span style="color: var(--text-muted); font-size: 11px;">RELEASED</span>'}
                </td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="color: var(--danger); text-align: center;">Error loading legal holds: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadAuditTrail() {
    const tbody = document.getElementById('auditTableBody');
    try {
        const events = await SupportPrivacyApi.listAuditEvents();
        const kpiEvents = document.getElementById('kpiAuditEvents');
        if (kpiEvents) kpiEvents.textContent = events.length;

        if (!events || events.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No privacy audit events logged.</td></tr>';
            return;
        }

        tbody.innerHTML = events.map(e => `
            <tr>
                <td><code>${escapeHtml(e.eventId)}</code></td>
                <td>${formatDate(e.createdAt)}</td>
                <td><span class="badge badge-module">${escapeHtml(e.eventType)}</span></td>
                <td>${escapeHtml(e.actorEmail)}</td>
                <td>${escapeHtml(e.companyScope)}</td>
                <td>${escapeHtml(e.action)}</td>
                <td><span class="status-pill status-${e.status.toLowerCase()}">${escapeHtml(e.status)}</span></td>
                <td><small class="code-block" style="padding: 2px 6px;">${escapeHtml(e.detailsJson)}</small></td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger); text-align: center;">Error loading audit trail: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function handleCreateRequest() {
    const subject = document.getElementById('reqSubjectIdentifier')?.value;
    const category = document.getElementById('reqCategory')?.value;
    const company = document.getElementById('reqCompanyScope')?.value;
    const notes = document.getElementById('reqNotes')?.value;

    if (!subject) {
        alert('Please provide a subject identifier.');
        return;
    }

    try {
        await SupportPrivacyApi.createPrivacyRequest({
            subjectIdentifier: subject,
            category: category,
            companyScope: company,
            notes: notes
        });
        document.getElementById('modalNewRequest').classList.remove('open');
        await loadRequests();
        await loadAuditTrail();
    } catch (err) {
        alert('Error creating privacy request: ' + err.message);
    }
}

async function handleSubmitReview() {
    if (!currentReviewRequestId) return;
    const decision = document.getElementById('reviewDecision')?.value;
    const rejectionReason = document.getElementById('reviewRejectionReason')?.value;
    const notes = document.getElementById('reviewNotes')?.value;

    try {
        await SupportPrivacyApi.reviewPrivacyRequest(currentReviewRequestId, {
            decision,
            rejectionReason: decision === 'REJECT' ? rejectionReason : null,
            notes
        });
        document.getElementById('modalReviewRequest').classList.remove('open');
        currentReviewRequestId = null;
        await loadRequests();
        await loadAuditTrail();
    } catch (err) {
        alert('Error submitting review: ' + err.message);
    }
}

async function handleCreateHold() {
    const name = document.getElementById('holdName')?.value;
    const resourceType = document.getElementById('holdTargetResourceType')?.value;
    const identifier = document.getElementById('holdTargetIdentifier')?.value;
    const scope = document.getElementById('holdCompanyScope')?.value;
    const reason = document.getElementById('holdReason')?.value;

    if (!name || !identifier || !reason) {
        alert('Please fill all required hold fields.');
        return;
    }

    try {
        await SupportPrivacyApi.createLegalHold({
            holdName: name,
            targetResourceType: resourceType,
            targetIdentifier: identifier,
            companyScope: scope,
            reason: reason
        });
        document.getElementById('modalNewHold').classList.remove('open');
        await loadLegalHolds();
        await loadAuditTrail();
    } catch (err) {
        alert('Error creating legal hold: ' + err.message);
    }
}

async function handleReleaseHold() {
    if (!currentReleaseHoldId) return;
    const releaseNotes = document.getElementById('releaseNotes')?.value;

    if (!releaseNotes) {
        alert('Please provide release notes.');
        return;
    }

    try {
        await SupportPrivacyApi.releaseLegalHold(currentReleaseHoldId, { releaseNotes });
        document.getElementById('modalReleaseHold').classList.remove('open');
        currentReleaseHoldId = null;
        await loadLegalHolds();
        await loadAuditTrail();
    } catch (err) {
        alert('Error releasing legal hold: ' + err.message);
    }
}

async function handleRunDiscovery() {
    const subject = document.getElementById('discoverySubjectInput')?.value;
    const scope = document.getElementById('discoveryCompanyScope')?.value;

    if (!subject) {
        alert('Please enter a subject identifier.');
        return;
    }

    try {
        const disc = await SupportPrivacyApi.discoverPersonalData(subject, scope);
        document.getElementById('discoveryResults').style.display = 'block';
        document.getElementById('discTotal').textContent = disc.totalMatchingRecords;
        document.getElementById('discTickets').textContent = disc.supportTicketsCount;
        document.getElementById('discConversations').textContent = disc.conversationsCount;

        const holdStatus = document.getElementById('discHoldStatus');
        if (disc.isSubjectUnderLegalHold) {
            holdStatus.textContent = 'HELD';
            holdStatus.style.color = '#f87171';
        } else {
            holdStatus.textContent = 'CLEAR';
            holdStatus.style.color = '#34d399';
        }

        const candList = document.getElementById('discCandidateList');
        candList.textContent = (disc.candidateTicketIds && disc.candidateTicketIds.length > 0)
            ? disc.candidateTicketIds.join('\n')
            : 'No matching tickets identified.';

    } catch (err) {
        alert('Error during data discovery: ' + err.message);
    }
}

async function handleExecutePurge() {
    if (!currentDryRunPolicyId) return;
    if (!confirm('Warning: This will execute the post-retention action (Secure Deletion/Anonymization) on all eligible non-held records. Proceed?')) {
        return;
    }

    try {
        const res = await SupportPrivacyApi.executeRetentionPolicy(currentDryRunPolicyId);
        alert(`Retention action executed successfully!\nPurged/Anonymized: ${res.successfullyPurged}\nProtected by Legal Hold: ${res.blockedByHold}`);
        document.getElementById('dryRunResultsContainer').style.display = 'none';
        currentDryRunPolicyId = null;
        await loadAuditTrail();
    } catch (err) {
        alert('Error executing retention purge: ' + err.message);
    }
}

// Global Window Helpers
window.openReviewModal = function(requestId) {
    currentReviewRequestId = requestId;
    const target = document.getElementById('reviewTargetRequestId');
    if (target) target.textContent = requestId;
    document.getElementById('modalReviewRequest').classList.add('open');
};

window.openReleaseHoldModal = function(holdId) {
    currentReleaseHoldId = holdId;
    const target = document.getElementById('releaseTargetHoldId');
    if (target) target.textContent = holdId;
    document.getElementById('modalReleaseHold').classList.add('open');
};

window.verifyRequest = async function(requestId) {
    const token = prompt('Enter the verification token or confirmation code:');
    if (!token) return;
    try {
        await SupportPrivacyApi.verifyIdentity(requestId, { verificationToken: token });
        alert('Identity successfully verified!');
        await loadRequests();
        await loadAuditTrail();
    } catch (err) {
        alert('Verification failed: ' + err.message);
    }
};

window.processRequest = async function(requestId) {
    if (!confirm(`Are you sure you want to process privacy request ${requestId}? This will execute data fulfillment, redaction, or erasure.`)) {
        return;
    }
    try {
        await SupportPrivacyApi.processPrivacyRequest(requestId);
        alert(`Privacy request ${requestId} processed successfully!`);
        await loadRequests();
        await loadAuditTrail();
    } catch (err) {
        alert('Processing failed: ' + err.message);
    }
};

window.runDryRunEvaluation = async function(policyId) {
    try {
        const res = await SupportPrivacyApi.evaluateRetentionPolicy(policyId);
        currentDryRunPolicyId = policyId;

        const container = document.getElementById('dryRunResultsContainer');
        container.style.display = 'block';
        document.getElementById('dryRunTitle').textContent = `Dry-Run Evaluation: ${res.policyName} (${res.policyId})`;
        document.getElementById('dryRunSummary').textContent = res.evaluationSummary;
        document.getElementById('dryRunEligibleCount').textContent = res.eligibleRecordsCount;
        document.getElementById('dryRunBlockedCount').textContent = res.blockedByLegalHoldCount;

        document.getElementById('dryRunEligibleList').textContent = (res.eligibleResourceIds && res.eligibleResourceIds.length > 0)
            ? res.eligibleResourceIds.join('\n')
            : 'None';

        document.getElementById('dryRunBlockedList').textContent = (res.blockedResourceIds && res.blockedResourceIds.length > 0)
            ? res.blockedResourceIds.join('\n')
            : 'None';

        container.scrollIntoView({ behavior: 'smooth' });
    } catch (err) {
        alert('Dry run evaluation failed: ' + err.message);
    }
};

function formatDate(iso) {
    if (!iso) return '--';
    try {
        return new Date(iso).toLocaleString();
    } catch {
        return iso;
    }
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

