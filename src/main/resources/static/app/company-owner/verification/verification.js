import { verificationApi } from './verification.api.js';

const state = {
    memberships: [],
    companyId: null,
    policy: null,
    workflow: null,
    overview: null,
    evidence: [],
    busy: false,
    profileDirty: false,
    stageDirty: false,
    selectedStageKey: null,
    pendingDrafts: new Map(),
    autosaveTimer: null,
    commOverview: null,
    conversations: [],
    selectedThreadId: null,
    selectedThread: null,
    commMessages: [],
    commSearch: '',
    commStatusFilter: '',
    commStageFilter: '',
    commPollingTimer: null,
    permissions: null
};
const $ = (id) => document.getElementById(id);

document.addEventListener('DOMContentLoaded', init);

async function init() {
    bindEvents();
    clearCompanyView();
    setMessage('Loading your authorized company workspace…', 'loading');
    try {
        const response = await verificationApi.getMemberships();
        state.memberships = unwrap(response) || [];
        if (!Array.isArray(state.memberships)) state.memberships = [];
        state.memberships = state.memberships.filter(item => item?.status === 'ACTIVE' && item?.companyId != null);
        renderCompanyPicker();
        if (!state.memberships.length) {
            setMessage('No active company membership is available for this account. Contact your company administrator or support.', 'error');
            return;
        }
        const savedId = safeStorageGet('current_company_id');
        const authorizedSaved = state.memberships.find(item => String(item.companyId) === String(savedId));
        if (authorizedSaved) {
            await selectCompany(authorizedSaved.companyId);
        } else if (state.memberships.length === 1) {
            await selectCompany(state.memberships[0].companyId);
        } else {
            setMessage('Choose one of your active companies to view its verification workspace.', 'info');
            $('vp-company-select').focus();
        }
    } catch (error) {
        handleLoadError(error);
    }
}

function bindEvents() {
    $('vp-company-select').addEventListener('change', event => {
        const selected = state.memberships.find(item => String(item.companyId) === event.target.value);
        if (selected) selectCompany(selected.companyId);
    });
    $('vp-refresh').addEventListener('click', () => {
        if (!state.companyId) return;
        if (state.profileDirty && !window.confirm('Discard unsaved company profile changes and refresh?')) return;
        state.profileDirty = false;
        loadWorkspace(state.companyId);
    });
    $('vp-company-form').addEventListener('submit', saveCompanyInformation);
    $('vp-company-form').addEventListener('input', markCompanyProfileDirty);
    $('vp-stage-list').addEventListener('click', event => {
        const button = event.target.closest('[data-stage-key]');
        if (!button || state.busy) return;
        selectStage(button.dataset.stageKey);
    });
    $('vp-stage-form').addEventListener('input', markStageDraftChanged);
    $('vp-stage-form').addEventListener('submit', submitSelectedStage);
    $('vp-start-stage').addEventListener('click', startSelectedStage);
    $('vp-save-stage').addEventListener('click', saveSelectedStageDraft);
    $('vp-stage-evidence-form').addEventListener('submit', uploadStageEvidence);

    // Module 25: Verification Status Synchronization event binding
    $('vp-sync-refresh-btn')?.addEventListener('click', async () => {
        if (!state.companyId || state.busy) return;
        const btn = $('vp-sync-refresh-btn');
        btn.disabled = true;
        btn.textContent = '↻ Syncing…';
        try {
            await verificationApi.reconcileStatus(state.companyId);
            await loadWorkspace(state.companyId);
        } catch (err) {
            console.error('Reconciliation error:', err);
        } finally {
            btn.disabled = false;
            btn.textContent = '↻ Sync';
        }
    });

    // Module 19: Communication Center event bindings
    $('vp-new-thread-btn')?.addEventListener('click', openNewThreadModal);
    $('vp-new-thread-close')?.addEventListener('click', closeNewThreadModal);
    $('vp-new-thread-cancel')?.addEventListener('click', closeNewThreadModal);
    $('vp-new-thread-form')?.addEventListener('submit', handleCreateThreadSubmit);
    $('vp-comm-composer')?.addEventListener('submit', handleSendMessageSubmit);
    $('vp-comm-msg-text')?.addEventListener('input', updateComposerCharCounter);
    $('vp-comm-mark-read-btn')?.addEventListener('click', markActiveThreadRead);
    $('vp-comm-search-input')?.addEventListener('input', handleCommSearchInput);
    $('vp-comm-status-filter')?.addEventListener('change', handleCommFilterChange);
    $('vp-comm-stage-filter')?.addEventListener('change', handleCommFilterChange);

    window.addEventListener('beforeunload', event => {
        if (state.commPollingTimer) clearInterval(state.commPollingTimer);
        if (!state.profileDirty) return;
        event.preventDefault();
        event.returnValue = '';
    });
    window.addEventListener('storage', event => {
        if (event.key === 'current_company_id' && event.newValue !== String(state.companyId)) {
            const membership = state.memberships.find(item => String(item.companyId) === String(event.newValue));
            if (membership) selectCompany(membership.companyId);
            else {
                state.companyId = null;
                state.selectedStageKey = null;
                state.pendingDrafts.clear();
                clearCompanyView();
                setMessage('Your selected company is no longer an active membership. Choose an authorized company.', 'error');
            }
        }
    });
}

function renderCompanyPicker() {
    const select = $('vp-company-select');
    select.replaceChildren();
    if (state.memberships.length > 1) {
        const prompt = document.createElement('option');
        prompt.value = '';
        prompt.textContent = 'Select a company';
        select.append(prompt);
        select.value = '';
    }
    state.memberships.forEach(membership => {
        const option = document.createElement('option');
        option.value = String(membership.companyId);
        option.textContent = membership.companyName || `Company ${membership.companyId}`;
        select.append(option);
    });
    select.disabled = state.memberships.length < 2;
}

async function selectCompany(companyId) {
    const membership = state.memberships.find(item => String(item.companyId) === String(companyId));
    if (!membership) {
        state.companyId = null;
        state.selectedStageKey = null;
        state.pendingDrafts.clear();
        clearCompanyView();
        setMessage('The selected company is not an active membership for this account.', 'error');
        return;
    }
    if (String(companyId) !== String(state.companyId) && state.busy) {
        $('vp-company-select').value = String(state.companyId || '');
        return;
    }
    if (String(companyId) !== String(state.companyId) && state.profileDirty
            && !window.confirm('Discard unsaved company profile changes and switch companies?')) {
        $('vp-company-select').value = String(state.companyId || '');
        return;
    }
    state.companyId = membership.companyId;
    state.selectedStageKey = null;
    state.declarationToken = null;
    state.pendingDrafts.clear();
    $('vp-company-select').value = String(companyId);
    safeStorageSet('current_company_id', String(companyId));
    clearCompanyView();
    setMessage('Loading verification status…', 'loading');
    await loadWorkspace(companyId);
}

async function loadWorkspace(companyId) {
    if (String(companyId) !== String(state.companyId)) return;
    clearCompanyView();
    $('vp-refresh').disabled = true;
    setMessage('Refreshing verification information…', 'loading');
    try {
        const [policyResponse, workflowResponse, overviewResponse, infoResponse, correctionsResponse, evidenceResponse, historyResponse, permissionsResponse] = await Promise.all([
            verificationApi.getAccessPolicy(companyId),
            verificationApi.getWorkflow(companyId),
            verificationApi.getOverview(companyId),
            verificationApi.getCompanyInfo(companyId),
            verificationApi.getCorrections(companyId),
            verificationApi.getEvidence(companyId),
            verificationApi.getAuditTimeline(companyId).catch(() => verificationApi.getHistory(companyId)),
            verificationApi.getEffectivePermissions(companyId).catch(() => null)
        ]);
        if (String(companyId) !== String(state.companyId)) return;
        state.policy = unwrap(policyResponse);
        state.workflow = unwrap(workflowResponse);
        state.overview = unwrap(overviewResponse);
        state.evidence = unwrap(evidenceResponse) || [];
        state.corrections = unwrap(correctionsResponse) || [];
        state.permissions = unwrap(permissionsResponse) || null;
        if (!state.policy || !state.workflow || !state.overview) throw new Error('Verification information is incomplete. Refresh and try again.');
        if (state.policy.portalAccessGranted !== true) {
            state.policy = null;
            state.workflow = null;
            state.overview = null;
            state.evidence = [];
            clearCompanyView();
            setMessage('Verification access is not available for this membership. Company owners and admins can manage verification.', 'error');
            return;
        }
        const authorizedStages = Array.isArray(state.workflow.stages) ? state.workflow.stages : [];
        if (!authorizedStages.some(stage => stage.stageKey === state.selectedStageKey)) {
            state.selectedStageKey = state.workflow.nextActionableStageKey
                || authorizedStages.find(stage => stage.stageKey === state.workflow.currentStageKey)?.stageKey
                || authorizedStages.find(stage => stage.isApplicable)?.stageKey || null;
        }
        const infoData = unwrap(infoResponse);
        let syncData = null;
        if (state.workflow?.caseId) {
            try {
                const syncResp = await verificationApi.getSyncStatus(state.workflow.caseId);
                syncData = unwrap(syncResp);
            } catch (e) {
                // Ignore sync status fetch errors
            }
        }
        try {
            const jobResp = await verificationApi.getBackgroundJobs(companyId).catch(() => null);
            if (jobResp) {
                const jobPage = unwrap(jobResp);
                const jobs = Array.isArray(jobPage?.content) ? jobPage.content : (Array.isArray(jobPage) ? jobPage : []);
                const activeJob = jobs.find(j => j.status === 'QUEUED' || j.status === 'PROCESSING' || j.status === 'RETRY_WAIT');
                const badge = $('vp-job-badge');
                if (badge) {
                    if (activeJob) {
                        badge.hidden = false;
                        badge.textContent = `⚙ ${activeJob.jobType} (${activeJob.status})`;
                    } else {
                        badge.hidden = true;
                    }
                }
            }
        } catch {
            const badge = $('vp-job-badge');
            if (badge) badge.hidden = true;
        }
        renderWorkspace({ info: infoData, corrections: state.corrections, evidence: state.evidence, history: unwrap(historyResponse) || [], sync: syncData });
        checkDuplicateSignals(infoData);
        await loadCommunicationCenter(companyId);
        await loadAnalytics(companyId);
        $('vp-content').hidden = false;
        $('vp-state').hidden = true;
    } catch (error) {
        if (String(companyId) === String(state.companyId)) handleLoadError(error);
    } finally {
        $('vp-refresh').disabled = false;
    }
}

function renderWorkspace(data) {
    const policy = state.policy;
    const flow = state.workflow;
    const overview = state.overview;
    const status = String(flow.status || policy.verificationStatus || overview.status || 'PENDING').toUpperCase();
    const stages = Array.isArray(flow.stages) ? flow.stages : [];
    const pct = Number.isFinite(Number(flow.completionPercentage)) ? Math.max(0, Math.min(100, Number(flow.completionPercentage))) : 0;

    text('vp-company-name', policy.companyName || flow.companyName || 'Company verification');
    text('vp-case-number', flow.caseNumber || overview.caseNumber || '');
    text('vp-status', status.replaceAll('_', ' '));
    $('vp-status').className = `vp-status ${statusClass(status)}`;

    const syncBadge = $('vp-sync-badge');
    const syncData = data?.sync;
    if (syncBadge) {
        if (syncData) {
            if (syncData.inSync) {
                syncBadge.className = 'vp-sync-badge';
                syncBadge.textContent = `● Synced (v${syncData.aggregateVersion != null ? syncData.aggregateVersion : 0})`;
                syncBadge.title = syncData.syncMessage || 'In complete synchronization';
            } else {
                syncBadge.className = 'vp-sync-badge is-drift';
                syncBadge.textContent = '⚠️ Drift detected';
                syncBadge.title = syncData.syncMessage || 'Status drift detected. Click Sync to reconcile.';
            }
        } else {
            syncBadge.className = 'vp-sync-badge';
            syncBadge.textContent = '● Synced';
        }
    }
    text('vp-status-copy', statusCopy(status, policy.summaryMessage));
    text('vp-progress-text', `${pct}%`);
    $('vp-progressbar').setAttribute('aria-valuenow', String(pct));
    $('vp-progressbar').setAttribute('aria-valuetext', `${pct}% verification progress`);
    $('vp-progress-fill').style.width = `${pct}%`;
    const currentStage = stages.find(stage => stage.stageKey === flow.currentStageKey);
    const nextStage = stages.find(stage => stage.isApplicable && (stage.canStart || stage.canSubmit));
    const waitingStage = stages.find(stage => stage.isApplicable && ['SUBMITTED', 'UNDER_REVIEW', 'RESUBMITTED'].includes(String(stage.status).toUpperCase()));
    const nextAction = status === 'APPROVED' ? 'Verification is approved.'
        : nextStage ? `Next action: ${nextStage.canSubmit ? 'continue' : 'start'} ${nextStage.stageName || nextStage.stageKey}`
            : waitingStage ? `${waitingStage.stageName || waitingStage.stageKey} is awaiting review.`
                : stages.length ? 'Review the stage statuses and requirements below.' : 'No verification stages are currently available.';
    text('vp-next-action', nextAction);
    text('vp-next-summary', status === 'APPROVED'
        ? 'Your company verification is approved. Company capabilities continue to follow the active access policy.'
        : status === 'REJECTED'
            ? 'The case is marked rejected. Contact support if you need help understanding the available next steps.'
            : nextAction);
    const canRecruit = policy.recruitmentAccessGranted === true;
    $('vp-gate').className = `vp-gate ${canRecruit ? 'is-open' : 'is-locked'}`;
    text('vp-gate-title', canRecruit ? 'Recruitment access is available' : 'Recruitment access is locked');
    text('vp-gate-copy', canRecruit ? 'Your current company policy permits recruitment features.' : policy.summaryMessage || 'Recruitment features become available only when company policy grants access.');
    text('vp-case-detail', flow.caseNumber || overview.caseNumber || 'Not assigned');
    text('vp-current-stage', currentStage?.stageName || flow.currentStageName || 'Not assigned');
    const lastSavedText = flow.lastSavedAt
        ? `${flow.lastSavedStageName || flow.lastSavedStageKey || 'Draft'} (${formatDate(flow.lastSavedAt)})`
        : 'No drafts saved';
    text('vp-last-saved-detail', lastSavedText);
    text('vp-workflow-name', overview.workflowName || flow.workflowName || '');
    text('vp-submitted-at', formatDate(overview.submittedAt || flow.submittedAt));

    renderStages(stages, String(flow.currentStageKey || ''));
    renderCorrectionBanner(data.corrections, stages);
    renderSelectedStage(data.corrections);
    renderCompanyForm(data.info, policy);
    renderEvidence(data.evidence);
    renderCorrections(data.corrections);
    renderHistory(data.history);
    $('vp-upload-note').textContent = policy.features?.UPLOAD_DOCUMENTS === true
        ? 'Choose an applicable workflow stage above to see its configured evidence categories. Uploading a file does not submit or approve a stage.'
        : 'Document uploads are unavailable for this company or membership. Contact support if you believe this is incorrect.';
}

