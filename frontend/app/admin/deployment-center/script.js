import { DeploymentManagementCenterAPI } from './api.js';

let unitsData = [];
let summaryData = null;
let infraData = [];
let envsData = [];
let validationData = null;

export async function initDeploymentCenter() {
  bindTabs();
  bindDrawerEvents();
  await loadAllDeploymentData();
}

function bindTabs() {
  const tabBtns = document.querySelectorAll('.deployment-tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      tabBtns.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.deployment-tab-panel').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.getAttribute('data-tab'));
      if (target) target.classList.add('active');
    });
  });

  const refreshBtn = document.getElementById('btn-refresh-deployment');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', async () => {
      refreshBtn.textContent = 'Refreshing...';
      refreshBtn.disabled = true;
      await loadAllDeploymentData();
      refreshBtn.textContent = 'Refresh Baseline';
      refreshBtn.disabled = false;
    });
  }
}

function bindDrawerEvents() {
  const overlay = document.getElementById('deploy-drawer-overlay');
  const drawer = document.getElementById('deploy-drawer');
  const closeBtn = document.getElementById('btn-close-deploy-drawer');

  const closeDrawer = () => {
    if (overlay) overlay.classList.remove('open');
    if (drawer) drawer.classList.remove('open');
  };

  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (overlay) overlay.addEventListener('click', closeDrawer);
}

async function loadAllDeploymentData() {
  try {
    const [summary, units, infra, envs, validation] = await Promise.all([
      DeploymentManagementCenterAPI.getSummary().catch(() => null),
      DeploymentManagementCenterAPI.getAllDeployableUnits().catch(() => []),
      DeploymentManagementCenterAPI.getInfrastructureDependencies().catch(() => []),
      DeploymentManagementCenterAPI.getEnvironments().catch(() => []),
      DeploymentManagementCenterAPI.validateDeploymentConfiguration().catch(() => null)
    ]);

    summaryData = summary;
    unitsData = units;
    infraData = infra;
    envsData = envs;
    validationData = validation;

    renderOverview();
    renderUnitsTable();
    renderInfraTable();
    renderEnvsTable();
    renderValidationReport();
  } catch (err) {
    console.error('Failed to load deployment data:', err);
  }
}

function renderOverview() {
  if (!summaryData) return;

  const stratEl = document.getElementById('summary-strategy');
  const unitsCountEl = document.getElementById('summary-units-count');
  const infraCountEl = document.getElementById('summary-infra-count');
  const envsCountEl = document.getElementById('summary-envs-count');
  const rationaleEl = document.getElementById('summary-rationale');
  const safeguardsContainer = document.getElementById('summary-safeguards-container');

  if (stratEl) stratEl.textContent = summaryData.selectedStrategy || 'Containerized Modular Monolith';
  if (unitsCountEl) unitsCountEl.textContent = summaryData.totalDeployableUnits || '0';
  if (infraCountEl) infraCountEl.textContent = summaryData.totalBackingServices || '0';
  if (envsCountEl) envsCountEl.textContent = summaryData.configuredEnvironments || '0';
  if (rationaleEl) rationaleEl.textContent = summaryData.rationale || 'Modular Monolith baseline deployment.';

  if (safeguardsContainer && summaryData.securitySafeguards) {
    safeguardsContainer.innerHTML = '';
    summaryData.securitySafeguards.forEach(sg => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${sg}</span>`;
      safeguardsContainer.appendChild(item);
    });
  }
}

function renderUnitsTable() {
  const tbody = document.getElementById('units-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  unitsData.forEach(unit => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${unit.id}</strong></td>
      <td>${unit.name}</td>
      <td><code>${unit.repositoryLocation}</code></td>
      <td><span style="font-size:0.75rem; background:#e2e8f0; padding:2px 6px; border-radius:4px;">${unit.buildMethod}</span></td>
      <td>${unit.runtimeVersion}</td>
      <td><code>${unit.exposedPort}</code></td>
      <td>${unit.nonRootUser}</td>
      <td><span class="badge badge-ready">${unit.status}</span></td>
      <td><button class="btn-view-unit" data-id="${unit.id}" style="background:#0284c7; color:#fff; border:none; padding:4px 8px; border-radius:4px; font-size:0.75rem; cursor:pointer;">View</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-view-unit').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.getAttribute('data-id');
      openUnitDrawer(id);
    });
  });
}

function openUnitDrawer(id) {
  const unit = unitsData.find(u => u.id === id);
  if (!unit) return;

  const overlay = document.getElementById('deploy-drawer-overlay');
  const drawer = document.getElementById('deploy-drawer');
  const title = document.getElementById('drawer-unit-title');
  const body = document.getElementById('drawer-unit-body');

  if (title) title.textContent = `${unit.name} (${unit.id})`;
  if (body) {
    body.innerHTML = `
      <div class="info-block">
        <h4>Build & Packaging</h4>
        <p><strong>Repository Path:</strong> <code>${unit.repositoryLocation}</code></p>
        <p><strong>Build Tool:</strong> ${unit.buildMethod}</p>
        <p><strong>Artifact Target:</strong> <code>${unit.buildArtifact}</code></p>
        <p><strong>Entry Point:</strong> <code>${unit.runtimeEntryPoint}</code></p>
        <p><strong>Runtime:</strong> ${unit.runtimeVersion}</p>
      </div>

      <div class="info-block">
        <h4>Container Specifications</h4>
        <p><strong>Containerized:</strong> ${unit.containerized ? 'Yes' : 'No'}</p>
        <p><strong>Dockerfile:</strong> <code>${unit.dockerfilePath}</code></p>
        <p><strong>Exposed Port:</strong> <code>${unit.exposedPort}</code></p>
        <p><strong>Non-Root User:</strong> <code>${unit.nonRootUser}</code></p>
      </div>

      <div class="info-block">
        <h4>Resilience & Health</h4>
        <p><strong>Liveness Probe:</strong> <code>${unit.healthCheckLiveness}</code></p>
        <p><strong>Readiness Probe:</strong> <code>${unit.healthCheckReadiness}</code></p>
        <p><strong>Graceful Shutdown:</strong> ${unit.gracefulShutdownTimeoutSec}s grace period</p>
        <p><strong>Persistence:</strong> ${(unit.persistenceRequirements || []).join(', ') || 'Stateless'}</p>
        <p><strong>Backing Services:</strong> ${(unit.requiredBackingServices || []).join(', ')}</p>
      </div>
    `;
  }

  if (overlay) overlay.classList.add('open');
  if (drawer) drawer.classList.add('open');
}

function renderInfraTable() {
  const tbody = document.getElementById('infra-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  infraData.forEach(inf => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${inf.name}</strong></td>
      <td><code>${inf.serviceIdentifier}</code></td>
      <td><code>${inf.image}</code></td>
      <td><code>${inf.defaultPort}</code></td>
      <td><code>${inf.persistenceVolume}</code></td>
      <td><span style="font-size:0.8rem; color:#475569;">${inf.healthCheckCommand}</span></td>
      <td style="color:#64748b; font-size:0.85rem;">${inf.role}</td>
    `;
    tbody.appendChild(tr);
  });
}

