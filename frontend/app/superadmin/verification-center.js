/**
 * Super Admin — Verification Center Module
 * Enterprise SaaS UI/UX Implementation (Frontend-Only with Mock Data)
 */

(function() {
    'use strict';

    // ==========================================
    // 1. DYNAMIC VERIFICATION CASES
    // ==========================================
    const mockVerificationCases = [];

        // ==========================================
    // 2. STATE MANAGEMENT OBJECT
    // ==========================================
    const state = {
        cases: JSON.parse(JSON.stringify(mockVerificationCases)),
        currentPage: 1,
        pageSize: 10,
        searchQuery: '',
        filters: {
            status: 'ALL',
            stage: 'ALL',
            priority: 'ALL',
            reviewer: 'ALL',
            country: 'ALL'
        },
        sortKey: 'NEWEST',
        activeSavedView: 'ALL',
        activeCaseId: null,
        activeTab: 'overview',
        
        activeModal: null,
        activeDocument: null
    };

    // Reviewer List for assignment modal
    const systemReviewers = [
        { name: 'Sarah Jenkins', email: 'sarah.jenkins@hyrrapp.com', role: 'Compliance Lead' },
        { name: 'Marcus Vance', email: 'marcus.vance@hyrrapp.com', role: 'Senior Verification Officer' },
        { name: 'David Chen', email: 'david.chen@hyrrapp.com', role: 'Verification Analyst' },
        { name: 'Unassigned', email: '', role: 'Unassigned Queue' }
    ];

    // Saved Views Presets
    const savedViewPresets = {
        'PENDING_MY': { status: 'PENDING_REVIEW', reviewer: 'ASSIGNED', name: 'My Pending Reviews' },
        'HIGH_PRIORITY': { priority: 'HIGH', name: 'High Priority' },
        'DOCS_PENDING': { status: 'DOCUMENTS_REQUIRED', name: 'Documents Pending' },
        'FINAL_REVIEW': { stage: 'FINAL_REVIEW', name: 'Final Review' }
    };

    // ==========================================
    // 3. CORE COMPUTED & FILTER FUNCTIONS
    // ==========================================
    function getFilteredCases() {
        return state.cases.filter(c => {
            if (state.searchQuery) {
                const q = state.searchQuery.toLowerCase().trim();
                const matchId = c.id.toLowerCase().includes(q);
                const matchComp = c.companyName.toLowerCase().includes(q) || c.legalName.toLowerCase().includes(q);
                const matchOwner = c.ownerName.toLowerCase().includes(q) || c.ownerEmail.toLowerCase().includes(q);
                const matchDomain = c.domain.toLowerCase().includes(q) || c.website.toLowerCase().includes(q);
                if (!matchId && !matchComp && !matchOwner && !matchDomain) return false;
            }

            if (state.filters.status !== 'ALL' && c.status !== state.filters.status) return false;
            if (state.filters.stage !== 'ALL' && c.currentStage !== state.filters.stage) return false;
            if (state.filters.priority !== 'ALL' && c.priority !== state.filters.priority) return false;
            
            if (state.filters.reviewer === 'UNASSIGNED' && c.reviewer !== 'Unassigned') return false;
            if (state.filters.reviewer === 'ASSIGNED' && c.reviewer === 'Unassigned') return false;

            if (state.filters.country !== 'ALL' && c.country !== state.filters.country) return false;

            return true;
        }).sort((a, b) => {
            if (state.sortKey === 'NEWEST') return b.id.localeCompare(a.id);
            if (state.sortKey === 'OLDEST') return a.id.localeCompare(b.id);
            if (state.sortKey === 'COMPANY_NAME') return a.companyName.localeCompare(b.companyName);
            if (state.sortKey === 'PRIORITY') {
                const pMap = { URGENT: 4, HIGH: 3, NORMAL: 2, LOW: 1 };
                return (pMap[b.priority] || 0) - (pMap[a.priority] || 0);
            }
            if (state.sortKey === 'STAGE') return a.currentStage.localeCompare(b.currentStage);
            return 0;
        });
    }

    function getPaginatedCases(filtered) {
        const start = (state.currentPage - 1) * state.pageSize;
        return filtered.slice(start, start + state.pageSize);
    }

    function computeStats() {
        const stats = {
            pending: 0, underReview: 0, changesRequested: 0, docsPending: 0,
            finalReview: 0, approved: 0, rejected: 0, escalated: 0
        };

        state.cases.forEach(c => {
            if (c.status === 'PENDING_REVIEW') stats.pending++;
            else if (c.status === 'UNDER_REVIEW') stats.underReview++;
            else if (c.status === 'CHANGES_REQUESTED') stats.changesRequested++;
            else if (c.status === 'DOCUMENTS_REQUIRED') stats.docsPending++;
            else if (c.status === 'FINAL_REVIEW') stats.finalReview++;
            else if (c.status === 'APPROVED') stats.approved++;
            else if (c.status === 'REJECTED') stats.rejected++;
            else if (c.status === 'ESCALATED') stats.escalated++;
        });

        return stats;
    }

    // ==========================================
    // 4. UI RENDER ENGINE
    // ==========================================
    async function initVerificationCenter() {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch('/api/super-admin/verifications', {
                headers: token ? { 'Authorization': `Bearer ${token}` } : {}
            });
            if (res.ok) {
                const data = await res.json();
                const items = data?.data?.content || (Array.isArray(data?.data) ? data.data : []);
                if (items && items.length > 0) {
                    state.cases = items;
                } else {
                    state.cases = [];
                }
            }
        } catch (e) {
            console.warn('Could not load live verification cases:', e);
        }
        renderStatCards();
        renderTable();
        setupEventListeners();
    }

    function renderStatCards() {
        const container = document.getElementById('vc-stat-cards-container');
        if (!container) return;

        const stats = computeStats();

        const cardsConfig = [
            { label: 'Pending Review', value: stats.pending, sub: '+3 today', color: 'orange' },
            { label: 'Under Review', value: stats.underReview, sub: 'Active reviews', color: 'blue' },
            { label: 'Changes Requested', value: stats.changesRequested, sub: 'Awaiting applicant', color: 'amber' },
            { label: 'Documents Pending', value: stats.docsPending, sub: 'Awaiting upload', color: 'orange' },
            { label: 'Final Review', value: stats.finalReview, sub: 'Ready for decision', color: 'purple' },
            { label: 'Approved', value: stats.approved, sub: 'This month', color: 'green' },
            { label: 'Rejected', value: stats.rejected, sub: 'Compliance block', color: 'red' },
            { label: 'Escalated', value: stats.escalated, sub: 'Senior review', color: 'dark' }
        ];

        container.innerHTML = cardsConfig.map(card => `
            <div class="vc-stat-card vc-stat-${card.color}">
                <div class="vc-stat-top">
                    <span class="vc-stat-label">${card.label}</span>
                    <span class="vc-stat-badge ${card.color}">${card.value}</span>
                </div>
                <div class="vc-stat-value-row">
                    <span class="vc-stat-number">${card.value}</span>
                    <span class="vc-stat-subtext">${card.sub}</span>
                </div>
            </div>
        `).join('');
    }

    function renderTable() {
        const tbody = document.getElementById('vc-table-body');
        const paginationInfo = document.getElementById('vc-pagination-info');
        const paginationControls = document.getElementById('vc-pagination-controls');
        if (!tbody) return;

        const filtered = getFilteredCases();
        const paginated = getPaginatedCases(filtered);

        if (filtered.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9">
                        <div class="vc-empty-state">
                            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/><line x1="8" y1="11" x2="14" y2="11"/></svg>
                            <h3 class="vc-empty-title">No verification cases found</h3>
                            <p class="vc-empty-desc">Try adjusting your search keywords or clearing filters.</p>
                            <button class="sa-btn-secondary" id="btn-vc-reset-filters" style="margin-top: 12px;">Reset Filters</button>
                        </div>
                    </td>
                </tr>
            `;
            if (paginationInfo) paginationInfo.textContent = 'Showing 0 of 0 cases';
            if (paginationControls) paginationControls.innerHTML = '';
            return;
        }

        tbody.innerHTML = paginated.map(item => {
            const statusClass = getStatusClass(item.status);
            const stageLabel = getStageLabel(item.currentStage);
            const statusLabel = getStatusLabel(item.status);
            const priorityClass = getPriorityClass(item.priority);
            const logoSvg = item.logoUrl ? `<img src="${item.logoUrl}" class="vc-table-logo-img" alt="Logo">` : `<div class="vc-table-avatar-placeholder">${item.companyName.substring(0, 2).toUpperCase()}</div>`;

            return `
                <tr data-case-id="${item.id}" class="vc-table-row">
                    <td class="vc-td-id">
                        <a class="vc-case-id-link" data-action="view" data-id="${item.id}">${item.id}</a>
                    </td>
                    <td>
                        <div class="vc-company-cell">
                            ${logoSvg}
                            <div>
                                <div class="vc-company-name">${item.companyName}</div>
                                <div class="vc-company-domain">${item.domain}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="vc-owner-cell">
                            <div class="vc-owner-name">${item.ownerName}</div>
                            <div class="vc-owner-email">${item.ownerEmail}</div>
                        </div>
                    </td>
                    <td>
                        <span class="vc-stage-badge">${stageLabel}</span>
                    </td>
                    <td>
                        <span class="sa-status-badge-pill ${statusClass}">● ${statusLabel}</span>
                    </td>
                    <td>
                        <span class="vc-priority-badge ${priorityClass}">${item.priority}</span>
                    </td>
                    <td class="vc-td-date">${item.submittedDate}</td>
                    <td>
                        <span class="vc-reviewer-tag ${item.reviewer === 'Unassigned' ? 'unassigned' : ''}">${item.reviewer}</span>
                    </td>
                    <td class="vc-td-actions">
                        <button class="sa-btn-secondary sa-btn-sm btn-vc-view-case" data-action="view" data-id="${item.id}">View</button>
                    </td>
                </tr>
            `;
        }).join('');

        const total = filtered.length;
        const start = (state.currentPage - 1) * state.pageSize + 1;
        const end = Math.min(state.currentPage * state.pageSize, total);
        if (paginationInfo) {
            paginationInfo.textContent = `Showing ${start}–${end} of ${total} cases`;
        }

        if (paginationControls) {
            const totalPages = Math.ceil(total / state.pageSize);
            let pageBtns = '';
            for (let i = 1; i <= totalPages; i++) {
                pageBtns += `<button class="sa-page-btn ${i === state.currentPage ? 'active' : ''}" data-page="${i}">${i}</button>`;
            }

            paginationControls.innerHTML = `
                <button class="sa-page-btn" id="vc-page-prev" ${state.currentPage === 1 ? 'disabled' : ''}>Previous</button>
                <div style="display:inline-flex; gap:4px;">${pageBtns}</div>
                <button class="sa-page-btn" id="vc-page-next" ${state.currentPage === totalPages || totalPages === 0 ? 'disabled' : ''}>Next</button>
            `;
        }
    }

    function getStatusClass(status) {
        switch (status) {
            case 'APPROVED': return 'green';
            case 'UNDER_REVIEW': return 'blue';
            case 'FINAL_REVIEW': return 'purple';
            case 'CHANGES_REQUESTED': return 'orange';
            case 'DOCUMENTS_REQUIRED': return 'amber';
            case 'PENDING_REVIEW': return 'gray';
            case 'REJECTED': return 'red';
            case 'ESCALATED': return 'purple-dark';
            default: return 'gray';
        }
    }

    function getStatusLabel(status) {
        switch (status) {
            case 'PENDING_REVIEW': return 'Pending Review';
            case 'UNDER_REVIEW': return 'Under Review';
            case 'CHANGES_REQUESTED': return 'Changes Requested';
            case 'DOCUMENTS_REQUIRED': return 'Documents Pending';
            case 'FINAL_REVIEW': return 'Final Review';
            case 'APPROVED': return 'Approved';
            case 'REJECTED': return 'Rejected';
            case 'ESCALATED': return 'Escalated';
            default: return status;
        }
    }

    function getStageLabel(stage) {
        switch (stage) {
            case 'REGISTRATION': return 'Registration';
            case 'COMPANY_INFORMATION': return 'Company Info';
            case 'BUSINESS_PROFILE': return 'Business Profile';
            case 'DOCUMENT_VERIFICATION': return 'Documents';
            case 'DOMAIN_VERIFICATION': return 'Domain Check';
            case 'FINAL_REVIEW': return 'Final Review';
            default: return stage;
        }
    }

    function getPriorityClass(p) {
        switch (p) {
            case 'URGENT': return 'urgent';
            case 'HIGH': return 'high';
            case 'NORMAL': return 'normal';
            case 'LOW': return 'low';
            default: return 'normal';
        }
    }

    // ==========================================
    // 5. CASE DETAIL EXPERIENCE
    // ==========================================
    function openCaseDetail(caseId) {
        const item = state.cases.find(c => c.id === caseId);
        if (!item) return;

        state.activeCaseId = caseId;
        state.activeTab = 'overview';

        const listSection = document.getElementById('view-company-verifications');
        const detailSection = document.getElementById('view-company-verifications-detail');
        if (listSection && detailSection) {
            listSection.style.display = 'none';
            detailSection.style.display = 'block';
        }

        renderCaseDetailHeader(item);
        renderWorkflowStepper(item);
        renderDetailTabContent(item);
    }

    function closeCaseDetail() {
        state.activeCaseId = null;
        const listSection = document.getElementById('view-company-verifications');
        const detailSection = document.getElementById('view-company-verifications-detail');
        if (listSection && detailSection) {
            detailSection.style.display = 'none';
            listSection.style.display = 'block';
        }
        renderTable();
        renderStatCards();
    }

    function renderCaseDetailHeader(item) {
        const headerEl = document.getElementById('vc-detail-header-container');
        if (!headerEl) return;

        const statusClass = getStatusClass(item.status);
        const statusLabel = getStatusLabel(item.status);

        headerEl.innerHTML = `
            <div class="vc-detail-header-top">
                <button class="sa-btn-secondary" id="btn-vc-back-to-list" style="gap:6px;">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="15 18 9 12 15 6"/></svg>
                    Back to Verification Center
                </button>
                
                <div class="vc-detail-header-actions">
                    <button class="sa-btn-secondary" id="btn-detail-assign-reviewer">
                        Assign Reviewer
                    </button>
                    <button class="sa-btn-secondary" id="btn-detail-request-changes" style="color: #EA580C; border-color: #FED7AA; background: #FFF7ED;">
                        Request Changes
                    </button>
                    <button class="sa-btn-secondary" id="btn-detail-reject" style="color: #DC2626; border-color: #FECACA; background: #FEF2F2;">
                        Reject Case
                    </button>
                    <button class="sa-btn-primary" id="btn-detail-approve-stage" style="background: #16A34A; border-color: #16A34A;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        Approve Stage
                    </button>
                </div>
            </div>

            <div class="vc-detail-title-card">
                <div class="vc-detail-title-row">
                    <div class="vc-detail-main-info">
                        <span class="vc-detail-case-tag">${item.id}</span>
                        <h1 class="vc-detail-title">${item.companyName}</h1>
                        <a href="${item.website}" target="_blank" class="vc-detail-website-link">${item.domain} ↗</a>
                    </div>
                    <div class="vc-detail-status-stack">
                        <span class="sa-status-badge-pill ${statusClass}" style="font-size:0.875rem; padding:6px 14px;">● ${statusLabel}</span>
                        <span class="vc-priority-badge ${getPriorityClass(item.priority)}">${item.priority} Priority</span>
                    </div>
                </div>

                <div class="vc-detail-summary-grid">
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Current Stage</span>
                        <span class="vc-summary-value">${getStageLabel(item.currentStage)}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Submitted</span>
                        <span class="vc-summary-value">${item.submittedDate}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Assigned Reviewer</span>
                        <span class="vc-summary-value">${item.reviewer}</span>
                    </div>
                    <div class="vc-summary-item">
                        <span class="vc-summary-label">Progress</span>
                        <div class="vc-progress-bar-wrap">
                            <div class="vc-progress-bar-fill" style="width: ${item.progress}%;"></div>
                            <span class="vc-progress-text">${item.progress}%</span>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderWorkflowStepper(item) {
        const container = document.getElementById('vc-detail-stepper-container');
        if (!container) return;

        const stages = [
            { key: 'REGISTRATION', label: 'Registration' },
            { key: 'COMPANY_INFORMATION', label: 'Company Info' },
            { key: 'BUSINESS_PROFILE', label: 'Business Profile' },
            { key: 'DOCUMENT_VERIFICATION', label: 'Documents' },
            { key: 'DOMAIN_VERIFICATION', label: 'Domain Check' },
            { key: 'FINAL_REVIEW', label: 'Final Review' }
        ];

        const currentIndex = stages.findIndex(s => s.key === item.currentStage);

        container.innerHTML = `
            <div class="vc-stepper-card">
                <h4 class="vc-stepper-title">Verification Workflow Sequence</h4>
                <div class="vc-stepper-line-wrap">
                    ${stages.map((stage, idx) => {
                        let stepState = 'upcoming';
                        let iconHtml = `<span>${idx + 1}</span>`;

                        if (idx < currentIndex || item.status === 'APPROVED') {
                            stepState = 'completed';
                            iconHtml = '✓';
                        } else if (idx === currentIndex) {
                            stepState = 'current';
                            iconHtml = '●';
                        }

                        return `
                            <div class="vc-step-item ${stepState}">
                                <div class="vc-step-circle">${iconHtml}</div>
                                <span class="vc-step-label">${stage.label}</span>
                            </div>
                        `;
                    }).join('<div class="vc-step-divider"></div>')}
                </div>
            </div>
        `;
    }

    function renderDetailTabContent(item) {
        const tabsNav = document.getElementById('vc-detail-tabs-nav');
        const tabPane = document.getElementById('vc-detail-tab-pane');
        if (!tabsNav || !tabPane) return;

        const tabs = [
            { id: 'overview', label: 'Overview' },
            { id: 'company', label: 'Company Identity' },
            { id: 'business', label: 'Business Profile' },
            { id: 'documents', label: `Documents (${item.documents.length})` },
            { id: 'verification', label: 'Verification Signals' },
            { id: 'reviews', label: `Reviews (${item.reviews.length})` },
            { id: 'audit', label: 'Audit Timeline' }
        ];

        tabsNav.innerHTML = tabs.map(t => `
            <button class="vc-tab-btn ${t.id === state.activeTab ? 'active' : ''}" data-tab="${t.id}">${t.label}</button>
        `).join('');

        switch (state.activeTab) {
            case 'overview': tabPane.innerHTML = renderOverviewTab(item); break;
            case 'company': tabPane.innerHTML = renderCompanyTab(item); break;
            case 'business': tabPane.innerHTML = renderBusinessTab(item); break;
            case 'documents': tabPane.innerHTML = renderDocumentsTab(item); break;
            case 'verification': tabPane.innerHTML = renderVerificationTab(item); break;
            case 'reviews': tabPane.innerHTML = renderReviewsTab(item); break;
            case 'audit': tabPane.innerHTML = renderAuditTab(item); break;
            default: tabPane.innerHTML = renderOverviewTab(item);
        }
    }

    function renderOverviewTab(item) {
        const warnings = item.signals.filter(s => s.status === 'WARNING' || s.status === 'FAIL');

        return `
            <div class="vc-tab-grid-2">
                <div>
                    <div class="vc-card vc-card-alert" style="margin-bottom:16px;">
                        <div class="vc-alert-icon info">ℹ</div>
                        <div>
                            <h4 class="vc-card-title">Required Action</h4>
                            <p class="vc-card-desc">Current Stage <strong>${getStageLabel(item.currentStage)}</strong> requires admin compliance review and stage approval.</p>
                        </div>
                    </div>

                    ${warnings.length > 0 ? `
                        <div class="vc-card vc-card-alert warning" style="margin-bottom:16px;">
                            <div class="vc-alert-icon warning">⚠️</div>
                            <div>
                                <h4 class="vc-card-title">Compliance Warnings Identified (${warnings.length})</h4>
                                <ul style="margin-top:6px; padding-left:18px; font-size:0.8125rem; color:#9A3412;">
                                    ${warnings.map(w => `<li><strong>${w.key}:</strong> ${w.details}</li>`).join('')}
                                </ul>
                            </div>
                        </div>
                    ` : ''}

                    <div class="vc-card" style="margin-bottom:16px;">
                        <h3 class="vc-card-header-title">Executive Summary</h3>
                        <p style="font-size:0.875rem; color:#334155; line-height:1.5;">${item.description}</p>
                        <div style="margin-top:14px; display:grid; grid-template-columns: repeat(2, 1fr); gap:12px; font-size:0.8125rem;">
                            <div><span style="color:#64748B;">Company Type:</span> <strong>${item.companyType}</strong></div>
                            <div><span style="color:#64748B;">Industry:</span> <strong>${item.industry}</strong></div>
                            <div><span style="color:#64748B;">Country:</span> <strong>${item.country}</strong></div>
                            <div><span style="color:#64748B;">Tax ID:</span> <code>${item.taxId}</code></div>
                        </div>
                    </div>

                    <div class="vc-card">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:12px;">
                            <h3 class="vc-card-header-title">Internal Notes (${item.internalNotes.length})</h3>
                            <button class="sa-btn-secondary sa-btn-sm" id="btn-open-add-note">Add Note</button>
                        </div>
                        <div class="vc-notes-list">
                            ${item.internalNotes.length === 0 ? '<p style="font-size:0.8125rem; color:#94A3B8;">No internal notes added yet.</p>' : item.internalNotes.map(n => `
                                <div class="vc-note-item">
                                    <div class="vc-note-header">
                                        <strong>${n.author}</strong> <span class="vc-note-role">(${n.role})</span>
                                        <span class="vc-note-time">${n.timestamp}</span>
                                    </div>
                                    <div class="vc-note-body">${n.content}</div>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                </div>

                <div>
                    <div class="vc-card" style="margin-bottom:16px;">
                        <h3 class="vc-card-header-title">Applicant & Owner Profile</h3>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Full Name</span>
                            <span class="vc-info-val">${item.ownerName}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Email Address</span>
                            <span class="vc-info-val">${item.ownerEmail}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Phone</span>
                            <span class="vc-info-val">${item.ownerPhone}</span>
                        </div>
                        <div class="vc-info-row">
                            <span class="vc-info-label">Role Title</span>
                            <span class="vc-info-val">${item.ownerRole}</span>
                        </div>
                    </div>

                    <div class="vc-card">
                        <h3 class="vc-card-header-title">Verification Signals Snapshot</h3>
                        <div class="vc-signals-mini-list">
                            ${item.signals.map(s => `
                                <div class="vc-signal-mini-item">
                                    <span>${s.key}</span>
                                    <span class="vc-signal-badge ${s.status.toLowerCase()}">${s.status}</span>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderCompanyTab(item) {
        return `
            <div class="vc-tab-grid-2">
                <div class="vc-card">
                    <h3 class="vc-card-header-title">LEGAL IDENTITY</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Legal Company Name</span>
                        <span class="vc-info-val">${item.legalName} <span class="vc-field-tag verified">Verified</span></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Display Name</span>
                        <span class="vc-info-val">${item.companyName}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Company Type</span>
                        <span class="vc-info-val">${item.companyType}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Industry Sector</span>
                        <span class="vc-info-val">${item.industry}</span>
                    </div>

                    <h3 class="vc-card-header-title" style="margin-top:24px;">REGISTRATION & TAX</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Registration Number</span>
                        <span class="vc-info-val"><code>${item.registrationNumber}</code> <span class="vc-field-tag verified">Verified</span></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Tax Identifier / EIN</span>
                        <span class="vc-info-val"><code>${item.taxId}</code></span>
                    </div>
                </div>

                <div class="vc-card">
                    <h3 class="vc-card-header-title">BUSINESS PRESENCE</h3>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Website Domain</span>
                        <span class="vc-info-val"><a href="${item.website}" target="_blank">${item.domain}</a></span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Country</span>
                        <span class="vc-info-val">${item.country}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">State / Province</span>
                        <span class="vc-info-val">${item.state}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">City</span>
                        <span class="vc-info-val">${item.city}</span>
                    </div>
                    <div class="vc-info-row">
                        <span class="vc-info-label">Postal Code</span>
                        <span class="vc-info-val">${item.postalCode}</span>
                    </div>
                </div>
            </div>
        `;
    }

    function renderBusinessTab(item) {
        const d = item.businessDetails;
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">HIRING & HIRING STRUCTURE PROFILE</h3>
                <div class="vc-tab-grid-2">
                    <div>
                        <div class="vc-info-row"><span class="vc-info-label">Structure</span><span class="vc-info-val">${d.structure}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Size</span><span class="vc-info-val">${d.companySize}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Volume</span><span class="vc-info-val">${d.hiringVolume}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Model</span><span class="vc-info-val">${d.hiringModel}</span></div>
                    </div>
                    <div>
                        <div class="vc-info-row"><span class="vc-info-label">Expected Recruiters</span><span class="vc-info-val">${d.expectedRecruiters}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Hiring Managers</span><span class="vc-info-val">${d.expectedHiringManagers}</span></div>
                        <div class="vc-info-row"><span class="vc-info-label">Interviewers</span><span class="vc-info-val">${d.expectedInterviewers}</span></div>
                    </div>
                </div>
            </div>
        `;
    }

    function renderDocumentsTab(item) {
        if (item.documents.length === 0) {
            return `<div class="vc-card"><div class="vc-empty-state"><h3 class="vc-empty-title">No documents submitted</h3></div></div>`;
        }

        return `
            <div class="vc-card">
                <div class="sa-table-wrapper">
                    <table class="sa-table">
                        <thead>
                            <tr>
                                <th>DOCUMENT TYPE</th>
                                <th>FILE NAME</th>
                                <th>STATUS</th>
                                <th>UPLOADED DATE</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${item.documents.map(doc => `
                                <tr>
                                    <td><strong>${doc.type}</strong></td>
                                    <td>📄 ${doc.fileName} (${doc.fileSize})</td>
                                    <td><span class="sa-status-badge-pill ${getStatusClass(doc.status)}">● ${getStatusLabel(doc.status)}</span></td>
                                    <td>${doc.uploadedDate}</td>
                                    <td><button class="sa-btn-secondary sa-btn-sm btn-vc-preview-doc" data-doc-id="${doc.id}">View</button></td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            </div>
        `;
    }

    function renderVerificationTab(item) {
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">SYSTEM COMPLIANCE SIGNALS & CHECKS</h3>
                <div class="vc-signals-grid">
                    ${item.signals.map(s => `
                        <div class="vc-signal-card ${s.status.toLowerCase()}">
                            <div class="vc-signal-header">
                                <span class="vc-signal-title">${s.key}</span>
                                <span class="vc-signal-badge ${s.status.toLowerCase()}">${s.status}</span>
                            </div>
                            <div class="vc-signal-desc">${s.details}</div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    function renderReviewsTab(item) {
        return `
            <div class="vc-card">
                <div class="vc-reviews-timeline">
                    ${item.reviews.map(r => `
                        <div class="vc-review-item">
                            <div class="vc-review-header">
                                <strong>${r.reviewer}</strong> reviewed <span>${r.stage}</span>
                                <span class="sa-status-badge-pill ${getStatusClass(r.decision)}">● ${r.decision}</span>
                            </div>
                            <div class="vc-review-date">${r.date}</div>
                            <div class="vc-review-reason">"${r.reason}"</div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    function renderAuditTab(item) {
        return `
            <div class="vc-card">
                <h3 class="vc-card-header-title">CASE AUDIT TRAIL</h3>
                <div class="vc-audit-timeline">
                    ${item.auditTimeline.map(a => `
                        <div class="vc-audit-node">
                            <div class="vc-audit-content">
                                <div class="vc-audit-action">${a.action}</div>
                                <div class="vc-audit-meta">By <strong>${a.actor}</strong> on ${a.date} ${a.time}</div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    // ==========================================
    // 6. MODAL HANDLERS
    // ==========================================
    function openModal(modalId) {
        const backdrop = document.getElementById('vc-modal-backdrop');
        const modal = document.getElementById(modalId);
        if (backdrop && modal) {
            backdrop.style.display = 'flex';
            document.querySelectorAll('.vc-modal').forEach(m => m.style.display = 'none');
            modal.style.display = 'block';
        }
    }

    function closeModal() {
        const backdrop = document.getElementById('vc-modal-backdrop');
        if (backdrop) backdrop.style.display = 'none';
        document.querySelectorAll('.vc-modal').forEach(m => m.style.display = 'none');
    }

    function handleApproveStage() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        const sequence = ['REGISTRATION', 'COMPANY_INFORMATION', 'BUSINESS_PROFILE', 'DOCUMENT_VERIFICATION', 'DOMAIN_VERIFICATION', 'FINAL_REVIEW'];
        const currentIdx = sequence.findIndex(s => s === activeCase.currentStage);

        if (currentIdx < sequence.length - 1) {
            activeCase.currentStage = sequence[currentIdx + 1];
            activeCase.status = 'UNDER_REVIEW';
            activeCase.progress = Math.min(100, activeCase.progress + 15);
        } else {
            activeCase.status = 'APPROVED';
            activeCase.progress = 100;
        }

        activeCase.lastUpdated = new Date().toLocaleString();
        activeCase.reviews.unshift({
            date: new Date().toLocaleString(),
            reviewer: 'Super Admin',
            stage: getStageLabel(sequence[currentIdx]),
            decision: 'APPROVED',
            reason: 'Stage approved.'
        });

        closeModal();
        if (window.showToast) window.showToast(`Stage approved. Advanced to ${getStageLabel(activeCase.currentStage)}.`, 'success');
        openCaseDetail(activeCase.id);
    }

    function handleRequestChanges() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.status = 'CHANGES_REQUESTED';
        activeCase.lastUpdated = new Date().toLocaleString();
        activeCase.reviews.unshift({
            date: new Date().toLocaleString(),
            reviewer: 'Super Admin',
            stage: getStageLabel(activeCase.currentStage),
            decision: 'CHANGES_REQUESTED',
            reason: 'Additional documents required.'
        });

        closeModal();
        if (window.showToast) window.showToast('Requested changes sent to applicant.', 'info');
        openCaseDetail(activeCase.id);
    }

    function handleRejectCase() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.status = 'REJECTED';
        activeCase.lastUpdated = new Date().toLocaleString();

        closeModal();
        if (window.showToast) window.showToast('Case rejected.', 'error');
        openCaseDetail(activeCase.id);
    }

    function handleAssignReviewer() {
        const activeCase = state.cases.find(c => c.id === state.activeCaseId);
        if (!activeCase) return;

        activeCase.reviewer = 'Sarah Jenkins';
        closeModal();
        if (window.showToast) window.showToast('Reviewer assigned to Sarah Jenkins.', 'success');
        openCaseDetail(activeCase.id);
    }

    // ==========================================
    // 7. EVENT LISTENERS
    // ==========================================
    function setupEventListeners() {
        const searchInput = document.getElementById('vc-search-input');
        if (searchInput) {
            searchInput.addEventListener('input', (e) => {
                state.searchQuery = e.target.value;
                state.currentPage = 1;
                renderTable();
            });
        }

        const sortSelect = document.getElementById('vc-sort-select');
        if (sortSelect) {
            sortSelect.addEventListener('change', (e) => {
                state.sortKey = e.target.value;
                renderTable();
            });
        }

        document.addEventListener('click', (e) => {
            const viewTarget = e.target.closest('[data-action="view"]');
            if (viewTarget) {
                openCaseDetail(viewTarget.getAttribute('data-id'));
                return;
            }

            if (e.target.closest('#btn-vc-back-to-list')) {
                closeCaseDetail();
                return;
            }

            const tabBtn = e.target.closest('.vc-tab-btn');
            if (tabBtn) {
                state.activeTab = tabBtn.getAttribute('data-tab');
                const activeCase = state.cases.find(c => c.id === state.activeCaseId);
                if (activeCase) renderDetailTabContent(activeCase);
                return;
            }

            if (e.target.closest('#btn-detail-approve-stage')) openModal('modal-vc-approve-stage');
            if (e.target.closest('#btn-detail-request-changes')) openModal('modal-vc-request-changes');
            if (e.target.closest('#btn-detail-reject')) openModal('modal-vc-reject-case');
            if (e.target.closest('#btn-detail-assign-reviewer')) openModal('modal-vc-assign-reviewer');

            if (e.target.closest('.vc-modal-close') || e.target.closest('.btn-vc-modal-cancel')) {
                closeModal();
            }

            if (e.target.closest('#btn-submit-approve-stage')) handleApproveStage();
            if (e.target.closest('#btn-submit-request-changes')) handleRequestChanges();
            if (e.target.closest('#btn-submit-reject-case')) handleRejectCase();
            if (e.target.closest('#btn-submit-assign-reviewer')) handleAssignReviewer();
        });
    }

    window.initVerificationCenter = initVerificationCenter;

})();
