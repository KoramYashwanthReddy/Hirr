/**
 * Resume Duplicate Detection & Candidate Record Reconciliation Controller (Module 23)
 * Handles UI state management, comparison inspection, review actions, and transactional reconciliation.
 */

export const DuplicateReconciliationController = {
    state: {
        cases: [],
        selectedCase: null,
        currentPage: 0,
        pageSize: 10,
        totalPages: 0,
        totalElements: 0,
        statusFilter: 'PENDING_REVIEW',
        categoryFilter: '',
        searchQuery: '',
        stats: {
            pending: 0,
            confirmed: 0,
            reconciled: 0,
            dismissed: 0
        }
    },

    api: null,

    init(apiClient) {
        this.api = apiClient || (typeof window !== 'undefined' ? window.DuplicateReconciliationApi : null);
        if (typeof document === 'undefined') return;

        this.bindEvents();
        this.loadCases(0);
    },

    bindEvents() {
        const btnRefresh = document.getElementById('btn-refresh-queue');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => this.loadCases(0));
        }

        const inputSearch = document.getElementById('input-case-search');
        if (inputSearch) {
            let debounceTimer;
            inputSearch.addEventListener('input', (e) => {
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                    this.state.searchQuery = e.target.value;
                    this.loadCases(0);
                }, 300);
            });
        }

        const selectStatus = document.getElementById('select-status-filter');
        if (selectStatus) {
            selectStatus.addEventListener('change', (e) => {
                this.state.statusFilter = e.target.value;
                this.loadCases(0);
            });
        }

        const selectCategory = document.getElementById('select-category-filter');
        if (selectCategory) {
            selectCategory.addEventListener('change', (e) => {
                this.state.categoryFilter = e.target.value;
                this.loadCases(0);
            });
        }

        const btnPrev = document.getElementById('btn-prev-page');
        if (btnPrev) {
            btnPrev.addEventListener('click', () => {
                if (this.state.currentPage > 0) {
                    this.loadCases(this.state.currentPage - 1);
                }
            });
        }

        const btnNext = document.getElementById('btn-next-page');
        if (btnNext) {
            btnNext.addEventListener('click', () => {
                if (this.state.currentPage < this.state.totalPages - 1) {
                    this.loadCases(this.state.currentPage + 1);
                }
            });
        }

        // Case Detail Modal Events
        const btnCloseDetail = document.getElementById('btn-close-detail');
        if (btnCloseDetail) {
            btnCloseDetail.addEventListener('click', () => this.closeDetailModal());
        }

        const btnDismiss = document.getElementById('btn-modal-dismiss-case');
        if (btnDismiss) {
            btnDismiss.addEventListener('click', () => this.handleReviewAction('RESOLVED_NOT_DUPLICATE'));
        }

        const btnDefer = document.getElementById('btn-modal-defer-case');
        if (btnDefer) {
            btnDefer.addEventListener('click', () => this.handleReviewAction('DEFERRED'));
        }

        const btnConfirm = document.getElementById('btn-modal-confirm-case');
        if (btnConfirm) {
            btnConfirm.addEventListener('click', () => this.handleReviewAction('CONFIRM_DUPLICATE'));
        }

        const btnOpenRecon = document.getElementById('btn-modal-open-reconciliation');
        if (btnOpenRecon) {
            btnOpenRecon.addEventListener('click', () => this.openReconciliationModal());
        }

        // Reconciliation Modal Events
        const btnCloseRecon = document.getElementById('btn-close-recon');
        if (btnCloseRecon) {
            btnCloseRecon.addEventListener('click', () => this.closeReconciliationModal());
        }

        const btnCancelRecon = document.getElementById('btn-cancel-recon');
        if (btnCancelRecon) {
            btnCancelRecon.addEventListener('click', () => this.closeReconciliationModal());
        }

        const chkConfirm = document.getElementById('chk-recon-confirm');
        const btnExecuteRecon = document.getElementById('btn-execute-recon');
        if (chkConfirm && btnExecuteRecon) {
            chkConfirm.addEventListener('change', (e) => {
                btnExecuteRecon.disabled = !e.target.checked;
            });
            btnExecuteRecon.addEventListener('click', () => this.executeReconciliation());
        }

        // Audit Trail Modal Events
        const btnCloseAudit = document.getElementById('btn-close-audit');
        if (btnCloseAudit) {
            btnCloseAudit.addEventListener('click', () => this.closeAuditModal());
        }
        const btnDismissAudit = document.getElementById('btn-dismiss-audit');
        if (btnDismissAudit) {
            btnDismissAudit.addEventListener('click', () => this.closeAuditModal());
        }
    },

    async loadCases(page = 0) {
        if (!this.api) return;

        this.showLoadingState();
        try {
            const data = await this.api.listCases({
                status: this.state.statusFilter,
                category: this.state.categoryFilter,
                search: this.state.searchQuery,
                page,
                size: this.state.pageSize
            });

            const content = data.content || data.items || (Array.isArray(data) ? data : []);
            this.state.cases = content;
            this.state.currentPage = data.number !== undefined ? data.number : page;
            this.state.totalPages = data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0);
            this.state.totalElements = data.totalElements !== undefined ? data.totalElements : content.length;

            this.updateKpiStats();
            this.renderTable();
            this.renderPagination();
        } catch (err) {
            console.error('Failed to load duplicate cases:', err);
            this.renderErrorState(err.message || 'Error loading duplicate review queue');
        }
    },

    updateKpiStats() {
        if (typeof document === 'undefined') return;
        // Compute or update counts based on loaded data or query
        const pendingEl = document.getElementById('kpi-pending-cases');
        const confirmedEl = document.getElementById('kpi-confirmed-duplicates');
        const reconciledEl = document.getElementById('kpi-reconciled-accounts');
        const dismissedEl = document.getElementById('kpi-dismissed-cases');

        let pendingCount = 0;
        let confirmedCount = 0;
        let reconciledCount = 0;
        let dismissedCount = 0;

        for (const c of this.state.cases) {
            if (c.reviewStatus === 'PENDING_REVIEW') pendingCount++;
            else if (c.reviewStatus === 'CONFIRMED_DUPLICATE') confirmedCount++;
            else if (c.reviewStatus === 'RECONCILED') reconciledCount++;
            else if (c.reviewStatus === 'RESOLVED_NOT_DUPLICATE') dismissedCount++;
        }

        if (pendingEl) pendingEl.textContent = this.state.statusFilter === 'PENDING_REVIEW' ? this.state.totalElements : pendingCount;
        if (confirmedEl) confirmedEl.textContent = this.state.statusFilter === 'CONFIRMED_DUPLICATE' ? this.state.totalElements : confirmedCount;
        if (reconciledEl) reconciledEl.textContent = this.state.statusFilter === 'RECONCILED' ? this.state.totalElements : reconciledCount;
        if (dismissedEl) dismissedEl.textContent = this.state.statusFilter === 'RESOLVED_NOT_DUPLICATE' ? this.state.totalElements : dismissedCount;
    },

    renderTable() {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('cases-tbody');
        if (!tbody) return;

        if (this.state.cases.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" class="dr-empty-state">
                        <div class="empty-icon">✓</div>
                        <div class="empty-text">No duplicate cases found matching the specified filters.</div>
                    </td>
                </tr>`;
            return;
        }

        tbody.innerHTML = this.state.cases.map(c => {
            const catBadge = this.formatCategoryBadge(c.category);
            const confBadge = this.formatConfidenceBadge(c.confidenceLevel, c.similarityScore);
            const statusBadge = this.formatStatusBadge(c.reviewStatus);
            const dateStr = this.formatDate(c.createdAt);

            return `
                <tr data-case-id="${c.id}">
                    <td><strong>#${c.id}</strong></td>
                    <td>${catBadge}</td>
                    <td>${confBadge}</td>
                    <td>
                        <div class="candidate-cell">
                            <span class="candidate-name">${this.escapeHtml(c.sourceCandidateName || 'Unknown')}</span>
                            <span class="candidate-email">${this.escapeHtml(c.sourceCandidateEmail || '—')}</span>
                            <span class="candidate-id">ID: ${c.sourceCandidateId || '—'}</span>
                        </div>
                    </td>
                    <td>
                        <div class="candidate-cell">
                            <span class="candidate-name">${this.escapeHtml(c.targetCandidateName || 'Unknown')}</span>
                            <span class="candidate-email">${this.escapeHtml(c.targetCandidateEmail || '—')}</span>
                            <span class="candidate-id">ID: ${c.targetCandidateId || '—'}</span>
                        </div>
                    </td>
                    <td>
                        <div class="rationale-text" title="${this.escapeHtml(c.matchRationale || '')}">
                            ${this.escapeHtml(c.matchRationale || 'No rationale specified')}
                        </div>
                        <small class="text-muted">${dateStr}</small>
                    </td>
                    <td>${statusBadge}</td>
                    <td>
                        <div class="table-actions">
                            <button class="btn btn-sm btn-primary btn-inspect" onclick="DuplicateReconciliationController.openCaseDetail(${c.id})">
                                Inspect
                            </button>
                            ${c.reconciledAt ? `
                                <button class="btn btn-sm btn-outline btn-audit" onclick="DuplicateReconciliationController.openAuditModal(${c.id})">
                                    Audit
                                </button>
                            ` : ''}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    },

    renderPagination() {
        if (typeof document === 'undefined') return;
        const pagEl = document.getElementById('cases-pagination');
        const infoEl = document.getElementById('pagination-info');
        const pageEl = document.getElementById('current-page-num');
        const btnPrev = document.getElementById('btn-prev-page');
        const btnNext = document.getElementById('btn-next-page');

        if (!pagEl) return;

        if (this.state.totalElements === 0) {
            pagEl.style.display = 'none';
            return;
        }

        pagEl.style.display = 'flex';
        const start = this.state.currentPage * this.state.pageSize + 1;
        const end = Math.min((this.state.currentPage + 1) * this.state.pageSize, this.state.totalElements);

        if (infoEl) infoEl.textContent = `Showing ${start}-${end} of ${this.state.totalElements} cases`;
        if (pageEl) pageEl.textContent = `Page ${this.state.currentPage + 1} of ${Math.max(1, this.state.totalPages)}`;
        if (btnPrev) btnPrev.disabled = this.state.currentPage <= 0;
        if (btnNext) btnNext.disabled = this.state.currentPage >= this.state.totalPages - 1;
    },

    async openCaseDetail(caseId) {
        if (!this.api) return;

        try {
            const detail = await this.api.getCaseDetail(caseId);
            this.state.selectedCase = detail;
            this.renderCaseDetailModal(detail);

            const modal = document.getElementById('modal-case-detail');
            if (modal) modal.style.display = 'flex';
        } catch (err) {
            alert('Failed to retrieve case details: ' + (err.message || 'Unknown error'));
        }
    },

    renderCaseDetailModal(detail) {
        const badgeEl = document.getElementById('detail-case-badge');
        const metaEl = document.getElementById('detail-case-meta');
        const bodyEl = document.getElementById('detail-modal-body');
        const btnRecon = document.getElementById('btn-modal-open-reconciliation');
        const btnConfirm = document.getElementById('btn-modal-confirm-case');

        if (badgeEl) badgeEl.textContent = `#${detail.id}`;
        if (metaEl) {
            metaEl.innerHTML = `Category: <strong>${this.escapeHtml(detail.category)}</strong> • Confidence: <strong>${this.escapeHtml(detail.confidenceLevel)}</strong> (${Math.round((detail.similarityScore || 0) * 100)}%) • Status: <strong>${this.escapeHtml(detail.reviewStatus)}</strong>`;
        }

        if (btnRecon) {
            // Can reconcile if case involves two distinct candidates and is not already reconciled
            const canReconcile = detail.sourceCandidateId && detail.targetCandidateId &&
                detail.sourceCandidateId !== detail.targetCandidateId &&
                detail.reviewStatus !== 'RECONCILED';
            btnRecon.style.display = canReconcile ? 'inline-block' : 'none';
        }

        if (btnConfirm) {
            btnConfirm.style.display = detail.reviewStatus === 'PENDING_REVIEW' ? 'inline-block' : 'none';
        }

        if (!bodyEl) return;

        const comp = detail.comparisonView || {};
        const source = comp.sourceCandidate || {};
        const target = comp.targetCandidate || {};
        const flags = comp.conflictFlags || [];

        bodyEl.innerHTML = `
            <div class="comparison-grid">
                <!-- SOURCE CANDIDATE -->
                <div class="comparison-column source-candidate">
                    <div class="candidate-header-block">
                        <span class="col-role-badge source">Source Candidate (Newer / Duplicate)</span>
                        <h3>${this.escapeHtml(source.name || 'Unnamed')}</h3>
                        <p class="text-muted">User ID: #${source.id || '—'}</p>
                    </div>

                    <div class="field-item">
                        <label>Primary Email:</label>
                        <div class="field-value ${source.email === target.email ? 'match-highlight' : ''}">
                            ${this.escapeHtml(source.email || '—')}
                        </div>
                    </div>

                    <div class="field-item">
                        <label>Phone Number:</label>
                        <div class="field-value ${source.phone && source.phone === target.phone ? 'match-highlight' : ''}">
                            ${this.escapeHtml(source.phone || '—')}
                        </div>
                    </div>

                    <div class="field-item">
                        <label>Headline / Role:</label>
                        <div class="field-value">${this.escapeHtml(source.headline || '—')}</div>
                    </div>

                    <div class="field-item">
                        <label>Account Status:</label>
                        <div class="field-value">${this.escapeHtml(source.status || 'ACTIVE')}</div>
                    </div>

                    <div class="profile-stats-box">
                        <span class="stat-pill">${source.skillCount || 0} Skills</span>
                        <span class="stat-pill">${source.experienceCount || 0} Experiences</span>
                        <span class="stat-pill">${source.educationCount || 0} Educations</span>
                        <span class="stat-pill">${source.applicationCount || 0} Applications</span>
                    </div>

                    <div class="document-summary-box">
                        <h4>Associated Resume Documents (${(source.documents || []).length}):</h4>
                        <ul class="doc-list">
                            ${(source.documents || []).map(d => `
                                <li>
                                    <strong>${this.escapeHtml(d.fileName || 'document')}</strong>
                                    <span class="text-muted">(${d.fileType || 'PDF'}, #${d.id})</span>
                                    <div class="hash-snippet" title="${this.escapeHtml(d.fileChecksum || '')}">SHA: ${d.fileChecksum ? d.fileChecksum.substring(0, 16) + '...' : 'none'}</div>
                                </li>
                            `).join('') || '<li class="text-muted">No documents registered</li>'}
                        </ul>
                    </div>
                </div>

                <!-- TARGET CANDIDATE -->
                <div class="comparison-column target-candidate">
                    <div class="candidate-header-block">
                        <span class="col-role-badge target">Target Candidate (Existing / Canonical)</span>
                        <h3>${this.escapeHtml(target.name || 'Unnamed')}</h3>
                        <p class="text-muted">User ID: #${target.id || '—'}</p>
                    </div>

                    <div class="field-item">
                        <label>Primary Email:</label>
                        <div class="field-value ${source.email === target.email ? 'match-highlight' : ''}">
                            ${this.escapeHtml(target.email || '—')}
                        </div>
                    </div>

                    <div class="field-item">
                        <label>Phone Number:</label>
                        <div class="field-value ${source.phone && source.phone === target.phone ? 'match-highlight' : ''}">
                            ${this.escapeHtml(target.phone || '—')}
                        </div>
                    </div>

                    <div class="field-item">
                        <label>Headline / Role:</label>
                        <div class="field-value">${this.escapeHtml(target.headline || '—')}</div>
                    </div>

                    <div class="field-item">
                        <label>Account Status:</label>
                        <div class="field-value">${this.escapeHtml(target.status || 'ACTIVE')}</div>
                    </div>

                    <div class="profile-stats-box">
                        <span class="stat-pill">${target.skillCount || 0} Skills</span>
                        <span class="stat-pill">${target.experienceCount || 0} Experiences</span>
                        <span class="stat-pill">${target.educationCount || 0} Educations</span>
                        <span class="stat-pill">${target.applicationCount || 0} Applications</span>
                    </div>

                    <div class="document-summary-box">
                        <h4>Associated Resume Documents (${(target.documents || []).length}):</h4>
                        <ul class="doc-list">
                            ${(target.documents || []).map(d => `
                                <li>
                                    <strong>${this.escapeHtml(d.fileName || 'document')}</strong>
                                    <span class="text-muted">(${d.fileType || 'PDF'}, #${d.id})</span>
                                    <div class="hash-snippet" title="${this.escapeHtml(d.fileChecksum || '')}">SHA: ${d.fileChecksum ? d.fileChecksum.substring(0, 16) + '...' : 'none'}</div>
                                </li>
                            `).join('') || '<li class="text-muted">No documents registered</li>'}
                        </ul>
                    </div>
                </div>
            </div>

            <!-- EVIDENCE & CONFLICT ANALYSIS STRIP -->
            <div class="evidence-strip">
                <h4>Duplicate Evidence &amp; Relationship Analysis</h4>
                <p><strong>Detection Rationale:</strong> ${this.escapeHtml(detail.matchRationale || 'No rationale')}</p>
                ${detail.sourceChecksum ? `<div class="checksum-block"><strong>Source SHA-256:</strong> <code>${this.escapeHtml(detail.sourceChecksum)}</code></div>` : ''}
                ${detail.targetChecksum ? `<div class="checksum-block"><strong>Target SHA-256:</strong> <code>${this.escapeHtml(detail.targetChecksum)}</code></div>` : ''}
                
                ${flags.length > 0 ? `
                    <div class="conflict-flags-list">
                        <strong>Identity Conflicts &amp; Differences Detected:</strong>
                        <ul>
                            ${flags.map(f => `<li>⚠️ ${this.escapeHtml(f)}</li>`).join('')}
                        </ul>
                    </div>
                ` : '<div class="no-conflicts-notice">✓ No contradictory profile attributes detected. Candidates share consistent contact and profile identity.</div>'}
            </div>

            <!-- REVIEW NOTES INPUT -->
            <div class="form-group review-notes-group">
                <label for="detail-review-notes">Review Rationale / Decision Notes:</label>
                <textarea id="detail-review-notes" class="dr-textarea" rows="2" placeholder="Document review rationale or disposition justification...">${this.escapeHtml(detail.reviewNotes || '')}</textarea>
            </div>
        `;
    },

    async handleReviewAction(action) {
        if (!this.state.selectedCase || !this.api) return;

        const caseId = this.state.selectedCase.id;
        const notesEl = document.getElementById('detail-review-notes');
        const notes = notesEl ? notesEl.value.trim() : '';

        try {
            await this.api.reviewCase(caseId, {
                action,
                notes
            });
            this.closeDetailModal();
            await this.loadCases(this.state.currentPage);
        } catch (err) {
            alert('Failed to record review action: ' + (err.message || 'Unknown error'));
        }
    },

    openReconciliationModal() {
        if (!this.state.selectedCase) return;
        const detail = this.state.selectedCase;
        const comp = detail.comparisonView || {};
        const source = comp.sourceCandidate || {};
        const target = comp.targetCandidate || {};

        const canNameEl = document.getElementById('recon-canonical-name');
        const canEmailEl = document.getElementById('recon-canonical-email');
        const mrgNameEl = document.getElementById('recon-merged-name');
        const mrgEmailEl = document.getElementById('recon-merged-email');
        const chkConfirm = document.getElementById('chk-recon-confirm');
        const btnExec = document.getElementById('btn-execute-recon');
        const notesEl = document.getElementById('recon-notes');

        // By default, the existing target account is canonical and source is merged
        if (canNameEl) canNameEl.textContent = `${target.name || 'Candidate'} (#${detail.targetCandidateId})`;
        if (canEmailEl) canEmailEl.textContent = target.email || '—';
        if (mrgNameEl) mrgNameEl.textContent = `${source.name || 'Candidate'} (#${detail.sourceCandidateId})`;
        if (mrgEmailEl) mrgEmailEl.textContent = source.email || '—';

        if (chkConfirm) chkConfirm.checked = false;
        if (btnExec) btnExec.disabled = true;
        if (notesEl) notesEl.value = `Reconciling verified duplicate accounts #${detail.sourceCandidateId} into #${detail.targetCandidateId} based on Case #${detail.id}.`;

        const modal = document.getElementById('modal-reconciliation');
        if (modal) modal.style.display = 'flex';
    },

    async executeReconciliation() {
        if (!this.state.selectedCase || !this.api) return;

        const detail = this.state.selectedCase;
        const chkDocs = document.getElementById('chk-reconcile-docs');
        const chkApps = document.getElementById('chk-reconcile-apps');
        const chkProfile = document.getElementById('chk-reconcile-profile');
        const notesEl = document.getElementById('recon-notes');
        const chkConfirm = document.getElementById('chk-recon-confirm');

        if (!chkConfirm || !chkConfirm.checked) {
            alert('You must check the confirmation box to authorize candidate reconciliation.');
            return;
        }

        const payload = {
            canonicalCandidateId: detail.targetCandidateId,
            mergedCandidateId: detail.sourceCandidateId,
            reassignDocuments: chkDocs ? chkDocs.checked : true,
            reassignApplications: chkApps ? chkApps.checked : true,
            migrateUniqueProfileItems: chkProfile ? chkProfile.checked : true,
            reconciliationNotes: notesEl ? notesEl.value.trim() : '',
            confirmed: true
        };

        const btnExec = document.getElementById('btn-execute-recon');
        if (btnExec) {
            btnExec.disabled = true;
            btnExec.innerHTML = '<span class="recon-spinner"></span> Reconciling Accounts...';
        }

        try {
            const result = await this.api.reconcileCandidates(detail.id, payload);
            alert(`Reconciliation Successful!\n\nReassigned ${result.reassignedDocumentsCount || 0} documents, ${result.reassignedApplicationsCount || 0} applications, and ${result.migratedSkillsCount || 0} skills.\nSource candidate #${payload.mergedCandidateId} has been safely retired.`);
            this.closeReconciliationModal();
            this.closeDetailModal();
            await this.loadCases(this.state.currentPage);
        } catch (err) {
            alert('Reconciliation failed: ' + (err.message || 'Unknown error'));
        } finally {
            if (btnExec) {
                btnExec.disabled = false;
                btnExec.textContent = 'Execute Safe Reconciliation';
            }
        }
    },

    async openAuditModal(caseId) {
        if (!this.api) return;

        try {
            const auditList = await this.api.getCaseAudit(caseId);
            this.renderAuditModal(caseId, auditList || []);

            const modal = document.getElementById('modal-audit');
            if (modal) modal.style.display = 'flex';
        } catch (err) {
            alert('Failed to load audit history: ' + (err.message || 'Unknown error'));
        }
    },

    renderAuditModal(caseId, records) {
        const bodyEl = document.getElementById('audit-modal-body');
        if (!bodyEl) return;

        if (records.length === 0) {
            bodyEl.innerHTML = '<p class="text-muted">No audit trail records found for Case #' + caseId + '.</p>';
            return;
        }

        bodyEl.innerHTML = `
            <div class="audit-timeline">
                ${records.map(r => `
                    <div class="audit-item">
                        <div class="audit-badge">${this.escapeHtml(r.action || 'ACTION')}</div>
                        <div class="audit-content">
                            <div class="audit-header">
                                <strong>Candidate #${r.mergedCandidateId} ➔ #${r.canonicalCandidateId}</strong>
                                <span class="audit-date">${this.formatDate(r.createdAt)}</span>
                            </div>
                            <p class="audit-notes">${this.escapeHtml(r.notes || 'No notes provided')}</p>
                            <div class="audit-metrics">
                                <span>Docs Reassigned: ${r.reassignedDocumentsCount || 0}</span>
                                <span>Apps Reassigned: ${r.reassignedApplicationsCount || 0}</span>
                                <span>Skills Migrated: ${r.migratedSkillsCount || 0}</span>
                                <span>Status: <strong>${this.escapeHtml(r.status || 'SUCCESS')}</strong></span>
                            </div>
                        </div>
                    </div>
                `).join('')}
            </div>
        `;
    },

    closeDetailModal() {
        const modal = document.getElementById('modal-case-detail');
        if (modal) modal.style.display = 'none';
    },

    closeReconciliationModal() {
        const modal = document.getElementById('modal-reconciliation');
        if (modal) modal.style.display = 'none';
    },

    closeAuditModal() {
        const modal = document.getElementById('modal-audit');
        if (modal) modal.style.display = 'none';
    },

    showLoadingState() {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('cases-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="8" class="dr-empty-state">Loading duplicate review queue...</td></tr>`;
        }
    },

    renderErrorState(msg) {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('cases-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="8" class="dr-empty-state error"><span class="empty-icon">⚠️</span> ${this.escapeHtml(msg)}</td></tr>`;
        }
    },

    // Pure logic formatting helpers for UI & testing
    formatCategoryBadge(cat) {
        switch (cat) {
            case 'EXACT_DOCUMENT':
                return '<span class="dr-pill cat-exact">Exact SHA-256</span>';
            case 'NORMALIZED_CONTENT':
                return '<span class="dr-pill cat-content">Normalized Content</span>';
            case 'POTENTIAL_CANDIDATE':
                return '<span class="dr-pill cat-candidate">Candidate Identity</span>';
            case 'RELATED_RESUME_VERSION':
                return '<span class="dr-pill cat-version">Related Version</span>';
            case 'UNCERTAIN_MATCH':
                return '<span class="dr-pill cat-uncertain">Uncertain Match</span>';
            default:
                return `<span class="dr-pill">${this.escapeHtml(cat || 'UNKNOWN')}</span>`;
        }
    },

    formatConfidenceBadge(level, score) {
        const pct = score !== undefined && score !== null ? Math.round(score * 100) : null;
        const scoreLabel = pct !== null ? ` (${pct}%)` : '';
        switch (level) {
            case 'HIGH':
                return `<span class="conf-badge conf-high">HIGH${scoreLabel}</span>`;
            case 'MEDIUM':
                return `<span class="conf-badge conf-medium">MEDIUM${scoreLabel}</span>`;
            case 'LOW':
                return `<span class="conf-badge conf-low">LOW${scoreLabel}</span>`;
            default:
                return `<span class="conf-badge conf-none">NONE${scoreLabel}</span>`;
        }
    },

    formatStatusBadge(status) {
        switch (status) {
            case 'PENDING_REVIEW':
                return '<span class="status-badge st-pending">Pending Review</span>';
            case 'CONFIRMED_DUPLICATE':
                return '<span class="status-badge st-confirmed">Confirmed Duplicate</span>';
            case 'RESOLVED_NOT_DUPLICATE':
                return '<span class="status-badge st-resolved">Not Duplicate</span>';
            case 'DEFERRED':
                return '<span class="status-badge st-deferred">Deferred</span>';
            case 'RECONCILED':
                return '<span class="status-badge st-reconciled">Reconciled</span>';
            default:
                return `<span class="status-badge">${this.escapeHtml(status || '—')}</span>`;
        }
    },

    formatDate(isoString) {
        if (!isoString) return '—';
        try {
            const d = new Date(isoString);
            return isNaN(d.getTime()) ? isoString : d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        } catch {
            return isoString;
        }
    },

    escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    },

    validateReconciliationPayload(payload) {
        if (!payload) return { valid: false, error: 'Payload is required' };
        if (!payload.canonicalCandidateId || !payload.mergedCandidateId) {
            return { valid: false, error: 'Both canonical and merged candidate IDs are required' };
        }
        if (payload.canonicalCandidateId === payload.mergedCandidateId) {
            return { valid: false, error: 'Cannot reconcile a candidate into themselves' };
        }
        if (!payload.confirmed) {
            return { valid: false, error: 'Explicit confirmation is required' };
        }
        return { valid: true };
    }
};

// Global assignment for HTML script loading
if (typeof window !== 'undefined') {
    window.DuplicateReconciliationController = DuplicateReconciliationController;
    document.addEventListener('DOMContentLoaded', () => {
        DuplicateReconciliationController.init();
    });
}
