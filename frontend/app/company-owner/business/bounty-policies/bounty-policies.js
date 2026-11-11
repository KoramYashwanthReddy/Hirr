/* ==========================================================================
   MODULE 39 & MODULE 58: CONFIGURABLE BOUNTY TIERS, HIRR CREDITS REWARDS & POLICIES
   Client Controller
   ========================================================================== */

import { bountyPoliciesApi } from './bounty-policies.api.js';

export const bountyPoliciesFormatters = {
    formatHirrCredits(val) {
        const num = Number(val ?? 0);
        const safe = Number.isFinite(num) ? num : 0;
        return `${safe.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} Hirr Credits`;
    },

    formatMonetaryBudget(currency, amount) {
        const num = Number(amount ?? 0);
        const safe = Number.isFinite(num) ? num : 0;
        return `${currency || 'USD'} ${safe.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
    }
};

let currentCompanyId = 1;
let currentCampaignId = 1;

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        initEventListeners();
        loadDashboard();
    });
}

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

    // Dynamic Tier Rows
    const btnAddTier = document.getElementById('btn-add-tier-row');
    if (btnAddTier) {
        btnAddTier.addEventListener('click', () => addTierRow());
    }

    // Create policy form submit
    const formCreate = document.getElementById('form-create-policy');
    if (formCreate) {
        formCreate.addEventListener('submit', handleCreatePolicy);
    }

    // Preview calculation form submit
    const formPreview = document.getElementById('form-preview');
    if (formPreview) {
        formPreview.addEventListener('submit', handlePreviewCalculation);
    }
}

async function loadDashboard() {
    try {
        await Promise.all([
            loadPolicies(),
            loadCalculations(),
            loadCompanyCreditAwards()
        ]);
    } catch (e) {
        console.error('Error loading bounty policies dashboard:', e);
    }
}

async function loadPolicies() {
    const tbody = document.getElementById('policies-table-body');
    try {
        const res = await bountyPoliciesApi.listPolicies(currentCompanyId, currentCampaignId);
        const policies = (res && res.data && res.data.content) ? res.data.content : [];

        if (!policies.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #64748B;">No bounty policies found for this campaign.</td></tr>';
            updateKpi(null);
            return;
        }

        const activePolicy = policies.find(p => p.status === 'ACTIVE') || policies[0];
        updateKpi(activePolicy);

        tbody.innerHTML = policies.map(p => {
            const creditsLabel = p.bountyType === 'FIXED_AMOUNT'
                ? `${bountyPoliciesFormatters.formatHirrCredits(p.creditRewardQuantity ?? p.fixedBountyAmount)} (Budget: ${p.currency || 'USD'} ${p.fixedBountyAmount || '0.00'})`
                : `Cap: ${p.maxBountyCap ? `${bountyPoliciesFormatters.formatHirrCredits(p.maxBountyCap)} / ${p.currency || 'USD'} ${p.maxBountyCap}` : 'None'}`;
            return `
            <tr>
                <td><strong>${escapeHtml(p.policyCode)}</strong></td>
                <td>${escapeHtml(p.name)}</td>
                <td><span style="font-size: 0.775rem; color: #64748B;">${escapeHtml(p.bountyType)}</span></td>
                <td>v${p.currentVersionNumber}</td>
                <td><span class="status-pill status-${p.status ? p.status.toLowerCase() : 'draft'}">${p.status}</span></td>
                <td>${creditsLabel}</td>
                <td>${p.tiers ? p.tiers.length : 0} tiers</td>
                <td>
                    ${p.status === 'DRAFT' ? `<button class="btn-primary btn-sm" onclick="window.activatePolicyById(${p.id})">Activate</button>` : ''}
                    ${p.status === 'ACTIVE' ? `<button class="btn-secondary btn-sm" onclick="window.retirePolicyById(${p.id})">Retire</button>` : ''}
                </td>
            </tr>
        `;
        }).join('');

    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #EF4444;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadCalculations() {
    const tbody = document.getElementById('calculations-table-body');
    try {
        const res = await bountyPoliciesApi.getCalculations(currentCompanyId, currentCampaignId);
        const calculations = (res && res.data && res.data.content) ? res.data.content : [];

        document.getElementById('kpi-total-calculations').textContent = calculations.length;

        if (!calculations.length) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748B;">No reward calculations recorded yet.</td></tr>';
            return;
        }

        tbody.innerHTML = calculations.map(c => {
            const creditReward = bountyPoliciesFormatters.formatHirrCredits(c.creditRewardQuantity ?? c.calculatedRewardAmount);
            const monetaryRes = bountyPoliciesFormatters.formatMonetaryBudget(c.currency, c.calculatedRewardAmount);
            return `
            <tr>
                <td><strong>${escapeHtml(c.calculationReference)}</strong></td>
                <td><span style="font-family: monospace; font-size: 0.8rem;">${escapeHtml(c.rewardObligationReference)}</span></td>
                <td>${escapeHtml(c.qualifyingMilestone)}</td>
                <td><strong style="color: #1d4ed8;">${creditReward}</strong></td>
                <td>${monetaryRes}</td>
                <td><span class="status-pill status-${c.eligibilityOutcome === 'ELIGIBLE' ? 'eligible' : 'ineligible'}">${c.eligibilityOutcome}</span></td>
                <td>${c.isReserved ? '✅ Yes' : '❌ No'}</td>
                <td><span style="font-family: monospace; font-size: 0.8rem;">${c.reservationReference || '—'}</span></td>
                <td><span style="font-size: 0.775rem; color: #64748B;">${c.calculatedAt ? c.calculatedAt.substring(0, 19).replace('T', ' ') : '—'}</span></td>
            </tr>
        `;
        }).join('');

    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #EF4444;">Error: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadCompanyCreditAwards() {
    const tbody = document.getElementById('company-credit-awards-body');
    if (!tbody) return;
    try {
        const res = await bountyPoliciesApi.getCompanyCreditAwards(currentCompanyId);
        const awards = Array.isArray(res) ? res : (res && Array.isArray(res.data) ? res.data : []);
        if (!awards.length) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #64748B;">No Hirr Credits awards issued for this company yet.</td></tr>';
            return;
        }
        tbody.innerHTML = awards.map(a => `
            <tr>
                <td><code>${escapeHtml(a.awardReference)}</code></td>
                <td>#${a.recipientUserId}</td>
                <td>#${a.campaignId}</td>
                <td>${escapeHtml(a.qualifyingMilestone)}</td>
                <td><strong>${bountyPoliciesFormatters.formatHirrCredits(a.awardedCredits)}</strong></td>
                <td><span class="status-pill">${escapeHtml(a.lifecycleState)}</span></td>
                <td>${escapeHtml(a.retentionEndsAt || 'Immediate')}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748B;">No company Hirr Credits awards available (${escapeHtml(e.message)}).</td></tr>`;
    }
}

