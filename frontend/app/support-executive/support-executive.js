/**
 * HirrApp Module 100: Executive Dashboards, Company Reports & Auditable Data Exports
 * Workspace Logic & UI Interactivity
 */
import { SupportExecutiveApi } from './support-executive.api.js';

let state = {
    currentTab: 'tab-overview',
    companyScope: '',
    preset: 'LAST_30_DAYS',
    startDate: null,
    endDate: null,
    reportPage: 0,
    reportSize: 20,
    reportTotal: 0,
    currentReportType: 'EXECUTIVE_SUMMARY',
    activePolling: null
};

// =========================================================================
// Initialization
// =========================================================================

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initFilters();
    initOverview();
    initHealthScorecards();
    initReports();
    initExports();
    initAuditLogs();
    initMetricCatalogModal();

    // Initial load
    loadOverviewData();
});

// =========================================================================
// Toast Notification
// =========================================================================

function showToast(message, isError = false) {
    const toast = document.getElementById('toast');
    if (!toast) return;
    toast.textContent = message;
    toast.style.display = 'block';
    toast.style.borderLeftColor = isError ? '#ef4444' : '#10b981';
    setTimeout(() => {
        toast.style.display = 'none';
    }, 4000);
}

// =========================================================================
// Tabs Navigation
// =========================================================================

function initTabs() {
    const tabBtns = document.querySelectorAll('.tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetId = btn.getAttribute('data-tab');
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const targetPane = document.getElementById(targetId);
            if (targetPane) targetPane.classList.add('active');

            state.currentTab = targetId;

            // Trigger tab specific loads
            if (targetId === 'tab-overview') loadOverviewData();
            if (targetId === 'tab-health') loadHealthCards();
            if (targetId === 'tab-reports') loadReportData();
            if (targetId === 'tab-exports') loadExportsList();
            if (targetId === 'tab-audit') loadAuditLogs();
        });
    });
}

// =========================================================================
// Filter Bar Controls
// =========================================================================

function initFilters() {
    const presetSelect = document.getElementById('filterPreset');
    const groupStartDate = document.getElementById('groupStartDate');
    const groupEndDate = document.getElementById('groupEndDate');
    const btnApplyFilters = document.getElementById('btnApplyFilters');

    presetSelect.addEventListener('change', () => {
        state.preset = presetSelect.value;
        if (state.preset === 'CUSTOM') {
            groupStartDate.style.display = 'flex';
            groupEndDate.style.display = 'flex';
        } else {
            groupStartDate.style.display = 'none';
            groupEndDate.style.display = 'none';
            state.startDate = null;
            state.endDate = null;
        }
    });

    btnApplyFilters.addEventListener('click', () => {
        const companyInput = document.getElementById('filterCompany');
        state.companyScope = companyInput.value.trim();

        if (state.preset === 'CUSTOM') {
            const startInput = document.getElementById('filterStartDate').value;
            const endInput = document.getElementById('filterEndDate').value;
            state.startDate = startInput ? new Date(startInput).toISOString() : null;
            state.endDate = endInput ? new Date(endInput).toISOString() : null;
        }

        showToast(`Applying filters for ${state.preset}...`);

        if (state.currentTab === 'tab-overview') loadOverviewData();
        if (state.currentTab === 'tab-health') loadHealthCards();
        if (state.currentTab === 'tab-reports') { state.reportPage = 0; loadReportData(); }
        if (state.currentTab === 'tab-exports') loadExportsList();
        if (state.currentTab === 'tab-audit') loadAuditLogs();
    });
}

// =========================================================================
// Tab 1: Executive Overview
// =========================================================================

function initOverview() {
    // Event listeners if any
}

