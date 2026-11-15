import {
  fetchBiCatalog,
  fetchRoleSpecificDashboard,
  createBiAnalyticsExport
} from './support-bi-dashboard.api.js';

const state = {
  catalog: null,
  dashboard: null,
  currentFilters: {
    dashboardRole: 'COMPANY_OWNER_ADMIN',
    preset: 'LAST_30_DAYS',
    startDate: '',
    endDate: '',
    timezone: 'UTC',
    priority: '',
    channel: '',
    comparePreviousPeriod: true
  }
};

function setStatusBanner(message, isError = false) {
  const banner = document.getElementById('bi-status-banner');
  if (!banner) return;
  if (!message) {
    banner.hidden = true;
    banner.textContent = '';
    return;
  }
  banner.hidden = false;
  banner.textContent = message;
  banner.style.borderColor = isError ? '#f87171' : '#38bdf8';
}

function appendDefinitionRow(dlElement, termText, valueText) {
  if (!dlElement) return;
  const dt = document.createElement('dt');
  dt.textContent = termText;
  const dd = document.createElement('dd');
  dd.textContent = valueText !== undefined && valueText !== null ? String(valueText) : 'N/A';
  dlElement.appendChild(dt);
  dlElement.appendChild(dd);
}

function clearElement(el) {
  if (!el) return;
  while (el.firstChild) {
    el.removeChild(el.firstChild);
  }
}

