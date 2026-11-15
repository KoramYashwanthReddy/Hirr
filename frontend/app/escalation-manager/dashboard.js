// Escalation Manager Dashboard Controller (Module 78)
import {
    fetchWorkspaceMetrics,
    fetchWorkspaceOverview,
    searchEscalations,
    fetchEscalationById,
    createEscalation,
    updateEscalation,
    acceptOrRejectEscalation,
    assignEscalationOwner,
    acknowledgeEscalation,
    transferEscalationOwner,
    updateEscalationPriority,
    pauseOrResumeSla,
    resolveEscalation,
    closeEscalation,
    reopenEscalation,
    addEscalationNote,
    fetchEscalationNotes,
    fetchEscalationOwnershipHistory,
    fetchEscalationTimeline,
    searchComplaints,
    fetchComplaintById,
    createComplaint,
    updateComplaint,
    recordComplaintOutcome,
    addComplaintNote,
    fetchComplaintNotes,
    recordManagerialDecision,
    fetchDecisionsByEscalation,
    fetchDecisionsByComplaint
} from './dashboard.api.js';

let currentQueue = 'ALL';
let currentEscalation = null;
let currentComplaint = null;

document.addEventListener('DOMContentLoaded', () => {
    init();
});

function init() {
    setupNav();
    setupEventListeners();
    loadMetrics();
    loadQueue(currentQueue);
}

function setupNav() {
    const logoutBtn = document.getElementById('btn-support-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            localStorage.clear();
            sessionStorage.clear();
            window.location.href = '/login.html';
        });
    }
}

function setupEventListeners() {
    // Queue tab pills
    document.querySelectorAll('#queue-tabs .tab-pill').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('#queue-tabs .tab-pill').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentQueue = btn.dataset.queue || 'ALL';
            loadQueue(currentQueue);
        });
    });

    // Refresh button & search
    document.getElementById('btn-refresh-queue')?.addEventListener('click', () => {
        loadMetrics();
        loadQueue(currentQueue);
    });

    document.getElementById('input-search')?.addEventListener('input', debounce(() => {
        loadQueue(currentQueue);
    }, 400));

    document.getElementById('filter-priority')?.addEventListener('change', () => loadQueue(currentQueue));
    document.getElementById('filter-status')?.addEventListener('change', () => loadQueue(currentQueue));
    document.getElementById('filter-category')?.addEventListener('change', () => loadQueue(currentQueue));

    // Drawer tabs
    document.querySelectorAll('.drawer-tab').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.drawer-tab').forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.drawer-pane').forEach(p => p.style.display = 'none');
            btn.classList.add('active');
            const targetPane = document.getElementById(btn.dataset.drawerTab.replace('tab-', 'pane-'));
            if (targetPane) targetPane.style.display = 'block';
        });
    });

    // Close drawer
    document.getElementById('btn-close-drawer')?.addEventListener('click', closeDrawer);
    document.getElementById('drawer-backdrop')?.addEventListener('click', (e) => {
        if (e.target.id === 'drawer-backdrop') closeDrawer();
    });

    // Modal open buttons
    document.getElementById('btn-open-create-escalation')?.addEventListener('click', () => openModal('modal-create-escalation'));
    document.getElementById('btn-open-create-complaint')?.addEventListener('click', () => openModal('modal-create-complaint'));

    // Drawer action buttons
    document.getElementById('btn-act-accept')?.addEventListener('click', () => openModal('modal-accept-reject'));
    document.getElementById('btn-act-assign')?.addEventListener('click', () => openModal('modal-assign-owner'));
    document.getElementById('btn-act-ack')?.addEventListener('click', handleAcknowledge);
    document.getElementById('btn-act-transfer')?.addEventListener('click', () => openModal('modal-transfer-owner'));
    document.getElementById('btn-act-priority')?.addEventListener('click', () => openModal('modal-update-priority'));
    document.getElementById('btn-act-decision')?.addEventListener('click', () => openModal('modal-record-decision'));
    document.getElementById('btn-act-pause-sla')?.addEventListener('click', () => openModal('modal-pause-sla'));
    document.getElementById('btn-act-resolve')?.addEventListener('click', () => openModal('modal-resolve-escalation'));
    document.getElementById('btn-act-close')?.addEventListener('click', () => openModal('modal-close-escalation'));
    document.getElementById('btn-act-reopen')?.addEventListener('click', () => openModal('modal-reopen-escalation'));
    document.getElementById('btn-open-add-note')?.addEventListener('click', () => openModal('modal-add-note'));

    // Close modals
    document.querySelectorAll('[data-close-modal]').forEach(btn => {
        btn.addEventListener('click', () => closeModal(btn.dataset.closeModal));
    });

    // Form handlers
    setupFormHandlers();
}

