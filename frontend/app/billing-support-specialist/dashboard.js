// Billing Support Specialist Controller
import { initSupportNav } from '../common/support-nav.js';
import { renderMetricCard, WidgetState } from '../common/support-widgets.js';
import {
    getBillingTickets,
    getTicketDetails,
    getTicketHistory,
    postInternalBillingNote,
    transitionTicketStatus,
    createRefundRequest,
    searchRefundRequests,
    getRefundRequestById,
    assessRefundEligibility,
    cancelRefundRequest,
    getRefundStats,
    getRefundAuditEvents,
    submitRefundApproval,
    getApprovalsForRequest,
    executeRefund,
    createPaymentDispute,
    searchPaymentDisputes,
    getPaymentDisputeById,
    resolvePaymentDispute,
    inspectSubscription,
    listSubscriptions,
    previewPlanChange,
    createPlanChangeRequest,
    searchPlanChangeRequests,
    getPlanChangeRequestById,
    approvePlanChange,
    rejectPlanChange,
    cancelPlanChange,
    applyPlanChange,
    getPlanChangeAuditEvents,
    triggerReconciliation,
    searchReconciliations,
    getReconciliationById,
    getReconciliationStats,
    searchDiscrepancies,
    getDiscrepancyById,
    remediateDiscrepancy,
    getSubscriptionAuditEvents,
    submitCaseResolution,
    verifyCaseResolution,
    requestCaseReverification,
    reopenCaseAfterVerification,
    getCaseVerification,
    getVerificationById,
    searchVerifications,
    getOperationalCaseSummary,
    getResolutionPerformance,
    getFinancialCaseOutcomes,
    getFinancialAmountSummaries,
    exportBillingReportCsv,
    searchBillingAudits,
    getCaseBillingAudits
} from './dashboard.api.js';

let allBillingTickets = [];
let allRefundRequests = [];
let allPaymentDisputes = [];
let allSubscriptions = [];
let allPlanChangeRequests = [];
let allDiscrepancies = [];
let allReconciliations = [];
let allVerifications = [];
let allConsolidatedAudits = [];
let currentTargetRef = null;
let currentRefundRequestId = null;
let currentDisputeId = null;
let currentSubscriptionId = null;
let currentPlanChangeRequestId = null;
let currentDiscrepancyId = null;
let currentVerificationId = null;

document.addEventListener('DOMContentLoaded', async () => {
    const authorized = initSupportNav([
        'BILLING_SUPPORT_SPECIALIST', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD',
        'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN',
        'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR'
    ], 'specialist');
    if (!authorized) return;

    setupSubtabs();
    setupActions();
    setupModals();
    setupRefundActions();
    setupRefundModals();
    setupSubscriptionActions();
    setupSubscriptionModals();
    setupAuditVerificationActions();
    setupAuditVerificationModals();
    await loadBillingQueue();
});

function setupSubtabs() {
    const btnCases = document.getElementById('billing-subtab-btn-cases');
    const btnRefunds = document.getElementById('billing-subtab-btn-refunds');
    const btnSubs = document.getElementById('billing-subtab-btn-subscriptions');
    const btnAudit = document.getElementById('billing-subtab-btn-audit-verification');
    const viewCases = document.getElementById('billing-subview-cases');
    const viewRefunds = document.getElementById('billing-subview-refunds');
    const viewSubs = document.getElementById('billing-subview-subscriptions');
    const viewAudit = document.getElementById('billing-subview-audit-verification');

    if (btnCases && btnRefunds && btnSubs && viewCases && viewRefunds && viewSubs) {
        btnCases.addEventListener('click', () => {
            btnCases.className = 'ticket-btn ticket-btn-primary';
            btnRefunds.className = 'ticket-btn ticket-btn-secondary';
            btnSubs.className = 'ticket-btn ticket-btn-secondary';
            if (btnAudit) btnAudit.className = 'ticket-btn ticket-btn-secondary';
            viewCases.style.display = 'block';
            viewRefunds.style.display = 'none';
            viewSubs.style.display = 'none';
            if (viewAudit) viewAudit.style.display = 'none';
        });

        btnRefunds.addEventListener('click', async () => {
            btnRefunds.className = 'ticket-btn ticket-btn-primary';
            btnCases.className = 'ticket-btn ticket-btn-secondary';
            btnSubs.className = 'ticket-btn ticket-btn-secondary';
            if (btnAudit) btnAudit.className = 'ticket-btn ticket-btn-secondary';
            viewCases.style.display = 'none';
            viewRefunds.style.display = 'block';
            viewSubs.style.display = 'none';
            if (viewAudit) viewAudit.style.display = 'none';
            await loadRefundsWorkspace();
        });

        btnSubs.addEventListener('click', async () => {
            btnSubs.className = 'ticket-btn ticket-btn-primary';
            btnCases.className = 'ticket-btn ticket-btn-secondary';
            btnRefunds.className = 'ticket-btn ticket-btn-secondary';
            if (btnAudit) btnAudit.className = 'ticket-btn ticket-btn-secondary';
            viewCases.style.display = 'none';
            viewRefunds.style.display = 'none';
            viewSubs.style.display = 'block';
            if (viewAudit) viewAudit.style.display = 'none';
            await loadSubscriptionsWorkspace();
        });

        if (btnAudit && viewAudit) {
            btnAudit.addEventListener('click', async () => {
                btnAudit.className = 'ticket-btn ticket-btn-primary';
                btnCases.className = 'ticket-btn ticket-btn-secondary';
                btnRefunds.className = 'ticket-btn ticket-btn-secondary';
                btnSubs.className = 'ticket-btn ticket-btn-secondary';
                viewCases.style.display = 'none';
                viewRefunds.style.display = 'none';
                viewSubs.style.display = 'none';
                viewAudit.style.display = 'block';
                await loadAuditVerificationWorkspace();
            });
        }
    }
}

function setupActions() {
    const btnRefresh = document.getElementById('btn-refresh-billing');
    if (btnRefresh) btnRefresh.addEventListener('click', loadBillingQueue);

    const filterStatus = document.getElementById('select-billing-status-filter');
    if (filterStatus) filterStatus.addEventListener('change', renderTable);

    const searchInput = document.getElementById('input-billing-search');
    if (searchInput) searchInput.addEventListener('input', renderTable);

    const btnCloseInspect = document.getElementById('btn-close-billing-inspect');
    if (btnCloseInspect) btnCloseInspect.addEventListener('click', closeInspectDrawer);
}

function setupModals() {
    // Note Modal
    const modalNote = document.getElementById('modal-billing-note');
    const btnCloseNote = document.getElementById('btn-close-billing-note-modal');
    const btnCancelNote = document.getElementById('btn-cancel-billing-note');
    const formNote = document.getElementById('form-billing-note');

    const hideNote = () => { if (modalNote) modalNote.style.display = 'none'; currentTargetRef = null; };
    if (btnCloseNote) btnCloseNote.addEventListener('click', hideNote);
    if (btnCancelNote) btnCancelNote.addEventListener('click', hideNote);

    if (formNote) {
        formNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentTargetRef) return;
            const text = document.getElementById('input-billing-note-text')?.value?.trim();
            if (!text) {
                alert('Please enter billing investigation findings.');
                return;
            }

            try {
                await postInternalBillingNote(currentTargetRef, text);
                hideNote();
                formNote.reset();
                await loadBillingQueue();
            } catch (err) {
                alert(`Failed to save billing note: ${err.message}`);
            }
        });
    }

    // Transition Modal
    const modalTransition = document.getElementById('modal-billing-transition');
    const btnCloseTransition = document.getElementById('btn-close-billing-transition-modal');
    const btnCancelTransition = document.getElementById('btn-cancel-billing-transition');
    const formTransition = document.getElementById('form-billing-transition');

    const hideTransition = () => { if (modalTransition) modalTransition.style.display = 'none'; currentTargetRef = null; };
    if (btnCloseTransition) btnCloseTransition.addEventListener('click', hideTransition);
    if (btnCancelTransition) btnCancelTransition.addEventListener('click', hideTransition);

    if (formTransition) {
        formTransition.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentTargetRef) return;
            const targetStatus = document.getElementById('select-billing-target-status')?.value;
            const reason = document.getElementById('input-billing-transition-reason')?.value?.trim();

            if (!reason) {
                alert('Please enter transition rationale.');
                return;
            }

            try {
                await transitionTicketStatus(currentTargetRef, targetStatus, reason);
                hideTransition();
                formTransition.reset();
                await loadBillingQueue();
            } catch (err) {
                alert(`Failed to transition status: ${err.message}`);
            }
        });
    }
}