export function renderDashboard(dashboard) {
  if (!dashboard) return;
  state.dashboard = dashboard;

  const roleBadge = document.getElementById('active-role-badge');
  if (roleBadge) roleBadge.textContent = dashboard.dashboardRole || 'COMPANY_OWNER_ADMIN';

  const tenantBadge = document.getElementById('active-tenant-badge');
  if (tenantBadge) tenantBadge.textContent = dashboard.effectiveCompanyScope || 'TENANT_SCOPED';

  const cacheBadge = document.getElementById('active-cache-badge');
  if (cacheBadge) cacheBadge.textContent = dashboard.cacheHit ? 'CACHE_HIT' : 'COMPUTED_LIVE';

  const titleEl = document.getElementById('role-dashboard-title');
  if (titleEl) titleEl.textContent = dashboard.roleDisplayName || 'Support Analytics Dashboard';

  // Render KPI Cards
  const kpiGrid = document.getElementById('kpi-cards-grid');
  clearElement(kpiGrid);
  if (kpiGrid && Array.isArray(dashboard.kpis)) {
    dashboard.kpis.forEach((kpi) => {
      const card = document.createElement('article');
      card.className = 'bi-kpi-card';

      const label = document.createElement('div');
      label.className = 'bi-kpi-label';
      label.textContent = kpi.label || kpi.metricKey;

      const value = document.createElement('div');
      value.className = 'bi-kpi-value';
      value.textContent = kpi.formattedValue || (kpi.value !== null && kpi.value !== undefined ? String(kpi.value) : 'N/A');

      const meta = document.createElement('div');
      meta.className = 'bi-kpi-meta';

      const sampleSpan = document.createElement('span');
      sampleSpan.textContent = `n=${kpi.sampleSize ?? 0} · ${kpi.dataStatus || 'AVAILABLE'}`;

      const deltaSpan = document.createElement('span');
      if (kpi.deltaPercent !== null && kpi.deltaPercent !== undefined) {
        const sign = kpi.deltaPercent > 0 ? '+' : '';
        deltaSpan.textContent = `${sign}${kpi.deltaPercent}% vs prev`;
      } else {
        deltaSpan.textContent = kpi.trendDirection || '';
      }

      meta.appendChild(sampleSpan);
      meta.appendChild(deltaSpan);
      card.appendChild(label);
      card.appendChild(value);
      card.appendChild(meta);
      kpiGrid.appendChild(card);
    });
  }

  // Render Volume Trends
  const trendsTbody = document.getElementById('volume-trends-tbody');
  clearElement(trendsTbody);
  if (trendsTbody && Array.isArray(dashboard.volumeTrendSeries)) {
    dashboard.volumeTrendSeries.forEach((pt) => {
      const tr = document.createElement('tr');
      [pt.bucketDate, pt.createdCount, pt.resolvedCount, pt.netBacklogDelta].forEach((val) => {
        const td = document.createElement('td');
        td.textContent = val !== undefined && val !== null ? String(val) : '0';
        tr.appendChild(td);
      });
      trendsTbody.appendChild(tr);
    });
  }

  // Render SLA & First-Response
  const slaDl = document.getElementById('sla-metrics-list');
  clearElement(slaDl);
  const sla = dashboard.slaAndResponse || {};
  appendDefinitionRow(slaDl, 'SLA Compliance Rate', sla.slaComplianceRatePercent !== null && sla.slaComplianceRatePercent !== undefined ? `${sla.slaComplianceRatePercent}%` : 'N/A (No Eligible Tickets)');
  appendDefinitionRow(slaDl, 'SLA Data Status', sla.slaDataStatus || 'UNAVAILABLE_NO_ELIGIBLE_RECORDS');
  appendDefinitionRow(slaDl, 'Eligible SLA Tickets', sla.slaEligibleCount ?? 0);
  appendDefinitionRow(slaDl, 'SLA Compliant Tickets', sla.slaCompliantCount ?? 0);
  appendDefinitionRow(slaDl, 'SLA Breached Tickets', sla.slaBreachedCount ?? 0);
  appendDefinitionRow(slaDl, 'Approaching SLA Warning', sla.slaApproachingWarningCount ?? 0);
  appendDefinitionRow(slaDl, 'Paused SLA Clocks', sla.slaPausedCount ?? 0);
  appendDefinitionRow(slaDl, 'Exempt / No SLA Policy', sla.slaExemptOrNoPolicyCount ?? 0);

  const respDl = document.getElementById('response-resolution-list');
  clearElement(respDl);
  appendDefinitionRow(respDl, 'Avg Human First-Response (min)', sla.avgFirstResponseMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'Median (P50) First-Response (min)', sla.medianFirstResponseMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'P90 First-Response (min)', sla.p90FirstResponseMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'Excluded Automated Acknowledgments', sla.excludedAutomatedAckCount ?? 0);
  appendDefinitionRow(respDl, 'Avg Resolution Time (min)', sla.avgResolutionMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'Median (P50) Resolution Time (min)', sla.medianResolutionMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'P90 Resolution Time (min)', sla.p90ResolutionMinutes ?? 'N/A');
  appendDefinitionRow(respDl, 'Quarantined Impossible Timestamps', sla.excludedImpossibleTimestampCount ?? 0);
  appendDefinitionRow(respDl, 'CSAT Positive Rate', sla.csatPositiveRatePercent !== null && sla.csatPositiveRatePercent !== undefined ? `${sla.csatPositiveRatePercent}%` : 'N/A');

  // Render 5-Bucket Backlog Aging
  const agingGrid = document.getElementById('backlog-aging-buckets');
  clearElement(agingGrid);
  const aging = dashboard.backlogAging || {};
  const bucketDefs = [
    { label: '< 4 Hours', count: aging.under4HoursCount ?? 0 },
    { label: '4 – 24 Hours', count: aging.hours4To24Count ?? 0 },
    { label: '1 – 3 Days', count: aging.days1To3Count ?? 0 },
    { label: '4 – 7 Days', count: aging.days4To7Count ?? 0 },
    { label: '> 7 Days', count: aging.over7DaysCount ?? 0 }
  ];
  if (agingGrid) {
    bucketDefs.forEach((b) => {
      const box = document.createElement('div');
      box.className = 'bi-aging-bucket';
      const strong = document.createElement('strong');
      strong.textContent = String(b.count);
      const span = document.createElement('span');
      span.textContent = b.label;
      box.appendChild(strong);
      box.appendChild(span);
      agingGrid.appendChild(box);
    });
  }

  // Queue Breakdown
  const queueTbody = document.getElementById('queue-breakdown-tbody');
  clearElement(queueTbody);
  if (queueTbody && Array.isArray(dashboard.queueAndDepartmentBreakdown)) {
    dashboard.queueAndDepartmentBreakdown.forEach((q) => {
      const tr = document.createElement('tr');
      [q.queueName, q.totalTickets, q.activeBacklog, q.resolvedTickets].forEach((val) => {
        const td = document.createElement('td');
        td.textContent = val !== undefined && val !== null ? String(val) : '0';
        tr.appendChild(td);
      });
      queueTbody.appendChild(tr);
    });
  }

  // Agent Workload
  const agentTbody = document.getElementById('agent-workload-tbody');
  clearElement(agentTbody);
  if (agentTbody && Array.isArray(dashboard.agentWorkloadBreakdown)) {
    dashboard.agentWorkloadBreakdown.forEach((a) => {
      const tr = document.createElement('tr');
      [a.agentName, a.assignedTotal, a.activeOpenLoad, a.resolvedCount].forEach((val) => {
        const td = document.createElement('td');
        td.textContent = val !== undefined && val !== null ? String(val) : '0';
        tr.appendChild(td);
      });
      agentTbody.appendChild(tr);
    });
  }

  // Cross-Module Effectiveness (137, 138, 139)
  const cm = dashboard.crossModuleEffectiveness || {};
  const m137Dl = document.getElementById('m137-effectiveness-list');
  clearElement(m137Dl);
  appendDefinitionRow(m137Dl, 'Troubleshooting Sessions', cm.totalTroubleshootingSessions ?? 0);
  appendDefinitionRow(m137Dl, 'Confirmed Self-Service Resolutions', cm.confirmedSelfServiceResolutions ?? 0);
  appendDefinitionRow(m137Dl, 'Escalated to Support Tickets', cm.escalatedToTicketCount ?? 0);
  appendDefinitionRow(m137Dl, 'Self-Service Resolution Rate', cm.selfServiceResolutionRatePercent !== null && cm.selfServiceResolutionRatePercent !== undefined ? `${cm.selfServiceResolutionRatePercent}%` : 'N/A');
  appendDefinitionRow(m137Dl, 'Overdue KB Article Reviews', cm.overdueArticleReviewCount ?? 0);

  const m138Dl = document.getElementById('m138-effectiveness-list');
  clearElement(m138Dl);
  appendDefinitionRow(m138Dl, 'Total Omnichannel Messages', cm.totalOmnichannelMessages ?? 0);
  appendDefinitionRow(m138Dl, 'Inbound / Outbound', `${cm.inboundMessages ?? 0} / ${cm.outboundMessages ?? 0}`);
  appendDefinitionRow(m138Dl, 'Outbound Delivery Success Rate', cm.outboundDeliverySuccessRatePercent !== null && cm.outboundDeliverySuccessRatePercent !== undefined ? `${cm.outboundDeliverySuccessRatePercent}%` : 'N/A');
  appendDefinitionRow(m138Dl, 'Ambiguous Timeout Reconciliations', cm.reconciliationRequiredCount ?? 0);
  appendDefinitionRow(m138Dl, 'Verified Channel Handoffs', cm.crossChannelHandoffCount ?? 0);

  const m139Dl = document.getElementById('m139-effectiveness-list');
  clearElement(m139Dl);
  appendDefinitionRow(m139Dl, 'Live Workflow Executions', cm.totalLiveAutomationExecutions ?? 0);
  appendDefinitionRow(m139Dl, 'Completed / Partial / Failed', `${cm.completedAutomationExecutions ?? 0} / ${cm.partialFailureExecutions ?? 0} / ${cm.failedAutomationExecutions ?? 0}`);
  appendDefinitionRow(m139Dl, 'Automation Success Rate', cm.automationSuccessRatePercent !== null && cm.automationSuccessRatePercent !== undefined ? `${cm.automationSuccessRatePercent}%` : 'N/A');
  appendDefinitionRow(m139Dl, 'Deduplicated Events Blocked', cm.deduplicatedEventCount ?? 0);
  appendDefinitionRow(m139Dl, 'Rule-Triggered SLA Escalations', cm.ruleTriggeredEscalationCount ?? 0);

  // Data Quality Summary
  const dqDl = document.getElementById('data-quality-list');
  clearElement(dqDl);
  const dq = dashboard.dataQualitySummary || {};
  appendDefinitionRow(dqDl, 'Deduplicated Ticket Cohort', dq.deduplicatedTicketCount ?? 0);
  appendDefinitionRow(dqDl, 'Excluded Impossible Timestamps', dq.excludedImpossibleTimestampCount ?? 0);
  appendDefinitionRow(dqDl, 'Excluded Automated Acknowledgments', dq.excludedAutomatedAckCount ?? 0);
  appendDefinitionRow(dqDl, 'Missing First-Response Count', dq.missingFirstResponseCount ?? 0);
  appendDefinitionRow(dqDl, 'Zero-Denominator Guard Active', dq.zeroDenominatorGuardActive ? 'YES' : 'NO');
}

