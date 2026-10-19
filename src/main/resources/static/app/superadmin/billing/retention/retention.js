/**
 * Super Admin Churn, Retention, Renewal & Cohort Analytics Controller (Module 54)
 */
(function() {
    'use strict';

    // State
    let state = {
        period: 'current_month',
        currency: 'INR',
        cohortType: 'FIRST_PAID',
        lookbackMonths: 6,
        drilldown: {
            page: 0,
            size: 10,
            totalPages: 1,
            status: 'CANCELED'
        }
    };

    // DOM Elements
    const elements = {
        filterPeriod: document.getElementById('filter-period'),
        filterCurrency: document.getElementById('filter-currency'),
        btnRefresh: document.getElementById('btn-refresh-metrics'),
        btnExportCsv: document.getElementById('btn-export-csv'),
        btnGenerateSnapshot: document.getElementById('btn-generate-snapshot'),

        // Metric values
        valCustRetention: document.getElementById('val-cust-retention'),
        valCustChurn: document.getElementById('val-cust-churn'),
        valSubRetention: document.getElementById('val-sub-retention'),
        valSubChurn: document.getElementById('val-sub-churn'),
        valRenewalSuccess: document.getElementById('val-renewal-success'),
        valRenewalFailure: document.getElementById('val-renewal-failure'),
        valTrialConv: document.getElementById('val-trial-conv'),
        subTrialConv: document.getElementById('sub-trial-conv'),
        valReactivation: document.getElementById('val-reactivation'),
        valGrossRevChurn: document.getElementById('val-gross-rev-churn'),
        subGrossRevChurn: document.getElementById('sub-gross-rev-churn'),
        valNrr: document.getElementById('val-nrr'),

        // Cohort elements
        cohortFilterType: document.getElementById('cohort-filter-type'),
        cohortFilterLookback: document.getElementById('cohort-filter-lookback'),
        tbodyCohortMatrix: document.getElementById('tbody-cohort-matrix'),
        tfootCohortMatrix: document.getElementById('tfoot-cohort-matrix'),

        // Renewal elements
        tagRenewalPeriod: document.getElementById('tag-renewal-period'),
        valRenewalsDue: document.getElementById('val-renewals-due'),
        valRenewalsSucceeded: document.getElementById('val-renewals-succeeded'),
        valRenewalsFailed: document.getElementById('val-renewals-failed'),
        valRenewalsGrace: document.getElementById('val-renewals-grace'),
        valRenewalsRecovery: document.getElementById('val-renewals-recovery'),

        // Breakdown tables
        tbodyPlanChurn: document.getElementById('tbody-plan-churn'),
        tbodySegmentChurn: document.getElementById('tbody-segment-churn'),
        tbodySnapshots: document.getElementById('tbody-snapshots'),

        // Drilldown triggers & modal
        cardSubChurn: document.getElementById('card-sub-churn'),
        modalDrilldown: document.getElementById('modal-drilldown'),
        btnCloseDrilldown: document.getElementById('btn-close-drilldown'),
        drilldownFilterStatus: document.getElementById('drilldown-filter-status'),
        tbodyDrilldown: document.getElementById('tbody-drilldown'),
        drilldownPageInfo: document.getElementById('drilldown-page-info'),
        btnDrilldownPrev: document.getElementById('btn-drilldown-prev'),
        btnDrilldownNext: document.getElementById('btn-drilldown-next'),

        // Toast container
        toastContainer: document.getElementById('toast-container')
    };

    // Utilities
    function formatMoney(amount, currency) {
        if (amount === undefined || amount === null) return '-';
        const num = Number(amount);
        const symbols = { 'INR': '₹', 'USD': '$', 'EUR': '€', 'GBP': '£' };
        const sym = symbols[currency] || (currency + ' ');
        return sym + num.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatNumber(num) {
        if (num === undefined || num === null) return '-';
        return Number(num).toLocaleString();
    }

    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `ret-toast ret-toast-${type}`;
        toast.innerHTML = `
            <span>${message}</span>
            <button style="background:none;border:none;color:#94A3B8;cursor:pointer;margin-left:8px;" onclick="this.parentElement.remove()">&times;</button>
        `;
        elements.toastContainer.appendChild(toast);
        setTimeout(() => { if (toast.parentElement) toast.remove(); }, 4000);
    }

    // Load Summary
    async function loadSummary() {
        try {
            elements.valCustRetention.innerHTML = '<span style="color:#64748B;font-size:1.25rem;">...</span>';
            const data = await RetentionAnalyticsApi.getSummary(state.period, state.currency);
            if (!data) return;

            elements.valCustRetention.textContent = data.customerRetentionRate.toFixed(2) + '%';
            elements.valCustChurn.textContent = data.customerChurnRate.toFixed(2) + '%';
            elements.valSubRetention.textContent = data.subscriptionRetentionRate.toFixed(2) + '%';
            elements.valSubChurn.textContent = data.subscriptionChurnRate.toFixed(2) + '%';
            elements.valRenewalSuccess.textContent = data.renewalSuccessRate.toFixed(2) + '%';
            elements.valRenewalFailure.textContent = data.renewalFailureRate.toFixed(2) + '%';
            elements.valTrialConv.textContent = data.trialConversionRate.toFixed(2) + '%';
            elements.subTrialConv.textContent = `Avg. ${data.averageDaysToConvert.toFixed(1)} days to convert`;
            elements.valReactivation.textContent = data.reactivationRate.toFixed(2) + '%';
            elements.valGrossRevChurn.textContent = data.grossRevenueChurnRate.toFixed(2) + '%';
            elements.subGrossRevChurn.textContent = `Lost ${formatMoney(data.churnedMrr, state.currency)} MRR`;
            elements.valNrr.textContent = data.netRevenueRetentionRate.toFixed(2) + '%';
        } catch (err) {
            console.error('Failed to load executive summary:', err);
            showToast('Failed to load summary: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Load Cohort Retention Heatmap Matrix
    async function loadCohortMatrix() {
        try {
            elements.tbodyCohortMatrix.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--ret-text-muted);">Loading cohort matrix...</td></tr>';
            const matrix = await RetentionAnalyticsApi.getCohorts(state.cohortType, state.lookbackMonths);
            if (!matrix || !matrix.rows || matrix.rows.length === 0) {
                elements.tbodyCohortMatrix.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--ret-text-muted);">No cohort history found.</td></tr>';
                elements.tfootCohortMatrix.innerHTML = '';
                return;
            }

            elements.tbodyCohortMatrix.innerHTML = matrix.rows.map(row => {
                let cellsHtml = '';
                for (let k = 0; k <= 6; k++) {
                    const pct = row.retentionPercentages && row.retentionPercentages[k] !== undefined
                            ? row.retentionPercentages[k] : null;

                    if (pct === null) {
                        cellsHtml += '<td class="ret-cell-heat-empty">–</td>';
                    } else {
                        let heatClass = 'ret-cell-heat-low';
                        if (pct >= 80) heatClass = 'ret-cell-heat-high';
                        else if (pct >= 60) heatClass = 'ret-cell-heat-med';
                        else if (pct >= 40) heatClass = 'ret-cell-heat-warn';

                        const count = row.retainedCounts && row.retainedCounts[k] !== undefined ? row.retainedCounts[k] : 0;
                        cellsHtml += `<td class="${heatClass}" title="${count} of ${row.originalCohortSize} active">${pct.toFixed(1)}%</td>`;
                    }
                }

                return `
                    <tr>
                        <td><strong>${escapeHtml(row.cohortMonth)}</strong></td>
                        <td>${formatNumber(row.originalCohortSize)}</td>
                        <td>${formatMoney(row.startingMrr, state.currency)}</td>
                        ${cellsHtml}
                    </tr>
                `;
            }).join('');

            // Average row in footer
            if (matrix.averageRetentionByMonth && matrix.averageRetentionByMonth.length > 0) {
                let avgCells = '';
                for (let k = 0; k <= 6; k++) {
                    const avg = matrix.averageRetentionByMonth[k];
                    avgCells += avg !== null && avg !== undefined
                            ? `<td style="text-align:center;color:var(--ret-primary-light);">${avg.toFixed(1)}%</td>`
                            : '<td style="text-align:center;color:#64748B;">–</td>';
                }
                elements.tfootCohortMatrix.innerHTML = `
                    <tr>
                        <td colspan="3">Average Across Cohorts</td>
                        ${avgCells}
                    </tr>
                `;
            }
        } catch (err) {
            console.error('Failed to load cohort matrix:', err);
            elements.tbodyCohortMatrix.innerHTML = '<tr><td colspan="10" style="text-align:center; color:var(--ret-danger);">Failed to load cohort matrix.</td></tr>';
        }
    }

    // Load Renewals
    async function loadRenewals() {
        try {
            const data = await RetentionAnalyticsApi.getRenewals(state.period);
            if (!data) return;

            elements.tagRenewalPeriod.textContent = `Period: ${data.period || state.period}`;
            elements.valRenewalsDue.textContent = formatNumber(data.renewalsDue);
            elements.valRenewalsSucceeded.textContent = `${formatNumber(data.renewalsSucceeded)} (${data.renewalSuccessRate.toFixed(1)}%)`;
            elements.valRenewalsFailed.textContent = `${formatNumber(data.renewalsFailed)} (${data.renewalFailureRate.toFixed(1)}%)`;
            elements.valRenewalsGrace.textContent = formatNumber(data.renewalsInGrace);
            elements.valRenewalsRecovery.textContent = data.renewalRecoveryRate.toFixed(1) + '%';
        } catch (err) {
            console.error('Failed to load renewals:', err);
        }
    }

    // Load Breakdowns
    async function loadBreakdowns() {
        try {
            // Plan Churn
            const plans = await RetentionAnalyticsApi.getByPlan(state.currency);
            if (plans && plans.length > 0) {
                elements.tbodyPlanChurn.innerHTML = plans.map(p => `
                    <tr>
                        <td><strong>${escapeHtml(p.planName)}</strong></td>
                        <td><span class="ret-status-badge ret-status-active">${escapeHtml(p.billingInterval)}</span></td>
                        <td>${formatNumber(p.activeSubscribers)}</td>
                        <td><span style="color:var(--ret-danger);font-weight:600;">${formatNumber(p.churnedSubscribers)}</span></td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                <span style="font-weight:600;">${p.churnRate.toFixed(1)}%</span>
                                <div class="ret-progress-bar"><div class="ret-progress-fill ret-progress-fill-danger" style="width:${Math.min(p.churnRate, 100)}%;"></div></div>
                            </div>
                        </td>
                        <td>${formatMoney(p.churnedMrr, state.currency)}</td>
                    </tr>
                `).join('');
            } else {
                elements.tbodyPlanChurn.innerHTML = '<tr><td colspan="6" style="text-align:center;color:var(--ret-text-muted);">No plan churn data available.</td></tr>';
            }

            // Segment Churn
            const segments = await RetentionAnalyticsApi.getBySegment(state.currency);
            if (segments && segments.length > 0) {
                elements.tbodySegmentChurn.innerHTML = segments.map(s => `
                    <tr>
                        <td><strong>${escapeHtml(s.segment)}</strong></td>
                        <td>${formatNumber(s.activeSubscribers)}</td>
                        <td><span style="color:var(--ret-danger);font-weight:600;">${formatNumber(s.churnedSubscribers)}</span></td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                <span style="font-weight:600;">${s.churnRate.toFixed(1)}%</span>
                                <div class="ret-progress-bar"><div class="ret-progress-fill ret-progress-fill-danger" style="width:${Math.min(s.churnRate, 100)}%;"></div></div>
                            </div>
                        </td>
                        <td>${formatMoney(s.churnedMrr, state.currency)}</td>
                    </tr>
                `).join('');
            } else {
                elements.tbodySegmentChurn.innerHTML = '<tr><td colspan="5" style="text-align:center;color:var(--ret-text-muted);">No segment churn data available.</td></tr>';
            }
        } catch (err) {
            console.error('Failed to load breakdowns:', err);
        }
    }

    // Load Snapshots
    async function loadSnapshots() {
        try {
            const snapshots = await RetentionAnalyticsApi.getSnapshots();
            if (snapshots && snapshots.length > 0) {
                elements.tbodySnapshots.innerHTML = snapshots.map(snap => `
                    <tr>
                        <td><strong>${escapeHtml(snap.snapshotDate)}</strong></td>
                        <td>${escapeHtml(snap.periodType)}</td>
                        <td><span class="ret-status-badge ret-status-active">${escapeHtml(snap.cohortType)}</span></td>
                        <td style="color:var(--ret-danger);font-weight:600;">${Number(snap.customerChurnRate).toFixed(2)}%</td>
                        <td>${Number(snap.subscriptionChurnRate).toFixed(2)}%</td>
                        <td style="color:var(--ret-success);font-weight:600;">${Number(snap.customerRetentionRate).toFixed(2)}%</td>
                        <td>${Number(snap.renewalSuccessRate).toFixed(2)}%</td>
                        <td style="color:#38BDF8;font-weight:600;">${Number(snap.netRevenueRetentionRate).toFixed(2)}%</td>
                        <td><span class="ret-status-badge ret-status-active">${escapeHtml(snap.dataCompleteness)}</span></td>
                    </tr>
                `).join('');
            } else {
                elements.tbodySnapshots.innerHTML = '<tr><td colspan="9" style="text-align:center;color:var(--ret-text-muted);">No snapshots generated yet.</td></tr>';
            }
        } catch (err) {
            console.error('Failed to load snapshots:', err);
        }
    }

    // Load Drilldown
    async function loadDrilldown() {
        try {
            elements.tbodyDrilldown.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--ret-text-muted);">Loading drilldown data...</td></tr>';
            const res = await RetentionAnalyticsApi.getDrilldown(
                state.drilldown.status,
                state.drilldown.page,
                state.drilldown.size
            );

            if (res && res.content && res.content.length > 0) {
                state.drilldown.totalPages = res.totalPages || 1;
                elements.drilldownPageInfo.textContent = `Page ${res.number + 1} of ${res.totalPages} (${res.totalElements} records)`;
                elements.btnDrilldownPrev.disabled = res.first;
                elements.btnDrilldownNext.disabled = res.last;

                elements.tbodyDrilldown.innerHTML = res.content.map(sub => `
                    <tr>
                        <td><code>#${sub.subscriptionId}</code></td>
                        <td>${sub.billingAccountId ? '#' + sub.billingAccountId : '–'}</td>
                        <td><strong>${escapeHtml(sub.planName)}</strong></td>
                        <td><span class="ret-status-badge ret-status-active">${escapeHtml(sub.billingInterval)}</span></td>
                        <td>${escapeHtml(sub.subscriberType)}</td>
                        <td><span style="color:var(--ret-primary-light);font-weight:600;">${formatMoney(sub.normalizedMrr, sub.currency)}</span></td>
                        <td><span style="font-size:0.8125rem;color:var(--ret-text-muted);">${escapeHtml(sub.cancellationReason)}</span></td>
                        <td>${sub.canceledAt ? sub.canceledAt.slice(0, 10) : '–'}</td>
                    </tr>
                `).join('');
            } else {
                elements.tbodyDrilldown.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--ret-text-muted);">No records found matching criteria.</td></tr>';
                elements.drilldownPageInfo.textContent = 'Page 1 of 1 (0 records)';
                elements.btnDrilldownPrev.disabled = true;
                elements.btnDrilldownNext.disabled = true;
            }
        } catch (err) {
            console.error('Failed to load drilldown:', err);
            showToast('Failed to load drilldown: ' + (err.message || 'Server error'), 'error');
        }
    }

    function openDrilldownModal() {
        elements.modalDrilldown.classList.add('active');
        state.drilldown.page = 0;
        loadDrilldown();
    }

    function closeDrilldownModal() {
        elements.modalDrilldown.classList.remove('active');
    }

    // CSV Export
    async function handleExportCsv() {
        try {
            showToast('Preparing retention & cohort analytics CSV export...', 'info');
            const blob = await RetentionAnalyticsApi.exportReport(state.period, state.currency);
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.style.display = 'none';
            a.href = url;
            a.download = `retention_analytics_${state.currency}_${state.period}_${new Date().toISOString().slice(0, 10)}.csv`;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(url);
            a.remove();
            showToast('CSV export downloaded successfully.', 'success');
        } catch (err) {
            console.error('Export CSV failed:', err);
            showToast('Export failed: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Generate Snapshot Now
    async function handleGenerateSnapshot() {
        const todayStr = new Date().toISOString().slice(0, 10);
        if (!confirm(`Generate authoritative retention metric snapshot for ${todayStr}?`)) {
            return;
        }

        try {
            showToast('Calculating and persisting retention metric snapshot...', 'info');
            const payload = {
                snapshotDate: todayStr,
                periodType: 'MONTHLY',
                cohortType: state.cohortType
            };
            const result = await RetentionAnalyticsApi.generateSnapshot(payload);
            showToast(`Snapshot generated successfully! (Cust. Churn: ${Number(result.customerChurnRate).toFixed(2)}%)`, 'success');
            loadSnapshots();
        } catch (err) {
            console.error('Failed to generate snapshot:', err);
            showToast('Snapshot generation failed: ' + (err.message || 'Server error'), 'error');
        }
    }

    function escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }

    function setupEventListeners() {
        elements.filterPeriod.addEventListener('change', (e) => {
            state.period = e.target.value;
            loadSummary();
            loadRenewals();
        });

        elements.filterCurrency.addEventListener('change', (e) => {
            state.currency = e.target.value;
            loadSummary();
            loadCohortMatrix();
            loadBreakdowns();
        });

        elements.cohortFilterType.addEventListener('change', (e) => {
            state.cohortType = e.target.value;
            loadCohortMatrix();
        });

        elements.cohortFilterLookback.addEventListener('change', (e) => {
            state.lookbackMonths = parseInt(e.target.value, 10);
            loadCohortMatrix();
        });

        elements.btnRefresh.addEventListener('click', () => {
            loadSummary();
            loadCohortMatrix();
            loadRenewals();
            loadBreakdowns();
            loadSnapshots();
            showToast('Metrics refreshed.', 'info');
        });

        elements.btnExportCsv.addEventListener('click', handleExportCsv);
        elements.btnGenerateSnapshot.addEventListener('click', handleGenerateSnapshot);

        // Drilldown
        elements.cardSubChurn.addEventListener('click', openDrilldownModal);
        elements.btnCloseDrilldown.addEventListener('click', closeDrilldownModal);
        elements.modalDrilldown.addEventListener('click', (e) => {
            if (e.target === elements.modalDrilldown) closeDrilldownModal();
        });

        elements.drilldownFilterStatus.addEventListener('change', (e) => {
            state.drilldown.status = e.target.value;
            state.drilldown.page = 0;
            loadDrilldown();
        });

        elements.btnDrilldownPrev.addEventListener('click', () => {
            if (state.drilldown.page > 0) {
                state.drilldown.page--;
                loadDrilldown();
            }
        });

        elements.btnDrilldownNext.addEventListener('click', () => {
            if (state.drilldown.page < state.drilldown.totalPages - 1) {
                state.drilldown.page++;
                loadDrilldown();
            }
        });
    }

    function init() {
        setupEventListeners();
        loadSummary();
        loadCohortMatrix();
        loadRenewals();
        loadBreakdowns();
        loadSnapshots();
    }

    document.addEventListener('DOMContentLoaded', init);
})();
