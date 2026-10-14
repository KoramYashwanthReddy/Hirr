(() => {
    const $ = id => document.getElementById(id);

    function badgeHtml(state) {
        const cls = String(state || 'unknown').toLowerCase();
        return `<span class="badge badge-${cls}">${state || 'UNKNOWN'}</span>`;
    }

    function timeAgo(dateStr) {
        if (!dateStr) return 'Never';
        const d = new Date(dateStr);
        const sec = Math.floor((new Date() - d) / 1000);
        if (sec < 60) return `${sec}s ago`;
        if (sec < 3600) return `${Math.floor(sec / 60)}m ago`;
        if (sec < 86400) return `${Math.floor(sec / 3600)}h ago`;
        return `${Math.floor(sec / 86400)}d ago`;
    }

    async function loadDashboard() {
        const windowMinutes = parseInt($('timeWindow').value, 10) || 1440;
        try {
            const data = await IntegrationHealthAPI.getSummary(windowMinutes);
            renderDashboard(data);
        } catch (err) {
            console.error('Failed to load integration health telemetry:', err);
            $('valOverall').textContent = 'ERROR';
            $('valOverall').style.color = '#dc2626';
        }
    }

    function renderDashboard(data) {
        if (!data) return;

        // KPI metrics
        $('valOverall').textContent = data.overallHealth || 'UNKNOWN';
        $('valHealthy').textContent = data.healthyCount || 0;
        $('valDegraded').textContent = data.degradedCount || 0;
        $('valUnhealthy').textContent = data.unhealthyCount || 0;
        $('valDisabled').textContent = data.disabledCount || 0;
        $('valUnknown').textContent = data.unknownCount || 0;

        const overallEl = $('valOverall');
        switch (data.overallHealth) {
            case 'HEALTHY': overallEl.style.color = '#16a34a'; break;
            case 'DEGRADED': overallEl.style.color = '#d97706'; break;
            case 'UNHEALTHY': overallEl.style.color = '#dc2626'; break;
            case 'DISABLED': overallEl.style.color = '#64748b'; break;
            default: overallEl.style.color = '#8b5cf6'; break;
        }

        // Active Alerts
        const alertsSection = $('alertsSection');
        const alertsList = $('alertsList');
        if (data.activeAlerts && data.activeAlerts.length > 0) {
            alertsSection.hidden = false;
            alertsList.innerHTML = data.activeAlerts.map(a => `
                <div class="alert-item ${a.severity === 'WARNING' ? 'alert-warning' : ''}">
                    <div>
                        <h4 class="alert-title">${escapeHtml(a.title)}</h4>
                        <p class="alert-desc">${escapeHtml(a.description)} &middot; <span style="font-size:11px;">Detected ${timeAgo(a.detectedAt)}</span></p>
                    </div>
                    <div>
                        ${a.status === 'ACTIVE' ? `
                            <button class="btn btn-sm" onclick="ackAlert('${a.alertId}')">Acknowledge</button>
                        ` : `<span class="badge badge-healthy">ACKNOWLEDGED</span>`}
                    </div>
                </div>
            `).join('');
        } else {
            alertsSection.hidden = true;
            alertsList.innerHTML = '';
        }

        // Instances Grid
        const instancesGrid = $('instancesGrid');
        $('instanceCount').textContent = `${(data.instances || []).length} configured`;

        if (!data.instances || data.instances.length === 0) {
            instancesGrid.innerHTML = `<div class="empty-state">No integration instances configured yet. Connect a provider from the Hub.</div>`;
        } else {
            instancesGrid.innerHTML = data.instances.map(i => `
                <div class="instance-card">
                    <div>
                        <div class="card-header">
                            <div>
                                <h3 class="card-title">${escapeHtml(i.name)}</h3>
                                <div class="card-subtitle">${escapeHtml(i.providerId)} &middot; ${escapeHtml(i.scope)}</div>
                            </div>
                            ${badgeHtml(i.healthState)}
                        </div>
                        <div class="card-body">
                            <div class="detail-row">
                                <span style="color:var(--text-muted);">Lifecycle</span>
                                <span style="font-weight:600;">${i.lifecycleState}</span>
                            </div>
                            <div class="detail-row">
                                <span style="color:var(--text-muted);">Last Verified</span>
                                <span style="font-weight:600;">${timeAgo(i.lastHealthCheckedAt)}</span>
                            </div>
                            ${i.lastValidationStatus ? `
                            <div class="detail-row">
                                <span style="color:var(--text-muted);">Validation</span>
                                <span style="font-weight:600;">${i.lastValidationStatus}</span>
                            </div>` : ''}
                            ${i.lastErrorSummary ? `
                            <div style="margin-top:8px; padding:8px; background:#fee2e2; border-radius:6px; color:#991b1b; font-size:12px;">
                                ${escapeHtml(i.lastErrorSummary)}
                            </div>` : ''}
                        </div>
                    </div>
                    <div class="card-footer">
                        ${i.adapterSupportsLiveProbe && i.enabled ? `
                            <button class="btn btn-sm" onclick="checkInstance(${i.id}, this)">Verify Connection</button>
                        ` : ''}
                        <a href="/app/integrations/" class="btn btn-sm">Configure</a>
                    </div>
                </div>
            `).join('');
        }

        // Webhooks Table
        const webhooksBody = $('webhooksBody');
        if (!data.webhooks || data.webhooks.length === 0) {
            webhooksBody.innerHTML = `<tr><td colspan="7" class="empty-state">No webhook endpoints configured.</td></tr>`;
        } else {
            webhooksBody.innerHTML = data.webhooks.map(w => {
                const rate = Math.round(w.successRate || 0);
                const rateCls = rate >= 95 ? '#16a34a' : (rate >= 75 ? '#d97706' : '#dc2626');
                return `
                    <tr>
                        <td>
                            <strong>${escapeHtml(w.endpointName)}</strong>
                            <div class="mono" style="color:var(--text-muted); font-size:11px;">${escapeHtml(w.url)}</div>
                        </td>
                        <td>${badgeHtml(w.healthState)}</td>
                        <td>${w.totalDeliveriesWindow}</td>
                        <td>
                            <div class="progress-bar-bg">
                                <div class="progress-bar-fill" style="width:${rate}%; background:${rateCls};"></div>
                            </div>
                            <span>${rate}%</span>
                        </td>
                        <td>${w.pendingDeliveriesCount}</td>
                        <td style="color:var(--text-muted);">${w.oldestPendingAgeSeconds != null ? w.oldestPendingAgeSeconds + 's' : '-'}</td>
                        <td>
                            ${w.deadLetterCount > 0 ? `
                                <span class="badge badge-unhealthy">${w.deadLetterCount} DEAD</span>
                            ` : '0'}
                        </td>
                    </tr>
                `;
            }).join('');
        }

        // Workflows & Event Bus
        const wf = data.workflowHealth;
        if (wf) {
            $('badgeWorkflow').className = `badge badge-${String(wf.healthState).toLowerCase()}`;
            $('badgeWorkflow').textContent = wf.healthState;
            $('wfTotalRules').textContent = `${wf.activeWorkflows} active / ${wf.totalWorkflows} total`;
            $('wfSuccessRate').textContent = `${Math.round(wf.successRate)}% (${wf.totalExecutionsWindow} runs)`;
            $('wfStalled').textContent = wf.stalledExecutionsCount;
            $('wfExhausted').textContent = wf.retryExhaustedCount;
        }

        const bus = data.eventBusHealth;
        if (bus) {
            $('badgeEventBus').className = `badge badge-${String(bus.healthState).toLowerCase()}`;
            $('badgeEventBus').textContent = bus.healthState;
            $('busBacklog').textContent = `${bus.pendingBacklogCount} pending`;
            $('busOldestAge').textContent = bus.oldestUnprocessedAgeSeconds != null ? `${bus.oldestUnprocessedAgeSeconds}s` : 'None';
            $('busProcessed').textContent = bus.processedWindow;
            $('busFailed').textContent = bus.failedWindow;
        }
    }

    window.ackAlert = async function(alertId) {
        try {
            await IntegrationHealthAPI.acknowledgeAlert(alertId, 'Acknowledged via UI');
            await loadDashboard();
        } catch (e) {
            alert('Failed to acknowledge alert: ' + e.message);
        }
    };

    window.checkInstance = async function(id, btn) {
        btn.disabled = true;
        btn.textContent = 'Probing…';
        try {
            await IntegrationHealthAPI.checkInstance(id);
            await loadDashboard();
        } catch (e) {
            alert('Health check failed: ' + e.message);
            btn.disabled = false;
            btn.textContent = 'Verify Connection';
        }
    };

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;');
    }

    $('btnRefresh').onclick = () => loadDashboard();
    $('timeWindow').onchange = () => loadDashboard();

    // Initial load
    loadDashboard();
})();
