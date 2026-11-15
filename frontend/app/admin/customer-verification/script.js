import { CustomerVerificationAPI } from './api.js';

document.addEventListener('DOMContentLoaded', () => {
  initTabs();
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
      logToConsole('[INFO] Refreshed all verification and audit metrics.');
    });
  }

  const clearConsoleBtn = document.getElementById('btn-clear-console');
  if (clearConsoleBtn) {
    clearConsoleBtn.addEventListener('click', () => {
      const consoleBox = document.getElementById('console-stream');
      if (consoleBox) consoleBox.textContent = '[CONSOLE CLEARED]\n';
    });
  }

  const statusFilter = document.getElementById('filter-challenge-status');
  if (statusFilter) {
    statusFilter.addEventListener('change', () => {
      loadChallenges(statusFilter.value);
    });
  }

  const filterAuditBtn = document.getElementById('btn-filter-audit');
  if (filterAuditBtn) {
    filterAuditBtn.addEventListener('click', () => {
      const cid = (document.getElementById('audit-filter-challenge')?.value || '').trim();
      loadAuditLogs(cid);
    });
  }
}

function logToConsole(message, data = null) {
  const box = document.getElementById('console-stream');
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
    loadChallenges(),
    loadAuditLogs()
  ]);
}

async function loadSummary() {
  try {
    const summary = await CustomerVerificationAPI.getSummary();
    const policiesEl = document.getElementById('kpi-policies');
    if (policiesEl) policiesEl.textContent = `${summary.activePolicies} / ${summary.totalPolicies}`;

    const challengesEl = document.getElementById('kpi-challenges');
    if (challengesEl) challengesEl.textContent = `${summary.pendingChallenges + summary.verifiedChallenges}`;
    const challengesDesc = document.getElementById('kpi-challenges-desc');
    if (challengesDesc) challengesDesc.textContent = `${summary.pendingChallenges} pending, ${summary.verifiedChallenges} verified`;

    const consumedEl = document.getElementById('kpi-consumed');
    if (consumedEl) consumedEl.textContent = `${summary.consumedChallenges}`;

    const abuseEl = document.getElementById('kpi-abuse-blocks');
    if (abuseEl) abuseEl.textContent = `${summary.abuseBlocksCount}`;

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
    console.error('Failed to load verification summary:', err);
  }
}

async function loadPolicies() {
  const tbody = document.querySelector('#policies-table tbody');
  if (!tbody) return;
  try {
    const policies = await CustomerVerificationAPI.getPolicies();
    if (!policies || policies.length === 0) {
      tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--text-muted);">No policies registered.</td></tr>';
      return;
    }

    tbody.innerHTML = policies.map(p => {
      const riskBadge = p.riskLevel === 'CRITICAL' ? 'badge-critical' : 'badge-high';
      const methods = (p.supportedVerificationMethods || []).join(', ');
      return `
        <tr>
          <td><code>${escapeHtml(p.policyId)}</code></td>
          <td><strong>${escapeHtml(p.operationName)}</strong><br><small style="color: var(--text-muted);">${escapeHtml(p.operationId)}</small></td>
          <td style="max-width: 280px; font-size: 12px; color: var(--text-muted);">${escapeHtml(p.description)}</td>
          <td><span class="badge ${riskBadge}">${escapeHtml(p.riskLevel)}</span></td>
          <td><code>${escapeHtml(p.requiredAssuranceLevel)}</code></td>
          <td style="font-size: 11px;">${escapeHtml(methods)}</td>
          <td>${p.challengeTtlSeconds}s / ${p.maxAttempts} attempts</td>
          <td>${p.singleUseRequired ? '<span class="badge badge-active">REQUIRED</span>' : '<span class="badge badge-consumed">OPTIONAL</span>'}</td>
          <td><span class="badge badge-active">${escapeHtml(p.status)}</span></td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('Failed to load policies:', err);
    tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--accent-rose);">Error loading policies: ${escapeHtml(err.message)}</td></tr>`;
  }
}

async function loadChallenges(statusFilter = '') {
  const tbody = document.querySelector('#challenges-table tbody');
  if (!tbody) return;
  try {
    const challenges = await CustomerVerificationAPI.getChallenges(statusFilter);
    if (!challenges || challenges.length === 0) {
      tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--text-muted);">No challenges found.</td></tr>';
      return;
    }

    tbody.innerHTML = challenges.map(c => {
      const statusBadge = getStatusBadgeClass(c.status);
      const isPending = c.status === 'PENDING';
      const isVerified = c.status === 'VERIFIED';

      let actionHtml = '';
      if (isPending) {
        actionHtml = `
          <button class="btn btn-secondary btn-sm btn-action-autofill-verify" data-cid="${escapeHtml(c.challengeId)}">Verify</button>
          <button class="btn btn-danger btn-sm btn-action-revoke" data-cid="${escapeHtml(c.challengeId)}">Revoke</button>
        `;
      } else if (isVerified) {
        actionHtml = `
          <button class="btn btn-primary btn-sm btn-action-autofill-exec" data-cid="${escapeHtml(c.challengeId)}" data-op="${escapeHtml(c.operationId)}" data-rtype="${escapeHtml(c.targetResourceType)}" data-rid="${escapeHtml(c.targetResourceId)}">Execute</button>
        `;
      } else {
        actionHtml = `<span style="font-size: 11px; color: var(--text-muted);">-</span>`;
      }

      return `
        <tr>
          <td><code>${escapeHtml(c.challengeId)}</code></td>
          <td><code>${escapeHtml(c.operationId)}</code></td>
          <td>${escapeHtml(c.requesterEmail || String(c.requesterUserId))}</td>
          <td><strong>${escapeHtml(c.subjectEmail || String(c.subjectUserId))}</strong></td>
          <td>${escapeHtml(c.targetResourceType)}: ${escapeHtml(c.targetResourceId)}</td>
          <td><span class="badge badge-consumed">${escapeHtml(c.scopeType || 'GLOBAL')}</span></td>
          <td><span class="badge ${statusBadge}">${escapeHtml(c.status)}</span></td>
          <td>${c.attemptCount} / ${c.maxAttempts}</td>
          <td style="font-size: 11px; color: var(--text-muted);">${formatDate(c.expiresAt)}</td>
          <td><div style="display: flex; gap: 4px;">${actionHtml}</div></td>
        </tr>
      `;
    }).join('');

    bindChallengeActions();
  } catch (err) {
    console.error('Failed to load challenges:', err);
    tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--accent-rose);">Error loading challenges: ${escapeHtml(err.message)}</td></tr>`;
  }
}

