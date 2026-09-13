(function () {
    'use strict';

    window.__companyJobsActionsLoaded = true;

    const stopEvent = (e) => {
        if (!e) return;
        if (e.preventDefault) e.preventDefault();
        if (e.stopPropagation) e.stopPropagation();
        if (e.stopImmediatePropagation) e.stopImmediatePropagation();
    };

    const setText = (id, value) => {
        const el = document.getElementById(id);
        if (el) el.innerText = value;
    };

    const escapeHtml = (value) => String(value || '').replace(/[&<>"']/g, (ch) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    })[ch]);

    const showModal = (id) => {
        const modal = document.getElementById(id);
        if (!modal) return;
        modal.classList.remove('d-none', 'hidden');
        modal.classList.add('active', 'show');
        modal.removeAttribute('aria-hidden');
        modal.style.setProperty('display', 'flex', 'important');
        modal.style.setProperty('visibility', 'visible', 'important');
        modal.style.setProperty('opacity', '1', 'important');
        modal.style.setProperty('z-index', '999999', 'important');
    };

    const hideModal = (id) => {
        const modal = document.getElementById(id);
        if (!modal) return;
        modal.classList.add('d-none');
        modal.classList.remove('active', 'show');
        modal.setAttribute('aria-hidden', 'true');
        modal.style.setProperty('display', 'none', 'important');
    };

    // Expose early on window
    window.showModal = showModal;
    window.hideModal = hideModal;

    // --- CREATE JOB STEPPER ---
    const resetCreateJobForm = () => {
        ['input-job-title', 'input-job-location', 'input-job-deadline', 'textarea-job-desc', 'input-job-exp', 'input-job-skills', 'input-salary-min', 'input-salary-max'].forEach(id => {
            const input = document.getElementById(id);
            if (input) input.value = '';
        });
        const deptSelect = document.getElementById('select-job-department');
        if (deptSelect) deptSelect.selectedIndex = 0;
        setText('char-count-display', '0/5000');
        setCreateJobStep(1);
    };

    const setCreateJobStep = (stepNumber) => {
        for (let i = 1; i <= 4; i++) {
            const step = document.getElementById(`job-step-${i}`);
            const nav = document.getElementById(`step-nav-${i}`);
            if (step) {
                step.classList.toggle('d-none', i !== stepNumber);
                step.style.display = i === stepNumber ? 'block' : 'none';
            }
            if (nav) nav.classList.toggle('active', i <= stepNumber);
        }

        const nextBtn = document.getElementById('btn-job-next');
        if (nextBtn) nextBtn.innerText = stepNumber === 4 ? 'Publish Job' : 'Next →';
        if (stepNumber === 4) renderCreateJobSummary();
    };

    const getCurrentCreateStep = () => {
        for (let i = 1; i <= 4; i++) {
            const step = document.getElementById(`job-step-${i}`);
            if (step && step.style.display !== 'none' && !step.classList.contains('d-none')) return i;
        }
        return 1;
    };

    const renderCreateJobSummary = () => {
        const summary = document.getElementById('job-summary-preview');
        if (!summary) return;
        const title = document.getElementById('input-job-title')?.value || 'Untitled Position';
        const dept = document.getElementById('select-job-department')?.value || 'Engineering';
        const loc = document.getElementById('input-job-location')?.value || 'Remote / Hybrid';
        const exp = document.getElementById('input-job-exp')?.value || 'Not specified';
        const skills = document.getElementById('input-job-skills')?.value || 'Not specified';
        const salMin = document.getElementById('input-salary-min')?.value;
        const salMax = document.getElementById('input-salary-max')?.value;
        const salRange = salMin && salMax ? `₹${Number(salMin).toLocaleString()} - ₹${Number(salMax).toLocaleString()} / year` : 'Competitive Salary';

        summary.innerHTML = `
            <div style="background:#f8fafc; border:1px solid #e2e8f0; border-radius:10px; padding:18px; margin-bottom:15px;">
                <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                    <div>
                        <h4 style="margin:0 0 4px 0; font-size:1.1rem; color:#0f172a; font-weight:700;">${escapeHtml(title)}</h4>
                        <span style="color:#64748b; font-size:0.85rem;">${escapeHtml(dept)} • ${escapeHtml(loc)}</span>
                    </div>
                    <span class="status-pill-green">Ready to Publish</span>
                </div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px; font-size:0.85rem; color:#475569; margin-top:10px;">
                    <div><strong>Experience:</strong> ${escapeHtml(exp)}</div>
                    <div><strong>Salary Range:</strong> ${escapeHtml(salRange)}</div>
                    <div style="grid-column: span 2;"><strong>Required Skills:</strong> ${escapeHtml(skills)}</div>
                </div>
            </div>
        `;
    };

    const openCreateJobModal = (e) => {
        if (e) stopEvent(e);
        resetCreateJobForm();
        showModal('create-job-modal-backdrop');
    };

    // --- JOB ROW HELPER & METRICS ---
    const readJobRow = (button) => {
        const row = button ? button.closest('tr') : null;
        return {
            row,
            title: row?.querySelector('.job-name')?.innerText.trim() || 'Job Details',
            code: row?.querySelector('.job-code-badge')?.innerText.trim() || '#HIRR-000',
            dept: row?.getAttribute('data-dept') || row?.cells?.[1]?.innerText.trim() || 'Department',
            loc: row?.getAttribute('data-loc') || row?.cells?.[2]?.innerText.trim().replace(/\s+/g, ' ') || 'Location',
            apps: row?.cells?.[3]?.innerText.trim() || '0',
            status: row?.getAttribute('data-status') || row?.cells?.[4]?.innerText.trim() || 'Active'
        };
    };

    const updateJobsMetricsCounts = () => {
        const rows = document.querySelectorAll('#all-jobs-tbody tr');
        let active = 0;
        let paused = 0;
        let closed = 0;

        rows.forEach((row) => {
            const status = (row.getAttribute('data-status') || '').toLowerCase();
            if (status === 'active') active++;
            if (status === 'paused') paused++;
            if (status === 'closed') closed++;
        });

        setText('jobs-stat-total', rows.length);
        setText('jobs-stat-active', active);
        setText('jobs-stat-paused', paused);
        setText('jobs-stat-closed', closed);
    };

    const filterJobsTable = () => {
        const activeTab = document.querySelector('.jobs-subtab-btn.active');
        const tab = activeTab?.getAttribute('data-jobtab') || 'all';
        const query = document.getElementById('jobs-search-input')?.value.trim().toLowerCase() || '';
        const dept = document.getElementById('jobs-dept-filter')?.value.trim().toLowerCase() || '';
        const loc = document.getElementById('jobs-location-filter')?.value.trim().toLowerCase() || '';
        const status = document.getElementById('jobs-status-filter')?.value.trim().toLowerCase() || '';

        const rows = document.querySelectorAll('#all-jobs-tbody tr');
        let visibleCount = 0;

        rows.forEach((row) => {
            const rowText = row.innerText.toLowerCase();
            const rowDept = (row.getAttribute('data-dept') || '').toLowerCase();
            const rowLoc = (row.getAttribute('data-loc') || rowText).toLowerCase();
            const rowStatus = (row.getAttribute('data-status') || '').toLowerCase();
            const tabMatches = tab === 'all' || rowStatus === tab || (tab === 'drafts' && rowStatus === 'draft');
            const visible = tabMatches
                && (!query || rowText.includes(query))
                && (!dept || rowDept.includes(dept))
                && (!loc || rowLoc.includes(loc))
                && (!status || rowStatus.includes(status));
            row.style.display = visible ? '' : 'none';
            if (visible) visibleCount++;
        });

        const paginationInfo = document.querySelector('.jobs-pagination-info');
        if (paginationInfo) {
            paginationInfo.innerText = `Showing 1 to ${Math.min(visibleCount, 8)} of ${visibleCount} jobs`;
        }
    };

    const createJobRow = (status) => {
        const tbody = document.getElementById('all-jobs-tbody');
        if (!tbody) return;

        const title = document.getElementById('input-job-title')?.value.trim() || 'New Job Opening';
        const dept = document.getElementById('select-job-department')?.value || 'Engineering';
        const loc = document.getElementById('input-job-location')?.value.trim() || 'Bangalore, KA';
        const code = `#HIRR-${Math.floor(100 + Math.random() * 900)}`;
        const pillClass = status === 'Draft' ? 'status-pill-amber' : 'status-pill-green';

        const row = document.createElement('tr');
        row.setAttribute('data-status', status);
        row.setAttribute('data-dept', dept);
        row.setAttribute('data-loc', loc);
        row.innerHTML = `
            <td><div class="job-title-col"><strong class="job-name">${escapeHtml(title)}</strong><span class="job-code-badge">${code}</span></div></td>
            <td class="job-dept-text">${escapeHtml(dept)}</td>
            <td><div class="job-loc-col"><span class="job-loc-primary">${escapeHtml(loc)}</span><span class="job-loc-mode">Hybrid</span></div></td>
            <td class="job-apps-count">0</td>
            <td><span class="${pillClass}">${status}</span></td>
            <td class="job-date-text">Just Now</td>
            <td style="text-align: right;">
                <div class="team-action-group">
                    <button type="button" class="btn-job-action-view">View</button>
                    <button type="button" class="btn-job-action-dots">⋮</button>
                </div>
            </td>
        `;
        tbody.insertBefore(row, tbody.firstChild);
        updateJobsMetricsCounts();
        filterJobsTable();
    };

    const setRowStatus = (row, status) => {
        if (!row) return;
        row.setAttribute('data-status', status);
        const statusCell = row.cells?.[4];
        if (statusCell) {
            const className = status === 'Paused' ? 'status-pill-blue' : status === 'Closed' ? 'status-pill-red' : status === 'Draft' ? 'status-pill-amber' : 'status-pill-green';
            statusCell.innerHTML = `<span class="${className}">${status}</span>`;
        }
        updateJobsMetricsCounts();
        filterJobsTable();
    };

    // --- JOB VIEW MODAL & DROPDOWN ---
    const openJobViewModal = (button, e) => {
        if (e) stopEvent(e);
        const data = readJobRow(button);
        window._jobsActiveTargetRow = data.row || window._jobsActiveTargetRow || null;

        setText('job-modal-title', data.title);
        setText('job-modal-code', data.code);
        setText('job-modal-dept-loc', `${data.dept} - ${data.loc}`);
        setText('job-modal-apps-count', data.apps);
        setText('job-modal-info-title', data.title);
        setText('job-modal-info-dept', data.dept);
        setText('job-modal-stat-total', data.apps);

        const statusPill = document.getElementById('job-modal-status-pill');
        if (statusPill) {
            const statusLower = data.status.toLowerCase();
            statusPill.innerText = data.status;
            statusPill.className = statusLower === 'paused'
                ? 'status-pill-blue'
                : statusLower === 'draft'
                    ? 'status-pill-amber'
                    : statusLower === 'closed'
                        ? 'status-pill-red'
                        : 'status-pill-green';
        }

        switchJobViewTab('overview');
        showModal('job-view-modal-backdrop');
    };

    const switchJobViewTab = (targetTab) => {
        document.querySelectorAll('#job-view-modal-backdrop .job-view-subtab').forEach((button) => {
            button.classList.toggle('active', button.getAttribute('data-jobviewtab') === targetTab);
        });
        document.querySelectorAll('#job-view-modal-backdrop .job-view-tab-pane').forEach((pane) => {
            const isTarget = pane.id === `job-modal-pane-${targetTab}`;
            pane.classList.toggle('d-none', !isTarget);
            pane.classList.toggle('active', isTarget);
            pane.style.display = isTarget ? 'block' : 'none';
        });
    };

    const openJobsDropdown = (button, e) => {
        if (e) stopEvent(e);
        const dropdown = document.getElementById('jobs-floating-dropdown');
        if (!dropdown || !button) return;

        const row = button.closest('tr');
        if (row) window._jobsActiveTargetRow = row;

        const toggleText = document.getElementById('jobs-dropdown-toggle-text');
        if (toggleText) {
            const status = (row?.getAttribute('data-status') || '').toLowerCase();
            toggleText.innerText = status === 'paused' ? 'Activate Job' : 'Pause Job';
        }

        const rect = button.getBoundingClientRect();
        const menuWidth = 190;
        dropdown.classList.remove('d-none', 'hidden');
        dropdown.classList.add('jobs-dropdown-open');
        dropdown.style.setProperty('display', 'flex', 'important');
        dropdown.style.position = 'fixed';
        dropdown.style.top = `${Math.max(8, rect.bottom + 6)}px`;
        dropdown.style.left = `${Math.max(8, Math.min(window.innerWidth - menuWidth - 8, rect.right - menuWidth))}px`;
        dropdown.style.visibility = 'visible';
        dropdown.style.opacity = '1';
        dropdown.style.zIndex = '1000000';
    };

    const hideJobsDropdown = () => {
        const dropdown = document.getElementById('jobs-floating-dropdown');
        if (!dropdown) return;
        dropdown.classList.add('d-none');
        dropdown.classList.remove('jobs-dropdown-open');
        dropdown.style.setProperty('display', 'none', 'important');
    };

    const handleJobsDropdownAction = (action, e) => {
        if (e) stopEvent(e);
        const row = window._jobsActiveTargetRow;
        hideJobsDropdown();

        if (action === 'view') return openJobViewModal(row?.querySelector('.btn-job-action-view') || null, e);
        if (action === 'edit') return openCreateJobModal(e);
        if (action === 'toggle-status' && row) {
            const currentStatus = (row.getAttribute('data-status') || '').toLowerCase();
            return setRowStatus(row, currentStatus === 'paused' ? 'Active' : 'Paused');
        }
        if (action === 'close-job' && row) return setRowStatus(row, 'Closed');
        if (action === 'delete' && row && confirm('Are you sure you want to delete this job posting?')) {
            row.remove();
            return updateJobsMetricsCounts();
        }
        if (action === 'copy-link') {
            if (navigator.clipboard) navigator.clipboard.writeText(window.location.href);
            alert('Job link copied to clipboard!');
        }
    };

    const sortJobsTable = (button) => {
        const tbody = document.getElementById('all-jobs-tbody');
        if (!tbody) return;
        const rows = Array.from(tbody.querySelectorAll('tr'));
        const asc = button.getAttribute('data-sort-dir') !== 'asc';
        button.setAttribute('data-sort-dir', asc ? 'asc' : 'desc');
        rows.sort((a, b) => {
            const aName = a.querySelector('.job-name')?.innerText.toLowerCase() || '';
            const bName = b.querySelector('.job-name')?.innerText.toLowerCase() || '';
            return asc ? aName.localeCompare(bName) : bName.localeCompare(aName);
        });
        rows.forEach((row) => tbody.appendChild(row));
    };

    // --- GLOBAL EVENT LISTENERS ---
    document.addEventListener('click', (e) => {
        const target = e.target;
        if (!(target instanceof Element)) return;

        // Dismiss dropdown if clicking outside
        if (!target.closest('#jobs-floating-dropdown, .btn-job-action-dots, #btn-job-modal-more')) {
            hideJobsDropdown();
        }

        // Backdrop click to close modals
        if (target.id === 'create-job-modal-backdrop') return stopEvent(e), hideModal('create-job-modal-backdrop');
        if (target.id === 'job-view-modal-backdrop') return stopEvent(e), hideModal('job-view-modal-backdrop');
        if (target.id === 'import-jobs-modal-backdrop') return stopEvent(e), hideModal('import-jobs-modal-backdrop');
        if (target.id === 'job-templates-modal-backdrop') return stopEvent(e), hideModal('job-templates-modal-backdrop');
        if (target.id === 'manage-departments-modal-backdrop') return stopEvent(e), hideModal('manage-departments-modal-backdrop');

        // Create New Job button triggers
        const createTrigger = target.closest('#tab-jobs .btn-create-job-primary, #btn-open-create-job-modal-jobs-main, #qa-item-create-job-sidebar, #qa-item-create-job');
        if (createTrigger && !createTrigger.classList.contains('btn-revoke-invitation') && !createTrigger.classList.contains('btn-export-app')) {
            return openCreateJobModal(e);
        }

        // View Job modal trigger
        const viewTrigger = target.closest('#all-jobs-tbody .btn-job-action-view');
        if (viewTrigger) return openJobViewModal(viewTrigger, e);

        // Three dots action dropdown trigger
        const dotsTrigger = target.closest('#all-jobs-tbody .btn-job-action-dots, #btn-job-modal-more');
        if (dotsTrigger) return openJobsDropdown(dotsTrigger, e);

        // Status Subtabs navigation
        const subtabBtn = target.closest('.jobs-subtab-btn');
        if (subtabBtn) {
            stopEvent(e);
            document.querySelectorAll('.jobs-subtab-btn').forEach((btn) => btn.classList.remove('active'));
            subtabBtn.classList.add('active');
            return filterJobsTable();
        }

        // KPI Metric Cards click filtering
        const statCard = target.closest('.jobs-metrics-grid .stat-card-v2, #tab-jobs .stat-card-v2');
        if (statCard) {
            stopEvent(e);
            const label = statCard.querySelector('.stat-card-label')?.innerText.trim().toLowerCase() || '';
            let targetTab = 'all';
            if (label.includes('active')) targetTab = 'active';
            else if (label.includes('paused')) targetTab = 'paused';
            else if (label.includes('closed')) targetTab = 'closed';

            document.querySelectorAll('.jobs-subtab-btn').forEach((btn) => {
                btn.classList.toggle('active', (btn.getAttribute('data-jobtab') || '') === targetTab);
            });
            return filterJobsTable();
        }

        // Sort button
        const sortBtn = target.closest('.jobs-sort-btn');
        if (sortBtn) return stopEvent(e), sortJobsTable(sortBtn);

        // Pagination buttons
        const pageBtn = target.closest('.pagination-page-btn, .pagination-btn');
        if (pageBtn && target.closest('#tab-jobs, .jobs-table-footer') && !pageBtn.disabled) {
            stopEvent(e);
            const controls = pageBtn.closest('.pagination-controls');
            const pages = Array.from(controls?.querySelectorAll('.pagination-page-btn') || []);
            const current = pages.findIndex((btn) => btn.classList.contains('active'));
            let nextIndex = current;
            if (pageBtn.classList.contains('pagination-page-btn')) nextIndex = pages.indexOf(pageBtn);
            else if (pageBtn.innerText.includes('Next')) nextIndex = Math.min(pages.length - 1, current + 1);
            else nextIndex = Math.max(0, current - 1);

            pages.forEach((btn, index) => btn.classList.toggle('active', index === nextIndex));
            const prev = controls?.querySelector('.pagination-btn:first-child');
            const next = controls?.querySelector('.pagination-btn:last-child');
            if (prev) prev.disabled = nextIndex === 0;
            if (next) next.disabled = nextIndex === pages.length - 1;
            return;
        }

        // Create Job Stepper Nav click
        const stepNav = target.closest('.job-steps-bar .step-item');
        if (stepNav) {
            stopEvent(e);
            const stepNum = parseInt(stepNav.getAttribute('data-step') || '1', 10);
            return setCreateJobStep(stepNum);
        }

        // Pill Radio Buttons inside modal
        const pillRadio = target.closest('.pill-radio-btn');
        if (pillRadio && target.closest('#create-job-modal-backdrop')) {
            stopEvent(e);
            const group = pillRadio.closest('.pill-radio-group');
            if (group) {
                group.querySelectorAll('.pill-radio-btn').forEach((btn) => {
                    const isActive = btn === pillRadio;
                    btn.classList.toggle('active', isActive);
                    const val = btn.getAttribute('data-val') || btn.innerText.replace('✓', '').trim();
                    btn.innerText = isActive ? `✓ ${val}` : val;
                });
            }
            return;
        }

        // Next / Publish button in Create Job Modal
        const nextCreateBtn = target.closest('#btn-job-next');
        if (nextCreateBtn) {
            stopEvent(e);
            const currentStep = getCurrentCreateStep();
            if (currentStep === 1) {
                const titleInput = document.getElementById('input-job-title');
                if (!titleInput || !titleInput.value.trim()) {
                    alert('Please enter a Job Title');
                    titleInput?.focus();
                    return;
                }
            }
            if (currentStep < 4) return setCreateJobStep(currentStep + 1);

            createJobRow('Active');
            hideModal('create-job-modal-backdrop');
            return;
        }

        // Save Draft button
        const draftBtn = target.closest('#btn-job-draft');
        if (draftBtn) {
            stopEvent(e);
            createJobRow('Draft');
            hideModal('create-job-modal-backdrop');
            return;
        }

        // Close Create Job Modal
        const closeCreateBtn = target.closest('#btn-close-job-modal, #btn-job-cancel, #btn-cancel-create-job');
        if (closeCreateBtn) return stopEvent(e), hideModal('create-job-modal-backdrop');

        // Job View Modal Subtabs
        const viewSubtab = target.closest('#job-view-modal-backdrop .job-view-subtab');
        if (viewSubtab) {
            stopEvent(e);
            return switchJobViewTab(viewSubtab.getAttribute('data-jobviewtab') || 'overview');
        }

        // Close Job View Modal
        const closeViewBtn = target.closest('#btn-close-job-view-modal, #btn-footer-close-job-modal, #btn-close-job-view-footer');
        if (closeViewBtn) return stopEvent(e), hideModal('job-view-modal-backdrop');

        // Sidebar Quick Action Buttons
        const importQuickAction = target.closest('#qa-item-import-jobs-sidebar, #qa-item-import-jobs');
        if (importQuickAction) return stopEvent(e), showModal('import-jobs-modal-backdrop');

        const templatesQuickAction = target.closest('#qa-item-job-templates-sidebar, #qa-item-job-templates');
        if (templatesQuickAction) return stopEvent(e), showModal('job-templates-modal-backdrop');

        const deptsQuickAction = target.closest('#qa-item-manage-depts-sidebar, #qa-item-manage-depts');
        if (deptsQuickAction) return stopEvent(e), showModal('manage-departments-modal-backdrop');

        const viewAllActivity = target.closest('.sidebar-view-all');
        if (viewAllActivity && target.closest('#tab-jobs')) {
            stopEvent(e);
            alert('Opening complete recent activity log.');
            return;
        }

        // Template Selection Button inside Template Modal
        const useTemplateBtn = target.closest('.btn-use-job-template');
        if (useTemplateBtn) {
            stopEvent(e);
            const titleInput = document.getElementById('input-job-title');
            const deptSelect = document.getElementById('select-job-department');
            if (titleInput) titleInput.value = useTemplateBtn.getAttribute('data-title') || 'New Job Opening';
            if (deptSelect) deptSelect.value = useTemplateBtn.getAttribute('data-dept') || 'Engineering';
            hideModal('job-templates-modal-backdrop');
            return openCreateJobModal(e);
        }

        // Manage Departments Add Button
        const addDeptBtn = target.closest('#btn-add-dept-trigger');
        if (addDeptBtn) {
            stopEvent(e);
            const input = document.getElementById('new-dept-input');
            const value = input?.value.trim();
            if (!value) return;

            const container = document.getElementById('depts-list-container');
            if (container) {
                const item = document.createElement('div');
                item.className = 'dept-item-card';
                item.innerHTML = `<span class="dept-item-title">${escapeHtml(value)}</span><span class="dept-item-count">0 Jobs</span>`;
                container.insertBefore(item, container.firstChild);
            }

            const deptSelect = document.getElementById('jobs-dept-filter');
            if (deptSelect) {
                const opt = document.createElement('option');
                opt.value = value;
                opt.textContent = value;
                deptSelect.appendChild(opt);
            }
            input.value = '';
            return;
        }

        // Close Quick Action Modals
        if (target.closest('#btn-close-import-jobs-modal, #btn-cancel-import-jobs')) return stopEvent(e), hideModal('import-jobs-modal-backdrop');
        if (target.closest('#btn-close-job-templates-modal, #btn-cancel-job-templates')) return stopEvent(e), hideModal('job-templates-modal-backdrop');
        if (target.closest('#btn-close-manage-depts-modal, #btn-cancel-manage-depts')) return stopEvent(e), hideModal('manage-departments-modal-backdrop');

        // Floating Dropdown Items
        const menuItem = target.closest('#jobs-floating-dropdown .jobs-dropdown-item');
        if (menuItem) {
            stopEvent(e);
            const action = menuItem.getAttribute('data-action');
            return handleJobsDropdownAction(action, e);
        }
    }, true);

    // Inputs & Filters Change Listeners
    document.addEventListener('input', (e) => {
        if (e.target?.id === 'jobs-search-input') filterJobsTable();
        if (e.target?.id === 'textarea-job-desc') {
            const count = e.target.value.length;
            setText('char-count-display', `${count}/5000`);
        }
    });

    document.addEventListener('change', (e) => {
        const target = e.target;
        if (!target) return;
        if (/^(jobs-dept-filter|jobs-location-filter|jobs-status-filter)$/.test(target.id)) {
            filterJobsTable();
        }
    });

    // Expose clean helper methods on window for any global calls
    window.openCreateJobModal = openCreateJobModal;
    window.handleJobViewClick = (btn, e) => openJobViewModal(btn, e);
    window.handleJobDotsClick = (btn, e) => openJobsDropdown(btn, e);
    window.handleJobsDropdownAction = handleJobsDropdownAction;

    // Initial calculation on load
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', updateJobsMetricsCounts);
    } else {
        updateJobsMetricsCounts();
    }
})();
