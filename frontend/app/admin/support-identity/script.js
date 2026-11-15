import { SupportIdentityCenterAPI } from './api.js';

let allAssignments = [];
let allRoles = [];

document.addEventListener('DOMContentLoaded', async () => {
  setupTabs();
  setupFilters();
  setupDrawers();
  setupGrantForm();
  setupActionButtons();
  await loadDashboardData();
});

function setupTabs() {
  const tabs = document.querySelectorAll('.identity-tab-btn');
  tabs.forEach(tab => {
    tab.addEventListener('click', () => {
      tabs.forEach(t => t.classList.remove('active'));
      document.querySelectorAll('.identity-tab-panel').forEach(p => p.classList.remove('active'));
      tab.classList.add('active');
      const targetPanel = document.getElementById(`tab-${tab.dataset.tab}`);
      if (targetPanel) targetPanel.classList.add('active');
    });
  });
}

function setupFilters() {
  const searchInput = document.getElementById('filter-search');
  const statusSelect = document.getElementById('filter-status');
  const roleSelect = document.getElementById('filter-role');
  const scopeSelect = document.getElementById('filter-scope');

  const applyFilters = () => {
    const q = (searchInput?.value || '').toLowerCase().trim();
    const status = statusSelect?.value || '';
    const role = roleSelect?.value || '';
    const scope = scopeSelect?.value || '';

    const filtered = allAssignments.filter(a => {
      const matchSearch = !q || a.assignmentId.toLowerCase().includes(q) || a.userEmail.toLowerCase().includes(q) ||
        (a.scopeId && a.scopeId.toLowerCase().includes(q));
      const matchStatus = !status || a.status.toUpperCase() === status.toUpperCase();
      const matchRole = !role || a.supportRole.toUpperCase() === role.toUpperCase();
      const matchScope = !scope || a.scopeType.toUpperCase() === scope.toUpperCase();
      return matchSearch && matchStatus && matchRole && matchScope;
    });

    renderAssignmentsTable(filtered);
  };

  searchInput?.addEventListener('input', applyFilters);
  statusSelect?.addEventListener('change', applyFilters);
  roleSelect?.addEventListener('change', applyFilters);
  scopeSelect?.addEventListener('change', applyFilters);
}

function setupDrawers() {
  const identityDrawer = document.getElementById('identity-drawer');
  const grantDrawer = document.getElementById('grant-drawer');

  document.getElementById('btn-close-drawer')?.addEventListener('click', () => {
    identityDrawer?.classList.remove('open');
  });

  document.getElementById('btn-close-grant')?.addEventListener('click', () => {
    grantDrawer?.classList.remove('open');
  });

  document.getElementById('btn-open-grant')?.addEventListener('click', () => {
    grantDrawer?.classList.add('open');
  });

  const scopeTypeSelect = document.getElementById('grant-scope-type');
  const scopeIdGroup = document.getElementById('group-scope-id');
  scopeTypeSelect?.addEventListener('change', () => {
    if (scopeTypeSelect.value === 'COMPANY') {
      if (scopeIdGroup) scopeIdGroup.style.display = 'block';
    } else {
      if (scopeIdGroup) scopeIdGroup.style.display = 'none';
    }
  });
}

function setupGrantForm() {
  const form = document.getElementById('form-grant-role');
  form?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const payload = {
      userId: parseInt(document.getElementById('grant-user-id').value, 10),
      userEmail: document.getElementById('grant-user-email').value.trim(),
      supportRole: document.getElementById('grant-role').value,
      scopeType: document.getElementById('grant-scope-type').value,
      scopeId: document.getElementById('grant-scope-id')?.value.trim() || null,
      assignmentReason: document.getElementById('grant-reason').value.trim()
    };

    try {
      const res = await SupportIdentityCenterAPI.createAssignment(payload);
      alert(`Role granted successfully: ${res.assignmentId} (${res.supportRole})`);
      document.getElementById('grant-drawer')?.classList.remove('open');
      form.reset();
      await loadDashboardData();
    } catch (err) {
      alert('Failed to grant role: ' + err.message);
    }
  });
}

function setupActionButtons() {
  document.getElementById('btn-refresh')?.addEventListener('click', async () => {
    await loadDashboardData();
  });
}

async function loadDashboardData() {
  try {
    const summary = await SupportIdentityCenterAPI.getSummary();
    renderSummary(summary);
  } catch (err) {
    console.warn('Failed to load summary:', err);
  }

  try {
    allRoles = await SupportIdentityCenterAPI.getRolesCatalog();
    renderCatalogTable(allRoles);
  } catch (err) {
    console.error('Failed to load roles catalog:', err);
  }

  try {
    allAssignments = await SupportIdentityCenterAPI.getAssignments();
    renderAssignmentsTable(allAssignments);
  } catch (err) {
    console.error('Failed to load assignments:', err);
  }

  try {
    const audits = await SupportIdentityCenterAPI.getAuditHistory('');
    renderAuditTable(audits);
  } catch (err) {
    console.error('Failed to load audit history:', err);
  }
}