function setupFormHandlers() {
    // Create Escalation Form
    document.getElementById('form-create-escalation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const data = {
                caseId: document.getElementById('esc-create-case-ref').value.trim(),
                caseReference: document.getElementById('esc-create-case-ref').value.trim(),
                caseTitle: document.getElementById('esc-create-case-title').value.trim() || null,
                companyName: document.getElementById('esc-create-company').value.trim() || null,
                category: document.getElementById('esc-create-category').value,
                categoryDetails: document.getElementById('esc-create-category-details').value.trim() || null,
                reason: document.getElementById('esc-create-reason').value.trim(),
                priority: document.getElementById('esc-create-priority').value,
                incidentReference: document.getElementById('esc-create-incident-ref').value.trim() || null
            };

            await createEscalation(data);
            showToast('Escalation created successfully', 'success');
            closeModal('modal-create-escalation');
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Accept / Reject Form
    document.getElementById('form-accept-reject')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                action: document.getElementById('esc-ar-action').value,
                reason: document.getElementById('esc-ar-reason').value.trim(),
                initialOwnerEmail: document.getElementById('esc-ar-owner-email').value.trim() || null,
                initialOwnerId: document.getElementById('esc-ar-owner-email').value.trim() || null,
                initialOwnerName: document.getElementById('esc-ar-owner-email').value.trim() || null
            };
            const updated = await acceptOrRejectEscalation(currentEscalation.id, data);
            showToast(`Escalation ${data.action.toLowerCase()}ed`, 'success');
            closeModal('modal-accept-reject');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Assign Owner Form
    document.getElementById('form-assign-owner')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                ownerName: document.getElementById('esc-assign-name').value.trim(),
                ownerId: document.getElementById('esc-assign-email').value.trim(),
                ownerEmail: document.getElementById('esc-assign-email').value.trim(),
                reason: document.getElementById('esc-assign-reason').value.trim(),
                pendingTasks: document.getElementById('esc-assign-tasks').value.trim() || null
            };
            const updated = await assignEscalationOwner(currentEscalation.id, data);
            showToast('Owner assigned successfully', 'success');
            closeModal('modal-assign-owner');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Transfer Owner Form
    document.getElementById('form-transfer-owner')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                newOwnerName: document.getElementById('esc-transfer-name').value.trim(),
                newOwnerId: document.getElementById('esc-transfer-email').value.trim(),
                newOwnerEmail: document.getElementById('esc-transfer-email').value.trim(),
                transferReason: document.getElementById('esc-transfer-reason').value.trim(),
                handoffSummary: document.getElementById('esc-transfer-summary').value.trim() || null,
                pendingTasks: document.getElementById('esc-transfer-tasks').value.trim() || null
            };
            const updated = await transferEscalationOwner(currentEscalation.id, data);
            showToast('Ownership transferred successfully', 'success');
            closeModal('modal-transfer-owner');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Update Priority Form
    document.getElementById('form-update-priority')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                priority: document.getElementById('esc-priority-val').value,
                justification: document.getElementById('esc-priority-reason').value.trim()
            };
            const updated = await updateEscalationPriority(currentEscalation.id, data);
            showToast('Priority updated successfully', 'success');
            closeModal('modal-update-priority');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Pause SLA Form
    document.getElementById('form-pause-sla')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const action = document.getElementById('esc-sla-action').value;
            const data = {
                paused: action === 'PAUSE',
                reason: document.getElementById('esc-sla-reason').value.trim()
            };
            const updated = await pauseOrResumeSla(currentEscalation.id, data);
            showToast(`SLA ${data.paused ? 'paused' : 'resumed'} successfully`, 'success');
            closeModal('modal-pause-sla');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Resolve Escalation Form
    document.getElementById('form-resolve-escalation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                resolutionSummary: document.getElementById('esc-resolve-summary').value.trim(),
                rootCauseSummary: document.getElementById('esc-resolve-rca').value.trim() || null
            };
            const updated = await resolveEscalation(currentEscalation.id, data);
            showToast('Escalation resolved successfully', 'success');
            closeModal('modal-resolve-escalation');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Close Escalation Form
    document.getElementById('form-close-escalation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                closureSummary: document.getElementById('esc-close-summary').value.trim()
            };
            const updated = await closeEscalation(currentEscalation.id, data);
            showToast('Escalation closed successfully', 'success');
            closeModal('modal-close-escalation');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Reopen Escalation Form
    document.getElementById('form-reopen-escalation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                reopenReason: document.getElementById('esc-reopen-reason').value.trim()
            };
            const updated = await reopenEscalation(currentEscalation.id, data);
            showToast('Escalation reopened successfully', 'success');
            closeModal('modal-reopen-escalation');
            openEscalationDrawer(updated.id);
            loadMetrics();
            loadQueue(currentQueue);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Create Executive Complaint Form
    document.getElementById('form-create-complaint')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const data = {
                subject: document.getElementById('cmp-create-subject').value.trim(),
                companyName: document.getElementById('cmp-create-company').value.trim() || null,
                customerContactName: document.getElementById('cmp-create-contact-name').value.trim() || null,
                customerContactTitle: document.getElementById('cmp-create-contact-title').value.trim() || null,
                category: document.getElementById('cmp-create-category').value,
                intakeSource: document.getElementById('cmp-create-source').value,
                confidentialityLevel: document.getElementById('cmp-create-confidentiality').value,
                summary: document.getElementById('cmp-create-summary').value.trim(),
                detailedDescription: document.getElementById('cmp-create-desc').value.trim(),
                requestedOutcome: document.getElementById('cmp-create-outcome').value.trim() || null
            };
            await createComplaint(data);
            showToast('Executive complaint created successfully', 'success');
            closeModal('modal-create-complaint');
            loadMetrics();
            loadQueue('COMPLAINTS');
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Record Decision Form
    document.getElementById('form-record-decision')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const data = {
                escalationId: currentEscalation ? currentEscalation.id : null,
                complaintId: currentComplaint ? currentComplaint.id : null,
                decisionType: document.getElementById('dec-create-type').value,
                title: document.getElementById('dec-create-title').value.trim(),
                rationale: document.getElementById('dec-create-rationale').value.trim(),
                followUpRequirements: document.getElementById('dec-create-followup').value.trim() || null,
                evidenceReferences: document.getElementById('dec-create-evidence').value.trim() || null
            };
            await recordManagerialDecision(data);
            showToast('Managerial decision recorded', 'success');
            closeModal('modal-record-decision');
            if (currentEscalation) openEscalationDrawer(currentEscalation.id);
            loadMetrics();
            if (currentQueue === 'DECISIONS') loadQueue('DECISIONS');
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    // Add Note Form
    document.getElementById('form-add-note')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentEscalation) return;
        try {
            const data = {
                noteType: document.getElementById('note-create-type').value,
                confidential: document.getElementById('note-create-confidential').checked,
                content: document.getElementById('note-create-content').value.trim()
            };
            await addEscalationNote(currentEscalation.id, data);
            showToast('Internal note added', 'success');
            closeModal('modal-add-note');
            loadEscalationNotes(currentEscalation.id);
        } catch (err) {
            showToast(err.message, 'error');
        }
    });
}

