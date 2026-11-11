/**
 * Module 27: Fraud Rule Versioning, Risk Threshold Calibration & Monitoring Interactive Logic
 */

import { governanceApi } from './governance.api.js';

let activeRule = null;
let currentCompanyId = null;
let currentRules = [];

// Initialize on DOM load if running in browser
if (typeof window !== 'undefined' && typeof document !== 'undefined') {
  document.addEventListener('DOMContentLoaded', () => {
    initApp();
  });
}

export function initApp() {
  const companyInput = document.getElementById('input-company-id');
  currentCompanyId = companyInput && companyInput.value ? parseInt(companyInput.value, 10) : null;

  bindEventListeners();
  loadMetrics();
  loadRules();
  loadEffectiveness();
  loadMonitoringEvents();
}

export function bindEventListeners() {
  // Refresh & Filters
  const btnRefresh = document.getElementById('btn-refresh');
  if (btnRefresh) {
    btnRefresh.addEventListener('click', () => {
      loadMetrics();
      loadRules();
      loadEffectiveness();
      loadMonitoringEvents();
    });
  }

  const btnApplyFilters = document.getElementById('btn-apply-filters');
  if (btnApplyFilters) {
    btnApplyFilters.addEventListener('click', () => {
      const companyInput = document.getElementById('input-company-id');
      currentCompanyId = companyInput && companyInput.value ? parseInt(companyInput.value, 10) : null;
      loadMetrics();
      loadRules();
      loadEffectiveness();
      loadMonitoringEvents();
    });
  }

  // Tabs
  const tabBtns = document.querySelectorAll('.gov-tab, .tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      const tabTarget = btn.getAttribute('data-tab');
      switchTab(tabTarget);
    });
  });

  // Drawer
  const btnCloseDrawer = document.getElementById('btn-close-drawer');
  const drawerBackdrop = document.getElementById('drawer-backdrop');
  if (btnCloseDrawer) btnCloseDrawer.addEventListener('click', closeDrawer);
  if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

  // New Rule Modal
  const btnNewRule = document.getElementById('btn-new-rule');
  const modalCreateRule = document.getElementById('modal-create-rule');
  const btnCancelCreateRule = document.getElementById('btn-cancel-create-rule');
  const formCreateRule = document.getElementById('form-create-rule');

  if (btnNewRule && modalCreateRule) {
    btnNewRule.addEventListener('click', () => modalCreateRule.showModal());
  }
  if (btnCancelCreateRule && modalCreateRule) {
    btnCancelCreateRule.addEventListener('click', () => modalCreateRule.close());
  }
  if (formCreateRule) {
    formCreateRule.addEventListener('submit', handleCreateRule);
  }

  // New Version Modal
  const btnNewVersion = document.getElementById('btn-new-version');
  const modalNewVersion = document.getElementById('modal-new-version');
  const btnCancelNewVersion = document.getElementById('btn-cancel-new-version');
  const formNewVersion = document.getElementById('form-new-version');

  if (btnNewVersion && modalNewVersion) {
    btnNewVersion.addEventListener('click', () => {
      if (!activeRule) {
        alert('Please select a rule first.');
        return;
      }
      modalNewVersion.showModal();
    });
  }
  if (btnCancelNewVersion && modalNewVersion) {
    btnCancelNewVersion.addEventListener('click', () => modalNewVersion.close());
  }
  if (formNewVersion) {
    formNewVersion.addEventListener('submit', handleCreateNewVersion);
  }

  // Validation Modal
  const btnValidateVersion = document.getElementById('btn-validate-version');
  const modalValidate = document.getElementById('modal-validate');
  const btnCancelValidate = document.getElementById('btn-cancel-validate');
  const formValidate = document.getElementById('form-validate');

  if (btnValidateVersion && modalValidate) {
    btnValidateVersion.addEventListener('click', () => {
      if (!activeRule) {
        alert('Please select a rule first.');
        return;
      }
      modalValidate.showModal();
    });
  }
  if (btnCancelValidate && modalValidate) {
    btnCancelValidate.addEventListener('click', () => modalValidate.close());
  }
  if (formValidate) {
    formValidate.addEventListener('submit', handleRunValidation);
  }

  // Rollback Modal
  const btnRollback = document.getElementById('btn-rollback');
  const modalRollback = document.getElementById('modal-rollback');
  const btnCancelRollback = document.getElementById('btn-cancel-rollback');
  const formRollback = document.getElementById('form-rollback');

  if (btnRollback && modalRollback) {
    btnRollback.addEventListener('click', () => {
      if (!activeRule) {
        alert('Please select a rule first.');
        return;
      }
      modalRollback.showModal();
    });
  }
  if (btnCancelRollback && modalRollback) {
    btnCancelRollback.addEventListener('click', () => modalRollback.close());
  }
  if (formRollback) {
    formRollback.addEventListener('submit', handleRollback);
  }

  // Calibration Form
  const formCalibrate = document.getElementById('form-calibrate');
  if (formCalibrate) {
    formCalibrate.addEventListener('submit', handleCalibrateThreshold);
  }
}

