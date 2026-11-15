import { PerformanceAnalyticsApi } from './support-performance-analytics.api.js';

// State
const state = {
    activeTab: 'overview',
    filters: {
        preset: 'LAST_30_DAYS',
        companyId: '',
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
    },
    agents: [],
    teams: [],
    queues: [],
    departments: [],
    comparison: null,
    definitions: []
};

// DOM Elements
const el = {
    filterPreset: document.getElementById('filterPreset'),
    filterCompany: document.getElementById('filterCompany'),
    btnApply: document.getElementById('btnApply'),
    btnReset: document.getElementById('btnReset'),
    btnMetricsModal: document.getElementById('btnMetricsModal'),
    modalOverlay: document.getElementById('modalOverlay'),
    modalClose: document.getElementById('modalClose'),
    definitionsContainer: document.getElementById('definitionsContainer'),

    // Tabs
    tabButtons: document.querySelectorAll('.tab-btn'),
    tabContents: document.querySelectorAll('.tab-content'),

    // Overview KPIs
    ovTotalWorkload: document.getElementById('ovTotalWorkload'),
    ovTotalResolutions: document.getElementById('ovTotalResolutions'),
    ovActiveAgents: document.getElementById('ovActiveAgents'),
    ovActiveTeams: document.getElementById('ovActiveTeams'),

    // Tables
    agentSearch: document.getElementById('agentSearch'),
    agentTableBody: document.getElementById('agentTableBody'),
    teamTableBody: document.getElementById('teamTableBody'),
    queueTableBody: document.getElementById('queueTableBody'),
    deptTableBody: document.getElementById('deptTableBody'),

    // Comparison
    compTypeSelect: document.getElementById('compTypeSelect'),
    btnRunComparison: document.getElementById('btnRunComparison'),
    compTableBody: document.getElementById('compTableBody'),

    // Metadata
    metaTimezone: document.getElementById('metaTimezone'),
    metaScope: document.getElementById('metaScope'),
    metaFreshness: document.getElementById('metaFreshness')
};

document.addEventListener('DOMContentLoaded', async () => {
    initEvents();
    await loadAllData();
    loadDefinitions();
});

function initEvents() {
    el.tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tab = btn.dataset.tab;
            switchTab(tab);
        });
    });

    el.btnApply.addEventListener('click', () => {
        state.filters.preset = el.filterPreset.value;
        state.filters.companyId = el.filterCompany.value.trim();
        loadAllData();
    });

    el.btnReset.addEventListener('click', () => {
        el.filterPreset.value = 'LAST_30_DAYS';
        el.filterCompany.value = '';
        state.filters.preset = 'LAST_30_DAYS';
        state.filters.companyId = '';
        loadAllData();
    });

    if (el.agentSearch) {
        el.agentSearch.addEventListener('input', () => {
            renderAgentsTable(el.agentSearch.value.trim());
        });
    }

    el.btnMetricsModal.addEventListener('click', () => {
        el.modalOverlay.classList.add('active');
    });

    el.modalClose.addEventListener('click', () => {
        el.modalOverlay.classList.remove('active');
    });

    el.modalOverlay.addEventListener('click', (e) => {
        if (e.target === el.modalOverlay) {
            el.modalOverlay.classList.remove('active');
        }
    });

    el.btnRunComparison.addEventListener('click', () => {
        loadComparison();
    });
}

function switchTab(tabId) {
    state.activeTab = tabId;
    el.tabButtons.forEach(b => b.classList.toggle('active', b.dataset.tab === tabId));
    el.tabContents.forEach(c => c.classList.toggle('active', c.id === `tab-${tabId}`));
}

async function loadAllData() {
    try {
        await Promise.all([
            loadAgents(),
            loadTeams(),
            loadQueues(),
            loadDepartments()
        ]);
        updateOverviewKpis();
        updateMetadata();
    } catch (err) {
        console.error('Failed to load performance analytics data:', err);
    }
}

async function loadAgents() {
    state.agents = await PerformanceAnalyticsApi.getAgents(state.filters);
    renderAgentsTable('');
}

