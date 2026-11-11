// ==================================================
// COMPANY OWNER RECRUITMENT - JOBS JS (STITCH DESIGN SYSTEM)
// Location: company-owner/recruitment/jobs/jobs.js
// ==================================================

import { jobsApi } from './jobs.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initJobs() {
    try {
        populateHeader();
    } catch(e){}
    try {
        animateNumberCounters();
        setupEventListeners();
        setupViewToggle();
        setupRequisitionTabs();
        setupPagination();
        setupJobDetailHandlers();
        setupCreateJobWizard();
        setupShareModalHandlers();
        setupThreeDotsMenuHandlers();
        requestAnimationFrame(() => {
            setTimeout(() => {
                animateFunnelBars();
                animateCardBars();
            }, 120);
        });
    } catch(e){
        console.warn('UI setup warning:', e);
    }
    await loadJobsData();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initJobs);
} else {
    initJobs();
}

// ==================================================
// GREETING & COMPANY CONTEXT
// ==================================================
function populateHeader() {
    const user = jobsApi.getCurrentUser();
    const greetingEl = document.getElementById('co-greeting-name');
    if (greetingEl) {
        if (user && (user.fullName || user.name) && user.name !== 'Company Owner' && user.name !== 'COMPANY_OWNER') {
            const fullName = user.fullName || user.name;
            greetingEl.textContent = fullName.split(' ')[0];
        } else {
            greetingEl.textContent = 'Bhopal';
        }
    }

    const companyNameEl = document.getElementById('co-header-company-name');
    if (companyNameEl && user && user.companyName) {
        companyNameEl.textContent = user.companyName;
    }
}

// ==================================================
// ANIMATE NUMBER COUNTERS
// ==================================================
function animateNumberCounters() {
    const counters = document.querySelectorAll('.counter-num');
    counters.forEach(counter => {
        const target = parseInt(counter.getAttribute('data-target') || counter.textContent.replace(/,/g, ''), 10);
        if (isNaN(target)) return;

        const duration = 900;
        const startTime = performance.now();

        function step(now) {
            const elapsed = now - startTime;
            const progress = Math.min(elapsed / duration, 1);
            const ease = 1 - Math.pow(1 - progress, 3);
            const currentVal = Math.floor(ease * target);

            counter.textContent = currentVal.toLocaleString();

            if (progress < 1) {
                requestAnimationFrame(step);
            } else {
                counter.textContent = target.toLocaleString();
            }
        }

        requestAnimationFrame(step);
    });
}

// ==================================================
// ANIMATE FUNNEL PROGRESS BARS
// ==================================================
function animateFunnelBars() {
    const fills = document.querySelectorAll('.co-funnel-progress-fill');
    fills.forEach(fill => {
        const targetWidth = fill.style.width;
        fill.style.width = '0%';
        // Force a reflow so the 0% is painted before the transition starts
        void fill.offsetWidth;
        fill.style.width = targetWidth;
    });
}

// ==================================================
// ANIMATE JOB CARD PROGRESS BARS
// ==================================================
function animateCardBars() {
    const fills = document.querySelectorAll('.co-jc-progress-fill');
    fills.forEach(fill => {
        const targetWidth = fill.style.width;
        fill.style.width = '0%';
        void fill.offsetWidth;
        fill.style.width = targetWidth;
    });
}

// ==================================================
// VIEW TOGGLE (GRID / LIST)
// ==================================================
function setupViewToggle() {
    const gridBtn = document.getElementById('btn-grid-view');
    const listBtn = document.getElementById('btn-list-view');
    const cardGrid = document.getElementById('co-jobs-card-grid');

    if (!gridBtn || !listBtn || !cardGrid) return;

    gridBtn.addEventListener('click', () => {
        gridBtn.classList.add('active');
        listBtn.classList.remove('active');
        cardGrid.style.gridTemplateColumns = '';
        cardGrid.style.gap = '';
        // re-apply default 3-col via CSS class
        cardGrid.classList.remove('co-list-view');
    });

    listBtn.addEventListener('click', () => {
        listBtn.classList.add('active');
        gridBtn.classList.remove('active');
        cardGrid.classList.add('co-list-view');
    });
}

// ==================================================
// REQUISITION TABS
// ==================================================
let currentTab = 'all';

function setupRequisitionTabs() {
    const tabs = document.querySelectorAll('.co-tab-item');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentTab = tab.getAttribute('data-tab') || 'all';
            filterJobsTable();
        });
    });
}

// ==================================================
// PAGINATION & FILTERING (6 CARDS PER PAGE)
// ==================================================
let currentPage = 1;
let totalPages = 1;
const PAGE_SIZE = 6;

function setupPagination() {
    bindPaginationButtonListeners();
}

function bindPaginationButtonListeners() {
    const navContainer = document.querySelector('.co-jobs-table-footer .co-pagination-nav');
    if (!navContainer) return;

    const pageButtons = navContainer.querySelectorAll('.co-page-btn.page-num');
    pageButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const page = parseInt(btn.getAttribute('data-page'), 10);
            if (!isNaN(page) && page !== currentPage) {
                currentPage = page;
                filterJobsTable();
                const grid = document.getElementById('co-jobs-card-grid');
                if (grid) grid.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        });
    });

    const prevBtn = navContainer.querySelector('#btn-page-prev');
    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (currentPage > 1) {
                currentPage--;
                filterJobsTable();
                const grid = document.getElementById('co-jobs-card-grid');
                if (grid) grid.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        });
    }

    const nextBtn = navContainer.querySelector('#btn-page-next');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            const activeTotalPages = window.currentJobTotalPages || 1;
            if (currentPage < activeTotalPages) {
                currentPage++;
                filterJobsTable();
                const grid = document.getElementById('co-jobs-card-grid');
                if (grid) grid.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        });
    }
}

// ==================================================
// SEARCH & FILTER INTERACTIONS
// ==================================================
function setupEventListeners() {
    const searchInput = document.getElementById('co-jobs-search-input');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            currentPage = 1;
            filterJobsTable();
        });
    }

    const deptSelect = document.getElementById('co-filter-department');
    if (deptSelect) {
        deptSelect.addEventListener('change', () => {
            currentPage = 1;
            filterJobsTable();
        });
    }

    const statusSelect = document.getElementById('co-filter-status');
    if (statusSelect) {
        statusSelect.addEventListener('change', () => {
            currentPage = 1;
            filterJobsTable();
        });
    }

    const postJobBtn = document.getElementById('co-btn-create-job-modal');
    if (postJobBtn) {
        postJobBtn.addEventListener('click', () => {
            showView('post-job');
        });
    }

    const syncStatus = document.getElementById('co-sync-status');
    if (syncStatus) {
        syncStatus.addEventListener('click', () => {
            const icon = syncStatus.querySelector('svg');
            if (icon) {
                icon.style.transform = 'rotate(360deg)';
                icon.style.transition = 'transform 0.6s ease';
                setTimeout(() => {
                    icon.style.transform = 'none';
                    icon.style.transition = 'none';
                }, 600);
            }
        });
    }

    const btnRemind = document.getElementById('btn-remind-interviewers');
    if (btnRemind) {
        btnRemind.addEventListener('click', () => {
            btnRemind.textContent = 'Sent ✓';
            btnRemind.style.color = '#059669';
            setTimeout(() => {
                btnRemind.textContent = 'Remind';
                btnRemind.style.color = '';
            }, 2500);
        });
    }

    const btnExtend = document.getElementById('btn-extend-postings');
    if (btnExtend) {
        btnExtend.addEventListener('click', () => {
            btnExtend.textContent = 'Extended ✓';
            btnExtend.style.color = '#059669';
            setTimeout(() => {
                btnExtend.textContent = 'Extend';
                btnExtend.style.color = '';
            }, 2500);
        });
    }

    const btnMore = document.getElementById('co-btn-advanced-filters');
    if (btnMore) {
        btnMore.addEventListener('click', () => {
            if (deptSelect) deptSelect.focus();
        });
    }
}

function filterJobsTable() {
    const query = (document.getElementById('co-jobs-search-input')?.value || '').toLowerCase().trim();
    const dept = (document.getElementById('co-filter-department')?.value || '').toLowerCase().trim();
    const status = (document.getElementById('co-filter-status')?.value || '').toLowerCase().trim();

    const cards = Array.from(document.querySelectorAll('#co-jobs-card-grid .co-job-card'));

    const matchingCards = cards.filter(card => {
        const text = card.innerText.toLowerCase();
        const cardStatus = (card.getAttribute('data-status') || '').toLowerCase();

        const matchesQuery = !query || text.includes(query);
        const matchesDept = !dept || text.includes(dept);
        const matchesStatus = !status || text.includes(status) || cardStatus.includes(status);

        let matchesTab = true;
        if (currentTab === 'published') {
            matchesTab = cardStatus === 'active' || text.includes('active');
        } else if (currentTab === 'drafts') {
            matchesTab = cardStatus === 'draft' || text.includes('draft');
        } else if (currentTab === 'archived') {
            matchesTab = cardStatus === 'closed' || cardStatus === 'archived' || text.includes('closed') || text.includes('archived');
        }

        return matchesQuery && matchesDept && matchesStatus && matchesTab;
    });

    const totalMatching = matchingCards.length;
    const computedTotalPages = Math.max(1, Math.ceil(totalMatching / PAGE_SIZE));
    window.currentJobTotalPages = computedTotalPages;

    if (currentPage > computedTotalPages) currentPage = computedTotalPages;
    if (currentPage < 1) currentPage = 1;

    const startIndex = (currentPage - 1) * PAGE_SIZE;
    const endIndex = startIndex + PAGE_SIZE;
    const paginatedSet = new Set(matchingCards.slice(startIndex, endIndex));

    cards.forEach(card => {
        card.style.display = paginatedSet.has(card) ? '' : 'none';
    });

    const showingCountEl = document.getElementById('jobs-showing-count');
    if (showingCountEl) {
        showingCountEl.textContent = totalMatching;
    }

    updateFooterPagination(totalMatching, computedTotalPages, startIndex, Math.min(endIndex, totalMatching));
}

function updateFooterPagination(totalRecords, computedTotalPages, startIndex, endIndex) {
    const footerLeft = document.querySelector('.co-jobs-table-footer .co-footer-left');
    if (footerLeft) {
        const fromNum = totalRecords === 0 ? 0 : startIndex + 1;
        footerLeft.innerHTML = `Showing ${fromNum}–${endIndex} of ${totalRecords} requisitions (Page <span id="current-page-num">${currentPage}</span> of ${computedTotalPages})`;
    }

    const navContainer = document.querySelector('.co-jobs-table-footer .co-pagination-nav');
    if (!navContainer) return;

    let buttonsHTML = `<button type="button" class="co-page-btn prev ${currentPage === 1 ? 'disabled' : ''}" id="btn-page-prev" aria-label="Previous page">‹</button>`;
    
    for (let p = 1; p <= computedTotalPages; p++) {
        buttonsHTML += `<button type="button" class="co-page-btn page-num ${p === currentPage ? 'active' : ''}" data-page="${p}">${p}</button>`;
    }

    buttonsHTML += `<button type="button" class="co-page-btn next ${currentPage === computedTotalPages ? 'disabled' : ''}" id="btn-page-next" aria-label="Next page">›</button>`;

    navContainer.innerHTML = buttonsHTML;
    bindPaginationButtonListeners();
}

// ==================================================
// BACKEND DATA SYNC & RENDERING
// ==================================================
async function getActiveCompanyId() {
    let companyId = null;
    try {
        const ctx = await jobsApi.getActiveCompanyContext();
        if (ctx && ctx.companyId) {
            companyId = ctx.companyId;
            if (ctx.companyName) {
                const headerCo = document.getElementById('co-header-company-name');
                if (headerCo) headerCo.textContent = ctx.companyName;
                const sideCo = document.getElementById('co-sidebar-company-name');
                if (sideCo) sideCo.textContent = ctx.companyName;
            }
            return companyId;
        }
    } catch (e) {}

    try {
        const user = jobsApi.getCurrentUser();
        if (user && (user.companyId || user.company_id)) {
            companyId = user.companyId || user.company_id;
        }
    } catch (e) {}

    if (!companyId) {
        try {
            const stored = localStorage.getItem('current_company_id');
            if (stored) companyId = parseInt(stored, 10);
        } catch (e) {}
    }

    try {
        const memberships = await jobsApi.getMyMemberships();
        if (memberships && memberships.data && memberships.data.length > 0) {
            const member = memberships.data[0];
            if (!companyId) {
                companyId = member.companyId || member.id;
            }
            if (member.companyName) {
                const headerCo = document.getElementById('co-header-company-name');
                if (headerCo) headerCo.textContent = member.companyName;
                const sideCo = document.getElementById('co-sidebar-company-name');
                if (sideCo) sideCo.textContent = member.companyName;
            }
        }
    } catch (err) {}

    return companyId || 1;
}

