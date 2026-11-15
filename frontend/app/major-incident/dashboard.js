import {
  getMajorIncidentOverview,
  searchMajorIncidents,
  createMajorIncident,
  getMajorIncidentById,
  updateMajorIncident,
  changeIncidentSeverity,
  transitionIncidentStatus,
  assignIncidentCommander,
  resolveMajorIncident,
  closeMajorIncident,
  cancelMajorIncident,
  linkSupportCase,
  unlinkSupportCase,
  getLinkedCases,
  getIncidentTimeline,
  createIncidentTask,
  getIncidentTasks,
  completeIncidentTask,
  addIncidentNote,
  getIncidentNotes,
  linkRelatedIncident,
  getIncidentRelationships,
  getAssignmentHistory,
  // Module 77 APIs
  getImpactAssessment,
  createImpactAssessment,
  updateImpactAssessment,
  addImpactDimension,
  removeImpactDimension,
  associateAffectedCompany,
  removeAffectedCompany,
  attachImpactEvidence,
  verifyImpactAssessment,
  reopenImpactAssessment,
  getImpactAssessmentHistory,
  getImpactDashboardMetrics,
  requestDepartmentParticipation,
  getDepartmentParticipations,
  updateDepartmentParticipation,
  createResponseRequest,
  getResponseRequests,
  getResponseRequestById,
  assignResponseRequest,
  updateResponseRequestStatus,
  recordResponseRequestBlocker,
  submitResponseRequest,
  addResponseDependency,
  removeResponseDependency,
  getCoordinationSummary
} from './dashboard.api.js';

// Application State
const state = {
  incidents: [],
  kpis: null,
  activeIncident: null,
  activeIncidentId: null,
  impactAssessment: null,
  departmentParticipations: [],
  responseRequests: [],
  coordinationSummary: null,
  filters: {
    status: '',
    severity: '',
    category: '',
    search: ''
  }
};

// Toast notification helper
function showToast(message, type = 'info') {
  const container = document.getElementById('toast-container');
  if (!container) return;
  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;
  toast.textContent = message;
  container.appendChild(toast);
  setTimeout(() => {
    toast.remove();
  }, 4000);
}

// Modal helper
function openModal(modalId) {
  const modal = document.getElementById(modalId);
  if (modal) {
    modal.classList.add('active');
  }
}

function closeModal(modalId) {
  const modal = typeof modalId === 'string' ? document.getElementById(modalId) : modalId;
  if (modal) {
    modal.classList.remove('active');
    const form = modal.querySelector('form');
    if (form) form.reset();
  }
}

function closeAllModals() {
  document.querySelectorAll('.modal-backdrop').forEach(modal => {
    modal.classList.remove('active');
  });
}

// Drawer helper
function openDrawer() {
  document.getElementById('drawer-incident-detail')?.classList.add('active');
  document.getElementById('drawer-backdrop')?.classList.add('active');
}

function closeDrawer() {
  document.getElementById('drawer-incident-detail')?.classList.remove('active');
  document.getElementById('drawer-backdrop')?.classList.remove('active');
  state.activeIncident = null;
  state.activeIncidentId = null;
}

// Helpers for badges
function getSeverityBadge(severity) {
  const sev = severity || 'SEV4';
  const cls = sev.toLowerCase();
  return `<span class="badge badge-${cls}">${sev}</span>`;
}

function getPriorityBadge(priority) {
  const pri = priority || 'P3_MEDIUM';
  const pCls = pri.split('_')[0].toLowerCase();
  return `<span class="badge badge-${pCls}">${pri}</span>`;
}

function getStatusBadge(status) {
  const st = status || 'DECLARED';
  const cls = st.toLowerCase();
  return `<span class="badge badge-status-${cls}">${st}</span>`;
}

