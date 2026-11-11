import { campaignBudgetApi } from './campaign-budget.api.js';

let currentCompanyId = null;
let currentCampaignId = null;

document.addEventListener('DOMContentLoaded', async () => {
    // 1. Resolve Company ID from LocalStorage or user session
    currentCompanyId = resolveCompanyId();
    
    // Check URL query parameters for campaignId
    const urlParams = new URLSearchParams(window.location.search);
    const campaignParam = urlParams.get('campaignId');
    if (campaignParam) {
        currentCampaignId = campaignParam;
        const input = document.getElementById('cb-campaign-input');
        if (input) input.value = currentCampaignId;
    }

    initEventListeners();

    if (currentCompanyId && currentCampaignId) {
        await loadCampaignBudgetDetails();
    }
});

function resolveCompanyId() {
    try {
        const stored = localStorage.getItem('hyrr_selected_company_id') ||
                       localStorage.getItem('company_id') ||
                       localStorage.getItem('companyId');
        if (stored) return stored;

        const userStr = localStorage.getItem('user') || localStorage.getItem('hyrr_user');
        if (userStr) {
            const user = JSON.parse(userStr);
            if (user && user.companyId) return user.companyId;
        }
    } catch (e) {
        console.warn('Could not parse company ID from storage', e);
    }
    // Fallback company ID for sandbox/demo
    return '11111111-1111-1111-1111-111111111111';
}

function initEventListeners() {
    // Load Campaign Button
    const btnLoad = document.getElementById('cb-btn-load-campaign');
    if (btnLoad) {
        btnLoad.addEventListener('click', () => {
            const val = document.getElementById('cb-campaign-input').value.trim();
            if (!val) {
                alert('Please enter a valid Campaign ID');
                return;
            }
            currentCampaignId = val;
            loadCampaignBudgetDetails();
        });
    }

    // Modal triggers
    setupModal('cb-btn-open-allocate', 'cb-modal-allocate');
    setupModal('cb-btn-open-reserve', 'cb-modal-reserve');

    // Close buttons on modals
    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.getAttribute('data-close');
            const modal = document.getElementById(modalId);
            if (modal) modal.style.display = 'none';
        });
    });

    // Form Submissions
    const formAlloc = document.getElementById('cb-form-allocate');
    if (formAlloc) {
        formAlloc.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentCampaignId) {
                alert('Please load a campaign first.');
                return;
            }
            const amount = parseFloat(document.getElementById('cb-alloc-amount').value);
            const fundingRef = document.getElementById('cb-alloc-funding-ref').value.trim() || null;
            const notes = document.getElementById('cb-alloc-notes').value.trim();

            try {
                const idempotencyKey = 'alloc-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
                await campaignBudgetApi.allocateBudget(currentCompanyId, currentCampaignId, {
                    amount,
                    currency: 'USD',
                    fundingAccountReference: fundingRef,
                    allocationType: 'INITIAL_ALLOCATION',
                    notes,
                    idempotencyKey
                });
                document.getElementById('cb-modal-allocate').style.display = 'none';
                formAlloc.reset();
                await loadCampaignBudgetDetails();
            } catch (err) {
                alert('Allocation failed: ' + (err.message || 'Unknown error'));
            }
        });
    }

    const formReserve = document.getElementById('cb-form-reserve');
    if (formReserve) {
        formReserve.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentCampaignId) {
                alert('Please load a campaign first.');
                return;
            }
            const amount = parseFloat(document.getElementById('cb-res-amount').value);
            const candidateId = document.getElementById('cb-res-candidate').value.trim();
            const applicationId = document.getElementById('cb-res-application').value.trim();
            const rewardObligationReference = document.getElementById('cb-res-obligation').value.trim();
            const bountyTier = document.getElementById('cb-res-tier').value.trim() || 'STANDARD_BOUNTY';

            try {
                const idempotencyKey = 'res-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
                await campaignBudgetApi.createReservation(currentCompanyId, currentCampaignId, {
                    candidateId,
                    applicationId,
                    rewardObligationReference,
                    bountyTier,
                    amount,
                    currency: 'USD',
                    idempotencyKey
                });
                document.getElementById('cb-modal-reserve').style.display = 'none';
                formReserve.reset();
                await loadCampaignBudgetDetails();
            } catch (err) {
                alert('Reservation failed: ' + (err.message || 'Unknown error'));
            }
        });
    }
}

function setupModal(triggerBtnId, modalId) {
    const btn = document.getElementById(triggerBtnId);
    const modal = document.getElementById(modalId);
    if (btn && modal) {
        btn.addEventListener('click', () => {
            modal.style.display = 'flex';
        });
    }
}

