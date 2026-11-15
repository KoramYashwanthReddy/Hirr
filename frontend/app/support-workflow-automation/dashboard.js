// frontend/app/support-workflow-automation/dashboard.js
// Enterprise UI logic for HirrApp Modules 91 & 139 - Support Automation Rules, Event-Driven Workflows & Intelligent Escalation

import { WorkflowAutomationApi } from './dashboard.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initFilters();
    loadAllData();
});

function initTabs() {
    const tabBtns = document.querySelectorAll('.aut-tabs .aut-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.aut-tab-view').forEach(v => v.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.dataset.tab;
            const targetView = document.getElementById(targetId);
            if (targetView) targetView.classList.add('active');
        });
    });
}

function initModals() {
    const btnCreateRule = document.getElementById('btnCreateRule');
    if (btnCreateRule) {
        btnCreateRule.addEventListener('click', () => openModal('modalCreateRule'));
    }

    const btnNewDryRun = document.getElementById('btnNewDryRun');
    if (btnNewDryRun) {
        btnNewDryRun.addEventListener('click', () => {
            document.querySelector('[data-tab="tabDryRun"]')?.click();
        });
    }

    document.querySelectorAll('.aut-modal-close, [data-close]').forEach(elem => {
        elem.addEventListener('click', () => {
            const modalId = elem.dataset.close || elem.closest('.aut-modal-overlay')?.id;
            if (modalId) closeModal(modalId);
        });
    });

    const formCreateRule = document.getElementById('formCreateRule');
    if (formCreateRule) {
        formCreateRule.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const conditionsObj = JSON.parse(document.getElementById('ruleConditions').value);
                const actionsArr = JSON.parse(document.getElementById('ruleActions').value);

                const payload = {
                    name: document.getElementById('ruleName').value.trim(),
                    businessPurpose: document.getElementById('rulePurpose').value.trim(),
                    triggerType: document.getElementById('ruleTrigger').value,
                    priority: Number(document.getElementById('rulePriority').value),
                    conflictPolicy: document.getElementById('ruleConflictPolicy').value,
                    conditions: conditionsObj,
                    actions: actionsArr
                };

                await WorkflowAutomationApi.createDraft(payload);
                closeModal('modalCreateRule');
                formCreateRule.reset();
                loadRules();
                loadDashboardData();
            } catch (err) {
                alert(`Error creating rule: ${err.message}`);
            }
        });
    }

    const btnExecuteDryRun = document.getElementById('btnExecuteDryRun');
    if (btnExecuteDryRun) {
        btnExecuteDryRun.addEventListener('click', async () => {
            const ruleId = document.getElementById('dryRunRuleId').value;
            const targetRef = document.getElementById('dryRunTicketRef').value.trim();

            if (!ruleId || !targetRef) {
                alert('Please select a rule and enter a target ticket reference.');
                return;
            }

            try {
                const res = await WorkflowAutomationApi.dryRun(ruleId, {
                    targetEntityReference: targetRef,
                    executionMode: 'DRY_RUN'
                });

                const container = document.getElementById('dryRunResultsContainer');
                const output = document.getElementById('dryRunOutput');
                if (container && output) {
                    container.style.display = 'block';
                    output.textContent = JSON.stringify(res, null, 2);
                }
                loadDashboardData();
            } catch (err) {
                alert(`Dry-run evaluation failed: ${err.message}`);
            }
        });
    }

    const btnIngestEvent = document.getElementById('btnIngestEvent');
    if (btnIngestEvent) {
        btnIngestEvent.addEventListener('click', async () => {
            const triggerType = document.getElementById('eventTriggerType')?.value;
            const targetEntityReference = document.getElementById('eventTargetRef')?.value.trim();
            const eventId = document.getElementById('eventUniqueId')?.value.trim();

            if (!triggerType || !targetEntityReference) {
                alert('Please provide an event trigger type and target ticket reference.');
                return;
            }

            try {
                const results = await WorkflowAutomationApi.ingestEvent({
                    triggerType,
                    targetEntityReference,
                    eventId: eventId || `EVT-${Date.now()}`
                });
                alert(`Event processed across ${results.length} matching rule(s).`);
                loadExecutions();
                loadEscalationRecords();
                loadDashboardData();
            } catch (err) {
                alert(`Event dispatch failed: ${err.message}`);
            }
        });
    }
}

function openModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.add('active');
}

function closeModal(id) {
    const modal = document.getElementById(id);
    if (modal) modal.classList.remove('active');
}

