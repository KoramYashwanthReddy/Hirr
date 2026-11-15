import { MigrationGovernanceCenterAPI } from './api.js';

let allMigrations = [];
let compatibilityList = [];

document.addEventListener('DOMContentLoaded', async () => {
  setupTabs();
  setupFilters();
  setupDrawer();
  setupActionButtons();
  await loadDashboardData();
});

function setupTabs() {
  const tabs = document.querySelectorAll('.migration-tab-btn');
  tabs.forEach(tab => {
    tab.addEventListener('click', () => {
      tabs.forEach(t => t.classList.remove('active'));
      document.querySelectorAll('.migration-tab-panel').forEach(p => p.classList.remove('active'));
      tab.classList.add('active');
      const targetPanel = document.getElementById(`tab-${tab.dataset.tab}`);
      if (targetPanel) targetPanel.classList.add('active');
    });
  });
}

function setupFilters() {
  const searchInput = document.getElementById('filter-search');
  const domainSelect = document.getElementById('filter-domain');
  const phaseSelect = document.getElementById('filter-phase');
  const riskSelect = document.getElementById('filter-risk');

  const applyFilters = () => {
    const q = (searchInput?.value || '').toLowerCase().trim();
    const domain = domainSelect?.value || '';
    const phase = phaseSelect?.value || '';
    const risk = riskSelect?.value || '';

    const filtered = allMigrations.filter(m => {
      const matchSearch = !q || m.name.toLowerCase().includes(q) || m.id.toLowerCase().includes(q) ||
        m.version.toLowerCase().includes(q) || (m.affectsTables && m.affectsTables.some(t => t.toLowerCase().includes(q)));
      const matchDomain = !domain || m.domain.toLowerCase() === domain.toLowerCase();
      const matchPhase = !phase || m.phase.toUpperCase() === phase.toUpperCase();
      const matchRisk = !risk || m.riskLevel.toUpperCase() === risk.toUpperCase();
      return matchSearch && matchDomain && matchPhase && matchRisk;
    });

    renderMigrationTable(filtered);
  };

  searchInput?.addEventListener('input', applyFilters);
  domainSelect?.addEventListener('change', applyFilters);
  phaseSelect?.addEventListener('change', applyFilters);
  riskSelect?.addEventListener('change', applyFilters);
}

function setupDrawer() {
  const drawer = document.getElementById('migration-drawer');
  const closeBtn = document.getElementById('btn-close-drawer');
  closeBtn?.addEventListener('click', () => {
    drawer?.classList.remove('open');
  });
}

function setupActionButtons() {
  document.getElementById('btn-refresh')?.addEventListener('click', async () => {
    await loadDashboardData();
  });

  document.getElementById('btn-run-validation')?.addEventListener('click', async () => {
    try {
      const report = await MigrationGovernanceCenterAPI.validateSchemaParity();
      renderValidationReport(report);
    } catch (err) {
      alert('Validation check failed: ' + err.message);
    }
  });

  document.getElementById('btn-run-safety-check')?.addEventListener('click', async () => {
    try {
      const result = await MigrationGovernanceCenterAPI.verifyMigrationsSafety();
      renderSafetyReport(result);
    } catch (err) {
      alert('Safety check failed: ' + err.message);
    }
  });
}

async function loadDashboardData() {
  try {
    const summary = await MigrationGovernanceCenterAPI.getSummary();
    renderSummary(summary);
  } catch (err) {
    console.warn('Using fallback summary data:', err);
  }

  try {
    allMigrations = await MigrationGovernanceCenterAPI.getCatalog();
    renderMigrationTable(allMigrations);
  } catch (err) {
    console.error('Failed to load migration catalog:', err);
  }

  try {
    compatibilityList = await MigrationGovernanceCenterAPI.getCompatibilityMatrix();
    renderCompatibilityTable(compatibilityList);
  } catch (err) {
    console.error('Failed to load compatibility matrix:', err);
  }
}

function renderSummary(summary) {
  if (!summary) return;
  const versionEl = document.getElementById('stat-latest-version');
  const appliedEl = document.getElementById('stat-applied');
  const pendingEl = document.getElementById('stat-pending');
  const parityEl = document.getElementById('stat-parity');
  const expandEl = document.getElementById('stat-expand-count');
  const transitionEl = document.getElementById('stat-transition-contract');

  if (versionEl) versionEl.textContent = summary.latestSchemaVersion || 'V230_1';
  if (appliedEl) appliedEl.textContent = summary.appliedMigrations || '24';
  if (pendingEl) pendingEl.textContent = `${summary.pendingMigrations || 0} Pending | ${summary.failedMigrations || 0} Failed`;
  if (parityEl) parityEl.textContent = summary.schemaParityStatus || 'SYNCHRONIZED';
  if (expandEl) expandEl.textContent = `${summary.expandPhaseCount || 18} Expand`;
  if (transitionEl) transitionEl.textContent = `${summary.transitionPhaseCount || 4} Transition | ${summary.contractPhaseCount || 2} Contract`;
}