// =============================================================================
// TAB SWITCHING
// =============================================================================

export function switchTab(tabId) {
  const tabs = document.querySelectorAll('.gov-tab, .tab-btn');
  const contents = document.querySelectorAll('.gov-tab-content, .tab-content');

  tabs.forEach(t => {
    if (t.getAttribute('data-tab') === tabId) {
      t.classList.add('active');
    } else {
      t.classList.remove('active');
    }
  });

  const normalizedId = tabId.startsWith('tab-') ? tabId : `tab-${tabId}`;

  contents.forEach(c => {
    if (c.id === normalizedId || c.id === tabId) {
      c.classList.add('active');
    } else {
      c.classList.remove('active');
    }
  });

  if (normalizedId === 'tab-effectiveness') {
    loadEffectiveness();
  } else if (normalizedId === 'tab-monitoring') {
    loadMonitoringEvents();
  }
}

// =============================================================================
// METRICS & KPIS
// =============================================================================

export async function loadMetrics() {
  try {
    const metrics = await governanceApi.getMetrics(currentCompanyId);
    if (!metrics) return;

    setElemText('kpi-total-rules', metrics.totalRules ?? 0);
    setElemText('kpi-active-rules', metrics.activeRules ?? 0);
    const fpPct = metrics.overallFalsePositiveRate != null ? (metrics.overallFalsePositiveRate * 100).toFixed(1) + '%' : '0.0%';
    setElemText('kpi-avg-fp-rate', fpPct);
    setElemText('kpi-total-calibrations', metrics.totalCalibrationsRun ?? 0);
  } catch (err) {
    console.error('Failed to load metrics:', err);
  }
}

// =============================================================================
// RULES REGISTRY
// =============================================================================

export async function loadRules() {
  const tbody = document.getElementById('tbody-rules');
  if (!tbody) return;

  tbody.innerHTML = '<tr><td colspan="7" class="text-center py-4 text-muted">Loading governed rules...</td></tr>';

  try {
    const category = document.getElementById('filter-category')?.value || null;
    const status = document.getElementById('filter-status')?.value || null;

    const rules = await governanceApi.listRules(currentCompanyId, category, status);
    currentRules = rules || [];

    if (currentRules.length === 0) {
      tbody.innerHTML = '<tr><td colspan="7" class="text-center py-4 text-muted">No fraud rules found matching criteria.</td></tr>';
      return;
    }

    tbody.innerHTML = currentRules.map(rule => {
      const activeVer = rule.activeVersionNumber ? `v${rule.activeVersionNumber}` : 'None';
      const badgeClass = getStatusBadgeClass(rule.status);
      const isPlatform = rule.companyId == null ? '<span class="badge badge-platform">Platform</span>' : `<span class="badge badge-tenant">Tenant #${rule.companyId}</span>`;

      return `
        <tr data-rule-id="${rule.id}" data-rule-code="${rule.ruleCode}">
          <td><strong>${escapeHtml(rule.ruleCode)}</strong></td>
          <td>
            <div class="fw-500">${escapeHtml(rule.displayName)}</div>
            <div class="text-muted fs-xs">${escapeHtml(rule.description || '')}</div>
          </td>
          <td><span class="badge badge-category">${escapeHtml(rule.category)}</span></td>
          <td><span class="badge ${badgeClass}">${escapeHtml(rule.status)}</span></td>
          <td><span class="badge badge-version">${activeVer}</span></td>
          <td>${isPlatform}</td>
          <td>
            <button class="btn btn-xs btn-outline btn-view-rule" data-rule-code="${escapeHtml(rule.ruleCode)}">Manage</button>
          </td>
        </tr>
      `;
    }).join('');

    // Bind row action buttons
    tbody.querySelectorAll('.btn-view-rule').forEach(btn => {
      btn.addEventListener('click', (e) => {
        const code = btn.getAttribute('data-rule-code');
        openRuleDrawer(code);
      });
    });

  } catch (err) {
    console.error('Failed to load rules:', err);
    tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger">Error loading rules: ${escapeHtml(err.message)}</td></tr>`;
  }
}

