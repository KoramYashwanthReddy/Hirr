import { topbarApi } from './topbar.api.js';
import { storage } from '/js/core/storage.js';
import { authApi } from '../../api.js';
import { themeManager } from '/js/core/theme-manager.js';
import { initInAppSupportChannel } from '/app/common/inapp-support-channel.js';

export function initTopbar() {
    themeManager.init();
    renderTopbar();
    populateUserInfo();
    loadTopbarBadges();
    setupEventListeners();
    try {
        initInAppSupportChannel();
    } catch (_) {}
}


function renderTopbar() {
    const container = document.getElementById('user-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.usr-topbar-left')) {
        return;
    }

    const currentPath = window.location.pathname;

    container.innerHTML = `
        <header class="usr-topbar" id="usr-topbar-component">
            <div class="usr-topbar-inner">
                <div class="usr-topbar-left">
                <a href="/app/user/dashboard/dashboard.html" class="usr-topbar-brand" title="HirrApp Candidate Portal">
                    <img src="/assets/logo-light.svg" alt="Hirr Logo" class="usr-topbar-logo-full logo-light-mode">
                    <img src="/assets/logo-dark.svg" alt="Hirr Logo" class="usr-topbar-logo-full logo-dark-mode">
                </a>

                <div class="usr-search-container">
                    <div class="usr-search-wrapper">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" class="usr-search-icon"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        <input type="text" class="usr-search-input" id="usr-global-search" placeholder="Search by title, skill, or company" autocomplete="off">
                        <kbd class="usr-search-kbd">⌘K</kbd>
                    </div>
                </div>
            </div>

            <nav class="usr-topbar-nav">
                <a href="/app/user/dashboard/dashboard.html" class="usr-topbar-nav-item ${currentPath.includes('/dashboard/') ? 'active' : ''}">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
                    <span>Home</span>
                </a>

                <a href="/app/user/network/network.html" class="usr-topbar-nav-item ${currentPath.includes('/network/') ? 'active' : ''}">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 1 0 7.75"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                    <span>My Network</span>
                </a>

                <a href="/app/user/jobs/jobs.html" class="usr-topbar-nav-item ${currentPath.includes('/jobs/') ? 'active' : ''}">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    <span>Jobs</span>
                </a>

                <a href="/app/user/calendar/calendar.html" class="usr-topbar-nav-item ${currentPath.includes('/calendar/') ? 'active' : ''}" title="Interview Calendar">
                    <div style="position:relative; display:inline-flex; align-items:center; justify-content:center;">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        <span class="usr-nav-count-badge" id="topbar-cal-badge" style="display:none;"></span>
                    </div>
                    <span>Calendar</span>
                </a>

                <a href="/app/user/interviews/interviews.html" class="usr-topbar-nav-item ${currentPath.includes('/interviews/') ? 'active' : ''}">
                    <div style="position:relative; display:inline-flex; align-items:center; justify-content:center;">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                        <span class="usr-nav-count-badge" id="topbar-msg-badge" style="display:none;"></span>
                    </div>
                    <span>Messaging</span>
                </a>

                <a href="/app/user/notifications/notifications.html" class="usr-topbar-nav-item ${currentPath.includes('/notifications/') ? 'active' : ''}">
                    <div style="position:relative; display:inline-flex; align-items:center; justify-content:center;">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                        <span class="usr-nav-count-badge" id="topbar-notif-badge" style="display:none;"></span>
                    </div>
                    <span>Notifications</span>
                </a>

                <a href="/app/user/help/help.html" class="usr-topbar-nav-item ${currentPath.includes('/help/') ? 'active' : ''}" title="In-App Customer Support">
                    <div style="position:relative; display:inline-flex; align-items:center; justify-content:center;">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                    </div>
                    <span>Support</span>
                </a>

                <div class="usr-topbar-divider"></div>

                <div class="usr-profile-wrapper" style="position:relative; height:100%; display:flex; align-items:center;">
                    <button class="usr-profile-trigger" id="usr-profile-trigger" aria-haspopup="true">
                        <div class="usr-topbar-avatar" id="topbar-user-avatar">YR</div>
                        <span class="usr-profile-name-text">Me <svg width="10" height="6" viewBox="0 0 10 6" fill="none" stroke="currentColor" stroke-width="1.8" style="margin-left:2px; vertical-align:middle;"><path d="M1 1l4 4 4-4"/></svg></span>
                    </button>

                    <div class="usr-profile-dropdown" id="usr-profile-dropdown" style="display:none;">
                        <div class="usr-dropdown-header">
                            <div style="display:flex; gap:10px; align-items:center; min-width:0;">
                                <div class="usr-dropdown-avatar" id="dropdown-user-avatar">YR</div>
                                <div class="usr-dropdown-info">
                                    <div class="usr-dropdown-name" id="dropdown-full-name">Yashwanth R.</div>
                                    <div class="usr-dropdown-email" id="dropdown-email">yashwanth@example.com</div>
                                </div>
                            </div>
                            <a href="/app/user/profile/profile.html" class="usr-dropdown-view-btn">View Profile</a>
                        </div>

                        <!-- Upgrade Section -->
                        <div class="usr-dropdown-upgrade-box">
                            <a href="/app/user/upgrade/upgrade.html" class="usr-dropdown-upgrade-btn">
                                <span>Upgrade</span>
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>
                            </a>
                        </div>

                        <div class="usr-dropdown-section-title">Account</div>
                        <ul class="usr-dropdown-menu">
                            <li class="usr-dropdown-item"><a href="/app/user/settings/settings.html">Settings & Privacy</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/subscription/index.html">Subscription Management</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/billing/index.html">Billing History & Invoices</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/help/help.html">Help & Support</a></li>
                        </ul>

                        <div class="usr-dropdown-section-title">Manage</div>
                        <ul class="usr-dropdown-menu">
                            <li class="usr-dropdown-item"><a href="/app/user/credits-wallet/credits-wallet.html">Hirr Credits Wallet</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/redemption-center/redemption-center.html">Credit Redemption Center</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/applications/applications.html">My Applications</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/referral-center/referral-center.html">Candidate Referral Center</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/referral-lifecycle/referral-lifecycle.html">Referrals & Rewards</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/referral-consent-evidence/referral-consent-evidence.html">Consent & Verification</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/salary-comparison/salary-comparison.html">Salary & Offer Comparison</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/jobs/jobs.html">Saved Jobs</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/calendar/calendar.html">Interview Calendar</a></li>
                        </ul>

                        <div style="border-top:1px solid #E2E8F0; margin-top:6px; padding-top:4px;">
                            <ul class="usr-dropdown-menu">
                                <li class="usr-dropdown-item">
                                    <button id="btn-usr-logout" style="color:#DC2626; font-weight:600;">Sign Out</button>
                                </li>
                            </ul>
                        </div>
                    </div>
                </div>
            </nav>
        </div>
        </header>
    `;
}

