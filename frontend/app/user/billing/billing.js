// =========================================================================
// HIRRAPP MODULE 48: CUSTOMER BILLING CENTER & INVOICE CONTROLLER
// Location: /app/user/billing/billing.js
// =========================================================================

import { initTopbar } from '/app/user/layout/topbar/topbar.js';
import { initFooter } from '/app/user/layout/footer/footer.js';
import { billingApi } from './billing.api.js';

let currentAccountContext = {
    companyId: null,
    billingAccountId: null
};

let cachedInvoices = [];
let cachedTransactions = [];
let cachedOverview = null;
let refundRequestIdempotencyKey = null;

// =========================================================================
// INITIALIZATION
// =========================================================================
export async function initBilling() {
    try {
        initTopbar();
    } catch (e) {
        console.warn('Topbar initialization error:', e);
    }
    try {
        initFooter();
    } catch (e) {
        console.warn('Footer initialization error:', e);
    }

    setupEventListeners();
    await loadAccounts();
    await refreshBillingData();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initBilling);
} else {
    initBilling();
}

// =========================================================================
// EVENT LISTENERS & NAVIGATION
// =========================================================================
function setupEventListeners() {
    // Account Switcher
    const accountSelect = document.getElementById('account-select');
    if (accountSelect) {
        accountSelect.addEventListener('change', async (e) => {
            const val = e.target.value;
            if (val === 'personal') {
                currentAccountContext.companyId = null;
                currentAccountContext.billingAccountId = null;
            } else if (val.startsWith('company:')) {
                const compId = Number(val.split(':')[1]);
                currentAccountContext.companyId = compId;
                currentAccountContext.billingAccountId = null;
            }
            await refreshBillingData();
        });
    }

    // Tabs
    const tabs = [
        { btn: 'tab-invoices', sec: 'section-invoices' },
        { btn: 'tab-transactions', sec: 'section-transactions' },
        { btn: 'tab-refunds', sec: 'section-refunds' },
        { btn: 'tab-credits', sec: 'section-credits' }
    ];

    tabs.forEach(({ btn, sec }) => {
        const btnEl = document.getElementById(btn);
        if (btnEl) {
            btnEl.addEventListener('click', () => {
                tabs.forEach(t => {
                    document.getElementById(t.btn)?.classList.remove('active');
                    document.getElementById(t.btn)?.setAttribute('aria-selected', 'false');
                    const secEl = document.getElementById(t.sec);
                    if (secEl) secEl.style.display = 'none';
                });
                btnEl.classList.add('active');
                btnEl.setAttribute('aria-selected', 'true');
                const activeSec = document.getElementById(sec);
                if (activeSec) activeSec.style.display = 'block';

                if (sec === 'section-transactions') loadTransactions();
                if (sec === 'section-refunds') loadRefunds();
                if (sec === 'section-credits') loadCredits();
            });
        }
    });

    // Invoice Search & Filter
    document.getElementById('invoice-status-filter')?.addEventListener('change', filterInvoices);
    document.getElementById('invoice-search')?.addEventListener('input', filterInvoices);

    // Transaction Search & Filter
    document.getElementById('tx-status-filter')?.addEventListener('change', filterTransactions);
    document.getElementById('tx-search')?.addEventListener('input', filterTransactions);

    // Modals
    setupModalListeners();
}

