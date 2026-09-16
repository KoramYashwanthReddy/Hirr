import { adminApi } from '../api/admin-api.js';
import { storage } from '../core/storage.js';

let growthChart = null;
let roleChart = null;

document.addEventListener('DOMContentLoaded', () => {
    initSidebarToggle();
    initNavigation();
    initUserProfile();
    initCharts();
    initGlobalSearch();
    initQuickActions();
    loadDashboardData();
    initUserManagementEvents();
    initModalDOMPositioning();
    
    // Pre-load all view data so sidebar switching is instantaneous
    if (typeof loadUsersView === 'function') loadUsersView();
    if (typeof loadApplicationsView === 'function') loadApplicationsView();
    if (typeof loadInterviewsView === 'function') loadInterviewsView();
    if (typeof loadAuditLogsView === 'function') loadAuditLogsView();
});

function initModalDOMPositioning() {
    document.querySelectorAll('.um-modal-overlay, #um-action-dropdown, .ia-modal-overlay').forEach(el => {
        if (el.parentElement !== document.body) {
            document.body.appendChild(el);
        }
    });
}

/* --------------------------------------------------------------------------
   SIDEBAR COLLAPSE & EXPAND INTERACTION
   -------------------------------------------------------------------------- */
function initSidebarToggle() {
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
            if (growthChart) growthChart.resize();
            if (roleChart) roleChart.resize();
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

/* --------------------------------------------------------------------------
   NAVIGATION & VIEW SWITCHING
   -------------------------------------------------------------------------- */
window.switchAdminView = function(targetView) {
    const navItems = document.querySelectorAll('.admin-nav-item');
    const views = document.querySelectorAll('.admin-view');

    navItems.forEach(nav => {
        if (nav.getAttribute('data-view') === targetView) {
            nav.classList.add('active');
        } else {
            nav.classList.remove('active');
        }
    });

    views.forEach(view => {
        if (view.id === `view-${targetView}`) {
            view.classList.add('active');
            view.style.display = 'block';
        } else {
            view.classList.remove('active');
            view.style.display = 'none';
        }
    });

    if (targetView === 'users' && typeof loadUsersView === 'function') loadUsersView();
    if (targetView === 'applications' && typeof loadApplicationsView === 'function') loadApplicationsView();
    if (targetView === 'interviews' && typeof loadInterviewsView === 'function') loadInterviewsView();
    if (targetView === 'audit-logs' && typeof loadAuditLogsView === 'function') loadAuditLogsView();
};

function initNavigation() {
    const navItems = document.querySelectorAll('.admin-nav-item');

    navItems.forEach(item => {
        item.addEventListener('click', (e) => {
            e.preventDefault();
            const targetView = item.getAttribute('data-view');
            if (targetView) {
                window.switchAdminView(targetView);
            }
        });
    });

    // Hash navigation fallback
    const hash = (window.location.hash || '').replace('#', '');
    if (hash && document.getElementById(`view-${hash}`)) {
        window.switchAdminView(hash);
    }
}

/* --------------------------------------------------------------------------
   USER PROFILE INITIALIZATION
   -------------------------------------------------------------------------- */
function initUserProfile() {
    const user = storage.getUser();
    let rawName = 'Koramcharanya';
    let email = 'koramcharanya@gmail.com';

    if (user) {
        if (user.email) email = user.email;
        if (user.name && !user.name.includes('@')) {
            rawName = user.name;
        } else if (email) {
            const handle = email.split('@')[0];
            rawName = handle.charAt(0).toUpperCase() + handle.slice(1);
        }
    }

    const firstName = rawName.split(' ')[0];
    const initials = rawName.substring(0, 2).toUpperCase() || 'KO';

    const avatarEl = document.getElementById('sidebar-user-avatar');
    const emailEl = document.getElementById('sidebar-user-email');
    const roleEl = document.getElementById('sidebar-user-role');
    const nameHeaderEl = document.getElementById('admin-user-firstname');

    if (avatarEl) {
        avatarEl.childNodes[0].textContent = initials + ' ';
    }
    if (emailEl) emailEl.textContent = email;
    if (roleEl) roleEl.textContent = (user && user.role) ? user.role : 'Super Administrator';
    if (nameHeaderEl) nameHeaderEl.textContent = firstName;

    // Logout button
    const logoutBtn = document.getElementById('btn-admin-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            storage.clear();
            window.location.href = 'login.html';
        });
    }
}

/* --------------------------------------------------------------------------
   ENTERPRISE GRADE CHART.JS INITIALIZATION
   -------------------------------------------------------------------------- */
function initCharts() {
    // 1. User Growth Line Chart with Gradient Fills
    const growthCanvas = document.getElementById('userGrowthChart');
    if (growthCanvas) {
        const ctx = growthCanvas.getContext('2d');
        
        const gradientBlue = ctx.createLinearGradient(0, 0, 0, 220);
        gradientBlue.addColorStop(0, 'rgba(37, 99, 235, 0.28)');
        gradientBlue.addColorStop(1, 'rgba(37, 99, 235, 0.0)');

        const gradientGreen = ctx.createLinearGradient(0, 0, 0, 220);
        gradientGreen.addColorStop(0, 'rgba(16, 185, 129, 0.28)');
        gradientGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

        growthChart = new Chart(growthCanvas, {
            type: 'line',
            data: {
                labels: ['17 Mar', '12 Apr', '8 May', '3 Jun', '30 Jun', '26 Jul', '21 Aug', '16 Sept'],
                datasets: [
                    {
                        label: 'Total Users',
                        data: [2, 2, 3, 3, 3, 3, 3, 17],
                        borderColor: '#2563EB',
                        backgroundColor: gradientBlue,
                        tension: 0.36,
                        borderWidth: 3,
                        pointRadius: 4,
                        pointHoverRadius: 7,
                        pointBackgroundColor: '#2563EB',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        fill: true
                    },
                    {
                        label: 'Active Users',
                        data: [1, 1, 1, 1, 1, 1, 1, 7],
                        borderColor: '#10B981',
                        backgroundColor: gradientGreen,
                        tension: 0.36,
                        borderWidth: 3,
                        pointRadius: 4,
                        pointHoverRadius: 7,
                        pointBackgroundColor: '#10B981',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        fill: true
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: {
                        display: true,
                        position: 'top',
                        align: 'end',
                        labels: {
                            usePointStyle: true,
                            boxWidth: 8,
                            padding: 12,
                            font: { size: 11, weight: '700' }
                        }
                    },
                    tooltip: {
                        mode: 'index',
                        intersect: false,
                        padding: 10,
                        backgroundColor: '#0F172A',
                        borderRadius: 10,
                        titleFont: { size: 12, weight: '700' },
                        bodyFont: { size: 11 }
                    }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { font: { size: 10, weight: '600' }, color: '#64748B' }
                    },
                    y: {
                        min: 0,
                        max: 18,
                        ticks: { stepSize: 2, font: { size: 10, weight: '600' }, color: '#64748B' },
                        grid: { color: 'rgba(241, 245, 249, 0.8)' }
                    }
                }
            }
        });
    }

    // 2. User Role Distribution Donut Chart
    const roleCanvas = document.getElementById('roleDistributionChart');
    if (roleCanvas) {
        roleChart = new Chart(roleCanvas, {
            type: 'doughnut',
            data: {
                labels: ['ADMIN', 'USER', 'RECRUITER', 'HIRING MANAGER', 'INTERVIEWER'],
                datasets: [{
                    data: [2, 15, 0, 0, 0],
                    backgroundColor: ['#EF4444', '#2563EB', '#06B6D4', '#8B5CF6', '#F97316'],
                    borderWidth: 3,
                    borderColor: '#FFFFFF',
                    hoverOffset: 4
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '74%',
                plugins: {
                    legend: { display: false },
                    tooltip: {
                        backgroundColor: '#0F172A',
                        borderRadius: 8,
                        callbacks: {
                            label: function(context) {
                                return ` ${context.label}: ${context.raw} users`;
                            }
                        }
                    }
                }
            }
        });
    }
}

/* --------------------------------------------------------------------------
   FETCH REAL DASHBOARD DATA FROM BACKEND API
   -------------------------------------------------------------------------- */
async function loadDashboardData() {
    try {
        const res = await adminApi.getDashboardStats();
        if (res && res.data) {
            const data = res.data;

            // 1. Stat KPI Cards
            const totalUsersEl = document.getElementById('stat-total-users');
            const activeUsersEl = document.getElementById('stat-active-users');
            const systemAppsEl = document.getElementById('stat-system-apps');
            const systemInterviewsEl = document.getElementById('stat-system-interviews');
            const autoRulesEl = document.getElementById('stat-automation-rules');

            if (totalUsersEl) totalUsersEl.textContent = data.totalUsers ?? 0;
            if (activeUsersEl) activeUsersEl.textContent = data.activeUsers ?? 0;
            if (systemAppsEl) systemAppsEl.textContent = data.systemApplications ?? 0;
            if (systemInterviewsEl) systemInterviewsEl.textContent = data.systemInterviews ?? 0;
            if (autoRulesEl) autoRulesEl.textContent = data.automationRules ?? 0;

            // 2. Role Distribution Donut Chart & Legend
            const donutTotalEl = document.getElementById('donut-total-val');
            if (donutTotalEl) donutTotalEl.textContent = data.totalUsers ?? 0;

            if (data.roleDistribution && roleChart) {
                const roles = ['ADMIN', 'USER', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'];
                const counts = roles.map(r => data.roleDistribution[r] || 0);
                roleChart.data.datasets[0].data = counts;
                roleChart.update();

                const total = Math.max(data.totalUsers || 1, 1);
                updateLegendItem('role-legend-admin', data.roleDistribution['ADMIN'] || 0, total);
                updateLegendItem('role-legend-user', data.roleDistribution['USER'] || 0, total);
                updateLegendItem('role-legend-recruiter', data.roleDistribution['RECRUITER'] || 0, total);
                updateLegendItem('role-legend-hiring-manager', data.roleDistribution['HIRING_MANAGER'] || 0, total);
                updateLegendItem('role-legend-interviewer', data.roleDistribution['INTERVIEWER'] || 0, total);
            }

            // 3. User Growth Trend Line Chart
            if (data.userGrowthTrend && data.userGrowthTrend.length > 0 && growthChart) {
                const labels = data.userGrowthTrend.map(t => t.date);
                const totals = data.userGrowthTrend.map(t => t.totalUsers);
                const actives = data.userGrowthTrend.map(t => t.activeUsers);
                
                growthChart.data.labels = labels;
                growthChart.data.datasets[0].data = totals;
                growthChart.data.datasets[1].data = actives;
                
                const maxVal = Math.max(...totals, 10);
                growthChart.options.scales.y.max = Math.ceil(maxVal * 1.2);
                growthChart.update();
            }

            // 4. System Activity Counts
            if (data.systemActivity) {
                const sa = data.systemActivity;
                setElText('activity-count-logins', sa.userLogins);
                setElText('activity-count-apps', sa.applicationsCreated);
                setElText('activity-count-interviews', sa.interviewsScheduled);
                setElText('activity-count-automations', sa.automationRulesExecuted);
                setElText('activity-count-events', sa.systemEvents);
            }

            // 5. Recent User Registrations Table
            if (data.recentRegistrations && data.recentRegistrations.length > 0) {
                renderRecentUsersTable(data.recentRegistrations.slice(0, 5));
            }

            // 6. Recent System Events Timeline
            if (data.recentSystemEvents && data.recentSystemEvents.length > 0) {
                renderRecentEventsTimeline(data.recentSystemEvents.slice(0, 5));
            }
        }
    } catch (err) {
        console.warn('Dashboard real stats API fetch failed, retaining active dynamic view:', err);
    }
}

function updateLegendItem(id, count, total) {
    const el = document.getElementById(id);
    if (!el) return;
    const pct = Math.round((count / total) * 100);
    el.textContent = `${count} (${pct}%)`;
}

function setElText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val ?? 0;
}

function renderRecentUsersTable(users) {
    const tbody = document.getElementById('tbl-recent-users');
    if (!tbody) return;

    tbody.innerHTML = users.map(user => {
        const initials = (user.name || user.email).substring(0, 2).toUpperCase();
        const role = user.role || 'USER';
        const roleClass = role.includes('ADMIN') ? 'admin' : (role.includes('COMPANY') ? 'company' : 'user');
        
        return `
            <tr>
                <td>
                    <div class="user-cell">
                        <div class="user-avatar-sm" style="background:${getAvatarGradient(roleClass)};">${initials}</div>
                        <span>${escapeHtml(user.name || 'User')}</span>
                    </div>
                </td>
                <td>${escapeHtml(user.email || '')}</td>
                <td><span class="role-badge ${roleClass}">${escapeHtml(role)}</span></td>
            </tr>
        `;
    }).join('');
}

function renderRecentEventsTimeline(events) {
    const container = document.getElementById('event-list-container');
    if (!container) return;

    const badgeGradients = [
        'linear-gradient(135deg, #3B82F6, #1D4ED8)',
        'linear-gradient(135deg, #10B981, #047857)',
        'linear-gradient(135deg, #8B5CF6, #6D28D9)',
        'linear-gradient(135deg, #F59E0B, #B45309)',
        'linear-gradient(135deg, #EF4444, #B91C1C)'
    ];

    container.innerHTML = events.map((evt, idx) => {
        const initial = (evt.action || 'E').charAt(0).toUpperCase();
        const grad = badgeGradients[idx % badgeGradients.length];

        return `
            <div class="event-item">
                <div class="event-left">
                    <div class="event-badge" style="background:${grad};">${initial}</div>
                    <div class="event-details">
                        <h4>${escapeHtml(evt.action || 'System Event')}</h4>
                        <p>${escapeHtml(evt.details || 'Event logged by ' + (evt.actor || 'System'))}</p>
                    </div>
                </div>
                <span class="event-time">${escapeHtml(evt.timeAgo || 'Recently')}</span>
            </div>
        `;
    }).join('');
}

function getAvatarGradient(roleClass) {
    if (roleClass === 'admin') return 'linear-gradient(135deg, #EF4444, #DC2626)';
    if (roleClass === 'company') return 'linear-gradient(135deg, #D97706, #B45309)';
    return 'linear-gradient(135deg, #2563EB, #1D4ED8)';
}

/* --------------------------------------------------------------------------
   VIEW SPECIFIC DATA LOADERS
   -------------------------------------------------------------------------- */
/* --------------------------------------------------------------------------
   VIEW SPECIFIC DATA LOADERS: USER MANAGEMENT
   -------------------------------------------------------------------------- */
let umAllUsers = [
    { id: 1, name: 'Koramcharanya Reddy', email: 'koramcharanya@gmail.com', role: 'SUPER_ADMIN', active: true, createdAt: '2026-01-15T09:00:00Z' },
    { id: 2, name: 'Priya Sharma', email: 'priya.sharma@gmail.com', role: 'COMPANY_ADMIN', active: true, createdAt: '2026-02-10T11:00:00Z' },
    { id: 3, name: 'Arjun Mehta', email: 'arjun.mehta@gmail.com', role: 'RECRUITER', active: true, createdAt: '2026-03-05T08:30:00Z' },
    { id: 4, name: 'Sneha Patel', email: 'sneha.patel@gmail.com', role: 'CANDIDATE', active: true, createdAt: '2026-04-12T14:00:00Z' },
    { id: 5, name: 'Rahul Gupta', email: 'rahul.gupta@gmail.com', role: 'CANDIDATE', active: false, createdAt: '2026-05-20T10:00:00Z' },
    { id: 6, name: 'Neha Kapoor', email: 'neha.kapoor@gmail.com', role: 'RECRUITER', active: true, createdAt: '2026-06-01T09:15:00Z' },
    { id: 7, name: 'Vikram Singh', email: 'vikram.singh@gmail.com', role: 'COMPANY_ADMIN', active: true, createdAt: '2026-06-18T12:00:00Z' },
    { id: 8, name: 'Anjali Nair', email: 'anjali.nair@gmail.com', role: 'CANDIDATE', active: true, createdAt: '2026-07-04T16:00:00Z' }
];
let umActiveUserId = null;
let umActiveUserObj = null;

// Global Modal Control Helpers
window.openUmModal = function(modalId) {
    // Hide any active context menu dropdown
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown) dropdown.style.display = 'none';

    // Hide all existing modal overlays so modals never overlap/stack on top of each other
    document.querySelectorAll('.um-modal-overlay').forEach(overlay => {
        overlay.style.display = 'none';
    });

    const el = document.getElementById(modalId);
    if (!el) {
        console.error('Modal element not found:', modalId);
        return;
    }

    if (el.parentElement !== document.body) {
        document.body.appendChild(el);
    }

    el.style.display = 'flex';
    el.style.zIndex = '99999';
};

window.closeUmModal = function(modalId) {
    const el = document.getElementById(modalId);
    if (el) el.style.display = 'none';
};

async function loadUsersView() {
    const tbody = document.getElementById('tbl-users-directory');
    if (!tbody) return;

    // Render local fallback data synchronously first
    const renderStats = (list) => {
        const total = list.length;
        const activeCount = list.filter(u => u.active !== false).length;
        const adminCount = list.filter(u => u.role && (u.role.includes('ADMIN') || u.role.includes('SUPER_ADMIN'))).length;
        const inactiveCount = list.filter(u => u.active === false).length;
        setElText('um-stat-total', total);
        setElText('um-stat-active', activeCount);
        setElText('um-stat-admins', adminCount);
        setElText('um-stat-inactive', inactiveCount);
        setElText('um-pagination-count', `Showing 1 to ${list.length} of ${total} users`);
    };

    renderStats(umAllUsers);
    renderUsersDirectoryTable(umAllUsers);

    try {
        const res = await adminApi.getUsers(0, 50).catch(() => null);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            umAllUsers = res.data.content;
            renderStats(umAllUsers);
            renderUsersDirectoryTable(umAllUsers);

            // Events section placeholder - no-op if backend unavailable
        }
    } catch (e) {
        console.log('Using fallback Users data');
    }
}


