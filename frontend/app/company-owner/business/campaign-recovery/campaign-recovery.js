import { CampaignRecoveryApi } from './campaign-recovery.api.js';

let currentCompanyId = null;
let currentCampaignId = null;

document.addEventListener('DOMContentLoaded', async () => {
    const urlParams = new URLSearchParams(window.location.search);
    currentCompanyId = urlParams.get('companyId') || sessionStorage.getItem('companyId') || '1';
    currentCampaignId = urlParams.get('campaignId') || sessionStorage.getItem('campaignId') || '1';

    setupEventHandlers();
    await loadCampaignData();
});

function setupEventHandlers() {
    // Suspension Modal
    document.getElementById('btnSuspend').addEventListener('click', () => {
        document.getElementById('suspendModal').style.display = 'flex';
    });
    document.getElementById('btnCancelSuspend').addEventListener('click', () => {
        document.getElementById('suspendModal').style.display = 'none';
    });
    document.getElementById('btnConfirmSuspend').addEventListener('click', handleSuspend);

    // Resume Action
    document.getElementById('btnResume').addEventListener('click', handleResume);

    // Cancellation Modal
    document.getElementById('btnCancel').addEventListener('click', () => {
        document.getElementById('cancelModal').style.display = 'flex';
    });
    document.getElementById('btnAbortCancel').addEventListener('click', () => {
        document.getElementById('cancelModal').style.display = 'none';
    });
    document.getElementById('btnConfirmCancel').addEventListener('click', handleCancel);

    // Recovery Modal
    document.getElementById('btnRecover').addEventListener('click', () => {
        document.getElementById('recoverModal').style.display = 'flex';
    });
    document.getElementById('btnCancelRecover').addEventListener('click', () => {
        document.getElementById('recoverModal').style.display = 'none';
    });
    document.getElementById('btnConfirmRecover').addEventListener('click', handleRecover);
}

async function loadCampaignData() {
    try {
        const [statusRes, recoverableRes, recoveriesRes] = await Promise.all([
            CampaignRecoveryApi.getCancellationStatus(currentCompanyId, currentCampaignId),
            CampaignRecoveryApi.getRecoverableBudget(currentCompanyId, currentCampaignId),
            CampaignRecoveryApi.listRecoveries(currentCompanyId, currentCampaignId, 0, 20)
        ]);

        const statusData = statusRes.data;
        const recoverableData = recoverableRes.data;
        const recoveriesData = recoveriesRes.data ? recoveriesRes.data.content || [] : [];

        renderMetrics(statusData, recoverableData);
        renderRecoveriesTable(recoveriesData);
        updateActionButtons(statusData.status, recoverableData.isEligibleForRecovery);
    } catch (err) {
        console.error('Failed to load campaign data:', err);
    }
}

function renderMetrics(statusData, recoverableData) {
    const statusEl = document.getElementById('valCampaignStatus');
    statusEl.innerHTML = `<span class="badge badge-${statusData.status.toLowerCase()}">${statusData.status}</span>`;
    document.getElementById('subCampaignName').textContent = `${statusData.campaignName || ''} (${statusData.campaignCode || ''})`;

    document.getElementById('valAllocated').textContent = `${statusData.totalAllocatedBudget} ${statusData.currency}`;
    document.getElementById('subAllocatedCurrency').textContent = `Currency: ${statusData.currency}`;

    document.getElementById('valReserved').textContent = `${statusData.reservedAmount} ${statusData.currency}`;
    document.getElementById('subReservedCount').textContent = `${statusData.activeReservationCount} active (${statusData.preservedReservationCount} earned, ${statusData.releasedReservationCount} released)`;

    document.getElementById('valConsumed').textContent = `${statusData.consumedAmount} ${statusData.currency}`;

    document.getElementById('valRecoverable').textContent = `${recoverableData.recoverableAmount} ${statusData.currency}`;
    document.getElementById('subRecoveryStatus').textContent = `Recovery: ${statusData.recoveryStatus || 'NOT_REQUESTED'} (Recovered: ${statusData.recoveredAmount})`;
}

