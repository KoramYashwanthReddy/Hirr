import { TenantIsolationAPI } from './api.js';

document.addEventListener('DOMContentLoaded', () => {
  initTabs();
  initPresetScenarios();
  initForms();
  initActions();
  loadAllData();
});

function initTabs() {
  const tabs = document.querySelectorAll('.tab-btn');
  tabs.forEach(btn => {
    btn.addEventListener('click', () => {
      tabs.forEach(t => t.classList.remove('active'));
      document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

      btn.classList.add('active');
      const targetId = btn.getAttribute('data-tab');
      const targetContent = document.getElementById(targetId);
      if (targetContent) {
        targetContent.classList.add('active');
      }
    });
  });
}

function initActions() {
  const refreshBtn = document.getElementById('btn-refresh');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', () => {
      loadAllData();
      logToInspector('[INFO] Refreshed all tenant security boundary policies, contracts, and audit metrics.');
    });
  }

  const clearInspectorBtn = document.getElementById('btn-clear-inspector');
  if (clearInspectorBtn) {
    clearInspectorBtn.addEventListener('click', () => {
      const box = document.getElementById('inspector-stream');
      if (box) box.textContent = '[INSPECTOR CLEARED]\n';
    });
  }

  const auditFilter = document.getElementById('filter-audit-result');
  if (auditFilter) {
    auditFilter.addEventListener('change', () => {
      loadAudits(auditFilter.value);
    });
  }
}

function initPresetScenarios() {
  const presetSelect = document.getElementById('sim-scenario');
  if (!presetSelect) return;

  presetSelect.addEventListener('change', () => {
    const val = presetSelect.value;
    const actorId = document.getElementById('sim-actor-id');
    const actorCompany = document.getElementById('sim-actor-company');
    const targetCompany = document.getElementById('sim-target-company');
    const resourceType = document.getElementById('sim-resource-type');
    const resourceId = document.getElementById('sim-resource-id');
    const operation = document.getElementById('sim-operation');
    const callerService = document.getElementById('sim-caller-service');

    if (val === 'valid-same-tenant') {
      if (actorId) actorId.value = 4;
      if (actorCompany) actorCompany.value = 'COMP-ACME-CORP';
      if (targetCompany) targetCompany.value = 'COMP-ACME-CORP';
      if (resourceType) resourceType.value = 'SUPPORT_TEAM';
      if (resourceId) resourceId.value = 'STM-ENTERPRISE-ACME';
      if (operation) operation.value = 'team.read';
      if (callerService) callerService.value = 'WEB_GATEWAY';
    } else if (val === 'idor-cross-tenant') {
      if (actorId) actorId.value = 4;
      if (actorCompany) actorCompany.value = 'COMP-ACME-CORP';
      if (targetCompany) targetCompany.value = 'COMP-BETA-INC'; // MISMATCH!
      if (resourceType) resourceType.value = 'SUPPORT_TEAM';
      if (resourceId) resourceId.value = 'STM-ENTERPRISE-BETA';
      if (operation) operation.value = 'team.read';
      if (callerService) callerService.value = 'WEB_GATEWAY';
    } else if (val === 'missing-tenant-context') {
      if (actorId) actorId.value = 3;
      if (actorCompany) actorCompany.value = ''; // MISSING!
      if (targetCompany) targetCompany.value = 'COMP-ACME-CORP';
      if (resourceType) resourceType.value = 'BILLING_REFUND';
      if (resourceId) resourceId.value = 'REF-9921';
      if (operation) operation.value = 'billing.refund.initiate';
      if (callerService) callerService.value = 'WEB_GATEWAY';
    } else if (val === 'admin-global-override') {
      if (actorId) actorId.value = 2;
      if (actorCompany) actorCompany.value = 'GLOBAL';
      if (targetCompany) targetCompany.value = 'COMP-BETA-INC';
      if (resourceType) resourceType.value = 'CUSTOMER_CHALLENGE';
      if (resourceId) resourceId.value = 'CHL-BOOT-102';
      if (operation) operation.value = 'challenge.read';
      if (callerService) callerService.value = 'SUPPORT_SERVICE';
    }
  });
}

