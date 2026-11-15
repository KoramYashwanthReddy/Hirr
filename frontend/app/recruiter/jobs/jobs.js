import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { jobsApi } from './jobs.api.js';

let currentPage = 0;
let totalPages = 1;
let currentFilterStatus = 'ALL';
let currentAssignedOnly = true; // Default to Recruiter's assigned jobs workspace
let searchDebounceTimeout = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadDashboardStats();
    await loadJobs();
    setupEventListeners();
});

async function loadDashboardStats() {
    try {
        const stats = await jobsApi.getDashboard();
        
        const elAssigned = document.getElementById('kpi-assigned-jobs');
        if (elAssigned) elAssigned.textContent = stats.assignedJobs != null ? stats.assignedJobs : 0;

        const elActive = document.getElementById('kpi-active-jobs');
        if (elActive) elActive.textContent = stats.activeJobs != null ? stats.activeJobs : 0;

        const elPending = document.getElementById('kpi-pending-approval');
        if (elPending) elPending.textContent = stats.pendingApprovalJobs != null ? stats.pendingApprovalJobs : 0;

        const elDrafts = document.getElementById('kpi-drafts');
        if (elDrafts) elDrafts.textContent = stats.draftJobs != null ? stats.draftJobs : 0;

        const elApps = document.getElementById('kpi-total-apps');
        if (elApps) elApps.textContent = stats.totalApplications != null ? stats.totalApplications : 0;

        const elInterviews = document.getElementById('kpi-interviews');
        if (elInterviews) elInterviews.textContent = stats.scheduledInterviews != null ? stats.scheduledInterviews : 0;

        // Update Tab Badges
        const setBadge = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = val != null ? val : 0;
        };
        setBadge('badge-all', stats.totalJobs);
        setBadge('badge-assigned', stats.assignedJobs);
        setBadge('badge-active', stats.activeJobs);
        setBadge('badge-draft', stats.draftJobs);
        setBadge('badge-pending', stats.pendingApprovalJobs);
        setBadge('badge-paused', stats.pausedJobs);
        setBadge('badge-closed', stats.closedJobs);
    } catch (e) {
        console.error('Failed to load dashboard KPIs:', e);
    }
}

async function loadJobs() {
    const tbody = document.getElementById('jobs-table-body');
    const emptyState = document.getElementById('empty-state');
    const pagination = document.getElementById('pagination-controls');
    if (!tbody) return;

    tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#64748B;">Loading job requisitions...</td></tr>`;
    if (emptyState) emptyState.style.display = 'none';

    const search = (document.getElementById('jobs-search-input')?.value || '').trim();
    const dept = document.getElementById('jobs-dept-filter')?.value || '';
    const loc = document.getElementById('jobs-location-filter')?.value || '';

    const params = {
        page: currentPage,
        size: 10,
        query: search,
        department: dept,
        location: loc
    };

    if (currentAssignedOnly) {
        params.assignedOnly = true;
    }

    if (currentFilterStatus && currentFilterStatus !== 'ALL') {
        params.status = currentFilterStatus;
    }

    try {
        const res = await jobsApi.getJobs(params);
        const jobs = res.items || [];
        totalPages = res.totalPages || 1;
        const totalElements = res.totalElements || 0;

        if (!jobs.length) {
            tbody.innerHTML = '';
            if (emptyState) emptyState.style.display = 'block';
            if (pagination) pagination.style.display = 'none';
            return;
        }

        if (emptyState) emptyState.style.display = 'none';
        if (pagination) pagination.style.display = 'flex';

        renderTableRows(jobs);
        renderPagination(totalElements, jobs.length);
    } catch (e) {
        console.error('Failed to load jobs list:', e);
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#DC2626;">Failed to retrieve job postings. Please refresh or check connection.</td></tr>`;
    }
}

