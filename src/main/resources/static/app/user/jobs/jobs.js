import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { storage } from '/js/core/storage.js';
import { jobsApi } from './jobs.api.js';
import { profileApi } from '../profile/profile.api.js';
import { renderJobDetailHTML } from './job-detail/job-detail.render.js';
import { initPreferencesModal } from './preferences-modal/preferences-modal.js';
import { initOpenToWorkModal } from './open-to-work-modal/open-to-work-modal.js';
import { initJobAlertsModal } from './job-alerts-modal/job-alerts-modal.js';
import { initEditJobAlertModal } from './edit-job-alert-modal/edit-job-alert-modal.js';
import { initPreferencesMatchModal } from './preferences-match-modal/preferences-match-modal.js';

let allDbJobs = [];
let currentLoadedJobs = [];
let savedJobsList = [];
let activeSelectedJobId = null;
let currentStreamPage = 0;
const STREAM_PAGE_SIZE = 8;

async function initJobsPage() {
    initTopbar();
    initFooter();
    initPreferencesModal();
    initOpenToWorkModal();
    initJobAlertsModal();
    initEditJobAlertModal();
    initPreferencesMatchModal();
    populateProfileCardInfo();
    setupEventListeners();
    loadRealSidebarMetrics();

    // Fetch full profile from backend to ensure left sidebar is 100% up-to-date with DB
    try {
        const profileRes = await profileApi.getProfile();
        if (profileRes && profileRes.data) {
            const p = profileRes.data;
            let userLocation = p.location;
            if (!userLocation && (p.city || p.state || p.country)) {
                userLocation = [p.city, p.state, p.country].filter(Boolean).join(', ');
            }

            const computedHeadline = p.headline || p.currentPosition || (p.experiences && p.experiences[0] ? `${p.experiences[0].title} at ${p.experiences[0].companyName}` : '');

            const mergedUser = Object.assign({}, storage.getUser() || {}, p, {
                fullName: p.fullName || `${p.firstName || ''} ${p.lastName || ''}`.trim(),
                headline: computedHeadline,
                location: userLocation,
                profilePhotoUrl: p.profilePhotoUrl,
                coverPhotoUrl: p.coverPhotoUrl
            });
            storage.setUser(mergedUser);
            populateProfileCardInfo();
        }
    } catch (err) {
        console.warn('[Jobs] Could not refresh profile data from backend:', err);
    }

    const params = new URLSearchParams(window.location.search);
    const hash = window.location.hash.substring(1);
    const hashParams = new URLSearchParams(hash);

    const hashJobId = hashParams.get('job');
    const hashCat = hashParams.get('category');
    const storedView = sessionStorage.getItem('active_job_view');
    const storedJobId = sessionStorage.getItem('active_job_id');
    const storedCat = sessionStorage.getItem('active_job_category');

    const shouldOpenSaved = params.get('view') === 'saved';
    const shouldOpenSplit = Boolean(hashJobId || params.get('view') === 'split');

    if (!shouldOpenSplit && !shouldOpenSaved) {
        sessionStorage.removeItem('active_job_view');
        sessionStorage.removeItem('active_job_id');
    }

    // Remove preloader class once JS module initializes
    document.documentElement.classList.remove('preload-split-view');

    // First load real database jobs
    await loadJobs();

    if (shouldOpenSaved) {
        window.showSavedJobsView();
    } else if (shouldOpenSplit) {
        const jobIdToOpen = hashJobId || storedJobId || (allDbJobs[0] ? allDbJobs[0].id : null);
        const categoryToOpen = hashCat || storedCat || 'recommended';
        if (jobIdToOpen) {
            window.enterSplitView(jobIdToOpen, categoryToOpen);
        }
    }

    // Reveal view instantly without skeleton layout shift or delay
    revealMainView();
}

function revealMainView() {
    const skeletonEl = document.getElementById('jobs-skeleton-view');
    const mainViewEl = document.getElementById('default-jobs-view');
    const isSplitActive = document.body.classList.contains('is-split-view') || 
                          sessionStorage.getItem('active_job_view') === 'split' || 
                          Boolean(sessionStorage.getItem('active_job_id')) || 
                          (window.location.hash && window.location.hash.indexOf('job=') !== -1);
    const isSavedActive = document.body.classList.contains('is-saved-view') || 
                          new URLSearchParams(window.location.search).get('view') === 'saved';

    if (skeletonEl) {
        skeletonEl.style.display = 'none';
        skeletonEl.style.opacity = '0';
    }

    if (mainViewEl && !isSplitActive && !isSavedActive) {
        mainViewEl.style.display = 'flex';
        mainViewEl.style.opacity = '1';
    } else if (mainViewEl) {
        mainViewEl.style.display = 'none';
        mainViewEl.style.opacity = '0';
    }
}

