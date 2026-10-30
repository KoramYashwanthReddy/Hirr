/**
 * Super Admin Subscription Operations Console
 * Handles real-time monitoring, 360-degree investigations, and controlled auditable administrative actions.
 */
document.addEventListener('DOMContentLoaded', () => {
    const OperationsApi = window.OperationsApi || window.OperationsAPI;
    // Current Active State
    const state = {
        activeTab: 'tab-subscriptions',
        subSearch: '',
        subStatus: 'ALL',
        subType: 'ALL',
        paymentSearch: '',
        paymentStatus: 'ALL',
        paymentProvider: 'ALL',
        recoverySearch: '',
        recoveryStatus: 'ALL',
        pendingAction: null
    };

    // DOM Elements
    const elements = {
        // Freshness & Refresh
        freshness: document.getElementById('data-freshness-indicator'),
        btnRefreshAll: document.getElementById('btn-refresh-all'),

        // KPIs
        kpiActiveSubs: document.getElementById('kpi-active-subs'),
        kpiTotalSubs: document.getElementById('kpi-total-subs'),
        kpiGraceSubs: document.getElementById('kpi-grace-subs'),
        kpiPastDueSubs: document.getElementById('kpi-pastdue-subs'),
        kpiOpenRecovery: document.getElementById('kpi-open-recovery'),
        kpiPendingRetries: document.getElementById('kpi-pending-retries'),
        kpiUnknownPayments: document.getElementById('kpi-unknown-payments'),
        kpiFailedPayments: document.getElementById('kpi-failed-payments'),
        kpiOpenDiscrepancies: document.getElementById('kpi-open-discrepancies'),
        kpiResolvedDiscrepancies: document.getElementById('kpi-resolved-discrepancies'),
        kpiFailedWebhooks: document.getElementById('kpi-failed-webhooks'),
        kpiFailedJobs: document.getElementById('kpi-failed-jobs'),

        // Tables
        tbodySubs: document.getElementById('tbody-subscriptions'),
        tbodyPayments: document.getElementById('tbody-payments'),
        tbodyRecovery: document.getElementById('tbody-recovery'),
        tbodyInvoices: document.getElementById('tbody-invoices'),
        tbodyRefunds: document.getElementById('tbody-refunds'),
        tbodyReconciliation: document.getElementById('tbody-reconciliation'),
        tbodyWebhooks: document.getElementById('tbody-webhooks'),
        tbodyJobs: document.getElementById('tbody-jobs'),

        // Subscription Filters
        subSearchInput: document.getElementById('filter-sub-search'),
        subStatusSelect: document.getElementById('filter-sub-status'),
        subTypeSelect: document.getElementById('filter-sub-type'),

        // Payment Filters
        paymentSearchInput: document.getElementById('filter-payment-search'),
        paymentStatusSelect: document.getElementById('filter-payment-status'),
        paymentProviderSelect: document.getElementById('filter-payment-provider'),

        // Recovery Filters
        recoverySearchInput: document.getElementById('filter-recovery-search'),
        recoveryStatusSelect: document.getElementById('filter-recovery-status'),

        // Drawer
        modalSubDrawer: document.getElementById('modal-sub-drawer'),
        drawerSubTitle: document.getElementById('drawer-sub-title'),
        drawerSubRef: document.getElementById('drawer-sub-ref'),
        drawerContentBody: document.getElementById('drawer-content-body'),
        btnCloseDrawer: document.getElementById('btn-close-drawer'),

        // Action Modal
        modalActionConfirm: document.getElementById('modal-action-confirm'),
        actionModalTitle: document.getElementById('action-modal-title'),
        actionModalDesc: document.getElementById('action-modal-desc'),
        actionReasonInput: document.getElementById('action-reason-input'),
        actionConfirmCheckbox: document.getElementById('action-confirm-checkbox'),
        btnConfirmAction: document.getElementById('btn-confirm-action'),
        btnCancelAction: document.getElementById('btn-cancel-action')
    };

    // Initialize Page
    init();

    function init() {
        bindTabs();
        bindFilters();
        bindModals();
        loadOperationsOverview();
        loadTabContent(state.activeTab);
    }

    // Tab Navigation
    function bindTabs() {
        const tabBtns = document.querySelectorAll('.soc-tab-btn');
        tabBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                const targetTab = btn.getAttribute('data-tab');
                if (targetTab === state.activeTab) return;

                tabBtns.forEach(b => {
                    b.classList.remove('active');
                    b.setAttribute('aria-selected', 'false');
                });
                btn.classList.add('active');
                btn.setAttribute('aria-selected', 'true');

                document.querySelectorAll('.soc-tab-panel').forEach(panel => {
                    panel.classList.remove('active');
                });
                const targetPanel = document.getElementById(targetTab);
                if (targetPanel) targetPanel.classList.add('active');

                state.activeTab = targetTab;
                loadTabContent(targetTab);
            });
        });

        if (elements.btnRefreshAll) {
            elements.btnRefreshAll.addEventListener('click', () => {
                loadOperationsOverview();
                loadTabContent(state.activeTab);
            });
        }
    }

    // Filter Bindings
    function bindFilters() {
        let debounceTimer;
        const debounce = (func, delay = 350) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(func, delay);
        };

        // Subscriptions
        if (elements.subSearchInput) {
            elements.subSearchInput.addEventListener('input', () => {
                debounce(() => {
                    state.subSearch = elements.subSearchInput.value.trim();
                    loadSubscriptions();
                });
            });
        }
        if (elements.subStatusSelect) {
            elements.subStatusSelect.addEventListener('change', () => {
                state.subStatus = elements.subStatusSelect.value;
                loadSubscriptions();
            });
        }
        if (elements.subTypeSelect) {
            elements.subTypeSelect.addEventListener('change', () => {
                state.subType = elements.subTypeSelect.value;
                loadSubscriptions();
            });
        }

        // Payments
        if (elements.paymentSearchInput) {
            elements.paymentSearchInput.addEventListener('input', () => {
                debounce(() => {
                    state.paymentSearch = elements.paymentSearchInput.value.trim();
                    loadPayments();
                });
            });
        }
        if (elements.paymentStatusSelect) {
            elements.paymentStatusSelect.addEventListener('change', () => {
                state.paymentStatus = elements.paymentStatusSelect.value;
                loadPayments();
            });
        }
        if (elements.paymentProviderSelect) {
            elements.paymentProviderSelect.addEventListener('change', () => {
                state.paymentProvider = elements.paymentProviderSelect.value;
                loadPayments();
            });
        }

        // Recovery
        if (elements.recoverySearchInput) {
            elements.recoverySearchInput.addEventListener('input', () => {
                debounce(() => {
                    state.recoverySearch = elements.recoverySearchInput.value.trim();
                    loadRecovery();
                });
            });
        }
        if (elements.recoveryStatusSelect) {
            elements.recoveryStatusSelect.addEventListener('change', () => {
                state.recoveryStatus = elements.recoveryStatusSelect.value;
                loadRecovery();
            });
        }
    }

    // Modal Bindings
    function bindModals() {
        // Drawer Close
        if (elements.btnCloseDrawer) {
            elements.btnCloseDrawer.addEventListener('click', closeSubDrawer);
        }
        if (elements.modalSubDrawer) {
            elements.modalSubDrawer.addEventListener('click', (e) => {
                if (e.target === elements.modalSubDrawer) closeSubDrawer();
            });
        }

        // Action Modal
        if (elements.btnCancelAction) {
            elements.btnCancelAction.addEventListener('click', closeActionModal);
        }
        if (elements.actionConfirmCheckbox) {
            elements.actionConfirmCheckbox.addEventListener('change', (e) => {
                elements.btnConfirmAction.disabled = !e.target.checked;
            });
        }
        if (elements.btnConfirmAction) {
            elements.btnConfirmAction.addEventListener('click', executeConfirmedAction);
        }
    }

    function closeSubDrawer() {
        if (elements.modalSubDrawer) elements.modalSubDrawer.style.display = 'none';
    }

    function closeActionModal() {
        if (elements.modalActionConfirm) elements.modalActionConfirm.style.display = 'none';
        state.pendingAction = null;
        if (elements.actionReasonInput) elements.actionReasonInput.value = '';
        if (elements.actionConfirmCheckbox) elements.actionConfirmCheckbox.checked = false;
        if (elements.btnConfirmAction) elements.btnConfirmAction.disabled = true;
    }

    function promptActionModal(actionType, targetId, title, desc) {
        state.pendingAction = { actionType, targetId };
        if (elements.actionModalTitle) elements.actionModalTitle.textContent = title;
        if (elements.actionModalDesc) elements.actionModalDesc.textContent = desc;
        if (elements.actionReasonInput) elements.actionReasonInput.value = '';
        if (elements.actionConfirmCheckbox) elements.actionConfirmCheckbox.checked = false;
        if (elements.btnConfirmAction) elements.btnConfirmAction.disabled = true;
        if (elements.modalActionConfirm) elements.modalActionConfirm.style.display = 'flex';
    }

    async function executeConfirmedAction() {
        if (!state.pendingAction) return;

        const { actionType, targetId } = state.pendingAction;
        const reason = elements.actionReasonInput ? elements.actionReasonInput.value.trim() : '';
        const explicitConfirmation = elements.actionConfirmCheckbox ? elements.actionConfirmCheckbox.checked : false;

        elements.btnConfirmAction.disabled = true;
        elements.btnConfirmAction.textContent = 'Executing...';

        try {
            const res = await OperationsApi.executeAdminAction({
                actionType,
                targetIdentifier: String(targetId),
                reason: reason || 'Executed by Super Admin via Operations Console',
                explicitConfirmation: explicitConfirmation
            });

            alert(`Success: ${res.message || 'Action executed successfully'}`);
            closeActionModal();
            loadOperationsOverview();
            loadTabContent(state.activeTab);
        } catch (err) {
            alert(`Action Failed: ${err.message || 'Operation could not be completed'}`);
            if (elements.btnConfirmAction) {
                elements.btnConfirmAction.disabled = false;
                elements.btnConfirmAction.textContent = 'Execute Action';
            }
        }
    }

    // Data Loaders
    function loadTabContent(tabId) {
        switch (tabId) {
            case 'tab-subscriptions':
                loadSubscriptions();
                break;
            case 'tab-payments':
                loadPayments();
                break;
            case 'tab-recovery':
                loadRecovery();
                break;
            case 'tab-financial':
                loadFinancial();
                break;
            case 'tab-reconciliation':
                loadReconciliation();
                break;
            case 'tab-webhooks':
                loadWebhooks();
                break;
            case 'tab-jobs':
                loadJobs();
                break;
        }
    }

    async function loadOperationsOverview() {
        try {
            const data = await OperationsApi.getOverview();
            if (elements.kpiActiveSubs) elements.kpiActiveSubs.textContent = formatNum(data.activeSubscriptions);
            if (elements.kpiTotalSubs) elements.kpiTotalSubs.textContent = `${formatNum(data.totalSubscriptions)} total subscriptions`;
            if (elements.kpiGraceSubs) elements.kpiGraceSubs.textContent = formatNum(data.inGracePeriodSubscriptions);
            if (elements.kpiPastDueSubs) elements.kpiPastDueSubs.textContent = `${formatNum(data.pastDueSubscriptions)} past due`;
            if (elements.kpiOpenRecovery) elements.kpiOpenRecovery.textContent = formatNum(data.openRecoveryCases);
            if (elements.kpiPendingRetries) elements.kpiPendingRetries.textContent = `${formatNum(data.pendingRetryRecoveryCases)} scheduled retries`;
            if (elements.kpiUnknownPayments) elements.kpiUnknownPayments.textContent = formatNum(data.pendingVerificationTransactions);
            if (elements.kpiFailedPayments) elements.kpiFailedPayments.textContent = `${formatNum(data.failedTransactions)} failed`;
            if (elements.kpiOpenDiscrepancies) elements.kpiOpenDiscrepancies.textContent = formatNum(data.openDiscrepanciesCount);
            if (elements.kpiResolvedDiscrepancies) elements.kpiResolvedDiscrepancies.textContent = `${formatNum(data.resolvedDiscrepanciesCount)} resolved`;
            if (elements.kpiFailedWebhooks) elements.kpiFailedWebhooks.textContent = formatNum(data.failedWebhooksCount + data.deadLetterWebhooksCount);
            if (elements.kpiFailedJobs) elements.kpiFailedJobs.textContent = `${formatNum(data.failedBackgroundJobs)} failed jobs`;

            if (elements.freshness && data.dataFreshnessTimestamp) {
                elements.freshness.textContent = `Freshness: ${new Date(data.dataFreshnessTimestamp).toLocaleTimeString()}`;
            }
        } catch (err) {
            console.error('Failed to load operations overview:', err);
        }
    }

    // 1. Subscriptions
    async function loadSubscriptions() {
        if (!elements.tbodySubs) return;
        elements.tbodySubs.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading subscriptions...</td></tr>';

        try {
            const page = await OperationsApi.searchSubscriptions({
                search: state.subSearch,
                status: state.subStatus,
                subscriberType: state.subType
            });

            if (!page.content || page.content.length === 0) {
                elements.tbodySubs.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No subscriptions found matching filter.</td></tr>';
                return;
            }

            elements.tbodySubs.innerHTML = page.content.map(sub => `
                <tr>
                    <td>
                        <strong style="color: #fff;">${sub.subscriptionReference || ('SUB-' + sub.id)}</strong>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">ID: ${sub.id}</div>
                    </td>
                    <td>
                        <div>${escapeHtml(sub.billingAccountName || ('Account ' + sub.billingAccountId))}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${sub.subscriberType}</div>
                    </td>
                    <td>
                        <div>${escapeHtml(sub.planName || 'Tier')}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${sub.planTier || 'STANDARD'}</div>
                    </td>
                    <td>${renderStatusBadge(sub.status)}</td>
                    <td>
                        <div style="font-size: 0.8125rem;">${formatDate(sub.currentPeriodStart)} - ${formatDate(sub.currentPeriodEnd)}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${sub.billingInterval}</div>
                    </td>
                    <td>
                        <div>${formatDate(sub.nextBillingDate)}</div>
                        <div style="font-size: 0.75rem; color: ${sub.autoRenew ? '#10B981' : '#EF4444'};">${sub.autoRenew ? 'Auto-renew ON' : 'Manual'}</div>
                    </td>
                    <td>
                        ${sub.isPaymentRecoveryActive ? `<span class="soc-badge soc-badge-danger">DUNNING ACTIVE</span>` : `<span class="soc-badge soc-badge-success">HEALTHY</span>`}
                    </td>
                    <td>
                        <button type="button" class="soc-btn soc-btn-outline btn-sub-detail" data-id="${sub.id}" style="padding: 4px 10px; font-size: 0.75rem;">
                            Investigate &rarr;
                        </button>
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-sub-detail').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    openSubDrawer(id);
                });
            });

        } catch (err) {
            elements.tbodySubs.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load subscriptions: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // 360-Degree Subscription Investigation Drawer
    async function openSubDrawer(subId) {
        if (!elements.modalSubDrawer) return;
        elements.modalSubDrawer.style.display = 'flex';
        if (elements.drawerSubTitle) elements.drawerSubTitle.textContent = `Subscription #${subId} Investigation`;
        if (elements.drawerSubRef) elements.drawerSubRef.textContent = `Loading details...`;
        if (elements.drawerContentBody) elements.drawerContentBody.innerHTML = '<div style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Fetching authoritative domain state...</div>';

        try {
            const detail = await OperationsApi.getSubscriptionDetail(subId);
            const sub = detail.subscription;
            const acc = detail.billingAccount || {};
            const plan = detail.plan || {};
            const txs = detail.recentTransactions || [];
            const invoices = detail.recentInvoices || [];
            const recCases = detail.recoveryCases || [];
            const discrepancies = detail.reconciliationDiscrepancies || [];

            if (elements.drawerSubRef) elements.drawerSubRef.textContent = sub.subscriptionReference || `SUB-${sub.id}`;

            elements.drawerContentBody.innerHTML = `
                <!-- Overview Section -->
                <div class="soc-drawer-section">
                    <h4>Authoritative Subscription State</h4>
                    <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; font-size: 0.8125rem;">
                        <div><strong style="color: var(--soc-text-muted);">Lifecycle Status:</strong> ${renderStatusBadge(sub.status)}</div>
                        <div><strong style="color: var(--soc-text-muted);">Subscriber Type:</strong> ${sub.subscriberType}</div>
                        <div><strong style="color: var(--soc-text-muted);">Current Period:</strong> ${formatDate(sub.currentPeriodStart)} - ${formatDate(sub.currentPeriodEnd)}</div>
                        <div><strong style="color: var(--soc-text-muted);">Next Renewal:</strong> ${formatDate(sub.nextBillingDate)} (${sub.autoRenew ? 'Auto-renew' : 'Manual'})</div>
                        <div><strong style="color: var(--soc-text-muted);">In Grace Period:</strong> ${sub.inGracePeriod ? `<span style="color: #F59E0B;">YES (Until ${formatDate(sub.gracePeriodEndDate)})</span>` : 'NO'}</div>
                        <div><strong style="color: var(--soc-text-muted);">Recovery Case:</strong> ${sub.isPaymentRecoveryActive ? `<span style="color: #EF4444;">ACTIVE (${sub.recoveryCaseRef})</span>` : 'NONE'}</div>
                    </div>
                </div>

                <!-- Billing Account & Plan -->
                <div class="soc-drawer-section">
                    <h4>Billing Account &amp; Plan Context</h4>
                    <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; font-size: 0.8125rem;">
                        <div><strong style="color: var(--soc-text-muted);">Account Name:</strong> ${escapeHtml(acc.billingName || 'N/A')}</div>
                        <div><strong style="color: var(--soc-text-muted);">Billing Email:</strong> ${escapeHtml(acc.billingEmail || 'N/A')}</div>
                        <div><strong style="color: var(--soc-text-muted);">Account Type:</strong> ${acc.accountType || 'INDIVIDUAL'}</div>
                        <div><strong style="color: var(--soc-text-muted);">Currency:</strong> ${acc.currency || 'INR'}</div>
                        <div><strong style="color: var(--soc-text-muted);">Plan Name:</strong> ${escapeHtml(plan.name || sub.planName || 'N/A')}</div>
                        <div><strong style="color: var(--soc-text-muted);">Plan Code:</strong> ${escapeHtml(plan.code || sub.planCode || 'N/A')}</div>
                    </div>
                </div>

                <!-- Recent Transactions -->
                <div class="soc-drawer-section">
                    <h4>Recent Payment Transactions (${txs.length})</h4>
                    ${txs.length === 0 ? '<p style="color: var(--soc-text-muted); font-size: 0.8125rem;">No payment transactions recorded.</p>' : `
                        <table class="soc-table" style="font-size: 0.75rem;">
                            <thead>
                                <tr>
                                    <th>Tx No</th>
                                    <th>Amount</th>
                                    <th>Status</th>
                                    <th>Provider</th>
                                    <th>Attempted At</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${txs.map(t => `
                                    <tr>
                                        <td>${t.transactionNo}</td>
                                        <td>${t.currency} ${formatAmount(t.amount)}</td>
                                        <td>${renderStatusBadge(t.status)}</td>
                                        <td>${t.provider}</td>
                                        <td>${formatDate(t.createdAt)}</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    `}
                </div>

                <!-- Invoices -->
                <div class="soc-drawer-section">
                    <h4>Immutable Invoices (${invoices.length})</h4>
                    ${invoices.length === 0 ? '<p style="color: var(--soc-text-muted); font-size: 0.8125rem;">No invoices generated.</p>' : `
                        <table class="soc-table" style="font-size: 0.75rem;">
                            <thead>
                                <tr>
                                    <th>Invoice No</th>
                                    <th>Total Amount</th>
                                    <th>Status</th>
                                    <th>Issue Date</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${invoices.map(inv => `
                                    <tr>
                                        <td>${inv.invoiceNumber}</td>
                                        <td>${inv.currency} ${formatAmount(inv.totalAmount)}</td>
                                        <td>${renderStatusBadge(inv.status)}</td>
                                        <td>${formatDate(inv.createdAt)}</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    `}
                </div>

                <!-- Recovery Cases -->
                <div class="soc-drawer-section">
                    <h4>Dunning Recovery Cases (${recCases.length})</h4>
                    ${recCases.length === 0 ? '<p style="color: var(--soc-text-muted); font-size: 0.8125rem;">No payment recovery cases encountered.</p>' : `
                        <table class="soc-table" style="font-size: 0.75rem;">
                            <thead>
                                <tr>
                                    <th>Case Ref</th>
                                    <th>Category</th>
                                    <th>Status</th>
                                    <th>Attempts</th>
                                    <th>Action</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${recCases.map(rc => `
                                    <tr>
                                        <td>${rc.recoveryCaseRef}</td>
                                        <td>${rc.failureCategory}</td>
                                        <td>${renderStatusBadge(rc.status)}</td>
                                        <td>${rc.attemptCount} / ${rc.maxAttempts}</td>
                                        <td>
                                            ${rc.eligibleForManualRetry ? `
                                                <button type="button" class="soc-btn soc-btn-outline btn-inline-retry" data-id="${rc.id}" style="padding: 2px 6px; font-size: 0.75rem;">Retry Now</button>
                                            ` : `<span style="color: var(--soc-text-muted); font-size: 0.75rem;">Ineligible</span>`}
                                        </td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    `}
                </div>

                <!-- Discrepancies -->
                <div class="soc-drawer-section">
                    <h4>Reconciliation Discrepancies (${discrepancies.length})</h4>
                    ${discrepancies.length === 0 ? '<p style="color: var(--soc-text-muted); font-size: 0.8125rem;">No reconciliation discrepancies detected.</p>' : `
                        <table class="soc-table" style="font-size: 0.75rem;">
                            <thead>
                                <tr>
                                    <th>Metric</th>
                                    <th>Type</th>
                                    <th>Difference</th>
                                    <th>Status</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${discrepancies.map(d => `
                                    <tr>
                                        <td>${escapeHtml(d.metricKey)}</td>
                                        <td>${d.discrepancyType}</td>
                                        <td>${d.discrepancyDifference}</td>
                                        <td>${renderStatusBadge(d.status)}</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    `}
                </div>
            `;

            document.querySelectorAll('.btn-inline-retry').forEach(btn => {
                btn.addEventListener('click', () => {
                    const caseId = btn.getAttribute('data-id');
                    promptActionModal('RETRY_RECOVERY_CASE', caseId, 'Confirm Recovery Retry', `Execute canonical recovery retry for case #${caseId}? Idempotency and retry limits are strictly enforced.`);
                });
            });

        } catch (err) {
            elements.drawerContentBody.innerHTML = `<div style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load detail: ${escapeHtml(err.message)}</div>`;
        }
    }

    // 2. Payments
    async function loadPayments() {
        if (!elements.tbodyPayments) return;
        elements.tbodyPayments.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading payment transactions...</td></tr>';

        try {
            const page = await OperationsApi.searchPayments({
                search: state.paymentSearch,
                status: state.paymentStatus,
                provider: state.paymentProvider
            });

            if (!page.content || page.content.length === 0) {
                elements.tbodyPayments.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No payment transactions found.</td></tr>';
                return;
            }

            elements.tbodyPayments.innerHTML = page.content.map(tx => `
                <tr style="${tx.isUnknownOutcome ? 'background: rgba(139, 92, 246, 0.05);' : ''}">
                    <td>
                        <strong style="color: #fff;">${escapeHtml(tx.transactionNo)}</strong>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">Tx ID: ${tx.id}</div>
                    </td>
                    <td>
                        <div>${escapeHtml(tx.customerName || 'Customer')}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${escapeHtml(tx.customerEmail || '')}</div>
                    </td>
                    <td>
                        <strong style="color: #fff;">${tx.currency} ${formatAmount(tx.amount)}</strong>
                    </td>
                    <td>
                        ${renderStatusBadge(tx.status)}
                        ${tx.isUnknownOutcome ? '<div style="font-size: 0.75rem; color: #8B5CF6; font-weight: 600;">UNKNOWN OUTCOME</div>' : ''}
                    </td>
                    <td>
                        <div style="font-family: monospace; font-size: 0.75rem;">${escapeHtml(tx.providerOrderId || 'N/A')}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${tx.provider}</div>
                    </td>
                    <td>
                        <div>${tx.verificationOutcome || (tx.isReconciled ? 'VERIFIED' : 'PENDING')}</div>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${tx.verificationMethod || 'PROVIDER_API'}</div>
                    </td>
                    <td>
                        <div>${formatDate(tx.createdAt)}</div>
                    </td>
                    <td>
                        <button type="button" class="soc-btn soc-btn-outline btn-verify-payment" data-id="${tx.id}" style="padding: 4px 10px; font-size: 0.75rem;">
                            Recheck Status
                        </button>
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-verify-payment').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    promptActionModal('VERIFY_PAYMENT_STATUS', id, 'Recheck Payment Status with Provider', `Query payment gateway API for Transaction #${id} to refresh authoritative verification status. Does not create duplicate charges.`);
                });
            });

        } catch (err) {
            elements.tbodyPayments.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load payments: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // 3. Recovery Queue
    async function loadRecovery() {
        if (!elements.tbodyRecovery) return;
        elements.tbodyRecovery.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading recovery cases...</td></tr>';

        try {
            const page = await OperationsApi.searchRecoveryCases({
                search: state.recoverySearch,
                status: state.recoveryStatus
            });

            if (!page.content || page.content.length === 0) {
                elements.tbodyRecovery.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No payment recovery cases found.</td></tr>';
                return;
            }

            elements.tbodyRecovery.innerHTML = page.content.map(c => `
                <tr>
                    <td>
                        <strong style="color: #fff;">${escapeHtml(c.recoveryCaseRef)}</strong>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">Case ID: ${c.id}</div>
                    </td>
                    <td>
                        <a href="javascript:void(0)" class="soc-btn-link btn-view-sub" data-sub-id="${c.subscriptionId}">SUB-${c.subscriptionId}</a>
                    </td>
                    <td>
                        <span class="soc-badge soc-badge-danger">${c.failureCategory}</span>
                    </td>
                    <td>
                        <strong>${c.attemptCount}</strong> / ${c.maxAttempts}
                    </td>
                    <td>
                        <div>${formatDate(c.nextRetryAt)}</div>
                    </td>
                    <td>
                        ${c.inGracePeriod ? `<span style="color: #F59E0B; font-weight: 600;">ACTIVE (Ends ${formatDate(c.gracePeriodEndDate)})</span>` : `<span>Ended / None</span>`}
                    </td>
                    <td>
                        <strong style="color: #fff;">${c.currency} ${formatAmount(c.outstandingAmount)}</strong>
                    </td>
                    <td>
                        ${c.eligibleForManualRetry ? `
                            <button type="button" class="soc-btn soc-btn-outline btn-retry-recovery" data-id="${c.id}" style="padding: 4px 10px; font-size: 0.75rem;">
                                Admin Retry
                            </button>
                        ` : `<span style="color: var(--soc-text-muted); font-size: 0.75rem;">Exhausted / Ineligible</span>`}
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-view-sub').forEach(a => {
                a.addEventListener('click', () => {
                    const subId = a.getAttribute('data-sub-id');
                    openSubDrawer(subId);
                });
            });

            document.querySelectorAll('.btn-retry-recovery').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    promptActionModal('RETRY_RECOVERY_CASE', id, 'Confirm Payment Recovery Retry', `Trigger canonical dunning retry for Recovery Case #${id}. Safe and auditable.`);
                });
            });

        } catch (err) {
            elements.tbodyRecovery.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load recovery cases: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // 4. Financial (Invoices & Refunds)
    async function loadFinancial() {
        if (elements.tbodyInvoices) {
            elements.tbodyInvoices.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading invoices...</td></tr>';
            try {
                const invPage = await OperationsApi.searchInvoices();
                if (!invPage.content || invPage.content.length === 0) {
                    elements.tbodyInvoices.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No invoices found.</td></tr>';
                } else {
                    elements.tbodyInvoices.innerHTML = invPage.content.map(inv => `
                        <tr>
                            <td>
                                <strong style="color: #fff;">${escapeHtml(inv.invoiceNumber)}</strong>
                                <div style="font-size: 0.75rem; color: var(--soc-text-muted);">ID: ${inv.id}</div>
                            </td>
                            <td>${escapeHtml(inv.billingName || 'Customer')}</td>
                            <td><strong style="color: #fff;">${inv.currency} ${formatAmount(inv.totalAmount)}</strong></td>
                            <td>${renderStatusBadge(inv.status)}</td>
                            <td>${inv.billingEvent || 'RENEWAL'}</td>
                            <td>${formatDate(inv.createdAt)}</td>
                            <td>
                                <a href="/api/super-admin/billing/invoices/${inv.id}/pdf" target="_blank" class="soc-btn soc-btn-outline" style="padding: 2px 8px; font-size: 0.75rem;">View PDF</a>
                            </td>
                        </tr>
                    `).join('');
                }
            } catch (err) {
                elements.tbodyInvoices.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 2rem; color: #EF4444;">Error loading invoices: ${escapeHtml(err.message)}</td></tr>`;
            }
        }

        if (elements.tbodyRefunds) {
            elements.tbodyRefunds.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading refunds...</td></tr>';
            try {
                const refPage = await OperationsApi.searchRefunds();
                if (!refPage.content || refPage.content.length === 0) {
                    elements.tbodyRefunds.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No refunds recorded.</td></tr>';
                } else {
                    elements.tbodyRefunds.innerHTML = refPage.content.map(r => `
                        <tr>
                            <td>
                                <strong style="color: #fff;">${escapeHtml(r.refundNumber || ('REF-' + r.id))}</strong>
                            </td>
                            <td>${r.paymentTransactionId ? `Tx #${r.paymentTransactionId}` : 'N/A'}</td>
                            <td><strong style="color: #fff;">${r.currency} ${formatAmount(r.amount)}</strong></td>
                            <td>${renderStatusBadge(r.status)}</td>
                            <td>${escapeHtml(r.requestedBy || 'Admin')}</td>
                            <td>${formatDate(r.createdAt)}</td>
                            <td style="font-size: 0.75rem; color: var(--soc-text-muted);">${escapeHtml(r.reason || 'Customer requested')}</td>
                        </tr>
                    `).join('');
                }
            } catch (err) {
                elements.tbodyRefunds.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 2rem; color: #EF4444;">Error loading refunds: ${escapeHtml(err.message)}</td></tr>`;
            }
        }
    }

    // 5. Reconciliation
    async function loadReconciliation() {
        if (!elements.tbodyReconciliation) return;
        elements.tbodyReconciliation.innerHTML = '<tr><td colspan="9" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading reconciliation logs...</td></tr>';

        try {
            const page = await OperationsApi.searchReconciliation();
            if (!page.content || page.content.length === 0) {
                elements.tbodyReconciliation.innerHTML = '<tr><td colspan="9" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No reconciliation discrepancies detected. System is completely consistent.</td></tr>';
                return;
            }

            elements.tbodyReconciliation.innerHTML = page.content.map(d => `
                <tr>
                    <td>${d.id}</td>
                    <td>Account #${d.billingAccountId}</td>
                    <td><strong>${escapeHtml(d.metricKey)}</strong></td>
                    <td><span class="soc-badge soc-badge-warning">${d.discrepancyType}</span></td>
                    <td>${d.expectedCount} vs ${d.actualCount}</td>
                    <td style="color: #EF4444; font-weight: 600;">${d.discrepancyDifference}</td>
                    <td>${formatDate(d.detectedAt || d.createdAt)}</td>
                    <td>${renderStatusBadge(d.status)}</td>
                    <td>
                        ${d.status !== 'RESOLVED' ? `
                            <button type="button" class="soc-btn soc-btn-outline btn-resolve-reconciliation" data-id="${d.id}" style="padding: 4px 10px; font-size: 0.75rem;">
                                Resolve
                            </button>
                        ` : `<span style="color: #10B981; font-size: 0.75rem;">Resolved</span>`}
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-resolve-reconciliation').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    promptActionModal('RESOLVE_RECONCILIATION_DISCREPANCY', id, 'Resolve Reconciliation Discrepancy', `Mark discrepancy #${id} resolved after verified correction in the canonical ledger.`);
                });
            });

        } catch (err) {
            elements.tbodyReconciliation.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load reconciliation logs: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // 6. Webhooks
    async function loadWebhooks() {
        if (!elements.tbodyWebhooks) return;
        elements.tbodyWebhooks.innerHTML = '<tr><td colspan="9" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading webhook events...</td></tr>';

        try {
            const page = await OperationsApi.searchWebhooks();
            if (!page.content || page.content.length === 0) {
                elements.tbodyWebhooks.innerHTML = '<tr><td colspan="9" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No webhook events recorded.</td></tr>';
                return;
            }

            elements.tbodyWebhooks.innerHTML = page.content.map(w => `
                <tr>
                    <td>
                        <strong style="color: #fff;">${escapeHtml(w.eventId)}</strong>
                    </td>
                    <td>${w.provider}</td>
                    <td style="font-family: monospace; font-size: 0.75rem;">${escapeHtml(w.providerEventId)}</td>
                    <td><span class="soc-badge soc-badge-info">${escapeHtml(w.eventType)}</span></td>
                    <td>${renderStatusBadge(w.status)}</td>
                    <td>${w.signatureValid ? '<span style="color: #10B981;">Valid</span>' : '<span style="color: #EF4444;">Invalid</span>'}</td>
                    <td>${w.attemptCount} / ${w.maxAttempts}</td>
                    <td>${formatDate(w.createdAt)}</td>
                    <td>
                        ${w.canReplay ? `
                            <button type="button" class="soc-btn soc-btn-outline btn-replay-webhook" data-id="${w.eventId}" style="padding: 4px 10px; font-size: 0.75rem;">
                                Replay Event
                            </button>
                        ` : `<span style="color: var(--soc-text-muted); font-size: 0.75rem;">Processed</span>`}
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-replay-webhook').forEach(btn => {
                btn.addEventListener('click', () => {
                    const eventId = btn.getAttribute('data-id');
                    promptActionModal('REPLAY_WEBHOOK', eventId, 'Confirm Webhook Event Replay', `Re-queue webhook event ${eventId} for idempotent processing through existing verification controls.`);
                });
            });

        } catch (err) {
            elements.tbodyWebhooks.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load webhook events: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // 7. Background Jobs
    async function loadJobs() {
        if (!elements.tbodyJobs) return;
        elements.tbodyJobs.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">Loading background jobs...</td></tr>';

        try {
            const page = await OperationsApi.searchJobs();
            if (!page.content || page.content.length === 0) {
                elements.tbodyJobs.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2rem; color: var(--soc-text-muted);">No background jobs found.</td></tr>';
                return;
            }

            elements.tbodyJobs.innerHTML = page.content.map(j => `
                <tr>
                    <td>
                        <strong style="color: #fff;">${escapeHtml(j.jobId)}</strong>
                    </td>
                    <td>
                        <strong>${escapeHtml(j.jobType)}</strong>
                        <div style="font-size: 0.75rem; color: var(--soc-text-muted);">${escapeHtml(j.jobName || '')}</div>
                    </td>
                    <td>Priority ${j.priority}</td>
                    <td>${renderStatusBadge(j.status)}</td>
                    <td>${j.attemptCount} / ${j.maxAttempts}</td>
                    <td>${formatDate(j.nextAttemptAt || j.scheduledAt)}</td>
                    <td style="font-size: 0.75rem; color: #EF4444; max-width: 200px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                        ${escapeHtml(j.failureReason || 'None')}
                    </td>
                    <td>
                        ${j.canRetry ? `
                            <button type="button" class="soc-btn soc-btn-outline btn-retry-job" data-id="${j.jobId}" style="padding: 4px 10px; font-size: 0.75rem;">
                                Retry Job
                            </button>
                        ` : `<span style="color: var(--soc-text-muted); font-size: 0.75rem;">Active / Done</span>`}
                    </td>
                </tr>
            `).join('');

            document.querySelectorAll('.btn-retry-job').forEach(btn => {
                btn.addEventListener('click', () => {
                    const jobId = btn.getAttribute('data-id');
                    promptActionModal('RETRY_BACKGROUND_JOB', jobId, 'Confirm Background Job Retry', `Trigger immediate retry for background job ${jobId} via canonical job scheduler.`);
                });
            });

        } catch (err) {
            elements.tbodyJobs.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 2rem; color: #EF4444;">Failed to load background jobs: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Helpers
    function renderStatusBadge(status) {
        if (!status) return '<span class="soc-badge soc-badge-neutral">UNKNOWN</span>';
        const s = status.toUpperCase();

        if (s.includes('ACTIVE') || s.includes('SUCCEED') || s.includes('RESOLVED') || s.includes('PROCESSED')) {
            return `<span class="soc-badge soc-badge-success">${s}</span>`;
        }
        if (s.includes('GRACE') || s.includes('PENDING') || s.includes('TRIAL') || s.includes('SCHEDULED') || s.includes('ACCEPTED')) {
            return `<span class="soc-badge soc-badge-warning">${s}</span>`;
        }
        if (s.includes('FAIL') || s.includes('CANCEL') || s.includes('EXPIRE') || s.includes('DEAD') || s.includes('EXHAUST') || s.includes('PAST_DUE')) {
            return `<span class="soc-badge soc-badge-danger">${s}</span>`;
        }
        return `<span class="soc-badge soc-badge-neutral">${s}</span>`;
    }

    function formatDate(val) {
        if (!val) return '—';
        try {
            const d = new Date(val);
            if (isNaN(d.getTime())) return val;
            return d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
        } catch (_) {
            return val;
        }
    }

    function formatAmount(val) {
        if (val === null || val === undefined) return '0.00';
        return Number(val).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatNum(val) {
        if (val === null || val === undefined) return '0';
        return Number(val).toLocaleString();
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }
});
