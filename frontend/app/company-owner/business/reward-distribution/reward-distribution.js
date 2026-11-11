/* ==========================================================================
   MODULE 40: PLATFORM COMMISSION, SERVICE FEES & REWARD DISTRIBUTION RULES
   Client Controller
   ========================================================================== */

import { rewardDistributionApi } from './reward-distribution.api.js';

let currentCompanyId = 1;
let currentCampaignId = 1;

document.addEventListener('DOMContentLoaded', () => {
    initEventListeners();
    loadDashboard();
});

function initEventListeners() {
    const reloadBtn = document.getElementById('btn-reload-data');
    if (reloadBtn) {
        reloadBtn.addEventListener('click', () => {
            currentCompanyId = Number(document.getElementById('input-company-id').value) || 1;
            currentCampaignId = Number(document.getElementById('input-campaign-id').value) || 1;
            loadDashboard();
        });
    }

    // Modal open / close
    const btnCreate = document.getElementById('btn-open-create-policy');
    const modalCreate = document.getElementById('modal-create-policy');
    const btnCloseCreate = document.getElementById('modal-create-close');
    const btnCancelCreate = document.getElementById('btn-create-cancel');

    if (btnCreate) btnCreate.addEventListener('click', () => { modalCreate.style.display = 'flex'; });
    if (btnCloseCreate) btnCloseCreate.addEventListener('click', () => { modalCreate.style.display = 'none'; });
    if (btnCancelCreate) btnCancelCreate.addEventListener('click', () => { modalCreate.style.display = 'none'; });

    const btnPreview = document.getElementById('btn-open-preview');
    const modalPreview = document.getElementById('modal-preview');
    const btnClosePreview = document.getElementById('modal-preview-close');

    if (btnPreview) btnPreview.addEventListener('click', () => { modalPreview.style.display = 'flex'; });
    if (btnClosePreview) btnClosePreview.addEventListener('click', () => { modalPreview.style.display = 'none'; });

    // Create policy form submit
    const formCreate = document.getElementById('form-create-policy');
    if (formCreate) {
        formCreate.addEventListener('submit', handleCreatePolicy);
    }

    // Preview distribution form submit
    const formPreview = document.getElementById('form-preview');
    if (formPreview) {
        formPreview.addEventListener('submit', handlePreviewDistribution);
    }
}

async function loadDashboard() {
    try {
        await Promise.all([
            loadPolicies(),
            loadDistributions()
        ]);
    } catch (e) {
        console.error('Error loading reward distribution dashboard:', e);
    }
}