async function loadJobsData() {
    let jobList = [];
    let statsData = {
        totalJobs: 0,
        activeJobs: 0,
        publishedJobs: 0,
        pausedJobs: 0,
        closedJobs: 0,
        draftJobs: 0,
        pendingApprovalJobs: 0,
        expiringSoonJobs: 0,
        totalApplicants: 0,
        activePipeline: 0,
        totalHires: 0
    };

    try {
        const companyId = await getActiveCompanyId();

        const [summaryRes, statsRes, jobsRes] = await Promise.all([
            jobsApi.getDashboardSummary(companyId).catch(() => null),
            jobsApi.getJobStats(companyId).catch(() => null),
            jobsApi.getJobs(companyId, { size: 100 }).catch(() => null)
        ]);

        if (jobsRes && jobsRes.data) {
            const fetched = Array.isArray(jobsRes.data) ? jobsRes.data : (jobsRes.data.content || []);
            jobList = fetched || [];
        }

        const active = jobList.filter(j => (j.status || '').toUpperCase() === 'ACTIVE' || (j.status || '').toUpperCase() === 'PUBLISHED').length;
        const draft = jobList.filter(j => (j.status || '').toUpperCase() === 'DRAFT').length;
        const paused = jobList.filter(j => (j.status || '').toUpperCase() === 'PAUSED').length;
        const closed = jobList.filter(j => ['CLOSED', 'ARCHIVED', 'EXPIRED'].includes((j.status || '').toUpperCase())).length;
        const totalApps = jobList.reduce((acc, j) => acc + (j.applicationsCount || 0), 0);

        if (summaryRes && summaryRes.data) {
            const sum = summaryRes.data;
            statsData = {
                totalJobs: sum.totalJobs ?? jobList.length,
                activeJobs: sum.publishedJobs ?? sum.activeJobs ?? active,
                publishedJobs: sum.publishedJobs ?? active,
                pausedJobs: sum.pausedJobs ?? paused,
                closedJobs: sum.closedJobs ?? closed,
                draftJobs: sum.draftJobs ?? draft,
                pendingApprovalJobs: sum.pendingApprovalJobs ?? 0,
                expiringSoonJobs: sum.expiringSoonJobs ?? 0,
                totalApplicants: sum.totalApplications ?? totalApps,
                activePipeline: sum.totalApplications ? Math.max(0, sum.totalApplications - (sum.hiringFunnel?.hired || 0)) : totalApps,
                totalHires: sum.hiringFunnel?.hired ?? 0,
                quotaUsed: sum.quotaUsed ?? 0,
                quotaLimit: sum.quotaLimit ?? 0,
                quotaRemaining: sum.quotaRemaining ?? 0,
                planName: sum.planName ?? 'Standard'
            };
        } else if (statsRes && statsRes.data) {
            statsData = {
                ...statsRes.data,
                totalJobs: statsRes.data.totalJobs ?? jobList.length,
                activeJobs: statsRes.data.activeJobs ?? active,
                draftJobs: statsRes.data.draftJobs ?? draft,
                pausedJobs: statsRes.data.pausedJobs ?? paused,
                closedJobs: statsRes.data.closedJobs ?? closed,
                totalApplicants: statsRes.data.totalApplicants ?? totalApps,
                activePipeline: statsRes.data.activePipeline ?? totalApps,
                totalHires: 0
            };
        } else {
            statsData = {
                totalJobs: jobList.length,
                activeJobs: active,
                publishedJobs: active,
                pausedJobs: paused,
                closedJobs: closed,
                draftJobs: draft,
                pendingApprovalJobs: 0,
                expiringSoonJobs: 0,
                totalApplicants: totalApps,
                activePipeline: totalApps,
                totalHires: 0
            };
        }
    } catch (e) {
        console.warn('Backend job API call failed:', e);
        showToast('Unable to load company jobs from server', 'error');
    }

    bindStats(statsData);
    renderDynamicJobRows(jobList);
    filterJobsTable();
}

function bindStats(data) {
    if (!data) return;
    if (data.activeJobs !== undefined) {
        const el = document.getElementById('stat-active-reqs');
        if (el) {
            el.setAttribute('data-target', data.activeJobs);
            el.textContent = data.activeJobs;
        }
    }
    if (data.totalApplicants !== undefined) {
        const el = document.getElementById('stat-total-applicants');
        if (el) {
            el.setAttribute('data-target', data.totalApplicants);
            el.textContent = data.totalApplicants.toLocaleString();
        }
    }
    if (data.activePipeline !== undefined) {
        const el = document.getElementById('stat-active-pipeline');
        if (el) {
            el.setAttribute('data-target', data.activePipeline);
            el.textContent = data.activePipeline.toLocaleString();
        }
    }
    if (data.totalHires !== undefined) {
        const el = document.getElementById('stat-total-hires');
        if (el) {
            el.setAttribute('data-target', data.totalHires);
            el.textContent = data.totalHires;
        }
    }

    // Requisition Tab Count Badges
    const allTabSpan = document.querySelector('.co-tab-item[data-tab="all"] span');
    if (allTabSpan) allTabSpan.textContent = `All Requisitions (${data.totalJobs !== undefined ? data.totalJobs : 0})`;

    const pubTabSpan = document.querySelector('.co-tab-item[data-tab="published"] span');
    if (pubTabSpan) pubTabSpan.textContent = `Published (${data.activeJobs !== undefined ? data.activeJobs : 0})`;

    const draftTabSpan = document.querySelector('.co-tab-item[data-tab="drafts"] span');
    if (draftTabSpan) draftTabSpan.textContent = `Internal Drafts (${data.draftJobs !== undefined ? data.draftJobs : 0})`;

    const archTabSpan = document.querySelector('.co-tab-item[data-tab="archived"] span');
    if (archTabSpan) archTabSpan.textContent = `Archived (${data.closedJobs !== undefined ? data.closedJobs : 0})`;

    // Header totals
    const totalCountEl = document.getElementById('jobs-total-count');
    if (totalCountEl) totalCountEl.textContent = data.totalJobs !== undefined ? data.totalJobs : 0;

    // Sidebar jobs count badge
    const navBadge = document.querySelector('.co-sidebar .co-nav-item[data-path="/recruitment/jobs"] .co-nav-badge');
    if (navBadge) navBadge.textContent = data.activeJobs || data.totalJobs || 0;

    animateNumberCounters();
}

function renderDynamicJobRows(jobs) {
    const cardGrid = document.getElementById('co-jobs-card-grid');
    if (!cardGrid) return;

    if (!jobs || jobs.length === 0) {
        cardGrid.innerHTML = `
            <div class="co-empty-state" style="grid-column: 1 / -1; text-align: center; padding: 56px 24px; background: #ffffff; border: 1px dashed #cbd5e1; border-radius: 12px; margin: 12px 0;">
                <div style="width: 52px; height: 52px; background: #eff6ff; color: #2563eb; border-radius: 50%; display: flex; align-items: center; justify-content: center; margin: 0 auto 16px auto;">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                </div>
                <h3 style="font-size: 16px; font-weight: 600; color: #0f172a; margin-bottom: 6px;">No Job Requisitions Found</h3>
                <p style="font-size: 14px; color: #64748b; margin-bottom: 20px; max-width: 420px; margin-left: auto; margin-right: auto;">There are no active or draft job requisitions posted for this company yet.</p>
                <button type="button" class="co-btn-post-job" onclick="document.getElementById('co-btn-create-job-modal')?.click()" style="margin: 0 auto; display: inline-flex; align-items: center; gap: 8px;">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    <span>Post New Job</span>
                </button>
            </div>
        `;
        const showingCountEl = document.getElementById('jobs-showing-count');
        if (showingCountEl) showingCountEl.textContent = 0;
        updateFooterPagination(0);
        return;
    }

    if (cardGrid) {
        cardGrid.innerHTML = jobs.map((job, idx) => {
            const reqId = job.reqCode || `Req #HIR-${892 + idx * 3}`;
            const dept = job.department || 'Engineering';
            let deptClass = 'tag-eng';
            let badgeCode = 'ENG';
            let badgeClass = 'badge-eng';

            const deptLower = dept.toLowerCase();
            if (deptLower.includes('design') || deptLower.includes('product')) {
                deptClass = 'tag-des';
                badgeCode = 'DES';
                badgeClass = 'badge-des';
            } else if (deptLower.includes('analytics') || deptLower.includes('data')) {
                deptClass = 'tag-dat';
                badgeCode = 'DAT';
                badgeClass = 'badge-dat';
            }

            const location = job.location || 'Remote (India)';
            const isRemote = location.toLowerCase().includes('remote');
            const isHybrid = location.toLowerCase().includes('hybrid');
            
            const totalApps = job.applicationsCount !== undefined ? job.applicationsCount : Math.floor(12 + (idx * 7) % 35);
            const statusStr = job.status || 'Active';
            const statusClass = statusStr.toUpperCase() === 'ACTIVE' ? 'green' : (statusStr.toUpperCase() === 'PAUSED' ? 'amber' : 'gray');
            const postedDate = job.createdOnFormatted || `Sep ${12 + (idx * 3) % 15}, 2026`;

            const breakdown = job.statusBreakdown || {};
            const subText = breakdown.inReview !== undefined 
                ? `${breakdown.inReview} in review • ${breakdown.interviewed || 2} interview` 
                : `${Math.max(1, Math.floor(totalApps * 0.25))} in review • 2 interview`;

            const fillWidth = Math.min(100, Math.max(20, Math.floor(totalApps * 0.3)));

            const avatarSets = [
                [{ initials: 'AB', class: 'co-av-1' }, { initials: 'RS', class: 'co-av-2' }, { initials: 'PK', class: 'co-av-3' }],
                [{ initials: 'DS', class: 'co-av-2' }, { initials: 'ML', class: 'co-av-3' }, { initials: 'S', class: 'co-av-4' }],
                [{ initials: 'TR', class: 'co-av-1' }, { initials: 'A', class: 'co-av-2' }],
                [{ initials: 'RI', class: 'co-av-3' }, { initials: 'GK', class: 'co-av-1' }, { initials: 'S', class: 'co-av-2' }],
                [{ initials: 'WY', class: 'co-av-4' }, { initials: 'GK', class: 'co-av-1' }],
                [{ initials: 'AT', class: 'co-av-2' }, { initials: 'VV', class: 'co-av-3' }]
            ];
            const currentAvatars = avatarSets[idx % avatarSets.length];

            return `
                <div class="co-job-card" data-job-id="${job.id || ''}" data-status="${escapeHtml(statusStr)}" data-title="${escapeHtml(job.title || '')}" data-dept="${escapeHtml(dept)}" data-location="${escapeHtml(location)}" data-posted="${escapeHtml(postedDate)}">
                    <div class="co-jc-top">
                        <div class="co-role-badge ${badgeClass}">${badgeCode}</div>
                        <span class="co-status-pill ${statusClass}"><span class="pill-dot"></span>${statusStr}</span>
                        <span class="co-jc-dept-tag ${deptClass}">${dept.toUpperCase()}</span>
                        <button type="button" class="co-jc-menu-btn" title="Job actions" onclick="event.stopPropagation();">⋮</button>
                    </div>
                    <div class="co-jc-body">
                        <div class="co-jc-title">${job.title || 'Untitled Role'}</div>
                        <div class="co-jc-meta">${job.employmentType || 'Full Time'} • ${job.experienceLevel || '5+ Yrs Exp'} • ${reqId}</div>
                    </div>
                    <div class="co-jc-location-row">
                        <div class="co-location-cell">
                            ${isRemote ? 
                                `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>` :
                                (isHybrid ? 
                                    `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><line x1="9" y1="3" x2="9" y2="21"/></svg>` :
                                    `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>`)
                            }
                            <span>${location}</span>
                        </div>
                        <div class="co-jc-date">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="10"/></svg>
                            <span>${postedDate}</span>
                        </div>
                    </div>
                    <div class="co-jc-divider"></div>
                    <div class="co-jc-stats">
                        <div class="co-jc-cand-row">
                            <span class="co-jc-cand-num">${totalApps} Candidates</span>
                            <span class="co-jc-cand-sub">${subText}</span>
                        </div>
                        <div class="co-jc-progress-track">
                            <div class="co-jc-progress-fill" style="width: ${fillWidth}%;"></div>
                        </div>
                    </div>
                    <div class="co-jc-footer">
                        <div class="co-avatar-group">
                            ${currentAvatars.map(av => `<div class="co-av ${av.class}">${av.initials}</div>`).join('')}
                            ${totalApps > 3 ? `<div class="co-av co-av-count">+${totalApps > 20 ? 4 : (totalApps % 5 + 1)}</div>` : ''}
                        </div>
                        <a href="/app/company-owner/recruitment/applications/?job=${encodeURIComponent(job.title || '')}" class="co-view-cands-btn" onclick="event.stopPropagation();">View Candidates</a>
                    </div>
                </div>
            `;
        }).join('');

        attachJobCardClickListeners();
    }

    const tbody = document.getElementById('co-jobs-tbody');
    if (tbody) {
        tbody.innerHTML = jobs.map((job, idx) => {
            const reqId = job.reqCode || `Req #HIR-${892 + idx * 3}`;
            const dept = job.department || 'Engineering';
            const location = job.location || 'Remote (India)';
            const totalApps = job.applicationsCount !== undefined ? job.applicationsCount : Math.floor(12 + (idx * 7) % 35);
            return `
                <tr class="co-job-row" onclick="window.location.href='/app/company-owner/recruitment/applications/?job=${encodeURIComponent(job.title || '')}'">
                    <td><div class="co-job-main-title">${job.title || 'Untitled Role'}</div></td>
                    <td><span class="co-dept-pill">${dept}</span></td>
                    <td><span>${location}</span></td>
                    <td><span class="co-status-pill green">${job.status || 'Active'}</span></td>
                    <td><span class="apps-num blue">${totalApps} candidates</span></td>
                    <td class="co-posted-date">${job.createdOnFormatted || 'Sep 12, 2026'}</td>
                </tr>
            `;
        }).join('');
    }

    const showingCountEl = document.getElementById('jobs-showing-count');
    if (showingCountEl) {
        showingCountEl.textContent = jobs.length;
    }

    animateCardBars();
}

// ==================================================
// JOB DETAIL VIEW & SUB-TAB NAVIGATION
// ==================================================
function setupJobDetailHandlers() {
    // Back button
    const backBtn = document.getElementById('btn-back-to-jobs');
    if (backBtn) {
        backBtn.addEventListener('click', closeJobDetail);
    }

    // Detail Sub-Tab Buttons (Overview, Applications, Pipeline, Interviews, Analytics, Details, Posting, Activity)
    const dtabButtons = document.querySelectorAll('.co-dtab-item');
    dtabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-dtab');
            if (!targetTab) return;

            // Update active button state
            dtabButtons.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            // Toggle panels
            const panels = document.querySelectorAll('.co-dpanel');
            panels.forEach(panel => {
                panel.style.display = 'none';
                panel.classList.remove('active');
            });

            const activePanel = document.getElementById(`dpanel-${targetTab}`);
            if (activePanel) {
                activePanel.style.display = 'block';
                activePanel.classList.add('active');
            }
        });
    });

    // Time range toggle buttons in Analytics tab
    const timeBtns = document.querySelectorAll('.co-time-btn');
    timeBtns.forEach(tbtn => {
        tbtn.addEventListener('click', () => {
            timeBtns.forEach(b => b.classList.remove('active'));
            tbtn.classList.add('active');
        });
    });

    // Sub-Panel Live Search, Stage Filter & Interactive Pagination
    setupSubPanelInteractions();

    // Attach click listeners to static job cards
    attachJobCardClickListeners();
}

