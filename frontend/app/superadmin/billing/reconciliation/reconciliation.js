/**
 * HirrApp — Module 55 Financial Reconciliation, Exception Queue & Operational Reporting Engine
 * Super Admin Frontend Controller
 */

(function () {
    'use strict';

    // State
    const state = {
        currentTab: 'overview',
        queuePage: 0,
        queueSize: 20,
        runsPage: 0,
        runsSize: 15,
        filters: {
            category: '',
            severity: '',
            status: '',
            search: ''
        },
        selectedDiscrepancy: null,
        activePreview: null,
        currentUser: null
    };

    // DOM Elements
    const elements = {
        // Tab buttons
        tabOverview: document.getElementById('tab-overview'),
        tabQueue: document.getElementById('tab-queue'),
        tabRuns: document.getElementById('tab-runs'),
        tabReports: document.getElementById('tab-reports'),

        // Panels
        paneOverview: document.getElementById('pane-overview'),
        paneQueue: document.getElementById('pane-queue'),
        paneRuns: document.getElementById('pane-runs'),
        paneReports: document.getElementById('pane-reports'),

        // KPI elements
        kpiOpenExceptions: document.getElementById('kpi-open-exceptions'),
        kpiCritical: document.getElementById('kpi-critical'),
        kpiSlaBreaches: document.getElementById('kpi-sla-breaches'),
        kpiUnresolvedPayments: document.getElementById('kpi-unresolved-payments'),
        kpiLastRunStatus: document.getElementById('kpi-last-run-status'),
        kpiProviderStatus: document.getElementById('kpi-provider-status'),

        // Badges in tabs
        badgeOpenQueue: document.getElementById('badge-open-queue'),
        badgeSlaBreaches: document.getElementById('badge-sla-breaches'),

        // Queue
        queueTableBody: document.getElementById('queue-table-body'),
        queuePaginationText: document.getElementById('queue-pagination-text'),
        btnQueuePrev: document.getElementById('btn-queue-prev'),
        btnQueueNext: document.getElementById('btn-queue-next'),
        filterCategory: document.getElementById('filter-category'),
        filterSeverity: document.getElementById('filter-severity'),
        filterStatus: document.getElementById('filter-status'),
        inputSearch: document.getElementById('input-search'),
        btnApplyFilters: document.getElementById('btn-apply-filters'),
        btnResetFilters: document.getElementById('btn-reset-filters'),
        btnExportCsv: document.getElementById('btn-export-csv'),

        // Runs
        runsTableBody: document.getElementById('runs-table-body'),
        runsPaginationText: document.getElementById('runs-pagination-text'),
        btnRunsPrev: document.getElementById('btn-runs-prev'),
        btnRunsNext: document.getElementById('btn-runs-next'),
        btnNewRun: document.getElementById('btn-new-run'),

        // Modals
        modalNewRun: document.getElementById('modal-new-run'),
        formNewRun: document.getElementById('form-new-run'),
        modalDetails: document.getElementById('modal-details'),
        modalPreview: document.getElementById('modal-preview'),
        modalTriage: document.getElementById('modal-triage'),
        modalSuppress: document.getElementById('modal-suppress'),

        // Details drawer content
        detailsRef: document.getElementById('details-ref'),
        detailsBadgeCategory: document.getElementById('details-badge-category'),
        detailsBadgeSeverity: document.getElementById('details-badge-severity'),
        detailsBadgeStatus: document.getElementById('details-badge-status'),
        detailsFingerprint: document.getElementById('details-fingerprint'),
        detailsSummary: document.getElementById('details-summary'),
        detailsDetectionRule: document.getElementById('details-detection-rule'),
        detailsEntity: document.getElementById('details-entity'),
        detailsAmount: document.getElementById('details-amount'),
        detailsOccurrences: document.getElementById('details-occurrences'),
        detailsFirstSeen: document.getElementById('details-first-seen'),
        detailsLastSeen: document.getElementById('details-last-seen'),
        detailsSla: document.getElementById('details-sla'),
        detailsAssignee: document.getElementById('details-assignee'),
        detailsRecommendedAction: document.getElementById('details-recommended-action'),
        detailsRawJson: document.getElementById('details-raw-json'),
        notesThread: document.getElementById('notes-thread'),
        inputNewNote: document.getElementById('input-new-note'),
        btnAddNote: document.getElementById('btn-add-note'),
        btnActionTriage: document.getElementById('btn-action-triage'),
        btnActionSuppress: document.getElementById('btn-action-suppress'),
        btnActionRemediate: document.getElementById('btn-action-remediate'),

        // Preview & Approval Modal
        previewRef: document.getElementById('preview-ref'),
        previewOperation: document.getElementById('preview-operation'),
        previewTarget: document.getElementById('preview-target'),
        previewEffect: document.getElementById('preview-effect'),
        previewRisks: document.getElementById('preview-risks'),
        previewPermission: document.getElementById('preview-permission'),
        previewIdempotency: document.getElementById('preview-idempotency'),
        previewProviderContact: document.getElementById('preview-provider-contact'),
        previewApprovalNeeded: document.getElementById('preview-approval-needed'),
        previewWarningBox: document.getElementById('preview-warning-box'),
        previewWarningText: document.getElementById('preview-warning-text'),
        previewDiffJson: document.getElementById('preview-diff-json'),
        btnApproveRemediation: document.getElementById('btn-approve-remediation'),
        btnExecuteRemediation: document.getElementById('btn-execute-remediation'),

        // Toast Container
        toastContainer: document.getElementById('toast-container')
    };

    // Helper: Toast Notification
    function showToast(message, type = 'success') {
        if (!elements.toastContainer) return;
        const toast = document.createElement('div');
        toast.className = `rec-toast ${type}`;
        toast.innerHTML = `<span>${escapeHtml(message)}</span>`;
        elements.toastContainer.appendChild(toast);
        setTimeout(() => {
            toast.remove();
        }, 4000);
    }

    // Helper: Escape HTML
    function escapeHtml(text) {
        if (text === null || text === undefined) return '';
        return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Helper: Format Date
    function formatDate(dateStr) {
        if (!dateStr) return '—';
        try {
            const d = new Date(dateStr);
            return d.toLocaleString('en-US', {
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch (e) {
            return dateStr;
        }
    }

    // Identify current user from storage or token
    function initUser() {
        try {
            const raw = localStorage.getItem('user') || localStorage.getItem('hyrrapp_user');
            if (raw) {
                const u = JSON.parse(raw);
                state.currentUser = u.email || u.username || 'superadmin@hyrrapp.internal';
            } else {
                state.currentUser = 'superadmin@hyrrapp.internal';
            }
        } catch (e) {
            state.currentUser = 'superadmin@hyrrapp.internal';
        }
    }

    // Switch Tabs
    function setTab(tabName) {
        state.currentTab = tabName;
        [elements.tabOverview, elements.tabQueue, elements.tabRuns, elements.tabReports].forEach(tab => {
            if (tab) tab.classList.remove('active');
        });
        [elements.paneOverview, elements.paneQueue, elements.paneRuns, elements.paneReports].forEach(pane => {
            if (pane) pane.classList.remove('active');
        });

        if (tabName === 'overview') {
            elements.tabOverview.classList.add('active');
            elements.paneOverview.classList.add('active');
            loadOverview();
        } else if (tabName === 'queue') {
            elements.tabQueue.classList.add('active');
            elements.paneQueue.classList.add('active');
            loadQueue();
        } else if (tabName === 'runs') {
            elements.tabRuns.classList.add('active');
            elements.paneRuns.classList.add('active');
            loadRuns();
        } else if (tabName === 'reports') {
            elements.tabReports.classList.add('active');
            elements.paneReports.classList.add('active');
            loadReports();
        }
    }

    // =========================================================================
    // 1. Overview Tab
    // =========================================================================
    async function loadOverview() {
        try {
            const data = await window.ReconciliationApi.getOverview();
            if (!data) return;

            if (elements.kpiOpenExceptions) elements.kpiOpenExceptions.textContent = data.openExceptionsCount || 0;
            if (elements.kpiCritical) elements.kpiCritical.textContent = data.criticalExceptionsCount || 0;
            if (elements.kpiSlaBreaches) elements.kpiSlaBreaches.textContent = data.slaBreachesCount || 0;
            if (elements.kpiUnresolvedPayments) elements.kpiUnresolvedPayments.textContent = data.unresolvedPaymentsCount || 0;
            if (elements.kpiLastRunStatus) {
                elements.kpiLastRunStatus.textContent = data.latestRunStatus || 'NONE';
            }
            if (elements.kpiProviderStatus) {
                elements.kpiProviderStatus.textContent = data.providerAvailable ? 'CONNECTED' : 'DEGRADED';
                elements.kpiProviderStatus.style.color = data.providerAvailable ? '#10B981' : '#F59E0B';
            }

            if (elements.badgeOpenQueue) elements.badgeOpenQueue.textContent = data.openExceptionsCount || 0;
            if (elements.badgeSlaBreaches) elements.badgeSlaBreaches.textContent = data.slaBreachesCount || 0;

            // Populate Category Breakdown Table in Overview
            const catTbody = document.getElementById('overview-category-body');
            if (catTbody && data.categoryBreakdown) {
                catTbody.innerHTML = '';
                Object.entries(data.categoryBreakdown).forEach(([cat, count]) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td style="font-weight: 500;">${escapeHtml(cat)}</td>
                        <td><span class="rec-badge rec-badge-medium">${count}</span></td>
                        <td><button class="rec-btn rec-btn-sm rec-btn-secondary" onclick="window.ReconciliationController.filterCategoryFromOverview('${cat}')">Filter Queue</button></td>
                    `;
                    catTbody.appendChild(tr);
                });
            }
        } catch (err) {
            console.error('Failed to load reconciliation overview:', err);
            showToast('Failed to load overview data: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // 2. Exception Queue Tab
    // =========================================================================
    async function loadQueue() {
        if (!elements.queueTableBody) return;
        elements.queueTableBody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding: 24px; color: var(--rec-text-muted);">Loading exceptions...</td></tr>';

        try {
            const params = {
                page: state.queuePage,
                size: state.queueSize
            };
            if (state.filters.category) params.category = state.filters.category;
            if (state.filters.severity) params.severity = state.filters.severity;
            if (state.filters.status) params.status = state.filters.status;

            const res = await window.ReconciliationApi.getDiscrepancies(params);
            const items = res.content || [];

            if (items.length === 0) {
                elements.queueTableBody.innerHTML = `
                    <tr>
                        <td colspan="9" style="text-align: center; padding: 48px; color: var(--rec-text-dim);">
                            <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" style="margin-bottom: 8px;">
                                <circle cx="12" cy="12" r="10"></circle>
                                <polyline points="12 6 12 12 14 14"></polyline>
                            </svg>
                            <div>No financial exceptions found matching the current filters.</div>
                        </td>
                    </tr>
                `;
                if (elements.queuePaginationText) elements.queuePaginationText.textContent = 'Showing 0 exceptions';
                return;
            }

            elements.queueTableBody.innerHTML = '';
            items.forEach(item => {
                const tr = document.createElement('tr');

                // Severity Badge Class
                const sevClass = (item.severity || 'LOW').toLowerCase();
                // Status Badge Class
                const stClass = (item.status || 'OPEN').toLowerCase();

                // SLA Pill
                let slaBadge = `<span class="rec-sla-ok">${formatDate(item.slaTargetAt)}</span>`;
                if (item.slaBreached && item.status !== 'RESOLVED' && item.status !== 'SUPPRESSED') {
                    slaBadge = `<span class="rec-sla-breached">⚠️ BREACHED</span>`;
                }

                // Currency & Amount
                let amountStr = '—';
                if (item.amountDiscrepancy !== null && item.amountDiscrepancy !== undefined) {
                    amountStr = `${item.currency || 'INR'} ${Number(item.amountDiscrepancy).toLocaleString()}`;
                }

                tr.innerHTML = `
                    <td><strong>${escapeHtml(item.discrepancyReference)}</strong></td>
                    <td><span class="rec-badge rec-badge-${sevClass}">${escapeHtml(item.severity)}</span></td>
                    <td><span style="font-size: 0.8125rem; font-weight: 500;">${escapeHtml(item.category)}</span></td>
                    <td style="max-width: 260px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;" title="${escapeHtml(item.summary)}">
                        ${escapeHtml(item.summary)}
                    </td>
                    <td>${amountStr}</td>
                    <td>${item.occurrenceCount || 1}x</td>
                    <td>${slaBadge}</td>
                    <td><span class="rec-badge rec-badge-${stClass}">${escapeHtml(item.status)}</span></td>
                    <td style="text-align: right;">
                        <button class="rec-btn rec-btn-sm rec-btn-secondary" onclick="window.ReconciliationController.openDetails(${item.id})">
                            Investigate
                        </button>
                    </td>
                `;
                elements.queueTableBody.appendChild(tr);
            });

            // Pagination Controls
            const total = res.totalElements || items.length;
            const start = state.queuePage * state.queueSize + 1;
            const end = Math.min((state.queuePage + 1) * state.queueSize, total);
            if (elements.queuePaginationText) {
                elements.queuePaginationText.textContent = `Showing ${start}-${end} of ${total} exceptions`;
            }
            if (elements.btnQueuePrev) elements.btnQueuePrev.disabled = res.first;
            if (elements.btnQueueNext) elements.btnQueueNext.disabled = res.last;

        } catch (err) {
            console.error('Failed to load discrepancies:', err);
            elements.queueTableBody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 24px; color: #F87171;">Failed to load exceptions: ${escapeHtml(err.message)}</td></tr>`;
            showToast('Failed to load exceptions', 'error');
        }
    }

    // =========================================================================
    // 3. Exception Details & Investigation Drawer
    // =========================================================================
    async function openDetails(id) {
        try {
            const data = await window.ReconciliationApi.getDiscrepancy(id);
            state.selectedDiscrepancy = data;

            if (elements.detailsRef) elements.detailsRef.textContent = data.discrepancyReference;
            if (elements.detailsBadgeCategory) elements.detailsBadgeCategory.textContent = data.category;
            if (elements.detailsBadgeSeverity) {
                elements.detailsBadgeSeverity.textContent = data.severity;
                elements.detailsBadgeSeverity.className = `rec-badge rec-badge-${(data.severity || 'low').toLowerCase()}`;
            }
            if (elements.detailsBadgeStatus) {
                elements.detailsBadgeStatus.textContent = data.status;
                elements.detailsBadgeStatus.className = `rec-badge rec-badge-${(data.status || 'open').toLowerCase()}`;
            }

            if (elements.detailsFingerprint) elements.detailsFingerprint.textContent = data.fingerprint || '—';
            if (elements.detailsSummary) elements.detailsSummary.textContent = data.summary;
            if (elements.detailsDetectionRule) elements.detailsDetectionRule.textContent = data.detectionRule || '—';
            if (elements.detailsEntity) elements.detailsEntity.textContent = `${data.entityType || '—'} #${data.entityId || '—'} (Account: ${data.billingAccountId || '—'})`;

            let amt = 'None';
            if (data.amountDiscrepancy !== null && data.amountDiscrepancy !== undefined) {
                amt = `${data.currency || 'INR'} ${Number(data.amountDiscrepancy).toLocaleString()}`;
            }
            if (elements.detailsAmount) elements.detailsAmount.textContent = amt;
            if (elements.detailsOccurrences) elements.detailsOccurrences.textContent = `${data.occurrenceCount || 1} detections`;
            if (elements.detailsFirstSeen) elements.detailsFirstSeen.textContent = formatDate(data.firstSeenAt);
            if (elements.detailsLastSeen) elements.detailsLastSeen.textContent = formatDate(data.lastSeenAt);

            if (elements.detailsSla) {
                if (data.slaBreached) {
                    elements.detailsSla.innerHTML = `<span class="rec-sla-breached">⚠️ SLA BREACHED (Target was ${formatDate(data.slaTargetAt)})</span>`;
                } else {
                    elements.detailsSla.textContent = `Target: ${formatDate(data.slaTargetAt)}`;
                }
            }

            if (elements.detailsAssignee) elements.detailsAssignee.textContent = data.assignedTo || 'Unassigned';
            if (elements.detailsRecommendedAction) elements.detailsRecommendedAction.textContent = data.recommendedAction || 'Investigate source records.';

            // Raw JSON details
            if (elements.detailsRawJson) {
                try {
                    const parsed = JSON.parse(data.detailsJson || '{}');
                    elements.detailsRawJson.textContent = JSON.stringify(parsed, null, 2);
                } catch (e) {
                    elements.detailsRawJson.textContent = data.detailsJson || '{}';
                }
            }

            // Render Notes Thread
            renderNotesThread(data.investigationNotesJson);

            // Enable / Disable Remediate button
            if (elements.btnActionRemediate) {
                elements.btnActionRemediate.disabled = (data.status === 'RESOLVED' || data.status === 'SUPPRESSED');
            }

            // Open Modal
            if (elements.modalDetails) elements.modalDetails.classList.add('active');

        } catch (err) {
            console.error('Failed to open details:', err);
            showToast('Failed to load discrepancy details: ' + err.message, 'error');
        }
    }

    function renderNotesThread(notesJson) {
        if (!elements.notesThread) return;
        elements.notesThread.innerHTML = '';

        if (!notesJson) {
            elements.notesThread.innerHTML = '<div style="font-size: 0.8125rem; color: var(--rec-text-dim);">No investigation notes recorded yet.</div>';
            return;
        }

        try {
            const list = JSON.parse(notesJson);
            if (!Array.isArray(list) || list.length === 0) {
                elements.notesThread.innerHTML = '<div style="font-size: 0.8125rem; color: var(--rec-text-dim);">No investigation notes recorded yet.</div>';
                return;
            }

            list.forEach(item => {
                const noteDiv = document.createElement('div');
                noteDiv.className = 'rec-note-item';
                noteDiv.innerHTML = `
                    <div class="rec-note-header">
                        <span class="rec-note-author">${escapeHtml(item.author || 'Operator')}</span>
                        <span>${formatDate(item.timestamp)}</span>
                    </div>
                    <div class="rec-note-text">${escapeHtml(item.note)}</div>
                `;
                elements.notesThread.appendChild(noteDiv);
            });
        } catch (e) {
            elements.notesThread.innerHTML = `<div class="rec-note-item">${escapeHtml(notesJson)}</div>`;
        }
    }

    // Add Note
    async function handleAddNote() {
        if (!state.selectedDiscrepancy || !elements.inputNewNote) return;
        const note = elements.inputNewNote.value.trim();
        if (!note) return;

        try {
            await window.ReconciliationApi.addNote(state.selectedDiscrepancy.id, { note });
            showToast('Investigation note added');
            elements.inputNewNote.value = '';
            openDetails(state.selectedDiscrepancy.id);
        } catch (err) {
            console.error('Failed to add note:', err);
            showToast('Failed to add note: ' + err.message, 'error');
        }
    }

    // Triage Status Modal
    function openTriageModal() {
        if (!state.selectedDiscrepancy || !elements.modalTriage) return;
        document.getElementById('triage-ref').textContent = state.selectedDiscrepancy.discrepancyReference;
        document.getElementById('select-triage-status').value = state.selectedDiscrepancy.status || 'OPEN';
        document.getElementById('select-triage-priority').value = state.selectedDiscrepancy.priority || 'P3_MEDIUM';
        document.getElementById('input-triage-assignee').value = state.selectedDiscrepancy.assignedTo || '';
        document.getElementById('input-triage-note').value = '';
        elements.modalTriage.classList.add('active');
    }

    async function submitTriage() {
        if (!state.selectedDiscrepancy) return;
        const newStatus = document.getElementById('select-triage-status').value;
        const newPriority = document.getElementById('select-triage-priority').value;
        const assignee = document.getElementById('input-triage-assignee').value.trim();
        const note = document.getElementById('input-triage-note').value.trim();

        try {
            await window.ReconciliationApi.triageDiscrepancy(state.selectedDiscrepancy.id, {
                status: newStatus,
                priority: newPriority,
                assignee: assignee || null,
                notes: note || null
            });
            showToast('Exception triage updated successfully');
            closeModals();
            openDetails(state.selectedDiscrepancy.id);
            loadQueue();
            loadOverview();
        } catch (err) {
            console.error('Triage failed:', err);
            showToast('Failed to update triage: ' + err.message, 'error');
        }
    }

    // Suppression Modal
    function openSuppressModal() {
        if (!state.selectedDiscrepancy || !elements.modalSuppress) return;
        document.getElementById('suppress-ref').textContent = state.selectedDiscrepancy.discrepancyReference;
        document.getElementById('input-suppress-reason').value = '';
        // Default expiry in 7 days
        const nextWeek = new Date();
        nextWeek.setDate(nextWeek.getDate() + 7);
        document.getElementById('input-suppress-until').value = nextWeek.toISOString().slice(0, 16);
        elements.modalSuppress.classList.add('active');
    }

    async function submitSuppression() {
        if (!state.selectedDiscrepancy) return;
        const reason = document.getElementById('input-suppress-reason').value.trim();
        const untilStr = document.getElementById('input-suppress-until').value;

        if (!reason) {
            showToast('Suppression reason is required', 'warning');
            return;
        }

        try {
            await window.ReconciliationApi.suppressDiscrepancy(state.selectedDiscrepancy.id, {
                reason,
                suppressedUntil: untilStr ? new Date(untilStr).toISOString() : null
            });
            showToast('Exception suppressed with policy justification');
            closeModals();
            openDetails(state.selectedDiscrepancy.id);
            loadQueue();
            loadOverview();
        } catch (err) {
            console.error('Suppression failed:', err);
            showToast('Suppression failed: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // 4. Safe Remediation Preview & Approval
    // =========================================================================
    async function openRemediationPreview() {
        if (!state.selectedDiscrepancy || !elements.modalPreview) return;

        try {
            const preview = await window.ReconciliationApi.previewRemediation(state.selectedDiscrepancy.id);
            state.activePreview = preview;

            if (elements.previewRef) elements.previewRef.textContent = preview.discrepancyReference;
            if (elements.previewOperation) elements.previewOperation.textContent = preview.proposedAction;
            if (elements.previewTarget) elements.previewTarget.textContent = `${preview.entityType} #${preview.entityId}`;
            if (elements.previewEffect) elements.previewEffect.textContent = preview.expectedEffect;
            if (elements.previewRisks) elements.previewRisks.textContent = preview.risks;
            if (elements.previewPermission) elements.previewPermission.textContent = preview.requiredPermission;
            if (elements.previewIdempotency) elements.previewIdempotency.textContent = preview.idempotencyKey;
            if (elements.previewProviderContact) {
                elements.previewProviderContact.textContent = preview.mayInvokeProvider ? 'YES — authoritative provider gateway request' : 'NO — internal ledger/entitlement operation';
                elements.previewProviderContact.style.color = preview.mayInvokeProvider ? '#F59E0B' : '#10B981';
            }
            if (elements.previewApprovalNeeded) {
                elements.previewApprovalNeeded.textContent = preview.approvalRequired ? 'REQUIRED (Critical / Dual-Control Operation)' : 'NOT REQUIRED';
                elements.previewApprovalNeeded.style.color = preview.approvalRequired ? '#EF4444' : '#10B981';
            }

            // Diff JSON block
            if (elements.previewDiffJson) {
                try {
                    const parsed = JSON.parse(preview.dryRunDetailsJson || '{}');
                    elements.previewDiffJson.textContent = JSON.stringify(parsed, null, 2);
                } catch (e) {
                    elements.previewDiffJson.textContent = preview.dryRunDetailsJson || '{}';
                }
            }

            // SEPARATION OF DUTIES VERIFICATION
            const assignedOperator = (state.selectedDiscrepancy.assignedTo || '').trim().toLowerCase();
            const currentActor = (state.currentUser || '').trim().toLowerCase();

            const isAssignedToMe = assignedOperator && currentActor && assignedOperator === currentActor;

            if (preview.approvalRequired && isAssignedToMe) {
                elements.previewWarningBox.style.display = 'block';
                elements.previewWarningText.textContent = `Separation of Duties Alert: You (${currentActor}) are assigned to investigate this exception. Enterprise policy requires an independent Super Administrator to approve this financial remediation.`;
                elements.btnApproveRemediation.disabled = true;
                elements.btnExecuteRemediation.disabled = true;
            } else {
                elements.previewWarningBox.style.display = 'none';
                elements.btnApproveRemediation.disabled = false;
                elements.btnExecuteRemediation.disabled = false;
            }

            elements.modalPreview.classList.add('active');

        } catch (err) {
            console.error('Failed to preview remediation:', err);
            showToast('Failed to generate remediation preview: ' + err.message, 'error');
        }
    }

    async function handleApproveRemediation() {
        if (!state.selectedDiscrepancy) return;
        try {
            await window.ReconciliationApi.approveRemediation(state.selectedDiscrepancy.id, {
                approvalNotes: `Approved by ${state.currentUser} via Super Admin Operations Console`
            });
            showToast('Remediation approved! You may now execute the authoritative workflow.', 'success');
            openRemediationPreview();
        } catch (err) {
            console.error('Remediation approval failed:', err);
            showToast('Approval rejected: ' + err.message, 'error');
        }
    }

    async function handleExecuteRemediation() {
        if (!state.selectedDiscrepancy) return;
        if (!confirm('Execute remediation? This will trigger the authoritative domain workflow.')) return;

        try {
            await window.ReconciliationApi.executeRemediation(state.selectedDiscrepancy.id, {
                remediationAction: state.activePreview ? state.activePreview.proposedAction : state.selectedDiscrepancy.remediationAction
            });
            showToast('Remediation executed successfully and verified!', 'success');
            closeModals();
            loadQueue();
            loadOverview();
        } catch (err) {
            console.error('Remediation execution failed:', err);
            showToast('Remediation execution failed: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // 5. Reconciliation Runs Tab
    // =========================================================================
    async function loadRuns() {
        if (!elements.runsTableBody) return;
        elements.runsTableBody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px; color: var(--rec-text-muted);">Loading reconciliation runs...</td></tr>';

        try {
            const res = await window.ReconciliationApi.getRuns({
                page: state.runsPage,
                size: state.runsSize
            });
            const items = res.content || [];

            if (items.length === 0) {
                elements.runsTableBody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 36px; color: var(--rec-text-dim);">No reconciliation runs executed yet.</td></tr>';
                return;
            }

            elements.runsTableBody.innerHTML = '';
            items.forEach(run => {
                const tr = document.createElement('tr');
                const st = (run.status || 'QUEUED').toLowerCase();

                let statusBadge = `<span class="rec-badge rec-badge-medium">${run.status}</span>`;
                if (run.status === 'COMPLETED') statusBadge = `<span class="rec-badge rec-badge-resolved">COMPLETED</span>`;
                if (run.status === 'FAILED') statusBadge = `<span class="rec-badge rec-badge-critical">FAILED</span>`;
                if (run.status === 'RUNNING') statusBadge = `<span class="rec-badge rec-badge-high">RUNNING</span>`;

                tr.innerHTML = `
                    <td><strong>${escapeHtml(run.runNumber)}</strong></td>
                    <td><span class="rec-badge rec-badge-low">${escapeHtml(run.runType || run.scope)}</span></td>
                    <td>${statusBadge}</td>
                    <td>${run.recordsInspectedCount || 0}</td>
                    <td>${run.discrepanciesFoundCount || 0}</td>
                    <td>${formatDate(run.createdAt)}</td>
                    <td>${run.providerAvailable !== false ? '<span style="color:#10B981">✓ Available</span>' : '<span style="color:#F59E0B">⚠️ Degraded</span>'}</td>
                    <td style="text-align: right;">
                        ${run.status === 'FAILED' ? `<button class="rec-btn rec-btn-sm rec-btn-secondary" onclick="window.ReconciliationController.retryRun(${run.id})">Retry</button>` : ''}
                        ${run.status === 'RUNNING' ? `<button class="rec-btn rec-btn-sm rec-btn-danger" onclick="window.ReconciliationController.cancelRun(${run.id})">Cancel</button>` : ''}
                    </td>
                `;
                elements.runsTableBody.appendChild(tr);
            });

            if (elements.runsPaginationText) {
                elements.runsPaginationText.textContent = `Page ${state.runsPage + 1} of ${res.totalPages || 1}`;
            }
            if (elements.btnRunsPrev) elements.btnRunsPrev.disabled = res.first;
            if (elements.btnRunsNext) elements.btnRunsNext.disabled = res.last;

        } catch (err) {
            console.error('Failed to load runs:', err);
            elements.runsTableBody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #F87171;">Failed to load runs: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Trigger New Run
    async function submitNewRun(e) {
        if (e) e.preventDefault();
        const runType = document.getElementById('select-run-type').value;
        const scope = document.getElementById('select-run-scope').value;
        const isDryRun = document.getElementById('check-dry-run').checked;

        try {
            await window.ReconciliationApi.triggerRun({
                runType,
                scope,
                dryRun: isDryRun
            });
            showToast('Reconciliation run dispatched successfully');
            closeModals();
            loadRuns();
            loadOverview();
        } catch (err) {
            console.error('Failed to start run:', err);
            showToast('Failed to trigger run: ' + err.message, 'error');
        }
    }

    async function retryRun(runId) {
        try {
            await window.ReconciliationApi.retryRun(runId);
            showToast('Run scheduled for retry');
            loadRuns();
        } catch (err) {
            showToast('Retry failed: ' + err.message, 'error');
        }
    }

    async function cancelRun(runId) {
        if (!confirm('Cancel this running reconciliation job?')) return;
        try {
            await window.ReconciliationApi.cancelRun(runId, 'Cancelled by Super Administrator');
            showToast('Run cancelled');
            loadRuns();
        } catch (err) {
            showToast('Cancellation failed: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // 6. Reports Tab & Aging
    // =========================================================================
    async function loadReports() {
        try {
            const report = await window.ReconciliationApi.getAgingReport();
            if (!report) return;

            document.getElementById('report-under-24h').textContent = report.under24Hours || 0;
            document.getElementById('report-24-to-48h').textContent = report.between24And48Hours || 0;
            document.getElementById('report-48-to-72h').textContent = report.between48And72Hours || 0;
            document.getElementById('report-over-72h').textContent = report.over72Hours || 0;
            document.getElementById('report-total-aging').textContent = report.totalOpen || 0;
            document.getElementById('report-sla-breached').textContent = report.slaBreachedCount || 0;

        } catch (err) {
            console.error('Failed to load aging report:', err);
            showToast('Failed to load reports: ' + err.message, 'error');
        }
    }

    // Export CSV
    async function handleExportCsv() {
        try {
            const blob = await window.ReconciliationApi.exportCsv({
                status: state.filters.status,
                severity: state.filters.severity,
                category: state.filters.category
            });
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = `financial_reconciliation_exceptions_${new Date().toISOString().slice(0, 10)}.csv`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            window.URL.revokeObjectURL(url);
            showToast('CSV export downloaded');
        } catch (err) {
            console.error('Export CSV failed:', err);
            showToast('Export failed: ' + err.message, 'error');
        }
    }

    // Close Modals
    function closeModals() {
        document.querySelectorAll('.rec-modal-overlay').forEach(m => m.classList.remove('active'));
    }

    // Initialize Event Listeners
    function initListeners() {
        // Tab switching
        if (elements.tabOverview) elements.tabOverview.addEventListener('click', () => setTab('overview'));
        if (elements.tabQueue) elements.tabQueue.addEventListener('click', () => setTab('queue'));
        if (elements.tabRuns) elements.tabRuns.addEventListener('click', () => setTab('runs'));
        if (elements.tabReports) elements.tabReports.addEventListener('click', () => setTab('reports'));

        // Filter Actions
        if (elements.btnApplyFilters) {
            elements.btnApplyFilters.addEventListener('click', () => {
                state.filters.category = elements.filterCategory.value;
                state.filters.severity = elements.filterSeverity.value;
                state.filters.status = elements.filterStatus.value;
                state.queuePage = 0;
                loadQueue();
            });
        }

        if (elements.btnResetFilters) {
            elements.btnResetFilters.addEventListener('click', () => {
                elements.filterCategory.value = '';
                elements.filterSeverity.value = '';
                elements.filterStatus.value = '';
                state.filters = { category: '', severity: '', status: '', search: '' };
                state.queuePage = 0;
                loadQueue();
            });
        }

        // Pagination
        if (elements.btnQueuePrev) {
            elements.btnQueuePrev.addEventListener('click', () => {
                if (state.queuePage > 0) {
                    state.queuePage--;
                    loadQueue();
                }
            });
        }
        if (elements.btnQueueNext) {
            elements.btnQueueNext.addEventListener('click', () => {
                state.queuePage++;
                loadQueue();
            });
        }

        if (elements.btnRunsPrev) {
            elements.btnRunsPrev.addEventListener('click', () => {
                if (state.runsPage > 0) {
                    state.runsPage--;
                    loadRuns();
                }
            });
        }
        if (elements.btnRunsNext) {
            elements.btnRunsNext.addEventListener('click', () => {
                state.runsPage++;
                loadRuns();
            });
        }

        // CSV Export
        if (elements.btnExportCsv) elements.btnExportCsv.addEventListener('click', handleExportCsv);

        // New Run Modal
        if (elements.btnNewRun) {
            elements.btnNewRun.addEventListener('click', () => {
                if (elements.modalNewRun) elements.modalNewRun.classList.add('active');
            });
        }
        if (elements.formNewRun) elements.formNewRun.addEventListener('submit', submitNewRun);

        // Details Drawer actions
        if (elements.btnAddNote) elements.btnAddNote.addEventListener('click', handleAddNote);
        if (elements.btnActionTriage) elements.btnActionTriage.addEventListener('click', openTriageModal);
        if (elements.btnActionSuppress) elements.btnActionSuppress.addEventListener('click', openSuppressModal);
        if (elements.btnActionRemediate) elements.btnActionRemediate.addEventListener('click', openRemediationPreview);

        // Preview & Approval actions
        if (elements.btnApproveRemediation) elements.btnApproveRemediation.addEventListener('click', handleApproveRemediation);
        if (elements.btnExecuteRemediation) elements.btnExecuteRemediation.addEventListener('click', handleExecuteRemediation);

        // Modal Close buttons
        document.querySelectorAll('.rec-modal-close').forEach(btn => {
            btn.addEventListener('click', closeModals);
        });

        // Triage & Suppress submit buttons
        const btnSubmitTriage = document.getElementById('btn-submit-triage');
        if (btnSubmitTriage) btnSubmitTriage.addEventListener('click', submitTriage);

        const btnSubmitSuppress = document.getElementById('btn-submit-suppress');
        if (btnSubmitSuppress) btnSubmitSuppress.addEventListener('click', submitSuppression);
    }

    // Expose Global Controller for inline handlers
    window.ReconciliationController = {
        openDetails,
        retryRun,
        cancelRun,
        filterCategoryFromOverview: (category) => {
            if (elements.filterCategory) elements.filterCategory.value = category;
            state.filters.category = category;
            setTab('queue');
        }
    };

    // Auto-init on load
    document.addEventListener('DOMContentLoaded', () => {
        initUser();
        initListeners();
        setTab('overview');
    });

})();
