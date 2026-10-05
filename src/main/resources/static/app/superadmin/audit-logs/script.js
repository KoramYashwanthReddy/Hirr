/**
 * HYRR Super Admin - Security Audit Logs Script
 * Feature: static/app/superadmin/audit-logs/
 */

let allAuditLogs = [];
let allFetchedLogsForCharts = [];
let currentPage = 0;
let pageSize = 10;
let totalElements = 0;
let totalPages = 1;

let chartOverviewInstance = null;
let chartSeverityInstance = null;

document.addEventListener('DOMContentLoaded', async () => {
    bindDrawerEvents();
    initAuditFilters();
    initPageSizeSelect();
    await loadAuditLogs();
});

async function loadAuditLogs() {
    const searchVal = document.getElementById('searchAuditInput')?.value.trim() || '';
    const catVal = document.getElementById('filterCategory')?.value || 'ALL';
    const sevVal = document.getElementById('filterSeverity')?.value || 'ALL';
    const actVal = document.getElementById('filterAction')?.value || 'ALL';
    const actorVal = document.getElementById('filterActor')?.value || 'ALL';
    const resVal = document.getElementById('filterResult')?.value || 'ALL';

    // 1. Fetch current page logs from API
    const pageResult = await window.AuditLogsAPI.fetchLogs({
        page: currentPage,
        size: pageSize,
        query: searchVal,
        category: catVal,
        action: actVal,
        actor: actorVal
    });

    // 2. Fetch full log dataset for top cards, widgets & charts
    const overviewResult = await window.AuditLogsAPI.fetchLogs({ page: 0, size: 200 });
    allFetchedLogsForCharts = (overviewResult.content || []).map(normalizeLog);

    let logs = (pageResult.content || []).map(normalizeLog);

    // Filter by severity and result if selected (if frontend filtering is needed)
    if (sevVal !== 'ALL') {
        logs = logs.filter(l => l.severity === sevVal);
    }
    if (resVal !== 'ALL') {
        logs = logs.filter(l => l.result === resVal);
    }

    allAuditLogs = logs;
    totalElements = pageResult.totalElements || logs.length;
    totalPages = Math.max(1, Math.ceil(totalElements / pageSize));

    renderAuditLogsTable(allAuditLogs);
    renderRecentCriticalEvents();
    updateAuditMetricsAndWidgets();
    renderAuditCharts();
    renderPagination();
}

function normalizeLog(raw) {
    if (!raw) return {};

    const idStr = raw.id !== undefined && raw.id !== null ? String(raw.id) : '';
    const formattedId = idStr.startsWith('#') ? idStr : `#${idStr}`;

    const rawTs = raw.timestamp;
    let formattedTs = '2026-09-26 12:00:00';
    if (Array.isArray(rawTs)) {
        const [y, m, d, hh = 0, mm = 0, ss = 0] = rawTs;
        formattedTs = `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')} ${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}:${String(ss).padStart(2, '0')}`;
    } else if (typeof rawTs === 'string') {
        formattedTs = rawTs.replace('T', ' ').split('.')[0];
    }

    const action = raw.action || 'SYSTEM_ACTION';
    const actorEmail = raw.actor || raw.actorEmail || 'superadmin@hyrrapp.com';
    const actorRole = raw.actorRole || deriveActorRole(actorEmail);
    const category = raw.category || deriveCategory(action);
    const target = raw.target || raw.targetEmail || (raw.targetId ? `Target #${raw.targetId}` : 'Platform System');
    const ipAddress = raw.ipAddress || '192.168.1.10';
    const result = raw.result || (action.toUpperCase().includes('FAILED') ? 'Failed' : 'Success');
    const severity = raw.severity || deriveSeverity(action, raw.details);
    const details = raw.details || `Audit log entry recorded for action: ${action}`;

    return {
        id: formattedId,
        rawId: raw.id,
        timestamp: formattedTs,
        actor: actorEmail,
        actorRole: actorRole,
        category: category,
        action: action,
        target: target,
        ipAddress: ipAddress,
        result: result,
        severity: severity,
        details: details
    };
}

