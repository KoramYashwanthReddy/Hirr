import { AuthorizationGovernanceAPI } from './api.js';

document.addEventListener('DOMContentLoaded', () => {
  let allPermissions = [];
  let allRoleMappings = [];
  let allScopes = [];
  let allDenials = [];

  // Tab Switching
  const tabButtons = document.querySelectorAll('.tab-btn');
  const tabPanes = document.querySelectorAll('.tab-pane');

  tabButtons.forEach(btn => {
    btn.addEventListener('click', () => {
      tabButtons.forEach(b => b.classList.remove('active'));
      tabPanes.forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.dataset.tab);
      if (target) target.classList.add('active');
    });
  });

  // Load All Data
  async function loadAllData() {
    try {
      const [summary, permissions, roleMatrix, scopes, denials] = await Promise.all([
        AuthorizationGovernanceAPI.getSummary(),
        AuthorizationGovernanceAPI.getPermissions(),
        AuthorizationGovernanceAPI.getRoleMatrix(),
        AuthorizationGovernanceAPI.getScopes(),
        AuthorizationGovernanceAPI.getRecentDenials()
      ]);

      allPermissions = permissions || [];
      allRoleMappings = roleMatrix || [];
      allScopes = scopes || [];
      allDenials = denials || [];

      renderKPIs(summary);
      renderScopes(allScopes);
      renderPermissions(allPermissions);
      renderMatrix(allPermissions, allRoleMappings);
      populateSimulatorPermissions(allPermissions);
      renderDenials(allDenials);
    } catch (e) {
      console.error('Failed to load authorization governance data:', e);
    }
  }

  function renderKPIs(summary) {
    if (!summary) return;
    document.getElementById('kpi-total-permissions').textContent = summary.totalPermissions || 0;
    document.getElementById('kpi-total-roles').textContent = summary.totalMappedRoles || 0;
    document.getElementById('kpi-total-mappings').textContent = summary.totalRoleMappings || 0;
    document.getElementById('kpi-total-denials').textContent = summary.totalAccessDenialsLogged || 0;
    if (summary.defaultDecision) {
      document.getElementById('badge-default-decision').textContent = summary.defaultDecision;
    }
  }

  function renderScopes(scopes) {
    const tbody = document.getElementById('scopes-table-body');
    if (!tbody) return;
    if (!scopes.length) {
      tbody.innerHTML = `<tr><td colspan="4" style="text-align: center; color: var(--text-muted);">No scope definitions found.</td></tr>`;
      return;
    }

    tbody.innerHTML = scopes.map(s => `
      <tr>
        <td><strong style="color: var(--accent-cyan);">${escapeHtml(s.scopeType)}</strong></td>
        <td>${escapeHtml(s.name)}</td>
        <td style="color: var(--text-muted); font-size: 13px;">${escapeHtml(s.description)}</td>
        <td>
          ${(s.applicableRoles || []).map(r => `<span class="badge badge-scope">${escapeHtml(r)}</span>`).join(' ')}
        </td>
      </tr>
    `).join('');
  }

  function renderPermissions(perms) {
    const tbody = document.getElementById('permissions-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('filter-perm-search')?.value || '').toLowerCase();
    const domainFilter = document.getElementById('filter-perm-domain')?.value || '';
    const sensFilter = document.getElementById('filter-perm-sensitivity')?.value || '';

    const filtered = perms.filter(p => {
      const matchSearch = !searchTerm ||
        p.permissionId.toLowerCase().includes(searchTerm) ||
        p.name.toLowerCase().includes(searchTerm) ||
        p.description.toLowerCase().includes(searchTerm);
      const matchDomain = !domainFilter || p.domain === domainFilter;
      const matchSens = !sensFilter || p.sensitivity === sensFilter;
      return matchSearch && matchDomain && matchSens;
    });

    document.getElementById('perm-count-badge').textContent = `Showing ${filtered.length} of ${perms.length} permissions`;

    if (!filtered.length) {
      tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--text-muted);">No matching permissions found.</td></tr>`;
      return;
    }

    tbody.innerHTML = filtered.map(p => `
      <tr>
        <td><code>${escapeHtml(p.permissionId)}</code></td>
        <td><span style="font-size: 11px; font-weight: 600; color: var(--accent-cyan);">${escapeHtml(p.domain)}</span></td>
        <td><strong>${escapeHtml(p.action)}</strong></td>
        <td>
          <div style="font-weight: 600; color: var(--text-main);">${escapeHtml(p.name)}</div>
          <div style="font-size: 12px; color: var(--text-muted);">${escapeHtml(p.description)}</div>
        </td>
        <td><span class="badge ${getSensitivityBadgeClass(p.sensitivity)}">${escapeHtml(p.sensitivity)}</span></td>
        <td>
          ${(p.supportedScopes || []).map(s => `<span class="badge badge-scope">${escapeHtml(s)}</span>`).join('')}
        </td>
        <td style="text-align: center;">${p.requiresAudit ? '🔒 Yes' : '—'}</td>
      </tr>
    `).join('');
  }

  function getSensitivityBadgeClass(sens) {
    switch ((sens || '').toUpperCase()) {
      case 'LOW': return 'badge-low';
      case 'STANDARD': return 'badge-standard';
      case 'HIGH': return 'badge-high';
      case 'CRITICAL': return 'badge-critical';
      default: return 'badge-standard';
    }
  }

  function renderMatrix(perms, mappings) {
    const wrapper = document.getElementById('matrix-container-wrapper');
    if (!wrapper) return;

    if (!perms.length || !mappings.length) {
      wrapper.innerHTML = `<div style="padding: 20px; text-align: center; color: var(--text-muted);">No mapping data available.</div>`;
      return;
    }

    const roles = mappings.map(m => m.roleCode);
    const sortedPerms = [...perms].sort((a, b) => a.permissionId.localeCompare(b.permissionId));

    let html = `
      <table class="matrix-table">
        <thead>
          <tr>
            <th style="min-width: 250px;">Permission Identifier</th>
            ${roles.map(r => `<th>${escapeHtml(r)}</th>`).join('')}
          </tr>
        </thead>
        <tbody>
    `;

    sortedPerms.forEach(p => {
      html += `<tr><td><code>${escapeHtml(p.permissionId)}</code></td>`;
      roles.forEach(roleCode => {
        const mapping = mappings.find(m => m.roleCode === roleCode);
        const has = mapping && (mapping.permissions || []).includes(p.permissionId);
        html += `<td>${has ? '<span class="matrix-check">✓</span>' : '<span class="matrix-dash">—</span>'}</td>`;
      });
      html += `</tr>`;
    });

    html += `</tbody></table>`;
    wrapper.innerHTML = html;
  }

  function populateSimulatorPermissions(perms) {
    const select = document.getElementById('sim-permission');
    if (!select) return;

    select.innerHTML = perms.map(p => `
      <option value="${escapeHtml(p.permissionId)}">${escapeHtml(p.permissionId)} (${escapeHtml(p.name)})</option>
    `).join('');
  }

  function renderDenials(denials) {
    const tbody = document.getElementById('denials-table-body');
    if (!tbody) return;

    if (!denials.length) {
      tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No access denials recorded.</td></tr>`;
      return;
    }

    tbody.innerHTML = denials.map(d => `
      <tr>
        <td><code>${escapeHtml(d.denialId)}</code></td>
        <td style="color: var(--text-muted); font-size: 12px;">${escapeHtml(d.timestamp)}</td>
        <td>
          <div><strong>User #${d.userId}</strong></div>
          <div style="font-size: 11px; color: var(--text-muted);">${escapeHtml(d.userEmail || '')}</div>
        </td>
        <td><code>${escapeHtml(d.permissionId)}</code></td>
        <td>${escapeHtml(d.resourceType || 'N/A')}:${escapeHtml(d.resourceId || 'N/A')}</td>
        <td><span class="badge badge-scope">${escapeHtml(d.scopeType || 'GLOBAL')}</span> ${d.scopeId ? `(${escapeHtml(d.scopeId)})` : ''}</td>
        <td><span class="badge badge-critical">${escapeHtml(d.denialReason)}</span></td>
        <td><code>${escapeHtml(d.clientIp || '127.0.0.1')}</code></td>
      </tr>
    `).join('');
  }

  // Simulator Form Submission
  const simForm = document.getElementById('simulation-form');
  if (simForm) {
    simForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const payload = {
        supportRole: document.getElementById('sim-role').value,
        requestedPermission: document.getElementById('sim-permission').value,
        scopeType: document.getElementById('sim-scope-type').value,
        scopeId: document.getElementById('sim-scope-id').value || null,
        resourceCompanyId: document.getElementById('sim-resource-company').value || null,
        resourceId: document.getElementById('sim-resource-id').value || null
      };

      try {
        const result = await AuthorizationGovernanceAPI.simulate(payload);
        displaySimulationResult(result);
      } catch (err) {
        alert('Simulation failed: ' + err.message);
      }
    });
  }

  function displaySimulationResult(result) {
    const box = document.getElementById('sim-result-box');
    const pill = document.getElementById('sim-verdict-pill');
    const reasonText = document.getElementById('sim-reason-text');
    const rulesList = document.getElementById('sim-rules-list');
    const guaranteesList = document.getElementById('sim-guarantees-list');

    if (!box) return;
    box.style.display = 'block';

    if (result.allowed) {
      pill.textContent = 'PERMITTED';
      pill.className = 'status-indicator-pill pill-permitted';
      reasonText.style.color = 'var(--accent-emerald)';
    } else {
      pill.textContent = 'DENIED';
      pill.className = 'status-indicator-pill pill-denied';
      reasonText.style.color = 'var(--accent-rose)';
    }

    reasonText.textContent = result.reason || 'Decision calculated.';

    rulesList.innerHTML = (result.appliedRules || []).map(r => `<li>${escapeHtml(r)}</li>`).join('');
    guaranteesList.innerHTML = (result.securityGuarantees || []).map(g => `<li>${escapeHtml(g)}</li>`).join('');
    box.scrollIntoView({ behavior: 'smooth' });
  }

  // Filter Listeners
  document.getElementById('filter-perm-search')?.addEventListener('input', () => renderPermissions(allPermissions));
  document.getElementById('filter-perm-domain')?.addEventListener('change', () => renderPermissions(allPermissions));
  document.getElementById('filter-perm-sensitivity')?.addEventListener('change', () => renderPermissions(allPermissions));

  // Action Buttons
  document.getElementById('btn-refresh')?.addEventListener('click', () => {
    loadAllData();
  });

  document.getElementById('btn-evict-cache')?.addEventListener('click', async () => {
    if (!confirm('Are you sure you want to flush the in-memory decision cache?')) return;
    try {
      const res = await AuthorizationGovernanceAPI.evictCache();
      alert(res.message || 'Cache evicted successfully');
    } catch (e) {
      alert('Failed to flush cache: ' + e.message);
    }
  });

  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  // Initial Load
  loadAllData();
});

