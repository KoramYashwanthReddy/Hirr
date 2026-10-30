import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { applicationsApi } from './applications.api.js';

let currentCriteria = {
    search: '',
    status: '',
    unassignedOnly: false,
    sortBy: 'createdAt',
    sortDirection: 'desc',
    page: 0,
    size: 20
};

let pageData = {
    items: [],
    pageMeta: { page: 0, size: 20, totalElements: 0, totalPages: 1 }
};

let selectedAppIds = new Set();
let searchDebounceTimeout = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.get('status')) {
        currentCriteria.status = urlParams.get('status');
    }
    if (urlParams.get('search')) {
        currentCriteria.search = urlParams.get('search');
        const input = document.getElementById('apps-search-input');
        if (input) input.value = currentCriteria.search;
    }

    setupEventListeners();
    await Promise.all([
        loadMetrics(),
        loadApplications()
    ]);
});

async function loadMetrics() {
    try {
        const metrics = await applicationsApi.getMetrics();
        if (!metrics) return;

        document.getElementById('metric-total').textContent = metrics.totalApplications || 0;
        document.getElementById('metric-active-sub').textContent = `Active: ${metrics.activeApplications || 0}`;
        document.getElementById('metric-review').textContent = metrics.awaitingReviewCount || 0;
        document.getElementById('metric-interviews').textContent = metrics.interviewStageCount || 0;
        document.getElementById('metric-offers').textContent = (metrics.offerStageCount || 0) + (metrics.hiredCount || 0);
        document.getElementById('metric-hired-sub').textContent = `Hired: ${metrics.hiredCount || 0}`;
        document.getElementById('metric-overdue').textContent = metrics.overdueCount || 0;
    } catch (e) {
        console.warn('Metrics display fallback:', e);
    }
}

async function loadApplications() {
    const tbody = document.getElementById('apps-table-body');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#64748B;">Loading applications...</td></tr>`;
    }

    try {
        const params = {
            page: currentCriteria.page,
            size: currentCriteria.size,
            sort: `${currentCriteria.sortBy},${currentCriteria.sortDirection}`
        };
        if (currentCriteria.search) params.search = currentCriteria.search;
        if (currentCriteria.status) params.status = currentCriteria.status;
        if (currentCriteria.unassignedOnly) params.unassignedOnly = true;

        pageData = await applicationsApi.getApplications(params);
        selectedAppIds.clear();
        updateBulkBar();
        renderApplications();
        renderPagination();
    } catch (err) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#EF4444;">Failed to load applications: ${err.message || 'Error'}</td></tr>`;
        }
    }
}

