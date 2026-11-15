/**
 * HirrApp Support Resilience Patterns, Timeouts & Circuit Breakers Console (Module 108)
 */
import { ResilienceApiClient } from './resilience.api.js';

export class SupportResilienceConsole {
    constructor() {
        this.api = new ResilienceApiClient();
        this.circuits = [];
        this.policies = [];
        this.events = [];
        this.summary = null;
        this.catalog = null;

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

        // New policy modal open
        const btnNewPolicy = document.getElementById('btnNewPolicy');
        if (btnNewPolicy) {
            btnNewPolicy.addEventListener('click', () => this.openModal('modalCreatePolicy'));
        }

        // Close modal buttons
        const closeBtns = document.querySelectorAll('.modal-close, .btn-modal-cancel');
        closeBtns.forEach(btn => {
            btn.addEventListener('click', () => this.closeAllModals());
        });

        // Form submissions
        const formCreatePolicy = document.getElementById('formCreatePolicy');
        if (formCreatePolicy) {
            formCreatePolicy.addEventListener('submit', (e) => this.handleCreatePolicySubmit(e));
        }

        const formSimulate = document.getElementById('formSimulate');
        if (formSimulate) {
            formSimulate.addEventListener('submit', (e) => this.handleSimulateSubmit(e));
        }
    }

    switchTab(tabId) {
        document.querySelectorAll('.tab-link').forEach(l => l.classList.remove('active'));
        document.querySelectorAll('.res-tab-panel').forEach(p => p.classList.remove('active'));

        const targetLink = document.querySelector(`.tab-link[data-tab="${tabId}"]`);
        const targetPanel = document.getElementById(tabId);

        if (targetLink) targetLink.classList.add('active');
        if (targetPanel) targetPanel.classList.add('active');
    }

    async loadAll() {
        try {
            await Promise.all([
                this.loadDashboardSummary(),
                this.loadCircuits(),
                this.loadPolicies(),
                this.loadEvents(),
                this.loadCatalog()
            ]);
        } catch (err) {
            console.error('Failed to load resilience console data:', err);
        }
    }

    async loadDashboardSummary() {
        try {
            this.summary = await this.api.getDashboardSummary();
            this.renderSummaryKPIs(this.summary);
        } catch (e) {
            console.warn('Dashboard summary error:', e);
        }
    }

    renderSummaryKPIs(summary) {
        if (!summary) return;

        const badge = document.getElementById('systemHealthBadge');
        if (badge) {
            badge.textContent = summary.systemHealth || 'HEALTHY';
            badge.className = `status-pill status-${(summary.systemHealth || 'healthy').toLowerCase()}`;
        }

        const kpiDependencies = document.getElementById('kpiDependenciesCount');
        if (kpiDependencies) {
            kpiDependencies.textContent = `${summary.healthyDependencies || 0} / ${summary.totalMonitoredDependencies || 0}`;
        }

        const kpiOpenCircuits = document.getElementById('kpiOpenCircuitsCount');
        if (kpiOpenCircuits) {
            kpiOpenCircuits.textContent = summary.openCircuitsCount || 0;
        }

        const kpiTimeouts = document.getElementById('kpiRecentTimeouts');
        if (kpiTimeouts) {
            kpiTimeouts.textContent = summary.recentTimeoutsCount || 0;
        }

        const kpiRetries = document.getElementById('kpiRecentRetries');
        if (kpiRetries) {
            kpiRetries.textContent = summary.recentRetriesExhaustedCount || 0;
        }
    }

    async loadCircuits() {
        try {
            this.circuits = await this.api.getCircuits();
            this.renderCircuitsTable(this.circuits);
        } catch (e) {
            console.error('Circuits load error:', e);
        }
    }

