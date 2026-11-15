/**
 * Module 136 — AI-Assisted Support Resolution & Intelligent Case Copilot
 * Frontend Controller (frontend/app/support-copilot/copilot.js)
 *
 * Security Invariant: All model-generated and ticket-supplied strings are rendered
 * strictly via textContent / safe DOM node creation — never innerHTML.
 */

import { CopilotApi } from './copilot.api.js';

const state = {
  ticketReference: 'TKT-2026-0101',
  companyScope: 'COMP-ACME-01',
  overview: null,
  currentDraft: null,
  currentClassification: null,
  readOnlyAuditor: false
};

function setText(id, value) {
  const el = document.getElementById(id);
  if (el) {
    el.textContent = value !== undefined && value !== null && value !== '' ? String(value) : '—';
  }
}

function showStatusBanner(message, isError = false) {
  const banner = document.getElementById('status-live-region');
  if (!banner) return;
  banner.hidden = false;
  banner.textContent = message;
  banner.style.backgroundColor = isError ? '#7f1d1d' : '#1e3a8a';
}

function initTabs() {
  const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
  const panels = Array.from(document.querySelectorAll('[role="tabpanel"]'));

  function activateTab(selectedTab) {
    tabs.forEach(tab => {
      const isSelected = tab === selectedTab;
      tab.setAttribute('aria-selected', String(isSelected));
      const panelId = tab.getAttribute('aria-controls');
      const panel = document.getElementById(panelId);
      if (panel) {
        panel.hidden = !isSelected;
      }
    });
  }

  tabs.forEach((tab, idx) => {
    tab.addEventListener('click', () => activateTab(tab));
    tab.addEventListener('keydown', (e) => {
      if (e.key === 'ArrowRight') {
        e.preventDefault();
        const next = tabs[(idx + 1) % tabs.length];
        next.focus();
        activateTab(next);
      } else if (e.key === 'ArrowLeft') {
        e.preventDefault();
        const prev = tabs[(idx - 1 + tabs.length) % tabs.length];
        prev.focus();
        activateTab(prev);
      }
    });
  });
}

function renderProviderStatus(providerStatus) {
  if (!providerStatus) return;
  const badge = document.getElementById('provider-mode-badge');
  if (badge) {
    badge.textContent = `${providerStatus.activeProviderId || 'MOCK_INTERNAL'} (${providerStatus.executionMode || 'FALLBACK'})`;
    badge.className = providerStatus.externalProviderConfigured ? 'badge badge-success' : 'badge badge-warning';
  }
  setText('provider-disclosure-text', providerStatus.honestDisclosure || '');
}

function renderSummary(summary, canReadInternalNotes) {
  if (!summary) {
    setText('sum-reported-problem', 'No summary generated yet for this ticket.');
    return;
  }
  setText('sum-reported-problem', summary.reportedProblem);
  setText('sum-affected-func', summary.affectedFunctionality);
  setText('sum-observed-errors', summary.observedErrors);
  setText('sum-attempted', summary.attemptedTroubleshooting);
  setText('sum-confirmed-findings', summary.confirmedFindings);
  setText('sum-next-steps', `${summary.unresolvedQuestions || ''} | Next: ${summary.suggestedNextSteps || ''}`);

  const staleBanner = document.getElementById('summary-stale-banner');
  if (staleBanner) {
    staleBanner.hidden = !summary.stale;
    setText('summary-stale-reason', summary.stalenessReason || 'New messages arrived after summary generation.');
  }

  const internalBox = document.getElementById('sum-internal-notes-box');
  if (internalBox) {
    internalBox.hidden = !canReadInternalNotes;
    setText('sum-internal-notes', summary.authorizedInternalNotesSummary || 'No internal notes recorded.');
  }

  const chronoList = document.getElementById('sum-chronology-list');
  if (chronoList) {
    chronoList.replaceChildren();
    (summary.chronology || []).forEach(entry => {
      const li = document.createElement('li');
      li.textContent = `[${entry.timestamp || ''}] (${entry.actor || 'EVENT'}): ${entry.event || ''}`;
      chronoList.appendChild(li);
    });
  }
}

