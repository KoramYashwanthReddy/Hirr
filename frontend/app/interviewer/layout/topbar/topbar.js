import { topbarApi } from './topbar.api.js';
import { storage } from '/js/core/storage.js';
import { initCompanySwitcher } from '/js/components/company-switcher/company-switcher.js';

export function initTopbar() {
    renderTopbar();
    populateUserInfo();
    setupEventListeners();
    initCompanySwitcher('#iv-company-switcher-container');
}

function renderTopbar() {
    const container = document.getElementById('iv-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.iv-topbar-left')) {
        return;
    }

    container.innerHTML = `
        <header class="iv-topbar" id="iv-topbar-component">
            <div class="iv-topbar-left">
                <button class="iv-mobile-toggle-btn" id="iv-mobile-sidebar-toggle" aria-label="Toggle Menu">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                </button>

                <div class="iv-search-container">
                    <div class="iv-search-wrapper">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" class="iv-search-icon"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        <input type="text" class="iv-search-input" id="iv-global-search" placeholder="Search assigned candidates, interviews, evaluations... (Ctrl+K)" autocomplete="off">
                        <kbd class="iv-search-kbd">Ctrl+K</kbd>
                    </div>
                    <div class="iv-search-results-dropdown" id="iv-search-dropdown" style="display:none;"></div>
                </div>
            </div>

            <div class="iv-topbar-right">
                <div id="iv-company-switcher-container" style="display:inline-flex; align-items:center; margin-right: 8px;"></div>
                <div class="iv-nav-quick-btn" title="Quick Evaluation">
                    <a href="/app/interviewer/evaluations/evaluations.html" class="iv-quick-link">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        <span>Evaluations</span>
                        <span class="iv-pill-count">3</span>
                    </a>
                </div>

                <a href="/app/interviewer/notifications/notifications.html" class="iv-topbar-icon-btn" title="Notifications">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    <span class="iv-notification-dot"></span>
                </a>

                <div class="iv-profile-menu-wrapper">
                    <button class="iv-profile-trigger" id="iv-profile-trigger" aria-haspopup="true">
                        <div class="iv-topbar-avatar" id="topbar-user-avatar">KY</div>
                        <div class="iv-profile-meta">
                            <span class="iv-profile-name" id="topbar-user-name">Koram</span>
                            <span class="iv-profile-sub">Interviewer</span>
                        </div>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 9l6 6 6-6"/></svg>
                    </button>
                    <div class="iv-profile-dropdown" id="iv-profile-dropdown" style="display:none;">
                        <div class="iv-dropdown-header">
                            <div class="iv-dropdown-name" id="dropdown-full-name">Koram Yashwanth Reddy</div>
                            <div class="iv-dropdown-email" id="dropdown-email">interviewer@hirrapp.com</div>
                        </div>
                        <hr class="iv-dropdown-divider">
                        <a href="/app/interviewer/profile/profile.html" class="iv-dropdown-item">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                            My Profile
                        </a>
                        <a href="/app/interviewer/settings/settings.html" class="iv-dropdown-item">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                            Settings & Preferences
                        </a>
                        <hr class="iv-dropdown-divider">
                        <button type="button" class="iv-dropdown-item text-danger" id="iv-logout-btn">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
                            Sign Out
                        </button>
                    </div>
                </div>
            </div>
        </header>
    `;
}

function populateUserInfo() {
    try {
        const user = storage.getUser();
        if (user) {
            const nameEl = document.getElementById('topbar-user-name');
            const fullNameEl = document.getElementById('dropdown-full-name');
            const emailEl = document.getElementById('dropdown-email');
            const avatarEl = document.getElementById('topbar-user-avatar');

            const name = user.fullName || user.name || 'Koram Yashwanth Reddy';
            if (nameEl) nameEl.textContent = name.split(' ')[0];
            if (fullNameEl) fullNameEl.textContent = name;
            if (emailEl) emailEl.textContent = user.email || 'interviewer@hirrapp.com';
            if (avatarEl) {
                const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                avatarEl.textContent = initials || 'KY';
            }
        }
    } catch (e) {}
}

function setupEventListeners() {
    const profileTrigger = document.getElementById('iv-profile-trigger');
    const profileDropdown = document.getElementById('iv-profile-dropdown');
    const searchInput = document.getElementById('iv-global-search');
    const searchDropdown = document.getElementById('iv-search-dropdown');
    const logoutBtn = document.getElementById('iv-logout-btn');
    const mobileToggle = document.getElementById('iv-mobile-sidebar-toggle');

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

    if (searchInput && searchDropdown) {
        let debounceTimer;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            const val = e.target.value.trim();
            if (!val) {
                searchDropdown.style.display = 'none';
                return;
            }

            debounceTimer = setTimeout(async () => {
                const res = await topbarApi.searchInterviewerScope(val);
                if (res && res.success && res.data && res.data.length > 0) {
                    searchDropdown.innerHTML = res.data.map(item => `
                        <a href="${item.link}" class="iv-search-item">
                            <div>
                                <div class="iv-search-item-title">${item.title}</div>
                                <div class="iv-search-item-sub">${item.sub}</div>
                            </div>
                            <span class="iv-search-item-type">${item.type}</span>
                        </a>
                    `).join('');
                    searchDropdown.style.display = 'block';
                } else {
                    searchDropdown.innerHTML = `
                        <div style="padding: 12px 16px; font-size: 0.825rem; color: #64748B; text-align: center;">
                            No matching candidates or interviews found
                        </div>
                    `;
                    searchDropdown.style.display = 'block';
                }
            }, 200);
        });

        document.addEventListener('click', (e) => {
            if (!searchInput.contains(e.target) && !searchDropdown.contains(e.target)) {
                searchDropdown.style.display = 'none';
            }
        });

        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                searchInput.focus();
            }
        });

        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const val = searchInput.value.trim();
                if (!val) return;
                searchDropdown.style.display = 'none';
                window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(val)}`;
            } else if (e.key === 'Escape') {
                searchDropdown.style.display = 'none';
            }
        });
    }

    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            storage.clearAuth();
            window.location.replace('/auth/login/');
        });
    }

    if (mobileToggle) {
        mobileToggle.addEventListener('click', () => {
            document.body.classList.toggle('sidebar-collapsed');
        });
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTopbar);
} else {
    initTopbar();
}