    renderCircuitsTable(circuits) {
        const tbody = document.getElementById('circuitsTableBody');
        if (!tbody) return;

        if (!circuits || circuits.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No circuit breakers registered.</td></tr>';
            return;
        }

        tbody.innerHTML = circuits.map(c => {
            const isClosed = c.state === 'CLOSED';
            const isOpen = c.state === 'OPEN';
            const stateClass = isClosed ? 'status-closed' : (isOpen ? 'status-open' : 'status-half-open');

            let actionBtn = isClosed
                ? `<button class="btn btn-danger btn-sm" onclick="window.resConsole.openTripModal('${c.dependencyId}')">Trip Open</button>`
                : `<button class="btn btn-success btn-sm" onclick="window.resConsole.openResetModal('${c.dependencyId}')">Reset Closed</button>`;

            return `
                <tr>
                    <td><strong style="font-family: var(--font-mono);">${c.dependencyId}</strong></td>
                    <td><span class="status-pill ${stateClass}">${c.state}</span></td>
                    <td>${c.totalCalls}</td>
                    <td><span style="color: var(--color-success);">${c.successfulCalls}</span> / <span style="color: var(--color-danger);">${c.failedCalls}</span></td>
                    <td><span style="font-weight: 700;">${c.failureRatePct}%</span></td>
                    <td><span style="color: var(--color-danger);">${c.rejectedCalls}</span></td>
                    <td><span style="font-family: var(--font-mono); font-size: 11px;">${c.availableBulkheadPermits} / ${c.maxBulkheadPermits}</span></td>
                    <td>${actionBtn}</td>
                </tr>
            `;
        }).join('');
    }

    async openTripModal(dependencyId) {
        if (!confirm(`Are you sure you want to manually TRIP the circuit breaker for '${dependencyId}' to OPEN?`)) return;
        try {
            await this.api.tripCircuit(dependencyId, 'Manual SRE operator emergency trip');
            await this.loadAll();
        } catch (e) {
            alert(`Failed to trip circuit: ${e.message}`);
        }
    }

    async openResetModal(dependencyId) {
        if (!confirm(`Are you sure you want to manually RESET the circuit breaker for '${dependencyId}' to CLOSED?`)) return;
        try {
            await this.api.resetCircuit(dependencyId, 'Manual SRE operator reset');
            await this.loadAll();
        } catch (e) {
            alert(`Failed to reset circuit: ${e.message}`);
        }
    }

    async loadPolicies() {
        try {
            this.policies = await this.api.getPolicies();
            this.renderPoliciesTable(this.policies);
        } catch (e) {
            console.error('Policies load error:', e);
        }
    }

    renderPoliciesTable(policies) {
        const tbody = document.getElementById('policiesTableBody');
        if (!tbody) return;

        if (!policies || policies.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No policies configured.</td></tr>';
            return;
        }

        tbody.innerHTML = policies.map(p => `
            <tr>
                <td><strong>${p.policyId}</strong><br><small style="color: var(--text-muted);">${p.dependencyId}</small></td>
                <td><span style="font-family: var(--font-mono); font-size: 11px;">${p.operationCategory}</span></td>
                <td>Connect: ${p.connectTimeoutMs}ms<br>Read: ${p.responseTimeoutMs}ms<br>Max: ${p.overallDeadlineMs}ms</td>
                <td>Attempts: ${p.maxAttempts}<br>Backoff: ${p.initialBackoffMs}-${p.maxBackoffMs}ms</td>
                <td>Threshold: ${p.failureRateThreshold}%<br>Wait: ${p.openDurationSeconds}s</td>
                <td><span class="status-pill status-closed">${p.fallbackStrategy}</span></td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.resConsole.openSimulateModal('${p.policyId}')">Simulate</button>
                </td>
            </tr>
        `).join('');
    }

    openSimulateModal(policyId) {
        const inputPolicyId = document.getElementById('simPolicyId');
        if (inputPolicyId) inputPolicyId.value = policyId;
        this.openModal('modalSimulate');
    }

    async handleSimulateSubmit(e) {
        e.preventDefault();
        const policyId = document.getElementById('simPolicyId').value;
        const scenario = document.getElementById('simScenario').value;
        const delay = parseInt(document.getElementById('simDelay').value || '0', 10);
        const isIdempotent = document.getElementById('simIdempotent').checked;
        const allowFallback = document.getElementById('simAllowFallback').checked;

        try {
            const result = await this.api.simulateExecution(policyId, {
                scenario,
                artificialDelayMs: delay,
                isIdempotent,
                allowFallback
            });

            const resDiv = document.getElementById('simResultContainer');
            if (resDiv) {
                resDiv.style.display = 'block';
                resDiv.innerHTML = `
                    <div style="background: var(--bg-surface); padding: 12px; border-radius: 8px; font-size: 13px;">
                        <strong style="color: var(--color-primary);">Scenario:</strong> ${result.scenario} &bull; 
                        <strong>Outcome:</strong> <span style="font-weight: 700; color: ${result.outcome.startsWith('SUCCESS') ? 'var(--color-success)' : 'var(--color-danger)'};">${result.outcome}</span><br>
                        <strong>Duration:</strong> ${result.executionDurationMs}ms &bull; 
                        <strong>Attempts:</strong> ${result.attemptsExecuted} &bull; 
                        <strong>Circuit After:</strong> ${result.circuitStateAfter}<br>
                        <strong>Fallback:</strong> ${result.fallbackApplied} &bull; 
                        <strong>Classification:</strong> ${result.failureClassification || 'NONE'}<br>
                        <p style="margin-top: 6px; color: var(--text-secondary);">${result.message}</p>
                    </div>
                `;
            }
            await this.loadAll();
        } catch (err) {
            alert(`Simulation error: ${err.message}`);
        }
    }

