/**
 * HirrApp Enterprise Audit Integrity, Evidence Retention & Compliance Reporting UI Controller
 * Module 134 - Phase 30
 */
document.addEventListener('DOMContentLoaded', () => {
  const state = {
    currentTab: 'tab-explorer',
    userRole: localStorage.getItem('user_role') || 'ROLE_SUPPORT_LEAD',
    userEmail: localStorage.getItem('user_email') || 'lead@hyrrapp.internal',
    summary: null,
    events: [],
    evidence: [],
    policies: [],
    holds: [],
    reports: [],
    checkpoints: []
  };

  const isAuditor = state.userRole === 'ROLE_SUPPORT_AUDITOR' || state.userRole === 'ROLE_SUPPORT_QUALITY_AUDITOR';

  // Enforce Auditor Zero-Mutation UI Guard (INV-AUD-04)
  if (isAuditor) {
    document.querySelectorAll('.btn-mutation').forEach(btn => {
      btn.disabled = true;
      btn.title = 'Auditor Zero-Mutation Guard: Read-only access';
      btn.style.opacity = '0.5';
      btn.style.cursor = 'not-allowed';
    });
  }

  // Initialize Tabs
  const tabBtns = document.querySelectorAll('.tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      const targetPanelId = btn.getAttribute('aria-controls');
      tabBtns.forEach(b => {
        b.setAttribute('aria-selected', 'false');
      });
      btn.setAttribute('aria-selected', 'true');

      document.querySelectorAll('.tab-panel').forEach(panel => {
        panel.classList.remove('active');
      });
      const targetPanel = document.getElementById(targetPanelId);
      if (targetPanel) {
        targetPanel.classList.add('active');
      }
      state.currentTab = targetPanelId;
    });
  });

  // Load Initial Summary Metrics
  async function loadSummary() {
    try {
      const res = await AuditReportingApi.getSummary();
      if (res && res.data) {
        state.summary = res.data;
        document.getElementById('kpi-total-events').textContent = (res.data.totalEvents || 0).toLocaleString();
        document.getElementById('kpi-events-24h').textContent = (res.data.eventsLast24h || 0).toLocaleString();
        document.getElementById('kpi-chain-status').textContent = res.data.globalChainStatus || 'VERIFIED';
        document.getElementById('kpi-evidence-count').textContent = (res.data.totalEvidenceItems || 0).toLocaleString();
        document.getElementById('kpi-active-holds').textContent = (res.data.activeLegalHolds || 0).toLocaleString();
      }
    } catch (err) {
      console.warn('Could not load summary metrics:', err.message);
    }
  }

  // Load Audit Explorer Events
  async function loadEvents() {
    const tableBody = document.getElementById('events-table-body');
    if (!tableBody) return;
    tableBody.innerHTML = '<tr><td colspan="7" style="text-align:center;">Loading audit events...</td></tr>';

    try {
      const res = await AuditReportingApi.searchEvents({ page: 0, size: 25 });
      if (res && res.data && res.data.content) {
        state.events = res.data.content;
        renderEventsTable(res.data.content);
      }
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#ef4444;">Failed to load events: ${err.message}</td></tr>`;
    }
  }

  function renderEventsTable(events) {
    const tableBody = document.getElementById('events-table-body');
    if (!tableBody) return;
    if (events.length === 0) {
      tableBody.innerHTML = '<tr><td colspan="7" style="text-align:center;">No audit records found.</td></tr>';
      return;
    }

    tableBody.innerHTML = events.map(evt => `
      <tr>
        <td><code>${escapeHtml(evt.eventId)}</code></td>
        <td><span class="badge ${getOutcomeBadgeClass(evt.outcome)}">${escapeHtml(evt.outcome)}</span></td>
        <td><strong>${escapeHtml(evt.eventCategory)}</strong><br><small style="color:#64748b;">${escapeHtml(evt.eventType)}</small></td>
        <td>${escapeHtml(evt.actorEmail)}</td>
        <td>${escapeHtml(evt.action)} (${escapeHtml(evt.targetResourceType)})</td>
        <td><code>Seq #${evt.chainSequence}</code></td>
        <td><small>${new Date(evt.recordedAt).toLocaleString()}</small></td>
      </tr>
    `).join('');
  }

  // Run Hash Chain Integrity Verification
  const verifyBtn = document.getElementById('btn-run-verification');
  if (verifyBtn) {
    verifyBtn.addEventListener('click', async () => {
      const resultCard = document.getElementById('verification-result-box');
      if (resultCard) {
        resultCard.style.display = 'block';
        resultCard.innerHTML = '<p>Running cryptographic SHA-256 hash chain verification...</p>';
      }
      try {
        const res = await AuditReportingApi.verifyIntegrity({ partitionKey: 'GLOBAL' });
        if (res && res.data) {
          const outcome = res.data;
          const isVerified = outcome.status === 'VERIFIED';
          resultCard.innerHTML = `
            <div style="border-left: 4px solid ${isVerified ? '#10b981' : '#ef4444'}; padding-left: 1rem;">
              <h4 style="color: ${isVerified ? '#065f46' : '#991b1b'};">${outcome.status}: ${isVerified ? 'Audit Hash Chain Mathematically Intact' : 'Integrity Compromise Detected'}</h4>
              <p>Records Verified: <strong>${outcome.recordsChecked}</strong> | Algorithm: <strong>${outcome.algorithm}</strong> | Duration: <strong>${outcome.durationMs}ms</strong></p>
              <p>Latest Sealed Hash: <code>${escapeHtml(outcome.latestHash)}</code></p>
              ${outcome.mismatchedEventId ? `<p style="color:#dc2626;">Mismatched Event ID: <strong>${escapeHtml(outcome.mismatchedEventId)}</strong> at Sequence <strong>${outcome.mismatchedSequence}</strong>. Reason: ${escapeHtml(outcome.mismatchDetails)}</p>` : ''}
            </div>
          `;
        }
      } catch (err) {
        if (resultCard) {
          resultCard.innerHTML = `<p style="color:#ef4444;">Verification execution failed: ${err.message}</p>`;
        }
      }
    });
  }

  // Utility helpers
  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function getOutcomeBadgeClass(outcome) {
    if (!outcome) return 'badge-warning';
    const upper = outcome.toUpperCase();
    if (upper === 'SUCCESS') return 'badge-success';
    if (upper === 'FAILURE' || upper === 'DENIED') return 'badge-danger';
    return 'badge-warning';
  }

  // Initial loads
  loadSummary();
  loadEvents();
});