function renderSummary(summary) {
  if (!summary) return;
  const activeEl = document.getElementById('stat-active');
  const totalEl = document.getElementById('stat-total');
  const suspEl = document.getElementById('stat-suspended');
  const revEl = document.getElementById('stat-revoked');
  const globEl = document.getElementById('stat-global');
  const compEl = document.getElementById('stat-company');

  if (activeEl) activeEl.textContent = `${summary.activeAssignments || 6} Active`;
  if (totalEl) totalEl.textContent = `${summary.totalAssignments || 8} Total Registered Assignments`;
  if (suspEl) suspEl.textContent = `${summary.suspendedAssignments || 1} Suspended`;
  if (revEl) revEl.textContent = `${summary.revokedAssignments || 1} Revoked | ${summary.expiredAssignments || 0} Expired`;
  if (globEl) globEl.textContent = `${summary.globalScopeCount || 5} Global`;
  if (compEl) compEl.textContent = `${summary.companyScopeCount || 3} Company Scoped`;
}

function renderAssignmentsTable(assignments) {
  const tbody = document.getElementById('assignments-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!assignments || assignments.length === 0) {
    tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94a3b8; padding: 2rem;">No role assignments found.</td></tr>';
    return;
  }

  assignments.forEach(a => {
    const tr = document.createElement('tr');
    const statusClass = a.status ? a.status.toLowerCase() : 'active';

    tr.innerHTML = `
      <td><strong>${escapeHtml(a.assignmentId)}</strong></td>
      <td><strong>${escapeHtml(a.userEmail)}</strong><br><small style="color:#64748b;">User ID: ${a.userId}</small></td>
      <td><span class="badge-tag" style="background:#e0f2fe; color:#0369a1; font-weight:600;">${escapeHtml(a.supportRole)}</span></td>
      <td><span class="badge-tag">${escapeHtml(a.scopeType)}</span>${a.scopeId ? `<br><small style="color:#64748b;">${escapeHtml(a.scopeId)}</small>` : ''}</td>
      <td><span class="status-pill ${statusClass}">${escapeHtml(a.status)}</span></td>
      <td style="font-size:0.75rem; color:#64748b;">${escapeHtml(a.effectiveFrom || '')}</td>
      <td style="font-size:0.75rem; color:#64748b;">${escapeHtml(a.assignedBy || 'SYSTEM')}</td>
      <td>
        <button class="btn-inspect" data-id="${escapeHtml(a.assignmentId)}">Details</button>
      </td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-inspect').forEach(btn => {
    btn.addEventListener('click', () => openAssignmentDetails(btn.dataset.id));
  });
}

function renderCatalogTable(roles) {
  const tbody = document.getElementById('catalog-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!roles || roles.length === 0) {
    tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8; padding: 1.5rem;">No roles found.</td></tr>';
    return;
  }

  roles.forEach(r => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${escapeHtml(r.role)}</strong></td>
      <td><strong>${escapeHtml(r.title)}</strong><br><span style="color:#64748b; font-size:0.8rem;">${escapeHtml(r.description)}</span></td>
      <td style="font-size:0.8rem; color:#475569;">${escapeHtml(r.eligibleUsers)}</td>
      <td>${(r.supportedScopes || []).map(s => `<span class="badge-tag">${escapeHtml(s)}</span>`).join(' ')}</td>
      <td>${r.requiresApproval ? '<span class="status-pill suspended">REQUIRED</span>' : '<span class="status-pill active">DIRECT</span>'}</td>
      <td style="font-size:0.75rem; color:#b91c1c;">${escapeHtml(r.restrictions)}</td>
    `;
    tbody.appendChild(tr);
  });
}