function renderTableRows(jobs) {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    tbody.innerHTML = jobs.map(j => {
        const rawStatus = (j.rawStatus || '').toUpperCase();
        return `
            <tr>
                <td>
                    <a href="/app/recruiter/job-details/job-details.html?id=${j.rawId}" style="font-weight:700; color:#0F172A; text-decoration:none; display:block; font-size:0.92rem;">${escapeHtml(j.title)}</a>
                    <div style="font-size:0.75rem; color:#64748B; margin-top:2px;">
                        <span style="font-family:monospace; font-weight:600; color:#475569;">${escapeHtml(j.reqCode)}</span> • ${escapeHtml(j.type)}
                    </div>
                </td>
                <td><span class="rc-chip">${escapeHtml(j.dept)}</span></td>
                <td>
                    <div style="font-size:0.85rem; color:#334155; font-weight:500;">${escapeHtml(j.location)}</div>
                    <div style="font-size:0.72rem; color:#64748B;">${escapeHtml(j.workMode)}</div>
                </td>
                <td>
                    <div style="font-size:0.8rem; color:#0F172A; font-weight:600;">
                        👤 Recruiter: <span style="color:#2563EB;">${escapeHtml(j.assignedRecruiterName)}</span>
                    </div>
                    <div style="font-size:0.75rem; color:#64748B;">
                        🎯 Lead: ${escapeHtml(j.assignedHiringManagerName)}
                    </div>
                </td>
                <td>
                    <a href="/app/recruiter/applications/applications.html?jobId=${j.rawId}" style="display:inline-flex; align-items:center; gap:4px; font-weight:700; color:#2563EB; text-decoration:none;">
                        ${j.apps} <span style="font-size:0.72rem; color:#64748B; font-weight:normal;">apps</span>
                    </a>
                </td>
                <td>
                    <span class="rc-status-pill ${getStatusPillClass(rawStatus)}">
                        ● ${escapeHtml(j.status)}
                    </span>
                </td>
                <td style="color:#64748B; font-size:0.8rem;">${escapeHtml(j.created)}</td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; align-items:center; gap:6px;">
                        <a href="/app/recruiter/job-details/job-details.html?id=${j.rawId}" class="rc-btn-sm rc-btn-secondary" style="padding:4px 9px;">View</a>
                        <a href="/app/recruiter/pipeline/pipeline.html?jobId=${j.rawId}" class="rc-btn-sm rc-btn-primary" style="padding:4px 9px;">Pipeline</a>
                        
                        <div class="rc-popover-container">
                            <button class="rc-btn-sm rc-btn-secondary btn-open-popover" data-id="${j.rawId}" style="padding:4px 8px;">•••</button>
                            <div class="rc-popover-menu" id="popover-${j.rawId}">
                                ${rawStatus === 'DRAFT' ? `
                                    <button class="rc-popover-item btn-action" data-action="submit-approval" data-id="${j.rawId}">
                                        📤 Submit for Approval
                                    </button>
                                ` : ''}

                                ${rawStatus === 'ACTIVE' ? `
                                    <button class="rc-popover-item btn-action" data-action="pause" data-id="${j.rawId}">
                                        ⏸ Pause Requisition
                                    </button>
                                    <button class="rc-popover-item btn-action danger" data-action="close" data-id="${j.rawId}">
                                        🛑 Close Requisition
                                    </button>
                                ` : ''}

                                ${rawStatus === 'PAUSED' ? `
                                    <button class="rc-popover-item btn-action" data-action="resume" data-id="${j.rawId}">
                                        ▶ Resume Requisition
                                    </button>
                                    <button class="rc-popover-item btn-action danger" data-action="close" data-id="${j.rawId}">
                                        🛑 Close Requisition
                                    </button>
                                ` : ''}

                                ${rawStatus === 'CLOSED' ? `
                                    <button class="rc-popover-item btn-action" data-action="reopen" data-id="${j.rawId}">
                                        🔄 Reopen Requisition
                                    </button>
                                ` : ''}

                                <button class="rc-popover-item btn-action" data-action="duplicate" data-id="${j.rawId}">
                                    📑 Duplicate Draft
                                </button>
                                <button class="rc-popover-item btn-action" data-action="fair-hiring" data-id="${j.rawId}">
                                    🔒 Fair Hiring & Bias Controls
                                </button>
                                <button class="rc-popover-item btn-action" data-action="activity" data-id="${j.rawId}">
                                    📜 View Activity Log
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    attachRowActionListeners();
}

function attachRowActionListeners() {
    // Popover trigger listeners
    document.querySelectorAll('.btn-open-popover').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = e.currentTarget.getAttribute('data-id');
            const targetMenu = document.getElementById(`popover-${id}`);
            
            // Close other popovers
            document.querySelectorAll('.rc-popover-menu').forEach(m => {
                if (m !== targetMenu) m.classList.remove('open');
            });

            if (targetMenu) {
                targetMenu.classList.toggle('open');
            }
        });
    });

    // Consequential actions
    document.querySelectorAll('.btn-action').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            const id = e.currentTarget.getAttribute('data-id');
            const action = e.currentTarget.getAttribute('data-action');
            
            // Close open popovers
            document.querySelectorAll('.rc-popover-menu').forEach(m => m.classList.remove('open'));

            try {
                if (action === 'submit-approval') {
                    await jobsApi.submitForApproval(id, 'Submitted by recruiter for management review');
                    alert('Job requisition submitted for formal approval.');
                } else if (action === 'pause') {
                    if (confirm('Are you sure you want to pause this active job requisition?')) {
                        await jobsApi.pauseJob(id);
                    }
                } else if (action === 'resume') {
                    await jobsApi.resumeJob(id);
                } else if (action === 'close') {
                    const reason = prompt('Please enter closure reason (e.g. Position filled, cancelled):', 'Position filled');
                    if (reason !== null) {
                        await jobsApi.closeJob(id, reason);
                    }
                } else if (action === 'reopen') {
                    if (confirm('Reopen this closed job requisition?')) {
                        await jobsApi.reopenJob(id);
                    }
                } else if (action === 'duplicate') {
                    const copy = await jobsApi.duplicateJob(id);
                    alert(`Job duplicated successfully as DRAFT (REQ #${copy.id || copy.rawId}).`);
                } else if (action === 'fair-hiring') {
                    await openFairHiringModal(id);
                    return;
                } else if (action === 'activity') {
                    await openActivityModal(id);
                    return;
                }

                await loadDashboardStats();
                await loadJobs();
            } catch (err) {
                alert('Operation failed: ' + (err.message || 'Please check permissions.'));
            }
        });
    });
}

