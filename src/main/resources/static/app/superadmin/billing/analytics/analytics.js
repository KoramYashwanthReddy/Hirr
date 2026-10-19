/**
 * Super Admin Revenue Metrics & MRR Analytics Dashboard Controller (Module 53)
 */
(function() {
    'use strict';

    // State management
    let state = {
        period: 'current_month',
        currency: 'INR',
        drilldown: {
            page: 0,
            size: 10,
            totalPages: 1,
            status: 'ACTIVE',
            planId: null
        }
    };

    // DOM Elements
    const elements = {
        filterPeriod: document.getElementById('filter-period'),
        filterCurrency: document.getElementById('filter-currency'),
        btnRefresh: document.getElementById('btn-refresh-metrics'),
        btnExportCsv: document.getElementById('btn-export-csv'),
        btnGenerateSnapshot: document.getElementById('btn-generate-snapshot'),
        chartCurrencyTag: document.getElementById('chart-currency-tag'),
        chartContainer: document.getElementById('chart-mrr-container'),

        // Metric values
        valMrr: document.getElementById('val-mrr'),
        valArr: document.getElementById('val-arr'),
        valNetNew: document.getElementById('val-net-new'),
        valNewMrr: document.getElementById('val-new-mrr'),
        valExpansionMrr: document.getElementById('val-expansion-mrr'),
        valContractionMrr: document.getElementById('val-contraction-mrr'),
        valChurnedMrr: document.getElementById('val-churned-mrr'),
        valActiveSubs: document.getElementById('val-active-subs'),
        valActiveAccounts: document.getElementById('val-active-accounts'),
        valArpa: document.getElementById('val-arpa'),

        // Tables
        tbodySegment: document.getElementById('tbody-segment-breakdown'),
        tbodyPlan: document.getElementById('tbody-plan-breakdown'),
        tbodyInterval: document.getElementById('tbody-interval-breakdown'),
        tbodySnapshots: document.getElementById('tbody-snapshots'),

        // Cards for drilldown triggers
        cardMrr: document.getElementById('card-mrr'),
        cardActiveSubs: document.getElementById('card-active-subs'),

        // Modal elements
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
        const symbols = {
            'INR': '₹',
            'USD': '$',
            'EUR': '€',
            'GBP': '£'
        };
        const symbol = symbols[currency] || (currency + ' ');
        return symbol + num.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function formatNumber(num) {
        if (num === undefined || num === null) return '-';
        return Number(num).toLocaleString();
    }

    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `rev-toast rev-toast-${type}`;
        toast.innerHTML = `
            <span>${message}</span>
            <button style="background:none;border:none;color:#94A3B8;cursor:pointer;margin-left:8px;" onclick="this.parentElement.remove()">&times;</button>
        `;
        elements.toastContainer.appendChild(toast);
        setTimeout(() => {
            if (toast.parentElement) toast.remove();
        }, 4000);
    }

    // Load Executive Summary
    async function loadSummary() {
        try {
            elements.valMrr.innerHTML = '<span style="color:#64748B;font-size:1.25rem;">Loading...</span>';
            const data = await RevenueAnalyticsApi.getSummary(state.period, state.currency);
            if (!data) return;

            elements.valMrr.textContent = formatMoney(data.mrr, data.currency);
            elements.valArr.textContent = formatMoney(data.arr, data.currency);
            elements.valNetNew.textContent = formatMoney(data.netNewMrr, data.currency);
            elements.valNewMrr.textContent = formatMoney(data.newMrr, data.currency);
            elements.valExpansionMrr.textContent = formatMoney(data.expansionMrr, data.currency);
            elements.valContractionMrr.textContent = formatMoney(data.contractionMrr, data.currency);
            elements.valChurnedMrr.textContent = formatMoney(data.churnedMrr, data.currency);
            elements.valActiveSubs.textContent = formatNumber(data.activeSubscriptionsCount);
            elements.valActiveAccounts.textContent = formatNumber(data.activeBillingAccountsCount);
            elements.valArpa.textContent = formatMoney(data.arpa, data.currency);
        } catch (err) {
            console.error('Failed to load revenue summary:', err);
            showToast('Failed to load executive summary: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Load MRR Run-Rate Trend & Render Dynamic SVG Chart
    async function loadTrends() {
        try {
            elements.chartContainer.innerHTML = '<div style="display:flex;justify-content:center;align-items:center;height:100%;color:var(--rev-text-muted);">Loading trend data...</div>';
            elements.chartCurrencyTag.textContent = `Currency: ${state.currency}`;

            const trends = await RevenueAnalyticsApi.getTrends(state.currency, 6);
            if (!trends || trends.length === 0) {
                elements.chartContainer.innerHTML = '<div style="display:flex;justify-content:center;align-items:center;height:100%;color:var(--rev-text-muted);">No trend data available for selected period.</div>';
                return;
            }

            renderSvgChart(trends);
        } catch (err) {
            console.error('Failed to load trends:', err);
            elements.chartContainer.innerHTML = '<div style="display:flex;justify-content:center;align-items:center;height:100%;color:var(--rev-danger);">Failed to load trend chart.</div>';
        }
    }

    // Dynamic Responsive SVG Chart Generator
    function renderSvgChart(data) {
        const width = 600;
        const height = 260;
        const padding = { top: 20, right: 30, bottom: 40, left: 65 };
        const innerWidth = width - padding.left - padding.right;
        const innerHeight = height - padding.top - padding.bottom;

        const maxMrr = Math.max(...data.map(d => Number(d.mrr) || 0), 100);
        const yMax = maxMrr * 1.15; // 15% headroom

        // Points
        const points = data.map((d, i) => {
            const x = padding.left + (i / Math.max(data.length - 1, 1)) * innerWidth;
            const y = padding.top + innerHeight - ((Number(d.mrr) || 0) / yMax) * innerHeight;
            return { x, y, ...d };
        });

        // Path string
        let pathD = '';
        points.forEach((p, i) => {
            if (i === 0) pathD += `M ${p.x} ${p.y}`;
            else pathD += ` L ${p.x} ${p.y}`;
        });

        // Area under curve
        const areaD = `${pathD} L ${points[points.length - 1].x} ${padding.top + innerHeight} L ${points[0].x} ${padding.top + innerHeight} Z`;

        // Y-axis gridlines & ticks
        const yTicks = [0, yMax * 0.25, yMax * 0.5, yMax * 0.75, yMax];
        let gridHtml = '';
        yTicks.forEach(tickVal => {
            const y = padding.top + innerHeight - (tickVal / yMax) * innerHeight;
            gridHtml += `
                <line x1="${padding.left}" y1="${y}" x2="${width - padding.right}" y2="${y}" stroke="rgba(255,255,255,0.06)" stroke-dasharray="3,3" />
                <text x="${padding.left - 8}" y="${y + 4}" fill="#64748B" font-size="10" text-anchor="end">${Math.round(tickVal).toLocaleString()}</text>
            `;
        });

        // X-axis labels
        let xHtml = '';
        points.forEach(p => {
            xHtml += `<text x="${p.x}" y="${height - 12}" fill="#94A3B8" font-size="11" text-anchor="middle">${p.period}</text>`;
        });

        // Dots & hover tooltips
        let dotsHtml = '';
        points.forEach(p => {
            dotsHtml += `
                <circle cx="${p.x}" cy="${p.y}" r="5" fill="#8B5CF6" stroke="#0F172A" stroke-width="2">
                    <title>${p.period}: ${formatMoney(p.mrr, state.currency)} (${p.activeSubscriptionsCount} subs)</title>
                </circle>
            `;
        });

        const svg = `
            <svg viewBox="0 0 ${width} ${height}" style="width:100%;height:100%;display:block;" preserveAspectRatio="none">
                <defs>
                    <linearGradient id="mrrGrad" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stop-color="#8B5CF6" stop-opacity="0.35"/>
                        <stop offset="100%" stop-color="#8B5CF6" stop-opacity="0.0"/>
                    </linearGradient>
                </defs>
                ${gridHtml}
                <path d="${areaD}" fill="url(#mrrGrad)" />
                <path d="${pathD}" fill="none" stroke="#8B5CF6" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />
                ${dotsHtml}
                ${xHtml}
            </svg>
        `;

        elements.chartContainer.innerHTML = svg;
    }

    // Load Breakdown Tables
    async function loadBreakdowns() {
        try {
            // Segment Breakdown
            const segments = await RevenueAnalyticsApi.getBySegment(state.currency);
            if (segments && segments.length > 0) {
                elements.tbodySegment.innerHTML = segments.map(s => `
                    <tr>
                        <td><strong>${escapeHtml(s.segment)}</strong></td>
                        <td>${formatNumber(s.subscribersCount)}</td>
                        <td><span style="font-weight:600;color:var(--rev-primary-light);">${formatMoney(s.totalMrr, state.currency)}</span></td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                <span>${s.percentageOfTotal ? s.percentageOfTotal.toFixed(1) : 0}%</span>
                                <div class="rev-progress-bar"><div class="rev-progress-fill" style="width:${Math.min(s.percentageOfTotal || 0, 100)}%;"></div></div>
                            </div>
                        </td>
                    </tr>
                `).join('');
            } else {
                elements.tbodySegment.innerHTML = '<tr><td colspan="4" style="text-align:center;color:var(--rev-text-muted);">No segment data available.</td></tr>';
            }

            // Plan Breakdown
            const plans = await RevenueAnalyticsApi.getByPlan(state.currency);
            if (plans && plans.length > 0) {
                elements.tbodyPlan.innerHTML = plans.map(p => `
                    <tr>
                        <td><code>${escapeHtml(p.planCode)}</code></td>
                        <td><strong>${escapeHtml(p.planName)}</strong></td>
                        <td><span class="rev-status-badge rev-status-active">${escapeHtml(p.billingInterval)}</span></td>
                        <td>${formatNumber(p.subscribersCount)}</td>
                        <td><span style="font-weight:600;color:var(--rev-primary-light);">${formatMoney(p.totalMrr, state.currency)}</span></td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                <span>${p.percentageOfTotal ? p.percentageOfTotal.toFixed(1) : 0}%</span>
                                <div class="rev-progress-bar"><div class="rev-progress-fill" style="width:${Math.min(p.percentageOfTotal || 0, 100)}%;"></div></div>
                            </div>
                        </td>
                    </tr>
                `).join('');
            } else {
                elements.tbodyPlan.innerHTML = '<tr><td colspan="6" style="text-align:center;color:var(--rev-text-muted);">No plan data available.</td></tr>';
            }

            // Interval Breakdown
            const intervals = await RevenueAnalyticsApi.getByInterval(state.currency);
            if (intervals && intervals.length > 0) {
                elements.tbodyInterval.innerHTML = intervals.map(iv => `
                    <tr>
                        <td><strong>${escapeHtml(iv.billingInterval)}</strong></td>
                        <td>${formatNumber(iv.subscribersCount)}</td>
                        <td><span style="font-weight:600;color:var(--rev-primary-light);">${formatMoney(iv.totalMrr, state.currency)}</span></td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                <span>${iv.percentageOfTotal ? iv.percentageOfTotal.toFixed(1) : 0}%</span>
                                <div class="rev-progress-bar"><div class="rev-progress-fill" style="width:${Math.min(iv.percentageOfTotal || 0, 100)}%;"></div></div>
                            </div>
                        </td>
                    </tr>
                `).join('');
            } else {
                elements.tbodyInterval.innerHTML = '<tr><td colspan="4" style="text-align:center;color:var(--rev-text-muted);">No interval data available.</td></tr>';
            }
        } catch (err) {
            console.error('Failed to load breakdowns:', err);
            showToast('Failed to load revenue breakdowns: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Load Historical Metric Snapshots
    async function loadSnapshots() {
        try {
            const snapshots = await RevenueAnalyticsApi.getSnapshots(state.currency);
            if (snapshots && snapshots.length > 0) {
                elements.tbodySnapshots.innerHTML = snapshots.map(snap => `
                    <tr>
                        <td><strong>${escapeHtml(snap.snapshotDate)}</strong></td>
                        <td>${escapeHtml(snap.periodType)}</td>
                        <td><span class="rev-status-badge rev-status-active">${escapeHtml(snap.currency)}</span></td>
                        <td><strong>${formatMoney(snap.mrr, snap.currency)}</strong></td>
                        <td style="color:#A78BFA;">${formatMoney(snap.arr, snap.currency)}</td>
                        <td style="color:var(--rev-success);">${formatMoney(snap.netNewMrr, snap.currency)}</td>
                        <td>${formatNumber(snap.activeSubscriptionsCount)}</td>
                        <td>${formatMoney(snap.arpa, snap.currency)}</td>
                        <td><span class="rev-status-badge rev-status-active">${escapeHtml(snap.completenessStatus)}</span></td>
                    </tr>
                `).join('');
            } else {
                elements.tbodySnapshots.innerHTML = '<tr><td colspan="9" style="text-align:center;color:var(--rev-text-muted);">No snapshots generated yet. Click "Generate Snapshot Now" to create one.</td></tr>';
            }
        } catch (err) {
            console.error('Failed to load snapshots:', err);
            showToast('Failed to load historical snapshots: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Load Contributing Subscriptions Drill-Down
    async function loadDrilldown() {
        try {
            elements.tbodyDrilldown.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--rev-text-muted);">Loading contributing subscriptions...</td></tr>';
            
            const res = await RevenueAnalyticsApi.getDrilldown(
                state.currency,
                state.drilldown.planId,
                state.drilldown.status,
                state.drilldown.page,
                state.drilldown.size
            );

            if (res && res.content && res.content.length > 0) {
                state.drilldown.totalPages = res.totalPages || 1;
                elements.drilldownPageInfo.textContent = `Page ${res.number + 1} of ${res.totalPages} (${res.totalElements} subscriptions)`;

                elements.btnDrilldownPrev.disabled = res.first;
                elements.btnDrilldownNext.disabled = res.last;

                elements.tbodyDrilldown.innerHTML = res.content.map(sub => `
                    <tr>
                        <td><code>#${sub.subscriptionId}</code></td>
                        <td>${escapeHtml(sub.billingAccountName || sub.billingAccountId)}</td>
                        <td><strong>${escapeHtml(sub.planName)}</strong></td>
                        <td><span style="font-size:0.75rem;color:var(--rev-text-muted);">${escapeHtml(sub.targetAudience || 'GENERAL')}</span></td>
                        <td>${formatMoney(sub.contractPrice, sub.currency)}</td>
                        <td><span class="rev-status-badge rev-status-active">${escapeHtml(sub.billingInterval)}</span></td>
                        <td><span style="font-weight:700;color:var(--rev-primary-light);">${formatMoney(sub.normalizedMonthlyAmount, sub.currency)}</span></td>
                        <td>
                            <span class="rev-status-badge ${sub.status === 'ACTIVE' ? 'rev-status-active' : (sub.status === 'IN_GRACE_PERIOD' ? 'rev-status-grace' : 'rev-status-churn')}">
                                ${escapeHtml(sub.status)}
                            </span>
                        </td>
                    </tr>
                `).join('');
            } else {
                elements.tbodyDrilldown.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--rev-text-muted);">No subscriptions found matching the selected criteria.</td></tr>';
                elements.drilldownPageInfo.textContent = 'Page 1 of 1 (0 subscriptions)';
                elements.btnDrilldownPrev.disabled = true;
                elements.btnDrilldownNext.disabled = true;
            }
        } catch (err) {
            console.error('Failed to load drill-down:', err);
            showToast('Failed to load contributing subscriptions: ' + (err.message || 'Server error'), 'error');
        }
    }

    // Modal helpers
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
            showToast('Preparing revenue analytics CSV export...', 'info');
            const blob = await RevenueAnalyticsApi.exportReport(state.period, state.currency);
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.style.display = 'none';
            a.href = url;
            a.download = `revenue_metrics_${state.currency}_${state.period}_${new Date().toISOString().slice(0, 10)}.csv`;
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
        if (!confirm(`Generate authoritative financial snapshot for ${state.currency} as of ${todayStr}?`)) {
            return;
        }

        try {
            showToast('Calculating and persisting revenue metric snapshot...', 'info');
            const payload = {
                snapshotDate: todayStr,
                periodType: 'MONTHLY',
                currency: state.currency
            };
            const result = await RevenueAnalyticsApi.generateSnapshot(payload);
            showToast(`Snapshot generated successfully! (MRR: ${formatMoney(result.mrr, result.currency)})`, 'success');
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

    // Initialize Event Listeners
    function setupEventListeners() {
        elements.filterPeriod.addEventListener('change', (e) => {
            state.period = e.target.value;
            loadSummary();
        });

        elements.filterCurrency.addEventListener('change', (e) => {
            state.currency = e.target.value;
            loadSummary();
            loadTrends();
            loadBreakdowns();
            loadSnapshots();
        });

        elements.btnRefresh.addEventListener('click', () => {
            loadSummary();
            loadTrends();
            loadBreakdowns();
            loadSnapshots();
            showToast('Metrics refreshed.', 'info');
        });

        elements.btnExportCsv.addEventListener('click', handleExportCsv);
        elements.btnGenerateSnapshot.addEventListener('click', handleGenerateSnapshot);

        // Drill-down triggers
        elements.cardMrr.addEventListener('click', openDrilldownModal);
        elements.cardActiveSubs.addEventListener('click', openDrilldownModal);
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

    // Bootstrap
    function init() {
        setupEventListeners();
        loadSummary();
        loadTrends();
        loadBreakdowns();
        loadSnapshots();
    }

    document.addEventListener('DOMContentLoaded', init);
})();