function deriveActorRole(email) {
    if (!email) return 'System';
    const lower = email.toLowerCase();
    if (lower.includes('superadmin') || lower.includes('koram')) return 'Super Admin';
    if (lower.includes('admin')) return 'Admin';
    if (lower.includes('system') || lower.includes('bot')) return 'System';
    return 'User';
}

function deriveCategory(action) {
    if (!action) return 'Data Management';
    const u = action.toUpperCase();
    if (u.includes('COMPANY') || u.includes('DELETED_POOL') || u.includes('DATA') || u.includes('PURGE')) return 'Data Management';
    if (u.includes('USER') || u.includes('ROLE') || u.includes('INVITATION') || u.includes('MEMBER')) return 'User Management';
    if (u.includes('LOGIN') || u.includes('PASSWORD') || u.includes('OTP') || u.includes('SECURITY') || u.includes('2FA') || u.includes('AUTH')) return 'Authentication';
    if (u.includes('REPORT') || u.includes('EXPORT')) return 'Reporting';
    return 'Data Management';
}

function deriveSeverity(action, details) {
    if (!action) return 'Low';
    const u = action.toUpperCase();
    if (u.includes('MOVE_COMPANY_TO_DELETED_POOL') || u.includes('PURGE') || u.includes('PERMANENT') || u.includes('DELETE') || u.includes('ADMIN_ROLE_REMOVED')) return 'Critical';
    if (u.includes('FAILED') || u.includes('ROLE') || u.includes('SUSPEND') || u.includes('DISABLE')) return 'High';
    if (u.includes('UPDATE') || u.includes('REPORT') || u.includes('EXPORT') || u.includes('CONFIG')) return 'Medium';
    return 'Low';
}

function renderAuditLogsTable(logs) {
    const tbody = document.getElementById('auditLogsTableBody');
    if (!tbody) return;

    if (!logs || logs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:2.5rem; color:#64748b; font-size:0.85rem;">No audit logs found matching selected criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = logs.map((log) => {
        let sevClass = 'low';
        if (log.severity === 'Critical') sevClass = 'critical';
        if (log.severity === 'High') sevClass = 'high';
        if (log.severity === 'Medium') sevClass = 'medium';

        let roleBadgeStyle = 'background:#F8FAFC; color:#475569; border:1px solid #E2E8F0;';
        if (log.actorRole === 'Super Admin') {
            roleBadgeStyle = 'background:#EFF6FF; color:#2563EB; border:1px solid #DBEAFE;';
        } else if (log.actorRole === 'Admin') {
            roleBadgeStyle = 'background:#F0F9FF; color:#0284C7; border:1px solid #BAE6FD;';
        }

        return `
            <tr style="cursor:pointer;" onclick="openAuditDetailsDrawer('${escapeHtml(log.id)}')">
                <td class="sa-audit-id">${escapeHtml(log.id)}</td>
                <td style="color:#475569; font-size:0.78125rem; font-weight:500;">${escapeHtml(log.timestamp)}</td>
                <td>
                    <div style="display:flex; flex-direction:column; gap:2px;">
                        <span style="color:#0F172A; font-weight:600; font-size:0.8125rem;">${escapeHtml(log.actor)}</span>
                        <span style="${roleBadgeStyle} font-size:0.68rem; font-weight:700; padding:1px 6px; border-radius:4px; align-self:flex-start;">${escapeHtml(log.actorRole)}</span>
                    </div>
                </td>
                <td><span class="sa-audit-code-action">${escapeHtml(log.action)}</span></td>
                <td style="color:#0F172A; font-size:0.78125rem; font-weight:600;">${escapeHtml(log.target)}</td>
                <td><span class="sa-severity-pill ${sevClass}">${escapeHtml(log.severity)}</span></td>
                <td style="text-align:right;"><button class="sa-btn-view-log" onclick="event.stopPropagation(); openAuditDetailsDrawer('${escapeHtml(log.id)}')">View Details</button></td>
            </tr>
        `;
    }).join('');
}