function renderCatalogDictionary(catalog) {
  const dictTbody = document.getElementById('metric-dictionary-tbody');
  clearElement(dictTbody);
  if (!dictTbody || !catalog || !Array.isArray(catalog.metrics)) return;

  catalog.metrics.forEach((m) => {
    const tr = document.createElement('tr');
    [m.metricKey, m.numerator, m.denominator, m.timeBasis].forEach((val) => {
      const td = document.createElement('td');
      td.textContent = val || '';
      tr.appendChild(td);
    });
    dictTbody.appendChild(tr);
  });
}

function bindTabs() {
  const tabs = document.querySelectorAll('.bi-tab');
  const panels = document.querySelectorAll('.bi-tab-panel');
  tabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const targetId = tab.getAttribute('data-tab');
      tabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('active', active);
        t.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      panels.forEach((p) => {
        p.hidden = p.id !== targetId;
      });
    });
  });
}

async function loadInitialWorkspace() {
  try {
    setStatusBanner('Loading Support Analytics & BI Executive Dashboard...');
    const [catalog, dashboard] = await Promise.all([
      fetchBiCatalog(),
      fetchRoleSpecificDashboard(state.currentFilters)
    ]);
    state.catalog = catalog;
    renderCatalogDictionary(catalog);
    renderDashboard(dashboard);
    setStatusBanner('');
  } catch (err) {
    setStatusBanner(`Analytics load warning: ${err.message}`, true);
  }
}

