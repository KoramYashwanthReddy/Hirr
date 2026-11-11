import ReferralHiringApi from './referral-hiring.api.js';

export const ReferralHiringApp = {
    formatCreditsQuantity(value) {
        const numeric = Number(value ?? 0);
        const safe = Number.isFinite(numeric) ? numeric : 0;
        return `${safe.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} Hirr Credits`;
    },

    formatRewardDisplay(record) {
        if (!record) return '0.00 Hirr Credits';
        const isLegacyMonetary = record.rewardUnitType === 'LEGACY_MONETARY' ||
            (!record.rewardUnitType && (record.creditRewardQuantity === undefined || record.creditRewardQuantity === null || Number(record.creditRewardQuantity) === 0) && Number(record.rewardAmount) > 0);
        if (isLegacyMonetary) {
            const amt = Number(record.rewardAmount ?? 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
            return `${record.currency || 'USD'} ${amt} (Legacy Monetary)`;
        }
        const credits = record.creditRewardQuantity !== undefined && record.creditRewardQuantity !== null && Number(record.creditRewardQuantity) > 0
            ? record.creditRewardQuantity
            : (record.rewardAmount ?? 0);
        return this.formatCreditsQuantity(credits);
    },

    resolveCreditLifecycleState(record) {
        if (!record) return 'EVALUATING';
        if (record.creditLifecycleState) return record.creditLifecycleState;
        if (record.status === 'ELIGIBLE') return 'PENDING';
        if (record.status === 'REVOKED') return 'REVERSED';
        if (record.status === 'INELIGIBLE') return 'CANCELLED';
        if (record.status === 'REQUIRES_REVIEW') return 'SUSPENDED_FRAUD_REVIEW';
        return 'EVALUATING';
    }
};

if (typeof document !== 'undefined') {
document.addEventListener('DOMContentLoaded', () => {
    const appIdInput = document.getElementById('appIdInput');
    const offerIdInput = document.getElementById('offerIdInput');
    const evidenceRefInput = document.getElementById('evidenceRefInput');
    const joiningDateInput = document.getElementById('joiningDateInput');
    const confirmSourceSelect = document.getElementById('confirmSourceSelect');
    const notesInput = document.getElementById('notesInput');
    const operationMessage = document.getElementById('operationMessage');

    const btnVerifyHiring = document.getElementById('btnVerifyHiring');
    const btnConfirmJoining = document.getElementById('btnConfirmJoining');
    const btnLookupStatus = document.getElementById('btnLookupStatus');

    const statusCard = document.getElementById('statusCard');
    const verificationDetails = document.getElementById('verificationDetails');
    const joiningDetails = document.getElementById('joiningDetails');

    const rewardsCard = document.getElementById('rewardsCard');
    const rewardsTableBody = document.getElementById('rewardsTableBody');

    const explanationCard = document.getElementById('explanationCard');
    const explanationSummary = document.getElementById('explanationSummary');
    const explanationChecklist = document.getElementById('explanationChecklist');

    const creditUserIdInput = document.getElementById('creditUserIdInput');
    const btnLoadCreditSummary = document.getElementById('btnLoadCreditSummary');
    const kpiPendingCredits = document.getElementById('kpiPendingCredits');
    const kpiAvailableCredits = document.getElementById('kpiAvailableCredits');
    const kpiReservedCredits = document.getElementById('kpiReservedCredits');
    const kpiRedeemedCredits = document.getElementById('kpiRedeemedCredits');
    const kpiReversedCredits = document.getElementById('kpiReversedCredits');
    const creditTransactionsContainer = document.getElementById('creditTransactionsContainer');
    const creditTransactionsTableBody = document.getElementById('creditTransactionsTableBody');

    // Default joining date to today
    if (joiningDateInput) {
        joiningDateInput.value = new Date().toISOString().split('T')[0];
    }

    function showMessage(text, isError = false) {
        if (!operationMessage) return;
        operationMessage.textContent = text;
        operationMessage.style.color = isError ? '#dc2626' : '#16a34a';
    }

    async function handleVerifyHiring() {
        const appId = appIdInput?.value?.trim();
        if (!appId) {
            showMessage('Please enter a Job Application ID', true);
            return;
        }

        try {
            showMessage('Verifying hiring outcome...');
            const payload = {
                offerId: offerIdInput?.value?.trim() ? Number(offerIdInput.value.trim()) : null,
                evidenceReference: evidenceRefInput?.value?.trim() || null,
                verificationNotes: notesInput?.value?.trim() || null
            };
            const result = await ReferralHiringApi.verifyHiringOutcome(appId, payload);
            showMessage(`Hiring outcome verified successfully (Status: ${result.status})`);
            await loadStatusAndRewards(appId);
        } catch (err) {
            showMessage(err.message, true);
        }
    }

    async function handleConfirmJoining() {
        const appId = appIdInput?.value?.trim();
        const joiningDate = joiningDateInput?.value;
        if (!appId) {
            showMessage('Please enter a Job Application ID', true);
            return;
        }
        if (!joiningDate) {
            showMessage('Please select an actual joining date', true);
            return;
        }

        try {
            showMessage('Confirming candidate joining...');
            const payload = {
                actualJoiningDate: joiningDate,
                confirmationSource: confirmSourceSelect?.value || 'RECRUITER_CONFIRMED',
                evidenceReference: evidenceRefInput?.value?.trim() || null,
                confirmationNotes: notesInput?.value?.trim() || null
            };
            const result = await ReferralHiringApi.confirmJoining(appId, payload);
            showMessage(`Joining confirmed on ${result.actualJoiningDate} (Status: ${result.status})`);
            await loadStatusAndRewards(appId);
        } catch (err) {
            showMessage(err.message, true);
        }
    }

    async function loadStatusAndRewards(appId) {
        if (!appId) return;

        // Load Verification
        try {
            const verif = await ReferralHiringApi.getVerificationByApplication(appId);
            if (verif) {
                statusCard.style.display = 'block';
                verificationDetails.innerHTML = `
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <strong>Offer Verification</strong>
                        <span class="status-pill status-${verif.status.toLowerCase()}">${verif.status}</span>
                    </div>
                    <div style="font-size:13px; color:#475569; margin-top:4px;">
                        Offer ID: ${verif.offerId || 'N/A'} (v${verif.offerVersion}) | Verified At: ${verif.verifiedAt || 'N/A'}
                    </div>
                    ${verif.verificationNotes ? `<div style="font-size:13px; color:#64748b; margin-top:2px;">Notes: ${verif.verificationNotes}</div>` : ''}
                `;
            }
        } catch (_) {
            verificationDetails.innerHTML = '<span style="color:#64748b; font-size:13px;">No verification recorded yet.</span>';
        }

        // Load Joining Confirmation
        try {
            const joining = await ReferralHiringApi.getJoiningByApplication(appId);
            if (joining) {
                statusCard.style.display = 'block';
                joiningDetails.innerHTML = `
                    <hr style="border:0; border-top:1px solid #e2e8f0; margin:12px 0;">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <strong>Day 1 Joining</strong>
                        <span class="status-pill status-${joining.status.toLowerCase()}">${joining.status}</span>
                    </div>
                    <div style="font-size:13px; color:#475569; margin-top:4px;">
                        Date: ${joining.actualJoiningDate} | Source: ${joining.confirmationSource} | Confirmed At: ${joining.confirmedAt || 'N/A'}
                    </div>
                    ${joining.confirmationNotes ? `<div style="font-size:13px; color:#64748b; margin-top:2px;">Notes: ${joining.confirmationNotes}</div>` : ''}
                `;
            }
        } catch (_) {
            joiningDetails.innerHTML = '';
        }

        // Load Rewards
        try {
            const rewards = await ReferralHiringApi.getRewardsByApplication(appId);
            if (rewards && rewards.length > 0) {
                rewardsCard.style.display = 'block';
                rewardsTableBody.innerHTML = rewards.map(r => {
                    const creditState = ReferralHiringApp.resolveCreditLifecycleState(r);
                    const rewardText = ReferralHiringApp.formatRewardDisplay(r);
                    const awardRefHtml = r.creditAwardReference
                        ? `<div style="font-size:11px; color:#64748b;">Ref: ${r.creditAwardReference}</div>`
                        : '';
                    return `
                    <tr>
                        <td><strong>${r.qualifyingMilestone}</strong></td>
                        <td><span class="status-pill status-${r.status.toLowerCase()}">${r.status}</span></td>
                        <td>
                            <span class="status-pill status-${creditState.toLowerCase()}">${creditState}</span>
                            ${awardRefHtml}
                        </td>
                        <td><strong>${rewardText}</strong></td>
                        <td>${r.bountyRuleId ? `#${r.bountyRuleId} (v${r.ruleVersion})` : 'N/A'}</td>
                        <td>${r.decisionReason || '—'}</td>
                        <td>
                            <button class="btn-secondary" style="padding:4px 8px; font-size:12px;" onclick="window.viewRewardExplanation(${r.id})">Explain</button>
                        </td>
                    </tr>
                `;
                }).join('');
            } else {
                rewardsCard.style.display = 'none';
            }
        } catch (_) {
            rewardsCard.style.display = 'none';
        }
    }

    async function loadCreditSummary(userId) {
        if (!userId) {
            showMessage('Please enter a Referrer User ID to load Hirr Credits position', true);
            return;
        }
        try {
            const pos = await ReferralHiringApi.getCreditAccountPosition(userId);
            if (pos) {
                if (kpiPendingCredits) kpiPendingCredits.textContent = ReferralHiringApp.formatCreditsQuantity(pos.pendingCredits);
                if (kpiAvailableCredits) kpiAvailableCredits.textContent = ReferralHiringApp.formatCreditsQuantity(pos.availableCredits);
                if (kpiReservedCredits) kpiReservedCredits.textContent = ReferralHiringApp.formatCreditsQuantity(pos.reservedCredits);
                if (kpiRedeemedCredits) kpiRedeemedCredits.textContent = ReferralHiringApp.formatCreditsQuantity(pos.redeemedCredits);
                if (kpiReversedCredits) kpiReversedCredits.textContent = ReferralHiringApp.formatCreditsQuantity(pos.reversedCredits);
            }
            const txs = await ReferralHiringApi.getCreditTransactions(userId);
            if (txs && txs.length > 0 && creditTransactionsContainer && creditTransactionsTableBody) {
                creditTransactionsContainer.style.display = 'block';
                creditTransactionsTableBody.innerHTML = txs.map(tx => `
                    <tr>
                        <td><code>${tx.transactionReference || '—'}</code></td>
                        <td><strong>${tx.transactionType}</strong></td>
                        <td>${ReferralHiringApp.formatCreditsQuantity(tx.creditQuantity)}</td>
                        <td><span class="status-pill">${tx.resultingLifecycleState || '—'}</span></td>
                        <td>${tx.reason || tx.sourceEventReference || '—'}</td>
                        <td>${tx.createdAt || '—'}</td>
                    </tr>
                `).join('');
            } else if (creditTransactionsContainer) {
                creditTransactionsContainer.style.display = 'none';
            }
        } catch (err) {
            showMessage(`Failed to load Hirr Credits position: ${err.message}`, true);
        }
    }

    window.viewRewardExplanation = async (eligibilityId) => {
        try {
            const expl = await ReferralHiringApi.getDecisionExplanation(eligibilityId);
            if (expl) {
                explanationCard.style.display = 'block';
                const rewardText = ReferralHiringApp.formatRewardDisplay(expl);
                explanationSummary.innerHTML = `
                    <div>Decision: <span class="status-pill status-${expl.status.toLowerCase()}">${expl.status}</span> (${rewardText})</div>
                    <div style="font-size:13px; font-weight:normal; color:#475569; margin-top:4px;">${expl.summary}</div>
                `;
                explanationChecklist.innerHTML = expl.checklist.map(c => `
                    <div class="checklist-item ${c.passed ? 'passed' : 'failed'}">
                        <span class="checklist-icon">${c.passed ? '✓' : '✗'}</span>
                        <div class="checklist-content">
                            <h4>${c.criterion}</h4>
                            <p>${c.details}</p>
                        </div>
                    </div>
                `).join('');
                explanationCard.scrollIntoView({ behavior: 'smooth' });
            }
        } catch (err) {
            alert('Failed to load decision explanation: ' + err.message);
        }
    };

    if (btnVerifyHiring) btnVerifyHiring.addEventListener('click', handleVerifyHiring);
    if (btnConfirmJoining) btnConfirmJoining.addEventListener('click', handleConfirmJoining);
    if (btnLoadCreditSummary) btnLoadCreditSummary.addEventListener('click', () => {
        const uid = creditUserIdInput?.value?.trim();
        loadCreditSummary(uid);
    });
    if (btnLookupStatus) btnLookupStatus.addEventListener('click', () => {
        const appId = appIdInput?.value?.trim();
        if (appId) {
            loadStatusAndRewards(appId);
        } else {
            showMessage('Please enter an application ID', true);
        }
    });
});
}

export default ReferralHiringApp;