// =============================================================================
// RULE DETAILS DRAWER
// =============================================================================

export async function openRuleDrawer(ruleCode) {
  const drawer = document.getElementById('rule-drawer');
  const backdrop = document.getElementById('drawer-backdrop');
  if (!drawer || !backdrop) return;

  drawer.classList.add('open');
  backdrop.classList.add('open');

  setElemText('drawer-rule-code', ruleCode);
  setElemText('drawer-rule-title', 'Loading...');
  setElemText('drawer-rule-description', '');

  try {
    const rule = await governanceApi.getRuleByCode(ruleCode, currentCompanyId);
    activeRule = rule;

    setElemText('drawer-rule-title', rule.displayName);
    setElemText('drawer-rule-description', rule.description || 'No description');
    setElemText('drawer-rule-category', rule.category);
    setElemText('drawer-rule-status', rule.status);
    setElemText('drawer-active-version', rule.activeVersionNumber ? `v${rule.activeVersionNumber}` : 'None');

    renderRuleVersions(rule.versions || []);
    renderRuleActivations(rule.activations || []);

  } catch (err) {
    console.error('Failed to open rule drawer:', err);
    setElemText('drawer-rule-title', 'Failed to load details');
  }
}

export function closeDrawer() {
  const drawer = document.getElementById('rule-drawer');
  const backdrop = document.getElementById('drawer-backdrop');
  if (drawer) drawer.classList.remove('open');
  if (backdrop) backdrop.classList.remove('open');
  activeRule = null;
}

export function renderRuleVersions(versions) {
  const container = document.getElementById('drawer-versions-list');
  if (!container) return;

  if (!versions || versions.length === 0) {
    container.innerHTML = '<div class="text-muted text-center py-3">No versions registered yet.</div>';
    return;
  }

  container.innerHTML = versions.map(v => {
    const isAct = v.status === 'ACTIVE' ? '<span class="badge badge-success">ACTIVE</span>' : '';
    const statusBadge = getStatusBadgeClass(v.status);
    const author = v.authorUserId ? `Author #${v.authorUserId}` : 'System';

    return `
      <div class="version-card p-3 border rounded mb-2">
        <div class="d-flex justify-between align-center mb-1">
          <div>
            <strong>v${v.versionNumber}</strong> ${isAct}
            <span class="badge ${statusBadge} ml-1">${escapeHtml(v.status)}</span>
          </div>
          <div class="fs-xs text-muted">${formatDate(v.createdAt)} by ${author}</div>
        </div>
        <div class="fs-sm text-secondary mb-2">${escapeHtml(v.changeSummary || 'No change notes')}</div>
        <div class="fs-xs mb-2">
          <strong>Config Snapshot:</strong>
          <pre class="code-box p-2 bg-light rounded mt-1">${escapeHtml(v.configPayload || '{}')}</pre>
        </div>
        <div class="d-flex gap-2">
          ${v.status === 'DRAFT' ? `<button class="btn btn-xs btn-outline btn-submit-version" data-version-id="${v.id}">Submit for Review</button>` : ''}
          ${v.status === 'VALIDATION_PENDING' ? `<button class="btn btn-xs btn-primary btn-approve-version" data-version-id="${v.id}">Approve</button>` : ''}
          ${v.status === 'APPROVED' ? `<button class="btn btn-xs btn-success btn-activate-version" data-version-id="${v.id}">Activate</button>` : ''}
        </div>
      </div>
    `;
  }).join('');

  // Bind actions
  container.querySelectorAll('.btn-submit-version').forEach(b => {
    b.addEventListener('click', () => handleSubmitForReview(b.getAttribute('data-version-id')));
  });
  container.querySelectorAll('.btn-approve-version').forEach(b => {
    b.addEventListener('click', () => handleApproveVersion(b.getAttribute('data-version-id')));
  });
  container.querySelectorAll('.btn-activate-version').forEach(b => {
    b.addEventListener('click', () => handleActivateVersion(b.getAttribute('data-version-id')));
  });
}