function extractCleanPhotoUrl(raw) {
    if (!raw) return '';
    let s = String(raw).trim();
    const match = s.match(/url\(['"]?(.*?)['"]?\)/i);
    if (match && match[1]) s = match[1].trim();
    if (s.includes(' ')) s = s.split(/\s+/)[0].trim();
    return s;
}

async function populateUserInfo() {
    let user = storage.getUser();
    if (!user) {
        user = await topbarApi.getUserDetails();
    }
    const name = user ? (user.fullName || user.username || user.email) : '';
    const email = user ? user.email : '';
    const initials = name ? name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() : '';
    const photoUrl = user?.profilePhotoUrl || user?.photoUrl || null;

    // Topbar mini avatar
    const avatarEl = document.getElementById('topbar-user-avatar');
    if (avatarEl) {
        const cleanUrl = extractCleanPhotoUrl(photoUrl);
        if (cleanUrl) {
            avatarEl.innerHTML = '';
            avatarEl.style.background = 'transparent';
            avatarEl.style.overflow = 'hidden';
            avatarEl.style.padding = '0';
            const img = document.createElement('img');
            img.src = cleanUrl;
            img.alt = name;
            img.style.cssText = 'width:100%; height:100%; object-fit:cover; border-radius:50%;';
            img.onerror = () => { avatarEl.textContent = initials; avatarEl.style.background = '#0A66C2'; };
            avatarEl.appendChild(img);
        } else {
            avatarEl.textContent = initials;
        }
    }

    // Dropdown header avatar
    const dropdownAvatarEl = document.getElementById('dropdown-user-avatar');
    if (dropdownAvatarEl) {
        const cleanUrl = extractCleanPhotoUrl(photoUrl);
        if (cleanUrl) {
            dropdownAvatarEl.innerHTML = '';
            dropdownAvatarEl.style.background = 'transparent';
            dropdownAvatarEl.style.overflow = 'hidden';
            dropdownAvatarEl.style.padding = '0';
            const img2 = document.createElement('img');
            img2.src = cleanUrl;
            img2.alt = name;
            img2.style.cssText = 'width:100%; height:100%; object-fit:cover; border-radius:50%;';
            img2.onerror = () => { dropdownAvatarEl.textContent = initials; dropdownAvatarEl.style.background = '#0A66C2'; };
            dropdownAvatarEl.appendChild(img2);
        } else {
            dropdownAvatarEl.textContent = initials;
        }
    }

    const fullNameEl = document.getElementById('dropdown-full-name');
    if (fullNameEl) fullNameEl.textContent = name;

    const emailEl = document.getElementById('dropdown-email');
    if (emailEl) emailEl.textContent = email;
}

async function loadTopbarBadges() {
    const notifBadge = document.getElementById('topbar-notif-badge') || document.querySelector('.usr-topbar-nav-item[href*="notifications"] .usr-nav-count-badge');
    const msgBadge = document.getElementById('topbar-msg-badge') || document.querySelector('.usr-topbar-nav-item[href*="interviews"] .usr-nav-count-badge');
    const calBadge = document.getElementById('topbar-cal-badge') || document.querySelector('.usr-topbar-nav-item[href*="calendar"] .usr-nav-count-badge');

    try {
        const unreadNotifCount = await topbarApi.getUnreadNotificationCount();
        if (notifBadge) {
            if (unreadNotifCount > 0) {
                notifBadge.textContent = unreadNotifCount > 99 ? '99+' : unreadNotifCount;
                notifBadge.style.display = 'inline-flex';
            } else {
                notifBadge.style.display = 'none';
            }
        }
    } catch {
        if (notifBadge) notifBadge.style.display = 'none';
    }

    try {
        const calCount = await topbarApi.getUpcomingInterviewsCount();
        if (calBadge) {
            if (calCount > 0) {
                calBadge.textContent = calCount > 99 ? '99+' : calCount;
                calBadge.style.display = 'inline-flex';
            } else {
                calBadge.style.display = 'none';
            }
        }
    } catch {
        if (calBadge) calBadge.style.display = 'none';
    }

    try {
        const unreadMsgCount = await topbarApi.getMessagingCount();
        if (msgBadge) {
            if (unreadMsgCount > 0) {
                msgBadge.textContent = unreadMsgCount > 99 ? '99+' : unreadMsgCount;
                msgBadge.style.display = 'inline-flex';
            } else {
                msgBadge.style.display = 'none';
            }
        }
    } catch {
        if (msgBadge) msgBadge.style.display = 'none';
    }
}

function setupEventListeners() {
    const searchInput = document.getElementById('usr-global-search');
    if (searchInput) {
        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                searchInput.focus();
            }
        });

        initGlobalSearchAutocomplete(searchInput);
    }

    const profileTrigger = document.getElementById('usr-profile-trigger');
    const profileDropdown = document.getElementById('usr-profile-dropdown');

    if (profileTrigger && profileDropdown) {
        profileTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = profileDropdown.style.display === 'block';
            profileDropdown.style.display = isOpen ? 'none' : 'block';
        });

        document.addEventListener('click', () => {
            profileDropdown.style.display = 'none';
        });
    }

    const logoutBtn = document.getElementById('btn-usr-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            authApi.logout();
        });
    }
}

