// ==================================================
// COMPANY OWNER PROFILE MENU COMPONENT JS
// Location: company-owner/layout/profile-menu/profile-menu.js
// ==================================================

import { profileMenuApi } from './profile-menu.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export function initProfileMenu() {
    renderProfileMenu();
    populateUserInfo();
    setupEventListeners();
}

// Auto-initialize when DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfileMenu);
} else {
    initProfileMenu();
}

// ==================================================
// UI RENDERING & TEMPLATE
// ==================================================
function renderProfileMenu() {
    let mount = document.getElementById('co-profile-menu-mount');
    if (!mount) {
        mount = document.createElement('div');
        mount.id = 'co-profile-menu-mount';
        document.body.appendChild(mount);
    }

    mount.innerHTML = `
        <div class="co-profile-popover" id="co-profile-popover-menu" role="menu" aria-label="Company Owner Account Menu" hidden>
            <div class="co-popover-header">
                <div class="co-avatar-circle" id="co-popover-avatar">CO</div>
                <div class="co-user-info">
                    <span class="co-user-name" id="co-popover-name">Company Owner</span>
                    <span class="co-user-role" id="co-popover-role">Company Owner</span>
                    <span class="co-user-email" id="co-popover-email">owner@company.com</span>
                </div>
            </div>

            <div class="co-popover-divider"></div>

            <div class="co-popover-plan-banner" id="co-popover-plan-banner">
                <div class="co-plan-badge">PRO PLAN</div>
                <span class="co-plan-info">Enterprise Organization</span>
            </div>

            <ul class="co-popover-menu-list">
                <li class="co-popover-menu-item">
                    <a href="/app/company-owner/profile/" class="co-popover-link" role="menuitem">
                        <span class="co-popover-item-icon">
                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                        </span>
                        <span class="co-popover-item-text">Profile</span>
                    </a>
                </li>
                <li class="co-popover-menu-item">
                    <a href="/app/company-owner/business/subscription-billing/" class="co-popover-link" role="menuitem">
                        <span class="co-popover-item-icon" style="color: #F59E0B;">
                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                        </span>
                        <span class="co-popover-item-text">Subscription &amp; Billing</span>
                        <span class="co-popover-tag">BILLING</span>
                    </a>
                </li>
                <li class="co-popover-menu-item">
                    <a href="/app/company-owner/tickets/" class="co-popover-link" role="menuitem">
                        <span class="co-popover-item-icon">
                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M2 9a3 3 0 0 1 0 6v2a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-2a3 3 0 0 1 0-6V7a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v2z"/><path d="M13 5v2"/><path d="M13 17v2"/><path d="M13 11v2"/></svg>
                        </span>
                        <span class="co-popover-item-text">Tickets</span>
                    </a>
                </li>
                <li class="co-popover-menu-item">
                    <a href="/app/company-owner/settings/" class="co-popover-link" role="menuitem">
                        <span class="co-popover-item-icon">
                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                        </span>
                        <span class="co-popover-item-text">Settings</span>
                    </a>
                </li>
                <li class="co-popover-menu-item">
                    <a href="/app/company-owner/tickets/" class="co-popover-link" role="menuitem">
                        <span class="co-popover-item-icon">
                            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                        </span>
                        <span class="co-popover-item-text">Help &amp; Support</span>
                    </a>
                </li>
            </ul>

            <div class="co-popover-divider"></div>

            <div class="co-popover-footer">
                <button class="co-popover-logout-btn" id="co-popover-btn-logout" role="menuitem">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
                    <span>Log Out</span>
                </button>
            </div>
        </div>
    `;
}

// ==================================================
// USER INFO POPULATION
// ==================================================
function populateUserInfo() {
    const user = profileMenuApi.getUserFromStorage();
    const nameEl = document.getElementById('co-popover-name');
    const roleEl = document.getElementById('co-popover-role');
    const emailEl = document.getElementById('co-popover-email');
    const avatarEl = document.getElementById('co-popover-avatar');

    if (nameEl && user.name) nameEl.textContent = user.name;
    if (roleEl) roleEl.textContent = user.role === 'COMPANY_OWNER' ? 'Company Owner' : user.role;
    if (emailEl && user.email) emailEl.textContent = user.email;
    if (avatarEl && user.initials) avatarEl.textContent = user.initials;
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Listen for toggle profile menu event from topbar or sidebar
    window.addEventListener('co:toggle-profile-menu', (event) => {
        const detail = event.detail || {};
        toggleProfileMenu(detail.source, detail.targetElement);
    });

    window.addEventListener('co:close-profile-menu', () => {
        closeProfileMenu();
    });

    // Close on outside click
    document.addEventListener('click', (e) => {
        const menu = document.getElementById('co-profile-popover-menu');
        const topbarTrigger = document.getElementById('co-topbar-profile-trigger');
        const sidebarTrigger = document.getElementById('co-sidebar-profile-trigger');

        if (menu && !menu.hidden) {
            const isClickInsideMenu = menu.contains(e.target);
            const isClickOnTopbarTrigger = topbarTrigger && topbarTrigger.contains(e.target);
            const isClickOnSidebarTrigger = sidebarTrigger && sidebarTrigger.contains(e.target);

            if (!isClickInsideMenu && !isClickOnTopbarTrigger && !isClickOnSidebarTrigger) {
                closeProfileMenu();
            }
        }
    });

    // Close on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeProfileMenu();
        }
    });

    // Logout button click
    const logoutBtn = document.getElementById('co-popover-btn-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            profileMenuApi.logout();
        });
    }
}

// ==================================================
// MENU ACTIONS & POSITIONING
// ==================================================
export function toggleProfileMenu(source = 'topbar', targetElement = null) {
    const menu = document.getElementById('co-profile-popover-menu');
    if (!menu) return;

    if (menu.hidden) {
        // Close notifications if open
        window.dispatchEvent(new CustomEvent('co:close-notifications'));

        // Position the menu nicely depending on trigger source
        if (source === 'sidebar' && targetElement) {
            const rect = targetElement.getBoundingClientRect();
            menu.style.bottom = `${window.innerHeight - rect.bottom + 8}px`;
            menu.style.left = `${rect.left + rect.width + 12}px`;
            menu.style.top = 'auto';
            menu.style.right = 'auto';
        } else {
            // Default: Topbar right anchor
            menu.style.top = '68px';
            menu.style.right = '24px';
            menu.style.left = 'auto';
            menu.style.bottom = 'auto';
        }

        menu.hidden = false;
    } else {
        menu.hidden = true;
    }
}

export function closeProfileMenu() {
    const menu = document.getElementById('co-profile-popover-menu');
    if (menu) menu.hidden = true;
}
