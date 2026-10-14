import { verificationApi } from './verification.api.js';

const state = { memberships: [], companyId: null, policy: null, workflow: null, overview: null, evidence: [], busy: false, profileDirty: false, selectedStageKey: null, pendingDrafts: new Map() };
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
    window.addEventListener('beforeunload', event => {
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
        const [policyResponse, workflowResponse, overviewResponse, infoResponse, correctionsResponse, evidenceResponse, historyResponse] = await Promise.all([
            verificationApi.getAccessPolicy(companyId),
            verificationApi.getWorkflow(companyId),
            verificationApi.getOverview(companyId),
            verificationApi.getCompanyInfo(companyId),
            verificationApi.getCorrections(companyId),
            verificationApi.getEvidence(companyId),
            verificationApi.getHistory(companyId)
        ]);
        if (String(companyId) !== String(state.companyId)) return;
        state.policy = unwrap(policyResponse);
        state.workflow = unwrap(workflowResponse);
        state.overview = unwrap(overviewResponse);
        state.evidence = unwrap(evidenceResponse) || [];
        state.corrections = unwrap(correctionsResponse) || [];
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
            state.selectedStageKey = authorizedStages.find(stage => stage.stageKey === state.workflow.currentStageKey)?.stageKey
                || authorizedStages.find(stage => stage.isApplicable)?.stageKey || null;
        }
        renderWorkspace({ info: unwrap(infoResponse), corrections: state.corrections, evidence: state.evidence, history: unwrap(historyResponse) || [] });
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
    text('vp-workflow-name', overview.workflowName || flow.workflowName || '');
    text('vp-submitted-at', formatDate(overview.submittedAt || flow.submittedAt));

    renderStages(stages, String(flow.currentStageKey || ''));
    renderSelectedStage(data.corrections);
    renderCompanyForm(data.info, policy);
    renderEvidence(data.evidence);
    renderCorrections(data.corrections);
    renderHistory(data.history);
    $('vp-upload-note').textContent = policy.features?.UPLOAD_DOCUMENTS === true
        ? 'Choose an applicable workflow stage above to see its configured evidence categories. Uploading a file does not submit or approve a stage.'
        : 'Document uploads are unavailable for this company or membership. Contact support if you believe this is incorrect.';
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

    const guidance = stageGuidance(stage, status);
    text('vp-stage-guidance', guidance);
    renderStageCorrections(corrections, stage);
    renderStageRequirements(stage, fields);
    renderStageFields(stage, fields, editable);
    const supportedEvidenceTypes = renderStageEvidenceOptions(stage);

    $('vp-start-stage').hidden = !startable;
    $('vp-save-stage').hidden = !editable;
    $('vp-submit-stage').hidden = !submitable;
    $('vp-declaration-label').hidden = !submitable;
    const evidenceForm = $('vp-stage-evidence-form');
    evidenceForm.hidden = !editable || state.policy?.features?.UPLOAD_DOCUMENTS !== true || supportedEvidenceTypes.length === 0;
    $('vp-stage-upload').disabled = state.busy;
    $('vp-start-stage').disabled = state.busy;
    $('vp-save-stage').disabled = state.busy;
    $('vp-submit-stage').disabled = state.busy;
    setStageSaveState(stage);
}

