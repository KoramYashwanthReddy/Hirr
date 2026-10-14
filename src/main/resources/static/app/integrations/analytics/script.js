(() => {
    // Auth Check
    const token = localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('careertrack_token');

    if (!token) {
        window.location.href = '/login.html?redirect=' + encodeURIComponent(window.location.pathname);
        return;
    }

    // State
    const state = {
        timeRange: '7d',
        interval: 'DAILY',
        activeTab: 'tabOverview',
        overviewData: null,
        timeseriesData: null,
        webhooksData: null,
        workflowsData: null,
        eventBusData: null,
        providersData: null
    };

    function escapeHtml(str) {
        if (str == null) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function computeDateRange(range) {
        const to = new Date();
        const from = new Date();
        switch (range) {
            case '24h':
                from.setHours(from.getHours() - 24);
                break;
            case '7d':
                from.setDate(from.getDate() - 7);
                break;
            case '30d':
                from.setDate(from.getDate() - 30);
                break;
            case '90d':
                from.setDate(from.getDate() - 90);
                break;
            default:
                from.setDate(from.getDate() - 7);
        }
        return {
            from: from.toISOString(),
            to: to.toISOString()
        };
    }

    function showError(msg) {
        const banner = document.getElementById('errorBanner');
        if (banner) {
            banner.textContent = msg;
            banner.style.display = 'block';
        }
    }

    function hideError() {
        const banner = document.getElementById('errorBanner');
        if (banner) {
            banner.style.display = 'none';
        }
    }

    // Fetch and render dashboard
    async function loadDashboard() {
        hideError();
        const { from, to } = computeDateRange(state.timeRange);

        try {
            // Load overview
            const overview = await IntegrationAnalyticsAPI.getOverview(from, to, state.interval);
            state.overviewData = overview;
            renderOverview(overview);

            // Load active tab data
            await loadActiveTab();
        } catch (err) {
            console.error('Failed to load integration analytics:', err);
            showError('Unable to load integration analytics: ' + err.message);
        }
    }

    function renderOverview(data) {
        document.getElementById('kpiTotalOps').textContent = data.totalOperations.toLocaleString();
        document.getElementById('kpiSuccessRate').textContent = data.overallSuccessRate.toFixed(1) + '%';
        document.getElementById('kpiLatency').textContent = data.overallAvgLatencyMs != null ? data.overallAvgLatencyMs.toFixed(0) + ' ms' : 'N/A';

        // Delta badges
        const opsDeltaEl = document.getElementById('kpiOpsDelta');
        if (data.comparison && data.comparison.operationsDeltaPercentage != null) {
            const d = data.comparison.operationsDeltaPercentage;
            opsDeltaEl.textContent = (d >= 0 ? '+' : '') + d.toFixed(1) + '%';
            opsDeltaEl.className = 'kpi-delta ' + (d >= 0 ? 'delta-up-good' : 'delta-down-bad');
        } else {
            opsDeltaEl.textContent = 'No prior data';
            opsDeltaEl.className = 'kpi-delta delta-neutral';
        }

        const rateDeltaEl = document.getElementById('kpiRateDelta');
        if (data.comparison && data.comparison.successRateDeltaPercentage != null) {
            const d = data.comparison.successRateDeltaPercentage;
            rateDeltaEl.textContent = (d >= 0 ? '+' : '') + d.toFixed(1) + '%';
            rateDeltaEl.className = 'kpi-delta ' + (d >= 0 ? 'delta-up-good' : 'delta-down-bad');
        } else {
            rateDeltaEl.textContent = 'No prior data';
            rateDeltaEl.className = 'kpi-delta delta-neutral';
        }

        // Subsystem KPIs
        if (data.webhooks) {
            document.getElementById('kpiWebhooks').textContent = data.webhooks.totalCount.toLocaleString();
            document.getElementById('kpiWebhooksSub').textContent = `${data.webhooks.successRate.toFixed(1)}% success (${data.webhooks.failureCount} failed)`;
        }
        if (data.workflows) {
            document.getElementById('kpiWorkflows').textContent = data.workflows.totalCount.toLocaleString();
            document.getElementById('kpiWorkflowsSub').textContent = `${data.workflows.successRate.toFixed(1)}% success (${data.workflows.failureCount} failed)`;
        }
        if (data.eventBus) {
            document.getElementById('kpiEventBus').textContent = data.eventBus.totalCount.toLocaleString();
            document.getElementById('kpiEventBusSub').textContent = `${data.eventBus.avgLatencyMs != null ? data.eventBus.avgLatencyMs.toFixed(0) + 'ms' : '0ms'} avg delay`;
        }

        // Overview subsystems table
        const tbody = document.getElementById('overviewSubsystemsTable');
        if (tbody) {
            const rows = [
                { name: 'Webhook Deliveries', m: data.webhooks },
                { name: 'Workflow Automations', m: data.workflows },
                { name: 'Event Bus Outbox', m: data.eventBus },
                { name: 'Provider Activities', m: data.providerActivities }
            ];
            tbody.innerHTML = rows.map(r => `
                <tr>
                    <td><strong>${escapeHtml(r.name)}</strong></td>
                    <td>${r.m ? r.m.totalCount.toLocaleString() : '0'}</td>
                    <td style="color:var(--success-text);">${r.m ? r.m.successCount.toLocaleString() : '0'}</td>
                    <td style="color:var(--danger-text);">${r.m ? r.m.failureCount.toLocaleString() : '0'}</td>
                    <td>
                        <span class="badge ${r.m && r.m.successRate >= 95 ? 'badge-success' : (r.m && r.m.successRate >= 80 ? 'badge-warning' : 'badge-danger')}">
                            ${r.m ? r.m.successRate.toFixed(1) : '100.0'}%
                        </span>
                    </td>
                    <td>${r.m && r.m.avgLatencyMs != null ? r.m.avgLatencyMs.toFixed(0) + ' ms' : 'N/A'}</td>
                </tr>
            `).join('');
        }
    }

    async function loadActiveTab() {
        const { from, to } = computeDateRange(state.timeRange);

        switch (state.activeTab) {
            case 'tabOverview':
                await renderTimeline(from, to);
                break;
            case 'tabWebhooks':
                await renderWebhooksTab(from, to);
                break;
            case 'tabWorkflows':
                await renderWorkflowsTab(from, to);
                break;
            case 'tabEventBus':
                await renderEventBusTab(from, to);
                break;
            case 'tabProviders':
                await renderProvidersTab(from, to);
                break;
        }
    }

    async function renderTimeline(from, to) {
        const container = document.getElementById('timelineChart');
        const label = document.getElementById('timelineWindowLabel');
        if (!container) return;

        try {
            const ts = await IntegrationAnalyticsAPI.getTimeseries(from, to, state.interval);
            state.timeseriesData = ts;

            if (label) {
                label.textContent = `${ts.dataPoints.length} intervals (${state.interval.toLowerCase()})`;
            }

            if (!ts.dataPoints || ts.dataPoints.length === 0) {
                container.innerHTML = '<div class="state-box" style="width:100%;">No operations recorded in this window.</div>';
                return;
            }

            const maxOps = Math.max(...ts.dataPoints.map(d => d.totalOperations), 1);

            container.innerHTML = ts.dataPoints.map(dp => {
                const heightPct = Math.max(Math.round((dp.totalOperations / maxOps) * 100), 4);
                const successPct = dp.totalOperations > 0 ? Math.round((dp.successfulOperations / dp.totalOperations) * 100) : 100;
                const failPct = 100 - successPct;

                return `
                    <div class="chart-bar-group" title="${escapeHtml(dp.bucketLabel)}: ${dp.totalOperations} ops (${dp.successfulOperations} ok, ${dp.failedOperations} fail)">
                        <div class="chart-bar-col" style="height:${heightPct}%;">
                            <div class="chart-bar-fail" style="height:${failPct}%;"></div>
                            <div class="chart-bar-success" style="height:${successPct}%;"></div>
                        </div>
                        <div class="chart-label">${escapeHtml(dp.bucketLabel.split(' ')[0].slice(5))}</div>
                    </div>
                `;
            }).join('');
        } catch (err) {
            container.innerHTML = `<div class="state-box" style="color:var(--danger-text); width:100%;">Failed to load timeline: ${escapeHtml(err.message)}</div>`;
        }
    }

    async function renderWebhooksTab(from, to) {
        const tbody = document.getElementById('webhookDestinationsTable');
        try {
            const data = await IntegrationAnalyticsAPI.getWebhooks(from, to);
            state.webhooksData = data;

            document.getElementById('whAvgLatency').textContent = data.avgLatencyMs != null ? data.avgLatencyMs.toFixed(0) + ' ms' : 'N/A';
            document.getElementById('whP50').textContent = data.p50LatencyMs != null ? data.p50LatencyMs.toFixed(0) + ' ms' : 'N/A';
            document.getElementById('whP90').textContent = data.p90LatencyMs != null ? data.p90LatencyMs.toFixed(0) + ' ms' : 'N/A';
            document.getElementById('whP95').textContent = data.p95LatencyMs != null ? data.p95LatencyMs.toFixed(0) + ' ms' : 'N/A';
            document.getElementById('whDeadLetters').textContent = data.deadLetterCount.toLocaleString();

            if (!data.destinationBreakdown || data.destinationBreakdown.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" class="state-box">No webhook destinations configured or active.</td></tr>';
                return;
            }

            tbody.innerHTML = data.destinationBreakdown.map(d => `
                <tr>
                    <td><strong>${escapeHtml(d.endpointName)}</strong></td>
                    <td><code style="font-size:11px;">${escapeHtml(d.targetUrl)}</code></td>
                    <td>${d.uniqueDeliveries.toLocaleString()}</td>
                    <td>${d.totalAttempts.toLocaleString()}</td>
                    <td style="color:var(--success-text);">${d.successfulDeliveries.toLocaleString()}</td>
                    <td style="color:var(--danger-text);">${d.failedDeliveries.toLocaleString()}</td>
                    <td>${d.deadLetters > 0 ? `<span class="badge badge-danger">${d.deadLetters}</span>` : '0'}</td>
                    <td>
                        <span class="badge ${d.successRate >= 95 ? 'badge-success' : (d.successRate >= 80 ? 'badge-warning' : 'badge-danger')}">
                            ${d.successRate.toFixed(1)}%
                        </span>
                    </td>
                    <td>${d.avgLatencyMs != null ? d.avgLatencyMs.toFixed(0) + ' ms' : 'N/A'}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="9" class="state-box" style="color:var(--danger-text);">Failed: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function renderWorkflowsTab(from, to) {
        const tbody = document.getElementById('workflowRulesTable');
        try {
            const data = await IntegrationAnalyticsAPI.getWorkflows(from, to);
            state.workflowsData = data;

            if (!data.workflowBreakdown || data.workflowBreakdown.length === 0) {
                tbody.innerHTML = '<tr><td colspan="10" class="state-box">No workflow rules configured or active.</td></tr>';
                return;
            }

            tbody.innerHTML = data.workflowBreakdown.map(r => `
                <tr>
                    <td><strong>${escapeHtml(r.ruleName)}</strong></td>
                    <td><span class="badge badge-info">${escapeHtml(r.eventType || 'N/A')}</span></td>
                    <td>${escapeHtml(r.actionType || 'N/A')}</td>
                    <td>
                        <span class="badge ${r.enabled ? 'badge-success' : 'badge-neutral'}">
                            ${r.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                    </td>
                    <td>${r.totalExecutions.toLocaleString()}</td>
                    <td style="color:var(--success-text);">${r.successfulExecutions.toLocaleString()}</td>
                    <td style="color:var(--danger-text);">${r.failedExecutions.toLocaleString()}</td>
                    <td>${r.retryAttempts.toLocaleString()}</td>
                    <td>
                        <span class="badge ${r.successRate >= 95 ? 'badge-success' : (r.successRate >= 80 ? 'badge-warning' : 'badge-danger')}">
                            ${r.successRate.toFixed(1)}%
                        </span>
                    </td>
                    <td>${r.avgDurationMs != null ? r.avgDurationMs.toFixed(0) + ' ms' : 'N/A'}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="10" class="state-box" style="color:var(--danger-text);">Failed: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function renderEventBusTab(from, to) {
        const tbody = document.getElementById('ebEventTypesTable');
        try {
            const data = await IntegrationAnalyticsAPI.getEventBus(from, to);
            state.eventBusData = data;

            document.getElementById('ebPublished').textContent = data.totalPublished.toLocaleString();
            document.getElementById('ebProcessed').textContent = data.totalProcessed.toLocaleString();
            document.getElementById('ebPending').textContent = data.totalPending.toLocaleString();
            document.getElementById('ebFailed').textContent = data.totalFailed.toLocaleString();
            document.getElementById('ebAvgDelay').textContent = data.avgProcessingDelayMs != null ? data.avgProcessingDelayMs.toFixed(0) + ' ms' : 'N/A';

            const eventTypes = Object.entries(data.eventTypeBreakdown || {});
            if (eventTypes.length === 0) {
                tbody.innerHTML = '<tr><td colspan="2" class="state-box">No domain events published in this window.</td></tr>';
                return;
            }

            tbody.innerHTML = eventTypes.map(([type, count]) => `
                <tr>
                    <td><code>${escapeHtml(type)}</code></td>
                    <td><strong>${count.toLocaleString()}</strong></td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="2" class="state-box" style="color:var(--danger-text);">Failed: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function renderProvidersTab(from, to) {
        const tbody = document.getElementById('providersTable');
        try {
            const data = await IntegrationAnalyticsAPI.getProviders(from, to);
            state.providersData = data;

            if (data.aiUsageSummary && data.aiUsageSummary.measurementNotice) {
                const noticeEl = document.getElementById('aiMeasurementNotice');
                if (noticeEl) noticeEl.textContent = data.aiUsageSummary.measurementNotice;
            }

            if (!data.providers || data.providers.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="state-box">No integration providers connected.</td></tr>';
                return;
            }

            tbody.innerHTML = data.providers.map(p => `
                <tr>
                    <td><strong>${escapeHtml(p.instanceName)}</strong></td>
                    <td><code>${escapeHtml(p.providerId)}</code></td>
                    <td>${escapeHtml(p.category)}</td>
                    <td>
                        <span class="badge ${p.enabled ? 'badge-success' : 'badge-neutral'}">
                            ${escapeHtml(p.lifecycleState)}
                        </span>
                    </td>
                    <td>${p.totalActivities.toLocaleString()}</td>
                    <td>${p.lastActivityAt ? escapeHtml(p.lastActivityAt.replace('T', ' ').slice(0, 16)) : 'None'}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="6" class="state-box" style="color:var(--danger-text);">Failed: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Event Listeners
    document.addEventListener('DOMContentLoaded', () => {
        // Tab switching
        document.querySelectorAll('.tab-btn').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
                document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

                const tabId = btn.getAttribute('data-tab');
                btn.classList.add('active');
                const targetContent = document.getElementById(tabId);
                if (targetContent) targetContent.classList.add('active');

                state.activeTab = tabId;
                await loadActiveTab();
            });
        });

        // Time range selection
        const rangeSel = document.getElementById('timeRangeSelect');
        if (rangeSel) {
            rangeSel.addEventListener('change', (e) => {
                state.timeRange = e.target.value;
                loadDashboard();
            });
        }

        // Interval selection
        const intervalSel = document.getElementById('intervalSelect');
        if (intervalSel) {
            intervalSel.addEventListener('change', (e) => {
                state.interval = e.target.value;
                loadDashboard();
            });
        }

        // Refresh button
        const refreshBtn = document.getElementById('btnRefresh');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', () => {
                loadDashboard();
            });
        }

        // Export button
        const exportBtn = document.getElementById('btnExport');
        if (exportBtn) {
            exportBtn.addEventListener('click', async () => {
                try {
                    exportBtn.disabled = true;
                    exportBtn.textContent = 'Exporting...';
                    const { from, to } = computeDateRange(state.timeRange);
                    await IntegrationAnalyticsAPI.exportCsv(from, to);
                } catch (err) {
                    showError('Export error: ' + err.message);
                } finally {
                    exportBtn.disabled = false;
                    exportBtn.innerHTML = `
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>
                        Export CSV
                    `;
                }
            });
        }

        // Initial Load
        loadDashboard();
    });
})();
