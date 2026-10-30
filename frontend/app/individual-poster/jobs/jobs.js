/**
 * Individual Poster Job Management Controller
 * Module 34 — Complete Role-Based UI Integration
 */

import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { individualPosterApi } from '../api.js';
import { JobFormEngine } from '/js/components/job-form/job-form.js';

let jobFormEngine = null;
let currentTab = 'ALL';
let currentPage = 0;
let totalPages = 1;
let currentSearch = '';
let currentSort = 'newest';
let allJobsCache = [];
let searchDebounce = null;
let activeJobIdForAction = null;
let lastActiveElement = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar('My Job Posts');

    await initJobForm();
    await loadJobs();
    await loadTabBadges();

    setupTabs();
    setupSearchAndSort();
    setupModals();
    setupMainButtons();

    // Check query params for instant action
    const params = new URLSearchParams(window.location.search);
    if (params.get('action') === 'create' && jobFormEngine) {
        jobFormEngine.open();
    }
});

async function initJobForm() {
    try {
        jobFormEngine = new JobFormEngine({
            companyId: null,
            containerId: 'jf-modal-mount',
            onPublishSuccess: async () => {
                await Promise.all([loadJobs(), loadTabBadges()]);
            },
            onDraftSaved: async () => {
                await Promise.all([loadJobs(), loadTabBadges()]);
            }
        });
        await jobFormEngine.init();
    } catch (err) {
        console.warn('Could not initialize JobFormEngine:', err);
    }
}

async function loadJobs() {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="5" class="ip-empty-state">
                <div class="ip-empty-desc">Loading job requisitions...</div>
            </td>
        </tr>
    `;

    try {
        const res = await individualPosterApi.getMyJobs(currentPage, 20);
        const data = res && res.data ? res.data : null;
        const pageItems = data && Array.isArray(data.content) ? data.content : (Array.isArray(data) ? data : []);

        totalPages = (data && data.totalPages) ? data.totalPages : 1;
        allJobsCache = pageItems;

        renderFilteredTable();
        updatePaginationBar(data);
    } catch (err) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" class="ip-empty-state" style="color: #EF4444;">
                    <p>Failed to load jobs. Please verify your connection or re-authenticate.</p>
                </td>
            </tr>
        `;
    }
}

async function loadTabBadges() {
    try {
        const res = await individualPosterApi.getStats();
        const stats = res && res.data ? res.data : {};

        const total = stats.TOTAL || stats.totalJobs || 0;
        const published = stats.PUBLISHED || stats.activeJobs || 0;
        const drafts = stats.DRAFT || stats.draftJobs || 0;
        const scheduled = stats.SCHEDULED || stats.scheduledJobs || 0;
        const closed = stats.CLOSED || stats.closedJobs || 0;

        document.getElementById('badge-all').textContent = total;
        document.getElementById('badge-published').textContent = published;
        document.getElementById('badge-draft').textContent = drafts;
        document.getElementById('badge-scheduled').textContent = scheduled;
        document.getElementById('badge-closed').textContent = closed;
    } catch (e) {
        console.warn('Could not load tab badges:', e);
    }
}

