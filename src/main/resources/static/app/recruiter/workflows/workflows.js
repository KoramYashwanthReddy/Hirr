import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { workflowsApi } from './workflows.api.js';

let allWorkflows = [];
let catalogData = null;

document.addEventListener('DOMContentLoaded', () => {
    initSidebar();
    initTopbar();
    initWorkflowsPage();
});

async function initWorkflowsPage() {
    setupEventListeners();
    await loadCatalog();
    await loadWorkflows();
}

function setupEventListeners() {
    const btnCreate = document.getElementById('btn-create-workflow');
    const modalWf = document.getElementById('modal-workflow');
    const btnCancel = document.getElementById('btn-cancel-wf');
    const formWf = document.getElementById('form-workflow');
    const btnCloseExec = document.getElementById('btn-close-exec');
    const modalExec = document.getElementById('modal-executions');

    if (btnCreate) {
        btnCreate.addEventListener('click', () => {
            document.getElementById('formTitle', 'modal-workflow-title');
            document.getElementById('wf-id').value = '';
            formWf.reset();
            modalWf.style.display = 'flex';
        });
    }

    if (btnCancel) {
        btnCancel.addEventListener('click', () => {
            modalWf.style.display = 'none';
        });
    }

    if (btnCloseExec) {
        btnCloseExec.addEventListener('click', () => {
            modalExec.style.display = 'none';
        });
    }

    if (formWf) {
        formWf.addEventListener('submit', async (e) => {
            e.preventDefault();
            await handleSaveWorkflow();
        });
    }
}

async function loadCatalog() {
    try {
        catalogData = await workflowsApi.getCatalog();
        const triggerSel = document.getElementById('wf-trigger');
        const actionSel = document.getElementById('wf-action');

        if (triggerSel && catalogData.triggers) {
            triggerSel.innerHTML = catalogData.triggers.map(t => `<option value="${escapeHtml(t)}">${escapeHtml(t)}</option>`).join('');
        }
        if (actionSel && catalogData.actions) {
            actionSel.innerHTML = catalogData.actions.map(a => `<option value="${escapeHtml(a)}">${escapeHtml(a)}</option>`).join('');
        }
    } catch (e) {
        console.error('Failed to load workflow catalog:', e);
    }
}

async function loadWorkflows() {
    const container = document.getElementById('workflows-container');
    try {
        const workflows = await workflowsApi.listWorkflows();
        allWorkflows = Array.isArray(workflows) ? workflows : [];
        updateStats();
        renderWorkflows();
    } catch (e) {
        console.error('Failed to load workflows:', e);
        if (container) {
            container.innerHTML = `<p class="rc-text-danger" style="padding:20px;">Failed to load workflows: ${escapeHtml(e.message)}</p>`;
        }
    }
}

function updateStats() {
    const active = allWorkflows.filter(w => w.status === 'ACTIVE' || w.status === 'Active').length;
    const total = allWorkflows.length;
    const paused = total - active;

    const elActive = document.getElementById('stat-active');
    const elPaused = document.getElementById('stat-paused');
    const elTotal = document.getElementById('stat-total');

    if (elActive) elActive.textContent = active;
    if (elPaused) elPaused.textContent = paused;
    if (elTotal) elTotal.textContent = total;
}

