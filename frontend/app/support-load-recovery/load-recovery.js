/**
 * HirrApp Module 119: SRE Enterprise Load, Chaos & Disaster Recovery Console Controller
 */

import * as api from './load-recovery.api.js';

let state = {
    catalog: null,
    summary: null,
    scorecards: [],
    experiments: [],
    chaosInjections: [],
    drDrills: [],
    auditEvents: [],
    currentExperimentId: null
};

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initActions();
    loadAllData();
});

function initTabs() {
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const target = btn.getAttribute('data-tab');
            const targetPane = document.getElementById(`tab-${target}`);
            if (targetPane) targetPane.classList.add('active');
        });
    });
}

function initModals() {
    // Run Experiment Modal
    const expModal = document.getElementById('modal-experiment');
    const openExpBtn = document.getElementById('btn-open-experiment');
    const closeExpBtn = document.getElementById('btn-close-experiment-modal');
    const cancelExpBtn = document.getElementById('btn-cancel-exp');
    const submitExpBtn = document.getElementById('btn-submit-exp');

    if (openExpBtn) openExpBtn.addEventListener('click', () => expModal.classList.add('active'));
    if (closeExpBtn) closeExpBtn.addEventListener('click', () => expModal.classList.remove('active'));
    if (cancelExpBtn) cancelExpBtn.addEventListener('click', () => expModal.classList.remove('active'));

    if (submitExpBtn) {
        submitExpBtn.addEventListener('click', async () => {
            const name = document.getElementById('exp-name').value;
            const workloadProfile = document.getElementById('exp-profile').value;
            const virtualUsers = parseInt(document.getElementById('exp-users').value, 10);
            const durationSeconds = parseInt(document.getElementById('exp-duration').value, 10);
            const simulateChaos = document.getElementById('exp-simulate-chaos').checked;

            try {
                submitExpBtn.disabled = true;
                submitExpBtn.textContent = 'Executing...';
                await api.triggerExperiment({
                    name,
                    workloadProfile,
                    virtualUsers,
                    durationSeconds,
                    simulateChaos,
                    experimentType: workloadProfile.includes('SPIKE') ? 'SPIKE_BURST' : 'LOAD_BASELINE'
                });
                expModal.classList.remove('active');
                await loadAllData();
            } catch (err) {
                alert(`Error executing experiment: ${err.message}`);
            } finally {
                submitExpBtn.disabled = false;
                submitExpBtn.textContent = 'Execute Experiment';
            }
        });
    }

    // Chaos Modal
    const chaosModal = document.getElementById('modal-chaos');
    const openChaosBtn = document.getElementById('btn-open-chaos');
    const closeChaosBtn = document.getElementById('btn-close-chaos-modal');
    const cancelChaosBtn = document.getElementById('btn-cancel-chaos');
    const submitChaosBtn = document.getElementById('btn-submit-chaos');

    if (openChaosBtn) openChaosBtn.addEventListener('click', () => chaosModal.classList.add('active'));
    if (closeChaosBtn) closeChaosBtn.addEventListener('click', () => chaosModal.classList.remove('active'));
    if (cancelChaosBtn) cancelChaosBtn.addEventListener('click', () => chaosModal.classList.remove('active'));

    if (submitChaosBtn) {
        submitChaosBtn.addEventListener('click', async () => {
            const targetComponent = document.getElementById('chaos-target').value;
            const failureType = document.getElementById('chaos-failure-type').value;
            const durationMs = parseInt(document.getElementById('chaos-duration').value, 10);
            const environmentConfirmation = document.getElementById('chaos-confirm').value;

            try {
                submitChaosBtn.disabled = true;
                submitChaosBtn.textContent = 'Injecting...';
                await api.injectChaos({
                    targetComponent,
                    failureType,
                    durationMs,
                    environmentConfirmation
                });
                chaosModal.classList.remove('active');
                await loadAllData();
            } catch (err) {
                alert(`Error injecting chaos: ${err.message}`);
            } finally {
                submitChaosBtn.disabled = false;
                submitChaosBtn.textContent = 'Inject Failure';
            }
        });
    }

    // DR Drill Modal
    const drModal = document.getElementById('modal-dr');
    const openDrBtn = document.getElementById('btn-open-dr');
    const closeDrBtn = document.getElementById('btn-close-dr-modal');
    const cancelDrBtn = document.getElementById('btn-cancel-dr');
    const submitDrBtn = document.getElementById('btn-submit-dr');

    if (openDrBtn) openDrBtn.addEventListener('click', () => drModal.classList.add('active'));
    if (closeDrBtn) closeDrBtn.addEventListener('click', () => drModal.classList.remove('active'));
    if (cancelDrBtn) cancelDrBtn.addEventListener('click', () => drModal.classList.remove('active'));

    if (submitDrBtn) {
        submitDrBtn.addEventListener('click', async () => {
            const drillType = document.getElementById('dr-type').value;
            const isolatedTargetDatabase = document.getElementById('dr-target-db').value;

            try {
                submitDrBtn.disabled = true;
                submitDrBtn.textContent = 'Running Drill...';
                await api.triggerDrill({
                    drillType,
                    isolatedTargetDatabase,
                    environmentConfirmation: 'CONFIRM_SANDBOX'
                });
                drModal.classList.remove('active');
                await loadAllData();
            } catch (err) {
                alert(`Error triggering DR drill: ${err.message}`);
            } finally {
                submitDrBtn.disabled = false;
                submitDrBtn.textContent = 'Start DR Drill';
            }
        });
    }
}