function renderRecommendations(recommendations) {
  const container = document.getElementById('recommendations-container');
  if (!container) return;
  container.replaceChildren();

  if (!recommendations || recommendations.length === 0) {
    const empty = document.createElement('p');
    empty.textContent = 'No troubleshooting recommendations generated yet.';
    container.appendChild(empty);
    return;
  }

  recommendations.forEach(rec => {
    const card = document.createElement('div');
    card.className = 'kv-item';
    card.style.marginBottom = '12px';

    const header = document.createElement('div');
    header.className = 'action-row';
    header.style.marginTop = '0';
    header.style.justifyContent = 'space-between';

    const badge = document.createElement('span');
    badge.className = rec.evidenceStrength === 'INSUFFICIENT_EVIDENCE' ? 'badge badge-danger' : 'badge badge-success';
    badge.textContent = `${rec.evidenceType} • Strength: ${rec.evidenceStrength} (${rec.sourceVersion || 'v1'})`;

    const decisionBadge = document.createElement('span');
    decisionBadge.className = 'badge badge-info';
    decisionBadge.textContent = `Decision: ${rec.agentDecision || 'PENDING'}`;

    header.appendChild(badge);
    header.appendChild(decisionBadge);

    const actionText = document.createElement('p');
    actionText.style.fontWeight = '600';
    actionText.textContent = rec.suggestedAction;

    const relevance = document.createElement('p');
    relevance.style.fontSize = '0.86rem';
    relevance.textContent = `Relevance: ${rec.relevanceExplanation || '—'} | Verification: ${rec.verificationSteps || '—'} | Limitations: ${rec.knownLimitations || '—'}`;

    const btnRow = document.createElement('div');
    btnRow.className = 'action-row';

    const acceptBtn = document.createElement('button');
    acceptBtn.type = 'button';
    acceptBtn.className = 'btn btn-success';
    acceptBtn.textContent = 'Accept Step';
    acceptBtn.disabled = state.readOnlyAuditor;
    acceptBtn.addEventListener('click', async () => {
      try {
        await CopilotApi.decideRecommendation(state.ticketReference, rec.recommendationId, 'ACCEPTED', 'Verified by agent', state.companyScope);
        showStatusBanner(`Recommendation ${rec.recommendationId} marked ACCEPTED.`);
        await loadWorkspace();
      } catch (err) {
        showStatusBanner(err.message, true);
      }
    });

    const rejectBtn = document.createElement('button');
    rejectBtn.type = 'button';
    rejectBtn.className = 'btn btn-danger';
    rejectBtn.textContent = 'Reject Step';
    rejectBtn.disabled = state.readOnlyAuditor;
    rejectBtn.addEventListener('click', async () => {
      try {
        await CopilotApi.decideRecommendation(state.ticketReference, rec.recommendationId, 'REJECTED', 'Not applicable to case', state.companyScope);
        showStatusBanner(`Recommendation ${rec.recommendationId} marked REJECTED.`);
        await loadWorkspace();
      } catch (err) {
        showStatusBanner(err.message, true);
      }
    });

    btnRow.appendChild(acceptBtn);
    btnRow.appendChild(rejectBtn);

    card.appendChild(header);
    card.appendChild(actionText);
    card.appendChild(relevance);
    card.appendChild(btnRow);
    container.appendChild(card);
  });
}

