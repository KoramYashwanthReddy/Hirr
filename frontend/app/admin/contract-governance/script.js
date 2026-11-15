import { ContractGovernanceCenterAPI } from './api.js';

let contractsData = [];
let summaryData = null;
let validationData = null;

export async function initContractGovernanceCenter() {
  bindTabs();
  bindFilterEvents();
  bindDrawerEvents();
  bindCompatibilityEvents();
  await loadAllContractData();
}

function bindTabs() {
  const tabBtns = document.querySelectorAll('.contracts-tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      tabBtns.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.contracts-tab-panel').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.getAttribute('data-tab'));
      if (target) target.classList.add('active');
    });
  });

  const refreshBtn = document.getElementById('btn-refresh-contracts');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', async () => {
      refreshBtn.textContent = 'Refreshing...';
      refreshBtn.disabled = true;
      await loadAllContractData();
      refreshBtn.textContent = 'Refresh Contracts';
      refreshBtn.disabled = false;
    });
  }
}

function bindFilterEvents() {
  const searchInput = document.getElementById('contract-search-input');
  const classFilter = document.getElementById('contract-class-filter');

  const applyFilters = () => {
    const term = (searchInput?.value || '').toLowerCase();
    const cls = classFilter?.value || '';

    const filtered = contractsData.filter(c => {
      const matchTerm = c.contractId.toLowerCase().includes(term) ||
                        c.name.toLowerCase().includes(term) ||
                        c.basePath.toLowerCase().includes(term);
      const matchClass = !cls || c.classification === cls;
      return matchTerm && matchClass;
    });

    renderContractsTable(filtered);
  };

  if (searchInput) searchInput.addEventListener('input', applyFilters);
  if (classFilter) classFilter.addEventListener('change', applyFilters);
}

function bindDrawerEvents() {
  const overlay = document.getElementById('contract-drawer-overlay');
  const drawer = document.getElementById('contract-drawer');
  const closeBtn = document.getElementById('btn-close-contract-drawer');

  const closeDrawer = () => {
    if (overlay) overlay.classList.remove('open');
    if (drawer) drawer.classList.remove('open');
  };

  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (overlay) overlay.addEventListener('click', closeDrawer);
}