    async loadEvents() {
        try {
            this.events = await this.api.getEvents();
            this.renderEventsTimeline(this.events);
        } catch (e) {
            console.error('Events load error:', e);
        }
    }

    renderEventsTimeline(events) {
        const container = document.getElementById('eventsTimelineContainer');
        if (!container) return;

        if (!events || events.length === 0) {
            container.innerHTML = '<p style="color: var(--text-muted); font-size: 13px;">No resilience events recorded.</p>';
            return;
        }

        container.innerHTML = events.map(ev => `
            <div class="timeline-item">
                <div class="timeline-point"></div>
                <div class="timeline-content">
                    <div class="timeline-title">${ev.eventType} &bull; <span style="font-family: var(--font-mono);">${ev.dependencyId}</span> (Actor: ${ev.actor})</div>
                    <div class="timeline-meta">
                        ${ev.details || 'No details'} &bull; 
                        Correlation: <span style="font-family: var(--font-mono); font-size: 10px;">${ev.correlationId || 'N/A'}</span> &bull; 
                        ${new Date(ev.createdAt).toLocaleString()}
                    </div>
                </div>
            </div>
        `).join('');
    }

    async loadCatalog() {
        try {
            this.catalog = await this.api.getCatalog();
            this.renderCatalog(this.catalog);
        } catch (e) {
            console.error('Catalog load error:', e);
        }
    }

    renderCatalog(catalog) {
        if (!catalog) return;

        const domainsList = document.getElementById('catalogDomainsList');
        if (domainsList && catalog.domains) {
            domainsList.innerHTML = catalog.domains.map(d => `
                <div style="background: var(--bg-surface); padding: 12px 16px; border-radius: 8px; margin-bottom: 8px;">
                    <strong style="color: var(--color-primary);">${d.domainKey}</strong> &bull; ${d.name}
                    <p style="font-size: 12px; color: var(--text-secondary); margin-top: 4px;">${d.description}</p>
                </div>
            `).join('');
        }

        const invariantsList = document.getElementById('catalogInvariantsList');
        if (invariantsList && catalog.invariants) {
            invariantsList.innerHTML = catalog.invariants.map(inv => `
                <div style="background: var(--bg-surface); padding: 12px 16px; border-radius: 8px; margin-bottom: 8px;">
                    <span class="status-pill status-closed" style="margin-right: 8px;">${inv.id}</span>
                    <strong>${inv.name}</strong>
                    <p style="font-size: 12px; color: var(--text-secondary); margin-top: 4px;">${inv.description}</p>
                </div>
            `).join('');
        }
    }

    async handleCreatePolicySubmit(e) {
        e.preventDefault();
        const policyData = {
            policyId: document.getElementById('policyId').value,
            dependencyId: document.getElementById('dependencyId').value,
            operationCategory: document.getElementById('operationCategory').value,
            connectTimeoutMs: parseInt(document.getElementById('connectTimeoutMs').value, 10),
            responseTimeoutMs: parseInt(document.getElementById('responseTimeoutMs').value, 10),
            overallDeadlineMs: parseInt(document.getElementById('overallDeadlineMs').value, 10),
            retryEnabled: document.getElementById('retryEnabled').checked,
            maxAttempts: parseInt(document.getElementById('maxAttempts').value, 10),
            failureRateThreshold: parseFloat(document.getElementById('failureRateThreshold').value),
            openDurationSeconds: parseInt(document.getElementById('openDurationSeconds').value, 10),
            fallbackStrategy: document.getElementById('fallbackStrategy').value,
            enabled: true
        };

        try {
            await this.api.createPolicy(policyData);
            this.closeAllModals();
            await this.loadAll();
        } catch (err) {
            alert(`Failed to create policy: ${err.message}`);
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
    window.resConsole = new SupportResilienceConsole();
});

