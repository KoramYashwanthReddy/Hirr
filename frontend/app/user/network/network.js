import { storage } from '../../../js/core/storage.js';
import { apiClient } from '../../../js/core/api-client.js';
import { followApi } from '../../../js/components/follow/follow-api.js';
import { FollowList } from '../../../js/components/follow/follow-list.js';
import { ProfileCard } from '../../../js/components/follow/profile-card.js';
import { networkApi } from './network.api.js';

let currentUserId = null;
let currentActiveTab = 'overview';
let activeFollowList = null;
let cachedCounts = {
    followerCount: 0,
    followingCount: 0,
    peopleCount: 0,
    companyCount: 0,
    discoverCount: 0
};

export function extractCandidateId(item) {
    if (!item) return null;
    if (typeof item.userId === 'number' && item.userId > 0) return item.userId;
    if (typeof item.targetId === 'number' && item.targetId > 0) return item.targetId;
    if (typeof item.id === 'number' && item.id > 0) return item.id;
    const numUser = Number(item.userId);
    if (Number.isFinite(numUser) && numUser > 0) return numUser;
    const numTarget = Number(item.targetId);
    if (Number.isFinite(numTarget) && numTarget > 0) return numTarget;
    const numId = Number(item.id);
    if (Number.isFinite(numId) && numId > 0) return numId;
    return null;
}

export function extractCompanyId(comp) {
    if (!comp) return null;
    if (typeof comp.companyId === 'number' && comp.companyId > 0) return comp.companyId;
    if (typeof comp.targetId === 'number' && comp.targetId > 0) return comp.targetId;
    if (typeof comp.id === 'number' && comp.id > 0) return comp.id;
    const numComp = Number(comp.companyId);
    if (Number.isFinite(numComp) && numComp > 0) return numComp;
    const numTarget = Number(comp.targetId);
    if (Number.isFinite(numTarget) && numTarget > 0) return numTarget;
    const numId = Number(comp.id);
    if (Number.isFinite(numId) && numId > 0) return numId;
    return null;
}

export async function resolveCurrentUserId() {
    let user = storage.getUser() || {};
    if (user.id || user.userId) {
        currentUserId = Number(user.id || user.userId);
        return currentUserId;
    }

    const token = storage.getToken();
    if (token) {
        try {
            const parts = token.split('.');
            if (parts.length >= 2) {
                const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
                if (payload.userId || payload.id) {
                    currentUserId = Number(payload.userId || payload.id);
                    return currentUserId;
                }
            }
        } catch {}

        try {
            const meRes = await apiClient.request('/api/auth/me', { method: 'GET' });
            if (meRes && meRes.data && (meRes.data.id || meRes.data.userId)) {
                storage.setUser(meRes.data);
                currentUserId = Number(meRes.data.id || meRes.data.userId);
                return currentUserId;
            }
        } catch (e) {
            console.warn('[Network] /api/auth/me fallback error:', e);
        }
    }
    return null;
}

export async function initNetworkPage() {
    try {
        const topbarMod = await import('../layout/topbar/topbar.js').catch(() => null);
        if (topbarMod && typeof topbarMod.initTopbar === 'function') {
            topbarMod.initTopbar();
        }
        const footerMod = await import('../layout/footer/footer.js').catch(() => null);
        if (footerMod && typeof footerMod.initFooter === 'function') {
            footerMod.initFooter();
        }
    } catch (err) {
        // Layout init non-critical
    }

    await resolveCurrentUserId();

    const token = storage.getToken();
    if (!token && !currentUserId) {
        window.location.replace('/auth/login/');
        return;
    }

    setupEventListeners();
    setupFollowEvents();
    await loadNetworkCounts();
    await loadTabContent(currentActiveTab);
}

/**
 * Load authoritative network statistics from backend
 */
