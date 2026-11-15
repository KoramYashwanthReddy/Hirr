import { TeamGovernanceAPI } from './api.js';

document.addEventListener('DOMContentLoaded', () => {
  let allTeams = [];
  let allMemberships = [];
  let currentActiveTeam = null;

  // Tabs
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
  async function loadData() {
    try {
      const [summary, teams] = await Promise.all([
        TeamGovernanceAPI.getSummary(),
        TeamGovernanceAPI.getTeams()
      ]);

      allTeams = teams || [];
      renderKPIs(summary);
      renderTeams(allTeams);
      loadAllMemberships();
      loadAuditLog();
    } catch (e) {
      console.error('Failed to load team governance data:', e);
    }
  }

  function renderKPIs(summary) {
    if (!summary) return;
    document.getElementById('kpi-total-teams').textContent = summary.totalTeams || 0;
    document.getElementById('kpi-active-teams').textContent = summary.activeTeams || 0;
    document.getElementById('kpi-total-memberships').textContent = summary.totalMemberships || 0;
    document.getElementById('kpi-active-memberships').textContent = summary.activeMemberships || 0;
  }

  function renderTeams(teams) {
    const tbody = document.getElementById('teams-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('filter-team-search')?.value || '').toLowerCase();
    const deptFilter = document.getElementById('filter-team-department')?.value || '';
    const scopeFilter = document.getElementById('filter-team-scope')?.value || '';
    const statusFilter = document.getElementById('filter-team-status')?.value || '';

    const filtered = teams.filter(t => {
      const matchSearch = !searchTerm ||
        t.teamId.toLowerCase().includes(searchTerm) ||
        t.name.toLowerCase().includes(searchTerm) ||
        (t.description || '').toLowerCase().includes(searchTerm);
      const matchDept = !deptFilter || t.department === deptFilter;
      const matchScope = !scopeFilter || t.scopeType === scopeFilter;
      const matchStatus = !statusFilter || t.status === statusFilter;
      return matchSearch && matchDept && matchScope && matchStatus;
    });

    document.getElementById('teams-count-badge').textContent = `Showing ${filtered.length} of ${teams.length} teams`;

    if (!filtered.length) {
      tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No matching support teams found.</td></tr>`;
      return;
    }

    tbody.innerHTML = filtered.map(t => `
      <tr>
        <td><code>${escapeHtml(t.teamId)}</code></td>
        <td>
          <div style="font-weight: 600; color: var(--text-main);">${escapeHtml(t.name)}</div>
          <div style="font-size: 12px; color: var(--text-muted);">${escapeHtml(t.description)}</div>
        </td>
        <td><span class="badge badge-role">${escapeHtml(t.department)}</span></td>
        <td>
          <span class="badge ${t.scopeType === 'GLOBAL' ? 'badge-scope-global' : 'badge-scope-company'}">${escapeHtml(t.scopeType)}</span>
          ${t.scopeId ? `<span style="font-size: 11px; color: var(--text-muted);">(${escapeHtml(t.scopeId)})</span>` : ''}
        </td>
        <td>
          ${t.managerEmail ? `<div style="font-size: 12px;">${escapeHtml(t.managerEmail)}</div>` : '<span style="color: var(--text-muted); font-size: 11px;">Unassigned</span>'}
        </td>
        <td style="font-weight: 600; text-align: center;">${t.activeMemberCount || 0}</td>
        <td><span class="badge ${getStatusBadgeClass(t.status)}">${escapeHtml(t.status)}</span></td>
        <td>
          <button class="btn btn-secondary btn-view-team" data-team-id="${escapeHtml(t.teamId)}" style="padding: 4px 10px; font-size: 11px;">View Roster</button>
        </td>
      </tr>
    `).join('');

    // Attach row button listeners
    tbody.querySelectorAll('.btn-view-team').forEach(btn => {
      btn.addEventListener('click', () => openTeamDrawer(btn.dataset.teamId));
    });
  }

  function getStatusBadgeClass(status) {
    switch ((status || '').toUpperCase()) {
      case 'ACTIVE': return 'badge-active';
      case 'INACTIVE': return 'badge-inactive';
      case 'ARCHIVED': return 'badge-archived';
      case 'SUSPENDED': return 'badge-suspended';
      default: return 'badge-inactive';
    }
  }

  async function loadAllMemberships() {
    const tbody = document.getElementById('roster-table-body');
    if (!tbody) return;

    try {
      // Gather members across all teams
      const promises = allTeams.map(t => TeamGovernanceAPI.getTeamMembers(t.teamId));
      const results = await Promise.all(promises);
      allMemberships = results.flat();

      document.getElementById('roster-count-badge').textContent = `Total ${allMemberships.length} memberships`;

      if (!allMemberships.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No memberships found.</td></tr>`;
        return;
      }

      tbody.innerHTML = allMemberships.map(m => `
        <tr>
          <td><code>${escapeHtml(m.membershipId)}</code></td>
          <td>
            <strong>User #${m.userId}</strong>
            <div style="font-size: 11px; color: var(--text-muted);">${escapeHtml(m.userEmail)}</div>
          </td>
          <td>
            <strong>${escapeHtml(m.teamName || m.teamId)}</strong>
          </td>
          <td><span class="badge badge-role">${escapeHtml(m.teamRole)}</span></td>
          <td><span class="badge ${getStatusBadgeClass(m.status)}">${escapeHtml(m.status)}</span></td>
          <td style="font-size: 11px; color: var(--text-muted);">${escapeHtml(m.effectiveFrom || '—')}</td>
          <td style="font-size: 11px; color: var(--text-muted);">${escapeHtml(m.expiresAt || 'Indefinite')}</td>
          <td style="font-size: 12px; color: var(--text-muted);">${escapeHtml(m.reason || '—')}</td>
        </tr>
      `).join('');
    } catch (e) {
      tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--accent-rose);">Failed to load roster.</td></tr>`;
    }
  }

  async function loadAuditLog() {
    const tbody = document.getElementById('audit-table-body');
    if (!tbody) return;

    try {
      const fallback = await fetch('/src/main/resources/architecture/support-team-catalog.json').then(r => r.json());
      const records = fallback.auditRecords || [];

      if (!records.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No audit events recorded.</td></tr>`;
        return;
      }

      tbody.innerHTML = records.map(a => `
        <tr>
          <td><code>${escapeHtml(a.auditId)}</code></td>
          <td style="font-size: 11px; color: var(--text-muted);">${escapeHtml(a.timestamp)}</td>
          <td><span class="badge badge-role">${escapeHtml(a.entityType)}</span></td>
          <td><strong>${escapeHtml(a.action)}</strong></td>
          <td><code>${escapeHtml(a.teamId)}</code></td>
          <td>${escapeHtml(a.actingAdmin)}</td>
          <td style="font-size: 12px;">${escapeHtml(a.previousState)} &rarr; <strong>${escapeHtml(a.newState)}</strong></td>
          <td style="font-size: 12px; color: var(--text-muted);">${escapeHtml(a.reason)}</td>
        </tr>
      `).join('');
    } catch (e) {
      console.warn('Could not load audit log', e);
    }
  }

  // Team Detail Drawer
  async function openTeamDrawer(teamId) {
    const team = allTeams.find(t => t.teamId === teamId);
    if (!team) return;
    currentActiveTeam = team;

    document.getElementById('drawer-team-name').textContent = team.name;
    document.getElementById('drawer-team-id').textContent = team.teamId;
    document.getElementById('drawer-team-desc').textContent = team.description;
    document.getElementById('drawer-team-dept').textContent = team.department;
    document.getElementById('drawer-team-scope').textContent = `${team.scopeType} ${team.scopeId ? `(${team.scopeId})` : ''}`;
    
    const statusBadge = document.getElementById('drawer-team-status');
    statusBadge.textContent = team.status;
    statusBadge.className = `badge ${getStatusBadgeClass(team.status)}`;

    const toggleBtn = document.getElementById('btn-toggle-team-status');
    toggleBtn.textContent = team.status === 'ACTIVE' ? 'Deactivate Team' : 'Reactivate Team';

    document.getElementById('add-member-panel').style.display = 'none';

    await loadDrawerMembers(teamId);

    document.getElementById('drawer-overlay').classList.add('active');
    document.getElementById('team-drawer').classList.add('active');
  }

  async function loadDrawerMembers(teamId) {
    const tbody = document.getElementById('drawer-members-body');
    tbody.innerHTML = `<tr><td colspan="4" style="text-align: center;">Loading roster...</td></tr>`;

    try {
      const members = await TeamGovernanceAPI.getTeamMembers(teamId);
      if (!members.length) {
        tbody.innerHTML = `<tr><td colspan="4" style="text-align: center; color: var(--text-muted);">No agents currently assigned.</td></tr>`;
        return;
      }

      tbody.innerHTML = members.map(m => `
        <tr>
          <td>
            <strong>${escapeHtml(m.userEmail)}</strong>
            <div style="font-size: 10px; color: var(--text-muted);">ID #${m.userId}</div>
          </td>
          <td><span class="badge badge-role">${escapeHtml(m.teamRole)}</span></td>
          <td><span class="badge ${getStatusBadgeClass(m.status)}">${escapeHtml(m.status)}</span></td>
          <td>
            ${m.status === 'ACTIVE' 
              ? `<button class="btn btn-secondary btn-action-suspend" data-mem-id="${m.membershipId}" style="padding: 2px 6px; font-size: 10px;">Suspend</button>
                 <button class="btn btn-danger btn-action-remove" data-mem-id="${m.membershipId}" style="padding: 2px 6px; font-size: 10px;">Remove</button>`
              : m.status === 'SUSPENDED'
              ? `<button class="btn btn-primary btn-action-reinstate" data-mem-id="${m.membershipId}" style="padding: 2px 6px; font-size: 10px;">Reinstate</button>`
              : '<span style="color: var(--text-muted); font-size: 10px;">Terminal</span>'
            }
          </td>
        </tr>
      `).join('');

      // Wire member action buttons
      tbody.querySelectorAll('.btn-action-suspend').forEach(b => {
        b.addEventListener('click', () => updateMember(teamId, b.dataset.memId, 'SUSPENDED'));
      });
      tbody.querySelectorAll('.btn-action-reinstate').forEach(b => {
        b.addEventListener('click', () => updateMember(teamId, b.dataset.memId, 'ACTIVE'));
      });
      tbody.querySelectorAll('.btn-action-remove').forEach(b => {
        b.addEventListener('click', () => updateMember(teamId, b.dataset.memId, 'REMOVED'));
      });
    } catch (e) {
      tbody.innerHTML = `<tr><td colspan="4" style="text-align: center; color: var(--accent-rose);">Error loading members.</td></tr>`;
    }
  }

  async function updateMember(teamId, membershipId, newStatus) {
    const reason = prompt(`Enter business reason for transitioning membership to ${newStatus}:`, 'Operational staffing rotation');
    if (!reason || reason.trim().length < 10) {
      alert('Justification reason must be at least 10 characters.');
      return;
    }

    try {
      await TeamGovernanceAPI.updateMemberStatus(teamId, membershipId, newStatus, reason);
      await loadDrawerMembers(teamId);
      loadData();
    } catch (err) {
      alert('Failed to update membership: ' + err.message);
    }
  }

  // Drawer Close
  function closeDrawer() {
    document.getElementById('drawer-overlay').classList.remove('active');
    document.getElementById('team-drawer').classList.remove('active');
    currentActiveTeam = null;
  }

  document.getElementById('btn-close-drawer')?.addEventListener('click', closeDrawer);
  document.getElementById('drawer-overlay')?.addEventListener('click', closeDrawer);

  // Add Member Toggle
  document.getElementById('btn-open-add-member')?.addEventListener('click', () => {
    const panel = document.getElementById('add-member-panel');
    panel.style.display = panel.style.display === 'none' ? 'block' : 'none';
  });

  document.getElementById('btn-cancel-add-member')?.addEventListener('click', () => {
    document.getElementById('add-member-panel').style.display = 'none';
  });

  // Add Member Form
  document.getElementById('add-member-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!currentActiveTeam) return;

    const payload = {
      userId: parseInt(document.getElementById('mem-user-id').value, 10),
      userEmail: document.getElementById('mem-user-email').value,
      teamRole: document.getElementById('mem-role').value,
      reason: document.getElementById('mem-reason').value
    };

    try {
      await TeamGovernanceAPI.addTeamMember(currentActiveTeam.teamId, payload);
      document.getElementById('add-member-form').reset();
      document.getElementById('add-member-panel').style.display = 'none';
      await loadDrawerMembers(currentActiveTeam.teamId);
      loadData();
    } catch (err) {
      alert('Failed to add member: ' + err.message);
    }
  });

  // Toggle Team Status
  document.getElementById('btn-toggle-team-status')?.addEventListener('click', async () => {
    if (!currentActiveTeam) return;
    const targetStatus = currentActiveTeam.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    const reason = prompt(`Enter reason to transition team to ${targetStatus}:`, 'Operational schedule adjustment');
    if (!reason || reason.trim().length < 10) return;

    try {
      await TeamGovernanceAPI.updateTeamStatus(currentActiveTeam.teamId, targetStatus, reason);
      closeDrawer();
      loadData();
    } catch (err) {
      alert('Status update failed: ' + err.message);
    }
  });

  // Archive Team
  document.getElementById('btn-archive-team')?.addEventListener('click', async () => {
    if (!currentActiveTeam) return;
    if (!confirm('Are you sure you want to ARCHIVE this team? Archived teams cannot accept new members or workload.')) return;
    const reason = prompt('Enter justification for archiving team:', 'Team disbanded permanently');
    if (!reason || reason.trim().length < 10) return;

    try {
      await TeamGovernanceAPI.updateTeamStatus(currentActiveTeam.teamId, 'ARCHIVED', reason);
      closeDrawer();
      loadData();
    } catch (err) {
      alert('Archive failed: ' + err.message);
    }
  });

  // Create Team Modal
  const createModal = document.getElementById('create-team-modal');
  document.getElementById('btn-open-create-team')?.addEventListener('click', () => {
    createModal.classList.add('active');
  });

  function closeModal() {
    createModal.classList.remove('active');
  }

  document.getElementById('btn-close-modal')?.addEventListener('click', closeModal);
  document.getElementById('btn-cancel-modal')?.addEventListener('click', closeModal);

  document.getElementById('team-scope-type')?.addEventListener('change', (e) => {
    const scopeGroup = document.getElementById('group-scope-id');
    if (e.target.value === 'COMPANY') {
      scopeGroup.style.display = 'block';
    } else {
      scopeGroup.style.display = 'none';
    }
  });

  document.getElementById('create-team-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const mgrVal = document.getElementById('team-manager-id').value;
    const payload = {
      name: document.getElementById('team-name').value,
      description: document.getElementById('team-description').value,
      department: document.getElementById('team-dept').value,
      scopeType: document.getElementById('team-scope-type').value,
      scopeId: document.getElementById('team-scope-id').value || null,
      managerUserId: mgrVal ? parseInt(mgrVal, 10) : null,
      reason: document.getElementById('team-reason').value
    };

    try {
      await TeamGovernanceAPI.createTeam(payload);
      closeModal();
      document.getElementById('create-team-form').reset();
      loadData();
    } catch (err) {
      alert('Failed to create team: ' + err.message);
    }
  });

  // Filters
  document.getElementById('filter-team-search')?.addEventListener('input', () => renderTeams(allTeams));
  document.getElementById('filter-team-department')?.addEventListener('change', () => renderTeams(allTeams));
  document.getElementById('filter-team-scope')?.addEventListener('change', () => renderTeams(allTeams));
  document.getElementById('filter-team-status')?.addEventListener('change', () => renderTeams(allTeams));
  document.getElementById('btn-refresh')?.addEventListener('click', loadData);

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
  loadData();
});

