/**
 * HirrApp Module 110: Backup, Disaster Recovery & Verification Console Controller
 */

import * as api from './recovery.api.js';

let state = {
    summary: null,
    policies: [],
    executions: [],
    objectives: [],
    plans: [],
    drills: [],
    catalog: null
};

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initActionButtons();
    loadDashboard();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-link');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.recovery-tab-panel').forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const target = document.getElementById(tab.dataset.tab);
            if (target) target.classList.add('active');
        });
    });
}

function initModals() {
    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', () => {
            const modalId = btn.dataset.close;
            const modal = document.getElementById(modalId);
            if (modal) modal.classList.remove('open');
        });
    });

    document.querySelectorAll('.recovery-modal').forEach(modal => {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) modal.classList.remove('open');
        });
    });
}

function initActionButtons() {
    document.getElementById('btnRefresh')?.addEventListener('click', loadDashboard);

    document.getElementById('btnTriggerBackup')?.addEventListener('click', () => {
        populatePolicySelect();
        document.getElementById('modalTriggerBackup')?.classList.add('open');
    });

    document.getElementById('btnExecuteDrill')?.addEventListener('click', () => {
        populateDrillPlanSelect();
        document.getElementById('modalExecuteDrill')?.classList.add('open');
    });

    document.getElementById('btnNewPlan')?.addEventListener('click', () => {
        document.getElementById('modalCreatePlan')?.classList.add('open');
    });

    // Form Submissions
    document.getElementById('formTriggerBackup')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const policyId = document.getElementById('tbPolicySelect').value;
        const backupType = document.getElementById('tbBackupType').value;

        try {
            const result = await api.triggerBackup({ policyId, backupType });
            alert(`Backup Job [${result.jobId}] SUCCEEDED!\nSHA-256: ${result.checksumSha256}\nSize: ${(result.artifactSizeBytes / (1024 * 1024)).toFixed(2)} MB\nVerification: ${result.verificationStatus}`);
            document.getElementById('modalTriggerBackup')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Backup failed: ${err.message}`);
        }
    });

    document.getElementById('formCreatePlan')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const planId = document.getElementById('planIdInput').value;
        const title = document.getElementById('planTitleInput').value;
        const targetEnvironment = document.getElementById('planTargetEnv').value;
        const selectedRecoveryPoint = document.getElementById('planRecoveryPoint').value;

        try {
            const result = await api.createRecoveryPlan({
                planId,
                title,
                targetEnvironment,
                selectedRecoveryPoint
            });
            alert(`Disaster Recovery Plan [${result.planId}] submitted for approval! Status: ${result.status}`);
            document.getElementById('modalCreatePlan')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Failed to create plan: ${err.message}`);
        }
    });

    document.getElementById('approveDecision')?.addEventListener('change', (e) => {
        const rejectGroup = document.getElementById('rejectReasonGroup');
        if (rejectGroup) {
            rejectGroup.style.display = e.target.value === 'REJECT' ? 'block' : 'none';
        }
    });

    document.getElementById('formApprovePlan')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const planId = document.getElementById('approvePlanId').value;
        const decision = document.getElementById('approveDecision').value;
        const approved = decision === 'APPROVE';
        const rejectionReason = document.getElementById('rejectReason').value;

        try {
            const result = await api.approveRecoveryPlan(planId, { approved, rejectionReason });
            alert(`Plan [${planId}] decision recorded: ${result.status}`);
            document.getElementById('modalApprovePlan')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Approval failed: ${err.message}`);
        }
    });

    document.getElementById('formExecuteDrill')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const planId = document.getElementById('drillPlanSelect').value;
        const targetEnvironment = document.getElementById('drillTargetEnv').value;

        try {
            const result = await api.executeRecoveryDrill({
                planId: planId || null,
                targetEnvironment
            });
            alert(`Restoration Drill [${result.drillId}] COMPLETED!\nMeasured Duration: ${result.measuredDurationSeconds}s\nRTO Met: ${result.rtoMet}\nSchema Verified: ${result.schemaVerified}\nDiagnostic: ${result.diagnosticLog}`);
            document.getElementById('modalExecuteDrill')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Recovery drill failed: ${err.message}`);
        }
    });
}

