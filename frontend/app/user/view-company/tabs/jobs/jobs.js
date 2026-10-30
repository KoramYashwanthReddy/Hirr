/* ==========================================================================
   Company Jobs Tab Module JS
   File: /app/user/view-company/tabs/jobs/jobs.js
   ========================================================================== */

import { viewCompanyApi } from '../../view-company.api.js';

let currentCompany = null;
let currentFilters = {
    query: '',
    department: 'all',
    location: 'all',
    employmentType: 'all',
    page: 0,
    size: 10
};
let debounceTimer = null;

export async function renderJobsTab(company, initialJobs) {
    if (!company) return;
    currentCompany = company;
    currentFilters.page = 0;

    const name = company.name || 'Company';
    const titleEl = document.getElementById('co-jobs-tab-title');
    if (titleEl) titleEl.textContent = `Explore Opportunities at ${escapeHtml(name)}`;

    // Populate dropdown options if available
    initFilterOptions();

    // Setup interactive filter listeners
    initJobsTabListeners();

    // Fetch jobs from backend API
    await fetchAndRenderJobs();
}

async function fetchAndRenderJobs() {
    const listEl = document.getElementById('co-jobs-full-list');
    const loadingEl = document.getElementById('co-jobs-loading');
    const emptyEl = document.getElementById('co-jobs-empty-state');
    const countBadge = document.getElementById('co-jobs-header-count');
    const tabCount = document.getElementById('co-tab-jobs-count');
    const miniBadge = document.getElementById('co-mini-jobs-badge');
    const spotlightBox = document.getElementById('co-job-spotlight-box');

    if (loadingEl) loadingEl.style.display = 'block';
    if (emptyEl) emptyEl.style.display = 'none';

    const companyId = currentCompany ? (currentCompany.companyId || currentCompany.id) : null;
    if (!companyId) {
        if (loadingEl) loadingEl.style.display = 'none';
        if (emptyEl) emptyEl.style.display = 'block';
        return;
    }

    const data = await viewCompanyApi.getCompanyJobs(companyId, currentFilters);
    const jobs = (data && data.content) ? data.content : [];
    const totalCount = (data && data.totalElements !== undefined) ? data.totalElements : jobs.length;

    if (loadingEl) loadingEl.style.display = 'none';

    // Update Counts
    const countText = `${totalCount} Open ${totalCount === 1 ? 'Role' : 'Roles'}`;
    if (countBadge) countBadge.textContent = countText;
    if (tabCount) tabCount.textContent = totalCount;
    if (miniBadge) miniBadge.textContent = totalCount;

    // Render Spotlight Job
    if (jobs.length > 0 && currentFilters.page === 0 && !currentFilters.query) {
        renderSpotlightJob(currentCompany, jobs[0]);
        if (spotlightBox) spotlightBox.style.display = 'block';
    } else {
        if (spotlightBox) spotlightBox.style.display = 'none';
    }

    // Render List or Empty State
    if (jobs.length === 0) {
        if (listEl) listEl.innerHTML = '';
        if (emptyEl) {
            emptyEl.style.display = 'block';
            const emptyTitle = document.getElementById('co-jobs-empty-title');
            const emptyDesc = document.getElementById('co-jobs-empty-desc');
            if (emptyTitle) emptyTitle.textContent = currentFilters.query ? 'No Matching Positions' : 'No Open Positions';
            if (emptyDesc) emptyDesc.textContent = currentFilters.query
                ? `No jobs found matching "${escapeHtml(currentFilters.query)}". Try clearing your search filters.`
                : `There are currently no active published roles at ${escapeHtml(currentCompany.name || 'this organization')}.`;
        }
        updatePagination(data);
        return;
    }

    if (emptyEl) emptyEl.style.display = 'none';
    renderJobListItems(jobs, listEl);
    updatePagination(data);
}