function renderUsersDirectoryTable(users) {
    const tbody = document.getElementById('tbl-users-directory');
    if (!tbody) return;

    if (!users || users.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:28px; color:#64748B;">No user accounts found</td></tr>`;
        return;
    }

    tbody.innerHTML = users.map(u => {
        const initials = (u.name || u.email).substring(0, 2).toUpperCase();
        const isSuperAdmin = u.role === 'SUPER_ADMIN';
        const rawRole = u.role || 'USER';
        const formattedRole = rawRole.replace(/_/g, ' ');
        const roleClass = rawRole.toLowerCase().replace(/_/g, '-');
        const active = u.active !== false;

        const dateStr = u.createdAt 
            ? new Date(u.createdAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) 
            : '4 Sept 2026';

        return `
            <tr>
                <td class="um-col-checkbox" style="text-align:center; ${window.umSelectModeActive ? '' : 'display:none;'}"><input type="checkbox" class="um-row-checkbox" data-id="${u.id}"></td>
                <td style="font-weight:600; color:#64748B;">#${u.id}</td>
                <td>
                    <div class="user-cell">
                        <div class="user-avatar-sm" style="background:${getAvatarGradient(rawRole.toLowerCase())};">${initials}</div>
                        <div style="min-width:0; overflow:hidden; text-overflow:ellipsis;">
                            <span style="font-weight:600; color:#0F172A;">${escapeHtml(u.name || 'User')}</span>
                            ${isSuperAdmin ? '<span class="user-badge-superadmin"><svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="margin-right:2px;"><path d="M2 4l3 12h14l3-12-6 7-4-7-4 7-6-7zm3 16h14"/></svg>Super Admin</span>' : ''}
                        </div>
                    </div>
                </td>
                <td style="color:#475569; overflow:hidden; text-overflow:ellipsis;">${escapeHtml(u.email || '')}</td>
                <td>
                    <span class="um-role-badge role-${roleClass}">${escapeHtml(formattedRole)}</span>
                </td>
                <td>
                    <span class="um-status-pill ${active ? 'active' : 'inactive'}" onclick="window.handleStatusToggle('${u.id}', ${active})">
                        ● ${active ? 'ACTIVE' : 'INACTIVE'}
                    </span>
                </td>
                <td style="font-size:0.78125rem; color:#64748B; white-space:nowrap;">${dateStr}</td>
                <td>
                    <div class="um-action-group">
                        <button class="um-action-btn" title="View Details" onclick="window.openUmViewDetail('${u.id}')">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        </button>
                        <button class="um-action-btn btn-um-menu-trigger" title="More Actions" onclick="window.openUmContextMenu(event, '${u.id}', this)">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

/* --------------------------------------------------------------------------
   FLOATING 3-DOTS CONTEXT MENU & MODALS INTERACTION
   -------------------------------------------------------------------------- */
window.openUmContextMenu = function(event, userId, triggerBtn) {
    if (event) {
        event.stopPropagation();
        if (event.preventDefault) event.preventDefault();
    }
    const dropdown = document.getElementById('um-action-dropdown');
    if (!dropdown) return;

    // Robust button element resolution
    let btn = triggerBtn;
    if (!btn && event && event.target) {
        btn = event.target.closest('button, .btn-um-menu-trigger, .um-action-btn') || event.target;
    }
    if (!btn && event && event.currentTarget && event.currentTarget !== window) {
        btn = event.currentTarget;
    }
    if (!btn) return;

    const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj || { id: userId, active: true };
    umActiveUserId = userId;
    umActiveUserObj = user;

    const toggleTxt = document.getElementById('um-txt-toggle-status');
    if (toggleTxt) {
        toggleTxt.textContent = (user.active !== false) ? 'Deactivate Account' : 'Activate Account';
    }

    // Hide any open modals if context menu is opened
    document.querySelectorAll('.um-modal-overlay').forEach(m => m.style.display = 'none');

    // Ensure dropdown is attached directly to body so position:fixed is true to viewport
    if (dropdown.parentElement !== document.body) {
        document.body.appendChild(dropdown);
    }

    // Render first to calculate exact dimensions
    dropdown.style.display = 'flex';
    dropdown.style.position = 'fixed';
    dropdown.style.zIndex = '99999';

    const rect = btn.getBoundingClientRect();
    const dropdownWidth = dropdown.offsetWidth || 190;
    const dropdownHeight = dropdown.offsetHeight || 220;

    // Calculate left: align right edge of menu with right edge of button
    let left = rect.right - dropdownWidth;
    if (left < 10) left = 10;
    if (left + dropdownWidth > window.innerWidth - 10) {
        left = window.innerWidth - dropdownWidth - 10;
    }

    // Calculate top: open below button if space available, otherwise open above
    let top = rect.bottom + 4;
    if (top + dropdownHeight > window.innerHeight - 10) {
        top = rect.top - dropdownHeight - 4;
    }
    if (top < 10) top = 10;

    dropdown.style.top = `${top}px`;
    dropdown.style.left = `${left}px`;
};

// Close dropdown on click outside, scroll, or resize
document.addEventListener('click', (e) => {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown && !dropdown.contains(e.target) && !e.target.closest('.btn-um-menu-trigger')) {
        dropdown.style.display = 'none';
    }
});

window.addEventListener('scroll', () => {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown && dropdown.style.display !== 'none') {
        dropdown.style.display = 'none';
    }
}, true);

window.addEventListener('resize', () => {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown && dropdown.style.display !== 'none') {
        dropdown.style.display = 'none';
    }
});

// Action dispatcher for 3-dots dropdown menu and row triggers
window.handleUmAction = function(actionType, targetUserId) {
    const dropdown = document.getElementById('um-action-dropdown');
    if (dropdown) dropdown.style.display = 'none';

    const userId = targetUserId || umActiveUserId;
    if (!userId) return;

    const user = umAllUsers.find(u => String(u.id) === String(userId)) || umActiveUserObj || { id: userId, active: true };
    umActiveUserId = userId;
    umActiveUserObj = user;

    if (actionType === 'view') {
        window.openUmViewDetail(userId);
    } else if (actionType === 'edit') {
        window.openUmEditModal(userId);
    } else if (actionType === 'reset-pass') {
        const nameEl = document.getElementById('um-confirm-reset-name');
        if (nameEl) nameEl.textContent = user ? (user.name || user.email) : `User #${userId}`;
        const customPassInput = document.getElementById('um-reset-custom-pass');
        if (customPassInput) customPassInput.value = '';
        window.openUmModal('um-modal-confirm-reset');
    } else if (actionType === 'email') {
        window.openUmEmailModal(userId);
    } else if (actionType === 'toggle-status') {
        const currentActive = user ? user.active !== false : true;
        const targetActive = !currentActive;

        const titleEl = document.getElementById('um-confirm-status-title');
        const nameEl = document.getElementById('um-confirm-status-name');
        const badgeEl = document.getElementById('um-confirm-status-badge');

        if (titleEl) titleEl.textContent = targetActive ? 'Activate User Account' : 'Deactivate User Account';
        if (nameEl) nameEl.textContent = user ? (user.name || user.email) : `User #${userId}`;
        if (badgeEl) {
            badgeEl.textContent = targetActive ? 'ACTIVE' : 'INACTIVE';
            badgeEl.style.color = targetActive ? '#059669' : '#DC2626';
        }
        window.openUmModal('um-modal-confirm-status');
    } else if (actionType === 'delete') {
        const nameEl = document.getElementById('um-confirm-del-name');
        const emailEl = document.getElementById('um-confirm-del-email');
        if (nameEl) nameEl.textContent = user ? (user.name || 'User #' + userId) : `User #${userId}`;
        if (emailEl) emailEl.textContent = user ? (user.email || '') : '';
        window.openUmModal('um-modal-confirm-delete');
    }
};

window.handleStatusToggle = function(userId, currentActive) {
    umActiveUserId = userId;
    window.handleUmAction('toggle-status', userId);
};

// View Details Modal Trigger - Enterprise Profile Pop-up Exact Match
window.openUmViewDetail = function(userId) {
    const id = userId || umActiveUserId;
    let user = umAllUsers.find(u => String(u.id) === String(id)) || umActiveUserObj;

    if (!user && id) {
        user = { id: id, name: 'User #' + id, email: 'user@example.com', role: 'USER', active: true };
    }
    if (!user) user = { id: 1, name: 'User #1', email: 'user@example.com', role: 'USER', active: true };

    umActiveUserId = user.id;
    umActiveUserObj = user;

    const body = document.getElementById('um-view-detail-body') || document.getElementById('um-view-detail-card');
    if (body) {
        const dateStr = user.createdAt ? new Date(user.createdAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : '12 Sept 2026';
        const rawRole = user.role || 'USER';
        const formattedRole = rawRole.replace(/_/g, ' ');
        const roleClass = rawRole.toLowerCase().replace(/_/g, '-');
        const active = user.active !== false;

        // Compute User Initials
        let initials = 'OU';
        if (user.name) {
            const parts = user.name.trim().split(/\s+/);
            if (parts.length >= 2) {
                initials = (parts[0][0] + parts[1][0]).toUpperCase();
            } else if (parts[0].length >= 2) {
                initials = parts[0].substring(0, 2).toUpperCase();
            } else {
                initials = parts[0][0].toUpperCase();
            }
        } else if (user.email) {
            initials = user.email.substring(0, 2).toUpperCase();
        }

        // Role Privileges Pills
        let permissions = [];
        if (rawRole === 'SUPER_ADMIN' || rawRole === 'COMPANY_OWNER') {
            permissions = ['Full Admin Access', 'User Directory Control', 'System Configurations', 'Audit Logs', 'API Secrets'];
        } else if (rawRole === 'ADMIN') {
            permissions = ['User Directory Control', 'Application Audit Access', 'Interview Audit', 'Activity Monitoring'];
        } else if (rawRole === 'MODERATOR') {
            permissions = ['User View Access', 'Interview Audit', 'Application Review'];
        } else {
            permissions = ['Standard Candidate Portal', 'Profile Settings', 'Job Application Access'];
        }

        const permPillsHtml = permissions.map(p => `
            <span style="background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; font-size: 0.8125rem; font-weight: 600; padding: 6px 14px; border-radius: 20px; display: inline-flex; align-items: center; gap: 6px;">
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                ${p}
            </span>
        `).join('');

        body.innerHTML = `
            <!-- Top Dark Banner -->
            <div style="background: #0B132B; padding: 24px 28px; color: #FFFFFF; position: relative;">
                <button type="button" onclick="window.closeUmModal('um-modal-view')" style="position: absolute; top: 20px; right: 20px; color: #94A3B8; background: rgba(255, 255, 255, 0.12); border: none; width: 36px; height: 36px; border-radius: 50%; display: flex; align-items: center; justify-content: center; cursor: pointer; font-size: 1.1rem; transition: all 0.2s ease;" onmouseover="this.style.background='rgba(255,255,255,0.25)'; this.style.color='#FFF';" onmouseout="this.style.background='rgba(255,255,255,0.12)'; this.style.color='#94A3B8';">✕</button>
                
                <div style="display: flex; align-items: center; gap: 18px;">
                    <div style="width: 58px; height: 58px; border-radius: 14px; background: linear-gradient(135deg, #3B82F6 0%, #1D4ED8 100%); color: #FFFFFF; font-weight: 800; font-size: 1.35rem; display: flex; align-items: center; justify-content: center; box-shadow: 0 4px 16px rgba(37, 99, 235, 0.45); flex-shrink: 0;">
                        ${initials}
                    </div>
                    <div style="flex: 1; min-width: 0;">
                        <div style="display: flex; align-items: center; gap: 10px; flex-wrap: wrap;">
                            <h3 style="margin: 0; font-size: 1.35rem; font-weight: 800; color: #FFFFFF; letter-spacing: -0.01em;">${escapeHtml(user.name || 'User #' + user.id)}</h3>
                            <span style="${active ? 'background:#DCFCE7; color:#15803D;' : 'background:#FEE2E2; color:#EF4444;'} font-size: 0.75rem; font-weight: 700; padding: 3px 10px; border-radius: 20px; display: inline-flex; align-items: center; gap: 4px;">
                                ● ${active ? 'ACTIVE' : 'INACTIVE'}
                            </span>
                        </div>
                        <p style="margin: 6px 0 0 0; font-size: 0.875rem; color: #94A3B8; display: flex; align-items: center; gap: 6px;">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                            ${escapeHtml(user.email || 'N/A')}
                        </p>
                    </div>
                </div>
            </div>

            <!-- Actions Toolbar Strip -->
            <div style="background: #FFFFFF; padding: 14px 28px; border-bottom: 1px solid #F1F5F9; display: flex; align-items: center; gap: 10px; overflow-x: auto;">
                <button type="button" class="um-view-action-btn" onclick="window.closeUmModal('um-modal-view'); window.openUmEditModal('${user.id}')" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; color: #334155; font-weight: 600; font-size: 0.85rem; padding: 8px 16px; display: inline-flex; align-items: center; gap: 8px; cursor: pointer; transition: all 0.15s ease;" onmouseover="this.style.background='#F8FAFC'; this.style.borderColor='#CBD5E1';" onmouseout="this.style.background='#FFFFFF'; this.style.borderColor='#E2E8F0';">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                    Edit User
                </button>
                <button type="button" class="um-view-action-btn" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('reset-pass', '${user.id}')" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; color: #334155; font-weight: 600; font-size: 0.85rem; padding: 8px 16px; display: inline-flex; align-items: center; gap: 8px; cursor: pointer; transition: all 0.15s ease;" onmouseover="this.style.background='#F8FAFC'; this.style.borderColor='#CBD5E1';" onmouseout="this.style.background='#FFFFFF'; this.style.borderColor='#E2E8F0';">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                    Reset Password
                </button>
                <button type="button" class="um-view-action-btn" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('toggle-status', '${user.id}')" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; color: #334155; font-weight: 600; font-size: 0.85rem; padding: 8px 16px; display: inline-flex; align-items: center; gap: 8px; cursor: pointer; transition: all 0.15s ease;" onmouseover="this.style.background='#F8FAFC'; this.style.borderColor='#CBD5E1';" onmouseout="this.style.background='#FFFFFF'; this.style.borderColor='#E2E8F0';">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/></svg>
                    ${active ? 'Deactivate' : 'Activate'}
                </button>
                <button type="button" class="um-view-action-btn" onclick="window.closeUmModal('um-modal-view'); window.handleUmAction('email', '${user.id}')" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; color: #334155; font-weight: 600; font-size: 0.85rem; padding: 8px 16px; display: inline-flex; align-items: center; gap: 8px; cursor: pointer; transition: all 0.15s ease;" onmouseover="this.style.background='#F8FAFC'; this.style.borderColor='#CBD5E1';" onmouseout="this.style.background='#FFFFFF'; this.style.borderColor='#E2E8F0';">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                    Send Email
                </button>
            </div>

            <!-- Content Area -->
            <div style="padding: 24px 28px; display: flex; flex-direction: column; gap: 22px; background: #FFFFFF;">
                <!-- Section 1: ACCOUNT PROFILE DETAILS -->
                <div>
                    <div style="font-size: 0.75rem; font-weight: 700; color: #64748B; text-transform: uppercase; letter-spacing: 0.05em; margin-bottom: 12px; display: flex; align-items: center; gap: 8px;">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                        ACCOUNT PROFILE DETAILS
                    </div>
                    <div style="display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px;">
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 16px 18px; border-radius: 14px;">
                            <span style="display: block; font-size: 0.7rem; color: #64748B; font-weight: 700; text-transform: uppercase; letter-spacing: 0.03em;">USER ID</span>
                            <strong style="font-size: 1.1rem; color: #0F172A; margin-top: 6px; display: block; font-weight: 800;">#${user.id}</strong>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 16px 18px; border-radius: 14px;">
                            <span style="display: block; font-size: 0.7rem; color: #64748B; font-weight: 700; text-transform: uppercase; letter-spacing: 0.03em;">ACCOUNT ROLE</span>
                            <div style="margin-top: 6px;">
                                <span class="um-role-badge role-${roleClass}" style="font-size: 0.75rem; font-weight: 700; padding: 4px 10px; border-radius: 6px; display: inline-block;">${escapeHtml(formattedRole)}</span>
                            </div>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 16px 18px; border-radius: 14px;">
                            <span style="display: block; font-size: 0.7rem; color: #64748B; font-weight: 700; text-transform: uppercase; letter-spacing: 0.03em;">REGISTERED DATE</span>
                            <strong style="font-size: 0.95rem; color: #0F172A; margin-top: 6px; display: block; font-weight: 700;">${dateStr}</strong>
                        </div>
                    </div>
                </div>

                <!-- Section 2: ROLE PRIVILEGES & ACCESS SCOPE -->
                <div>
                    <div style="font-size: 0.75rem; font-weight: 700; color: #64748B; text-transform: uppercase; letter-spacing: 0.05em; margin-bottom: 12px; display: flex; align-items: center; gap: 8px;">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                        ROLE PRIVILEGES & ACCESS SCOPE
                    </div>
                    <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 20px 22px; border-radius: 14px;">
                        <div style="display: flex; flex-wrap: wrap; gap: 10px;">
                            ${permPillsHtml}
                        </div>
                    </div>
                </div>
            </div>

            <!-- Footer Bar -->
            <div style="padding: 18px 28px; background: #FFFFFF; border-top: 1px solid #F1F5F9; display: flex; justify-content: flex-end;">
                <button type="button" class="um-btn-primary" onclick="window.closeUmModal('um-modal-view')" style="background: #2563EB; color: #FFFFFF; font-weight: 700; font-size: 0.9rem; padding: 10px 24px; border-radius: 10px; border: none; cursor: pointer; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35); transition: background 0.15s ease;" onmouseover="this.style.background='#1D4ED8';" onmouseout="this.style.background='#2563EB';">Close Profile</button>
            </div>
        `;
    }

    window.openUmModal('um-modal-view');
};

// Edit Modal Trigger
window.openUmEditModal = function(userId) {
    const id = userId || umActiveUserId;
    const user = umAllUsers.find(u => String(u.id) === String(id)) || umActiveUserObj;
    if (!user) return;

    document.getElementById('um-edit-id').value = user.id;
    document.getElementById('um-edit-name').value = user.name || '';
    document.getElementById('um-edit-email').value = user.email || '';
    document.getElementById('um-edit-role').value = user.role || 'USER';
    document.getElementById('um-edit-active').checked = (user.active !== false);

    window.openUmModal('um-modal-edit');
};

// Send Email Modal Trigger
window.openUmEmailModal = function(userId) {
    const id = userId || umActiveUserId;
    const user = umAllUsers.find(u => String(u.id) === String(id)) || umActiveUserObj;
    if (!user) return;

    document.getElementById('um-email-user-id').value = user.id;
    document.getElementById('um-email-recipient').value = `${user.name || 'User'} (${user.email})`;
    document.getElementById('um-email-subject').value = '';
    document.getElementById('um-email-message').value = '';

    window.openUmModal('um-modal-email');
};

// Global Event Initialization for User Management Section
function initUserManagementEvents() {
    // 1. Toolbar Add User Button & Modal Interactive Logic
    const btnAddUser = document.getElementById('btn-um-add-user');
    if (btnAddUser) {
        btnAddUser.addEventListener('click', () => {
            const form = document.getElementById('form-um-create');
            if (form) form.reset();
            const passInput = document.getElementById('um-create-password');
            if (passInput) passInput.value = 'Hyrr@1234';
            const notesCount = document.getElementById('um-notes-count');
            if (notesCount) notesCount.textContent = '0/500';
            // Reset role selection cards
            syncRoleCardSelection('ADMIN');
            window.openUmModal('um-modal-create');
        });
    }

    // Role selection cards sync helper
    function syncRoleCardSelection(selectedRole) {
        const roleSelect = document.getElementById('um-create-role');
        if (roleSelect) roleSelect.value = selectedRole;

        const roleCards = document.querySelectorAll('.um-role-card');
        roleCards.forEach(card => {
            if (card.getAttribute('data-role') === selectedRole) {
                card.classList.add('selected');
            } else {
                card.classList.remove('selected');
            }
        });
    }

    // Handle click on Role Cards
    const roleCards = document.querySelectorAll('.um-role-card');
    roleCards.forEach(card => {
        card.addEventListener('click', () => {
            const role = card.getAttribute('data-role');
            if (role) syncRoleCardSelection(role);
        });
    });

    // Handle change on Role Select Dropdown
    const createRoleSelect = document.getElementById('um-create-role');
    if (createRoleSelect) {
        createRoleSelect.addEventListener('change', (e) => {
            syncRoleCardSelection(e.target.value);
        });
    }

    // Generate Password Button
    const btnGenPass = document.getElementById('btn-um-generate-pass');
    if (btnGenPass) {
        btnGenPass.addEventListener('click', () => {
            const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*';
            let pass = 'Hyrr@';
            for (let i = 0; i < 6; i++) {
                pass += chars.charAt(Math.floor(Math.random() * chars.length));
            }
            const passInput = document.getElementById('um-create-password');
            if (passInput) {
                passInput.value = pass;
                passInput.type = 'text'; // Show temporarily
            }
        });
    }

    // Password Visibility Toggle
    const btnTogglePass = document.getElementById('btn-um-toggle-pass-visibility');
    if (btnTogglePass) {
        btnTogglePass.addEventListener('click', () => {
            const passInput = document.getElementById('um-create-password');
            if (passInput) {
                passInput.type = (passInput.type === 'password') ? 'text' : 'password';
            }
        });
    }

    // Notes character counter
    const createNotes = document.getElementById('um-create-notes');
    const notesCount = document.getElementById('um-notes-count');
    if (createNotes && notesCount) {
        createNotes.addEventListener('input', (e) => {
            notesCount.textContent = `${e.target.value.length}/500`;
        });
    }

    // 2. Toolbar Filter Popover Toggle & Filter Logic
    const btnFilterToggle = document.getElementById('btn-um-filter');
    const filterPanel = document.getElementById('um-filter-panel');
    const btnFilterClose = document.getElementById('btn-um-filter-close');
    const btnApplyFilters = document.getElementById('btn-um-apply-filters');
    const btnClearFilters = document.getElementById('btn-um-clear-filters');
    const searchInput = document.getElementById('um-search-input');
    const countBadge = document.getElementById('um-filter-count-badge');

    if (btnFilterToggle && filterPanel) {
        btnFilterToggle.addEventListener('click', (e) => {
            e.stopPropagation();
            const isHidden = filterPanel.style.display === 'none' || !filterPanel.style.display;
            filterPanel.style.display = isHidden ? 'block' : 'none';
        });

        if (btnFilterClose) {
            btnFilterClose.addEventListener('click', () => {
                filterPanel.style.display = 'none';
            });
        }

        // Close on click outside
        document.addEventListener('click', (e) => {
            if (filterPanel.style.display !== 'none' && !filterPanel.contains(e.target) && !btnFilterToggle.contains(e.target)) {
                filterPanel.style.display = 'none';
            }
        });

        // Prevent clicks inside panel from closing it
        filterPanel.addEventListener('click', (e) => {
            e.stopPropagation();
        });
    }

    const applyUmFilters = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        
        // Collect checked roles
        const checkedRoleEls = document.querySelectorAll('.um-role-checkbox:checked');
        const selectedRoles = Array.from(checkedRoleEls).map(el => el.value);

        // Collect checked statuses
        const checkedStatusEls = document.querySelectorAll('.um-status-checkbox:checked');
        const selectedStatuses = Array.from(checkedStatusEls).map(el => el.value);

        const totalActiveFilters = selectedRoles.length + selectedStatuses.length;

        // Update badge on filter button
        if (countBadge) {
            if (totalActiveFilters > 0) {
                countBadge.textContent = totalActiveFilters;
                countBadge.style.display = 'inline-block';
            } else {
                countBadge.style.display = 'none';
            }
        }

        const filtered = umAllUsers.filter(u => {
            const matchesQuery = !query || 
                (u.name && u.name.toLowerCase().includes(query)) || 
                (u.email && u.email.toLowerCase().includes(query)) ||
                (u.id && String(u.id).includes(query));
            
            const matchesRole = selectedRoles.length === 0 || selectedRoles.includes(u.role);
            
            const isUserActive = u.active !== false;
            const matchesStatus = selectedStatuses.length === 0 || 
                (selectedStatuses.includes('ACTIVE') && isUserActive) || 
                (selectedStatuses.includes('INACTIVE') && !isUserActive);

            return matchesQuery && matchesRole && matchesStatus;
        });

        renderUsersDirectoryTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', applyUmFilters);

    // Attach listeners to all checkbox inputs for live dynamic filtering
    document.querySelectorAll('.um-role-checkbox, .um-status-checkbox').forEach(cb => {
        cb.addEventListener('change', applyUmFilters);
    });

    if (btnApplyFilters) {
        btnApplyFilters.addEventListener('click', () => {
            applyUmFilters();
            if (filterPanel) filterPanel.style.display = 'none';
        });
    }

    if (btnClearFilters) {
        btnClearFilters.addEventListener('click', () => {
            document.querySelectorAll('.um-role-checkbox, .um-status-checkbox').forEach(cb => {
                cb.checked = false;
            });
            applyUmFilters();
        });
    }

    // 4. Export CSV Button
    const btnExport = document.getElementById('btn-um-export');
    if (btnExport) {
        btnExport.addEventListener('click', () => {
            if (!umAllUsers || umAllUsers.length === 0) {
                alert('No user records available for export.');
                return;
            }
            let csv = 'ID,Name,Email,Role,Status,Created Date\n';
            umAllUsers.forEach(u => {
                const name = (u.name || '').replace(/"/g, '""');
                const email = (u.email || '').replace(/"/g, '""');
                const role = u.role || 'USER';
                const status = u.active !== false ? 'ACTIVE' : 'INACTIVE';
                const date = u.createdAt ? new Date(u.createdAt).toISOString() : '';
                csv += `"${u.id}","${name}","${email}","${role}","${status}","${date}"\n`;
            });
            const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
            const url = URL.createObjectURL(blob);
            const link = document.createElement('a');
            link.setAttribute('href', url);
            link.setAttribute('download', `users_directory_export_${new Date().toISOString().slice(0,10)}.csv`);
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
        });
    }

    // 5. Checkbox Selection Mode Toggle & Bulk Actions Logic
    window.umSelectModeActive = false;
    let umPendingBulkAction = null;

    const updateBulkActionBarState = () => {
        const checkedBoxes = document.querySelectorAll('.um-row-checkbox:checked');
        const count = checkedBoxes.length;
        const bulkBar = document.getElementById('um-bulk-action-bar');
        const countBadge = document.getElementById('um-bulk-selected-count');

        if (countBadge) countBadge.textContent = count;
        if (bulkBar) {
            bulkBar.style.display = (count > 0 && window.umSelectModeActive) ? 'flex' : 'none';
        }
    };

    const btnToggleSelect = document.getElementById('btn-um-toggle-select');
    if (btnToggleSelect) {
        btnToggleSelect.addEventListener('click', () => {
            window.umSelectModeActive = !window.umSelectModeActive;
            
            if (window.umSelectModeActive) {
                btnToggleSelect.classList.add('active-select');
                btnToggleSelect.querySelector('span').textContent = 'Hide Checkboxes';
            } else {
                btnToggleSelect.classList.remove('active-select');
                btnToggleSelect.querySelector('span').textContent = 'Select';
                
                // Clear checked states
                document.querySelectorAll('.um-row-checkbox, #um-select-all').forEach(cb => cb.checked = false);
            }

            // Toggle visibility of all checkbox column cells
            document.querySelectorAll('.um-col-checkbox').forEach(el => {
                el.style.display = window.umSelectModeActive ? '' : 'none';
            });

            updateBulkActionBarState();
        });
    }

    const selectAll = document.getElementById('um-select-all');
    if (selectAll) {
        selectAll.addEventListener('change', (e) => {
            const checkboxes = document.querySelectorAll('.um-row-checkbox');
            checkboxes.forEach(cb => cb.checked = e.target.checked);
            updateBulkActionBarState();
        });
    }

    // Event delegation on table body for row checkboxes
    const tbodyUsers = document.getElementById('tbl-users-directory');
    if (tbodyUsers) {
        tbodyUsers.addEventListener('change', (e) => {
            if (e.target && e.target.classList.contains('um-row-checkbox')) {
                updateBulkActionBarState();
            }
        });
    }

    // Close bulk action bar
    const btnBulkClose = document.getElementById('btn-um-bulk-close');
    if (btnBulkClose) {
        btnBulkClose.addEventListener('click', () => {
            document.querySelectorAll('.um-row-checkbox, #um-select-all').forEach(cb => cb.checked = false);
            updateBulkActionBarState();
        });
    }

    // Trigger Bulk Confirmation Modal
    const triggerBulkModal = (actionType, title, message) => {
        const checkedBoxes = document.querySelectorAll('.um-row-checkbox:checked');
        if (checkedBoxes.length === 0) return;

        umPendingBulkAction = actionType;
        const modalTitle = document.getElementById('um-bulk-confirm-title');
        const modalMsg = document.getElementById('um-bulk-confirm-message');
        
        if (modalTitle) modalTitle.textContent = title;
        if (modalMsg) modalMsg.textContent = message;

        window.openUmModal('um-modal-bulk-confirm');
    };

    const btnBulkActivate = document.getElementById('btn-um-bulk-activate');
    if (btnBulkActivate) {
        btnBulkActivate.addEventListener('click', () => {
            const count = document.querySelectorAll('.um-row-checkbox:checked').length;
            triggerBulkModal('activate', 'Bulk Activate Users', `Are you sure you want to ACTIVATE ${count} selected user accounts? They will gain system access.`);
        });
    }

    const btnBulkDeactivate = document.getElementById('btn-um-bulk-deactivate');
    if (btnBulkDeactivate) {
        btnBulkDeactivate.addEventListener('click', () => {
            const count = document.querySelectorAll('.um-row-checkbox:checked').length;
            triggerBulkModal('deactivate', 'Bulk Deactivate Users', `Are you sure you want to DEACTIVATE ${count} selected user accounts? Their system access will be revoked.`);
        });
    }

    const btnBulkDelete = document.getElementById('btn-um-bulk-delete');
    if (btnBulkDelete) {
        btnBulkDelete.addEventListener('click', () => {
            const count = document.querySelectorAll('.um-row-checkbox:checked').length;
            triggerBulkModal('delete', 'Bulk Delete Users', `Are you sure you want to PERMANENTLY DELETE ${count} selected user accounts? This action cannot be undone.`);
        });
    }

    // Execute Bulk Confirmation Action
    const btnExecuteBulkConfirm = document.getElementById('btn-um-execute-bulk-confirm');
    if (btnExecuteBulkConfirm) {
        btnExecuteBulkConfirm.addEventListener('click', async () => {
            const checkedBoxes = document.querySelectorAll('.um-row-checkbox:checked');
            const selectedIds = Array.from(checkedBoxes).map(cb => cb.dataset.id);
            if (selectedIds.length === 0 || !umPendingBulkAction) return;

            const btn = btnExecuteBulkConfirm;
            const origHtml = btn.innerHTML;

            try {
                btn.disabled = true;
                btn.innerHTML = 'Executing...';

                for (const userId of selectedIds) {
                    if (umPendingBulkAction === 'activate') {
                        await adminApi.toggleUserStatus(userId, true);
                    } else if (umPendingBulkAction === 'deactivate') {
                        await adminApi.toggleUserStatus(userId, false);
                    } else if (umPendingBulkAction === 'delete') {
                        await adminApi.deleteUser(userId);
                    }
                }

                window.closeUmModal('um-modal-bulk-confirm');
                alert(`Successfully processed bulk ${umPendingBulkAction} for ${selectedIds.length} users!`);
                await loadUsersView();
            } catch (err) {
                alert('Error executing bulk action: ' + (err.message || 'Server error'));
            } finally {
                btn.disabled = false;
                btn.innerHTML = origHtml;
                umPendingBulkAction = null;
                updateBulkActionBarState();
            }
        });
    }

    // 6. Context Menu Execution Actions
    // Execute Reset Password Action
    const btnExecuteReset = document.getElementById('btn-um-execute-reset');
    if (btnExecuteReset) {
        btnExecuteReset.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            const customPassInput = document.getElementById('um-reset-custom-pass');
            const newPassword = customPassInput ? customPassInput.value.trim() : '';
            const btn = btnExecuteReset;
            const origHtml = btn.innerHTML;
            try {
                btn.disabled = true;
                btn.innerHTML = 'Resetting...';
                const res = await adminApi.resetUserPassword(umActiveUserId, newPassword);
                window.closeUmModal('um-modal-confirm-reset');
                const generatedPass = (res && res.data && res.data.newPassword) ? res.data.newPassword : (newPassword || 'Reset successfully');
                alert(`Password reset successfully for User #${umActiveUserId}!\nTemporary Password: ${generatedPass}`);
            } catch (err) {
                alert('Failed to reset password: ' + (err.message || 'Server error'));
            } finally {
                btn.disabled = false;
                btn.innerHTML = origHtml;
            }
        });
    }

    // Execute Status Toggle Action
    const btnExecuteStatus = document.getElementById('btn-um-execute-status');
    if (btnExecuteStatus) {
        btnExecuteStatus.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            const user = umAllUsers.find(u => String(u.id) === String(umActiveUserId)) || umActiveUserObj;
            const currentActive = user ? user.active !== false : true;
            const btn = btnExecuteStatus;
            const origHtml = btn.innerHTML;
            try {
                btn.disabled = true;
                btn.innerHTML = 'Updating...';
                await adminApi.updateUserStatus(umActiveUserId, !currentActive);
                window.closeUmModal('um-modal-confirm-status');
                await loadUsersView();
            } catch (err) {
                alert('Failed to update status: ' + (err.message || 'Server error'));
            } finally {
                btn.disabled = false;
                btn.innerHTML = origHtml;
            }
        });
    }

    // Delete User Action -> Open Custom Delete Confirmation Modal
    const actDelete = document.getElementById('um-act-delete');
    if (actDelete) {
        actDelete.addEventListener('click', () => {
            document.getElementById('um-action-dropdown').style.display = 'none';
            if (!umActiveUserId) return;
            const user = umAllUsers.find(u => u.id === umActiveUserId) || umActiveUserObj;
            const nameEl = document.getElementById('um-confirm-del-name');
            const emailEl = document.getElementById('um-confirm-del-email');
            if (nameEl) nameEl.textContent = user ? (user.name || 'User #' + umActiveUserId) : `User #${umActiveUserId}`;
            if (emailEl) emailEl.textContent = user ? (user.email || '') : '';
            window.openUmModal('um-modal-confirm-delete');
        });
    }

    // Execute Delete User Action
    const btnExecuteDelete = document.getElementById('btn-um-execute-delete');
    if (btnExecuteDelete) {
        btnExecuteDelete.addEventListener('click', async () => {
            if (!umActiveUserId) return;
            const btn = btnExecuteDelete;
            const origHtml = btn.innerHTML;
            try {
                btn.disabled = true;
                btn.innerHTML = 'Deleting...';
                await adminApi.deleteUser(umActiveUserId);
                window.closeUmModal('um-modal-confirm-delete');
                await loadUsersView();
            } catch (err) {
                alert('Failed to delete user: ' + (err.message || 'Server error'));
            } finally {
                btn.disabled = false;
                btn.innerHTML = origHtml;
            }
        });
    }

    // 7. Form Submission Handlers
    const formCreate = document.getElementById('form-um-create');
    if (formCreate) {
        formCreate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const submitBtn = formCreate.querySelector('button[type="submit"]');
            const originalBtnHtml = submitBtn ? submitBtn.innerHTML : 'Create User';

            const activeCheckbox = document.getElementById('um-create-active');
            const data = {
                name: document.getElementById('um-create-name').value.trim(),
                email: document.getElementById('um-create-email').value.trim(),
                role: document.getElementById('um-create-role').value,
                password: document.getElementById('um-create-password').value,
                active: activeCheckbox ? activeCheckbox.checked : true,
                phone: document.getElementById('um-create-phone') ? document.getElementById('um-create-phone').value.trim() : null,
                department: document.getElementById('um-create-dept') ? document.getElementById('um-create-dept').value : null,
                sendWelcomeEmail: document.getElementById('um-create-send-email') ? document.getElementById('um-create-send-email').checked : true,
                notes: document.getElementById('um-create-notes') ? document.getElementById('um-create-notes').value.trim() : null
            };

            if (!data.name || !data.email || !data.password) {
                alert('Please fill in all required fields (Name, Email, Password).');
                return;
            }

            try {
                if (submitBtn) {
                    submitBtn.disabled = true;
                    submitBtn.innerHTML = 'Creating User...';
                }

                const res = await adminApi.createUser(data);
                window.closeUmModal('um-modal-create');
                formCreate.reset();
                await loadUsersView();
                alert(`User account "${data.name}" created successfully with role ${data.role}!`);
            } catch (err) {
                console.error('Create user error:', err);
                alert('Failed to create user account: ' + (err.message || 'Server error'));
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = originalBtnHtml;
                }
            }
        });
    }

    const formEdit = document.getElementById('form-um-edit');
    if (formEdit) {
        formEdit.addEventListener('submit', async (e) => {
            e.preventDefault();
            const userId = document.getElementById('um-edit-id').value;
            const data = {
                name: document.getElementById('um-edit-name').value,
                email: document.getElementById('um-edit-email').value,
                role: document.getElementById('um-edit-role').value,
                active: document.getElementById('um-edit-active').checked
            };
            try {
                await adminApi.updateUser(userId, data);
                window.closeUmModal('um-modal-edit');
                loadUsersView();
            } catch (err) {
                alert('Failed to update user account: ' + (err.message || 'Server error'));
            }
        });
    }

    const formEmail = document.getElementById('form-um-email');
    if (formEmail) {
        formEmail.addEventListener('submit', async (e) => {
            e.preventDefault();
            const userId = document.getElementById('um-email-user-id').value;
            const subject = document.getElementById('um-email-subject').value;
            const message = document.getElementById('um-email-message').value;
            try {
                await adminApi.sendUserEmail(userId, subject, message);
                window.closeUmModal('um-modal-email');
                alert('Email notification dispatched successfully!');
            } catch (err) {
                alert('Failed to send email: ' + (err.message || 'Server error'));
            }
        });
    }
}