export function renderRuleActivations(activations) {
  const container = document.getElementById('drawer-activations-list');
  if (!container) return;

  if (!activations || activations.length === 0) {
    container.innerHTML = '<div class="text-muted text-center py-2">No activation history.</div>';
    return;
  }

  container.innerHTML = activations.map(a => {
    const actTypeBadge = a.activationType === 'ROLLBACK' ? 'badge-danger' : 'badge-primary';
    const actor = a.activatedByUserId ? `User #${a.activatedByUserId}` : 'System';

    return `
      <div class="activation-record p-2 border-bottom fs-xs">
        <div class="d-flex justify-between">
          <span><span class="badge ${actTypeBadge}">${escapeHtml(a.activationType)}</span> v${a.targetVersionNumber}</span>
          <span class="text-muted">${formatDate(a.activatedAt)}</span>
        </div>
        <div class="text-muted mt-1">By: ${actor} | Reason: ${escapeHtml(a.reason || 'Standard operational rollout')}</div>
      </div>
    `;
  }).join('');
}

// =============================================================================
// RULE ACTIONS & HANDLERS
// =============================================================================

export async function handleCreateRule(e) {
  e.preventDefault();
  const form = e.target;
  const payload = {
    ruleCode: form.ruleCode.value.trim().toUpperCase(),
    displayName: form.displayName.value.trim(),
    description: form.description.value.trim(),
    category: form.category.value,
    companyId: currentCompanyId,
    initialConfigJson: form.initialConfig.value.trim(),
    changeSummary: 'Initial canonical registration'
  };

  try {
    await governanceApi.createRule(payload, currentCompanyId);
    alert('Rule registered successfully!');
    document.getElementById('modal-create-rule').close();
    form.reset();
    loadRules();
    loadMetrics();
  } catch (err) {
    alert('Failed to register rule: ' + err.message);
  }
}

export async function handleCreateNewVersion(e) {
  e.preventDefault();
  if (!activeRule) return;

  const form = e.target;
  const payload = {
    configPayload: form.configPayload.value.trim(),
    changeSummary: form.changeSummary.value.trim()
  };

  try {
    await governanceApi.createDraftVersion(activeRule.id, payload, currentCompanyId);
    alert('Draft version created successfully!');
    document.getElementById('modal-new-version').close();
    form.reset();
    openRuleDrawer(activeRule.ruleCode);
    loadRules();
  } catch (err) {
    alert('Failed to create version: ' + err.message);
  }
}

export async function handleSubmitForReview(versionId) {
  try {
    await governanceApi.submitForReview(versionId, currentCompanyId);
    alert('Version submitted for review!');
    openRuleDrawer(activeRule.ruleCode);
  } catch (err) {
    alert('Failed to submit version: ' + err.message);
  }
}