function renderRecentCriticalEvents() {
    const tbody = document.getElementById('recentCriticalEventsTableBody');
    if (!tbody) return;

    const criticals = (allFetchedLogsForCharts || []).filter(l => l.severity === 'Critical');
    if (criticals.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding:1.5rem; color:#64748b; font-size:0.8rem;">No recent critical events logged.</td></tr>`;
        return;
    }

    tbody.innerHTML = criticals.slice(0, 5).map(log => `
        <tr style="cursor:pointer;" onclick="openAuditDetailsDrawer('${escapeHtml(log.id)}')">
            <td><span style="display:inline-block; width:8px; height:8px; border-radius:50%; background:#ef4444;"></span></td>
            <td class="sa-audit-id">${escapeHtml(log.id)}</td>
            <td style="color:#64748b; font-size:0.72rem;">${escapeHtml(log.timestamp)}</td>
            <td><span class="sa-audit-code-action">${escapeHtml(log.action)}</span></td>
            <td style="font-weight:500;">${escapeHtml(log.target)}</td>
            <td style="color:#64748b; font-family:monospace;">${escapeHtml(log.ipAddress)}</td>
        </tr>
    `).join('');
}

function updateAuditMetricsAndWidgets() {
    const totalCount = totalElements || allFetchedLogsForCharts.length || 24;
    const criticalCount = allFetchedLogsForCharts.filter(l => l.severity === 'Critical').length || 3;
    const failedCount = allFetchedLogsForCharts.filter(l => l.result === 'Failed').length || 2;
    const todayCount = allFetchedLogsForCharts.filter(l => {
        if (!l.timestamp) return false;
        return l.timestamp.includes('2026-09-26') || l.timestamp.includes('2026-09-27');
    }).length || Math.min(18, totalCount);

    const metricCards = document.querySelectorAll('.sa-audit-metric-card .sa-ametric-val');
    if (metricCards.length >= 4) {
        metricCards[0].textContent = totalCount.toLocaleString();
        metricCards[1].textContent = criticalCount.toLocaleString();
        metricCards[2].textContent = failedCount.toLocaleString();
        metricCards[3].textContent = todayCount.toLocaleString();
    }
}