async function loadCampaignBudgetDetails() {
    if (!currentCompanyId || !currentCampaignId) return;

    try {
        const res = await campaignBudgetApi.getCampaignBudget(currentCompanyId, currentCampaignId);
        if (res && res.data) {
            renderBudgetKpis(res.data);
        }
    } catch (e) {
        console.warn('Could not load budget KPIs', e);
    }

    try {
        const allocRes = await campaignBudgetApi.getAllocations(currentCompanyId, currentCampaignId);
        if (allocRes && allocRes.data && allocRes.data.content) {
            renderAllocationsTable(allocRes.data.content);
        }
    } catch (e) {
        console.warn('Could not load allocations', e);
    }

    try {
        const resRes = await campaignBudgetApi.getReservations(currentCompanyId, currentCampaignId);
        if (resRes && resRes.data && resRes.data.content) {
            renderReservationsTable(resRes.data.content);
        }
    } catch (e) {
        console.warn('Could not load reservations', e);
    }
}

function renderBudgetKpis(budget) {
    const fmt = (num, curr) => (curr || '$') + Number(num || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    document.getElementById('cb-val-allocated').textContent = fmt(budget.allocatedBudget);
    document.getElementById('cb-val-reserved').textContent = fmt(budget.reservedAmount);
    document.getElementById('cb-val-consumed').textContent = fmt(budget.consumedAmount);
    document.getElementById('cb-val-available').textContent = fmt(budget.availableBudget);

    const banner = document.getElementById('cb-exhaustion-banner');
    if (banner) {
        if (budget.status === 'EXHAUSTED' || budget.availableBudget <= 0) {
            banner.style.display = 'block';
        } else {
            banner.style.display = 'none';
        }
    }
}

function renderAllocationsTable(allocations) {
    const tbody = document.getElementById('cb-allocations-tbody');
    if (!tbody) return;

    if (!allocations || allocations.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8; padding: 24px;">No budget allocations recorded yet.</td></tr>';
        return;
    }

    tbody.innerHTML = allocations.map(a => `
        <tr>
            <td style="font-family: monospace; font-weight: 600;">${escapeHtml(a.allocationReference)}</td>
            <td><span class="cb-badge cb-badge-active">${escapeHtml(a.allocationType)}</span></td>
            <td style="font-weight: 600;">$${Number(a.amount).toFixed(2)}</td>
            <td style="font-family: monospace;">${escapeHtml(a.fundingAccountReference || 'DEFAULT')}</td>
            <td>${escapeHtml(a.allocatedBy || 'SYSTEM')}</td>
            <td>${new Date(a.createdAt).toLocaleDateString()}</td>
        </tr>
    `).join('');
}

function renderReservationsTable(reservations) {
    const tbody = document.getElementById('cb-reservations-tbody');
    if (!tbody) return;

    if (!reservations || reservations.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8; padding: 24px;">No active bounty reservations recorded for this campaign.</td></tr>';
        return;
    }

    tbody.innerHTML = reservations.map(r => `
        <tr>
            <td style="font-family: monospace; font-weight: 600;">${escapeHtml(r.reservationReference)}</td>
            <td>${escapeHtml(r.bountyTier || 'STANDARD')}</td>
            <td style="font-family: monospace;">${escapeHtml(r.rewardObligationReference)}</td>
            <td style="font-weight: 600; color: #d97706;">$${Number(r.amount).toFixed(2)}</td>
            <td><span class="cb-badge cb-badge-${r.status.toLowerCase()}">${escapeHtml(r.status)}</span></td>
            <td>
                ${r.status === 'RESERVED' ? `
                    <button class="cb-btn cb-btn-outline" style="padding: 4px 10px; font-size: 0.75rem;" onclick="window.releaseReservation('${escapeHtml(r.reservationReference)}')">Release</button>
                    <button class="cb-btn cb-btn-primary" style="padding: 4px 10px; font-size: 0.75rem;" onclick="window.consumeReservation('${escapeHtml(r.reservationReference)}')">Consume</button>
                ` : '-'}
            </td>
        </tr>
    `).join('');
}

window.releaseReservation = async function(reservationReference) {
    if (!confirm(`Are you sure you want to release reservation ${reservationReference}? This returns the reserved funds to available campaign budget.`)) {
        return;
    }
    try {
        const idempotencyKey = 'rel-' + Date.now();
        await campaignBudgetApi.releaseReservation(currentCompanyId, currentCampaignId, reservationReference, {
            reason: 'MANUAL_RELEASE',
            idempotencyKey
        });
        await loadCampaignBudgetDetails();
    } catch (e) {
        alert('Failed to release reservation: ' + (e.message || 'Unknown error'));
    }
};

window.consumeReservation = async function(reservationReference) {
    if (!confirm(`Confirm payout consumption for reservation ${reservationReference}?`)) {
        return;
    }
    try {
        const idempotencyKey = 'con-' + Date.now();
        await campaignBudgetApi.consumeReservation(currentCompanyId, currentCampaignId, reservationReference, {
            consumptionReference: 'PAYOUT-' + Date.now(),
            payoutRecordReference: 'REC-' + Date.now(),
            notes: 'Verified referral milestone achievement confirmed',
            idempotencyKey
        });
        await loadCampaignBudgetDetails();
    } catch (e) {
        alert('Failed to consume reservation: ' + (e.message || 'Unknown error'));
    }
};

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

