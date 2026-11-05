import { topbarApi } from './topbar.api.js';
import { initCompanySwitcher } from '/js/components/company-switcher/company-switcher.js';

export function initTopbar() {
    renderTopbar();
    populateUserInfo();
    setupEventListeners();
    initCompanySwitcher('#ca-company-switcher-container');
}

function renderTopbar() {
    const mount = document.getElementById('ca-topbar');
    if (!mount) return;
    if (mount.querySelector('#ca-topbar-component')) return;

    const user = topbarApi.getUserFromStorage();

    mount.innerHTML = `
        <header class="ca-topbar" id="ca-topbar-component" aria-label="Company Admin Top Header">
            <div class="ca-topbar-left">
                <div class="ca-search-bar">
                    <span class="ca-search-icon">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
                            <circle cx="11" cy="11" r="8"/>
                            <line x1="21" y1="21" x2="16.65" y2="16.65"/>
                        </svg>
                    </span>
                    <input type="text" class="ca-search-input" id="ca-global-search-input" placeholder="Search candidates, jobs, or team members..." autocomplete="off">
                    <kbd class="ca-search-kbd">Ctrl + K</kbd>
                </div>
            </div>

            <div class="ca-topbar-right">
                <div id="ca-company-switcher-container" style="display:inline-flex; align-items:center; margin-right: 8px;"></div>
                <button type="button" class="ca-icon-btn ca-notification-btn" id="ca-notification-trigger" title="Notifications">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/>
                        <path d="M13.73 21a2 2 0 0 1-3.46 0"/>
                    </svg>
                    <span class="ca-notification-badge">3</span>
                </button>

                <button type="button" class="ca-icon-btn ca-help-btn" title="Help Center">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <circle cx="12" cy="12" r="10"/>
                        <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/>
                        <line x1="12" y1="17" x2="12.01" y2="17"/>
                    </svg>
                </button>

                <div class="ca-topbar-user-menu" id="ca-topbar-user-menu" role="button" tabindex="0" title="User Account Menu">
                    <div class="ca-topbar-avatar" id="ca-topbar-avatar">${user.initials}</div>
                </div>
            </div>
        </header>
    `;
}

function populateUserInfo(userData) {
    const user = userData || topbarApi.getUserFromStorage();
    const avatar = document.getElementById('ca-topbar-avatar');
    if (avatar) avatar.textContent = user.initials;
}

function setupEventListeners() {
    const searchInput = document.getElementById('ca-global-search-input');
    const profileMenuBtn = document.getElementById('ca-topbar-user-menu');

    // Ctrl+K keyboard shortcut listener
    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            if (searchInput) searchInput.focus();
        }
    });

    if (searchInput) {
        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const query = searchInput.value.trim();
                if (!query) return;
                window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(query)}`;
            }
        });
    }

    if (profileMenuBtn) {
        profileMenuBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            window.dispatchEvent(new CustomEvent('ca:toggle-profile-popover', {
                detail: { source: 'topbar', triggerEl: profileMenuBtn }
            }));
        });
    }

    window.addEventListener('ca:user-profile-updated', (e) => {
        if (e.detail) {
            populateUserInfo(e.detail);
        }
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTopbar);
} else {
    initTopbar();
}
