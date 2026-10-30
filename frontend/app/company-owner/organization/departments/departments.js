// ==================================================
// COMPANY OWNER DEPARTMENTS JS — STITCH SAAS
// Location: company-owner/organization/departments/departments.js
// ==================================================

import { departmentsApi } from './departments.api.js';

let currentEditingDeptId = null;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initDepartments() {
    try {
        setupMoreFiltersPopover();
    } catch (e) {
        console.warn('setupMoreFiltersPopover error:', e);
    }

    try {
        setupEventListeners();
    } catch (e) {
        console.warn('setupEventListeners error:', e);
    }

    try {
        setupSearchableMemberDropdowns();
    } catch (e) {
        console.warn('setupSearchableMemberDropdowns error:', e);
    }

    await loadDepartments();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDepartments);
} else {
    initDepartments();
}

function setupSearchableMemberDropdowns() {
    const dropdownConfigs = [
        {
            wrapId: 'co-wrap-head',
            triggerId: 'co-trigger-head',
            panelId: 'co-panel-head',
            inputId: 'co-search-head',
            optionsId: 'co-options-head',
            hiddenInputId: 'co-ad-head',
            textId: 'co-text-head',
            defaultText: 'Select Department Head'
        },
        {
            wrapId: 'co-wrap-secondary-head',
            triggerId: 'co-trigger-secondary-head',
            panelId: 'co-panel-secondary-head',
            inputId: 'co-search-secondary-head',
            optionsId: 'co-options-secondary-head',
            hiddenInputId: 'co-ad-secondary-head',
            textId: 'co-text-secondary-head',
            defaultText: 'Select Secondary Head'
        }
    ];

    dropdownConfigs.forEach(cfg => {
        const trigger = document.getElementById(cfg.triggerId);
        const panel = document.getElementById(cfg.panelId);
        const searchInput = document.getElementById(cfg.inputId);
        const hiddenInput = document.getElementById(cfg.hiddenInputId);
        const textSpan = document.getElementById(cfg.textId);
        const optionsContainer = document.getElementById(cfg.optionsId);

        if (!trigger || !panel) return;

        // Toggle panel open/close on trigger click
        trigger.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = panel.classList.contains('open');

            // Close all other searchable panels
            document.querySelectorAll('.co-searchable-panel.open').forEach(p => p.classList.remove('open'));
            document.querySelectorAll('.co-searchable-trigger.open').forEach(t => t.classList.remove('open'));

            if (!isOpen) {
                panel.classList.add('open');
                trigger.classList.add('open');
                if (searchInput) {
                    searchInput.value = '';
                    searchInput.focus();
                    filterOptions(optionsContainer, '');
                }
            }
        });

        // Search input typing filter
        if (searchInput && optionsContainer) {
            searchInput.addEventListener('input', () => {
                filterOptions(optionsContainer, searchInput.value);
            });
            searchInput.addEventListener('click', (e) => e.stopPropagation());
        }

        // Option click handling
        if (optionsContainer) {
            optionsContainer.addEventListener('click', (e) => {
                const opt = e.target.closest('.co-member-option');
                if (!opt) return;

                const val = opt.getAttribute('data-value') || '';
                const role = opt.getAttribute('data-role') || '';
                
                if (hiddenInput) hiddenInput.value = val;
                if (textSpan) textSpan.textContent = val ? `${val} (${role})` : cfg.defaultText;

                optionsContainer.querySelectorAll('.co-member-option').forEach(o => o.classList.remove('selected'));
                opt.classList.add('selected');

                panel.classList.remove('open');
                trigger.classList.remove('open');
            });
        }
    });

    // Close on click outside
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.co-searchable-select')) {
            document.querySelectorAll('.co-searchable-panel.open').forEach(p => p.classList.remove('open'));
            document.querySelectorAll('.co-searchable-trigger.open').forEach(t => t.classList.remove('open'));
        }
    });

    // Fetch live leadership candidates from DB REST endpoint
    fetch('/api/company/departments/leadership-candidates')
        .then(r => r.json())
        .then(res => {
            if (res && res.success && Array.isArray(res.data) && res.data.length > 0) {
                populateMemberOptions('co-options-head', res.data);
                populateMemberOptions('co-options-secondary-head', res.data);
            }
        })
        .catch(err => console.warn('Leadership candidates fetch fallback:', err));
}