function setupModalListeners() {
    // Invoice Detail Modal
    const invModal = document.getElementById('modal-invoice-detail');
    document.getElementById('btn-close-inv-modal')?.addEventListener('click', () => {
        invModal?.classList.remove('open');
    });

    // Transaction Detail Modal
    const txModal = document.getElementById('modal-tx-detail');
    document.getElementById('btn-close-tx-modal')?.addEventListener('click', () => {
        txModal?.classList.remove('open');
    });
    document.getElementById('btn-tx-modal-close')?.addEventListener('click', () => {
        txModal?.classList.remove('open');
    });

    // Refund Modal
    const refundModal = document.getElementById('modal-refund-request');
    document.getElementById('btn-close-refund-modal')?.addEventListener('click', () => {
        refundModal?.classList.remove('open');
        refundRequestIdempotencyKey = null;
    });
    document.getElementById('btn-cancel-refund')?.addEventListener('click', () => {
        refundModal?.classList.remove('open');
        refundRequestIdempotencyKey = null;
    });

    // Refund Form Submit
    document.getElementById('form-refund-request')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const txId = Number(document.getElementById('refund-tx-id')?.value);
        const amount = Number(document.getElementById('refund-amount-input')?.value);
        const reason = document.getElementById('refund-reason-input')?.value?.trim();

        if (!Number.isFinite(amount) || amount <= 0 || !reason) {
            alert('Enter a positive refund amount and a reason before submitting.');
            return;
        }
        if (!refundRequestIdempotencyKey) {
            refundRequestIdempotencyKey = createRequestIdempotencyKey();
        }

        const submitBtn = document.getElementById('btn-submit-refund');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Submitting...';
        }

        try {
            await billingApi.requestRefund({
                transactionId: txId,
                amount: amount,
                reason: reason,
                idempotencyKey: refundRequestIdempotencyKey
            }, refundRequestIdempotencyKey);
            alert('Refund request submitted successfully. It will be reviewed in accordance with policy.');
            refundModal?.classList.remove('open');
            refundRequestIdempotencyKey = null;
            loadRefunds();
            refreshBillingData();
        } catch (err) {
            alert('Could not submit refund request: ' + (err.message || err));
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Request';
            }
        }
    });
}

// =========================================================================
// DATA LOADING
// =========================================================================
async function loadAccounts() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (!userStr) return;
        const user = JSON.parse(userStr);
        const userId = user.id || user.userId;

        const accounts = await billingApi.getUserBillingAccounts(userId);
        const select = document.getElementById('account-select');
        if (select && accounts && accounts.length > 0) {
            select.innerHTML = accounts.map(acc => {
                const isCompany = acc.accountType === 'COMPANY';
                const val = isCompany ? `company:${acc.companyId}` : 'personal';
                return `<option value="${val}">${escapeHtml(acc.displayName || acc.accountNumber)}</option>`;
            }).join('');
        }
    } catch (e) {
        console.warn('Error loading account options:', e);
    }
}

async function refreshBillingData() {
    await Promise.all([
        loadOverview(),
        loadInvoices()
    ]);
}

async function loadOverview() {
    try {
        let overview = null;
        try {
            overview = await billingApi.getBillingOverview(currentAccountContext);
        } catch (e) {
            // Fallback to subscription lifecycle endpoint if overview isn't populated
            try {
                const subRes = await fetch('/api/v1/billing/subscriptions/lifecycle/current', {
                    headers: {
                        'Authorization': `Bearer ${localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || ''}`,
                        'Accept': 'application/json'
                    }
                });
                if (subRes.ok) {
                    const json = await subRes.json();
                    const sub = json?.data || json;
                    if (sub) {
                        overview = {
                            currentPlanName: sub.planName || 'Free Member',
                            currentPrice: sub.currentPrice || 0,
                            currency: sub.currency || 'INR',
                            billingInterval: sub.billingInterval || 'MONTHLY',
                            subscriptionStatus: sub.status === 'NONE' ? 'Active (Free)' : (sub.status || 'Active'),
                            nextRenewalDate: sub.renewalDate || null,
                            outstandingAmount: 0,
                            creditBalance: 0,
                            totalInvoicesCount: cachedInvoices ? cachedInvoices.length : 0,
                            recentRefundsCount: 0
                        };
                    }
                }
            } catch (err2) {
                console.debug('Subscription lifecycle fallback notice:', err2);
            }
        }

        if (!overview) {
            overview = {
                currentPlanName: 'Free Member',
                currentPrice: 0,
                currency: 'INR',
                billingInterval: 'MONTHLY',
                subscriptionStatus: 'Active (Free)',
                nextRenewalDate: null,
                outstandingAmount: 0,
                creditBalance: 0,
                totalInvoicesCount: cachedInvoices ? cachedInvoices.length : 0,
                recentRefundsCount: 0
            };
        }

        cachedOverview = overview;
        renderOverviewMetrics(overview);
    } catch (e) {
        console.warn('Could not load billing overview:', e);
        renderOverviewMetrics({
            currentPlanName: 'Free Member',
            currentPrice: 0,
            currency: 'INR',
            billingInterval: 'MONTHLY',
            subscriptionStatus: 'Active (Free)',
            nextRenewalDate: null,
            outstandingAmount: 0,
            creditBalance: 0,
            totalInvoicesCount: 0,
            recentRefundsCount: 0
        });
    }
}