function logToInspector(message, data = null) {
  const box = document.getElementById('inspector-stream');
  if (!box) return;
  const time = new Date().toISOString().substring(11, 19);
  let text = `[${time}] ${message}\n`;
  if (data) {
    text += JSON.stringify(data, null, 2) + '\n';
  }
  box.textContent += text;
  box.scrollTop = box.scrollHeight;
}

async function loadAllData() {
  await Promise.all([
    loadSummary(),
    loadPolicies(),
    loadContracts(),
    loadScopes(),
    loadAudits()
  ]);
}

async function loadSummary() {
  try {
    const summary = await TenantIsolationAPI.getSummary();
    const statusEl = document.getElementById('kpi-status');
    if (statusEl) statusEl.textContent = summary.boundaryStatus || 'STRICT_ISOLATION';

    const policiesEl = document.getElementById('kpi-policies');
    if (policiesEl) policiesEl.textContent = `${summary.activePolicies} / ${summary.totalPolicies}`;
    const policiesDesc = document.getElementById('kpi-policies-desc');
    if (policiesDesc) policiesDesc.textContent = `${summary.strictPoliciesCount} strict policies active`;

    const contractsEl = document.getElementById('kpi-contracts');
    if (contractsEl) contractsEl.textContent = `${summary.activeContracts} / ${summary.totalContracts}`;

    const violationsEl = document.getElementById('kpi-violations');
    if (violationsEl) violationsEl.textContent = `${summary.violationsBlockedCount}`;

    // Security Guarantees
    const guaranteesList = document.getElementById('security-guarantees-list');
    if (guaranteesList && summary.securityGuarantees) {
      guaranteesList.innerHTML = summary.securityGuarantees.map(g => `
        <li class="security-guarantee-item">
          <span class="security-guarantee-icon">&#10003;</span>
          <span>${escapeHtml(g)}</span>
        </li>
      `).join('');
    }
  } catch (err) {
    console.error('Failed to load tenant isolation summary:', err);
  }
}

async function loadPolicies() {
  const tbody = document.querySelector('#policies-table tbody');
  if (!tbody) return;
  try {
    const policies = await TenantIsolationAPI.getPolicies();
    if (!policies || policies.length === 0) {
      tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--text-muted);">No policies registered.</td></tr>';
      return;
    }

    tbody.innerHTML = policies.map(p => `
      <tr>
        <td><code>${escapeHtml(p.policyId)}</code></td>
        <td><strong>${escapeHtml(p.name)}</strong></td>
        <td><code>${escapeHtml(p.domain)}</code></td>
        <td><span class="badge ${p.enforcementMode === 'STRICT_ENFORCE' ? 'badge-strict' : 'badge-audited'}">${escapeHtml(p.enforcementMode)}</span></td>
        <td style="max-width: 320px; font-size: 12px; color: var(--text-muted);">${escapeHtml(p.description)}</td>
        <td><span class="badge badge-active">${p.enabled ? 'ACTIVE' : 'DISABLED'}</span></td>
      </tr>
    `).join('');
  } catch (err) {
    console.error('Failed to load policies:', err);
    tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--accent-rose);">Error: ${escapeHtml(err.message)}</td></tr>`;
  }
}

async function loadScopes() {
  const tbody = document.querySelector('#scopes-table tbody');
  if (!tbody) return;
  try {
    const scopes = await TenantIsolationAPI.getKnownScopes();
    if (!scopes || scopes.length === 0) {
      tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No tenant scopes found.</td></tr>';
      return;
    }

    tbody.innerHTML = scopes.map(s => `
      <tr>
        <td><code>${escapeHtml(s.companyId)}</code></td>
        <td><strong>${escapeHtml(s.companyName)}</strong></td>
        <td>#${s.numericCompanyId}</td>
        <td><small>${(s.authorizedSupportTeams || []).join(', ')}</small></td>
        <td><small>${(s.activeMemberships || []).join(', ')}</small></td>
        <td>${s.isPlatformAdminScope ? '<span class="badge badge-audited">PLATFORM_ADMIN</span>' : '<span class="badge badge-active">COMPANY_SCOPED</span>'}</td>
        <td><span class="badge badge-active">${escapeHtml(s.status)}</span></td>
      </tr>
    `).join('');
  } catch (err) {
    console.error('Failed to load scopes:', err);
  }
}