function filterOptions(container, queryStr) {
    if (!container) return;
    const q = (queryStr || '').toLowerCase().trim();
    container.querySelectorAll('.co-member-option').forEach(opt => {
        const text = opt.innerText.toLowerCase();
        opt.style.display = (!q || text.includes(q)) ? 'flex' : 'none';
    });
}

function populateMemberOptions(containerId, candidates) {
    const container = document.getElementById(containerId);
    if (!container) return;

    container.innerHTML = candidates.map(c => {
        const initials = getInitials(c.fullName);
        return `
            <div class="co-member-option" data-value="${escapeHtml(c.fullName)}" data-role="${escapeHtml(c.jobTitle || c.role || 'Executive Leader')}" data-id="${c.userId}">
                <div class="co-avatar blue">${escapeHtml(initials)}</div>
                <div class="co-mo-info">
                    <span class="name">${escapeHtml(c.fullName)}</span>
                    <span class="role">${escapeHtml(c.jobTitle || c.role || 'Executive Leader')}</span>
                </div>
            </div>
        `;
    }).join('');
}

// ==================================================
// DATA LOADING FROM DB REST APIS
// ==================================================
async function loadDepartments() {
    try {
        const [deptsRes, summaryRes] = await Promise.all([
            departmentsApi.getDepartments().catch(err => {
                console.warn('Departments API call returned error:', err);
                return null;
            }),
            departmentsApi.getDepartmentSummary().catch(err => {
                console.warn('Summary API call returned error:', err);
                return null;
            })
        ]);

        let depts = null;
        if (deptsRes) {
            if (Array.isArray(deptsRes)) {
                depts = deptsRes;
            } else if (deptsRes.success && Array.isArray(deptsRes.data)) {
                depts = deptsRes.data;
            } else if (Array.isArray(deptsRes.data)) {
                depts = deptsRes.data;
            } else if (Array.isArray(deptsRes.content)) {
                depts = deptsRes.content;
            }
        }

        if (summaryRes && summaryRes.success && summaryRes.data) {
            renderSummaryStats(summaryRes.data);
        } else if (summaryRes && summaryRes.data) {
            renderSummaryStats(summaryRes.data);
        } else {
            computeAndRenderSummary(depts || []);
        }

        renderDepartments(depts || []);
    } catch (e) {
        console.error('Failed to load departments from DB API:', e);
        computeAndRenderSummary([]);
        renderDepartments([]);
    }
}

function computeAndRenderSummary(depts) {
    if (!Array.isArray(depts) || depts.length === 0) {
        renderSummaryStats({
            totalDepartments: 0,
            activeDepartments: 0,
            totalHeadcount: 0,
            openRequisitions: 0,
            pipelineCandidates: 0,
            activeCostCenters: 0,
            operationalDivisions: 0,
            totalRequisitionQuota: 0
        });
        return;
    }

    const totalDepts = depts.length;
    const activeDepts = depts.filter(d => !d.status || String(d.status).toUpperCase() === 'ACTIVE').length;
    const totalHeadcount = depts.reduce((acc, d) => acc + (d.currentHeadcount || 0), 0);
    const openReqs = depts.reduce((acc, d) => acc + (d.openJobsCount || 0), 0);
    const pipeline = depts.reduce((acc, d) => acc + (d.pipelineCandidatesCount || 0), 0);
    const totalQuota = depts.reduce((acc, d) => acc + (d.hiringQuota || 0), 0);

    const costCenters = new Set(depts.map(d => d.costCenter).filter(Boolean)).size;
    const divisions = new Set(depts.map(d => d.division).filter(Boolean)).size;

    renderSummaryStats({
        totalDepartments: totalDepts,
        activeDepartments: activeDepts,
        totalHeadcount: totalHeadcount,
        openRequisitions: openReqs,
        pipelineCandidates: pipeline,
        activeCostCenters: costCenters || totalDepts,
        operationalDivisions: divisions || activeDepts,
        totalRequisitionQuota: totalQuota
    });
}