function initActions() {
    const refreshBtn = document.getElementById('btn-refresh');
    if (refreshBtn) refreshBtn.addEventListener('click', () => loadAllData());
}

export async function loadAllData() {
    try {
        const [catalog, summary, scorecards, experiments, chaosInjections, drDrills, auditEvents] = await Promise.all([
            api.fetchCatalog().catch(() => null),
            api.fetchDashboardSummary().catch(() => null),
            api.fetchProfileScorecards().catch(() => []),
            api.fetchExperiments().catch(() => []),
            api.fetchChaosInjections().catch(() => []),
            api.fetchDrills().catch(() => []),
            api.fetchAuditEvents().catch(() => [])
        ]);

        state.catalog = catalog;
        state.summary = summary;
        state.scorecards = scorecards || [];
        state.experiments = experiments || [];
        state.chaosInjections = chaosInjections || [];
        state.drDrills = drDrills || [];
        state.auditEvents = auditEvents || [];

        renderKPIs();
        renderScorecards();
        renderExperiments();
        renderChaos();
        renderDrills();
        renderAuditEvents();
        renderCatalog();

        if (state.experiments.length > 0) {
            state.currentExperimentId = state.experiments[0].experimentId;
        }
    } catch (err) {
        console.error('Failed to load load-recovery data:', err);
    }
}

function renderKPIs() {
    if (!state.summary) return;
    document.getElementById('kpi-total-experiments').textContent = state.summary.totalExperiments || 0;
    document.getElementById('kpi-completed-experiments').textContent = state.summary.completedExperiments || 0;
    document.getElementById('kpi-total-requests').textContent = Number(state.summary.totalRequestsProcessed || 0).toLocaleString();
    document.getElementById('kpi-avg-rps').textContent = `${state.summary.averageThroughputRps || 0} RPS`;
    document.getElementById('kpi-avg-p95').textContent = `${state.summary.averageP95LatencyMs || 0} ms`;
    document.getElementById('kpi-avg-rto').textContent = `${state.summary.averageRtoSeconds || 0} s`;

    const verdictEl = document.getElementById('kpi-resilience-verdict');
    const verdict = state.summary.enterpriseResilienceVerdict || 'RESILIENT';
    verdictEl.textContent = verdict;
    verdictEl.className = `kpi-value badge badge-${verdict.toLowerCase()}`;
}