function initFilters() {
    const btnApply = document.getElementById('btnApplyFilters');
    if (btnApply) {
        btnApply.addEventListener('click', () => loadAllData());
    }

    const btnReset = document.getElementById('btnResetFilters');
    if (btnReset) {
        btnReset.addEventListener('click', () => {
            document.getElementById('filterCompanyId').value = '';
            document.getElementById('filterTrigger').value = '';
            document.getElementById('filterStatus').value = '';
            loadAllData();
        });
    }

    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => loadAllData());
    }
}

function getFilterParams() {
    const companyId = document.getElementById('filterCompanyId')?.value.trim();
    const trigger = document.getElementById('filterTrigger')?.value;
    const status = document.getElementById('filterStatus')?.value;
    const params = {};
    if (companyId && companyId.toUpperCase() !== 'ALL') params.companyId = companyId;
    if (trigger) params.triggerType = trigger;
    if (status) params.status = status;
    return params;
}

export async function loadAllData() {
    await Promise.allSettled([
        loadDashboardData(),
        loadRules(),
        loadExecutions(),
        loadEscalationRecords(),
        loadMetadata()
    ]);
}

export async function loadDashboardData() {
    try {
        const filters = getFilterParams();
        const data = await WorkflowAutomationApi.getDashboard(filters);
        if (!data) return;

        setText('kpiActiveRules', data.publishedRulesCount ?? 0);
        setText('kpiDraftRules', data.draftRulesCount ?? 0);
        setText('kpiTotalExecs', data.totalExecutionsCount ?? 0);
        setText('kpiSuccessfulExecs', data.successfulExecutionsCount ?? 0);
        setText('kpiFailedExecs', data.failedExecutionsCount ?? 0);
        setText('kpiRetryPendingExecs', data.retryPendingExecutionsCount ?? 0);
        setText('kpiDryRuns', data.dryRunsCount ?? 0);
        setText('kpiPausedRules', data.pausedRulesCount ?? 0);
        setText('kpiRecentEscalations', data.recentEscalationsCount ?? 0);
    } catch (err) {
        console.error('Failed to load automation dashboard:', err);
    }
}

