import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { storage } from '/js/core/storage.js';
import { apiClient } from '/js/core/api-client.js';
import { jobsApi } from './jobs.api.js';
import { profileApi } from '../profile/profile.api.js';
import { renderJobDetailHTML } from './job-detail/job-detail.render.js';
import { renderJobCardHTML } from './job-card.render.js';
import { FollowButton } from '/js/components/follow/index.js';
import { initPreferencesModal } from './preferences-modal/preferences-modal.js';
import { initOpenToWorkModal } from './open-to-work-modal/open-to-work-modal.js';
import { initJobAlertsModal } from './job-alerts-modal/job-alerts-modal.js';
import { initEditJobAlertModal } from './edit-job-alert-modal/edit-job-alert-modal.js';
import { initPreferencesMatchModal } from './preferences-match-modal/preferences-match-modal.js';
import { recommendationTracker } from '/js/components/recommendation-tracker.js';
import { openApplyJobModal } from '../job-detail/apply-job-modal/apply-job-modal.js';

let allDbJobs = [];
let allJobsPool = [];
let currentLoadedJobs = [];
let savedJobsList = [];
let activeSelectedJobId = null;
let currentStreamPage = 0;
const STREAM_PAGE_SIZE = 8;

function savedJobStorageKey() {
    const user = storage.getUser() || {};
    const userKey = user.id || user.userId || user.email || user.username || 'anonymous';
    return `hyrr_saved_job_ids:${String(userKey).toLowerCase()}`;
}

function readCachedSavedJobIds() {
    try {
        const ids = JSON.parse(localStorage.getItem(savedJobStorageKey()) || '[]');
        return Array.isArray(ids) ? ids.map(String) : [];
    } catch (e) {
        return [];
    }
}