export async function handleApproveVersion(versionId) {
  const notes = prompt('Enter approval verification notes (Separation of duties will be validated):', 'Verified compliance and test pass');
  if (notes === null) return;

  try {
    await governanceApi.approveVersion(versionId, { notes }, currentCompanyId);
    alert('Version approved successfully!');
    openRuleDrawer(activeRule.ruleCode);
  } catch (err) {
    alert('Approval rejected: ' + err.message);
  }
}

export async function handleActivateVersion(versionId) {
  const reason = prompt('Enter activation reason:', 'Promoting approved configuration to active production');
  if (reason === null) return;

  try {
    await governanceApi.activateVersion(versionId, { reason }, currentCompanyId);
    alert('Version activated successfully! Previous active version has been cleanly retired.');
    openRuleDrawer(activeRule.ruleCode);
    loadRules();
    loadMetrics();
  } catch (err) {
    alert('Activation failed: ' + err.message);
  }
}

export async function handleRunValidation(e) {
  e.preventDefault();
  if (!activeRule) return;

  const form = e.target;
  const vNum = parseInt(form.versionNumber.value, 10);
  const vType = form.validationType.value;

  const ver = activeRule.versions?.find(v => v.versionNumber === vNum);
  if (!ver) {
    alert(`Version v${vNum} not found on rule.`);
    return;
  }

  try {
    const res = await governanceApi.validateVersion(ver.id, {
      validationType: vType,
      sampleSize: 100
    }, currentCompanyId);

    const outDiv = document.getElementById('validation-results-output');
    if (outDiv) {
      outDiv.innerHTML = `
        <div class="alert ${res.passed ? 'alert-success' : 'alert-danger'} mb-2">
          <strong>Validation ${res.status}:</strong> ${res.passed ? 'All rule checks passed!' : 'Validation failed with errors'}
        </div>
        <div class="fs-xs">
          <strong>Syntactic / Schema Check:</strong> ${res.schemaValid ? 'Passed' : 'Failed'}<br/>
          <strong>Dry Run Samples:</strong> ${res.dryRunSampleCount} (Triggers: ${res.dryRunTriggerCount})<br/>
          <strong>Details:</strong>
          <pre class="code-box p-2 bg-light rounded mt-1">${escapeHtml(res.outputMessage || 'No diagnostic output')}</pre>
        </div>
      `;
    }
  } catch (err) {
    alert('Validation run failed: ' + err.message);
  }
}

export async function handleRollback(e) {
  e.preventDefault();
  if (!activeRule) return;

  const form = e.target;
  const targetVer = parseInt(form.targetVersionNumber.value, 10);
  const reason = form.reason.value.trim();

  try {
    await governanceApi.rollbackRule(activeRule.id, {
      targetVersionNumber: targetVer,
      reason: reason
    }, currentCompanyId);

    alert(`Rule ${activeRule.ruleCode} rolled back to v${targetVer} successfully!`);
    document.getElementById('modal-rollback').close();
    form.reset();
    openRuleDrawer(activeRule.ruleCode);
    loadRules();
    loadMetrics();
  } catch (err) {
    alert('Rollback failed: ' + err.message);
  }
}

// =============================================================================
// THRESHOLD CALIBRATION WORKSPACE
// =============================================================================