function normalizeDbJob(j) {
    if (!j) return null;
    let rawId = j.id;
    let id = String(j.id);
    let title = j.title || 'Untitled Role';
    let company = j.company || 'Enterprise Company';
    let location = j.location || 'Remote / On-site';
    let employmentType = j.employmentType || 'Full-time';
    let department = j.department || 'Engineering';
    let salary = j.salaryRange || j.salary || 'Competitive Compensation';
    let description = j.description || 'No detailed description provided for this job posting in the database.';
    
    let responsibilities = [];
    if (j.responsibilities) {
        if (Array.isArray(j.responsibilities)) responsibilities = j.responsibilities;
        else if (typeof j.responsibilities === 'string') {
            responsibilities = j.responsibilities.split('\n').map(s => s.trim()).filter(Boolean);
        }
    }

    let skills = j.skills || '';
    let skillsList = skills ? skills.split(/[\s,]+/).filter(Boolean) : [];

    let logoText = (company || title || 'H')[0].toUpperCase();
    let companyClass = 'default';
    const lowComp = company.toLowerCase();
    if (lowComp.includes('google')) companyClass = 'google';
    else if (lowComp.includes('uber')) companyClass = 'uber';
    else if (lowComp.includes('swiggy')) companyClass = 'swiggy';
    else if (lowComp.includes('razorpay')) companyClass = 'razorpay';
    else if (lowComp.includes('phonepe')) companyClass = 'phonepe';
    else if (lowComp.includes('ge')) companyClass = 'ge';

    let postedTime = 'Recently posted';
    if (j.createdAt) {
        const date = new Date(j.createdAt);
        if (!isNaN(date.getTime())) {
            const diffHours = Math.round((new Date() - date) / (1000 * 60 * 60));
            if (diffHours < 1) postedTime = 'Just now';
            else if (diffHours < 24) postedTime = `${diffHours} ${diffHours === 1 ? 'hour' : 'hours'} ago`;
            else {
                const diffDays = Math.floor(diffHours / 24);
                postedTime = `${diffDays} ${diffDays === 1 ? 'day' : 'days'} ago`;
            }
        }
    }

    return {
        id: id,
        rawId: rawId,
        title: title,
        company: company,
        location: location,
        employmentType: employmentType,
        department: department,
        salary: salary,
        description: description,
        responsibilities: responsibilities,
        skills: skills,
        skillsList: skillsList,
        companyClass: companyClass,
        logoText: logoText,
        postedTime: postedTime,
        applicantsCount: j.applicationsCount || 0,
        requireResume: j.requireResume !== false,
        status: j.status || 'ACTIVE',
        badges: [
            { type: 'easy-apply', text: 'Easy Apply' },
            { type: 'meta', text: postedTime }
        ],
        activelyRecruiting: true
    };
}