function bindForms() {
  const filterForm = document.getElementById('bi-filter-form');
  if (filterForm) {
    filterForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      state.currentFilters = {
        dashboardRole: document.getElementById('filter-dashboard-role')?.value || 'COMPANY_OWNER_ADMIN',
        preset: document.getElementById('filter-preset')?.value || 'LAST_30_DAYS',
        startDate: document.getElementById('filter-start-date')?.value || '',
        endDate: document.getElementById('filter-end-date')?.value || '',
        timezone: document.getElementById('filter-timezone')?.value || 'UTC',
        priority: document.getElementById('filter-priority')?.value || '',
        channel: document.getElementById('filter-channel')?.value || '',
        comparePreviousPeriod: true
      };
      try {
        setStatusBanner('Refreshing role-scoped BI metrics...');
        const dashboard = await fetchRoleSpecificDashboard(state.currentFilters);
        renderDashboard(dashboard);
        setStatusBanner('');
      } catch (err) {
        setStatusBanner(`Filter error: ${err.message}`, true);
      }
    });
  }

  const exportForm = document.getElementById('bi-export-form');
  if (exportForm) {
    exportForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const reportType = document.getElementById('export-report-type')?.value || 'EXECUTIVE_SUMMARY';
      const exportFormat = document.getElementById('export-format')?.value || 'CSV';
      const idempotencyKey = document.getElementById('export-idempotency-key')?.value || `ABI-EXP-${Date.now()}`;
      const previewEl = document.getElementById('export-preview-output');

      try {
        const res = await createBiAnalyticsExport({
          idempotencyKey,
          dashboardRole: state.currentFilters.dashboardRole,
          reportType,
          exportFormat,
          filter: state.currentFilters
        });
        if (previewEl) {
          previewEl.textContent = res.content || `Export Job ${res.exportJobId} (${res.status}) — Rows: ${res.rowCount}`;
        }
      } catch (err) {
        if (previewEl) {
          previewEl.textContent = `Export failed: ${err.message}`;
        }
      }
    });
  }
}

if (typeof document !== 'undefined') {
  document.addEventListener('DOMContentLoaded', () => {
    bindTabs();
    bindForms();
    loadInitialWorkspace();
  });
}