function updateKpi(activePolicy) {
    if (!activePolicy) {
        document.getElementById('kpi-active-policy-code').textContent = '—';
        document.getElementById('kpi-active-policy-name').textContent = 'No active policy';
        document.getElementById('kpi-active-version').textContent = 'v—';
        document.getElementById('kpi-configured-tiers').textContent = '0';
        return;
    }
    document.getElementById('kpi-active-policy-code').textContent = activePolicy.policyCode;
    document.getElementById('kpi-active-policy-name').textContent = activePolicy.name;
    document.getElementById('kpi-active-version').textContent = 'v' + activePolicy.currentVersionNumber;
    document.getElementById('kpi-active-bounty-type').textContent = activePolicy.bountyType;
    document.getElementById('kpi-configured-tiers').textContent = activePolicy.tiers ? activePolicy.tiers.length : 0;
    document.getElementById('kpi-accumulation-rule').textContent = activePolicy.accumulationRule || 'INCREMENTAL_MILESTONES';
}

function addTierRow() {
    const container = document.getElementById('tiers-container');
    const row = document.createElement('div');
    row.className = 'tier-item-row';
    row.innerHTML = `
        <select class="form-select tier-milestone">
            <option value="APPLICATION_SUBMITTED">APPLICATION_SUBMITTED</option>
            <option value="QUALIFIED_REFERRAL">QUALIFIED_REFERRAL</option>
            <option value="FIRST_INTERVIEW_COMPLETED">FIRST_INTERVIEW_COMPLETED</option>
            <option value="INTERVIEW_COMPLETED">INTERVIEW_COMPLETED</option>
            <option value="OFFER_ACCEPTED">OFFER_ACCEPTED</option>
            <option value="CANDIDATE_HIRED" selected>CANDIDATE_HIRED</option>
            <option value="RETENTION_PROBATION_COMPLETED">RETENTION_PROBATION_COMPLETED</option>
        </select>
        <input type="number" step="0.01" class="form-input tier-amount" placeholder="Amount (e.g. 500)" required>
        <input type="number" class="form-input tier-hold" placeholder="Hold Days" value="30">
        <button type="button" class="tier-btn-remove" onclick="this.parentElement.remove()">&times;</button>
    `;
    container.appendChild(row);
}

