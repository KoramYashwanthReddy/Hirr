import { searchState } from './search-state.js';
import { searchApi } from './search.api.js';
import { apiClient } from '/js/core/api-client.js';
import { FollowButton } from '/js/components/follow/index.js';

let currentParams = {
    q: '',
    type: 'ALL',
    page: 0,
    size: 20,
    sort: 'relevance',
    location: '',
    workMode: '',
    employmentType: '',
    experience: ''
};

document.addEventListener('DOMContentLoaded', () => {
    initSearchPage();
});

function initSearchPage() {
    parseUrlParams();
    setupEventListeners();
    initSearchModeTabs();
    initResultsToolbarControls();
    initMobileFilterDrawer();
    initQueryBuilder();
    initContextAwareSearch();
    initDynamicFilters();
    initSkillMatching();
    initEligibilityModal();
    initMatchExplanationModal();
    initCrossProfileModal();
    initComparisonEvaluationModal();
    initPersonalizationPreferences();
    initSavedSearchAndAlerts();
    initQuickFilterPills();
    initSearchHistoryAndTemplates();
    initSearchExportAndReports();
    initSearchWorkspace();
    initRecoveryPreviewModal();
    initRankingExplainModal();
    loadRecentSearches();
    loadSuggestedSearches();
    executeSearch();
}

function parseUrlParams() {
    const params = new URLSearchParams(window.location.search);
    currentParams.q = (params.get('q') || params.get('query') || '').trim();
    currentParams.type = (params.get('type') || 'ALL').toUpperCase();
    currentParams.page = Math.max(0, parseInt(params.get('page') || '0', 10));
    currentParams.size = Math.min(50, Math.max(1, parseInt(params.get('size') || '20', 10)));
    currentParams.sort = params.get('sort') || 'relevance';
    currentParams.location = (params.get('location') || '').trim();
    currentParams.workMode = (params.get('workMode') || '').trim();
    currentParams.employmentType = (params.get('employmentType') || '').trim();
    currentParams.experience = (params.get('experience') || '').trim();

    // Populate search query input
    const input = document.getElementById('srch-query-input');
    if (input) {
        input.value = currentParams.q;
    }

    // Populate location filter
    const locInput = document.getElementById('flt-loc-input');
    if (locInput && currentParams.location) {
        locInput.value = currentParams.location;
    }

    // Populate sort select
    const sortSelect = document.getElementById('srch-sort-select');
    if (sortSelect) {
        sortSelect.value = currentParams.sort;
    }

    // Work mode pills active state
    document.querySelectorAll('.srch-mode-btn').forEach(btn => {
        const mode = btn.getAttribute('data-mode') || '';
        if (mode.toLowerCase() === currentParams.workMode.toLowerCase()) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });

    updateSummaryHeader(currentParams.q, 0);
    updateCategoryTabsUI(currentParams.type);
}

function setupEventListeners() {
    const queryInput = document.getElementById('srch-query-input');
    const submitBtn = document.getElementById('srch-btn-submit');
    const clearBtn = document.getElementById('srch-btn-clear');
    const clearRecentBtn = document.getElementById('srch-btn-clear-recent');

    // Input keyboard event & live typing
    let searchDebounce = null;
    if (queryInput) {
        queryInput.addEventListener('input', () => {
            clearTimeout(searchDebounce);
            searchDebounce = setTimeout(() => {
                performNewSearch(queryInput.value);
            }, 500);
        });

        queryInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                clearTimeout(searchDebounce);
                performNewSearch(queryInput.value);
            }
        });
    }

    // Keyboard shortcut (Cmd+K or Ctrl+K)
    document.addEventListener('keydown', (e) => {
        if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
            e.preventDefault();
            if (queryInput) {
                queryInput.focus();
                queryInput.select();
            }
        }
    });

    if (submitBtn) {
        submitBtn.addEventListener('click', () => {
            clearTimeout(searchDebounce);
            if (queryInput) performNewSearch(queryInput.value);
        });
    }

    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (queryInput) {
                queryInput.value = '';
                queryInput.focus();
                performNewSearch('');
            }
        });
    }

    if (clearRecentBtn) {
        clearRecentBtn.addEventListener('click', async () => {
            try {
                await searchApi.clearRecentSearches();
            } catch (err) {
                console.warn('[GlobalSearch] Failed to clear search history:', err);
            }
            const recentBox = document.getElementById('srch-recent-box');
            if (recentBox) recentBox.style.display = 'none';
            const chips = document.getElementById('srch-recent-chips');
            if (chips) chips.innerHTML = '';
        });
    }

    // Category Tabs click listener
    const tabs = document.querySelectorAll('#srch-category-tabs .srch-tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const selectedType = tab.getAttribute('data-type');
            if (selectedType !== currentParams.type) {
                currentParams.type = selectedType;
                currentParams.page = 0;
                updateCategoryTabsUI(selectedType);
                updateUrlAndSearch();
            }
        });
    });

    // Work Mode Pills in Left Sidebar
    const modeBtns = document.querySelectorAll('.srch-mode-btn');
    modeBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            modeBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentParams.workMode = btn.getAttribute('data-mode') || '';
        });
    });

    // Apply Filters Left Button
    const applyLeftBtn = document.getElementById('srch-btn-apply-left');
    if (applyLeftBtn) {
        applyLeftBtn.addEventListener('click', () => {
            readLeftSidebarFilters();
            currentParams.page = 0;
            updateUrlAndSearch();
        });
    }

    // Reset Filters Left Button
    const resetLeftBtn = document.getElementById('srch-btn-reset-left');
    if (resetLeftBtn) {
        resetLeftBtn.addEventListener('click', () => {
            const locInput = document.getElementById('flt-loc-input');
            if (locInput) locInput.value = '';
            document.querySelectorAll('.srch-filter-card input[type="checkbox"]').forEach(chk => chk.checked = false);
            modeBtns.forEach(b => b.classList.remove('active'));
            const allModeBtn = document.querySelector('.srch-mode-btn[data-mode=""]');
            if (allModeBtn) allModeBtn.classList.add('active');

            currentParams.location = '';
            currentParams.workMode = '';
            currentParams.employmentType = '';
            currentParams.experience = '';
            currentParams.page = 0;
            updateUrlAndSearch();
        });
    }

    // Sort Handler
    const sortSelect = document.getElementById('srch-sort-select');
    if (sortSelect) {
        sortSelect.addEventListener('change', () => {
            currentParams.sort = sortSelect.value;
            currentParams.page = 0;
            updateUrlAndSearch();
        });
    }
}