function renderDraft(draft) {
  state.currentDraft = draft;
  const editor = document.getElementById('draft-editor-textarea');
  const statusBadge = document.getElementById('draft-status-badge');
  const warningBox = document.getElementById('draft-policy-warnings');

  if (!draft) {
    if (editor) editor.value = '';
    if (statusBadge) statusBadge.textContent = 'NO_DRAFT';
    if (warningBox) warningBox.hidden = true;
    return;
  }

  if (editor) {
    editor.value = draft.editedContent || draft.draftContent || '';
  }
  if (statusBadge) {
    statusBadge.textContent = `${draft.draftStatus} (${draft.validationStatus})`;
  }
  if (warningBox) {
    const warnings = draft.policyWarnings || [];
    warningBox.hidden = warnings.length === 0;
    warningBox.textContent = warnings.join(' | ');
  }
}

function renderMissingInfo(findings) {
  const container = document.getElementById('missing-info-container');
  if (!container) return;
  container.replaceChildren();

  if (!findings || findings.length === 0) {
    const empty = document.createElement('p');
    empty.textContent = 'No missing-information findings detected.';
    container.appendChild(empty);
    return;
  }

  findings.forEach(item => {
    const card = document.createElement('div');
    card.className = 'kv-item';
    card.style.marginBottom = '10px';

    const title = document.createElement('div');
    title.style.fontWeight = '700';
    title.textContent = `[${item.necessity}] ${item.missingCategory} (${item.status}) — ${item.description}`;

    const why = document.createElement('p');
    why.style.fontSize = '0.86rem';
    why.textContent = `Why it matters: ${item.whyItMatters} | Suggested Question: "${item.suggestedQuestion}"`;

    const actions = document.createElement('div');
    actions.className = 'action-row';

    const insertBtn = document.createElement('button');
    insertBtn.type = 'button';
    insertBtn.className = 'btn btn-secondary';
    insertBtn.textContent = 'Insert Question into Draft';
    insertBtn.addEventListener('click', () => {
      const draftTextarea = document.getElementById('draft-editor-textarea');
      if (draftTextarea) {
        draftTextarea.value = `${draftTextarea.value}\n\nFollow-up question: ${item.suggestedQuestion}`.trim();
        showStatusBanner('Inserted follow-up question into customer draft editor.');
      }
    });

    const dismissBtn = document.createElement('button');
    dismissBtn.type = 'button';
    dismissBtn.className = 'btn btn-danger';
    dismissBtn.textContent = 'Dismiss Finding';
    dismissBtn.disabled = state.readOnlyAuditor || item.status === 'DISMISSED';
    dismissBtn.addEventListener('click', async () => {
      try {
        await CopilotApi.dismissMissingInfo(state.ticketReference, item.findingId, 'Already clarified with customer', state.companyScope);
        showStatusBanner(`Dismissed finding ${item.findingId}.`);
        await loadWorkspace();
      } catch (err) {
        showStatusBanner(err.message, true);
      }
    });

    actions.appendChild(insertBtn);
    actions.appendChild(dismissBtn);

    card.appendChild(title);
    card.appendChild(why);
    card.appendChild(actions);
    container.appendChild(card);
  });
}

function renderClassification(cls) {
  state.currentClassification = cls;
  if (!cls) return;
  setText('cls-category', cls.recommendedCategory);
  setText('cls-product-area', `${cls.recommendedProductArea} / ${cls.recommendedIssueType}`);
  setText('cls-queue', cls.recommendedQueue);
  setText('cls-priority', `${cls.recommendedPriority} (${cls.recommendedSeverity}) — Status: ${cls.decisionStatus}`);
  setText('cls-rationale', `${cls.rationale} | Escalation: ${cls.escalationRecommendation || 'None'}`);

  const downgradeAlert = document.getElementById('classification-downgrade-alert');
  if (downgradeAlert) {
    downgradeAlert.hidden = !cls.priorityDowngradeBlocked;
  }
}

async function loadUsageTelemetry() {
  try {
    const usage = await CopilotApi.getUsageMetrics(state.companyScope, state.companyScope);
    if (!usage) return;
    setText('usg-total-ops', usage.totalOperations);
    setText('usg-injections-blocked', usage.promptInjectionsBlocked);
    setText('usg-redactions', usage.redactionsAppliedCount);
    setText('usg-user-quota', `${usage.userRequestsLastMinute} / ${usage.maxUserRequestsPerMinute}`);
  } catch (err) {
    // Non-fatal in UI preview
  }
}