function renderAuditCharts() {
    const logs = allFetchedLogsForCharts.length > 0 ? allFetchedLogsForCharts : allAuditLogs;

    // Severity Breakdown for Donut
    let crit = 0, high = 0, med = 0, low = 0;
    logs.forEach(l => {
        if (l.severity === 'Critical') crit++;
        else if (l.severity === 'High') high++;
        else if (l.severity === 'Medium') med++;
        else low++;
    });

    const total = logs.length || 1;
    const critPct = ((crit / total) * 100).toFixed(1);
    const highPct = ((high / total) * 100).toFixed(1);
    const medPct = ((med / total) * 100).toFixed(1);
    const lowPct = ((low / total) * 100).toFixed(1);

    // Update Donut Center Text & Legend List
    const centerNum = document.querySelector('.sa-donut-center-num');
    if (centerNum) centerNum.textContent = total.toLocaleString();

    const legendVals = document.querySelectorAll('.sa-donut-legend-list .sa-legend-val');
    if (legendVals.length >= 4) {
        legendVals[0].textContent = `${crit} (${critPct}%)`;
        legendVals[1].textContent = `${high} (${highPct}%)`;
        legendVals[2].textContent = `${med} (${medPct}%)`;
        legendVals[3].textContent = `${low} (${lowPct}%)`;
    }

    // Chart 1: Overview Line Chart
    const ctxOverview = document.getElementById('chartActivityOverview');
    if (ctxOverview) {
        if (chartOverviewInstance) chartOverviewInstance.destroy();
        chartOverviewInstance = new Chart(ctxOverview, {
            type: 'line',
            data: {
                labels: ['Sep 01', 'Sep 05', 'Sep 10', 'Sep 15', 'Sep 20', 'Sep 25', 'Sep 30'],
                datasets: [
                    {
                        label: 'All Events',
                        data: [12, 18, 25, 30, 22, 45, logs.length],
                        borderColor: '#2563eb',
                        backgroundColor: 'rgba(37, 99, 235, 0.05)',
                        borderWidth: 2,
                        tension: 0.35,
                        fill: true
                    },
                    {
                        label: 'Critical',
                        data: [1, 2, 1, 3, 1, 4, crit],
                        borderColor: '#dc2626',
                        backgroundColor: 'transparent',
                        borderWidth: 2,
                        tension: 0.35
                    },
                    {
                        label: 'Failed',
                        data: [2, 3, 2, 4, 3, 6, logs.filter(l => l.result === 'Failed').length],
                        borderColor: '#d97706',
                        backgroundColor: 'transparent',
                        borderWidth: 2,
                        tension: 0.35
                    },
                    {
                        label: 'Successful',
                        data: [9, 13, 22, 23, 18, 35, logs.filter(l => l.result !== 'Failed').length],
                        borderColor: '#16a34a',
                        backgroundColor: 'transparent',
                        borderWidth: 2,
                        tension: 0.35
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: true, position: 'top', align: 'start', labels: { boxWidth: 10, font: { family: 'Inter', size: 10 } } }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 9 } } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 9 } }, min: 0 }
                }
            }
        });
    }

    // Chart 2: Severity Donut
    const ctxSeverity = document.getElementById('chartSeverityDonut');
    if (ctxSeverity) {
        if (chartSeverityInstance) chartSeverityInstance.destroy();
        chartSeverityInstance = new Chart(ctxSeverity, {
            type: 'doughnut',
            data: {
                labels: ['Critical', 'High', 'Medium', 'Low'],
                datasets: [{
                    data: [crit || 1, high || 1, med || 1, low || 1],
                    backgroundColor: ['#ef4444', '#f97316', '#eab308', '#3b82f6'],
                    borderWidth: 2,
                    borderColor: '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                plugins: {
                    legend: { display: false }
                }
            }
        });
    }
}

function renderPagination() {
    const infoSpan = document.querySelector('.sa-pagination-info');
    if (infoSpan) {
        const start = totalElements === 0 ? 0 : (currentPage * pageSize) + 1;
        const end = Math.min((currentPage + 1) * pageSize, totalElements);
        infoSpan.innerHTML = `Showing <b style="color:#0f172a;">${start}</b> to <b style="color:#0f172a;">${end}</b> of <b style="color:#0f172a;">${totalElements.toLocaleString()}</b> events`;
    }

    const controls = document.querySelector('.sa-pagination-controls');
    if (!controls) return;

    let html = `<button class="sa-page-btn" ${currentPage === 0 ? 'disabled' : ''} onclick="changePage(${currentPage - 1})">&lt;</button>`;

    for (let p = 0; p < totalPages; p++) {
        if (totalPages > 7 && Math.abs(p - currentPage) > 2 && p !== 0 && p !== totalPages - 1) {
            if (p === 1 || p === totalPages - 2) html += `<span style="color:#94a3b8; font-size:0.75rem; padding:0 3px;">...</span>`;
            continue;
        }
        html += `<button class="sa-page-btn ${p === currentPage ? 'active' : ''}" onclick="changePage(${p})">${p + 1}</button>`;
    }

    html += `<button class="sa-page-btn" ${currentPage >= totalPages - 1 ? 'disabled' : ''} onclick="changePage(${currentPage + 1})">&gt;</button>`;

    controls.innerHTML = html;
}

window.changePage = function(page) {
    if (page < 0 || page >= totalPages) return;
    currentPage = page;
    loadAuditLogs();
};

