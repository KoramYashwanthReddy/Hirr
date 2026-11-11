/**
 * Module 86: Cross-Tenant Financial Funding, Credit Liability & Reconciliation Dashboard
 * Frontend Controller (Vanilla JS)
 */
(function () {
    'use strict';

    let currentPreset = 'LAST_30_DAYS';
    let currentSearch = '';
    let currentTenants = [];
    let currentCampaigns = [];

    // DOM Elements
    const elements = {
        presetGroup: document.getElementById('preset-filter-group'),
        btnTriggerRecon: document.getElementById('btn-trigger-recon'),
        btnViewFindings: document.getElementById('btn-view-findings'),
        btnViewRuns: document.getElementById('btn-view-runs'),
        tenantSearchInput: document.getElementById('tenant-search-input'),
        tenantsTableBody: document.getElementById('tenants-table-body'),
        campaignsTableBody: document.getElementById('campaigns-table-body'),

        // KPIs
        kpiTotalIssued: document.getElementById('kpi-total-issued'),
        kpiPeriodIssued: document.getElementById('kpi-period-issued'),
        kpiTotalConsumed: document.getElementById('kpi-total-consumed'),
        kpiPeriodConsumed: document.getElementById('kpi-period-consumed'),
        kpiAvailableBalance: document.getElementById('kpi-available-balance'),
        kpiReservedBalance: document.getElementById('kpi-reserved-balance'),
        kpiPendingObligations: document.getElementById('kpi-pending-obligations'),
        kpiIssuedExposure: document.getElementById('kpi-issued-exposure'),
        kpiMonetaryFunding: document.getElementById('kpi-monetary-funding'),
        kpiMonetaryCurrency: document.getElementById('kpi-monetary-currency'),
        kpiMonetaryAccounts: document.getElementById('kpi-monetary-accounts'),

        // Exposure Matrix
        expPromisedPending: document.getElementById('exp-promised-pending'),
        expIssuedAvailable: document.getElementById('exp-issued-available'),
        expIssuedReserved: document.getElementById('exp-issued-reserved'),
        expTotalIssued: document.getElementById('exp-total-issued'),
        expHistConsumed: document.getElementById('exp-hist-consumed'),
        expHistExpired: document.getElementById('exp-hist-expired'),
        expHistReversed: document.getElementById('exp-hist-reversed'),

        // Reconciliation
        reconStatusBadge: document.getElementById('recon-status-badge'),
        reconStatusBanner: document.getElementById('recon-status-banner'),
        reconStatusMessage: document.getElementById('recon-status-message'),
        reconOpenFindings: document.getElementById('recon-open-findings'),
        reconResolvedFindings: document.getElementById('recon-resolved-findings'),
        reconTotalDelta: document.getElementById('recon-total-delta'),
        reconLastRunInfo: document.getElementById('recon-last-run-info'),

        // Modals
        modalReconExecute: document.getElementById('modal-recon-execute'),
        formReconExecute: document.getElementById('form-recon-execute'),
        reconScopeSelect: document.getElementById('recon-scope-select'),
        reconReasonInput: document.getElementById('recon-reason-input'),
        btnSubmitRecon: document.getElementById('btn-submit-recon'),

        modalFindings: document.getElementById('modal-findings'),
        findingsTableBody: document.getElementById('findings-table-body'),

        modalDrilldown: document.getElementById('modal-drilldown'),
        drilldownModalTitle: document.getElementById('drilldown-modal-title'),
        drilldownTableBody: document.getElementById('drilldown-table-body')
    };

    function init() {
        bindEvents();
        loadAllData();
    }

    function bindEvents() {
        // Date Presets
        if (elements.presetGroup) {
            elements.presetGroup.addEventListener('click', (e) => {
                const btn = e.target.closest('.sa-preset-btn');
                if (!btn) return;

                elements.presetGroup.querySelectorAll('.sa-preset-btn').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentPreset = btn.getAttribute('data-preset');
                loadAllData();
            });
        }

        // Tenant Search
        let debounceTimer;
        if (elements.tenantSearchInput) {
            elements.tenantSearchInput.addEventListener('input', (e) => {
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                    currentSearch = e.target.value.trim();
                    loadTenantsData();
                }, 300);
            });
        }

        // Trigger Reconciliation Modal
        if (elements.btnTriggerRecon) {
            elements.btnTriggerRecon.addEventListener('click', () => {
                openModal(elements.modalReconExecute);
            });
        }

        // Submit Reconciliation
        if (elements.formReconExecute) {
            elements.formReconExecute.addEventListener('submit', async (e) => {
                e.preventDefault();
                await executeReconciliation();
            });
        }

        // View Findings
        if (elements.btnViewFindings) {
            elements.btnViewFindings.addEventListener('click', () => {
                loadFindingsData();
                openModal(elements.modalFindings);
            });
        }

        // View Runs
        if (elements.btnViewRuns) {
            elements.btnViewRuns.addEventListener('click', () => {
                loadFindingsData();
                openModal(elements.modalFindings);
            });
        }

        // Modal close buttons
        document.querySelectorAll('[data-close-modal]').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const modal = e.target.closest('.sa-modal-backdrop');
                if (modal) closeModal(modal);
            });
        });

        // Close on backdrop click
        document.querySelectorAll('.sa-modal-backdrop').forEach(backdrop => {
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) closeModal(backdrop);
            });
        });
    }

    async function loadAllData() {
        await Promise.all([
            loadOverviewData(),
            loadExposureData(),
            loadReconciliationSummary(),
            loadTenantsData(),
            loadCampaignsData()
        ]);
    }

    async function loadOverviewData() {
        try {
            const data = await FinancialApi.getOverview(currentPreset);
            if (!data) return;

            if (elements.kpiTotalIssued) elements.kpiTotalIssued.innerHTML = `${formatNum(data.totalCreditsIssued)} <span class="unit">HC</span>`;
            if (elements.kpiPeriodIssued) elements.kpiPeriodIssued.textContent = `Period: ${formatNum(data.periodCreditsIssued)} HC`;
            if (elements.kpiTotalConsumed) elements.kpiTotalConsumed.innerHTML = `${formatNum(data.totalCreditsConsumed)} <span class="unit">HC</span>`;
            if (elements.kpiPeriodConsumed) elements.kpiPeriodConsumed.textContent = `Period: ${formatNum(data.periodCreditsConsumed)} HC`;
            if (elements.kpiAvailableBalance) elements.kpiAvailableBalance.innerHTML = `${formatNum(data.currentAvailableBalance)} <span class="unit">HC</span>`;
            if (elements.kpiReservedBalance) elements.kpiReservedBalance.innerHTML = `${formatNum(data.currentReservedBalance)} <span class="unit">HC</span>`;
            if (elements.kpiPendingObligations) elements.kpiPendingObligations.innerHTML = `${formatNum(data.currentPendingObligations)} <span class="unit">HC</span>`;
            if (elements.kpiIssuedExposure) elements.kpiIssuedExposure.innerHTML = `${formatNum(data.outstandingIssuedExposure)} <span class="unit">HC</span>`;

            if (data.fundingSummaries && data.fundingSummaries.length > 0) {
                const primary = data.fundingSummaries[0];
                if (elements.kpiMonetaryFunding) elements.kpiMonetaryFunding.innerHTML = `${formatCurrency(primary.availableBalance)} <span class="unit">${escapeHtml(primary.currency || 'USD')}</span>`;
                if (elements.kpiMonetaryAccounts) elements.kpiMonetaryAccounts.textContent = `${primary.accountsCount} cash account(s)`;
            } else {
                if (elements.kpiMonetaryFunding) elements.kpiMonetaryFunding.innerHTML = `$0.00 <span class="unit">USD</span>`;
            }
        } catch (err) {
            console.error('Failed to load overview data:', err);
        }
    }

    async function loadExposureData() {
        try {
            const data = await FinancialApi.getExposureBreakdown();
            if (!data) return;

            if (elements.expPromisedPending) elements.expPromisedPending.textContent = `${formatNum(data.promisedPendingObligations)} HC`;
            if (elements.expIssuedAvailable) elements.expIssuedAvailable.textContent = `${formatNum(data.issuedAvailableExposure)} HC`;
            if (elements.expIssuedReserved) elements.expIssuedReserved.textContent = `${formatNum(data.issuedReservedExposure)} HC`;
            if (elements.expTotalIssued) elements.expTotalIssued.textContent = `${formatNum(data.totalIssuedExposure)} HC`;
            if (elements.expHistConsumed) elements.expHistConsumed.textContent = `${formatNum(data.historicalConsumed)} HC`;
            if (elements.expHistExpired) elements.expHistExpired.textContent = `${formatNum(data.historicalExpired)} HC`;
            if (elements.expHistReversed) elements.expHistReversed.textContent = `${formatNum(data.historicalReversed)} HC`;
        } catch (err) {
            console.error('Failed to load exposure data:', err);
        }
    }

    async function loadReconciliationSummary() {
        try {
            const data = await FinancialApi.getReconciliationSummary();
            if (!data) return;

            const hasDiscrepancy = data.openFindingsCount > 0;
            if (elements.reconStatusBadge) {
                elements.reconStatusBadge.className = `sa-badge ${hasDiscrepancy ? 'badge-danger' : 'badge-success'}`;
                elements.reconStatusBadge.textContent = hasDiscrepancy ? 'DISCREPANCIES DETECTED' : 'RECONCILED';
            }

            if (elements.reconStatusBanner) {
                elements.reconStatusBanner.className = `sa-recon-status-bar ${hasDiscrepancy ? 'discrepant' : 'clean'}`;
            }

            if (elements.reconStatusMessage) {
                elements.reconStatusMessage.textContent = hasDiscrepancy
                    ? `Warning: ${data.openFindingsCount} discrepancy finding(s) require review. Balances remain strictly unmodified.`
                    : 'All ledger transactions, credit awards, and wallet balances match authoritative state.';
            }

            if (elements.reconOpenFindings) elements.reconOpenFindings.textContent = data.openFindingsCount || 0;
            if (elements.reconResolvedFindings) elements.reconResolvedFindings.textContent = data.resolvedFindingsCount || 0;
            if (elements.reconTotalDelta) elements.reconTotalDelta.textContent = `${formatNum(data.totalDiscrepantCreditsDelta)} HC`;

            if (elements.reconLastRunInfo) {
                elements.reconLastRunInfo.textContent = data.latestRunReference
                    ? `Latest Run: ${escapeHtml(data.latestRunReference)} (${data.latestRunStatus || 'COMPLETED'})`
                    : 'Last automated verification run: Never';
            }
        } catch (err) {
            console.error('Failed to load reconciliation summary:', err);
        }
    }

    async function loadTenantsData() {
        if (!elements.tenantsTableBody) return;
        elements.tenantsTableBody.innerHTML = `<tr><td colspan="9" class="sa-empty-state">Loading tenant breakdown...</td></tr>`;

        try {
            const data = await FinancialApi.getTenants(currentSearch, 0, 15);
            const tenants = data && data.content ? data.content : [];
            currentTenants = tenants;

            if (tenants.length === 0) {
                elements.tenantsTableBody.innerHTML = `<tr><td colspan="9" class="sa-empty-state">No tenants found matching criteria.</td></tr>`;
                return;
            }

            elements.tenantsTableBody.innerHTML = tenants.map(t => {
                const statusBadge = t.reconciliationStatus === 'RECONCILED'
                    ? `<span class="sa-badge badge-success">Reconciled</span>`
                    : `<span class="sa-badge badge-danger">Discrepancy (${t.unresolvedExceptionCount})</span>`;

                return `
                    <tr>
                        <td>
                            <strong>${escapeHtml(t.companyName || 'Tenant #' + t.companyId)}</strong>
                            <div style="font-size:0.75rem; color:var(--sa-text-muted);">ID: ${t.companyId}</div>
                        </td>
                        <td class="num">${formatNum(t.periodCreditsIssued)} HC</td>
                        <td class="num">${formatNum(t.periodCreditsConsumed)} HC</td>
                        <td class="num" style="font-weight:600;">${formatNum(t.currentAvailableBalance)} HC</td>
                        <td class="num">${formatNum(t.currentReservedBalance)} HC</td>
                        <td class="num">${formatNum(t.campaignRemainingBudget)} / ${formatNum(t.campaignAllocatedBudget)} HC</td>
                        <td class="num" style="color:var(--sa-accent); font-weight:600;">${formatCurrency(t.monetaryFundedBalance)} ${escapeHtml(t.monetaryCurrency || 'USD')}</td>
                        <td>${statusBadge}</td>
                        <td>
                            <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm" onclick="FinancialDashboard.openDrilldown(${t.companyId}, '${escapeHtml(t.companyName || 'Tenant #' + t.companyId)}')">
                                Drilldown
                            </button>
                        </td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            console.error('Failed to load tenant breakdown:', err);
            elements.tenantsTableBody.innerHTML = `<tr><td colspan="9" class="sa-empty-state" style="color:var(--sa-danger);">Failed to load tenant breakdown.</td></tr>`;
        }
    }

    async function loadCampaignsData() {
        if (!elements.campaignsTableBody) return;
        elements.campaignsTableBody.innerHTML = `<tr><td colspan="7" class="sa-empty-state">Loading campaign allocations...</td></tr>`;

        try {
            const data = await FinancialApi.getCampaigns(null, 0, 15);
            const campaigns = data && data.content ? data.content : [];
            currentCampaigns = campaigns;

            if (campaigns.length === 0) {
                elements.campaignsTableBody.innerHTML = `<tr><td colspan="7" class="sa-empty-state">No campaign budget records found.</td></tr>`;
                return;
            }

            elements.campaignsTableBody.innerHTML = campaigns.map(c => {
                const statusBadge = c.budgetStatus === 'ACTIVE'
                    ? `<span class="sa-badge badge-success">Active</span>`
                    : `<span class="sa-badge badge-warning">${escapeHtml(c.budgetStatus || 'Status')}</span>`;

                return `
                    <tr>
                        <td>
                            <strong>${escapeHtml(c.campaignName)}</strong>
                            <div style="font-size:0.75rem; color:var(--sa-text-muted);">Campaign #${c.campaignId}</div>
                        </td>
                        <td>${escapeHtml(c.companyName)}</td>
                        <td class="num">${formatNum(c.allocatedBudget)} ${escapeHtml(c.currency || 'HC')}</td>
                        <td class="num">${formatNum(c.reservedBudget)}</td>
                        <td class="num">${formatNum(c.consumedBudget)}</td>
                        <td class="num" style="font-weight:600;">${formatNum(c.availableBudget)}</td>
                        <td>${statusBadge}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            console.error('Failed to load campaign allocations:', err);
            elements.campaignsTableBody.innerHTML = `<tr><td colspan="7" class="sa-empty-state" style="color:var(--sa-danger);">Failed to load campaign budget allocations.</td></tr>`;
        }
    }

    async function loadFindingsData() {
        if (!elements.findingsTableBody) return;
        elements.findingsTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state">Loading findings...</td></tr>`;

        try {
            const data = await FinancialApi.getReconciliationFindings(null, null, null, 0, 30);
            const findings = data && data.content ? data.content : [];

            if (findings.length === 0) {
                elements.findingsTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state">No discrepancy findings detected. All checks clean!</td></tr>`;
                return;
            }

            elements.findingsTableBody.innerHTML = findings.map(f => {
                const sevBadge = f.severity === 'HIGH'
                    ? `<span class="sa-badge badge-danger">HIGH</span>`
                    : `<span class="sa-badge badge-warning">${escapeHtml(f.severity || 'MEDIUM')}</span>`;

                return `
                    <tr>
                        <td><strong>${escapeHtml(f.findingReference || '--')}</strong></td>
                        <td>${escapeHtml(f.category || '--')}</td>
                        <td>${escapeHtml(f.discrepancyType || '--')}</td>
                        <td class="num">${formatNum(f.expectedCredits)} HC</td>
                        <td class="num">${formatNum(f.actualCredits)} HC</td>
                        <td class="num" style="color:var(--sa-danger); font-weight:600;">${formatNum(f.discrepancyDelta)} HC</td>
                        <td>${sevBadge}</td>
                        <td><span class="sa-badge ${f.status === 'OPEN' ? 'badge-danger' : 'badge-success'}">${escapeHtml(f.status || 'OPEN')}</span></td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            console.error('Failed to load reconciliation findings:', err);
            elements.findingsTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state" style="color:var(--sa-danger);">Failed to load findings.</td></tr>`;
        }
    }

    async function executeReconciliation() {
        const scope = elements.reconScopeSelect ? elements.reconScopeSelect.value : 'ALL';
        const reason = elements.reconReasonInput ? elements.reconReasonInput.value.trim() : 'Manual reconciliation';

        if (elements.btnSubmitRecon) {
            elements.btnSubmitRecon.disabled = true;
            elements.btnSubmitRecon.textContent = 'Scanning...';
        }

        try {
            const result = await FinancialApi.executeReadOnlyReconciliation({
                scope,
                triggerReason: reason
            });

            closeModal(elements.modalReconExecute);
            alert(`Reconciliation scan completed (${result.executionStatus}). ${result.inconsistenciesDetected || 0} discrepancy finding(s) detected.`);
            await loadAllData();
        } catch (err) {
            console.error('Failed to execute reconciliation:', err);
            alert(`Failed to execute reconciliation: ${err.message}`);
        } finally {
            if (elements.btnSubmitRecon) {
                elements.btnSubmitRecon.disabled = false;
                elements.btnSubmitRecon.textContent = 'Start Read-Only Scan';
            }
        }
    }

    async function openDrilldown(companyId, companyName) {
        if (!elements.drilldownModalTitle || !elements.drilldownTableBody) return;
        elements.drilldownModalTitle.textContent = `Financial Ledger Drilldown: ${companyName}`;
        elements.drilldownTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state">Loading transactions for ${escapeHtml(companyName)}...</td></tr>`;
        openModal(elements.modalDrilldown);

        try {
            const data = await FinancialApi.getTransactionDrilldown(companyId, null, null, 0, 25);
            const txs = data && data.content ? data.content : [];

            if (txs.length === 0) {
                elements.drilldownTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state">No ledger transactions found for this tenant.</td></tr>`;
                return;
            }

            elements.drilldownTableBody.innerHTML = txs.map(t => `
                <tr>
                    <td><strong>${escapeHtml(t.transactionReference || 'TX-' + t.transactionId)}</strong></td>
                    <td>${escapeHtml(t.companyName || 'Tenant #' + t.companyId)}</td>
                    <td><span class="sa-badge badge-info">${escapeHtml(t.transactionType || '--')}</span></td>
                    <td class="num">${formatNum(t.quantity)} HC</td>
                    <td class="num" style="font-weight:600; color:${Number(t.signedCreditDelta) < 0 ? 'var(--sa-danger)' : 'var(--sa-success)'};">
                        ${Number(t.signedCreditDelta) > 0 ? '+' : ''}${formatNum(t.signedCreditDelta)} HC
                    </td>
                    <td>${escapeHtml(t.creditAwardReference || '--')}</td>
                    <td><span class="sa-badge badge-success">${escapeHtml(t.status || 'COMMITTED')}</span></td>
                    <td>${formatDate(t.createdAt)}</td>
                </tr>
            `).join('');
        } catch (err) {
            console.error('Failed to load drilldown transactions:', err);
            elements.drilldownTableBody.innerHTML = `<tr><td colspan="8" class="sa-empty-state" style="color:var(--sa-danger);">Failed to load transactions.</td></tr>`;
        }
    }

    function openModal(modal) {
        if (modal) modal.classList.add('active');
    }

    function closeModal(modal) {
        if (modal) modal.classList.remove('active');
    }

    function formatNum(val) {
        if (val === null || val === undefined) return '0.00';
        return Number(val).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatCurrency(val) {
        if (val === null || val === undefined) return '$0.00';
        return '$' + Number(val).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatDate(val) {
        if (!val) return '--';
        try {
            const d = new Date(val);
            return d.toLocaleString('en-US', { dateStyle: 'short', timeStyle: 'short' });
        } catch (e) {
            return String(val);
        }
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

    // Expose FinancialDashboard for global handlers like onclick="FinancialDashboard.openDrilldown(...)"
    window.FinancialDashboard = {
        init,
        openDrilldown,
        loadAllData
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();