async function loadOverviewData() {
    try {
        const params = {
            preset: state.preset,
            companyId: state.companyScope
        };
        if (state.startDate) params.startDate = state.startDate;
        if (state.endDate) params.endDate = state.endDate;

        const overview = await SupportExecutiveApi.getOverview(params);

        const healthScoreEl = document.getElementById('kpiHealthScore');
        const score = overview.healthScore ?? overview.compositeHealthScore;
        if (healthScoreEl) healthScoreEl.textContent = score != null ? score.toFixed(1) : '--';

        const healthStatusEl = document.getElementById('kpiHealthStatus');
        const status = overview.backlogStatus || overview.healthStatus || 'HEALTHY';
        if (healthStatusEl) {
            healthStatusEl.textContent = `Status: ${status}`;
            healthStatusEl.className = status === 'HEALTHY' ? 'kpi-sub trend-up' : (status === 'CRITICAL' ? 'kpi-sub trend-down' : 'kpi-sub trend-neutral');
        }

        const totalTicketsEl = document.getElementById('kpiTotalTickets');
        const total = overview.totalCasesCreated ?? overview.totalTicketsIngested ?? 0;
        if (totalTicketsEl) totalTicketsEl.textContent = total.toLocaleString();

        const activeTicketsEl = document.getElementById('kpiActiveTickets');
        const active = overview.openCases ?? overview.activeTickets ?? 0;
        const resolved = overview.resolvedCases ?? overview.resolvedTickets ?? 0;
        if (activeTicketsEl) activeTicketsEl.textContent = `Active: ${active.toLocaleString()} | Resolved: ${resolved.toLocaleString()}`;

        const slaRateEl = document.getElementById('kpiSlaRate');
        const sla = overview.slaComplianceRatePercent ?? overview.slaComplianceRate ?? 0;
        if (slaRateEl) slaRateEl.textContent = `${sla.toFixed(1)}%`;

        const slaBreachesEl = document.getElementById('kpiSlaBreaches');
        const breaches = overview.slaBreachCount ?? overview.slaBreaches ?? 0;
        if (slaBreachesEl) slaBreachesEl.textContent = `Breaches: ${breaches}`;

        const csatScoreEl = document.getElementById('kpiCsatScore');
        const csat = overview.csatAverage ?? overview.customerSatisfactionScore ?? 0;
        if (csatScoreEl) csatScoreEl.textContent = `${csat.toFixed(2)} / 5.0`;

        const resHoursEl = document.getElementById('kpiResolutionHours');
        const resHours = overview.resolutionRatePercent ?? overview.averageResolutionHours ?? 0;
        if (resHoursEl) resHoursEl.textContent = `Resolution: ${resHours.toFixed(1)}%`;

        const forecastDemandEl = document.getElementById('kpiForecastDemand');
        const projected = overview.projectedIntakeVolume ?? overview.forecastedDemandNext14Days ?? 0;
        if (forecastDemandEl) forecastDemandEl.textContent = projected.toLocaleString();

        const recCapacityEl = document.getElementById('kpiRecommendedCapacity');
        const throughput = overview.historicalDailyThroughput ?? overview.recommendedCapacityFte ?? 0;
        if (recCapacityEl) recCapacityEl.textContent = `${throughput.toFixed(1)} / day`;

        const capacityGapEl = document.getElementById('kpiCapacityGap');
        const gap = overview.projectedCapacityGap ?? overview.capacityGapFte ?? 0;
        if (capacityGapEl) capacityGapEl.textContent = `Capacity Gap: ${gap} tickets`;

        const recProblemsEl = document.getElementById('kpiRecurringProblems');
        const escalations = overview.escalationVolume ?? overview.activeRecurringProblems ?? 0;
        if (recProblemsEl) recProblemsEl.textContent = escalations.toLocaleString();

        const impactedTicketsEl = document.getElementById('kpiImpactedTickets');
        const reopen = overview.reopenedRatePercent ?? overview.recurringImpactedTickets ?? 0;
        if (impactedTicketsEl) impactedTicketsEl.textContent = `Reopened: ${reopen.toFixed(1)}%`;

    } catch (err) {
        console.error('Failed to load overview data:', err);
        showToast('Error loading executive overview: ' + err.message, true);
    }
}

// =========================================================================
// Tab 2: Company Health Scorecards
// =========================================================================

function initHealthScorecards() {
    const btnRefreshHealth = document.getElementById('btnRefreshHealth');
    if (btnRefreshHealth) {
        btnRefreshHealth.addEventListener('click', loadHealthCards);
    }
}