export async function loadNetworkCounts() {
    try {
        const counts = await networkApi.getCounts(currentUserId);
        if (counts && counts.userId && !currentUserId) {
            currentUserId = Number(counts.userId);
        }
        cachedCounts.followerCount = Number(counts.followerCount || 0);
        cachedCounts.followingCount = Number(counts.followingCount || 0);

        if (typeof counts.companyFollowingCount === 'number' && typeof counts.peopleFollowingCount === 'number') {
            cachedCounts.companyCount = Number(counts.companyFollowingCount || 0);
            cachedCounts.peopleCount = Number(counts.peopleFollowingCount || 0);
        } else {
            const companies = await networkApi.getFollowing('COMPANY');
            cachedCounts.companyCount = Array.isArray(companies) ? companies.length : 0;
            cachedCounts.peopleCount = Math.max(0, cachedCounts.followingCount - cachedCounts.companyCount);
        }

        try {
            const recs = await networkApi.getPersonalizedPeople({ size: 1 });
            if (recs && typeof recs.totalElements === 'number' && recs.totalElements > 0) {
                cachedCounts.discoverCount = recs.totalElements;
            }
        } catch {}

        updateSummaryMetricsUI();
    } catch (err) {
        console.warn('[Network] Failed to load counts:', err);
    }
}

/**
 * Update UI counts in sidebar, summary tiles, and tab badges
 */
export function updateSummaryMetricsUI() {
    // 1. Sidebar counts
    const elFollowing = document.getElementById('net-count-following');
    const elFollowers = document.getElementById('net-count-followers');
    const elPeopleFollowed = document.getElementById('net-count-people-followed');
    const elCompanies = document.getElementById('net-count-companies');

    if (elFollowing) elFollowing.textContent = cachedCounts.followingCount;
    if (elFollowers) elFollowers.textContent = cachedCounts.followerCount;
    if (elCompanies) elCompanies.textContent = cachedCounts.companyCount;

    // Discover People count in sidebar: show discoverable candidates (or available recommendations)
    if (elPeopleFollowed) {
        elPeopleFollowed.textContent = cachedCounts.peopleCount;
    }

    // 2. Summary statistic numbers
    const statFollowers = document.getElementById('stat-followers-num');
    const statFollowing = document.getElementById('stat-following-num');
    const statPeople = document.getElementById('stat-people-num');
    const statCompanies = document.getElementById('stat-companies-num');

    if (statFollowers) statFollowers.textContent = cachedCounts.followerCount.toLocaleString();
    if (statFollowing) statFollowing.textContent = cachedCounts.followingCount.toLocaleString();
    if (statPeople) statPeople.textContent = cachedCounts.peopleCount.toLocaleString();
    if (statCompanies) statCompanies.textContent = cachedCounts.companyCount.toLocaleString();

    // 3. Tab badges
    const badgeFollowing = document.getElementById('badge-tab-following');
    const badgeFollowers = document.getElementById('badge-tab-followers');
    const badgeCompanies = document.getElementById('badge-tab-companies');
    const badgePeople = document.getElementById('badge-tab-people');

    if (badgeFollowing) badgeFollowing.textContent = cachedCounts.followingCount;
    if (badgeFollowers) badgeFollowers.textContent = cachedCounts.followerCount;
    if (badgeCompanies) badgeCompanies.textContent = cachedCounts.companyCount;
    if (badgePeople) {
        badgePeople.textContent = cachedCounts.discoverCount > 0 ? cachedCounts.discoverCount : '';
        badgePeople.style.display = cachedCounts.discoverCount > 0 ? 'inline-block' : 'none';
    }
}

/**
 * Subscribe to canonical followApi events to keep counts in real-time sync
 */
function setupFollowEvents() {
    followApi.on('follow-changed', async (data) => {
        if (data) {
            if (data.isFollowing) {
                cachedCounts.followingCount++;
                if (data.targetType === 'COMPANY') {
                    cachedCounts.companyCount++;
                } else {
                    cachedCounts.peopleCount++;
                }
            } else {
                cachedCounts.followingCount = Math.max(0, cachedCounts.followingCount - 1);
                if (data.targetType === 'COMPANY') {
                    cachedCounts.companyCount = Math.max(0, cachedCounts.companyCount - 1);
                } else {
                    cachedCounts.peopleCount = Math.max(0, cachedCounts.peopleCount - 1);
                }
            }
            updateSummaryMetricsUI();
        }
        await loadNetworkCounts();
    });
}

