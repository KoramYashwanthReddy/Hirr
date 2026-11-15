import { SupportAnalyticsApi } from './support-analytics.api.js';

// Application State
const state = {
    filters: {
        preset: 'LAST_30_DAYS',
        status: '',
        priority: '',
        category: '',
        channel: '',
        companyId: '',
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
        interval: 'DAILY',
        page: 0,
        size: 15
    },
    overview: null,
    trends: null,
    backlog: null,
    resolution: null,
    distributions: null,
    reports: null,
    metadata: null,
    definitions: []
};

// DOM References
const el = {
    filterPreset: document.getElementById('filterPreset'),
    filterStatus: document.getElementById('filterStatus'),
    filterPriority: document.getElementById('filterPriority'),
    filterChannel: document.getElementById('filterChannel'),
    filterCompany: document.getElementById('filterCompany'),
    btnApply: document.getElementById('btnApply'),
    btnReset: document.getElementById('btnReset'),
    btnExport: document.getElementById('btnExport'),
    btnMetricsModal: document.getElementById('btnMetricsModal'),
    modalOverlay: document.getElementById('modalOverlay'),
    modalClose: document.getElementById('modalClose'),
    definitionsContainer: document.getElementById('definitionsContainer'),

    // KPI Card elements
    valTotalCreated: document.getElementById('valTotalCreated'),
    valTotalResolved: document.getElementById('valTotalResolved'),
    valCurrentBacklog: document.getElementById('valCurrentBacklog'),
    valAvgResolution: document.getElementById('valAvgResolution'),
    valMedianResolution: document.getElementById('valMedianResolution'),
    valReopenRate: document.getElementById('valReopenRate'),
    subNetChange: document.getElementById('subNetChange'),
    subBacklogBreakdown: document.getElementById('subBacklogBreakdown'),

    // Visual containers
    trendContainer: document.getElementById('trendContainer'),
    agingContainer: document.getElementById('agingContainer'),
    distStatus: document.getElementById('distStatus'),
    distPriority: document.getElementById('distPriority'),
    distCategory: document.getElementById('distCategory'),
    distChannel: document.getElementById('distChannel'),

    // Report table
    tableBody: document.getElementById('reportTableBody'),
    pageInfo: document.getElementById('pageInfo'),
    btnPrevPage: document.getElementById('btnPrevPage'),
    btnNextPage: document.getElementById('btnNextPage'),

    // Metadata bar
    metaTimezone: document.getElementById('metaTimezone'),
    metaScope: document.getElementById('metaScope'),
    metaFreshness: document.getElementById('metaFreshness'),
    metaMissingCount: document.getElementById('metaMissingCount')
};

// Initialization
document.addEventListener('DOMContentLoaded', async () => {
    initEventListeners();
    await loadData();
    loadDefinitions();
});

function initEventListeners() {
    el.btnApply.addEventListener('click', () => {
        state.filters.preset = el.filterPreset.value;
        state.filters.status = el.filterStatus.value;
        state.filters.priority = el.filterPriority.value;
        state.filters.channel = el.filterChannel.value;
        state.filters.companyId = el.filterCompany.value.trim();
        state.filters.page = 0;
        loadData();
    });

    el.btnReset.addEventListener('click', () => {
        el.filterPreset.value = 'LAST_30_DAYS';
        el.filterStatus.value = '';
        el.filterPriority.value = '';
        el.filterChannel.value = '';
        el.filterCompany.value = '';
        state.filters = {
            preset: 'LAST_30_DAYS',
            status: '',
            priority: '',
            category: '',
            channel: '',
            companyId: '',
            timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
            interval: 'DAILY',
            page: 0,
            size: 15
        };
        loadData();
    });

    el.btnExport.addEventListener('click', async () => {
        try {
            el.btnExport.disabled = true;
            el.btnExport.innerText = 'Exporting...';
            await SupportAnalyticsApi.exportCsv(state.filters);
        } catch (err) {
            alert('Failed to export CSV: ' + err.message);
        } finally {
            el.btnExport.disabled = false;
            el.btnExport.innerText = 'Export CSV';
        }
    });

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

    el.btnPrevPage.addEventListener('click', () => {
        if (state.filters.page > 0) {
            state.filters.page--;
            loadReports();
        }
    });

    el.btnNextPage.addEventListener('click', () => {
        if (state.reports && state.reports.hasMore) {
            state.filters.page++;
            loadReports();
        }
    });
}