function renderScorecards() {
    const tbody = document.getElementById('tbody-profiles');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.scorecards.forEach(sc => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${sc.profileCode}</span></td>
            <td><strong>${sc.profileName}</strong></td>
            <td><span class="badge badge-${sc.status.toLowerCase()}">${sc.status}</span></td>
            <td><strong>${sc.maxVirtualUsers} VU</strong></td>
            <td>${sc.measuredRps} RPS</td>
            <td style="color: var(--accent); font-weight: 600;">${sc.p95LatencyMs}ms</td>
            <td>${sc.errorRate}%</td>
            <td>${sc.resourceSaturationNotes}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderExperiments() {
    const tbody = document.getElementById('tbody-experiments');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.experiments.forEach(e => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${e.experimentId}</span></td>
            <td><strong>${e.name}</strong></td>
            <td><span class="code-inline">${e.workloadProfile}</span></td>
            <td><span class="badge badge-${e.status.toLowerCase()}">${e.status}</span></td>
            <td>${e.virtualUsers}</td>
            <td>${e.durationSeconds}s</td>
            <td>${Number(e.totalRequests || 0).toLocaleString()}</td>
            <td>${e.throughputRps} RPS</td>
            <td style="color: var(--accent); font-weight: 600;">${e.p95LatencyMs}ms</td>
            <td>${e.errorRate}%</td>
            <td>${formatDate(e.startedAt)}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderChaos() {
    const tbody = document.getElementById('tbody-chaos');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.chaosInjections.forEach(ci => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${ci.injectionId}</span></td>
            <td><span class="code-inline">${ci.experimentId}</span></td>
            <td><strong>${ci.targetComponent}</strong></td>
            <td><span class="code-inline">${ci.failureType}</span></td>
            <td><span class="badge badge-${ci.status.toLowerCase()}">${ci.status}</span></td>
            <td>${ci.durationMs}ms</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${ci.observedImpact}</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${ci.recoveryBehavior}</td>
            <td><span class="badge badge-${ci.dataIntegrityVerified ? 'passed' : 'failed'}">${ci.dataIntegrityVerified ? 'VERIFIED' : 'FAILED'}</span></td>
        `;
        tbody.appendChild(tr);
    });
}

function renderDrills() {
    const tbody = document.getElementById('tbody-dr');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.drDrills.forEach(dr => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${dr.drillId}</span></td>
            <td><span class="code-inline">${dr.experimentId}</span></td>
            <td><strong>${dr.drillType}</strong></td>
            <td><span class="badge badge-${dr.status.toLowerCase()}">${dr.status}</span></td>
            <td style="color: var(--success); font-weight: 600;">${dr.rtoSeconds}s</td>
            <td style="color: var(--success); font-weight: 600;">${dr.rpoSeconds}s</td>
            <td><strong>${dr.checksumMatchPercentage}%</strong></td>
            <td>${Number(dr.reconciledRecordsCount || 0).toLocaleString()}</td>
            <td>${dr.orphanRecordsDetected}</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${dr.verificationDetails}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderAuditEvents() {
    const tbody = document.getElementById('tbody-audit');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.auditEvents.forEach(a => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${a.auditId}</span></td>
            <td><span class="code-inline">${a.experimentId}</span></td>
            <td><span class="badge badge-info">${a.eventType}</span></td>
            <td><strong>${a.actor}</strong></td>
            <td>${formatDate(a.timestamp)}</td>
            <td>${a.details}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderCatalog() {
    if (!state.catalog) return;

    // Domains
    const tbodyDomains = document.getElementById('tbody-domains');
    if (tbodyDomains && state.catalog.domains) {
        tbodyDomains.innerHTML = '';
        state.catalog.domains.forEach(d => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><span class="code-inline">${d.domainKey}</span></td>
                <td><strong>${d.name}</strong></td>
                <td><span class="code-inline">${d.serviceBoundary}</span></td>
                <td>${(d.components || []).join(', ')}</td>
                <td>${d.description}</td>
            `;
            tbodyDomains.appendChild(tr);
        });
    }

    // Invariants
    const tbodyInvariants = document.getElementById('tbody-invariants');
    if (tbodyInvariants && state.catalog.invariants) {
        tbodyInvariants.innerHTML = '';
        state.catalog.invariants.forEach(inv => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><span class="code-inline">${inv.id}</span></td>
                <td><strong>${inv.name}</strong></td>
                <td><span class="badge badge-${inv.severity === 'CRITICAL' ? 'failed' : 'warning'}">${inv.severity}</span></td>
                <td>${inv.enforcementRule}</td>
                <td>${inv.description}</td>
            `;
            tbodyInvariants.appendChild(tr);
        });
    }
}

function formatDate(dateStr) {
    if (!dateStr) return 'N/A';
    try {
        const d = new Date(dateStr);
        return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    } catch {
        return dateStr;
    }
}