function setupEventListeners() {
    // Tab switching buttons
    document.querySelectorAll('.net-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const tab = btn.getAttribute('data-tab');
            switchTab(tab);
        });
    });

    // Sidebar navigation items
    document.querySelectorAll('.net-sidebar-item[data-tab]').forEach(item => {
        const handler = () => {
            const tab = item.getAttribute('data-tab');
            switchTab(tab);
        };
        item.addEventListener('click', handler);
        item.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                handler();
            }
        });
    });

    // Summary statistics boxes click to switch tab
    document.querySelectorAll('.net-stat-box[data-action-tab]').forEach(box => {
        const handler = () => {
            const tab = box.getAttribute('data-action-tab');
            switchTab(tab);
        };
        box.addEventListener('click', handler);
        box.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                handler();
            }
        });
    });
}

/**
 * Switch active category tab
 */
export async function switchTab(tabName) {
    if (!tabName) return;
    currentActiveTab = tabName;

    // Update active tab buttons and aria-selected
    document.querySelectorAll('.net-tab-btn').forEach(b => {
        const isActive = b.getAttribute('data-tab') === tabName;
        b.classList.toggle('active', isActive);
        b.setAttribute('aria-selected', isActive ? 'true' : 'false');
    });

    // Update active sidebar items
    document.querySelectorAll('.net-sidebar-item[data-tab]').forEach(item => {
        const isActive = item.getAttribute('data-tab') === tabName;
        item.classList.toggle('active', isActive);
    });

    await loadTabContent(tabName);
}

// Make accessible on window for inline handlers / test suites
if (typeof window !== 'undefined') {
    window.switchTab = switchTab;
}

/**
 * Load and render content for the active tab
 */
export async function loadTabContent(tabName) {
    const contentArea = document.getElementById('net-content-area');
    const recSection = document.getElementById('net-rec-shell-section');
    if (!contentArea) return;

    // Clean up any existing FollowList instance
    if (activeFollowList) {
        try {
            activeFollowList.destroy();
        } catch {}
        activeFollowList = null;
    }

    if (tabName === 'overview') {
        if (recSection) recSection.style.display = 'block';
        await renderOverview(contentArea);
    } else if (tabName === 'following') {
        if (recSection) recSection.style.display = 'none';
        renderFollowing(contentArea);
    } else if (tabName === 'followers') {
        if (recSection) recSection.style.display = 'none';
        renderFollowers(contentArea);
    } else if (tabName === 'people') {
        if (recSection) recSection.style.display = 'none';
        await renderPeopleDiscovery(contentArea);
    } else if (tabName === 'companies') {
        if (recSection) recSection.style.display = 'none';
        await renderCompanies(contentArea);
    }
}

/**
 * Render Overview tab: shows latest followed connections & live candidate discovery recommendations
 */