function renderApplications() {
    const tbody = document.getElementById('apps-table-body');
    if (!tbody) return;

    if (!pageData.items || !pageData.items.length) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:36px; color:#64748B;">No applications found matching the selected criteria.</td></tr>`;
        return;
    }

    const selectAllCheckbox = document.getElementById('ats-select-all');
    if (selectAllCheckbox) selectAllCheckbox.checked = false;

    tbody.innerHTML = pageData.items.map(a => {
        const statusClass = `ats-status-${(a.status || 'APPLIED').toLowerCase()}`;
        const isChecked = selectedAppIds.has(a.id);

        return `
            <tr data-id="${a.id}">
                <td style="text-align:center;">
                    <input type="checkbox" class="ats-row-checkbox" data-id="${a.id}" ${isChecked ? 'checked' : ''}>
                </td>
                <td>
                    <a href="/app/recruiter/application-details/application-details.html?id=${a.id}" style="font-weight:700; color:#0F172A; text-decoration:none;">
                        ${escapeHtml(a.candidate)}
                    </a>
                    <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(a.candidateEmail || ('HIR-' + a.id))}</div>
                </td>
                <td>
                    <div style="font-weight:600; color:#1E293B;">${escapeHtml(a.job)}</div>
                    <div style="font-size:0.72rem; color:#94A3B8;">${a.jobId ? 'Job #' + a.jobId : ''}</div>
                </td>
                <td style="color:#64748B; font-size:0.82rem;">${a.applied}</td>
                <td>
                    <span class="ats-status-badge ${statusClass}">
                        ${a.status}
                    </span>
                </td>
                <td>
                    <div style="display:flex; align-items:center; gap:6px;">
                        <span style="font-size:0.8rem; color:#334155;">${escapeHtml(a.recruiter)}</span>
                        ${!a.assignedRecruiterId ? `
                            <button class="rc-btn-sm rc-btn-secondary btn-quick-assign" data-id="${a.id}" data-name="${escapeHtml(a.candidate)}" style="padding:1px 5px; font-size:0.68rem;">Assign</button>
                        ` : ''}
                    </div>
                </td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px;">
                        <a href="/app/recruiter/application-details/application-details.html?id=${a.id}" class="rc-btn-sm rc-btn-secondary" style="text-decoration:none;">View</a>
                        <button class="rc-btn-sm rc-btn-primary btn-single-move" data-id="${a.id}" data-name="${escapeHtml(a.candidate)}" data-version="${a.version}">Move</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row checkbox event listeners
    document.querySelectorAll('.ats-row-checkbox').forEach(cb => {
        cb.addEventListener('change', (e) => {
            const id = e.target.getAttribute('data-id');
            if (e.target.checked) {
                selectedAppIds.add(id);
            } else {
                selectedAppIds.delete(id);
            }
            updateBulkBar();
        });
    });

    // Attach Single Assign listeners
    document.querySelectorAll('.btn-quick-assign').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-id');
            const name = btn.getAttribute('data-name');
            openSingleAssignModal(id, name);
        });
    });

    // Attach Single Move listeners
    document.querySelectorAll('.btn-single-move').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-id');
            const name = btn.getAttribute('data-name');
            const version = btn.getAttribute('data-version') || '';
            openSingleMoveModal(id, name, version);
        });
    });
}

function renderPagination() {
    const info = document.getElementById('ats-pagination-info');
    const indicator = document.getElementById('ats-page-indicator');
    const prevBtn = document.getElementById('btn-prev-page');
    const nextBtn = document.getElementById('btn-next-page');

    const total = pageData.pageMeta.totalElements || 0;
    const page = pageData.pageMeta.page || 0;
    const totalPages = Math.max(pageData.pageMeta.totalPages || 1, 1);

    if (info) {
        const start = total === 0 ? 0 : page * currentCriteria.size + 1;
        const end = Math.min((page + 1) * currentCriteria.size, total);
        info.textContent = `Showing ${start}-${end} of ${total} applications`;
    }

    if (indicator) {
        indicator.textContent = `Page ${page + 1} of ${totalPages}`;
    }

    if (prevBtn) prevBtn.disabled = page <= 0;
    if (nextBtn) nextBtn.disabled = page >= totalPages - 1;
}

function updateBulkBar() {
    const bar = document.getElementById('ats-bulk-bar');
    const countElem = document.getElementById('ats-bulk-count');
    if (!bar) return;

    if (selectedAppIds.size > 0) {
        bar.style.display = 'flex';
        countElem.textContent = `${selectedAppIds.size} application${selectedAppIds.size > 1 ? 's' : ''} selected`;
    } else {
        bar.style.display = 'none';
    }
}

function openSingleAssignModal(id, name) {
    document.getElementById('single-assign-app-id').value = id;
    document.getElementById('single-assign-desc').textContent = `Assign ${name} (Application #${id}) to an authorized team member.`;
    document.getElementById('modal-single-assign').style.display = 'flex';
}

function openSingleMoveModal(id, name, version) {
    document.getElementById('single-move-app-id').value = id;
    document.getElementById('single-move-version').value = version;
    document.getElementById('single-move-desc').textContent = `Transition ${name} (Application #${id}) through the recruitment pipeline.`;
    document.getElementById('modal-single-move').style.display = 'flex';
}

function setupEventListeners() {
    // Select all checkbox
    document.getElementById('ats-select-all')?.addEventListener('change', (e) => {
        const isChecked = e.target.checked;
        document.querySelectorAll('.ats-row-checkbox').forEach(cb => {
            cb.checked = isChecked;
            const id = cb.getAttribute('data-id');
            if (isChecked) selectedAppIds.add(id);
            else selectedAppIds.delete(id);
        });
        updateBulkBar();
    });

    // Clear bulk selection
    document.getElementById('btn-bulk-clear')?.addEventListener('click', () => {
        selectedAppIds.clear();
        document.querySelectorAll('.ats-row-checkbox').forEach(cb => { cb.checked = false; });
        const selectAll = document.getElementById('ats-select-all');
        if (selectAll) selectAll.checked = false;
        updateBulkBar();
    });

    // Status filter tabs
    document.querySelectorAll('#ats-status-tabs .rc-tab').forEach(tab => {
        tab.addEventListener('click', async (e) => {
            document.querySelectorAll('#ats-status-tabs .rc-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentCriteria.status = tab.getAttribute('data-status') || '';
            currentCriteria.page = 0;
            await loadApplications();
        });
    });

    // Search input debounced
    document.getElementById('apps-search-input')?.addEventListener('input', (e) => {
        clearTimeout(searchDebounceTimeout);
        searchDebounceTimeout = setTimeout(async () => {
            currentCriteria.search = e.target.value.trim();
            currentCriteria.page = 0;
            await loadApplications();
        }, 300);
    });

    // Assignment filter
    document.getElementById('apps-assignment-filter')?.addEventListener('change', async (e) => {
        currentCriteria.unassignedOnly = e.target.value === 'unassigned';
        currentCriteria.page = 0;
        await loadApplications();
    });

    // Sort filter
    document.getElementById('apps-sort-filter')?.addEventListener('change', async (e) => {
        const parts = e.target.value.split(',');
        currentCriteria.sortBy = parts[0];
        currentCriteria.sortDirection = parts[1] || 'desc';
        currentCriteria.page = 0;
        await loadApplications();
    });

    // Reset button
    document.getElementById('btn-apps-reset')?.addEventListener('click', async () => {
        currentCriteria = {
            search: '',
            status: '',
            unassignedOnly: false,
            sortBy: 'createdAt',
            sortDirection: 'desc',
            page: 0,
            size: 20
        };
        const searchInput = document.getElementById('apps-search-input');
        if (searchInput) searchInput.value = '';
        const assignFilter = document.getElementById('apps-assignment-filter');
        if (assignFilter) assignFilter.value = '';
        const sortFilter = document.getElementById('apps-sort-filter');
        if (sortFilter) sortFilter.value = 'createdAt,desc';

        document.querySelectorAll('#ats-status-tabs .rc-tab').forEach(t => t.classList.remove('active'));
        document.querySelector('#ats-status-tabs .rc-tab[data-status=""]')?.classList.add('active');

        await Promise.all([loadMetrics(), loadApplications()]);
    });

    // Pagination buttons
    document.getElementById('btn-prev-page')?.addEventListener('click', async () => {
        if (currentCriteria.page > 0) {
            currentCriteria.page--;
            await loadApplications();
        }
    });

    document.getElementById('btn-next-page')?.addEventListener('click', async () => {
        if (currentCriteria.page < (pageData.pageMeta.totalPages - 1)) {
            currentCriteria.page++;
            await loadApplications();
        }
    });

    // Modal close buttons
    document.getElementById('btn-close-bulk-status')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-status').style.display = 'none';
    });
    document.getElementById('btn-cancel-bulk-status')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-status').style.display = 'none';
    });
    document.getElementById('btn-close-bulk-assign')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-assign').style.display = 'none';
    });
    document.getElementById('btn-cancel-bulk-assign')?.addEventListener('click', () => {
        document.getElementById('modal-bulk-assign').style.display = 'none';
    });
    document.getElementById('btn-close-single-assign')?.addEventListener('click', () => {
        document.getElementById('modal-single-assign').style.display = 'none';
    });
    document.getElementById('btn-cancel-single-assign')?.addEventListener('click', () => {
        document.getElementById('modal-single-assign').style.display = 'none';
    });
    document.getElementById('btn-close-single-move')?.addEventListener('click', () => {
        document.getElementById('modal-single-move').style.display = 'none';
    });
    document.getElementById('btn-cancel-single-move')?.addEventListener('click', () => {
        document.getElementById('modal-single-move').style.display = 'none';
    });

    // Trigger Bulk Status Modal
    document.getElementById('btn-bulk-advance')?.addEventListener('click', () => {
        if (selectedAppIds.size === 0) return;
        document.getElementById('bulk-status-desc').textContent =
            `Move ${selectedAppIds.size} selected application${selectedAppIds.size > 1 ? 's' : ''} to a new recruitment stage.`;
        document.getElementById('modal-bulk-status').style.display = 'flex';
    });

    // Trigger Bulk Reject Modal
    document.getElementById('btn-bulk-reject')?.addEventListener('click', () => {
        if (selectedAppIds.size === 0) return;
        document.getElementById('bulk-target-status').value = 'REJECTED';
        document.getElementById('bulk-status-desc').textContent =
            `Reject ${selectedAppIds.size} selected application${selectedAppIds.size > 1 ? 's' : ''}. Rejection reason is required.`;
        document.getElementById('modal-bulk-status').style.display = 'flex';
    });

    // Trigger Bulk Assign Modal
    document.getElementById('btn-bulk-assign')?.addEventListener('click', () => {
        if (selectedAppIds.size === 0) return;
        document.getElementById('bulk-assign-desc').textContent =
            `Assign ${selectedAppIds.size} selected application${selectedAppIds.size > 1 ? 's' : ''} to a team member.`;
        document.getElementById('modal-bulk-assign').style.display = 'flex';
    });

    // Bulk Status Submit
    document.getElementById('form-bulk-status')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const targetStatus = document.getElementById('bulk-target-status').value;
        const reason = document.getElementById('bulk-status-reason').value;
        const notes = document.getElementById('bulk-status-notes').value;

        try {
            const appIds = Array.from(selectedAppIds).map(Number);
            const res = await applicationsApi.bulkUpdateStatus(appIds, targetStatus, reason, notes);
            const payload = res.data || res;
            alert(`Bulk Transition Result:\nSuccess: ${payload.successCount}\nFailed: ${payload.failureCount}`);
            document.getElementById('modal-bulk-status').style.display = 'none';
            await Promise.all([loadMetrics(), loadApplications()]);
        } catch (err) {
            alert('Failed to execute bulk transition: ' + (err.message || 'Error'));
        }
    });

    // Bulk Assign Submit
    document.getElementById('form-bulk-assign')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const recruiterId = Number(document.getElementById('bulk-recruiter-id').value);
        const notes = document.getElementById('bulk-assign-notes').value;

        try {
            const appIds = Array.from(selectedAppIds).map(Number);
            const res = await applicationsApi.bulkAssign(appIds, recruiterId, notes);
            const payload = res.data || res;
            alert(`Bulk Assignment Result:\nSuccess: ${payload.successCount}\nFailed: ${payload.failureCount}`);
            document.getElementById('modal-bulk-assign').style.display = 'none';
            await Promise.all([loadMetrics(), loadApplications()]);
        } catch (err) {
            alert('Failed to execute bulk assignment: ' + (err.message || 'Error'));
        }
    });

    // Single Assign Submit
    document.getElementById('form-single-assign')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appId = document.getElementById('single-assign-app-id').value;
        const recruiterId = Number(document.getElementById('single-recruiter-id').value);
        const notes = document.getElementById('single-assign-notes').value;

        try {
            await applicationsApi.assignRecruiter(appId, recruiterId, notes);
            document.getElementById('modal-single-assign').style.display = 'none';
            await Promise.all([loadMetrics(), loadApplications()]);
        } catch (err) {
            alert('Failed to assign recruiter: ' + (err.message || 'Error'));
        }
    });

    // Single Move Submit
    document.getElementById('form-single-move')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appId = document.getElementById('single-move-app-id').value;
        const version = document.getElementById('single-move-version').value;
        const targetStatus = document.getElementById('single-move-target-status').value;
        const reason = document.getElementById('single-move-reason').value;
        const notes = document.getElementById('single-move-notes').value;

        try {
            await applicationsApi.updateStatus(appId, targetStatus, reason, notes, version ? Number(version) : null);
            document.getElementById('modal-single-move').style.display = 'none';
            await Promise.all([loadMetrics(), loadApplications()]);
        } catch (err) {
            if (err.status === 409 || (err.message && err.message.toLowerCase().includes('concurrent'))) {
                alert('Conflict detected: This application has been modified by another user. The workspace will now refresh.');
                document.getElementById('modal-single-move').style.display = 'none';
                await loadApplications();
            } else {
                alert('Failed to move stage: ' + (err.message || 'Error'));
            }
        }
    });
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
