// frontend/app/support-improvement-coaching/dashboard.js
// Enterprise UI logic for HirrApp Module 90 - Quality Improvement Plans, Coaching & Support Process Optimization

import { ImprovementCoachingApi } from './dashboard.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initFilters();
    loadAllData();
});

function initTabs() {
    const tabBtns = document.querySelectorAll('.qip-tabs .qip-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.qip-tab-view').forEach(v => v.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.dataset.tab;
            const targetView = document.getElementById(targetId);
            if (targetView) targetView.classList.add('active');
        });
    });
}

function initModals() {
    // Open modal triggers
    const btnCreatePlan = document.getElementById('btnCreatePlan');
    if (btnCreatePlan) {
        btnCreatePlan.addEventListener('click', () => openModal('modalCreatePlan'));
    }

    const btnNewCoaching = document.getElementById('btnNewCoaching');
    if (btnNewCoaching) {
        btnNewCoaching.addEventListener('click', () => openModal('modalScheduleCoaching'));
    }

    const btnNewProcessProposal = document.getElementById('btnNewProcessProposal');
    if (btnNewProcessProposal) {
        btnNewProcessProposal.addEventListener('click', () => openModal('modalProcessProposal'));
    }

    // Close buttons
    document.querySelectorAll('.qip-modal-close, [data-close]').forEach(elem => {
        elem.addEventListener('click', () => {
            const modalId = elem.dataset.close || elem.closest('.qip-modal-overlay')?.id;
            if (modalId) closeModal(modalId);
        });
    });

    // Form handlers
    const formCreatePlan = document.getElementById('formCreatePlan');
    if (formCreatePlan) {
        formCreatePlan.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                title: document.getElementById('planTitle').value.trim(),
                planType: document.getElementById('planType').value,
                justification: document.getElementById('planJustification').value.trim(),
                targetType: document.getElementById('planTargetType').value,
                targetAgentId: document.getElementById('planTargetAgentId').value ? Number(document.getElementById('planTargetAgentId').value) : null,
                priority: document.getElementById('planPriority').value,
                targetCompletionDate: document.getElementById('planTargetDate').value || null
            };
            try {
                await ImprovementCoachingApi.createPlan(payload);
                closeModal('modalCreatePlan');
                formCreatePlan.reset();
                loadPlans();
                loadDashboardData();
            } catch (err) {
                alert(`Error creating plan: ${err.message}`);
            }
        });
    }

    const formScheduleCoaching = document.getElementById('formScheduleCoaching');
    if (formScheduleCoaching) {
        formScheduleCoaching.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                planId: document.getElementById('coachPlanId').value.trim() || null,
                agentId: Number(document.getElementById('coachAgentId').value),
                title: document.getElementById('coachTitle').value.trim(),
                sessionType: document.getElementById('coachType').value,
                scheduledStartTime: document.getElementById('coachStart').value ? new Date(document.getElementById('coachStart').value).toISOString() : null,
                scheduledEndTime: document.getElementById('coachEnd').value ? new Date(document.getElementById('coachEnd').value).toISOString() : null,
                agenda: document.getElementById('coachAgenda').value.trim(),
                privateNotes: document.getElementById('coachPrivateNotes').value.trim()
            };
            try {
                await ImprovementCoachingApi.scheduleCoaching(payload);
                closeModal('modalScheduleCoaching');
                formScheduleCoaching.reset();
                loadCoachingSessions();
                loadDashboardData();
            } catch (err) {
                alert(`Error scheduling coaching session: ${err.message}`);
            }
        });
    }

    const formProcessProposal = document.getElementById('formProcessProposal');
    if (formProcessProposal) {
        formProcessProposal.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                title: document.getElementById('procTitle').value.trim(),
                problemStatement: document.getElementById('procProblem').value.trim(),
                affectedProcess: document.getElementById('procAffected').value.trim(),
                proposedChange: document.getElementById('procChange').value.trim(),
                expectedBenefits: document.getElementById('procBenefits').value.trim(),
                riskAssessment: document.getElementById('procRisks').value.trim(),
                successCriteria: document.getElementById('procSuccess').value.trim()
            };
            try {
                await ImprovementCoachingApi.createProcessProposal(payload);
                closeModal('modalProcessProposal');
                formProcessProposal.reset();
                loadProcessInitiatives();
                loadDashboardData();
            } catch (err) {
                alert(`Error submitting process proposal: ${err.message}`);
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
        btnApply.addEventListener('click', () => {
            loadAllData();
        });
    }

    const btnReset = document.getElementById('btnResetFilters');
    if (btnReset) {
        btnReset.addEventListener('click', () => {
            document.getElementById('filterCompanyId').value = '';
            document.getElementById('filterPlanType').value = '';
            document.getElementById('filterStatus').value = '';
            loadAllData();
        });
    }

    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadAllData();
        });
    }
}

