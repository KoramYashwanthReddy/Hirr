/**
 * Individual Poster Topbar Component
 * Module 34 — Complete Role-Based UI Integration
 */

import { individualPosterApi } from '../../api.js';

export function initTopbar(pageTitle = 'Dashboard') {
    renderTopbar(pageTitle);
    loadTopbarData();
    setupTopbarEvents();
}

function renderTopbar(pageTitle) {
    const container = document.getElementById('individual-poster-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.ip-topbar-title')) {
        return;
    }

    container.innerHTML = `
        <header class="ip-topbar" aria-label="Individual Poster Top Navigation">
            <div class="ip-topbar-left">
                <button type="button" class="ip-mobile-menu-btn" id="ip-mobile-menu-btn" aria-label="Open Navigation Menu">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                </button>
                <h1 class="ip-topbar-title" id="ip-topbar-page-title">${pageTitle}</h1>
            </div>

            <div class="ip-topbar-right">
                <div class="ip-topbar-quota-badge" id="ip-topbar-quota-badge">
                    <span class="ip-tqb-plan" id="tb-ip-plan">FREE</span>
                    <span class="ip-tqb-credits" id="tb-ip-credits">Loading quota...</span>
                </div>

                <button type="button" class="ip-topbar-post-btn" id="tb-ip-post-job-btn">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    <span>Post Job</span>
                </button>

                <div class="ip-topbar-user" id="ip-topbar-user-btn" tabindex="0" role="button" aria-haspopup="true" aria-expanded="false" aria-label="User Account Menu">
                    <div class="ip-user-avatar" id="tb-ip-user-avatar">U</div>
                    <div class="ip-user-meta">
                        <span class="ip-user-name" id="tb-ip-user-name">Poster Account</span>
                        <span class="ip-user-role">Individual Poster</span>
                    </div>

                    <!-- Dropdown Menu -->
                    <div class="ip-user-dropdown" id="ip-user-dropdown" role="menu">
                        <a href="/app/individual-poster/verification/verification.html" class="ip-dropdown-item" role="menuitem">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                            <span>Identity Verification</span>
                        </a>
                        <a href="/app/user/subscription/subscription.html" class="ip-dropdown-item" role="menuitem">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                            <span>Upgrade Plan</span>
                        </a>
                        <a href="/app/user/dashboard/dashboard.html" class="ip-dropdown-item" role="menuitem">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><polyline points="17 11 19 13 23 9"/></svg>
                            <span>Candidate Workspace</span>
                        </a>
                        <div class="ip-dropdown-divider"></div>
                        <a href="javascript:void(0)" class="ip-dropdown-item danger" id="tb-ip-logout-btn" role="menuitem">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
                            <span>Sign Out</span>
                        </a>
                    </div>
                </div>
            </div>
        </header>
    `;
}

async function loadTopbarData() {
    try {
        const entRes = await individualPosterApi.getEntitlements();
        if (entRes && entRes.data) {
            const ent = entRes.data;
            const planEl = document.getElementById('tb-ip-plan');
            const creditsEl = document.getElementById('tb-ip-credits');

            if (planEl) planEl.textContent = `${ent.planType || 'FREE'}`;
            if (creditsEl) {
                if (ent.planType === 'FREE') {
                    const remaining = ent.remainingLifetimePosts != null ? ent.remainingLifetimePosts : 1;
                    creditsEl.textContent = `${remaining} lifetime post remaining`;
                } else {
                    const remaining = ent.remainingMonthlyPosts != null ? ent.remainingMonthlyPosts : 0;
                    const maxActive = ent.maxActiveJobsLimit || 3;
                    const usedActive = ent.activeJobsCount || 0;
                    creditsEl.textContent = `${remaining} posts left • ${usedActive}/${maxActive} active slots`;
                }
            }
        }
    } catch (e) {
        console.warn('Could not load topbar entitlement details:', e);
    }

    try {
        const rawUser = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (rawUser) {
            const user = JSON.parse(rawUser);
            const nameEl = document.getElementById('tb-ip-user-name');
            const avatarEl = document.getElementById('tb-ip-user-avatar');
            const displayName = user.name || user.email || 'Individual Poster';
            if (nameEl) nameEl.textContent = displayName;
            if (avatarEl) avatarEl.textContent = displayName.charAt(0).toUpperCase();
        }
    } catch (e) {
        // Fallback default
    }
}

function setupTopbarEvents() {
    const userBtn = document.getElementById('ip-topbar-user-btn');
    const dropdown = document.getElementById('ip-user-dropdown');

    if (userBtn && dropdown) {
        userBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = dropdown.classList.toggle('show');
            userBtn.setAttribute('aria-expanded', isOpen);
        });

        document.addEventListener('click', () => {
            dropdown.classList.remove('show');
            userBtn.setAttribute('aria-expanded', 'false');
        });
    }

    const logoutBtn = document.getElementById('tb-ip-logout-btn');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('token');
            localStorage.removeItem('auth_token');
            window.location.href = '/auth/login/';
        });
    }

    const postJobBtn = document.getElementById('tb-ip-post-job-btn');
    if (postJobBtn) {
        postJobBtn.addEventListener('click', () => {
            if (typeof window.openJobCreationModal === 'function') {
                window.openJobCreationModal();
            } else {
                window.location.href = '/app/individual-poster/jobs/jobs.html?action=create';
            }
        });
    }

    const mobileMenuBtn = document.getElementById('ip-mobile-menu-btn');
    if (mobileMenuBtn) {
        mobileMenuBtn.addEventListener('click', () => {
            const sidebar = document.getElementById('ip-sidebar-component');
            if (sidebar) {
                sidebar.classList.toggle('mobile-open');
            }
        });
    }
}