function populatePolicySelect() {
    const sel = document.getElementById('tbPolicySelect');
    if (!sel) return;
    sel.innerHTML = state.policies.map(p =>
        `<option value="${escapeHtml(p.policyId)}">${escapeHtml(p.name)} (${escapeHtml(p.dataCategory)})</option>`
    ).join('');
}

function populateDrillPlanSelect() {
    const sel = document.getElementById('drillPlanSelect');
    if (!sel) return;
    const approvedPlans = state.plans.filter(p => p.status === 'APPROVED');
    sel.innerHTML = '<option value="">-- Standalone Isolated Drill --</option>' +
        approvedPlans.map(p =>
            `<option value="${escapeHtml(p.planId)}">${escapeHtml(p.planId)} - ${escapeHtml(p.title)}</option>`
        ).join('');
}

async function loadDashboard() {
    try {
        const [summary, policies, executions, objectives, plans, drills, catalog] = await Promise.all([
            api.fetchReadinessSummary().catch(() => null),
            api.fetchPolicies().catch(() => []),
            api.fetchExecutions().catch(() => []),
            api.fetchObjectives().catch(() => []),
            api.fetchRecoveryPlans().catch(() => []),
            api.fetchRecoveryDrills().catch(() => []),
            api.fetchCatalog().catch(() => null)
        ]);

        state.summary = summary;
        state.policies = policies;
        state.executions = executions;
        state.objectives = objectives;
        state.plans = plans;
        state.drills = drills;
        state.catalog = catalog;

        renderSummary();
        renderPoliciesTable();
        renderExecutionsTable();
        renderPlansTable();
        renderDrillsTable();
        renderObjectivesAndGaps();
        renderCatalog();
    } catch (e) {
        console.error('Error loading recovery dashboard:', e);
    }
}

function renderSummary() {
    const s = state.summary;
    if (!s) return;

    const badge = document.getElementById('readinessBadge');
    const kpiStatus = document.getElementById('kpiReadinessStatus');
    const gapsFoot = document.getElementById('kpiGapsCount');

    if (badge && kpiStatus) {
        kpiStatus.innerText = s.overallReadiness;
        if (s.overallReadiness === 'READY') {
            badge.className = 'status-pill status-ready';
            badge.innerText = 'READY';
        } else if (s.overallReadiness === 'DEGRADED') {
            badge.className = 'status-pill status-degraded';
            badge.innerText = 'DEGRADED';
        } else {
            badge.className = 'status-pill status-not-ready';
            badge.innerText = 'NOT READY';
        }
    }

    if (gapsFoot) {
        const count = s.activeRecoveryGaps ? s.activeRecoveryGaps.length : 0;
        gapsFoot.innerText = `${count} Critical Gap(s) Detected`;
    }

    const rpoEl = document.getElementById('kpiRpoRate');
    if (rpoEl) rpoEl.innerText = `${s.rpoComplianceRate}%`;

    const rtoEl = document.getElementById('kpiRtoRate');
    if (rtoEl) rtoEl.innerText = `${s.rtoComplianceRate}%`;

    const verifiedEl = document.getElementById('kpiVerifiedCount');
    if (verifiedEl) verifiedEl.innerText = `${s.verifiedRecoveryPointsCount}`;

    const activePolEl = document.getElementById('kpiActivePolicies');
    if (activePolEl) activePolEl.innerText = `${s.activePolicies} / ${s.totalPolicies}`;
}