function renderUmEvents(events) {
    const container = document.getElementById('um-event-list-container');
    if (!container) return;

    const badgeGradients = [
        'linear-gradient(135deg, #3B82F6, #1D4ED8)',
        'linear-gradient(135deg, #10B981, #047857)',
        'linear-gradient(135deg, #8B5CF6, #6D28D9)',
        'linear-gradient(135deg, #F59E0B, #B45309)'
    ];

    container.innerHTML = events.slice(0, 4).map((evt, idx) => {
        const initial = (evt.action || 'E').charAt(0).toUpperCase();
        const grad = badgeGradients[idx % badgeGradients.length];

        return `
            <div class="event-item">
                <div class="event-left">
                    <div class="event-badge" style="background:${grad};">${initial}</div>
                    <div class="event-details">
                        <h4>${escapeHtml(evt.action || 'System Event')}</h4>
                        <p>${escapeHtml(evt.details || 'Event logged by ' + (evt.actor || 'System'))}</p>
                    </div>
                </div>
                <span class="event-time">${escapeHtml(evt.timeAgo || 'Recently')}</span>
            </div>
        `;
    }).join('');
}

window.handleRoleChange = async function(userId, newRole) {
    try {
        await adminApi.updateUserRole(userId, newRole);
        console.log(`Updated User #${userId} role to ${newRole}`);
    } catch (err) {
        console.error('Failed to update role', err);
    }
};