function getFilterParams() {
    const companyId = document.getElementById('filterCompanyId')?.value.trim();
    const planType = document.getElementById('filterPlanType')?.value;
    const status = document.getElementById('filterStatus')?.value;
    const params = {};
    if (companyId && companyId.toUpperCase() !== 'ALL') params.companyId = companyId;
    if (planType) params.planType = planType;
    if (status) params.status = status;
    return params;
}

export async function loadAllData() {
    await Promise.allSettled([
        loadDashboardData(),
        loadPlans(),
        loadCoachingSessions(),
        loadAssessments(),
        loadProcessInitiatives(),
        loadActions()
    ]);
}

export async function loadDashboardData() {
    try {
        const filters = getFilterParams();
        const data = await ImprovementCoachingApi.getDashboard(filters);
        if (!data) return;

        setText('kpiActivePlans', data.activePlansCount ?? 0);
        setText('kpiPendingApproval', data.pendingApprovalsCount ?? 0);
        setText('kpiOpenActions', data.openActionItemsCount ?? 0);
        setText('kpiOverdueActions', data.overdueActionItemsCount ?? 0);
        setText('kpiUpcomingCoaching', data.upcomingCoachingSessionsCount ?? 0);
        setText('kpiCompletedCoaching', data.completedCoachingSessionsCount ?? 0);
        setText('kpiAssessmentsDue', data.assessmentsDueCount ?? 0);
        setText('kpiVerifiedImprovements', data.verifiedObjectivesCount ?? 0);
        setText('kpiActiveProcesses', data.activeProcessInitiativesCount ?? 0);
        setText('kpiPendingProcesses', data.pendingProcessApprovalsCount ?? 0);
    } catch (err) {
        console.error('Failed to load dashboard KPIs:', err);
    }
}