function renderJobListItems(jobs, container) {
    if (!container) return;

    container.innerHTML = jobs.map(job => {
        const jobId = job.id;
        const title = escapeHtml(job.title || 'Untitled Role');
        const dept = escapeHtml(job.department || '');
        const loc = escapeHtml(job.location || 'Remote / On-site');
        const empType = escapeHtml(job.employmentType || 'Full-time');
        const expLevel = escapeHtml(job.experienceLevel || '');
        const salary = escapeHtml(job.salaryRange || '');
        const timeAgo = formatTimeAgo(job.createdAt);
        const applyUrl = `/app/user/job-detail/job-detail.html?id=${jobId}`;

        let deptLocText = loc;
        if (dept) {
            deptLocText = `${dept} &bull; ${loc}`;
        }

        const tagsHtml = [
            empType ? `<span class="co-job-pill">${empType}</span>` : '',
            expLevel ? `<span class="co-job-pill">${expLevel}</span>` : '',
            salary ? `<span class="co-job-pill highlight">${salary}</span>` : ''
        ].filter(Boolean).join('');

        return `
            <div class="co-job-card-item" data-id="${jobId}">
                <div class="co-job-item-main">
                    <a href="${applyUrl}" class="co-job-item-title">${title}</a>
                    <div class="co-job-item-dept">${deptLocText}</div>
                    <div class="co-job-item-tags">
                        ${tagsHtml}
                    </div>
                </div>
                <div class="co-job-item-right">
                    <span class="co-job-posted-time">${timeAgo}</span>
                    <a href="${applyUrl}" class="co-btn co-btn-primary" style="height:32px; font-size:0.82rem; padding:0 14px; text-decoration:none;">1-Click Apply</a>
                </div>
            </div>
        `;
    }).join('');
}

function renderSpotlightJob(company, job) {
    if (!job) return;
    const titleEl = document.getElementById('co-spotlight-job-title');
    const deptEl = document.getElementById('co-spotlight-dept');
    const descEl = document.getElementById('co-spotlight-desc');
    const tagsEl = document.getElementById('co-spotlight-tags');
    const applyBtn = document.getElementById('co-spotlight-apply-btn');

    const applyUrl = `/app/user/job-detail/job-detail.html?id=${job.id}`;

    if (titleEl) titleEl.textContent = job.title || 'Featured Role';
    if (deptEl) {
        const parts = [company.name, job.department, job.location].filter(Boolean);
        deptEl.innerHTML = parts.map(escapeHtml).join(' &bull; ');
    }
    if (descEl) descEl.textContent = job.description || 'Explore this priority role and submit your application directly.';
    if (applyBtn) applyBtn.setAttribute('href', applyUrl);

    if (tagsEl) {
        const tags = [];
        if (job.employmentType) tags.push(`<span class="co-spotlight-tag-item">${escapeHtml(job.employmentType)}</span>`);
        if (job.experienceLevel) tags.push(`<span class="co-spotlight-tag-item">${escapeHtml(job.experienceLevel)}</span>`);
        if (job.skills) {
            job.skills.split(',').slice(0, 3).forEach(s => {
                if (s.trim()) tags.push(`<span class="co-spotlight-tag-item">${escapeHtml(s.trim())}</span>`);
            });
        }
        if (job.salaryRange) {
            tags.push(`<span class="co-spotlight-tag-item" style="color:#16A34A; background:#F0FDF4; border-color:#BBF7D0; font-weight:600;">${escapeHtml(job.salaryRange)}</span>`);
        }
        tagsEl.innerHTML = tags.join('');
    }
}

function initFilterOptions() {
    // If careers endpoint provided predefined departments/locations, wire them
    const companyId = currentCompany ? (currentCompany.companyId || currentCompany.id) : null;
    if (!companyId) return;

    viewCompanyApi.getCareersPageData(companyId).then(careers => {
        if (!careers) return;

        const locSelect = document.getElementById('co-jobs-location-select');
        const deptSelect = document.getElementById('co-jobs-dept-select');
        const typeSelect = document.getElementById('co-jobs-type-select');
        const pillsWrap = document.getElementById('co-jobs-filter-pills');

        if (locSelect && careers.locations && careers.locations.length > 0) {
            locSelect.innerHTML = '<option value="">All Locations</option>' +
                careers.locations.map(l => `<option value="${escapeHtml(l)}">${escapeHtml(l)}</option>`).join('');
        }

        if (deptSelect && careers.departments && careers.departments.length > 0) {
            deptSelect.innerHTML = '<option value="">All Functions</option>' +
                careers.departments.map(d => `<option value="${escapeHtml(d)}">${escapeHtml(d)}</option>`).join('');
        }

        if (typeSelect && careers.employmentTypes && careers.employmentTypes.length > 0) {
            typeSelect.innerHTML = '<option value="">All Types</option>' +
                careers.employmentTypes.map(t => `<option value="${escapeHtml(t)}">${escapeHtml(t)}</option>`).join('');
        }

        if (pillsWrap && careers.departments && careers.departments.length > 0) {
            let pillsHtml = '<button class="co-filter-pill active" data-filter="all">All Roles</button>';
            careers.departments.slice(0, 4).forEach(dept => {
                pillsHtml += `<button class="co-filter-pill" data-filter="${escapeHtml(dept)}">${escapeHtml(dept)}</button>`;
            });
            pillsWrap.innerHTML = pillsHtml;
        }
    }).catch(err => console.warn('Failed to load filter options:', err));
}