async function renderOverview(container) {
    container.innerHTML = `
        <div style="padding: 30px; text-align: center; color: #64748B;">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" class="spin-icon" style="margin-bottom: 8px;"><path d="M21 12a9 9 0 1 1-6.219-8.56"/></svg>
            <p style="font-size: 13.5px; margin: 0;">Loading your network catch-up...</p>
        </div>
    `;

    try {
        const following = await networkApi.getFollowing();

        if (!following || following.length === 0) {
            container.innerHTML = `
                <div class="net-empty-state">
                    <div class="net-empty-icon" aria-hidden="true">
                        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                    </div>
                    <h3 class="net-empty-title">Your professional network starts here</h3>
                    <p class="net-empty-desc">Connect with recruiters, candidates, and industry leaders on HirrApp. Profiles and companies you follow will appear in your network feed.</p>
                    <button type="button" class="net-empty-action" onclick="window.switchTab('people')">Discover People to Follow</button>
                </div>
            `;
        } else {
            container.innerHTML = `
                <div class="net-overview-section-header" style="padding: 16px 24px 0;">
                    <h3 style="font-size: 15px; font-weight: 700; color: #1E293B; margin: 0;">Recent Connections &amp; Following (${following.length})</h3>
                </div>
                <div class="hirr-follow-list-grid hirr-follow-list-grid--card" style="padding: 16px 24px 24px;" id="net-overview-grid">
                </div>
            `;
            const gridEl = container.querySelector('#net-overview-grid');
            const previewItems = following.slice(0, 6);
            for (const item of previewItems) {
                const cardWrap = document.createElement('div');
                cardWrap.className = 'hirr-follow-list-item-wrapper';
                gridEl.appendChild(cardWrap);
                new ProfileCard(cardWrap, item, {
                    layout: 'card',
                    onFollowChange: async () => {
                        await loadNetworkCounts();
                    }
                });
            }
        }

        // Render live discovery candidates in bottom card
        await renderOverviewRecommendations();

    } catch (err) {
        console.warn('[Network] Error rendering overview:', err);
        container.innerHTML = `
            <div class="net-empty-state">
                <p class="net-empty-desc">Failed to load network feed. Please refresh the page.</p>
            </div>
        `;
    }
}

/**
 * Render Live Recommendations inside the recommendations section (Module 12)
 */
async function renderOverviewRecommendations() {
    const discoveryContainer = document.getElementById('net-overview-discovery-container');
    if (!discoveryContainer) return;

    discoveryContainer.innerHTML = `
        <div style="padding: 24px; text-align: center; color: #64748B;">
            <p style="font-size: 13px; margin: 0;">Finding relevant professionals for you...</p>
        </div>
    `;

    try {
        let res = await networkApi.getPersonalizedPeople({ size: 4 });
        let candidates = res.content || [];
        if (candidates.length === 0) {
            const fallbackRes = await networkApi.getRecommendedPeople({ size: 4 });
            candidates = fallbackRes.content || [];
        }
        if (candidates.length === 0) {
            const fallbackData = await networkApi.searchPeople('', 0, 4);
            candidates = fallbackData.content || [];
        }

        // Exclude current authenticated user just in case
        const eligible = candidates.filter(c => {
            const cId = extractCandidateId(c);
            return cId > 0 && (!currentUserId || cId !== Number(currentUserId));
        });

        // Update discoverable candidates count and UI badges
        if (typeof res.totalElements === 'number' && res.totalElements > 0) {
            cachedCounts.discoverCount = res.totalElements;
        } else if (eligible.length > 0) {
            cachedCounts.discoverCount = eligible.length;
        }
        updateSummaryMetricsUI();

        if (eligible.length === 0) {
            discoveryContainer.innerHTML = `
                <div class="net-rec-placeholder-box">
                    <p class="net-rec-placeholder-text">You are connected with all top featured profiles in your current industry.</p>
                    <p class="net-rec-placeholder-sub">Explore more candidates or search specifically in the Discover People tab.</p>
                </div>
            `;
            return;
        }

        discoveryContainer.innerHTML = `
            <div class="hirr-follow-list-grid hirr-follow-list-grid--card" style="padding: 12px 0 6px;" id="net-rec-grid"></div>
        `;
        const recGrid = discoveryContainer.querySelector('#net-rec-grid');
        for (const item of eligible) {
            const candidateId = extractCandidateId(item);
            const normalizedItem = {
                ...item,
                id: candidateId,
                targetId: candidateId,
                userId: candidateId,
                name: item.name || item.fullName || 'Professional',
                targetType: 'USER',
                isFollowing: Boolean(item.isFollowing)
            };
            const cardWrap = document.createElement('div');
            cardWrap.className = 'hirr-follow-list-item-wrapper';
            recGrid.appendChild(cardWrap);
            new ProfileCard(cardWrap, normalizedItem, {
                layout: 'card',
                onFollowChange: async () => {
                    await loadNetworkCounts();
                }
            });
        }
    } catch (err) {
        console.warn('[Network] Recommendations error:', err);
        discoveryContainer.innerHTML = `
            <div class="net-rec-placeholder-box">
                <p class="net-rec-placeholder-text">Unable to load recommendations at this time.</p>
            </div>
        `;
    }
}

