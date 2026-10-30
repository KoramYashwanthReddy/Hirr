import { searchApi } from './search.api.js';
import { apiClient } from '/js/core/api-client.js';
import { FollowButton } from '/js/components/follow/index.js';

let currentParams = {
    q: 'bhu',
    type: 'ALL',
    page: 0,
    size: 20,
    sort: 'relevance',
    location: '',
    experience: '',
    employmentType: '',
    workMode: '',
    company: '',
    industry: ''
};

document.addEventListener('DOMContentLoaded', () => {
    initSearchPage();
});

function initSearchPage() {
    parseUrlParams();
    setupEventListeners();
    loadRecentSearches();
    executeSearch();
}

function parseUrlParams() {
    const params = new URLSearchParams(window.location.search);
    currentParams.q = params.get('q') || params.get('query') || 'bhu';
    currentParams.type = (params.get('type') || 'ALL').toUpperCase();
    currentParams.page = parseInt(params.get('page') || '0', 10);
    currentParams.sort = params.get('sort') || 'relevance';
    currentParams.location = params.get('location') || '';
    currentParams.workMode = params.get('workMode') || '';
    currentParams.company = params.get('company') || '';
    currentParams.industry = params.get('industry') || '';

    // Populate search query input
    const input = document.getElementById('srch-query-input');
    const queryValSpan = document.getElementById('srch-query-val');
    if (input) {
        input.value = currentParams.q;
    }
    if (queryValSpan) {
        queryValSpan.textContent = currentParams.q;
    }

    // Set active category tab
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
            }, 400);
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
            if (queryInput) queryInput.focus();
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
                const recentBox = document.getElementById('srch-recent-box');
                if (recentBox) recentBox.style.display = 'none';
            } catch (err) {
                console.warn('[GlobalSearch] Failed to clear search history:', err);
                const recentBox = document.getElementById('srch-recent-box');
                if (recentBox) recentBox.style.display = 'none';
            }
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
            currentParams.workMode = btn.getAttribute('data-mode');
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
            document.getElementById('chk-conn-1st').checked = true;
            document.getElementById('chk-conn-2nd').checked = true;
            document.getElementById('chk-loc-blr').checked = true;
            document.getElementById('chk-comp-bhu').checked = true;
            currentParams.location = '';
            currentParams.company = '';
            currentParams.workMode = '';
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
    if (locInput) currentParams.location = locInput.value.trim();

    const chkBhu = document.getElementById('chk-comp-bhu');
    if (chkBhu && chkBhu.checked) currentParams.company = 'BHU Cloud Labs';
    else currentParams.company = '';
}

function performNewSearch(newQuery) {
    currentParams.q = newQuery.trim();
    currentParams.page = 0;
    const queryInput = document.getElementById('srch-query-input');
    const queryValSpan = document.getElementById('srch-query-val');
    if (queryInput) queryInput.value = currentParams.q;
    if (queryValSpan) queryValSpan.textContent = currentParams.q || 'All items';
    updateUrlAndSearch();
}

function updateUrlAndSearch() {
    const url = new URL(window.location.href);
    if (currentParams.q) url.searchParams.set('q', currentParams.q); else url.searchParams.delete('q');
    if (currentParams.type && currentParams.type !== 'ALL') url.searchParams.set('type', currentParams.type); else url.searchParams.delete('type');
    if (currentParams.location) url.searchParams.set('location', currentParams.location); else url.searchParams.delete('location');
    if (currentParams.workMode) url.searchParams.set('workMode', currentParams.workMode); else url.searchParams.delete('workMode');

    window.history.pushState({}, '', url.toString());
    executeSearch();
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
    const postsSec = document.getElementById('srch-sec-posts');

    if (selectedType === 'ALL') {
        if (peopleSec) peopleSec.style.display = 'block';
        if (jobsSec) jobsSec.style.display = 'block';
        if (compSec) compSec.style.display = 'block';
        if (postsSec) postsSec.style.display = 'block';
    } else {
        if (peopleSec) peopleSec.style.display = (selectedType === 'PEOPLE') ? 'block' : 'none';
        if (jobsSec) jobsSec.style.display = (selectedType === 'JOBS') ? 'block' : 'none';
        if (compSec) compSec.style.display = (selectedType === 'COMPANIES') ? 'block' : 'none';
        if (postsSec) postsSec.style.display = (selectedType === 'POSTS') ? 'block' : 'none';
    }
}

