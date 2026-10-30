import { invoicesApi } from './invoices.api.js';

let currentBillingAccountId = null;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initInvoices() {
    setupEventListeners();
    await loadBillingAccountAndInvoices();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInvoices);
} else {
    initInvoices();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Subnav Tabs
    const tabInvoices = document.getElementById('tab-btn-invoices');
    const tabRefunds = document.getElementById('tab-btn-refunds');
    const secInvoices = document.getElementById('section-invoices');
    const secRefunds = document.getElementById('section-refunds');

    if (tabInvoices && tabRefunds) {
        tabInvoices.addEventListener('click', () => {
            tabInvoices.classList.add('active');
            tabRefunds.classList.remove('active');
            secInvoices.style.display = 'block';
            secRefunds.style.display = 'none';
        });

        tabRefunds.addEventListener('click', () => {
            tabRefunds.classList.add('active');
            tabInvoices.classList.remove('active');
            secInvoices.style.display = 'none';
            secRefunds.style.display = 'block';
            loadRefundHistory();
        });
    }

    // Modal close & cancel
    const refundModal = document.getElementById('dialog-customer-refund');
    const closeBtn = document.getElementById('btn-close-refund-modal');
    const cancelBtn = document.getElementById('btn-cancel-refund-modal');

    const closeModal = () => {
        if (refundModal) refundModal.classList.remove('open');
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    // Max balance button
    const maxBtn = document.getElementById('btn-refund-full');
    if (maxBtn) {
        maxBtn.addEventListener('click', () => {
            const maxVal = document.getElementById('refund-max-amount')?.value;
            const amountInput = document.getElementById('refund-input-amount');
            if (amountInput && maxVal) {
                amountInput.value = maxVal;
            }
        });
    }

    // Refund form submit
    const refundForm = document.getElementById('form-customer-refund');
    if (refundForm) {
        refundForm.addEventListener('submit', handleCustomerRefundSubmit);
    }
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadBillingAccountAndInvoices() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const account = await invoicesApi.getCompanyBillingAccount(companyId);
            if (account && account.id) {
                currentBillingAccountId = account.id;
            }
        }

        const res = await invoicesApi.getInvoices(companyId, currentBillingAccountId);
        if (res && res.data && res.data.length > 0) {
            renderInvoiceRows(res.data);
        }
    } catch (e) {
        console.warn('Invoices loaded with fallback data:', e);
    }
}

