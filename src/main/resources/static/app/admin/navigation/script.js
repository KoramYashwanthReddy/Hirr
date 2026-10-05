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
    initGlobalSearch();
    initSidebarToggle();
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
let globalSearchInitialized = false;

export function initGlobalSearch() {
    if (globalSearchInitialized) return;
    globalSearchInitialized = true;

    let selectedCategory = 'ALL';
    let currentResults = [];
    let selectedIndex = -1;
    let debounceTimer = null;

    const navPages = [
        { title: 'Dashboard', sub: 'Main overview metrics & growth trends', view: 'dashboard', category: 'NAVIGATION', badge: 'Page', icon: 'home' },
        { title: 'User Management', sub: 'Manage MNC enterprise users & roles', view: 'users', category: 'NAVIGATION', badge: 'Page', icon: 'user' },
        { title: 'Company Management', sub: 'Manage registered tenant enterprise companies', view: 'companies', category: 'NAVIGATION', badge: 'Page', icon: 'building' },
        { title: 'Applications Audit', sub: 'Audit recruitment applications pipeline', view: 'applications', category: 'NAVIGATION', badge: 'Page', icon: 'file-text' },
        { title: 'Interviews Audit', sub: 'Monitor interview sessions & evaluation scores', view: 'interviews', category: 'NAVIGATION', badge: 'Page', icon: 'calendar' },
        { title: 'Automation Engine', sub: 'Create & execute automated workflow rules', view: 'automations', category: 'NAVIGATION', badge: 'Page', icon: 'zap' },
        { title: 'Reports & Analytics', sub: 'Export platform activity & business metrics', view: 'reports', category: 'NAVIGATION', badge: 'Page', icon: 'bar-chart' },
        { title: 'Billing & Subscriptions', sub: 'Manage tier subscriptions & invoices', view: 'billing', category: 'NAVIGATION', badge: 'Page', icon: 'credit-card' },
        { title: 'Roles & Permissions', sub: 'Configure RBAC permission matrix', view: 'roles-permissions', category: 'NAVIGATION', badge: 'Page', icon: 'shield' },
        { title: 'Feature Management', sub: 'Toggle feature flags & beta capabilities', view: 'features', category: 'NAVIGATION', badge: 'Page', icon: 'toggle-right' },
        { title: 'System Health', sub: 'Monitor database, microservices & latency', view: 'system-health', category: 'NAVIGATION', badge: 'Page', icon: 'cpu' },
        { title: 'Security Center', sub: 'Audit security vulnerabilities & active sessions', view: 'security', category: 'NAVIGATION', badge: 'Page', icon: 'lock' },
        { title: 'System Settings', sub: 'Platform branding, SMTP, & authentication config', view: 'settings', category: 'NAVIGATION', badge: 'Page', icon: 'sliders' },
        { title: 'Audit Logs', sub: 'Search system audit event logs', view: 'audit-logs', category: 'NAVIGATION', badge: 'Page', icon: 'list' },
        { title: 'API Documentation', sub: 'Interactive REST API sandbox & cURL docs', view: 'api-docs', category: 'NAVIGATION', badge: 'Page', icon: 'code' },
        { title: 'Integrations', sub: 'Connect Slack, Zoom, Gmail, Jira, & Webhooks', view: 'integrations', category: 'NAVIGATION', badge: 'Page', icon: 'grid' },
        { title: 'Support & Feedback', sub: 'Support tickets, Knowledge Base, & live chat', view: 'support', category: 'NAVIGATION', badge: 'Page', icon: 'help-circle' },
        { title: 'Communications', sub: 'Broadcast announcements & message outbox', view: 'communications', category: 'NAVIGATION', badge: 'Page', icon: 'message-square' }
    ];

    const sampleUsers = [
        { title: 'Koram Charanya', sub: 'koramcharanya@gmail.com • Role: SUPER_ADMIN • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '1' },
        { title: 'Yashwanth Reddy', sub: 'yashwanthkoram@gmail.com • Role: ADMIN • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '2' },
        { title: 'Seminar Account', sub: 'seminar.ncs@gmail.com • Role: USER • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '3' },
        { title: 'Rahul V', sub: 'rahul.v@technova.com • Role: RECRUITER • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '4' },
        { title: 'Ananya Sharma', sub: 'ananya.s@acmecorp.com • Role: HR_MANAGER • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '5' },
        { title: 'Priya Patel', sub: 'priya.p@cloudpulse.io • Role: RECRUITER • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '6' },
        { title: 'David Miller', sub: 'david.m@cyberdyne.com • Role: ADMIN • Status: Suspended', view: 'users', category: 'USERS', badge: 'Suspended', targetId: '7' },
        { title: 'Vikram Singh', sub: 'vikram.singh@apexglobal.com • Role: USER • Status: Active', view: 'users', category: 'USERS', badge: 'Active', targetId: '8' }
    ];

    const sampleApps = [
        { title: 'Senior Full Stack Java Engineer', sub: 'Candidate: Koram Charanya • TechNova Solutions • Stage: TECHNICAL_INTERVIEW', view: 'applications', category: 'APPLICATIONS', badge: 'In Review', targetId: 'app-101' },
        { title: 'Frontend React Architect', sub: 'Candidate: Yashwanth Reddy • Acme Corporation • Stage: SCREENING', view: 'applications', category: 'APPLICATIONS', badge: 'Applied', targetId: 'app-102' },
        { title: 'DevOps Lead Engineer', sub: 'Candidate: Rahul V • CloudPulse Inc • Stage: OFFER_EXTENDED', view: 'applications', category: 'APPLICATIONS', badge: 'Offer', targetId: 'app-103' },
        { title: 'AI / Machine Learning Specialist', sub: 'Candidate: Ananya Sharma • TechNova Solutions • Stage: FINAL_ROUND', view: 'applications', category: 'APPLICATIONS', badge: 'In Review', targetId: 'app-104' },
        { title: 'Lead Product UI/UX Designer', sub: 'Candidate: Priya Patel • Apex Global • Stage: IN_REVIEW', view: 'applications', category: 'APPLICATIONS', badge: 'Applied', targetId: 'app-105' }
    ];

    const sampleInterviews = [
        { title: 'Technical Interview — Round 2', sub: 'Candidate: Koram Charanya • Scheduled: Today 3:00 PM • Panelist: Alex Rivera', view: 'interviews', category: 'INTERVIEWS', badge: 'Scheduled', targetId: 'int-201' },
        { title: 'System Architecture Evaluation', sub: 'Candidate: Yashwanth Reddy • Status: PASSED • Score: 94/100', view: 'interviews', category: 'INTERVIEWS', badge: 'Completed', targetId: 'int-202' },
        { title: 'Behavioral & Leadership Assessment', sub: 'Candidate: Ananya Sharma • Scheduled: Tomorrow 11:00 AM', view: 'interviews', category: 'INTERVIEWS', badge: 'Scheduled', targetId: 'int-203' },
        { title: 'Live Algorithms & Data Structures', sub: 'Candidate: David Miller • Status: PASSED • Score: 98/100', view: 'interviews', category: 'INTERVIEWS', badge: 'Completed', targetId: 'int-204' }
    ];

    const sampleCompanies = [
        { title: 'TechNova Solutions', sub: 'Enterprise Tenant • 250 Employees • Domain: technova.com', view: 'companies', category: 'COMPANIES', badge: 'Verified', targetId: 'cmp-1' },
        { title: 'Acme Corporation', sub: 'MNC Enterprise • 1,200 Employees • Domain: acmecorp.com', view: 'companies', category: 'COMPANIES', badge: 'Verified', targetId: 'cmp-2' },
        { title: 'CloudPulse Inc', sub: 'Growth Tier • 85 Employees • Domain: cloudpulse.io', view: 'companies', category: 'COMPANIES', badge: 'Verified', targetId: 'cmp-3' },
        { title: 'Cyberdyne Systems', sub: 'Enterprise Client • 500 Employees • Domain: cyberdyne.com', view: 'companies', category: 'COMPANIES', badge: 'Verified', targetId: 'cmp-4' },
        { title: 'Apex Global Logistics', sub: 'Enterprise Tenant • 3,400 Employees • Domain: apexglobal.com', view: 'companies', category: 'COMPANIES', badge: 'Verified', targetId: 'cmp-5' }
    ];

    const sampleSubscriptions = [
        { title: 'TechNova Solutions — Enterprise Plan', sub: 'Sub ID: CMP-001 • $499.00 / month • Auto-renew: On', view: 'billing', category: 'BILLING', badge: 'Enterprise', targetId: 'CMP-001' },
        { title: 'Acme Corporation — Pro Scale Tier', sub: 'Sub ID: CMP-002 • $199.00 / month • Auto-renew: On', view: 'billing', category: 'BILLING', badge: 'Pro', targetId: 'CMP-002' },
        { title: 'CloudPulse Inc — Growth Plan', sub: 'Sub ID: CMP-003 • $299.00 / month • Auto-renew: On', view: 'billing', category: 'BILLING', badge: 'Growth', targetId: 'CMP-003' },
        { title: 'Cyberdyne Systems — Enterprise Annual', sub: 'Sub ID: CMP-004 • $999.00 / month • Auto-renew: On', view: 'billing', category: 'BILLING', badge: 'Enterprise', targetId: 'CMP-004' }
    ];

    const sampleLogs = [
        { title: 'INVITATION_CREATED', sub: 'Invited candidate koramcharanya@gmail.com • 23 hrs ago', view: 'audit-logs', category: 'LOGS', badge: 'Audit Log', targetId: 'log-1' },
        { title: 'REPORT_EXPORTED', sub: 'Exported platform summary report • 2 days ago', view: 'audit-logs', category: 'LOGS', badge: 'Audit Log', targetId: 'log-2' },
        { title: 'ROLE_PERMISSION_UPDATED', sub: 'Granted RECRUITER role to rahul.v@technova.com • 3 days ago', view: 'audit-logs', category: 'LOGS', badge: 'Audit Log', targetId: 'log-3' },
        { title: 'FEATURE_FLAG_TOGGLED', sub: 'Enabled "AI Resume Screener v2" flag • 4 days ago', view: 'audit-logs', category: 'LOGS', badge: 'Audit Log', targetId: 'log-4' },
        { title: 'SECURITY_ALERT', sub: 'Failed login attempt from IP 192.168.1.45 • 5 days ago', view: 'audit-logs', category: 'LOGS', badge: 'Audit Log', targetId: 'log-5' }
    ];

    function getSearchElements() {
        const input = document.getElementById('admin-global-search');
        const popover = document.getElementById('global-search-popover');
        return { input, popover };
    }

    function getCategoryColor(cat) {
        switch (cat) {
            case 'USERS': return 'blue';
            case 'APPLICATIONS': return 'green';
            case 'INTERVIEWS': return 'orange';
            case 'COMPANIES': return 'teal';
            case 'BILLING': return 'purple';
            case 'LOGS': return 'gray';
            default: return 'indigo';
        }
    }

    function getCategoryLabel(cat) {
        switch (cat) {
            case 'ALL': return 'All Categories';
            case 'NAVIGATION': return 'Pages & Views';
            case 'USERS': return 'User Accounts';
            case 'APPLICATIONS': return 'Applications';
            case 'INTERVIEWS': return 'Interviews';
            case 'COMPANIES': return 'Companies';
            case 'BILLING': return 'Billing & Subscriptions';
            case 'LOGS': return 'Audit Logs';
            default: return cat;
        }
    }

    function getCategoryIconSvg(cat) {
        switch (cat) {
            case 'NAVIGATION':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="9" y1="3" x2="9" y2="21"/></svg>`;
            case 'USERS':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>`;
            case 'APPLICATIONS':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>`;
            case 'INTERVIEWS':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`;
            case 'COMPANIES':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="2" width="16" height="20" rx="2" ry="2"/><path d="M9 22v-4h6v4"/><line x1="8" y1="6" x2="8.01" y2="6"/><line x1="12" y1="6" x2="12.01" y2="6"/><line x1="16" y1="6" x2="16.01" y2="6"/></svg>`;
            case 'BILLING':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>`;
            case 'LOGS':
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/></svg>`;
            default:
                return `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`;
        }
    }

    function cleanBadgeLabel(badge, category) {
        if (category === 'NAVIGATION') return 'PAGE';
        if (category === 'USERS') return 'USER';
        if (category === 'APPLICATIONS') return 'APP';
        if (category === 'INTERVIEWS') return 'INTERVIEW';
        if (category === 'COMPANIES') return 'COMPANY';
        if (category === 'BILLING') return 'BILLING';
        if (category === 'LOGS') return 'LOG';
        let text = String(badge || category || 'PAGE').replace(/[^\w\s-]/g, '').trim();
        return text.toUpperCase() || 'ITEM';
    }

    function parseSearchPrefix(inputVal) {
        let q = inputVal.trim();
        let cat = selectedCategory;

        if (q.startsWith('@user') || q.startsWith('@users')) {
            cat = 'USERS';
            q = q.replace(/^@users?\s*/i, '');
        } else if (q.startsWith('@app') || q.startsWith('@apps') || q.startsWith('@application')) {
            cat = 'APPLICATIONS';
            q = q.replace(/^@(apps?|applications?)\s*/i, '');
        } else if (q.startsWith('@int') || q.startsWith('@interview') || q.startsWith('@interviews')) {
            cat = 'INTERVIEWS';
            q = q.replace(/^@(int|interviews?)\s*/i, '');
        } else if (q.startsWith('@comp') || q.startsWith('@company') || q.startsWith('@companies')) {
            cat = 'COMPANIES';
            q = q.replace(/^@(comp|compan(y|ies))\s*/i, '');
        } else if (q.startsWith('@bill') || q.startsWith('@billing') || q.startsWith('@subscription')) {
            cat = 'BILLING';
            q = q.replace(/^@(bill|billing|subscriptions?)\s*/i, '');
        } else if (q.startsWith('@log') || q.startsWith('@logs') || q.startsWith('@audit')) {
            cat = 'LOGS';
            q = q.replace(/^@(logs?|audit)\s*/i, '');
        } else if (q.startsWith('@page') || q.startsWith('@pages') || q.startsWith('@view')) {
            cat = 'NAVIGATION';
            q = q.replace(/^@(pages?|views?)\s*/i, '');
        }

        return { query: q.toLowerCase(), category: cat };
    }

    function computeLocalMatches(searchVal) {
        const allLocal = [
            ...navPages,
            ...sampleUsers,
            ...sampleApps,
            ...sampleInterviews,
            ...sampleCompanies,
            ...sampleSubscriptions,
            ...sampleLogs
        ];

        return allLocal.filter(item => {
            if (!searchVal) return true;
            return item.title.toLowerCase().includes(searchVal) || 
                   item.sub.toLowerCase().includes(searchVal) ||
                   item.category.toLowerCase().includes(searchVal);
        });
    }

    async function renderPopover() {
        const { input, popover } = getSearchElements();
        if (!input || !popover) return;

        const rawVal = input.value;
        const { query: val, category: parsedCat } = parseSearchPrefix(rawVal);
        if (parsedCat !== selectedCategory) {
            selectedCategory = parsedCat;
        }

        // FREQUENTLY USED CARDS
        const freqCards = [
            {
                title: 'Dashboard',
                sub: 'KPIs & Live Telemetry',
                view: 'dashboard',
                icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/></svg>`,
                bg: '#3B82F6',
                badge: '⌘1',
                badgeClass: 'shortcut',
                category: 'NAVIGATION'
            },
            {
                title: 'Automation',
                sub: 'Active Workflow Rules',
                view: 'automations',
                icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/></svg>`,
                bg: '#F97316',
                badge: '3.8k',
                badgeClass: 'metric-orange',
                category: 'NAVIGATION'
            },
            {
                title: 'Interviews',
                sub: 'Sync & Scorecards',
                view: 'interviews',
                icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`,
                bg: '#EC4899',
                badge: '42',
                badgeClass: 'metric-pink',
                category: 'INTERVIEWS'
            },
            {
                title: 'Users & Roles',
                sub: '17 Total Accounts',
                view: 'users',
                icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>`,
                bg: '#0EA5E9',
                badge: '⌘4',
                badgeClass: 'shortcut',
                category: 'USERS'
            }
        ];

        // ENTERPRISE MODULES & TOOLS CARDS
        const moduleCards = [
            {
                title: 'Applications Audit',
                sub: 'Pipeline screening & scores',
                view: 'applications',
                iconBg: '#ECFDF5',
                iconColor: '#059669',
                badge: 'AUDIT',
                badgeClass: 'audit',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>`,
                category: 'APPLICATIONS',
                tabGroup: 'CORE'
            },
            {
                title: 'Company Mgmt',
                sub: 'Tenant accounts & entities',
                view: 'companies',
                iconBg: '#EFF6FF',
                iconColor: '#2563EB',
                badge: 'CORE',
                badgeClass: 'core',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="2" width="16" height="20" rx="2" ry="2"/><path d="M9 22v-4h6v4"/><line x1="8" y1="6" x2="8.01" y2="6"/><line x1="12" y1="6" x2="12.01" y2="6"/><line x1="16" y1="6" x2="16.01" y2="6"/></svg>`,
                category: 'COMPANIES',
                tabGroup: 'CORE'
            },
            {
                title: 'System Logs',
                sub: 'Audit trails & events',
                view: 'audit-logs',
                iconBg: '#EEF2FF',
                iconColor: '#4F46E5',
                badge: 'LIVE',
                badgeClass: 'live',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>`,
                category: 'LOGS',
                tabGroup: 'AUDITS'
            },
            {
                title: 'Billing & Invoices',
                sub: 'Subscriptions & usage',
                view: 'billing',
                iconBg: '#ECFDF5',
                iconColor: '#059669',
                badge: 'SAAS',
                badgeClass: 'saas',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>`,
                category: 'BILLING',
                tabGroup: 'CORE'
            },
            {
                title: 'API & Webhooks',
                sub: 'Tokens & 24ms endpoints',
                view: 'api-docs',
                iconBg: '#F5F3FF',
                iconColor: '#7C3AED',
                badge: 'OPS',
                badgeClass: 'ops',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>`,
                category: 'NAVIGATION',
                tabGroup: 'SETTINGS'
            },
            {
                title: 'Access & Security',
                sub: 'SAML 2.0 & RBAC policies',
                view: 'security',
                iconBg: '#FEF2F2',
                iconColor: '#DC2626',
                badge: 'SSO',
                badgeClass: 'sso',
                iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>`,
                category: 'NAVIGATION',
                tabGroup: 'ADMIN'
            }
        ];

        // If search input is EMPTY, render the Launchpad Grid View!
        if (!val) {
            let activeTab = selectedCategory || 'ALL';
            
            let filteredModules = moduleCards;
            if (activeTab === 'CORE') {
                filteredModules = moduleCards.filter(m => m.tabGroup === 'CORE' || m.category === 'COMPANIES' || m.category === 'APPLICATIONS');
            } else if (activeTab === 'ADMIN') {
                filteredModules = moduleCards.filter(m => m.tabGroup === 'ADMIN' || m.view === 'security' || m.view === 'roles-permissions');
            } else if (activeTab === 'AUDITS') {
                filteredModules = moduleCards.filter(m => m.tabGroup === 'AUDITS' || m.category === 'LOGS' || m.view === 'applications');
            } else if (activeTab === 'SETTINGS') {
                filteredModules = moduleCards.filter(m => m.tabGroup === 'SETTINGS' || m.view === 'settings' || m.view === 'api-docs');
            }

            const allLaunchpadItems = [...freqCards, ...filteredModules];
            currentResults = allLaunchpadItems;
            if (selectedIndex < 0 || selectedIndex >= currentResults.length) {
                selectedIndex = 0;
            }

            popover.innerHTML = `
                <div class="lp-top-bar">
                    <div class="lp-tabs-group">
                        <button type="button" class="lp-tab-pill ${activeTab === 'ALL' ? 'active' : ''}" data-cat="ALL">All Apps</button>
                        <button type="button" class="lp-tab-pill ${activeTab === 'CORE' ? 'active' : ''}" data-cat="CORE">Core Modules</button>
                        <button type="button" class="lp-tab-pill ${activeTab === 'ADMIN' ? 'active' : ''}" data-cat="ADMIN">Admin Tools</button>
                        <button type="button" class="lp-tab-pill ${activeTab === 'AUDITS' ? 'active' : ''}" data-cat="AUDITS">Data Audits</button>
                        <button type="button" class="lp-tab-pill ${activeTab === 'SETTINGS' ? 'active' : ''}" data-cat="SETTINGS">Settings</button>
                    </div>
                    <div class="lp-workspace-badge">
                        <span class="lp-dot-green"></span>
                        <span>24 Workspaces</span>
                    </div>
                </div>

                <div class="lp-section-header">
                    <span>⭐ FREQUENTLY USED</span>
                    <span class="lp-section-header-meta">Press <kbd style="background:#F1F5F9; border:1px solid #CBD5E1; padding:1px 5px; border-radius:4px; font-size:0.65rem;">1-4</kbd> to launch</span>
                </div>

                <div class="lp-freq-grid">
                    ${freqCards.map((c, idx) => `
                        <div class="lp-freq-card ${selectedIndex === idx ? 'selected' : ''}" data-idx="${idx}">
                            <div class="lp-card-top">
                                <div class="lp-card-icon-box" style="background:${c.bg};">
                                    ${c.icon}
                                </div>
                                <span class="lp-card-badge ${c.badgeClass}">${c.badge}</span>
                            </div>
                            <div class="lp-card-body">
                                <div class="lp-card-title">${c.title}</div>
                                <div class="lp-card-sub">${c.sub}</div>
                            </div>
                        </div>
                    `).join('')}
                </div>

                <div class="lp-section-header">
                    <span>ENTERPRISE MODULES & TOOLS</span>
                    <span class="lp-section-header-meta">All registered tenant modules</span>
                </div>

                <div class="lp-modules-grid">
                    ${filteredModules.map((m, idx) => {
                        const globalIdx = freqCards.length + idx;
                        return `
                            <div class="lp-module-card ${selectedIndex === globalIdx ? 'selected' : ''}" data-idx="${globalIdx}">
                                <div class="lp-module-left">
                                    <div class="lp-module-icon" style="background:${m.iconBg}; color:${m.iconColor}; border-color:${m.iconBorder || 'transparent'};">
                                        ${m.iconSvg}
                                    </div>
                                    <div class="lp-module-text">
                                        <div class="lp-module-title">${m.title}</div>
                                        <div class="lp-module-sub">${m.sub}</div>
                                    </div>
                                </div>
                                <span class="lp-module-badge ${m.badgeClass}">${m.badge}</span>
                            </div>
                        `;
                    }).join('')}
                </div>

                <div class="lp-footer-bar">
                    <div class="lp-hints-left">
                        <span class="lp-hint-item"><kbd>↑</kbd><kbd>↓</kbd><kbd>←</kbd><kbd>→</kbd> Grid Navigate</span>
                        <span class="lp-hint-item"><kbd>↵ Enter</kbd> Open App</span>
                        <span class="lp-hint-item"><kbd>ESC</kbd> Close</span>
                    </div>
                    <div class="lp-status-right">
                        <span class="lp-ready-dot"></span>
                        <span>Launchpad Ready</span>
                    </div>
                </div>
            `;

            popover.style.display = 'block';
            bindResultEvents();
            return;
        }

        // IF QUERY IS NOT EMPTY, perform filtered search search view!
        let apiResults = null;
        if (typeof window.adminNavigationApi !== 'undefined' && typeof window.adminNavigationApi.getGlobalSearchResults === 'function') {
            try {
                apiResults = await window.adminNavigationApi.getGlobalSearchResults(val, selectedCategory);
            } catch (err) {
                console.warn('Backend search API error, falling back to local dataset:', err);
            }
        }

        let allItems = [];
        let counts = {
            ALL: 0,
            NAVIGATION: 0,
            USERS: 0,
            APPLICATIONS: 0,
            INTERVIEWS: 0,
            COMPANIES: 0,
            BILLING: 0,
            LOGS: 0
        };

        if (apiResults && apiResults.categoryGroups && apiResults.categoryGroups.length > 0) {
            apiResults.categoryGroups.forEach(group => {
                const catName = group.category;
                const cnt = group.count || (group.items ? group.items.length : 0);
                if (counts.hasOwnProperty(catName)) {
                    counts[catName] = cnt;
                }
                counts.ALL += cnt;

                if (group.items) {
                    group.items.forEach(it => {
                        allItems.push({
                            title: it.title,
                            sub: it.subtitle || it.type,
                            view: it.targetView || 'dashboard',
                            category: group.category,
                            badge: it.badge || it.type,
                            targetId: it.targetId
                        });
                    });
                }
            });
        }

        if (allItems.length === 0) {
            const matches = computeLocalMatches(val);
            counts = {
                ALL: matches.length,
                NAVIGATION: matches.filter(m => m.category === 'NAVIGATION').length,
                USERS: matches.filter(m => m.category === 'USERS').length,
                APPLICATIONS: matches.filter(m => m.category === 'APPLICATIONS').length,
                INTERVIEWS: matches.filter(m => m.category === 'INTERVIEWS').length,
                COMPANIES: matches.filter(m => m.category === 'COMPANIES').length,
                BILLING: matches.filter(m => m.category === 'BILLING').length,
                LOGS: matches.filter(m => m.category === 'LOGS').length
            };
            allItems = matches;
        }

        const categories = [
            { id: 'ALL', label: 'All', count: counts.ALL },
            { id: 'NAVIGATION', label: 'Pages', count: counts.NAVIGATION },
            { id: 'USERS', label: 'Users', count: counts.USERS },
            { id: 'APPLICATIONS', label: 'Apps', count: counts.APPLICATIONS },
            { id: 'INTERVIEWS', label: 'Interviews', count: counts.INTERVIEWS },
            { id: 'COMPANIES', label: 'Companies', count: counts.COMPANIES },
            { id: 'BILLING', label: 'Billing', count: counts.BILLING },
            { id: 'LOGS', label: 'Logs', count: counts.LOGS }
        ];

        const chipsHtml = `
            <div class="search-chip-bar">
                ${categories.map(c => `
                    <button type="button" class="search-chip ${selectedCategory === c.id ? 'active' : ''}" data-cat="${c.id}">
                        <span>${c.label}</span>
                        <span class="chip-count">(${c.count})</span>
                    </button>
                `).join('')}
            </div>
        `;

        let displayItems = [];
        if (selectedCategory === 'ALL') {
            displayItems = allItems;
        } else {
            displayItems = allItems.filter(item => item.category === selectedCategory);
        }

        currentResults = displayItems;
        selectedIndex = displayItems.length > 0 ? 0 : -1;

        let groupHeaderTitle = `MATCHING RESULTS (${displayItems.length})`;
        let groupHeaderMeta = `Filter: ${getCategoryLabel(selectedCategory)}`;

        if (displayItems.length === 0) {
            popover.innerHTML = `
                ${chipsHtml}
                <div class="search-no-results">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <div>No search results found for "<strong>${escapeHtml(val)}</strong>"</div>
                    <div style="font-size:0.75rem; color:#94A3B8; margin-top:4px;">Filter: ${getCategoryLabel(selectedCategory)}. Try selecting another category tab or clearing search.</div>
                </div>
            `;
        } else {
            popover.innerHTML = `
                ${chipsHtml}
                <div class="search-group-header">
                    <span>${groupHeaderTitle}</span>
                    <span style="font-weight:500; text-transform:none; color:#64748B;">${groupHeaderMeta}</span>
                </div>
                <div class="search-results-list">
                    ${displayItems.map((item, idx) => `
                        <div class="search-result-item ${selectedIndex === idx ? 'selected' : ''}" data-idx="${idx}">
                            <div class="search-result-left">
                                <div class="search-icon-box ${getCategoryColor(item.category)}">
                                    ${getCategoryIconSvg(item.category)}
                                </div>
                                <div class="search-result-text">
                                    <div class="search-title">${highlightMatch(item.title, val)}</div>
                                    <div class="search-sub">${escapeHtml(item.sub)}</div>
                                </div>
                            </div>
                            <div class="search-result-right">
                                <span class="search-category-badge ${getCategoryColor(item.category)}">${cleanBadgeLabel(item.badge, item.category)}</span>
                                <svg class="search-arrow" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"/></svg>
                            </div>
                        </div>
                    `).join('')}
                </div>
                <div class="search-footer-hints">
                    <div class="search-footer-hints-group">
                        <span><kbd>↑</kbd><kbd>↓</kbd> Navigate</span>
                        <span><kbd>↵</kbd> Select</span>
                        <span><kbd>ESC</kbd> Dismiss</span>
                    </div>
                    <span><kbd>@</kbd> Category Filter</span>
                </div>
            `;
        }

        popover.style.display = 'block';
        bindResultEvents();
    }

    function highlightMatch(text, q) {
        if (!q) return escapeHtml(text);
        const idx = text.toLowerCase().indexOf(q.toLowerCase());
        if (idx === -1) return escapeHtml(text);
        const before = escapeHtml(text.substring(0, idx));
        const match = escapeHtml(text.substring(idx, idx + q.length));
        const after = escapeHtml(text.substring(idx + q.length));
        return `${before}<mark class="search-highlight">${match}</mark>${after}`;
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }

    function executeSelection(idx) {
        if (idx < 0 || idx >= currentResults.length) return;
        const item = currentResults[idx];
        if (!item) return;

        if (item.view && typeof window.switchAdminView === 'function') {
            window.switchAdminView(item.view);
        }

        if (item.category === 'USERS' && item.targetId && typeof window.openUmViewModal === 'function') {
            setTimeout(() => window.openUmViewModal(item.targetId), 200);
        } else if (item.category === 'BILLING' && item.targetId && typeof window.openBsViewSubscriptionModal === 'function') {
            setTimeout(() => window.openBsViewSubscriptionModal(item.targetId), 200);
        }

        const { input, popover } = getSearchElements();
        if (popover) popover.style.display = 'none';
        if (input) input.value = '';
    }

    function bindResultEvents() {
        const { popover } = getSearchElements();
        if (!popover) return;

        popover.querySelectorAll('.lp-tab-pill, .search-chip').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                selectedCategory = btn.getAttribute('data-cat');
                renderPopover();
            });
        });

        popover.querySelectorAll('.lp-freq-card, .lp-module-card, .search-result-item').forEach(el => {
            el.addEventListener('click', (e) => {
                e.stopPropagation();
                const idx = parseInt(el.getAttribute('data-idx'), 10);
                executeSelection(idx);
            });
        });
    }

    // Document-level delegated listeners
    document.addEventListener('input', (e) => {
        if (e.target && e.target.id === 'admin-global-search') {
            if (debounceTimer) clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                renderPopover();
            }, 100);
        }
    });

    document.addEventListener('focusin', (e) => {
        if (e.target && e.target.id === 'admin-global-search') {
            renderPopover();
        }
    });

    document.addEventListener('keydown', (e) => {
        const { input, popover } = getSearchElements();

        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            if (input) {
                input.focus();
                renderPopover();
            }
        } else if (e.key === 'Escape' && popover && popover.style.display !== 'none') {
            popover.style.display = 'none';
            if (input) input.blur();
        } else if (e.target && e.target.id === 'admin-global-search' && popover && popover.style.display !== 'none') {
            if (e.key === 'ArrowDown' || e.key === 'ArrowRight') {
                e.preventDefault();
                if (currentResults.length > 0) {
                    selectedIndex = (selectedIndex + 1) % currentResults.length;
                    updateSelectedHighlight();
                }
            } else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') {
                e.preventDefault();
                if (currentResults.length > 0) {
                    selectedIndex = (selectedIndex - 1 + currentResults.length) % currentResults.length;
                    updateSelectedHighlight();
                }
            } else if (e.key === 'Enter') {
                e.preventDefault();
                if (selectedIndex >= 0 && selectedIndex < currentResults.length) {
                    executeSelection(selectedIndex);
                }
            }
        }
    });

    function updateSelectedHighlight() {
        const { popover } = getSearchElements();
        if (!popover) return;
        const items = popover.querySelectorAll('.lp-freq-card, .lp-module-card, .search-result-item');
        items.forEach((item, idx) => {
            if (idx === selectedIndex) {
                item.classList.add('selected');
                item.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
            } else {
                item.classList.remove('selected');
            }
        });
    }

    document.addEventListener('click', (e) => {
        const { input, popover } = getSearchElements();
        if (popover && popover.style.display !== 'none') {
            if (input && !input.contains(e.target) && !popover.contains(e.target)) {
                popover.style.display = 'none';
            }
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