/**
 * Render Following tab using reusable FollowList with server-side pagination & search
 */
function renderFollowing(container) {
    if (!currentUserId) {
        container.innerHTML = `<div class="net-empty-state"><p class="net-empty-desc">Please log in to view who you follow.</p></div>`;
        return;
    }

    container.innerHTML = '';
    activeFollowList = new FollowList(container, {
        type: 'following',
        targetType: 'USER',
        targetId: currentUserId,
        pageSize: 12,
        cardLayout: 'card',
        enableSearch: true,
        emptyTitle: 'You aren\'t following anyone yet',
        emptyMessage: 'Follow colleagues, recruiters, and companies to receive updates and explore opportunities.',
        onItemFollowChange: async () => {
            await loadNetworkCounts();
        }
    });
}

/**
 * Render Followers tab using reusable FollowList with server-side pagination & search
 */
function renderFollowers(container) {
    if (!currentUserId) {
        container.innerHTML = `<div class="net-empty-state"><p class="net-empty-desc">Please log in to view your followers.</p></div>`;
        return;
    }

    container.innerHTML = '';
    activeFollowList = new FollowList(container, {
        type: 'followers',
        targetType: 'USER',
        targetId: currentUserId,
        pageSize: 12,
        cardLayout: 'card',
        enableSearch: true,
        emptyTitle: 'No followers yet',
        emptyMessage: 'Complete your profile and share your milestones to grow your reach in the HirrApp community.',
        onItemFollowChange: async () => {
            await loadNetworkCounts();
        }
    });
}

/**
 * Render Discover People tab using searchPeople API with search bar and profile cards
 */