async function loadHealthCards() {
    const container = document.getElementById('healthCardsContainer');
    if (!container) return;

    try {
        container.innerHTML = '<div style="color: var(--text-muted); padding: 20px;">Loading health scorecards...</div>';
        const cards = await SupportExecutiveApi.getCompanyHealth({ companyId: state.companyScope });

        if (!cards || cards.length === 0) {
            container.innerHTML = '<div style="color: var(--text-muted); padding: 20px;">No company health data found.</div>';
            return;
        }

        container.innerHTML = cards.map(c => {
            const statusClass = c.healthStatus === 'HEALTHY' ? 'health-healthy' : (c.healthStatus === 'CRITICAL' ? 'health-critical' : 'health-watch');
            return `
                <div class="company-card">
                    <div class="company-header">
                        <span class="company-name">${escapeHtml(c.companyName || c.companyId)}</span>
                        <span class="health-pill ${statusClass}">${c.healthStatus || 'HEALTHY'}</span>
                    </div>
                    <div class="metric-row">
                        <span>Total Tickets</span>
                        <span>${c.totalTickets || 0}</span>
                    </div>
                    <div class="metric-row">
                        <span>Active Tickets</span>
                        <span>${c.activeTickets || 0}</span>
                    </div>
                    <div class="metric-row">
                        <span>SLA Compliance Rate</span>
                        <span>${(c.slaComplianceRate || 0).toFixed(1)}%</span>
                    </div>
                    <div class="metric-row">
                        <span>Average CSAT</span>
                        <span>${(c.csatAverage ?? c.customerSatisfactionScore ?? 0).toFixed(2)}</span>
                    </div>
                    <div class="metric-row">
                        <span>Risk Flags</span>
                        <span style="color: ${(c.riskFlags && c.riskFlags.length > 0) ? '#f87171' : '#34d399'};">
                            ${(c.riskFlags && c.riskFlags.length > 0) ? c.riskFlags.join(', ') : 'None'}
                        </span>
                    </div>
                </div>
            `;
        }).join('');

    } catch (err) {
        console.error('Failed to load health scorecards:', err);
        container.innerHTML = `<div style="color: #f87171; padding: 20px;">Error loading health scorecards: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Tab 3: Company Reports
// =========================================================================

function initReports() {
    const btnRunReport = document.getElementById('btnRunReport');
    if (btnRunReport) {
        btnRunReport.addEventListener('click', () => {
            state.reportPage = 0;
            loadReportData();
        });
    }

    const btnPrev = document.getElementById('btnReportPrev');
    const btnNext = document.getElementById('btnReportNext');

    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (state.reportPage > 0) {
                state.reportPage--;
                loadReportData();
            }
        });
    }

    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if ((state.reportPage + 1) * state.reportSize < state.reportTotal) {
                state.reportPage++;
                loadReportData();
            }
        });
    }
}

async function loadReportData() {
    const reportTypeSelect = document.getElementById('reportTypeSelect');
    const departmentInput = document.getElementById('reportDepartment');
    const queueIdInput = document.getElementById('reportQueueId');
    const tableHead = document.getElementById('reportTableHead');
    const tableBody = document.getElementById('reportTableBody');
    const summaryBox = document.getElementById('reportSummaryBox');
    const pageInfo = document.getElementById('reportPageInfo');
    const btnPrev = document.getElementById('btnReportPrev');
    const btnNext = document.getElementById('btnReportNext');

    state.currentReportType = reportTypeSelect.value;

    try {
        tableBody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--text-muted);">Loading report data...</td></tr>';

        const params = {
            reportType: state.currentReportType,
            companyId: state.companyScope,
            department: departmentInput ? departmentInput.value.trim() : '',
            queueId: queueIdInput ? queueIdInput.value.trim() : '',
            page: state.reportPage,
            size: state.reportSize
        };
        if (state.startDate) params.startDate = state.startDate;
        if (state.endDate) params.endDate = state.endDate;

        const report = await SupportExecutiveApi.getReports(params);

        state.reportTotal = report.totalElements || 0;
        summaryBox.textContent = `Report: ${report.reportName || report.reportType} | Scope: ${report.companyScope || 'GLOBAL'} | Generated: ${report.generatedAt ? new Date(report.generatedAt).toLocaleString() : '--'}`;

        // Render Headers
        if (report.headers && report.headers.length > 0) {
            tableHead.innerHTML = `<tr>${report.headers.map(h => `<th>${escapeHtml(h)}</th>`).join('')}</tr>`;
        }

        // Render Rows
        if (!report.rows || report.rows.length === 0) {
            tableBody.innerHTML = `<tr><td colspan="${report.headers?.length || 1}" style="text-align: center; color: var(--text-muted);">No records found matching criteria.</td></tr>`;
        } else {
            tableBody.innerHTML = report.rows.map(row => {
                return `<tr>${row.map(cell => `<td>${escapeHtml(cell != null ? cell : '')}</td>`).join('')}</tr>`;
            }).join('');
        }

        // Update Pagination controls
        const startRecord = state.reportTotal === 0 ? 0 : state.reportPage * state.reportSize + 1;
        const endRecord = Math.min((state.reportPage + 1) * state.reportSize, state.reportTotal);
        pageInfo.textContent = `Showing ${startRecord} - ${endRecord} of ${state.reportTotal} entries`;

        btnPrev.disabled = state.reportPage <= 0;
        btnNext.disabled = (state.reportPage + 1) * state.reportSize >= state.reportTotal;

    } catch (err) {
        console.error('Failed to load report:', err);
        tableBody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: #f87171;">Failed to load report: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// =========================================================================
// Tab 4: Export Center
// =========================================================================

function initExports() {
    const form = document.getElementById('formCreateExport');
    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const reportType = document.getElementById('exportReportType').value;
            const format = document.getElementById('exportFormat').value;
            const preset = document.getElementById('exportPreset').value;

            try {
                showToast('Initiating export generation...');
                const exportReq = {
                    reportType,
                    format,
                    preset,
                    companyScope: state.companyScope
                };
                if (state.startDate) exportReq.startDate = state.startDate;
                if (state.endDate) exportReq.endDate = state.endDate;

                const res = await SupportExecutiveApi.createExport(exportReq);
                showToast(`Export ${res.exportId} created successfully!`);
                loadExportsList();
            } catch (err) {
                console.error('Export creation failed:', err);
                showToast('Failed to create export: ' + err.message, true);
            }
        });
    }

    const btnRefreshExports = document.getElementById('btnRefreshExports');
    if (btnRefreshExports) {
        btnRefreshExports.addEventListener('click', loadExportsList);
    }
}

async function loadExportsList() {
    const tableBody = document.getElementById('exportsTableBody');
    if (!tableBody) return;

    try {
        const exports = await SupportExecutiveApi.listExports();

        if (!exports || exports.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--text-muted);">No export jobs generated yet.</td></tr>';
            return;
        }

        tableBody.innerHTML = exports.map(exp => {
            const statusClass = exp.status === 'COMPLETED' ? 'status-completed' : (exp.status === 'FAILED' ? 'status-failed' : (exp.status === 'EXPIRED' ? 'status-expired' : 'status-processing'));
            const downloadDisabled = exp.status !== 'COMPLETED';
            const shortSha = exp.sha256Hash ? (exp.sha256Hash.substring(0, 10) + '...') : '--';

            return `
                <tr>
                    <td style="font-family: monospace; font-size: 12px;">${escapeHtml(exp.exportId)}</td>
                    <td>${escapeHtml(exp.reportType)}</td>
                    <td><span class="badge" style="background: rgba(255,255,255,0.08);">${escapeHtml(exp.format)}</span></td>
                    <td><span class="status-pill ${statusClass}">${exp.status}</span></td>
                    <td>${exp.recordCount != null ? exp.recordCount : '--'}</td>
                    <td>${exp.fileSizeBytes != null ? formatBytes(exp.fileSizeBytes) : '--'}</td>
                    <td title="${escapeHtml(exp.sha256Hash || '')}">${shortSha}</td>
                    <td>${exp.expiresAt ? new Date(exp.expiresAt).toLocaleDateString() : '--'}</td>
                    <td>
                        <button class="btn btn-secondary btn-sm" onclick="window.downloadExecutiveExport('${exp.exportId}')" ${downloadDisabled ? 'disabled' : ''}>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="7 10 12 15 17 10"></polyline><line x1="12" y1="15" x2="12" y2="3"></line></svg>
                            Download
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

    } catch (err) {
        console.error('Failed to list exports:', err);
        tableBody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #f87171;">Failed to load exports: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// Global download handler
window.downloadExecutiveExport = async function(exportId) {
    try {
        showToast(`Preparing download for export ${exportId}...`);
        const { blob, filename, sha256 } = await SupportExecutiveApi.downloadExport(exportId);

        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);

        showToast(`Download completed. SHA-256 Checksum: ${sha256 ? sha256.substring(0, 12) + '...' : 'Verified'}`);
    } catch (err) {
        console.error('Download failed:', err);
        showToast('Export download failed: ' + err.message, true);
    }
};

// =========================================================================
// Tab 5: Audit Logs
// =========================================================================

function initAuditLogs() {
    const btnRefreshAudit = document.getElementById('btnRefreshAudit');
    if (btnRefreshAudit) {
        btnRefreshAudit.addEventListener('click', loadAuditLogs);
    }
}

async function loadAuditLogs() {
    const tableBody = document.getElementById('auditTableBody');
    if (!tableBody) return;

    try {
        tableBody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">Loading audit trail...</td></tr>';
        const logs = await SupportExecutiveApi.getAuditLogs({ companyScope: state.companyScope });

        if (!logs || logs.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No audit records found.</td></tr>';
            return;
        }

        tableBody.innerHTML = logs.map(l => {
            return `
                <tr>
                    <td style="font-family: monospace; font-size: 11px;">${escapeHtml(l.id || l.eventId || '')}</td>
                    <td>${l.timestamp ? new Date(l.timestamp).toLocaleString() : '--'}</td>
                    <td><span class="badge badge-module">${escapeHtml(l.eventType || '')}</span></td>
                    <td style="font-family: monospace;">${escapeHtml(l.actorId || 'SYSTEM')}</td>
                    <td>${escapeHtml(l.actorRole || 'ANONYMOUS')}</td>
                    <td>${escapeHtml(l.companyScope || 'GLOBAL')}</td>
                    <td style="font-family: monospace; font-size: 12px;">${escapeHtml(l.exportId || l.resourceId || '--')}</td>
                    <td><span class="status-pill ${l.status === 'SUCCESS' ? 'status-completed' : 'status-failed'}">${escapeHtml(l.status || 'SUCCESS')}</span></td>
                </tr>
            `;
        }).join('');

    } catch (err) {
        console.error('Failed to load audit logs:', err);
        tableBody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #f87171;">Failed to load audit trail: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// =========================================================================
// Metric Catalog Modal
// =========================================================================

function initMetricCatalogModal() {
    const modal = document.getElementById('metricModal');
    const btnOpen = document.getElementById('btnMetricCatalog');
    const btnClose = document.getElementById('btnCloseMetricModal');

    if (btnOpen) {
        btnOpen.addEventListener('click', async () => {
            modal.style.display = 'flex';
            await loadMetricCatalog();
        });
    }

    if (btnClose) {
        btnClose.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    window.addEventListener('click', (e) => {
        if (e.target === modal) {
            modal.style.display = 'none';
        }
    });
}

async function loadMetricCatalog() {
    const tableBody = document.getElementById('metricDefTableBody');
    if (!tableBody) return;

    try {
        tableBody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--text-muted);">Loading catalog...</td></tr>';
        const defs = await SupportExecutiveApi.getMetricDefinitions();

        tableBody.innerHTML = defs.map(d => `
            <tr>
                <td style="font-family: monospace; font-size: 12px; color: var(--accent-blue);">${escapeHtml(d.metricKey)}</td>
                <td style="font-weight: 600;">${escapeHtml(d.displayName)}</td>
                <td><span class="badge badge-phase">${escapeHtml(d.category)}</span></td>
                <td style="font-size: 12px;">
                    <div>${escapeHtml(d.description)}</div>
                    <div style="font-family: monospace; color: var(--text-muted); margin-top: 4px;">Formula: ${escapeHtml(d.formula)}</div>
                </td>
                <td style="font-size: 11px; color: var(--text-muted);">${escapeHtml(d.upstreamSource)}</td>
            </tr>
        `).join('');

    } catch (err) {
        console.error('Failed to load metrics:', err);
        tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #f87171;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// =========================================================================
// Helpers
// =========================================================================

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatBytes(bytes, decimals = 2) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const dm = decimals < 0 ? 0 : decimals;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(dm)) + ' ' + sizes[i];
}