function bindChallengeActions() {
  document.querySelectorAll('.btn-action-autofill-verify').forEach(btn => {
    btn.addEventListener('click', () => {
      const cid = btn.getAttribute('data-cid');
      const verifyInput = document.getElementById('verify-challenge-id');
      if (verifyInput) verifyInput.value = cid;
      switchToTab('tab-console');
      logToConsole(`[AUTOSELECTION] Selected challenge ${cid} for verification.`);
    });
  });

  document.querySelectorAll('.btn-action-autofill-exec').forEach(btn => {
    btn.addEventListener('click', () => {
      const cid = btn.getAttribute('data-cid');
      const op = btn.getAttribute('data-op');
      const rtype = btn.getAttribute('data-rtype');
      const rid = btn.getAttribute('data-rid');

      const execChallengeInput = document.getElementById('exec-challenge-id');
      const execOpInput = document.getElementById('exec-operation-id');
      const execTypeInput = document.getElementById('exec-resource-type');
      const execIdInput = document.getElementById('exec-resource-id');

      if (execChallengeInput) execChallengeInput.value = cid;
      if (execOpInput) execOpInput.value = op;
      if (execTypeInput) execTypeInput.value = rtype;
      if (execIdInput) execIdInput.value = rid;

      switchToTab('tab-console');
      logToConsole(`[AUTOSELECTION] Populated step-up execution form for challenge ${cid}.`);
    });
  });

  document.querySelectorAll('.btn-action-revoke').forEach(btn => {
    btn.addEventListener('click', async () => {
      const cid = btn.getAttribute('data-cid');
      if (!confirm(`Are you sure you want to revoke challenge ${cid}?`)) return;
      try {
        await CustomerVerificationAPI.revokeChallenge(cid, 'Operator manual revocation from UI');
        logToConsole(`[REVOCATION SUCCESS] Challenge ${cid} has been revoked.`);
        await loadAllData();
      } catch (err) {
        logToConsole(`[REVOCATION ERROR] Failed to revoke challenge ${cid}: ${err.message}`);
      }
    });
  });
}

function switchToTab(tabId) {
  const tabs = document.querySelectorAll('.tab-btn');
  tabs.forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

  const targetBtn = document.querySelector(`[data-tab="${tabId}"]`);
  if (targetBtn) targetBtn.classList.add('active');
  const targetContent = document.getElementById(tabId);
  if (targetContent) targetContent.classList.add('active');
}