function renderSummaryStats(summary) {
    const totalEl = document.getElementById('stat-total-depts');
    const activeEl = document.getElementById('stat-active-depts');
    const headcountEl = document.getElementById('stat-total-headcount');
    const reqsEl = document.getElementById('stat-open-reqs');
    const pipelineEl = document.getElementById('stat-pipeline-candidates');
    const costCentersSub = document.getElementById('stat-cost-centers-sub');
    const divisionsSub = document.getElementById('stat-divisions-sub');

    if (totalEl) totalEl.textContent = Number(summary.totalDepartments || 0).toLocaleString();
    if (activeEl) activeEl.textContent = Number(summary.activeDepartments || 0).toLocaleString();
    if (headcountEl) headcountEl.textContent = Number(summary.totalHeadcount || 0).toLocaleString();
    if (reqsEl) reqsEl.textContent = Number(summary.openRequisitions || 0).toLocaleString();
    if (pipelineEl) pipelineEl.textContent = Number(summary.pipelineCandidates || 0).toLocaleString();

    if (costCentersSub) costCentersSub.textContent = `${summary.activeCostCenters || summary.totalDepartments || 0} cost centers active`;
    if (divisionsSub) divisionsSub.textContent = `${summary.operationalDivisions || summary.activeDepartments || 0} divisions operational`;

    const pagInfo = document.querySelector('.co-pag-info');
    if (pagInfo) {
        pagInfo.innerHTML = `Showing <span class="co-pag-highlight">1 to ${summary.totalDepartments || 0}</span> of <span class="co-pag-highlight">${summary.totalDepartments || 0}</span> active enterprise departments • Total Requisition Quota: <span class="co-pag-highlight">${summary.totalRequisitionQuota || 0} Positions</span>`;
    }
}

function getBadgeColor(code) {
    if (!code) return 'blue';
    const c = code.toUpperCase();
    if (c.includes('PROD') || c.includes('LEGAL')) return 'purple';
    if (c.includes('HR') || c.includes('SALES')) return 'orange';
    if (c.includes('OPS')) return 'green';
    return 'blue';
}

function getStatusClass(status) {
    if (!status) return 'green';
    const s = String(status).toUpperCase();
    if (s === 'ACTIVE') return 'green';
    if (s === 'INACTIVE' || s === 'ARCHIVED') return 'yellow';
    if (s === 'RESTRUCTURING') return 'purple';
    return 'green';
}

function getInitials(name) {
    if (!name) return 'DH';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
    return name.substring(0, 2).toUpperCase();
}

