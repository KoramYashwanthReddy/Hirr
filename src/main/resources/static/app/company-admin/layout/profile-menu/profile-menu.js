import { profileMenuApi } from './profile-menu.api.js';

export function initProfileMenu() {
    renderProfileMenu();
    populateUserInfo();
    setupEventListeners();
    refreshProfileAsync();
}

async function refreshProfileAsync() {
    try {
        const user = await profileMenuApi.fetchUserProfile();
        if (user) {
            populateUserInfo(user);
            window.dispatchEvent(new CustomEvent('ca:user-profile-updated', { detail: user }));
        }
    } catch (e) {
        console.warn('Profile refresh issue:', e);
    }
}

function renderProfileMenu() {
    if (document.getElementById('ca-profile-popover-menu')) return;

    const popover = document.createElement('div');
    popover.id = 'ca-profile-popover-container';
    popover.innerHTML = `
        <div class="ca-profile-popover" id="ca-profile-popover-menu" role="menu" aria-label="Account Settings & Actions">
            <!-- Header with user details -->
            <div class="ca-popover-user-card" id="ca-popover-user-header">
                <div class="ca-popover-avatar" id="ca-popover-avatar">KY</div>
                <div class="ca-popover-user-info">
                    <span class="ca-popover-name" id="ca-popover-name">Koram Yashwanth</span>
                    <span class="ca-popover-role" id="ca-popover-role">Company Admin</span>
                </div>
                <svg class="ca-popover-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polyline points="9 18 15 12 9 6"/>
                </svg>
            </div>

            <div class="ca-popover-divider"></div>

            <!-- Upgrade Plan Button -->
            <div class="ca-popover-upgrade-box">
                <a href="/app/company-admin/settings/#upgrade" class="ca-btn-upgrade-dark">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M12 2L14.4 9.6L22 12L14.4 14.4L12 22L9.6 14.4L2 12L9.6 9.6L12 2Z"/>
                    </svg>
                    <span>Upgrade plan</span>
                </a>
            </div>

            <!-- Menu List -->
            <ul class="ca-popover-menu-list">
                <li class="ca-popover-menu-item">
                    <a href="/app/company-admin/settings/" class="ca-popover-link" role="menuitem">
                        <span class="ca-popover-item-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                <circle cx="12" cy="12" r="9"/>
                                <path d="M12 7v5l3 3"/>
                            </svg>
                        </span>
                        <span class="ca-popover-item-text">Personalization</span>
                    </a>
                </li>
                <li class="ca-popover-menu-item">
                    <a href="/app/company-admin/profile/" class="ca-popover-link" role="menuitem">
                        <span class="ca-popover-item-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/>
                                <circle cx="12" cy="7" r="4"/>
                            </svg>
                        </span>
                        <span class="ca-popover-item-text">Profile</span>
                    </a>
                </li>
                <li class="ca-popover-menu-item">
                    <a href="/app/company-admin/settings/" class="ca-popover-link" role="menuitem">
                        <span class="ca-popover-item-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                <circle cx="12" cy="12" r="3"/>
                                <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/>
                            </svg>
                        </span>
                        <span class="ca-popover-item-text">Settings</span>
                    </a>
                </li>
            </ul>

            <div class="ca-popover-divider"></div>

            <!-- Help & Logout -->
            <ul class="ca-popover-menu-list">
                <li class="ca-popover-menu-item">
                    <a href="/app/company-admin/settings/#help" class="ca-popover-link" role="menuitem">
                        <span class="ca-popover-item-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                <circle cx="12" cy="12" r="10"/>
                                <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/>
                                <line x1="12" y1="17" x2="12.01" y2="17"/>
                            </svg>
                        </span>
                        <span class="ca-popover-item-text">Help &amp; Support</span>
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="color: #A3A3A3;">
                            <polyline points="9 18 15 12 9 6"/>
                        </svg>
                    </a>
                </li>
                <li class="ca-popover-menu-item">
                    <button type="button" class="ca-popover-link ca-popover-logout-dark" id="ca-popover-btn-logout" role="menuitem">
                        <span class="ca-popover-item-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
                                <polyline points="16 17 21 12 16 7"/>
                                <line x1="21" y1="12" x2="9" y2="12"/>
                            </svg>
                        </span>
                        <span class="ca-popover-item-text">Log out</span>
                    </button>
                </li>
            </ul>
        </div>
    `;
    document.body.appendChild(popover);
}

function populateUserInfo(userData) {
    const user = userData || profileMenuApi.getUserFromStorage();
    const avatar = document.getElementById('ca-popover-avatar');
    const name = document.getElementById('ca-popover-name');
    const role = document.getElementById('ca-popover-role');

    if (avatar) avatar.textContent = user.initials;
    if (name) name.textContent = user.name;
    if (role) role.textContent = user.role || 'Company Admin';
}

function setupEventListeners() {
    // Delegation for logout button inside popover
    document.addEventListener('click', (e) => {
        if (e.target.closest('#ca-popover-btn-logout')) {
            profileMenuApi.logout();
        }
    });

    // Listen to profile updates broadcast
    window.addEventListener('ca:user-profile-updated', (e) => {
        if (e.detail) {
            populateUserInfo(e.detail);
        }
    });

    // Custom toggle event dispatched by sidebar or topbar user elements
    window.addEventListener('ca:toggle-profile-popover', (e) => {
        const { source, triggerEl } = e.detail || {};
        togglePopover(source || 'sidebar', triggerEl);
    });

    // Close popover on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            const popover = document.getElementById('ca-profile-popover-menu');
            if (popover && popover.classList.contains('show')) {
                popover.classList.remove('show');
            }
        }
    });

    // Close popover if clicking outside
    document.addEventListener('click', (e) => {
        const popover = document.getElementById('ca-profile-popover-menu');
        if (!popover || !popover.classList.contains('show')) return;

        const isTrigger = e.target.closest('#ca-sidebar-user-trigger') || 
                          e.target.closest('.ca-sidebar-user-card') || 
                          e.target.closest('#ca-topbar-user-menu');
        const isClickInside = popover.contains(e.target);

        if (!isClickInside && !isTrigger) {
            popover.classList.remove('show');
        }
    });
}

function togglePopover(source, triggerEl) {
    const popover = document.getElementById('ca-profile-popover-menu');
    if (!popover) return;

    const isShown = popover.classList.contains('show');
    if (isShown) {
        popover.classList.remove('show');
        return;
    }

    const targetEl = triggerEl || 
                     (source === 'sidebar' ? document.getElementById('ca-sidebar-user-trigger') : document.getElementById('ca-topbar-user-menu'));

    if (targetEl) {
        const rect = targetEl.getBoundingClientRect();
        if (source === 'sidebar') {
            const bottomOffset = Math.max(12, window.innerHeight - rect.top + 8);
            popover.style.bottom = `${bottomOffset}px`;
            popover.style.left = `${Math.max(12, rect.left)}px`;
            popover.style.top = 'auto';
            popover.style.right = 'auto';
        } else {
            popover.style.top = `${rect.bottom + 8}px`;
            popover.style.right = `${Math.max(12, window.innerWidth - rect.right)}px`;
            popover.style.bottom = 'auto';
            popover.style.left = 'auto';
        }
    }

    popover.classList.add('show');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfileMenu);
} else {
    initProfileMenu();
}