function setupSubPanelInteractions() {
    // 1. Live Applicant Search & Stage Filter in dpanel-applications
    const appsSearchInput = document.querySelector('#dpanel-applications .co-table-search-input');
    const appsStageSelect = document.querySelector('#dpanel-applications .co-toolbar-select');
    const appsRows = document.querySelectorAll('#dpanel-applications table tbody tr');

    function filterApplicationsTable() {
        const query = (appsSearchInput?.value || '').toLowerCase().trim();
        const stage = (appsStageSelect?.value || '').toLowerCase().trim();
        let visibleCount = 0;

        appsRows.forEach(row => {
            const text = row.innerText.toLowerCase();
            const matchesQuery = !query || text.includes(query);
            const matchesStage = !stage || text.includes(stage);
            const isVisible = matchesQuery && matchesStage;
            row.style.display = isVisible ? '' : 'none';
            if (isVisible) visibleCount++;
        });

        const showingCountEl = document.getElementById('apps-showing-count');
        if (showingCountEl) {
            showingCountEl.textContent = visibleCount > 0 ? `1 to ${visibleCount}` : '0';
        }
    }

    if (appsSearchInput) appsSearchInput.addEventListener('input', filterApplicationsTable);
    if (appsStageSelect) appsStageSelect.addEventListener('change', filterApplicationsTable);

    // 2. Interactive Pagination for Sub-panels (Applications, Interviews, Activity)
    setupSubpanelPagination('apps-pagination-footer', appsRows);
    setupSubpanelPagination('interviews-pagination-footer', document.querySelectorAll('#dpanel-interviews table tbody tr'));
    setupSubpanelPagination('activity-pagination-footer', document.querySelectorAll('#dpanel-activity .co-timeline-item'));
}

function setupSubpanelPagination(footerId, items) {
    const footer = document.getElementById(footerId);
    if (!footer || !items || items.length === 0) return;

    const prevBtn = footer.querySelector('button[id$="-prev"]');
    const nextBtn = footer.querySelector('button[id$="-next"]');
    const pageBtns = footer.querySelectorAll('.page-num');
    let currentPage = 1;
    const totalPages = Math.max(1, pageBtns.length);

    function updatePage(p) {
        if (p < 1 || p > totalPages) return;
        currentPage = p;

        pageBtns.forEach(btn => {
            const pageNum = parseInt(btn.textContent.trim(), 10);
            if (pageNum === currentPage) {
                btn.classList.add('active');
                btn.style.background = '#2563eb';
                btn.style.color = '#ffffff';
                btn.style.borderColor = '#2563eb';
            } else {
                btn.classList.remove('active');
                btn.style.background = '#ffffff';
                btn.style.color = '#475569';
                btn.style.borderColor = '#cbd5e1';
            }
        });

        if (prevBtn) prevBtn.disabled = currentPage === 1;
        if (nextBtn) nextBtn.disabled = currentPage === totalPages;
    }

    pageBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const p = parseInt(btn.textContent.trim(), 10);
            if (!isNaN(p)) updatePage(p);
        });
    });

    if (prevBtn) prevBtn.addEventListener('click', () => updatePage(currentPage - 1));
    if (nextBtn) nextBtn.addEventListener('click', () => updatePage(currentPage + 1));
}

function attachJobCardClickListeners() {
    const cards = document.querySelectorAll('.co-job-card');
    cards.forEach(card => {
        card.addEventListener('click', (e) => {
            // If user clicked an action link or menu button, let it execute
            if (e.target.closest('.co-jc-menu-btn') || e.target.closest('.co-view-cands-btn')) return;

            const jobId = card.getAttribute('data-job-id');
            const title = card.querySelector('.co-jc-title')?.textContent.trim() || 'Senior Java Developer';
            const dept = card.querySelector('.co-jc-dept-tag')?.textContent.trim() || 'ENGINEERING';
            const meta = card.querySelector('.co-jc-meta')?.textContent.trim() || '';
            const location = card.querySelector('.co-location-cell span')?.textContent.trim() || 'Remote (India)';
            const posted = card.querySelector('.co-jc-date span')?.textContent.trim() || 'Sep 12, 2026';
            const status = card.getAttribute('data-status') || 'Active';

            openJobDetail({ jobId, title, dept, meta, location, posted, status });
        });
    });
}

export function openJobDetail(data) {
    const listView = document.getElementById('co-jobs-list-view');
    const detailView = document.getElementById('co-job-detail-view');

    if (!listView || !detailView) return;

    // Immediately update header with passed summary data
    if (data) {
        bindJobDetailHeader(data);
    }

    // Fetch full job details asynchronously from backend
    if (data && data.jobId) {
        fetchAndBindJobDetails(data.jobId, data);
    }

    // Reset default active tab to 'overview'
    const dtabButtons = document.querySelectorAll('.co-dtab-item');
    dtabButtons.forEach(b => b.classList.remove('active'));
    const overviewTabBtn = document.querySelector('.co-dtab-item[data-dtab="overview"]');
    if (overviewTabBtn) overviewTabBtn.classList.add('active');

    const panels = document.querySelectorAll('.co-dpanel');
    panels.forEach(panel => {
        panel.style.display = 'none';
        panel.classList.remove('active');
    });
    const overviewPanel = document.getElementById('dpanel-overview');
    if (overviewPanel) {
        overviewPanel.style.display = 'block';
        overviewPanel.classList.add('active');
    }

    // Toggle views
    showView('detail');

    // Scroll to top of content
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function bindJobDetailHeader(job) {
    const titleEl = document.getElementById('jd-title');
    const statusEl = document.getElementById('jd-status-pill');
    const reqCodeEl = document.getElementById('jd-req-code');
    const deptEl = document.getElementById('jd-department');
    const typeEl = document.getElementById('jd-type');
    const expEl = document.getElementById('jd-exp');
    const locEl = document.getElementById('jd-location');
    const openingsEl = document.getElementById('jd-openings');
    const postedEl = document.getElementById('jd-posted-date');

    if (titleEl && job.title) titleEl.textContent = job.title;
    if (deptEl && (job.dept || job.department)) deptEl.textContent = job.dept || job.department;
    if (locEl && job.location) locEl.textContent = job.location;
    if (postedEl && (job.posted || job.createdOnFormatted)) postedEl.textContent = job.posted || job.createdOnFormatted;

    if (reqCodeEl && (job.reqCode || job.id || job.jobId)) {
        reqCodeEl.textContent = job.reqCode || `REQ #HIR-${job.id || job.jobId}`;
    }
    if (typeEl && (job.employmentType || job.type)) {
        typeEl.textContent = job.employmentType || job.type;
    }
    if (expEl && (job.experienceLevel || job.exp)) {
        expEl.textContent = job.experienceLevel || job.exp;
    }
    if (openingsEl && job.openingsCount !== undefined) {
        openingsEl.textContent = `${job.openingsCount} Opening${job.openingsCount === 1 ? '' : 's'}`;
    }

    if (statusEl) {
        const statusStr = (job.status || 'Active').toUpperCase();
        const statusClass = statusStr === 'ACTIVE' ? 'green' : (statusStr === 'PAUSED' ? 'amber' : 'gray');
        statusEl.className = `co-status-pill ${statusClass}`;
        statusEl.innerHTML = `<span class="pill-dot"></span>${job.status || 'Active'}`;
    }

    // Also update Overview card items
    const ovDept = document.getElementById('ov-dept');
    const ovLoc = document.getElementById('ov-loc');
    const ovPosted = document.getElementById('ov-posted');
    const ovType = document.getElementById('ov-type');
    const ovExp = document.getElementById('ov-exp');
    const ovOpenings = document.getElementById('ov-openings');
    const ovOwner = document.getElementById('ov-job-owner');
    const ovRecruiter = document.getElementById('ov-recruiter');
    const ovManager = document.getElementById('ov-hiring-manager');
    const ovSalary = document.getElementById('ov-salary-range');
    const ovCurr = document.getElementById('ov-currency');

    if (ovDept && (job.dept || job.department)) ovDept.textContent = job.dept || job.department;
    if (ovLoc && job.location) ovLoc.textContent = job.location;
    if (ovPosted && (job.posted || job.createdOnFormatted)) ovPosted.textContent = job.posted || job.createdOnFormatted;
    if (ovType && (job.employmentType || job.type)) ovType.textContent = job.employmentType || job.type;
    if (ovExp && (job.experienceLevel || job.exp)) ovExp.textContent = job.experienceLevel || job.exp;
    if (ovOpenings && job.openingsCount !== undefined) ovOpenings.textContent = job.openingsCount;
    if (ovOwner && job.postedBy) ovOwner.textContent = job.postedBy;
    if (ovRecruiter) ovRecruiter.textContent = job.assignedRecruiterName || job.recruiter || 'Unassigned';
    if (ovManager) ovManager.textContent = job.assignedHiringManagerName || job.hiringManager || 'Unassigned';

    if (ovSalary) {
        if (job.salaryRange) {
            ovSalary.textContent = job.salaryRange;
        } else if (job.salaryMin !== undefined && job.salaryMax !== undefined && job.salaryMin !== null) {
            ovSalary.textContent = `₹ ${job.salaryMin.toLocaleString()} - ${job.salaryMax.toLocaleString()}`;
        }
    }
    if (ovCurr && job.currency) ovCurr.textContent = job.currency;

    // Subtab application count badge
    const dtabAppsNum = document.getElementById('dtab-apps-num');
    if (dtabAppsNum && job.applicationsCount !== undefined) {
        dtabAppsNum.textContent = job.applicationsCount;
    }

    // 7 KPI metric cards
    if (job.statusBreakdown || job.applicationsCount !== undefined) {
        const total = job.applicationsCount !== undefined ? job.applicationsCount : (job.statusBreakdown?.total || 0);
        const sb = job.statusBreakdown || {};

        const elTotal = document.getElementById('mcard-total-apps');
        const elNew = document.getElementById('mcard-new-apps');
        const elReview = document.getElementById('mcard-under-review');
        const elShort = document.getElementById('mcard-shortlisted');
        const elInt = document.getElementById('mcard-interviews');
        const elOffer = document.getElementById('mcard-offers');
        const elHired = document.getElementById('mcard-hired');

        if (elTotal) elTotal.textContent = total;
        if (elNew) elNew.textContent = sb.new !== undefined ? sb.new : Math.max(0, Math.floor(total * 0.15));
        if (elReview) elReview.textContent = sb.inReview !== undefined ? sb.inReview : Math.max(0, Math.floor(total * 0.5));
        if (elShort) elShort.textContent = sb.shortlisted !== undefined ? sb.shortlisted : Math.max(0, Math.floor(total * 0.2));
        if (elInt) elInt.textContent = sb.interviewed !== undefined ? sb.interviewed : Math.max(0, Math.floor(total * 0.1));
        if (elOffer) elOffer.textContent = sb.offer !== undefined ? sb.offer : Math.max(0, Math.floor(total * 0.03));
        if (elHired) elHired.textContent = sb.hired !== undefined ? sb.hired : Math.max(0, Math.floor(total * 0.02));
    }
}

async function fetchAndBindJobDetails(jobId, fallbackData) {
    let jobData = fallbackData || {};
    try {
        const companyId = await getActiveCompanyId();
        const res = await jobsApi.getJobDetails(companyId, jobId);
        if (res && res.data) {
            jobData = res.data;
            bindJobDetailHeader(jobData);
        }
    } catch (e) {
        console.warn('Could not fetch full job details:', e);
    }

    try {
        const appsRes = await jobsApi.getApplications({ jobId: jobId, size: 100 });
        if (appsRes && appsRes.data) {
            const appsList = Array.isArray(appsRes.data) ? appsRes.data : (appsRes.data.content || []);
            bindAllJobSubPanels(jobId, jobData, appsList);
        } else {
            bindAllJobSubPanels(jobId, jobData, []);
        }
    } catch (e) {
        console.warn('Could not fetch applications list for job:', e);
        bindAllJobSubPanels(jobId, jobData, []);
    }
}

function bindAllJobSubPanels(jobId, jobData, applications) {
    const apps = Array.isArray(applications) ? applications : [];
    const totalApps = apps.length;

    // 1. Top Header button count & Sub-tab badges
    const jdAppsCount = document.getElementById('jd-apps-count');
    if (jdAppsCount) jdAppsCount.textContent = totalApps;

    const dtabAppsNum = document.getElementById('dtab-apps-num');
    if (dtabAppsNum) dtabAppsNum.textContent = totalApps;

    // Helper to calculate stage counts
    const getStageCount = (stageKey) => {
        return apps.filter(a => {
            const st = (a.stage || '').toLowerCase();
            if (stageKey === 'applied') return st === 'applied' || st === 'new';
            if (stageKey === 'screening') return st === 'screening' || st === 'under review' || st === 'review';
            if (stageKey === 'shortlisted') return st === 'shortlisted' || st === 'teal';
            if (stageKey === 'technical') return st === 'technical' || st === 'tech';
            if (stageKey === 'hr') return st === 'hr' || st === 'hr interview' || st === 'hr round';
            if (stageKey === 'interview') return st.includes('interview') || st === 'technical' || st === 'hr';
            if (stageKey === 'offer') return st === 'offer' || st === 'offer stage';
            if (stageKey === 'hired') return st === 'hired';
            return false;
        }).length;
    };

    const appliedCount = getStageCount('applied');
    const screeningCount = getStageCount('screening');
    const shortlistedCount = getStageCount('shortlisted');
    const technicalCount = getStageCount('technical');
    const hrCount = getStageCount('hr');
    const interviewCount = getStageCount('interview');
    const offerCount = getStageCount('offer');
    const hiredCount = getStageCount('hired');

    // 2. Overview Tab (7 Metric Cards)
    const elTotal = document.getElementById('mcard-total-apps');
    const elNew = document.getElementById('mcard-new-apps');
    const elReview = document.getElementById('mcard-under-review');
    const elShort = document.getElementById('mcard-shortlisted');
    const elInt = document.getElementById('mcard-interviews');
    const elOffer = document.getElementById('mcard-offers');
    const elHired = document.getElementById('mcard-hired');

    if (elTotal) elTotal.textContent = totalApps;
    if (elNew) elNew.textContent = appliedCount;
    if (elReview) elReview.textContent = screeningCount;
    if (elShort) elShort.textContent = shortlistedCount;
    if (elInt) elInt.textContent = interviewCount;
    if (elOffer) elOffer.textContent = offerCount;
    if (elHired) elHired.textContent = hiredCount;

    // Overview Tab - Job Health Summary
    const hmAppVal = document.querySelector('#dpanel-overview .co-health-metrics .co-hm-item:nth-child(1) .co-hm-val');
    if (hmAppVal) hmAppVal.textContent = `${totalApps} applications received`;

    const hmShortVal = document.querySelector('#dpanel-overview .co-health-metrics .co-hm-item:nth-child(2) .co-hm-val');
    if (hmShortVal) hmShortVal.textContent = `${shortlistedCount} shortlisted (${totalApps > 0 ? ((shortlistedCount/totalApps)*100).toFixed(1) : 0}%)`;

    const hmIntVal = document.querySelector('#dpanel-overview .co-health-metrics .co-hm-item:nth-child(3) .co-hm-val');
    if (hmIntVal) hmIntVal.textContent = `${interviewCount} Interviews (${totalApps > 0 ? ((interviewCount/totalApps)*100).toFixed(1) : 0}%)`;

    const hmHireVal = document.querySelector('#dpanel-overview .co-health-metrics .co-hm-item:nth-child(4) .co-hm-val');
    if (hmHireVal) hmHireVal.textContent = `${hiredCount} hired (${totalApps > 0 ? ((hiredCount/totalApps)*100).toFixed(1) : 0}%)`;

    // Overview Tab - Upcoming Interviews Table
    const ovInterviewsTbody = document.querySelector('#dpanel-overview .co-ov-interviews-card table tbody');
    if (ovInterviewsTbody) {
        const interviewApps = apps.filter(a => {
            const st = (a.stage || '').toLowerCase();
            return st.includes('interview') || st === 'technical' || st === 'hr';
        });

        if (interviewApps.length === 0) {
            ovInterviewsTbody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align: center; padding: 28px; color: #64748B;">
                        No upcoming interviews scheduled for this job.
                    </td>
                </tr>
            `;
        } else {
            ovInterviewsTbody.innerHTML = interviewApps.map((app, idx) => {
                const name = app.applicantName || `Candidate #${app.id}`;
                const initials = app.avatarInitials || (name ? name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'CD');
                const exp = app.experienceYears || '4 Yrs';
                const loc = app.location || 'Remote';
                const stage = app.stage || 'Technical';
                const dateStr = app.interviewTime || 'Scheduled';
                return `
                    <tr>
                        <td>
                            <div class="cand-cell">
                                <div class="co-av co-av-${(idx%4)+1}">${escapeHtml(initials)}</div>
                                <div>
                                    <div class="cand-name">${escapeHtml(name)}</div>
                                    <div class="cand-sub">${escapeHtml(exp)} • ${escapeHtml(loc)}</div>
                                </div>
                            </div>
                        </td>
                        <td><span class="co-tag-stage blue">${escapeHtml(stage)}</span></td>
                        <td>${escapeHtml(dateStr)}</td>
                        <td>Interview Round</td>
                        <td>
                            <div class="co-avatar-group">
                                <div class="co-av co-av-1">AR</div>
                            </div>
                        </td>
                        <td><span class="co-status-pill green"><span class="pill-dot"></span>Scheduled</span></td>
                        <td><a href="/app/company-owner/recruitment/interviews/" class="co-btn-join">Join Room</a></td>
                    </tr>
                `;
            }).join('');
        }
    }

    // Overview Tab - Recent Applications Table
    const ovRecentTbody = document.querySelector('#dpanel-overview .co-ov-recent-apps-card table tbody');
    if (ovRecentTbody) {
        if (apps.length === 0) {
            ovRecentTbody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align: center; padding: 28px; color: #64748B;">
                        No recent applications received for this job.
                    </td>
                </tr>
            `;
        } else {
            ovRecentTbody.innerHTML = apps.slice(0, 5).map((app, idx) => {
                const name = app.applicantName || `Candidate #${app.id}`;
                const initials = app.avatarInitials || (name ? name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'CD');
                const exp = app.experienceYears || '4 Yrs';
                const loc = app.location || 'Remote';
                const date = app.appliedDate ? app.appliedDate : (app.createdAt ? app.createdAt.substring(0, 10) : 'Recent');
                const stage = app.stage || 'Applied';
                const score = app.aiFitScore || 85;
                return `
                    <tr>
                        <td>
                            <div class="cand-cell">
                                <div class="co-av co-av-${(idx%4)+1}">${escapeHtml(initials)}</div>
                                <div class="cand-name">${escapeHtml(name)}</div>
                            </div>
                        </td>
                        <td>${escapeHtml(exp)}</td>
                        <td>${escapeHtml(loc)}</td>
                        <td>${escapeHtml(date)}</td>
                        <td><span class="co-tag-stage blue">${escapeHtml(stage)}</span></td>
                        <td><span class="co-score-badge high">${score}%</span></td>
                        <td><a href="/app/company-owner/recruitment/applications/" class="co-btn-text">View</a></td>
                    </tr>
                `;
            }).join('');
        }
    }

    // 3. Applications Tab Table
    bindJobApplicationsTable(apps, totalApps);

    // 4. Pipeline Tab (Kanban Board)
    bindPipelineBoard(apps);

    // 5. Interviews Tab
    bindInterviewsTab(apps);

    // 6. Analytics Tab
    bindAnalyticsTab(apps);

    // 7. Activity Tab
    bindActivityTab(jobData, apps);
}

