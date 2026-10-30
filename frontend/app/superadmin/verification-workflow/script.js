/**
 * Super Admin Verification Workflow State Machine & Stage Configuration UI
 * Path: src/main/resources/static/app/superadmin/verification-workflow/script.js
 */

(function() {
    let allWorkflows = [];
    let currentWorkflow = null;
    let currentVersion = null;
    let editableStages = [];
    let isDraft = false;

    document.addEventListener('DOMContentLoaded', () => {
        if (window.SuperAdminSidebar) window.SuperAdminSidebar.render();
        if (window.SuperAdminTopbar) window.SuperAdminTopbar.render();
        initWorkflowPage();
    });

    async function initWorkflowPage() {
        try {
            await loadActiveWorkflowSummary();
            await loadAllWorkflows();
        } catch (err) {
            showAlert('Failed to initialize verification workflow engine: ' + err.message, 'error');
        }
    }

    async function loadActiveWorkflowSummary() {
        try {
            const activeWf = await WorkflowConfigApi.getActiveWorkflow();
            if (activeWf) {
                document.getElementById('active-wf-title').textContent = activeWf.name;
                document.getElementById('active-wf-version').textContent = `v${activeWf.versionNumber}`;
                document.getElementById('active-wf-desc').textContent = activeWf.description || 'Production verification workflow';
                document.getElementById('active-wf-stages-count').textContent = (activeWf.stages || []).length;
                document.getElementById('active-wf-published-at').textContent = activeWf.publishedAt ? new Date(activeWf.publishedAt).toLocaleDateString() : 'N/A';
                document.getElementById('active-wf-published-by').textContent = activeWf.publishedBy || 'System';
            }
        } catch (e) {
            document.getElementById('active-wf-title').textContent = 'Default Enterprise Flow';
            document.getElementById('active-wf-version').textContent = 'v1';
        }
    }

    async function loadAllWorkflows(targetWorkflowId, targetVersionNumber) {
        try {
            allWorkflows = await WorkflowConfigApi.getAllWorkflows();
            const wfSelect = document.getElementById('workflow-select');
            wfSelect.innerHTML = '';

            if (!allWorkflows || allWorkflows.length === 0) {
                wfSelect.innerHTML = '<option value="">No workflows defined</option>';
                return;
            }

            allWorkflows.forEach(wf => {
                const opt = document.createElement('option');
                opt.value = wf.id;
                opt.textContent = `${wf.name} (${wf.code})`;
                wfSelect.appendChild(opt);
            });

            const selectedId = targetWorkflowId || allWorkflows[0].id;
            wfSelect.value = selectedId;
            await onWorkflowSelected(selectedId, targetVersionNumber);
        } catch (e) {
            showAlert('Could not load workflows: ' + e.message, 'error');
        }
    }

    window.onWorkflowSelected = async function(workflowId, targetVersionNumber) {
        if (!workflowId) return;
        currentWorkflow = allWorkflows.find(w => w.id == workflowId) || allWorkflows[0];
        
        // Populate version selector
        const verSelect = document.getElementById('version-select');
        verSelect.innerHTML = '';

        const versions = currentWorkflow.versions || [];
        if (versions.length === 0) {
            verSelect.innerHTML = '<option value="">No versions</option>';
            return;
        }

        // Sort descending by version number
        versions.sort((a, b) => b.versionNumber - a.versionNumber);

        versions.forEach(v => {
            const opt = document.createElement('option');
            opt.value = v.versionNumber;
            opt.textContent = `v${v.versionNumber} — ${v.status} ${v.isCurrentActive ? '(Active)' : ''}`;
            verSelect.appendChild(opt);
        });

        const verToSelect = targetVersionNumber || versions[0].versionNumber;
        verSelect.value = verToSelect;
        await onVersionSelected(verToSelect);
    };

    window.onVersionSelected = async function(versionNumber) {
        if (!versionNumber || !currentWorkflow) return;
        
        try {
            // Load full workflow version with stages
            const wfDto = await WorkflowConfigApi.getWorkflowById(currentWorkflow.id, versionNumber);
            currentVersion = wfDto;
            editableStages = JSON.parse(JSON.stringify(wfDto.stages || []));
            editableStages.sort((a, b) => (a.displayOrder || 0) - (b.displayOrder || 0));

            isDraft = (wfDto.status === 'DRAFT');

            // Update status badge
            const badge = document.getElementById('version-status-badge');
            badge.textContent = wfDto.status;
            badge.className = `wf-badge ${isDraft ? 'wf-badge-draft' : (wfDto.isCurrentActive ? 'wf-badge-active' : 'wf-badge-archived')}`;

            // Update UI toolbar controls
            document.getElementById('btn-add-stage').disabled = !isDraft;
            document.getElementById('btn-save-stages').disabled = !isDraft;
            document.getElementById('btn-publish-version').disabled = !isDraft;
            document.getElementById('published-notice').style.display = isDraft ? 'none' : 'flex';

            renderPipeline();
            runIntegrityCheck(editableStages);
        } catch (e) {
            showAlert('Failed to load workflow version: ' + e.message, 'error');
        }
    };

    function renderPipeline() {
        const container = document.getElementById('stages-pipeline-container');
        if (!editableStages || editableStages.length === 0) {
            container.innerHTML = `
                <div class="wf-pipeline-loading">
                    <p>No verification stages configured for this version.</p>
                    ${isDraft ? '<button class="wf-btn wf-btn-primary" onclick="openAddStageModal()">Add First Stage</button>' : ''}
                </div>
            `;
            return;
        }

        let html = '';
        editableStages.forEach((stage, idx) => {
            const isFirst = (idx === 0);
            const isLast = (idx === editableStages.length - 1);

            const prereqs = stage.prerequisiteStageKeys || [];
            const prereqsDisplay = prereqs.length > 0
                ? prereqs.map(p => `<span class="wf-spec-pill">${escapeHtml(p)}</span>`).join(' ')
                : `<span class="wf-spec-pill none">None (Root Stage)</span>`;

            const reqFields = stage.requiredFields || [];
            const reqFieldsDisplay = reqFields.length > 0
                ? reqFields.map(f => `<span class="wf-spec-pill">${escapeHtml(f)}</span>`).join(' ')
                : `<span class="wf-spec-pill none">Standard Verification</span>`;

            const reqDocs = stage.requiredEvidenceTypes || [];
            const reqDocsDisplay = reqDocs.length > 0
                ? reqDocs.map(d => `<span class="wf-spec-pill">${escapeHtml(d)}</span>`).join(' ')
                : `<span class="wf-spec-pill none">None</span>`;

            html += `
                <div class="wf-stage-card" data-stage-index="${idx}">
                    <div class="wf-stage-order-badge">
                        <span>${stage.displayOrder || (idx + 1)}</span>
                        <span class="wf-stage-order-label">Stage</span>
                    </div>

                    <div class="wf-stage-content">
                        <div class="wf-stage-title-row">
                            <h4 class="wf-stage-title">${escapeHtml(stage.stageName)}</h4>
                            <span class="wf-stage-key-code">${escapeHtml(stage.stageKey)}</span>
                            <span class="wf-badge ${stage.isMandatory ? 'wf-badge-mandatory' : 'wf-badge-optional'}">
                                ${stage.isMandatory ? 'Mandatory' : 'Optional'}
                            </span>
                            <span class="wf-badge wf-badge-info">
                                Policy: ${escapeHtml(stage.applicabilityCondition || 'DEFAULT')}
                            </span>
                        </div>

                        <p class="wf-stage-description">${escapeHtml(stage.description || 'No description provided.')}</p>

                        <div class="wf-stage-spec-row">
                            <div class="wf-spec-group">
                                <span class="wf-spec-label">Prerequisites:</span>
                                ${prereqsDisplay}
                            </div>
                        </div>

                        <div class="wf-stage-spec-row">
                            <div class="wf-spec-group">
                                <span class="wf-spec-label">Required Data:</span>
                                ${reqFieldsDisplay}
                            </div>
                            <div class="wf-spec-group">
                                <span class="wf-spec-label">Evidence:</span>
                                ${reqDocsDisplay}
                            </div>
                        </div>
                    </div>

                    <div class="wf-stage-actions">
                        ${isDraft ? `
                            <button class="wf-btn-icon" title="Move Up" onclick="moveStageUp(${idx})" ${isFirst ? 'disabled' : ''}>
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="18 15 12 9 6 15"/></svg>
                            </button>
                            <button class="wf-btn-icon" title="Move Down" onclick="moveStageDown(${idx})" ${isLast ? 'disabled' : ''}>
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                            </button>
                            <button class="wf-btn-icon" title="Edit Stage" onclick="openEditStageModal(${idx})">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>
                            </button>
                            <button class="wf-btn-icon" title="Delete Stage" onclick="deleteStage(${idx})">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            </button>
                        ` : `
                            <span class="wf-badge wf-badge-archived" style="font-size:0.7rem;">Locked</span>
                        `}
                    </div>
                </div>
            `;
        });

        container.innerHTML = html;
    }

    async function runIntegrityCheck(stages) {
        try {
            const result = await WorkflowConfigApi.validateStageDefinitions(stages);
            const dot = document.getElementById('integrity-status-dot');
            const cycleEl = document.getElementById('graph-cycle-status');
            const prereqEl = document.getElementById('graph-prereq-status');

            if (result.valid) {
                dot.className = 'wf-indicator-dot valid';
                cycleEl.textContent = '0 Cycles (Acyclic)';
                cycleEl.className = 'wf-stat-value text-success';
                prereqEl.textContent = 'All Valid';
                prereqEl.className = 'wf-stat-value text-success';
            } else {
                dot.className = 'wf-indicator-dot invalid';
                cycleEl.textContent = result.errors.length + ' Errors';
                cycleEl.className = 'wf-stat-value text-danger';
                prereqEl.textContent = 'Issues Found';
                prereqEl.className = 'wf-stat-value text-danger';
            }
        } catch (e) {
            // Non-blocking fallback
        }
    }

    // Reordering
    window.moveStageUp = function(idx) {
        if (!isDraft || idx <= 0) return;
        const temp = editableStages[idx - 1];
        editableStages[idx - 1] = editableStages[idx];
        editableStages[idx] = temp;
        recalculateOrders();
        renderPipeline();
        runIntegrityCheck(editableStages);
    };

    window.moveStageDown = function(idx) {
        if (!isDraft || idx >= editableStages.length - 1) return;
        const temp = editableStages[idx + 1];
        editableStages[idx + 1] = editableStages[idx];
        editableStages[idx] = temp;
        recalculateOrders();
        renderPipeline();
        runIntegrityCheck(editableStages);
    };

    function recalculateOrders() {
        editableStages.forEach((s, i) => {
            s.displayOrder = i + 1;
        });
    }

    window.deleteStage = function(idx) {
        if (!isDraft) return;
        if (editableStages.length <= 1) {
            showAlert('A workflow must contain at least one stage.', 'error');
            return;
        }
        const stage = editableStages[idx];
        if (!confirm(`Are you sure you want to remove stage "${stage.stageName}"?`)) return;

        editableStages.splice(idx, 1);
        recalculateOrders();
        renderPipeline();
        runIntegrityCheck(editableStages);
    };

    // Save Stages
    window.saveStageChanges = async function() {
        if (!isDraft || !currentVersion) return;
        try {
            showAlert('Saving stage definitions...', 'info');
            const updated = await WorkflowConfigApi.updateVersionStages(currentVersion.versionId, editableStages);
            editableStages = updated.stages || [];
            editableStages.sort((a, b) => a.displayOrder - b.displayOrder);
            renderPipeline();
            runIntegrityCheck(editableStages);
            showAlert('Draft stages saved successfully!', 'success');
        } catch (e) {
            showAlert('Failed to save stage changes: ' + e.message, 'error');
        }
    };

    // Stage Edit Modal
    window.openAddStageModal = function() {
        if (!isDraft) return;
        document.getElementById('edit-stage-index').value = '-1';
        document.getElementById('stage-modal-title').textContent = 'Add Verification Stage';
        document.getElementById('stage-name-input').value = '';
        document.getElementById('stage-key-input').value = '';
        document.getElementById('stage-key-input').readOnly = false;
        document.getElementById('stage-type-select').value = 'COMPANY_IDENTITY';
        document.getElementById('stage-order-input').value = editableStages.length + 1;
        document.getElementById('stage-desc-input').value = '';
        document.getElementById('stage-mandatory-check').checked = true;
        document.getElementById('stage-applicability-select').value = 'DEFAULT';
        document.getElementById('stage-req-fields-input').value = '';
        document.getElementById('stage-req-evidence-input').value = '';

        populatePrereqCheckboxes('');
        document.getElementById('stage-modal').style.display = 'flex';
    };

    window.openEditStageModal = function(idx) {
        if (!isDraft) return;
        const stage = editableStages[idx];
        document.getElementById('edit-stage-index').value = idx;
        document.getElementById('stage-modal-title').textContent = `Edit Stage: ${stage.stageName}`;
        document.getElementById('stage-name-input').value = stage.stageName || '';
        document.getElementById('stage-key-input').value = stage.stageKey || '';
        document.getElementById('stage-key-input').readOnly = true;
        document.getElementById('stage-type-select').value = stage.stageType || 'COMPANY_IDENTITY';
        document.getElementById('stage-order-input').value = stage.displayOrder || (idx + 1);
        document.getElementById('stage-desc-input').value = stage.description || '';
        document.getElementById('stage-mandatory-check').checked = !!stage.isMandatory;
        document.getElementById('stage-applicability-select').value = stage.applicabilityCondition || 'DEFAULT';
        document.getElementById('stage-req-fields-input').value = (stage.requiredFields || []).join(', ');
        document.getElementById('stage-req-evidence-input').value = (stage.requiredEvidenceTypes || []).join(', ');

        populatePrereqCheckboxes(stage.stageKey, stage.prerequisiteStageKeys || []);
        document.getElementById('stage-modal').style.display = 'flex';
    };

    function populatePrereqCheckboxes(currentKey, selectedKeys = []) {
        const container = document.getElementById('prerequisites-checklist');
        container.innerHTML = '';

        const candidateStages = editableStages.filter(s => s.stageKey !== currentKey);
        if (candidateStages.length === 0) {
            container.innerHTML = '<span style="color:#94A3B8; font-size:0.8rem;">No other stages available.</span>';
            return;
        }

        candidateStages.forEach(s => {
            const isChecked = selectedKeys.includes(s.stageKey);
            const label = document.createElement('label');
            label.className = 'wf-checkbox-label';
            label.innerHTML = `
                <input type="checkbox" name="stage-prereq" value="${escapeHtml(s.stageKey)}" ${isChecked ? 'checked' : ''}>
                <span>${escapeHtml(s.stageName)} (${escapeHtml(s.stageKey)})</span>
            `;
            container.appendChild(label);
        });
    }

    window.closeStageModal = function() {
        document.getElementById('stage-modal').style.display = 'none';
    };

    window.saveStageModalData = function() {
        const idx = parseInt(document.getElementById('edit-stage-index').value, 10);
        const name = document.getElementById('stage-name-input').value.trim();
        const key = document.getElementById('stage-key-input').value.trim().toUpperCase();
        const type = document.getElementById('stage-type-select').value;
        const order = parseInt(document.getElementById('stage-order-input').value, 10) || 1;
        const desc = document.getElementById('stage-desc-input').value.trim();
        const isMandatory = document.getElementById('stage-mandatory-check').checked;
        const applicability = document.getElementById('stage-applicability-select').value;

        if (!name || !key) {
            alert('Stage Name and Stage Key are required.');
            return;
        }

        // Collect prerequisites
        const prereqCheckboxes = document.querySelectorAll('input[name="stage-prereq"]:checked');
        const prereqKeys = Array.from(prereqCheckboxes).map(cb => cb.value);

        // Required fields
        const reqFieldsStr = document.getElementById('stage-req-fields-input').value;
        const reqFields = reqFieldsStr.split(',').map(s => s.trim()).filter(Boolean);

        // Evidence
        const reqEvidenceStr = document.getElementById('stage-req-evidence-input').value;
        const reqEvidence = reqEvidenceStr.split(',').map(s => s.trim().toUpperCase()).filter(Boolean);

        const stageData = {
            stageName: name,
            stageKey: key,
            stageType: type,
            displayOrder: order,
            description: desc,
            isMandatory: isMandatory,
            applicabilityCondition: applicability,
            prerequisiteStageKeys: prereqKeys,
            requiredFields: reqFields,
            requiredEvidenceTypes: reqEvidence
        };

        if (idx >= 0) {
            editableStages[idx] = stageData;
        } else {
            // Check key uniqueness
            if (editableStages.some(s => s.stageKey === key)) {
                alert(`Stage key "${key}" already exists in this workflow!`);
                return;
            }
            editableStages.push(stageData);
        }

        editableStages.sort((a, b) => a.displayOrder - b.displayOrder);
        recalculateOrders();
        renderPipeline();
        runIntegrityCheck(editableStages);
        closeStageModal();
    };

    // Validation
    window.validateCurrentWorkflow = async function() {
        if (!currentVersion) return;
        try {
            const res = isDraft
                ? await WorkflowConfigApi.validateStageDefinitions(editableStages)
                : await WorkflowConfigApi.validateWorkflow(currentVersion.versionId);

            const content = document.getElementById('validation-modal-content');
            let html = `
                <div class="wf-alert-banner ${res.valid ? 'success' : 'error'}" style="margin-bottom:1rem;">
                    ${res.valid ? '<strong>Configuration Valid!</strong> All dependency constraints, prerequisites, and DAG graph rules are satisfied.' : '<strong>Configuration Errors Detected:</strong> Please address the rule violations below.'}
                </div>
            `;

            if (res.errors && res.errors.length > 0) {
                html += `
                    <h4 style="color:#DC2626; margin:0.75rem 0 0.5rem 0; font-size:0.9rem;">Errors:</h4>
                    <ul style="color:#991B1B; font-size:0.85rem; padding-left:1.25rem;">
                        ${res.errors.map(e => `<li>${escapeHtml(e)}</li>`).join('')}
                    </ul>
                `;
            }

            if (res.warnings && res.warnings.length > 0) {
                html += `
                    <h4 style="color:#D97706; margin:0.75rem 0 0.5rem 0; font-size:0.9rem;">Warnings:</h4>
                    <ul style="color:#92400E; font-size:0.85rem; padding-left:1.25rem;">
                        ${res.warnings.map(w => `<li>${escapeHtml(w)}</li>`).join('')}
                    </ul>
                `;
            }

            content.innerHTML = html;
            document.getElementById('validation-modal').style.display = 'flex';
        } catch (e) {
            showAlert('Validation error: ' + e.message, 'error');
        }
    };

    window.closeValidationModal = function() {
        document.getElementById('validation-modal').style.display = 'none';
    };

    // Publish Version
    window.openPublishModal = async function() {
        if (!isDraft || !currentVersion) return;
        // Run preliminary validation
        const val = await WorkflowConfigApi.validateStageDefinitions(editableStages);
        if (!val.valid) {
            alert('Cannot publish workflow with validation errors:\n\n' + val.errors.join('\n'));
            return;
        }

        document.getElementById('publish-summary-input').value = '';
        document.getElementById('publish-modal').style.display = 'flex';
    };

    window.closePublishModal = function() {
        document.getElementById('publish-modal').style.display = 'none';
    };

    window.submitPublishWorkflow = async function() {
        if (!currentVersion) return;
        const summary = document.getElementById('publish-summary-input').value.trim();
        if (!summary) {
            alert('Please provide a change summary for audit logging.');
            return;
        }

        try {
            showAlert('Publishing workflow version...', 'info');
            // First save any local stage edits
            await WorkflowConfigApi.updateVersionStages(currentVersion.versionId, editableStages);
            // Publish
            const published = await WorkflowConfigApi.publishWorkflowVersion(currentVersion.versionId, { changeSummary: summary });
            closePublishModal();
            showAlert(`Workflow version v${published.versionNumber} successfully published and activated!`, 'success');
            await loadActiveWorkflowSummary();
            await loadAllWorkflows(currentWorkflow.id, published.versionNumber);
        } catch (e) {
            showAlert('Failed to publish version: ' + e.message, 'error');
        }
    };

    // Fork New Draft Version
    window.openNewVersionModal = function() {
        if (!currentWorkflow) return;
        document.getElementById('fork-summary-input').value = '';
        document.getElementById('fork-modal').style.display = 'flex';
    };

    window.closeNewVersionModal = function() {
        document.getElementById('fork-modal').style.display = 'none';
    };

    window.submitCreateNewVersionDraft = async function() {
        if (!currentWorkflow) return;
        const summary = document.getElementById('fork-summary-input').value.trim() || 'New draft version';
        try {
            showAlert('Creating draft version...', 'info');
            const newDraft = await WorkflowConfigApi.createNewVersionDraft(currentWorkflow.id, summary);
            closeNewVersionModal();
            showAlert(`Created new draft version v${newDraft.versionNumber}`, 'success');
            await loadAllWorkflows(currentWorkflow.id, newDraft.versionNumber);
        } catch (e) {
            showAlert('Failed to fork version: ' + e.message, 'error');
        }
    };

    // Create New Workflow Draft
    window.openCreateDraftModal = function() {
        document.getElementById('new-wf-code').value = '';
        document.getElementById('new-wf-name').value = '';
        document.getElementById('new-wf-desc').value = '';
        document.getElementById('create-draft-modal').style.display = 'flex';
    };

    window.closeCreateDraftModal = function() {
        document.getElementById('create-draft-modal').style.display = 'none';
    };

    window.submitCreateWorkflowDraft = async function() {
        const code = document.getElementById('new-wf-code').value.trim().toUpperCase();
        const name = document.getElementById('new-wf-name').value.trim();
        const desc = document.getElementById('new-wf-desc').value.trim();

        if (!code || !name) {
            alert('Workflow Code and Name are required.');
            return;
        }

        try {
            showAlert('Creating workflow definition...', 'info');
            const res = await WorkflowConfigApi.createWorkflowDraft({
                code: code,
                name: name,
                description: desc,
                stages: editableStages // seed with current template stages
            });
            closeCreateDraftModal();
            showAlert(`Workflow "${res.name}" created!`, 'success');
            await loadAllWorkflows(res.id);
        } catch (e) {
            showAlert('Failed to create workflow: ' + e.message, 'error');
        }
    };

    // Preview / Policy Simulation
    window.openPreviewModal = function() {
        document.getElementById('preview-modal').style.display = 'flex';
        runPreviewSimulation();
    };

    window.closePreviewModal = function() {
        document.getElementById('preview-modal').style.display = 'none';
    };

    window.runPreviewSimulation = async function() {
        const companyType = document.getElementById('sim-company-type').value;
        const regType = document.getElementById('sim-reg-type').value;
        const jurisdiction = document.getElementById('sim-jurisdiction').value;
        const container = document.getElementById('sim-results-container');

        container.innerHTML = '<div class="sa-spinner" style="margin:20px auto;"></div>';

        try {
            const preview = await WorkflowConfigApi.previewWorkflow(companyType, jurisdiction, regType);
            const stages = preview.stages || [];

            let html = `
                <div style="margin-bottom:12px; font-size:0.85rem; color:#475569;">
                    Evaluated <strong>${stages.length}</strong> stages under policy <strong>${escapeHtml(preview.code)} (v${preview.versionNumber})</strong>:
                </div>
            `;

            stages.forEach(s => {
                const isApplicable = (s.applicabilityCondition !== 'GST_REGISTERED' || regType === 'GST_REGISTERED');
                html += `
                    <div class="wf-sim-stage-card ${isApplicable ? 'applicable' : 'exempted'}">
                        <div>
                            <div style="font-weight:700; color:#0F172A; font-size:0.9rem;">
                                Stage ${s.displayOrder}: ${escapeHtml(s.stageName)}
                            </div>
                            <div style="font-size:0.75rem; color:#64748B; margin-top:2px;">
                                Key: <code>${escapeHtml(s.stageKey)}</code> • Policy: <code>${escapeHtml(s.applicabilityCondition || 'DEFAULT')}</code>
                            </div>
                        </div>
                        <div>
                            <span class="wf-badge ${isApplicable ? 'wf-badge-active' : 'wf-badge-archived'}">
                                ${isApplicable ? 'APPLICABLE' : 'EXEMPTED / NOT APPLICABLE'}
                            </span>
                        </div>
                    </div>
                `;
            });

            container.innerHTML = html;
        } catch (e) {
            container.innerHTML = `<div class="wf-alert-banner error">Simulation error: ${escapeHtml(e.message)}</div>`;
        }
    };

    function showAlert(msg, type = 'info') {
        const box = document.getElementById('wf-alert-box');
        box.textContent = msg;
        box.className = `wf-alert-banner ${type}`;
        box.style.display = 'flex';
        setTimeout(() => {
            if (box.textContent === msg) box.style.display = 'none';
        }, 5000);
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
})();
