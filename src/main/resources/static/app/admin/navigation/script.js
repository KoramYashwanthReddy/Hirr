/* ==========================================================================
   NAVIGATION ES MODULE (Sidebar & Topbar)
   ========================================================================== */
import { adminNavigationApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
// authApi

/* --------------------------------------------------------------------------
   0. DYNAMIC NAVIGATION TEMPLATE LOADER
   -------------------------------------------------------------------------- */
export async function loadNavigationTemplates() {
    const sidebar = document.getElementById('admin-sidebar');
    const topbar = document.querySelector('.admin-topbar');

    if (sidebar && (!sidebar.children || sidebar.children.length === 0)) {
        try {
            let res = await fetch('navigation/sidebar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('./navigation/sidebar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('admin/navigation/sidebar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/navigation/sidebar.html').catch(() => null);
            if (res && res.ok) {
                sidebar.innerHTML = await res.text();
            }
        } catch(e) {
            console.warn('Failed to load sidebar.html template:', e);
        }
    }

    if (topbar && (!topbar.children || topbar.children.length === 0)) {
        try {
            let res = await fetch('navigation/topbar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('./navigation/topbar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('admin/navigation/topbar.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/navigation/topbar.html').catch(() => null);
            if (res && res.ok) {
                topbar.innerHTML = await res.text();
            }
        } catch(e) {
            console.warn('Failed to load topbar.html template:', e);
        }
    }
}
window.loadNavigationTemplates = loadNavigationTemplates;

/* --------------------------------------------------------------------------
   1. SIDEBAR TOGGLE & COLLAPSED STATE
   -------------------------------------------------------------------------- */
export function initSidebarToggle() {
    const sidebar = document.getElementById('admin-sidebar');
    const toggleBtn = document.getElementById('btn-toggle-sidebar');
    if (!sidebar || !toggleBtn) return;

    const isCollapsed = localStorage.getItem('hyrr_admin_sidebar_collapsed') === 'true';
    if (isCollapsed) {
        sidebar.classList.add('collapsed');
    }

    const toggleSidebar = () => {
        sidebar.classList.toggle('collapsed');
        const collapsedState = sidebar.classList.contains('collapsed');
        localStorage.setItem('hyrr_admin_sidebar_collapsed', collapsedState);

        setTimeout(() => {
            if (typeof growthChart !== 'undefined' && growthChart && typeof growthChart.resize === 'function') growthChart.resize();
            if (typeof roleChart !== 'undefined' && roleChart && typeof roleChart.resize === 'function') roleChart.resize();
        }, 240);
    };

    toggleBtn.addEventListener('click', toggleSidebar);

    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'b') {
            e.preventDefault();
            toggleSidebar();
        }
    });
}
window.initSidebarToggle = initSidebarToggle;

/* --------------------------------------------------------------------------
   2. SIDEBAR USER PROFILE POPOVER MENU LOGIC
   -------------------------------------------------------------------------- */
window.toggleProfilePopover = function(e) {
    if (e) e.stopPropagation();
    const popover = document.getElementById('admin-profile-popover');
    if (!popover) return;
    const isShown = popover.style.display === 'block';
    popover.style.display = isShown ? 'none' : 'block';
};

window.closeProfilePopover = function() {
    const popover = document.getElementById('admin-profile-popover');
    if (popover) popover.style.display = 'none';
};

document.addEventListener('click', function(e) {
    const popover = document.getElementById('admin-profile-popover');
    const userBtn = document.getElementById('admin-sidebar-user');
    if (popover && popover.style.display === 'block') {
        if (!popover.contains(e.target) && (!userBtn || !userBtn.contains(e.target))) {
            popover.style.display = 'none';
        }
    }
});

window.handlePopoverAction = async function(action) {
    window.closeProfilePopover();
    if (action === 'logout') {
        if (window.showToast) window.showToast("Signing out of Hyrr Admin Console...");
        try {
            await authApi.logout();
        } catch (err) {
            storage.clearAuth();
            window.location.replace('/auth/login/');
        }
    }
};

/* --------------------------------------------------------------------------
   3. DYNAMIC USER PROFILE UPDATER
   -------------------------------------------------------------------------- */