function bindCompatibilityEvents() {
  const btn = document.getElementById('btn-run-compat-check');
  const selector = document.getElementById('compat-contract-selector');
  const resultCard = document.getElementById('compat-result-card');
  const resultBody = document.getElementById('compat-result-body');

  if (btn && selector) {
    btn.addEventListener('click', async () => {
      const contractId = selector.value;
      if (!contractId) return;

      btn.textContent = 'Analyzing...';
      btn.disabled = true;

      try {
        const res = await ContractGovernanceCenterAPI.checkCompatibility(contractId);
        if (resultCard && resultBody) {
          resultCard.style.display = 'block';
          const badge = res.backwardCompatible ?
            '<span class="badge badge-verified">BACKWARD COMPATIBLE</span>' :
            '<span class="badge" style="background:#fee2e2; color:#b91c1c;">BREAKING CHANGES DETECTED</span>';

          resultBody.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:1rem;">
              <div><strong>Contract ID:</strong> <code>${res.contractId}</code> (Target: ${res.targetVersion})</div>
              ${badge}
            </div>
            <p><strong>Migration Advice:</strong> ${res.migrationAdvice}</p>
            <div style="margin-top:1rem;">
              <strong>Non-Breaking Changes:</strong>
              <ul style="padding-left:1.25rem; color:#15803d; font-size:0.875rem;">
                ${(res.nonBreakingChanges || []).map(nb => `<li>${nb}</li>`).join('') || '<li>None</li>'}
              </ul>
            </div>
          `;
        }
      } catch (err) {
        console.error('Failed to analyze compatibility:', err);
      } finally {
        btn.textContent = 'Analyze Compatibility';
        btn.disabled = false;
      }
    });
  }
}

async function loadAllContractData() {
  try {
    const [summary, contracts, validation] = await Promise.all([
      ContractGovernanceCenterAPI.getSummary().catch(() => null),
      ContractGovernanceCenterAPI.getAllContracts().catch(() => []),
      ContractGovernanceCenterAPI.validateContractGovernance().catch(() => null)
    ]);

    summaryData = summary;
    contractsData = contracts;
    validationData = validation;

    renderOverview();
    renderContractsTable(contractsData);
    populateCompatSelector();
    renderValidationReport();
  } catch (err) {
    console.error('Failed to load contract governance data:', err);
  }
}

function renderOverview() {
  if (!summaryData) return;

  const stratEl = document.getElementById('summary-strategy');
  const totalContractsEl = document.getElementById('summary-total-contracts');
  const verifiedContractsEl = document.getElementById('summary-verified-contracts');
  const plannedContractsEl = document.getElementById('summary-planned-contracts');
  const meshContractsEl = document.getElementById('summary-mesh-contracts');
  const errorStandardEl = document.getElementById('summary-error-standard');
  const classDistEl = document.getElementById('summary-class-distribution');
  const compatRulesContainer = document.getElementById('summary-compatibility-rules-container');

  if (stratEl) stratEl.textContent = summaryData.versioningStrategy || 'URI Path Prefix (v1)';
  if (totalContractsEl) totalContractsEl.textContent = summaryData.totalContracts || '0';
  if (verifiedContractsEl) verifiedContractsEl.textContent = summaryData.verifiedContracts || '0';
  if (plannedContractsEl) plannedContractsEl.textContent = summaryData.plannedContracts || '0';
  if (meshContractsEl) meshContractsEl.textContent = summaryData.internalMeshContracts || '0';
  if (errorStandardEl) errorStandardEl.textContent = summaryData.errorSchemaStandard || 'RFC-7807 ErrorResponse';

  if (classDistEl && summaryData.contractsByClassification) {
    classDistEl.innerHTML = '';
    Object.entries(summaryData.contractsByClassification).forEach(([cls, count]) => {
      const card = document.createElement('div');
      card.style.background = '#f1f5f9';
      card.style.padding = '0.5rem 1rem';
      card.style.borderRadius = '6px';
      card.style.fontSize = '0.85rem';
      card.innerHTML = `<strong>${cls}</strong>: <span style="color:#0284c7;font-weight:bold;">${count}</span>`;
      classDistEl.appendChild(card);
    });
  }

  if (compatRulesContainer && summaryData.compatibilityRules) {
    compatRulesContainer.innerHTML = '';
    summaryData.compatibilityRules.forEach(rule => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${rule}</span>`;
      compatRulesContainer.appendChild(item);
    });
  }
}

function renderContractsTable(contracts) {
  const tbody = document.getElementById('contracts-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!contracts || contracts.length === 0) {
    tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 1.5rem;">No contracts found</td></tr>';
    return;
  }

  contracts.forEach(c => {
    const tr = document.createElement('tr');
    const isVerified = c.status === 'IMPLEMENTED_VERIFIED';
    const statusBadge = isVerified ?
      '<span class="badge badge-verified">VERIFIED</span>' :
      '<span class="badge badge-planned">PLANNED</span>';

    tr.innerHTML = `
      <td><strong>${c.contractId}</strong></td>
      <td>${c.name}</td>
      <td><code>${c.basePath}</code></td>
      <td><span style="background:#e0f2fe; color:#0369a1; padding:2px 6px; border-radius:4px; font-weight:600;">${c.version}</span></td>
      <td><span style="font-size:0.75rem; background:#e2e8f0; padding:2px 6px; border-radius:4px;">${c.classification}</span></td>
      <td><code>${(c.httpMethods || []).join(', ')}</code></td>
      <td><span style="font-size:0.8rem; color:#475569;">${c.authRequirement}</span></td>
      <td>${statusBadge}</td>
      <td><button class="btn-view-contract" data-id="${c.contractId}" style="background:#0284c7; color:#fff; border:none; padding:4px 8px; border-radius:4px; font-size:0.75rem; cursor:pointer;">View</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-view-contract').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.getAttribute('data-id');
      openContractDrawer(id);
    });
  });
}

function openContractDrawer(id) {
  const c = contractsData.find(item => item.contractId === id);
  if (!c) return;

  const overlay = document.getElementById('contract-drawer-overlay');
  const drawer = document.getElementById('contract-drawer');
  const title = document.getElementById('drawer-contract-title');
  const body = document.getElementById('drawer-contract-body');

  if (title) title.textContent = `${c.name} (${c.contractId})`;
  if (body) {
    body.innerHTML = `
      <div class="info-block">
        <h4>Contract Identification</h4>
        <p><strong>Base Path:</strong> <code>${c.basePath}</code></p>
        <p><strong>API Version:</strong> ${c.version}</p>
        <p><strong>Producer:</strong> <code>${c.producer}</code></p>
        <p><strong>Consumers:</strong> ${c.consumer}</p>
        <p><strong>Classification:</strong> ${c.classification}</p>
        <p><strong>Contract Owner:</strong> ${c.contractOwner}</p>
        <p><strong>Description:</strong> ${c.description}</p>
      </div>

      <div class="info-block">
        <h4>Schema Specifications</h4>
        <p><strong>Request Schema:</strong> <code>${c.requestSchema}</code></p>
        <p><strong>Response Schema:</strong> <code>${c.responseSchema}</code></p>
        <p><strong>Error Schema:</strong> <code>${c.errorSchema}</code></p>
        <p><strong>Pagination Supported:</strong> ${c.paginationSupported ? 'Yes (PageResponse)' : 'No'}</p>
      </div>

      <div class="info-block">
        <h4>Security & Tenancy</h4>
        <p><strong>Authentication Requirement:</strong> ${c.authRequirement}</p>
        <p><strong>Authorization Roles:</strong> ${(c.authorizationRoles || []).join(', ') || 'Any Authenticated'}</p>
        <p><strong>Tenant Context Required:</strong> ${c.tenantContextRequired ? 'Yes (Strict Multi-Tenancy)' : 'No (Global/Public)'}</p>
      </div>
    `;
  }

  if (overlay) overlay.classList.add('open');
  if (drawer) drawer.classList.add('open');
}

function populateCompatSelector() {
  const selector = document.getElementById('compat-contract-selector');
  if (!selector) return;
  selector.innerHTML = '';

  contractsData.forEach(c => {
    const opt = document.createElement('option');
    opt.value = c.contractId;
    opt.textContent = `${c.contractId} - ${c.name}`;
    selector.appendChild(opt);
  });
}

function renderValidationReport() {
  if (!validationData) return;

  const badgeEl = document.getElementById('validation-badge');
  const invariantsEl = document.getElementById('verified-invariants-container');
  const warningsEl = document.getElementById('validation-warnings-container');

  if (badgeEl) {
    badgeEl.innerHTML = validationData.valid ?
      '<span class="badge" style="background:#dcfce7; color:#15803d; font-size:1rem; padding:6px 12px;">CONTRACT GOVERNANCE VALID</span>' :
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
      warningsEl.innerHTML = '<span style="color:#10b981; font-size:0.875rem;">Zero active contract warnings or schema conflicts.</span>';
    }
  }
}

