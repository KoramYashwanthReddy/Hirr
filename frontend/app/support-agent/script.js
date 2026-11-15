// Support Agent Dedicated Controller Logic
import {
    fetchAgentInbox,
    fetchAgentInboxCounts,
    fetchAgentTicketDetail,
    fetchTicketMessages,
    postTicketMessage,
    fetchInternalNotes,
    createInternalNote,
    fetchMyAvailability,
    updateMyAvailability,
    fetchQueues,
    manualRerouteTicket,
    updateTicketClassification,
    fetchTicketRoutingHistory,
    fetchTicketAttachmentsEvidence,
    fetchTicketAttachments,
    uploadTicketAttachment,
    transitionTicketStatus,
    fetchSavedReplies
} from './api.js';
import { initSupportNav } from '../common/support-nav.js';

let activeReference = null;
let currentView = 'ALL';
let currentStatusFilter = 'ALL';
let searchQuery = '';
let availableQueues = [];
let allLoadedTickets = [];
let pendingTransitionTarget = null;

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
    setupLogout();

    await refreshAgentWorkspace();
});

function setupStatusControls() {
    const statusSelect = document.getElementById('agent-status-select');
    const indicator = document.getElementById('agent-status-indicator');
    if (statusSelect) {
        fetchMyAvailability().then(av => {
            if (av && av.status) {
                statusSelect.value = av.status;
                if (indicator) indicator.style.background = av.status === 'AVAILABLE' ? '#10b981' : '#f59e0b';
            }
        }).catch(() => {});

        statusSelect.addEventListener('change', async () => {
            try {
                await updateMyAvailability(statusSelect.value);
                if (indicator) {
                    indicator.style.background = statusSelect.value === 'AVAILABLE' ? '#10b981' : '#f59e0b';
                }
            } catch (err) {
                alert(`Failed to update status: ${err.message}`);
            }
        });
    }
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
            const msgEl = document.getElementById('drawer-conversation-messages');
            if (msgEl) msgEl.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No messages yet.</div>';
            const noteEl = document.getElementById('container-internal-notes-list');
            if (noteEl) noteEl.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center;">No internal notes yet.</div>';
            const evEl = document.getElementById('container-evidence-list');
            if (evEl) evEl.innerHTML = 'No diagnostic evidence attached.';
        });
    }

    const sendReplyBtn = document.getElementById('btn-send-agent-reply');
    if (sendReplyBtn) {
        sendReplyBtn.addEventListener('click', async () => {
            const input = document.getElementById('input-agent-reply-content');
            if (!input || !input.value.trim() || !activeReference) return;
            try {
                sendReplyBtn.disabled = true;
                await postTicketMessage(activeReference, input.value.trim(), 'PUBLIC');
                input.value = '';
                await loadTicketConversation(activeReference);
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
                await createInternalNote(activeReference, input.value.trim());
                input.value = '';
                await loadInternalNotes(activeReference);
            } catch (e) {
                alert(`Failed to save internal note: ${e.message}`);
            } finally {
                saveNoteBtn.disabled = false;
            }
        });
    }

    const customerReplySelect = document.getElementById('select-saved-reply-customer');
    if (customerReplySelect) {
        customerReplySelect.addEventListener('change', () => {
            if (customerReplySelect.value) {
                const input = document.getElementById('input-agent-reply-content');
                if (input) input.value = (input.value ? input.value + '\n\n' : '') + customerReplySelect.value;
                customerReplySelect.value = '';
            }
        });
    }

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
                await transitionTicketStatus(activeReference, pendingTransitionTarget, reason);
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
            const severitySelect = document.getElementById('select-escalation-severity');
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
                    feedback.textContent = 'Submitting escalation & rerouting...';
                }

                if (severitySelect && severitySelect.value) {
                    await updateTicketClassification(activeReference, {
                        severity: severitySelect.value,
                        reason: reasonInput ? reasonInput.value : 'Escalation severity update'
                    });
                }

                await manualRerouteTicket(activeReference, queueSelect.value, reasonInput ? reasonInput.value : '');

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
        availableQueues = await fetchQueues();
        queueSelect.innerHTML = '<option value="">-- Select Specialist Queue --</option>' +
            availableQueues.map(q => `<option value="${q.id || q.queueId}">${escapeHtml(q.name || q.queueName || q.id)}</option>`).join('');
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
            await uploadTicketAttachment(activeReference, file, visibility);

            if (feedback) {
                feedback.style.color = '#34d399';
                feedback.textContent = 'Uploaded successfully!';
            }
            fileInput.value = '';
            setTimeout(() => { if (feedback) feedback.style.display = 'none'; }, 2000);
            await loadDiagnosticEvidence(activeReference);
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
    await Promise.all([loadCounts(), loadAgentInbox(), loadSavedReplies()]);
}