async function loadJobs(query = '', location = '') {
    const container = document.getElementById('jobs-container');
    const moreContainer = document.getElementById('more-jobs-container');
    if (!container) return;

    try {
        const res = await jobsApi.searchJobs(query, location, 0, 50);
        if (res && res.data && res.data.content) {
            allDbJobs = res.data.content.map(normalizeDbJob).filter(Boolean);
        } else {
            allDbJobs = [];
        }
    } catch (e) {
        console.error('[Jobs] Error fetching jobs from database:', e);
        allDbJobs = [];
    }

    currentLoadedJobs = [...allDbJobs];

    if (allDbJobs.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px 24px; text-align: center; background: #FFFFFF; border-radius: 12px; border: 1px solid #E2E8F0;">
                <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom: 12px;">
                    <rect x="2" y="7" width="20" height="14" rx="2" ry="2"/>
                    <path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/>
                </svg>
                <h3 style="font-size: 16px; font-weight: 700; color: #1E293B; margin: 0 0 6px 0;">No jobs found in database</h3>
                <p style="font-size: 13.5px; color: #64748B; margin: 0;">There are currently no active job postings available in the database.</p>
            </div>
        `;
        if (moreContainer) moreContainer.innerHTML = '';
        return;
    }

    // Render top batch in main container
    const mainBatch = allDbJobs.slice(0, 5);
    const moreBatch = allDbJobs.slice(5);

    container.innerHTML = mainBatch.map(renderJobCard).join('');

    if (moreContainer) {
        if (moreBatch.length > 0) {
            moreContainer.innerHTML = moreBatch.map(renderJobCard).join('');
        } else {
            moreContainer.innerHTML = '';
        }
    }
}

function renderJobCard(job) {
    const isEarlyApplicant = job.earlyApplicant !== false;
    const alumniText = job.alumniText || null;
    const category = 'recommended';

    return `
        <div class="lk-job-list-item" id="job-card-${job.id}" onclick="window.enterSplitView('${job.id}', '${category}')">
            <button class="lk-list-dismiss-btn" onclick="event.stopPropagation(); window.dismissJob('${job.id}')" title="Dismiss">✕</button>
            <div class="lk-job-item-left">
                <div class="lk-job-logo-box ${job.companyClass || 'default'}">${job.logoText || 'H'}</div>
                <div class="lk-job-item-details">
                    <div class="lk-job-item-title-row">
                        <h3 class="lk-job-item-title" title="${job.title}">${job.title}</h3>
                        <svg class="lk-verified-badge" width="14" height="14" viewBox="0 0 24 24" fill="#0A66C2" title="Verified Posting"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                    </div>
                    <p class="lk-job-item-company">${job.company} • ${job.location}</p>
                    
                    ${alumniText ? `
                        <div class="lk-job-item-alumni" style="margin: 3px 0 4px 0;">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2" style="flex-shrink:0;"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                            <span>${alumniText}</span>
                        </div>
                    ` : ''}

                    <div class="lk-job-item-meta">
                        <span>${job.postedTime || 'Recently'}</span>
                        <span class="lk-meta-dot">•</span>
                        ${isEarlyApplicant ? `<span class="lk-early-applicant-text">Be an early applicant</span>` : `<span class="lk-easy-apply-pill-tag">✓ Easy Apply</span>`}
                    </div>
                </div>
            </div>
        </div>
    `;
}

// Split View Navigation and Rendering Functions
let currentActiveCategory = 'recommended';

window.enterSplitView = async function (jobId, category, skipPushState = false) {
    document.body.classList.add('is-split-view');
    document.body.classList.remove('is-saved-view');

    const defaultView = document.getElementById('default-jobs-view');
    const headerBar = document.getElementById('split-view-header-bar');
    const splitContainer = document.getElementById('split-view-container');
    const savedView = document.getElementById('saved-jobs-view');
    const skeletonView = document.getElementById('jobs-skeleton-view');

    if (defaultView) defaultView.style.display = 'none';
    if (headerBar) headerBar.style.display = 'none';
    if (savedView) savedView.style.display = 'none';
    if (skeletonView) skeletonView.style.display = 'none';
    if (splitContainer) splitContainer.style.display = 'grid';

    if (allDbJobs.length === 0) {
        await loadJobs();
    }

    currentActiveCategory = category || 'recommended';
    currentLoadedJobs = [...allDbJobs];

    let targetJobId = jobId;
    if (!targetJobId || !allDbJobs.some(j => j.id === String(targetJobId))) {
        targetJobId = allDbJobs[0] ? allDbJobs[0].id : null;
    }

    // Persist active view & job ID in session state & URL hash
    sessionStorage.setItem('active_job_view', 'split');
    if (targetJobId) sessionStorage.setItem('active_job_id', targetJobId);
    sessionStorage.setItem('active_job_category', currentActiveCategory);

    if (targetJobId) {
        const targetHash = `#job=${targetJobId}&category=${currentActiveCategory}`;
        if (!skipPushState && window.history && window.history.pushState) {
            if (window.location.hash !== targetHash) {
                window.history.pushState({ view: 'split', jobId: targetJobId, category: currentActiveCategory }, '', targetHash);
            }
        } else if (window.history && window.history.replaceState) {
            window.history.replaceState(null, '', targetHash);
        }
    }

    const titleEl = document.getElementById('split-stream-title');
    if (titleEl) titleEl.textContent = 'Jobs based on your preferences';

    renderSplitStream();
    if (targetJobId) {
        window.selectSplitJob(targetJobId);
    }
    window.scrollTo({ top: 0, behavior: 'instant' });
};

window.exitSplitView = function (skipHistory = false) {
    document.body.classList.remove('is-split-view');
    document.body.classList.remove('is-saved-view');

    sessionStorage.removeItem('active_job_view');
    sessionStorage.removeItem('active_job_id');
    sessionStorage.removeItem('active_job_category');

    if (!skipHistory && window.history && window.history.replaceState) {
        window.history.replaceState(null, '', window.location.pathname + window.location.search);
    }

    const defaultView = document.getElementById('default-jobs-view');
    const headerBar = document.getElementById('split-view-header-bar');
    const splitContainer = document.getElementById('split-view-container');
    const savedView = document.getElementById('saved-jobs-view');

    if (defaultView) {
        defaultView.style.display = 'flex';
        defaultView.style.opacity = '1';
    }
    if (headerBar) headerBar.style.display = 'none';
    if (splitContainer) splitContainer.style.display = 'none';
    if (savedView) savedView.style.display = 'none';

    window.scrollTo({ top: 0, behavior: 'instant' });
};

window.addEventListener('popstate', function () {
    const hash = window.location.hash || '';
    if (hash.includes('job=')) {
        const hashParams = new URLSearchParams(hash.substring(1));
        const hashJobId = hashParams.get('job');
        const hashCat = hashParams.get('category');
        if (hashJobId) {
            window.enterSplitView(hashJobId, hashCat, true);
        }
    } else {
        if (document.body.classList.contains('is-split-view')) {
            window.exitSplitView(true);
        }
    }
});

