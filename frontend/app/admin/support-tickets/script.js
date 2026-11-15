// Support Ticket Service & Classification Client Logic (Modules 21, 22 & 23)

import {
    fetchTicketSummary,
    createTicket,
    fetchTicketByReference,
    fetchRequesterTickets,
    fetchAgentTickets,
    fetchTicketAudits,
    fetchClassificationSummary,
    fetchActiveCategories,
    fetchSubcategoriesByCategory,
    fetchActiveTags,
    fetchApplicableCustomFields,
    fetchAllCategoriesAdmin,
    fetchPrioritySummary,
    fetchClassificationOptions,
    fetchPriorities,
    fetchSeverities,
    fetchUrgencies,
    fetchImpacts,
    recommendPriority,
    updateTicketClassification,
    fetchLifecycleSummary,
    fetchStatusDefinitions,
    fetchAllowedTransitions,
    fetchAvailableTransitions,
    transitionTicketStatus,
    fetchHistorySummary,
    fetchTicketHistory,
    fetchTicketResolution,
    fetchTicketResolutionHistory,
    submitTicketResolution,
    loadHistoryResolutionCatalog,
    fetchAgentInbox,
    fetchAgentInboxCounts,
    fetchAgentTicketDetail,
    fetchAgentTicketHistory,
    loadAgentWorkspaceCatalog,
    fetchQueues,
    fetchRoutingRules,
    manualRerouteTicket,
    fetchTicketRoutingHistory,
    fetchCurrentAssignment,
    assignTicketAgent,
    unassignTicketAgent,
    transferTicketAgent,
    fetchOwnershipHistory,
    fetchEligibleAgents,
    fetchInternalNotes,
    fetchInternalNotesSummary,
    createInternalNote,
    replyToInternalNote,
    fetchMyAvailability,
    updateMyAvailability,
    fetchTeamAvailability,
    updateAgentAvailability,
    updateAgentCapacity,
    fetchAvailableSkills,
    fetchMySkills,
    addMySkill,
    fetchAgentSkills,
    verifyAgentSkill,
    removeAgentSkill,
    fetchMyWorkload,
    fetchTeamWorkload,
    fetchAssignmentRecommendations,
    fetchTicketConversation,
    fetchTicketMessages,
    postTicketMessage,
    editTicketMessage,
    fetchTicketAttachments,
    fetchTicketAttachmentSummary,
    uploadTicketAttachment,
    downloadAttachmentBlob,
    deleteTicketAttachment,
    rescanTicketAttachment,
    fetchSavedReplies,
    fetchSavedReplyById,
    createSavedReply,
    updateSavedReply,
    archiveSavedReply,
    restoreSavedReply,
    previewSavedReply,
    toggleSavedReplyFavorite,
    recordSavedReplyUsage,
    fetchAttachmentEvidence,
    fetchTicketAttachmentsEvidence,
    fetchAttachmentIntegrity,
    verifyAttachmentIntegrityOnDemand,
    fetchAttachmentRetentionDetails,
    applyAttachmentRetentionHold,
    removeAttachmentRetentionHold,
    fetchRetentionPolicies,
    createRetentionPolicy,
    updateRetentionPolicy,
    evaluateRetentionExpiry,
    fetchSupportTeamsSummary,
    fetchSupportTeams,
    fetchSupportTeamById,
    createSupportTeam,
    updateSupportTeam,
    updateSupportTeamStatus,
    fetchSupportTeamMembers,
    addSupportTeamMember,
    updateSupportTeamMemberStatus,
    fetchSupportTeamAuditHistory
} from './api.js';

let isInitialized = false;
let currentCustomFields = [];
let selectedTags = new Set();
let activeEditingReference = null;

// Module 31 Agent Workspace State
let agentCurrentPage = 0;
let agentPageSize = 10;
let agentTotalElements = 0;
let agentCurrentView = 'ALL';

export async function initSupportTickets() {
    if (isInitialized) return;
    isInitialized = true;

    setupTabs();
    setupCreateForm();
    setupCategoryHierarchy();
    setupAgentWorkspace();
    setupPriorityClassification();
    setupTransitionModal();
    setupHistoryTimeline();
    setupResolutionModal();
    setupQueueAndRoutingEvents();
    setupAssignmentAndTransferEvents();
    setupInternalNotesEvents();
    setupWorkloadAndAvailability();
    setupConversationEvents();
    setupAttachmentEvents();
    setupSavedRepliesEvents();
    setupEvidenceRetentionEvents();
    setupSupportTeamsEvents();

    await loadSummary();
    await loadCategoriesForForm();
    await loadTagsForForm();
    await loadMyTickets();
    await loadAgentTickets();
    await loadClassificationAdmin();
    await loadPriorityPolicyAdmin();
    await loadLifecycleAdmin();
    await loadHistoryAdmin();
    await loadSupportQueuesTab();
    await loadTeamWorkloadAndSkills();
    await loadSupportTeamsTab();
    await loadAuditLedger();
}

function setupTabs() {
    const tabBtns = document.querySelectorAll('.ticket-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.ticket-tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = `tab-${btn.dataset.tab}`;
            const targetContent = document.getElementById(targetId);
            if (targetContent) targetContent.classList.add('active');

            if (btn.dataset.tab === 'my-tickets') loadMyTickets();
            if (btn.dataset.tab === 'agent-console') loadAgentTickets();
            if (btn.dataset.tab === 'classification') loadClassificationAdmin();
            if (btn.dataset.tab === 'priority-policy') loadPriorityPolicyAdmin();
            if (btn.dataset.tab === 'lifecycle-machine') loadLifecycleAdmin();
            if (btn.dataset.tab === 'activity-timeline') loadTimelineForCurrentRef();
            if (btn.dataset.tab === 'queues-routing') loadSupportQueuesTab();
            if (btn.dataset.tab === 'saved-replies') loadSavedRepliesTable();
            if (btn.dataset.tab === 'audit-ledger') loadAuditLedger();
        });
    });
}

function setupCategoryHierarchy() {
    const catSelect = document.getElementById('input-ticket-category');
    const subSelect = document.getElementById('input-ticket-subcategory');
    if (!catSelect || !subSelect) return;

    catSelect.addEventListener('change', async () => {
        const catId = catSelect.value;
        subSelect.innerHTML = '<option value="">-- Select Subcategory --</option>';

        if (!catId) {
            subSelect.disabled = true;
            renderCustomFields([]);
            return;
        }

        subSelect.disabled = false;
        try {
            const subs = await fetchSubcategoriesByCategory(catId);
            subs.forEach(s => {
                const opt = document.createElement('option');
                opt.value = s.id;
                opt.textContent = s.name;
                subSelect.appendChild(opt);
            });
        } catch (e) {
            console.error('Failed to load subcategories:', e);
        }

        await updateCustomFields(catId, null);
    });

    subSelect.addEventListener('change', async () => {
        const catId = catSelect.value;
        const subId = subSelect.value;
        await updateCustomFields(catId, subId);
    });
}

async function updateCustomFields(categoryId, subcategoryId) {
    try {
        const fields = await fetchApplicableCustomFields(categoryId, subcategoryId, 'CUSTOMER');
        currentCustomFields = fields;
        renderCustomFields(fields);
    } catch (e) {
        console.error('Failed to load custom fields:', e);
        renderCustomFields([]);
    }
}

function renderCustomFields(fields) {
    const wrapper = document.getElementById('wrapper-custom-fields');
    const container = document.getElementById('container-custom-fields');
    if (!wrapper || !container) return;

    if (!fields || fields.length === 0) {
        wrapper.style.display = 'none';
        container.innerHTML = '';
        return;
    }

    wrapper.style.display = 'block';
    container.innerHTML = fields.map(f => {
        const requiredAttr = f.isRequired ? 'required' : '';
        const requiredStar = f.isRequired ? '<span style="color: #ef4444;">*</span>' : '';
        const help = f.helpText ? `<div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">${escapeHtml(f.helpText)}</div>` : '';

        let inputHtml = '';
        switch (f.fieldType) {
            case 'TEXT':
                inputHtml = `<input type="text" id="cf-${f.fieldKey}" name="${f.fieldKey}" placeholder="${escapeHtml(f.label)}" ${requiredAttr}>`;
                break;
            case 'LONG_TEXT':
                inputHtml = `<textarea id="cf-${f.fieldKey}" name="${f.fieldKey}" rows="2" placeholder="${escapeHtml(f.label)}" ${requiredAttr}></textarea>`;
                break;
            case 'NUMBER':
                const min = f.minValue != null ? `min="${f.minValue}"` : '';
                const max = f.maxValue != null ? `max="${f.maxValue}"` : '';
                inputHtml = `<input type="number" step="any" id="cf-${f.fieldKey}" name="${f.fieldKey}" ${min} ${max} ${requiredAttr}>`;
                break;
            case 'BOOLEAN':
                inputHtml = `
                    <select id="cf-${f.fieldKey}" name="${f.fieldKey}" ${requiredAttr}>
                        <option value="false">No / False</option>
                        <option value="true">Yes / True</option>
                    </select>`;
                break;
            case 'DATE':
                inputHtml = `<input type="date" id="cf-${f.fieldKey}" name="${f.fieldKey}" ${requiredAttr}>`;
                break;
            case 'SINGLE_SELECT':
                const options = (f.options || []).map(opt =>
                    `<option value="${escapeHtml(opt.id)}">${escapeHtml(opt.label)}</option>`
                ).join('');
                inputHtml = `
                    <select id="cf-${f.fieldKey}" name="${f.fieldKey}" ${requiredAttr}>
                        <option value="">-- Select Option --</option>
                        ${options}
                    </select>`;
                break;
            default:
                inputHtml = `<input type="text" id="cf-${f.fieldKey}" name="${f.fieldKey}" ${requiredAttr}>`;
        }

        return `
            <div class="ticket-form-group">
                <label for="cf-${f.fieldKey}">${escapeHtml(f.label)} ${requiredStar}</label>
                ${inputHtml}
                ${help}
            </div>
        `;
    }).join('');
}

async function loadCategoriesForForm() {
    const select = document.getElementById('input-ticket-category');
    if (!select) return;

    try {
        const categories = await fetchActiveCategories();
        select.innerHTML = '<option value="">-- Select Category --</option>';
        categories.forEach(c => {
            const opt = document.createElement('option');
            opt.value = c.id;
            opt.textContent = `${c.name} (${c.subcategoriesCount || 0} subcategories)`;
            select.appendChild(opt);
        });
    } catch (e) {
        console.error('Failed to load categories for form:', e);
    }
}

async function loadTagsForForm() {
    const container = document.getElementById('container-ticket-tags');
    if (!container) return;

    try {
        const tags = await fetchActiveTags();
        container.innerHTML = tags.map(t => `
            <button type="button" class="ticket-tag-chip" data-tag="${escapeHtml(t.tagKey)}" style="background: #1e293b; border: 1px solid #334155; color: #cbd5e1; padding: 4px 10px; border-radius: 9999px; font-size: 12px; cursor: pointer;">
                # ${escapeHtml(t.name)}
            </button>
        `).join('');

        container.querySelectorAll('.ticket-tag-chip').forEach(btn => {
            btn.addEventListener('click', () => {
                const tagKey = btn.dataset.tag;
                if (selectedTags.has(tagKey)) {
                    selectedTags.delete(tagKey);
                    btn.style.background = '#1e293b';
                    btn.style.borderColor = '#334155';
                    btn.style.color = '#cbd5e1';
                } else {
                    selectedTags.add(tagKey);
                    btn.style.background = 'rgba(56, 189, 248, 0.2)';
                    btn.style.borderColor = '#38bdf8';
                    btn.style.color = '#38bdf8';
                }
            });
        });
    } catch (e) {
        container.innerHTML = '<span style="color: #64748b; font-size: 12px;">Tags unavailable</span>';
    }
}

function setupCreateForm() {
    const form = document.getElementById('form-create-ticket');
    if (!form) return;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        clearAlerts();

        const submitBtn = document.getElementById('btn-submit-ticket');
        const originalText = submitBtn.innerHTML;
        submitBtn.disabled = true;
        submitBtn.innerHTML = 'Generating Unique Reference...';

        try {
            const subject = document.getElementById('input-ticket-subject').value.trim();
            const description = document.getElementById('input-ticket-description').value.trim();
            const priority = document.getElementById('input-ticket-priority').value;
            const companyId = document.getElementById('input-ticket-company').value.trim();
            const categoryVal = document.getElementById('input-ticket-category').value;
            const subcategoryVal = document.getElementById('input-ticket-subcategory').value;

            // Collect custom field values
            const customFields = {};
            currentCustomFields.forEach(f => {
                const el = document.getElementById(`cf-${f.fieldKey}`);
                if (el && el.value !== '') {
                    if (f.fieldType === 'NUMBER') {
                        customFields[f.fieldKey] = Number(el.value);
                    } else if (f.fieldType === 'BOOLEAN') {
                        customFields[f.fieldKey] = el.value === 'true';
                    } else {
                        customFields[f.fieldKey] = el.value;
                    }
                }
            });

            const payload = {
                subject,
                description,
                priority,
                companyId: companyId || null,
                channel: 'WEB_PORTAL',
                categoryId: categoryVal ? Number(categoryVal) : null,
                subcategoryId: subcategoryVal ? Number(subcategoryVal) : null,
                tags: Array.from(selectedTags),
                customFields: Object.keys(customFields).length > 0 ? customFields : null,
                customerReportedUrgency: document.getElementById('input-customer-urgency') ? document.getElementById('input-customer-urgency').value : null,
                customerReportedImpact: document.getElementById('input-customer-impact') ? document.getElementById('input-customer-impact').value : null
            };

            const created = await createTicket(payload);
            showAlert('success', `Ticket submitted successfully! Assigned reference: <strong>${created.publicReference}</strong>`);
            form.reset();
            selectedTags.clear();
            document.querySelectorAll('.ticket-tag-chip').forEach(btn => {
                btn.style.background = '#1e293b';
                btn.style.borderColor = '#334155';
                btn.style.color = '#cbd5e1';
            });
            renderCustomFields([]);

            // Refresh dashboards
            await loadSummary();
            await loadMyTickets();
            await loadAgentTickets();
            await loadAuditLedger();
        } catch (err) {
            showAlert('error', `Failed to submit ticket: ${err.message}`);
        } finally {
            submitBtn.disabled = false;
            submitBtn.innerHTML = originalText;
        }
    });
}

function setupAgentFilters() {
    const filterBtn = document.getElementById('btn-agent-filter');
    if (!filterBtn) return;

    filterBtn.addEventListener('click', () => {
        const status = document.getElementById('filter-agent-status').value;
        const companyId = document.getElementById('filter-agent-company').value.trim();
        loadAgentTickets(status, companyId);
    });
}

async function loadSummary() {
    try {
        const summary = await fetchTicketSummary();
        const totalEl = document.getElementById('kpi-total-tickets');
        const openEl = document.getElementById('kpi-open-tickets');
        const resolvedEl = document.getElementById('kpi-resolved-tickets');
        const retryEl = document.getElementById('kpi-collision-retries');

        if (totalEl) totalEl.textContent = summary.totalTickets ?? 0;
        if (openEl) openEl.textContent = summary.openTickets ?? 0;
        if (resolvedEl) resolvedEl.textContent = summary.resolvedTickets ?? 0;
        if (retryEl) retryEl.textContent = summary.referenceCollisionCount ?? 0;

        const prioritySummary = await fetchPrioritySummary();
        const prioSevEl = document.getElementById('kpi-priorities-severities');
        const urgImpEl = document.getElementById('kpi-urgencies-impacts');
        if (prioSevEl) prioSevEl.textContent = `${prioritySummary.totalPriorities ?? 5} / ${prioritySummary.totalSeverities ?? 4}`;
        if (urgImpEl) urgImpEl.textContent = `${prioritySummary.totalUrgencies ?? 4} / ${prioritySummary.totalImpacts ?? 5}`;

        const lifecycleSummary = await fetchLifecycleSummary();
        const lifecycleKpi = document.getElementById('kpi-lifecycle-statuses');
        if (lifecycleKpi) {
            lifecycleKpi.textContent = `${lifecycleSummary.totalStatuses ?? 6} / ${lifecycleSummary.totalTransitions ?? 14}`;
        }

        const historySummary = await fetchHistorySummary();
        const historyKpi = document.getElementById('kpi-history-resolutions');
        if (historyKpi) {
            historyKpi.textContent = `${historySummary.activeActivityTypes ?? 12} / ${historySummary.totalResolutions ?? 6}`;
        }
    } catch (e) {
        console.error('Failed to load ticket summary:', e);
    }
}

