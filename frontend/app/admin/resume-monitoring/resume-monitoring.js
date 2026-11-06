/**
 * Resume Processing Operations, Monitoring & Observability Controller (Module 24)
 * Handles telemetry rendering, queue management, diagnostic inspection, and administrative retries.
 */

export const ResumeMonitoringController = {
    state: {
        metrics: null,
        health: null,
        jobs: [],
        selectedJob: null,
        failureAnalysis: null,
        targetRetryJobId: null,
        currentPage: 0,
        pageSize: 10,
        totalPages: 0,
        totalElements: 0,
        statusFilter: '',
        stageFilter: '',
        errorFilter: '',
        searchQuery: ''
    },

    api: null,

    init(apiClient) {
        this.api = apiClient || (typeof window !== 'undefined' ? window.ResumeMonitoringApi : null);
        if (typeof document === 'undefined') return;

        this.bindEvents();
        this.loadHealth();
        this.loadMetrics();
        this.loadJobs(0);
    },

    bindEvents() {
        const btnRefresh = document.getElementById('btn-refresh-dashboard');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => {
                this.loadHealth();
                this.loadMetrics();
                this.loadJobs(this.state.currentPage);
            });
        }

        const btnFailures = document.getElementById('btn-open-failure-queue');
        if (btnFailures) {
            btnFailures.addEventListener('click', () => this.openFailureQueue());
        }

        const inputSearch = document.getElementById('input-job-search');
        if (inputSearch) {
            let debounceTimer;
            inputSearch.addEventListener('input', (e) => {
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                    this.state.searchQuery = e.target.value;
                    this.loadJobs(0);
                }, 300);
            });
        }

        const selectStatus = document.getElementById('select-status-filter');
        if (selectStatus) {
            selectStatus.addEventListener('change', (e) => {
                this.state.statusFilter = e.target.value;
                this.loadJobs(0);
            });
        }

        const selectStage = document.getElementById('select-stage-filter');
        if (selectStage) {
            selectStage.addEventListener('change', (e) => {
                this.state.stageFilter = e.target.value;
                this.loadJobs(0);
            });
        }

        const selectError = document.getElementById('select-error-filter');
        if (selectError) {
            selectError.addEventListener('change', (e) => {
                this.state.errorFilter = e.target.value;
                this.loadJobs(0);
            });
        }

        const btnPrev = document.getElementById('btn-prev-page');
        if (btnPrev) {
            btnPrev.addEventListener('click', () => {
                if (this.state.currentPage > 0) {
                    this.loadJobs(this.state.currentPage - 1);
                }
            });
        }

        const btnNext = document.getElementById('btn-next-page');
        if (btnNext) {
            btnNext.addEventListener('click', () => {
                if (this.state.currentPage < this.state.totalPages - 1) {
                    this.loadJobs(this.state.currentPage + 1);
                }
            });
        }

        // Job Detail Modal Events
        const btnCloseDetail = document.getElementById('btn-close-detail');
        const btnModalCloseDetail = document.getElementById('btn-modal-close-detail');
        if (btnCloseDetail) btnCloseDetail.addEventListener('click', () => this.closeDetailModal());
        if (btnModalCloseDetail) btnModalCloseDetail.addEventListener('click', () => this.closeDetailModal());

        const btnOpenRetry = document.getElementById('btn-modal-open-retry');
        if (btnOpenRetry) {
            btnOpenRetry.addEventListener('click', () => {
                if (this.state.selectedJob) {
                    this.openRetryModal(this.state.selectedJob.id, this.state.selectedJob.jobKey, this.state.selectedJob.sanitizedErrorMessage);
                }
            });
        }

        // Failure Queue Modal Events
        const btnCloseFailures = document.getElementById('btn-close-failures');
        const btnDismissFailures = document.getElementById('btn-dismiss-failures');
        if (btnCloseFailures) btnCloseFailures.addEventListener('click', () => this.closeFailureModal());
        if (btnDismissFailures) btnDismissFailures.addEventListener('click', () => this.closeFailureModal());

        // Retry Modal Events
        const btnCloseRetry = document.getElementById('btn-close-retry');
        const btnCancelRetry = document.getElementById('btn-cancel-retry');
        if (btnCloseRetry) btnCloseRetry.addEventListener('click', () => this.closeRetryModal());
        if (btnCancelRetry) btnCancelRetry.addEventListener('click', () => this.closeRetryModal());

        const chkConfirm = document.getElementById('chk-retry-confirm');
        const btnExecRetry = document.getElementById('btn-execute-retry');
        if (chkConfirm && btnExecRetry) {
            chkConfirm.addEventListener('change', (e) => {
                btnExecRetry.disabled = !e.target.checked;
            });
            btnExecRetry.addEventListener('click', () => this.executeRetry());
        }
    },

    async loadHealth() {
        if (!this.api) return;
        try {
            const health = await this.api.getSubsystemHealth();
            this.state.health = health;
            this.renderHealth(health);
        } catch (err) {
            console.error('Failed to load subsystem health:', err);
        }
    },

    renderHealth(health) {
        if (typeof document === 'undefined' || !health) return;

        const badgeEl = document.getElementById('health-status-badge');
        const dbEl = document.getElementById('health-db-status');
        const workersEl = document.getElementById('health-active-workers');
        const backlogEl = document.getElementById('health-queued-backlog');
        const staleEl = document.getElementById('health-stale-leases');
        const lastEl = document.getElementById('health-last-completed');
        const warnBox = document.getElementById('health-warnings-box');
        const warnList = document.getElementById('health-warnings-list');

        if (badgeEl) {
            badgeEl.textContent = health.status || 'UP';
            badgeEl.className = 'health-badge ' + (health.status === 'UP' ? 'health-up' :
                health.status === 'DEGRADED' ? 'health-degraded' : 'health-down');
        }

        if (dbEl) {
            dbEl.textContent = health.databaseConnectivity ? 'CONNECTED' : 'DISCONNECTED';
            dbEl.className = 'health-val ' + (health.databaseConnectivity ? 'text-success' : 'text-danger');
        }

        if (workersEl) workersEl.textContent = `${health.activeRunningWorkers || 0} running`;
        if (backlogEl) backlogEl.textContent = `${health.queuedBacklogCount || 0} queued`;
        if (staleEl) staleEl.textContent = `${health.staleJobsCount || 0}`;
        if (lastEl) lastEl.textContent = this.formatDate(health.lastSuccessfulProcessingAt);

        if (warnBox && warnList) {
            if (health.warnings && health.warnings.length > 0) {
                warnBox.style.display = 'block';
                warnList.innerHTML = health.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
            } else {
                warnBox.style.display = 'none';
            }
        }
    },

    async loadMetrics() {
        if (!this.api) return;
        try {
            const metrics = await this.api.getOverviewMetrics(1440);
            this.state.metrics = metrics;
            this.renderMetrics(metrics);
        } catch (err) {
            console.error('Failed to load overview metrics:', err);
        }
    },

    renderMetrics(m) {
        if (typeof document === 'undefined' || !m) return;

        const totalEl = document.getElementById('kpi-total-jobs');
        const runningEl = document.getElementById('kpi-running-jobs');
        const queuedEl = document.getElementById('kpi-queued-jobs');
        const completedEl = document.getElementById('kpi-completed-jobs');
        const successRateEl = document.getElementById('kpi-success-rate');
        const failedEl = document.getElementById('kpi-failed-jobs');
        const failureRateEl = document.getElementById('kpi-failure-rate');
        const durationEl = document.getElementById('kpi-avg-duration');
        const failQueueCount = document.getElementById('failure-queue-count');

        if (totalEl) totalEl.textContent = m.totalJobsCount || 0;
        if (runningEl) runningEl.textContent = m.runningJobsCount || 0;
        if (queuedEl) queuedEl.textContent = m.queuedJobsCount || 0;
        if (completedEl) completedEl.textContent = m.completedJobsCount || 0;
        if (successRateEl) successRateEl.textContent = `${(m.successRatePercentage || 0).toFixed(1)}% Success Rate`;
        if (failedEl) failedEl.textContent = m.failedJobsCount || 0;
        if (failureRateEl) failureRateEl.textContent = `${(m.failureRatePercentage || 0).toFixed(1)}% Failure Rate`;
        if (durationEl) durationEl.textContent = this.formatDuration(m.averageDurationMs);
        if (failQueueCount) failQueueCount.textContent = m.failedJobsCount || 0;
    },

    async loadJobs(page = 0) {
        if (!this.api) return;
        this.showLoadingState();

        try {
            const data = await this.api.listProcessingJobs({
                status: this.state.statusFilter,
                stage: this.state.stageFilter,
                errorCategory: this.state.errorFilter,
                search: this.state.searchQuery,
                page,
                size: this.state.pageSize
            });

            const content = data.content || data.items || (Array.isArray(data) ? data : []);
            this.state.jobs = content;
            this.state.currentPage = data.number !== undefined ? data.number : page;
            this.state.totalPages = data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0);
            this.state.totalElements = data.totalElements !== undefined ? data.totalElements : content.length;

            this.renderTable();
            this.renderPagination();
        } catch (err) {
            console.error('Failed to load processing jobs:', err);
            this.renderErrorState(err.message || 'Error loading processing jobs');
        }
    },

    renderTable() {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('jobs-tbody');
        if (!tbody) return;

        if (this.state.jobs.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9" class="rm-empty-state">
                        <div>✓ No processing jobs found matching the selected filter criteria.</div>
                    </td>
                </tr>`;
            return;
        }

        tbody.innerHTML = this.state.jobs.map(j => {
            const statusBadge = this.formatStatusBadge(j.status);
            const durationStr = this.formatDuration(j.durationMs);
            const createdStr = this.formatDate(j.createdAt);
            const progress = Math.min(100, Math.max(0, j.progressPercentage || 0));
            const progressClass = j.status === 'COMPLETED' ? 'success' : (j.status === 'FAILED' ? 'failed' : '');

            return `
                <tr data-job-id="${j.id}">
                    <td><strong>#${j.id}</strong></td>
                    <td>
                        <div class="job-key-cell">
                            <span class="job-key">${this.escapeHtml(j.jobKey)}</span>
                            <span class="correlation-id">Corr: ${this.escapeHtml(j.correlationId || j.jobKey)}</span>
                        </div>
                    </td>
                    <td>
                        <span class="candidate-cell">${this.escapeHtml(j.candidateIdMasked || 'Candidate #—')}</span>
                    </td>
                    <td>${statusBadge}</td>
                    <td>
                        <div class="stage-progress-box">
                            <span class="stage-title">${this.escapeHtml(j.currentStageDisplayName || 'None')}</span>
                            <div class="progress-bar-bg">
                                <div class="progress-bar-fill ${progressClass}" style="width: ${progress}%;"></div>
                            </div>
                            <small class="text-muted">${j.completedStagesCount || 0}/${j.totalStagesCount || 12} stages (${progress}%)</small>
                        </div>
                    </td>
                    <td>
                        <span>${j.retryCount || 0}/${j.maxRetries || 3}</span>
                    </td>
                    <td>${durationStr}</td>
                    <td>
                        <small class="text-muted">${createdStr}</small>
                    </td>
                    <td>
                        <div class="table-actions">
                            <button class="btn btn-sm btn-primary btn-inspect" onclick="ResumeMonitoringController.openJobDetail(${j.id})">
                                Inspect
                            </button>
                            ${j.isRetryEligible ? `
                                <button class="btn btn-sm btn-secondary btn-retry" onclick="ResumeMonitoringController.openRetryModal(${j.id}, '${this.escapeHtml(j.jobKey)}', '${this.escapeHtml(j.sanitizedErrorMessage || '')}')">
                                    Retry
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
        const pagEl = document.getElementById('jobs-pagination');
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

        if (infoEl) infoEl.textContent = `Showing ${start}-${end} of ${this.state.totalElements} jobs`;
        if (pageEl) pageEl.textContent = `Page ${this.state.currentPage + 1} of ${Math.max(1, this.state.totalPages)}`;
        if (btnPrev) btnPrev.disabled = this.state.currentPage <= 0;
        if (btnNext) btnNext.disabled = this.state.currentPage >= this.state.totalPages - 1;
    },

    async openJobDetail(jobId) {
        if (!this.api) return;
        try {
            const detail = await this.api.getJobDetail(jobId);
            this.state.selectedJob = detail;
            this.renderJobDetailModal(detail);

            const modal = document.getElementById('modal-job-detail');
            if (modal) modal.style.display = 'flex';
        } catch (err) {
            alert('Failed to retrieve processing job details: ' + (err.message || 'Unknown error'));
        }
    },

    renderJobDetailModal(detail) {
        if (typeof document === 'undefined') return;
        const badgeEl = document.getElementById('detail-job-badge');
        const metaEl = document.getElementById('detail-job-meta');
        const bodyEl = document.getElementById('detail-modal-body');
        const btnRetry = document.getElementById('btn-modal-open-retry');

        if (badgeEl) badgeEl.textContent = `#${detail.id}`;
        if (metaEl) {
            metaEl.innerHTML = `Key: <code>${this.escapeHtml(detail.jobKey)}</code> • Correlation: <code>${this.escapeHtml(detail.correlationId)}</code> • Candidate: <strong>${this.escapeHtml(detail.candidateIdMasked)}</strong>`;
        }

        if (btnRetry) {
            btnRetry.style.display = detail.isRetryEligible ? 'inline-block' : 'none';
        }

        if (!bodyEl) return;

        const stages = detail.stages || [];
        const attempts = detail.attempts || [];

        bodyEl.innerHTML = `
            <div class="detail-overview-grid" style="display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 12px; margin-bottom: 20px;">
                <div class="overview-box" style="background: #f8fafc; padding: 12px; border-radius: 8px; border: 1px solid #e2e8f0;">
                    <div style="font-size: 0.75rem; color: #64748b; font-weight: 600;">STATUS</div>
                    <div style="margin-top: 4px;">${this.formatStatusBadge(detail.status)}</div>
                </div>
                <div class="overview-box" style="background: #f8fafc; padding: 12px; border-radius: 8px; border: 1px solid #e2e8f0;">
                    <div style="font-size: 0.75rem; color: #64748b; font-weight: 600;">CURRENT STAGE</div>
                    <div style="font-weight: 700; margin-top: 4px;">${this.escapeHtml(detail.currentStageDisplayName || 'None')}</div>
                </div>
                <div class="overview-box" style="background: #f8fafc; padding: 12px; border-radius: 8px; border: 1px solid #e2e8f0;">
                    <div style="font-size: 0.75rem; color: #64748b; font-weight: 600;">TOTAL DURATION</div>
                    <div style="font-weight: 700; margin-top: 4px;">${this.formatDuration(detail.durationMs)}</div>
                </div>
                <div class="overview-box" style="background: #f8fafc; padding: 12px; border-radius: 8px; border: 1px solid #e2e8f0;">
                    <div style="font-size: 0.75rem; color: #64748b; font-weight: 600;">RETRY STATUS</div>
                    <div style="font-weight: 700; margin-top: 4px;">${detail.retryCount || 0} / ${detail.maxRetries || 3}</div>
                </div>
            </div>

            ${detail.sanitizedErrorMessage ? `
                <div class="diagnostic-box">
                    <strong>Diagnostic Error (${this.escapeHtml(detail.lastErrorCategory || 'UNKNOWN')}):</strong>
                    <div>${this.escapeHtml(detail.sanitizedErrorMessage)}</div>
                </div>
            ` : ''}

            <!-- 12-STAGE TIMELINE -->
            <h4 style="margin: 24px 0 8px 0;">Pipeline Stages Progression (${stages.length}/12)</h4>
            <div class="stage-timeline-grid">
                ${stages.map(s => {
                    const statusClass = s.status === 'COMPLETED' ? 'completed' :
                        s.status === 'FAILED' ? 'failed' :
                        s.status === 'RUNNING' ? 'running' : '';
                    return `
                        <div class="stage-node ${statusClass}">
                            <div class="stage-left">
                                <span class="stage-seq">${s.sequenceOrder}</span>
                                <div>
                                    <div class="stage-node-title">${this.escapeHtml(s.displayName)}</div>
                                    ${s.sanitizedErrorMessage ? `<div class="stage-node-error">⚠️ ${this.escapeHtml(s.sanitizedErrorMessage)}</div>` : ''}
                                    ${s.skipReason ? `<div class="text-muted" style="font-size: 0.75rem;">Skipped: ${this.escapeHtml(s.skipReason)}</div>` : ''}
                                </div>
                            </div>
                            <div class="stage-right">
                                <span class="duration-chip">${this.formatDuration(s.durationMs)}</span>
                                ${this.formatStageStatusBadge(s.status)}
                            </div>
                        </div>
                    `;
                }).join('')}
            </div>

            <!-- EXECUTION ATTEMPTS -->
            <h4 style="margin: 24px 0 8px 0;">Worker Attempt History (${attempts.length})</h4>
            ${attempts.length > 0 ? `
                <table class="rm-table" style="border: 1px solid #e2e8f0; border-radius: 6px;">
                    <thead>
                        <tr>
                            <th style="width: 70px;">Attempt</th>
                            <th>Stage Type</th>
                            <th>Status</th>
                            <th>Duration</th>
                            <th>Worker</th>
                            <th>Executed At</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${attempts.map(a => `
                            <tr>
                                <td><strong>#${a.attemptNumber}</strong></td>
                                <td>${this.escapeHtml(a.stageType || 'Standard')}</td>
                                <td>${this.formatStageStatusBadge(a.status)}</td>
                                <td>${this.formatDuration(a.durationMs)}</td>
                                <td><small class="text-muted">${this.escapeHtml(a.workerId || 'pool-worker')}</small></td>
                                <td><small class="text-muted">${this.formatDate(a.executedAt)}</small></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            ` : '<p class="text-muted" style="font-size: 0.8125rem;">No prior execution attempts recorded.</p>'}
        `;
    },

    async openFailureQueue() {
        if (!this.api) return;
        try {
            const data = await this.api.getFailureAnalysis();
            this.state.failureAnalysis = data;
            this.renderFailureQueueModal(data);

            const modal = document.getElementById('modal-failure-queue');
            if (modal) modal.style.display = 'flex';
        } catch (err) {
            alert('Failed to load failure queue analysis: ' + (err.message || 'Unknown error'));
        }
    },

    renderFailureQueueModal(data) {
        if (typeof document === 'undefined') return;
        const bodyEl = document.getElementById('failure-modal-body');
        if (!bodyEl) return;

        const byStage = data.failuresByStage || {};
        const byCat = data.failuresByCategory || {};
        const recents = data.recentFailures || [];

        bodyEl.innerHTML = `
            <div style="display: flex; gap: 16px; margin-bottom: 20px;">
                <div style="flex: 1; background: #fef2f2; border: 1px solid #fecaca; border-radius: 8px; padding: 12px 16px;">
                    <div style="font-size: 0.75rem; color: #991b1b; font-weight: 700;">TOTAL FAILED JOBS</div>
                    <div style="font-size: 1.5rem; font-weight: 800; color: #991b1b;">${data.totalFailedJobs || 0}</div>
                </div>
                <div style="flex: 1; background: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 8px; padding: 12px 16px;">
                    <div style="font-size: 0.75rem; color: #166534; font-weight: 700;">RECOVERABLE (ELIGIBLE)</div>
                    <div style="font-size: 1.5rem; font-weight: 800; color: #166534;">${data.recoverableFailures || 0}</div>
                </div>
                <div style="flex: 1; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 12px 16px;">
                    <div style="font-size: 0.75rem; color: #475569; font-weight: 700;">UNRECOVERABLE / EXHAUSTED</div>
                    <div style="font-size: 1.5rem; font-weight: 800; color: #475569;">${data.unrecoverableFailures || 0}</div>
                </div>
            </div>

            <h4>Failures by Pipeline Stage</h4>
            <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 16px;">
                ${Object.keys(byStage).length > 0 ? Object.entries(byStage).map(([stg, cnt]) => `
                    <span style="background: #f1f5f9; border: 1px solid #cbd5e1; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem;">
                        <strong>${this.escapeHtml(stg)}:</strong> ${cnt}
                    </span>
                `).join('') : '<span class="text-muted">No stage failure clusters detected</span>'}
            </div>

            <h4>Failures by Error Classification</h4>
            <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 20px;">
                ${Object.keys(byCat).length > 0 ? Object.entries(byCat).map(([cat, cnt]) => `
                    <span style="background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem;">
                        <strong>${this.escapeHtml(cat)}:</strong> ${cnt}
                    </span>
                `).join('') : '<span class="text-muted">No classified errors</span>'}
            </div>

            <h4>Recent Failed Processing Jobs (${recents.length})</h4>
            ${recents.length > 0 ? `
                <table class="rm-table">
                    <thead>
                        <tr>
                            <th>Job Key</th>
                            <th>Failed Stage</th>
                            <th>Error Category</th>
                            <th>Timestamp</th>
                            <th>Action</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${recents.map(j => `
                            <tr>
                                <td><strong>#${j.id}</strong> <small class="text-muted">${this.escapeHtml(j.jobKey)}</small></td>
                                <td>${this.escapeHtml(j.currentStageDisplayName || 'Unknown')}</td>
                                <td><span class="rm-pill" style="background: #fee2e2; color: #991b1b;">${this.escapeHtml(j.lastErrorCategory || 'UNKNOWN')}</span></td>
                                <td><small class="text-muted">${this.formatDate(j.createdAt)}</small></td>
                                <td>
                                    ${j.isRetryEligible ? `
                                        <button class="btn btn-sm btn-primary" onclick="ResumeMonitoringController.openRetryModal(${j.id}, '${this.escapeHtml(j.jobKey)}', '${this.escapeHtml(j.sanitizedErrorMessage || '')}')">
                                            Retry
                                        </button>
                                    ` : '<span class="text-muted" style="font-size: 0.75rem;">Ineligible</span>'}
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            ` : '<p class="text-muted">No recent failed jobs in queue.</p>'}
        `;
    },

    openRetryModal(jobId, jobKey, errorMsg) {
        if (typeof document === 'undefined') return;
        this.state.targetRetryJobId = jobId;

        const keyEl = document.getElementById('retry-target-job-key');
        const metaEl = document.getElementById('retry-target-meta');
        const reasonEl = document.getElementById('retry-reason');
        const chkConfirm = document.getElementById('chk-retry-confirm');
        const btnExec = document.getElementById('btn-execute-retry');

        if (keyEl) keyEl.textContent = `Job #${jobId} (${jobKey || ''})`;
        if (metaEl) metaEl.textContent = errorMsg ? `Previous Error: ${errorMsg}` : 'Requeuing job for worker processing.';
        if (reasonEl) reasonEl.value = '';
        if (chkConfirm) chkConfirm.checked = false;
        if (btnExec) btnExec.disabled = true;

        const modal = document.getElementById('modal-retry-confirm');
        if (modal) modal.style.display = 'flex';
    },

    async executeRetry() {
        if (!this.api || !this.state.targetRetryJobId) return;

        const jobId = this.state.targetRetryJobId;
        const reasonEl = document.getElementById('retry-reason');
        const reason = reasonEl ? reasonEl.value.trim() : '';
        const chkFailedOnly = document.getElementById('chk-reset-failed-only');
        const chkConfirm = document.getElementById('chk-retry-confirm');

        if (!reason) {
            alert('Administrative reason / justification is required.');
            return;
        }

        if (!chkConfirm || !chkConfirm.checked) {
            alert('You must confirm authorization to execute an administrative retry.');
            return;
        }

        const payload = {
            reason,
            resetFailedStagesOnly: chkFailedOnly ? chkFailedOnly.checked : true,
            confirmed: true
        };

        const btnExec = document.getElementById('btn-execute-retry');
        if (btnExec) {
            btnExec.disabled = true;
            btnExec.innerHTML = '<span class="rm-spinner"></span> Requeuing...';
        }

        try {
            const result = await this.api.retryJob(jobId, payload);
            alert(`Retry Initiated Successfully!\n\nJob #${result.jobId} has been reset and requeued.\nStages reset: ${result.resetStagesCount}\nAttempt count: ${result.retryCount}`);
            this.closeRetryModal();
            this.closeDetailModal();
            this.closeFailureModal();
            await this.loadHealth();
            await this.loadMetrics();
            await this.loadJobs(this.state.currentPage);
        } catch (err) {
            alert('Administrative retry failed: ' + (err.message || 'Unknown error'));
        } finally {
            if (btnExec) {
                btnExec.disabled = false;
                btnExec.textContent = 'Execute Safe Retry';
            }
        }
    },

    closeDetailModal() {
        if (typeof document === 'undefined') return;
        const modal = document.getElementById('modal-job-detail');
        if (modal) modal.style.display = 'none';
    },

    closeFailureModal() {
        if (typeof document === 'undefined') return;
        const modal = document.getElementById('modal-failure-queue');
        if (modal) modal.style.display = 'none';
    },

    closeRetryModal() {
        if (typeof document === 'undefined') return;
        const modal = document.getElementById('modal-retry-confirm');
        if (modal) modal.style.display = 'none';
    },

    showLoadingState() {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('jobs-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="9" class="rm-empty-state">Loading processing jobs...</td></tr>`;
        }
    },

    renderErrorState(msg) {
        if (typeof document === 'undefined') return;
        const tbody = document.getElementById('jobs-tbody');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="9" class="rm-empty-state" style="color: #b91c1c;">⚠️ ${this.escapeHtml(msg)}</td></tr>`;
        }
    },

    // Pure logic formatting helpers for UI & testing
    formatStatusBadge(status) {
        switch (status) {
            case 'QUEUED':
                return '<span class="st-badge st-queued">Queued</span>';
            case 'RUNNING':
                return '<span class="st-badge st-running">Running</span>';
            case 'COMPLETED':
                return '<span class="st-badge st-completed">Completed</span>';
            case 'FAILED':
                return '<span class="st-badge st-failed">Failed</span>';
            case 'RETRY_WAIT':
                return '<span class="st-badge st-retry">Retry Wait</span>';
            case 'CANCELLED':
                return '<span class="st-badge st-cancelled">Cancelled</span>';
            default:
                return `<span class="st-badge">${this.escapeHtml(status || '—')}</span>`;
        }
    },

    formatStageStatusBadge(status) {
        switch (status) {
            case 'COMPLETED':
                return '<span class="rm-pill" style="background: #d1fae5; color: #065f46;">Done</span>';
            case 'RUNNING':
                return '<span class="rm-pill" style="background: #e0f2fe; color: #0369a1;">Running</span>';
            case 'FAILED':
                return '<span class="rm-pill" style="background: #fee2e2; color: #991b1b;">Failed</span>';
            case 'SKIPPED':
                return '<span class="rm-pill" style="background: #f1f5f9; color: #64748b;">Skipped</span>';
            default:
                return '<span class="rm-pill" style="background: #f8fafc; color: #94a3b8;">Pending</span>';
        }
    },

    formatDuration(ms) {
        if (ms === undefined || ms === null || ms <= 0) return '0s';
        if (ms < 1000) return `${ms}ms`;
        const sec = (ms / 1000).toFixed(1);
        return `${sec}s`;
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

    validateRetryPayload(payload) {
        if (!payload) return { valid: false, error: 'Payload is required' };
        if (!payload.reason || !payload.reason.trim()) {
            return { valid: false, error: 'Administrative justification / reason is required' };
        }
        if (!payload.confirmed) {
            return { valid: false, error: 'Explicit confirmation is required' };
        }
        return { valid: true };
    }
};

// Global assignment for HTML script loading
if (typeof window !== 'undefined') {
    window.ResumeMonitoringController = ResumeMonitoringController;
    document.addEventListener('DOMContentLoaded', () => {
        ResumeMonitoringController.init();
    });
}

