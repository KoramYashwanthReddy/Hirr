import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { decisionsApi } from './decisions.api.js';

let decisions = [];
let pendingApprovals = [];
let activeTab = 'all';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    setupModals();
    setupEventListeners();
    await loadData();
});

async function loadData() {
    try {
        const [allRes, pendingRes] = await Promise.all([
            decisionsApi.getDecisions(),
            decisionsApi.getPendingApprovals()
        ]);

        decisions = (allRes && allRes.data && allRes.data.content) ? allRes.data.content : (allRes && allRes.data ? allRes.data : []);
        pendingApprovals = (pendingRes && pendingRes.data && pendingRes.data.content) ? pendingRes.data.content : (pendingRes && pendingRes.data ? pendingRes.data : []);

        updateKpiCounts();
        renderDecisions();
    } catch (err) {
        console.error('Failed to load decisions:', err);
        const container = document.getElementById('decisions-list-container');
        if (container) {
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#EF4444;">Error loading decisions data. Please verify your company permissions and subscription.</div>`;
        }
    }
}

function updateKpiCounts() {
    const pEl = document.getElementById('kpi-pending-approvals');
    const aEl = document.getElementById('kpi-approved-decisions');
    const rEl = document.getElementById('kpi-revision-decisions');

    const approvedCount = decisions.filter(d => d.workflowStatus === 'APPROVED' || d.approvalStatus === 'APPROVED').length;
    const revisionCount = decisions.filter(d => d.workflowStatus === 'REQUIRES_REVISION' || d.approvalStatus === 'REVISION_REQUESTED').length;

    if (pEl) pEl.textContent = pendingApprovals.length;
    if (aEl) aEl.textContent = approvedCount;
    if (rEl) rEl.textContent = revisionCount;
}

function renderDecisions() {
    const container = document.getElementById('decisions-list-container');
    if (!container) return;

    let displayList = [];
    if (activeTab === 'all') {
        displayList = decisions;
    } else if (activeTab === 'pending') {
        displayList = pendingApprovals;
    } else if (activeTab === 'revision') {
        displayList = decisions.filter(d => d.workflowStatus === 'REQUIRES_REVISION' || d.approvalStatus === 'REVISION_REQUESTED');
    }

    if (!displayList.length) {
        container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">No decisions found for selected tab.</div>`;
        return;
    }

    container.innerHTML = displayList.map(d => {
        const statusClass = getStatusClass(d.workflowStatus || d.approvalStatus);
        const decisionPill = getDecisionPill(d.decision);

        return `
            <div class="rc-decision-card">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h3 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0;">Application #${d.applicationId}</h3>
                        ${decisionPill}
                        <span class="rc-status-pill ${statusClass}">${escapeHtml(d.workflowStatus || d.approvalStatus || 'PENDING')}</span>
                    </div>
                    <p style="font-size:0.875rem; color:#475569; margin-top:4px;">
                        Job: <strong>${escapeHtml(d.jobTitle || 'Requisition')}</strong>
                    </p>
                    <p style="font-size:0.825rem; color:#64748B; margin-top:2px;">
                        Decided by: <strong>${escapeHtml(d.createdByName || d.createdBy || 'Recruitment Lead')}</strong>
                        ${d.approvedByName ? ` • Approved by: <strong>${escapeHtml(d.approvedByName)}</strong>` : ''}
                    </p>
                    ${d.rationale ? `<div style="font-size:0.825rem; color:#334155; margin-top:6px; font-style:italic;">"${escapeHtml(d.rationale)}"</div>` : ''}
                </div>
                <div style="display:flex; flex-direction:column; align-items:flex-end; gap:8px;">
                    <div style="display:flex; gap:8px;">
                        <button class="rc-btn-sm rc-btn-secondary btn-view-history" data-id="${d.id}">Audit History</button>
                        ${(d.workflowStatus === 'PENDING_APPROVAL' || d.approvalStatus === 'PENDING') ? `
                            <button class="rc-btn-sm rc-btn-primary btn-open-approve" data-id="${d.id}">Review & Approve</button>
                        ` : ''}
                    </div>
                </div>
            </div>
        `;
    }).join('');

    attachListeners();
}

function getStatusClass(status) {
    if (!status) return 'pending';
    switch (status.toUpperCase()) {
        case 'APPROVED': return 'approved';
        case 'REJECTED': return 'rejected';
        case 'REQUIRES_REVISION':
        case 'REVISION_REQUESTED': return 'revision';
        case 'DRAFT': return 'draft';
        default: return 'pending';
    }
}

function getDecisionPill(decision) {
    if (!decision) return '';
    if (decision === 'HIRE' || decision === 'MAKE_OFFER') {
        return `<span class="rc-status-pill approved">${decision}</span>`;
    }
    if (decision === 'REJECT') {
        return `<span class="rc-status-pill rejected">${decision}</span>`;
    }
    return `<span class="rc-status-pill pending">${decision}</span>`;
}

function attachListeners() {
    document.querySelectorAll('.btn-view-history').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.target.getAttribute('data-id');
            await openHistoryModal(id);
        });
    });

    document.querySelectorAll('.btn-open-approve').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const id = e.target.getAttribute('data-id');
            openApprovalModal(id);
        });
    });
}