async function loadData() {
    try {
        await Promise.all([
            loadOverview(),
            loadTrends(),
            loadBacklog(),
            loadDistributions(),
            loadReports(),
            loadMetadata()
        ]);
    } catch (err) {
        console.error('Error loading analytics data:', err);
    }
}

async function loadOverview() {
    state.overview = await SupportAnalyticsApi.getOverview(state.filters);
    const d = state.overview;

    el.valTotalCreated.innerText = d.totalCreated != null ? d.totalCreated.toLocaleString() : '0';
    el.valTotalResolved.innerText = d.totalResolved != null ? d.totalResolved.toLocaleString() : '0';
    el.valCurrentBacklog.innerText = d.currentBacklog != null ? d.currentBacklog.toLocaleString() : '0';
    
    el.valAvgResolution.innerText = d.avgResolutionDurationMinutes != null ? `${d.avgResolutionDurationMinutes}m` : 'N/A';
    el.valMedianResolution.innerText = d.medianResolutionDurationMinutes != null ? `${d.medianResolutionDurationMinutes}m` : 'N/A';
    el.valReopenRate.innerText = d.reopenRatePercent != null ? `${d.reopenRatePercent}%` : '0.0%';

    const netSign = d.netBacklogChange >= 0 ? `+${d.netBacklogChange}` : `${d.netBacklogChange}`;
    el.subNetChange.innerText = `Net change: ${netSign}`;
    el.subBacklogBreakdown.innerText = `Open: ${d.openTickets} | In Progress: ${d.inProgressTickets} | Pending: ${d.pendingTickets}`;
}

async function loadTrends() {
    state.trends = await SupportAnalyticsApi.getTicketTrends(state.filters);
    const points = state.trends.datapoints || [];
    
    el.trendContainer.innerHTML = '';
    if (points.length === 0) {
        el.trendContainer.innerHTML = '<div style="color:var(--text-muted);margin:auto;">No trend data in temporal window.</div>';
        return;
    }

    const maxCount = Math.max(...points.map(p => Math.max(p.createdCount, p.resolvedCount)), 1);

    points.forEach(pt => {
        const group = document.createElement('div');
        group.className = 'trend-bar-group';

        const bars = document.createElement('div');
        bars.className = 'trend-bars';

        const createdBar = document.createElement('div');
        createdBar.className = 'trend-bar bar-created';
        const createdH = Math.max((pt.createdCount / maxCount) * 120, 2);
        createdBar.style.height = `${createdH}px`;
        createdBar.title = `Created: ${pt.createdCount}`;

        const resolvedBar = document.createElement('div');
        resolvedBar.className = 'trend-bar bar-resolved';
        const resolvedH = Math.max((pt.resolvedCount / maxCount) * 120, 2);
        resolvedBar.style.height = `${resolvedH}px`;
        resolvedBar.title = `Resolved: ${pt.resolvedCount}`;

        bars.appendChild(createdBar);
        bars.appendChild(resolvedBar);

        const lbl = document.createElement('div');
        lbl.className = 'trend-label';
        lbl.innerText = pt.bucketLabel.split(' ')[0];

        group.appendChild(bars);
        group.appendChild(lbl);
        el.trendContainer.appendChild(group);
    });
}

async function loadBacklog() {
    state.backlog = await SupportAnalyticsApi.getBacklog(state.filters);
    const aging = state.backlog.agingBuckets || {};

    el.agingContainer.innerHTML = `
        <div class="aging-card card-green">
            <h4>&lt; 24 Hours</h4>
            <div class="aging-count">${aging.LESS_THAN_24H || 0}</div>
        </div>
        <div class="aging-card card-yellow">
            <h4>24 - 48 Hours</h4>
            <div class="aging-count">${aging.ONE_TO_TWO_DAYS || 0}</div>
        </div>
        <div class="aging-card card-orange">
            <h4>3 - 7 Days</h4>
            <div class="aging-count">${aging.THREE_TO_SEVEN_DAYS || 0}</div>
        </div>
        <div class="aging-card card-red">
            <h4>&gt; 7 Days</h4>
            <div class="aging-count">${aging.MORE_THAN_SEVEN_DAYS || 0}</div>
        </div>
    `;
}