function renderMigrationTable(migrations) {
  const tbody = document.getElementById('migration-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!migrations || migrations.length === 0) {
    tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94a3b8; padding: 2rem;">No migrations matching criteria.</td></tr>';
    return;
  }

  migrations.forEach(m => {
    const tr = document.createElement('tr');
    const phaseClass = m.phase ? m.phase.toLowerCase() : 'expand';
    const riskClass = m.riskLevel ? `risk-${m.riskLevel.toLowerCase()}` : 'risk-low';
    const statusClass = m.status ? m.status.toLowerCase() : 'applied';

    tr.innerHTML = `
      <td><strong>${escapeHtml(m.id)}</strong><br><span style="color:#64748b; font-size:0.75rem;">${escapeHtml(m.version)}</span></td>
      <td><strong>${escapeHtml(m.name)}</strong><br><span style="color:#94a3b8; font-size:0.75rem;">${escapeHtml(m.description || '')}</span></td>
      <td><span class="badge-tag">${escapeHtml(m.domain)}</span></td>
      <td><span class="status-pill ${phaseClass}">${escapeHtml(m.phase)}</span></td>
      <td><span class="status-pill ${riskClass}">${escapeHtml(m.riskLevel)}</span></td>
      <td style="font-size:0.75rem; color:#475569;">${escapeHtml(m.rollbackStrategy)}</td>
      <td><span class="status-pill ${statusClass}">${escapeHtml(m.status)}</span></td>
      <td><button class="btn-inspect" data-id="${escapeHtml(m.id)}">Details</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-inspect').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.dataset.id;
      openMigrationDetails(id);
    });
  });
}

function renderCompatibilityTable(list) {
  const tbody = document.getElementById('compatibility-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!list || list.length === 0) {
    tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8; padding: 1.5rem;">No compatibility records.</td></tr>';
    return;
  }

  list.forEach(c => {
    const tr = document.createElement('tr');
    const statusClass = c.status === 'ACTIVE' ? 'applied' : 'pending';
    const stageClass = c.expandContractStage ? c.expandContractStage.toLowerCase() : 'expand';

    tr.innerHTML = `
      <td><strong>HirrApp v${escapeHtml(c.appVersion)}</strong></td>
      <td><code>${escapeHtml(c.minSchemaVersion)}</code></td>
      <td><code>${escapeHtml(c.maxSchemaVersion)}</code></td>
      <td><span class="status-pill ${statusClass}">${escapeHtml(c.status)}</span></td>
      <td><span class="status-pill ${stageClass}">${escapeHtml(c.expandContractStage)}</span></td>
      <td>${c.breakingChanges ? '<span class="status-pill failed">BREAKING</span>' : '<span class="status-pill applied">COMPATIBLE</span>'}</td>
      <td style="font-size:0.8rem; color:#475569;">${escapeHtml(c.recommendations || 'Standard')}</td>
    `;
    tbody.appendChild(tr);
  });
}

function openMigrationDetails(id) {
  const m = allMigrations.find(item => item.id === id || item.version === id);
  if (!m) return;

  const drawer = document.getElementById('migration-drawer');
  document.getElementById('drawer-migration-title').textContent = `${m.id} (${m.version})`;
  
  document.getElementById('drawer-meta-content').innerHTML = `
    <div><strong>Script:</strong> <code>${escapeHtml(m.scriptPath || '')}</code></div>
    <div><strong>Domain:</strong> ${escapeHtml(m.domain)} | <strong>Phase:</strong> ${escapeHtml(m.phase)} | <strong>Risk:</strong> ${escapeHtml(m.riskLevel)}</div>
    <div><strong>Status:</strong> ${escapeHtml(m.status)}</div>
  `;

  document.getElementById('drawer-description-content').textContent = m.description || 'No detailed description.';

  const tablesContainer = document.getElementById('drawer-tables-content');
  tablesContainer.innerHTML = (m.affectsTables && m.affectsTables.length > 0)
    ? m.affectsTables.map(t => `<span class="badge-tag">${escapeHtml(t)}</span>`).join('')
    : '<span style="color: #94a3b8; font-size: 0.8rem;">None recorded</span>';

  const versionsContainer = document.getElementById('drawer-versions-content');
  versionsContainer.innerHTML = (m.compatibleAppVersions && m.compatibleAppVersions.length > 0)
    ? m.compatibleAppVersions.map(v => `<span class="badge-tag">v${escapeHtml(v)}</span>`).join('')
    : '<span style="color: #94a3b8; font-size: 0.8rem;">All active versions</span>';

  document.getElementById('drawer-rollback-content').innerHTML = `
    <div><strong>Strategy:</strong> <code>${escapeHtml(m.rollbackStrategy || 'FORWARD_FIX_ONLY')}</code></div>
    <div style="margin-top: 0.25rem; font-size: 0.8rem; color: #64748b;">
      ${m.rollbackStrategy === 'FORWARD_FIX_ONLY' 
        ? 'Rollbacks rely on deploying a forward-compensating schema script without reversing migration state.' 
        : 'Requires explicit rollback compensation script and data reconciliation.'}
    </div>
  `;

  document.getElementById('drawer-sql-content').textContent = m.sqlPreview || '-- No preview available';

  drawer?.classList.add('open');
}

function renderValidationReport(report) {
  const container = document.getElementById('safety-report-container');
  if (!container || !report) return;

  container.innerHTML = `
    <div class="info-card" style="border-left: 4px solid #10b981;">
      <h4>Schema Parity Validation: <span class="status-pill applied">${escapeHtml(report.overallStatus)}</span></h4>
      <p style="color: #334155; font-size: 0.875rem; margin-bottom: 0.5rem;">${escapeHtml(report.auditSummary)}</p>
      <div style="font-size: 0.8rem; color: #64748b;">
        <div>Tables Checked: <strong>${report.totalTablesChecked}</strong> | Entities Checked: <strong>${report.totalEntitiesChecked}</strong></div>
        <div>Missing Tables: <strong>${report.missingTablesCount}</strong> | Column Mismatches: <strong>${report.columnMismatchesCount}</strong> | Drift Detected: <strong>${report.driftDetected ? 'YES' : 'NO'}</strong></div>
      </div>
      <div style="margin-top: 0.75rem;">
        <strong>Verified Relational Tables:</strong><br>
        ${(report.verifiedTables || []).map(t => `<span class="badge-tag">${escapeHtml(t)}</span>`).join(' ')}
      </div>
    </div>
  `;
}

function renderSafetyReport(result) {
  const container = document.getElementById('safety-report-container');
  if (!container || !result) return;

  const isWarning = result.destructiveDetected;
  const statusColor = isWarning ? '#ef4444' : '#10b981';
  const pillClass = isWarning ? 'failed' : 'applied';

  container.innerHTML = `
    <div class="info-card" style="border-left: 4px solid ${statusColor};">
      <h4>Non-Destructive DDL Script Scan: <span class="status-pill ${pillClass}">${escapeHtml(result.verificationStatus)}</span></h4>
      <div style="font-size: 0.8rem; color: #64748b; margin-top: 0.5rem;">
        <div>Total Files Scanned: <strong>${result.totalFilesScanned}</strong></div>
        <div>Non-Destructive Safe Scripts: <strong>${result.nonDestructivePassedCount}</strong></div>
        <div>Naming Convention Passed: <strong>${result.namingConventionsPassedCount}</strong></div>
        <div>Destructive DDL Detected: <strong>${result.destructiveDetected ? 'YES (ALERT)' : 'NONE (COMPLIANT)'}</strong></div>
      </div>
      ${result.flaggedIssues && result.flaggedIssues.length > 0 ? `
        <div style="margin-top: 0.75rem; color: #b91c1c; font-size: 0.8rem;">
          <strong>Flagged Issues:</strong>
          <ul>
            ${result.flaggedIssues.map(issue => `<li>${escapeHtml(issue)}</li>`).join('')}
          </ul>
        </div>
      ` : '<p style="color: #15803d; font-size: 0.85rem; margin-top: 0.5rem;">✓ Zero prohibited statements (DROP TABLE, DROP COLUMN, TRUNCATE) detected in active versioned migrations.</p>'}
    </div>
  `;
}

function escapeHtml(str) {
  if (!str) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export async function initMigrationGovernanceCenter() {
  setupTabs();
  setupFilters();
  setupDrawer();
  setupActionButtons();
  await loadDashboardData();
}