window.handleStatusToggle = async function(userId, currentActive) {
    try {
        await adminApi.updateUserStatus(userId, !currentActive);
        loadUsersView();
    } catch (err) {
        console.error('Failed to toggle user status', err);
    }
};

let appAuditData = [
    {
        id: 1021,
        candidateName: 'Aarav Sharma',
        candidateEmail: 'aarav.sharma@gmail.com',
        candidatePhone: '+91 98765 43210',
        jobTitle: 'Backend Developer',
        company: 'TechNova Solutions',
        appliedOn: '4 Sept 2026, 10:12 PM',
        stage: 'Screening',
        avatarBg: '#3B82F6',
        summary: 'Aarav is a software engineer with 3+ years of experience in backend systems. Skilled in Java, Spring Boot, and cloud technologies. Strong problem-solving skills and has worked on scalable web applications.'
    },
    {
        id: 1020,
        candidateName: 'Sneha Patel',
        candidateEmail: 'sneha.patel@gmail.com',
        candidatePhone: '+91 98123 45678',
        jobTitle: 'Frontend Developer',
        company: 'InnovateX',
        appliedOn: '4 Sept 2026, 09:45 PM',
        stage: 'Technical Round',
        avatarBg: '#8B5CF6',
        summary: 'Sneha has 4 years of frontend development experience building reactive web interfaces with React, Redux, and TypeScript.'
    },
    {
        id: 1019,
        candidateName: 'Rohan Kulkarni',
        candidateEmail: 'rohan.kulkarni@gmail.com',
        candidatePhone: '+91 99887 66554',
        jobTitle: 'Product Manager',
        company: 'CloudWave',
        appliedOn: '4 Sept 2026, 08:30 PM',
        stage: 'HR Round',
        avatarBg: '#10B981',
        summary: 'Rohan has led product roadmaps and agile engineering sprints for cloud infrastructure tools.'
    },
    {
        id: 1018,
        candidateName: 'Neha Prasad',
        candidateEmail: 'neha.prasad@gmail.com',
        candidatePhone: '+91 97766 55443',
        jobTitle: 'QA Engineer',
        company: 'DataSphere',
        appliedOn: '3 Sept 2026, 11:10 PM',
        stage: 'Interview',
        avatarBg: '#F59E0B',
        summary: 'Neha specializes in automated end-to-end testing with Selenium, Cypress, and performance benchmarking.'
    },
    {
        id: 1017,
        candidateName: 'Vikram Tiwari',
        candidateEmail: 'vikram.tiwari@gmail.com',
        candidatePhone: '+91 96655 44332',
        jobTitle: 'DevOps Engineer',
        company: 'NextGen Labs',
        appliedOn: '2 Sept 2026, 06:30 PM',
        stage: 'Offer',
        avatarBg: '#EC4899',
        summary: 'Vikram manages Kubernetes clusters, CI/CD pipelines, and cloud infrastructure automation.'
    }
];