export async function loadRules() {
    const tbody = document.getElementById('tbodyRules');
    const selectDryRun = document.getElementById('dryRunRuleId');
    if (!tbody) return;

    try {
        const filters = getFilterParams();
        const res = await WorkflowAutomationApi.searchRules(filters);
        const rules = res?.content || (Array.isArray(res) ? res : []);

        if (selectDryRun) {
            selectDryRun.innerHTML = '<option value="">Choose a rule...</option>' +
                rules.map(r => `<option value="${escapeHtml(r.ruleId)}">${escapeHtml(r.name)} (${escapeHtml(r.ruleId)}) - v${r.currentVersion}</option>`).join('');
        }

        if (rules.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--aut-text-muted);">No automation rules matching criteria</td></tr>';
            return;
        }

        tbody.innerHTML = rules.map(r => {
            const statusClass = getStatusBadgeClass(r.status);
            const actionBtns = [];

            if (r.status === 'DRAFT' || r.status === 'VALIDATED') {
                actionBtns.push(`<button class="aut-btn aut-btn-sm" onclick="window.validateRule('${escapeHtml(r.ruleId)}')">Validate</button>`);
                actionBtns.push(`<button class="aut-btn aut-btn-sm aut-btn-primary" onclick="window.publishRule('${escapeHtml(r.ruleId)}')">Publish</button>`);
            } else if (r.status === 'PUBLISHED') {
                actionBtns.push(`<button class="aut-btn aut-btn-sm" onclick="window.pauseRule('${escapeHtml(r.ruleId)}')">Pause</button>`);
                actionBtns.push(`<button class="aut-btn aut-btn-sm aut-btn-primary" onclick="window.executeRuleDialog('${escapeHtml(r.ruleId)}')">Execute</button>`);
            } else if (r.status === 'PAUSED') {
                actionBtns.push(`<button class="aut-btn aut-btn-sm aut-btn-primary" onclick="window.resumeRule('${escapeHtml(r.ruleId)}')">Resume</button>`);
                actionBtns.push(`<button class="aut-btn aut-btn-sm" style="color: var(--aut-accent-red);" onclick="window.retireRule('${escapeHtml(r.ruleId)}')">Retire</button>`);
            }
            actionBtns.push(`<button class="aut-btn aut-btn-sm" onclick="window.cloneRule('${escapeHtml(r.ruleId)}')">Clone</button>`);

            return `
                <tr>
                    <td><strong>${escapeHtml(r.ruleId)}</strong></td>
                    <td>
                        <div style="font-weight: 600;">${escapeHtml(r.name)}</div>
                        <div style="font-size: 11px; color: var(--aut-text-muted);">${escapeHtml(r.businessPurpose || '')}</div>
                    </td>
                    <td><span class="aut-badge aut-badge-blue">${escapeHtml(r.triggerType)}</span></td>
                    <td><strong>${r.priority}</strong></td>
                    <td><span style="font-size: 11px;">${escapeHtml(r.conflictPolicy)}</span></td>
                    <td>v${r.currentVersion}</td>
                    <td><span class="aut-badge ${statusClass}">${escapeHtml(r.status)}</span></td>
                    <td>
                        <div style="display: flex; gap: 4px; flex-wrap: wrap;">
                            ${actionBtns.join('')}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--aut-accent-red);">Failed to load rules: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadExecutions() {
    const tbody = document.getElementById('tbodyExecutions');
    if (!tbody) return;
    try {
        const res = await WorkflowAutomationApi.searchExecutions();
        const execs = res?.content || (Array.isArray(res) ? res : []);

        if (execs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--aut-text-muted);">No executions recorded</td></tr>';
            return;
        }

        tbody.innerHTML = execs.map(e => {
            const outcomeClass = e.overallOutcome === 'COMPLETED'
                ? 'aut-badge-green'
                : (e.overallOutcome === 'DRY_RUN_COMPLETED' ? 'aut-badge-purple' : (e.overallOutcome === 'RETRY_PENDING' || e.overallOutcome === 'COMPLETED_WITH_ERRORS' ? 'aut-badge-amber' : 'aut-badge-red'));

            const controlBtns = [];
            if (e.overallOutcome === 'RETRY_PENDING' || e.overallOutcome === 'FAILED' || e.overallOutcome === 'COMPLETED_WITH_ERRORS') {
                controlBtns.push(`<button class="aut-btn aut-btn-sm" onclick="window.retryExecution('${escapeHtml(e.executionId)}')">Retry (${e.retryCount ?? 0}/${e.maxRetries ?? 3})</button>`);
                controlBtns.push(`<button class="aut-btn aut-btn-sm" style="color: var(--aut-accent-red);" onclick="window.cancelExecution('${escapeHtml(e.executionId)}')">Cancel</button>`);
            }

            return `
                <tr>
                    <td><strong>${escapeHtml(e.executionId)}</strong></td>
                    <td>${escapeHtml(e.ruleId)} (v${e.versionNumber})</td>
                    <td><strong>${escapeHtml(e.targetEntityReference)}</strong></td>
                    <td>
                        <div>${escapeHtml(e.triggerType)}</div>
                        <div style="font-size: 10px; color: var(--aut-text-muted);">${escapeHtml(e.eventId || 'manual')}</div>
                    </td>
                    <td>
                        <span class="aut-badge">${escapeHtml(e.executionMode)}</span>
                        <div style="font-size: 10px; color: var(--aut-text-muted);">${escapeHtml(e.provenanceChain || '')}</div>
                    </td>
                    <td><span class="aut-badge ${e.evaluationOutcome === 'MATCHED' ? 'aut-badge-green' : 'aut-badge-amber'}">${escapeHtml(e.evaluationOutcome)}</span></td>
                    <td><span class="aut-badge ${outcomeClass}">${escapeHtml(e.overallOutcome)}</span></td>
                    <td>
                        <div>${formatDateTime(e.startTime)} (${e.durationMs ?? 0}ms)</div>
                        <div style="display: flex; gap: 4px; margin-top: 4px;">${controlBtns.join('')}</div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--aut-accent-red);">Failed to load executions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadEscalationRecords() {
    const tbody = document.getElementById('tbodyEscalations');
    if (!tbody) return;
    try {
        const filters = getFilterParams();
        const records = await WorkflowAutomationApi.getEscalationRecords(filters);
        const list = Array.isArray(records) ? records : [];

        if (list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--aut-text-muted);">No automated escalations recorded</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(rec => `
            <tr>
                <td><strong>${escapeHtml(rec.escalationRecordId)}</strong></td>
                <td><strong>${escapeHtml(rec.ticketReference)}</strong></td>
                <td>${escapeHtml(rec.ruleId)} (v${rec.ruleVersion})</td>
                <td>
                    <div>${escapeHtml(rec.triggerType)}</div>
                    <div style="font-size: 10px; color: var(--aut-text-muted);">${escapeHtml(rec.triggerEventId)}</div>
                </td>
                <td>${escapeHtml(rec.targetTeamOrQueue || '-')}</td>
                <td><span class="aut-badge aut-badge-blue">${escapeHtml(rec.slaClockState || 'RUNNING')}</span></td>
                <td>
                    <span class="aut-badge aut-badge-red">${escapeHtml(rec.status)}</span>
                    <div style="font-size: 11px; color: var(--aut-text-muted);">${escapeHtml(rec.escalationReason)}</div>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--aut-accent-red);">Failed to load escalations: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadMetadata() {
    try {
        const meta = await WorkflowAutomationApi.getMetadata();
        if (!meta) return;

        const listFields = document.getElementById('listConditionFields');
        if (listFields && meta.allowlistedFields) {
            listFields.innerHTML = meta.allowlistedFields.map(f =>
                `<li><strong>${escapeHtml(f.fieldName)}</strong> (${escapeHtml(f.dataType)}) &mdash; ${escapeHtml(f.displayName)}</li>`
            ).join('');
        }

        const listActions = document.getElementById('listActionTypes');
        if (listActions && meta.supportedActions) {
            listActions.innerHTML = meta.supportedActions.map(a =>
                `<li><strong>${escapeHtml(a.actionType)}</strong>: ${escapeHtml(a.description)}</li>`
            ).join('');
        }
    } catch (err) {
        console.error('Failed to load metadata registry:', err);
    }
}

// Window global action handlers
window.validateRule = async (ruleId) => {
    try {
        const res = await WorkflowAutomationApi.validateRule(ruleId);
        if (res.valid) {
            alert('Rule is fully valid and ready for publication!');
        } else {
            alert('Validation failed:\n' + res.errors.join('\n'));
        }
        loadRules();
    } catch (err) {
        alert(`Validation error: ${err.message}`);
    }
};

window.cloneRule = async (ruleId) => {
    const newName = prompt('Enter name for cloned draft rule:');
    if (newName === null) return;
    try {
        await WorkflowAutomationApi.cloneRule(ruleId, { newName });
        loadRules();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to clone rule: ${err.message}`);
    }
};

window.publishRule = async (ruleId) => {
    const summary = prompt('Enter publication changelog summary:', 'Publishing version to active production');
    if (summary === null) return;
    try {
        await WorkflowAutomationApi.publishRule(ruleId, { changelogSummary: summary });
        loadRules();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to publish rule: ${err.message}`);
    }
};

