/**
 * HirrApp Module 109: Performance & Scalability Console Controller
 */

import * as api from './performance.api.js';

let state = {
    summary: null,
    slos: [],
    benchmarks: [],
    locks: [],
    catalog: null,
    activeProfileFilter: 'ALL'
};

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initFilterButtons();
    initActionButtons();
    loadDashboard();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-link');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.perf-tab-panel').forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const targetPanel = document.getElementById(tab.dataset.tab);
            if (targetPanel) targetPanel.classList.add('active');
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

    document.querySelectorAll('.perf-modal').forEach(modal => {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) modal.classList.remove('open');
        });
    });
}

function initFilterButtons() {
    document.querySelectorAll('.filter-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.filter-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            state.activeProfileFilter = btn.dataset.filter;
            renderBenchmarksTable();
        });
    });
}

function initActionButtons() {
    document.getElementById('btnRefresh')?.addEventListener('click', loadDashboard);

    document.getElementById('btnRunBenchmark')?.addEventListener('click', () => {
        document.getElementById('modalRunBenchmark')?.classList.add('open');
    });

    document.getElementById('btnSimulateConcurrency')?.addEventListener('click', () => {
        document.getElementById('modalSimulateConcurrency')?.classList.add('open');
    });

    document.getElementById('btnNewSlo')?.addEventListener('click', () => {
        document.getElementById('sloEditMode').value = 'create';
        document.getElementById('modalSloTitle').innerText = 'Create Service Level Objective (SLO)';
        document.getElementById('sloIdInput').value = '';
        document.getElementById('sloIdInput').disabled = false;
        document.getElementById('modalSlo')?.classList.add('open');
    });

    // Form Submissions
    document.getElementById('formRunBenchmark')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const profile = document.getElementById('bmWorkloadProfile').value;
        const targetEndpoint = document.getElementById('bmTargetEndpoint').value;
        const concurrencyLevel = parseInt(document.getElementById('bmConcurrency').value, 10);
        const totalRequests = parseInt(document.getElementById('bmTotalRequests').value, 10);

        try {
            const result = await api.runBenchmark({
                workloadProfile: profile,
                targetEndpoint,
                concurrencyLevel,
                totalRequests
            });
            alert(`Benchmark [${result.benchmarkId}] completed!\nP50: ${result.latencyMedianMs}ms, P95: ${result.latencyP95Ms}ms, P99: ${result.latencyP99Ms}ms\nThroughput: ${result.throughputRps} RPS | SLO Met: ${result.sloMet}`);
            document.getElementById('modalRunBenchmark')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Benchmark failed: ${err.message}`);
        }
    });

    document.getElementById('formSimulateConcurrency')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const resourceId = document.getElementById('simResourceId').value;
        const quotaToConsume = parseInt(document.getElementById('simQuotaToConsume').value, 10);
        const idempotencyKey = document.getElementById('simIdempotencyKey').value || `IDEM-${Date.now()}`;
        const rawVersion = document.getElementById('simExpectedVersion').value;
        const expectedVersion = rawVersion !== '' ? parseInt(rawVersion, 10) : null;

        try {
            const result = await api.simulateConcurrency({
                resourceId,
                quotaToConsume,
                idempotencyKey,
                expectedVersion
            });
            alert(`Concurrency Simulation Result:\nSuccess: ${result.success}\nIdempotent Replay: ${result.idempotentReplay}\nVersion: ${result.versionNumber}\nAvailable Quota: ${result.availableQuota}\nMessage: ${result.message}`);
            document.getElementById('modalSimulateConcurrency')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Concurrency conflict or failure: ${err.message}`);
        }
    });

    document.getElementById('formSlo')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const mode = document.getElementById('sloEditMode').value;
        const sloId = document.getElementById('sloIdInput').value;
        const endpointPattern = document.getElementById('sloEndpointInput').value;
        const operationCategory = document.getElementById('sloCategoryInput').value;
        const targetMedianMs = parseInt(document.getElementById('sloMedianInput').value, 10);
        const targetP95Ms = parseInt(document.getElementById('sloP95Input').value, 10);
        const targetP99Ms = parseInt(document.getElementById('sloP99Input').value, 10);
        const description = document.getElementById('sloDescInput').value;

        try {
            if (mode === 'create') {
                await api.createSlo({
                    sloId,
                    endpointPattern,
                    operationCategory,
                    targetMedianMs,
                    targetP95Ms,
                    targetP99Ms,
                    description
                });
                alert(`SLO [${sloId}] created successfully`);
            } else {
                await api.updateSlo(sloId, {
                    endpointPattern,
                    operationCategory,
                    targetMedianMs,
                    targetP95Ms,
                    targetP99Ms,
                    description
                });
                alert(`SLO [${sloId}] updated successfully`);
            }
            document.getElementById('modalSlo')?.classList.remove('open');
            loadDashboard();
        } catch (err) {
            alert(`Failed to save SLO: ${err.message}`);
        }
    });
}

async function loadDashboard() {
    try {
        const [summary, slos, benchmarks, locks, catalog] = await Promise.all([
            api.fetchDashboardSummary().catch(() => null),
            api.fetchSlos().catch(() => []),
            api.fetchBenchmarks().catch(() => []),
            api.fetchConcurrencyLocks().catch(() => []),
            api.fetchCatalog().catch(() => null)
        ]);

        state.summary = summary;
        state.slos = slos;
        state.benchmarks = benchmarks;
        state.locks = locks;
        state.catalog = catalog;

        renderSummary();
        renderSlosTable();
        renderBenchmarksTable();
        renderLocksTable();
        renderCatalog();
    } catch (e) {
        console.error('Error loading dashboard:', e);
    }
}