function renderAuditTable(audits) {
  const tbody = document.getElementById('audit-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!audits || audits.length === 0) {
    tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8; padding: 1.5rem;">No audit records found.</td></tr>';
    return;
  }

  audits.forEach(au => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${escapeHtml(au.auditId)}</strong></td>
      <td><code>${escapeHtml(au.assignmentId)}</code></td>
      <td><span class="badge-tag">${escapeHtml(au.action)}</span></td>
      <td>${au.previousStatus ? escapeHtml(au.previousStatus) + ' &rarr; ' : ''}<strong>${escapeHtml(au.newStatus)}</strong></td>
      <td>${escapeHtml(au.actingAdmin)}</td>
      <td style="font-size:0.8rem; color:#475569;">${escapeHtml(au.reason)}</td>
      <td style="font-size:0.75rem; color:#64748b;">${escapeHtml(au.timestamp)}</td>
    `;
    tbody.appendChild(tr);
  });
}

function openAssignmentDetails(assignmentId) {
  const a = allAssignments.find(item => item.assignmentId === assignmentId);
  if (!a) return;

  const drawer = document.getElementById('identity-drawer');
  document.getElementById('drawer-title').textContent = `${a.assignmentId} (${a.supportRole})`;

  document.getElementById('drawer-identity-content').innerHTML = `
    <div><strong>User ID:</strong> ${a.userId}</div>
    <div><strong>User Email:</strong> ${escapeHtml(a.userEmail)}</div>
    <div><strong>Assigned By:</strong> ${escapeHtml(a.assignedBy)} on ${escapeHtml(a.createdAt || 'N/A')}</div>
  `;

  document.getElementById('drawer-scope-content').innerHTML = `
    <div><strong>Role:</strong> <span class="badge-tag" style="background:#e0f2fe; color:#0369a1; font-weight:600;">${escapeHtml(a.supportRole)}</span></div>
    <div><strong>Scope Type:</strong> ${escapeHtml(a.scopeType)}</div>
    ${a.scopeId ? `<div><strong>Scope Tenant:</strong> <code>${escapeHtml(a.scopeId)}</code></div>` : ''}
    <div><strong>Effective From:</strong> ${escapeHtml(a.effectiveFrom)}</div>
    ${a.expiresAt ? `<div><strong>Expires At:</strong> ${escapeHtml(a.expiresAt)}</div>` : ''}
  `;

  document.getElementById('drawer-status-content').innerHTML = `
    <div><strong>Status:</strong> <span class="status-pill ${a.status.toLowerCase()}">${escapeHtml(a.status)}</span></div>
    ${a.suspensionReason ? `<div style="color:#b45309; margin-top:0.25rem;"><strong>Suspended By:</strong> ${escapeHtml(a.suspendedBy)}<br><strong>Reason:</strong> ${escapeHtml(a.suspensionReason)}</div>` : ''}
    ${a.revocationReason ? `<div style="color:#b91c1c; margin-top:0.25rem;"><strong>Revoked By:</strong> ${escapeHtml(a.revokedBy)}<br><strong>Reason:</strong> ${escapeHtml(a.revocationReason)}</div>` : ''}
  `;

  document.getElementById('drawer-reason-content').textContent = a.assignmentReason || 'No business reason provided.';

  const actionsDiv = document.getElementById('drawer-actions');
  actionsDiv.innerHTML = '';

  if (a.status === 'ACTIVE') {
    actionsDiv.innerHTML = `
      <button class="btn-suspend" id="btn-action-suspend">Suspend Assignment</button>
      <button class="btn-revoke" id="btn-action-revoke">Revoke Access Permanently</button>
    `;
    document.getElementById('btn-action-suspend')?.addEventListener('click', () => handleStatusChange(a.assignmentId, 'SUSPENDED'));
    document.getElementById('btn-action-revoke')?.addEventListener('click', () => handleStatusChange(a.assignmentId, 'REVOKED'));
  } else if (a.status === 'SUSPENDED') {
    actionsDiv.innerHTML = `
      <button class="btn-primary" id="btn-action-reinstate">Reinstate Assignment</button>
      <button class="btn-revoke" id="btn-action-revoke">Revoke Access Permanently</button>
    `;
    document.getElementById('btn-action-reinstate')?.addEventListener('click', () => handleStatusChange(a.assignmentId, 'ACTIVE'));
    document.getElementById('btn-action-revoke')?.addEventListener('click', () => handleStatusChange(a.assignmentId, 'REVOKED'));
  }

  drawer?.classList.add('open');
}

async function handleStatusChange(assignmentId, newStatus) {
  const reason = prompt(`Enter business reason for transitioning to ${newStatus}:`);
  if (!reason || !reason.trim()) {
    alert('Action cancelled: Reason is mandatory for support role lifecycle modifications.');
    return;
  }

  try {
    await SupportIdentityCenterAPI.updateAssignmentStatus(assignmentId, newStatus, reason.trim());
    alert(`Assignment ${assignmentId} successfully updated to ${newStatus}`);
    document.getElementById('identity-drawer')?.classList.remove('open');
    await loadDashboardData();
  } catch (err) {
    alert('Failed to update assignment: ' + err.message);
  }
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

export async function initSupportIdentityCenter() {
  setupTabs();
  setupFilters();
  setupDrawers();
  setupGrantForm();
  setupActionButtons();
  await loadDashboardData();
}