function renderAgentsTable(search) {
    el.agentTableBody.innerHTML = '';
    const filtered = state.agents.filter(a => {
        if (!search) return true;
        const s = search.toLowerCase();
        return (a.agentName && a.agentName.toLowerCase().includes(s)) ||
               (a.agentEmail && a.agentEmail.toLowerCase().includes(s));
    });

    if (filtered.length === 0) {
        el.agentTableBody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--text-muted);padding:20px;">No support agents found.</td></tr>';
        return;
    }

    filtered.forEach(a => {
        const tr = document.createElement('tr');
        const aging = a.agingBuckets || {};
        tr.innerHTML = `
            <td><strong>${escapeHtml(a.agentName)}</strong><br><small style="color:var(--text-muted);">${escapeHtml(a.agentEmail)}</small></td>
            <td><strong>${a.currentAssignedCount}</strong></td>
            <td><span class="table-tag tag-normal">Open: ${a.openTickets}</span> <span class="table-tag tag-normal">In-Prog: ${a.inProgressTickets}</span></td>
            <td><span class="table-tag tag-high">${a.highPriorityCount}</span></td>
            <td>${a.ticketsResolvedInPeriod}</td>
            <td>${a.avgResolutionDurationMinutes != null ? `${a.avgResolutionDurationMinutes}m` : '-'} <small style="color:var(--text-muted);">(med: ${a.medianResolutionDurationMinutes || '-'}m)</small></td>
            <td><small>&lt;24h: ${aging.LESS_THAN_24H || 0} | &gt;7d: ${aging.MORE_THAN_SEVEN_DAYS || 0}</small></td>
            <td><span class="badge badge-env">${a.dataCompleteness || 'CURRENT'}</span></td>
        `;
        el.agentTableBody.appendChild(tr);
    });
}

async function loadTeams() {
    state.teams = await PerformanceAnalyticsApi.getTeams(state.filters);
    el.teamTableBody.innerHTML = '';

    if (state.teams.length === 0) {
        el.teamTableBody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:20px;">No support teams found.</td></tr>';
        return;
    }

    state.teams.forEach(t => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(t.teamName)}</strong></td>
            <td>${t.currentBacklog}</td>
            <td>${t.ticketsCreatedInPeriod}</td>
            <td>${t.ticketsResolvedInPeriod}</td>
            <td><span class="table-tag tag-green">${t.netThroughput >= 0 ? '+' + t.netThroughput : t.netThroughput}</span></td>
            <td>${t.avgResolutionDurationMinutes != null ? `${t.avgResolutionDurationMinutes}m` : '-'}</td>
            <td><small>${formatDist(t.memberWorkloadDistribution)}</small></td>
        `;
        el.teamTableBody.appendChild(tr);
    });
}

async function loadQueues() {
    state.queues = await PerformanceAnalyticsApi.getQueues(state.filters);
    el.queueTableBody.innerHTML = '';

    if (state.queues.length === 0) {
        el.queueTableBody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:20px;">No specialist queues found.</td></tr>';
        return;
    }

    state.queues.forEach(q => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(q.queueName)}</strong></td>
            <td><strong>${q.currentBacklog}</strong></td>
            <td><span class="table-tag tag-high">${q.unassignedCount}</span></td>
            <td>${q.intakeCount}</td>
            <td>${q.completionCount}</td>
            <td>${q.netBacklogChange >= 0 ? '+' + q.netBacklogChange : q.netBacklogChange}</td>
            <td>${q.avgResolutionDurationMinutes != null ? `${q.avgResolutionDurationMinutes}m` : '-'}</td>
        `;
        el.queueTableBody.appendChild(tr);
    });
}

