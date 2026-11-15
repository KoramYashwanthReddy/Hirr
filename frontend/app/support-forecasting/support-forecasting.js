/**
 * HirrApp Module 99: Demand Forecasting, Capacity Planning & Recurring Problems Frontend Controller
 */
import { SupportForecastingApi } from './support-forecasting.api.js';

class SupportForecastingController {

    constructor() {
        this.currentTab = 'forecast';
        this.selectedCandidateKey = null;
    }

    init() {
        this.bindEvents();
        this.loadActiveTab();
    }

    bindEvents() {
        // Tab switching
        document.querySelectorAll('.tab-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const targetTab = e.target.getAttribute('data-tab');
                this.switchTab(targetTab);
            });
        });

        // Filter apply/reset
        const btnApply = document.getElementById('btnApplyFilter');
        if (btnApply) {
            btnApply.addEventListener('click', () => {
                this.loadActiveTab();
            });
        }

        const btnReset = document.getElementById('btnResetFilter');
        if (btnReset) {
            btnReset.addEventListener('click', () => {
                const hEl = document.getElementById('filterHorizon');
                if (hEl) hEl.value = '14';
                const mEl = document.getElementById('filterMethod');
                if (mEl) mEl.value = 'MOVING_AVERAGE';
                const dEl = document.getElementById('filterDimension');
                if (dEl) dEl.value = 'OVERALL';
                const cEl = document.getElementById('filterCompany');
                if (cEl) cEl.value = '';
                this.loadActiveTab();
            });
        }

        // Scenario simulator action
        const btnRunScen = document.getElementById('btnRunScenario');
        if (btnRunScen) {
            btnRunScen.addEventListener('click', () => {
                this.runScenario();
            });
        }

        // Metric catalog modal
        const btnCatalog = document.getElementById('btnMetricCatalog');
        const catModal = document.getElementById('metricCatalogModal');
        const catClose = document.getElementById('modalCloseBtn');

        if (btnCatalog && catModal) {
            btnCatalog.addEventListener('click', () => {
                catModal.classList.add('active');
                this.loadMetricCatalog();
            });
        }
        if (catClose && catModal) {
            catClose.addEventListener('click', () => catModal.classList.remove('active'));
        }
        if (catModal) {
            catModal.addEventListener('click', (e) => {
                if (e.target === catModal) catModal.classList.remove('active');
            });
        }

        // Review modal actions
        const revModal = document.getElementById('candidateReviewModal');
        const revClose = document.getElementById('modalReviewCloseBtn');
        const btnConfirm = document.getElementById('btnConfirmCandidate');
        const btnReject = document.getElementById('btnRejectCandidate');

        if (revClose && revModal) {
            revClose.addEventListener('click', () => revModal.classList.remove('active'));
        }
        if (revModal) {
            revModal.addEventListener('click', (e) => {
                if (e.target === revModal) revModal.classList.remove('active');
            });
        }

        if (btnConfirm) {
            btnConfirm.addEventListener('click', () => this.submitCandidateReview('CONFIRM'));
        }
        if (btnReject) {
            btnReject.addEventListener('click', () => this.submitCandidateReview('REJECT'));
        }
    }

    getFilterParams() {
        const hEl = document.getElementById('filterHorizon');
        const mEl = document.getElementById('filterMethod');
        const dEl = document.getElementById('filterDimension');
        const cEl = document.getElementById('filterCompany');
        return {
            horizonDays: hEl ? parseInt(hEl.value, 10) : 14,
            method: mEl ? mEl.value : 'MOVING_AVERAGE',
            dimension: dEl ? dEl.value : 'OVERALL',
            companyId: cEl ? cEl.value.trim() : undefined
        };
    }

    switchTab(tabId) {
        this.currentTab = tabId;
        document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

        const activeBtn = document.querySelector(`.tab-btn[data-tab="${tabId}"]`);
        if (activeBtn) activeBtn.classList.add('active');

        const activeContent = document.getElementById(`tab-${tabId}`);
        if (activeContent) activeContent.classList.add('active');

        this.loadActiveTab();
    }

    loadActiveTab() {
        const params = this.getFilterParams();
        switch (this.currentTab) {
            case 'forecast':
                this.loadForecastTab(params);
                break;
            case 'accuracy':
                this.loadAccuracyTab(params);
                break;
            case 'capacity':
                this.loadCapacityTab(params);
                break;
            case 'scenarios':
                this.runScenario();
                break;
            case 'recurring':
                this.loadRecurringTab(params);
                break;
        }
    }

    async loadForecastTab(params) {
        try {
            const data = await SupportForecastingApi.getDemandForecast(params);
            if (!data) return;

            const total = data.forecastPoints ? data.forecastPoints.reduce((sum, p) => sum + p.predictedDemand, 0) : 0;
            const avgDaily = data.horizonDays > 0 ? (total / data.horizonDays) : 0;

            const totEl = document.getElementById('valTotalIntake');
            if (totEl) totEl.textContent = Math.round(total).toLocaleString();

            const horizEl = document.getElementById('valIntakeHorizon');
            if (horizEl) horizEl.textContent = `Next ${data.horizonDays} days`;

            const dailyEl = document.getElementById('valDailyIntake');
            if (dailyEl) dailyEl.textContent = `${avgDaily.toFixed(1)} / day`;

            const methEl = document.getElementById('valForecastingMethod');
            if (methEl) methEl.textContent = `Method: ${data.forecastingMethod}`;

            const calEl = document.getElementById('valPredictionCalibrated');
            if (calEl) {
                calEl.textContent = data.predictionIntervalCalibrated ? 'Calibrated (95%)' : 'Uncalibrated';
                calEl.className = 'metric-value ' + (data.predictionIntervalCalibrated ? 'metric-rate-good' : 'metric-rate-warning');
            }

            const sampEl = document.getElementById('valSampleSizeDays');
            if (sampEl) sampEl.textContent = `${data.historicalSampleSizeDays || 0} days`;

            const tbody = document.getElementById('forecastTableBody');
            if (tbody && data.forecastPoints) {
                if (data.forecastPoints.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" class="empty-state">No forecast projections generated.</td></tr>';
                } else {
                    tbody.innerHTML = data.forecastPoints.map(p => `
                        <tr>
                            <td><strong>${p.date}</strong></td>
                            <td>${p.predictedDemand.toFixed(1)}</td>
                            <td>${p.lowerBound != null ? p.lowerBound.toFixed(1) : 'N/A'}</td>
                            <td>${p.upperBound != null ? p.upperBound.toFixed(1) : 'N/A'}</td>
                            <td><span class="badge badge-env">Predicted</span></td>
                        </tr>
                    `).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load demand forecast:', err);
        }
    }

    async loadAccuracyTab(params) {
        try {
            const data = await SupportForecastingApi.getForecastEvaluation({
                method: params.method,
                horizonDays: params.horizonDays,
                companyId: params.companyId
            });
            if (!data) return;

            const maeEl = document.getElementById('valEvalMae');
            if (maeEl) maeEl.textContent = data.mae != null ? data.mae.toFixed(1) : '--';

            const baseMaeEl = document.getElementById('valEvalBaseMae');
            if (baseMaeEl) baseMaeEl.textContent = `vs Baseline MAE: ${data.baselineMae != null ? data.baselineMae.toFixed(1) : '--'}`;

            const rmseEl = document.getElementById('valEvalRmse');
            if (rmseEl) rmseEl.textContent = data.rmse != null ? data.rmse.toFixed(1) : '--';

            const baseRmseEl = document.getElementById('valEvalBaseRmse');
            if (baseRmseEl) baseRmseEl.textContent = `vs Baseline RMSE: ${data.baselineRmse != null ? data.baselineRmse.toFixed(1) : '--'}`;

            const wapeEl = document.getElementById('valEvalWape');
            if (wapeEl) wapeEl.textContent = data.wapePercent != null ? `${data.wapePercent.toFixed(1)}%` : '--%';

            const winEl = document.getElementById('valEvalWindow');
            if (winEl) winEl.textContent = `${data.testWindowDays || 0} days`;

            const tbody = document.getElementById('evalTableBody');
            if (tbody && data.evaluationPoints) {
                if (data.evaluationPoints.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" class="empty-state">No evaluation holdout records available.</td></tr>';
                } else {
                    tbody.innerHTML = data.evaluationPoints.map(p => {
                        const err = Math.abs(p.actual - p.predicted);
                        return `
                            <tr>
                                <td><strong>${p.date}</strong></td>
                                <td>${p.actual.toFixed(0)}</td>
                                <td>${p.predicted.toFixed(1)}</td>
                                <td>${p.baseline.toFixed(1)}</td>
                                <td><span class="badge ${err <= 2 ? 'badge-env' : 'badge-module'}">${err.toFixed(1)}</span></td>
                            </tr>
                        `;
                    }).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load forecast evaluation:', err);
        }
    }

    async loadCapacityTab(params) {
        try {
            const data = await SupportForecastingApi.getCapacityOverview({
                companyId: params.companyId,
                horizonDays: params.horizonDays
            });
            if (!data) return;

            const blEl = document.getElementById('valCapBacklog');
            if (blEl) blEl.textContent = data.currentBacklog != null ? data.currentBacklog.toLocaleString() : '0';

            const tpEl = document.getElementById('valCapThroughput');
            if (tpEl) tpEl.textContent = `${data.historicalDailyThroughput != null ? data.historicalDailyThroughput.toFixed(1) : '--'} / day`;

            const gapEl = document.getElementById('valCapGap');
            if (gapEl) {
                gapEl.textContent = data.capacityGap != null ? (data.capacityGap >= 0 ? `+${data.capacityGap}` : `${data.capacityGap}`) : '--';
                gapEl.className = 'metric-value ' + (data.capacityGap >= 0 ? 'metric-rate-good' : 'metric-rate-danger');
            }

            const stEl = document.getElementById('valCapStatus');
            if (stEl) stEl.textContent = `Status: ${data.capacityStatus || 'N/A'}`;

            const prEl = document.getElementById('valCapPressure');
            if (prEl) {
                prEl.textContent = data.workloadPressureRatio != null ? data.workloadPressureRatio.toFixed(2) : '--';
                prEl.className = 'metric-value ' + (data.workloadPressureRatio > 1.3 ? 'metric-rate-danger' : 'metric-rate-good');
            }

            const tbody = document.getElementById('capacityTrajectoryTableBody');
            if (tbody && data.backlogTrajectory) {
                if (data.backlogTrajectory.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="4" class="empty-state">No trajectory points available.</td></tr>';
                } else {
                    tbody.innerHTML = data.backlogTrajectory.map(t => `
                        <tr>
                            <td><strong>${t.date}</strong></td>
                            <td>${t.projectedIntake.toFixed(1)}</td>
                            <td>${t.projectedResolutions.toFixed(1)}</td>
                            <td><strong style="color: ${t.projectedBacklog > data.currentBacklog ? 'var(--danger)' : 'var(--success)'}">${t.projectedBacklog.toFixed(1)}</strong></td>
                        </tr>
                    `).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load capacity overview:', err);
        }
    }

    async runScenario() {
        try {
            const adjEl = document.getElementById('scenThroughputAdj');
            const resEl = document.getElementById('scenAddResolvers');
            const perEl = document.getElementById('scenPerResolver');
            const params = this.getFilterParams();

            const scenarioReq = {
                throughputAdjustmentPercent: adjEl ? parseFloat(adjEl.value) : 0.0,
                additionalResolvers: resEl ? parseInt(resEl.value, 10) : 0,
                ticketsPerResolverPerDay: perEl ? parseFloat(perEl.value) : 6.0,
                horizonDays: params.horizonDays,
                companyId: params.companyId
            };

            const data = await SupportForecastingApi.simulateCapacityScenario(scenarioReq);
            if (!data) return;

            const baseEl = document.getElementById('valScenBaseBacklog');
            if (baseEl) baseEl.textContent = data.baselineProjectedBacklogAtHorizon != null ? data.baselineProjectedBacklogAtHorizon.toLocaleString() : '--';

            const simEl = document.getElementById('valScenSimBacklog');
            if (simEl) simEl.textContent = data.simulatedProjectedBacklogAtHorizon != null ? data.simulatedProjectedBacklogAtHorizon.toLocaleString() : '--';

            const netEl = document.getElementById('valScenNetImpact');
            if (netEl) {
                const impact = data.netBacklogImpact || 0;
                netEl.textContent = impact >= 0 ? `-${impact} tickets` : `+${Math.abs(impact)} tickets`;
                netEl.className = 'metric-value ' + (impact >= 0 ? 'metric-rate-good' : 'metric-rate-danger');
            }

            const outEl = document.getElementById('valScenOutcome');
            if (outEl) outEl.textContent = data.scenarioOutcome ? data.scenarioOutcome.replace('_', ' ') : '--';
        } catch (err) {
            console.error('Failed to simulate scenario:', err);
        }
    }

    async loadRecurringTab(params) {
        try {
            const data = await SupportForecastingApi.getRecurringIssues({ companyId: params.companyId });
            if (!data) return;

            const totEl = document.getElementById('valRecurTotal');
            if (totEl) totEl.textContent = data.totalRecurringIssues != null ? data.totalRecurringIssues.toLocaleString() : '0';

            const impEl = document.getElementById('valRecurImpacted');
            if (impEl) impEl.textContent = data.totalImpactedTickets != null ? data.totalImpactedTickets.toLocaleString() : '0';

            const candEl = document.getElementById('valRecurCandidates');
            if (candEl) candEl.textContent = data.candidateCount != null ? data.candidateCount.toLocaleString() : '0';

            const confEl = document.getElementById('valRecurConfirmed');
            if (confEl) confEl.textContent = data.confirmedProblemCount != null ? data.confirmedProblemCount.toLocaleString() : '0';

            const tbody = document.getElementById('recurringTableBody');
            if (tbody && data.issues) {
                if (data.issues.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="8" class="empty-state">No recurring issues detected.</td></tr>';
                } else {
                    tbody.innerHTML = data.issues.map(iss => `
                        <tr>
                            <td><code style="font-family: var(--font-mono); font-size: 11px;">${iss.issueKey}</code></td>
                            <td><strong>${iss.title}</strong></td>
                            <td>${iss.category}</td>
                            <td>${iss.ticketCount}</td>
                            <td><span class="badge ${iss.trendDirection === 'INCREASING' ? 'badge-module' : 'badge-env'}">${iss.trendDirection}</span></td>
                            <td><span class="badge ${iss.problemLinkStatus === 'LINKED_CONFIRMED' ? 'badge-env' : 'badge-phase'}">${iss.problemLinkStatus}</span></td>
                            <td><span class="badge ${iss.reviewStatus === 'CONFIRMED' ? 'badge-env' : iss.reviewStatus === 'REJECTED' ? 'badge-module' : 'badge-phase'}">${iss.reviewStatus || 'PENDING'}</span></td>
                            <td>
                                ${iss.isCandidate ? `<button class="btn btn-secondary btn-review-cand" data-key="${iss.issueKey}" style="padding: 4px 8px; font-size: 11px;">Review</button>` : `<span style="color: var(--text-muted); font-size: 11px;">Verified</span>`}
                            </td>
                        </tr>
                    `).join('');

                    // Bind review buttons
                    tbody.querySelectorAll('.btn-review-cand').forEach(b => {
                        b.addEventListener('click', (e) => {
                            const key = e.target.getAttribute('data-key');
                            this.openReviewModal(key);
                        });
                    });
                }
            }
        } catch (err) {
            console.error('Failed to load recurring issues:', err);
        }
    }

    openReviewModal(candidateKey) {
        this.selectedCandidateKey = candidateKey;
        const keyEl = document.getElementById('modalCandidateKeyText');
        if (keyEl) keyEl.textContent = candidateKey;
        const notesEl = document.getElementById('reviewNotes');
        if (notesEl) notesEl.value = '';
        const modal = document.getElementById('candidateReviewModal');
        if (modal) modal.classList.add('active');
    }

    async submitCandidateReview(action) {
        if (!this.selectedCandidateKey) return;
        const notesEl = document.getElementById('reviewNotes');
        const notes = notesEl ? notesEl.value.trim() : '';
        const params = this.getFilterParams();

        try {
            await SupportForecastingApi.reviewCandidateGroup({
                candidateKey: this.selectedCandidateKey,
                action: action,
                notes: notes,
                companyId: params.companyId
            });
            const modal = document.getElementById('candidateReviewModal');
            if (modal) modal.classList.remove('active');
            this.loadRecurringTab(params);
        } catch (err) {
            alert(`Review failed: ${err.message}`);
        }
    }

    async loadMetricCatalog() {
        const container = document.getElementById('metricDefinitionsList');
        if (!container) return;
        try {
            const defs = await SupportForecastingApi.getMetricDefinitions();
            if (!defs || defs.length === 0) {
                container.innerHTML = '<div class="empty-state">No metric definitions registered.</div>';
                return;
            }
            container.innerHTML = `
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Metric Name</th>
                            <th>Category</th>
                            <th>Formula</th>
                            <th>Description</th>
                            <th>Limitations</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${defs.map(d => `
                            <tr>
                                <td><strong>${d.displayName || d.metricKey}</strong></td>
                                <td><span class="badge badge-module">${d.category}</span></td>
                                <td><code style="font-family: var(--font-mono); font-size: 11px;">${d.formula || 'N/A'}</code></td>
                                <td>${d.description}</td>
                                <td style="color: var(--text-muted); font-size: 11px;">${d.limitations || 'None'}</td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            `;
        } catch (err) {
            container.innerHTML = `<div class="empty-state" style="color: var(--danger)">Failed to load definitions: ${err.message}</div>`;
        }
    }
}

// Auto bootstrap on DOM loaded
document.addEventListener('DOMContentLoaded', () => {
    const controller = new SupportForecastingController();
    controller.init();
});