function renderPoliciesTable() {
    const tbody = document.getElementById('policiesTableBody');
    if (!tbody) return;

    if (!state.policies || state.policies.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No backup policies configured</td></tr>';
        return;
    }

    tbody.innerHTML = state.policies.map(p => `
        <tr>
            <td><strong>${escapeHtml(p.policyId)}</strong></td>
            <td>${escapeHtml(p.name)}</td>
            <td><span class="badge badge-info">${escapeHtml(p.dataCategory)}</span></td>
            <td><code>${escapeHtml(p.strategy)}</code></td>
            <td><code>${escapeHtml(p.cronExpression)}</code></td>
            <td>${p.retentionDays} days</td>
            <td><span class="badge ${p.encryptionRequired ? 'badge-success' : 'badge-warning'}">${p.encryptionRequired ? 'ENCRYPTED' : 'PLAIN'}</span></td>
            <td><span class="badge ${p.enabled ? 'badge-success' : 'badge-danger'}">${p.enabled ? 'ACTIVE' : 'DISABLED'}</span></td>
        </tr>
    `).join('');
}

function renderExecutionsTable() {
    const tbody = document.getElementById('executionsTableBody');
    if (!tbody) return;

    if (!state.executions || state.executions.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" class="text-center">No executions recorded</td></tr>';
        return;
    }

    tbody.innerHTML = state.executions.map(e => `
        <tr>
            <td><code>${escapeHtml(e.jobId)}</code></td>
            <td>${escapeHtml(e.policyId)}</td>
            <td><span class="badge badge-info">${escapeHtml(e.dataCategory)}</span></td>
            <td>${e.artifactSizeBytes ? (e.artifactSizeBytes / (1024 * 1024)).toFixed(2) + ' MB' : '-'}</td>
            <td>${e.durationMs ? (e.durationMs / 1000).toFixed(1) + 's' : '-'}</td>
            <td><code title="${escapeHtml(e.checksumSha256)}">${escapeHtml(truncateHash(e.checksumSha256))}</code></td>
            <td><span class="badge ${e.verificationStatus === 'VERIFIED' ? 'badge-success' : 'badge-danger'}">${escapeHtml(e.verificationStatus)}</span></td>
            <td><span class="badge ${e.status === 'SUCCEEDED' ? 'badge-success' : 'badge-danger'}">${escapeHtml(e.status)}</span></td>
            <td>${formatTime(e.startedAt)}</td>
        </tr>
    `).join('');
}

function renderPlansTable() {
    const tbody = document.getElementById('plansTableBody');
    if (!tbody) return;

    if (!state.plans || state.plans.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No recovery plans drafted</td></tr>';
        return;
    }

    tbody.innerHTML = state.plans.map(p => `
        <tr>
            <td><strong>${escapeHtml(p.planId)}</strong></td>
            <td>${escapeHtml(p.title)}</td>
            <td><code>${escapeHtml(p.targetEnvironment)}</code></td>
            <td><code>${escapeHtml(p.selectedRecoveryPoint || 'LATEST')}</code></td>
            <td>${escapeHtml(p.initiatedBy)}</td>
            <td>${escapeHtml(p.approvedBy || 'Pending')}</td>
            <td>
                <span class="badge ${p.status === 'APPROVED' ? 'badge-success' : (p.status === 'PENDING_APPROVAL' ? 'badge-warning' : 'badge-danger')}">
                    ${escapeHtml(p.status)}
                </span>
            </td>
            <td>
                ${p.status === 'PENDING_APPROVAL' ?
                    `<button class="btn btn-sm btn-primary" onclick="window.openApproveModal('${escapeHtml(p.planId)}', '${escapeHtml(p.initiatedBy)}')">Review</button>` :
                    '<span style="color: var(--recovery-text-muted);">-</span>'
                }
            </td>
        </tr>
    `).join('');
}

window.openApproveModal = function(planId, initiatedBy) {
    document.getElementById('approvePlanId').value = planId;
    document.getElementById('approvePlanPrompt').innerText = `Plan [${planId}] was initiated by [${initiatedBy}]. Under Two-Person Rule (INV-BDR-04), the initiator cannot approve their own recovery plan.`;
    document.getElementById('modalApprovePlan')?.classList.add('open');
};