function openApprovalModal(decisionId) {
    const modal = document.getElementById('decision-modal');
    const body = document.getElementById('modal-decision-body');
    const title = document.getElementById('modal-decision-title');

    title.textContent = `Review Decision #${decisionId}`;
    body.innerHTML = `
        <p style="font-size:0.9rem; color:#475569; margin-bottom:16px;">
            Submit your authoritative approval or return for revision.
        </p>
        <div style="margin-bottom:16px;">
            <label style="display:block; font-size:0.85rem; font-weight:600; color:#1E293B; margin-bottom:6px;">Approval Notes / Revision Comments</label>
            <textarea id="action-notes" rows="3" style="width:100%; border:1px solid #CBD5E1; border-radius:8px; padding:8px 12px; font-family:inherit;" placeholder="Add rationale or requirements..."></textarea>
        </div>
        <div style="display:flex; justify-content:flex-end; gap:10px;">
            <button class="rc-btn-sm rc-btn-secondary" id="btn-return-rev">Return for Revision</button>
            <button class="rc-btn-sm" style="background:#DC2626; color:#FFF;" id="btn-reject-dec">Reject</button>
            <button class="rc-btn-sm rc-btn-primary" id="btn-confirm-approve">Approve Decision</button>
        </div>
    `;

    document.getElementById('btn-confirm-approve').addEventListener('click', async () => {
        const notes = document.getElementById('action-notes').value;
        try {
            await decisionsApi.approveDecision(decisionId, { comments: notes });
            alert('Decision successfully approved!');
            modal.style.display = 'none';
            await loadData();
        } catch (err) {
            alert('Approval failed: ' + (err.message || 'Check permissions or entitlement'));
        }
    });

    document.getElementById('btn-return-rev').addEventListener('click', async () => {
        const notes = document.getElementById('action-notes').value;
        if (!notes) {
            alert('Please specify the revision reason');
            return;
        }
        try {
            await decisionsApi.returnForRevision(decisionId, notes);
            alert('Decision returned for revision.');
            modal.style.display = 'none';
            await loadData();
        } catch (err) {
            alert('Failed: ' + (err.message || 'Error returning decision'));
        }
    });

    document.getElementById('btn-reject-dec').addEventListener('click', async () => {
        const notes = document.getElementById('action-notes').value;
        if (!notes) {
            alert('Please specify rejection reason');
            return;
        }
        try {
            await decisionsApi.rejectDecision(decisionId, notes);
            alert('Decision rejected.');
            modal.style.display = 'none';
            await loadData();
        } catch (err) {
            alert('Failed: ' + (err.message || 'Error rejecting decision'));
        }
    });

    modal.style.display = 'flex';
}

async function openHistoryModal(decisionId) {
    const modal = document.getElementById('history-modal');
    const body = document.getElementById('modal-history-body');
    const title = document.getElementById('modal-history-title');

    title.textContent = `Audit Trail for Decision #${decisionId}`;
    body.innerHTML = '<div style="text-align:center; padding:20px; color:#64748B;">Loading audit trail...</div>';
    modal.style.display = 'flex';

    try {
        const res = await decisionsApi.getDecisionHistory(decisionId);
        const history = res.data || res || [];
        if (!history.length) {
            body.innerHTML = '<p style="color:#64748B; padding:10px 0;">No audit history recorded.</p>';
            return;
        }

        body.innerHTML = history.map(item => `
            <div class="history-timeline-item">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <strong style="font-size:0.9rem; color:#0F172A;">${escapeHtml(item.actionType || 'ACTION')}</strong>
                    <span style="font-size:0.75rem; color:#94A3B8;">${escapeHtml(item.createdAt || '')}</span>
                </div>
                <div style="font-size:0.825rem; color:#475569; margin-top:2px;">
                    Actor: <strong>${escapeHtml(item.actorName || item.actorEmail || 'System')}</strong> (${escapeHtml(item.actorRole || 'MEMBER')})
                </div>
                ${item.notes ? `<div style="font-size:0.825rem; color:#334155; margin-top:4px; background:#F8FAFC; padding:6px 10px; border-radius:6px;">${escapeHtml(item.notes)}</div>` : ''}
            </div>
        `).join('');
    } catch (err) {
        body.innerHTML = `<div style="color:#EF4444; padding:10px;">Failed to load audit history: ${escapeHtml(err.message || 'Error')}</div>`;
    }
}

function setupModals() {
    const dModal = document.getElementById('decision-modal');
    const hModal = document.getElementById('history-modal');
    const dClose = document.getElementById('btn-close-modal');
    const hClose = document.getElementById('btn-close-history-modal');

    if (dClose && dModal) dClose.addEventListener('click', () => dModal.style.display = 'none');
    if (hClose && hModal) hClose.addEventListener('click', () => hModal.style.display = 'none');

    if (dModal) dModal.addEventListener('click', (e) => { if (e.target === dModal) dModal.style.display = 'none'; });
    if (hModal) hModal.addEventListener('click', (e) => { if (e.target === hModal) hModal.style.display = 'none'; });
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            activeTab = e.target.getAttribute('data-tab');
            renderDecisions();
        });
    });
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