export async function handleCalibrateThreshold(e) {
  e.preventDefault();
  const form = e.target;
  const outputDiv = document.getElementById('calibration-results');
  if (!outputDiv) return;

  outputDiv.innerHTML = '<div class="text-center py-4 text-muted">Running threshold calibration simulation...</div>';

  const payload = {
    ruleCode: form.ruleCode.value.trim().toUpperCase(),
    baselineThreshold: parseFloat(form.baselineThreshold.value),
    candidateThreshold: parseFloat(form.candidateThreshold.value),
    lookbackDays: parseInt(form.lookbackDays.value, 10)
  };

  try {
    const res = await governanceApi.runCalibration(payload, currentCompanyId);

    const warnBanner = res.sampleSizeWarning
      ? `<div class="alert alert-warning mb-3">
          <strong>Quality Guardrail:</strong> ${escapeHtml(res.sampleSizeWarning)}
        </div>`
      : '';

    outputDiv.innerHTML = `
      ${warnBanner}
      <div class="card p-3 mb-3 border">
        <h4 class="mb-2">Calibration Simulation Results for ${escapeHtml(res.ruleCode)}</h4>
        <div class="grid grid-4 gap-3 mb-3">
          <div class="stat-box p-2 bg-light rounded">
            <div class="fs-xs text-muted">Baseline Threshold</div>
            <div class="fs-xl fw-bold">${res.baselineThreshold}</div>
          </div>
          <div class="stat-box p-2 bg-light rounded">
            <div class="fs-xs text-muted">Candidate Threshold</div>
            <div class="fs-xl fw-bold text-primary">${res.candidateThreshold}</div>
          </div>
          <div class="stat-box p-2 bg-light rounded">
            <div class="fs-xs text-muted">Reviewed Cases Evaluated</div>
            <div class="fs-xl fw-bold">${res.historicalCasesEvaluated}</div>
          </div>
          <div class="stat-box p-2 bg-light rounded">
            <div class="fs-xs text-muted">Sample Reliable?</div>
            <div class="fs-xl fw-bold ${res.statisticallyReliable ? 'text-success' : 'text-danger'}">
              ${res.statisticallyReliable ? 'YES' : 'LOW SAMPLE'}
            </div>
          </div>
        </div>

        <div class="grid grid-2 gap-3 mb-3">
          <div class="p-3 border rounded">
            <h5>Baseline Performance</h5>
            <div class="fs-sm text-secondary">Estimated Triggers: <strong>${res.baselineEstimatedTriggers}</strong></div>
            <div class="fs-sm text-secondary">False-Positive Rate: <strong>${(res.baselineFpRate * 100).toFixed(1)}%</strong></div>
          </div>
          <div class="p-3 border rounded">
            <h5>Candidate Performance</h5>
            <div class="fs-sm text-secondary">Estimated Triggers: <strong>${res.candidateEstimatedTriggers}</strong></div>
            <div class="fs-sm text-secondary">Projected False-Positive Rate: <strong>${(res.candidateProjectedFpRate * 100).toFixed(1)}%</strong></div>
          </div>
        </div>

        <div class="p-3 bg-light rounded">
          <strong>Architectural Assessment & Projected Impact:</strong>
          <div class="fs-sm mt-1">${escapeHtml(res.projectedImpactNotes || 'None')}</div>
        </div>
      </div>
    `;
    loadMetrics();
  } catch (err) {
    outputDiv.innerHTML = `<div class="alert alert-danger">Calibration simulation error: ${escapeHtml(err.message)}</div>`;
  }
}

// =============================================================================
// DETECTION EFFECTIVENESS ANALYTICS
// =============================================================================