function initGlobalSearchAutocomplete(inputEl) {
    const container = inputEl.closest('.usr-search-container');
    if (!container) return;

    let dropdown = container.querySelector('#usr-search-autocomplete-dropdown');
    if (!dropdown) {
        dropdown = document.createElement('div');
        dropdown.id = 'usr-search-autocomplete-dropdown';
        dropdown.className = 'usr-autocomplete-dropdown';
        dropdown.style.display = 'none';
        container.appendChild(dropdown);
    }

    let debounceTimer = null;
    let selectedIndex = -1;
    let currentAbortController = null;
    let cachedRecentSearches = [];

    // Load recent searches on init
    loadRecentHistory();

    async function loadRecentHistory() {
        try {
            const res = await fetch('/api/v1/search/recent');
            if (res.ok) {
                const data = await res.json();
                if (data && data.data && Array.isArray(data.data)) {
                    cachedRecentSearches = data.data.map(item => item.query).filter(Boolean);
                }
            }
        } catch (e) {
            console.warn('[TopbarSearch] Could not fetch recent searches from backend:', e);
        }
        if (!cachedRecentSearches.length) {
            const local = JSON.parse(localStorage.getItem('hirr_recent_searches') || '[]');
            cachedRecentSearches = local;
        }
    }

    // Event: Click or Focus
    inputEl.addEventListener('focus', handleInputInteraction);
    inputEl.addEventListener('click', handleInputInteraction);

    function handleInputInteraction() {
        const query = inputEl.value.trim();
        if (!query) {
            showRecentSearchesPanel();
        } else {
            triggerFetchSuggestions(query);
        }
    }

    // Event: Typing
    inputEl.addEventListener('input', () => {
        clearTimeout(debounceTimer);
        const query = inputEl.value.trim();
        if (!query) {
            showRecentSearchesPanel();
            return;
        }

        debounceTimer = setTimeout(() => {
            triggerFetchSuggestions(query);
        }, 200);
    });

    // Event: Keyboard shortcuts
    inputEl.addEventListener('keydown', (e) => {
        const items = dropdown.querySelectorAll('.usr-autocomplete-item, .usr-autocomplete-view-all');
        if (dropdown.style.display === 'block' && items.length > 0) {
            if (e.key === 'ArrowDown') {
                e.preventDefault();
                selectedIndex = (selectedIndex + 1) % items.length;
                updateItemSelection(items);
            } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                selectedIndex = (selectedIndex - 1 + items.length) % items.length;
                updateItemSelection(items);
            } else if (e.key === 'Escape') {
                dropdown.style.display = 'none';
                selectedIndex = -1;
            } else if (e.key === 'Enter') {
                e.preventDefault();
                if (selectedIndex >= 0 && items[selectedIndex]) {
                    items[selectedIndex].click();
                } else if (inputEl.value.trim()) {
                    executeSearchRedirect(inputEl.value.trim());
                }
            }
        } else if (e.key === 'Enter' && inputEl.value.trim()) {
            e.preventDefault();
            executeSearchRedirect(inputEl.value.trim());
        }
    });

    // Event: Click outside
    document.addEventListener('click', (e) => {
        if (!container.contains(e.target)) {
            dropdown.style.display = 'none';
        }
    });

    function showRecentSearchesPanel() {
        dropdown.innerHTML = '';
        selectedIndex = -1;

        const recentList = cachedRecentSearches.length > 0 ?
            cachedRecentSearches.slice(0, 6) :
            ['Java Developer', 'Spring Boot', 'Frontend Engineer', 'Tech Solutions', 'Bengaluru'];

        const isDefaultFallback = cachedRecentSearches.length === 0;

        const group = document.createElement('div');
        group.className = 'usr-autocomplete-group';

        const headerRow = document.createElement('div');
        headerRow.className = 'usr-ac-group-header';
        headerRow.innerHTML = `
            <span class="usr-autocomplete-group-title">${isDefaultFallback ? 'Popular Discoveries' : 'Recent Searches'}</span>
            ${!isDefaultFallback ? `<button class="usr-ac-clear-btn" id="usr-btn-clear-recent-history">Clear history</button>` : ''}
        `;
        group.appendChild(headerRow);

        recentList.forEach(qStr => {
            const itemEl = document.createElement('div');
            itemEl.className = 'usr-autocomplete-item';
            itemEl.innerHTML = `
                <div class="usr-ac-icon">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="usr-ac-text">
                    <div class="usr-ac-title">${escapeHtml(qStr)}</div>
                </div>
                ${!isDefaultFallback ? `<button class="usr-ac-remove-item" title="Remove query">✕</button>` : ''}
            `;

            // Click query
            itemEl.addEventListener('click', (e) => {
                if (e.target.classList.contains('usr-ac-remove-item')) {
                    e.stopPropagation();
                    removeSingleRecentSearch(qStr);
                    return;
                }
                executeSearchRedirect(qStr);
            });

            group.appendChild(itemEl);
        });

        dropdown.appendChild(group);
        dropdown.style.display = 'block';

        // Bind clear history button
        const clearBtn = group.querySelector('#usr-btn-clear-recent-history');
        if (clearBtn) {
            clearBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                clearAllRecentSearches();
            });
        }
    }

    async function clearAllRecentSearches() {
        cachedRecentSearches = [];
        localStorage.removeItem('hirr_recent_searches');
        try {
            await fetch('/api/v1/search/recent', { method: 'DELETE' });
        } catch (e) {
            console.warn('[TopbarSearch] Clear history API error:', e);
        }
        showRecentSearchesPanel();
    }

    function removeSingleRecentSearch(qStr) {
        cachedRecentSearches = cachedRecentSearches.filter(item => item !== qStr);
        localStorage.setItem('hirr_recent_searches', JSON.stringify(cachedRecentSearches));
        showRecentSearchesPanel();
    }

    function saveRecentQueryLocal(qStr) {
        if (!qStr) return;
        cachedRecentSearches = [qStr, ...cachedRecentSearches.filter(item => item !== qStr)].slice(0, 10);
        localStorage.setItem('hirr_recent_searches', JSON.stringify(cachedRecentSearches));
    }

    function executeSearchRedirect(qStr) {
        saveRecentQueryLocal(qStr);
        dropdown.style.display = 'none';
        window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(qStr)}`;
    }

    function triggerFetchSuggestions(query) {
        if (currentAbortController) {
            currentAbortController.abort();
        }
        currentAbortController = new AbortController();

        fetch(`/api/v1/search/suggestions?q=${encodeURIComponent(query)}`, {
            signal: currentAbortController.signal
        })
        .then(r => r.ok ? r.json() : null)
        .then(data => {
            if (data && data.data && data.data.suggestions) {
                renderSuggestions(query, data.data.suggestions);
            }
        })
        .catch(err => {
            if (err.name !== 'AbortError') {
                console.warn('[TopbarSearch] Autocomplete fetch error:', err);
            }
        });
    }

    function renderSuggestions(query, suggestionsMap) {
        dropdown.innerHTML = '';
        selectedIndex = -1;

        let totalItemsCount = 0;
        const categories = Object.keys(suggestionsMap);

        // Check if any recent searches match current query substring
        const matchingRecent = cachedRecentSearches.filter(r => r.toLowerCase().includes(query.toLowerCase())).slice(0, 3);
        if (matchingRecent.length > 0) {
            const recentGroup = document.createElement('div');
            recentGroup.className = 'usr-autocomplete-group';

            const header = document.createElement('div');
            header.className = 'usr-autocomplete-group-title';
            header.textContent = 'Recent Searches';
            recentGroup.appendChild(header);

            matchingRecent.forEach(rStr => {
                totalItemsCount++;
                const itemEl = document.createElement('div');
                itemEl.className = 'usr-autocomplete-item';
                itemEl.innerHTML = `
                    <div class="usr-ac-icon">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <div class="usr-ac-text">
                        <div class="usr-ac-title">${highlightTextMatch(rStr, query)}</div>
                    </div>
                `;
                itemEl.addEventListener('click', () => {
                    executeSearchRedirect(rStr);
                });
                recentGroup.appendChild(itemEl);
            });

            dropdown.appendChild(recentGroup);
        }

        if (categories.length === 0 && matchingRecent.length === 0) {
            dropdown.style.display = 'none';
            return;
        }

        categories.forEach(cat => {
            const list = suggestionsMap[cat];
            if (!list || list.length === 0) return;

            const group = document.createElement('div');
            group.className = 'usr-autocomplete-group';

            const title = document.createElement('div');
            title.className = 'usr-autocomplete-group-title';
            title.textContent = formatCategoryTitle(cat);
            group.appendChild(title);

            list.forEach(item => {
                totalItemsCount++;
                const itemEl = document.createElement('div');
                itemEl.className = 'usr-autocomplete-item';

                let iconSvg = getCategoryIcon(cat);
                let mainText = item.title || item.name || 'Result';
                let subText = item.company || item.headline || item.industry || item.category || '';

                itemEl.innerHTML = `
                    <div class="usr-ac-icon">${iconSvg}</div>
                    <div class="usr-ac-text">
                        <div class="usr-ac-title">${highlightTextMatch(mainText, query)}</div>
                        ${subText ? `<div class="usr-ac-sub">${escapeHtml(subText)}</div>` : ''}
                    </div>
                `;

                itemEl.addEventListener('click', () => {
                    handleSuggestionClick(cat, item, query);
                });

                group.appendChild(itemEl);
            });

            dropdown.appendChild(group);
        });

        if (totalItemsCount > 0) {
            const viewAll = document.createElement('div');
            viewAll.className = 'usr-autocomplete-view-all';
            viewAll.innerHTML = `
                <span>View all results for "<strong>${escapeHtml(query)}</strong>"</span>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>
            `;
            viewAll.addEventListener('click', () => {
                executeSearchRedirect(query);
            });
            dropdown.appendChild(viewAll);
            dropdown.style.display = 'block';
        } else {
            dropdown.style.display = 'none';
        }
    }

    function highlightTextMatch(text, query) {
        if (!text || !query) return escapeHtml(text || '');
        const safeText = String(text);
        const safeQuery = String(query).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        const regex = new RegExp(`(${safeQuery})`, 'gi');
        return escapeHtml(safeText).replace(regex, '<span class="usr-ac-highlight">$1</span>');
    }

    function updateItemSelection(items) {
        items.forEach((item, idx) => {
            if (idx === selectedIndex) {
                item.classList.add('selected');
                item.scrollIntoView({ block: 'nearest' });
            } else {
                item.classList.remove('selected');
            }
        });
    }

    function handleSuggestionClick(cat, item, query) {
        saveRecentQueryLocal(query);
        dropdown.style.display = 'none';
        if (cat === 'JOBS') {
            window.location.href = `/app/user/jobs/jobs.html?jobId=${item.id}`;
        } else if (cat === 'COMPANIES') {
            window.location.href = `/app/user/view-company/view-company.html?companyId=${item.id || ''}&name=${encodeURIComponent(item.name)}`;
        } else if (cat === 'PEOPLE') {
            window.location.href = `/app/user/view-profile/view-profile.html?userId=${item.id}&name=${encodeURIComponent(item.name || '')}`;
        } else if (cat === 'RESUME_TEMPLATES') {
            window.location.href = `/app/user/template-view/template-view.html?template=${item.key}`;
        } else {
            window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(query)}&type=${cat}`;
        }
    }

    function formatCategoryTitle(cat) {
        if (cat === 'JOBS') return 'Jobs';
        if (cat === 'COMPANIES') return 'Companies';
        if (cat === 'PEOPLE') return 'People';
        if (cat === 'RESUME_TEMPLATES') return 'Resume Templates';
        if (cat === 'SKILLS') return 'Skills';
        return cat;
    }

    function getCategoryIcon(cat) {
        if (cat === 'JOBS') return `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>`;
        if (cat === 'COMPANIES') return `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>`;
        if (cat === 'PEOPLE') return `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>`;
        if (cat === 'RESUME_TEMPLATES') return `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#7C3AED" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>`;
        return `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>`;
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
}



