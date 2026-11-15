// ==================================================
// COMPANY OWNER SUPPORT TICKETS JS — REAL API SYNC
// Location: company-owner/tickets/tickets.js
// ==================================================

import { ticketsApi } from './tickets.api.js';

// Application State
const state = {
    companyId: null,
    tickets: [],
    selectedTicket: null,
    selectedReference: null,
    lifecycleOpts: null,
    activeLifecycleAction: null,
    statusFilter: '',
    searchQuery: '',
    categoryFilter: '',
    priorityFilter: '',
    sortField: 'updatedAt',
    sortDirection: 'DESC',
    currentPage: 0,
    pageSize: 10,
    totalPages: 1,
    totalElements: 0,
    isLoading: false
};

// ==================================================
// INITIALIZATION
// ==================================================
export async function initTickets() {
    state.companyId = await getActiveCompanyId();
    setupStatusTabs();
    setupEventListeners();
    setupCreateModal();
    setupLifecycleControls();
    setupReplySender();
    setupAttachmentControls();
    setupCompanyStorageListener();

    await Promise.all([
        loadSummaryMetrics(),
        loadTickets()
    ]);
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTickets);
} else {
    initTickets();
}

// ==================================================
// COMPANY CONTEXT RESOLUTION & STORAGE LISTENER
// ==================================================
async function getActiveCompanyId() {
    let companyId = null;
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }
    } catch (e) {
        console.warn('Could not parse user storage:', e);
    }

    if (!companyId) {
        try {
            const stored = localStorage.getItem('current_company_id');
            if (stored) companyId = stored;
        } catch (e) {}
    }

    return companyId ? String(companyId) : null;
}

function setupCompanyStorageListener() {
    window.addEventListener('storage', async (e) => {
        if (e.key === 'current_company_id' || e.key === 'hyrr_user' || e.key === 'user') {
            const newCompanyId = await getActiveCompanyId();
            if (newCompanyId !== state.companyId) {
                state.companyId = newCompanyId;
                state.currentPage = 0;
                state.selectedReference = null;
                state.selectedTicket = null;
                const panel = document.getElementById('co-ticket-details-panel');
                if (panel) panel.classList.add('hidden');
                await Promise.all([loadSummaryMetrics(), loadTickets()]);
            }
        }
    });
}

// ==================================================
// METRICS LOADING
// ==================================================
async function loadSummaryMetrics() {
    try {
        const metrics = await ticketsApi.getMetricsSummary(state.companyId);
        if (!metrics) return;

        const totalEl = document.getElementById('co-metric-total');
        const openEl = document.getElementById('co-metric-open');
        const inProgEl = document.getElementById('co-metric-inprogress');
        const waitEl = document.getElementById('co-metric-waiting');
        const resolvedEl = document.getElementById('co-metric-resolved');
        const slaEl = document.getElementById('co-metric-sla');

        if (totalEl) totalEl.textContent = metrics.totalTickets ?? 0;
        if (openEl) openEl.textContent = metrics.openTickets ?? 0;
        if (inProgEl) inProgEl.textContent = metrics.inProgressTickets ?? 0;
        if (waitEl) waitEl.textContent = metrics.awaitingCustomerAction ?? 0;
        if (resolvedEl) resolvedEl.textContent = metrics.resolvedTickets ?? 0;
        if (slaEl && metrics.firstResponseSlaCompliancePercentage !== undefined) {
            slaEl.textContent = `${Math.round(metrics.firstResponseSlaCompliancePercentage)}%`;
        }
    } catch (err) {
        console.warn('Could not load company support metrics:', err.message);
    }
}

// ==================================================
// TICKETS LIST LOADING & RENDERING
// ==================================================
async function loadTickets() {
    const tbody = document.getElementById('co-tickets-tbody');
    if (!tbody) return;

    state.isLoading = true;
    tbody.innerHTML = `
        <tr id="co-tickets-loading">
            <td colspan="6" style="text-align:center; padding:36px; color:#64748B;">
                <div style="display:inline-flex; align-items:center; gap:8px;">
                    <span>Loading company support tickets...</span>
                </div>
            </td>
        </tr>
    `;

    try {
        const response = await ticketsApi.searchTickets({
            query: state.searchQuery || undefined,
            status: state.statusFilter || undefined,
            category: state.categoryFilter || undefined,
            priority: state.priorityFilter || undefined,
            companyId: state.companyId || undefined,
            sortField: state.sortField,
            sortDirection: state.sortDirection,
            page: state.currentPage,
            size: state.pageSize
        });

        const items = response?.content || response?.items || (Array.isArray(response) ? response : []);
        state.tickets = items;
        state.totalPages = response?.totalPages || (items.length > 0 ? 1 : 0);
        state.totalElements = response?.totalElements ?? items.length;

        renderTicketsTable(items);
        updatePaginationDisplay();
    } catch (err) {
        console.error('Failed to load company tickets:', err);
        tbody.innerHTML = `
            <tr class="co-empty-state-row">
                <td colspan="6" style="text-align:center; padding:36px; color:#DC2626;">
                    Failed to load tickets: ${escapeHtml(err.message || 'Server error')}
                    <div style="margin-top:8px;">
                        <button type="button" class="co-btn-ctrl-outline" id="co-btn-retry-tickets" style="padding:4px 12px; font-size:12px;">Retry</button>
                    </div>
                </td>
            </tr>
        `;
        document.getElementById('co-btn-retry-tickets')?.addEventListener('click', loadTickets);
    } finally {
        state.isLoading = false;
    }
}