function renderStageEvidenceOptions(stage) {
    const select = $('vp-stage-evidence-form').elements.documentType;
    const labels = {
        CERTIFICATE_OF_INCORPORATION: 'Certificate of incorporation or registration',
        BUSINESS_LICENSE: 'Business or trade registration certificate',
        TAX_REGISTRATION: 'Tax registration document',
        GST_DOCUMENT: 'GST document',
        EIN_DOCUMENT: 'EIN document',
        PROOF_OF_BUSINESS_ADDRESS: 'Proof of business address',
        PARTNERSHIP_DEED: 'Partnership or organization registration evidence',
        OTHER: 'Other configured legal evidence'
    };
    const configured = Array.isArray(stage.requiredEvidenceTypes) ? stage.requiredEvidenceTypes : [];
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
        [...requiredFields.map(field => `Information: ${formatFieldName(field)}`), ...evidence.map(type => `Evidence: ${String(type).replaceAll('_', ' ').toLowerCase()}`)].forEach(label => {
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
    requiredFields.forEach(field => {
        const label = document.createElement('label');
        label.textContent = formatFieldName(field) + (editable ? ' *' : '');
        let input;
        if (/description|address|notes|explanation|details/i.test(field)) {
            input = document.createElement('textarea');
            input.rows = 3;
        } else {
            input = document.createElement('input');
            input.type = /email/i.test(field) ? 'email' : /url|website/i.test(field) ? 'url' : 'text';
            input.autocomplete = 'off';
        }
        input.name = field;
        input.value = values[field] == null ? '' : typeof values[field] === 'string' ? values[field] : JSON.stringify(values[field]);
        input.required = editable;
        input.disabled = !editable || state.busy;
        input.setAttribute('aria-label', formatFieldName(field));
        label.append(input);
        container.append(label);
    });
    if (!requiredFields.length) {
        const note = document.createElement('p');
        note.className = 'vp-form-note';
        note.textContent = editable ? 'No required text fields are configured. You can save or submit this stage after reviewing its evidence requirements.' : 'This stage does not require editable text fields.';
        container.append(note);
    }
}

function renderStageCorrections(corrections, stage) {
    const host = $('vp-stage-correction');
    host.replaceChildren();
    const correction = (Array.isArray(corrections) ? corrections : []).find(item =>
        item.stageKey && (item.stageKey === stage.stageKey || item.stageKey === stage.stageType)
    );
    const needsCorrection = ['ACTION_REQUIRED', 'CHANGES_REQUESTED'].includes(String(stage.status).toUpperCase());
    host.hidden = !correction && !needsCorrection;
    if (host.hidden) return;
    host.className = 'vp-stage-correction';
    const heading = document.createElement('h4');
    heading.textContent = 'Correction requested';
    const reason = document.createElement('p');
    reason.textContent = correction?.reason || correction?.directives || 'Review the requested fields and provide the corrected information or evidence below.';
    host.append(heading, reason);
    if (Array.isArray(correction?.requestedFields) && correction.requestedFields.length) {
        const fields = document.createElement('p');
        fields.textContent = `Requested fields: ${correction.requestedFields.map(formatFieldName).join(', ')}`;
        host.append(fields);
    }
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
    state.pendingDrafts.set(draftKey(stage.stageKey), getStageDraft(stage));
    text('vp-stage-save-state', 'Unsaved changes · Save draft to store them on the server.');
}

function setStageSaveState(stage) {
    const key = draftKey(stage.stageKey);
    const pending = state.pendingDrafts.has(key);
    text('vp-stage-save-state', pending ? 'Unsaved changes · Save draft to store them on the server.' : 'Draft status is based on the latest server response.');
}

function refreshStageDisplay() {
    renderStages(state.workflow?.stages || [], state.workflow?.currentStageKey || '');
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

async function saveSelectedStageDraft() {
    const stage = selectedStage();
    if (!stage || state.busy || !canSaveStage(stage)) return;
    const companyId = state.companyId;
    const stageKey = stage.stageKey;
    const draft = getStageDraft(stage);
    state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
    state.busy = true;
    refreshStageDisplay();
    text('vp-stage-save-state', 'Saving draft to HirrApp…');
    try {
        if (stage.canStart) {
            await verificationApi.startStage(companyId, stageKey);
            if (String(companyId) !== String(state.companyId)) return;
            await refreshWorkflow();
        }
        if (String(companyId) !== String(state.companyId)) return;
        const current = selectedStage();
        if (!current || !canEditCurrentStage(current)) throw { status: 409, message: 'The stage is no longer editable.' };
        await verificationApi.saveStage(companyId, current.stageKey, draft);
        if (String(companyId) !== String(state.companyId)) return;
        state.pendingDrafts.delete(draftKey(current.stageKey, companyId));
        await refreshWorkflow();
        text('vp-stage-save-state', 'Draft saved on the server.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) {
            state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
            await handleStageActionError(error, null, 'save', companyId);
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
    state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
    state.busy = true;
    refreshStageDisplay();
    text('vp-stage-save-state', 'Submitting to the verification team…');
    try {
        await verificationApi.submitStage(companyId, stageKey, draft, declarationAccepted);
        if (String(companyId) !== String(state.companyId)) return;
        state.pendingDrafts.delete(draftKey(stageKey, companyId));
        await refreshWorkflow();
        showToast('Stage submitted. The displayed status is confirmed by the server.');
        text('vp-stage-save-state', 'Submission received. Waiting for the server-confirmed review status.');
    } catch (error) {
        if (String(companyId) === String(state.companyId)) {
            state.pendingDrafts.set(draftKey(stageKey, companyId), draft);
            await handleStageActionError(error, null, 'submit', companyId);
        }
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
    const editable = policy.profileEditGranted === true;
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

        const status = document.createElement('span');
        status.className = `vp-stage-status ${statusClass(doc.status || doc.validationStatus)}`;
        status.textContent = doc.archived ? 'Archived' : String(doc.status || doc.validationStatus || 'RECEIVED').replaceAll('_', ' ');

        const actions = document.createElement('div');
        actions.className = 'vp-doc-actions';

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

function renderCorrections(corrections) {
    const list = $('vp-correction-list');
    list.replaceChildren();
    if (!Array.isArray(corrections) || !corrections.length) {
        list.append(empty('There are no open correction requests for this case.'));
        return;
    }
    corrections.forEach(request => {
        const card = document.createElement('article');
        card.className = 'vp-request';
        const title = document.createElement('h3');
        title.textContent = `${request.stageName || request.stageKey || 'General request'} · ${String(request.status || 'OPEN').replaceAll('_', ' ')}`;
        const reason = document.createElement('p');
        reason.textContent = request.reason || request.directives || 'Please review the requested information.';
        card.append(title, reason);
        if (Array.isArray(request.requestedFields) && request.requestedFields.length) {
            const fields = document.createElement('p');
            fields.className = 'vp-subtle';
            fields.textContent = `Requested fields: ${request.requestedFields.join(', ')}`;
            card.append(fields);
        }
        const date = document.createElement('span');
        date.className = 'vp-subtle';
        date.textContent = `Received ${formatDate(request.requestedAt)}`;
        card.append(date);
        list.append(card);
    });
}

function renderHistory(events) {
    const list = $('vp-activity-list');
    list.replaceChildren();
    if (!Array.isArray(events) || !events.length) {
        list.append(empty('No verification activity is available yet.'));
        return;
    }
    events.slice(0, 8).forEach(event => {
        const row = document.createElement('article');
        row.className = 'vp-activity';
        const title = document.createElement('strong');
        title.textContent = String(event.action || 'Verification update').replaceAll('_', ' ');
        const time = document.createElement('time');
        time.dateTime = event.createdAt || '';
        time.textContent = formatDate(event.createdAt);
        const desc = document.createElement('p');
        desc.textContent = 'A case update was recorded. Open the related correction request above if the review team requested action.';
        row.append(title, time, desc);
        list.append(row);
    });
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
    $('vp-content').hidden = true;
    ['vp-company-name', 'vp-case-number', 'vp-status', 'vp-status-copy', 'vp-progress-text', 'vp-next-action', 'vp-next-summary', 'vp-case-detail', 'vp-current-stage', 'vp-submitted-at', 'vp-workflow-name', 'vp-gate-copy'].forEach(id => text(id, ''));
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
function formatBytes(value) { const bytes = Number(value); if (!Number.isFinite(bytes) || bytes < 0) return 'Size unavailable'; if (bytes < 1024) return `${bytes} B`; return `${(bytes / 1024 / 1024).toFixed(1)} MB`; }
function safeError(error) { return error?.status === 0 ? 'Could not reach HirrApp. Check your connection and try again.' : error?.message || 'Something went wrong. Try again.'; }
function safeStorageGet(key) { try { return localStorage.getItem(key); } catch { return null; } }
function safeStorageSet(key, value) { try { localStorage.setItem(key, value); } catch { /* Workspace remains usable for this page session. */ } }