function renderRecoveriesTable(recoveries) {
    const tbody = document.getElementById('recoveriesTableBody');
    if (!recoveries || recoveries.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8; padding: 24px;">No recovery operations recorded yet</td></tr>';
        return;
    }

    tbody.innerHTML = recoveries.map(r => `
        <tr>
            <td><strong>${r.recoveryReference}</strong></td>
            <td style="color: #10b981; font-weight: 600;">+${r.recoveredAmount} ${r.currency}</td>
            <td>${r.previousAllocatedBudget}</td>
            <td>${r.newAllocatedBudget}</td>
            <td>${r.newCompanyAvailableBalance ? r.newCompanyAvailableBalance + ' ' + r.currency : '-'}</td>
            <td><span class="badge badge-completed">${r.recoveryStatus}</span></td>
            <td>${new Date(r.createdAt).toLocaleString()}</td>
        </tr>
    `).join('');
}

function updateActionButtons(status, isEligibleForRecovery) {
    const btnSuspend = document.getElementById('btnSuspend');
    const btnResume = document.getElementById('btnResume');
    const btnCancel = document.getElementById('btnCancel');
    const btnRecover = document.getElementById('btnRecover');

    if (status === 'ACTIVE' || status === 'SCHEDULED') {
        btnSuspend.style.display = 'inline-block';
        btnResume.style.display = 'none';
        btnCancel.style.display = 'inline-block';
    } else if (status === 'SUSPENDED' || status === 'PAUSED') {
        btnSuspend.style.display = 'none';
        btnResume.style.display = 'inline-block';
        btnCancel.style.display = 'inline-block';
    } else if (status === 'CANCELLED' || status === 'CLOSED') {
        btnSuspend.style.display = 'none';
        btnResume.style.display = 'none';
        btnCancel.style.display = 'none';
    }

    btnRecover.style.display = isEligibleForRecovery ? 'inline-block' : 'none';
}

async function handleSuspend() {
    const reason = document.getElementById('suspendReason').value.trim();
    const reasonCode = document.getElementById('suspendReasonCode').value;

    if (reason.length < 5) {
        alert('Please enter a substantive suspension reason of at least 5 characters');
        return;
    }

    try {
        await CampaignRecoveryApi.suspendCampaign(currentCompanyId, currentCampaignId, {
            reason,
            reasonCode
        });
        document.getElementById('suspendModal').style.display = 'none';
        await loadCampaignData();
    } catch (err) {
        alert(err.message);
    }
}

async function handleResume() {
    if (!confirm('Are you sure you want to resume this suspended campaign?')) return;
    try {
        await CampaignRecoveryApi.resumeCampaign(currentCompanyId, currentCampaignId, {});
        await loadCampaignData();
    } catch (err) {
        alert(err.message);
    }
}

async function handleCancel() {
    const reason = document.getElementById('cancelReason').value.trim();
    const reasonCode = document.getElementById('cancelReasonCode').value;
    const releaseUncommitted = document.getElementById('chkReleaseUncommitted').checked;

    if (reason.length < 5) {
        alert('Please enter a substantive cancellation reason of at least 5 characters');
        return;
    }

    try {
        await CampaignRecoveryApi.cancelCampaign(currentCompanyId, currentCampaignId, {
            reason,
            reasonCode,
            releaseUncommittedReservations: releaseUncommitted
        });
        document.getElementById('cancelModal').style.display = 'none';
        await loadCampaignData();
    } catch (err) {
        alert(err.message);
    }
}

async function handleRecover() {
    const amountVal = document.getElementById('recoverAmount').value;
    const notes = document.getElementById('recoverNotes').value.trim();

    try {
        await CampaignRecoveryApi.recoverUnusedBudget(currentCompanyId, currentCampaignId, {
            amount: amountVal ? parseFloat(amountVal) : null,
            notes: notes || 'Unused budget sweep'
        });
        document.getElementById('recoverModal').style.display = 'none';
        await loadCampaignData();
    } catch (err) {
        alert(err.message);
    }
}