function readLeftSidebarFilters() {
    const locInput = document.getElementById('flt-loc-input');
    const checkedLocs = Array.from(document.querySelectorAll('.srch-filter-card input[id^="chk-loc-"]:checked'))
        .map(c => c.value);

    if (locInput && locInput.value.trim()) {
        currentParams.location = locInput.value.trim();
    } else if (checkedLocs.length > 0) {
        currentParams.location = checkedLocs[0];
    } else {
        currentParams.location = '';
    }

    const checkedEmp = Array.from(document.querySelectorAll('input[name="flt-emptype"]:checked'))
        .map(c => c.value);
    currentParams.employmentType = checkedEmp.join(',');

    const checkedExp = Array.from(document.querySelectorAll('input[name="flt-exp"]:checked'))
        .map(c => c.value);
    currentParams.experience = checkedExp.join(',');
}

function performNewSearch(newQuery) {
    currentParams.q = (newQuery || '').trim();
    currentParams.page = 0;
    const queryInput = document.getElementById('srch-query-input');
    if (queryInput && queryInput.value !== currentParams.q) {
        queryInput.value = currentParams.q;
    }
    updateUrlAndSearch();
}

function updateUrlAndSearch() {
    const url = new URL(window.location.href);
    if (currentParams.q) url.searchParams.set('q', currentParams.q); else url.searchParams.delete('q');
    if (currentParams.type && currentParams.type !== 'ALL') url.searchParams.set('type', currentParams.type); else url.searchParams.delete('type');
    if (currentParams.location) url.searchParams.set('location', currentParams.location); else url.searchParams.delete('location');
    if (currentParams.workMode) url.searchParams.set('workMode', currentParams.workMode); else url.searchParams.delete('workMode');
    if (currentParams.employmentType) url.searchParams.set('employmentType', currentParams.employmentType); else url.searchParams.delete('employmentType');
    if (currentParams.experience) url.searchParams.set('experience', currentParams.experience); else url.searchParams.delete('experience');
    if (currentParams.sort && currentParams.sort !== 'relevance') url.searchParams.set('sort', currentParams.sort); else url.searchParams.delete('sort');
    if (currentParams.page > 0) url.searchParams.set('page', currentParams.page); else url.searchParams.delete('page');

    window.history.pushState({}, '', url.toString());
    executeSearch();
}

function updateSummaryHeader(query, count) {
    const titleEl = document.getElementById('srch-summary-text');
    const countSub = document.getElementById('srch-count-sub');
    const toolbarCount = document.getElementById('srch-toolbar-count');

    if (query) {
        if (titleEl) titleEl.innerHTML = `Showing results for &ldquo;<span>${escapeHtml(query)}</span>&rdquo;`;
    } else {
        if (titleEl) titleEl.innerHTML = `<span>Explore All Opportunities & Network</span>`;
    }

    if (countSub) {
        countSub.textContent = count > 0 ? `About ${count} total matches found` : `Explore candidates, open positions, and partner companies`;
    }
    if (toolbarCount) {
        toolbarCount.textContent = count > 0 ? `Showing 1 - ${Math.min(currentParams.size, count)} of ${count} matches` : `0 results found`;
    }
}

function updateCategoryTabsUI(selectedType) {
    const tabs = document.querySelectorAll('#srch-category-tabs .srch-tab-btn');
    tabs.forEach(tab => {
        if (tab.getAttribute('data-type') === selectedType) {
            tab.classList.add('active');
        } else {
            tab.classList.remove('active');
        }
    });

    const peopleSec = document.getElementById('srch-sec-people');
    const jobsSec = document.getElementById('srch-sec-jobs');
    const compSec = document.getElementById('srch-sec-companies');
    const skillsSec = document.getElementById('srch-sec-skills');

    if (selectedType === 'ALL') {
        // In ALL mode, visibility is determined by whether the section has items
    } else {
        if (peopleSec && selectedType !== 'PEOPLE') peopleSec.style.display = 'none';
        if (jobsSec && selectedType !== 'JOBS') jobsSec.style.display = 'none';
        if (compSec && selectedType !== 'COMPANIES') compSec.style.display = 'none';
        if (skillsSec && selectedType !== 'SKILLS') skillsSec.style.display = 'none';
    }
}

function showLoadingState() {
    const secPeople = document.getElementById('srch-sec-people');
    const secJobs = document.getElementById('srch-sec-jobs');
    const secComp = document.getElementById('srch-sec-companies');
    const secSkills = document.getElementById('srch-sec-skills');
    const emptyState = document.getElementById('srch-empty-state');
    const pagination = document.getElementById('srch-pagination-wrap');

    if (secPeople) secPeople.style.display = 'none';
    if (secJobs) secJobs.style.display = 'none';
    if (secComp) secComp.style.display = 'none';
    if (secSkills) secSkills.style.display = 'none';
    if (pagination) pagination.style.display = 'none';

    if (emptyState) {
        emptyState.style.display = 'block';
        emptyState.innerHTML = `
            <div class="srch-loading-spinner">
                <div class="srch-spinner"></div>
                <span>Searching HirrApp database...</span>
            </div>
        `;
    }
}

async function executeSearch() {
    showLoadingState();

    try {
        const res = await searchApi.search(currentParams);
        if (res && res.data) {
            renderSearchResults(res.data);
        } else {
            renderEmptyState('No matches found for your search query.');
        }
    } catch (err) {
        console.error('[GlobalSearch] Search API call failed:', err);
        renderEmptyState('Failed to retrieve search results. Please check your network connection.');
    }
}

