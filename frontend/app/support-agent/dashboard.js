// Support Agent Workspace Controller
import { initSupportNav } from '../common/support-nav.js';
import { agentApi } from './dashboard.api.js';
import { renderMetricCard, WidgetState } from '../common/support-widgets.js';
import { storage } from '../../js/core/storage.js';

let activeReference = null;
let currentView = 'ALL';
let currentStatusFilter = 'ALL';
let searchQuery = '';
let pendingTransitionTarget = null;
let allLoadedTickets = [];

document.addEventListener('DOMContentLoaded', async () => {
    const isAuthorized = initSupportNav([
        'SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 
        'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR',
        'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST',
        'ESCALATION_MANAGER', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN'
    ], 'agent');
    if (!isAuthorized) return;

    setupStatusControls();
    setupInboxTabs();
    setupFilters();
    setupDrawerControls();
    setupLifecycleActions();
    setupEscalationControls();
    setupTabSwitching();
    setupAttachmentUpload();
    setupEmailDeliveryControls();
    setupLiveChatAgentControls();
    setupContinuityControls();
    setupDeliveryControls();
    setupSlaControls();
    setupSupportAdminControls();
    setupSupportManagerControls();
    setupCapacityRoutingControls();
    setupWorkflowConfigurationControls();
    setupKnowledgeBaseControls();
    setupTechnicalSupportWorkspace();
    setupBillingWorkspace();
    setupLogout();

    await refreshAgentWorkspace();
    await refreshLiveChats();
});

function setupStatusControls() {
    const statusSelect = document.getElementById('agent-status-select');
    const indicator = document.getElementById('agent-status-indicator');
    if (statusSelect) {
        agentApi.getMyAvailability().then(av => {
            if (av && av.status) {
                statusSelect.value = av.status;
                updateIndicatorColor(indicator, av.status);
            }
        }).catch(() => {});

        statusSelect.addEventListener('change', async () => {
            try {
                await agentApi.updateMyAvailability(statusSelect.value);
                updateIndicatorColor(indicator, statusSelect.value);
            } catch (err) {
                alert(`Failed to update availability: ${err.message}`);
            }
        });
    }
}

function updateIndicatorColor(indicator, status) {
    if (!indicator) return;
    if (status === 'AVAILABLE') indicator.style.background = '#10b981';
    else if (status === 'BUSY') indicator.style.background = '#f59e0b';
    else if (status === 'AWAY') indicator.style.background = '#eab308';
    else indicator.style.background = '#64748b';
}

function setupInboxTabs() {
    const tabs = document.querySelectorAll('#agent-inbox-view-tabs button');
    tabs.forEach(btn => {
        btn.addEventListener('click', async () => {
            tabs.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentView = btn.dataset.inboxView;
            filterAndRenderTickets();
        });
    });

    const refreshBtn = document.getElementById('btn-refresh-inbox');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', refreshAgentWorkspace);
    }
}

function setupFilters() {
    const searchInput = document.getElementById('input-search-tickets');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            searchQuery = e.target.value.toLowerCase().trim();
            filterAndRenderTickets();
        });
    }

    const statusFilter = document.getElementById('select-status-filter');
    if (statusFilter) {
        statusFilter.addEventListener('change', (e) => {
            currentStatusFilter = e.target.value;
            filterAndRenderTickets();
        });
    }
}

function setupTabSwitching() {
    const tabs = document.querySelectorAll('.ticket-detail-tabs button');
    tabs.forEach(btn => {
        btn.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            btn.classList.add('active');
            const targetId = btn.dataset.tabTarget;
            document.querySelectorAll('.ticket-tab-content').forEach(section => {
                section.style.display = (section.id === targetId) ? 'block' : 'none';
            });
        });
    });
}

function setupDrawerControls() {
    const closeBtn = document.getElementById('btn-close-ticket-detail');
    const drawer = document.getElementById('drawer-ticket-detail');
    if (closeBtn && drawer) {
        closeBtn.addEventListener('click', () => {
            drawer.style.display = 'none';
            activeReference = null;
            document.getElementById('drawer-conversation-messages').innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No messages yet.</div>';
            document.getElementById('container-internal-notes-list').innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No internal notes yet.</div>';
            document.getElementById('container-evidence-list').innerHTML = 'No attachments uploaded yet.';
            const emailList = document.getElementById('container-email-deliveries-list');
            if (emailList) emailList.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No email delivery records yet.</div>';
        });
    }

    const sendReplyBtn = document.getElementById('btn-send-agent-reply');
    if (sendReplyBtn) {
        sendReplyBtn.addEventListener('click', async () => {
            const input = document.getElementById('input-agent-reply-content');
            if (!input || !input.value.trim() || !activeReference) return;
            try {
                sendReplyBtn.disabled = true;
                await agentApi.postConversationMessage(activeReference, input.value.trim());
                input.value = '';
                await Promise.all([
                    loadTicketConversation(activeReference),
                    loadTicketEmailDeliveries(activeReference)
                ]);
            } catch (e) {
                alert(`Failed to send message: ${e.message}`);
            } finally {
                sendReplyBtn.disabled = false;
            }
        });
    }

    const saveNoteBtn = document.getElementById('btn-submit-internal-note');
    if (saveNoteBtn) {
        saveNoteBtn.addEventListener('click', async () => {
            const input = document.getElementById('input-internal-note-content');
            if (!input || !input.value.trim() || !activeReference) return;
            try {
                saveNoteBtn.disabled = true;
                await agentApi.postInternalNote(activeReference, input.value.trim());
                input.value = '';
                await loadInternalNotes(activeReference);
            } catch (e) {
                alert(`Failed to save internal note: ${e.message}`);
            } finally {
                saveNoteBtn.disabled = false;
            }
        });
    }

    // Saved reply insertion into customer reply composer
    const savedReplySelect = document.getElementById('select-saved-reply-customer');
    if (savedReplySelect) {
        savedReplySelect.addEventListener('change', () => {
            if (savedReplySelect.value) {
                const input = document.getElementById('input-agent-reply-content');
                if (input) input.value = (input.value ? input.value + '\n\n' : '') + savedReplySelect.value;
                savedReplySelect.value = '';
            }
        });
    }

    // Saved reply insertion into internal notes composer
    const noteReplySelect = document.getElementById('select-saved-reply-note');
    if (noteReplySelect) {
        noteReplySelect.addEventListener('change', () => {
            if (noteReplySelect.value) {
                const input = document.getElementById('input-internal-note-content');
                if (input) input.value = (input.value ? input.value + '\n\n' : '') + noteReplySelect.value;
                noteReplySelect.value = '';
            }
        });
    }
}

function setupLifecycleActions() {
    const modal = document.getElementById('modal-lifecycle-reason');
    const reasonInput = document.getElementById('modal-input-transition-reason');
    const confirmBtn = document.getElementById('btn-confirm-transition');
    const cancelBtn = document.getElementById('btn-cancel-transition');

    document.querySelectorAll('.btn-lifecycle-action').forEach(btn => {
        btn.addEventListener('click', () => {
            if (!activeReference) return;
            pendingTransitionTarget = btn.dataset.targetStatus;
            const titleEl = document.getElementById('modal-transition-title');
            if (titleEl) titleEl.textContent = `Transition to ${pendingTransitionTarget}`;
            if (reasonInput) reasonInput.value = '';
            if (modal) modal.style.display = 'flex';
        });
    });

    if (cancelBtn && modal) {
        cancelBtn.addEventListener('click', () => {
            modal.style.display = 'none';
            pendingTransitionTarget = null;
        });
    }

    if (confirmBtn && modal) {
        confirmBtn.addEventListener('click', async () => {
            if (!activeReference || !pendingTransitionTarget) return;
            try {
                confirmBtn.disabled = true;
                const reason = reasonInput ? reasonInput.value.trim() : '';
                await agentApi.transitionTicketStatus(activeReference, pendingTransitionTarget, reason);
                modal.style.display = 'none';
                pendingTransitionTarget = null;
                await openTicketDetail(activeReference);
                await refreshAgentWorkspace();
            } catch (err) {
                alert(`Transition failed: ${err.message}`);
            } finally {
                confirmBtn.disabled = false;
            }
        });
    }
}

function setupEscalationControls() {
    const toggleBtn = document.getElementById('btn-toggle-escalation-panel');
    const panel = document.getElementById('panel-escalation-reroute');
    const form = document.getElementById('form-escalate-case');
    const cancelBtn = document.getElementById('btn-cancel-escalation');

    if (toggleBtn && panel) {
        toggleBtn.addEventListener('click', async () => {
            const isHidden = panel.style.display === 'none';
            panel.style.display = isHidden ? 'block' : 'none';
            if (isHidden) {
                await loadQueuesDropdown();
            }
        });
    }

    if (cancelBtn && panel) {
        cancelBtn.addEventListener('click', () => {
            panel.style.display = 'none';
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activeReference) return;
            const queueSelect = document.getElementById('select-escalation-queue');
            const reasonInput = document.getElementById('input-escalation-reason');
            const feedback = document.getElementById('escalation-status-feedback');

            if (!queueSelect || !queueSelect.value) {
                alert('Please select an escalation queue.');
                return;
            }

            try {
                if (feedback) {
                    feedback.style.display = 'block';
                    feedback.style.color = '#38bdf8';
                    feedback.textContent = 'Submitting escalation...';
                }
                await agentApi.transferTicket(activeReference, queueSelect.value, reasonInput ? reasonInput.value : '');
                if (feedback) {
                    feedback.style.color = '#34d399';
                    feedback.textContent = 'Ticket escalated successfully.';
                }
                setTimeout(() => {
                    if (panel) panel.style.display = 'none';
                    if (feedback) feedback.style.display = 'none';
                }, 1500);
                await openTicketDetail(activeReference);
                await refreshAgentWorkspace();
            } catch (err) {
                if (feedback) {
                    feedback.style.color = '#ef4444';
                    feedback.textContent = `Escalation failed: ${err.message}`;
                }
            }
        });
    }
}

async function loadQueuesDropdown() {
    const queueSelect = document.getElementById('select-escalation-queue');
    if (!queueSelect) return;
    try {
        const queues = await agentApi.getQueues();
        queueSelect.innerHTML = '<option value="">-- Select Specialist Queue --</option>' +
            queues.map(q => `<option value="${q.id || q.queueId}">${escapeHtml(q.name || q.queueName || q.id)}</option>`).join('');
    } catch (_) {}
}

function setupAttachmentUpload() {
    const form = document.getElementById('form-upload-attachment');
    if (!form) return;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!activeReference) return;
        const fileInput = document.getElementById('input-attachment-file');
        const visibilitySelect = document.getElementById('select-attachment-visibility');
        const feedback = document.getElementById('upload-status-feedback');
        const submitBtn = document.getElementById('btn-submit-upload');

        if (!fileInput || !fileInput.files || fileInput.files.length === 0) {
            alert('Please select a file to upload.');
            return;
        }

        try {
            if (submitBtn) submitBtn.disabled = true;
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.color = '#38bdf8';
                feedback.textContent = 'Uploading...';
            }

            const file = fileInput.files[0];
            const visibility = visibilitySelect ? visibilitySelect.value : 'PUBLIC';
            await agentApi.uploadAttachment(activeReference, file, visibility);

            if (feedback) {
                feedback.style.color = '#34d399';
                feedback.textContent = 'Uploaded successfully!';
            }
            fileInput.value = '';
            setTimeout(() => { if (feedback) feedback.style.display = 'none'; }, 2000);
            await loadAttachments(activeReference);
        } catch (err) {
            if (feedback) {
                feedback.style.color = '#ef4444';
                feedback.textContent = `Upload failed: ${err.message}`;
            }
        } finally {
            if (submitBtn) submitBtn.disabled = false;
        }
    });
}

function setupLogout() {
    const logoutBtn = document.getElementById('btn-agent-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            try {
                localStorage.clear();
                sessionStorage.clear();
            } catch (_) {}
            window.location.href = '/auth/login/';
        });
    }
}

async function refreshAgentWorkspace() {
    await Promise.all([loadCounts(), loadAgentInbox(), loadSavedRepliesDropdown()]);
}

async function loadCounts() {
    const cardMe = document.getElementById('count-assigned-to-me')?.parentElement;
    const cardUnassigned = document.getElementById('count-unassigned')?.parentElement;
    const cardAwaiting = document.getElementById('count-awaiting-cust')?.parentElement;
    const cardUrgent = document.getElementById('count-urgent')?.parentElement;

    try {
        const counts = await agentApi.getAgentInboxCounts();
        
        renderMetricCard(cardMe, {
            title: 'Assigned To Me',
            value: counts.assignedToMe ?? 0,
            subtitle: 'Active cases in your queue',
            color: '#38bdf8',
            state: WidgetState.SUCCESS
        });
        renderMetricCard(cardUnassigned, {
            title: 'Unassigned Pool',
            value: counts.unassigned ?? 0,
            subtitle: 'Awaiting triage or assignment',
            color: '#94a3b8',
            state: WidgetState.SUCCESS
        });
        renderMetricCard(cardAwaiting, {
            title: 'Awaiting Customer',
            value: counts.waitingCustomer ?? 0,
            subtitle: 'Pending requester follow-up',
            color: '#f59e0b',
            state: WidgetState.SUCCESS
        });
        renderMetricCard(cardUrgent, {
            title: 'High / Critical Priority',
            value: counts.highPriority ?? 0,
            subtitle: 'Urgent action required',
            color: '#ef4444',
            state: WidgetState.SUCCESS
        });

        const capacityPill = document.getElementById('agent-capacity-pill');
        if (capacityPill) {
            capacityPill.textContent = `Workload: ${counts.assignedToMe || 0}/5`;
        }
    } catch (err) {
        renderMetricCard(cardMe, { title: 'Assigned To Me', state: WidgetState.ERROR, errorMessage: 'Failed' });
        renderMetricCard(cardUnassigned, { title: 'Unassigned Pool', state: WidgetState.ERROR, errorMessage: 'Failed' });
        renderMetricCard(cardAwaiting, { title: 'Awaiting Customer', state: WidgetState.ERROR, errorMessage: 'Failed' });
        renderMetricCard(cardUrgent, { title: 'High / Critical Priority', state: WidgetState.ERROR, errorMessage: 'Failed' });
    }
}

async function loadAgentInbox() {
    const tbody = document.getElementById('tbody-agent-tickets');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">Loading tickets...</td></tr>';

    try {
        const res = await agentApi.getAgentInbox({ page: 0, size: 50 });
        allLoadedTickets = res.items || res.content || [];
        filterAndRenderTickets();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="ticket-empty" style="color: #ef4444;">Failed to load inbox: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function filterAndRenderTickets() {
    const tbody = document.getElementById('tbody-agent-tickets');
    if (!tbody) return;

    let filtered = [...allLoadedTickets];

    if (currentView === 'ASSIGNED_TO_ME') {
        filtered = filtered.filter(t => t.assignedAgentId || t.assignedToMe);
    } else if (currentView === 'UNASSIGNED') {
        filtered = filtered.filter(t => !t.assignedAgentId && !t.assignedAgent);
    } else if (currentView === 'HIGH_PRIORITY') {
        filtered = filtered.filter(t => t.priority === 'HIGH' || t.priority === 'CRITICAL');
    }

    if (currentStatusFilter !== 'ALL') {
        filtered = filtered.filter(t => String(t.status).toUpperCase() === currentStatusFilter);
    }

    if (searchQuery) {
        filtered = filtered.filter(t => {
            const ref = (t.publicReference || t.reference || '').toLowerCase();
            const sub = (t.subject || '').toLowerCase();
            const req = (t.requesterName || t.requesterEmail || '').toLowerCase();
            return ref.includes(searchQuery) || sub.includes(searchQuery) || req.includes(searchQuery);
        });
    }

    if (filtered.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">No tickets match criteria.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        const ref = t.publicReference || t.reference;
        const priorityColor = (t.priority === 'HIGH' || t.priority === 'CRITICAL') ? '#ef4444' : (t.priority === 'MEDIUM' ? '#f59e0b' : '#38bdf8');
        return `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(ref)}</strong></td>
                <td><div style="font-weight: 600; color: #f8fafc;">${escapeHtml(t.subject)}</div></td>
                <td><span class="ticket-badge-pill" style="font-size: 11px;">${escapeHtml(t.categoryName || t.categoryCode || 'GENERAL')}</span></td>
                <td><span style="color: ${priorityColor}; font-weight: 600;">${escapeHtml(t.priority || 'NORMAL')}</span></td>
                <td><span class="ticket-badge-pill" style="font-size: 11px;">${escapeHtml(t.status || 'OPEN')}</span></td>
                <td>${escapeHtml(t.requesterName || t.requesterEmail || 'Customer')}</td>
                <td>${formatDate(t.createdAt)}</td>
                <td>
                    <button type="button" class="btn-open-detail ticket-btn-secondary" data-ref="${escapeHtml(ref)}" style="padding: 4px 10px; font-size: 11px;">Open</button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-open-detail').forEach(btn => {
        btn.addEventListener('click', () => openTicketDetail(btn.dataset.ref));
    });
}

async function openTicketDetail(reference) {
    activeReference = reference;
    const drawer = document.getElementById('drawer-ticket-detail');
    const refLabel = document.getElementById('drawer-ticket-reference');
    const subLabel = document.getElementById('drawer-ticket-subject');
    const reqInfo = document.getElementById('drawer-ticket-requester-info');
    const statusBadge = document.getElementById('drawer-header-status-badge');
    const priorityBadge = document.getElementById('drawer-header-priority-badge');

    if (drawer) drawer.style.display = 'block';
    if (refLabel) refLabel.textContent = reference;

    try {
        const detail = await agentApi.getTicketDetails(reference);
        if (subLabel) subLabel.textContent = detail.subject || 'Ticket Details';
        if (reqInfo) reqInfo.textContent = `Requester: ${detail.requesterName || detail.requesterEmail || 'Customer'} &bull; Scope: ${detail.companyId || 'GLOBAL'}`;
        if (statusBadge) statusBadge.textContent = detail.status || 'OPEN';
        if (priorityBadge) priorityBadge.textContent = detail.priority || 'NORMAL';

        renderSpecializedContext(detail);

        await Promise.all([
            loadTicketConversation(reference),
            loadInternalNotes(reference),
            loadAttachments(reference),
            loadRoutingHistory(reference),
            loadTicketEmailDeliveries(reference),
            loadCustomerChannelIdentities(detail.requesterUserId),
            loadCustomerContinuityStream(detail.requesterUserId),
            loadTicketSlaAssignment(reference, detail),
            loadTicketSlaClocks(reference)
        ]);
    } catch (err) {
        alert(`Failed to load details: ${err.message}`);
    }
}

function renderSpecializedContext(detail) {
    const catBadge = document.getElementById('drawer-category-badge');
    const subBadge = document.getElementById('drawer-subcategory-badge');
    const sevBadge = document.getElementById('drawer-severity-badge');
    const riskAlert = document.getElementById('drawer-risk-alert');
    const fieldsContainer = document.getElementById('drawer-custom-fields-container');

    const catCode = (detail.categoryCode || '').toUpperCase();
    if (catBadge) {
        catBadge.textContent = detail.categoryName || detail.categoryCode || 'GENERAL';
        if (catCode === 'TECHNICAL_ISSUES') {
            catBadge.style.background = 'rgba(56, 189, 248, 0.2)';
            catBadge.style.color = '#38bdf8';
        } else if (catCode === 'PAYMENTS_SUBSCRIPTIONS') {
            catBadge.style.background = 'rgba(16, 185, 129, 0.2)';
            catBadge.style.color = '#34d399';
        } else if (catCode === 'TRUST_SAFETY') {
            catBadge.style.background = 'rgba(239, 68, 68, 0.2)';
            catBadge.style.color = '#f87171';
        } else {
            catBadge.style.background = '#334155';
            catBadge.style.color = '#cbd5e1';
        }
    }

    if (subBadge) {
        subBadge.textContent = detail.subcategoryName || detail.subcategoryCode || '-';
    }

    if (sevBadge) {
        const sev = (detail.severity || '').toUpperCase();
        if (sev === 'CRITICAL' || sev === 'BLOCKER' || detail.priority === 'CRITICAL') {
            sevBadge.style.display = 'inline-block';
            sevBadge.textContent = sev || 'CRITICAL';
        } else {
            sevBadge.style.display = 'none';
        }
    }

    // Check for Immediate Service Risk
    const customFields = Array.isArray(detail.customFields) ? detail.customFields : [];
    let hasRisk = false;
    const riskField = customFields.find(f => (f.key && f.key.toLowerCase().includes('risk')) || (f.label && f.label.toLowerCase().includes('risk')));
    if (riskField && (riskField.value === true || String(riskField.value).toLowerCase() === 'true')) {
        hasRisk = true;
    }
    if (catCode === 'TRUST_SAFETY' && (detail.priority === 'CRITICAL' || detail.severity === 'CRITICAL')) {
        hasRisk = true;
    }
    if (riskAlert) {
        riskAlert.style.display = hasRisk ? 'block' : 'none';
    }

    if (fieldsContainer) {
        fieldsContainer.innerHTML = `
            <div><span style="color:#64748b;">Created:</span> ${formatDate(detail.createdAt)}</div>
            <div><span style="color:#64748b;">Assigned Agent:</span> ${escapeHtml(detail.assignedAgentName || detail.assignedAgent || 'Unassigned')}</div>
            <div><span style="color:#64748b;">Assigned Queue:</span> ${escapeHtml(detail.targetTeamId || detail.queueName || 'General Triage')}</div>
            <div><span style="color:#64748b;">Resolution SLA:</span> <span style="color:#38bdf8;">Standard Tier 1</span></div>
        `;
    }
}

async function loadTicketConversation(reference) {
    const container = document.getElementById('drawer-conversation-messages');
    if (!container) return;

    try {
        const res = await agentApi.getConversationMessages(reference);
        const msgs = res.items || res.content || [];
        if (msgs.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No customer messages yet.</div>';
            return;
        }
        container.innerHTML = msgs.map(m => {
            const isAgent = m.senderRole && (m.senderRole.includes('SUPPORT') || m.senderRole.includes('ADMIN'));
            const bubbleClass = isAgent ? 'chat-bubble-agent' : 'chat-bubble-customer';
            return `
                <div class="${bubbleClass}">
                    <div style="font-size: 10px; opacity: 0.8; margin-bottom: 4px; display: flex; justify-content: space-between; gap: 8px;">
                        <strong>${escapeHtml(m.senderName || (isAgent ? 'Support Agent' : 'Customer'))}</strong>
                        <span>${formatDate(m.createdAt)}</span>
                    </div>
                    <div>${escapeHtml(m.content || m.body || '')}</div>
                </div>
            `;
        }).join('');
        container.scrollTop = container.scrollHeight;
    } catch (e) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px;">Failed to load messages: ${escapeHtml(e.message)}</div>`;
    }
}

async function loadInternalNotes(reference) {
    const container = document.getElementById('container-internal-notes-list');
    if (!container) return;

    try {
        const notes = await agentApi.getInternalNotes(reference);
        if (!notes || notes.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No internal notes recorded yet.</div>';
            return;
        }
        container.innerHTML = notes.map(n => `
            <div class="internal-note-card">
                <div style="display: flex; justify-content: space-between; margin-bottom: 4px; font-size: 11px;">
                    <span style="color: #fbbf24; font-weight: 600;">🔒 ${escapeHtml(n.authorName || n.authorEmail || 'Staff Agent')} (${escapeHtml(n.authorRole || 'SUPPORT')})</span>
                    <span style="color: #64748b;">${formatDate(n.createdAt)}</span>
                </div>
                <div style="color: #cbd5e1; white-space: pre-wrap;">${escapeHtml(n.content || '')}</div>
            </div>
        `).join('');
        container.scrollTop = container.scrollHeight;
    } catch (e) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px;">Failed to load notes: ${escapeHtml(e.message)}</div>`;
    }
}

async function loadAttachments(reference) {
    const container = document.getElementById('container-evidence-list');
    const countPill = document.getElementById('evidence-count-pill');
    if (!container) return;

    try {
        const list = await agentApi.getAttachments(reference);
        const count = Array.isArray(list) ? list.length : 0;
        if (countPill) countPill.textContent = `${count} Files`;

        if (!list || list.length === 0) {
            container.innerHTML = 'No attachments uploaded yet.';
            return;
        }

        container.innerHTML = list.map(a => {
            const isInternal = (a.visibility === 'INTERNAL_ONLY');
            return `
                <div class="attachment-item-row">
                    <div>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(a.fileName || a.name || 'Attachment')}</div>
                        <div style="font-size: 10px; color: #64748b;">
                            ${escapeHtml(a.fileSizeFormatted || formatBytes(a.fileSize))} &bull; ${formatDate(a.uploadedAt || a.createdAt)} &bull;
                            <span style="color: ${isInternal ? '#f59e0b' : '#38bdf8'}; font-weight: 600;">${isInternal ? '🔒 Internal Only' : '🌐 Customer Visible'}</span>
                        </div>
                    </div>
                    <a href="/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments/${a.id || a.attachmentId}/download" class="ticket-btn ticket-btn-secondary" style="font-size: 11px; padding: 3px 8px; text-decoration: none;" target="_blank">Download</a>
                </div>
            `;
        }).join('');
    } catch (e) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px;">Error loading attachments: ${escapeHtml(e.message)}</div>`;
    }
}

async function loadRoutingHistory(reference) {
    const container = document.getElementById('container-routing-history');
    if (!container) return;

    try {
        const history = await agentApi.getOwnershipHistory(reference);
        if (!history || history.length === 0) {
            container.innerHTML = '<span style="color: #64748b;">No previous routing changes.</span>';
            return;
        }
        container.innerHTML = history.map(h => `
            <div style="padding: 4px 0; border-bottom: 1px solid #1e293b; font-size: 11px;">
                <span style="color: #38bdf8;">${formatDate(h.timestamp || h.createdAt)}</span> &bull;
                <strong>${escapeHtml(h.action || 'Assigned')}</strong>: ${escapeHtml(h.details || h.reason || '')}
            </div>
        `).join('');
    } catch (_) {
        container.innerHTML = '<span style="color: #64748b;">History unavailable.</span>';
    }
}

async function loadSavedRepliesDropdown() {
    const customerSelect = document.getElementById('select-saved-reply-customer');
    const noteSelect = document.getElementById('select-saved-reply-note');

    try {
        const res = await agentApi.getSavedReplies();
        const replies = res.items || res.content || [];
        if (!replies.length) return;

        const customerOptions = replies.filter(r => r.visibilityScope !== 'INTERNAL_ONLY').map(r =>
            `<option value="${escapeHtml(r.body || r.content || '')}">${escapeHtml(r.title || r.shortcut || 'Template')}</option>`
        ).join('');

        const noteOptions = replies.map(r =>
            `<option value="${escapeHtml(r.body || r.content || '')}">${escapeHtml(r.title || r.shortcut || 'Template')}</option>`
        ).join('');

        if (customerSelect) {
            customerSelect.innerHTML = '<option value="">-- Choose Saved Reply --</option>' + customerOptions;
        }
        if (noteSelect) {
            noteSelect.innerHTML = '<option value="">-- Choose Note Template --</option>' + noteOptions;
        }
    } catch (_) {}
}

function setupEmailDeliveryControls() {
    const refreshBtn = document.getElementById('btn-refresh-email-deliveries');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            if (activeReference) {
                loadTicketEmailDeliveries(activeReference);
            }
        });
    }
}

async function loadTicketEmailDeliveries(reference) {
    const listContainer = document.getElementById('container-email-deliveries-list');
    const tokenAddrEl = document.getElementById('email-tokenized-address');
    const countEl = document.getElementById('email-correlation-history-count');
    if (!listContainer) return;

    try {
        const [deliveries, correlation] = await Promise.all([
            agentApi.getTicketEmailDeliveries(reference),
            agentApi.getTicketEmailCorrelation(reference)
        ]);

        if (tokenAddrEl && correlation && correlation.tokenizedAddress) {
            tokenAddrEl.textContent = correlation.tokenizedAddress;
        }

        if (countEl && correlation) {
            const count = correlation.messageIdHistory ? correlation.messageIdHistory.length : 0;
            countEl.textContent = `${count} linked RFC 2822 Message-ID${count === 1 ? '' : 's'}`;
        }

        const items = Array.isArray(deliveries) ? deliveries : (deliveries.items || []);
        if (items.length === 0) {
            listContainer.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No email delivery records yet.</div>';
            return;
        }

        // Check if user is auditor (read-only)
        const user = storage.getUser() || {};
        const isAuditor = (user.role === 'SUPPORT_QUALITY_AUDITOR' || user.role === 'SUPPORT_AUDITOR' || (Array.isArray(user.roles) && user.roles.includes('SUPPORT_QUALITY_AUDITOR')));

        listContainer.innerHTML = items.map(del => {
            const status = (del.status || 'SENT').toUpperCase();
            let statusColor = '#38bdf8';
            let statusBg = 'rgba(56, 189, 248, 0.15)';
            if (status === 'DELIVERED') {
                statusColor = '#34d399';
                statusBg = 'rgba(52, 211, 153, 0.15)';
            } else if (status === 'FAILED' || status === 'BOUNCED') {
                statusColor = '#ef4444';
                statusBg = 'rgba(239, 68, 68, 0.15)';
            } else if (status === 'RETRY_SCHEDULED') {
                statusColor = '#fbbf24';
                statusBg = 'rgba(251, 191, 36, 0.15)';
            }

            const canRetry = (status === 'FAILED' || status === 'BOUNCED' || del.retryPermitted) && !isAuditor;

            return `
                <div class="email-delivery-item" style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; flex-direction: column; gap: 6px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <span style="font-size: 11px; font-weight: 600; color: #cbd5e1;">${escapeHtml(del.recipientEmail || 'Customer')}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px; background: ${statusBg}; color: ${statusColor}; font-weight: 700;">${status}</span>
                    </div>
                    <div style="font-size: 11px; color: #94a3b8; word-break: break-all;">
                        <span style="color: #64748b;">Msg-ID:</span> ${escapeHtml(del.messageId || '-')}
                    </div>
                    <div style="font-size: 10px; color: #64748b; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 6px;">
                        <span>Attempts: <strong>${del.attemptCount || 1}</strong> &bull; ${del.sentAt ? formatDate(del.sentAt) : formatDate(del.createdAt)}</span>
                        ${canRetry ? `<button type="button" class="btn-retry-delivery ticket-btn-secondary" data-delivery-id="${escapeHtml(del.id)}" style="font-size: 10px; padding: 2px 8px; color: #fbbf24; border-color: #d97706;">↺ Retry Delivery</button>` : ''}
                    </div>
                    ${del.failureReason ? `<div style="font-size: 10px; color: #f87171; background: rgba(239, 68, 68, 0.1); padding: 4px 6px; border-radius: 4px;">⚠️ ${escapeHtml(del.failureReason)}</div>` : ''}
                </div>
            `;
        }).join('');

        // Attach retry handlers
        listContainer.querySelectorAll('.btn-retry-delivery').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                e.stopPropagation();
                const delId = btn.dataset.deliveryId;
                const feedback = document.getElementById('email-retry-feedback');
                try {
                    btn.disabled = true;
                    if (feedback) {
                        feedback.style.display = 'block';
                        feedback.style.color = '#38bdf8';
                        feedback.textContent = `Retrying delivery ${delId}...`;
                    }
                    await agentApi.retryTicketEmailDelivery(reference, delId);
                    if (feedback) {
                        feedback.style.color = '#34d399';
                        feedback.textContent = `Delivery ${delId} retried successfully!`;
                    }
                    await loadTicketEmailDeliveries(reference);
                } catch (err) {
                    if (feedback) {
                        feedback.style.color = '#ef4444';
                        feedback.textContent = `Retry failed: ${err.message}`;
                    }
                } finally {
                    btn.disabled = false;
                }
            });
        });

    } catch (e) {
        listContainer.innerHTML = `<div style="color: #ef4444; font-size: 12px;">Failed to load email deliveries: ${escapeHtml(e.message)}</div>`;
    }
}

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return isNaN(d.getTime()) ? String(isoStr) : d.toLocaleString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch (_) {
        return String(isoStr);
    }
}

function formatBytes(bytes) {
    if (!bytes) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

// -------------------------------------------------------------
// Module 43: Live Chat Queue & Agent Workspace Integration
// -------------------------------------------------------------
let activeAgentChatSessionId = null;
let agentChatPollTimer = null;

function isQualityAuditor() {
    try {
        const user = storage.getUser();
        const roles = user?.roles || [];
        return roles.includes('ROLE_SUPPORT_QUALITY_AUDITOR') || roles.includes('SUPPORT_QUALITY_AUDITOR');
    } catch (_) {
        return false;
    }
}

export function setupLiveChatAgentControls() {
    const refreshBtn = document.getElementById('btn-refresh-live-chats');
    const closeBtn = document.getElementById('btn-close-agent-chat');
    const replyForm = document.getElementById('form-agent-chat-reply');
    const endBtn = document.getElementById('btn-agent-chat-end-session');
    const convertBtn = document.getElementById('btn-agent-chat-convert-ticket');

    if (refreshBtn) {
        refreshBtn.addEventListener('click', refreshLiveChats);
    }

    if (closeBtn) {
        closeBtn.addEventListener('click', closeAgentChatModal);
    }

    if (replyForm) {
        replyForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access and cannot send chat messages.');
                return;
            }
            const input = document.getElementById('input-agent-chat-message');
            const content = input?.value?.trim();
            if (!content || !activeAgentChatSessionId) return;

            input.value = '';
            try {
                await agentApi.postChatMessage(activeAgentChatSessionId, content);
                await loadAgentChatMessages(activeAgentChatSessionId);
            } catch (err) {
                alert(`Failed to send message: ${err.message}`);
            }
        });
    }

    if (endBtn) {
        endBtn.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access.');
                return;
            }
            if (!activeAgentChatSessionId) return;
            if (!confirm('Are you sure you want to end this live chat session?')) return;

            try {
                await agentApi.endChatSession(activeAgentChatSessionId, 'Ended by agent');
                await loadAgentChatSessionDetails(activeAgentChatSessionId);
                await refreshLiveChats();
            } catch (err) {
                alert(`Failed to end chat: ${err.message}`);
            }
        });
    }

    if (convertBtn) {
        convertBtn.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access.');
                return;
            }
            if (!activeAgentChatSessionId) return;
            if (!confirm('Convert this active live chat into an official Support Ticket?')) return;

            try {
                const res = await agentApi.convertChatToTicket(activeAgentChatSessionId, 'Agent initiated ticket conversion');
                const banner = document.getElementById('agent-chat-conversion-banner');
                const refEl = document.getElementById('agent-chat-converted-ticket-ref');
                if (banner && refEl) {
                    refEl.textContent = res.ticketReference || res.ticketId;
                    banner.style.display = 'block';
                }
                await loadAgentChatSessionDetails(activeAgentChatSessionId);
                await refreshLiveChats();
                await refreshAgentWorkspace();
            } catch (err) {
                alert(`Failed to convert chat: ${err.message}`);
            }
        });
    }
}

export async function refreshLiveChats() {
    await Promise.all([
        loadLiveChatQueue(),
        loadAgentActiveChats()
    ]);
}

async function loadLiveChatQueue() {
    const container = document.getElementById('container-live-chat-queue');
    if (!container) return;

    try {
        const queueItems = await agentApi.getLiveChatQueue();
        if (!Array.isArray(queueItems) || queueItems.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 16px;">No chats currently in queue.</div>';
            return;
        }

        const auditor = isQualityAuditor();
        container.innerHTML = queueItems.map(item => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; margin-bottom: 8px; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <div style="display: flex; align-items: center; gap: 6px;">
                        <span style="font-family: monospace; font-weight: 700; color: #38bdf8; font-size: 12px;">${escapeHtml(item.sessionId)}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px; background: rgba(245, 158, 11, 0.2); color: #fbbf24;">${escapeHtml(item.status)}</span>
                        <span style="font-size: 10px; color: #94a3b8;">${escapeHtml(item.queueName || 'General')}</span>
                    </div>
                    <div style="font-size: 12px; font-weight: 600; color: #f8fafc; margin-top: 2px;">${escapeHtml(item.topic || 'Support Inquiry')}</div>
                    <div style="font-size: 11px; color: #94a3b8;">Requester: ${escapeHtml(item.customerEmail || 'Customer')} &bull; ${formatDate(item.createdAt)}</div>
                </div>
                <div>
                    ${auditor ? 
                        `<span style="font-size: 10px; color: #94a3b8; font-style: italic;">Auditor (Read-Only)</span>` :
                        `<button type="button" class="ticket-btn btn-accept-chat" data-session-id="${escapeHtml(item.sessionId)}" style="font-size: 11px; padding: 4px 10px; background: #0284c7; color: #fff; border-radius: 4px; border: none; cursor: pointer;">Accept Chat</button>`
                    }
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-accept-chat').forEach(btn => {
            btn.addEventListener('click', async () => {
                const sid = btn.dataset.sessionId;
                try {
                    btn.disabled = true;
                    await agentApi.acceptChatSession(sid);
                    await refreshLiveChats();
                    openAgentChatModal(sid);
                } catch (err) {
                    alert(`Failed to accept chat: ${err.message}`);
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load chat queue: ${escapeHtml(err.message)}</div>`;
    }
}

async function loadAgentActiveChats() {
    const container = document.getElementById('container-my-active-chats');
    const badge = document.getElementById('badge-agent-active-chats-count');
    if (!container) return;

    try {
        const activeChats = await agentApi.getAgentActiveChats();
        if (badge) badge.textContent = `${activeChats.length} Active`;

        if (!Array.isArray(activeChats) || activeChats.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 16px;">No active chats assigned to you.</div>';
            return;
        }

        container.innerHTML = activeChats.map(item => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; margin-bottom: 8px; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <div style="display: flex; align-items: center; gap: 6px;">
                        <span style="font-family: monospace; font-weight: 700; color: #34d399; font-size: 12px;">${escapeHtml(item.sessionId)}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px; background: rgba(16, 185, 129, 0.2); color: #34d399;">${escapeHtml(item.status)}</span>
                    </div>
                    <div style="font-size: 12px; font-weight: 600; color: #f8fafc; margin-top: 2px;">${escapeHtml(item.topic || 'Active Conversation')}</div>
                    <div style="font-size: 11px; color: #94a3b8;">Customer: ${escapeHtml(item.customerEmail || 'Customer')}</div>
                </div>
                <button type="button" class="ticket-btn-secondary btn-open-active-chat" data-session-id="${escapeHtml(item.sessionId)}" style="font-size: 11px; padding: 4px 10px;">Open Chat</button>
            </div>
        `).join('');

        container.querySelectorAll('.btn-open-active-chat').forEach(btn => {
            btn.addEventListener('click', () => {
                openAgentChatModal(btn.dataset.sessionId);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load active chats: ${escapeHtml(err.message)}</div>`;
    }
}

export async function openAgentChatModal(sessionId) {
    activeAgentChatSessionId = sessionId;
    const modal = document.getElementById('drawer-agent-live-chat');
    if (!modal) return;

    modal.style.display = 'block';
    await loadAgentChatSessionDetails(sessionId);
    await loadAgentChatMessages(sessionId);

    // Poll messages every 3s
    stopAgentChatPoll();
    agentChatPollTimer = setInterval(() => {
        if (activeAgentChatSessionId) {
            loadAgentChatMessages(activeAgentChatSessionId);
        }
    }, 3000);
}

export function closeAgentChatModal() {
    activeAgentChatSessionId = null;
    stopAgentChatPoll();
    const modal = document.getElementById('drawer-agent-live-chat');
    if (modal) modal.style.display = 'none';
}

function stopAgentChatPoll() {
    if (agentChatPollTimer) {
        clearInterval(agentChatPollTimer);
        agentChatPollTimer = null;
    }
}

async function loadAgentChatSessionDetails(sessionId) {
    try {
        const session = await agentApi.getChatSession(sessionId);
        const sidEl = document.getElementById('agent-chat-session-id');
        const statusBadge = document.getElementById('agent-chat-status-badge');
        const queueBadge = document.getElementById('agent-chat-queue-badge');
        const topicEl = document.getElementById('agent-chat-topic');
        const reqEl = document.getElementById('agent-chat-requester-info');
        const convertBtn = document.getElementById('btn-agent-chat-convert-ticket');
        const endBtn = document.getElementById('btn-agent-chat-end-session');
        const replyInput = document.getElementById('input-agent-chat-message');
        const sendBtn = document.getElementById('btn-agent-send-chat-msg');
        const banner = document.getElementById('agent-chat-conversion-banner');
        const refEl = document.getElementById('agent-chat-converted-ticket-ref');

        if (sidEl) sidEl.textContent = session.sessionId;
        if (statusBadge) statusBadge.textContent = session.status;
        if (queueBadge) queueBadge.textContent = session.queueName || 'GENERAL';
        if (topicEl) topicEl.textContent = session.topic;
        if (reqEl) reqEl.textContent = `Requester: ${session.customerEmail || 'Customer'}`;

        const isClosed = session.status === 'ENDED' || session.status === 'CONVERTED_TO_TICKET';
        const auditor = isQualityAuditor();

        if (convertBtn) convertBtn.disabled = isClosed || auditor;
        if (endBtn) endBtn.disabled = isClosed || auditor;
        if (replyInput) {
            replyInput.disabled = isClosed || auditor;
            replyInput.placeholder = isClosed ? `Chat is ${session.status}` : (auditor ? 'Auditor mode: Read only' : 'Type live message to customer...');
        }
        if (sendBtn) sendBtn.disabled = isClosed || auditor;

        if (session.convertedTicketReference && banner && refEl) {
            refEl.textContent = session.convertedTicketReference;
            banner.style.display = 'block';
        } else if (banner) {
            banner.style.display = 'none';
        }
    } catch (err) {
        console.warn('Failed to load chat session details:', err);
    }
}

async function loadAgentChatMessages(sessionId) {
    const container = document.getElementById('agent-chat-messages-stream');
    if (!container) return;

    try {
        const messages = await agentApi.getChatMessages(sessionId);
        if (!Array.isArray(messages) || messages.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 20px;">No messages recorded in this chat session.</div>';
            return;
        }

        container.innerHTML = messages.map(msg => {
            const isAgent = msg.senderType === 'AGENT';
            const isSystem = msg.senderType === 'SYSTEM';

            return `
                <div style="display: flex; flex-direction: column; align-items: ${isAgent ? 'flex-end' : (isSystem ? 'center' : 'flex-start')}; margin: 4px 0;">
                    <div style="max-width: 80%; padding: 8px 12px; border-radius: 8px; font-size: 12px; line-height: 1.4; ${
                        isSystem ? 'background: #334155; color: #94a3b8; font-style: italic; font-size: 11px;' :
                        isAgent ? 'background: #0284c7; color: #ffffff;' : 'background: #1e293b; color: #f8fafc; border: 1px solid #334155;'
                    }">
                        ${escapeHtml(msg.content)}
                    </div>
                    <div style="font-size: 10px; color: #64748b; margin-top: 2px;">
                        ${escapeHtml(msg.senderName || (isAgent ? 'You' : 'Customer'))} &bull; ${formatDate(msg.createdAt)}
                    </div>
                </div>
            `;
        }).join('');

        container.scrollTop = container.scrollHeight;
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px;">Failed to load messages: ${escapeHtml(err.message)}</div>`;
    }
}

// -------------------------------------------------------------
// Module 44: Cross-Channel Identity Resolution & Unified Conversation Continuity
// -------------------------------------------------------------
let currentTicketCustomerId = null;

export function setupContinuityControls() {
    const toggleLinkBtn = document.getElementById('btn-toggle-link-identity');
    const linkForm = document.getElementById('form-link-channel-identity');
    const refreshContinuityBtn = document.getElementById('btn-refresh-continuity-stream');
    const associateForm = document.getElementById('form-associate-interaction');

    if (toggleLinkBtn && linkForm) {
        toggleLinkBtn.addEventListener('click', () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access and cannot link channel identities.');
                return;
            }
            const isHidden = linkForm.style.display === 'none' || !linkForm.style.display;
            linkForm.style.display = isHidden ? 'flex' : 'none';
        });
    }

    if (linkForm) {
        linkForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access.');
                return;
            }
            if (!currentTicketCustomerId) {
                alert('No active customer context.');
                return;
            }

            const channelTypeSelect = document.getElementById('select-channel-type');
            const identifierInput = document.getElementById('input-channel-identifier');
            const feedback = document.getElementById('link-identity-feedback');
            const submitBtn = document.getElementById('btn-submit-link-identity');

            const channelType = channelTypeSelect?.value;
            const channelIdentifier = identifierInput?.value?.trim();
            if (!channelType || !channelIdentifier) return;

            try {
                if (submitBtn) submitBtn.disabled = true;
                if (feedback) {
                    feedback.style.display = 'block';
                    feedback.style.color = '#38bdf8';
                    feedback.textContent = 'Linking channel identity...';
                }

                await agentApi.linkCustomerIdentity(currentTicketCustomerId, {
                    channelType,
                    channelIdentifier,
                    verificationMethod: 'STAFF_MANUAL_VERIFICATION',
                    setPrimary: false
                });

                if (feedback) {
                    feedback.style.color = '#34d399';
                    feedback.textContent = 'Identity linked successfully!';
                }
                identifierInput.value = '';
                setTimeout(() => {
                    if (linkForm) linkForm.style.display = 'none';
                    if (feedback) feedback.style.display = 'none';
                }, 1500);

                await loadCustomerChannelIdentities(currentTicketCustomerId);
            } catch (err) {
                if (feedback) {
                    feedback.style.color = '#ef4444';
                    feedback.textContent = `Linking failed: ${err.message}`;
                }
            } finally {
                if (submitBtn) submitBtn.disabled = false;
            }
        });
    }

    if (refreshContinuityBtn) {
        refreshContinuityBtn.addEventListener('click', () => {
            if (currentTicketCustomerId) {
                loadCustomerContinuityStream(currentTicketCustomerId);
            }
        });
    }

    if (associateForm) {
        associateForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access.');
                return;
            }
            if (!activeReference) {
                alert('No active ticket reference.');
                return;
            }

            const typeSelect = document.getElementById('select-associate-type');
            const refInput = document.getElementById('input-associate-reference');
            const feedback = document.getElementById('associate-status-feedback');
            const submitBtn = document.getElementById('btn-submit-associate');

            const interactionType = typeSelect?.value;
            const interactionReference = refInput?.value?.trim();
            if (!interactionType || !interactionReference) return;

            try {
                if (submitBtn) submitBtn.disabled = true;
                if (feedback) {
                    feedback.style.display = 'block';
                    feedback.style.color = '#38bdf8';
                    feedback.textContent = 'Associating interaction...';
                }

                await agentApi.associateInteractionToTicket({
                    interactionType,
                    interactionReference,
                    targetTicketReference: activeReference,
                    associationReason: 'Agent manually linked interaction to ticket'
                });

                if (feedback) {
                    feedback.style.color = '#34d399';
                    feedback.textContent = `Associated ${interactionReference} to ${activeReference}!`;
                }
                refInput.value = '';
                setTimeout(() => { if (feedback) feedback.style.display = 'none'; }, 2000);

                if (currentTicketCustomerId) {
                    await loadCustomerContinuityStream(currentTicketCustomerId);
                }
            } catch (err) {
                if (feedback) {
                    feedback.style.color = '#ef4444';
                    feedback.textContent = `Association failed: ${err.message}`;
                }
            } finally {
                if (submitBtn) submitBtn.disabled = false;
            }
        });
    }
}

export async function loadCustomerChannelIdentities(customerId) {
    currentTicketCustomerId = customerId;
    const container = document.getElementById('container-customer-channel-identities');
    if (!container || !customerId) return;

    try {
        const identities = await agentApi.getCustomerIdentities(customerId);
        if (!Array.isArray(identities) || identities.length === 0) {
            container.innerHTML = '<span style="font-size: 11px; color: #64748b;">No channel identities linked yet.</span>';
            return;
        }

        const auditor = isQualityAuditor();
        container.innerHTML = identities.map(id => {
            const isVerified = id.verificationStatus === 'VERIFIED';
            const isConflict = id.verificationStatus === 'CONFLICT_DETECTED';
            const badgeBg = id.channelType === 'EMAIL' ? 'rgba(16, 185, 129, 0.15)' :
                            (id.channelType === 'LIVE_CHAT' ? 'rgba(168, 85, 247, 0.15)' : 'rgba(56, 189, 248, 0.15)');
            const badgeColor = id.channelType === 'EMAIL' ? '#34d399' :
                               (id.channelType === 'LIVE_CHAT' ? '#c084fc' : '#38bdf8');

            return `
                <div style="background: #1e293b; border: 1px solid ${isConflict ? '#ef4444' : '#334155'}; border-radius: 6px; padding: 6px 10px; display: flex; align-items: center; gap: 8px; font-size: 11px;">
                    <span style="background: ${badgeBg}; color: ${badgeColor}; padding: 2px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(id.channelType)}</span>
                    <strong style="color: #f8fafc; font-family: monospace;">${escapeHtml(id.channelIdentifier)}</strong>
                    <span class="ticket-badge-pill" style="font-size: 9px; ${isVerified ? 'background: rgba(16, 185, 129, 0.2); color: #34d399;' : (isConflict ? 'background: rgba(239, 68, 68, 0.2); color: #f87171;' : 'background: rgba(245, 158, 11, 0.2); color: #fbbf24;')}">${escapeHtml(id.verificationStatus)}</span>
                    ${id.isPrimary ? '<span style="font-size: 9px; color: #fbbf24;" title="Primary Identity">★ Primary</span>' : ''}
                    ${!auditor && id.verificationStatus !== 'REVOKED' ? 
                        `<button type="button" class="btn-revoke-identity" data-id="${escapeHtml(id.identityId)}" style="background: transparent; border: none; color: #ef4444; cursor: pointer; font-size: 12px; margin-left: 4px;" title="Unlink Identity">&times;</button>` : ''
                    }
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-revoke-identity').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Unlink this channel identity from customer?')) return;
                try {
                    await agentApi.revokeCustomerIdentity(btn.dataset.id, 'Unlinked by support agent');
                    await loadCustomerChannelIdentities(customerId);
                } catch (err) {
                    alert(`Failed to revoke identity: ${err.message}`);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<span style="font-size: 11px; color: #ef4444;">Failed to load identities: ${escapeHtml(err.message)}</span>`;
    }
}

export async function loadCustomerContinuityStream(customerId) {
    const container = document.getElementById('container-continuity-timeline');
    if (!container || !customerId) return;

    try {
        const summary = await agentApi.getCustomerContinuitySummary(customerId);
        const items = summary?.timeline || [];

        if (!Array.isArray(items) || items.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 12px;">No interactions found across channels for this customer.</div>';
            return;
        }

        container.innerHTML = items.map(item => {
            const isTicket = item.itemType === 'TICKET';
            const isChat = item.itemType === 'LIVE_CHAT_SESSION';
            const badgeBg = item.channel === 'EMAIL' ? 'rgba(16, 185, 129, 0.15)' :
                            (item.channel === 'LIVE_CHAT' ? 'rgba(168, 85, 247, 0.15)' : 'rgba(56, 189, 248, 0.15)');
            const badgeColor = item.channel === 'EMAIL' ? '#34d399' :
                               (item.channel === 'LIVE_CHAT' ? '#c084fc' : '#38bdf8');

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; justify-content: space-between; align-items: flex-start; gap: 10px;">
                    <div style="flex: 1;">
                        <div style="display: flex; align-items: center; gap: 6px; margin-bottom: 2px;">
                            <span style="background: ${badgeBg}; color: ${badgeColor}; padding: 1px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(item.channel)}</span>
                            <span style="font-family: monospace; font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(item.reference || item.itemId)}</span>
                            <span class="ticket-badge-pill" style="font-size: 9px;">${escapeHtml(item.status || 'RECORD')}</span>
                        </div>
                        <div style="font-size: 12px; font-weight: 600; color: #cbd5e1;">${escapeHtml(item.title || item.itemType)}</div>
                        ${item.snippet ? `<div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">${escapeHtml(item.snippet)}</div>` : ''}
                    </div>
                    <div style="font-size: 10px; color: #64748b; white-space: nowrap;">
                        ${formatDate(item.timestamp)}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load continuity stream: ${escapeHtml(err.message)}</div>`;
    }
}

export function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

// =========================================================================
// Module 45: Omnichannel Delivery Tracking, Retry Policies & Failure Recovery
// =========================================================================
export function setupDeliveryControls() {
    const btnRefresh = document.getElementById('btn-refresh-delivery-summary');
    const btnFilter = document.getElementById('btn-filter-deliveries');
    const btnCloseAttempts = document.getElementById('btn-close-attempts');
    const tabNavDelivery = document.getElementById('tab-nav-delivery');

    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadDeliveryOperationalSummary();
            loadDeliveryRecords();
        });
    }

    if (btnFilter) {
        btnFilter.addEventListener('click', () => loadDeliveryRecords());
    }

    if (btnCloseAttempts) {
        btnCloseAttempts.addEventListener('click', () => {
            const container = document.getElementById('container-delivery-attempts');
            if (container) container.style.display = 'none';
        });
    }

    if (tabNavDelivery) {
        tabNavDelivery.addEventListener('click', () => {
            loadDeliveryOperationalSummary();
            loadDeliveryRecords();
        });
    }
}

export async function loadDeliveryOperationalSummary() {
    const totalEl = document.getElementById('metric-delivery-total');
    const deliveredEl = document.getElementById('metric-delivery-delivered');
    const retryingEl = document.getElementById('metric-delivery-retrying');
    const deadLetterEl = document.getElementById('metric-delivery-deadletter');
    const failedPermEl = document.getElementById('metric-delivery-failed-perm');
    const auditorBanner = document.getElementById('auditor-delivery-banner');

    const user = storage.getUser() || {};
    const isAuditor = (user.role === 'SUPPORT_QUALITY_AUDITOR' || user.role === 'SUPPORT_AUDITOR' ||
        (Array.isArray(user.roles) && (user.roles.includes('SUPPORT_QUALITY_AUDITOR') || user.roles.includes('ROLE_SUPPORT_QUALITY_AUDITOR'))));

    if (auditorBanner) {
        auditorBanner.style.display = isAuditor ? 'block' : 'none';
    }

    try {
        const summary = await agentApi.getCommunicationDeliverySummary();
        if (totalEl) totalEl.textContent = summary.totalDeliveries ?? 0;
        if (deliveredEl) deliveredEl.textContent = summary.deliveredCount ?? 0;
        if (retryingEl) retryingEl.textContent = summary.retryScheduledCount ?? 0;
        if (deadLetterEl) deadLetterEl.textContent = summary.deadLetterCount ?? 0;
        if (failedPermEl) failedPermEl.textContent = summary.failedPermanentCount ?? 0;
    } catch (err) {
        console.error('Failed to load delivery summary:', err);
    }
}

export async function loadDeliveryRecords() {
    const container = document.getElementById('container-delivery-records');
    if (!container) return;

    const channelSelect = document.getElementById('select-delivery-channel');
    const statusSelect = document.getElementById('select-delivery-status');

    const channel = channelSelect ? channelSelect.value : '';
    const status = statusSelect ? statusSelect.value : '';

    const user = storage.getUser() || {};
    const isAuditor = (user.role === 'SUPPORT_QUALITY_AUDITOR' || user.role === 'SUPPORT_AUDITOR' ||
        (Array.isArray(user.roles) && (user.roles.includes('SUPPORT_QUALITY_AUDITOR') || user.roles.includes('ROLE_SUPPORT_QUALITY_AUDITOR'))));

    try {
        const deliveries = await agentApi.getCommunicationDeliveries({ channel, status });
        if (!Array.isArray(deliveries) || deliveries.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 12px;">No delivery records match active filters.</div>';
            return;
        }

        container.innerHTML = deliveries.map(del => {
            const chBg = del.channel === 'EMAIL' ? 'rgba(16, 185, 129, 0.15)' :
                (del.channel === 'LIVE_CHAT' ? 'rgba(168, 85, 247, 0.15)' : 'rgba(56, 189, 248, 0.15)');
            const chColor = del.channel === 'EMAIL' ? '#34d399' :
                (del.channel === 'LIVE_CHAT' ? '#c084fc' : '#38bdf8');

            const statusColors = {
                DELIVERED: { bg: 'rgba(34, 197, 94, 0.2)', text: '#22c55e' },
                ACCEPTED_BY_PROVIDER: { bg: 'rgba(56, 189, 248, 0.2)', text: '#38bdf8' },
                RETRY_SCHEDULED: { bg: 'rgba(245, 158, 11, 0.2)', text: '#f59e0b' },
                DEAD_LETTERED: { bg: 'rgba(239, 68, 68, 0.2)', text: '#ef4444' },
                FAILED_PERMANENT: { bg: 'rgba(168, 85, 247, 0.2)', text: '#a855f7' },
                PENDING: { bg: 'rgba(148, 163, 184, 0.2)', text: '#94a3b8' },
                CANCELLED: { bg: 'rgba(100, 116, 139, 0.2)', text: '#64748b' }
            };
            const sc = statusColors[del.status] || { bg: 'rgba(100, 116, 139, 0.2)', text: '#cbd5e1' };

            const canRetry = (del.status === 'DEAD_LETTERED' || del.status === 'FAILED_RETRYABLE' || del.status === 'FAILED_PERMANENT') && !isAuditor;
            const canCancel = (del.status === 'PENDING' || del.status === 'RETRY_SCHEDULED' || del.status === 'DEAD_LETTERED') && !isAuditor;

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; justify-content: space-between; align-items: center; gap: 8px;">
                    <div style="flex: 1;">
                        <div style="display: flex; align-items: center; gap: 6px; margin-bottom: 2px;">
                            <span style="background: ${chBg}; color: ${chColor}; padding: 1px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(del.channel)}</span>
                            <span style="font-family: monospace; font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(del.id)}</span>
                            <span style="background: ${sc.bg}; color: ${sc.text}; padding: 1px 6px; border-radius: 4px; font-size: 10px; font-weight: 600;">${escapeHtml(del.status)}</span>
                            <span style="font-size: 10px; color: #94a3b8;">Attempts: ${del.attemptCount}/${del.maxAttempts}</span>
                        </div>
                        <div style="font-size: 12px; color: #cbd5e1;">Recipient: <strong>${escapeHtml(del.recipient || 'N/A')}</strong> ${del.ticketReference ? `(Ticket: ${escapeHtml(del.ticketReference)})` : ''}</div>
                        ${del.lastErrorMessage ? `<div style="font-size: 11px; color: #f87171; margin-top: 2px;">${escapeHtml(del.lastErrorMessage)}</div>` : ''}
                        ${del.nextRetryAt ? `<div style="font-size: 10px; color: #fbbf24; margin-top: 2px;">Next Retry: ${formatDate(del.nextRetryAt)}</div>` : ''}
                    </div>
                    <div style="display: flex; gap: 4px; align-items: center;">
                        <button type="button" class="btn-delivery-logs ticket-btn-secondary" data-id="${escapeHtml(del.id)}" style="font-size: 10px; padding: 3px 8px;">Logs</button>
                        ${canRetry ? `<button type="button" class="btn-delivery-retry ticket-btn-primary" data-id="${escapeHtml(del.id)}" style="font-size: 10px; padding: 3px 8px; background: #2563eb;">Retry</button>` : ''}
                        ${canCancel ? `<button type="button" class="btn-delivery-cancel ticket-btn-secondary" data-id="${escapeHtml(del.id)}" style="font-size: 10px; padding: 3px 8px; color: #ef4444; border-color: #7f1d1d;">Cancel</button>` : ''}
                    </div>
                </div>
            `;
        }).join('');

        // Bind Action Buttons
        container.querySelectorAll('.btn-delivery-logs').forEach(btn => {
            btn.addEventListener('click', () => showDeliveryAttempts(btn.dataset.id));
        });

        container.querySelectorAll('.btn-delivery-retry').forEach(btn => {
            btn.addEventListener('click', async () => {
                const reason = prompt('Enter justification for manual retry:', 'Operator retry after resolving issue');
                if (!reason) return;
                try {
                    await agentApi.retryCommunicationDelivery(btn.dataset.id, reason);
                    await loadDeliveryOperationalSummary();
                    await loadDeliveryRecords();
                } catch (err) {
                    alert(`Failed to retry delivery: ${err.message}`);
                }
            });
        });

        container.querySelectorAll('.btn-delivery-cancel').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Cancel this delivery?')) return;
                try {
                    await agentApi.cancelCommunicationDelivery(btn.dataset.id, 'Cancelled by operator');
                    await loadDeliveryOperationalSummary();
                    await loadDeliveryRecords();
                } catch (err) {
                    alert(`Failed to cancel delivery: ${err.message}`);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load delivery records: ${escapeHtml(err.message)}</div>`;
    }
}

export async function showDeliveryAttempts(deliveryId) {
    const drawer = document.getElementById('container-delivery-attempts');
    const titleEl = document.getElementById('title-attempt-history');
    const listEl = document.getElementById('list-delivery-attempts');
    if (!drawer || !listEl || !deliveryId) return;

    try {
        const delivery = await agentApi.getCommunicationDelivery(deliveryId);
        if (titleEl) titleEl.textContent = `Attempt History: ${delivery.id} (${delivery.channel})`;

        const attempts = delivery.attempts || [];
        if (attempts.length === 0) {
            listEl.innerHTML = '<div style="color: #64748b; padding: 8px;">No attempt records found for this delivery.</div>';
        } else {
            listEl.innerHTML = attempts.map(atmp => `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 4px; padding: 8px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <span style="font-weight: 700; color: #f8fafc;">Attempt #${atmp.attemptNumber} (${escapeHtml(atmp.outcomeState)})</span>
                        <span style="color: #64748b; font-size: 10px;">${formatDate(atmp.startedAt)}</span>
                    </div>
                    ${atmp.failureClassification ? `<div style="color: #f59e0b; font-size: 10px;">Classification: ${escapeHtml(atmp.failureClassification)}</div>` : ''}
                    ${atmp.providerResponseCode ? `<div style="color: #94a3b8; font-size: 10px;">Provider Code: ${escapeHtml(atmp.providerResponseCode)}</div>` : ''}
                    ${atmp.sanitizedDiagnostics ? `<div style="color: #f87171; font-size: 10px; margin-top: 2px;">${escapeHtml(atmp.sanitizedDiagnostics)}</div>` : ''}
                </div>
            `).join('');
        }
        drawer.style.display = 'block';
    } catch (err) {
        alert(`Failed to load attempt history: ${err.message}`);
    }
}

// =========================================================================
// Module 46: Service-Level Agreement Policy Service & Configurable SLA Rules
// =========================================================================
export function setupSlaControls() {
    const btnRefreshTicketSla = document.getElementById('btn-refresh-ticket-sla');
    const btnRefreshPolicies = document.getElementById('btn-refresh-sla-policies');
    const selectScopeFilter = document.getElementById('select-sla-scope-filter');
    const tabNavSla = document.getElementById('tab-nav-sla');
    const btnRefreshClocks = document.getElementById('btn-refresh-sla-clocks');
    const btnRefreshSchedules = document.getElementById('btn-refresh-schedules');
    const btnCalcPreview = document.getElementById('btn-calc-preview');

    if (btnRefreshTicketSla) {
        btnRefreshTicketSla.addEventListener('click', () => {
            if (activeReference) loadTicketSlaAssignment(activeReference);
        });
    }

    if (btnRefreshClocks) {
        btnRefreshClocks.addEventListener('click', () => {
            if (activeReference) loadTicketSlaClocks(activeReference);
        });
    }

    if (btnRefreshSchedules) {
        btnRefreshSchedules.addEventListener('click', () => loadBusinessSchedulesList());
    }

    if (btnCalcPreview) {
        btnCalcPreview.addEventListener('click', () => handleCalcPreview());
    }

    if (btnRefreshPolicies) {
        btnRefreshPolicies.addEventListener('click', () => loadSlaPoliciesList());
    }

    if (selectScopeFilter) {
        selectScopeFilter.addEventListener('change', () => loadSlaPoliciesList());
    }

    if (tabNavSla) {
        tabNavSla.addEventListener('click', () => {
            if (activeReference) {
                loadTicketSlaAssignment(activeReference);
                loadTicketSlaClocks(activeReference);
                loadTicketSlaDeadlines(activeReference);
                loadTicketEscalations(activeReference);
            }
            loadBusinessSchedulesList();
            loadSlaPoliciesList();
            loadEscalationPoliciesList();
            loadSlaComplianceOverview();
            loadSlaInvestigations();
            loadSlaCorrectiveActions();
        });
    }

    // Module 49 Controls
    const btnTriggerEscalation = document.getElementById('btn-trigger-ticket-escalation');
    const btnRefreshEscalations = document.getElementById('btn-refresh-escalations');

    if (btnTriggerEscalation) {
        btnTriggerEscalation.addEventListener('click', async () => {
            if (!activeReference) {
                alert('Please select a ticket before escalating.');
                return;
            }
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Escalation triggers are prohibited.');
                return;
            }
            const reason = prompt('Please enter justification for escalating ticket ' + activeReference + ':');
            if (!reason || !reason.trim()) return;

            try {
                btnTriggerEscalation.disabled = true;
                btnTriggerEscalation.textContent = 'Escalating...';
                await agentApi.triggerEscalation({
                    ticketReference: activeReference,
                    triggerType: 'MANUAL_ESCALATION',
                    reason: reason.trim()
                });
                await loadTicketEscalations(activeReference);
                if (typeof loadTicketDetail === 'function') {
                    await loadTicketDetail(activeReference);
                }
            } catch (err) {
                alert(`Escalation failed: ${err.message}`);
            } finally {
                btnTriggerEscalation.disabled = false;
                btnTriggerEscalation.textContent = '⚡ Escalate';
            }
        });
    }

    if (btnRefreshEscalations) {
        btnRefreshEscalations.addEventListener('click', () => {
            if (activeReference) loadTicketEscalations(activeReference);
            loadEscalationPoliciesList();
        });
    }

    // Module 50 Controls: SLA Compliance Analytics, Investigations & Corrective Actions
    const selectCompliancePeriod = document.getElementById('select-compliance-period');
    const btnRefreshCompliance = document.getElementById('btn-refresh-compliance');
    const btnExportComplianceCsv = document.getElementById('btn-export-compliance-csv');
    const btnCreateInvestigation = document.getElementById('btn-create-investigation');
    const btnRefreshInvestigations = document.getElementById('btn-refresh-investigations');
    const btnCreateCorrectiveAction = document.getElementById('btn-create-corrective-action');
    const btnRefreshCorrectiveActions = document.getElementById('btn-refresh-corrective-actions');

    if (selectCompliancePeriod) {
        selectCompliancePeriod.addEventListener('change', (e) => {
            loadSlaComplianceOverview(e.target.value);
        });
    }

    if (btnRefreshCompliance) {
        btnRefreshCompliance.addEventListener('click', () => {
            const period = selectCompliancePeriod ? selectCompliancePeriod.value : 'LAST_30_DAYS';
            loadSlaComplianceOverview(period);
        });
    }

    if (btnExportComplianceCsv) {
        btnExportComplianceCsv.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Report export requires manager or admin privilege.');
                return;
            }
            try {
                const period = selectCompliancePeriod ? selectCompliancePeriod.value : 'LAST_30_DAYS';
                const exportRes = await agentApi.exportSlaComplianceReport({ period, format: 'CSV' });
                if (exportRes && exportRes.csvContent) {
                    const blob = new Blob([exportRes.csvContent], { type: 'text/csv' });
                    const url = window.URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.setAttribute('href', url);
                    a.setAttribute('download', `sla-compliance-${period.toLowerCase()}.csv`);
                    document.body.appendChild(a);
                    a.click();
                    document.body.removeChild(a);
                } else {
                    alert('Export completed. Check console/logs for raw output.');
                }
            } catch (err) {
                alert('Export failed: ' + err.message);
            }
        });
    }

    if (btnCreateInvestigation) {
        btnCreateInvestigation.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Creating breach investigations is prohibited.');
                return;
            }
            const breachId = prompt('Enter Confirmed Breach ID to investigate (e.g. BREACH-DEMO-001):');
            if (!breachId) return;
            const summary = prompt('Enter investigation summary:');
            try {
                await agentApi.createBreachInvestigation({
                    breachId: breachId.trim(),
                    summary: summary || 'Investigation into SLA breach'
                });
                alert('Breach investigation initiated successfully.');
                loadSlaInvestigations();
                loadSlaComplianceOverview();
            } catch (err) {
                alert('Failed to initiate investigation: ' + err.message);
            }
        });
    }

    if (btnRefreshInvestigations) {
        btnRefreshInvestigations.addEventListener('click', () => {
            loadSlaInvestigations();
        });
    }

    if (btnCreateCorrectiveAction) {
        btnCreateCorrectiveAction.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Creating corrective actions is prohibited.');
                return;
            }
            const invId = prompt('Enter Parent Investigation ID (e.g. INV-DEMO-001):');
            if (!invId) return;
            const title = prompt('Enter Action Title:');
            if (!title) return;
            try {
                await agentApi.createCorrectiveAction({
                    investigationId: invId.trim(),
                    title: title.trim(),
                    category: 'PROCESS_IMPROVEMENT',
                    priority: 'HIGH',
                    ownerUserId: 101,
                    ownerName: 'Lead Support Specialist',
                    dueDate: new Date(Date.now() + 7 * 86400 * 1000).toISOString()
                });
                alert('Corrective action created successfully.');
                loadSlaCorrectiveActions();
                loadSlaComplianceOverview();
            } catch (err) {
                alert('Failed to create corrective action: ' + err.message);
            }
        });
    }

    if (btnRefreshCorrectiveActions) {
        btnRefreshCorrectiveActions.addEventListener('click', () => {
            loadSlaCorrectiveActions();
        });
    }

    // Module 48 Controls
    const btnRecalculateDeadlines = document.getElementById('btn-recalculate-sla-deadlines');
    const btnEvaluateBreaches = document.getElementById('btn-evaluate-sla-breaches');

    if (btnRecalculateDeadlines) {
        btnRecalculateDeadlines.addEventListener('click', async () => {
            if (!activeReference) return;
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Manual SLA recalculation is prohibited.');
                return;
            }
            try {
                btnRecalculateDeadlines.disabled = true;
                btnRecalculateDeadlines.textContent = 'Recalculating...';
                await agentApi.recalculateSlaDeadlines(activeReference, 'MANUAL_RECALCULATION');
                await loadTicketSlaDeadlines(activeReference);
            } catch (err) {
                alert(`Recalculation failed: ${err.message}`);
            } finally {
                btnRecalculateDeadlines.disabled = false;
                btnRecalculateDeadlines.textContent = '⚙ Recalculate';
            }
        });
    }

    if (btnEvaluateBreaches) {
        btnEvaluateBreaches.addEventListener('click', async () => {
            if (!activeReference) return;
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Breach evaluation execution is prohibited.');
                return;
            }
            try {
                btnEvaluateBreaches.disabled = true;
                btnEvaluateBreaches.textContent = 'Evaluating...';
                await agentApi.evaluateTicketSlaBreaches(activeReference);
                await loadTicketSlaDeadlines(activeReference);
            } catch (err) {
                alert(`Breach evaluation failed: ${err.message}`);
            } finally {
                btnEvaluateBreaches.disabled = false;
                btnEvaluateBreaches.textContent = '🔍 Evaluate';
            }
        });
    }
}

export async function loadTicketSlaAssignment(ticketReference, detail = null) {
    const container = document.getElementById('sla-ticket-assignment-info');
    if (!container || !ticketReference) return;

    try {
        let assignment = await agentApi.getTicketSlaAssignment(ticketReference);

        if (!assignment && detail) {
            // Resolve SLA if not yet assigned
            const resolveReq = {
                ticketReference: ticketReference,
                priority: detail.priority,
                severity: detail.severity,
                categoryCode: detail.categoryCode,
                channel: detail.channel,
                companyId: detail.companyId
            };
            const res = await agentApi.resolveTicketSla(resolveReq);
            if (res && res.matchedPolicy) {
                assignment = {
                    policyId: res.matchedPolicy.id,
                    policyName: res.matchedPolicy.name,
                    policyVersion: res.policyVersion,
                    outcome: res.outcome,
                    resolutionRationale: res.resolutionRationale,
                    commitments: res.matchedPolicy.commitments || []
                };
            }
        }

        if (!assignment) {
            container.innerHTML = '<div style="color: #64748b; padding: 8px;">No SLA policy applicable to this ticket.</div>';
            return;
        }

        const commitmentsHtml = (assignment.commitments || []).map(c => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 12px; display: flex; justify-content: space-between; align-items: center;">
                <span style="font-weight: 600; color: #f8fafc; font-size: 11px;">${escapeHtml(c.commitmentType)}</span>
                <span style="font-family: monospace; color: #38bdf8; font-weight: 700; font-size: 12px;">${c.targetMinutes} min (${c.businessHoursOnly ? 'Business Hours' : '24x7'})</span>
            </div>
        `).join('');

        const outcomeBadgeBg = assignment.outcome === 'MATCHED' ? 'rgba(34, 197, 94, 0.2)' :
            (assignment.outcome === 'DEFAULT_APPLIED' ? 'rgba(56, 189, 248, 0.2)' : 'rgba(245, 158, 11, 0.2)');
        const outcomeBadgeColor = assignment.outcome === 'MATCHED' ? '#22c55e' :
            (assignment.outcome === 'DEFAULT_APPLIED' ? '#38bdf8' : '#f59e0b');

        container.innerHTML = `
            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                <div>
                    <span style="font-size: 13px; font-weight: 700; color: #f8fafc;">${escapeHtml(assignment.policyName || assignment.policyId)}</span>
                    <span style="font-size: 10px; color: #94a3b8; margin-left: 6px;">(Version ${assignment.policyVersion || 1})</span>
                </div>
                <span style="background: ${outcomeBadgeBg}; color: ${outcomeBadgeColor}; padding: 2px 8px; border-radius: 4px; font-size: 10px; font-weight: 700;">
                    ${escapeHtml(assignment.outcome || 'ASSIGNED')}
                </span>
            </div>
            ${assignment.resolutionRationale ? `<div style="font-size: 11px; color: #94a3b8; margin-bottom: 8px;">${escapeHtml(assignment.resolutionRationale)}</div>` : ''}
            <div style="display: flex; flex-direction: column; gap: 6px;">
                ${commitmentsHtml}
            </div>
        `;
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load ticket SLA: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadSlaPoliciesList() {
    const container = document.getElementById('container-sla-policies-list');
    if (!container) return;

    const scopeFilter = document.getElementById('select-sla-scope-filter');
    const scope = scopeFilter ? scopeFilter.value : '';

    try {
        const policies = await agentApi.getSlaPolicies({ scope });
        if (!Array.isArray(policies) || policies.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 12px;">No SLA policies configured for active scope.</div>';
            return;
        }

        container.innerHTML = policies.map(p => {
            const isDef = p.isDefault;
            const scopeBg = p.scope === 'TENANT' ? 'rgba(168, 85, 247, 0.15)' : 'rgba(56, 189, 248, 0.15)';
            const scopeColor = p.scope === 'TENANT' ? '#c084fc' : '#38bdf8';

            const commitmentsStr = (p.commitments || [])
                .map(c => `${c.commitmentType === 'FIRST_RESPONSE' ? 'Resp' : 'Res'}: ${c.targetMinutes}m`)
                .join(' &bull; ');

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; justify-content: space-between; align-items: center; gap: 8px;">
                    <div style="flex: 1;">
                        <div style="display: flex; align-items: center; gap: 6px; margin-bottom: 2px;">
                            <span style="background: ${scopeBg}; color: ${scopeColor}; padding: 1px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(p.scope)}${p.tenantId ? ` (${escapeHtml(p.tenantId)})` : ''}</span>
                            <span style="font-weight: 700; font-size: 12px; color: #f8fafc;">${escapeHtml(p.name)}</span>
                            ${isDef ? '<span style="background: rgba(34, 197, 94, 0.2); color: #22c55e; padding: 1px 6px; border-radius: 4px; font-size: 9px; font-weight: 700;">DEFAULT</span>' : ''}
                            <span class="ticket-badge-pill" style="font-size: 9px;">v${p.version}</span>
                        </div>
                        <div style="font-size: 11px; color: #cbd5e1;">${escapeHtml(p.description || '')}</div>
                        <div style="font-size: 10px; color: #38bdf8; margin-top: 2px;">${commitmentsStr}</div>
                    </div>
                    <span style="background: ${p.status === 'ACTIVE' ? 'rgba(34, 197, 94, 0.2)' : 'rgba(100, 116, 139, 0.2)'}; color: ${p.status === 'ACTIVE' ? '#22c55e' : '#94a3b8'}; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 600;">
                        ${escapeHtml(p.status)}
                    </span>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load SLA policies: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Module 47: SLA Clocks & Business Hours Schedules
// =========================================================================

export async function loadTicketSlaClocks(ticketReference) {
    const container = document.getElementById('sla-ticket-clocks-container');
    if (!container || !ticketReference) return;

    try {
        const clocks = await agentApi.getTicketSlaClocks(ticketReference);
        if (!Array.isArray(clocks) || clocks.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 8px;">No SLA clocks active for this ticket.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = clocks.map(clk => {
            const stateColors = {
                'RUNNING': { bg: 'rgba(34, 197, 94, 0.2)', text: '#22c55e' },
                'PAUSED': { bg: 'rgba(245, 158, 11, 0.2)', text: '#f59e0b' },
                'COMPLETED': { bg: 'rgba(56, 189, 248, 0.2)', text: '#38bdf8' },
                'CANCELLED': { bg: 'rgba(100, 116, 139, 0.2)', text: '#94a3b8' }
            };
            const slaStatusColors = {
                'WITHIN_SLA': { bg: 'rgba(34, 197, 94, 0.2)', text: '#22c55e' },
                'WARNING': { bg: 'rgba(245, 158, 11, 0.2)', text: '#f59e0b' },
                'BREACHED': { bg: 'rgba(239, 68, 68, 0.2)', text: '#ef4444' }
            };

            const sc = stateColors[clk.clockState] || stateColors['RUNNING'];
            const slac = slaStatusColors[clk.slaStatus] || slaStatusColors['WITHIN_SLA'];

            let actionBtnHtml = '';
            if (!isAuditor) {
                if (clk.clockState === 'RUNNING') {
                    actionBtnHtml = `<button type="button" class="btn-pause-sla-clock ticket-btn-secondary" data-clock-id="${escapeHtml(clk.id)}" style="font-size: 11px; padding: 2px 8px; color: #f59e0b; border-color: #f59e0b;">⏸️ Pause</button>`;
                } else if (clk.clockState === 'PAUSED') {
                    actionBtnHtml = `<button type="button" class="btn-resume-sla-clock ticket-btn-secondary" data-clock-id="${escapeHtml(clk.id)}" style="font-size: 11px; padding: 2px 8px; color: #22c55e; border-color: #22c55e;">▶️ Resume</button>`;
                }
            } else {
                actionBtnHtml = '<span style="font-size: 10px; color: #64748b;">(Auditor: Read-Only)</span>';
            }

            const formattedDeadline = clk.deadline ? new Date(clk.deadline).toLocaleString() : 'N/A';
            const progress = Math.min(100, Math.max(0, clk.progressPercentage || 0));

            return `
                <div class="ticket-sla-clock-item" style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; flex-direction: column; gap: 6px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-weight: 700; font-size: 12px; color: #f8fafc;">${escapeHtml(clk.commitmentType)}</span>
                            <span style="background: ${sc.bg}; color: ${sc.text}; padding: 1px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(clk.clockState)}</span>
                            <span style="background: ${slac.bg}; color: ${slac.text}; padding: 1px 6px; border-radius: 4px; font-weight: 700; font-size: 10px;">${escapeHtml(clk.slaStatus)}</span>
                        </div>
                        <div>${actionBtnHtml}</div>
                    </div>

                    <!-- Progress Bar -->
                    <div style="background: #0f172a; border-radius: 4px; height: 6px; overflow: hidden; width: 100%;">
                        <div style="background: ${clk.slaStatus === 'BREACHED' ? '#ef4444' : (clk.slaStatus === 'WARNING' ? '#f59e0b' : '#22c55e')}; width: ${progress}%; height: 100%;"></div>
                    </div>

                    <div style="display: flex; justify-content: space-between; font-size: 11px; color: #94a3b8;">
                        <span>Target: <strong style="color: #cbd5e1;">${clk.targetMinutes}m</strong> (${clk.businessHoursOnly ? 'Business Hours' : '24x7'})</span>
                        <span>Elapsed: <strong style="color: #cbd5e1;">${clk.accumulatedBusinessMinutes}m</strong></span>
                        <span>Remaining: <strong style="color: ${clk.remainingMinutes <= 0 ? '#ef4444' : '#38bdf8'};">${clk.remainingMinutes}m</strong></span>
                    </div>

                    <div style="display: flex; justify-content: space-between; font-size: 10px; color: #64748b;">
                        <span>Deadline: <span style="color: #cbd5e1;">${formattedDeadline}</span></span>
                        <span>Schedule: <span style="color: #cbd5e1;">${escapeHtml(clk.scheduleName || 'Continuous 24x7')}</span></span>
                    </div>
                </div>
            `;
        }).join('');

        // Attach pause/resume handlers
        container.querySelectorAll('.btn-pause-sla-clock').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const clockId = e.currentTarget.getAttribute('data-clock-id');
                const reason = prompt('Please enter pause reason:', 'Waiting on customer reply');
                if (reason !== null) {
                    try {
                        await agentApi.transitionSlaClock(clockId, 'PAUSED', reason);
                        await loadTicketSlaClocks(ticketReference);
                    } catch (err) {
                        alert(`Failed to pause clock: ${err.message}`);
                    }
                }
            });
        });

        container.querySelectorAll('.btn-resume-sla-clock').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const clockId = e.currentTarget.getAttribute('data-clock-id');
                try {
                    await agentApi.transitionSlaClock(clockId, 'RUNNING', 'Ticket resumed');
                    await loadTicketSlaClocks(ticketReference);
                } catch (err) {
                    alert(`Failed to resume clock: ${err.message}`);
                }
            });
        });

    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load SLA clocks: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadBusinessSchedulesList() {
    const container = document.getElementById('container-business-schedules-list');
    if (!container) return;

    try {
        const schedules = await agentApi.getBusinessSchedules();
        if (!Array.isArray(schedules) || schedules.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 10px;">No business schedules configured.</div>';
            return;
        }

        container.innerHTML = schedules.map(s => {
            const periodsCount = (s.operatingPeriods || []).length;
            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; justify-content: space-between; align-items: center;">
                    <div>
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-weight: 700; font-size: 12px; color: #f8fafc;">${escapeHtml(s.name)}</span>
                            ${s.isDefault ? '<span style="background: rgba(34, 197, 94, 0.2); color: #22c55e; padding: 1px 6px; border-radius: 4px; font-size: 9px; font-weight: 700;">DEFAULT</span>' : ''}
                        </div>
                        <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                            Timezone: <span style="color: #38bdf8;">${escapeHtml(s.timezone)}</span> &bull; ${periodsCount} operating periods
                            ${s.holidayCalendarId ? ` &bull; Linked Cal: <span style="color: #f59e0b;">${escapeHtml(s.holidayCalendarId)}</span>` : ''}
                        </div>
                    </div>
                    <span style="background: ${s.status === 'ACTIVE' ? 'rgba(34, 197, 94, 0.2)' : 'rgba(100, 116, 139, 0.2)'}; color: ${s.status === 'ACTIVE' ? '#22c55e' : '#94a3b8'}; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 600;">
                        ${escapeHtml(s.status)}
                    </span>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load schedules: ${escapeHtml(err.message)}</div>`;
    }
}

export async function handleCalcPreview() {
    const targetInput = document.getElementById('input-calc-target-minutes');
    const scheduleSelect = document.getElementById('select-calc-schedule');
    const resultContainer = document.getElementById('calc-preview-result');

    if (!resultContainer) return;

    const targetMinutes = parseInt(targetInput?.value || '120', 10);
    const scheduleId = scheduleSelect?.value || 'SCHED-GLOBAL-STANDARD';

    try {
        resultContainer.innerHTML = '<span style="color: #94a3b8;">Calculating...</span>';
        const preview = await agentApi.previewBusinessTime({
            scheduleId: scheduleId,
            startTime: new Date().toISOString(),
            targetMinutes: targetMinutes
        });

        if (preview && preview.calculatedEndTime) {
            const formattedDeadline = new Date(preview.calculatedEndTime).toLocaleString();
            resultContainer.innerHTML = `
                Target Deadline: <strong style="color: #34d399;">${formattedDeadline}</strong>
                (${preview.totalBusinessMinutes} business mins &bull; ${preview.totalCalendarMinutes} wall-clock mins &bull; ${escapeHtml(preview.timezone)})
            `;
        }
    } catch (err) {
        resultContainer.innerHTML = `<span style="color: #ef4444;">Calculation failed: ${escapeHtml(err.message)}</span>`;
    }
}

// =========================================================================
// Module 48: First-Response, Resolution Deadlines & SLA Breach Detection
// =========================================================================
export async function loadTicketSlaDeadlines(ticketReference) {
    const deadlinesContainer = document.getElementById('sla-deadlines-container');
    const breachesContainer = document.getElementById('sla-breaches-container');
    const breachBadge = document.getElementById('badge-ticket-breach-count');

    if (!ticketReference || !deadlinesContainer) return;

    try {
        const [deadlines, breaches] = await Promise.all([
            agentApi.getTicketSlaDeadlines(ticketReference).catch(() => []),
            agentApi.getSlaBreaches({ ticketReference }).catch(() => [])
        ]);

        // Render Deadlines
        if (!deadlines || deadlines.length === 0) {
            deadlinesContainer.innerHTML = `<div style="color: #64748b; font-size: 11px; text-align: center; padding: 6px;">No SLA deadlines calculated for this ticket.</div>`;
        } else {
            deadlinesContainer.innerHTML = deadlines.map(d => {
                let statusColor = '#38bdf8';
                let statusBg = 'rgba(56, 189, 248, 0.2)';
                if (d.status === 'MET') {
                    statusColor = '#22c55e';
                    statusBg = 'rgba(34, 197, 94, 0.2)';
                } else if (d.status === 'OVERDUE') {
                    statusColor = '#f59e0b';
                    statusBg = 'rgba(245, 158, 11, 0.2)';
                } else if (d.status === 'BREACHED') {
                    statusColor = '#ef4444';
                    statusBg = 'rgba(239, 68, 68, 0.2)';
                } else if (d.status === 'PAUSED') {
                    statusColor = '#eab308';
                    statusBg = 'rgba(234, 179, 8, 0.2)';
                }

                const deadlineFormatted = d.targetDeadline ? new Date(d.targetDeadline).toLocaleString() : 'N/A';
                const completedFormatted = d.actualCompletionTime ? new Date(d.actualCompletionTime).toLocaleString() : null;

                return `
                    <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                            <span style="font-weight: 700; font-size: 12px; color: #f8fafc;">
                                ${d.commitmentType === 'FIRST_RESPONSE' ? '⚡ First-Response Target' : '🎯 Resolution Target'}
                            </span>
                            <span style="background: ${statusBg}; color: ${statusColor}; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 700;">
                                ${escapeHtml(d.status)}
                            </span>
                        </div>
                        <div style="font-size: 11px; color: #94a3b8; display: grid; grid-template-columns: auto 1fr; gap: 4px 8px; margin-top: 4px;">
                            <span style="color: #64748b;">Target Deadline:</span>
                            <span style="color: #cbd5e1; font-weight: 600;">${deadlineFormatted}</span>
                            <span style="color: #64748b;">Target Window:</span>
                            <span>${d.targetMinutes} business mins</span>
                            ${completedFormatted ? `
                                <span style="color: #64748b;">Completed At:</span>
                                <span style="color: ${d.status === 'MET' ? '#22c55e' : '#ef4444'}; font-weight: 600;">${completedFormatted}</span>
                            ` : ''}
                            ${d.isOverdue && d.status !== 'MET' ? `
                                <span style="color: #ef4444; font-weight: 600;">Overdue By:</span>
                                <span style="color: #ef4444; font-weight: 600;">${d.overdueMinutes || 0} mins</span>
                            ` : ''}
                            <span style="color: #64748b;">Schedule:</span>
                            <span style="color: #38bdf8;">${escapeHtml(d.businessScheduleId || '24x7')}</span>
                        </div>
                    </div>
                `;
            }).join('');
        }

        // Render Breaches
        if (breachBadge) {
            breachBadge.textContent = `${breaches.length} Breach${breaches.length === 1 ? '' : 'es'}`;
            breachBadge.style.background = breaches.length > 0 ? '#7f1d1d' : '#14532d';
            breachBadge.style.color = breaches.length > 0 ? '#fecaca' : '#bbf7d0';
        }

        if (!breaches || breaches.length === 0) {
            if (breachesContainer) {
                breachesContainer.innerHTML = `<div style="color: #64748b; font-size: 11px; text-align: center; padding: 6px;">No confirmed SLA breaches for this ticket.</div>`;
            }
        } else if (breachesContainer) {
            breachesContainer.innerHTML = breaches.map(b => {
                const breachTimeFormatted = b.breachedAt ? new Date(b.breachedAt).toLocaleString() : 'N/A';
                return `
                    <div style="background: rgba(239, 68, 68, 0.1); border: 1px solid rgba(239, 68, 68, 0.3); border-radius: 6px; padding: 8px;">
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                            <span style="font-size: 11px; font-weight: 700; color: #f87171;">
                                ⚠️ ${escapeHtml(b.breachReason)}
                            </span>
                            <span style="font-size: 9px; padding: 1px 4px; border-radius: 4px; background: #7f1d1d; color: #fecaca; font-weight: 700;">
                                ${escapeHtml(b.breachStatus)}
                            </span>
                        </div>
                        <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                            Breached at: <span style="color: #cbd5e1;">${breachTimeFormatted}</span>
                            &bull; Target: ${b.targetMinutes}m &bull; Overdue: <strong style="color: #f87171;">${b.overdueMinutes}m</strong>
                        </div>
                    </div>
                `;
            }).join('');
        }
    } catch (err) {
        if (deadlinesContainer) {
            deadlinesContainer.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load SLA deadlines: ${escapeHtml(err.message)}</div>`;
        }
    }
}

// =========================================================================
// Module 49: Escalation Workflows, Multi-Level Routing & Ownership Transfer
// =========================================================================
export async function loadTicketEscalations(ticketReference) {
    const container = document.getElementById('ticket-escalations-container');
    if (!ticketReference || !container) return;

    try {
        const escalations = await agentApi.getTicketEscalations(ticketReference).catch(() => []);
        if (!escalations || escalations.length === 0) {
            container.innerHTML = `<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No active escalation workflows for this ticket.</div>`;
            return;
        }

        container.innerHTML = escalations.map(esc => {
            let statusColor = '#ec4899';
            let statusBg = 'rgba(236, 72, 153, 0.2)';
            if (esc.status === 'COMPLETED' || esc.status === 'ACKNOWLEDGED') {
                statusColor = '#22c55e';
                statusBg = 'rgba(34, 197, 94, 0.2)';
            } else if (esc.status === 'FAILED') {
                statusColor = '#ef4444';
                statusBg = 'rgba(239, 68, 68, 0.2)';
            } else if (esc.status === 'AWAITING_ACKNOWLEDGEMENT') {
                statusColor = '#f59e0b';
                statusBg = 'rgba(245, 158, 11, 0.2)';
            }

            const isAwaitingAck = esc.status === 'AWAITING_ACKNOWLEDGEMENT' || esc.status === 'ASSIGNED';
            const canAdvance = esc.status !== 'COMPLETED' && esc.status !== 'CANCELLED';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <span style="font-weight: 700; font-size: 12px; color: #f8fafc;">
                            Level ${esc.currentLevelNumber} of ${esc.maxLevelNumber} &bull; ${escapeHtml(esc.currentTargetType)}
                        </span>
                        <span style="background: ${statusBg}; color: ${statusColor}; padding: 2px 6px; border-radius: 4px; font-size: 10px; font-weight: 700;">
                            ${escapeHtml(esc.status)}
                        </span>
                    </div>
                    <div style="font-size: 11px; color: #94a3b8; display: grid; grid-template-columns: auto 1fr; gap: 4px 8px; margin-top: 4px;">
                        <span style="color: #64748b;">Target:</span>
                        <span style="color: #cbd5e1; font-weight: 600;">${escapeHtml(esc.currentAssigneeName || esc.currentTargetId)}</span>
                        <span style="color: #64748b;">Trigger Reason:</span>
                        <span style="color: #fca5a5;">${escapeHtml(esc.triggerReason)}</span>
                        ${esc.previousAssigneeName ? `
                            <span style="color: #64748b;">Previous Assignee:</span>
                            <span>${escapeHtml(esc.previousAssigneeName)}</span>
                        ` : ''}
                        ${esc.acknowledgementDeadline ? `
                            <span style="color: #64748b;">Ack Deadline:</span>
                            <span style="color: #f59e0b;">${new Date(esc.acknowledgementDeadline).toLocaleTimeString()}</span>
                        ` : ''}
                    </div>

                    <div style="display: flex; gap: 6px; margin-top: 8px; justify-content: flex-end;">
                        ${isAwaitingAck ? `
                            <button type="button" class="ticket-btn-secondary btn-ack-esc" data-esc-id="${esc.id}" style="font-size: 10px; padding: 2px 6px; color: #34d399;">✓ Acknowledge</button>
                        ` : ''}
                        ${canAdvance ? `
                            <button type="button" class="ticket-btn-secondary btn-advance-esc" data-esc-id="${esc.id}" style="font-size: 10px; padding: 2px 6px; color: #f472b6;">⏩ Next Level</button>
                            <button type="button" class="ticket-btn-secondary btn-cancel-esc" data-esc-id="${esc.id}" style="font-size: 10px; padding: 2px 6px; color: #94a3b8;">✕ Cancel</button>
                        ` : ''}
                    </div>
                </div>
            `;
        }).join('');

        // Wire event handlers
        container.querySelectorAll('.btn-ack-esc').forEach(btn => {
            btn.addEventListener('click', async () => {
                const escId = btn.getAttribute('data-esc-id');
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access. Acknowledgement is prohibited.');
                    return;
                }
                try {
                    await agentApi.acknowledgeEscalation(escId, 'Acknowledged by support workspace user');
                    await loadTicketEscalations(ticketReference);
                } catch (e) {
                    alert('Acknowledgement failed: ' + e.message);
                }
            });
        });

        container.querySelectorAll('.btn-advance-esc').forEach(btn => {
            btn.addEventListener('click', async () => {
                const escId = btn.getAttribute('data-esc-id');
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access. Advancement is prohibited.');
                    return;
                }
                const reason = prompt('Reason for advancing escalation to next level:');
                if (!reason || !reason.trim()) return;
                try {
                    await agentApi.advanceEscalation(escId, reason.trim());
                    await loadTicketEscalations(ticketReference);
                } catch (e) {
                    alert('Advancement failed: ' + e.message);
                }
            });
        });

        container.querySelectorAll('.btn-cancel-esc').forEach(btn => {
            btn.addEventListener('click', async () => {
                const escId = btn.getAttribute('data-esc-id');
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access. Cancellation is prohibited.');
                    return;
                }
                const reason = prompt('Reason for cancelling escalation:');
                if (!reason || !reason.trim()) return;
                try {
                    await agentApi.cancelEscalation(escId, reason.trim());
                    await loadTicketEscalations(ticketReference);
                } catch (e) {
                    alert('Cancellation failed: ' + e.message);
                }
            });
        });

    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load escalations: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadEscalationPoliciesList() {
    const container = document.getElementById('container-escalation-policies-list');
    const badge = document.getElementById('badge-escalation-policy-count');
    if (!container) return;

    try {
        const policies = await agentApi.getEscalationPolicies().catch(() => []);
        if (badge) badge.textContent = `${policies.length} Polic${policies.length === 1 ? 'y' : 'ies'}`;

        if (!policies || policies.length === 0) {
            container.innerHTML = `<div style="color: #64748b; font-size: 11px; text-align: center; padding: 6px;">No configured escalation policies.</div>`;
            return;
        }

        container.innerHTML = policies.map(p => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <div style="font-weight: 700; font-size: 11px; color: #f8fafc;">${escapeHtml(p.name)}</div>
                    <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                        Scope: <span style="color: #38bdf8;">${escapeHtml(p.scope)}</span> &bull; ${p.levels ? p.levels.length : 0} Levels
                    </div>
                </div>
                <span style="background: ${p.status === 'ACTIVE' ? 'rgba(34, 197, 94, 0.2)' : 'rgba(100, 116, 139, 0.2)'}; color: ${p.status === 'ACTIVE' ? '#22c55e' : '#94a3b8'}; padding: 1px 6px; border-radius: 4px; font-size: 9px; font-weight: 700;">
                    ${escapeHtml(p.status)}
                </span>
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load policies: ${escapeHtml(err.message)}</div>`;
    }
}

// Module 50: SLA Compliance Analytics, Breach Investigations & Corrective Actions
export async function loadSlaComplianceOverview(period = 'LAST_30_DAYS') {
    const elFrRate = document.getElementById('metric-fr-compliance');
    const elFrEval = document.getElementById('metric-fr-evaluated');
    const elResRate = document.getElementById('metric-res-compliance');
    const elResEval = document.getElementById('metric-res-evaluated');
    const elBreaches = document.getElementById('metric-total-breaches');
    const elBreachRate = document.getElementById('metric-breach-rate');
    const elInvsActions = document.getElementById('metric-invs-actions-count');
    const containerPri = document.getElementById('container-compliance-priority');
    const containerQueue = document.getElementById('container-compliance-queue');

    if (!elFrRate) return;

    try {
        const data = await agentApi.getSlaComplianceOverview({ period }).catch(() => null);
        if (!data) return;

        if (elFrRate) elFrRate.textContent = `${data.firstResponse ? data.firstResponse.complianceRate : 100}%`;
        if (elFrEval) elFrEval.textContent = `${data.firstResponse ? data.firstResponse.totalEvaluated : 0} evaluated (${data.firstResponse ? data.firstResponse.metCount : 0} met)`;
        if (elResRate) elResRate.textContent = `${data.resolution ? data.resolution.complianceRate : 100}%`;
        if (elResEval) elResEval.textContent = `${data.resolution ? data.resolution.totalEvaluated : 0} evaluated (${data.resolution ? data.resolution.metCount : 0} met)`;
        if (elBreaches) elBreaches.textContent = `${data.breachSummary ? data.breachSummary.totalConfirmedBreaches : 0}`;
        if (elBreachRate) elBreachRate.textContent = `Rate: ${data.breachSummary ? data.breachSummary.overallBreachRate : 0}%`;
        if (elInvsActions) elInvsActions.textContent = `${data.activeInvestigationsCount || 0} / ${data.pendingCorrectiveActionsCount || 0}`;

        if (containerPri) {
            const list = data.priorityBreakdown || [];
            if (list.length === 0) {
                containerPri.innerHTML = '<div style="color: #64748b; font-size: 10px;">No priority breakdown data.</div>';
            } else {
                containerPri.innerHTML = list.map(item => `
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                        <span style="font-weight: 600; color: #f8fafc;">${escapeHtml(item.priority)}</span>
                        <span style="color: ${item.complianceRate >= 90 ? '#34d399' : '#f87171'}; font-weight: 700;">${item.complianceRate}% (${item.metCount}/${item.totalEvaluated})</span>
                    </div>
                `).join('');
            }
        }

        if (containerQueue) {
            const list = data.queueBreakdown || [];
            if (list.length === 0) {
                containerQueue.innerHTML = '<div style="color: #64748b; font-size: 10px;">No queue breakdown data.</div>';
            } else {
                containerQueue.innerHTML = list.map(item => `
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                        <span style="color: #f8fafc;">${escapeHtml(item.queueName || item.queueId)}</span>
                        <span style="color: #f87171; font-weight: 700;">${item.breachedCount} breaches (${item.complianceRate}%)</span>
                    </div>
                `).join('');
            }
        }
    } catch (err) {
        console.warn('Failed to load SLA compliance overview:', err);
    }
}

export async function loadSlaInvestigations() {
    const container = document.getElementById('container-breach-investigations-list');
    if (!container) return;

    try {
        const invs = await agentApi.getBreachInvestigations({ size: 20 }).catch(() => []);
        if (!invs || invs.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No recorded breach investigations.</div>';
            return;
        }

        container.innerHTML = invs.map(inv => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                    <span style="font-weight: 700; font-size: 11px; color: #fbbf24;">${escapeHtml(inv.id)} &bull; ${escapeHtml(inv.ticketReference)}</span>
                    <span style="background: ${inv.status === 'COMPLETED' ? 'rgba(34, 197, 94, 0.2)' : 'rgba(251, 191, 36, 0.2)'}; color: ${inv.status === 'COMPLETED' ? '#22c55e' : '#fbbf24'}; padding: 1px 6px; border-radius: 4px; font-size: 9px; font-weight: 700;">
                        ${escapeHtml(inv.status)}
                    </span>
                </div>
                <div style="font-size: 11px; color: #f8fafc; font-weight: 500;">${escapeHtml(inv.summary || 'Breach Investigation')}</div>
                <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                    Cause: <span style="color: #38bdf8;">${escapeHtml(inv.causeClassification || 'UNDETERMINED')}</span> &bull; Investigator: ${escapeHtml(inv.assignedInvestigatorName || 'Unassigned')}
                </div>
                ${inv.findings ? `<div style="font-size: 10px; color: #cbd5e1; margin-top: 4px; background: #0f172a; padding: 4px 6px; border-radius: 4px;">${escapeHtml(inv.findings)}</div>` : ''}
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load investigations: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadSlaCorrectiveActions() {
    const container = document.getElementById('container-corrective-actions-list');
    if (!container) return;

    try {
        const actions = await agentApi.getCorrectiveActions({ size: 20 }).catch(() => []);
        if (!actions || actions.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No recorded corrective actions.</div>';
            return;
        }

        container.innerHTML = actions.map(act => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                    <span style="font-weight: 700; font-size: 11px; color: #a78bfa;">${escapeHtml(act.id)} &bull; ${escapeHtml(act.priority)}</span>
                    <span style="background: ${act.status === 'VERIFIED' ? 'rgba(34, 197, 94, 0.2)' : act.overdue ? 'rgba(239, 68, 68, 0.2)' : 'rgba(167, 139, 250, 0.2)'}; color: ${act.status === 'VERIFIED' ? '#22c55e' : act.overdue ? '#ef4444' : '#a78bfa'}; padding: 1px 6px; border-radius: 4px; font-size: 9px; font-weight: 700;">
                        ${act.overdue ? 'OVERDUE: ' : ''}${escapeHtml(act.status)}
                    </span>
                </div>
                <div style="font-size: 11px; color: #f8fafc; font-weight: 500;">${escapeHtml(act.title)}</div>
                <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                    Category: <span style="color: #38bdf8;">${escapeHtml(act.category)}</span> &bull; Owner: ${escapeHtml(act.ownerName || 'Unassigned')}
                </div>
                ${act.progressNotes ? `<div style="font-size: 10px; color: #cbd5e1; margin-top: 4px; background: #0f172a; padding: 4px 6px; border-radius: 4px;">Progress: ${escapeHtml(act.progressNotes)}</div>` : ''}
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load corrective actions: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Module 51: Support Administration Service & Centralized Configuration Governance
// =========================================================================
export function setupSupportAdminControls() {
    const tabNavAdmin = document.getElementById('tab-nav-admin');
    const btnRefreshAdmin = document.getElementById('btn-refresh-admin');
    const btnRunValidation = document.getElementById('btn-run-validation');

    if (tabNavAdmin) {
        tabNavAdmin.addEventListener('click', () => {
            loadSupportAdminOverview();
            loadSupportAdminDomains();
            loadSupportAdminAudit();
            loadSupportDepartments();
            loadSupportTeams();
            loadSupportQueues();
        });
    }

    if (btnRefreshAdmin) {
        btnRefreshAdmin.addEventListener('click', () => {
            loadSupportAdminOverview();
            loadSupportAdminDomains();
            loadSupportAdminAudit();
            loadSupportDepartments();
            loadSupportTeams();
            loadSupportQueues();
        });
    }

    setupDepartmentControls();
    setupTeamControls();
    setupSpecialistQueueControls();

    if (btnRunValidation) {
        btnRunValidation.addEventListener('click', async () => {
            const domainSelect = document.getElementById('select-validate-domain');
            const codeInput = document.getElementById('input-validate-code');
            const resultBox = document.getElementById('container-validation-result');
            if (!domainSelect || !codeInput || !resultBox) return;

            const domain = domainSelect.value;
            const code = codeInput.value.trim();
            if (!code) {
                resultBox.innerHTML = '<span style="color: #f87171;">Please enter a configuration code or identifier.</span>';
                return;
            }

            resultBox.innerHTML = '<span style="color: #94a3b8;">Validating configuration...</span>';

            try {
                const res = await agentApi.validateSupportConfig({
                    domain: domain,
                    configurationCode: code,
                    configurationPayload: { name: code }
                });

                if (res.valid) {
                    resultBox.innerHTML = `
                        <div style="color: #34d399; font-weight: 600;">✓ Validation Passed (Score: ${res.validationScore}/100)</div>
                        <div style="color: #94a3b8; font-size: 10px; margin-top: 2px;">Domain: ${escapeHtml(res.domain)} &bull; Code: ${escapeHtml(res.configurationCode)}</div>
                    `;
                } else {
                    const issues = (res.issues || []).map(i => `<li>${escapeHtml(i)}</li>`).join('');
                    resultBox.innerHTML = `
                        <div style="color: #f87171; font-weight: 600;">✗ Validation Failed (Score: ${res.validationScore}/100)</div>
                        <ul style="margin: 4px 0 0 16px; padding: 0; color: #fca5a5;">${issues || '<li>Failed validation checks</li>'}</ul>
                    `;
                }
            } catch (err) {
                resultBox.innerHTML = `<span style="color: #f87171;">Validation failed: ${escapeHtml(err.message)}</span>`;
            }
        });
    }
}

export async function loadSupportAdminOverview() {
    try {
        const overview = await agentApi.getSupportAdminOverview();
        if (!overview) return;

        const totalDomainsEl = document.getElementById('metric-admin-total-domains');
        const totalRecordsEl = document.getElementById('metric-admin-total-records');
        const auditCountEl = document.getElementById('metric-admin-audit-count');
        const governanceModeEl = document.getElementById('metric-admin-governance-mode');
        const badgeStatusEl = document.getElementById('badge-admin-system-status');

        if (totalDomainsEl) totalDomainsEl.textContent = overview.totalRegisteredDomains ?? 10;
        if (totalRecordsEl) totalRecordsEl.textContent = overview.totalActiveConfigurationRecords ?? 0;
        if (auditCountEl) auditCountEl.textContent = overview.totalAuditLogEntries ?? 0;
        if (governanceModeEl) governanceModeEl.textContent = overview.governanceMode || 'STRICT';
        if (badgeStatusEl) badgeStatusEl.textContent = overview.systemStatus || 'ACTIVE';
    } catch (err) {
        console.error('Failed to load support admin overview', err);
    }
}

export async function loadSupportAdminDomains() {
    const container = document.getElementById('container-admin-domains-list');
    if (!container) return;

    try {
        const domains = await agentApi.getSupportAdminDomains().catch(() => []);
        if (!domains || domains.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; grid-column: span 2; padding: 12px;">No configuration domains registered.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = domains.map(dom => {
            const statusColor = dom.status === 'ACTIVE' ? '#22c55e' : '#94a3b8';
            const statusBg = dom.status === 'ACTIVE' ? 'rgba(34, 197, 94, 0.15)' : 'rgba(148, 163, 184, 0.15)';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; flex-direction: column; justify-content: space-between;">
                    <div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                            <span style="font-size: 12px; font-weight: 700; color: #f8fafc;">${escapeHtml(dom.displayName)}</span>
                            <span style="background: ${statusBg}; color: ${statusColor}; font-size: 9px; font-weight: 700; padding: 1px 6px; border-radius: 4px;">${escapeHtml(dom.status)}</span>
                        </div>
                        <div style="font-size: 10px; color: #94a3b8; margin-bottom: 6px;">
                            Owner: <span style="color: #38bdf8;">${escapeHtml(dom.owningModule)}</span> &bull; Scope: <span style="color: #a78bfa;">${escapeHtml(dom.defaultScope)}</span>
                        </div>
                        <div style="font-size: 11px; color: #cbd5e1; margin-bottom: 6px; line-height: 1.3;">
                            ${escapeHtml(dom.description)}
                        </div>
                    </div>
                    <div style="border-top: 1px solid #334155; padding-top: 6px; display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                        <span style="color: #34d399; font-weight: 600;">${dom.activeRecordCount ?? 0} active records</span>
                        <div style="display: flex; gap: 4px;">
                            ${isAuditor ? 
                                '<span style="color: #64748b; font-style: italic;">Auditor (Read-Only)</span>' :
                                `<button type="button" class="btn-domain-op ticket-btn-secondary" data-domain="${escapeHtml(dom.domainCode)}" data-op="${dom.status === 'ACTIVE' ? 'DEACTIVATE' : 'ACTIVATE'}" style="font-size: 9px; padding: 2px 6px;">
                                    ${dom.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                                </button>`
                            }
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        // Wire operation buttons
        container.querySelectorAll('.btn-domain-op').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access. Centralized configuration operations are prohibited.');
                    return;
                }
                const domainCode = btn.getAttribute('data-domain');
                const operation = btn.getAttribute('data-op');
                const reason = prompt(`Reason for ${operation} on ${domainCode}:`);
                if (!reason || !reason.trim()) return;

                try {
                    btn.disabled = true;
                    btn.textContent = 'Executing...';
                    await agentApi.executeSupportAdminOperation({
                        domain: domainCode,
                        operation: operation,
                        targetConfigurationId: domainCode,
                        reason: reason.trim()
                    });
                    await loadSupportAdminDomains();
                    await loadSupportAdminAudit();
                    await loadSupportAdminOverview();
                } catch (err) {
                    alert('Operation failed: ' + err.message);
                    btn.disabled = false;
                    btn.textContent = operation === 'ACTIVE' ? 'Activate' : 'Deactivate';
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load domains: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadSupportAdminAudit() {
    const container = document.getElementById('container-admin-audit-logs');
    const badgeCount = document.getElementById('badge-admin-audit-count');
    if (!container) return;

    try {
        const logs = await agentApi.getSupportAdminAudit({ size: 20 }).catch(() => []);
        if (badgeCount) badgeCount.textContent = `${logs.length} entries`;

        if (!logs || logs.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No administrative audit entries found.</div>';
            return;
        }

        container.innerHTML = logs.map(log => {
            const timeStr = log.timestamp ? new Date(log.timestamp).toLocaleString() : 'N/A';
            const resultColor = log.resultStatus === 'SUCCESS' ? '#22c55e' : '#f87171';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8;">${escapeHtml(log.domain || 'GENERAL')} &bull; ${escapeHtml(log.action)}</span>
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-size: 9px; color: #64748b;">${escapeHtml(timeStr)}</span>
                            <span style="color: ${resultColor}; font-size: 9px; font-weight: 700;">${escapeHtml(log.resultStatus)}</span>
                        </div>
                    </div>
                    <div style="font-size: 11px; color: #f8fafc; font-weight: 500;">${escapeHtml(log.details || log.action)}</div>
                    <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">
                        Actor: <span style="color: #cbd5e1;">${escapeHtml(log.actorName || 'System')} (${log.actorUserId || 'N/A'})</span> &bull; Scope: ${escapeHtml(log.scope || 'GLOBAL')}
                        ${log.changeSummary ? ` &bull; Diff: <span style="color: #fbbf24;">${escapeHtml(log.changeSummary)}</span>` : ''}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px;">Failed to load audit logs: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Module 52: Support Team, Department & Specialist Queue Management
// =========================================================================
export function setupDepartmentControls() {
    const btnCreateDept = document.getElementById('btn-create-department');
    const btnRefreshDepts = document.getElementById('btn-refresh-departments');

    if (btnRefreshDepts) {
        btnRefreshDepts.addEventListener('click', () => loadSupportDepartments());
    }

    if (btnCreateDept) {
        btnCreateDept.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Creating departments is prohibited.');
                return;
            }
            const code = prompt('Enter Department Code (e.g. CUSTOMER_SUCCESS, ESCALATION_OPERATIONS):');
            if (!code || !code.trim()) return;
            const name = prompt('Enter Department Display Name:');
            if (!name || !name.trim()) return;
            const desc = prompt('Enter Department Description:');
            if (!desc || !desc.trim()) return;

            try {
                btnCreateDept.disabled = true;
                await agentApi.createSupportDepartment({
                    code: code.trim().toUpperCase(),
                    name: name.trim(),
                    description: desc.trim(),
                    scopeType: 'GLOBAL',
                    reason: 'Admin workspace department creation'
                });
                alert('Department created successfully.');
                await loadSupportDepartments();
            } catch (err) {
                alert('Failed to create department: ' + err.message);
            } finally {
                btnCreateDept.disabled = false;
            }
        });
    }
}

export function setupTeamControls() {
    const btnCreateTeam = document.getElementById('btn-create-team');
    const btnRefreshTeams = document.getElementById('btn-refresh-teams');
    const deptFilter = document.getElementById('select-team-dept-filter');

    if (btnRefreshTeams) {
        btnRefreshTeams.addEventListener('click', () => loadSupportTeams());
    }

    if (deptFilter) {
        deptFilter.addEventListener('change', () => loadSupportTeams());
    }

    if (btnCreateTeam) {
        btnCreateTeam.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Creating teams is prohibited.');
                return;
            }
            const name = prompt('Enter Team Name:');
            if (!name || !name.trim()) return;
            const desc = prompt('Enter Team Description:');
            if (!desc || !desc.trim()) return;
            const dept = prompt('Enter Department Code (e.g. CUSTOMER_SUPPORT, TECHNICAL_OPERATIONS):');
            if (!dept || !dept.trim()) return;

            try {
                btnCreateTeam.disabled = true;
                await agentApi.createSupportTeam({
                    name: name.trim(),
                    description: desc.trim(),
                    department: dept.trim().toUpperCase(),
                    scopeType: 'GLOBAL',
                    reason: 'Admin workspace team creation'
                });
                alert('Support team created successfully.');
                await loadSupportTeams();
            } catch (err) {
                alert('Failed to create team: ' + err.message);
            } finally {
                btnCreateTeam.disabled = false;
            }
        });
    }
}

export function setupSpecialistQueueControls() {
    const btnCreateQueue = document.getElementById('btn-create-specialist-queue');
    const btnRefreshQueues = document.getElementById('btn-refresh-specialist-queues');

    if (btnRefreshQueues) {
        btnRefreshQueues.addEventListener('click', () => loadSupportQueues());
    }

    if (btnCreateQueue) {
        btnCreateQueue.addEventListener('click', async () => {
            if (isQualityAuditor()) {
                alert('Support Quality Auditors have read-only access. Creating queues is prohibited.');
                return;
            }
            const qId = prompt('Enter Queue ID (e.g. QUEUE-TIER2-TECH):');
            if (!qId || !qId.trim()) return;
            const name = prompt('Enter Queue Name:');
            if (!name || !name.trim()) return;
            const desc = prompt('Enter Queue Description:');
            const deptId = prompt('Enter Associated Department ID (optional, e.g. DEPT-TECHNICAL-OPERATIONS):');

            try {
                btnCreateQueue.disabled = true;
                await agentApi.createSupportQueue({
                    queueId: qId.trim().toUpperCase(),
                    name: name.trim(),
                    description: desc ? desc.trim() : '',
                    departmentId: deptId ? deptId.trim() : null,
                    scopeType: 'GLOBAL'
                });
                alert('Specialist queue created successfully.');
                await loadSupportQueues();
            } catch (err) {
                alert('Failed to create queue: ' + err.message);
            } finally {
                btnCreateQueue.disabled = false;
            }
        });
    }
}

export async function loadSupportDepartments() {
    const container = document.getElementById('container-admin-departments-list');
    const countBadge = document.getElementById('badge-departments-count');
    const deptFilter = document.getElementById('select-team-dept-filter');
    if (!container) return;

    try {
        const depts = await agentApi.getSupportDepartments().catch(() => []);
        if (countBadge) countBadge.textContent = `${depts.length} Departments`;

        if (deptFilter && depts.length > 0) {
            const currentVal = deptFilter.value;
            deptFilter.innerHTML = '<option value="">All Departments</option>' +
                depts.map(d => `<option value="${escapeHtml(d.code)}">${escapeHtml(d.name)}</option>`).join('');
            deptFilter.value = currentVal;
        }

        if (!depts || depts.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No departments found.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = depts.map(d => {
            const isActive = d.status === 'ACTIVE';
            const statusColor = isActive ? '#22c55e' : '#94a3b8';
            const statusBg = isActive ? 'rgba(34, 197, 94, 0.15)' : 'rgba(148, 163, 184, 0.15)';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; flex-direction: column; justify-content: space-between;">
                    <div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                            <span style="font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(d.name)}</span>
                            <span style="background: ${statusBg}; color: ${statusColor}; font-size: 9px; font-weight: 700; padding: 1px 5px; border-radius: 4px;">${escapeHtml(d.status)}</span>
                        </div>
                        <div style="font-size: 9px; color: #38bdf8; font-family: monospace; margin-bottom: 4px;">
                            ${escapeHtml(d.code)} &bull; ${escapeHtml(d.departmentId)}
                        </div>
                        <div style="font-size: 10px; color: #cbd5e1; margin-bottom: 6px; line-height: 1.3;">
                            ${escapeHtml(d.description || 'No description')}
                        </div>
                    </div>
                    <div style="border-top: 1px solid #334155; padding-top: 4px; display: flex; justify-content: space-between; align-items: center; font-size: 9px;">
                        <span style="color: #94a3b8;">${d.teamCount ?? 0} Teams &bull; ${d.queueCount ?? 0} Queues</span>
                        <div>
                            ${isAuditor ? 
                                '<span style="color: #64748b; font-style: italic;">Auditor (Read-Only)</span>' :
                                `<button type="button" class="btn-toggle-dept-status ticket-btn-secondary" data-id="${escapeHtml(d.departmentId)}" data-status="${isActive ? 'INACTIVE' : 'ACTIVE'}" style="font-size: 9px; padding: 1px 6px;">
                                    ${isActive ? 'Deactivate' : 'Activate'}
                                </button>`
                            }
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-toggle-dept-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access.');
                    return;
                }
                const deptId = btn.getAttribute('data-id');
                const targetStatus = btn.getAttribute('data-status');
                const reason = prompt(`Reason for setting status to ${targetStatus}:`);
                if (!reason || !reason.trim()) return;

                try {
                    btn.disabled = true;
                    await agentApi.updateSupportDepartmentStatus(deptId, {
                        status: targetStatus,
                        reason: reason.trim()
                    });
                    await loadSupportDepartments();
                } catch (err) {
                    alert('Operation failed: ' + err.message);
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load departments: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadSupportTeams() {
    const container = document.getElementById('container-admin-teams-list');
    const countBadge = document.getElementById('badge-teams-count');
    const deptFilter = document.getElementById('select-team-dept-filter');
    if (!container) return;

    const selectedDept = deptFilter ? deptFilter.value : '';

    try {
        const teams = await agentApi.getSupportTeams({ department: selectedDept }).catch(() => []);
        if (countBadge) countBadge.textContent = `${teams.length} Teams`;

        if (!teams || teams.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No teams found.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = teams.map(t => {
            const isActive = t.status === 'ACTIVE';
            const statusColor = isActive ? '#22c55e' : '#94a3b8';
            const statusBg = isActive ? 'rgba(34, 197, 94, 0.15)' : 'rgba(148, 163, 184, 0.15)';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; flex-direction: column; justify-content: space-between;">
                    <div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                            <span style="font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(t.name)}</span>
                            <span style="background: ${statusBg}; color: ${statusColor}; font-size: 9px; font-weight: 700; padding: 1px 5px; border-radius: 4px;">${escapeHtml(t.status)}</span>
                        </div>
                        <div style="font-size: 9px; color: #34d399; font-family: monospace; margin-bottom: 4px;">
                            ${escapeHtml(t.teamId)} &bull; Dept: <span style="color: #38bdf8;">${escapeHtml(t.department || 'N/A')}</span>
                        </div>
                        <div style="font-size: 10px; color: #cbd5e1; margin-bottom: 6px; line-height: 1.3;">
                            ${escapeHtml(t.description || 'No description')}
                        </div>
                    </div>
                    <div style="border-top: 1px solid #334155; padding-top: 4px; display: flex; justify-content: space-between; align-items: center; font-size: 9px;">
                        <span style="color: #94a3b8;">${t.activeMemberCount ?? 0} active specialists</span>
                        <div style="display: flex; gap: 4px;">
                            ${isAuditor ? 
                                '<span style="color: #64748b; font-style: italic;">Auditor (Read-Only)</span>' :
                                `<button type="button" class="btn-add-team-member ticket-btn-secondary" data-team-id="${escapeHtml(t.teamId)}" style="font-size: 9px; padding: 1px 5px;">+ Specialist</button>`
                            }
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-add-team-member').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access.');
                    return;
                }
                const teamId = btn.getAttribute('data-team-id');
                const email = prompt('Enter Support Specialist Email:');
                if (!email || !email.trim()) return;
                const role = prompt('Enter Team Role (LEAD, SPECIALIST, MEMBER):', 'MEMBER');

                try {
                    await agentApi.addSupportTeamMember(teamId, {
                        userId: Math.floor(Math.random() * 8000) + 1000,
                        userEmail: email.trim(),
                        teamRole: role ? role.trim().toUpperCase() : 'MEMBER',
                        reason: 'Assigned specialist via workspace'
                    });
                    alert('Specialist added to team successfully.');
                    await loadSupportTeams();
                } catch (err) {
                    alert('Failed to add specialist: ' + err.message);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load teams: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadSupportQueues() {
    const container = document.getElementById('container-admin-queues-list');
    const countBadge = document.getElementById('badge-queues-count');
    if (!container) return;

    try {
        const queues = await agentApi.getSupportQueues({ enabledOnly: false }).catch(() => []);
        if (countBadge) countBadge.textContent = `${queues.length} Queues`;

        if (!queues || queues.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No queues found.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = queues.map(q => {
            const isEnabled = q.enabled;
            const statusColor = isEnabled ? '#22c55e' : '#94a3b8';
            const statusBg = isEnabled ? 'rgba(34, 197, 94, 0.15)' : 'rgba(148, 163, 184, 0.15)';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; flex-direction: column; justify-content: space-between;">
                    <div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                            <span style="font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(q.name)}</span>
                            <span style="background: ${statusBg}; color: ${statusColor}; font-size: 9px; font-weight: 700; padding: 1px 5px; border-radius: 4px;">${isEnabled ? 'ENABLED' : 'DISABLED'}</span>
                        </div>
                        <div style="font-size: 9px; color: #fbbf24; font-family: monospace; margin-bottom: 4px;">
                            ${escapeHtml(q.queueId)} &bull; Role Req: <span style="color: #a78bfa;">${escapeHtml(q.specialistRoleRequirement || 'ANY')}</span>
                        </div>
                        <div style="font-size: 10px; color: #cbd5e1; margin-bottom: 6px; line-height: 1.3;">
                            ${escapeHtml(q.description || 'No description')}
                        </div>
                    </div>
                    <div style="border-top: 1px solid #334155; padding-top: 4px; display: flex; justify-content: space-between; align-items: center; font-size: 9px;">
                        <span style="color: #94a3b8;">${q.memberCount ?? 0} members &bull; ${q.activeTicketCount ?? 0} tickets</span>
                        <div>
                            ${isAuditor ? 
                                '<span style="color: #64748b; font-style: italic;">Auditor (Read-Only)</span>' :
                                `<button type="button" class="btn-toggle-queue-status ticket-btn-secondary" data-id="${escapeHtml(q.queueId)}" data-enabled="${!isEnabled}" style="font-size: 9px; padding: 1px 5px;">
                                    ${isEnabled ? 'Disable' : 'Enable'}
                                </button>`
                            }
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-toggle-queue-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (isQualityAuditor()) {
                    alert('Support Quality Auditors have read-only access.');
                    return;
                }
                const qId = btn.getAttribute('data-id');
                const targetEnabled = btn.getAttribute('data-enabled') === 'true';

                try {
                    btn.disabled = true;
                    await agentApi.updateSupportQueue(qId, { enabled: targetEnabled });
                    await loadSupportQueues();
                } catch (err) {
                    alert('Operation failed: ' + err.message);
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load queues: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Module 53: Support Manager Workspace & Operational Control Dashboard
// =========================================================================

export function setupSupportManagerControls() {
    const tabNavManager = document.getElementById('tab-nav-manager');
    const btnRefresh = document.getElementById('btn-refresh-manager-dashboard');
    const btnToggleThresholds = document.getElementById('btn-toggle-manager-thresholds');
    const btnSaveThresholds = document.getElementById('btn-save-manager-thresholds');
    const selectScope = document.getElementById('select-manager-scope');

    const btnRefreshAttention = document.getElementById('btn-refresh-attention');
    const selectAttentionType = document.getElementById('select-attention-type-filter');
    const selectAttentionPri = document.getElementById('select-attention-priority-filter');

    const btnRefreshTeams = document.getElementById('btn-refresh-manager-teams');
    const selectTeamDept = document.getElementById('select-manager-team-dept-filter');

    const btnRefreshQueues = document.getElementById('btn-refresh-manager-queues');
    const selectQueueDept = document.getElementById('select-manager-queue-dept-filter');

    const btnRefreshActivity = document.getElementById('btn-refresh-manager-activity');

    if (tabNavManager) {
        tabNavManager.addEventListener('click', async () => {
            await Promise.all([
                loadManagerDashboard(),
                loadManagerAttention(),
                loadManagerTeamWorkload(),
                loadManagerQueueBacklogs(),
                loadManagerActivity(),
                loadManagerThresholds()
            ]);
        });
    }

    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            await Promise.all([
                loadManagerDashboard(),
                loadManagerAttention(),
                loadManagerTeamWorkload(),
                loadManagerQueueBacklogs(),
                loadManagerActivity()
            ]);
        });
    }

    if (selectScope) {
        selectScope.addEventListener('change', async () => {
            await Promise.all([
                loadManagerDashboard(),
                loadManagerAttention(),
                loadManagerTeamWorkload(),
                loadManagerQueueBacklogs(),
                loadManagerActivity()
            ]);
        });
    }

    if (btnToggleThresholds) {
        btnToggleThresholds.addEventListener('click', () => {
            const panel = document.getElementById('manager-threshold-panel');
            if (panel) {
                panel.style.display = panel.style.display === 'none' ? 'block' : 'none';
            }
        });
    }

    if (btnSaveThresholds) {
        btnSaveThresholds.addEventListener('click', async () => {
            await saveManagerThresholds();
        });
    }

    if (btnRefreshAttention) {
        btnRefreshAttention.addEventListener('click', loadManagerAttention);
    }
    if (selectAttentionType) {
        selectAttentionType.addEventListener('change', loadManagerAttention);
    }
    if (selectAttentionPri) {
        selectAttentionPri.addEventListener('change', loadManagerAttention);
    }

    if (btnRefreshTeams) {
        btnRefreshTeams.addEventListener('click', loadManagerTeamWorkload);
    }
    if (selectTeamDept) {
        selectTeamDept.addEventListener('change', loadManagerTeamWorkload);
    }

    if (btnRefreshQueues) {
        btnRefreshQueues.addEventListener('click', loadManagerQueueBacklogs);
    }
    if (selectQueueDept) {
        selectQueueDept.addEventListener('change', loadManagerQueueBacklogs);
    }

    if (btnRefreshActivity) {
        btnRefreshActivity.addEventListener('click', loadManagerActivity);
    }
}

export async function loadManagerDashboard() {
    const scopeSelect = document.getElementById('select-manager-scope');
    const companyScope = scopeSelect ? scopeSelect.value : 'GLOBAL';

    const kpiActive = document.getElementById('manager-kpi-active');
    const kpiUnassigned = document.getElementById('manager-kpi-unassigned');
    const kpiBreached = document.getElementById('manager-kpi-breached');
    const kpiApproaching = document.getElementById('manager-kpi-approaching');
    const kpiEscalations = document.getElementById('manager-kpi-escalations');
    const kpiCritical = document.getElementById('manager-kpi-critical');

    try {
        const data = await agentApi.getManagerDashboardSummary({ companyScope }).catch(() => null);
        if (!data) return;

        if (kpiActive) kpiActive.textContent = data.totalActiveTickets ?? 0;
        if (kpiUnassigned) kpiUnassigned.textContent = data.unassignedTickets ?? 0;
        if (kpiBreached) kpiBreached.textContent = data.slaBreachedTickets ?? 0;
        if (kpiApproaching) kpiApproaching.textContent = data.slaApproachingTickets ?? 0;
        if (kpiEscalations) kpiEscalations.textContent = data.activeEscalationsCount ?? 0;
        if (kpiCritical) kpiCritical.textContent = data.criticalPriorityUnresolvedCount ?? 0;
    } catch (err) {
        console.warn('Failed to load manager dashboard summary:', err);
    }
}

export async function loadManagerAttention() {
    const container = document.getElementById('container-manager-attention-list');
    const countBadge = document.getElementById('badge-attention-count');
    const scopeSelect = document.getElementById('select-manager-scope');
    const typeSelect = document.getElementById('select-attention-type-filter');
    const priSelect = document.getElementById('select-attention-priority-filter');

    if (!container) return;

    const companyScope = scopeSelect ? scopeSelect.value : 'GLOBAL';
    const itemType = typeSelect && typeSelect.value ? typeSelect.value : null;
    const priority = priSelect && priSelect.value ? priSelect.value : null;

    try {
        const items = await agentApi.getManagerAttentionItems({ companyScope, itemType, priority }).catch(() => []);
        if (countBadge) countBadge.textContent = `${items.length} Items`;

        if (!items || items.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No urgent attention items pending. All queues healthy.</div>';
            return;
        }

        container.innerHTML = items.map(item => {
            const isBreach = item.itemType === 'SLA_BREACH';
            const isEscalation = item.itemType === 'ACTIVE_ESCALATION';
            const badgeBg = isBreach ? '#991b1b' : (isEscalation ? '#581c87' : '#9a3412');
            const badgeColor = isBreach ? '#fee2e2' : (isEscalation ? '#f3e8ff' : '#ffedd5');

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 12px; display: flex; justify-content: space-between; align-items: center;">
                    <div style="display: flex; gap: 10px; align-items: center;">
                        <span style="background: ${badgeBg}; color: ${badgeColor}; font-size: 9px; font-weight: 700; padding: 2px 6px; border-radius: 4px;">
                            ${escapeHtml(item.itemType || 'ATTENTION')}
                        </span>
                        <div>
                            <div style="font-size: 11px; font-weight: 700; color: #f8fafc;">
                                <a href="javascript:void(0)" class="link-drill-down-ticket" data-ref="${escapeHtml(item.ticketReference)}" style="color: #38bdf8; text-decoration: none;">
                                    ${escapeHtml(item.ticketReference)}
                                </a> &bull; ${escapeHtml(item.ticketSubject || 'No Subject')}
                            </div>
                            <div style="font-size: 10px; color: #94a3b8;">
                                Queue: <strong style="color: #cbd5e1;">${escapeHtml(item.queueName || item.queueId || 'Unassigned')}</strong> &bull;
                                Team: <span style="color: #cbd5e1;">${escapeHtml(item.assignedTeamName || 'None')}</span> &bull;
                                Assignee: <span style="color: #cbd5e1;">${escapeHtml(item.assignedAgentName || item.assignedAgentEmail || 'Unassigned')}</span> &bull;
                                Reason: <em style="color: #fbbf24;">${escapeHtml(item.reason || 'Urgent attention')}</em>
                            </div>
                        </div>
                    </div>
                    <div style="display: flex; gap: 8px; align-items: center;">
                        <span style="font-size: 10px; font-weight: 600; color: ${item.severity === 'CRITICAL' ? '#f87171' : '#fb923c'};">
                            ${escapeHtml(item.severity || 'HIGH')}
                        </span>
                        <button type="button" class="btn-inspect-ticket ticket-btn-secondary" data-ref="${escapeHtml(item.ticketReference)}" style="font-size: 10px; padding: 3px 8px;">
                            Inspect Ticket
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        // Wire drill-down buttons
        container.querySelectorAll('.btn-inspect-ticket, .link-drill-down-ticket').forEach(el => {
            el.addEventListener('click', async (e) => {
                e.preventDefault();
                const ticketRef = el.getAttribute('data-ref');
                if (ticketRef && typeof loadTicketDetail === 'function') {
                    await loadTicketDetail(ticketRef);
                    // switch tab to conversation
                    const tabConv = document.getElementById('tab-nav-conversation');
                    if (tabConv) tabConv.click();
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load attention items: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadManagerTeamWorkload() {
    const container = document.getElementById('container-manager-teams-list');
    const countBadge = document.getElementById('badge-manager-teams-count');
    const deptSelect = document.getElementById('select-manager-team-dept-filter');
    const scopeSelect = document.getElementById('select-manager-scope');

    if (!container) return;

    const companyScope = scopeSelect ? scopeSelect.value : 'GLOBAL';
    const departmentId = deptSelect && deptSelect.value ? deptSelect.value : null;

    try {
        const teams = await agentApi.getManagerTeamsOverview({ companyScope, departmentId }).catch(() => []);
        if (countBadge) countBadge.textContent = `${teams.length} Teams`;

        if (!teams || teams.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No teams registered.</div>';
            return;
        }

        container.innerHTML = teams.map(t => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; flex-direction: column; justify-content: space-between;">
                <div>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <span style="font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(t.teamName)}</span>
                        <span style="background: rgba(52, 211, 153, 0.15); color: #34d399; font-size: 9px; font-weight: 700; padding: 1px 5px; border-radius: 4px;">
                            ${escapeHtml(t.status || 'ACTIVE')}
                        </span>
                    </div>
                    <div style="font-size: 9px; color: #94a3b8; font-family: monospace; margin-bottom: 4px;">
                        ${escapeHtml(t.teamId)} &bull; Dept: <strong style="color: #38bdf8;">${escapeHtml(t.departmentName || t.departmentId || 'General')}</strong>
                    </div>
                </div>
                <div style="border-top: 1px solid #334155; padding-top: 4px; display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; font-size: 9px; text-align: center;">
                    <div>
                        <div style="color: #94a3b8;">Members</div>
                        <div style="font-weight: 700; color: #f8fafc;">${t.activeMemberCount ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">Active Load</div>
                        <div style="font-weight: 700; color: #38bdf8;">${t.assignedActiveTickets ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">Breaches</div>
                        <div style="font-weight: 700; color: ${t.assignedBreachedTickets > 0 ? '#f87171' : '#34d399'};">${t.assignedBreachedTickets ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">High Priority</div>
                        <div style="font-weight: 700; color: #fb923c;">${t.assignedHighPriorityTickets ?? 0}</div>
                    </div>
                </div>
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load team workloads: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadManagerQueueBacklogs() {
    const container = document.getElementById('container-manager-queues-list');
    const countBadge = document.getElementById('badge-manager-queues-count');
    const deptSelect = document.getElementById('select-manager-queue-dept-filter');
    const scopeSelect = document.getElementById('select-manager-scope');

    if (!container) return;

    const companyScope = scopeSelect ? scopeSelect.value : 'GLOBAL';
    const departmentId = deptSelect && deptSelect.value ? deptSelect.value : null;

    try {
        const queues = await agentApi.getManagerQueuesOverview({ companyScope, departmentId }).catch(() => []);
        if (countBadge) countBadge.textContent = `${queues.length} Queues`;

        if (!queues || queues.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No queues registered.</div>';
            return;
        }

        container.innerHTML = queues.map(q => `
            <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; flex-direction: column; justify-content: space-between;">
                <div>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <span style="font-size: 11px; font-weight: 700; color: #f8fafc;">${escapeHtml(q.queueName)}</span>
                        <span style="background: ${q.enabled ? 'rgba(34, 197, 94, 0.15)' : 'rgba(148, 163, 184, 0.15)'}; color: ${q.enabled ? '#22c55e' : '#94a3b8'}; font-size: 9px; font-weight: 700; padding: 1px 5px; border-radius: 4px;">
                            ${q.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                    </div>
                    <div style="font-size: 9px; color: #fbbf24; font-family: monospace; margin-bottom: 4px;">
                        ${escapeHtml(q.queueId)} &bull; Dept: <strong style="color: #38bdf8;">${escapeHtml(q.departmentName || 'General')}</strong>
                    </div>
                </div>
                <div style="border-top: 1px solid #334155; padding-top: 4px; display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; font-size: 9px; text-align: center;">
                    <div>
                        <div style="color: #94a3b8;">Backlog</div>
                        <div style="font-weight: 700; color: #38bdf8;">${q.backlogCount ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">Unassigned</div>
                        <div style="font-weight: 700; color: ${q.unassignedCount > 0 ? '#fbbf24' : '#34d399'};">${q.unassignedCount ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">Breached</div>
                        <div style="font-weight: 700; color: ${q.breachedCount > 0 ? '#f87171' : '#34d399'};">${q.breachedCount ?? 0}</div>
                    </div>
                    <div>
                        <div style="color: #94a3b8;">Role Req</div>
                        <div style="font-weight: 700; color: #a78bfa;">${escapeHtml(q.specialistRoleRequirement || 'ANY')}</div>
                    </div>
                </div>
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 6px; grid-column: span 2;">Failed to load queue backlogs: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadManagerActivity() {
    const container = document.getElementById('container-manager-activity-list');
    const scopeSelect = document.getElementById('select-manager-scope');

    if (!container) return;

    const companyScope = scopeSelect ? scopeSelect.value : 'GLOBAL';

    try {
        const events = await agentApi.getManagerActivity({ companyScope, limit: 15 }).catch(() => []);

        if (!events || events.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No recent operational events recorded.</div>';
            return;
        }

        container.innerHTML = events.map(e => {
            const isCrit = e.severity === 'CRITICAL';
            const isWarn = e.severity === 'WARNING';
            const color = isCrit ? '#f87171' : (isWarn ? '#fbbf24' : '#38bdf8');
            const dateStr = e.timestamp ? new Date(e.timestamp).toLocaleTimeString() : '';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 4px; padding: 6px 10px; display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                    <div>
                        <span style="font-weight: 700; color: ${color};">${escapeHtml(e.eventType || 'EVENT')}</span> &bull;
                        <span style="color: #f8fafc;">${escapeHtml(e.summary || '')}</span>
                        ${e.details ? `<span style="color: #94a3b8;"> (${escapeHtml(e.details)})</span>` : ''}
                    </div>
                    <div style="color: #64748b; font-family: monospace; white-space: nowrap; margin-left: 8px;">
                        ${escapeHtml(dateStr)} &bull; ${escapeHtml(e.actorEmail || 'system')}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load activity feed: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadManagerThresholds() {
    const inputUnassigned = document.getElementById('input-threshold-unassigned');
    const inputBreachPct = document.getElementById('input-threshold-breach-pct');
    const inputBacklog = document.getElementById('input-threshold-backlog');

    try {
        const t = await agentApi.getManagerThresholds({ scopeType: 'GLOBAL', scopeId: 'GLOBAL' }).catch(() => null);
        if (!t) return;

        if (inputUnassigned) inputUnassigned.value = t.maxUnassignedMinutes || 30;
        if (inputBreachPct) inputBreachPct.value = t.breachWarningPercentage || 75;
        if (inputBacklog) inputBacklog.value = t.backlogWarningThreshold || 25;
    } catch (err) {
        console.warn('Failed to load manager thresholds:', err);
    }
}

export async function saveManagerThresholds() {
    const feedback = document.getElementById('manager-threshold-feedback');
    const btnSave = document.getElementById('btn-save-manager-thresholds');

    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const unassigned = parseInt(document.getElementById('input-threshold-unassigned')?.value, 10);
    const breachPct = parseInt(document.getElementById('input-threshold-breach-pct')?.value, 10);
    const backlog = parseInt(document.getElementById('input-threshold-backlog')?.value, 10);

    try {
        if (btnSave) btnSave.disabled = true;
        await agentApi.updateManagerThresholds({
            maxUnassignedMinutes: unassigned || 30,
            breachWarningPercentage: breachPct || 75,
            backlogWarningThreshold: backlog || 25,
            criticalResolutionMinutes: 120
        }, { scopeType: 'GLOBAL', scopeId: 'GLOBAL' });

        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.color = '#34d399';
            feedback.textContent = 'Thresholds updated successfully.';
            setTimeout(() => { feedback.style.display = 'none'; }, 3000);
        }
        await loadManagerDashboard();
    } catch (err) {
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.color = '#ef4444';
            feedback.textContent = 'Failed to save thresholds: ' + err.message;
        }
    } finally {
        if (btnSave) btnSave.disabled = false;
    }
}

// =========================================================================
// Module 54: Workload Balancing, Skill-Based Routing & Capacity Planning
// =========================================================================

export function setupCapacityRoutingControls() {
    const tabNavCapacity = document.getElementById('tab-nav-capacity');
    const btnRefreshDashboard = document.getElementById('btn-refresh-capacity-dashboard');
    const btnRefreshAgentCap = document.getElementById('btn-refresh-agent-capacity');
    const inputSearchAgent = document.getElementById('input-agent-capacity-search');
    const chkOverloadedOnly = document.getElementById('chk-overloaded-only');
    const btnRefreshTeamCap = document.getElementById('btn-refresh-team-capacity');
    const btnRefreshQueueCap = document.getElementById('btn-refresh-queue-capacity');
    const btnRefreshPolicies = document.getElementById('btn-refresh-routing-policies');
    const btnCreatePolicy = document.getElementById('btn-create-routing-policy');
    const btnRunPreview = document.getElementById('btn-run-routing-preview');
    const btnConfirmRoute = document.getElementById('btn-confirm-execute-route');
    const btnRefreshDecisions = document.getElementById('btn-refresh-routing-decisions');

    if (tabNavCapacity) {
        tabNavCapacity.addEventListener('click', async () => {
            await Promise.all([
                loadCapacityOverview(),
                loadAgentCapacities(),
                loadTeamCapacities(),
                loadQueueCapacities(),
                loadRoutingPolicies(),
                loadRoutingDecisions()
            ]);
        });
    }

    if (btnRefreshDashboard) {
        btnRefreshDashboard.addEventListener('click', async () => {
            await Promise.all([
                loadCapacityOverview(),
                loadAgentCapacities(),
                loadTeamCapacities(),
                loadQueueCapacities()
            ]);
        });
    }

    if (btnRefreshAgentCap) {
        btnRefreshAgentCap.addEventListener('click', () => loadAgentCapacities());
    }

    if (inputSearchAgent) {
        let debounceTimer;
        inputSearchAgent.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadAgentCapacities(), 250);
        });
    }

    if (chkOverloadedOnly) {
        chkOverloadedOnly.addEventListener('change', () => loadAgentCapacities());
    }

    if (btnRefreshTeamCap) {
        btnRefreshTeamCap.addEventListener('click', () => loadTeamCapacities());
    }

    if (btnRefreshQueueCap) {
        btnRefreshQueueCap.addEventListener('click', () => loadQueueCapacities());
    }

    if (btnRefreshPolicies) {
        btnRefreshPolicies.addEventListener('click', () => loadRoutingPolicies());
    }

    if (btnCreatePolicy) {
        btnCreatePolicy.addEventListener('click', () => promptCreateRoutingPolicy());
    }

    if (btnRunPreview) {
        btnRunPreview.addEventListener('click', () => runRoutingPreview());
    }

    if (btnConfirmRoute) {
        btnConfirmRoute.addEventListener('click', () => executeTicketRoutingAction());
    }

    if (btnRefreshDecisions) {
        btnRefreshDecisions.addEventListener('click', () => loadRoutingDecisions());
    }
}

let lastRoutingPreview = null;

export async function loadCapacityOverview() {
    try {
        const summary = await agentApi.getCapacityOverview();
        if (!summary) return;

        const elAgents = document.getElementById('capacity-kpi-total-agents');
        const elAvail = document.getElementById('capacity-kpi-available');
        const elTotalCap = document.getElementById('capacity-kpi-total-cap');
        const elActiveLoad = document.getElementById('capacity-kpi-active-load');
        const elUtil = document.getElementById('capacity-kpi-utilization');
        const elOverloaded = document.getElementById('capacity-kpi-overloaded');
        const elShortages = document.getElementById('capacity-kpi-shortages');
        const badgeStatus = document.getElementById('badge-capacity-status');

        if (elAgents) elAgents.textContent = summary.totalSpecialists || 0;
        if (elAvail) elAvail.textContent = summary.availableSpecialists || 0;
        if (elTotalCap) elTotalCap.textContent = summary.totalCapacity || 0;
        if (elActiveLoad) elActiveLoad.textContent = summary.activeWorkload || 0;
        if (elUtil) {
            const util = summary.overallUtilizationPercentage || 0;
            elUtil.textContent = `${util.toFixed(1)}%`;
            elUtil.style.color = util > 85 ? '#f87171' : (util > 70 ? '#fbbf24' : '#a78bfa');
        }
        if (elOverloaded) elOverloaded.textContent = summary.overloadedSpecialistsCount || 0;
        if (elShortages) elShortages.textContent = summary.capacityShortageQueuesCount || 0;

        if (badgeStatus) {
            const status = summary.capacityStatus || 'BALANCED';
            badgeStatus.textContent = status;
            if (status === 'CRITICAL' || status === 'OVERLOADED') {
                badgeStatus.style.background = '#7f1d1d';
                badgeStatus.style.color = '#fca5a5';
            } else if (status === 'ELEVATED' || status === 'WARNING') {
                badgeStatus.style.background = '#78350f';
                badgeStatus.style.color = '#fde68a';
            } else {
                badgeStatus.style.background = '#065f46';
                badgeStatus.style.color = '#6ee7b7';
            }
        }
    } catch (err) {
        console.warn('Failed to load capacity overview:', err);
    }
}

export async function loadAgentCapacities() {
    const container = document.getElementById('container-agent-capacity-table');
    const countBadge = document.getElementById('badge-agent-capacity-count');
    const searchInput = document.getElementById('input-agent-capacity-search');
    const chkOverloaded = document.getElementById('chk-overloaded-only');

    if (!container) return;

    try {
        const query = searchInput ? searchInput.value.trim().toLowerCase() : '';
        const overloadedOnly = chkOverloaded ? chkOverloaded.checked : false;

        const agents = await agentApi.getAgentCapacities();
        let filtered = Array.isArray(agents) ? agents : [];

        if (query) {
            filtered = filtered.filter(a =>
                (a.email && a.email.toLowerCase().includes(query)) ||
                (a.teamName && a.teamName.toLowerCase().includes(query)) ||
                (a.skills && a.skills.some(s => s.toLowerCase().includes(query)))
            );
        }

        if (overloadedOnly) {
            filtered = filtered.filter(a => a.overloaded);
        }

        if (countBadge) {
            countBadge.textContent = `${filtered.length} Specialists`;
        }

        if (filtered.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No specialists match current capacity filters.</div>';
            return;
        }

        container.innerHTML = `
            <table style="width: 100%; border-collapse: collapse; font-size: 11px;">
                <thead>
                    <tr style="border-bottom: 1px solid #334155; color: #94a3b8; text-align: left;">
                        <th style="padding: 6px 8px;">Specialist</th>
                        <th style="padding: 6px 8px;">Status</th>
                        <th style="padding: 6px 8px;">Team</th>
                        <th style="padding: 6px 8px;">Workload / Cap</th>
                        <th style="padding: 6px 8px;">Utilization</th>
                        <th style="padding: 6px 8px;">Verified Skills</th>
                    </tr>
                </thead>
                <tbody>
                    ${filtered.map(a => {
                        const isAvail = a.availabilityStatus === 'ONLINE' || a.availabilityStatus === 'AVAILABLE';
                        const statusColor = isAvail ? '#34d399' : (a.availabilityStatus === 'BUSY' ? '#fbbf24' : '#94a3b8');
                        const utilColor = a.overloaded ? '#ef4444' : (a.utilizationPercentage > 75 ? '#f59e0b' : '#38bdf8');
                        const skillsHtml = (a.skills || []).map(s => 
                            `<span style="background: #334155; color: #cbd5e1; font-size: 9px; padding: 1px 4px; border-radius: 3px; margin-right: 2px;">${escapeHtml(s)}</span>`
                        ).join('');

                        return `
                            <tr style="border-bottom: 1px solid #1e293b; ${a.overloaded ? 'background: rgba(239, 68, 68, 0.08);' : ''}">
                                <td style="padding: 6px 8px; font-weight: 500; color: #f8fafc;">
                                    ${escapeHtml(a.email || 'Agent')}
                                    ${a.overloaded ? '<span style="color: #ef4444; font-weight: 700; margin-left: 4px;">⚠️ OVERLOADED</span>' : ''}
                                </td>
                                <td style="padding: 6px 8px;">
                                    <span style="color: ${statusColor}; font-weight: 600;">●</span> ${escapeHtml(a.availabilityStatus || 'OFFLINE')}
                                </td>
                                <td style="padding: 6px 8px; color: #cbd5e1;">${escapeHtml(a.teamName || 'Unassigned')}</td>
                                <td style="padding: 6px 8px; font-family: monospace; color: #e2e8f0;">
                                    ${a.activeWorkload} / ${a.maxCapacity}
                                </td>
                                <td style="padding: 6px 8px;">
                                    <div style="display: flex; align-items: center; gap: 6px;">
                                        <div style="background: #334155; border-radius: 9999px; height: 6px; width: 60px; overflow: hidden;">
                                            <div style="background: ${utilColor}; height: 100%; width: ${Math.min(100, a.utilizationPercentage || 0)}%;"></div>
                                        </div>
                                        <span style="font-size: 10px; font-weight: 600; color: ${utilColor};">${(a.utilizationPercentage || 0).toFixed(0)}%</span>
                                    </div>
                                </td>
                                <td style="padding: 6px 8px;">${skillsHtml || '<span style="color: #64748b;">None</span>'}</td>
                            </tr>
                        `;
                    }).join('')}
                </tbody>
            </table>
        `;
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load specialist capacities: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTeamCapacities() {
    const container = document.getElementById('container-team-capacity-grid');
    if (!container) return;

    try {
        const teams = await agentApi.getTeamCapacities();
        if (!teams || teams.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No support teams configured.</div>';
            return;
        }

        container.innerHTML = teams.map(t => {
            const util = t.utilizationPercentage || 0;
            const barColor = util > 85 ? '#ef4444' : (util > 70 ? '#fbbf24' : '#34d399');
            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <span style="font-weight: 600; font-size: 11px; color: #f8fafc;">${escapeHtml(t.teamName)}</span>
                        <span style="font-size: 10px; color: #94a3b8;">${t.availableSpecialists}/${t.totalSpecialists} Active Specialists</span>
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 10px; color: #cbd5e1; margin-bottom: 4px;">
                        <span>Workload: <strong style="color: #38bdf8;">${t.activeWorkload}</strong> / Cap: ${t.totalCapacity}</span>
                        <span style="font-weight: 700; color: ${barColor};">${util.toFixed(1)}%</span>
                    </div>
                    <div style="background: #334155; border-radius: 9999px; height: 5px; width: 100%; overflow: hidden;">
                        <div style="background: ${barColor}; height: 100%; width: ${Math.min(100, util)}%;"></div>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load team capacities: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadQueueCapacities() {
    const container = document.getElementById('container-queue-capacity-grid');
    if (!container) return;

    try {
        const queues = await agentApi.getQueueCapacities();
        if (!queues || queues.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No specialist queues configured.</div>';
            return;
        }

        container.innerHTML = queues.map(q => {
            const hasShortage = q.capacityShortage;
            return `
                <div style="background: #1e293b; border: 1px solid ${hasShortage ? '#ef4444' : '#334155'}; border-radius: 6px; padding: 8px 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-weight: 600; font-size: 11px; color: #f8fafc;">${escapeHtml(q.queueName)}</span>
                            <span style="font-size: 9px; padding: 1px 4px; border-radius: 3px; background: #334155; color: #cbd5e1;">${escapeHtml(q.queuePriority || 'NORMAL')}</span>
                        </div>
                        ${hasShortage ? '<span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #7f1d1d; color: #fca5a5; font-weight: 700;">CAPACITY SHORTAGE</span>' : ''}
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 10px; color: #cbd5e1;">
                        <span>Backlog: <strong style="color: ${hasShortage ? '#ef4444' : '#fbbf24'};">${q.unassignedBacklog} tickets</strong></span>
                        <span>Assigned Specialists: <strong>${q.assignedSpecialistsCount}</strong> (${q.availableSpecialistsCount} available)</span>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load queue capacities: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadRoutingPolicies() {
    const container = document.getElementById('container-routing-policies-list');
    const badgeCount = document.getElementById('badge-routing-policies-count');
    const skillContainer = document.getElementById('container-skill-coverage-list');

    if (container) {
        try {
            const policies = await agentApi.getRoutingPolicies();
            const list = Array.isArray(policies) ? policies : [];

            if (badgeCount) badgeCount.textContent = `${list.length} Policies`;

            if (list.length === 0) {
                container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; grid-column: span 2; padding: 8px;">No routing policies configured.</div>';
            } else {
                const isAuditor = isQualityAuditor();
                container.innerHTML = list.map(p => {
                    return `
                        <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; justify-content: space-between;">
                            <div>
                                <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 4px;">
                                    <span style="font-weight: 700; font-size: 11px; color: #c084fc;">${escapeHtml(p.policyCode)}</span>
                                    <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; font-weight: 600; background: ${p.active ? '#065f46' : '#374151'}; color: ${p.active ? '#6ee7b7' : '#9ca3af'};">
                                        ${p.active ? 'ACTIVE' : 'INACTIVE'}
                                    </span>
                                </div>
                                <div style="font-size: 11px; color: #f8fafc; font-weight: 500; margin-bottom: 2px;">${escapeHtml(p.policyName)}</div>
                                <div style="font-size: 10px; color: #94a3b8; margin-bottom: 6px;">${escapeHtml(p.description || '')}</div>
                            </div>
                            <div style="display: flex; justify-content: space-between; align-items: center; border-top: 1px solid #334155; padding-top: 6px; font-size: 10px;">
                                <span style="color: #38bdf8;">Algorithm: ${escapeHtml(p.routingAlgorithm)}</span>
                                <button type="button" class="btn-toggle-policy-status ticket-btn-secondary" data-policy-id="${p.id}" data-policy-active="${p.active}" style="font-size: 10px; padding: 1px 6px;" ${isAuditor ? 'disabled title="Auditor Zero-Mutation Guard enforced"' : ''}>
                                    ${p.active ? 'Deactivate' : 'Activate'}
                                </button>
                            </div>
                        </div>
                    `;
                }).join('');

                container.querySelectorAll('.btn-toggle-policy-status').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        if (isQualityAuditor()) {
                            alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
                            return;
                        }
                        const id = btn.getAttribute('data-policy-id');
                        const currentlyActive = btn.getAttribute('data-policy-active') === 'true';
                        try {
                            btn.disabled = true;
                            await agentApi.updateRoutingPolicyStatus(id, !currentlyActive);
                            await loadRoutingPolicies();
                        } catch (err) {
                            alert('Failed to update policy status: ' + err.message);
                        } finally {
                            btn.disabled = false;
                        }
                    });
                });
            }
        } catch (err) {
            container.innerHTML = `<div style="color: #ef4444; font-size: 11px; grid-column: span 2; padding: 8px;">Failed to load routing policies: ${escapeHtml(err.message)}</div>`;
        }
    }

    if (skillContainer) {
        try {
            const coverage = await agentApi.getSkillCoverage();
            const skills = coverage?.skills || [];
            if (skills.length === 0) {
                skillContainer.innerHTML = '<div style="color: #64748b; font-size: 10px;">No skills registered in system.</div>';
            } else {
                skillContainer.innerHTML = skills.map(s => {
                    const hasSpecialists = (s.specialistCount || 0) > 0;
                    return `
                        <span style="background: ${hasSpecialists ? '#1e293b' : 'rgba(239, 68, 68, 0.15)'}; border: 1px solid ${hasSpecialists ? '#334155' : '#ef4444'}; color: #e2e8f0; font-size: 10px; padding: 2px 6px; border-radius: 4px; display: inline-flex; align-items: center; gap: 4px;">
                            <strong>${escapeHtml(s.skillName || s.skillCode)}</strong>
                            <span style="background: ${hasSpecialists ? '#0284c7' : '#ef4444'}; color: #fff; font-size: 8px; font-weight: 700; padding: 0 4px; border-radius: 9999px;">
                                ${s.specialistCount || 0}
                            </span>
                        </span>
                    `;
                }).join('');
            }
        } catch (err) {
            skillContainer.innerHTML = `<div style="color: #ef4444; font-size: 10px;">Failed to load skill coverage: ${escapeHtml(err.message)}</div>`;
        }
    }
}

export async function promptCreateRoutingPolicy() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const code = prompt('Enter Policy Code (e.g., POL-BILLING-CUSTOM):');
    if (!code) return;
    const name = prompt('Enter Policy Name (e.g., Billing & Invoicing Specialist Policy):');
    if (!name) return;

    try {
        await agentApi.createRoutingPolicy({
            policyCode: code.trim(),
            policyName: name.trim(),
            description: 'Custom specialist routing policy created from workspace',
            routingAlgorithm: 'WEIGHTED_MULTI_CRITERIA',
            targetCategory: 'BILLING',
            active: true
        });
        await loadRoutingPolicies();
    } catch (err) {
        alert('Failed to create routing policy: ' + err.message);
    }
}

export async function runRoutingPreview() {
    const inputRef = document.getElementById('input-preview-ticket-ref');
    const container = document.getElementById('container-routing-preview-results');
    const btnExecute = document.getElementById('btn-confirm-execute-route');

    const ref = (inputRef?.value.trim()) || activeReference;
    if (!ref) {
        if (container) container.innerHTML = '<div style="color: #fbbf24; font-size: 11px; text-align: center; padding: 12px;">Please enter or select a ticket reference to preview routing.</div>';
        return;
    }

    if (container) {
        container.innerHTML = '<div style="color: #38bdf8; font-size: 11px; text-align: center; padding: 12px;">Evaluating candidate specialists and calculating scores...</div>';
    }

    try {
        const preview = await agentApi.previewTicketRouting({ ticketReference: ref });
        lastRoutingPreview = preview;

        if (!container) return;

        if (!preview || preview.routingOutcome === 'NO_QUALIFIED_AGENT') {
            container.innerHTML = `
                <div style="color: #ef4444; font-size: 11px; padding: 8px;">
                    <strong>Routing Outcome: NO_QUALIFIED_AGENT</strong><br/>
                    ${escapeHtml(preview?.evaluationRationale || 'No eligible specialist matched the required skills and availability criteria.')}
                </div>
            `;
            if (btnExecute) btnExecute.style.display = 'none';
            return;
        }

        const win = preview.winningCandidate;
        container.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 8px;">
                <div style="display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #334155; padding-bottom: 6px;">
                    <div>
                        <span style="font-size: 10px; color: #94a3b8; text-transform: uppercase;">Selected Policy:</span>
                        <strong style="color: #c084fc; font-size: 11px; margin-left: 4px;">${escapeHtml(preview.policyCode || 'CANONICAL')}</strong>
                        <span style="color: #64748b; font-size: 10px; margin-left: 6px;">(${escapeHtml(preview.routingAlgorithm)})</span>
                    </div>
                    <span style="font-size: 10px; padding: 1px 6px; border-radius: 3px; background: #065f46; color: #6ee7b7; font-weight: 600;">
                        ${escapeHtml(preview.routingOutcome)}
                    </span>
                </div>
                ${win ? `
                    <div style="background: rgba(14, 165, 233, 0.1); border: 1px solid #0284c7; border-radius: 6px; padding: 8px 10px;">
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                            <span style="font-size: 11px; font-weight: 700; color: #38bdf8;">🥇 Top Match: ${escapeHtml(win.agentEmail || 'Specialist')}</span>
                            <span style="font-size: 11px; font-weight: 700; color: #34d399;">Composite Score: ${(win.compositeScore || 0).toFixed(1)}</span>
                        </div>
                        <div style="display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; font-size: 10px; color: #cbd5e1; margin-bottom: 4px;">
                            <div>Skill: <strong style="color: #e2e8f0;">${(win.skillMatchScore || 0).toFixed(1)}</strong></div>
                            <div>Capacity: <strong style="color: #e2e8f0;">${(win.capacityScore || 0).toFixed(1)}</strong></div>
                            <div>Avail: <strong style="color: #e2e8f0;">${(win.availabilityScore || 0).toFixed(1)}</strong></div>
                            <div>Load: <strong style="color: #e2e8f0;">${win.activeWorkload}/${win.maxCapacity}</strong></div>
                        </div>
                        <div style="font-size: 10px; color: #94a3b8; font-style: italic;">${escapeHtml(win.rationale || '')}</div>
                    </div>
                ` : ''}
                <div style="font-size: 10px; color: #94a3b8;">
                    <strong>Decision Rationale:</strong> ${escapeHtml(preview.evaluationRationale || '')}
                </div>
                <div style="font-size: 9px; color: #64748b; font-family: monospace;">
                    Evaluated ${preview.evaluatedCandidatesCount || 0} candidate specialists (Preview Mode: Non-mutating)
                </div>
            </div>
        `;

        if (btnExecute) {
            btnExecute.style.display = win ? 'inline-block' : 'none';
            btnExecute.setAttribute('data-ticket-ref', ref);
            btnExecute.setAttribute('data-agent-id', win?.agentId || '');
            btnExecute.setAttribute('data-policy-code', preview.policyCode || '');
        }
    } catch (err) {
        if (container) container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Preview failed: ${escapeHtml(err.message)}</div>`;
        if (btnExecute) btnExecute.style.display = 'none';
    }
}

export async function executeTicketRoutingAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const btnExecute = document.getElementById('btn-confirm-execute-route');
    const container = document.getElementById('container-routing-preview-results');
    const ticketRef = btnExecute?.getAttribute('data-ticket-ref');
    const policyCode = btnExecute?.getAttribute('data-policy-code');
    const agentId = btnExecute?.getAttribute('data-agent-id');

    if (!ticketRef) {
        alert('No ticket reference available for routing.');
        return;
    }

    try {
        if (btnExecute) btnExecute.disabled = true;
        const result = await agentApi.executeTicketRouting(ticketRef, { policyCode, assigneeAgentId: agentId });
        if (container) {
            container.innerHTML = `
                <div style="background: rgba(16, 185, 129, 0.1); border: 1px solid #10b981; border-radius: 6px; padding: 10px; color: #f8fafc; font-size: 11px;">
                    <div style="font-weight: 700; color: #34d399; margin-bottom: 4px;">✅ Ticket Routed Successfully!</div>
                    <div>Reference: <strong>${escapeHtml(result.ticketReference)}</strong></div>
                    <div>Assigned Specialist: <strong>${escapeHtml(result.assignedAgentEmail || result.assignedAgentId)}</strong></div>
                    <div style="font-size: 10px; color: #94a3b8; margin-top: 4px;">${escapeHtml(result.summary || '')}</div>
                </div>
            `;
        }
        if (btnExecute) btnExecute.style.display = 'none';

        // Refresh live views
        await Promise.all([
            loadCapacityOverview(),
            loadAgentCapacities(),
            loadQueueCapacities(),
            loadRoutingDecisions()
        ]);
    } catch (err) {
        alert('Failed to execute ticket routing: ' + err.message);
    } finally {
        if (btnExecute) btnExecute.disabled = false;
    }
}

export async function loadRoutingDecisions() {
    const container = document.getElementById('container-routing-decisions-history');
    if (!container) return;

    try {
        const decisions = await agentApi.getRoutingDecisions({ limit: 15 });
        const list = Array.isArray(decisions) ? decisions : [];

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 8px;">No routing decisions recorded.</div>';
            return;
        }

        container.innerHTML = list.map(d => {
            const timeStr = d.createdAt ? new Date(d.createdAt).toLocaleTimeString() : '';
            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 4px; padding: 6px 10px; display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                    <div>
                        <strong style="color: #38bdf8;">${escapeHtml(d.ticketReference)}</strong> &bull;
                        <span style="color: #f8fafc;">Assigned to: ${escapeHtml(d.assignedAgentEmail || 'Agent')}</span> &bull;
                        <span style="color: #c084fc;">${escapeHtml(d.policyCode)}</span> &bull;
                        <span style="color: #34d399;">${escapeHtml(d.routingOutcome)}</span>
                        ${d.decisionRationale ? `<div style="color: #94a3b8; font-size: 9px; margin-top: 2px;">${escapeHtml(d.decisionRationale)}</div>` : ''}
                    </div>
                    <div style="color: #64748b; font-family: monospace; white-space: nowrap; margin-left: 8px;">
                        ${escapeHtml(timeStr)}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load routing decision history: ${escapeHtml(err.message)}</div>`;
    }
}

// =========================================================================
// Module 55: Workflow Configuration, Configuration Versioning & Administrative Audit
// =========================================================================

let activeWorkflowConfigId = null;
let activeWorkflowDraftRevision = 1;

export function setupWorkflowConfigurationControls() {
    const tabNavWorkflow = document.getElementById('tab-nav-workflow-config');
    const btnRefreshOverview = document.getElementById('btn-refresh-workflow-overview');
    const btnRefreshConfigs = document.getElementById('btn-refresh-workflow-configs');
    const btnCreateConfig = document.getElementById('btn-create-workflow-config');
    const inputSearch = document.getElementById('input-search-workflow-config');
    const selectType = document.getElementById('select-filter-workflow-type');

    const btnSaveDraft = document.getElementById('btn-save-workflow-draft');
    const btnValidateDraft = document.getElementById('btn-validate-workflow-draft');
    const btnPublishVersion = document.getElementById('btn-publish-workflow-version');

    const btnRefreshVersions = document.getElementById('btn-refresh-workflow-versions');
    const btnRefreshAudit = document.getElementById('btn-refresh-workflow-audit');
    const inputAuditActor = document.getElementById('input-filter-audit-actor');
    const selectAuditAction = document.getElementById('select-filter-audit-action');

    if (tabNavWorkflow) {
        tabNavWorkflow.addEventListener('click', async () => {
            await Promise.all([
                loadWorkflowOverview(),
                loadWorkflowConfigurations(),
                loadWorkflowAuditLogs()
            ]);
        });
    }

    if (btnRefreshOverview) {
        btnRefreshOverview.addEventListener('click', () => loadWorkflowOverview());
    }

    if (btnRefreshConfigs) {
        btnRefreshConfigs.addEventListener('click', () => loadWorkflowConfigurations());
    }

    if (btnCreateConfig) {
        btnCreateConfig.addEventListener('click', () => promptCreateWorkflowConfig());
    }

    if (inputSearch) {
        let debounceTimer;
        inputSearch.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadWorkflowConfigurations(), 250);
        });
    }

    if (selectType) {
        selectType.addEventListener('change', () => loadWorkflowConfigurations());
    }

    if (btnSaveDraft) {
        btnSaveDraft.addEventListener('click', () => saveWorkflowDraftAction());
    }

    if (btnValidateDraft) {
        btnValidateDraft.addEventListener('click', () => validateWorkflowDraftAction());
    }

    if (btnPublishVersion) {
        btnPublishVersion.addEventListener('click', () => publishWorkflowVersionAction());
    }

    if (btnRefreshVersions) {
        btnRefreshVersions.addEventListener('click', () => {
            if (activeWorkflowConfigId) {
                loadWorkflowVersions(activeWorkflowConfigId);
            }
        });
    }

    if (btnRefreshAudit) {
        btnRefreshAudit.addEventListener('click', () => loadWorkflowAuditLogs());
    }

    if (inputAuditActor) {
        let debounceTimer;
        inputAuditActor.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadWorkflowAuditLogs(), 250);
        });
    }

    if (selectAuditAction) {
        selectAuditAction.addEventListener('change', () => loadWorkflowAuditLogs());
    }
}

export async function loadWorkflowOverview() {
    try {
        const overview = await agentApi.getWorkflowConfigurationsOverview();
        if (!overview) return;

        const elConfigs = document.getElementById('workflow-kpi-total-configs');
        const elPublished = document.getElementById('workflow-kpi-published');
        const elDrafts = document.getElementById('workflow-kpi-drafts');
        const elValidated = document.getElementById('workflow-kpi-validated');
        const elVersions = document.getElementById('workflow-kpi-versions');
        const elAudits = document.getElementById('workflow-kpi-audits');

        if (elConfigs) elConfigs.textContent = overview.totalConfigurations || 0;
        if (elPublished) elPublished.textContent = overview.publishedConfigurations || 0;
        if (elDrafts) elDrafts.textContent = overview.draftConfigurations || 0;
        if (elValidated) elValidated.textContent = overview.validatedConfigurations || 0;
        if (elVersions) elVersions.textContent = overview.totalVersions || 0;
        if (elAudits) elAudits.textContent = overview.totalAuditEventsRecorded || 0;
    } catch (err) {
        console.warn('Failed to load workflow configurations overview:', err);
    }
}

export async function loadWorkflowConfigurations() {
    const container = document.getElementById('container-workflow-configurations');
    const inputSearch = document.getElementById('input-search-workflow-config');
    const selectType = document.getElementById('select-filter-workflow-type');

    if (!container) return;

    try {
        const query = inputSearch ? inputSearch.value.trim().toLowerCase() : '';
        const selectedType = selectType ? selectType.value : '';

        const configs = await agentApi.getWorkflowConfigurations({ configType: selectedType });
        let list = Array.isArray(configs) ? configs : [];

        if (query) {
            list = list.filter(c =>
                (c.configId && c.configId.toLowerCase().includes(query)) ||
                (c.name && c.name.toLowerCase().includes(query)) ||
                (c.configType && c.configType.toLowerCase().includes(query))
            );
        }

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No workflow configurations found.</div>';
            return;
        }

        container.innerHTML = list.map(c => {
            const isSelected = activeWorkflowConfigId === c.configId;
            const isPub = c.lifecycleState === 'PUBLISHED';
            const stateColor = isPub ? '#34d399' : (c.lifecycleState === 'VALIDATED' ? '#a78bfa' : '#fbbf24');
            const stateBg = isPub ? '#065f46' : (c.lifecycleState === 'VALIDATED' ? '#581c87' : '#78350f');

            return `
                <div class="workflow-config-item" data-config-id="${escapeHtml(c.configId)}" style="background: ${isSelected ? '#1e293b' : '#0f172a'}; border: 1px solid ${isSelected ? '#38bdf8' : '#334155'}; border-radius: 6px; padding: 8px 10px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 2px;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8; font-family: monospace;">${escapeHtml(c.configId)}</span>
                        <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: ${stateBg}; color: ${stateColor}; font-weight: 600;">
                            ${escapeHtml(c.lifecycleState || 'DRAFT')}
                        </span>
                    </div>
                    <div style="font-size: 11px; font-weight: 600; color: #f8fafc; margin-bottom: 2px;">${escapeHtml(c.name)}</div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 9px; color: #94a3b8;">
                        <span>Type: <strong style="color: #cbd5e1;">${escapeHtml(c.configType)}</strong></span>
                        <span>Active: <strong style="color: #34d399;">v${c.currentPublishedVersion}</strong> (Draft r${c.draftRevision})</span>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.workflow-config-item').forEach(el => {
            el.addEventListener('click', () => {
                const id = el.getAttribute('data-config-id');
                selectWorkflowConfiguration(id);
            });
        });

        // Automatically select first if none selected
        if (!activeWorkflowConfigId && list.length > 0) {
            selectWorkflowConfiguration(list[0].configId);
        }
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load configurations: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectWorkflowConfiguration(configId) {
    activeWorkflowConfigId = configId;
    const title = document.getElementById('workflow-editor-title');
    const activeIdSpan = document.getElementById('workflow-editor-active-id');
    const badgeRev = document.getElementById('badge-workflow-draft-revision');
    const inputPayload = document.getElementById('input-workflow-draft-payload');
    const feedback = document.getElementById('workflow-validation-feedback');

    // Highlight selected item in list
    document.querySelectorAll('.workflow-config-item').forEach(el => {
        const id = el.getAttribute('data-config-id');
        if (id === configId) {
            el.style.background = '#1e293b';
            el.style.borderColor = '#38bdf8';
        } else {
            el.style.background = '#0f172a';
            el.style.borderColor = '#334155';
        }
    });

    try {
        const config = await agentApi.getWorkflowConfiguration(configId);
        if (!config) return;

        activeWorkflowDraftRevision = config.draftRevision || 1;

        if (title) title.textContent = `✏️ ${config.name}`;
        if (activeIdSpan) activeIdSpan.textContent = `${config.configId} • ${config.configType} • State: ${config.lifecycleState}`;
        if (badgeRev) badgeRev.textContent = `Draft Rev ${activeWorkflowDraftRevision}`;

        if (inputPayload) {
            let prettyJson = config.draftPayload || '{}';
            try {
                const parsed = JSON.parse(prettyJson);
                prettyJson = JSON.stringify(parsed, null, 2);
            } catch (_) {}
            inputPayload.value = prettyJson;
        }

        if (feedback) {
            if (config.validationErrors) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(239, 68, 68, 0.15)';
                feedback.style.color = '#fca5a5';
                feedback.textContent = `Validation Errors: ${config.validationErrors}`;
            } else if (config.lifecycleState === 'VALIDATED') {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(16, 185, 129, 0.15)';
                feedback.style.color = '#6ee7b7';
                feedback.textContent = `Draft is validated and ready to publish. (Validated by ${config.lastValidatedBy || 'admin'})`;
            } else {
                feedback.style.display = 'none';
            }
        }

        // Load version history
        await loadWorkflowVersions(configId);
    } catch (err) {
        console.warn('Failed to load configuration details:', err);
    }
}

export async function saveWorkflowDraftAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeWorkflowConfigId) {
        alert('Please select a configuration first.');
        return;
    }

    const inputPayload = document.getElementById('input-workflow-draft-payload');
    const feedback = document.getElementById('workflow-validation-feedback');
    const btnSave = document.getElementById('btn-save-workflow-draft');

    try {
        const raw = inputPayload?.value;
        JSON.parse(raw); // verify valid json before sending
    } catch (ex) {
        alert('Draft payload must be valid JSON: ' + ex.message);
        return;
    }

    try {
        if (btnSave) btnSave.disabled = true;
        const updated = await agentApi.updateWorkflowDraft(activeWorkflowConfigId, {
            expectedRevision: activeWorkflowDraftRevision,
            payload: inputPayload.value,
            changeDescription: 'Updated draft from administrative workspace'
        });

        activeWorkflowDraftRevision = updated.draftRevision;
        const badgeRev = document.getElementById('badge-workflow-draft-revision');
        if (badgeRev) badgeRev.textContent = `Draft Rev ${activeWorkflowDraftRevision}`;

        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(14, 165, 233, 0.15)';
            feedback.style.color = '#38bdf8';
            feedback.textContent = `Draft revision ${activeWorkflowDraftRevision} saved successfully.`;
            setTimeout(() => { feedback.style.display = 'none'; }, 3000);
        }

        await Promise.all([
            loadWorkflowOverview(),
            loadWorkflowConfigurations(),
            loadWorkflowAuditLogs()
        ]);
    } catch (err) {
        alert('Failed to save draft: ' + err.message);
    } finally {
        if (btnSave) btnSave.disabled = false;
    }
}

export async function validateWorkflowDraftAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeWorkflowConfigId) {
        alert('Please select a configuration first.');
        return;
    }

    const inputPayload = document.getElementById('input-workflow-draft-payload');
    const feedback = document.getElementById('workflow-validation-feedback');
    const btnValidate = document.getElementById('btn-validate-workflow-draft');

    try {
        if (btnValidate) btnValidate.disabled = true;
        const result = await agentApi.validateWorkflowDraft(activeWorkflowConfigId, {
            revision: activeWorkflowDraftRevision,
            payload: inputPayload?.value
        });

        if (feedback) {
            feedback.style.display = 'block';
            if (result.valid) {
                feedback.style.background = 'rgba(16, 185, 129, 0.15)';
                feedback.style.color = '#6ee7b7';
                feedback.textContent = `✅ Validation Succeeded! Ready to publish. (${result.validationHash})`;
            } else {
                feedback.style.background = 'rgba(239, 68, 68, 0.15)';
                feedback.style.color = '#fca5a5';
                const errorMessages = (result.issues || []).map(i => i.message).join('; ');
                feedback.textContent = `❌ Validation Failed (${result.errorCount} errors): ${errorMessages}`;
            }
        }

        await Promise.all([
            loadWorkflowOverview(),
            loadWorkflowConfigurations(),
            loadWorkflowAuditLogs()
        ]);
    } catch (err) {
        alert('Validation error: ' + err.message);
    } finally {
        if (btnValidate) btnValidate.disabled = false;
    }
}

export async function publishWorkflowVersionAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeWorkflowConfigId) {
        alert('Please select a configuration first.');
        return;
    }

    const changeSummary = prompt('Enter publication change summary / release note:');
    if (!changeSummary || !changeSummary.trim()) return;

    const btnPublish = document.getElementById('btn-publish-workflow-version');
    const feedback = document.getElementById('workflow-validation-feedback');

    try {
        if (btnPublish) btnPublish.disabled = true;
        const result = await agentApi.publishWorkflowConfiguration(activeWorkflowConfigId, {
            revision: activeWorkflowDraftRevision,
            changeSummary: changeSummary.trim()
        });

        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(16, 185, 129, 0.2)';
            feedback.style.color = '#34d399';
            feedback.textContent = `🎉 Version ${result.versionNumber} published successfully! Now active.`;
            setTimeout(() => { feedback.style.display = 'none'; }, 4000);
        }

        await Promise.all([
            loadWorkflowOverview(),
            loadWorkflowConfigurations(),
            loadWorkflowVersions(activeWorkflowConfigId),
            loadWorkflowAuditLogs()
        ]);
    } catch (err) {
        alert('Failed to publish configuration: ' + err.message);
    } finally {
        if (btnPublish) btnPublish.disabled = false;
    }
}

export async function loadWorkflowVersions(configId) {
    const container = document.getElementById('container-workflow-versions');
    if (!container) return;

    try {
        const versions = await agentApi.getWorkflowVersions(configId);
        const list = Array.isArray(versions) ? versions : [];

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No published versions recorded yet.</div>';
            return;
        }

        const isAuditor = isQualityAuditor();

        container.innerHTML = list.map(v => {
            const isPub = v.lifecycleState === 'PUBLISHED';
            const stateColor = isPub ? '#34d399' : '#94a3b8';
            const stateBg = isPub ? '#065f46' : '#334155';
            const timeStr = v.publishedAt ? new Date(v.publishedAt).toLocaleString() : '';

            return `
                <div style="background: #1e293b; border: 1px solid ${isPub ? '#059669' : '#334155'}; border-radius: 6px; padding: 8px 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-weight: 700; font-size: 11px; color: #f8fafc;">Version ${v.versionNumber}</span>
                            <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: ${stateBg}; color: ${stateColor}; font-weight: 600;">
                                ${escapeHtml(v.lifecycleState)}
                            </span>
                        </div>
                        <div style="display: flex; gap: 4px;">
                            <button type="button" class="btn-compare-version ticket-btn-secondary" data-config-id="${escapeHtml(v.configId)}" data-ver="${v.versionNumber}" style="font-size: 9px; padding: 1px 6px;">Compare</button>
                            ${!isPub ? `<button type="button" class="btn-restore-version ticket-btn-secondary" data-config-id="${escapeHtml(v.configId)}" data-ver="${v.versionNumber}" style="font-size: 9px; padding: 1px 6px; background: #d97706; color: #fff;" ${isAuditor ? 'disabled title="Auditor Zero-Mutation Guard enforced"' : ''}>Restore</button>` : ''}
                        </div>
                    </div>
                    <div style="font-size: 10px; color: #cbd5e1; margin-bottom: 2px;">${escapeHtml(v.changeSummary || 'No change summary')}</div>
                    <div style="font-size: 9px; color: #64748b; font-family: monospace;">
                        Published by ${escapeHtml(v.publishedBy)} &bull; ${escapeHtml(timeStr)}
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-compare-version').forEach(btn => {
            btn.addEventListener('click', () => {
                const cId = btn.getAttribute('data-config-id');
                const vNum = parseInt(btn.getAttribute('data-ver'), 10);
                compareWorkflowVersionAction(cId, vNum);
            });
        });

        container.querySelectorAll('.btn-restore-version').forEach(btn => {
            btn.addEventListener('click', () => {
                const cId = btn.getAttribute('data-config-id');
                const vNum = parseInt(btn.getAttribute('data-ver'), 10);
                restoreWorkflowVersionAction(cId, vNum);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load versions: ${escapeHtml(err.message)}</div>`;
    }
}

export async function compareWorkflowVersionAction(configId, sourceVersion) {
    const container = document.getElementById('container-workflow-diff-results');
    const badge = document.getElementById('badge-diff-summary');

    if (container) {
        container.innerHTML = '<div style="color: #38bdf8; text-align: center; padding: 8px;">Comparing Version ' + sourceVersion + ' against current working draft...</div>';
    }

    try {
        const diffResult = await agentApi.compareWorkflowVersions(configId, sourceVersion);
        if (!diffResult) return;

        const totalDiffs = (diffResult.additionsCount || 0) + (diffResult.deletionsCount || 0) + (diffResult.modificationsCount || 0);

        if (badge) {
            badge.textContent = `${totalDiffs} differences (+${diffResult.additionsCount || 0} ~${diffResult.modificationsCount || 0} -${diffResult.deletionsCount || 0})`;
        }

        if (totalDiffs === 0) {
            container.innerHTML = `<div style="color: #34d399; text-align: center; padding: 8px;">✅ Version ${sourceVersion} and ${escapeHtml(diffResult.targetDescriptor)} are identical. No differences found.</div>`;
            return;
        }

        container.innerHTML = (diffResult.differences || []).map(d => {
            const isAdd = d.differenceType === 'ADDED';
            const isDel = d.differenceType === 'REMOVED';
            const color = isAdd ? '#34d399' : (isDel ? '#f87171' : '#fbbf24');
            const sign = isAdd ? '+' : (isDel ? '-' : '~');

            return `
                <div style="border-bottom: 1px solid #334155; padding: 4px 0; display: flex; justify-content: space-between;">
                    <div>
                        <span style="color: ${color}; font-weight: 700; margin-right: 4px;">${sign}</span>
                        <strong style="color: #e2e8f0;">${escapeHtml(d.fieldPath)}</strong>
                        ${d.sensitive ? '<span style="color: #f87171; font-size: 8px; margin-left: 4px;">[MASKED SENSITIVE]</span>' : ''}
                    </div>
                    <div style="color: #94a3b8; font-size: 9px; text-align: right;">
                        ${d.oldValue !== null && d.oldValue !== undefined ? `<span style="color: #f87171; text-decoration: line-through;">${escapeHtml(JSON.stringify(d.oldValue))}</span> &rarr; ` : ''}
                        ${d.newValue !== null && d.newValue !== undefined ? `<span style="color: #34d399;">${escapeHtml(JSON.stringify(d.newValue))}</span>` : ''}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        if (container) container.innerHTML = `<div style="color: #ef4444; padding: 8px;">Failed to compare versions: ${escapeHtml(err.message)}</div>`;
    }
}

export async function restoreWorkflowVersionAction(configId, sourceVersion) {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const justification = prompt(`Confirm restoration of Version ${sourceVersion}. Enter justification (this will create a new draft or version from this historical snapshot):`);
    if (!justification || !justification.trim()) return;

    try {
        const result = await agentApi.restoreWorkflowVersion(configId, sourceVersion, {
            sourceVersionNumber: sourceVersion,
            justification: justification.trim(),
            publishImmediately: false
        });

        alert(`✅ ${result.message}`);

        await Promise.all([
            selectWorkflowConfiguration(configId),
            loadWorkflowOverview(),
            loadWorkflowConfigurations(),
            loadWorkflowAuditLogs()
        ]);
    } catch (err) {
        alert('Failed to restore version: ' + err.message);
    }
}

export async function promptCreateWorkflowConfig() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const configId = prompt('Enter Configuration Identifier (e.g., CFG-CUSTOM-TICKET-WORKFLOW):');
    if (!configId || !configId.trim()) return;

    const name = prompt('Enter Configuration Name (e.g., Enterprise Custom Ticket Lifecycle):');
    if (!name || !name.trim()) return;

    const configType = prompt('Enter Configuration Type (e.g. TICKET_LIFECYCLE_WORKFLOW, SPECIALIST_ROUTING_WORKFLOW, SLA_GOVERNANCE_WORKFLOW):', 'TICKET_LIFECYCLE_WORKFLOW');
    if (!configType || !configType.trim()) return;

    try {
        const created = await agentApi.createWorkflowConfiguration({
            configId: configId.trim(),
            name: name.trim(),
            configType: configType.trim(),
            description: 'Custom workflow configuration created via administration workspace',
            scopeType: 'GLOBAL',
            initialPayload: '{}'
        });

        alert(`Configuration ${created.configId} created successfully!`);

        await Promise.all([
            loadWorkflowOverview(),
            loadWorkflowConfigurations(),
            loadWorkflowAuditLogs()
        ]);

        selectWorkflowConfiguration(created.configId);
    } catch (err) {
        alert('Failed to create configuration: ' + err.message);
    }
}

export async function loadWorkflowAuditLogs() {
    const container = document.getElementById('container-workflow-audit-logs');
    const badgeCount = document.getElementById('badge-workflow-audit-count');
    const inputActor = document.getElementById('input-filter-audit-actor');
    const selectAction = document.getElementById('select-filter-audit-action');

    if (!container) return;

    try {
        const actor = inputActor ? inputActor.value.trim() : '';
        const action = selectAction ? selectAction.value : '';

        const logs = await agentApi.getWorkflowAuditLogs({ actor, action, limit: 20 });
        const list = Array.isArray(logs) ? logs : [];

        if (badgeCount) badgeCount.textContent = `${list.length} records`;

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No administrative audit records match current filter.</div>';
            return;
        }

        container.innerHTML = list.map(a => {
            const isPub = a.action === 'CONFIG_PUBLISH';
            const isConflict = a.action === 'CONCURRENCY_CONFLICT' || a.action === 'VALIDATION_FAILED';
            const color = isPub ? '#34d399' : (isConflict ? '#f87171' : '#38bdf8');
            const dateStr = a.recordedAt ? new Date(a.recordedAt).toLocaleString() : '';

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 4px; padding: 6px 10px; display: flex; justify-content: space-between; align-items: center; font-size: 10px;">
                    <div>
                        <span style="font-weight: 700; color: ${color};">${escapeHtml(a.action || 'ACTION')}</span> &bull;
                        <strong style="color: #c084fc; font-family: monospace;">${escapeHtml(a.configIdentifier || '')}</strong> &bull;
                        <span style="color: #f8fafc;">${escapeHtml(a.summary || '')}</span>
                        ${a.diffSummary ? `<div style="color: #94a3b8; font-size: 9px; margin-top: 2px;">${escapeHtml(a.diffSummary)}</div>` : ''}
                    </div>
                    <div style="color: #64748b; font-family: monospace; white-space: nowrap; margin-left: 8px; text-align: right;">
                        <div>${escapeHtml(dateStr)}</div>
                        <div style="color: #94a3b8;">${escapeHtml(a.actorName || 'admin')} (${escapeHtml(a.actorRole || 'ADMIN')})</div>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 8px;">Failed to load audit logs: ${escapeHtml(err.message)}</div>`;
    }
}

// =============================================================================
// MODULE 56: KNOWLEDGE BASE SERVICE & ARTICLE LIFECYCLE MANAGEMENT
// =============================================================================

let activeKbArticleId = null;
let activeKbView = 'reader'; // 'reader', 'manager', 'categories', or 'approvals'
let activeKbCategoryEditId = null;
let activeKbApprovalRequestId = null;

export function setupKnowledgeBaseControls() {
    const tabNavKb = document.getElementById('tab-nav-knowledge-base');
    const subtabReader = document.getElementById('kb-subtab-reader');
    const subtabManager = document.getElementById('kb-subtab-manager');
    const subtabCategories = document.getElementById('kb-subtab-categories');
    const subtabApprovals = document.getElementById('kb-subtab-approvals');
    const subtabContextMappings = document.getElementById('kb-subtab-context-mappings');
    const btnOpenContextHelp = document.getElementById('btn-open-context-help');
    const btnCloseContextHelp = document.getElementById('btn-close-context-help');
    const btnTriggerContextDiscovery = document.getElementById('btn-trigger-context-discovery');
    const selectContextHelpTarget = document.getElementById('select-context-help-target');
    const inputContextHelpTopic = document.getElementById('input-context-help-topic');

    const filterMappingContext = document.getElementById('kb-filter-mapping-context');
    const btnRefreshMappings = document.getElementById('btn-refresh-mappings');
    const btnNewMapping = document.getElementById('btn-kb-new-mapping');
    const btnSaveMapping = document.getElementById('btn-kb-save-mapping');
    const btnDeleteMapping = document.getElementById('btn-kb-delete-mapping');

    const btnRefreshAll = document.getElementById('btn-refresh-kb-all');
    const btnNewArticle = document.getElementById('btn-kb-new-article');

    const btnReaderSearch = document.getElementById('kb-reader-search-btn');
    const inputReaderSearch = document.getElementById('kb-reader-search-input');

    const inputManagerFilter = document.getElementById('kb-filter-manager-query');
    const selectManagerState = document.getElementById('kb-filter-manager-state');

    const btnSaveDraft = document.getElementById('btn-kb-save-draft');
    const btnPublish = document.getElementById('btn-kb-publish-action');
    const btnUnpublish = document.getElementById('btn-kb-unpublish-action');
    const btnArchive = document.getElementById('btn-kb-archive-action');

    const btnViewVersions = document.getElementById('btn-kb-view-versions');
    const btnCloseVersions = document.getElementById('btn-close-kb-versions');
    const btnCompareRevs = document.getElementById('btn-kb-compare-revs');
    const btnCloseDiff = document.getElementById('btn-close-kb-diff');
    const btnSubmitApproval = document.getElementById('btn-kb-submit-approval');

    const btnNewCategory = document.getElementById('btn-kb-new-category');
    const btnSaveCategory = document.getElementById('btn-kb-save-category');

    const filterApprovalState = document.getElementById('kb-filter-approval-state');
    const btnRefreshApprovals = document.getElementById('btn-refresh-approvals');
    const btnApproveReq = document.getElementById('btn-kb-approve-request');
    const btnRejectReq = document.getElementById('btn-kb-reject-request');
    const btnWithdrawReq = document.getElementById('btn-kb-withdraw-request');

    const btnCancelSubmitApproval = document.getElementById('btn-cancel-kb-approval-submit');
    const btnConfirmSubmitApproval = document.getElementById('btn-confirm-kb-approval-submit');

    const subtabTroubleshooting = document.getElementById('kb-subtab-troubleshooting');
    const btnOpenTroubleshooter = document.getElementById('btn-open-troubleshooter');
    const btnCloseTroubleshooter = document.getElementById('btn-close-troubleshooter');
    const btnRefreshTsFlows = document.getElementById('btn-refresh-ts-flows');
    const tsFilterSearch = document.getElementById('ts-filter-search');
    const tsFilterContext = document.getElementById('ts-filter-context');
    const tsFilterState = document.getElementById('ts-filter-state');
    const btnTsNewFlow = document.getElementById('btn-ts-new-flow');
    const btnTsSaveFlow = document.getElementById('btn-ts-save-flow');
    const btnTsValidateFlow = document.getElementById('btn-ts-validate-flow');
    const btnTsPublishFlow = document.getElementById('btn-ts-publish-flow');
    const btnTsArchiveFlow = document.getElementById('btn-ts-archive-flow');

    const btnStartTsSession = document.getElementById('btn-start-ts-session');
    const btnTsSubmitStep = document.getElementById('btn-ts-submit-step');
    const btnTsMarkResolved = document.getElementById('btn-ts-mark-resolved');
    const btnTsEscalate = document.getElementById('btn-ts-escalate');
    const btnTsRestart = document.getElementById('btn-ts-restart');
    const btnTsReadArticle = document.getElementById('btn-ts-read-article');

    function switchKbSubtab(viewName) {
        activeKbView = viewName;
        const subtabs = [
            { id: 'kb-subtab-reader', viewId: 'kb-view-reader', load: loadPublishedArticles },
            { id: 'kb-subtab-manager', viewId: 'kb-view-manager', load: loadManagementArticles },
            { id: 'kb-subtab-categories', viewId: 'kb-view-categories', load: loadKnowledgeCategories },
            { id: 'kb-subtab-approvals', viewId: 'kb-view-approvals', load: loadApprovalRequests },
            { id: 'kb-subtab-context-mappings', viewId: 'kb-view-context-mappings', load: loadKbContextMappings },
            { id: 'kb-subtab-troubleshooting', viewId: 'kb-view-troubleshooting', load: () => { loadTroubleshootingFlows(); loadDeflectionMetrics(); } },
            { id: 'kb-subtab-quality', viewId: 'kb-view-quality', load: () => { loadQualityDashboardOverview(); } }
        ];

        subtabs.forEach(tab => {
            const btn = document.getElementById(tab.id);
            const viewEl = document.getElementById(tab.viewId);
            const isActive = tab.viewId === `kb-view-${viewName}`;
            if (btn) btn.className = isActive ? 'ticket-btn-primary' : 'ticket-btn-secondary';
            if (viewEl) viewEl.style.display = isActive ? 'block' : 'none';
            if (isActive && typeof tab.load === 'function') {
                tab.load();
            }
        });
    }

    if (tabNavKb) {
        tabNavKb.addEventListener('click', () => {
            loadKnowledgeBaseOverview();
            switchKbSubtab(activeKbView || 'reader');
        });
    }

    if (subtabReader) subtabReader.addEventListener('click', () => switchKbSubtab('reader'));
    if (subtabManager) subtabManager.addEventListener('click', () => switchKbSubtab('manager'));
    if (subtabCategories) subtabCategories.addEventListener('click', () => switchKbSubtab('categories'));
    if (subtabApprovals) subtabApprovals.addEventListener('click', () => switchKbSubtab('approvals'));
    if (subtabContextMappings) subtabContextMappings.addEventListener('click', () => switchKbSubtab('context-mappings'));
    if (subtabTroubleshooting) subtabTroubleshooting.addEventListener('click', () => switchKbSubtab('troubleshooting'));
    const subtabQuality = document.getElementById('kb-subtab-quality');
    if (subtabQuality) subtabQuality.addEventListener('click', () => switchKbSubtab('quality'));

    if (btnOpenTroubleshooter) btnOpenTroubleshooter.addEventListener('click', () => openTroubleshooterRunner());
    if (btnCloseTroubleshooter) btnCloseTroubleshooter.addEventListener('click', () => closeTroubleshooterRunner());
    if (btnRefreshTsFlows) btnRefreshTsFlows.addEventListener('click', () => { loadTroubleshootingFlows(); loadDeflectionMetrics(); });
    if (tsFilterSearch) {
        let debounceTimer;
        tsFilterSearch.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadTroubleshootingFlows(), 250);
        });
    }
    if (tsFilterContext) tsFilterContext.addEventListener('change', () => loadTroubleshootingFlows());
    if (tsFilterState) tsFilterState.addEventListener('change', () => loadTroubleshootingFlows());
    if (btnTsNewFlow) btnTsNewFlow.addEventListener('click', () => resetTroubleshootingFlowForm());
    if (btnTsSaveFlow) btnTsSaveFlow.addEventListener('click', () => saveTroubleshootingFlowAction());
    if (btnTsValidateFlow) btnTsValidateFlow.addEventListener('click', () => validateTroubleshootingFlowAction());
    if (btnTsPublishFlow) btnTsPublishFlow.addEventListener('click', () => publishTroubleshootingFlowAction());
    if (btnTsArchiveFlow) btnTsArchiveFlow.addEventListener('click', () => archiveTroubleshootingFlowAction());

    if (btnStartTsSession) btnStartTsSession.addEventListener('click', () => startTroubleshootingSessionAction());
    if (btnTsSubmitStep) btnTsSubmitStep.addEventListener('click', () => submitTroubleshootingStepAction());
    if (btnTsMarkResolved) btnTsMarkResolved.addEventListener('click', () => markTroubleshootingResolvedAction());
    if (btnTsEscalate) btnTsEscalate.addEventListener('click', () => escalateTroubleshootingAction());
    if (btnTsRestart) btnTsRestart.addEventListener('click', () => restartTroubleshootingSessionAction());
    if (btnTsReadArticle) {
        btnTsReadArticle.addEventListener('click', () => {
            const articleId = document.getElementById('ts-step-article-id')?.getAttribute('data-article-id');
            if (articleId) {
                openArticleReaderFromContextHelp(articleId);
            }
        });
    }

    if (btnOpenContextHelp) btnOpenContextHelp.addEventListener('click', () => openContextualHelpDrawer());
    if (btnCloseContextHelp) btnCloseContextHelp.addEventListener('click', () => closeContextualHelpDrawer());
    if (btnTriggerContextDiscovery) btnTriggerContextDiscovery.addEventListener('click', () => loadContextualHelpArticles());
    if (selectContextHelpTarget) selectContextHelpTarget.addEventListener('change', () => loadContextualHelpArticles());
    if (inputContextHelpTopic) {
        inputContextHelpTopic.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') loadContextualHelpArticles();
        });
    }

    if (filterMappingContext) filterMappingContext.addEventListener('change', () => loadKbContextMappings());
    if (btnRefreshMappings) btnRefreshMappings.addEventListener('click', () => loadKbContextMappings());
    if (btnNewMapping) btnNewMapping.addEventListener('click', () => resetKbContextMappingForm());
    if (btnSaveMapping) btnSaveMapping.addEventListener('click', () => saveKbContextMappingAction());
    if (btnDeleteMapping) btnDeleteMapping.addEventListener('click', () => deleteKbContextMappingAction());

    if (btnRefreshAll) {
        btnRefreshAll.addEventListener('click', () => {
            loadKnowledgeBaseOverview();
            switchKbSubtab(activeKbView || 'reader');
        });
    }

    if (btnReaderSearch) {
        btnReaderSearch.addEventListener('click', () => loadPublishedArticles());
    }

    if (inputReaderSearch) {
        inputReaderSearch.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') loadPublishedArticles();
        });
    }

    if (btnNewArticle) {
        btnNewArticle.addEventListener('click', () => resetKbEditorForNew());
    }

    if (inputManagerFilter) {
        let debounceTimer;
        inputManagerFilter.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadManagementArticles(), 250);
        });
    }

    if (selectManagerState) {
        selectManagerState.addEventListener('change', () => loadManagementArticles());
    }

    if (btnSaveDraft) {
        btnSaveDraft.addEventListener('click', () => saveKnowledgeArticleAction());
    }

    if (btnPublish) {
        btnPublish.addEventListener('click', () => publishKnowledgeArticleAction());
    }

    if (btnUnpublish) {
        btnUnpublish.addEventListener('click', () => unpublishKnowledgeArticleAction());
    }

    if (btnArchive) {
        btnArchive.addEventListener('click', () => archiveKnowledgeArticleAction());
    }

    if (btnViewVersions) {
        btnViewVersions.addEventListener('click', () => {
            const panel = document.getElementById('kb-versions-panel');
            if (panel) {
                const isHidden = panel.style.display === 'none';
                panel.style.display = isHidden ? 'block' : 'none';
                if (isHidden && activeKbArticleId) {
                    loadArticleRevisions(activeKbArticleId);
                }
            }
        });
    }

    if (btnCloseVersions) {
        btnCloseVersions.addEventListener('click', () => {
            const panel = document.getElementById('kb-versions-panel');
            if (panel) panel.style.display = 'none';
        });
    }

    if (btnCompareRevs) {
        btnCompareRevs.addEventListener('click', () => compareArticleRevisionsAction());
    }

    if (btnCloseDiff) {
        btnCloseDiff.addEventListener('click', () => {
            const diffPanel = document.getElementById('kb-diff-panel');
            if (diffPanel) diffPanel.style.display = 'none';
        });
    }

    if (btnSubmitApproval) {
        btnSubmitApproval.addEventListener('click', () => openSubmitApprovalModal());
    }

    if (btnCancelSubmitApproval) {
        btnCancelSubmitApproval.addEventListener('click', () => {
            const modal = document.getElementById('modal-kb-approval-submit');
            if (modal) modal.style.display = 'none';
        });
    }

    if (btnConfirmSubmitApproval) {
        btnConfirmSubmitApproval.addEventListener('click', () => submitApprovalAction());
    }

    if (btnNewCategory) {
        btnNewCategory.addEventListener('click', () => resetKbCategoryForm());
    }

    if (btnSaveCategory) {
        btnSaveCategory.addEventListener('click', () => saveKnowledgeCategoryAction());
    }

    if (filterApprovalState) {
        filterApprovalState.addEventListener('change', () => loadApprovalRequests());
    }

    if (btnRefreshApprovals) {
        btnRefreshApprovals.addEventListener('click', () => loadApprovalRequests());
    }

    if (btnApproveReq) {
        btnApproveReq.addEventListener('click', () => approveApprovalRequestAction());
    }

    if (btnRejectReq) {
        btnRejectReq.addEventListener('click', () => rejectApprovalRequestAction());
    }

    if (btnWithdrawReq) {
        btnWithdrawReq.addEventListener('click', () => withdrawApprovalRequestAction());
    }

    setupKnowledgeQualityControls();
}

export async function loadKnowledgeBaseOverview() {
    try {
        const overview = await agentApi.getKnowledgeBaseOverview();
        if (!overview) return;

        const elTotal = document.getElementById('kb-kpi-total');
        const elPub = document.getElementById('kb-kpi-published');
        const elDraft = document.getElementById('kb-kpi-drafts');
        const elUnpub = document.getElementById('kb-kpi-unpublished');
        const elArch = document.getElementById('kb-kpi-archived');
        const elViews = document.getElementById('kb-kpi-views');

        if (elTotal) elTotal.textContent = overview.totalArticles || 0;
        if (elPub) elPub.textContent = overview.publishedArticles || 0;
        if (elDraft) elDraft.textContent = overview.draftArticles || 0;
        if (elUnpub) elUnpub.textContent = overview.unpublishedArticles || 0;
        if (elArch) elArch.textContent = overview.archivedArticles || 0;
        if (elViews) elViews.textContent = overview.totalViews || 0;
    } catch (err) {
        console.warn('Failed to load knowledge base overview:', err);
    }
}

export async function loadPublishedArticles() {
    const container = document.getElementById('kb-reader-articles-container');
    const inputSearch = document.getElementById('kb-reader-search-input');
    const badgeCount = document.getElementById('kb-reader-article-count');

    if (!container) return;

    try {
        const query = inputSearch ? inputSearch.value.trim() : '';
        const page = await agentApi.getPublishedKnowledgeArticles({ query, page: 0, size: 20 });
        const articles = page?.content || [];

        if (badgeCount) badgeCount.textContent = `${articles.length} articles`;

        if (articles.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 24px;">No published articles matched your search.</div>';
            return;
        }

        container.innerHTML = articles.map(art => {
            return `
                <div class="kb-reader-item" data-article-id="${escapeHtml(art.articleId)}" data-slug="${escapeHtml(art.slug)}" style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px 12px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 4px;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8;">${escapeHtml(art.title)}</span>
                        <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #0369a1; color: #e0f2fe; font-weight: 600;">
                            ${escapeHtml(art.articleType || 'GUIDE')}
                        </span>
                    </div>
                    <div style="font-size: 11px; color: #94a3b8; line-height: 1.4; margin-bottom: 6px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;">
                        ${escapeHtml(art.summary || '')}
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 9px; color: #64748b;">
                        <span>Scope: <strong style="color: #cbd5e1;">${escapeHtml(art.visibilityScope || 'PUBLIC')}</strong></span>
                        <span>👁️ ${art.viewCount || 0} views &bull; ⏱️ ${art.estimatedReadTimeMinutes || 3} min</span>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.kb-reader-item').forEach(el => {
            el.addEventListener('click', () => {
                container.querySelectorAll('.kb-reader-item').forEach(i => i.style.borderColor = '#334155');
                el.style.borderColor = '#38bdf8';
                const slug = el.getAttribute('data-slug');
                viewPublishedArticleDetail(slug);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 12px;">Failed to load published articles: ${escapeHtml(err.message)}</div>`;
    }
}

export async function viewPublishedArticleDetail(slug) {
    const emptyView = document.getElementById('kb-reader-detail-empty');
    const detailView = document.getElementById('kb-reader-detail-view');

    try {
        const art = await agentApi.getPublishedKnowledgeArticle(slug);
        if (!art) return;

        if (emptyView) emptyView.style.display = 'none';
        if (detailView) detailView.style.display = 'block';

        const elTitle = document.getElementById('kb-reader-article-title');
        const elSummary = document.getElementById('kb-reader-article-summary');
        const elContent = document.getElementById('kb-reader-article-content');
        const elType = document.getElementById('kb-reader-article-type');
        const elVis = document.getElementById('kb-reader-article-vis');
        const elReadTime = document.getElementById('kb-reader-read-time');
        const elAuthor = document.getElementById('kb-reader-author');
        const elPublished = document.getElementById('kb-reader-published-at');

        if (elTitle) elTitle.textContent = art.title;
        if (elSummary) elSummary.textContent = art.summary;
        if (elContent) elContent.innerHTML = art.content; // Content is sanitized by backend sanitizer
        if (elType) elType.textContent = art.articleType;
        if (elVis) elVis.textContent = art.visibilityScope;
        if (elReadTime) elReadTime.textContent = `${art.estimatedReadTimeMinutes || 3} min read`;
        if (elAuthor) elAuthor.textContent = art.authorName || 'Support Operations';
        if (elPublished) elPublished.textContent = art.publishedAt ? new Date(art.publishedAt).toLocaleDateString() : 'Active';

        activeReaderArticle = art;
        loadArticleFeedbackSummary(art.articleId);
    } catch (err) {
        alert('Failed to load article detail: ' + err.message);
    }
}

export async function loadManagementArticles() {
    const container = document.getElementById('kb-manager-articles-container');
    const inputQuery = document.getElementById('kb-filter-manager-query');
    const selectState = document.getElementById('kb-filter-manager-state');

    if (!container) return;

    try {
        const query = inputQuery ? inputQuery.value.trim() : '';
        const lifecycleState = selectState ? selectState.value : '';

        const page = await agentApi.getManagementKnowledgeArticles({ query, lifecycleState, page: 0, size: 30 });
        const articles = page?.content || [];

        if (articles.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">No articles match current filters.</div>';
            return;
        }

        container.innerHTML = articles.map(art => {
            const isSelected = activeKbArticleId === art.articleId;
            const isPub = art.lifecycleState === 'PUBLISHED';
            const stateColor = isPub ? '#34d399' : (art.lifecycleState === 'ARCHIVED' ? '#f87171' : '#fbbf24');
            const stateBg = isPub ? '#065f46' : (art.lifecycleState === 'ARCHIVED' ? '#7f1d1d' : '#78350f');

            return `
                <div class="kb-manager-item" data-article-id="${escapeHtml(art.articleId)}" style="background: ${isSelected ? '#1e293b' : '#0f172a'}; border: 1px solid ${isSelected ? '#38bdf8' : '#334155'}; border-radius: 6px; padding: 8px 10px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 2px;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8; font-family: monospace;">${escapeHtml(art.articleId)}</span>
                        <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: ${stateBg}; color: ${stateColor}; font-weight: 600;">
                            ${escapeHtml(art.lifecycleState || 'DRAFT')}
                        </span>
                    </div>
                    <div style="font-size: 11px; font-weight: 600; color: #f8fafc; margin-bottom: 2px;">${escapeHtml(art.title)}</div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 9px; color: #94a3b8;">
                        <span>Type: <strong style="color: #cbd5e1;">${escapeHtml(art.articleType)}</strong></span>
                        <span>Vis: <strong style="color: #c084fc;">${escapeHtml(art.visibilityScope)}</strong></span>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.kb-manager-item').forEach(el => {
            el.addEventListener('click', () => {
                const articleId = el.getAttribute('data-article-id');
                selectManagementArticle(articleId);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 10px;">Failed to load management articles: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectManagementArticle(articleId) {
    activeKbArticleId = articleId;
    loadManagementArticles(); // refresh active border state

    try {
        const art = await agentApi.getManagementKnowledgeArticle(articleId);
        if (!art) return;

        const inputId = document.getElementById('kb-editor-article-id');
        const inputVersion = document.getElementById('kb-editor-version');
        const inputTitle = document.getElementById('kb-editor-title');
        const inputSummary = document.getElementById('kb-editor-summary');
        const inputContent = document.getElementById('kb-editor-content');
        const selectType = document.getElementById('kb-editor-type');
        const selectVis = document.getElementById('kb-editor-visibility');
        const inputCategory = document.getElementById('kb-editor-category');
        const inputTags = document.getElementById('kb-editor-tags');
        const titleMode = document.getElementById('kb-editor-mode-title');
        const badgeState = document.getElementById('badge-kb-editor-state');

        if (inputId) inputId.value = art.articleId;
        if (inputVersion) inputVersion.value = art.version || 0;
        if (inputTitle) inputTitle.value = art.title;
        if (inputSummary) inputSummary.value = art.summary;
        if (inputContent) inputContent.value = art.content;
        if (selectType) selectType.value = art.articleType;
        if (selectVis) selectVis.value = art.visibilityScope;
        if (inputCategory) inputCategory.value = art.primaryCategory;
        if (inputTags) inputTags.value = Array.isArray(art.tags) ? art.tags.join(', ') : '';

        if (titleMode) titleMode.textContent = `Edit Article (${art.articleId})`;
        if (badgeState) {
            badgeState.textContent = art.lifecycleState;
            badgeState.style.background = art.lifecycleState === 'PUBLISHED' ? '#065f46' : '#78350f';
            badgeState.style.color = art.lifecycleState === 'PUBLISHED' ? '#34d399' : '#fbbf24';
        }

        const versionsPanel = document.getElementById('kb-versions-panel');
        if (versionsPanel && versionsPanel.style.display !== 'none') {
            loadArticleRevisions(art.articleId);
        }
    } catch (err) {
        alert('Failed to load article details for editor: ' + err.message);
    }
}

export function resetKbEditorForNew() {
    activeKbArticleId = null;
    loadManagementArticles();

    const inputId = document.getElementById('kb-editor-article-id');
    const inputVersion = document.getElementById('kb-editor-version');
    const inputTitle = document.getElementById('kb-editor-title');
    const inputSummary = document.getElementById('kb-editor-summary');
    const inputContent = document.getElementById('kb-editor-content');
    const selectType = document.getElementById('kb-editor-type');
    const selectVis = document.getElementById('kb-editor-visibility');
    const inputCategory = document.getElementById('kb-editor-category');
    const inputTags = document.getElementById('kb-editor-tags');
    const titleMode = document.getElementById('kb-editor-mode-title');
    const badgeState = document.getElementById('badge-kb-editor-state');

    if (inputId) inputId.value = '';
    if (inputVersion) inputVersion.value = '0';
    if (inputTitle) inputTitle.value = '';
    if (inputSummary) inputSummary.value = '';
    if (inputContent) inputContent.value = '';
    if (selectType) selectType.value = 'GENERAL_GUIDE';
    if (selectVis) selectVis.value = 'INTERNAL_SUPPORT';
    if (inputCategory) inputCategory.value = 'GENERAL';
    if (inputTags) inputTags.value = '';

    if (titleMode) titleMode.textContent = 'Create New Article';
    if (badgeState) {
        badgeState.textContent = 'DRAFT';
        badgeState.style.background = '#78350f';
        badgeState.style.color = '#fbbf24';
    }
}

export async function saveKnowledgeArticleAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const inputId = document.getElementById('kb-editor-article-id')?.value;
    const inputVersion = parseInt(document.getElementById('kb-editor-version')?.value || '0', 10);
    const inputTitle = document.getElementById('kb-editor-title')?.value.trim();
    const inputSummary = document.getElementById('kb-editor-summary')?.value.trim();
    const inputContent = document.getElementById('kb-editor-content')?.value.trim();
    const selectType = document.getElementById('kb-editor-type')?.value;
    const selectVis = document.getElementById('kb-editor-visibility')?.value;
    const inputCategory = document.getElementById('kb-editor-category')?.value.trim();
    const tagsRaw = document.getElementById('kb-editor-tags')?.value.trim();

    if (!inputTitle || !inputSummary || !inputContent) {
        alert('Please fill in Title, Summary, and Content fields.');
        return;
    }

    const tags = tagsRaw ? tagsRaw.split(',').map(t => t.trim()).filter(Boolean) : [];

    const feedback = document.getElementById('kb-editor-feedback');

    try {
        if (!inputId) {
            // Create new draft
            const created = await agentApi.createKnowledgeArticle({
                title: inputTitle,
                summary: inputSummary,
                content: inputContent,
                articleType: selectType,
                visibilityScope: selectVis,
                primaryCategory: inputCategory,
                tags,
                publishImmediately: false
            });
            activeKbArticleId = created.articleId;
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(16, 185, 129, 0.15)';
                feedback.style.color = '#34d399';
                feedback.textContent = `Draft article ${created.articleId} created successfully.`;
            }
        } else {
            // Update existing article
            const updated = await agentApi.updateKnowledgeArticle(inputId, {
                title: inputTitle,
                summary: inputSummary,
                content: inputContent,
                articleType: selectType,
                visibilityScope: selectVis,
                primaryCategory: inputCategory,
                tags,
                expectedVersion: inputVersion
            });
            document.getElementById('kb-editor-version').value = updated.version;
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(56, 189, 248, 0.15)';
                feedback.style.color = '#38bdf8';
                feedback.textContent = `Article ${updated.articleId} updated successfully.`;
            }
        }

        loadKnowledgeBaseOverview();
        loadManagementArticles();
    } catch (err) {
        alert('Failed to save article: ' + err.message);
    }
}

export async function publishKnowledgeArticleAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const articleId = document.getElementById('kb-editor-article-id')?.value;
    if (!articleId) {
        alert('Please select or save an article before publishing.');
        return;
    }

    if (!confirm(`Are you sure you want to publish article '${articleId}'?`)) {
        return;
    }

    try {
        const res = await agentApi.publishKnowledgeArticle(articleId);
        alert(res.message || 'Article successfully published!');
        selectManagementArticle(articleId);
        loadKnowledgeBaseOverview();
    } catch (err) {
        alert('Publication failed: ' + err.message);
    }
}

export async function unpublishKnowledgeArticleAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const articleId = document.getElementById('kb-editor-article-id')?.value;
    if (!articleId) {
        alert('Please select an article first.');
        return;
    }

    if (!confirm(`Remove article '${articleId}' from active reader access?`)) {
        return;
    }

    try {
        const res = await agentApi.unpublishKnowledgeArticle(articleId);
        alert(res.message || 'Article unpublished.');
        selectManagementArticle(articleId);
        loadKnowledgeBaseOverview();
    } catch (err) {
        alert('Unpublish failed: ' + err.message);
    }
}

export async function archiveKnowledgeArticleAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const articleId = document.getElementById('kb-editor-article-id')?.value;
    if (!articleId) {
        alert('Please select an article first.');
        return;
    }

    if (!confirm(`Archive article '${articleId}'? Archived articles cannot be edited directly.`)) {
        return;
    }

    try {
        const res = await agentApi.archiveKnowledgeArticle(articleId);
        alert(res.message || 'Article archived.');
        selectManagementArticle(articleId);
        loadKnowledgeBaseOverview();
    } catch (err) {
        alert('Archive failed: ' + err.message);
    }
}

// =============================================================================
// Module 57: Categories, Article Versioning & Publishing Approvals
// =============================================================================

export async function loadKnowledgeCategories() {
    const container = document.getElementById('kb-categories-container');
    const parentSelect = document.getElementById('kb-category-parent-id');
    if (!container) return;

    try {
        const [tree, flat] = await Promise.all([
            agentApi.getAdminKnowledgeCategories(false),
            agentApi.getAdminKnowledgeCategories(true)
        ]);

        if (parentSelect) {
            parentSelect.innerHTML = '<option value="">None (Top-Level Root)</option>' +
                (flat || []).map(cat => `<option value="${escapeHtml(cat.categoryId)}">${escapeHtml(cat.name)} (${escapeHtml(cat.categoryId)})</option>`).join('');
        }

        if (!tree || tree.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 24px;">No categories configured.</div>';
            return;
        }

        function renderCategoryNode(cat, level = 0) {
            const indent = level * 16;
            const statusColor = cat.status === 'ACTIVE' ? '#34d399' : '#f87171';
            const statusBg = cat.status === 'ACTIVE' ? '#065f46' : '#7f1d1d';
            let html = `
                <div class="kb-category-tree-item" data-category-id="${escapeHtml(cat.categoryId)}" style="margin-left: ${indent}px; background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-size: 12px;">📁</span>
                            <span style="font-weight: 700; font-size: 11px; color: #f8fafc;">${escapeHtml(cat.name)}</span>
                            <span style="font-size: 9px; color: #94a3b8; font-family: monospace;">(${escapeHtml(cat.categoryId)})</span>
                        </div>
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: ${statusBg}; color: ${statusColor}; font-weight: 600;">
                                ${escapeHtml(cat.status)}
                            </span>
                            <span style="font-size: 9px; color: #64748b;">Order: ${cat.displayOrder || 0}</span>
                        </div>
                    </div>
                    ${cat.description ? `<div style="font-size: 10px; color: #94a3b8; margin-top: 4px;">${escapeHtml(cat.description)}</div>` : ''}
                </div>
            `;
            if (cat.children && cat.children.length > 0) {
                html += `<div style="display: flex; flex-direction: column; gap: 4px; margin-top: 4px;">` +
                    cat.children.map(ch => renderCategoryNode(ch, level + 1)).join('') +
                    `</div>`;
            }
            return html;
        }

        container.innerHTML = tree.map(cat => renderCategoryNode(cat, 0)).join('');

        container.querySelectorAll('.kb-category-tree-item').forEach(item => {
            item.addEventListener('click', async () => {
                const catId = item.getAttribute('data-category-id');
                selectCategoryForEdit(catId);
            });
        });
    } catch (err) {
        console.warn('Failed to load categories:', err);
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; padding: 12px;">Failed to load categories: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectCategoryForEdit(categoryId) {
    activeKbCategoryEditId = categoryId;
    try {
        const cat = await agentApi.getKnowledgeCategoryDetail(categoryId);
        if (!cat) return;

        const editIdInput = document.getElementById('kb-category-edit-id');
        const idInput = document.getElementById('kb-category-id');
        const nameInput = document.getElementById('kb-category-name');
        const slugInput = document.getElementById('kb-category-slug');
        const parentSelect = document.getElementById('kb-category-parent-id');
        const descInput = document.getElementById('kb-category-desc');
        const statusSelect = document.getElementById('kb-category-status');
        const orderInput = document.getElementById('kb-category-order');
        const formTitle = document.getElementById('kb-category-form-title');

        if (editIdInput) editIdInput.value = cat.categoryId;
        if (idInput) {
            idInput.value = cat.categoryId;
            idInput.disabled = true;
        }
        if (nameInput) nameInput.value = cat.name || '';
        if (slugInput) slugInput.value = cat.slug || '';
        if (parentSelect) parentSelect.value = cat.parentCategoryId || '';
        if (descInput) descInput.value = cat.description || '';
        if (statusSelect) statusSelect.value = cat.status || 'ACTIVE';
        if (orderInput) orderInput.value = cat.displayOrder ?? 10;
        if (formTitle) formTitle.textContent = `Edit Category (${cat.categoryId})`;
    } catch (err) {
        alert('Failed to load category details: ' + err.message);
    }
}

export function resetKbCategoryForm() {
    activeKbCategoryEditId = null;
    const editIdInput = document.getElementById('kb-category-edit-id');
    const idInput = document.getElementById('kb-category-id');
    const nameInput = document.getElementById('kb-category-name');
    const slugInput = document.getElementById('kb-category-slug');
    const parentSelect = document.getElementById('kb-category-parent-id');
    const descInput = document.getElementById('kb-category-desc');
    const statusSelect = document.getElementById('kb-category-status');
    const orderInput = document.getElementById('kb-category-order');
    const formTitle = document.getElementById('kb-category-form-title');
    const feedback = document.getElementById('kb-category-feedback');

    if (editIdInput) editIdInput.value = '';
    if (idInput) {
        idInput.value = '';
        idInput.disabled = false;
    }
    if (nameInput) nameInput.value = '';
    if (slugInput) slugInput.value = '';
    if (parentSelect) parentSelect.value = '';
    if (descInput) descInput.value = '';
    if (statusSelect) statusSelect.value = 'ACTIVE';
    if (orderInput) orderInput.value = '10';
    if (formTitle) formTitle.textContent = 'Create Category';
    if (feedback) feedback.style.display = 'none';
}

export async function saveKnowledgeCategoryAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const editId = document.getElementById('kb-category-edit-id')?.value;
    const categoryId = document.getElementById('kb-category-id')?.value?.trim();
    const name = document.getElementById('kb-category-name')?.value?.trim();
    const slug = document.getElementById('kb-category-slug')?.value?.trim();
    const parentCategoryId = document.getElementById('kb-category-parent-id')?.value || null;
    const description = document.getElementById('kb-category-desc')?.value?.trim();
    const status = document.getElementById('kb-category-status')?.value || 'ACTIVE';
    const displayOrder = parseInt(document.getElementById('kb-category-order')?.value || '10', 10);
    const feedback = document.getElementById('kb-category-feedback');

    if (!name) {
        alert('Category Name is required.');
        return;
    }

    try {
        if (editId) {
            // Update
            const updated = await agentApi.updateKnowledgeCategory(editId, {
                name,
                slug,
                description,
                parentCategoryId,
                status,
                displayOrder
            });
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(56, 189, 248, 0.15)';
                feedback.style.color = '#38bdf8';
                feedback.textContent = `Category '${updated.categoryId}' updated successfully.`;
            }
        } else {
            // Create
            if (!categoryId) {
                alert('Category ID is required for new categories.');
                return;
            }
            const created = await agentApi.createKnowledgeCategory({
                categoryId,
                name,
                slug,
                description,
                parentCategoryId,
                status,
                displayOrder
            });
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(16, 185, 129, 0.15)';
                feedback.style.color = '#34d399';
                feedback.textContent = `Category '${created.categoryId}' created successfully.`;
            }
            activeKbCategoryEditId = created.categoryId;
            document.getElementById('kb-category-edit-id').value = created.categoryId;
            document.getElementById('kb-category-id').disabled = true;
        }
        loadKnowledgeCategories();
    } catch (err) {
        alert('Failed to save category: ' + err.message);
    }
}

// -----------------------------------------------------------------------------
// Article Revisions & Version Comparison
// -----------------------------------------------------------------------------

export async function loadArticleRevisions(articleId) {
    const container = document.getElementById('kb-revisions-list');
    if (!container) return;

    if (!articleId) {
        container.innerHTML = '<div style="color: #64748b; font-size: 11px; padding: 8px;">Please select or save an article first.</div>';
        return;
    }

    try {
        container.innerHTML = '<div style="color: #64748b; font-size: 11px; padding: 8px;">Loading revisions...</div>';
        const page = await agentApi.getArticleRevisions(articleId, 0, 20);
        const revs = page?.content || [];

        if (revs.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; padding: 8px;">No revision snapshots recorded yet.</div>';
            return;
        }

        container.innerHTML = revs.map(r => {
            const dateStr = r.createdAt ? new Date(r.createdAt).toLocaleString() : 'N/A';
            const restoredNote = r.restoredFromRevision ? `<span style="font-size: 9px; color: #fbbf24;">(restored from rev #${r.restoredFromRevision})</span>` : '';
            return `
                <div class="kb-rev-item" data-rev-num="${r.revisionNumber}" style="background: #1e293b; border: 1px solid #334155; border-radius: 4px; padding: 8px 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <input type="checkbox" class="kb-diff-select-checkbox" value="${r.revisionNumber}" title="Select for comparison (choose 2)" />
                            <span style="font-weight: 700; font-size: 11px; color: #38bdf8;">Revision #${r.revisionNumber}</span>
                            <span style="font-size: 10px; color: #f8fafc;">${escapeHtml(r.title || '')}</span>
                            ${restoredNote}
                        </div>
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-size: 9px; color: #94a3b8;">${dateStr} by ${escapeHtml(r.authorName || r.authorId || 'System')}</span>
                            <button type="button" class="btn-restore-revision ticket-btn-secondary" data-rev-num="${r.revisionNumber}" style="font-size: 9px; padding: 2px 6px; color: #38bdf8;">Restore</button>
                        </div>
                    </div>
                    ${r.changeSummary ? `<div style="font-size: 10px; color: #94a3b8; margin-top: 4px;">Summary: ${escapeHtml(r.changeSummary)}</div>` : ''}
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-restore-revision').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                e.stopPropagation();
                const revNum = parseInt(btn.getAttribute('data-rev-num'), 10);
                restoreArticleRevisionAction(articleId, revNum);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; padding: 8px;">Failed to load revisions: ${escapeHtml(err.message)}</div>`;
    }
}

export async function restoreArticleRevisionAction(articleId, revisionNumber) {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!confirm(`Are you sure you want to restore Revision #${revisionNumber}? This will create a new incremented revision and update article content.`)) {
        return;
    }

    try {
        const restored = await agentApi.restoreArticleRevision(articleId, revisionNumber);
        alert(`Revision #${revisionNumber} successfully restored as new Revision #${restored.revisionNumber}!`);
        selectManagementArticle(articleId);
        loadArticleRevisions(articleId);
        loadKnowledgeBaseOverview();
    } catch (err) {
        alert('Failed to restore revision: ' + err.message);
    }
}

export async function compareArticleRevisionsAction() {
    if (!activeKbArticleId) {
        alert('Please select an article first.');
        return;
    }

    const checkboxes = document.querySelectorAll('.kb-diff-select-checkbox:checked');
    if (checkboxes.length !== 2) {
        alert('Please select exactly 2 revisions using the checkboxes to compare.');
        return;
    }

    const revNums = Array.from(checkboxes).map(cb => parseInt(cb.value, 10)).sort((a, b) => a - b);
    const sourceRev = revNums[0];
    const targetRev = revNums[1];

    const diffPanel = document.getElementById('kb-diff-panel');
    const diffTitle = document.getElementById('kb-diff-title');
    const diffContent = document.getElementById('kb-diff-content');

    if (!diffPanel || !diffContent) return;

    try {
        diffPanel.style.display = 'block';
        if (diffTitle) diffTitle.textContent = `Comparing Revision #${sourceRev} → Revision #${targetRev}`;
        diffContent.innerHTML = '<div style="color: #94a3b8;">Computing differences...</div>';

        const diff = await agentApi.compareArticleRevisions(activeKbArticleId, sourceRev, targetRev);

        let html = '';
        if (diff.titleChanged) {
            html += `<div style="margin-bottom: 6px;"><strong style="color: #38bdf8;">Title Changed:</strong><br><del style="color: #f87171;">${escapeHtml(diff.sourceTitle)}</del><br><ins style="color: #34d399;">${escapeHtml(diff.targetTitle)}</ins></div>`;
        }
        if (diff.summaryChanged) {
            html += `<div style="margin-bottom: 6px;"><strong style="color: #38bdf8;">Summary Changed:</strong><br><del style="color: #f87171;">${escapeHtml(diff.sourceSummary)}</del><br><ins style="color: #34d399;">${escapeHtml(diff.targetSummary)}</ins></div>`;
        }
        if (diff.categoryChanged) {
            html += `<div style="margin-bottom: 6px;"><strong style="color: #38bdf8;">Category Changed:</strong> ${escapeHtml(diff.sourceCategory || 'None')} → ${escapeHtml(diff.targetCategory || 'None')}</div>`;
        }
        if (diff.visibilityChanged) {
            html += `<div style="margin-bottom: 6px;"><strong style="color: #38bdf8;">Visibility Changed:</strong> ${escapeHtml(diff.sourceVisibility)} → ${escapeHtml(diff.targetVisibility)}</div>`;
        }

        html += `<div style="margin-top: 8px;"><strong style="color: #38bdf8;">Content Line Changes:</strong></div>`;
        if (diff.contentDiffLines && diff.contentDiffLines.length > 0) {
            html += `<div style="background: #0f172a; padding: 6px; border-radius: 4px; margin-top: 4px; font-size: 10px; max-height: 120px; overflow-y: auto;">` +
                diff.contentDiffLines.map(line => {
                    let color = '#94a3b8';
                    if (line.startsWith('+')) color = '#34d399';
                    else if (line.startsWith('-')) color = '#f87171';
                    return `<div style="color: ${color}; white-space: pre-wrap;">${escapeHtml(line)}</div>`;
                }).join('') +
                `</div>`;
        } else {
            html += `<div style="color: #94a3b8; font-size: 10px;">No content line differences detected.</div>`;
        }

        diffContent.innerHTML = html;
    } catch (err) {
        diffContent.innerHTML = `<div style="color: #f87171;">Failed to compare revisions: ${escapeHtml(err.message)}</div>`;
    }
}

// -----------------------------------------------------------------------------
// Publishing Approval Workflow
// -----------------------------------------------------------------------------

export function openSubmitApprovalModal() {
    if (!activeKbArticleId) {
        alert('Please select an article before submitting for approval.');
        return;
    }

    const modal = document.getElementById('modal-kb-approval-submit');
    const inputRevNum = document.getElementById('input-kb-submit-rev-num');
    const inputRevNotes = document.getElementById('input-kb-submit-notes');
    const inputReviewerId = document.getElementById('input-kb-submit-reviewer-id');

    if (modal) {
        modal.style.display = 'flex';
        // default to 1 if empty
        if (inputRevNum) inputRevNum.value = '1';
        if (inputRevNotes) inputRevNotes.value = '';
        if (inputReviewerId) inputReviewerId.value = '';
    }
}

export async function submitApprovalAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeKbArticleId) {
        alert('No active article selected.');
        return;
    }

    const inputRevNum = document.getElementById('input-kb-submit-rev-num');
    const inputRevNotes = document.getElementById('input-kb-submit-notes');
    const inputReviewerId = document.getElementById('input-kb-submit-reviewer-id');
    const modal = document.getElementById('modal-kb-approval-submit');

    const revisionNumber = parseInt(inputRevNum?.value || '1', 10);
    const reviewNotes = inputRevNotes?.value?.trim() || '';
    const requestedReviewerId = inputReviewerId?.value?.trim() || null;

    try {
        const created = await agentApi.submitArticleApproval(activeKbArticleId, {
            revisionNumber,
            requestedReviewerId,
            reviewNotes
        });

        alert(`Approval Request '${created.requestId}' submitted successfully for revision #${created.revisionNumber}!`);
        if (modal) modal.style.display = 'none';
        if (activeKbView === 'approvals') {
            loadApprovalRequests();
        }
    } catch (err) {
        alert('Failed to submit approval request: ' + err.message);
    }
}

export async function loadApprovalRequests() {
    const container = document.getElementById('kb-approvals-container');
    const filterState = document.getElementById('kb-filter-approval-state')?.value || null;
    if (!container) return;

    try {
        container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">Loading approval requests...</div>';
        const page = await agentApi.getArticleApprovalRequests(filterState || null, 0, 20);
        const list = page?.content || [];

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 24px;">No approval requests found for this filter.</div>';
            return;
        }

        container.innerHTML = list.map(req => {
            const isPending = req.workflowState === 'PENDING_REVIEW';
            const isApproved = req.workflowState === 'APPROVED';
            const isRejected = req.workflowState === 'REJECTED';
            let stateBg = '#334155';
            let stateColor = '#94a3b8';
            if (isPending) { stateBg = '#78350f'; stateColor = '#fbbf24'; }
            else if (isApproved) { stateBg = '#065f46'; stateColor = '#34d399'; }
            else if (isRejected) { stateBg = '#7f1d1d'; stateColor = '#f87171'; }

            const dateStr = req.createdAt ? new Date(req.createdAt).toLocaleString() : 'N/A';

            return `
                <div class="kb-approval-item" data-request-id="${escapeHtml(req.requestId)}" style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px 12px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 4px;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8;">${escapeHtml(req.requestId)}</span>
                        <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: ${stateBg}; color: ${stateColor}; font-weight: 600;">
                            ${escapeHtml(req.workflowState)}
                        </span>
                    </div>
                    <div style="font-size: 11px; color: #f8fafc; font-weight: 600; margin-bottom: 2px;">Article: ${escapeHtml(req.articleId)} (Rev #${req.revisionNumber})</div>
                    <div style="display: flex; justify-content: space-between; font-size: 9px; color: #64748b; margin-top: 4px;">
                        <span>Req by: ${escapeHtml(req.requestingUserName || req.requestingUserId || 'Staff')}</span>
                        <span>${dateStr}</span>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.kb-approval-item').forEach(item => {
            item.addEventListener('click', () => {
                const reqId = item.getAttribute('data-request-id');
                selectApprovalRequestForReview(reqId);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; padding: 12px;">Failed to load approval requests: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectApprovalRequestForReview(requestId) {
    activeKbApprovalRequestId = requestId;
    const detailContent = document.getElementById('kb-approval-detail-content');
    const actionsPanel = document.getElementById('kb-approval-actions-panel');
    const badgeState = document.getElementById('badge-kb-approval-state');
    const reasonContainer = document.getElementById('kb-rejection-reason-container');
    const feedback = document.getElementById('kb-approval-feedback');

    if (!detailContent) return;

    try {
        const req = await agentApi.getArticleApprovalRequestDetail(requestId);
        if (!req) return;

        if (badgeState) {
            badgeState.textContent = req.workflowState;
            badgeState.style.background = req.workflowState === 'APPROVED' ? '#065f46' : req.workflowState === 'PENDING_REVIEW' ? '#78350f' : '#7f1d1d';
            badgeState.style.color = req.workflowState === 'APPROVED' ? '#34d399' : req.workflowState === 'PENDING_REVIEW' ? '#fbbf24' : '#f87171';
        }

        const dateStr = req.createdAt ? new Date(req.createdAt).toLocaleString() : 'N/A';
        const decDateStr = req.decisionTimestamp ? new Date(req.decisionTimestamp).toLocaleString() : null;

        let html = `
            <div style="background: #0f172a; padding: 10px; border-radius: 6px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px;">
                    <span style="font-size: 11px; color: #94a3b8;">Request ID:</span>
                    <span style="font-size: 11px; font-weight: 700; color: #38bdf8;">${escapeHtml(req.requestId)}</span>
                </div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px;">
                    <span style="font-size: 11px; color: #94a3b8;">Article Target:</span>
                    <span style="font-size: 11px; color: #f8fafc; font-weight: 600;">${escapeHtml(req.articleId)} (Rev #${req.revisionNumber})</span>
                </div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px;">
                    <span style="font-size: 11px; color: #94a3b8;">Requestor:</span>
                    <span style="font-size: 11px; color: #f8fafc;">${escapeHtml(req.requestingUserName || req.requestingUserId || 'Staff')}</span>
                </div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 6px;">
                    <span style="font-size: 11px; color: #94a3b8;">Submitted At:</span>
                    <span style="font-size: 10px; color: #94a3b8;">${dateStr}</span>
                </div>
                ${req.reviewComments ? `<div style="margin-top: 6px; font-size: 11px; color: #cbd5e1; border-top: 1px dashed #334155; padding-top: 6px;"><strong>Requestor Notes:</strong> ${escapeHtml(req.reviewComments)}</div>` : ''}
                ${decDateStr ? `
                    <div style="margin-top: 8px; padding-top: 8px; border-top: 1px solid #334155; font-size: 10px; color: #94a3b8;">
                        <div>Decision by: <strong style="color: #f8fafc;">${escapeHtml(req.decisionMakerId || 'Staff')}</strong> at ${decDateStr}</div>
                        ${req.rejectionReason ? `<div style="color: #f87171; margin-top: 2px;">Rejection Reason: ${escapeHtml(req.rejectionReason)}</div>` : ''}
                    </div>
                ` : ''}
            </div>
        `;

        detailContent.innerHTML = html;

        if (actionsPanel) {
            const isPending = req.workflowState === 'PENDING_REVIEW';
            actionsPanel.style.display = isPending ? 'block' : 'none';
        }
        if (reasonContainer) reasonContainer.style.display = 'none';
        if (feedback) feedback.style.display = 'none';
    } catch (err) {
        alert('Failed to load approval request details: ' + err.message);
    }
}

export async function approveApprovalRequestAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeKbApprovalRequestId) {
        alert('No approval request selected.');
        return;
    }

    const comments = document.getElementById('kb-review-comments')?.value?.trim();
    const feedback = document.getElementById('kb-approval-feedback');

    try {
        const approved = await agentApi.approveArticleRequest(activeKbApprovalRequestId, {
            decision: 'APPROVE',
            comments
        });

        alert(`Approval Request '${approved.requestId}' approved! Exact revision #${approved.revisionNumber} is now published.`);
        selectApprovalRequestForReview(approved.requestId);
        loadApprovalRequests();
        loadKnowledgeBaseOverview();
    } catch (err) {
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(239, 68, 68, 0.15)';
            feedback.style.color = '#f87171';
            feedback.textContent = err.message;
        } else {
            alert('Approval failed: ' + err.message);
        }
    }
}

export async function rejectApprovalRequestAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeKbApprovalRequestId) {
        alert('No approval request selected.');
        return;
    }

    const reasonContainer = document.getElementById('kb-rejection-reason-container');
    const reasonInput = document.getElementById('kb-rejection-reason');
    const comments = document.getElementById('kb-review-comments')?.value?.trim();
    const feedback = document.getElementById('kb-approval-feedback');

    // If reason container was not visible, show it and focus input
    if (reasonContainer && reasonContainer.style.display === 'none') {
        reasonContainer.style.display = 'block';
        if (reasonInput) reasonInput.focus();
        return;
    }

    const rejectionReason = reasonInput?.value?.trim();
    if (!rejectionReason) {
        alert('Please enter a rejection reason.');
        if (reasonInput) reasonInput.focus();
        return;
    }

    try {
        const rejected = await agentApi.rejectArticleRequest(activeKbApprovalRequestId, {
            decision: 'REJECT',
            rejectionReason,
            comments
        });

        alert(`Approval Request '${rejected.requestId}' rejected.`);
        selectApprovalRequestForReview(rejected.requestId);
        loadApprovalRequests();
    } catch (err) {
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(239, 68, 68, 0.15)';
            feedback.style.color = '#f87171';
            feedback.textContent = err.message;
        } else {
            alert('Rejection failed: ' + err.message);
        }
    }
}

export async function withdrawApprovalRequestAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    if (!activeKbApprovalRequestId) {
        alert('No approval request selected.');
        return;
    }

    if (!confirm('Are you sure you want to withdraw this approval request?')) {
        return;
    }

    try {
        const withdrawn = await agentApi.withdrawArticleRequest(activeKbApprovalRequestId);
        alert(`Approval Request '${withdrawn.requestId}' withdrawn.`);
        selectApprovalRequestForReview(withdrawn.requestId);
        loadApprovalRequests();
    } catch (err) {
        alert('Withdraw failed: ' + err.message);
    }
}

// =============================================================================
// MODULE 58: ROLE-SPECIFIC HELP CENTER & CONTEXTUAL KNOWLEDGE DISCOVERY
// =============================================================================

let activeKbContextMappingId = null;

export async function loadKbContextMappings() {
    const container = document.getElementById('kb-context-mappings-container');
    const filterSelect = document.getElementById('kb-filter-mapping-context');
    if (!container) return;

    try {
        const contextFilter = filterSelect ? filterSelect.value.trim() : '';
        const mappings = await agentApi.getContextMappings(contextFilter || undefined);

        if (!mappings || mappings.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 20px;">No context mappings found.</div>';
            return;
        }

        container.innerHTML = mappings.map(m => {
            const statusBg = m.active ? 'rgba(34, 197, 94, 0.2)' : 'rgba(148, 163, 184, 0.2)';
            const statusColor = m.active ? '#4ade80' : '#94a3b8';
            const statusText = m.active ? 'ACTIVE' : 'INACTIVE';
            return `
                <div class="kb-mapping-item" data-mapping-id="${escapeHtml(m.mappingId)}" style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; gap: 4px; cursor: pointer;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <span style="font-weight: 700; font-size: 11px; color: #38bdf8;">${escapeHtml(m.contextId)} &rarr; ${escapeHtml(m.articleId)}</span>
                        <div style="display: flex; gap: 6px; align-items: center;">
                            <span style="font-size: 9px; padding: 1px 6px; border-radius: 3px; background: ${statusBg}; color: ${statusColor}; font-weight: 600;">${statusText}</span>
                            <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #0369a1; color: #e0f2fe;">wt: ${m.priorityWeight || 50}</span>
                        </div>
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; font-size: 10px; color: #94a3b8;">
                        <span>Target Role: <strong style="color: #cbd5e1;">${escapeHtml(m.targetRole || 'ALL')}</strong></span>
                        <span style="font-size: 9px; color: #64748b;">ID: ${escapeHtml(m.mappingId)}</span>
                    </div>
                    ${m.description ? `<div style="font-size: 10px; color: #64748b; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(m.description)}</div>` : ''}
                    <div style="display: flex; justify-content: flex-end; gap: 6px; margin-top: 4px; border-top: 1px dashed #1e293b; padding-top: 4px;">
                        <button type="button" class="btn-toggle-mapping-status ticket-btn-secondary" data-mapping-id="${escapeHtml(m.mappingId)}" data-active="${m.active ? 'true' : 'false'}" style="font-size: 9px; padding: 1px 5px;">
                            ${m.active ? 'Deactivate' : 'Activate'}
                        </button>
                        <button type="button" class="btn-edit-mapping ticket-btn-secondary" data-mapping-id="${escapeHtml(m.mappingId)}" style="font-size: 9px; padding: 1px 5px;">
                            Edit
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        // Wire edit clicks and toggle clicks
        container.querySelectorAll('.btn-edit-mapping').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const mappingId = btn.getAttribute('data-mapping-id');
                selectContextMappingForEdit(mappingId);
            });
        });

        container.querySelectorAll('.btn-toggle-mapping-status').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const mappingId = btn.getAttribute('data-mapping-id');
                const isCurrentlyActive = btn.getAttribute('data-active') === 'true';
                toggleKbContextMappingStatusAction(mappingId, isCurrentlyActive);
            });
        });

        container.querySelectorAll('.kb-mapping-item').forEach(el => {
            el.addEventListener('click', () => {
                const mappingId = el.getAttribute('data-mapping-id');
                selectContextMappingForEdit(mappingId);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 12px;">Failed to load context mappings: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectContextMappingForEdit(mappingId) {
    try {
        const mapping = await agentApi.getContextMappingDetail(mappingId);
        if (!mapping) return;

        activeKbContextMappingId = mapping.mappingId;

        const editId = document.getElementById('kb-mapping-edit-id');
        const contextSelect = document.getElementById('kb-mapping-context-id');
        const articleInput = document.getElementById('kb-mapping-article-id');
        const roleInput = document.getElementById('kb-mapping-target-role');
        const priorityInput = document.getElementById('kb-mapping-priority');
        const descInput = document.getElementById('kb-mapping-desc');
        const titleEl = document.getElementById('kb-mapping-form-title');
        const btnDelete = document.getElementById('btn-kb-delete-mapping');
        const feedback = document.getElementById('kb-mapping-feedback');

        if (editId) editId.value = mapping.mappingId;
        if (contextSelect) contextSelect.value = mapping.contextId;
        if (articleInput) {
            articleInput.value = mapping.articleId;
            articleInput.disabled = true; // article ID is immutable on edit
        }
        if (roleInput) roleInput.value = mapping.targetRole || '';
        if (priorityInput) priorityInput.value = mapping.priorityWeight || 50;
        if (descInput) descInput.value = mapping.description || '';
        if (titleEl) titleEl.textContent = `Edit Mapping: ${mapping.mappingId}`;
        if (btnDelete) btnDelete.style.display = 'inline-block';
        if (feedback) feedback.style.display = 'none';
    } catch (err) {
        alert('Failed to load mapping detail: ' + err.message);
    }
}

export function resetKbContextMappingForm() {
    activeKbContextMappingId = null;
    const editId = document.getElementById('kb-mapping-edit-id');
    const contextSelect = document.getElementById('kb-mapping-context-id');
    const articleInput = document.getElementById('kb-mapping-article-id');
    const roleInput = document.getElementById('kb-mapping-target-role');
    const priorityInput = document.getElementById('kb-mapping-priority');
    const descInput = document.getElementById('kb-mapping-desc');
    const titleEl = document.getElementById('kb-mapping-form-title');
    const btnDelete = document.getElementById('btn-kb-delete-mapping');
    const feedback = document.getElementById('kb-mapping-feedback');

    if (editId) editId.value = '';
    if (contextSelect) contextSelect.value = 'SUPPORT_TICKET';
    if (articleInput) {
        articleInput.value = '';
        articleInput.disabled = false;
    }
    if (roleInput) roleInput.value = '';
    if (priorityInput) priorityInput.value = 75;
    if (descInput) descInput.value = '';
    if (titleEl) titleEl.textContent = 'Create Context Mapping';
    if (btnDelete) btnDelete.style.display = 'none';
    if (feedback) feedback.style.display = 'none';
}

export async function saveKbContextMappingAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const editId = document.getElementById('kb-mapping-edit-id')?.value?.trim();
    const contextId = document.getElementById('kb-mapping-context-id')?.value?.trim();
    const articleId = document.getElementById('kb-mapping-article-id')?.value?.trim();
    const targetRole = document.getElementById('kb-mapping-target-role')?.value?.trim();
    const priorityWeight = parseInt(document.getElementById('kb-mapping-priority')?.value || '50', 10);
    const description = document.getElementById('kb-mapping-desc')?.value?.trim();
    const feedback = document.getElementById('kb-mapping-feedback');

    if (!contextId) {
        alert('Application context is required.');
        return;
    }
    if (!editId && !articleId) {
        alert('Article ID is required.');
        return;
    }

    try {
        if (editId) {
            await agentApi.updateContextMapping(editId, {
                contextId,
                targetRole: targetRole || null,
                priorityWeight,
                description: description || null
            });
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(34, 197, 94, 0.15)';
                feedback.style.color = '#4ade80';
                feedback.textContent = `Mapping ${editId} updated successfully.`;
            }
        } else {
            const created = await agentApi.createContextMapping({
                contextId,
                articleId,
                targetRole: targetRole || null,
                priorityWeight,
                description: description || null
            });
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(34, 197, 94, 0.15)';
                feedback.style.color = '#4ade80';
                feedback.textContent = `Mapping ${created.mappingId} created successfully.`;
            }
            resetKbContextMappingForm();
        }
        loadKbContextMappings();
    } catch (err) {
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(239, 68, 68, 0.15)';
            feedback.style.color = '#f87171';
            feedback.textContent = err.message;
        } else {
            alert('Save failed: ' + err.message);
        }
    }
}

export async function deleteKbContextMappingAction(mappingId) {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const idToDelete = mappingId || activeKbContextMappingId || document.getElementById('kb-mapping-edit-id')?.value?.trim();
    if (!idToDelete) {
        alert('No mapping selected for deletion.');
        return;
    }

    if (!confirm(`Are you sure you want to delete context mapping ${idToDelete}?`)) {
        return;
    }

    try {
        await agentApi.deleteContextMapping(idToDelete);
        alert(`Mapping ${idToDelete} deleted successfully.`);
        resetKbContextMappingForm();
        loadKbContextMappings();
    } catch (err) {
        alert('Failed to delete mapping: ' + err.message);
    }
}

export async function toggleKbContextMappingStatusAction(mappingId, currentStatus) {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    try {
        const nextActive = !currentStatus;
        await agentApi.updateContextMappingStatus(mappingId, nextActive);
        loadKbContextMappings();
    } catch (err) {
        alert('Failed to toggle status: ' + err.message);
    }
}

export function openContextualHelpDrawer(targetContext) {
    const drawer = document.getElementById('drawer-contextual-help');
    const selectTarget = document.getElementById('select-context-help-target');
    if (!drawer) return;

    if (targetContext && selectTarget) {
        selectTarget.value = targetContext;
    }
    drawer.style.display = 'flex';
    loadContextualHelpArticles();
}

export function closeContextualHelpDrawer() {
    const drawer = document.getElementById('drawer-contextual-help');
    if (drawer) drawer.style.display = 'none';
}

export async function loadContextualHelpArticles() {
    const container = document.getElementById('context-help-results-container');
    const selectContext = document.getElementById('select-context-help-target');
    const inputTopic = document.getElementById('input-context-help-topic');
    const badgeFallback = document.getElementById('badge-context-fallback');

    if (!container) return;

    const contextId = selectContext ? selectContext.value : 'SUPPORT_TICKET';
    const topic = inputTopic ? inputTopic.value.trim() : '';

    container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">Discovering relevant guidance...</div>';

    try {
        const discovery = await agentApi.getContextualArticles(contextId, topic || undefined);
        const results = discovery?.results || [];

        if (badgeFallback) {
            if (discovery?.isFallback) {
                badgeFallback.style.display = 'block';
                badgeFallback.textContent = `ℹ️ ${discovery.fallbackReason || 'Showing role-recommended articles because no direct mapping exists for this context.'}`;
            } else {
                badgeFallback.style.display = 'none';
            }
        }

        if (results.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 20px;">No articles found for this context.</div>';
            return;
        }

        container.innerHTML = results.map(item => {
            const scoreColor = item.relevanceScore >= 80 ? '#4ade80' : item.relevanceScore >= 50 ? '#38bdf8' : '#fbbf24';
            return `
                <div class="kb-discovery-result" data-article-id="${escapeHtml(item.articleId)}" style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; flex-direction: column; gap: 4px;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start;">
                        <span style="font-weight: 700; font-size: 12px; color: #38bdf8;">${escapeHtml(item.title)}</span>
                        <span style="font-size: 10px; font-weight: 700; color: ${scoreColor}; background: rgba(15, 23, 42, 0.8); border: 1px solid ${scoreColor}; padding: 1px 6px; border-radius: 4px;">
                            ${item.relevanceScore}% Match
                        </span>
                    </div>
                    <div style="font-size: 11px; color: #cbd5e1; line-height: 1.4;">
                        ${escapeHtml(item.summary || '')}
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 4px; font-size: 9px; color: #94a3b8;">
                        <span style="color: #60a5fa;">💡 ${escapeHtml(item.matchReason || 'Direct context match')}</span>
                        <div style="display: flex; gap: 4px; align-items: center;">
                            ${item.categoryName ? `<span style="background: #1e293b; padding: 1px 5px; border-radius: 3px; border: 1px solid #334155;">${escapeHtml(item.categoryName)}</span>` : ''}
                            <button type="button" class="btn-read-context-article ticket-btn-primary" data-article-id="${escapeHtml(item.articleId)}" data-slug="${escapeHtml(item.slug || '')}" style="font-size: 9px; padding: 2px 8px;">
                                Read Article &rarr;
                            </button>
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-read-context-article').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const articleId = btn.getAttribute('data-article-id');
                const slug = btn.getAttribute('data-slug');
                openArticleReaderFromContextHelp(slug || articleId);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 12px;">Failed to discover contextual articles: ${escapeHtml(err.message)}</div>`;
    }
}

export function openArticleReaderFromContextHelp(slugOrId) {
    closeContextualHelpDrawer();
    const tabNavKb = document.getElementById('tab-nav-knowledge-base');
    const subtabReader = document.getElementById('kb-subtab-reader');
    if (tabNavKb) tabNavKb.click();
    if (subtabReader) subtabReader.click();
    if (typeof viewPublishedArticleDetail === 'function' && slugOrId) {
        viewPublishedArticleDetail(slugOrId);
    }
}

// ============================================================================
// MODULE 59: GUIDED TROUBLESHOOTING, SELF-SERVICE RESOLUTION & DEFLECTION
// ============================================================================
let activeTroubleshootingFlowEditId = null;
let activeTroubleshootingSession = null;
let selectedTroubleshootingOptionKey = null;
let cachedTroubleshootingFlows = [];

export async function loadTroubleshootingFlows() {
    const container = document.getElementById('ts-flows-container');
    const flowSelect = document.getElementById('select-troubleshooter-flow');
    if (!container) return;

    try {
        const search = document.getElementById('ts-filter-search')?.value?.trim();
        const context = document.getElementById('ts-filter-context')?.value;
        const lifecycleState = document.getElementById('ts-filter-state')?.value;

        const params = {};
        if (search) params.search = search;
        if (context) params.context = context;
        if (lifecycleState) params.lifecycleState = lifecycleState;

        const flows = await agentApi.getAdminTroubleshootingFlows(params);
        cachedTroubleshootingFlows = Array.isArray(flows) ? flows : [];

        if (flowSelect) {
            const publishedFlows = cachedTroubleshootingFlows.filter(f => f.lifecycleState === 'PUBLISHED');
            flowSelect.innerHTML = '<option value="">Select a troubleshooting flow...</option>' + 
                publishedFlows.map(f => `<option value="${escapeHtml(f.flowId)}">${escapeHtml(f.title)} (${escapeHtml(f.issueType || 'GENERAL')})</option>`).join('');
        }

        if (cachedTroubleshootingFlows.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">No troubleshooting flows found.</div>';
            return;
        }

        container.innerHTML = cachedTroubleshootingFlows.map(f => {
            const stateColor = f.lifecycleState === 'PUBLISHED' ? '#4ade80' : f.lifecycleState === 'DRAFT' ? '#fbbf24' : '#94a3b8';
            let nodeCount = 0;
            try {
                const parsed = typeof f.nodesJson === 'string' ? JSON.parse(f.nodesJson) : f.nodes;
                nodeCount = Array.isArray(parsed) ? parsed.length : 0;
            } catch (_) {}

            return `
                <div class="ts-flow-card" data-flow-id="${escapeHtml(f.flowId)}" style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px; display: flex; flex-direction: column; gap: 4px;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start;">
                        <span style="font-weight: 700; font-size: 12px; color: #c084fc;">${escapeHtml(f.title)}</span>
                        <span style="font-size: 9px; font-weight: 700; color: ${stateColor}; border: 1px solid ${stateColor}; padding: 1px 6px; border-radius: 4px;">
                            ${escapeHtml(f.lifecycleState)}
                        </span>
                    </div>
                    <div style="font-size: 10px; color: #94a3b8;">
                        ID: <code style="color: #38bdf8;">${escapeHtml(f.flowId)}</code> | Ver: v${f.flowVersion || 1} | Nodes: ${nodeCount}
                    </div>
                    <div style="font-size: 11px; color: #cbd5e1; line-height: 1.4;">
                        ${escapeHtml(f.description || 'No description provided.')}
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 6px;">
                        <span style="font-size: 9px; color: #64748b;">Issue: ${escapeHtml(f.issueType || 'GENERAL')} | Context: ${escapeHtml(f.applicableContext || 'ALL')}</span>
                        <div style="display: flex; gap: 4px;">
                            <button type="button" class="btn-edit-ts-flow ticket-btn-secondary" data-flow-id="${escapeHtml(f.flowId)}" style="font-size: 9px; padding: 2px 6px;">
                                ✏️ Edit
                            </button>
                            ${f.lifecycleState === 'PUBLISHED' ? `
                                <button type="button" class="btn-run-ts-flow ticket-btn-primary" data-flow-id="${escapeHtml(f.flowId)}" style="font-size: 9px; padding: 2px 8px; background: #9333ea;">
                                    ▶ Run
                                </button>
                            ` : ''}
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-edit-ts-flow').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                selectTroubleshootingFlowForEdit(btn.getAttribute('data-flow-id'));
            });
        });

        container.querySelectorAll('.btn-run-ts-flow').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                openTroubleshooterRunner(btn.getAttribute('data-flow-id'));
            });
        });

    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px; padding: 12px;">Failed to load troubleshooting flows: ${escapeHtml(err.message)}</div>`;
    }
}

export async function selectTroubleshootingFlowForEdit(flowId) {
    if (!flowId) return;
    try {
        const flow = await agentApi.getAdminTroubleshootingFlow(flowId);
        activeTroubleshootingFlowEditId = flow.flowId;

        const elTitle = document.getElementById('ts-flow-form-title');
        if (elTitle) elTitle.textContent = `Edit Flow: ${flow.flowId}`;

        const inputId = document.getElementById('ts-flow-id');
        if (inputId) {
            inputId.value = flow.flowId;
            inputId.disabled = true;
        }

        const inputEntry = document.getElementById('ts-flow-entry-node');
        if (inputEntry) inputEntry.value = flow.entryNodeId || '';

        const inputTitle = document.getElementById('ts-flow-title');
        if (inputTitle) inputTitle.value = flow.title || '';

        const selectIssue = document.getElementById('ts-flow-issue');
        if (selectIssue) selectIssue.value = flow.issueType || 'AUTHENTICATION';

        const selectContext = document.getElementById('ts-flow-context');
        if (selectContext) selectContext.value = flow.applicableContext || 'USER_PROFILE';

        const inputRole = document.getElementById('ts-flow-role');
        if (inputRole) inputRole.value = flow.targetRole || 'ALL';

        const inputDesc = document.getElementById('ts-flow-desc');
        if (inputDesc) inputDesc.value = flow.description || '';

        const inputNodes = document.getElementById('ts-flow-nodes-json');
        if (inputNodes) {
            let formattedJson = flow.nodesJson;
            try {
                const parsed = typeof flow.nodesJson === 'string' ? JSON.parse(flow.nodesJson) : flow.nodesJson;
                formattedJson = JSON.stringify(parsed, null, 2);
            } catch (_) {}
            inputNodes.value = formattedJson || '';
        }

        const feedback = document.getElementById('ts-flow-feedback');
        if (feedback) feedback.style.display = 'none';

        if (isQualityAuditor()) {
            const btnSave = document.getElementById('btn-ts-save-flow');
            const btnPublish = document.getElementById('btn-ts-publish-flow');
            const btnArchive = document.getElementById('btn-ts-archive-flow');
            if (btnSave) btnSave.disabled = true;
            if (btnPublish) btnPublish.disabled = true;
            if (btnArchive) btnArchive.disabled = true;
        }
    } catch (err) {
        alert('Failed to load flow details: ' + err.message);
    }
}

export function resetTroubleshootingFlowForm() {
    activeTroubleshootingFlowEditId = null;
    const elTitle = document.getElementById('ts-flow-form-title');
    if (elTitle) elTitle.textContent = 'Create Troubleshooting Flow';

    const inputId = document.getElementById('ts-flow-id');
    if (inputId) {
        inputId.value = '';
        inputId.disabled = false;
    }

    const inputEntry = document.getElementById('ts-flow-entry-node');
    if (inputEntry) inputEntry.value = 'node-start';

    const inputTitle = document.getElementById('ts-flow-title');
    if (inputTitle) inputTitle.value = '';

    const selectIssue = document.getElementById('ts-flow-issue');
    if (selectIssue) selectIssue.value = 'AUTHENTICATION';

    const selectContext = document.getElementById('ts-flow-context');
    if (selectContext) selectContext.value = 'USER_PROFILE';

    const inputRole = document.getElementById('ts-flow-role');
    if (inputRole) inputRole.value = 'ALL';

    const inputDesc = document.getElementById('ts-flow-desc');
    if (inputDesc) inputDesc.value = '';

    const defaultNodes = [
        {
            "nodeId": "node-start",
            "nodeType": "QUESTION",
            "title": "Initial Diagnostic Check",
            "instruction": "Please confirm the primary symptom you are experiencing.",
            "questionText": "What best describes your issue?",
            "options": [
                { "key": "opt-1", "label": "I cannot sign in", "targetNodeId": "node-check-credentials" },
                { "key": "opt-2", "label": "I did not receive an MFA code", "targetNodeId": "node-check-mfa" }
            ]
        },
        {
            "nodeId": "node-check-credentials",
            "nodeType": "ACTION_GUIDANCE",
            "title": "Reset Password Step",
            "instruction": "Attempt password recovery via the forgot password link.",
            "options": [
                { "key": "opt-resolved", "label": "This fixed it", "targetNodeId": "node-resolved" },
                { "key": "opt-need-help", "label": "Still unable to sign in", "targetNodeId": "node-escalate" }
            ]
        },
        {
            "nodeId": "node-check-mfa",
            "nodeType": "ARTICLE_REFERENCE",
            "title": "Troubleshoot Authenticator App",
            "instruction": "Verify your device time synchronization and review our authenticator guide.",
            "articleId": "ART-AUTH-001",
            "options": [
                { "key": "opt-resolved", "label": "Time sync fixed it", "targetNodeId": "node-resolved" },
                { "key": "opt-need-help", "label": "Still failing", "targetNodeId": "node-escalate" }
            ]
        },
        {
            "nodeId": "node-resolved",
            "nodeType": "RESOLVED",
            "title": "Issue Resolved",
            "instruction": "Glad your issue is resolved!",
            "isTerminal": true
        },
        {
            "nodeId": "node-escalate",
            "nodeType": "ESCALATION",
            "title": "Escalate to Support Specialist",
            "instruction": "We will escalate this to a specialist for further investigation.",
            "isTerminal": true
        }
    ];

    const inputNodes = document.getElementById('ts-flow-nodes-json');
    if (inputNodes) inputNodes.value = JSON.stringify(defaultNodes, null, 2);

    const feedback = document.getElementById('ts-flow-feedback');
    if (feedback) feedback.style.display = 'none';

    const btnSave = document.getElementById('btn-ts-save-flow');
    const btnPublish = document.getElementById('btn-ts-publish-flow');
    const btnArchive = document.getElementById('btn-ts-archive-flow');
    if (btnSave) btnSave.disabled = false;
    if (btnPublish) btnPublish.disabled = false;
    if (btnArchive) btnArchive.disabled = false;
}

export async function saveTroubleshootingFlowAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }

    const flowId = document.getElementById('ts-flow-id')?.value?.trim();
    const entryNodeId = document.getElementById('ts-flow-entry-node')?.value?.trim();
    const title = document.getElementById('ts-flow-title')?.value?.trim();
    const issueType = document.getElementById('ts-flow-issue')?.value;
    const applicableContext = document.getElementById('ts-flow-context')?.value;
    const targetRole = document.getElementById('ts-flow-role')?.value?.trim() || 'ALL';
    const description = document.getElementById('ts-flow-desc')?.value?.trim();
    const nodesJsonRaw = document.getElementById('ts-flow-nodes-json')?.value?.trim();

    if (!flowId || !entryNodeId || !title) {
        alert('Flow ID, Entry Node ID, and Title are required.');
        return;
    }

    let parsedNodes;
    try {
        parsedNodes = JSON.parse(nodesJsonRaw);
        if (!Array.isArray(parsedNodes)) {
            throw new Error('Flow nodes definition must be a JSON array of node objects.');
        }
    } catch (e) {
        alert('Invalid JSON in nodes definition: ' + e.message);
        return;
    }

    const feedback = document.getElementById('ts-flow-feedback');

    try {
        if (activeTroubleshootingFlowEditId) {
            const updatePayload = {
                title,
                description,
                issueType,
                applicableContext,
                targetRole,
                entryNodeId,
                nodes: parsedNodes
            };
            const updated = await agentApi.updateTroubleshootingFlow(activeTroubleshootingFlowEditId, updatePayload);
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(34, 197, 94, 0.15)';
                feedback.style.color = '#4ade80';
                feedback.textContent = `Flow ${updated.flowId} updated successfully (v${updated.flowVersion}).`;
            }
        } else {
            const createPayload = {
                flowId,
                title,
                description,
                issueType,
                applicableContext,
                targetRole,
                entryNodeId,
                nodes: parsedNodes
            };
            const created = await agentApi.createTroubleshootingFlow(createPayload);
            activeTroubleshootingFlowEditId = created.flowId;
            const inputId = document.getElementById('ts-flow-id');
            if (inputId) inputId.disabled = true;
            if (feedback) {
                feedback.style.display = 'block';
                feedback.style.background = 'rgba(34, 197, 94, 0.15)';
                feedback.style.color = '#4ade80';
                feedback.textContent = `Flow ${created.flowId} created successfully.`;
            }
        }
        loadTroubleshootingFlows();
    } catch (err) {
        if (feedback) {
            feedback.style.display = 'block';
            feedback.style.background = 'rgba(239, 68, 68, 0.15)';
            feedback.style.color = '#f87171';
            feedback.textContent = 'Save failed: ' + err.message;
        } else {
            alert('Save failed: ' + err.message);
        }
    }
}

export async function validateTroubleshootingFlowAction() {
    const flowId = activeTroubleshootingFlowEditId || document.getElementById('ts-flow-id')?.value?.trim();
    if (!flowId) {
        alert('Please enter or select a flow to validate.');
        return;
    }

    const feedback = document.getElementById('ts-flow-feedback');
    try {
        const result = await agentApi.validateTroubleshootingFlow(flowId);
        if (feedback) {
            feedback.style.display = 'block';
            if (result.valid) {
                feedback.style.background = 'rgba(34, 197, 94, 0.15)';
                feedback.style.color = '#4ade80';
                feedback.textContent = `✓ Validation Passed! Reachable nodes: ${result.reachableNodesCount || 0}. Flow has valid terminal path and no infinite cycles.`;
            } else {
                feedback.style.background = 'rgba(239, 68, 68, 0.15)';
                feedback.style.color = '#f87171';
                feedback.innerHTML = `<strong>Validation Failed:</strong><br/>` + (result.errors || []).map(e => `• ${escapeHtml(e)}`).join('<br/>');
            }
        }
    } catch (err) {
        alert('Validation check failed: ' + err.message);
    }
}

export async function publishTroubleshootingFlowAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }
    const flowId = activeTroubleshootingFlowEditId || document.getElementById('ts-flow-id')?.value?.trim();
    if (!flowId) {
        alert('Please select a flow to publish.');
        return;
    }
    try {
        const res = await agentApi.publishTroubleshootingFlow(flowId);
        alert(`Flow ${res.flowId} published successfully.`);
        loadTroubleshootingFlows();
    } catch (err) {
        alert('Publish failed: ' + err.message);
    }
}

export async function archiveTroubleshootingFlowAction() {
    if (isQualityAuditor()) {
        alert('Support Quality Auditors have read-only access. (Auditor Zero-Mutation Guard enforced)');
        return;
    }
    const flowId = activeTroubleshootingFlowEditId || document.getElementById('ts-flow-id')?.value?.trim();
    if (!flowId) {
        alert('Please select a flow to archive.');
        return;
    }
    if (!confirm(`Are you sure you want to archive flow ${flowId}?`)) return;
    try {
        const res = await agentApi.archiveTroubleshootingFlow(flowId);
        alert(`Flow ${res.flowId} archived.`);
        loadTroubleshootingFlows();
    } catch (err) {
        alert('Archive failed: ' + err.message);
    }
}

export async function loadDeflectionMetrics() {
    try {
        const metrics = await agentApi.getSupportDeflectionMetrics();
        const elTotal = document.getElementById('ts-metric-total');
        const elCompleted = document.getElementById('ts-metric-completed');
        const elDeflected = document.getElementById('ts-metric-deflected');
        const elUnresolved = document.getElementById('ts-metric-unresolved');
        const elEscalated = document.getElementById('ts-metric-escalated');
        const elRate = document.getElementById('ts-metric-rate');

        if (elTotal) elTotal.textContent = metrics.totalSessions ?? 0;
        if (elCompleted) elCompleted.textContent = metrics.completedSessions ?? 0;
        if (elDeflected) elDeflected.textContent = metrics.deflectedSessions ?? 0;
        if (elUnresolved) elUnresolved.textContent = metrics.unresolvedSessions ?? 0;
        if (elEscalated) elEscalated.textContent = metrics.escalatedSessions ?? 0;
        if (elRate) elRate.textContent = `${(metrics.deflectionRate ?? 0).toFixed(1)}%`;
    } catch (err) {
        console.warn('Failed to load deflection metrics', err);
    }
}

export function openTroubleshooterRunner(flowId) {
    const drawer = document.getElementById('drawer-troubleshooter');
    if (!drawer) return;
    drawer.style.display = 'flex';

    if (flowId) {
        const flowSelect = document.getElementById('select-troubleshooter-flow');
        if (flowSelect) {
            flowSelect.value = flowId;
        }
    }
}

export function closeTroubleshooterRunner() {
    const drawer = document.getElementById('drawer-troubleshooter');
    if (drawer) drawer.style.display = 'none';
}

export async function startTroubleshootingSessionAction() {
    const flowSelect = document.getElementById('select-troubleshooter-flow');
    const flowId = flowSelect?.value;
    if (!flowId) {
        alert('Please select a troubleshooting flow to start.');
        return;
    }

    try {
        const session = await agentApi.startTroubleshootingSession({
            flowId,
            context: 'SUPPORT_TICKET'
        });
        activeTroubleshootingSession = session;
        selectedTroubleshootingOptionKey = null;
        renderTroubleshootingStep(session);
    } catch (err) {
        alert('Failed to start troubleshooting session: ' + err.message);
    }
}

export function renderTroubleshootingStep(session) {
    if (!session) return;
    activeTroubleshootingSession = session;

    const elTitle = document.getElementById('ts-runner-title');
    const elSessionId = document.getElementById('ts-runner-session-id');
    const flowSelector = document.getElementById('ts-runner-flow-selector');
    const stepCard = document.getElementById('ts-runner-step-card');

    if (flowSelector) flowSelector.style.display = 'none';
    if (stepCard) stepCard.style.display = 'flex';

    if (elTitle) elTitle.textContent = session.flowTitle || `Troubleshooter: ${session.flowId}`;
    if (elSessionId) elSessionId.textContent = `Session: ${session.sessionId} | Step: ${session.stepsCompleted || 0} | Status: ${session.sessionStatus}`;

    const currentNode = session.currentNode;
    const stepTitle = document.getElementById('ts-step-title');
    const stepBadge = document.getElementById('ts-step-badge');
    const stepInstruction = document.getElementById('ts-step-instruction');
    const questionSection = document.getElementById('ts-step-question-section');
    const questionText = document.getElementById('ts-step-question');
    const optionsContainer = document.getElementById('ts-step-options-container');
    const articleContainer = document.getElementById('ts-step-article-container');
    const articleIdEl = document.getElementById('ts-step-article-id');
    const terminalContainer = document.getElementById('ts-step-terminal-container');
    const btnSubmit = document.getElementById('btn-ts-submit-step');
    const btnResolved = document.getElementById('btn-ts-mark-resolved');
    const btnEscalate = document.getElementById('btn-ts-escalate');
    const escalationFeedback = document.getElementById('ts-escalation-feedback');

    if (questionSection) questionSection.style.display = 'none';
    if (articleContainer) articleContainer.style.display = 'none';
    if (terminalContainer) terminalContainer.style.display = 'none';
    if (escalationFeedback) escalationFeedback.style.display = 'none';
    if (btnSubmit) btnSubmit.style.display = 'inline-block';
    if (btnResolved) btnResolved.style.display = 'inline-block';
    if (btnEscalate) btnEscalate.style.display = 'inline-block';

    if (session.ticketReference) {
        if (escalationFeedback) {
            escalationFeedback.style.display = 'block';
            const refEl = document.getElementById('ts-escalation-ref');
            if (refEl) refEl.textContent = session.ticketReference;
        }
    }

    if (!currentNode) {
        if (stepTitle) stepTitle.textContent = 'Session Complete';
        if (stepBadge) stepBadge.textContent = session.sessionStatus;
        if (stepInstruction) stepInstruction.textContent = `Final outcome: ${session.finalOutcome || session.sessionStatus}.`;
        if (btnSubmit) btnSubmit.style.display = 'none';
        return;
    }

    if (stepTitle) stepTitle.textContent = currentNode.title || currentNode.nodeId;
    if (stepBadge) {
        stepBadge.textContent = currentNode.nodeType;
        stepBadge.style.color = currentNode.isTerminal ? '#4ade80' : '#38bdf8';
    }
    if (stepInstruction) stepInstruction.textContent = currentNode.instruction || '';

    if (currentNode.options && currentNode.options.length > 0) {
        if (questionSection) questionSection.style.display = 'block';
        if (questionText) questionText.textContent = currentNode.questionText || 'Choose an option:';
        if (optionsContainer) {
            selectedTroubleshootingOptionKey = currentNode.options[0]?.key;
            optionsContainer.innerHTML = currentNode.options.map((opt, idx) => `
                <label style="display: flex; align-items: center; gap: 8px; background: #0b1120; border: 1px solid #334155; padding: 8px 12px; border-radius: 6px; cursor: pointer;">
                    <input type="radio" name="ts-option" value="${escapeHtml(opt.key)}" ${idx === 0 ? 'checked' : ''} style="cursor: pointer;" />
                    <span style="font-size: 11px; color: #f8fafc; font-weight: 500;">${escapeHtml(opt.label)}</span>
                </label>
            `).join('');

            optionsContainer.querySelectorAll('input[name="ts-option"]').forEach(radio => {
                radio.addEventListener('change', () => {
                    selectedTroubleshootingOptionKey = radio.value;
                });
            });
        }
    }

    if (currentNode.nodeType === 'ARTICLE_REFERENCE' && currentNode.articleId) {
        if (articleContainer) articleContainer.style.display = 'block';
        if (articleIdEl) {
            articleIdEl.textContent = `Article Reference: ${currentNode.articleId}`;
            articleIdEl.setAttribute('data-article-id', currentNode.articleId);
        }
    }

    if (currentNode.isTerminal || currentNode.nodeType === 'RESOLVED' || currentNode.nodeType === 'ESCALATION') {
        if (terminalContainer) {
            terminalContainer.style.display = 'block';
            const tIcon = document.getElementById('ts-step-terminal-icon');
            const tMsg = document.getElementById('ts-step-terminal-msg');
            const tDesc = document.getElementById('ts-step-terminal-desc');
            if (currentNode.nodeType === 'RESOLVED') {
                if (tIcon) tIcon.textContent = '🎉';
                if (tMsg) tMsg.textContent = 'Problem Successfully Resolved!';
                if (tDesc) tDesc.textContent = 'Your session has reached a resolution. You can mark this flow as resolved below.';
            } else if (currentNode.nodeType === 'ESCALATION') {
                if (tIcon) tIcon.textContent = '⚡';
                if (tMsg) tMsg.textContent = 'Specialist Assistance Recommended';
                if (tDesc) tDesc.textContent = 'Self-service diagnosis indicates support ticket creation is required.';
            }
        }
        if (btnSubmit) btnSubmit.style.display = 'none';
    }

    if (session.sessionStatus === 'COMPLETED' || session.sessionStatus === 'ESCALATED') {
        if (btnSubmit) btnSubmit.style.display = 'none';
    }
}

export async function submitTroubleshootingStepAction() {
    if (!activeTroubleshootingSession) return;
    try {
        const payload = {
            optionKey: selectedTroubleshootingOptionKey,
            notes: 'Progressed via self-service runner'
        };
        const updated = await agentApi.submitTroubleshootingAnswer(activeTroubleshootingSession.sessionId, payload);
        renderTroubleshootingStep(updated);
    } catch (err) {
        alert('Failed to submit step: ' + err.message);
    }
}

export async function markTroubleshootingResolvedAction() {
    if (!activeTroubleshootingSession) return;
    try {
        const payload = {
            wasHelpful: true,
            resolutionNotes: 'User confirmed resolution in guided troubleshooting runner.'
        };
        const updated = await agentApi.recordTroubleshootingResolution(activeTroubleshootingSession.sessionId, payload);
        renderTroubleshootingStep(updated);
        alert('Resolution recorded. Thank you for your feedback!');
        loadDeflectionMetrics();
    } catch (err) {
        alert('Failed to record resolution: ' + err.message);
    }
}

export async function escalateTroubleshootingAction() {
    if (!activeTroubleshootingSession) return;
    try {
        const payload = {
            reason: 'User escalated from guided troubleshooting runner.',
            preferredQueue: 'GENERAL'
        };
        const result = await agentApi.escalateTroubleshootingSession(activeTroubleshootingSession.sessionId, payload);
        activeTroubleshootingSession.ticketReference = result.ticketReference;
        activeTroubleshootingSession.sessionStatus = 'ESCALATED';
        renderTroubleshootingStep(activeTroubleshootingSession);

        const escalationFeedback = document.getElementById('ts-escalation-feedback');
        const refEl = document.getElementById('ts-escalation-ref');
        if (escalationFeedback) escalationFeedback.style.display = 'block';
        if (refEl) refEl.textContent = result.ticketReference;

        if (result.alreadyEscalated) {
            alert(`This session was already escalated to ticket: ${result.ticketReference}`);
        } else {
            alert(`Support ticket created: ${result.ticketReference}`);
        }
        loadDeflectionMetrics();
    } catch (err) {
        alert('Failed to escalate to ticket: ' + err.message);
    }
}

export function restartTroubleshootingSessionAction() {
    activeTroubleshootingSession = null;
    selectedTroubleshootingOptionKey = null;

    const flowSelector = document.getElementById('ts-runner-flow-selector');
    const stepCard = document.getElementById('ts-runner-step-card');
    const elTitle = document.getElementById('ts-runner-title');
    const elSessionId = document.getElementById('ts-runner-session-id');

    if (flowSelector) flowSelector.style.display = 'flex';
    if (stepCard) stepCard.style.display = 'none';
    if (elTitle) elTitle.textContent = 'Guided Troubleshooting';
    if (elSessionId) elSessionId.textContent = 'No active session';
}

// =========================================================================
// MODULE 60: KNOWLEDGE QUALITY AUDITING, FEEDBACK & CONTENT EFFECTIVENESS
// =========================================================================

let activeReaderArticle = null;
let readerFeedbackHelpfulVote = null;
let activeQualityPill = 'articles';
let activeScoreArticleId = null;
let activeModeratingFeedback = null;

export function setupKnowledgeQualityControls() {
    // Navigation Pills
    const pillArticles = document.getElementById('kq-pill-articles');
    const pillFeedback = document.getElementById('kq-pill-feedback');
    const pillAudits = document.getElementById('kq-pill-audits');
    const pillGaps = document.getElementById('kq-pill-gaps');
    const pillAnalytics = document.getElementById('kq-pill-analytics');

    if (pillArticles) pillArticles.addEventListener('click', () => switchQualityPill('articles'));
    if (pillFeedback) pillFeedback.addEventListener('click', () => switchQualityPill('feedback'));
    if (pillAudits) pillAudits.addEventListener('click', () => switchQualityPill('audits'));
    if (pillGaps) pillGaps.addEventListener('click', () => switchQualityPill('gaps'));
    if (pillAnalytics) pillAnalytics.addEventListener('click', () => switchQualityPill('analytics'));

    // Articles / Review Schedules Controls
    const btnRefreshArticles = document.getElementById('btn-refresh-quality-articles');
    const inputArticlesQuery = document.getElementById('kq-filter-articles-query');
    if (btnRefreshArticles) btnRefreshArticles.addEventListener('click', () => loadQualityReviewSchedules());
    if (inputArticlesQuery) {
        let debounceTimer;
        inputArticlesQuery.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => loadQualityReviewSchedules(), 250);
        });
    }

    // Feedback Moderation Queue Controls
    const btnRefreshFb = document.getElementById('btn-refresh-feedback-queue');
    const filterFbStatus = document.getElementById('kq-filter-fb-status');
    const filterFbCategory = document.getElementById('kq-filter-fb-category');
    if (btnRefreshFb) btnRefreshFb.addEventListener('click', () => loadFeedbackModerationQueue());
    if (filterFbStatus) filterFbStatus.addEventListener('change', () => loadFeedbackModerationQueue());
    if (filterFbCategory) filterFbCategory.addEventListener('change', () => loadFeedbackModerationQueue());

    // Quality Score Modal
    const btnCloseScore = document.getElementById('btn-close-score-modal');
    if (btnCloseScore) btnCloseScore.addEventListener('click', () => closeQualityScoreModal());

    // Quality Audit Modal Controls
    const btnOpenNewAudit = document.getElementById('btn-open-new-audit');
    const btnCloseAuditModal = document.getElementById('btn-close-audit-modal');
    const btnSaveAuditDraft = document.getElementById('btn-save-audit-draft');
    const btnSubmitAuditFinal = document.getElementById('btn-submit-audit-final');
    if (btnOpenNewAudit) btnOpenNewAudit.addEventListener('click', () => openCreateAuditModal());
    if (btnCloseAuditModal) btnCloseAuditModal.addEventListener('click', () => closeCreateAuditModal());
    if (btnSaveAuditDraft) btnSaveAuditDraft.addEventListener('click', () => saveQualityAuditAction(true));
    if (btnSubmitAuditFinal) btnSubmitAuditFinal.addEventListener('click', () => saveQualityAuditAction(false));

    // Feedback Moderation Modal Controls
    const btnCloseModerate = document.getElementById('btn-close-moderate-modal');
    const btnCancelModerate = document.getElementById('btn-cancel-moderate');
    const btnSaveModerate = document.getElementById('btn-save-moderate');
    const chkCreateFinding = document.getElementById('mod-create-finding');
    if (btnCloseModerate) btnCloseModerate.addEventListener('click', () => closeModerateFeedbackModal());
    if (btnCancelModerate) btnCancelModerate.addEventListener('click', () => closeModerateFeedbackModal());
    if (btnSaveModerate) btnSaveModerate.addEventListener('click', () => submitFeedbackModerationAction());
    if (chkCreateFinding) {
        chkCreateFinding.addEventListener('change', () => {
            const sec = document.getElementById('mod-finding-section');
            if (sec) sec.style.display = chkCreateFinding.checked ? 'flex' : 'none';
        });
    }

    // Content Gap Modal Controls
    const btnOpenNewGap = document.getElementById('btn-open-new-gap');
    const btnCloseGap = document.getElementById('btn-close-gap-modal');
    const btnCancelGap = document.getElementById('btn-cancel-gap');
    const btnSaveGap = document.getElementById('btn-save-gap');
    if (btnOpenNewGap) btnOpenNewGap.addEventListener('click', () => openCreateGapModal());
    if (btnCloseGap) btnCloseGap.addEventListener('click', () => closeCreateGapModal());
    if (btnCancelGap) btnCancelGap.addEventListener('click', () => closeCreateGapModal());
    if (btnSaveGap) btnSaveGap.addEventListener('click', () => saveContentGapAction());

    // Corrective Action Modal Controls
    const btnOpenNewAction = document.getElementById('btn-open-new-action');
    const btnCloseAction = document.getElementById('btn-close-action-modal');
    const btnCancelAction = document.getElementById('btn-cancel-action');
    const btnSaveAction = document.getElementById('btn-save-action');
    if (btnOpenNewAction) btnOpenNewAction.addEventListener('click', () => openCreateActionModal());
    if (btnCloseAction) btnCloseAction.addEventListener('click', () => closeCreateActionModal());
    if (btnCancelAction) btnCancelAction.addEventListener('click', () => closeCreateActionModal());
    if (btnSaveAction) btnSaveAction.addEventListener('click', () => saveCorrectiveActionItem());

    // Effectiveness Analytics Controls
    const selectAnalyticsPeriod = document.getElementById('select-analytics-period');
    const selectAnalyticsContext = document.getElementById('select-analytics-context');
    const btnRefreshAnalytics = document.getElementById('btn-refresh-analytics');
    if (selectAnalyticsPeriod) selectAnalyticsPeriod.addEventListener('change', () => loadEffectivenessAnalyticsView());
    if (selectAnalyticsContext) selectAnalyticsContext.addEventListener('change', () => loadEffectivenessAnalyticsView());
    if (btnRefreshAnalytics) btnRefreshAnalytics.addEventListener('click', () => loadEffectivenessAnalyticsView());

    // Reader Feedback Widget Controls
    const btnFeedbackYes = document.getElementById('btn-feedback-yes');
    const btnFeedbackNo = document.getElementById('btn-feedback-no');
    const btnSubmitFeedback = document.getElementById('btn-submit-feedback');
    if (btnFeedbackYes) btnFeedbackYes.addEventListener('click', () => handleReaderFeedbackVote(true));
    if (btnFeedbackNo) btnFeedbackNo.addEventListener('click', () => handleReaderFeedbackVote(false));
    if (btnSubmitFeedback) btnSubmitFeedback.addEventListener('click', () => submitArticleFeedbackAction());
}

export function switchQualityPill(pillName) {
    activeQualityPill = pillName;
    const pills = [
        { id: 'kq-pill-articles', viewId: 'kq-view-articles-section', load: loadQualityReviewSchedules },
        { id: 'kq-pill-feedback', viewId: 'kq-view-feedback-section', load: loadFeedbackModerationQueue },
        { id: 'kq-pill-audits', viewId: 'kq-view-audits-section', load: loadQualityAuditsAndFindings },
        { id: 'kq-pill-gaps', viewId: 'kq-view-gaps-section', load: loadContentGapsAndActions },
        { id: 'kq-pill-analytics', viewId: 'kq-view-analytics-section', load: loadEffectivenessAnalyticsView }
    ];

    pills.forEach(pill => {
        const btn = document.getElementById(pill.id);
        const viewEl = document.getElementById(pill.viewId);
        const isActive = pill.id === `kq-pill-${pillName}`;
        if (btn) btn.className = isActive ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (viewEl) viewEl.style.display = isActive ? 'block' : 'none';
        if (isActive && typeof pill.load === 'function') {
            pill.load();
        }
    });
}

export async function loadQualityDashboardOverview() {
    try {
        const summary = await agentApi.getQualityDashboardOverview();
        const elTotal = document.getElementById('kq-metric-total-articles');
        const elAvg = document.getElementById('kq-metric-avg-score');
        const elOverdue = document.getElementById('kq-metric-overdue-reviews');
        const elFindings = document.getElementById('kq-metric-open-findings');
        const elFeedback = document.getElementById('kq-metric-new-feedback');
        const elGaps = document.getElementById('kq-metric-open-gaps');
        const elDeflection = document.getElementById('kq-metric-deflection-rate');

        if (elTotal) elTotal.textContent = summary.totalArticlesManaged ?? 0;
        if (elAvg) elAvg.textContent = summary.averageQualityScore != null ? `${summary.averageQualityScore.toFixed(1)}/100` : 'N/A';
        if (elOverdue) elOverdue.textContent = summary.overdueReviewsCount ?? 0;
        if (elFindings) elFindings.textContent = summary.openFindingsCount ?? 0;
        if (elFeedback) elFeedback.textContent = summary.pendingFeedbackCount ?? 0;
        if (elGaps) elGaps.textContent = summary.openContentGapsCount ?? 0;
        if (elDeflection) elDeflection.textContent = `${(summary.deflectionRate ?? 0).toFixed(1)}%`;

        switchQualityPill(activeQualityPill || 'articles');
    } catch (err) {
        console.warn('Failed to load quality dashboard overview', err);
    }
}

export async function loadQualityReviewSchedules() {
    const container = document.getElementById('kq-articles-container');
    if (!container) return;

    try {
        const filterQuery = document.getElementById('kq-filter-articles-query')?.value?.trim().toLowerCase() || '';
        const schedules = await agentApi.getReviewSchedules();
        const list = Array.isArray(schedules) ? schedules : (schedules?.content || []);

        const filtered = list.filter(s => {
            if (!filterQuery) return true;
            return (s.articleId && s.articleId.toLowerCase().includes(filterQuery)) ||
                   (s.responsibleTeam && s.responsibleTeam.toLowerCase().includes(filterQuery));
        });

        if (filtered.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">No articles match the filter.</div>';
            return;
        }

        container.innerHTML = filtered.map(item => {
            const isOverdue = item.isOverdue || item.reviewStatus === 'OVERDUE';
            const statusColor = isOverdue ? '#f87171' : '#34d399';
            const statusBg = isOverdue ? '#7f1d1d' : '#065f46';
            const dueText = item.nextReviewDueAt ? new Date(item.nextReviewDueAt).toLocaleDateString() : 'Unscheduled';
            const lastRev = item.lastReviewedAt ? new Date(item.lastReviewedAt).toLocaleDateString() : 'Never';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px 12px; display: flex; justify-content: space-between; align-items: center;">
                    <div style="display: flex; flex-direction: column; gap: 2px;">
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <strong style="color: #f8fafc; font-size: 12px;">${escapeHtml(item.articleId)}</strong>
                            <span style="font-size: 9px; font-weight: 700; color: ${statusColor}; background: ${statusBg}; padding: 1px 6px; border-radius: 3px;">
                                ${isOverdue ? 'OVERDUE' : 'CURRENT'}
                            </span>
                        </div>
                        <span style="font-size: 10px; color: #94a3b8;">
                            Interval: ${item.reviewIntervalDays || 90}d | Last Reviewed: ${lastRev} | Next Due: ${dueText} | Team: ${escapeHtml(item.responsibleTeam || 'Operations')}
                        </span>
                    </div>
                    <div style="display: flex; gap: 6px;">
                        <button type="button" class="btn-inspect-score ticket-btn-secondary" data-id="${escapeHtml(item.articleId)}" style="font-size: 10px; padding: 2px 8px; color: #c084fc; border-color: #9333ea;">
                            📊 Score
                        </button>
                        <button type="button" class="btn-audit-schedule ticket-btn-primary" data-id="${escapeHtml(item.articleId)}" style="font-size: 10px; padding: 2px 8px; background: #9333ea;">
                            🛡️ Audit
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-inspect-score').forEach(btn => {
            btn.addEventListener('click', () => inspectQualityScore(btn.getAttribute('data-id')));
        });
        container.querySelectorAll('.btn-audit-schedule').forEach(btn => {
            btn.addEventListener('click', () => openCreateAuditModal(btn.getAttribute('data-id')));
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 12px;">Failed to load reviews: ${escapeHtml(err.message)}</div>`;
    }
}

export async function inspectQualityScore(articleId) {
    if (!articleId) return;
    try {
        const score = await agentApi.getArticleQualityScore(articleId);
        activeScoreArticleId = articleId;

        const elTitle = document.getElementById('kq-score-article-title');
        const elStatus = document.getElementById('kq-score-status-badge');
        const elOverall = document.getElementById('kq-score-overall');
        const elPolicy = document.getElementById('kq-score-policy');
        const elChecklist = document.getElementById('kq-score-checklist');
        const elHelpful = document.getElementById('kq-score-helpfulness');
        const elFreshness = document.getElementById('kq-score-freshness');
        const elPenalties = document.getElementById('kq-score-penalties');
        const elDisclaimer = document.getElementById('kq-score-disclaimer');

        if (elTitle) elTitle.textContent = score.articleTitle || score.articleId;
        if (elStatus) {
            elStatus.textContent = score.statusTier || 'UNKNOWN';
            if (score.statusTier === 'EXCELLENT') {
                elStatus.style.color = '#4ade80';
                elStatus.style.background = '#065f46';
            } else if (score.statusTier === 'INSUFFICIENT_EVIDENCE') {
                elStatus.style.color = '#fbbf24';
                elStatus.style.background = '#78350f';
            } else {
                elStatus.style.color = '#f87171';
                elStatus.style.background = '#7f1d1d';
            }
        }
        if (elOverall) elOverall.textContent = score.overallScore != null ? `${score.overallScore}/100` : 'N/A';
        if (elPolicy) elPolicy.textContent = `${score.scoringPolicyVersion || 'v1.0'} (Deterministic)`;
        if (elChecklist) elChecklist.textContent = `+${score.auditScoreComponent ?? 0} pts`;
        if (elHelpful) elHelpful.textContent = `+${score.helpfulnessScoreComponent ?? 0} pts`;
        if (elFreshness) elFreshness.textContent = `+${score.freshnessScoreComponent ?? 0} pts`;
        if (elPenalties) elPenalties.textContent = `-${score.findingPenaltyDeductions ?? 0} pts`;

        if (elDisclaimer) {
            if (score.explainabilityDisclaimer) {
                elDisclaimer.style.display = 'block';
                elDisclaimer.textContent = score.explainabilityDisclaimer;
            } else {
                elDisclaimer.style.display = 'none';
            }
        }

        const modal = document.getElementById('modal-inspect-quality-score');
        if (modal) modal.style.display = 'flex';
    } catch (err) {
        alert('Failed to inspect quality score: ' + err.message);
    }
}

export function closeQualityScoreModal() {
    const modal = document.getElementById('modal-inspect-quality-score');
    if (modal) modal.style.display = 'none';
    activeScoreArticleId = null;
}

export async function loadFeedbackModerationQueue() {
    const container = document.getElementById('kq-feedback-container');
    if (!container) return;

    try {
        const reviewStatus = document.getElementById('kq-filter-fb-status')?.value || '';
        const category = document.getElementById('kq-filter-fb-category')?.value || '';

        const page = await agentApi.getFeedbackQueue({ reviewStatus, category, page: 0, size: 40 });
        const list = page?.content || (Array.isArray(page) ? page : []);

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 16px;">No feedback items match current filters.</div>';
            return;
        }

        container.innerHTML = list.map(item => {
            const isHelpful = item.helpful === true;
            const icon = isHelpful ? '👍' : '👎';
            const iconColor = isHelpful ? '#4ade80' : '#f87171';
            const catBadge = item.category || (isHelpful ? 'HELPFUL' : 'NOT_HELPFUL');
            const subDate = item.createdAt ? new Date(item.createdAt).toLocaleDateString() : '';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px 12px; display: flex; justify-content: space-between; align-items: flex-start; gap: 10px;">
                    <div style="display: flex; gap: 10px; align-items: flex-start; flex: 1;">
                        <span style="font-size: 16px; color: ${iconColor}; line-height: 1;">${icon}</span>
                        <div style="display: flex; flex-direction: column; gap: 3px; flex: 1;">
                            <div style="display: flex; align-items: center; gap: 8px;">
                                <strong style="color: #f8fafc; font-size: 11px;">${escapeHtml(item.articleId)}</strong>
                                <span style="font-size: 9px; padding: 1px 6px; border-radius: 3px; background: #1e293b; color: #94a3b8; border: 1px solid #334155;">Rev ${item.revisionNumber || 1}</span>
                                <span style="font-size: 9px; padding: 1px 6px; border-radius: 3px; background: #3b0764; color: #d8b4fe;">${escapeHtml(catBadge)}</span>
                                <span style="font-size: 9px; padding: 1px 6px; border-radius: 3px; background: #0f2b1d; color: #4ade80;">${escapeHtml(item.reviewStatus || 'NEW')}</span>
                            </div>
                            <p style="margin: 0; font-size: 11px; color: #cbd5e1; line-height: 1.4;">${escapeHtml(item.comment || '(No written commentary provided)')}</p>
                            <span style="font-size: 9px; color: #64748b;">Submitted: ${subDate} by ${escapeHtml(item.userId || 'Anonymous Reader')}</span>
                        </div>
                    </div>
                    <div>
                        <button type="button" class="btn-moderate-feedback ticket-btn-secondary" data-fb='${JSON.stringify(item)}' style="font-size: 10px; padding: 2px 8px; color: #38bdf8;">
                            Moderate
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-moderate-feedback').forEach(btn => {
            btn.addEventListener('click', () => {
                const item = JSON.parse(btn.getAttribute('data-fb'));
                openModerateFeedbackModal(item);
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 12px;">Failed to load feedback queue: ${escapeHtml(err.message)}</div>`;
    }
}

export function openModerateFeedbackModal(item) {
    if (!item) return;

    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors have read-only inspection access to feedback moderation. Only support managers or admins may moderate reader feedback.');
        return;
    }

    activeModeratingFeedback = item;
    const modal = document.getElementById('modal-moderate-feedback');
    const elId = document.getElementById('mod-feedback-id');
    const elPrev = document.getElementById('mod-feedback-preview');
    const elStatus = document.getElementById('mod-review-status');
    const elNotes = document.getElementById('mod-notes');
    const chkFinding = document.getElementById('mod-create-finding');
    const secFinding = document.getElementById('mod-finding-section');

    if (elId) elId.value = item.feedbackId;
    if (elPrev) {
        elPrev.innerHTML = `<strong>Article:</strong> ${escapeHtml(item.articleId)} (Rev ${item.revisionNumber})<br/><strong>Feedback:</strong> ${escapeHtml(item.comment || '(No comment)')}<br/><strong>Category:</strong> ${escapeHtml(item.category || 'N/A')}`;
    }
    if (elStatus) elStatus.value = item.reviewStatus && item.reviewStatus !== 'NEW' ? item.reviewStatus : 'UNDER_REVIEW';
    if (elNotes) elNotes.value = item.moderationNotes || '';
    if (chkFinding) chkFinding.checked = false;
    if (secFinding) secFinding.style.display = 'none';

    if (modal) modal.style.display = 'flex';
}

export function closeModerateFeedbackModal() {
    const modal = document.getElementById('modal-moderate-feedback');
    if (modal) modal.style.display = 'none';
    activeModeratingFeedback = null;
}

export async function submitFeedbackModerationAction() {
    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors are strictly prohibited from mutating feedback moderation records.');
        return;
    }

    const feedbackId = document.getElementById('mod-feedback-id')?.value;
    const reviewStatus = document.getElementById('mod-review-status')?.value;
    const moderationNotes = document.getElementById('mod-notes')?.value?.trim();
    const createFinding = document.getElementById('mod-create-finding')?.checked || false;
    const findingSeverity = document.getElementById('mod-finding-severity')?.value || 'MEDIUM';

    if (!feedbackId || !reviewStatus) {
        alert('Feedback ID and status are required.');
        return;
    }

    try {
        await agentApi.moderateFeedback(feedbackId, {
            reviewStatus,
            moderationNotes,
            createFinding,
            findingSeverity
        });
        closeModerateFeedbackModal();
        loadFeedbackModerationQueue();
        loadQualityDashboardOverview();
    } catch (err) {
        alert('Failed to moderate feedback: ' + err.message);
    }
}

export async function loadQualityAuditsAndFindings() {
    loadQualityAuditsList();
    loadQualityFindingsList();
}

export async function loadQualityAuditsList() {
    const container = document.getElementById('kq-audits-container');
    if (!container) return;

    try {
        const page = await agentApi.getQualityAudits({ page: 0, size: 20 });
        const audits = page?.content || (Array.isArray(page) ? page : []);

        if (audits.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 14px;">No quality audits recorded yet.</div>';
            return;
        }

        container.innerHTML = audits.map(audit => {
            const isCompleted = audit.auditStatus === 'COMPLETED';
            const statusColor = isCompleted ? '#4ade80' : '#fbbf24';
            const dateStr = audit.completedAt ? new Date(audit.completedAt).toLocaleDateString() : (audit.createdAt ? new Date(audit.createdAt).toLocaleDateString() : '');

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; gap: 3px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <strong style="color: #f8fafc; font-size: 11px;">${escapeHtml(audit.articleId)}</strong>
                            <span style="font-size: 9px; color: #94a3b8;">Rev ${audit.revisionNumber}</span>
                            <span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #1e293b; color: #cbd5e1;">${escapeHtml(audit.auditType)}</span>
                        </div>
                        <span style="font-size: 9px; font-weight: 700; color: ${statusColor};">${escapeHtml(audit.auditStatus)}</span>
                    </div>
                    <p style="margin: 0; font-size: 10px; color: #94a3b8; line-height: 1.3;">
                        Score: <strong style="color: #c084fc;">${audit.totalScore ?? 0}/40</strong> | Auditor: ${escapeHtml(audit.auditorId || 'auditor')} | Date: ${dateStr}
                    </p>
                    <p style="margin: 0; font-size: 10px; color: #cbd5e1;">${escapeHtml(audit.conclusionNotes || '')}</p>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 10px;">Failed to load audits: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadQualityFindingsList() {
    const container = document.getElementById('kq-findings-container');
    if (!container) return;

    try {
        const page = await agentApi.getQualityFindings({ page: 0, size: 20 });
        const findings = page?.content || (Array.isArray(page) ? page : []);

        if (findings.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 14px;">No active quality findings.</div>';
            return;
        }

        container.innerHTML = findings.map(item => {
            const sev = item.severity || 'MEDIUM';
            const sevColor = sev === 'CRITICAL' ? '#f87171' : (sev === 'HIGH' ? '#fb923c' : (sev === 'MEDIUM' ? '#fbbf24' : '#38bdf8'));
            const isResolved = item.status === 'RESOLVED';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; gap: 3px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <div style="display: flex; align-items: center; gap: 6px;">
                            <span style="font-size: 9px; font-weight: 700; color: ${sevColor}; border: 1px solid ${sevColor}; padding: 1px 4px; border-radius: 3px;">${sev}</span>
                            <strong style="color: #f8fafc; font-size: 11px;">${escapeHtml(item.findingCategory)}</strong>
                        </div>
                        <span style="font-size: 9px; color: ${isResolved ? '#4ade80' : '#fbbf24'};">${escapeHtml(item.status)}</span>
                    </div>
                    <p style="margin: 0; font-size: 10px; color: #cbd5e1; line-height: 1.3;">${escapeHtml(item.description)}</p>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 2px;">
                        <span style="font-size: 9px; color: #64748b;">Article: ${escapeHtml(item.articleId || 'N/A')}</span>
                        ${!isResolved ? `
                            <button type="button" class="btn-resolve-finding ticket-btn-secondary" data-id="${escapeHtml(item.findingId)}" style="font-size: 9px; padding: 1px 6px; color: #4ade80;">
                                Mark Resolved
                            </button>
                        ` : ''}
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-resolve-finding').forEach(btn => {
            btn.addEventListener('click', async () => {
                const findingId = btn.getAttribute('data-id');
                const notes = prompt('Enter resolution notes for this finding:');
                if (notes === null) return;
                try {
                    await agentApi.updateQualityFindingStatus(findingId, 'RESOLVED', notes || 'Resolved by auditor');
                    loadQualityFindingsList();
                    loadQualityDashboardOverview();
                } catch (err) {
                    alert('Failed to resolve finding: ' + err.message);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 10px;">Failed to load findings: ${escapeHtml(err.message)}</div>`;
    }
}

export function openCreateAuditModal(prefillArticleId) {
    const modal = document.getElementById('modal-create-quality-audit');
    const inputArt = document.getElementById('kq-audit-article-id');
    if (inputArt && prefillArticleId) {
        inputArt.value = prefillArticleId;
    }
    if (modal) modal.style.display = 'flex';
}

export function closeCreateAuditModal() {
    const modal = document.getElementById('modal-create-quality-audit');
    if (modal) modal.style.display = 'none';
}

export async function saveQualityAuditAction(isDraft) {
    const articleId = document.getElementById('kq-audit-article-id')?.value?.trim();
    const auditType = document.getElementById('kq-audit-type')?.value || 'PERIODIC_REVIEW';
    const notes = document.getElementById('kq-audit-notes')?.value?.trim() || '';

    if (!articleId) {
        alert('Please specify an Article ID to audit.');
        return;
    }

    const chkAccuracy = document.getElementById('chk-accuracy')?.checked || false;
    const chkPrereqs = document.getElementById('chk-prereqs')?.checked || false;
    const chkLinks = document.getElementById('chk-links')?.checked || false;
    const chkTerminology = document.getElementById('chk-terminology')?.checked || false;
    const chkSecurity = document.getElementById('chk-security')?.checked || false;

    const checklistItems = [
        { itemKey: 'accuracy', title: 'Instructions accurately describe supported platform behavior', passed: chkAccuracy, weight: 10 },
        { itemKey: 'prereqs', title: 'Required prerequisite steps are stated clearly', passed: chkPrereqs, weight: 8 },
        { itemKey: 'links', title: 'Links and external references are valid and active', passed: chkLinks, weight: 6 },
        { itemKey: 'terminology', title: 'Terminology matches platform standards and user role', passed: chkTerminology, weight: 8 },
        { itemKey: 'security', title: 'Security/sensitive procedures are not improperly exposed', passed: chkSecurity, weight: 8 }
    ];

    try {
        const payload = {
            articleId,
            auditType,
            checklistItems,
            conclusionNotes: notes,
            auditStatus: isDraft ? 'DRAFT' : 'COMPLETED'
        };
        await agentApi.createQualityAudit(payload);
        closeCreateAuditModal();
        loadQualityAuditsAndFindings();
        loadQualityReviewSchedules();
        loadQualityDashboardOverview();
        alert(isDraft ? 'Audit saved as DRAFT.' : 'Quality audit completed and review schedule refreshed!');
    } catch (err) {
        alert('Failed to save quality audit: ' + err.message);
    }
}

export async function loadContentGapsAndActions() {
    loadContentGapsList();
    loadCorrectiveActionsList();
}

export async function loadContentGapsList() {
    const container = document.getElementById('kq-gaps-container');
    if (!container) return;

    try {
        const gaps = await agentApi.getContentGaps({ page: 0, size: 20 });
        const list = Array.isArray(gaps) ? gaps : (gaps?.content || []);

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 14px;">No identified content gaps.</div>';
            return;
        }

        container.innerHTML = list.map(item => {
            const prio = item.priority || 'MEDIUM';
            const prioColor = prio === 'URGENT' ? '#f87171' : (prio === 'HIGH' ? '#fb923c' : '#38bdf8');

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; gap: 3px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <strong style="color: #f8fafc; font-size: 11px;">${escapeHtml(item.topicTitle)}</strong>
                        <span style="font-size: 9px; font-weight: 700; color: ${prioColor};">${prio}</span>
                    </div>
                    <p style="margin: 0; font-size: 10px; color: #94a3b8;">
                        Category: ${escapeHtml(item.gapCategory)} | Occurrences: <strong style="color: #e879f9;">${item.occurrenceCount || 1}</strong> | Status: ${escapeHtml(item.status)}
                    </p>
                    <p style="margin: 0; font-size: 10px; color: #cbd5e1; line-height: 1.3;">${escapeHtml(item.evidenceSummary || '')}</p>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 10px;">Failed to load content gaps: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadCorrectiveActionsList() {
    const container = document.getElementById('kq-actions-container');
    if (!container) return;

    try {
        const page = await agentApi.getKnowledgeCorrectiveActions({ page: 0, size: 20 });
        const list = page?.content || (Array.isArray(page) ? page : []);

        if (list.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 14px;">No corrective action items recorded.</div>';
            return;
        }

        container.innerHTML = list.map(item => {
            const isCompleted = item.status === 'COMPLETED' || item.status === 'VERIFIED';
            const isVerified = item.verifiedBy != null || item.status === 'VERIFIED';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; display: flex; flex-direction: column; gap: 3px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <strong style="color: #f8fafc; font-size: 11px;">${escapeHtml(item.title)}</strong>
                        <span style="font-size: 9px; font-weight: 700; color: ${isCompleted ? '#4ade80' : '#fbbf24'};">${escapeHtml(item.status)}</span>
                    </div>
                    <p style="margin: 0; font-size: 10px; color: #cbd5e1; line-height: 1.3;">${escapeHtml(item.description)}</p>
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 2px;">
                        <span style="font-size: 9px; color: #94a3b8;">
                            Owner: ${escapeHtml(item.assignedOwner || 'Unassigned')} | ${isVerified ? `<strong style="color: #38bdf8;">✓ Verified (${escapeHtml(item.verifiedBy)})</strong>` : 'Unverified'}
                        </span>
                        <div style="display: flex; gap: 4px;">
                            ${item.status === 'OPEN' || item.status === 'IN_PROGRESS' ? `
                                <button type="button" class="btn-complete-action ticket-btn-secondary" data-id="${escapeHtml(item.actionId)}" style="font-size: 9px; padding: 1px 6px; color: #4ade80;">
                                    Complete
                                </button>
                            ` : ''}
                            ${item.status === 'COMPLETED' && !isVerified ? `
                                <button type="button" class="btn-verify-action ticket-btn-primary" data-id="${escapeHtml(item.actionId)}" style="font-size: 9px; padding: 1px 6px; background: #059669;">
                                    Verify
                                </button>
                            ` : ''}
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-complete-action').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (isQualityAuditor()) {
                    alert('Auditor Zero-Mutation Guard: Quality auditors cannot mutate corrective actions.');
                    return;
                }
                const actionId = btn.getAttribute('data-id');
                const notes = prompt('Enter resolution notes:');
                if (notes === null) return;
                try {
                    await agentApi.updateKnowledgeCorrectiveAction(actionId, {
                        status: 'COMPLETED',
                        resolutionNotes: notes || 'Completed'
                    });
                    loadCorrectiveActionsList();
                    loadQualityDashboardOverview();
                } catch (err) {
                    alert('Failed to complete action: ' + err.message);
                }
            });
        });

        container.querySelectorAll('.btn-verify-action').forEach(btn => {
            btn.addEventListener('click', async () => {
                const actionId = btn.getAttribute('data-id');
                try {
                    await agentApi.updateKnowledgeCorrectiveAction(actionId, {
                        status: 'VERIFIED',
                        verified: true
                    });
                    loadCorrectiveActionsList();
                    loadQualityDashboardOverview();
                    alert('Corrective action verified successfully.');
                } catch (err) {
                    alert('Failed to verify action: ' + err.message);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center; padding: 10px;">Failed to load actions: ${escapeHtml(err.message)}</div>`;
    }
}

export function openCreateGapModal() {
    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors have read-only inspection access to content gap creation.');
        return;
    }
    const modal = document.getElementById('modal-create-content-gap');
    if (modal) modal.style.display = 'flex';
}

export function closeCreateGapModal() {
    const modal = document.getElementById('modal-create-content-gap');
    if (modal) modal.style.display = 'none';
}

export async function saveContentGapAction() {
    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors cannot create content gaps.');
        return;
    }

    const topicTitle = document.getElementById('kq-gap-title')?.value?.trim();
    const gapCategory = document.getElementById('kq-gap-category')?.value || 'MISSING_TOPIC';
    const priority = document.getElementById('kq-gap-priority')?.value || 'MEDIUM';
    const evidenceSummary = document.getElementById('kq-gap-evidence')?.value?.trim();

    if (!topicTitle || !evidenceSummary) {
        alert('Topic title and evidence summary are required.');
        return;
    }

    try {
        await agentApi.createContentGap({
            topicTitle,
            gapCategory,
            priority,
            evidenceSummary
        });
        closeCreateGapModal();
        loadContentGapsList();
        loadQualityDashboardOverview();
    } catch (err) {
        alert('Failed to create content gap: ' + err.message);
    }
}

export function openCreateActionModal() {
    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors cannot create corrective actions.');
        return;
    }
    const modal = document.getElementById('modal-create-corrective-action');
    if (modal) modal.style.display = 'flex';
}

export function closeCreateActionModal() {
    const modal = document.getElementById('modal-create-corrective-action');
    if (modal) modal.style.display = 'none';
}

export async function saveCorrectiveActionItem() {
    if (isQualityAuditor()) {
        alert('Auditor Zero-Mutation Guard: Quality auditors cannot create corrective actions.');
        return;
    }

    const title = document.getElementById('kq-act-title')?.value?.trim();
    const sourceType = document.getElementById('kq-act-source-type')?.value || 'AUDIT_FINDING';
    const priority = document.getElementById('kq-act-priority')?.value || 'MEDIUM';
    const description = document.getElementById('kq-act-desc')?.value?.trim();

    if (!title || !description) {
        alert('Action title and description are required.');
        return;
    }

    try {
        await agentApi.createKnowledgeCorrectiveAction({
            title,
            sourceType,
            priority,
            description
        });
        closeCreateActionModal();
        loadCorrectiveActionsList();
        loadQualityDashboardOverview();
    } catch (err) {
        alert('Failed to create corrective action: ' + err.message);
    }
}

export async function loadEffectivenessAnalyticsView() {
    const period = document.getElementById('select-analytics-period')?.value || '30D';
    const context = document.getElementById('select-analytics-context')?.value || '';

    try {
        const data = await agentApi.getEffectivenessAnalytics({ period, context });

        const elViews = document.getElementById('kq-analytics-views');
        const elHelpful = document.getElementById('kq-analytics-helpful');
        const elUnhelpful = document.getElementById('kq-analytics-unhelpful');
        const elRatio = document.getElementById('kq-analytics-ratio');
        const elDeflected = document.getElementById('kq-analytics-deflected');
        const elDeflRate = document.getElementById('kq-analytics-deflection-rate');

        if (elViews) elViews.textContent = data.totalArticleViews ?? 0;
        if (elHelpful) elHelpful.textContent = data.helpfulFeedbackCount ?? 0;
        if (elUnhelpful) elUnhelpful.textContent = data.unhelpfulFeedbackCount ?? 0;
        if (elRatio) elRatio.textContent = `${((data.overallHelpfulnessRatio ?? 0) * 100).toFixed(1)}%`;
        if (elDeflected) elDeflected.textContent = data.troubleshootingDeflectedSessions ?? 0;
        if (elDeflRate) elDeflRate.textContent = `${(data.deflectionRate ?? 0).toFixed(1)}%`;
    } catch (err) {
        console.warn('Failed to load effectiveness analytics', err);
    }
}

// -------------------------------------------------------------------------
// Reader Feedback Widget Methods (Module 60)
// -------------------------------------------------------------------------

export async function loadArticleFeedbackSummary(articleId) {
    if (!articleId) return;
    try {
        const summary = await agentApi.getArticleFeedbackSummary(articleId);
        const statsEl = document.getElementById('kb-reader-feedback-stats');
        const formSec = document.getElementById('kb-feedback-form-section');
        const msgEl = document.getElementById('kb-feedback-message');
        const btnYes = document.getElementById('btn-feedback-yes');
        const btnNo = document.getElementById('btn-feedback-no');

        if (statsEl) {
            const count = summary.totalFeedbackCount ?? 0;
            const ratio = summary.helpfulnessRatio != null ? `${(summary.helpfulnessRatio * 100).toFixed(0)}%` : 'N/A';
            statsEl.textContent = count > 0 ? `(${count} reviews, ${ratio} helpful)` : '';
        }

        if (formSec) formSec.style.display = 'none';
        if (msgEl) {
            msgEl.style.display = 'none';
            msgEl.textContent = '';
        }
        if (btnYes) btnYes.className = 'ticket-btn-secondary';
        if (btnNo) btnNo.className = 'ticket-btn-secondary';
        readerFeedbackHelpfulVote = null;
    } catch (err) {
        console.warn('Failed to load feedback summary', err);
    }
}

export function handleReaderFeedbackVote(isHelpful) {
    readerFeedbackHelpfulVote = isHelpful;
    const btnYes = document.getElementById('btn-feedback-yes');
    const btnNo = document.getElementById('btn-feedback-no');
    const formSec = document.getElementById('kb-feedback-form-section');
    const selectCat = document.getElementById('select-feedback-category');

    if (btnYes) btnYes.className = isHelpful ? 'ticket-btn-primary' : 'ticket-btn-secondary';
    if (btnNo) btnNo.className = !isHelpful ? 'ticket-btn-primary' : 'ticket-btn-secondary';

    if (formSec) formSec.style.display = 'flex';
    if (selectCat) {
        selectCat.value = isHelpful ? 'HELPFUL' : 'UNCLEAR_INSTRUCTIONS';
    }
}

export async function submitArticleFeedbackAction() {
    if (!activeReaderArticle || readerFeedbackHelpfulVote === null) {
        alert('Please select whether this article was helpful.');
        return;
    }

    const category = document.getElementById('select-feedback-category')?.value || (readerFeedbackHelpfulVote ? 'HELPFUL' : 'NOT_HELPFUL');
    const comment = document.getElementById('input-feedback-comment')?.value?.trim();

    try {
        await agentApi.submitArticleFeedback(activeReaderArticle.articleId, {
            helpful: readerFeedbackHelpfulVote,
            category,
            comment,
            revisionNumber: activeReaderArticle.currentRevisionNumber || 1
        });

        const formSec = document.getElementById('kb-feedback-form-section');
        const msgEl = document.getElementById('kb-feedback-message');
        if (formSec) formSec.style.display = 'none';
        if (msgEl) {
            msgEl.style.display = 'block';
            msgEl.textContent = '✓ Thank you! Your feedback has been recorded.';
        }

        loadArticleFeedbackSummary(activeReaderArticle.articleId);
    } catch (err) {
        alert('Failed to submit feedback: ' + err.message);
    }
}

// =========================================================================
// Module 61: Technical Support Workspace & Diagnostic Case Management
// =========================================================================

let currentTechCases = [];
let selectedTechCase = null;
let currentTechPage = 0;
let currentTechTotalPages = 1;
let currentTechFilter = {
    view: 'ALL',
    status: 'ALL',
    severity: 'ALL',
    priority: 'ALL',
    search: ''
};
let currentTechSubtab = 'notes';

export function setupTechnicalSupportWorkspace() {
    const tabNavTech = document.getElementById('tab-nav-technical-support');
    const btnRefresh = document.getElementById('tech-btn-refresh');
    const btnCreateCase = document.getElementById('tech-btn-create-case');

    // View switch buttons
    const btnViewAll = document.getElementById('tech-btn-view-all');
    const btnViewMy = document.getElementById('tech-btn-view-my');
    const btnViewUnassigned = document.getElementById('tech-btn-view-unassigned');
    const btnApplyFilters = document.getElementById('tech-btn-apply-filters');

    // Pagination
    const btnPrev = document.getElementById('tech-btn-page-prev');
    const btnNext = document.getElementById('tech-btn-page-next');

    // Subtabs
    const subtabBtnNotes = document.getElementById('tech-subtab-btn-notes');
    const subtabBtnEvidence = document.getElementById('tech-subtab-btn-evidence');
    const subtabBtnRel = document.getElementById('tech-subtab-btn-rel');
    const subtabBtnHandoffs = document.getElementById('tech-subtab-btn-handoffs');
    const subtabBtnTroubleshooting = document.getElementById('tech-subtab-btn-troubleshooting');
    const subtabBtnErrors = document.getElementById('tech-subtab-btn-errors');
    const subtabBtnActivity = document.getElementById('tech-subtab-btn-activity');

    // Module 62 Troubleshooting Hub & Modals
    const btnOpenTroubleshootingHub = document.getElementById('tech-btn-open-troubleshooting-hub');
    const drawerTroubleshootingHub = document.getElementById('drawer-troubleshooting-hub');
    const btnCloseTroubleshootingHub = document.getElementById('btn-close-troubleshooting-hub');
    const btnHubRefresh = document.getElementById('hub-btn-refresh');
    const btnHubSearch = document.getElementById('hub-btn-search');
    const btnHubRecordError = document.getElementById('hub-btn-record-error');
    const modalRecordError = document.getElementById('modal-record-diagnostic-error');
    const formRecordError = document.getElementById('tech-form-record-error');
    const btnCancelRecordErrorTop = document.getElementById('btn-cancel-record-err-top');
    const btnCancelRecordErrorBottom = document.getElementById('btn-cancel-record-err-bottom');
    const modalStartAttempt = document.getElementById('modal-start-troubleshooting');
    const formStartAttempt = document.getElementById('tech-form-start-attempt');
    const btnOpenStartAttemptModal = document.getElementById('tech-btn-start-attempt-modal');
    const btnCancelStartAttemptTop = document.getElementById('btn-cancel-start-ts-top');
    const btnCancelStartAttemptBottom = document.getElementById('btn-cancel-start-ts-bottom');
    const modalAssociateError = document.getElementById('modal-associate-error');
    const formAssociateError = document.getElementById('tech-form-associate-error');
    const btnOpenAssociateError = document.getElementById('tech-btn-open-associate-error');
    const btnCancelAssociateErrorTop = document.getElementById('btn-cancel-associate-err-top');
    const btnCancelAssociateErrorBottom = document.getElementById('btn-cancel-associate-err-bottom');
    const btnCompleteAttempt = document.getElementById('tech-btn-complete-attempt');
    const btnCancelAttempt = document.getElementById('tech-btn-cancel-attempt');

    // Forms
    const formAddNote = document.getElementById('tech-form-add-note');
    const formAddEvidence = document.getElementById('tech-form-add-evidence');
    const formAddRel = document.getElementById('tech-form-add-rel');

    // Case Action Buttons
    const btnActionAssign = document.getElementById('tech-action-assign');
    const btnActionStatus = document.getElementById('tech-action-status');
    const btnActionHandoff = document.getElementById('tech-action-handoff');
    const btnActionResolve = document.getElementById('tech-action-resolve');
    const btnActionReopen = document.getElementById('tech-action-reopen');
    const btnOpenHandoffModal = document.getElementById('tech-btn-open-handoff-modal');

    // Modals
    const modalCreate = document.getElementById('modal-create-tech-case');
    const formCreate = document.getElementById('tech-form-create-case');
    const btnCancelCreate = document.getElementById('btn-cancel-create-tech-case');
    const btnCancelCreateBottom = document.getElementById('btn-cancel-create-case-bottom');

    const modalResolve = document.getElementById('modal-resolve-tech-case');
    const formResolve = document.getElementById('tech-form-resolve-case');
    const btnCancelResolve = document.getElementById('btn-cancel-resolve-tech-case');
    const btnCancelResolveBottom = document.getElementById('btn-cancel-resolve-bottom');

    const modalReopen = document.getElementById('modal-reopen-tech-case');
    const formReopen = document.getElementById('tech-form-reopen-case');
    const btnCancelReopen = document.getElementById('btn-cancel-reopen-tech-case');
    const btnCancelReopenBottom = document.getElementById('btn-cancel-reopen-bottom');

    const modalHandoff = document.getElementById('modal-handoff-tech-case');
    const formHandoff = document.getElementById('tech-form-handoff-case');
    const btnCancelHandoff = document.getElementById('btn-cancel-init-handoff');
    const btnCancelHandoffBottom = document.getElementById('btn-cancel-handoff-bottom');

    const modalAssign = document.getElementById('modal-assign-tech-case');
    const formAssign = document.getElementById('tech-form-assign-case');
    const btnCancelAssign = document.getElementById('btn-cancel-assign-tech-case');
    const btnCancelAssignBottom = document.getElementById('btn-cancel-assign-bottom');

    if (tabNavTech) {
        tabNavTech.addEventListener('click', () => {
            loadTechnicalWorkspaceMetrics();
            loadDiagnosticCases(0);
        });
    }

    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadTechnicalWorkspaceMetrics();
            loadDiagnosticCases(currentTechPage);
            if (selectedTechCase) {
                selectDiagnosticCase(selectedTechCase.caseId);
            }
        });
    }

    // View toggles
    function setView(view) {
        currentTechFilter.view = view;
        if (btnViewAll) btnViewAll.className = view === 'ALL' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnViewMy) btnViewMy.className = view === 'MY' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnViewUnassigned) btnViewUnassigned.className = view === 'UNASSIGNED' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        loadDiagnosticCases(0);
    }

    if (btnViewAll) btnViewAll.addEventListener('click', () => setView('ALL'));
    if (btnViewMy) btnViewMy.addEventListener('click', () => setView('MY'));
    if (btnViewUnassigned) btnViewUnassigned.addEventListener('click', () => setView('UNASSIGNED'));

    if (btnApplyFilters) {
        btnApplyFilters.addEventListener('click', () => {
            currentTechFilter.search = document.getElementById('tech-case-search-input')?.value?.trim() || '';
            currentTechFilter.status = document.getElementById('tech-case-filter-status')?.value || 'ALL';
            currentTechFilter.severity = document.getElementById('tech-case-filter-severity')?.value || 'ALL';
            currentTechFilter.priority = document.getElementById('tech-case-filter-priority')?.value || 'ALL';
            loadDiagnosticCases(0);
        });
    }

    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (currentTechPage > 0) loadDiagnosticCases(currentTechPage - 1);
        });
    }
    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if (currentTechPage < currentTechTotalPages - 1) loadDiagnosticCases(currentTechPage + 1);
        });
    }

    // Subtab navigation
    function setSubtab(subtab) {
        currentTechSubtab = subtab;
        const subtabs = ['notes', 'evidence', 'rel', 'handoffs', 'troubleshooting', 'errors', 'reproduction', 'eng-handoffs', 'problems', 'resolutions', 'activity'];
        subtabs.forEach(s => {
            const btn = document.getElementById(`tech-subtab-btn-${s}`);
            const pane = document.getElementById(`tech-subtab-pane-${s}`);
            if (btn) btn.className = s === subtab ? 'ticket-btn-primary' : 'ticket-btn-secondary';
            if (pane) pane.style.display = s === subtab ? 'block' : 'none';
        });

        if (selectedTechCase) {
            if (subtab === 'notes') loadDiagnosticCaseNotes(selectedTechCase.caseId);
            else if (subtab === 'evidence') loadDiagnosticCaseEvidence(selectedTechCase.caseId);
            else if (subtab === 'rel') loadDiagnosticCaseRelationships(selectedTechCase.caseId);
            else if (subtab === 'handoffs') loadDiagnosticCaseHandoffs(selectedTechCase.caseId);
            else if (subtab === 'troubleshooting') loadCaseTroubleshooting(selectedTechCase.caseId);
            else if (subtab === 'errors') loadCaseErrors(selectedTechCase.caseId);
            else if (subtab === 'reproduction') loadCaseReproductionReports(selectedTechCase.caseId);
            else if (subtab === 'eng-handoffs') loadCaseEngineeringHandoffs(selectedTechCase.caseId);
            else if (subtab === 'problems') loadCaseLinkedProblems(selectedTechCase.caseId);
            else if (subtab === 'resolutions') loadCaseResolutions(selectedTechCase.caseId);
            else if (subtab === 'activity') loadDiagnosticCaseActivities(selectedTechCase.caseId);
        }
    }

    if (subtabBtnNotes) subtabBtnNotes.addEventListener('click', () => setSubtab('notes'));
    if (subtabBtnEvidence) subtabBtnEvidence.addEventListener('click', () => setSubtab('evidence'));
    if (subtabBtnRel) subtabBtnRel.addEventListener('click', () => setSubtab('rel'));
    if (subtabBtnHandoffs) subtabBtnHandoffs.addEventListener('click', () => setSubtab('handoffs'));
    if (subtabBtnTroubleshooting) subtabBtnTroubleshooting.addEventListener('click', () => setSubtab('troubleshooting'));
    if (subtabBtnErrors) subtabBtnErrors.addEventListener('click', () => setSubtab('errors'));
    const subtabBtnReproduction = document.getElementById('tech-subtab-btn-reproduction');
    const subtabBtnEngHandoffs = document.getElementById('tech-subtab-btn-eng-handoffs');
    const subtabBtnProblems = document.getElementById('tech-subtab-btn-problems');
    const subtabBtnResolutions = document.getElementById('tech-subtab-btn-resolutions');
    if (subtabBtnReproduction) subtabBtnReproduction.addEventListener('click', () => setSubtab('reproduction'));
    if (subtabBtnEngHandoffs) subtabBtnEngHandoffs.addEventListener('click', () => setSubtab('eng-handoffs'));
    if (subtabBtnProblems) subtabBtnProblems.addEventListener('click', () => setSubtab('problems'));
    if (subtabBtnResolutions) subtabBtnResolutions.addEventListener('click', () => setSubtab('resolutions'));
    if (subtabBtnActivity) subtabBtnActivity.addEventListener('click', () => setSubtab('activity'));

    // Modal controls - Create Case
    if (btnCreateCase) btnCreateCase.addEventListener('click', () => { if (modalCreate) modalCreate.style.display = 'flex'; });
    if (btnCancelCreate) btnCancelCreate.addEventListener('click', () => { if (modalCreate) modalCreate.style.display = 'none'; });
    if (btnCancelCreateBottom) btnCancelCreateBottom.addEventListener('click', () => { if (modalCreate) modalCreate.style.display = 'none'; });

    if (formCreate) {
        formCreate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ticketRef = document.getElementById('tech-new-ticket-ref')?.value?.trim();
            const title = document.getElementById('tech-new-title')?.value?.trim();
            const desc = document.getElementById('tech-new-desc')?.value?.trim();
            const cat = document.getElementById('tech-new-category')?.value;
            const sev = document.getElementById('tech-new-severity')?.value;
            const pri = document.getElementById('tech-new-priority')?.value;
            const env = document.getElementById('tech-new-env')?.value;
            const feat = document.getElementById('tech-new-feature')?.value?.trim();
            const repro = document.getElementById('tech-new-repro')?.value;
            const assignee = document.getElementById('tech-new-assignee')?.value?.trim();

            try {
                const created = await agentApi.createDiagnosticCase({
                    ticketReference: ticketRef || null,
                    title,
                    description: desc,
                    category: cat,
                    severity: sev,
                    priority: pri,
                    environment: env,
                    affectedFeature: feat || null,
                    reproductionStatus: repro,
                    assignedEngineerId: assignee || null
                });
                if (modalCreate) modalCreate.style.display = 'none';
                formCreate.reset();
                loadTechnicalWorkspaceMetrics();
                await loadDiagnosticCases(0);
                selectDiagnosticCase(created.caseId);
            } catch (err) {
                alert('Failed to create diagnostic case: ' + err.message);
            }
        });
    }

    // Modal controls - Resolve
    if (btnActionResolve) {
        btnActionResolve.addEventListener('click', () => {
            if (!selectedTechCase) return;
            if (modalResolve) modalResolve.style.display = 'flex';
        });
    }
    if (btnCancelResolve) btnCancelResolve.addEventListener('click', () => { if (modalResolve) modalResolve.style.display = 'none'; });
    if (btnCancelResolveBottom) btnCancelResolveBottom.addEventListener('click', () => { if (modalResolve) modalResolve.style.display = 'none'; });

    if (formResolve) {
        formResolve.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const cause = document.getElementById('tech-resolve-cause')?.value;
            const summary = document.getElementById('tech-resolve-summary')?.value?.trim();
            const notes = document.getElementById('tech-resolve-notes')?.value?.trim();

            try {
                await agentApi.resolveDiagnosticCase(selectedTechCase.caseId, {
                    resolutionCauseType: cause,
                    resolutionSummary: summary,
                    resolutionNotes: notes
                });
                if (modalResolve) modalResolve.style.display = 'none';
                formResolve.reset();
                loadTechnicalWorkspaceMetrics();
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to resolve case: ' + err.message);
            }
        });
    }

    // Modal controls - Reopen
    if (btnActionReopen) {
        btnActionReopen.addEventListener('click', () => {
            if (!selectedTechCase) return;
            if (modalReopen) modalReopen.style.display = 'flex';
        });
    }
    if (btnCancelReopen) btnCancelReopen.addEventListener('click', () => { if (modalReopen) modalReopen.style.display = 'none'; });
    if (btnCancelReopenBottom) btnCancelReopenBottom.addEventListener('click', () => { if (modalReopen) modalReopen.style.display = 'none'; });

    if (formReopen) {
        formReopen.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const reason = document.getElementById('tech-reopen-reason')?.value?.trim();

            try {
                await agentApi.reopenDiagnosticCase(selectedTechCase.caseId, { reason });
                if (modalReopen) modalReopen.style.display = 'none';
                formReopen.reset();
                loadTechnicalWorkspaceMetrics();
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to reopen case: ' + err.message);
            }
        });
    }

    // Modal controls - Handoff
    function openHandoffModal() {
        if (!selectedTechCase) return;
        if (modalHandoff) modalHandoff.style.display = 'flex';
    }
    if (btnActionHandoff) btnActionHandoff.addEventListener('click', openHandoffModal);
    if (btnOpenHandoffModal) btnOpenHandoffModal.addEventListener('click', openHandoffModal);
    if (btnCancelHandoff) btnCancelHandoff.addEventListener('click', () => { if (modalHandoff) modalHandoff.style.display = 'none'; });
    if (btnCancelHandoffBottom) btnCancelHandoffBottom.addEventListener('click', () => { if (modalHandoff) modalHandoff.style.display = 'none'; });

    if (formHandoff) {
        formHandoff.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const toEngId = document.getElementById('tech-handoff-to-eng-id')?.value?.trim() || null;
            const toEngName = document.getElementById('tech-handoff-to-eng-name')?.value?.trim() || null;
            const toTeamId = document.getElementById('tech-handoff-to-team-id')?.value?.trim() || null;
            const toTeamName = document.getElementById('tech-handoff-to-team-name')?.value?.trim() || null;
            const reason = document.getElementById('tech-handoff-reason')?.value?.trim();
            const summary = document.getElementById('tech-handoff-summary')?.value?.trim();
            const questions = document.getElementById('tech-handoff-questions')?.value?.trim();

            try {
                await agentApi.initiateDiagnosticHandoff(selectedTechCase.caseId, {
                    toEngineerId: toEngId,
                    toEngineerName: toEngName,
                    toTeamId: toTeamId,
                    toTeamName: toTeamName,
                    reason,
                    investigationSummary: summary,
                    outstandingQuestions: questions
                });
                if (modalHandoff) modalHandoff.style.display = 'none';
                formHandoff.reset();
                loadTechnicalWorkspaceMetrics();
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
                setSubtab('handoffs');
            } catch (err) {
                alert('Failed to initiate handoff: ' + err.message);
            }
        });
    }

    // Modal controls - Assign
    if (btnActionAssign) {
        btnActionAssign.addEventListener('click', () => {
            if (!selectedTechCase) return;
            const engInput = document.getElementById('tech-assign-eng-id');
            const nameInput = document.getElementById('tech-assign-eng-name');
            const teamInput = document.getElementById('tech-assign-team-id');
            const teamNameInput = document.getElementById('tech-assign-team-name');
            if (engInput) engInput.value = selectedTechCase.assignedEngineerId || '';
            if (nameInput) nameInput.value = selectedTechCase.assignedEngineerName || '';
            if (teamInput) teamInput.value = selectedTechCase.owningTeamId || '';
            if (teamNameInput) teamNameInput.value = selectedTechCase.owningTeamName || '';
            if (modalAssign) modalAssign.style.display = 'flex';
        });
    }
    if (btnCancelAssign) btnCancelAssign.addEventListener('click', () => { if (modalAssign) modalAssign.style.display = 'none'; });
    if (btnCancelAssignBottom) btnCancelAssignBottom.addEventListener('click', () => { if (modalAssign) modalAssign.style.display = 'none'; });

    if (formAssign) {
        formAssign.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const engId = document.getElementById('tech-assign-eng-id')?.value?.trim() || null;
            const engName = document.getElementById('tech-assign-eng-name')?.value?.trim() || null;
            const teamId = document.getElementById('tech-assign-team-id')?.value?.trim() || null;
            const teamName = document.getElementById('tech-assign-team-name')?.value?.trim() || null;

            try {
                await agentApi.assignDiagnosticCase(selectedTechCase.caseId, {
                    assignedEngineerId: engId,
                    assignedEngineerName: engName,
                    owningTeamId: teamId,
                    owningTeamName: teamName
                });
                if (modalAssign) modalAssign.style.display = 'none';
                loadTechnicalWorkspaceMetrics();
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to assign case: ' + err.message);
            }
        });
    }

    // Status transition dropdown/action
    if (btnActionStatus) {
        btnActionStatus.addEventListener('click', async () => {
            if (!selectedTechCase) return;
            const newStatus = prompt(`Enter new status for ${selectedTechCase.caseReference}:\n(TRIAGED, IN_PROGRESS, WAITING_FOR_INFORMATION, WAITING_FOR_INTERNAL_HANDOFF, CLOSED)`);
            if (!newStatus) return;
            const reason = prompt('Optional transition reason:');
            try {
                await agentApi.transitionDiagnosticCaseStatus(selectedTechCase.caseId, {
                    status: newStatus.trim().toUpperCase(),
                    reason: reason || 'Manual transition from workspace'
                });
                loadTechnicalWorkspaceMetrics();
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Status transition failed: ' + err.message);
            }
        });
    }

    // Subtab Form: Add Investigation Note
    if (formAddNote) {
        formAddNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const entryType = document.getElementById('tech-input-note-type')?.value;
            const vis = document.getElementById('tech-input-note-vis')?.value;
            const summary = document.getElementById('tech-input-note-summary')?.value?.trim();
            const details = document.getElementById('tech-input-note-details')?.value?.trim();

            try {
                await agentApi.addDiagnosticInvestigationEntry(selectedTechCase.caseId, {
                    entryType,
                    visibility: vis,
                    summary,
                    details
                });
                formAddNote.reset();
                loadDiagnosticCaseNotes(selectedTechCase.caseId);
                loadDiagnosticCases(currentTechPage);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to add investigation note: ' + err.message);
            }
        });
    }

    // Subtab Form: Add Evidence
    if (formAddEvidence) {
        formAddEvidence.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const evidType = document.getElementById('tech-input-evid-type')?.value;
            const title = document.getElementById('tech-input-evid-title')?.value?.trim();
            const payload = document.getElementById('tech-input-evid-payload')?.value?.trim();
            const isSensitive = document.getElementById('tech-input-evid-sensitive')?.checked || false;

            try {
                await agentApi.addDiagnosticEvidence(selectedTechCase.caseId, {
                    evidenceType: evidType,
                    title,
                    contentPayload: payload,
                    isSensitive
                });
                formAddEvidence.reset();
                loadDiagnosticCaseEvidence(selectedTechCase.caseId);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to attach evidence: ' + err.message);
            }
        });
    }

    // Subtab Form: Add Relationship
    if (formAddRel) {
        formAddRel.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const target = document.getElementById('tech-input-rel-target')?.value?.trim();
            const relType = document.getElementById('tech-input-rel-type')?.value;

            try {
                await agentApi.addDiagnosticCaseRelationship(selectedTechCase.caseId, {
                    targetCaseId: target,
                    relationshipType: relType
                });
                formAddRel.reset();
                loadDiagnosticCaseRelationships(selectedTechCase.caseId);
                selectDiagnosticCase(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to link case: ' + err.message);
            }
        });
    }

    // =========================================================================
    // Module 62: Troubleshooting Hub & Modals Event Listeners
    // =========================================================================

    if (btnOpenTroubleshootingHub) {
        btnOpenTroubleshootingHub.addEventListener('click', () => {
            if (drawerTroubleshootingHub) drawerTroubleshootingHub.style.display = 'flex';
            loadTroubleshootingSummary();
            loadDiagnosticErrorsHub();
        });
    }

    if (btnCloseTroubleshootingHub) {
        btnCloseTroubleshootingHub.addEventListener('click', () => {
            if (drawerTroubleshootingHub) drawerTroubleshootingHub.style.display = 'none';
        });
    }

    if (btnHubRefresh) {
        btnHubRefresh.addEventListener('click', () => {
            loadTroubleshootingSummary();
            loadDiagnosticErrorsHub();
        });
    }

    if (btnHubSearch) {
        btnHubSearch.addEventListener('click', () => {
            const q = document.getElementById('hub-search-query')?.value?.trim();
            const cat = document.getElementById('hub-filter-category')?.value;
            const stat = document.getElementById('hub-filter-status')?.value;
            loadDiagnosticErrorsHub({ query: q, category: cat, status: stat });
        });
    }

    if (btnHubRecordError) {
        btnHubRecordError.addEventListener('click', () => {
            if (modalRecordError) modalRecordError.style.display = 'flex';
        });
    }
    if (btnCancelRecordErrorTop) btnCancelRecordErrorTop.addEventListener('click', () => { if (modalRecordError) modalRecordError.style.display = 'none'; });
    if (btnCancelRecordErrorBottom) btnCancelRecordErrorBottom.addEventListener('click', () => { if (modalRecordError) modalRecordError.style.display = 'none'; });

    if (formRecordError) {
        formRecordError.addEventListener('submit', async (e) => {
            e.preventDefault();
            const cat = document.getElementById('err-new-category')?.value;
            const comp = document.getElementById('err-new-component')?.value?.trim();
            const method = document.getElementById('err-new-method')?.value;
            const statusCode = document.getElementById('err-new-status-code')?.value;
            const sev = document.getElementById('err-new-severity')?.value;
            const endpoint = document.getElementById('err-new-endpoint')?.value?.trim();
            const corr = document.getElementById('err-new-correlation')?.value?.trim();
            const summary = document.getElementById('err-new-summary')?.value?.trim();
            const details = document.getElementById('err-new-details')?.value?.trim();

            try {
                await agentApi.recordDiagnosticError({
                    category: cat,
                    serviceComponent: comp,
                    httpMethod: method,
                    httpStatus: statusCode ? parseInt(statusCode, 10) : null,
                    severity: sev,
                    endpointTemplate: endpoint,
                    correlationId: corr,
                    errorSummary: summary,
                    rawDetails: details,
                    caseId: selectedTechCase ? selectedTechCase.caseId : null
                });
                formRecordError.reset();
                if (modalRecordError) modalRecordError.style.display = 'none';
                loadTroubleshootingSummary();
                loadDiagnosticErrorsHub();
                if (selectedTechCase) loadCaseErrors(selectedTechCase.caseId);
                alert('Diagnostic error recorded successfully (secrets redacted)');
            } catch (err) {
                alert('Failed to record error observation: ' + err.message);
            }
        });
    }

    // Modal: Start Attempt
    if (btnOpenStartAttemptModal) {
        btnOpenStartAttemptModal.addEventListener('click', async () => {
            if (!selectedTechCase) {
                alert('Please select a diagnostic case first.');
                return;
            }
            const caseInput = document.getElementById('ts-target-case-id');
            if (caseInput) caseInput.value = `${selectedTechCase.caseReference} (${selectedTechCase.caseId})`;

            const selectPb = document.getElementById('ts-select-playbook');
            if (selectPb) {
                selectPb.innerHTML = '<option value="">Loading playbooks...</option>';
                try {
                    const playbooks = await agentApi.getTroubleshootingPlaybooks();
                    selectPb.innerHTML = '<option value="">Select a playbook...</option>' +
                        playbooks.map(p => `<option value="${p.playbookId}">${p.title} (${p.category})</option>`).join('');
                } catch (err) {
                    selectPb.innerHTML = '<option value="">Failed to load playbooks</option>';
                }
            }
            if (modalStartAttempt) modalStartAttempt.style.display = 'flex';
        });
    }

    const selectPbEl = document.getElementById('ts-select-playbook');
    if (selectPbEl) {
        selectPbEl.addEventListener('change', async () => {
            const pbId = selectPbEl.value;
            const previewEl = document.getElementById('ts-playbook-preview');
            if (!pbId) {
                if (previewEl) previewEl.style.display = 'none';
                return;
            }
            try {
                const pb = await agentApi.getTroubleshootingPlaybook(pbId);
                if (previewEl) {
                    previewEl.style.display = 'block';
                    document.getElementById('ts-playbook-desc').textContent = pb.description;
                    document.getElementById('ts-playbook-steps-count').textContent = `Total Steps: ${pb.steps ? pb.steps.length : 0}`;
                }
            } catch (err) {
                console.error(err);
            }
        });
    }

    if (btnCancelStartAttemptTop) btnCancelStartAttemptTop.addEventListener('click', () => { if (modalStartAttempt) modalStartAttempt.style.display = 'none'; });
    if (btnCancelStartAttemptBottom) btnCancelStartAttemptBottom.addEventListener('click', () => { if (modalStartAttempt) modalStartAttempt.style.display = 'none'; });

    if (formStartAttempt) {
        formStartAttempt.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const pbId = document.getElementById('ts-select-playbook')?.value;
            if (!pbId) return;

            try {
                await agentApi.startTroubleshootingAttempt({
                    caseId: selectedTechCase.caseId,
                    playbookId: pbId
                });
                if (modalStartAttempt) modalStartAttempt.style.display = 'none';
                loadCaseTroubleshooting(selectedTechCase.caseId);
                loadCaseTroubleshootingCount(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to start troubleshooting attempt: ' + err.message);
            }
        });
    }

    // Modal: Associate Error
    if (btnOpenAssociateError) {
        btnOpenAssociateError.addEventListener('click', () => {
            if (!selectedTechCase) {
                alert('Please select a diagnostic case first.');
                return;
            }
            if (modalAssociateError) modalAssociateError.style.display = 'flex';
        });
    }
    if (btnCancelAssociateErrorTop) btnCancelAssociateErrorTop.addEventListener('click', () => { if (modalAssociateError) modalAssociateError.style.display = 'none'; });
    if (btnCancelAssociateErrorBottom) btnCancelAssociateErrorBottom.addEventListener('click', () => { if (modalAssociateError) modalAssociateError.style.display = 'none'; });

    if (formAssociateError) {
        formAssociateError.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const errId = document.getElementById('associate-error-id-input')?.value?.trim();
            if (!errId) return;

            try {
                await agentApi.associateDiagnosticError(errId, { caseId: selectedTechCase.caseId });
                formAssociateError.reset();
                if (modalAssociateError) modalAssociateError.style.display = 'none';
                loadCaseErrors(selectedTechCase.caseId);
                loadCaseErrorsCount(selectedTechCase.caseId);
                alert('Error successfully linked to case');
            } catch (err) {
                alert('Failed to associate error: ' + err.message);
            }
        });
    }

    // Active Attempt Complete & Cancel Actions
    if (btnCompleteAttempt) {
        btnCompleteAttempt.addEventListener('click', async () => {
            const attemptId = document.getElementById('tech-active-attempt-id')?.dataset?.attemptId;
            if (!attemptId) return;
            const outcome = document.getElementById('tech-complete-outcome-select')?.value;
            const notes = document.getElementById('tech-complete-outcome-notes')?.value?.trim();

            try {
                await agentApi.completeTroubleshootingAttempt(attemptId, {
                    finalOutcome: outcome,
                    outcomeNotes: notes
                });
                if (selectedTechCase) {
                    loadCaseTroubleshooting(selectedTechCase.caseId);
                    selectDiagnosticCase(selectedTechCase.caseId);
                }
            } catch (err) {
                alert('Failed to complete attempt: ' + err.message);
            }
        });
    }

    if (btnCancelAttempt) {
        btnCancelAttempt.addEventListener('click', async () => {
            const attemptId = document.getElementById('tech-active-attempt-id')?.dataset?.attemptId;
            if (!attemptId) return;
            const reason = prompt('Reason for cancelling this troubleshooting attempt:', 'Cancelled by engineer');
            if (reason === null) return;

            try {
                await agentApi.cancelTroubleshootingAttempt(attemptId, { reason });
                if (selectedTechCase) {
                    loadCaseTroubleshooting(selectedTechCase.caseId);
                    selectDiagnosticCase(selectedTechCase.caseId);
                }
            } catch (err) {
                alert('Failed to cancel attempt: ' + err.message);
            }
        });
    }

    // =========================================================================
    // Module 63: Reproduction & Engineering Handoff Modal Handlers
    // =========================================================================

    // Create Reproduction Report Modal
    const btnOpenCreateRepro = document.getElementById('tech-btn-open-create-repro');
    const modalCreateRepro = document.getElementById('modal-create-reproduction-report');
    const formCreateRepro = document.getElementById('tech-form-create-repro');
    const btnCancelCreateReproTop = document.getElementById('btn-cancel-create-repro-top');
    const btnCancelCreateReproBottom = document.getElementById('btn-cancel-create-repro-bottom');

    if (btnOpenCreateRepro) {
        btnOpenCreateRepro.addEventListener('click', () => {
            if (!selectedTechCase) {
                alert('Please select a diagnostic case first.');
                return;
            }
            if (modalCreateRepro) modalCreateRepro.style.display = 'flex';
        });
    }
    if (btnCancelCreateReproTop) btnCancelCreateReproTop.addEventListener('click', () => { if (modalCreateRepro) modalCreateRepro.style.display = 'none'; });
    if (btnCancelCreateReproBottom) btnCancelCreateReproBottom.addEventListener('click', () => { if (modalCreateRepro) modalCreateRepro.style.display = 'none'; });

    if (formCreateRepro) {
        formCreateRepro.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;

            try {
                await agentApi.createReproductionReport({
                    caseId: selectedTechCase.caseId,
                    title: document.getElementById('repro-new-title')?.value?.trim(),
                    problemSummary: document.getElementById('repro-new-summary')?.value?.trim(),
                    preconditions: document.getElementById('repro-new-preconditions')?.value?.trim(),
                    severity: document.getElementById('repro-new-severity')?.value,
                    environment: document.getElementById('repro-new-env')?.value?.trim() || 'PRODUCTION',
                    appVersion: document.getElementById('repro-new-app-version')?.value?.trim(),
                    suspectedComponent: document.getElementById('repro-new-component')?.value?.trim()
                });
                formCreateRepro.reset();
                if (modalCreateRepro) modalCreateRepro.style.display = 'none';
                loadCaseReproductionReports(selectedTechCase.caseId);
                loadCaseReproductionCount(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to create reproduction report: ' + err.message);
            }
        });
    }

    // Add Reproduction Step Modal
    const btnOpenAddStep = document.getElementById('tech-btn-open-add-step');
    const modalAddStep = document.getElementById('modal-add-reproduction-step');
    const formAddStep = document.getElementById('tech-form-add-step');
    const btnCancelAddStepTop = document.getElementById('btn-cancel-add-step-top');
    const btnCancelAddStepBottom = document.getElementById('btn-cancel-add-step-bottom');

    if (btnOpenAddStep) {
        btnOpenAddStep.addEventListener('click', () => {
            if (modalAddStep) modalAddStep.style.display = 'flex';
        });
    }
    if (btnCancelAddStepTop) btnCancelAddStepTop.addEventListener('click', () => { if (modalAddStep) modalAddStep.style.display = 'none'; });
    if (btnCancelAddStepBottom) btnCancelAddStepBottom.addEventListener('click', () => { if (modalAddStep) modalAddStep.style.display = 'none'; });

    if (formAddStep) {
        formAddStep.addEventListener('submit', async (e) => {
            e.preventDefault();
            const reportId = document.getElementById('tech-active-repro-id')?.dataset?.reportId;
            if (!reportId) return;

            try {
                await agentApi.addReproductionStep(reportId, {
                    actionPerformed: document.getElementById('repro-step-action')?.value?.trim(),
                    expectedBehavior: document.getElementById('repro-step-expected')?.value?.trim(),
                    observedBehavior: document.getElementById('repro-step-observed')?.value?.trim(),
                    evidenceReferenceId: document.getElementById('repro-step-evid-id')?.value?.trim(),
                    notes: document.getElementById('repro-step-notes')?.value?.trim()
                });
                formAddStep.reset();
                if (modalAddStep) modalAddStep.style.display = 'none';
                const rep = await agentApi.getReproductionReport(reportId);
                selectReproductionReport(rep);
            } catch (err) {
                alert('Failed to add reproduction step: ' + err.message);
            }
        });
    }

    // Record Reproduction Attempt Modal
    const btnOpenRecordAttempt = document.getElementById('tech-btn-open-record-attempt');
    const modalRecordAttempt = document.getElementById('modal-record-reproduction-attempt');
    const formRecordAttempt = document.getElementById('tech-form-record-attempt');
    const btnCancelRecordAttemptTop = document.getElementById('btn-cancel-record-attempt-top');
    const btnCancelRecordAttemptBottom = document.getElementById('btn-cancel-record-attempt-bottom');

    if (btnOpenRecordAttempt) {
        btnOpenRecordAttempt.addEventListener('click', () => {
            if (modalRecordAttempt) modalRecordAttempt.style.display = 'flex';
        });
    }
    if (btnCancelRecordAttemptTop) btnCancelRecordAttemptTop.addEventListener('click', () => { if (modalRecordAttempt) modalRecordAttempt.style.display = 'none'; });
    if (btnCancelRecordAttemptBottom) btnCancelRecordAttemptBottom.addEventListener('click', () => { if (modalRecordAttempt) modalRecordAttempt.style.display = 'none'; });

    if (formRecordAttempt) {
        formRecordAttempt.addEventListener('submit', async (e) => {
            e.preventDefault();
            const reportId = document.getElementById('tech-active-repro-id')?.dataset?.reportId;
            if (!reportId) return;

            try {
                await agentApi.recordReproductionAttempt(reportId, {
                    outcome: document.getElementById('repro-attempt-outcome')?.value,
                    environment: document.getElementById('repro-attempt-env')?.value?.trim(),
                    appVersion: document.getElementById('repro-attempt-app-version')?.value?.trim(),
                    attemptNotes: document.getElementById('repro-attempt-notes')?.value?.trim(),
                    blockers: document.getElementById('repro-attempt-blockers')?.value?.trim()
                });
                formRecordAttempt.reset();
                if (modalRecordAttempt) modalRecordAttempt.style.display = 'none';
                const rep = await agentApi.getReproductionReport(reportId);
                selectReproductionReport(rep);
                if (selectedTechCase) {
                    loadCaseReproductionReports(selectedTechCase.caseId);
                    selectDiagnosticCase(selectedTechCase.caseId);
                }
            } catch (err) {
                alert('Failed to record reproduction attempt: ' + err.message);
            }
        });
    }

    // Evaluate Reproduction Outcome Action
    const btnEvaluateOutcome = document.getElementById('tech-btn-evaluate-outcome');
    if (btnEvaluateOutcome) {
        btnEvaluateOutcome.addEventListener('click', async () => {
            const reportId = document.getElementById('tech-active-repro-id')?.dataset?.reportId;
            if (!reportId) return;
            const outcome = document.getElementById('tech-select-eval-outcome')?.value;

            try {
                await agentApi.evaluateReproductionOutcome(reportId, {
                    outcome,
                    verificationNotes: 'Outcome evaluated from technical workspace'
                });
                const rep = await agentApi.getReproductionReport(reportId);
                selectReproductionReport(rep);
                if (selectedTechCase) {
                    loadCaseReproductionReports(selectedTechCase.caseId);
                    selectDiagnosticCase(selectedTechCase.caseId);
                }
            } catch (err) {
                alert('Failed to evaluate outcome: ' + err.message);
            }
        });
    }

    // Create Engineering Handoff Modal
    const btnOpenCreateHandoff = document.getElementById('tech-btn-open-create-handoff');
    const modalCreateHandoff = document.getElementById('modal-create-engineering-handoff');
    const formCreateHandoff = document.getElementById('tech-form-create-handoff');
    const btnCancelCreateHandoffTop = document.getElementById('btn-cancel-create-handoff-top');
    const btnCancelCreateHandoffBottom = document.getElementById('btn-cancel-create-handoff-bottom');

    if (btnOpenCreateHandoff) {
        btnOpenCreateHandoff.addEventListener('click', () => {
            if (!selectedTechCase) {
                alert('Please select a diagnostic case first.');
                return;
            }
            if (modalCreateHandoff) modalCreateHandoff.style.display = 'flex';
        });
    }
    if (btnCancelCreateHandoffTop) btnCancelCreateHandoffTop.addEventListener('click', () => { if (modalCreateHandoff) modalCreateHandoff.style.display = 'none'; });
    if (btnCancelCreateHandoffBottom) btnCancelCreateHandoffBottom.addEventListener('click', () => { if (modalCreateHandoff) modalCreateHandoff.style.display = 'none'; });

    if (formCreateHandoff) {
        formCreateHandoff.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedTechCase) return;
            const activeReportId = document.getElementById('tech-active-repro-id')?.dataset?.reportId || null;

            try {
                await agentApi.createEngineeringHandoff({
                    caseId: selectedTechCase.caseId,
                    reportId: activeReportId,
                    title: document.getElementById('handoff-new-title')?.value?.trim(),
                    targetEngineeringTeam: document.getElementById('handoff-new-team')?.value?.trim(),
                    problemSummary: document.getElementById('handoff-new-summary')?.value?.trim(),
                    userBusinessImpact: document.getElementById('handoff-new-impact')?.value?.trim(),
                    expectedBehavior: document.getElementById('handoff-new-expected')?.value?.trim(),
                    observedBehavior: document.getElementById('handoff-new-observed')?.value?.trim(),
                    reproductionInstructions: document.getElementById('handoff-new-instructions')?.value?.trim(),
                    severity: document.getElementById('handoff-new-severity')?.value,
                    priority: document.getElementById('handoff-new-priority')?.value,
                    environment: document.getElementById('handoff-new-env')?.value?.trim() || 'PRODUCTION',
                    appVersion: document.getElementById('handoff-new-app-version')?.value?.trim(),
                    suspectedComponent: document.getElementById('handoff-new-component')?.value?.trim()
                });
                formCreateHandoff.reset();
                if (modalCreateHandoff) modalCreateHandoff.style.display = 'none';
                loadCaseEngineeringHandoffs(selectedTechCase.caseId);
                loadCaseEngineeringHandoffsCount(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to create engineering handoff: ' + err.message);
            }
        });
    }

    // Submit Engineering Handoff
    const btnSubmitHandoff = document.getElementById('tech-btn-submit-handoff');
    if (btnSubmitHandoff) {
        btnSubmitHandoff.addEventListener('click', async () => {
            const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
            if (!handoffId) return;

            try {
                await agentApi.submitEngineeringHandoff(handoffId);
                alert(`Engineering handoff ${handoffId} submitted successfully!`);
                const h = await agentApi.getEngineeringHandoff(handoffId);
                selectEngineeringHandoff(h);
                if (selectedTechCase) loadCaseEngineeringHandoffs(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to submit handoff: ' + err.message);
            }
        });
    }

    // Accept Handoff
    const btnAcceptHandoff = document.getElementById('tech-btn-accept-handoff');
    if (btnAcceptHandoff) {
        btnAcceptHandoff.addEventListener('click', async () => {
            const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
            if (!handoffId) return;

            try {
                await agentApi.acceptEngineeringHandoff(handoffId, {});
                const h = await agentApi.getEngineeringHandoff(handoffId);
                selectEngineeringHandoff(h);
                if (selectedTechCase) loadCaseEngineeringHandoffs(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to accept handoff: ' + err.message);
            }
        });
    }

    // Reject Handoff
    const btnRejectHandoff = document.getElementById('tech-btn-reject-handoff');
    if (btnRejectHandoff) {
        btnRejectHandoff.addEventListener('click', async () => {
            const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
            if (!handoffId) return;
            const reason = prompt('Please provide rejection reason / missing technical evidence:');
            if (!reason) return;

            try {
                await agentApi.rejectEngineeringHandoff(handoffId, { rejectionReason: reason });
                const h = await agentApi.getEngineeringHandoff(handoffId);
                selectEngineeringHandoff(h);
                if (selectedTechCase) loadCaseEngineeringHandoffs(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to reject handoff: ' + err.message);
            }
        });
    }

    // Complete Handoff
    const btnCompleteHandoff = document.getElementById('tech-btn-complete-handoff');
    if (btnCompleteHandoff) {
        btnCompleteHandoff.addEventListener('click', async () => {
            const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
            if (!handoffId) return;
            const ref = prompt('Resolution reference (e.g. PR #482, Hotfix v2.14.1):');
            if (!ref) return;

            try {
                await agentApi.completeEngineeringHandoff(handoffId, { resolutionReference: ref });
                const h = await agentApi.getEngineeringHandoff(handoffId);
                selectEngineeringHandoff(h);
                if (selectedTechCase) loadCaseEngineeringHandoffs(selectedTechCase.caseId);
            } catch (err) {
                alert('Failed to complete handoff: ' + err.message);
            }
        });
    }

    // Request Clarification Modal
    const btnOpenRequestClarif = document.getElementById('tech-btn-open-request-clarification');
    const modalRequestClarif = document.getElementById('modal-request-clarification');
    const formRequestClarif = document.getElementById('tech-form-request-clarif');
    const btnCancelRequestClarifTop = document.getElementById('btn-cancel-request-clarif-top');
    const btnCancelRequestClarifBottom = document.getElementById('btn-cancel-request-clarif-bottom');

    if (btnOpenRequestClarif) {
        btnOpenRequestClarif.addEventListener('click', () => {
            if (modalRequestClarif) modalRequestClarif.style.display = 'flex';
        });
    }
    if (btnCancelRequestClarifTop) btnCancelRequestClarifTop.addEventListener('click', () => { if (modalRequestClarif) modalRequestClarif.style.display = 'none'; });
    if (btnCancelRequestClarifBottom) btnCancelRequestClarifBottom.addEventListener('click', () => { if (modalRequestClarif) modalRequestClarif.style.display = 'none'; });

    if (formRequestClarif) {
        formRequestClarif.addEventListener('submit', async (e) => {
            e.preventDefault();
            const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
            if (!handoffId) return;

            try {
                await agentApi.requestHandoffClarification(handoffId, {
                    question: document.getElementById('handoff-clarif-question')?.value?.trim()
                });
                formRequestClarif.reset();
                if (modalRequestClarif) modalRequestClarif.style.display = 'none';
                const h = await agentApi.getEngineeringHandoff(handoffId);
                selectEngineeringHandoff(h);
            } catch (err) {
                alert('Failed to request clarification: ' + err.message);
            }
        });
    }

    // Respond Clarification Modal
    const modalRespondClarif = document.getElementById('modal-respond-clarification');
    const formRespondClarif = document.getElementById('tech-form-respond-clarif');
    const btnCancelRespondClarifTop = document.getElementById('btn-cancel-respond-clarif-top');
    const btnCancelRespondClarifBottom = document.getElementById('btn-cancel-respond-clarif-bottom');

    if (btnCancelRespondClarifTop) btnCancelRespondClarifTop.addEventListener('click', () => { if (modalRespondClarif) modalRespondClarif.style.display = 'none'; });
    if (btnCancelRespondClarifBottom) btnCancelRespondClarifBottom.addEventListener('click', () => { if (modalRespondClarif) modalRespondClarif.style.display = 'none'; });

    if (formRespondClarif) {
        formRespondClarif.addEventListener('submit', async (e) => {
            e.preventDefault();
            const clarifId = document.getElementById('handoff-clarif-id-input')?.value;
            if (!clarifId) return;

            try {
                await agentApi.respondHandoffClarification(clarifId, {
                    response: document.getElementById('handoff-clarif-response')?.value?.trim(),
                    attachedEvidenceId: document.getElementById('handoff-clarif-evid-id')?.value?.trim() || null
                });
                formRespondClarif.reset();
                if (modalRespondClarif) modalRespondClarif.style.display = 'none';
                const handoffId = document.getElementById('tech-active-handoff-id')?.dataset?.handoffId;
                if (handoffId) {
                    const h = await agentApi.getEngineeringHandoff(handoffId);
                    selectEngineeringHandoff(h);
                }
            } catch (err) {
                alert('Failed to respond to clarification: ' + err.message);
            }
        });
    }

    // =========================================================================
    // Module 64 & 65: Problem Management, Verification & Resolutions Wiring
    // =========================================================================

    const btnOpenCasesHub = document.getElementById('tech-btn-open-cases-hub');
    const btnOpenProblemsHub = document.getElementById('tech-btn-open-problems-hub');
    const btnOpenDetectionsHub = document.getElementById('tech-btn-open-detections-hub');
    const btnOpenResolutionsHub = document.getElementById('tech-btn-open-resolutions-hub');
    const btnOpenBillingHub = document.getElementById('tech-btn-open-billing-hub');
    const viewCases = document.getElementById('tech-view-cases-section');
    const viewProblems = document.getElementById('tech-view-problems-section');
    const viewDetections = document.getElementById('tech-view-detections-section');
    const viewResolutions = document.getElementById('tech-view-resolutions-section');
    const viewBilling = document.getElementById('billing-view-section');
    const btnCreateProblem = document.getElementById('tech-btn-create-problem');
    const btnCreateResolution = document.getElementById('tech-btn-create-resolution');
    const btnCreateBillingCase = document.getElementById('tech-btn-create-billing-case');

    function switchTechMainView(viewName) {
        if (viewCases) viewCases.style.display = viewName === 'cases' ? 'block' : 'none';
        if (viewProblems) viewProblems.style.display = viewName === 'problems' ? 'block' : 'none';
        if (viewDetections) viewDetections.style.display = viewName === 'detections' ? 'block' : 'none';
        if (viewResolutions) viewResolutions.style.display = viewName === 'resolutions' ? 'block' : 'none';
        if (viewBilling) viewBilling.style.display = viewName === 'billing' ? 'block' : 'none';

        if (btnOpenCasesHub) btnOpenCasesHub.className = viewName === 'cases' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnOpenProblemsHub) btnOpenProblemsHub.className = viewName === 'problems' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnOpenDetectionsHub) btnOpenDetectionsHub.className = viewName === 'detections' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnOpenResolutionsHub) btnOpenResolutionsHub.className = viewName === 'resolutions' ? 'ticket-btn-primary' : 'ticket-btn-secondary';
        if (btnOpenBillingHub) btnOpenBillingHub.className = viewName === 'billing' ? 'ticket-btn-primary' : 'ticket-btn-secondary';

        if (btnCreateCase) btnCreateCase.style.display = viewName === 'cases' ? 'inline-block' : 'none';
        if (btnCreateProblem) btnCreateProblem.style.display = viewName === 'problems' ? 'inline-block' : 'none';
        if (btnCreateResolution) btnCreateResolution.style.display = viewName === 'resolutions' ? 'inline-block' : 'none';
        if (btnCreateBillingCase) btnCreateBillingCase.style.display = viewName === 'billing' ? 'inline-block' : 'none';

        if (viewName === 'problems') {
            loadProblemStats();
            loadProblems();
        } else if (viewName === 'detections') {
            loadDetectionCandidates();
        } else if (viewName === 'resolutions') {
            loadResolutionStats();
            loadResolutions();
        } else if (viewName === 'billing') {
            loadBillingStats();
            loadBillingCases();
        }
    }

    if (btnOpenCasesHub) btnOpenCasesHub.addEventListener('click', () => switchTechMainView('cases'));
    if (btnOpenProblemsHub) btnOpenProblemsHub.addEventListener('click', () => switchTechMainView('problems'));
    if (btnOpenDetectionsHub) btnOpenDetectionsHub.addEventListener('click', () => switchTechMainView('detections'));
    if (btnOpenResolutionsHub) btnOpenResolutionsHub.addEventListener('click', () => switchTechMainView('resolutions'));
    if (btnOpenBillingHub) btnOpenBillingHub.addEventListener('click', () => switchTechMainView('billing'));

    // Create Problem modal triggers
    const modalCreateProblem = document.getElementById('modal-create-problem');
    const formCreateProblem = document.getElementById('tech-form-create-problem');
    const btnOpenCreateProblemModal = document.getElementById('tech-btn-open-create-problem-modal');
    const btnCancelCreateProbTop = document.getElementById('btn-cancel-create-problem-top');
    const btnCancelCreateProbBottom = document.getElementById('btn-cancel-create-problem-bottom');

    if (btnCreateProblem) btnCreateProblem.addEventListener('click', () => { if (modalCreateProblem) modalCreateProblem.style.display = 'flex'; });
    if (btnOpenCreateProblemModal) btnOpenCreateProblemModal.addEventListener('click', () => { if (modalCreateProblem) modalCreateProblem.style.display = 'flex'; });
    if (btnCancelCreateProbTop) btnCancelCreateProbTop.addEventListener('click', () => { if (modalCreateProblem) modalCreateProblem.style.display = 'none'; });
    if (btnCancelCreateProbBottom) btnCancelCreateProbBottom.addEventListener('click', () => { if (modalCreateProblem) modalCreateProblem.style.display = 'none'; });

    if (formCreateProblem) {
        formCreateProblem.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await agentApi.createProblem({
                    title: document.getElementById('tech-prob-new-title')?.value?.trim(),
                    category: document.getElementById('tech-prob-new-category')?.value,
                    severity: document.getElementById('tech-prob-new-severity')?.value,
                    priority: document.getElementById('tech-prob-new-priority')?.value,
                    affectedComponent: document.getElementById('tech-prob-new-component')?.value?.trim() || null,
                    affectedService: document.getElementById('tech-prob-new-service')?.value?.trim() || null,
                    summary: document.getElementById('tech-prob-new-summary')?.value?.trim() || null,
                    description: document.getElementById('tech-prob-new-desc')?.value?.trim(),
                    suspectedRootCause: document.getElementById('tech-prob-new-suspected-cause')?.value?.trim() || null
                });
                if (modalCreateProblem) modalCreateProblem.style.display = 'none';
                formCreateProblem.reset();
                loadProblemStats();
                loadProblems();
            } catch (err) {
                alert('Failed to create problem: ' + err.message);
            }
        });
    }

    // Problem search & filters
    const btnApplyProblemFilters = document.getElementById('tech-btn-apply-problem-filters');
    const inputProblemSearch = document.getElementById('tech-problem-search-input');
    const selProblemStatus = document.getElementById('tech-problem-filter-status');
    const selProblemSeverity = document.getElementById('tech-problem-filter-severity');
    const selProblemCategory = document.getElementById('tech-problem-filter-category');

    function applyProblemFilters() {
        loadProblems({
            status: selProblemStatus?.value,
            severity: selProblemSeverity?.value,
            category: selProblemCategory?.value,
            search: inputProblemSearch?.value?.trim()
        });
    }

    if (btnApplyProblemFilters) btnApplyProblemFilters.addEventListener('click', applyProblemFilters);
    if (inputProblemSearch) {
        inputProblemSearch.addEventListener('keyup', (e) => {
            if (e.key === 'Enter') applyProblemFilters();
        });
    }

    // Problem Detail Inspector Tabs & Controls
    const modalProblemDetail = document.getElementById('modal-problem-detail');
    const btnCloseProblemDetail = document.getElementById('btn-close-problem-detail');
    if (btnCloseProblemDetail) btnCloseProblemDetail.addEventListener('click', () => { if (modalProblemDetail) modalProblemDetail.style.display = 'none'; });

    const ptabs = ['overview', 'cases', 'hypotheses', 'fivewhys', 'workarounds', 'actions', 'events'];
    ptabs.forEach(tab => {
        const btn = document.getElementById(`ptab-btn-${tab}`);
        if (btn) {
            btn.addEventListener('click', () => {
                ptabs.forEach(t => {
                    const b = document.getElementById(`ptab-btn-${t}`);
                    const p = document.getElementById(`ptab-pane-${t}`);
                    if (b) b.className = t === tab ? 'ticket-btn-primary' : 'ticket-btn-secondary';
                    if (p) p.style.display = t === tab ? 'block' : 'none';
                });
            });
        }
    });

    // Problem Status Update
    const btnUpdatePdetailStatus = document.getElementById('btn-update-pdetail-status');
    if (btnUpdatePdetailStatus) {
        btnUpdatePdetailStatus.addEventListener('click', async () => {
            const probId = modalProblemDetail?.dataset?.problemId;
            const newStatus = document.getElementById('tech-pdetail-status-select')?.value;
            if (!probId || !newStatus) return;
            try {
                await agentApi.transitionProblemStatus(probId, { status: newStatus, rationale: 'Status updated from inspector' });
                openProblemDetail(probId);
                loadProblemStats();
                loadProblems();
            } catch (err) {
                alert('Failed to update problem status: ' + err.message);
            }
        });
    }

    // Link Case modal & form
    const modalLinkCase = document.getElementById('modal-link-case-to-problem');
    const formLinkCase = document.getElementById('tech-form-link-case');
    const btnOpenLinkCase = document.getElementById('btn-open-link-case-modal');
    const btnOpenLinkProbCaseSubtab = document.getElementById('tech-btn-open-link-problem-modal');
    const btnCancelLinkCaseTop = document.getElementById('btn-cancel-link-case-top');
    const btnCancelLinkCaseBottom = document.getElementById('btn-cancel-link-case-bottom');

    if (btnOpenLinkCase) btnOpenLinkCase.addEventListener('click', () => { if (modalLinkCase) modalLinkCase.style.display = 'flex'; });
    if (btnOpenLinkProbCaseSubtab) {
        btnOpenLinkProbCaseSubtab.addEventListener('click', () => {
            const caseInput = document.getElementById('tech-link-case-id');
            if (caseInput && selectedTechCase) caseInput.value = selectedTechCase.caseId;
            if (modalLinkCase) modalLinkCase.style.display = 'flex';
        });
    }
    if (btnCancelLinkCaseTop) btnCancelLinkCaseTop.addEventListener('click', () => { if (modalLinkCase) modalLinkCase.style.display = 'none'; });
    if (btnCancelLinkCaseBottom) btnCancelLinkCaseBottom.addEventListener('click', () => { if (modalLinkCase) modalLinkCase.style.display = 'none'; });

    if (formLinkCase) {
        formLinkCase.addEventListener('submit', async (e) => {
            e.preventDefault();
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) {
                alert('Please open a problem record first.');
                return;
            }
            try {
                await agentApi.linkCaseToProblem(probId, {
                    caseId: document.getElementById('tech-link-case-id')?.value?.trim(),
                    relationshipType: document.getElementById('tech-link-case-rel-type')?.value,
                    rationale: document.getElementById('tech-link-case-rationale')?.value?.trim() || null
                });
                if (modalLinkCase) modalLinkCase.style.display = 'none';
                formLinkCase.reset();
                openProblemDetail(probId);
            } catch (err) {
                alert('Failed to link case: ' + err.message);
            }
        });
    }

    // Add Hypothesis modal & form
    const modalAddHyp = document.getElementById('modal-add-hypothesis');
    const formAddHyp = document.getElementById('tech-form-add-hypothesis');
    const btnOpenAddHyp = document.getElementById('btn-open-add-hypothesis-modal');
    const btnCancelHypTop = document.getElementById('btn-cancel-hypothesis-top');
    const btnCancelHypBottom = document.getElementById('btn-cancel-hypothesis-bottom');

    if (btnOpenAddHyp) btnOpenAddHyp.addEventListener('click', () => { if (modalAddHyp) modalAddHyp.style.display = 'flex'; });
    if (btnCancelHypTop) btnCancelHypTop.addEventListener('click', () => { if (modalAddHyp) modalAddHyp.style.display = 'none'; });
    if (btnCancelHypBottom) btnCancelHypBottom.addEventListener('click', () => { if (modalAddHyp) modalAddHyp.style.display = 'none'; });

    if (formAddHyp) {
        formAddHyp.addEventListener('submit', async (e) => {
            e.preventDefault();
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) return;
            try {
                await agentApi.addProblemHypothesis(probId, {
                    summary: document.getElementById('tech-hyp-summary')?.value?.trim(),
                    suspectedComponent: document.getElementById('tech-hyp-component')?.value?.trim() || null,
                    detailedExplanation: document.getElementById('tech-hyp-explanation')?.value?.trim(),
                    supportingEvidence: document.getElementById('tech-hyp-supporting')?.value?.trim() || null,
                    contradictingEvidence: document.getElementById('tech-hyp-contradicting')?.value?.trim() || null
                });
                if (modalAddHyp) modalAddHyp.style.display = 'none';
                formAddHyp.reset();
                openProblemDetail(probId);
            } catch (err) {
                alert('Failed to add hypothesis: ' + err.message);
            }
        });
    }

    // Confirm Root Cause modal & form
    const modalConfirmRca = document.getElementById('modal-confirm-root-cause');
    const formConfirmRca = document.getElementById('tech-form-confirm-rca');
    const btnOpenConfirmRca = document.getElementById('btn-confirm-rca-open');
    const btnCancelConfirmRcaTop = document.getElementById('btn-cancel-confirm-rca-top');
    const btnCancelConfirmRcaBottom = document.getElementById('btn-cancel-confirm-rca-bottom');

    if (btnOpenConfirmRca) btnOpenConfirmRca.addEventListener('click', () => { if (modalConfirmRca) modalConfirmRca.style.display = 'flex'; });
    if (btnCancelConfirmRcaTop) btnCancelConfirmRcaTop.addEventListener('click', () => { if (modalConfirmRca) modalConfirmRca.style.display = 'none'; });
    if (btnCancelConfirmRcaBottom) btnCancelConfirmRcaBottom.addEventListener('click', () => { if (modalConfirmRca) modalConfirmRca.style.display = 'none'; });

    if (formConfirmRca) {
        formConfirmRca.addEventListener('submit', async (e) => {
            e.preventDefault();
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) return;
            try {
                await agentApi.confirmProblemRootCause(probId, {
                    confirmedRootCause: document.getElementById('tech-rca-confirmed-text')?.value?.trim(),
                    hypothesisReference: document.getElementById('tech-rca-hyp-ref')?.value?.trim() || null,
                    rationale: document.getElementById('tech-rca-rationale')?.value?.trim() || null
                });
                if (modalConfirmRca) modalConfirmRca.style.display = 'none';
                formConfirmRca.reset();
                openProblemDetail(probId);
                loadProblemStats();
                loadProblems();
            } catch (err) {
                alert('Failed to confirm root cause: ' + err.message);
            }
        });
    }

    // Five Whys Save
    const btnSaveFiveWhys = document.getElementById('btn-save-fivewhys');
    if (btnSaveFiveWhys) {
        btnSaveFiveWhys.addEventListener('click', async () => {
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) return;
            const container = document.getElementById('tech-pdetail-fivewhys-container');
            const steps = [];
            for (let i = 1; i <= 5; i++) {
                const qInput = container?.querySelector(`[data-why-q="${i}"]`);
                const aInput = container?.querySelector(`[data-why-a="${i}"]`);
                if (qInput && aInput && qInput.value.trim() && aInput.value.trim()) {
                    steps.push({
                        whyOrder: i,
                        question: qInput.value.trim(),
                        answer: aInput.value.trim()
                    });
                }
            }
            if (steps.length === 0) {
                alert('Please enter at least one Why question and answer.');
                return;
            }
            try {
                await agentApi.saveFiveWhys(probId, { steps });
                openProblemDetail(probId);
            } catch (err) {
                alert('Failed to save Five Whys: ' + err.message);
            }
        });
    }

    // Propose Workaround modal & form
    const modalAddWorkaround = document.getElementById('modal-add-workaround');
    const formAddWorkaround = document.getElementById('tech-form-add-workaround');
    const btnOpenAddWorkaround = document.getElementById('btn-open-add-workaround-modal');
    const btnCancelWorkaroundTop = document.getElementById('btn-cancel-workaround-top');
    const btnCancelWorkaroundBottom = document.getElementById('btn-cancel-workaround-bottom');

    if (btnOpenAddWorkaround) btnOpenAddWorkaround.addEventListener('click', () => { if (modalAddWorkaround) modalAddWorkaround.style.display = 'flex'; });
    if (btnCancelWorkaroundTop) btnCancelWorkaroundTop.addEventListener('click', () => { if (modalAddWorkaround) modalAddWorkaround.style.display = 'none'; });
    if (btnCancelWorkaroundBottom) btnCancelWorkaroundBottom.addEventListener('click', () => { if (modalAddWorkaround) modalAddWorkaround.style.display = 'none'; });

    if (formAddWorkaround) {
        formAddWorkaround.addEventListener('submit', async (e) => {
            e.preventDefault();
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) return;
            try {
                await agentApi.proposeWorkaround(probId, {
                    title: document.getElementById('tech-wrk-title')?.value?.trim(),
                    description: document.getElementById('tech-wrk-desc')?.value?.trim(),
                    implementationInstructions: document.getElementById('tech-wrk-instructions')?.value?.trim(),
                    knownLimitations: document.getElementById('tech-wrk-limitations')?.value?.trim() || null,
                    safetyConsiderations: document.getElementById('tech-wrk-safety')?.value?.trim() || null
                });
                if (modalAddWorkaround) modalAddWorkaround.style.display = 'none';
                formAddWorkaround.reset();
                openProblemDetail(probId);
                loadProblemStats();
            } catch (err) {
                alert('Failed to propose workaround: ' + err.message);
            }
        });
    }

    // Add Action modal & form
    const modalAddAction = document.getElementById('modal-add-corrective-action');
    const formAddAction = document.getElementById('tech-form-add-action');
    const btnOpenAddAction = document.getElementById('btn-open-add-action-modal');
    const btnCancelActionTop = document.getElementById('btn-cancel-action-top');
    const btnCancelActionBottom = document.getElementById('btn-cancel-action-bottom');

    if (btnOpenAddAction) btnOpenAddAction.addEventListener('click', () => { if (modalAddAction) modalAddAction.style.display = 'flex'; });
    if (btnCancelActionTop) btnCancelActionTop.addEventListener('click', () => { if (modalAddAction) modalAddAction.style.display = 'none'; });
    if (btnCancelActionBottom) btnCancelActionBottom.addEventListener('click', () => { if (modalAddAction) modalAddAction.style.display = 'none'; });

    if (formAddAction) {
        formAddAction.addEventListener('submit', async (e) => {
            e.preventDefault();
            const probId = modalProblemDetail?.dataset?.problemId;
            if (!probId) return;
            try {
                await agentApi.createProblemCorrectiveAction(probId, {
                    title: document.getElementById('tech-act-title')?.value?.trim(),
                    category: document.getElementById('tech-act-category')?.value,
                    priority: document.getElementById('tech-act-priority')?.value,
                    ownerName: document.getElementById('tech-act-owner')?.value?.trim() || null,
                    targetDate: document.getElementById('tech-act-target-date')?.value || null,
                    relatedHandoffId: document.getElementById('tech-act-handoff-id')?.value?.trim() || null,
                    description: document.getElementById('tech-act-desc')?.value?.trim()
                });
                if (modalAddAction) modalAddAction.style.display = 'none';
                formAddAction.reset();
                openProblemDetail(probId);
            } catch (err) {
                alert('Failed to add corrective action: ' + err.message);
            }
        });
    }

    // Detections Scanner & Review
    const btnRunScanner = document.getElementById('tech-btn-run-detection-scanner');
    const selDetectionFilter = document.getElementById('tech-detection-filter-status');
    const modalReviewDet = document.getElementById('modal-review-detection');
    const formReviewDet = document.getElementById('tech-form-review-det');
    const btnCancelReviewDetTop = document.getElementById('btn-cancel-review-det-top');
    const btnCancelReviewDetBottom = document.getElementById('btn-cancel-review-det-bottom');
    const btnConvertDetToProb = document.getElementById('btn-convert-det-to-problem');

    if (btnRunScanner) {
        btnRunScanner.addEventListener('click', async () => {
            try {
                await agentApi.runDetectionEvaluation();
                loadDetectionCandidates(selDetectionFilter?.value);
                loadProblemStats();
            } catch (err) {
                alert('Failed to run detection evaluation: ' + err.message);
            }
        });
    }

    if (selDetectionFilter) {
        selDetectionFilter.addEventListener('change', () => {
            loadDetectionCandidates(selDetectionFilter.value);
        });
    }

    if (btnCancelReviewDetTop) btnCancelReviewDetTop.addEventListener('click', () => { if (modalReviewDet) modalReviewDet.style.display = 'none'; });
    if (btnCancelReviewDetBottom) btnCancelReviewDetBottom.addEventListener('click', () => { if (modalReviewDet) modalReviewDet.style.display = 'none'; });

    const selDecisionStatus = document.getElementById('tech-det-decision-status');
    if (selDecisionStatus) {
        selDecisionStatus.addEventListener('change', () => {
            const group = document.getElementById('tech-det-link-problem-group');
            if (group) group.style.display = selDecisionStatus.value === 'LINKED_TO_PROBLEM' ? 'block' : 'none';
        });
    }

    if (formReviewDet) {
        formReviewDet.addEventListener('submit', async (e) => {
            e.preventDefault();
            const candId = document.getElementById('tech-det-candidate-id')?.value;
            if (!candId) return;
            const status = selDecisionStatus?.value;
            const linkId = document.getElementById('tech-det-link-problem-id')?.value;
            const notes = document.getElementById('tech-det-notes')?.value?.trim();
            try {
                await agentApi.reviewDetectionCandidate(candId, {
                    status,
                    reviewNotes: notes || null,
                    linkToProblemId: status === 'LINKED_TO_PROBLEM' && linkId ? parseInt(linkId, 10) : null
                });
                if (modalReviewDet) modalReviewDet.style.display = 'none';
                formReviewDet.reset();
                loadDetectionCandidates(selDetectionFilter?.value);
            } catch (err) {
                alert('Failed to review detection candidate: ' + err.message);
            }
        });
    }

    if (btnConvertDetToProb) {
        btnConvertDetToProb.addEventListener('click', async () => {
            const candId = document.getElementById('tech-det-candidate-id')?.value;
            if (!candId) return;
            try {
                const prob = await agentApi.convertDetectionCandidate(candId, {
                    title: document.getElementById('tech-det-signature-text')?.textContent || 'Converted Recurring Issue'
                });
                if (modalReviewDet) modalReviewDet.style.display = 'none';
                loadDetectionCandidates(selDetectionFilter?.value);
                loadProblemStats();
                switchTechMainView('problems');
                openProblemDetail(prob.problemId);
            } catch (err) {
                alert('Failed to convert candidate: ' + err.message);
            }
        });
    }
}

export async function loadTechnicalWorkspaceMetrics() {
    try {
        const metrics = await agentApi.getTechnicalWorkspaceMetrics();
        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '0';
        };

        setTxt('tech-kpi-total', metrics.totalCases);
        setTxt('tech-kpi-active', (metrics.inProgressCases || 0) + (metrics.triagedCases || 0));
        setTxt('tech-kpi-my', metrics.myActiveCases);
        setTxt('tech-kpi-unassigned', metrics.unassignedCases);
        setTxt('tech-kpi-critical', (metrics.criticalSeverityCases || 0) + (metrics.p1PriorityCases || 0));
        setTxt('tech-kpi-waiting', metrics.waitingCases);
        setTxt('tech-kpi-resolved', (metrics.resolvedCases || 0) + (metrics.closedCases || 0));
    } catch (err) {
        console.error('Failed to load technical workspace metrics:', err);
    }
}

export async function loadDiagnosticCases(page = 0) {
    currentTechPage = page;
    const tbody = document.getElementById('tech-cases-table-body');
    const label = document.getElementById('tech-case-count-label');
    const pageInfo = document.getElementById('tech-cases-page-info');
    const btnPrev = document.getElementById('tech-btn-page-prev');
    const btnNext = document.getElementById('tech-btn-page-next');

    if (tbody) {
        tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: #64748b; padding: 20px;">Loading diagnostic cases...</td></tr>';
    }

    try {
        let res;
        if (currentTechFilter.view === 'MY') {
            res = await agentApi.getTechnicalMyCases({ page, size: 10 });
        } else if (currentTechFilter.view === 'UNASSIGNED') {
            res = await agentApi.getTechnicalUnassignedCases({ page, size: 10 });
        } else {
            res = await agentApi.searchDiagnosticCases({
                status: currentTechFilter.status,
                severity: currentTechFilter.severity,
                priority: currentTechFilter.priority,
                search: currentTechFilter.search,
                page,
                size: 10
            });
        }

        currentTechCases = res.content || [];
        currentTechTotalPages = res.totalPages || 1;

        if (label) label.textContent = `${res.totalElements || 0} cases found`;
        if (pageInfo) pageInfo.textContent = `Page ${page + 1} of ${currentTechTotalPages}`;
        if (btnPrev) btnPrev.disabled = page <= 0;
        if (btnNext) btnNext.disabled = page >= currentTechTotalPages - 1;

        if (!tbody) return;

        if (currentTechCases.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: #64748b; padding: 24px;">No diagnostic cases match your filters.</td></tr>';
            return;
        }

        tbody.innerHTML = currentTechCases.map(c => {
            const isSelected = selectedTechCase && selectedTechCase.caseId === c.caseId;
            const bg = isSelected ? 'background: #334155;' : '';
            const statusColor = c.status === 'RESOLVED' ? '#34d399' : (c.status === 'OPEN' ? '#fbbf24' : '#38bdf8');
            const sevColor = c.severity === 'CRITICAL' ? '#f87171' : (c.severity === 'HIGH' ? '#fb923c' : '#cbd5e1');

            return `
                <tr class="tech-case-row" data-case-id="${c.caseId}" style="border-bottom: 1px solid #1e293b; cursor: pointer; ${bg}">
                    <td style="padding: 6px 8px; font-weight: 700; color: #38bdf8;">${c.caseReference}</td>
                    <td style="padding: 6px 8px; color: #f8fafc; font-weight: 500; max-width: 180px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(c.title)}</td>
                    <td style="padding: 6px 8px;">
                        <span style="color: ${sevColor}; font-weight: 600;">${c.severity}</span> / 
                        <span style="color: #fbbf24;">${c.priority}</span>
                    </td>
                    <td style="padding: 6px 8px;"><span style="color: ${statusColor}; font-weight: 600;">${c.status}</span></td>
                    <td style="padding: 6px 8px; color: #94a3b8;">${c.assignedEngineerName || 'Unassigned'}</td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.tech-case-row').forEach(row => {
            row.addEventListener('click', () => {
                selectDiagnosticCase(row.dataset.caseId);
            });
        });

    } catch (err) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #f87171; padding: 20px;">Error loading cases: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

export async function selectDiagnosticCase(caseId) {
    try {
        const c = await agentApi.getDiagnosticCase(caseId);
        selectedTechCase = c;

        // Highlight selected row in table
        document.querySelectorAll('.tech-case-row').forEach(r => {
            r.style.background = r.dataset.caseId === caseId ? '#334155' : '';
        });

        const emptyEl = document.getElementById('tech-case-empty-state');
        const activeEl = document.getElementById('tech-case-active-content');
        if (emptyEl) emptyEl.style.display = 'none';
        if (activeEl) activeEl.style.display = 'flex';

        // Populate header & metadata
        const refEl = document.getElementById('tech-detail-ref');
        const statEl = document.getElementById('tech-detail-status');
        const sevEl = document.getElementById('tech-detail-severity');
        const priEl = document.getElementById('tech-detail-priority');
        const titleEl = document.getElementById('tech-detail-title');
        const ticketEl = document.getElementById('tech-detail-ticket-ref');
        const engEl = document.getElementById('tech-detail-assignee');
        const teamEl = document.getElementById('tech-detail-team');
        const envEl = document.getElementById('tech-detail-env');
        const featEl = document.getElementById('tech-detail-feature');
        const reproEl = document.getElementById('tech-detail-repro');
        const descEl = document.getElementById('tech-detail-description');

        if (refEl) refEl.textContent = c.caseReference;
        if (statEl) statEl.textContent = c.status;
        if (sevEl) sevEl.textContent = c.severity;
        if (priEl) priEl.textContent = c.priority;
        if (titleEl) titleEl.textContent = c.title;
        if (ticketEl) ticketEl.textContent = c.ticketReference || 'Standalone Case';
        if (engEl) engEl.textContent = c.assignedEngineerName ? `${c.assignedEngineerName} (${c.assignedEngineerId})` : 'Unassigned';
        if (teamEl) teamEl.textContent = c.owningTeamName || '--';
        if (envEl) envEl.textContent = c.environment || 'PRODUCTION';
        if (featEl) featEl.textContent = c.affectedFeature || '--';
        if (reproEl) reproEl.textContent = c.reproductionStatus || 'NOT_ATTEMPTED';
        if (descEl) descEl.textContent = c.description;

        // Subtab count badges
        const countNotes = document.getElementById('tech-count-notes');
        const countEvid = document.getElementById('tech-count-evidence');
        const countRel = document.getElementById('tech-count-rel');
        if (countNotes) countNotes.textContent = c.noteCount || '0';
        if (countEvid) countEvid.textContent = c.evidenceCount || '0';
        if (countRel) countRel.textContent = c.relatedCaseCount || '0';

        // Resolution box toggle
        const resBox = document.getElementById('tech-detail-resolution-box');
        const btnResolve = document.getElementById('tech-action-resolve');
        const btnReopen = document.getElementById('tech-action-reopen');

        if (c.status === 'RESOLVED' || c.status === 'CLOSED') {
            if (resBox) {
                resBox.style.display = 'block';
                document.getElementById('tech-res-cause').textContent = c.resolutionCauseType || 'RESOLVED';
                document.getElementById('tech-res-resolved-at').textContent = c.resolvedAt || '';
                document.getElementById('tech-res-summary').textContent = c.resolutionSummary || '';
                document.getElementById('tech-res-notes').textContent = c.resolutionNotes || '';
            }
            if (btnResolve) btnResolve.style.display = 'none';
            if (btnReopen) btnReopen.style.display = 'inline-block';
        } else {
            if (resBox) resBox.style.display = 'none';
            if (btnResolve) btnResolve.style.display = 'inline-block';
            if (btnReopen) btnReopen.style.display = 'none';
        }

        // Load subtab counts
        loadCaseTroubleshootingCount(caseId);
        loadCaseErrorsCount(caseId);
        loadCaseReproductionCount(caseId);
        loadCaseEngineeringHandoffsCount(caseId);
        loadCaseProblemsCount(caseId);

        // Load active subtab data
        if (currentTechSubtab === 'notes') loadDiagnosticCaseNotes(caseId);
        else if (currentTechSubtab === 'evidence') loadDiagnosticCaseEvidence(caseId);
        else if (currentTechSubtab === 'rel') loadDiagnosticCaseRelationships(caseId);
        else if (currentTechSubtab === 'handoffs') loadDiagnosticCaseHandoffs(caseId);
        else if (currentTechSubtab === 'troubleshooting') loadCaseTroubleshooting(caseId);
        else if (currentTechSubtab === 'errors') loadCaseErrors(caseId);
        else if (currentTechSubtab === 'reproduction') loadCaseReproductionReports(caseId);
        else if (currentTechSubtab === 'eng-handoffs') loadCaseEngineeringHandoffs(caseId);
        else if (currentTechSubtab === 'problems') loadCaseLinkedProblems(caseId);
        else if (currentTechSubtab === 'activity') loadDiagnosticCaseActivities(caseId);

    } catch (err) {
        alert('Failed to select diagnostic case: ' + err.message);
    }
}

export async function loadDiagnosticCaseNotes(caseId) {
    const list = document.getElementById('tech-notes-list');
    if (!list) return;
    try {
        const entries = await agentApi.getDiagnosticInvestigationEntries(caseId);
        if (entries.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No investigation notes recorded yet.</div>';
            return;
        }

        list.innerHTML = entries.map(n => `
            <div style="background: #0b1120; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                <div style="display: flex; justify-content: space-between; font-size: 10px; margin-bottom: 2px;">
                    <span style="font-weight: 700; color: #38bdf8;">${n.entryType}</span>
                    <span style="color: #64748b;">${new Date(n.createdAt).toLocaleString()} · ${escapeHtml(n.authorName)}</span>
                </div>
                <div style="font-weight: 600; color: #f8fafc; font-size: 11px; margin-bottom: 2px;">${escapeHtml(n.summary)}</div>
                ${n.details ? `<div style="color: #94a3b8; font-size: 11px; white-space: pre-wrap; line-height: 1.3;">${escapeHtml(n.details)}</div>` : ''}
            </div>
        `).join('');
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading notes: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadDiagnosticCaseEvidence(caseId) {
    const list = document.getElementById('tech-evidence-list');
    if (!list) return;
    try {
        const evidenceList = await agentApi.getDiagnosticEvidence(caseId);
        if (evidenceList.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No technical evidence attached yet.</div>';
            return;
        }

        list.innerHTML = evidenceList.map(e => `
            <div style="background: #0b1120; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                <div style="display: flex; justify-content: space-between; font-size: 10px; margin-bottom: 2px;">
                    <span style="font-weight: 700; color: #fbbf24;">[${e.evidenceType}] ${escapeHtml(e.title)}</span>
                    <span style="color: #64748b;">${new Date(e.createdAt).toLocaleString()} · ${escapeHtml(e.authorName)}</span>
                </div>
                ${e.description ? `<div style="color: #cbd5e1; font-size: 11px; margin-bottom: 4px;">${escapeHtml(e.description)}</div>` : ''}
                ${e.contentPayload ? `<pre style="background: #020617; border: 1px solid #1e293b; padding: 6px; border-radius: 4px; font-size: 10px; color: #a5f3fc; overflow-x: auto; max-height: 120px; margin: 0;">${escapeHtml(e.contentPayload)}</pre>` : ''}
            </div>
        `).join('');
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading evidence: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadDiagnosticCaseRelationships(caseId) {
    const list = document.getElementById('tech-rel-list');
    if (!list) return;
    try {
        const rels = await agentApi.getDiagnosticCaseRelationships(caseId);
        if (rels.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No linked cases or dependencies.</div>';
            return;
        }

        list.innerHTML = rels.map(r => `
            <div style="background: #0b1120; border: 1px solid #334155; border-radius: 6px; padding: 8px; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <span class="ticket-badge" style="font-size: 9px; background: #334155; color: #f8fafc; padding: 1px 4px; border-radius: 3px;">${r.relationshipType}</span>
                    <span style="font-weight: 700; color: #38bdf8; margin-left: 4px; font-size: 11px;">${r.targetCaseReference}</span>
                    <span style="color: #cbd5e1; font-size: 11px; margin-left: 4px;">${escapeHtml(r.targetCaseTitle || '')}</span>
                    <span style="color: #64748b; font-size: 10px; margin-left: 6px;">[${r.targetCaseStatus}]</span>
                </div>
                <button type="button" class="btn-remove-rel ticket-btn-secondary" data-rel-id="${r.relationshipId}" style="font-size: 10px; padding: 2px 6px; color: #f87171;">Unlink</button>
            </div>
        `).join('');

        list.querySelectorAll('.btn-remove-rel').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Remove this case relationship?')) return;
                try {
                    await agentApi.removeDiagnosticCaseRelationship(btn.dataset.relId);
                    loadDiagnosticCaseRelationships(caseId);
                    selectDiagnosticCase(caseId);
                } catch (err) {
                    alert('Failed to remove relationship: ' + err.message);
                }
            });
        });
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading relationships: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadDiagnosticCaseHandoffs(caseId) {
    const list = document.getElementById('tech-handoffs-list');
    if (!list) return;
    try {
        const handoffs = await agentApi.getDiagnosticHandoffs(caseId);
        if (handoffs.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No handoff records.</div>';
            return;
        }

        list.innerHTML = handoffs.map(h => {
            const isPending = h.status === 'PENDING';
            const statusColor = h.status === 'ACCEPTED' ? '#34d399' : (h.status === 'REJECTED' ? '#f87171' : '#f59e0b');

            return `
                <div style="background: #0b1120; border: 1px solid #334155; border-radius: 6px; padding: 8px;">
                    <div style="display: flex; justify-content: space-between; font-size: 10px; margin-bottom: 2px;">
                        <span>To: <strong style="color: #f8fafc;">${escapeHtml(h.toEngineerName || h.toTeamName || 'Engineering Team')}</strong></span>
                        <span style="color: ${statusColor}; font-weight: 700;">${h.status}</span>
                    </div>
                    <div style="font-size: 11px; color: #cbd5e1; margin-bottom: 4px;"><strong>Reason:</strong> ${escapeHtml(h.reason)}</div>
                    ${h.investigationSummary ? `<div style="font-size: 10px; color: #94a3b8;"><strong>Summary:</strong> ${escapeHtml(h.investigationSummary)}</div>` : ''}
                    ${h.outstandingQuestions ? `<div style="font-size: 10px; color: #94a3b8;"><strong>Questions:</strong> ${escapeHtml(h.outstandingQuestions)}</div>` : ''}
                    ${isPending ? `
                        <div style="display: flex; justify-content: flex-end; gap: 6px; margin-top: 6px;">
                            <button type="button" class="btn-reject-handoff ticket-btn-secondary" data-handoff-id="${h.handoffId}" style="font-size: 10px; padding: 2px 8px; color: #f87171;">Reject</button>
                            <button type="button" class="btn-accept-handoff ticket-btn-primary" data-handoff-id="${h.handoffId}" style="font-size: 10px; padding: 2px 8px; background: #10b981;">Accept</button>
                        </div>
                    ` : ''}
                </div>
            `;
        }).join('');

        list.querySelectorAll('.btn-accept-handoff').forEach(btn => {
            btn.addEventListener('click', async () => {
                const notes = prompt('Acceptance notes:');
                try {
                    await agentApi.completeDiagnosticHandoff(btn.dataset.handoffId, { action: 'ACCEPT', responseNotes: notes });
                    loadDiagnosticCaseHandoffs(caseId);
                    loadTechnicalWorkspaceMetrics();
                    loadDiagnosticCases(currentTechPage);
                    selectDiagnosticCase(caseId);
                } catch (err) {
                    alert('Failed to accept handoff: ' + err.message);
                }
            });
        });

        list.querySelectorAll('.btn-reject-handoff').forEach(btn => {
            btn.addEventListener('click', async () => {
                const notes = prompt('Rejection reason:');
                try {
                    await agentApi.completeDiagnosticHandoff(btn.dataset.handoffId, { action: 'REJECT', responseNotes: notes });
                    loadDiagnosticCaseHandoffs(caseId);
                    loadTechnicalWorkspaceMetrics();
                    loadDiagnosticCases(currentTechPage);
                    selectDiagnosticCase(caseId);
                } catch (err) {
                    alert('Failed to reject handoff: ' + err.message);
                }
            });
        });
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading handoffs: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadDiagnosticCaseActivities(caseId) {
    const list = document.getElementById('tech-activity-list');
    if (!list) return;
    try {
        const activities = await agentApi.getDiagnosticCaseActivities(caseId);
        if (activities.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No activity records.</div>';
            return;
        }

        list.innerHTML = activities.map(a => `
            <div style="background: #0b1120; border: 1px solid #1e293b; border-radius: 4px; padding: 6px 8px; font-size: 10px;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 2px;">
                    <span style="font-weight: 700; color: #a855f7;">${a.activityType}</span>
                    <span style="color: #64748b;">${new Date(a.createdAt).toLocaleString()} · ${escapeHtml(a.actorName)}</span>
                </div>
                <div style="color: #cbd5e1;">${escapeHtml(a.details || '')}</div>
            </div>
        `).join('');
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading activity: ${escapeHtml(err.message)}</div>`;
    }
}

// =============================================================================
// Module 62: Troubleshooting & Error Observation Functions
// =============================================================================

export async function loadCaseTroubleshootingCount(caseId) {
    const el = document.getElementById('tech-count-attempts');
    if (!el) return;
    try {
        const attempts = await agentApi.getTroubleshootingAttemptsForCase(caseId);
        el.textContent = attempts.length;
    } catch (err) {
        el.textContent = '0';
    }
}

export async function loadCaseErrorsCount(caseId) {
    const el = document.getElementById('tech-count-errors');
    if (!el) return;
    try {
        const errors = await agentApi.getDiagnosticErrorsForCase(caseId);
        el.textContent = errors.length;
    } catch (err) {
        el.textContent = '0';
    }
}

export async function loadCaseTroubleshooting(caseId) {
    const activeBox = document.getElementById('tech-active-attempt-container');
    const attemptsList = document.getElementById('tech-attempts-list');
    if (!attemptsList) return;

    try {
        const attempts = await agentApi.getTroubleshootingAttemptsForCase(caseId);
        const countBadge = document.getElementById('tech-count-attempts');
        if (countBadge) countBadge.textContent = attempts.length;

        const activeAttempt = attempts.find(a => a.status === 'IN_PROGRESS');

        if (activeAttempt && activeBox) {
            activeBox.style.display = 'block';
            const idEl = document.getElementById('tech-active-attempt-id');
            const titleEl = document.getElementById('tech-active-playbook-title');
            if (idEl) {
                idEl.textContent = activeAttempt.attemptId;
                idEl.dataset.attemptId = activeAttempt.attemptId;
            }
            if (titleEl) {
                titleEl.textContent = activeAttempt.playbook ? activeAttempt.playbook.title : activeAttempt.playbookId;
            }

            const stepsContainer = document.getElementById('tech-active-steps-container');
            if (stepsContainer && activeAttempt.playbook && activeAttempt.playbook.steps) {
                const resultsMap = new Map();
                if (activeAttempt.stepResults) {
                    activeAttempt.stepResults.forEach(r => resultsMap.set(r.stepId, r));
                }

                stepsContainer.innerHTML = activeAttempt.playbook.steps.map(step => {
                    const existingRes = resultsMap.get(step.stepId);
                    const currentOutcome = existingRes ? existingRes.outcome : 'PENDING';
                    const currentNotes = existingRes ? existingRes.engineerNotes || '' : '';
                    const badgeColor = currentOutcome === 'PASS' ? '#34d399' :
                                       currentOutcome === 'FAIL' ? '#f87171' :
                                       currentOutcome === 'BLOCKED' ? '#fbbf24' : '#94a3b8';

                    return `
                        <div class="tech-step-item" style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; font-size: 11px;" data-step-id="${step.stepId}">
                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                                <span style="font-weight: 700; color: #f8fafc;">Step ${step.stepOrder}: ${escapeHtml(step.title)}</span>
                                <span style="font-size: 9px; font-weight: 700; padding: 1px 6px; border-radius: 4px; background: #0f172a; color: ${badgeColor}; border: 1px solid #334155;">
                                    ${currentOutcome}
                                </span>
                            </div>
                            <div style="color: #94a3b8; font-size: 10px; margin-bottom: 4px;">${escapeHtml(step.instruction)}</div>
                            <div style="color: #38bdf8; font-size: 10px; font-style: italic; margin-bottom: 6px;">Expected: ${escapeHtml(step.expectedObservation)}</div>
                            <div style="display: flex; gap: 6px; align-items: center;">
                                <select class="tech-step-outcome-select ticket-select" style="font-size: 10px; flex: 0.8;">
                                    <option value="PASS" ${currentOutcome === 'PASS' ? 'selected' : ''}>PASS</option>
                                    <option value="FAIL" ${currentOutcome === 'FAIL' ? 'selected' : ''}>FAIL</option>
                                    <option value="BLOCKED" ${currentOutcome === 'BLOCKED' ? 'selected' : ''}>BLOCKED</option>
                                    <option value="NOT_APPLICABLE" ${currentOutcome === 'NOT_APPLICABLE' ? 'selected' : ''}>NOT_APPLICABLE</option>
                                    <option value="INCONCLUSIVE" ${currentOutcome === 'INCONCLUSIVE' ? 'selected' : ''}>INCONCLUSIVE</option>
                                </select>
                                <input type="text" class="tech-step-notes-input ticket-input" placeholder="Engineer findings / observations..." value="${escapeHtml(currentNotes)}" style="font-size: 10px; flex: 1.5;" />
                                <button type="button" class="tech-btn-save-step ticket-btn-secondary" style="font-size: 10px; padding: 3px 8px; color: #c084fc;">Save Step</button>
                            </div>
                        </div>
                    `;
                }).join('');

                // Attach Save Step listeners
                stepsContainer.querySelectorAll('.tech-step-item').forEach(item => {
                    const stepId = item.dataset.stepId;
                    const btnSave = item.querySelector('.tech-btn-save-step');
                    if (btnSave) {
                        btnSave.addEventListener('click', async () => {
                            const outcome = item.querySelector('.tech-step-outcome-select')?.value;
                            const notes = item.querySelector('.tech-step-notes-input')?.value?.trim();
                            try {
                                await agentApi.recordTroubleshootingStepResult(activeAttempt.attemptId, {
                                    stepId,
                                    outcome,
                                    engineerNotes: notes
                                });
                                loadCaseTroubleshooting(caseId);
                            } catch (err) {
                                alert('Failed to save step result: ' + err.message);
                            }
                        });
                    }
                });
            }
        } else if (activeBox) {
            activeBox.style.display = 'none';
        }

        // Render completed/cancelled attempts
        const completedAttempts = attempts.filter(a => a.status !== 'IN_PROGRESS');
        if (completedAttempts.length === 0) {
            attemptsList.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No past troubleshooting attempts.</div>';
            return;
        }

        attemptsList.innerHTML = completedAttempts.map(a => {
            const outcomeColor = a.finalOutcome === 'CONFIRMED' ? '#34d399' :
                                 a.finalOutcome === 'NOT_REPRODUCED' ? '#38bdf8' :
                                 a.status === 'CANCELLED' ? '#f87171' : '#fbbf24';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; font-size: 11px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <span style="font-weight: 700; color: #c084fc;">${a.attemptId} · ${escapeHtml(a.playbook ? a.playbook.title : a.playbookId)}</span>
                        <span style="font-size: 9px; font-weight: 700; color: ${outcomeColor};">${a.status} (${a.finalOutcome || '--'})</span>
                    </div>
                    <div style="color: #94a3b8; font-size: 10px; margin-bottom: 2px;">
                        Started: ${new Date(a.startedAt).toLocaleString()} by ${escapeHtml(a.initiatingEngineerName)}
                        ${a.completedAt ? '· Completed: ' + new Date(a.completedAt).toLocaleString() : ''}
                    </div>
                    ${a.outcomeNotes ? `<div style="color: #cbd5e1; font-size: 10px; background: #1e293b; padding: 4px 6px; border-radius: 4px;">${escapeHtml(a.outcomeNotes)}</div>` : ''}
                </div>
            `;
        }).join('');

    } catch (err) {
        attemptsList.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading troubleshooting: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadCaseErrors(caseId) {
    const list = document.getElementById('tech-case-errors-list');
    if (!list) return;

    try {
        const errors = await agentApi.getDiagnosticErrorsForCase(caseId);
        const countBadge = document.getElementById('tech-count-errors');
        if (countBadge) countBadge.textContent = errors.length;

        if (errors.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px; text-align: center; padding: 12px;">No error observations linked to this case.</div>';
            return;
        }

        list.innerHTML = errors.map(err => {
            const statusBadgeColor = (err.httpStatus >= 500) ? '#f87171' :
                                     (err.httpStatus === 401 || err.httpStatus === 403) ? '#fbbf24' : '#38bdf8';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; font-size: 11px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <div style="display: flex; gap: 6px; align-items: center;">
                            <span style="font-weight: 700; color: #f87171;">${err.errorId}</span>
                            ${err.httpStatus ? `<span style="font-size: 9px; font-weight: 700; padding: 1px 4px; border-radius: 3px; background: #1e293b; color: ${statusBadgeColor};">${err.httpMethod || ''} ${err.httpStatus}</span>` : ''}
                            <span style="font-size: 10px; color: #94a3b8;">[${escapeHtml(err.serviceComponent)}]</span>
                        </div>
                        <span style="font-size: 9px; color: #64748b;">${new Date(err.createdAt).toLocaleString()}</span>
                    </div>
                    <div style="font-weight: 600; color: #f8fafc; margin-bottom: 2px;">${escapeHtml(err.errorSummary)}</div>
                    ${err.endpointTemplate ? `<div style="font-size: 10px; font-family: monospace; color: #38bdf8; margin-bottom: 2px;">${escapeHtml(err.endpointTemplate)}</div>` : ''}
                    <div style="font-size: 9px; color: #94a3b8; margin-bottom: 4px;">Correlation ID: <span style="font-family: monospace; color: #c084fc;">${escapeHtml(err.correlationId)}</span></div>
                    ${err.sanitizedDetails ? `
                        <details style="font-size: 10px; color: #94a3b8; background: #1e293b; padding: 4px 6px; border-radius: 4px;">
                            <summary style="cursor: pointer; color: #fbbf24;">Sanitized Diagnostic Details</summary>
                            <pre style="white-space: pre-wrap; font-family: monospace; color: #cbd5e1; margin-top: 4px;">${escapeHtml(err.sanitizedDetails)}</pre>
                        </details>
                    ` : ''}
                </div>
            `;
        }).join('');
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px; text-align: center;">Error loading errors: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTroubleshootingSummary() {
    try {
        const sum = await agentApi.getTroubleshootingSummary();
        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '--';
        };
        setVal('hub-kpi-total-errors', sum.totalErrors);
        setVal('hub-kpi-unresolved-errors', sum.unresolvedErrors);
        setVal('hub-kpi-active-attempts', sum.activeAttempts);
        setVal('hub-kpi-completed-attempts', sum.completedAttempts);
    } catch (err) {
        console.error('Failed to load troubleshooting summary:', err);
    }
}

export async function loadDiagnosticErrorsHub(params = {}) {
    const tbody = document.getElementById('hub-errors-table-body');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #94a3b8; padding: 16px;">Loading diagnostic errors...</td></tr>';

    try {
        const res = await agentApi.searchDiagnosticErrors({
            query: params.query || '',
            category: params.category || '',
            status: params.status || '',
            size: 20
        });

        const errors = res.content || [];
        if (errors.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #64748b; padding: 16px;">No error observations found matching filters.</td></tr>';
            return;
        }

        tbody.innerHTML = errors.map(err => {
            const statusColor = (err.httpStatus >= 500) ? '#f87171' :
                                (err.httpStatus === 401 || err.httpStatus === 403) ? '#fbbf24' : '#38bdf8';

            return `
                <tr>
                    <td style="font-weight: 700; color: #f87171;">${err.errorId}</td>
                    <td><span style="font-size: 9px; font-weight: 700; padding: 1px 4px; border-radius: 3px; background: #0f172a; color: ${statusColor};">${err.httpMethod || ''} ${err.httpStatus || '--'}</span></td>
                    <td>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(err.endpointTemplate || err.errorSummary)}</div>
                        <div style="font-size: 9px; color: #94a3b8;">${escapeHtml(err.serviceComponent)} · ${err.occurrenceCount || 1} hits</div>
                    </td>
                    <td><span style="font-family: monospace; font-size: 10px; color: #c084fc;">${escapeHtml(err.correlationId)}</span></td>
                    <td><span style="font-size: 9px; padding: 1px 4px; border-radius: 3px; background: #0f172a; color: #94a3b8;">${err.category}</span></td>
                    <td>
                        ${selectedTechCase ? `<button type="button" class="hub-btn-link-case ticket-btn-secondary" style="font-size: 9px; padding: 2px 6px;" data-error-id="${err.errorId}">Link to Case</button>` : `<span style="color: #64748b; font-size: 10px;">${err.caseId ? err.caseId : 'Unlinked'}</span>`}
                    </td>
                </tr>
            `;
        }).join('');

                // Attach quick link to case
        tbody.querySelectorAll('.hub-btn-link-case').forEach(btn => {
            btn.addEventListener('click', async () => {
                const errorId = btn.getAttribute('data-error-id');
                if (!errorId || !selectedTechCase) return;
                try {
                    await agentApi.associateDiagnosticFinding(selectedTechCase.caseId, {
                        findingType: 'APPLICATION_ERROR',
                        findingReferenceId: errorId,
                        notes: 'Associated from Diagnostic Errors Hub'
                    });
                    alert('Error observation linked to case');
                    loadDiagnosticErrorsHub();
                } catch (err) {
                    alert('Failed to link error: ' + err.message);
                }
            });
        });
    } catch (err) {
        console.error('Failed to load diagnostic errors:', err);
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #f87171; padding: 16px;">Failed to load errors: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// =============================================================================
// MODULE 66: BILLING SUPPORT SERVICE & SUBSCRIPTION CASE MANAGEMENT
// =============================================================================

let currentBillingSubtab = 'cases';
let currentBillingCasePage = 0;
let currentBillingCaseTotalPages = 1;
let selectedBillingCase = null;

export async function loadBillingStats() {
    try {
        const stats = await agentApi.getBillingStats();
        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = (val !== undefined && val !== null) ? val : '--';
        };
        setTxt('billing-kpi-total', stats.totalCases ?? 0);
        setTxt('billing-kpi-open', (stats.openCases ?? 0) + (stats.assignedCases ?? 0));
        setTxt('billing-kpi-investigating', stats.investigatingCases ?? 0);
        setTxt('billing-kpi-awaiting-cust', stats.awaitingCustomerCases ?? 0);
        setTxt('billing-kpi-awaiting-action', (stats.awaitingFinancialActionCases ?? 0) + (stats.awaitingProviderCases ?? 0));
        setTxt('billing-kpi-escalated', stats.escalatedCases ?? 0);
        setTxt('billing-kpi-resolved', stats.resolvedCases ?? 0);
        setTxt('billing-kpi-refunds', stats.totalRefundInquiries ?? 0);
    } catch (err) {
        console.error('Failed to load billing stats:', err);
    }
}

export async function loadBillingCases(params = {}) {
    const tbody = document.getElementById('tbody-billing-cases');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">Loading billing cases...</td></tr>';

    try {
        const query = document.getElementById('billing-case-search-input')?.value?.trim() || params.query || '';
        const category = document.getElementById('billing-case-filter-category')?.value || params.category || 'ALL';
        const status = document.getElementById('billing-case-filter-status')?.value || params.status || 'ALL';
        const priority = document.getElementById('billing-case-filter-priority')?.value || params.priority || 'ALL';
        const page = params.page !== undefined ? params.page : currentBillingCasePage;

        const res = await agentApi.searchBillingCases({
            query: query || undefined,
            category: category !== 'ALL' ? category : undefined,
            status: status !== 'ALL' ? status : undefined,
            priority: priority !== 'ALL' ? priority : undefined,
            page: page,
            size: 15,
            sortBy: 'createdAt',
            direction: 'DESC'
        });

        currentBillingCasePage = res.number ?? 0;
        currentBillingCaseTotalPages = res.totalPages ?? 1;

        const pageInfo = document.getElementById('billing-cases-page-info');
        if (pageInfo) {
            pageInfo.textContent = `Showing page ${currentBillingCasePage + 1} of ${currentBillingCaseTotalPages || 1} (${res.totalElements ?? 0} total cases)`;
        }

        const cases = res.content || [];
        if (cases.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">No billing cases found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = cases.map(c => {
            const statusColor = (c.status === 'RESOLVED' || c.status === 'CLOSED') ? '#34d399' :
                                (c.status === 'ESCALATED') ? '#f87171' :
                                (c.status === 'INVESTIGATING') ? '#818cf8' : '#38bdf8';
            return `
                <tr style="cursor: pointer;" data-bcase-id="${c.caseId}">
                    <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(c.caseReference || ('BCASE-' + c.caseId))}</strong></td>
                    <td><span style="font-size: 10px; background: #0f172a; border: 1px solid #334155; padding: 2px 6px; border-radius: 4px; color: #cbd5e1;">${escapeHtml(c.category)}</span></td>
                    <td>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(c.subject || c.title || 'Untitled Case')}</div>
                        <div style="font-size: 10px; color: #94a3b8;">${escapeHtml(c.summary ? (c.summary.length > 50 ? c.summary.substring(0, 47) + '...' : c.summary) : '')}</div>
                    </td>
                    <td>
                        <div style="color: #f8fafc;">${escapeHtml(c.userEmail || ('User #' + (c.userId || '--')))}</div>
                        <div style="font-size: 10px; color: #94a3b8;">${escapeHtml(c.companyName || (c.companyId ? ('Company #' + c.companyId) : 'Individual'))}</div>
                    </td>
                    <td>
                        <div style="font-size: 10px; color: #38bdf8;">Sub: ${c.subscriptionId ? '#' + c.subscriptionId : '--'}</div>
                        <div style="font-size: 10px; color: #94a3b8;">Inv: ${escapeHtml(c.invoiceNumber || (c.invoiceId ? '#' + c.invoiceId : '--'))}</div>
                    </td>
                    <td><span style="font-size: 10px; font-weight: 700; color: ${statusColor}; background: #0f172a; padding: 2px 6px; border-radius: 4px; border: 1px solid #334155;">${escapeHtml(c.status)}</span></td>
                    <td><span style="font-size: 10px; font-weight: 600; color: ${c.priority === 'CRITICAL' || c.priority === 'URGENT' ? '#f87171' : '#fbbf24'};">${escapeHtml(c.priority)}</span></td>
                    <td><span style="font-size: 10px; color: #cbd5e1;">${escapeHtml(c.assignedSpecialistName || 'Unassigned')}</span></td>
                    <td>
                        <button type="button" class="btn-inspect-bcase ticket-btn-secondary" style="font-size: 10px; padding: 2px 8px;" data-bcase-id="${c.caseId}">Inspect</button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-inspect-bcase').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const id = btn.getAttribute('data-bcase-id');
                if (id) openBillingCaseDetail(id);
            });
        });

        tbody.querySelectorAll('tr[data-bcase-id]').forEach(row => {
            row.addEventListener('click', () => {
                const id = row.getAttribute('data-bcase-id');
                if (id) openBillingCaseDetail(id);
            });
        });
    } catch (err) {
        console.error('Failed to load billing cases:', err);
        tbody.innerHTML = `<tr><td colspan="9" class="ticket-empty" style="color: #f87171;">Failed to load billing cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function openBillingCaseDetail(caseId) {
    const modal = document.getElementById('modal-billing-case-detail');
    if (!modal) return;
    modal.style.display = 'flex';

    try {
        const c = await agentApi.getBillingCaseById(caseId);
        selectedBillingCase = c;

        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '--';
        };

        setTxt('bcase-detail-ref', c.caseReference || ('BCASE-' + c.caseId));
        setTxt('bcase-detail-title', c.subject || c.title || 'Untitled Case');
        const statusPill = document.getElementById('bcase-detail-status-pill');
        if (statusPill) statusPill.textContent = c.status;
        const priorityPill = document.getElementById('bcase-detail-priority-pill');
        if (priorityPill) priorityPill.textContent = c.priority;
        const catPill = document.getElementById('bcase-detail-category-pill');
        if (catPill) catPill.textContent = c.category;

        // Context details
        setTxt('bcase-ctx-user', c.userEmail || ('User ID: ' + (c.userId || '--')));
        setTxt('bcase-ctx-company', c.companyName || (c.companyId ? ('Company ID: ' + c.companyId) : 'None'));
        setTxt('bcase-ctx-sub-id', c.subscriptionId || '--');
        setTxt('bcase-ctx-inv-num', c.invoiceNumber || (c.invoiceId ? ('ID: ' + c.invoiceId) : '--'));
        setTxt('bcase-ctx-tx-id', c.transactionId || '--');
        setTxt('bcase-ctx-specialist', c.assignedSpecialistName || 'Unassigned');

        // Overview summary
        const summaryEl = document.getElementById('bcase-ctx-summary');
        if (summaryEl) summaryEl.textContent = c.summary || c.description || 'No additional summary provided.';

        // Load active investigations and notes
        loadBillingCaseNotes(c.caseId);
    } catch (err) {
        console.error('Failed to open billing case detail:', err);
        alert('Failed to load billing case: ' + err.message);
    }
}

async function loadBillingCaseNotes(caseId) {
    const list = document.getElementById('bcase-notes-list');
    if (!list) return;
    list.innerHTML = '<div style="color: #64748b; font-size: 11px;">Loading internal notes...</div>';
    try {
        const notes = await agentApi.getBillingInternalNotes(caseId);
        if (!notes || notes.length === 0) {
            list.innerHTML = '<div style="color: #64748b; font-size: 11px;">No internal notes for this case yet.</div>';
            return;
        }
        list.innerHTML = notes.map(n => `
            <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 8px 10px; margin-bottom: 6px; font-size: 11px;">
                <div style="display: flex; justify-content: space-between; color: #94a3b8; font-size: 10px; margin-bottom: 4px;">
                    <span style="font-weight: 600; color: #38bdf8;">${escapeHtml(n.authorName || 'Staff')} [${escapeHtml(n.authorRole || 'BILLING')}]</span>
                    <span>${new Date(n.createdAt).toLocaleString()}</span>
                </div>
                <div style="color: #f8fafc; white-space: pre-wrap;">${escapeHtml(n.noteText || n.content)}</div>
            </div>
        `).join('');
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; font-size: 11px;">Error loading notes: ${escapeHtml(err.message)}</div>`;
    }
}

// =============================================================================
// MODULE 67: PAYMENT FAILURES, INVOICES, RECEIPTS & TRANSACTION INVESTIGATION
// =============================================================================

let currentTxPage = 0;
let currentTxTotalPages = 1;
let selectedTransaction = null;
let currentTxSubtab = 'overview';

let currentReceiptsPage = 0;
let currentReceiptsTotalPages = 1;

export function switchBillingSubtab(subtab) {
    currentBillingSubtab = subtab;
    const viewCases = document.getElementById('billing-subview-cases');
    const viewTx = document.getElementById('billing-subview-transactions');
    const viewRcpt = document.getElementById('billing-subview-receipts');

    const btnCases = document.getElementById('billing-subtab-btn-cases');
    const btnTx = document.getElementById('billing-subtab-btn-transactions');
    const btnRcpt = document.getElementById('billing-subtab-btn-receipts');

    if (viewCases) viewCases.style.display = subtab === 'cases' ? 'block' : 'none';
    if (viewTx) viewTx.style.display = subtab === 'transactions' ? 'block' : 'none';
    if (viewRcpt) viewRcpt.style.display = subtab === 'receipts' ? 'block' : 'none';

    if (btnCases) {
        btnCases.className = subtab === 'cases' ? 'ticket-btn-primary active' : 'ticket-btn-secondary';
        btnCases.style.background = subtab === 'cases' ? '#0284c7' : '';
    }
    if (btnTx) {
        btnTx.className = subtab === 'transactions' ? 'ticket-btn-primary active' : 'ticket-btn-secondary';
        btnTx.style.background = subtab === 'transactions' ? '#0284c7' : '';
    }
    if (btnRcpt) {
        btnRcpt.className = subtab === 'receipts' ? 'ticket-btn-primary active' : 'ticket-btn-secondary';
        btnRcpt.style.background = subtab === 'receipts' ? '#0284c7' : '';
    }

    if (subtab === 'cases') {
        loadBillingStats();
        loadBillingCases();
    } else if (subtab === 'transactions') {
        loadTransactionStats();
        loadTransactionsQueue(0);
    } else if (subtab === 'receipts') {
        loadReceiptsQueue(0);
    }
}

export async function loadTransactionStats() {
    try {
        const stats = await agentApi.getTransactionStats();
        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '--';
        };
        setTxt('tx-kpi-total', stats.totalTransactions ?? 0);
        setTxt('tx-kpi-succeeded', stats.succeededTransactions ?? 0);
        setTxt('tx-kpi-failed', stats.failedTransactions ?? 0);
        setTxt('tx-kpi-pending', stats.pendingTransactions ?? 0);
        setTxt('tx-kpi-discrepancies', stats.discrepanciesFlagged ?? 0);
        setTxt('tx-kpi-investigations', stats.activeInvestigations ?? 0);
        setTxt('tx-kpi-invoices', stats.invoicesAvailable ?? 0);
        setTxt('tx-kpi-receipts', stats.receiptsIssued ?? 0);
    } catch (err) {
        console.error('Failed to load transaction stats:', err);
    }
}

export async function loadTransactionsQueue(page = 0) {
    const tbody = document.getElementById('tbody-transactions-queue');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">Loading transactions queue...</td></tr>';

    try {
        const query = document.getElementById('tx-search-input')?.value?.trim() || '';
        const status = document.getElementById('tx-filter-status')?.value || 'ALL';

        const res = await agentApi.searchTransactions({
            query: query || undefined,
            status: status !== 'ALL' ? status : undefined,
            page: page,
            size: 15,
            sortBy: 'createdAt',
            direction: 'DESC'
        });

        currentTxPage = res.number ?? 0;
        currentTxTotalPages = res.totalPages ?? 1;

        const pageInfo = document.getElementById('tx-page-info');
        if (pageInfo) {
            pageInfo.textContent = `Showing page ${currentTxPage + 1} of ${currentTxTotalPages || 1} (${res.totalElements ?? 0} total transactions)`;
        }

        const transactions = res.content || [];
        if (transactions.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">No transactions found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = transactions.map(tx => {
            const statusColor = (tx.status === 'SUCCEEDED') ? '#34d399' :
                                (tx.status === 'FAILED') ? '#f87171' :
                                (tx.status === 'PENDING' || tx.status === 'PROCESSING') ? '#fbbf24' : '#94a3b8';

            const formattedAmount = `${tx.currency || 'USD'} ${(tx.amount || 0).toFixed(2)}`;
            const dateStr = tx.createdAt ? new Date(tx.createdAt).toLocaleDateString() : '--';

            return `
                <tr style="cursor: pointer;" data-tx-id="${tx.id}">
                    <td>
                        <strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(tx.transactionNo || ('TX-' + tx.id))}</strong>
                        ${tx.isDuplicateRisk ? '<span title="Duplicate Risk" style="margin-left: 4px; font-size: 9px; background: #7f1d1d; color: #fca5a5; padding: 1px 4px; border-radius: 3px;">DUP</span>' : ''}
                    </td>
                    <td>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(tx.userName || tx.customerEmail || 'Customer')}</div>
                        <div style="font-size: 10px; color: #94a3b8;">${escapeHtml(tx.customerEmail || '')}</div>
                    </td>
                    <td><strong style="color: #34d399;">${formattedAmount}</strong></td>
                    <td><span style="font-size: 10px; font-weight: 700; color: ${statusColor}; background: #0f172a; padding: 2px 6px; border-radius: 4px; border: 1px solid #334155;">${escapeHtml(tx.status)}</span></td>
                    <td>
                        <div style="font-size: 11px; color: #cbd5e1;">${escapeHtml(tx.paymentProvider || 'INTERNAL')}</div>
                        <div style="font-size: 9px; font-family: monospace; color: #94a3b8;">${escapeHtml(tx.providerOrderId || tx.providerPaymentId || '--')}</div>
                    </td>
                    <td>
                        ${tx.hasDiscrepancy ? `<span style="font-size: 9px; background: #7c2d12; color: #fdba74; padding: 1px 5px; border-radius: 3px; font-weight: 600;">${escapeHtml(tx.discrepancyType || 'DISCREPANCY')}</span>` : `<span style="font-size: 10px; color: #64748b;">${escapeHtml(tx.verificationOutcome || 'Verified')}</span>`}
                    </td>
                    <td>
                        <div style="font-size: 10px; color: ${tx.invoiceId ? '#38bdf8' : '#64748b'};">Inv: ${tx.invoiceNumber ? escapeHtml(tx.invoiceNumber) : (tx.invoiceId ? '#' + tx.invoiceId : 'None')}</div>
                        <div style="font-size: 10px; color: ${tx.receiptNumber ? '#34d399' : '#64748b'};">Rcpt: ${tx.receiptNumber ? escapeHtml(tx.receiptNumber) : 'None'}</div>
                    </td>
                    <td><span style="font-size: 10px; color: #94a3b8;">${dateStr}</span></td>
                    <td>
                        <button type="button" class="btn-inspect-tx ticket-btn-secondary" style="font-size: 10px; padding: 2px 8px;" data-tx-id="${tx.id}">Inspect</button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-inspect-tx').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const id = btn.getAttribute('data-tx-id');
                if (id) openTransactionDetail(id);
            });
        });

        tbody.querySelectorAll('tr[data-tx-id]').forEach(row => {
            row.addEventListener('click', () => {
                const id = row.getAttribute('data-tx-id');
                if (id) openTransactionDetail(id);
            });
        });
    } catch (err) {
        console.error('Failed to load transactions queue:', err);
        tbody.innerHTML = `<tr><td colspan="9" class="ticket-empty" style="color: #f87171;">Failed to load transactions: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function openTransactionDetail(transactionId) {
    const modal = document.getElementById('modal-transaction-detail');
    if (!modal) return;
    modal.style.display = 'flex';

    try {
        const tx = await agentApi.getTransactionDetail(transactionId);
        selectedTransaction = tx;

        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val !== undefined && val !== null ? val : '--';
        };

        // Header
        setTxt('txtab-badge-ref', tx.transactionNo || ('TX-' + tx.id));
        setTxt('txtab-badge-status', tx.status);
        setTxt('txtab-badge-provider', tx.paymentProvider || 'GATEWAY');
        setTxt('txtab-badge-amount', `${tx.currency || 'USD'} ${(tx.amount || 0).toFixed(2)}`);
        setTxt('txtab-header-customer', `Customer: ${tx.userName || tx.customerEmail || 'N/A'} (User ID: ${tx.userId || 'N/A'}, Subscription: ${tx.subscriptionId || 'N/A'})`);

        // Tab 1: Overview
        setTxt('tx-meta-no', tx.transactionNo || ('TX-' + tx.id));
        setTxt('tx-meta-status', tx.status);
        setTxt('tx-meta-amount', `${tx.currency || 'USD'} ${(tx.amount || 0).toFixed(2)}`);
        setTxt('tx-meta-method', tx.maskedPaymentMethod || tx.paymentMethod || 'N/A');
        setTxt('tx-meta-idempotency', tx.idempotencyKey || 'None');
        setTxt('tx-meta-created-at', tx.createdAt ? new Date(tx.createdAt).toLocaleString() : '--');

        setTxt('tx-meta-provider', tx.paymentProvider || 'INTERNAL');
        setTxt('tx-meta-order-id', tx.providerOrderId || 'None');
        setTxt('tx-meta-payment-id', tx.providerPaymentId || 'None');
        setTxt('tx-meta-last-check', tx.lastVerificationAt ? new Date(tx.lastVerificationAt).toLocaleString() : 'Never');
        setTxt('tx-meta-verif-outcome', tx.verificationOutcome || (tx.hasDiscrepancy ? 'DISCREPANCY DETECTED' : 'UNVERIFIED'));

        // Reset to overview tab
        switchTxDetailSubtab('overview');
    } catch (err) {
        console.error('Failed to open transaction detail:', err);
        alert('Failed to load transaction: ' + err.message);
    }
}

export function switchTxDetailSubtab(tabName) {
    currentTxSubtab = tabName;
    const tabs = ['overview', 'diagnostics', 'verification', 'invoicereceipt', 'relationships', 'webhooks', 'investigation'];

    tabs.forEach(t => {
        const pane = document.getElementById(`txtab-pane-${t}`);
        const btn = document.querySelector(`.tx-subtab-btn[data-txtab="${t}"]`);
        if (pane) pane.style.display = t === tabName ? 'block' : 'none';
        if (btn) {
            if (t === tabName) {
                btn.classList.add('active');
                btn.style.color = '#38bdf8';
                btn.style.borderBottom = '2px solid #38bdf8';
            } else {
                btn.classList.remove('active');
                btn.style.color = '#94a3b8';
                btn.style.borderBottom = 'none';
            }
        }
    });

    if (!selectedTransaction) return;

    if (tabName === 'diagnostics') {
        loadTxDiagnostics(selectedTransaction.id);
    } else if (tabName === 'verification') {
        loadTxVerification(selectedTransaction.id);
    } else if (tabName === 'invoicereceipt') {
        loadTxInvoiceReceipt(selectedTransaction.id);
    } else if (tabName === 'relationships') {
        loadTxRelationships(selectedTransaction.id);
    } else if (tabName === 'webhooks') {
        loadTxWebhooks(selectedTransaction.id);
    } else if (tabName === 'investigation') {
        loadTxInvestigations(selectedTransaction.id);
    }
}

export async function loadTxDiagnostics(txId) {
    const container = document.getElementById('tx-diagnostics-container');
    if (!container) return;
    container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Analyzing transaction diagnostic telemetry...</div>';

    try {
        const diag = await agentApi.diagnosePaymentFailure(txId);
        container.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 12px;">
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                        <span style="font-weight: 700; color: #f8fafc; font-size: 13px;">Diagnostic Classification</span>
                        <span style="font-size: 10px; font-weight: 700; padding: 2px 8px; border-radius: 4px; background: ${diag.isSuccess ? '#064e3b; color: #6ee7b7;' : '#7f1d1d; color: #fca5a5;'};">${escapeHtml(diag.category || 'UNKNOWN_FAILURE')}</span>
                    </div>
                    <div style="color: #f8fafc; font-size: 12px; margin-bottom: 6px;"><strong>Failure Reason:</strong> ${escapeHtml(diag.failureReason || diag.errorMessage || 'No error details recorded.')}</div>
                    <div style="color: #94a3b8; font-size: 11px;"><strong>Gateway Error Code:</strong> <span style="font-family: monospace; color: #cbd5e1;">${escapeHtml(diag.gatewayErrorCode || 'NONE')}</span></div>
                    <div style="color: #94a3b8; font-size: 11px;"><strong>Retry Recommended:</strong> <span style="color: ${diag.retryRecommended ? '#34d399' : '#f87171'}; font-weight: 600;">${diag.retryRecommended ? 'YES' : 'NO'}</span></div>
                </div>

                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                    <h4 style="margin: 0 0 6px 0; font-size: 12px; color: #38bdf8;">Recommended Support Actions</h4>
                    <p style="margin: 0; color: #cbd5e1; font-size: 11px; white-space: pre-wrap;">${escapeHtml(diag.suggestedAction || 'Review transaction status with external provider gateway or initiate diagnostic investigation.')}</p>
                </div>

                ${diag.isDuplicateRisk ? `
                    <div style="background: #451a03; border: 1px solid #b45309; border-radius: 6px; padding: 10px; color: #fde68a;">
                        <strong>Warning: Duplicate Charge Risk Flagged</strong>
                        <div style="font-size: 11px; margin-top: 2px;">Multiple payment transactions detected with identical customer/amount within active time window.</div>
                    </div>
                ` : ''}
            </div>
        `;
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to diagnose transaction: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTxVerification(txId) {
    const container = document.getElementById('tx-verification-container');
    if (!container) return;
    container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Querying gateway and internal state for authoritative status verification...</div>';

    try {
        const verif = await agentApi.verifyTransactionStatus(txId);
        container.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 12px;">
                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px;">
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                        <h4 style="margin: 0 0 8px 0; font-size: 12px; color: #94a3b8;">Internal Authoritative State</h4>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Status:</span> <strong style="color: #f8fafc;">${escapeHtml(verif.internalStatus || '--')}</strong></div>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Amount:</span> <strong style="color: #34d399;">${verif.currency || 'USD'} ${(verif.internalAmount || 0).toFixed(2)}</strong></div>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Transaction ID:</span> <span style="font-family: monospace; color: #cbd5e1;">${verif.transactionId}</span></div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                        <h4 style="margin: 0 0 8px 0; font-size: 12px; color: #94a3b8;">External Gateway State</h4>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Gateway Status:</span> <strong style="color: #f8fafc;">${escapeHtml(verif.gatewayStatus || 'GATEWAY_RECORD_FOUND')}</strong></div>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Gateway Amount:</span> <strong style="color: #34d399;">${verif.currency || 'USD'} ${(verif.gatewayAmount || verif.internalAmount || 0).toFixed(2)}</strong></div>
                        <div style="margin-bottom: 4px;"><span style="color: #94a3b8;">Provider Payment ID:</span> <span style="font-family: monospace; color: #cbd5e1;">${escapeHtml(verif.providerPaymentId || 'N/A')}</span></div>
                    </div>
                </div>

                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                        <span style="font-weight: 700; color: #f8fafc;">Verification Outcome</span>
                        <span style="font-size: 10px; font-weight: 700; padding: 2px 8px; border-radius: 4px; background: ${verif.isMatch ? '#064e3b; color: #6ee7b7;' : '#7f1d1d; color: #fca5a5;'};">${verif.isMatch ? 'MATCH / CONSISTENT' : 'DISCREPANCY DETECTED'}</span>
                    </div>
                    <div style="color: #94a3b8; font-size: 11px;">${escapeHtml(verif.verificationDetails || 'Status verified across authoritative data sources.')}</div>
                    ${verif.hasDiscrepancy ? `
                        <div style="margin-top: 8px; padding: 8px; background: #451a03; border-radius: 4px; color: #fdba74; font-size: 11px;">
                            <strong>Discrepancy Type:</strong> ${escapeHtml(verif.discrepancyType || 'STATUS_MISMATCH')}
                        </div>
                    ` : ''}
                </div>
            </div>
        `;
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to verify transaction status: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTxInvoiceReceipt(txId) {
    const container = document.getElementById('tx-invoicereceipt-container');
    if (!container) return;
    container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Checking invoice and payment receipt records...</div>';

    try {
        const [inv, rcpt] = await Promise.allSettled([
            agentApi.getInvoiceByTransactionId(txId),
            agentApi.getReceiptByTransactionId(txId)
        ]);

        const invoice = inv.status === 'fulfilled' ? inv.value : null;
        const receipt = rcpt.status === 'fulfilled' ? rcpt.value : null;

        container.innerHTML = `
            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px;">
                <!-- Invoice Section -->
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                        <h4 style="margin: 0; font-size: 12px; color: #38bdf8;">Invoice Document</h4>
                        ${invoice ? `<span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #064e3b; color: #6ee7b7;">AVAILABLE</span>` : `<span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #334155; color: #94a3b8;">NO INVOICE</span>`}
                    </div>
                    ${invoice ? `
                        <div style="font-size: 11px; display: flex; flex-direction: column; gap: 4px;">
                            <div><span style="color: #94a3b8;">Invoice Number:</span> <strong style="color: #f8fafc; font-family: monospace;">${escapeHtml(invoice.invoiceNumber)}</strong></div>
                            <div><span style="color: #94a3b8;">Amount:</span> <strong style="color: #34d399;">${invoice.currency || 'USD'} ${(invoice.totalAmount || invoice.amount || 0).toFixed(2)}</strong></div>
                            <div><span style="color: #94a3b8;">Payment Status:</span> <span style="color: #f8fafc;">${escapeHtml(invoice.paymentStatus || invoice.status || '--')}</span></div>
                            <div><span style="color: #94a3b8;">Customer:</span> <span style="color: #cbd5e1;">${escapeHtml(invoice.customerEmail || '--')}</span></div>
                            <div><span style="color: #94a3b8;">Invoice Date:</span> <span style="color: #94a3b8;">${invoice.invoiceDate ? new Date(invoice.invoiceDate).toLocaleDateString() : '--'}</span></div>
                        </div>
                    ` : `
                        <div style="color: #64748b; font-size: 11px; padding: 12px 0;">No invoice record linked to this transaction.</div>
                    `}
                </div>

                <!-- Receipt Section -->
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                        <h4 style="margin: 0; font-size: 12px; color: #34d399;">Official Payment Receipt</h4>
                        ${receipt ? `<span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #064e3b; color: #6ee7b7;">ISSUED</span>` : `<span style="font-size: 9px; padding: 1px 5px; border-radius: 3px; background: #334155; color: #94a3b8;">NOT ISSUED</span>`}
                    </div>
                    ${receipt ? `
                        <div style="font-size: 11px; display: flex; flex-direction: column; gap: 4px;">
                            <div><span style="color: #94a3b8;">Receipt Number:</span> <strong style="color: #34d399; font-family: monospace;">${escapeHtml(receipt.receiptNumber)}</strong></div>
                            <div><span style="color: #94a3b8;">Acknowledged Amount:</span> <strong style="color: #34d399;">${receipt.currency || 'USD'} ${(receipt.amountPaid || receipt.amount || 0).toFixed(2)}</strong></div>
                            <div><span style="color: #94a3b8;">Payment Method:</span> <span style="font-family: monospace; color: #f8fafc;">${escapeHtml(receipt.maskedPaymentMethod || receipt.paymentMethod || '--')}</span></div>
                            <div><span style="color: #94a3b8;">Issued At:</span> <span style="color: #94a3b8;">${receipt.issuedAt ? new Date(receipt.issuedAt).toLocaleString() : '--'}</span></div>
                            <div><span style="color: #94a3b8;">Issued By:</span> <span style="color: #cbd5e1;">${escapeHtml(receipt.issuedByName || 'System')}</span></div>
                        </div>
                    ` : `
                        <div style="color: #64748b; font-size: 11px; padding: 12px 0;">No official receipt has been issued yet. Receipts can only be issued for confirmed successful transactions.</div>
                        <button type="button" id="btn-quick-issue-receipt" class="ticket-btn-primary" style="font-size: 10px; padding: 4px 10px; background: #059669;">Issue Receipt Now</button>
                    `}
                </div>
            </div>
        `;

        const btnQuick = document.getElementById('btn-quick-issue-receipt');
        if (btnQuick && selectedTransaction) {
            btnQuick.addEventListener('click', () => {
                openIssueReceiptModal(selectedTransaction);
            });
        }
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to load invoice & receipt: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTxRelationships(txId) {
    const container = document.getElementById('tx-relationships-container');
    if (!container) return;
    container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Mapping transaction entity graph...</div>';

    try {
        const rel = await agentApi.getTransactionRelationships(txId);
        container.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 12px;">
                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 10px;">
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Customer</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${escapeHtml(rel.userName || rel.customerEmail || ('User #' + (rel.userId || '--')))}</div>
                        <div style="color: #94a3b8; font-size: 10px;">ID: ${rel.userId || '--'}</div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Subscription</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${rel.subscriptionId ? '#' + rel.subscriptionId : 'No Subscription'}</div>
                        <div style="color: #94a3b8; font-size: 10px;">Plan: ${escapeHtml(rel.planName || '--')}</div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Invoice</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${rel.invoiceNumber ? escapeHtml(rel.invoiceNumber) : (rel.invoiceId ? '#' + rel.invoiceId : 'No Invoice')}</div>
                        <div style="color: #94a3b8; font-size: 10px;">Status: ${escapeHtml(rel.invoicePaymentStatus || '--')}</div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Receipt</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${rel.receiptNumber ? escapeHtml(rel.receiptNumber) : 'Not Issued'}</div>
                        <div style="color: #94a3b8; font-size: 10px;">ID: ${rel.receiptId || '--'}</div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Billing Support Cases</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${(rel.billingCaseIds || []).length} Associated</div>
                        <div style="color: #94a3b8; font-size: 10px;">Refs: ${(rel.billingCaseRefs || []).join(', ') || 'None'}</div>
                    </div>
                    <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px;">
                        <div style="color: #94a3b8; font-size: 10px; text-transform: uppercase;">Webhooks</div>
                        <div style="color: #f8fafc; font-weight: 600; margin-top: 2px;">${rel.webhookEventCount || 0} Events</div>
                        <div style="color: #94a3b8; font-size: 10px;">Delivered / Processed</div>
                    </div>
                </div>

                ${(rel.missingLinks || []).length > 0 ? `
                    <div style="background: #451a03; border: 1px solid #b45309; border-radius: 6px; padding: 10px; color: #fdba74;">
                        <strong>Detected Relationship Inconsistencies / Missing Links:</strong>
                        <ul style="margin: 4px 0 0 16px; padding: 0; font-size: 11px;">
                            ${rel.missingLinks.map(m => `<li>${escapeHtml(m)}</li>`).join('')}
                        </ul>
                    </div>
                ` : `
                    <div style="background: #064e3b; border: 1px solid #059669; border-radius: 6px; padding: 8px 12px; color: #6ee7b7; font-size: 11px;">
                        ✓ All relationship linkages are coherent across customer, subscription, invoice, and transaction boundaries.
                    </div>
                `}
            </div>
        `;
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to load relationships: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTxWebhooks(txId) {
    const container = document.getElementById('tx-webhooks-container');
    if (!container) return;
    container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Loading webhook telemetry...</div>';

    try {
        const events = await agentApi.getTransactionWebhooks(txId);
        if (!events || events.length === 0) {
            container.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">No webhook events recorded for this transaction.</div>';
            return;
        }

        container.innerHTML = events.map(w => `
            <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 10px; margin-bottom: 8px; font-size: 11px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                    <div style="display: flex; gap: 6px; align-items: center;">
                        <strong style="color: #38bdf8;">${escapeHtml(w.eventType || 'payment.event')}</strong>
                        <span style="font-size: 9px; padding: 1px 4px; border-radius: 3px; background: #1e293b; color: #94a3b8;">${escapeHtml(w.provider || 'GATEWAY')}</span>
                        <span style="font-size: 9px; padding: 1px 4px; border-radius: 3px; background: ${w.processingStatus === 'PROCESSED' ? '#064e3b; color: #6ee7b7;' : '#334155; color: #fbbf24;'};">${escapeHtml(w.processingStatus || 'ACCEPTED')}</span>
                    </div>
                    <span style="font-size: 10px; color: #64748b;">${w.receivedAt ? new Date(w.receivedAt).toLocaleString() : '--'}</span>
                </div>
                <div style="font-size: 10px; color: #94a3b8; margin-bottom: 4px;">Event ID: <span style="font-family: monospace; color: #cbd5e1;">${escapeHtml(w.eventId || ('EVT-' + w.id))}</span></div>
                ${w.sanitizedPayload ? `
                    <details style="font-size: 10px; background: #1e293b; padding: 4px 8px; border-radius: 4px;">
                        <summary style="cursor: pointer; color: #38bdf8;">Sanitized Payload (Redacted)</summary>
                        <pre style="white-space: pre-wrap; font-family: monospace; color: #cbd5e1; margin-top: 4px;">${escapeHtml(w.sanitizedPayload)}</pre>
                    </details>
                ` : ''}
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to load webhooks: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadTxInvestigations(txId) {
    const list = document.getElementById('tx-investigations-list');
    if (!list) return;
    list.innerHTML = '<div style="color: #64748b; text-align: center; padding: 20px;">Loading diagnostic investigations...</div>';

    try {
        const invs = await agentApi.getInvestigationsForTransaction(txId);
        if (!invs || invs.length === 0) {
            list.innerHTML = `
                <div style="color: #64748b; text-align: center; padding: 20px;">
                    <div>No diagnostic investigations opened for this transaction.</div>
                    <button type="button" id="btn-quick-start-tinv" class="ticket-btn-primary" style="font-size: 11px; padding: 4px 12px; background: #0284c7; margin-top: 8px;">Start Investigation</button>
                </div>
            `;
            const btnQuick = document.getElementById('btn-quick-start-tinv');
            if (btnQuick && selectedTransaction) {
                btnQuick.addEventListener('click', () => openCreateInvestigationModal(selectedTransaction.id));
            }
            return;
        }

        list.innerHTML = invs.map(inv => {
            const statusColor = inv.status === 'RESOLVED' ? '#34d399' :
                                inv.status === 'ESCALATED' ? '#f87171' : '#38bdf8';

            return `
                <div style="background: #0f172a; border: 1px solid #334155; border-radius: 6px; padding: 12px; margin-bottom: 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px;">
                        <div>
                            <div style="display: flex; gap: 6px; align-items: center;">
                                <strong style="color: #38bdf8;">${escapeHtml(inv.investigationReference || ('TINV-' + inv.id))}</strong>
                                <span style="font-size: 9px; font-weight: 700; color: ${statusColor}; background: #1e293b; padding: 1px 6px; border-radius: 3px;">${escapeHtml(inv.status)}</span>
                                <span style="font-size: 9px; background: #1e293b; color: #cbd5e1; padding: 1px 6px; border-radius: 3px;">${escapeHtml(inv.category)}</span>
                            </div>
                            <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">Lead Investigator: ${escapeHtml(inv.investigatorName || 'Unassigned')} · Opened: ${inv.createdAt ? new Date(inv.createdAt).toLocaleString() : '--'}</div>
                        </div>
                        <div style="display: flex; gap: 4px;">
                            ${inv.status !== 'RESOLVED' ? `
                                <button type="button" class="btn-tinv-add-note ticket-btn-secondary" style="font-size: 10px; padding: 2px 6px;" data-inv-id="${inv.id}">+ Note</button>
                                <button type="button" class="btn-tinv-resolve ticket-btn-primary" style="font-size: 10px; padding: 2px 8px; background: #059669;" data-inv-id="${inv.id}">Resolve</button>
                            ` : ''}
                        </div>
                    </div>

                    ${inv.suspectedDiscrepancy && inv.suspectedDiscrepancy !== 'NONE' ? `
                        <div style="font-size: 10px; color: #fdba74; margin-bottom: 6px;"><strong>Suspected:</strong> ${escapeHtml(inv.suspectedDiscrepancy)}</div>
                    ` : ''}

                    ${inv.resolutionSummary ? `
                        <div style="background: #064e3b; border-radius: 4px; padding: 6px 8px; margin-top: 6px; color: #6ee7b7; font-size: 11px;">
                            <strong>Resolved (${escapeHtml(inv.resolutionOutcome || 'DONE')}):</strong> ${escapeHtml(inv.resolutionSummary)}
                        </div>
                    ` : ''}

                    <!-- Notes inside investigation -->
                    <div id="tinv-notes-container-${inv.id}" style="margin-top: 8px; border-top: 1px solid #1e293b; padding-top: 6px;">
                        <div style="font-size: 10px; color: #94a3b8; margin-bottom: 4px;">Confidential Investigation Notes:</div>
                        ${(inv.notes || []).length > 0 ? (inv.notes || []).map(n => `
                            <div style="background: #1e293b; border-radius: 4px; padding: 6px 8px; margin-bottom: 4px; font-size: 10px;">
                                <div style="display: flex; justify-content: space-between; color: #94a3b8; margin-bottom: 2px;">
                                    <span style="font-weight: 600; color: #38bdf8;">${escapeHtml(n.authorName || 'Staff')} [${escapeHtml(n.noteType || 'DIAGNOSTIC')}]</span>
                                    <span>${n.createdAt ? new Date(n.createdAt).toLocaleString() : '--'}</span>
                                </div>
                                <div style="color: #cbd5e1; white-space: pre-wrap;">${escapeHtml(n.content)}</div>
                            </div>
                        `).join('') : '<div style="color: #64748b; font-size: 10px;">No notes recorded yet.</div>'}
                    </div>
                </div>
            `;
        }).join('');

        list.querySelectorAll('.btn-tinv-add-note').forEach(btn => {
            btn.addEventListener('click', () => {
                const invId = btn.getAttribute('data-inv-id');
                if (invId) openAddNoteModal(invId);
            });
        });

        list.querySelectorAll('.btn-tinv-resolve').forEach(btn => {
            btn.addEventListener('click', () => {
                const invId = btn.getAttribute('data-inv-id');
                if (invId) openResolveInvestigationModal(invId);
            });
        });
    } catch (err) {
        list.innerHTML = `<div style="color: #f87171; text-align: center; padding: 20px;">Failed to load investigations: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadReceiptsQueue(page = 0) {
    const tbody = document.getElementById('tbody-billing-receipts');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">Loading receipts...</td></tr>';

    try {
        const query = document.getElementById('receipts-search-input')?.value?.trim() || '';
        const status = document.getElementById('receipts-filter-status')?.value || 'ALL';

        const res = await agentApi.searchReceipts({
            query: query || undefined,
            status: status !== 'ALL' ? status : undefined,
            page: page,
            size: 15,
            sortBy: 'issuedAt',
            direction: 'DESC'
        });

        currentReceiptsPage = res.number ?? 0;
        currentReceiptsTotalPages = res.totalPages ?? 1;

        const pageInfo = document.getElementById('receipts-page-info');
        if (pageInfo) {
            pageInfo.textContent = `Showing page ${currentReceiptsPage + 1} of ${currentReceiptsTotalPages || 1} (${res.totalElements ?? 0} receipts)`;
        }

        const receipts = res.content || [];
        if (receipts.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">No receipts found matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = receipts.map(r => `
            <tr>
                <td><strong style="color: #34d399; font-family: monospace;">${escapeHtml(r.receiptNumber)}</strong></td>
                <td><span style="color: #38bdf8; font-family: monospace; font-size: 10px;">${escapeHtml(r.transactionNo || ('TX-' + r.transactionId))}</span></td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(r.customerName || r.customerEmail || 'Customer')}</div>
                    <div style="font-size: 10px; color: #94a3b8;">${escapeHtml(r.customerEmail || '')}</div>
                </td>
                <td><strong style="color: #34d399;">${r.currency || 'USD'} ${(r.amountPaid || r.amount || 0).toFixed(2)}</strong></td>
                <td><span style="font-family: monospace; font-size: 10px; color: #cbd5e1;">${escapeHtml(r.maskedPaymentMethod || r.paymentMethod || '--')}</span></td>
                <td><span style="font-size: 10px; font-weight: 700; color: #34d399; background: #064e3b; padding: 2px 6px; border-radius: 4px;">${escapeHtml(r.receiptStatus || 'ISSUED')}</span></td>
                <td><span style="font-size: 10px; color: #94a3b8;">${r.issuedAt ? new Date(r.issuedAt).toLocaleDateString() : '--'}</span></td>
                <td>
                    <button type="button" class="btn-view-rcpt-tx ticket-btn-secondary" style="font-size: 10px; padding: 2px 6px;" data-tx-id="${r.transactionId}">View TX</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-view-rcpt-tx').forEach(btn => {
            btn.addEventListener('click', () => {
                const txId = btn.getAttribute('data-tx-id');
                if (txId) {
                    switchBillingSubtab('transactions');
                    openTransactionDetail(txId);
                }
            });
        });
    } catch (err) {
        console.error('Failed to load receipts:', err);
        tbody.innerHTML = `<tr><td colspan="8" class="ticket-empty" style="color: #f87171;">Failed to load receipts: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// Modal helper openers
export function openCreateInvestigationModal(transactionId) {
    const modal = document.getElementById('modal-create-transaction-investigation');
    if (!modal) return;
    const hiddenId = document.getElementById('create-tinv-tx-id');
    if (hiddenId) hiddenId.value = transactionId;
    modal.style.display = 'flex';
}

export function openAddNoteModal(investigationId) {
    const modal = document.getElementById('modal-add-transaction-note');
    if (!modal) return;
    const hiddenId = document.getElementById('add-txnote-investigation-id');
    if (hiddenId) hiddenId.value = investigationId;
    modal.style.display = 'flex';
}

export function openResolveInvestigationModal(investigationId) {
    const modal = document.getElementById('modal-resolve-transaction-investigation');
    if (!modal) return;
    const hiddenId = document.getElementById('resolve-tinv-id');
    if (hiddenId) hiddenId.value = investigationId;
    modal.style.display = 'flex';
}

export function openIssueReceiptModal(tx) {
    const modal = document.getElementById('modal-issue-payment-receipt');
    if (!modal) return;
    const hiddenId = document.getElementById('issue-rcpt-tx-id');
    if (hiddenId) hiddenId.value = tx.id;
    const noSpan = document.getElementById('issue-rcpt-tx-no');
    if (noSpan) noSpan.textContent = tx.transactionNo || ('TX-' + tx.id);
    modal.style.display = 'flex';
}

// =============================================================================
// SETUP BILLING & TRANSACTIONS WORKSPACE
// =============================================================================

export function setupBillingWorkspace() {
    // 1. Subnavigation buttons
    const btnSubCases = document.getElementById('billing-subtab-btn-cases');
    const btnSubTx = document.getElementById('billing-subtab-btn-transactions');
    const btnSubRcpt = document.getElementById('billing-subtab-btn-receipts');

    if (btnSubCases) btnSubCases.addEventListener('click', () => switchBillingSubtab('cases'));
    if (btnSubTx) btnSubTx.addEventListener('click', () => switchBillingSubtab('transactions'));
    if (btnSubRcpt) btnSubRcpt.addEventListener('click', () => switchBillingSubtab('receipts'));

    // 2. Billing Cases Controls
    const btnApplyCaseFilters = document.getElementById('billing-btn-apply-filters');
    const inputCaseSearch = document.getElementById('billing-case-search-input');
    const btnCasePrev = document.getElementById('billing-cases-prev-btn');
    const btnCaseNext = document.getElementById('billing-cases-next-btn');

    if (btnApplyCaseFilters) btnApplyCaseFilters.addEventListener('click', () => { currentBillingCasePage = 0; loadBillingCases(); });
    if (inputCaseSearch) inputCaseSearch.addEventListener('keyup', (e) => { if (e.key === 'Enter') { currentBillingCasePage = 0; loadBillingCases(); } });
    if (btnCasePrev) btnCasePrev.addEventListener('click', () => { if (currentBillingCasePage > 0) { currentBillingCasePage--; loadBillingCases(); } });
    if (btnCaseNext) btnCaseNext.addEventListener('click', () => { if (currentBillingCasePage < currentBillingCaseTotalPages - 1) { currentBillingCasePage++; loadBillingCases(); } });

    // Billing Case Create Modal
    const btnOpenCreateCase = document.getElementById('billing-btn-open-create-modal');
    const modalCreateCase = document.getElementById('modal-create-billing-case');
    const btnCloseCreateCase = document.getElementById('btn-close-create-bcase');
    const formCreateCase = document.getElementById('form-create-billing-case');

    if (btnOpenCreateCase && modalCreateCase) btnOpenCreateCase.addEventListener('click', () => { modalCreateCase.style.display = 'flex'; });
    if (btnCloseCreateCase && modalCreateCase) btnCloseCreateCase.addEventListener('click', () => { modalCreateCase.style.display = 'none'; });

    if (formCreateCase) {
        formCreateCase.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const data = {
                    category: document.getElementById('cb-case-category')?.value,
                    title: document.getElementById('cb-case-title')?.value?.trim(),
                    summary: document.getElementById('cb-case-summary')?.value?.trim() || null,
                    userEmail: document.getElementById('cb-case-user-email')?.value?.trim() || null,
                    companyName: document.getElementById('cb-case-company-name')?.value?.trim() || null,
                    subscriptionId: document.getElementById('cb-case-sub-id')?.value ? Number(document.getElementById('cb-case-sub-id').value) : null,
                    invoiceNumber: document.getElementById('cb-case-inv-num')?.value?.trim() || null
                };
                await agentApi.createBillingCase(data);
                alert('Billing support case created successfully');
                if (modalCreateCase) modalCreateCase.style.display = 'none';
                formCreateCase.reset();
                loadBillingStats();
                loadBillingCases();
            } catch (err) {
                alert('Failed to create billing case: ' + err.message);
            }
        });
    }

    // Billing Case Detail Modal Close
    const btnCloseCaseDetail = document.getElementById('btn-close-bcase-detail');
    const modalCaseDetail = document.getElementById('modal-billing-case-detail');
    if (btnCloseCaseDetail && modalCaseDetail) btnCloseCaseDetail.addEventListener('click', () => { modalCaseDetail.style.display = 'none'; });

    // 3. Transactions Controls (Module 67)
    const btnApplyTxFilters = document.getElementById('tx-btn-apply-filters');
    const inputTxSearch = document.getElementById('tx-search-input');
    const btnTxRefresh = document.getElementById('tx-btn-refresh-queue');
    const btnTxPrev = document.getElementById('tx-prev-btn');
    const btnTxNext = document.getElementById('tx-next-btn');

    if (btnApplyTxFilters) btnApplyTxFilters.addEventListener('click', () => { currentTxPage = 0; loadTransactionsQueue(0); });
    if (inputTxSearch) inputTxSearch.addEventListener('keyup', (e) => { if (e.key === 'Enter') { currentTxPage = 0; loadTransactionsQueue(0); } });
    if (btnTxRefresh) btnTxRefresh.addEventListener('click', () => { loadTransactionStats(); loadTransactionsQueue(currentTxPage); });
    if (btnTxPrev) btnTxPrev.addEventListener('click', () => { if (currentTxPage > 0) { currentTxPage--; loadTransactionsQueue(currentTxPage); } });
    if (btnTxNext) btnTxNext.addEventListener('click', () => { if (currentTxPage < currentTxTotalPages - 1) { currentTxPage++; loadTransactionsQueue(currentTxPage); } });

    // Transaction Detail Inspector Tabs
    document.querySelectorAll('.tx-subtab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const tab = btn.getAttribute('data-txtab');
            if (tab) switchTxDetailSubtab(tab);
        });
    });

    // Transaction Inspector Header Action Buttons
    const btnCloseTxDetail = document.getElementById('btn-close-modal-tx-detail');
    const modalTxDetail = document.getElementById('modal-transaction-detail');
    if (btnCloseTxDetail && modalTxDetail) btnCloseTxDetail.addEventListener('click', () => { modalTxDetail.style.display = 'none'; });

    const btnTxVerify = document.getElementById('btn-tx-open-verify-status');
    if (btnTxVerify) {
        btnTxVerify.addEventListener('click', () => {
            if (selectedTransaction) {
                switchTxDetailSubtab('verification');
            }
        });
    }

    const btnTxInvestigate = document.getElementById('btn-tx-open-investigate');
    if (btnTxInvestigate) {
        btnTxInvestigate.addEventListener('click', () => {
            if (selectedTransaction) {
                openCreateInvestigationModal(selectedTransaction.id);
            }
        });
    }

    const btnTxIssueReceipt = document.getElementById('btn-tx-open-issue-receipt');
    if (btnTxIssueReceipt) {
        btnTxIssueReceipt.addEventListener('click', () => {
            if (selectedTransaction) {
                openIssueReceiptModal(selectedTransaction);
            }
        });
    }

    const btnTxAddNote = document.getElementById('btn-tx-open-add-note');
    if (btnTxAddNote) {
        btnTxAddNote.addEventListener('click', () => {
            if (selectedTransaction) {
                openCreateInvestigationModal(selectedTransaction.id);
            }
        });
    }

    // 4. Modal: Create Transaction Investigation
    const modalCreateTinv = document.getElementById('modal-create-transaction-investigation');
    const btnCloseCreateTinv = document.getElementById('btn-close-create-tinv');
    const btnCancelCreateTinv = document.getElementById('btn-cancel-create-tinv');
    const formCreateTinv = document.getElementById('form-create-transaction-investigation');

    if (btnCloseCreateTinv && modalCreateTinv) btnCloseCreateTinv.addEventListener('click', () => { modalCreateTinv.style.display = 'none'; });
    if (btnCancelCreateTinv && modalCreateTinv) btnCancelCreateTinv.addEventListener('click', () => { modalCreateTinv.style.display = 'none'; });

    if (formCreateTinv) {
        formCreateTinv.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const txId = document.getElementById('create-tinv-tx-id')?.value;
                const caseIdVal = document.getElementById('create-tinv-case-id')?.value;
                const data = {
                    transactionId: txId ? Number(txId) : (selectedTransaction ? selectedTransaction.id : null),
                    billingCaseId: caseIdVal ? Number(caseIdVal) : null,
                    category: document.getElementById('create-tinv-category')?.value,
                    priority: document.getElementById('create-tinv-priority')?.value,
                    suspectedDiscrepancy: document.getElementById('create-tinv-discrepancy')?.value,
                    initialNotes: document.getElementById('create-tinv-notes')?.value?.trim() || null
                };
                await agentApi.createTransactionInvestigation(data);
                alert('Transaction investigation opened successfully');
                if (modalCreateTinv) modalCreateTinv.style.display = 'none';
                formCreateTinv.reset();
                loadTransactionStats();
                if (selectedTransaction) {
                    switchTxDetailSubtab('investigation');
                }
            } catch (err) {
                alert('Failed to open investigation: ' + err.message);
            }
        });
    }

    // 5. Modal: Add Investigation Note
    const modalAddNote = document.getElementById('modal-add-transaction-note');
    const btnCloseAddNote = document.getElementById('btn-close-add-txnote');
    const btnCancelAddNote = document.getElementById('btn-cancel-add-txnote');
    const formAddNote = document.getElementById('form-add-transaction-note');

    if (btnCloseAddNote && modalAddNote) btnCloseAddNote.addEventListener('click', () => { modalAddNote.style.display = 'none'; });
    if (btnCancelAddNote && modalAddNote) btnCancelAddNote.addEventListener('click', () => { modalAddNote.style.display = 'none'; });

    if (formAddNote) {
        formAddNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const invId = document.getElementById('add-txnote-investigation-id')?.value;
                const data = {
                    noteType: document.getElementById('add-txnote-type')?.value,
                    content: document.getElementById('add-txnote-content')?.value?.trim()
                };
                await agentApi.addTransactionNote(invId, data);
                alert('Diagnostic note added successfully');
                if (modalAddNote) modalAddNote.style.display = 'none';
                formAddNote.reset();
                if (selectedTransaction) {
                    loadTxInvestigations(selectedTransaction.id);
                }
            } catch (err) {
                alert('Failed to add note: ' + err.message);
            }
        });
    }

    // 6. Modal: Resolve Investigation
    const modalResolveTinv = document.getElementById('modal-resolve-transaction-investigation');
    const btnCloseResolveTinv = document.getElementById('btn-close-resolve-tinv');
    const btnCancelResolveTinv = document.getElementById('btn-cancel-resolve-tinv');
    const formResolveTinv = document.getElementById('form-resolve-transaction-investigation');

    if (btnCloseResolveTinv && modalResolveTinv) btnCloseResolveTinv.addEventListener('click', () => { modalResolveTinv.style.display = 'none'; });
    if (btnCancelResolveTinv && modalResolveTinv) btnCancelResolveTinv.addEventListener('click', () => { modalResolveTinv.style.display = 'none'; });

    if (formResolveTinv) {
        formResolveTinv.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const invId = document.getElementById('resolve-tinv-id')?.value;
                const data = {
                    resolutionOutcome: document.getElementById('resolve-tinv-outcome')?.value,
                    resolutionSummary: document.getElementById('resolve-tinv-summary')?.value?.trim()
                };
                await agentApi.resolveTransactionInvestigation(invId, data);
                alert('Transaction investigation resolved successfully');
                if (modalResolveTinv) modalResolveTinv.style.display = 'none';
                formResolveTinv.reset();
                loadTransactionStats();
                if (selectedTransaction) {
                    loadTxInvestigations(selectedTransaction.id);
                }
            } catch (err) {
                alert('Failed to resolve investigation: ' + err.message);
            }
        });
    }

    // 7. Modal: Issue Payment Receipt
    const modalIssueRcpt = document.getElementById('modal-issue-payment-receipt');
    const btnCloseIssueRcpt = document.getElementById('btn-close-issue-rcpt');
    const btnCancelIssueRcpt = document.getElementById('btn-cancel-issue-rcpt');
    const formIssueRcpt = document.getElementById('form-issue-payment-receipt');

    if (btnCloseIssueRcpt && modalIssueRcpt) btnCloseIssueRcpt.addEventListener('click', () => { modalIssueRcpt.style.display = 'none'; });
    if (btnCancelIssueRcpt && modalIssueRcpt) btnCancelIssueRcpt.addEventListener('click', () => { modalIssueRcpt.style.display = 'none'; });

    if (formIssueRcpt) {
        formIssueRcpt.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const txId = document.getElementById('issue-rcpt-tx-id')?.value;
                const data = {
                    transactionId: txId ? Number(txId) : (selectedTransaction ? selectedTransaction.id : null),
                    notes: document.getElementById('issue-rcpt-notes')?.value?.trim() || null
                };
                const rcpt = await agentApi.issuePaymentReceipt(data);
                alert(`Official payment receipt issued: ${rcpt.receiptNumber || 'Success'}`);
                if (modalIssueRcpt) modalIssueRcpt.style.display = 'none';
                formIssueRcpt.reset();
                loadTransactionStats();
                if (selectedTransaction) {
                    loadTxInvoiceReceipt(selectedTransaction.id);
                }
                if (currentBillingSubtab === 'receipts') {
                    loadReceiptsQueue(0);
                }
            } catch (err) {
                alert('Failed to issue receipt: ' + err.message);
            }
        });
    }

    // 8. Receipts Controls
    const btnApplyRcptFilters = document.getElementById('receipts-btn-apply-filters');
    const inputRcptSearch = document.getElementById('receipts-search-input');
    const btnRcptPrev = document.getElementById('receipts-prev-btn');
    const btnRcptNext = document.getElementById('receipts-next-btn');

    if (btnApplyRcptFilters) btnApplyRcptFilters.addEventListener('click', () => { currentReceiptsPage = 0; loadReceiptsQueue(0); });
    if (inputRcptSearch) inputRcptSearch.addEventListener('keyup', (e) => { if (e.key === 'Enter') { currentReceiptsPage = 0; loadReceiptsQueue(0); } });
    if (btnRcptPrev) btnRcptPrev.addEventListener('click', () => { if (currentReceiptsPage > 0) { currentReceiptsPage--; loadReceiptsQueue(currentReceiptsPage); } });
    if (btnRcptNext) btnRcptNext.addEventListener('click', () => { if (currentReceiptsPage < currentReceiptsTotalPages - 1) { currentReceiptsPage++; loadReceiptsQueue(currentReceiptsPage); } });
}
