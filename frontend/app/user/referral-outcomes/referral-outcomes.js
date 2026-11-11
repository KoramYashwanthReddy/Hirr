import ReferralOutcomesApi from './referral-outcomes.api.js';

document.addEventListener('DOMContentLoaded', () => {
    const appIdInput = document.getElementById('appIdInput');
    const reasonCategorySelect = document.getElementById('reasonCategorySelect');
    const reasonDetailsInput = document.getElementById('reasonDetailsInput');
    const interviewIdInput = document.getElementById('interviewIdInput');
    const offerIdInput = document.getElementById('offerIdInput');
    const jobIdInput = document.getElementById('jobIdInput');

    const btnRejectApp = document.getElementById('btnRejectApp');
    const btnWithdrawApp = document.getElementById('btnWithdrawApp');
    const btnCancelInterview = document.getElementById('btnCancelInterview');
    const btnRecordNoShow = document.getElementById('btnRecordNoShow');
    const btnWithdrawOffer = document.getElementById('btnWithdrawOffer');
    const btnCancelJob = document.getElementById('btnCancelJob');
    const btnLookupOutcomes = document.getElementById('btnLookupOutcomes');

    // Early termination inputs
    const joiningConfirmIdInput = document.getElementById('joiningConfirmIdInput');
    const effectiveDateInput = document.getElementById('effectiveDateInput');
    const termTypeSelect = document.getElementById('termTypeSelect');
    const reqRetentionDaysInput = document.getElementById('reqRetentionDaysInput');
    const termNotesInput = document.getElementById('termNotesInput');
    const btnRecordEarlyTerm = document.getElementById('btnRecordEarlyTerm');

    const btnLoadPendingReviews = document.getElementById('btnLoadPendingReviews');
    const outcomesContainer = document.getElementById('outcomesContainer');
    const pendingReviewContainer = document.getElementById('pendingReviewContainer');

    const explanationModal = document.getElementById('explanationModal');
    const btnCloseModal = document.getElementById('btnCloseModal');
    const explanationContent = document.getElementById('explanationContent');

    if (btnCloseModal) {
        btnCloseModal.addEventListener('click', () => {
            explanationModal.style.display = 'none';
        });
    }

    if (btnRejectApp) {
        btnRejectApp.addEventListener('click', async () => {
            const appId = appIdInput.value;
            if (!appId) {
                alert('Please enter a Job Application ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.rejectApplication(appId, {
                    reasonCategory: reasonCategorySelect.value,
                    reasonDetails: reasonDetailsInput.value || 'Candidate rejected by hiring team',
                    notifyCandidate: true
                });
                alert(`Application ${appId} rejected successfully. Policy impact: ${res.referralPolicyImpact}`);
                loadOutcomes(appId);
            } catch (err) {
                alert(`Error rejecting application: ${err.message}`);
            }
        });
    }

    if (btnWithdrawApp) {
        btnWithdrawApp.addEventListener('click', async () => {
            const appId = appIdInput.value;
            if (!appId) {
                alert('Please enter a Job Application ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.withdrawApplication(appId, {
                    reasonCategory: reasonCategorySelect.value,
                    reasonDetails: reasonDetailsInput.value || 'Candidate voluntarily withdrew'
                });
                alert(`Application ${appId} withdrawn successfully. Policy impact: ${res.referralPolicyImpact}`);
                loadOutcomes(appId);
            } catch (err) {
                alert(`Error withdrawing application: ${err.message}`);
            }
        });
    }

    if (btnCancelInterview) {
        btnCancelInterview.addEventListener('click', async () => {
            const appId = appIdInput.value;
            const interviewId = interviewIdInput.value;
            if (!appId || !interviewId) {
                alert('Please enter Job Application ID and Interview ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.cancelInterview(appId, {
                    interviewId: parseInt(interviewId, 10),
                    cancelledByRole: 'RECRUITER',
                    reasonCategory: reasonCategorySelect.value,
                    reasonDetails: reasonDetailsInput.value || 'Interview cancelled'
                });
                alert(`Interview ${interviewId} cancelled. Policy impact: ${res.referralPolicyImpact}`);
                loadOutcomes(appId);
            } catch (err) {
                alert(`Error cancelling interview: ${err.message}`);
            }
        });
    }

    if (btnRecordNoShow) {
        btnRecordNoShow.addEventListener('click', async () => {
            const appId = appIdInput.value;
            const interviewId = interviewIdInput.value;
            if (!appId || !interviewId) {
                alert('Please enter Job Application ID and Interview ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.recordInterviewNoShow(appId, {
                    interviewId: parseInt(interviewId, 10),
                    notes: reasonDetailsInput.value || 'Candidate did not attend interview'
                });
                alert(`Interview no-show recorded. Policy impact: ${res.referralPolicyImpact}`);
                loadOutcomes(appId);
            } catch (err) {
                alert(`Error recording no-show: ${err.message}`);
            }
        });
    }

    if (btnWithdrawOffer) {
        btnWithdrawOffer.addEventListener('click', async () => {
            const appId = appIdInput.value;
            const offerId = offerIdInput.value;
            if (!appId || !offerId) {
                alert('Please enter Job Application ID and Offer ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.withdrawOffer(appId, {
                    offerId: parseInt(offerId, 10),
                    reasonCategory: reasonCategorySelect.value,
                    reasonDetails: reasonDetailsInput.value || 'Employer withdrew offer'
                });
                alert(`Offer ${offerId} withdrawn. Policy impact: ${res.referralPolicyImpact}`);
                loadOutcomes(appId);
            } catch (err) {
                alert(`Error withdrawing offer: ${err.message}`);
            }
        });
    }

    if (btnCancelJob) {
        btnCancelJob.addEventListener('click', async () => {
            const jobId = jobIdInput.value;
            if (!jobId) {
                alert('Please enter a Job ID');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.cancelJob(jobId, {
                    reasonDetails: reasonDetailsInput.value || 'Job position closed or cancelled by employer',
                    notifyCandidates: true
                });
                alert(`Job ${jobId} cancelled. Processed ${res.length} affected applications.`);
            } catch (err) {
                alert(`Error cancelling job: ${err.message}`);
            }
        });
    }

    if (btnRecordEarlyTerm) {
        btnRecordEarlyTerm.addEventListener('click', async () => {
            const joiningConfirmId = joiningConfirmIdInput.value;
            const effectiveDate = effectiveDateInput.value;
            if (!joiningConfirmId || !effectiveDate) {
                alert('Please enter Joining Confirmation ID and Effective Termination Date');
                return;
            }
            try {
                const res = await ReferralOutcomesApi.recordEarlyTermination({
                    joiningConfirmationId: parseInt(joiningConfirmId, 10),
                    effectiveTerminationDate: effectiveDate,
                    terminationType: termTypeSelect.value,
                    requiredRetentionDays: parseInt(reqRetentionDaysInput.value || '90', 10),
                    reasonCategory: reasonCategorySelect.value,
                    reasonNotes: termNotesInput.value || 'Early employment departure recorded'
                });
                alert(`Early termination recorded! Retention Met: ${res.retentionMet}, Days Employed: ${res.daysEmployed}`);
            } catch (err) {
                alert(`Error recording early termination: ${err.message}`);
            }
        });
    }

    if (btnLookupOutcomes) {
        btnLookupOutcomes.addEventListener('click', () => {
            const appId = appIdInput.value;
            if (appId) {
                loadOutcomes(appId);
            } else {
                alert('Please enter a Job Application ID to inspect outcomes.');
            }
        });
    }

    if (btnLoadPendingReviews) {
        btnLoadPendingReviews.addEventListener('click', loadPendingReviews);
    }

    async function loadOutcomes(appId) {
        try {
            outcomesContainer.innerHTML = '<p>Loading outcome records...</p>';
            const outcomes = await ReferralOutcomesApi.getOutcomesByApplication(appId);
            if (!outcomes || outcomes.length === 0) {
                outcomesContainer.innerHTML = '<p class="placeholder-text">No outcome records recorded for this application.</p>';
                return;
            }

            let html = `
                <table class="outcomes-table">
                    <thead>
                        <tr>
                            <th>Outcome ID</th>
                            <th>Target</th>
                            <th>Category</th>
                            <th>Reason</th>
                            <th>Source</th>
                            <th>Policy Impact</th>
                            <th>Verification</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
            `;

            for (const o of outcomes) {
                const impactBadge = getPolicyImpactBadge(o.referralPolicyImpact);
                html += `
                    <tr>
                        <td><strong>#${o.id}</strong></td>
                        <td>${o.targetEntityType} #${o.targetEntityId || ''}</td>
                        <td>${o.outcomeCategory}</td>
                        <td>${o.reasonCategory || ''} - <em>${o.reasonDetails || ''}</em></td>
                        <td>${o.source}</td>
                        <td>${impactBadge}</td>
                        <td>${o.verificationStatus}</td>
                        <td>
                            <button class="btn-secondary btn-explanation" data-id="${o.id}">Explain Impact</button>
                        </td>
                    </tr>
                `;
            }

            html += '</tbody></table>';
            outcomesContainer.innerHTML = html;

            document.querySelectorAll('.btn-explanation').forEach(btn => {
                btn.addEventListener('click', () => showExplanation(btn.getAttribute('data-id')));
            });

        } catch (err) {
            outcomesContainer.innerHTML = `<p style="color: var(--danger)">Error: ${err.message}</p>`;
        }
    }

    async function showExplanation(outcomeId) {
        try {
            const exp = await ReferralOutcomesApi.getPolicyExplanation(outcomeId);
            let checksHtml = '';
            if (exp.auditChecklist) {
                for (const item of exp.auditChecklist) {
                    checksHtml += `
                        <div class="checklist-item">
                            <span>${item.passed ? '✅' : '❌'}</span>
                            <strong>${item.checkName}</strong>: ${item.details || ''}
                        </div>
                    `;
                }
            }

            explanationContent.innerHTML = `
                <h2>Outcome Impact Explanation (Outcome #${exp.outcomeId})</h2>
                <p><strong>Outcome Category:</strong> ${exp.outcomeCategory}</p>
                <p><strong>Referral Policy Impact:</strong> ${exp.referralPolicyImpact}</p>
                <p><strong>Impact Summary:</strong> ${exp.explanationSummary}</p>
                <hr style="margin: 16px 0; border: 0; border-top: 1px solid var(--border);" />
                <h3>Policy Audit Checklist</h3>
                ${checksHtml}
            `;
            explanationModal.style.display = 'flex';
        } catch (err) {
            alert(`Failed to load explanation: ${err.message}`);
        }
    }

    async function loadPendingReviews() {
        try {
            pendingReviewContainer.innerHTML = '<p>Loading pending early termination reviews...</p>';
            const page = await ReferralOutcomesApi.listPendingEarlyTerminations(null, 0, 20);
            const list = page && page.content ? page.content : [];
            if (list.length === 0) {
                pendingReviewContainer.innerHTML = '<p class="placeholder-text">No early termination reviews currently pending.</p>';
                return;
            }

            let html = `
                <table class="outcomes-table">
                    <thead>
                        <tr>
                            <th>Termination ID</th>
                            <th>Joining Conf ID</th>
                            <th>Effective Date</th>
                            <th>Retention Days</th>
                            <th>Days Employed</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
            `;

            for (const item of list) {
                html += `
                    <tr>
                        <td><strong>#${item.id}</strong></td>
                        <td>#${item.joiningConfirmationId}</td>
                        <td>${item.effectiveTerminationDate}</td>
                        <td>${item.requiredRetentionDays}</td>
                        <td>${item.daysEmployed}</td>
                        <td><span class="badge badge-warning">${item.status}</span></td>
                        <td>
                            <button class="btn-primary btn-resolve" data-id="${item.id}" data-action="APPROVE">Approve Departure</button>
                            <button class="btn-danger btn-resolve" data-id="${item.id}" data-action="FLAG">Flag Clawback Review</button>
                        </td>
                    </tr>
                `;
            }

            html += '</tbody></table>';
            pendingReviewContainer.innerHTML = html;

            document.querySelectorAll('.btn-resolve').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const termId = btn.getAttribute('data-id');
                    const action = btn.getAttribute('data-action');
                    const notes = prompt(`Enter resolution notes for decision ${action}:`);
                    if (notes === null) return;
                    try {
                        await ReferralOutcomesApi.resolveEarlyTermination(termId, {
                            decision: action === 'APPROVE' ? 'RESOLVED' : 'DISPUTED',
                            resolutionNotes: notes
                        });
                        alert(`Early termination ${termId} resolved.`);
                        loadPendingReviews();
                    } catch (e) {
                        alert(`Resolution error: ${e.message}`);
                    }
                });
            });

        } catch (err) {
            pendingReviewContainer.innerHTML = `<p style="color: var(--danger)">Error: ${err.message}</p>`;
        }
    }

    function getPolicyImpactBadge(impact) {
        switch (impact) {
            case 'PRESERVED':
            case 'RETENTION_MET':
                return `<span class="badge badge-success">${impact}</span>`;
            case 'TERMINATED':
            case 'REWARD_REVOKED':
                return `<span class="badge badge-danger">${impact}</span>`;
            case 'REQUIRES_REVIEW':
            case 'RETENTION_FAILED_REVIEW_REQUESTED':
                return `<span class="badge badge-warning">${impact}</span>`;
            default:
                return `<span class="badge badge-info">${impact || 'NONE'}</span>`;
        }
    }
});

