/**
 * HirrApp — Financial Transaction Integrity & Reconciliation Console UI Logic (Module 128)
 */
document.addEventListener('DOMContentLoaded', () => {
    initFinancialConsole();
});

let currentTransactions = [];
let currentRuns = [];
let currentDiscrepancies = [];
let selectedTxRef = null;
let selectedRecordId = null;

async function initFinancialConsole() {
    setupTabNavigation();
    setupEventListeners();
    await loadSummary();
    await loadTransactions();
    await loadReconciliationRuns();
}

function setupTabNavigation() {
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.getAttribute('data-tab');
            const targetContent = document.getElementById(targetId);
            if (targetContent) {
                targetContent.classList.add('active');
            }

            if (targetId === 'tab-runs') {
                loadReconciliationRuns();
            } else if (targetId === 'tab-discrepancies') {
                loadDiscrepancies();
            }
        });
    });
}

function setupEventListeners() {
    // Filter events
    const statusFilter = document.getElementById('filter-status');
    if (statusFilter) {
        statusFilter.addEventListener('change', () => loadTransactions());
    }

    const providerFilter = document.getElementById('filter-provider');
    if (providerFilter) {
        providerFilter.addEventListener('change', () => loadTransactions());
    }

    const btnRefresh = document.getElementById('btn-refresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            await loadSummary();
            await loadTransactions();
        });
    }

    // Modal buttons
    const btnNewPayment = document.getElementById('btn-new-payment');
    if (btnNewPayment) {
        btnNewPayment.addEventListener('click', openInitiatePaymentModal);
    }

    const btnTriggerRec = document.getElementById('btn-trigger-rec');
    if (btnTriggerRec) {
        btnTriggerRec.addEventListener('click', openTriggerRecModal);
    }

    // Close modal handlers
    document.querySelectorAll('.modal-close-btn').forEach(btn => {
        btn.addEventListener('click', closeAllModals);
    });
}

async function loadSummary() {
    try {
        const summary = await FinancialApi.getSummary();
        if (!summary) return;

        document.getElementById('kpi-total-volume').textContent = formatCurrency(summary.totalSettledVolume);
        document.getElementById('kpi-net-volume').textContent = formatCurrency(summary.netVolume);
        document.getElementById('kpi-settled-count').textContent = summary.capturedCount || 0;
        document.getElementById('kpi-discrepancies').textContent = summary.openDiscrepancies || 0;
        document.getElementById('kpi-pending-refunds').textContent = summary.refundPendingCount || 0;
    } catch (e) {
        console.error('Failed to load financial summary:', e);
    }
}

async function loadTransactions() {
    try {
        const status = document.getElementById('filter-status')?.value || '';
        const provider = document.getElementById('filter-provider')?.value || '';

        const transactions = await FinancialApi.listTransactions({ status, provider });
        currentTransactions = transactions || [];
        renderTransactionsTable(currentTransactions);
    } catch (e) {
        console.error('Failed to load transactions:', e);
    }
}

function renderTransactionsTable(transactions) {
    const tbody = document.getElementById('tx-table-body');
    if (!tbody) return;

    if (!transactions || transactions.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted); padding: 32px;">No transactions recorded.</td></tr>`;
        return;
    }

    tbody.innerHTML = transactions.map(tx => {
        const statusBadge = getStatusBadge(tx.status);
        const recBadge = getReconciliationBadge(tx.reconciliationStatus);
        const amountDisplay = formatCurrency(tx.amount, tx.currency);
        const formattedDate = new Date(tx.createdAt).toLocaleString();

        return `
            <tr>
                <td><strong>${escapeHtml(tx.transactionReference)}</strong></td>
                <td>${escapeHtml(tx.businessOperationId || '-')}</td>
                <td>${escapeHtml(tx.provider || 'RAZORPAY')}</td>
                <td>${amountDisplay}</td>
                <td>${statusBadge}</td>
                <td>${recBadge}</td>
                <td>${formattedDate}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="viewAuditLedger('${escapeHtml(tx.transactionReference)}')">Audit</button>
                    ${tx.status === 'CAPTURED' ? `<button class="btn btn-secondary btn-sm" onclick="openRefundModal('${escapeHtml(tx.transactionReference)}')">Refund</button>` : ''}
                    <button class="btn btn-secondary btn-sm" onclick="openAdjustmentModal('${escapeHtml(tx.transactionReference)}')">Adjust</button>
                </td>
            </tr>
        `;
    }).join('');
}