function renderOverviewMetrics(overview) {
    if (!overview) return;

    const planNameEl = document.getElementById('metric-plan-name');
    const planPriceEl = document.getElementById('metric-plan-price');
    const renewalEl = document.getElementById('metric-renewal-date');
    const statusEl = document.getElementById('metric-subscription-status');
    const outstandingEl = document.getElementById('metric-outstanding-amount');
    const invCountEl = document.getElementById('metric-invoices-count');
    const creditEl = document.getElementById('metric-credit-balance');
    const refundCountEl = document.getElementById('metric-refunds-count');

    if (planNameEl) planNameEl.textContent = overview.currentPlanName || 'Free Member';
    if (planPriceEl) {
        const cur = overview.currency || 'INR';
        const price = overview.currentPrice ? formatCurrency(cur, overview.currentPrice) : 'Free';
        const interval = overview.billingInterval ? ` / ${overview.billingInterval.toLowerCase()}` : '';
        planPriceEl.textContent = `${price}${interval}`;
    }

    if (renewalEl) {
        renewalEl.textContent = overview.nextRenewalDate ? formatDate(overview.nextRenewalDate) : '—';
    }
    if (statusEl) {
        statusEl.textContent = `Status: ${overview.subscriptionStatus || 'Active'}`;
    }

    if (outstandingEl) {
        outstandingEl.textContent = formatCurrency(overview.currency || 'INR', overview.outstandingAmount || 0);
    }
    if (invCountEl) {
        invCountEl.textContent = `${overview.totalInvoicesCount || 0} historical invoices`;
    }

    if (creditEl) {
        creditEl.textContent = formatCurrency(overview.currency || 'INR', overview.creditBalance || 0);
    }
    if (refundCountEl) {
        refundCountEl.textContent = `${overview.recentRefundsCount || 0} refund records`;
    }
}

// =========================================================================
// SECTION B: INVOICES
// =========================================================================
async function loadInvoices() {
    const tbody = document.getElementById('invoices-tbody');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Loading authoritative invoices...</td></tr>`;
    }

    try {
        const invoices = await billingApi.getInvoices(currentAccountContext);
        cachedInvoices = Array.isArray(invoices) ? invoices : [];
        renderInvoices(cachedInvoices);
    } catch (e) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Unable to load invoices. Please refresh or try again later.</td></tr>`;
        }
    }
}

function filterInvoices() {
    const status = document.getElementById('invoice-status-filter')?.value || 'ALL';
    const search = document.getElementById('invoice-search')?.value?.trim().toLowerCase() || '';

    const filtered = cachedInvoices.filter(inv => {
        const matchStatus = (status === 'ALL') ||
            (inv.status && inv.status.toUpperCase() === status) ||
            (inv.paymentStatus && inv.paymentStatus.toUpperCase() === status);

        const matchSearch = !search ||
            (inv.invoiceNumber && inv.invoiceNumber.toLowerCase().includes(search));

        return matchStatus && matchSearch;
    });

    renderInvoices(filtered);
}

