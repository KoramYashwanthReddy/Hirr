/**
 * HirrApp Module 135: Production Operations Governance, Incident Runbooks & Operational Readiness
 * Interactive Console Controller
 */

import OperationsApi from './operations.api.js';

export class OperationsConsole {
    constructor() {
        this.api = OperationsApi;
        this.state = {
            currentTab: 'readiness',
            summary: null,
            assessments: [],
            activeAssessment: null,
            checklistItems: [],
            runbooks: [],
            drills: [],
            exceptions: [],
            risks: [],
            userRole: 'ROLE_SRE',
            isAuditor: false,
            loading: false
        };

        this.init();
    }

    async init() {
        this.detectUserRole();
        this.bindEvents();
        await this.loadAll();
    }

    detectUserRole() {
        const storedRole = localStorage.getItem('hyrr_user_role') || 'ROLE_SRE';
        this.state.userRole = storedRole;
        this.state.isAuditor = storedRole.includes('AUDITOR');
        this.updateAuditorGuardUi();
    }

    updateAuditorGuardUi() {
        const guardNotice = document.getElementById('auditorGuardNotice');
        if (guardNotice) {
            guardNotice.style.display = this.state.isAuditor ? 'block' : 'none';
        }
        // Disable mutation buttons if auditor
        const mutativeButtons = document.querySelectorAll('[data-mutation="true"]');
        mutativeButtons.forEach(btn => {
            if (this.state.isAuditor) {
                btn.disabled = true;
                btn.title = 'Auditor Zero-Mutation Guard (INV-OPS-04): Auditors have strictly read-only access.';
            } else {
                btn.disabled = false;
                btn.removeAttribute('title');
            }
        });
    }

