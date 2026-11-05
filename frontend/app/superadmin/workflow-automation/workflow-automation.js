/**
 * Workflow Automation & Emergency Controls UI Controller (Module 33)
 */
document.addEventListener('DOMContentLoaded', () => {
    let allWorkflows = [];
    let emergencyStatus = null;
    let pendingModalAction = null;

    // DOM Elements
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    // Metrics Elements
    const metricGlobalSwitch = document.getElementById('metricGlobalSwitch');
    const metricGlobalSub = document.getElementById('metricGlobalSub');
    const metricPublishedCount = document.getElementById('metricPublishedCount');
    const metricApprovalCount = document.getElementById('metricApprovalCount');
    const metricDisabledActionsCount = document.getElementById('metricDisabledActionsCount');
    const metricPausedCount = document.getElementById('metricPausedCount');
    const globalSwitchIndicator = document.getElementById('globalSwitchIndicator');
    const globalSwitchText = document.getElementById('globalSwitchText');
    const emergencyBanner = document.getElementById('emergencyBanner');
    const emergencyBannerReason = document.getElementById('emergencyBannerReason');

    // Tables
    const workflowTableBody = document.getElementById('workflowTableBody');
    const emergencyAuditTableBody = document.getElementById('emergencyAuditTableBody');
    const dryRunWorkflowSelect = document.getElementById('dryRunWorkflowSelect');
    const actionSwitchesContainer = document.getElementById('actionSwitchesContainer');

    // Modal Elements
    const confirmModal = document.getElementById('confirmModal');
    const modalTitle = document.getElementById('modalTitle');
    const modalMessage = document.getElementById('modalMessage');
    const modalReasonInput = document.getElementById('modalReasonInput');
    const btnModalCancel = document.getElementById('btnModalCancel');
    const btnModalConfirm = document.getElementById('btnModalConfirm');

    // Builder Form
    const workflowForm = document.getElementById('workflowForm');
    const workflowIdInput = document.getElementById('workflowId');
    const builderCardTitle = document.getElementById('builderCardTitle');
    const builderVersionBadge = document.getElementById('builderVersionBadge');

    // Tab Switching
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => p.classList.remove('active'));
            btn.classList.add('active');
            const target = btn.dataset.tab;
            const targetPane = document.getElementById(target);
            if (targetPane) targetPane.classList.add('active');

            if (target === 'tab-audit') {
                loadAuditLogs();
            } else if (target === 'tab-emergency') {
                loadEmergencyStatus();
            }
        });
    });

    // Quick Action Buttons
    document.getElementById('btnNewWorkflow').addEventListener('click', () => {
        resetBuilderForm();
        switchTab('tab-builder');
    });

    document.getElementById('btnQuickDryRun').addEventListener('click', () => {
        switchTab('tab-dryrun');
    });

    document.getElementById('btnRefreshWorkflows').addEventListener('click', loadWorkflows);
    document.getElementById('btnRefreshAudit').addEventListener('click', loadAuditLogs);
    document.getElementById('btnDeactivateGlobal').addEventListener('click', () => {
        promptEmergencyAction('GLOBAL', 'GLOBAL', false, 'Disengage Global Kill Switch', 'All automation and event handling will resume.');
    });

    // Filtering
    document.getElementById('filterWorkflowSearch').addEventListener('input', renderWorkflowTable);
    document.getElementById('filterWorkflowStatus').addEventListener('change', renderWorkflowTable);

    function switchTab(tabId) {
        const btn = document.querySelector(`.tab-btn[data-tab="${tabId}"]`);
        if (btn) btn.click();
    }

    // Load Emergency Status
    async function loadEmergencyStatus() {
        try {
            const res = await WorkflowAutomationApi.getEmergencyStatus();
            if (res.success && res.data) {
                emergencyStatus = res.data;
                renderEmergencyMetrics();
                renderEmergencyControls();
            }
        } catch (err) {
            console.error('Failed to load emergency status:', err);
        }
    }

    function renderEmergencyMetrics() {
        if (!emergencyStatus) return;

        const isGlobal = emergencyStatus.globalKillSwitchActive;
        metricGlobalSwitch.textContent = isGlobal ? 'ACTIVE' : 'DISENGAGED';
        metricGlobalSwitch.style.color = isGlobal ? '#DC2626' : '#059669';
        metricGlobalSub.textContent = isGlobal ? 'Halted by ' + (emergencyStatus.globalKillSwitchUpdatedBy || 'Admin') : 'Normal event processing';

        if (isGlobal) {
            globalSwitchIndicator.className = 'kill-switch-indicator indicator-danger';
            globalSwitchText.textContent = 'Kill Switch Active';
            emergencyBanner.style.display = 'flex';
            emergencyBannerReason.textContent = emergencyStatus.globalKillSwitchReason || 'Automation halted by administrative kill switch.';
            document.getElementById('toggleGlobalKillSwitch').checked = true;
            document.getElementById('globalToggleStatus').textContent = 'ACTIVE (Halting All Automations)';
            document.getElementById('globalToggleStatus').style.color = '#DC2626';
        } else {
            globalSwitchIndicator.className = 'kill-switch-indicator indicator-safe';
            globalSwitchText.textContent = 'Automation Operational';
            emergencyBanner.style.display = 'none';
            document.getElementById('toggleGlobalKillSwitch').checked = false;
            document.getElementById('globalToggleStatus').textContent = 'DISENGAGED (Operational)';
            document.getElementById('globalToggleStatus').style.color = '#059669';
        }

        const disabledCount = (emergencyStatus.disabledActionTypes || []).length;
        metricDisabledActionsCount.textContent = disabledCount;
        metricPausedCount.textContent = emergencyStatus.pausedWorkflowsCount || 0;
    }

    function renderEmergencyControls() {
        if (!emergencyStatus) return;

        const supportedActions = [
            'CREATE_NOTIFICATION',
            'SEND_EMAIL',
            'UPDATE_APPLICATION_STATUS',
            'ASSIGN_TASK',
            'REQUEST_RECOMMENDATION',
            'RECORD_GOVERNANCE_TASK',
            'SCHEDULE_INTERVIEW_REMINDER'
        ];

        const disabledSet = new Set(emergencyStatus.disabledActionTypes || []);
        actionSwitchesContainer.innerHTML = '';

        supportedActions.forEach(action => {
            const isDisabled = disabledSet.has(action);
            const item = document.createElement('div');
            item.className = `action-switch-item ${isDisabled ? 'disabled' : ''}`;
            item.innerHTML = `
                <div>
                    <div style="font-weight: 600; font-size: 0.9rem;">${action}</div>
                    <div style="font-size: 0.75rem; color: ${isDisabled ? '#DC2626' : '#64748B'};">
                        ${isDisabled ? 'DISABLED globally' : 'Active & Enabled'}
                    </div>
                </div>
                <label class="switch">
                    <input type="checkbox" data-action="${action}" ${isDisabled ? 'checked' : ''}>
                    <span class="slider round"></span>
                </label>
            `;

            const toggle = item.querySelector('input');
            toggle.addEventListener('change', (e) => {
                const targetState = e.target.checked;
                promptEmergencyAction(
                    'ACTION_TYPE',
                    action,
                    targetState,
                    targetState ? `Disable Action: ${action}` : `Enable Action: ${action}`,
                    targetState ? `Automations attempting ${action} will be BLOCKED.` : `Resumes normal execution for ${action}.`
                );
            });

            actionSwitchesContainer.appendChild(item);
        });
    }

    // Global Toggle Event
    document.getElementById('toggleGlobalKillSwitch').addEventListener('change', (e) => {
        const targetState = e.target.checked;
        promptEmergencyAction(
            'GLOBAL',
            'GLOBAL',
            targetState,
            targetState ? 'Engage Global Kill Switch' : 'Disengage Global Kill Switch',
            targetState ? 'Halts all event processing across the platform.' : 'Resumes event processing.'
        );
    });

    // Confirmation Modal Logic
    function promptEmergencyAction(controlType, targetId, active, title, message) {
        pendingModalAction = { controlType, targetId, active };
        modalTitle.textContent = title;
        modalMessage.textContent = message;
        modalReasonInput.value = '';
        confirmModal.style.display = 'flex';
    }

    btnModalCancel.addEventListener('click', () => {
        confirmModal.style.display = 'none';
        pendingModalAction = null;
        loadEmergencyStatus(); // Reset toggles to server state
    });

    btnModalConfirm.addEventListener('click', async () => {
        if (!pendingModalAction) return;
        const reason = modalReasonInput.value.trim();
        if (!reason) {
            alert('A justification reason is required for audited emergency interventions.');
            return;
        }

        try {
            const res = await WorkflowAutomationApi.updateEmergencyControl(
                pendingModalAction.controlType,
                pendingModalAction.targetId,
                pendingModalAction.active,
                reason
            );

            if (res.success) {
                confirmModal.style.display = 'none';
                pendingModalAction = null;
                await loadEmergencyStatus();
                await loadAuditLogs();
            } else {
                alert('Action failed: ' + (res.message || 'Unknown error'));
            }
        } catch (err) {
            alert('Failed to execute emergency action: ' + err.message);
        }
    });

    // Load Workflows
    async function loadWorkflows() {
        try {
            const res = await WorkflowAutomationApi.listWorkflows();
            if (res.success && Array.isArray(res.data)) {
                allWorkflows = res.data;
                updateWorkflowMetrics();
                renderWorkflowTable();
                populateDryRunWorkflowSelect();
            }
        } catch (err) {
            console.error('Failed to load workflows:', err);
            workflowTableBody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load workflows</td></tr>';
        }
    }

    function updateWorkflowMetrics() {
        const published = allWorkflows.filter(w => w.lifecycleStatus === 'PUBLISHED' || w.status === 'ACTIVE').length;
        const inApproval = allWorkflows.filter(w => w.lifecycleStatus === 'READY_FOR_APPROVAL').length;
        metricPublishedCount.textContent = published;
        metricApprovalCount.textContent = inApproval;
    }

    function renderWorkflowTable() {
        const search = document.getElementById('filterWorkflowSearch').value.toLowerCase();
        const statusFilter = document.getElementById('filterWorkflowStatus').value;

        const filtered = allWorkflows.filter(w => {
            const matchesSearch = !search ||
                (w.name && w.name.toLowerCase().includes(search)) ||
                (w.eventType && w.eventType.toLowerCase().includes(search));
            const status = w.lifecycleStatus || w.status || 'DRAFT';
            const matchesStatus = !statusFilter || status === statusFilter;
            return matchesSearch && matchesStatus;
        });

        if (filtered.length === 0) {
            workflowTableBody.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 24px;">No workflows found matching criteria.</td></tr>';
            return;
        }

        workflowTableBody.innerHTML = filtered.map(w => {
            const lifecycle = w.lifecycleStatus || w.status || 'DRAFT';
            let badgeClass = 'badge-secondary';
            if (lifecycle === 'PUBLISHED') badgeClass = 'badge-success';
            else if (lifecycle === 'APPROVED') badgeClass = 'badge-info';
            else if (lifecycle === 'READY_FOR_APPROVAL') badgeClass = 'badge-warning';
            else if (lifecycle === 'PAUSED') badgeClass = 'badge-danger';

            return `
                <tr>
                    <td>
                        <strong>${escapeHtml(w.name || 'Unnamed')}</strong>
                        <div style="font-size: 0.75rem; color: #64748B;">ID: ${w.id}</div>
                    </td>
                    <td><span class="badge badge-secondary">v${w.version || 1}</span></td>
                    <td><code>${w.eventType || '-'}</code></td>
                    <td><code>${w.actionType || '-'}</code></td>
                    <td>Pri: ${w.priority || 0}${w.delayMinutes ? ` / Delay: ${w.delayMinutes}m` : ''}</td>
                    <td><span class="badge ${badgeClass}">${lifecycle}</span></td>
                    <td>
                        <div style="display: flex; gap: 6px; flex-wrap: wrap;">
                            <button class="btn btn-sm btn-outline btn-dryrun-item" data-id="${w.id}">Dry-Run</button>
                            ${lifecycle === 'DRAFT' || lifecycle === 'VALIDATING' ?
                                `<button class="btn btn-sm btn-outline btn-submit-approval" data-id="${w.id}">Submit</button>` : ''}
                            ${lifecycle === 'READY_FOR_APPROVAL' ?
                                `<button class="btn btn-sm btn-primary btn-approve" data-id="${w.id}">Approve</button>` : ''}
                            ${lifecycle === 'APPROVED' ?
                                `<button class="btn btn-sm btn-primary btn-publish" data-id="${w.id}">Publish</button>` : ''}
                            ${lifecycle === 'PUBLISHED' ?
                                `<button class="btn btn-sm btn-outline btn-pause" data-id="${w.id}">Pause</button>` : ''}
                            ${lifecycle === 'PAUSED' ?
                                `<button class="btn btn-sm btn-outline btn-resume" data-id="${w.id}">Resume</button>` : ''}
                            <button class="btn btn-sm btn-outline btn-edit-workflow" data-id="${w.id}">Edit</button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Attach action handlers
        document.querySelectorAll('.btn-dryrun-item').forEach(btn => {
            btn.addEventListener('click', () => {
                dryRunWorkflowSelect.value = btn.dataset.id;
                dryRunWorkflowSelect.dispatchEvent(new Event('change'));
                switchTab('tab-dryrun');
            });
        });

        document.querySelectorAll('.btn-submit-approval').forEach(btn => {
            btn.addEventListener('click', () => handleLifecycleTransition(btn.dataset.id, 'READY_FOR_APPROVAL', 'Submitted via UI'));
        });

        document.querySelectorAll('.btn-approve').forEach(btn => {
            btn.addEventListener('click', () => handleLifecycleTransition(btn.dataset.id, 'APPROVED', 'Approved via Super Admin UI'));
        });

        document.querySelectorAll('.btn-publish').forEach(btn => {
            btn.addEventListener('click', () => handleLifecycleTransition(btn.dataset.id, 'PUBLISHED', 'Published via UI'));
        });

        document.querySelectorAll('.btn-pause').forEach(btn => {
            btn.addEventListener('click', () => handleLifecycleTransition(btn.dataset.id, 'PAUSED', 'Paused via UI'));
        });

        document.querySelectorAll('.btn-resume').forEach(btn => {
            btn.addEventListener('click', () => handleLifecycleTransition(btn.dataset.id, 'PUBLISHED', 'Resumed via UI'));
        });

        document.querySelectorAll('.btn-edit-workflow').forEach(btn => {
            btn.addEventListener('click', () => populateBuilderForEdit(btn.dataset.id));
        });
    }

    async function handleLifecycleTransition(id, targetStatus, notes) {
        try {
            const res = await WorkflowAutomationApi.transitionLifecycle(id, targetStatus, notes);
            if (res.success) {
                await loadWorkflows();
            } else {
                alert('Transition failed: ' + (res.message || 'Unknown error'));
            }
        } catch (err) {
            alert('Transition error: ' + err.message);
        }
    }

    // Populate Rule Builder
    function resetBuilderForm() {
        workflowForm.reset();
        workflowIdInput.value = '';
        builderCardTitle.textContent = 'Create Automation Rule';
        builderVersionBadge.style.display = 'none';
        document.getElementById('rulePriority').value = '100';
    }

    function populateBuilderForEdit(id) {
        const wf = allWorkflows.find(w => String(w.id) === String(id));
        if (!wf) return;

        workflowIdInput.value = wf.id;
        document.getElementById('ruleName').value = wf.name || '';
        document.getElementById('ruleDescription').value = wf.description || '';
        document.getElementById('rulePriority').value = wf.priority || 100;
        document.getElementById('ruleEventType').value = wf.eventType || '';
        document.getElementById('ruleActionType').value = wf.actionType || '';
        document.getElementById('ruleDelayMinutes').value = wf.delayMinutes || '';
        document.getElementById('ruleCompanyId').value = wf.companyId || '';
        document.getElementById('ruleConditions').value = wf.conditions || '';
        document.getElementById('ruleActionConfig').value = wf.actionConfig || '';

        builderCardTitle.textContent = `Edit Automation Rule #${wf.id}`;
        builderVersionBadge.style.display = 'inline-block';
        builderVersionBadge.textContent = `v${wf.version || 1} (${wf.lifecycleStatus || wf.status || 'DRAFT'})`;

        switchTab('tab-builder');
    }

    document.getElementById('btnResetBuilder').addEventListener('click', resetBuilderForm);

    workflowForm.addEventListener('submit', async (e) => {
        e.preventDefault();

        const payload = {
            name: document.getElementById('ruleName').value.trim(),
            description: document.getElementById('ruleDescription').value.trim(),
            priority: parseInt(document.getElementById('rulePriority').value, 10),
            eventType: document.getElementById('ruleEventType').value,
            actionType: document.getElementById('ruleActionType').value,
            conditions: document.getElementById('ruleConditions').value.trim() || '[]',
            actionConfig: document.getElementById('ruleActionConfig').value.trim() || '{}'
        };

        const delay = document.getElementById('ruleDelayMinutes').value;
        if (delay) payload.delayMinutes = parseInt(delay, 10);

        const compId = document.getElementById('ruleCompanyId').value;
        if (compId) payload.companyId = parseInt(compId, 10);

        const currentId = workflowIdInput.value;

        try {
            let res;
            if (currentId) {
                res = await WorkflowAutomationApi.updateWorkflow(currentId, payload);
            } else {
                res = await WorkflowAutomationApi.createWorkflow(payload);
            }

            if (res.success) {
                alert(`Workflow ${currentId ? 'updated (version bumped)' : 'created'} successfully.`);
                await loadWorkflows();
                switchTab('tab-workflows');
            } else {
                alert('Save failed: ' + (res.message || 'Check validation errors'));
            }
        } catch (err) {
            alert('Error saving workflow: ' + err.message);
        }
    });

    // Populate Dry Run Select
    function populateDryRunWorkflowSelect() {
        dryRunWorkflowSelect.innerHTML = '<option value="">-- Choose Existing Workflow --</option>';
        allWorkflows.forEach(wf => {
            const opt = document.createElement('option');
            opt.value = wf.id;
            opt.textContent = `#${wf.id} - ${wf.name} (${wf.eventType} -> ${wf.actionType})`;
            dryRunWorkflowSelect.appendChild(opt);
        });
    }

    dryRunWorkflowSelect.addEventListener('change', () => {
        const selectedId = dryRunWorkflowSelect.value;
        if (!selectedId) return;
        const wf = allWorkflows.find(w => String(w.id) === String(selectedId));
        if (wf && wf.eventType) {
            document.getElementById('dryRunEventType').value = wf.eventType;
        }
    });

    // Dry Run Simulation Execution
    document.getElementById('btnExecuteDryRun').addEventListener('click', async () => {
        const wfId = dryRunWorkflowSelect.value;
        const eventType = document.getElementById('dryRunEventType').value;
        const payloadStr = document.getElementById('dryRunPayload').value.trim();

        let eventPayload = {};
        try {
            eventPayload = JSON.parse(payloadStr);
        } catch (err) {
            alert('Payload must be valid JSON.');
            return;
        }

        const dryRunReq = {
            eventType: eventType,
            eventPayload: eventPayload
        };
        if (wfId) dryRunReq.workflowId = parseInt(wfId, 10);

        try {
            const res = await WorkflowAutomationApi.executeDryRun(dryRunReq);
            if (res.success && res.data) {
                renderDryRunResults(res.data);
            } else {
                alert('Dry run simulation failed: ' + (res.message || 'Unknown error'));
            }
        } catch (err) {
            alert('Dry run request failed: ' + err.message);
        }
    });

    function renderDryRunResults(result) {
        const container = document.getElementById('dryRunResultContainer');
        container.style.display = 'block';

        const matchedText = document.getElementById('dryRunMatchedText');
        const triggerMatch = document.getElementById('dryRunTriggerMatch');
        const conditionsMatch = document.getElementById('dryRunConditionsMatch');
        const outcomeCard = document.getElementById('dryRunOutcomeCard');

        const isMatch = result.overallStatus === 'MATCHED';
        matchedText.textContent = isMatch ? 'YES (Executable)' : `NO (${result.overallStatus || 'REJECTED'})`;
        matchedText.style.color = isMatch ? '#059669' : '#DC2626';

        triggerMatch.textContent = result.triggerMatched ? 'MATCHED' : 'EVENT TYPE MISMATCH';
        triggerMatch.style.color = result.triggerMatched ? '#059669' : '#DC2626';

        conditionsMatch.textContent = result.conditionsMatched ? 'ALL PASSED' : 'CONDITION FAILED';
        conditionsMatch.style.color = result.conditionsMatched ? '#059669' : '#DC2626';

        // Conditions Table
        const condTable = document.getElementById('dryRunConditionsTable');
        const details = result.conditionDetails || [];
        if (details.length === 0) {
            condTable.innerHTML = '<tr><td colspan="5" style="text-align: center;">No condition clauses configured (Trivially passed)</td></tr>';
        } else {
            condTable.innerHTML = details.map(d => `
                <tr>
                    <td><code>${escapeHtml(d.field || '-')}</code></td>
                    <td><strong>${escapeHtml(d.operator || '-')}</strong></td>
                    <td>${escapeHtml(String(d.targetValue || '-'))}</td>
                    <td>${escapeHtml(String(d.actualValue !== undefined ? d.actualValue : 'null'))}</td>
                    <td><span class="badge ${d.matched ? 'badge-success' : 'badge-danger'}">${d.matched ? 'PASSED' : 'FAILED'}</span></td>
                </tr>
            `).join('');
        }

        // Simulated Effects
        const effectsBox = document.getElementById('dryRunSimulatedEffects');
        const effects = {
            prohibitedSideEffectsPrevented: result.prohibitedSideEffectsPrevented,
            proposedAction: result.proposedAction,
            proposedActionPayload: result.proposedActionPayload,
            simulatedSideEffects: result.simulatedSideEffects,
            timestamp: result.evaluationTimestamp
        };
        effectsBox.textContent = JSON.stringify(effects, null, 2);
    }

    // Load Audit Logs
    async function loadAuditLogs() {
        try {
            const res = await WorkflowAutomationApi.getEmergencyAuditLogs();
            if (res.success && Array.isArray(res.data)) {
                if (res.data.length === 0) {
                    emergencyAuditTableBody.innerHTML = '<tr><td colspan="7" style="text-align: center; padding: 24px;">No emergency actions recorded.</td></tr>';
                    return;
                }
                emergencyAuditTableBody.innerHTML = res.data.map(log => `
                    <tr>
                        <td style="white-space: nowrap;">${log.timestamp || log.performedAt || '-'}</td>
                        <td><span class="badge badge-info">${log.controlType || '-'}</span></td>
                        <td><strong>${escapeHtml(log.action || '-')}</strong></td>
                        <td><code>${escapeHtml(log.targetIdentifier || log.targetId || 'ALL')}</code></td>
                        <td>${escapeHtml(log.performedBy || 'System')}</td>
                        <td>${escapeHtml(log.reason || '-')}</td>
                        <td><span style="font-family: monospace; font-size: 0.8rem;">${escapeHtml(log.ipAddress || 'internal')}</span></td>
                    </tr>
                `).join('');
            }
        } catch (err) {
            console.error('Failed to load audit logs:', err);
            emergencyAuditTableBody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #DC2626; padding: 24px;">Failed to load audit logs</td></tr>';
        }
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

    // Initial Load
    loadEmergencyStatus();
    loadWorkflows();
});