function renderInvoices(invoices) {
    const tbody = document.getElementById('invoices-tbody');
    const pageInfo = document.getElementById('invoices-page-info');
    if (!tbody) return;

    if (!invoices || invoices.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" class="bc-empty-state">
                    <div class="bc-empty-icon">&#128196;</div>
                    <div class="bc-empty-title">No Invoices Found</div>
                    <p>There are no billing invoices recorded for this account.</p>
                </td>
            </tr>
        `;
        if (pageInfo) pageInfo.textContent = 'Showing 0 invoices';
        return;
    }

    if (pageInfo) pageInfo.textContent = `Showing ${invoices.length} authoritative invoice(s)`;

    tbody.innerHTML = invoices.map(inv => {
        const invNo = inv.invoiceNumber || `INV-${inv.id}`;
        const dateStr = inv.invoiceDate ? formatDate(inv.invoiceDate) : '—';
        const periodStr = (inv.periodStart && inv.periodEnd) ?
            `${formatDate(inv.periodStart)} – ${formatDate(inv.periodEnd)}` : 'Single Event';
        const totalFormatted = formatCurrency(inv.currency || 'INR', inv.totalAmount || 0);

        const paymentStatus = (inv.paymentStatus || 'PAID').toUpperCase();
        let badgeClass = 'green';
        if (paymentStatus === 'PENDING' || paymentStatus === 'UNPAID') badgeClass = 'yellow';
        else if (paymentStatus === 'FAILED' || paymentStatus === 'OVERDUE') badgeClass = 'red';
        else if (paymentStatus === 'REFUNDED') badgeClass = 'purple';

        const docStatus = inv.documentStatus || 'GENERATED';
        const docBadgeClass = docStatus === 'GENERATED' ? 'green' : (docStatus === 'FAILED' ? 'red' : 'yellow');

        return `
            <tr>
                <td><strong class="bc-mono">${escapeHtml(invNo)}</strong></td>
                <td>${escapeHtml(dateStr)}</td>
                <td style="font-size: 0.85rem; color: var(--bc-text-muted);">${escapeHtml(periodStr)}</td>
                <td><strong>${escapeHtml(totalFormatted)}</strong></td>
                <td><span class="bc-badge ${badgeClass}">${escapeHtml(paymentStatus)}</span></td>
                <td><span class="bc-badge ${docBadgeClass}">${escapeHtml(docStatus)}</span></td>
                <td style="text-align: right;">
                    <button class="bc-btn bc-btn-sm btn-inv-detail" data-id="${inv.id}">Details</button>
                    <button class="bc-btn bc-btn-sm bc-btn-primary btn-inv-dl" data-id="${inv.id}" data-no="${escapeHtml(invNo)}" data-status="${escapeHtml(docStatus)}">Download PDF</button>
                    <button class="bc-btn bc-btn-sm btn-inv-resend" data-id="${inv.id}" data-no="${escapeHtml(invNo)}">Email</button>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row events
    tbody.querySelectorAll('.btn-inv-detail').forEach(btn => {
        btn.addEventListener('click', () => openInvoiceDetailModal(btn.dataset.id));
    });

    tbody.querySelectorAll('.btn-inv-dl').forEach(btn => {
        btn.addEventListener('click', () => handleDownloadPdf(btn.dataset.id, btn.dataset.no, btn.dataset.status));
    });

    tbody.querySelectorAll('.btn-inv-resend').forEach(btn => {
        btn.addEventListener('click', () => handleResendEmail(btn.dataset.id, btn.dataset.no));
    });
}

async function openInvoiceDetailModal(invoiceId) {
    const modal = document.getElementById('modal-invoice-detail');
    const content = document.getElementById('modal-inv-content');
    const title = document.getElementById('modal-inv-title');
    const subtitle = document.getElementById('modal-inv-subtitle');
    const dlBtn = document.getElementById('btn-modal-download-pdf');
    const resendBtn = document.getElementById('btn-modal-resend-email');

    if (!modal || !content) return;

    content.innerHTML = `<div class="bc-empty-state">Loading immutable invoice snapshot...</div>`;
    modal.classList.add('open');

    try {
        const inv = await billingApi.getInvoiceDetail(invoiceId);
        if (title) title.textContent = `Invoice ${inv.invoiceNumber}`;
        if (subtitle) subtitle.textContent = `Issued on ${formatDate(inv.invoiceDate)} • ${inv.paymentStatus || 'PAID'}`;

        if (dlBtn) {
            dlBtn.onclick = () => handleDownloadPdf(inv.id, inv.invoiceNumber, inv.documentStatus);
        }
        if (resendBtn) {
            resendBtn.onclick = () => handleResendEmail(inv.id, inv.invoiceNumber);
        }

        const linesHtml = (inv.lines && inv.lines.length > 0) ? inv.lines.map(l => `
            <tr>
                <td>${escapeHtml(l.description)}</td>
                <td style="text-align: center;">${l.quantity || 1}</td>
                <td style="text-align: right;">${formatCurrency(inv.currency, l.unitPrice)}</td>
                <td style="text-align: right;"><strong>${formatCurrency(inv.currency, l.totalPrice)}</strong></td>
            </tr>
        `).join('') : `<tr><td colspan="4" class="bc-empty-state">No individual itemized lines</td></tr>`;

        content.innerHTML = `
            <div class="bc-inv-grid">
                <div class="bc-inv-entity">
                    <h4>Seller / Issuer</h4>
                    <p><strong>${escapeHtml(inv.sellerLegalName || 'HirrApp Inc.')}</strong></p>
                    <p>Tax ID: ${escapeHtml(inv.sellerTaxId || 'GSTIN-HYRR-2026')}</p>
                    <p>${escapeHtml(inv.sellerAddress || 'Bengaluru, Karnataka, India')}</p>
                </div>
                <div class="bc-inv-entity">
                    <h4>Customer / Billed To</h4>
                    <p><strong>${escapeHtml(inv.customerName || 'Authorized Customer')}</strong></p>
                    <p>${escapeHtml(inv.customerEmail || 'billing@customer.com')}</p>
                    <p>${escapeHtml(inv.billingAddress || 'Registered Account Address')}</p>
                    ${inv.customerTaxId ? `<p>Tax ID: ${escapeHtml(inv.customerTaxId)}</p>` : ''}
                </div>
            </div>

            <div class="bc-table-wrap" style="margin-bottom: 0;">
                <table class="bc-table">
                    <thead>
                        <tr>
                            <th>Line Item</th>
                            <th style="text-align: center;">Qty</th>
                            <th style="text-align: right;">Unit Price</th>
                            <th style="text-align: right;">Amount</th>
                        </tr>
                    </thead>
                    <tbody>${linesHtml}</tbody>
                </table>
            </div>

            <div class="bc-inv-totals-box">
                <div class="bc-inv-row">
                    <span>Subtotal:</span>
                    <span>${formatCurrency(inv.currency, inv.subtotal || inv.totalAmount)}</span>
                </div>
                ${inv.discountAmount && Number(inv.discountAmount) > 0 ? `
                <div class="bc-inv-row" style="color: var(--bc-success);">
                    <span>Discount:</span>
                    <span>-${formatCurrency(inv.currency, inv.discountAmount)}</span>
                </div>` : ''}
                ${inv.taxAmount && Number(inv.taxAmount) > 0 ? `
                <div class="bc-inv-row">
                    <span>Tax (${inv.taxLabel || 'GST'} ${inv.taxRate || ''}%):</span>
                    <span>${formatCurrency(inv.currency, inv.taxAmount)}</span>
                </div>` : ''}
                ${inv.creditsApplied && Number(inv.creditsApplied) > 0 ? `
                <div class="bc-inv-row" style="color: var(--bc-purple);">
                    <span>Credits Applied:</span>
                    <span>-${formatCurrency(inv.currency, inv.creditsApplied)}</span>
                </div>` : ''}
                <div class="bc-inv-row total">
                    <span>Total Amount:</span>
                    <span>${formatCurrency(inv.currency, inv.totalAmount)}</span>
                </div>
                <div class="bc-inv-row" style="margin-top: 0.5rem; font-size: 0.85rem;">
                    <span>Amount Paid:</span>
                    <span style="color: var(--bc-success); font-weight: 600;">${formatCurrency(inv.currency, inv.amountPaid || inv.totalAmount)}</span>
                </div>
                ${inv.amountDue && Number(inv.amountDue) > 0 ? `
                <div class="bc-inv-row" style="font-size: 0.85rem;">
                    <span>Amount Due:</span>
                    <span style="color: var(--bc-danger); font-weight: 600;">${formatCurrency(inv.currency, inv.amountDue)}</span>
                </div>` : ''}
            </div>

            ${inv.documentHash ? `
            <div class="bc-hash-box">
                <strong>Cryptographic SHA-256 Snapshot Hash:</strong><br>
                ${escapeHtml(inv.documentHash)}
            </div>` : ''}
        `;
    } catch (err) {
        content.innerHTML = `<div class="bc-empty-state" style="color: var(--bc-danger);">Could not load invoice snapshot: ${escapeHtml(err.message || err)}</div>`;
    }
}

async function handleDownloadPdf(invoiceId, invoiceNumber, docStatus) {
    const downloadButton = document.getElementById('btn-modal-download-pdf');
    const originalText = downloadButton?.textContent;
    if (downloadButton) {
        downloadButton.disabled = true;
        downloadButton.textContent = 'Verifying document…';
    }

    try {
        const document = await billingApi.getInvoiceDocument(invoiceId);
        const status = document?.status || docStatus;
        if (status === 'PENDING' || status === 'PENDING_GENERATION' || status === 'GENERATING') {
            alert(`Document generation for invoice ${invoiceNumber} is in progress. Please try again shortly.`);
            return;
        }
        if (status === 'GENERATION_FAILED' || status === 'STORAGE_FAILED' || status === 'FAILED') {
            alert(`Invoice document verification is recovering a stored copy. Please retry in a moment.`);
            return;
        }
        if (downloadButton) downloadButton.textContent = 'Downloading…';
        await billingApi.downloadInvoicePdf(invoiceId, invoiceNumber);
    } catch (err) {
        alert(`Download failed: ${err.message || err}. Please contact billing support if the issue persists.`);
    } finally {
        if (downloadButton) {
            downloadButton.disabled = false;
            downloadButton.textContent = originalText || 'Download PDF';
        }
    }
}

async function handleResendEmail(invoiceId, invoiceNumber) {
    try {
        await billingApi.resendInvoice(invoiceId, 'Customer self-service portal resend');
        alert(`Invoice ${invoiceNumber} has been queued for email delivery.`);
    } catch (err) {
        alert(`Email delivery failed: ${err.message || err}`);
    }
}

// =========================================================================
// SECTION C: TRANSACTIONS
// =========================================================================
async function loadTransactions() {
    const tbody = document.getElementById('transactions-tbody');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Loading payment transactions...</td></tr>`;
    }

    try {
        const txs = await billingApi.getTransactions(currentAccountContext);
        cachedTransactions = Array.isArray(txs) ? txs : [];
        renderTransactions(cachedTransactions);
    } catch (e) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Unable to load transactions.</td></tr>`;
        }
    }
}