function renderSummary() {
    const s = state.summary;
    if (!s) return;

    const complianceEl = document.getElementById('kpiSloCompliance');
    if (complianceEl) complianceEl.innerText = `${s.sloComplianceRate}%`;

    const medianEl = document.getElementById('kpiMedianLatency');
    if (medianEl) medianEl.innerText = `${s.averageLatencyMedianMs} ms`;

    const p95El = document.getElementById('kpiP95Latency');
    if (p95El) p95El.innerText = `${s.averageLatencyP95Ms} / ${s.averageLatencyP99Ms} ms`;

    const poolEl = document.getElementById('kpiHikariPool');
    if (poolEl) poolEl.innerText = `${s.hikariPoolActiveConnections} / ${s.hikariPoolTotalConnections}`;

    const cacheEl = document.getElementById('kpiCacheHitRatio');
    if (cacheEl) cacheEl.innerText = `${s.cacheHitRatioPercent}%`;

    const badge = document.getElementById('sloComplianceBadge');
    if (badge) {
        if (s.sloComplianceRate >= 95.0) {
            badge.className = 'status-pill status-compliant';
            badge.innerText = 'SLO COMPLIANT';
        } else {
            badge.className = 'status-pill status-breached';
            badge.innerText = 'SLO AT RISK';
        }
    }
}

function renderSlosTable() {
    const tbody = document.getElementById('slosTableBody');
    if (!tbody) return;

    if (!state.slos || state.slos.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" class="text-center">No SLOs defined</td></tr>';
        return;
    }

    tbody.innerHTML = state.slos.map(slo => `
        <tr>
            <td><strong>${escapeHtml(slo.sloId)}</strong></td>
            <td><code>${escapeHtml(slo.endpointPattern)}</code></td>
            <td><span class="badge badge-info">${escapeHtml(slo.operationCategory)}</span></td>
            <td>${slo.targetMedianMs} ms</td>
            <td><strong>${slo.targetP95Ms} ms</strong></td>
            <td><strong>${slo.targetP99Ms} ms</strong></td>
            <td>${slo.maxErrorRatePercent}%</td>
            <td>
                <span class="badge ${slo.enabled ? 'badge-success' : 'badge-danger'}">
                    ${slo.enabled ? 'ACTIVE' : 'DISABLED'}
                </span>
            </td>
            <td>
                <button class="btn btn-sm btn-secondary" onclick="window.editSlo('${escapeHtml(slo.sloId)}')">Edit</button>
            </td>
        </tr>
    `).join('');
}

window.editSlo = function(sloId) {
    const slo = state.slos.find(s => s.sloId === sloId);
    if (!slo) return;

    document.getElementById('sloEditMode').value = 'update';
    document.getElementById('modalSloTitle').innerText = `Edit SLO: ${slo.sloId}`;
    document.getElementById('sloIdInput').value = slo.sloId;
    document.getElementById('sloIdInput').disabled = true;
    document.getElementById('sloEndpointInput').value = slo.endpointPattern;
    document.getElementById('sloCategoryInput').value = slo.operationCategory;
    document.getElementById('sloMedianInput').value = slo.targetMedianMs;
    document.getElementById('sloP95Input').value = slo.targetP95Ms;
    document.getElementById('sloP99Input').value = slo.targetP99Ms;
    document.getElementById('sloDescInput').value = slo.description || '';
    document.getElementById('modalSlo')?.classList.add('open');
};

function renderBenchmarksTable() {
    const tbody = document.getElementById('benchmarksTableBody');
    if (!tbody) return;

    let filtered = state.benchmarks || [];
    if (state.activeProfileFilter !== 'ALL') {
        filtered = filtered.filter(b => b.workloadProfile === state.activeProfileFilter);
    }

    if (filtered.length === 0) {
        tbody.innerHTML = '<tr><td colspan="10" class="text-center">No benchmarks matching filter</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(bm => `
        <tr>
            <td><code>${escapeHtml(bm.benchmarkId)}</code></td>
            <td><span class="badge badge-info">${escapeHtml(bm.workloadProfile)}</span></td>
            <td><code>${escapeHtml(bm.targetEndpoint)}</code></td>
            <td>${bm.concurrencyLevel}</td>
            <td>${bm.successfulRequests} / ${bm.totalRequests}</td>
            <td>${bm.latencyMedianMs} / <strong>${bm.latencyP95Ms}</strong> / ${bm.latencyP99Ms} ms</td>
            <td>${bm.throughputRps} RPS</td>
            <td>CPU: ${bm.cpuUtilizationPercent}% | Mem: ${bm.memoryUtilizationPercent}%</td>
            <td>
                <span class="badge ${bm.sloMet ? 'badge-success' : 'badge-danger'}">
                    ${bm.sloMet ? 'MET' : 'BREACH'}
                </span>
            </td>
            <td>${formatTime(bm.createdAt)}</td>
        </tr>
    `).join('');
}

function renderLocksTable() {
    const tbody = document.getElementById('locksTableBody');
    if (!tbody) return;

    if (!state.locks || state.locks.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No active concurrency locks recorded</td></tr>';
        return;
    }

    tbody.innerHTML = state.locks.map(l => `
        <tr>
            <td><strong>${escapeHtml(l.resourceId)}</strong></td>
            <td><span class="badge badge-info">${escapeHtml(l.resourceType)}</span></td>
            <td><code>v${l.versionNumber}</code></td>
            <td><strong style="color: var(--perf-success);">${l.availableQuota}</strong></td>
            <td>${l.consumedQuota}</td>
            <td><code>${escapeHtml(l.lastIdempotencyKey || 'none')}</code></td>
            <td>${escapeHtml(l.lastLockedBy || 'system')}</td>
            <td>${formatTime(l.updatedAt)}</td>
        </tr>
    `).join('');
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

