/**
 * HirrApp Module 115: SRE Deployment Safety, Rollback Procedures & Release Governance Console
 */

import * as api from './release.api.js';

class ReleaseGovernanceApp {
    constructor() {
        this.summary = null;
        this.releases = [];
        this.deployments = [];
        this.rollbacks = [];
        this.auditEvents = [];
        this.catalog = null;
        this.currentTab = 'releases';
        this.selectedRelease = null;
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
        document.getElementById('btn-new-release')?.addEventListener('click', () => this.openModal('modal-create-release'));
        document.querySelectorAll('.close-modal-btn, .btn-cancel-modal').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const modal = e.target.closest('.modal-overlay');
                if (modal) modal.classList.remove('open');
            });
        });

        // Form submissions
        document.getElementById('form-create-release')?.addEventListener('submit', (e) => this.handleCreateRelease(e));
        document.getElementById('form-approve-release')?.addEventListener('submit', (e) => this.handleApproveRelease(e));
        document.getElementById('form-deploy-release')?.addEventListener('submit', (e) => this.handleDeployRelease(e));
        document.getElementById('form-rollback-release')?.addEventListener('submit', (e) => this.handleRollbackRelease(e));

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

        if (tab === 'deployments') this.loadDeployments();
        if (tab === 'rollbacks') this.loadRollbacks();
        if (tab === 'audit') this.loadAuditEvents();
        if (tab === 'architecture') this.loadArchitecture();
    }

    async refreshAll() {
        try {
            await Promise.all([
                this.loadSummary(),
                this.loadReleases()
            ]);
        } catch (err) {
            console.error('Failed to load release data:', err);
        }
    }

    async loadSummary() {
        try {
            const data = await api.fetchDashboardSummary();
            this.summary = data;
            this.renderKPIs();
        } catch (err) {
            console.error('Error loading dashboard summary:', err);
        }
    }

    async loadReleases() {
        try {
            const data = await api.fetchReleases();
            this.releases = data || [];
            this.renderReleasesTable();
        } catch (err) {
            console.error('Error loading releases:', err);
        }
    }

    async loadDeployments() {
        try {
            const data = await api.fetchDeployments('ALL');
            this.deployments = data || [];
            this.renderDeploymentsTable();
        } catch (err) {
            console.error('Error loading deployments:', err);
        }
    }

    async loadRollbacks() {
        try {
            const data = await api.fetchRollbacks('ALL');
            this.rollbacks = data || [];
            this.renderRollbacksTable();
        } catch (err) {
            console.error('Error loading rollbacks:', err);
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
            console.error('Error loading catalog architecture:', err);
        }
    }

    renderKPIs() {
        if (!this.summary) return;
        document.getElementById('kpi-total-releases').textContent = this.summary.totalReleases ?? 0;
        document.getElementById('kpi-prod-releases').textContent = this.summary.productionReleases ?? 0;
        document.getElementById('kpi-verified-deployments').textContent = this.summary.verifiedDeploymentsCount ?? 0;
        document.getElementById('kpi-rollbacks-executed').textContent = this.summary.rollbacksExecutedCount ?? 0;
        document.getElementById('kpi-latest-prod').textContent = this.summary.latestProductionReleaseVersion || 'None';
    }

    renderReleasesTable() {
        const tbody = document.getElementById('releases-tbody');
        if (!tbody) return;

        if (this.releases.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center" style="text-align: center; color: var(--text-muted);">No releases registered.</td></tr>';
            return;
        }

        tbody.innerHTML = this.releases.map(rel => `
            <tr>
                <td><strong class="code-font">${this.escape(rel.releaseId)}</strong></td>
                <td><span class="badge badge-info">${this.escape(rel.version)}</span></td>
                <td><span class="code-font" title="${this.escape(rel.commitSha)}">${this.escape(rel.commitSha?.substring(0, 7) || 'N/A')}</span></td>
                <td><span class="code-font" title="${this.escape(rel.buildArtifactDigest)}">${this.escape(rel.buildArtifactDigest?.substring(0, 18) || 'N/A')}...</span></td>
                <td><span class="badge ${this.getEnvBadge(rel.targetEnvironment)}">${this.escape(rel.targetEnvironment)}</span></td>
                <td><span class="badge ${this.getStatusBadge(rel.status)}">${this.escape(rel.status)}</span></td>
                <td><span class="badge ${this.getHealthBadge(rel.healthStatus)}">${this.escape(rel.healthStatus)}</span></td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.releaseApp.openReadinessModal('${rel.releaseId}')">Readiness</button>
                    ${rel.status === 'CREATED' || rel.status === 'READY_FOR_APPROVAL' ? `
                        <button class="btn btn-primary btn-sm" onclick="window.releaseApp.openApproveModal('${rel.releaseId}')">Approve</button>
                    ` : ''}
                    ${rel.status === 'APPROVED' ? `
                        <button class="btn btn-primary btn-sm" onclick="window.releaseApp.openDeployModal('${rel.releaseId}')">Deploy</button>
                    ` : ''}
                    ${rel.status === 'VERIFIED_HEALTHY' || rel.status === 'DEPLOYED' ? `
                        <button class="btn btn-danger btn-sm" onclick="window.releaseApp.openRollbackModal('${rel.releaseId}')">Rollback</button>
                    ` : ''}
                </td>
            </tr>
        `).join('');
    }

    renderDeploymentsTable() {
        const tbody = document.getElementById('deployments-tbody');
        if (!tbody) return;

        if (this.deployments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No deployment records found.</td></tr>';
            return;
        }

        tbody.innerHTML = this.deployments.map(dep => `
            <tr>
                <td><span class="code-font">${this.escape(dep.deploymentId)}</span></td>
                <td><span class="code-font">${this.escape(dep.releaseId)}</span></td>
                <td><span class="badge ${this.getEnvBadge(dep.targetEnvironment)}">${this.escape(dep.targetEnvironment)}</span></td>
                <td><span class="badge badge-info">${this.escape(dep.strategy)}</span></td>
                <td><span class="badge ${this.getStatusBadge(dep.status)}">${this.escape(dep.status)}</span></td>
                <td><span class="badge ${this.getHealthBadge(dep.healthCheckStatus)}">${this.escape(dep.healthCheckStatus)}</span></td>
                <td>${dep.durationMs}ms</td>
            </tr>
        `).join('');
    }

    renderRollbacksTable() {
        const tbody = document.getElementById('rollbacks-tbody');
        if (!tbody) return;

        if (this.rollbacks.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No rollback events recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = this.rollbacks.map(rol => `
            <tr>
                <td><span class="code-font">${this.escape(rol.rollbackId)}</span></td>
                <td><span class="code-font">${this.escape(rol.sourceReleaseId)}</span></td>
                <td><span class="code-font">${this.escape(rol.targetReleaseId)}</span></td>
                <td><span class="badge ${this.getEnvBadge(rol.targetEnvironment)}">${this.escape(rol.targetEnvironment)}</span></td>
                <td><span class="badge ${this.getStatusBadge(rol.executionStatus)}">${this.escape(rol.executionStatus)}</span></td>
                <td>${this.escape(rol.authorizedBy)} ${rol.twoPersonAuthorizer ? `+ ${this.escape(rol.twoPersonAuthorizer)}` : ''}</td>
                <td><small>${this.escape(rol.rollbackReason)}</small></td>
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
                <td><span class="code-font">${this.escape(evt.releaseId)}</span></td>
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
                    <span>${this.escape(d.domainName)} (${this.escape(d.domainKey)})</span>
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
                <div style="font-size: 11px; color: var(--text-muted); margin-top: 4px;"><em>Rule:</em> ${this.escape(inv.enforcementRule)}</div>
            </div>
        `).join('');

        container.innerHTML = `
            <div style="margin-bottom: 24px;">
                <h3 style="font-size: 18px; color: var(--text-primary); margin-bottom: 12px;">Core Architecture Domains</h3>
                ${domainsHtml}
            </div>
            <div>
                <h3 style="font-size: 18px; color: var(--text-primary); margin-bottom: 12px;">Release Safety Invariants (INV-REL-01 to INV-REL-08)</h3>
                ${invariantsHtml}
            </div>
        `;
    }

    openModal(modalId) {
        document.getElementById(modalId)?.classList.add('open');
    }

    closeModal(modalId) {
        document.getElementById(modalId)?.classList.remove('open');
    }

    async openReadinessModal(releaseId) {
        try {
            const data = await api.evaluateReadiness(releaseId);
            const container = document.getElementById('readiness-details');
            if (container) {
                container.innerHTML = `
                    <div style="margin-bottom: 16px;">
                        <h4>Readiness for ${this.escape(data.releaseId)} (${this.escape(data.version)})</h4>
                        <p>Target Environment: <span class="badge ${this.getEnvBadge(data.targetEnvironment)}">${this.escape(data.targetEnvironment)}</span></p>
                        <p>Overall Readiness: <span class="badge ${data.overallReady ? 'badge-success' : 'badge-danger'}">${data.overallReady ? 'READY FOR DEPLOY' : 'BLOCKED'}</span></p>
                    </div>
                    <div class="table-responsive">
                        <table>
                            <thead>
                                <tr>
                                    <th>Gate / Check</th>
                                    <th>Status</th>
                                    <th>Details</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${(data.checks || []).map(c => `
                                    <tr>
                                        <td>${this.escape(c.checkName)}</td>
                                        <td><span class="badge ${c.passed ? 'badge-success' : 'badge-danger'}">${c.passed ? 'PASSED' : 'FAILED'}</span></td>
                                        <td><small>${this.escape(c.details)}</small></td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    </div>
                    ${(data.blockingReasons || []).length > 0 ? `
                        <div style="margin-top: 16px; padding: 12px; background-color: rgba(239, 68, 68, 0.1); border: 1px solid var(--danger); border-radius: 6px;">
                            <strong style="color: var(--danger);">Blocking Reasons:</strong>
                            <ul style="margin: 6px 0 0 16px; font-size: 12px; color: var(--text-secondary);">
                                ${(data.blockingReasons || []).map(r => `<li>${this.escape(r)}</li>`).join('')}
                            </ul>
                        </div>
                    ` : ''}
                `;
            }
            this.openModal('modal-readiness');
        } catch (err) {
            alert('Failed to evaluate readiness: ' + err.message);
        }
    }

    openApproveModal(releaseId) {
        const rel = this.releases.find(r => r.releaseId === releaseId);
        if (!rel) return;
        this.selectedRelease = rel;
        document.getElementById('approve-release-id').value = releaseId;
        const twoPersonContainer = document.getElementById('two-person-approval-container');
        if (rel.targetEnvironment === 'PRODUCTION') {
            if (twoPersonContainer) twoPersonContainer.style.display = 'block';
        } else {
            if (twoPersonContainer) twoPersonContainer.style.display = 'none';
        }
        this.openModal('modal-approve-release');
    }

    openDeployModal(releaseId) {
        const rel = this.releases.find(r => r.releaseId === releaseId);
        if (!rel) return;
        this.selectedRelease = rel;
        document.getElementById('deploy-release-id').value = releaseId;
        this.openModal('modal-deploy-release');
    }

    async openRollbackModal(releaseId) {
        const rel = this.releases.find(r => r.releaseId === releaseId);
        if (!rel) return;
        this.selectedRelease = rel;

        try {
            const eligibility = await api.assessRollbackEligibility(releaseId);
            const infoContainer = document.getElementById('rollback-eligibility-info');
            if (infoContainer) {
                infoContainer.innerHTML = `
                    <div style="padding: 10px; border-radius: 6px; margin-bottom: 12px; background-color: ${eligibility.eligible ? 'rgba(16, 185, 129, 0.1)' : 'rgba(239, 68, 68, 0.1)'}; border: 1px solid ${eligibility.eligible ? 'var(--success)' : 'var(--danger)'};">
                        <strong>Rollback Eligibility:</strong> <span class="badge ${eligibility.eligible ? 'badge-success' : 'badge-danger'}">${eligibility.status}</span>
                        <p style="font-size: 12px; margin: 4px 0 0 0;">${this.escape(eligibility.message)}</p>
                    </div>
                `;
            }
        } catch (err) {
            console.error('Failed to assess rollback eligibility:', err);
        }

        document.getElementById('rollback-source-id').value = releaseId;
        document.getElementById('rollback-target-id').value = rel.previousReleaseId || '';
        const twoPersonContainer = document.getElementById('two-person-rollback-container');
        if (rel.targetEnvironment === 'PRODUCTION') {
            if (twoPersonContainer) twoPersonContainer.style.display = 'block';
        } else {
            if (twoPersonContainer) twoPersonContainer.style.display = 'none';
        }
        this.openModal('modal-rollback-release');
    }

    async handleCreateRelease(e) {
        e.preventDefault();
        const form = e.target;
        const data = {
            version: form.version.value.trim(),
            commitSha: form.commitSha.value.trim(),
            buildArtifactDigest: form.buildArtifactDigest.value.trim(),
            targetEnvironment: form.targetEnvironment.value,
            deploymentStrategy: form.deploymentStrategy.value,
            changeSummary: form.changeSummary.value.trim(),
            previousReleaseId: form.previousReleaseId.value.trim() || null,
            automatedTestsPassed: form.automatedTestsPassed.checked,
            contractCompatible: form.contractCompatible.checked,
            dbMigrationCompatible: form.dbMigrationCompatible.checked
        };

        try {
            await api.createRelease(data);
            this.closeModal('modal-create-release');
            form.reset();
            await this.refreshAll();
        } catch (err) {
            alert('Failed to create release: ' + err.message);
        }
    }

    async handleApproveRelease(e) {
        e.preventDefault();
        const form = e.target;
        const releaseId = form.releaseId.value;
        const data = {
            approver: form.approver.value.trim(),
            twoPersonApprover: form.twoPersonApprover?.value?.trim() || null,
            notes: form.notes.value.trim()
        };

        try {
            await api.approveRelease(releaseId, data);
            this.closeModal('modal-approve-release');
            form.reset();
            await this.refreshAll();
        } catch (err) {
            alert('Approval failed: ' + err.message);
        }
    }

    async handleDeployRelease(e) {
        e.preventDefault();
        const form = e.target;
        const releaseId = form.releaseId.value;
        const data = {
            strategy: form.strategy.value,
            forceDeploy: form.forceDeploy.checked,
            skipSmokeTests: form.skipSmokeTests.checked,
            notes: form.notes.value.trim()
        };

        try {
            await api.executeDeployment(releaseId, data);
            this.closeModal('modal-deploy-release');
            form.reset();
            await this.refreshAll();
            this.switchTab('deployments');
        } catch (err) {
            alert('Deployment failed: ' + err.message);
        }
    }

    async handleRollbackRelease(e) {
        e.preventDefault();
        const form = e.target;
        const releaseId = form.sourceReleaseId.value;
        const data = {
            targetReleaseId: form.targetReleaseId.value.trim() || null,
            rollbackReason: form.rollbackReason.value.trim(),
            authorizer: form.authorizer.value.trim(),
            twoPersonAuthorizer: form.twoPersonAuthorizer?.value?.trim() || null,
            forceRollback: form.forceRollback?.checked || false,
            notes: form.notes?.value?.trim() || ''
        };

        try {
            await api.executeRollback(releaseId, data);
            this.closeModal('modal-rollback-release');
            form.reset();
            await this.refreshAll();
            this.switchTab('rollbacks');
        } catch (err) {
            alert('Rollback failed: ' + err.message);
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

    getStatusBadge(status) {
        if (!status) return 'badge-muted';
        switch (status.toUpperCase()) {
            case 'VERIFIED_HEALTHY':
            case 'SUCCEEDED':
            case 'APPROVED':
            case 'COMPLETED':
                return 'badge-success';
            case 'DEPLOYING':
            case 'READY_FOR_APPROVAL':
            case 'CREATED':
                return 'badge-warning';
            case 'FAILED':
            case 'ROLLED_BACK':
            case 'BLOCKED_DB_INCOMPATIBLE':
                return 'badge-danger';
            default:
                return 'badge-muted';
        }
    }

    getHealthBadge(health) {
        if (!health) return 'badge-muted';
        switch (health.toUpperCase()) {
            case 'HEALTHY': return 'badge-success';
            case 'DEGRADED': return 'badge-warning';
            case 'FAILED':
            case 'DECOMMISSIONED': return 'badge-danger';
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
window.releaseApp = new ReleaseGovernanceApp();
document.addEventListener('DOMContentLoaded', () => {
    window.releaseApp.init();
});

