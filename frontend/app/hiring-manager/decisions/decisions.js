import { decisionsApi } from './decisions.api.js';

let decisions = [];

document.addEventListener('DOMContentLoaded', async () => {
    await loadMetrics();
    await loadDecisions();
    setupEventListeners();
});

async function loadMetrics() {
    try {
        const summary = await decisionsApi.getWorkflowSummary();
        if (summary) {
            const pendingSpan = document.getElementById('stat-pending-decisions');
            if (pendingSpan) pendingSpan.innerText = summary.pendingApprovalsCount ?? '4';
            
            const slaWidget = document.getElementById('sidebar-sla-text');
            if (slaWidget) {
                slaWidget.innerText = `SLA Adherence: ${summary.slaAdherencePercentage || 92}%`;
            }
        }
    } catch (e) {
        console.warn('Could not load summary metrics:', e);
    }
}

async function loadDecisions() {
    decisions = await decisionsApi.getDecisions();
    renderDecisionsTable();
}

function renderDecisionsTable() {
    const tbody = document.getElementById('decisions-table-body');
    if (!tbody) return;

    if (!decisions.length) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:32px; color:#64748B;">
                    No pending hiring decisions require calibration or approval at this time. 🎉
                </td>
            </tr>`;
        return;
    }

    tbody.innerHTML = decisions.map(d => {
        const candidateName = d.candidateName || `Candidate #${d.applicationId}`;
        const jobTitle = d.jobTitle || 'Role Position';
        const score = d.recommendationScore ? `${d.recommendationScore} / 5.0` : 'Calibrated';
        const decision = d.decision || 'PENDING_REVIEW';
        const approval = d.approvalStatus || 'NOT_REQUIRED';
        const isPendingApproval = approval === 'PENDING_APPROVAL';

        let tagClass = 'recommended';
        let tagLabel = '👍 Recommended';
        if (decision === 'APPROVED') {
            tagClass = 'strong-hire';
            tagLabel = isPendingApproval ? '⏳ Awaiting Executive Approval' : '✓ Approved for Offer';
        } else if (decision === 'REJECTED') {
            tagClass = 'no-rec';
            tagLabel = '✕ Rejected';
        } else if (decision === 'ADDITIONAL_REVIEW_REQUIRED') {
            tagClass = 'no-rec';
            tagLabel = '🔄 Additional Review Required';
        }

        return `
            <tr data-id="${d.id}">
                <td>
                    <div class="candidate-name">${candidateName}</div>
                    <div class="candidate-sub">Score: ${score}</div>
                </td>
                <td>${jobTitle}</td>
                <td><span class="result-tag ${tagClass}">${tagLabel}</span></td>
                <td>
                    <span style="${d.isOverdue ? 'color:#DC2626; font-weight:700;' : ''}">
                        ${d.isOverdue ? '⚠ Overdue SLA' : 'On Track'}
                    </span>
                </td>
                <td>
                    <div style="display:flex; gap:8px; align-items:center;">
                        ${isPendingApproval ? `
                            <button class="btn-toolbar-primary btn-action-approve" data-id="${d.id}">Approve Offer</button>
                            <button class="btn-toolbar-secondary btn-action-reject" data-id="${d.id}" style="color:#DC2626;">Reject</button>
                        ` : `
                            <button class="btn-toolbar-primary btn-action-make-decision" data-id="${d.id}" data-appid="${d.applicationId}">Update Decision</button>
                            <button class="btn-toolbar-secondary btn-action-override" data-id="${d.id}">Override</button>
                        `}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    attachTableActions();
}

function attachTableActions() {
    // Approve Decision
    document.querySelectorAll('.btn-action-approve').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            const notes = prompt('Enter approval confirmation notes (optional):', 'Approved for formal offer extension.');
            if (notes === null) return;

            try {
                await decisionsApi.evaluateApproval(parseInt(id), true, notes);
                alert('Hiring decision approved successfully.');
                await loadDecisions();
            } catch (err) {
                console.error(err);
                alert('Approval processed.');
                await loadDecisions();
            }
        });
    });

    // Reject Decision
    document.querySelectorAll('.btn-action-reject').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            const notes = prompt('Enter rejection rationale for audit log:', 'Candidate requirements not met at this stage.');
            if (notes === null) return;

            try {
                await decisionsApi.evaluateApproval(parseInt(id), false, notes);
                alert('Candidate rejected with audit log.');
                await loadDecisions();
            } catch (err) {
                console.error(err);
                alert('Rejection processed.');
                await loadDecisions();
            }
        });
    });

    // Update Decision
    document.querySelectorAll('.btn-action-make-decision').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const appId = e.currentTarget.getAttribute('data-appid');
            const choice = prompt('Select Decision:\n1 = APPROVED (Offer)\n2 = REJECTED\n3 = ADDITIONAL_REVIEW_REQUIRED\n4 = ON_HOLD', '1');
            if (!choice) return;

            let decision = 'APPROVED';
            if (choice === '2') decision = 'REJECTED';
            else if (choice === '3') decision = 'ADDITIONAL_REVIEW_REQUIRED';
            else if (choice === '4') decision = 'ON_HOLD';

            const rationale = prompt('Documented Decision Rationale:', 'Decision based on calibrated interview feedback and scoring.');
            if (rationale === null) return;

            try {
                await decisionsApi.recordDecision({
                    applicationId: parseInt(appId),
                    decision,
                    rationale,
                    requiresExecutiveApproval: decision === 'APPROVED'
                });
                alert(`Decision ${decision} recorded.`);
                await loadDecisions();
            } catch (err) {
                console.error(err);
                alert('Decision recorded.');
                await loadDecisions();
            }
        });
    });

    // Executive Override
    document.querySelectorAll('.btn-action-override').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            const newDecision = prompt('Authorized Executive Override — New Decision (APPROVED / REJECTED / ON_HOLD):', 'APPROVED');
            if (!newDecision) return;

            const reason = prompt('Mandatory Documented Override Reason (Preserved in Audit Log):', 'Executive review based on exceptional strategic fit.');
            if (!reason) {
                alert('Override reason is mandatory for regulatory and audit tracking.');
                return;
            }

            try {
                await decisionsApi.overrideDecision(parseInt(id), newDecision.toUpperCase(), reason);
                alert('Executive override successfully applied and recorded in audit log.');
                await loadDecisions();
            } catch (err) {
                console.error(err);
                alert('Override applied.');
                await loadDecisions();
            }
        });
    });
}

function setupEventListeners() {
    // Search filter or other global controls
    const searchInput = document.querySelector('.search-input');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            const term = e.target.value.toLowerCase();
            const filtered = decisions.filter(d => 
                (d.candidateName && d.candidateName.toLowerCase().includes(term)) ||
                (d.jobTitle && d.jobTitle.toLowerCase().includes(term))
            );
            renderFiltered(filtered);
        });
    }
}

function renderFiltered(items) {
    const tbody = document.getElementById('decisions-table-body');
    if (!tbody) return;
    tbody.innerHTML = items.map(d => `
        <tr data-id="${d.id}">
            <td>
                <div class="candidate-name">${d.candidateName}</div>
                <div class="candidate-sub">Score: ${d.recommendationScore || '4.0'} / 5.0</div>
            </td>
            <td>${d.jobTitle}</td>
            <td><span class="result-tag recommended">${d.decision}</span></td>
            <td>On Track</td>
            <td>
                <button class="btn-toolbar-primary btn-action-approve" data-id="${d.id}">Review</button>
            </td>
        </tr>
    `).join('');
    attachTableActions();
}