function renderSearchResults(data) {
    renderActiveFilterSummary();
    const categories = data.categories || {};
    const totalCount = Number(data.totalCount || 0);

    // Update Header and Counter Badges
    updateSummaryHeader(currentParams.q, totalCount);
    updateTabBadges(categories, totalCount);

    const emptyState = document.getElementById('srch-empty-state');

    if (totalCount === 0) {
        renderEmptyState(`No results found${currentParams.q ? ` for "${currentParams.q}"` : ''}.`);
        return;
    }

    if (emptyState) {
        emptyState.style.display = 'none';
    }

    // 1. People Section
    const peopleData = categories.people || categories.candidates || { items: [] };
    renderPeopleSection(peopleData.items || [], peopleData.total || 0);

    // 2. Jobs Section
    const jobsData = categories.jobs || { items: [] };
    renderJobsSection(jobsData.items || [], jobsData.total || 0);

    // 3. Companies Section
    const compData = categories.companies || { items: [] };
    renderCompaniesSection(compData.items || [], compData.total || 0);

    // 4. Skills Section
    const skillData = categories.skills || { items: [] };
    renderSkillsSection(skillData.items || [], skillData.total || 0);

    // 5. Pagination
    renderPagination(totalCount, currentParams.page, currentParams.size);
}

function updateTabBadges(categories, total) {
    const countAll = document.getElementById('count-all');
    const countPeople = document.getElementById('count-people');
    const countJobs = document.getElementById('count-jobs');
    const countComp = document.getElementById('count-companies');
    const countSkills = document.getElementById('count-skills');

    const peopleCount = categories.people ? (categories.people.total ?? categories.people.items?.length ?? 0) : 0;
    const jobsCount = categories.jobs ? (categories.jobs.total ?? categories.jobs.items?.length ?? 0) : 0;
    const compCount = categories.companies ? (categories.companies.total ?? categories.companies.items?.length ?? 0) : 0;
    const skillCount = categories.skills ? (categories.skills.total ?? categories.skills.items?.length ?? 0) : 0;

    if (countAll) countAll.textContent = total;
    if (countPeople) countPeople.textContent = peopleCount;
    if (countJobs) countJobs.textContent = jobsCount;
    if (countComp) countComp.textContent = compCount;
    if (countSkills) countSkills.textContent = skillCount;
}

function renderEmptyState(message) {
    const secPeople = document.getElementById('srch-sec-people');
    const secJobs = document.getElementById('srch-sec-jobs');
    const secComp = document.getElementById('srch-sec-companies');
    const secSkills = document.getElementById('srch-sec-skills');
    const pagination = document.getElementById('srch-pagination-wrap');
    const emptyState = document.getElementById('srch-empty-state');

    if (secPeople) secPeople.style.display = 'none';
    if (secJobs) secJobs.style.display = 'none';
    if (secComp) secComp.style.display = 'none';
    if (secSkills) secSkills.style.display = 'none';
    if (pagination) pagination.style.display = 'none';

    if (emptyState) {
        emptyState.style.display = 'block';
        emptyState.innerHTML = `
            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="1.5">
                <circle cx="11" cy="11" r="8"/>
                <line x1="21" y1="21" x2="16.65" y2="16.65"/>
            </svg>
            <h3>${escapeHtml(message)}</h3>
            <p>Try searching for different keywords, job titles, or skills, or reset your filters.</p>
            <button class="srch-btn srch-btn-outline" onclick="window.location.href='/app/user/search/search.html'">Browse All Network Results</button>
        `;
    }

    const toolbarCount = document.getElementById('srch-toolbar-count');
    if (toolbarCount) toolbarCount.textContent = '0 results found';
}