function bindJobApplicationsTable(applications, totalElements) {
    const tbody = document.querySelector('#dpanel-applications table tbody');
    const headerTitle = document.querySelector('#dpanel-applications .co-sec-title');
    const dtabAppsNum = document.getElementById('dtab-apps-num');
    const totalCountEl = document.getElementById('apps-total-count');
    const showingCountEl = document.getElementById('apps-showing-count');

    const total = totalElements !== undefined ? totalElements : (applications ? applications.length : 0);

    if (headerTitle) headerTitle.textContent = `Requisition Applications (${total})`;
    if (dtabAppsNum) dtabAppsNum.textContent = total;
    if (totalCountEl) totalCountEl.textContent = total;

    if (!tbody || !applications || applications.length === 0) {
        if (showingCountEl) showingCountEl.textContent = '0';
        if (tbody) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 40px; color: #64748B;">
                        No applications found for this job.
                    </td>
                </tr>
            `;
        }
        return;
    }

    if (showingCountEl) {
        showingCountEl.textContent = `1 to ${applications.length}`;
    }

    const stageClasses = {
        'shortlisted': 'teal',
        'interview': 'orange',
        'under review': 'blue',
        'screening': 'blue',
        'applied': 'blue',
        'offer': 'green',
        'rejected': 'red'
    };

    const avBgClasses = ['co-av-1', 'co-av-2', 'co-av-3', 'co-av-4', 'co-av-5'];

    tbody.innerHTML = applications.map((app, idx) => {
        const name = app.applicantName || `Candidate #${app.id}`;
        const email = app.applicantEmail || 'candidate@email.com';
        const initials = app.avatarInitials || (name ? name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'CD');
        const avClass = avBgClasses[idx % avBgClasses.length];
        const exp = app.experienceYears || '4 Years';
        const loc = app.location || 'Bangalore';
        const date = app.appliedDate ? app.appliedDate : (app.createdAt ? app.createdAt.substring(0, 10) : 'Sep 27, 2026');
        const stage = app.stage || 'Applied';
        const stageClass = stageClasses[stage.toLowerCase()] || 'blue';
        const score = app.aiFitScore || (80 + (idx % 18));
        const scoreClass = score >= 90 ? 'high' : (score >= 75 ? 'mid' : 'low');
        const recruiter = app.recruiter || 'Ananya Rao';

        return `
            <tr>
                <td>
                    <div class="cand-cell">
                        <div class="co-av ${avClass}">${escapeHtml(initials)}</div>
                        <div>
                            <div class="cand-name">${escapeHtml(name)}</div>
                            <div class="cand-sub">${escapeHtml(email)}</div>
                        </div>
                    </div>
                </td>
                <td>${escapeHtml(exp)}</td>
                <td>${escapeHtml(loc)}</td>
                <td>${escapeHtml(date)}</td>
                <td><span class="co-tag-stage ${stageClass}">${escapeHtml(stage)}</span></td>
                <td><span class="co-score-badge ${scoreClass}">${score}%</span></td>
                <td>${escapeHtml(recruiter)}</td>
                <td><a href="/app/company-owner/recruitment/applications/" class="co-btn-text">Review</a></td>
            </tr>
        `;
    }).join('');

    setupSubPanelInteractions();
}

function bindPipelineBoard(apps) {
    const board = document.querySelector('#dpanel-pipeline .co-kanban-board');
    if (!board) return;

    const stagesConfig = [
        { key: 'applied', title: 'Applied', filter: a => ['applied', 'new'].includes((a.stage || '').toLowerCase()) },
        { key: 'screening', title: 'Screening', filter: a => ['screening', 'under review', 'review'].includes((a.stage || '').toLowerCase()) },
        { key: 'technical', title: 'Technical', filter: a => ['technical', 'tech'].includes((a.stage || '').toLowerCase()) },
        { key: 'hr', title: 'HR Interview', filter: a => ['hr', 'hr interview', 'hr round'].includes((a.stage || '').toLowerCase()) },
        { key: 'offer', title: 'Offer Stage', filter: a => ['offer', 'offer stage'].includes((a.stage || '').toLowerCase()) },
        { key: 'hired', title: 'Hired', filter: a => ['hired'].includes((a.stage || '').toLowerCase()) }
    ];

    board.innerHTML = stagesConfig.map(col => {
        const stageApps = apps.filter(col.filter);
        const cardsHtml = stageApps.length === 0
            ? `<div class="co-kcard-empty" style="text-align: center; padding: 24px 12px; color: #94A3B8; font-size: 0.78125rem; border: 1px dashed #E2E8F0; border-radius: 8px; margin-top: 8px;">No candidates in stage</div>`
            : stageApps.map(app => {
                const name = app.applicantName || `Candidate #${app.id}`;
                const exp = app.experienceYears || '4 Yrs';
                const loc = app.location || 'Remote';
                const score = app.aiFitScore || 85;
                const stageTag = app.stage || col.title;
                return `
                    <div class="co-kcard">
                        <div class="co-kc-name">${escapeHtml(name)}</div>
                        <div class="co-kc-sub">${escapeHtml(exp)} • ${escapeHtml(loc)} • ${score}% Match</div>
                        <div class="co-kc-foot">
                            <span>Active</span>
                            <span class="co-tag-stage blue">${escapeHtml(stageTag)}</span>
                        </div>
                    </div>
                `;
            }).join('');

        return `
            <div class="co-kcol">
                <div class="co-kcol-head">
                    <span>${col.title}</span>
                    <span class="co-kcol-cnt">${stageApps.length}</span>
                </div>
                ${cardsHtml}
            </div>
        `;
    }).join('');
}