window.openAppDetailDrawer = function(appId) {
    const app = appAuditData.find(a => String(a.id) === String(appId)) || appAuditData[0];
    if (!app) return;

    setElText('app-drawer-candidate-name', app.candidateName);
    setElText('app-drawer-id', `#${app.id}`);
    setElText('app-drawer-candidate-sub', `✉ ${app.candidateEmail} • 📞 ${app.candidatePhone} • 📍 Bengaluru, Karnataka, India`);
    setElText('app-drawer-applied-on', app.appliedOn);
    setElText('app-drawer-job-title', app.jobTitle);
    setElText('app-drawer-company', app.company);
    setElText('app-drawer-info-job', app.jobTitle);
    setElText('app-drawer-info-applied', app.appliedOn);
    setElText('app-drawer-info-stage', app.stage);
    setElText('app-drawer-summary-text', app.summary);

    const avatar = document.getElementById('app-drawer-avatar');
    if (avatar) {
        avatar.textContent = app.candidateName.substring(0, 2).toUpperCase();
        avatar.style.background = app.avatarBg || '#3B82F6';
    }

    const splitContainer = document.getElementById('app-split-container');
    const sideDrawer = document.getElementById('app-side-drawer');

    if (splitContainer && sideDrawer) {
        splitContainer.classList.add('drawer-open');
        sideDrawer.style.display = 'block';
    }
};