async function loadDepartments() {
    state.departments = await PerformanceAnalyticsApi.getDepartments(state.filters);
    el.deptTableBody.innerHTML = '';

    if (state.departments.length === 0) {
        el.deptTableBody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:var(--text-muted);padding:20px;">No departments found.</td></tr>';
        return;
    }

    state.departments.forEach(d => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(d.departmentName)}</strong></td>
            <td>${d.teamCount}</td>
            <td><strong>${d.totalActiveBacklog}</strong></td>
            <td>${d.periodResolutions}</td>
            <td>${d.avgResolutionDurationMinutes != null ? `${d.avgResolutionDurationMinutes}m` : '-'}</td>
            <td><small>${formatDist(d.teamContribution)}</small></td>
        `;
        el.deptTableBody.appendChild(tr);
    });
}

async function loadComparison() {
    const type = el.compTypeSelect.value;
    try {
        state.comparison = await PerformanceAnalyticsApi.comparePerformance({
            entityType: type,
            preset: state.filters.preset,
            companyId: state.filters.companyId
        });
        renderComparisonTable();
    } catch (err) {
        alert('Comparison error: ' + err.message);
    }
}

function renderComparisonTable() {
    el.compTableBody.innerHTML = '';
    const items = (state.comparison && state.comparison.comparisonItems) || [];

    if (items.length === 0) {
        el.compTableBody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:20px;">No comparison data available.</td></tr>';
        return;
    }

    items.forEach(c => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(c.entityName)}</strong> (${escapeHtml(c.entityId)})</td>
            <td><strong>${c.workloadCount}</strong></td>
            <td>${c.throughputCount}</td>
            <td>${c.avgDurationMinutes != null ? `${c.avgDurationMinutes}m` : '-'}</td>
            <td>${c.medianDurationMinutes != null ? `${c.medianDurationMinutes}m` : '-'}</td>
            <td>${c.sampleSize}</td>
            <td><span class="badge badge-env">${c.dataCompleteness}</span></td>
        `;
        el.compTableBody.appendChild(tr);
    });
}

function updateOverviewKpis() {
    const totalBacklog = state.agents.reduce((acc, a) => acc + a.currentAssignedCount, 0);
    const totalResolved = state.agents.reduce((acc, a) => acc + a.ticketsResolvedInPeriod, 0);

    el.ovTotalWorkload.innerText = totalBacklog.toLocaleString();
    el.ovTotalResolutions.innerText = totalResolved.toLocaleString();
    el.ovActiveAgents.innerText = state.agents.length.toLocaleString();
    el.ovActiveTeams.innerText = state.teams.length.toLocaleString();
}

function updateMetadata() {
    el.metaTimezone.innerText = `Timezone: ${state.filters.timezone}`;
    el.metaScope.innerText = `Scope: ${state.filters.companyId || 'GLOBAL'}`;
    el.metaFreshness.innerText = `Freshness: ${new Date().toLocaleTimeString()}`;
}

async function loadDefinitions() {
    state.definitions = await PerformanceAnalyticsApi.getMetricDefinitions();
    el.definitionsContainer.innerHTML = '';
    state.definitions.forEach(def => {
        const d = document.createElement('div');
        d.style.marginBottom = '16px';
        d.style.paddingBottom = '12px';
        d.style.borderBottom = '1px solid var(--border)';
        d.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;">
                <strong style="color:var(--text-primary);">${escapeHtml(def.displayName)}</strong>
                <span class="badge badge-module">${escapeHtml(def.dimension)}</span>
            </div>
            <p style="font-size:12px;color:var(--text-secondary);margin:4px 0;">${escapeHtml(def.description)}</p>
            <div style="font-family:var(--font-mono);font-size:11px;background:var(--bg-primary);padding:6px;border-radius:4px;color:#93c5fd;">
                Formula: ${escapeHtml(def.formula)}
            </div>
            <small style="color:var(--text-muted);margin-top:4px;display:block;">Attribution Rule: ${escapeHtml(def.attributionRule)}</small>
        `;
        el.definitionsContainer.appendChild(d);
    });
}

function formatDist(mapObj) {
    if (!mapObj || Object.keys(mapObj).length === 0) return 'None';
    return Object.entries(mapObj)
        .slice(0, 3)
        .map(([k, v]) => `${k}: ${v}`)
        .join(', ');
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/[&<>"']/g, function(m) {
        return {
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#39;'
        }[m];
    });
}