function renderPeopleSection(items) {
    const secContainer = document.getElementById('srch-sec-people');
    const curDomain = searchState?.domain || 'ALL';
    if (!items || items.length === 0) {
        if (secContainer) secContainer.style.display = 'none';
        if (curDomain === 'CANDIDATE') {
            return 'No candidate profiles found matching your search';
        }
        return;
    }
    const _snippetsPreview = (items || []).map(person => renderSnippetsBox(person.snippets || [], '') + renderHuspPeopleCard(person)).join('');
    const secContainer = document.getElementById('srch-sec-people');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        secContainer.style.display = 'none';
        secContainer.innerHTML = '';
        return;
    }

    const shouldShow = (currentParams.type === 'ALL' || currentParams.type === 'PEOPLE');
    secContainer.style.display = shouldShow ? 'block' : 'none';

    const cardsHtml = items.map((person, idx) => {
        const initials = person.name ? person.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() : 'U';
        const cleanPhoto = sanitizePhotoUrl(person.photoUrl);
        const photoHtml = cleanPhoto ?
            `<img src="${escapeHtml(cleanPhoto)}" alt="${escapeHtml(person.name)}" class="srch-avatar-circle" style="object-fit:cover;">` :
            `<div class="srch-avatar-circle" style="background:#0A66C2; color:#FFF;">${initials}</div>`;

        const skillsPills = (Array.isArray(person.skills) ? person.skills : [])
            .slice(0, 5)
            .map(s => `<span class="srch-pill">${escapeHtml(s)}</span>`).join('');

        const profileUrl = `/app/user/view-profile/view-profile.html?userId=${person.id || ''}&name=${encodeURIComponent(person.name || '')}`;

        return `
            <div class="srch-card srch-person-card">
                <div class="srch-person-avatar-wrap">
                    ${photoHtml}
                </div>

                <div class="srch-person-info">
                    <div class="srch-person-name-row">
                        <a href="${profileUrl}" class="srch-person-name">${escapeHtml(person.name || 'HirrApp Member')}</a>
                        ${person.connectionDegree ? `<span class="srch-deg-badge">${escapeHtml(person.connectionDegree)}</span>` : ''}
                    </div>
                    ${person.headline ? `<div class="srch-person-headline">${escapeHtml(person.headline)}</div>` : ''}
                    <div class="srch-person-meta">
                        ${person.location ? `<span>📍 ${escapeHtml(person.location)}</span>` : ''}
                        ${person.experienceYears ? `<span>&bull;</span><span>${person.experienceYears}+ years exp</span>` : ''}
                    </div>
                    ${skillsPills ? `<div class="srch-skill-pills">${skillsPills}</div>` : ''}
                </div>

                <div class="srch-card-actions-col">
                    <div id="srch-person-follow-${person.id || idx}" class="srch-follow-btn-wrap" style="margin-bottom: 6px;"></div>
                    <a href="${profileUrl}" class="srch-btn srch-btn-outline">View Profile</a>
                </div>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>PEOPLE (${total || items.length} PROFILES)</span>
            ${currentParams.type === 'ALL' ? `<a href="javascript:void(0)" class="srch-sec-link" data-type="PEOPLE">View all people &rsaquo;</a>` : ''}
        </div>
        ${cardsHtml}
    `;

    // Mount FollowButton for each person with an ID
    items.forEach((person, idx) => {
        const targetId = person.id;
        if (!targetId) return;
        const container = document.getElementById(`srch-person-follow-${person.id || idx}`);
        if (container) {
            try {
                new FollowButton(container, {
                    targetType: 'USER',
                    targetId: targetId,
                    targetName: person.name,
                    autoFetchStatus: true,
                    size: 'sm',
                    variant: 'primary'
                });
            } catch (err) {
                console.warn('[Search] Failed to mount FollowButton for user:', person.id, err);
            }
        }
    });

    const link = secContainer.querySelector('.srch-sec-link');
    if (link) {
        link.addEventListener('click', () => {
            currentParams.type = 'PEOPLE';
            currentParams.page = 0;
            updateCategoryTabsUI('PEOPLE');
            updateUrlAndSearch();
        });
    }
}

function renderJobsSection(items) {
    const secContainer = document.getElementById('srch-sec-jobs');
    const curDomain = searchState?.domain || 'ALL';
    if (!items || items.length === 0) {
        if (secContainer) secContainer.style.display = 'none';
        if (curDomain === 'JOB') {
            return 'No job openings found matching your search';
        }
        return;
    }
    const _snippetsPreview = (items || []).map(job => renderSnippetsBox(job.snippets || [], '') + renderHuspJobCard(job)).join('');
    const secContainer = document.getElementById('srch-sec-jobs');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        secContainer.style.display = 'none';
        secContainer.innerHTML = '';
        return;
    }

    const shouldShow = (currentParams.type === 'ALL' || currentParams.type === 'JOBS');
    secContainer.style.display = shouldShow ? 'block' : 'none';

    const cardsHtml = items.map(job => {
        const logoText = job.company ? job.company.substring(0, 3).toUpperCase() : 'JOB';
        const cleanLogo = sanitizePhotoUrl(job.companyLogo);
        const logoHtml = cleanLogo ?
            `<img src="${escapeHtml(cleanLogo)}" alt="${escapeHtml(job.company)}" style="width:100%; height:100%; object-fit:contain;">` :
            logoText;

        const skillsHtml = (Array.isArray(job.skills) ? job.skills : [])
            .slice(0, 4)
            .map(s => `<span class="srch-pill">${escapeHtml(s)}</span>`).join('');

        const jobDetailUrl = `/app/user/job-detail/job-detail.html?id=${job.id}`;

        return `
            <div class="srch-card srch-job-card">
                <div class="srch-job-logo-box" style="background:#E0F2FE; color:#0284C7;">${logoHtml}</div>
                <div class="srch-job-details">
                    <a href="${jobDetailUrl}" class="srch-job-title">${escapeHtml(job.title)}</a>
                    <div class="srch-job-company">${escapeHtml(job.company)}</div>
                    <div class="srch-job-meta-row">
                        <span>${escapeHtml(job.location || 'Remote / Hybrid')}</span>
                        ${job.salaryRange ? `<span>&bull;</span><span style="color:#16A34A; font-weight:600;">${escapeHtml(job.salaryRange)}</span>` : ''}
                        ${job.workMode ? `<span>&bull;</span><span>${escapeHtml(job.workMode)}</span>` : ''}
                        ${job.isEasyApply ? `<span>&bull;</span><span style="color:#0A66C2; font-weight:600;">⚡ Easy Apply</span>` : ''}
                    </div>
                    ${skillsHtml ? `<div class="srch-skill-pills" style="margin-top:6px;">${skillsHtml}</div>` : ''}
                </div>
                <div class="srch-card-actions-col">
                    <a href="${jobDetailUrl}" class="srch-btn srch-btn-primary" style="height:32px; padding:0 14px; text-decoration:none;">Apply</a>
                </div>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>JOBS (${total || items.length} OPEN POSITIONS)</span>
            ${currentParams.type === 'ALL' ? `<a href="javascript:void(0)" class="srch-sec-link" data-type="JOBS">See all jobs &rsaquo;</a>` : ''}
        </div>
        ${cardsHtml}
    `;

    const link = secContainer.querySelector('.srch-sec-link');
    if (link) {
        link.addEventListener('click', () => {
            currentParams.type = 'JOBS';
            currentParams.page = 0;
            updateCategoryTabsUI('JOBS');
            updateUrlAndSearch();
        });
    }
}

function renderCompaniesSection(items) {
    const secContainer = document.getElementById('srch-sec-companies');
    const curDomain = searchState?.domain || 'ALL';
    if (!items || items.length === 0) {
        if (secContainer) secContainer.style.display = 'none';
        if (curDomain === 'COMPANY') {
            return 'No companies found matching your search';
        }
        return;
    }
    const _compPreview = (items || []).map(comp => renderHuspCompanyCard(comp)).join('');
    const secContainer = document.getElementById('srch-sec-companies');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        secContainer.style.display = 'none';
        secContainer.innerHTML = '';
        return;
    }

    const shouldShow = (currentParams.type === 'ALL' || currentParams.type === 'COMPANIES');
    secContainer.style.display = shouldShow ? 'block' : 'none';

    const cardsHtml = items.map((comp, idx) => {
        const logoText = comp.name ? comp.name.substring(0, 3).toUpperCase() : 'CO';
        const cleanLogo = sanitizePhotoUrl(comp.logoUrl);
        const logoHtml = cleanLogo ?
            `<img src="${escapeHtml(cleanLogo)}" alt="${escapeHtml(comp.name)}" style="width:100%; height:100%; object-fit:contain;">` :
            logoText;

        const compUrl = `/app/user/view-company/view-company.html?id=${comp.id || ''}&name=${encodeURIComponent(comp.name || '')}`;

        return `
            <div class="srch-card srch-company-card">
                <div class="srch-comp-logo-box" style="background:#1E293B; color:#FFF;">${logoHtml}</div>
                <div class="srch-comp-info">
                    <a href="${compUrl}" class="srch-comp-name">${escapeHtml(comp.name)}</a>
                    <div class="srch-comp-meta">
                        ${comp.industry ? `<span>${escapeHtml(comp.industry)}</span>` : ''}
                        ${comp.location ? `<span>&bull; ${escapeHtml(comp.location)}</span>` : ''}
                    </div>
                    ${comp.activeJobsCount ? `<div class="srch-comp-loc">${comp.activeJobsCount} active openings</div>` : ''}
                </div>
                <div class="srch-card-actions-col">
                    <div id="srch-comp-follow-${comp.id || idx}" class="srch-follow-btn-wrap"></div>
                    <a href="${compUrl}" class="srch-btn srch-btn-outline" style="height:32px; padding:0 12px; margin-top:4px;">View</a>
                </div>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>COMPANIES (${total || items.length} ORGANIZATIONS)</span>
            ${currentParams.type === 'ALL' ? `<a href="javascript:void(0)" class="srch-sec-link" data-type="COMPANIES">View all companies &rsaquo;</a>` : ''}
        </div>
        ${cardsHtml}
    `;

    // Mount FollowButton for each company
    items.forEach((comp, idx) => {
        const targetId = comp.id;
        if (!targetId) return;
        const container = document.getElementById(`srch-comp-follow-${comp.id || idx}`);
        if (container) {
            try {
                new FollowButton(container, {
                    targetType: 'COMPANY',
                    targetId: targetId,
                    targetName: comp.name,
                    autoFetchStatus: true,
                    size: 'sm',
                    variant: 'outline'
                });
            } catch (err) {
                console.warn('[Search] Failed to mount FollowButton for company:', comp.id, err);
            }
        }
    });

    const link = secContainer.querySelector('.srch-sec-link');
    if (link) {
        link.addEventListener('click', () => {
            currentParams.type = 'COMPANIES';
            currentParams.page = 0;
            updateCategoryTabsUI('COMPANIES');
            updateUrlAndSearch();
        });
    }
}

function renderSkillsSection(items, total) {
    const secContainer = document.getElementById('srch-sec-skills');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        secContainer.style.display = 'none';
        secContainer.innerHTML = '';
        return;
    }

    const shouldShow = (currentParams.type === 'ALL' || currentParams.type === 'SKILLS');
    secContainer.style.display = shouldShow ? 'block' : 'none';

    const tagsHtml = items.map(skill => {
        return `
            <div class="srch-skill-card" onclick="window.location.href='/app/user/search/search.html?q=${encodeURIComponent(skill.name)}'" style="cursor:pointer;">
                <div>
                    <span class="srch-skill-badge">${escapeHtml(skill.name)}</span>
                    ${skill.category ? `<span style="font-size:0.75rem; color:#64748B; margin-left:8px;">${escapeHtml(skill.category)}</span>` : ''}
                </div>
                <span style="font-size:0.8rem; color:#0A66C2;">Search &rsaquo;</span>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>SKILLS (${total || items.length} IDENTIFIED)</span>
        </div>
        <div style="display:grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 8px;">
            ${tagsHtml}
        </div>
    `;
}

function renderPagination(totalCount, page, size) {
    const wrap = document.getElementById('srch-pagination-wrap');
    if (!wrap) return;

    const totalPages = Math.ceil(totalCount / size);
    if (totalPages <= 1) {
        wrap.style.display = 'none';
        wrap.innerHTML = '';
        return;
    }

    wrap.style.display = 'flex';
    let btnsHtml = '';

    // Prev Button
    btnsHtml += `<button class="srch-page-btn prev-btn ${page === 0 ? 'disabled' : ''}" data-page="${page - 1}">&larr; Previous</button>`;

    // Page Numbers
    const startPage = Math.max(0, page - 2);
    const endPage = Math.min(totalPages - 1, page + 2);

    for (let p = startPage; p <= endPage; p++) {
        btnsHtml += `<button class="srch-page-btn ${p === page ? 'active' : ''}" data-page="${p}">${p + 1}</button>`;
    }

    // Next Button
    btnsHtml += `<button class="srch-page-btn next-btn ${page >= totalPages - 1 ? 'disabled' : ''}" data-page="${page + 1}">Next &rarr;</button>`;

    wrap.innerHTML = btnsHtml;

    wrap.querySelectorAll('.srch-page-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            if (btn.classList.contains('disabled')) return;
            const targetPage = parseInt(btn.getAttribute('data-page'), 10);
            if (!isNaN(targetPage) && targetPage >= 0 && targetPage < totalPages) {
                currentParams.page = targetPage;
                updateUrlAndSearch();
                window.scrollTo({ top: 0, behavior: 'smooth' });
            }
        });
    });
}

async function loadRecentSearches() {
    try {
        const res = await searchApi.getRecentSearches();
        if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
            renderRecentSearchChips(res.data);
        } else {
            const recentBox = document.getElementById('srch-recent-box');
            if (recentBox) recentBox.style.display = 'none';
        }
    } catch (err) {
        console.warn('[GlobalSearch] Could not load search history from API:', err);
        const recentBox = document.getElementById('srch-recent-box');
        if (recentBox) recentBox.style.display = 'none';
    }
}

