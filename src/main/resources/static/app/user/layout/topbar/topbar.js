import { topbarApi } from './topbar.api.js';
import { storage } from '/js/core/storage.js';
import { authApi } from '../../api.js';

export function initTopbar() {
    renderTopbar();
    populateUserInfo();
    setupEventListeners();
}

function renderTopbar() {
    const container = document.getElementById('user-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.usr-topbar-left')) {
        return;
    }

    container.innerHTML = `
        <header class="usr-topbar" id="usr-topbar-component">
            <div class="usr-topbar-left">
                <button class="usr-mobile-toggle-btn" id="usr-mobile-sidebar-toggle" aria-label="Toggle Navigation Menu">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                </button>

                <div class="usr-search-container">
                    <div class="usr-search-wrapper">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" class="usr-search-icon"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        <input type="text" class="usr-search-input" id="usr-global-search" placeholder="Search jobs, applications... (Ctrl+K)" autocomplete="off">
                        <kbd class="usr-search-kbd">Ctrl+K</kbd>
                    </div>
                </div>
            </div>

            <div class="usr-topbar-right">
                <a href="/app/user/notifications/notifications.html" class="usr-topbar-icon-btn" title="Notifications">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    <span class="usr-notification-badge" id="topbar-notif-badge"></span>
                </a>

                <div style="position:relative;">
                    <button class="usr-profile-trigger" id="usr-profile-trigger" aria-haspopup="true">
                        <div class="usr-topbar-avatar" id="topbar-user-avatar">U</div>
                        <div class="usr-profile-meta">
                            <span class="usr-profile-name" id="topbar-user-name">User</span>
                            <span class="usr-profile-sub">Candidate</span>
                        </div>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 9l6 6 6-6"/></svg>
                    </button>

                    <div class="usr-profile-dropdown" id="usr-profile-dropdown" style="display:none;">
                        <div class="usr-dropdown-header">
                            <div class="usr-dropdown-name" id="dropdown-full-name">Candidate User</div>
                            <div class="usr-dropdown-email" id="dropdown-email">user@example.com</div>
                        </div>
                        <ul class="usr-dropdown-menu">
                            <li class="usr-dropdown-item"><a href="/app/user/profile/profile.html">View My Profile</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/applications/applications.html">My Applications</a></li>
                            <li class="usr-dropdown-item"><a href="/app/user/settings/settings.html">Account Settings</a></li>
                            <li class="usr-dropdown-item" style="border-top:1px solid #F1F5F9; margin-top:4px;">
                                <button id="btn-usr-logout" style="color:#DC2626; font-weight:600;">Sign Out</button>
                            </li>
                        </ul>
                    </div>
                </div>
            </div>
        </header>
    `;
}

async function populateUserInfo() {
    let user = storage.getUser();
    if (!user) {
        user = await topbarApi.getUserDetails();
    }
    const name = user ? (user.fullName || user.username || user.email) : 'User';
    const email = user ? user.email : '';

    const avatarEl = document.getElementById('topbar-user-avatar');
    if (avatarEl) {
        const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'U';
        avatarEl.textContent = initials;
    }

    const nameEl = document.getElementById('topbar-user-name');
    if (nameEl) nameEl.textContent = name.split(' ')[0];

    const fullNameEl = document.getElementById('dropdown-full-name');
    if (fullNameEl) fullNameEl.textContent = name;

    const emailEl = document.getElementById('dropdown-email');
    if (emailEl) emailEl.textContent = email;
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

    const mobileToggle = document.getElementById('usr-mobile-sidebar-toggle');
    if (mobileToggle) {
        mobileToggle.addEventListener('click', () => {
            const sidebarEl = document.getElementById('usr-sidebar-component');
            if (sidebarEl) sidebarEl.classList.toggle('mobile-open');
        });
    }
}