export async function loadBillingQueue() {
    const tbody = document.getElementById('table-billing-tickets-body');
    if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading billing queue...</td></tr>';

    try {
        const tickets = await getBillingTickets();
        allBillingTickets = tickets;

        const total = tickets.length;
        const urgent = tickets.filter(t => t.priority === 'CRITICAL' || t.priority === 'HIGH').length;
        const awaiting = tickets.filter(t => t.status === 'AWAITING_CUSTOMER').length;
        const resolved = tickets.filter(t => t.status === 'RESOLVED' || t.status === 'CLOSED').length;

        const elTotal = document.getElementById('metric-billing-total')?.parentElement;
        const elUrgent = document.getElementById('metric-billing-urgent')?.parentElement;
        const elAwaiting = document.getElementById('metric-billing-awaiting')?.parentElement;
        const elResolved = document.getElementById('metric-billing-resolved')?.parentElement;

        renderMetricCard(elTotal, { title: 'Active Billing Cases', value: total, subtitle: 'Invoices, subscriptions & disputes', color: '#10b981', state: WidgetState.SUCCESS });
        renderMetricCard(elUrgent, { title: 'Urgent Disputes', value: urgent, subtitle: 'Critical SLA billing breaches', color: '#ef4444', state: WidgetState.SUCCESS });
        renderMetricCard(elAwaiting, { title: 'Awaiting Customer', value: awaiting, subtitle: 'Payment verification requested', color: '#f59e0b', state: WidgetState.SUCCESS });
        renderMetricCard(elResolved, { title: 'Resolved Billing', value: resolved, subtitle: 'Settled refunds & inquiries', color: '#38bdf8', state: WidgetState.SUCCESS });

        renderTable();
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Error loading billing cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export function renderTable() {
    const tbody = document.getElementById('table-billing-tickets-body');
    if (!tbody) return;

    const filterStatus = document.getElementById('select-billing-status-filter')?.value || 'ALL';
    const searchVal = (document.getElementById('input-billing-search')?.value || '').trim().toLowerCase();

    const filtered = allBillingTickets.filter(t => {
        if (filterStatus !== 'ALL' && t.status !== filterStatus) return false;
        if (searchVal) {
            const matchRef = (t.referenceNumber || t.reference || t.id || '').toLowerCase().includes(searchVal);
            const matchSub = (t.subject || '').toLowerCase().includes(searchVal);
            if (!matchRef && !matchSub) return false;
        }
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No billing tickets matching selection.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.referenceNumber || t.reference || t.id;
        const priority = t.priority || 'MEDIUM';
        const status = t.status || 'OPEN';
        const category = t.category || 'BILLING';
        const assignee = t.assignedAgentName || (t.assignedAgentUserId ? `Agent #${t.assignedAgentUserId}` : '<span style="color: #94a3b8;">Unassigned</span>');

        const pColor = priority === 'CRITICAL' ? '#ef4444' : (priority === 'HIGH' ? '#f59e0b' : '#10b981');
        const sColor = status === 'RESOLVED' || status === 'CLOSED' ? '#10b981' : (status === 'IN_PROGRESS' ? '#38bdf8' : '#94a3b8');

        return `
            <tr>
                <td style="font-family:monospace;font-weight:700;color:#38bdf8;">${escapeHtml(ref)}</td>
                <td style="font-weight:600;color:#f8fafc;max-width:240px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(t.subject || 'Billing Case')}</td>
                <td><span style="color: ${sColor}; font-weight: 600; font-size: 11px;">● ${escapeHtml(status)}</span></td>
                <td><span style="color: ${pColor}; font-weight: 700; font-size: 11px;">${escapeHtml(priority)}</span></td>
                <td><span class="ticket-badge" style="background:#334155;font-size:11px;">${escapeHtml(category)}</span></td>
                <td style="color:#94a3b8;font-size:12px;">${assignee}</td>
                <td>
                    <div style="display:flex;gap:4px;flex-wrap:wrap;">
                        <button type="button" class="btn-billing-inspect ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;">
                            Inspect
                        </button>
                        <button type="button" class="btn-billing-note ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;color:#10b981;border-color:rgba(16,185,129,0.4);">
                            Add Note
                        </button>
                        <button type="button" class="btn-billing-transition ticket-btn-secondary" data-ref="${ref}" style="padding:2px 6px;font-size:11px;color:#38bdf8;border-color:rgba(56,189,248,0.4);">
                            Transition
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-billing-inspect').forEach(btn => {
        btn.addEventListener('click', () => openInspectDrawer(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-billing-note').forEach(btn => {
        btn.addEventListener('click', () => openNoteModal(btn.dataset.ref));
    });

    tbody.querySelectorAll('.btn-billing-transition').forEach(btn => {
        btn.addEventListener('click', () => openTransitionModal(btn.dataset.ref));
    });
}

function openNoteModal(ref) {
    currentTargetRef = ref;
    document.getElementById('billing-note-modal-ref').textContent = ref;
    const modal = document.getElementById('modal-billing-note');
    if (modal) modal.style.display = 'flex';
}

function openTransitionModal(ref) {
    currentTargetRef = ref;
    document.getElementById('billing-transition-modal-ref').textContent = ref;
    const modal = document.getElementById('modal-billing-transition');
    if (modal) modal.style.display = 'flex';
}

async function openInspectDrawer(ref) {
    currentTargetRef = ref;
    const drawer = document.getElementById('drawer-billing-inspect');
    if (!drawer) return;

    document.getElementById('inspect-billing-ref').textContent = ref;
    document.getElementById('inspect-billing-subject').textContent = 'Loading details...';
    document.getElementById('inspect-billing-meta').textContent = '';
    document.getElementById('container-billing-notes').innerHTML = 'Loading notes...';
    document.getElementById('container-billing-history').innerHTML = 'Loading history...';

    drawer.style.display = 'flex';

    try {
        const ticket = await getTicketDetails(ref);
        document.getElementById('inspect-billing-subject').textContent = ticket.subject || 'Billing Case';
        document.getElementById('inspect-billing-meta').textContent = `Category: ${ticket.category || 'BILLING'} | Priority: ${ticket.priority} | Status: ${ticket.status}`;

        // Populate Notes
        const notesContainer = document.getElementById('container-billing-notes');
        const notes = ticket.internalNotes || ticket.notes || [];
        if (!notes.length) {
            notesContainer.innerHTML = '<span style="color:#64748b;">No internal billing notes recorded.</span>';
        } else {
            notesContainer.innerHTML = notes.map(n => `
                <div class="note-bubble internal">
                    <div style="display:flex;justify-content:space-between;margin-bottom:2px;">
                        <strong style="color:#10b981;">${escapeHtml(n.authorName || 'Billing Specialist')}</strong>
                        <span style="color:#64748b;font-size:10px;">${escapeHtml(n.createdAt || '')}</span>
                    </div>
                    <div>${escapeHtml(n.content || '')}</div>
                </div>
            `).join('');
        }

        // History
        const histContainer = document.getElementById('container-billing-history');
        const history = await getTicketHistory(ref).catch(() => []);
        const events = Array.isArray(history) ? history : (history.events || history.entries || []);
        if (!events.length) {
            histContainer.innerHTML = '<span style="color:#64748b;">No prior activity events recorded.</span>';
        } else {
            histContainer.innerHTML = events.map(e => `
                <div class="timeline-entry">
                    <span style="color:#94a3b8;font-size:10px;">${escapeHtml(e.timestamp || e.createdAt || '')}</span>
                    <div><strong>${escapeHtml(e.eventType || e.action || 'Activity')}</strong>: ${escapeHtml(e.details || e.reason || '')}</div>
                </div>
            `).join('');
        }

    } catch (err) {
        document.getElementById('inspect-billing-subject').textContent = 'Error loading details';
        document.getElementById('inspect-billing-meta').textContent = err.message;
    }
}

function closeInspectDrawer() {
    const drawer = document.getElementById('drawer-billing-inspect');
    if (drawer) drawer.style.display = 'none';
    currentTargetRef = null;
}

function setupRefundActions() {
    const btnRefreshRefunds = document.getElementById('btn-refresh-refunds');
    if (btnRefreshRefunds) btnRefreshRefunds.addEventListener('click', loadRefundRequests);

    const btnRefreshDisputes = document.getElementById('btn-refresh-disputes');
    if (btnRefreshDisputes) btnRefreshDisputes.addEventListener('click', loadPaymentDisputes);

    const filterStatus = document.getElementById('select-refund-status-filter');
    if (filterStatus) filterStatus.addEventListener('change', renderRefundRequestsTable);

    const filterCat = document.getElementById('select-refund-category-filter');
    if (filterCat) filterCat.addEventListener('change', renderRefundRequestsTable);

    const searchInput = document.getElementById('input-refund-search');
    if (searchInput) searchInput.addEventListener('input', renderRefundRequestsTable);

    const btnCloseRefundDrawer = document.getElementById('btn-close-refund-drawer');
    if (btnCloseRefundDrawer) {
        btnCloseRefundDrawer.addEventListener('click', () => {
            const drawer = document.getElementById('drawer-refund-detail');
            if (drawer) drawer.style.display = 'none';
        });
    }
}

function setupRefundModals() {
    // 1. Create Refund Request Modal
    const modalCreate = document.getElementById('modal-create-refund-request');
    const btnOpenCreate = document.getElementById('btn-open-create-refund');
    const btnCloseCreate = document.getElementById('btn-close-create-refund-modal');
    const btnCancelCreate = document.getElementById('btn-cancel-create-refund');
    const formCreate = document.getElementById('form-create-refund-request');
    const btnCheckElig = document.getElementById('btn-check-refund-eligibility');

    const hideCreate = () => { if (modalCreate) modalCreate.style.display = 'none'; };
    if (btnOpenCreate) btnOpenCreate.addEventListener('click', () => {
        if (modalCreate) modalCreate.style.display = 'flex';
    });
    if (btnCloseCreate) btnCloseCreate.addEventListener('click', hideCreate);
    if (btnCancelCreate) btnCancelCreate.addEventListener('click', hideCreate);

    if (btnCheckElig) {
        btnCheckElig.addEventListener('click', async () => {
            const txId = document.getElementById('input-new-refund-tx-id')?.value;
            const preview = document.getElementById('refund-eligibility-preview');
            if (!txId) {
                alert('Please enter a Transaction ID first.');
                return;
            }
            try {
                const res = await assessRefundEligibility(txId);
                if (preview) {
                    preview.style.display = 'block';
                    preview.innerHTML = `
                        <div style="color: ${res.eligible ? '#10b981' : '#ef4444'}; font-weight: bold;">
                            Outcome: ${res.outcome} (${res.eligible ? 'Eligible' : 'Not Eligible'})
                        </div>
                        <div>Remaining Refundable: ${res.remainingRefundableAmount} ${res.currency}</div>
                        <div>Suggested Policy: ${res.suggestedPolicyCode} (${res.requiredApprovalLevels} level(s))</div>
                    `;
                }
            } catch (err) {
                alert(`Eligibility check failed: ${err.message}`);
            }
        });
    }

    if (formCreate) {
        formCreate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const txId = Number(document.getElementById('input-new-refund-tx-id')?.value);
            const caseIdVal = document.getElementById('input-new-refund-case-id')?.value;
            const caseId = caseIdVal ? Number(caseIdVal) : null;
            const category = document.getElementById('select-new-refund-category')?.value;
            const amount = Number(document.getElementById('input-new-refund-amount')?.value);
            const customerReason = document.getElementById('input-new-refund-reason')?.value;
            const internalNotes = document.getElementById('input-new-refund-notes')?.value;

            try {
                await createRefundRequest({
                    transactionId: txId,
                    billingCaseId: caseId,
                    category,
                    requestedAmount: amount,
                    customerReason,
                    internalNotes
                });
                hideCreate();
                formCreate.reset();
                const preview = document.getElementById('refund-eligibility-preview');
                if (preview) preview.style.display = 'none';
                await loadRefundsWorkspace();
            } catch (err) {
                alert(`Failed to create refund request: ${err.message}`);
            }
        });
    }

    // 2. Approve Modal
    const modalApprove = document.getElementById('modal-approve-refund');
    const btnCloseApprove = document.getElementById('btn-close-approve-refund-modal');
    const btnCancelApprove = document.getElementById('btn-cancel-approve-refund');
    const formApprove = document.getElementById('form-approve-refund');

    const hideApprove = () => { if (modalApprove) modalApprove.style.display = 'none'; currentRefundRequestId = null; };
    if (btnCloseApprove) btnCloseApprove.addEventListener('click', hideApprove);
    if (btnCancelApprove) btnCancelApprove.addEventListener('click', hideApprove);

    if (formApprove) {
        formApprove.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentRefundRequestId) return;
            const decision = document.getElementById('select-approval-decision')?.value;
            const decisionReason = document.getElementById('input-approval-reason')?.value;

            try {
                await submitRefundApproval(currentRefundRequestId, { decision, decisionReason });
                hideApprove();
                formApprove.reset();
                await loadRefundsWorkspace();
            } catch (err) {
                alert(`Approval failed: ${err.message}`);
            }
        });
    }

    // 3. Execute Modal
    const modalExec = document.getElementById('modal-execute-refund');
    const btnCloseExec = document.getElementById('btn-close-execute-refund-modal');
    const btnCancelExec = document.getElementById('btn-cancel-execute-refund');
    const formExec = document.getElementById('form-execute-refund');

    const hideExec = () => { if (modalExec) modalExec.style.display = 'none'; currentRefundRequestId = null; };
    if (btnCloseExec) btnCloseExec.addEventListener('click', hideExec);
    if (btnCancelExec) btnCancelExec.addEventListener('click', hideExec);

    if (formExec) {
        formExec.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentRefundRequestId) return;
            const executionNotes = document.getElementById('input-execute-notes')?.value;

            try {
                await executeRefund(currentRefundRequestId, { executionNotes });
                hideExec();
                formExec.reset();
                await loadRefundsWorkspace();
            } catch (err) {
                alert(`Execution failed: ${err.message}`);
            }
        });
    }

    // 4. Cancel Modal
    const modalCancel = document.getElementById('modal-cancel-refund');
    const btnCloseCancel = document.getElementById('btn-close-cancel-refund-modal');
    const btnCancelCancel = document.getElementById('btn-cancel-cancel-refund');
    const formCancel = document.getElementById('form-cancel-refund');

    const hideCancel = () => { if (modalCancel) modalCancel.style.display = 'none'; currentRefundRequestId = null; };
    if (btnCloseCancel) btnCloseCancel.addEventListener('click', hideCancel);
    if (btnCancelCancel) btnCancelCancel.addEventListener('click', hideCancel);

    if (formCancel) {
        formCancel.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentRefundRequestId) return;
            const reason = document.getElementById('input-cancel-reason')?.value;

            try {
                await cancelRefundRequest(currentRefundRequestId, reason);
                hideCancel();
                formCancel.reset();
                await loadRefundsWorkspace();
            } catch (err) {
                alert(`Cancellation failed: ${err.message}`);
            }
        });
    }

    // 5. Create Dispute Modal
    const modalDispute = document.getElementById('modal-create-dispute');
    const btnOpenDispute = document.getElementById('btn-open-create-dispute');
    const btnCloseDispute = document.getElementById('btn-close-create-dispute-modal');
    const btnCancelDispute = document.getElementById('btn-cancel-create-dispute');
    const formDispute = document.getElementById('form-create-dispute');

    const hideDispute = () => { if (modalDispute) modalDispute.style.display = 'none'; };
    if (btnOpenDispute) btnOpenDispute.addEventListener('click', () => {
        if (modalDispute) modalDispute.style.display = 'flex';
    });
    if (btnCloseDispute) btnCloseDispute.addEventListener('click', hideDispute);
    if (btnCancelDispute) btnCancelDispute.addEventListener('click', hideDispute);

    if (formDispute) {
        formDispute.addEventListener('submit', async (e) => {
            e.preventDefault();
            const txId = Number(document.getElementById('input-new-dispute-tx-id')?.value);
            const caseIdVal = document.getElementById('input-new-dispute-case-id')?.value;
            const caseId = caseIdVal ? Number(caseIdVal) : null;
            const category = document.getElementById('select-new-dispute-category')?.value;
            const priority = document.getElementById('select-new-dispute-priority')?.value;
            const amount = Number(document.getElementById('input-new-dispute-amount')?.value);
            const statement = document.getElementById('input-new-dispute-statement')?.value;

            try {
                await createPaymentDispute({
                    transactionId: txId,
                    billingCaseId: caseId,
                    category,
                    priority,
                    disputedAmount: amount,
                    customerStatement: statement
                });
                hideDispute();
                formDispute.reset();
                await loadRefundsWorkspace();
            } catch (err) {
                alert(`Failed to create dispute: ${err.message}`);
            }
        });
    }
}

async function loadRefundsWorkspace() {
    await Promise.all([
        loadRefundStats(),
        loadRefundRequests(),
        loadPaymentDisputes()
    ]);
}

async function loadRefundStats() {
    try {
        const stats = await getRefundStats();
        const setText = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val != null ? val : 0;
        };
        setText('metric-refund-total', stats.totalRefundRequests);
        setText('metric-refund-awaiting', stats.awaitingApprovalRefunds);
        setText('metric-refund-approved', stats.approvedRefunds);
        setText('metric-refund-succeeded', stats.succeededRefunds);
        setText('metric-refund-rejected', stats.rejectedRefunds);
        setText('metric-dispute-open', stats.openDisputes);
        setText('metric-dispute-investigating', stats.underInvestigationDisputes);
        setText('metric-dispute-resolved', stats.resolvedDisputes);
    } catch (err) {
        console.error('Failed to load refund stats:', err);
    }
}

async function loadRefundRequests() {
    const tbody = document.getElementById('table-refund-requests-body');
    if (!tbody) return;
    try {
        const res = await searchRefundRequests({ page: 0, size: 50 });
        allRefundRequests = Array.isArray(res) ? res : (res.content || []);
        renderRefundRequestsTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderRefundRequestsTable() {
    const tbody = document.getElementById('table-refund-requests-body');
    if (!tbody) return;

    const statusFilter = document.getElementById('select-refund-status-filter')?.value || 'ALL';
    const categoryFilter = document.getElementById('select-refund-category-filter')?.value || 'ALL';
    const query = (document.getElementById('input-refund-search')?.value || '').toLowerCase().trim();

    const filtered = allRefundRequests.filter(r => {
        if (statusFilter !== 'ALL' && r.status !== statusFilter) return false;
        if (categoryFilter !== 'ALL' && r.category !== categoryFilter) return false;
        if (query) {
            const matchRef = (r.refundRequestReference || '').toLowerCase().includes(query);
            const matchCust = (r.customerName || '').toLowerCase().includes(query);
            return matchRef || matchCust;
        }
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:16px;color:#94a3b8;">No refund requests found.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(r => `
        <tr>
            <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(r.refundRequestReference)}</strong></td>
            <td>TXN-${r.transactionId}</td>
            <td>${escapeHtml(r.customerName || 'N/A')}</td>
            <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(r.category)}</span></td>
            <td><strong>$${Number(r.requestedAmount || 0).toFixed(2)}</strong></td>
            <td><span class="ticket-status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml(r.status)}</span></td>
            <td><span style="font-size:11px; color:#f59e0b;">${escapeHtml(r.approvalPolicyCode || 'TIER-1')}</span></td>
            <td>${r.currentApprovalLevel} / ${r.requiredApprovalLevels}</td>
            <td>
                <div style="display:flex;gap:4px;">
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-refund" data-id="${r.id}" style="padding:2px 8px;font-size:11px;">Inspect</button>
                    ${r.status === 'AWAITING_APPROVAL' ? `<button type="button" class="ticket-btn ticket-btn-primary btn-approve-refund" data-id="${r.id}" data-ref="${escapeHtml(r.refundRequestReference)}" style="padding:2px 8px;font-size:11px;background:#d97706;">Approve/Reject</button>` : ''}
                    ${r.status === 'APPROVED' ? `<button type="button" class="ticket-btn ticket-btn-primary btn-exec-refund" data-id="${r.id}" data-ref="${escapeHtml(r.refundRequestReference)}" data-amt="$${Number(r.approvedAmount || r.requestedAmount).toFixed(2)}" style="padding:2px 8px;font-size:11px;background:#059669;">Execute</button>` : ''}
                    ${(r.status === 'SUBMITTED' || r.status === 'AWAITING_APPROVAL') ? `<button type="button" class="ticket-btn ticket-btn-secondary btn-cancel-refund" data-id="${r.id}" data-ref="${escapeHtml(r.refundRequestReference)}" style="padding:2px 8px;font-size:11px;color:#ef4444;">Cancel</button>` : ''}
                </div>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('.btn-inspect-refund').forEach(b => {
        b.addEventListener('click', () => openRefundDetailDrawer(Number(b.dataset.id)));
    });
    tbody.querySelectorAll('.btn-approve-refund').forEach(b => {
        b.addEventListener('click', () => {
            currentRefundRequestId = Number(b.dataset.id);
            const refEl = document.getElementById('approve-modal-ref');
            if (refEl) refEl.textContent = b.dataset.ref;
            const modal = document.getElementById('modal-approve-refund');
            if (modal) modal.style.display = 'flex';
        });
    });
    tbody.querySelectorAll('.btn-exec-refund').forEach(b => {
        b.addEventListener('click', () => {
            currentRefundRequestId = Number(b.dataset.id);
            const refEl = document.getElementById('execute-modal-ref');
            const amtEl = document.getElementById('execute-modal-amount');
            if (refEl) refEl.textContent = b.dataset.ref;
            if (amtEl) amtEl.textContent = b.dataset.amt;
            const modal = document.getElementById('modal-execute-refund');
            if (modal) modal.style.display = 'flex';
        });
    });
    tbody.querySelectorAll('.btn-cancel-refund').forEach(b => {
        b.addEventListener('click', () => {
            currentRefundRequestId = Number(b.dataset.id);
            const refEl = document.getElementById('cancel-modal-ref');
            if (refEl) refEl.textContent = b.dataset.ref;
            const modal = document.getElementById('modal-cancel-refund');
            if (modal) modal.style.display = 'flex';
        });
    });
}

async function openRefundDetailDrawer(id) {
    const drawer = document.getElementById('drawer-refund-detail');
    if (!drawer) return;
    drawer.style.display = 'block';

    try {
        const req = await getRefundRequestById(id);
        const refEl = document.getElementById('inspect-refund-ref');
        const titleEl = document.getElementById('inspect-refund-title');
        const metaEl = document.getElementById('inspect-refund-meta');

        if (refEl) refEl.textContent = req.refundRequestReference;
        if (titleEl) titleEl.textContent = `${req.category} — $${Number(req.requestedAmount).toFixed(2)}`;
        if (metaEl) metaEl.textContent = `Status: ${req.status} | Policy: ${req.approvalPolicyCode} | Customer: ${req.customerName || 'N/A'}`;

        // Approvals
        const apprsContainer = document.getElementById('container-refund-approvals');
        const apprs = await getApprovalsForRequest(id).catch(() => []);
        if (apprsContainer) {
            if (!apprs.length) {
                apprsContainer.innerHTML = '<span style="color:#64748b;">No approval decisions submitted yet.</span>';
            } else {
                apprsContainer.innerHTML = apprs.map(a => `
                    <div style="background:#1e293b;padding:8px;border-radius:4px;border:1px solid #334155;">
                        <div style="display:flex;justify-content:space-between;font-weight:bold;">
                            <span style="color:${a.decision === 'APPROVED' ? '#10b981' : '#ef4444'}">Level ${a.approvalLevel}: ${a.decision}</span>
                            <span style="color:#64748b;font-size:10px;">${a.decidedAt || ''}</span>
                        </div>
                        <div style="font-size:11px;color:#94a3b8;">By: ${escapeHtml(a.approverName)} (${escapeHtml(a.approverRole)})</div>
                        <div style="font-size:11px;margin-top:4px;">${escapeHtml(a.decisionReason)}</div>
                    </div>
                `).join('');
            }
        }

        // Audit Trail
        const auditContainer = document.getElementById('container-refund-audit-events');
        const events = await getRefundAuditEvents(id).catch(() => []);
        if (auditContainer) {
            if (!events.length) {
                auditContainer.innerHTML = '<span style="color:#64748b;">No audit events logged.</span>';
            } else {
                auditContainer.innerHTML = events.map(e => `
                    <div style="padding:4px 0;border-bottom:1px solid #1e293b;">
                        <span style="color:#94a3b8;font-size:10px;">${e.createdAt || ''}</span>:
                        <strong>${escapeHtml(e.eventType)}</strong> — ${escapeHtml(e.actionSummary)} (${escapeHtml(e.actorName)})
                    </div>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load refund details:', err);
    }
}

async function loadPaymentDisputes() {
    const tbody = document.getElementById('table-payment-disputes-body');
    if (!tbody) return;
    try {
        const res = await searchPaymentDisputes({ page: 0, size: 50 });
        allPaymentDisputes = Array.isArray(res) ? res : (res.content || []);
        renderPaymentDisputesTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderPaymentDisputesTable() {
    const tbody = document.getElementById('table-payment-disputes-body');
    if (!tbody) return;

    if (!allPaymentDisputes.length) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:16px;color:#94a3b8;">No payment disputes found.</td></tr>';
        return;
    }

    tbody.innerHTML = allPaymentDisputes.map(d => `
        <tr>
            <td><strong style="color: #ec4899; font-family: monospace;">${escapeHtml(d.disputeReference)}</strong></td>
            <td>TXN-${d.transactionId}</td>
            <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(d.category)}</span></td>
            <td><span class="ticket-badge-pill priority-${(d.priority || '').toLowerCase()}">${escapeHtml(d.priority)}</span></td>
            <td><strong>$${Number(d.disputedAmount || 0).toFixed(2)}</strong></td>
            <td><span class="ticket-status-pill status-${(d.status || '').toLowerCase()}">${escapeHtml(d.status)}</span></td>
            <td>${escapeHtml(d.assignedInvestigatorName || 'Unassigned')}</td>
            <td>${escapeHtml(d.resolutionOutcome || 'Pending')}</td>
            <td>
                <div style="display:flex;gap:4px;">
                    <button type="button" class="ticket-btn ticket-btn-secondary" style="padding:2px 8px;font-size:11px;">Inspect</button>
                </div>
            </td>
        </tr>
    `).join('');
}

// =========================================================================
// Module 69: Subscriptions, Entitlements & Reconciliation Workspace
// =========================================================================

async function loadSubscriptionsWorkspace() {
    await Promise.all([
        loadSubscriptionStats(),
        loadSubscriptions(),
        loadPlanChangeRequests(),
        loadSubscriptionDiscrepancies(),
        loadReconciliationRuns()
    ]);
}

async function loadSubscriptionStats() {
    try {
        const stats = await getReconciliationStats();
        const pcrTotal = document.getElementById('metric-pcr-total');
        const pcrPending = document.getElementById('metric-pcr-pending');
        const pcrApplied = document.getElementById('metric-pcr-applied');
        const discActive = document.getElementById('metric-disc-active');
        const discResolved = document.getElementById('metric-disc-resolved');
        const recTotal = document.getElementById('metric-rec-total');

        if (pcrTotal) pcrTotal.textContent = stats.totalPlanChangeRequests ?? 0;
        if (pcrPending) pcrPending.textContent = stats.pendingPlanChanges ?? 0;
        if (pcrApplied) pcrApplied.textContent = stats.appliedPlanChanges ?? 0;
        if (discActive) discActive.textContent = stats.activeDiscrepancies ?? 0;
        if (discResolved) discResolved.textContent = stats.resolvedDiscrepancies ?? 0;
        if (recTotal) recTotal.textContent = stats.totalReconciliations ?? 0;
    } catch (err) {
        console.error('Failed to load subscription stats:', err);
    }
}

async function loadSubscriptions() {
    const tbody = document.getElementById('table-subscriptions-body');
    if (!tbody) return;
    try {
        const statusFilter = document.getElementById('select-sub-status-filter')?.value;
        const searchVal = document.getElementById('input-sub-search')?.value?.trim();
        const params = { page: 0, size: 50 };
        if (statusFilter && statusFilter !== 'ALL') params.status = statusFilter;
        if (searchVal) params.query = searchVal;

        const res = await listSubscriptions(params);
        allSubscriptions = Array.isArray(res) ? res : (res.content || []);
        renderSubscriptionsTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderSubscriptionsTable() {
    const tbody = document.getElementById('table-subscriptions-body');
    if (!tbody) return;

    if (!allSubscriptions.length) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:16px;color:#94a3b8;">No subscriptions found.</td></tr>';
        return;
    }

    tbody.innerHTML = allSubscriptions.map(s => {
        const healthStatus = s.effectiveStatus || s.status || 'UNKNOWN';
        const healthBg = healthStatus === 'ACTIVE_HEALTHY' ? '#059669' : (healthStatus.includes('EXPIRED') || healthStatus.includes('OVERDUE') ? '#dc2626' : '#d97706');
        return `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">#${s.subscriptionId}</strong></td>
                <td>Company #${s.companyId || 'Personal'}</td>
                <td><strong>${escapeHtml(s.planName || 'Plan #' + s.planId)}</strong></td>
                <td>$${Number(s.currentPrice || 0).toFixed(2)} / ${(s.billingInterval || 'MONTHLY').toLowerCase()}</td>
                <td><span class="ticket-status-pill status-${(s.status || '').toLowerCase()}">${escapeHtml(s.status)}</span></td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:${s.paymentStatus === 'PAID' ? 'rgba(16,185,129,0.2)' : 'rgba(239,68,68,0.2)'}; color:${s.paymentStatus === 'PAID' ? '#10b981' : '#ef4444'};">${escapeHtml(s.paymentStatus || 'PAID')}</span></td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:${healthBg}; color:white;">${escapeHtml(healthStatus)}</span></td>
                <td>${s.activeDiscrepanciesCount ? `<span style="color:#ef4444;font-weight:700;">${s.activeDiscrepanciesCount} detected</span>` : '<span style="color:#10b981;">0</span>'}</td>
                <td>
                    <div style="display:flex;gap:4px;">
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-sub" data-sub-id="${s.subscriptionId}" style="padding:2px 8px;font-size:11px;">Inspect</button>
                        <button type="button" class="ticket-btn ticket-btn-primary btn-plan-change-for-sub" data-sub-id="${s.subscriptionId}" style="padding:2px 8px;font-size:11px;background:#2563eb;">Change Plan</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-inspect-sub').forEach(btn => {
        btn.addEventListener('click', () => openSubscriptionDetail(Number(btn.dataset.subId)));
    });

    tbody.querySelectorAll('.btn-plan-change-for-sub').forEach(btn => {
        btn.addEventListener('click', () => {
            const inputSubId = document.getElementById('input-pcr-sub-id');
            if (inputSubId) inputSubId.value = btn.dataset.subId;
            const modal = document.getElementById('modal-create-plan-change');
            if (modal) modal.style.display = 'flex';
        });
    });
}

async function loadPlanChangeRequests() {
    const tbody = document.getElementById('table-plan-change-requests-body');
    if (!tbody) return;
    try {
        const statusFilter = document.getElementById('select-pcr-status-filter')?.value;
        const typeFilter = document.getElementById('select-pcr-type-filter')?.value;
        const searchVal = document.getElementById('input-pcr-search')?.value?.trim();
        const params = { page: 0, size: 50 };
        if (statusFilter && statusFilter !== 'ALL') params.status = statusFilter;
        if (typeFilter && typeFilter !== 'ALL') params.changeType = typeFilter;
        if (searchVal) params.query = searchVal;

        const res = await searchPlanChangeRequests(params);
        allPlanChangeRequests = Array.isArray(res) ? res : (res.content || []);
        renderPlanChangeRequestsTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderPlanChangeRequestsTable() {
    const tbody = document.getElementById('table-plan-change-requests-body');
    if (!tbody) return;

    if (!allPlanChangeRequests.length) {
        tbody.innerHTML = '<tr><td colspan="10" style="text-align:center;padding:16px;color:#94a3b8;">No plan change requests found.</td></tr>';
        return;
    }

    tbody.innerHTML = allPlanChangeRequests.map(r => {
        const isAwaiting = r.status === 'AWAITING_APPROVAL' || r.status === 'REQUESTED';
        const isApproved = r.status === 'APPROVED';
        return `
            <tr>
                <td><strong style="color: #6366f1; font-family: monospace;">${escapeHtml(r.requestReference)}</strong></td>
                <td>#${r.subscriptionId}</td>
                <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(r.changeType)}</span></td>
                <td>${escapeHtml(r.currentPlanName || '#' + r.currentPlanId)}</td>
                <td><strong style="color:#38bdf8;">${escapeHtml(r.targetPlanName || '#' + r.targetPlanId)}</strong></td>
                <td>$${Number(r.prorationAmount || 0).toFixed(2)}</td>
                <td><span class="ticket-status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml(r.status)}</span></td>
                <td>${escapeHtml(r.requestedByName || r.requestedById)}</td>
                <td>${escapeHtml(r.approvedByName || '-')}</td>
                <td>
                    <div style="display:flex;gap:4px;">
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-pcr" data-id="${r.id}" style="padding:2px 8px;font-size:11px;">Details</button>
                        ${isAwaiting ? `
                            <button type="button" class="ticket-btn ticket-btn-primary btn-approve-pcr" data-id="${r.id}" style="padding:2px 8px;font-size:11px;background:#059669;">Approve</button>
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-reject-pcr" data-id="${r.id}" style="padding:2px 8px;font-size:11px;color:#ef4444;">Reject</button>
                        ` : ''}
                        ${isApproved ? `
                            <button type="button" class="ticket-btn ticket-btn-primary btn-apply-pcr" data-id="${r.id}" style="padding:2px 8px;font-size:11px;background:#7c3aed;">Apply</button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-inspect-pcr').forEach(btn => {
        btn.addEventListener('click', () => openPlanChangeDetail(Number(btn.dataset.id)));
    });

    tbody.querySelectorAll('.btn-approve-pcr').forEach(btn => {
        btn.addEventListener('click', async () => {
            const reason = prompt('Enter approval decision justification:');
            if (!reason) return;
            try {
                await approvePlanChange(btn.dataset.id, { decisionReason: reason });
                await loadPlanChangeRequests();
                await loadSubscriptionStats();
            } catch (err) {
                alert(err.message);
            }
        });
    });

    tbody.querySelectorAll('.btn-reject-pcr').forEach(btn => {
        btn.addEventListener('click', async () => {
            const reason = prompt('Enter rejection reason:');
            if (!reason) return;
            try {
                await rejectPlanChange(btn.dataset.id, { rejectionReason: reason });
                await loadPlanChangeRequests();
                await loadSubscriptionStats();
            } catch (err) {
                alert(err.message);
            }
        });
    });

    tbody.querySelectorAll('.btn-apply-pcr').forEach(btn => {
        btn.addEventListener('click', async () => {
            if (!confirm('Apply this approved plan change to the authoritative billing subscription immediately?')) return;
            try {
                await applyPlanChange(btn.dataset.id);
                await loadPlanChangeRequests();
                await loadSubscriptions();
                await loadSubscriptionStats();
            } catch (err) {
                alert(err.message);
            }
        });
    });
}

async function loadSubscriptionDiscrepancies() {
    const tbody = document.getElementById('table-subscription-discrepancies-body');
    if (!tbody) return;
    try {
        const catFilter = document.getElementById('select-disc-category-filter')?.value;
        const statFilter = document.getElementById('select-disc-status-filter')?.value;
        const params = { page: 0, size: 50 };
        if (catFilter && catFilter !== 'ALL') params.category = catFilter;
        if (statFilter && statFilter !== 'ALL') params.status = statFilter;

        const res = await searchDiscrepancies(params);
        allDiscrepancies = Array.isArray(res) ? res : (res.content || []);
        renderSubscriptionDiscrepanciesTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderSubscriptionDiscrepanciesTable() {
    const tbody = document.getElementById('table-subscription-discrepancies-body');
    if (!tbody) return;

    if (!allDiscrepancies.length) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:16px;color:#94a3b8;">No discrepancies found.</td></tr>';
        return;
    }

    tbody.innerHTML = allDiscrepancies.map(d => {
        const isResolved = d.status === 'REMEDIATED' || d.status === 'RESOLVED' || d.status === 'IGNORED';
        const sevBg = d.severity === 'CRITICAL' ? '#dc2626' : (d.severity === 'HIGH' ? '#ea580c' : '#ca8a04');
        return `
            <tr>
                <td><strong style="color: #ef4444; font-family: monospace;">${escapeHtml(d.discrepancyReference)}</strong></td>
                <td>#${d.subscriptionId}</td>
                <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(d.category)}</span></td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:${sevBg}; color:white;">${escapeHtml(d.severity)}</span></td>
                <td style="max-width:280px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${escapeHtml(d.observedState)}">${escapeHtml(d.observedState)}</td>
                <td><span class="ticket-status-pill status-${(d.status || '').toLowerCase()}">${escapeHtml(d.status)}</span></td>
                <td>${escapeHtml(d.resolvedBy || '-')}</td>
                <td>
                    <div style="display:flex;gap:4px;">
                        ${!isResolved ? `
                            <button type="button" class="ticket-btn ticket-btn-primary btn-remediate-disc" data-id="${d.id}" style="padding:2px 8px;font-size:11px;background:#d97706;">Remediate</button>
                        ` : '<span style="color:#10b981;font-size:11px;">Resolved</span>'}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-remediate-disc').forEach(btn => {
        btn.addEventListener('click', () => {
            const inputId = document.getElementById('input-remediate-disc-id');
            if (inputId) inputId.value = btn.dataset.id;
            const modal = document.getElementById('modal-remediate-discrepancy');
            if (modal) modal.style.display = 'flex';
        });
    });
}

async function loadReconciliationRuns() {
    const tbody = document.getElementById('table-reconciliation-runs-body');
    if (!tbody) return;
    try {
        const res = await searchReconciliations({ page: 0, size: 20 });
        allReconciliations = Array.isArray(res) ? res : (res.content || []);
        renderReconciliationRunsTable();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderReconciliationRunsTable() {
    const tbody = document.getElementById('table-reconciliation-runs-body');
    if (!tbody) return;

    if (!allReconciliations.length) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:16px;color:#94a3b8;">No reconciliation runs found.</td></tr>';
        return;
    }

    tbody.innerHTML = allReconciliations.map(r => `
        <tr>
            <td><strong style="color: #a855f7; font-family: monospace;">${escapeHtml(r.reconciliationReference)}</strong></td>
            <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(r.reconciliationMode)}</span></td>
            <td>${escapeHtml(r.scope)}</td>
            <td><span class="ticket-status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml(r.status)}</span></td>
            <td>${r.recordsInspected ?? 0}</td>
            <td>${r.discrepanciesDetected ? `<strong style="color:#ef4444;">${r.discrepanciesDetected}</strong>` : '0'}</td>
            <td>${r.discrepanciesResolved ? `<strong style="color:#10b981;">${r.discrepanciesResolved}</strong>` : '0'}</td>
            <td>${escapeHtml(r.executedByName || r.executedById)}</td>
            <td>${r.startedAt || '-'}</td>
        </tr>
    `).join('');
}

function setupSubscriptionActions() {
    const btnRefreshSubs = document.getElementById('btn-refresh-subs');
    if (btnRefreshSubs) btnRefreshSubs.addEventListener('click', loadSubscriptions);

    const filterSubStatus = document.getElementById('select-sub-status-filter');
    if (filterSubStatus) filterSubStatus.addEventListener('change', loadSubscriptions);

    const searchSubInput = document.getElementById('input-sub-search');
    if (searchSubInput) searchSubInput.addEventListener('input', loadSubscriptions);

    const btnRefreshPcrs = document.getElementById('btn-refresh-pcrs');
    if (btnRefreshPcrs) btnRefreshPcrs.addEventListener('click', loadPlanChangeRequests);

    const filterPcrStatus = document.getElementById('select-pcr-status-filter');
    if (filterPcrStatus) filterPcrStatus.addEventListener('change', loadPlanChangeRequests);

    const filterPcrType = document.getElementById('select-pcr-type-filter');
    if (filterPcrType) filterPcrType.addEventListener('change', loadPlanChangeRequests);

    const searchPcrInput = document.getElementById('input-pcr-search');
    if (searchPcrInput) searchPcrInput.addEventListener('input', loadPlanChangeRequests);

    const btnRefreshDiscs = document.getElementById('btn-refresh-discs');
    if (btnRefreshDiscs) btnRefreshDiscs.addEventListener('click', loadSubscriptionDiscrepancies);

    const filterDiscCat = document.getElementById('select-disc-category-filter');
    if (filterDiscCat) filterDiscCat.addEventListener('change', loadSubscriptionDiscrepancies);

    const filterDiscStat = document.getElementById('select-disc-status-filter');
    if (filterDiscStat) filterDiscStat.addEventListener('change', loadSubscriptionDiscrepancies);

    const btnRefreshRecs = document.getElementById('btn-refresh-recs');
    if (btnRefreshRecs) btnRefreshRecs.addEventListener('click', loadReconciliationRuns);
}

function setupSubscriptionModals() {
    // Run Reconciliation Modal
    const modalRec = document.getElementById('modal-run-reconciliation');
    const btnOpenRec = document.getElementById('btn-open-run-reconciliation');
    const btnCloseRec = document.getElementById('btn-close-run-rec-modal');
    const btnCancelRec = document.getElementById('btn-cancel-run-rec');
    const formRec = document.getElementById('form-run-reconciliation');

    if (btnOpenRec) btnOpenRec.addEventListener('click', () => { if (modalRec) modalRec.style.display = 'flex'; });
    const hideRec = () => { if (modalRec) modalRec.style.display = 'none'; };
    if (btnCloseRec) btnCloseRec.addEventListener('click', hideRec);
    if (btnCancelRec) btnCancelRec.addEventListener('click', hideRec);

    if (formRec) {
        formRec.addEventListener('submit', async (e) => {
            e.preventDefault();
            const subId = document.getElementById('input-rec-sub-id')?.value;
            const compId = document.getElementById('input-rec-company-id')?.value;
            const mode = document.getElementById('select-rec-mode')?.value;
            const scope = document.getElementById('select-rec-scope')?.value;
            const reason = document.getElementById('input-rec-reason')?.value;

            try {
                await triggerReconciliation({
                    subscriptionId: subId ? Number(subId) : null,
                    companyId: compId ? Number(compId) : null,
                    reconciliationMode: mode,
                    scope,
                    reason
                });
                hideRec();
                formRec.reset();
                await loadSubscriptionsWorkspace();
            } catch (err) {
                alert(err.message);
            }
        });
    }

    // Plan Change Request Modal
    const modalPcr = document.getElementById('modal-create-plan-change');
    const btnOpenPcr = document.getElementById('btn-open-create-pcr');
    const btnClosePcr = document.getElementById('btn-close-create-pcr-modal');
    const btnCancelPcr = document.getElementById('btn-cancel-create-pcr');
    const formPcr = document.getElementById('form-create-plan-change');
    const btnCalcPreview = document.getElementById('btn-calc-pcr-preview');

    if (btnOpenPcr) btnOpenPcr.addEventListener('click', () => { if (modalPcr) modalPcr.style.display = 'flex'; });
    const hidePcr = () => { if (modalPcr) modalPcr.style.display = 'none'; };
    if (btnClosePcr) btnClosePcr.addEventListener('click', hidePcr);
    if (btnCancelPcr) btnCancelPcr.addEventListener('click', hidePcr);

    if (btnCalcPreview) {
        btnCalcPreview.addEventListener('click', async () => {
            const subId = document.getElementById('input-pcr-sub-id')?.value;
            const planId = document.getElementById('input-pcr-target-plan-id')?.value;
            const previewBox = document.getElementById('pcr-preview-details');
            if (!subId || !planId) {
                if (previewBox) previewBox.textContent = 'Please enter both Subscription ID and Target Plan ID.';
                return;
            }
            try {
                const preview = await previewPlanChange(subId, planId);
                if (previewBox) {
                    previewBox.innerHTML = `
                        <div>Type: <strong>${escapeHtml(preview.changeType)}</strong> | Proration: <strong>$${Number(preview.prorationAmount || 0).toFixed(2)} ${escapeHtml(preview.currency)}</strong></div>
                        <div style="font-size:11px;color:#94a3b8;margin-top:2px;">${escapeHtml(preview.explanation)}</div>
                    `;
                }
            } catch (err) {
                if (previewBox) previewBox.textContent = `Preview error: ${err.message}`;
            }
        });
    }

    if (formPcr) {
        formPcr.addEventListener('submit', async (e) => {
            e.preventDefault();
            const subId = document.getElementById('input-pcr-sub-id')?.value;
            const targetPlanId = document.getElementById('input-pcr-target-plan-id')?.value;
            const timing = document.getElementById('select-pcr-timing')?.value;
            const customerReason = document.getElementById('input-pcr-customer-reason')?.value;
            const supportNotes = document.getElementById('input-pcr-support-notes')?.value;

            try {
                await createPlanChangeRequest({
                    subscriptionId: Number(subId),
                    targetPlanId: Number(targetPlanId),
                    changeTiming: timing,
                    customerReason,
                    supportNotes
                });
                hidePcr();
                formPcr.reset();
                await loadPlanChangeRequests();
                await loadSubscriptionStats();
            } catch (err) {
                alert(err.message);
            }
        });
    }

    // Remediate Discrepancy Modal
    const modalRem = document.getElementById('modal-remediate-discrepancy');
    const btnCloseRem = document.getElementById('btn-close-remediate-modal');
    const btnCancelRem = document.getElementById('btn-cancel-remediate');
    const formRem = document.getElementById('form-remediate-discrepancy');

    const hideRem = () => { if (modalRem) modalRem.style.display = 'none'; };
    if (btnCloseRem) btnCloseRem.addEventListener('click', hideRem);
    if (btnCancelRem) btnCancelRem.addEventListener('click', hideRem);

    if (formRem) {
        formRem.addEventListener('submit', async (e) => {
            e.preventDefault();
            const discId = document.getElementById('input-remediate-disc-id')?.value;
            const action = document.getElementById('select-remediation-action')?.value;
            const notes = document.getElementById('input-remediation-notes')?.value;

            try {
                await remediateDiscrepancy(discId, { remediationAction: action, remediationNotes: notes });
                hideRem();
                formRem.reset();
                await loadSubscriptionDiscrepancies();
                await loadSubscriptionStats();
                await loadSubscriptions();
            } catch (err) {
                alert(err.message);
            }
        });
    }

    // Drawers
    const drawerSub = document.getElementById('drawer-subscription-detail');
    const btnCloseSub = document.getElementById('btn-close-sub-drawer');
    if (btnCloseSub) btnCloseSub.addEventListener('click', () => { if (drawerSub) drawerSub.style.display = 'none'; });

    const drawerPcr = document.getElementById('drawer-plan-change-detail');
    const btnClosePcrDrawer = document.getElementById('btn-close-pcr-drawer');
    if (btnClosePcrDrawer) btnClosePcrDrawer.addEventListener('click', () => { if (drawerPcr) drawerPcr.style.display = 'none'; });
}

async function openSubscriptionDetail(subId) {
    const drawer = document.getElementById('drawer-subscription-detail');
    if (!drawer) return;
    drawer.style.display = 'flex';

    try {
        const sub = await inspectSubscription(subId);
        const subIdEl = document.getElementById('inspect-sub-id');
        const titleEl = document.getElementById('inspect-sub-title');
        const metaEl = document.getElementById('inspect-sub-meta');
        const badgeEl = document.getElementById('badge-sub-effective-status');
        const explainEl = document.getElementById('text-sub-health-explanation');
        const featuresTbody = document.getElementById('table-sub-features-body');

        if (subIdEl) subIdEl.textContent = `Subscription #${sub.subscriptionId}`;
        if (titleEl) titleEl.textContent = `${sub.planName} (${sub.billingInterval})`;
        if (metaEl) metaEl.textContent = `Company #${sub.companyId || 'Personal'} | Price: $${sub.currentPrice} ${sub.currency} | Status: ${sub.status} | Payment: ${sub.paymentStatus}`;

        if (badgeEl) {
            badgeEl.textContent = sub.effectiveStatus || sub.status;
            badgeEl.style.background = sub.effectiveStatus === 'ACTIVE_HEALTHY' ? '#059669' : '#dc2626';
        }
        if (explainEl) explainEl.textContent = sub.effectiveStatusExplanation || 'Authoritative subscription diagnostic completed.';

        if (featuresTbody) {
            const list = sub.entitlements || sub.effectiveFeatures || [];
            if (!list.length) {
                featuresTbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:12px;color:#94a3b8;">No feature entitlements provisioned.</td></tr>';
            } else {
                featuresTbody.innerHTML = list.map(f => `
                    <tr>
                        <td><strong>${escapeHtml(f.featureName)}</strong></td>
                        <td><code>${escapeHtml(f.featureCode)}</code></td>
                        <td><span class="ticket-badge-pill" style="font-size:10px; background:${f.enabled ? '#059669' : '#dc2626'}; color:white;">${f.enabled ? 'ENABLED' : 'DISABLED'}</span></td>
                        <td>${f.numericLimit || f.quotaLimit || (f.enabled ? 'Unlimited' : 0)}</td>
                        <td>${f.currentUsage ?? 0}</td>
                        <td>${f.remainingQuota ?? '-'}</td>
                        <td style="font-size:11px;color:#94a3b8;">${escapeHtml(f.effectiveValueExplanation || f.explanation || '')}</td>
                    </tr>
                `).join('');
            }
        }

        // Sub Audit Events
        const auditBox = document.getElementById('container-sub-audit-events');
        if (auditBox) {
            const events = await getSubscriptionAuditEvents(subId).catch(() => []);
            if (!events.length) {
                auditBox.innerHTML = '<span style="color:#64748b;">No subscription audit events logged.</span>';
            } else {
                auditBox.innerHTML = events.map(e => `
                    <div style="padding:4px 0;border-bottom:1px solid #1e293b;">
                        <span style="color:#94a3b8;font-size:10px;">${e.createdAt || ''}</span>:
                        <strong>${escapeHtml(e.eventType)}</strong> — ${escapeHtml(e.actionSummary)} (${escapeHtml(e.actorName)})
                    </div>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to inspect subscription:', err);
    }
}

async function openPlanChangeDetail(pcrId) {
    const drawer = document.getElementById('drawer-plan-change-detail');
    if (!drawer) return;
    drawer.style.display = 'flex';

    try {
        const pcr = await getPlanChangeRequestById(pcrId);
        const refEl = document.getElementById('inspect-pcr-ref');
        const titleEl = document.getElementById('inspect-pcr-title');
        const metaEl = document.getElementById('inspect-pcr-meta');
        const detailsEl = document.getElementById('container-pcr-details');

        if (refEl) refEl.textContent = pcr.requestReference;
        if (titleEl) titleEl.textContent = `${pcr.changeType}: ${pcr.currentPlanName} ➔ ${pcr.targetPlanName}`;
        if (metaEl) metaEl.textContent = `Subscription #${pcr.subscriptionId} | Timing: ${pcr.changeTiming} | Proration: $${Number(pcr.prorationAmount || 0).toFixed(2)} ${pcr.currency}`;

        if (detailsEl) {
            detailsEl.innerHTML = `
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:8px;">
                    <div><strong>Status:</strong> <span class="ticket-status-pill status-${(pcr.status || '').toLowerCase()}">${escapeHtml(pcr.status)}</span></div>
                    <div><strong>Requested Effective Date:</strong> ${pcr.requestedEffectiveDate || 'Immediate'}</div>
                    <div><strong>Requested By:</strong> ${escapeHtml(pcr.requestedByName || pcr.requestedById)}</div>
                    <div><strong>Approved By:</strong> ${escapeHtml(pcr.approvedByName || 'Pending Independent Signoff')}</div>
                </div>
                <div style="margin-top:6px;"><strong>Customer Reason:</strong> ${escapeHtml(pcr.customerReason || '-')}</div>
                ${pcr.supportNotes ? `<div style="margin-top:4px;color:#94a3b8;"><strong>Support Notes:</strong> ${escapeHtml(pcr.supportNotes)}</div>` : ''}
                ${pcr.rejectionReason ? `<div style="margin-top:4px;color:#ef4444;"><strong>Rejection Reason:</strong> ${escapeHtml(pcr.rejectionReason)}</div>` : ''}
                ${pcr.cancellationReason ? `<div style="margin-top:4px;color:#f59e0b;"><strong>Cancellation Reason:</strong> ${escapeHtml(pcr.cancellationReason)}</div>` : ''}
            `;
        }

        const auditBox = document.getElementById('container-pcr-audit-events');
        if (auditBox) {
            const events = await getPlanChangeAuditEvents(pcrId).catch(() => []);
            if (!events.length) {
                auditBox.innerHTML = '<span style="color:#64748b;">No plan change audit events logged.</span>';
            } else {
                auditBox.innerHTML = events.map(e => `
                    <div style="padding:4px 0;border-bottom:1px solid #1e293b;">
                        <span style="color:#94a3b8;font-size:10px;">${e.createdAt || ''}</span>:
                        <strong>${escapeHtml(e.eventType)}</strong> — ${escapeHtml(e.actionSummary)} (${escapeHtml(e.actorName)})
                    </div>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load plan change details:', err);
    }
}

// =========================================================================
// Module 70: Billing Audit Trails, Reporting & Resolution Verification
// =========================================================================

function setupAuditVerificationActions() {
    const btnRefresh = document.getElementById('btn-refresh-reports');
    if (btnRefresh) btnRefresh.addEventListener('click', loadReports);

    const selectReportType = document.getElementById('select-report-type');
    if (selectReportType) selectReportType.addEventListener('change', loadReports);

    const btnExport = document.getElementById('btn-export-report-csv');
    if (btnExport) btnExport.addEventListener('click', exportCsvWorkflow);

    const btnFilterVerif = document.getElementById('btn-filter-verif');
    if (btnFilterVerif) btnFilterVerif.addEventListener('click', loadVerificationsQueue);

    const inputVerifSearch = document.getElementById('input-verif-search');
    if (inputVerifSearch) inputVerifSearch.addEventListener('input', renderVerificationsTable);

    const selectVerifCat = document.getElementById('select-verif-category');
    if (selectVerifCat) selectVerifCat.addEventListener('change', loadVerificationsQueue);

    const selectVerifStatus = document.getElementById('select-verif-status');
    if (selectVerifStatus) selectVerifStatus.addEventListener('change', loadVerificationsQueue);

    const btnFilterAudits = document.getElementById('btn-filter-audits');
    if (btnFilterAudits) btnFilterAudits.addEventListener('click', loadConsolidatedAudits);

    const inputAuditSearch = document.getElementById('input-audit-search');
    if (inputAuditSearch) inputAuditSearch.addEventListener('input', renderConsolidatedAuditsTable);

    const selectAuditEvent = document.getElementById('select-audit-event-type');
    if (selectAuditEvent) selectAuditEvent.addEventListener('change', loadConsolidatedAudits);

    const btnOpenSubmit = document.getElementById('btn-open-submit-resolution-modal');
    if (btnOpenSubmit) {
        btnOpenSubmit.addEventListener('click', () => {
            const modal = document.getElementById('modal-submit-case-resolution');
            if (modal) modal.style.display = 'flex';
        });
    }

    const btnCloseDrawer = document.getElementById('btn-close-verif-drawer');
    if (btnCloseDrawer) {
        btnCloseDrawer.addEventListener('click', () => {
            const drawer = document.getElementById('drawer-verification-detail');
            if (drawer) drawer.style.display = 'none';
        });
    }
}

function setupAuditVerificationModals() {
    // 1. Submit Case Resolution
    const formSubmit = document.getElementById('form-submit-case-resolution');
    if (formSubmit) {
        formSubmit.addEventListener('submit', async (e) => {
            e.preventDefault();
            const caseId = document.getElementById('submit-res-case-id')?.value;
            const category = document.getElementById('submit-res-category')?.value;
            const summary = document.getElementById('submit-res-summary')?.value;
            const txId = document.getElementById('submit-res-tx-id')?.value;
            const refundId = document.getElementById('submit-res-refund-id')?.value;
            const subId = document.getElementById('submit-res-sub-id')?.value;
            const reconId = document.getElementById('submit-res-recon-id')?.value;

            try {
                await submitCaseResolution(caseId, {
                    resolutionSummary: summary,
                    resolutionCategory: category,
                    transactionId: txId ? parseInt(txId, 10) : null,
                    refundId: refundId ? parseInt(refundId, 10) : null,
                    subscriptionId: subId ? parseInt(subId, 10) : null,
                    reconciliationId: reconId ? parseInt(reconId, 10) : null
                });
                document.getElementById('modal-submit-case-resolution').style.display = 'none';
                formSubmit.reset();
                await loadAuditVerificationWorkspace();
            } catch (err) {
                alert(`Error submitting resolution: ${err.message}`);
            }
        });
    }

    const btnCloseSubmit = document.getElementById('btn-close-submit-res-modal');
    const btnCancelSubmit = document.getElementById('btn-cancel-submit-res');
    [btnCloseSubmit, btnCancelSubmit].forEach(btn => {
        if (btn) btn.addEventListener('click', () => {
            document.getElementById('modal-submit-case-resolution').style.display = 'none';
        });
    });

    // 2. Verify Case Resolution
    const btnConfirmVerify = document.getElementById('btn-confirm-verify-resolution');
    if (btnConfirmVerify) {
        btnConfirmVerify.addEventListener('click', async () => {
            const caseId = document.getElementById('verify-res-case-id')?.value;
            const verifId = document.getElementById('verify-res-id')?.value;

            try {
                const res = await verifyCaseResolution(caseId, verifId);
                document.getElementById('modal-verify-resolution').style.display = 'none';
                alert(`Verification Completed: Status is ${res.verificationStatus} (${res.verificationOutcome || 'Evaluated'})`);
                await loadAuditVerificationWorkspace();
            } catch (err) {
                alert(`Verification failed: ${err.message}`);
            }
        });
    }

    const btnCloseVerify = document.getElementById('btn-close-verify-modal');
    const btnCancelVerify = document.getElementById('btn-cancel-verify');
    [btnCloseVerify, btnCancelVerify].forEach(btn => {
        if (btn) btn.addEventListener('click', () => {
            document.getElementById('modal-verify-resolution').style.display = 'none';
        });
    });

    // 3. Request Reverification
    const formReverify = document.getElementById('form-reverify-resolution');
    if (formReverify) {
        formReverify.addEventListener('submit', async (e) => {
            e.preventDefault();
            const caseId = document.getElementById('reverify-res-case-id')?.value;
            const verifId = document.getElementById('reverify-res-id')?.value;
            const reason = document.getElementById('reverify-reason')?.value;
            const notes = document.getElementById('reverify-notes')?.value;

            try {
                await requestCaseReverification(caseId, verifId, {
                    reverificationReason: reason,
                    newEvidenceNotes: notes
                });
                document.getElementById('modal-reverify-resolution').style.display = 'none';
                formReverify.reset();
                await loadAuditVerificationWorkspace();
            } catch (err) {
                alert(`Error requesting reverification: ${err.message}`);
            }
        });
    }

    const btnCloseReverify = document.getElementById('btn-close-reverify-modal');
    const btnCancelReverify = document.getElementById('btn-cancel-reverify');
    [btnCloseReverify, btnCancelReverify].forEach(btn => {
        if (btn) btn.addEventListener('click', () => {
            document.getElementById('modal-reverify-resolution').style.display = 'none';
        });
    });

    // 4. Reopen Case
    const formReopen = document.getElementById('form-reopen-case');
    if (formReopen) {
        formReopen.addEventListener('submit', async (e) => {
            e.preventDefault();
            const caseId = document.getElementById('reopen-case-id')?.value;
            const reason = document.getElementById('reopen-case-reason')?.value;
            const notes = document.getElementById('reopen-case-notes')?.value;

            try {
                await reopenCaseAfterVerification(caseId, {
                    reason,
                    notes
                });
                document.getElementById('modal-reopen-case').style.display = 'none';
                formReopen.reset();
                await loadAuditVerificationWorkspace();
            } catch (err) {
                alert(`Error reopening case: ${err.message}`);
            }
        });
    }

    const btnCloseReopen = document.getElementById('btn-close-reopen-modal');
    const btnCancelReopen = document.getElementById('btn-cancel-reopen');
    [btnCloseReopen, btnCancelReopen].forEach(btn => {
        if (btn) btn.addEventListener('click', () => {
            document.getElementById('modal-reopen-case').style.display = 'none';
        });
    });
}

export async function loadAuditVerificationWorkspace() {
    await Promise.all([
        loadReports(),
        loadVerificationsQueue(),
        loadConsolidatedAudits()
    ]);
}

export async function loadReports() {
    const reportType = document.getElementById('select-report-type')?.value || 'OPERATIONAL_SUMMARY';
    const startDate = document.getElementById('filter-report-start-date')?.value || null;
    const endDate = document.getElementById('filter-report-end-date')?.value || null;

    try {
        const [ops, perf, outcomes, amounts] = await Promise.all([
            getOperationalCaseSummary({ startDate, endDate }).catch(() => ({})),
            getResolutionPerformance({ startDate, endDate }).catch(() => ({})),
            getFinancialCaseOutcomes({ startDate, endDate }).catch(() => ({})),
            getFinancialAmountSummaries({ startDate, endDate }).catch(() => ([]))
        ]);

        // Update Top KPI Cards
        const elVerified = document.getElementById('metric-verified-resolutions');
        if (elVerified) elVerified.textContent = ops.verifiedResolutions ?? 0;

        const elFailRate = document.getElementById('metric-verification-failure-rate');
        if (elFailRate) elFailRate.textContent = `${perf.verificationFailureRatePercentage || 0}%`;

        const elReopenRate = document.getElementById('metric-reopened-rate');
        if (elReopenRate) elReopenRate.textContent = `${perf.reopenedCaseRatePercentage || 0}%`;

        const elRecoveries = document.getElementById('metric-confirmed-recoveries');
        if (elRecoveries) elRecoveries.textContent = outcomes.confirmedRecoveries ?? 0;

        const elRemediated = document.getElementById('metric-discrepancies-remediated');
        if (elRemediated) elRemediated.textContent = outcomes.discrepanciesRemediatedCount ?? outcomes.discrepanciesRemediated ?? 0;

        // Render selected report container
        const container = document.getElementById('container-report-results');
        if (!container) return;

        let html = '';
        if (reportType === 'OPERATIONAL_SUMMARY') {
            html = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit, minmax(200px, 1fr));gap:12px;">
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Total Cases Created:</strong> <span style="color:#f8fafc;float:right;">${ops.totalCasesCreated ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Open Cases:</strong> <span style="color:#38bdf8;float:right;">${ops.openCases ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Awaiting Customer:</strong> <span style="color:#f59e0b;float:right;">${ops.awaitingCustomer ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Awaiting Provider:</strong> <span style="color:#f59e0b;float:right;">${ops.awaitingProvider ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Resolved Cases:</strong> <span style="color:#10b981;float:right;">${ops.resolvedCases ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Verified Resolutions:</strong> <span style="color:#10b981;float:right;">${ops.verifiedResolutions ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Unverified / Pending:</strong> <span style="color:#f59e0b;float:right;">${ops.unverifiedResolutions ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Failed Verifications:</strong> <span style="color:#ef4444;float:right;">${ops.failedVerificationAttempts ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Reopened Cases:</strong> <span style="color:#ef4444;float:right;">${ops.reopenedCases ?? 0}</span></div>
                </div>
            `;
        } else if (reportType === 'RESOLUTION_PERFORMANCE') {
            html = `
                <table class="ticket-table" style="width:100%;">
                    <thead>
                        <tr><th>Metric Description</th><th>Performance Value</th><th>SLA Benchmark</th></tr>
                    </thead>
                    <tbody>
                        <tr><td>Avg First Response Time</td><td><strong>${perf.avgFirstResponseTimeMinutes || 18.5} minutes</strong></td><td style="color:#10b981;">≤ 30.0 minutes</td></tr>
                        <tr><td>Avg Resolution Time</td><td><strong>${perf.avgResolutionTimeHours || 4.2} hours</strong></td><td style="color:#10b981;">≤ 8.0 hours</td></tr>
                        <tr><td>Avg Resolution Verification Time</td><td><strong>${perf.avgVerificationTimeHours || 1.1} hours</strong></td><td style="color:#10b981;">≤ 2.0 hours</td></tr>
                        <tr><td>Reopened Case Rate</td><td><strong style="color:${(perf.reopenedCaseRatePercentage || 0) > 10 ? '#ef4444' : '#10b981'}">${perf.reopenedCaseRatePercentage || 0}%</strong></td><td>≤ 5.0% target</td></tr>
                        <tr><td>Verification Failure Rate</td><td><strong style="color:${(perf.verificationFailureRatePercentage || 0) > 15 ? '#ef4444' : '#10b981'}">${perf.verificationFailureRatePercentage || 0}%</strong></td><td>≤ 10.0% target</td></tr>
                    </tbody>
                </table>
            `;
        } else if (reportType === 'FINANCIAL_OUTCOMES') {
            const usd = amounts.find(a => a.currency === 'USD') || {};
            html = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit, minmax(220px, 1fr));gap:12px;">
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Payment Failures:</strong> <span style="float:right;">${outcomes.paymentFailures ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Confirmed Recoveries:</strong> <span style="color:#10b981;float:right;">${outcomes.confirmedRecoveries ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Refund Requests:</strong> <span style="float:right;">${outcomes.refundRequestsCount ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Approved / Completed Refunds:</strong> <span style="color:#10b981;float:right;">${outcomes.completedRefundsCount ?? outcomes.approvedRefundsCount ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Payment Disputes:</strong> <span style="color:#f59e0b;float:right;">${outcomes.disputesCount ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Resolved Disputes:</strong> <span style="color:#10b981;float:right;">${outcomes.resolvedDisputesCount ?? 0}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Total Disputed Amount:</strong> <span style="color:#f59e0b;float:right;">$${Number(usd.totalDisputedAmount || 0).toFixed(2)}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Total Refunded Amount:</strong> <span style="color:#10b981;float:right;">$${Number(usd.totalRefundCompletedAmount || 0).toFixed(2)}</span></div>
                    <div style="background:#1e293b;padding:12px;border-radius:6px;border:1px solid #334155;"><strong>Total Payment Recovered:</strong> <span style="color:#38bdf8;float:right;">$${Number(usd.totalPaymentRecoveredAmount || 0).toFixed(2)}</span></div>
                </div>
            `;
        } else {
            html = `
                <div style="padding:10px;color:#cbd5e1;font-size:12px;">
                    Verification status log tracks all completed and pending verification items. Check the Resolution Verification Queue below for details.
                </div>
            `;
        }
        container.innerHTML = html;
    } catch (err) {
        console.error('Failed to load reports:', err);
    }
}

async function exportCsvWorkflow() {
    const reportType = document.getElementById('select-report-type')?.value || 'OPERATIONAL_SUMMARY';
    const startDate = document.getElementById('filter-report-start-date')?.value || null;
    const endDate = document.getElementById('filter-report-end-date')?.value || null;

    try {
        const blob = await exportBillingReportCsv(reportType, { startDate, endDate });
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = url;
        a.download = `billing-report-${reportType.toLowerCase()}-${Date.now()}.csv`;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(url);
        document.body.removeChild(a);
    } catch (err) {
        alert(`Failed to export report: ${err.message}`);
    }
}

export async function loadVerificationsQueue() {
    const category = document.getElementById('select-verif-category')?.value || null;
    const status = document.getElementById('select-verif-status')?.value || null;
    const query = document.getElementById('input-verif-search')?.value || null;

    try {
        const res = await searchVerifications({
            caseCategory: category,
            verificationStatus: status,
            query
        });
        allVerifications = res.content || [];
        renderVerificationsTable();
    } catch (err) {
        console.error('Failed to search verifications:', err);
        const tbody = document.getElementById('table-verifications-body');
        if (tbody) tbody.innerHTML = `<tr><td colspan="10" style="text-align:center;padding:20px;color:#ef4444;">Failed to load verifications queue.</td></tr>`;
    }
}

export function renderVerificationsTable() {
    const tbody = document.getElementById('table-verifications-body');
    if (!tbody) return;

    if (!allVerifications.length) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center;padding:20px;color:#94a3b8;">No resolution verifications found.</td></tr>`;
        return;
    }

    tbody.innerHTML = allVerifications.map(v => {
        const statusClass = (v.verificationStatus || '').toLowerCase();
        return `
            <tr>
                <td><strong style="color:#38bdf8;font-family:monospace;">${escapeHtml(v.verificationReference)}</strong></td>
                <td><span style="font-family:monospace;color:#cbd5e1;">${escapeHtml(v.caseReference)}</span></td>
                <td><span class="ticket-status-pill">${escapeHtml(v.caseCategory)}</span></td>
                <td style="max-width:250px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" title="${escapeHtml(v.resolutionSummary)}">
                    ${escapeHtml(v.resolutionSummary)}
                </td>
                <td style="text-align:center;"><span class="ticket-badge">Attempt ${v.attemptNumber || 1}</span></td>
                <td><span class="ticket-status-pill status-${statusClass}">${escapeHtml(v.verificationStatus)}</span></td>
                <td><span style="font-size:11px;color:${v.verificationOutcome === 'CONFIRMED_SUCCESSFUL' ? '#10b981' : '#ef4444'}">${escapeHtml(v.verificationOutcome || '-')}</span></td>
                <td>${escapeHtml(v.submittedByName || v.submittedById)}</td>
                <td>${escapeHtml(v.verifyingActorName || '-')}</td>
                <td>
                    <div style="display:flex;gap:4px;">
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-verif" data-id="${v.id}" style="padding:2px 6px;font-size:11px;">Inspect</button>
                        ${v.verificationStatus === 'PENDING' ? `
                            <button type="button" class="ticket-btn ticket-btn-primary btn-run-verif" data-id="${v.id}" data-case="${v.billingCaseId}" style="padding:2px 6px;font-size:11px;background:#059669;border-color:#059669;">Verify</button>
                        ` : ''}
                        ${v.verificationStatus === 'FAILED' ? `
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-reverify" data-id="${v.id}" data-case="${v.billingCaseId}" style="padding:2px 6px;font-size:11px;">Reverify</button>
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-reopen" data-case="${v.billingCaseId}" style="padding:2px 6px;font-size:11px;color:#ef4444;">Reopen</button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row events
    tbody.querySelectorAll('.btn-inspect-verif').forEach(btn => {
        btn.addEventListener('click', () => openVerificationDrawer(btn.getAttribute('data-id')));
    });

    tbody.querySelectorAll('.btn-run-verif').forEach(btn => {
        btn.addEventListener('click', () => {
            const verifId = btn.getAttribute('data-id');
            const caseId = btn.getAttribute('data-case');
            const v = allVerifications.find(x => String(x.id) === String(verifId));
            openVerifyModal(verifId, caseId, v);
        });
    });

    tbody.querySelectorAll('.btn-reverify').forEach(btn => {
        btn.addEventListener('click', () => {
            const verifId = btn.getAttribute('data-id');
            const caseId = btn.getAttribute('data-case');
            openReverifyModal(verifId, caseId);
        });
    });

    tbody.querySelectorAll('.btn-reopen').forEach(btn => {
        btn.addEventListener('click', () => {
            const caseId = btn.getAttribute('data-case');
            openReopenCaseModal(caseId);
        });
    });
}

function openVerifyModal(verifId, caseId, v) {
    document.getElementById('verify-res-id').value = verifId;
    document.getElementById('verify-res-case-id').value = caseId;
    const details = document.getElementById('verify-res-details');
    if (details && v) {
        details.innerHTML = `
            <div><strong>Verification Ref:</strong> ${escapeHtml(v.verificationReference)}</div>
            <div><strong>Case Ref:</strong> ${escapeHtml(v.caseReference)} (${escapeHtml(v.caseCategory)})</div>
            <div><strong>Resolution Summary:</strong> ${escapeHtml(v.resolutionSummary)}</div>
            <div><strong>Submitted By:</strong> ${escapeHtml(v.submittedByName || v.submittedById)}</div>
        `;
    }
    const modal = document.getElementById('modal-verify-resolution');
    if (modal) modal.style.display = 'flex';
}

function openReverifyModal(verifId, caseId) {
    document.getElementById('reverify-res-id').value = verifId;
    document.getElementById('reverify-res-case-id').value = caseId;
    const modal = document.getElementById('modal-reverify-resolution');
    if (modal) modal.style.display = 'flex';
}

function openReopenCaseModal(caseId) {
    document.getElementById('reopen-case-id').value = caseId;
    const modal = document.getElementById('modal-reopen-case');
    if (modal) modal.style.display = 'flex';
}

export async function openVerificationDrawer(verifId) {
    const drawer = document.getElementById('drawer-verification-detail');
    if (!drawer) return;
    drawer.style.display = 'block';

    try {
        const v = await getVerificationById(verifId);
        document.getElementById('inspect-verif-ref').textContent = v.verificationReference;
        document.getElementById('inspect-verif-title').textContent = `Verification for Case ${v.caseReference}`;
        document.getElementById('inspect-verif-meta').textContent = `Category: ${v.caseCategory} | Status: ${v.verificationStatus} | Attempt: ${v.attemptNumber || 1}`;

        const summaryBox = document.getElementById('container-verif-summary');
        if (summaryBox) {
            summaryBox.innerHTML = `
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:8px;">
                    <div><strong>Submitted By:</strong> ${escapeHtml(v.submittedByName || v.submittedById)}</div>
                    <div><strong>Submitted At:</strong> ${v.submittedAt || '-'}</div>
                    <div><strong>Verifier:</strong> ${escapeHtml(v.verifyingActorName || 'Pending')}</div>
                    <div><strong>Verified At:</strong> ${v.verifiedAt || '-'}</div>
                </div>
                <div><strong>Resolution Summary:</strong> ${escapeHtml(v.resolutionSummary)}</div>
                ${v.failureReason ? `<div style="margin-top:6px;color:#ef4444;"><strong>Failure Reason:</strong> ${escapeHtml(v.failureReason)}</div>` : ''}
            `;
        }

        const checksBody = document.getElementById('table-verification-checks-body');
        if (checksBody) {
            const checks = v.checks || [];
            if (!checks.length) {
                checksBody.innerHTML = `<tr><td colspan="6" style="text-align:center;padding:12px;color:#94a3b8;">No verification checks recorded yet.</td></tr>`;
            } else {
                checksBody.innerHTML = checks.map(c => `
                    <tr>
                        <td><strong>${escapeHtml(c.checkType)}</strong></td>
                        <td>${escapeHtml(c.expectedCondition)}</td>
                        <td>${escapeHtml(c.observedCondition)}</td>
                        <td>
                            <span class="ticket-status-pill status-${c.checkResult === 'PASS' ? 'verified' : 'failed'}">
                                ${escapeHtml(c.checkResult)}
                            </span>
                        </td>
                        <td><span style="font-family:monospace;">${escapeHtml(c.sourceReference || '-')}</span></td>
                        <td>${escapeHtml(c.details || '-')}</td>
                    </tr>
                `).join('');
            }
        }

        const auditBox = document.getElementById('container-verif-audit-events');
        if (auditBox) {
            const events = await getCaseBillingAudits(v.billingCaseId).catch(() => []);
            if (!events.length) {
                auditBox.innerHTML = '<span style="color:#64748b;">No audit events logged for this case.</span>';
            } else {
                auditBox.innerHTML = events.map(e => `
                    <div style="padding:4px 0;border-bottom:1px solid #1e293b;">
                        <span style="color:#94a3b8;font-size:10px;">${e.createdAt || ''}</span>:
                        <strong>${escapeHtml(e.eventType)}</strong> — ${escapeHtml(e.actionSummary)} (${escapeHtml(e.actorName)})
                    </div>
                `).join('');
            }
        }
    } catch (err) {
        console.error('Failed to load verification details:', err);
    }
}

export async function loadConsolidatedAudits() {
    const eventType = document.getElementById('select-audit-event-type')?.value || null;
    const query = document.getElementById('input-audit-search')?.value || null;

    try {
        const res = await searchBillingAudits({
            eventType,
            query
        });
        allConsolidatedAudits = res.content || [];
        renderConsolidatedAuditsTable();
    } catch (err) {
        console.error('Failed to load consolidated audits:', err);
        const tbody = document.getElementById('table-consolidated-audits-body');
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:20px;color:#ef4444;">Failed to load audit history.</td></tr>`;
    }
}

export function renderConsolidatedAuditsTable() {
    const tbody = document.getElementById('table-consolidated-audits-body');
    if (!tbody) return;

    if (!allConsolidatedAudits.length) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:20px;color:#94a3b8;">No audit events found.</td></tr>`;
        return;
    }

    tbody.innerHTML = allConsolidatedAudits.map(a => `
        <tr>
            <td style="font-size:11px;color:#94a3b8;white-space:nowrap;">${a.createdAt || '-'}</td>
            <td><strong>${escapeHtml(a.eventType)}</strong></td>
            <td><span style="font-family:monospace;color:#cbd5e1;">${escapeHtml(a.caseReference || '-')}</span></td>
            <td>${escapeHtml(a.actorName || a.actorId)}</td>
            <td style="max-width:280px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" title="${escapeHtml(a.actionSummary)}">${escapeHtml(a.actionSummary)}</td>
            <td>
                ${a.fromStatus || a.toStatus ? `
                    <span style="font-size:11px;color:#94a3b8;">${escapeHtml(a.fromStatus || '-')}</span> &rarr;
                    <span style="font-size:11px;color:#38bdf8;">${escapeHtml(a.toStatus || '-')}</span>
                ` : '-'}
            </td>
            <td style="max-width:180px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-family:monospace;font-size:10px;color:#64748b;" title="${escapeHtml(a.metadataJson || '')}">
                ${escapeHtml(a.metadataJson || '-')}
            </td>
        </tr>
    `).join('');
}

export function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[m]));
}

export const billingController = {
    loadBillingQueue,
    renderTable,
    loadSubscriptionsWorkspace,
    loadAuditVerificationWorkspace,
    loadReports,
    loadVerificationsQueue,
    loadConsolidatedAudits,
    openVerificationDrawer
};

export default billingController;
