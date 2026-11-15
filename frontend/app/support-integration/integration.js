/**
 * HirrApp Module 117: SRE Integration Testing Console Controller
 */

import * as api from './integration.api.js';

let state = {
    catalog: null,
    summary: null,
    boundaries: [],
    suites: [],
    scenarios: [],
    auditEvents: [],
    currentSuiteId: null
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

            if (target === 'scenarios' && state.currentSuiteId) {
                loadScenarios(state.currentSuiteId);
            }
        });
    });
}

function initModals() {
    // Trigger Suite Modal
    const triggerModal = document.getElementById('modal-trigger-suite');
    const openTriggerBtn = document.getElementById('btn-trigger-suite');
    const closeTriggerBtn = document.getElementById('btn-close-trigger-modal');
    const cancelTriggerBtn = document.getElementById('btn-cancel-trigger');
    const submitTriggerBtn = document.getElementById('btn-submit-trigger');

    if (openTriggerBtn) openTriggerBtn.addEventListener('click', () => triggerModal.classList.add('active'));
    if (closeTriggerBtn) closeTriggerBtn.addEventListener('click', () => triggerModal.classList.remove('active'));
    if (cancelTriggerBtn) cancelTriggerBtn.addEventListener('click', () => triggerModal.classList.remove('active'));

    if (submitTriggerBtn) {
        submitTriggerBtn.addEventListener('click', async () => {
            const suiteName = document.getElementById('suite-name').value;
            const targetBoundary = document.getElementById('target-boundary').value;
            const simulateFailure = document.getElementById('simulate-failure').checked;
            const environment = document.getElementById('suite-env').value;

            try {
                submitTriggerBtn.disabled = true;
                submitTriggerBtn.textContent = 'Executing...';
                await api.triggerSuite({ suiteName, targetBoundary, simulateFailure, environment });
                triggerModal.classList.remove('active');
                await loadAllData();
            } catch (err) {
                alert(`Error triggering suite: ${err.message}`);
            } finally {
                submitTriggerBtn.disabled = false;
                submitTriggerBtn.textContent = 'Execute Suite';
            }
        });
    }

    // Boundary Test Modal
    const testModal = document.getElementById('modal-test-boundary');
    const openTestBtn = document.getElementById('btn-test-boundary');
    const closeTestBtn = document.getElementById('btn-close-test-modal');
    const cancelTestBtn = document.getElementById('btn-cancel-test');
    const submitAssertBtn = document.getElementById('btn-submit-assert');

    if (openTestBtn) openTestBtn.addEventListener('click', () => {
        document.getElementById('assertion-result-box').style.display = 'none';
        testModal.classList.add('active');
    });
    if (closeTestBtn) closeTestBtn.addEventListener('click', () => testModal.classList.remove('active'));
    if (cancelTestBtn) cancelTestBtn.addEventListener('click', () => testModal.classList.remove('active'));

    if (submitAssertBtn) {
        submitAssertBtn.addEventListener('click', async () => {
            const boundaryKey = document.getElementById('assertion-boundary').value;
            const simulateFailure = document.getElementById('assertion-simulate-failure').checked;
            const resultBox = document.getElementById('assertion-result-box');

            try {
                submitAssertBtn.disabled = true;
                submitAssertBtn.textContent = 'Asserting...';
                const result = await api.executeBoundaryAssertion(boundaryKey, simulateFailure);
                resultBox.style.display = 'block';
                resultBox.className = result.passed ? 'badge-passed' : 'badge-failed';
                resultBox.innerHTML = `<strong>Result:</strong> ${result.passed ? 'PASSED' : 'FAILED'}<br>
                                       <strong>Latency:</strong> ${result.latencyMs}ms<br>
                                       <strong>Detail:</strong> ${result.message}`;
            } catch (err) {
                resultBox.style.display = 'block';
                resultBox.className = 'badge-failed';
                resultBox.textContent = `Error: ${err.message}`;
            } finally {
                submitAssertBtn.disabled = false;
                submitAssertBtn.textContent = 'Run Assertion';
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
        const [catalog, summary, boundaries, suites, auditEvents] = await Promise.all([
            api.fetchCatalog().catch(() => null),
            api.fetchDashboardSummary().catch(() => null),
            api.fetchBoundaryHealth().catch(() => []),
            api.fetchSuites().catch(() => []),
            api.fetchAuditEvents().catch(() => [])
        ]);

        state.catalog = catalog;
        state.summary = summary;
        state.boundaries = boundaries || [];
        state.suites = suites || [];
        state.auditEvents = auditEvents || [];

        renderKPIs();
        renderBoundaries();
        renderSuites();
        renderAuditEvents();
        renderCatalog();

        if (state.suites.length > 0) {
            state.currentSuiteId = state.suites[0].suiteId;
            loadScenarios(state.currentSuiteId);
        }
    } catch (err) {
        console.error('Failed to load integration data:', err);
    }
}

function renderKPIs() {
    if (!state.summary) return;
    document.getElementById('kpi-total-suites').textContent = state.summary.totalSuites || 0;
    document.getElementById('kpi-passed-suites').textContent = state.summary.passedSuites || 0;
    document.getElementById('kpi-total-scenarios').textContent = state.summary.totalScenariosExecuted || 0;
    document.getElementById('kpi-pass-rate').textContent = `${state.summary.overallPassRate || 100}%`;

    const monolithStatusEl = document.getElementById('kpi-monolith-status');
    const status = state.summary.monolithIntegrityStatus || 'HEALTHY';
    monolithStatusEl.textContent = status;
    monolithStatusEl.className = `kpi-value badge badge-${status.toLowerCase()}`;
}

function renderBoundaries() {
    const tbody = document.getElementById('tbody-boundaries');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.boundaries.forEach(b => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${b.boundaryKey}</span></td>
            <td><strong>${b.boundaryName}</strong></td>
            <td><span class="badge badge-${b.status.toLowerCase()}">${b.status}</span></td>
            <td>${b.scenariosCount}</td>
            <td style="color: var(--success); font-weight: 600;">${b.assertionsPassed}</td>
            <td style="color: var(--danger); font-weight: 600;">${b.assertionsFailed}</td>
            <td>${formatDate(b.lastVerifiedAt)}</td>
            <td>${b.notes || ''}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderSuites() {
    const tbody = document.getElementById('tbody-suites');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.suites.forEach(s => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${s.suiteId}</span></td>
            <td><strong>${s.suiteName}</strong></td>
            <td><span class="code-inline">${s.targetBoundary}</span></td>
            <td><span class="badge badge-${s.status.toLowerCase()}">${s.status}</span></td>
            <td>${s.totalScenarios}</td>
            <td style="color: var(--success); font-weight: 600;">${s.passedScenarios}</td>
            <td style="color: var(--danger); font-weight: 600;">${s.failedScenarios}</td>
            <td>${s.durationMs}ms</td>
            <td>${formatDate(s.startedAt)}</td>
            <td>
                <button class="btn btn-secondary btn-sm" onclick="window.viewSuiteScenarios('${s.suiteId}')">View Scenarios</button>
            </td>
        `;
        tbody.appendChild(tr);
    });
}

window.viewSuiteScenarios = async function (suiteId) {
    state.currentSuiteId = suiteId;
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(b => {
        if (b.getAttribute('data-tab') === 'scenarios') b.click();
    });
    await loadScenarios(suiteId);
};

export async function loadScenarios(suiteId) {
    try {
        const scenarios = await api.fetchSuiteScenarios(suiteId);
        state.scenarios = scenarios || [];
        renderScenarios();
    } catch (err) {
        console.error('Failed to load scenarios:', err);
    }
}

function renderScenarios() {
    const tbody = document.getElementById('tbody-scenarios');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.scenarios.forEach(sc => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${sc.scenarioId}</span></td>
            <td><span class="code-inline">${sc.integrationBoundary}</span></td>
            <td><strong>${sc.scenarioName}</strong></td>
            <td><span class="badge badge-${sc.status.toLowerCase()}">${sc.status}</span></td>
            <td style="color: var(--success); font-weight: 600;">${sc.assertionsPassed}</td>
            <td style="color: var(--danger); font-weight: 600;">${sc.assertionsFailed}</td>
            <td>${sc.durationMs}ms</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${sc.expectedOutcome}</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${sc.actualOutcome}</td>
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
            <td><span class="code-inline">${a.suiteId}</span></td>
            <td><span class="badge badge-running">${a.eventType}</span></td>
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