window.updateDynamicUserProfile = function(userObj) {
    let user = userObj;
    if (!user) {
        if (typeof storage !== 'undefined' && typeof storage.getUser === 'function') {
            user = storage.getUser();
        }
    }
    if (!user) {
        try {
            const raw = localStorage.getItem('hyrr_user_data') || 
                        localStorage.getItem('user') || 
                        localStorage.getItem('hyrr_user') || 
                        localStorage.getItem('user_info');
            if (raw) user = JSON.parse(raw);
        } catch(e) {}
    }

    const name = (user && (user.name || user.fullName)) 
        ? (user.name || user.fullName) 
        : (user && user.firstName 
            ? (user.firstName + (user.lastName ? ' ' + user.lastName : '')).trim()
            : (user && user.email ? user.email.split('@')[0] : 'Admin User'));

    const email = (user && user.email) ? user.email : '';
    
    let displayRole = 'ADMINISTRATOR';
    if (user && user.role) {
        const r = String(user.role).toUpperCase();
        if (r.includes('SUPER')) {
            displayRole = 'SUPER ADMINISTRATOR';
        } else {
            displayRole = 'ADMINISTRATOR';
        }
    }

    const firstName = (user && user.firstName) ? user.firstName : name.split(' ')[0];

    let initials = 'A';
    if (name && name !== 'Admin' && name !== 'Admin User' && name !== 'User') {
        const parts = name.trim().split(/s+/);
        if (parts.length >= 2) {
            initials = (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
        } else if (parts.length === 1 && parts[0].length >= 2) {
            initials = parts[0].substring(0, 2).toUpperCase();
        }
    } else if (email && email.includes('@')) {
        initials = email.substring(0, 2).toUpperCase();
    }

    const nameHeaderEl = document.getElementById('admin-user-firstname');
    if (nameHeaderEl) nameHeaderEl.textContent = firstName;

    const sbAvatar = document.getElementById('sidebar-user-avatar');
    const sbName = document.getElementById('sidebar-user-name');
    const sbRole = document.getElementById('sidebar-user-role');

    if (sbAvatar) {
        sbAvatar.innerHTML = `${initials}<span class="user-status-online"></span>`;
    }
    if (sbName) {
        sbName.textContent = name;
    }
    if (sbRole) {
        sbRole.textContent = displayRole;
    }

    const popAvatar = document.querySelector('#admin-profile-popover .profile-popover-avatar');
    const popName = document.getElementById('popover-user-name');
    const popSub = document.getElementById('popover-user-sub');

    if (popAvatar) popAvatar.textContent = initials;
    if (popName) popName.textContent = name;
    if (popSub) popSub.textContent = displayRole;
};

/* --------------------------------------------------------------------------
   4. GLOBAL SEARCH BAR & POPOVER LOGIC
   -------------------------------------------------------------------------- */
export function initGlobalSearch() {
    const input = document.getElementById('admin-global-search');
    const popover = document.getElementById('global-search-popover');
    if (!input || !popover) return;

    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            input.focus();
            input.select();
        }
    });

    const searchableItems = [
        { title: 'Dashboard', sub: 'Main overview metrics & growth trends', view: 'dashboard', category: 'Pages' },
        { title: 'User Management', sub: 'Manage MNC enterprise users & roles', view: 'users', category: 'Pages' },
        { title: 'Company Management', sub: 'Manage registered tenant enterprise companies', view: 'companies', category: 'Pages' },
        { title: 'Applications Audit', sub: 'Audit recruitment applications pipeline', view: 'applications', category: 'Pages' },
        { title: 'Interviews Audit', sub: 'Monitor interview sessions & evaluation scores', view: 'interviews', category: 'Pages' },
        { title: 'Automation Engine', sub: 'Create & execute automated workflow rules', view: 'automations', category: 'Pages' },
        { title: 'Reports & Analytics', sub: 'Export platform activity & business metrics', view: 'reports', category: 'Pages' },
        { title: 'Billing & Subscriptions', sub: 'Manage tier subscriptions & invoices', view: 'billing', category: 'Pages' },
        { title: 'Roles & Permissions', sub: 'Configure RBAC permission matrix', view: 'roles-permissions', category: 'Pages' },
        { title: 'Feature Management', sub: 'Toggle feature flags & beta capabilities', view: 'features', category: 'Pages' },
        { title: 'System Health', sub: 'Monitor database, microservices & latency', view: 'system-health', category: 'Pages' },
        { title: 'Security Center', sub: 'Audit security vulnerabilities & active sessions', view: 'security', category: 'Pages' },
        { title: 'System Settings', sub: 'Platform branding, SMTP, & authentication config', view: 'settings', category: 'Pages' },
        { title: 'Audit Logs', sub: 'Search system audit event logs', view: 'audit-logs', category: 'Pages' },
        { title: 'API Documentation', sub: 'Interactive REST API sandbox & cURL docs', view: 'api-docs', category: 'Pages' },
        { title: 'Integrations', sub: 'Connect Slack, Zoom, Gmail, Jira, & Webhooks', view: 'integrations', category: 'Pages' },
        { title: 'Support & Feedback', sub: 'Support tickets, Knowledge Base, & live chat', view: 'support', category: 'Pages' },
        { title: 'Communications', sub: 'Broadcast announcements & message outbox', view: 'communications', category: 'Pages' }
    ];

    input.addEventListener('input', () => {
        const val = input.value.trim().toLowerCase();
        if (!val) {
            popover.style.display = 'none';
            popover.innerHTML = '';
            return;
        }

        const matches = searchableItems.filter(item => 
            item.title.toLowerCase().includes(val) || 
            item.sub.toLowerCase().includes(val) || 
            item.category.toLowerCase().includes(val)
        );

        if (matches.length === 0) {
            popover.innerHTML = `<div class="search-no-results">No matching sections found for "${input.value}"</div>`;
        } else {
            popover.innerHTML = matches.slice(0, 6).map(item => `
                <div class="search-result-item" data-view="${item.view}">
                    <div class="search-result-left">
                        <span class="search-category-badge">${item.category}</span>
                        <div class="search-title">${item.title}</div>
                        <div class="search-sub">${item.sub}</div>
                    </div>
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
                </div>
            `).join('');

            popover.querySelectorAll('.search-result-item').forEach(el => {
                el.addEventListener('click', () => {
                    const targetView = el.getAttribute('data-view');
                    if (targetView && typeof window.switchAdminView === 'function') {
                        window.switchAdminView(targetView);
                    }
                    popover.style.display = 'none';
                    input.value = '';
                });
            });
        }
        popover.style.display = 'block';
    });

    document.addEventListener('click', (e) => {
        if (!input.contains(e.target) && !popover.contains(e.target)) {
            popover.style.display = 'none';
        }
    });
}
window.initGlobalSearch = initGlobalSearch;


