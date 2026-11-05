/**
 * HirrApp Super Admin - Observability Dashboard Controller (Module 34)
 */
document.addEventListener('DOMContentLoaded', () => {
    // Render sidebar if present
    if (window.SuperAdminSidebar) {
        window.SuperAdminSidebar.render();
    }

    const state = {
        autoRefresh: true,
        refreshIntervalMs: 10000,
        timer: null
    };

    // Elements
    const healthBadge = document.getElementById('healthBadge');
    const healthText = document.getElementById('healthText');
    const metricReqCount = document.getElementById('metricReqCount');
    const metricErrRate = document.getElementById('metricErrRate');
    const metricP95 = document.getElementById('metricP95');
    const metricJvmHeap = document.getElementById('metricJvmHeap');
    const metricDbPool = document.getElementById('metricDbPool');
    const metricActiveAlerts = document.getElementById('metricActiveAlerts');

    const tracesTableBody = document.querySelector('#tracesTable tbody');
    const alertsTableBody = document.querySelector('#alertsTable tbody');
    const historyTableBody = document.querySelector('#alertHistoryTable tbody');

    // Tab Navigation
    document.querySelectorAll('.tab-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const target = btn.dataset.tab;
            const contentEl = document.getElementById(target);
            if (contentEl) contentEl.classList.add('active');

            if (target === 'tabTraces') loadTraces();
            if (target === 'tabAlerts') loadAlerts();
        });
    });

    // Auto-refresh toggle
    const btnAutoRefresh = document.getElementById('btnAutoRefresh');
    if (btnAutoRefresh) {
        btnAutoRefresh.addEventListener('click', () => {
            state.autoRefresh = !state.autoRefresh;
            btnAutoRefresh.textContent = state.autoRefresh ? 'Auto-Refresh: ON (10s)' : 'Auto-Refresh: PAUSED';
            btnAutoRefresh.className = state.autoRefresh ? 'btn btn-primary' : 'btn btn-outline';
        });
    }

    // Refresh Now Button
    const btnRefreshNow = document.getElementById('btnRefreshNow');
    if (btnRefreshNow) {
        btnRefreshNow.addEventListener('click', refreshDashboard);
    }

    // Filter Traces
    const btnFilterTraces = document.getElementById('btnFilterTraces');
    if (btnFilterTraces) {
        btnFilterTraces.addEventListener('click', loadTraces);
    }

    // Redaction Sandbox
    const btnRunRedact = document.getElementById('btnRunRedact');
    const redactInput = document.getElementById('redactInput');
    const redactOutput = document.getElementById('redactOutput');
    const redactNotice = document.getElementById('redactNotice');

    if (btnRunRedact && redactInput && redactOutput) {
        btnRunRedact.addEventListener('click', async () => {
            const val = redactInput.value;
            try {
                const res = await window.ObservabilityApi.testRedaction(val);
                if (res && res.data) {
                    redactOutput.textContent = res.data.redacted;
                    if (res.data.redactionDetected) {
                        redactNotice.innerHTML = '<span style="color: #10b981;">&#10003; Sensitive tokens/secrets detected and masked successfully.</span>';
                    } else {
                        redactNotice.innerHTML = '<span style="color: #9ca3af;">No sensitive credentials or payment data detected in payload.</span>';
                    }
                }
            } catch (err) {
                redactOutput.textContent = 'Error executing redaction: ' + err.message;
            }
        });
    }

    // Alert simulation
    const btnSimulateAlert = document.getElementById('btnSimulateAlert');
    if (btnSimulateAlert) {
        btnSimulateAlert.addEventListener('click', async () => {
            const metric = document.getElementById('simMetricSelect').value;
            const val = parseFloat(document.getElementById('simMetricValue').value);
            try {
                await window.ObservabilityApi.evaluateMetric(metric, val);
                loadAlerts();
                refreshDashboard();
            } catch (e) {
                alert('Alert simulation failed: ' + e.message);
            }
        });
    }

    async function loadHealth() {
        try {
            const res = await window.ObservabilityApi.fetchHealthSummary();
            if (res && res.data) {
                const d = res.data;
                const status = d.status || 'UP';
                if (healthBadge) {
                    healthBadge.className = 'status-dot ' + (status === 'UP' ? '' : (status === 'DEGRADED' ? 'degraded' : 'down'));
                }
                if (healthText) {
                    healthText.innerHTML = `<strong>System Status:</strong> ${status} | DB: <strong>${d.databaseStatus}</strong> | Cache: <strong>${d.cacheSubsystem}</strong> | Tracing: <strong>${d.tracingStatus} (${d.traceExporter})</strong>`;
                }
            }
        } catch (err) {
            console.error('Failed to load health:', err);
        }
    }

    async function loadMetrics() {
        try {
            const res = await window.ObservabilityApi.fetchMetricsSummary();
            if (res && res.data) {
                const m = res.data;
                if (metricReqCount) metricReqCount.textContent = m.httpRequestsTotal.toLocaleString();
                if (metricErrRate) {
                    metricErrRate.textContent = `${m.errorRatePercent}%`;
                    metricErrRate.style.color = m.errorRatePercent > 5.0 ? '#ef4444' : '#f9fafb';
                }
                if (metricP95) metricP95.textContent = `${m.p95LatencyMs} ms`;
                if (metricJvmHeap) metricJvmHeap.textContent = `${m.jvmHeapUsedPercent}% (${Math.round(m.jvmHeapUsedBytes / 1048576)} MB)`;
                if (metricDbPool) metricDbPool.textContent = `${m.dbPoolUtilizationPercent}% (${m.dbActiveConnections}/${m.dbMaxConnections})`;
                if (metricActiveAlerts) {
                    metricActiveAlerts.textContent = m.activeAlertsCount;
                    metricActiveAlerts.style.color = m.activeAlertsCount > 0 ? '#ef4444' : '#10b981';
                }
            }
        } catch (err) {
            console.error('Failed to load metrics:', err);
        }
    }

    async function loadTraces() {
        if (!tracesTableBody) return;
        try {
            const traceId = document.getElementById('filterTraceId') ? document.getElementById('filterTraceId').value : '';
            const name = document.getElementById('filterSpanName') ? document.getElementById('filterSpanName').value : '';
            const status = document.getElementById('filterSpanStatus') ? document.getElementById('filterSpanStatus').value : '';

            const params = {};
            if (traceId) params.traceId = traceId;
            if (name) params.name = name;
            if (status) params.status = status;

            const res = await window.ObservabilityApi.fetchRecentTraces(params);
            tracesTableBody.innerHTML = '';

            const traces = (res && res.data) ? res.data : [];
            if (traces.length === 0) {
                tracesTableBody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--obs-text-muted);">No trace spans captured matching criteria</td></tr>';
                return;
            }

            traces.forEach(t => {
                const tr = document.createElement('tr');
                const badgeClass = t.status === 'OK' ? 'badge-resolved' : 'badge-firing';
                tr.innerHTML = `
                    <td><span class="trace-id-pill" title="${t.traceId}">${t.traceId.substring(0, 16)}...</span></td>
                    <td><code>${t.spanId}</code></td>
                    <td><strong>${escapeHtml(t.name)}</strong></td>
                    <td><span class="badge badge-sev3">${t.kind}</span></td>
                    <td><span class="badge ${badgeClass}">${t.status}</span></td>
                    <td>${t.durationMs} ms</td>
                    <td>${new Date(t.startTime).toLocaleTimeString()}</td>
                `;
                tracesTableBody.appendChild(tr);
            });
        } catch (err) {
            console.error('Failed to load traces:', err);
        }
    }

    async function loadAlerts() {
        if (!alertsTableBody) return;
        try {
            const activeRes = await window.ObservabilityApi.fetchActiveAlerts();
            const historyRes = await window.ObservabilityApi.fetchAlertHistory();

            alertsTableBody.innerHTML = '';
            const active = (activeRes && activeRes.data) ? activeRes.data : [];

            if (active.length === 0) {
                alertsTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #10b981; padding: 20px;">No alerts currently firing. All systems within SLO thresholds.</td></tr>';
            } else {
                active.forEach(a => {
                    const tr = document.createElement('tr');
                    const sevClass = a.severity === 'SEV_1_CRITICAL' ? 'badge-sev1' : (a.severity === 'SEV_2_MAJOR' ? 'badge-sev2' : 'badge-sev3');
                    const runbook = a.annotations && a.annotations.runbook ? `<a href="/${a.annotations.runbook}" target="_blank" style="color: var(--obs-accent);">Runbook</a>` : '—';
                    tr.innerHTML = `
                        <td><strong>${escapeHtml(a.ruleName)}</strong></td>
                        <td><span class="badge ${sevClass}">${a.severity}</span></td>
                        <td><span class="badge badge-firing">${a.status}</span></td>
                        <td>${a.currentMetricValue} (Threshold: ${a.threshold})</td>
                        <td>${new Date(a.triggeredAt).toLocaleTimeString()}</td>
                        <td>${runbook}</td>
                    `;
                    alertsTableBody.appendChild(tr);
                });
            }

            if (historyTableBody) {
                historyTableBody.innerHTML = '';
                const history = (historyRes && historyRes.data) ? historyRes.data : [];
                if (history.length === 0) {
                    historyTableBody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--obs-text-muted);">No historic alert events recorded</td></tr>';
                } else {
                    history.slice().reverse().slice(0, 20).forEach(h => {
                        const tr = document.createElement('tr');
                        const statusClass = h.status === 'RESOLVED' ? 'badge-resolved' : 'badge-firing';
                        tr.innerHTML = `
                            <td>${escapeHtml(h.ruleName)}</td>
                            <td>${h.severity}</td>
                            <td><span class="badge ${statusClass}">${h.status}</span></td>
                            <td>${new Date(h.triggeredAt).toLocaleTimeString()}</td>
                            <td>${h.resolvedAt ? new Date(h.resolvedAt).toLocaleTimeString() : '—'}</td>
                        `;
                        historyTableBody.appendChild(tr);
                    });
                }
            }
        } catch (err) {
            console.error('Failed to load alerts:', err);
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/[&<>"']/g, s => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[s]));
    }

    async function refreshDashboard() {
        await Promise.allSettled([loadHealth(), loadMetrics(), loadTraces(), loadAlerts()]);
    }

    // Initial load
    refreshDashboard();

    // Auto-refresh loop
    state.timer = setInterval(() => {
        if (state.autoRefresh) {
            refreshDashboard();
        }
    }, state.refreshIntervalMs);
});

