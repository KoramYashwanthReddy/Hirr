import { PersistenceGovernanceCenterAPI } from './api.js';

let domainsData = [];
let summaryData = null;
let dependenciesData = [];
let validationData = null;

export async function initPersistenceGovernanceCenter() {
  bindTabs();
  bindFilterEvents();
  bindDrawerEvents();
  await loadAllPersistenceData();
}

function bindTabs() {
  const tabBtns = document.querySelectorAll('.persistence-tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      tabBtns.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.persistence-tab-panel').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.getAttribute('data-tab'));
      if (target) target.classList.add('active');
    });
  });

  const refreshBtn = document.getElementById('btn-refresh-persistence');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', async () => {
      refreshBtn.textContent = 'Refreshing...';
      refreshBtn.disabled = true;
      await loadAllPersistenceData();
      refreshBtn.textContent = 'Refresh Matrix';
      refreshBtn.disabled = false;
    });
  }
}

function bindFilterEvents() {
  const searchInput = document.getElementById('domain-search-input');
  const isolationFilter = document.getElementById('domain-isolation-filter');

  const applyFilters = () => {
    const term = (searchInput?.value || '').toLowerCase();
    const iso = isolationFilter?.value || '';

    const filtered = domainsData.filter(d => {
      const matchTerm = d.domainId.toLowerCase().includes(term) ||
                        d.name.toLowerCase().includes(term) ||
                        d.authoritativeOwner.toLowerCase().includes(term) ||
                        (d.ownedTables || []).some(t => t.toLowerCase().includes(term));
      const matchIso = !iso || d.isolationModel === iso;
      return matchTerm && matchIso;
    });

    renderDomainsTable(filtered);
  };

  if (searchInput) searchInput.addEventListener('input', applyFilters);
  if (isolationFilter) isolationFilter.addEventListener('change', applyFilters);
}

function bindDrawerEvents() {
  const overlay = document.getElementById('domain-drawer-overlay');
  const drawer = document.getElementById('domain-drawer');
  const closeBtn = document.getElementById('btn-close-domain-drawer');

  const closeDrawer = () => {
    if (overlay) overlay.classList.remove('open');
    if (drawer) drawer.classList.remove('open');
  };

  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (overlay) overlay.addEventListener('click', closeDrawer);
}

async function loadAllPersistenceData() {
  try {
    const [summary, domains, deps, validation] = await Promise.all([
      PersistenceGovernanceCenterAPI.getSummary().catch(() => null),
      PersistenceGovernanceCenterAPI.getAllDomains().catch(() => []),
      PersistenceGovernanceCenterAPI.getCrossDomainDependencies().catch(() => []),
      PersistenceGovernanceCenterAPI.validatePersistenceGovernance().catch(() => null)
    ]);

    summaryData = summary;
    domainsData = domains;
    dependenciesData = deps;
    validationData = validation;

    renderOverview();
    renderDomainsTable(domainsData);
    renderDependenciesTable(dependenciesData);
    renderValidationReport();
  } catch (err) {
    console.error('Failed to load persistence data:', err);
  }
}

function renderOverview() {
  if (!summaryData) return;

  const modelEl = document.getElementById('summary-model');
  const totalDomainsEl = document.getElementById('summary-total-domains');
  const implementedDomainsEl = document.getElementById('summary-implemented-domains');
  const plannedDomainsEl = document.getElementById('summary-planned-domains');
  const totalTablesEl = document.getElementById('summary-total-tables');
  const rationaleEl = document.getElementById('summary-rationale');
  const rulesContainer = document.getElementById('summary-rules-container');

  if (modelEl) modelEl.textContent = summaryData.selectedModel || 'Logical & Schema Boundaries';
  if (totalDomainsEl) totalDomainsEl.textContent = summaryData.totalDomains || '0';
  if (implementedDomainsEl) implementedDomainsEl.textContent = summaryData.implementedDomains || '0';
  if (plannedDomainsEl) plannedDomainsEl.textContent = summaryData.plannedDomains || '0';
  if (totalTablesEl) totalTablesEl.textContent = summaryData.totalOwnedTables || '0';
  if (rationaleEl) rationaleEl.textContent = summaryData.rationale || 'Modular Monolith baseline persistence.';

  if (rulesContainer && summaryData.governanceRules) {
    rulesContainer.innerHTML = '';
    summaryData.governanceRules.forEach(rule => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${rule}</span>`;
      rulesContainer.appendChild(item);
    });
  }
}

function renderDomainsTable(domains) {
  const tbody = document.getElementById('domains-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!domains || domains.length === 0) {
    tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #64748b; padding: 1.5rem;">No domains found</td></tr>';
    return;
  }

  domains.forEach(d => {
    const tr = document.createElement('tr');
    const isImpl = d.status === 'IMPLEMENTED_VERIFIED';
    const statusBadge = isImpl ?
      '<span class="badge badge-implemented">VERIFIED</span>' :
      '<span class="badge badge-planned">PLANNED</span>';

    tr.innerHTML = `
      <td><strong>${d.domainId}</strong></td>
      <td>${d.name}</td>
      <td><code>${d.authoritativeOwner}</code></td>
      <td><span style="font-size:0.8rem; color:#475569;">${d.currentLocation}</span></td>
      <td><span style="font-size:0.75rem; background:#e2e8f0; padding:2px 6px; border-radius:4px;">${d.isolationModel}</span></td>
      <td><span style="font-size:0.8rem; font-weight:600; color:#0369a1;">${d.dataSensitivity}</span></td>
      <td>${statusBadge}</td>
      <td><button class="btn-view-domain" data-id="${d.domainId}" style="background:#0284c7; color:#fff; border:none; padding:4px 8px; border-radius:4px; font-size:0.75rem; cursor:pointer;">View</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-view-domain').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.getAttribute('data-id');
      openDomainDrawer(id);
    });
  });
}