async function loadAuditLogs(filterChallengeId = '') {
  const tbody = document.querySelector('#audit-table tbody');
  if (!tbody) return;
  try {
    const logs = await CustomerVerificationAPI.getAuditLogs(filterChallengeId);
    if (!logs || logs.length === 0) {
      tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--text-muted);">No audit records found.</td></tr>';
      return;
    }

    tbody.innerHTML = logs.map(a => {
      const resultBadge = a.result === 'SUCCESS' ? 'badge-success' : 'badge-failed';
      return `
        <tr>
          <td><code>${escapeHtml(a.auditId)}</code></td>
          <td><code>${escapeHtml(a.challengeId || '-')}</code></td>
          <td><strong>${escapeHtml(a.action)}</strong></td>
          <td><span class="badge ${resultBadge}">${escapeHtml(a.result)}</span></td>
          <td>${escapeHtml(a.actorEmail)}</td>
          <td>User #${a.subjectUserId}</td>
          <td><code>${escapeHtml(a.operationId)}</code></td>
          <td>${escapeHtml(a.targetResource)}</td>
          <td><span style="color: var(--accent-rose); font-size: 11px;">${escapeHtml(a.failureReason || '-')}</span></td>
          <td style="font-size: 11px; color: var(--text-muted);">${formatDate(a.timestamp)}</td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('Failed to load audit logs:', err);
    tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--accent-rose);">Error loading audit logs: ${escapeHtml(err.message)}</td></tr>`;
  }
}

function initForms() {
  // Step 1: Initiate
  const formInit = document.getElementById('form-initiate');
  if (formInit) {
    formInit.addEventListener('submit', async (e) => {
      e.preventDefault();
      const payload = {
        operationId: document.getElementById('init-operation').value,
        subjectUserId: parseInt(document.getElementById('init-subject-id').value, 10),
        targetResourceType: document.getElementById('init-resource-type').value,
        targetResourceId: document.getElementById('init-resource-id').value,
        scopeType: 'GLOBAL',
        verificationMethod: 'EMAIL_OTP'
      };

      try {
        logToConsole('[STEP 1 INITIATING] Dispatching verification challenge...', payload);
        const res = await CustomerVerificationAPI.initiateChallenge(payload);
        logToConsole('[STEP 1 SUCCESS] Challenge created successfully. Zero-plaintext security guarantee active.', res);

        // Autofill Step 2
        const vChallengeInput = document.getElementById('verify-challenge-id');
        if (vChallengeInput) vChallengeInput.value = res.challengeId;

        await loadAllData();
      } catch (err) {
        logToConsole('[STEP 1 ERROR] Failed to initiate challenge: ' + err.message);
      }
    });
  }

  // Step 2: Verify
  const formVerify = document.getElementById('form-verify');
  if (formVerify) {
    formVerify.addEventListener('submit', async (e) => {
      e.preventDefault();
      const challengeId = document.getElementById('verify-challenge-id').value.trim();
      const code = document.getElementById('verify-code').value.trim();

      try {
        logToConsole(`[STEP 2 VERIFYING] Submitting code for challenge ${challengeId}...`);
        const res = await CustomerVerificationAPI.verifyChallenge(challengeId, code);
        if (res.verified) {
          logToConsole('[STEP 2 SUCCESS] Challenge verified! Step-up authorization token issued.', res);

          // Autofill Step 3
          const execChallengeInput = document.getElementById('exec-challenge-id');
          if (execChallengeInput) execChallengeInput.value = res.challengeId;
        } else {
          logToConsole('[STEP 2 FAILED] Verification failed: ' + res.message, res);
        }
        await loadAllData();
      } catch (err) {
        logToConsole('[STEP 2 ERROR] Verification error: ' + err.message);
      }
    });
  }

  // Step 3: Execute
  const formExec = document.getElementById('form-execute');
  if (formExec) {
    formExec.addEventListener('submit', async (e) => {
      e.preventDefault();
      const payload = {
        verificationChallengeId: document.getElementById('exec-challenge-id').value.trim(),
        operationId: document.getElementById('exec-operation-id').value.trim(),
        targetResourceType: document.getElementById('exec-resource-type').value.trim(),
        targetResourceId: document.getElementById('exec-resource-id').value.trim(),
        scopeType: 'GLOBAL',
        parameters: { executedVia: 'Admin-Verification-Console-Module19' }
      };

      try {
        logToConsole('[STEP 3 EXECUTING] Executing sensitive operation with single-use token...', payload);
        const res = await CustomerVerificationAPI.executeSensitiveOperation(payload);
        logToConsole('[STEP 3 SUCCESS] Sensitive operation successfully executed and token consumed.', res);
        await loadAllData();
      } catch (err) {
        logToConsole('[STEP 3 REJECTED] Sensitive operation execution rejected: ' + err.message);
        await loadAllData();
      }
    });
  }
}

function getStatusBadgeClass(status) {
  switch ((status || '').toUpperCase()) {
    case 'VERIFIED': return 'badge-verified';
    case 'PENDING': return 'badge-pending';
    case 'CONSUMED': return 'badge-consumed';
    case 'EXPIRED': return 'badge-failed';
    case 'FAILED': return 'badge-failed';
    case 'REVOKED': return 'badge-revoked';
    default: return 'badge-pending';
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