async function loadContracts() {
  const tbody = document.querySelector('#contracts-table tbody');
  if (!tbody) return;
  try {
    const contracts = await TenantIsolationAPI.getContracts();
    if (!contracts || contracts.length === 0) {
      tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No contracts registered.</td></tr>';
      return;
    }

    tbody.innerHTML = contracts.map(c => `
      <tr>
        <td><code>${escapeHtml(c.contractId)}</code></td>
        <td><code>${escapeHtml(c.callerService)}</code></td>
        <td><code>${escapeHtml(c.targetService)}</code></td>
        <td style="font-size: 11px;">${(c.allowedOperations || []).join(', ')}</td>
        <td><span class="badge badge-active">${escapeHtml(c.requiredTenantScope)}</span></td>
        <td>${c.signatureVerificationRequired ? '<span class="badge badge-strict">HMAC_REQUIRED</span>' : '<span class="badge badge-audited">OPTIONAL</span>'}</td>
        <td><span class="badge badge-active">${escapeHtml(c.status)}</span></td>
      </tr>
    `).join('');
  } catch (err) {
    console.error('Failed to load contracts:', err);
    tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--accent-rose);">Error: ${escapeHtml(err.message)}</td></tr>`;
  }
}

async function loadAudits(resultFilter = '') {
  const tbody = document.querySelector('#audits-table tbody');
  if (!tbody) return;
  try {
    const audits = await TenantIsolationAPI.getAudits('', resultFilter);
    if (!audits || audits.length === 0) {
      tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--text-muted);">No boundary audits found.</td></tr>';
      return;
    }

    tbody.innerHTML = audits.map(a => {
      const isAllowed = a.result === 'ALLOWED';
      const badgeClass = isAllowed ? 'badge-allowed' : 'badge-denied';
      return `
        <tr>
          <td><code>${escapeHtml(a.auditId)}</code></td>
          <td><span class="badge ${badgeClass}">${escapeHtml(a.result)}</span></td>
          <td><span style="color: ${isAllowed ? 'var(--text-muted)' : 'var(--accent-rose)'}; font-size: 11px; font-weight: 600;">${escapeHtml(a.violationReason || '-')}</span></td>
          <td>User #${a.actorUserId}</td>
          <td><code>${escapeHtml(a.callerService)}</code></td>
          <td><code>${escapeHtml(a.targetTenantId)}</code></td>
          <td><code>${escapeHtml(a.attemptedTenantId)}</code></td>
          <td>${escapeHtml(a.resourceType)}: ${escapeHtml(a.resourceId)}</td>
          <td><code>${escapeHtml(a.operation)}</code></td>
          <td style="font-size: 11px; color: var(--text-muted);">${formatDate(a.timestamp)}</td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('Failed to load audits:', err);
    tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--accent-rose);">Error: ${escapeHtml(err.message)}</td></tr>`;
  }
}

function initForms() {
  const form = document.getElementById('form-verify-boundary');
  if (form) {
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const payload = {
        scenarioName: document.getElementById('sim-scenario').selectedOptions[0].text,
        actorUserId: parseInt(document.getElementById('sim-actor-id').value, 10),
        actorCompanyId: document.getElementById('sim-actor-company').value.trim() || null,
        targetCompanyId: document.getElementById('sim-target-company').value.trim() || null,
        resourceType: document.getElementById('sim-resource-type').value.trim(),
        resourceId: document.getElementById('sim-resource-id').value.trim(),
        operation: document.getElementById('sim-operation').value.trim(),
        callerService: document.getElementById('sim-caller-service').value.trim()
      };

      try {
        logToInspector('[EVALUATION TRIGGERED] Submitting security boundary evaluation...', payload);
        const res = await TenantIsolationAPI.verifyBoundary(payload);
        if (res.allowed) {
          logToInspector(`[ACCESS ALLOWED] ${res.message}`, res);
        } else {
          logToInspector(`[VIOLATION INTERCEPTED] ${res.violationReason}: ${res.message}`, res);
        }
        await loadAllData();
      } catch (err) {
        logToInspector('[ERROR] Boundary evaluation failed: ' + err.message);
      }
    });
  }
}

function formatDate(isoStr) {
  if (!isoStr) return '-';
  try {
    const d = new Date(isoStr);
    return d.toLocaleString(undefined, {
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
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