window.closeAppDetailDrawer = function() {
    const splitContainer = document.getElementById('app-split-container');
    const sideDrawer = document.getElementById('app-side-drawer');

    if (splitContainer && sideDrawer) {
        splitContainer.classList.remove('drawer-open');
        sideDrawer.style.display = 'none';
    }
};

function renderApplicationsTable(list) {
    const tbody = document.getElementById('tbl-admin-apps');
    if (!tbody) return;
    tbody.innerHTML = list.map(app => `
        <tr style="cursor:pointer;" onclick="window.openAppDetailDrawer('${app.id}')">
            <td style="font-weight:600; color:#64748B;">#${app.id}</td>
            <td>
                <div style="display:flex; align-items:center; gap:8px;">
                    <div style="width:28px; height:28px; border-radius:50%; background:${app.avatarBg}; color:#FFF; font-weight:700; font-size:0.75rem; display:flex; align-items:center; justify-content:center;">
                        ${app.candidateName.substring(0,2).toUpperCase()}
                    </div>
                    <div>
                        <strong style="color:#0F172A; display:block;">${escapeHtml(app.candidateName)}</strong>
                        <span style="font-size:0.75rem; color:#64748B;">${escapeHtml(app.candidateEmail)}</span>
                    </div>
                </div>
            </td>
            <td><strong style="color:#334155;">${escapeHtml(app.jobTitle)}</strong></td>
            <td>
                <span style="display:inline-flex; align-items:center; gap:4px; font-weight:600; color:#475569;">
                    ${escapeHtml(app.company)}
                </span>
            </td>
            <td style="color:#64748B; font-size:0.8125rem;">${escapeHtml(app.appliedOn)}</td>
            <td><span class="role-badge user" style="background:#EFF6FF; color:#1D4ED8; border-color:#BFDBFE;">${escapeHtml(app.stage)}</span></td>
            <td style="text-align:right;">
                <button class="um-action-btn" title="View Application Details" onclick="event.stopPropagation(); window.openAppDetailDrawer('${app.id}')">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                </button>
            </td>
        </tr>
    `).join('');
}

async function loadApplicationsView() {
    const tbody = document.getElementById('tbl-admin-apps');
    if (!tbody) return;
    
    // Render default app data synchronously first
    renderApplicationsTable(appAuditData);

    try {
        const res = await adminApi.getAdminApplications(0, 10).catch(() => null);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            appAuditData = res.data.content.map((b, idx) => ({
                id: b.id || (1021 - idx),
                candidateName: b.applicantName || 'Candidate',
                candidateEmail: b.applicantEmail || 'candidate@gmail.com',
                candidatePhone: '+91 98765 43210',
                jobTitle: b.jobTitle || 'Developer',
                company: b.companyName || 'TechCorp',
                appliedOn: b.createdAt ? new Date(b.createdAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : '4 Sept 2026',
                stage: b.status || 'Screening',
                avatarBg: '#3B82F6',
                summary: 'Candidate application details.'
            }));
            renderApplicationsTable(appAuditData);
        }
    } catch (e) {
        console.error('Error loading applications view', e);
    }
}

/* --------------------------------------------------------------------------
   VIEW SPECIFIC DATA LOADERS: INTERVIEWS AUDIT
   -------------------------------------------------------------------------- */