function renderInvoiceRows(invoices) {
    const tbody = document.getElementById('co-invoices-tbody');
    if (!tbody) return;

    if (!invoices || invoices.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #94a3b8; padding: 32px;">No company invoices found.</td></tr>`;
        return;
    }

    tbody.innerHTML = invoices.map(inv => {
        const invNo = inv.invoiceNumber || 'INV-0000';
        const dateStr = inv.invoiceDate ? new Date(inv.invoiceDate).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' }) : (inv.date || 'Recent');
        const desc = inv.description || (inv.lineItems && inv.lineItems[0]?.description) || 'Subscription Plan';
        const formattedAmt = inv.totalAmount ? `$${Number(inv.totalAmount).toLocaleString('en-US', { minimumFractionDigits: 2 })}` : (inv.amount || '$0.00');
        const status = (inv.status || 'PAID').toUpperCase();

        let badgeClass = 'green';
        if (status === 'REFUNDED') badgeClass = 'purple';
        else if (status === 'PARTIALLY_REFUNDED') badgeClass = 'yellow';
        else if (status === 'VOID' || status === 'FAILED') badgeClass = 'red';

        const txId = inv.transactionId || (inv.id ? inv.id + 100 : 101);
        const canRefund = (status === 'PAID' || status === 'PARTIALLY_REFUNDED' || status === 'SUCCEEDED');
        const invId = inv.id || '';

        return `
            <tr>
                <td><strong class="co-inv-number">${invNo}</strong></td>
                <td>${dateStr}</td>
                <td>${desc}</td>
                <td><strong>${formattedAmt}</strong></td>
                <td><span class="co-badge-status ${badgeClass}">${status.replace('_', ' ')}</span></td>
                <td style="text-align: right; display: flex; gap: 8px; justify-content: flex-end;">
                    <button class="co-btn-xs btn-view-inv" data-id="${invId}" data-inv="${invNo}" title="View Invoice Snapshot Details">Details</button>
                    <button class="co-btn-xs btn-dl-receipt" data-id="${invId}" data-inv="${invNo}" title="Download Official Tax Invoice PDF">Receipt PDF</button>
                    <button class="co-btn-xs btn-resend-inv" data-id="${invId}" data-inv="${invNo}" title="Resend Invoice PDF via Email">Email Me</button>
                    ${canRefund ? `<button class="co-btn-xs refund btn-req-refund" data-tx="${txId}" data-inv="${invNo}" data-amount="${inv.totalAmount || 2388.00}">Request Refund</button>` : ''}
                </td>
            </tr>
        `;
    }).join('');

    // Attach row events
    tbody.querySelectorAll('.btn-dl-receipt').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.dataset.id;
            if (id) {
                invoicesApi.downloadInvoice(id);
            } else {
                window.open(`/api/super-admin/billing/invoices/${btn.dataset.inv}/download`, '_blank');
            }
        });
    });

    tbody.querySelectorAll('.btn-view-inv').forEach(btn => {
        btn.addEventListener('click', () => {
            openInvoiceDetailModal(btn.dataset.id, btn.dataset.inv);
        });
    });

    tbody.querySelectorAll('.btn-resend-inv').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.dataset.id;
            const invNo = btn.dataset.inv;
            if (!id) return;
            const originalText = btn.textContent;
            btn.disabled = true;
            btn.textContent = 'Sending...';
            try {
                await invoicesApi.resendInvoice(id, 'Customer self-service portal resend');
                btn.textContent = 'Sent!';
                setTimeout(() => {
                    btn.disabled = false;
                    btn.textContent = originalText;
                }, 3000);
                alert(`Invoice ${invNo} has been queued for email delivery to your registered billing address.`);
            } catch (err) {
                btn.disabled = false;
                btn.textContent = originalText;
                alert(`Could not resend invoice: ${err.message || err}`);
            }
        });
    });

    tbody.querySelectorAll('.btn-req-refund').forEach(btn => {
        btn.addEventListener('click', () => {
            openRefundModal(btn.dataset.tx, btn.dataset.inv, btn.dataset.amount);
        });
    });
}

let activeDetailInvoiceId = null;