function renderDrillsTable() {
    const tbody = document.getElementById('drillsTableBody');
    if (!tbody) return;

    if (!state.drills || state.drills.length === 0) {
        tbody.innerHTML = '<tr><td colspan="10" class="text-center">No recovery drills executed</td></tr>';
        return;
    }

    tbody.innerHTML = state.drills.map(d => `
        <tr>
            <td><code>${escapeHtml(d.drillId)}</code></td>
            <td>${escapeHtml(d.planId || 'STANDALONE')}</td>
            <td><span class="badge badge-info">${escapeHtml(d.drillType)}</span></td>
            <td><code>${escapeHtml(d.selectedRecoveryPoint)}</code></td>
            <td><strong>${d.measuredDurationSeconds}s</strong></td>
            <td><span class="badge ${d.rpoMet ? 'badge-success' : 'badge-danger'}">${d.rpoMet ? 'MET' : 'BREACH'}</span></td>
            <td><span class="badge ${d.rtoMet ? 'badge-success' : 'badge-danger'}">${d.rtoMet ? 'MET' : 'BREACH'}</span></td>
            <td><span class="badge ${d.schemaVerified ? 'badge-success' : 'badge-danger'}">VERIFIED</span></td>
            <td>${escapeHtml(d.operator)}</td>
            <td>${formatTime(d.startedAt)}</td>
        </tr>
    `).join('');
}

function renderObjectivesAndGaps() {
    const tbody = document.getElementById('objectivesTableBody');
    if (tbody) {
        if (!state.objectives || state.objectives.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No recovery objectives configured</td></tr>';
        } else {
            tbody.innerHTML = state.objectives.map(o => `
                <tr>
                    <td><strong>${escapeHtml(o.objectiveId)}</strong></td>
                    <td><span class="badge badge-info">${escapeHtml(o.dataCategory)}</span></td>
                    <td>&le; ${o.targetRpoMinutes}m</td>
                    <td>&le; ${o.targetRtoMinutes}m</td>
                    <td>${formatTime(o.lastVerifiedRecoveryPoint)}</td>
                    <td>${o.lastMeasuredRtoSeconds ? o.lastMeasuredRtoSeconds + 's' : '-'}</td>
                    <td><span class="badge ${o.rpoComplianceStatus === 'COMPLIANT' ? 'badge-success' : 'badge-danger'}">${escapeHtml(o.rpoComplianceStatus)}</span></td>
                    <td><span class="badge ${o.rtoComplianceStatus === 'COMPLIANT' ? 'badge-success' : 'badge-danger'}">${escapeHtml(o.rtoComplianceStatus)}</span></td>
                </tr>
            `).join('');
        }
    }

    const gapsContainer = document.getElementById('gapsContainer');
    if (gapsContainer) {
        const gaps = state.summary?.activeRecoveryGaps || [];
        if (gaps.length === 0) {
            gapsContainer.innerHTML = '<div class="gap-card gap-empty">No active recovery gaps detected. All categories are fully compliant.</div>';
        } else {
            gapsContainer.innerHTML = gaps.map(g => `<div class="gap-card">⚠️ ${escapeHtml(g)}</div>`).join('');
        }
    }
}

function renderCatalog() {
    const cat = state.catalog;
    if (!cat) return;

    const domainsContainer = document.getElementById('catalogDomainsContainer');
    if (domainsContainer && cat.domains) {
        domainsContainer.innerHTML = cat.domains.map(d => `
            <div class="catalog-card">
                <h4>${escapeHtml(d.name)}</h4>
                <p>${escapeHtml(d.description)}</p>
            </div>
        `).join('');
    }

    const invariantsContainer = document.getElementById('catalogInvariantsContainer');
    if (invariantsContainer && cat.invariants) {
        invariantsContainer.innerHTML = cat.invariants.map(inv => `
            <div class="invariant-item">
                <span class="invariant-id">${escapeHtml(inv.id)}</span>
                <div class="invariant-content">
                    <strong>${escapeHtml(inv.name)}</strong>
                    <p>${escapeHtml(inv.description)}</p>
                </div>
            </div>
        `).join('');
    }
}

function truncateHash(hash) {
    if (!hash) return '-';
    return hash.length > 16 ? hash.substring(0, 8) + '...' + hash.substring(hash.length - 8) : hash;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function formatTime(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    } catch {
        return isoStr;
    }
}