let iaInterviewsData = [
    {
        id: 201,
        candidateName: 'Aarav Sharma',
        candidateEmail: 'aarav.sharma@gmail.com',
        candidatePhone: '+91 98765 43210',
        jobTitle: 'Backend Developer',
        company: 'TechNova Solutions',
        type: 'Technical',
        interviewers: [{ name: 'Rahul Mehta', role: 'Lead', initials: 'RM' }, { name: 'Sneha Jain', role: 'Senior Dev', initials: 'SJ' }],
        scheduledOn: '4 Sept 2026, 10:00 AM',
        duration: '60 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/xyz-abc-def',
        status: 'Scheduled',
        avatarBg: '#3B82F6',
        notes: [{ author: 'Rahul Mehta', time: '10 mins ago', text: 'Candidate confirmed participation via email. System checks completed.' }]
    },
    {
        id: 200,
        candidateName: 'Sneha Patel',
        candidateEmail: 'sneha.patel@gmail.com',
        candidatePhone: '+91 98123 45678',
        jobTitle: 'Frontend Developer',
        company: 'InnovateX',
        type: 'Technical',
        interviewers: [{ name: 'Anand Sharma', role: 'Lead UI Engineer', initials: 'AS' }],
        scheduledOn: '3 Sept 2026, 02:30 PM',
        duration: '45 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/ft-ui-innovate',
        status: 'Completed',
        avatarBg: '#9333EA',
        notes: [{ author: 'Anand Sharma', time: '1 day ago', text: 'Strong expertise in React and web performance optimization. Recommended for offer.' }]
    },
    {
        id: 199,
        candidateName: 'Rohan Kulkarni',
        candidateEmail: 'rohan.kulkarni@gmail.com',
        candidatePhone: '+91 99887 66554',
        jobTitle: 'Product Manager',
        company: 'CloudWave',
        type: 'HR',
        interviewers: [{ name: 'Pooja Deshmukh', role: 'HR Lead', initials: 'PD' }, { name: 'Vikas Rao', role: 'Director', initials: 'VR' }],
        scheduledOn: '3 Sept 2026, 11:00 AM',
        duration: '60 minutes',
        location: 'Zoom Video Conference',
        meetLink: 'https://zoom.us/j/9988776655',
        status: 'Completed',
        avatarBg: '#7C3AED',
        notes: []
    },
    {
        id: 198,
        candidateName: 'Neha Prasad',
        candidateEmail: 'neha.prasad@gmail.com',
        candidatePhone: '+91 97766 55443',
        jobTitle: 'QA Engineer',
        company: 'DataSphere',
        type: 'Technical',
        interviewers: [{ name: 'Sneha Jain', role: 'QA Lead', initials: 'SJ' }],
        scheduledOn: '2 Sept 2026, 04:00 PM',
        duration: '60 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/qa-datasphere',
        status: 'In Progress',
        avatarBg: '#10B981',
        notes: []
    },
    {
        id: 197,
        candidateName: 'Vikram Tiwari',
        candidateEmail: 'vikram.tiwari@gmail.com',
        candidatePhone: '+91 96655 44332',
        jobTitle: 'DevOps Engineer',
        company: 'NextGen Labs',
        type: 'Technical',
        interviewers: [{ name: 'Amit Kumar', role: 'DevOps Lead', initials: 'AK' }, { name: 'Karan Shah', role: 'SRE Specialist', initials: 'KS' }],
        scheduledOn: '2 Sept 2026, 01:00 PM',
        duration: '60 minutes',
        location: 'Microsoft Teams',
        meetLink: 'https://teams.microsoft.com/l/meetup/devops',
        status: 'Scheduled',
        avatarBg: '#F59E0B',
        notes: []
    },
    {
        id: 196,
        candidateName: 'Priya Nair',
        candidateEmail: 'priya.nair@gmail.com',
        candidatePhone: '+91 95544 33221',
        jobTitle: 'UI/UX Designer',
        company: 'DesignHub',
        type: 'HR',
        interviewers: [{ name: 'Rahul Mehta', role: 'HR Manager', initials: 'RM' }],
        scheduledOn: '1 Sept 2026, 03:30 PM',
        duration: '30 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/ux-designhub',
        status: 'Cancelled',
        avatarBg: '#EC4899',
        notes: []
    },
    {
        id: 195,
        candidateName: 'Karthik Reddy',
        candidateEmail: 'karthik.reddy@gmail.com',
        candidatePhone: '+91 94433 22110',
        jobTitle: 'Data Analyst',
        company: 'AnalytiQ',
        type: 'Technical',
        interviewers: [{ name: 'Sneha Jain', role: 'Analytics Lead', initials: 'SJ' }, { name: 'Rahul Mehta', role: 'Data Architect', initials: 'RM' }],
        scheduledOn: '1 Sept 2026, 11:00 AM',
        duration: '45 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/data-analytiq',
        status: 'Completed',
        avatarBg: '#059669',
        notes: []
    },
    {
        id: 194,
        candidateName: 'Isha Verma',
        candidateEmail: 'isha.verma@gmail.com',
        candidatePhone: '+91 93322 11009',
        jobTitle: 'Business Analyst',
        company: 'SynCore',
        type: 'Manager',
        interviewers: [{ name: 'Pooja Deshmukh', role: 'Product VP', initials: 'PD' }],
        scheduledOn: '31 Aug 2026, 02:00 PM',
        duration: '60 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/ba-syncore',
        status: 'Scheduled',
        avatarBg: '#8B5CF6',
        notes: []
    },
    {
        id: 193,
        candidateName: 'Aditya Singh',
        candidateEmail: 'aditya.singh@gmail.com',
        candidatePhone: '+91 92211 00998',
        jobTitle: 'Mobile Developer',
        company: 'AppStack',
        type: 'Technical',
        interviewers: [{ name: 'Amit Kumar', role: 'iOS Lead', initials: 'AK' }, { name: 'Rahul Mehta', role: 'Android Lead', initials: 'RM' }],
        scheduledOn: '30 Aug 2026, 10:30 AM',
        duration: '60 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/mobile-appstack',
        status: 'Completed',
        avatarBg: '#2563EB',
        notes: []
    },
    {
        id: 192,
        candidateName: 'Meera Iyer',
        candidateEmail: 'meera.iyer@gmail.com',
        candidatePhone: '+91 91100 99887',
        jobTitle: 'HR Executive',
        company: 'PeopleFirst',
        type: 'HR',
        interviewers: [{ name: 'Rahul Mehta', role: 'Talent Director', initials: 'RM' }],
        scheduledOn: '29 Aug 2026, 04:00 PM',
        duration: '30 minutes',
        location: 'Google Meet (Online)',
        meetLink: 'https://meet.google.com/hr-peoplefirst',
        status: 'Cancelled',
        avatarBg: '#DC2626',
        notes: []
    }
];

let iaActiveInterviewId = 201;
let iaSelectedRowIds = new Set();

window.loadInterviewsView = async function loadInterviewsView() {
    const tbody = document.getElementById('tbl-admin-interviews');
    if (!tbody) return;

    // Render local data synchronously first to avoid any blank view latency
    renderInterviewsAuditTable(iaInterviewsData);
    initIaEventsOnce();
    openInterviewDetailPanel(iaActiveInterviewId);

    try {
        const res = await adminApi.getAdminInterviews(0, 50).catch(() => null);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            iaInterviewsData = res.data.content.map((item, idx) => ({
                id: item.id || (201 - idx),
                candidateName: item.candidateName || 'Candidate',
                candidateEmail: item.candidateEmail || 'candidate@example.com',
                candidatePhone: item.candidatePhone || '+91 98765 43210',
                jobTitle: item.jobTitle || 'Software Engineer',
                company: item.companyName || 'Hyrr Partner',
                type: item.type || 'Technical',
                interviewers: item.interviewers || [{ name: item.interviewerName || 'Panel Lead', role: 'Lead', initials: 'PL' }],
                scheduledOn: item.scheduledTime ? new Date(item.scheduledTime).toLocaleString() : '4 Sept 2026, 10:00 AM',
                duration: item.duration || '60 minutes',
                location: item.location || 'Google Meet (Online)',
                meetLink: item.meetLink || 'https://meet.google.com/xyz-abc-def',
                status: item.status || 'Scheduled',
                avatarBg: item.avatarBg || '#2563EB',
                notes: item.notes || []
            }));
            renderInterviewsAuditTable(iaInterviewsData);
            openInterviewDetailPanel(iaActiveInterviewId);
        }
    } catch (e) {
        console.log('Using rich default Interviews Audit data');
    }
};

