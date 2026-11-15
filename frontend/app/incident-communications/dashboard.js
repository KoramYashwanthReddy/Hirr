/**
 * Incident Communications, Service Status & Recovery Updates Controller
 * Module 79 — HirrApp Enterprise Platform
 */

import * as api from './dashboard.api.js';

let currentQueue = 'ALL';
let currentCommunications = [];
let currentRecoveryUpdates = [];
let currentServiceStatuses = [];
let selectedCommunication = null;

document.addEventListener('DOMContentLoaded', () => {
    init();
});

export async function init() {
    setupEventListeners();
    setupFormHandlers();
    await loadMetrics();
    await loadQueue(currentQueue);
}

function setupEventListeners() {
    // Queue tabs
    document.querySelectorAll('#queue-tabs .tab-pill').forEach(btn => {
        btn.addEventListener('click', (e) => {
            document.querySelectorAll('#queue-tabs .tab-pill').forEach(b => b.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentQueue = e.currentTarget.getAttribute('data-queue');
            loadQueue(currentQueue);
        });
    });

    // Drawer tabs
    document.querySelectorAll('.drawer-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.drawer-tab').forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.drawer-pane').forEach(p => p.style.display = 'none');
            e.currentTarget.classList.add('active');
            const targetPaneId = e.currentTarget.getAttribute('data-drawer-tab').replace('tab-', 'pane-');
            const pane = document.getElementById(targetPaneId);
            if (pane) pane.style.display = 'block';
        });
    });

    // Drawer close button
    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    if (btnCloseDrawer) {
        btnCloseDrawer.addEventListener('click', closeDrawer);
    }
    const drawerBackdrop = document.getElementById('drawer-backdrop');
    if (drawerBackdrop) {
        drawerBackdrop.addEventListener('click', (e) => {
            if (e.target === drawerBackdrop) closeDrawer();
        });
    }

    // Modal openers
    bindClick('btn-open-create-draft', () => openModal('modal-create-draft'));
    bindClick('btn-open-create-recovery', () => openModal('modal-create-recovery'));
    bindClick('btn-open-service-status', () => openModal('modal-update-service-status'));
    bindClick('btn-refresh-queue', () => {
        loadMetrics();
        loadQueue(currentQueue);
    });

    // Drawer action buttons
    bindClick('drawer-btn-submit', () => handleDrawerSubmitForApproval());
    bindClick('drawer-btn-review', () => handleDrawerReviewApproval());
    bindClick('drawer-btn-publish', () => handleDrawerPublish());
    bindClick('drawer-btn-withdraw', () => handleDrawerWithdraw());
    bindClick('drawer-btn-correct', () => handleDrawerCorrect());

    // Modal close buttons
    document.querySelectorAll('.btn-modal-close').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const modal = e.target.closest('.modal-backdrop');
            if (modal) modal.style.display = 'none';
        });
    });

    // Filter changes
    const filterType = document.getElementById('filter-type');
    if (filterType) filterType.addEventListener('change', () => loadQueue(currentQueue));
    const filterVis = document.getElementById('filter-visibility');
    if (filterVis) filterVis.addEventListener('change', () => loadQueue(currentQueue));
    const searchInput = document.getElementById('search-input');
    if (searchInput) searchInput.addEventListener('input', debounce(() => loadQueue(currentQueue), 300));
}