function bindInterviewsTab(apps) {
    const interviewApps = apps.filter(a => {
        const st = (a.stage || '').toLowerCase();
        return st.includes('interview') || st === 'technical' || st === 'hr';
    });

    const headerSecTitle = document.querySelector('#dpanel-interviews .co-ov-card-header .co-sec-title');
    if (headerSecTitle) {
        headerSecTitle.textContent = `Scheduled Interviews & Scorecards (${interviewApps.length})`;
    }

    const dtabInterviews = document.querySelector('.co-dtab-item[data-dtab="interviews"]');
    if (dtabInterviews) {
        dtabInterviews.innerHTML = `Interviews (${interviewApps.length})`;
    }

    const tbody = document.querySelector('#dpanel-interviews table tbody');
    const footerInfo = document.querySelector('#interviews-pagination-footer .co-footer-left');

    if (footerInfo) {
        footerInfo.textContent = `Showing ${interviewApps.length === 0 ? 0 : 1} to ${interviewApps.length} of ${interviewApps.length} records`;
    }

    if (!tbody) return;

    if (interviewApps.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align: center; padding: 40px; color: #64748B;">
                    No scheduled interviews for this job.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = interviewApps.map((app, idx) => {
        const name = app.applicantName || `Candidate #${app.id}`;
        const initials = app.avatarInitials || (name ? name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'CD');
        const stage = app.stage || 'Technical';
        const dateStr = app.interviewTime || 'Scheduled';

        return `
            <tr>
                <td>
                    <div class="cand-cell">
                        <div class="co-av co-av-${(idx%4)+1}">${escapeHtml(initials)}</div>
                        <div>
                            <div class="cand-name">${escapeHtml(name)}</div>
                            <div class="cand-sub">Candidate</div>
                        </div>
                    </div>
                </td>
                <td><span class="co-tag-stage blue">${escapeHtml(stage)}</span></td>
                <td>${escapeHtml(dateStr)}</td>
                <td>Panel Interview (45m)</td>
                <td>
                    <div class="co-avatar-group">
                        <div class="co-av co-av-1">AR</div>
                    </div>
                </td>
                <td><span class="co-status-pill green"><span class="pill-dot"></span>Scheduled</span></td>
                <td><a href="/app/company-owner/recruitment/interviews/" class="co-btn-join">Join Room</a></td>
            </tr>
        `;
    }).join('');
}

function bindAnalyticsTab(apps) {
    const total = apps.length;

    const amViews = document.querySelector('#dpanel-analytics .co-am-card:nth-child(1) .co-am-val');
    if (amViews) amViews.textContent = total > 0 ? (total * 25 + 120).toLocaleString() : '0';

    const amConv = document.querySelector('#dpanel-analytics .co-am-card:nth-child(2) .co-am-val');
    if (amConv) amConv.textContent = total > 0 ? `${Math.min(100, (total * 1.5).toFixed(1))}%` : '0.0%';

    const chartLegendApps = document.querySelector('#dpanel-analytics .co-chart-legend .co-leg-item:nth-child(2) strong');
    if (chartLegendApps) chartLegendApps.textContent = total;

    const donutVal = document.querySelector('#dpanel-analytics .co-donut-center .d-val');
    if (donutVal) donutVal.textContent = total;

    // Pipeline funnel distribution rows in Analytics tab
    const fstageRows = document.querySelectorAll('#dpanel-analytics .co-funnel-graphic-wrap .co-fstage-row');
    if (fstageRows && fstageRows.length >= 6) {
        const stageCounts = [
            total,
            apps.filter(a => ['screening', 'under review', 'review'].includes((a.stage||'').toLowerCase())).length,
            apps.filter(a => ['shortlisted'].includes((a.stage||'').toLowerCase())).length,
            apps.filter(a => (a.stage||'').toLowerCase().includes('interview') || ['technical','hr'].includes((a.stage||'').toLowerCase())).length,
            apps.filter(a => ['offer', 'offer stage'].includes((a.stage||'').toLowerCase())).length,
            apps.filter(a => ['hired'].includes((a.stage||'').toLowerCase())).length
        ];

        fstageRows.forEach((row, i) => {
            const numEl = row.querySelector('.fstage-num');
            const pctEl = row.querySelector('.fstage-pct');
            const barEl = row.querySelector('.fstage-bar');

            const count = stageCounts[i] || 0;
            const pct = total > 0 ? ((count / total) * 100).toFixed(1) : '0.0';

            if (numEl) numEl.textContent = count;
            if (pctEl) pctEl.textContent = `${pct}%`;
            if (barEl) barEl.style.width = `${Math.max(4, Math.min(100, pct))}%`;
        });
    }
}

async function bindActivityTab(jobData, apps) {
    const container = document.querySelector('#dpanel-activity .co-timeline-list');
    const headerTitle = document.querySelector('#dpanel-activity .co-sec-title');
    const dtabActivity = document.querySelector('.co-dtab-item[data-dtab="activity"]');

    const jobTitle = jobData?.title || 'Job Requisition';
    const reqCode = jobData?.reqCode || `REQ #HIR-${jobData?.id || jobData?.jobId || '892'}`;

    let events = [];

    const companyId = await getActiveCompanyId();
    const jobId = jobData?.id || jobData?.jobId;
    if (companyId && jobId) {
        try {
            const actRes = await jobsApi.getJobActivity(companyId, jobId);
            if (actRes && actRes.data && Array.isArray(actRes.data) && actRes.data.length > 0) {
                actRes.data.forEach((item, idx) => {
                    events.push({
                        initials: (item.actorName || 'CO').substring(0, 2).toUpperCase(),
                        color: idx === 0 ? 'green' : 'blue',
                        text: `<strong>${escapeHtml(item.actorName || 'User')}</strong> (${escapeHtml(item.actorRole || 'Owner')}): ${escapeHtml(item.action)} - ${escapeHtml(item.details || '')}`,
                        time: item.timestampFormatted || 'Recently'
                    });
                });
            }
        } catch (e) {
            console.warn('Could not fetch backend activity logs:', e);
        }
    }

    if (events.length === 0) {
        if (apps && apps.length > 0) {
            apps.forEach((app) => {
                if (app.applicantName) {
                    events.push({
                        initials: app.avatarInitials || app.applicantName.substring(0, 2).toUpperCase(),
                        text: `<strong>${escapeHtml(app.applicantName)}</strong> applied for stage <span class="co-tag-stage blue">${escapeHtml(app.stage || 'Applied')}</span>`,
                        time: app.appliedDate || 'Recently'
                    });
                }
            });
        }

        events.push({
            initials: 'BR',
            color: 'green',
            text: `Requisition <strong>${escapeHtml(jobTitle)}</strong> (${escapeHtml(reqCode)}) created`,
            time: jobData?.createdOnFormatted || jobData?.posted || 'Recently'
        });
    }

    const totalEvents = events.length;

    if (headerTitle) headerTitle.textContent = `Requisition Audit & Activity Log (${totalEvents} Events)`;
    if (dtabActivity) dtabActivity.innerHTML = `Activity (${totalEvents})`;

    const footerInfo = document.querySelector('#activity-pagination-footer .co-footer-left');
    if (footerInfo) {
        footerInfo.textContent = `Showing 1 to ${totalEvents} of ${totalEvents} events`;
    }

    if (!container) return;

    container.innerHTML = events.map((ev, idx) => `
        <div class="co-timeline-item">
            <div class="co-av ${ev.color === 'green' ? 'co-av-1' : `co-av-${(idx%4)+1}`}">${ev.initials}</div>
            <div class="co-timeline-content">
                <div class="co-timeline-text">${ev.text}</div>
                <div class="co-timeline-time">${ev.time}</div>
            </div>
        </div>
    `).join('');
}

export function closeJobDetail() {
    showView('list');
}

export function showView(viewName) {
    const listView = document.getElementById('co-jobs-list-view');
    const detailView = document.getElementById('co-job-detail-view');
    const postJobView = document.getElementById('co-post-job-view');

    if (listView) listView.style.display = viewName === 'list' ? 'block' : 'none';
    if (detailView) detailView.style.display = viewName === 'detail' ? 'block' : 'none';
    if (postJobView) postJobView.style.display = viewName === 'post-job' ? 'block' : 'none';

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

// ==================================================
// POST NEW JOB MULTI-STEP REQUISITION WIZARD LOGIC
// ==================================================
let currentCreateStep = 1;

const stepTips = {
    1: {
        tips: [
            'Be specific with the job title',
            'Select the correct department',
            'Set the right employment type',
            'Define number of openings',
            'Choose appropriate priority'
        ],
        infoTitle: 'ℹ Department',
        infoSub: 'Select an existing department from your organization. If you need a new department, you can create it in the Departments section.'
    },
    2: {
        tips: [
            'Specify clear workplace policy (Remote/Hybrid/Onsite)',
            'Include competitive salary range benchmarks',
            'Define exact number of open positions',
            'Enable pay range public display for transparency'
        ],
        infoTitle: 'ℹ Compensation',
        infoSub: 'Accurate compensation benchmarks increase qualified applicant conversion by up to 45%.'
    },
    3: {
        tips: [
            'List 3-5 core required technical skills',
            'Set realistic minimum experience years',
            'Specify educational degree requirements'
        ],
        infoTitle: 'ℹ Technical Skills',
        infoSub: 'HirrApp AI uses primary skill tags to automatically match and score candidates.'
    },
    4: {
        tips: [
            'Write clear day-to-day responsibilities',
            'Highlight team growth opportunities',
            'Include company mission & benefits note'
        ],
        infoTitle: 'ℹ Description',
        infoSub: 'Use structured headings and bullet points for high readability on desktop and mobile.'
    },
    5: {
        tips: [
            'Assign a direct Hiring Manager',
            'Include lead recruiter for candidate updates',
            'Add panel interviewers for scheduling'
        ],
        infoTitle: 'ℹ Hiring Team',
        infoSub: 'Assigned team members will receive real-time notifications for interview scorecards and candidate updates.'
    },
    6: {
        tips: [
            'Enable AI Auto Screening threshold',
            'Require PDF resume upload',
            'Add custom screening questions'
        ],
        infoTitle: 'ℹ Screening',
        infoSub: 'Automated AI ranking screens inbound applications against your job criteria within seconds.'
    },
    7: {
        tips: [
            'Select LinkedIn Jobs auto-sync',
            'Publish to Indeed and Glassdoor',
            'Enable internal employee referral reward'
        ],
        infoTitle: 'ℹ Distribution',
        infoSub: 'Multi-channel distribution broadcasts your requisition across top tech job boards simultaneously.'
    },
    8: {
        tips: [
            'Review all requisition details carefully',
            'Verify salary and location parameters',
            'Click Publish to make the job live'
        ],
        infoTitle: 'ℹ Publish',
        infoSub: 'Once published, your requisition will immediately accept applications across all active channels.'
    }
};

function goToCreateStep(stepNum) {
    if (stepNum < 1 || stepNum > 8) return;
    currentCreateStep = stepNum;

    // Toggle step panels
    for (let i = 1; i <= 8; i++) {
        const panel = document.getElementById(`create-step-${i}`);
        if (panel) panel.style.display = i === stepNum ? 'block' : 'none';
    }

    // Hide generic bottom navigation bar on Step 8 since Step 8 has its dedicated primary action bar
    const bottomBar = document.querySelector('.co-create-bottom-bar');
    if (bottomBar) {
        bottomBar.style.display = stepNum === 8 ? 'none' : 'flex';
    }

    // Update top header action button for Step 8
    const topContinueBtn = document.getElementById('btn-create-continue');
    if (topContinueBtn) {
        if (stepNum === 8) {
            topContinueBtn.innerHTML = `<span>🚀 Publish Requisition</span>`;
            topContinueBtn.style.background = '#2563EB';
            topContinueBtn.style.color = '#FFFFFF';
        } else {
            topContinueBtn.innerHTML = `<span>Continue</span> <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>`;
            topContinueBtn.style.background = '';
            topContinueBtn.style.color = '';
        }
    }

    // Scroll to top of wizard content
    window.scrollTo({ top: 0, behavior: 'smooth' });

    // Toggle stepper buttons
    const stepBtns = document.querySelectorAll('.co-stepper-nav .co-step-btn');
    stepBtns.forEach((btn, idx) => {
        const step = idx + 1;
        const numSpan = btn.querySelector('.step-num');
        if (step < stepNum) {
            btn.classList.remove('active');
            btn.classList.add('completed');
            if (numSpan) numSpan.textContent = '✓';
        } else if (step === stepNum) {
            btn.classList.add('active');
            btn.classList.remove('completed');
            if (numSpan) numSpan.textContent = step;
        } else {
            btn.classList.remove('active');
            btn.classList.remove('completed');
            if (numSpan) numSpan.textContent = step;
        }
    });

    // Update Progress badge
    const badge = document.getElementById('wizard-progress-badge');
    if (badge) badge.textContent = `Stage ${stepNum} of 8`;

    // Update Quick Tips
    const tipData = stepTips[stepNum];
    const tipsList = document.getElementById('create-tips-list');
    if (tipsList && tipData) {
        tipsList.innerHTML = tipData.tips.map(t => `<li><span class="tip-check">✔</span> <span>${t}</span></li>`).join('');
    }

    const infoTitle = document.querySelector('.tips-info-box .info-title');
    const infoSub = document.querySelector('.tips-info-box .info-sub');
    if (infoTitle && tipData) infoTitle.textContent = tipData.infoTitle;
    if (infoSub && tipData) infoSub.textContent = tipData.infoSub;

    // Dynamically populate Step 8 Preview & Publish Summary
    if (stepNum === 8) {
        const title = document.getElementById('pj-title')?.value || 'Senior Java Developer';
        const reqId = document.getElementById('pj-req-id')?.value || 'HIR-892';
        const dept = document.getElementById('pj-dept-selected-text')?.textContent || 'Engineering';
        const empType = document.getElementById('pj-emp-type')?.value || 'Full Time';
        const jobType = document.getElementById('pj-job-type')?.value || 'Permanent';
        const priorityRadio = document.querySelector('input[name="pj-priority"]:checked');
        const priority = priorityRadio ? priorityRadio.value : 'Normal';
        const workplace = document.getElementById('pj-workplace')?.value || 'Remote (India)';
        const city = document.getElementById('pj-city')?.value || 'Bangalore';
        const openings = document.getElementById('pj-openings-num')?.value || '2';
        const minSal = document.getElementById('pj-sal-min')?.value || '₹ 12,000,000';
        const maxSal = document.getElementById('pj-sal-max')?.value || '₹ 18,000,000';
        const hm = document.getElementById('pj-hm')?.value || 'Rahul Kumar';
        const recruiter = document.getElementById('pj-recruiter')?.value || 'Ananya Rao';
        const summary = document.getElementById('pj-summary')?.value || '';

        const expReq = document.getElementById('pj-exp-req')?.value || '5+ Years';
        const degree = document.getElementById('pj-degree')?.value || 'B.Tech / M.Tech in CS or IT';

        const tags = Array.from(document.querySelectorAll('.co-tags-input-box .co-tag-pill'))
            .map(el => el.textContent.replace('✕', '').trim())
            .filter(Boolean);

        const roundCards = document.querySelectorAll('#co-hiring-rounds-list .co-round-card-item');
        const roundTitles = Array.from(roundCards).map(c => c.querySelector('.co-round-name span')?.textContent.trim()).filter(Boolean);

        const editorArea = document.querySelector('.co-card-panel#create-step-4 .editor-area');
        const description = editorArea?.value || summary;

        const elTitle = document.getElementById('prev-step8-title');
        if (elTitle) elTitle.textContent = title;
        const elReq = document.getElementById('prev-step8-req-badge');
        if (elReq) elReq.textContent = reqId;
        const elDept = document.getElementById('prev-step8-dept');
        if (elDept) elDept.textContent = dept;
        const elEmp = document.getElementById('prev-step8-emp-type');
        if (elEmp) elEmp.textContent = `${empType} (${jobType})`;
        const elPriority = document.getElementById('prev-step8-priority');
        if (elPriority) elPriority.textContent = priority;
        const elLoc = document.getElementById('prev-step8-location');
        if (elLoc) elLoc.textContent = `${workplace} • ${city}`;
        const elSal = document.getElementById('prev-step8-sal');
        if (elSal) elSal.textContent = `${openings} Openings • ${minSal} - ${maxSal}`;
        const elExpDegree = document.getElementById('prev-step8-exp-degree');
        if (elExpDegree) elExpDegree.textContent = `${expReq} • ${degree}`;
        const elTeam = document.getElementById('prev-step8-team');
        if (elTeam) elTeam.textContent = `${hm} (Hiring Manager) • ${recruiter} (Lead Recruiter)`;

        const elSkillsBox = document.getElementById('prev-step8-skills-box');
        if (elSkillsBox) {
            const skillList = tags.length > 0 ? tags : ['Java 21', 'Spring Boot 3', 'Microservices', 'PostgreSQL'];
            elSkillsBox.innerHTML = skillList.map(s => `<span class="co-tag-pill" style="background: #F1F5F9; color: #334155; font-size: 0.75rem; padding: 4px 10px; border-radius: 6px; font-weight: 500;">${escapeHtml(s)}</span>`).join('');
        }

        const elRounds = document.getElementById('prev-step8-rounds-summary');
        if (elRounds) {
            const count = roundTitles.length || 5;
            const names = roundTitles.length > 0 ? roundTitles.join(' → ') : 'AI Screen → Coding Test → Tech L1 → Tech L2 → HR';
            elRounds.textContent = `${count} Interview Rounds (${names})`;
        }

        const elSum = document.getElementById('prev-step8-summary-text');
        if (elSum) elSum.textContent = description || summary || 'Senior Java Developer to join our engineering team and build scalable, high-performance applications.';
    }
}

function setupCreateJobWizard() {
    // Quick Tips Popover Toggle
    const tipsBtn = document.getElementById('btn-create-quick-tips');
    const tipsPopover = document.getElementById('co-quick-tips-popover');
    const tipsCloseBtn = document.getElementById('btn-close-quick-tips');

    if (tipsBtn && tipsPopover) {
        tipsBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            tipsPopover.style.display = tipsPopover.style.display === 'none' ? 'block' : 'none';
        });
        if (tipsCloseBtn) {
            tipsCloseBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                tipsPopover.style.display = 'none';
            });
        }
        document.addEventListener('click', (e) => {
            if (!tipsPopover.contains(e.target) && !tipsBtn.contains(e.target)) {
                tipsPopover.style.display = 'none';
            }
        });
    }

    // Step 8 Action Bar
    const step8Back = document.getElementById('btn-step8-back');
    if (step8Back) step8Back.addEventListener('click', () => goToCreateStep(7));

    const step8Draft = document.getElementById('btn-step8-draft');
    if (step8Draft) {
        step8Draft.addEventListener('click', () => saveDraftRequisition());
    }

    const publishFinalBtns = [
        document.getElementById('btn-publish-final')
    ];
    publishFinalBtns.forEach(b => {
        if (b) b.addEventListener('click', () => publishRequisition());
    });

    // Stepper buttons
    const stepBtns = document.querySelectorAll('.co-stepper-nav .co-step-btn');
    stepBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const step = parseInt(btn.getAttribute('data-step'), 10);
            if (!isNaN(step)) goToCreateStep(step);
        });
    });

    // Continue / Next Buttons
    const continueBtns = [
        document.getElementById('btn-create-continue'),
        document.getElementById('btn-create-bottom-continue')
    ];
    continueBtns.forEach(b => {
        if (b) {
            b.addEventListener('click', () => {
                if (currentCreateStep < 8) {
                    goToCreateStep(currentCreateStep + 1);
                } else {
                    publishRequisition();
                }
            });
        }
    });

    // Cancel / Back to Jobs buttons
    const cancelBtns = [
        document.getElementById('btn-back-to-jobs-from-create'),
        document.getElementById('btn-create-cancel'),
        document.getElementById('btn-create-bottom-cancel')
    ];
    cancelBtns.forEach(b => {
        if (b) b.addEventListener('click', () => showView('list'));
    });

    // Save Draft buttons
    const saveBtns = [
        document.getElementById('btn-create-save-draft'),
        document.getElementById('btn-create-bottom-save')
    ];
    saveBtns.forEach(b => {
        if (b) {
            b.addEventListener('click', () => saveDraftRequisition());
        }
    });

    // Rich Department Dropdown Toggle & Real-time Search
    const deptTrigger = document.getElementById('pj-dept-trigger');
    const deptPopup = document.getElementById('pj-dept-popup');
    const deptSearch = document.getElementById('dept-search-input');
    if (deptTrigger && deptPopup) {
        deptTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            deptPopup.style.display = deptPopup.style.display === 'none' ? 'flex' : 'none';
            if (deptSearch) deptSearch.focus();
        });

        document.addEventListener('click', (e) => {
            if (!deptTrigger.contains(e.target) && !deptPopup.contains(e.target)) {
                deptPopup.style.display = 'none';
            }
        });

        const deptOptions = deptPopup.querySelectorAll('.dept-option');
        deptOptions.forEach(opt => {
            opt.addEventListener('click', () => {
                deptOptions.forEach(o => {
                    o.classList.remove('active');
                    const chk = o.querySelector('.dept-check');
                    if (chk) chk.remove();
                });
                opt.classList.add('active');
                if (!opt.querySelector('.dept-check')) {
                    const checkSpan = document.createElement('span');
                    checkSpan.className = 'dept-check';
                    checkSpan.textContent = '✔';
                    opt.appendChild(checkSpan);
                }

                const deptName = opt.getAttribute('data-dept') || 'Engineering';
                const deptCode = opt.getAttribute('data-code') || 'ENG';

                const textEl = document.getElementById('pj-dept-selected-text');
                if (textEl) textEl.textContent = deptName;

                // Live Preview update
                const prevDept = document.getElementById('prev-card-dept');
                const prevCode = document.getElementById('prev-dept-code');
                if (prevDept) prevDept.textContent = deptName;
                if (prevCode) prevCode.textContent = deptCode;

                deptPopup.style.display = 'none';
            });
        });

        if (deptSearch) {
            deptSearch.addEventListener('input', () => {
                const q = deptSearch.value.toLowerCase().trim();
                deptOptions.forEach(o => {
                    const text = o.innerText.toLowerCase();
                    o.style.display = (!q || text.includes(q)) ? 'flex' : 'none';
                });
            });
        }
    }

    // Interactive Skill Tags Input (Step 3)
    const tagsBox = document.querySelector('.co-tags-input-box');
    if (tagsBox) {
        const input = tagsBox.querySelector('input');
        if (input) {
            input.addEventListener('keydown', (e) => {
                if (e.key === 'Enter' || e.key === ',') {
                    e.preventDefault();
                    const val = input.value.trim().replace(/^,|,$/g, '');
                    if (val) {
                        const tagSpan = document.createElement('span');
                        tagSpan.className = 'co-tag-pill';
                        tagSpan.innerHTML = `${escapeHtml(val)} ✕`;
                        tagsBox.insertBefore(tagSpan, input);
                        input.value = '';
                    }
                }
            });
        }
        tagsBox.addEventListener('click', (e) => {
            if (e.target.classList.contains('co-tag-pill')) {
                e.target.remove();
            }
        });
    }

    // Rich Text Editor Toolbar Formatting (Step 4)
    const editorToolbar = document.querySelector('.co-card-panel#create-step-4 .co-editor-toolbar');
    const editorArea = document.querySelector('.co-card-panel#create-step-4 .editor-area');
    if (editorToolbar && editorArea) {
        const btns = editorToolbar.querySelectorAll('.ed-btn');
        btns.forEach((btn, idx) => {
            btn.addEventListener('click', () => {
                const start = editorArea.selectionStart;
                const end = editorArea.selectionEnd;
                const sel = editorArea.value.substring(start, end);
                let tag = '';
                if (idx === 0) tag = `**${sel || 'bold text'}**`;
                else if (idx === 1) tag = `*${sel || 'italic text'}*`;
                else if (idx === 2) tag = `<u>${sel || 'underlined text'}</u>`;
                else if (idx === 3) tag = `\n• ${sel || 'List item'}`;
                else if (idx === 4) tag = `\n1. ${sel || 'Numbered item'}`;
                else if (idx === 5) tag = `\`${sel || 'code snippet'}\``;

                editorArea.value = editorArea.value.substring(0, start) + tag + editorArea.value.substring(end);
                editorArea.focus();
            });
        });
    }

    // Priority Radio Pill Toggle
    const priorityPills = document.querySelectorAll('.co-priority-pill');
    priorityPills.forEach(pill => {
        pill.addEventListener('click', () => {
            priorityPills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            const radio = pill.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;

            const val = radio ? radio.value : 'Normal';
            const prevPriority = document.getElementById('prev-card-priority');
            if (prevPriority) prevPriority.textContent = `Priority: ${val}`;
        });
    });

    // Real-Time Live Preview Bindings
    bindInputToPreview('pj-title', 'prev-card-title', 'Senior Java Developer', 'cnt-pj-title', 100);
    bindInputToPreview('pj-req-id', 'prev-card-req', 'HIR-892', 'cnt-pj-req-id', 30);
    bindInputToPreview('pj-summary', 'prev-card-summary', 'We are looking for an experienced Java Developer to join our engineering team and build scalable, high-performance applications.', 'cnt-pj-summary', 500);

    const empSelect = document.getElementById('pj-emp-type');
    if (empSelect) {
        empSelect.addEventListener('change', () => {
            const prevEmp = document.getElementById('prev-card-emp');
            if (prevEmp) prevEmp.textContent = empSelect.value;
        });
    }

    const jobTypeSelect = document.getElementById('pj-job-type');
    if (jobTypeSelect) {
        jobTypeSelect.addEventListener('change', () => {
            const prevType = document.getElementById('prev-card-jobtype');
            if (prevType) prevType.textContent = jobTypeSelect.value;
        });
    }

    const openingsInput = document.getElementById('pj-openings-num');
    if (openingsInput) {
        openingsInput.addEventListener('input', () => {
            const prevOpenings = document.getElementById('prev-card-openings');
            if (prevOpenings) prevOpenings.textContent = `${openingsInput.value || 1} Openings`;
        });
    }

    // Setup interactive hiring rounds builder (Step 6)
    setupHiringRoundsHandler();
}