    bindEvents() {
        // Tab switching
        const tabs = document.querySelectorAll('[role="tab"]');
        tabs.forEach(tab => {
            tab.addEventListener('click', (e) => {
                this.switchTab(e.currentTarget.getAttribute('data-tab'));
            });
            tab.addEventListener('keydown', (e) => this.handleTabKeydown(e));
        });

        // Role toggle simulation (for testing & auditor verification)
        const roleSelector = document.getElementById('roleSimulatorSelect');
        if (roleSelector) {
            roleSelector.value = this.state.userRole;
            roleSelector.addEventListener('change', (e) => {
                this.state.userRole = e.target.value;
                localStorage.setItem('hyrr_user_role', e.target.value);
                this.state.isAuditor = e.target.value.includes('AUDITOR');
                this.updateAuditorGuardUi();
                this.announce(`Switched active role to: ${e.target.value}`);
            });
        }

        // Modal triggers
        this.bindModalTrigger('btnOpenCreateAssessment', 'modalCreateAssessment');
        this.bindModalTrigger('btnOpenCreateRunbook', 'modalCreateRunbook');
        this.bindModalTrigger('btnOpenExecuteDrill', 'modalExecuteDrill');
        this.bindModalTrigger('btnOpenCreateException', 'modalCreateException');
        this.bindModalTrigger('btnOpenCreateRisk', 'modalCreateRisk');

        // Modal close buttons
        document.querySelectorAll('[data-modal-close]').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const modalId = e.currentTarget.getAttribute('data-modal-close');
                this.closeModal(modalId);
            });
        });

        // Form Submissions
        this.bindForm('formCreateAssessment', (data) => this.handleCreateAssessment(data));
        this.bindForm('formCreateRunbook', (data) => this.handleCreateRunbook(data));
        this.bindForm('formExecuteDrill', (data) => this.handleExecuteDrill(data));
        this.bindForm('formCreateException', (data) => this.handleCreateException(data));
        this.bindForm('formCreateRisk', (data) => this.handleCreateRisk(data));
    }

    bindModalTrigger(btnId, modalId) {
        const btn = document.getElementById(btnId);
        if (btn) {
            btn.addEventListener('click', () => this.openModal(modalId));
        }
    }

    bindForm(formId, submitHandler) {
        const form = document.getElementById(formId);
        if (form) {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (this.state.isAuditor) {
                    alert('Auditor Zero-Mutation Guard: Mutation prohibited.');
                    return;
                }
                const formData = new FormData(form);
                const obj = {};
                formData.forEach((val, key) => {
                    obj[key] = val;
                });
                await submitHandler(obj);
            });
        }
    }

    handleTabKeydown(e) {
        const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
        const index = tabs.indexOf(e.currentTarget);
        if (e.key === 'ArrowRight') {
            const nextTab = tabs[(index + 1) % tabs.length];
            nextTab.focus();
            nextTab.click();
        } else if (e.key === 'ArrowLeft') {
            const prevTab = tabs[(index - 1 + tabs.length) % tabs.length];
            prevTab.focus();
            prevTab.click();
        }
    }

    switchTab(tabName) {
        this.state.currentTab = tabName;
        document.querySelectorAll('[role="tab"]').forEach(tab => {
            const isMatch = tab.getAttribute('data-tab') === tabName;
            tab.setAttribute('aria-selected', isMatch ? 'true' : 'false');
        });
        document.querySelectorAll('[role="tabpanel"]').forEach(panel => {
            const isMatch = panel.getAttribute('data-tab-content') === tabName;
            panel.hidden = !isMatch;
        });
    }

    openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) {
            modal.style.display = 'flex';
            const firstInput = modal.querySelector('input, select, textarea, button');
            if (firstInput) firstInput.focus();
        }
    }

    closeModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) {
            modal.style.display = 'none';
        }
    }

    announce(message) {
        const liveRegion = document.getElementById('opsAriaLive');
        if (liveRegion) {
            liveRegion.textContent = message;
        }
    }

    async loadAll() {
        try {
            this.state.loading = true;
            await Promise.all([
                this.loadSummary(),
                this.loadAssessments(),
                this.loadChecklist(),
                this.loadRunbooks(),
                this.loadDrills(),
                this.loadExceptions(),
                this.loadRisks()
            ]);
            this.updateAuditorGuardUi();
        } catch (err) {
            console.error('Failed to load operational data', err);
        } finally {
            this.state.loading = false;
        }
    }

    async loadSummary() {
        const res = await this.api.getSummary();
        if (res && res.data) {
            this.state.summary = res.data;
            this.renderSummary(res.data);
        }
    }

    renderSummary(s) {
        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '0';
        };

        setVal('metricReadinessScore', `${s.averageReadinessScore || 0}%`);
        setVal('metricAssessmentsTotal', s.totalAssessments || 0);
        setVal('metricAssessmentsBlocked', s.blockedAssessments || 0);
        setVal('metricRunbooksActive', s.activeRunbooks || 0);
        setVal('metricDrillsSuccess', s.drillsSuccessful || 0);
        setVal('metricActiveExceptions', s.activeExceptions || 0);
        setVal('metricOpenRisks', s.openRisks || 0);

        // Blocker Gate notification banner
        const blockerAlert = document.getElementById('blockerGateAlert');
        if (blockerAlert) {
            if (s.blockedAssessments > 0) {
                blockerAlert.style.display = 'flex';
                document.getElementById('blockerCountText').textContent =
                    `${s.blockedAssessments} readiness assessment(s) are strictly BLOCKED by failing prerequisite items.`;
            } else {
                blockerAlert.style.display = 'none';
            }
        }
    }

    async loadAssessments() {
        const res = await this.api.listAssessments();
        if (res && res.data) {
            this.state.assessments = res.data;
            this.renderAssessments(res.data);
        }
    }

    renderAssessments(list) {
        const tbody = document.getElementById('tbodyAssessments');
        if (!tbody) return;
        tbody.innerHTML = '';

        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center">No assessments found.</td></tr>';
            return;
        }

        list.forEach(a => {
            const tr = document.createElement('tr');
            const statusClass = a.lifecycleStatus === 'APPROVED' ? 'badge-approved' :
                a.lifecycleStatus === 'BLOCKED' ? 'badge-blocked' : 'badge-in-progress';

            tr.innerHTML = `
                <td><strong>${a.assessmentCode || a.id}</strong></td>
                <td>${a.assessmentName}</td>
                <td><span class="badge ${statusClass}">${a.lifecycleStatus}</span></td>
                <td>${a.readinessScore}%</td>
                <td>
                    ${a.blockingFailures > 0 ?
                        `<span class="badge badge-blocked">${a.blockingFailures} Blocker(s)</span>` :
                        `<span class="badge badge-approved">0 Blockers</span>`}
                </td>
                <td>${a.targetRelease || '-'}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" data-action="view-assessment" data-id="${a.id}">View</button>
                    ${a.lifecycleStatus !== 'APPROVED' ? `
                        <button class="btn btn-primary btn-sm" data-action="evaluate-assessment" data-id="${a.id}" data-mutation="true">Evaluate</button>
                        <button class="btn btn-success btn-sm" data-action="approve-assessment" data-id="${a.id}" data-mutation="true">Approve</button>
                    ` : ''}
                </td>
            `;

            tr.querySelector('[data-action="view-assessment"]').addEventListener('click', () => this.viewAssessmentDetails(a.id));
            const evalBtn = tr.querySelector('[data-action="evaluate-assessment"]');
            if (evalBtn) evalBtn.addEventListener('click', () => this.evaluateAssessment(a.id));
            const appBtn = tr.querySelector('[data-action="approve-assessment"]');
            if (appBtn) appBtn.addEventListener('click', () => this.approveAssessment(a.id));

            tbody.appendChild(tr);
        });
    }

    async viewAssessmentDetails(id) {
        const res = await this.api.getAssessment(id);
        const itemsRes = await this.api.getAssessmentItems(id);
        if (res && res.data) {
            this.state.activeAssessment = res.data;
            this.renderAssessmentModal(res.data, itemsRes.data || []);
            this.openModal('modalAssessmentDetails');
        }
    }

    renderAssessmentModal(a, items) {
        document.getElementById('modalAssessmentCode').textContent = a.assessmentCode;
        document.getElementById('modalAssessmentName').textContent = a.assessmentName;
        document.getElementById('modalAssessmentStatus').textContent = a.lifecycleStatus;
        document.getElementById('modalAssessmentScore').textContent = `${a.readinessScore}%`;
        document.getElementById('modalAssessmentBlockers').textContent = a.blockingFailures;

        const tbody = document.getElementById('tbodyAssessmentItems');
        if (!tbody) return;
        tbody.innerHTML = '';

        items.forEach(it => {
            const tr = document.createElement('tr');
            const stBadge = it.evaluationStatus === 'PASSED' ? 'badge-passed' :
                it.evaluationStatus === 'FAILED' ? 'badge-failed' : 'badge-neutral';

            tr.innerHTML = `
                <td><code>${it.itemCode || it.checklistItemId}</code></td>
                <td>${it.itemTitle || '-'}</td>
                <td>${it.dimension || '-'}</td>
                <td>${it.isBlocking ? '<span class="badge badge-blocked">BLOCKING</span>' : '<span class="badge badge-neutral">Standard</span>'}</td>
                <td><span class="badge ${stBadge}">${it.evaluationStatus}</span></td>
                <td><code>${it.evidenceArtifactHash ? it.evidenceArtifactHash.substring(0, 10) + '...' : '-'}</code></td>
                <td>
                    ${a.lifecycleStatus !== 'APPROVED' ? `
                        <button class="btn btn-secondary btn-sm" data-action="edit-item" data-id="${it.checklistItemId}" data-mutation="true">Update</button>
                    ` : '-'}
                </td>
            `;

            const editBtn = tr.querySelector('[data-action="edit-item"]');
            if (editBtn) {
                editBtn.addEventListener('click', () => this.promptUpdateItemResult(a.id, it.checklistItemId));
            }
            tbody.appendChild(tr);
        });
    }

    async promptUpdateItemResult(assessmentId, itemId) {
        if (this.state.isAuditor) {
            alert('Auditor Zero-Mutation Guard: Modification prohibited.');
            return;
        }
        const status = prompt('Enter evaluation status (PASSED, FAILED, WARNING):', 'PASSED');
        if (!status) return;
        const details = prompt('Enter evidence details:', 'Automated test suite verification satisfied');
        if (!details) return;

        try {
            await this.api.submitItemResult(assessmentId, itemId, {
                evaluationStatus: status.toUpperCase(),
                evidenceDetails: details,
                evaluator: this.state.userRole
            });
            this.announce(`Item result updated to ${status}`);
            await this.loadAssessments();
            await this.loadSummary();
            await this.viewAssessmentDetails(assessmentId);
        } catch (e) {
            alert(e.message);
        }
    }

    async evaluateAssessment(id) {
        if (this.state.isAuditor) {
            alert('Auditor Zero-Mutation Guard: Prohibited.');
            return;
        }
        try {
            const res = await this.api.evaluateAssessment(id);
            this.announce(`Assessment evaluated: Score ${res.data.readinessScore}%, Status: ${res.data.lifecycleStatus}`);
            await this.loadAssessments();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async approveAssessment(id) {
        if (this.state.isAuditor) {
            alert('Auditor Zero-Mutation Guard: Prohibited.');
            return;
        }
        const notes = prompt('Enter reviewer approval notes:', 'Production readiness criteria verified');
        if (notes === null) return;
        try {
            await this.api.approveAssessment(id, {
                decision: 'APPROVED',
                reviewerNotes: notes
            });
            this.announce('Assessment successfully approved for production release.');
            await this.loadAssessments();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async loadChecklist() {
        const res = await this.api.getChecklist();
        if (res && res.data) {
            this.state.checklistItems = res.data;
            this.renderChecklist(res.data);
        }
    }

    renderChecklist(list) {
        const tbody = document.getElementById('tbodyChecklist');
        if (!tbody) return;
        tbody.innerHTML = '';

        list.forEach(item => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><code>${item.itemCode}</code></td>
                <td><span class="badge badge-neutral">${item.dimension}</span></td>
                <td><strong>${item.title}</strong><br><small class="text-muted">${item.description}</small></td>
                <td>${item.verificationMethod}</td>
                <td>${item.isMandatory ? '<span class="badge badge-warning">Required</span>' : 'Optional'}</td>
                <td>${item.isBlocking ? '<span class="badge badge-blocked">BLOCKING</span>' : '<span class="badge badge-neutral">Standard</span>'}</td>
                <td>${item.targetSloP99Ms ? item.targetSloP99Ms + 'ms' : '-'}</td>
            `;
            tbody.appendChild(tr);
        });
    }

    async loadRunbooks() {
        const res = await this.api.listRunbooks();
        if (res && res.data) {
            this.state.runbooks = res.data;
            this.renderRunbooks(res.data);
        }
    }

    renderRunbooks(list) {
        const tbody = document.getElementById('tbodyRunbooks');
        if (!tbody) return;
        tbody.innerHTML = '';

        list.forEach(rb => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><code>${rb.runbookCode}</code></td>
                <td><strong>${rb.title}</strong></td>
                <td><span class="badge badge-neutral">${rb.category || '-'}</span></td>
                <td><span class="badge badge-warning">${rb.severity || '-'}</span></td>
                <td>v${rb.currentVersion}</td>
                <td><span class="badge badge-active">${rb.lifecycleStatus}</span></td>
                <td>${rb.estimatedRecoveryMinutes} min</td>
                <td><code>${rb.contentSha256 ? rb.contentSha256.substring(0, 8) + '...' : '-'}</code></td>
                <td>
                    <button class="btn btn-secondary btn-sm" data-action="view-runbook" data-id="${rb.id}">View</button>
                    <button class="btn btn-primary btn-sm" data-action="drill-runbook" data-id="${rb.id}" data-mutation="true">Simulate Drill</button>
                </td>
            `;

            tr.querySelector('[data-action="view-runbook"]').addEventListener('click', () => this.viewRunbookDetails(rb));
            const drillBtn = tr.querySelector('[data-action="drill-runbook"]');
            if (drillBtn) {
                drillBtn.addEventListener('click', () => {
                    document.getElementById('drillRunbookId').value = rb.id;
                    document.getElementById('drillName').value = `Drill for ${rb.title}`;
                    this.openModal('modalExecuteDrill');
                });
            }

            tbody.appendChild(tr);
        });
    }

    viewRunbookDetails(rb) {
        document.getElementById('modalRbCode').textContent = rb.runbookCode;
        document.getElementById('modalRbTitle').textContent = rb.title;
        document.getElementById('modalRbVersion').textContent = `v${rb.currentVersion}`;
        document.getElementById('modalRbHash').textContent = rb.contentSha256 || '-';

        const renderList = (id, items) => {
            const el = document.getElementById(id);
            if (el) {
                el.innerHTML = '';
                (items || []).forEach(it => {
                    const li = document.createElement('li');
                    li.textContent = it;
                    el.appendChild(li);
                });
            }
        };

        renderList('modalRbSymptoms', rb.symptoms);
        renderList('modalRbDiagnostics', rb.diagnosticSteps);
        renderList('modalRbRemediation', rb.remediationSteps);
        renderList('modalRbRollback', rb.rollbackSteps);
        renderList('modalRbVerification', rb.verificationSteps);

        this.openModal('modalRunbookDetails');
    }

    async loadDrills() {
        const res = await this.api.listDrills();
        if (res && res.data) {
            this.state.drills = res.data;
            this.renderDrills(res.data);
        }
    }

    renderDrills(list) {
        const tbody = document.getElementById('tbodyDrills');
        if (!tbody) return;
        tbody.innerHTML = '';

        list.forEach(d => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><code>${d.drillCode}</code></td>
                <td><code>${d.runbookCode || d.runbookId}</code></td>
                <td><strong>${d.drillName}</strong></td>
                <td><span class="badge badge-neutral">${d.drillType}</span></td>
                <td><span class="badge badge-success">${d.executionOutcome}</span></td>
                <td>${d.actualDurationMinutes} min</td>
                <td><code>${d.evidenceHash ? d.evidenceHash.substring(0, 10) + '...' : '-'}</code></td>
            `;
            tbody.appendChild(tr);
        });
    }

    async loadExceptions() {
        const res = await this.api.listExceptions();
        if (res && res.data) {
            this.state.exceptions = res.data;
            this.renderExceptions(res.data);
        }
    }

    renderExceptions(list) {
        const tbody = document.getElementById('tbodyExceptions');
        if (!tbody) return;
        tbody.innerHTML = '';

        list.forEach(e => {
            const tr = document.createElement('tr');
            const stBadge = e.status === 'ACTIVE' ? 'badge-active' :
                e.status === 'EXPIRED' ? 'badge-warning' : 'badge-neutral';

            tr.innerHTML = `
                <td><code>${e.exceptionCode}</code></td>
                <td>${e.itemCode || (e.checklistItemId ? '#' + e.checklistItemId : 'Global')}</td>
                <td>${e.exceptionReason}</td>
                <td><span class="badge ${stBadge}">${e.status}</span></td>
                <td>${e.riskAcceptedBy || '-'}</td>
                <td>${e.expiresAt ? new Date(e.expiresAt).toLocaleDateString() : '-'}</td>
                <td>
                    ${e.status === 'ACTIVE' ? `
                        <button class="btn btn-danger btn-sm" data-action="revoke-exc" data-id="${e.id}" data-mutation="true">Revoke</button>
                    ` : '-'}
                </td>
            `;

            const revBtn = tr.querySelector('[data-action="revoke-exc"]');
            if (revBtn) {
                revBtn.addEventListener('click', () => this.revokeException(e.id));
            }
            tbody.appendChild(tr);
        });
    }

    async revokeException(id) {
        if (this.state.isAuditor) {
            alert('Auditor Zero-Mutation Guard: Prohibited.');
            return;
        }
        if (!confirm('Revoke this operational exception? If tied to a blocking prerequisite, the assessment will revert to BLOCKED.')) {
            return;
        }
        try {
            await this.api.revokeException(id);
            this.announce('Operational exception revoked.');
            await this.loadExceptions();
            await this.loadAssessments();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async loadRisks() {
        const res = await this.api.listRisks();
        if (res && res.data) {
            this.state.risks = res.data;
            this.renderRisks(res.data);
        }
    }

    renderRisks(list) {
        const tbody = document.getElementById('tbodyRisks');
        if (!tbody) return;
        tbody.innerHTML = '';

        list.forEach(r => {
            const tr = document.createElement('tr');
            const sevBadge = r.severity === 'CRITICAL' ? 'badge-blocked' :
                r.severity === 'HIGH' ? 'badge-warning' : 'badge-neutral';

            tr.innerHTML = `
                <td><code>${r.riskCode}</code></td>
                <td><strong>${r.riskTitle}</strong></td>
                <td><span class="badge badge-neutral">${r.dimension}</span></td>
                <td><span class="badge ${sevBadge}">${r.severity}</span></td>
                <td><span class="badge badge-active">${r.status}</span></td>
                <td>${r.riskOwner || '-'}</td>
                <td>
                    ${r.status !== 'RESOLVED' ? `
                        <button class="btn btn-success btn-sm" data-action="resolve-risk" data-id="${r.id}" data-mutation="true">Resolve</button>
                    ` : '<span class="badge badge-success">Resolved</span>'}
                </td>
            `;

            const resBtn = tr.querySelector('[data-action="resolve-risk"]');
            if (resBtn) {
                resBtn.addEventListener('click', () => this.resolveRisk(r.id));
            }
            tbody.appendChild(tr);
        });
    }

    async resolveRisk(id) {
        if (this.state.isAuditor) {
            alert('Auditor Zero-Mutation Guard: Prohibited.');
            return;
        }
        try {
            await this.api.updateRiskStatus(id, 'RESOLVED');
            this.announce('Operational risk marked resolved.');
            await this.loadRisks();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async handleCreateAssessment(data) {
        try {
            await this.api.createAssessment({
                assessmentName: data.assessmentName,
                targetRelease: data.targetRelease,
                scopeDescription: data.scopeDescription
            });
            this.closeModal('modalCreateAssessment');
            this.announce('Assessment created.');
            await this.loadAssessments();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async handleCreateRunbook(data) {
        try {
            const splitLines = (str) => (str || '').split('\n').map(s => s.trim()).filter(Boolean);
            await this.api.createRunbook({
                runbookCode: data.runbookCode,
                title: data.title,
                category: data.category,
                severity: data.severity,
                targetSystem: data.targetSystem,
                estimatedRecoveryMinutes: parseInt(data.estimatedRecoveryMinutes || '15', 10),
                symptoms: splitLines(data.symptoms),
                diagnosticSteps: splitLines(data.diagnosticSteps),
                remediationSteps: splitLines(data.remediationSteps),
                rollbackSteps: splitLines(data.rollbackSteps),
                verificationSteps: splitLines(data.verificationSteps)
            });
            this.closeModal('modalCreateRunbook');
            this.announce('Runbook created.');
            await this.loadRunbooks();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async handleExecuteDrill(data) {
        try {
            await this.api.executeDrill({
                runbookId: parseInt(data.runbookId, 10),
                drillName: data.drillName,
                drillType: data.drillType,
                plannedScenario: data.plannedScenario,
                plannedDurationMinutes: parseInt(data.plannedDurationMinutes || '20', 10)
            });
            this.closeModal('modalExecuteDrill');
            this.announce('Drill executed.');
            await this.loadDrills();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async handleCreateException(data) {
        try {
            const splitLines = (str) => (str || '').split('\n').map(s => s.trim()).filter(Boolean);
            await this.api.createException({
                assessmentId: data.assessmentId ? parseInt(data.assessmentId, 10) : null,
                checklistItemId: data.checklistItemId ? parseInt(data.checklistItemId, 10) : null,
                exceptionReason: data.exceptionReason,
                justification: data.justification,
                expiresAt: new Date(data.expiresAt).toISOString(),
                mitigatingControls: splitLines(data.mitigatingControls)
            });
            this.closeModal('modalCreateException');
            this.announce('Operational exception created.');
            await this.loadExceptions();
            await this.loadAssessments();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }

    async handleCreateRisk(data) {
        try {
            await this.api.createRisk({
                riskTitle: data.riskTitle,
                dimension: data.dimension,
                severity: data.severity,
                impactAnalysis: data.impactAnalysis,
                mitigationPlan: data.mitigationPlan
            });
            this.closeModal('modalCreateRisk');
            this.announce('Operational risk registered.');
            await this.loadRisks();
            await this.loadSummary();
        } catch (e) {
            alert(e.message);
        }
    }
}

// Auto-initialize when DOM is ready
document.addEventListener('DOMContentLoaded', () => {
    window.opsConsole = new OperationsConsole();
});

export default OperationsConsole;