function setupFormHandlers() {
    // 1. Create Draft Form
    const formDraft = document.getElementById('form-create-draft');
    if (formDraft) {
        formDraft.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const data = {
                    incidentId: parseInt(document.getElementById('draft-incident-id').value, 10),
                    incidentReference: document.getElementById('draft-incident-ref').value,
                    communicationType: document.getElementById('draft-type').value,
                    title: document.getElementById('draft-title').value,
                    messageBody: document.getElementById('draft-message-body').value,
                    intendedAudience: document.getElementById('draft-audience').value,
                    visibility: document.getElementById('draft-visibility').value,
                    estimatedNextUpdateAt: document.getElementById('draft-next-update').value || null
                };
                await api.createCommunicationDraft(data);
                closeModal('modal-create-draft');
                formDraft.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                showToast('Incident communication draft created successfully', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 2. Review Approval Form
    const formReview = document.getElementById('form-review-approval');
    if (formReview) {
        formReview.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const id = parseInt(document.getElementById('approval-comm-id').value, 10);
                const data = {
                    decision: document.getElementById('approval-decision').value,
                    approvalNotes: document.getElementById('approval-notes').value,
                    rejectionReason: document.getElementById('approval-rejection-reason').value
                };
                await api.reviewApproval(id, data);
                closeModal('modal-review-approval');
                formReview.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                if (selectedCommunication && selectedCommunication.id === id) {
                    const updated = await api.fetchCommunicationById(id);
                    openDrawer(updated);
                }
                showToast('Review decision recorded successfully', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 3. Publish Form
    const formPublish = document.getElementById('form-publish');
    if (formPublish) {
        formPublish.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const id = parseInt(document.getElementById('publish-comm-id').value, 10);
                const schedVal = document.getElementById('publish-scheduled-at').value;
                const data = {
                    scheduledPublishAt: schedVal || null,
                    dispatchNotificationsImmediately: true
                };
                await api.publishCommunication(id, data);
                closeModal('modal-publish');
                formPublish.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                if (selectedCommunication && selectedCommunication.id === id) {
                    const updated = await api.fetchCommunicationById(id);
                    openDrawer(updated);
                }
                showToast('Communication published successfully', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 4. Withdraw Form
    const formWithdraw = document.getElementById('form-withdraw');
    if (formWithdraw) {
        formWithdraw.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const id = parseInt(document.getElementById('withdraw-comm-id').value, 10);
                const data = {
                    reason: document.getElementById('withdraw-reason').value
                };
                await api.withdrawCommunication(id, data);
                closeModal('modal-withdraw');
                formWithdraw.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                if (selectedCommunication && selectedCommunication.id === id) {
                    const updated = await api.fetchCommunicationById(id);
                    openDrawer(updated);
                }
                showToast('Communication withdrawn from broadcast', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 5. Correct Form
    const formCorrect = document.getElementById('form-correct');
    if (formCorrect) {
        formCorrect.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const id = parseInt(document.getElementById('correct-comm-id').value, 10);
                const data = {
                    title: document.getElementById('correct-title').value,
                    messageBody: document.getElementById('correct-body').value,
                    correctionSummary: document.getElementById('correct-summary').value
                };
                await api.correctCommunication(id, data);
                closeModal('modal-correct');
                formCorrect.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                showToast('Corrected communication draft created', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 6. Recovery Update Form
    const formRecovery = document.getElementById('form-create-recovery');
    if (formRecovery) {
        formRecovery.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const data = {
                    incidentId: parseInt(document.getElementById('recovery-incident-id').value, 10),
                    incidentReference: document.getElementById('recovery-incident-ref').value,
                    recoveryStage: document.getElementById('recovery-stage').value,
                    summary: document.getElementById('recovery-summary').value,
                    mitigationsConfirmed: document.getElementById('recovery-mitigations').value,
                    verificationStatus: document.getElementById('recovery-verification').value,
                    visibility: document.getElementById('recovery-visibility').value
                };
                await api.createRecoveryUpdate(data);
                closeModal('modal-create-recovery');
                formRecovery.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                showToast('Recovery update logged', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }

    // 7. Service Status Form
    const formStatus = document.getElementById('form-update-service-status');
    if (formStatus) {
        formStatus.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const svcName = document.getElementById('status-service-name').value;
                const data = {
                    serviceName: svcName,
                    serviceDisplayName: svcName.replace('_', ' '),
                    currentStatus: document.getElementById('status-current-status').value,
                    statusSummary: document.getElementById('status-summary-note').value,
                    visibility: 'PUBLIC_STATUS'
                };
                await api.updateServiceStatus(data);
                closeModal('modal-update-service-status');
                formStatus.reset();
                await loadMetrics();
                await loadQueue(currentQueue);
                showToast('Component status updated', 'success');
            } catch (err) {
                showToast(err.message, 'error');
            }
        });
    }
}

export async function loadMetrics() {
    try {
        const metrics = await api.fetchWorkspaceMetrics();
        setText('kpi-total-drafts', metrics.totalDrafts);
        setText('kpi-pending-approval', metrics.pendingApproval);
        setText('kpi-approved-unpublished', metrics.approvedUnpublished);
        setText('kpi-total-published', metrics.publishedTotal);
        setText('kpi-scheduled-pubs', metrics.scheduledPublications);
        setText('kpi-active-recovery', metrics.activeRecoveryUpdates);
        setText('kpi-degraded-services', metrics.degradedServicesCount);
        setText('kpi-failed-deliveries', metrics.failedDeliveriesCount);

        setText('count-tab-pending', metrics.pendingApproval);
    } catch (err) {
        console.error('Failed to load metrics', err);
    }
}

export async function loadQueue(queue) {
    hideAllViews();
    const typeFilter = document.getElementById('filter-type')?.value || '';
    const visFilter = document.getElementById('filter-visibility')?.value || '';
    const query = document.getElementById('search-input')?.value || '';

    if (queue === 'RECOVERY_UPDATES') {
        document.getElementById('view-recovery-updates').style.display = 'block';
        await loadRecoveryUpdates();
    } else if (queue === 'SERVICE_STATUSES') {
        document.getElementById('view-service-statuses').style.display = 'block';
        await loadServiceStatuses();
    } else if (queue === 'DELIVERY_RECORDS') {
        document.getElementById('view-delivery-records').style.display = 'block';
    } else {
        document.getElementById('view-communications').style.display = 'block';
        let statusParam = null;
        if (queue === 'DRAFTS') statusParam = 'DRAFT';
        else if (queue === 'PENDING_APPROVAL') statusParam = 'PENDING_APPROVAL';
        else if (queue === 'PUBLISHED') statusParam = 'PUBLISHED';
        else if (queue === 'SCHEDULED') statusParam = 'SCHEDULED';

        try {
            const page = await api.searchCommunications({
                status: statusParam,
                type: typeFilter,
                visibility: visFilter,
                query: query
            });
            currentCommunications = page.content || [];
            setText('count-tab-all', page.totalElements || currentCommunications.length);
            renderCommunications(currentCommunications);
        } catch (err) {
            console.error('Failed to search communications', err);
        }
    }
}

function renderCommunications(list) {
    const tbody = document.getElementById('tbody-communications');
    if (!tbody) return;
    if (list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94a3b8; padding: 24px;">No communications found matching criteria.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(c => `
        <tr style="cursor: pointer;" onclick="window.viewComm(${c.id})">
            <td style="font-weight: 700; color: #38bdf8;">${c.communicationReference}</td>
            <td style="color: #cbd5e1;">${c.incidentReference}</td>
            <td>
                <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(c.title)}</div>
                <div style="font-size: 11px; color: #64748b;">${c.communicationType}</div>
            </td>
            <td>
                <span class="badge ${getVisibilityBadgeClass(c.visibility)}">${c.visibility}</span>
                <span style="font-size: 11px; color: #64748b; margin-left: 4px;">&bull; ${c.intendedAudience}</span>
            </td>
            <td><span class="badge ${getStatusBadgeClass(c.lifecycleStatus)}">${c.lifecycleStatus}</span></td>
            <td style="color: #cbd5e1;">${escapeHtml(c.authorName || '-')}</td>
            <td style="font-weight: 700; color: #e2e8f0;">v${c.currentVersion}</td>
            <td style="font-size: 12px; color: #94a3b8;">${formatTime(c.publishedAt || c.scheduledPublishAt || c.createdAt)}</td>
            <td>
                <button type="button" class="ticket-btn ticket-btn-secondary" style="padding: 4px 8px; font-size: 11px;" onclick="event.stopPropagation(); window.viewComm(${c.id})">Inspect</button>
            </td>
        </tr>
    `).join('');
}

async function loadRecoveryUpdates() {
    try {
        const page = await api.searchRecoveryUpdates();
        currentRecoveryUpdates = page.content || [];
        const tbody = document.getElementById('tbody-recovery-updates');
        if (!tbody) return;
        if (currentRecoveryUpdates.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94a3b8; padding: 24px;">No recovery updates recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = currentRecoveryUpdates.map(r => `
            <tr>
                <td style="font-weight: 700; color: #a855f7;">${r.recoveryUpdateReference}</td>
                <td style="color: #cbd5e1;">${r.incidentReference}</td>
                <td style="font-weight: 600; color: #f8fafc;">${r.recoveryStage}</td>
                <td style="color: #cbd5e1; max-width: 300px;">${escapeHtml(r.summary)}</td>
                <td><span class="badge" style="background:#1e293b;">${r.verificationStatus}</span></td>
                <td><span class="badge ${getVisibilityBadgeClass(r.visibility)}">${r.visibility}</span></td>
                <td><span class="badge ${getStatusBadgeClass(r.status)}">${r.status}</span></td>
                <td style="font-size: 12px; color: #94a3b8;">${r.isEstimateExplicitlyUnknown ? 'Unknown (Explicit)' : formatTime(r.estimatedResolutionTime)}</td>
                <td>
                    ${r.status === 'DRAFT' ? `<button type="button" class="ticket-btn ticket-btn-primary" style="padding: 4px 8px; font-size: 11px;" onclick="window.publishRec(${r.id})">Publish</button>` : ''}
                </td>
            </tr>
        `).join('');
    } catch (err) {
        console.error('Failed to load recovery updates', err);
    }
}

async function loadServiceStatuses() {
    try {
        currentServiceStatuses = await api.fetchServiceStatuses();
        const tbody = document.getElementById('tbody-service-statuses');
        if (!tbody) return;
        if (currentServiceStatuses.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94a3b8; padding: 24px;">No component services configured.</td></tr>';
            return;
        }

        tbody.innerHTML = currentServiceStatuses.map(s => `
            <tr>
                <td style="font-weight: 700; color: #38bdf8;">${s.serviceName}</td>
                <td style="font-weight: 600; color: #f8fafc;">${s.serviceDisplayName}</td>
                <td><span class="badge ${getServiceStatusBadgeClass(s.currentStatus)}">${s.currentStatus}</span></td>
                <td style="color: #cbd5e1;">${escapeHtml(s.statusSummary || '-')}</td>
                <td style="color: #94a3b8;">${s.incidentReference || 'None'}</td>
                <td><span class="badge ${getVisibilityBadgeClass(s.visibility)}">${s.visibility}</span></td>
                <td style="font-size: 12px; color: #94a3b8;">${formatTime(s.lastReportedAt)}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary" style="padding: 4px 8px; font-size: 11px;" onclick="window.editService('${s.serviceName}')">Edit</button>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        console.error('Failed to load service statuses', err);
    }
}

export function openDrawer(comm) {
    selectedCommunication = comm;
    const drawer = document.getElementById('drawer-backdrop');
    if (!drawer) return;

    setText('drawer-ref', comm.communicationReference);
    setText('drawer-incident-ref', `Incident: ${comm.incidentReference} (${comm.incidentSeverity || 'SEV2'} &bull; ${comm.incidentStatus || 'DECLARED'})`);
    setText('drawer-title', comm.title);
    setText('drawer-body', comm.messageBody);
    setText('drawer-author', `${comm.authorName} (${comm.authorRole || 'Author'})`);
    setText('drawer-approver', comm.approverName ? `${comm.approverName} at ${formatTime(comm.approvedAt)}` : 'None (Pending Review)');
    setText('drawer-audience', `${comm.intendedAudience} &bull; ${comm.visibility}`);
    setText('drawer-next-update', comm.estimatedNextUpdateAt ? formatTime(comm.estimatedNextUpdateAt) : 'None Specified');

    // Status badges
    const bStatus = document.getElementById('drawer-badge-status');
    if (bStatus) {
        bStatus.className = `badge ${getStatusBadgeClass(comm.lifecycleStatus)}`;
        bStatus.textContent = comm.lifecycleStatus;
    }
    const bVis = document.getElementById('drawer-badge-visibility');
    if (bVis) {
        bVis.className = `badge ${getVisibilityBadgeClass(comm.visibility)}`;
        bVis.textContent = comm.visibility;
    }

    // Action button states
    toggleVisibility('drawer-btn-submit', comm.lifecycleStatus === 'DRAFT' || comm.lifecycleStatus === 'REJECTED');
    toggleVisibility('drawer-btn-review', comm.lifecycleStatus === 'PENDING_APPROVAL');
    toggleVisibility('drawer-btn-publish', comm.lifecycleStatus === 'APPROVED' || comm.lifecycleStatus === 'SCHEDULED');
    toggleVisibility('drawer-btn-withdraw', comm.lifecycleStatus === 'PUBLISHED');
    toggleVisibility('drawer-btn-correct', comm.lifecycleStatus === 'PUBLISHED');

    // Populate versions tab
    const verList = document.getElementById('drawer-versions-list');
    if (verList && comm.versions) {
        verList.innerHTML = comm.versions.map(v => `
            <div style="background: #1e293b; padding: 12px; border-radius: 6px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                    <span style="font-weight: 700; color: #38bdf8;">Revision v${v.versionNumber}</span>
                    <span style="font-size: 11px; color: #94a3b8;">${formatTime(v.createdAt)}</span>
                </div>
                <div style="font-size: 12px; color: #cbd5e1; margin-bottom: 4px;"><strong>${escapeHtml(v.title)}</strong></div>
                <div style="font-size: 11px; color: #64748b;">${escapeHtml(v.changeSummary || 'No summary')} &bull; by ${escapeHtml(v.authorName)}</div>
            </div>
        `).join('');
    }

    // Populate approvals tab
    const appList = document.getElementById('drawer-approvals-list');
    if (appList && comm.approvals) {
        appList.innerHTML = comm.approvals.map(a => `
            <div style="background: #1e293b; padding: 12px; border-radius: 6px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                    <span style="font-weight: 700; color: ${a.decision === 'APPROVED' ? '#34d399' : '#f87171'};">${a.decision} (v${a.versionNumber})</span>
                    <span style="font-size: 11px; color: #94a3b8;">${formatTime(a.decidedAt)}</span>
                </div>
                <div style="font-size: 12px; color: #cbd5e1;">${escapeHtml(a.decisionNotes || 'No notes')}</div>
                <div style="font-size: 11px; color: #64748b; margin-top: 4px;">Reviewer: ${escapeHtml(a.reviewerName)} (${a.reviewerRole || 'Reviewer'})</div>
            </div>
        `).join('');
    }

    // Populate deliveries tab
    const delList = document.getElementById('drawer-deliveries-list');
    if (delList && comm.deliveryRecords) {
        delList.innerHTML = comm.deliveryRecords.map(d => `
            <div style="background: #1e293b; padding: 12px; border-radius: 6px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                    <span style="font-weight: 700; color: #38bdf8;">${d.deliveryChannel} &rarr; ${d.recipientTarget}</span>
                    <span class="badge ${d.deliveryStatus === 'DELIVERED' ? 'badge-approved' : 'badge-rejected'}">${d.deliveryStatus}</span>
                </div>
                <div style="font-size: 11px; color: #94a3b8;">Message ID: ${d.providerMessageId || '-'} &bull; Code: ${d.providerResponseCode || '-'}</div>
            </div>
        `).join('');
    }

    drawer.style.display = 'flex';
}

export function closeDrawer() {
    const drawer = document.getElementById('drawer-backdrop');
    if (drawer) drawer.style.display = 'none';
    selectedCommunication = null;
}

// Drawer action handlers
function handleDrawerSubmitForApproval() {
    if (!selectedCommunication) return;
    if (confirm(`Submit ${selectedCommunication.communicationReference} for approval?`)) {
        api.submitForApproval(selectedCommunication.id)
            .then(updated => {
                openDrawer(updated);
                loadMetrics();
                loadQueue(currentQueue);
                showToast('Draft submitted for managerial approval', 'success');
            })
            .catch(err => showToast(err.message, 'error'));
    }
}

function handleDrawerReviewApproval() {
    if (!selectedCommunication) return;
    document.getElementById('approval-comm-id').value = selectedCommunication.id;
    openModal('modal-review-approval');
}

function handleDrawerPublish() {
    if (!selectedCommunication) return;
    document.getElementById('publish-comm-id').value = selectedCommunication.id;
    openModal('modal-publish');
}

function handleDrawerWithdraw() {
    if (!selectedCommunication) return;
    document.getElementById('withdraw-comm-id').value = selectedCommunication.id;
    openModal('modal-withdraw');
}

function handleDrawerCorrect() {
    if (!selectedCommunication) return;
    document.getElementById('correct-comm-id').value = selectedCommunication.id;
    document.getElementById('correct-title').value = `[CORRECTION] ${selectedCommunication.title}`;
    document.getElementById('correct-body').value = selectedCommunication.messageBody;
    openModal('modal-correct');
}

// Global window helpers for inline click bindings
window.viewComm = async function(id) {
    try {
        const comm = await api.fetchCommunicationById(id);
        openDrawer(comm);
    } catch (err) {
        showToast(err.message, 'error');
    }
};

window.publishRec = async function(id) {
    if (confirm('Publish this recovery update to its designated audience?')) {
        try {
            await api.publishRecoveryUpdate(id, {});
            await loadQueue('RECOVERY_UPDATES');
            showToast('Recovery update published', 'success');
        } catch (err) {
            showToast(err.message, 'error');
        }
    }
};

window.editService = function(name) {
    const s = currentServiceStatuses.find(item => item.serviceName === name);
    if (s) {
        document.getElementById('status-service-name').value = s.serviceName;
        document.getElementById('status-current-status').value = s.currentStatus;
        document.getElementById('status-summary-note').value = s.statusSummary || '';
        openModal('modal-update-service-status');
    }
};

function openModal(id) {
    const el = document.getElementById(id);
    if (el) el.style.display = 'flex';
}

function closeModal(id) {
    const el = document.getElementById(id);
    if (el) el.style.display = 'none';
}

function hideAllViews() {
    document.querySelectorAll('.queue-view').forEach(v => v.style.display = 'none');
}

function getVisibilityBadgeClass(v) {
    switch (v) {
        case 'INTERNAL_ONLY': return 'badge-internal';
        case 'AFFECTED_CUSTOMERS': return 'badge-affected';
        case 'AUTHENTICATED_CUSTOMERS': return 'badge-authenticated';
        case 'PUBLIC_STATUS': return 'badge-public';
        default: return 'badge-internal';
    }
}

function getStatusBadgeClass(s) {
    switch (s) {
        case 'DRAFT': return 'badge-draft';
        case 'PENDING_APPROVAL': return 'badge-pending';
        case 'APPROVED': return 'badge-approved';
        case 'PUBLISHED': return 'badge-published';
        case 'SCHEDULED': return 'badge-scheduled';
        case 'REJECTED': return 'badge-rejected';
        case 'WITHDRAWN': return 'badge-withdrawn';
        case 'CORRECTED': return 'badge-corrected';
        default: return 'badge-draft';
    }
}

function getServiceStatusBadgeClass(s) {
    switch (s) {
        case 'OPERATIONAL': return 'badge-operational';
        case 'DEGRADED_PERFORMANCE': return 'badge-degraded';
        case 'PARTIAL_OUTAGE': return 'badge-partial-outage';
        case 'MAJOR_OUTAGE': return 'badge-major-outage';
        case 'UNDER_MAINTENANCE': return 'badge-maintenance';
        default: return 'badge-operational';
    }
}

function bindClick(id, fn) {
    const el = document.getElementById(id);
    if (el) el.addEventListener('click', fn);
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text !== null && text !== undefined ? text : '-';
}

function toggleVisibility(id, visible) {
    const el = document.getElementById(id);
    if (el) el.style.display = visible ? 'inline-block' : 'none';
}

function formatTime(iso) {
    if (!iso) return '-';
    try {
        const d = new Date(iso);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch {
        return iso;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#039;');
}

function debounce(fn, delay) {
    let timer;
    return (...args) => {
        clearTimeout(timer);
        timer = setTimeout(() => fn(...args), delay);
    };
}

function showToast(msg, type = 'info') {
    alert(msg);
}

