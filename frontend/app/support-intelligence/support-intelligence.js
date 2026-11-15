/**
 * HirrApp Module 98: SLA, Resolution, Escalation & Customer Experience Intelligence Frontend Controller
 */
import { SupportIntelligenceApi } from './support-intelligence.api.js';

class SupportIntelligenceController {

    constructor() {
        this.currentTab = 'sla';
        this.cache = {};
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

        // Filter controls
        const btnApply = document.getElementById('btnApplyFilter');
        if (btnApply) {
            btnApply.addEventListener('click', () => {
                this.cache = {};
                this.loadActiveTab();
            });
        }

        const btnReset = document.getElementById('btnResetFilter');
        if (btnReset) {
            btnReset.addEventListener('click', () => {
                const presetEl = document.getElementById('filterPreset');
                if (presetEl) presetEl.value = 'LAST_30_DAYS';
                const companyEl = document.getElementById('filterCompany');
                if (companyEl) companyEl.value = '';
                this.cache = {};
                this.loadActiveTab();
            });
        }

        // Metric catalog modal
        const btnCatalog = document.getElementById('btnMetricCatalog');
        const modal = document.getElementById('metricCatalogModal');
        const modalClose = document.getElementById('modalCloseBtn');

        if (btnCatalog && modal) {
            btnCatalog.addEventListener('click', () => {
                modal.classList.add('active');
                this.loadMetricCatalog();
            });
        }

        if (modalClose && modal) {
            modalClose.addEventListener('click', () => {
                modal.classList.remove('active');
            });
        }

        if (modal) {
            modal.addEventListener('click', (e) => {
                if (e.target === modal) {
                    modal.classList.remove('active');
                }
            });
        }
    }

    getFilterParams() {
        const presetEl = document.getElementById('filterPreset');
        const companyEl = document.getElementById('filterCompany');
        return {
            preset: presetEl ? presetEl.value : 'LAST_30_DAYS',
            companyId: companyEl ? companyEl.value.trim() : undefined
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
            case 'sla':
                this.loadSlaTab(params);
                break;
            case 'resolution':
                this.loadResolutionTab(params);
                break;
            case 'escalations':
                this.loadEscalationsTab(params);
                break;
            case 'experience':
                this.loadExperienceTab(params);
                break;
            case 'crossdomain':
                this.loadCrossDomainTab(params);
                break;
        }
    }