async function loadWorkspace() {
  const refInput = document.getElementById('ticket-ref-input');
  const scopeInput = document.getElementById('company-scope-input');
  if (refInput) state.ticketReference = refInput.value.trim() || 'TKT-2026-0101';
  if (scopeInput) state.companyScope = scopeInput.value.trim() || 'COMP-ACME-01';

  try {
    const overview = await CopilotApi.getWorkspaceOverview(state.ticketReference, state.companyScope);
    state.overview = overview;
    state.readOnlyAuditor = Boolean(overview.readOnlyAuditor);

    setText('ctx-ticket-ref', overview.ticketReference);
    setText('ctx-company-id', overview.companyId);
    setText('ctx-subject', overview.ticketSubject);
    setText('ctx-status', overview.ticketStatus);
    setText('ctx-priority', overview.ticketPriority);

    renderProviderStatus(overview.providerStatus);
    renderSummary(overview.latestSummary, overview.canReadInternalNotes);
    renderRecommendations(overview.recommendations || []);
    renderDraft(overview.latestDraft);
    renderMissingInfo(overview.missingInfoFindings || []);
    renderClassification(overview.latestClassification);
    await loadUsageTelemetry();
  } catch (err) {
    showStatusBanner(`Copilot Notice (${err.category || 'ERROR'}): ${err.message}`, true);
  }
}