async function openActivityModal(jobId) {
    const modal = document.getElementById('modal-job-activity');
    const container = document.getElementById('activity-timeline');
    const title = document.getElementById('activity-modal-title');
    if (!modal || !container) return;

    if (title) title.textContent = `Requisition Activity Trail (Job #${jobId})`;
    container.innerHTML = `<div style="text-align:center; padding:20px; color:#64748B;">Loading activity trail...</div>`;
    modal.style.display = 'flex';

    try {
        const activities = await jobsApi.getJobActivity(jobId);
        if (!activities.length) {
            container.innerHTML = `<div style="text-align:center; padding:20px; color:#64748B;">No recorded activity events for this requisition.</div>`;
            return;
        }

        container.innerHTML = activities.map(a => `
            <div style="border-left:3px solid #2563EB; padding-left:12px; margin-bottom:8px;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <strong style="font-size:0.85rem; color:#0F172A;">${escapeHtml(a.action)}</strong>
                    <span style="font-size:0.75rem; color:#94A3B8;">${a.timestamp ? String(a.timestamp).replace('T', ' ') : 'Recent'}</span>
                </div>
                <div style="font-size:0.8rem; color:#475569; margin-top:2px;">${escapeHtml(a.details || '')}</div>
                <div style="font-size:0.72rem; color:#64748B; margin-top:1px;">Actor: ${escapeHtml(a.actor || 'System')}</div>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div style="text-align:center; padding:20px; color:#DC2626;">Failed to load activity events.</div>`;
    }
}

function renderPagination(totalElements, pageItemsCount) {
    const pagination = document.getElementById('pagination-controls');
    const showingText = document.getElementById('showing-text');
    const pageButtons = document.getElementById('page-buttons');
    if (!pagination || !showingText || !pageButtons) return;

    const start = currentPage * 10 + 1;
    const end = Math.min((currentPage + 1) * 10, totalElements);
    showingText.textContent = `Showing ${totalElements > 0 ? start : 0} to ${end} of ${totalElements} jobs`;

    let html = '';
    if (currentPage > 0) {
        html += `<button class="rc-btn-sm rc-btn-secondary btn-page" data-page="${currentPage - 1}">Prev</button>`;
    }
    for (let p = 0; p < totalPages; p++) {
        const isCurrent = p === currentPage;
        html += `<button class="rc-btn-sm ${isCurrent ? 'rc-btn-primary' : 'rc-btn-secondary'} btn-page" data-page="${p}">${p + 1}</button>`;
    }
    if (currentPage < totalPages - 1) {
        html += `<button class="rc-btn-sm rc-btn-secondary btn-page" data-page="${currentPage + 1}">Next</button>`;
    }
    pageButtons.innerHTML = html;

    document.querySelectorAll('.btn-page').forEach(b => {
        b.addEventListener('click', (e) => {
            currentPage = parseInt(e.currentTarget.getAttribute('data-page'), 10);
            loadJobs();
        });
    });
}

function getStatusPillClass(status) {
    switch (status) {
        case 'ACTIVE': return 'green';
        case 'PAUSED': return 'amber';
        case 'PENDING_APPROVAL': return 'purple';
        case 'CLOSED': return 'blue';
        case 'REJECTED': return 'red';
        default: return 'amber';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function setupEventListeners() {
    // Close popovers on outer click
    document.addEventListener('click', () => {
        document.querySelectorAll('.rc-popover-menu').forEach(m => m.classList.remove('open'));
    });

    // Tab filtering
    document.querySelectorAll('.rc-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            const clicked = e.currentTarget;
            clicked.classList.add('active');

            const assigned = clicked.getAttribute('data-assigned');
            const status = clicked.getAttribute('data-status');

            if (assigned === 'true') {
                currentAssignedOnly = true;
                currentFilterStatus = 'ALL';
                const scopeSelect = document.getElementById('jobs-scope-filter');
                if (scopeSelect) scopeSelect.value = 'assigned';
            } else {
                currentAssignedOnly = false;
                currentFilterStatus = status || 'ALL';
                const scopeSelect = document.getElementById('jobs-scope-filter');
                if (scopeSelect) scopeSelect.value = 'all';
            }

            currentPage = 0;
            loadJobs();
        });
    });

    // Scope select filter
    document.getElementById('jobs-scope-filter')?.addEventListener('change', (e) => {
        currentAssignedOnly = e.target.value === 'assigned';
        currentPage = 0;
        loadJobs();
    });

    // Search input with 300ms debounce
    document.getElementById('jobs-search-input')?.addEventListener('input', () => {
        clearTimeout(searchDebounceTimeout);
        searchDebounceTimeout = setTimeout(() => {
            currentPage = 0;
            loadJobs();
        }, 300);
    });

    document.getElementById('jobs-dept-filter')?.addEventListener('change', () => {
        currentPage = 0;
        loadJobs();
    });

    document.getElementById('jobs-location-filter')?.addEventListener('change', () => {
        currentPage = 0;
        loadJobs();
    });

    // Create modal toggles
    const modal = document.getElementById('modal-create-job');
    const openBtn = document.getElementById('btn-open-create-job');
    const emptyCreateBtn = document.getElementById('btn-empty-create');
    const closeBtn = document.getElementById('btn-close-create-job');
    const closeX = document.getElementById('btn-close-create-job-x');

    const openModal = () => { if (modal) modal.style.display = 'flex'; };
    const closeModal = () => { if (modal) modal.style.display = 'none'; };

    if (openBtn) openBtn.addEventListener('click', openModal);
    if (emptyCreateBtn) emptyCreateBtn.addEventListener('click', openModal);
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (closeX) closeX.addEventListener('click', closeModal);

    // Activity modal close
    const activityModal = document.getElementById('modal-job-activity');
    document.getElementById('btn-close-activity')?.addEventListener('click', () => {
        if (activityModal) activityModal.style.display = 'none';
    });

    // Form submission
    document.getElementById('form-create-job')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const submitBtn = document.getElementById('btn-submit-job');
        if (submitBtn) submitBtn.disabled = true;

        const newJob = {
            title: document.getElementById('job-title')?.value?.trim(),
            department: document.getElementById('job-dept')?.value?.trim() || 'General',
            location: document.getElementById('job-loc')?.value?.trim() || 'Remote',
            employmentType: document.getElementById('job-type')?.value || 'Full-time',
            openingsCount: parseInt(document.getElementById('job-openings')?.value || '1', 10),
            salaryRange: document.getElementById('job-salary')?.value?.trim() || 'Undisclosed',
            requiredSkills: document.getElementById('job-required-skills')?.value?.trim() || '',
            preferredSkills: document.getElementById('job-preferred-skills')?.value?.trim() || '',
            skills: document.getElementById('job-skills')?.value?.trim() || document.getElementById('job-required-skills')?.value?.trim() || '',
            description: document.getElementById('job-desc')?.value?.trim() || 'No description provided.',
            status: 'DRAFT'
        };

        try {
            await jobsApi.createJob(newJob);
            closeModal();
            document.getElementById('form-create-job')?.reset();
            alert('Requisition created successfully as DRAFT.');
            await loadDashboardStats();
            await loadJobs();
        } catch (err) {
            alert('Failed to create job: ' + (err.message || 'Please verify form fields and company authorization.'));
        } finally {
            if (submitBtn) submitBtn.disabled = false;
        }
    });

    // Module 30: Server-side Formula-Injection-Safe CSV Export
    document.getElementById('btn-export-csv')?.addEventListener('click', async () => {
        try {
            const btn = document.getElementById('btn-export-csv');
            if (btn) {
                btn.disabled = true;
                btn.textContent = 'Exporting...';
            }
            await jobsApi.exportJobsCsv({
                status: currentFilterStatus !== 'ALL' ? currentFilterStatus : null,
                department: document.getElementById('jobs-dept-filter')?.value,
                location: document.getElementById('jobs-location-filter')?.value,
                searchTerm: document.getElementById('jobs-search-input')?.value?.trim()
            });
        } catch (err) {
            alert('Export failed: ' + (err.message || 'Please verify network connection and authorization.'));
        } finally {
            const btn = document.getElementById('btn-export-csv');
            if (btn) {
                btn.disabled = false;
                btn.textContent = 'Export CSV';
            }
        }
    });

    // Module 30: Bulk Job Import Wizard
    const importModal = document.getElementById('modal-import-jobs');
    const openImportBtn = document.getElementById('btn-open-import-jobs');
    const closeImportBtn = document.getElementById('btn-close-import-jobs');
    const closeImportX = document.getElementById('btn-close-import-jobs-x');
    const cancelImportPreview = document.getElementById('btn-cancel-import-preview');
    const finishImportBtn = document.getElementById('btn-finish-import');

    const stepUpload = document.getElementById('import-step-upload');
    const stepPreview = document.getElementById('import-step-preview');
    const stepResults = document.getElementById('import-step-results');

    let selectedImportFile = null;
    let currentBatchRef = null;

    const resetImportWizard = () => {
        selectedImportFile = null;
        currentBatchRef = null;
        const fileInput = document.getElementById('import-file-input');
        if (fileInput) fileInput.value = '';
        const dropLabel = document.getElementById('import-dropzone-label');
        if (dropLabel) dropLabel.textContent = 'Click to select or drag & drop CSV file';
        const validateBtn = document.getElementById('btn-validate-import-file');
        if (validateBtn) validateBtn.disabled = true;

        if (stepUpload) stepUpload.style.display = 'block';
        if (stepPreview) stepPreview.style.display = 'none';
        if (stepResults) stepResults.style.display = 'none';
    };

    const openImportModal = () => {
        resetImportWizard();
        if (importModal) importModal.style.display = 'flex';
    };

    const closeImportModal = () => {
        if (importModal) importModal.style.display = 'none';
        resetImportWizard();
    };

    if (openImportBtn) openImportBtn.addEventListener('click', openImportModal);
    if (closeImportBtn) closeImportBtn.addEventListener('click', closeImportModal);
    if (closeImportX) closeImportX.addEventListener('click', closeImportModal);
    if (cancelImportPreview) cancelImportPreview.addEventListener('click', closeImportModal);
    if (finishImportBtn) finishImportBtn.addEventListener('click', async () => {
        closeImportModal();
        await loadDashboardStats();
        await loadJobs();
    });

    // Template Download
    document.getElementById('btn-download-import-template')?.addEventListener('click', async () => {
        try {
            await jobsApi.downloadBulkImportTemplate();
        } catch (e) {
            alert('Failed to download template: ' + e.message);
        }
    });

    // File Selection & Drag-and-Drop
    const dropzone = document.getElementById('import-dropzone');
    const fileInput = document.getElementById('import-file-input');

    if (dropzone && fileInput) {
        dropzone.addEventListener('click', () => fileInput.click());

        dropzone.addEventListener('dragover', (e) => {
            e.preventDefault();
            dropzone.style.borderColor = '#4338CA';
            dropzone.style.background = '#EEF2FF';
        });

        dropzone.addEventListener('dragleave', () => {
            dropzone.style.borderColor = '#CBD5E1';
            dropzone.style.background = '#FAFAFA';
        });

        dropzone.addEventListener('drop', (e) => {
            e.preventDefault();
            dropzone.style.borderColor = '#CBD5E1';
            dropzone.style.background = '#FAFAFA';
            if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
                handleFileSelection(e.dataTransfer.files[0]);
            }
        });

        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files.length > 0) {
                handleFileSelection(fileInput.files[0]);
            }
        });
    }

    const handleFileSelection = (file) => {
        if (!file.name.toLowerCase().endsWith('.csv')) {
            alert('Please select a valid CSV file (.csv extension)');
            return;
        }
        selectedImportFile = file;
        const dropLabel = document.getElementById('import-dropzone-label');
        if (dropLabel) dropLabel.textContent = `Selected: ${file.name} (${(file.size / 1024).toFixed(1)} KB)`;
        const validateBtn = document.getElementById('btn-validate-import-file');
        if (validateBtn) validateBtn.disabled = false;
    };

    // Step 1 -> Step 2: Validate File
    document.getElementById('btn-validate-import-file')?.addEventListener('click', async () => {
        if (!selectedImportFile) return;
        const validateBtn = document.getElementById('btn-validate-import-file');
        try {
            validateBtn.disabled = true;
            validateBtn.textContent = 'Validating...';

            const preview = await jobsApi.validateBulkImport(selectedImportFile);

            document.getElementById('preview-stat-total').textContent = preview.totalRows || 0;
            document.getElementById('preview-stat-valid').textContent = preview.validRows || 0;
            document.getElementById('preview-stat-invalid').textContent = preview.invalidRows || 0;
            document.getElementById('preview-stat-duplicates').textContent = preview.duplicateCandidates || 0;

            const quotaAlert = document.getElementById('preview-quota-alert');
            if (preview.quotaExceeded) {
                quotaAlert.style.display = 'block';
                quotaAlert.style.background = '#FEF3C7';
                quotaAlert.style.color = '#92400E';
                quotaAlert.style.border = '1px solid #FCD34D';
                quotaAlert.textContent = `⚠️ Quota Warning: ${preview.quotaMessage}`;
            } else {
                quotaAlert.style.display = 'none';
            }

            const tbody = document.getElementById('preview-table-body');
            tbody.innerHTML = '';
            (preview.sampleRows || []).forEach(row => {
                const tr = document.createElement('tr');
                tr.style.borderBottom = '1px solid #F1F5F9';

                let statusBadge = '<span style="color:#059669; font-weight:600;">Valid</span>';
                if (row.status === 'INVALID') {
                    statusBadge = '<span style="color:#DC2626; font-weight:600;">Invalid</span>';
                } else if (row.status === 'DUPLICATE_WARNING') {
                    statusBadge = '<span style="color:#D97706; font-weight:600;">Duplicate</span>';
                }

                let remarks = '';
                if (row.errors && row.errors.length) {
                    remarks = `<span style="color:#B91C1C;">${row.errors.join('; ')}</span>`;
                } else if (row.warnings && row.warnings.length) {
                    remarks = `<span style="color:#92400E;">${row.warnings.join('; ')}</span>`;
                } else {
                    remarks = '<span style="color:#64748B;">Ready for import</span>';
                }

                tr.innerHTML = `
                    <td style="padding:6px 10px; color:#64748B;">${row.rowNumber}</td>
                    <td style="padding:6px 10px; font-weight:500; color:#1E293B;">${row.title || '—'}</td>
                    <td style="padding:6px 10px; color:#64748B;">${row.location || '—'}</td>
                    <td style="padding:6px 10px;">${statusBadge}</td>
                    <td style="padding:6px 10px; font-size:0.75rem;">${remarks}</td>
                `;
                tbody.appendChild(tr);
            });

            if (stepUpload) stepUpload.style.display = 'none';
            if (stepPreview) stepPreview.style.display = 'block';
        } catch (err) {
            alert('Validation failed: ' + (err.message || 'Malformed file or format error'));
        } finally {
            validateBtn.disabled = false;
            validateBtn.textContent = 'Validate File & Preview';
        }
    });

    document.getElementById('btn-back-to-upload')?.addEventListener('click', () => {
        if (stepUpload) stepUpload.style.display = 'block';
        if (stepPreview) stepPreview.style.display = 'none';
    });

    // Step 2 -> Step 3: Confirm & Execute Import
    document.getElementById('btn-confirm-import-execute')?.addEventListener('click', async () => {
        if (!selectedImportFile) return;
        const confirmBtn = document.getElementById('btn-confirm-import-execute');
        try {
            confirmBtn.disabled = true;
            confirmBtn.textContent = 'Processing Import...';

            const importMode = document.getElementById('import-mode-select')?.value || 'CREATE_DRAFT';
            const skipDuplicates = document.getElementById('import-skip-duplicates')?.checked ?? true;

            const result = await jobsApi.processBulkImport(selectedImportFile, {
                importMode,
                skipDuplicates
            });

            currentBatchRef = result.batchReference;

            const icon = document.getElementById('result-status-icon');
            const heading = document.getElementById('result-status-heading');
            const summary = document.getElementById('result-status-summary');
            const detailsBox = document.getElementById('result-details-box');
            const errCsvBtn = document.getElementById('btn-download-error-report');

            if (result.status === 'COMPLETED') {
                if (icon) icon.textContent = '🎉';
                if (heading) heading.textContent = 'Import Completed Successfully';
            } else if (result.status === 'COMPLETED_WITH_ERRORS') {
                if (icon) icon.textContent = '⚠️';
                if (heading) heading.textContent = 'Import Completed with Warnings/Errors';
            } else {
                if (icon) icon.textContent = '❌';
                if (heading) heading.textContent = 'Import Failed';
            }

            if (summary) summary.textContent = `Batch Reference: ${result.batchReference} — ${result.summary}`;

            if (detailsBox) {
                detailsBox.innerHTML = `
                    <div style="display:grid; grid-template-columns: repeat(4, 1fr); gap:10px; margin-bottom:10px;">
                        <div><strong>Total Rows:</strong> ${result.totalRows}</div>
                        <div style="color:#047857;"><strong>Created:</strong> ${result.createdJobsCount}</div>
                        <div style="color:#B45309;"><strong>Duplicates:</strong> ${result.duplicateRows}</div>
                        <div style="color:#B91C1C;"><strong>Failed:</strong> ${result.failedRows}</div>
                    </div>
                    <div style="color:#64748B;">Mode: <strong>${result.importMode}</strong> | Skipped: ${result.skippedRows}</div>
                `;
            }

            if (errCsvBtn) {
                if (result.failedRows > 0 || result.duplicateRows > 0) {
                    errCsvBtn.style.display = 'block';
                    errCsvBtn.onclick = () => jobsApi.downloadBulkErrorCsv(result.batchReference);
                } else {
                    errCsvBtn.style.display = 'none';
                }
            }

            if (stepPreview) stepPreview.style.display = 'none';
            if (stepResults) stepResults.style.display = 'block';
        } catch (err) {
            alert('Import failed: ' + (err.message || 'Server error while processing jobs'));
        } finally {
            confirmBtn.disabled = false;
            confirmBtn.textContent = 'Confirm & Process Import';
        }
    });

    // Fair Hiring Modal Listeners (Module 49)
    const fhModal = document.getElementById('modal-fair-hiring-settings');
    document.getElementById('btn-close-fh-modal')?.addEventListener('click', () => {
        if (fhModal) fhModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-fh-modal')?.addEventListener('click', () => {
        if (fhModal) fhModal.style.display = 'none';
    });

    document.getElementById('form-fair-hiring-settings')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const jobId = document.getElementById('fh-job-id')?.value;
        if (!jobId) return;

        const enabled = document.getElementById('fh-enabled')?.checked;
        const evalRequired = document.getElementById('fh-eval-required')?.checked;

        const maskedStages = Array.from(document.querySelectorAll('input[name="fh-stage"]:checked')).map(cb => cb.value);
        const maskedFields = Array.from(document.querySelectorAll('input[name="fh-field"]:checked')).map(cb => cb.value);
        const revealStages = Array.from(document.querySelectorAll('input[name="fh-reveal-stage"]:checked')).map(cb => cb.value);

        const payload = {
            enabled,
            maskedStages,
            maskedFields,
            unmaskedRoles: ['ROLE_COMPANY_ADMIN', 'ROLE_SUPER_ADMIN'],
            evaluationRequiredBeforeReveal: evalRequired,
            revealPermittedStages: revealStages,
            requireStructuredCriteria: true
        };

        try {
            await jobsApi.updateFairHiringConfig(jobId, payload);
            alert('Fair Hiring guardrails updated successfully for requisition #' + jobId);
            if (fhModal) fhModal.style.display = 'none';
        } catch (err) {
            alert('Failed to update Fair Hiring guardrails: ' + (err.message || 'Unknown error'));
        }
    });
}