function filterTransactions() {
    const status = document.getElementById('tx-status-filter')?.value || 'ALL';
    const search = document.getElementById('tx-search')?.value?.trim().toLowerCase() || '';

    const filtered = cachedTransactions.filter(tx => {
        const matchStatus = (status === 'ALL') || (tx.status && tx.status.toUpperCase() === status);
        const matchSearch = !search ||
            (tx.transactionNo && tx.transactionNo.toLowerCase().includes(search)) ||
            (tx.providerOrderId && tx.providerOrderId.toLowerCase().includes(search)) ||
            (tx.providerPaymentId && tx.providerPaymentId.toLowerCase().includes(search));

        return matchStatus && matchSearch;
    });

    renderTransactions(filtered);
}

function renderTransactions(transactions) {
    const tbody = document.getElementById('transactions-tbody');
    const pageInfo = document.getElementById('tx-page-info');
    if (!tbody) return;

    if (!transactions || transactions.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" class="bc-empty-state">
                    <div class="bc-empty-icon">&#128179;</div>
                    <div class="bc-empty-title">No Transactions Recorded</div>
                    <p>No payment attempts or transactions have been processed on this account yet.</p>
                </td>
            </tr>
        `;
        if (pageInfo) pageInfo.textContent = 'Showing 0 transactions';
        return;
    }

    if (pageInfo) pageInfo.textContent = `Showing ${transactions.length} transaction(s)`;

    tbody.innerHTML = transactions.map(tx => {
        const txNo = tx.transactionNo || `TX-${tx.id}`;
        const dateStr = tx.createdAt ? formatDate(tx.createdAt) : '—';
        const formattedAmt = formatCurrency(tx.currency || 'INR', tx.amount || 0);

        const status = (tx.status || 'PENDING').toUpperCase();
        let badgeClass = 'yellow';
        if (status === 'SUCCEEDED') badgeClass = 'green';
        else if (status === 'FAILED') badgeClass = 'red';
        else if (status === 'REFUNDED') badgeClass = 'purple';

        const canRefund = status === 'SUCCEEDED' && !tx.refunded;

        return `
            <tr>
                <td><strong class="bc-mono">${escapeHtml(txNo)}</strong></td>
                <td>${escapeHtml(dateStr)}</td>
                <td>${escapeHtml(tx.planName || 'Subscription Checkout')}</td>
                <td><strong>${escapeHtml(formattedAmt)}</strong></td>
                <td><span style="font-size: 0.85rem; color: var(--bc-text-muted);">${escapeHtml(tx.provider || 'RAZORPAY')}</span></td>
                <td><span class="bc-badge ${badgeClass}">${escapeHtml(status)}</span></td>
                <td style="text-align: right;">
                    <button class="bc-btn bc-btn-sm btn-tx-detail" data-id="${tx.id}">Details</button>
                    ${canRefund ? `<button class="bc-btn bc-btn-sm btn-tx-refund" data-id="${tx.id}" data-no="${escapeHtml(txNo)}" data-amt="${tx.amount}">Refund</button>` : ''}
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-tx-detail').forEach(btn => {
        btn.addEventListener('click', () => openTransactionDetailModal(btn.dataset.id));
    });

    tbody.querySelectorAll('.btn-tx-refund').forEach(btn => {
        btn.addEventListener('click', () => openRefundModal(btn.dataset.id, btn.dataset.no, btn.dataset.amt));
    });
}