export async function loadPlans() {
    const tbody = document.getElementById('tbodyPlans');
    if (!tbody) return;
    try {
        const filters = getFilterParams();
        const res = await ImprovementCoachingApi.searchPlans(filters);
        const plans = res?.content || (Array.isArray(res) ? res : []);

        if (plans.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--qip-text-muted);">No improvement plans matching criteria</td></tr>';
            return;
        }

        tbody.innerHTML = plans.map(p => {
            const statusClass = getStatusBadgeClass(p.status);
            const outcomeBadge = p.overallOutcome 
                ? `<span class="qip-badge ${getOutcomeBadgeClass(p.overallOutcome)}">${escapeHtml(p.overallOutcome)}</span>` 
                : `<span style="color: var(--qip-text-muted);">-</span>`;
            
            const actionBtns = [];
            if (p.status === 'DRAFT') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm" onclick="window.submitPlan('${p.planId}')">Submit</button>`);
            } else if (p.status === 'PENDING_APPROVAL') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.approvePlan('${p.planId}')">Approve</button>`);
            } else if (p.status === 'APPROVED') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.activatePlan('${p.planId}')">Activate</button>`);
            } else if (p.status === 'ACTIVE') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm" onclick="window.completePlanDialog('${p.planId}')">Complete</button>`);
            }

            return `
                <tr>
                    <td><strong>${escapeHtml(p.planId)}</strong></td>
                    <td>
                        <div style="font-weight: 600;">${escapeHtml(p.title)}</div>
                        <div style="font-size: 11px; color: var(--qip-text-muted);">${escapeHtml(p.justification || '')}</div>
                    </td>
                    <td><span class="qip-badge">${escapeHtml(p.planType)}</span></td>
                    <td>${escapeHtml(p.targetType)} ${p.targetAgentId ? `(#${p.targetAgentId})` : ''}</td>
                    <td><span class="qip-badge ${getPriorityBadgeClass(p.priority)}">${escapeHtml(p.priority)}</span></td>
                    <td><span class="qip-badge ${statusClass}">${escapeHtml(p.status)}</span></td>
                    <td>${formatDate(p.targetCompletionDate)}</td>
                    <td>${outcomeBadge}</td>
                    <td>
                        <div style="display: flex; gap: 4px;">
                            ${actionBtns.join('')}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: var(--qip-accent-red);">Failed to load plans: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadCoachingSessions() {
    const tbody = document.getElementById('tbodyCoaching');
    if (!tbody) return;
    try {
        const res = await ImprovementCoachingApi.searchCoachingSessions();
        const sessions = res?.content || (Array.isArray(res) ? res : []);

        if (sessions.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--qip-text-muted);">No coaching sessions found</td></tr>';
            return;
        }

        tbody.innerHTML = sessions.map(s => {
            const hasPrivateNotes = s.privateNotes ? '<span title="Manager-only private notes recorded" style="cursor:help;">🔒</span>' : '';
            return `
                <tr>
                    <td><strong>${escapeHtml(s.sessionId)}</strong></td>
                    <td>
                        <div style="font-weight: 600;">${escapeHtml(s.title)} ${hasPrivateNotes}</div>
                        ${s.planId ? `<div style="font-size: 11px; color: var(--qip-text-muted);">Plan: ${escapeHtml(s.planId)}</div>` : ''}
                    </td>
                    <td><span class="qip-badge">${escapeHtml(s.sessionType)}</span></td>
                    <td>Coach #${s.coachId} &bull; Agent #${s.agentId}</td>
                    <td>${formatDateTime(s.scheduledStartTime)}</td>
                    <td><span class="qip-badge ${getStatusBadgeClass(s.status)}">${escapeHtml(s.status)}</span></td>
                    <td style="max-width: 200px; font-size: 12px; color: var(--qip-text-muted);">
                        ${escapeHtml(s.agentSummary || s.agenda || 'None')}
                    </td>
                    <td>
                        ${s.status === 'SCHEDULED' ? `<button class="qip-btn qip-btn-sm" onclick="window.completeCoachingDialog('${s.sessionId}')">Complete</button>` : ''}
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--qip-accent-red);">Failed to load coaching sessions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadAssessments() {
    const tbody = document.getElementById('tbodyAssessments');
    if (!tbody) return;
    try {
        const res = await ImprovementCoachingApi.searchAssessments();
        const assessments = res?.content || (Array.isArray(res) ? res : []);

        if (assessments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--qip-text-muted);">No assessments recorded</td></tr>';
            return;
        }

        tbody.innerHTML = assessments.map(a => {
            return `
                <tr>
                    <td><strong>${escapeHtml(a.assessmentId)}</strong></td>
                    <td>${escapeHtml(a.planId)}</td>
                    <td>${escapeHtml(a.evaluationPeriod || 'General')}</td>
                    <td>
                        <div>Baseline: <strong>${a.baselineValue ?? '-'}</strong></div>
                        <div>Observed: <strong>${a.observedValue ?? '-'}</strong> (Target: ${a.targetValue ?? '-'})</div>
                    </td>
                    <td><span class="qip-badge ${getOutcomeBadgeClass(a.outcome)}">${escapeHtml(a.outcome)}</span></td>
                    <td><span class="qip-badge ${a.verificationStatus === 'VERIFIED' ? 'qip-badge-green' : 'qip-badge-amber'}">${escapeHtml(a.verificationStatus)}</span></td>
                    <td>${formatDate(a.assessedAt)}</td>
                    <td>
                        ${a.verificationStatus === 'UNVERIFIED' ? `<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.verifyAssessmentDialog('${a.assessmentId}')">Verify</button>` : ''}
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--qip-accent-red);">Failed to load assessments: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadProcessInitiatives() {
    const tbody = document.getElementById('tbodyProcess');
    if (!tbody) return;
    try {
        const res = await ImprovementCoachingApi.searchProcessInitiatives();
        const initiatives = res?.content || (Array.isArray(res) ? res : []);

        if (initiatives.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--qip-text-muted);">No process initiatives found</td></tr>';
            return;
        }

        tbody.innerHTML = initiatives.map(pi => {
            const actionBtns = [];
            if (pi.status === 'PROPOSED') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.reviewProcessDialog('${pi.initiativeId}', 'APPROVED')">Approve</button>`);
                actionBtns.push(`<button class="qip-btn qip-btn-sm" onclick="window.reviewProcessDialog('${pi.initiativeId}', 'REJECTED')">Reject</button>`);
            } else if (pi.status === 'APPROVED') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.startPilot('${pi.initiativeId}')">Start Pilot</button>`);
            } else if (pi.status === 'PILOT') {
                actionBtns.push(`<button class="qip-btn qip-btn-sm qip-btn-primary" onclick="window.completeProcessDialog('${pi.initiativeId}')">Complete</button>`);
                actionBtns.push(`<button class="qip-btn qip-btn-sm" style="color: var(--qip-accent-red);" onclick="window.rollbackProcessDialog('${pi.initiativeId}')">Rollback</button>`);
            }

            return `
                <tr>
                    <td><strong>${escapeHtml(pi.initiativeId)}</strong></td>
                    <td>
                        <div style="font-weight: 600;">${escapeHtml(pi.title)}</div>
                        <div style="font-size: 11px; color: var(--qip-text-muted);">${escapeHtml(pi.problemStatement)}</div>
                    </td>
                    <td>${escapeHtml(pi.affectedProcess)}</td>
                    <td style="max-width: 200px; font-size: 12px;">${escapeHtml(pi.proposedChange)}</td>
                    <td><span class="qip-badge ${getStatusBadgeClass(pi.status)}">${escapeHtml(pi.status)}</span></td>
                    <td>User #${pi.proposerId}</td>
                    <td>${formatDate(pi.targetCompletionDate)}</td>
                    <td>
                        <div style="display: flex; gap: 4px;">
                            ${actionBtns.join('')}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--qip-accent-red);">Failed to load process initiatives: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadActions() {
    const tbody = document.getElementById('tbodyActions');
    if (!tbody) return;
    try {
        const res = await ImprovementCoachingApi.searchActions();
        const actions = res?.content || (Array.isArray(res) ? res : []);

        if (actions.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--qip-text-muted);">No action items found</td></tr>';
            return;
        }

        tbody.innerHTML = actions.map(act => {
            return `
                <tr>
                    <td><strong>${escapeHtml(act.actionId)}</strong></td>
                    <td>${escapeHtml(act.planId)}</td>
                    <td>
                        <div style="font-weight: 600;">${escapeHtml(act.title)}</div>
                        <div style="font-size: 11px; color: var(--qip-text-muted);">${escapeHtml(act.description || '')}</div>
                    </td>
                    <td>User #${act.assignedOwnerId}</td>
                    <td>${formatDate(act.dueDate)}</td>
                    <td><span class="qip-badge ${getPriorityBadgeClass(act.priority)}">${escapeHtml(act.priority)}</span></td>
                    <td><span class="qip-badge ${getStatusBadgeClass(act.status)}">${escapeHtml(act.status)}</span></td>
                    <td>
                        ${act.status !== 'COMPLETED' ? `<button class="qip-btn qip-btn-sm" onclick="window.updateActionStatusDialog('${act.actionId}')">Update</button>` : '✓'}
                    </td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--qip-accent-red);">Failed to load action items: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// Window global action handlers
window.submitPlan = async (planId) => {
    try {
        await ImprovementCoachingApi.submitPlan(planId);
        loadPlans();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to submit plan: ${err.message}`);
    }
};

window.approvePlan = async (planId) => {
    try {
        await ImprovementCoachingApi.approvePlan(planId);
        loadPlans();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to approve plan (Separation of duties applies): ${err.message}`);
    }
};