export function initJobsTabListeners() {
    const searchInput = document.getElementById('co-jobs-search-input');
    const locationSelect = document.getElementById('co-jobs-location-select');
    const deptSelect = document.getElementById('co-jobs-dept-select');
    const typeSelect = document.getElementById('co-jobs-type-select');
    const filterPills = document.getElementById('co-jobs-filter-pills');
    const prevBtn = document.getElementById('co-jobs-prev-btn');
    const nextBtn = document.getElementById('co-jobs-next-btn');

    if (searchInput) {
        searchInput.oninput = () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                currentFilters.query = searchInput.value.trim();
                currentFilters.page = 0;
                fetchAndRenderJobs();
            }, 300);
        };
    }

    if (locationSelect) {
        locationSelect.onchange = () => {
            currentFilters.location = locationSelect.value || 'all';
            currentFilters.page = 0;
            fetchAndRenderJobs();
        };
    }

    if (deptSelect) {
        deptSelect.onchange = () => {
            currentFilters.department = deptSelect.value || 'all';
            currentFilters.page = 0;
            fetchAndRenderJobs();
        };
    }

    if (typeSelect) {
        typeSelect.onchange = () => {
            currentFilters.employmentType = typeSelect.value || 'all';
            currentFilters.page = 0;
            fetchAndRenderJobs();
        };
    }

    if (filterPills) {
        filterPills.onclick = (e) => {
            const pill = e.target.closest('.co-filter-pill');
            if (!pill) return;
            filterPills.querySelectorAll('.co-filter-pill').forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            const filterVal = pill.getAttribute('data-filter') || 'all';
            currentFilters.department = filterVal === 'all' ? 'all' : filterVal;
            currentFilters.page = 0;
            if (deptSelect) deptSelect.value = filterVal === 'all' ? '' : filterVal;
            fetchAndRenderJobs();
        };
    }

    if (prevBtn) {
        prevBtn.onclick = () => {
            if (currentFilters.page > 0) {
                currentFilters.page--;
                fetchAndRenderJobs();
            }
        };
    }

    if (nextBtn) {
        nextBtn.onclick = () => {
            currentFilters.page++;
            fetchAndRenderJobs();
        };
    }
}

function updatePagination(data) {
    const paginationEl = document.getElementById('co-jobs-pagination');
    const infoEl = document.getElementById('co-jobs-pagination-info');
    const prevBtn = document.getElementById('co-jobs-prev-btn');
    const nextBtn = document.getElementById('co-jobs-next-btn');

    if (!data || data.totalElements === undefined || data.totalElements === 0) {
        if (paginationEl) paginationEl.style.display = 'none';
        return;
    }

    const total = data.totalElements;
    const page = data.number !== undefined ? data.number : currentFilters.page;
    const size = data.size || currentFilters.size;
    const totalPages = data.totalPages !== undefined ? data.totalPages : Math.ceil(total / size);

    if (totalPages <= 1) {
        if (paginationEl) paginationEl.style.display = 'none';
        return;
    }

    if (paginationEl) paginationEl.style.display = 'flex';

    const start = page * size + 1;
    const end = Math.min((page + 1) * size, total);
    if (infoEl) infoEl.textContent = `Showing ${start} to ${end} of ${total}`;

    if (prevBtn) prevBtn.disabled = page === 0;
    if (nextBtn) nextBtn.disabled = page >= totalPages - 1;
}

function formatTimeAgo(dateStr) {
    if (!dateStr) return 'Recently posted';
    try {
        const d = new Date(dateStr);
        const now = new Date();
        const diffMs = now - d;
        const diffDays = Math.floor(diffMs / (1000 * 60 * 60 * 24));
        if (diffDays <= 0) return 'Today';
        if (diffDays === 1) return 'Yesterday';
        if (diffDays < 7) return `${diffDays} days ago`;
        if (diffDays < 30) return `${Math.floor(diffDays / 7)} weeks ago`;
        return `${Math.floor(diffDays / 30)} months ago`;
    } catch (e) {
        return 'Recently posted';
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