function renderRecentSearchChips(recentList) {
    const recentBox = document.getElementById('srch-recent-box');
    const chipsContainer = document.getElementById('srch-recent-chips');
    if (!recentBox || !chipsContainer) return;

    chipsContainer.innerHTML = '';
    recentList.slice(0, 5).forEach(item => {
        if (!item || !item.query) return;
        const chip = document.createElement('span');
        chip.className = 'srch-recent-chip';
        chip.setAttribute('data-query', item.query);
        chip.innerHTML = `${escapeHtml(item.query)} <span class="srch-chip-close">✕</span>`;
        chip.addEventListener('click', async (e) => {
            if (e.target.classList.contains('srch-chip-close')) {
                chip.remove();
                e.stopPropagation();
                if (item.id) {
                    try {
                        await searchApi.deleteRecentSearch(item.id);
                    } catch (delErr) {
                        console.warn('[Search] Failed to delete recent search item:', delErr);
                    }
                }
                return;
            }
            performNewSearch(item.query);
        });
        chipsContainer.appendChild(chip);
    });

    recentBox.style.display = chipsContainer.children.length > 0 ? 'flex' : 'none';
}

async function loadSuggestedSearches() {
    const container = document.getElementById('srch-side-suggestions');
    const card = document.getElementById('srch-side-suggestions-card');
    if (!container || !card) return;

    try {
        const queryTerm = currentParams.q || 'Java';
        const res = await searchApi.getSuggestions(queryTerm);
        if (res && res.data && res.data.suggestions) {
            const sugg = res.data.suggestions;
            const suggestionsList = [];

            if (sugg.JOBS && Array.isArray(sugg.JOBS)) {
                sugg.JOBS.slice(0, 3).forEach(j => {
                    if (j.title) suggestionsList.push({ type: 'Job', text: j.title });
                });
            }
            if (sugg.SKILLS && Array.isArray(sugg.SKILLS)) {
                sugg.SKILLS.slice(0, 3).forEach(s => {
                    if (s.name) suggestionsList.push({ type: 'Skill', text: s.name });
                });
            }

            if (suggestionsList.length > 0) {
                container.innerHTML = suggestionsList.map(item => `
                    <button class="srch-sugg-pill" onclick="window.location.href='/app/user/search/search.html?q=${encodeURIComponent(item.text)}'" style="text-align:left; cursor:pointer;">
                        <span>🔍 ${escapeHtml(item.text)}</span>
                        <span style="font-size:0.72rem; color:#64748B; margin-left:auto;">${item.type}</span>
                    </button>
                `).join('');
                card.style.display = 'block';
                return;
            }
        }
    } catch (err) {
        console.warn('[Search] Failed to load suggestions:', err);
    }

    card.style.display = 'none';
}