function escapeHtml(str) {
    if (!str && str !== 0) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

const activeFilters = {
    searchQuery: '',
    location: '',
    datePosted: 'any',
    easyApply: false,
    under10Applicants: false,
    workplace: [],
    experienceLevel: [],
    sort: 'RELEVANCE',
    page: 0,
    size: 20
};

let lastSearchError = null;
let isSearchLoading = false;
let currentSearchRequestId = 0;
let currentAbortController = null;
let lastActivePopoverTrigger = null;
let totalServerResultsCount = 0;
let totalServerPagesCount = 1;
let currentResultsAreRecommendations = false;
const dismissingJobIds = new Set();
const savingJobIds = new Set();

function announceToScreenReader(message) {
    const srEl = document.getElementById('jobs-sr-announcements');
    if (srEl) {
        srEl.textContent = '';
        setTimeout(() => {
            srEl.textContent = message;
        }, 50);
    }
}

function setSearchLoadingUI(isLoading, isRefresh) {
    const progressBar = document.getElementById('jobs-search-progress-bar');
    const defaultView = document.getElementById('default-jobs-view');
    const splitContainer = document.getElementById('split-view-container');
    const centerCol = document.getElementById('jobs-feed-center-col');

    if (isLoading) {
        if (progressBar) {
            progressBar.style.display = 'block';
            progressBar.classList.add('active');
        }
        if (defaultView) defaultView.setAttribute('aria-busy', 'true');
        if (splitContainer) splitContainer.setAttribute('aria-busy', 'true');

        if (isRefresh) {
            if (centerCol) centerCol.classList.add('lk-results-refreshing');
            if (splitContainer) splitContainer.classList.add('lk-results-refreshing');
            announceToScreenReader('Updating search results...');
        } else {
            announceToScreenReader('Searching jobs...');
        }
    } else {
        if (progressBar) {
            progressBar.classList.remove('active');
            progressBar.style.display = 'none';
        }
        if (defaultView) defaultView.setAttribute('aria-busy', 'false');
        if (splitContainer) splitContainer.setAttribute('aria-busy', 'false');
        if (centerCol) centerCol.classList.remove('lk-results-refreshing');
        if (splitContainer) splitContainer.classList.remove('lk-results-refreshing');
    }
}

window.retryLoadJobs = function () {
    loadJobs(activeFilters.searchQuery, activeFilters.location);
};

window.clearFiltersKeepKeyword = function () {
    activeFilters.datePosted = 'any';
    activeFilters.easyApply = false;
    activeFilters.under10Applicants = false;
    activeFilters.workplace = [];
    activeFilters.experienceLevel = [];
    activeFilters.sort = 'RELEVANCE';
    activeFilters.page = 0;

    const anyRadio = document.querySelector('input[name="datePostedOption"][value="any"]');
    if (anyRadio) anyRadio.checked = true;

    const relSortRadio = document.querySelector('input[name="sortOption"][value="RELEVANCE"]');
    if (relSortRadio) relSortRadio.checked = true;

    document.querySelectorAll('input[name="workplaceOption"]').forEach(cb => cb.checked = false);
    document.querySelectorAll('input[name="experienceOption"]').forEach(cb => cb.checked = false);

    updatePillUI('all');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};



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
    renderRecentSearches();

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

    const urlQ = params.get('q') || params.get('query');
    const urlLoc = params.get('location');
    const urlSort = params.get('sort') || params.get('sortBy');
    const urlWorkplace = params.get('workplace') || params.get('workMode');
    const urlExp = params.get('experienceLevel');
    const urlDate = params.get('datePosted') || params.get('postedWithin');
    const urlEasy = params.get('easyApply');
    const urlUnder10 = params.get('under10Applicants');
    const urlPage = params.get('page');

    if (urlQ) {
        activeFilters.searchQuery = urlQ;
        const stickyInput = document.getElementById('sticky-search-input');
        if (stickyInput) stickyInput.value = urlQ;
        const queryInput = document.getElementById('input-search-query');
        if (queryInput) queryInput.value = urlQ;
    }
    if (urlLoc) {
        activeFilters.location = urlLoc;
        const stickyLoc = document.getElementById('sticky-location-input');
        if (stickyLoc) stickyLoc.value = urlLoc;
        const locInput = document.getElementById('input-search-location');
        if (locInput) locInput.value = urlLoc;
    }
    if (urlSort) {
        activeFilters.sort = urlSort;
        const sortRadio = document.querySelector(`input[name="sortOption"][value="${urlSort}"]`);
        if (sortRadio) sortRadio.checked = true;
    }
    if (urlWorkplace) {
        activeFilters.workplace = urlWorkplace.split(',').map(s => s.trim()).filter(Boolean);
        document.querySelectorAll('input[name="workplaceOption"]').forEach(cb => {
            cb.checked = activeFilters.workplace.includes(cb.value);
        });
    }
    if (urlExp) {
        activeFilters.experienceLevel = urlExp.split(',').map(s => s.trim()).filter(Boolean);
        document.querySelectorAll('input[name="experienceOption"]').forEach(cb => {
            cb.checked = activeFilters.experienceLevel.includes(cb.value);
        });
    }
    if (urlDate) {
        activeFilters.datePosted = urlDate;
        const dateRadio = document.querySelector(`input[name="datePostedOption"][value="${urlDate}"]`);
        if (dateRadio) dateRadio.checked = true;
    }
    if (urlEasy === 'true') activeFilters.easyApply = true;
    if (urlUnder10 === 'true') activeFilters.under10Applicants = true;

    if (urlPage) {
        const rawPage = parseInt(urlPage, 10);
        activeFilters.page = rawPage > 1 ? rawPage - 1 : 0;
    }

    updatePillUI('all');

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
    await loadJobs(urlQ || '', urlLoc || '');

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
    let rawId = j.jobId || j.targetId || j.id;
    let id = String(rawId);
    let title = j.title || 'Untitled Role';
    let company = j.company || 'Enterprise Company';
    let location = j.location || 'Remote / On-site';
    let employmentType = j.employmentType || 'Full-time';
    let department = j.department || 'Engineering';
    let salary = (j.compensation && j.compensation.displayLabel) || j.salary;
    if (!salary) {
        if (j.isSalaryDisclosed === false) {
            salary = j.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed';
        } else if (j.salaryRange) {
            salary = j.salaryRange;
        } else {
            salary = 'Salary not disclosed';
        }
    }
    let description = j.description || 'No detailed description provided for this job posting in the database.';

    const lowLoc = location.toLowerCase();
    const workplaceType = j.workplaceType || (lowLoc.includes('remote') ? 'Remote' : (lowLoc.includes('hybrid') ? 'Hybrid' : 'On-site'));
    const lowTitle = title.toLowerCase();
    const experienceLevel = j.experienceLevel || (
        lowTitle.includes('lead') || lowTitle.includes('staff') || lowTitle.includes('architect') || lowTitle.includes('principal') ? 'Lead / Staff' :
        lowTitle.includes('director') || lowTitle.includes('head') || lowTitle.includes('vp') ? 'Director / Executive' :
        lowTitle.includes('intern') || lowTitle.includes('junior') || lowTitle.includes('associate') ? 'Entry-level' : 'Mid-Senior level'
    );
    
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
    else if (lowComp.includes('hcl')) companyClass = 'hcltech';
    else if (lowComp.includes('tcs') || lowComp.includes('tata')) companyClass = 'tcs';

    let postedTime = j.freshnessLabel || j.postedTime;
    if (!postedTime) {
        const pubDate = j.publishedAt || j.createdAt;
        if (pubDate) {
            const date = new Date(pubDate);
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
    }
    if (!postedTime) postedTime = 'Recently posted';

    let matchScore = null;
    let matchResult = j.matchResult || j.canonicalMatchResult || null;
    let isMatchScoreAvailable = false;
    let matchedSkills = [];
    let missingSkills = [];
    let matchSummaryExplanation = null;

    if (matchResult && matchResult.scoreAvailable && typeof matchResult.matchScore === 'number') {
        matchScore = Math.round(matchResult.matchScore);
        isMatchScoreAvailable = true;
        matchedSkills = matchResult.matchedRequiredSkills || [];
        missingSkills = matchResult.missingRequiredSkills || [];
        matchSummaryExplanation = matchResult.summaryExplanation || null;
    } else if (j.isMatchScoreAvailable && typeof j.matchScore === 'number') {
        matchScore = Math.round(j.matchScore);
        isMatchScoreAvailable = true;
        matchedSkills = j.matchedSkills || [];
        missingSkills = j.missingSkills || [];
        matchSummaryExplanation = j.matchSummaryExplanation || null;
    }

    const status = String(j.status || 'ACTIVE').toUpperCase();
    const unavailableStatuses = new Set(['CLOSED', 'EXPIRED', 'REMOVED', 'CANCELLED', 'ARCHIVED']);
    const expiredByDate = Boolean(j.expiresAt && new Date(j.expiresAt).getTime() < Date.now());
    const isAvailable = j.isAvailable !== false && !unavailableStatuses.has(status) && !expiredByDate;

    return {
        id: id,
        rawId: rawId,
        companyId: j.companyId || null,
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
        createdAt: j.createdAt,
        workplaceType: workplaceType,
        experienceLevel: experienceLevel,
        applicantsCount: j.applicationsCount || 0,
        requireResume: j.requireResume !== false,
        status: j.status || 'ACTIVE',
        isAvailable: isAvailable,
        canApply: j.canApply !== undefined ? Boolean(j.canApply) : isAvailable && j.hasApplied !== true,
        easyApply: true,
        earlyApplicant: (j.applicationsCount || 0) < 10,
        matchScore: matchScore,
        matchResult: matchResult,
        explanation: j.explanation || (matchResult ? matchResult.summaryExplanation : null),
        matchHighlights: j.matchHighlights || [],
        matchedSkills: j.matchedSkills || (matchResult ? matchResult.matchedRequiredSkills : []),
        companyLogoUrl: j.companyLogoUrl || j.logoUrl || null,
        isCompanyVerified: j.isCompanyVerified === true || j.employerVerificationStatus === 'VERIFIED',
        employerVerificationStatus: j.employerVerificationStatus || (j.isCompanyVerified ? 'VERIFIED' : 'UNVERIFIED'),
        companyProfileUrl: j.companyProfileUrl || (j.companyId ? `/app/user/view-company/view-company.html?companyId=${j.companyId}` : null),
        trustBadgeLabel: j.trustBadgeLabel || (j.isCompanyVerified ? 'Verified Employer' : null),
        isSalaryDisclosed: j.isSalaryDisclosed !== false,
        isSalaryNegotiable: j.isSalaryNegotiable === true,
        compensation: j.compensation || null,
        workplaceArrangement: j.workplaceArrangement || null,
        requirementsSummary: j.requirementsSummary || null,
        informationHandling: j.informationHandling || null,
        publishedAt: j.publishedAt || null,
        updatedAt: j.updatedAt || null,
        expiresAt: j.expiresAt || null,
        freshnessLabel: postedTime,
        freshnessCategory: j.freshnessCategory || 'NORMAL',
        isClosingSoon: j.isClosingSoon === true || j.freshnessCategory === 'CLOSING_SOON',
        isMatchScoreAvailable: isMatchScoreAvailable,
        matchedSkills: matchedSkills,
        missingSkills: missingSkills,
        matchSummaryExplanation: matchSummaryExplanation,
        hasApplied: j.hasApplied === true,
        isSaved: j.isSaved === true || j.isStarred === true,
        isStarred: j.isStarred === true || j.isSaved === true,
        starCount: Number(j.starCount ?? j.totalStars ?? j.savedCount ?? 0),
        savedCount: Number(j.savedCount ?? j.starCount ?? j.totalStars ?? 0),
        isFeatured: j.isFeatured === true,
        promotionTier: j.promotionTier || null,
        promotionExpiresAt: j.promotionExpiresAt || null,
        badges: [
            ...(j.isFeatured === true ? [{ type: 'featured', text: (j.promotionTier === 'URGENT_HIRING' ? 'Urgent' : 'Featured') }] : []),
            ...(matchScore !== null ? [{ type: 'match-score', text: `${matchScore}% Match` }] : []),
            ...(j.isCompanyVerified === true ? [{ type: 'verified', text: 'Verified Employer' }] : []),
            { type: 'easy-apply', text: 'Easy Apply' },
            { type: 'meta', text: postedTime }
        ],
        activelyRecruiting: true
    };
}

async function loadJobs(query, location, options = {}) {
    const requestId = ++currentSearchRequestId;
    const skipHistory = options.skipHistory === true;
    const pushState = options.pushState === true;

    if (currentAbortController) {
        try {
            currentAbortController.abort();
        } catch (abortErr) {
            // Ignore abort error
        }
    }
    currentAbortController = new AbortController();
    const abortSignal = currentAbortController.signal;

    if (query !== undefined && query !== null) activeFilters.searchQuery = String(query).trim();
    if (location !== undefined && location !== null) activeFilters.location = String(location).trim();

    isSearchLoading = true;
    lastSearchError = null;

    const isRefresh = (allJobsPool && allJobsPool.length > 0);
    setSearchLoadingUI(true, isRefresh);

    const effectiveQuery = (activeFilters.searchQuery || '').trim();
    const effectiveLocation = (activeFilters.location || '').trim();
    const hasCustomFilters = Boolean(
        effectiveQuery ||
        effectiveLocation ||
        (activeFilters.workplace && activeFilters.workplace.length > 0) ||
        (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) ||
        (activeFilters.datePosted && activeFilters.datePosted !== 'any') ||
        activeFilters.easyApply ||
        activeFilters.under10Applicants
    );

    let suppressedIds = new Set();
    if (!hasCustomFilters) {
        try {
            const suppRes = await jobsApi.getSuppressedRecommendations('JOBS');
            if (suppRes && suppRes.data && Array.isArray(suppRes.data)) {
                suppressedIds = new Set(suppRes.data.map(String));
            }
        } catch (e) {
            console.debug('[Jobs] Could not load suppressed job IDs:', e);
        }
    }

    // Module 05 / 31: Synchronize saved jobs from authoritative backend persistence
    try {
        const savedRes = await jobsApi.getSavedJobs(0, 100);
        if (savedRes && savedRes.data && Array.isArray(savedRes.data.content)) {
            const backendSavedIds = savedRes.data.content
                .filter(Boolean)
                .map(j => String(j.jobId || j.targetId || j.id));
            localStorage.setItem(savedJobStorageKey(), JSON.stringify(backendSavedIds));
            const savedEl = document.getElementById('sidebar-count-saved');
            if (savedEl) savedEl.textContent = backendSavedIds.length;
        }
    } catch (sErr) {
        console.debug('[Jobs] Could not pre-fetch saved jobs from backend:', sErr);
    }

    try {
        let res;
        let postedWithinDays = null;
        if (activeFilters.datePosted === '24h') postedWithinDays = 1;
        else if (activeFilters.datePosted === 'week') postedWithinDays = 7;
        else if (activeFilters.datePosted === 'month') postedWithinDays = 30;

        const searchParams = {
            page: activeFilters.page || 0,
            size: activeFilters.size || 20,
            q: effectiveQuery,
            location: effectiveLocation,
            workplace: activeFilters.workplace,
            experienceLevels: activeFilters.experienceLevel,
            postedWithin: postedWithinDays,
            easyApply: activeFilters.easyApply || undefined,
            under10Applicants: activeFilters.under10Applicants || undefined,
            sort: activeFilters.sort || 'RELEVANCE'
        };

        const searchOptions = { signal: abortSignal };

        currentResultsAreRecommendations = !hasCustomFilters;
        if (hasCustomFilters) {
            res = await jobsApi.searchJobs(searchParams, searchOptions);
        } else {
            // Default discovery feed uses recommendation engine
            const recParams = {
                page: activeFilters.page || 0,
                size: activeFilters.size || 20,
                sort: activeFilters.sort || 'RELEVANCE'
            };
            res = await jobsApi.getRecommendedJobs(recParams, searchOptions);
            if (!res || !res.data || !res.data.content || res.data.content.length === 0) {
                currentResultsAreRecommendations = false;
                res = await jobsApi.searchJobs(searchParams, searchOptions);
            }
        }

        // Stale response guard (Race condition protection)
        if (requestId !== currentSearchRequestId || abortSignal.aborted) {
            console.debug(`[Jobs] Stale response discarded (req #${requestId} < #${currentSearchRequestId})`);
            return;
        }

        if (res && res.data && Array.isArray(res.data.content)) {
            allDbJobs = res.data.content
                .map(normalizeDbJob)
                .filter(Boolean)
                .filter(job => !currentResultsAreRecommendations || !suppressedIds.has(String(job.id)))
                .map(job => ({ ...job, isRecommendation: currentResultsAreRecommendations }));
            totalServerResultsCount = typeof res.data.totalElements === 'number' ? res.data.totalElements : allDbJobs.length;
            totalServerPagesCount = typeof res.data.totalPages === 'number' ? res.data.totalPages : Math.max(1, Math.ceil(totalServerResultsCount / (activeFilters.size || 20)));
        } else {
            allDbJobs = [];
            totalServerResultsCount = 0;
            totalServerPagesCount = 1;
        }
    } catch (e) {
        if (e.name === 'AbortError' || (abortSignal && abortSignal.aborted) || requestId !== currentSearchRequestId) {
            console.debug(`[Jobs] Search request #${requestId} cancelled or superseded`);
            return;
        }
        console.error('[Jobs] Error fetching jobs:', e);
        lastSearchError = e;
        allDbJobs = [];
        totalServerResultsCount = 0;
        totalServerPagesCount = 1;
        announceToScreenReader('Error: Unable to load search results.');
    } finally {
        if (requestId === currentSearchRequestId) {
            isSearchLoading = false;
            setSearchLoadingUI(false, isRefresh);
        }
    }

    if (requestId !== currentSearchRequestId) return;

    // Authoritative real database results
    allJobsPool = [...allDbJobs];
    currentLoadedJobs = [...allJobsPool];

    if (!skipHistory) {
        syncUrlWithFilters(pushState);
    }
    renderAllJobViews();

    if (!lastSearchError) {
        if (totalServerResultsCount === 0) {
            announceToScreenReader('Search complete. No jobs found matching your criteria.');
        } else {
            announceToScreenReader(`Search complete. ${totalServerResultsCount} ${totalServerResultsCount === 1 ? 'job' : 'jobs'} found.`);
        }
    }
}

function syncUrlWithFilters(pushState = false) {
    if (!window.history) return;
    const p = new URLSearchParams(window.location.search);
    if (activeFilters.searchQuery) p.set('q', activeFilters.searchQuery);
    else p.delete('q');

    if (activeFilters.location) p.set('location', activeFilters.location);
    else p.delete('location');

    if (activeFilters.datePosted && activeFilters.datePosted !== 'any') p.set('datePosted', activeFilters.datePosted);
    else p.delete('datePosted');

    if (activeFilters.workplace && activeFilters.workplace.length > 0) p.set('workplace', activeFilters.workplace.join(','));
    else p.delete('workplace');

    if (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) p.set('experienceLevel', activeFilters.experienceLevel.join(','));
    else p.delete('experienceLevel');

    if (activeFilters.easyApply) p.set('easyApply', 'true');
    else p.delete('easyApply');

    if (activeFilters.under10Applicants) p.set('under10Applicants', 'true');
    else p.delete('under10Applicants');

    if (activeFilters.sort && activeFilters.sort !== 'RELEVANCE') p.set('sort', activeFilters.sort);
    else p.delete('sort');

    if (activeFilters.page > 0) p.set('page', String(activeFilters.page + 1));
    else p.delete('page');

    const qs = p.toString();
    const newUrl = window.location.pathname + (qs ? '?' + qs : '') + window.location.hash;
    const currentUrl = window.location.pathname + window.location.search + window.location.hash;

    if (newUrl !== currentUrl) {
        if (pushState && window.history.pushState) {
            window.history.pushState({ ...activeFilters }, '', newUrl);
        } else if (window.history.replaceState) {
            window.history.replaceState({ ...activeFilters }, '', newUrl);
        }
    }

    try {
        if (typeof sessionStorage !== 'undefined') {
            sessionStorage.setItem('hyrr_last_jobs_search_url', window.location.href);
        }
    } catch (_) {}
}

function applyFilters() {
    syncUrlWithFilters();
    currentLoadedJobs = [...allJobsPool];
    renderAllJobViews();
}

function renderErrorStateHtml(err) {
    const status = err ? (err.status || err.statusCode || (err.response && err.response.status) || 0) : 0;
    const isAuthError = status === 401 || status === 403;
    const isBadRequest = status === 400;

    if (isAuthError) {
        const returnUrl = encodeURIComponent(window.location.pathname + window.location.search);
        return `
            <div class="lk-jobs-state-card auth-error" role="alert" style="grid-column: 1 / -1; padding: 40px 20px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px solid #FCD34D; margin: 8px 0;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="1.8" style="margin-bottom: 10px;">
                    <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
                    <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
                </svg>
                <h4 style="font-size: 15px; font-weight: 700; color: #92400E; margin: 0 0 6px 0;">Session expired or sign-in required</h4>
                <p style="font-size: 13px; color: #64748B; margin: 0 0 16px 0;">Your authentication session has expired. Please sign in to view personalized job matching and results.</p>
                <a href="/auth/login/?redirect=${returnUrl}" class="lk-btn-popover-apply" style="margin: 0 auto; display: inline-flex; align-items: center; justify-content: center; text-decoration: none; cursor: pointer;">
                    Sign in to continue
                </a>
            </div>
        `;
    }

    if (isBadRequest) {
        return `
            <div class="lk-jobs-state-card error" role="alert" style="grid-column: 1 / -1; padding: 40px 20px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px solid #FCA5A5; margin: 8px 0;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="1.8" style="margin-bottom: 10px;">
                    <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
                </svg>
                <h4 style="font-size: 15px; font-weight: 700; color: #991B1B; margin: 0 0 6px 0;">Invalid search criteria</h4>
                <p style="font-size: 13px; color: #64748B; margin: 0 0 16px 0;">The server could not process the search request with the selected parameters. Resetting your filters may resolve this issue.</p>
                <button class="lk-btn-popover-apply" onclick="window.resetSubnavFilters()" style="margin: 0 auto; display: inline-flex; cursor: pointer;">
                    Reset all filters
                </button>
            </div>
        `;
    }

    return `
        <div class="lk-jobs-state-card error" role="alert" style="grid-column: 1 / -1; padding: 40px 20px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px solid #FCA5A5; margin: 8px 0;">
            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="1.8" style="margin-bottom: 10px;">
                <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
            </svg>
            <h4 style="font-size: 15px; font-weight: 700; color: #991B1B; margin: 0 0 6px 0;">Unable to load search results</h4>
            <p style="font-size: 13px; color: #64748B; margin: 0 0 16px 0;">We encountered a network or server issue while retrieving jobs. Your search criteria have been preserved.</p>
            <button class="lk-btn-popover-apply" onclick="window.retryLoadJobs()" style="margin: 0 auto; display: inline-flex; cursor: pointer;">
                Retry search
            </button>
        </div>
    `;
}

function renderEmptyStateHtml() {
    const q = (activeFilters.searchQuery || '').trim();
    const loc = (activeFilters.location || '').trim();
    const hasFilters = Boolean(
        (activeFilters.workplace && activeFilters.workplace.length > 0) ||
        (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) ||
        (activeFilters.datePosted && activeFilters.datePosted !== 'any') ||
        activeFilters.easyApply ||
        activeFilters.under10Applicants ||
        (activeFilters.sort && activeFilters.sort !== 'RELEVANCE')
    );
    const isFiltered = Boolean(q || loc || hasFilters);

    if (!isFiltered) {
        return `
            <div class="lk-jobs-state-card empty" style="grid-column: 1 / -1; padding: 40px 20px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px dashed #CBD5E1; margin: 8px 0;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8" style="margin-bottom: 10px;">
                    <rect x="2" y="7" width="20" height="14" rx="2" ry="2"/>
                    <path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/>
                </svg>
                <h4 style="font-size: 15px; font-weight: 700; color: #1E293B; margin: 0 0 6px 0;">No jobs currently available</h4>
                <p style="font-size: 13px; color: #64748B; margin: 0 0 16px 0;">There are currently no open positions posted. Check back soon for new opportunities.</p>
                <button class="lk-btn-popover-apply" onclick="window.retryLoadJobs()" style="margin: 0 auto; display: inline-flex; cursor: pointer;">
                    Refresh jobs
                </button>
            </div>
        `;
    }

    let subtitle = 'Try adjusting or resetting your search keywords and filter criteria.';
    if (q) {
        subtitle = `No jobs found matching "${escapeHtml(q)}". Try adjusting your keywords or clearing active filters.`;
    }

    return `
        <div class="lk-jobs-state-card empty" style="grid-column: 1 / -1; padding: 40px 20px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px dashed #CBD5E1; margin: 8px 0;">
            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8" style="margin-bottom: 10px;">
                <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
            </svg>
            <h4 style="font-size: 15px; font-weight: 700; color: #1E293B; margin: 0 0 6px 0;">No jobs found matching your criteria</h4>
            <p style="font-size: 13px; color: #64748B; margin: 0 0 16px 0;">${subtitle}</p>
            <div style="display: flex; gap: 8px; justify-content: center; flex-wrap: wrap;">
                <button class="lk-btn-popover-apply" onclick="window.resetSubnavFilters()" style="display: inline-flex; cursor: pointer;">
                    Reset all filters
                </button>
                ${(q && hasFilters) ? `
                    <button class="lk-btn-secondary-action" onclick="window.clearFiltersKeepKeyword()" style="display: inline-flex; cursor: pointer; padding: 6px 14px; border: 1px solid #CBD5E1; border-radius: 6px; background: #F8FAFC; color: #334155; font-size: 13px; font-weight: 600;">
                        Clear filters only
                    </button>
                ` : ''}
            </div>
        </div>
    `;
}

function renderAllJobViews() {
    const premiumSectionCard = document.getElementById('premium-jobs-section-card');
    const premiumContainer = document.getElementById('premium-jobs-container');
    const prefCard = document.getElementById('preferences-jobs-card');
    const prefContainer = document.getElementById('jobs-container');
    const moreCard = document.getElementById('more-jobs-card');
    const moreContainer = document.getElementById('more-jobs-container');

    const totalCount = currentLoadedJobs.length;

    if (lastSearchError) {
        const errorHtml = renderErrorStateHtml(lastSearchError);
        if (premiumContainer) premiumContainer.innerHTML = errorHtml;
        if (prefCard) prefCard.style.display = 'none';
        if (moreCard) moreCard.style.display = 'none';
        renderSplitStream();
        return;
    }

    if (totalCount === 0) {
        const emptyHtml = renderEmptyStateHtml();
        if (premiumContainer) premiumContainer.innerHTML = emptyHtml;
        if (prefCard) prefCard.style.display = 'none';
        if (moreCard) moreCard.style.display = 'none';
        renderSplitStream();
        return;
    }

    if (premiumSectionCard) premiumSectionCard.style.display = 'block';

    const premiumBatch = currentLoadedJobs.slice(0, 3);
    const prefBatch = currentLoadedJobs.slice(3, 7);
    const moreBatch = currentLoadedJobs.slice(7);

    if (premiumContainer) {
        premiumContainer.innerHTML = premiumBatch.map(j => renderJobCard(j, 'premium')).join('');
    }

    if (prefCard) {
        if (prefBatch.length > 0) {
            prefCard.style.display = 'block';
            if (prefContainer) prefContainer.innerHTML = prefBatch.map(j => renderJobCard(j, 'recommended')).join('');
        } else {
            prefCard.style.display = 'none';
        }
    }

    if (moreCard) {
        if (moreBatch.length > 0) {
            moreCard.style.display = 'block';
            if (moreContainer) moreContainer.innerHTML = moreBatch.map(j => renderJobCard(j, 'more')).join('');
        } else {
            moreCard.style.display = 'none';
        }
    }

    renderSplitStream();
    renderSuggestedJobsSidebar();

    // Module 07: Viewport-accurate recommendation impression observation
    if (premiumContainer) recommendationTracker.observeElements(premiumContainer);
    if (prefContainer) recommendationTracker.observeElements(prefContainer);
    if (moreContainer) recommendationTracker.observeElements(moreContainer);
}

function renderJobCard(job, category = 'recommended') {
    return renderJobCardHTML(job, category);
}

function updatePillUI(key) {
    if (key === 'easy' || key === 'all') {
        const pill = document.getElementById('pill-easy-apply');
        if (pill) {
            if (activeFilters.easyApply) {
                pill.classList.add('active');
                pill.setAttribute('aria-pressed', 'true');
            } else {
                pill.classList.remove('active');
                pill.setAttribute('aria-pressed', 'false');
            }
        }
    }

    if (key === 'under10' || key === 'all') {
        const pill = document.getElementById('pill-under-10');
        if (pill) {
            if (activeFilters.under10Applicants) {
                pill.classList.add('active');
                pill.setAttribute('aria-pressed', 'true');
            } else {
                pill.classList.remove('active');
                pill.setAttribute('aria-pressed', 'false');
            }
        }
    }

    if (key === 'datePosted' || key === 'all') {
        const pill = document.getElementById('pill-date-posted');
        const txt = document.getElementById('txt-date-posted');
        if (pill && txt) {
            if (activeFilters.datePosted && activeFilters.datePosted !== 'any') {
                pill.classList.add('active');
                if (activeFilters.datePosted === '24h') txt.textContent = 'Date: Past 24 hours';
                else if (activeFilters.datePosted === 'week') txt.textContent = 'Date: Past week';
                else if (activeFilters.datePosted === 'month') txt.textContent = 'Date: Past month';
            } else {
                pill.classList.remove('active');
                txt.textContent = 'Date posted';
            }
        }
    }

    if (key === 'workplace' || key === 'all') {
        const pill = document.getElementById('pill-workplace');
        const txt = document.getElementById('txt-workplace');
        if (pill && txt) {
            if (activeFilters.workplace && activeFilters.workplace.length > 0) {
                pill.classList.add('active');
                txt.textContent = 'Workplace: ' + activeFilters.workplace.join(' / ');
            } else {
                pill.classList.remove('active');
                txt.textContent = 'Workplace';
            }
        }
    }

    if (key === 'experience' || key === 'all') {
        const pill = document.getElementById('pill-experience');
        const txt = document.getElementById('txt-experience');
        if (pill && txt) {
            if (activeFilters.experienceLevel && activeFilters.experienceLevel.length > 0) {
                pill.classList.add('active');
                txt.textContent = 'Experience: ' + activeFilters.experienceLevel.join(' / ');
            } else {
                pill.classList.remove('active');
                txt.textContent = 'Experience level';
            }
        }
    }

    if (key === 'sort' || key === 'all') {
        const pill = document.getElementById('pill-sort');
        const txt = document.getElementById('txt-sort');
        if (pill && txt) {
            const sortMode = activeFilters.sort || 'RELEVANCE';
            if (sortMode !== 'RELEVANCE') {
                pill.classList.add('active');
                if (sortMode === 'MATCH_SCORE') txt.textContent = 'Sort: Match score';
                else if (sortMode === 'RECENT') txt.textContent = 'Sort: Most recent';
                else if (sortMode === 'SALARY_DESC') txt.textContent = 'Sort: Highest salary';
            } else {
                pill.classList.remove('active');
                txt.textContent = 'Sort: Most relevant';
            }
        }
    }
}

const POPOVER_MAPPINGS = [
    { popId: 'lk-date-posted-popover', pillId: 'pill-date-posted' },
    { popId: 'lk-workplace-popover', pillId: 'pill-workplace' },
    { popId: 'lk-experience-popover', pillId: 'pill-experience' },
    { popId: 'lk-sort-popover', pillId: 'pill-sort' }
];

function closeAllPopovers() {
    POPOVER_MAPPINGS.forEach(({ popId, pillId }) => {
        const el = document.getElementById(popId);
        if (el) el.style.display = 'none';
        const pill = document.getElementById(pillId);
        if (pill) pill.setAttribute('aria-expanded', 'false');
    });
}

function closeAllPopoversExcept(exceptId) {
    POPOVER_MAPPINGS.forEach(({ popId, pillId }) => {
        if (popId !== exceptId) {
            const el = document.getElementById(popId);
            if (el) el.style.display = 'none';
            const pill = document.getElementById(pillId);
            if (pill) pill.setAttribute('aria-expanded', 'false');
        }
    });
}

// Window Subnav Filter Handlers
window.triggerHeaderFilterSearch = function (saveHistory = false) {
    const input = document.getElementById('sticky-search-input');
    const val = input ? input.value.trim() : '';
    const locInput = document.getElementById('sticky-location-input');
    const locVal = locInput ? locInput.value.trim() : '';
    activeFilters.searchQuery = val;
    activeFilters.location = locVal;
    activeFilters.page = 0;
    if (saveHistory && val) {
        saveRecentSearch(val);
    }
    loadJobs(val, locVal, { pushState: saveHistory });
};

window.toggleDatePostedDropdown = function (event) {
    if (event) event.stopPropagation();
    closeAllPopoversExcept('lk-date-posted-popover');
    const pop = document.getElementById('lk-date-posted-popover');
    const pill = document.getElementById('pill-date-posted');
    if (pop) {
        const isOpening = pop.style.display === 'none' || !pop.style.display;
        pop.style.display = isOpening ? 'block' : 'none';
        if (pill) pill.setAttribute('aria-expanded', isOpening ? 'true' : 'false');
        if (isOpening) lastActivePopoverTrigger = pill;
    }
};

window.resetDatePostedFilter = function (event) {
    if (event) event.stopPropagation();
    activeFilters.datePosted = 'any';
    activeFilters.page = 0;
    const anyRadio = document.querySelector('input[name="datePostedOption"][value="any"]');
    if (anyRadio) anyRadio.checked = true;
    updatePillUI('datePosted');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.applyDatePostedFilter = function (event) {
    if (event) event.stopPropagation();
    const checked = document.querySelector('input[name="datePostedOption"]:checked');
    activeFilters.datePosted = checked ? checked.value : 'any';
    activeFilters.page = 0;
    updatePillUI('datePosted');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.toggleWorkplaceDropdown = function (event) {
    if (event) event.stopPropagation();
    closeAllPopoversExcept('lk-workplace-popover');
    const pop = document.getElementById('lk-workplace-popover');
    const pill = document.getElementById('pill-workplace');
    if (pop) {
        const isOpening = pop.style.display === 'none' || !pop.style.display;
        pop.style.display = isOpening ? 'block' : 'none';
        if (pill) pill.setAttribute('aria-expanded', isOpening ? 'true' : 'false');
        if (isOpening) lastActivePopoverTrigger = pill;
    }
};

window.resetWorkplaceFilter = function (event) {
    if (event) event.stopPropagation();
    activeFilters.workplace = [];
    activeFilters.page = 0;
    document.querySelectorAll('input[name="workplaceOption"]').forEach(cb => cb.checked = false);
    updatePillUI('workplace');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.applyWorkplaceFilter = function (event) {
    if (event) event.stopPropagation();
    const checked = Array.from(document.querySelectorAll('input[name="workplaceOption"]:checked')).map(cb => cb.value);
    activeFilters.workplace = checked;
    activeFilters.page = 0;
    updatePillUI('workplace');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.toggleExperienceDropdown = function (event) {
    if (event) event.stopPropagation();
    closeAllPopoversExcept('lk-experience-popover');
    const pop = document.getElementById('lk-experience-popover');
    const pill = document.getElementById('pill-experience');
    if (pop) {
        const isOpening = pop.style.display === 'none' || !pop.style.display;
        pop.style.display = isOpening ? 'block' : 'none';
        if (pill) pill.setAttribute('aria-expanded', isOpening ? 'true' : 'false');
        if (isOpening) lastActivePopoverTrigger = pill;
    }
};

window.resetExperienceFilter = function (event) {
    if (event) event.stopPropagation();
    activeFilters.experienceLevel = [];
    activeFilters.page = 0;
    document.querySelectorAll('input[name="experienceOption"]').forEach(cb => cb.checked = false);
    updatePillUI('experience');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.applyExperienceFilter = function (event) {
    if (event) event.stopPropagation();
    const checked = Array.from(document.querySelectorAll('input[name="experienceOption"]:checked')).map(cb => cb.value);
    activeFilters.experienceLevel = checked;
    activeFilters.page = 0;
    updatePillUI('experience');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.toggleSubnavFilter = function (type, btn) {
    activeFilters.page = 0;
    if (type === 'easy') {
        activeFilters.easyApply = !activeFilters.easyApply;
        updatePillUI('easy');
        loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
    } else if (type === 'under10') {
        activeFilters.under10Applicants = !activeFilters.under10Applicants;
        updatePillUI('under10');
        loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
    } else if (type === 'hybrid') {
        window.toggleWorkplaceDropdown(window.event);
    } else if (type === 'experience') {
        window.toggleExperienceDropdown(window.event);
    }
};

window.toggleSortDropdown = function (event) {
    if (event) event.stopPropagation();
    closeAllPopoversExcept('lk-sort-popover');
    const pop = document.getElementById('lk-sort-popover');
    const pill = document.getElementById('pill-sort');
    if (pop) {
        const isOpening = pop.style.display === 'none' || !pop.style.display;
        pop.style.display = isOpening ? 'block' : 'none';
        if (pill) pill.setAttribute('aria-expanded', isOpening ? 'true' : 'false');
        if (isOpening) lastActivePopoverTrigger = pill;
    }
};

window.resetSortOption = function (event) {
    if (event) event.stopPropagation();
    activeFilters.sort = 'RELEVANCE';
    activeFilters.page = 0;
    const relRadio = document.querySelector('input[name="sortOption"][value="RELEVANCE"]');
    if (relRadio) relRadio.checked = true;
    updatePillUI('sort');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.applySortOption = function (event) {
    if (event) event.stopPropagation();
    const checked = document.querySelector('input[name="sortOption"]:checked');
    activeFilters.sort = checked ? checked.value : 'RELEVANCE';
    activeFilters.page = 0;
    updatePillUI('sort');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

window.resetSubnavFilters = function () {
    activeFilters.searchQuery = '';
    activeFilters.location = '';
    activeFilters.datePosted = 'any';
    activeFilters.easyApply = false;
    activeFilters.under10Applicants = false;
    activeFilters.workplace = [];
    activeFilters.experienceLevel = [];
    activeFilters.sort = 'RELEVANCE';
    activeFilters.page = 0;

    const searchInput = document.getElementById('sticky-search-input');
    if (searchInput) searchInput.value = '';
    const locInput = document.getElementById('sticky-location-input');
    if (locInput) locInput.value = '';
    const globalSearch = document.getElementById('usr-global-search');
    if (globalSearch) globalSearch.value = '';

    const anyRadio = document.querySelector('input[name="datePostedOption"][value="any"]');
    if (anyRadio) anyRadio.checked = true;

    const relSortRadio = document.querySelector('input[name="sortOption"][value="RELEVANCE"]');
    if (relSortRadio) relSortRadio.checked = true;

    document.querySelectorAll('input[name="workplaceOption"]').forEach(cb => cb.checked = false);
    document.querySelectorAll('input[name="experienceOption"]').forEach(cb => cb.checked = false);

    updatePillUI('all');
    closeAllPopovers();
    loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
};

// Split View Navigation and Rendering Functions
let currentActiveCategory = 'recommended';

window.enterSplitView = async function (jobId, category, skipPushState = false) {
    try {
        if (typeof sessionStorage !== 'undefined') {
            sessionStorage.setItem('hyrr_last_jobs_search_url', window.location.href);
        }
    } catch (_) {}
    if (jobId) {
        recommendationTracker.trackClick('JOBS', jobId, null, null, category || 'RECOMMENDED_FEED');
    }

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

    if (allJobsPool.length === 0) {
        await loadJobs();
    }

    currentActiveCategory = category || 'recommended';
    if (!currentLoadedJobs || currentLoadedJobs.length === 0) {
        currentLoadedJobs = [...allJobsPool];
    }

    let targetJobId = jobId;
    if (!targetJobId || !allJobsPool.some(j => String(j.id) === String(targetJobId))) {
        targetJobId = (currentLoadedJobs[0] ? currentLoadedJobs[0].id : (allJobsPool[0] ? allJobsPool[0].id : null));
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
    const p = new URLSearchParams(window.location.search);
    const hash = window.location.hash || '';

    // Restore query filters from URL
    activeFilters.searchQuery = p.get('q') || p.get('query') || '';
    activeFilters.location = p.get('location') || '';
    activeFilters.sort = p.get('sort') || p.get('sortBy') || 'RELEVANCE';
    activeFilters.workplace = p.get('workplace') ? p.get('workplace').split(',').map(s => s.trim()).filter(Boolean) : [];
    activeFilters.experienceLevel = p.get('experienceLevel') ? p.get('experienceLevel').split(',').map(s => s.trim()).filter(Boolean) : [];
    activeFilters.datePosted = p.get('datePosted') || p.get('postedWithin') || 'any';
    activeFilters.easyApply = p.get('easyApply') === 'true';
    activeFilters.under10Applicants = p.get('under10Applicants') === 'true';

    const rawPage = parseInt(p.get('page') || '0', 10);
    activeFilters.page = rawPage > 1 ? rawPage - 1 : 0;

    // Synchronize DOM controls
    const stickyInput = document.getElementById('sticky-search-input');
    if (stickyInput) stickyInput.value = activeFilters.searchQuery;
    const queryInput = document.getElementById('input-search-query');
    if (queryInput) queryInput.value = activeFilters.searchQuery;

    const stickyLoc = document.getElementById('sticky-location-input');
    if (stickyLoc) stickyLoc.value = activeFilters.location;
    const locInput = document.getElementById('input-search-location');
    if (locInput) locInput.value = activeFilters.location;

    const dateRadio = document.querySelector(`input[name="datePostedOption"][value="${activeFilters.datePosted}"]`);
    if (dateRadio) dateRadio.checked = true;

    const sortRadio = document.querySelector(`input[name="sortOption"][value="${activeFilters.sort}"]`);
    if (sortRadio) sortRadio.checked = true;

    document.querySelectorAll('input[name="workplaceOption"]').forEach(cb => {
        cb.checked = activeFilters.workplace.includes(cb.value);
    });

    document.querySelectorAll('input[name="experienceOption"]').forEach(cb => {
        cb.checked = activeFilters.experienceLevel.includes(cb.value);
    });

    updatePillUI('all');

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

    loadJobs(activeFilters.searchQuery, activeFilters.location, { skipHistory: true });
});

function renderSplitStream() {
    const streamContainer = document.getElementById('split-jobs-stream');
    const countEl = document.getElementById('split-stream-count');

    const totalJobsCount = totalServerResultsCount || currentLoadedJobs.length;
    if (countEl) {
        countEl.textContent = `${totalJobsCount} results`;
    }

    if (!streamContainer) return;

    if (lastSearchError) {
        streamContainer.innerHTML = renderErrorStateHtml(lastSearchError);
        return;
    }

    if (currentLoadedJobs.length === 0) {
        streamContainer.innerHTML = renderEmptyStateHtml();
        return;
    }

    const totalPages = totalServerPagesCount || Math.max(1, Math.ceil(totalJobsCount / (activeFilters.size || 20)));
    const currentPage = activeFilters.page || 0;

    const pagedJobs = currentLoadedJobs;

    const cardsHtml = pagedJobs.map(job => {
        const isSelected = String(job.id) === String(activeSelectedJobId);

        const statusElements = [];
        const freshnessText = job.freshnessLabel || job.postedTime || 'Recently';
        const isClosingSoon = job.isClosingSoon === true;
        statusElements.push(`<span class="lk-status-time ${isClosingSoon ? 'closing-soon' : ''}">${isClosingSoon ? '⏰ ' : ''}${escapeHtml(freshnessText)}</span>`);
        statusElements.push(`<span class="lk-status-easy">⚡ Easy Apply</span>`);

        const statusRow = `
            <div class="lk-stream-meta-line">
                ${statusElements.join('<span class="lk-meta-dot">•</span>')}
            </div>`;

        const isMatchAvailable = job.isMatchScoreAvailable !== false && job.matchScore !== null && job.matchScore !== undefined && !isNaN(job.matchScore);
        const matchBadgeHtml = isMatchAvailable ? `
            <span class="lk-match-badge-wrap ${job.matchScore >= 80 ? 'high' : (job.matchScore >= 60 ? 'medium' : 'low')}" style="margin-left:auto; font-size:10px; font-weight:700; padding:1px 5px; border-radius:10px;">
                ${Math.round(job.matchScore)}% Match
            </span>` : '';

        const transparencyRow = `
            <div class="lk-stream-transparency-row">
                <span class="lk-stream-pill salary ${job.isSalaryDisclosed === false ? 'undisclosed' : ''}">${escapeHtml(job.salary || 'Salary not disclosed')}</span>
                ${job.workplaceType ? `<span class="lk-stream-pill condition">${escapeHtml(job.workplaceType)}</span>` : ''}
            </div>
        `;

        const logoUrl = job.companyLogoUrl || null;
        const fallbackLogoHtml = `<div class="lk-stream-logo ${job.companyClass || 'default'}" style="${logoUrl ? 'display:none;' : ''}">${escapeHtml(job.logoText || (job.company ? job.company[0] : 'H'))}</div>`;
        const logoHtml = logoUrl
            ? `<img src="${escapeHtml(logoUrl)}" class="lk-stream-real-logo" alt="${escapeHtml(job.company)} logo" onerror="this.onerror=null; this.style.display='none'; if (this.nextElementSibling) this.nextElementSibling.style.display='flex';" />${fallbackLogoHtml}`
            : fallbackLogoHtml;

        const isVerified = job.isCompanyVerified === true || job.employerVerificationStatus === 'VERIFIED';
        const verifiedBadge = isVerified ? `
            <span class="lk-verified-employer-badge" title="Verified Employer">
                <svg width="12" height="12" viewBox="0 0 24 24" fill="#0A66C2" style="vertical-align:middle;"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                <span class="lk-verified-badge-text">Verified</span>
            </span>` : '';

        const companyProfileUrl = job.companyProfileUrl || (job.companyId ? `/app/user/view-company/view-company.html?companyId=${encodeURIComponent(job.companyId)}` : null);
        const companyHtml = companyProfileUrl
            ? `<a href="${escapeHtml(companyProfileUrl)}" class="lk-company-profile-link" onclick="event.stopPropagation();">${escapeHtml(job.company)}</a>`
            : `<span>${escapeHtml(job.company)}</span>`;

        return `
            <div class="lk-stream-job-card ${isSelected ? 'selected' : ''}" id="stream-card-${job.id}" onclick="window.selectSplitJob('${job.id}')">
                ${job.isRecommendation ? `<button class="lk-dismiss-btn" onclick="event.stopPropagation(); window.dismissJob('${job.id}', event)" title="Dismiss recommendation" aria-label="Dismiss ${escapeHtml(job.title)} recommendation">✕</button>` : ''}
                
                <div class="lk-stream-header">
                    ${logoHtml}
                    <div class="lk-stream-content" style="flex:1; min-width:0;">
                        <div style="display:flex; align-items:center; justify-content:space-between; gap:4px;">
                            <h4 class="lk-stream-title" title="${escapeHtml(job.title)}">${escapeHtml(job.title)}</h4>
                            ${matchBadgeHtml}
                        </div>
                        <p class="lk-stream-company">${companyHtml}${verifiedBadge}</p>
                        <p class="lk-stream-location">${escapeHtml(job.location)}</p>
                        ${transparencyRow}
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
    let startPage = Math.max(0, Math.min(currentPage - 2, totalPages - maxVisiblePages));
    if (startPage < 0) startPage = 0;
    let endPage = Math.min(startPage + maxVisiblePages, totalPages);

    for (let p = startPage; p < endPage; p++) {
        const isCurrent = p === currentPage;
        pageNumbersHtml += `<button class="lk-page-num-btn ${isCurrent ? 'active' : ''}" onclick="window.changeStreamPage(${p})">${p + 1}</button>`;
    }

    const paginationHtml = `
        <div class="lk-stream-pagination-row">
            ${pageNumbersHtml}
            <button class="lk-page-next-btn" ${currentPage >= totalPages - 1 ? 'disabled' : ''} onclick="window.changeStreamPage(${currentPage + 1})">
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
    const totalPages = totalServerPagesCount || 1;
    if (page >= 0 && page < totalPages && page !== activeFilters.page) {
        activeFilters.page = page;
        loadJobs(activeFilters.searchQuery, activeFilters.location, { pushState: true });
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

    let job = allJobsPool.find(j => String(j.id) === String(jobId) || String(j.rawId) === String(jobId));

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
        job = allJobsPool[0];
    }

    detailPanel.innerHTML = renderJobDetailHTML(job);
    detailPanel.scrollTop = 0;

    // Mount FollowButton for company if container is present
    const compBtnContainer = document.getElementById(`lk-company-follow-btn-container-${job.id}`);
    if (compBtnContainer && job.company) {
        (async () => {
            try {
                let resolvedCompId = job.companyId;
                if (!resolvedCompId) {
                    try {
                        const compRes = await apiClient.request(`/api/companies/public/name/${encodeURIComponent(job.company)}`);
                        const compData = compRes && compRes.data ? compRes.data : compRes;
                        if (compData && compData.id) {
                            resolvedCompId = compData.id;
                            job.companyId = resolvedCompId;
                        }
                    } catch (cErr) {
                        console.warn('[Jobs] Could not resolve company ID for split view:', cErr);
                    }
                }

                if (resolvedCompId) {
                    new FollowButton(compBtnContainer, {
                        targetType: 'COMPANY',
                        targetId: resolvedCompId,
                        targetName: job.company,
                        autoFetchStatus: true,
                        size: 'sm',
                        variant: 'pill'
                    });
                }
            } catch (err) {
                console.warn('[Jobs] FollowButton mount failed:', err);
            }
        })();
    }

    loadSplitViewSimilarAndAlternativeJobs(job);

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

async function loadSplitViewSimilarAndAlternativeJobs(job) {
    if (!job || !job.id) return;
    const simContainer = document.getElementById(`lk-split-similar-jobs-${job.id}`);
    const altContainer = document.getElementById(`lk-split-alternative-jobs-${job.id}`);

    if (simContainer) {
        try {
            const res = await jobsApi.getSimilarJobs(job.id, 0, 4);
            if (res && res.data && res.data.content && res.data.content.length > 0) {
                const items = res.data.content;
                simContainer.innerHTML = `
                    <div class="lk-embedded-gold-card" style="margin-top: 16px; border: 1px solid #E2E8F0; background: #FFFFFF; border-radius: 8px; padding: 16px;">
                        <div class="lk-card-insights-header" style="margin-bottom: 8px;">
                            <div class="lk-premium-tag-small" style="background:#EFF6FF; color:#0A66C2;">
                                <span>⚡ Similar Opportunities</span>
                            </div>
                        </div>
                        <h4 style="font-size: 14px; font-weight: 700; color: #0F172A; margin: 0 0 4px 0;">Jobs similar to ${job.title}</h4>
                        <p style="font-size: 12px; color: #64748B; margin: 0 0 12px 0;">Derived from technical skills, experience requirements, and role responsibilities</p>
                        <div style="display: flex; flex-direction: column; gap: 10px;">
                            ${items.map(s => `
                                <div style="display: flex; justify-content: space-between; align-items: center; border: 1px solid #F1F5F9; background: #F8FAFC; padding: 10px; border-radius: 6px;">
                                    <div>
                                        <a href="/app/user/job-detail/job-detail.html?id=${s.jobId}" style="font-size: 13px; font-weight: 600; color: #0A66C2; text-decoration: none;">${s.title}</a>
                                        <p style="font-size: 11.5px; color: #475569; margin: 2px 0 0 0;">${s.companyName} &bull; ${s.location || 'Remote'}</p>
                                        ${s.similarityReason ? `<p style="font-size: 11px; color: #64748B; margin: 2px 0 0 0;">${s.similarityReason}</p>` : ''}
                                    </div>
                                    <span style="font-size: 11.5px; font-weight: 700; background: #EFF6FF; color: #0A66C2; padding: 2px 8px; border-radius: 10px; border: 1px solid #BFDBFE;">${s.similarityScore}% match</span>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                `;
            }
        } catch (e) {
            console.debug('[Jobs] Could not load similar jobs in split view:', e && e.message);
        }
    }

    if (altContainer) {
        const isClosed = job.status && job.status.toUpperCase() !== 'ACTIVE';
        try {
            const res = await jobsApi.getAlternativeOpportunities(job.id, isClosed ? 'CLOSED' : 'GENERAL', 0, 4);
            if (res && res.data && res.data.content && res.data.content.length > 0) {
                const items = res.data.content;
                altContainer.innerHTML = `
                    <div class="lk-embedded-gold-card" style="margin-top: 16px; border: 1px solid #E2E8F0; border-top: 3px solid #059669; background: #FFFFFF; border-radius: 8px; padding: 16px;">
                        <div class="lk-card-insights-header" style="margin-bottom: 8px;">
                            <div class="lk-premium-tag-small" style="background:#ECFDF5; color:#059669;">
                                <span>💡 Alternative Opportunities</span>
                            </div>
                        </div>
                        <h4 style="font-size: 14px; font-weight: 700; color: #0F172A; margin: 0 0 4px 0;">Personalized Alternatives</h4>
                        <p style="font-size: 12px; color: #64748B; margin: 0 0 12px 0;">Context-aware positions matching your skill inventory and career preferences</p>
                        <div style="display: flex; flex-direction: column; gap: 10px;">
                            ${items.map(a => `
                                <div style="display: flex; justify-content: space-between; align-items: center; border: 1px solid #F1F5F9; background: #F0FDF4; padding: 10px; border-radius: 6px;">
                                    <div>
                                        <a href="/app/user/job-detail/job-detail.html?id=${a.jobId}" style="font-size: 13px; font-weight: 600; color: #059669; text-decoration: none;">${a.title}</a>
                                        <p style="font-size: 11.5px; color: #475569; margin: 2px 0 0 0;">${a.companyName} &bull; ${a.location || 'Remote'}</p>
                                        ${a.explanation ? `<p style="font-size: 11px; color: #64748B; margin: 2px 0 0 0;">${a.explanation}</p>` : ''}
                                    </div>
                                    <span style="font-size: 11.5px; font-weight: 700; background: #ECFDF5; color: #059669; padding: 2px 8px; border-radius: 10px; border: 1px solid #A7F3D0;">${a.matchScore}% fit</span>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                `;
            }
        } catch (e) {
            console.debug('[Jobs] Could not load alternatives in split view:', e && e.message);
        }
    }
}

window.triggerSplitSearch = function () {
    const titleVal = document.getElementById('split-title-search')?.value || '';
    const locVal = document.getElementById('split-location-search')?.value || '';
    activeFilters.page = 0;
    loadJobs(titleVal, locVal, { pushState: true });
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
        const savedIds = readCachedSavedJobIds();
        const savedEl = document.getElementById('sidebar-count-saved');
        if (savedEl) savedEl.textContent = savedIds.length;

        const [dashRes, appRes, alertsRes] = await Promise.allSettled([
            jobsApi.getDashboardSummary(),
            jobsApi.getApplications(),
            jobsApi.getJobAlerts()
        ]);

        if (dashRes.status === 'fulfilled' && dashRes.value && dashRes.value.data) {
            const data = dashRes.value.data;
            if (savedEl && data.savedJobsCount !== undefined) {
                savedEl.textContent = data.savedJobsCount;
            }
        }

        if (appRes.status === 'fulfilled' && appRes.value && appRes.value.data) {
            const apps = Array.isArray(appRes.value.data) ? appRes.value.data : (appRes.value.data.content || []);
            const appCountEl = document.getElementById('sidebar-count-applications');
            if (appCountEl) {
                appCountEl.textContent = apps.length;
            }
            const trackBadge = document.getElementById('sidebar-track-active-badge');
            if (trackBadge) {
                trackBadge.textContent = `${apps.length} active`;
            }
            const trackDesc = document.getElementById('sidebar-track-desc');
            if (trackDesc) {
                trackDesc.textContent = apps.length > 0 
                    ? `You have ${apps.length} active job application${apps.length === 1 ? '' : 's'} undergoing recruiter review.`
                    : `Review and track your submitted job applications.`;
            }
        }

        if (alertsRes.status === 'fulfilled' && alertsRes.value && alertsRes.value.data) {
            const alerts = Array.isArray(alertsRes.value.data) ? alertsRes.value.data : (alertsRes.value.data.content || []);
            const alertsCountEl = document.getElementById('sidebar-count-alerts');
            if (alertsCountEl) {
                alertsCountEl.textContent = alerts.length;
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

    // Subnav sticky search input event listeners
    const stickyInput = document.getElementById('sticky-search-input');
    if (stickyInput) {
        stickyInput.addEventListener('keyup', (e) => {
            if (e.key === 'Enter') {
                window.triggerHeaderFilterSearch(true);
            }
        });
        let debounceTimer;
        stickyInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                window.triggerHeaderFilterSearch(false);
            }, 300);
        });
    }

    // Subnav sticky location input event listeners
    const stickyLocInput = document.getElementById('sticky-location-input');
    if (stickyLocInput) {
        stickyLocInput.addEventListener('keyup', (e) => {
            if (e.key === 'Enter') {
                window.triggerHeaderFilterSearch(true);
            }
        });
        let locDebounceTimer;
        stickyLocInput.addEventListener('input', () => {
            clearTimeout(locDebounceTimer);
            locDebounceTimer = setTimeout(() => {
                window.triggerHeaderFilterSearch(false);
            }, 300);
        });
    }

    // Topbar global search sync
    const globalSearch = document.getElementById('usr-global-search');
    if (globalSearch) {
        globalSearch.addEventListener('keyup', (e) => {
            if (e.key === 'Enter') {
                if (stickyInput) stickyInput.value = globalSearch.value;
                window.triggerHeaderFilterSearch(true);
            }
        });
    }

    // Clear history button
    const clearHistoryBtn = document.getElementById('btn-clear-history');
    if (clearHistoryBtn) {
        clearHistoryBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            window.clearRecentSearches();
        });
    }

    // Close filter popovers when clicking anywhere outside
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.lk-subnav-pill-wrapper')) {
            closeAllPopovers();
        }
    });

    // Accessibility: Escape key dismisses open popovers and restores trigger focus
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            const hasOpenPopover = POPOVER_MAPPINGS.some(({ popId }) => {
                const el = document.getElementById(popId);
                return el && el.style.display !== 'none';
            });
            if (hasOpenPopover) {
                closeAllPopovers();
                if (lastActivePopoverTrigger && typeof lastActivePopoverTrigger.focus === 'function') {
                    lastActivePopoverTrigger.focus();
                }
            }
        }
    });

    // Topbar Jobs link resets split-view to main 3-col overview
    const jobsNavBtn = document.querySelector('.usr-topbar-nav-item[href*="/jobs/jobs.html"]');
    if (jobsNavBtn) {
        jobsNavBtn.addEventListener('click', () => {
            window.exitSplitView();
        });
    }
}

function saveRecentSearch(query) {
    if (!query || !query.trim()) return;
    const cleanQ = query.trim();
    let searches = [];
    try {
        searches = JSON.parse(localStorage.getItem('hyrr_recent_job_searches') || '[]');
    } catch (e) {
        searches = [];
    }
    searches = searches.filter(s => (s.query || '').toLowerCase() !== cleanQ.toLowerCase());
    searches.unshift({ query: cleanQ, time: new Date().toISOString() });
    if (searches.length > 6) searches = searches.slice(0, 6);
    localStorage.setItem('hyrr_recent_job_searches', JSON.stringify(searches));
    renderRecentSearches();
}

let recentSearchesExpanded = false;
function renderRecentSearches() {
    const card = document.getElementById('recent-searches-card');
    const list = document.getElementById('lk-recent-list');
    if (!card || !list) return;

    let searches = [];
    try {
        searches = JSON.parse(localStorage.getItem('hyrr_recent_job_searches') || '[]');
    } catch (e) {
        searches = [];
    }

    if (!Array.isArray(searches) || searches.length === 0) {
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    const displayList = recentSearchesExpanded ? searches : searches.slice(0, 3);
    const footerBtn = document.getElementById('btn-toggle-recent-searches');
    if (footerBtn) {
        footerBtn.style.display = searches.length > 3 ? 'inline-flex' : 'none';
    }

    list.innerHTML = displayList.map(item => `
        <div class="lk-recent-item" onclick="window.applyRecentSearch('${encodeURIComponent(item.query)}')">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2.5" style="flex-shrink:0; margin-right:8px;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <div class="lk-recent-info" style="flex:1;">
                <span class="lk-recent-query" style="font-weight:600; font-size:13.5px; color:#1E293B;">${item.query}</span>
            </div>
            <button class="lk-clear-btn" style="padding:2px 6px; font-size:12px; color:#94A3B8;" onclick="event.stopPropagation(); window.removeRecentSearch('${encodeURIComponent(item.query)}')" title="Remove">✕</button>
        </div>
    `).join('');
}

window.toggleRecentSearches = function () {
    recentSearchesExpanded = !recentSearchesExpanded;
    const txt = document.getElementById('txt-recent-toggle');
    const svg = document.getElementById('svg-recent-toggle');
    if (txt) txt.textContent = recentSearchesExpanded ? 'Show less' : 'Show more';
    if (svg) svg.style.transform = recentSearchesExpanded ? 'rotate(180deg)' : 'rotate(0deg)';
    renderRecentSearches();
};

window.clearRecentSearches = function () {
    localStorage.removeItem('hyrr_recent_job_searches');
    renderRecentSearches();
};

window.removeRecentSearch = function (encodedQuery) {
    const query = decodeURIComponent(encodedQuery);
    try {
        let searches = JSON.parse(localStorage.getItem('hyrr_recent_job_searches') || '[]');
        searches = searches.filter(s => (s.query || '').toLowerCase() !== query.toLowerCase());
        localStorage.setItem('hyrr_recent_job_searches', JSON.stringify(searches));
    } catch (e) {}
    renderRecentSearches();
};

window.applyRecentSearch = function (encodedQuery) {
    const query = decodeURIComponent(encodedQuery);
    const searchInput = document.getElementById('sticky-search-input');
    if (searchInput) searchInput.value = query;
    activeFilters.searchQuery = query;
    activeFilters.page = 0;
    loadJobs(query, activeFilters.location, { pushState: true });
};

window.showSavedJobsView = function () {
    document.body.classList.remove('is-split-view');
    document.body.classList.add('is-saved-view');

    const defaultView = document.getElementById('default-jobs-view');
    const splitContainer = document.getElementById('split-view-container');
    const savedView = document.getElementById('saved-jobs-view');

    if (defaultView) defaultView.style.display = 'none';
    if (splitContainer) splitContainer.style.display = 'none';
    if (savedView) savedView.style.display = 'flex';

    renderSavedJobsFeed();
};

window.exitSavedJobsView = function () {
    document.body.classList.remove('is-saved-view');
    const defaultView = document.getElementById('default-jobs-view');
    const savedView = document.getElementById('saved-jobs-view');
    if (defaultView) {
        defaultView.style.display = 'flex';
        defaultView.style.opacity = '1';
    }
    if (savedView) savedView.style.display = 'none';
};

window.filterSavedTab = function (tabType, btnEl) {
    document.querySelectorAll('.lk-saved-tab-pill').forEach(btn => btn.classList.remove('active'));
    if (btnEl) btnEl.classList.add('active');
    renderSavedJobsFeed();
};

window.sortSavedJobs = function (sortVal) {
    renderSavedJobsFeed();
};

async function renderSavedJobsFeed() {
    const container = document.getElementById('saved-jobs-container');
    if (!container) return;

    let savedJobs = [];
    try {
        const res = await jobsApi.getSavedJobs(0, 50);
        if (res && res.data && Array.isArray(res.data.content)) {
            savedJobs = res.data.content
                .filter(Boolean)
                .map(normalizeDbJob).filter(Boolean);
        } else {
            throw new Error('Saved jobs response was not in the expected format.');
        }
    } catch (e) {
        console.warn('[Jobs] Error fetching saved jobs from backend:', e);
        if (container) {
            container.innerHTML = `
                <div role="alert" style="padding:32px 24px; text-align:center; background:#FFF; border:1px solid #FECACA; border-radius:8px; margin:12px 0; color:#991B1B;">
                    <p style="margin:0 0 12px;">Saved jobs could not be loaded. Your saved state has not been changed.</p>
                    <button class="lk-btn-popover-apply" onclick="window.showSavedJobsView()" style="cursor:pointer;">Try again</button>
                </div>`;
        }
        return;
    }

    const countPill = document.getElementById('saved-count-pill');
    if (countPill) countPill.textContent = `${savedJobs.length} Saved ${savedJobs.length === 1 ? 'Role' : 'Roles'}`;

    const tabAll = document.getElementById('saved-tab-all');
    if (tabAll) tabAll.textContent = `All Saved (${savedJobs.length})`;

    if (savedJobs.length === 0) {
        container.innerHTML = `
            <div style="padding: 48px 24px; text-align: center; background: #FFFFFF; border-radius: 8px; border: 1px dashed #CBD5E1; margin: 12px 0;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8" style="margin-bottom: 12px;">
                    <path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/>
                </svg>
                <h3 style="font-size: 16px; font-weight: 700; color: #1E293B; margin-bottom: 6px;">No saved jobs yet</h3>
                <p style="font-size: 13.5px; color: #64748B; margin-bottom: 18px;">Click "Save" on any real job opportunity to keep track of it here.</p>
                <button class="lk-btn-popover-apply" onclick="window.exitSavedJobsView()" style="margin: 0 auto; display: inline-flex; cursor: pointer;">Explore real jobs</button>
            </div>
        `;
        return;
    }

    container.innerHTML = savedJobs.map(j => renderJobCard({ ...j, isRecommendation: false }, 'saved')).join('');
}

function updateSaveButtonState(jobId, isSaved, triggerBtn, explicitCount) {
    const normalizedCount = explicitCount !== undefined && explicitCount !== null
        ? Math.max(0, Number(explicitCount) || 0)
        : null;
    const matchingJob = allDbJobs.find(job => String(job.id) === String(jobId));
    if (matchingJob) {
        matchingJob.isSaved = matchingJob.isStarred = isSaved;
        if (normalizedCount !== null) matchingJob.starCount = matchingJob.savedCount = normalizedCount;
    }
    document.querySelectorAll(`.lk-list-action-icon-btn.save-btn[data-job-id="${jobId}"]`).forEach(btn => {
        let count;
        if (explicitCount !== undefined && explicitCount !== null) {
            count = Number(explicitCount);
        } else {
            const current = btn.getAttribute('data-star-count') ? Number(btn.getAttribute('data-star-count')) : 0;
            count = isSaved ? current + 1 : Math.max(0, current - 1);
        }
        btn.setAttribute('data-star-count', count);
        if (isSaved) {
            btn.classList.add('saved');
            btn.title = `Starred (${count})`;
            btn.setAttribute('aria-label', `Unstar job (${count} stars)`);
            btn.innerHTML = `<span class="star-icon">★</span> <span class="star-count">${count}</span>`;
        } else {
            btn.classList.remove('saved');
            btn.title = `Star job (${count})`;
            btn.setAttribute('aria-label', `Star job (${count} stars)`);
            btn.innerHTML = `<span class="star-icon">☆</span> <span class="star-count">${count}</span>`;
        }
    });

    const countLabel = (explicitCount !== undefined && explicitCount !== null) ? ` ${explicitCount}` : '';

    const stickyBtn = document.getElementById(`btn-save-sticky-${jobId}`);
    if (stickyBtn) {
        stickyBtn.innerHTML = isSaved ? `★ Starred${countLabel}` : `☆ Star${countLabel}`;
        stickyBtn.style.background = isSaved ? '#EFF6FF' : '#FFFFFF';
        stickyBtn.style.color = '#0A66C2';
        stickyBtn.style.borderColor = '#0A66C2';
        stickyBtn.style.fontWeight = isSaved ? '600' : '500';
        stickyBtn.setAttribute('aria-label', isSaved ? `Unstar job${countLabel}` : `Star job${countLabel}`);
    }

    const detailBtn = document.getElementById(`btn-save-detail-${jobId}`);
    if (detailBtn) {
        detailBtn.innerHTML = isSaved ? `★ Starred${countLabel}` : `☆ Star${countLabel}`;
        detailBtn.style.background = isSaved ? '#EFF6FF' : '#FFFFFF';
        detailBtn.style.color = '#0A66C2';
        detailBtn.style.borderColor = '#0A66C2';
        detailBtn.style.fontWeight = isSaved ? '600' : '500';
        detailBtn.setAttribute('aria-label', isSaved ? `Unstar job${countLabel}` : `Star job${countLabel}`);
    }

    const menuText = document.getElementById(`menu-save-text-${jobId}`);
    if (menuText) {
        menuText.textContent = isSaved ? `Unstar job${countLabel}` : `Star job${countLabel}`;
    }
}

function renderSuggestedJobsSidebar() {
    const card = document.getElementById('sidebar-suggested-card');
    const list = document.getElementById('sidebar-suggested-jobs-list');
    if (!card || !list) return;

    const suggested = allDbJobs.slice(0, 3);
    if (suggested.length === 0) {
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    list.innerHTML = suggested.map(job => `
        <div class="lk-suggested-item" onclick="window.enterSplitView('${job.id}', 'suggested')">
            <div>
                <strong>${escapeHtml(job.title)}</strong>
                <p>${escapeHtml(job.company)} • ${escapeHtml(job.location)}</p>
                <span class="lk-sug-salary">${escapeHtml(job.salary)}</span>
            </div>
            <button class="lk-btn-icon-save" onclick="event.stopPropagation(); window.saveJob(this, '${job.id}')" title="Save">Save</button>
        </div>
    `).join('');
}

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

    if (!jobId) return;

    const job = allDbJobs.find(j => String(j.id) === String(jobId) || String(j.rawId) === String(jobId)) || { id: jobId, title: 'Job Listing' };

    const markAppliedOnUI = () => {
        if (btn) {
            btn.textContent = 'Applied ✓';
            btn.style.background = '#057642';
            btn.style.color = '#FFFFFF';
            btn.style.border = 'none';
            btn.style.cursor = 'default';
            btn.disabled = true;
        }
        if (job) {
            job.hasApplied = true;
            job.applicationStatus = 'APPLIED';
        }
        window.dispatchEvent(new CustomEvent('hyrr:job-state-changed', {
            detail: { jobId: String(jobId), action: 'applied', status: 'APPLIED' }
        }));
    };

    // Open standard apply modal allowing candidate to choose saved resume, upload a new one, and answer questions
    if (typeof openApplyJobModal === 'function') {
        openApplyJobModal(job, (result) => {
            recommendationTracker.trackBusinessAction('JOB_APPLIED', 'JOBS', jobId);
            markAppliedOnUI();
            showJobToast('Application submitted successfully!', 'success');
        });
        return;
    }

    // Direct fallback if modal is unavailable
    const prevText = btn ? btn.textContent : '';
    const prevDisabled = btn ? btn.disabled : false;
    if (btn) {
        btn.textContent = 'Applying...';
        btn.disabled = true;
    }

    try {
        await jobsApi.applyForJob(jobId);
        recommendationTracker.trackBusinessAction('JOB_APPLIED', 'JOBS', jobId);
        markAppliedOnUI();
        showJobToast('Application submitted successfully!', 'success');
    } catch (e) {
        if (btn) {
            btn.textContent = prevText;
            btn.disabled = prevDisabled;
        }
        const msg = (e && e.message) ? e.message : 'Could not apply for job. Please try again.';
        showJobToast(msg, 'error');
    }
};

window.saveJobFromMenu = function (jobId, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
    if (targetMenu) targetMenu.classList.remove('show');
    window.saveJob(null, jobId);
};

window.saveJob = async function (arg1, arg2) {
    if (window.event) window.event.stopPropagation();
    let btn, jobId;
    if (typeof arg1 === 'string') {
        jobId = arg1;
        btn = window.event ? (window.event.target.closest('button') || window.event.target) : null;
    } else {
        btn = arg1;
        jobId = arg2;
    }

    if (!jobId) return;

    if (savingJobIds.has(String(jobId))) return;
    if (btn && btn.disabled) return;
    savingJobIds.add(String(jobId));
    if (btn) btn.disabled = true;

    let savedIds = readCachedSavedJobIds();

    const index = savedIds.indexOf(String(jobId));
    const jobState = allDbJobs.find(job => String(job.id) === String(jobId));
    const isCurrentlySaved = jobState
        ? (jobState.isSaved === true || jobState.isStarred === true)
        : (btn && btn.classList.contains('save-btn')
            ? btn.classList.contains('saved')
            : index !== -1);
    const previousSavedIds = [...savedIds];

    try {
        // Optimistic UI updates with rollback on backend failure
        if (!isCurrentlySaved) {
            if (!savedIds.includes(String(jobId))) savedIds.push(String(jobId));
            updateSaveButtonState(jobId, true, btn);
            try {
                const res = await jobsApi.saveJob(jobId);
                const result = res && res.data ? res.data : res;
                const total = result && result.totalStars !== undefined ? result.totalStars : undefined;
                updateSaveButtonState(jobId, true, btn, total);
                if (jobState) jobState.isSaved = jobState.isStarred = true;
                if (recommendationTracker && recommendationTracker.trackBusinessAction) {
                    recommendationTracker.trackBusinessAction('JOB_SAVED', 'JOBS', jobId);
                }
                showJobToast('Job starred', 'success');
            } catch (err) {
                console.error('[Jobs] Backend starJob failed, rolling back:', err);
                savedIds = previousSavedIds;
                updateSaveButtonState(jobId, false, btn);
                if (jobState) jobState.isSaved = jobState.isStarred = false;
                showJobToast('Could not star job. Please try again.', 'error');
            }
        } else {
            savedIds = savedIds.filter(id => id !== String(jobId));
            updateSaveButtonState(jobId, false, btn);
            try {
                const res = await jobsApi.unsaveJob(jobId);
                const result = res && res.data ? res.data : res;
                const total = result && result.totalStars !== undefined ? result.totalStars : undefined;
                updateSaveButtonState(jobId, false, btn, total);
                if (jobState) jobState.isSaved = jobState.isStarred = false;
                if (recommendationTracker && recommendationTracker.trackBusinessAction) {
                    recommendationTracker.trackBusinessAction('JOB_UNSAVED', 'JOBS', jobId);
                }
                showJobToast('Job unstarred', 'info');
            } catch (err) {
                console.error('[Jobs] Backend unstarJob failed, rolling back:', err);
                savedIds = previousSavedIds;
                updateSaveButtonState(jobId, true, btn);
                if (jobState) jobState.isSaved = jobState.isStarred = true;
                showJobToast('Could not unstar job. Please try again.', 'error');
            }
        }

        localStorage.setItem(savedJobStorageKey(), JSON.stringify(savedIds));
        const savedEl = document.getElementById('sidebar-count-saved');
        if (savedEl) savedEl.textContent = savedIds.length;
        if (typeof renderSavedJobsFeed === 'function') {
            renderSavedJobsFeed();
        }
    } finally {
        savingJobIds.delete(String(jobId));
        if (btn) btn.disabled = false;
    }
};

window.dismissJob = async function (jobId, event) {
    const actionEvent = event || (typeof window !== 'undefined' ? window.event : null);
    if (actionEvent) actionEvent.stopPropagation();
    if (!jobId) return;
    if (dismissingJobIds.has(String(jobId))) return;
    const jobState = allDbJobs.find(job => String(job.id) === String(jobId));
    if (jobState && jobState.isRecommendation !== true) {
        showJobToast('Dismiss is available in recommendations.', 'info');
        return;
    }

    dismissingJobIds.add(String(jobId));
    const actionButton = actionEvent && actionEvent.currentTarget && actionEvent.currentTarget.tagName === 'BUTTON'
        ? actionEvent.currentTarget
        : (actionEvent && actionEvent.target && actionEvent.target.closest ? actionEvent.target.closest('button') : null);
    if (actionButton) actionButton.disabled = true;
    const item = actionEvent && actionEvent.target && actionEvent.target.closest
        ? actionEvent.target.closest('.lk-job-list-item, .lk-stream-job-card')
        : null;
    const target = item || document.getElementById(`job-card-${jobId}`) || document.getElementById(`stream-card-${jobId}`);
    
    const parent = target ? target.parentElement : null;
    const nextSibling = target ? target.nextSibling : null;

    try {
        await jobsApi.dismissRecommendation({
            category: 'JOBS',
            targetId: Number(jobId),
            feedbackType: 'DISMISS'
        });
        recommendationTracker.trackBusinessAction('JOB_DISMISSED', 'JOBS', jobId);
        if (target) {
            target.style.transition = 'all 0.25s ease';
            target.style.opacity = '0';
            target.style.transform = 'scale(0.95) translateY(-6px)';
            setTimeout(() => {
                if (target.parentElement) target.remove();
            }, 250);
        }
        showDismissalUndoToast(jobId, parent, target, nextSibling);
    } catch (err) {
        console.warn('[Jobs] Error submitting dismissal to API:', err);
        if (actionButton) actionButton.disabled = false;
        showJobToast('Could not dismiss this recommendation. Please try again.', 'error');
    } finally {
        dismissingJobIds.delete(String(jobId));
    }
};

function showDismissalUndoToast(jobId, parent, targetEl, nextSibling) {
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
    toast.className = 'lk-toast-item lk-dismiss-toast';
    toast.style.cssText = `
        background: #0F172A;
        color: #FFFFFF;
        padding: 12px 18px;
        border-radius: 8px;
        font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
        font-size: 13.5px;
        font-weight: 500;
        box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.25), 0 8px 10px -6px rgba(0, 0, 0, 0.1);
        display: flex;
        align-items: center;
        gap: 12px;
        opacity: 0;
        transform: translateY(12px) scale(0.96);
        transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
        pointer-events: auto;
    `;

    toast.innerHTML = `
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><path d="M18 6L6 18M6 6l12 12"/></svg>
        <span>Job recommendation dismissed</span>
        <button id="btn-undo-dismiss-${jobId}" style="background: transparent; border: none; color: #60A5FA; font-weight: 700; cursor: pointer; text-decoration: underline; font-size: 13.5px; padding: 2px 6px;">Undo</button>
        <button id="btn-feedback-reason-${jobId}" style="background: rgba(255,255,255,0.12); border: 1px solid rgba(255,255,255,0.2); color: #F1F5F9; border-radius: 4px; font-weight: 500; cursor: pointer; font-size: 12.5px; padding: 3px 8px;">Tell us why</button>
    `;
    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0) scale(1)';
    });

    const undoBtn = toast.querySelector(`#btn-undo-dismiss-${jobId}`);
    if (undoBtn) {
        undoBtn.addEventListener('click', async () => {
            toast.remove();
            try {
                await jobsApi.restoreRecommendationDismissal('JOBS', Number(jobId));
                showJobToast('Recommendation restored', 'success');
                if (parent && targetEl) {
                    targetEl.style.opacity = '0';
                    targetEl.style.transform = 'scale(0.95)';
                    if (nextSibling && nextSibling.parentNode === parent) {
                        parent.insertBefore(targetEl, nextSibling);
                    } else {
                        parent.appendChild(targetEl);
                    }
                    requestAnimationFrame(() => {
                        targetEl.style.opacity = '1';
                        targetEl.style.transform = 'scale(1)';
                    });
                } else {
                    loadJobs();
                }
            } catch (err) {
                console.error('[Jobs] Error restoring dismissal:', err);
                showJobToast('Failed to restore recommendation', 'error');
            }
        });
    }

    const reasonBtn = toast.querySelector(`#btn-feedback-reason-${jobId}`);
    if (reasonBtn) {
        reasonBtn.addEventListener('click', () => {
            toast.remove();
            window.openFeedbackReasonModal(jobId);
        });
    }

    setTimeout(() => {
        if (toast.parentElement) {
            toast.style.opacity = '0';
            toast.style.transform = 'translateY(8px) scale(0.96)';
            setTimeout(() => toast.remove(), 250);
        }
    }, 6000);
}

window.openFeedbackReasonModal = function (jobId) {
    let existingModal = document.getElementById('lk-rec-feedback-modal');
    if (existingModal) existingModal.remove();

    const modal = document.createElement('div');
    modal.id = 'lk-rec-feedback-modal';
    modal.style.cssText = `
        position: fixed;
        inset: 0;
        background: rgba(15, 23, 42, 0.6);
        backdrop-filter: blur(4px);
        z-index: 100000;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 20px;
    `;

    modal.innerHTML = `
        <div style="background: #FFFFFF; border-radius: 12px; width: 100%; max-width: 480px; box-shadow: 0 20px 25px -5px rgba(0,0,0,0.2); overflow: hidden; animation: popIn 0.2s ease-out;">
            <div style="padding: 18px 24px; border-bottom: 1px solid #E2E8F0; display: flex; align-items: center; justify-content: space-between;">
                <h3 style="margin: 0; font-size: 17px; font-weight: 700; color: #0F172A;">Tune your recommendations</h3>
                <button id="btn-close-rec-feedback" style="background: none; border: none; font-size: 18px; color: #64748B; cursor: pointer;">✕</button>
            </div>
            <div style="padding: 20px 24px;">
                <p style="margin: 0 0 16px 0; font-size: 13.5px; color: #475569;">Why did you dismiss this job recommendation?</p>
                <div style="display: flex; flex-direction: column; gap: 10px; margin-bottom: 18px;">
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="NOT_RELEVANT" checked style="accent-color: #0A66C2;"> Not relevant to my profile or domain
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="ALREADY_APPLIED" style="accent-color: #0A66C2;"> I've already applied for this job
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="NOT_INTERESTED" style="accent-color: #0A66C2;"> Not interested in this company or role
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="WRONG_SKILLS" style="accent-color: #0A66C2;"> Requires skills I don't have or want to use
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="WRONG_EXPERIENCE_LEVEL" style="accent-color: #0A66C2;"> Doesn't match my experience level
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="WRONG_LOCATION" style="accent-color: #0A66C2;"> Location doesn't match my preferences
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="DUPLICATE_RECOMMENDATION" style="accent-color: #0A66C2;"> Duplicate or already seen recommendation
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="LOW_QUALITY" style="accent-color: #0A66C2;"> Low quality or incomplete job details
                    </label>
                    <label style="display: flex; align-items: center; gap: 10px; font-size: 13.5px; color: #1E293B; cursor: pointer;">
                        <input type="radio" name="recFeedbackType" value="OTHER" style="accent-color: #0A66C2;"> Other reason
                    </label>
                </div>
                <div style="margin-bottom: 20px;">
                    <textarea id="txt-feedback-comment" placeholder="Optional comments or details (max 250 characters)" maxlength="250" style="width: 100%; border: 1px solid #CBD5E1; border-radius: 6px; padding: 8px 12px; font-size: 13px; font-family: inherit; resize: vertical; box-sizing: border-box; height: 60px;"></textarea>
                </div>
                <div style="display: flex; justify-content: flex-end; gap: 10px;">
                    <button id="btn-cancel-rec-feedback" style="background: #F1F5F9; border: 1px solid #CBD5E1; color: #475569; padding: 8px 16px; border-radius: 6px; font-weight: 600; cursor: pointer;">Cancel</button>
                    <button id="btn-submit-rec-feedback" style="background: #0A66C2; border: none; color: #FFFFFF; padding: 8px 18px; border-radius: 6px; font-weight: 600; cursor: pointer;">Submit Feedback</button>
                </div>
            </div>
        </div>
    `;

    document.body.appendChild(modal);

    const closeModal = () => modal.remove();
    modal.querySelector('#btn-close-rec-feedback')?.addEventListener('click', closeModal);
    modal.querySelector('#btn-cancel-rec-feedback')?.addEventListener('click', closeModal);

    modal.querySelector('#btn-submit-rec-feedback')?.addEventListener('click', async () => {
        const selectedRadio = modal.querySelector('input[name="recFeedbackType"]:checked');
        const feedbackType = selectedRadio ? selectedRadio.value : 'NOT_RELEVANT';
        const comment = modal.querySelector('#txt-feedback-comment')?.value || '';

        try {
            await jobsApi.submitRecommendationFeedback({
                category: 'JOBS',
                targetId: Number(jobId),
                feedbackType: feedbackType,
                reason: comment
            });
            closeModal();
            showJobToast('Thank you! Your feedback will tune future recommendations.', 'success');
        } catch (err) {
            console.error('[Jobs] Error submitting recommendation feedback:', err);
            showJobToast('Failed to submit feedback. Please try again.', 'error');
        }
    });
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

    const fullUrl = `${window.location.origin}/app/user/job-detail/job-detail.html?id=${jobId}`;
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

    const fullUrl = `${window.location.origin}/app/user/job-detail/job-detail.html?id=${jobId}`;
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

    window.dismissJob(jobId, event);
};

if (typeof window !== 'undefined') {
    window.jobsApi = jobsApi;
    window.reportJobFromMenu = async function (jobId, event) {
        if (event) event.stopPropagation();
        const targetMenu = document.getElementById(`lk-detail-menu-${jobId}`);
        if (targetMenu) targetMenu.classList.remove('show');

        try {
            if (typeof window.openReportJobModal === 'function') {
                window.openReportJobModal(jobId, 'Job Posting', 'Company');
            } else {
                const modalModule = await import('../job-detail/report-job-modal/report-job-modal.js');
                modalModule.openReportJobModal(jobId, 'Job Posting', 'Company');
            }
        } catch (e) {
            showJobToast('Thank you. We will review this job listing.', 'success');
        }
    };
}

if (typeof document !== 'undefined') {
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
}

if (typeof window !== 'undefined') {
    window.addEventListener('hyrr:job-state-changed', (event) => {
        if (!event || !event.detail) return;
        const { jobId, action, status, totalStars } = event.detail;
        if (!jobId) return;

        if (action === 'applied') {
            const matchingJob = allDbJobs.find(j => String(j.id) === String(jobId) || String(j.rawId) === String(jobId));
            if (matchingJob) {
                matchingJob.hasApplied = true;
                if (status) matchingJob.applicationStatus = status;
            }
            const card = document.getElementById(`job-card-${jobId}`);
            if (card) {
                const metaContainer = card.querySelector('.lk-job-item-meta');
                if (metaContainer) {
                    const existingPill = metaContainer.querySelector('.lk-applied-status-pill');
                    if (!existingPill) {
                        const tag = metaContainer.querySelector('.lk-linkedin-easy-apply, .lk-easy-apply-pill-tag');
                        const pillHtml = `<span class="lk-applied-status-pill" style="display:inline-flex; align-items:center; gap:4px; font-size:11px; font-weight:600; padding:2px 8px; border-radius:12px; background:#DCFCE7; color:#15803D; border:1px solid #BBF7D0;"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg><span>Applied</span></span>`;
                        if (tag) {
                            tag.outerHTML = pillHtml;
                        } else {
                            metaContainer.insertAdjacentHTML('beforeend', pillHtml);
                        }
                    }
                }
            }
        } else if (action === 'saved' || action === 'unsaved') {
            const isSaved = action === 'saved';
            updateSaveButtonState(jobId, isSaved, null, totalStars);
            const matchingJob = allDbJobs.find(j => String(j.id) === String(jobId) || String(j.rawId) === String(jobId));
            if (matchingJob) {
                matchingJob.isSaved = matchingJob.isStarred = isSaved;
                if (totalStars !== undefined) matchingJob.starCount = matchingJob.savedCount = totalStars;
            }
        }
    });
}

export { renderJobCard };