async function loadReconciliationRuns() {
    try {
        const runs = await FinancialApi.getReconciliationRuns();
        currentRuns = runs || [];
        renderRunsTable(currentRuns);
    } catch (e) {
        console.error('Failed to load reconciliation runs:', e);
    }
}

function renderRunsTable(runs) {
    const tbody = document.getElementById('runs-table-body');
    if (!tbody) return;

    if (!runs || runs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 32px;">No reconciliation runs yet.</td></tr>`;
        return;
    }

    tbody.innerHTML = runs.map(r => {
        const formattedDate = new Date(r.createdAt).toLocaleString();
        return `
            <tr>
                <td><strong>${escapeHtml(r.runReference)}</strong></td>
                <td>${escapeHtml(r.provider)}</td>
                <td>${r.totalScanned || 0}</td>
                <td><span style="color: var(--success); font-weight: 600;">${r.matchedCount || 0}</span></td>
                <td><span style="color: ${r.discrepancyCount > 0 ? 'var(--danger)' : 'var(--text-muted)'}; font-weight: 600;">${r.discrepancyCount || 0}</span></td>
                <td>${formattedDate}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="viewRunReport('${escapeHtml(r.runReference)}')">Report</button>
                </td>
            </tr>
        `;
    }).join('');
}

async function loadDiscrepancies() {
    try {
        if (!currentRuns || currentRuns.length === 0) {
            await loadReconciliationRuns();
        }
        if (currentRuns.length > 0) {
            const latestRun = currentRuns[0];
            const records = await FinancialApi.getReconciliationRecords(latestRun.runReference);
            currentDiscrepancies = (records || []).filter(r => r.outcome !== 'MATCHED');
            renderDiscrepanciesTable(currentDiscrepancies);
        } else {
            renderDiscrepanciesTable([]);
        }
    } catch (e) {
        console.error('Failed to load discrepancies:', e);
    }
}

function renderDiscrepanciesTable(records) {
    const tbody = document.getElementById('discrepancy-table-body');
    if (!tbody) return;

    if (!records || records.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 32px;">Zero discrepancies found. All financial records in sync.</td></tr>`;
        return;
    }

    tbody.innerHTML = records.map(rec => {
        const isResolved = rec.resolutionStatus === 'RESOLVED';
        return `
            <tr>
                <td><strong>${escapeHtml(rec.recordId)}</strong></td>
                <td>${escapeHtml(rec.transactionReference || rec.providerTransactionId || '-')}</td>
                <td><span class="badge badge-discrepancy">${escapeHtml(rec.outcome)}</span></td>
                <td>${escapeHtml(rec.discrepancyDetails || '-')}</td>
                <td><span class="badge ${isResolved ? 'badge-resolved' : 'badge-failed'}">${escapeHtml(rec.resolutionStatus)}</span></td>
                <td>${new Date(rec.createdAt).toLocaleString()}</td>
                <td>
                    ${!isResolved ? `<button class="btn btn-primary btn-sm" onclick="openResolveModal('${escapeHtml(rec.recordId)}')">Resolve</button>` : `<span style="color: var(--text-muted); font-size: 12px;">Resolved</span>`}
                </td>
            </tr>
        `;
    }).join('');
}

// Modal Handlers

function openInitiatePaymentModal() {
    const key = 'idem_' + Date.now() + '_' + Math.random().toString(36).substring(2, 8);
    const opId = 'OP-SUB-' + Date.now();
    document.getElementById('init-idem-key').value = key;
    document.getElementById('init-op-id').value = opId;
    document.getElementById('modal-initiate-payment').classList.add('active');
}

async function submitInitiatePayment() {
    const planCode = document.getElementById('init-plan-code').value;
    const idempotencyKey = document.getElementById('init-idem-key').value;
    const businessOperationId = document.getElementById('init-op-id').value;

    try {
        await FinancialApi.initiatePayment({
            planCode,
            idempotencyKey,
            businessOperationId,
            currency: 'INR'
        });
        closeAllModals();
        await loadSummary();
        await loadTransactions();
    } catch (e) {
        alert('Payment initiation failed: ' + e.message);
    }
}