function renderEnvsTable() {
  const tbody = document.getElementById('envs-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  envsData.forEach(e => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${e.environmentName}</strong></td>
      <td><span style="background:#e0f2fe; color:#0369a1; padding:2px 6px; border-radius:4px; font-weight:600;">${e.springProfile}</span></td>
      <td><code>${e.databaseHost}</code></td>
      <td><span style="color:${e.redisEnabled ? '#10b981' : '#64748b'}; font-weight:bold;">${e.redisEnabled ? 'YES' : 'DISABLED'}</span></td>
      <td><span style="font-size:0.8rem;">${e.corsAllowedOrigins}</span></td>
      <td><code>${e.secretManagementStrategy}</code></td>
      <td><span style="font-size:0.8rem; font-weight:600; color:#475569;">${e.ddlAuto}</span></td>
    `;
    tbody.appendChild(tr);
  });
}

function renderValidationReport() {
  if (!validationData) return;

  const badgeEl = document.getElementById('validation-badge');
  const invariantsEl = document.getElementById('verified-invariants-container');
  const warningsEl = document.getElementById('validation-warnings-container');

  if (badgeEl) {
    badgeEl.innerHTML = validationData.valid ?
      '<span class="badge" style="background:#dcfce7; color:#15803d; font-size:1rem; padding:6px 12px;">DEPLOYMENT BASELINE VALID</span>' :
      '<span class="badge" style="background:#fee2e2; color:#b91c1c; font-size:1rem; padding:6px 12px;">VALIDATION ISSUES</span>';
  }

  if (invariantsEl && validationData.verifiedInvariants) {
    invariantsEl.innerHTML = '';
    validationData.verifiedInvariants.forEach(inv => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${inv}</span>`;
      invariantsEl.appendChild(item);
    });
  }

  if (warningsEl) {
    warningsEl.innerHTML = '';
    if (validationData.warningMessages && validationData.warningMessages.length > 0) {
      validationData.warningMessages.forEach(w => {
        const div = document.createElement('div');
        div.style.color = '#d97706';
        div.style.padding = '0.25rem 0';
        div.style.fontSize = '0.875rem';
        div.innerHTML = `&#9888; ${w}`;
        warningsEl.appendChild(div);
      });
    } else {
      warningsEl.innerHTML = '<span style="color:#10b981; font-size:0.875rem;">Zero active configuration warnings or deployment invariants violated.</span>';
    }
  }
}