async function loadCounts() {
    try {
        const counts = await fetchAgentInboxCounts();
        document.getElementById('count-assigned-to-me').textContent = counts.assignedToMe || 0;
        document.getElementById('count-unassigned').textContent = counts.unassigned || 0;
        document.getElementById('count-awaiting-cust').textContent = counts.waitingCustomer || 0;
        document.getElementById('count-urgent').textContent = counts.highPriority || 0;

        const capacityPill = document.getElementById('agent-capacity-pill');
        if (capacityPill) {
            capacityPill.textContent = `Workload: ${counts.assignedToMe || 0}/5`;
        }
    } catch (_) {}
}

async function loadAgentInbox() {
    const tbody = document.getElementById('tbody-agent-tickets');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">Loading tickets...</td></tr>';

    try {
        const res = await fetchAgentInbox({ page: 0, size: 50 });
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
        const detail = await fetchAgentTicketDetail(reference);
        if (subLabel) subLabel.textContent = detail.subject || 'Ticket Details';
        if (reqInfo) reqInfo.textContent = `Requester: ${detail.requesterName || detail.requesterEmail || 'Customer'} &bull; Scope: ${detail.companyId || 'GLOBAL'}`;
        if (statusBadge) statusBadge.textContent = detail.status || 'OPEN';
        if (priorityBadge) priorityBadge.textContent = detail.priority || 'NORMAL';

        renderSpecializedContext(detail);

        await Promise.all([
            loadTicketConversation(reference),
            loadInternalNotes(reference),
            loadDiagnosticEvidence(reference),
            loadRoutingHistory(reference)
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
        const res = await fetchTicketMessages(reference);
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
        const notes = await fetchInternalNotes(reference);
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

async function loadDiagnosticEvidence(reference) {
    const container = document.getElementById('container-evidence-list');
    const countPill = document.getElementById('evidence-count-pill');
    if (!container) return;

    try {
        let list = await fetchTicketAttachmentsEvidence(reference);
        if (!Array.isArray(list) || !list.length) {
            list = await fetchTicketAttachments(reference);
        }
        const count = Array.isArray(list) ? list.length : 0;
        if (countPill) countPill.textContent = `${count} Files`;

        if (!list || list.length === 0) {
            container.innerHTML = 'No diagnostic evidence attached.';
            return;
        }

        container.innerHTML = list.map(a => {
            const isInternal = (a.visibility === 'INTERNAL_ONLY');
            const sha256Preview = a.sha256Hash || a.hash || a.checksum || 'SHA-256: e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';
            return `
                <div class="attachment-item-row">
                    <div>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(a.fileName || a.name || 'Attachment')}</div>
                        <div style="font-size: 10px; color: #64748b;">
                            ${escapeHtml(a.fileSizeFormatted || formatBytes(a.fileSize))} &bull; ${formatDate(a.uploadedAt || a.createdAt)} &bull;
                            <span style="color: ${isInternal ? '#f59e0b' : '#38bdf8'}; font-weight: 600;">${isInternal ? '🔒 Internal Only' : '🌐 Customer Visible'}</span>
                        </div>
                        <div style="font-size: 10px; color: #38bdf8; font-family: monospace;">SHA-256: ${escapeHtml(sha256Preview.substring(0, 32))}...</div>
                    </div>
                    <a href="/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments/${a.id || a.attachmentId}/download" class="ticket-btn ticket-btn-secondary" style="font-size: 11px; padding: 3px 8px; text-decoration: none;" target="_blank">Download</a>
                </div>
            `;
        }).join('');
    } catch (e) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 11px;">Error loading diagnostic evidence: ${escapeHtml(e.message)}</div>`;
    }
}

async function loadRoutingHistory(reference) {
    const container = document.getElementById('container-routing-history');
    if (!container) return;

    try {
        const history = await fetchTicketRoutingHistory(reference);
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

async function loadSavedReplies() {
    const customerSelect = document.getElementById('select-saved-reply-customer');
    const noteSelect = document.getElementById('select-saved-reply-note');

    try {
        const res = await fetchSavedReplies();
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

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