async function openTransactionDetailModal(transactionId) {
    const modal = document.getElementById('modal-tx-detail');
    const content = document.getElementById('modal-tx-content');
    const refundBtn = document.getElementById('btn-tx-modal-refund');
    if (!modal || !content) return;

    content.innerHTML = `<div class="bc-empty-state">Loading transaction details...</div>`;
    modal.classList.add('open');

    try {
        const tx = await billingApi.getTransactionDetail(transactionId);
        const canRefund = tx.status === 'SUCCEEDED' && !tx.refunded;
        if (refundBtn) {
            refundBtn.style.display = canRefund ? 'inline-flex' : 'none';
            refundBtn.onclick = () => {
                modal.classList.remove('open');
                openRefundModal(tx.id, tx.transactionNo, tx.amount);
            };
        }

        content.innerHTML = `
            <div class="bc-inv-grid">
                <div class="bc-inv-entity">
                    <h4>Payment Information</h4>
                    <p><strong>Ref:</strong> <span class="bc-mono">${escapeHtml(tx.transactionNo)}</span></p>
                    <p><strong>Amount:</strong> ${formatCurrency(tx.currency, tx.amount)}</p>
                    <p><strong>Status:</strong> ${escapeHtml(tx.status)}</p>
                    <p><strong>Created:</strong> ${formatDate(tx.createdAt)}</p>
                </div>
                <div class="bc-inv-entity">
                    <h4>Provider Reference</h4>
                    <p><strong>Provider:</strong> ${escapeHtml(tx.provider || 'RAZORPAY')}</p>
                    <p><strong>Order ID:</strong> ${escapeHtml(tx.providerOrderId || '—')}</p>
                    <p><strong>Payment ID:</strong> ${escapeHtml(tx.providerPaymentId || '—')}</p>
                    ${tx.invoiceNumber ? `<p><strong>Linked Invoice:</strong> ${escapeHtml(tx.invoiceNumber)}</p>` : ''}
                </div>
            </div>
            ${tx.failureReason ? `
            <div style="background: rgba(239, 68, 68, 0.1); border: 1px solid rgba(239, 68, 68, 0.3); padding: 1rem; border-radius: 8px; margin-top: 1rem;">
                <h4 style="margin: 0 0 0.5rem; color: #f87171; font-size: 0.85rem;">Payment Note</h4>
                <p style="margin: 0; font-size: 0.85rem; color: #fca5a5;">${escapeHtml(tx.failureReason)}</p>
            </div>` : ''}
        `;
    } catch (err) {
        content.innerHTML = `<div class="bc-empty-state" style="color: var(--bc-danger);">Could not load transaction: ${escapeHtml(err.message || err)}</div>`;
    }
}