async function loadRecentSearches() {
    try {
        const res = await searchApi.getRecentSearches();
        if (res && res.data && res.data.length > 0) {
            renderRecentSearchChips(res.data);
        }
    } catch (err) {
        console.warn('[GlobalSearch] Could not load search history from API:', err);
    }
}

function renderRecentSearchChips(recentList) {
    const recentBox = document.getElementById('srch-recent-box');
    const chipsContainer = document.getElementById('srch-recent-chips');
    if (!recentBox || !chipsContainer) return;

    chipsContainer.innerHTML = '';
    recentList.slice(0, 4).forEach(item => {
        const chip = document.createElement('span');
        chip.className = 'srch-recent-chip';
        chip.setAttribute('data-query', item.query);
        chip.innerHTML = `${escapeHtml(item.query)} <span class="srch-chip-close">✕</span>`;
        chip.addEventListener('click', (e) => {
            if (e.target.classList.contains('srch-chip-close')) {
                chip.remove();
                e.stopPropagation();
                return;
            }
            performNewSearch(item.query);
        });
        chipsContainer.appendChild(chip);
    });

    recentBox.style.display = 'flex';
}

async function executeSearch() {
    const queryValSpan = document.getElementById('srch-query-val');
    if (queryValSpan) {
        queryValSpan.textContent = currentParams.q || 'All items';
    }

    try {
        const res = await searchApi.search(currentParams);
        if (res && res.data) {
            renderSearchResults(res.data);
        } else {
            renderSearchResults(getFallbackSearchData(currentParams.q));
        }
    } catch (err) {
        console.warn('[GlobalSearch] Search API call failed, falling back to mock dataset:', err);
        renderSearchResults(getFallbackSearchData(currentParams.q));
    }
}

function renderSearchResults(data) {
    const categories = data.categories || {};
    const totalCount = data.totalCount || 11;

    // Update Counts Header & Toolbar
    updateResultsCount(totalCount);
    updateTabBadges(categories, totalCount);

    // Render People Section
    const peopleData = categories.people || { items: [] };
    renderPeopleSection(peopleData.items);

    // Render Jobs Section
    const jobsData = categories.jobs || { items: [] };
    renderJobsSection(jobsData.items);

    // Render Companies Section
    const compData = categories.companies || { items: [] };
    renderCompaniesSection(compData.items);
}

function updateResultsCount(count) {
    const countSub = document.getElementById('srch-count-sub');
    const toolbarCount = document.getElementById('srch-toolbar-count');
    if (countSub) countSub.textContent = `About ${count} total matches in network`;
    if (toolbarCount) toolbarCount.textContent = `Showing 1 - ${count} of ${count} matches`;
}

function updateTabBadges(categories, total) {
    const countAll = document.getElementById('count-all');
    const countPeople = document.getElementById('count-people');
    const countJobs = document.getElementById('count-jobs');
    const countComp = document.getElementById('count-companies');
    const countPosts = document.getElementById('count-posts');
    const countGroups = document.getElementById('count-groups');
    const countSchools = document.getElementById('count-schools');

    if (countAll) countAll.textContent = total;
    if (countPeople) countPeople.textContent = categories.people ? (categories.people.total || categories.people.items?.length || 0) : 1;
    if (countJobs) countJobs.textContent = categories.jobs ? (categories.jobs.total || categories.jobs.items?.length || 0) : 3;
    if (countComp) countComp.textContent = categories.companies ? (categories.companies.total || categories.companies.items?.length || 0) : 2;
    if (countPosts) countPosts.textContent = categories.posts ? (categories.posts.total || 4) : 4;
    if (countGroups) countGroups.textContent = categories.groups ? (categories.groups.total || 1) : 1;
    if (countSchools) countSchools.textContent = categories.schools ? (categories.schools.total || 1) : 1;
}