window.activatePlan = async (planId) => {
    try {
        await ImprovementCoachingApi.activatePlan(planId);
        loadPlans();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to activate plan: ${err.message}`);
    }
};

window.completePlanDialog = async (planId) => {
    const outcome = prompt('Enter Overall Outcome (ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA):', 'ACHIEVED');
    if (!outcome) return;
    const summary = prompt('Enter Completion Summary:', 'All objectives successfully met.');
    if (!summary) return;
    try {
        await ImprovementCoachingApi.completePlan(planId, { overallOutcome: outcome, completionSummary: summary });
        loadPlans();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to complete plan: ${err.message}`);
    }
};

window.completeCoachingDialog = async (sessionId) => {
    const agentSummary = prompt('Enter Agent-Visible Summary & Outcomes:');
    if (!agentSummary) return;
    const coachPrivateNotes = prompt('(Optional) Enter Private Coach Follow-up Notes (Manager-Only):', '');
    try {
        await ImprovementCoachingApi.completeCoaching(sessionId, {
            agentSummary: agentSummary,
            coachPrivateNotes: coachPrivateNotes || null
        });
        loadCoachingSessions();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to complete coaching session: ${err.message}`);
    }
};

window.verifyAssessmentDialog = async (assessmentId) => {
    const decision = prompt('Verify Assessment? Enter VERIFIED or REJECTED:', 'VERIFIED');
    if (!decision) return;
    const notes = prompt('Enter Verification Notes:');
    try {
        await ImprovementCoachingApi.verifyAssessment(assessmentId, {
            decision: decision,
            verificationNotes: notes || ''
        });
        loadAssessments();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to verify assessment: ${err.message}`);
    }
};