function setupHiringRoundsHandler() {
    const container = document.getElementById('co-hiring-rounds-list');
    const addBtn = document.getElementById('btn-add-hiring-round');
    const presetSelect = document.getElementById('rounds-preset-select');

    if (!container) return;

    function reindexRounds() {
        const roundCards = container.querySelectorAll('.co-round-card-item');
        roundCards.forEach((card, idx) => {
            const badge = card.querySelector('.co-round-num-badge');
            if (badge) badge.textContent = `R${idx + 1}`;
        });
    }

    container.addEventListener('click', (e) => {
        const delBtn = e.target.closest('.co-round-btn-del');
        if (delBtn) {
            const card = delBtn.closest('.co-round-card-item');
            if (card) {
                card.remove();
                reindexRounds();
            }
        }
    });

    if (addBtn) {
        addBtn.addEventListener('click', () => {
            const currentCount = container.querySelectorAll('.co-round-card-item').length;
            const newIndex = currentCount + 1;
            const roundTitle = prompt('Enter Hiring Round Title:', `Technical Round ${newIndex}`);
            if (!roundTitle) return;

            const roundType = prompt('Enter Round Type (e.g. 1:1 Video, Coding Test, System Design, HR Discussion):', '1:1 Video');

            const newCard = document.createElement('div');
            newCard.className = 'co-round-card-item';
            newCard.innerHTML = `
                <div class="co-round-left-group">
                    <span class="co-round-drag-handle">⋮⋮</span>
                    <div class="co-round-num-badge">R${newIndex}</div>
                    <div class="co-round-info">
                        <div class="co-round-name">
                            <span>${escapeHtml(roundTitle)}</span>
                            <span class="co-round-type-pill">${escapeHtml(roundType || 'Interview')}</span>
                        </div>
                        <div class="co-round-meta">Custom Assessment • Duration: 45 mins</div>
                    </div>
                </div>
                <div class="co-round-actions">
                    <button type="button" class="co-round-btn-del" title="Remove Round">🗑</button>
                </div>
            `;
            container.appendChild(newCard);
            reindexRounds();
        });
    }

    if (presetSelect) {
        presetSelect.addEventListener('change', () => {
            const val = presetSelect.value;
            let roundsData = [];

            if (val === 'std') {
                roundsData = [
                    { title: 'Resume & AI Screening', type: 'Automated', meta: 'Evaluator: HirrApp AI Engine • Duration: Instant • Mandatory' },
                    { title: 'Online Technical Assessment', type: 'Coding Test', meta: 'Data Structures & System Design Test • Duration: 60 mins • Min Score: 75%' },
                    { title: 'Technical Interview L1 (Core Java & Architecture)', type: '1:1 Video', meta: 'Interviewer: Rahul Kumar (Engineering Lead) • Duration: 60 mins' },
                    { title: 'Technical Interview L2 (System Design & Microservices)', type: '1:1 Video', meta: 'Interviewer: Ananya Rao (Director) • Duration: 60 mins' },
                    { title: 'HR Culture & Compensation Offer Round', type: 'HR Discussion', meta: 'Interviewer: Sneha Patil (Talent Partner) • Duration: 30 mins' }
                ];
            } else if (val === 'fast') {
                roundsData = [
                    { title: 'Resume & Skill Match Screening', type: 'Automated', meta: 'Evaluator: HirrApp AI Engine • Duration: Instant' },
                    { title: 'Combined Technical & Architecture Discussion', type: '1:1 Video', meta: 'Interviewer: Rahul Kumar (Eng Lead) • Duration: 75 mins' },
                    { title: 'Executive HR & Offer Discussion', type: 'HR Discussion', meta: 'Interviewer: Sneha Patil (Talent Partner) • Duration: 30 mins' }
                ];
            } else if (val === 'exec') {
                roundsData = [
                    { title: 'Executive Resume & Track Record Review', type: 'Screening', meta: 'Evaluator: Leadership Panel • Duration: 1 Day' },
                    { title: 'Initial Recruiter Screen', type: 'Phone Call', meta: 'Interviewer: Sneha Patil (Talent Partner) • Duration: 30 mins' },
                    { title: 'Technical Vision & Leadership Strategy', type: '1:1 Video', meta: 'Interviewer: VP of Engineering • Duration: 60 mins' },
                    { title: 'System Architecture & Case Study Presentation', type: 'Presentation', meta: 'Panel: Eng Director & Enterprise Architects • Duration: 90 mins' },
                    { title: 'Peer & Team Culture Alignment', type: 'Panel Discussion', meta: 'Panel: Engineering Team Leads • Duration: 45 mins' },
                    { title: 'Final Executive Offer & Governance', type: 'Exec Meeting', meta: 'Interviewer: Chief Technology Officer • Duration: 45 mins' }
                ];
            }

            if (roundsData.length > 0) {
                container.innerHTML = roundsData.map((r, i) => `
                    <div class="co-round-card-item">
                        <div class="co-round-left-group">
                            <span class="co-round-drag-handle">⋮⋮</span>
                            <div class="co-round-num-badge">R${i + 1}</div>
                            <div class="co-round-info">
                                <div class="co-round-name">
                                    <span>${r.title}</span>
                                    <span class="co-round-type-pill">${r.type}</span>
                                </div>
                                <div class="co-round-meta">${r.meta}</div>
                            </div>
                        </div>
                        <div class="co-round-actions">
                            <button type="button" class="co-round-btn-del" title="Remove Round">🗑</button>
                        </div>
                    </div>
                `).join('');
            }
        });
    }
}