function renderCorrectionBanner(corrections, stages) {
    const banner = $('vp-correction-banner');
    if (!banner) return;

    const actionStages = stages.filter(s => s.isApplicable && ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(String(s.status).toUpperCase()));
    const openReqs = (Array.isArray(corrections) ? corrections : []).filter(c => ['OPEN', 'ACTION_REQUIRED'].includes(String(c.status || '').toUpperCase()));

    if (!actionStages.length && !openReqs.length) {
        banner.hidden = true;
        return;
    }

    banner.hidden = false;
    const stageCount = actionStages.length || 1;
    const countText = `${stageCount} stage${stageCount > 1 ? 's' : ''}`;
    text('vp-correction-banner-title', `Corrections Required on ${countText}`);
    text('vp-correction-banner-text', 'The compliance verification team requested changes or additional evidence before review can proceed. Review the items below and resubmit the affected stage.');

    const actionsContainer = $('vp-correction-banner-actions');
    actionsContainer.replaceChildren();
    actionStages.forEach(s => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'vp-correction-action-btn';
        btn.textContent = `Fix ${s.stageName || s.stageKey} →`;
        btn.addEventListener('click', () => {
            selectStage(s.stageKey);
            $('vp-stage-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        });
        actionsContainer.append(btn);
    });

    const viewAllBtn = document.createElement('button');
    viewAllBtn.type = 'button';
    viewAllBtn.className = 'vp-button vp-button-quiet';
    viewAllBtn.style.padding = '6px 12px';
    viewAllBtn.style.fontSize = '0.8125rem';
    viewAllBtn.textContent = 'View all correction requests ↓';
    viewAllBtn.addEventListener('click', () => {
        $('corrections')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
    actionsContainer.append(viewAllBtn);
}

function renderStages(stages, currentKey) {
    const list = $('vp-stage-list');
    list.replaceChildren();
    if (!stages.length) {
        const emptyItem = document.createElement('li');
        emptyItem.append(empty('No verification stages are currently available for this case.'));
        list.append(emptyItem);
        return;
    }
    stages.forEach((stage, index) => {
        const item = document.createElement('li');
        const status = visualStageStatus(stage);
        const button = document.createElement('button');
        button.type = 'button';
        button.className = `vp-stage ${stage.stageKey === state.selectedStageKey ? 'is-selected' : ''} ${stage.stageKey === currentKey ? 'is-current' : ''}`;
        button.dataset.stageKey = stage.stageKey;
        button.setAttribute('aria-current', stage.stageKey === state.selectedStageKey ? 'step' : 'false');
        button.disabled = state.busy;
        const marker = document.createElement('span');
        marker.className = `vp-stage-marker ${statusClass(status)}`;
        marker.setAttribute('aria-hidden', 'true');
        marker.textContent = ['COMPLETED', 'APPROVED'].includes(status) ? '✓' : status === 'LOCKED' ? '–' : String(stage.sequenceOrder || index + 1);
        const body = document.createElement('div');
        body.className = 'vp-stage-body';
        const title = document.createElement('h3');
        title.textContent = stage.stageName || stage.stageKey || 'Verification stage';
        const desc = document.createElement('p');
        desc.textContent = stage.description || stage.applicabilityReason || 'Status supplied by the verification workflow.';
        body.append(title, desc);
        if (stage.isDraftSaved) {
            const draftTag = document.createElement('span');
            draftTag.className = 'vp-stage-tag vp-tag-draft';
            draftTag.textContent = 'Draft saved';
            body.append(draftTag);
        }
        if (stage.isBlocked && stage.missingPrerequisiteKeys && stage.missingPrerequisiteKeys.length > 0) {
            const prereqTag = document.createElement('span');
            prereqTag.className = 'vp-stage-tag vp-tag-prereq';
            prereqTag.textContent = `Prerequisites: ${stage.missingPrerequisiteKeys.join(', ')}`;
            body.append(prereqTag);
        }
        const badge = document.createElement('span');
        badge.className = `vp-stage-status ${statusClass(status)}`;
        badge.textContent = stageStatusLabel(status);
        button.append(marker, body, badge);
        item.append(button);
        list.append(item);
    });
}

function visualStageStatus(stage) {
    const raw = String(stage?.status || 'UNKNOWN').toUpperCase();
    if (!stage?.isApplicable || ['NOT_APPLICABLE', 'NOT_REQUIRED'].includes(raw)) return 'NOT_APPLICABLE';
    if (raw === 'LOCKED' && stage?.canStart === true) return 'NOT_STARTED';
    if (['LOCKED', 'NOT_STARTED', 'AVAILABLE'].includes(raw) && !stage?.prerequisitesMet) return 'LOCKED';
    if (['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(raw)) return 'CORRECTIONS_REQUIRED';
    if (raw === 'APPROVED') return 'COMPLETED';
    return raw;
}

function stageStatusLabel(status) {
    const labels = {
        NOT_STARTED: 'Not started', LOCKED: 'Locked', IN_PROGRESS: 'In progress', READY_FOR_SUBMISSION: 'Ready to submit',
        SUBMITTED: 'Submitted', RESUBMITTED: 'Resubmitted', UNDER_REVIEW: 'Under review', COMPLETED: 'Completed',
        CORRECTIONS_REQUIRED: 'Corrections required', REJECTED: 'Rejected', NOT_APPLICABLE: 'Not applicable', CANCELLED: 'Cancelled'
    };
    return labels[status] || String(status).replaceAll('_', ' ');
}

function selectStage(stageKey) {
    if (!state.workflow || !(state.workflow.stages || []).some(stage => stage.stageKey === stageKey)) return;
    state.selectedStageKey = stageKey;
    $('vp-stage-form').elements.declarationAccepted.checked = false;
    $('vp-stage-evidence-form').reset();
    renderStages(state.workflow.stages, state.workflow.currentStageKey || '');
    renderSelectedStage(state.corrections || []);
}

function renderSelectedStage(corrections = []) {
    const panel = $('vp-stage-panel');
    const stages = Array.isArray(state.workflow?.stages) ? state.workflow.stages : [];
    const stage = stages.find(item => item.stageKey === state.selectedStageKey);
    panel.hidden = !stage;
    if (!stage) return;

    const rawStatus = String(stage.status || 'UNKNOWN').toUpperCase();
    const status = visualStageStatus(stage);
    const editableStatus = ['IN_PROGRESS', 'READY_FOR_SUBMISSION', 'ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(rawStatus);
    const editable = stage.isApplicable && stage.prerequisitesMet && (editableStatus || stage.canSubmit) && state.policy?.permittedActions?.includes('SAVE_STAGE_DRAFT');
    const startable = stage.isApplicable && stage.canStart === true && state.policy?.permittedActions?.includes('RESUME_STAGE');
    const submitable = editable && stage.canSubmit === true && ['IN_PROGRESS', 'READY_FOR_SUBMISSION', 'ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(rawStatus);
    const fields = Array.isArray(stage.requiredFields) ? stage.requiredFields : [];
    const declarationToken = `${stage.stageKey}:${rawStatus}`;
    if (state.declarationToken !== declarationToken) {
        $('vp-stage-form').elements.declarationAccepted.checked = false;
        state.declarationToken = declarationToken;
    }

    text('vp-selected-stage-position', `Stage ${stage.sequenceOrder || stages.indexOf(stage) + 1} of ${stages.length}${stage.isMandatory ? ' · Required' : ' · Optional'}`);
    text('vp-selected-stage-name', stage.stageName || stage.stageKey);
    text('vp-selected-stage-description', stage.description || stage.applicabilityReason || 'Follow the requirements supplied by the active workflow.');
    text('vp-selected-stage-status', stageStatusLabel(status));
    $('vp-selected-stage-status').className = `vp-stage-status ${statusClass(status)}`;

    const draftIndicator = $('vp-draft-indicator');
    if (draftIndicator) {
        if (state.stageDirty) {
            draftIndicator.hidden = false;
            draftIndicator.className = 'vp-draft-indicator is-dirty';
            draftIndicator.textContent = 'Unsaved changes';
        } else if (stage.isDraftSaved) {
            draftIndicator.hidden = false;
            draftIndicator.className = 'vp-draft-indicator is-saved';
            draftIndicator.textContent = stage.lastSavedAt
                ? `Draft saved (${formatTime(stage.lastSavedAt)})`
                : 'Draft saved';
        } else {
            draftIndicator.hidden = true;
            draftIndicator.textContent = '';
        }
    }

    const guidance = stageGuidance(stage, status);
    text('vp-stage-guidance', guidance);
    renderStageCorrections(corrections, stage);
    renderStageRequirements(stage, fields);
    renderStageFields(stage, fields, editable);
    const supportedEvidenceTypes = renderStageEvidenceOptions(stage);

    $('vp-start-stage').hidden = !startable;
    $('vp-save-stage').hidden = !editable;
    $('vp-submit-stage').hidden = !submitable;
    $('vp-submit-stage').textContent = ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(rawStatus)
        ? 'Resubmit for review'
        : 'Submit for review';
    $('vp-declaration-label').hidden = !submitable;
    const evidenceForm = $('vp-stage-evidence-form');
    const canUpload = (state.permissions?.canUploadDocuments ?? true) && state.policy?.features?.UPLOAD_DOCUMENTS === true;
    evidenceForm.hidden = !editable || !canUpload || supportedEvidenceTypes.length === 0;
    $('vp-stage-upload').disabled = state.busy || !canUpload;
    $('vp-start-stage').disabled = state.busy;
    $('vp-save-stage').disabled = state.busy;
    $('vp-submit-stage').disabled = state.busy || (state.permissions?.canSubmit === false);
    setStageSaveState(stage);
}

function renderStageEvidenceOptions(stage) {
    const select = $('vp-stage-evidence-form').elements.documentType;
    const labels = {
        CERTIFICATE_OF_INCORPORATION: 'Certificate of incorporation or registration',
        BUSINESS_LICENSE: 'Business or trade registration certificate',
        TAX_REGISTRATION: 'Tax registration document / certificate',
        GST_DOCUMENT: 'GST registration certificate (REG-06)',
        PAN_CARD: 'Corporate PAN Card / Document',
        EIN_DOCUMENT: 'Federal Employer Identification Document (EIN)',
        AUTHORIZATION_LETTER: 'Letter of Authorization (official company letterhead)',
        BOARD_RESOLUTION: 'Board Resolution appointing authorized signatory',
        POWER_OF_ATTORNEY: 'Power of Attorney / Legal representation deed',
        PROOF_OF_BUSINESS_ADDRESS: 'Proof of registered business address',
        UTILITY_BILL: 'Utility bill (electricity, water, telephone, gas)',
        COMMERCIAL_LEASE_AGREEMENT: 'Commercial lease agreement / tenancy deed',
        PROPERTY_TAX_RECEIPT: 'Property tax receipt / municipal assessment',
        REGISTERED_OFFICE_CERTIFICATE: 'Registered office certificate / title deed',
        PARTNERSHIP_DEED: 'Partnership or organization registration evidence',
        OTHER: 'Other configured legal evidence'
    };
    let configured = Array.isArray(stage.requiredEvidenceTypes) ? [...stage.requiredEvidenceTypes] : [];
    if (stage.stageKey === 'TAX_IDENTIFICATION' || stage.stageType === 'TAX_IDENTIFICATION') {
        if (!configured.includes('TAX_REGISTRATION')) configured.push('TAX_REGISTRATION');
        if (!configured.includes('GST_DOCUMENT')) configured.push('GST_DOCUMENT');
        if (!configured.includes('PAN_CARD')) configured.push('PAN_CARD');
    }
    if (stage.stageKey === 'AUTHORIZED_REPRESENTATIVE' || stage.stageType === 'AUTHORIZED_REPRESENTATIVE') {
        if (!configured.includes('AUTHORIZATION_LETTER')) configured.push('AUTHORIZATION_LETTER');
        if (!configured.includes('BOARD_RESOLUTION')) configured.push('BOARD_RESOLUTION');
        if (!configured.includes('POWER_OF_ATTORNEY')) configured.push('POWER_OF_ATTORNEY');
    }
    if (stage.stageKey === 'BUSINESS_ADDRESS' || stage.stageType === 'BUSINESS_ADDRESS') {
        if (!configured.includes('PROOF_OF_BUSINESS_ADDRESS')) configured.push('PROOF_OF_BUSINESS_ADDRESS');
        if (!configured.includes('UTILITY_BILL')) configured.push('UTILITY_BILL');
        if (!configured.includes('COMMERCIAL_LEASE_AGREEMENT')) configured.push('COMMERCIAL_LEASE_AGREEMENT');
        if (!configured.includes('PROPERTY_TAX_RECEIPT')) configured.push('PROPERTY_TAX_RECEIPT');
        if (!configured.includes('REGISTERED_OFFICE_CERTIFICATE')) configured.push('REGISTERED_OFFICE_CERTIFICATE');
    }
    const supported = configured.filter(type => Object.hasOwn(labels, type));
    select.replaceChildren(new Option('Choose a configured category', '', true, true));
    supported.forEach(type => select.add(new Option(labels[type], type)));
    select.disabled = supported.length === 0 || state.busy;
    if (configured.length && supported.length < configured.length) {
        text('vp-stage-evidence-note', 'One or more configured evidence categories are not supported by this document workflow yet. Contact compliance support; do not substitute another category.');
    }
    return supported;
}

function renderStageRequirements(stage, requiredFields) {
    const list = $('vp-stage-requirements');
    list.replaceChildren();
    const missing = Array.isArray(stage.missingPrerequisiteKeys) ? stage.missingPrerequisiteKeys : [];
    if (missing.length) {
        const heading = document.createElement('h4');
        heading.textContent = 'Complete a prerequisite to unlock this stage';
        const prereqList = document.createElement('ul');
        missing.forEach(key => {
            const row = document.createElement('li');
            const prereq = (state.workflow.stages || []).find(item => item.stageKey === key || item.stageType === key);
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'vp-inline-link';
            button.textContent = prereq?.stageName || key;
            button.addEventListener('click', () => selectStage(prereq?.stageKey || key));
            row.append(button);
            prereqList.append(row);
        });
        list.append(heading, prereqList);
    }
    const evidence = Array.isArray(stage.requiredEvidenceTypes) ? stage.requiredEvidenceTypes : [];
    if (requiredFields.length || evidence.length) {
        const heading = document.createElement('h4');
        heading.textContent = 'This stage requires';
        const requirements = document.createElement('ul');
        const isTaxStage = stage.stageKey === 'TAX_IDENTIFICATION' || stage.stageType === 'TAX_IDENTIFICATION';
        const isRepStage = stage.stageKey === 'AUTHORIZED_REPRESENTATIVE' || stage.stageType === 'AUTHORIZED_REPRESENTATIVE';
        const isAddressStage = stage.stageKey === 'BUSINESS_ADDRESS' || stage.stageType === 'BUSINESS_ADDRESS';
        [...requiredFields.map(field => {
            if (isTaxStage && field === 'gstin') return 'Information: GSTIN (Conditional - if registered under GST)';
            if (isTaxStage && field === 'taxId') return 'Information: Corporate PAN / Tax Identifier (Required)';
            if (isRepStage && field === 'representativeName') return 'Information: Representative Full Legal Name (Required)';
            if (isRepStage && field === 'designation') return 'Information: Corporate Designation / Title (Required)';
            if (isRepStage && field === 'officialEmail') return 'Information: Official Business Email (Required)';
            if (isRepStage && field === 'authorizationType') return 'Information: Legal Capacity / Authorization Basis (Required)';
            if (isAddressStage && field === 'addressLine1') return 'Information: Registered / Operating Street Address (Required)';
            if (isAddressStage && field === 'city') return 'Information: City or Locality (Required)';
            if (isAddressStage && field === 'state') return 'Information: State, Province, or Region (Required)';
            if (isAddressStage && field === 'country') return 'Information: Country (Required)';
            if (isAddressStage && field === 'postalCode') return 'Information: Postal or ZIP Code (Required)';
            return `Information: ${formatFieldName(field)}`;
        }), ...evidence.map(type => `Evidence: ${String(type).replaceAll('_', ' ').toLowerCase()}`)].forEach(label => {
            const item = document.createElement('li');
            item.textContent = label;
            requirements.append(item);
        });
        list.append(heading, requirements);
    }
    const attached = Array.isArray(stage.evidenceMetadata) ? stage.evidenceMetadata : [];
    const evidenceHeading = document.createElement('h4');
    evidenceHeading.textContent = `Evidence attached to this stage (${attached.length})`;
    list.append(evidenceHeading);
    if (attached.length) {
        const documents = document.createElement('ul');
        attached.forEach(doc => {
            const item = document.createElement('li');
            item.textContent = `${doc.fileName || doc.originalFileName || 'Document'} · ${String(doc.validationStatus || doc.status || 'RECEIVED').replaceAll('_', ' ')}`;
            documents.append(item);
        });
        list.append(documents);
    } else {
        const none = document.createElement('p');
        none.className = 'vp-form-note';
        none.textContent = 'No evidence files are attached to this stage yet.';
        list.append(none);
    }
    if (!missing.length && !requiredFields.length && !evidence.length) {
        list.append(empty('The active workflow has no additional field or evidence requirements for this stage.'));
    }
}

function renderStageFields(stage, requiredFields, editable) {
    const container = $('vp-stage-fields');
    container.replaceChildren();
    const key = draftKey(stage.stageKey);
    const savedData = stage.stageDataMap && typeof stage.stageDataMap === 'object' ? stage.stageDataMap : {};
    const values = { ...savedData, ...(state.pendingDrafts.get(key) || {}) };

    const isTaxStage = stage.stageKey === 'TAX_IDENTIFICATION' || stage.stageType === 'TAX_IDENTIFICATION';
    const isRepStage = stage.stageKey === 'AUTHORIZED_REPRESENTATIVE' || stage.stageType === 'AUTHORIZED_REPRESENTATIVE';
    const isAddressStage = stage.stageKey === 'BUSINESS_ADDRESS' || stage.stageType === 'BUSINESS_ADDRESS';
    let fieldsToRender = [...requiredFields];
    if (isTaxStage) {
        if (!fieldsToRender.includes('taxId')) fieldsToRender.unshift('taxId');
        if (!fieldsToRender.includes('gstin')) fieldsToRender.push('gstin');
    }
    if (isRepStage) {
        if (!fieldsToRender.includes('representativeName')) fieldsToRender.push('representativeName');
        if (!fieldsToRender.includes('designation')) fieldsToRender.push('designation');
        if (!fieldsToRender.includes('officialEmail')) fieldsToRender.push('officialEmail');
        if (!fieldsToRender.includes('authorizationType')) fieldsToRender.push('authorizationType');
    }
    if (isAddressStage) {
        if (!fieldsToRender.includes('addressLine1')) fieldsToRender.push('addressLine1');
        if (!fieldsToRender.includes('addressLine2')) fieldsToRender.push('addressLine2');
        if (!fieldsToRender.includes('city')) fieldsToRender.push('city');
        if (!fieldsToRender.includes('state')) fieldsToRender.push('state');
        if (!fieldsToRender.includes('postalCode')) fieldsToRender.push('postalCode');
        if (!fieldsToRender.includes('country')) fieldsToRender.push('country');
        if (!fieldsToRender.includes('premisesType')) fieldsToRender.push('premisesType');
    }

    const stageKeyUpper = String(stage.stageKey || stage.stageType || '').toUpperCase();
    const stageCorrections = (Array.isArray(state.corrections) ? state.corrections : []).filter(c =>
        c.stageKey && String(c.stageKey).toUpperCase() === stageKeyUpper && ['OPEN', 'ACTION_REQUIRED'].includes(String(c.status || '').toUpperCase())
    );
    const affectedFields = new Set();
    stageCorrections.forEach(c => {
        if (Array.isArray(c.requestedFields)) {
            c.requestedFields.forEach(f => affectedFields.add(String(f).toLowerCase()));
        }
    });

    fieldsToRender.forEach(field => {
        const label = document.createElement('label');
        let isFieldMandatory = editable;
        if (isTaxStage && field === 'gstin') {
            isFieldMandatory = false; // GSTIN is conditional, NOT universally mandatory
        }
        if (isAddressStage && (field === 'addressLine2' || field === 'premisesType')) {
            isFieldMandatory = false; // Optional address details
        }

        let displayName = formatFieldName(field);
        if (isTaxStage) {
            if (field === 'taxId') displayName = 'Corporate PAN / Tax Identifier';
            if (field === 'gstin') displayName = 'GSTIN (if GST-registered)';
        } else if (isRepStage) {
            if (field === 'representativeName') displayName = 'Representative Full Legal Name';
            if (field === 'designation') displayName = 'Corporate Designation / Title';
            if (field === 'officialEmail') displayName = 'Official Business Email';
            if (field === 'authorizationType') displayName = 'Legal Capacity / Authorization Basis';
        } else if (isAddressStage) {
            if (field === 'addressLine1') displayName = 'Address Line 1 (Street / Building)';
            if (field === 'addressLine2') displayName = 'Address Line 2 (Suite, Floor, Unit)';
            if (field === 'city') displayName = 'City / Locality';
            if (field === 'state') displayName = 'State / Province / Region';
            if (field === 'postalCode') displayName = 'Postal / ZIP Code';
            if (field === 'country') displayName = 'Country';
            if (field === 'premisesType') displayName = 'Premises / Occupancy Type';
        }

        label.textContent = displayName + (isFieldMandatory ? ' *' : '');
        let input;
        if (isRepStage && field === 'authorizationType') {
            input = document.createElement('select');
            const authOptions = [
                { value: '', label: 'Select legal capacity / authority basis' },
                { value: 'DIRECTOR', label: 'Director (Board Appointed)' },
                { value: 'MANAGING_DIRECTOR', label: 'Managing Director / CEO' },
                { value: 'PARTNER', label: 'Partner' },
                { value: 'DESIGNATED_PARTNER', label: 'Designated Partner (LLP)' },
                { value: 'SOLE_PROPRIETOR', label: 'Sole Proprietor / Owner' },
                { value: 'AUTHORIZED_SIGNATORY', label: 'Authorized Signatory (Letter of Authority)' },
                { value: 'BOARD_RESOLUTION', label: 'Authorized via Board Resolution' },
                { value: 'POWER_OF_ATTORNEY', label: 'Power of Attorney / Legal Counsel' },
                { value: 'OTHER', label: 'Other Legally Authorized Capacity' }
            ];
            authOptions.forEach(opt => {
                const optEl = new Option(opt.label, opt.value);
                if (values[field] === opt.value) optEl.selected = true;
                input.add(optEl);
            });
        } else if (isAddressStage && field === 'premisesType') {
            input = document.createElement('select');
            const premisesOptions = [
                { value: '', label: 'Select occupancy / premises type (Optional)' },
                { value: 'OWNED', label: 'Company Owned Facility' },
                { value: 'LEASED', label: 'Commercial Lease / Tenancy' },
                { value: 'RENTED', label: 'Rented Office' },
                { value: 'SHARED_WORKSPACE', label: 'Shared / Co-working Space' },
                { value: 'REGISTERED_OFFICE', label: 'Registered Statutory Office' },
                { value: 'HEADQUARTERS', label: 'Corporate Headquarters' },
                { value: 'BRANCH_OFFICE', label: 'Operating Branch Office' },
                { value: 'COMMERCIAL_COMPLEX', label: 'Commercial Complex / Tech Park' },
                { value: 'OTHER', label: 'Other Operating Premises' }
            ];
            premisesOptions.forEach(opt => {
                const optEl = new Option(opt.label, opt.value);
                if (values[field] === opt.value) optEl.selected = true;
                input.add(optEl);
            });
        } else if (/description|address|notes|explanation|details/i.test(field)) {
            input = document.createElement('textarea');
            input.rows = 3;
        } else {
            input = document.createElement('input');
            input.type = /email/i.test(field) ? 'email' : /url|website/i.test(field) ? 'url' : 'text';
            input.autocomplete = 'off';
        }
        input.name = field;
        input.value = values[field] == null ? '' : typeof values[field] === 'string' ? values[field] : JSON.stringify(values[field]);
        input.required = isFieldMandatory;
        input.disabled = !editable || state.busy;
        input.setAttribute('aria-label', displayName);

        if (affectedFields.has(field.toLowerCase())) {
            input.classList.add('vp-field-highlight-error');
            const corrHint = document.createElement('span');
            corrHint.className = 'vp-field-correction-hint';
            corrHint.textContent = 'Correction requested by compliance reviewer';
            label.append(corrHint);
        }

        const hint = document.createElement('span');
        hint.className = 'vp-field-hint';
        if (isTaxStage) {
            if (field === 'taxId') {
                input.maxLength = 20;
                input.placeholder = 'e.g. AABCB1234C or 12-3456789';
                hint.textContent = '10-character corporate PAN for India or Federal Tax ID/EIN for US.';
            } else if (field === 'gstin') {
                input.maxLength = 15;
                input.placeholder = 'e.g. 27AABCB1234C1Z5';
                hint.textContent = 'Conditional: Required only if registered under Goods and Services Tax; optional if exempt.';
            }

            if (editable) {
                input.addEventListener('input', () => {
                    const val = input.value.trim().toUpperCase();
                    if (field === 'taxId') {
                        if (!val) {
                            hint.textContent = '10-character corporate PAN for India or Federal Tax ID/EIN for US.';
                            hint.className = 'vp-field-hint';
                        } else if (/^[A-Z]{5}[0-9]{4}[A-Z]$/.test(val)) {
                            hint.textContent = 'Valid PAN syntax (Note: format check does not prove active registration status).';
                            hint.className = 'vp-field-hint is-valid';
                        } else if (/^\d{2}-\d{7}$/.test(val)) {
                            hint.textContent = 'Valid US EIN syntax.';
                            hint.className = 'vp-field-hint is-valid';
                        } else if (val.length < 5) {
                            hint.textContent = 'Enter complete 10-character corporate PAN or Tax ID.';
                            hint.className = 'vp-field-hint is-info';
                        } else {
                            hint.textContent = 'Malformed identifier syntax.';
                            hint.className = 'vp-field-hint is-invalid';
                        }
                    } else if (field === 'gstin') {
                        if (!val) {
                            hint.textContent = 'Conditional: Required only if registered under Goods and Services Tax; optional if exempt.';
                            hint.className = 'vp-field-hint';
                        } else if (/^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/.test(val)) {
                            hint.textContent = 'Valid 15-character GSTIN structure (State code + embedded PAN + entity + checksum).';
                            hint.className = 'vp-field-hint is-valid';
                        } else {
                            hint.textContent = 'GSTIN must be 15 alphanumeric characters (e.g. 27AABCB1234C1Z5).';
                            hint.className = 'vp-field-hint is-invalid';
                        }
                    }
                });
            }
        } else if (isRepStage) {
            if (field === 'representativeName') {
                input.maxLength = 100;
                input.placeholder = 'e.g. Jane Doe';
                hint.textContent = 'Full legal name as registered on corporate records or statutory filings.';
                if (editable) {
                    input.addEventListener('input', () => {
                        const val = input.value.trim();
                        if (!val) {
                            hint.textContent = 'Full legal name as registered on corporate records or statutory filings.';
                            hint.className = 'vp-field-hint';
                        } else if (/^[a-zA-Z\s.'-]{2,100}$/.test(val)) {
                            hint.textContent = 'Valid representative name syntax.';
                            hint.className = 'vp-field-hint is-valid';
                        } else {
                            hint.textContent = 'Name must be 2-100 characters and contain only letters, spaces, hyphens, or apostrophes.';
                            hint.className = 'vp-field-hint is-invalid';
                        }
                    });
                }
            } else if (field === 'officialEmail') {
                input.placeholder = 'e.g. jane.doe@company.com';
                hint.textContent = 'Official business email associated with corporate authority.';
                if (editable) {
                    input.addEventListener('input', () => {
                        const val = input.value.trim();
                        if (!val) {
                            hint.textContent = 'Official business email associated with corporate authority.';
                            hint.className = 'vp-field-hint';
                        } else if (/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(val)) {
                            hint.textContent = 'Valid business email format.';
                            hint.className = 'vp-field-hint is-valid';
                        } else {
                            hint.textContent = 'Enter a valid corporate email address (e.g. name@company.com).';
                            hint.className = 'vp-field-hint is-invalid';
                        }
                    });
                }
            } else if (field === 'designation') {
                input.maxLength = 100;
                input.placeholder = 'e.g. Director, Chief Executive Officer, Managing Partner';
                hint.textContent = 'Executive or legal title authorizing the individual to act on behalf of the company.';
            } else if (field === 'authorizationType') {
                hint.textContent = 'Statutory or legal basis establishing representative authority.';
            }
        } else if (isAddressStage) {
            if (field === 'addressLine1') {
                input.maxLength = 200;
                input.placeholder = 'e.g. 100 Innovation Way, Suite 400';
                hint.textContent = 'Registered physical street address of corporate headquarters or operating office.';
            } else if (field === 'addressLine2') {
                input.maxLength = 200;
                input.placeholder = 'e.g. Floor 4, Tower B (Optional)';
                hint.textContent = 'Optional secondary address details (building, suite, floor, flat).';
            } else if (field === 'city') {
                input.maxLength = 100;
                input.placeholder = 'e.g. Bengaluru, San Francisco, London';
                hint.textContent = 'City or municipality where the office is physically situated.';
            } else if (field === 'state') {
                input.maxLength = 100;
                input.placeholder = 'e.g. Karnataka, CA, Greater London';
                hint.textContent = 'State, province, or administrative region.';
            } else if (field === 'postalCode') {
                input.maxLength = 16;
                input.placeholder = 'e.g. 560103, 94105, EC2A 4NE';
                hint.textContent = 'Official postal PIN or ZIP code corresponding to the street address.';
                if (editable) {
                    input.addEventListener('input', () => {
                        const val = input.value.trim().toUpperCase();
                        if (!val) {
                            hint.textContent = 'Official postal PIN or ZIP code corresponding to the street address.';
                            hint.className = 'vp-field-hint';
                        } else if (/^[1-9][0-9]{2}\s?[0-9]{3}$/.test(val) || /^\d{5}(-\d{4})?$/.test(val) || /^[A-Z]{1,2}[0-9][A-Z0-9]?\s?[0-9][A-Z]{2}$/i.test(val) || /^[A-Z]\d[A-Z]\s?\d[A-Z]\d$/i.test(val)) {
                            hint.textContent = 'Valid postal code syntax for common supported jurisdictions.';
                            hint.className = 'vp-field-hint is-valid';
                        } else if (val.length >= 2 && val.length <= 16) {
                            hint.textContent = 'Format recognized (postal codes are verified against evidence by reviewer).';
                            hint.className = 'vp-field-hint is-info';
                        } else {
                            hint.textContent = 'Postal code should be 2 to 16 alphanumeric characters.';
                            hint.className = 'vp-field-hint is-invalid';
                        }
                    });
                }
            } else if (field === 'country') {
                input.maxLength = 100;
                input.placeholder = 'e.g. India, United States, United Kingdom';
                hint.textContent = 'Country of registration or primary business presence.';
            } else if (field === 'premisesType') {
                hint.textContent = 'Legal basis of occupancy (owned, leased, commercial complex, etc.).';
            }
        }

        label.append(input);
        if (hint.textContent) label.append(hint);
        container.append(label);
    });
    if (!fieldsToRender.length) {
        const note = document.createElement('p');
        note.className = 'vp-form-note';
        note.textContent = editable ? 'No required text fields are configured. You can save or submit this stage after reviewing its evidence requirements.' : 'This stage does not require editable text fields.';
        container.append(note);
    }
}

function renderStageCorrections(corrections, stage) {
    const host = $('vp-stage-correction');
    host.replaceChildren();
    const stageKeyUpper = String(stage.stageKey || stage.stageType || '').toUpperCase();
    const relevant = (Array.isArray(corrections) ? corrections : []).filter(item =>
        item.stageKey && String(item.stageKey).toUpperCase() === stageKeyUpper
    );
    const active = relevant.find(c => ['OPEN', 'ACTION_REQUIRED', 'RESUBMITTED'].includes(String(c.status || '').toUpperCase())) || relevant[0];
    const needsCorrection = ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(String(stage.status).toUpperCase());
    host.hidden = !active && !needsCorrection;
    if (host.hidden) return;
    host.className = 'vp-stage-correction';

    const header = document.createElement('div');
    header.style.display = 'flex';
    header.style.justifyContent = 'space-between';
    header.style.alignItems = 'center';
    header.style.marginBottom = '6px';

    const heading = document.createElement('h4');
    heading.style.margin = '0';
    heading.textContent = active?.category ? `Correction Requested · ${formatFieldName(active.category)}` : 'Correction requested';
    header.append(heading);

    if (active?.status) {
        const badge = document.createElement('span');
        badge.className = `vp-badge-correction-${String(active.status).toLowerCase()}`;
        badge.textContent = String(active.status).replaceAll('_', ' ');
        header.append(badge);
    }
    host.append(header);

    const reason = document.createElement('p');
    reason.style.margin = '0 0 6px 0';
    reason.textContent = active?.reason || active?.directives || 'Review the requested fields and provide the corrected information or evidence below.';
    host.append(reason);

    if (active?.requiredAction || active?.directives) {
        const actionP = document.createElement('p');
        actionP.style.margin = '0 0 6px 0';
        actionP.style.fontSize = '0.8125rem';
        actionP.style.color = '#78350f';
        actionP.textContent = `Action required: ${active.requiredAction || active.directives}`;
        host.append(actionP);
    }

    if (Array.isArray(active?.requestedFields) && active.requestedFields.length) {
        const fields = document.createElement('p');
        fields.style.margin = '0 0 6px 0';
        fields.style.fontSize = '0.8125rem';
        fields.textContent = `Requested fields: ${active.requestedFields.map(formatFieldName).join(', ')}`;
        host.append(fields);
    }

    if (active?.documentName || active?.documentId) {
        const docP = document.createElement('p');
        docP.style.margin = '0 0 6px 0';
        docP.style.fontSize = '0.8125rem';
        docP.textContent = `Affected evidence: ${active.documentName || `Document #${active.documentId}`}`;
        host.append(docP);
    }

    if (active?.companyResponse) {
        const respBox = document.createElement('div');
        respBox.className = 'vp-correction-prev-response';
        const respTitle = document.createElement('strong');
        respTitle.textContent = `Company note (${formatDate(active.responseAt)}): `;
        const respText = document.createElement('span');
        respText.textContent = active.companyResponse;
        respBox.append(respTitle, respText);
        host.append(respBox);
    }

    const reviewerNote = document.createElement('p');
    reviewerNote.className = 'vp-subtle';
    reviewerNote.style.fontSize = '0.75rem';
    reviewerNote.style.marginTop = '6px';
    reviewerNote.textContent = `Reviewed by Hirr Compliance Team · ${formatDate(active?.requestedAt || stage.updatedAt)}`;
    host.append(reviewerNote);
}

function stageGuidance(stage, visualStatus) {
    const raw = String(stage.status || '').toUpperCase();
    if (visualStatus === 'LOCKED') return stage.missingPrerequisiteKeys?.length
        ? `This stage stays locked until its prerequisite stage${stage.missingPrerequisiteKeys.length > 1 ? 's are' : ' is'} complete. Select a prerequisite above to review it.`
        : 'This stage is not currently available. The workflow will update its availability when prerequisites are satisfied.';
    if (['SUBMITTED', 'RESUBMITTED', 'UNDER_REVIEW'].includes(raw)) return 'Your submission is with the review team. Duplicate submissions are disabled while review is pending.';
    if (raw === 'REJECTED') return 'This stage was rejected and is read-only. Contact support for next steps.';
    if (['COMPLETED', 'APPROVED'].includes(raw)) return 'This stage is complete and available for read-only review.';
    if (['NOT_APPLICABLE', 'NOT_REQUIRED', 'CANCELLED'].includes(raw) || !stage.isApplicable) return stage.applicabilityReason || 'This stage does not apply to your company.';
    if (['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(raw)) return 'Update the requested information or evidence, save your draft, then submit the correction for review.';
    if (stage.canStart) return 'Start this stage to begin a draft. Your progress is saved only after you choose Save draft.';
    return 'Continue your draft, save it to the server, and submit when the required information is complete.';
}

function formatFieldName(value) {
    return String(value || '').replace(/([a-z0-9])([A-Z])/g, '$1 $2').replace(/[._-]+/g, ' ').replace(/^./, c => c.toUpperCase());
}

function draftKey(stageKey, companyId = state.companyId) { return `${companyId}:${stageKey}`; }

function getStageDraft(stage) {
    const draft = {};
    $('vp-stage-fields').querySelectorAll('[name]').forEach(input => { draft[input.name] = input.value; });
    return draft;
}

function markStageDraftChanged() {
    const stage = (state.workflow?.stages || []).find(item => item.stageKey === state.selectedStageKey);
    if (!stage) return;
    state.stageDirty = true;
    state.pendingDrafts.set(draftKey(stage.stageKey), getStageDraft(stage));
    text('vp-stage-save-state', 'Unsaved changes · Save draft or wait for debounced autosave.');
    const indicator = $('vp-draft-indicator');
    if (indicator) {
        indicator.hidden = false;
        indicator.className = 'vp-draft-indicator is-dirty';
        indicator.textContent = 'Unsaved changes';
    }
    const saveIndicator = $('vp-save-indicator');
    if (saveIndicator) saveIndicator.textContent = 'Unsaved changes';

    // Debounced autosave (1500ms after user pauses typing)
    if (state.autosaveTimer) clearTimeout(state.autosaveTimer);
    if (canSaveStage(stage) && !state.busy) {
        state.autosaveTimer = setTimeout(() => {
            if (state.stageDirty && !state.busy && selectedStage()?.stageKey === stage.stageKey) {
                saveSelectedStageDraft({ isAutosave: true });
            }
        }, 1500);
    }
}

function setStageSaveState(stage) {
    const key = draftKey(stage.stageKey);
    const pending = state.pendingDrafts.has(key);
    text('vp-stage-save-state', pending ? 'Unsaved changes · Save draft to store them on the server.' : 'Draft status is based on the latest server response.');
}

function refreshStageDisplay() {
    renderStages(state.workflow?.stages || [], state.workflow?.currentStageKey || '');
    renderCorrectionBanner(state.corrections || [], state.workflow?.stages || []);
    renderSelectedStage(state.corrections || []);
}

async function startSelectedStage() {
    const stage = selectedStage();
    if (!stage?.canStart || state.busy || !state.policy?.permittedActions?.includes('RESUME_STAGE')) return;
    const companyId = state.companyId;
    const stageKey = stage.stageKey;
    state.busy = true;
    refreshStageDisplay();
    text('vp-stage-save-state', 'Starting this stage…');
    try {
        await verificationApi.startStage(companyId, stageKey);
        if (String(companyId) !== String(state.companyId)) return;
        await refreshWorkflow();
        text('vp-stage-save-state', 'Stage started. Drafts are stored only when you save them.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) await handleStageActionError(error, null, 'start', companyId);
    } finally {
        state.busy = false;
        refreshStageDisplay();
    }
}

async function saveSelectedStageDraft({ isAutosave = false } = {}) {
    if (state.autosaveTimer) {
        clearTimeout(state.autosaveTimer);
        state.autosaveTimer = null;
    }
    const stage = selectedStage();
    if (!stage || state.busy || !canSaveStage(stage)) return;
    const companyId = state.companyId;
    const stageKey = stage.stageKey;
    const draft = getStageDraft(stage);
    state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
    state.busy = true;
    refreshStageDisplay();
    const saveMsg = isAutosave ? 'Autosaving draft to HirrApp…' : 'Saving draft to HirrApp…';
    text('vp-stage-save-state', saveMsg);
    const indicator = $('vp-draft-indicator');
    if (indicator) {
        indicator.hidden = false;
        indicator.className = 'vp-draft-indicator is-saving';
        indicator.textContent = isAutosave ? 'Autosaving…' : 'Saving…';
    }
    const saveIndicator = $('vp-save-indicator');
    if (saveIndicator) saveIndicator.textContent = isAutosave ? 'Autosaving…' : 'Saving…';

    try {
        if (stage.canStart) {
            await verificationApi.startStage(companyId, stageKey);
            if (String(companyId) !== String(state.companyId)) return;
            await refreshWorkflow();
        }
        if (String(companyId) !== String(state.companyId)) return;
        const current = selectedStage();
        if (!current || !canEditCurrentStage(current)) throw { status: 409, message: 'The stage is no longer editable.' };

        await verificationApi.saveStage(companyId, current.stageKey, draft, current.version);
        if (String(companyId) !== String(state.companyId)) return;
        state.stageDirty = false;
        state.pendingDrafts.delete(draftKey(current.stageKey, companyId));
        await refreshWorkflow();

        const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
        const successMsg = (isAutosave ? 'Draft autosaved at ' : 'Draft saved at ') + timeStr;
        text('vp-stage-save-state', successMsg);
        if (indicator) {
            indicator.hidden = false;
            indicator.className = 'vp-draft-indicator is-saved';
            indicator.textContent = 'Draft saved';
        }
        if (saveIndicator) saveIndicator.textContent = `Saved ${timeStr}`;
        if (!isAutosave) showToast('Draft saved successfully.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) {
            state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
            if (error?.status === 409) {
                text('vp-stage-save-state', 'Draft conflict detected: This stage was updated elsewhere. Your local edits are retained. Please review before resaving.');
                if (indicator) {
                    indicator.hidden = false;
                    indicator.className = 'vp-draft-indicator is-dirty';
                    indicator.textContent = 'Revision conflict';
                }
                showToast('Draft conflict: Server contains newer changes. Your unsaved edits are preserved.');
            } else {
                await handleStageActionError(error, null, 'save', companyId);
            }
        }
    } finally {
        state.busy = false;
        refreshStageDisplay();
    }
}

async function submitSelectedStage(event) {
    event.preventDefault();
    const stage = selectedStage();
    if (!stage || state.busy || !canSubmitStage(stage)) return;
    const companyId = state.companyId;
    const stageKey = stage.stageKey;
    const form = $('vp-stage-form');
    if (!form.reportValidity()) return;
    const declarationAccepted = form.elements.declarationAccepted.checked;
    if (!declarationAccepted) {
        form.elements.declarationAccepted.focus();
        return;
    }
    const draft = getStageDraft(stage);
    const rawStatus = String(stage.status || '').toUpperCase();
    const isResubmission = ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(rawStatus);

    if (isResubmission) {
        openResubmitDialog(stage, draft, declarationAccepted);
        return;
    }
    await executeStageSubmission(companyId, stageKey, draft, declarationAccepted, null);
}

function openResubmitDialog(stage, draft, declarationAccepted) {
    const dialog = $('vp-resubmit-dialog');
    const summary = $('vp-resubmit-summary');
    const notesInput = $('vp-resubmit-notes');
    const confirmBtn = $('vp-resubmit-confirm');
    const cancelBtn = $('vp-resubmit-cancel');
    const closeBtn = $('vp-resubmit-close');
    const statusEl = $('vp-resubmit-status');

    if (!dialog || !summary) {
        executeStageSubmission(state.companyId, stage.stageKey, draft, declarationAccepted, null);
        return;
    }
    statusEl.textContent = '';
    notesInput.value = '';
    confirmBtn.disabled = false;
    cancelBtn.disabled = false;

    summary.replaceChildren();
    const heading = document.createElement('h4');
    heading.textContent = `Resubmitting: ${stage.stageName || stage.stageKey}`;
    summary.append(heading);

    const list = document.createElement('ul');
    const draftEntries = Object.entries(draft).filter(([k, v]) => v != null && v !== '');
    if (draftEntries.length) {
        const item = document.createElement('li');
        item.textContent = `${draftEntries.length} field(s) updated in this stage`;
        list.append(item);
    }
    const attached = Array.isArray(stage.evidenceMetadata) ? stage.evidenceMetadata : [];
    const evidenceItem = document.createElement('li');
    evidenceItem.textContent = `${attached.length} evidence document(s) attached`;
    list.append(evidenceItem);
    summary.append(list);

    const cleanup = () => {
        confirmBtn.onclick = null;
        cancelBtn.onclick = null;
        closeBtn.onclick = null;
    };

    cancelBtn.onclick = () => {
        cleanup();
        dialog.close();
    };
    closeBtn.onclick = () => {
        cleanup();
        dialog.close();
    };

    confirmBtn.onclick = async () => {
        confirmBtn.disabled = true;
        cancelBtn.disabled = true;
        statusEl.textContent = 'Resubmitting stage to compliance team…';
        const notes = notesInput.value.trim() || null;
        try {
            await executeStageSubmission(state.companyId, stage.stageKey, draft, declarationAccepted, notes);
            cleanup();
            dialog.close();
        } catch (error) {
            confirmBtn.disabled = false;
            cancelBtn.disabled = false;
            statusEl.textContent = safeError(error);
        }
    };

    dialog.showModal();
}

async function executeStageSubmission(companyId, stageKey, draft, declarationAccepted, notes) {
    state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
    state.busy = true;
    refreshStageDisplay();
    text('vp-stage-save-state', 'Submitting to the verification team…');
    try {
        await verificationApi.submitStage(companyId, stageKey, draft, declarationAccepted, notes);
        if (String(companyId) !== String(state.companyId)) return;
        state.pendingDrafts.delete(draftKey(stageKey, companyId));
        await refreshWorkflow();
        showToast('Stage resubmitted. Awaiting compliance review confirmation.');
        text('vp-stage-save-state', 'Resubmission received. Under review by compliance team.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) {
            state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
            await handleStageActionError(error, null, 'submit', companyId);
        }
        throw error;
    } finally {
        state.busy = false;
        refreshStageDisplay();
    }
}

async function uploadStageEvidence(event) {
    event.preventDefault();
    const stage = selectedStage();
    const form = event.currentTarget;
    const file = form.elements.file.files?.[0];
    if (!stage || !file || state.busy || !canEditCurrentStage(stage)
            || state.policy?.features?.UPLOAD_DOCUMENTS !== true) return;
    const companyId = state.companyId;
    const documentType = form.elements.documentType.value;
    const configuredTypes = Array.isArray(stage.requiredEvidenceTypes) ? stage.requiredEvidenceTypes : [];
    if (!documentType || !configuredTypes.includes(documentType)) {
        text('vp-stage-evidence-note', 'Choose an evidence category configured for this workflow stage.');
        return;
    }
    if (!['application/pdf', 'image/jpeg', 'image/png'].includes(file.type) || file.size <= 0 || file.size > 10 * 1024 * 1024) {
        text('vp-stage-evidence-note', 'Choose a non-empty PDF, JPG, or PNG file no larger than 10 MB.');
        return;
    }
    state.busy = true;
    refreshStageDisplay();
    text('vp-stage-evidence-note', 'Uploading evidence securely…');
    try {
        await verificationApi.uploadDocument(state.workflow.caseId, documentType, file, stage.stageKey);
        form.reset();
        if (String(companyId) !== String(state.companyId)) return;
        await refreshWorkflow();
        text('vp-stage-evidence-note', 'Evidence uploaded and linked to this stage. This did not submit or approve it.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) {
            await handleStageActionError(error, null, 'upload', companyId);
            text('vp-stage-evidence-note', stageActionMessage(error, 'upload'));
        }
    } finally {
        state.busy = false;
        refreshStageDisplay();
    }
}

function selectedStage() {
    return (state.workflow?.stages || []).find(stage => stage.stageKey === state.selectedStageKey) || null;
}

function canEditCurrentStage(stage) {
    return stage?.isApplicable === true && stage?.prerequisitesMet === true
        && ['IN_PROGRESS', 'READY_FOR_SUBMISSION', 'ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(String(stage.status).toUpperCase());
}

function canSaveStage(stage) {
    return state.policy?.permittedActions?.includes('SAVE_STAGE_DRAFT')
        && stage?.prerequisitesMet === true && stage?.isApplicable === true
        && (stage.canStart === true || canEditCurrentStage(stage));
}

function canSubmitStage(stage) {
    const status = String(stage?.status || '').toUpperCase();
    const isCorrection = ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(status);
    const requiredPermission = isCorrection ? 'RESUBMIT_STAGE' : 'SUBMIT_STAGE';
    return stage?.canSubmit === true && canEditCurrentStage(stage)
        && state.policy?.permittedActions?.includes('SAVE_STAGE_DRAFT')
        && state.policy?.permittedActions?.includes(requiredPermission);
}

async function refreshWorkflow() {
    const companyId = state.companyId;
    const [workflowResponse, correctionsResponse, evidenceResponse] = await Promise.all([
        verificationApi.getWorkflow(companyId),
        verificationApi.getCorrections(companyId),
        verificationApi.getEvidence(companyId)
    ]);
    if (String(companyId) !== String(state.companyId)) return;
    state.workflow = unwrap(workflowResponse);
    state.corrections = unwrap(correctionsResponse) || [];
    state.evidence = unwrap(evidenceResponse) || [];
    refreshStageDisplay();
    const percent = Number(state.workflow?.completionPercentage);
    if (Number.isFinite(percent)) {
        const safePercent = Math.max(0, Math.min(100, percent));
        text('vp-progress-text', `${safePercent}%`);
        $('vp-progressbar').setAttribute('aria-valuenow', String(safePercent));
        $('vp-progressbar').setAttribute('aria-valuetext', `${safePercent}% verification progress`);
        $('vp-progress-fill').style.width = `${safePercent}%`;
    }
    const caseStatus = String(state.workflow?.status || state.policy?.verificationStatus || 'PENDING').toUpperCase();
    text('vp-status', caseStatus.replaceAll('_', ' '));
    $('vp-status').className = `vp-status ${statusClass(caseStatus)}`;
    text('vp-status-copy', statusCopy(caseStatus, state.policy?.summaryMessage));
    const stage = (state.workflow?.stages || []).find(item => item.stageKey === state.workflow.currentStageKey);
    text('vp-current-stage', stage?.stageName || state.workflow?.currentStageName || 'Not assigned');
}

async function handleStageActionError(error, draft, action, companyId = state.companyId) {
    if (String(companyId) !== String(state.companyId)) return;
    if (draft && state.selectedStageKey) state.pendingDrafts.set(draftKey(state.selectedStageKey, companyId), draft);
    if (error?.status === 401) {
        handleLoadError(error);
        return;
    }
    if (error?.status === 409 || error?.status === 400) {
        try { await refreshWorkflow(); } catch { /* Keep the current draft visible if refresh is unavailable. */ }
    }
    text(action === 'upload' ? 'vp-stage-evidence-note' : 'vp-stage-save-state', stageActionMessage(error, action));
}

function stageActionMessage(error, action) {
    if (error?.status === 0) return 'Connection interrupted. Your unsaved text remains in this page; retry when the connection is available.';
    if (error?.status === 401) return 'Your session expired. Sign in again to continue.';
    if (error?.status === 403) return 'Access to this company or stage is no longer available. Refresh the company workspace.';
    if (error?.status === 404) return 'This verification stage is no longer available. Refresh the workflow.';
    if (error?.status === 409) return 'The workflow changed while you were working. The latest server state has been refreshed; review it before trying again.';
    if (error?.status === 400 && error?.message && !/exception|sql|hibernate|bytea|stack trace/i.test(error.message)) return error.message;
    return `Could not ${action} this stage. Your page draft is retained; refresh and try again.`;
}

function renderCompanyForm(info, policy) {
    const form = $('vp-company-form');
    const fields = ['legalName', 'displayName', 'businessRegistrationNumber', 'taxId', 'companyType', 'industry', 'companySize', 'foundedYear', 'websiteUrl', 'contactEmail', 'contactPhone', 'country', 'stateOrRegion', 'city', 'businessAddress', 'description'];
    fields.forEach(name => { form.elements[name].value = info?.[name] ?? ''; });
    state.profileDirty = false;
    form.classList.remove('is-dirty');
    const canUpdate = (state.permissions?.permissions ? state.permissions.permissions.includes('verification.application.update_own_company') : true);
    const editable = policy.profileEditGranted === true && canUpdate;
    Array.from(form.elements).forEach(control => { if (control.name) control.disabled = !editable; });
    $('vp-save-company').hidden = !editable;
    const missing = Array.isArray(info?.missingRequiredFields) ? info.missingRequiredFields : [];
    const missingLabels = missing.map(profileFieldLabel);
    const percent = Number.isFinite(Number(info?.profileCompletionPercentage)) ? Number(info.profileCompletionPercentage) : null;
    const completion = $('vp-profile-completion');
    completion.classList.toggle('is-complete', percent === 100);
    completion.textContent = percent == null ? '' : `Profile information ${percent}% complete${missingLabels.length ? ` · Still needed: ${missingLabels.join(', ')}` : ' · Required profile fields are present'}. This does not indicate verification approval.`;
    text('vp-form-note', editable ? `Last updated ${formatDate(info?.updatedAt)}. Server validation applies when you save.` : 'Company information is read-only for your current access.');
}

function profileFieldLabel(field) {
    const labels = { legalName: 'legal company name', businessRegistrationNumber: 'business registration number', companyType: 'company type', country: 'country', contactEmail: 'business contact email' };
    return labels[field] || String(field).replaceAll('_', ' ');
}

function markCompanyProfileDirty() {
    state.profileDirty = true;
    $('vp-company-form').classList.add('is-dirty');
    text('vp-form-note', 'Unsaved profile changes. Save before refreshing or switching companies.');
}

function renderEvidence(documents) {
    const list = $('vp-document-list');
    list.replaceChildren();
    const items = Array.isArray(documents) ? documents : [];
    if (!items.length) {
        list.append(empty('No documents have been returned for this company yet.'));
        return;
    }
    items.forEach(doc => {
        const card = document.createElement('article');
        card.className = 'vp-document';
        const detail = document.createElement('div');
        detail.className = 'vp-doc-detail';
        const name = document.createElement('h3');
        name.textContent = doc.originalFileName || 'Verification document';
        const meta = document.createElement('p');
        const allVersions = items.filter(item => item.documentType === doc.documentType);
        const latestVersion = Math.max(...allVersions.map(item => Number(item.versionNumber) || 1));
        const isSuperseded = Number(doc.versionNumber) > 0 && Number(doc.versionNumber) < latestVersion;
        const versionLabel = Number(doc.versionNumber) > 0 ? ` · v${doc.versionNumber}${isSuperseded ? ' (superseded)' : ' (current)'}` : '';
        const stageLabel = doc.stageKey ? ` · stage ${String(doc.stageKey).replaceAll('_', ' ').toLowerCase()}` : '';
        const categoryLabel = doc.evidenceCategory || String(doc.documentType || 'Document').replaceAll('_', ' ');
        meta.textContent = `${categoryLabel}${stageLabel} · ${formatBytes(doc.fileSize)} · uploaded ${formatDate(doc.uploadedAt)}${versionLabel}`;
        detail.append(name, meta);

        if (doc.checksum) {
            const hashSpan = document.createElement('span');
            hashSpan.className = 'vp-checksum-badge';
            hashSpan.title = `SHA-256 Checksum: ${doc.checksum}`;
            hashSpan.textContent = `SHA-256: ${doc.checksum.substring(0, 10)}…`;
            detail.append(hashSpan);
        }

        if (doc.reviewNotes) {
            const notesP = document.createElement('p');
            notesP.className = 'vp-doc-notes';
            notesP.textContent = `Review note: ${doc.reviewNotes}`;
            detail.append(notesP);
        }

        if (doc.validationStatus === 'SCAN_PENDING') {
            const scanSpan = document.createElement('span');
            scanSpan.className = 'vp-scan-badge vp-scan-pending';
            scanSpan.textContent = 'Malware scan pending…';
            detail.append(scanSpan);
        } else if (doc.validationStatus === 'CLEAN') {
            const scanSpan = document.createElement('span');
            scanSpan.className = 'vp-scan-badge vp-scan-clean';
            scanSpan.textContent = 'Malware scan: clean';
            detail.append(scanSpan);
        }

        const status = document.createElement('span');
        status.className = `vp-stage-status ${statusClass(doc.status || doc.validationStatus)}`;
        status.textContent = doc.archived ? 'Archived' : String(doc.status || doc.validationStatus || 'RECEIVED').replaceAll('_', ' ');

        const actions = document.createElement('div');
        actions.className = 'vp-doc-actions';

        const isPreviewable = doc.mimeType === 'application/pdf'
            || doc.mimeType?.startsWith('image/')
            || /\.(pdf|png|jpe?g)$/i.test(doc.originalFileName || '');

        if (isPreviewable && !doc.archived && doc.validationStatus !== 'SCAN_PENDING') {
            const previewBtn = document.createElement('button');
            previewBtn.type = 'button';
            previewBtn.className = 'vp-button vp-button-quiet';
            previewBtn.textContent = 'Preview';
            previewBtn.setAttribute('aria-label', `Preview ${doc.originalFileName || 'evidence'}`);
            previewBtn.addEventListener('click', async () => {
                previewBtn.disabled = true;
                try {
                    const preview = await verificationApi.previewDocument(doc.id);
                    openDocDialog(`Preview · ${doc.originalFileName}`, preview);
                } catch (error) {
                    showToast(safeError(error));
                } finally {
                    previewBtn.disabled = false;
                }
            });
            actions.append(previewBtn);
        }

        const versionsBtn = document.createElement('button');
        versionsBtn.type = 'button';
        versionsBtn.className = 'vp-button vp-button-quiet';
        versionsBtn.textContent = 'Versions';
        versionsBtn.setAttribute('aria-label', `View version history for ${doc.originalFileName || 'evidence'}`);
        versionsBtn.addEventListener('click', async () => {
            versionsBtn.disabled = true;
            try {
                const versions = await verificationApi.getDocumentVersions(doc.caseId, doc.documentType);
                openVersionsDialog(doc.originalFileName || 'Document', versions);
            } catch (error) {
                showToast(safeError(error));
            } finally {
                versionsBtn.disabled = false;
            }
        });
        actions.append(versionsBtn);

        if (doc.stageKey) {
            const relatedStage = (state.workflow?.stages || []).find(s => s.stageKey === doc.stageKey);
            if (relatedStage && canEditCurrentStage(relatedStage)) {
                const replaceBtn = document.createElement('button');
                replaceBtn.type = 'button';
                replaceBtn.className = 'vp-button vp-button-quiet';
                replaceBtn.textContent = 'Resubmit / Replace';
                replaceBtn.setAttribute('aria-label', `Replace ${doc.originalFileName || 'evidence'}`);
                replaceBtn.addEventListener('click', () => {
                    selectStage(doc.stageKey);
                    const form = $('vp-stage-evidence-form');
                    if (form && form.elements.documentType) {
                        form.elements.documentType.value = doc.documentType;
                        form.scrollIntoView({ behavior: 'smooth' });
                    }
                });
                actions.append(replaceBtn);
            }
        }

        if (!doc.archived) {
            const archiveBtn = document.createElement('button');
            archiveBtn.type = 'button';
            archiveBtn.className = 'vp-button vp-button-quiet';
            archiveBtn.textContent = 'Archive';
            archiveBtn.setAttribute('aria-label', `Archive ${doc.originalFileName || 'evidence'}`);
            archiveBtn.addEventListener('click', async () => {
                if (!window.confirm(`Archive "${doc.originalFileName || 'this document'}"? It will no longer serve as active verification evidence.`)) return;
                archiveBtn.disabled = true;
                try {
                    await verificationApi.archiveDocument(doc.id);
                    showToast('Document archived successfully.');
                    await refreshWorkflow();
                } catch (error) {
                    showToast(safeError(error));
                } finally {
                    archiveBtn.disabled = false;
                }
            });
            actions.append(archiveBtn);
        } else {
            const restoreBtn = document.createElement('button');
            restoreBtn.type = 'button';
            restoreBtn.className = 'vp-button vp-button-quiet';
            restoreBtn.textContent = 'Restore';
            restoreBtn.setAttribute('aria-label', `Restore ${doc.originalFileName || 'evidence'}`);
            restoreBtn.addEventListener('click', async () => {
                restoreBtn.disabled = true;
                try {
                    await verificationApi.restoreDocument(doc.id);
                    showToast('Document restored successfully.');
                    await refreshWorkflow();
                } catch (error) {
                    showToast(safeError(error));
                } finally {
                    restoreBtn.disabled = false;
                }
            });
            actions.append(restoreBtn);
        }

        const download = document.createElement('button');
        download.type = 'button';
        download.className = 'vp-button vp-button-quiet';
        download.textContent = 'Download';
        download.setAttribute('aria-label', `Download ${doc.originalFileName || 'verification document'}`);
        download.addEventListener('click', async () => {
            download.disabled = true;
            try { await verificationApi.downloadDocument(doc.id, doc.originalFileName); }
            catch (error) { showToast(safeError(error)); }
            finally { download.disabled = false; }
        });
        actions.append(download);

        card.append(detail, status, actions);
        list.append(card);
    });
}

function openDocDialog(title, preview) {
    const dialog = $('vp-doc-dialog');
    const titleEl = $('vp-dialog-title');
    const bodyEl = $('vp-dialog-body');
    if (!dialog || !titleEl || !bodyEl) return;
    titleEl.textContent = title;
    bodyEl.replaceChildren();

    if (preview.mimeType && preview.mimeType.includes('pdf')) {
        const iframe = document.createElement('iframe');
        iframe.className = 'vp-preview-frame';
        iframe.src = preview.url;
        iframe.title = title;
        bodyEl.append(iframe);
    } else {
        const img = document.createElement('img');
        img.className = 'vp-preview-img';
        img.src = preview.url;
        img.alt = title;
        bodyEl.append(img);
    }

    const closeBtn = $('vp-dialog-close');
    const closeHandler = () => {
        dialog.close();
        URL.revokeObjectURL(preview.url);
        closeBtn?.removeEventListener('click', closeHandler);
    };
    closeBtn?.addEventListener('click', closeHandler);
    dialog.showModal();
}

function openVersionsDialog(docName, versions) {
    const dialog = $('vp-doc-dialog');
    const titleEl = $('vp-dialog-title');
    const bodyEl = $('vp-dialog-body');
    if (!dialog || !titleEl || !bodyEl) return;
    titleEl.textContent = `Version History · ${docName}`;
    bodyEl.replaceChildren();

    const table = document.createElement('table');
    table.className = 'vp-versions-table';
    const thead = document.createElement('thead');
    const headerRow = document.createElement('tr');
    ['Version', 'File name', 'Size', 'Uploaded', 'Status', 'Action'].forEach(col => {
        const th = document.createElement('th');
        th.textContent = col;
        headerRow.append(th);
    });
    thead.append(headerRow);
    table.append(thead);

    const tbody = document.createElement('tbody');
    (versions || []).forEach(v => {
        const tr = document.createElement('tr');

        const tdVer = document.createElement('td');
        const strong = document.createElement('strong');
        strong.textContent = `v${v.versionNumber || 1}${v.archived ? ' (archived)' : ''}`;
        tdVer.append(strong);

        const tdName = document.createElement('td');
        tdName.textContent = v.originalFileName || '';

        const tdSize = document.createElement('td');
        tdSize.textContent = formatBytes(v.fileSize);

        const tdDate = document.createElement('td');
        tdDate.textContent = formatDate(v.uploadedAt);

        const tdStatus = document.createElement('td');
        const stSpan = document.createElement('span');
        stSpan.className = `vp-stage-status ${statusClass(v.status || v.validationStatus)}`;
        stSpan.textContent = v.archived ? 'Archived' : String(v.status || v.validationStatus || 'ACTIVE').replaceAll('_', ' ');
        tdStatus.append(stSpan);

        const tdAct = document.createElement('td');
        const dlBtn = document.createElement('button');
        dlBtn.type = 'button';
        dlBtn.className = 'vp-button vp-button-quiet';
        dlBtn.textContent = 'Download';
        dlBtn.addEventListener('click', async () => {
            try { await verificationApi.downloadDocument(v.id, v.originalFileName); }
            catch (e) { showToast(safeError(e)); }
        });
        tdAct.append(dlBtn);

        tr.append(tdVer, tdName, tdSize, tdDate, tdStatus, tdAct);
        tbody.append(tr);
    });
    table.append(tbody);
    bodyEl.append(table);

    const closeBtn = $('vp-dialog-close');
    const closeHandler = () => {
        dialog.close();
        closeBtn?.removeEventListener('click', closeHandler);
    };
    closeBtn?.addEventListener('click', closeHandler);
    dialog.showModal();
}

function renderCorrections(corrections) {
    const list = $('vp-correction-list');
    list.replaceChildren();
    if (!Array.isArray(corrections) || !corrections.length) {
        list.append(empty('There are no open correction requests for this case.'));
        return;
    }
    corrections.forEach(request => {
        const card = document.createElement('article');
        card.className = 'vp-correction-card';

        const header = document.createElement('div');
        header.className = 'vp-correction-card-header';

        const titleGroup = document.createElement('div');
        const title = document.createElement('h3');
        title.textContent = request.stageName || request.stageKey || 'Stage Verification';
        titleGroup.append(title);

        if (request.category) {
            const catBadge = document.createElement('span');
            catBadge.className = 'vp-badge-correction-category';
            catBadge.textContent = formatFieldName(request.category);
            titleGroup.append(catBadge);
        }
        header.append(titleGroup);

        const statusBadge = document.createElement('span');
        const st = String(request.status || 'OPEN').toUpperCase();
        statusBadge.className = `vp-badge-correction-${st.toLowerCase()}`;
        statusBadge.textContent = st.replaceAll('_', ' ');
        header.append(statusBadge);

        const body = document.createElement('div');
        body.className = 'vp-correction-card-body';

        const reasonP = document.createElement('p');
        reasonP.className = 'vp-correction-reason';
        reasonP.innerHTML = `<strong>Reviewer Feedback:</strong> ${escapeHtml(request.reason || request.directives || 'Action required by reviewer.')}`;
        body.append(reasonP);

        if (request.requiredAction || request.directives) {
            const actP = document.createElement('p');
            actP.className = 'vp-correction-directives';
            actP.innerHTML = `<strong>Required Action:</strong> ${escapeHtml(request.requiredAction || request.directives)}`;
            body.append(actP);
        }

        if (Array.isArray(request.requestedFields) && request.requestedFields.length) {
            const fldP = document.createElement('p');
            fldP.className = 'vp-subtle';
            fldP.textContent = `Requested fields: ${request.requestedFields.map(formatFieldName).join(', ')}`;
            body.append(fldP);
        }

        if (request.documentName || request.documentId) {
            const docP = document.createElement('p');
            docP.className = 'vp-subtle';
            docP.textContent = `Related evidence: ${request.documentName || `Document #${request.documentId}`}`;
            body.append(docP);
        }

        const dateP = document.createElement('p');
        dateP.className = 'vp-subtle';
        dateP.textContent = `Issued by Hirr Compliance Team on ${formatDate(request.requestedAt)}`;
        body.append(dateP);

        if (request.companyResponse) {
            const prevResp = document.createElement('div');
            prevResp.className = 'vp-correction-prev-response';
            const prevTitle = document.createElement('strong');
            prevTitle.textContent = `Company Response Note (${formatDate(request.responseAt)}): `;
            const prevText = document.createElement('span');
            prevText.textContent = request.companyResponse;
            prevResp.append(prevTitle, prevText);
            body.append(prevResp);
        }

        const isOpen = ['OPEN', 'ACTION_REQUIRED'].includes(st);
        if (isOpen && request.id) {
            const responseSection = document.createElement('div');
            responseSection.className = 'vp-correction-response-section';

            const respInput = document.createElement('textarea');
            respInput.rows = 2;
            respInput.className = 'vp-correction-textarea';
            respInput.placeholder = 'Provide clarification note to compliance reviewer regarding this correction...';
            respInput.setAttribute('aria-label', `Clarification note for ${request.stageName || request.stageKey}`);

            const respActions = document.createElement('div');
            respActions.style.display = 'flex';
            respActions.style.gap = '8px';
            respActions.style.marginTop = '8px';
            respActions.style.flexWrap = 'wrap';

            const sendBtn = document.createElement('button');
            sendBtn.type = 'button';
            sendBtn.className = 'vp-button vp-button-quiet';
            sendBtn.textContent = 'Save Clarification Note';
            sendBtn.addEventListener('click', async () => {
                const note = respInput.value.trim();
                if (!note) {
                    showToast('Please enter a clarification note before sending.');
                    respInput.focus();
                    return;
                }
                sendBtn.disabled = true;
                try {
                    await verificationApi.respondToCorrection(state.companyId, request.id, note);
                    showToast('Clarification note saved successfully.');
                    await refreshWorkflow();
                } catch (err) {
                    showToast(safeError(err));
                    sendBtn.disabled = false;
                }
            });

            const fixBtn = document.createElement('button');
            fixBtn.type = 'button';
            fixBtn.className = 'vp-button vp-button-primary';
            fixBtn.textContent = 'Open Stage & Correct Data →';
            fixBtn.addEventListener('click', () => {
                if (request.stageKey) {
                    selectStage(request.stageKey);
                    $('vp-stage-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
                }
            });

            respActions.append(fixBtn, sendBtn);
            responseSection.append(respInput, respActions);
            body.append(responseSection);
        }

        card.append(header, body);
        list.append(card);
    });
}

function escapeHtml(text) {
    if (!text) return '';
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

function renderHistory(events) {
    const list = $('vp-activity-list');
    if (!list) return;
    list.replaceChildren();
    const eventList = Array.isArray(events) ? events : (events?.content || []);
    if (!eventList.length) {
        list.append(empty('No verification activity recorded for this company yet.'));
        return;
    }
    eventList.forEach(event => {
        const card = document.createElement('article');
        card.className = 'vp-activity-card';

        const header = document.createElement('div');
        header.className = 'vp-activity-header';

        const titleGroup = document.createElement('div');
        titleGroup.className = 'vp-activity-title-group';

        const category = String(event.eventCategory || 'GENERAL').toLowerCase();
        const badge = document.createElement('span');
        badge.className = `vp-activity-badge vp-activity-badge-${category}`;
        badge.textContent = category.replaceAll('_', ' ');
        titleGroup.append(badge);

        const title = document.createElement('h4');
        title.className = 'vp-activity-title';
        title.textContent = formatActionTitle(event.action, event.stage);
        titleGroup.append(title);
        header.append(titleGroup);

        const time = document.createElement('time');
        time.className = 'vp-activity-time';
        time.dateTime = event.createdAt || '';
        time.textContent = formatDate(event.createdAt);
        header.append(time);

        card.append(header);

        if (event.details) {
            const body = document.createElement('p');
            body.className = 'vp-activity-body';
            body.textContent = event.details;
            card.append(body);
        }

        if (event.fieldName && (event.previousValue || event.newValue)) {
            const diff = document.createElement('div');
            diff.className = 'vp-activity-diff';
            diff.textContent = `${event.fieldName}: "${event.previousValue || 'none'}" → "${event.newValue || 'none'}"`;
            card.append(diff);
        }

        const footer = document.createElement('div');
        footer.className = 'vp-activity-footer';
        if (event.stage) {
            const stageSpan = document.createElement('span');
            stageSpan.textContent = `Stage: ${event.stage.replaceAll('_', ' ')}`;
            footer.append(stageSpan);
        }
        if (event.documentVersion) {
            const verSpan = document.createElement('span');
            verSpan.textContent = `Evidence version: v${event.documentVersion}`;
            footer.append(verSpan);
        }
        if (event.outcome) {
            const outcomeSpan = document.createElement('span');
            outcomeSpan.textContent = `Outcome: ${event.outcome}`;
            footer.append(outcomeSpan);
        }
        if (footer.children.length) {
            card.append(footer);
        }

        list.append(card);
    });
}

function formatActionTitle(action, stage) {
    if (!action) return 'Verification Update';
    const cleanAction = String(action).replaceAll('_', ' ').toLowerCase();
    return cleanAction.charAt(0).toUpperCase() + cleanAction.slice(1);
}

async function saveCompanyInformation(event) {
    event.preventDefault();
    if (state.busy || !state.companyId || state.policy?.profileEditGranted !== true) return;
    const form = event.currentTarget;
    const body = Object.fromEntries(new FormData(form).entries());
    const companyId = state.companyId;
    state.busy = true;
    $('vp-save-company').disabled = true;
    $('vp-company-select').disabled = true;
    text('vp-form-note', 'Saving company information…');
    try {
        await verificationApi.updateCompanyInfo(companyId, body);
        if (String(companyId) !== String(state.companyId)) return;
        state.profileDirty = false;
        showToast('Company information saved.');
        await loadWorkspace(companyId);
    } catch (error) {
        if (String(companyId) !== String(state.companyId)) return;
        text('vp-form-note', safeError(error));
        const fieldErrors = error.fieldErrors || error.data?.fieldErrors;
        if (fieldErrors) showFieldErrors(form, fieldErrors);
    } finally {
        state.busy = false;
        $('vp-save-company').disabled = false;
        $('vp-company-select').disabled = state.memberships.length < 2;
    }
}

function handleLoadError(error) {
    $('vp-content').hidden = true;
    if (error?.status === 401) {
        state.selectedStageKey = null;
        state.pendingDrafts.clear();
        clearCompanyView();
        setMessage('Your session has expired. Sign in again to continue.', 'error');
        window.setTimeout(() => window.location.replace('/auth/login/'), 900);
    } else if (error?.status === 403) {
        state.selectedStageKey = null;
        state.pendingDrafts.clear();
        clearCompanyView();
        setMessage('You no longer have permission to access this company workspace. Select another active company or contact support.', 'error');
    } else if (error?.status === 404) {
        state.selectedStageKey = null;
        state.pendingDrafts.clear();
        clearCompanyView();
        setMessage('This verification workspace is no longer available. Contact support for help.', 'error');
    } else {
        setMessage(safeError(error), 'error');
    }
}

function clearCompanyView() {
    state.policy = state.workflow = state.overview = null;
    state.evidence = [];
    state.corrections = [];
    state.profileDirty = false;
    state.stageDirty = false;
    if (state.autosaveTimer) clearTimeout(state.autosaveTimer);
    state.autosaveTimer = null;
    $('vp-content').hidden = true;
    ['vp-company-name', 'vp-case-number', 'vp-status', 'vp-status-copy', 'vp-progress-text', 'vp-next-action', 'vp-next-summary', 'vp-case-detail', 'vp-current-stage', 'vp-last-saved-detail', 'vp-submitted-at', 'vp-workflow-name', 'vp-gate-copy'].forEach(id => text(id, ''));
    const ind = $('vp-draft-indicator');
    if (ind) { ind.hidden = true; ind.textContent = ''; }
    const sInd = $('vp-save-indicator');
    if (sInd) sInd.textContent = '';
    $('vp-stage-list').replaceChildren();
    $('vp-stage-panel').hidden = true;
    $('vp-stage-fields').replaceChildren();
    $('vp-stage-requirements').replaceChildren();
    $('vp-stage-correction').replaceChildren();
    $('vp-stage-evidence-form').reset();
    $('vp-stage-form').reset();
    $('vp-company-form').classList.remove('is-dirty');
    $('vp-profile-completion').textContent = '';
    $('vp-profile-completion').classList.remove('is-complete');
    $('vp-document-list').replaceChildren();
    $('vp-correction-list').replaceChildren();
    $('vp-activity-list').replaceChildren();
    $('vp-company-form').reset();

    // Module 19: Clear communication state
    state.commOverview = null;
    state.conversations = [];
    state.selectedThreadId = null;
    state.selectedThread = null;
    state.commMessages = [];
    if (state.commPollingTimer) clearInterval(state.commPollingTimer);
    state.commPollingTimer = null;
    text('vp-comm-stat-total', '0');
    text('vp-comm-stat-unread', '0');
    text('vp-comm-stat-awaiting', '0');
    text('vp-comm-stat-support', '0');
    const navBadge = $('vp-nav-unread');
    if (navBadge) { navBadge.hidden = true; navBadge.textContent = '0'; }
    const threadList = $('vp-comm-thread-list');
    if (threadList) threadList.replaceChildren();
    const msgStream = $('vp-comm-messages');
    if (msgStream) msgStream.replaceChildren();
    const activePanel = $('vp-comm-active-thread');
    if (activePanel) activePanel.hidden = true;
    const noThreadPanel = $('vp-comm-no-thread');
    if (noThreadPanel) noThreadPanel.hidden = false;
}

function setMessage(message, kind) {
    const box = $('vp-state');
    box.hidden = false;
    box.className = `vp-state ${kind || ''}`;
    box.textContent = message;
}

function showToast(message) {
    const toast = $('vp-toast');
    toast.textContent = message;
    toast.classList.add('is-visible');
    window.setTimeout(() => toast.classList.remove('is-visible'), 3200);
}

function showFieldErrors(form, errors) {
    const fields = Object.entries(errors).map(([name, message]) => `${name}: ${message}`).join(' · ');
    text('vp-form-note', fields || safeError({ message: 'Some fields need attention.' }));
}

function unwrap(response) { return response?.data ?? response; }
function text(id, value) { const node = $(id); if (node) node.textContent = value == null ? '' : String(value); }
function empty(message) { const node = document.createElement('p'); node.className = 'vp-empty'; node.textContent = message; return node; }
function statusClass(status) {
    const value = String(status || '').toUpperCase();
    if (['APPROVED', 'COMPLETED', 'ACTIVE', 'VERIFIED'].includes(value)) return 'is-good';
    if (['ACTION_REQUIRED', 'CHANGES_REQUESTED', 'UNDER_REVIEW', 'SUBMITTED', 'RESUBMITTED', 'PENDING', 'IN_PROGRESS'].includes(value)) return 'is-waiting';
    if (['REJECTED', 'SUSPENDED', 'DELETED', 'CANCELLED'].includes(value)) return 'is-blocked';
    return 'is-muted';
}
function statusCopy(status, message) {
    if (status === 'APPROVED') return 'Your company has completed verification.';
    if (status === 'REJECTED') return 'Your verification case was not approved. Contact support to understand available options.';
    if (status === 'SUSPENDED' || status === 'DELETED') return 'Company access is restricted. Contact support if you need assistance.';
    if (['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(status)) return 'The review team has requested additional information or corrections.';
    return message || 'Your company is completing verification. Recruitment access follows the current company access policy.';
}
function formatDate(value) { if (!value) return 'Not available'; const date = new Date(value); return Number.isNaN(date.getTime()) ? 'Not available' : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date); }
function formatTime(value) { if (!value) return ''; const date = new Date(value); return Number.isNaN(date.getTime()) ? '' : new Intl.DateTimeFormat(undefined, { hour: '2-digit', minute: '2-digit', second: '2-digit' }).format(date); }
function formatBytes(value) { const bytes = Number(value); if (!Number.isFinite(bytes) || bytes < 0) return 'Size unavailable'; if (bytes < 1024) return `${bytes} B`; return `${(bytes / 1024 / 1024).toFixed(1)} MB`; }
function safeError(error) { return error?.status === 0 ? 'Could not reach HirrApp. Check your connection and try again.' : error?.message || 'Something went wrong. Try again.'; }
function safeStorageGet(key) { try { return localStorage.getItem(key); } catch { return null; } }
function safeStorageSet(key, value) { try { localStorage.setItem(key, value); } catch { /* Workspace remains usable for this page session. */ } }

// ============================================================
// MODULE 19: COMPANY VERIFICATION COMMUNICATION CENTER
// ============================================================

async function loadCommunicationCenter(companyId) {
    if (!companyId || String(companyId) !== String(state.companyId)) return;
    try {
        const [overviewRes, convsRes] = await Promise.all([
            verificationApi.getCommunicationOverview(companyId).catch(() => null),
            verificationApi.getConversations(companyId, {
                status: state.commStatusFilter || undefined,
                stage: state.commStageFilter || undefined,
                search: state.commSearch || undefined
            }).catch(() => null)
        ]);

        if (String(companyId) !== String(state.companyId)) return;

        state.commOverview = unwrap(overviewRes);
        const convPage = unwrap(convsRes);
        state.conversations = Array.isArray(convPage?.content) ? convPage.content : (Array.isArray(convPage) ? convPage : []);

        renderCommunicationOverview(state.commOverview);
        populateCommFilters();
        renderConversationList(state.conversations);

        if (state.selectedThreadId) {
            const stillExists = state.conversations.some(c => c.id === state.selectedThreadId);
            if (stillExists) {
                await loadThreadMessages(state.selectedThreadId, false);
            } else {
                state.selectedThreadId = null;
                showNoThreadSelected();
            }
        } else if (state.conversations.length > 0) {
            await selectConversation(state.conversations[0].id);
        } else {
            showNoThreadSelected();
        }

        if (!state.commPollingTimer) {
            state.commPollingTimer = setInterval(() => {
                if (state.companyId && !document.hidden) {
                    pollCommunicationUpdates(state.companyId);
                }
            }, 25000);
        }
    } catch (e) {
        console.warn('Communication center load error:', e);
    }
}

async function pollCommunicationUpdates(companyId) {
    if (!companyId || String(companyId) !== String(state.companyId)) return;
    try {
        const overviewRes = await verificationApi.getCommunicationOverview(companyId).catch(() => null);
        if (String(companyId) !== String(state.companyId)) return;
        if (overviewRes) {
            const overview = unwrap(overviewRes);
            renderCommunicationOverview(overview);
        }
        if (state.selectedThreadId) {
            await loadThreadMessages(state.selectedThreadId, true);
        }
    } catch (e) {
        // Silent poll error
    }
}

function renderCommunicationOverview(overview) {
    if (!overview) return;
    text('vp-comm-stat-total', overview.totalConversations ?? 0);
    text('vp-comm-stat-unread', overview.unreadMessages ?? 0);
    text('vp-comm-stat-awaiting', overview.requiresResponseCount ?? 0);
    text('vp-comm-stat-support', overview.openSupportTicketsCount ?? 0);

    const navBadge = $('vp-nav-unread');
    if (navBadge) {
        const count = overview.unreadMessages || 0;
        navBadge.hidden = count <= 0;
        navBadge.textContent = count > 99 ? '99+' : String(count);
    }
}

function populateCommFilters() {
    const stageSelect = $('vp-comm-stage-filter');
    if (!stageSelect) return;
    const currentVal = stageSelect.value;
    stageSelect.replaceChildren();

    const allOpt = document.createElement('option');
    allOpt.value = '';
    allOpt.textContent = 'All stages';
    stageSelect.append(allOpt);

    const stages = state.workflow?.stages || [];
    stages.forEach(st => {
        const opt = document.createElement('option');
        opt.value = st.stageKey;
        opt.textContent = st.stageName || st.stageKey;
        stageSelect.append(opt);
    });
    stageSelect.value = currentVal;
}

function renderConversationList(threads) {
    const list = $('vp-comm-thread-list');
    if (!list) return;
    list.replaceChildren();

    if (!threads || threads.length === 0) {
        const emptyHint = document.createElement('div');
        emptyHint.className = 'vp-comm-empty-hint';
        emptyHint.textContent = state.commSearch ? 'No matching conversations' : 'No conversations yet. Start one using the button above.';
        list.append(emptyHint);
        return;
    }

    threads.forEach(thread => {
        const card = document.createElement('div');
        card.className = 'vp-comm-thread-card' + (thread.id === state.selectedThreadId ? ' vp-comm-thread-active' : '');
        card.dataset.threadId = String(thread.id);

        const topRow = document.createElement('div');
        topRow.className = 'vp-comm-thread-top';

        const topic = document.createElement('h4');
        topic.className = 'vp-comm-thread-topic';
        if (thread.hasUnread) {
            const dot = document.createElement('span');
            dot.className = 'vp-comm-unread-dot';
            dot.title = 'Unread messages';
            topic.append(dot);
        }
        const titleSpan = document.createElement('span');
        titleSpan.textContent = thread.topic || 'Verification thread';
        topic.append(titleSpan);

        const time = document.createElement('span');
        time.className = 'vp-comm-thread-time';
        time.textContent = formatMessageDate(thread.lastMessageAt);

        topRow.append(topic, time);

        const preview = document.createElement('p');
        preview.className = 'vp-comm-thread-preview';
        preview.textContent = thread.lastMessagePreview || 'No messages';

        const metaRow = document.createElement('div');
        metaRow.className = 'vp-comm-thread-meta';

        if (thread.caseNumber) {
            const caseBadge = document.createElement('span');
            caseBadge.className = 'vp-comm-badge vp-comm-badge-case';
            caseBadge.textContent = thread.caseNumber;
            metaRow.append(caseBadge);
        }

        if (thread.stageDisplayName) {
            const stageBadge = document.createElement('span');
            stageBadge.className = 'vp-comm-badge vp-comm-badge-stage';
            stageBadge.textContent = thread.stageDisplayName;
            metaRow.append(stageBadge);
        }

        if (thread.requiresResponse) {
            const actionBadge = document.createElement('span');
            actionBadge.className = 'vp-comm-badge vp-comm-badge-action';
            actionBadge.textContent = 'Reply needed';
            metaRow.append(actionBadge);
        }

        card.append(topRow, preview, metaRow);
        card.addEventListener('click', () => selectConversation(thread.id));
        list.append(card);
    });
}

async function selectConversation(threadId) {
    if (!threadId || !state.companyId) return;
    state.selectedThreadId = threadId;

    document.querySelectorAll('.vp-comm-thread-card').forEach(el => {
        el.classList.toggle('vp-comm-thread-active', el.dataset.threadId === String(threadId));
    });

    $('vp-comm-no-thread').hidden = true;
    $('vp-comm-active-thread').hidden = false;

    try {
        const [threadRes, msgsRes] = await Promise.all([
            verificationApi.getConversation(state.companyId, threadId),
            verificationApi.getConversationMessages(state.companyId, threadId, 0, 100)
        ]);

        state.selectedThread = unwrap(threadRes);
        const msgPage = unwrap(msgsRes);
        state.commMessages = Array.isArray(msgPage?.content) ? msgPage.content : (Array.isArray(msgPage) ? msgPage : []);

        renderActiveThreadHeader(state.selectedThread);
        renderMessages(state.commMessages);
        populateComposerDocuments();

        if (state.selectedThread?.hasUnread) {
            await verificationApi.markConversationRead(state.companyId, threadId).catch(() => null);
            state.selectedThread.hasUnread = false;
            state.selectedThread.unreadCount = 0;
            const found = state.conversations.find(c => c.id === threadId);
            if (found) { found.hasUnread = false; found.unreadCount = 0; }
            renderConversationList(state.conversations);
            verificationApi.getCommunicationOverview(state.companyId).then(res => {
                renderCommunicationOverview(unwrap(res));
            }).catch(() => null);
        }
    } catch (e) {
        showToast(safeError(e));
    }
}

async function loadThreadMessages(threadId, background = false) {
    if (!threadId || !state.companyId) return;
    try {
        const msgsRes = await verificationApi.getConversationMessages(state.companyId, threadId, 0, 100);
        const msgPage = unwrap(msgsRes);
        const newMsgs = Array.isArray(msgPage?.content) ? msgPage.content : (Array.isArray(msgPage) ? msgPage : []);

        if (!background || newMsgs.length !== state.commMessages.length) {
            state.commMessages = newMsgs;
            renderMessages(state.commMessages);
        }
    } catch (e) {
        if (!background) showToast(safeError(e));
    }
}

function renderActiveThreadHeader(thread) {
    if (!thread) return;
    text('vp-active-thread-case', thread.caseNumber || 'Case');
    text('vp-active-thread-stage', thread.stageDisplayName || 'General Case');
    text('vp-active-thread-status', thread.status || 'ACTIVE');
    text('vp-active-thread-topic', thread.topic || '');

    const participants = $('vp-active-thread-participants');
    if (participants) {
        participants.textContent = `Participants: Hirr Compliance Team · ${escapeHtml(thread.createdByName || 'Company Representative')}`;
    }

    const linkedContext = $('vp-active-thread-linked-context');
    if (linkedContext) {
        linkedContext.replaceChildren();
        if (thread.correctionRequestId) {
            const corrPill = document.createElement('a');
            corrPill.className = 'vp-comm-link-pill';
            corrPill.href = '#corrections';
            corrPill.textContent = `🔗 Correction Request #${thread.correctionRequestId} (${thread.correctionCategory || 'Deficiency'})`;
            linkedContext.append(corrPill);
            linkedContext.hidden = false;
        } else if (thread.supportTicketNumber) {
            const ticketPill = document.createElement('a');
            ticketPill.className = 'vp-comm-link-pill';
            ticketPill.href = '/app/company-owner/tickets/';
            ticketPill.textContent = `🎫 Ticket ${thread.supportTicketNumber}`;
            linkedContext.append(ticketPill);
            linkedContext.hidden = false;
        } else {
            linkedContext.hidden = true;
        }
    }
}

function renderMessages(messages) {
    const stream = $('vp-comm-messages');
    if (!stream) return;
    stream.replaceChildren();

    if (!messages || messages.length === 0) {
        const empty = document.createElement('div');
        empty.className = 'vp-comm-empty-hint';
        empty.textContent = 'No messages in this conversation yet. Send the first message below.';
        stream.append(empty);
        return;
    }

    messages.forEach(msg => {
        const wrapper = document.createElement('div');
        const isMine = Boolean(msg.isMine);
        wrapper.className = 'vp-comm-bubble-wrapper ' + (isMine ? 'vp-comm-mine' : 'vp-comm-theirs');

        const senderLine = document.createElement('div');
        senderLine.className = 'vp-comm-bubble-sender';

        const nameSpan = document.createElement('span');
        nameSpan.textContent = msg.senderDisplayName || (isMine ? 'You' : 'Hirr Compliance Team');
        senderLine.append(nameSpan);

        const roleTag = document.createElement('span');
        const isReviewer = msg.senderRole === 'COMPLIANCE_REVIEWER' || msg.senderRole === 'SYSTEM';
        roleTag.className = 'vp-comm-role-tag ' + (isReviewer ? 'vp-comm-role-reviewer' : 'vp-comm-role-company');
        roleTag.textContent = isReviewer ? 'Compliance Reviewer' : 'Company Member';
        senderLine.append(roleTag);

        wrapper.append(senderLine);

        const bubble = document.createElement('div');
        bubble.className = 'vp-comm-bubble';
        bubble.textContent = msg.content || '';

        if (msg.attachmentDocumentId) {
            const attachBox = document.createElement('div');
            attachBox.className = 'vp-comm-bubble-attachment';
            const attachBtn = document.createElement('button');
            attachBtn.type = 'button';
            attachBtn.className = 'vp-comm-attachment-btn';
            attachBtn.textContent = `📎 ${msg.attachmentFileName || 'Attached Evidence'}`;
            attachBtn.addEventListener('click', () => {
                verificationApi.downloadDocument(msg.attachmentDocumentId, msg.attachmentFileName);
            });
            attachBox.append(attachBtn);
            bubble.append(attachBox);
        }

        wrapper.append(bubble);

        const metaLine = document.createElement('div');
        metaLine.className = 'vp-comm-bubble-meta';
        const timeSpan = document.createElement('span');
        timeSpan.textContent = `${formatDate(msg.createdAt)} ${formatTime(msg.createdAt)}`;
        metaLine.append(timeSpan);

        if (isMine && msg.status) {
            const statusSpan = document.createElement('span');
            statusSpan.textContent = `· ${msg.status}`;
            metaLine.append(statusSpan);
        }

        wrapper.append(metaLine);
        stream.append(wrapper);
    });

    stream.scrollTop = stream.scrollHeight;
}

function populateComposerDocuments() {
    const docSelect = $('vp-comm-msg-attachment');
    if (!docSelect) return;
    docSelect.replaceChildren();

    const noneOpt = document.createElement('option');
    noneOpt.value = '';
    noneOpt.textContent = 'Attach document (optional)';
    docSelect.append(noneOpt);

    const docs = state.evidence || [];
    docs.filter(d => !d.deletedAt).forEach(d => {
        const opt = document.createElement('option');
        opt.value = String(d.id);
        opt.textContent = `${d.originalFileName || d.fileName || 'Document'} (${d.documentType || 'Evidence'})`;
        docSelect.append(opt);
    });
}

function showNoThreadSelected() {
    $('vp-comm-no-thread').hidden = false;
    $('vp-comm-active-thread').hidden = true;
}

function updateComposerCharCounter(e) {
    const len = e.target.value.length;
    text('vp-comm-char-counter', `${len} / 4000`);
}

async function handleSendMessageSubmit(event) {
    event.preventDefault();
    if (!state.selectedThreadId || !state.companyId) return;

    const textarea = $('vp-comm-msg-text');
    const content = textarea.value.trim();
    if (!content) {
        textarea.focus();
        return;
    }
    if (content.length > 4000) {
        showToast('Message exceeds maximum 4000 characters');
        return;
    }

    const typeSelect = $('vp-comm-msg-type');
    const attachSelect = $('vp-comm-msg-attachment');
    const sendBtn = $('vp-comm-send-btn');

    const payload = {
        content: content,
        messageType: typeSelect?.value || 'MESSAGE',
        attachmentDocumentId: attachSelect?.value ? Number(attachSelect.value) : null
    };

    sendBtn.disabled = true;
    text('vp-comm-send-status', 'Sending message…');

    try {
        await verificationApi.sendMessage(state.companyId, state.selectedThreadId, payload);
        textarea.value = '';
        text('vp-comm-char-counter', '0 / 4000');
        if (attachSelect) attachSelect.value = '';
        text('vp-comm-send-status', '');

        await loadThreadMessages(state.selectedThreadId, false);
        const convsRes = await verificationApi.getConversations(state.companyId, {
            status: state.commStatusFilter || undefined,
            stage: state.commStageFilter || undefined,
            search: state.commSearch || undefined
        }).catch(() => null);
        if (convsRes) {
            const convPage = unwrap(convsRes);
            state.conversations = Array.isArray(convPage?.content) ? convPage.content : (Array.isArray(convPage) ? convPage : []);
            renderConversationList(state.conversations);
        }
    } catch (e) {
        text('vp-comm-send-status', safeError(e));
        showToast(safeError(e));
    } finally {
        sendBtn.disabled = false;
    }
}

async function markActiveThreadRead() {
    if (!state.selectedThreadId || !state.companyId) return;
    try {
        await verificationApi.markConversationRead(state.companyId, state.selectedThreadId);
        showToast('Conversation marked as read');
        const found = state.conversations.find(c => c.id === state.selectedThreadId);
        if (found) { found.hasUnread = false; found.unreadCount = 0; }
        renderConversationList(state.conversations);
        verificationApi.getCommunicationOverview(state.companyId).then(res => {
            renderCommunicationOverview(unwrap(res));
        }).catch(() => null);
    } catch (e) {
        showToast(safeError(e));
    }
}

function handleCommSearchInput(e) {
    state.commSearch = e.target.value.trim();
    debounceCommFilter();
}

function handleCommFilterChange() {
    state.commStatusFilter = $('vp-comm-status-filter')?.value || '';
    state.commStageFilter = $('vp-comm-stage-filter')?.value || '';
    debounceCommFilter();
}

let commFilterDebounce = null;
function debounceCommFilter() {
    if (commFilterDebounce) clearTimeout(commFilterDebounce);
    commFilterDebounce = setTimeout(async () => {
        if (!state.companyId) return;
        try {
            const convsRes = await verificationApi.getConversations(state.companyId, {
                status: state.commStatusFilter || undefined,
                stage: state.commStageFilter || undefined,
                search: state.commSearch || undefined
            });
            const convPage = unwrap(convsRes);
            state.conversations = Array.isArray(convPage?.content) ? convPage.content : (Array.isArray(convPage) ? convPage : []);
            renderConversationList(state.conversations);
        } catch (e) {
            console.warn('Filter error:', e);
        }
    }, 280);
}

function openNewThreadModal() {
    const dialog = $('vp-new-thread-dialog');
    if (!dialog) return;

    const form = $('vp-new-thread-form');
    if (form) form.reset();
    text('vp-new-thread-status', '');

    const stageSelect = $('vp-thread-stage-select');
    if (stageSelect) {
        stageSelect.replaceChildren();
        const genOpt = document.createElement('option');
        genOpt.value = '';
        genOpt.textContent = 'General case level';
        stageSelect.append(genOpt);
        (state.workflow?.stages || []).forEach(st => {
            const opt = document.createElement('option');
            opt.value = st.stageKey;
            opt.textContent = st.stageName || st.stageKey;
            stageSelect.append(opt);
        });
    }

    const corrSelect = $('vp-thread-correction-select');
    if (corrSelect) {
        corrSelect.replaceChildren();
        const noneOpt = document.createElement('option');
        noneOpt.value = '';
        noneOpt.textContent = 'None';
        corrSelect.append(noneOpt);
        (state.corrections || []).filter(c => c.status === 'OPEN').forEach(c => {
            const opt = document.createElement('option');
            opt.value = String(c.id);
            opt.textContent = `#${c.id} - ${c.category || 'Correction'} (${c.stageKey || 'Stage'})`;
            corrSelect.append(opt);
        });
    }

    const docSelect = $('vp-thread-doc-select');
    if (docSelect) {
        docSelect.replaceChildren();
        const noneOpt = document.createElement('option');
        noneOpt.value = '';
        noneOpt.textContent = 'None';
        docSelect.append(noneOpt);
        (state.evidence || []).filter(d => !d.deletedAt).forEach(d => {
            const opt = document.createElement('option');
            opt.value = String(d.id);
            opt.textContent = `${d.originalFileName || d.fileName || 'Document'} (${d.documentType || 'Evidence'})`;
            docSelect.append(opt);
        });
    }

    dialog.showModal();
}

function closeNewThreadModal() {
    const dialog = $('vp-new-thread-dialog');
    if (dialog?.open) dialog.close();
}

async function handleCreateThreadSubmit(event) {
    event.preventDefault();
    if (!state.companyId) return;

    const topicInput = $('vp-thread-topic');
    const initialMsgInput = $('vp-thread-initial-msg');
    const stageSelect = $('vp-thread-stage-select');
    const corrSelect = $('vp-thread-correction-select');
    const docSelect = $('vp-thread-doc-select');
    const submitBtn = $('vp-new-thread-submit');

    const topic = topicInput?.value.trim();
    const initialMessage = initialMsgInput?.value.trim();

    if (!topic || topic.length < 3) {
        text('vp-new-thread-status', 'Topic must be at least 3 characters.');
        topicInput?.focus();
        return;
    }
    if (!initialMessage) {
        text('vp-new-thread-status', 'Initial message is required.');
        initialMsgInput?.focus();
        return;
    }

    const payload = {
        topic: topic,
        initialMessage: initialMessage,
        stageType: stageSelect?.value || undefined,
        correctionRequestId: corrSelect?.value ? Number(corrSelect.value) : undefined,
        attachmentDocumentId: docSelect?.value ? Number(docSelect.value) : undefined
    };

    submitBtn.disabled = true;
    text('vp-new-thread-status', 'Creating conversation…');

    try {
        const res = await verificationApi.createConversation(state.companyId, payload);
        const created = unwrap(res);
        closeNewThreadModal();
        showToast('Conversation created successfully');

        await loadCommunicationCenter(state.companyId);
        if (created?.id) {
            await selectConversation(created.id);
        }
    } catch (e) {
        text('vp-new-thread-status', safeError(e));
    } finally {
        submitBtn.disabled = false;
    }
}

function formatMessageDate(val) {
    if (!val) return '';
    const date = new Date(val);
    if (Number.isNaN(date.getTime())) return '';
    const now = new Date();
    const isToday = date.toDateString() === now.toDateString();
    if (isToday) return formatTime(date);
    return formatDate(date);
}

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

/* ─────────────────────────────────────────────────────────
   Module 21: Duplicate Detection & Conflict Feedback
───────────────────────────────────────────────────────── */
async function checkDuplicateSignals(company) {
    if (!company) return;
    try {
        const payload = {
            companyName: company.name,
            domain: company.domain,
            website: company.website,
            registrationNumber: company.businessRegistrationNo,
            taxId: company.taxIdEin,
            country: company.country,
            excludeCompanyId: state.companyId
        };
        const res = await verificationApi.checkDuplicates(payload);
        const data = unwrap(res);
        renderDuplicateBanner(data);
    } catch (err) {
        console.warn('Duplicate pre-check check failed:', err);
    }
}

function renderDuplicateBanner(data) {
    const banner = $('vp-duplicate-banner');
    if (!banner) return;
    if (!data || (!data.hasConflict && data.matchConfidence === 'NO_MATCH')) {
        banner.hidden = true;
        return;
    }
    banner.hidden = false;
    banner.className = 'vp-duplicate-banner ' + (data.hasConflict ? 'conflict' : 'warning');
    const icon = $('vp-duplicate-banner-icon');
    if (icon) icon.textContent = data.hasConflict ? '⚠️' : 'ℹ️';
    const title = $('vp-duplicate-banner-title');
    if (title) title.textContent = data.hasConflict ? 'Active Verification Case or Conflict Detected' : 'Potential Match Flagged for Review';
    const text = $('vp-duplicate-banner-text');
    if (text) text.textContent = data.safeWarningMessage || 'A potential match was detected with platform records. Reviewers will verify this information.';
    const actions = $('vp-duplicate-banner-actions');
    if (actions) {
        actions.replaceChildren();
        if (data.existingCaseNumber) {
            const resumeBtn = document.createElement('a');
            resumeBtn.className = 'vp-button vp-button-primary';
            resumeBtn.href = '#overview';
            resumeBtn.textContent = 'View Active Case (' + data.existingCaseNumber + ')';
            actions.appendChild(resumeBtn);
        }
    }
}

// ============================================================
// MODULE 27: VERIFICATION REPORTING & ADVANCED ANALYTICS
// ============================================================

async function loadAnalytics(companyId) {
    if (!companyId || String(companyId) !== String(state.companyId)) return;
    try {
        const res = await verificationApi.getVerificationAnalytics(companyId);
        const data = unwrap(res);
        renderAnalytics(data);
    } catch (err) {
        console.warn('Failed to load verification analytics:', err);
    }
}

function renderAnalytics(data) {
    if (!data) return;

    const overview = data.overview;
    if (overview) {
        text('vp-kpi-total', overview.totalApplications || 0);
        text('vp-kpi-backlog', `Backlog: ${overview.backlogCount || 0}`);
        text('vp-kpi-approval-rate', `${overview.approvalRatePercent || 0}%`);
        text('vp-kpi-rejection-rate', `Rejection rate: ${overview.rejectionRatePercent || 0}%`);
        text('vp-kpi-turnaround', overview.averageTurnaroundHours ? `${overview.averageTurnaroundHours}h` : '—');
        text('vp-kpi-median-turnaround', overview.medianTurnaroundHours ? `Median: ${overview.medianTurnaroundHours}h` : 'Median: —');
    }

    const sla = data.slaSummary;
    if (sla) {
        text('vp-kpi-sla-compliance', `${sla.slaComplianceRatePercent || 100}%`);
        text('vp-kpi-sla-trackers', `Trackers active: ${sla.totalTrackers || 0}`);
        text('vp-sla-ontrack', sla.onTrackCount || 0);
        text('vp-sla-approaching', sla.approachingDeadlineCount || 0);
        text('vp-sla-overdue', (sla.overdueCount || 0) + (sla.escalatedCount || 0));
        text('vp-sla-completed', sla.completedCount || 0);
    }

    const doc = data.documentCompleteness;
    if (doc) {
        text('vp-kpi-doc-completeness', `${doc.completenessRatePercent || 0}%`);
        text('vp-kpi-doc-approved', `Verified: ${doc.approvedDocuments || 0} / ${doc.totalDocuments || 0}`);
    }

    const distList = $('vp-status-dist-list');
    if (distList && Array.isArray(data.statusDistribution)) {
        distList.replaceChildren();
        const activeDist = data.statusDistribution.filter(d => d.count > 0);
        if (activeDist.length === 0) {
            distList.append(empty('No status transitions recorded yet.'));
        } else {
            activeDist.forEach(item => {
                const row = document.createElement('div');
                row.className = 'vp-status-dist-row';

                const nameSpan = document.createElement('span');
                nameSpan.textContent = item.displayName || item.status;

                const barWrap = document.createElement('div');
                barWrap.className = 'vp-status-dist-bar-wrap';
                const bar = document.createElement('div');
                bar.className = 'vp-status-dist-bar';
                bar.style.width = `${Math.min(100, Math.max(5, item.percentage))}%`;
                barWrap.append(bar);

                const countSpan = document.createElement('strong');
                countSpan.textContent = `${item.count} (${item.percentage}%)`;

                row.append(nameSpan, barWrap, countSpan);
                distList.append(row);
            });
        }
    }
}

// Wire up Module 27 UI buttons
const exportCasesBtn = $('vp-export-csv-btn');
if (exportCasesBtn) {
    exportCasesBtn.addEventListener('click', () => {
        if (!state.companyId) return;
        const url = verificationApi.exportVerificationCasesUrl(state.companyId);
        window.location.href = url;
    });
}

const refreshAnalyticsBtn = $('vp-refresh-analytics');
if (refreshAnalyticsBtn) {
    refreshAnalyticsBtn.addEventListener('click', async () => {
        if (!state.companyId) return;
        refreshAnalyticsBtn.disabled = true;
        try {
            await loadAnalytics(state.companyId);
            showToast('Analytics refreshed.');
        } catch (e) {
            showToast(safeError(e));
        } finally {
            refreshAnalyticsBtn.disabled = false;
        }
    });
}