function renderFilteredTable() {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    let filtered = allJobsCache.slice();

    // Tab Filter
    if (currentTab !== 'ALL') {
        filtered = filtered.filter(j => {
            const st = (j.status || '').toUpperCase();
            if (currentTab === 'PUBLISHED') return st === 'PUBLISHED' || st === 'ACTIVE';
            return st === currentTab;
        });
    }

    // Search query filter
    if (currentSearch.trim()) {
        const q = currentSearch.toLowerCase();
        filtered = filtered.filter(j => {
            const title = (j.title || '').toLowerCase();
            const dept = (j.department || '').toLowerCase();
            const skills = (j.skills || '').toLowerCase();
            return title.includes(q) || dept.includes(q) || skills.includes(q);
        });
    }

    // Sort
    if (currentSort === 'title') {
        filtered.sort((a, b) => (a.title || '').localeCompare(b.title || ''));
    } else if (currentSort === 'oldest') {
        filtered.sort((a, b) => (a.id || 0) - (b.id || 0));
    } else {
        // newest first default
        filtered.sort((a, b) => (b.id || 0) - (a.id || 0));
    }

    if (filtered.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" class="ip-empty-state">
                    <div class="ip-empty-icon" aria-hidden="true">
                        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    </div>
                    <h3 class="ip-empty-title">No matching job posts found</h3>
                    <p class="ip-empty-desc">There are no jobs in this view matching your filter criteria.</p>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = filtered.map(j => {
        const statusClass = (j.status || 'DRAFT').toLowerCase();
        const createdDate = j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently');
        const loc = [j.location, j.workMode].filter(Boolean).join(' • ') || 'Not specified';
        const st = (j.status || 'DRAFT').toUpperCase();

        return `
            <tr data-job-id="${j.id}">
                <td>
                    <div style="font-weight:700; color:#0F172A; font-size:0.95rem;">${escapeHtml(j.title || 'Untitled Requisition')}</div>
                    <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">
                        ${escapeHtml(j.employmentType || 'Full-time')} • ${escapeHtml(j.experienceLevel || 'Mid-level')}
                    </div>
                </td>
                <td>
                    <span class="ip-badge ${statusClass}">${escapeHtml(j.status || 'DRAFT')}</span>
                </td>
                <td style="color:#475569; font-size:0.8125rem;">${escapeHtml(loc)}</td>
                <td style="color:#64748B; font-size:0.8125rem;">${escapeHtml(createdDate)}</td>
                <td style="text-align: right;">
                    <div class="ip-menu-container">
                        <button type="button" class="ip-menu-trigger-btn" aria-label="Job Actions" data-action="toggle-menu" data-id="${j.id}">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                        </button>

                        <div class="ip-dropdown-portal" id="menu-${j.id}">
                            ${st === 'DRAFT' ? `
                                <button type="button" class="ip-menu-item-btn" data-action="edit" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    <span>Edit Draft</span>
                                </button>
                                <button type="button" class="ip-menu-item-btn" data-action="publish" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                                    <span>Publish Now</span>
                                </button>
                                <button type="button" class="ip-menu-item-btn" data-action="schedule" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                    <span>Schedule Post</span>
                                </button>
                            ` : ''}

                            ${(st === 'PUBLISHED' || st === 'ACTIVE') ? `
                                <button type="button" class="ip-menu-item-btn" data-action="edit" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    <span>Edit Details</span>
                                </button>
                                <button type="button" class="ip-menu-item-btn" data-action="close" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                    <span>Close Listing</span>
                                </button>
                            ` : ''}

                            ${st === 'SCHEDULED' ? `
                                <button type="button" class="ip-menu-item-btn" data-action="cancel-schedule" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                    <span>Cancel Schedule</span>
                                </button>
                            ` : ''}

                            ${(st === 'CLOSED' || st === 'EXPIRED') ? `
                                <button type="button" class="ip-menu-item-btn" data-action="reopen" data-id="${j.id}">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/></svg>
                                    <span>Reopen Listing</span>
                                </button>
                            ` : ''}

                            <button type="button" class="ip-menu-item-btn" data-action="duplicate" data-id="${j.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                <span>Duplicate</span>
                            </button>

                            <button type="button" class="ip-menu-item-btn danger" data-action="delete" data-id="${j.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                <span>Delete</span>
                            </button>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    attachTableActionListeners();
}

function attachTableActionListeners() {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    // Toggle menu
    tbody.querySelectorAll('button[data-action="toggle-menu"]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = btn.getAttribute('data-id');
            const menu = document.getElementById(`menu-${id}`);
            document.querySelectorAll('.ip-dropdown-portal').forEach(m => {
                if (m !== menu) m.classList.remove('show');
            });
            if (menu) menu.classList.toggle('show');
        });
    });

    // Close all menus on outside click
    document.addEventListener('click', () => {
        document.querySelectorAll('.ip-dropdown-portal').forEach(m => m.classList.remove('show'));
    });

    // Edit
    tbody.querySelectorAll('button[data-action="edit"]').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-id');
            const job = allJobsCache.find(j => String(j.id) === String(id));
            if (job && jobFormEngine) jobFormEngine.open(job);
        });
    });

    // Publish
    tbody.querySelectorAll('button[data-action="publish"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            await handlePublishAction(id);
        });
    });

    // Schedule
    tbody.querySelectorAll('button[data-action="schedule"]').forEach(btn => {
        btn.addEventListener('click', () => {
            activeJobIdForAction = btn.getAttribute('data-id');
            openModal('modal-schedule', btn);
        });
    });

    // Cancel Schedule
    tbody.querySelectorAll('button[data-action="cancel-schedule"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            try {
                await individualPosterApi.cancelScheduledJob(id);
                alert('Scheduled publication cancelled. Job reverted to DRAFT.');
                await loadJobs();
                await loadTabBadges();
            } catch (err) {
                alert('Failed to cancel schedule: ' + (err.message || 'Server error'));
            }
        });
    });

    // Close
    tbody.querySelectorAll('button[data-action="close"]').forEach(btn => {
        btn.addEventListener('click', () => {
            activeJobIdForAction = btn.getAttribute('data-id');
            openModal('modal-close', btn);
        });
    });

    // Reopen
    tbody.querySelectorAll('button[data-action="reopen"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            try {
                // Preflight check active slot limit
                const pf = await individualPosterApi.preflight('PUBLISH_JOB', id);
                if (pf && pf.data && !pf.data.allowed) {
                    alert(`Cannot reopen job: ${pf.data.rejectionReason || 'Active posting limit reached.'}`);
                    return;
                }
                await individualPosterApi.reopenJob(id);
                alert('Job listing reopened successfully.');
                await loadJobs();
                await loadTabBadges();
            } catch (err) {
                alert('Failed to reopen job: ' + (err.message || 'Server error'));
            }
        });
    });

    // Duplicate
    tbody.querySelectorAll('button[data-action="duplicate"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            try {
                await individualPosterApi.duplicateJob(id);
                alert('Job requisition duplicated into a new DRAFT.');
                await loadJobs();
                await loadTabBadges();
            } catch (err) {
                alert('Failed to duplicate job: ' + (err.message || 'Server error'));
            }
        });
    });

    // Delete
    tbody.querySelectorAll('button[data-action="delete"]').forEach(btn => {
        btn.addEventListener('click', () => {
            activeJobIdForAction = btn.getAttribute('data-id');
            openModal('modal-delete', btn);
        });
    });
}

async function handlePublishAction(jobId) {
    try {
        // Preflight quota check
        const pf = await individualPosterApi.preflight('PUBLISH_JOB', jobId);
        if (pf && pf.data && !pf.data.allowed) {
            alert(`Cannot publish job: ${pf.data.rejectionReason || 'Posting quota exhausted.'}\n\nPlease upgrade your individual plan to post more jobs.`);
            return;
        }

        await individualPosterApi.publishJob(jobId);
        alert('Job published successfully to candidate search feeds.');
        await loadJobs();
        await loadTabBadges();
    } catch (err) {
        alert('Failed to publish job: ' + (err.message || 'Please verify verification and quota entitlements.'));
    }
}

function updatePaginationBar(data) {
    const info = document.getElementById('pagination-info');
    const prevBtn = document.getElementById('btn-prev-page');
    const nextBtn = document.getElementById('btn-next-page');

    const totalElements = (data && data.totalElements != null) ? data.totalElements : allJobsCache.length;
    const size = 20;
    const start = totalElements > 0 ? currentPage * size + 1 : 0;
    const end = Math.min(totalElements, (currentPage + 1) * size);

    if (info) info.textContent = `Showing ${start}-${end} of ${totalElements} jobs`;
    if (prevBtn) prevBtn.disabled = currentPage <= 0;
    if (nextBtn) nextBtn.disabled = currentPage >= totalPages - 1;
}

function setupTabs() {
    document.querySelectorAll('.ip-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.ip-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');
            currentTab = btn.getAttribute('data-tab') || 'ALL';
            renderFilteredTable();
        });
    });
}

function setupSearchAndSort() {
    const searchInput = document.getElementById('jobs-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            clearTimeout(searchDebounce);
            searchDebounce = setTimeout(() => {
                currentSearch = e.target.value;
                renderFilteredTable();
            }, 250);
        });
    }

    const sortSelect = document.getElementById('sort-select');
    if (sortSelect) {
        sortSelect.addEventListener('change', (e) => {
            currentSort = e.target.value;
            renderFilteredTable();
        });
    }

    document.getElementById('btn-prev-page')?.addEventListener('click', async () => {
        if (currentPage > 0) {
            currentPage--;
            await loadJobs();
        }
    });

    document.getElementById('btn-next-page')?.addEventListener('click', async () => {
        if (currentPage < totalPages - 1) {
            currentPage++;
            await loadJobs();
        }
    });
}

function setupMainButtons() {
    document.getElementById('btn-create-job-main')?.addEventListener('click', () => {
        if (jobFormEngine) {
            jobFormEngine.open();
        }
    });
}

/* Accessible Modal Management */
function openModal(modalId, triggerElement) {
    lastActiveElement = triggerElement || document.activeElement;
    const modal = document.getElementById(modalId);
    if (!modal) return;

    modal.style.display = 'flex';
    const focusable = modal.querySelectorAll('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
    if (focusable.length > 0) {
        focusable[0].focus();
    }

    const handleKeydown = (e) => {
        if (e.key === 'Escape') {
            closeModal(modalId);
            modal.removeEventListener('keydown', handleKeydown);
        }
    };
    modal.addEventListener('keydown', handleKeydown);
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.style.display = 'none';

    if (lastActiveElement && typeof lastActiveElement.focus === 'function') {
        lastActiveElement.focus();
    }
}

function setupModals() {
    // Schedule Modal
    document.getElementById('btn-close-sched-modal')?.addEventListener('click', () => closeModal('modal-schedule'));
    document.getElementById('btn-cancel-sched')?.addEventListener('click', () => closeModal('modal-schedule'));
    document.getElementById('btn-confirm-sched')?.addEventListener('click', async () => {
        const input = document.getElementById('sched-datetime-input');
        if (!input || !input.value) {
            alert('Please select a valid future date and time.');
            return;
        }

        const scheduledDate = new Date(input.value);
        if (scheduledDate <= new Date()) {
            alert('Scheduled publication time must be in the future.');
            return;
        }

        try {
            await individualPosterApi.scheduleJob(activeJobIdForAction, scheduledDate.toISOString());
            closeModal('modal-schedule');
            alert('Job scheduled successfully.');
            await loadJobs();
            await loadTabBadges();
        } catch (err) {
            alert('Failed to schedule job: ' + (err.message || 'Server error'));
        }
    });

    // Close Modal
    document.getElementById('btn-close-close-modal')?.addEventListener('click', () => closeModal('modal-close'));
    document.getElementById('btn-cancel-close')?.addEventListener('click', () => closeModal('modal-close'));
    document.getElementById('btn-confirm-close')?.addEventListener('click', async () => {
        const reason = document.getElementById('close-reason-input')?.value || 'Closed by individual poster';
        try {
            await individualPosterApi.closeJob(activeJobIdForAction, reason);
            closeModal('modal-close');
            alert('Job closed and active listing slot released.');
            await loadJobs();
            await loadTabBadges();
        } catch (err) {
            alert('Failed to close job: ' + (err.message || 'Server error'));
        }
    });

    // Delete Modal
    document.getElementById('btn-close-del-modal')?.addEventListener('click', () => closeModal('modal-delete'));
    document.getElementById('btn-cancel-del')?.addEventListener('click', () => closeModal('modal-delete'));
    document.getElementById('btn-confirm-del')?.addEventListener('click', async () => {
        try {
            await individualPosterApi.deleteJob(activeJobIdForAction);
            closeModal('modal-delete');
            alert('Requisition deleted successfully.');
            await loadJobs();
            await loadTabBadges();
        } catch (err) {
            alert('Failed to delete job: ' + (err.message || 'Server error'));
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
        .replace(/'/g, '&#39;');
}