async function loadMyTickets() {
    const tbody = document.getElementById('tbody-my-tickets');
    if (!tbody) return;

    try {
        const response = await fetchRequesterTickets();
        const items = response.items || [];
        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">No tickets submitted by your account yet.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(ticket => `
            <tr>
                <td><span class="ref-code">${escapeHtml(ticket.publicReference)}</span></td>
                <td><strong>${escapeHtml(ticket.subject)}</strong></td>
                <td>
                    <div>${escapeHtml(ticket.categoryName || 'Uncategorized')}</div>
                    ${ticket.subcategoryName ? `<div style="font-size: 11px; color: #94a3b8;">↳ ${escapeHtml(ticket.subcategoryName)}</div>` : ''}
                </td>
                <td>
                    ${(ticket.tags || []).map(t => `<span style="font-size: 10px; background: rgba(56, 189, 248, 0.15); color: #38bdf8; padding: 2px 6px; border-radius: 4px; margin-right: 4px;">#${escapeHtml(t)}</span>`).join('') || '<span style="color:#64748b;">-</span>'}
                </td>
                <td><span class="status-badge ${getStatusClass(ticket.status)}">${escapeHtml(ticket.status || 'OPEN')}</span></td>
                <td>${ticket.companyId ? `<span style="color: #38bdf8;">${escapeHtml(ticket.companyId)}</span>` : '<span style="color: #94a3b8;">Personal</span>'}</td>
                <td>${formatDate(ticket.createdAt)}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" class="ticket-empty" style="color: #f87171;">Failed to load tickets: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadAgentTickets() {
    const tbody = document.getElementById('tbody-agent-tickets');
    if (!tbody) return;

    // Load counts cards
    loadAgentCounts();

    const query = document.getElementById('filter-agent-query') ? document.getElementById('filter-agent-query').value.trim() : '';
    let status = document.getElementById('filter-agent-status') ? document.getElementById('filter-agent-status').value : '';
    if (!status && agentCurrentView && agentCurrentView !== 'ALL') {
        status = agentCurrentView;
    }
    const priority = document.getElementById('filter-agent-priority') ? document.getElementById('filter-agent-priority').value : '';
    const severity = document.getElementById('filter-agent-severity') ? document.getElementById('filter-agent-severity').value : '';
    const queueId = document.getElementById('filter-agent-queue') ? document.getElementById('filter-agent-queue').value : '';
    const companyId = document.getElementById('filter-agent-company') ? document.getElementById('filter-agent-company').value.trim() : '';
    const sortBy = document.getElementById('filter-agent-sort-by') ? document.getElementById('filter-agent-sort-by').value : 'updatedAt';
    const sortDirection = document.getElementById('filter-agent-sort-dir') ? document.getElementById('filter-agent-sort-dir').value : 'desc';

    try {
        const response = await fetchAgentInbox({
            query: query || null,
            status: status || null,
            priority: priority || null,
            severity: severity || null,
            queueId: queueId || null,
            companyId: companyId || null,
            page: agentCurrentPage,
            size: agentPageSize,
            sortBy,
            sortDirection
        });

        const items = response.items || response.content || [];
        agentTotalElements = response.totalElements !== undefined ? response.totalElements : items.length;
        const totalPages = response.totalPages || Math.ceil(agentTotalElements / agentPageSize) || 1;

        updateAgentPaginationControls(totalPages);

        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="11" class="ticket-empty">No tickets match current agent inbox criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(ticket => {
            const prioColor = getPriorityColor(ticket.priority);
            const sevColor = getSeverityColor(ticket.severity);
            const queueBadge = ticket.assignedQueueName || ticket.assignedQueueId || 'General Intake';
            return `
            <tr>
                <td><span class="ref-code">${escapeHtml(ticket.publicReference)}</span></td>
                <td>
                    <strong>${escapeHtml(ticket.subject)}</strong>
                    <div style="font-size: 11px; color: #94a3b8; max-width: 320px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                        ${escapeHtml(ticket.descriptionPreview || '')}
                    </div>
                </td>
                <td>
                    <span style="font-size: 11px; padding: 2px 6px; border-radius: 4px; background: rgba(56, 189, 248, 0.15); color: #38bdf8; font-weight: 600;">
                        ${escapeHtml(queueBadge)}
                    </span>
                </td>
                <td>
                    <div style="font-weight: 600; color: ${ticket.assignedAgentName ? '#38bdf8' : '#94a3b8'};">
                        ${escapeHtml(ticket.assignedAgentName || 'Unassigned')}
                    </div>
                    ${ticket.assignedAgentEmail ? `<div style="font-size: 11px; color: #64748b;">${escapeHtml(ticket.assignedAgentEmail)}</div>` : ''}
                </td>
                <td>
                    <div>${escapeHtml(ticket.categoryName || 'Uncategorized')}</div>
                    ${ticket.subcategoryName ? `<div style="font-size: 11px; color: #64748b;">↳ ${escapeHtml(ticket.subcategoryName)}</div>` : ''}
                </td>
                <td>
                    <div><strong>${escapeHtml(ticket.requesterName || 'Unknown')}</strong></div>
                    <div style="font-size: 11px; color: #94a3b8;">${escapeHtml(ticket.requesterEmail || '')}</div>
                </td>
                <td>
                    <span style="background: ${prioColor}20; color: ${prioColor}; border: 1px solid ${prioColor}; font-weight: 600; padding: 2px 8px; border-radius: 4px; font-size: 11px;">
                        ${escapeHtml(ticket.priority || 'NORMAL')}
                    </span>
                </td>
                <td>
                    <span style="background: ${sevColor}20; color: ${sevColor}; padding: 2px 6px; border-radius: 4px; font-size: 11px;">
                        ${escapeHtml(ticket.severity || 'SEV_3')}
                    </span>
                </td>
                <td><span class="status-badge ${getStatusClass(ticket.status)}">${escapeHtml(ticket.status || 'OPEN')}</span></td>
                <td style="font-size: 12px; color: #94a3b8;">${formatDate(ticket.updatedAt || ticket.createdAt)}</td>
                <td>
                    <button class="btn-inspect-agent-ticket" data-ref="${escapeHtml(ticket.publicReference)}" style="background: #38bdf8; color: #0f172a; border: none; padding: 4px 10px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: pointer;">
                        Inspect
                    </button>
                    <button class="btn-open-transition" data-ref="${escapeHtml(ticket.publicReference)}" data-status="${escapeHtml(ticket.status || 'OPEN')}" data-version="${ticket.version || 0}" style="background: #06b6d4; color: #0f172a; border: none; padding: 4px 8px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: pointer; margin-left: 4px;">
                        Status
                    </button>
                    <button class="btn-view-timeline" data-ref="${escapeHtml(ticket.publicReference)}" style="background: #10b981; color: #0f172a; border: none; padding: 4px 8px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: pointer; margin-left: 4px;">
                        Timeline
                    </button>
                    <button class="btn-open-resolve" data-ref="${escapeHtml(ticket.publicReference)}" style="background: #a855f7; color: #ffffff; border: none; padding: 4px 8px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: pointer; margin-left: 4px;">
                        Resolve
                    </button>
                </td>
            </tr>
        `;
        }).join('');

        tbody.querySelectorAll('.btn-inspect-agent-ticket').forEach(btn => {
            btn.addEventListener('click', () => {
                openAgentTicketDetail(btn.dataset.ref);
            });
        });

        tbody.querySelectorAll('.btn-open-transition').forEach(btn => {
            btn.addEventListener('click', () => {
                openTransitionModal(btn.dataset.ref, btn.dataset.status, parseInt(btn.dataset.version || '0', 10));
            });
        });

        tbody.querySelectorAll('.btn-view-timeline').forEach(btn => {
            btn.addEventListener('click', () => {
                const ref = btn.dataset.ref;
                switchToTab('activity-timeline');
                loadTimelineForCurrentRef(ref);
            });
        });

        tbody.querySelectorAll('.btn-open-resolve').forEach(btn => {
            btn.addEventListener('click', () => {
                openResolutionModal(btn.dataset.ref);
            });
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="11" class="ticket-empty" style="color: #f87171;">Failed to load agent inbox: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadAgentCounts() {
    try {
        const companyId = document.getElementById('filter-agent-company') ? document.getElementById('filter-agent-company').value.trim() : null;
        const counts = await fetchAgentInboxCounts(companyId || null);

        const elTotal = document.getElementById('kpi-agent-total');
        const elOpen = document.getElementById('kpi-agent-open');
        const elProg = document.getElementById('kpi-agent-in-progress');
        const elWait = document.getElementById('kpi-agent-waiting');
        const elRes = document.getElementById('kpi-agent-resolved');
        const elCrit = document.getElementById('kpi-agent-critical');

        if (elTotal) elTotal.textContent = counts.all ?? 0;
        if (elOpen) elOpen.textContent = counts.open ?? 0;
        if (elProg) elProg.textContent = counts.inProgress ?? 0;
        if (elWait) elWait.textContent = counts.waiting ?? 0;
        if (elRes) elRes.textContent = counts.resolved ?? 0;
        if (elCrit) elCrit.textContent = `${counts.criticalPriority ?? 0} / ${counts.sev1Count ?? 0}`;
    } catch (e) {
        console.warn('Failed to load agent inbox counts:', e);
    }
}

function updateAgentPaginationControls(totalPages) {
    const startEl = document.getElementById('agent-pagination-start');
    const endEl = document.getElementById('agent-pagination-end');
    const totalEl = document.getElementById('agent-pagination-total');
    const indicatorEl = document.getElementById('agent-page-indicator');
    const prevBtn = document.getElementById('btn-agent-prev-page');
    const nextBtn = document.getElementById('btn-agent-next-page');

    const start = agentTotalElements === 0 ? 0 : agentCurrentPage * agentPageSize + 1;
    const end = Math.min((agentCurrentPage + 1) * agentPageSize, agentTotalElements);

    if (startEl) startEl.textContent = start;
    if (endEl) endEl.textContent = end;
    if (totalEl) totalEl.textContent = agentTotalElements;
    if (indicatorEl) indicatorEl.textContent = `Page ${agentCurrentPage + 1} of ${totalPages || 1}`;

    if (prevBtn) prevBtn.disabled = agentCurrentPage <= 0;
    if (nextBtn) nextBtn.disabled = agentCurrentPage + 1 >= totalPages;
}

async function openAgentTicketDetail(reference) {
    const drawer = document.getElementById('drawer-agent-ticket-detail');
    if (!drawer) return;

    try {
        const ticket = await fetchAgentTicketDetail(reference);
        activeEditingReference = ticket.publicReference;

        const refEl = document.getElementById('detail-ticket-reference');
        const statusEl = document.getElementById('detail-ticket-status-badge');
        const subjectEl = document.getElementById('detail-ticket-subject');
        const descEl = document.getElementById('detail-ticket-description');

        if (refEl) refEl.textContent = ticket.publicReference;
        if (statusEl) {
            statusEl.textContent = ticket.status;
            statusEl.className = `ticket-badge-pill ${getStatusClass(ticket.status)}`;
        }
        if (subjectEl) subjectEl.textContent = ticket.subject;
        if (descEl) descEl.textContent = ticket.description || ticket.descriptionPreview || 'No description provided.';

        // Populate metadata
        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val || '-';
        };
        setVal('detail-ticket-queue', ticket.assignedQueueName || ticket.assignedQueueId || 'General Intake & Triage');
        setVal('detail-ticket-category', ticket.categoryName || ticket.categoryCode || 'General');
        setVal('detail-ticket-priority', ticket.priority);
        setVal('detail-ticket-severity', ticket.severity);
        setVal('detail-ticket-urgency', ticket.urgency);
        setVal('detail-ticket-impact', ticket.customerImpact);
        setVal('detail-ticket-requester', ticket.requesterName ? `${ticket.requesterName} (${ticket.requesterEmail})` : ticket.requesterEmail);
        setVal('detail-ticket-assignee', ticket.assignedAgentName || 'Unassigned');
        setVal('detail-ticket-created', formatDate(ticket.createdAt));
        setVal('detail-ticket-updated', formatDate(ticket.updatedAt));

        drawer.style.display = 'block';
        drawer.scrollIntoView({ behavior: 'smooth' });

        // Load activity timeline, customer conversation, and internal notes in drawer
        loadTimelineInDrawer(reference);
        loadConversationInDrawer(reference);
        loadInternalNotesInDrawer(reference);
        loadAttachmentsInDrawer(reference);
    } catch (e) {
        showAlert('error', `Failed to load ticket details: ${e.message}`);
    }
}

async function loadTimelineInDrawer(reference) {
    const container = document.getElementById('container-ticket-timeline-drawer');
    if (!container) return;

    try {
        const events = await fetchAgentTicketHistory(reference);
        if (!events || events.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 13px;">No history records recorded yet.</div>';
            return;
        }

        container.innerHTML = events.map(evt => `
            <div style="border-left: 2px solid #38bdf8; padding-left: 10px; margin-bottom: 12px; font-size: 12px;">
                <div style="display: flex; justify-content: space-between; color: #94a3b8;">
                    <strong>${escapeHtml(evt.activityType || 'ACTIVITY')}</strong>
                    <span>${formatDate(evt.createdAt)}</span>
                </div>
                <div style="color: #f1f5f9; margin-top: 2px;">${escapeHtml(evt.summary || (evt.newValue ? `Status changed to ${evt.newValue}` : 'Updated'))}</div>
                ${evt.reason ? `<div style="color: #cbd5e1; font-style: italic;">Reason: ${escapeHtml(evt.reason)}</div>` : ''}
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div style="color: #f87171; font-size: 12px;">Failed to load timeline: ${escapeHtml(e.message)}</div>`;
    }
}

function setupAgentWorkspace() {
    const filterBtn = document.getElementById('btn-agent-filter');
    const resetBtn = document.getElementById('btn-agent-reset');
    const pageSizeSelect = document.getElementById('agent-page-size-select');
    const prevBtn = document.getElementById('btn-agent-prev-page');
    const nextBtn = document.getElementById('btn-agent-next-page');
    const closeDetailBtn = document.getElementById('btn-close-ticket-detail');
    const openTriageBtn = document.getElementById('btn-open-triage-modal');

    // Quick View Tab Buttons
    const viewTabs = document.querySelectorAll('#agent-inbox-view-tabs [data-inbox-view]');
    viewTabs.forEach(btn => {
        btn.addEventListener('click', () => {
            viewTabs.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            agentCurrentView = btn.dataset.inboxView;
            agentCurrentPage = 0;
            loadAgentTickets();
        });
    });

    if (filterBtn) {
        filterBtn.addEventListener('click', () => {
            agentCurrentPage = 0;
            loadAgentTickets();
        });
    }

    if (resetBtn) {
        resetBtn.addEventListener('click', () => {
            const queryEl = document.getElementById('filter-agent-query');
            const statusEl = document.getElementById('filter-agent-status');
            const prioEl = document.getElementById('filter-agent-priority');
            const sevEl = document.getElementById('filter-agent-severity');
            const companyEl = document.getElementById('filter-agent-company');
            const sortEl = document.getElementById('filter-agent-sort-by');
            const dirEl = document.getElementById('filter-agent-sort-dir');

            if (queryEl) queryEl.value = '';
            if (statusEl) statusEl.value = '';
            if (prioEl) prioEl.value = '';
            if (sevEl) sevEl.value = '';
            if (companyEl) companyEl.value = '';
            if (sortEl) sortEl.value = 'updatedAt';
            if (dirEl) dirEl.value = 'desc';

            agentCurrentView = 'ALL';
            viewTabs.forEach(b => b.classList.remove('active'));
            const allBtn = document.querySelector('#agent-inbox-view-tabs [data-inbox-view="ALL"]');
            if (allBtn) allBtn.classList.add('active');

            agentCurrentPage = 0;
            loadAgentTickets();
        });
    }

    if (pageSizeSelect) {
        pageSizeSelect.addEventListener('change', () => {
            agentPageSize = parseInt(pageSizeSelect.value, 10);
            agentCurrentPage = 0;
            loadAgentTickets();
        });
    }

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (agentCurrentPage > 0) {
                agentCurrentPage--;
                loadAgentTickets();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            agentCurrentPage++;
            loadAgentTickets();
        });
    }

    if (closeDetailBtn) {
        closeDetailBtn.addEventListener('click', () => {
            const drawer = document.getElementById('drawer-agent-ticket-detail');
            if (drawer) drawer.style.display = 'none';
            activeEditingReference = null;
            // Clear stale sensitive content
            const notesEl = document.getElementById('container-internal-notes-list');
            const convEl = document.getElementById('drawer-conversation-messages');
            const attEl = document.getElementById('agent-attachments-list');
            const timelineEl = document.getElementById('container-ticket-timeline-drawer');
            if (notesEl) notesEl.innerHTML = '';
            if (convEl) convEl.innerHTML = '';
            if (attEl) attEl.innerHTML = '';
            if (timelineEl) timelineEl.innerHTML = '';
        });
    }

    if (openTriageBtn) {
        openTriageBtn.addEventListener('click', () => {
            if (activeEditingReference) {
                openClassificationDrawer({ ref: activeEditingReference });
            }
        });
    }

    // Debounced query typing
    const queryInput = document.getElementById('filter-agent-query');
    if (queryInput) {
        let timer = null;
        queryInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                agentCurrentPage = 0;
                loadAgentTickets();
            }, 350);
        });
    }
}

function openClassificationDrawer(data) {
    const drawer = document.getElementById('drawer-agent-classification');
    if (!drawer) return;

    activeEditingReference = data.ref;
    const refEl = document.getElementById('agent-edit-reference');
    if (refEl) refEl.textContent = data.ref;

    const prioSel = document.getElementById('input-agent-priority');
    const sevSel = document.getElementById('input-agent-severity');
    const urgSel = document.getElementById('input-agent-urgency');
    const impSel = document.getElementById('input-agent-impact');
    const reasonInput = document.getElementById('input-priority-override-reason');

    if (prioSel) prioSel.value = data.prio || 'NORMAL';
    if (sevSel) sevSel.value = data.sev || 'SEV_3';
    if (urgSel) urgSel.value = data.urg || 'MEDIUM';
    if (impSel) impSel.value = data.imp || 'INDIVIDUAL_USER';
    if (reasonInput) reasonInput.value = data.reason || '';

    updateLiveRecommendation();
    drawer.style.display = 'block';
    drawer.scrollIntoView({ behavior: 'smooth' });
}

function setupPriorityClassification() {
    const sevSel = document.getElementById('input-agent-severity');
    const urgSel = document.getElementById('input-agent-urgency');
    const impSel = document.getElementById('input-agent-impact');
    const saveBtn = document.getElementById('btn-save-classification');
    const closeBtn = document.getElementById('btn-close-classification-drawer');
    const cancelBtn = document.getElementById('btn-cancel-classification');

    if (sevSel) sevSel.addEventListener('change', updateLiveRecommendation);
    if (urgSel) urgSel.addEventListener('change', updateLiveRecommendation);
    if (impSel) impSel.addEventListener('change', updateLiveRecommendation);

    if (closeBtn) closeBtn.addEventListener('click', closeClassificationDrawer);
    if (cancelBtn) cancelBtn.addEventListener('click', closeClassificationDrawer);

    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            if (!activeEditingReference) return;
            saveBtn.disabled = true;
            saveBtn.textContent = 'Saving...';

            try {
                const priority = document.getElementById('input-agent-priority').value;
                const severity = document.getElementById('input-agent-severity').value;
                const urgency = document.getElementById('input-agent-urgency').value;
                const customerImpact = document.getElementById('input-agent-impact').value;
                const priorityOverrideReason = document.getElementById('input-priority-override-reason').value.trim();

                await updateTicketClassification(activeEditingReference, {
                    priority,
                    severity,
                    urgency,
                    customerImpact,
                    priorityOverrideReason: priorityOverrideReason || null
                });

                showAlert('success', `Classification updated for ticket <strong>${activeEditingReference}</strong>!`);
                closeClassificationDrawer();
                await loadAgentTickets();
                await loadSummary();
                await loadAuditLedger();
            } catch (err) {
                showAlert('error', `Failed to update classification: ${err.message}`);
            } finally {
                saveBtn.disabled = false;
                saveBtn.textContent = 'Save Classification Updates';
            }
        });
    }
}

async function updateLiveRecommendation() {
    const sevSel = document.getElementById('input-agent-severity');
    const urgSel = document.getElementById('input-agent-urgency');
    const impSel = document.getElementById('input-agent-impact');
    const badgeEl = document.getElementById('badge-recommended-priority');
    const textEl = document.getElementById('text-recommendation-explanation');

    if (!sevSel || !urgSel || !badgeEl) return;

    try {
        const res = await recommendPriority(sevSel.value, urgSel.value, impSel ? impSel.value : 'INDIVIDUAL_USER');
        badgeEl.textContent = res.recommendedPriority;
        badgeEl.style.backgroundColor = getPriorityColor(res.recommendedPriority);
        badgeEl.style.color = '#fff';
        if (textEl) textEl.textContent = res.explanation;
    } catch (e) {
        console.warn('Live recommendation calculation error:', e);
    }
}

function closeClassificationDrawer() {
    const drawer = document.getElementById('drawer-agent-classification');
    if (drawer) drawer.style.display = 'none';
    activeEditingReference = null;
}