export async function loadEffectiveness() {
  const container = document.getElementById('effectiveness-container');
  if (!container) return;

  try {
    const eff = await governanceApi.getEffectiveness(currentCompanyId, 30);
    if (!eff) return;

    const warnBanner = eff.sampleSizeWarning
      ? `<div class="alert alert-warning mb-3">
          <strong>Sample Size Quality Guardrail:</strong> ${escapeHtml(eff.sampleSizeWarning)}
        </div>`
      : '';

    container.innerHTML = `
      ${warnBanner}
      <div class="grid grid-4 gap-3 mb-4">
        <div class="card p-3 border">
          <div class="fs-xs text-muted">Reviewed Investigations</div>
          <div class="fs-2xl fw-bold">${eff.totalReviewedCases}</div>
          <div class="fs-xs text-muted mt-1">Over past 30 days</div>
        </div>
        <div class="card p-3 border">
          <div class="fs-xs text-muted">False-Positive Rate</div>
          <div class="fs-2xl fw-bold text-danger">${(eff.overallFalsePositiveRate * 100).toFixed(1)}%</div>
          <div class="fs-xs text-muted mt-1">Confirmed benign decisions</div>
        </div>
        <div class="card p-3 border">
          <div class="fs-xs text-muted">Confirmed Violation Rate</div>
          <div class="fs-2xl fw-bold text-success">${(eff.confirmedViolationRate * 100).toFixed(1)}%</div>
          <div class="fs-xs text-muted mt-1">Confirmed fraud enforcement</div>
        </div>
        <div class="card p-3 border">
          <div class="fs-xs text-muted">Investigation Backlog</div>
          <div class="fs-2xl fw-bold text-warning">${eff.investigationBacklogCount}</div>
          <div class="fs-xs text-muted mt-1">Cases currently pending</div>
        </div>
      </div>

      <div class="card p-3 border">
        <h4 class="mb-3">Effectiveness by Detection Rule</h4>
        <div class="table-responsive">
          <table class="table table-bordered">
            <thead>
              <tr>
                <th>Rule Code</th>
                <th>Category</th>
                <th>Triggers</th>
                <th>False Positives</th>
                <th>FP Rate</th>
                <th>Confirmed Fraud</th>
                <th>Violation Rate</th>
              </tr>
            </thead>
            <tbody>
              ${(eff.ruleMetrics || []).map(rm => `
                <tr>
                  <td><strong>${escapeHtml(rm.ruleCode)}</strong></td>
                  <td>${escapeHtml(rm.category)}</td>
                  <td>${rm.triggerCount}</td>
                  <td>${rm.falsePositiveCount}</td>
                  <td>${(rm.falsePositiveRate * 100).toFixed(1)}%</td>
                  <td>${rm.confirmedFraudCount}</td>
                  <td>${(rm.confirmedFraudRate * 100).toFixed(1)}%</td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;
  } catch (err) {
    console.error('Failed to load effectiveness analytics:', err);
  }
}

// =============================================================================
// DEGRADATION MONITORING EVENTS
// =============================================================================

export async function loadMonitoringEvents() {
  const tbody = document.getElementById('tbody-monitoring-events');
  if (!tbody) return;

  try {
    const events = await governanceApi.listMonitoringEvents(currentCompanyId, 50);
    if (!events || events.length === 0) {
      tbody.innerHTML = '<tr><td colspan="5" class="text-center py-4 text-muted">No degradation or monitoring events detected. All systems operating within baseline parameters.</td></tr>';
      return;
    }

    tbody.innerHTML = events.map(ev => {
      const isAnom = ev.isAnomaly ? '<span class="badge badge-danger">ANOMALY</span>' : '<span class="badge badge-secondary">NORMAL</span>';
      return `
        <tr>
          <td>${formatDate(ev.createdAt)}</td>
          <td><span class="badge badge-primary">${escapeHtml(ev.eventType)}</span></td>
          <td>${escapeHtml(ev.ruleCode || 'SYSTEM-WIDE')}</td>
          <td>${isAnom}</td>
          <td>
            <div>${escapeHtml(ev.details || '')}</div>
            <div class="fs-xs text-muted">Baseline: ${ev.baselineMetricValue ?? 'N/A'} | Observed: ${ev.observedMetricValue ?? 'N/A'}</div>
          </td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('Failed to load monitoring events:', err);
  }
}

// =============================================================================
// UTILITY FUNCTIONS
// =============================================================================

function setElemText(id, text) {
  const el = document.getElementById(id);
  if (el) el.textContent = text;
}

function formatDate(isoStr) {
  if (!isoStr) return 'N/A';
  try {
    const d = new Date(isoStr);
    return d.toLocaleString('en-US', {
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  } catch (e) {
    return isoStr;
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

function getStatusBadgeClass(status) {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED':
      return 'badge-success';
    case 'DRAFT':
    case 'VALIDATION_PENDING':
      return 'badge-warning';
    case 'RETIRED':
    case 'SUSPENDED':
      return 'badge-secondary';
    case 'REJECTED':
    case 'ROLLED_BACK':
      return 'badge-danger';
    default:
      return 'badge-light';
  }
}