/* --------------------------------------------------------------------------
   5. NAVIGATION LINK EVENT DELEGATION & CLICK HANDLERS
   -------------------------------------------------------------------------- */
export function initNavClickHandlers() {
    document.addEventListener('click', (e) => {
        // Handle Sidebar Navigation Links (.admin-nav-item)
        const navLink = e.target.closest('.admin-nav-item');
        if (navLink) {
            e.preventDefault();
            const targetView = navLink.getAttribute('data-view');
            if (targetView && typeof window.switchAdminView === 'function') {
                window.switchAdminView(targetView);
            }
        }

        // Handle Logout Button (#btn-admin-logout)
        const logoutBtn = e.target.closest('#btn-admin-logout');
        if (logoutBtn) {
            e.preventDefault();
            if (window.showToast) window.showToast("Signing out of Hyrr Admin Console...");
            setTimeout(async () => {
                try {
                    await authApi.logout();
                } catch (err) {
                    storage.clearAuth();
                    window.location.replace('/auth/login/');
                }
            }, 200);
        }
    });
}
window.initNavClickHandlers = initNavClickHandlers;

// Immediate or DOMContentLoaded Module Initializer
async function initNavigationModule() {
    await loadNavigationTemplates();
    initSidebarToggle();
    initGlobalSearch();
    initNavClickHandlers();
    window.updateDynamicUserProfile();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initNavigationModule);
} else {
    initNavigationModule();
}