function renderWorkflows() {
    const container = document.getElementById('workflows-container');
    if (!container) return;

    if (allWorkflows.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; background:#ffffff; border:1px solid #e2e8f0; border-radius:8px; padding:36px; text-align:center;">
                <h3 style="font-size:1.1rem; font-weight:700; color:#0f172a; margin-bottom:8px;">No Automations Configured</h3>
                <p style="color:#64748b; font-size:0.9rem; margin-bottom:16px;">Set up automated triggers to notify candidates, advance stages, or schedule reminders.</p>
                <button class="rc-btn-sm rc-btn-primary" onclick="document.getElementById('btn-create-workflow').click()">+ Create Your First Automation</button>
            </div>
        `;
        return;
    }

    container.innerHTML = allWorkflows.map(wf => {
        const statusClass = (wf.status || 'draft').toLowerCase();
        const isActive = (wf.status === 'ACTIVE' || wf.status === 'Active');

        return `
            <div class="rc-workflow-card" data-id="${wf.id}">
                <div>
                    <div class="rc-wf-header">
                        <span class="rc-wf-title">${escapeHtml(wf.name)}</span>
                        <span class="rc-badge rc-badge-${statusClass}">${escapeHtml(wf.status || 'DRAFT')}</span>
                    </div>
                    <p class="rc-wf-desc">${escapeHtml(wf.description || 'No description provided.')}</p>
                    <div class="rc-wf-meta">
                        <div class="rc-wf-meta-row">
                            <strong>Trigger:</strong> <span class="rc-wf-tag">${escapeHtml(wf.eventType)}</span>
                        </div>
                        <div class="rc-wf-meta-row">
                            <strong>Action:</strong> <span class="rc-wf-tag">${escapeHtml(wf.actionType)}</span>
                        </div>
                        <div class="rc-wf-meta-row">
                            <strong>Version:</strong> v${wf.version || 1}
                        </div>
                    </div>
                </div>

                <div class="rc-wf-actions">
                    ${isActive
                        ? `<button class="rc-btn-action" data-action="pause" data-id="${wf.id}">Pause</button>`
                        : `<button class="rc-btn-action rc-btn-primary-action" data-action="activate" data-id="${wf.id}">Activate</button>`
                    }
                    <button class="rc-btn-action" data-action="validate" data-id="${wf.id}">Validate</button>
                    <button class="rc-btn-action" data-action="executions" data-id="${wf.id}">Executions</button>
                </div>
            </div>
        `;
    }).join('');

    container.querySelectorAll('button[data-action]').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const action = e.target.getAttribute('data-action');
            const id = e.target.getAttribute('data-id');
            await handleWorkflowAction(action, id);
        });
    });
}

async function handleWorkflowAction(action, id) {
    try {
        if (action === 'activate') {
            await workflowsApi.activateWorkflow(id);
            await loadWorkflows();
        } else if (action === 'pause') {
            await workflowsApi.pauseWorkflow(id);
            await loadWorkflows();
        } else if (action === 'validate') {
            const res = await workflowsApi.validateWorkflow(id);
            if (res.valid) {
                alert('Workflow definition is valid and ready for execution!');
            } else {
                alert('Workflow validation issues:\n' + (res.errors || []).join('\n'));
            }
        } else if (action === 'executions') {
            await showExecutionsModal(id);
        }
    } catch (e) {
        alert('Action failed: ' + e.message);
    }
}

async function showExecutionsModal(workflowId) {
    const modal = document.getElementById('modal-executions');
    const container = document.getElementById('executions-list-container');
    modal.style.display = 'flex';
    container.innerHTML = '<p class="rc-text-muted">Loading executions...</p>';

    try {
        const execs = await workflowsApi.getExecutions(workflowId);
        if (!execs || execs.length === 0) {
            container.innerHTML = '<p class="rc-text-muted" style="padding:16px;">No execution history recorded for this workflow yet.</p>';
            return;
        }

        container.innerHTML = `
            <table style="width:100%; border-collapse:collapse; font-size:0.85rem;">
                <thead>
                    <tr style="border-bottom:1px solid #e2e8f0; text-align:left; color:#64748b;">
                        <th style="padding:8px;">ID</th>
                        <th style="padding:8px;">Status</th>
                        <th style="padding:8px;">Action</th>
                        <th style="padding:8px;">Attempts</th>
                        <th style="padding:8px;">Timestamp</th>
                        <th style="padding:8px;">Control</th>
                    </tr>
                </thead>
                <tbody>
                    ${execs.map(ex => `
                        <tr style="border-bottom:1px solid #f1f5f9;">
                            <td style="padding:8px; font-family:monospace;">#${ex.id}</td>
                            <td style="padding:8px;">
                                <span class="rc-badge rc-badge-${(ex.status || '').toLowerCase()}">${escapeHtml(ex.status)}</span>
                            </td>
                            <td style="padding:8px;">${escapeHtml(ex.actionType)}</td>
                            <td style="padding:8px;">${ex.attemptCount || 0}</td>
                            <td style="padding:8px; color:#64748b;">${escapeHtml(ex.createdAt || '')}</td>
                            <td style="padding:8px;">
                                ${ex.status === 'FAILED' ? `<button class="rc-btn-action" onclick="retryExecution(${workflowId}, ${ex.id})">Retry</button>` : ''}
                                ${(ex.status === 'PENDING' || ex.status === 'RETRYING') ? `<button class="rc-btn-action" onclick="cancelExecution(${workflowId}, ${ex.id})">Cancel</button>` : ''}
                            </td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        `;
    } catch (e) {
        container.innerHTML = `<p class="rc-text-danger" style="padding:16px;">Error loading executions: ${escapeHtml(e.message)}</p>`;
    }
}

window.retryExecution = async function(workflowId, executionId) {
    try {
        await workflowsApi.retryExecution(workflowId, executionId);
        await showExecutionsModal(workflowId);
    } catch (e) {
        alert('Retry failed: ' + e.message);
    }
};

window.cancelExecution = async function(workflowId, executionId) {
    try {
        await workflowsApi.cancelExecution(workflowId, executionId);
        await showExecutionsModal(workflowId);
    } catch (e) {
        alert('Cancel failed: ' + e.message);
    }
};

async function handleSaveWorkflow() {
    const id = document.getElementById('wf-id').value;
    const name = document.getElementById('wf-name').value;
    const description = document.getElementById('wf-description').value;
    const eventType = document.getElementById('wf-trigger').value;
    const actionType = document.getElementById('wf-action').value;
    const conditions = document.getElementById('wf-conditions').value;
    const actionConfig = document.getElementById('wf-action-config').value;

    const payload = {
        name,
        description,
        eventType,
        actionType,
        conditions: conditions || null,
        actionConfig: actionConfig || null,
        priority: 10
    };

    try {
        if (id) {
            await workflowsApi.updateWorkflow(id, payload);
        } else {
            await workflowsApi.createWorkflow(payload);
        }
        document.getElementById('modal-workflow').style.display = 'none';
        await loadWorkflows();
    } catch (e) {
        alert('Failed to save workflow: ' + e.message);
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