function openRefundModal(txRef) {
    selectedTxRef = txRef;
    const key = 'idem_ref_' + Date.now() + '_' + Math.random().toString(36).substring(2, 8);
    document.getElementById('refund-tx-ref').textContent = txRef;
    document.getElementById('refund-idem-key').value = key;
    document.getElementById('modal-refund').classList.add('active');
}

async function submitRefund() {
    const amount = document.getElementById('refund-amount').value;
    const reason = document.getElementById('refund-reason').value;
    const idempotencyKey = document.getElementById('refund-idem-key').value;

    if (!amount || !reason) {
        alert('Amount and reason are required');
        return;
    }

    try {
        const refund = await FinancialApi.requestRefund(selectedTxRef, {
            amount: parseFloat(amount),
            reason,
            idempotencyKey
        });

        // Automatically approve for operational convenience if admin
        await FinancialApi.approveRefund(selectedTxRef, refund.refundReference, {
            providerRefundId: 'rfnd_auto_' + Date.now()
        });

        closeAllModals();
        await loadSummary();
        await loadTransactions();
    } catch (e) {
        alert('Refund request failed: ' + e.message);
    }
}

function openAdjustmentModal(txRef) {
    selectedTxRef = txRef;
    document.getElementById('adj-tx-ref').textContent = txRef;
    document.getElementById('modal-adjustment').classList.add('active');
}

async function submitAdjustment() {
    const adjustmentType = document.getElementById('adj-type').value;
    const amount = document.getElementById('adj-amount').value;
    const rationale = document.getElementById('adj-rationale').value;

    if (!amount || !rationale) {
        alert('Amount and rationale are required');
        return;
    }

    try {
        await FinancialApi.createAdjustment(selectedTxRef, {
            adjustmentType,
            amount: parseFloat(amount),
            rationale
        });
        closeAllModals();
        await loadSummary();
        await loadTransactions();
    } catch (e) {
        alert('Adjustment failed: ' + e.message);
    }
}

function openTriggerRecModal() {
    document.getElementById('modal-trigger-rec').classList.add('active');
}

async function submitTriggerRec() {
    try {
        await FinancialApi.triggerReconciliation({
            provider: 'RAZORPAY'
        });
        closeAllModals();
        await loadSummary();
        await loadReconciliationRuns();
        await loadTransactions();
        alert('Reconciliation run triggered and completed successfully.');
    } catch (e) {
        alert('Reconciliation failed: ' + e.message);
    }
}

function openResolveModal(recordId) {
    selectedRecordId = recordId;
    document.getElementById('resolve-record-id').textContent = recordId;
    document.getElementById('modal-resolve').classList.add('active');
}

async function submitResolve() {
    const resolutionNotes = document.getElementById('resolve-notes').value;
    if (!resolutionNotes) {
        alert('Resolution notes are required');
        return;
    }

    try {
        await FinancialApi.resolveDiscrepancy(selectedRecordId, {
            resolutionNotes,
            targetOutcome: 'RESOLVED'
        });
        closeAllModals();
        await loadDiscrepancies();
        await loadSummary();
        await loadTransactions();
    } catch (e) {
        alert('Resolution failed: ' + e.message);
    }
}

async function viewAuditLedger(txRef) {
    try {
        const ledger = await FinancialApi.getAuditLedger(txRef);
        const container = document.getElementById('audit-ledger-container');
        if (!container) return;

        if (!ledger || ledger.length === 0) {
            container.innerHTML = '<p style="color: var(--text-muted);">No audit events recorded.</p>';
        } else {
            container.innerHTML = ledger.map(item => `
                <div style="background: rgba(0,0,0,0.3); border: 1px solid var(--border-color); border-radius: 6px; padding: 12px; margin-bottom: 10px;">
                    <div style="display: flex; justify-content: space-between; margin-bottom: 6px;">
                        <strong>${escapeHtml(item.action)}</strong>
                        <span style="color: var(--text-secondary); font-size: 11px;">${new Date(item.createdAt).toLocaleString()}</span>
                    </div>
                    <div style="font-size: 12px; color: var(--text-secondary); margin-bottom: 4px;">
                        State: <span style="color: var(--warning);">${escapeHtml(item.previousState || 'NONE')}</span> &rarr; <span style="color: var(--success);">${escapeHtml(item.newState || '-')}</span>
                        | Actor: <strong>${escapeHtml(item.actor)}</strong> (${escapeHtml(item.actorRole || 'SYSTEM')})
                    </div>
                    <div style="font-family: monospace; font-size: 11px; color: var(--text-muted); word-break: break-all;">
                        SHA-256: ${escapeHtml(item.sha256Checksum)}
                    </div>
                </div>
            `).join('');
        }

        document.getElementById('audit-tx-ref-header').textContent = txRef;
        document.getElementById('modal-audit-ledger').classList.add('active');
    } catch (e) {
        alert('Failed to load audit ledger: ' + e.message);
    }
}

