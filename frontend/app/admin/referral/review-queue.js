/**
 * Module 26: Fraud Review Queue & Enforcement Policies Interactive Logic
 */

import { reviewQueueApi } from './review-queue.api.js';

let activeCase = null;
let currentCompanyId = null;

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
  loadCases();
}

export function bindEventListeners() {
  const btnRefresh = document.getElementById('btn-refresh');
  if (btnRefresh) {
    btnRefresh.addEventListener('click', () => {
      loadMetrics();
      loadCases();
    });
  }

  const btnApplyFilters = document.getElementById('btn-apply-filters');
  if (btnApplyFilters) {
    btnApplyFilters.addEventListener('click', () => {
      const companyInput = document.getElementById('input-company-id');
      currentCompanyId = companyInput && companyInput.value ? parseInt(companyInput.value, 10) : null;
      loadMetrics();
      loadCases();
    });
  }

  // Drawer Close
  const btnCloseDrawer = document.getElementById('btn-close-drawer');
  const drawerBackdrop = document.getElementById('drawer-backdrop');
  if (btnCloseDrawer) btnCloseDrawer.addEventListener('click', closeDrawer);
  if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

  // Forms
  const formAddNote = document.getElementById('form-add-note');
  if (formAddNote) {
    formAddNote.addEventListener('submit', handleAddNote);
  }

  const formRecordDecision = document.getElementById('form-record-decision');
  if (formRecordDecision) {
    formRecordDecision.addEventListener('submit', handleRecordDecision);
  }

  const formProposeEnforcement = document.getElementById('form-propose-enforcement');
  if (formProposeEnforcement) {
    formProposeEnforcement.addEventListener('submit', handleProposeEnforcement);
  }

  // Modal Create Case
  const btnNewCase = document.getElementById('btn-new-case');
  const modalCreateCase = document.getElementById('modal-create-case');
  const btnCancelCreate = document.getElementById('btn-cancel-create');
  const formCreateCase = document.getElementById('form-create-case');

  if (btnNewCase && modalCreateCase) {
    btnNewCase.addEventListener('click', () => modalCreateCase.showModal());
  }
  if (btnCancelCreate && modalCreateCase) {
    btnCancelCreate.addEventListener('click', () => modalCreateCase.close());
  }
  if (formCreateCase) {
    formCreateCase.addEventListener('submit', handleCreateCase);
  }

  const btnViewPolicies = document.getElementById('btn-view-policies');
  if (btnViewPolicies) {
    btnViewPolicies.addEventListener('click', handleViewPolicies);
  }
}

// =============================================================================
// METRICS & KPIS
// =============================================================================

export async function loadMetrics() {
  try {
    const metrics = await reviewQueueApi.getMetrics(currentCompanyId);
    if (!metrics) return;

    setElemText('kpi-total-cases', metrics.totalCases ?? 0);
    setElemText('kpi-open-cases', metrics.openCases ?? 0);
    setElemText('kpi-critical-cases', metrics.criticalPriorityCases ?? 0);
    setElemText('kpi-pending-enforcements', metrics.pendingEnforcementApprovals ?? 0);
    setElemText('kpi-resolved-cases', metrics.resolvedCases ?? 0);
  } catch (err) {
    console.error('Failed to load queue metrics:', err);
  }
}

// =============================================================================
// CASES TABLE
// =============================================================================

