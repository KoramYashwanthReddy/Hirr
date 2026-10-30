/**
 * Hiring Manager Job Requisition Workspace — JavaScript Engine
 * Module 13: Requisition Management, Approval Workflow & Canonical Job Publishing
 * Pure Vanilla JavaScript — Zero Frameworks, Strict Multi-Tenant Enforcement
 */

(function () {
    'use strict';

    // State container
    const state = {
        companyId: null,
        currentUser: null,
        userRoles: [],
        currentTab: 'all',
        searchQuery: '',
        statusFilter: '',
        priorityFilter: '',
        departmentFilter: '',
        myOnly: false,
        page: 0,
        size: 20,
        totalPages: 1,
        totalElements: 0,
        requisitions: [],
        dashboardData: null,
        activeRequisition: null,
        isLoading: false
    };

    let debounceTimer = null;

    // DOM Elements
    const elements = {
        // KPIs
        kpiOpenPositions: document.getElementById('kpi-open-positions'),
        kpiDrafts: document.getElementById('kpi-drafts'),
        kpiAwaitingApproval: document.getElementById('kpi-awaiting-approval'),
        kpiChangesRequested: document.getElementById('kpi-changes-requested'),
        kpiApproved: document.getElementById('kpi-approved'),
        kpiPublishedJobs: document.getElementById('kpi-published-jobs'),
        kpiTotalApplicants: document.getElementById('kpi-total-applicants'),
        kpiActiveInterviews: document.getElementById('kpi-active-interviews'),
        kpiAvgTimeToHire: document.getElementById('kpi-avg-time-to-hire'),

        // Tab counts
        tabCountAll: document.getElementById('tab-count-all'),
        tabCountMy: document.getElementById('tab-count-my'),
        tabCountAwaiting: document.getElementById('tab-count-awaiting'),
        tabCountChanges: document.getElementById('tab-count-changes'),
        tabCountApproved: document.getElementById('tab-count-approved'),
        tabCountClosed: document.getElementById('tab-count-closed'),

        // Filters
        searchInput: document.getElementById('req-search-input'),
        statusFilter: document.getElementById('req-status-filter'),
        priorityFilter: document.getElementById('req-priority-filter'),
        departmentFilter: document.getElementById('req-department-filter'),
        myOnlyToggle: document.getElementById('req-my-only-toggle'),
        refreshBtn: document.getElementById('btn-refresh-requisitions'),
        exportCsvBtn: document.getElementById('btn-export-csv'),
        createReqBtn: document.getElementById('btn-create-requisition'),

        // Table
        tableBody: document.getElementById('requisition-table-body'),
        paginationContainer: document.getElementById('requisition-pagination'),
        tableLoading: document.getElementById('table-loading-state'),
        tableEmpty: document.getElementById('table-empty-state'),

        // Modals
        reqModal: document.getElementById('requisition-modal'),
        reqModalTitle: document.getElementById('req-modal-title'),
        reqForm: document.getElementById('requisition-form'),
        btnSaveDraft: document.getElementById('btn-save-draft'),
        btnSubmitReq: document.getElementById('btn-submit-req'),
        btnCloseReqModal: document.getElementById('btn-close-req-modal'),

        decisionModal: document.getElementById('decision-modal'),
        decisionForm: document.getElementById('decision-form'),
        decisionType: document.getElementById('decision-type'),
        decisionTitle: document.getElementById('decision-modal-title'),
        decisionReasonGroup: document.getElementById('decision-reason-group'),
        decisionReasonLabel: document.getElementById('decision-reason-label'),
        decisionReasonInput: document.getElementById('decision-reason-input'),
        decisionNotesInput: document.getElementById('decision-notes-input'),
        btnConfirmDecision: document.getElementById('btn-confirm-decision'),
        btnCloseDecisionModal: document.getElementById('btn-close-decision-modal'),

        auditModal: document.getElementById('audit-modal'),
        auditTimeline: document.getElementById('audit-timeline-container'),
        auditModalReqNumber: document.getElementById('audit-modal-req-number'),
        btnCloseAuditModal: document.getElementById('btn-close-audit-modal'),

        // Toast
        toastContainer: document.getElementById('toast-container')
    };

    // ==========================================
    // INITIALIZATION & AUTHENTICATION
    // ==========================================

    async function init() {
        try {
            initUserData();
            setupEventListeners();
            await loadDashboard();
            await loadRequisitions();
        } catch (error) {
            console.error('Failed to initialize Hiring Manager Requisitions workspace:', error);
            showToast('Failed to load workspace data. Please refresh.', 'error');
        }
    }

    function initUserData() {
        try {
            const rawUser = localStorage.getItem('user') || localStorage.getItem('hyrr_user');
            if (rawUser) {
                state.currentUser = JSON.parse(rawUser);
                state.userRoles = (state.currentUser.roles || []).map(r => typeof r === 'string' ? r : r.name);
            }
        } catch (e) {
            console.warn('Could not parse user from storage', e);
        }

        // Company ID
        const storedCompany = localStorage.getItem('company_id') || localStorage.getItem('hyrr_company_id');
        if (storedCompany) {
            state.companyId = parseInt(storedCompany, 10);
        } else if (state.currentUser && state.currentUser.companyId) {
            state.companyId = state.currentUser.companyId;
        }

        // Header user display sync
        if (state.currentUser) {
            const nameEl = document.getElementById('user-display-name');
            const avatarEl = document.getElementById('user-avatar-init');
            const fullName = state.currentUser.name || (state.currentUser.firstName ? `${state.currentUser.firstName} ${state.currentUser.lastName || ''}` : 'Hiring Manager');
            if (nameEl) nameEl.textContent = fullName;
            if (avatarEl) {
                const initials = fullName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'HM';
                avatarEl.textContent = initials;
            }
        }
    }

    function isApproverRole() {
        return state.userRoles.some(r => ['COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN'].includes(r));
    }

    // ==========================================
    // DASHBOARD & METRICS
    // ==========================================

    async function loadDashboard() {
        try {
            const data = await window.HiringManagerApi.getRequisitionDashboard(state.companyId);
            state.dashboardData = data || {};
            renderDashboardKPIs(state.dashboardData);
        } catch (error) {
            console.error('Error loading requisition dashboard:', error);
        }
    }

    function renderDashboardKPIs(d) {
        if (elements.kpiOpenPositions) elements.kpiOpenPositions.textContent = d.totalRequisitions || 0;
        if (elements.kpiDrafts) elements.kpiDrafts.textContent = d.myDrafts || 0;
        if (elements.kpiAwaitingApproval) elements.kpiAwaitingApproval.textContent = d.awaitingApproval || 0;
        if (elements.kpiChangesRequested) elements.kpiChangesRequested.textContent = d.changesRequested || 0;
        if (elements.kpiApproved) elements.kpiApproved.textContent = d.approved || 0;
        if (elements.kpiPublishedJobs) elements.kpiPublishedJobs.textContent = d.publishedJobs || 0;

        if (elements.kpiTotalApplicants) elements.kpiTotalApplicants.textContent = d.totalApplicants || 0;
        if (elements.kpiActiveInterviews) elements.kpiActiveInterviews.textContent = d.activeInterviews || 0;
        if (elements.kpiAvgTimeToHire) elements.kpiAvgTimeToHire.textContent = `${d.avgTimeToHireDays || 18} Days`;

        // Update Tab Count Badges
        if (elements.tabCountAll) elements.tabCountAll.textContent = d.totalRequisitions || 0;
        if (elements.tabCountMy) elements.tabCountMy.textContent = (d.myDrafts || 0) + (d.mySubmitted || 0);
        if (elements.tabCountAwaiting) elements.tabCountAwaiting.textContent = d.awaitingApproval || 0;
        if (elements.tabCountChanges) elements.tabCountChanges.textContent = d.changesRequested || 0;
        if (elements.tabCountApproved) elements.tabCountApproved.textContent = d.approved || 0;
        if (elements.tabCountClosed) elements.tabCountClosed.textContent = d.closed || 0;
    }

    // ==========================================
    // REQUISITION LIST & PAGINATION
    // ==========================================

    async function loadRequisitions() {
        setTableLoading(true);
        try {
            const params = {
                companyId: state.companyId,
                query: state.searchQuery || undefined,
                status: state.statusFilter || undefined,
                priority: state.priorityFilter || undefined,
                department: state.departmentFilter || undefined,
                myOnly: state.myOnly || undefined,
                page: state.page,
                size: state.size
            };

            // Map tab to status filters if applicable
            if (state.currentTab === 'my_requisitions') {
                params.myOnly = true;
            } else if (state.currentTab === 'awaiting_approval') {
                if (!params.status) params.status = 'SUBMITTED,UNDER_REVIEW';
            } else if (state.currentTab === 'changes_requested') {
                params.status = 'CHANGES_REQUESTED';
            } else if (state.currentTab === 'approved') {
                params.status = 'APPROVED';
            } else if (state.currentTab === 'closed') {
                params.status = 'REJECTED,CANCELLED';
            }

            const response = await window.HiringManagerApi.searchRequisitions(params);
            state.requisitions = response.content || [];
            state.totalPages = response.totalPages || 1;
            state.totalElements = response.totalElements || 0;

            renderRequisitionTable(state.requisitions);
            renderPagination(state.page, state.totalPages, state.totalElements);
        } catch (error) {
            console.error('Error fetching requisitions:', error);
            showToast(error.message || 'Error loading requisitions', 'error');
            renderRequisitionTable([]);
        } finally {
            setTableLoading(false);
        }
    }

    function renderRequisitionTable(items) {
        if (!elements.tableBody) return;
        elements.tableBody.innerHTML = '';

        if (!items || items.length === 0) {
            if (elements.tableEmpty) elements.tableEmpty.style.display = 'block';
            return;
        }

        if (elements.tableEmpty) elements.tableEmpty.style.display = 'none';

        items.forEach(req => {
            const tr = document.createElement('tr');
            tr.setAttribute('data-req-id', req.id);

            const priorityClass = getPriorityBadgeClass(req.priority);
            const statusClass = getStatusPillClass(req.status);
            const statusLabel = formatStatusLabel(req.status);

            const canSelfApprove = isApproverRole() && req.requestingManagerId !== (state.currentUser && state.currentUser.id);
            const isOwnerOrAdmin = isApproverRole();
            const isCreator = state.currentUser && req.requestingManagerId === state.currentUser.id;

            // Row HTML
            tr.innerHTML = `
                <td>
                    <div style="font-weight:600; color:#1E293B; font-family:monospace; font-size:13px;">${escapeHtml(req.requisitionNumber || 'REQ-' + req.id)}</div>
                    <span class="req-priority-tag ${priorityClass}">${escapeHtml(req.priority || 'MEDIUM')}</span>
                </td>
                <td>
                    <div class="pos-title">${escapeHtml(req.jobTitle)}</div>
                    <div class="pos-org">${escapeHtml(formatEmploymentType(req.employmentType))} • ${req.openingsCount || 1} ${req.openingsCount > 1 ? 'Openings' : 'Opening'}</div>
                </td>
                <td>
                    <div style="font-weight:500; color:#334155;">${escapeHtml(req.department || 'General')}</div>
                    <div style="font-size:12px; color:#64748B;">${escapeHtml(req.workLocation || 'Hybrid')} (${escapeHtml(req.workArrangement || 'HYBRID')})</div>
                </td>
                <td>
                    <span class="status-pill ${statusClass}">${statusLabel}</span>
                </td>
                <td>
                    ${renderLinkedJobOrProgress(req)}
                </td>
                <td>
                    <div style="font-weight:600; color:#2563EB;">${req.applicantCount || 0} Candidates</div>
                    <div style="font-size:12px; color:#64748B;">Target: ${req.targetHireDate ? formatDate(req.targetHireDate) : 'Not specified'}</div>
                </td>
                <td>
                    <div class="req-actions-cell">
                        ${renderPrimaryActionBtn(req, isCreator, isOwnerOrAdmin, canSelfApprove)}
                        <button class="btn-icon-secondary btn-more-actions" title="More Actions" data-req-id="${req.id}">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"></circle><circle cx="19" cy="12" r="1"></circle><circle cx="5" cy="12" r="1"></circle></svg>
                        </button>
                    </div>
                </td>
            `;

            elements.tableBody.appendChild(tr);
        });

        // Wire row action buttons
        attachRowEventListeners();
    }

    function renderLinkedJobOrProgress(req) {
        if (req.jobPostingId) {
            return `
                <div style="display:flex; align-items:center; gap:6px;">
                    <span style="display:inline-block; width:8px; height:8px; border-radius:50%; background:#10B981;"></span>
                    <a href="/app/recruiter/jobs/" target="_blank" style="font-weight:600; color:#2563EB; text-decoration:none; font-size:12.5px;">
                        Job #${req.jobPostingId} &nearr;
                    </a>
                </div>
                <div style="font-size:11px; color:#64748B;">Published Canonical Job</div>
            `;
        }

        if (req.status === 'APPROVED') {
            return `
                <div style="font-weight:600; color:#059669; font-size:12.5px;">Ready to Publish</div>
                <div style="font-size:11px; color:#64748B;">Approved by ${escapeHtml(req.finalReviewerName || 'Approver')}</div>
            `;
        }

        if (req.status === 'UNDER_REVIEW') {
            return `
                <div style="font-weight:600; color:#D97706; font-size:12.5px;">In Review</div>
                <div style="font-size:11px; color:#64748B;">Reviewer: ${escapeHtml(req.finalReviewerName || 'Company Approver')}</div>
            `;
        }

        if (req.status === 'CHANGES_REQUESTED') {
            return `
                <div style="font-weight:600; color:#EA580C; font-size:12.5px;">Changes Needed</div>
                <div style="font-size:11px; color:#64748B; max-width:140px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${escapeHtml(req.changeRequestFeedback || '')}">${escapeHtml(req.changeRequestFeedback || 'See feedback')}</div>
            `;
        }

        if (req.status === 'SUBMITTED') {
            return `
                <div style="font-weight:500; color:#6366F1; font-size:12.5px;">Submitted</div>
                <div style="font-size:11px; color:#64748B;">Pending routing</div>
            `;
        }

        if (req.status === 'REJECTED') {
            return `
                <div style="font-weight:600; color:#DC2626; font-size:12.5px;">Rejected</div>
                <div style="font-size:11px; color:#64748B; max-width:140px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${escapeHtml(req.rejectionReason || '')}">${escapeHtml(req.rejectionReason || 'Declined')}</div>
            `;
        }

        return `<div style="font-size:12.5px; color:#64748B;">Draft in progress</div>`;
    }

    function renderPrimaryActionBtn(req, isCreator, isOwnerOrAdmin, canSelfApprove) {
        let actionBtn = '';
        if (req.status === 'DRAFT') {
            actionBtn = `<button class="btn-toolbar-primary btn-submit-draft" data-req-id="${req.id}">Submit</button>`;
        } else if (req.status === 'CHANGES_REQUESTED') {
            actionBtn = `<button class="btn-toolbar-primary btn-resubmit-req" data-req-id="${req.id}">Edit & Resubmit</button>`;
        } else if (req.status === 'SUBMITTED' && isOwnerOrAdmin) {
            actionBtn = `<button class="btn-toolbar-secondary btn-start-review" data-req-id="${req.id}">Review</button>`;
        } else if (req.status === 'UNDER_REVIEW' && isOwnerOrAdmin) {
            actionBtn = `<button class="btn-toolbar-primary btn-open-decision" data-req-id="${req.id}">Decision</button>`;
        } else if (req.status === 'APPROVED' && !req.jobPostingId) {
            actionBtn = `<button class="btn-toolbar-primary btn-convert-job" data-req-id="${req.id}">Publish Job</button>`;
        } else {
            actionBtn = `<button class="btn-toolbar-secondary btn-view-audit" data-req-id="${req.id}">Timeline</button>`;
        }

        const stagesBtn = `<button class="btn-toolbar-secondary btn-view-stages" data-req-id="${req.id}" title="View Multi-Stage Workflow & Headcount">Stages (${req.currentApprovalStage || 1}/${req.totalApprovalStages || 1})</button>`;
        return `${stagesBtn} ${actionBtn}`;
    }

    function attachRowEventListeners() {
        // Submit draft
        document.querySelectorAll('.btn-submit-draft').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                await handleSubmitRequisition(reqId);
            });
        });

        // Edit & resubmit
        document.querySelectorAll('.btn-resubmit-req').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                openEditRequisitionModal(reqId);
            });
        });

        // Start Review
        document.querySelectorAll('.btn-start-review').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                await handleStartReview(reqId);
            });
        });

        // Open Decision Modal
        document.querySelectorAll('.btn-open-decision').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                openDecisionModal(reqId);
            });
        });

        // Convert to Job Posting
        document.querySelectorAll('.btn-convert-job').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                await handleConvertToJob(reqId);
            });
        });

        // View Stages & Headcount (Module 61)
        document.querySelectorAll('.btn-view-stages').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                openStagesModal(reqId);
            });
        });

        // View Audit
        document.querySelectorAll('.btn-view-audit').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const reqId = e.currentTarget.getAttribute('data-req-id');
                openAuditModal(reqId);
            });
        });

        // More actions popover
        document.querySelectorAll('.btn-more-actions').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const reqId = e.currentTarget.getAttribute('data-req-id');
                toggleActionPopover(btn, reqId);
            });
        });
    }

    function toggleActionPopover(targetBtn, reqId) {
        // Remove existing popovers
        closeAllPopovers();

        const req = state.requisitions.find(r => r.id == reqId);
        if (!req) return;

        const isOwnerOrAdmin = isApproverRole();
        const isCreator = state.currentUser && req.requestingManagerId === state.currentUser.id;

        const popover = document.createElement('div');
        popover.className = 'req-action-popover';

        let itemsHtml = `
            <div class="popover-item popover-view-audit" data-req-id="${req.id}">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>
                <span>View Audit History</span>
            </div>
        `;

        if (req.status === 'DRAFT' || req.status === 'CHANGES_REQUESTED') {
            itemsHtml += `
                <div class="popover-item popover-edit" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"></path><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"></path></svg>
                    <span>Edit Requisition</span>
                </div>
            `;
        }

        if (req.status === 'SUBMITTED' && isOwnerOrAdmin) {
            itemsHtml += `
                <div class="popover-item popover-start-review" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"></polyline><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"></path></svg>
                    <span>Begin Review</span>
                </div>
            `;
        }

        if (req.status === 'UNDER_REVIEW' && isOwnerOrAdmin) {
            itemsHtml += `
                <div class="popover-item popover-approve" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><polyline points="20 6 9 17 4 12"></polyline></svg>
                    <span style="color:#059669; font-weight:600;">Approve Requisition</span>
                </div>
                <div class="popover-item popover-request-changes" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"></path><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"></path></svg>
                    <span style="color:#D97706;">Request Changes</span>
                </div>
                <div class="popover-item popover-reject" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><line x1="15" y1="9" x2="9" y2="15"></line><line x1="9" y1="9" x2="15" y2="15"></line></svg>
                    <span style="color:#DC2626;">Reject Requisition</span>
                </div>
            `;
        }

        if (req.status === 'APPROVED' && !req.jobPostingId) {
            itemsHtml += `
                <div class="popover-item popover-convert-job" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"></path><circle cx="9" cy="7" r="4"></circle><path d="M22 21v-2a4 4 0 0 0-3-3.87"></path><path d="M16 3.13a4 4 0 0 1 0 7.75"></path></svg>
                    <span style="color:#2563EB; font-weight:600;">Convert to Canonical Job</span>
                </div>
            `;
        }

        if (['DRAFT', 'SUBMITTED', 'CHANGES_REQUESTED'].includes(req.status) && (isCreator || isOwnerOrAdmin)) {
            itemsHtml += `
                <div class="popover-divider"></div>
                <div class="popover-item popover-cancel danger" data-req-id="${req.id}">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"></line><line x1="6" y1="6" x2="18" y2="18"></line></svg>
                    <span>Cancel Requisition</span>
                </div>
            `;
        }

        popover.innerHTML = itemsHtml;
        document.body.appendChild(popover);

        // Position popover
        const rect = targetBtn.getBoundingClientRect();
        popover.style.top = `${window.scrollY + rect.bottom + 4}px`;
        popover.style.left = `${window.scrollX + rect.right - popover.offsetWidth}px`;

        // Attach popover action listeners
        popover.querySelector('.popover-view-audit')?.addEventListener('click', () => {
            closeAllPopovers();
            openAuditModal(req.id);
        });

        popover.querySelector('.popover-edit')?.addEventListener('click', () => {
            closeAllPopovers();
            openEditRequisitionModal(req.id);
        });

        popover.querySelector('.popover-start-review')?.addEventListener('click', async () => {
            closeAllPopovers();
            await handleStartReview(req.id);
        });

        popover.querySelector('.popover-approve')?.addEventListener('click', () => {
            closeAllPopovers();
            openDecisionModal(req.id, 'APPROVE');
        });

        popover.querySelector('.popover-request-changes')?.addEventListener('click', () => {
            closeAllPopovers();
            openDecisionModal(req.id, 'REQUEST_CHANGES');
        });

        popover.querySelector('.popover-reject')?.addEventListener('click', () => {
            closeAllPopovers();
            openDecisionModal(req.id, 'REJECT');
        });

        popover.querySelector('.popover-convert-job')?.addEventListener('click', async () => {
            closeAllPopovers();
            await handleConvertToJob(req.id);
        });

        popover.querySelector('.popover-cancel')?.addEventListener('click', async () => {
            closeAllPopovers();
            await handleCancelRequisition(req.id);
        });
    }

    function closeAllPopovers() {
        document.querySelectorAll('.req-action-popover').forEach(p => p.remove());
    }

    // ==========================================
    // WORKFLOW ACTION HANDLERS
    // ==========================================

    async function handleSubmitRequisition(reqId) {
        if (!confirm('Are you sure you want to submit this requisition for approval?')) return;
        try {
            await window.HiringManagerApi.submitRequisition(reqId);
            showToast('Requisition submitted for approval successfully', 'success');
            await refreshAllData();
        } catch (error) {
            console.error('Submit error:', error);
            showToast(error.message || 'Failed to submit requisition', 'error');
        }
    }

    async function handleStartReview(reqId) {
        try {
            await window.HiringManagerApi.startRequisitionReview(reqId);
            showToast('Requisition review initiated', 'success');
            await refreshAllData();
        } catch (error) {
            console.error('Start review error:', error);
            showToast(error.message || 'Failed to start review', 'error');
        }
    }

    async function handleConvertToJob(reqId) {
        if (!confirm('Convert this approved requisition into a canonical Job Posting?')) return;
        try {
            const result = await window.HiringManagerApi.convertToJobPosting(reqId);
            showToast(`Requisition converted to Canonical Job #${result.jobPostingId || ''}!`, 'success');
            await refreshAllData();
        } catch (error) {
            console.error('Convert job error:', error);
            showToast(error.message || 'Failed to convert requisition to job posting', 'error');
        }
    }

    async function handleCancelRequisition(reqId) {
        const reason = prompt('Please enter a cancellation reason (optional):');
        if (reason === null) return; // User pressed Cancel
        try {
            await window.HiringManagerApi.cancelRequisition(reqId, reason);
            showToast('Requisition cancelled', 'info');
            await refreshAllData();
        } catch (error) {
            console.error('Cancel requisition error:', error);
            showToast(error.message || 'Failed to cancel requisition', 'error');
        }
    }

    async function refreshAllData() {
        await Promise.all([loadDashboard(), loadRequisitions()]);
    }

    // ==========================================
    // CREATE / EDIT REQUISITION MODAL
    // ==========================================

    function openCreateRequisitionModal() {
        state.activeRequisition = null;
        if (elements.reqModalTitle) elements.reqModalTitle.textContent = 'Create New Job Requisition';
        if (elements.reqForm) elements.reqForm.reset();
        document.getElementById('req-id-hidden').value = '';
        if (elements.reqModal) elements.reqModal.style.display = 'flex';
    }

    async function openEditRequisitionModal(reqId) {
        try {
            const req = await window.HiringManagerApi.getRequisition(reqId);
            state.activeRequisition = req;

            if (elements.reqModalTitle) {
                elements.reqModalTitle.textContent = `Edit Requisition ${req.requisitionNumber || 'REQ-' + req.id}`;
            }

            // Populate form
            document.getElementById('req-id-hidden').value = req.id;
            document.getElementById('req-job-title').value = req.jobTitle || '';
            document.getElementById('req-department').value = req.department || '';
            document.getElementById('req-justification').value = req.hiringJustification || '';
            document.getElementById('req-employment-type').value = req.employmentType || 'FULL_TIME';
            document.getElementById('req-work-arrangement').value = req.workArrangement || 'HYBRID';
            document.getElementById('req-location').value = req.workLocation || '';
            document.getElementById('req-openings').value = req.openingsCount || 1;
            document.getElementById('req-priority').value = req.priority || 'MEDIUM';
            document.getElementById('req-skills').value = req.requiredSkills || '';
            document.getElementById('req-preferred-qual').value = req.preferredQualifications || '';
            document.getElementById('req-min-comp').value = req.minCompensation || '';
            document.getElementById('req-max-comp').value = req.maxCompensation || '';
            document.getElementById('req-target-date').value = req.targetHireDate || '';

            if (elements.reqModal) elements.reqModal.style.display = 'flex';
        } catch (error) {
            console.error('Failed to load requisition for editing:', error);
            showToast('Failed to load requisition details', 'error');
        }
    }

    function closeRequisitionModal() {
        if (elements.reqModal) elements.reqModal.style.display = 'none';
        state.activeRequisition = null;
    }

    async function handleSaveRequisition(submitImmediately = false) {
        const title = document.getElementById('req-job-title').value.trim();
        const department = document.getElementById('req-department').value.trim();
        const justification = document.getElementById('req-justification').value.trim();
        const openings = parseInt(document.getElementById('req-openings').value, 10) || 1;
        const headcount = document.getElementById('req-headcount-approved')?.value ? parseInt(document.getElementById('req-headcount-approved').value, 10) : openings;

        if (!title) {
            showToast('Job Title is required', 'warning');
            return;
        }
        if (!department) {
            showToast('Department is required', 'warning');
            return;
        }
        if (!justification) {
            showToast('Hiring Justification is required', 'warning');
            return;
        }

        const reqId = document.getElementById('req-id-hidden').value;
        const payload = {
            companyId: state.companyId,
            title: title,
            jobTitle: title,
            department: department,
            justification: justification,
            hiringJustification: justification,
            employmentType: document.getElementById('req-employment-type').value,
            workArrangement: document.getElementById('req-work-arrangement').value,
            location: document.getElementById('req-location').value.trim(),
            workLocation: document.getElementById('req-location').value.trim(),
            openingsCount: openings,
            headcountApproved: headcount,
            priority: document.getElementById('req-priority').value,
            requiredSkills: document.getElementById('req-skills').value.trim(),
            preferredQualifications: document.getElementById('req-preferred-qual').value.trim(),
            minSalary: document.getElementById('req-min-comp').value ? parseFloat(document.getElementById('req-min-comp').value) : null,
            maxSalary: document.getElementById('req-max-comp').value ? parseFloat(document.getElementById('req-max-comp').value) : null,
            minCompensation: document.getElementById('req-min-comp').value ? parseFloat(document.getElementById('req-min-comp').value) : null,
            maxCompensation: document.getElementById('req-max-comp').value ? parseFloat(document.getElementById('req-max-comp').value) : null,
            allocatedBudget: document.getElementById('req-allocated-budget')?.value ? parseFloat(document.getElementById('req-allocated-budget').value) : null,
            currency: document.getElementById('req-currency')?.value || 'USD',
            compensationCurrency: document.getElementById('req-currency')?.value || 'USD',
            minExperienceYears: document.getElementById('req-min-exp')?.value ? parseInt(document.getElementById('req-min-exp').value, 10) : null,
            maxExperienceYears: document.getElementById('req-max-exp')?.value ? parseInt(document.getElementById('req-max-exp').value, 10) : null,
            team: document.getElementById('req-team')?.value?.trim() || null,
            educationRequirements: document.getElementById('req-education')?.value?.trim() || null,
            targetHiringDate: document.getElementById('req-target-date').value || null,
            targetHireDate: document.getElementById('req-target-date').value || null,
            workflowTemplateId: document.getElementById('req-workflow-template')?.value ? parseInt(document.getElementById('req-workflow-template').value, 10) : null
        };

        try {
            let savedReq;
            if (reqId) {
                savedReq = await window.HiringManagerApi.updateRequisition(reqId, payload);
                if (submitImmediately) {
                    await window.HiringManagerApi.submitRequisition(reqId);
                    showToast('Requisition updated and submitted for approval!', 'success');
                } else {
                    showToast('Requisition draft updated successfully', 'success');
                }
            } else {
                savedReq = await window.HiringManagerApi.createRequisition(payload);
                if (submitImmediately) {
                    await window.HiringManagerApi.submitRequisition(savedReq.id);
                    showToast('Requisition created and submitted for approval!', 'success');
                } else {
                    showToast('Requisition draft saved successfully', 'success');
                }
            }

            closeRequisitionModal();
            await refreshAllData();
        } catch (error) {
            console.error('Error saving requisition:', error);
            showToast(error.message || 'Error saving requisition', 'error');
        }
    }

    // ==========================================
    // DECISION MODAL (APPROVE / REJECT / CHANGES)
    // ==========================================

    function openDecisionModal(reqId, defaultAction = 'APPROVE') {
        const req = state.requisitions.find(r => r.id == reqId);
        if (!req) return;

        state.activeRequisition = req;
        document.getElementById('decision-req-id-hidden').value = req.id;
        elements.decisionType.value = defaultAction;
        elements.decisionNotesInput.value = '';
        elements.decisionReasonInput.value = '';

        updateDecisionModalUI();
        if (elements.decisionModal) elements.decisionModal.style.display = 'flex';
    }

    function updateDecisionModalUI() {
        const type = elements.decisionType.value;
        const req = state.activeRequisition;
        const reqNum = req ? (req.requisitionNumber || 'REQ-' + req.id) : '';

        if (type === 'APPROVE') {
            elements.decisionTitle.textContent = `Approve Requisition (${reqNum})`;
            elements.decisionReasonGroup.style.display = 'none';
            elements.btnConfirmDecision.textContent = 'Confirm Approval';
            elements.btnConfirmDecision.className = 'btn-primary-action';
            elements.btnConfirmDecision.style.background = '#059669';
        } else if (type === 'REQUEST_CHANGES') {
            elements.decisionTitle.textContent = `Request Changes (${reqNum})`;
            elements.decisionReasonGroup.style.display = 'block';
            elements.decisionReasonLabel.textContent = 'Change Request Feedback (Mandatory):';
            elements.btnConfirmDecision.textContent = 'Send Change Request';
            elements.btnConfirmDecision.className = 'btn-primary-action';
            elements.btnConfirmDecision.style.background = '#D97706';
        } else if (type === 'REJECT') {
            elements.decisionTitle.textContent = `Reject Requisition (${reqNum})`;
            elements.decisionReasonGroup.style.display = 'block';
            elements.decisionReasonLabel.textContent = 'Rejection Reason (Mandatory):';
            elements.btnConfirmDecision.textContent = 'Confirm Rejection';
            elements.btnConfirmDecision.className = 'btn-primary-action';
            elements.btnConfirmDecision.style.background = '#DC2626';
        }
    }

    function closeDecisionModal() {
        if (elements.decisionModal) elements.decisionModal.style.display = 'none';
        state.activeRequisition = null;
    }

    async function handleConfirmDecision() {
        const reqId = document.getElementById('decision-req-id-hidden').value;
        const decision = elements.decisionType.value;
        const reason = elements.decisionReasonInput.value.trim();
        const notes = elements.decisionNotesInput.value.trim();

        if (decision !== 'APPROVE' && !reason) {
            showToast('Please provide a reason or actionable feedback.', 'warning');
            return;
        }

        const payload = {
            decision: decision,
            reason: reason || undefined,
            reviewerNotes: notes || undefined
        };

        try {
            await window.HiringManagerApi.decideRequisition(reqId, payload);
            showToast(`Requisition decision '${decision}' processed successfully`, 'success');
            closeDecisionModal();
            await refreshAllData();
        } catch (error) {
            console.error('Decision error:', error);
            showToast(error.message || 'Failed to process decision', 'error');
        }
    }

    // ==========================================
    // AUDIT TIMELINE MODAL
    // ==========================================

    // ==========================================
    // MULTI-STAGE APPROVAL & HEADCOUNT MODAL (MODULE 61)
    // ==========================================

    async function openStagesModal(reqId) {
        try {
            const req = state.requisitions.find(r => r.id == reqId) || await window.HiringManagerApi.getRequisition(reqId);
            state.activeRequisition = req;

            const stagesModal = document.getElementById('stages-modal');
            const subtitle = document.getElementById('stages-modal-subtitle');
            if (subtitle) {
                subtitle.textContent = `${req.requisitionNumber || 'REQ-' + req.id} • ${req.title || req.jobTitle || 'Requisition'} (${req.department || 'General'})`;
            }

            // Headcount summary
            try {
                const hcSummary = await window.HiringManagerApi.getHeadcountSummary(reqId);
                const approved = hcSummary.approvedHeadcount || req.openingsCount || 1;
                const filled = hcSummary.filledHeadcount || 0;
                const remaining = hcSummary.remainingHeadcount !== undefined ? hcSummary.remainingHeadcount : Math.max(0, approved - filled);
                const rate = hcSummary.fillRatePercentage || (approved > 0 ? Math.round((filled / approved) * 100) : 0);

                if (document.getElementById('hc-requested')) document.getElementById('hc-requested').textContent = hcSummary.requestedHeadcount || req.openingsCount || 1;
                if (document.getElementById('hc-approved')) document.getElementById('hc-approved').textContent = approved;
                if (document.getElementById('hc-filled')) document.getElementById('hc-filled').textContent = filled;
                if (document.getElementById('hc-remaining')) document.getElementById('hc-remaining').textContent = remaining;
                if (document.getElementById('hc-fill-rate')) document.getElementById('hc-fill-rate').textContent = `Fill Rate: ${rate}%`;
                if (document.getElementById('hc-progress-bar')) document.getElementById('hc-progress-bar').style.width = `${Math.min(100, rate)}%`;

                const budget = hcSummary.allocatedBudget ? `${hcSummary.currency || 'USD'} ${Number(hcSummary.allocatedBudget).toLocaleString()}` : 'Not Specified';
                if (document.getElementById('hc-budget-label')) document.getElementById('hc-budget-label').textContent = `Allocated Budget: ${budget}`;

                const pill = document.getElementById('headcount-pill');
                if (pill) {
                    if (hcSummary.isFullyFilled) {
                        pill.className = 'status-pill pill-stage-approved';
                        pill.textContent = 'Fully Fulfilled';
                    } else if (filled > 0) {
                        pill.className = 'status-pill pill-stage-changes';
                        pill.textContent = 'Partially Filled';
                    } else {
                        pill.className = 'status-pill pill-stage-pending';
                        pill.textContent = 'Open Vacancies';
                    }
                }
            } catch (hcErr) {
                console.warn('Headcount summary fetch warning:', hcErr);
            }

            // Stepper stages
            const stepperContainer = document.getElementById('stages-stepper-container');
            if (stepperContainer) {
                stepperContainer.innerHTML = '';

                let stages = [];
                try {
                    stages = await window.HiringManagerApi.getApprovalStages(reqId);
                } catch (sErr) {
                    stages = req.approvalStages || [];
                }

                if (!stages || stages.length === 0) {
                    stepperContainer.innerHTML = '<div style="color:#64748B; font-size:12.5px; padding:8px;">Standard single-reviewer administrative approval policy active.</div>';
                } else {
                    stages.forEach((stg) => {
                        const stepCard = document.createElement('div');
                        const isActive = (stg.stageOrder === (req.currentApprovalStage || 1)) && (req.status === 'SUBMITTED' || req.status === 'UNDER_REVIEW');
                        const isApproved = stg.status === 'APPROVED';
                        const isRejected = stg.status === 'REJECTED';
                        const isChanges = stg.status === 'CHANGES_REQUESTED';

                        let cardClass = 'stage-step-card';
                        if (isActive) cardClass += ' stage-active';
                        if (isApproved) cardClass += ' stage-approved';
                        if (isRejected) cardClass += ' stage-rejected';
                        if (isChanges) cardClass += ' stage-changes';

                        let pillClass = 'pill-stage-pending';
                        if (isApproved) pillClass = 'pill-stage-approved';
                        if (isRejected) pillClass = 'pill-stage-rejected';
                        if (isChanges) pillClass = 'pill-stage-changes';

                        stepCard.className = cardClass;
                        stepCard.innerHTML = `
                            <div class="stage-step-left">
                                <div class="stage-step-number">${isApproved ? '&#10003;' : stg.stageOrder}</div>
                                <div>
                                    <div class="stage-name-text">${escapeHtml(stg.stageName)}</div>
                                    <div class="stage-role-text">Approver: ${escapeHtml(stg.approverName || stg.approverRole || 'Company Admin')}</div>
                                </div>
                            </div>
                            <div style="display:flex; align-items:center; gap:8px;">
                                ${stg.decidedAt ? `<span style="font-size:11px; color:#64748B;">${formatDate(stg.decidedAt)}</span>` : ''}
                                <span class="status-pill ${pillClass}">${stg.status}</span>
                            </div>
                        `;
                        stepperContainer.appendChild(stepCard);
                    });
                }
            }

            // Stage Action Box
            const actionBox = document.getElementById('stage-action-box');
            const canApprove = isApproverRole() && (req.status === 'SUBMITTED' || req.status === 'UNDER_REVIEW');
            if (actionBox && canApprove) {
                actionBox.style.display = 'block';
                const currentStageOrder = req.currentApprovalStage || 1;

                const btnApprove = document.getElementById('btn-stage-approve');
                if (btnApprove) {
                    btnApprove.onclick = async () => {
                        const notes = document.getElementById('stage-decision-notes').value.trim();
                        try {
                            await window.HiringManagerApi.approveApprovalStage(reqId, currentStageOrder, notes, req.version);
                            showToast(`Stage ${currentStageOrder} approved successfully!`, 'success');
                            if (stagesModal) stagesModal.style.display = 'none';
                            await refreshAllData();
                        } catch (err) {
                            showToast(err.message || 'Error approving stage', 'error');
                        }
                    };
                }

                const btnChanges = document.getElementById('btn-stage-changes');
                if (btnChanges) {
                    btnChanges.onclick = async () => {
                        const feedback = document.getElementById('stage-decision-notes').value.trim();
                        if (!feedback) {
                            showToast('Feedback is mandatory when requesting changes', 'warning');
                            return;
                        }
                        try {
                            await window.HiringManagerApi.requestChangesApprovalStage(reqId, currentStageOrder, feedback, req.version);
                            showToast(`Changes requested for Stage ${currentStageOrder}`, 'info');
                            if (stagesModal) stagesModal.style.display = 'none';
                            await refreshAllData();
                        } catch (err) {
                            showToast(err.message || 'Error requesting changes', 'error');
                        }
                    };
                }

                const btnReject = document.getElementById('btn-stage-reject');
                if (btnReject) {
                    btnReject.onclick = async () => {
                        const reason = document.getElementById('stage-decision-notes').value.trim();
                        if (!reason) {
                            showToast('Rejection reason is mandatory', 'warning');
                            return;
                        }
                        try {
                            await window.HiringManagerApi.rejectApprovalStage(reqId, currentStageOrder, reason, req.version);
                            showToast(`Requisition rejected at Stage ${currentStageOrder}`, 'error');
                            if (stagesModal) stagesModal.style.display = 'none';
                            await refreshAllData();
                        } catch (err) {
                            showToast(err.message || 'Error rejecting stage', 'error');
                        }
                    };
                }
            } else if (actionBox) {
                actionBox.style.display = 'none';
            }

            // Close button if approved
            const btnCloseReq = document.getElementById('btn-close-req-direct');
            if (btnCloseReq && req.status === 'APPROVED') {
                btnCloseReq.style.display = 'inline-block';
                btnCloseReq.onclick = async () => {
                    if (!confirm('Are you sure you want to close this requisition?')) return;
                    try {
                        await window.HiringManagerApi.closeRequisition(reqId, 'Manually closed by administrator', req.version);
                        showToast('Requisition marked as closed', 'info');
                        if (stagesModal) stagesModal.style.display = 'none';
                        await refreshAllData();
                    } catch (err) {
                        showToast(err.message || 'Error closing requisition', 'error');
                    }
                };
            } else if (btnCloseReq) {
                btnCloseReq.style.display = 'none';
            }

            // Close button wire
            const btnCloseModal = document.getElementById('btn-close-stages-modal');
            if (btnCloseModal) {
                btnCloseModal.onclick = () => {
                    if (stagesModal) stagesModal.style.display = 'none';
                };
            }

            if (stagesModal) stagesModal.style.display = 'flex';
        } catch (err) {
            console.error('Error opening stages modal:', err);
            showToast(err.message || 'Error opening stages modal', 'error');
        }
    }

    async function openAuditModal(reqId) {
        try {
            const req = state.requisitions.find(r => r.id == reqId) || await window.HiringManagerApi.getRequisition(reqId);
            if (elements.auditModalReqNumber) {
                elements.auditModalReqNumber.textContent = `${req.requisitionNumber || 'REQ-' + req.id} — ${req.jobTitle}`;
            }

            elements.auditTimeline.innerHTML = '<div style="padding:20px; text-align:center; color:#64748B;">Loading timeline...</div>';
            if (elements.auditModal) elements.auditModal.style.display = 'flex';

            const audits = await window.HiringManagerApi.getRequisitionAudits(reqId);
            renderAuditTimeline(audits);
        } catch (error) {
            console.error('Error fetching requisition audits:', error);
            showToast('Failed to load audit history', 'error');
        }
    }

    function renderAuditTimeline(audits) {
        if (!elements.auditTimeline) return;
        elements.auditTimeline.innerHTML = '';

        if (!audits || audits.length === 0) {
            elements.auditTimeline.innerHTML = '<div style="padding:20px; text-align:center; color:#64748B;">No audit history recorded yet.</div>';
            return;
        }

        audits.forEach(entry => {
            const item = document.createElement('div');
            item.className = 'timeline-item';

            const dotClass = getTimelineDotClass(entry.action);

            item.innerHTML = `
                <div class="timeline-dot ${dotClass}"></div>
                <div class="timeline-content">
                    <div class="timeline-header">
                        <span class="timeline-action">${escapeHtml(formatActionLabel(entry.action))}</span>
                        <span class="timeline-time">${formatDateTime(entry.createdAt)}</span>
                    </div>
                    <div class="timeline-meta">
                        By <strong>${escapeHtml(entry.actorName || 'System User')}</strong> (${escapeHtml(entry.actorRole || 'MEMBER')})
                        ${entry.fromStatus ? ` &bull; <span style="font-size:11px; color:#64748B;">${entry.fromStatus} &rarr; ${entry.toStatus}</span>` : ''}
                    </div>
                    ${entry.reason ? `<div class="timeline-reason"><strong>Reason / Feedback:</strong> ${escapeHtml(entry.reason)}</div>` : ''}
                    ${entry.reviewerNotes ? `<div class="timeline-notes"><strong>Notes:</strong> ${escapeHtml(entry.reviewerNotes)}</div>` : ''}
                </div>
            `;

            elements.auditTimeline.appendChild(item);
        });
    }

    function closeAuditModal() {
        if (elements.auditModal) elements.auditModal.style.display = 'none';
    }

    // ==========================================
    // EXPORT TO CSV
    // ==========================================

    function exportRequisitionsToCsv() {
        if (!state.requisitions || state.requisitions.length === 0) {
            showToast('No requisitions to export', 'warning');
            return;
        }

        const headers = ['Requisition Number', 'Job Title', 'Department', 'Location', 'Priority', 'Status', 'Openings', 'Applicants', 'Target Hire Date', 'Job Posting ID'];
        const rows = state.requisitions.map(r => [
            r.requisitionNumber || `REQ-${r.id}`,
            r.jobTitle,
            r.department || '',
            `${r.workLocation || ''} (${r.workArrangement || ''})`,
            r.priority || '',
            r.status || '',
            r.openingsCount || 1,
            r.applicantCount || 0,
            r.targetHireDate || '',
            r.jobPostingId || ''
        ]);

        let csvContent = 'data:text/csv;charset=utf-8,';
        csvContent += headers.map(h => `"${h}"`).join(',') + '\r\n';
        rows.forEach(row => {
            csvContent += row.map(val => `"${String(val).replace(/"/g, '""')}"`).join(',') + '\r\n';
        });

        const encodedUri = encodeURI(csvContent);
        const link = document.createElement('a');
        link.setAttribute('href', encodedUri);
        link.setAttribute('download', `Requisitions_Export_${new Date().toISOString().slice(0, 10)}.csv`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        showToast('Exported requisitions to CSV', 'success');
    }

    // ==========================================
    // EVENT LISTENERS & UI WIRING
    // ==========================================

    function setupEventListeners() {
        // Tab switching
        document.querySelectorAll('.tab-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                state.currentTab = btn.getAttribute('data-tab') || 'all';
                state.page = 0;
                loadRequisitions();
            });
        });

        // Search debouncing
        if (elements.searchInput) {
            elements.searchInput.addEventListener('input', (e) => {
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                    state.searchQuery = e.target.value.trim();
                    state.page = 0;
                    loadRequisitions();
                }, 300);
            });
        }

        // Dropdown filters
        if (elements.statusFilter) {
            elements.statusFilter.addEventListener('change', (e) => {
                state.statusFilter = e.target.value;
                state.page = 0;
                loadRequisitions();
            });
        }

        if (elements.priorityFilter) {
            elements.priorityFilter.addEventListener('change', (e) => {
                state.priorityFilter = e.target.value;
                state.page = 0;
                loadRequisitions();
            });
        }

        if (elements.departmentFilter) {
            elements.departmentFilter.addEventListener('change', (e) => {
                state.departmentFilter = e.target.value;
                state.page = 0;
                loadRequisitions();
            });
        }

        if (elements.myOnlyToggle) {
            elements.myOnlyToggle.addEventListener('change', (e) => {
                state.myOnly = e.target.checked;
                state.page = 0;
                loadRequisitions();
            });
        }

        if (elements.refreshBtn) {
            elements.refreshBtn.addEventListener('click', () => refreshAllData());
        }

        if (elements.exportCsvBtn) {
            elements.exportCsvBtn.addEventListener('click', () => exportRequisitionsToCsv());
        }

        if (elements.createReqBtn) {
            elements.createReqBtn.addEventListener('click', () => openCreateRequisitionModal());
        }

        // Requisition Modal buttons
        if (elements.btnSaveDraft) {
            elements.btnSaveDraft.addEventListener('click', () => handleSaveRequisition(false));
        }

        if (elements.btnSubmitReq) {
            elements.btnSubmitReq.addEventListener('click', () => handleSaveRequisition(true));
        }

        if (elements.btnCloseReqModal) {
            elements.btnCloseReqModal.addEventListener('click', () => closeRequisitionModal());
        }

        // Decision Modal buttons
        if (elements.decisionType) {
            elements.decisionType.addEventListener('change', () => updateDecisionModalUI());
        }

        if (elements.btnConfirmDecision) {
            elements.btnConfirmDecision.addEventListener('click', () => handleConfirmDecision());
        }

        if (elements.btnCloseDecisionModal) {
            elements.btnCloseDecisionModal.addEventListener('click', () => closeDecisionModal());
        }

        // Audit Modal buttons
        if (elements.btnCloseAuditModal) {
            elements.btnCloseAuditModal.addEventListener('click', () => closeAuditModal());
        }

        // Close popovers and modals on outside click
        document.addEventListener('click', (e) => {
            if (!e.target.closest('.btn-more-actions') && !e.target.closest('.req-action-popover')) {
                closeAllPopovers();
            }
        });
    }

    // ==========================================
    // PAGINATION
    // ==========================================

    function renderPagination(page, totalPages, totalElements) {
        if (!elements.paginationContainer) return;
        elements.paginationContainer.innerHTML = '';

        if (totalPages <= 1) return;

        const nav = document.createElement('div');
        nav.className = 'pagination-controls';

        // Prev
        const prevBtn = document.createElement('button');
        prevBtn.className = `btn-pagination ${page === 0 ? 'disabled' : ''}`;
        prevBtn.textContent = '« Prev';
        prevBtn.disabled = page === 0;
        prevBtn.addEventListener('click', () => {
            if (state.page > 0) {
                state.page--;
                loadRequisitions();
            }
        });
        nav.appendChild(prevBtn);

        // Page info
        const info = document.createElement('span');
        info.className = 'pagination-info';
        info.textContent = `Page ${page + 1} of ${totalPages} (${totalElements} requisitions)`;
        nav.appendChild(info);

        // Next
        const nextBtn = document.createElement('button');
        nextBtn.className = `btn-pagination ${page >= totalPages - 1 ? 'disabled' : ''}`;
        nextBtn.textContent = 'Next »';
        nextBtn.disabled = page >= totalPages - 1;
        nextBtn.addEventListener('click', () => {
            if (state.page < state.totalPages - 1) {
                state.page++;
                loadRequisitions();
            }
        });
        nav.appendChild(nextBtn);

        elements.paginationContainer.appendChild(nav);
    }

    function setTableLoading(isLoading) {
        state.isLoading = isLoading;
        if (elements.tableLoading) {
            elements.tableLoading.style.display = isLoading ? 'block' : 'none';
        }
    }

    // ==========================================
    // UTILITY & FORMATTING FUNCTIONS
    // ==========================================

    function getPriorityBadgeClass(priority) {
        switch (priority) {
            case 'URGENT': return 'priority-urgent';
            case 'HIGH': return 'priority-high';
            case 'LOW': return 'priority-low';
            default: return 'priority-medium';
        }
    }

    function getStatusPillClass(status) {
        switch (status) {
            case 'APPROVED': return 'completed';
            case 'UNDER_REVIEW': return 'progress';
            case 'SUBMITTED': return 'submitted';
            case 'CHANGES_REQUESTED': return 'warning';
            case 'REJECTED': return 'rejected';
            case 'CANCELLED': return 'cancelled';
            default: return 'draft';
        }
    }

    function formatStatusLabel(status) {
        switch (status) {
            case 'APPROVED': return 'Approved';
            case 'UNDER_REVIEW': return 'Under Review';
            case 'SUBMITTED': return 'Submitted';
            case 'CHANGES_REQUESTED': return 'Changes Requested';
            case 'REJECTED': return 'Rejected';
            case 'CANCELLED': return 'Cancelled';
            case 'DRAFT': return 'Draft';
            default: return status || 'Unknown';
        }
    }

    function formatEmploymentType(empType) {
        switch (empType) {
            case 'FULL_TIME': return 'Full Time';
            case 'PART_TIME': return 'Part Time';
            case 'CONTRACT': return 'Contract';
            case 'INTERN': return 'Internship';
            default: return empType || 'Full Time';
        }
    }

    function getTimelineDotClass(action) {
        switch (action) {
            case 'APPROVED': return 'dot-green';
            case 'REJECTED': return 'dot-red';
            case 'CHANGES_REQUESTED': return 'dot-yellow';
            case 'SUBMITTED':
            case 'RESUBMITTED': return 'dot-blue';
            case 'CONVERTED_TO_JOB': return 'dot-purple';
            default: return 'dot-gray';
        }
    }

    function formatActionLabel(action) {
        switch (action) {
            case 'CREATED': return 'Requisition Draft Created';
            case 'UPDATED': return 'Draft Updated';
            case 'SUBMITTED': return 'Submitted for Approval';
            case 'RESUBMITTED': return 'Resubmitted after Changes';
            case 'REVIEW_STARTED': return 'Review Started';
            case 'CHANGES_REQUESTED': return 'Changes Requested';
            case 'APPROVED': return 'Requisition Approved';
            case 'REJECTED': return 'Requisition Rejected';
            case 'CANCELLED': return 'Requisition Cancelled';
            case 'CONVERTED_TO_JOB': return 'Converted to Canonical Job';
            default: return action;
        }
    }

    function formatDate(dateStr) {
        if (!dateStr) return '';
        try {
            const d = new Date(dateStr);
            return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
        } catch (e) {
            return dateStr;
        }
    }

    function formatDateTime(dateStr) {
        if (!dateStr) return '';
        try {
            const d = new Date(dateStr);
            return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return dateStr;
        }
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function showToast(message, type = 'info') {
        const container = elements.toastContainer || document.body;
        const toast = document.createElement('div');
        toast.className = `custom-toast toast-${type}`;
        toast.textContent = message;

        container.appendChild(toast);
        setTimeout(() => toast.classList.add('show'), 10);
        setTimeout(() => {
            toast.classList.remove('show');
            setTimeout(() => toast.remove(), 300);
        }, 4000);
    }

    // Run on DOM Content Loaded
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }

})();