function openRefundModal(txId, txNo, maxAmount) {
    const modal = document.getElementById('modal-refund-request');
    const txIdInput = document.getElementById('refund-tx-id');
    const txNoInput = document.getElementById('refund-tx-no');
    const amtInput = document.getElementById('refund-amount-input');
    const reasonInput = document.getElementById('refund-reason-input');

    if (!modal) return;
    if (txIdInput) txIdInput.value = txId;
    if (txNoInput) txNoInput.value = txNo;
    if (amtInput) {
        amtInput.value = maxAmount;
        amtInput.max = maxAmount;
    }
    if (reasonInput) reasonInput.value = '';
    refundRequestIdempotencyKey = createRequestIdempotencyKey();

    modal.classList.add('open');
}

// =========================================================================
// SECTION D: REFUNDS & CREDITS
// =========================================================================
async function loadRefunds() {
    const tbody = document.getElementById('refunds-tbody');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Loading refund records...</td></tr>`;
    }

    try {
        const refunds = await billingApi.getRefundHistory(currentAccountContext.billingAccountId);
        if (!tbody) return;

        if (!refunds || refunds.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" class="bc-empty-state">
                        <div class="bc-empty-icon">&#8635;</div>
                        <div class="bc-empty-title">No Refund Records</div>
                        <p>There are no processed or pending refund requests for this account.</p>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = refunds.map(r => {
            const dateStr = r.createdAt ? formatDate(r.createdAt) : '—';
            const amtStr = formatCurrency(r.currency || 'INR', r.amount || 0);
            const status = (r.status || 'COMPLETED').toUpperCase();

            let badgeClass = 'green';
            if (status.includes('PENDING') || status.includes('REQUESTED')) badgeClass = 'yellow';
            else if (status.includes('FAILED') || status.includes('REJECTED')) badgeClass = 'red';

            return `
                <tr>
                    <td><strong class="bc-mono">${escapeHtml(r.refundNo || `REF-${r.id}`)}</strong></td>
                    <td>${escapeHtml(dateStr)}</td>
                    <td><span class="bc-mono" style="font-size: 0.8rem;">${escapeHtml(r.originalTransactionNo || `TX-${r.transactionId || '—'}`)}</span></td>
                    <td><strong>${escapeHtml(amtStr)}</strong></td>
                    <td style="font-size: 0.85rem; color: var(--bc-text-muted);">${escapeHtml(r.reason || 'Customer requested refund')}</td>
                    <td><span class="bc-badge ${badgeClass}">${escapeHtml(status)}</span></td>
                    <td style="text-align: right;">
                        <button class="bc-btn bc-btn-sm" onclick="alert('Refund Ref: ${escapeHtml(r.refundNo || '')}\\nStatus: ${status}\\nAmount: ${amtStr}')">View</button>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" class="bc-empty-state">Unable to load refund records.</td></tr>`;
        }
    }
}