export async function loadCases() {
  const tbody = document.getElementById('cases-tbody');
  if (!tbody) return;

  const statusSelect = document.getElementById('select-status');
  const prioritySelect = document.getElementById('select-priority');
  const status = statusSelect ? statusSelect.value : null;
  const priority = prioritySelect ? prioritySelect.value : null;

  tbody.innerHTML = `
    <tr>
      <td colspan="10" style="text-align: center; color: var(--rq-text-muted); padding: 2rem;">
        Loading cases...
      </td>
    </tr>
  `;

  try {
    const page = await reviewQueueApi.getCases(currentCompanyId, { status, priority, page: 0, size: 50 });
    const cases = page && page.content ? page.content : [];

    if (cases.length === 0) {
      tbody.innerHTML = `
        <tr>
          <td colspan="10" style="text-align: center; color: var(--rq-text-muted); padding: 2rem;">
            No fraud investigation cases match the selected filters.
          </td>
        </tr>
      `;
      return;
    }

    tbody.innerHTML = cases.map(c => `
      <tr data-ref="${c.caseReference}">
        <td style="font-weight: 600; font-family: monospace;">${escapeHtml(c.caseReference)}</td>
        <td>Company #${c.companyId}</td>
        <td><span style="font-size: 0.85rem; font-weight: 500;">${escapeHtml(c.subjectType || '')}</span><br><span style="font-size: 0.75rem; color: var(--rq-text-muted);">${escapeHtml(c.subjectId || '')}</span></td>
        <td><span class="rq-badge rq-badge-info">${escapeHtml(c.primarySignalType || 'AGGREGATED')}</span></td>
        <td><strong>${c.riskScore ?? 0}</strong>/100</td>
        <td><span class="rq-badge rq-badge-${(c.priority || 'medium').toLowerCase()}">${c.priority}</span></td>
        <td><span class="rq-badge rq-badge-status-${(c.status || 'new').toLowerCase()}">${c.status}</span></td>
        <td>${c.assignedToUserId ? `User #${c.assignedToUserId}` : '<span style="color: var(--rq-text-muted);">Unassigned</span>'}</td>
        <td><span class="rq-badge rq-badge-info">${c.alertCount ?? 0}</span></td>
        <td>
          <button class="rq-btn rq-btn-secondary btn-open-case" data-ref="${c.caseReference}" style="padding: 0.25rem 0.65rem; font-size: 0.8rem;">
            Investigate
          </button>
        </td>
      </tr>
    `).join('');

    // Attach row button click listeners
    tbody.querySelectorAll('.btn-open-case').forEach(btn => {
      btn.addEventListener('click', (e) => {
        const ref = e.currentTarget.getAttribute('data-ref');
        openCaseDrawer(ref);
      });
    });
  } catch (err) {
    console.error('Failed to load cases:', err);
    tbody.innerHTML = `
      <tr>
        <td colspan="10" style="text-align: center; color: var(--rq-critical); padding: 2rem;">
          Failed to load cases: ${escapeHtml(err.message)}
        </td>
      </tr>
    `;
  }
}

// =============================================================================
// DRAWER & CASE DETAIL
// =============================================================================

export async function openCaseDrawer(caseRef) {
  const drawer = document.getElementById('case-drawer');
  const backdrop = document.getElementById('drawer-backdrop');
  if (!drawer || !backdrop) return;

  drawer.classList.add('active');
  backdrop.classList.add('active');

  try {
    const detail = await reviewQueueApi.getCaseDetail(currentCompanyId, caseRef);
    if (!detail) return;
    activeCase = detail;

    renderCaseDetail(detail);
  } catch (err) {
    console.error('Failed to load case detail:', err);
    alert('Error loading case detail: ' + err.message);
  }
}

export function closeDrawer() {
  const drawer = document.getElementById('case-drawer');
  const backdrop = document.getElementById('drawer-backdrop');
  if (drawer) drawer.classList.remove('active');
  if (backdrop) backdrop.classList.remove('active');
  activeCase = null;
}

export function renderCaseDetail(detail) {
  const c = detail.investigationCase;
  setElemText('drawer-case-ref', c.caseReference);
  const statusElem = document.getElementById('drawer-case-status');
  if (statusElem) {
    statusElem.textContent = c.status;
    statusElem.className = `rq-badge rq-badge-status-${(c.status || 'new').toLowerCase()}`;
  }

  setElemText('drawer-subject', `${c.subjectType}: ${c.subjectId}`);
  setElemText('drawer-referral-id', c.referralId ? `#${c.referralId}` : 'N/A');
  setElemText('drawer-priority', c.priority);
  setElemText('drawer-assigned', c.assignedToUserId ? `User #${c.assignedToUserId}` : 'Unassigned');
  setElemText('drawer-risk', `${c.riskScore}/100 (${c.riskCategory})`);
  setElemText('drawer-decision', c.resolutionDecision || 'Pending Determination');

  // Render Alerts
  const alertsList = document.getElementById('drawer-alerts-list');
  if (alertsList) {
    if (!detail.alerts || detail.alerts.length === 0) {
      alertsList.innerHTML = '<p style="color: var(--rq-text-muted); font-size: 0.85rem;">No alerts linked to this case.</p>';
    } else {
      alertsList.innerHTML = detail.alerts.map(a => `
        <div style="background: #f8fafc; border: 1px solid var(--rq-border); border-radius: var(--rq-radius); padding: 0.75rem;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.25rem;">
            <strong style="font-size: 0.85rem;">${escapeHtml(a.title || a.alertType)}</strong>
            <span class="rq-badge rq-badge-${(a.severity || 'medium').toLowerCase()}">${a.severity}</span>
          </div>
          <div style="font-size: 0.75rem; color: var(--rq-text-muted); margin-bottom: 0.25rem;">
            Source: <strong>${escapeHtml(a.sourceModule)}</strong> · Ref: <code>${escapeHtml(a.alertReference)}</code>
          </div>
          ${a.description ? `<p style="margin: 0; font-size: 0.8rem; color: var(--rq-text-main);">${escapeHtml(a.description)}</p>` : ''}
        </div>
      `).join('');
    }
  }

  // Render Notes Timeline
  const notesTimeline = document.getElementById('drawer-notes-timeline');
  if (notesTimeline) {
    if (!detail.notes || detail.notes.length === 0) {
      notesTimeline.innerHTML = '<p style="color: var(--rq-text-muted); font-size: 0.85rem;">No investigation notes recorded yet.</p>';
    } else {
      notesTimeline.innerHTML = detail.notes.map(n => `
        <div class="rq-timeline-item">
          <div class="rq-timeline-meta">
            <strong>${escapeHtml(n.authorEmail || `User #${n.authorUserId}`)}</strong> · 
            <span class="rq-badge rq-badge-info" style="font-size: 0.7rem; padding: 0.1rem 0.35rem;">${n.noteType}</span> · 
            ${n.createdAt ? new Date(n.createdAt).toLocaleString() : ''}
          </div>
          <div class="rq-timeline-content">
            ${escapeHtml(n.content)}
          </div>
        </div>
      `).join('');
    }
  }

  // Render Decision Display
  const decisionDisplay = document.getElementById('drawer-decision-display');
  if (decisionDisplay) {
    if (!detail.decisions || detail.decisions.length === 0) {
      decisionDisplay.innerHTML = '<p style="color: var(--rq-text-muted); font-size: 0.85rem;">No formal adjudication decision recorded yet.</p>';
    } else {
      decisionDisplay.innerHTML = detail.decisions.map(d => `
        <div style="background: #f0fdf4; border: 1px solid #bbf7d0; border-radius: var(--rq-radius); padding: 0.85rem;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.35rem;">
            <strong style="color: var(--rq-low); font-size: 0.95rem;">Decision: ${d.decisionType}</strong>
            <span style="font-size: 0.75rem; color: var(--rq-text-muted);">${d.decidedAt ? new Date(d.decidedAt).toLocaleString() : ''}</span>
          </div>
          <p style="margin: 0 0 0.35rem 0; font-size: 0.85rem;"><strong>Rationale:</strong> ${escapeHtml(d.rationale)}</p>
          ${d.evidenceConsidered ? `<p style="margin: 0; font-size: 0.8rem; color: var(--rq-text-muted);"><strong>Evidence Considered:</strong> ${escapeHtml(d.evidenceConsidered)}</p>` : ''}
        </div>
      `).join('');
    }
  }

  // Render Enforcements
  const enforcementsList = document.getElementById('drawer-enforcements-list');
  if (enforcementsList) {
    if (!detail.enforcementActions || detail.enforcementActions.length === 0) {
      enforcementsList.innerHTML = '<p style="color: var(--rq-text-muted); font-size: 0.85rem;">No enforcement actions proposed for this case.</p>';
    } else {
      enforcementsList.innerHTML = detail.enforcementActions.map(e => `
        <div style="background: #ffffff; border: 1px solid var(--rq-border); border-radius: var(--rq-radius); padding: 0.85rem; margin-bottom: 0.5rem;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.35rem;">
            <div>
              <strong style="font-size: 0.9rem;">${e.actionType}</strong>
              <span class="rq-badge rq-badge-status-${(e.status || 'proposed').toLowerCase()}" style="margin-left: 0.5rem;">${e.status}</span>
            </div>
            <code style="font-size: 0.75rem; color: var(--rq-text-muted);">${escapeHtml(e.actionReference)}</code>
          </div>
          <div style="font-size: 0.8rem; margin-bottom: 0.35rem;">
            Target: <code>${escapeHtml(e.targetId)}</code> (${e.scope}) · Policy: <strong>${escapeHtml(e.policyBasis)}</strong>
          </div>
          <p style="margin: 0 0 0.5rem 0; font-size: 0.8rem; color: var(--rq-text-muted);">${escapeHtml(e.justification)}</p>
          <div style="display: flex; justify-content: space-between; align-items: center; border-top: 1px solid var(--rq-border); padding-top: 0.4rem;">
            <span style="font-size: 0.75rem; color: var(--rq-text-muted);">
              Proposed by User #${e.proposerUserId} ${e.approverUserId ? `· Approved by User #${e.approverUserId}` : ''}
            </span>
            <div style="display: flex; gap: 0.35rem;">
              ${(e.status === 'PROPOSED' || e.status === 'PENDING_APPROVAL') ? `
                <button class="rq-btn rq-btn-primary btn-approve-enf" data-ref="${e.actionReference}" style="padding: 0.2rem 0.5rem; font-size: 0.75rem;">
                  Approve (Dual-Control)
                </button>
                <button class="rq-btn rq-btn-secondary btn-reject-enf" data-ref="${e.actionReference}" style="padding: 0.2rem 0.5rem; font-size: 0.75rem;">
                  Reject
                </button>
              ` : ''}
              ${(e.status === 'APPROVED' || e.status === 'EXECUTED') ? `
                <button class="rq-btn rq-btn-secondary btn-revoke-enf" data-ref="${e.actionReference}" style="padding: 0.2rem 0.5rem; font-size: 0.75rem;">
                  Revoke
                </button>
              ` : ''}
            </div>
          </div>
        </div>
      `).join('');

      // Wire enforcement action buttons
      enforcementsList.querySelectorAll('.btn-approve-enf').forEach(btn => {
        btn.addEventListener('click', handleApproveEnforcement);
      });
      enforcementsList.querySelectorAll('.btn-reject-enf').forEach(btn => {
        btn.addEventListener('click', handleRejectEnforcement);
      });
      enforcementsList.querySelectorAll('.btn-revoke-enf').forEach(btn => {
        btn.addEventListener('click', handleRevokeEnforcement);
      });
    }
  }
}

// =============================================================================
// ACTION HANDLERS
// =============================================================================

async function handleAddNote(e) {
  e.preventDefault();
  if (!activeCase) return;

  const contentInput = document.getElementById('note-content');
  const typeSelect = document.getElementById('note-type');
  const content = contentInput ? contentInput.value.trim() : '';
  const noteType = typeSelect ? typeSelect.value : 'ANALYSIS';

  if (!content) return;

  try {
    await reviewQueueApi.addNote(currentCompanyId, activeCase.investigationCase.caseReference, {
      content,
      noteType
    });
    contentInput.value = '';
    // Reload case detail
    openCaseDrawer(activeCase.investigationCase.caseReference);
    loadCases();
  } catch (err) {
    alert('Failed to add note: ' + err.message);
  }
}

async function handleRecordDecision(e) {
  e.preventDefault();
  if (!activeCase) return;

  const typeSelect = document.getElementById('decision-type');
  const rationaleInput = document.getElementById('decision-rationale');
  const decisionType = typeSelect ? typeSelect.value : '';
  const rationale = rationaleInput ? rationaleInput.value.trim() : '';

  if (!decisionType || !rationale) return;

  try {
    await reviewQueueApi.recordDecision(currentCompanyId, activeCase.investigationCase.caseReference, {
      decisionType,
      rationale
    });
    alert(`Case successfully resolved with decision: ${decisionType}`);
    openCaseDrawer(activeCase.investigationCase.caseReference);
    loadMetrics();
    loadCases();
  } catch (err) {
    alert('Failed to record decision: ' + err.message);
  }
}

async function handleProposeEnforcement(e) {
  e.preventDefault();
  if (!activeCase) return;

  const actionTypeSelect = document.getElementById('enf-action-type');
  const targetIdInput = document.getElementById('enf-target-id');
  const policyBasisInput = document.getElementById('enf-policy-basis');
  const justificationInput = document.getElementById('enf-justification');

  const actionType = actionTypeSelect ? actionTypeSelect.value : '';
  const targetId = targetIdInput ? targetIdInput.value.trim() : '';
  const policyBasis = policyBasisInput ? policyBasisInput.value.trim() : '';
  const justification = justificationInput ? justificationInput.value.trim() : '';

  if (!actionType || !targetId || !policyBasis || !justification) return;

  try {
    await reviewQueueApi.proposeEnforcement(currentCompanyId, activeCase.investigationCase.caseReference, {
      actionType,
      targetId,
      policyBasis,
      justification,
      requiresDualControl: true
    });
    alert('Enforcement action proposed. Dual-control secondary authorization required.');
    targetIdInput.value = '';
    justificationInput.value = '';
    openCaseDrawer(activeCase.investigationCase.caseReference);
    loadMetrics();
  } catch (err) {
    alert('Failed to propose enforcement: ' + err.message);
  }
}

async function handleApproveEnforcement(e) {
  const actionRef = e.currentTarget.getAttribute('data-ref');
  if (!actionRef) return;

  const notes = prompt('Enter approval notes / justification:', 'Approved upon review of evidence');
  if (notes === null) return;

  try {
    await reviewQueueApi.approveEnforcement(currentCompanyId, actionRef, {
      approvalNotes: notes,
      executeImmediately: true
    });
    alert('Enforcement action successfully approved and executed.');
    if (activeCase) openCaseDrawer(activeCase.investigationCase.caseReference);
    loadMetrics();
  } catch (err) {
    alert('Approval Failed (Separation of duties check): ' + err.message);
  }
}

async function handleRejectEnforcement(e) {
  const actionRef = e.currentTarget.getAttribute('data-ref');
  if (!actionRef) return;

  const reason = prompt('Enter mandatory rejection reason:');
  if (!reason) return;

  try {
    await reviewQueueApi.rejectEnforcement(currentCompanyId, actionRef, { rejectionReason: reason });
    alert('Enforcement action rejected.');
    if (activeCase) openCaseDrawer(activeCase.investigationCase.caseReference);
    loadMetrics();
  } catch (err) {
    alert('Failed to reject enforcement: ' + err.message);
  }
}

async function handleRevokeEnforcement(e) {
  const actionRef = e.currentTarget.getAttribute('data-ref');
  if (!actionRef) return;

  const reason = prompt('Enter mandatory revocation reason:');
  if (!reason) return;

  try {
    await reviewQueueApi.revokeEnforcement(currentCompanyId, actionRef, { revocationReason: reason });
    alert('Enforcement action revoked.');
    if (activeCase) openCaseDrawer(activeCase.investigationCase.caseReference);
    loadMetrics();
  } catch (err) {
    alert('Failed to revoke enforcement: ' + err.message);
  }
}

async function handleCreateCase(e) {
  e.preventDefault();
  const companyInput = document.getElementById('modal-company-id');
  const typeSelect = document.getElementById('modal-subject-type');
  const idInput = document.getElementById('modal-subject-id');
  const prioritySelect = document.getElementById('modal-priority');
  const objInput = document.getElementById('modal-objective');

  const companyId = companyInput ? parseInt(companyInput.value, 10) : 1;
  const subjectType = typeSelect ? typeSelect.value : 'REFERRAL_SUBMISSION';
  const subjectId = idInput ? idInput.value.trim() : '';
  const priority = prioritySelect ? prioritySelect.value : 'MEDIUM';
  const investigationObjective = objInput ? objInput.value.trim() : '';

  try {
    const newCase = await reviewQueueApi.createCase(companyId, {
      companyId,
      subjectType,
      subjectId,
      priority,
      investigationObjective
    });
    alert(`Case created: ${newCase.caseReference}`);
    const modal = document.getElementById('modal-create-case');
    if (modal) modal.close();
    loadMetrics();
    loadCases();
  } catch (err) {
    alert('Failed to create case: ' + err.message);
  }
}

async function handleViewPolicies() {
  try {
    const policies = await reviewQueueApi.getPolicies();
    if (!policies || policies.length === 0) {
      alert('No active queue policies found.');
      return;
    }
    const msg = policies.map(p => `• [${p.policyCode}] ${p.policyName} (Min Risk: ${p.minRiskScoreThreshold}, SLA: ${p.slaHours}h, Dual-Control: ${p.requireDualControlEnforcement})`).join('\n\n');
    alert('Active Review Queue Policies:\n\n' + msg);
  } catch (err) {
    alert('Failed to fetch policies: ' + err.message);
  }
}

// =============================================================================
// UTILITIES
// =============================================================================

function setElemText(id, text) {
  const elem = document.getElementById(id);
  if (elem) elem.textContent = text;
}

function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}