async function loadPriorityPolicyAdmin() {
    const prioTbody = document.getElementById('tbody-priorities-admin');
    const sevTbody = document.getElementById('tbody-severities-admin');
    const urgTbody = document.getElementById('tbody-urgencies-admin');
    const impTbody = document.getElementById('tbody-impacts-admin');
    const ruleTbody = document.getElementById('tbody-matrix-rules-admin');

    try {
        const summary = await fetchPrioritySummary();

        if (prioTbody) {
            const priorities = await fetchPriorities();
            prioTbody.innerHTML = priorities.map(p => `
                <tr>
                    <td><strong style="color: #38bdf8;">#${p.rankOrder}</strong></td>
                    <td><code>${escapeHtml(p.code)}</code></td>
                    <td><strong>${escapeHtml(p.name)}</strong></td>
                    <td>${escapeHtml(p.description || '-')}</td>
                    <td><span style="display: inline-block; width: 14px; height: 14px; background: ${p.displayColor || '#64748b'}; border-radius: 3px; vertical-align: middle; margin-right: 6px;"></span>${escapeHtml(p.displayColor || '-')}</td>
                    <td><span class="status-badge ${p.isActive ? 'status-resolved' : 'status-open'}">${p.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }

        if (sevTbody) {
            const severities = await fetchSeverities();
            sevTbody.innerHTML = severities.map(s => `
                <tr>
                    <td><strong style="color: #f43f5e;">#${s.rankOrder}</strong></td>
                    <td><code>${escapeHtml(s.code)}</code></td>
                    <td><strong>${escapeHtml(s.name)}</strong></td>
                    <td>${escapeHtml(s.description || '-')}</td>
                    <td><span class="status-badge ${s.isActive ? 'status-resolved' : 'status-open'}">${s.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }

        if (urgTbody) {
            const urgencies = await fetchUrgencies();
            urgTbody.innerHTML = urgencies.map(u => `
                <tr>
                    <td><strong style="color: #eab308;">#${u.rankOrder}</strong></td>
                    <td><code>${escapeHtml(u.code)}</code></td>
                    <td><strong>${escapeHtml(u.name)}</strong></td>
                    <td>${escapeHtml(u.description || '-')}</td>
                    <td><span class="status-badge ${u.isActive ? 'status-resolved' : 'status-open'}">${u.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }

        if (impTbody) {
            const impacts = await fetchImpacts();
            impTbody.innerHTML = impacts.map(i => `
                <tr>
                    <td><strong style="color: #a855f7;">#${i.rankOrder}</strong></td>
                    <td><code>${escapeHtml(i.code)}</code></td>
                    <td><strong>${escapeHtml(i.name)}</strong></td>
                    <td><span style="background: rgba(56, 189, 248, 0.15); color: #38bdf8; padding: 2px 6px; border-radius: 4px; font-size: 11px;">${escapeHtml(i.scopeLevel)}</span></td>
                    <td>${i.customerSelectable ? '<span style="color: #10b981;">Yes (Customer)</span>' : '<span style="color: #f43f5e; font-weight: 600;">Admin Override Only</span>'}</td>
                    <td><span class="status-badge ${i.isActive ? 'status-resolved' : 'status-open'}">${i.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }

        if (ruleTbody && summary.matrixRules) {
            ruleTbody.innerHTML = summary.matrixRules.map(r => `
                <tr>
                    <td><code>${escapeHtml(r.ruleKey)}</code></td>
                    <td><span style="color: #f43f5e; font-weight: 600;">${escapeHtml(r.severityCode)}</span></td>
                    <td><span style="color: #eab308; font-weight: 600;">${escapeHtml(r.urgencyCode)}</span></td>
                    <td><span style="background: ${getPriorityColor(r.recommendedPriorityCode)}20; color: ${getPriorityColor(r.recommendedPriorityCode)}; padding: 2px 8px; border-radius: 4px; font-weight: 600; font-size: 11px;">${escapeHtml(r.recommendedPriorityCode)}</span></td>
                    <td>${escapeHtml(r.description || '-')}</td>
                    <td><span class="status-badge ${r.isActive ? 'status-resolved' : 'status-open'}">${r.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }
    } catch (e) {
        console.error('Failed to load priority policy admin tables:', e);
    }
}

function getPriorityColor(prio) {
    if (!prio) return '#3b82f6';
    const p = prio.toUpperCase();
    if (p === 'CRITICAL') return '#ef4444';
    if (p === 'URGENT') return '#f97316';
    if (p === 'HIGH') return '#eab308';
    if (p === 'NORMAL') return '#3b82f6';
    return '#64748b';
}

function getSeverityColor(sev) {
    if (!sev) return '#eab308';
    const s = sev.toUpperCase();
    if (s === 'SEV_1') return '#ef4444';
    if (s === 'SEV_2') return '#f97316';
    if (s === 'SEV_3') return '#eab308';
    return '#64748b';
}

async function loadClassificationAdmin() {
    const catTbody = document.getElementById('tbody-categories-admin');
    const tagTbody = document.getElementById('tbody-tags-admin');
    const fieldTbody = document.getElementById('tbody-custom-fields-admin');

    try {
        const categories = await fetchActiveCategories();
        if (catTbody) {
            catTbody.innerHTML = categories.map(c => `
                <tr>
                    <td><code>${escapeHtml(c.code)}</code></td>
                    <td><strong>${escapeHtml(c.name)}</strong><div style="font-size: 11px; color: #94a3b8;">${escapeHtml(c.description || '')}</div></td>
                    <td><span style="color: #38bdf8; font-weight: 600;">${c.subcategoriesCount || 0} subcategories</span></td>
                    <td><span style="color: #cbd5e1;">${escapeHtml(c.applicableScope || 'ALL')}</span></td>
                    <td><span class="status-badge ${c.isActive ? 'status-resolved' : 'status-open'}">${c.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                    <td><span style="font-size: 11px; color: #38bdf8;">Governed</span></td>
                </tr>
            `).join('');
        }

        const tags = await fetchActiveTags();
        if (tagTbody) {
            tagTbody.innerHTML = tags.map(t => `
                <tr>
                    <td><code>#${escapeHtml(t.tagKey)}</code></td>
                    <td><strong>${escapeHtml(t.name)}</strong></td>
                    <td>${escapeHtml(t.description || '-')}</td>
                    <td>${escapeHtml(t.scope || 'GLOBAL')}</td>
                    <td><span class="status-badge ${t.isActive ? 'status-resolved' : 'status-open'}">${t.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }

        const fields = await fetchApplicableCustomFields(null, null, 'AGENT');
        if (fieldTbody) {
            fieldTbody.innerHTML = fields.map(f => `
                <tr>
                    <td><code>${escapeHtml(f.fieldKey)}</code></td>
                    <td><strong>${escapeHtml(f.label)}</strong></td>
                    <td><span style="background: rgba(147, 51, 234, 0.2); color: #c084fc; padding: 2px 6px; border-radius: 4px; font-size: 11px;">${escapeHtml(f.fieldType)}</span></td>
                    <td>${f.isRequired ? '<strong style="color: #ef4444;">YES</strong>' : '<span style="color: #64748b;">No</span>'}</td>
                    <td>${escapeHtml(f.audience || 'ALL')}</td>
                    <td>${f.categoryId ? `Category #${f.categoryId}` : '<span style="color: #38bdf8;">GLOBAL</span>'}</td>
                    <td><span class="status-badge ${f.isActive ? 'status-resolved' : 'status-open'}">${f.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
                </tr>
            `).join('');
        }
    } catch (e) {
        console.error('Failed to load classification admin tables:', e);
    }
}

async function loadAuditLedger() {
    const tbody = document.getElementById('tbody-audit-ledger');
    if (!tbody) return;

    try {
        const audits = await fetchTicketAudits();
        if (audits.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">No audit ledger records found.</td></tr>';
            return;
        }

        tbody.innerHTML = audits.map(audit => `
            <tr>
                <td><code style="color: #94a3b8;">${escapeHtml(audit.auditId)}</code></td>
                <td><span class="ref-code">${escapeHtml(audit.publicReference || '-')}</span></td>
                <td><strong style="color: #f1f5f9;">${escapeHtml(audit.action)}</strong></td>
                <td><span class="status-badge ${audit.outcome === 'SUCCESS' ? 'status-resolved' : 'status-open'}">${escapeHtml(audit.outcome)}</span></td>
                <td>
                    <div>${escapeHtml(audit.actorEmail || 'System')}</div>
                    <div style="font-size: 10px; color: #64748b;">ID: ${audit.actorUserId}</div>
                </td>
                <td style="font-family: monospace; font-size: 11px; color: #94a3b8;">${escapeHtml(audit.clientIp || '127.0.0.1')}</td>
                <td style="font-size: 12px; color: #cbd5e1;">${escapeHtml(audit.details || '-')}</td>
                <td style="font-size: 11px; color: #94a3b8;">${formatDate(audit.timestamp)}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" class="ticket-empty" style="color: #f87171;">Failed to load audit ledger: ${escapeHtml(e.message)}</td></tr>`;
    }
}

// ==============================================================================
// MODULE 24: LIFECYCLE STATE MACHINE UI & TRANSITIONS
// ==============================================================================

let cachedAvailableTransitions = [];

function setupTransitionModal() {
    const modal = document.getElementById('modal-ticket-transition');
    const closeBtn = document.getElementById('btn-close-transition-modal');
    const cancelBtn = document.getElementById('btn-cancel-transition');
    const form = document.getElementById('form-ticket-transition');

    if (closeBtn) closeBtn.addEventListener('click', () => closeTransitionModal());
    if (cancelBtn) cancelBtn.addEventListener('click', () => closeTransitionModal());

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('transition-ticket-reference').value;
            const targetStatus = document.getElementById('transition-target-status').value;
            const expectedStatus = document.getElementById('transition-expected-status').value;
            const expectedVersion = parseInt(document.getElementById('transition-expected-version').value, 10);
            const reason = document.getElementById('transition-reason-input').value.trim();
            const resolutionSummary = document.getElementById('transition-resolution-input').value.trim();

            const submitBtn = document.getElementById('btn-submit-transition');
            const origText = submitBtn.textContent;
            submitBtn.disabled = true;
            submitBtn.textContent = 'Applying...';

            try {
                const result = await transitionTicketStatus(ref, {
                    targetStatus,
                    expectedCurrentStatus: expectedStatus,
                    expectedVersion,
                    reason,
                    resolutionSummary
                });

                closeTransitionModal();
                showAlert('success', `Ticket <strong>${escapeHtml(ref)}</strong> transitioned from <code>${result.previousStatus}</code> to <code>${result.newStatus}</code> (v${result.version}).`);

                await loadSummary();
                await loadAgentTickets();
                await loadMyTickets();
                await loadAuditLedger();
            } catch (err) {
                if (err.status === 409 || err.errorCode === 'CONCURRENCY_CONFLICT') {
                    const alertEl = document.getElementById('transition-modal-conflict-alert');
                    if (alertEl) {
                        alertEl.style.display = 'block';
                        alertEl.innerHTML = `<strong>Concurrency Conflict:</strong> The ticket was updated by another session. Please close and refresh.`;
                    }
                } else {
                    showAlert('error', `Transition failed: ${escapeHtml(err.message)}`);
                }
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = origText;
            }
        });
    }
}

async function openTransitionModal(reference, currentStatus, currentVersion) {
    const modal = document.getElementById('modal-ticket-transition');
    if (!modal) return;

    document.getElementById('transition-ticket-reference').value = reference;
    document.getElementById('transition-expected-status').value = currentStatus;
    document.getElementById('transition-expected-version').value = currentVersion;
    document.getElementById('transition-current-status-display').textContent = currentStatus;
    document.getElementById('modal-transition-title').textContent = `Transition Status: ${reference}`;
    document.getElementById('transition-modal-conflict-alert').style.display = 'none';
    document.getElementById('transition-reason-input').value = '';
    document.getElementById('transition-resolution-input').value = '';

    const targetDisplay = document.getElementById('transition-target-status-display');
    targetDisplay.innerHTML = 'Loading available transitions...';

    modal.style.display = 'flex';

    try {
        const avail = await fetchAvailableTransitions(reference);
        cachedAvailableTransitions = avail.availableTransitions || [];

        if (cachedAvailableTransitions.length === 0) {
            targetDisplay.innerHTML = `<span style="color: #94a3b8;">No transitions permitted from ${escapeHtml(currentStatus)} for your role.</span>`;
            document.getElementById('btn-submit-transition').disabled = true;
            return;
        }

        document.getElementById('btn-submit-transition').disabled = false;

        // Render select dropdown for target status
        targetDisplay.innerHTML = `
            <select id="select-modal-target-status" class="ticket-input" style="padding: 6px 10px; font-weight: 600;">
                ${cachedAvailableTransitions.map(t => `
                    <option value="${escapeHtml(t.toStatus)}" data-key="${escapeHtml(t.transitionKey)}" data-reason="${t.requiresReason}" data-res="${t.requiresResolutionSummary}">
                        ${escapeHtml(t.toStatus)} — ${escapeHtml(t.description || '')}
                    </option>
                `).join('')}
            </select>
        `;

        const selectEl = document.getElementById('select-modal-target-status');
        selectEl.addEventListener('change', () => {
            updateModalTransitionFields(selectEl);
        });

        updateModalTransitionFields(selectEl);
    } catch (e) {
        targetDisplay.innerHTML = `<span style="color: #f87171;">Failed to load available transitions: ${escapeHtml(e.message)}</span>`;
    }
}

function updateModalTransitionFields(selectEl) {
    if (!selectEl || selectEl.selectedIndex < 0) return;
    const opt = selectEl.options[selectEl.selectedIndex];
    const targetStatus = opt.value;
    const reqReason = opt.dataset.reason === 'true';
    const reqRes = opt.dataset.res === 'true';

    document.getElementById('transition-target-status').value = targetStatus;

    const groupReason = document.getElementById('group-transition-reason');
    const groupRes = document.getElementById('group-transition-resolution');

    if (groupReason) {
        groupReason.style.display = (reqReason || targetStatus.startsWith('WAITING_')) ? 'block' : 'none';
    }
    if (groupRes) {
        groupRes.style.display = (reqRes || targetStatus === 'RESOLVED') ? 'block' : 'none';
    }
}

function closeTransitionModal() {
    const modal = document.getElementById('modal-ticket-transition');
    if (modal) modal.style.display = 'none';
}

async function loadLifecycleAdmin() {
    const tbodyStatuses = document.getElementById('tbody-lifecycle-statuses');
    const tbodyTransitions = document.getElementById('tbody-lifecycle-transitions');
    const listInvariants = document.getElementById('list-lifecycle-invariants');

    try {
        const summary = await fetchLifecycleSummary();

        if (tbodyStatuses) {
            tbodyStatuses.innerHTML = (summary.statuses || []).map(s => `
                <tr>
                    <td><strong style="color: #94a3b8;">#${s.rankOrder}</strong></td>
                    <td><span class="status-badge" style="background: ${s.displayColor}20; color: ${s.displayColor}; border: 1px solid ${s.displayColor};">${escapeHtml(s.code)}</span></td>
                    <td><strong>${escapeHtml(s.name)}</strong></td>
                    <td>${s.isTerminal ? '<span style="color: #ef4444; font-weight: 600;">Terminal (Immutable)</span>' : '<span style="color: #94a3b8;">Intermediate</span>'}</td>
                    <td style="font-size: 12px; color: #cbd5e1;">${escapeHtml(s.description)}</td>
                    <td><span style="color: ${s.isActive ? '#10b981' : '#94a3b8'}; font-size: 11px; font-weight: 600;">${s.isActive ? '● Active' : '○ Inactive'}</span></td>
                </tr>
            `).join('');
        }

        if (tbodyTransitions) {
            tbodyTransitions.innerHTML = (summary.transitions || []).map(t => `
                <tr>
                    <td><code style="color: #38bdf8;">${escapeHtml(t.transitionKey)}</code></td>
                    <td><span class="status-badge" style="background: rgba(59,130,246,0.15); color: #3b82f6;">${escapeHtml(t.fromStatus)}</span></td>
                    <td><span class="status-badge" style="background: rgba(16,185,129,0.15); color: #10b981;">${escapeHtml(t.toStatus)}</span></td>
                    <td style="font-size: 11px; color: #cbd5e1;">${(t.allowedRoles || []).join(', ')}</td>
                    <td>${t.requiresReason ? '<span style="color: #f59e0b; font-weight: 600;">Yes</span>' : '<span style="color: #64748b;">No</span>'}</td>
                    <td>${t.requiresResolutionSummary ? '<span style="color: #10b981; font-weight: 600;">Yes</span>' : '<span style="color: #64748b;">No</span>'}</td>
                    <td style="font-size: 11px; color: #cbd5e1;">${escapeHtml(t.description || '-')}</td>
                    <td><span style="color: ${t.isActive ? '#10b981' : '#94a3b8'}; font-size: 11px; font-weight: 600;">${t.isActive ? '● Active' : '○ Inactive'}</span></td>
                </tr>
            `).join('');
        }

        if (listInvariants && summary.securityInvariants) {
            listInvariants.innerHTML = summary.securityInvariants.map(inv =>
                `<li><strong>${escapeHtml(inv.split(':')[0])}:</strong> ${escapeHtml(inv.split(':').slice(1).join(':'))}</li>`
            ).join('');
        }
    } catch (e) {
        console.error('Failed to load lifecycle admin:', e);
    }
}

function showAlert(type, htmlMessage) {
    clearAlerts();
    const alertEl = document.getElementById(`ticket-alert-${type}`);
    if (alertEl) {
        alertEl.innerHTML = htmlMessage;
        alertEl.style.display = 'block';
        setTimeout(() => {
            alertEl.style.display = 'none';
        }, 8000);
    }
}

function clearAlerts() {
    const s = document.getElementById('ticket-alert-success');
    const e = document.getElementById('ticket-alert-error');
    if (s) s.style.display = 'none';
    if (e) e.style.display = 'none';
}

function getStatusClass(status) {
    if (!status) return 'status-open';
    const s = status.toUpperCase();
    if (s === 'OPEN') return 'status-open';
    if (s === 'RESOLVED') return 'status-resolved';
    return 'status-in-progress';
}

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return d.toLocaleString(undefined, {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (_) {
        return isoStr;
    }
}

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function switchToTab(tabKey) {
    const tabBtns = document.querySelectorAll('.ticket-tab-btn');
    tabBtns.forEach(b => b.classList.remove('active'));
    document.querySelectorAll('.ticket-tab-content').forEach(c => c.classList.remove('active'));

    const btn = Array.from(tabBtns).find(b => b.dataset.tab === tabKey);
    if (btn) btn.classList.add('active');

    const targetContent = document.getElementById(`tab-${tabKey}`);
    if (targetContent) targetContent.classList.add('active');
}

function setupHistoryTimeline() {
    const btnLoad = document.getElementById('btn-load-timeline');
    const inputRef = document.getElementById('timeline-ticket-ref-input');
    const selectActivity = document.getElementById('select-timeline-activity-type');
    const btnOpenModal = document.getElementById('btn-open-resolution-modal');

    if (btnLoad) {
        btnLoad.addEventListener('click', () => {
            const ref = inputRef ? inputRef.value.trim() : '';
            if (ref) loadTimelineForCurrentRef(ref);
        });
    }

    if (selectActivity) {
        selectActivity.addEventListener('change', () => {
            const ref = inputRef ? inputRef.value.trim() : '';
            if (ref) loadTimelineForCurrentRef(ref);
        });
    }

    if (btnOpenModal) {
        btnOpenModal.addEventListener('click', () => {
            const ref = inputRef ? inputRef.value.trim() : '';
            if (ref) openResolutionModal(ref);
        });
    }
}

async function loadHistoryAdmin() {
    try {
        const catalog = await loadHistoryResolutionCatalog();
        const selectActivity = document.getElementById('select-timeline-activity-type');
        if (selectActivity && catalog.activityTypes) {
            selectActivity.innerHTML = '<option value="">All Activity Types</option>' +
                catalog.activityTypes.map(a => `<option value="${escapeHtml(a.code)}">${escapeHtml(a.name)}</option>`).join('');
        }

        const listInvariants = document.getElementById('list-history-invariants');
        if (listInvariants && catalog.securityInvariants) {
            listInvariants.innerHTML = catalog.securityInvariants.map(inv =>
                `<li><strong>${escapeHtml(inv.split(':')[0])}:</strong> ${escapeHtml(inv.split(':').slice(1).join(':'))}</li>`
            ).join('');
        }
    } catch (e) {
        console.error('Failed to load history catalog:', e);
    }
}

async function loadTimelineForCurrentRef(targetRef) {
    const inputRef = document.getElementById('timeline-ticket-ref-input');
    const selectActivity = document.getElementById('select-timeline-activity-type');
    const container = document.getElementById('timeline-events-container');
    const badgeCount = document.getElementById('badge-timeline-count');

    const ref = targetRef || (inputRef ? inputRef.value.trim() : '');
    if (!ref) {
        if (container) container.innerHTML = '<div style="text-align: center; color: #64748b; padding: 24px;">Please specify a ticket reference.</div>';
        return;
    }
    if (inputRef && targetRef) {
        inputRef.value = targetRef;
    }

    const activityType = selectActivity ? selectActivity.value : '';

    if (container) {
        container.innerHTML = '<div style="text-align: center; color: #38bdf8; padding: 20px;">Loading auditable activity timeline...</div>';
    }

    try {
        // 1. Fetch History Events
        const historyResp = await fetchTicketHistory(ref, 0, 100, activityType);
        const events = historyResp.items || [];
        if (badgeCount) badgeCount.textContent = `${events.length} Events`;
        renderTimelineEvents(events);

        // 2. Fetch Latest Resolution Record
        const resolution = await fetchTicketResolution(ref);
        renderResolutionCard(resolution);
    } catch (e) {
        if (container) {
            container.innerHTML = `<div style="text-align: center; color: #f87171; padding: 20px;">Failed to load activity timeline: ${escapeHtml(e.message)}</div>`;
        }
    }
}

function renderTimelineEvents(events) {
    const container = document.getElementById('timeline-events-container');
    if (!container) return;

    if (!events || events.length === 0) {
        container.innerHTML = '<div style="text-align: center; color: #64748b; padding: 24px;">No activity events recorded matching the current filter.</div>';
        return;
    }

    container.innerHTML = events.map(ev => {
        const isCustomerVisible = ev.visibility === 'CUSTOMER_VISIBLE';
        const visColor = isCustomerVisible ? '#10b981' : '#f59e0b';
        const visBg = isCustomerVisible ? 'rgba(16, 185, 129, 0.15)' : 'rgba(245, 158, 11, 0.15)';
        const visLabel = isCustomerVisible ? 'Customer Visible' : 'Internal Only';

        let diffHtml = '';
        if (ev.fieldName && (ev.previousValue || ev.newValue)) {
            diffHtml = `
                <div style="margin-top: 8px; padding: 8px 12px; background: rgba(15, 23, 42, 0.6); border-radius: 6px; font-size: 12px; display: flex; align-items: center; gap: 8px;">
                    <span style="color: #94a3b8; font-weight: 500;">${escapeHtml(ev.fieldName)}:</span>
                    <span style="text-decoration: line-through; color: #ef4444;">${escapeHtml(ev.previousValue || '(none)')}</span>
                    <span style="color: #64748b;">➔</span>
                    <span style="font-weight: 600; color: #10b981;">${escapeHtml(ev.newValue || '(none)')}</span>
                </div>
            `;
        }

        let reasonHtml = '';
        if (ev.reason) {
            reasonHtml = `<div style="margin-top: 6px; font-size: 12px; color: #cbd5e1; font-style: italic;">Reason: "${escapeHtml(ev.reason)}"</div>`;
        }

        return `
            <div style="border-left: 3px solid ${visColor}; background: #1e293b; padding: 14px 18px; border-radius: 0 8px 8px 0; display: flex; flex-direction: column; gap: 4px;">
                <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px;">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span style="font-weight: 700; color: #f8fafc; font-size: 13px;">${escapeHtml(ev.activityType)}</span>
                        <span style="font-size: 11px; padding: 2px 8px; border-radius: 4px; background: ${visBg}; color: ${visColor}; font-weight: 600;">
                            ${visLabel}
                        </span>
                    </div>
                    <span style="font-size: 11px; color: #94a3b8;">${formatDate(ev.createdAt)}</span>
                </div>
                <div style="font-size: 13px; color: #e2e8f0; margin-top: 4px;">
                    ${escapeHtml(ev.summary || '')}
                </div>
                ${diffHtml}
                ${reasonHtml}
                <div style="margin-top: 6px; font-size: 11px; color: #64748b; display: flex; justify-content: space-between; align-items: center;">
                    <span>Actor: <strong style="color: #94a3b8;">${escapeHtml(ev.actorDisplayName || ev.actorEmail || 'System')}</strong> (${escapeHtml(ev.actorType || 'SYSTEM')})</span>
                    <span>Corr: <code style="color: #38bdf8;">${escapeHtml(ev.correlationId || '-')}</code></span>
                </div>
            </div>
        `;
    }).join('');
}

function renderResolutionCard(resolution) {
    const cardContent = document.getElementById('content-ticket-resolution');
    const badgeVersion = document.getElementById('badge-resolution-version');
    if (!cardContent) return;

    if (!resolution) {
        cardContent.innerHTML = 'No authoritative resolution record exists for this ticket yet. Click <strong>"Record / Update Resolution"</strong> to author one.';
        if (badgeVersion) {
            badgeVersion.textContent = 'No Resolution Record';
            badgeVersion.style.background = 'rgba(100, 116, 139, 0.2)';
            badgeVersion.style.color = '#94a3b8';
            badgeVersion.style.borderColor = '#64748b';
        }
        return;
    }

    if (badgeVersion) {
        badgeVersion.textContent = `Resolution Version v${resolution.resolutionVersion || 1}`;
        badgeVersion.style.background = 'rgba(16, 185, 129, 0.2)';
        badgeVersion.style.color = '#10b981';
        badgeVersion.style.borderColor = '#10b981';
    }

    cardContent.innerHTML = `
        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 14px; margin-bottom: 12px;">
            <div>
                <span style="font-size: 11px; color: #94a3b8; display: block;">Category</span>
                <strong style="color: #38bdf8;">${escapeHtml(resolution.resolutionCategory)}</strong>
            </div>
            <div>
                <span style="font-size: 11px; color: #94a3b8; display: block;">Method</span>
                <strong style="color: #a855f7;">${escapeHtml(resolution.resolutionMethod)}</strong>
            </div>
            <div>
                <span style="font-size: 11px; color: #94a3b8; display: block;">Resolved By</span>
                <strong style="color: #f8fafc;">${escapeHtml(resolution.resolvedByName || resolution.resolvedByEmail || 'Support Lead')}</strong>
            </div>
            <div>
                <span style="font-size: 11px; color: #94a3b8; display: block;">Resolved At</span>
                <span style="color: #cbd5e1;">${formatDate(resolution.createdAt)}</span>
            </div>
        </div>
        <div style="padding: 10px 14px; background: rgba(15, 23, 42, 0.5); border-radius: 6px; border-left: 3px solid #10b981;">
            <div style="font-weight: 600; color: #f8fafc; margin-bottom: 4px;">Resolution Summary:</div>
            <div style="color: #cbd5e1; font-size: 13px;">${escapeHtml(resolution.resolutionSummary)}</div>
            ${resolution.supportingEvidenceUrl ? `
                <div style="margin-top: 8px; font-size: 11px;">
                    <span style="color: #94a3b8;">Evidence:</span>
                    <a href="${escapeHtml(resolution.supportingEvidenceUrl)}" target="_blank" rel="noopener noreferrer" style="color: #38bdf8; text-decoration: underline;">
                        ${escapeHtml(resolution.supportingEvidenceUrl)}
                    </a>
                </div>
            ` : ''}
        </div>
    `;
}

function setupResolutionModal() {
    const modal = document.getElementById('modal-ticket-resolution');
    const form = document.getElementById('form-ticket-resolution');
    const btnClose = document.getElementById('btn-close-resolution-modal');
    const btnCancel = document.getElementById('btn-cancel-resolution');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
    };

    if (btnClose) btnClose.addEventListener('click', closeModal);
    if (btnCancel) btnCancel.addEventListener('click', closeModal);

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('resolution-ticket-reference').value;
            const category = document.getElementById('select-resolution-category').value;
            const method = document.getElementById('select-resolution-method').value;
            const summary = document.getElementById('input-resolution-summary').value.trim();
            const evidenceUrl = document.getElementById('input-supporting-evidence-url').value.trim();

            const btnSubmit = document.getElementById('btn-submit-resolution');
            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Saving...';
            }

            try {
                const payload = {
                    resolutionSummary: summary,
                    resolutionCategory: category,
                    resolutionMethod: method,
                    supportingEvidenceUrl: evidenceUrl || null
                };
                await submitTicketResolution(ref, payload);
                showAlert('success', `Resolution record successfully saved for ticket <strong>${escapeHtml(ref)}</strong>.`);
                closeModal();
                await loadSummary();
                await loadTimelineForCurrentRef(ref);
            } catch (err) {
                showAlert('error', `Failed to save resolution record: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Save Resolution Record';
                }
            }
        });
    }
}

function openResolutionModal(reference) {
    const modal = document.getElementById('modal-ticket-resolution');
    const refInput = document.getElementById('resolution-ticket-reference');
    const refDisplay = document.getElementById('resolution-ticket-reference-display');
    const summaryInput = document.getElementById('input-resolution-summary');
    const evidenceInput = document.getElementById('input-supporting-evidence-url');

    if (!modal) return;
    if (refInput) refInput.value = reference;
    if (refDisplay) refDisplay.textContent = reference;
    if (summaryInput) summaryInput.value = '';
    if (evidenceInput) evidenceInput.value = '';

    modal.style.display = 'flex';
}

// Auto-boot if container is present
if (document.querySelector('.ticket-container')) {
    initSupportTickets();
}

// Module 32: Support Queues & Deterministic Routing Logic
export async function loadSupportQueuesTab() {
    const tbodyQueues = document.getElementById('tbody-support-queues');
    const tbodyRules = document.getElementById('tbody-routing-rules');

    if (tbodyQueues) {
        try {
            const queues = await fetchQueues();
            if (!queues || queues.length === 0) {
                tbodyQueues.innerHTML = '<tr><td colspan="9" class="ticket-empty">No support queues configured.</td></tr>';
            } else {
                tbodyQueues.innerHTML = queues.map(q => `
                    <tr>
                        <td><code style="color: #38bdf8; font-weight: 600;">${escapeHtml(q.queueId)}</code></td>
                        <td>
                            <strong>${escapeHtml(q.name)}</strong>
                            ${q.isDefault || q.default ? '<span style="margin-left: 6px; font-size: 10px; background: rgba(16, 185, 129, 0.2); color: #10b981; padding: 2px 6px; border-radius: 4px; border: 1px solid #10b981;">DEFAULT</span>' : ''}
                            <div style="font-size: 11px; color: #94a3b8; max-width: 260px;">${escapeHtml(q.description || '')}</div>
                        </td>
                        <td><span style="font-size: 11px; padding: 2px 6px; border-radius: 4px; background: #334155; color: #e2e8f0;">${escapeHtml(q.scopeType)}</span></td>
                        <td>${q.companyId ? `<code style="color: #a855f7;">${escapeHtml(q.companyId)}</code>` : '<span style="color: #64748b;">Global</span>'}</td>
                        <td style="font-size: 11px; color: #cbd5e1;">${escapeHtml((q.supportedCategories || []).join(', '))}</td>
                        <td style="text-align: center; font-weight: 600; color: #38bdf8;">${q.memberCount ?? 0}</td>
                        <td style="text-align: center; font-weight: 600; color: #f59e0b;">${q.activeTicketCount ?? 0}</td>
                        <td>
                            <span style="font-size: 11px; padding: 2px 8px; border-radius: 4px; background: ${q.enabled ? 'rgba(16, 185, 129, 0.15)' : 'rgba(239, 68, 68, 0.15)'}; color: ${q.enabled ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                ${q.enabled ? 'ACTIVE' : 'DISABLED'}
                            </span>
                        </td>
                        <td>
                            <button type="button" class="btn-filter-by-queue" data-queue="${escapeHtml(q.queueId)}" style="background: #334155; color: #fff; border: 1px solid #475569; padding: 3px 8px; border-radius: 4px; font-size: 11px; cursor: pointer;">
                                View Tickets
                            </button>
                        </td>
                    </tr>
                `).join('');

                tbodyQueues.querySelectorAll('.btn-filter-by-queue').forEach(btn => {
                    btn.addEventListener('click', () => {
                        const qId = btn.dataset.queue;
                        const filterQueueEl = document.getElementById('filter-agent-queue');
                        if (filterQueueEl) {
                            filterQueueEl.value = qId;
                        }
                        switchToTab('agent-console');
                        loadAgentInboxTickets();
                    });
                });
            }
        } catch (err) {
            tbodyQueues.innerHTML = `<tr><td colspan="9" class="ticket-empty" style="color: #f87171;">Failed to load support queues: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    if (tbodyRules) {
        try {
            const rules = await fetchRoutingRules();
            if (!rules || rules.length === 0) {
                tbodyRules.innerHTML = '<tr><td colspan="6" class="ticket-empty">No routing rules configured.</td></tr>';
            } else {
                tbodyRules.innerHTML = rules.map(r => `
                    <tr>
                        <td style="text-align: center; font-weight: 700; color: #f59e0b;">#${r.evaluationPriority}</td>
                        <td>
                            <code style="color: #38bdf8; font-weight: 600;">${escapeHtml(r.ruleId)}</code>
                            <div style="font-weight: 600; color: #f8fafc; margin-top: 2px;">${escapeHtml(r.name)}</div>
                            <div style="font-size: 11px; color: #94a3b8;">${escapeHtml(r.description || '')}</div>
                        </td>
                        <td><span style="font-size: 11px; padding: 2px 6px; border-radius: 4px; background: #334155; color: #e2e8f0;">${escapeHtml(r.scopeType)}</span></td>
                        <td><code style="color: #10b981; font-weight: 600;">${escapeHtml(r.destinationQueueId)}</code></td>
                        <td><span style="font-size: 11px; color: ${r.stopProcessing ? '#10b981' : '#94a3b8'};">${r.stopProcessing ? 'YES (Halt)' : 'NO (Continue)'}</span></td>
                        <td>
                            <span style="font-size: 11px; padding: 2px 8px; border-radius: 4px; background: ${r.enabled ? 'rgba(16, 185, 129, 0.15)' : 'rgba(239, 68, 68, 0.15)'}; color: ${r.enabled ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                ${r.enabled ? 'ACTIVE' : 'DISABLED'}
                            </span>
                        </td>
                    </tr>
                `).join('');
            }
        } catch (err) {
            tbodyRules.innerHTML = `<tr><td colspan="6" class="ticket-empty" style="color: #f87171;">Failed to load routing rules: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

// Module 32: Modal & Event Setup for Reroute
function setupQueueAndRoutingEvents() {
    const btnOpenReroute = document.getElementById('btn-open-reroute-modal');
    const modalReroute = document.getElementById('modal-ticket-reroute');
    const btnCloseReroute = document.getElementById('btn-close-reroute-modal');
    const btnCancelReroute = document.getElementById('btn-cancel-reroute');
    const formReroute = document.getElementById('form-ticket-reroute');

    const closeRerouteModal = () => {
        if (modalReroute) modalReroute.style.display = 'none';
    };

    if (btnOpenReroute) {
        btnOpenReroute.addEventListener('click', () => {
            if (!activeEditingReference) return;
            const refInput = document.getElementById('reroute-ticket-reference');
            const refDisplay = document.getElementById('reroute-ticket-display');
            const reasonInput = document.getElementById('input-reroute-reason');

            if (refInput) refInput.value = activeEditingReference;
            if (refDisplay) refDisplay.textContent = activeEditingReference;
            if (reasonInput) reasonInput.value = '';

            if (modalReroute) modalReroute.style.display = 'flex';
        });
    }

    if (btnCloseReroute) btnCloseReroute.addEventListener('click', closeRerouteModal);
    if (btnCancelReroute) btnCancelReroute.addEventListener('click', closeRerouteModal);

    if (formReroute) {
        formReroute.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('reroute-ticket-reference').value;
            const targetQueue = document.getElementById('select-target-queue').value;
            const reason = document.getElementById('input-reroute-reason').value.trim();
            const btnSubmit = formReroute.querySelector('button[type="submit"]');

            if (!targetQueue) {
                showAlert('error', 'Please select a destination queue.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Rerouting...';
            }

            try {
                const decision = await manualRerouteTicket(ref, targetQueue, reason);
                showAlert('success', `Ticket <strong>${escapeHtml(ref)}</strong> successfully rerouted to <strong>${escapeHtml(decision.destinationQueueId)}</strong>.`);
                closeRerouteModal();
                if (activeEditingReference === ref) {
                    await openAgentTicketDetail(ref);
                }
                await loadAgentInboxTickets();
                await loadSupportQueuesTab();
            } catch (err) {
                showAlert('error', `Failed to reroute ticket: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Confirm Reroute';
                }
            }
        });
    }
}

// Module 33: Modal & Event Setup for Assignment and Transfer
function setupAssignmentAndTransferEvents() {
    const btnOpenAssign = document.getElementById('btn-open-assign-modal');
    const modalAssign = document.getElementById('modal-ticket-assign');
    const btnCloseAssign = document.getElementById('btn-close-assign-modal');
    const btnCancelAssign = document.getElementById('btn-cancel-assign');
    const formAssign = document.getElementById('form-ticket-assign');
    const btnSubmitUnassign = document.getElementById('btn-submit-unassign');

    const btnOpenTransfer = document.getElementById('btn-open-transfer-modal');
    const modalTransfer = document.getElementById('modal-ticket-transfer');
    const btnCloseTransfer = document.getElementById('btn-close-transfer-modal');
    const btnCancelTransfer = document.getElementById('btn-cancel-transfer');
    const formTransfer = document.getElementById('form-ticket-transfer');
    const selectTransferQueue = document.getElementById('select-transfer-queue');

    let currentTicketAssignment = null;

    const closeAssignModal = () => {
        if (modalAssign) modalAssign.style.display = 'none';
    };

    const closeTransferModal = () => {
        if (modalTransfer) modalTransfer.style.display = 'none';
    };

    const loadAgentsIntoSelect = async (selectEl, queueId, selectedAgentId) => {
        if (!selectEl) return;
        selectEl.innerHTML = '<option value="">-- Loading agents... --</option>';
        try {
            const data = await fetchEligibleAgents(queueId || null);
            const agents = Array.isArray(data) ? data : (data.agents || []);
            if (agents.length === 0) {
                selectEl.innerHTML = '<option value="">-- No eligible agents found --</option>';
                return;
            }
            selectEl.innerHTML = '<option value="">-- Select Eligible Agent --</option>' +
                agents.map(a => `<option value="${a.userId}" ${selectedAgentId && String(a.userId) === String(selectedAgentId) ? 'selected' : ''}>${escapeHtml(a.displayName || a.fullName || a.email)} (${escapeHtml(a.role || 'AGENT')}) - ${escapeHtml(a.email)}</option>`).join('');
        } catch (err) {
            selectEl.innerHTML = `<option value="">-- Error loading agents: ${escapeHtml(err.message)} --</option>`;
        }
    };

    if (btnOpenAssign) {
        btnOpenAssign.addEventListener('click', async () => {
            if (!activeEditingReference) return;
            const refInput = document.getElementById('assign-ticket-reference');
            const refDisplay = document.getElementById('assign-ticket-display');
            const reasonInput = document.getElementById('input-assign-reason');
            const selectAgent = document.getElementById('select-assign-agent');

            if (refInput) refInput.value = activeEditingReference;
            if (refDisplay) refDisplay.textContent = activeEditingReference;
            if (reasonInput) reasonInput.value = '';

            try {
                currentTicketAssignment = await fetchCurrentAssignment(activeEditingReference);
                await loadAgentsIntoSelect(selectAgent, currentTicketAssignment?.queueId, currentTicketAssignment?.assignedAgentId);
            } catch (err) {
                showAlert('error', `Failed to load current assignment: ${escapeHtml(err.message)}`);
            }

            if (modalAssign) modalAssign.style.display = 'flex';
        });
    }

    if (btnCloseAssign) btnCloseAssign.addEventListener('click', closeAssignModal);
    if (btnCancelAssign) btnCancelAssign.addEventListener('click', closeAssignModal);

    if (formAssign) {
        formAssign.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('assign-ticket-reference').value;
            const agentIdVal = document.getElementById('select-assign-agent').value;
            const reason = document.getElementById('input-assign-reason').value.trim();
            const btnSubmit = formAssign.querySelector('button[type="submit"]');

            if (!agentIdVal) {
                showAlert('error', 'Please select an eligible agent to assign.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Assigning...';
            }

            try {
                await assignTicketAgent(ref, parseInt(agentIdVal, 10), reason || null);
                showAlert('success', `Ticket <strong>${escapeHtml(ref)}</strong> successfully assigned.`);
                closeAssignModal();
                if (activeEditingReference === ref) {
                    await openAgentTicketDetail(ref);
                }
                await loadAgentInboxTickets();
            } catch (err) {
                showAlert('error', `Failed to assign ticket: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Confirm Assignment';
                }
            }
        });
    }

    if (btnSubmitUnassign) {
        btnSubmitUnassign.addEventListener('click', async () => {
            const ref = document.getElementById('assign-ticket-reference').value || activeEditingReference;
            if (!ref) return;
            const reason = document.getElementById('input-assign-reason').value.trim() || 'Manual unassignment';

            btnSubmitUnassign.disabled = true;
            btnSubmitUnassign.textContent = 'Unassigning...';

            try {
                await unassignTicketAgent(ref, reason);
                showAlert('success', `Ticket <strong>${escapeHtml(ref)}</strong> successfully unassigned.`);
                closeAssignModal();
                if (activeEditingReference === ref) {
                    await openAgentTicketDetail(ref);
                }
                await loadAgentInboxTickets();
            } catch (err) {
                showAlert('error', `Failed to unassign ticket: ${escapeHtml(err.message)}`);
            } finally {
                btnSubmitUnassign.disabled = false;
                btnSubmitUnassign.textContent = 'Unassign Agent';
            }
        });
    }

    if (btnOpenTransfer) {
        btnOpenTransfer.addEventListener('click', async () => {
            if (!activeEditingReference) return;
            const refInput = document.getElementById('transfer-ticket-reference');
            const refDisplay = document.getElementById('transfer-ticket-display');
            const reasonInput = document.getElementById('input-transfer-reason');
            const handoffInput = document.getElementById('input-transfer-handoff');
            const selectAgent = document.getElementById('select-transfer-agent');

            if (refInput) refInput.value = activeEditingReference;
            if (refDisplay) refDisplay.textContent = activeEditingReference;
            if (reasonInput) reasonInput.value = '';
            if (handoffInput) handoffInput.value = '';
            if (selectTransferQueue) selectTransferQueue.value = '';

            try {
                currentTicketAssignment = await fetchCurrentAssignment(activeEditingReference);
                await loadAgentsIntoSelect(selectAgent, currentTicketAssignment?.queueId, null);
            } catch (err) {
                showAlert('error', `Failed to load current assignment: ${escapeHtml(err.message)}`);
            }

            if (modalTransfer) modalTransfer.style.display = 'flex';
        });
    }

    if (btnCloseTransfer) btnCloseTransfer.addEventListener('click', closeTransferModal);
    if (btnCancelTransfer) btnCancelTransfer.addEventListener('click', closeTransferModal);

    if (selectTransferQueue) {
        selectTransferQueue.addEventListener('change', async () => {
            const chosenQueue = selectTransferQueue.value || currentTicketAssignment?.queueId;
            const selectAgent = document.getElementById('select-transfer-agent');
            await loadAgentsIntoSelect(selectAgent, chosenQueue, null);
        });
    }

    if (formTransfer) {
        formTransfer.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('transfer-ticket-reference').value;
            const targetAgentIdVal = document.getElementById('select-transfer-agent').value;
            const targetQueueId = document.getElementById('select-transfer-queue').value || null;
            const reason = document.getElementById('input-transfer-reason').value.trim();
            const handoffNotes = document.getElementById('input-transfer-handoff').value.trim();
            const btnSubmit = formTransfer.querySelector('button[type="submit"]');

            if (!targetAgentIdVal) {
                showAlert('error', 'Please select a target support specialist.');
                return;
            }
            if (!reason) {
                showAlert('error', 'A transfer reason is required.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Transferring...';
            }

            try {
                await transferTicketAgent(ref, {
                    targetAgentId: parseInt(targetAgentIdVal, 10),
                    targetQueueId: targetQueueId || null,
                    reason,
                    handoffNotes: handoffNotes || null
                });
                showAlert('success', `Ticket <strong>${escapeHtml(ref)}</strong> successfully transferred.`);
                closeTransferModal();
                if (activeEditingReference === ref) {
                    await openAgentTicketDetail(ref);
                }
                await loadAgentInboxTickets();
                await loadSupportQueuesTab();
            } catch (err) {
                showAlert('error', `Failed to transfer ticket: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Execute Transfer';
                }
            }
        });
    }
}

// Module 34: Internal Notes & Private Team Collaboration
async function loadInternalNotesInDrawer(reference) {
    const container = document.getElementById('container-internal-notes-list');
    if (!container) return;

    try {
        const notes = await fetchInternalNotes(reference);
        if (!notes || notes.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 13px; font-style: italic;">No internal team notes recorded yet. Add the first note below.</div>';
            return;
        }

        container.innerHTML = notes.map(note => {
            const repliesHtml = (note.replies || []).map(reply => `
                <div style="margin-left: 20px; margin-top: 8px; padding: 8px 12px; background: rgba(30, 41, 59, 0.7); border-left: 2px solid #fbbf24; border-radius: 4px; font-size: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; color: #94a3b8; margin-bottom: 4px;">
                        <span><strong style="color: #f1f5f9;">${escapeHtml(reply.authorName || 'Staff')}</strong> <span style="font-size: 10px; background: #334155; padding: 1px 5px; border-radius: 3px; color: #38bdf8;">${escapeHtml(reply.authorRole || 'STAFF')}</span></span>
                        <span style="font-size: 11px;">${formatDate(reply.createdAt)}</span>
                    </div>
                    <div style="color: #e2e8f0; white-space: pre-wrap; line-height: 1.4;">${escapeHtml(reply.content)}</div>
                </div>
            `).join('');

            return `
                <div style="background: #1e293b; border: 1px solid #334155; border-radius: 6px; padding: 10px 14px; font-size: 13px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; color: #94a3b8; margin-bottom: 6px;">
                        <span>
                            <strong style="color: #fbbf24;">${escapeHtml(note.authorName || 'Support Specialist')}</strong>
                            <span style="font-size: 10px; background: #334155; padding: 1px 5px; border-radius: 3px; color: #fbbf24; margin-left: 6px;">${escapeHtml(note.authorRole || 'SUPPORT_AGENT')}</span>
                        </span>
                        <span style="font-size: 11px;">${formatDate(note.createdAt)}</span>
                    </div>
                    <div style="color: #f8fafc; white-space: pre-wrap; line-height: 1.4; margin-bottom: 8px;">${escapeHtml(note.content)}</div>
                    
                    ${repliesHtml}

                    <div style="margin-top: 8px; display: flex; justify-content: flex-end;">
                        <button type="button" class="btn-toggle-reply" data-note-id="${note.id}" style="background: transparent; border: none; color: #38bdf8; font-size: 11px; cursor: pointer; text-decoration: underline;">
                            ↳ Reply in Thread
                        </button>
                    </div>

                    <div id="reply-box-${note.id}" style="display: none; margin-top: 8px; padding-top: 8px; border-top: 1px dashed #334155;">
                        <textarea id="reply-input-${note.id}" class="ticket-input" rows="2" placeholder="Write an internal reply to ${escapeHtml(note.authorName)}..." style="font-size: 12px; width: 100%;" required maxlength="4000"></textarea>
                        <div style="display: flex; justify-content: flex-end; gap: 6px; margin-top: 6px;">
                            <button type="button" class="btn-cancel-reply" data-note-id="${note.id}" style="background: #334155; color: #94a3b8; border: none; padding: 3px 8px; border-radius: 4px; font-size: 11px; cursor: pointer;">Cancel</button>
                            <button type="button" class="btn-submit-reply" data-note-id="${note.id}" data-ref="${escapeHtml(note.ticketReference)}" style="background: #0284c7; color: #fff; border: none; padding: 3px 10px; border-radius: 4px; font-size: 11px; cursor: pointer; font-weight: 600;">Post Reply</button>
                        </div>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-toggle-reply').forEach(btn => {
            btn.addEventListener('click', () => {
                const noteId = btn.dataset.noteId;
                const box = document.getElementById(`reply-box-${noteId}`);
                if (box) {
                    box.style.display = box.style.display === 'none' ? 'block' : 'none';
                }
            });
        });

        container.querySelectorAll('.btn-cancel-reply').forEach(btn => {
            btn.addEventListener('click', () => {
                const noteId = btn.dataset.noteId;
                const box = document.getElementById(`reply-box-${noteId}`);
                if (box) box.style.display = 'none';
            });
        });

        container.querySelectorAll('.btn-submit-reply').forEach(btn => {
            btn.addEventListener('click', async () => {
                const noteId = parseInt(btn.dataset.noteId, 10);
                const ref = btn.dataset.ref;
                const input = document.getElementById(`reply-input-${noteId}`);
                const content = input ? input.value.trim() : '';

                if (!content) {
                    showAlert('error', 'Reply content cannot be blank.');
                    return;
                }

                btn.disabled = true;
                btn.textContent = 'Posting...';
                try {
                    await replyToInternalNote(ref, noteId, content);
                    showAlert('success', 'Internal discussion reply posted.');
                    await loadInternalNotesInDrawer(ref);
                } catch (err) {
                    showAlert('error', `Failed to post reply: ${escapeHtml(err.message)}`);
                    btn.disabled = false;
                    btn.textContent = 'Post Reply';
                }
            });
        });

    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 12px;">Failed to load internal notes: ${escapeHtml(err.message)}</div>`;
    }
}

function setupInternalNotesEvents() {
    const formNote = document.getElementById('form-add-internal-note');
    const inputContent = document.getElementById('input-internal-note-content');
    const charCounter = document.getElementById('internal-note-char-counter');
    const btnSubmit = document.getElementById('btn-submit-internal-note');

    if (inputContent && charCounter) {
        inputContent.addEventListener('input', () => {
            const len = inputContent.value.length;
            charCounter.textContent = `${len} / 4000`;
            charCounter.style.color = len > 3800 ? '#f87171' : '#64748b';
        });
    }

    if (formNote) {
        formNote.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activeEditingReference) {
                showAlert('error', 'No active ticket selected.');
                return;
            }

            const content = inputContent ? inputContent.value.trim() : '';
            if (!content) {
                showAlert('error', 'Note content cannot be blank.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Adding Note...';
            }

            try {
                await createInternalNote(activeEditingReference, content);
                showAlert('success', 'Internal note added to case file.');
                if (inputContent) inputContent.value = '';
                if (charCounter) charCounter.textContent = '0 / 4000';
                await loadInternalNotesInDrawer(activeEditingReference);
            } catch (err) {
                showAlert('error', `Failed to add internal note: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Add Internal Note';
                }
            }
        });
    }
}


// ============================================================================
// MODULE 35: AGENT WORKLOAD, AVAILABILITY, SKILLS & RECOMMENDATIONS
// ============================================================================

export function setupWorkloadAndAvailability() {
    const statusSelect = document.getElementById('agent-status-select');
    const statusIndicator = document.getElementById('agent-status-indicator');
    const capacityPill = document.getElementById('agent-capacity-pill');
    const btnRefresh = document.getElementById('btn-refresh-workloads');
    const formEnrollSkill = document.getElementById('form-enroll-skill');
    const btnGetRecommendation = document.getElementById('btn-get-transfer-recommendation');

    if (statusSelect) {
        statusSelect.addEventListener('change', async () => {
            const newStatus = statusSelect.value;
            updateStatusDot(newStatus);
            try {
                const res = await updateMyAvailability(newStatus, 'Updated via status switcher');
                showAlert('success', `Availability status updated to ${newStatus}`);
                if (capacityPill) {
                    capacityPill.textContent = `Workload: ${res.activeTicketsCount}/${res.maxCapacity}`;
                }
                await loadTeamWorkloadAndSkills();
            } catch (err) {
                showAlert('error', `Failed to update availability: ${escapeHtml(err.message)}`);
            }
        });
    }

    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            btnRefresh.disabled = true;
            btnRefresh.textContent = 'Refreshing...';
            try {
                await loadTeamWorkloadAndSkills();
                showAlert('success', 'Team workload and capacity roster refreshed.');
            } finally {
                btnRefresh.disabled = false;
                btnRefresh.textContent = 'Refresh Workloads';
            }
        });
    }

    if (formEnrollSkill) {
        formEnrollSkill.addEventListener('submit', async (e) => {
            e.preventDefault();
            const selectSkill = document.getElementById('select-enroll-skill');
            const selectLevel = document.getElementById('select-enroll-level');
            const skillCode = selectSkill ? selectSkill.value : '';
            const proficiencyLevel = selectLevel ? selectLevel.value : 'INTERMEDIATE';

            if (!skillCode) {
                showAlert('error', 'Please select a skill to enroll.');
                return;
            }

            try {
                await addMySkill(skillCode, proficiencyLevel);
                showAlert('success', `Enrolled in ${skillCode} (${proficiencyLevel}). Awaiting manager verification.`);
                await loadMySkillsList();
                await loadTeamWorkloadAndSkills();
            } catch (err) {
                showAlert('error', `Failed to enroll skill: ${escapeHtml(err.message)}`);
            }
        });
    }

    if (btnGetRecommendation) {
        btnGetRecommendation.addEventListener('click', async () => {
            const ticketRefInput = document.getElementById('transfer-ticket-reference');
            const recommendationBox = document.getElementById('transfer-recommendation-box');
            const selectAgent = document.getElementById('select-transfer-agent');

            if (!ticketRefInput || !ticketRefInput.value) {
                showAlert('error', 'No active ticket reference found for recommendation.');
                return;
            }

            btnGetRecommendation.disabled = true;
            btnGetRecommendation.textContent = 'Evaluating...';

            try {
                const data = await fetchAssignmentRecommendations(ticketRefInput.value);
                if (recommendationBox) {
                    recommendationBox.style.display = 'block';
                    if (data.recommendedAgent && data.recommendedAgent.eligible) {
                        const top = data.recommendedAgent;
                        recommendationBox.innerHTML = `
                            <div style="font-weight: 600; color: #5eead4; margin-bottom: 4px;">
                                🎯 Recommendation: ${escapeHtml(top.displayName)} (Suitability Score: ${top.suitabilityScore}/100)
                            </div>
                            <div style="font-size: 11px; margin-bottom: 6px; line-height: 1.4;">
                                ${escapeHtml(top.scoreExplanation)}
                            </div>
                            <div style="display: flex; gap: 8px; align-items: center;">
                                <span style="font-size: 11px; color: #99f6e4;">Remaining capacity: ${top.remainingCapacity} of ${top.maxCapacity}</span>
                                <button type="button" id="btn-apply-rec" style="margin-left: auto; font-size: 11px; padding: 3px 8px; background: #0d9488; color: #fff; border: 1px solid #14b8a6; border-radius: 4px; cursor: pointer;">
                                    Apply Recommendation
                                </button>
                            </div>
                        `;
                        const btnApply = document.getElementById('btn-apply-rec');
                        if (btnApply && selectAgent) {
                            btnApply.addEventListener('click', () => {
                                selectAgent.value = String(top.agentUserId);
                                showAlert('success', `Selected recommended agent: ${top.displayName}`);
                            });
                        }
                    } else {
                        recommendationBox.innerHTML = `
                            <div style="color: #fde047;">⚠️ ${escapeHtml(data.recommendationReason || 'No eligible agents with remaining capacity found.')}</div>
                        `;
                    }
                }
            } catch (err) {
                showAlert('error', `Failed to generate recommendation: ${escapeHtml(err.message)}`);
            } finally {
                btnGetRecommendation.disabled = false;
                btnGetRecommendation.textContent = '🤖 Get Recommendation';
            }
        });
    }
}

function updateStatusDot(status) {
    const dot = document.getElementById('agent-status-indicator');
    if (!dot) return;
    const st = (status || '').toUpperCase();
    if (st === 'AVAILABLE') dot.style.background = '#10b981';
    else if (st === 'BUSY') dot.style.background = '#f59e0b';
    else if (st === 'AWAY') dot.style.background = '#eab308';
    else dot.style.background = '#64748b';
}

export async function loadTeamWorkloadAndSkills() {
    try {
        // 1. Load Current Agent's Availability
        const myAvail = await fetchMyAvailability();
        const statusSelect = document.getElementById('agent-status-select');
        const capacityPill = document.getElementById('agent-capacity-pill');
        if (statusSelect && myAvail.status) {
            statusSelect.value = myAvail.status.toUpperCase();
            updateStatusDot(myAvail.status);
        }
        if (capacityPill) {
            capacityPill.textContent = `Workload: ${myAvail.activeTicketsCount}/${myAvail.maxCapacity}`;
        }

        // 2. Load Team Workload Summary
        const teamSummary = await fetchTeamWorkload();
        const kpiCapacity = document.getElementById('kpi-team-capacity');
        if (kpiCapacity) {
            kpiCapacity.textContent = `${teamSummary.availableAgents} / ${teamSummary.totalAgents} Avail`;
        }

        const mTotal = document.getElementById('wl-metric-total-agents');
        const mAvail = document.getElementById('wl-metric-available-busy');
        const mActive = document.getElementById('wl-metric-active-tickets');
        const mUtil = document.getElementById('wl-metric-utilization');

        if (mTotal) mTotal.textContent = teamSummary.totalAgents;
        if (mAvail) mAvail.textContent = `${teamSummary.availableAgents} / ${teamSummary.busyAgents}`;
        if (mActive) mActive.textContent = teamSummary.totalAssignedActiveTickets;
        if (mUtil) mUtil.textContent = `${teamSummary.teamUtilizationPercent}%`;

        // 3. Render Agent Workload Table
        renderAgentWorkloadTable(teamSummary.agents || []);

        // 4. Load Skills Catalogue & My Skills
        await loadSkillsCatalogue();
        await loadMySkillsList();

    } catch (e) {
        console.warn('Failed to load team workload and skills:', e);
    }
}

function renderAgentWorkloadTable(agents) {
    const tbody = document.getElementById('tbody-agent-workloads');
    if (!tbody) return;

    if (!agents || agents.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">No active support personnel found.</td></tr>';
        return;
    }

    tbody.innerHTML = agents.map(agent => {
        const status = (agent.status || 'OFFLINE').toUpperCase();
        let statusBadge = '';
        if (status === 'AVAILABLE') {
            statusBadge = `<span class="ticket-badge-pill" style="background: rgba(16, 185, 129, 0.2); color: #10b981;">AVAILABLE</span>`;
        } else if (status === 'BUSY') {
            statusBadge = `<span class="ticket-badge-pill" style="background: rgba(245, 158, 11, 0.2); color: #f59e0b;">BUSY</span>`;
        } else if (status === 'AWAY') {
            statusBadge = `<span class="ticket-badge-pill" style="background: rgba(234, 179, 8, 0.2); color: #eab308;">AWAY</span>`;
        } else {
            statusBadge = `<span class="ticket-badge-pill" style="background: rgba(100, 116, 139, 0.2); color: #94a3b8;">OFFLINE</span>`;
        }

        const utilPercent = agent.utilizationPercent || 0;
        let barColor = '#10b981';
        if (utilPercent > 80) barColor = '#ef4444';
        else if (utilPercent > 60) barColor = '#f59e0b';

        const queueBadges = (agent.assignedQueues || []).length > 0
            ? agent.assignedQueues.map(q => `<span style="font-size: 11px; background: rgba(56, 189, 248, 0.15); color: #38bdf8; padding: 2px 6px; border-radius: 4px; display: inline-block; margin: 1px;">${escapeHtml(q)}</span>`).join(' ')
            : `<span style="color: #64748b; font-size: 11px;">Unassigned</span>`;

        const skillBadges = (agent.skills || []).length > 0
            ? agent.skills.map(s => `<span style="font-size: 11px; background: rgba(168, 85, 247, 0.15); color: #c084fc; padding: 2px 6px; border-radius: 4px; display: inline-block; margin: 1px;">${escapeHtml(s.skillName || s.skillCode)} (${escapeHtml(s.proficiencyLevel)})</span>`).join(' ')
            : `<span style="color: #64748b; font-size: 11px;">None</span>`;

        return `
            <tr>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(agent.displayName)}</div>
                    <div style="font-size: 11px; color: #64748b;">${escapeHtml(agent.role || 'ROLE_SUPPORT_AGENT')}</div>
                </td>
                <td>${statusBadge}</td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${agent.activeTicketCount} / ${agent.maxCapacity} active</div>
                    <div style="width: 100%; max-width: 120px; height: 6px; background: rgba(255,255,255,0.1); border-radius: 3px; margin-top: 4px; overflow: hidden;">
                        <div style="width: ${Math.min(100, utilPercent)}%; height: 100%; background: ${barColor};"></div>
                    </div>
                </td>
                <td style="font-weight: 600; color: ${barColor};">${utilPercent}%</td>
                <td>${queueBadges}</td>
                <td>${skillBadges}</td>
                <td>
                    <div style="display: flex; gap: 4px;">
                        <button type="button" class="btn-mgr-avail ticket-btn-secondary" data-agent-id="${agent.agentUserId}" style="padding: 3px 8px; font-size: 11px; cursor: pointer; border-radius: 4px;">Status</button>
                        <button type="button" class="btn-mgr-cap ticket-btn-secondary" data-agent-id="${agent.agentUserId}" data-curr-cap="${agent.maxCapacity}" style="padding: 3px 8px; font-size: 11px; cursor: pointer; border-radius: 4px;">Capacity</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Wire Manager Actions
    tbody.querySelectorAll('.btn-mgr-avail').forEach(btn => {
        btn.addEventListener('click', async () => {
            const agentId = btn.dataset.agentId;
            const newStatus = prompt('Override Agent Availability (AVAILABLE, BUSY, AWAY, OFFLINE):', 'AVAILABLE');
            if (newStatus) {
                try {
                    await updateAgentAvailability(agentId, newStatus.trim().toUpperCase(), 'Supervisor override');
                    showAlert('success', `Updated agent #${agentId} availability to ${newStatus.trim().toUpperCase()}`);
                    await loadTeamWorkloadAndSkills();
                } catch (e) {
                    showAlert('error', `Failed to update: ${escapeHtml(e.message)}`);
                }
            }
        });
    });

    tbody.querySelectorAll('.btn-mgr-cap').forEach(btn => {
        btn.addEventListener('click', async () => {
            const agentId = btn.dataset.agentId;
            const currCap = btn.dataset.currCap || '5';
            const newCap = prompt(`Update Max Ticket Capacity for Agent #${agentId} (1 to 50):`, currCap);
            if (newCap) {
                try {
                    await updateAgentCapacity(agentId, parseInt(newCap, 10), 'Supervisor workload adjustment');
                    showAlert('success', `Updated agent #${agentId} max capacity to ${newCap}`);
                    await loadTeamWorkloadAndSkills();
                } catch (e) {
                    showAlert('error', `Failed to update: ${escapeHtml(e.message)}`);
                }
            }
        });
    });
}

async function loadSkillsCatalogue() {
    const tbody = document.getElementById('tbody-skills-catalogue');
    const select = document.getElementById('select-enroll-skill');
    if (!tbody && !select) return;

    try {
        const skills = await fetchAvailableSkills();
        if (tbody) {
            if (!skills || skills.length === 0) {
                tbody.innerHTML = '<tr><td colspan="3" class="ticket-empty">No skills defined.</td></tr>';
            } else {
                tbody.innerHTML = skills.map(s => `
                    <tr>
                        <td style="font-family: monospace; font-size: 12px; color: #38bdf8;">${escapeHtml(s.skillCode)}</td>
                        <td>
                            <div style="font-weight: 500; color: #f8fafc;">${escapeHtml(s.skillName)}</div>
                            <div style="font-size: 11px; color: #64748b;">${escapeHtml(s.description || '')}</div>
                        </td>
                        <td><span style="font-size: 11px; color: #94a3b8;">${escapeHtml(s.companyScope || 'GLOBAL')}</span></td>
                    </tr>
                `).join('');
            }
        }

        if (select) {
            const currVal = select.value;
            select.innerHTML = '<option value="">-- Choose Skill --</option>' +
                skills.map(s => `<option value="${escapeHtml(s.skillCode)}">${escapeHtml(s.skillName)}</option>`).join('');
            if (currVal) select.value = currVal;
        }
    } catch (e) {
        console.warn('Failed to load skills catalogue:', e);
    }
}

async function loadMySkillsList() {
    const container = document.getElementById('my-skills-chips');
    if (!container) return;

    try {
        const mySkills = await fetchMySkills();
        if (!mySkills || mySkills.length === 0) {
            container.innerHTML = '<span style="color: #64748b; font-size: 13px;">No skills added yet</span>';
            return;
        }

        container.innerHTML = mySkills.map(s => {
            const isVerified = (s.verificationStatus || '').toUpperCase() === 'VERIFIED';
            const bg = isVerified ? 'rgba(16, 185, 129, 0.15)' : 'rgba(234, 179, 8, 0.15)';
            const fg = isVerified ? '#10b981' : '#eab308';
            return `
                <div style="display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px; background: ${bg}; border: 1px solid ${fg}; border-radius: 16px; font-size: 12px; color: #f8fafc;">
                    <span style="font-weight: 600;">${escapeHtml(s.skillName || s.skillCode)}</span>
                    <span style="font-size: 10px; color: ${fg}; text-transform: uppercase;">[${escapeHtml(s.proficiencyLevel)}]</span>
                    <span style="font-size: 10px; color: ${fg};">(${escapeHtml(s.verificationStatus)})</span>
                </div>
            `;
        }).join('');
    } catch (e) {
        console.warn('Failed to load my skills list:', e);
    }
}


// ============================================================================
// MODULE 36: SUPPORT CONVERSATION & CUSTOMER-VISIBLE MESSAGING (AGENT WORKSPACE)
// ============================================================================

export async function loadConversationInDrawer(reference) {
    const container = document.getElementById('drawer-conversation-messages');
    if (!container) return;

    try {
        const response = await fetchTicketMessages(reference, 0, 50);
        const messages = response.messages || [];

        if (messages.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 13px; font-style: italic;">No customer messages in this thread yet. Send a response to the customer below.</div>';
            return;
        }

        container.innerHTML = messages.map(msg => {
            const isAgent = msg.senderType === 'AGENT';
            const bg = isAgent ? 'rgba(56, 189, 248, 0.1)' : 'rgba(255, 255, 255, 0.05)';
            const border = isAgent ? '1px solid rgba(56, 189, 248, 0.3)' : '1px solid rgba(255, 255, 255, 0.1)';
            const tagColor = isAgent ? '#38bdf8' : '#f59e0b';
            const senderTag = isAgent ? `Support Agent (${escapeHtml(msg.senderName)})` : `Customer (${escapeHtml(msg.senderName)})`;

            return `
                <div style="background: ${bg}; border: ${border}; border-radius: 6px; padding: 10px 12px; font-size: 13px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <span style="font-weight: 600; color: ${tagColor}; font-size: 12px;">${senderTag}</span>
                        <span style="font-size: 11px; color: #94a3b8;">${formatDate(msg.createdAt)}</span>
                    </div>
                    <div style="color: #f1f5f9; white-space: pre-wrap; line-height: 1.45;">${escapeHtml(msg.content)}</div>
                    ${msg.isEdited ? '<div style="font-size: 10px; color: #94a3b8; margin-top: 4px;">(edited)</div>' : ''}
                </div>
            `;
        }).join('');

        container.scrollTop = container.scrollHeight;
    } catch (err) {
        container.innerHTML = `<div style="color: #f87171; font-size: 12px;">Failed to load conversation: ${escapeHtml(err.message)}</div>`;
    }
}

export function setupConversationEvents() {
    const form = document.getElementById('form-agent-reply-customer');
    const input = document.getElementById('input-agent-reply-content');
    const counter = document.getElementById('agent-reply-char-counter');
    const btnSubmit = document.getElementById('btn-submit-agent-reply');

    if (input && counter) {
        input.addEventListener('input', () => {
            const len = input.value.length;
            counter.textContent = `${len} / 5000`;
            counter.style.color = len > 4800 ? '#f87171' : '#64748b';
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activeEditingReference) {
                showAlert('error', 'No active ticket selected.');
                return;
            }

            const content = input ? input.value.trim() : '';
            if (!content) {
                showAlert('error', 'Reply content cannot be blank.');
                return;
            }

            if (btnSubmit) {
                btnSubmit.disabled = true;
                btnSubmit.textContent = 'Sending...';
            }

            try {
                const idempotencyKey = `MSG-AGNT-${Date.now()}-${Math.random().toString(36).substring(2, 8)}`;
                await postTicketMessage(activeEditingReference, content, idempotencyKey);
                showAlert('success', 'Customer reply sent successfully.');
                if (input) input.value = '';
                if (counter) counter.textContent = '0 / 5000';
                await loadConversationInDrawer(activeEditingReference);
            } catch (err) {
                showAlert('error', `Failed to send customer reply: ${escapeHtml(err.message)}`);
            } finally {
                if (btnSubmit) {
                    btnSubmit.disabled = false;
                    btnSubmit.textContent = 'Send Reply to Customer';
                }
            }
        });
    }
}

// Module 37: Agent Workspace Attachments Management
let currentAgentSelectedFile = null;

export async function loadAttachmentsInDrawer(reference) {
    const container = document.getElementById('agent-attachments-list');
    const badge = document.getElementById('badge-agent-attachment-count');
    if (!container) return;

    try {
        const attachments = await fetchTicketAttachments(reference);
        const count = (attachments || []).length;
        if (badge) badge.textContent = `${count} Files`;

        if (!attachments || attachments.length === 0) {
            container.innerHTML = '<div style="color: #94a3b8; font-size: 12px; text-align: center; padding: 10px;">No attachments for this ticket.</div>';
            return;
        }

        container.innerHTML = attachments.map(att => {
            const isInternal = att.visibility === 'INTERNAL' || att.visibility === 'INTERNAL_ONLY';
            const badgeBg = isInternal ? 'rgba(245, 158, 11, 0.2)' : 'rgba(56, 189, 248, 0.2)';
            const badgeColor = isInternal ? '#fbbf24' : '#38bdf8';
            const badgeBorder = isInternal ? '#f59e0b' : '#0284c7';
            const badgeLabel = isInternal ? 'INTERNAL ONLY' : 'PUBLIC — CUSTOMER VISIBLE';
            const safeName = escapeHtml(att.originalFilename);
            const sizeStr = formatAttachmentSize(att.fileSize);

            // Scan status badge
            let scanBadgeBg = '#065f46';
            let scanBadgeColor = '#34d399';
            let scanBadgeBorder = '#059669';
            let scanBadgeLabel = 'CLEAN';

            if (att.status === 'QUARANTINED' || att.scanStatus === 'INFECTED') {
                scanBadgeBg = 'rgba(220, 38, 38, 0.2)';
                scanBadgeColor = '#f87171';
                scanBadgeBorder = '#dc2626';
                scanBadgeLabel = 'QUARANTINED';
            } else if (att.status === 'SCAN_FAILED' || att.scanStatus === 'ERROR' || att.scanStatus === 'TIMEOUT') {
                scanBadgeBg = 'rgba(219, 39, 119, 0.2)';
                scanBadgeColor = '#f472b6';
                scanBadgeBorder = '#db2777';
                scanBadgeLabel = 'SCAN FAILED';
            } else if (att.scanStatus === 'SUSPICIOUS') {
                scanBadgeBg = 'rgba(217, 119, 6, 0.2)';
                scanBadgeColor = '#fbbf24';
                scanBadgeBorder = '#d97706';
                scanBadgeLabel = 'SUSPICIOUS';
            } else if (att.status === 'PENDING_VALIDATION' || att.scanStatus === 'PENDING') {
                scanBadgeBg = 'rgba(37, 99, 235, 0.2)';
                scanBadgeColor = '#60a5fa';
                scanBadgeBorder = '#2563eb';
                scanBadgeLabel = 'SCANNING';
            }

            const canDownload = att.canDownload === true && att.status === 'AVAILABLE' && att.scanStatus === 'CLEAN';
            const downloadDisabledAttr = canDownload ? '' : 'disabled';
            const downloadStyle = canDownload
                ? 'background: #38bdf8; color: #0f172a; border: none; padding: 4px 8px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: pointer;'
                : 'background: #475569; color: #94a3b8; border: none; padding: 4px 8px; border-radius: 4px; font-size: 11px; font-weight: 600; cursor: not-allowed; opacity: 0.6;';
            const downloadTooltip = canDownload ? 'Download attachment' : (att.quarantineReason || 'Quarantined / Scan not verified');

            const sensitiveBadge = att.sensitiveDataDetected ? `
                <span class="badge-sensitive-data" title="Sensitive data detected: ${escapeHtml(att.sensitiveDataCategory || 'Unclassified')}" style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: rgba(168, 85, 247, 0.2); color: #c084fc; border: 1px solid #9333ea; font-weight: 600; white-space: nowrap;">
                    SENSITIVE (${escapeHtml(att.sensitiveDataCategory || 'DETECTED')})
                </span>
            ` : '';

            // Module 40 Integrity & Hold Badges
            const integrityStatus = att.integrityStatus || 'UNVERIFIED';
            const integrityBg = integrityStatus === 'VERIFIED' ? 'rgba(16, 185, 129, 0.2)' : (integrityStatus === 'INTEGRITY_FAILED' ? 'rgba(239, 68, 68, 0.2)' : 'rgba(148, 163, 184, 0.2)');
            const integrityFg = integrityStatus === 'VERIFIED' ? '#10b981' : (integrityStatus === 'INTEGRITY_FAILED' ? '#ef4444' : '#94a3b8');
            const integrityBorder = integrityStatus === 'VERIFIED' ? '#10b981' : (integrityStatus === 'INTEGRITY_FAILED' ? '#ef4444' : '#64748b');
            const integrityBadge = `
                <span class="badge-integrity-status" style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: ${integrityBg}; color: ${integrityFg}; border: 1px solid ${integrityBorder}; font-weight: 600; white-space: nowrap;" title="SHA-256 integrity status">
                    ${integrityStatus}
                </span>
            `;

            const holdBadge = att.retentionHold ? `
                <span class="badge-retention-hold" style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: rgba(244, 63, 94, 0.2); color: #f43f5e; border: 1px solid #f43f5e; font-weight: 700; white-space: nowrap;" title="${escapeHtml(att.retentionHoldReason || 'Retention Hold Active')}">
                    🔒 HOLD
                </span>
            ` : '';

            const rescanBtn = `
                <button type="button" class="btn-agent-rescan-att" data-id="${escapeHtml(att.attachmentId)}" title="Trigger security re-scan" style="background: transparent; border: 1px solid #64748b; color: #cbd5e1; padding: 4px 8px; border-radius: 4px; font-size: 11px; cursor: pointer;">
                    🔄 Rescan
                </button>
            `;

            const evidenceBtn = `
                <button type="button" class="btn-open-attachment-evidence" data-id="${escapeHtml(att.attachmentId)}" data-name="${safeName}" title="View evidence history & verify SHA-256" style="background: rgba(168, 85, 247, 0.15); border: 1px solid #a855f7; color: #d8b4fe; padding: 4px 8px; border-radius: 4px; font-size: 11px; cursor: pointer;">
                    🛡️ Evidence
                </button>
            `;

            return `
                <div style="display: flex; justify-content: space-between; align-items: center; background: #1e293b; border: 1px solid #334155; padding: 8px 12px; border-radius: 6px; font-size: 12px;">
                    <div style="display: flex; align-items: center; gap: 8px; flex: 1; min-width: 0;">
                        <span>📎</span>
                        <div style="display: flex; flex-direction: column; overflow: hidden;">
                            <span style="font-weight: 600; color: #f8fafc; text-overflow: ellipsis; overflow: hidden; white-space: nowrap;">${safeName}</span>
                            <span style="font-size: 11px; color: #94a3b8;">${sizeStr} &bull; Uploaded by ${escapeHtml(att.uploaderName || att.uploaderEmail)}</span>
                        </div>
                    </div>
                    <div style="display: flex; align-items: center; gap: 6px; margin-left: 10px; flex-wrap: wrap;">
                        <span style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: ${badgeBg}; color: ${badgeColor}; border: 1px solid ${badgeBorder}; font-weight: 600; white-space: nowrap;">
                            ${badgeLabel}
                        </span>
                        <span class="badge-scan-status" style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: ${scanBadgeBg}; color: ${scanBadgeColor}; border: 1px solid ${scanBadgeBorder}; font-weight: 600; white-space: nowrap;" title="${escapeHtml(att.scanDetails || att.quarantineReason || '')}">
                            ${scanBadgeLabel}
                        </span>
                        ${sensitiveBadge}
                        ${integrityBadge}
                        ${holdBadge}
                        ${rescanBtn}
                        ${evidenceBtn}
                        <button type="button" class="btn-agent-download-att" data-id="${escapeHtml(att.attachmentId)}" data-name="${escapeHtml(att.sanitizedFilename || att.originalFilename)}" ${downloadDisabledAttr} title="${escapeHtml(downloadTooltip)}" style="${downloadStyle}">
                            Download
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-agent-download-att').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                if (btn.disabled) return;
                const attId = e.currentTarget.getAttribute('data-id');
                const filename = e.currentTarget.getAttribute('data-name');
                try {
                    btn.disabled = true;
                    btn.textContent = '...';
                    const blob = await downloadAttachmentBlob(attId);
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
                    showAlert('error', `Download failed: ${err.message}`);
                } finally {
                    btn.disabled = false;
                    btn.textContent = 'Download';
                }
            });
        });

        container.querySelectorAll('.btn-agent-rescan-att').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const attId = e.currentTarget.getAttribute('data-id');
                try {
                    btn.disabled = true;
                    btn.textContent = 'Scanning...';
                    const updated = await rescanTicketAttachment(attId);
                    showAlert('success', `Attachment rescan complete: ${updated.scanStatus} (${updated.status})`);
                    await loadAttachmentsInDrawer(reference);
                } catch (err) {
                    showAlert('error', `Rescan failed: ${err.message}`);
                    btn.disabled = false;
                    btn.textContent = '🔄 Rescan';
                }
            });
        });

        // Module 40 Evidence Modal Trigger
        container.querySelectorAll('.btn-open-attachment-evidence').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const attId = e.currentTarget.getAttribute('data-id');
                const filename = e.currentTarget.getAttribute('data-name');
                openAttachmentEvidenceModal(attId, filename);
            });
        });
    } catch (err) {
        console.warn('Failed to load attachments in drawer:', err);
        container.innerHTML = '<div style="color: #f87171; font-size: 12px; text-align: center; padding: 10px;">Failed to load case attachments.</div>';
    }
}

export function setupAttachmentEvents() {
    const selectBtn = document.getElementById('btn-agent-select-file');
    const fileInput = document.getElementById('input-agent-attachment-file');
    const filenameLabel = document.getElementById('agent-selected-filename');
    const visibilitySelect = document.getElementById('select-agent-attachment-visibility');
    const uploadBtn = document.getElementById('btn-agent-upload-attachment');

    if (selectBtn && fileInput) {
        selectBtn.addEventListener('click', () => fileInput.click());

        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files.length > 0) {
                const file = fileInput.files[0];
                if (file.size > 10 * 1024 * 1024) {
                    showAlert('error', 'File size exceeds maximum permitted 10MB limit.');
                    fileInput.value = '';
                    currentAgentSelectedFile = null;
                    if (filenameLabel) filenameLabel.textContent = 'No file selected';
                    return;
                }
                currentAgentSelectedFile = file;
                if (filenameLabel) filenameLabel.textContent = `${file.name} (${formatAttachmentSize(file.size)})`;
            }
        });
    }

    if (uploadBtn) {
        uploadBtn.addEventListener('click', async () => {
            if (!activeEditingReference) {
                showAlert('error', 'No active ticket selected in workspace.');
                return;
            }
            if (!currentAgentSelectedFile) {
                showAlert('error', 'Please choose a file to upload first.');
                return;
            }

            const visibility = visibilitySelect ? visibilitySelect.value : 'PUBLIC';
            uploadBtn.disabled = true;
            uploadBtn.textContent = 'Uploading...';

            try {
                await uploadTicketAttachment(
                    activeEditingReference,
                    currentAgentSelectedFile,
                    null,
                    null,
                    visibility
                );
                showAlert('success', `Attachment successfully uploaded as ${visibility}.`);
                // Reset inputs
                if (fileInput) fileInput.value = '';
                if (filenameLabel) filenameLabel.textContent = 'No file selected';
                currentAgentSelectedFile = null;
                // Reload list
                await loadAttachmentsInDrawer(activeEditingReference);
            } catch (err) {
                showAlert('error', `Upload failed: ${escapeHtml(err.message)}`);
            } finally {
                uploadBtn.disabled = false;
                uploadBtn.textContent = 'Upload File';
            }
        });
    }
}

function formatAttachmentSize(bytes) {
    if (!bytes || bytes === 0) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

// =========================================================================
// Module 39: Saved Replies, Response Templates & Contextual Communication
// =========================================================================

let savedRepliesCurrentPage = 0;
let savedRepliesPageSize = 25;
let pickerCurrentTargetContext = 'CUSTOMER_REPLY';
let pickerSelectedTemplate = null;
let pickerResolvedPreviewText = '';

export function setupSavedRepliesEvents() {
    // Tab Search & Filters
    const searchInput = document.getElementById('input-filter-reply-search');
    const catSelect = document.getElementById('select-filter-reply-category');
    const scopeSelect = document.getElementById('select-filter-reply-scope');
    const contextSelect = document.getElementById('select-filter-reply-context');
    const resetBtn = document.getElementById('btn-reset-reply-filters');

    if (searchInput) {
        let debounceTimer;
        searchInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                savedRepliesCurrentPage = 0;
                loadSavedRepliesTable();
            }, 300);
        });
    }

    if (catSelect) catSelect.addEventListener('change', () => { savedRepliesCurrentPage = 0; loadSavedRepliesTable(); });
    if (scopeSelect) scopeSelect.addEventListener('change', () => { savedRepliesCurrentPage = 0; loadSavedRepliesTable(); });
    if (contextSelect) contextSelect.addEventListener('change', () => { savedRepliesCurrentPage = 0; loadSavedRepliesTable(); });

    if (resetBtn) {
        resetBtn.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (catSelect) catSelect.value = '';
            if (scopeSelect) scopeSelect.value = '';
            if (contextSelect) contextSelect.value = '';
            savedRepliesCurrentPage = 0;
            loadSavedRepliesTable();
        });
    }

    // Modal: Create / Edit Template
    const createBtn = document.getElementById('btn-open-create-reply-modal');
    const editorModal = document.getElementById('modal-saved-reply-editor');
    const closeEditorBtn = document.getElementById('btn-close-reply-editor-modal');
    const cancelEditorBtn = document.getElementById('btn-cancel-reply-editor');
    const editorForm = document.getElementById('form-saved-reply-editor');

    if (createBtn) {
        createBtn.addEventListener('click', () => {
            openSavedReplyEditor(null);
        });
    }

    const hideEditor = () => { if (editorModal) editorModal.style.display = 'none'; };
    if (closeEditorBtn) closeEditorBtn.addEventListener('click', hideEditor);
    if (cancelEditorBtn) cancelEditorBtn.addEventListener('click', hideEditor);

    // Placeholder Chip Insert Buttons
    const tokenChips = document.querySelectorAll('.btn-token-insert');
    tokenChips.forEach(chip => {
        chip.addEventListener('click', () => {
            const token = chip.dataset.token;
            const bodyArea = document.getElementById('input-reply-body');
            if (bodyArea && token) {
                const start = bodyArea.selectionStart || bodyArea.value.length;
                const end = bodyArea.selectionEnd || bodyArea.value.length;
                const text = bodyArea.value;
                bodyArea.value = text.substring(0, start) + token + text.substring(end);
                bodyArea.focus();
                bodyArea.selectionStart = bodyArea.selectionEnd = start + token.length;
            }
        });
    });

    if (editorForm) {
        editorForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const templateId = document.getElementById('input-reply-template-id').value;
            const version = parseInt(document.getElementById('input-reply-version').value || '1', 10);
            const name = document.getElementById('input-reply-name').value.trim();
            const category = document.getElementById('input-reply-category').value;
            const visibilityScope = document.getElementById('input-reply-scope').value;
            const communicationContext = document.getElementById('input-reply-context').value;
            const tagsRaw = document.getElementById('input-reply-tags').value.trim();
            const description = document.getElementById('input-reply-description').value.trim();
            const body = document.getElementById('input-reply-body').value;

            const tags = tagsRaw ? tagsRaw.split(',').map(t => t.trim()).filter(Boolean) : [];

            try {
                if (templateId) {
                    await updateSavedReply(templateId, {
                        name,
                        category,
                        visibilityScope,
                        communicationContext,
                        description,
                        body,
                        tags,
                        version
                    });
                    showAlert('success', `Saved reply "${escapeHtml(name)}" updated.`);
                } else {
                    await createSavedReply({
                        name,
                        category,
                        visibilityScope,
                        communicationContext,
                        description,
                        body,
                        tags
                    });
                    showAlert('success', `Saved reply "${escapeHtml(name)}" created.`);
                }
                hideEditor();
                loadSavedRepliesTable();
            } catch (err) {
                showAlert('error', `Failed to save template: ${escapeHtml(err.message)}`);
            }
        });
    }

    // Modal: Template Picker in Composer
    const customerPickerBtn = document.getElementById('btn-open-saved-reply-picker-customer');
    const notePickerBtn = document.getElementById('btn-open-saved-reply-picker-note');
    const pickerModal = document.getElementById('modal-saved-replies-picker');
    const closePickerBtn = document.getElementById('btn-close-reply-picker-modal');
    const cancelPickerBtn = document.getElementById('btn-cancel-reply-picker');
    const confirmInsertBtn = document.getElementById('btn-confirm-insert-reply');

    if (customerPickerBtn) {
        customerPickerBtn.addEventListener('click', () => {
            openSavedRepliesPicker('CUSTOMER_REPLY');
        });
    }

    if (notePickerBtn) {
        notePickerBtn.addEventListener('click', () => {
            openSavedRepliesPicker('INTERNAL_NOTE');
        });
    }

    const hidePicker = () => { if (pickerModal) pickerModal.style.display = 'none'; };
    if (closePickerBtn) closePickerBtn.addEventListener('click', hidePicker);
    if (cancelPickerBtn) cancelPickerBtn.addEventListener('click', hidePicker);

    // Picker filters
    const pickerSearch = document.getElementById('picker-search-input');
    const pickerCategory = document.getElementById('picker-category-filter');
    if (pickerSearch) {
        let pTimer;
        pickerSearch.addEventListener('input', () => {
            clearTimeout(pTimer);
            pTimer = setTimeout(() => { loadPickerTemplatesList(); }, 250);
        });
    }
    if (pickerCategory) {
        pickerCategory.addEventListener('change', () => { loadPickerTemplatesList(); });
    }

    // Insert as Draft (Invariant: Never auto-send)
    if (confirmInsertBtn) {
        confirmInsertBtn.addEventListener('click', async () => {
            if (!pickerResolvedPreviewText && !pickerSelectedTemplate) {
                showAlert('error', 'Please select a response template first.');
                return;
            }

            const textToInsert = pickerResolvedPreviewText || (pickerSelectedTemplate ? pickerSelectedTemplate.body : '');
            let targetArea = null;
            let counterSpan = null;

            if (pickerCurrentTargetContext === 'CUSTOMER_REPLY') {
                targetArea = document.getElementById('input-agent-reply-content');
                counterSpan = document.getElementById('agent-reply-char-counter');
            } else {
                targetArea = document.getElementById('input-internal-note-content');
                counterSpan = document.getElementById('internal-note-char-counter');
            }

            if (!targetArea) {
                showAlert('error', 'Target draft composer not found.');
                return;
            }

            // Append or populate draft
            if (targetArea.value.trim().length > 0) {
                targetArea.value = targetArea.value.trim() + '\n\n' + textToInsert;
            } else {
                targetArea.value = textToInsert;
            }

            // Trigger change / input event for counters
            targetArea.dispatchEvent(new Event('input', { bubbles: true }));
            if (counterSpan) {
                const max = targetArea.getAttribute('maxlength') || '5000';
                counterSpan.textContent = `${targetArea.value.length} / ${max}`;
            }

            // Invariant: Draft insertion only — template usage recorded asynchronously
            if (pickerSelectedTemplate && pickerSelectedTemplate.templateId) {
                recordSavedReplyUsage(pickerSelectedTemplate.templateId).catch(() => {});
            }

            hidePicker();
            showAlert('success', 'Template inserted as draft! Review and edit before sending.');
        });
    }
}

export async function loadSavedRepliesTable() {
    const tbody = document.getElementById('tbody-saved-replies');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">Loading saved replies...</td></tr>';

    const searchInput = document.getElementById('input-filter-reply-search');
    const catSelect = document.getElementById('select-filter-reply-category');
    const scopeSelect = document.getElementById('select-filter-reply-scope');
    const contextSelect = document.getElementById('select-filter-reply-context');

    const params = {
        page: savedRepliesCurrentPage,
        size: savedRepliesPageSize
    };
    if (searchInput && searchInput.value.trim()) params.search = searchInput.value.trim();
    if (catSelect && catSelect.value) params.category = catSelect.value;
    if (scopeSelect && scopeSelect.value) params.visibilityScope = scopeSelect.value;
    if (contextSelect && contextSelect.value) params.communicationContext = contextSelect.value;

    try {
        const response = await fetchSavedReplies(params);
        const items = response.items || [];

        if (items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" class="ticket-empty">No saved replies matching current filters.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(t => {
            const isFav = t.favorite === true;
            const favIcon = isFav ? '★' : '☆';
            const favColor = isFav ? '#fbbf24' : '#64748b';
            const isArchived = t.status === 'ARCHIVED';

            const scopeBadge = renderScopeBadge(t.visibilityScope);
            const contextBadge = renderContextBadge(t.communicationContext);
            const statusBadge = isArchived
                ? '<span style="font-size: 10px; background: rgba(239, 68, 68, 0.2); color: #ef4444; border: 1px solid #ef4444; padding: 2px 6px; border-radius: 4px;">ARCHIVED</span>'
                : '<span style="font-size: 10px; background: rgba(16, 185, 129, 0.2); color: #10b981; border: 1px solid #10b981; padding: 2px 6px; border-radius: 4px;">ACTIVE</span>';

            const tagPills = (t.tags || []).map(tg =>
                `<span style="font-size: 9px; background: #334155; color: #94a3b8; padding: 1px 5px; border-radius: 3px; margin-right: 3px;">#${escapeHtml(tg)}</span>`
            ).join('');

            return `
                <tr>
                    <td style="text-align: center;">
                        <button type="button" class="btn-toggle-fav" data-id="${escapeHtml(t.templateId)}" style="background: transparent; border: none; font-size: 16px; cursor: pointer; color: ${favColor};" title="Toggle Favorite">
                            ${favIcon}
                        </button>
                    </td>
                    <td>
                        <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(t.name)}</div>
                        ${t.description ? `<div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">${escapeHtml(t.description)}</div>` : ''}
                        ${tagPills ? `<div style="margin-top: 4px;">${tagPills}</div>` : ''}
                    </td>
                    <td><span style="font-size: 11px; background: #1e293b; color: #cbd5e1; border: 1px solid #334155; padding: 2px 8px; border-radius: 4px;">${escapeHtml(t.category || 'GENERAL')}</span></td>
                    <td>${scopeBadge}</td>
                    <td>${contextBadge}</td>
                    <td style="font-size: 11px; color: #94a3b8;">${escapeHtml(t.creatorName || 'System')}</td>
                    <td style="font-size: 11px; text-align: center; color: #38bdf8; font-weight: 600;">${t.usageCount || 0}</td>
                    <td>${statusBadge}</td>
                    <td style="text-align: right; white-space: nowrap;">
                        <button type="button" class="ticket-btn-secondary btn-preview-reply" data-id="${escapeHtml(t.templateId)}" style="font-size: 11px; padding: 3px 8px; margin-right: 4px; cursor: pointer;">Preview</button>
                        <button type="button" class="ticket-btn-secondary btn-edit-reply" data-id="${escapeHtml(t.templateId)}" style="font-size: 11px; padding: 3px 8px; margin-right: 4px; cursor: pointer;">Edit</button>
                        ${isArchived
                            ? `<button type="button" class="btn-restore-reply" data-id="${escapeHtml(t.templateId)}" style="font-size: 11px; padding: 3px 8px; background: rgba(16, 185, 129, 0.2); color: #10b981; border: 1px solid #10b981; border-radius: 4px; cursor: pointer;">Restore</button>`
                            : `<button type="button" class="btn-archive-reply" data-id="${escapeHtml(t.templateId)}" style="font-size: 11px; padding: 3px 8px; background: rgba(239, 68, 68, 0.2); color: #ef4444; border: 1px solid #ef4444; border-radius: 4px; cursor: pointer;">Archive</button>`
                        }
                    </td>
                </tr>
            `;
        }).join('');

        // Attach action handlers
        tbody.querySelectorAll('.btn-toggle-fav').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                try {
                    await toggleSavedReplyFavorite(id);
                    loadSavedRepliesTable();
                } catch (err) {
                    showAlert('error', `Favorite toggle failed: ${escapeHtml(err.message)}`);
                }
            });
        });

        tbody.querySelectorAll('.btn-preview-reply').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.dataset.id;
                openSavedReplyPreviewModal(id);
            });
        });

        tbody.querySelectorAll('.btn-edit-reply').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                try {
                    const template = await fetchSavedReplyById(id);
                    openSavedReplyEditor(template);
                } catch (err) {
                    showAlert('error', `Failed to load template for editing: ${escapeHtml(err.message)}`);
                }
            });
        });

        tbody.querySelectorAll('.btn-archive-reply').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                if (!confirm('Are you sure you want to archive this saved reply template?')) return;
                try {
                    await archiveSavedReply(id);
                    showAlert('success', 'Template archived.');
                    loadSavedRepliesTable();
                } catch (err) {
                    showAlert('error', `Failed to archive: ${escapeHtml(err.message)}`);
                }
            });
        });

        tbody.querySelectorAll('.btn-restore-reply').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                try {
                    await restoreSavedReply(id);
                    showAlert('success', 'Template restored.');
                    loadSavedRepliesTable();
                } catch (err) {
                    showAlert('error', `Failed to restore: ${escapeHtml(err.message)}`);
                }
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" class="ticket-empty" style="color: #ef4444;">Failed to load saved replies: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function renderScopeBadge(scope) {
    const s = (scope || 'COMPANY').toUpperCase();
    if (s === 'GLOBAL') {
        return '<span style="font-size: 10px; background: rgba(56, 189, 248, 0.2); color: #38bdf8; border: 1px solid #0284c7; padding: 2px 6px; border-radius: 4px; font-weight: 600;">GLOBAL</span>';
    }
    if (s === 'COMPANY') {
        return '<span style="font-size: 10px; background: rgba(168, 85, 247, 0.2); color: #c084fc; border: 1px solid #a855f7; padding: 2px 6px; border-radius: 4px; font-weight: 600;">COMPANY</span>';
    }
    if (s === 'TEAM') {
        return '<span style="font-size: 10px; background: rgba(16, 185, 129, 0.2); color: #10b981; border: 1px solid #10b981; padding: 2px 6px; border-radius: 4px; font-weight: 600;">TEAM</span>';
    }
    return '<span style="font-size: 10px; background: rgba(245, 158, 11, 0.2); color: #fbbf24; border: 1px solid #f59e0b; padding: 2px 6px; border-radius: 4px; font-weight: 600;">PERSONAL</span>';
}

function renderContextBadge(context) {
    const c = (context || 'CUSTOMER_REPLY').toUpperCase();
    if (c === 'CUSTOMER_REPLY') {
        return '<span style="font-size: 10px; background: rgba(56, 189, 248, 0.15); color: #38bdf8; padding: 2px 6px; border-radius: 4px;">CUSTOMER REPLY</span>';
    }
    if (c === 'INTERNAL_NOTE') {
        return '<span style="font-size: 10px; background: rgba(245, 158, 11, 0.15); color: #fbbf24; padding: 2px 6px; border-radius: 4px;">INTERNAL NOTE</span>';
    }
    return '<span style="font-size: 10px; background: rgba(148, 163, 184, 0.15); color: #cbd5e1; padding: 2px 6px; border-radius: 4px;">BOTH</span>';
}

function openSavedReplyEditor(template) {
    const modal = document.getElementById('modal-saved-reply-editor');
    const title = document.getElementById('modal-reply-editor-title');
    const idInput = document.getElementById('input-reply-template-id');
    const versionInput = document.getElementById('input-reply-version');
    const nameInput = document.getElementById('input-reply-name');
    const catInput = document.getElementById('input-reply-category');
    const scopeInput = document.getElementById('input-reply-scope');
    const contextInput = document.getElementById('input-reply-context');
    const tagsInput = document.getElementById('input-reply-tags');
    const descInput = document.getElementById('input-reply-description');
    const bodyInput = document.getElementById('input-reply-body');

    if (!modal) return;

    if (template) {
        if (title) title.textContent = 'Edit Saved Reply Template';
        if (idInput) idInput.value = template.templateId || '';
        if (versionInput) versionInput.value = template.version || 1;
        if (nameInput) nameInput.value = template.name || '';
        if (catInput) catInput.value = template.category || 'GENERAL';
        if (scopeInput) scopeInput.value = template.visibilityScope || 'COMPANY';
        if (contextInput) contextInput.value = template.communicationContext || 'CUSTOMER_REPLY';
        if (tagsInput) tagsInput.value = (template.tags || []).join(', ');
        if (descInput) descInput.value = template.description || '';
        if (bodyInput) bodyInput.value = template.body || '';
    } else {
        if (title) title.textContent = 'Create Saved Reply Template';
        if (idInput) idInput.value = '';
        if (versionInput) versionInput.value = '1';
        if (nameInput) nameInput.value = '';
        if (catInput) catInput.value = 'GENERAL';
        if (scopeInput) scopeInput.value = 'COMPANY';
        if (contextInput) contextInput.value = 'CUSTOMER_REPLY';
        if (tagsInput) tagsInput.value = '';
        if (descInput) descInput.value = '';
        if (bodyInput) bodyInput.value = '';
    }

    modal.style.display = 'flex';
}

async function openSavedRepliesPicker(targetContext) {
    pickerCurrentTargetContext = targetContext || 'CUSTOMER_REPLY';
    pickerSelectedTemplate = null;
    pickerResolvedPreviewText = '';

    const modal = document.getElementById('modal-saved-replies-picker');
    const badge = document.getElementById('picker-target-badge');
    const refInput = document.getElementById('picker-ticket-reference');
    const confirmBtn = document.getElementById('btn-confirm-insert-reply');
    const previewName = document.getElementById('picker-preview-name');
    const previewScope = document.getElementById('picker-preview-scope');
    const previewText = document.getElementById('picker-preview-text');
    const previewContextInfo = document.getElementById('picker-preview-context-info');

    if (!modal) return;

    if (badge) {
        if (pickerCurrentTargetContext === 'CUSTOMER_REPLY') {
            badge.textContent = 'Customer Reply (Draft)';
            badge.style.background = 'rgba(56, 189, 248, 0.2)';
            badge.style.color = '#38bdf8';
            badge.style.borderColor = '#0284c7';
        } else {
            badge.textContent = 'Internal Note (Draft)';
            badge.style.background = 'rgba(245, 158, 11, 0.2)';
            badge.style.color = '#fbbf24';
            badge.style.borderColor = '#d97706';
        }
    }

    if (refInput) refInput.value = activeEditingReference || '';
    if (confirmBtn) confirmBtn.disabled = true;
    if (previewName) previewName.textContent = 'Select a template from the list';
    if (previewScope) previewScope.textContent = '';
    if (previewText) previewText.value = '';
    if (previewContextInfo) {
        previewContextInfo.textContent = activeEditingReference
            ? `Authoritative ticket context (${activeEditingReference}) will be resolved.`
            : 'No active ticket selected. Placeholders will resolve safely with defaults.';
    }

    modal.style.display = 'flex';
    await loadPickerTemplatesList();
}

async function loadPickerTemplatesList() {
    const listContainer = document.getElementById('picker-templates-list');
    if (!listContainer) return;

    listContainer.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 20px;">Loading templates...</div>';

    const searchInput = document.getElementById('picker-search-input');
    const categorySelect = document.getElementById('picker-category-filter');

    const params = { page: 0, size: 50 };
    if (searchInput && searchInput.value.trim()) params.search = searchInput.value.trim();
    if (categorySelect && categorySelect.value) params.category = categorySelect.value;

    try {
        const response = await fetchSavedReplies(params);
        let items = response.items || [];

        // Exclude internal-only notes from customer reply picker
        if (pickerCurrentTargetContext === 'CUSTOMER_REPLY') {
            items = items.filter(t => t.communicationContext !== 'INTERNAL_NOTE');
        }

        if (items.length === 0) {
            listContainer.innerHTML = '<div style="color: #94a3b8; font-size: 12px; text-align: center; padding: 20px;">No matching templates found for this context.</div>';
            return;
        }

        listContainer.innerHTML = items.map(t => {
            const isFav = t.favorite === true;
            const favIcon = isFav ? '<span style="color: #fbbf24; font-size: 11px;">★</span>' : '';
            return `
                <div class="picker-template-card" data-id="${escapeHtml(t.templateId)}" style="padding: 10px; background: #1e293b; border: 1px solid #334155; border-radius: 4px; cursor: pointer; transition: border-color 0.15s ease;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 2px;">
                        <span style="font-size: 12px; font-weight: 600; color: #f8fafc;">${favIcon} ${escapeHtml(t.name)}</span>
                        <span style="font-size: 9px; color: #94a3b8;">${escapeHtml(t.category || '')}</span>
                    </div>
                    ${t.description ? `<div style="font-size: 11px; color: #94a3b8; line-height: 1.3;">${escapeHtml(t.description)}</div>` : ''}
                    <div style="display: flex; gap: 6px; margin-top: 6px; font-size: 9px;">
                        <span style="color: #38bdf8;">Used ${t.usageCount || 0}x</span>
                        <span style="color: #64748b;">•</span>
                        <span style="color: #94a3b8;">${escapeHtml(t.visibilityScope || 'COMPANY')}</span>
                    </div>
                </div>
            `;
        }).join('');

        // Card click handler
        listContainer.querySelectorAll('.picker-template-card').forEach(card => {
            card.addEventListener('click', async () => {
                listContainer.querySelectorAll('.picker-template-card').forEach(c => {
                    c.style.borderColor = '#334155';
                    c.style.background = '#1e293b';
                });
                card.style.borderColor = '#38bdf8';
                card.style.background = 'rgba(56, 189, 248, 0.08)';

                const templateId = card.dataset.id;
                await selectTemplateForPreview(templateId);
            });
        });

    } catch (err) {
        listContainer.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 15px;">Failed to load templates: ${escapeHtml(err.message)}</div>`;
    }
}

async function selectTemplateForPreview(templateId) {
    const previewName = document.getElementById('picker-preview-name');
    const previewScope = document.getElementById('picker-preview-scope');
    const previewText = document.getElementById('picker-preview-text');
    const previewContextInfo = document.getElementById('picker-preview-context-info');
    const confirmBtn = document.getElementById('btn-confirm-insert-reply');

    if (previewText) previewText.value = 'Resolving ticket context placeholders...';

    try {
        const preview = await previewSavedReply(templateId, {
            ticketReference: activeEditingReference || null,
            targetContext: pickerCurrentTargetContext
        });

        pickerSelectedTemplate = { templateId: preview.templateId, name: preview.templateName };
        pickerResolvedPreviewText = preview.renderedBody || preview.rawBody || '';

        if (previewName) previewName.textContent = preview.templateName || 'Template Preview';
        if (previewScope) previewScope.textContent = preview.contextCompatible ? 'Context: Compatible' : '⚠️ Context Warning';
        if (previewText) previewText.value = pickerResolvedPreviewText;

        if (previewContextInfo) {
            const resolvedCount = (preview.resolvedPlaceholders && Object.keys(preview.resolvedPlaceholders).length) || 0;
            const unresolvedCount = (preview.unresolvedPlaceholders && preview.unresolvedPlaceholders.length) || 0;
            previewContextInfo.innerHTML = `
                <span style="color: #10b981;">✓ ${resolvedCount} placeholder(s) dynamically resolved</span>
                ${unresolvedCount > 0 ? `<span style="color: #f59e0b; margin-left: 8px;">(${unresolvedCount} fallback defaults applied)</span>` : ''}
            `;
        }

        if (confirmBtn) confirmBtn.disabled = false;

    } catch (err) {
        if (previewText) previewText.value = `Preview error: ${escapeHtml(err.message)}`;
        if (confirmBtn) confirmBtn.disabled = true;
    }
}

function openSavedReplyPreviewModal(templateId) {
    openSavedRepliesPicker('CUSTOMER_REPLY');
    setTimeout(() => {
        const card = document.querySelector(`.picker-template-card[data-id="${templateId}"]`);
        if (card) card.click();
    }, 300);
}

// ============================================================================
// MODULE 40: EVIDENCE HISTORY, ATTACHMENT INTEGRITY & SECURE RETENTION POLICIES
// ============================================================================

let currentEvidenceAttachmentId = null;

export function setupEvidenceRetentionEvents() {
    // Evidence Modal Close Handlers
    const closeEvidenceModal = () => {
        const modal = document.getElementById('modal-attachment-evidence');
        if (modal) modal.style.display = 'none';
        currentEvidenceAttachmentId = null;
    };
    const btnCloseEvidence = document.getElementById('btn-close-attachment-evidence-modal');
    const btnCloseEvidenceFooter = document.getElementById('btn-close-evidence-modal-footer');
    if (btnCloseEvidence) btnCloseEvidence.addEventListener('click', closeEvidenceModal);
    if (btnCloseEvidenceFooter) btnCloseEvidenceFooter.addEventListener('click', closeEvidenceModal);

    // Retention Policies Modal Open/Close
    const openPoliciesBtn = document.getElementById('btn-open-retention-policies-modal');
    const closePoliciesBtn = document.getElementById('btn-close-retention-policies-modal');
    const closePoliciesFooter = document.getElementById('btn-close-retention-policies-modal-footer');
    const policiesModal = document.getElementById('modal-retention-policies');

    if (openPoliciesBtn) {
        openPoliciesBtn.addEventListener('click', () => {
            if (policiesModal) {
                policiesModal.style.display = 'flex';
                loadRetentionPoliciesModal();
            }
        });
    }
    const closePoliciesHandler = () => {
        if (policiesModal) policiesModal.style.display = 'none';
    };
    if (closePoliciesBtn) closePoliciesBtn.addEventListener('click', closePoliciesHandler);
    if (closePoliciesFooter) closePoliciesFooter.addEventListener('click', closePoliciesHandler);

    // On-Demand Integrity Verify
    const verifyBtn = document.getElementById('btn-verify-integrity-on-demand');
    if (verifyBtn) {
        verifyBtn.addEventListener('click', async () => {
            if (!currentEvidenceAttachmentId) return;
            const resultMsg = document.getElementById('evidence-integrity-result-msg');
            try {
                verifyBtn.disabled = true;
                verifyBtn.textContent = 'Verifying SHA-256...';
                if (resultMsg) resultMsg.style.display = 'none';

                const response = await verifyAttachmentIntegrityOnDemand(currentEvidenceAttachmentId);
                const badge = document.getElementById('evidence-integrity-badge');
                if (badge) {
                    badge.textContent = response.integrityStatus;
                    badge.style.background = response.matched ? 'rgba(16, 185, 129, 0.2)' : 'rgba(239, 68, 68, 0.2)';
                    badge.style.color = response.matched ? '#10b981' : '#ef4444';
                }
                const verifiedAt = document.getElementById('evidence-verified-at');
                if (verifiedAt) verifiedAt.textContent = formatDate(response.verificationTimestamp);

                if (resultMsg) {
                    resultMsg.style.display = 'block';
                    resultMsg.style.color = response.matched ? '#10b981' : '#ef4444';
                    resultMsg.textContent = response.message || (response.matched ? '✓ Cryptographic checksum verified' : '✖ Integrity mismatch detected! Downloads blocked.');
                }

                // Refresh timeline
                await loadEvidenceTimeline(currentEvidenceAttachmentId);
                // Also refresh attachments in drawer
                if (activeEditingReference) await loadAttachmentsInDrawer(activeEditingReference);
            } catch (err) {
                if (resultMsg) {
                    resultMsg.style.display = 'block';
                    resultMsg.style.color = '#ef4444';
                    resultMsg.textContent = `Verification failed: ${err.message}`;
                }
            } finally {
                verifyBtn.disabled = false;
                verifyBtn.textContent = '🔍 Verify Integrity On-Demand';
            }
        });
    }

    // Hold Apply Form Toggle
    const btnToggleApplyHold = document.getElementById('btn-toggle-apply-hold');
    const containerApplyHold = document.getElementById('container-apply-hold-form');
    const btnCancelApplyHold = document.getElementById('btn-cancel-apply-hold');
    const btnConfirmApplyHold = document.getElementById('btn-confirm-apply-hold');
    const inputHoldReason = document.getElementById('input-hold-reason');

    if (btnToggleApplyHold && containerApplyHold) {
        btnToggleApplyHold.addEventListener('click', () => {
            containerApplyHold.style.display = 'block';
            if (inputHoldReason) inputHoldReason.focus();
        });
    }
    if (btnCancelApplyHold && containerApplyHold) {
        btnCancelApplyHold.addEventListener('click', () => {
            containerApplyHold.style.display = 'none';
            if (inputHoldReason) inputHoldReason.value = '';
        });
    }
    if (btnConfirmApplyHold) {
        btnConfirmApplyHold.addEventListener('click', async () => {
            if (!currentEvidenceAttachmentId) return;
            const reason = inputHoldReason ? inputHoldReason.value.trim() : '';
            if (!reason) {
                showAlert('error', 'Hold reason is required.');
                return;
            }
            try {
                btnConfirmApplyHold.disabled = true;
                await applyAttachmentRetentionHold(currentEvidenceAttachmentId, reason);
                showAlert('success', 'Retention hold applied successfully.');
                if (containerApplyHold) containerApplyHold.style.display = 'none';
                if (inputHoldReason) inputHoldReason.value = '';
                await openAttachmentEvidenceModal(currentEvidenceAttachmentId);
                if (activeEditingReference) await loadAttachmentsInDrawer(activeEditingReference);
            } catch (err) {
                showAlert('error', `Failed to apply retention hold: ${err.message}`);
            } finally {
                btnConfirmApplyHold.disabled = false;
            }
        });
    }

    // Remove Hold Handler
    const btnRemoveHold = document.getElementById('btn-remove-hold');
    if (btnRemoveHold) {
        btnRemoveHold.addEventListener('click', async () => {
            if (!currentEvidenceAttachmentId) return;
            const reason = prompt('Please enter justification for releasing this retention hold:');
            if (reason === null) return;
            try {
                btnRemoveHold.disabled = true;
                await removeAttachmentRetentionHold(currentEvidenceAttachmentId, reason || 'Released by authorized agent');
                showAlert('success', 'Retention hold released successfully.');
                await openAttachmentEvidenceModal(currentEvidenceAttachmentId);
                if (activeEditingReference) await loadAttachmentsInDrawer(activeEditingReference);
            } catch (err) {
                showAlert('error', `Failed to release hold: ${err.message}`);
            } finally {
                btnRemoveHold.disabled = false;
            }
        });
    }

    // Run Retention Evaluation
    const btnRunEval = document.getElementById('btn-run-retention-evaluation');
    if (btnRunEval) {
        btnRunEval.addEventListener('click', async () => {
            const banner = document.getElementById('retention-evaluation-status-banner');
            try {
                btnRunEval.disabled = true;
                btnRunEval.textContent = 'Evaluating Expiry...';
                const result = await evaluateRetentionExpiry(100);
                if (banner) {
                    banner.style.display = 'block';
                    banner.innerHTML = `<strong>Batch Completed:</strong> Processed ${result.processedCount} records (${result.expiredAndDeletedCount} expired, ${result.heldOrProtectedCount} preserved under hold/quarantine, ${result.failedCount} failures).`;
                }
            } catch (err) {
                if (banner) {
                    banner.style.display = 'block';
                    banner.style.background = 'rgba(239, 68, 68, 0.1)';
                    banner.style.borderColor = '#ef4444';
                    banner.style.color = '#ef4444';
                    banner.textContent = `Evaluation failed: ${err.message}`;
                }
            } finally {
                btnRunEval.disabled = false;
                btnRunEval.textContent = '⚡ Run Bounded Expiry Evaluation';
            }
        });
    }

    // Create Retention Policy Form
    const createPolicyForm = document.getElementById('form-create-retention-policy');
    if (createPolicyForm) {
        createPolicyForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('input-new-policy-name')?.value.trim();
            const scope = document.getElementById('select-new-policy-scope')?.value;
            const scopeTarget = document.getElementById('input-new-policy-target')?.value.trim() || '*';
            const days = parseInt(document.getElementById('input-new-policy-days')?.value, 10) || 365;

            if (!name) return;

            try {
                await createRetentionPolicy({
                    name,
                    scope,
                    scopeTarget,
                    retentionPeriodDays: days,
                    actionOnExpiry: 'DELETE'
                });
                showAlert('success', `Policy "${name}" created successfully.`);
                createPolicyForm.reset();
                await loadRetentionPoliciesModal();
            } catch (err) {
                showAlert('error', `Failed to create policy: ${err.message}`);
            }
        });
    }
}

export async function openAttachmentEvidenceModal(attachmentId, filename = null) {
    const modal = document.getElementById('modal-attachment-evidence');
    if (!modal) return;

    currentEvidenceAttachmentId = attachmentId;
    modal.style.display = 'flex';

    const idLabel = document.getElementById('evidence-modal-attachment-id');
    const nameLabel = document.getElementById('evidence-modal-filename');
    if (idLabel) idLabel.textContent = attachmentId;
    if (nameLabel && filename) nameLabel.textContent = filename;

    const resultMsg = document.getElementById('evidence-integrity-result-msg');
    if (resultMsg) resultMsg.style.display = 'none';

    // Fetch retention & integrity details
    try {
        const retention = await fetchAttachmentRetentionDetails(attachmentId);
        if (nameLabel && retention.sanitizedFilename) {
            nameLabel.textContent = retention.sanitizedFilename;
        }

        // Integrity Card
        const badge = document.getElementById('evidence-integrity-badge');
        if (badge) {
            badge.textContent = retention.integrityStatus || 'UNVERIFIED';
            badge.style.background = retention.integrityStatus === 'VERIFIED' ? 'rgba(16, 185, 129, 0.2)' : (retention.integrityStatus === 'INTEGRITY_FAILED' ? 'rgba(239, 68, 68, 0.2)' : 'rgba(148, 163, 184, 0.2)');
            badge.style.color = retention.integrityStatus === 'VERIFIED' ? '#10b981' : (retention.integrityStatus === 'INTEGRITY_FAILED' ? '#ef4444' : '#94a3b8');
        }
        const expChecksum = document.getElementById('evidence-expected-checksum');
        if (expChecksum) expChecksum.textContent = retention.expectedSha256 || 'Pending initial calculation';

        const verifiedAt = document.getElementById('evidence-verified-at');
        if (verifiedAt) verifiedAt.textContent = retention.integrityVerifiedAt ? formatDate(retention.integrityVerifiedAt) : 'Never';

        // Retention Card
        const holdBadge = document.getElementById('evidence-hold-badge');
        const holdDetails = document.getElementById('evidence-hold-details');
        const holdReasonText = document.getElementById('evidence-hold-reason-text');
        const btnToggleApplyHold = document.getElementById('btn-toggle-apply-hold');
        const btnRemoveHold = document.getElementById('btn-remove-hold');

        if (holdBadge) {
            if (retention.retentionHold) {
                holdBadge.textContent = '🔒 HOLD ACTIVE';
                holdBadge.style.background = 'rgba(244, 63, 94, 0.2)';
                holdBadge.style.color = '#f43f5e';
            } else {
                holdBadge.textContent = 'NO HOLD';
                holdBadge.style.background = 'rgba(148, 163, 184, 0.2)';
                holdBadge.style.color = '#94a3b8';
            }
        }

        const polName = document.getElementById('evidence-retention-policy-name');
        if (polName) polName.textContent = retention.retentionPolicyName ? `${retention.retentionPolicyName} (${retention.retentionPeriodDays} days)` : 'Standard Global Policy (365 days)';

        const deadline = document.getElementById('evidence-retention-deadline');
        if (deadline) deadline.textContent = retention.retentionDeadline ? formatDate(retention.retentionDeadline) : 'Not Scheduled';

        if (retention.retentionHold) {
            if (holdDetails) holdDetails.style.display = 'block';
            if (holdReasonText) holdReasonText.textContent = retention.retentionHoldReason || 'No reason specified';
            if (btnToggleApplyHold) btnToggleApplyHold.style.display = 'none';
            if (btnRemoveHold) btnRemoveHold.style.display = 'inline-block';
        } else {
            if (holdDetails) holdDetails.style.display = 'none';
            if (btnToggleApplyHold) btnToggleApplyHold.style.display = 'inline-block';
            if (btnRemoveHold) btnRemoveHold.style.display = 'none';
        }

    } catch (err) {
        console.warn('Failed to load retention details:', err);
    }

    // Load timeline
    await loadEvidenceTimeline(attachmentId);
}

async function loadEvidenceTimeline(attachmentId) {
    const container = document.getElementById('container-evidence-events-timeline');
    if (!container) return;

    try {
        const events = await fetchAttachmentEvidence(attachmentId);
        if (!events || events.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 20px;">No evidence records found for this attachment.</div>';
            return;
        }

        container.innerHTML = events.map(ev => {
            const isFailure = ev.outcome === 'FAILURE' || ev.eventType.includes('FAILED') || ev.eventType.includes('MISMATCH');
            const bg = isFailure ? 'rgba(239, 68, 68, 0.1)' : 'rgba(30, 41, 59, 0.6)';
            const border = isFailure ? '1px solid #ef4444' : '1px solid #334155';
            const icon = isFailure ? '⚠️' : (ev.eventType.includes('HOLD') ? '🔒' : '✓');

            return `
                <div style="background: ${bg}; border: ${border}; border-radius: 4px; padding: 8px 10px; font-size: 11px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                        <span style="font-weight: 700; color: #f8fafc; display: flex; align-items: center; gap: 4px;">
                            <span>${icon}</span>
                            <span>${escapeHtml(ev.eventType)}</span>
                            <span style="font-size: 9px; padding: 1px 4px; border-radius: 3px; background: rgba(56, 189, 248, 0.2); color: #38bdf8;">${escapeHtml(ev.actorType || 'SYSTEM')}</span>
                        </span>
                        <span style="color: #94a3b8; font-size: 10px;">${formatDate(ev.eventTimestamp || ev.createdAt)}</span>
                    </div>
                    <div style="color: #cbd5e1; line-height: 1.4;">${escapeHtml(ev.details || ev.reasonCode || 'No extra metadata')}</div>
                    ${ev.actorName || ev.actorEmail ? `<div style="font-size: 10px; color: #64748b; margin-top: 2px;">Actor: ${escapeHtml(ev.actorName || ev.actorEmail)} (${escapeHtml(ev.actorRole || 'System')})</div>` : ''}
                </div>
            `;
        }).join('');

    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Error loading evidence: ${escapeHtml(err.message)}</div>`;
    }
}

async function loadRetentionPoliciesModal() {
    const container = document.getElementById('container-retention-policies-list');
    if (!container) return;

    try {
        const policies = await fetchRetentionPolicies();
        if (!policies || policies.length === 0) {
            container.innerHTML = '<div style="color: #64748b; font-size: 12px; text-align: center; padding: 20px;">No retention policies configured.</div>';
            return;
        }

        container.innerHTML = policies.map(p => {
            const scopeBg = p.scope === 'COMPANY' ? 'rgba(168, 85, 247, 0.2)' : (p.scope === 'CATEGORY' ? 'rgba(56, 189, 248, 0.2)' : 'rgba(16, 185, 129, 0.2)');
            const scopeFg = p.scope === 'COMPANY' ? '#c084fc' : (p.scope === 'CATEGORY' ? '#38bdf8' : '#10b981');

            return `
                <div style="display: flex; justify-content: space-between; align-items: center; background: #1e293b; border: 1px solid #334155; padding: 8px 12px; border-radius: 6px; font-size: 12px;">
                    <div>
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <span style="font-weight: 600; color: #f8fafc;">${escapeHtml(p.name)}</span>
                            <span style="font-size: 10px; padding: 1px 6px; border-radius: 4px; background: ${scopeBg}; color: ${scopeFg}; font-weight: 700;">${escapeHtml(p.scope)}</span>
                            <span style="font-size: 11px; color: #94a3b8;">(Target: ${escapeHtml(p.scopeTarget)})</span>
                        </div>
                        <div style="font-size: 11px; color: #64748b; margin-top: 2px;">
                            ${escapeHtml(p.description || 'Configured retention policy')}
                        </div>
                    </div>
                    <div style="text-align: right;">
                        <span style="font-size: 13px; font-weight: 700; color: #fbbf24;">${p.retentionPeriodDays} days</span>
                        <div style="font-size: 10px; color: #94a3b8;">Action: ${escapeHtml(p.actionOnExpiry || 'DELETE')}</div>
                    </div>
                </div>
            `;
        }).join('');

    } catch (err) {
        container.innerHTML = `<div style="color: #ef4444; font-size: 12px; padding: 10px;">Failed to load policies: ${escapeHtml(err.message)}</div>`;
    }
}

// ============================================================================
// MODULE SRUI-09 & SRUI-16: SUPPORT TEAMS & GOVERNANCE
// ============================================================================

let currentSelectedSupportTeamId = null;

export function setupSupportTeamsEvents() {
    const btnRefresh = document.getElementById('btn-refresh-support-teams');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            btnRefresh.textContent = 'Refreshing...';
            try {
                await loadSupportTeamsTab();
                showAlert('success', 'Support teams and governance roster refreshed.');
            } finally {
                btnRefresh.textContent = 'Refresh Teams';
            }
        });
    }
}

export async function loadSupportTeamsTab() {
    await loadSupportTeamsSummary();
    await loadSupportTeamsTable();
}

async function loadSupportTeamsSummary() {
    const kpiTotal = document.getElementById('teams-kpi-total');
    const kpiMembers = document.getElementById('teams-kpi-members');
    const kpiSpecialists = document.getElementById('teams-kpi-specialists');
    const kpiScope = document.getElementById('teams-kpi-scope');

    try {
        const summary = await fetchSupportTeamsSummary();
        if (kpiTotal) kpiTotal.textContent = summary.totalTeams || 0;
        if (kpiMembers) kpiMembers.textContent = summary.totalMembers || 0;
        if (kpiSpecialists) kpiSpecialists.textContent = summary.specialistTeams || 0;
        if (kpiScope) kpiScope.textContent = `${summary.globalTeams || 0} Global / ${summary.companyScopedTeams || 0} Company`;
    } catch (err) {
        console.warn('Failed to load support teams summary:', err);
    }
}

async function loadSupportTeamsTable() {
    const tbody = document.getElementById('tbody-support-teams');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">Loading support teams...</td></tr>';

    try {
        const teams = await fetchSupportTeams();
        if (!teams || teams.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="ticket-empty">No support teams configured yet.</td></tr>';
            return;
        }

        tbody.innerHTML = teams.map(t => {
            const statusColor = t.status === 'ACTIVE' ? '#10b981' : '#f59e0b';
            const scopeColor = t.scopeType === 'GLOBAL' ? '#38bdf8' : '#c084fc';
            return `
                <tr class="support-team-row" data-team-id="${escapeHtml(t.teamId)}" style="cursor: pointer;">
                    <td><span style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(t.teamId)}</span></td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(t.name)}</td>
                    <td style="color: #cbd5e1;">${escapeHtml(t.department || '-')}</td>
                    <td><span style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: rgba(56, 189, 248, 0.15); color: ${scopeColor}; font-weight: 700;">${escapeHtml(t.scopeType || 'GLOBAL')}</span></td>
                    <td style="color: #94a3b8;">${t.maxCapacity || '-'}</td>
                    <td><span style="font-size: 11px; font-weight: 600; color: ${statusColor};">● ${escapeHtml(t.status)}</span></td>
                    <td style="color: #38bdf8; font-weight: 600;">${t.memberCount || 0} members</td>
                    <td>
                        <button type="button" class="btn-view-team-members ticket-btn-secondary" data-team-id="${escapeHtml(t.teamId)}" style="padding: 3px 8px; font-size: 11px;">View Members</button>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-view-team-members').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const teamId = btn.dataset.teamId;
                const team = teams.find(t => t.teamId === teamId);
                selectSupportTeam(team);
            });
        });

        tbody.querySelectorAll('.support-team-row').forEach(row => {
            row.addEventListener('click', () => {
                const teamId = row.dataset.teamId;
                const team = teams.find(t => t.teamId === teamId);
                selectSupportTeam(team);
            });
        });

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="ticket-empty" style="color: #ef4444;">Failed to load teams: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function selectSupportTeam(team) {
    if (!team) return;
    currentSelectedSupportTeamId = team.teamId;

    const card = document.getElementById('card-team-members');
    const nameLabel = document.getElementById('label-selected-team-name');
    const descLabel = document.getElementById('label-selected-team-desc');
    const scopeBadge = document.getElementById('badge-selected-team-scope');
    const tbody = document.getElementById('tbody-team-members');

    if (card) card.style.display = 'block';
    if (nameLabel) nameLabel.textContent = team.name || team.teamId;
    if (descLabel) descLabel.textContent = team.description || `Department: ${team.department || 'Support'}`;
    if (scopeBadge) scopeBadge.textContent = `${team.scopeType} SCOPE`;

    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">Loading members...</td></tr>';

    try {
        const members = await fetchSupportTeamMembers(team.teamId);
        if (!members || members.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="ticket-empty">No members assigned to this team yet.</td></tr>';
            return;
        }

        tbody.innerHTML = members.map(m => {
            const statusColor = m.status === 'ACTIVE' ? '#10b981' : '#64748b';
            const roleColor = (m.teamRole || '').toUpperCase() === 'LEAD' ? '#f59e0b' : '#38bdf8';
            return `
                <tr>
                    <td style="font-family: monospace; color: #94a3b8;">${m.userId}</td>
                    <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(m.memberName || `User #${m.userId}`)}</td>
                    <td style="color: #cbd5e1;">${escapeHtml(m.memberEmail || '-')}</td>
                    <td><span style="font-size: 10px; padding: 2px 6px; border-radius: 4px; background: rgba(245, 158, 11, 0.15); color: ${roleColor}; font-weight: 700;">${escapeHtml(m.teamRole || 'MEMBER')}</span></td>
                    <td><span style="font-size: 11px; font-weight: 600; color: ${statusColor};">● ${escapeHtml(m.status)}</span></td>
                    <td style="color: #64748b; font-size: 11px;">${formatDate(m.joinedAt)}</td>
                    <td>
                        <span style="color: #94a3b8; font-size: 11px;">Active</span>
                    </td>
                </tr>
            `;
        }).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="ticket-empty" style="color: #ef4444;">Failed to load team members: ${escapeHtml(err.message)}</td></tr>`;
    }
}