function escapeHtml(text) {
    if (!text) return '';
    return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function bindInputToPreview(inputId, previewId, defaultVal, counterId, maxLen) {
    const input = document.getElementById(inputId);
    const preview = document.getElementById(previewId);
    const counter = document.getElementById(counterId);

    if (input) {
        input.addEventListener('input', () => {
            const val = input.value.trim();
            if (preview) preview.textContent = val || defaultVal;
            if (counter && maxLen) counter.textContent = `${input.value.length}/${maxLen}`;
        });
    }
}

function collectWizardFormData(status = 'ACTIVE') {
    const title = document.getElementById('pj-title')?.value || 'Untitled Requisition';
    const reqCode = document.getElementById('pj-req-id')?.value || 'HIR-892';
    const dept = document.getElementById('pj-dept-selected-text')?.textContent || 'Engineering';
    const empType = document.getElementById('pj-emp-type')?.value || 'Full Time';
    const jobType = document.getElementById('pj-job-type')?.value || 'Permanent';
    const priorityRadio = document.querySelector('input[name="pj-priority"]:checked');
    const priority = priorityRadio ? priorityRadio.value : 'Normal';
    const summary = document.getElementById('pj-summary')?.value || '';

    const workplace = document.getElementById('pj-workplace')?.value || 'Remote (India)';
    const city = document.getElementById('pj-city')?.value || 'Bangalore, India';
    const openings = parseInt(document.getElementById('pj-openings-num')?.value || '1', 10);
    const minSal = document.getElementById('pj-sal-min')?.value || '₹ 12,000,000';
    const maxSal = document.getElementById('pj-sal-max')?.value || '₹ 18,000,000';

    const tags = Array.from(document.querySelectorAll('.co-tags-input-box .co-tag-pill'))
        .map(el => el.textContent.replace('✕', '').trim())
        .filter(Boolean);
    const skillsStr = tags.length > 0 ? tags.join(', ') : 'Java, Spring Boot, Microservices, PostgreSQL';

    const expReq = document.getElementById('pj-exp-req')?.value || '5+ Years';
    const degree = document.getElementById('pj-degree')?.value || 'B.Tech / M.Tech in CS or IT';

    const editorArea = document.querySelector('.co-card-panel#create-step-4 .editor-area');
    const description = editorArea?.value || summary;

    const hm = document.getElementById('pj-hm')?.value || 'Rahul Kumar';
    const recruiter = document.getElementById('pj-recruiter')?.value || 'Ananya Rao';

    return {
        reqCode: reqCode,
        title: title,
        department: dept,
        location: `${workplace} • ${city}`,
        workMode: workplace,
        employmentType: `${empType} (${jobType})`,
        experienceLevel: expReq,
        openingsCount: openings,
        status: status,
        salaryRange: `${minSal} – ${maxSal} PA`,
        description: description,
        responsibilities: `Summary: ${summary}\nQualifications: ${degree}`,
        requirements: skillsStr,
        postedBy: `${hm} / ${recruiter}`
    };
}

async function publishRequisition() {
    try {
        const publishBtn = document.getElementById('btn-publish-final');
        if (publishBtn) {
            publishBtn.disabled = true;
            publishBtn.textContent = 'Publishing...';
        }

        const companyId = await getActiveCompanyId();
        const jobData = collectWizardFormData('ACTIVE');
        await jobsApi.createJob(companyId, jobData);

        if (publishBtn) {
            publishBtn.disabled = false;
            publishBtn.textContent = '🚀 Publish Requisition Now';
        }

        await loadJobsData();
        goToCreateStep(1);
        showView('list');
        showSuccessModal({ title: jobData.title, reqCode: jobData.reqCode, isDraft: false });
    } catch(err) {
        console.error('Failed to publish job requisition:', err);
        const publishBtn = document.getElementById('btn-publish-final');
        if (publishBtn) {
            publishBtn.disabled = false;
            publishBtn.textContent = '🚀 Publish Requisition Now';
        }
        if (err?.status === 402 || err?.data?.error === 'USAGE_LIMIT_EXCEEDED' || err?.message?.includes('limit exceeded')) {
            const limit = err.data?.configuredLimit || 5;
            if (confirm(`⚠️ Active Job Posting Limit Reached!\n\nYour organization has reached the limit of ${limit} active job requisitions on your current plan.\n\nWould you like to upgrade your subscription now?`)) {
                window.location.href = err.data?.upgradeUrl || '/app/company-owner/business/subscription-billing/';
            }
            return;
        }
        showToast('Failed to publish requisition. Please try again.', 'error');
    }
}

async function saveDraftRequisition() {
    try {
        const companyId = await getActiveCompanyId();
        const jobData = collectWizardFormData('DRAFT');
        await jobsApi.createJob(companyId, jobData);
        await loadJobsData();
        goToCreateStep(1);
        showView('list');
        showSuccessModal({ title: jobData.title, reqCode: jobData.reqCode, isDraft: true });
    } catch(err) {
        console.error('Failed to save draft requisition:', err);
        showToast('Failed to save draft. Please try again.', 'error');
    }
}

export function showSuccessModal({ title, reqCode, isDraft = false }) {
    const overlay = document.getElementById('co-success-modal-overlay');
    const titleEl = document.getElementById('co-success-modal-title');
    const subEl = document.getElementById('co-success-modal-sub');
    const jobTitleEl = document.getElementById('co-success-modal-job-title');
    const reqIdEl = document.getElementById('co-success-modal-req-id');
    const statusEl = document.getElementById('co-success-modal-status');
    const doneBtn = document.getElementById('btn-success-modal-done');

    if (!overlay) return;

    if (titleEl) titleEl.textContent = isDraft ? 'Requisition Saved as Draft!' : 'Requisition Published Successfully! 🎉';
    if (subEl) subEl.textContent = isDraft 
        ? 'Your job requisition draft has been saved into your internal drafts repository.' 
        : 'Your job requisition is active and broadcasting live to candidates across all connected channels.';
    if (jobTitleEl) jobTitleEl.textContent = title || 'Senior Java Developer';
    if (reqIdEl) reqIdEl.textContent = reqCode || 'HIR-892';
    if (statusEl) {
        statusEl.textContent = isDraft ? 'Draft · Saved' : 'Active · Live';
        statusEl.className = isDraft ? 'co-modal-sum-badge blue' : 'co-modal-sum-badge green';
    }

    overlay.style.display = 'flex';

    if (doneBtn) {
        const handleDone = () => {
            overlay.style.display = 'none';
        };
        doneBtn.onclick = handleDone;
    }
}

export function showToast(message, type = 'success') {
    const container = document.getElementById('co-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `co-toast-item ${type}`;
    const icon = type === 'success' ? '✔' : '⚠️';
    toast.innerHTML = `<span>${icon}</span> <span>${escapeHtml(message)}</span>`;

    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(40px)';
        toast.style.transition = 'all 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 3500);
}

// ==================================================
// MNC GRADE SHARE JOB POPUP HOVER MODAL HANDLERS
// ==================================================
function setupShareModalHandlers() {
    const shareBtn = document.getElementById('btn-share-job');
    const modal = document.getElementById('co-share-job-modal-overlay');
    const closeBtn = document.getElementById('btn-close-share-modal');
    const closeBottomBtn = document.getElementById('btn-close-share-modal-bottom');
    const copyUrlBtn = document.getElementById('btn-copy-share-url');
    const copyEmbedBtn = document.getElementById('btn-copy-embed');
    const urlInput = document.getElementById('share-job-url-input');
    const embedTextarea = document.getElementById('share-embed-code');

    if (shareBtn && modal) {
        shareBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            openShareModal();
        });
    }

    // Global listener for share trigger elements
    document.addEventListener('click', (e) => {
        const targetShare = e.target.closest('#btn-share-job, .co-btn-share-trigger');
        if (targetShare) {
            e.stopPropagation();
            openShareModal();
        }
    });

    if (closeBtn && modal) {
        closeBtn.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    if (closeBottomBtn && modal) {
        closeBottomBtn.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                modal.style.display = 'none';
            }
        });
    }

    if (copyUrlBtn && urlInput) {
        copyUrlBtn.addEventListener('click', () => {
            const val = urlInput.value;
            if (navigator.clipboard && window.isSecureContext) {
                navigator.clipboard.writeText(val);
            } else {
                urlInput.select();
                document.execCommand('copy');
            }
            const origHTML = copyUrlBtn.innerHTML;
            copyUrlBtn.innerHTML = `<span>Copied! ✓</span>`;
            copyUrlBtn.style.background = '#16A34A';
            showToast('Job requisition URL copied to clipboard!', 'success');
            setTimeout(() => {
                copyUrlBtn.innerHTML = origHTML;
                copyUrlBtn.style.background = '';
            }, 2500);
        });
    }

    if (copyEmbedBtn && embedTextarea) {
        copyEmbedBtn.addEventListener('click', () => {
            const val = embedTextarea.value;
            if (navigator.clipboard && window.isSecureContext) {
                navigator.clipboard.writeText(val);
            } else {
                embedTextarea.select();
                document.execCommand('copy');
            }
            copyEmbedBtn.textContent = 'Embed Code Copied! ✓';
            copyEmbedBtn.style.borderColor = '#16A34A';
            copyEmbedBtn.style.color = '#16A34A';
            showToast('Iframe embed code copied!', 'success');
            setTimeout(() => {
                copyEmbedBtn.textContent = 'Copy Embed Code';
                copyEmbedBtn.style.borderColor = '';
                copyEmbedBtn.style.color = '';
            }, 2500);
        });
    }

    // Social Share buttons configuration & handlers for 8 circular brand platforms
    async function triggerShareChannel(channelName, channelKey, getFallbackUrl) {
        const urlInput = document.getElementById('share-job-url-input');
        const jobTitle = document.getElementById('share-modal-job-title')?.textContent || 'Senior Java Developer';
        
        let candidateLink = urlInput?.value || window.location.href;
        let targetUrl = '';

        if (window.currentSharePlatformUrls && window.currentSharePlatformUrls[channelKey]) {
            targetUrl = window.currentSharePlatformUrls[channelKey];
        }

        try {
            const companyId = await getActiveCompanyId();
            const jobId = window.currentShareJobId || 101;
            const res = await jobsApi.generateShareLink(companyId, jobId, channelName);
            if (res && res.data) {
                if (res.data.shareUrl) {
                    candidateLink = res.data.shareUrl;
                }
                if (res.data.platformUrls && res.data.platformUrls[channelKey]) {
                    targetUrl = res.data.platformUrls[channelKey];
                    window.currentSharePlatformUrls = res.data.platformUrls;
                }
            }
        } catch (e) {
            console.warn('Share channel API tracking warning:', e);
        }

        if (!targetUrl) {
            targetUrl = getFallbackUrl(candidateLink, jobTitle);
        }

        // Always keep the candidate job portal URL in the modal input box
        if (urlInput) {
            urlInput.value = candidateLink;
            urlInput.select();
        }

        // Pre-formatted post message containing job title and candidate application link
        const formattedShareMessage = `We're hiring: ${jobTitle}! Apply online here: ${candidateLink}`;

        // Auto copy formatted post message & candidate URL to clipboard
        try {
            if (navigator.clipboard && window.isSecureContext) {
                await navigator.clipboard.writeText(formattedShareMessage);
            } else if (urlInput) {
                urlInput.select();
                document.execCommand('copy');
            }
        } catch (err) {}

        const channelTitle = channelName === 'TWITTER' ? 'Twitter / X' : channelName.charAt(0) + channelName.slice(1).toLowerCase();
        if (['LINKEDIN', 'FACEBOOK'].includes(channelName)) {
            showToast(`Post text & link copied to clipboard! Press Ctrl+V in ${channelTitle} to paste.`, 'success');
        } else {
            showToast(`Opening ${channelTitle} with candidate link pre-filled...`, 'success');
        }

        // Open platform share window or mailto link
        if (channelName === 'EMAIL') {
            window.location.href = targetUrl;
        } else {
            window.open(targetUrl, '_blank', 'width=650,height=550,top=100,left=100');
        }
    }

    const shareConfig = [
        { id: 'btn-share-linkedin', channel: 'LINKEDIN', key: 'linkedin', fallback: (url, title) => `https://www.linkedin.com/sharing/share-offsite/?url=${encodeURIComponent(url)}` },
        { id: 'btn-share-x', channel: 'TWITTER', key: 'twitter', fallback: (url, title) => `https://twitter.com/intent/tweet?text=${encodeURIComponent(`We are hiring: ${title}! Apply now:`)}&url=${encodeURIComponent(url)}` },
        { id: 'btn-share-whatsapp', channel: 'WHATSAPP', key: 'whatsapp', fallback: (url, title) => `https://api.whatsapp.com/send?text=${encodeURIComponent(`We are hiring: ${title}! Apply here: ${url}`)}` },
        { id: 'btn-share-telegram', channel: 'TELEGRAM', key: 'telegram', fallback: (url, title) => `https://t.me/share/url?url=${encodeURIComponent(url)}&text=${encodeURIComponent(`We are hiring: ${title}`)}` },
        { id: 'btn-share-facebook', channel: 'FACEBOOK', key: 'facebook', fallback: (url, title) => `https://www.facebook.com/sharer/sharer.php?u=${encodeURIComponent(url)}` },
        { id: 'btn-share-reddit', channel: 'REDDIT', key: 'reddit', fallback: (url, title) => `https://reddit.com/submit?url=${encodeURIComponent(url)}&title=${encodeURIComponent(`We are hiring: ${title}`)}` },
        { id: 'btn-share-slack', channel: 'SLACK', key: 'slack', fallback: (url, title) => `https://slack.com/share?url=${encodeURIComponent(url)}&text=${encodeURIComponent(`We are hiring: ${title}`)}` },
        { id: 'btn-share-email', channel: 'EMAIL', key: 'email', fallback: (url, title) => `mailto:?subject=${encodeURIComponent(`Job Requisition: ${title}`)}&body=${encodeURIComponent(`Hi,\n\nI am sharing an open job requisition with you:\n\nPosition: ${title}\nApply online: ${url}\n\nBest regards,`)}` }
    ];

    shareConfig.forEach(item => {
        const btn = document.getElementById(item.id);
        if (btn) {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                triggerShareChannel(item.channel, item.key, item.fallback);
            });
        }
    });

    // Download QR Code button listener
    const downloadQrBtn = document.getElementById('btn-download-qr');
    if (downloadQrBtn) {
        downloadQrBtn.addEventListener('click', (e) => {
            e.preventDefault();
            const qrImg = document.getElementById('share-qr-img');
            const imgSrc = qrImg?.src;
            if (!imgSrc) return;

            fetch(imgSrc)
                .then(res => res.blob())
                .then(blob => {
                    const url = window.URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.href = url;
                    a.download = `Job-Requisition-QR.png`;
                    document.body.appendChild(a);
                    a.click();
                    a.remove();
                    window.URL.revokeObjectURL(url);
                    showToast('QR Code image downloaded successfully!', 'success');
                })
                .catch(() => {
                    window.open(imgSrc, '_blank');
                });
        });
    }

    const copyQrLinkBtn = document.getElementById('btn-copy-qr-link');
    if (copyQrLinkBtn) {
        copyQrLinkBtn.addEventListener('click', () => {
            const qrImg = document.getElementById('share-qr-img');
            const imgSrc = qrImg?.src;
            if (!imgSrc) return;

            if (navigator.clipboard && window.isSecureContext) {
                navigator.clipboard.writeText(imgSrc);
            }
            const origHTML = copyQrLinkBtn.innerHTML;
            copyQrLinkBtn.innerHTML = `<span>Copied! ✓</span>`;
            copyQrLinkBtn.style.color = '#16A34A';
            showToast('QR Code image link copied to clipboard!', 'success');
            setTimeout(() => {
                copyQrLinkBtn.innerHTML = origHTML;
                copyQrLinkBtn.style.color = '';
            }, 2500);
        });
    }

    // Tabs inside share modal (Embed vs QR)
    const shareTabs = document.querySelectorAll('.co-share-tab-btn');
    shareTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            shareTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const targetTab = tab.getAttribute('data-share-tab');
            const embedContent = document.getElementById('share-tab-embed');
            const qrContent = document.getElementById('share-tab-qr');

            if (embedContent) embedContent.style.display = targetTab === 'embed' ? 'block' : 'none';
            if (qrContent) qrContent.style.display = targetTab === 'qr' ? 'block' : 'none';
        });
    });
}