window.reviewProcessDialog = async (initiativeId, decision) => {
    const comments = prompt(`Enter review comments for ${decision}:`, 'Reviewed and agreed.');
    try {
        await ImprovementCoachingApi.reviewProcessProposal(initiativeId, {
            decision: decision,
            comments: comments || ''
        });
        loadProcessInitiatives();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to review proposal: ${err.message}`);
    }
};

window.startPilot = async (initiativeId) => {
    try {
        await ImprovementCoachingApi.startPilot(initiativeId);
        loadProcessInitiatives();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to start pilot: ${err.message}`);
    }
};

window.completeProcessDialog = async (initiativeId) => {
    const summary = prompt('Enter completion summary / outcome:');
    if (!summary) return;
    try {
        await ImprovementCoachingApi.completeProcessInitiative(initiativeId, summary);
        loadProcessInitiatives();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to complete initiative: ${err.message}`);
    }
};

window.rollbackProcessDialog = async (initiativeId) => {
    const reason = prompt('Enter Rollback Reason (Strictly Audited):');
    if (!reason) return;
    const notes = prompt('Enter Rollback Execution Notes / Steps Taken:');
    try {
        await ImprovementCoachingApi.rollbackProcessInitiative(initiativeId, {
            reason: reason,
            executionNotes: notes || ''
        });
        loadProcessInitiatives();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to execute rollback: ${err.message}`);
    }
};

window.updateActionStatusDialog = async (actionId) => {
    const status = prompt('Enter new status (NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED):', 'COMPLETED');
    if (!status) return;
    let blockReason = null;
    let completionEvidence = null;
    let completionNotes = null;

    if (status === 'BLOCKED') {
        blockReason = prompt('Enter required block reason:');
        if (!blockReason) {
            alert('A block reason is mandatory when marking BLOCKED.');
            return;
        }
    } else if (status === 'COMPLETED') {
        completionEvidence = prompt('Enter required completion evidence / artifact link:');
        completionNotes = prompt('Enter completion notes:');
        if (!completionEvidence) {
            alert('Completion evidence is mandatory when completing an action item.');
            return;
        }
    }

    try {
        await ImprovementCoachingApi.updateActionStatus(actionId, {
            status: status,
            blockReason: blockReason,
            completionEvidence: completionEvidence,
            completionNotes: completionNotes
        });
        loadActions();
        loadDashboardData();
    } catch (err) {
        alert(`Failed to update action: ${err.message}`);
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

function formatDate(dateStr) {
    if (!dateStr) return '-';
    try {
        const d = new Date(dateStr);
        return d.toLocaleDateString();
    } catch (e) {
        return dateStr;
    }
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
        case 'ACTIVE':
        case 'PILOT':
        case 'COMPLETED':
        case 'APPROVED':
            return 'qip-badge-green';
        case 'PENDING_APPROVAL':
        case 'UNDER_REVIEW':
        case 'PROPOSED':
        case 'IN_PROGRESS':
        case 'SCHEDULED':
            return 'qip-badge-amber';
        case 'BLOCKED':
        case 'REJECTED':
        case 'CANCELLED':
        case 'ROLLED_BACK':
            return 'qip-badge-red';
        default:
            return 'qip-badge-blue';
    }
}

function getOutcomeBadgeClass(outcome) {
    switch (outcome) {
        case 'ACHIEVED':
            return 'qip-badge-green';
        case 'PARTIALLY_ACHIEVED':
            return 'qip-badge-amber';
        case 'NOT_ACHIEVED':
            return 'qip-badge-red';
        case 'INSUFFICIENT_DATA':
            return 'qip-badge-blue';
        default:
            return '';
    }
}

function getPriorityBadgeClass(priority) {
    switch (priority) {
        case 'URGENT':
            return 'qip-badge-red';
        case 'HIGH':
            return 'qip-badge-amber';
        case 'MEDIUM':
            return 'qip-badge-blue';
        case 'LOW':
            return 'qip-badge-green';
        default:
            return '';
    }
}