function formatDate(isoString) {
  if (!isoString) return '-';
  try {
    const d = new Date(isoString);
    return d.toLocaleString(undefined, {
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  } catch {
    return isoString;
  }
}

// Load KPIs
async function loadOverviewKPIs() {
  try {
    const kpis = await getMajorIncidentOverview();
    state.kpis = kpis;
    document.getElementById('kpi-total-incidents').textContent = kpis.totalIncidents ?? 0;
    document.getElementById('kpi-active-incidents').textContent = kpis.activeIncidents ?? 0;
    document.getElementById('kpi-sev1-critical').textContent = kpis.sev1Critical ?? 0;
    document.getElementById('kpi-sev2-high').textContent = kpis.sev2High ?? 0;
    document.getElementById('kpi-in-triage').textContent = kpis.inTriage ?? 0;
    document.getElementById('kpi-unassigned-commander').textContent = kpis.unassignedCommander ?? 0;
    document.getElementById('kpi-monitoring').textContent = kpis.monitoring ?? 0;
    document.getElementById('kpi-resolved-24h').textContent = kpis.resolvedLast24Hours ?? 0;
  } catch (err) {
    console.error('Failed to load KPIs:', err);
  }
}

// Load Incidents Table
async function loadIncidents() {
  const tbody = document.getElementById('tbody-major-incidents');
  try {
    const result = await searchMajorIncidents({
      status: state.filters.status,
      severity: state.filters.severity,
      category: state.filters.category,
      q: state.filters.search
    });

    state.incidents = result.content || [];

    if (state.incidents.length === 0) {
      tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 32px; color: var(--text-muted);">No major incidents found matching the filter criteria.</td></tr>`;
      return;
    }

    tbody.innerHTML = state.incidents.map(inc => `
      <tr data-incident-id="${inc.id}">
        <td>
          <div style="font-weight:700; color:var(--accent-rose); font-family:monospace; font-size:12px;">${inc.incidentReference}</div>
          <div style="font-weight:600; color:var(--text-primary); margin-top:2px;">${inc.title}</div>
        </td>
        <td>${getSeverityBadge(inc.severity)}</td>
        <td>${getPriorityBadge(inc.priority)}</td>
        <td>${getStatusBadge(inc.status)}</td>
        <td><span style="font-size:11px; color:var(--text-muted);">${inc.category || '-'}</span></td>
        <td>
          <span style="font-size:12px; font-weight:600; color:${inc.incidentCommander ? 'var(--text-primary)' : 'var(--accent-amber)'};">
            ${inc.incidentCommander || 'Unassigned'}
          </span>
        </td>
        <td>
          <span class="badge" style="background:var(--bg-tertiary); color:var(--text-secondary);">
            ${inc.linkedCaseCount ?? 0}
          </span>
        </td>
        <td style="font-size:12px; color:var(--text-muted);">${formatDate(inc.declaredAt)}</td>
        <td>
          <button class="btn btn-outline btn-sm btn-view-incident" data-id="${inc.id}">View</button>
        </td>
      </tr>
    `).join('');

    // Attach row click listeners
    tbody.querySelectorAll('tr').forEach(row => {
      row.addEventListener('click', (e) => {
        const id = row.getAttribute('data-incident-id');
        if (id) loadIncidentDetail(id);
      });
    });
  } catch (err) {
    console.error('Failed to load incidents:', err);
    tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:32px; color:var(--danger);">Failed to load incidents. Please refresh.</td></tr>`;
  }
}

// Load Incident Detail into Drawer
async function loadIncidentDetail(incidentId) {
  try {
    const detail = await getMajorIncidentById(incidentId);
    state.activeIncident = detail;
    state.activeIncidentId = detail.id;

    // Header info
    document.getElementById('drawer-incident-ref').textContent = detail.incidentReference;
    document.getElementById('drawer-incident-title').textContent = detail.title;
    document.getElementById('drawer-badge-severity').innerHTML = getSeverityBadge(detail.severity);
    document.getElementById('drawer-badge-priority').innerHTML = getPriorityBadge(detail.priority);
    document.getElementById('drawer-badge-status').innerHTML = getStatusBadge(detail.status);
    document.getElementById('drawer-badge-category').textContent = detail.category;

    // Tab counts
    document.getElementById('drawer-count-cases').textContent = (detail.linkedCases || []).length;
    document.getElementById('drawer-count-timeline').textContent = (detail.timeline || []).length;
    document.getElementById('drawer-count-tasks').textContent = (detail.tasks || []).length;
    document.getElementById('drawer-count-notes').textContent = (detail.internalNotes || []).length;
    document.getElementById('drawer-count-relationships').textContent = (detail.relationships || []).length;

    // Overview Tab
    document.getElementById('drawer-val-commander').textContent = detail.incidentCommander || 'Unassigned';
    document.getElementById('drawer-val-commander-assigned-at').textContent = formatDate(detail.commanderAssignedAt);
    document.getElementById('drawer-val-declared-by').textContent = detail.declaredBy || '-';
    document.getElementById('drawer-val-declared-at').textContent = formatDate(detail.declaredAt);
    document.getElementById('drawer-val-version').textContent = detail.version ?? 0;
    document.getElementById('drawer-val-target-resolution').textContent = formatDate(detail.targetResolutionAt);
    document.getElementById('drawer-val-description').textContent = detail.description || '-';
    document.getElementById('drawer-val-impact').textContent = detail.impactAssessment || 'No impact assessment registered.';
    document.getElementById('drawer-val-business-units').textContent = detail.affectedBusinessUnits || 'None specified';
    document.getElementById('drawer-val-services').textContent = detail.affectedServices || 'None specified';
    document.getElementById('drawer-val-root-cause').textContent = detail.rootCauseSummary || 'Root cause investigation underway.';
    document.getElementById('drawer-val-mitigation').textContent = detail.mitigationSummary || 'Mitigation steps pending.';

    // Render Linked Cases
    renderLinkedCases(detail.linkedCases || []);

    // Render Timeline
    renderTimeline(detail.timeline || []);

    // Render Tasks
    renderTasks(detail.tasks || []);

    // Render Notes
    renderNotes(detail.internalNotes || []);

    // Render Relationships
    renderRelationships(detail.relationships || []);

    // Render Assignment History
    renderAssignmentHistory(detail.assignmentHistory || []);

    // Module 77: Customer Impact & Cross-Department Response
    loadCustomerImpact(detail.id);
    loadCrossDepartmentResponse(detail.id);

    openDrawer();
  } catch (err) {
    console.error('Failed to load incident detail:', err);
    showToast('Failed to load incident detail: ' + err.message, 'error');
  }
}

// Renderers for Subtabs
function renderLinkedCases(cases) {
  const tbody = document.getElementById('tbody-linked-cases');
  if (!cases || cases.length === 0) {
    tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--text-muted); padding:16px;">No support cases linked to this incident.</td></tr>`;
    return;
  }
  tbody.innerHTML = cases.map(c => `
    <tr>
      <td style="font-weight:700; font-family:monospace; color:var(--accent-rose);">${c.caseReference}</td>
      <td style="font-weight:600;">${c.caseTitle}</td>
      <td>${c.caseSeverity ? `<span class="badge" style="background:var(--bg-tertiary);">${c.caseSeverity}</span>` : '-'}</td>
      <td>${c.caseStatus ? `<span class="badge" style="background:var(--bg-tertiary);">${c.caseStatus}</span>` : '-'}</td>
      <td style="font-size:12px; color:var(--text-secondary);">${c.linkReason}</td>
      <td style="font-size:12px; color:var(--text-muted);">${c.linkedBy}</td>
      <td>
        <button class="btn btn-danger btn-sm btn-unlink-case" data-link-id="${c.id}">Unlink</button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.btn-unlink-case').forEach(btn => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      const linkId = btn.getAttribute('data-link-id');
      if (confirm('Unlink this support case from the incident?')) {
        try {
          await unlinkSupportCase(state.activeIncidentId, linkId);
          showToast('Case unlinked successfully', 'success');
          loadIncidentDetail(state.activeIncidentId);
          loadIncidents();
        } catch (err) {
          showToast('Failed to unlink case: ' + err.message, 'error');
        }
      }
    });
  });
}

function renderTimeline(events) {
  const container = document.getElementById('timeline-container');
  if (!events || events.length === 0) {
    container.innerHTML = `<div style="color:var(--text-muted); font-size:13px;">No timeline events recorded.</div>`;
    return;
  }
  container.innerHTML = events.map(ev => `
    <div class="timeline-item">
      <div class="timeline-dot"></div>
      <div class="timeline-content">
        <div class="timeline-header">
          <span class="timeline-type">${ev.eventType}</span>
          <span class="timeline-time">${formatDate(ev.occurredAt)} • ${ev.createdBy}</span>
        </div>
        <div class="timeline-summary">${ev.summary}</div>
        ${ev.details ? `<div style="font-size:11px; color:var(--text-muted); margin-top:4px; font-family:monospace;">${ev.details}</div>` : ''}
      </div>
    </div>
  `).join('');
}

function renderTasks(tasks) {
  const tbody = document.getElementById('tbody-incident-tasks');
  if (!tasks || tasks.length === 0) {
    tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--text-muted); padding:16px;">No operational tasks created.</td></tr>`;
    return;
  }
  tbody.innerHTML = tasks.map(t => `
    <tr>
      <td style="font-family:monospace; font-weight:700; font-size:12px;">${t.taskReference}</td>
      <td style="font-weight:600;">${t.title}</td>
      <td>${getPriorityBadge(t.priority)}</td>
      <td><span class="badge" style="background:${t.status === 'DONE' ? 'rgba(16,185,129,0.2)' : 'rgba(59,130,246,0.2)'}; color:${t.status === 'DONE' ? '#34d399' : '#60a5fa'};">${t.status}</span></td>
      <td style="font-size:12px;">${t.assignee || 'Unassigned'}</td>
      <td style="font-size:12px; color:var(--text-muted);">${formatDate(t.dueAt)}</td>
      <td>
        ${t.status !== 'DONE' ? `<button class="btn btn-success btn-sm btn-complete-task" data-task-id="${t.id}">Done</button>` : '<span style="color:var(--accent-emerald); font-weight:700; font-size:11px;">Completed</span>'}
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.btn-complete-task').forEach(btn => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      const taskId = btn.getAttribute('data-task-id');
      try {
        await completeIncidentTask(state.activeIncidentId, taskId, { completionNotes: 'Marked completed in UI' });
        showToast('Task marked complete', 'success');
        loadIncidentDetail(state.activeIncidentId);
      } catch (err) {
        showToast('Failed to complete task: ' + err.message, 'error');
      }
    });
  });
}

function renderNotes(notes) {
  const container = document.getElementById('notes-container');
  if (!notes || notes.length === 0) {
    container.innerHTML = `<div style="color:var(--text-muted); font-size:13px;">No operational notes recorded.</div>`;
    return;
  }
  container.innerHTML = notes.map(n => `
    <div style="background:var(--bg-tertiary); border:1px solid var(--border-color); border-radius:var(--radius-sm); padding:12px 14px;">
      <div style="display:flex; justify-content:space-between; margin-bottom:6px; font-size:12px;">
        <span style="font-weight:700; color:var(--text-primary);">${n.author}</span>
        <span style="color:var(--text-muted);">${formatDate(n.createdAt)}</span>
      </div>
      <div style="font-size:13px; color:var(--text-secondary); white-space:pre-wrap; line-height:1.5;">${n.content}</div>
    </div>
  `).join('');
}

function renderRelationships(rels) {
  const tbody = document.getElementById('tbody-relationships');
  if (!rels || rels.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--text-muted); padding:16px;">No related incidents linked.</td></tr>`;
    return;
  }
  tbody.innerHTML = rels.map(r => `
    <tr>
      <td><span class="badge" style="background:var(--bg-tertiary); color:var(--accent-cyan);">${r.relationshipType}</span></td>
      <td style="font-weight:700; font-family:monospace; color:var(--text-primary);">${r.targetIncidentReference || ('ID ' + r.targetIncidentId)}</td>
      <td style="font-size:12px; color:var(--text-secondary);">${r.reason || '-'}</td>
      <td style="font-size:12px; color:var(--text-muted);">${r.createdBy}</td>
      <td style="font-size:12px; color:var(--text-muted);">${formatDate(r.createdAt)}</td>
    </tr>
  `).join('');
}

function renderAssignmentHistory(history) {
  const tbody = document.getElementById('tbody-assignments');
  if (!history || history.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--text-muted); padding:16px;">No assignment history recorded.</td></tr>`;
    return;
  }
  tbody.innerHTML = history.map(h => `
    <tr>
      <td style="color:var(--text-muted); font-size:12px;">${h.previousCommander || 'None'}</td>
      <td style="font-weight:700; color:var(--accent-rose); font-size:12px;">${h.newCommander}</td>
      <td style="font-size:12px;">${h.assignedBy}</td>
      <td style="font-size:12px; color:var(--text-secondary);">${h.handoverNotes || '-'}</td>
      <td style="font-size:12px; color:var(--text-muted);">${formatDate(h.assignedAt)}</td>
    </tr>
  `).join('');
}