async function loadPolicies() {
    const tbody = document.getElementById('policies-table-body');
    try {
        const res = await rewardDistributionApi.listPolicies(currentCompanyId, currentCampaignId);
        const policies = (res && res.data && res.data.content) ? res.data.content : [];

        document.getElementById('kpi-total-policies').textContent = policies.length;

        if (!policies.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #64748B;">No commission or service fee policies found.</td></tr>';
            updateKpi(null, null);
            return;
        }

        const activeComm = policies.find(p => p.policyType === 'COMMISSION' && p.status === 'ACTIVE');
        const activeFee = policies.find(p => p.policyType === 'SERVICE_FEE' && p.status === 'ACTIVE');
        updateKpi(activeComm, activeFee);

        tbody.innerHTML = policies.map(p => `
            <tr>
                <td><strong>${escapeHtml(p.policyCode)}</strong></td>
                <td>${escapeHtml(p.policyName)}</td>
                <td><span style="font-size: 0.775rem; color: #64748B;">${escapeHtml(p.policyType)}</span></td>
                <td><span style="font-size: 0.775rem;">${escapeHtml(p.scope)}</span></td>
                <td><strong>${formatRateAmount(p)}</strong></td>
                <td><span style="font-size: 0.775rem; color: #475569;">${escapeHtml(p.feeBearingParty)}</span></td>
                <td><span class="status-pill status-${p.status ? p.status.toLowerCase() : 'draft'}">${p.status}</span></td>
                <td>
                    ${p.status === 'DRAFT' ? `<button class="btn-primary btn-sm" onclick="window.activatePolicyById(${p.id})">Activate</button>` : ''}
                    ${p.status === 'ACTIVE' ? `<button class="btn-secondary btn-sm" onclick="window.retirePolicyById(${p.id})">Retire</button>` : ''}
                </td>
            </tr>
        `).join('');

    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #EF4444;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadDistributions() {
    const tbody = document.getElementById('distributions-table-body');
    try {
        const res = await rewardDistributionApi.getDistributions(currentCompanyId, currentCampaignId);
        const distributions = (res && res.data && res.data.content) ? res.data.content : [];

        document.getElementById('kpi-total-distributions').textContent = distributions.length;

        if (!distributions.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #64748B;">No reward distributions recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = distributions.map(d => `
            <tr>
                <td><strong>${escapeHtml(d.distributionReference)}</strong></td>
                <td>${d.currency} ${d.grossBountyAmount}</td>
                <td style="color: #2563EB;">-${d.currency} ${d.platformCommissionAmount}</td>
                <td style="color: #E11D48;">-${d.currency} ${d.serviceFeeAmount}</td>
                <td><strong style="color: #047857;">${d.currency} ${d.netReferrerRewardAmount}</strong></td>
                <td><strong>${d.currency} ${d.companyTotalCost}</strong></td>
                <td><span class="status-pill status-${d.distributionStatus === 'RESERVED' ? 'reserved' : (d.distributionStatus === 'CALCULATED' ? 'active' : 'failed')}">${d.distributionStatus}</span></td>
                <td><span style="font-family: monospace; font-size: 0.8rem;">${d.reservationReference || '—'}</span></td>
            </tr>
        `).join('');

    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #EF4444;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

function updateKpi(comm, fee) {
    if (comm) {
        document.getElementById('kpi-commission-rate').textContent = comm.feeCalculationType === 'PERCENTAGE' ? (comm.ratePercentage + '%') : (comm.currency + ' ' + (comm.fixedAmount || '0.00'));
        document.getElementById('kpi-commission-party').textContent = comm.feeBearingParty;
    } else {
        document.getElementById('kpi-commission-rate').textContent = 'None';
        document.getElementById('kpi-commission-party').textContent = 'DEDUCTED_FROM_GROSS';
    }

    if (fee) {
        document.getElementById('kpi-service-fee').textContent = fee.feeCalculationType === 'PERCENTAGE' ? (fee.ratePercentage + '%') : (fee.currency + ' ' + (fee.fixedAmount || '0.00'));
        document.getElementById('kpi-fee-party').textContent = fee.feeBearingParty;
    } else {
        document.getElementById('kpi-service-fee').textContent = 'None';
        document.getElementById('kpi-fee-party').textContent = 'COMPANY_ADDITIONAL';
    }
}

function formatRateAmount(p) {
    if (p.feeCalculationType === 'PERCENTAGE') {
        return p.ratePercentage + '%';
    } else if (p.feeCalculationType === 'FIXED_AMOUNT') {
        return p.currency + ' ' + (p.fixedAmount || '0.00');
    } else {
        return (p.ratePercentage || 0) + '% + ' + p.currency + ' ' + (p.fixedAmount || '0.00');
    }
}

async function handleCreatePolicy(e) {
    e.preventDefault();
    const policyName = document.getElementById('policy-name').value;
    const description = document.getElementById('policy-description').value;
    const policyType = document.getElementById('policy-type').value;
    const scope = document.getElementById('policy-scope').value;
    const feeCalculationType = document.getElementById('policy-fee-type').value;
    const feeBearingParty = document.getElementById('policy-bearing-party').value;
    const ratePctVal = document.getElementById('policy-rate-pct').value;
    const fixedAmountVal = document.getElementById('policy-fixed-amount').value;
    const minFeeVal = document.getElementById('policy-min-fee').value;
    const maxFeeVal = document.getElementById('policy-max-fee').value;

    const payload = {
        policyName,
        description,
        policyType,
        scope,
        companyId: scope === 'PLATFORM_DEFAULT' ? null : currentCompanyId,
        campaignId: scope === 'CAMPAIGN_OVERRIDE' ? currentCampaignId : null,
        feeCalculationType,
        feeBearingParty,
        ratePercentage: ratePctVal ? Number(ratePctVal) : null,
        fixedAmount: fixedAmountVal ? Number(fixedAmountVal) : null,
        minFeeAmount: minFeeVal ? Number(minFeeVal) : null,
        maxFeeAmount: maxFeeVal ? Number(maxFeeVal) : null
    };

    try {
        await rewardDistributionApi.createPolicy(payload);
        document.getElementById('modal-create-policy').style.display = 'none';
        document.getElementById('form-create-policy').reset();
        await loadDashboard();
    } catch (err) {
        alert('Failed to create policy: ' + err.message);
    }
}

async function handlePreviewDistribution(e) {
    e.preventDefault();
    const grossBountyAmount = Number(document.getElementById('preview-gross-bounty').value) || 1000.00;
    const resultBox = document.getElementById('preview-result-box');

    try {
        const res = await rewardDistributionApi.previewDistribution(currentCompanyId, currentCampaignId, {
            grossBountyAmount
        });
        const d = res.data;
        resultBox.style.display = 'block';
        resultBox.innerHTML = `
            <h4 style="margin: 0 0 12px 0; color: #0F172A;">Reconciled Distribution Breakdown</h4>
            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 8px; font-size: 0.9rem; margin-bottom: 12px;">
                <div>Gross Referral Bounty:</div><div><strong>${d.currency} ${d.grossBountyAmount}</strong></div>
                <div>Platform Commission:</div><div style="color: #2563EB;"><strong>-${d.currency} ${d.platformCommissionAmount}</strong> (${d.commissionFeeBearingParty})</div>
                <div>Service Fees:</div><div style="color: #E11D48;"><strong>-${d.currency} ${d.serviceFeeAmount}</strong> (${d.serviceFeeBearingParty})</div>
                <div style="border-top: 1px solid #CBD5E1; padding-top: 4px;"><strong>Net Referrer Reward:</strong></div><div style="border-top: 1px solid #CBD5E1; padding-top: 4px; color: #047857;"><strong>${d.currency} ${d.netReferrerRewardAmount}</strong></div>
                <div><strong>Company Total Cost:</strong></div><div><strong>${d.currency} ${d.companyTotalCost}</strong></div>
            </div>
            <p style="margin: 4px 0; font-size: 0.8rem; color: #64748B;"><em>Formula: ${escapeHtml(d.breakdownExplanation)}</em></p>
        `;
    } catch (err) {
        resultBox.style.display = 'block';
        resultBox.innerHTML = `<p style="color: #EF4444;">Preview calculation failed: ${escapeHtml(err.message)}</p>`;
    }
}

window.activatePolicyById = async function(id) {
    if (!confirm('Activate this financial policy? It will supersede any currently active policy for this scope.')) return;
    try {
        await rewardDistributionApi.activatePolicy(id);
        await loadDashboard();
    } catch (err) {
        alert('Failed to activate policy: ' + err.message);
    }
};

window.retirePolicyById = async function(id) {
    if (!confirm('Retire this financial policy?')) return;
    try {
        await rewardDistributionApi.retirePolicy(id);
        await loadDashboard();
    } catch (err) {
        alert('Failed to retire policy: ' + err.message);
    }
};

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

