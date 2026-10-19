/**
 * Module 50 — Subscription Usage, Entitlements & Quotas
 * Frontend Controller & Visualization Engine
 */
(function(window, document) {
    'use strict';

    let currentCompanyId = null;
    let currentBillingAccountId = null;
    let currentRange = '30d';
    let currentFeatureFilter = 'ALL';
    let cachedFeatures = [];

    document.addEventListener('DOMContentLoaded', init);

    async function init() {
        loadLayoutComponents();
        parseUrlParams();
        bindEvents();
        await loadAccountOptions();
        await refreshDashboard();
    }

    function loadLayoutComponents() {
        const topbar = document.getElementById('user-topbar');
        if (topbar) {
            fetch('/app/user/layout/topbar/topbar.html')
                .then(r => r.ok ? r.text() : '')
                .then(html => { topbar.innerHTML = html; })
                .catch(() => {});
        }
    }

    function parseUrlParams() {
        const params = new URLSearchParams(window.location.search);
        const comp = params.get('companyId');
        if (comp && !isNaN(comp)) currentCompanyId = parseInt(comp, 10);

        const acc = params.get('billingAccountId');
        if (acc && !isNaN(acc)) currentBillingAccountId = parseInt(acc, 10);
    }

    function bindEvents() {
        // Account switcher
        const dropdown = document.getElementById('ud-account-dropdown');
        if (dropdown) {
            dropdown.addEventListener('change', handleAccountChange);
        }

        // Trends range buttons
        const rangeBtns = document.querySelectorAll('.ud-trends-toolbar .ud-btn-tab');
        rangeBtns.forEach(btn => {
            btn.addEventListener('click', e => {
                rangeBtns.forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentRange = btn.dataset.range || '30d';
                loadTrendsData();
            });
        });

        // Feature filter tabs
        const featureBtns = document.querySelectorAll('#ud-feature-filter-group .ud-btn-tab');
        featureBtns.forEach(btn => {
            btn.addEventListener('click', e => {
                featureBtns.forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentFeatureFilter = btn.dataset.filter || 'ALL';
                renderFeaturesTable(cachedFeatures);
            });
        });
    }

    async function loadAccountOptions() {
        try {
            const res = await usageApi.getBillingAccountOptions();
            const accounts = res?.data || [];
            const dropdown = document.getElementById('ud-account-dropdown');
            const selectorBox = document.getElementById('ud-account-selector-box');

            if (!dropdown || !selectorBox) return;

            if (accounts.length > 1) {
                selectorBox.style.display = 'flex';
                dropdown.innerHTML = '';

                accounts.forEach(acc => {
                    const opt = document.createElement('option');
                    if (acc.accountType === 'COMPANY') {
                        opt.value = `company_${acc.companyId}`;
                        opt.textContent = `${acc.companyName || 'Company Account'} (Org)`;
                        if (currentCompanyId && currentCompanyId === acc.companyId) {
                            opt.selected = true;
                        }
                    } else {
                        opt.value = 'personal';
                        opt.textContent = 'Personal Account';
                        if (!currentCompanyId) {
                            opt.selected = true;
                        }
                    }
                    dropdown.appendChild(opt);
                });
            }
        } catch (err) {
            console.warn('Failed to load billing accounts:', err);
        }
    }

    async function handleAccountChange(e) {
        const val = e.target.value;
        if (val.startsWith('company_')) {
            currentCompanyId = parseInt(val.replace('company_', ''), 10);
            currentBillingAccountId = null;
        } else {
            currentCompanyId = null;
            currentBillingAccountId = null;
        }

        const url = new URL(window.location.href);
        if (currentCompanyId) {
            url.searchParams.set('companyId', currentCompanyId);
        } else {
            url.searchParams.delete('companyId');
        }
        url.searchParams.delete('billingAccountId');
        window.history.replaceState({}, '', url.toString());

        await refreshDashboard();
    }

    async function refreshDashboard() {
        setLoading(true);
        try {
            const [summaryRes, trendsRes] = await Promise.all([
                usageApi.getDashboardSummary(currentCompanyId, currentBillingAccountId),
                usageApi.getUsageTrends(currentCompanyId, currentBillingAccountId, currentRange).catch(() => null)
            ]);

            const summary = summaryRes?.data;
            if (!summary) {
                renderErrorState('Unable to load subscription usage metrics.');
                return;
            }

            renderDashboard(summary);

            if (trendsRes?.data) {
                renderTrendsChart(trendsRes.data);
            }
        } catch (err) {
            console.error('Error loading dashboard:', err);
            renderErrorState(err.message || 'Network error retrieving usage metrics.');
        } finally {
            setLoading(false);
        }
    }

    async function loadTrendsData() {
        try {
            const res = await usageApi.getUsageTrends(currentCompanyId, currentBillingAccountId, currentRange);
            if (res?.data) {
                renderTrendsChart(res.data);
            }
        } catch (err) {
            console.warn('Trends data load error:', err);
        }
    }

    function renderDashboard(data) {
        document.getElementById('ud-content-container').style.display = 'block';

        renderAlerts(data.alerts || []);
        renderTopMetrics(data);
        renderQuotaCards(data.quotas || []);

        cachedFeatures = data.features || [];
        renderFeaturesTable(cachedFeatures);

        renderSecondaryPanels(data);
    }

    function renderAlerts(alerts) {
        const container = document.getElementById('ud-alert-stack');
        if (!container) return;

        if (alerts.length === 0) {
            container.style.display = 'none';
            container.innerHTML = '';
            return;
        }

        container.style.display = 'flex';
        container.innerHTML = alerts.map(alert => `
            <div class="ud-alert-banner ${alert.severity || 'INFO'}" role="alert">
                <div class="ud-alert-body">
                    <svg class="ud-alert-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
                    </svg>
                    <div class="ud-alert-text">
                        <strong>${escapeHtml(alert.title || 'Notice')}:</strong>
                        <span>${escapeHtml(alert.message || '')}</span>
                    </div>
                </div>
                ${alert.actionUrl ? `
                    <a href="${escapeHtml(alert.actionUrl)}" class="ud-alert-btn">
                        ${escapeHtml(alert.actionLabel || 'View Details')} &rarr;
                    </a>
                ` : ''}
            </div>
        `).join('');
    }

    function renderTopMetrics(data) {
        const sub = data.subscription || {};

        // Plan Name & Status
        document.getElementById('metric-plan-name').textContent = sub.planName || 'Free Plan';
        const statusEl = document.getElementById('metric-plan-status');
        statusEl.textContent = `Status: ${sub.status || 'Active'}`;
        statusEl.style.color = (sub.status === 'ACTIVE') ? 'var(--ud-success)' : 'var(--ud-warning)';

        // Next Reset
        document.getElementById('metric-reset-date').textContent = formatDate(sub.nextResetDate);

        // Overall Quota Health
        const quotas = data.quotas || [];
        const exceededCount = quotas.filter(q => q.quotaExceeded).length;
        document.getElementById('metric-quota-summary').textContent = `${quotas.length - exceededCount} / ${quotas.length}`;
        const quotaSubtext = document.getElementById('metric-quota-subtext');
        if (exceededCount > 0) {
            quotaSubtext.textContent = `${exceededCount} resource quota(s) exceeded`;
            quotaSubtext.style.color = 'var(--ud-danger)';
        } else {
            quotaSubtext.textContent = 'All resources in healthy allowance';
            quotaSubtext.style.color = 'var(--ud-success)';
        }

        // Seats (for company)
        const seatsCard = document.getElementById('metric-seats-card');
        if (data.seats && data.companyId) {
            seatsCard.style.display = 'block';
            document.getElementById('metric-seats-value').textContent =
                `${data.seats.allocatedSeats || 0} / ${data.seats.totalSeats || 0}`;
            document.getElementById('metric-seats-subtext').textContent =
                `${Math.round(data.seats.utilizationPercentage || 0)}% allocated (${data.seats.availableSeats || 0} available)`;
        } else {
            seatsCard.style.display = 'none';
        }
    }

    function renderQuotaCards(quotas) {
        const grid = document.getElementById('ud-quota-cards-grid');
        if (!grid) return;

        if (quotas.length === 0) {
            grid.innerHTML = '<p style="color: var(--ud-text-muted); padding: 1.5rem;">No metered quota policies configured for this account.</p>';
            return;
        }

        grid.innerHTML = quotas.map(q => {
            const isUnlimited = q.unlimited;
            const consumed = q.totalConsumed || 0;
            const limit = q.configuredLimit || 0;
            const remaining = q.remainingAllowance != null ? q.remainingAllowance : (isUnlimited ? 'Unlimited' : 0);
            const pct = q.percentConsumed != null ? Math.min(100, Math.max(0, q.percentConsumed)) : 0;

            let fillClass = 'normal';
            if (pct >= 90 || q.quotaExceeded) fillClass = 'danger';
            else if (pct >= 75 || q.nearLimitWarning) fillClass = 'warning';

            return `
                <div class="ud-quota-card">
                    <div>
                        <div class="ud-quota-head">
                            <div>
                                <h3 class="ud-quota-name">${escapeHtml(q.displayName || q.metricKey)}</h3>
                                <span class="ud-quota-unit">${escapeHtml(q.measurementUnit || 'units')}</span>
                            </div>
                            <span class="ud-badge ${isUnlimited ? 'UNLIMITED' : (q.enforcementMode || 'HARD')}">
                                ${isUnlimited ? 'UNLIMITED' : escapeHtml(q.enforcementMode || 'HARD')}
                            </span>
                        </div>

                        ${!isUnlimited ? `
                            <div class="ud-progress-wrap">
                                <div class="ud-progress-labels">
                                    <span style="color: #fff; font-weight: 600;">${consumed} used</span>
                                    <span style="color: var(--ud-text-muted);">${limit} limit (${Math.round(pct)}%)</span>
                                </div>
                                <div class="ud-progress-bar-bg">
                                    <div class="ud-progress-bar-fill ${fillClass}" style="width: ${pct}%;"></div>
                                </div>
                            </div>
                        ` : `
                            <div style="margin: 1.25rem 0; padding: 0.75rem; background: rgba(16, 185, 129, 0.08); border-radius: 6px; font-size: 0.85rem; color: #34d399;">
                                Unlimited resource consumption included in your plan tier.
                            </div>
                        `}
                    </div>

                    <div class="ud-quota-footer">
                        <span><strong>${isUnlimited ? 'No Cap' : remaining}</strong> remaining</span>
                        <span>Resets ${formatDate(q.resetAt)}</span>
                    </div>
                </div>
            `;
        }).join('');
    }

    function renderTrendsChart(trends) {
        const svg = document.getElementById('ud-trends-svg');
        if (!svg) return;

        const labels = trends.labels || [];
        const series = trends.series || {};
        const width = 800;
        const height = 240;
        const padX = 40;
        const padY = 30;

        if (labels.length === 0) {
            svg.innerHTML = '<text x="400" y="120" text-anchor="middle" fill="#94a3b8">No historical usage data for selected range.</text>';
            return;
        }

        // Calculate max value across all series
        let maxVal = 10;
        Object.values(series).forEach(arr => {
            arr.forEach(v => {
                const num = parseFloat(v) || 0;
                if (num > maxVal) maxVal = num;
            });
        });
        maxVal = Math.ceil(maxVal * 1.15); // Add headroom

        const colors = {
            job_postings: '#3b82f6',
            candidate_searches: '#10b981',
            resume_parsing: '#8b5cf6',
            api_calls: '#f59e0b'
        };

        const stepX = (width - padX * 2) / Math.max(1, labels.length - 1);
        const scaleY = (height - padY * 2) / maxVal;

        // Gridlines
        let svgHtml = '<g class="ud-chart-grid">';
        for (let i = 0; i <= 4; i++) {
            const y = height - padY - (i * (height - padY * 2) / 4);
            const valLabel = Math.round(i * maxVal / 4);
            svgHtml += `
                <line x1="${padX}" y1="${y}" x2="${width - padX}" y2="${y}"></line>
                <text x="${padX - 8}" y="${y + 3}" text-anchor="end" class="ud-chart-axis">${valLabel}</text>
            `;
        }
        svgHtml += '</g>';

        // X-axis date labels (show every few labels to prevent overlap)
        svgHtml += '<g class="ud-chart-axis">';
        const labelInterval = Math.max(1, Math.floor(labels.length / 6));
        labels.forEach((lbl, idx) => {
            if (idx % labelInterval === 0 || idx === labels.length - 1) {
                const x = padX + (idx * stepX);
                const shortDate = lbl.substring(5); // MM-DD
                svgHtml += `<text x="${x}" y="${height - 8}" text-anchor="middle">${shortDate}</text>`;
            }
        });
        svgHtml += '</g>';

        // Series paths
        Object.entries(series).forEach(([metricKey, dataList]) => {
            const strokeColor = colors[metricKey] || '#38bdf8';
            let pathD = '';

            dataList.forEach((val, idx) => {
                const x = padX + (idx * stepX);
                const y = height - padY - ((parseFloat(val) || 0) * scaleY);
                pathD += (idx === 0) ? `M ${x} ${y}` : ` L ${x} ${y}`;
            });

            svgHtml += `<path class="ud-chart-line" d="${pathD}" stroke="${strokeColor}"></path>`;
        });

        svg.innerHTML = svgHtml;
    }

    function renderFeaturesTable(features) {
        const tbody = document.getElementById('ud-features-tbody');
        if (!tbody) return;

        let filtered = features;
        if (currentFeatureFilter === 'AVAILABLE') {
            filtered = features.filter(f => f.effectiveAccessState === 'AVAILABLE' || f.effectiveAccessState === 'AVAILABLE_WITH_LIMITS');
        } else if (currentFeatureFilter === 'LIMITED') {
            filtered = features.filter(f => f.effectiveAccessState === 'AVAILABLE_WITH_LIMITS' || f.effectiveAccessState === 'LIMIT_REACHED');
        } else if (currentFeatureFilter === 'RESTRICTED') {
            filtered = features.filter(f => f.effectiveAccessState === 'NOT_IN_PLAN' || f.effectiveAccessState === 'RESTRICTED_BY_LIFECYCLE');
        }

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--ud-text-muted); padding: 2rem;">No features match the selected filter.</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(f => {
            const state = f.effectiveAccessState || 'AVAILABLE';
            const badgeClass = state;
            const stateLabel = formatStateLabel(state);
            const allowance = f.numericLimit ? `${f.currentUsage || 0} / ${f.numericLimit}` : 'Full Access';

            return `
                <tr>
                    <td style="font-weight: 600;">${escapeHtml(f.featureName || f.featureCode)}</td>
                    <td style="color: var(--ud-text-muted);">${escapeHtml(f.category || 'Platform')}</td>
                    <td><span class="ud-badge ${badgeClass}">${stateLabel}</span></td>
                    <td style="font-family: monospace;">${allowance}</td>
                    <td style="color: var(--ud-text-muted); font-size: 0.8rem; max-width: 320px;">
                        ${escapeHtml(f.accessReason || '')}
                    </td>
                    <td style="text-align: right;">
                        ${f.requiresUpgrade ? `
                            <a href="/app/user/subscription/index.html" class="ud-btn primary" style="padding: 0.35rem 0.65rem; font-size: 0.75rem;">
                                Upgrade Plan
                            </a>
                        ` : `
                            <span style="font-size: 0.8rem; color: var(--ud-text-dim);">Included</span>
                        `}
                    </td>
                </tr>
            `;
        }).join('');
    }

    function renderSecondaryPanels(data) {
        const sub = data.subscription || {};

        document.getElementById('panel-period-start').textContent = formatDate(sub.currentPeriodStart);
        document.getElementById('panel-period-end').textContent = formatDate(sub.currentPeriodEnd);

        // Rollovers
        const rollovers = data.rollovers || [];
        if (rollovers.length > 0) {
            const totalRollover = rollovers.reduce((acc, r) => acc + (parseFloat(r.rolloverQuantity) || 0), 0);
            document.getElementById('panel-rollovers').textContent = `${totalRollover} units active`;
        } else {
            document.getElementById('panel-rollovers').textContent = 'No active rollover units';
        }

        // Overages
        const overages = data.overages || [];
        if (overages.length > 0) {
            const totalCharge = overages.reduce((acc, o) => acc + (parseFloat(o.overageCharge) || 0), 0);
            document.getElementById('panel-overage-charge').textContent = `₹${totalCharge.toFixed(2)}`;
            document.getElementById('panel-overages').textContent = `${overages.length} metered overage items`;
        } else {
            document.getElementById('panel-overage-charge').textContent = '₹0.00';
            document.getElementById('panel-overages').textContent = 'Within included allowance';
        }

        // Seats Panel
        const seatsPanel = document.getElementById('ud-seats-panel');
        if (data.seats && data.companyId) {
            seatsPanel.style.display = 'block';
            document.getElementById('panel-seat-total').textContent = `${data.seats.totalSeats || 0} seats`;
            document.getElementById('panel-seat-allocated').textContent = `${data.seats.allocatedSeats || 0} members`;
            document.getElementById('panel-seat-available').textContent = `${data.seats.availableSeats || 0} seats open`;
            document.getElementById('panel-seat-utilization').textContent = `${Math.round(data.seats.utilizationPercentage || 0)}%`;
        } else {
            seatsPanel.style.display = 'none';
        }
    }

    function formatStateLabel(state) {
        switch (state) {
            case 'AVAILABLE': return 'Available';
            case 'AVAILABLE_WITH_LIMITS': return 'Within Limit';
            case 'LIMIT_REACHED': return 'Quota Reached';
            case 'NOT_IN_PLAN': return 'Plan Upgrade Required';
            case 'RESTRICTED_BY_LIFECYCLE': return 'Payment Required';
            default: return state ? state.replace(/_/g, ' ') : 'Active';
        }
    }

    function formatDate(dateStr) {
        if (!dateStr) return '--';
        try {
            const d = new Date(dateStr);
            if (isNaN(d.getTime())) return dateStr;
            return d.toLocaleDateString('en-US', {
                year: 'numeric',
                month: 'short',
                day: 'numeric'
            });
        } catch {
            return dateStr;
        }
    }

    function setLoading(isLoading) {
        const loading = document.getElementById('ud-loading-state');
        if (loading) loading.style.display = isLoading ? 'block' : 'none';
    }

    function renderErrorState(msg) {
        const container = document.getElementById('ud-main-container');
        if (container) {
            const alertStack = document.getElementById('ud-alert-stack');
            if (alertStack) {
                alertStack.style.display = 'flex';
                alertStack.innerHTML = `
                    <div class="ud-alert-banner DANGER" role="alert">
                        <strong>Dashboard Error:</strong> ${escapeHtml(msg)}
                    </div>
                `;
            }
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

})(window, document);