// =========================================================================
// Module 77: Customer Impact & Cross-Department Response Renderers
// =========================================================================

async function loadCustomerImpact(incidentId) {
  try {
    const assessment = await getImpactAssessment(incidentId);
    state.impactAssessment = assessment;
    const statusEl = document.getElementById('impact-badge-status');
    if (statusEl) {
      statusEl.textContent = assessment.status;
      statusEl.className = `badge badge-${assessment.status.toLowerCase().replace(/_/g, '-')}`;
    }
    const confEl = document.getElementById('impact-badge-confidence');
    if (confEl) {
      confEl.textContent = assessment.confidenceLevel;
      confEl.className = `badge badge-${assessment.confidenceLevel.toLowerCase()}`;
    }
    document.getElementById('impact-val-ref').textContent = assessment.assessmentReference || '-';

    document.getElementById('impact-val-summary').textContent = assessment.assessmentSummary || 'No summary provided.';
    document.getElementById('impact-val-confirmed-users').textContent = (assessment.confirmedUserCount || 0).toLocaleString();
    document.getElementById('impact-val-estimated-users').textContent = (assessment.estimatedUserCount || 0).toLocaleString();
    document.getElementById('impact-val-estimation-method').textContent = assessment.countEstimationMethod || 'Not Specified';
    
    const uncertEl = document.getElementById('impact-val-uncertainty-badge');
    if (uncertEl) {
      if (assessment.isUserCountUnknown) {
        uncertEl.innerHTML = '<span class="badge badge-unknown">UNKNOWN COUNT</span>';
      } else {
        uncertEl.innerHTML = '<span class="badge badge-confirmed">ESTIMATED</span>';
      }
    }

    document.getElementById('impact-val-assessor').textContent = `${assessment.assessorName || 'Assessor'} (${assessment.assessorRole || 'Assessor'})`;
    document.getElementById('impact-val-verified-by').textContent = assessment.verifiedByName 
      ? `${assessment.verifiedByName} at ${formatDate(assessment.verifiedAt)}` : 'Unverified';
    document.getElementById('impact-val-limitations').textContent = assessment.limitationsNotes || 'None recorded.';

    const reassessWrap = document.getElementById('impact-wrap-reassessment');
    if (reassessWrap) {
      if (assessment.reassessmentReason) {
        reassessWrap.style.display = 'block';
        document.getElementById('impact-val-reassessment-reason').textContent = assessment.reassessmentReason;
      } else {
        reassessWrap.style.display = 'none';
      }
    }

    renderImpactDimensions(assessment.dimensions || []);
    renderImpactCompanies(assessment.affectedCompanies || []);
    renderImpactEvidence(assessment.evidenceReferences || []);

    try {
      const history = await getImpactAssessmentHistory(incidentId);
      renderImpactHistory(history || []);
    } catch {
      renderImpactHistory([]);
    }

    const totalItems = (assessment.dimensions || []).length + (assessment.affectedCompanies || []).length;
    document.getElementById('drawer-count-impact').textContent = totalItems;

    // Toggle button visibility
    const btnCreate = document.getElementById('btn-open-create-impact');
    const btnEdit = document.getElementById('btn-open-edit-impact');
    const btnDim = document.getElementById('btn-open-add-dimension');
    const btnComp = document.getElementById('btn-open-associate-company');
    const btnEv = document.getElementById('btn-open-attach-evidence');
    const btnVerify = document.getElementById('btn-open-verify-impact');
    const btnReopen = document.getElementById('btn-open-reopen-impact');

    if (btnCreate) btnCreate.style.display = 'none';
    if (btnEdit) btnEdit.style.display = 'inline-block';
    if (btnDim) btnDim.style.display = 'inline-block';
    if (btnComp) btnComp.style.display = 'inline-block';
    if (btnEv) btnEv.style.display = 'inline-block';
    if (btnVerify) btnVerify.style.display = assessment.status === 'VERIFIED' ? 'none' : 'inline-block';
    if (btnReopen) btnReopen.style.display = (assessment.status === 'VERIFIED' || assessment.status === 'COMPLETED') ? 'inline-block' : 'none';

  } catch {
    state.impactAssessment = null;
    const statusEl = document.getElementById('impact-badge-status');
    if (statusEl) {
      statusEl.textContent = 'NOT_STARTED';
      statusEl.className = 'badge';
    }
    const confEl = document.getElementById('impact-badge-confidence');
    if (confEl) {
      confEl.textContent = 'UNKNOWN';
      confEl.className = 'badge';
    }
    document.getElementById('impact-val-ref').textContent = 'No Assessment';
    document.getElementById('impact-val-summary').textContent = 'No customer impact assessment has been initiated for this incident yet.';
    document.getElementById('impact-val-confirmed-users').textContent = '0';
    document.getElementById('impact-val-estimated-users').textContent = '0';
    document.getElementById('impact-val-estimation-method').textContent = '-';
    document.getElementById('impact-val-uncertainty-badge').innerHTML = '<span class="badge badge-unknown">UNASSESSED</span>';
    document.getElementById('impact-val-assessor').textContent = '-';
    document.getElementById('impact-val-verified-by').textContent = 'Unverified';
    document.getElementById('impact-val-limitations').textContent = 'No assessment data available.';
    document.getElementById('impact-wrap-reassessment').style.display = 'none';

    renderImpactDimensions([]);
    renderImpactCompanies([]);
    renderImpactEvidence([]);
    renderImpactHistory([]);
    document.getElementById('drawer-count-impact').textContent = '0';

    const btnCreate = document.getElementById('btn-open-create-impact');
    const btnEdit = document.getElementById('btn-open-edit-impact');
    const btnDim = document.getElementById('btn-open-add-dimension');
    const btnComp = document.getElementById('btn-open-associate-company');
    const btnEv = document.getElementById('btn-open-attach-evidence');
    const btnVerify = document.getElementById('btn-open-verify-impact');
    const btnReopen = document.getElementById('btn-open-reopen-impact');

    if (btnCreate) btnCreate.style.display = 'inline-block';
    if (btnEdit) btnEdit.style.display = 'none';
    if (btnDim) btnDim.style.display = 'none';
    if (btnComp) btnComp.style.display = 'none';
    if (btnEv) btnEv.style.display = 'none';
    if (btnVerify) btnVerify.style.display = 'none';
    if (btnReopen) btnReopen.style.display = 'none';
  }
}