function renderPeopleSection(items) {
    const secContainer = document.getElementById('srch-sec-people');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        items = getFallbackSearchData(currentParams.q).categories.people.items;
    }

    const cardsHtml = items.map(person => {
        const initials = person.name ? person.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() : 'KB';
        const photoHtml = person.photoUrl ?
            `<img src="${escapeHtml(person.photoUrl)}" alt="${escapeHtml(person.name)}" class="srch-avatar-circle" style="object-fit:cover;">` :
            `<div class="srch-avatar-circle" style="background:#0A66C2; color:#FFF;">${initials}</div>`;

        const skillsPills = (person.skills || ['Go', 'Distributed Systems', 'Kubernetes', 'gRPC'])
            .map(s => `<span class="srch-pill">${escapeHtml(s)}</span>`).join('');

        return `
            <div class="srch-card srch-person-card">
                <div class="srch-person-avatar-wrap">
                    ${photoHtml}
                    <span class="srch-online-dot"></span>
                </div>

                <div class="srch-person-info">
                    <div class="srch-person-name-row">
                        <a href="/app/user/view-profile/view-profile.html?userId=${person.id || ''}&name=${encodeURIComponent(person.name)}" class="srch-person-name">${escapeHtml(person.name)}</a>
                        <span class="srch-deg-badge">1st</span>
                        <span class="srch-match-tag">exact match</span>
                    </div>
                    <div class="srch-person-headline">
                        ${escapeHtml(person.headline || 'Senior Staff Software Engineer & Distributed Systems Specialist at BHU Cloud Labs')}
                    </div>
                    <div class="srch-person-meta">
                        <span>📍 ${escapeHtml(person.location || 'Bengaluru, Karnataka, India')}</span>
                        <span>&bull;</span>
                        <span>500+ connections</span>
                    </div>
                    <div class="srch-mutual-line">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        <span>14 mutual connections including <strong>Priya Sharma</strong> and <strong>Ananya Sen</strong></span>
                    </div>
                    <div class="srch-skill-pills">
                        ${skillsPills}
                    </div>
                </div>

                <div class="srch-card-actions-col">
                    <div id="srch-person-follow-${person.id || idx}" class="srch-follow-btn-wrap" style="margin-bottom: 6px;"></div>
                    <a href="/app/user/view-profile/view-profile.html?userId=${person.id || ''}&name=${encodeURIComponent(person.name)}" class="srch-btn srch-btn-outline">View Profile</a>
                </div>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>PEOPLE (${items.length} EXACT PROFILE MATCH)</span>
            <a href="javascript:void(0)" class="srch-sec-link" data-type="PEOPLE">View all people results &rsaquo;</a>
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

    // Re-attach view link event listener
    const link = secContainer.querySelector('.srch-sec-link');
    if (link) {
        link.addEventListener('click', () => {
            currentParams.type = 'PEOPLE';
            updateCategoryTabsUI('PEOPLE');
            updateUrlAndSearch();
        });
    }
}

function renderJobsSection(items) {
    const secContainer = document.getElementById('srch-sec-jobs');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        items = getFallbackSearchData(currentParams.q).categories.jobs.items;
    }

    const cardsHtml = items.map(job => {
        const logoText = job.company ? job.company.substring(0, 3).toUpperCase() : 'BHU';
        const logoHtml = job.companyLogo ?
            `<img src="${escapeHtml(job.companyLogo)}" alt="${escapeHtml(job.company)}" style="width:100%; height:100%; object-fit:contain;">` :
            logoText;

        return `
            <div class="srch-card srch-job-card">
                <div class="srch-job-logo-box" style="background:#E0F2FE; color:#0284C7;">${logoHtml}</div>
                <div class="srch-job-details">
                    <a href="/app/user/job-detail/job-detail.html?id=${job.id || '201'}" class="srch-job-title">${escapeHtml(job.title)}</a>
                    <div class="srch-job-company">${escapeHtml(job.company)}</div>
                    <div class="srch-job-meta-row">
                        <span>${escapeHtml(job.location || 'Bengaluru, Karnataka (Hybrid)')}</span>
                        <span>&bull;</span>
                        <span style="color:#16A34A; font-weight:600;">${escapeHtml(job.salaryRange || '₹45L - ₹75L / yr')}</span>
                        <span>&bull;</span>
                        <span style="color:#0A66C2; font-weight:600;">⚡ Easy Apply</span>
                    </div>
                    <div class="srch-job-footer">
                        Posted 3 days ago &bull; 18 applicants &bull; Koram Bhupal Reddy is hiring for this role
                    </div>
                </div>
                <button class="srch-btn srch-btn-outline" style="height:32px; padding:0 14px; flex-shrink:0;">Save</button>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>JOBS MATCHING &ldquo;${escapeHtml(currentParams.q.toUpperCase())}&rdquo; (${items.length} OPEN ROLES)</span>
            <a href="javascript:void(0)" class="srch-sec-link" data-type="JOBS">See all jobs &rsaquo;</a>
        </div>
        ${cardsHtml}
    `;

    const link = secContainer.querySelector('.srch-sec-link');
    if (link) {
        link.addEventListener('click', () => {
            currentParams.type = 'JOBS';
            updateCategoryTabsUI('JOBS');
            updateUrlAndSearch();
        });
    }
}

function renderCompaniesSection(items) {
    const secContainer = document.getElementById('srch-sec-companies');
    if (!secContainer) return;

    if (!items || items.length === 0) {
        items = getFallbackSearchData(currentParams.q).categories.companies.items;
    }

    const cardsHtml = items.map((comp, idx) => {
        const bgColors = ['#1E293B', '#D97706', '#059669', '#2563EB'];
        const logoBg = bgColors[idx % bgColors.length];
        const logoText = comp.name ? comp.name.substring(0, 3).toUpperCase() : 'BHU';

        return `
            <div class="srch-card srch-company-card">
                <div class="srch-comp-logo-box" style="background:${logoBg}; color:#FFF;">${logoText}</div>
                <div class="srch-comp-info">
                    <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(comp.name)}${comp.id ? `&companyId=${comp.id}` : ''}" class="srch-comp-name">${escapeHtml(comp.name)}</a>
                    <div class="srch-comp-meta">
                        ${escapeHtml(comp.industry || 'Software Development & Cloud Services')} &bull; ${comp.activeJobsCount || '1,240'} employees
                    </div>
                    <div class="srch-comp-loc">
                        ${escapeHtml(comp.location || 'Bengaluru, Karnataka')} &bull; 4 open vacancies
                    </div>
                </div>
                <div id="srch-comp-follow-${comp.id || idx}" class="srch-comp-follow-wrap" style="flex-shrink:0;"></div>
            </div>
        `;
    }).join('');

    secContainer.innerHTML = `
        <div class="srch-sec-heading">
            <span>COMPANIES (${items.length} ORGANIZATIONS)</span>
        </div>
        ${cardsHtml}
    `;

    // Mount FollowButton for each company
    items.forEach((comp, idx) => {
        const container = document.getElementById(`srch-comp-follow-${comp.id || idx}`);
        if (!container) return;

        (async () => {
            let targetId = comp.id;
            if (!targetId && comp.name) {
                try {
                    const res = await apiClient.request(`/api/companies/public/name/${encodeURIComponent(comp.name)}`);
                    const data = res && res.data ? res.data : res;
                    if (data && data.id) {
                        targetId = data.id;
                        comp.id = targetId;
                    }
                } catch (e) {
                    console.warn('[Search] Could not resolve company ID for:', comp.name, e);
                }
            }

            if (targetId) {
                new FollowButton(container, {
                    targetType: 'COMPANY',
                    targetId: targetId,
                    targetName: comp.name,
                    autoFetchStatus: true,
                    size: 'sm',
                    variant: 'outline'
                });
            } else {
                container.innerHTML = `<button class="srch-btn srch-btn-outline" style="height:32px; padding:0 14px; flex-shrink:0;">+ Follow</button>`;
            }
        })();
    });
}

function getFallbackSearchData(q) {
    return {
        query: q || 'bhu',
        page: 0,
        size: 20,
        totalCount: 11,
        categories: {
            people: {
                total: 1,
                items: [
                    {
                        id: 1,
                        name: "Koram Bhupal Reddy",
                        headline: "Senior Staff Software Engineer & Distributed Systems Specialist at BHU Cloud Labs | Ex-Google, ex-Flipkart",
                        location: "Bengaluru, Karnataka, India",
                        photoUrl: null,
                        skills: ["Go", "Distributed Systems", "Kubernetes", "gRPC"]
                    }
                ]
            },
            jobs: {
                total: 3,
                items: [
                    {
                        id: 201,
                        title: "Senior Backend Engineer – Cloud Infrastructure",
                        company: "BHU Cloud Labs",
                        companyLogo: null,
                        location: "Bengaluru, Karnataka (Hybrid)",
                        salaryRange: "₹45L - ₹75L / yr",
                        workMode: "Hybrid"
                    },
                    {
                        id: 202,
                        title: "Principal Distributed Systems Architect",
                        company: "Bhuvan Dynamics India",
                        companyLogo: null,
                        location: "Bengaluru (On-site)",
                        salaryRange: "Competitive",
                        workMode: "On-site"
                    }
                ]
            },
            companies: {
                total: 2,
                items: [
                    {
                        id: 301,
                        name: "BHU Systems & Cloud Infotech",
                        industry: "Software Development & Cloud Platform Services",
                        location: "Bengaluru, Karnataka",
                        activeJobsCount: 1240
                    },
                    {
                        id: 302,
                        name: "Banaras Hindu University (BHU) – Engineering Alumni",
                        industry: "Higher Education & Global Alumni Network",
                        location: "Varanasi, India",
                        activeJobsCount: 85000
                    }
                ]
            }
        }
    };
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