function renderSplitStream() {
    const streamContainer = document.getElementById('split-jobs-stream');
    const countEl = document.getElementById('split-stream-count');

    const totalJobsCount = currentLoadedJobs.length;
    if (countEl) {
        countEl.textContent = `${totalJobsCount} results`;
    }

    if (!streamContainer) return;

    if (totalJobsCount === 0) {
        streamContainer.innerHTML = `
            <div style="padding: 40px 20px; text-align: center; color: #64748B;">
                <p style="font-weight: 600; margin-bottom: 4px; color: #334155;">No jobs match criteria</p>
                <p style="font-size: 13px; margin: 0;">Try adjusting your search or filters.</p>
            </div>
        `;
        return;
    }

    const totalPages = Math.ceil(totalJobsCount / STREAM_PAGE_SIZE) || 1;
    if (currentStreamPage >= totalPages) currentStreamPage = 0;
    if (currentStreamPage < 0) currentStreamPage = 0;

    const pagedJobs = currentLoadedJobs.slice(currentStreamPage * STREAM_PAGE_SIZE, (currentStreamPage + 1) * STREAM_PAGE_SIZE);

    const cardsHtml = pagedJobs.map(job => {
        const isSelected = String(job.id) === String(activeSelectedJobId);

        const statusElements = [];
        if (job.postedTime) {
            statusElements.push(`<span class="lk-status-time">${job.postedTime}</span>`);
        }
        statusElements.push(`<span class="lk-status-easy">⚡ Easy Apply</span>`);

        const statusRow = `
            <div class="lk-stream-meta-line">
                ${statusElements.join('<span class="lk-meta-dot">•</span>')}
            </div>`;

        return `
            <div class="lk-stream-job-card ${isSelected ? 'selected' : ''}" id="stream-card-${job.id}" onclick="window.selectSplitJob('${job.id}')">
                <button class="lk-dismiss-btn" onclick="event.stopPropagation(); window.dismissJob('${job.id}')" title="Dismiss">✕</button>
                
                <div class="lk-stream-header">
                    <div class="lk-stream-logo ${job.companyClass}">${job.logoText}</div>
                    <div class="lk-stream-content">
                        <h4 class="lk-stream-title" title="${job.title}">${job.title}</h4>
                        <p class="lk-stream-company">${job.company}</p>
                        <p class="lk-stream-location">${job.location}</p>
                        ${statusRow}
                    </div>
                </div>
            </div>
        `;
    }).join('');

    const feedbackHtml = `
        <div class="lk-stream-feedback-box">
            <div class="lk-feedback-text-wrap">
                <h4 class="lk-feedback-title">Are these results helpful?</h4>
                <p class="lk-feedback-sub">Your feedback helps us improve search results.</p>
            </div>
            <div class="lk-feedback-thumbs-wrap">
                <button class="lk-thumb-btn" onclick="window.submitStreamFeedback('yes', this)" title="Helpful">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M14 9V5a3 3 0 0 0-3-3l-4 9v11h11.28a2 2 0 0 0 2-1.7l1.38-9a2 2 0 0 0-2-2.3zM7 22H4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2h3"/></svg>
                </button>
                <button class="lk-thumb-btn" onclick="window.submitStreamFeedback('no', this)" title="Not helpful">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M10 15v4a3 3 0 0 0 3 3l4-9V2H5.72a2 2 0 0 0-2 1.7l-1.38 9a2 2 0 0 0 2 2.3zm7-13h3a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-3"/></svg>
                </button>
            </div>
        </div>
    `;

    let pageNumbersHtml = '';
    const maxVisiblePages = Math.min(totalPages, 5);
    for (let p = 0; p < maxVisiblePages; p++) {
        const isCurrent = p === currentStreamPage;
        pageNumbersHtml += `<button class="lk-page-num-btn ${isCurrent ? 'active' : ''}" onclick="window.changeStreamPage(${p})">${p + 1}</button>`;
    }

    const paginationHtml = `
        <div class="lk-stream-pagination-row">
            ${pageNumbersHtml}
            <button class="lk-page-next-btn" ${currentStreamPage >= totalPages - 1 ? 'disabled' : ''} onclick="window.changeStreamPage(${currentStreamPage + 1})">
                <span>Next</span>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>
            </button>
        </div>
    `;

    const streamFooterHtml = `
        <div class="lk-stream-footer-block">
            <div class="lk-footer-nav-rows">
                <div class="lk-footer-row">
                    <a href="/app/user/help/help.html">About</a>
                    <a href="/app/user/settings/settings.html">Accessibility</a>
                    <a href="/app/user/help/help.html">Help Center</a>
                    <a href="/app/user/settings/settings.html">Privacy &amp; Terms ▾</a>
                </div>
                <div class="lk-footer-row">
                    <a href="/app/user/settings/settings.html">Ad Choices</a>
                    <a href="/app/user/jobs/jobs.html">Advertising</a>
                    <a href="/app/user/help/help.html">Business Services ▾</a>
                </div>
                <div class="lk-footer-row">
                    <a href="/app/user/dashboard/dashboard.html">Get the Hirr app</a>
                    <a href="/app/user/help/help.html">More</a>
                </div>
            </div>
            <div class="lk-footer-brand-copyright">
                <div class="usr-topbar-brand" style="margin:0; padding:0; display:inline-flex;">
                    <img src="/assets/logo-light.svg" alt="Hirr Logo" class="logo-light-mode" style="height:14px; width:auto;">
                    <img src="/assets/logo-dark.svg" alt="Hirr Logo" class="logo-dark-mode" style="height:14px; width:auto; display:none;">
                </div>
                <span>Hirr Corporation © 2026</span>
            </div>
        </div>
    `;

    streamContainer.innerHTML = cardsHtml + feedbackHtml + paginationHtml + streamFooterHtml;
}