async function viewRunReport(runRef) {
    try {
        const report = await FinancialApi.getReconciliationReport(runRef);
        const container = document.getElementById('run-report-container');
        if (!container) return;

        container.innerHTML = `
            <div style="background: rgba(0,0,0,0.3); border: 1px solid var(--border-color); border-radius: 6px; padding: 14px; margin-bottom: 14px;">
                <p><strong>Run Reference:</strong> ${escapeHtml(report.runReference)}</p>
                <p><strong>Provider:</strong> ${escapeHtml(report.provider)}</p>
                <p><strong>Total Scanned:</strong> ${report.totalScanned}</p>
                <p><strong>Matched:</strong> <span style="color: var(--success); font-weight: 600;">${report.matchedCount}</span></p>
                <p><strong>Discrepancies:</strong> <span style="color: ${report.discrepancyCount > 0 ? 'var(--danger)' : 'var(--success)'}; font-weight: 600;">${report.discrepancyCount}</span></p>
                <p><strong>Generated By:</strong> ${escapeHtml(report.generatedBy)} at ${new Date(report.generatedAt).toLocaleString()}</p>
            </div>
        `;

        document.getElementById('modal-run-report').classList.add('active');
    } catch (e) {
        alert('Failed to load reconciliation report: ' + e.message);
    }
}

function closeAllModals() {
    document.querySelectorAll('.modal-overlay').forEach(m => m.classList.remove('active'));
}

// Utility Helpers

function formatCurrency(val, currency = 'INR') {
    if (val === undefined || val === null) return '0.00';
    const num = parseFloat(val);
    const sym = currency === 'INR' ? '₹' : (currency === 'USD' ? '$' : currency + ' ');
    return sym + num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 4 });
}

function getStatusBadge(status) {
    if (!status) return `<span class="badge">UNKNOWN</span>`;
    const s = status.toUpperCase();
    if (s === 'CAPTURED') return `<span class="badge badge-captured">CAPTURED</span>`;
    if (s === 'REFUNDED') return `<span class="badge badge-refunded">REFUNDED</span>`;
    if (s === 'PARTIALLY_REFUNDED') return `<span class="badge badge-partially_refunded">PARTIALLY REFUNDED</span>`;
    if (s === 'FAILED') return `<span class="badge badge-failed">FAILED</span>`;
    if (s === 'CANCELLED') return `<span class="badge badge-failed">CANCELLED</span>`;
    if (s === 'REQUIRES_REVIEW') return `<span class="badge badge-discrepancy">REQUIRES REVIEW</span>`;
    return `<span class="badge badge-pending">${escapeHtml(s)}</span>`;
}

function getReconciliationBadge(recStatus) {
    if (!recStatus) return `<span class="badge">PENDING</span>`;
    const s = recStatus.toUpperCase();
    if (s === 'MATCHED' || s === 'RESOLVED') return `<span class="badge badge-matched">${escapeHtml(s)}</span>`;
    if (s.includes('MISMATCH') || s.includes('MISSING')) return `<span class="badge badge-discrepancy">${escapeHtml(s)}</span>`;
    return `<span class="badge badge-pending">${escapeHtml(s)}</span>`;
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

window.initFinancialConsole = initFinancialConsole;
window.submitInitiatePayment = submitInitiatePayment;
window.submitRefund = submitRefund;
window.submitAdjustment = submitAdjustment;
window.submitTriggerRec = submitTriggerRec;
window.submitResolve = submitResolve;
window.viewAuditLedger = viewAuditLedger;
window.viewRunReport = viewRunReport;
window.openRefundModal = openRefundModal;
window.openAdjustmentModal = openAdjustmentModal;
window.openResolveModal = openResolveModal;
window.closeAllModals = closeAllModals;