async function loadDistributions() {
    state.distributions = await SupportAnalyticsApi.getDistributions(state.filters);
    const d = state.distributions;

    renderDistList(el.distStatus, d.statusDistribution, d.totalCount);
    renderDistList(el.distPriority, d.priorityDistribution, d.totalCount);
    renderDistList(el.distCategory, d.categoryDistribution, d.totalCount);
    renderDistList(el.distChannel, d.channelDistribution, d.totalCount);
}

function renderDistList(targetEl, mapObj, total) {
    targetEl.innerHTML = '';
    if (!mapObj || Object.keys(mapObj).length === 0) {
        targetEl.innerHTML = '<li style="color:var(--text-muted);font-size:12px;">No records</li>';
        return;
    }
    const tot = total > 0 ? total : Object.values(mapObj).reduce((a, b) => a + b, 0);

    Object.entries(mapObj).forEach(([k, v]) => {
        const pct = tot > 0 ? Math.round((v / tot) * 100) : 0;
        const li = document.createElement('li');
        li.className = 'dist-item';
        li.innerHTML = `
            <span>${k}</span>
            <div style="display:flex;align-items:center;">
                <span style="font-weight:600;min-width:24px;text-align:right;">${v}</span>
                <div class="dist-progress-bg">
                    <div class="dist-progress-fill" style="width:${pct}%"></div>
                </div>
            </div>
        `;
        targetEl.appendChild(li);
    });
}

async function loadReports() {
    state.reports = await SupportAnalyticsApi.getReports(state.filters);
    const res = state.reports;
    el.tableBody.innerHTML = '';

    if (!res.content || res.content.length === 0) {
        el.tableBody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:var(--text-muted);padding:24px;">No support tickets match the selected filters.</td></tr>';
        el.pageInfo.innerText = 'Page 1 of 1';
        el.btnPrevPage.disabled = true;
        el.btnNextPage.disabled = true;
        return;
    }

    res.content.forEach(item => {
        const tr = document.createElement('tr');
        const statusClass = item.status ? `tag-${item.status.toLowerCase()}` : '';
        const priorityClass = item.priority && item.priority.toUpperCase() === 'HIGH' ? 'tag-high' : 'tag-normal';

        tr.innerHTML = `
            <td><strong>${item.publicReference || '-'}</strong></td>
            <td>${escapeHtml(item.subject || '-')}</td>
            <td><span class="table-tag ${statusClass}">${item.status || '-'}</span></td>
            <td><span class="table-tag ${priorityClass}">${item.priority || '-'}</span></td>
            <td>${item.categoryName || '-'}</td>
            <td>${item.channel || '-'}</td>
            <td>${item.createdAt ? new Date(item.createdAt).toLocaleDateString() : '-'}</td>
            <td>${item.durationMinutes != null ? `${item.durationMinutes}m` : '-'}</td>
        `;
        el.tableBody.appendChild(tr);
    });

    el.pageInfo.innerText = `Page ${res.page + 1} of ${Math.max(res.totalPages, 1)} (${res.totalElements} items)`;
    el.btnPrevPage.disabled = res.page <= 0;
    el.btnNextPage.disabled = !res.hasMore;
}

async function loadMetadata() {
    state.metadata = await SupportAnalyticsApi.getMetadata(state.filters);
    const m = state.metadata;
    el.metaTimezone.innerText = `Timezone: ${m.reportingTimezone}`;
    el.metaScope.innerText = `Scope: ${m.activeScope}`;
    el.metaFreshness.innerText = `Freshness: ${new Date(m.dataFreshnessTimestamp).toLocaleTimeString()}`;
    el.metaMissingCount.innerText = `Excluded Incomplete Records: ${m.excludedMissingRecordsCount}`;
}

async function loadDefinitions() {
    state.definitions = await SupportAnalyticsApi.getMetricDefinitions();
    el.definitionsContainer.innerHTML = '';
    state.definitions.forEach(def => {
        const d = document.createElement('div');
        d.style.marginBottom = '16px';
        d.style.paddingBottom = '12px';
        d.style.borderBottom = '1px solid var(--border)';
        d.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;">
                <strong style="color:var(--text-primary);">${def.displayName} (${def.metricKey})</strong>
                <span class="badge badge-module">${def.category}</span>
            </div>
            <p style="font-size:12px;color:var(--text-secondary);margin:4px 0;">${def.description}</p>
            <div style="font-family:var(--font-mono);font-size:11px;background:var(--bg-primary);padding:6px;border-radius:4px;color:#93c5fd;">
                ${def.formula}
            </div>
        `;
        el.definitionsContainer.appendChild(d);
    });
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