async function renderPeopleDiscovery(container) {
    container.innerHTML = `
        <div class="hirr-follow-list-root">
            <div class="hirr-follow-list-search-wrap">
                <div class="hirr-follow-search-input-box">
                    <svg class="hirr-follow-search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                        <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
                    </svg>
                    <input type="text" class="hirr-follow-search-input" id="net-people-search-input"
                           placeholder="Discover candidates and professionals by name, skill, or title..." 
                           aria-label="Discover People" 
                           maxlength="100" />
                    <button type="button" class="hirr-follow-search-clear" id="net-people-search-clear" aria-label="Clear search" style="display:none;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
                        </svg>
                    </button>
                </div>
            </div>

            <div class="hirr-follow-list-grid hirr-follow-list-grid--card" id="net-people-grid" role="region" aria-label="People discovery list">
                <div style="padding: 40px; text-align: center; color: #64748B; grid-column: 1 / -1;">
                    <p style="font-size: 13.5px; margin: 0;">Discovering eligible professionals...</p>
                </div>
            </div>
        </div>
    `;

    const searchInput = container.querySelector('#net-people-search-input');
    const clearBtn = container.querySelector('#net-people-search-clear');
    const gridEl = container.querySelector('#net-people-grid');

    let debounceTimer = null;

    const performSearch = async (query = '') => {
        gridEl.innerHTML = `
            <div style="padding: 40px; text-align: center; color: #64748B; grid-column: 1 / -1;">
                <p style="font-size: 13.5px; margin: 0;">Searching professionals...</p>
            </div>
        `;

        try {
            let candidates = [];
            let totalCount = 0;
            if (!query) {
                const recRes = await networkApi.getPersonalizedPeople({ size: 24 });
                candidates = recRes.content || [];
                totalCount = recRes.totalElements || candidates.length;
                if (candidates.length === 0) {
                    const fallbackRes = await networkApi.getRecommendedPeople({ size: 24 });
                    candidates = fallbackRes.content || [];
                    totalCount = fallbackRes.totalElements || candidates.length;
                }
                if (candidates.length === 0) {
                    const fallbackData = await networkApi.searchPeople('', 0, 24);
                    candidates = fallbackData.content || [];
                    totalCount = fallbackData.totalElements || candidates.length;
                }
            } else {
                const recRes = await networkApi.getPersonalizedPeople({ query, size: 24 });
                candidates = recRes.content || [];
                totalCount = recRes.totalElements || candidates.length;
                if (candidates.length === 0) {
                    const fallbackRes = await networkApi.getRecommendedPeople({ q: query, size: 24 });
                    candidates = fallbackRes.content || [];
                    totalCount = fallbackRes.totalElements || candidates.length;
                }
                if (candidates.length === 0) {
                    const pageData = await networkApi.searchPeople(query, 0, 24);
                    candidates = pageData.content || [];
                    totalCount = pageData.totalElements || candidates.length;
                }
            }
            // Exclude self
            candidates = candidates.filter(c => {
                const cId = extractCandidateId(c);
                return cId > 0 && (!currentUserId || cId !== Number(currentUserId));
            });

            if (!query && candidates.length > 0) {
                cachedCounts.discoverCount = totalCount > 0 ? totalCount : candidates.length;
                updateSummaryMetricsUI();
            }

            if (candidates.length === 0) {
                gridEl.innerHTML = `
                    <div class="hirr-empty-state" style="grid-column: 1 / -1;">
                        <div class="hirr-empty-icon" aria-hidden="true">
                            <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                                <circle cx="12" cy="12" r="10"/><path d="M8 12h8"/><path d="M12 8v8"/>
                            </svg>
                        </div>
                        <h3 class="hirr-empty-title">No professionals found</h3>
                        <p class="hirr-empty-desc">${query ? `No profiles matched your search "${escapeHtml(query)}". Try another search term or clear the filter.` : 'No profiles currently available for discovery. Check back soon as more professionals join!'}</p>
                    </div>
                `;
                return;
            }

            gridEl.innerHTML = '';
            for (const item of candidates) {
                const candidateId = extractCandidateId(item);
                const normalizedItem = {
                    ...item,
                    id: candidateId,
                    targetId: candidateId,
                    userId: candidateId,
                    name: item.name || item.fullName || 'Professional',
                    targetType: 'USER',
                    isFollowing: Boolean(item.isFollowing)
                };
                const cardWrap = document.createElement('div');
                cardWrap.className = 'hirr-follow-list-item-wrapper';
                gridEl.appendChild(cardWrap);
                new ProfileCard(cardWrap, normalizedItem, {
                    layout: 'card',
                    onFollowChange: async () => {
                        await loadNetworkCounts();
                    }
                });
            }
        } catch (err) {
            console.warn('[Network] Search people error:', err);
            gridEl.innerHTML = `
                <div class="hirr-error-state" style="grid-column: 1 / -1;">
                    <h3 class="hirr-error-title">Unable to Load Candidates</h3>
                    <p class="hirr-error-desc">An error occurred while communicating with the search service.</p>
                </div>
            `;
        }
    };

    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            const query = e.target.value;
            if (clearBtn) clearBtn.style.display = query ? 'inline-flex' : 'none';
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                performSearch(query.trim());
            }, 300);
        });
    }

    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) {
                searchInput.value = '';
                searchInput.focus();
            }
            clearBtn.style.display = 'none';
            performSearch('');
        });
    }

    // Initial search
    await performSearch('');
}

/**
 * Render Companies tab: shows followed companies & discoverable companies
 */