window.changeStreamPage = function (page) {
    const totalPages = Math.ceil(currentLoadedJobs.length / STREAM_PAGE_SIZE) || 1;
    if (page >= 0 && page < totalPages) {
        currentStreamPage = page;
        renderSplitStream();
        const streamContainer = document.getElementById('split-jobs-stream');
        if (streamContainer) streamContainer.scrollTop = 0;
    }
};

window.submitStreamFeedback = function (type, btnEl) {
    const container = btnEl.closest('.lk-stream-feedback-box');
    if (container) {
        container.innerHTML = `<div style="font-size: 13px; color: #166534; font-weight: 500; text-align: center; width: 100%; padding: 4px 0;">✓ Your feedback helps us improve search results.</div>`;
    }
};

window.filterStream = function (filterType, btnEl) {
    if (btnEl) {
        document.querySelectorAll('.lk-stream-filter-chip').forEach(c => c.classList.remove('active'));
        btnEl.classList.add('active');
    }

    if (filterType === 'all') {
        currentLoadedJobs = [...allDbJobs];
    } else if (filterType === 'easy') {
        currentLoadedJobs = allDbJobs.filter(j => j.requireResume !== false);
    } else if (filterType === 'remote') {
        currentLoadedJobs = allDbJobs.filter(j => j.location && (j.location.toLowerCase().includes('remote') || j.location.toLowerCase().includes('hybrid')));
    } else if (filterType === 'salary') {
        currentLoadedJobs = allDbJobs.filter(j => j.salary && j.salary.length > 0);
    }

    renderSplitStream();
    if (currentLoadedJobs.length > 0) {
        window.selectSplitJob(currentLoadedJobs[0].id);
    } else {
        const panel = document.getElementById('split-job-detail-panel');
        if (panel) panel.innerHTML = `<div style="text-align:center; padding:40px; color:#64748B;">No jobs match this filter criteria.</div>`;
    }
};

window.selectSplitJob = function (jobId) {
    activeSelectedJobId = String(jobId);

    // Persist active job ID in session state & URL hash
    sessionStorage.setItem('active_job_id', activeSelectedJobId);
    if (currentActiveCategory) {
        sessionStorage.setItem('active_job_category', currentActiveCategory);
    }
    if (window.history && window.history.replaceState) {
        window.history.replaceState(null, '', `#job=${activeSelectedJobId}&category=${currentActiveCategory || 'recommended'}`);
    }

    // Update selected class in left stream list
    document.querySelectorAll('.lk-stream-job-card').forEach(card => {
        card.classList.remove('selected');
    });
    const targetCard = document.getElementById(`stream-card-${activeSelectedJobId}`);
    if (targetCard) targetCard.classList.add('selected');

    // Render detail panel
    renderSplitDetail(activeSelectedJobId);

    // Scroll detail panel to top
    const detailPanel = document.getElementById('split-job-detail-panel');
    if (detailPanel) detailPanel.scrollTop = 0;
};

async function renderSplitDetail(jobId) {
    const detailPanel = document.getElementById('split-job-detail-panel');
    if (!detailPanel) return;

    let job = allDbJobs.find(j => String(j.id) === String(jobId) || String(j.rawId) === String(jobId));

    if (!job && jobId) {
        try {
            const res = await jobsApi.getJobById(jobId);
            if (res && res.data) {
                job = normalizeDbJob(res.data);
            }
        } catch (err) {
            console.warn('[Jobs] Could not fetch job by ID:', jobId, err);
        }
    }

    if (!job) {
        job = allDbJobs[0];
    }

    detailPanel.innerHTML = renderJobDetailHTML(job);
    detailPanel.scrollTop = 0;

    detailPanel.onscroll = function () {
        const stickyBar = document.getElementById('lk-sticky-detail-topbar');
        if (stickyBar) {
            if (detailPanel.scrollTop > 110) {
                stickyBar.classList.add('visible');
            } else {
                stickyBar.classList.remove('visible');
            }
        }
    };
}