function renderImpactDimensions(dimensions) {
  const tbody = document.getElementById('tbody-impact-dimensions');
  if (!dimensions || dimensions.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:14px;">No impact dimensions defined.</td></tr>`;
    return;
  }
  tbody.innerHTML = dimensions.map(d => `
    <tr>
      <td style="font-weight:600; font-size:12px;">${d.dimensionType}</td>
      <td style="font-size:12px;">${d.scopeName}</td>
      <td><span class="badge badge-${(d.impactLevel || 'unknown').toLowerCase()}">${d.impactLevel}</span></td>
      <td><span class="badge badge-${(d.severityImpact || 'moderate').toLowerCase()}">${d.severityImpact}</span></td>
      <td style="font-size:12px; color:var(--text-secondary); max-width:240px;">${d.description || '-'}</td>
      <td>
        <button class="btn btn-xs btn-outline btn-remove-dimension" data-id="${d.id}" style="color:var(--danger-color);">&times;</button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.btn-remove-dimension').forEach(btn => {
    btn.addEventListener('click', async () => {
      const dimId = btn.getAttribute('data-id');
      try {
        await removeImpactDimension(state.activeIncidentId, dimId);
        showToast('Impact dimension removed', 'success');
        loadCustomerImpact(state.activeIncidentId);
      } catch (err) {
        showToast('Failed to remove dimension: ' + err.message, 'error');
      }
    });
  });
}

function renderImpactCompanies(companies) {
  const tbody = document.getElementById('tbody-impact-companies');
  if (!companies || companies.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:14px;">No affected companies associated.</td></tr>`;
    return;
  }
  tbody.innerHTML = companies.map(c => `
    <tr>
      <td style="font-weight:700; font-size:12px;">${c.companyName} <span style="font-size:10px; color:var(--text-muted);">(ID: ${c.companyId})</span></td>
      <td><span class="badge badge-${c.associationStatus === 'CONFIRMED' ? 'confirmed' : 'probable'}">${c.associationStatus}</span></td>
      <td style="font-size:12px; color:var(--text-secondary); max-width:200px;">${c.inclusionBasis}</td>
      <td style="font-size:11px; color:var(--text-muted);">${c.assessmentSource}</td>
      <td style="font-size:11px;">${c.createdByName}</td>
      <td>
        <button class="btn btn-xs btn-danger btn-remove-company" data-id="${c.id}" data-name="${c.companyName}">Disassociate</button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.btn-remove-company').forEach(btn => {
    btn.addEventListener('click', () => {
      const compId = btn.getAttribute('data-id');
      document.getElementById('remove-company-association-id').value = compId;
      openModal('modal-remove-company');
    });
  });
}

function renderImpactEvidence(evidenceList) {
  const tbody = document.getElementById('tbody-impact-evidence');
  if (!evidenceList || evidenceList.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--text-muted); padding:14px;">No evidence references attached.</td></tr>`;
    return;
  }
  tbody.innerHTML = evidenceList.map(e => `
    <tr>
      <td style="font-weight:600; font-size:12px;">${e.evidenceType}</td>
      <td style="font-family:monospace; font-size:12px; color:var(--primary-color);">${e.evidenceReference}</td>
      <td style="font-size:12px; color:var(--text-secondary);">${e.description}</td>
      <td><span class="badge">${e.verificationStatus}</span></td>
      <td style="font-size:11px; color:var(--text-muted);">${e.createdByName}</td>
    </tr>
  `).join('');
}

