/**
 * HirrApp Support Service Health Monitoring & Alerting Console (Module 107)
 */
import { HealthMonitoringApiClient } from './health-monitoring.api.js';

export class SupportHealthMonitoringConsole {
    constructor() {
        this.api = new HealthMonitoringApiClient();
        this.services = [];
        this.alerts = [];
        this.rules = [];
        this.catalog = null;
        this.summary = null;

        this.init();
    }

    async init() {
        this.bindEvents();
        await this.loadAll();
    }

    bindEvents() {
        // Tab switching
        const tabLinks = document.querySelectorAll('.tab-link');
        tabLinks.forEach(link => {
            link.addEventListener('click', (e) => {
                const targetTab = e.target.getAttribute('data-tab');
                this.switchTab(targetTab);
            });
        });

        // Global refresh
        const btnRefresh = document.getElementById('btnRefresh');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => this.loadAll());
        }

        // Global probe
        const btnProbeAll = document.getElementById('btnProbeAll');
        if (btnProbeAll) {
            btnProbeAll.addEventListener('click', () => this.probeService('hyrrapp-core'));
        }

        // Create rule modal triggers
        const btnCreateRule = document.getElementById('btnCreateRule');
        if (btnCreateRule) {
            btnCreateRule.addEventListener('click', () => this.openModal('modalCreateRule'));
        }

        // Modal close buttons
        const closeBtns = document.querySelectorAll('.modal-close, .btn-modal-cancel');
        closeBtns.forEach(btn => {
            btn.addEventListener('click', () => this.closeAllModals());
        });

        // Form submissions
        const formCreateRule = document.getElementById('formCreateRule');
        if (formCreateRule) {
            formCreateRule.addEventListener('submit', (e) => this.handleCreateRuleSubmit(e));
        }

        const formAcknowledge = document.getElementById('formAcknowledgeAlert');
        if (formAcknowledge) {
            formAcknowledge.addEventListener('submit', (e) => this.handleAcknowledgeSubmit(e));
        }

        const formResolve = document.getElementById('formResolveAlert');
        if (formResolve) {
            formResolve.addEventListener('submit', (e) => this.handleResolveSubmit(e));
        }
    }

    switchTab(tabId) {
        document.querySelectorAll('.tab-link').forEach(l => l.classList.remove('active'));
        document.querySelectorAll('.mon-tab-panel').forEach(p => p.classList.remove('active'));

        const targetLink = document.querySelector(`.tab-link[data-tab="${tabId}"]`);
        const targetPanel = document.getElementById(tabId);

        if (targetLink) targetLink.classList.add('active');
        if (targetPanel) targetPanel.classList.add('active');
    }

    async loadAll() {
        try {
            await Promise.all([
                this.loadDashboardSummary(),
                this.loadServices(),
                this.loadAlerts(),
                this.loadRules(),
                this.loadCatalog()
            ]);
        } catch (err) {
            console.error('Failed to load health monitoring data:', err);
        }
    }

    async loadDashboardSummary() {
        try {
            const summary = await this.api.getDashboardSummary();
            this.summary = summary;
            this.renderSummaryKPIs(summary);
        } catch (e) {
            console.warn('Dashboard summary load error:', e);
        }
    }

    renderSummaryKPIs(summary) {
        if (!summary) return;

        // Badge
        const badge = document.getElementById('systemHealthBadge');
        if (badge) {
            badge.textContent = summary.systemStatus || 'HEALTHY';
            badge.className = `status-pill status-${(summary.systemStatus || 'healthy').toLowerCase()}`;
        }

        // KPI 1: Services
        const kpiServices = document.getElementById('kpiServicesCount');
        if (kpiServices) {
            kpiServices.textContent = `${summary.healthyServices || 0} / ${summary.totalServices || 0}`;
        }

        // KPI 2: Active Alerts
        const kpiAlerts = document.getElementById('kpiActiveAlertsCount');
        if (kpiAlerts) {
            kpiAlerts.textContent = summary.activeAlertsCount || 0;
        }

        // KPI 3: Latency & Error Rate
        const kpiLatency = document.getElementById('kpiP95Latency');
        if (kpiLatency && summary.systemMetrics) {
            kpiLatency.textContent = `${summary.systemMetrics.p95LatencyMs || 0} ms`;
        }

        // KPI 4: Heap Memory
        const kpiHeap = document.getElementById('kpiHeapMemory');
        if (kpiHeap && summary.systemMetrics) {
            kpiHeap.textContent = `${summary.systemMetrics.heapUsedMb || 0} MB`;
        }
    }

    async loadServices() {
        try {
            this.services = await this.api.getServices();
            this.renderServicesTable(this.services);
        } catch (e) {
            console.error('Services load failed:', e);
        }
    }

    renderServicesTable(services) {
        const tbody = document.getElementById('servicesTableBody');
        if (!tbody) return;

        if (!services || services.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No services registered.</td></tr>';
            return;
        }

        tbody.innerHTML = services.map(s => `
            <tr>
                <td><strong>${s.serviceId}</strong><br><small style="color: var(--text-muted);">${s.serviceName}</small></td>
                <td><span style="font-family: var(--font-mono); font-size: 11px;">${s.environment}</span></td>
                <td><span style="font-family: var(--font-mono); font-size: 11px;">v${s.version}</span></td>
                <td><span class="status-pill status-${(s.healthStatus || 'healthy').toLowerCase()}">${s.healthStatus}</span></td>
                <td><span style="color: ${s.readinessStatus === 'READY' ? 'var(--color-success)' : 'var(--color-danger)'}; font-weight: 600;">${s.readinessStatus}</span></td>
                <td><span style="color: ${s.livenessStatus === 'ALIVE' ? 'var(--color-success)' : 'var(--color-danger)'}; font-weight: 600;">${s.livenessStatus}</span></td>
                <td>${s.consecutiveFailures > 0 ? `<span style="color: var(--color-danger); font-weight: 700;">${s.consecutiveFailures}</span>` : '0'}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.monConsole.probeService('${s.serviceId}')">Probe</button>
                </td>
            </tr>
        `).join('');
    }

    async probeService(serviceId) {
        try {
            const result = await this.api.probeService(serviceId);
            alert(`Probe completed for ${serviceId}!\nOverall: ${result.overallStatus}\nReadiness: ${result.readinessStatus}\nLiveness: ${result.livenessStatus}\nLatency: ${result.latencyMs}ms`);
            await this.loadAll();
        } catch (e) {
            alert(`Probe failed: ${e.message}`);
        }
    }

    async loadAlerts() {
        try {
            this.alerts = await this.api.getAlerts();
            this.renderAlertsTable(this.alerts);
        } catch (e) {
            console.error('Alerts load failed:', e);
        }
    }

    renderAlertsTable(alerts) {
        const tbody = document.getElementById('alertsTableBody');
        if (!tbody) return;

        if (!alerts || alerts.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No alert incidents recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = alerts.map(a => {
            const isFiring = a.status === 'FIRING';
            const isAck = a.status === 'ACKNOWLEDGED';
            const isResolved = a.status === 'RESOLVED';
            const isSuppressed = a.status === 'SUPPRESSED';

            let actionsHtml = '';
            if (isFiring) {
                actionsHtml += `<button class="btn btn-warning btn-sm" style="margin-right: 4px;" onclick="window.monConsole.openAcknowledgeModal('${a.alertId}')">Ack</button>`;
                actionsHtml += `<button class="btn btn-primary btn-sm" style="margin-right: 4px;" onclick="window.monConsole.openResolveModal('${a.alertId}')">Resolve</button>`;
            } else if (isAck) {
                actionsHtml += `<button class="btn btn-primary btn-sm" style="margin-right: 4px;" onclick="window.monConsole.openResolveModal('${a.alertId}')">Resolve</button>`;
            }
            if (!isResolved && !isSuppressed) {
                actionsHtml += `<button class="btn btn-secondary btn-sm" style="margin-right: 4px;" onclick="window.monConsole.suppressAlert('${a.alertId}')">Suppress</button>`;
            }
            actionsHtml += `<button class="btn btn-secondary btn-sm" onclick="window.monConsole.viewLifecycleEvents('${a.alertId}')">Audit</button>`;

            return `
                <tr>
                    <td><strong style="font-family: var(--font-mono);">${a.alertId}</strong></td>
                    <td>${a.serviceId}<br><small style="color: var(--text-muted);">${a.metricName}</small></td>
                    <td><span class="sev-badge ${this.getSeverityClass(a.severity)}">${a.severity}</span></td>
                    <td><span class="status-pill status-${(a.status || 'firing').toLowerCase()}">${a.status}</span></td>
                    <td><span style="font-family: var(--font-mono);">${a.currentValue.toFixed(2)}</span> / <span style="color: var(--text-muted); font-family: var(--font-mono);">${a.thresholdValue.toFixed(2)}</span></td>
                    <td><span style="font-weight: 700;">${a.occurrenceCount}</span></td>
                    <td><small style="color: var(--text-muted);">${new Date(a.lastTriggeredAt).toLocaleTimeString()}</small></td>
                    <td>${actionsHtml}</td>
                </tr>
            `;
        }).join('');
    }

    getSeverityClass(sev) {
        if (!sev) return 'sev-4';
        if (sev.includes('1') || sev.includes('CRITICAL')) return 'sev-1';
        if (sev.includes('2') || sev.includes('MAJOR')) return 'sev-2';
        if (sev.includes('3') || sev.includes('MINOR')) return 'sev-3';
        return 'sev-4';
    }

    async loadRules() {
        try {
            this.rules = await this.api.getRules();
            this.renderRulesTable(this.rules);
        } catch (e) {
            console.error('Rules load failed:', e);
        }
    }

    renderRulesTable(rules) {
        const tbody = document.getElementById('rulesTableBody');
        if (!tbody) return;

        if (!rules || rules.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No rules configured.</td></tr>';
            return;
        }

        tbody.innerHTML = rules.map(r => `
            <tr>
                <td><strong>${r.ruleName}</strong><br><small style="color: var(--text-muted); font-family: var(--font-mono);">${r.ruleId}</small></td>
                <td>${r.serviceId}</td>
                <td><span style="font-family: var(--font-mono);">${r.metricName}</span></td>
                <td><span style="font-weight: 700; color: var(--color-primary);">${r.operator} ${r.threshold}</span></td>
                <td><span class="sev-badge ${this.getSeverityClass(r.severity)}">${r.severity}</span></td>
                <td><span class="status-pill ${r.enabled ? 'status-healthy' : 'status-suppressed'}">${r.enabled ? 'ENABLED' : 'DISABLED'}</span></td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.monConsole.testRuleEvaluation('${r.ruleId}', ${r.threshold + 5.0})">Test Breach</button>
                    <button class="btn btn-secondary btn-sm" onclick="window.monConsole.testRuleEvaluation('${r.ruleId}', ${Math.max(0, r.threshold - 5.0)})">Test Normal</button>
                </td>
            </tr>
        `).join('');
    }

    async testRuleEvaluation(ruleId, metricValue) {
        try {
            const occurrence = await this.api.evaluateRule(ruleId, metricValue);
            if (occurrence) {
                alert(`Rule evaluation result:\nStatus: ${occurrence.status}\nCurrent Value: ${occurrence.currentValue}\nOccurrences: ${occurrence.occurrenceCount}`);
            } else {
                alert(`Rule evaluation completed: No breach or alert resolved automatically.`);
            }
            await this.loadAll();
        } catch (e) {
            alert(`Evaluation error: ${e.message}`);
        }
    }

    async loadCatalog() {
        try {
            this.catalog = await this.api.getCatalog();
            this.renderCatalog(this.catalog);
        } catch (e) {
            console.error('Catalog load failed:', e);
        }
    }

    renderCatalog(catalog) {
        if (!catalog) return;

        const domainsList = document.getElementById('catalogDomainsList');
        if (domainsList && catalog.domains) {
            domainsList.innerHTML = catalog.domains.map(d => `
                <div style="background: var(--bg-surface); padding: 12px 16px; border-radius: 8px; margin-bottom: 8px;">
                    <strong style="color: var(--color-primary);">${d.domainKey}</strong> &bull; ${d.name}
                </div>
            `).join('');
        }

        const invariantsList = document.getElementById('catalogInvariantsList');
        if (invariantsList && catalog.invariants) {
            invariantsList.innerHTML = catalog.invariants.map(inv => `
                <div style="background: var(--bg-surface); padding: 12px 16px; border-radius: 8px; margin-bottom: 8px;">
                    <span class="status-pill status-healthy" style="margin-right: 8px;">${inv.id}</span>
                    <strong>${inv.name}</strong>
                </div>
            `).join('');
        }
    }

    openAcknowledgeModal(alertId) {
        const inputAlertId = document.getElementById('ackAlertId');
        if (inputAlertId) inputAlertId.value = alertId;
        this.openModal('modalAcknowledgeAlert');
    }

    openResolveModal(alertId) {
        const inputAlertId = document.getElementById('resolveAlertId');
        if (inputAlertId) inputAlertId.value = alertId;
        this.openModal('modalResolveAlert');
    }

    async suppressAlert(alertId) {
        if (!confirm(`Are you sure you want to suppress alert ${alertId}?`)) return;
        try {
            await this.api.suppressAlert(alertId, 'Suppressed by SRE operator');
            await this.loadAll();
        } catch (e) {
            alert(`Failed to suppress alert: ${e.message}`);
        }
    }

    async viewLifecycleEvents(alertId) {
        try {
            const events = await this.api.getAlertEvents(alertId);
            const container = document.getElementById('timelineContainer');
            if (!container) return;

            if (!events || events.length === 0) {
                container.innerHTML = '<p style="color: var(--text-muted); font-size: 13px;">No events recorded.</p>';
            } else {
                container.innerHTML = events.map(ev => `
                    <div class="timeline-item">
                        <div class="timeline-point"></div>
                        <div class="timeline-content">
                            <div class="timeline-title">${ev.eventType} &bull; ${ev.newStatus} (Actor: ${ev.actor})</div>
                            <div class="timeline-meta">${ev.note || 'No note'} &bull; ${new Date(ev.createdAt).toLocaleString()}</div>
                        </div>
                    </div>
                `).join('');
            }

            const header = document.getElementById('lifecycleModalAlertId');
            if (header) header.textContent = alertId;

            this.openModal('modalLifecycleEvents');
        } catch (e) {
            alert(`Failed to load lifecycle events: ${e.message}`);
        }
    }

    async handleAcknowledgeSubmit(e) {
        e.preventDefault();
        const alertId = document.getElementById('ackAlertId').value;
        const note = document.getElementById('ackNote').value;
        try {
            await this.api.acknowledgeAlert(alertId, note);
            this.closeAllModals();
            await this.loadAll();
        } catch (err) {
            alert(`Acknowledge failed: ${err.message}`);
        }
    }

    async handleResolveSubmit(e) {
        e.preventDefault();
        const alertId = document.getElementById('resolveAlertId').value;
        const reason = document.getElementById('resolveReason').value;
        try {
            await this.api.resolveAlert(alertId, reason);
            this.closeAllModals();
            await this.loadAll();
        } catch (err) {
            alert(`Resolve failed: ${err.message}`);
        }
    }

    async handleCreateRuleSubmit(e) {
        e.preventDefault();
        const ruleData = {
            ruleId: document.getElementById('ruleId').value,
            ruleName: document.getElementById('ruleName').value,
            serviceId: document.getElementById('ruleServiceId').value,
            metricName: document.getElementById('ruleMetricName').value,
            operator: document.getElementById('ruleOperator').value,
            threshold: parseFloat(document.getElementById('ruleThreshold').value),
            severity: document.getElementById('ruleSeverity').value,
            enabled: document.getElementById('ruleEnabled').checked
        };

        try {
            await this.api.createRule(ruleData);
            this.closeAllModals();
            await this.loadAll();
        } catch (err) {
            alert(`Failed to create rule: ${err.message}`);
        }
    }

    openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.classList.add('open');
    }

    closeAllModals() {
        document.querySelectorAll('.modal-backdrop').forEach(m => m.classList.remove('open'));
    }
}

// Global bootstrap
document.addEventListener('DOMContentLoaded', () => {
    window.monConsole = new SupportHealthMonitoringConsole();
});