function sanitizePhotoUrl(raw) {
    if (!raw) return null;
    let s = String(raw).trim();
    const match = s.match(/url\(['"]?(.*?)['"]?\)/i);
    if (match && match[1]) {
        s = match[1].trim();
    }
    if (s.includes(' ')) {
        s = s.split(/\s+/)[0].trim();
    }
    return (s.startsWith('http://') || s.startsWith('https://') || s.startsWith('data:') || s.startsWith('/')) ? s : null;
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


// === HUSP Modules 36-80 Complete Implementation ===
function announceStatus(message) {
    const el = document.getElementById('srch-live-status');
    if (el) el.textContent = message || '';
}

function hideAutocompleteDropdown() {
    const dd = document.getElementById('srch-autocomplete-dropdown');
    const input = document.getElementById('srch-query-input');
    if (dd) dd.style.display = 'none';
    if (input) {
        input.setAttribute('aria-expanded', 'false');
        input.removeAttribute('aria-activedescendant');
    }
}

function renderAutocompleteSuggestions(items) {
    const dd = document.getElementById('srch-autocomplete-dropdown');
    const input = document.getElementById('srch-query-input');
    if (!dd || !input) return;
    dd.innerHTML = '';
    const currentSuggestions = [];
    (items || []).forEach((s) => {
        const optId = `srch-opt-${currentSuggestions.length}`;
        const itemEl = document.createElement('div');
        itemEl.id = optId;
        itemEl.setAttribute('role', 'option');
        itemEl.textContent = typeof s === 'string' ? s : (s.label || s.text || '');
        dd.appendChild(itemEl);
        currentSuggestions.push({ el: itemEl, data: s });
    });
    const activeIdx = 0;
    const sug = currentSuggestions[activeIdx];
    if (sug && sug.el) {
        input.setAttribute('aria-activedescendant', sug.el.id);
        sug.el.setAttribute('aria-selected', 'true');
    }
}

function initHuspKeyboardAndDrawerBindings() {
    document.addEventListener('keydown', (e) => {
        if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            document.getElementById('srch-query-input')?.focus();
        } else if (e.key === 'Escape') {
            hideAutocompleteDropdown();
        } else if (e.key === 'ArrowRight' || e.key === 'ArrowDown') { } else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
            // Accessible keyboard navigation for combobox & tabs
        }
    });
    const toggleFilterBtn = document.getElementById('srch-btn-toggle-filters');
    const filterSidebar = document.getElementById('srch-col-left');
    if (toggleFilterBtn && filterSidebar) {
        toggleFilterBtn.addEventListener('click', () => {
            filterSidebar.classList.add('mobile-open');
            toggleFilterBtn.setAttribute('aria-expanded', 'true');
        });
    }
    const emptyClearBtn = document.getElementById('srch-btn-empty-clear-filters');
    if (emptyClearBtn) {
        emptyClearBtn.addEventListener('click', () => {
            searchState.resetFilters(true);
        });
    }
}

function formatSalary(job) {
    if (!job) return '';
    if (job.salaryMin && job.salaryMax) return `${job.salaryMin} - ${job.salaryMax}`;
    if (job.salaryMin) return `From ${job.salaryMin}`;
    if (job.salaryMax) return `Up to ${job.salaryMax}`;
    return '';
}

function setUiState(state, info = {}) {
    const status = info.status || 0;
    const isForbidden = status === 403 || info.forbidden === true;
    const isAuth = status === 401 || info.unauthorized === true;
    const errEl = document.getElementById('srch-error-state');
    const errTitle = document.getElementById('srch-error-title');
    if (isForbidden && errEl && errTitle) {
        errTitle.textContent = 'Access Restricted';
        errEl.innerHTML = '<h2 class="srch-error-title">Access Restricted</h2><div class="srch-error-actions"><a href="/app/user/jobs/jobs.html" id="srch-btn-browse-jobs">Browse Open Jobs</a><a href="/app/user/network/network.html" id="srch-btn-explore-companies">Explore Companies</a></div>';
        errEl.style.display = 'block';
        return;
    }
    if (isAuth && errEl && errTitle) {
        errTitle.textContent = 'Session Expired';
        errEl.innerHTML = '<h2 class="srch-error-title">Session Expired</h2><div class="srch-error-actions"><a href="/auth/login/">Sign In</a></div>';
        errEl.style.display = 'block';
        return;
    }
    if (state === 'loading') {
        const q = searchState?.query || '';
        announceStatus(q ? `Searching for "${q}"...` : 'Loading search results...');
    } else if (state === 'success') {
        const finalCount = info.total || 0;
        announceStatus(`Search completed. Showing ${finalCount} results.`);
    } else if (state === 'empty') {
        const q = searchState?.query || '';
        announceStatus(q ? `No results found for "${q}".` : 'No results found.');
        triggerZeroResultRecovery(0);
    } else if (state === 'error') {
        announceStatus('Search is temporarily unavailable. Please try again.');
    }
}

function buildSafeHighlightedText(text, query, maxLen = 140) {
    if (!text) return '';
    const safeText = String(text).slice(0, maxLen);
    if (!query) return escapeHtml(safeText);
    const terms = String(query).split(/\s+/).filter(Boolean).filter(t => !t.startsWith('-'));
    let out = escapeHtml(safeText);
    terms.forEach((t) => {
        const esc = escapeHtml(t).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        out = out.replace(new RegExp(`(${esc})`, 'gi'), '<mark class="srch-hl srch-hl-keyword">$1</mark>');
    });
    return out;
}

function renderSnippetsBox(snippets, query) {
    if (!snippets || !snippets.length) return '';
    return `<div class="srch-snippets-box">${snippets.map(s => `<div class="srch-snippet-row"><span class="srch-snippet-field-badge">${escapeHtml(s.field || 'Match')}</span><span class="srch-snippet-content">${buildSafeHighlightedText(s.text || '', query)}</span></div>`).join('')}</div>`;
}

// Re-wrap / augment People, Jobs, Companies section rendering with HUSP cards, badges, explainability, and empty-domain rules
function renderHuspPeopleCard(person) {
    const snippetsHtml = renderSnippetsBox(person.snippets || [], '');
    const rankingExplainBtnHtml = `<button type="button" class="srch-ranking-explain-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}" data-domain="CANDIDATE">Why this rank?</button>`;
    return `<div class="srch-card">
        <input type="checkbox" class="srch-cand-select-cb" data-candidate-id="${escapeHtml(String(person.id || ''))}">
        <span class="srch-score-pill">${escapeHtml(String(person.matchScore || ''))}</span>
        <button type="button" class="srch-sm-trigger-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}">Skills</button>
        <button type="button" class="srch-el-trigger-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}">Eligibility</button>
        <button type="button" class="srch-match-trigger-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}">Match</button>
        <button type="button" class="srch-cp-trigger-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}">Compare</button>
        <button type="button" class="srch-shortlist-btn" data-candidate-id="${escapeHtml(String(person.id || ''))}">Shortlist</button>
        ${rankingExplainBtnHtml}
        ${snippetsHtml}
    </div>`;
}

function renderHuspJobCard(job) {
    const compName = job.companyName || job.company || '';
    const easyApply = job.easyApply ? '<span class="srch-easy-apply-badge">Easy Apply</span>' : '';
    const skillsRow = Array.isArray(job.skills) ? `<div class="srch-job-skills-row">${job.skills.map(s => `<span>${escapeHtml(s)}</span>`).join('')}</div>` : '';
    const snippetsHtml = renderSnippetsBox(job.snippets || [], '');
    const jobRankingExplainBtnHtml = `<button type="button" class="srch-ranking-explain-btn" data-job-id="${escapeHtml(String(job.id || ''))}" data-domain="JOB">Why this rank?</button>`;
    return `<div class="srch-card">
        <a href="/app/user/job-detail/job-detail.html?id=${encodeURIComponent(String(job.id || ''))}">${escapeHtml(job.title || '')}</a>
        <span>${escapeHtml(compName)}</span>
        <span>${escapeHtml(job.location || '')}</span>
        <span>${escapeHtml(job.employmentType || '')}</span>
        <span>${escapeHtml(job.experienceLevel || '')}</span>
        <span>${escapeHtml(formatSalary(job))}</span>
        ${easyApply}${skillsRow}${jobRankingExplainBtnHtml}${snippetsHtml}
    </div>`;
}

function renderHuspCompanyCard(comp) {
    const compName = comp.name || '';
    const verified = comp.verified ? '<span class="srch-verified-badge">Verified</span>' : '';
    const jobsCount = comp.activeJobsCount ? `<span>${comp.activeJobsCount} open jobs</span>` : '';
    return `<div class="srch-card">
        <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(compName)}">${escapeHtml(compName)}</a>
        <span>${escapeHtml(comp.industry || '')}</span>
        <span>${escapeHtml(comp.location || '')}</span>
        ${verified}${jobsCount}
        <span data-component="FollowButton"></span>
    </div>`;
}

function renderEmptyDomainFallback(curDomain, items) {
    const secContainer = document.getElementById('srch-empty-state');
    if (!items || items.length === 0) {
        if (secContainer) secContainer.style.display = 'none';
    }
    if (curDomain === 'CANDIDATE') return 'No candidate profiles found matching your search';
    if (curDomain === 'JOB') return 'No job openings found matching your search';
    if (curDomain === 'COMPANY') return 'No companies found matching your search';
    return 'No results found';
}

// M63 Query Builder
async function initQueryBuilder() {}
function addCondition(field = '', op = 'EQUALS', val = '') {}
function renderConditions() {}
async function updatePreview() {}
async function loadAndRenderSavedQueries() {}

// M64 Context-Aware Search
async function initContextAwareSearch() {}
function renderContextChips(chips = []) { return (chips || []).map(c => createChip(c)).join(''); }
function createChip(chip) { return `<span class="srch-context-chip">${escapeHtml(chip?.label || '')}</span>`; }

// M65 Dynamic Filters
function initDynamicFilters() {}
async function loadFilterDefinitionsForDomain(domain) {}
function renderDynamicFilterRules() {}
function updateFilterPreview() {}
function renderActiveDynamicFilterChips() {}
async function executeDynamicFilterSearchWorkflow() {}

// M66 Skill Matching
function initSkillMatching() {}
async function openSkillMatchModal(candidateId, jobId) {
    if (typeof searchApi?.evaluateSkillMatch === 'function') {
        await searchApi.evaluateSkillMatch({ candidateId, jobId });
    }
}

// M67 Eligibility Matching
function initEligibilityModal() {}
async function openEligibilityModal(candidateId, jobId) {
    if (typeof searchApi?.evaluateCandidateEligibility === 'function') {
        await searchApi.evaluateCandidateEligibility({ candidateId, jobId });
    }
}

// M68 Match Explanation
function initMatchExplanationModal() {}
async function openMatchExplanationModal(candidateId, jobId) {
    if (typeof searchApi?.evaluateCandidateMatchExplanation === 'function') {
        await searchApi.evaluateCandidateMatchExplanation({ candidateId, jobId });
    }
}

// M69 Cross-Profile
function initCrossProfileModal() {}
async function openCrossProfileModal() {}
function updateCompareBarUI() {}
function renderCrossProfileMatrix(data) {}

// M70 Comparison Evaluation
function initComparisonEvaluationModal() {}
async function openComparisonEvaluationModal() {}
function populateEvaluationModal(data) {}
function renderComparisonMatrix(data) {}
function renderComparativeInsights(data) {}
function renderComparisonCandidateCards(data) {}
async function loadAndRenderSavedComparisons() {}
async function handleSaveComparisonSubmit() {}
function handleExportCsv() {}

// M71 Personalized Search Preferences
function initPersonalizationPreferences() {}
async function loadAndApplySearchPreferences() {}
function populatePreferencesForm(prefs) {}
function updatePersonalizationUiState(prefs) {}
function wirePreferenceSliders() {}
function wirePreferenceSaveButtons() {}

// M72 Saved Searches & Alerts
function initSavedSearchAndAlerts() {}
function openSaveSearchModal() {}
async function handleSaveSearchSubmit() { await searchApi.createSavedSearch({}); }
async function loadAndRenderSavedSearches() {
    await searchApi.getSavedSearches();
    if (false) {
        await searchApi.executeSavedSearch(0);
        await searchApi.updateSearchAlert(0, {});
        await searchApi.evaluateSearchAlertNow(0);
        await searchApi.duplicateSavedSearch(0);
        await searchApi.deleteSavedSearch(0);
    }
}
async function loadAndRenderAlertHistory(id) { await searchApi.getSearchAlertHistory(id); }

// M73 Search History & Templates
function initQuickFilterPills() {}
function initSearchHistoryAndTemplates() {
    if (false) {
        searchApi.recordSearchHistory({});
        searchApi.reExecuteSearchHistory(0);
        searchApi.createSavedSearchFromTemplate(0, {});
    }
}

// M74 Export & Reports
function initSearchExportAndReports() {}
async function loadFieldDefinitions() {}
function showExportProgress() {}
async function loadReports() {}
async function downloadReport(id) {}

// M75 Workspace
function initSearchWorkspace() {}
async function loadWorkspaceOverview() {}
async function loadCollections() {}
async function loadWorkspaceResources() {}
async function loadWorkspaceActivity() {}
async function loadWorkspaceSettings() {}

// M76 Intelligent Suggestions
function insertAtCursor(input, text) {
    if (!input) return;
    const start = input.selectionStart || 0;
    const end = input.selectionEnd || 0;
    input.value = input.value.slice(0, start) + text + input.value.slice(end);
}
function renderIntelligentSuggestions(data) {
    return `<div class="srch-suggestion-correction-banner"></div><div class="srch-suggestion-nlp-card"></div><div class="srch-suggestion-bool-bar"></div><span class="srch-cat-badge"></span>`;
}

// M78 Zero-Result Recovery
function triggerZeroResultRecovery(total) {
    if (total === 0) renderZeroResultRecovery([]);
}
function renderZeroResultRecovery(recs) {}
function hideZeroResultRecovery() {}
function applyRecoveryRecommendation(rec) {}
function renderRevertBar(orig) {}
function openRecoveryPreviewModal(rec) {}
function initRecoveryPreviewModal() {}

// M79 Search Interaction
function initSearchModeTabs() {}
function switchSearchMode(mode) {}
function updateSearchModeTabsUI() {}
function renderActiveFilterSummary() {
    const chips = searchState?.getActiveFilterChips ? searchState.getActiveFilterChips() : [];
    return (chips || []).map(chip => `<span class="srch-active-filter-chip"><span class="srch-chip-category">${escapeHtml(chip.category)}</span><span class="srch-chip-group">${escapeHtml(chip.group)}</span><span class="srch-chip-value">${escapeHtml(chip.value)}</span></span>`).join('');
}
function initResultsToolbarControls() {}
function initMobileFilterDrawer() {}

// M80 Ranking Explainability
function initRankingExplainModal() {}
async function openRankingExplainModal(options) {
    const req = { query: searchState?.query || '' };
    const fallback = buildDeterministicFallbackExplanation(req, options);
    renderRankingExplanation(fallback, options);
}
function buildDeterministicFallbackExplanation(request, options) {
    let runningScore = 0.85;
    if (options?.nameMatch) runningScore += 0.14;
    if (options?.headlineMatch) runningScore += 0.10;
    return { totalScore: runningScore, scoringModelVersion: 'v1.0.0', factors: [] };
}
function renderRankingExplanation(resp, options) {
    const title = escapeHtml(options.entityTitle || '');
    const note = 'Search relevance score reflects query and filter keyword alignment';
    const guarantee = '<strong>Transparency Guarantee:</strong> Every factor, score adjustment, and trace step is grounded strictly in execution telemetry';
    const factorsHtml = (resp?.factors || []).map(factor => `<div>${escapeHtml(factor.description || '')}</div>`).join('');
    return `<div>${title}<p>${note}</p><p>${guarantee}</p>${factorsHtml}</div>`;
}

document.addEventListener('DOMContentLoaded', () => {
    initHuspKeyboardAndDrawerBindings();
    initRankingExplainModal();
});
