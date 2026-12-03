// ==================================================
// COMPANY OWNER TOPBAR COMPONENT JS (STITCH DESIGN SYSTEM)
// Location: company-owner/layout/topbar/topbar.js
// ==================================================

import { topbarApi } from './topbar.api.js';
import { initCompanySwitcher } from '/js/components/company-switcher/company-switcher.js';
import { authManager } from '/js/api/auth-manager.js';

// ==================================================
// INITIALIZATION
// ==================================================
export function initTopbar() {
    checkCompanyApprovalGuard();
    renderTopbar();
    populateUserInfo();
    setupEventListeners();
    initCompanySwitcher('#co-company-switcher-container');
}

async function checkCompanyApprovalGuard() {
    try {
        const token = await authManager.ensureSession();
        if (!token) {
            window.location.replace('/auth/login/');
            return;
        }

        const headers = {
            'Authorization': `Bearer ${token}`,
            'Accept': 'application/json'
        };
        const companyId = authManager.getTenantContext();
        if (companyId) headers['X-Company-ID'] = String(companyId);
        const res = await fetch('/api/company-verification/status', {
            headers,
            credentials: 'same-origin'
        });
        if (res.status === 401 || res.status === 403) {
            window.location.replace('/auth/login/');
            return;
        }
        if (res.ok) {
            const body = await res.json();
            const data = body.data || body;
            const status = (data.status || data.verificationStatus || '').toUpperCase();
            if (status && status !== 'VERIFIED' && status !== 'APPROVED') {
                localStorage.setItem('hyrr_company_status', status);
                window.location.replace('/onboarding/verification');
            } else if (status === 'VERIFIED' || status === 'APPROVED') {
                localStorage.setItem('hyrr_company_status', 'APPROVED');
            }
        }
    } catch (e) {
        // Fallback safely if endpoint is unreachable
    }
}

// Auto-initialize when DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTopbar);
} else {
    initTopbar();
}

// ==================================================
// UI RENDERING & TEMPLATE
// ==================================================
function renderTopbar() {
    const container = document.getElementById('co-topbar');
    if (!container) return;

    if (container.children.length > 0 && container.querySelector('.co-topbar-left')) {
        return;
    }

    container.innerHTML = `
        <div class="co-topbar-left">
            <button class="co-topbar-toggle-btn" id="co-topbar-sidebar-toggle" aria-label="Toggle navigation menu" title="Toggle Navigation">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
            </button>

            <div class="co-search-bar" role="search">
                <div class="co-search-icon-wrapper">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                </div>
                <input 
                    type="text" 
                    class="co-search-input" 
                    id="co-global-search-input" 
                    placeholder="Search candidates, jobs, applications... (Ctrl+K)" 
                    aria-label="Search candidates, jobs, applications"
                    autocomplete="off"
                >
            </div>
        </div>

        <div class="co-topbar-right">
            <div id="co-company-switcher-container" style="display:inline-flex; align-items:center; margin-right: 8px;"></div>
            <button class="co-topbar-icon-btn" id="co-topbar-notif-btn" type="button" aria-label="Notifications" title="Notifications">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/>
                    <path d="M13.73 21a2 2 0 0 1-3.46 0"/>
                </svg>
                <span class="co-topbar-notif-dot co-notif-badge-dot" id="co-topbar-notif-dot" style="display: none;" aria-hidden="true"></span>
            </button>

            <div class="co-topbar-profile-btn" id="co-topbar-profile-trigger" role="button" tabindex="0" aria-label="User account menu" aria-haspopup="true" aria-expanded="false" title="Owner Profile & Account Settings">
                <div class="co-topbar-avatar" id="co-topbar-user-avatar">CO</div>
            </div>
        </div>
    `;
}

// ==================================================
// USER INFO POPULATION
// ==================================================
function populateUserInfo() {
    const user = topbarApi.getUserFromStorage();
    const avatarEl = document.getElementById('co-topbar-user-avatar');

    if (avatarEl) {
        let initials = user.initials;
        if (!initials || initials === 'CO' || initials === 'BR') {
            const name = user.fullName || user.name || user.email || '';
            const parts = name.trim().split(/\s+/);
            if (parts.length >= 2 && parts[0] && parts[1]) {
                initials = (parts[0][0] + parts[1][0]).toUpperCase();
            } else if (parts.length === 1 && parts[0].length > 0) {
                initials = parts[0].substring(0, 2).toUpperCase();
            } else {
                initials = 'CO';
            }
        }
        avatarEl.textContent = initials;
    }
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Sidebar toggle (for mobile / tablet)
    const toggleBtn = document.getElementById('co-topbar-sidebar-toggle');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', () => {
            window.dispatchEvent(new CustomEvent('co:toggle-sidebar'));
        });
    }

    // Topbar Profile menu toggle
    const profileBtn = document.getElementById('co-topbar-profile-trigger');
    if (profileBtn) {
        profileBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            window.dispatchEvent(new CustomEvent('co:toggle-profile-menu', {
                detail: { source: 'topbar', targetElement: profileBtn }
            }));
        });

        profileBtn.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                profileBtn.click();
            }
        });
    }

    // Topbar Notifications toggle
    const notifBtn = document.getElementById('co-topbar-notif-btn');
    if (notifBtn) {
        notifBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            window.dispatchEvent(new CustomEvent('co:toggle-notifications'));
        });

        notifBtn.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                notifBtn.click();
            }
        });
    }

    // Global shortcut Ctrl+K or Cmd+K to focus search input
    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            const searchInput = document.getElementById('co-global-search-input');
            if (searchInput) searchInput.focus();
        }
    });

    // Global search enter key handling -> route to unified search
    const searchInput = document.getElementById('co-global-search-input');
    if (searchInput) {
        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const query = searchInput.value.trim();
                if (!query) return;
                window.location.href = `/app/user/search/search.html?q=${encodeURIComponent(query)}`;
            }
        });
    }
}