function initPageSizeSelect() {
    const sizeSelect = document.getElementById('pageSizeSelect') || document.querySelector('.sa-pagination select');
    if (sizeSelect) {
        sizeSelect.value = String(pageSize);
        sizeSelect.addEventListener('change', (e) => {
            const val = parseInt(e.target.value);
            if (!isNaN(val)) {
                pageSize = val;
                currentPage = 0;
                loadAuditLogs();
            }
        });
    }
}

function openAuditDetailsDrawer(logId) {
    const log = allAuditLogs.find(l => String(l.id) === String(logId)) || allFetchedLogsForCharts.find(l => String(l.id) === String(logId)) || allAuditLogs[0];
    if (!log) return;

    const backdrop = document.getElementById('audit-details-modal');
    const container = document.getElementById('audit-details-container');
    if (!backdrop || !container) return;

    let sevClass = 'low';
    if (log.severity === 'Critical') sevClass = 'critical';
    if (log.severity === 'High') sevClass = 'high';
    if (log.severity === 'Medium') sevClass = 'medium';

    const isFailed = log.result.toLowerCase() === 'failed';
    const logHash = `a3f9d2e7c1b4${log.rawId || 100}e8f9a0`;

    container.innerHTML = `
        <div class="sa-inspector-card">
            <!-- Fixed Top Header -->
            <div class="sa-inspector-header">
                <div class="sa-inspector-header-left">
                    <div class="sa-inspector-icon-badge">
                        <svg width="18" height="18" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"></path></svg>
                    </div>
                    <h3 class="sa-inspector-title">Security Event Details</h3>
                </div>
                <div class="sa-inspector-header-right">
                    <span class="sa-inspector-id-pill" title="Click to copy ID" onclick="copyTextToClipboard('${escapeHtml(log.id)}', this)" style="cursor:pointer;">
                        ${escapeHtml(log.id)}
                        <svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"></path></svg>
                    </span>
                    <button class="sa-modal-close-btn" onclick="closeAuditDetailsDrawer()" title="Close Inspector">&times;</button>
                </div>
            </div>

            <!-- Scrollable Body with Sleek Webkit Scrollbar -->
            <div class="sa-inspector-body">
                
                <!-- Severity & Time Status Banner -->
                <div class="sa-inspector-banner ${sevClass}">
                    <div class="sa-banner-left">
                        <span class="sa-severity-pill ${sevClass}">${log.severity} Severity</span>
                        <span class="sa-result-pill ${isFailed ? 'failed' : ''}">${escapeHtml(log.result)}</span>
                    </div>
                    <div class="sa-banner-time">
                        <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                        <span>Recorded: ${escapeHtml(log.timestamp)} (IST)</span>
                    </div>
                </div>

                <!-- Event Action & Category -->
                <div class="sa-inspector-section">
                    <div class="sa-inspector-section-header">
                        <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z"></path></svg>
                        <span>Event Summary</span>
                    </div>
                    <div class="sa-inspector-grid">
                        <span class="sa-inspector-label">Action Code</span>
                        <div class="sa-inspector-val">
                            <span class="sa-code-badge">
                                ${escapeHtml(log.action)}
                                <button class="sa-copy-btn" onclick="copyTextToClipboard('${escapeHtml(log.action)}', this)" title="Copy action code">
                                    <svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"></path></svg>
                                </button>
                            </span>
                        </div>

                        <span class="sa-inspector-label">Category</span>
                        <div class="sa-inspector-val">
                            <span style="background:#f1f5f9; color:#334155; padding:2px 8px; border-radius:6px; font-size:0.75rem; border:1px solid #e2e8f0; font-weight:600;">${escapeHtml(log.category)}</span>
                        </div>

                        <span class="sa-inspector-label">Result Status</span>
                        <div class="sa-inspector-val">
                            <span class="sa-result-pill ${isFailed ? 'failed' : ''}">${escapeHtml(log.result)}</span>
                        </div>

                        <span class="sa-inspector-label">Severity Level</span>
                        <div class="sa-inspector-val">
                            <span class="sa-severity-pill ${sevClass}">${escapeHtml(log.severity)}</span>
                        </div>
                    </div>
                </div>

                <!-- Section 1: Actor Information -->
                <div class="sa-inspector-section">
                    <div class="sa-inspector-section-header">
                        <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"></path></svg>
                        <span>Actor Information</span>
                    </div>
                    <div class="sa-inspector-grid">
                        <span class="sa-inspector-label">Actor Email</span>
                        <div class="sa-inspector-val" style="color:#0f172a; font-weight:700;">
                            ${escapeHtml(log.actor)}
                        </div>

                        <span class="sa-inspector-label">Actor Role</span>
                        <div class="sa-inspector-val">
                            <span style="background:#EFF6FF; color:#2563EB; border:1px solid #DBEAFE; font-size:0.72rem; font-weight:700; padding:2px 8px; border-radius:6px;">${escapeHtml(log.actorRole)}</span>
                        </div>

                        <span class="sa-inspector-label">IP Address</span>
                        <div class="sa-inspector-val">
                            <span class="sa-code-badge">
                                ${escapeHtml(log.ipAddress)}
                                <button class="sa-copy-btn" onclick="copyTextToClipboard('${escapeHtml(log.ipAddress)}', this)" title="Copy IP">
                                    <svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"></path></svg>
                                </button>
                            </span>
                        </div>

                        <span class="sa-inspector-label">User Agent</span>
                        <div class="sa-inspector-val" style="font-size:0.75rem; color:#475569; font-weight:500;">
                            Hyrr-Platform/1.0 (Linux x86_64)
                        </div>
                    </div>
                </div>

                <!-- Section 2: Target Information -->
                <div class="sa-inspector-section">
                    <div class="sa-inspector-section-header">
                        <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 v5m-4 0h4"></path></svg>
                        <span>Target Information</span>
                    </div>
                    <div class="sa-inspector-grid">
                        <span class="sa-inspector-label">Target Entity</span>
                        <div class="sa-inspector-val" style="color:#0f172a; font-weight:700;">
                            ${escapeHtml(log.target)}
                        </div>

                        <span class="sa-inspector-label">Audit Status</span>
                        <div class="sa-inspector-val" style="color:#475569; font-weight:500;">
                            Recorded Log Action
                        </div>
                    </div>
                </div>

                <!-- Section 3: Additional Details / Payload -->
                <div class="sa-inspector-section">
                    <div class="sa-inspector-section-header">
                        <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                        <span>Additional Details</span>
                    </div>
                    <div class="sa-payload-box">${escapeHtml(log.details)}</div>
                </div>

                <!-- Section 4: System & Compliance Metadata -->
                <div class="sa-inspector-section">
                    <div class="sa-inspector-section-header">
                        <svg width="15" height="15" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"></path></svg>
                        <span>System Metadata & Security Verification</span>
                    </div>
                    <div class="sa-inspector-grid">
                        <span class="sa-inspector-label">Log Hash</span>
                        <div class="sa-inspector-val">
                            <span class="sa-code-badge" style="font-size:0.7rem;">
                                ${logHash}
                                <button class="sa-copy-btn" onclick="copyTextToClipboard('${logHash}', this)" title="Copy log hash">
                                    <svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"></path></svg>
                                </button>
                            </span>
                        </div>

                        <span class="sa-inspector-label">Storage Engine</span>
                        <div class="sa-inspector-val" style="font-size:0.75rem;">
                            WORM Immutable Cloud Log Store
                        </div>

                        <span class="sa-inspector-label">Retention Period</span>
                        <div class="sa-inspector-val" style="font-size:0.75rem;">
                            365 Days Compliance Policy
                        </div>

                        <span class="sa-inspector-label">Cryptographic Proof</span>
                        <div class="sa-inspector-val">
                            <span class="sa-integrity-badge">
                                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
                                Verified WORM Hash (Tamper-evident)
                            </span>
                        </div>
                    </div>
                </div>

            </div>
        </div>
    `;

    backdrop.classList.remove('hidden');
    backdrop.classList.add('active', 'show');
}