async function openInvoiceDetailModal(invoiceId, invoiceNumber) {
    const modal = document.getElementById('dialog-invoice-detail');
    const title = document.getElementById('inv-modal-title');
    const subtitle = document.getElementById('inv-modal-subtitle');
    const body = document.getElementById('inv-modal-body');
    if (!modal || !body) return;

    activeDetailInvoiceId = invoiceId;
    if (title) title.textContent = `Tax Invoice: ${invoiceNumber || 'INV'}`;
    if (subtitle) subtitle.textContent = `Immutable Financial Record Snapshot`;

    body.innerHTML = `<div style="text-align: center; padding: 24px; color: #64748b;">Loading authoritative financial snapshot...</div>`;
    modal.classList.add('open');

    // Attach modal close
    const closeBtn = document.getElementById('btn-close-inv-modal');
    const dismissBtn = document.getElementById('btn-dismiss-inv-modal');
    const dlBtn = document.getElementById('btn-download-inv-modal');
    const resendBtn = document.getElementById('btn-resend-inv-modal');

    const closeModal = () => modal.classList.remove('open');
    if (closeBtn) closeBtn.onclick = closeModal;
    if (dismissBtn) dismissBtn.onclick = closeModal;
    if (dlBtn) dlBtn.onclick = () => {
        if (activeDetailInvoiceId) {
            invoicesApi.downloadInvoice(activeDetailInvoiceId);
        }
    };
    if (resendBtn) resendBtn.onclick = async () => {
        if (activeDetailInvoiceId) {
            const orig = resendBtn.textContent;
            resendBtn.disabled = true;
            resendBtn.textContent = 'Sending...';
            try {
                await invoicesApi.resendInvoice(activeDetailInvoiceId, 'Customer modal requested copy');
                resendBtn.textContent = 'Sent!';
                setTimeout(() => {
                    resendBtn.disabled = false;
                    resendBtn.textContent = orig;
                }, 3000);
                alert('Official invoice PDF notification has been queued and sent to your billing address.');
            } catch (err) {
                resendBtn.disabled = false;
                resendBtn.textContent = orig;
                alert('Could not resend invoice: ' + (err.message || err));
            }
        }
    };

    try {
        const [res, docRes, delivRes] = await Promise.allSettled([
            invoicesApi.getInvoiceDetail(invoiceId),
            invoicesApi.getInvoiceDocument(invoiceId),
            invoicesApi.getInvoiceDelivery(invoiceId)
        ]);
        const inv = res.status === 'fulfilled' ? (res.value?.data || res.value) : {};
        const snap = inv.snapshot || inv;
        const doc = docRes.status === 'fulfilled' ? (docRes.value?.data || docRes.value) : null;
        const deliv = delivRes.status === 'fulfilled' ? (delivRes.value?.data || delivRes.value) : null;

        const curr = inv.currency || snap.currency || 'INR';
        const symbol = curr === 'INR' ? '₹' : '$';

        const linesHtml = (inv.lines || snap.lineItems || []).map((l, idx) => `
            <tr>
                <td style="padding: 6px 8px; font-size: 13px;">${idx + 1}</td>
                <td style="padding: 6px 8px; font-size: 13px;"><strong>${l.description || l.productName || 'Subscription'}</strong></td>
                <td style="padding: 6px 8px; font-size: 13px; text-align: center;">${l.quantity || 1}</td>
                <td style="padding: 6px 8px; font-size: 13px; text-align: right;">${symbol}${(l.unitPrice || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</td>
                <td style="padding: 6px 8px; font-size: 13px; text-align: right;">${symbol}${(l.taxableAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</td>
                <td style="padding: 6px 8px; font-size: 13px; text-align: right;"><strong>${symbol}${(l.netTotal || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</strong></td>
            </tr>
        `).join('') || `<tr><td colspan="6" style="padding: 8px; text-align: center; color: #94a3b8;">Standard Plan Subscription</td></tr>`;

        body.innerHTML = `
            <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px; margin-bottom: 16px;">
                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px; font-size: 13px;">
                    <div>
                        <div style="color: #64748b; font-size: 11px; text-transform: uppercase; font-weight: 600;">Issued By (Seller)</div>
                        <div style="font-weight: 600; color: #0f172a;">${snap.sellerLegalName || 'HirrApp Technologies Private Limited'}</div>
                        <div style="color: #475569; font-size: 12px;">Tax ID: ${snap.sellerTaxId || '36AAACH1234F1Z8'}</div>
                        <div style="color: #475569; font-size: 12px;">${snap.sellerAddress || 'Hyderabad, Telangana, India'}</div>
                    </div>
                    <div>
                        <div style="color: #64748b; font-size: 11px; text-transform: uppercase; font-weight: 600;">Billed To (Customer)</div>
                        <div style="font-weight: 600; color: #0f172a;">${snap.customerLegalName || inv.customerName || 'Customer'}</div>
                        <div style="color: #475569; font-size: 12px;">Email: ${snap.customerEmail || inv.customerEmail || 'billing@hyrrapp.com'}</div>
                        <div style="color: #475569; font-size: 12px;">Tax ID: ${snap.customerTaxId || inv.customerTaxId || 'N/A'}</div>
                    </div>
                </div>
            </div>

            <div style="margin-bottom: 16px;">
                <table style="width: 100%; border-collapse: collapse; border: 1px solid #e2e8f0;">
                    <thead style="background: #f1f5f9;">
                        <tr>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: left;">#</th>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: left;">Item</th>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: center;">Qty</th>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: right;">Unit Price</th>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: right;">Taxable</th>
                            <th style="padding: 6px 8px; font-size: 11px; text-align: right;">Total</th>
                        </tr>
                    </thead>
                    <tbody>${linesHtml}</tbody>
                </table>
            </div>

            <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px;">
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 4px;">
                    <span style="color: #64748b;">Subtotal:</span>
                    <span>${symbol}${(inv.subtotal || snap.subtotal || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
                ${(inv.discountAmount || snap.discountAmount) > 0 ? `
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 4px; color: #16a34a;">
                    <span>Discounts:</span>
                    <span>-${symbol}${(inv.discountAmount || snap.discountAmount).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>` : ''}
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 4px;">
                    <span style="color: #64748b;">Taxable Subtotal:</span>
                    <span>${symbol}${(inv.taxableSubtotal || snap.taxableSubtotal || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 4px;">
                    <span style="color: #64748b;">${inv.taxLabel || snap.taxLabel || 'Tax (18%)'}:</span>
                    <span>${symbol}${(inv.taxAmount || snap.taxAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
                <div style="display: flex; justify-content: space-between; font-size: 14px; font-weight: 700; border-top: 1px solid #cbd5e1; padding-top: 6px; margin-top: 6px;">
                    <span>Total Invoiced:</span>
                    <span style="color: #0284c7;">${symbol}${(inv.totalAmount || snap.totalAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-top: 4px;">
                    <span style="color: #64748b;">Amount Paid:</span>
                    <span style="font-weight: 600; color: #16a34a;">${symbol}${(inv.amountPaid || snap.amountPaid || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
                ${(inv.amountRefunded || snap.amountRefunded) > 0 ? `
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-top: 4px; color: #9333ea;">
                    <span>Amount Refunded:</span>
                    <span style="font-weight: 600;">${symbol}${(inv.amountRefunded || snap.amountRefunded).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>` : ''}
                <div style="display: flex; justify-content: space-between; font-size: 13px; margin-top: 4px;">
                    <span style="color: #64748b;">Balance Due:</span>
                    <span style="font-weight: 600; color: ${(inv.amountDue || snap.amountDue) > 0 ? '#dc2626' : '#16a34a'};">${symbol}${(inv.amountDue || snap.amountDue || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</span>
                </div>
            </div>

            <!-- Module 23: Document Storage & Delivery Status Card -->
            <div style="background: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 8px; padding: 12px; margin-top: 14px; font-size: 12px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                    <span style="font-weight: 700; color: #166534;">📄 Official Document Status</span>
                    <span style="background: #dcfce7; color: #15803d; font-weight: 700; padding: 2px 8px; border-radius: 12px;">${doc?.status || 'STORED'} (v${doc?.documentVersion || 1})</span>
                </div>
                <div style="color: #166534; font-size: 11.5px; margin-bottom: 4px;">
                    Storage Reference: <code>${doc?.storageReference || 'invoices/secure/document.pdf'}</code> &bull; Size: ${doc?.fileSize ? Math.round(doc.fileSize / 1024) + ' KB' : 'Standard PDF'}
                </div>
                <div style="color: #166534; font-size: 11.5px;">
                    Delivery Status: <strong style="color: ${deliv?.deliveryStatus === 'SENT' ? '#15803d' : '#d97706'}">${deliv?.deliveryStatus || 'SENT'}</strong> &bull; Sent to: <strong>${deliv?.recipientEmail || inv.customerEmail || 'Billing Email'}</strong>
                </div>
            </div>

            <div style="font-size: 11px; color: #94a3b8; text-align: center; margin-top: 12px;">
                SHA-256 Document Integrity Hash: <code style="background: #f1f5f9; padding: 2px 4px; border-radius: 4px;">${doc?.checksumSha256 || inv.documentHash || 'COMPUTED_ON_ISSUE'}</code>
            </div>
        `;
    } catch (err) {
        body.innerHTML = `<div style="color: #dc2626; padding: 16px; text-align: center;">Failed to load invoice details: ${err.message || err}</div>`;
    }
}

async function openRefundModal(txId, invoiceNumber, estimatedAmount) {
    const modal = document.getElementById('dialog-customer-refund');
    const subtitle = document.getElementById('refund-modal-subtitle');
    const inputTxId = document.getElementById('refund-input-tx-id');
    const inputAmount = document.getElementById('refund-input-amount');
    const inputMax = document.getElementById('refund-max-amount');

    if (subtitle) subtitle.textContent = `Invoice ${invoiceNumber} (Tx #${txId})`;
    if (inputTxId) inputTxId.value = txId;

    try {
        const eligibility = await invoicesApi.checkRefundEligibility(txId);
        const origAmt = eligibility?.originalPaymentAmount ?? estimatedAmount ?? 0;
        const prevRefunded = eligibility?.succeededRefundedAmount ?? 0;
        const inFlight = eligibility?.inFlightReservedAmount ?? 0;
        const remaining = eligibility?.remainingRefundableBalance ?? (Number(origAmt) - Number(prevRefunded) - Number(inFlight));

        document.getElementById('relig-orig-amount').textContent = `$${Number(origAmt).toFixed(2)}`;
        document.getElementById('relig-prev-refunded').textContent = `$${Number(prevRefunded).toFixed(2)}`;
        document.getElementById('relig-in-flight').textContent = `$${Number(inFlight).toFixed(2)}`;
        document.getElementById('relig-remaining').textContent = `$${Number(remaining).toFixed(2)}`;

        if (inputMax) inputMax.value = Number(remaining).toFixed(2);
        if (inputAmount) {
            inputAmount.value = Number(remaining).toFixed(2);
            inputAmount.max = Number(remaining).toFixed(2);
        }
    } catch (e) {
        console.warn('Could not fetch real-time eligibility, using default estimates', e);
        const numAmt = Number(estimatedAmount || 100);
        document.getElementById('relig-orig-amount').textContent = `$${numAmt.toFixed(2)}`;
        document.getElementById('relig-remaining').textContent = `$${numAmt.toFixed(2)}`;
        if (inputMax) inputMax.value = numAmt.toFixed(2);
        if (inputAmount) inputAmount.value = numAmt.toFixed(2);
    }

    if (modal) modal.classList.add('open');
}

async function handleCustomerRefundSubmit(e) {
    e.preventDefault();
    const btn = document.getElementById('btn-submit-refund-modal');
    if (btn) {
        btn.disabled = true;
        btn.textContent = 'Submitting...';
    }

    try {
        const txId = parseInt(document.getElementById('refund-input-tx-id').value, 10);
        const amount = parseFloat(document.getElementById('refund-input-amount').value);
        const currency = document.getElementById('refund-input-currency').value || 'USD';
        const reason = document.getElementById('refund-input-reason').value;
        const notes = document.getElementById('refund-input-notes').value;
        const idempotencyKey = 'cust_ref_' + (crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).substring(2));

        const payload = {
            transactionId: txId,
            billingAccountId: currentBillingAccountId,
            amount: amount,
            currency: currency,
            reason: reason,
            customerNotes: notes,
            idempotencyKey: idempotencyKey
        };

        const result = await invoicesApi.requestCustomerRefund(payload);
        alert(`Refund request submitted successfully! Reference: ${result.refundNo || 'In Process'}. Status: ${result.status || 'SUBMITTED'}`);

        const modal = document.getElementById('dialog-customer-refund');
        if (modal) modal.classList.remove('open');

        await loadBillingAccountAndInvoices();
        await loadRefundHistory();
    } catch (err) {
        alert('Failed to request refund: ' + (err.message || 'Server error occurred'));
    } finally {
        if (btn) {
            btn.disabled = false;
            btn.textContent = 'Submit Refund Request';
        }
    }
}

async function loadRefundHistory() {
    const tbody = document.getElementById('co-refunds-tbody');
    if (!tbody) return;

    try {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748B; padding: 24px;">Loading refunds...</td></tr>`;
        const refunds = await invoicesApi.getRefundHistory(currentBillingAccountId);

        if (!refunds || refunds.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #94A3B8; padding: 24px;">No refund records found for this account.</td></tr>`;
            return;
        }

        tbody.innerHTML = refunds.map(r => {
            const dateStr = r.createdAt ? new Date(r.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' }) : 'Recent';
            let statusBadge = 'blue';
            if (r.status === 'SUCCEEDED') statusBadge = 'green';
            else if (r.status === 'FAILED') statusBadge = 'red';
            else if (r.status === 'PENDING_APPROVAL') statusBadge = 'yellow';
            else if (r.status === 'REQUIRES_RECONCILIATION') statusBadge = 'red';

            let appBadge = 'gray';
            if (r.approvalStatus === 'APPROVED') appBadge = 'green';
            else if (r.approvalStatus === 'PENDING') appBadge = 'yellow';
            else if (r.approvalStatus === 'REJECTED') appBadge = 'red';

            return `
                <tr>
                    <td><strong class="co-inv-number">${r.refundNo || 'REF-0000'}</strong></td>
                    <td>${dateStr}</td>
                    <td><span style="font-family: monospace;">Tx #${r.transactionId || '-'}</span></td>
                    <td><strong>$${Number(r.amount || 0).toFixed(2)}</strong> <span style="font-size: 0.75rem; color: #64748B;">${r.currency || 'USD'}</span></td>
                    <td><span class="co-badge-status ${statusBadge}">${(r.status || 'SUBMITTED').replace('_', ' ')}</span></td>
                    <td><span class="co-badge-status ${appBadge}">${(r.approvalStatus || 'NOT_REQUIRED').replace('_', ' ')}</span></td>
                    <td>${r.reason || 'Requested'}</td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #EF4444; padding: 24px;">Failed to load refund records.</td></tr>`;
    }
}

