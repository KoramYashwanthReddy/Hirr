import { referralFundingApi } from './referral-funding.api.js';
import { storage } from '/js/core/storage.js';
import { initSidebar } from '/app/company-owner/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/company-owner/layout/topbar/topbar.js';

let activeCompanyId = null;
let untrapFundModal = null;

document.addEventListener('DOMContentLoaded', async () => {
    try {
        if (typeof initSidebar === 'function') initSidebar();
        if (typeof initTopbar === 'function') initTopbar();
    } catch (e) {
        console.warn('Layout components init:', e);
    }

    activeCompanyId = resolveActiveCompanyId();
    setupEventListeners();
    await loadFundingDashboard();
});

function resolveActiveCompanyId() {
    const urlParams = new URLSearchParams(window.location.search);
    const paramId = urlParams.get('companyId');
    if (paramId) return parseInt(paramId, 10);

    const user = storage.getUser();
    if (user && user.companyId) return user.companyId;
    if (user && user.activeCompanyId) return user.activeCompanyId;

    const storedId = localStorage.getItem('hyrr_active_company_id');
    if (storedId) return parseInt(storedId, 10);

    return 1; // Default tenant fallback for development
}

function setupEventListeners() {
    const openBtn = document.getElementById('btn-open-fund-modal');
    const closeBtn = document.getElementById('btn-close-fund-modal');
    const cancelBtn = document.getElementById('btn-cancel-fund-modal');
    const modal = document.getElementById('rf-fund-modal');
    const submitBtn = document.getElementById('btn-submit-fund');

    if (openBtn && modal) {
        openBtn.addEventListener('click', () => {
            modal.style.display = 'flex';
            if (typeof window !== 'undefined' && window.ReferralI18n) {
                if (untrapFundModal) untrapFundModal();
                untrapFundModal = window.ReferralI18n.trapFocus(modal, closeModal);
            }
        });
    }

    const closeModal = () => {
        if (untrapFundModal) {
            untrapFundModal();
            untrapFundModal = null;
        }
        if (modal) modal.style.display = 'none';
        const amtInput = document.getElementById('rf-input-amount');
        if (amtInput) amtInput.value = '';
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (submitBtn) {
        submitBtn.addEventListener('click', async () => {
            await handleDepositSubmit(closeModal);
        });
    }
}

async function loadFundingDashboard() {
    if (!activeCompanyId) return;

    try {
        const balRes = await referralFundingApi.getFundingBalance(activeCompanyId, 'USD');
        if (balRes && balRes.data) {
            renderBalances(balRes.data);
        }
    } catch (err) {
        console.error('Failed to load referral funding balance:', err);
    }

    try {
        const txRes = await referralFundingApi.getTransactionHistory(activeCompanyId, { page: 0, size: 20 });
        if (txRes && txRes.data) {
            renderTransactions(txRes.data.content || []);
        }
    } catch (err) {
        console.error('Failed to load referral transactions:', err);
        const tbody = document.getElementById('rf-tx-table-body');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:#ef4444; padding:2rem;">Failed to load transaction history.</td></tr>`;
        }
    }
}