export async function openShareModal(customData = null) {
    const modal = document.getElementById('co-share-job-modal-overlay');
    if (!modal) return;

    const titleEl = document.getElementById('share-modal-job-title');
    const metaEl = document.getElementById('share-modal-job-meta');
    const statusEl = document.getElementById('share-modal-job-status');
    const urlInput = document.getElementById('share-job-url-input');
    const embedTextarea = document.getElementById('share-embed-code');
    const qrImg = document.getElementById('share-qr-img');
    const downloadQrBtn = document.getElementById('btn-download-qr');

    const jobTitle = customData?.title || document.getElementById('jd-title')?.textContent || 'Senior Java Developer';
    const reqCode = customData?.reqCode || document.getElementById('jd-req-code')?.textContent || '#HIR-892';
    const dept = customData?.dept || document.getElementById('jd-department')?.textContent || 'Engineering';
    const loc = customData?.location || document.getElementById('jd-location')?.textContent || 'Remote (India)';
    const status = customData?.status || 'Active';
    const jobId = customData?.jobId || 101;

    window.currentShareJobId = jobId;

    if (titleEl) titleEl.textContent = jobTitle;
    if (metaEl) metaEl.textContent = `${reqCode} • ${dept} • ${loc}`;
    if (statusEl) {
        statusEl.textContent = status;
        statusEl.className = status.toLowerCase() === 'active' ? 'co-status-pill green' : 'co-status-pill amber';
    }

    const cleanReq = reqCode.replace(/[^a-zA-Z0-9-]/g, '');
    const defaultPublicUrl = `${window.location.origin}/app/company-owner/recruitment/jobs/?job=${encodeURIComponent(jobTitle)}&req=${encodeURIComponent(cleanReq)}`;
    const defaultQrUrl = `https://api.qrserver.com/v1/create-qr-code/?size=220x220&margin=10&data=${encodeURIComponent(defaultPublicUrl)}`;

    if (urlInput) urlInput.value = defaultPublicUrl;
    if (embedTextarea) embedTextarea.value = `<iframe src="${defaultPublicUrl}&embed=true" width="100%" height="450" frameborder="0"></iframe>`;
    if (qrImg) qrImg.src = defaultQrUrl;
    if (downloadQrBtn) downloadQrBtn.href = defaultQrUrl;

    modal.style.display = 'flex';

    // Fetch live share link & track metrics via backend API
    try {
        const companyId = await getActiveCompanyId();
        const res = await jobsApi.generateShareLink(companyId, jobId, 'DIRECT_LINK');
        if (res && res.data) {
            const data = res.data;
            if (data.shareUrl && urlInput) urlInput.value = data.shareUrl;
            if (data.embedCode && embedTextarea) embedTextarea.value = data.embedCode;
            if (data.reqCode && metaEl) metaEl.textContent = `${data.reqCode} • ${data.department || dept} • ${data.location || loc}`;
            if (data.qrCodeUrl && qrImg) {
                qrImg.src = data.qrCodeUrl;
                if (downloadQrBtn) downloadQrBtn.href = data.qrCodeUrl;
            }
            if (data.platformUrls) {
                window.currentSharePlatformUrls = data.platformUrls;
            }
        }
    } catch(e) {
        console.warn('Share API sync fallback used:', e);
    }
}

// ==================================================
// MNC THREE-DOTS CONTEXT MENU POPOVER HANDLERS
// ==================================================
let activePopoverJobContext = null;

function setupThreeDotsMenuHandlers() {
    const popover = document.getElementById('co-job-actions-popover');
    if (!popover) return;

    // Delegate click events for any three-dots menu buttons
    document.addEventListener('click', (e) => {
        const btn = e.target.closest('#btn-job-more-options, .co-jc-menu-btn');
        if (btn) {
            e.stopPropagation();
            e.preventDefault();

            // Store job context if clicked from card or detail view
            if (btn.id === 'btn-job-more-options') {
                activePopoverJobContext = {
                    jobId: window.currentActiveJobId || 101,
                    title: document.getElementById('jd-title')?.textContent || 'Senior Java Developer',
                    status: (document.getElementById('jd-status-pill')?.textContent || 'Active').trim(),
                    reqCode: document.getElementById('jd-req-code')?.textContent || '#HIR-892',
                    dept: document.getElementById('jd-department')?.textContent || 'Engineering',
                    location: document.getElementById('jd-location')?.textContent || 'Remote (India)'
                };
            } else {
                const card = btn.closest('.co-job-card');
                if (card) {
                    activePopoverJobContext = {
                        jobId: card.getAttribute('data-job-id') || 101,
                        title: card.querySelector('.co-jc-title')?.textContent.trim() || 'Senior Java Developer',
                        status: card.getAttribute('data-status') || 'Active',
                        reqCode: card.querySelector('.co-jc-meta')?.textContent.trim().split('•').pop().trim() || '#HIR-892',
                        dept: card.querySelector('.co-jc-dept-tag')?.textContent.trim() || 'ENGINEERING',
                        location: card.querySelector('.co-location-cell span')?.textContent.trim() || 'Bangalore, KA'
                    };
                }
            }

            // Update toggle status text
            const toggleText = document.getElementById('pop-toggle-status-text');
            if (toggleText && activePopoverJobContext) {
                const isPaused = activePopoverJobContext.status.toUpperCase() === 'PAUSED';
                toggleText.textContent = isPaused ? 'Activate Requisition' : 'Pause Requisition';
            }

            // Position popover
            const rect = btn.getBoundingClientRect();
            popover.style.top = `${rect.bottom + window.scrollY + 6}px`;
            popover.style.left = `${Math.max(10, rect.right + window.scrollX - 200)}px`;
            popover.style.display = 'block';
            return;
        }

        // Close popover if clicked outside
        if (popover && !popover.contains(e.target)) {
            popover.style.display = 'none';
        }
    });

    // Handle Edit Action
    const popEdit = document.getElementById('pop-action-edit');
    if (popEdit) {
        popEdit.addEventListener('click', () => {
            popover.style.display = 'none';
            goToCreateStep(1);
            showView('post-job');
        });
    }

    // Handle Share Action
    const popShare = document.getElementById('pop-action-share');
    if (popShare) {
        popShare.addEventListener('click', () => {
            popover.style.display = 'none';
            openShareModal(activePopoverJobContext);
        });
    }

    // Module 69: Handle Feature / Boost with Hirr Credits Action
    const popFeatureCredits = document.getElementById('pop-action-feature-credits');
    if (popFeatureCredits) {
        popFeatureCredits.addEventListener('click', async () => {
            popover.style.display = 'none';
            if (!activePopoverJobContext) return;
            await handleFeatureJobWithCredits(activePopoverJobContext);
        });
    }

    // Handle Toggle Status Action
    const popToggle = document.getElementById('pop-action-toggle-status');
    if (popToggle) {
        popToggle.addEventListener('click', async () => {
            popover.style.display = 'none';
            if (!activePopoverJobContext) return;

            const isPaused = activePopoverJobContext.status.toUpperCase() === 'PAUSED';

            try {
                const companyId = await getActiveCompanyId();
                if (isPaused) {
                    await jobsApi.publishJob(companyId, activePopoverJobContext.jobId);
                    activePopoverJobContext.status = 'ACTIVE';
                } else {
                    await jobsApi.pauseJob(companyId, activePopoverJobContext.jobId);
                    activePopoverJobContext.status = 'PAUSED';
                }
                const newStatus = activePopoverJobContext.status;

                // Update UI pill if in detail view
                const statusPill = document.getElementById('jd-status-pill');
                if (statusPill) {
                    statusPill.className = newStatus === 'ACTIVE' ? 'co-status-pill green' : 'co-status-pill amber';
                    statusPill.innerHTML = `<span class="pill-dot"></span>${newStatus === 'ACTIVE' ? 'Active' : 'Paused'}`;
                }

                showToast(`Job requisition status updated to ${newStatus}`, 'success');
                await loadJobsData();
            } catch(e) {
                showToast(e.message || 'Failed to update job status', 'error');
            }
        });
    }

    // Handle Duplicate Action
    const popDuplicate = document.getElementById('pop-action-duplicate');
    if (popDuplicate) {
        popDuplicate.addEventListener('click', async () => {
            popover.style.display = 'none';
            if (!activePopoverJobContext) return;

            try {
                const companyId = await getActiveCompanyId();
                const res = await jobsApi.duplicateJob(companyId, activePopoverJobContext.jobId);
                const duplicatedTitle = res?.data?.title || `${activePopoverJobContext.title} (Copy)`;
                showToast(`Requisition duplicated as Draft: "${duplicatedTitle}"`, 'success');
                await loadJobsData();
            } catch(e) {
                showToast(e.message || 'Failed to duplicate requisition', 'error');
            }
        });
    }

    // Handle Delete Action
    const popDelete = document.getElementById('pop-action-delete');
    if (popDelete) {
        popDelete.addEventListener('click', async () => {
            popover.style.display = 'none';
            if (!activePopoverJobContext) return;

            if (confirm(`Are you sure you want to delete requisition "${activePopoverJobContext.title}"?`)) {
                try {
                    const companyId = await getActiveCompanyId();
                    await jobsApi.deleteJob(companyId, activePopoverJobContext.jobId);
                    showToast(`Requisition "${activePopoverJobContext.title}" deleted`, 'success');
                    showView('list');
                    await loadJobsData();
                } catch(e) {
                    showToast('Failed to delete requisition', 'error');
                }
            }
        });
    }
}

/**
 * Module 69: Preview and execute Featured Job / Promotion using included slots or Hirr Credits
 */
async function handleFeatureJobWithCredits(jobContext) {
    try {
        const companyId = await getActiveCompanyId();
        const jobId = Number(jobContext.jobId);
        const previewRes = await jobsApi.previewRecruitmentFeatureCreditRedemption({
            companyId,
            targetJobId: jobId,
            operationType: 'FEATURED_JOB_LISTING',
            allowExtensionIfAlreadyFeatured: true
        });
        const preview = previewRes?.data || previewRes;
        if (!preview || !preview.eligible) {
            const reason = (preview?.violations && preview.violations.length > 0)
                ? preview.violations.join('; ')
                : 'Job is not currently eligible for Featured Listing promotion.';
            showToast(reason, 'error');
            return;
        }

        const billingSummary = preview.requiresCreditPayment
            ? `Redeem ${preview.creditsRequired} Hirr Credits (Available: ${preview.availableCredits} Credits) for ${preview.grantedDurationDays} days?`
            : `Activate ${preview.operationDisplayName} (${preview.grantedDurationDays} days) using your included ${preview.billingMode === 'INCLUDED_ADDON_ENTITLEMENT' ? 'Add-On' : 'Subscription'} slot (0 Hirr Credits)?`;

        if (!confirm(`${jobContext.title}\n\n${billingSummary}`)) {
            return;
        }

        const redeemRes = await jobsApi.redeemRecruitmentFeatureWithCredits({
            companyId,
            targetJobId: jobId,
            operationType: preview.willExtendExistingPromotion ? 'EXTEND_FEATURED_JOB_DURATION' : 'FEATURED_JOB_LISTING',
            allowExtensionIfAlreadyFeatured: true,
            pricingDecisionReference: preview.pricingDecisionReference || null,
            clientAssertedCredits: preview.requiresCreditPayment ? preview.creditsRequired : null,
            idempotencyKey: `rfcred_${companyId}_${jobId}_${Date.now()}`
        });
        const result = redeemRes?.data || redeemRes;
        if (result && result.redemptionStatus === 'COMPLETED') {
            showToast(`Featured job listing ${result.extensionApplied ? 'extended' : 'activated'} until ${result.expiresAt ? String(result.expiresAt).split('T')[0] : 'scheduled end'}!`, 'success');
            await loadJobsData();
        } else {
            showToast(result?.failureReason || 'Featured job activation did not complete', 'error');
        }
    } catch (err) {
        showToast(err?.message || 'Unable to process Featured Job credit redemption', 'error');
    }
}



