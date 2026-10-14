/**
 * HYRR Super Admin - Feature Analytics & Monitoring Controller
 * Location: static/app/superadmin/feature-analytics/analytics.js
 */

document.addEventListener('DOMContentLoaded', () => {
    // 1. Render Sidebar
    if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
        const sidebarContainer = document.getElementById('sidebar-container');
        if (sidebarContainer) {
            sidebarContainer.innerHTML = window.SuperAdminSidebar.render();
        }
    }

    // 2. Controller State
    const state = {
        range: '24h',
        environmentKey: 'ALL',
        searchQuery: '',
        topFeatures: [],
        featuresMap: new Map()
    };

    // DOM Elements
    const envFilter = document.getElementById('env-filter');
    const featureSearch = document.getElementById('feature-search');
    const btnRefresh = document.getElementById('btn-refresh');
    const timePills = document.querySelectorAll('.time-pill');

    const kpiTotal = document.getElementById('kpi-total');
    const kpiEnabledRate = document.getElementById('kpi-enabled-rate');
    const kpiEnabledCount = document.getElementById('kpi-enabled-count');
    const kpiEnabledBar = document.getElementById('kpi-enabled-bar');
    const kpiDisabledCount = document.getElementById('kpi-disabled-count');
    const kpiDisabledRate = document.getElementById('kpi-disabled-rate');
    const kpiAvgLat = document.getElementById('kpi-avg-lat');
    const kpiP95Lat = document.getElementById('kpi-p95-lat');
    const kpiDepFails = document.getElementById('kpi-dep-fails');
    const kpiErrors = document.getElementById('kpi-errors');
    const kpiErrorRate = document.getElementById('kpi-error-rate');
    const kpiPeriodLabel = document.getElementById('kpi-period-label');

    const topFeaturesTbody = document.getElementById('top-features-tbody');
    const featuresCountLabel = document.getElementById('features-count-label');
    const dependencyFailuresList = document.getElementById('dependency-failures-list');
    const errorBreakdownList = document.getElementById('error-breakdown-list');
    const recentEventsTbody = document.getElementById('recent-events-tbody');

    const trendSvg = document.getElementById('trend-svg');
    const healthBadge = document.getElementById('health-badge');
    const healthStatusText = document.getElementById('health-status-text');

    // Drawer Elements
    const featureDrawer = document.getElementById('feature-drawer');
    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    const drawerFeatureTitle = document.getElementById('drawer-feature-title');
    const drawerFeatureKey = document.getElementById('drawer-feature-key');
    const drawerTotal = document.getElementById('drawer-total');
    const drawerEnabledRate = document.getElementById('drawer-enabled-rate');
    const drawerReasonsList = document.getElementById('drawer-reasons-list');
    const drawerEventsTbody = document.getElementById('drawer-events-tbody');

    // Calculate ISO timestamps based on selected range
    function getTimeRange() {
        const end = new Date();
        const start = new Date(end);

        switch (state.range) {
            case '1h':
                start.setHours(end.getHours() - 1);
                break;
            case '24h':
                start.setHours(end.getHours() - 24);
                break;
            case '7d':
                start.setDate(end.getDate() - 7);
                break;
            case '30d':
                start.setDate(end.getDate() - 30);
                break;
            default:
                start.setHours(end.getHours() - 24);
        }

        return {
            start: start.toISOString(),
            end: end.toISOString()
        };
    }

    // Initialize Dashboard
    async function init() {
        bindEvents();
        await loadEnvironments();
        await loadFeaturesList();
        await refreshAll();
    }

    function bindEvents() {
        timePills.forEach(pill => {
            pill.addEventListener('click', () => {
                timePills.forEach(p => p.classList.remove('active'));
                pill.classList.add('active');
                state.range = pill.dataset.range;
                refreshAll();
            });
        });

        if (envFilter) {
            envFilter.addEventListener('change', (e) => {
                state.environmentKey = e.target.value;
                refreshAll();
            });
        }

        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => {
                refreshAll();
            });
        }

        if (featureSearch) {
            featureSearch.addEventListener('input', (e) => {
                state.searchQuery = e.target.value.trim().toLowerCase();
                renderTopFeaturesTable();
            });
        }

        if (btnCloseDrawer) {
            btnCloseDrawer.addEventListener('click', () => {
                featureDrawer.classList.remove('active');
            });
        }

        if (featureDrawer) {
            featureDrawer.addEventListener('click', (e) => {
                if (e.target === featureDrawer) {
                    featureDrawer.classList.remove('active');
                }
            });
        }
    }

    async function loadEnvironments() {
        try {
            const envs = await AnalyticsApi.fetchEnvironments();
            if (Array.isArray(envs) && envFilter) {
                envs.forEach(env => {
                    const opt = document.createElement('option');
                    opt.value = env.key;
                    opt.textContent = `${env.name} (${env.key})`;
                    envFilter.appendChild(opt);
                });
            }
        } catch (e) {
            console.warn('Could not load environments dropdown', e);
        }
    }

    async function loadFeaturesList() {
        try {
            const res = await AnalyticsApi.fetchFeatures();
            const list = res.content || res || [];
            if (Array.isArray(list)) {
                list.forEach(f => state.featuresMap.set(f.flagKey, f));
            }
        } catch (e) {
            console.warn('Could not cache features list', e);
        }
    }

    async function refreshAll() {
        const time = getTimeRange();
        const params = {
            start: time.start,
            end: time.end,
            environmentKey: state.environmentKey
        };

        kpiPeriodLabel.textContent = `Window: ${state.range}`;

        await Promise.allSettled([
            loadSummary(params),
            loadTimeSeries(params),
            loadTopFeatures(params),
            loadDiagnostics(params),
            loadRecentEvents(),
            loadHealth()
        ]);
    }

    async function loadSummary(params) {
        try {
            const data = await AnalyticsApi.getSummary(params);
            if (!data) return;

            kpiTotal.textContent = data.totalEvaluations.toLocaleString();
            kpiEnabledRate.textContent = `${data.enabledPercentage}%`;
            kpiEnabledCount.textContent = data.enabledEvaluations.toLocaleString();
            kpiEnabledBar.style.width = `${Math.min(100, Math.max(0, data.enabledPercentage))}%`;

            kpiDisabledCount.textContent = data.disabledEvaluations.toLocaleString();
            kpiDisabledRate.textContent = `${data.disabledPercentage}%`;

            kpiAvgLat.textContent = `${data.averageLatencyMs} ms`;
            kpiP95Lat.textContent = `${data.p95LatencyMs} ms`;

            kpiDepFails.textContent = data.dependencyFailureEvaluations.toLocaleString();
            kpiErrors.textContent = data.errorEvaluations.toLocaleString();
            kpiErrorRate.textContent = `${data.errorPercentage}%`;
        } catch (e) {
            console.error('Failed to load summary', e);
            kpiTotal.textContent = 'Err';
        }
    }

    async function loadTimeSeries(params) {
        try {
            const points = await AnalyticsApi.getTimeSeries(params);
            renderTrendChart(points || []);
        } catch (e) {
            console.error('Failed to load time series', e);
            trendSvg.innerHTML = '<text x="50%" y="50%" text-anchor="middle" fill="#94A3B8">Unable to load trend data</text>';
        }
    }

    async function loadTopFeatures(params) {
        try {
            topFeaturesTbody.innerHTML = '<tr><td colspan="5" class="state-container"><div class="spinner"></div>Loading feature metrics...</td></tr>';
            const features = await AnalyticsApi.getTopFeatures({ ...params, limit: 25 });
            state.topFeatures = features || [];
            renderTopFeaturesTable();
        } catch (e) {
            console.error('Failed to load top features', e);
            topFeaturesTbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:var(--danger); padding:20px;">Failed to load feature volume</td></tr>';
        }
    }

    function renderTopFeaturesTable() {
        let filtered = state.topFeatures;
        if (state.searchQuery) {
            filtered = filtered.filter(f =>
                (f.featureKey && f.featureKey.toLowerCase().includes(state.searchQuery)) ||
                (f.featureName && f.featureName.toLowerCase().includes(state.searchQuery))
            );
        }

        featuresCountLabel.textContent = `${filtered.length} features`;

        if (!filtered.length) {
            topFeaturesTbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:var(--text-muted); padding:32px;">No feature evaluations recorded in selected window</td></tr>';
            return;
        }

        topFeaturesTbody.innerHTML = filtered.map(f => {
            const flagObj = state.featuresMap.get(f.featureKey);
            const featureId = flagObj ? flagObj.id : null;
            return `
                <tr>
                    <td>
                        <div style="font-weight:600; color:var(--text-primary);">${escapeHtml(f.featureName || f.featureKey)}</div>
                        <span class="feature-key-badge">${escapeHtml(f.featureKey)}</span>
                    </td>
                    <td style="font-weight:600;">${f.totalEvaluations.toLocaleString()}</td>
                    <td>
                        <div class="rate-bar-container">
                            <div class="rate-mini-bar">
                                <div class="rate-mini-fill" style="width: ${Math.min(100, Math.max(0, f.enabledPercentage))}%;"></div>
                            </div>
                            <span style="font-weight:600; font-size:0.8rem;">${f.enabledPercentage}%</span>
                        </div>
                    </td>
                    <td style="color:var(--text-secondary);">${f.averageLatencyMs} ms</td>
                    <td style="text-align: right;">
                        ${featureId ? `
                            <button class="btn-refresh" style="display:inline-flex; padding:4px 10px; font-size:0.75rem;" onclick="window.viewFeatureDetail(${featureId})">
                                Drilldown
                            </button>
                        ` : `
                            <span style="font-size:0.75rem; color:var(--text-muted);">—</span>
                        `}
                    </td>
                </tr>
            `;
        }).join('');
    }

    async function loadDiagnostics(params) {
        try {
            const [deps, errors] = await Promise.all([
                AnalyticsApi.getDependencyAnalytics(params),
                AnalyticsApi.getErrorAnalytics(params)
            ]);

            // Render failing dependencies
            if (deps && deps.frequentFailures && deps.frequentFailures.length > 0) {
                dependencyFailuresList.innerHTML = deps.frequentFailures.map(d => `
                    <li class="reason-item danger">
                        <div>
                            <span class="reason-tag">${escapeHtml(d.featureKey)}</span>
                            <div style="font-size:0.72rem; color:var(--text-secondary); margin-top:2px;">${escapeHtml(d.reasonCode)}</div>
                        </div>
                        <span class="reason-count" style="color:var(--danger);">${d.failureCount}</span>
                    </li>
                `).join('');
            } else {
                dependencyFailuresList.innerHTML = '<li style="font-size:0.8rem; color:var(--text-muted); padding:8px;">Zero dependency blocks in window</li>';
            }

            // Render error reasons
            if (errors && errors.errorReasonDistribution && Object.keys(errors.errorReasonDistribution).length > 0) {
                errorBreakdownList.innerHTML = Object.entries(errors.errorReasonDistribution).map(([reason, count]) => `
                    <li class="reason-item">
                        <span class="reason-tag">${escapeHtml(reason)}</span>
                        <span class="reason-count">${count}</span>
                    </li>
                `).join('');
            } else {
                errorBreakdownList.innerHTML = '<li style="font-size:0.8rem; color:var(--text-muted); padding:8px;">Zero evaluator errors detected</li>';
            }
        } catch (e) {
            console.error('Failed to load diagnostics', e);
        }
    }

    async function loadRecentEvents() {
        try {
            const events = await AnalyticsApi.getRecentEvents({ limit: 15 });
            if (!events || !events.length) {
                recentEventsTbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:32px;">No recent evaluation events</td></tr>';
                return;
            }

            recentEventsTbody.innerHTML = events.map(e => `
                <tr>
                    <td style="color:var(--text-secondary);">${formatTime(e.evaluatedAt)}</td>
                    <td><span class="feature-key-badge">${escapeHtml(e.featureKey)}</span></td>
                    <td>${escapeHtml(e.environmentKey || '—')}</td>
                    <td>
                        <span class="health-badge ${e.outcome === 'ENABLED' ? '' : 'degraded'}" style="padding:2px 7px;">
                            ${escapeHtml(e.outcome)}
                        </span>
                    </td>
                    <td style="font-family:monospace; font-size:0.75rem;">${escapeHtml(e.reasonCode)}</td>
                    <td style="color:var(--text-secondary);">${e.latencyMs} ms</td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('Failed to load recent events', e);
            recentEventsTbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:var(--danger); padding:20px;">Failed to load events</td></tr>';
        }
    }

    async function loadHealth() {
        try {
            const h = await AnalyticsApi.getHealth();
            if (h && healthBadge) {
                healthStatusText.textContent = h.status;
                if (h.status === 'HEALTHY') {
                    healthBadge.className = 'health-badge';
                } else {
                    healthBadge.className = 'health-badge degraded';
                }
            }
        } catch (e) {
            console.warn('Health check failed', e);
        }
    }

    // Interactive lightweight SVG Line / Area Chart Renderer
    function renderTrendChart(points) {
        if (!points || points.length === 0) {
            trendSvg.innerHTML = '<text x="50%" y="50%" text-anchor="middle" fill="#94A3B8">No activity recorded for this period</text>';
            return;
        }

        const width = trendSvg.clientWidth || 800;
        const height = trendSvg.clientHeight || 240;
        const padX = 40;
        const padY = 24;

        const maxTotal = Math.max(...points.map(p => p.totalEvaluations), 5);

        const scaleX = (i) => padX + (i / Math.max(1, points.length - 1)) * (width - padX * 2);
        const scaleY = (val) => height - padY - (val / maxTotal) * (height - padY * 2);

        // Path generator
        function buildPath(key) {
            return points.map((p, i) => {
                const x = scaleX(i);
                const y = scaleY(p[key] || 0);
                return `${i === 0 ? 'M' : 'L'} ${x.toFixed(1)} ${y.toFixed(1)}`;
            }).join(' ');
        }

        const totalPath = buildPath('totalEvaluations');
        const enabledPath = buildPath('enabledEvaluations');
        const disabledPath = buildPath('disabledEvaluations');
        const errorPath = buildPath('errorEvaluations');

        trendSvg.innerHTML = `
            <!-- Grid Lines -->
            <line x1="${padX}" y1="${scaleY(maxTotal)}" x2="${width - padX}" y2="${scaleY(maxTotal)}" stroke="#E2E8F0" stroke-dasharray="4" />
            <line x1="${padX}" y1="${scaleY(maxTotal / 2)}" x2="${width - padX}" y2="${scaleY(maxTotal / 2)}" stroke="#E2E8F0" stroke-dasharray="4" />
            <line x1="${padX}" y1="${scaleY(0)}" x2="${width - padX}" y2="${scaleY(0)}" stroke="#CBD5E1" />

            <!-- Metric Curves -->
            <path d="${totalPath}" fill="none" stroke="#2563EB" stroke-width="2.5" />
            <path d="${enabledPath}" fill="none" stroke="#16A34A" stroke-width="2" />
            <path d="${disabledPath}" fill="none" stroke="#64748B" stroke-width="1.5" stroke-dasharray="3" />
            <path d="${errorPath}" fill="none" stroke="#DC2626" stroke-width="2" />

            <!-- Y Axis Labels -->
            <text x="${padX - 8}" y="${scaleY(maxTotal) + 4}" font-size="10" text-anchor="end" fill="#94A3B8">${maxTotal}</text>
            <text x="${padX - 8}" y="${scaleY(maxTotal / 2) + 4}" font-size="10" text-anchor="end" fill="#94A3B8">${Math.round(maxTotal / 2)}</text>
            <text x="${padX - 8}" y="${scaleY(0) + 4}" font-size="10" text-anchor="end" fill="#94A3B8">0</text>
        `;
    }

    // Window function for feature drilldown drawer
    window.viewFeatureDetail = async function (featureId) {
        const time = getTimeRange();
        try {
            const data = await AnalyticsApi.getFeatureAnalytics(featureId, {
                start: time.start,
                end: time.end,
                environmentKey: state.environmentKey
            });

            drawerFeatureTitle.textContent = data.featureName;
            drawerFeatureKey.textContent = data.featureKey;
            drawerTotal.textContent = data.totalEvaluations.toLocaleString();
            drawerEnabledRate.textContent = `${data.enabledPercentage}%`;

            if (data.reasonDistribution && Object.keys(data.reasonDistribution).length > 0) {
                drawerReasonsList.innerHTML = Object.entries(data.reasonDistribution).map(([code, cnt]) => `
                    <li class="reason-item">
                        <span class="reason-tag">${escapeHtml(code)}</span>
                        <span class="reason-count">${cnt}</span>
                    </li>
                `).join('');
            } else {
                drawerReasonsList.innerHTML = '<li style="font-size:0.8rem; color:var(--text-muted);">No evaluations recorded</li>';
            }

            if (data.recentEvents && data.recentEvents.length > 0) {
                drawerEventsTbody.innerHTML = data.recentEvents.map(e => `
                    <tr>
                        <td>${formatTime(e.evaluatedAt)}</td>
                        <td><span class="health-badge ${e.outcome === 'ENABLED' ? '' : 'degraded'}" style="padding:1px 6px;">${e.outcome}</span></td>
                        <td>${escapeHtml(e.reasonCode)}</td>
                        <td>${e.latencyMs}ms</td>
                    </tr>
                `).join('');
            } else {
                drawerEventsTbody.innerHTML = '<tr><td colspan="4" style="text-align:center; color:var(--text-muted); padding:16px;">No recent events</td></tr>';
            }

            featureDrawer.classList.add('active');
        } catch (e) {
            console.error('Failed to open feature details', e);
            alert('Failed to load feature analytics details');
        }
    };

    function formatTime(iso) {
        if (!iso) return '—';
        try {
            const d = new Date(iso);
            return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
        } catch (e) {
            return iso;
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        const div = document.createElement('div');
        div.textContent = str;
        return div.innerHTML;
    }

    init();
});