function renderTicketsTable(tickets) {
    const tbody = document.getElementById('co-tickets-tbody');
    if (!tbody) return;

    if (!tickets || tickets.length === 0) {
        tbody.innerHTML = `
            <tr class="co-empty-state-row">
                <td colspan="6" style="text-align:center; padding:40px 20px; color:#64748B;">
                    <div style="font-size:14px; font-weight:600; color:#334155; margin-bottom:4px;">No support tickets found</div>
                    <div style="font-size:12px;">No requests match the selected company filter criteria.</div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = tickets.map(ticket => {
        const ref = escapeHtml(ticket.publicReference || ticket.reference || 'TICK-NEW');
        const subject = escapeHtml(ticket.subject || 'No subject');
        const category = escapeHtml(ticket.categoryName || ticket.category || 'General Support');
        const priority = ticket.priority || 'MEDIUM';
        const status = ticket.status || 'OPEN';

        const prioBadgeClass = getPriorityBadgeClass(priority);
        const statusPillClass = getStatusPillClass(status);
        const isActive = state.selectedReference === ref ? 'active' : '';

        return `
            <tr class="co-ticket-row ${isActive}" data-ref="${ref}">
                <td class="co-td-check" onclick="event.stopPropagation()"><input type="checkbox"></td>
                <td><span class="co-tck-code blue">${ref}</span></td>
                <td>
                    <div class="co-tck-subject-box">
                        <span class="co-tck-title">${subject}</span>
                        <span class="co-tck-sub">${escapeHtml(ticket.description?.substring(0, 70) || '')}${ticket.description?.length > 70 ? '...' : ''}</span>
                    </div>
                </td>
                <td><span class="co-cat-badge blue">${category}</span></td>
                <td><span class="co-prio-badge ${prioBadgeClass}">${escapeHtml(priority)}</span></td>
                <td><span class="co-status-pill ${statusPillClass}">${escapeHtml(formatStatusLabel(status))}</span></td>
            </tr>
        `;
    }).join('');

    // Bind row click handlers
    tbody.querySelectorAll('.co-ticket-row').forEach(row => {
        row.addEventListener('click', () => {
            const ref = row.getAttribute('data-ref');
            if (ref) selectTicket(ref);
        });
    });
}

// ==================================================
// TICKET DETAILS & CONVERSATION SYNC
// ==================================================
async function selectTicket(reference) {
    state.selectedReference = reference;

    // Highlight active row in table
    document.querySelectorAll('.co-ticket-row').forEach(r => {
        if (r.getAttribute('data-ref') === reference) {
            r.classList.add('active');
        } else {
            r.classList.remove('active');
        }
    });

    const panel = document.getElementById('co-ticket-details-panel');
    if (panel) panel.classList.remove('hidden');

    // Populate placeholder while loading
    const codeEl = document.getElementById('co-td-code');
    const titleEl = document.getElementById('co-td-title');
    const descBox = document.getElementById('co-td-desc-box');
    const timelineEl = document.getElementById('co-act-timeline');

    if (codeEl) codeEl.textContent = reference;
    if (titleEl) titleEl.textContent = 'Loading ticket details...';
    if (timelineEl) timelineEl.innerHTML = '<div style="padding:16px; color:#64748B; font-size:12px; text-align:center;">Loading conversation messages...</div>';

    try {
        const [timelineData, messagesData, lifecycleOpts] = await Promise.all([
            ticketsApi.getTicketTimeline(reference).catch(() => null),
            ticketsApi.getTicketMessages(reference, 0, 50).catch(() => []),
            ticketsApi.getLifecycleOptions(reference).catch(() => null)
        ]);

        const ticket = timelineData?.ticket || state.tickets.find(t => (t.publicReference || t.reference) === reference) || {};
        state.selectedTicket = ticket;
        state.lifecycleOpts = lifecycleOpts;

        // Render Header & Meta
        if (codeEl) codeEl.textContent = reference;
        if (titleEl) titleEl.textContent = ticket.subject || 'Support Request';

        const subEl = document.getElementById('co-td-sub');
        if (subEl) subEl.textContent = `Category: ${ticket.categoryName || 'General Support'} · Updated ${formatTimeAgo(ticket.updatedAt || ticket.createdAt)}`;

        const statusEl = document.getElementById('co-td-status');
        const resolvedStatus = lifecycleOpts?.currentStatus || ticket.status || 'OPEN';
        if (statusEl) {
            statusEl.className = `co-status-pill ${getStatusPillClass(resolvedStatus)}`;
            statusEl.textContent = formatStatusLabel(resolvedStatus);
        }

        const catEl = document.getElementById('co-td-cat');
        if (catEl) catEl.textContent = ticket.categoryName || 'Support';

        const prioEl = document.getElementById('co-td-prio');
        if (prioEl) {
            prioEl.className = `co-prio-badge ${getPriorityBadgeClass(ticket.priority)}`;
            prioEl.textContent = ticket.priority || 'MEDIUM';
        }

        const reqNameEl = document.getElementById('co-td-req-name');
        if (reqNameEl) reqNameEl.textContent = ticket.requesterName || ticket.requesterEmail || 'Customer User';

        const slaSubEl = document.getElementById('co-td-sla-sub');
        if (slaSubEl) {
            slaSubEl.textContent = ticket.slaTarget || ticket.slaTier || 'Standard Enterprise SLA';
        }

        const descEl = document.getElementById('co-td-desc-box');
        if (descEl) descEl.textContent = ticket.description || 'No description provided.';

        // Render Resolution details
        renderResolutionDetails(ticket, timelineData, lifecycleOpts);

        // Render Lifecycle action buttons
        renderLifecycleActionButtons(lifecycleOpts);

        // Render Conversation Messages & Timeline Events
        renderTimelineAndMessages(timelineData?.events || [], messagesData || []);

        // Render Attachments (Module 37)
        await loadCustomerAttachments(reference);
    } catch (err) {
        console.error('Error fetching ticket details:', err);
        if (descBox) descBox.textContent = `Error loading ticket: ${err.message}`;
    }
}

function renderResolutionDetails(ticket, timelineData, lifecycleOpts) {
    const resBox = document.getElementById('co-td-resolution-box');
    const resText = document.getElementById('co-td-resolution-text');
    const resDate = document.getElementById('co-td-resolution-date');
    const resActions = document.getElementById('co-td-resolution-actions');

    const resolutionSummary = lifecycleOpts?.latestResolutionSummary || timelineData?.resolutionSummary || ticket?.resolutionSummary;
    const hasResolution = Boolean(resolutionSummary) || ticket?.hasResolution || timelineData?.hasResolution;

    if (resBox && hasResolution && resolutionSummary) {
        resBox.classList.remove('hidden');
        if (resText) resText.textContent = resolutionSummary;
        if (resDate) {
            const dateStr = ticket?.resolvedAt || ticket?.updatedAt;
            resDate.textContent = dateStr ? `Resolved ${formatTimeAgo(dateStr)}` : 'Resolved';
        }
        if (resActions) {
            if (lifecycleOpts?.canConfirmResolution) {
                resActions.classList.remove('hidden');
            } else {
                resActions.classList.add('hidden');
            }
        }
    } else if (resBox) {
        resBox.classList.add('hidden');
    }
}

function renderLifecycleActionButtons(lifecycleOpts) {
    const btnReopen = document.getElementById('co-btn-reopen-ticket');
    const btnFollowup = document.getElementById('co-btn-followup-ticket');
    const btnCancel = document.getElementById('co-btn-cancel-ticket');

    if (btnReopen) {
        if (lifecycleOpts?.canReopen) btnReopen.classList.remove('hidden');
        else btnReopen.classList.add('hidden');
    }
    if (btnFollowup) {
        if (lifecycleOpts?.canFollowUp) btnFollowup.classList.remove('hidden');
        else btnFollowup.classList.add('hidden');
    }
    if (btnCancel) {
        if (lifecycleOpts?.canCancel) btnCancel.classList.remove('hidden');
        else btnCancel.classList.add('hidden');
    }
}

function renderTimelineAndMessages(events, messages) {
    const timelineEl = document.getElementById('co-act-timeline');
    if (!timelineEl) return;

    const msgsList = Array.isArray(messages) ? messages : (messages?.messages || messages?.content || []);

    if (msgsList.length === 0 && events.length === 0) {
        timelineEl.innerHTML = `
            <div style="padding:20px; text-align:center; color:#64748B; font-size:12px;">
                No conversation history yet. Send a message below to reach your support team.
            </div>
        `;
        return;
    }

    // Render customer-visible messages
    const messageItems = msgsList.map(msg => {
        const isCustomer = msg.senderType === 'CUSTOMER' || msg.authorRole === 'CUSTOMER' || msg.authorRole === 'USER';
        const avatarColor = isCustomer ? 'blue' : 'green';
        const displayName = msg.senderName || msg.authorName || (isCustomer ? 'Company Representative' : 'Support Specialist');
        const avatarText = displayName.substring(0, 2).toUpperCase();
        const authorLabel = escapeHtml(displayName);
        const timeStr = formatTimeAgo(msg.createdAt);
        const content = escapeHtml(msg.content || '');

        return `
            <div class="co-act-item">
                <div class="co-avatar ${avatarColor}">${avatarText}</div>
                <div class="co-act-content">
                    <div class="co-act-top">
                        <span class="title" style="font-weight:600;">${authorLabel}</span>
                        <span class="time">${timeStr}</span>
                    </div>
                    <div class="co-act-comment-box" style="margin-top:4px; font-size:12px; line-height:1.5;">
                        ${content}
                    </div>
                </div>
            </div>
        `;
    });

    // Render timeline lifecycle events (protect from internal leaks)
    const eventItems = (events || []).map(evt => {
        const title = escapeHtml(evt.description || evt.title || evt.action || 'Ticket Updated');
        const timeStr = formatTimeAgo(evt.timestamp || evt.createdAt);
        return `
            <div class="co-act-item">
                <div class="co-avatar dark">SYS</div>
                <div class="co-act-content">
                    <div class="co-act-top">
                        <span class="title">${title}</span>
                        <span class="time">${timeStr}</span>
                    </div>
                </div>
            </div>
        `;
    });

    timelineEl.innerHTML = [...eventItems, ...messageItems].join('');
}

// ==================================================
// CUSTOMER ATTACHMENTS (MODULE 37)
// ==================================================
async function loadCustomerAttachments(reference) {
    const listEl = document.getElementById('co-attachments-list');
    const countEl = document.getElementById('co-attachments-count');
    if (!listEl) return;

    try {
        const attachments = await ticketsApi.getAttachments(reference);
        const publicAtts = (attachments || []).filter(a => a.visibility === 'PUBLIC' && a.status === 'AVAILABLE' && (a.scanStatus === 'CLEAN' || !a.scanStatus));

        if (countEl) countEl.textContent = publicAtts.length;

        if (publicAtts.length === 0) {
            listEl.innerHTML = '<div style="font-size:12px; color:#94A3B8; font-style:italic;">No files attached to this case.</div>';
            return;
        }

        listEl.innerHTML = publicAtts.map(att => {
            const safeName = escapeHtml(att.sanitizedFilename || att.originalFilename || 'attachment');
            const sizeStr = formatAttachmentSize(att.fileSize);
            return `
                <div style="display:flex; justify-content:space-between; align-items:center; background:#FFF; border:1px solid #E2E8F0; padding:6px 10px; border-radius:6px; font-size:12px;">
                    <div style="display:flex; align-items:center; gap:6px; overflow:hidden;">
                        <span>📎</span>
                        <span style="font-weight:500; color:#1E293B; text-overflow:ellipsis; overflow:hidden; white-space:nowrap;">${safeName}</span>
                        <span style="color:#64748B; font-size:11px;">(${sizeStr})</span>
                    </div>
                    <button type="button" class="co-btn-download-att" data-id="${escapeHtml(att.attachmentId)}" data-name="${safeName}" style="background:#0A66C2; color:#FFF; border:none; padding:3px 8px; border-radius:4px; font-size:11px; cursor:pointer; font-weight:500;">
                        Download
                    </button>
                </div>
            `;
        }).join('');

        listEl.querySelectorAll('.co-btn-download-att').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const attId = e.currentTarget.getAttribute('data-id');
                const filename = e.currentTarget.getAttribute('data-name');
                try {
                    btn.disabled = true;
                    btn.textContent = '...';
                    const blob = await ticketsApi.downloadAttachment(attId);
                    const url = window.URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.style.display = 'none';
                    a.href = url;
                    a.download = filename;
                    document.body.appendChild(a);
                    a.click();
                    window.URL.revokeObjectURL(url);
                    a.remove();
                } catch (err) {
                    alert(`Download failed: ${err.message || 'Access denied'}`);
                } finally {
                    btn.disabled = false;
                    btn.textContent = 'Download';
                }
            });
        });
    } catch (err) {
        console.warn('Failed to load attachments:', err);
        listEl.innerHTML = '<div style="font-size:12px; color:#DC2626;">Unable to load attachments.</div>';
    }
}

function formatAttachmentSize(bytes) {
    if (!bytes || bytes === 0) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

function setupAttachmentControls() {
    const addBtn = document.getElementById('co-btn-add-attachment');
    const input = document.getElementById('co-attachment-input');

    if (addBtn && input) {
        addBtn.addEventListener('click', () => {
            if (!state.selectedReference) {
                alert('Please select a support ticket first.');
                return;
            }
            input.click();
        });

        input.addEventListener('change', async () => {
            if (!input.files || input.files.length === 0) return;
            const file = input.files[0];

            if (file.size > 10 * 1024 * 1024) {
                alert('File size exceeds the 10MB maximum upload limit.');
                input.value = '';
                return;
            }

            const origHtml = addBtn.innerHTML;
            addBtn.disabled = true;
            addBtn.innerHTML = '<span>Uploading...</span>';

            try {
                await ticketsApi.uploadAttachment(state.selectedReference, file);
                input.value = '';
                await loadCustomerAttachments(state.selectedReference);
            } catch (err) {
                console.error('Attachment upload failed:', err);
                alert(`Upload failed: ${err.message || 'File rejected by server'}`);
            } finally {
                addBtn.disabled = false;
                addBtn.innerHTML = origHtml;
            }
        });
    }
}

// ==================================================
// LIFECYCLE CONTROLS & ACTION MODAL
// ==================================================
function setupLifecycleControls() {
    const modal = document.getElementById('co-lifecycle-modal');
    const closeBtn = document.getElementById('co-btn-close-lifecycle-modal');
    const cancelBtn = document.getElementById('co-btn-cancel-lifecycle');
    const form = document.getElementById('co-lifecycle-form');
    const errorAlert = document.getElementById('co-lifecycle-error-alert');

    const btnReopen = document.getElementById('co-btn-reopen-ticket');
    const btnFollowup = document.getElementById('co-btn-followup-ticket');
    const btnCancel = document.getElementById('co-btn-cancel-ticket');
    const btnConfirmYes = document.getElementById('co-btn-confirm-resolution');
    const btnConfirmNo = document.getElementById('co-btn-reject-resolution');

    const openActionModal = (actionType) => {
        state.activeLifecycleAction = actionType;
        if (!modal) return;

        // Reset all action container sections
        document.getElementById('co-lc-reopen-fields')?.classList.add('hidden');
        document.getElementById('co-lc-followup-fields')?.classList.add('hidden');
        document.getElementById('co-lc-cancel-fields')?.classList.add('hidden');
        document.getElementById('co-lc-confirm-fields')?.classList.add('hidden');
        if (errorAlert) errorAlert.classList.add('hidden');

        const titleEl = document.getElementById('co-lc-modal-title');
        const subEl = document.getElementById('co-lc-modal-subtitle');
        const submitLabel = document.getElementById('co-lc-submit-label');

        switch (actionType) {
            case 'REOPEN':
                if (titleEl) titleEl.textContent = 'Reopen Support Ticket';
                if (subEl) subEl.textContent = 'Provide an explanation for reopening this resolved ticket.';
                if (submitLabel) submitLabel.textContent = 'Reopen Ticket';
                document.getElementById('co-lc-reopen-fields')?.classList.remove('hidden');
                document.getElementById('co-reopen-reason')?.focus();
                break;
            case 'FOLLOW_UP':
                if (titleEl) titleEl.textContent = 'Submit Follow-Up Inquiry';
                if (subEl) subEl.textContent = 'Request status updates or supply additional details for active investigation.';
                if (submitLabel) submitLabel.textContent = 'Submit Follow-Up';
                document.getElementById('co-lc-followup-fields')?.classList.remove('hidden');
                document.getElementById('co-followup-message')?.focus();
                break;
            case 'CANCEL':
                if (titleEl) titleEl.textContent = 'Cancel Support Request';
                if (subEl) subEl.textContent = 'Please confirm cancellation of this ticket.';
                if (submitLabel) submitLabel.textContent = 'Confirm Cancellation';
                document.getElementById('co-lc-cancel-fields')?.classList.remove('hidden');
                document.getElementById('co-cancel-reason')?.focus();
                break;
            case 'REJECT_RESOLUTION':
                if (titleEl) titleEl.textContent = 'Report Unresolved Issue';
                if (subEl) subEl.textContent = 'Explain why the proposed solution did not resolve the problem.';
                if (submitLabel) submitLabel.textContent = 'Submit Notice';
                document.getElementById('co-lc-confirm-fields')?.classList.remove('hidden');
                document.getElementById('co-confirm-notes')?.focus();
                break;
        }

        modal.classList.remove('hidden');
    };

    const closeActionModal = () => {
        if (modal) modal.classList.add('hidden');
        if (form) form.reset();
        if (errorAlert) errorAlert.classList.add('hidden');
        state.activeLifecycleAction = null;
    };

    if (btnReopen) btnReopen.addEventListener('click', () => openActionModal('REOPEN'));
    if (btnFollowup) btnFollowup.addEventListener('click', () => openActionModal('FOLLOW_UP'));
    if (btnCancel) btnCancel.addEventListener('click', () => openActionModal('CANCEL'));
    if (closeBtn) closeBtn.addEventListener('click', closeActionModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeActionModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeActionModal();
        });
    }

    // Direct Confirmation Handler (Yes, Confirm Resolved)
    if (btnConfirmYes) {
        btnConfirmYes.addEventListener('click', async () => {
            if (!state.selectedReference) return;
            const originalText = btnConfirmYes.textContent;
            btnConfirmYes.disabled = true;
            btnConfirmYes.textContent = 'Confirming...';

            try {
                const idempotencyKey = 'co-res-' + Date.now() + '-' + Math.random().toString(36).substring(2, 7);
                await ticketsApi.confirmResolution(state.selectedReference, {
                    outcome: 'CONFIRMED_RESOLVED',
                    explanation: 'Confirmed resolved by company owner via portal',
                    idempotencyKey
                });
                alert('Resolution confirmed. Thank you for your feedback.');
                await Promise.all([loadTickets(), loadSummaryMetrics()]);
                await selectTicket(state.selectedReference);
            } catch (err) {
                console.error('Failed to confirm resolution:', err);
                alert(`Failed to confirm resolution: ${err.message || 'Server error'}`);
            } finally {
                btnConfirmYes.disabled = false;
                btnConfirmYes.textContent = originalText;
            }
        });
    }

    // Issue Persists Handler (No, Issue Persists)
    if (btnConfirmNo) {
        btnConfirmNo.addEventListener('click', () => openActionModal('REJECT_RESOLUTION'));
    }

    // Form Submit Handler for Reopen, Cancel, Follow-up, Reject Resolution
    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!state.selectedReference || !state.activeLifecycleAction) return;

            const submitBtn = document.getElementById('co-btn-submit-lifecycle');
            const origHtml = submitBtn ? submitBtn.innerHTML : '';
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<span>Processing...</span>';
            }

            try {
                const idempotencyKey = 'co-lc-' + Date.now() + '-' + Math.random().toString(36).substring(2, 7);
                const version = state.lifecycleOpts?.currentVersion || state.selectedTicket?.version;

                if (state.activeLifecycleAction === 'REOPEN') {
                    const reason = (document.getElementById('co-reopen-reason')?.value || '').trim();
                    if (reason.length < 5) throw new Error('Reopen reason must be at least 5 characters long.');
                    await ticketsApi.reopenTicket(state.selectedReference, {
                        reason,
                        expectedVersion: version,
                        idempotencyKey
                    });
                } else if (state.activeLifecycleAction === 'FOLLOW_UP') {
                    const message = (document.getElementById('co-followup-message')?.value || '').trim();
                    if (message.length < 5) throw new Error('Follow-up message must be at least 5 characters long.');
                    await ticketsApi.submitFollowUp(state.selectedReference, {
                        message,
                        idempotencyKey
                    });
                } else if (state.activeLifecycleAction === 'CANCEL') {
                    const reason = (document.getElementById('co-cancel-reason')?.value || '').trim();
                    if (reason.length < 5) throw new Error('Cancellation reason must be at least 5 characters long.');
                    await ticketsApi.cancelTicket(state.selectedReference, {
                        reason,
                        expectedVersion: version,
                        idempotencyKey
                    });
                } else if (state.activeLifecycleAction === 'REJECT_RESOLUTION') {
                    const explanation = (document.getElementById('co-confirm-notes')?.value || '').trim();
                    await ticketsApi.confirmResolution(state.selectedReference, {
                        outcome: 'NOT_RESOLVED',
                        explanation: explanation || 'Customer reported issue is not resolved',
                        idempotencyKey
                    });
                }

                closeActionModal();
                await Promise.all([loadTickets(), loadSummaryMetrics()]);
                await selectTicket(state.selectedReference);
            } catch (err) {
                console.error('Lifecycle action error:', err);
                if (errorAlert) {
                    errorAlert.textContent = err.message || 'Operation failed. Please verify ticket status and try again.';
                    errorAlert.classList.remove('hidden');
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = origHtml;
                }
            }
        });
    }
}

// ==================================================
// REPLY SUBMISSION (CUSTOMER-TO-SUPPORT)
// ==================================================
function setupReplySender() {
    const sendBtn = document.getElementById('co-btn-send-reply');
    const input = document.getElementById('co-reply-input');

    const handleSend = async () => {
        if (!state.selectedReference) {
            alert('Please select a support ticket before sending a message.');
            return;
        }

        const content = (input?.value || '').trim();
        if (!content) return;

        const originalText = sendBtn ? sendBtn.innerHTML : '';
        if (sendBtn) {
            sendBtn.disabled = true;
            sendBtn.innerHTML = '<span>Sending...</span>';
        }

        try {
            const idempotencyKey = 'cotck-msg-' + Date.now() + '-' + Math.random().toString(36).substring(2, 7);
            await ticketsApi.postMessage(state.selectedReference, content, idempotencyKey);
            if (input) input.value = '';
            // Refresh conversation messages
            await selectTicket(state.selectedReference);
        } catch (err) {
            console.error('Failed to post reply:', err);
            alert(`Failed to send message: ${err.message || 'Network error'}`);
        } finally {
            if (sendBtn) {
                sendBtn.disabled = false;
                sendBtn.innerHTML = originalText;
            }
        }
    };

    if (sendBtn) sendBtn.addEventListener('click', handleSend);
    if (input) {
        input.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                handleSend();
            }
        });
    }
}

// ==================================================
// STATUS TABS & TOOLBAR EVENT LISTENERS
// ==================================================
function setupStatusTabs() {
    const tabs = document.querySelectorAll('#co-ticket-tabs .co-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const tabKey = tab.getAttribute('data-tab');
            switch (tabKey) {
                case 'open':
                    state.statusFilter = 'OPEN';
                    break;
                case 'waiting':
                    state.statusFilter = 'WAITING_FOR_CUSTOMER';
                    break;
                case 'resolved':
                    state.statusFilter = 'RESOLVED';
                    break;
                case 'closed':
                    state.statusFilter = 'CLOSED';
                    break;
                default:
                    state.statusFilter = '';
            }

            const statusSelect = document.getElementById('co-filter-status');
            if (statusSelect) statusSelect.value = state.statusFilter;

            state.currentPage = 0;
            loadTickets();
        });
    });
}

function setupEventListeners() {
    // Search input (debounced)
    const searchInput = document.getElementById('co-ticket-search');
    let debounceTimer;
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                state.searchQuery = searchInput.value.trim();
                state.currentPage = 0;
                loadTickets();
            }, 300);
        });
    }

    // Dropdown filters
    const catFilter = document.getElementById('co-filter-category');
    if (catFilter) {
        catFilter.addEventListener('change', () => {
            state.categoryFilter = catFilter.value.trim();
            state.currentPage = 0;
            loadTickets();
        });
    }

    const prioFilter = document.getElementById('co-filter-priority');
    if (prioFilter) {
        prioFilter.addEventListener('change', () => {
            state.priorityFilter = prioFilter.value.trim();
            state.currentPage = 0;
            loadTickets();
        });
    }

    const statusFilter = document.getElementById('co-filter-status');
    if (statusFilter) {
        statusFilter.addEventListener('change', () => {
            state.statusFilter = statusFilter.value.trim();
            // Sync status tabs
            const tabs = document.querySelectorAll('#co-ticket-tabs .co-tab-btn');
            tabs.forEach(t => {
                const tabKey = t.getAttribute('data-tab');
                if ((tabKey === 'all' && !state.statusFilter) ||
                    (tabKey === 'open' && state.statusFilter === 'OPEN') ||
                    (tabKey === 'waiting' && state.statusFilter === 'WAITING_FOR_CUSTOMER') ||
                    (tabKey === 'resolved' && state.statusFilter === 'RESOLVED') ||
                    (tabKey === 'closed' && state.statusFilter === 'CLOSED')) {
                    t.classList.add('active');
                } else {
                    t.classList.remove('active');
                }
            });
            state.currentPage = 0;
            loadTickets();
        });
    }

    // Sort Dropdown Filter
    const sortFilter = document.getElementById('co-filter-sort');
    if (sortFilter) {
        sortFilter.addEventListener('change', () => {
            const [field, dir] = (sortFilter.value || 'updatedAt:DESC').split(':');
            state.sortField = field || 'updatedAt';
            state.sortDirection = dir || 'DESC';
            state.currentPage = 0;
            loadTickets();
        });
    }

    // Close panel button
    const closeBtn = document.getElementById('co-btn-close-ticket-panel');
    if (closeBtn) {
        closeBtn.addEventListener('click', () => {
            const panel = document.getElementById('co-ticket-details-panel');
            if (panel) panel.classList.add('hidden');
            document.querySelectorAll('.co-ticket-row').forEach(r => r.classList.remove('active'));
            state.selectedReference = null;
        });
    }

    // Pagination buttons
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');
    const sizeSelect = document.getElementById('co-pag-select');

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (state.currentPage > 0) {
                state.currentPage--;
                loadTickets();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (state.currentPage < state.totalPages - 1) {
                state.currentPage++;
                loadTickets();
            }
        });
    }

    if (sizeSelect) {
        sizeSelect.addEventListener('change', () => {
            state.pageSize = parseInt(sizeSelect.value, 10) || 10;
            state.currentPage = 0;
            loadTickets();
        });
    }
}

// ==================================================
// CREATE TICKET MODAL HANDLERS
// ==================================================
function setupCreateModal() {
    const modal = document.getElementById('co-create-ticket-modal');
    const openBtn = document.getElementById('co-btn-create-ticket');
    const closeBtn = document.getElementById('co-btn-close-create-modal');
    const cancelBtn = document.getElementById('co-btn-cancel-create');
    const form = document.getElementById('co-create-ticket-form');
    const errorAlert = document.getElementById('co-create-error-alert');

    const openModal = () => {
        if (modal) modal.classList.remove('hidden');
        if (errorAlert) errorAlert.classList.add('hidden');
        document.getElementById('co-ticket-subject')?.focus();
    };

    const closeModal = () => {
        if (modal) modal.classList.add('hidden');
        if (form) form.reset();
        if (errorAlert) errorAlert.classList.add('hidden');
    };

    if (openBtn) openBtn.addEventListener('click', openModal);
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();

            const subject = (document.getElementById('co-ticket-subject')?.value || '').trim();
            const category = document.getElementById('co-ticket-category')?.value || 'Technical Support';
            const urgency = document.getElementById('co-ticket-urgency')?.value || 'MEDIUM';
            const description = (document.getElementById('co-ticket-description')?.value || '').trim();

            if (subject.length < 3) {
                showModalError('Subject must be at least 3 characters long.');
                return;
            }
            if (description.length < 10) {
                showModalError('Description must be at least 10 characters long.');
                return;
            }

            const submitBtn = document.getElementById('co-btn-submit-ticket');
            const origHtml = submitBtn ? submitBtn.innerHTML : '';
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<span>Submitting Ticket...</span>';
            }

            try {
                const payload = {
                    subject,
                    description,
                    companyId: state.companyId,
                    customerReportedUrgency: urgency,
                    customerReportedImpact: 'SINGLE_COMPANY',
                    channel: 'IN_APP',
                    idempotencyKey: 'cotck-' + Date.now() + '-' + Math.random().toString(36).substring(2, 8)
                };

                const result = await ticketsApi.createTicket(payload);
                closeModal();
                await Promise.all([loadTickets(), loadSummaryMetrics()]);

                const ref = result?.publicReference || result?.reference || 'Request';
                alert(`Support ticket ${ref} submitted successfully. Support specialists have been notified.`);
            } catch (err) {
                console.error('Failed to create ticket:', err);
                showModalError(err.message || 'Failed to submit support request. Please check inputs and retry.');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = origHtml;
                }
            }
        });
    }

    function showModalError(msg) {
        if (errorAlert) {
            errorAlert.textContent = msg;
            errorAlert.classList.remove('hidden');
        }
    }
}

// ==================================================
// UI HELPERS & FORMATTERS
// ==================================================
function updatePaginationDisplay() {
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');
    const infoEl = document.querySelector('.co-pag-info');

    if (prevBtn) {
        if (state.currentPage === 0) prevBtn.classList.add('disabled');
        else prevBtn.classList.remove('disabled');
    }

    if (nextBtn) {
        if (state.currentPage >= state.totalPages - 1) nextBtn.classList.add('disabled');
        else nextBtn.classList.remove('disabled');
    }

    if (infoEl) {
        const start = state.totalElements === 0 ? 0 : state.currentPage * state.pageSize + 1;
        const end = Math.min((state.currentPage + 1) * state.pageSize, state.totalElements);
        infoEl.innerHTML = `Showing <span class="co-pag-highlight">${start}–${end}</span> of <span class="co-pag-highlight">${state.totalElements}</span> tickets`;
    }
}

function getPriorityBadgeClass(priority) {
    switch (String(priority).toUpperCase()) {
        case 'CRITICAL':
        case 'URGENT':
        case 'HIGH':
            return 'red';
        case 'MEDIUM':
            return 'yellow';
        default:
            return 'gray';
    }
}

function getStatusPillClass(status) {
    switch (String(status).toUpperCase()) {
        case 'RESOLVED':
            return 'green';
        case 'IN_PROGRESS':
            return 'blue';
        case 'WAITING_FOR_CUSTOMER':
        case 'WAITING_ON_CUSTOMER':
            return 'yellow';
        case 'CLOSED':
            return 'dark';
        default:
            return 'gray';
    }
}

function formatStatusLabel(status) {
    switch (String(status).toUpperCase()) {
        case 'WAITING_FOR_CUSTOMER':
        case 'WAITING_ON_CUSTOMER':
            return '● Action Required';
        case 'IN_PROGRESS':
            return '● In Progress';
        case 'RESOLVED':
            return '✓ Resolved';
        case 'CLOSED':
            return 'Closed';
        default:
            return 'Open';
    }
}

function formatTimeAgo(timestamp) {
    if (!timestamp) return 'Recently';
    const diffMs = Date.now() - new Date(timestamp).getTime();
    const diffMins = Math.floor(diffMs / (1000 * 60));
    if (diffMins < 1) return 'Just now';
    if (diffMins < 60) return `${diffMins}m ago`;
    const diffHours = Math.floor(diffMins / 60);
    if (diffHours < 24) return `${diffHours}h ago`;
    const diffDays = Math.floor(diffHours / 24);
    if (diffDays < 30) return `${diffDays}d ago`;
    return new Date(timestamp).toLocaleDateString();
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