function openDomainDrawer(id) {
  const d = domainsData.find(item => item.domainId === id);
  if (!d) return;

  const overlay = document.getElementById('domain-drawer-overlay');
  const drawer = document.getElementById('domain-drawer');
  const title = document.getElementById('drawer-domain-title');
  const body = document.getElementById('drawer-domain-body');

  if (title) title.textContent = `${d.name} (${d.domainId})`;
  if (body) {
    body.innerHTML = `
      <div class="info-block">
        <h4>Authoritative Ownership</h4>
        <p><strong>Owner Package:</strong> <code>${d.authoritativeOwner}</code></p>
        <p><strong>Persistence Location:</strong> ${d.currentLocation}</p>
        <p><strong>Isolation Model:</strong> ${d.isolationModel}</p>
        <p><strong>Data Sensitivity:</strong> ${d.dataSensitivity}</p>
        <p><strong>Status:</strong> <strong>${d.status}</strong></p>
      </div>

      <div class="info-block">
        <h4>Owned Relational Tables</h4>
        <div style="display:flex; gap:0.5rem; flex-wrap:wrap; margin-top:0.5rem;">
          ${(d.ownedTables || []).map(t => `<code style="background:#f1f5f9; padding:2px 6px; border-radius:4px;">${t}</code>`).join('')}
        </div>
      </div>

      <div class="info-block">
        <h4>Access Rules & Boundaries</h4>
        <p><strong>Primary Writers:</strong> ${(d.primaryWriters || []).join(', ')}</p>
        <p><strong>Permitted Readers:</strong> ${(d.permittedReaders || []).join(', ')}</p>
        <p><strong>Prohibited Access:</strong> <span style="color:#b91c1c;">${d.prohibitedAccess}</span></p>
        <p><strong>Cross-Domain Integration:</strong> ${d.crossDomainIntegration}</p>
      </div>
    `;
  }

  if (overlay) overlay.classList.add('open');
  if (drawer) drawer.classList.add('open');
}

function renderDependenciesTable(deps) {
  const tbody = document.getElementById('dependencies-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  deps.forEach(dep => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${dep.sourceDomain}</strong></td>
      <td><code>${dep.targetDomain}</code></td>
      <td><span style="font-size:0.75rem; background:#e0f2fe; color:#0369a1; padding:2px 6px; border-radius:4px; font-weight:600;">${dep.interactionType}</span></td>
      <td>${dep.integrationMechanism}</td>
      <td><span class="badge badge-implemented">${dep.compliantWithGovernance ? 'COMPLIANT' : 'VIOLATION'}</span></td>
      <td style="color:#64748b; font-size:0.85rem;">${dep.riskEvaluation}</td>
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
      '<span class="badge" style="background:#dcfce7; color:#15803d; font-size:1rem; padding:6px 12px;">PERSISTENCE GOVERNANCE VALID</span>' :
      '<span class="badge" style="background:#fee2e2; color:#b91c1c; font-size:1rem; padding:6px 12px;">GOVERNANCE WARNINGS</span>';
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
      warningsEl.innerHTML = '<span style="color:#10b981; font-size:0.875rem;">Zero active cross-domain query violations or unapproved joins.</span>';
    }
  }
}