function getInitials(name) {
    if (!name || typeof name !== 'string') return 'US';
    const parts = name.trim().split(/\s+/);
    if (parts.length === 0 || !parts[0]) return 'US';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function renderInterviewsAuditTable(list) {
    const tbody = document.getElementById('tbl-admin-interviews');
    if (!tbody) return;

    // Update Summary KPI Numbers
    const total = list.length;
    const completed = list.filter(i => i.status === 'Completed').length;
    const upcoming = list.filter(i => i.status === 'Scheduled').length;
    const cancelled = list.filter(i => i.status === 'Cancelled').length;

    const setTxt = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };
    setTxt('ia-stat-total', total);
    setTxt('ia-stat-completed', completed);
    setTxt('ia-stat-upcoming', upcoming);
    setTxt('ia-stat-cancelled', cancelled);
    setTxt('ia-pagination-info', `Showing 1 to ${list.length} of ${total} interviews`);

    tbody.innerHTML = list.map(item => {
        const initials = getInitials(item.candidateName);
        const typeClass = (item.type || '').toLowerCase();
        const statusClass = (item.status || 'Scheduled').toLowerCase().replace(/\s+/g, '');

        let statusPillClass = 'blue';
        if (item.status === 'Completed') statusPillClass = 'green';
        else if (item.status === 'In Progress') statusPillClass = 'orange';
        else if (item.status === 'Cancelled') statusPillClass = 'red';

        const interviewersList = Array.isArray(item.interviewers) ? item.interviewers : [];
        const leadInterviewer = interviewersList[0] || { initials: 'RM' };
        const extraCount = Math.max(0, interviewersList.length - 1);
        const isSelected = iaActiveInterviewId === item.id;
        const isChecked = iaSelectedRowIds.has(item.id);

        return `
            <tr class="${isSelected ? 'selected-row' : ''}" onclick="window.openInterviewDetailPanel(${item.id})">
                <td style="text-align:center;" onclick="event.stopPropagation();">
                    <input type="checkbox" class="ia-row-check" data-id="${item.id}" ${isChecked ? 'checked' : ''} onchange="window.handleIaRowSelect(event, ${item.id})">
                </td>
                <td style="font-weight:700; color:#64748B;">#${item.id}</td>
                <td>
                    <div class="ia-cand-cell">
                        <div class="ia-avatar-sm" style="background:${item.avatarBg || '#2563EB'};">${initials}</div>
                        <div>
                            <div class="ia-cand-name">${escapeHtml(item.candidateName)}</div>
                            <div class="ia-cand-sub">${escapeHtml(item.candidateEmail)}</div>
                        </div>
                    </div>
                </td>
                <td>
                    <div style="font-weight:700; color:#0F172A;">${escapeHtml(item.jobTitle)}</div>
                    <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(item.company)}</div>
                </td>
                <td>
                    <span class="ia-type-pill ${typeClass}">${escapeHtml(item.type)}</span>
                </td>
                <td>
                    <div class="ia-interviewer-stack">
                        <span class="stack-av">${leadInterviewer.initials || getInitials(leadInterviewer.name)}</span>
                        ${extraCount > 0 ? `<span class="stack-count">+${extraCount}</span>` : ''}
                    </div>
                </td>
                <td style="font-size:0.78125rem; color:#475569; white-space:nowrap;">
                    ${escapeHtml(item.scheduledOn)}
                </td>
                <td>
                    <span class="ia-status-pill ${statusPillClass}">${escapeHtml(item.status)}</span>
                </td>
                <td style="text-align:right;" onclick="event.stopPropagation();">
                    <div class="um-action-group" style="justify-content:flex-end;">
                        <button class="um-action-btn" title="View Details" onclick="window.openInterviewDetailPanel(${item.id})">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        </button>
                        <button class="um-action-btn" title="Reschedule" onclick="window.openIaRescheduleModal(${item.id})">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        </button>
                        <button class="um-action-btn danger" title="Cancel Interview" onclick="window.openIaCancelModal(${item.id})">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

window.openInterviewDetailPanel = function(id) {
    iaActiveInterviewId = id;
    const item = iaInterviewsData.find(i => i.id === id) || iaInterviewsData[0];
    if (!item) return;

    // Highlight selected row in table
    renderInterviewsAuditTable(iaInterviewsData);

    const setTxt = (elId, val) => {
        const el = document.getElementById(elId);
        if (el) el.textContent = val || '';
    };

    const initials = getInitials(item.candidateName);
    setTxt('ia-panel-avatar', initials);
    setTxt('ia-panel-cand-name', item.candidateName);
    setTxt('ia-panel-cand-email', item.candidateEmail);
    setTxt('ia-panel-cand-phone', item.candidatePhone);
    setTxt('ia-panel-job', item.jobTitle);
    setTxt('ia-panel-company', item.company);
    setTxt('ia-panel-type', (item.type || 'Technical') + ' Interview');
    setTxt('ia-panel-time', item.scheduledOn);
    setTxt('ia-panel-duration', item.duration);
    setTxt('ia-panel-location', item.location);
    setTxt('ia-panel-status-val', item.status);
    setTxt('ia-panel-status-pill', item.status);

    // Update meeting link
    const linkEl = document.getElementById('ia-panel-meet-link');
    if (linkEl) {
        linkEl.href = item.meetLink || '#';
        linkEl.textContent = item.meetLink || 'N/A';
    }

    // Render Interviewers Stack
    const ivStack = document.getElementById('ia-panel-interviewers');
    if (ivStack) {
        const interviewersList = Array.isArray(item.interviewers) ? item.interviewers : [];
        ivStack.innerHTML = interviewersList.map(iv => `
            <div class="ia-interviewer-badge"><span class="badge-av">${escapeHtml(iv.initials || getInitials(iv.name))}</span> ${escapeHtml(iv.name || 'Interviewer')} (${escapeHtml(iv.role || 'Panel')})</div>
        `).join('');
    }

    // Update Status Pill Color
    const statusPill = document.getElementById('ia-panel-status-pill');
    if (statusPill) {
        statusPill.className = 'ia-status-pill ';
        if (item.status === 'Completed') statusPill.className += 'green';
        else if (item.status === 'In Progress') statusPill.className += 'orange';
        else if (item.status === 'Cancelled') statusPill.className += 'red';
        else statusPill.className += 'blue';
    }

    // Render Notes
    renderIaNotesList(item);

    const panel = document.getElementById('ia-detail-panel');
    if (panel) panel.style.display = 'block';
};

function renderIaNotesList(item) {
    const listEl = document.getElementById('ia-notes-list');
    if (!listEl) return;

    if (!item.notes || item.notes.length === 0) {
        listEl.innerHTML = `<div style="font-size:0.78125rem; color:#94A3B8; font-style:italic;">No notes added yet for this interview.</div>`;
    } else {
        listEl.innerHTML = item.notes.map(n => `
            <div class="ia-note-item">
                <div class="ia-note-meta"><strong>${escapeHtml(n.author)}</strong> • <span>${escapeHtml(n.time)}</span></div>
                <div class="ia-note-text">${escapeHtml(n.text)}</div>
            </div>
        `).join('');
    }
}

window.closeIaDetailPanel = function() {
    const panel = document.getElementById('ia-detail-panel');
    if (panel) panel.style.display = 'none';
};

window.handleIaRowSelect = function(e, id) {
    if (e.target.checked) {
        iaSelectedRowIds.add(id);
    } else {
        iaSelectedRowIds.delete(id);
    }
    const label = document.getElementById('ia-selected-label');
    if (label) label.textContent = `${iaSelectedRowIds.size} selected`;
};

window.openIaScheduleModal = function() {
    const form = document.getElementById('form-ia-schedule');
    if (form) form.reset();
    window.openUmModal('ia-modal-schedule');
};

window.openIaRescheduleModal = function(id) {
    const targetId = id || iaActiveInterviewId;
    document.getElementById('ia-resch-id').value = targetId;
    window.openUmModal('ia-modal-reschedule');
};

window.openIaCancelModal = function(id) {
    const targetId = id || iaActiveInterviewId;
    const item = iaInterviewsData.find(i => i.id === targetId);
    const candEl = document.getElementById('ia-cancel-cand-name');
    if (candEl && item) candEl.textContent = item.candidateName;
    window.openUmModal('ia-modal-confirm-cancel');
};

window.handleIaMarkCompleteCurrent = function() {
    const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
    if (item) {
        item.status = 'Completed';
        openInterviewDetailPanel(iaActiveInterviewId);
        alert(`Interview session for ${item.candidateName} marked as COMPLETED.`);
    }
};

window.handleIaRescheduleCurrent = function() {
    window.openIaRescheduleModal(iaActiveInterviewId);
};

window.handleIaCancelCurrent = function() {
    window.openIaCancelModal(iaActiveInterviewId);
};

window.handleIaEditCurrent = function() {
    window.openIaRescheduleModal(iaActiveInterviewId);
};

let iaEventsInitialized = false;
function initIaEventsOnce() {
    if (iaEventsInitialized) return;
    iaEventsInitialized = true;

    // Search input
    const searchInput = document.getElementById('ia-search-input');
    const filterStatus = document.getElementById('ia-filter-status');
    const filterType = document.getElementById('ia-filter-type');
    const filterJob = document.getElementById('ia-filter-job');
    const filterInterviewer = document.getElementById('ia-filter-interviewer');
    const btnReset = document.getElementById('btn-ia-reset');

    const applyIaFilters = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const statusVal = filterStatus ? filterStatus.value : '';
        const typeVal = filterType ? filterType.value : '';
        const jobVal = filterJob ? filterJob.value : '';
        const interviewerVal = filterInterviewer ? filterInterviewer.value : '';

        const filtered = iaInterviewsData.filter(i => {
            const matchesQuery = !query || 
                i.candidateName.toLowerCase().includes(query) || 
                i.jobTitle.toLowerCase().includes(query) ||
                i.company.toLowerCase().includes(query);
            const matchesStatus = !statusVal || (i.status === statusVal);
            const matchesType = !typeVal || (i.type === typeVal);
            const matchesJob = !jobVal || (i.jobTitle === jobVal);
            const matchesInterviewer = !interviewerVal || i.interviewers.some(iv => iv.name === interviewerVal);

            return matchesQuery && matchesStatus && matchesType && matchesJob && matchesInterviewer;
        });

        renderInterviewsAuditTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', applyIaFilters);
    if (filterStatus) filterStatus.addEventListener('change', applyIaFilters);
    if (filterType) filterType.addEventListener('change', applyIaFilters);
    if (filterJob) filterJob.addEventListener('change', applyIaFilters);
    if (filterInterviewer) filterInterviewer.addEventListener('change', applyIaFilters);

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (filterStatus) filterStatus.value = '';
            if (filterType) filterType.value = '';
            if (filterJob) filterJob.value = '';
            if (filterInterviewer) filterInterviewer.value = '';
            applyIaFilters();
        });
    }

    // Select all check
    const headerCheck = document.getElementById('ia-header-check');
    const selectAllCheck = document.getElementById('ia-select-all');
    const handleSelectAll = (checked) => {
        const rowChecks = document.querySelectorAll('.ia-row-check');
        rowChecks.forEach(cb => {
            cb.checked = checked;
            const id = Number(cb.getAttribute('data-id'));
            if (checked) iaSelectedRowIds.add(id);
            else iaSelectedRowIds.delete(id);
        });
        const label = document.getElementById('ia-selected-label');
        if (label) label.textContent = `${iaSelectedRowIds.size} selected`;
    };

    if (headerCheck) headerCheck.addEventListener('change', (e) => handleSelectAll(e.target.checked));
    if (selectAllCheck) selectAllCheck.addEventListener('change', (e) => handleSelectAll(e.target.checked));

    // Add note button
    const btnAddNote = document.getElementById('btn-ia-add-note');
    if (btnAddNote) {
        btnAddNote.addEventListener('click', () => {
            const input = document.getElementById('ia-input-note');
            if (!input || !input.value.trim()) return;
            const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
            if (item) {
                if (!item.notes) item.notes = [];
                item.notes.unshift({
                    author: 'Super Admin',
                    time: 'Just now',
                    text: input.value.trim()
                });
                input.value = '';
                renderIaNotesList(item);
            }
        });
    }

    // Modal Submit Handlers
    const formSchedule = document.getElementById('form-ia-schedule');
    if (formSchedule) {
        formSchedule.addEventListener('submit', async (e) => {
            e.preventDefault();
            const newObj = {
                id: Math.floor(Math.random() * 900) + 210,
                candidateName: document.getElementById('ia-sch-candidate').value.trim(),
                candidateEmail: 'candidate@example.com',
                candidatePhone: '+91 98765 43210',
                jobTitle: document.getElementById('ia-sch-job').value,
                company: 'TechNova Solutions',
                type: document.getElementById('ia-sch-type').value,
                interviewers: [{ name: document.getElementById('ia-sch-interviewer').value.trim() || 'Rahul Mehta', role: 'Lead', initials: 'RM' }],
                scheduledOn: document.getElementById('ia-sch-datetime').value ? new Date(document.getElementById('ia-sch-datetime').value).toLocaleString() : '5 Sept 2026, 10:00 AM',
                duration: '60 minutes',
                location: 'Google Meet (Online)',
                meetLink: 'https://meet.google.com/hyrr-new-session',
                status: 'Scheduled',
                avatarBg: '#2563EB',
                notes: []
            };

            iaInterviewsData.unshift(newObj);
            window.closeUmModal('ia-modal-schedule');
            renderInterviewsAuditTable(iaInterviewsData);
            openInterviewDetailPanel(newObj.id);
            alert(`Interview for ${newObj.candidateName} scheduled successfully!`);
        });
    }

    const formReschedule = document.getElementById('form-ia-reschedule');
    if (formReschedule) {
        formReschedule.addEventListener('submit', (e) => {
            e.preventDefault();
            const id = Number(document.getElementById('ia-resch-id').value);
            const dt = document.getElementById('ia-resch-datetime').value;
            const item = iaInterviewsData.find(i => i.id === id);
            if (item && dt) {
                item.scheduledOn = new Date(dt).toLocaleString();
                item.status = 'Scheduled';
                window.closeUmModal('ia-modal-reschedule');
                openInterviewDetailPanel(id);
                alert(`Interview rescheduled to ${item.scheduledOn}`);
            }
        });
    }

    const btnExecuteCancel = document.getElementById('btn-ia-execute-cancel');
    if (btnExecuteCancel) {
        btnExecuteCancel.addEventListener('click', () => {
            const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
            if (item) {
                item.status = 'Cancelled';
                window.closeUmModal('ia-modal-confirm-cancel');
                openInterviewDetailPanel(iaActiveInterviewId);
                alert(`Interview for ${item.candidateName} has been CANCELLED.`);
            }
        });
    }
}

async function loadAuditLogsView() {
    const tbody = document.getElementById('tbl-audit-logs');
    if (!tbody) return;
    tbody.innerHTML = `
        <tr>
            <td>${new Date().toLocaleString()}</td>
            <td><strong>USER_LOGIN</strong></td>
            <td>koramcharanya@gmail.com</td>
            <td>127.0.0.1</td>
            <td>Successful authentication via Password Provider</td>
        </tr>
        <tr>
            <td>${new Date(Date.now() - 86400000).toLocaleString()}</td>
            <td><strong>CONFIG_UPDATE</strong></td>
            <td>koramcharanya@gmail.com</td>
            <td>127.0.0.1</td>
            <td>Updated platform automation execution rules</td>
        </tr>
    `;
}

/* --------------------------------------------------------------------------
   GLOBAL SEARCH & KEYBOARD SHORTCUT (CTRL + K)
   -------------------------------------------------------------------------- */
function initGlobalSearch() {
    const searchInput = document.getElementById('admin-global-search');
    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            if (searchInput) searchInput.focus();
        }
    });
}

/* --------------------------------------------------------------------------
   QUICK ACTION BUTTONS NAVIGATION
   -------------------------------------------------------------------------- */
function initQuickActions() {
    const actionMap = {
        'qa-add-user': 'users',
        'qa-manage-roles': 'users',
        'qa-view-audit': 'audit-logs',
        'qa-sys-settings': 'settings',
        'qa-api-docs': 'api-docs',
        'qa-reports': 'dashboard',
        'qa-import-users': 'users',
        'qa-security-center': 'audit-logs',
        'qa-sys-status': 'system-health',
        'qa-support-feedback': 'support'
    };

    Object.entries(actionMap).forEach(([btnId, targetView]) => {
        const btn = document.getElementById(btnId);
        if (btn) {
            btn.addEventListener('click', () => {
                const navLink = document.getElementById(`nav-${targetView}`);
                if (navLink) navLink.click();
            });
        }
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