function renderImpactHistory(historyList) {
  const tbody = document.getElementById('tbody-impact-history');
  if (!historyList || historyList.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--text-muted); padding:14px;">No assessment history recorded.</td></tr>`;
    return;
  }
  tbody.innerHTML = historyList.map(h => `
    <tr>
      <td style="font-weight:600; font-size:12px;">${h.actionType}</td>
      <td style="font-size:11px; color:var(--text-muted);">${h.previousStatus ? h.previousStatus + ' &rarr; ' : ''}${h.newStatus || '-'}</td>
      <td style="font-size:12px; color:var(--text-secondary);">${h.changeSummary}</td>
      <td style="font-size:11px;">${h.actorName}</td>
      <td style="font-size:11px; color:var(--text-muted);">${formatDate(h.createdAt)}</td>
    </tr>
  `).join('');
}

async function loadCrossDepartmentResponse(incidentId) {
  try {
    const [depts, requests, summary] = await Promise.all([
      getDepartmentParticipations(incidentId).catch(() => []),
      getResponseRequests(incidentId).catch(() => []),
      getCoordinationSummary(incidentId).catch(() => null)
    ]);

    state.departmentParticipations = depts;
    state.responseRequests = requests;
    state.coordinationSummary = summary;

    if (summary) {
      document.getElementById('coord-val-depts').textContent = summary.totalParticipatingDepartments || 0;
      document.getElementById('coord-val-unack').textContent = summary.unacknowledgedDepartmentRequests || 0;
      document.getElementById('coord-val-active').textContent = summary.activeResponseRequests || 0;
      document.getElementById('coord-val-blocked').textContent = summary.blockedResponseRequests || 0;
      document.getElementById('coord-val-overdue').textContent = summary.overdueResponseRequests || 0;
      document.getElementById('coord-val-completed').textContent = summary.completedResponseRequests || 0;
    } else {
      document.getElementById('coord-val-depts').textContent = depts.length;
      document.getElementById('coord-val-unack').textContent = depts.filter(d => d.status === 'REQUESTED').length;
      document.getElementById('coord-val-active').textContent = requests.filter(r => ['PENDING','ACKNOWLEDGED','IN_PROGRESS'].includes(r.status)).length;
      document.getElementById('coord-val-blocked').textContent = requests.filter(r => r.status === 'BLOCKED').length;
      document.getElementById('coord-val-overdue').textContent = 0;
      document.getElementById('coord-val-completed').textContent = requests.filter(r => r.status === 'COMPLETED').length;
    }

    renderDepartmentParticipations(depts);
    renderResponseRequests(requests);

    document.getElementById('drawer-count-crossdept').textContent = requests.length;
  } catch (err) {
    console.error('Failed to load cross-department response:', err);
  }
}

function renderDepartmentParticipations(participations) {
  const tbody = document.getElementById('tbody-dept-participations');
  if (!participations || participations.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:16px;">No departments participating yet.</td></tr>`;
    return;
  }
  tbody.innerHTML = participations.map(p => `
    <tr>
      <td style="font-weight:700; font-size:13px;">${p.departmentName}</td>
      <td><span class="badge badge-${p.status.toLowerCase().replace(/_/g, '-')}">${p.status}</span></td>
      <td style="font-size:12px;">${p.coordinatorName || p.coordinatorEmail || 'Unassigned Coordinator'}</td>
      <td style="font-size:12px; color:var(--text-secondary); max-width:240px;">${p.assignedResponsibilities}</td>
      <td style="font-size:12px; color:var(--text-muted); max-width:200px;">${p.requestedContribution || '-'}</td>
      <td>
        ${p.status === 'REQUESTED' ? `<button class="btn btn-xs btn-primary btn-ack-dept" data-id="${p.id}">Acknowledge</button>` : ''}
        ${p.status === 'ACKNOWLEDGED' || p.status === 'IN_PROGRESS' ? `<button class="btn btn-xs btn-success btn-complete-dept" data-id="${p.id}">Complete</button>` : ''}
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.btn-ack-dept').forEach(btn => {
    btn.addEventListener('click', async () => {
      const partId = btn.getAttribute('data-id');
      try {
        await updateDepartmentParticipation(state.activeIncidentId, partId, { status: 'ACKNOWLEDGED' });
        showToast('Department participation acknowledged', 'success');
        loadCrossDepartmentResponse(state.activeIncidentId);
      } catch (err) {
        showToast('Failed to acknowledge: ' + err.message, 'error');
      }
    });
  });

  tbody.querySelectorAll('.btn-complete-dept').forEach(btn => {
    btn.addEventListener('click', async () => {
      const partId = btn.getAttribute('data-id');
      try {
        await updateDepartmentParticipation(state.activeIncidentId, partId, { status: 'COMPLETED' });
        showToast('Department workstream completed', 'success');
        loadCrossDepartmentResponse(state.activeIncidentId);
      } catch (err) {
        showToast('Failed to complete: ' + err.message, 'error');
      }
    });
  });
}

function renderResponseRequests(requests) {
  const tbody = document.getElementById('tbody-response-requests');
  if (!requests || requests.length === 0) {
    tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; color:var(--text-muted); padding:16px;">No response requests registered.</td></tr>`;
    return;
  }
  tbody.innerHTML = requests.map(r => {
    const prereqHtml = (r.prerequisiteRequestIds && r.prerequisiteRequestIds.length > 0)
      ? r.prerequisiteRequestIds.map(id => `<span class="dependency-tag">Prereq: #${id}</span>`).join('')
      : '<span style="color:var(--text-muted); font-size:11px;">None</span>';

    const blockerHtml = r.blockerReason
      ? `<div class="blocker-alert"><strong>Blocker:</strong> ${r.blockerReason}</div>`
      : '';

    return `
      <tr>
        <td style="font-family:monospace; font-weight:700; font-size:12px; color:var(--primary-color);">${r.requestReference}</td>
        <td style="font-size:12px; font-weight:600;">${r.departmentName}</td>
        <td style="font-size:12px;">
          <div style="font-weight:600;">${r.title}</div>
          <div style="color:var(--text-secondary); font-size:11px;">${r.description}</div>
          ${blockerHtml}
        </td>
        <td><span class="badge badge-${r.priority.split('_')[0].toLowerCase()}">${r.priority}</span></td>
        <td><span class="badge badge-${r.status.toLowerCase().replace(/_/g, '-')}">${r.status}</span></td>
        <td style="font-size:12px;">${r.assignedToName || 'Unassigned'}</td>
        <td style="font-size:11px; color:var(--text-muted);">${formatDate(r.dueAt)}</td>
        <td>${prereqHtml}</td>
        <td>
          <div style="display:flex; gap:4px; flex-wrap:wrap;">
            ${r.status === 'PENDING' ? `<button class="btn btn-xs btn-outline btn-req-ack" data-id="${r.id}">Acknowledge</button>` : ''}
            ${r.status !== 'BLOCKED' && r.status !== 'COMPLETED' ? `<button class="btn btn-xs btn-warning btn-req-block" data-id="${r.id}">Block</button>` : ''}
            ${r.status !== 'COMPLETED' ? `<button class="btn btn-xs btn-success btn-req-submit" data-id="${r.id}">Submit</button>` : ''}
          </div>
        </td>
      </tr>
    `;
  }).join('');

  tbody.querySelectorAll('.btn-req-ack').forEach(btn => {
    btn.addEventListener('click', async () => {
      const reqId = btn.getAttribute('data-id');
      try {
        await updateResponseRequestStatus(state.activeIncidentId, reqId, { status: 'IN_PROGRESS' });
        showToast('Work started on response request', 'success');
        loadCrossDepartmentResponse(state.activeIncidentId);
      } catch (err) {
        showToast('Failed to start request: ' + err.message, 'error');
      }
    });
  });

  tbody.querySelectorAll('.btn-req-block').forEach(btn => {
    btn.addEventListener('click', () => {
      const reqId = btn.getAttribute('data-id');
      document.getElementById('blocker-request-id').value = reqId;
      openModal('modal-record-blocker');
    });
  });

  tbody.querySelectorAll('.btn-req-submit').forEach(btn => {
    btn.addEventListener('click', () => {
      const reqId = btn.getAttribute('data-id');
      document.getElementById('submit-response-request-id').value = reqId;
      openModal('modal-submit-response');
    });
  });
}