function renderBalances(data) {
    const availEl = document.getElementById('rf-val-available');
    const resEl = document.getElementById('rf-val-reserved');
    const totEl = document.getElementById('rf-val-total');
    const statusEl = document.getElementById('rf-val-status');
    const acctNumEl = document.getElementById('rf-val-acct-num');

    const fmt = (val, curr = '$') => curr + (parseFloat(val) || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    if (availEl) availEl.textContent = fmt(data.availableBalance);
    if (resEl) resEl.textContent = fmt(data.reservedBalance);
    if (totEl) totEl.textContent = fmt(data.totalFundedBalance);
    if (statusEl) {
        statusEl.textContent = data.accountStatus || 'ACTIVE';
        statusEl.style.color = data.accountStatus === 'ACTIVE' ? '#16a34a' : '#d97706';
    }
    if (acctNumEl) acctNumEl.textContent = data.accountNumber || '';
}

function renderTransactions(transactions) {
    const tbody = document.getElementById('rf-tx-table-body');
    const badge = document.getElementById('rf-tx-count-badge');
    if (!tbody) return;

    if (badge) badge.textContent = transactions.length;

    if (transactions.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:#64748b; padding:2.5rem;">No referral funding transactions recorded yet. Click "Add Referral Funds" to begin.</td></tr>`;
        return;
    }

    tbody.innerHTML = transactions.map(tx => {
        const dateStr = tx.createdAt ? new Date(tx.createdAt).toLocaleString() : '—';
        const statusClass = (tx.status || 'initiated').toLowerCase();
        const amtStr = '$' + (parseFloat(tx.amount) || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
        const gatewayId = tx.gatewayPaymentId || tx.gatewayOrderId || '—';

        let actionHtml = '—';
        if (tx.status === 'INITIATED') {
            actionHtml = `<button class="rf-btn-secondary" style="padding:4px 10px; font-size:0.75rem;" onclick="window.confirmPendingTx('${tx.transactionReference}')">Verify &amp; Credit</button>`;
        }

        return `
            <tr>
                <td style="font-weight:600; font-family:monospace; color:#2563eb;">${tx.transactionReference}</td>
                <td>${dateStr}</td>
                <td><span style="font-size:0.8rem; font-weight:600; color:#475569;">${(tx.fundingMethod || 'GATEWAY').replace(/_/g, ' ')}</span></td>
                <td style="font-weight:700; color:#0f172a;">${amtStr}</td>
                <td><span class="rf-badge ${statusClass}">${tx.status}</span></td>
                <td style="font-family:monospace; font-size:0.8rem; color:#64748b;">${gatewayId}</td>
                <td>${actionHtml}</td>
            </tr>
        `;
    }).join('');
}

async function handleDepositSubmit(closeModal) {
    const amtInput = document.getElementById('rf-input-amount');
    const methodSelect = document.getElementById('rf-select-method');
    const notesInput = document.getElementById('rf-input-notes');
    const submitBtn = document.getElementById('btn-submit-fund');

    const amount = parseFloat(amtInput?.value);
    if (isNaN(amount) || amount < 1.00) {
        alert('Please enter a valid funding amount of at least $1.00');
        return;
    }

    const method = methodSelect?.value || 'GATEWAY_CHECKOUT';
    const notes = notesInput?.value || '';
    const isSimulated = method === 'SIMULATED_TEST';
    const idempotencyKey = 'IDEM-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);

    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.textContent = 'Processing Deposit...';
    }

    try {
        // Step 1: Initiate funding transaction
        const initRes = await referralFundingApi.initiateFunding(activeCompanyId, {
            amount: amount,
            currency: 'USD',
            fundingMethod: method,
            idempotencyKey: idempotencyKey,
            notes: notes,
            isSimulation: isSimulated
        });

        if (!initRes || !initRes.data) {
            throw new Error(initRes?.message || 'Failed to initiate funding');
        }

        const tx = initRes.data;

        // Step 2: Auto-verify if simulation or simulated payment test
        if (isSimulated || method === 'SIMULATED_TEST' || method === 'CORPORATE_CREDIT') {
            await referralFundingApi.confirmFunding(activeCompanyId, tx.transactionReference, {
                gatewayPaymentId: 'pay_sim_' + Date.now(),
                gatewayOrderId: tx.gatewayOrderId,
                verificationNotes: 'Instant sandbox verified confirmation'
            });
        }

        closeModal();
        await loadFundingDashboard();
    } catch (err) {
        console.error('Funding deposit error:', err);
        alert(err.message || 'An error occurred while processing referral funding.');
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.textContent = 'Authorize & Deposit';
        }
    }
}

window.confirmPendingTx = async function (txRef) {
    if (!confirm(`Confirm and credit funding for ${txRef}?`)) return;
    try {
        await referralFundingApi.confirmFunding(activeCompanyId, txRef, {
            gatewayPaymentId: 'pay_manual_' + Date.now(),
            verificationNotes: 'Manually verified by company administrator'
        });
        await loadFundingDashboard();
    } catch (err) {
        alert(err.message || 'Failed to confirm transaction.');
    }
};