async function renderCompanies(container) {
    container.innerHTML = `
        <div class="hirr-follow-list-root">
            <div class="hirr-follow-list-search-wrap">
                <div class="hirr-follow-search-input-box">
                    <svg class="hirr-follow-search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                        <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
                    </svg>
                    <input type="text" class="hirr-follow-search-input" id="net-company-search-input"
                           placeholder="Search companies by name or industry..." 
                           aria-label="Search Companies" 
                           maxlength="100" />
                    <button type="button" class="hirr-follow-search-clear" id="net-company-search-clear" aria-label="Clear search" style="display:none;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
                        </svg>
                    </button>
                </div>
            </div>

            <div class="hirr-follow-list-grid hirr-follow-list-grid--card" id="net-companies-grid" role="region" aria-label="Company directory">
                <div style="padding: 40px; text-align: center; color: #64748B; grid-column: 1 / -1;">
                    <p style="font-size: 13.5px; margin: 0;">Loading companies...</p>
                </div>
            </div>
        </div>
    `;

    const searchInput = container.querySelector('#net-company-search-input');
    const clearBtn = container.querySelector('#net-company-search-clear');
    const gridEl = container.querySelector('#net-companies-grid');

    let debounceTimer = null;

    const performCompanySearch = async (query = '') => {
        gridEl.innerHTML = `
            <div style="padding: 40px; text-align: center; color: #64748B; grid-column: 1 / -1;">
                <p style="font-size: 13.5px; margin: 0;">Searching companies...</p>
            </div>
        `;

        try {
            let companies = [];
            if (!query) {
                const recRes = await networkApi.getPersonalizedCompanies({ size: 24 });
                companies = recRes.content || [];
                if (companies.length === 0) {
                    const fallbackRes = await networkApi.getRecommendedCompanies({ size: 24 });
                    companies = fallbackRes.content || [];
                }
                if (companies.length === 0) {
                    companies = await networkApi.discoverCompanies('');
                }
            } else {
                companies = await networkApi.discoverCompanies(query);
            }

            if (!companies || companies.length === 0) {
                gridEl.innerHTML = `
                    <div class="hirr-empty-state" style="grid-column: 1 / -1;">
                        <div class="hirr-empty-icon" aria-hidden="true">
                            <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                                <rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/>
                            </svg>
                        </div>
                        <h3 class="hirr-empty-title">No companies found</h3>
                        <p class="hirr-empty-desc">No organizations matched your search "${escapeHtml(query)}". Try another name or keyword.</p>
                    </div>
                `;
                return;
            }

            gridEl.innerHTML = '';
            for (const comp of companies) {
                const compId = extractCompanyId(comp);
                const cardWrap = document.createElement('div');
                cardWrap.className = 'hirr-follow-list-item-wrapper';
                gridEl.appendChild(cardWrap);
                const normalizedComp = {
                    ...comp,
                    id: compId,
                    targetId: compId,
                    name: comp.name,
                    headline: comp.explanation || comp.description || comp.industry || 'Company',
                    location: comp.location || 'Global',
                    avatarUrl: comp.logoUrl || null,
                    targetType: 'COMPANY',
                    profileType: 'COMPANY',
                    isFollowing: comp.isFollowing || false,
                    recommendationReason: comp.explanation,
                    matchHighlights: comp.matchHighlights,
                    score: comp.matchScore,
                    openRolesCount: comp.openRolesCount
                };
                new ProfileCard(cardWrap, normalizedComp, {
                    layout: 'card',
                    onFollowChange: async () => {
                        await loadNetworkCounts();
                    }
                });
            }
        } catch (err) {
            console.warn('[Network] Discover companies error:', err);
            gridEl.innerHTML = `
                <div class="hirr-error-state" style="grid-column: 1 / -1;">
                    <h3 class="hirr-error-title">Unable to Load Companies</h3>
                    <p class="hirr-error-desc">Failed to connect to the organization directory service.</p>
                </div>
            `;
        }
    };

    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            const query = e.target.value;
            if (clearBtn) clearBtn.style.display = query ? 'inline-flex' : 'none';
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                performCompanySearch(query.trim());
            }, 300);
        });
    }

    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) {
                searchInput.value = '';
                searchInput.focus();
            }
            clearBtn.style.display = 'none';
            performCompanySearch('');
        });
    }

    await performCompanySearch('');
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

if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initNetworkPage);
    } else {
        initNetworkPage();
    }
}