window.triggerSplitSearch = function () {
    const titleVal = document.getElementById('split-title-search')?.value || '';
    const locVal = document.getElementById('split-location-search')?.value || '';

    const q = titleVal.toLowerCase().trim();
    const loc = locVal.toLowerCase().trim();

    currentLoadedJobs = allDbJobs.filter(job => {
        const matchesQuery = !q || job.title.toLowerCase().includes(q) || job.company.toLowerCase().includes(q) || (job.skills && job.skills.toLowerCase().includes(q));
        const matchesLoc = !loc || job.location.toLowerCase().includes(loc);
        return matchesQuery && matchesLoc;
    });

    renderSplitStream();
    if (currentLoadedJobs.length > 0) {
        window.selectSplitJob(currentLoadedJobs[0].id);
    } else {
        const detailPanel = document.getElementById('split-job-detail-panel');
        if (detailPanel) detailPanel.innerHTML = `<div style="text-align:center; padding:40px; color:#64748B;">No jobs matching search filter.</div>`;
    }
};

function extractImageUrl(str) {
    if (!str || typeof str !== 'string') return '';
    let val = str.trim();
    if (!val || val === '/assets/user-avatar.jpg') return '';
    if (val.startsWith('url(')) {
        val = val.replace(/^url\(['"]?/, '').replace(/['"]?\).*$/, '').trim();
    }
    val = val.split(' ')[0];
    return val;
}

function populateProfileCardInfo() {
    const user = storage.getUser() || {};
    const nameEl = document.getElementById('page-user-name') || document.getElementById('profile-card-name');
    const headlineEl = document.getElementById('page-user-headline') || document.getElementById('profile-card-headline');
    const locationEl = document.getElementById('page-user-location') || document.getElementById('profile-card-location');
    const avatarEl = document.getElementById('page-user-avatar') || document.getElementById('profile-card-avatar');
    const bannerEl = document.getElementById('page-user-banner-el');

    let name = user.fullName;
    if (!name || name === 'Candidate Profile' || name === 'Candidate') {
        if (user.firstName && user.firstName !== 'Candidate') {
            name = (user.firstName + ' ' + (user.lastName || '')).trim();
        } else if (user.name && user.name !== 'Candidate') {
            name = user.name.trim();
        }
    }
    if (!name || name === 'Candidate Profile' || name === 'Candidate') {
        name = user.username || (user.email ? user.email.split('@')[0] : 'Candidate');
    }
    const displayName = name || 'Candidate';

    let headline = user.headline || user.currentPosition || user.title || user.currentJobTitle || '';
    if (!headline && user.experiences && user.experiences.length > 0) {
        const exp = user.experiences[0];
        if (exp && exp.title) {
            headline = exp.companyName ? `${exp.title} at ${exp.companyName}` : exp.title;
        }
    }

    let locationParts = [user.city, user.state, user.country].filter(Boolean);
    let location = locationParts.length > 0 ? locationParts.join(', ') : (user.location || '');
    if (location) {
        const locTokens = location.split(',').map(s => s.trim()).filter(Boolean);
        const uniqueTokens = [];
        locTokens.forEach(t => {
            if (!uniqueTokens.some(u => u.toLowerCase() === t.toLowerCase())) {
                uniqueTokens.push(t);
            }
        });
        location = uniqueTokens.join(', ');
    }

    if (nameEl) nameEl.textContent = displayName;
    
    if (headlineEl) {
        headlineEl.textContent = headline;
        headlineEl.style.display = headline ? 'block' : 'none';
    }
    
    if (locationEl) {
        locationEl.textContent = location;
        locationEl.style.display = location ? 'block' : 'none';
    }

    const rawPhoto = user.profilePhotoUrl || user.photoUrl || user.avatarUrl || user.profileImageUrl || user.avatar;
    const cleanPhotoUrl = extractImageUrl(rawPhoto);
    const initials = displayName.split(' ').filter(Boolean).map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CP';

    if (avatarEl) {
        if (cleanPhotoUrl && cleanPhotoUrl.length > 0) {
            avatarEl.style.setProperty('background-image', `url("${cleanPhotoUrl}")`, 'important');
            avatarEl.style.setProperty('background-size', 'cover', 'important');
            avatarEl.style.setProperty('background-position', 'center', 'important');
            avatarEl.style.setProperty('background-repeat', 'no-repeat', 'important');
            avatarEl.textContent = '';
            avatarEl.innerHTML = '';
        } else {
            avatarEl.style.removeProperty('background-image');
            avatarEl.style.setProperty('background-color', '#0A66C2', 'important');
            avatarEl.style.color = '#FFFFFF';
            avatarEl.textContent = initials;
            avatarEl.innerHTML = initials;
        }
    }

    if (bannerEl) {
        const premiumTag = bannerEl.querySelector('.lk-premium-tag');
        const tagHtml = premiumTag ? premiumTag.outerHTML : '<span class="lk-premium-tag">PREMIUM</span>';

        const rawCover = user.coverPhotoUrl || user.coverPhoto || user.bannerUrl || user.coverImageUrl;
        const cleanCoverUrl = extractImageUrl(rawCover);

        if (cleanCoverUrl && cleanCoverUrl.length > 0) {
            bannerEl.innerHTML = tagHtml;
            bannerEl.style.setProperty('background-image', `url("${cleanCoverUrl}")`, 'important');
            bannerEl.style.setProperty('background-size', 'cover', 'important');
            bannerEl.style.setProperty('background-position', 'center', 'important');
            bannerEl.style.setProperty('background-repeat', 'no-repeat', 'important');
        } else {
            bannerEl.innerHTML = tagHtml;
            bannerEl.style.setProperty('background', 'linear-gradient(135deg, #1E3A8A 0%, #0A66C2 100%)', 'important');
        }
    }
}

async function loadRealSidebarMetrics() {
    try {
        const [dashRes, appRes] = await Promise.allSettled([
            jobsApi.getDashboardSummary(),
            jobsApi.getApplications()
        ]);

        if (dashRes.status === 'fulfilled' && dashRes.value && dashRes.value.data) {
            const data = dashRes.value.data;
            const savedEl = document.querySelector('.lk-sidebar-count');
            if (savedEl && data.savedJobsCount !== undefined) {
                savedEl.textContent = data.savedJobsCount;
            }
        }

        if (appRes.status === 'fulfilled' && appRes.value && appRes.value.data) {
            const apps = Array.isArray(appRes.value.data) ? appRes.value.data : (appRes.value.data.content || []);
            const appBadge = document.querySelector('.lk-sidebar-link-item[href*="applications"] .lk-sidebar-badge-pill');
            if (appBadge) {
                appBadge.textContent = `${apps.length} active`;
            }
        }
    } catch (err) {
        console.warn('[Jobs] Error fetching real sidebar metrics:', err);
    }
}

function setupEventListeners() {
    const queryInput = document.getElementById('input-search-query');
    const locInput = document.getElementById('input-search-location');

    const doSearch = () => {
        const query = queryInput?.value || '';
        const location = locInput?.value || '';
        loadJobs(query, location);
    };

    queryInput?.addEventListener('keyup', (e) => {
        if (e.key === 'Enter') doSearch();
    });

    locInput?.addEventListener('keyup', (e) => {
        if (e.key === 'Enter') doSearch();
    });

    // Topbar Jobs link resets split-view to main 3-col overview
    const jobsNavBtn = document.querySelector('.usr-topbar-nav-item[href*="/jobs/jobs.html"]');
    if (jobsNavBtn) {
        jobsNavBtn.addEventListener('click', (e) => {
            window.exitSplitView();
        });
    }
}

window.applyRecentSearch = function (query, location) {
    const searchInput = document.getElementById('sticky-search-input');
    if (searchInput) {
        searchInput.value = query;
        window.triggerHeaderFilterSearch();
    }
};

window.applyJob = async function (arg1, arg2) {
    if (window.event) window.event.stopPropagation();
    let btn, jobId;
    if (typeof arg1 === 'string') {
        jobId = arg1;
        btn = window.event ? (window.event.target.closest('button') || window.event.target) : null;
    } else {
        btn = arg1;
        jobId = arg2;
    }

    if (btn) {
        btn.textContent = 'Applied ✓';
        btn.style.background = '#057642';
        btn.style.color = '#FFFFFF';
        btn.style.border = 'none';
        btn.style.cursor = 'default';
        btn.disabled = true;
    }

    try {
        await jobsApi.applyForJob(jobId);
    } catch (e) {
        console.log('Applied for job:', jobId);
    }
};

window.saveJob = function (arg1, arg2) {
    if (window.event) window.event.stopPropagation();
    let btn, jobId;
    if (typeof arg1 === 'string') {
        jobId = arg1;
        btn = window.event ? (window.event.target.closest('button') || window.event.target) : null;
    } else {
        btn = arg1;
        jobId = arg2;
    }

    if (!btn) return;

    const isSaved = btn.textContent.includes('Saved');
    if (!isSaved) {
        btn.textContent = 'Saved ✓';
        btn.style.background = '#EFF6FF';
        btn.style.color = '#0A66C2';
        btn.style.borderColor = '#0A66C2';
        btn.style.fontWeight = '600';
    } else {
        btn.textContent = 'Save';
        btn.style.background = '#FFFFFF';
        btn.style.color = '#0A66C2';
        btn.style.borderColor = '#0A66C2';
    }
};

window.dismissJob = function (jobId) {
    if (window.event) window.event.stopPropagation();
    const item = window.event ? window.event.target.closest('.lk-job-list-item, .lk-stream-job-card') : null;
    const target = item || document.getElementById(`job-card-${jobId}`) || document.getElementById(`stream-card-${jobId}`);
    if (target) {
        target.style.transition = 'all 0.2s ease';
        target.style.opacity = '0';
        target.style.transform = 'scale(0.96) translateY(-4px)';
        setTimeout(() => {
            target.remove();
        }, 200);
    }
};

window.triggerSearch = function () {
    const q = document.getElementById('input-search-query')?.value || '';
    const loc = document.getElementById('input-search-location')?.value || '';
    loadJobs(q, loc);
};

/* ==========================================================================
   Three-Dots Menu & Toast Notification System
   ========================================================================== */

function showJobToast(message, type = 'info') {
    let container = document.getElementById('lk-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'lk-toast-container';
        container.style.cssText = `
            position: fixed;
            bottom: 24px;
            right: 24px;
            z-index: 99999;
            display: flex;
            flex-direction: column;
            gap: 10px;
            pointer-events: none;
        `;
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = 'lk-toast-item';
    toast.style.cssText = `
        background: #0F172A;
        color: #FFFFFF;
        padding: 12px 18px;
        border-radius: 8px;
        font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
        font-size: 13.5px;
        font-weight: 500;
        box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.2), 0 8px 10px -6px rgba(0, 0, 0, 0.1);
        display: flex;
        align-items: center;
        gap: 10px;
        opacity: 0;
        transform: translateY(12px) scale(0.96);
        transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
        pointer-events: auto;
    `;
    
    const iconSvg = type === 'success' ? 
        `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>` :
        `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#60A5FA" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`;

    toast.innerHTML = `${iconSvg} <span>${message}</span>`;
    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0) scale(1)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(8px) scale(0.96)';
        setTimeout(() => toast.remove(), 250);
    }, 3000);
}

window.toggleJobDetailMenu = function (jobId, event) {
    if (event) {
        event.stopPropagation();
        event.preventDefault();
    }
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    
    document.querySelectorAll('.lk-detail-dropdown-menu.show').forEach(m => {
        if (m !== targetMenu) m.classList.remove('show');
    });

    if (targetMenu) {
        targetMenu.classList.toggle('show');
    }
};

window.copyJobLink = function (jobId, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    if (targetMenu) targetMenu.classList.remove('show');

    const fullUrl = `${window.location.origin}/app/user/jobs/job-detail/job-detail.html?id=${jobId}`;
    navigator.clipboard.writeText(fullUrl).then(() => {
        showJobToast('Job link copied to clipboard', 'success');
    }).catch(() => {
        showJobToast('Job link copied: ' + fullUrl, 'info');
    });
};

window.shareJobFromMenu = function (jobId, jobTitle, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    if (targetMenu) targetMenu.classList.remove('show');

    const fullUrl = `${window.location.origin}/app/user/jobs/job-detail/job-detail.html?id=${jobId}`;
    if (navigator.share) {
        navigator.share({
            title: jobTitle || 'Job Opportunity',
            url: fullUrl
        }).catch(() => {});
    } else {
        window.copyJobLink(jobId, event);
    }
};

window.hideJobFromMenu = function (jobId, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    if (targetMenu) targetMenu.classList.remove('show');

    const cardEl = document.getElementById(`stream-card-${jobId}`);
    if (cardEl) {
        cardEl.style.transition = 'all 0.25s ease';
        cardEl.style.opacity = '0';
        cardEl.style.maxHeight = '0px';
        cardEl.style.overflow = 'hidden';
        setTimeout(() => {
            cardEl.remove();
            const remainingCards = document.querySelectorAll('.lk-stream-job-card');
            if (remainingCards.length > 0) {
                const nextId = remainingCards[0].id.replace('stream-card-', '');
                window.selectSplitJob(nextId);
            }
        }, 250);
    }
    showJobToast('Job hidden from feed', 'info');
};

window.reportJobFromMenu = function (jobId, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    if (targetMenu) targetMenu.classList.remove('show');

    showJobToast('Thank you. We will review this job listing.', 'success');
};

document.addEventListener('click', function (e) {
    if (!e.target.closest('.lk-detail-more-wrapper') && !e.target.closest('.lk-btn-sticky-more')) {
        document.querySelectorAll('.lk-detail-dropdown-menu.show').forEach(menu => {
            menu.classList.remove('show');
        });
    }
});

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initJobsPage);
} else {
    initJobsPage();
}