async function handleCreatePolicy(e) {
    e.preventDefault();
    const name = document.getElementById('policy-name').value;
    const description = document.getElementById('policy-description').value;
    const bountyType = document.getElementById('policy-bounty-type').value;
    const accumulationRule = document.getElementById('policy-accumulation-rule').value;
    const fixedAmountVal = document.getElementById('policy-fixed-amount').value;
    const maxCapVal = document.getElementById('policy-max-cap').value;

    const tierRows = document.querySelectorAll('.tier-item-row');
    const tiers = [];
    tierRows.forEach((r, idx) => {
        const milestone = r.querySelector('.tier-milestone').value;
        const amount = Number(r.querySelector('.tier-amount').value);
        const hold = Number(r.querySelector('.tier-hold').value) || 30;
        tiers.push({
            tierName: milestone + ' Tier',
            rewardMilestone: milestone,
            rewardAmount: amount,
            tierOrder: idx + 1,
            holdDurationDays: hold
        });
    });

    const payload = {
        name,
        description,
        bountyType,
        accumulationRule,
        fixedBountyAmount: fixedAmountVal ? Number(fixedAmountVal) : null,
        maxBountyCap: maxCapVal ? Number(maxCapVal) : null,
        tiers
    };

    try {
        await bountyPoliciesApi.createPolicy(currentCompanyId, currentCampaignId, payload);
        document.getElementById('modal-create-policy').style.display = 'none';
        document.getElementById('form-create-policy').reset();
        document.getElementById('tiers-container').innerHTML = '';
        await loadDashboard();
    } catch (err) {
        alert('Failed to create policy: ' + err.message);
    }
}

async function handlePreviewCalculation(e) {
    e.preventDefault();
    const milestone = document.getElementById('preview-milestone').value;
    const resultBox = document.getElementById('preview-result-box');

    try {
        const res = await bountyPoliciesApi.previewCalculation(currentCompanyId, currentCampaignId, {
            qualifyingMilestone: milestone
        });
        const d = res.data;
        resultBox.style.display = 'block';
        resultBox.innerHTML = `
            <h4 style="margin: 0 0 8px 0; color: #0F172A;">Preview Outcome: <span class="status-pill status-${d.eligibilityOutcome === 'ELIGIBLE' ? 'eligible' : 'ineligible'}">${d.eligibilityOutcome}</span></h4>
            <p style="margin: 4px 0; font-size: 1.05rem; color: #1d4ed8;"><strong>Referrer Reward: ${bountyPoliciesFormatters.formatHirrCredits(d.creditRewardQuantity ?? d.calculatedRewardAmount)}</strong></p>
            <p style="margin: 4px 0; font-size: 0.9rem; color: #334155;">Company Monetary Budget Reservation: ${bountyPoliciesFormatters.formatMonetaryBudget(d.currency, d.calculatedRewardAmount)}</p>
            <p style="margin: 4px 0; font-size: 0.85rem; color: #64748B;">Reason: ${escapeHtml(d.calculationReason)}</p>
            <p style="margin: 4px 0; font-size: 0.8rem; color: #94A3B8;"><em>Note: Preview only. Referrer rewards are issued in non-monetary Hirr Credits.</em></p>
        `;
    } catch (err) {
        resultBox.style.display = 'block';
        resultBox.innerHTML = `<p style="color: #EF4444;">Preview calculation failed: ${escapeHtml(err.message)}</p>`;
    }
}

window.activatePolicyById = async function(id) {
    if (!confirm('Activate this bounty policy? It will supersede any currently active policy.')) return;
    try {
        await bountyPoliciesApi.activatePolicy(currentCompanyId, currentCampaignId, id);
        await loadDashboard();
    } catch (err) {
        alert('Failed to activate policy: ' + err.message);
    }
};

window.retirePolicyById = async function(id) {
    if (!confirm('Retire this bounty policy?')) return;
    try {
        await bountyPoliciesApi.retirePolicy(currentCompanyId, currentCampaignId, id);
        await loadDashboard();
    } catch (err) {
        alert('Failed to retire policy: ' + err.message);
    }
};

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

