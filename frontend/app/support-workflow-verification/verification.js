/**
 * HirrApp Module 116: Role-by-Role Support Workflow Verification Operational Console
 */

import * as api from './verification.api.js';

class WorkflowVerificationApp {
    constructor() {
        this.summary = null;
        this.roles = [];
        this.runs = [];
        this.currentRecords = [];
        this.auditEvents = [];
        this.catalog = null;
        this.currentTab = 'roles';
        this.selectedRunId = null;
    }

    async init() {
        this.bindEvents();
        await this.refreshAll();
    }

    bindEvents() {
        // Tab switching
        document.querySelectorAll('.tab-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const tab = e.target.getAttribute('data-tab');
                this.switchTab(tab);
            });
        });

        // Modals
        document.getElementById('btn-trigger-run')?.addEventListener('click', () => this.openModal('modal-trigger-run'));
        document.getElementById('btn-check-permission')?.addEventListener('click', () => this.openModal('modal-role-checker'));
        document.getElementById('btn-test-lifecycle')?.addEventListener('click', () => this.openModal('modal-lifecycle-checker'));

        document.querySelectorAll('.close-modal-btn, .btn-cancel-modal').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const modal = e.target.closest('.modal-overlay');
                if (modal) modal.classList.remove('open');
            });
        });

        // Form submissions
        document.getElementById('form-trigger-run')?.addEventListener('submit', (e) => this.handleTriggerRun(e));
        document.getElementById('form-role-checker')?.addEventListener('submit', (e) => this.handleRoleChecker(e));
        document.getElementById('form-lifecycle-checker')?.addEventListener('submit', (e) => this.handleLifecycleChecker(e));

        // Refresh button
        document.getElementById('btn-refresh')?.addEventListener('click', () => this.refreshAll());
    }

    switchTab(tab) {
        this.currentTab = tab;
        document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

        const activeBtn = document.querySelector(`.tab-btn[data-tab="${tab}"]`);
        const activePane = document.getElementById(`tab-${tab}`);
        if (activeBtn) activeBtn.classList.add('active');
        if (activePane) activePane.classList.add('active');

        if (tab === 'roles') this.loadRoleMatrix();
        if (tab === 'runs') this.loadRuns();
        if (tab === 'records') this.loadLatestRecords();
        if (tab === 'audit') this.loadAuditEvents();
        if (tab === 'architecture') this.loadArchitecture();
    }

    async refreshAll() {
        try {
            await Promise.all([
                this.loadSummary(),
                this.loadRoleMatrix(),
                this.loadRuns()
            ]);
        } catch (err) {
            console.error('Failed to load workflow verification data:', err);
        }
    }

    async loadSummary() {
        try {
            const data = await api.fetchDashboardSummary();
            this.summary = data;
            this.renderKPIs();
        } catch (err) {
            console.error('Error loading summary:', err);
        }
    }

    async loadRoleMatrix() {
        try {
            const data = await api.fetchRoleMatrix();
            this.roles = data || [];
            this.renderRolesTable();
        } catch (err) {
            console.error('Error loading role matrix:', err);
        }
    }

    async loadRuns() {
        try {
            const data = await api.fetchRuns();
            this.runs = data || [];
            this.renderRunsTable();
        } catch (err) {
            console.error('Error loading runs:', err);
        }
    }

    async loadLatestRecords(runId = null) {
        try {
            const targetRun = runId || this.selectedRunId || (this.runs.length > 0 ? this.runs[0].runId : null);
            if (!targetRun) return;
            this.selectedRunId = targetRun;
            const data = await api.fetchRunRecords(targetRun);
            this.currentRecords = data || [];
            this.renderRecordsTable();
        } catch (err) {
            console.error('Error loading records:', err);
        }
    }

    async loadAuditEvents() {
        try {
            const data = await api.fetchAuditEvents();
            this.auditEvents = data || [];
            this.renderAuditTable();
        } catch (err) {
            console.error('Error loading audit events:', err);
        }
    }

    async loadArchitecture() {
        try {
            if (!this.catalog) {
                this.catalog = await api.fetchCatalog();
            }
            this.renderArchitecture();
        } catch (err) {
            console.error('Error loading architecture:', err);
        }
    }

    renderKPIs() {
        if (!this.summary) return;
        document.getElementById('kpi-total-runs').textContent = this.summary.totalRuns ?? 0;
        document.getElementById('kpi-successful-runs').textContent = this.summary.successfulRuns ?? 0;
        document.getElementById('kpi-total-workflows').textContent = this.summary.totalWorkflowsVerified ?? 0;
        document.getElementById('kpi-pass-rate').textContent = (this.summary.passRate ?? 100) + '%';
        document.getElementById('kpi-verified-roles').textContent = this.summary.verifiedRolesCount ?? 8;
    }

    renderRolesTable() {
        const tbody = document.getElementById('roles-tbody');
        if (!tbody) return;

        if (this.roles.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--text-muted);">No roles registered in matrix.</td></tr>';
            return;
        }

        tbody.innerHTML = this.roles.map(r => `
            <tr>
                <td><strong class="code-font">${this.escape(r.roleName)}</strong></td>
                <td><span class="badge badge-info">${this.escape(r.category)}</span></td>
                <td><small>${this.escape(r.description)}</small></td>
                <td>
                    <div style="max-height: 80px; overflow-y: auto;">
                        ${(r.permittedActions || []).map(a => `<span class="badge badge-success" style="margin: 2px;">${this.escape(a)}</span>`).join('')}
                    </div>
                </td>
                <td>
                    <div style="max-height: 80px; overflow-y: auto;">
                        ${(r.restrictedActions || []).map(a => `<span class="badge badge-danger" style="margin: 2px;">${this.escape(a)}</span>`).join('')}
                    </div>
                </td>
                <td><span class="badge badge-muted">${this.escape(r.tenantScope)}</span></td>
            </tr>
        `).join('');
    }

    renderRunsTable() {
        const tbody = document.getElementById('runs-tbody');
        if (!tbody) return;

        if (this.runs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No verification runs recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = this.runs.map(run => `
            <tr>
                <td><strong class="code-font">${this.escape(run.runId)}</strong></td>
                <td><span class="badge ${this.getStatusBadge(run.status)}">${this.escape(run.status)}</span></td>
                <td><span class="badge ${this.getEnvBadge(run.targetEnvironment)}">${this.escape(run.targetEnvironment)}</span></td>
                <td>${run.totalWorkflows}</td>
                <td><span style="color: var(--success); font-weight: 600;">${run.passedWorkflows}</span></td>
                <td><span style="color: ${run.failedWorkflows > 0 ? 'var(--danger)' : 'var(--text-muted)'}; font-weight: 600;">${run.failedWorkflows}</span></td>
                <td>${run.durationMs}ms</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.wfApp.viewRunRecords('${run.runId}')">View Records</button>
                </td>
            </tr>
        `).join('');
    }

    renderRecordsTable() {
        const tbody = document.getElementById('records-tbody');
        const header = document.getElementById('records-run-header');
        if (header) {
            header.textContent = this.selectedRunId ? `Run Records for ${this.selectedRunId}` : 'Latest Verification Records';
        }
        if (!tbody) return;

        if (this.currentRecords.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No execution records for selected run.</td></tr>';
            return;
        }

        tbody.innerHTML = this.currentRecords.map(rec => `
            <tr>
                <td><span class="code-font">${this.escape(rec.executionId)}</span></td>
                <td><strong class="code-font">${this.escape(rec.roleName)}</strong></td>
                <td><small>${this.escape(rec.workflowName)}</small></td>
                <td><span class="badge ${this.getStatusBadge(rec.status)}">${this.escape(rec.status)}</span></td>
                <td><span class="badge badge-info">${this.escape(rec.initialState || 'N/A')}</span> &rarr; <span class="badge badge-success">${this.escape(rec.targetState || 'N/A')}</span></td>
                <td><span style="color: var(--success);">${rec.assertionsPassed} passed</span> / <span style="color: ${rec.assertionsFailed > 0 ? 'var(--danger)' : 'var(--text-muted)'};">${rec.assertionsFailed} failed</span></td>
                <td><small>${this.escape(rec.details)}</small></td>
            </tr>
        `).join('');
    }

    renderAuditTable() {
        const tbody = document.getElementById('audit-tbody');
        if (!tbody) return;

        if (this.auditEvents.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--text-muted);">No audit events recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = this.auditEvents.map(evt => `
            <tr>
                <td><span class="code-font">${this.escape(evt.auditId)}</span></td>
                <td><span class="code-font">${this.escape(evt.runId)}</span></td>
                <td><span class="badge badge-info">${this.escape(evt.eventType)}</span></td>
                <td>${this.escape(evt.actor)}</td>
                <td><small>${this.escape(evt.details)}</small></td>
            </tr>
        `).join('');
    }

    renderArchitecture() {
        if (!this.catalog) return;
        const container = document.getElementById('arch-content');
        if (!container) return;

        const domainsHtml = (this.catalog.domains || []).map(d => `
            <div class="card" style="margin-bottom: 12px;">
                <div class="card-title">
                    <span>${this.escape(d.name)} (${this.escape(d.domainKey)})</span>
                    <span class="badge badge-info">${this.escape(d.serviceBoundary)}</span>
                </div>
                <p style="color: var(--text-secondary); font-size: 13px; margin: 0 0 8px 0;">${this.escape(d.description)}</p>
                <div style="font-size: 11px; color: var(--text-muted);">Components: ${(d.components || []).join(', ')}</div>
            </div>
        `).join('');

        const invariantsHtml = (this.catalog.invariants || []).map(inv => `
            <div style="background-color: var(--bg-primary); border: 1px solid var(--border-color); border-radius: 6px; padding: 12px; margin-bottom: 8px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                    <strong style="color: var(--accent-primary);">${this.escape(inv.id)}: ${this.escape(inv.name)}</strong>
                    <span class="badge ${inv.severity === 'CRITICAL' ? 'badge-danger' : 'badge-warning'}">${this.escape(inv.severity)}</span>
                </div>
                <div style="font-size: 12px; color: var(--text-secondary);">${this.escape(inv.description)}</div>
                <div style="font-size: 11px; color: var(--text-muted); margin-top: 4px;"><em>Enforcement:</em> ${this.escape(inv.enforcementRule)}</div>
            </div>
        `).join('');

        container.innerHTML = `
            <div style="margin-bottom: 24px;">
                <h3 style="font-size: 18px; color: var(--text-primary); margin-bottom: 12px;">Core Support Architecture Domains</h3>
                ${domainsHtml}
            </div>
            <div>
                <h3 style="font-size: 18px; color: var(--text-primary); margin-bottom: 12px;">Role Workflow Invariants (INV-WFV-01 to INV-WFV-08)</h3>
                ${invariantsHtml}
            </div>
        `;
    }

    viewRunRecords(runId) {
        this.selectedRunId = runId;
        this.switchTab('records');
        this.loadLatestRecords(runId);
    }

    openModal(modalId) {
        document.getElementById(modalId)?.classList.add('open');
    }

    closeModal(modalId) {
        document.getElementById(modalId)?.classList.remove('open');
    }

    async handleTriggerRun(e) {
        e.preventDefault();
        const form = e.target;
        const data = {
            targetEnvironment: form.targetEnvironment.value,
            scope: form.scope.value,
            notes: form.notes.value.trim()
        };

        try {
            const run = await api.triggerVerificationRun(data);
            this.closeModal('modal-trigger-run');
            form.reset();
            await this.refreshAll();
            this.viewRunRecords(run.runId);
        } catch (err) {
            alert('Failed to trigger verification run: ' + err.message);
        }
    }

    async handleRoleChecker(e) {
        e.preventDefault();
        const form = e.target;
        const roleName = form.roleName.value;
        const action = form.action.value.trim();

        try {
            const result = await api.verifyRoleAccess(roleName, action);
            const container = document.getElementById('role-check-result');
            if (container) {
                container.innerHTML = `
                    <div style="padding: 12px; border-radius: 6px; margin-top: 12px; background-color: ${result.permitted ? 'rgba(16, 185, 129, 0.1)' : 'rgba(239, 68, 68, 0.1)'}; border: 1px solid ${result.permitted ? 'var(--success)' : 'var(--danger)'};">
                        <strong>Outcome:</strong> <span class="badge ${result.permitted ? 'badge-success' : 'badge-danger'}">${result.permitted ? 'PERMITTED' : 'RESTRICTED / DENIED'}</span>
                        <p style="font-size: 12px; margin: 6px 0 0 0;">${this.escape(result.reason)}</p>
                    </div>
                `;
            }
        } catch (err) {
            alert('Role verification failed: ' + err.message);
        }
    }

    async handleLifecycleChecker(e) {
        e.preventDefault();
        const form = e.target;
        const fromStatus = form.fromStatus.value;
        const toStatus = form.toStatus.value;
        const role = form.role.value;

        try {
            const result = await api.verifyTicketLifecycle(fromStatus, toStatus, role);
            const container = document.getElementById('lifecycle-check-result');
            if (container) {
                container.innerHTML = `
                    <div style="padding: 12px; border-radius: 6px; margin-top: 12px; background-color: ${result.valid ? 'rgba(16, 185, 129, 0.1)' : 'rgba(239, 68, 68, 0.1)'}; border: 1px solid ${result.valid ? 'var(--success)' : 'var(--danger)'};">
                        <strong>Transition Validity:</strong> <span class="badge ${result.valid ? 'badge-success' : 'badge-danger'}">${result.valid ? 'VALID TRANSITION' : 'INVALID TRANSITION'}</span>
                        <p style="font-size: 12px; margin: 6px 0 0 0;">${this.escape(result.message)}</p>
                        ${result.allowedRoles?.length ? `<div style="font-size: 11px; margin-top: 4px; color: var(--text-muted);">Allowed Roles: ${result.allowedRoles.join(', ')}</div>` : ''}
                        ${result.requiresReason ? `<div style="font-size: 11px; color: var(--warning); margin-top: 4px;">Requires mandatory transition reason</div>` : ''}
                    </div>
                `;
            }
        } catch (err) {
            alert('Lifecycle verification failed: ' + err.message);
        }
    }

    getStatusBadge(status) {
        if (!status) return 'badge-muted';
        switch (status.toUpperCase()) {
            case 'PASSED': return 'badge-success';
            case 'RUNNING': return 'badge-warning';
            case 'FAILED': return 'badge-danger';
            default: return 'badge-muted';
        }
    }

    getEnvBadge(env) {
        if (!env) return 'badge-muted';
        switch (env.toUpperCase()) {
            case 'PRODUCTION': return 'badge-danger';
            case 'STAGING': return 'badge-warning';
            case 'DEVELOPMENT': return 'badge-info';
            default: return 'badge-muted';
        }
    }

    escape(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

// Attach to window and bootstrap
window.wfApp = new WorkflowVerificationApp();
document.addEventListener('DOMContentLoaded', () => {
    window.wfApp.init();
});