// ============================================================================
// Queue Loading & Renderers
// ============================================================================

async function loadMetrics() {
    try {
        const m = await fetchWorkspaceMetrics();
        setText('kpi-total-open', m.totalOpenEscalations);
        setText('kpi-critical', m.criticalPriorityEscalations);
        setText('kpi-unassigned', m.unassignedEscalations);
        setText('kpi-awaiting-ack', m.awaitingAcknowledgementEscalations);
        setText('kpi-breached', m.breachedDeadlineEscalations);
        setText('kpi-complaints-review', m.executiveComplaintsUnderReview);
        setText('kpi-awaiting-decision', m.awaitingDecisionEscalations);
        setText('kpi-incident-linked', m.majorIncidentLinkedEscalations);
        setText('count-tab-all', m.totalOpenEscalations);
    } catch (err) {
        console.warn('Metrics failed to load:', err);
    }
}

async function loadQueue(queue) {
    const viewEsc = document.getElementById('view-escalations');
    const viewCmp = document.getElementById('view-complaints');
    const viewDec = document.getElementById('view-decisions');

    if (queue === 'COMPLAINTS') {
        if (viewEsc) viewEsc.style.display = 'none';
        if (viewDec) viewDec.style.display = 'none';
        if (viewCmp) viewCmp.style.display = 'block';
        loadComplaints();
        return;
    }

    if (queue === 'DECISIONS') {
        if (viewEsc) viewEsc.style.display = 'none';
        if (viewCmp) viewCmp.style.display = 'none';
        if (viewDec) viewDec.style.display = 'block';
        loadDecisions();
        return;
    }

    if (viewCmp) viewCmp.style.display = 'none';
    if (viewDec) viewDec.style.display = 'none';
    if (viewEsc) viewEsc.style.display = 'block';

    const params = {
        priority: document.getElementById('filter-priority')?.value || null,
        status: document.getElementById('filter-status')?.value || null,
        category: document.getElementById('filter-category')?.value || null,
        query: document.getElementById('input-search')?.value.trim() || null
    };

    if (queue === 'UNASSIGNED') {
        params.status = 'SUBMITTED';
    } else if (queue === 'AWAITING_ACK') {
        params.status = 'IN_PROGRESS';
    } else if (queue === 'BREACHED') {
        params.isBreached = true;
    } else if (queue === 'INCIDENTS') {
        params.incidentLinked = true;
    }

    try {
        const page = await searchEscalations(params);
        renderEscalations(page.content || page);
    } catch (err) {
        const tbody = document.getElementById('tbody-escalations');
        if (tbody) tbody.innerHTML = `<tr><td colspan="11" style="text-align: center; color: #ef4444; padding: 24px;">Failed to load escalations: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderEscalations(list) {
    const tbody = document.getElementById('tbody-escalations');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="11" style="text-align: center; color: #94a3b8; padding: 24px;">No escalations found in this queue.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(e => `
        <tr style="cursor: pointer;" onclick="window.openEscalationDrawer(${e.id})">
            <td><strong style="color: #fbbf24;">${escapeHtml(e.escalationReference)}</strong></td>
            <td>${escapeHtml(e.caseReference || '-')}</td>
            <td>${escapeHtml(e.companyName || '-')}</td>
            <td><span style="font-size: 11px; color: #94a3b8;">${escapeHtml(e.category)}</span></td>
            <td><span class="badge badge-${escapeHtml(e.priority.toLowerCase().replace('_', '-'))}">${escapeHtml(e.priority)}</span></td>
            <td><span class="badge badge-${escapeHtml(e.status.toLowerCase().replace('_', '-'))}">${escapeHtml(e.status)}</span></td>
            <td>${escapeHtml(e.currentOwnerName || '<em style="color:#f59e0b">Unassigned</em>')}</td>
            <td><span style="font-size: 11px;">${escapeHtml(e.acknowledgementStatus)}</span></td>
            <td>${e.isDeadlineBreached ? '<span class="badge badge-breach">BREACHED</span>' : (e.targetResponseAt ? formatTime(e.targetResponseAt) : '-')}</td>
            <td>${e.incidentReference ? `<span style="color:#06b6d4; font-weight:600;">${escapeHtml(e.incidentReference)}</span>` : '<span style="color:#64748b;">None</span>'}</td>
            <td><button class="btn btn-sm btn-outline" onclick="event.stopPropagation(); window.openEscalationDrawer(${e.id})">Inspect</button></td>
        </tr>
    `).join('');
}

async function loadComplaints() {
    try {
        const page = await searchComplaints();
        renderComplaints(page.content || page);
    } catch (err) {
        const tbody = document.getElementById('tbody-complaints');
        if (tbody) tbody.innerHTML = `<tr><td colspan="11" style="text-align: center; color: #ef4444; padding: 24px;">Failed to load complaints: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderComplaints(list) {
    const tbody = document.getElementById('tbody-complaints');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="11" style="text-align: center; color: #94a3b8; padding: 24px;">No executive complaints recorded.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(c => `
        <tr>
            <td><strong style="color: #c084fc;">${escapeHtml(c.complaintReference)}</strong></td>
            <td>${escapeHtml(c.subject)}</td>
            <td>${escapeHtml(c.companyName || '-')}</td>
            <td>${escapeHtml(c.customerContactName || '-')} (${escapeHtml(c.customerContactTitle || 'VIP')})</td>
            <td>${escapeHtml(c.category)}</td>
            <td>${escapeHtml(c.intakeSource)}</td>
            <td><span class="badge badge-confidential">${escapeHtml(c.confidentialityLevel)}</span></td>
            <td><span class="badge badge-${escapeHtml(c.status.toLowerCase())}">${escapeHtml(c.status)}</span></td>
            <td>${escapeHtml(c.assignedManagerName || '-')}</td>
            <td>${formatTime(c.dateReceived)}</td>
            <td><button class="btn btn-sm btn-outline" onclick="window.openOutcomeModal(${c.id})">Outcome</button></td>
        </tr>
    `).join('');
}

async function loadDecisions() {
    try {
        const overview = await fetchWorkspaceOverview();
        renderDecisions(overview.recentDecisions || []);
    } catch (err) {
        const tbody = document.getElementById('tbody-decisions');
        if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #ef4444; padding: 24px;">Failed to load decisions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderDecisions(list) {
    const tbody = document.getElementById('tbody-decisions');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8; padding: 24px;">No managerial decisions recorded.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(d => `
        <tr>
            <td><strong style="color: #f472b6;">${escapeHtml(d.decisionReference)}</strong></td>
            <td><span class="badge badge-p2">${escapeHtml(d.decisionType)}</span></td>
            <td><strong>${escapeHtml(d.title)}</strong><br><span style="font-size: 12px; color: #94a3b8;">${escapeHtml(d.rationale)}</span></td>
            <td>${escapeHtml(d.decisionMakerName)} (${escapeHtml(d.decisionMakerRole || 'Manager')})</td>
            <td><span class="badge badge-resolved">${escapeHtml(d.decisionStatus)}</span></td>
            <td>${formatTime(d.createdAt)}</td>
            <td>${d.escalationId ? 'Escalation #' + d.escalationId : (d.complaintId ? 'Complaint #' + d.complaintId : 'Global')}</td>
        </tr>
    `).join('');
}

// ============================================================================
// Escalation Drawer & Details
// ============================================================================

window.openEscalationDrawer = async function(id) {
    try {
        const esc = await fetchEscalationById(id);
        currentEscalation = esc;

        setText('drawer-title', esc.escalationReference);
        setText('drawer-subtitle', `Case: ${esc.caseReference} • Company: ${esc.companyName || 'N/A'}`);
        setText('drawer-badge-status', esc.status);
        setText('drawer-badge-priority', esc.priority);

        const breachBadge = document.getElementById('drawer-badge-breach');
        if (breachBadge) breachBadge.style.display = esc.isDeadlineBreached ? 'inline-block' : 'none';

        setText('det-case-ref', `${esc.caseReference} (${esc.caseTitle || 'Support Ticket'})`);
        setText('det-company', esc.companyName || 'N/A');
        setText('det-category', esc.category);
        setText('det-owner', esc.currentOwnerName ? `${esc.currentOwnerName} (${esc.acknowledgementStatus})` : 'Unassigned');
        setText('det-manager', esc.assignedManagerName || 'None assigned');

        if (esc.incidentReference) {
            setText('det-incident-link', `${esc.incidentReference} [${esc.incidentSeverity || 'SEV2'}] - ${esc.incidentStatus || 'ACTIVE'}`);
        } else {
            setText('det-incident-link', 'None');
        }

        setText('det-reason', esc.reason);

        const wrapRes = document.getElementById('wrap-resolution');
        if (wrapRes) {
            if (esc.resolutionSummary) {
                wrapRes.style.display = 'block';
                setText('det-resolution-summary', esc.resolutionSummary);
            } else {
                wrapRes.style.display = 'none';
            }
        }

        // Render sub-collections
        renderOwnershipHistory(esc.ownershipHistory || []);
        renderDeadlines(esc.deadlines || []);
        renderNotes(esc.internalNotes || []);
        renderTimeline(esc.timelineEvents || []);

        // Fetch decisions for this escalation
        fetchDecisionsByEscalation(esc.id).then(renderEscalationDecisions).catch(() => {});

        document.getElementById('drawer-backdrop').style.display = 'flex';
    } catch (err) {
        showToast('Failed to load escalation: ' + err.message, 'error');
    }
};

function closeDrawer() {
    document.getElementById('drawer-backdrop').style.display = 'none';
    currentEscalation = null;
}

function renderOwnershipHistory(list) {
    const tbody = document.getElementById('tbody-ownership-history');
    if (!tbody) return;
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8;">No handoff history recorded.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(h => `
        <tr>
            <td><span class="badge badge-p3">${escapeHtml(h.handoffType)}</span></td>
            <td>${escapeHtml(h.previousOwnerName || 'Unassigned')}</td>
            <td><strong>${escapeHtml(h.newOwnerName)}</strong></td>
            <td>${escapeHtml(h.handoffReason)}<br><small style="color:#94a3b8;">${escapeHtml(h.pendingTasks || '')}</small></td>
            <td>${escapeHtml(h.requesterName)}</td>
            <td>${h.isAcknowledged ? '<span style="color:#10b981;">Yes</span>' : '<span style="color:#f59e0b;">Pending</span>'}</td>
            <td>${formatTime(h.assignedAt)}</td>
        </tr>
    `).join('');
}

function renderDeadlines(list) {
    const tbody = document.getElementById('tbody-deadlines');
    if (!tbody) return;
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8;">No deadlines defined.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(d => `
        <tr>
            <td><strong>${escapeHtml(d.deadlineType)}</strong></td>
            <td>${formatTime(d.targetDeadlineAt)}</td>
            <td>${d.actualCompletedAt ? formatTime(d.actualCompletedAt) : '<em style="color:#94a3b8;">Pending</em>'}</td>
            <td><span class="badge badge-${d.status === 'BREACHED' ? 'breach' : (d.status === 'MET' ? 'resolved' : 'submitted')}">${escapeHtml(d.status)}</span></td>
            <td>${d.breachMinutes > 0 ? `<span style="color:#ef4444; font-weight:700;">+${d.breachMinutes}m</span>` : '0m'}</td>
            <td>${formatTime(d.lastEvaluatedAt)}</td>
        </tr>
    `).join('');
}

function renderNotes(list) {
    const tbody = document.getElementById('tbody-notes');
    if (!tbody) return;
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: #94a3b8;">No notes added.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(n => `
        <tr>
            <td>${escapeHtml(n.noteType)}</td>
            <td>${n.isConfidential ? '<span class="badge badge-confidential">Confidential</span>' : 'Standard'}</td>
            <td style="line-height:1.5;">${escapeHtml(n.content)}</td>
            <td>${escapeHtml(n.authorName)} (${escapeHtml(n.authorRole || 'Staff')})</td>
            <td>${formatTime(n.createdAt)}</td>
        </tr>
    `).join('');
}

function renderTimeline(list) {
    const tbody = document.getElementById('tbody-timeline');
    if (!tbody) return;
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: #94a3b8;">No events recorded.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(t => `
        <tr>
            <td><strong>${escapeHtml(t.eventType)}</strong></td>
            <td>${t.previousState ? `${escapeHtml(t.previousState)} &rarr; ` : ''}${escapeHtml(t.newState || '')}</td>
            <td>${escapeHtml(t.summary)}</td>
            <td>${escapeHtml(t.actorName)}</td>
            <td>${formatTime(t.createdAt)}</td>
        </tr>
    `).join('');
}

function renderEscalationDecisions(list) {
    const tbody = document.getElementById('tbody-escalation-decisions');
    if (!tbody) return;
    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8;">No decisions recorded.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(d => `
        <tr>
            <td><strong style="color:#f472b6;">${escapeHtml(d.decisionReference)}</strong></td>
            <td>${escapeHtml(d.decisionType)}</td>
            <td><strong>${escapeHtml(d.title)}</strong>: ${escapeHtml(d.rationale)}</td>
            <td><span class="badge badge-resolved">${escapeHtml(d.decisionStatus)}</span></td>
            <td>${escapeHtml(d.decisionMakerName)}</td>
            <td>${formatTime(d.createdAt)}</td>
        </tr>
    `).join('');
}

async function handleAcknowledge() {
    if (!currentEscalation) return;
    try {
        const updated = await acknowledgeEscalation(currentEscalation.id, { acknowledgementNote: 'Acknowledged via workspace' });
        showToast('Escalation acknowledged', 'success');
        openEscalationDrawer(updated.id);
        loadMetrics();
        loadQueue(currentQueue);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadEscalationNotes(id) {
    try {
        const notes = await fetchEscalationNotes(id);
        renderNotes(notes);
    } catch (_) {}
}

window.openOutcomeModal = function(id) {
    currentComplaint = { id };
    openModal('modal-complaint-outcome');
};

// ============================================================================
// Modal Utilities
// ============================================================================

function openModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) modal.style.display = 'flex';
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (modal) {
        modal.style.display = 'none';
        const form = modal.querySelector('form');
        if (form) form.reset();
    }
}

// ============================================================================
// General Helpers
// ============================================================================

function setText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val !== null && val !== undefined ? String(val) : '';
}

function showToast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    if (!container) return;
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => {
        toast.remove();
    }, 4000);
}

function formatTime(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return d.toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch (_) {
        return isoStr;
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

function debounce(fn, delay) {
    let t;
    return (...args) => {
        clearTimeout(t);
        t = setTimeout(() => fn(...args), delay);
    };
}
