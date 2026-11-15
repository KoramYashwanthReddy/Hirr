/**
 * HirrApp Module 118: SRE Acceptance Testing Console Controller
 */

import * as api from './acceptance.api.js';

let state = {
    catalog: null,
    summary: null,
    scorecards: [],
    campaigns: [],
    executions: [],
    defects: [],
    auditEvents: [],
    currentCampaignId: null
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

            if (target === 'executions' && state.currentCampaignId) {
                loadExecutions(state.currentCampaignId);
            }
        });
    });
}

function initModals() {
    // Trigger Campaign Modal
    const triggerModal = document.getElementById('modal-trigger-campaign');
    const openTriggerBtn = document.getElementById('btn-open-trigger');
    const closeTriggerBtn = document.getElementById('btn-close-trigger-modal');
    const cancelTriggerBtn = document.getElementById('btn-cancel-trigger');
    const submitTriggerBtn = document.getElementById('btn-submit-trigger');

    if (openTriggerBtn) openTriggerBtn.addEventListener('click', () => triggerModal.classList.add('active'));
    if (closeTriggerBtn) closeTriggerBtn.addEventListener('click', () => triggerModal.classList.remove('active'));
    if (cancelTriggerBtn) cancelTriggerBtn.addEventListener('click', () => triggerModal.classList.remove('active'));

    if (submitTriggerBtn) {
        submitTriggerBtn.addEventListener('click', async () => {
            const campaignName = document.getElementById('campaign-name').value;
            const targetDimension = document.getElementById('target-dimension').value;
            const simulateDefect = document.getElementById('simulate-defect').checked;
            const environment = document.getElementById('campaign-env').value;

            try {
                submitTriggerBtn.disabled = true;
                submitTriggerBtn.textContent = 'Executing...';
                await api.triggerCampaign({ campaignName, targetDimension, simulateDefect, environment });
                triggerModal.classList.remove('active');
                await loadAllData();
            } catch (err) {
                alert(`Error triggering campaign: ${err.message}`);
            } finally {
                submitTriggerBtn.disabled = false;
                submitTriggerBtn.textContent = 'Execute Campaign';
            }
        });
    }

    // Benchmark Modal
    const benchmarkModal = document.getElementById('modal-benchmark');
    const openBenchmarkBtn = document.getElementById('btn-open-benchmark');
    const closeBenchmarkBtn = document.getElementById('btn-close-benchmark-modal');
    const cancelBenchmarkBtn = document.getElementById('btn-cancel-benchmark');
    const submitBenchmarkBtn = document.getElementById('btn-submit-benchmark');

    if (openBenchmarkBtn) openBenchmarkBtn.addEventListener('click', () => {
        document.getElementById('benchmark-result-box').style.display = 'none';
        benchmarkModal.classList.add('active');
    });
    if (closeBenchmarkBtn) closeBenchmarkBtn.addEventListener('click', () => benchmarkModal.classList.remove('active'));
    if (cancelBenchmarkBtn) cancelBenchmarkBtn.addEventListener('click', () => benchmarkModal.classList.remove('active'));

    if (submitBenchmarkBtn) {
        submitBenchmarkBtn.addEventListener('click', async () => {
            const workflow = document.getElementById('benchmark-workflow').value;
            const concurrency = parseInt(document.getElementById('benchmark-concurrency').value, 10);
            const budgetMs = parseFloat(document.getElementById('benchmark-budget').value);
            const resultBox = document.getElementById('benchmark-result-box');

            try {
                submitBenchmarkBtn.disabled = true;
                submitBenchmarkBtn.textContent = 'Benchmarking...';
                const result = await api.runBenchmark(workflow, concurrency, budgetMs);
                resultBox.style.display = 'block';
                resultBox.className = result.withinBudget ? 'badge-pass' : 'badge-fail';
                resultBox.innerHTML = `<strong>Workflow:</strong> ${result.workflow}<br>
                                       <strong>Latency (p50/p95/p99):</strong> ${result.p50Ms}ms / ${result.p95Ms}ms / ${result.p99Ms}ms<br>
                                       <strong>Budget:</strong> ${result.targetBudgetMs}ms (${result.withinBudget ? 'WITHIN BUDGET' : 'EXCEEDED'})<br>
                                       <strong>Samples:</strong> ${result.sampleCount} (concurrency=${result.concurrencyLevel})`;
            } catch (err) {
                resultBox.style.display = 'block';
                resultBox.className = 'badge-fail';
                resultBox.textContent = `Error: ${err.message}`;
            } finally {
                submitBenchmarkBtn.disabled = false;
                submitBenchmarkBtn.textContent = 'Run Benchmark';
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
        const [catalog, summary, scorecards, campaigns, defects, auditEvents] = await Promise.all([
            api.fetchCatalog().catch(() => null),
            api.fetchDashboardSummary().catch(() => null),
            api.fetchDimensionScorecards().catch(() => []),
            api.fetchCampaigns().catch(() => []),
            api.fetchDefects().catch(() => []),
            api.fetchAuditEvents().catch(() => [])
        ]);

        state.catalog = catalog;
        state.summary = summary;
        state.scorecards = scorecards || [];
        state.campaigns = campaigns || [];
        state.defects = defects || [];
        state.auditEvents = auditEvents || [];

        renderKPIs();
        renderScorecards();
        renderCampaigns();
        renderDefects();
        renderAuditEvents();
        renderCatalog();

        if (state.campaigns.length > 0) {
            state.currentCampaignId = state.campaigns[0].campaignId;
            loadExecutions(state.currentCampaignId);
        }
    } catch (err) {
        console.error('Failed to load acceptance data:', err);
    }
}

function renderKPIs() {
    if (!state.summary) return;
    document.getElementById('kpi-total-campaigns').textContent = state.summary.totalCampaigns || 0;
    document.getElementById('kpi-passed-campaigns').textContent = state.summary.passedCampaigns || 0;
    document.getElementById('kpi-total-executions').textContent = state.summary.totalExecutions || 0;
    document.getElementById('kpi-pass-rate').textContent = `${state.summary.overallPassRate || 100}%`;

    const gateEl = document.getElementById('kpi-acceptance-verdict');
    const verdict = state.summary.productionReadinessVerdict || 'ACCEPTED';
    gateEl.textContent = verdict;
    gateEl.className = `kpi-value badge badge-${verdict.toLowerCase()}`;
}

function renderScorecards() {
    const tbody = document.getElementById('tbody-scorecards');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.scorecards.forEach(sc => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${sc.dimension}</span></td>
            <td><strong>${sc.dimensionName}</strong></td>
            <td><span class="badge badge-${sc.verdict.toLowerCase()}">${sc.verdict}</span></td>
            <td>${sc.totalScenarios}</td>
            <td style="color: var(--success); font-weight: 600;">${sc.passedScenarios}</td>
            <td style="color: var(--danger); font-weight: 600;">${sc.failedScenarios}</td>
            <td><span class="badge badge-${sc.openDefects > 0 ? 'fail' : 'pass'}">${sc.openDefects}</span></td>
            <td style="font-weight: 600;">${sc.complianceRate}%</td>
            <td>${sc.measuredSummary}</td>
        `;
        tbody.appendChild(tr);
    });
}

function renderCampaigns() {
    const tbody = document.getElementById('tbody-campaigns');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.campaigns.forEach(c => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${c.campaignId}</span></td>
            <td><strong>${c.campaignName}</strong></td>
            <td><span class="code-inline">${c.targetDimension}</span></td>
            <td><span class="badge badge-${c.verdict.toLowerCase()}">${c.verdict}</span></td>
            <td>${c.totalTests}</td>
            <td style="color: var(--success); font-weight: 600;">${c.passedTests}</td>
            <td style="color: var(--danger); font-weight: 600;">${c.failedTests}</td>
            <td>${c.durationMs}ms</td>
            <td>${formatDate(c.startedAt)}</td>
            <td>
                <button class="btn btn-secondary btn-sm" onclick="window.viewCampaignExecutions('${c.campaignId}')">View Executions</button>
            </td>
        `;
        tbody.appendChild(tr);
    });
}

window.viewCampaignExecutions = async function(campaignId) {
    state.currentCampaignId = campaignId;
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(b => {
        if (b.getAttribute('data-tab') === 'executions') b.click();
    });
    await loadExecutions(campaignId);
};

export async function loadExecutions(campaignId) {
    try {
        const executions = await api.fetchCampaignExecutions(campaignId);
        state.executions = executions || [];
        renderExecutions();
    } catch (err) {
        console.error('Failed to load executions:', err);
    }
}

function renderExecutions() {
    const tbody = document.getElementById('tbody-executions');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.executions.forEach(ex => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${ex.executionId}</span></td>
            <td><span class="code-inline">${ex.dimension}</span></td>
            <td><strong>${ex.testName}</strong></td>
            <td>${ex.targetComponent}</td>
            <td><span class="badge badge-${ex.verdict.toLowerCase()}">${ex.verdict}</span></td>
            <td><strong>${ex.measuredMetric || 'N/A'}</strong></td>
            <td>${ex.latencyMs}ms</td>
            <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${ex.observedBehavior}</td>
            <td><span class="code-inline">${ex.invariantId || ''}</span></td>
        `;
        tbody.appendChild(tr);
    });
}

function renderDefects() {
    const tbody = document.getElementById('tbody-defects');
    if (!tbody) return;
    tbody.innerHTML = '';

    state.defects.forEach(d => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><span class="code-inline">${d.defectId}</span></td>
            <td><span class="code-inline">${d.campaignId}</span></td>
            <td><strong>${d.title}</strong></td>
            <td><span class="code-inline">${d.dimension}</span></td>
            <td><span class="badge badge-${d.severity.toLowerCase()}">${d.severity}</span></td>
            <td><span class="badge badge-${d.status.toLowerCase()}">${d.status}</span></td>
            <td>${d.rootCause}</td>
            <td>
                <div>${d.remediationNotes}</div>
                <div style="font-size: 11px; color: var(--accent); margin-top: 4px;">${d.regressionTestRef || ''}</div>
            </td>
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
            <td><span class="code-inline">${a.campaignId}</span></td>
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
                <td><span class="badge badge-${inv.severity === 'CRITICAL' ? 'fail' : 'warning'}">${inv.severity}</span></td>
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