    async loadSlaTab(params) {
        try {
            const overview = await SupportIntelligenceApi.getSlaOverview(params);
            if (overview) {
                const rateEl = document.getElementById('valSlaComplianceRate');
                if (rateEl) {
                    rateEl.textContent = overview.complianceRate != null ? `${overview.complianceRate.toFixed(1)}%` : '--%';
                    rateEl.className = 'metric-value ' + (overview.complianceRate >= 90 ? 'metric-rate-good' : overview.complianceRate >= 75 ? 'metric-rate-warning' : 'metric-rate-danger');
                }
                const compliantEl = document.getElementById('valSlaCompliant');
                if (compliantEl) compliantEl.textContent = overview.compliantTickets != null ? overview.compliantTickets.toLocaleString() : '0';
                const breachedEl = document.getElementById('valSlaBreached');
                if (breachedEl) breachedEl.textContent = overview.breachedTickets != null ? overview.breachedTickets.toLocaleString() : '0';
                const excludedEl = document.getElementById('valSlaExcluded');
                if (excludedEl) excludedEl.textContent = overview.excludedUnknownOutcomeCount != null ? overview.excludedUnknownOutcomeCount.toLocaleString() : '0';
            }

            const breakdown = await SupportIntelligenceApi.getSlaBreakdown(params);
            const tbody = document.getElementById('slaPriorityTableBody');
            const prioMap = breakdown ? (breakdown.byPriority || breakdown.breakdownByPriority) : null;
            if (tbody && prioMap) {
                const entries = Object.entries(prioMap);
                if (entries.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" class="empty-state">No SLA records for selected scope.</td></tr>';
                } else {
                    tbody.innerHTML = entries.map(([prio, data]) => {
                        const total = data.eligibleCount != null ? data.eligibleCount : (data.totalEvaluated || 0);
                        const comp = data.compliantCount != null ? data.compliantCount : (data.compliant || 0);
                        const breach = data.breachedCount != null ? data.breachedCount : (data.breached || 0);
                        const rate = data.complianceRatePercent != null ? data.complianceRatePercent : data.rate;
                        return `
                            <tr>
                                <td><strong>${prio}</strong></td>
                                <td>${total}</td>
                                <td>${comp}</td>
                                <td>${breach}</td>
                                <td><span class="badge ${rate >= 90 ? 'badge-env' : 'badge-module'}">${rate != null ? rate.toFixed(1) + '%' : 'N/A'}</span></td>
                            </tr>
                        `;
                    }).join('');
                }
            }

            const trends = await SupportIntelligenceApi.getSlaTrends(params);
            const trendsTbody = document.getElementById('slaTrendsTableBody');
            const trendPoints = trends ? (trends.datapoints || trends.buckets) : null;
            if (trendsTbody && trendPoints) {
                if (trendPoints.length === 0) {
                    trendsTbody.innerHTML = '<tr><td colspan="5" class="empty-state">No trend intervals available.</td></tr>';
                } else {
                    trendsTbody.innerHTML = trendPoints.slice(-7).map(b => {
                        const total = b.eligibleCount != null ? b.eligibleCount : (b.totalEvaluated || 0);
                        const comp = b.compliantCount != null ? b.compliantCount : (b.compliant || 0);
                        const breach = b.breachedCount != null ? b.breachedCount : (b.breached || 0);
                        const rate = b.complianceRatePercent != null ? b.complianceRatePercent : b.complianceRate;
                        return `
                            <tr>
                                <td>${b.bucketLabel || b.startTime?.substring(0, 10) || 'Period'}</td>
                                <td>${total}</td>
                                <td>${comp}</td>
                                <td>${breach}</td>
                                <td>${rate != null ? rate.toFixed(1) + '%' : 'N/A'}</td>
                            </tr>
                        `;
                    }).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load SLA intelligence data:', err);
        }
    }

    async loadResolutionTab(params) {
        try {
            const data = await SupportIntelligenceApi.getResolutionIntelligence(params);
            if (!data) return;

            const meanEl = document.getElementById('valMeanResolution');
            if (meanEl) meanEl.textContent = data.meanResolutionDurationHours != null ? `${data.meanResolutionDurationHours.toFixed(1)} hrs` : '-- hrs';

            const medianEl = document.getElementById('valMedianResolution');
            if (medianEl) medianEl.textContent = data.medianResolutionDurationHours != null ? `${data.medianResolutionDurationHours.toFixed(1)} hrs` : '-- hrs';

            const fcrRateEl = document.getElementById('valFcrRate');
            if (fcrRateEl) fcrRateEl.textContent = data.firstContactResolutionRate != null ? `${data.firstContactResolutionRate.toFixed(1)}%` : '--%';

            const fcrCountEl = document.getElementById('valFcrCount');
            if (fcrCountEl) fcrCountEl.textContent = `${data.singleTouchResolutions || 0} / ${data.totalResolvedTickets || 0} tickets`;

            const reopenRateEl = document.getElementById('valReopenRate');
            if (reopenRateEl) reopenRateEl.textContent = data.reopeningRate != null ? `${data.reopeningRate.toFixed(1)}%` : '--%';

            const reopenCountEl = document.getElementById('valReopenCount');
            if (reopenCountEl) reopenCountEl.textContent = `${data.reopenedTicketCount || 0} reopened tickets`;

            const totalResEl = document.getElementById('rowTotalResolved');
            if (totalResEl) totalResEl.textContent = data.totalResolvedTickets != null ? data.totalResolvedTickets.toLocaleString() : '0';

            const singleEl = document.getElementById('rowSingleTouch');
            if (singleEl) singleEl.textContent = data.singleTouchResolutions != null ? data.singleTouchResolutions.toLocaleString() : '0';

            const singleRateEl = document.getElementById('rowSingleTouchRate');
            if (singleRateEl) singleRateEl.textContent = data.firstContactResolutionRate != null ? `${data.firstContactResolutionRate.toFixed(1)}%` : '0%';

            const multiEl = document.getElementById('rowMultiTouch');
            if (multiEl) multiEl.textContent = data.multiTouchResolutions != null ? data.multiTouchResolutions.toLocaleString() : '0';

            const multiRateEl = document.getElementById('rowMultiTouchRate');
            if (multiRateEl) {
                const mRate = data.totalResolvedTickets > 0 ? (data.multiTouchResolutions / data.totalResolvedTickets * 100) : 0;
                multiRateEl.textContent = `${mRate.toFixed(1)}%`;
            }

            const reopEl = document.getElementById('rowReopened');
            if (reopEl) reopEl.textContent = data.reopenedTicketCount != null ? data.reopenedTicketCount.toLocaleString() : '0';

            const reopRateEl = document.getElementById('rowReopenedRate');
            if (reopRateEl) reopRateEl.textContent = data.reopeningRate != null ? `${data.reopeningRate.toFixed(1)}%` : '0%';
        } catch (err) {
            console.error('Failed to load resolution intelligence:', err);
        }
    }

    async loadEscalationsTab(params) {
        try {
            const data = await SupportIntelligenceApi.getEscalationIntelligence(params);
            if (!data) return;

            const rateEl = document.getElementById('valEscalationRate');
            if (rateEl) rateEl.textContent = data.escalationRate != null ? `${data.escalationRate.toFixed(1)}%` : '--%';

            const eventsEl = document.getElementById('valEscalationEvents');
            if (eventsEl) eventsEl.textContent = data.totalEscalationEvents != null ? data.totalEscalationEvents.toLocaleString() : '0';

            const breachRateEl = document.getElementById('valEscalatedBreachRate');
            if (breachRateEl) breachRateEl.textContent = data.breachRateAmongEscalated != null ? `${data.breachRateAmongEscalated.toFixed(1)}%` : '--%';

            const reopenRateEl = document.getElementById('valEscalatedReopenRate');
            if (reopenRateEl) reopenRateEl.textContent = data.reopenRateAmongEscalated != null ? `${data.reopenRateAmongEscalated.toFixed(1)}%` : '--%';

            const tbody = document.getElementById('escalationReasonsTableBody');
            if (tbody && data.breakdownByReason) {
                const entries = Object.entries(data.breakdownByReason);
                if (entries.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="3" class="empty-state">No escalations recorded in this period.</td></tr>';
                } else {
                    const total = data.totalEscalationEvents || 1;
                    tbody.innerHTML = entries.map(([reason, count]) => `
                        <tr>
                            <td><strong>${reason}</strong></td>
                            <td>${count}</td>
                            <td>${((count / total) * 100).toFixed(1)}%</td>
                        </tr>
                    `).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load escalation intelligence:', err);
        }
    }

    async loadExperienceTab(params) {
        try {
            const data = await SupportIntelligenceApi.getCustomerExperienceOverview(params);
            if (!data) return;

            const csatAvgEl = document.getElementById('valCsatAverage');
            if (csatAvgEl) csatAvgEl.textContent = data.averageCsat != null ? `${data.averageCsat.toFixed(2)} / 5.0` : '-- / 5.0';

            const csatRespEl = document.getElementById('valCsatResponses');
            if (csatRespEl) csatRespEl.textContent = `${data.totalCsatResponses || 0} responses`;

            const posRateEl = document.getElementById('valCsatPositiveRate');
            if (posRateEl) posRateEl.textContent = data.positiveCsatRate != null ? `${data.positiveCsatRate.toFixed(1)}%` : '--%';

            const cesAvgEl = document.getElementById('valCesAverage');
            if (cesAvgEl) cesAvgEl.textContent = data.averageCes != null ? `${data.averageCes.toFixed(2)} / 5.0` : '-- / 5.0';

            const cesRespEl = document.getElementById('valCesResponses');
            if (cesRespEl) cesRespEl.textContent = `${data.totalCesResponses || 0} responses`;

            const repeatRateEl = document.getElementById('valRepeatContactRate');
            if (repeatRateEl) repeatRateEl.textContent = data.repeatContactRate != null ? `${data.repeatContactRate.toFixed(1)}%` : '--%';

            const repeatCountEl = document.getElementById('valRepeatContactCount');
            if (repeatCountEl) repeatCountEl.textContent = `${data.repeatContactCount || 0} repeat contacts`;

            const tbody = document.getElementById('experienceDistributionTableBody');
            if (tbody) {
                const total = (data.positiveCsatCount || 0) + (data.neutralCsatCount || 0) + (data.negativeCsatCount || 0);
                tbody.innerHTML = `
                    <tr>
                        <td><strong style="color: var(--success)">Positive Satisfaction (Rating 4-5)</strong></td>
                        <td>${data.positiveCsatCount || 0}</td>
                        <td>${total > 0 ? ((data.positiveCsatCount / total) * 100).toFixed(1) + '%' : '0%'}</td>
                        <td><span class="badge badge-env">Positive</span></td>
                    </tr>
                    <tr>
                        <td><strong style="color: var(--warning)">Neutral Satisfaction (Rating 3)</strong></td>
                        <td>${data.neutralCsatCount || 0}</td>
                        <td>${total > 0 ? ((data.neutralCsatCount / total) * 100).toFixed(1) + '%' : '0%'}</td>
                        <td><span class="badge badge-phase">Neutral</span></td>
                    </tr>
                    <tr>
                        <td><strong style="color: var(--danger)">Negative Satisfaction (Rating 1-2)</strong></td>
                        <td>${data.negativeCsatCount || 0}</td>
                        <td>${total > 0 ? ((data.negativeCsatCount / total) * 100).toFixed(1) + '%' : '0%'}</td>
                        <td><span class="badge badge-module">Negative</span></td>
                    </tr>
                `;
            }
        } catch (err) {
            console.error('Failed to load customer experience intelligence:', err);
        }
    }

    async loadCrossDomainTab(params) {
        try {
            const data = await SupportIntelligenceApi.getCrossDomainAnalysis(params);
            if (!data) return;

            const breachEl = document.getElementById('valCsatOnBreach');
            if (breachEl) breachEl.textContent = data.csatOnSlaBreached != null ? `${data.csatOnSlaBreached.toFixed(2)} / 5.0` : 'N/A';

            const escEl = document.getElementById('valCsatOnEscalated');
            if (escEl) escEl.textContent = data.csatOnEscalated != null ? `${data.csatOnEscalated.toFixed(2)} / 5.0` : 'N/A';

            const reopenEl = document.getElementById('valCsatOnReopened');
            if (reopenEl) reopenEl.textContent = data.csatOnReopened != null ? `${data.csatOnReopened.toFixed(2)} / 5.0` : 'N/A';

            const cesEscEl = document.getElementById('valCesOnEscalated');
            if (cesEscEl) cesEscEl.textContent = data.cesOnEscalated != null ? `${data.cesOnEscalated.toFixed(2)} / 5.0` : 'N/A';

            const sCsat = document.getElementById('crossSlaCsat');
            if (sCsat) sCsat.textContent = `Breached: ${data.csatOnSlaBreached != null ? data.csatOnSlaBreached.toFixed(2) : 'N/A'} vs Compliant: ${data.csatOnSlaCompliant != null ? data.csatOnSlaCompliant.toFixed(2) : 'N/A'}`;

            const eCsat = document.getElementById('crossEscCsat');
            if (eCsat) eCsat.textContent = `Escalated: ${data.csatOnEscalated != null ? data.csatOnEscalated.toFixed(2) : 'N/A'} vs Non-Escalated: ${data.csatOnNonEscalated != null ? data.csatOnNonEscalated.toFixed(2) : 'N/A'}`;

            const rCsat = document.getElementById('crossReopenCsat');
            if (rCsat) rCsat.textContent = `Reopened: ${data.csatOnReopened != null ? data.csatOnReopened.toFixed(2) : 'N/A'} vs Non-Reopened: ${data.csatOnNonReopened != null ? data.csatOnNonReopened.toFixed(2) : 'N/A'}`;

            const eCes = document.getElementById('crossEscCes');
            if (eCes) eCes.textContent = `Escalated CES: ${data.cesOnEscalated != null ? data.cesOnEscalated.toFixed(2) : 'N/A'}`;
        } catch (err) {
            console.error('Failed to load cross-domain intelligence:', err);
        }
    }

    async loadMetricCatalog() {
        const container = document.getElementById('metricDefinitionsList');
        if (!container) return;
        try {
            const defs = await SupportIntelligenceApi.getMetricDefinitions();
            if (!defs || defs.length === 0) {
                container.innerHTML = '<div class="empty-state">No metric definitions registered.</div>';
                return;
            }
            container.innerHTML = `
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Metric Name</th>
                            <th>Domain</th>
                            <th>Formula</th>
                            <th>Target Direction</th>
                            <th>Description</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${defs.map(d => `
                            <tr>
                                <td><strong>${d.metricName}</strong></td>
                                <td><span class="badge badge-module">${d.domain}</span></td>
                                <td><code style="font-family: var(--font-mono); font-size: 11px;">${d.formula || 'N/A'}</code></td>
                                <td><span class="badge ${d.targetDirection === 'HIGHER_IS_BETTER' ? 'badge-env' : d.targetDirection === 'LOWER_IS_BETTER' ? 'badge-phase' : 'badge-module'}">${d.targetDirection}</span></td>
                                <td>${d.description}</td>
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
    const controller = new SupportIntelligenceController();
    controller.init();
});