function bindEvents() {
  document.getElementById('load-case-btn')?.addEventListener('click', loadWorkspace);

  document.getElementById('regenerate-summary-btn')?.addEventListener('click', async () => {
    try {
      showStatusBanner('Generating grounded ticket summary...');
      const summary = await CopilotApi.generateSummary(state.ticketReference, true, state.companyScope);
      renderSummary(summary, state.overview ? state.overview.canReadInternalNotes : true);
      showStatusBanner('Ticket summary updated.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('generate-recs-btn')?.addEventListener('click', async () => {
    try {
      showStatusBanner('Searching approved knowledge base & generating recommendations...');
      const recs = await CopilotApi.generateRecommendations(state.ticketReference, state.companyScope);
      renderRecommendations(recs);
      showStatusBanner('Troubleshooting recommendations updated.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('generate-draft-btn')?.addEventListener('click', async () => {
    try {
      const instructions = document.getElementById('draft-instructions-input')?.value || '';
      showStatusBanner('Generating customer-safe response draft...');
      const draft = await CopilotApi.generateDraft(state.ticketReference, { agentInstructions: instructions }, state.companyScope);
      renderDraft(draft);
      showStatusBanner('Customer draft ready for human review.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('save-draft-edit-btn')?.addEventListener('click', async () => {
    if (!state.currentDraft) return;
    try {
      const editedContent = document.getElementById('draft-editor-textarea')?.value || '';
      const updated = await CopilotApi.reviewDraft(state.ticketReference, state.currentDraft.draftId, {
        action: 'SAVE_EDIT',
        editedContent,
        humanReviewedConfirmed: false
      }, state.companyScope);
      renderDraft(updated);
      showStatusBanner('Edited draft saved.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('insert-into-composer-btn')?.addEventListener('click', async () => {
    if (!state.currentDraft) return;
    const confirmed = document.getElementById('human-review-checkbox')?.checked;
    if (!confirmed) {
      showStatusBanner('INV-COP-02: Please check the human review confirmation box before approving the draft.', true);
      return;
    }
    try {
      const editedContent = document.getElementById('draft-editor-textarea')?.value || '';
      const updated = await CopilotApi.reviewDraft(state.ticketReference, state.currentDraft.draftId, {
        action: 'APPROVE_FOR_COMPOSER',
        editedContent,
        humanReviewedConfirmed: true
      }, state.companyScope);
      renderDraft(updated);
      const composer = document.getElementById('agent-composer-textarea');
      if (composer) composer.value = updated.editedContent || updated.draftContent;
      showStatusBanner('Draft approved and inserted into the Support Agent Reply Composer.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('approve-and-send-btn')?.addEventListener('click', async () => {
    if (!state.currentDraft) return;
    const confirmed = document.getElementById('human-review-checkbox')?.checked;
    if (!confirmed) {
      showStatusBanner('INV-COP-02: Explicit human review confirmation is required before sending.', true);
      return;
    }
    try {
      const editedContent = document.getElementById('draft-editor-textarea')?.value || '';
      const updated = await CopilotApi.reviewDraft(state.ticketReference, state.currentDraft.draftId, {
        action: 'APPROVE_AND_SEND',
        editedContent,
        humanReviewedConfirmed: true
      }, state.companyScope);
      renderDraft(updated);
      showStatusBanner(`Approved response sent via support workflow (Message ID: ${updated.dispatchedMessageId || 'recorded'}).`);
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('discard-draft-btn')?.addEventListener('click', async () => {
    if (!state.currentDraft) return;
    try {
      const updated = await CopilotApi.reviewDraft(state.ticketReference, state.currentDraft.draftId, {
        action: 'DISCARD',
        humanReviewedConfirmed: false
      }, state.companyScope);
      renderDraft(updated);
      showStatusBanner('Draft discarded.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('detect-missing-info-btn')?.addEventListener('click', async () => {
    try {
      const findings = await CopilotApi.detectMissingInfo(state.ticketReference, state.companyScope);
      renderMissingInfo(findings);
      showStatusBanner('Missing-information analysis complete.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('recommend-classification-btn')?.addEventListener('click', async () => {
    try {
      const cls = await CopilotApi.recommendClassification(state.ticketReference, state.companyScope);
      renderClassification(cls);
      showStatusBanner('Classification recommendation updated.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('accept-classification-btn')?.addEventListener('click', async () => {
    if (!state.currentClassification) return;
    try {
      const cls = await CopilotApi.decideClassification(
        state.ticketReference,
        state.currentClassification.classificationId,
        { decision: 'ACCEPTED', notes: 'Approved by support specialist' },
        state.companyScope
      );
      renderClassification(cls);
      showStatusBanner('Classification recommendation accepted.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('reject-classification-btn')?.addEventListener('click', async () => {
    if (!state.currentClassification) return;
    try {
      const cls = await CopilotApi.decideClassification(
        state.ticketReference,
        state.currentClassification.classificationId,
        { decision: 'REJECTED', notes: 'Current classification retained' },
        state.companyScope
      );
      renderClassification(cls);
      showStatusBanner('Classification recommendation rejected.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('copilot-feedback-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const payload = {
        targetType: document.getElementById('fb-target-type')?.value || 'SUMMARY',
        targetId: document.getElementById('fb-target-id')?.value || 'COP-SUM-1001',
        usefulness: document.getElementById('fb-usefulness')?.value || 'USEFUL',
        relevance: 'RELEVANT',
        supportQuality: document.getElementById('fb-support-quality')?.value || 'SUPPORTED',
        correctness: 'CORRECT',
        decision: 'ACCEPTED',
        editedBeforeUse: false,
        rejectionReason: document.getElementById('fb-rejection-reason')?.value || ''
      };
      await CopilotApi.submitFeedback(state.ticketReference, payload, state.companyScope);
      showStatusBanner('Agent quality feedback recorded.');
    } catch (err) {
      showStatusBanner(err.message, true);
    }
  });

  document.getElementById('refresh-usage-btn')?.addEventListener('click', loadUsageTelemetry);
}

if (typeof document !== 'undefined') {
  document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    bindEvents();
    loadWorkspace();
  });
}