async function openFairHiringModal(jobId) {
    const modal = document.getElementById('modal-fair-hiring-settings');
    const subtitle = document.getElementById('fh-modal-subtitle');
    const jobIdInput = document.getElementById('fh-job-id');
    if (!modal) return;

    if (jobIdInput) jobIdInput.value = jobId;
    if (subtitle) subtitle.textContent = `Configure bias guardrails for Requisition #${jobId}`;

    modal.style.display = 'flex';

    try {
        const config = await jobsApi.getFairHiringConfig(jobId);
        if (config) {
            const enabledCb = document.getElementById('fh-enabled');
            if (enabledCb) enabledCb.checked = config.enabled !== false;

            const evalCb = document.getElementById('fh-eval-required');
            if (evalCb) evalCb.checked = config.evaluationRequiredBeforeReveal !== false;

            const maskedStages = config.maskedStages || ['APPLIED', 'SCREENING', 'SHORTLISTED'];
            document.querySelectorAll('input[name="fh-stage"]').forEach(cb => {
                cb.checked = maskedStages.includes(cb.value);
            });

            const maskedFields = config.maskedFields || ['NAME', 'PHOTO', 'EMAIL', 'PHONE', 'LOCATION', 'RESUME_DIRECT_DOWNLOAD'];
            document.querySelectorAll('input[name="fh-field"]').forEach(cb => {
                cb.checked = maskedFields.includes(cb.value);
            });

            const revealStages = config.revealPermittedStages || ['INTERVIEW', 'OFFER', 'HIRED'];
            document.querySelectorAll('input[name="fh-reveal-stage"]').forEach(cb => {
                cb.checked = revealStages.includes(cb.value);
            });
        }
    } catch (e) {
        console.warn('Could not load existing Fair Hiring config for job:', e);
    }
}