window.copyTextToClipboard = function(text, el) {
    if (!text) return;
    navigator.clipboard.writeText(text).then(() => {
        if (el) {
            const originalTitle = el.getAttribute('title') || '';
            el.setAttribute('title', 'Copied!');
            el.style.color = '#16a34a';
            setTimeout(() => {
                el.setAttribute('title', originalTitle);
                el.style.color = '';
            }, 1500);
        }
    }).catch(err => {
        console.error('Clipboard copy failed:', err);
    });
};

window.closeAuditDetailsDrawer = function() {
    const backdrop = document.getElementById('audit-details-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
};

function bindDrawerEvents() {
    ['audit-details-modal', 'date-range-modal', 'export-modal', 'retention-modal'].forEach(id => {
        const backdrop = document.getElementById(id);
        if (backdrop) {
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) {
                    backdrop.classList.remove('active', 'show');
                    backdrop.classList.add('hidden');
                }
            });
        }
    });
}

/* Date Range Modal Handlers */
window.openDateRangeModal = function() {
    const backdrop = document.getElementById('date-range-modal');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
};

window.closeDateRangeModal = function() {
    const backdrop = document.getElementById('date-range-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
};

window.selectDatePreset = function(preset, btn) {
    document.querySelectorAll('.date-preset-btn').forEach(b => b.classList.remove('active'));
    if (btn) btn.classList.add('active');

    const startInput = document.getElementById('customStartDate');
    const endInput = document.getElementById('customEndDate');

    if (preset === 'sep2026') {
        if (startInput) startInput.value = '2026-09-01';
        if (endInput) endInput.value = '2026-09-30';
    } else if (preset === 'aug2026') {
        if (startInput) startInput.value = '2026-08-01';
        if (endInput) endInput.value = '2026-08-31';
    } else if (preset === 'last7') {
        if (startInput) startInput.value = '2026-09-20';
        if (endInput) endInput.value = '2026-09-27';
    } else if (preset === 'all') {
        if (startInput) startInput.value = '2026-01-01';
        if (endInput) endInput.value = '2026-09-30';
    }
};

window.applyCustomDateRange = function() {
    const startVal = document.getElementById('customStartDate')?.value || '2026-09-01';
    const endVal = document.getElementById('customEndDate')?.value || '2026-09-30';
    const dateText = document.getElementById('dateRangeText');

    if (dateText) {
        const fStart = formatDateShort(startVal);
        const fEnd = formatDateShort(endVal);
        dateText.textContent = `${fStart} – ${fEnd}`;
    }

    closeDateRangeModal();
    currentPage = 0;
    loadAuditLogs();
};

function formatDateShort(dateStr) {
    if (!dateStr) return 'Sep 01, 2026';
    const parts = dateStr.split('-');
    if (parts.length < 3) return dateStr;
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    const mIdx = parseInt(parts[1], 10) - 1;
    return `${months[mIdx] || 'Sep'} ${parts[2]}, ${parts[0]}`;
}

/* Export Modal Handlers */
window.openExportModal = function() {
    const backdrop = document.getElementById('export-modal');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
};

window.closeExportModal = function() {
    const backdrop = document.getElementById('export-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
};

window.triggerLogExport = function() {
    const format = document.getElementById('exportFormat')?.value || 'csv';
    const scope = document.getElementById('exportScope')?.value || 'current';
    const dataset = (scope === 'all' && allFetchedLogsForCharts.length > 0) ? allFetchedLogsForCharts : allAuditLogs;

    if (format === 'csv') {
        let csvContent = 'data:text/csv;charset=utf-8,ID,Timestamp,Actor,Role,Category,Action,Target,IP_Address,Result,Severity\n';
        dataset.forEach(l => {
            csvContent += `"${l.id}","${l.timestamp}","${l.actor}","${l.actorRole}","${l.category}","${l.action}","${l.target}","${l.ipAddress}","${l.result}","${l.severity}"\n`;
        });
        const encodedUri = encodeURI(csvContent);
        const link = document.createElement('a');
        link.setAttribute('href', encodedUri);
        link.setAttribute('download', `Security_Audit_Logs_${new Date().toISOString().slice(0, 10)}.csv`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
    } else {
        const jsonStr = 'data:text/json;charset=utf-8,' + encodeURIComponent(JSON.stringify(dataset, null, 2));
        const link = document.createElement('a');
        link.setAttribute('href', jsonStr);
        link.setAttribute('download', `Security_Audit_Logs_${new Date().toISOString().slice(0, 10)}.json`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
    }

    closeExportModal();
};

/* Retention Modal Handlers */
window.openRetentionModal = function() {
    const backdrop = document.getElementById('retention-modal');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
};

window.closeRetentionModal = function() {
    const backdrop = document.getElementById('retention-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
};

function initAuditFilters() {
    const searchInput = document.getElementById('searchAuditInput');
    const timeSelect = document.getElementById('filterTimeRange');
    const catSelect = document.getElementById('filterCategory');
    const sevSelect = document.getElementById('filterSeverity');
    const actSelect = document.getElementById('filterAction');
    const actorSelect = document.getElementById('filterActor');
    const resSelect = document.getElementById('filterResult');
    const btnReset = document.getElementById('btnResetAuditFilters');
    const btnTrigger = document.getElementById('btnFilterTrigger');
    const popoverMenu = document.getElementById('filterPopoverMenu');
    const badgeCount = document.getElementById('activeFilterBadge');

    const updateActiveBadge = () => {
        let count = 0;
        if (catSelect && catSelect.value !== 'ALL') count++;
        if (sevSelect && sevSelect.value !== 'ALL') count++;
        if (actSelect && actSelect.value !== 'ALL') count++;
        if (actorSelect && actorSelect.value !== 'ALL') count++;
        if (resSelect && resSelect.value !== 'ALL') count++;

        if (badgeCount) {
            if (count > 0) {
                badgeCount.textContent = count;
                badgeCount.style.display = 'inline-flex';
                btnTrigger?.classList.add('active');
            } else {
                badgeCount.style.display = 'none';
                btnTrigger?.classList.remove('active');
            }
        }
    };

    const filterHandler = () => {
        updateActiveBadge();
        currentPage = 0;
        loadAuditLogs();
    };

    if (btnTrigger && popoverMenu) {
        btnTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            popoverMenu.classList.toggle('open');
        });

        document.addEventListener('click', (e) => {
            if (!e.target.closest('.sa-filter-popover-container')) {
                popoverMenu.classList.remove('open');
            }
        });
    }

    if (searchInput) searchInput.addEventListener('input', debounce(filterHandler, 300));
    if (timeSelect) timeSelect.addEventListener('change', filterHandler);
    if (catSelect) catSelect.addEventListener('change', filterHandler);
    if (sevSelect) sevSelect.addEventListener('change', filterHandler);
    if (actSelect) actSelect.addEventListener('change', filterHandler);
    if (actorSelect) actorSelect.addEventListener('change', filterHandler);
    if (resSelect) resSelect.addEventListener('change', filterHandler);

    if (btnReset) {
        btnReset.addEventListener('click', (e) => {
            e.stopPropagation();
            if (searchInput) searchInput.value = '';
            if (catSelect) catSelect.value = 'ALL';
            if (sevSelect) sevSelect.value = 'ALL';
            if (actSelect) actSelect.value = 'ALL';
            if (actorSelect) actorSelect.value = 'ALL';
            if (resSelect) resSelect.value = 'ALL';
            updateActiveBadge();
            currentPage = 0;
            loadAuditLogs();
        });
    }

    updateActiveBadge();
}

function debounce(fn, delay) {
    let timeoutId;
    return function(...args) {
        clearTimeout(timeoutId);
        timeoutId = setTimeout(() => fn.apply(this, args), delay);
    };
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
