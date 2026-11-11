/**
 * Super Admin Referral Dispute Resolution & Authorized Credit Adjustment Controller (Module 87).
 */
(function () {
    'use strict';

    let currentDisputes = [];
    let currentDispute = null;
    let currentPage = 0;
    const pageSize = 15;
    let totalPages = 0;
    let pendingAdjustmentToExecute = null;

    // DOM Elements
    const elements = {
        refreshBtn: document.getElementById('btn-refresh-disputes'),
        searchInput: document.getElementById('filter-search'),
        statusSelect: document.getElementById('filter-status'),
        categorySelect: document.getElementById('filter-category'),
        applyFiltersBtn: document.getElementById('btn-apply-filters'),
        clearFiltersBtn: document.getElementById('btn-clear-filters'),
        tableBody: document.getElementById('disputes-tbody'),
        prevPageBtn: document.getElementById('btn-prev-page'),
        nextPageBtn: document.getElementById('btn-next-page'),
        paginationInfo: document.getElementById('pagination-info'),

        // Metrics
        metricTotal: document.getElementById('metric-total-disputes'),
        metricUnderReview: document.getElementById('metric-under-review'),
        metricAwaitingInfo: document.getElementById('metric-awaiting-info'),
        metricResolved: document.getElementById('metric-resolved'),
        metricPendingAdj: document.getElementById('metric-pending-adjustments'),
        metricTotalAdjusted: document.getElementById('metric-total-adjusted'),

        // Drawer
        drawer: document.getElementById('dispute-drawer'),
        drawerOverlay: document.getElementById('drawer-overlay'),
        closeDrawerBtn: document.getElementById('btn-close-drawer'),
        drawerRef: document.getElementById('drawer-dispute-ref'),
        drawerStatusBadge: document.getElementById('drawer-status-badge'),
        drawerCategoryBadge: document.getElementById('drawer-category-badge'),

        // Detail elements
        detailSubmitter: document.getElementById('detail-submitter'),
        detailCreatedAt: document.getElementById('detail-created-at'),
        detailExpectedCredits: document.getElementById('detail-expected-credits'),
        detailActualCredits: document.getElementById('detail-actual-credits'),
        detailReason: document.getElementById('detail-reason'),
        detailAssigned: document.getElementById('detail-assigned'),
        detailOutcome: document.getElementById('detail-outcome'),
        detailRationale: document.getElementById('detail-rationale'),

        // Evidence elements
        evCandidate: document.getElementById('ev-candidate'),
        evCampaignJob: document.getElementById('ev-campaign-job'),
        evLifecycleStatus: document.getElementById('ev-lifecycle-status'),
        evEligibilityStatus: document.getElementById('ev-eligibility-status'),
        evAwardRef: document.getElementById('ev-award-ref'),
        evAwardQty: document.getElementById('ev-award-qty'),
        evWalletAvailable: document.getElementById('ev-wallet-available'),
        evWalletPendingReserved: document.getElementById('ev-wallet-pending-reserved'),
        evLedgerTxList: document.getElementById('ev-ledger-tx-list'),

        // Timeline & inquiries
        timelineItems: document.getElementById('dispute-timeline-items'),
        inquiryText: document.getElementById('inquiry-message-text'),
        sendInfoRequestBtn: document.getElementById('btn-send-info-request'),

        // Adjustments tab
        adjustmentsList: document.getElementById('adjustments-list'),
        openRequestAdjustmentBtn: document.getElementById('btn-open-request-adjustment'),

        // Action Buttons
        actionAssignBtn: document.getElementById('btn-action-assign'),
        actionEscalateBtn: document.getElementById('btn-action-escalate'),
        actionRejectBtn: document.getElementById('btn-action-reject'),
        actionResolveBtn: document.getElementById('btn-action-resolve'),
        actionCloseBtn: document.getElementById('btn-action-close'),
        actionReopenBtn: document.getElementById('btn-action-reopen'),

        // Resolve Modal
        modalResolve: document.getElementById('modal-resolve'),
        resolveOutcome: document.getElementById('resolve-outcome'),
        resolveRationale: document.getElementById('resolve-rationale'),
        resolveAdjRequired: document.getElementById('resolve-adj-required'),
        resolveAdjFields: document.getElementById('resolve-adj-fields'),
        resolveAdjType: document.getElementById('resolve-adj-type'),
        resolveAdjDelta: document.getElementById('resolve-adj-delta'),
        confirmResolveBtn: document.getElementById('btn-confirm-resolve'),

        // Execute Adjustment Modal
        modalExecuteAdjustment: document.getElementById('modal-execute-adjustment'),
        execAdjRef: document.getElementById('exec-adj-ref'),
        execAdjWallet: document.getElementById('exec-adj-wallet'),
        execAdjOperation: document.getElementById('exec-adj-operation'),
        execAdjDelta: document.getElementById('exec-adj-delta'),
        execIdempotencyKey: document.getElementById('exec-idempotency-key'),
        execResultArea: document.getElementById('exec-result-area'),
        execResultTxRef: document.getElementById('exec-result-tx-ref'),
        confirmExecuteAdjBtn: document.getElementById('btn-confirm-execute-adjustment')
    };

    async function init() {
        bindEvents();
        await loadMetrics();
        await loadDisputes(0);
    }

    function bindEvents() {
        if (elements.refreshBtn) {
            elements.refreshBtn.addEventListener('click', () => {
                loadMetrics();
                loadDisputes(currentPage);
            });
        }

        if (elements.applyFiltersBtn) {
            elements.applyFiltersBtn.addEventListener('click', () => loadDisputes(0));
        }

        if (elements.clearFiltersBtn) {
            elements.clearFiltersBtn.addEventListener('click', () => {
                if (elements.searchInput) elements.searchInput.value = '';
                if (elements.statusSelect) elements.statusSelect.value = '';
                if (elements.categorySelect) elements.categorySelect.value = '';
                loadDisputes(0);
            });
        }

        if (elements.prevPageBtn) {
            elements.prevPageBtn.addEventListener('click', () => {
                if (currentPage > 0) loadDisputes(currentPage - 1);
            });
        }

        if (elements.nextPageBtn) {
            elements.nextPageBtn.addEventListener('click', () => {
                if (currentPage < totalPages - 1) loadDisputes(currentPage + 1);
            });
        }

        // Drawer
        if (elements.closeDrawerBtn) {
            elements.closeDrawerBtn.addEventListener('click', closeDrawer);
        }
        if (elements.drawerOverlay) {
            elements.drawerOverlay.addEventListener('click', closeDrawer);
        }

        // Tabs
        document.querySelectorAll('.sa-tab-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const tabId = btn.getAttribute('data-tab');
                switchTab(tabId);
            });
        });

        // Modals close
        document.querySelectorAll('.modal-close').forEach(btn => {
            btn.addEventListener('click', () => {
                if (elements.modalResolve) elements.modalResolve.classList.remove('open');
                if (elements.modalExecuteAdjustment) elements.modalExecuteAdjustment.classList.remove('open');
            });
        });

        // Resolve toggle adjustment fields
        if (elements.resolveAdjRequired) {
            elements.resolveAdjRequired.addEventListener('change', (e) => {
                if (elements.resolveAdjFields) {
                    elements.resolveAdjFields.style.display = e.target.checked ? 'block' : 'none';
                }
            });
        }

        // Drawer Action buttons
        if (elements.actionResolveBtn) {
            elements.actionResolveBtn.addEventListener('click', () => {
                if (elements.modalResolve) elements.modalResolve.classList.add('open');
            });
        }

        if (elements.confirmResolveBtn) {
            elements.confirmResolveBtn.addEventListener('click', handleResolveDispute);
        }

        if (elements.actionEscalateBtn) {
            elements.actionEscalateBtn.addEventListener('click', handleEscalateDispute);
        }

        if (elements.actionRejectBtn) {
            elements.actionRejectBtn.addEventListener('click', handleRejectDispute);
        }

        if (elements.actionCloseBtn) {
            elements.actionCloseBtn.addEventListener('click', handleCloseDispute);
        }

        if (elements.actionReopenBtn) {
            elements.actionReopenBtn.addEventListener('click', handleReopenDispute);
        }

        if (elements.sendInfoRequestBtn) {
            elements.sendInfoRequestBtn.addEventListener('click', handleSendInfoRequest);
        }

        if (elements.confirmExecuteAdjBtn) {
            elements.confirmExecuteAdjBtn.addEventListener('click', handleExecuteAdjustment);
        }
    }

    async function loadMetrics() {
        try {
            const resp = await window.ReferralDisputesApi.getMetrics();
            if (resp && resp.data) {
                const m = resp.data;
                if (elements.metricTotal) elements.metricTotal.textContent = m.totalDisputes || 0;
                if (elements.metricUnderReview) elements.metricUnderReview.textContent = m.underReviewCount || 0;
                if (elements.metricAwaitingInfo) elements.metricAwaitingInfo.textContent = m.awaitingInfoCount || 0;
                if (elements.metricResolved) elements.metricResolved.textContent = m.resolvedCount || 0;
                if (elements.metricPendingAdj) elements.metricPendingAdj.textContent = m.pendingAdjustmentsCount || 0;
                if (elements.metricTotalAdjusted) elements.metricTotalAdjusted.textContent = (m.totalAdjustedCredits || 0).toLocaleString();
            }
        } catch (err) {
            console.error('Failed to load dispute metrics:', err);
        }
    }

    async function loadDisputes(page = 0) {
        if (!elements.tableBody) return;
        elements.tableBody.innerHTML = `
            <tr>
                <td colspan="9" style="text-align: center; color: #64748B; padding: 32px;">
                    Loading disputes queue...
                </td>
            </tr>
        `;

        try {
            const params = {
                page,
                size: pageSize,
                query: elements.searchInput ? elements.searchInput.value.trim() : '',
                status: elements.statusSelect ? elements.statusSelect.value : '',
                category: elements.categorySelect ? elements.categorySelect.value : ''
            };

            const resp = await window.ReferralDisputesApi.searchQueue(params);
            if (!resp || !resp.data) {
                renderEmptyTable('No response received from dispute service.');
                return;
            }

            const pageData = resp.data;
            currentDisputes = pageData.content || [];
            currentPage = pageData.number || 0;
            totalPages = pageData.totalPages || 0;

            renderTable(currentDisputes);
            updatePagination(pageData);
        } catch (err) {
            renderEmptyTable('Failed to load disputes: ' + err.message);
        }
    }

    function renderTable(disputes) {
        if (!disputes || disputes.length === 0) {
            renderEmptyTable('No referral disputes found matching your criteria.');
            return;
        }

        elements.tableBody.innerHTML = disputes.map(d => {
            const statusClass = `badge-status-${d.status}`;
            const adjBadge = d.adjustmentRequired
                ? `<span class="sa-badge" style="background:#EFF6FF; color:#1E40AF; border:1px solid #BFDBFE;">${d.adjustmentStatus || 'REQUIRED'}</span>`
                : '<span style="color:#94A3B8; font-size:0.75rem;">None</span>';

            return `
                <tr>
                    <td>
                        <strong style="color: #2563EB; font-family: monospace;">${escapeHtml(d.disputeReference)}</strong>
                    </td>
                    <td>
                        <span style="font-weight: 500;">${escapeHtml(formatCategory(d.disputeCategory))}</span>
                    </td>
                    <td>
                        <span class="sa-badge ${statusClass}">${escapeHtml(d.status)}</span>
                    </td>
                    <td>
                        <div><strong>#${d.referralSubmissionId}</strong></div>
                        <div style="font-size: 0.75rem; color: #64748B;">${escapeHtml(d.companyName || 'Company #' + d.companyId)}</div>
                    </td>
                    <td>
                        <div>User #${d.submitterUserId}</div>
                        <div style="font-size: 0.75rem; color: #64748B;">${escapeHtml(d.submitterEmail || '')}</div>
                    </td>
                    <td>
                        ${d.assignedToEmail ? `<span style="font-size:0.8125rem;">${escapeHtml(d.assignedToEmail)}</span>` : '<span style="color:#94A3B8; font-size:0.75rem;">Unassigned</span>'}
                    </td>
                    <td>
                        <span style="font-size: 0.8125rem; color: #64748B;">${d.ageInDays || 0}d</span>
                    </td>
                    <td>
                        ${adjBadge}
                    </td>
                    <td>
                        <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm btn-view-dispute" data-ref="${d.disputeReference}">
                            View
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        // Bind view buttons
        document.querySelectorAll('.btn-view-dispute').forEach(btn => {
            btn.addEventListener('click', () => {
                const ref = btn.getAttribute('data-ref');
                openDisputeDrawer(ref);
            });
        });
    }

    function renderEmptyTable(msg) {
        elements.tableBody.innerHTML = `
            <tr>
                <td colspan="9" style="text-align: center; color: #64748B; padding: 48px;">
                    ${escapeHtml(msg)}
                </td>
            </tr>
        `;
    }

    function updatePagination(pageData) {
        if (!elements.paginationInfo) return;
        const totalElements = pageData.totalElements || 0;
        const start = totalElements === 0 ? 0 : currentPage * pageSize + 1;
        const end = Math.min((currentPage + 1) * pageSize, totalElements);
        elements.paginationInfo.textContent = `Showing ${start}-${end} of ${totalElements} disputes`;

        if (elements.prevPageBtn) elements.prevPageBtn.disabled = currentPage <= 0;
        if (elements.nextPageBtn) elements.nextPageBtn.disabled = currentPage >= totalPages - 1;
    }

    async function openDisputeDrawer(disputeReference) {
        try {
            const resp = await window.ReferralDisputesApi.getDisputeDetail(disputeReference);
            if (!resp || !resp.data) return;

            currentDispute = resp.data;
            populateDrawer(currentDispute);

            // Fetch authoritative evidence in parallel
            loadEvidence(disputeReference);

            // Open drawer
            if (elements.drawer) elements.drawer.classList.add('open');
            if (elements.drawerOverlay) elements.drawerOverlay.classList.add('open');
        } catch (err) {
            alert('Failed to load dispute details: ' + err.message);
        }
    }

    function closeDrawer() {
        if (elements.drawer) elements.drawer.classList.remove('open');
        if (elements.drawerOverlay) elements.drawerOverlay.classList.remove('open');
        currentDispute = null;
    }

    function populateDrawer(d) {
        if (elements.drawerRef) elements.drawerRef.textContent = d.disputeReference;
        if (elements.drawerStatusBadge) {
            elements.drawerStatusBadge.className = `sa-badge badge-status-${d.status}`;
            elements.drawerStatusBadge.textContent = d.status;
        }
        if (elements.drawerCategoryBadge) {
            elements.drawerCategoryBadge.textContent = formatCategory(d.disputeCategory);
        }

        // Overview tab
        if (elements.detailSubmitter) elements.detailSubmitter.textContent = `${d.submitterEmail || 'User #' + d.submitterUserId} (${d.submitterRole || 'USER'})`;
        if (elements.detailCreatedAt) elements.detailCreatedAt.textContent = formatDateTime(d.createdAt);
        if (elements.detailExpectedCredits) elements.detailExpectedCredits.textContent = d.expectedCredits ? `${d.expectedCredits} credits` : 'N/A';
        if (elements.detailActualCredits) elements.detailActualCredits.textContent = d.actualCredits ? `${d.actualCredits} credits` : 'N/A';
        if (elements.detailReason) elements.detailReason.textContent = d.disputeReason || 'N/A';
        if (elements.detailAssigned) elements.detailAssigned.textContent = d.assignedToEmail || 'Unassigned';
        if (elements.detailOutcome) elements.detailOutcome.textContent = d.resolutionOutcome || 'Pending adjudication';
        if (elements.detailRationale) elements.detailRationale.textContent = d.resolutionRationale || 'Pending review rationale';

        // Timeline tab
        renderTimeline(d.messages || []);

        // Adjustments tab
        renderAdjustments(d.adjustments || []);

        // Update footer action buttons visibility based on state
        updateActionButtons(d);
    }

    async function loadEvidence(disputeReference) {
        try {
            const resp = await window.ReferralDisputesApi.getEvidenceDossier(disputeReference);
            if (!resp || !resp.data) return;
            const ev = resp.data;

            if (elements.evCandidate) elements.evCandidate.textContent = `${ev.candidateFullName || 'N/A'} (${ev.candidateEmail || 'N/A'})`;
            if (elements.evCampaignJob) elements.evCampaignJob.textContent = `${ev.campaignTitle || 'Campaign #' + ev.campaignId} / ${ev.jobTitle || 'Job #' + ev.jobId}`;
            if (elements.evLifecycleStatus) elements.evLifecycleStatus.textContent = ev.referralLifecycleStatus || 'N/A';
            if (elements.evEligibilityStatus) elements.evEligibilityStatus.textContent = ev.referralEligibilityStatus || 'N/A';

            if (elements.evAwardRef) elements.evAwardRef.textContent = ev.creditAwardReference || 'None issued';
            if (elements.evAwardQty) elements.evAwardQty.textContent = ev.awardCreditQuantity ? `${ev.awardCreditQuantity} credits (${ev.awardLifecycleState || 'N/A'})` : 'N/A';

            if (ev.targetWalletSummary) {
                const w = ev.targetWalletSummary;
                if (elements.evWalletAvailable) elements.evWalletAvailable.textContent = `${w.availableCredits || 0} credits`;
                if (elements.evWalletPendingReserved) elements.evWalletPendingReserved.textContent = `Pending: ${w.pendingCredits || 0} | Reserved: ${w.reservedCredits || 0}`;
            }

            if (elements.evLedgerTxList) {
                if (ev.relatedLedgerTransactions && ev.relatedLedgerTransactions.length > 0) {
                    elements.evLedgerTxList.innerHTML = ev.relatedLedgerTransactions.map(tx => `
                        <div style="background:#F8FAFC; border:1px solid #E2E8F0; padding:8px 12px; border-radius:6px; margin-bottom:6px;">
                            <div style="display:flex; justify-content:space-between;">
                                <strong style="font-family:monospace; color:#2563EB;">${escapeHtml(tx.transactionReference)}</strong>
                                <span>${escapeHtml(tx.transactionType)}</span>
                            </div>
                            <div style="font-size:0.75rem; color:#64748B; margin-top:2px;">
                                Delta: <strong>${tx.signedCreditDelta > 0 ? '+' : ''}${tx.signedCreditDelta}</strong> credits | ${formatDateTime(tx.createdAt)}
                            </div>
                        </div>
                    `).join('');
                } else {
                    elements.evLedgerTxList.innerHTML = '<span style="color:#64748B;">No ledger transactions recorded.</span>';
                }
            }
        } catch (err) {
            console.error('Failed to load evidence dossier:', err);
        }
    }

    function renderTimeline(messages) {
        if (!elements.timelineItems) return;
        if (!messages || messages.length === 0) {
            elements.timelineItems.innerHTML = '<div style="color:#64748B; font-size:0.875rem;">No timeline messages recorded.</div>';
            return;
        }

        elements.timelineItems.innerHTML = messages.map(m => `
            <div class="sa-timeline-item">
                <div class="sa-timeline-dot"></div>
                <div class="sa-timeline-header">
                    <strong>${escapeHtml(m.senderEmail || 'User #' + m.senderUserId)} (${escapeHtml(m.senderRole || 'SYSTEM')})</strong>
                    <span>${formatDateTime(m.createdAt)}</span>
                </div>
                <div class="sa-timeline-text">
                    ${escapeHtml(m.messageText)}
                </div>
            </div>
        `).join('');
    }

    function renderAdjustments(adjustments) {
        if (!elements.adjustmentsList) return;
        if (!adjustments || adjustments.length === 0) {
            elements.adjustmentsList.innerHTML = '<div style="color:#64748B; font-size:0.875rem;">No credit adjustments requested.</div>';
            return;
        }

        elements.adjustmentsList.innerHTML = adjustments.map(adj => {
            const isAuthorized = adj.status === 'AUTHORIZED';
            const isExecuted = adj.status === 'EXECUTED';
            const statusClass = `badge-status-${adj.status}`;

            return `
                <div style="background:#FFFFFF; border:1px solid #E2E8F0; border-radius:8px; padding:16px; margin-bottom:12px;">
                    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                        <strong style="font-family:monospace; color:#0F172A;">${escapeHtml(adj.adjustmentReference)}</strong>
                        <span class="sa-badge ${statusClass}">${escapeHtml(adj.status)}</span>
                    </div>
                    <div class="sa-grid-2" style="font-size:0.8125rem; margin-bottom:8px;">
                        <div>Operation: <strong>${adj.increaseBalance ? 'Credit (+)' : 'Debit (-)'} ${adj.creditDelta} credits</strong></div>
                        <div>Target Wallet: <strong>${escapeHtml(adj.targetWalletReference)}</strong></div>
                    </div>
                    <div style="font-size:0.75rem; color:#64748B; margin-bottom:8px;">
                        Reason: ${escapeHtml(adj.reason)}
                    </div>
                    ${isExecuted ? `
                        <div class="sa-ledger-ref-card" style="margin-top:6px;">
                            <span style="font-size:0.75rem; color:#166534; font-weight:600;">Committed Ledger Tx:</span>
                            <span class="sa-ledger-ref-code">${escapeHtml(adj.ledgerTransactionReference || 'N/A')}</span>
                        </div>
                    ` : ''}
                    <div style="display:flex; justify-content:flex-end; gap:8px; margin-top:12px;">
                        ${adj.status === 'REQUESTED' ? `
                            <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm btn-authorize-adj" data-ref="${adj.adjustmentReference}">Authorize</button>
                        ` : ''}
                        ${isAuthorized ? `
                            <button type="button" class="sa-btn sa-btn-primary sa-btn-sm btn-exec-adj" data-ref="${adj.adjustmentReference}">Execute On Ledger</button>
                        ` : ''}
                    </div>
                </div>
            `;
        }).join('');

        // Bind buttons
        document.querySelectorAll('.btn-authorize-adj').forEach(btn => {
            btn.addEventListener('click', () => {
                const ref = btn.getAttribute('data-ref');
                handleAuthorizeAdjustment(ref);
            });
        });

        document.querySelectorAll('.btn-exec-adj').forEach(btn => {
            btn.addEventListener('click', () => {
                const ref = btn.getAttribute('data-ref');
                openExecuteModal(ref);
            });
        });
    }

    function updateActionButtons(d) {
        const isResolvedOrRejected = d.status === 'RESOLVED' || d.status === 'REJECTED';
        const isClosed = d.status === 'CLOSED';

        if (elements.actionResolveBtn) elements.actionResolveBtn.style.display = (!isResolvedOrRejected && !isClosed) ? 'inline-block' : 'none';
        if (elements.actionRejectBtn) elements.actionRejectBtn.style.display = (!isResolvedOrRejected && !isClosed) ? 'inline-block' : 'none';
        if (elements.actionEscalateBtn) elements.actionEscalateBtn.style.display = (d.status === 'UNDER_REVIEW') ? 'inline-block' : 'none';
        if (elements.actionCloseBtn) elements.actionCloseBtn.style.display = (isResolvedOrRejected && !isClosed) ? 'inline-block' : 'none';
        if (elements.actionReopenBtn) elements.actionReopenBtn.style.display = (isResolvedOrRejected || isClosed) ? 'inline-block' : 'none';
    }

    function switchTab(tabId) {
        document.querySelectorAll('.sa-tab-btn').forEach(b => {
            b.classList.remove('active');
            b.style.borderBottom = 'none';
            b.style.color = '#64748B';
        });
        document.querySelectorAll('.sa-tab-pane').forEach(p => p.style.display = 'none');

        const activeBtn = document.querySelector(`.sa-tab-btn[data-tab="${tabId}"]`);
        if (activeBtn) {
            activeBtn.classList.add('active');
            activeBtn.style.borderBottom = '2px solid #2563EB';
            activeBtn.style.color = '#0F172A';
        }

        const activePane = document.getElementById(tabId);
        if (activePane) activePane.style.display = 'block';
    }

    async function handleResolveDispute() {
        if (!currentDispute) return;

        const outcome = elements.resolveOutcome ? elements.resolveOutcome.value : '';
        const rationale = elements.resolveRationale ? elements.resolveRationale.value.trim() : '';
        const adjRequired = elements.resolveAdjRequired ? elements.resolveAdjRequired.checked : false;
        const proposedDelta = elements.resolveAdjDelta ? parseFloat(elements.resolveAdjDelta.value) : null;
        const proposedType = elements.resolveAdjType ? elements.resolveAdjType.value : null;

        if (!rationale) {
            alert('Resolution rationale is mandatory.');
            return;
        }

        try {
            const payload = {
                outcome,
                rationale,
                adjustmentRequired: adjRequired,
                proposedAdjustmentType: proposedType,
                proposedCreditDelta: proposedDelta,
                increaseBalance: proposedType !== 'CORRECTIVE_CREDIT_DEDUCTION',
                targetWalletReference: currentDispute.walletReference
            };

            const resp = await window.ReferralDisputesApi.resolveDispute(currentDispute.disputeReference, payload);
            if (elements.modalResolve) elements.modalResolve.classList.remove('open');
            alert('Dispute resolved successfully.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadMetrics();
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to resolve dispute: ' + err.message);
        }
    }

    async function handleEscalateDispute() {
        if (!currentDispute) return;
        const notes = prompt('Enter escalation reason / supervisor notes:');
        if (notes === null) return;

        try {
            await window.ReferralDisputesApi.escalateDispute(currentDispute.disputeReference, notes);
            alert('Dispute escalated successfully.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to escalate: ' + err.message);
        }
    }

    async function handleRejectDispute() {
        if (!currentDispute) return;
        const rationale = prompt('Enter rejection rationale:');
        if (!rationale) return;

        try {
            await window.ReferralDisputesApi.rejectDispute(currentDispute.disputeReference, rationale);
            alert('Dispute rejected.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to reject: ' + err.message);
        }
    }

    async function handleCloseDispute() {
        if (!currentDispute) return;
        const notes = prompt('Enter closing notes:');
        try {
            await window.ReferralDisputesApi.closeDispute(currentDispute.disputeReference, notes || '');
            alert('Dispute closed.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to close dispute: ' + err.message);
        }
    }

    async function handleReopenDispute() {
        if (!currentDispute) return;
        const reason = prompt('Enter reopen justification:');
        if (!reason) return;

        try {
            await window.ReferralDisputesApi.reopenDispute(currentDispute.disputeReference, { reopenReason: reason });
            alert('Dispute reopened.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to reopen dispute: ' + err.message);
        }
    }

    async function handleSendInfoRequest() {
        if (!currentDispute || !elements.inquiryText) return;
        const text = elements.inquiryText.value.trim();
        if (!text) {
            alert('Please enter the information requested.');
            return;
        }

        try {
            await window.ReferralDisputesApi.requestInformation(currentDispute.disputeReference, {
                informationRequested: text
            });
            elements.inquiryText.value = '';
            alert('Information request sent. Dispute moved to AWAITING_INFORMATION.');
            await openDisputeDrawer(currentDispute.disputeReference);
            loadDisputes(currentPage);
        } catch (err) {
            alert('Failed to send information request: ' + err.message);
        }
    }

    async function handleAuthorizeAdjustment(adjustmentReference) {
        if (!confirm('Authorize credit adjustment ' + adjustmentReference + '?')) return;
        try {
            await window.ReferralDisputesApi.authorizeAdjustment(adjustmentReference, {
                authorizationNotes: 'Authorized by operational investigator'
            });
            alert('Credit adjustment authorized.');
            if (currentDispute) await openDisputeDrawer(currentDispute.disputeReference);
            loadMetrics();
        } catch (err) {
            alert('Failed to authorize adjustment: ' + err.message);
        }
    }

    function openExecuteModal(adjustmentReference) {
        pendingAdjustmentToExecute = adjustmentReference;
        const adj = (currentDispute.adjustments || []).find(a => a.adjustmentReference === adjustmentReference);
        if (!adj) return;

        if (elements.execAdjRef) elements.execAdjRef.textContent = adj.adjustmentReference;
        if (elements.execAdjWallet) elements.execAdjWallet.textContent = adj.targetWalletReference;
        if (elements.execAdjOperation) elements.execAdjOperation.textContent = adj.increaseBalance ? 'Credit (+)' : 'Debit (-)';
        if (elements.execAdjDelta) elements.execAdjDelta.textContent = `${adj.creditDelta} credits`;
        if (elements.execIdempotencyKey) elements.execIdempotencyKey.value = `EXEC-${adj.adjustmentReference}-${Date.now()}`;
        if (elements.execResultArea) elements.execResultArea.style.display = 'none';

        if (elements.modalExecuteAdjustment) elements.modalExecuteAdjustment.classList.add('open');
    }

    async function handleExecuteAdjustment() {
        if (!pendingAdjustmentToExecute) return;
        const idemKey = elements.execIdempotencyKey ? elements.execIdempotencyKey.value : '';

        try {
            const resp = await window.ReferralDisputesApi.executeAdjustment(pendingAdjustmentToExecute, {
                idempotencyKey: idemKey
            });

            if (resp && resp.data) {
                const committedAdj = resp.data;
                if (elements.execResultArea) elements.execResultArea.style.display = 'block';
                if (elements.execResultTxRef) elements.execResultTxRef.textContent = committedAdj.ledgerTransactionReference;
                alert('Credit adjustment successfully committed to immutable ledger: ' + committedAdj.ledgerTransactionReference);
                if (currentDispute) await openDisputeDrawer(currentDispute.disputeReference);
                loadMetrics();
                loadDisputes(currentPage);
            }
        } catch (err) {
            alert('Adjustment execution failed: ' + err.message);
        }
    }

    // Utility formatting helpers
    function formatCategory(cat) {
        if (!cat) return 'Unknown';
        return cat.replace(/_/g, ' ');
    }

    function formatDateTime(dtStr) {
        if (!dtStr) return '-';
        try {
            const d = new Date(dtStr);
            return d.toLocaleString(undefined, { dateStyle: 'short', timeStyle: 'short' });
        } catch (e) {
            return dtStr;
        }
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

    // Launch
    document.addEventListener('DOMContentLoaded', init);
})();