async function loadCredits() {
    const tbody = document.getElementById('credits-tbody');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="6" class="bc-empty-state">Loading credit ledger history...</td></tr>`;
    }

    try {
        const ledger = await billingApi.getCreditLedgerHistory(currentAccountContext);
        const entries = (ledger && ledger.content) ? ledger.content : (Array.isArray(ledger) ? ledger : []);
        if (!tbody) return;

        if (!entries || entries.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" class="bc-empty-state">
                        <div class="bc-empty-icon">&#128176;</div>
                        <div class="bc-empty-title">No Credit Adjustments</div>
                        <p>No credit ledger debits or promotional credits have been applied.</p>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = entries.map(entry => {
            const dateStr = entry.createdAt ? formatDate(entry.createdAt) : '—';
            const amtStr = formatCurrency(entry.currency || 'INR', entry.amount || 0);
            const balStr = formatCurrency(entry.currency || 'INR', entry.balanceAfter || 0);

            return `
                <tr>
                    <td><strong class="bc-mono">${escapeHtml(entry.entryRef || `LED-${entry.id || '0'}`)}</strong></td>
                    <td>${escapeHtml(dateStr)}</td>
                    <td><span class="bc-badge blue">${escapeHtml(entry.entryType || 'CREDIT')}</span></td>
                    <td><strong>${escapeHtml(amtStr)}</strong></td>
                    <td style="color: var(--bc-success); font-weight: 600;">${escapeHtml(balStr)}</td>
                    <td style="font-size: 0.85rem; color: var(--bc-text-muted);">${escapeHtml(entry.description || 'Promotional or Adjustment credit')}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="6" class="bc-empty-state">Unable to load credit ledger.</td></tr>`;
        }
    }
}

// =========================================================================
// UTILITIES
// =========================================================================
function formatCurrency(currency, amount) {
    if (amount === undefined || amount === null) return '—';
    const num = Number(amount);
    const cur = currency || 'INR';

    try {
        return new Intl.NumberFormat('en-IN', {
            style: 'currency',
            currency: cur,
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        }).format(num);
    } catch (e) {
        return `${cur} ${num.toFixed(2)}`;
    }
}

function createRequestIdempotencyKey() {
    if (window.crypto?.randomUUID) return `refund-${window.crypto.randomUUID()}`;
    const random = new Uint32Array(2);
    window.crypto?.getRandomValues?.(random);
    return `refund-${Date.now().toString(36)}-${random[0].toString(36)}${random[1].toString(36)}`;
}

function formatDate(dateInput) {
    if (!dateInput) return '—';
    const d = new Date(dateInput);
    return d.toLocaleDateString('en-US', {
        month: 'short',
        day: '2-digit',
        year: 'numeric'
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