window.pauseRule = async (ruleId) => {
    try {
        await WorkflowAutomationApi.pauseRule(ruleId);
        loadRules();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to pause rule: ${err.message}`);
    }
};

window.resumeRule = async (ruleId) => {
    try {
        await WorkflowAutomationApi.resumeRule(ruleId);
        loadRules();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to resume rule: ${err.message}`);
    }
};

window.retireRule = async (ruleId) => {
    if (!confirm('Are you sure you want to permanently retire this rule? It can never execute again.')) return;
    try {
        await WorkflowAutomationApi.retireRule(ruleId);
        loadRules();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to retire rule: ${err.message}`);
    }
};

window.executeRuleDialog = async (ruleId) => {
    const ticketRef = prompt('Enter target ticket reference (e.g. TCK-101):');
    if (!ticketRef) return;
    try {
        const res = await WorkflowAutomationApi.executeRule(ruleId, {
            targetEntityReference: ticketRef,
            executionMode: 'MANUAL_RUN'
        });
        alert(`Execution finished: Outcome = ${res.overallOutcome}, Duration = ${res.durationMs}ms`);
        loadExecutions();
        loadEscalationRecords();
        loadDashboardData();
    } catch (err) {
        alert(`Execution failed: ${err.message}`);
    }
};

window.retryExecution = async (executionId) => {
    try {
        const res = await WorkflowAutomationApi.retryExecution(executionId);
        alert(`Retry complete: Outcome = ${res.overallOutcome} (attempt ${res.retryCount}/${res.maxRetries})`);
        loadExecutions();
        loadDashboardData();
    } catch (err) {
        alert(`Retry failed: ${err.message}`);
    }
};

window.cancelExecution = async (executionId) => {
    const reason = prompt('Enter cancellation reason:', 'Cancelled by administrator');
    if (reason === null) return;
    try {
        await WorkflowAutomationApi.cancelExecution(executionId, { reason });
        loadExecutions();
        loadDashboardData();
    } catch (err) {
        alert(`Cancellation failed: ${err.message}`);
    }
};

// Utilities
function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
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

function formatDateTime(dateTimeStr) {
    if (!dateTimeStr) return '-';
    try {
        const d = new Date(dateTimeStr);
        return d.toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch (e) {
        return dateTimeStr;
    }
}

function getStatusBadgeClass(status) {
    switch (status) {
        case 'PUBLISHED':
            return 'aut-badge-green';
        case 'VALIDATED':
        case 'PENDING_APPROVAL':
            return 'aut-badge-amber';
        case 'PAUSED':
            return 'aut-badge-purple';
        case 'RETIRED':
            return 'aut-badge-red';
        default:
            return 'aut-badge-blue';
    }
}