// Setup Event Listeners
function setupEventListeners() {
  // Drawer close
  document.getElementById('btn-close-drawer')?.addEventListener('click', closeDrawer);
  document.getElementById('drawer-backdrop')?.addEventListener('click', closeDrawer);

  // Drawer Tabs
  document.querySelectorAll('.drawer-tab').forEach(tab => {
    tab.addEventListener('click', () => {
      document.querySelectorAll('.drawer-tab').forEach(t => t.classList.remove('active'));
      document.querySelectorAll('.drawer-tab-pane').forEach(p => p.style.display = 'none');
      tab.classList.add('active');
      const targetId = tab.getAttribute('data-target');
      const targetPane = document.getElementById(targetId);
      if (targetPane) targetPane.style.display = 'block';
    });
  });

  // Subtabs filter pills
  document.querySelectorAll('#tab-pills .tab-pill').forEach(pill => {
    pill.addEventListener('click', () => {
      document.querySelectorAll('#tab-pills .tab-pill').forEach(p => p.classList.remove('active'));
      pill.classList.add('active');

      const statusFilter = pill.getAttribute('data-status-filter');
      const sevFilter = pill.getAttribute('data-severity-filter');

      state.filters.status = statusFilter !== null ? statusFilter : '';
      state.filters.severity = sevFilter !== null ? sevFilter : '';

      document.getElementById('filter-status').value = state.filters.status;
      document.getElementById('filter-severity').value = state.filters.severity;

      loadIncidents();
    });
  });

  // Filter Toolbar
  document.getElementById('filter-search')?.addEventListener('input', (e) => {
    state.filters.search = e.target.value.trim();
    loadIncidents();
  });

  document.getElementById('filter-severity')?.addEventListener('change', (e) => {
    state.filters.severity = e.target.value;
    loadIncidents();
  });

  document.getElementById('filter-status')?.addEventListener('change', (e) => {
    state.filters.status = e.target.value;
    loadIncidents();
  });

  document.getElementById('filter-category')?.addEventListener('change', (e) => {
    state.filters.category = e.target.value;
    loadIncidents();
  });

  document.getElementById('btn-refresh')?.addEventListener('click', () => {
    loadOverviewKPIs();
    loadIncidents();
    if (state.activeIncidentId) {
      loadIncidentDetail(state.activeIncidentId);
    }
    showToast('Data refreshed', 'info');
  });

  // Modal open triggers
  document.getElementById('btn-declare-incident')?.addEventListener('click', () => openModal('modal-declare-incident'));
  document.getElementById('btn-action-change-severity')?.addEventListener('click', () => openModal('modal-change-severity'));
  document.getElementById('btn-action-transition-status')?.addEventListener('click', () => openModal('modal-transition-status'));
  document.getElementById('btn-action-assign-commander')?.addEventListener('click', () => openModal('modal-assign-commander'));
  document.getElementById('btn-action-resolve')?.addEventListener('click', () => openModal('modal-resolve-incident'));
  document.getElementById('btn-action-close')?.addEventListener('click', () => openModal('modal-close-incident'));
  document.getElementById('btn-action-cancel')?.addEventListener('click', () => openModal('modal-cancel-incident'));
  document.getElementById('btn-open-link-case')?.addEventListener('click', () => openModal('modal-link-case'));
  document.getElementById('btn-open-create-task')?.addEventListener('click', () => openModal('modal-create-task'));
  document.getElementById('btn-open-add-note')?.addEventListener('click', () => openModal('modal-add-note'));
  document.getElementById('btn-open-link-relationship')?.addEventListener('click', () => openModal('modal-link-relationship'));

  // Close modals
  document.querySelectorAll('[data-close-modal]').forEach(btn => {
    btn.addEventListener('click', () => closeAllModals());
  });

  // Modal Forms Handlers

  // 1. Declare Major Incident
  document.getElementById('form-declare-incident')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const formData = new FormData(e.target);
    const payload = Object.fromEntries(formData.entries());
    try {
      const created = await createMajorIncident(payload);
      showToast(`Major incident declared: ${created.incidentReference}`, 'success');
      closeModal('modal-declare-incident');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(created.id);
    } catch (err) {
      showToast('Declaration failed: ' + err.message, 'error');
    }
  });

  // 2. Change Severity
  document.getElementById('form-change-severity')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      newSeverity: formData.get('newSeverity'),
      justification: formData.get('justification'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await changeIncidentSeverity(state.activeIncidentId, payload);
      showToast('Severity updated', 'success');
      closeModal('modal-change-severity');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to update severity: ' + err.message, 'error');
    }
  });

  // 3. Transition Status
  document.getElementById('form-transition-status')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      newStatus: formData.get('newStatus'),
      reason: formData.get('reason'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await transitionIncidentStatus(state.activeIncidentId, payload);
      showToast('Status transitioned', 'success');
      closeModal('modal-transition-status');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Transition failed: ' + err.message, 'error');
    }
  });

  // 4. Assign Commander
  document.getElementById('form-assign-commander')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      newCommander: formData.get('newCommander'),
      handoverNotes: formData.get('handoverNotes'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await assignIncidentCommander(state.activeIncidentId, payload);
      showToast('Commander assigned', 'success');
      closeModal('modal-assign-commander');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Assignment failed: ' + err.message, 'error');
    }
  });

  // 5. Link Case
  document.getElementById('form-link-case')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = Object.fromEntries(formData.entries());
    try {
      await linkSupportCase(state.activeIncidentId, payload);
      showToast('Support case linked', 'success');
      closeModal('modal-link-case');
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to link case: ' + err.message, 'error');
    }
  });

  // 6. Create Task
  document.getElementById('form-create-task')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = Object.fromEntries(formData.entries());
    try {
      await createIncidentTask(state.activeIncidentId, payload);
      showToast('Operational task created', 'success');
      closeModal('modal-create-task');
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to create task: ' + err.message, 'error');
    }
  });

  // 7. Add Note
  document.getElementById('form-add-note')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = { content: formData.get('content') };
    try {
      await addIncidentNote(state.activeIncidentId, payload);
      showToast('Operational note recorded', 'success');
      closeModal('modal-add-note');
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to add note: ' + err.message, 'error');
    }
  });

  // 8. Link Relationship
  document.getElementById('form-link-relationship')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const targetVal = formData.get('targetIncidentId');
    const targetNum = Number(targetVal);
    const payload = {
      relationshipType: formData.get('relationshipType'),
      targetIncidentId: !isNaN(targetNum) && targetNum > 0 ? targetNum : null,
      targetIncidentReference: isNaN(targetNum) ? targetVal : null,
      reason: formData.get('reason')
    };
    try {
      await linkRelatedIncident(state.activeIncidentId, payload);
      showToast('Relationship linked', 'success');
      closeModal('modal-link-relationship');
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to link relationship: ' + err.message, 'error');
    }
  });

  // 9. Resolve Incident
  document.getElementById('form-resolve-incident')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      resolutionSummary: formData.get('resolutionSummary'),
      rootCauseSummary: formData.get('rootCauseSummary'),
      mitigationSummary: formData.get('mitigationSummary'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await resolveMajorIncident(state.activeIncidentId, payload);
      showToast('Major incident resolved', 'success');
      closeModal('modal-resolve-incident');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to resolve incident: ' + err.message, 'error');
    }
  });

  // 10. Close Incident
  document.getElementById('form-close-incident')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      closureSummary: formData.get('closureSummary'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await closeMajorIncident(state.activeIncidentId, payload);
      showToast('Major incident formally closed', 'success');
      closeModal('modal-close-incident');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to close incident: ' + err.message, 'error');
    }
  });

  // 11. Cancel Incident
  document.getElementById('form-cancel-incident')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncident) return;
    const formData = new FormData(e.target);
    const payload = {
      cancellationReason: formData.get('cancellationReason'),
      expectedVersion: state.activeIncident.version
    };
    try {
      await cancelMajorIncident(state.activeIncidentId, payload);
      showToast('Major incident cancelled', 'warning');
      closeModal('modal-cancel-incident');
      loadOverviewKPIs();
      loadIncidents();
      loadIncidentDetail(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to cancel incident: ' + err.message, 'error');
    }
  });

  // =========================================================================
  // Module 77: Event Listeners for Customer Impact & Cross-Department Response
  // =========================================================================

  // Modal Open Buttons
  document.getElementById('btn-open-create-impact')?.addEventListener('click', () => openModal('modal-create-impact'));
  document.getElementById('btn-open-add-dimension')?.addEventListener('click', () => openModal('modal-add-dimension'));
  document.getElementById('btn-open-associate-company')?.addEventListener('click', () => openModal('modal-associate-company'));
  document.getElementById('btn-open-attach-evidence')?.addEventListener('click', () => openModal('modal-attach-evidence'));
  document.getElementById('btn-open-verify-impact')?.addEventListener('click', () => openModal('modal-verify-impact'));
  document.getElementById('btn-open-reopen-impact')?.addEventListener('click', () => openModal('modal-reopen-impact'));
  document.getElementById('btn-open-request-participation')?.addEventListener('click', () => openModal('modal-request-participation'));
  document.getElementById('btn-open-create-response-request')?.addEventListener('click', () => openModal('modal-create-response-request'));
  document.getElementById('btn-open-add-dependency')?.addEventListener('click', () => openModal('modal-add-dependency'));

  // 12. Create / Update Impact Assessment
  document.getElementById('form-create-impact')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      summary: formData.get('summary'),
      confidenceLevel: formData.get('confidenceLevel'),
      confirmedUserCount: parseInt(formData.get('confirmedUserCount') || '0', 10),
      estimatedUserCount: parseInt(formData.get('estimatedUserCount') || '0', 10),
      countEstimationMethod: formData.get('countEstimationMethod'),
      isUserCountUnknown: document.getElementById('cb-user-count-unknown')?.checked || false,
      limitationsNotes: formData.get('limitationsNotes')
    };

    try {
      if (state.impactAssessment) {
        payload.expectedVersion = state.impactAssessment.version;
        await updateImpactAssessment(state.activeIncidentId, payload);
        showToast('Impact assessment updated', 'success');
      } else {
        await createImpactAssessment(state.activeIncidentId, payload);
        showToast('Customer impact assessment created', 'success');
      }
      closeModal('modal-create-impact');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to save assessment: ' + err.message, 'error');
    }
  });

  // 13. Add Impact Dimension
  document.getElementById('form-add-dimension')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      dimensionType: formData.get('dimensionType'),
      scopeName: formData.get('scopeName'),
      impactLevel: formData.get('impactLevel'),
      severityImpact: formData.get('severityImpact'),
      description: formData.get('description')
    };

    try {
      await addImpactDimension(state.activeIncidentId, payload);
      showToast('Impact dimension added', 'success');
      closeModal('modal-add-dimension');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to add dimension: ' + err.message, 'error');
    }
  });

  // 14. Associate Affected Company
  document.getElementById('form-associate-company')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      companyId: parseInt(formData.get('companyId'), 10),
      associationStatus: formData.get('associationStatus'),
      inclusionBasis: formData.get('inclusionBasis'),
      assessmentSource: formData.get('assessmentSource') || 'INTERNAL_TELEMETRY'
    };

    try {
      await associateAffectedCompany(state.activeIncidentId, payload);
      showToast('Affected company associated', 'success');
      closeModal('modal-associate-company');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to associate company: ' + err.message, 'error');
    }
  });

  // 15. Remove Affected Company
  document.getElementById('form-remove-company')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const compId = document.getElementById('remove-company-association-id').value;
    const formData = new FormData(e.target);
    const payload = {
      removalReason: formData.get('removalReason')
    };

    try {
      await removeAffectedCompany(state.activeIncidentId, compId, payload);
      showToast('Affected company removed with recorded reason', 'success');
      closeModal('modal-remove-company');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to remove company: ' + err.message, 'error');
    }
  });

  // 16. Attach Impact Evidence
  document.getElementById('form-attach-evidence')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      evidenceType: formData.get('evidenceType'),
      evidenceReference: formData.get('evidenceReference'),
      description: formData.get('description')
    };

    try {
      await attachImpactEvidence(state.activeIncidentId, payload);
      showToast('Evidence reference attached', 'success');
      closeModal('modal-attach-evidence');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to attach evidence: ' + err.message, 'error');
    }
  });

  // 17. Verify Impact Assessment
  document.getElementById('form-verify-impact')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId || !state.impactAssessment) return;
    const formData = new FormData(e.target);
    const payload = {
      confidenceLevel: formData.get('confidenceLevel') || 'CONFIRMED',
      verificationNotes: formData.get('verificationNotes'),
      expectedVersion: state.impactAssessment.version
    };

    try {
      await verifyImpactAssessment(state.activeIncidentId, payload);
      showToast('Customer impact assessment verified', 'success');
      closeModal('modal-verify-impact');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Verification failed: ' + err.message, 'error');
    }
  });

  // 18. Reopen Impact Assessment
  document.getElementById('form-reopen-impact')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId || !state.impactAssessment) return;
    const formData = new FormData(e.target);
    const payload = {
      reassessmentReason: formData.get('reassessmentReason'),
      expectedVersion: state.impactAssessment.version
    };

    try {
      await reopenImpactAssessment(state.activeIncidentId, payload);
      showToast('Assessment reopened for reassessment', 'warning');
      closeModal('modal-reopen-impact');
      loadCustomerImpact(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to reopen assessment: ' + err.message, 'error');
    }
  });

  // 19. Request Department Participation
  document.getElementById('form-request-participation')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      departmentName: formData.get('departmentName'),
      assignedResponsibilities: formData.get('assignedResponsibilities'),
      requestedContribution: formData.get('requestedContribution'),
      coordinatorEmail: formData.get('coordinatorEmail'),
      internalNotes: formData.get('internalNotes')
    };

    try {
      await requestDepartmentParticipation(state.activeIncidentId, payload);
      showToast('Department participation requested', 'success');
      closeModal('modal-request-participation');
      loadCrossDepartmentResponse(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to request participation: ' + err.message, 'error');
    }
  });

  // 20. Create Response Request
  document.getElementById('form-create-response-request')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      departmentName: formData.get('departmentName'),
      title: formData.get('title'),
      description: formData.get('description'),
      priority: formData.get('priority') || 'P2_HIGH',
      assignedToName: formData.get('assignedToName'),
      assignedToEmail: formData.get('assignedToEmail')
    };

    try {
      await createResponseRequest(state.activeIncidentId, payload);
      showToast('Response request created', 'success');
      closeModal('modal-create-response-request');
      loadCrossDepartmentResponse(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to create response request: ' + err.message, 'error');
    }
  });

  // 21. Record Blocker
  document.getElementById('form-record-blocker')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const reqId = document.getElementById('blocker-request-id').value;
    const formData = new FormData(e.target);
    const payload = {
      blockerReason: formData.get('blockerReason')
    };

    try {
      await recordResponseRequestBlocker(state.activeIncidentId, reqId, payload);
      showToast('Response request marked as BLOCKED', 'warning');
      closeModal('modal-record-blocker');
      loadCrossDepartmentResponse(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to record blocker: ' + err.message, 'error');
    }
  });

  // 22. Submit Response
  document.getElementById('form-submit-response')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const reqId = document.getElementById('submit-response-request-id').value;
    const formData = new FormData(e.target);
    const payload = {
      responseSummary: formData.get('responseSummary'),
      markCompleted: formData.get('markCompleted') === 'on'
    };

    try {
      await submitResponseRequest(state.activeIncidentId, reqId, payload);
      showToast('Response submitted successfully', 'success');
      closeModal('modal-submit-response');
      loadCrossDepartmentResponse(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to submit response: ' + err.message, 'error');
    }
  });

  // 23. Add Response Dependency (DAG Cycle Detection)
  document.getElementById('form-add-dependency')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.activeIncidentId) return;
    const formData = new FormData(e.target);
    const payload = {
      requestId: parseInt(formData.get('requestId'), 10),
      dependsOnRequestId: parseInt(formData.get('dependsOnRequestId'), 10)
    };

    try {
      await addResponseDependency(state.activeIncidentId, payload);
      showToast('Dependency link established', 'success');
      closeModal('modal-add-dependency');
      loadCrossDepartmentResponse(state.activeIncidentId);
    } catch (err) {
      showToast('Failed to link dependency: ' + err.message, 'error');
    }
  });
}

// Initialize on DOM ready
document.addEventListener('DOMContentLoaded', () => {
  setupEventListeners();
  loadOverviewKPIs();
  loadIncidents();
});