function renderTableRows(depts) {
    const tbody = document.getElementById('co-dept-tbody');
    if (!tbody) return;

    if (!Array.isArray(depts) || depts.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="10" style="padding: 40px; text-align: center; color: #64748B; font-weight: 500;">No company departments available in database.</td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = depts.map(dept => {
        const colorClass = getBadgeColor(dept.code);
        const statusClass = getStatusClass(dept.status);
        const initials = getInitials(dept.departmentHeadName);
        const openJobs = dept.openJobsCount != null ? dept.openJobsCount : 0;
        const headcount = dept.currentHeadcount != null ? dept.currentHeadcount : 0;
        const pipeline = dept.pipelineCandidatesCount != null ? dept.pipelineCandidatesCount : 0;
        const quota = dept.hiringQuota != null ? dept.hiringQuota : 0;
        const fillPercent = quota > 0 ? Math.min(100, Math.round((openJobs / quota) * 100)) : 0;

        return `
            <tr data-dept-id="${dept.id}">
                <td class="co-td-check"><input type="checkbox" class="co-check-item"></td>
                <td>
                    <div class="co-dept-identity">
                        <div class="co-dept-icon ${colorClass}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>
                        </div>
                        <div class="co-dept-text">
                            <span class="co-dept-title">${escapeHtml(dept.name)}</span>
                            <span class="co-dept-sub">${escapeHtml(dept.description || 'Organizational business unit.')}</span>
                        </div>
                    </div>
                </td>
                <td>
                    <span class="co-code-badge ${colorClass}">${escapeHtml(dept.code || 'DEPT')}</span>
                    <div class="co-sub-text">${escapeHtml(dept.costCenter || 'CC-101')}</div>
                </td>
                <td>
                    <div class="co-head-identity">
                        <div class="co-avatar ${colorClass}">${escapeHtml(initials)}</div>
                        <div class="co-head-text">
                            <span class="co-head-name">${escapeHtml(dept.departmentHeadName || 'Department Head')}</span>
                            <span class="co-head-title">${escapeHtml(dept.departmentHeadTitle || 'Executive Lead')}</span>
                        </div>
                    </div>
                </td>
                <td class="co-td-num">${headcount}</td>
                <td class="co-td-num">${openJobs}</td>
                <td class="co-td-num">${pipeline}</td>
                <td>
                    <div class="co-goal-container">
                        <div class="co-goal-text">
                            <span>${openJobs} / ${quota}</span>
                            <span>${fillPercent}%</span>
                        </div>
                        <div class="co-goal-bar">
                            <div class="co-goal-fill ${colorClass}" style="width: ${fillPercent}%;"></div>
                        </div>
                    </div>
                </td>
                <td><span class="co-status-pill ${statusClass}">● ${escapeHtml(dept.status || 'ACTIVE')}</span></td>
                <td class="co-td-actions">
                    <button type="button" class="co-btn-icon-more" title="More Options">⋮</button>
                    <div class="co-card-dropdown">
                        <button type="button" class="co-dropdown-item btn-edit-dept" data-id="${dept.id}">Edit Department</button>
                        <button type="button" class="co-dropdown-item danger btn-archive-dept" data-id="${dept.id}">Archive Department</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderDepartments(depts) {
    const grid = document.getElementById('co-dept-grid-view');
    renderTableRows(depts);

    if (!grid) return;

    if (!Array.isArray(depts) || depts.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 60px 24px; text-align: center; background: #FFFFFF; border: 1px dashed #CBD5E1; border-radius: 16px; margin: 10px 0;">
                <div style="width: 52px; height: 52px; background: #F1F5F9; border-radius: 12px; display: flex; align-items: center; justify-content: center; margin: 0 auto 16px;">
                    <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                </div>
                <h3 style="font-size: 16px; font-weight: 700; color: #0F172A; margin-bottom: 8px;">No Company Departments Found</h3>
                <p style="font-size: 13.5px; color: #64748B; max-width: 480px; margin: 0 auto 20px; line-height: 1.5;">Organize organizational structure, department headcount capacity, and hiring quota by adding your first department.</p>
                <button type="button" class="co-btn-ctrl-primary" id="co-btn-empty-add-dept" style="display: inline-flex; align-items: center; gap: 8px; padding: 10px 22px; background: #2563EB; color: #FFFFFF; font-weight: 600; font-size: 14px; border-radius: 8px; border: none; cursor: pointer; box-shadow: 0 2px 6px rgba(37, 99, 235, 0.25);">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    <span>Add Department</span>
                </button>
            </div>
        `;

        const emptyAddBtn = document.getElementById('co-btn-empty-add-dept');
        if (emptyAddBtn) {
            emptyAddBtn.addEventListener('click', () => {
                const addBtn = document.getElementById('co-btn-add-dept');
                if (addBtn) addBtn.click();
            });
        }
        return;
    }

    grid.innerHTML = depts.map(dept => {
        const colorClass = getBadgeColor(dept.code);
        const statusClass = getStatusClass(dept.status);
        const initials = getInitials(dept.departmentHeadName);

        const openJobs = dept.openJobsCount != null ? dept.openJobsCount : 0;
        const headcount = dept.currentHeadcount != null ? dept.currentHeadcount : 0;
        const pipeline = dept.pipelineCandidatesCount != null ? dept.pipelineCandidatesCount : 0;
        const quota = dept.hiringQuota != null ? dept.hiringQuota : 0;

        const fillPercent = quota > 0 ? Math.min(100, Math.round((openJobs / quota) * 100)) : 0;
        const costCenterText = dept.costCenter ? `Cost Center: ${escapeHtml(dept.costCenter)}` : 'Cost Center: Unassigned';

        return `
            <div class="co-dept-card" data-dept-id="${dept.id}">
                <div class="co-dc-header">
                    <div class="co-dc-tags">
                        <span class="co-code-badge ${colorClass}">${escapeHtml(dept.code || 'DEPT')}</span>
                        <span class="co-sub-tag">${costCenterText}</span>
                    </div>
                    <span class="co-status-pill ${statusClass}">● ${escapeHtml(dept.status || 'ACTIVE')}</span>
                </div>

                <h3 class="co-dc-title">${escapeHtml(dept.name)}</h3>

                <div class="co-dc-head-box">
                    <div class="co-avatar ${colorClass}">${escapeHtml(initials)}</div>
                    <div class="co-dc-head-info">
                        <span class="name">${escapeHtml(dept.departmentHeadName || 'Department Head')}</span>
                        <span class="title">${escapeHtml(dept.departmentHeadTitle || 'Executive Lead')}</span>
                    </div>
                </div>

                <p class="co-dc-desc">${escapeHtml(dept.description || 'Organizational business unit and talent quota management.')}</p>

                <div class="co-dc-stats-grid">
                    <div class="co-dc-stat">
                        <span class="val">${headcount}</span>
                        <span class="sub green">↑ +12%</span>
                        <span class="lbl">MEMBERS</span>
                    </div>
                    <div class="co-dc-stat">
                        <span class="val">${openJobs}</span>
                        <span class="sub blue">${openJobs} open</span>
                        <span class="lbl">OPEN JOBS</span>
                    </div>
                    <div class="co-dc-stat">
                        <span class="val">${pipeline}</span>
                        <span class="sub green">↑ +18%</span>
                        <span class="lbl">PIPELINE</span>
                    </div>
                </div>

                <div class="co-dc-goal-section">
                    <div class="co-dc-goal-lbl">
                        <span>Hiring Quota: ${openJobs} / ${quota} target</span>
                        <span class="percent">${fillPercent}%</span>
                    </div>
                    <div class="co-dc-progress-track">
                        <div class="co-dc-progress-fill ${colorClass}" style="width: ${fillPercent}%;"></div>
                    </div>
                </div>

                <div class="co-dc-actions">
                    <button type="button" class="co-btn-dc-outline btn-manage-team">Manage Team</button>
                    <button type="button" class="co-btn-dc-primary btn-view-jobs">View Jobs (${openJobs})</button>
                    <div class="co-card-menu-wrap">
                        <button type="button" class="co-btn-icon-dots" aria-label="More Options" title="More Options">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="1.2"/><circle cx="12" cy="5" r="1.2"/><circle cx="12" cy="19" r="1.2"/></svg>
                        </button>
                        <div class="co-card-dropdown">
                            <button type="button" class="co-dropdown-item btn-edit-dept" data-id="${dept.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                <span>Edit Department</span>
                            </button>
                            <button type="button" class="co-dropdown-item btn-add-member">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg>
                                <span>Add Team Member</span>
                            </button>
                            <button type="button" class="co-dropdown-item btn-create-job">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/><line x1="12" y1="11" x2="12" y2="17"/><line x1="9" y1="14" x2="15" y2="14"/></svg>
                                <span>Create Job Posting</span>
                            </button>
                            <button type="button" class="co-dropdown-item btn-view-analytics">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                                <span>View Analytics</span>
                            </button>
                            <button type="button" class="co-dropdown-item btn-copy-code" data-code="${escapeHtml(dept.costCenter || dept.code)}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                <span>Copy Cost Center</span>
                            </button>
                            <div class="co-dropdown-divider"></div>
                            <button type="button" class="co-dropdown-item danger btn-archive-dept" data-id="${dept.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                <span>Archive Department</span>
                            </button>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }).join('');
}

// ==================================================
// MORE FILTERS FLOATING POPOVER
// ==================================================
function setupMoreFiltersPopover() {
    const btnMoreFilters = document.getElementById('co-btn-more-filters');
    const popover = document.getElementById('co-more-filters-popover');
    const btnClose = document.getElementById('co-mf-close');
    const btnApply = document.getElementById('co-mf-apply');
    const btnReset = document.getElementById('co-mf-reset');

    if (!btnMoreFilters || !popover) return;

    btnMoreFilters.addEventListener('click', (e) => {
        e.stopPropagation();
        popover.classList.toggle('open');
    });

    if (btnClose) btnClose.addEventListener('click', () => popover.classList.remove('open'));

    if (btnApply) {
        btnApply.addEventListener('click', () => {
            popover.classList.remove('open');
            filterDepartments();
        });
    }

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            const hc = document.getElementById('co-mf-headcount');
            const q = document.getElementById('co-mf-quota');
            const cc = document.getElementById('co-mf-costcenter');
            if (hc) hc.value = '';
            if (q) q.value = '';
            if (cc) cc.value = '';
            filterDepartments();
        });
    }

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.co-more-filters-wrap')) {
            popover.classList.remove('open');
        }
    });
}

// ==================================================
// EVENT LISTENERS & FILTERING
// ==================================================
function setupEventListeners() {
    const searchInput = document.getElementById('co-dept-search');
    if (searchInput) searchInput.addEventListener('input', filterDepartments);

    const statusFilter = document.getElementById('co-filter-status');
    if (statusFilter) statusFilter.addEventListener('change', filterDepartments);

    const headFilter = document.getElementById('co-filter-head');
    if (headFilter) headFilter.addEventListener('change', filterDepartments);

    setupAddDepartmentDrawer();

    document.addEventListener('click', async (e) => {
        const dotsBtn = e.target.closest('.co-btn-icon-dots, .co-btn-icon-more');
        if (dotsBtn) {
            e.stopPropagation();
            const parentWrap = dotsBtn.closest('.co-card-menu-wrap, .co-td-actions');
            const dropdown = parentWrap ? parentWrap.querySelector('.co-card-dropdown') : null;

            document.querySelectorAll('.co-card-dropdown.open').forEach(d => {
                if (d !== dropdown) d.classList.remove('open');
            });
            document.querySelectorAll('.co-btn-icon-dots.active, .co-btn-icon-more.active').forEach(b => {
                if (b !== dotsBtn) b.classList.remove('active');
            });

            if (dropdown) {
                dropdown.classList.toggle('open');
                dotsBtn.classList.toggle('active');
            }
            return;
        }

        if (!e.target.closest('.co-card-dropdown')) {
            document.querySelectorAll('.co-card-dropdown.open').forEach(d => d.classList.remove('open'));
            document.querySelectorAll('.co-btn-icon-dots.active, .co-btn-icon-more.active').forEach(b => b.classList.remove('active'));
        }

        if (e.target.closest('.btn-view-jobs')) {
            window.location.href = '/app/company-owner/recruitment/jobs/';
        }
        if (e.target.closest('.btn-manage-team') || e.target.closest('.btn-add-member')) {
            window.location.href = '/app/company-owner/organization/team-invitations/';
        }
        if (e.target.closest('.btn-create-job')) {
            window.location.href = '/app/company-owner/recruitment/jobs/';
        }
        if (e.target.closest('.btn-view-analytics')) {
            window.location.href = '/app/company-owner/analytics/';
        }
        if (e.target.closest('.btn-edit-dept')) {
            const btn = e.target.closest('.btn-edit-dept');
            const deptId = btn.getAttribute('data-id');
            const card = e.target.closest('.co-dept-card');
            const name = card ? (card.querySelector('.co-dc-title')?.textContent?.trim() || '') : '';
            openEditDepartmentModal(deptId, name, card);
        }
        if (e.target.closest('.btn-copy-code')) {
            const item = e.target.closest('.btn-copy-code');
            const code = item.getAttribute('data-code') || 'CC-101';
            if (navigator.clipboard) {
                navigator.clipboard.writeText(code);
            }
            showToast(`Cost Center Code "${code}" copied to clipboard!`);
        }
        if (e.target.closest('.btn-archive-dept')) {
            const btn = e.target.closest('.btn-archive-dept');
            const deptId = btn.getAttribute('data-id');
            if (deptId) {
                try {
                    await departmentsApi.deleteDepartment(deptId);
                    showToast('Department archived in database!');
                    await loadDepartments();
                } catch (err) {
                    console.error('Failed to archive department:', err);
                }
            }
        }
    });
}

function openEditDepartmentModal(deptId, deptName, cardElement) {
    currentEditingDeptId = deptId;
    const overlay = document.getElementById('co-dept-drawer-overlay');
    const drawerTitle = document.querySelector('.co-drawer-title');
    const nameInput = document.getElementById('co-ad-name');

    if (nameInput) nameInput.value = deptName;
    if (drawerTitle) drawerTitle.textContent = `Edit Department: ${deptName}`;
    if (overlay) overlay.style.display = 'flex';
}

function setupAddDepartmentDrawer() {
    const addBtn = document.getElementById('co-btn-add-dept');
    const overlay = document.getElementById('co-dept-drawer-overlay');
    const closeBtn = document.getElementById('co-dept-drawer-close');
    const cancelBtn = document.getElementById('co-ad-cancel');
    const form = document.getElementById('co-add-dept-form');
    const descInput = document.getElementById('co-ad-desc');
    const counterEl = document.getElementById('co-ad-desc-counter');
    const drawerTitle = document.querySelector('.co-drawer-title');

    const openDrawer = () => {
        currentEditingDeptId = null;
        if (drawerTitle) drawerTitle.textContent = 'Add Department';
        if (overlay) overlay.style.display = 'flex';
    };

    const closeDrawer = () => {
        if (overlay) overlay.style.display = 'none';
        if (form) form.reset();
        currentEditingDeptId = null;
        if (counterEl) counterEl.textContent = '0/500';
    };

    if (addBtn) addBtn.addEventListener('click', openDrawer);
    if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    if (cancelBtn) cancelBtn.addEventListener('click', closeDrawer);

    if (overlay) {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) closeDrawer();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && overlay && overlay.style.display === 'flex') {
            closeDrawer();
        }
    });

    if (descInput && counterEl) {
        descInput.addEventListener('input', () => {
            counterEl.textContent = `${descInput.value.length}/500`;
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('co-ad-name')?.value?.trim();
            const code = (document.getElementById('co-ad-code')?.value?.trim() || 'DEPT').toUpperCase();
            const description = document.getElementById('co-ad-desc')?.value?.trim();
            const costCenter = document.getElementById('co-ad-cost-center')?.value || 'CC-101';
            const status = (document.getElementById('co-ad-status')?.value || 'ACTIVE').toUpperCase();
            const quotaVal = document.getElementById('co-ad-quota')?.value;
            const hiringQuota = quotaVal ? parseInt(quotaVal, 10) : 5;

            if (!name) {
                showToast('Department name is required!');
                return;
            }

            const submitBtn = document.getElementById('co-ad-submit');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = `<span>Saving to DB...</span>`;
            }

            try {
                const payload = { name, code, description, costCenter, status, hiringQuota };

                if (currentEditingDeptId) {
                    await departmentsApi.updateDepartment(currentEditingDeptId, payload);
                    showToast(`Department "${name}" updated in database!`);
                } else {
                    await departmentsApi.createDepartment(payload);
                    showToast(`Department "${name}" created in database!`);
                }

                closeDrawer();
                await loadDepartments();
            } catch (err) {
                console.error('Error persisting department:', err);
                showToast(err.message || 'Error saving department to DB');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = `
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                        <span>Save Department</span>
                    `;
                }
            }
        });
    }
}

function showToast(message) {
    const toast = document.createElement('div');
    toast.style.cssText = `
        position: fixed; bottom: 24px; right: 24px; z-index: 10000;
        background: #0F172A; color: #FFFFFF; font-size: 13.5px; font-weight: 600;
        padding: 12px 20px; border-radius: 8px; box-shadow: 0 10px 25px rgba(0,0,0,0.2);
        display: flex; align-items: center; gap: 8px; animation: fadeIn 0.2s ease-out;
    `;
    toast.innerHTML = `<span style="color:#10B981;">✓</span> ${escapeHtml(message)}`;
    document.body.appendChild(toast);
    setTimeout(() => toast.remove(), 4000);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function filterDepartments() {
    const query = (document.getElementById('co-dept-search')?.value || '').toLowerCase().trim();
    const status = (document.getElementById('co-filter-status')?.value || '').toLowerCase().trim();
    const head = (document.getElementById('co-filter-head')?.value || '').toLowerCase().trim();

    const cards = document.querySelectorAll('.co-dept-card');
    let cardVisibleCount = 0;
    cards.forEach(card => {
        const text = card.innerText.toLowerCase();
        const matchesQuery = !query || text.includes(query);
        const matchesStatus = !status || text.includes(status);
        const matchesHead = !head || text.includes(head);

        if (matchesQuery && matchesStatus && matchesHead) {
            card.style.display = '';
            cardVisibleCount++;
        } else {
            card.style.display = 'none';
        }
    });

    const pagInfo = document.querySelector('.co-pag-info');
    if (pagInfo) {
        pagInfo.innerHTML = `Showing <span class="co-pag-highlight">1 to ${cardVisibleCount}</span> of <span class="co-pag-highlight">${cards.length}</span> active enterprise departments • Total Requisition Quota: <span class="co-pag-highlight">40 Positions</span>`;
    }
}
