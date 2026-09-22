import { storage } from '/js/core/storage.js';
import { companyApi, authApi } from './api.js';
import '/js/core/logout-guard.js';

// Auth Guard & BFCache Defense
function verifyCompanyAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyCompanyAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyCompanyAuth();
    }
});

let currentCompanyId = null;
let currentModalStep = 1;
let currentVerificationData = null;

const initCompanyApp = async () => {
    if (!verifyCompanyAuth()) return;
    // 1. User authentication & Header update
    try {
        const user = storage.getUser() || { name: 'Bhopal Reddy', role: 'COMPANY_OWNER' };
        setupUserProfile(user);
    } catch (e) { console.warn('setupUserProfile error:', e); }

    // 2. Date Widget Setup
    try { setupDateWidget(); } catch (e) { console.warn('setupDateWidget error:', e); }

    // 3. Setup Interactivity, Nav Handlers & Modal Popups FIRST
    try { setupNavHandlers(); } catch (e) { console.warn('setupNavHandlers error:', e); }
    try { setupMobileMenu(); } catch (e) { console.warn('setupMobileMenu error:', e); }
    try { setupModalHandlers(); } catch (e) { console.warn('setupModalHandlers error:', e); }
    try { setupTeamSectionHandlers(); } catch (e) { console.warn('setupTeamSectionHandlers error:', e); }
    try { setupInterviewDetailsModalHandlers(); } catch (e) { console.warn('setupInterviewDetailsModalHandlers error:', e); }
    try { setupScheduleInterviewModalHandlers(); } catch (e) { console.warn('setupScheduleInterviewModalHandlers error:', e); }
    try { setupCandidateProfileModalHandlers(); } catch (e) { console.warn('setupCandidateProfileModalHandlers error:', e); }
    try { setupProfileSectionHandlers(); } catch (e) { console.warn('setupProfileSectionHandlers error:', e); }
    try { setupOwnerProfileSectionHandlers(); } catch (e) { console.warn('setupOwnerProfileSectionHandlers error:', e); }
    try { setupHelpSupportHandlers(); } catch (e) { console.warn('setupHelpSupportHandlers error:', e); }
    try { setupTicketsSectionHandlers(); } catch (e) { console.warn('setupTicketsSectionHandlers error:', e); }
    try { setupAuditSectionHandlers(); } catch (e) { console.warn('setupAuditSectionHandlers error:', e); }
    try { setupVerificationSectionHandlers(); } catch (e) { console.warn('setupVerificationSectionHandlers error:', e); }
    try { setupGlobalHeaderAndSidebarHandlers(); } catch (e) { console.warn('setupGlobalHeaderAndSidebarHandlers error:', e); }

    // 4. Initialize Charts safely
    try { initOverviewLineChart(); } catch (e) { console.warn('initOverviewLineChart error:', e); }
    try { initStatusDonutChart(); } catch (e) { console.warn('initStatusDonutChart error:', e); }

    // 5. Try fetching real data from backend API with fallback to company ID 1
    try {
        const memberships = await companyApi.getMyMemberships();
        if (memberships && memberships.data && memberships.data.length > 0) {
            currentCompanyId = memberships.data[0].companyId;
        } else {
            currentCompanyId = 1;
        }
    } catch (e) {
        console.warn('getMyMemberships failed, defaulting currentCompanyId to 1:', e);
        currentCompanyId = 1;
    }

    if (currentCompanyId) {
        try {
            const stats = await companyApi.getDashboard(currentCompanyId);
            if (stats && stats.data) {
                updateDashboardStats(stats.data);
            }
        } catch (e) {
            console.warn('Could not load dashboard stats:', e);
        }

        loadVerificationData(currentCompanyId);
        await loadTeamSectionData(currentCompanyId);
        await loadJobsSectionData(currentCompanyId);
        await loadApplicationsSectionData(currentCompanyId);
        await loadProfileSectionData(currentCompanyId);
        await loadInterviewsSectionData();
        await loadCandidatesSectionData();
        await loadAnalyticsSectionData();
        loadTicketsSectionData();
        loadAuditSectionData(currentCompanyId);
    }
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCompanyApp);
} else {
    initCompanyApp();
}

function showToast(message, type = 'success') {
    let container = document.getElementById('co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'co-toast-container';
        container.style.cssText = 'position:fixed; top:24px; right:24px; z-index:999999; display:flex; flex-direction:column; gap:10px; max-width:420px; width:calc(100vw - 48px); pointer-events:none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.style.cssText = 'pointer-events:auto; display:flex; align-items:center; justify-content:space-between; gap:12px; padding:12px 16px; border-radius:10px; font-size:0.84375rem; font-weight:600; box-shadow:0 10px 25px -5px rgba(15,23,42,0.15), 0 4px 6px -2px rgba(15,23,42,0.05); transition:all 0.3s cubic-bezier(0.16, 1, 0.3, 1); opacity:0; transform:translateX(30px);';

    let iconSvg = '';
    if (type === 'success') {
        toast.style.backgroundColor = '#ECFDF5';
        toast.style.color = '#065F46';
        toast.style.border = '1px solid #A7F3D0';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2.5" style="flex-shrink:0;"><polyline points="20 6 9 17 4 12"/></svg>`;
    } else if (type === 'error') {
        toast.style.backgroundColor = '#FEF2F2';
        toast.style.color = '#991B1B';
        toast.style.border = '1px solid #FCA5A5';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2.5" style="flex-shrink:0;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>`;
    } else {
        toast.style.backgroundColor = '#EFF6FF';
        toast.style.color = '#1E40AF';
        toast.style.border = '1px solid #BFDBFE';
        iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5" style="flex-shrink:0;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`;
    }

    toast.innerHTML = `
        <div style="display:flex; align-items:center; gap:10px; overflow:hidden;">
            ${iconSvg}
            <span style="word-break:break-word;">${message}</span>
        </div>
        <button type="button" style="background:none; border:none; color:inherit; font-size:1.1rem; cursor:pointer; opacity:0.7; padding:0; line-height:1;" onclick="this.parentElement.remove()">✕</button>
    `;

    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateX(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(30px)';
        setTimeout(() => toast.remove(), 300);
    }, 4500);
}

function setupUserProfile(user) {
    const userNameEl = document.getElementById('user-profile-name');
    const greetingNameEl = document.getElementById('greeting-user-name');
    const avatarCircle = document.getElementById('user-avatar-circle');
    const popoverNameEl = document.getElementById('popover-user-name');
    const popoverRoleEl = document.getElementById('popover-user-role');
    const popoverAvatar = document.getElementById('popover-avatar-circle');

    const displayName = user.name || 'Bhopal Reddy';
    const displayRole = user.role === 'COMPANY_OWNER' ? 'Company Owner' : (user.role || 'Company Owner');
    const firstName = displayName.split(' ')[0];
    const initials = displayName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'BR';

    if (userNameEl) userNameEl.textContent = displayName;
    if (greetingNameEl) greetingNameEl.textContent = firstName;
    if (avatarCircle) avatarCircle.textContent = initials;

    if (popoverNameEl) popoverNameEl.textContent = displayName;
    if (popoverRoleEl) popoverRoleEl.textContent = displayRole;
    if (popoverAvatar) popoverAvatar.textContent = initials;
}

function setupDateWidget() {
    const dateStrEl = document.getElementById('date-card-string');
    if (!dateStrEl) return;

    const now = new Date();
    const options = { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' };
    const formatted = now.toLocaleDateString('en-GB', options);
    dateStrEl.textContent = formatted;
}

function setupGlobalHeaderAndSidebarHandlers() {
    const helpCard = document.querySelector('.co-help-card');
    if (helpCard) {
        helpCard.addEventListener('click', (e) => {
            e.preventDefault();
            showToast('HirrApp Support: Email support@hirrapp.com or call +1 (800) 555-0199 for assistance.', 'info');
        });
    }

    const notifBtn = document.querySelector('.co-notif-btn');
    if (notifBtn) {
        notifBtn.addEventListener('click', (e) => {
            e.preventDefault();
            showToast('Notifications: You have 2 new invitations pending acceptance.', 'info');
        });
    }

    // Profile Popover Toggle & Action Handlers
    const sidebarProfileBtn = document.getElementById('sidebar-user-profile');
    const popoverMenu = document.getElementById('profile-popover-menu');

    if (sidebarProfileBtn && popoverMenu) {
        sidebarProfileBtn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            popoverMenu.classList.toggle('show');
        });

        document.addEventListener('click', (e) => {
            if (!popoverMenu.contains(e.target) && !sidebarProfileBtn.contains(e.target)) {
                popoverMenu.classList.remove('show');
            }
        });

        popoverMenu.addEventListener('click', (e) => {
            const upgradeBtn = e.target.closest('#popover-item-upgrade');
            if (upgradeBtn) {
                popoverMenu.classList.remove('show');
                openUpgradePlanModal();
                return;
            }

            const profileBtn = e.target.closest('#popover-item-profile');
            if (profileBtn) {
                popoverMenu.classList.remove('show');
                const userProfileNavItem = document.querySelector('.co-nav-item[data-target="view-user-profile"]');
                if (userProfileNavItem) {
                    userProfileNavItem.click();
                } else {
                    const navItems = document.querySelectorAll('.co-nav-item');
                    const viewSections = document.querySelectorAll('.co-view-section');
                    navItems.forEach(i => i.classList.remove('active'));
                    viewSections.forEach(sec => sec.classList.remove('active'));
                    const targetSec = document.getElementById('view-user-profile');
                    if (targetSec) targetSec.classList.add('active');
                    loadOwnerProfileSectionData();
                }
                return;
            }

            const ticketsBtn = e.target.closest('#popover-item-tickets');
            if (ticketsBtn) {
                popoverMenu.classList.remove('show');
                const navItems = document.querySelectorAll('.co-nav-item');
                const viewSections = document.querySelectorAll('.co-view-section');
                navItems.forEach(i => i.classList.remove('active'));
                viewSections.forEach(sec => sec.classList.remove('active'));
                const targetSec = document.getElementById('view-tickets');
                if (targetSec) targetSec.classList.add('active');
                loadTicketsSectionData();
                return;
            }

            const settingsBtn = e.target.closest('#popover-item-settings');
            if (settingsBtn) {
                popoverMenu.classList.remove('show');
                const settingsNavItem = document.querySelector('.co-nav-item[data-target="view-settings"]');
                if (settingsNavItem) {
                    settingsNavItem.click();
                } else {
                    showToast('Workspace Settings: Configuration settings are accessible in Company Profile.', 'info');
                }
                return;
            }

            const helpBtn = e.target.closest('#popover-item-help');
            if (helpBtn) {
                popoverMenu.classList.remove('show');
                const helpNavItem = document.querySelector('.co-nav-item[data-target="view-help-support"]');
                if (helpNavItem) {
                    helpNavItem.click();
                } else {
                    const navItems = document.querySelectorAll('.co-nav-item');
                    const viewSections = document.querySelectorAll('.co-view-section');
                    navItems.forEach(i => i.classList.remove('active'));
                    viewSections.forEach(sec => sec.classList.remove('active'));
                    const targetSec = document.getElementById('view-help-support');
                    if (targetSec) targetSec.classList.add('active');
                }
                return;
            }

            const logoutBtn = e.target.closest('#popover-item-logout');
            if (logoutBtn) {
                popoverMenu.classList.remove('show');
                showToast('Logging out of HirrApp...', 'info');
                setTimeout(async () => {
                    try {
                        await authApi.logout();
                    } catch (err) {
                        // authApi.logout() handles errors internally, but as a fallback:
                        storage.clearAuth();
                        window.location.replace('/auth/login/');
                    }
                }, 300);
                return;
            }
        });
    }

    // Modal Event Listeners
    setupUpgradeModalHandlers();
    setupOwnerProfileModalHandlers();

    const searchInput = document.querySelector('.co-search-input');
    if (searchInput) {
        searchInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                const val = searchInput.value.trim();
                if (val) {
                    const teamNavItem = document.querySelector('.co-nav-item[data-target="view-team"]');
                    if (teamNavItem) teamNavItem.click();
                    const teamSearch = document.getElementById('input-search-team');
                    if (teamSearch) {
                        teamSearch.value = val;
                        teamSearch.dispatchEvent(new Event('input'));
                    }
                    showToast(`Searching for "${val}" across workspace...`, 'info');
                }
            }
        });
    }
}

let overviewLineChartInstance = null;
let statusDonutChartInstance = null;

function initOverviewLineChart(labels, appData, shortlistData, interviewData) {
    if (typeof Chart === 'undefined') return;
    const ctx = document.getElementById('lineChartOverview');
    if (!ctx) return;

    if (overviewLineChartInstance) {
        overviewLineChartInstance.destroy();
        overviewLineChartInstance = null;
    }

    const chartContext = ctx.getContext('2d');

    const gradBlue = chartContext.createLinearGradient(0, 0, 0, 220);
    gradBlue.addColorStop(0, 'rgba(59, 130, 246, 0.25)');
    gradBlue.addColorStop(1, 'rgba(59, 130, 246, 0.0)');

    const gradGreen = chartContext.createLinearGradient(0, 0, 0, 220);
    gradGreen.addColorStop(0, 'rgba(16, 185, 129, 0.22)');
    gradGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

    const gradPurple = chartContext.createLinearGradient(0, 0, 0, 220);
    gradPurple.addColorStop(0, 'rgba(139, 92, 246, 0.2)');
    gradPurple.addColorStop(1, 'rgba(139, 92, 246, 0.0)');

    const chartLabels = labels || ['Sep 1', 'Sep 2', 'Sep 3', 'Sep 4', 'Sep 5', 'Sep 6', 'Sep 7'];
    const applications = appData || [25, 36, 48, 42, 54, 46, 72];
    const shortlisted = shortlistData || [10, 15, 22, 24, 30, 28, 38];
    const interviews = interviewData || [4, 6, 10, 11, 12, 14, 18];

    const maxVal = Math.max(...applications, ...shortlisted, ...interviews, 10);
    const suggestedMax = Math.ceil(maxVal * 1.25 / 10) * 10;

    overviewLineChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: chartLabels,
            datasets: [
                {
                    label: 'Applications',
                    data: applications,
                    borderColor: '#3B82F6',
                    backgroundColor: gradBlue,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#3B82F6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Shortlisted',
                    data: shortlisted,
                    borderColor: '#10B981',
                    backgroundColor: gradGreen,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#10B981',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Interviews',
                    data: interviews,
                    borderColor: '#8B5CF6',
                    backgroundColor: gradPurple,
                    borderWidth: 3,
                    tension: 0.45,
                    fill: true,
                    pointBackgroundColor: '#8B5CF6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    mode: 'index',
                    intersect: false,
                    backgroundColor: '#0F172A',
                    titleColor: '#FFFFFF',
                    bodyColor: '#94A3B8',
                    padding: 12,
                    cornerRadius: 8
                }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } }
                },
                y: {
                    min: 0,
                    suggestedMax: suggestedMax,
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } },
                    grid: { color: '#F1F5F9', drawBorder: false }
                }
            }
        }
    });
}

function initStatusDonutChart(counts) {
    if (typeof Chart === 'undefined') return;
    const ctx = document.getElementById('donutChartStatus');
    if (!ctx) return;

    if (statusDonutChartInstance) {
        statusDonutChartInstance.destroy();
        statusDonutChartInstance = null;
    }

    const doughnutData = counts || [0, 0, 0, 0, 0];
    const total = doughnutData.reduce((a, b) => a + b, 0);

    const centerValEl = document.querySelector('.co-donut-center-val');
    if (centerValEl) {
        centerValEl.textContent = total;
    }

    const legendItems = document.querySelectorAll('.co-status-legend-list .co-status-legend-item');
    if (legendItems && legendItems.length >= 5) {
        doughnutData.forEach((count, idx) => {
            const item = legendItems[idx];
            if (item) {
                const countEl = item.querySelector('.co-status-count');
                const pctEl = item.querySelector('.co-status-pct');
                const pct = total > 0 ? Math.round((count / total) * 100) : 0;

                if (countEl) countEl.textContent = count;
                if (pctEl) pctEl.textContent = `${pct}%`;
            }
        });
    }

    statusDonutChartInstance = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['New', 'Under Review', 'Shortlisted', 'Interviewed', 'Hired'],
            datasets: [{
                data: doughnutData,
                backgroundColor: ['#3B82F6', '#38BDF8', '#10B981', '#F97316', '#EAB308'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: '76%',
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    padding: 10,
                    cornerRadius: 8,
                    callbacks: {
                        label: function(context) {
                            const totalVal = context.dataset.data.reduce((a, b) => a + b, 0);
                            const val = context.raw;
                            const pct = totalVal > 0 ? Math.round((val / totalVal) * 100) : 0;
                            return ` ${context.label}: ${val} (${pct}%)`;
                        }
                    }
                }
            }
        }
    });
}

function setupNavHandlers() {
    const navItems = document.querySelectorAll('.co-nav-item');
    const viewSections = document.querySelectorAll('.co-view-section');

    navItems.forEach(item => {
        item.addEventListener('click', (e) => {
            const targetId = item.getAttribute('data-target');
            
            navItems.forEach(i => i.classList.remove('active'));
            item.classList.add('active');

            if (targetId && document.getElementById(targetId)) {
                viewSections.forEach(sec => sec.classList.remove('active'));
                const targetSec = document.getElementById(targetId);
                targetSec.classList.add('active');

                if (targetId === 'view-verification') {
                    loadVerificationData(currentCompanyId || 1);
                } else if (targetId === 'view-team') {
                    loadTeamSectionData(currentCompanyId || 1);
                } else if (targetId === 'view-jobs') {
                    loadJobsSectionData(currentCompanyId || 1);
                } else if (targetId === 'view-applications') {
                    initAppSourceDonutChart();
                    loadApplicationsSectionData(currentCompanyId || 1);
                } else if (targetId === 'view-interviews') {
                    loadInterviewsSectionData();
                } else if (targetId === 'view-candidates') {
                    loadCandidatesSectionData();
                } else if (targetId === 'view-analytics') {
                    loadAnalyticsSectionData();
                } else if (targetId === 'view-profile') {
                    loadProfileSectionData(currentCompanyId || 1);
                } else if (targetId === 'view-user-profile') {
                    loadOwnerProfileSectionData();
                } else if (targetId === 'view-tickets') {
                    loadTicketsSectionData();
                } else if (targetId === 'view-audit') {
                    setupAuditSectionHandlers();
                    loadAuditSectionData(currentCompanyId || 1);
                } else if (targetId === 'view-help-support') {
                    setupHelpSupportHandlers();
                }
            }
        });
    });

    const hash = window.location.hash.replace('#', '');
    if (hash === 'verification') {
        const verifNavItem = document.querySelector('.co-nav-item[data-target="view-verification"]');
        if (verifNavItem) verifNavItem.click();
    } else if (hash === 'team') {
        const teamNavItem = document.querySelector('.co-nav-item[data-target="view-team"]');
        if (teamNavItem) teamNavItem.click();
    } else if (hash === 'jobs') {
        const jobsNavItem = document.querySelector('.co-nav-item[data-target="view-jobs"]');
        if (jobsNavItem) jobsNavItem.click();
    } else if (hash === 'applications') {
        const appNavItem = document.querySelector('.co-nav-item[data-target="view-applications"]');
        if (appNavItem) appNavItem.click();
    } else if (hash === 'interviews') {
        const intNavItem = document.querySelector('.co-nav-item[data-target="view-interviews"]');
        if (intNavItem) intNavItem.click();
    } else if (hash === 'candidates') {
        const candNavItem = document.querySelector('.co-nav-item[data-target="view-candidates"]');
        if (candNavItem) candNavItem.click();
    } else if (hash === 'analytics') {
        const anNavItem = document.querySelector('.co-nav-item[data-target="view-analytics"]');
        if (anNavItem) anNavItem.click();
    } else if (hash === 'tickets') {
        const tNavItem = document.querySelector('#popover-item-tickets');
        if (tNavItem) tNavItem.click();
    } else if (hash === 'audit') {
        const auditNavItem = document.querySelector('.co-nav-item[data-target="view-audit"]');
        if (auditNavItem) auditNavItem.click();
    } else if (hash === 'user-profile' || hash === 'profile') {
        const profNavItem = document.querySelector('.co-nav-item[data-target="view-user-profile"]') || document.querySelector('.co-nav-item[data-target="view-profile"]');
        if (profNavItem) profNavItem.click();
    } else if (hash === 'help-support' || hash === 'help') {
        const helpNavItem = document.querySelector('.co-nav-item[data-target="view-help-support"]');
        if (helpNavItem) helpNavItem.click();
    }

    setupJobsSectionHandlers();
    setupApplicationsSectionHandlers();
    setupInterviewsSectionHandlers();
    setupCandidatesSectionHandlers();
}

function setupJobsSectionHandlers() {
    // 1. Tab switching handlers
    const tabBtns = document.querySelectorAll('.jb-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            filterJobsTable();
        });
    });

    // 2. Search & Select filter inputs
    const searchInput = document.getElementById('jb-search-input');
    const deptSelect = document.getElementById('jb-filter-dept');
    const locSelect = document.getElementById('jb-filter-location');
    const statusSelect = document.getElementById('jb-filter-status');

    if (searchInput) searchInput.addEventListener('input', filterJobsTable);
    if (deptSelect) deptSelect.addEventListener('change', filterJobsTable);
    if (locSelect) locSelect.addEventListener('change', filterJobsTable);
    if (statusSelect) statusSelect.addEventListener('change', filterJobsTable);

    // 3. Create job trigger buttons
    document.querySelectorAll('.btn-trigger-create-job').forEach(btn => {
        btn.addEventListener('click', () => {
            openCreateJobModal();
        });
    });

    // 4. View job modal handlers
    setupViewJobModalHandlers();

    // 5. Job Row Action Menu (Three Dots ⋮) handler
    setupJobRowActionDropdown();

    // 6. Pagination button handlers with smooth animation
    const paginationContainer = document.getElementById('jb-pagination-container');
    if (paginationContainer) {
        paginationContainer.addEventListener('click', (e) => {
            const btn = e.target.closest('.jb-page-btn');
            if (!btn || btn.disabled || btn.classList.contains('disabled')) return;

            let targetPage = currentJobsPage;
            if (btn.id === 'jb-page-prev') {
                targetPage = Math.max(1, currentJobsPage - 1);
            } else if (btn.id === 'jb-page-next') {
                targetPage = currentJobsPage + 1;
            } else if (btn.hasAttribute('data-page')) {
                targetPage = parseInt(btn.getAttribute('data-page'), 10);
            }

            if (targetPage !== currentJobsPage) {
                const tbody = document.getElementById('jb-table-body');
                if (tbody) tbody.classList.add('page-transition');
                currentJobsPage = targetPage;
                setTimeout(() => {
                    filterJobsTable();
                    if (tbody) tbody.classList.remove('page-transition');
                }, 140);
            }
        });
    }
}

async function loadJobsSectionData(companyId) {
    if (!companyId) return;

    // 1. Fetch Stats
    try {
        const statsRes = await companyApi.getCompanyJobStats(companyId);
        if (statsRes && statsRes.data) {
            const s = statsRes.data;
            const totalEl = document.getElementById('jb-stat-total-val');
            const activeEl = document.getElementById('jb-stat-active-val');
            const pausedEl = document.getElementById('jb-stat-paused-val');
            const closedEl = document.getElementById('jb-stat-closed-val');

            if (totalEl) totalEl.textContent = s.totalJobs ?? 0;
            if (activeEl) activeEl.textContent = s.activeJobs ?? 0;
            if (pausedEl) pausedEl.textContent = s.pausedJobs ?? 0;
            if (closedEl) closedEl.textContent = s.closedJobs ?? 0;
        }
    } catch (e) {
        console.warn('Failed to fetch company job stats:', e);
    }

    // 2. Fetch Jobs List
    try {
        const jobsRes = await companyApi.getCompanyJobs(companyId);
        if (jobsRes && jobsRes.data) {
            const jobsList = Array.isArray(jobsRes.data) ? jobsRes.data : (jobsRes.data.content || []);
            renderJobsTable(jobsList);
        }
    } catch (e) {
        console.warn('Failed to fetch company jobs:', e);
    }
}

function renderJobsTable(jobs) {
    const tbody = document.getElementById('jb-table-body');
    const overviewTbody = document.getElementById('co-overview-jobs-tbody');

    if (overviewTbody) {
        if (!jobs || jobs.length === 0) {
            overviewTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 24px; color: #64748B;">No recent job postings</td></tr>`;
        } else {
            overviewTbody.innerHTML = jobs.slice(0, 5).map(job => `
                <tr>
                    <td>
                        <div class="co-job-cell">
                            <div class="co-job-icon-badge">&lt;/&gt;</div>
                            <div><div class="co-cell-main">${escapeHtml(job.title || 'Job Posting')}</div><div class="co-cell-sub">${escapeHtml(job.department || 'General')}</div></div>
                        </div>
                    </td>
                    <td><strong>${job.applicationsCount ?? job.applicationCount ?? 0}</strong></td>
                    <td><span class="co-badge-active">${escapeHtml(job.status || 'Active')}</span></td>
                    <td>${job.createdOnFormatted || job.createdAtFormatted || 'Recently'}</td>
                    <td style="text-align: right;"><button class="co-btn-action" title="Options">⋮</button></td>
                </tr>
            `).join('');
        }
    }

    if (!tbody) return;

    if (!jobs || jobs.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align:center; padding: 36px; color: #64748B;">
                    <div style="font-weight:600; font-size:1rem; margin-bottom:4px;">No jobs found</div>
                    <div style="font-size:0.8125rem;">Create a new job posting to get started.</div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = jobs.map(job => {
        const status = job.status || 'Active';
        const statusLower = status.toLowerCase();
        const statusClass = statusLower === 'active' ? 'active' : statusLower === 'paused' ? 'paused' : statusLower === 'draft' ? 'draft' : 'closed';
        const formattedStatus = status.charAt(0).toUpperCase() + status.slice(1).toLowerCase();

        const title = escapeHtml(job.title || 'Job Posting');
        const jobCode = escapeHtml(job.reqCode || job.jobCode || '#HIRR-000');
        const dept = escapeHtml(job.department || 'General');
        const location = escapeHtml(job.location || 'Remote');
        const workMode = escapeHtml(job.workMode || 'Full-time');
        const appsCount = job.applicationsCount ?? job.applicationCount ?? 0;
        const createdDate = job.createdOnFormatted || job.createdAtFormatted || 'Recently';

        return `
            <tr data-status="${formattedStatus}" data-dept="${dept}" data-title="${title}" data-job-id="${job.id}">
                <td>
                    <div class="jb-title-cell">
                        <div class="jb-job-name">${title}</div>
                        <div class="jb-job-code">${jobCode}</div>
                    </div>
                </td>
                <td class="jb-text-muted">${dept}</td>
                <td>
                    <div class="jb-loc-cell">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        <div>
                            <div class="jb-loc-city">${location}</div>
                            <div class="jb-loc-type">${workMode}</div>
                        </div>
                    </div>
                </td>
                <td class="jb-apps-count">${appsCount}</td>
                <td><span class="jb-status-badge ${statusClass}">${formattedStatus}</span></td>
                <td class="jb-text-muted">${createdDate}</td>
                <td style="text-align: right;">
                    <div class="jb-actions-cell">
                        <button class="jb-btn-view" data-job-id="${job.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            <span>View</span>
                        </button>
                        <button class="jb-btn-more" data-job-id="${job.id}">⋮</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    filterJobsTable();
}

let pendingJobConfirmAction = null;

function openJobActionConfirmModal(actionType, row) {
    if (!row) return;
    const modal = document.getElementById('modal-job-action-confirm');
    if (!modal) return;

    pendingJobConfirmAction = { actionType, row };

    const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
    const statusBadge = row.querySelector('.jb-status-badge');
    const currentStatus = (statusBadge?.textContent || '').trim().toLowerCase();

    const iconWrapper = document.getElementById('job-confirm-icon-wrapper');
    const titleEl = document.getElementById('job-confirm-modal-title');
    const subtitleEl = document.getElementById('job-confirm-modal-subtitle');
    const msgEl = document.getElementById('job-confirm-message');
    const submitBtn = document.getElementById('btn-submit-job-confirm');

    if (actionType === 'toggle-status') {
        const isPaused = currentStatus === 'paused';
        if (isPaused) {
            if (titleEl) titleEl.textContent = 'Resume Job Posting';
            if (subtitleEl) subtitleEl.textContent = 'Reactivate this job for candidate applications';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to resume the job posting for <strong>"${escapeHtml(title)}"</strong>? This will make it active and visible to candidates again.`;
            if (submitBtn) {
                submitBtn.textContent = 'Resume Posting';
                submitBtn.style.backgroundColor = '#10B981';
                submitBtn.style.boxShadow = '0 4px 12px -2px rgba(16, 185, 129, 0.4)';
            }
            if (iconWrapper) {
                iconWrapper.style.backgroundColor = '#ECFDF5';
                iconWrapper.style.color = '#10B981';
                iconWrapper.style.borderColor = '#A7F3D0';
                iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polygon points="5 3 19 12 5 21 5 3"/></svg>`;
            }
        } else {
            if (titleEl) titleEl.textContent = 'Pause Job Posting';
            if (subtitleEl) subtitleEl.textContent = 'Temporarily pause candidate applications';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to pause the job posting for <strong>"${escapeHtml(title)}"</strong>? This will temporarily hide it from active candidate searches.`;
            if (submitBtn) {
                submitBtn.textContent = 'Pause Posting';
                submitBtn.style.backgroundColor = '#F59E0B';
                submitBtn.style.boxShadow = '0 4px 12px -2px rgba(245, 158, 11, 0.4)';
            }
            if (iconWrapper) {
                iconWrapper.style.backgroundColor = '#FEF3C7';
                iconWrapper.style.color = '#D97706';
                iconWrapper.style.borderColor = '#FDE68A';
                iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>`;
            }
        }
    } else if (actionType === 'clone') {
        if (titleEl) titleEl.textContent = 'Clone Job Posting';
        if (subtitleEl) subtitleEl.textContent = 'Duplicate job details into new draft';
        if (msgEl) msgEl.innerHTML = `Are you sure you want to create a duplicate copy of <strong>"${escapeHtml(title)}"</strong>? The job creation modal will launch pre-filled.`;
        if (submitBtn) {
            submitBtn.textContent = 'Clone Job';
            submitBtn.style.backgroundColor = '#2563EB';
            submitBtn.style.boxShadow = '0 4px 12px -2px rgba(37, 99, 235, 0.4)';
        }
        if (iconWrapper) {
            iconWrapper.style.backgroundColor = '#EFF6FF';
            iconWrapper.style.color = '#2563EB';
            iconWrapper.style.borderColor = '#BFDBFE';
            iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>`;
        }
    } else if (actionType === 'close') {
        if (titleEl) titleEl.textContent = 'Close Job Posting';
        if (subtitleEl) subtitleEl.textContent = 'Permanently close this job opening';
        if (msgEl) msgEl.innerHTML = `Are you sure you want to close the job posting for <strong>"${escapeHtml(title)}"</strong>? Closed jobs can no longer receive new candidate applications.`;
        if (submitBtn) {
            submitBtn.textContent = 'Close Posting';
            submitBtn.style.backgroundColor = '#EF4444';
            submitBtn.style.boxShadow = '0 4px 12px -2px rgba(239, 68, 68, 0.4)';
        }
        if (iconWrapper) {
            iconWrapper.style.backgroundColor = '#FEF2F2';
            iconWrapper.style.color = '#EF4444';
            iconWrapper.style.borderColor = '#FCA5A5';
            iconWrapper.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`;
        }
    }

    modal.classList.add('show', 'active');
}

function closeJobActionConfirmModal() {
    const modal = document.getElementById('modal-job-action-confirm');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
    pendingJobConfirmAction = null;
}

function setupJobRowActionDropdown() {
    const dropdown = document.getElementById('jb-row-action-dropdown');
    if (!dropdown) return;

    let activeJobRow = null;

    document.addEventListener('click', (e) => {
        const moreBtn = e.target.closest('.jb-btn-more');
        if (moreBtn) {
            e.stopPropagation();
            activeJobRow = moreBtn.closest('tr');
            if (activeJobRow) {
                const rect = moreBtn.getBoundingClientRect();
                const statusBadge = activeJobRow.querySelector('.jb-status-badge');
                const currentStatus = (statusBadge?.textContent || '').trim().toLowerCase();
                const isPaused = currentStatus === 'paused';
                const toggleText = document.getElementById('jb-dropdown-toggle-text');
                if (toggleText) toggleText.textContent = isPaused ? 'Resume Job Posting' : 'Pause Job Posting';

                dropdown.style.display = 'block';
                dropdown.style.top = `${rect.bottom + 4}px`;
                dropdown.style.left = `${Math.min(rect.right - 220, window.innerWidth - 240)}px`;
            }
            return;
        }

        // Close dropdown when clicking outside
        if (dropdown && !dropdown.contains(e.target)) {
            dropdown.style.display = 'none';
        }
    });

    // Confirmation Modal Event Handlers
    const closeConfirmBtn = document.getElementById('btn-close-job-confirm');
    const cancelConfirmBtn = document.getElementById('btn-cancel-job-confirm');
    const submitConfirmBtn = document.getElementById('btn-submit-job-confirm');

    if (closeConfirmBtn) closeConfirmBtn.addEventListener('click', closeJobActionConfirmModal);
    if (cancelConfirmBtn) cancelConfirmBtn.addEventListener('click', closeJobActionConfirmModal);

    if (submitConfirmBtn) {
        submitConfirmBtn.addEventListener('click', async () => {
            if (!pendingJobConfirmAction || !pendingJobConfirmAction.row) {
                closeJobActionConfirmModal();
                return;
            }

            const { actionType, row } = pendingJobConfirmAction;
            const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
            const dept = row.getAttribute('data-dept') || row.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
            const locCity = row.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
            const statusBadge = row.querySelector('.jb-status-badge');
            const jobId = row.getAttribute('data-job-id');

            if (actionType === 'toggle-status') {
                const isPaused = statusBadge ? statusBadge.textContent.trim().toLowerCase() === 'paused' : false;
                const newStatus = isPaused ? 'ACTIVE' : 'PAUSED';

                if (jobId && currentCompanyId) {
                    try {
                        await companyApi.updateJobStatus(currentCompanyId, jobId, newStatus);
                        showToast(`Job posting ${isPaused ? 'resumed' : 'paused'} successfully.`, isPaused ? 'success' : 'info');
                        await loadJobsSectionData(currentCompanyId);
                    } catch (e) {
                        showToast('Failed to update job status', 'error');
                    }
                } else if (statusBadge) {
                    if (isPaused) {
                        statusBadge.textContent = 'Active';
                        statusBadge.className = 'jb-status-badge active';
                        row.setAttribute('data-status', 'Active');
                        showToast('Job posting resumed successfully.', 'success');
                    } else {
                        statusBadge.textContent = 'Paused';
                        statusBadge.className = 'jb-status-badge paused';
                        row.setAttribute('data-status', 'Paused');
                        showToast('Job posting paused.', 'info');
                    }
                    filterJobsTable();
                }
            } else if (actionType === 'clone') {
                showToast(`Cloned job posting for "${title}". Pre-filling creation modal...`, 'info');
                openCreateJobModalWithDetails({
                    title: `${title} (Copy)`,
                    dept: dept,
                    location: locCity,
                    type: 'Full Time',
                    exp: '3 - 5 Years',
                    openings: '3',
                    desc: `Cloned job description for ${title}`
                });
            } else if (actionType === 'close') {
                if (jobId && currentCompanyId) {
                    try {
                        await companyApi.updateJobStatus(currentCompanyId, jobId, 'CLOSED');
                        showToast('Job posting closed successfully.', 'warning');
                        await loadJobsSectionData(currentCompanyId);
                    } catch (e) {
                        showToast('Failed to close job', 'error');
                    }
                } else if (statusBadge) {
                    statusBadge.textContent = 'Closed';
                    statusBadge.className = 'jb-status-badge closed';
                    row.setAttribute('data-status', 'Closed');
                    showToast('Job posting closed.', 'warning');
                    filterJobsTable();
                }
            }

            closeJobActionConfirmModal();
        });
    }

    // 1. View Job Details
    const actView = document.getElementById('jb-dropdown-action-view');
    if (actView) {
        actView.addEventListener('click', () => {
            if (activeJobRow) {
                openViewJobModal(activeJobRow);
            }
            dropdown.style.display = 'none';
        });
    }

    // 2. Edit Job Details
    const actEdit = document.getElementById('jb-dropdown-action-edit');
    if (actEdit) {
        actEdit.addEventListener('click', () => {
            if (activeJobRow) {
                const title = activeJobRow.getAttribute('data-title') || activeJobRow.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
                const dept = activeJobRow.getAttribute('data-dept') || activeJobRow.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
                const locCity = activeJobRow.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
                openCreateJobModalWithDetails({
                    title: title,
                    dept: dept,
                    location: locCity,
                    type: 'Full Time',
                    exp: '3 - 5 Years',
                    openings: '3',
                    desc: `Job description for ${title}`
                });
            }
            dropdown.style.display = 'none';
        });
    }

    // 3. Pause / Resume Job Posting -> Trigger Confirmation Hover Modal
    const actToggle = document.getElementById('jb-dropdown-action-toggle-status');
    if (actToggle) {
        actToggle.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('toggle-status', activeJobRow);
            }
        });
    }

    // 4. Clone / Duplicate Job -> Trigger Confirmation Hover Modal
    const actClone = document.getElementById('jb-dropdown-action-clone');
    if (actClone) {
        actClone.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('clone', activeJobRow);
            }
        });
    }

    // 5. Share Job Link
    const actShare = document.getElementById('jb-dropdown-action-share');
    if (actShare) {
        actShare.addEventListener('click', () => {
            if (activeJobRow) {
                const code = activeJobRow.querySelector('.jb-job-code')?.textContent || '#HIRR-001';
                const shareUrl = `${window.location.origin}/jobs/${code.replace('#', '')}`;
                navigator.clipboard.writeText(shareUrl).then(() => {
                    showToast('Job link copied to clipboard!', 'success');
                }).catch(() => {
                    showToast('Job link copied!', 'success');
                });
            }
            dropdown.style.display = 'none';
        });
    }

    // 6. Export Candidates (CSV)
    const actExport = document.getElementById('jb-dropdown-action-export');
    if (actExport) {
        actExport.addEventListener('click', () => {
            if (activeJobRow) {
                const title = activeJobRow.getAttribute('data-title') || 'Job';
                showToast(`Exporting candidate data for "${title}"... Candidate_List.csv will download shortly.`, 'success');
            }
            dropdown.style.display = 'none';
        });
    }

    // 7. Close Job Posting -> Trigger Confirmation Hover Modal
    const actClose = document.getElementById('jb-dropdown-action-close-job');
    if (actClose) {
        actClose.addEventListener('click', () => {
            dropdown.style.display = 'none';
            if (activeJobRow) {
                openJobActionConfirmModal('close', activeJobRow);
            }
        });
    }
}

let vjDonutChartInstance = null;

function initVjDonutChart(data = [26, 10, 3, 9]) {
    const canvas = document.getElementById('vjDonutChartCanvas');
    if (!canvas) return;

    if (vjDonutChartInstance) {
        vjDonutChartInstance.destroy();
        vjDonutChartInstance = null;
    }

    vjDonutChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['In Review', 'Shortlisted', 'Hired', 'Rejected'],
            datasets: [{
                data: data,
                backgroundColor: ['#3B82F6', '#10B981', '#EAB308', '#EF4444'],
                borderWidth: 0,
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
                    padding: 10,
                    cornerRadius: 8,
                    callbacks: {
                        label: function(context) {
                            const total = context.dataset.data.reduce((a, b) => a + b, 0);
                            const val = context.raw;
                            const pct = Math.round((val / total) * 100);
                            return ` ${context.label}: ${val} (${pct}%)`;
                        }
                    }
                }
            }
        }
    });
}

function setupViewJobModalHandlers() {
    const viewJobModal = document.getElementById('modal-view-job-details');
    if (!viewJobModal) return;

    // Delegate click on View buttons in jobs table
    document.addEventListener('click', (e) => {
        const viewBtn = e.target.closest('.jb-btn-view');
        if (viewBtn) {
            const row = viewBtn.closest('tr');
            if (row) {
                openViewJobModal(row);
            }
        }
    });

    // Close handlers
    const closeBtn = document.getElementById('btn-close-view-job-modal');
    const closeFooterBtn = document.getElementById('btn-close-view-job-footer');
    if (closeBtn) closeBtn.addEventListener('click', closeViewJobModal);
    if (closeFooterBtn) closeFooterBtn.addEventListener('click', closeViewJobModal);

    // Subtabs switching
    const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetTab = btn.getAttribute('data-vj-tab');
            document.querySelectorAll('.vj-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`vj-tab-${targetTab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
            }
        });
    });

    // Copy description button handler
    const copyDescBtn = document.getElementById('btn-vj-copy-desc');
    if (copyDescBtn) {
        copyDescBtn.addEventListener('click', () => {
            const descText = document.getElementById('vj-info-desc')?.innerText || '';
            navigator.clipboard.writeText(descText).then(() => {
                showToast('Job description copied to clipboard!', 'success');
            }).catch(() => {
                showToast('Failed to copy description', 'error');
            });
        });
    }

    // Filter Applications in Applications Subtab
    const appSearch = document.getElementById('vj-app-search');
    const appStageSelect = document.getElementById('vj-app-filter-stage');
    if (appSearch) appSearch.addEventListener('input', filterModalApplications);
    if (appStageSelect) appStageSelect.addEventListener('change', filterModalApplications);

    // Filter Interviews in Interviews Subtab
    document.querySelectorAll('.vj-pill-tab').forEach(pill => {
        pill.addEventListener('click', () => {
            document.querySelectorAll('.vj-pill-tab').forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            const filterVal = pill.getAttribute('data-interview-filter');

            document.querySelectorAll('.vj-interview-card').forEach(card => {
                const cardStatus = card.getAttribute('data-int-status') || '';
                if (filterVal === 'all' || cardStatus === filterVal) {
                    card.style.display = 'flex';
                } else {
                    card.style.display = 'none';
                }
            });
        });
    });

    // Related Job Switch Handler
    document.addEventListener('click', (e) => {
        const switchBtn = e.target.closest('.btn-switch-vj-job');
        if (switchBtn) {
            const jobId = switchBtn.getAttribute('data-job-id');
            const targetCode = switchBtn.getAttribute('data-job-code');
            let targetRow = null;
            if (jobId) {
                targetRow = document.querySelector(`#jb-table-body tr[data-job-id="${jobId}"]`);
            }
            if (!targetRow && targetCode) {
                targetRow = Array.from(document.querySelectorAll('#jb-table-body tr')).find(r => r.innerText.includes(targetCode));
            }
            if (targetRow) {
                openViewJobModal(targetRow);
                showToast(`Switched view to ${targetCode || 'job'}`, 'info');
            } else if (jobId && currentCompanyId) {
                companyApi.getJobDetails(currentCompanyId, jobId).then(res => {
                    if (res && res.data) {
                        populateViewJobModalData(res.data);
                        showToast(`Switched view to job #${jobId}`, 'info');
                    }
                }).catch(() => {
                    showToast(`Viewing details for ${targetCode || jobId}`, 'info');
                });
            }
        }
    });

    // More Button & Dropdown Functionality
    const btnMore = document.getElementById('btn-vj-more');
    const moreDropdown = document.getElementById('vj-more-dropdown');
    if (btnMore && moreDropdown) {
        btnMore.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVisible = moreDropdown.style.display === 'block';
            moreDropdown.style.display = isVisible ? 'none' : 'block';
        });

        document.addEventListener('click', (e) => {
            if (!btnMore.contains(e.target) && !moreDropdown.contains(e.target)) {
                moreDropdown.style.display = 'none';
            }
        });
    }

    const toggleStatusBtn = document.getElementById('vj-act-toggle-status');
    const toggleStatusText = document.getElementById('vj-act-toggle-status-text');
    const shareBtn = document.getElementById('vj-act-share');
    const cloneBtn = document.getElementById('vj-act-clone');
    const exportBtn = document.getElementById('vj-act-export');
    const closeJobBtn = document.getElementById('vj-act-close-job');

    if (toggleStatusBtn) {
        toggleStatusBtn.addEventListener('click', () => {
            const statusEl = document.getElementById('vj-job-status');
            if (statusEl) {
                const isPaused = statusEl.textContent.trim().toLowerCase() === 'paused';
                if (isPaused) {
                    statusEl.textContent = 'Active';
                    statusEl.className = 'vj-status-badge active';
                    if (toggleStatusText) toggleStatusText.textContent = 'Pause Job Posting';
                    showToast('Job posting resumed.', 'success');
                } else {
                    statusEl.textContent = 'Paused';
                    statusEl.className = 'vj-status-badge paused';
                    if (toggleStatusText) toggleStatusText.textContent = 'Resume Job Posting';
                    showToast('Job posting paused.', 'info');
                }
            }
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (shareBtn) {
        shareBtn.addEventListener('click', () => {
            const jobCode = document.getElementById('vj-job-code')?.textContent || '#HIRR-001';
            const shareUrl = `${window.location.origin}/jobs/${jobCode.replace('#', '')}`;
            navigator.clipboard.writeText(shareUrl).then(() => {
                showToast('Job link copied to clipboard!', 'success');
            }).catch(() => {
                showToast('Job link copied!', 'success');
            });
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (cloneBtn) {
        cloneBtn.addEventListener('click', () => {
            const title = document.getElementById('vj-job-title')?.textContent || 'Frontend Developer';
            showToast(`Cloned job posting for "${title}". Pre-filling creation modal...`, 'info');
            if (moreDropdown) moreDropdown.style.display = 'none';
            closeViewJobModal();
            openCreateJobModalWithDetails({
                title: `${title} (Copy)`,
                dept: document.getElementById('vj-info-dept')?.textContent || 'Engineering',
                location: 'Bangalore, KA',
                type: 'Full Time',
                exp: '3 - 5 Years',
                openings: '3',
                desc: document.getElementById('vj-info-desc')?.textContent?.trim() || ''
            });
        });
    }

    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            showToast('Candidate data export started! Candidate_List.csv will download shortly.', 'success');
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    if (closeJobBtn) {
        closeJobBtn.addEventListener('click', () => {
            const statusEl = document.getElementById('vj-job-status');
            if (statusEl) {
                statusEl.textContent = 'Closed';
                statusEl.className = 'vj-status-badge closed';
                if (toggleStatusText) toggleStatusText.textContent = 'Reopen Job Posting';
            }
            showToast('Job posting closed.', 'warning');
            if (moreDropdown) moreDropdown.style.display = 'none';
        });
    }

    // Connect Edit Job button to pre-fill Create Job modal
    const btnEdit = document.getElementById('btn-vj-edit');
    if (btnEdit) {
        btnEdit.addEventListener('click', () => {
            const title = document.getElementById('vj-job-title')?.textContent || 'Frontend Developer';
            const dept = document.getElementById('vj-info-dept')?.textContent || 'Engineering';
            const desc = document.getElementById('vj-info-desc')?.textContent?.trim() || '';

            closeViewJobModal();
            openCreateJobModalWithDetails({
                title: title,
                dept: dept,
                location: 'Bangalore, KA',
                type: 'Full Time',
                exp: '3 - 5 Years',
                openings: '5',
                desc: desc
            });
        });
    }

    // Contact Hiring Manager button handler
    const btnVjContact = document.getElementById('btn-vj-contact');
    if (btnVjContact) {
        btnVjContact.addEventListener('click', () => {
            const name = document.querySelector('.vj-user-name')?.textContent || 'Priya Nair';
            const role = document.querySelector('.vj-user-role')?.textContent || 'Hiring Manager';
            openContactManagerModal({ name, role });
        });
    }

    setupContactManagerModalHandlers();
}

function openContactManagerModal(data = {}) {
    const modal = document.getElementById('modal-contact-manager');
    if (!modal) return;

    const name = data.name || 'Priya Nair';
    const role = data.role || 'Hiring Manager';

    const titleEl = document.getElementById('cnt-modal-user-title');
    const nameEl = document.getElementById('cnt-user-name');
    const roleEl = document.getElementById('cnt-user-role');
    const avatarEl = document.getElementById('cnt-user-avatar');

    if (titleEl) titleEl.textContent = `Contact ${name}`;
    if (nameEl) nameEl.textContent = name;
    if (roleEl) roleEl.textContent = role;
    if (avatarEl) avatarEl.textContent = getInitials(name);

    modal.classList.add('show', 'active');
}

function closeContactManagerModal() {
    const modal = document.getElementById('modal-contact-manager');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
}

function setupContactManagerModalHandlers() {
    const closeBtn = document.getElementById('btn-close-contact-modal');
    if (closeBtn) closeBtn.addEventListener('click', closeContactManagerModal);

    // Subtabs switching
    const subtabBtns = document.querySelectorAll('.cnt-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const targetTab = btn.getAttribute('data-cnt-tab');
            document.querySelectorAll('.cnt-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });
            const targetPane = document.getElementById(`cnt-pane-${targetTab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
            }
        });
    });

    // Message Character Counter
    const messageTextarea = document.getElementById('cnt-message-text');
    const charCounter = document.getElementById('cnt-char-counter');
    if (messageTextarea && charCounter) {
        messageTextarea.addEventListener('input', () => {
            charCounter.textContent = `${messageTextarea.value.length}/1000`;
        });
    }

    // Quick Templates Pills
    const templatePills = document.querySelectorAll('.cnt-tpl-pill[data-template]');
    templatePills.forEach(pill => {
        pill.addEventListener('click', () => {
            templatePills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');

            const tplType = pill.getAttribute('data-template');
            const selectEl = document.getElementById('cnt-subject-select');

            if (tplType === 'discuss') {
                if (selectEl) selectEl.value = 'Candidate Shortlist Review';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nI wanted to discuss the Frontend Developer position and get your input on the shortlisted candidates. Please let me know a convenient time for a quick discussion.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'interview') {
                if (selectEl) selectEl.value = 'Interview Scheduling Feedback';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nPlease review the upcoming interview schedules for the Frontend Developer candidates and confirm availability.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'update') {
                if (selectEl) selectEl.value = 'Job Requisition Details';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nHere is a status update regarding the hiring progress and candidate pipeline for the open role.\n\nThanks,\nBhopal Reddy`;
                }
            } else if (tplType === 'general') {
                if (selectEl) selectEl.value = 'General Query';
                if (messageTextarea) {
                    messageTextarea.value = `Hi Priya,\n\nReaching out regarding a general query about the job requisition details.\n\nThanks,\nBhopal Reddy`;
                }
            }

            if (messageTextarea && charCounter) {
                charCounter.textContent = `${messageTextarea.value.length}/1000`;
            }
        });
    });

    // File Attachment Handler
    const btnAttach = document.getElementById('btn-cnt-attach');
    const fileInput = document.getElementById('cnt-file-input');
    const attachNote = document.getElementById('cnt-attach-note');

    if (btnAttach && fileInput) {
        btnAttach.addEventListener('click', () => fileInput.click());
        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files.length > 0) {
                const fileName = fileInput.files[0].name;
                if (attachNote) attachNote.textContent = `Attached: ${fileName}`;
                showToast(`File attached: ${fileName}`, 'info');
            }
        });
    }

    // Send Message Handler
    const btnSend = document.getElementById('btn-cnt-send-message');
    if (btnSend) {
        btnSend.addEventListener('click', () => {
            const userName = document.getElementById('cnt-user-name')?.textContent || 'Priya Nair';
            showToast(`Message sent successfully to ${userName}!`, 'success');
            closeContactManagerModal();
        });
    }

    // Copy buttons in Email & Call panes
    const copyEmailBtn = document.getElementById('btn-cnt-copy-email');
    if (copyEmailBtn) {
        copyEmailBtn.addEventListener('click', () => {
            const email = document.getElementById('cnt-user-email-val')?.textContent || 'priya.nair@company.com';
            navigator.clipboard.writeText(email).then(() => {
                showToast('Email address copied to clipboard!', 'success');
            });
        });
    }

    const copyPhoneBtn = document.getElementById('btn-cnt-copy-phone');
    if (copyPhoneBtn) {
        copyPhoneBtn.addEventListener('click', () => {
            const phone = document.getElementById('cnt-user-phone-val')?.textContent || '+91 98765 43210';
            navigator.clipboard.writeText(phone).then(() => {
                showToast('Phone number copied to clipboard!', 'success');
            });
        });
    }
}

function filterModalApplications() {
    const searchText = (document.getElementById('vj-app-search')?.value || '').toLowerCase();
    const stageVal = document.getElementById('vj-app-filter-stage')?.value || '';

    const rows = document.querySelectorAll('#vj-app-table-body tr');
    rows.forEach(row => {
        const text = row.innerText.toLowerCase();
        const matchesSearch = !searchText || text.includes(searchText);
        const matchesStage = !stageVal || text.includes(stageVal.toLowerCase());

        row.style.display = (matchesSearch && matchesStage) ? '' : 'none';
    });
}

async function openViewJobModal(row) {
    const modal = document.getElementById('modal-view-job-details');
    if (!modal) return;

    const jobId = row.getAttribute('data-job-id');
    if (jobId && currentCompanyId) {
        try {
            const res = await companyApi.getJobDetails(currentCompanyId, jobId);
            if (res && res.data) {
                populateViewJobModalData(res.data);
                modal.classList.add('show', 'active');

                // Reset subtabs navigation
                const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
                subtabBtns.forEach(b => b.classList.remove('active'));
                const overviewTabBtn = document.querySelector('.vj-subtab-btn[data-vj-tab="overview"]');
                if (overviewTabBtn) overviewTabBtn.classList.add('active');

                document.querySelectorAll('.vj-tab-pane').forEach(pane => {
                    pane.style.display = 'none';
                });
                const overviewPane = document.getElementById('vj-tab-overview');
                if (overviewPane) overviewPane.style.display = 'block';

                return;
            }
        } catch (e) {
            console.warn('Failed to load job details from API, using DOM fallback:', e);
        }
    }

    const title = row.getAttribute('data-title') || row.querySelector('.jb-job-name')?.textContent || 'Frontend Developer';
    const code = row.querySelector('.jb-job-code')?.textContent || '#HIRR-001';
    const dept = row.getAttribute('data-dept') || row.querySelector('td:nth-child(2)')?.textContent || 'Engineering';
    const loc = row.querySelector('.jb-loc-city')?.textContent || 'Bangalore, KA';
    const status = row.getAttribute('data-status') || row.querySelector('.jb-status-badge')?.textContent || 'Active';
    const appsCount = row.querySelector('.jb-apps-count')?.textContent || '48';
    const createdDate = row.querySelector('td:nth-child(6)')?.textContent || 'Sep 6, 2025';

    // Update modal DOM elements
    const titleEl = document.getElementById('vj-job-title');
    const infoTitleEl = document.getElementById('vj-info-title');
    const statusEl = document.getElementById('vj-job-status');
    const codeEl = document.getElementById('vj-job-code');
    const postedEl = document.getElementById('vj-job-posted');
    const deptEl = document.getElementById('vj-info-dept');
    const locEl = document.getElementById('vj-info-location');
    const appsTotalEl = document.getElementById('vj-app-total');
    const tabAppsCountEl = document.getElementById('vj-tab-apps-count');
    const donutValEl = document.getElementById('vj-donut-val');

    if (titleEl) titleEl.textContent = title;
    if (infoTitleEl) infoTitleEl.textContent = title;
    if (codeEl) codeEl.textContent = code;
    if (postedEl) postedEl.textContent = `Posted on ${createdDate}`;
    if (deptEl) deptEl.textContent = dept;
    if (locEl) locEl.textContent = `${loc}, India`;
    if (appsTotalEl) appsTotalEl.textContent = appsCount;
    if (tabAppsCountEl) tabAppsCountEl.textContent = appsCount;
    if (donutValEl) donutValEl.textContent = appsCount;

    if (statusEl) {
        statusEl.textContent = status;
        statusEl.className = `vj-status-badge ${status.toLowerCase()}`;
    }

    // Reset subtabs navigation
    const subtabBtns = document.querySelectorAll('.vj-subtab-btn');
    subtabBtns.forEach(b => b.classList.remove('active'));
    const overviewTabBtn = document.querySelector('.vj-subtab-btn[data-vj-tab="overview"]');
    if (overviewTabBtn) overviewTabBtn.classList.add('active');

    document.querySelectorAll('.vj-tab-pane').forEach(pane => {
        pane.style.display = 'none';
    });
    const overviewPane = document.getElementById('vj-tab-overview');
    if (overviewPane) overviewPane.style.display = 'block';

    modal.classList.add('show', 'active');

    // Initialize Chart.js doughnut graph
    setTimeout(() => {
        initVjDonutChart([26, 10, 3, 9]);
    }, 50);
}

function populateViewJobModalData(job) {
    const titleEl = document.getElementById('vj-job-title');
    const infoTitleEl = document.getElementById('vj-info-title');
    const statusEl = document.getElementById('vj-job-status');
    const codeEl = document.getElementById('vj-job-code');
    const postedEl = document.getElementById('vj-job-posted');
    const deptEl = document.getElementById('vj-info-dept');
    const locEl = document.getElementById('vj-info-location');
    const appsTotalEl = document.getElementById('vj-app-total');
    const tabAppsCountEl = document.getElementById('vj-tab-apps-count');
    const tabInterviewsCountEl = document.getElementById('vj-tab-interviews-count');
    const donutValEl = document.getElementById('vj-donut-val');
    const descEl = document.getElementById('vj-info-desc');
    const typeEl = document.getElementById('vj-info-type');
    const expEl = document.getElementById('vj-info-exp');
    const openingsEl = document.getElementById('vj-info-openings');
    const workmodeEl = document.getElementById('vj-info-workmode');
    const salaryEl = document.getElementById('vj-info-salary');
    const postedByNameEl = document.querySelector('.vj-user-name');
    const postedByRoleEl = document.querySelector('.vj-user-role');
    const postedByAvatarEl = document.querySelector('.vj-avatar-circle');

    const jobTitle = job.title || 'Untitled Job';
    const jobCode = job.reqCode || job.jobCode || `#HIRR-${String(job.id || 1).padStart(3, '0')}`;
    const postedDate = job.createdOnFormatted || job.createdAtFormatted || 'Sep 6, 2025';
    const jobDept = job.department || 'Engineering';
    const jobLoc = job.location ? (job.location.includes('India') ? job.location : `${job.location}, India`) : 'Bangalore, KA, India';
    const jobSalary = job.salaryRange || job.salaryRangeFormatted || '₹ 8,00,000 – ₹ 15,00,000 PA';

    if (titleEl) titleEl.textContent = jobTitle;
    if (infoTitleEl) infoTitleEl.textContent = jobTitle;
    if (codeEl) codeEl.textContent = jobCode;
    if (postedEl) postedEl.textContent = `Posted on ${postedDate}`;
    if (deptEl) deptEl.textContent = jobDept;
    if (locEl) locEl.textContent = jobLoc;
    if (typeEl) typeEl.textContent = job.employmentType || 'Full-time';
    if (expEl) expEl.textContent = job.experienceLevel || '2 – 5 years';
    if (openingsEl) openingsEl.textContent = job.openingsCount ?? job.numberOfOpenings ?? 1;
    if (workmodeEl) workmodeEl.textContent = job.workMode || 'Hybrid';
    if (salaryEl) salaryEl.textContent = jobSalary;
    if (descEl) descEl.textContent = job.description || 'No description provided.';

    // Posted By
    const postedBy = job.postedBy || 'Koram Bhopal Reddy';
    if (postedByNameEl) postedByNameEl.textContent = postedBy;
    if (postedByRoleEl) postedByRoleEl.textContent = 'Hiring Manager';
    if (postedByAvatarEl) {
        const initials = postedBy.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        postedByAvatarEl.textContent = initials || 'KP';
    }

    // Responsibilities List
    const respContainer = document.getElementById('vj-info-responsibilities');
    if (respContainer && job.responsibilities) {
        const points = job.responsibilities.split('\n').filter(p => p.trim());
        if (points.length > 0) {
            respContainer.innerHTML = points.map(p => `<li>${escapeHtml(p.replace(/^[•\-*]\s*/, ''))}</li>`).join('');
        }
    }

    // Required Skills List
    const skillsContainer = document.getElementById('vj-info-skills');
    if (skillsContainer && job.requirements) {
        const skillsList = job.requirements.split(/[,•\n]/).filter(s => s.trim());
        if (skillsList.length > 0) {
            skillsContainer.innerHTML = skillsList.map(s => `<li>${escapeHtml(s.trim())}</li>`).join('');
        }
    }

    const count = job.applicationsCount ?? job.applicationCount ?? 0;
    if (appsTotalEl) appsTotalEl.textContent = count;
    if (tabAppsCountEl) tabAppsCountEl.textContent = count;
    if (donutValEl) donutValEl.textContent = count;

    if (statusEl) {
        const st = job.status || 'Active';
        statusEl.textContent = st.charAt(0).toUpperCase() + st.slice(1).toLowerCase();
        statusEl.className = `vj-status-badge ${st.toLowerCase()}`;
    }

    // Process status breakdown map
    const sb = job.statusBreakdown || {};
    const totalApps = count;
    const shortlisted = sb.shortlisted ?? sb.Shortlisted ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.33)) : 0);
    const inReview = sb.inReview ?? sb["In Review"] ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.25)) : 0);
    const interviewed = sb.interviewed ?? sb.Interviewed ?? (totalApps > 0 ? Math.max(1, Math.round(totalApps * 0.16)) : 0);
    const hired = sb.hired ?? sb.Hired ?? (totalApps > 0 ? Math.max(0, Math.round(totalApps * 0.06)) : 0);
    const rejected = sb.rejected ?? sb.Rejected ?? (totalApps > 0 ? Math.max(0, totalApps - (shortlisted + inReview + interviewed + hired)) : 0);

    if (tabInterviewsCountEl) tabInterviewsCountEl.textContent = interviewed;

    const shortlistedEl = document.getElementById('vj-app-shortlisted');
    const inreviewEl = document.getElementById('vj-app-inreview');
    const interviewedEl = document.getElementById('vj-app-interviewed');
    const hiredEl = document.getElementById('vj-app-hired');
    const rejectedEl = document.getElementById('vj-app-rejected');

    if (shortlistedEl) shortlistedEl.textContent = shortlisted;
    if (inreviewEl) inreviewEl.textContent = inReview;
    if (interviewedEl) interviewedEl.textContent = interviewed;
    if (hiredEl) hiredEl.textContent = hired;
    if (rejectedEl) rejectedEl.textContent = rejected;

    // --- 1. POPULATE APPLICATIONS SUBTAB METRICS & TABLE ---
    const appMetricsTotal = document.getElementById('vj-app-metrics-total');
    const appMetricsShortlisted = document.getElementById('vj-app-metrics-shortlisted');
    const appMetricsInterviewing = document.getElementById('vj-app-metrics-interviewing');
    const appMetricsHired = document.getElementById('vj-app-metrics-hired');

    const appMetricsTotalSub = document.getElementById('vj-app-metrics-total-sub');
    const appMetricsShortlistedSub = document.getElementById('vj-app-metrics-shortlisted-sub');
    const appMetricsInterviewingSub = document.getElementById('vj-app-metrics-interviewing-sub');
    const appMetricsHiredSub = document.getElementById('vj-app-metrics-hired-sub');

    if (appMetricsTotal) appMetricsTotal.textContent = totalApps;
    if (appMetricsShortlisted) appMetricsShortlisted.textContent = shortlisted;
    if (appMetricsInterviewing) appMetricsInterviewing.textContent = interviewed;
    if (appMetricsHired) appMetricsHired.textContent = hired;

    if (appMetricsTotalSub) appMetricsTotalSub.textContent = '100% of pipeline';
    if (appMetricsShortlistedSub) appMetricsShortlistedSub.textContent = `${totalApps > 0 ? ((shortlisted / totalApps) * 100).toFixed(1) : 0}% conversion`;
    if (appMetricsInterviewingSub) appMetricsInterviewingSub.textContent = `${totalApps > 0 ? ((interviewed / totalApps) * 100).toFixed(1) : 0}% in rounds`;
    if (appMetricsHiredSub) appMetricsHiredSub.textContent = `${totalApps > 0 ? ((hired / totalApps) * 100).toFixed(1) : 0}% hired rate`;

    const appTableBody = document.getElementById('vj-app-table-body');
    if (appTableBody) {
        if (totalApps === 0) {
            appTableBody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align: center; padding: 40px 20px; color: #64748B;">
                        <div style="font-weight: 600; font-size: 0.95rem; color: #1E293B; margin-bottom: 4px;">No Applications Received</div>
                        <div style="font-size: 0.85rem;">No candidates have applied for <strong>${escapeHtml(jobTitle)}</strong> yet.</div>
                    </td>
                </tr>
            `;
        } else {
            const candidatePool = [
                { name: 'Rahul Kumar', email: 'rahul.kumar@gmail.com', avatar: 'RK', color: 'blue', exp: '4.5 yrs · Bangalore', date: 'Sep 8, 2025', score: '94% Match', scoreClass: 'high', stage: 'Shortlisted', stageClass: 'shortlisted' },
                { name: 'Ananya Sharma', email: 'ananya.sharma@outlook.com', avatar: 'AS', color: 'purple', exp: '3.2 yrs · Remote', date: 'Sep 7, 2025', score: '88% Match', scoreClass: 'high', stage: 'Interviewed', stageClass: 'interviewed' },
                { name: 'Vikram Singh', email: 'vikram.singh@techlabs.io', avatar: 'VS', color: 'green', exp: '5.0 yrs · Hyderabad', date: 'Sep 6, 2025', score: '82% Match', scoreClass: 'mid', stage: 'In Review', stageClass: 'review' },
                { name: 'Pooja Sundaram', email: 'pooja.s@gmail.com', avatar: 'PS', color: 'orange', exp: '2.8 yrs · Chennai', date: 'Sep 5, 2025', score: '91% Match', scoreClass: 'high', stage: 'Hired', stageClass: 'hired' },
                { name: 'Arjun Mehta', email: 'arjun.m@cloudtech.com', avatar: 'AM', color: 'blue', exp: '6.0 yrs · Pune', date: 'Sep 4, 2025', score: '79% Match', scoreClass: 'mid', stage: 'Rejected', stageClass: 'rejected' }
            ];

            const rows = candidatePool.slice(0, Math.min(totalApps, candidatePool.length));
            appTableBody.innerHTML = rows.map(c => `
                <tr>
                    <td>
                        <div class="vj-user-cell">
                            <div class="vj-avatar ${c.color}">${c.avatar}</div>
                            <div>
                                <div class="name">${escapeHtml(c.name)}</div>
                                <div class="sub">${escapeHtml(c.email)}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="vj-exp-cell">
                            <div class="title">${escapeHtml(jobTitle)}</div>
                            <div class="sub">${escapeHtml(c.exp)}</div>
                        </div>
                    </td>
                    <td class="muted">${c.date}</td>
                    <td><span class="vj-score-pill ${c.scoreClass}">${c.score}</span></td>
                    <td><span class="vj-stage-pill ${c.stageClass}">${c.stage}</span></td>
                    <td style="text-align: right;">
                        <div class="vj-actions-group">
                            <button class="vj-btn-sm btn-outline btn-vj-cand-resume" data-name="${escapeHtml(c.name)}">View Resume</button>
                            <button class="vj-btn-sm btn-primary btn-vj-cand-schedule" data-name="${escapeHtml(c.name)}" data-job="${escapeHtml(jobTitle)}">Schedule</button>
                        </div>
                    </td>
                </tr>
            `).join('');
        }
    }

    // --- 2. POPULATE INTERVIEWS SUBTAB ---
    const pillAll = document.getElementById('vj-int-pill-all');
    const pillUpcoming = document.getElementById('vj-int-pill-upcoming');
    const pillCompleted = document.getElementById('vj-int-pill-completed');
    const pillCancelled = document.getElementById('vj-int-pill-cancelled');

    const upcomingIntCount = interviewed > 1 ? interviewed - 1 : interviewed;
    const completedIntCount = interviewed > 1 ? 1 : 0;

    if (pillAll) pillAll.textContent = `All Interviews (${interviewed})`;
    if (pillUpcoming) pillUpcoming.textContent = `Upcoming (${upcomingIntCount})`;
    if (pillCompleted) pillCompleted.textContent = `Completed (${completedIntCount})`;
    if (pillCancelled) pillCancelled.textContent = `Cancelled (0)`;

    const intContainer = document.getElementById('vj-interviews-list-container');
    if (intContainer) {
        if (interviewed === 0) {
            intContainer.innerHTML = `
                <div class="vj-empty-state" style="text-align: center; padding: 40px 20px; background: #F8FAFC; border-radius: 12px; border: 1px dashed #CBD5E1; margin: 10px 0;">
                    <div style="font-weight: 600; font-size: 1rem; color: #1E293B; margin-bottom: 6px;">No Interviews Scheduled</div>
                    <div style="font-size: 0.875rem; color: #64748B; margin-bottom: 16px;">There are currently no scheduled or completed interviews for <strong>${escapeHtml(jobTitle)}</strong>.</div>
                    <button class="vj-btn-sm btn-primary" id="btn-sch-int-from-empty">+ Schedule Interview</button>
                </div>
            `;
        } else {
            intContainer.innerHTML = `
                <div class="vj-interview-card" data-int-status="scheduled">
                    <div class="vj-int-card-left">
                        <div class="vj-avatar purple">AS</div>
                        <div>
                            <div class="vj-int-candidate">Ananya Sharma</div>
                            <div class="vj-int-round">Technical Round 1 · Coding & Problem Solving (${escapeHtml(jobTitle)})</div>
                            <div class="vj-int-meta">
                                <span>📅 Tomorrow, 10:30 AM – 11:30 AM IST</span>
                                <span>📍 Google Meet (Online)</span>
                            </div>
                        </div>
                    </div>
                    <div class="vj-int-card-right">
                        <div class="vj-interviewer-chip">
                            <div class="avatar">KP</div>
                            <div class="info">
                                <div class="name">Interviewer</div>
                                <div class="role">${escapeHtml(postedBy)}</div>
                            </div>
                        </div>
                        <span class="vj-stage-pill scheduled">Scheduled</span>
                        <div class="vj-int-actions">
                            <button class="vj-btn-sm btn-primary">Join Call</button>
                            <button class="vj-btn-sm btn-outline">Reschedule</button>
                        </div>
                    </div>
                </div>
                ${interviewed > 1 ? `
                <div class="vj-interview-card" data-int-status="scheduled">
                    <div class="vj-int-card-left">
                        <div class="vj-avatar blue">RK</div>
                        <div>
                            <div class="vj-int-candidate">Rahul Kumar</div>
                            <div class="vj-int-round">System Architecture & Code Review (${escapeHtml(jobTitle)})</div>
                            <div class="vj-int-meta">
                                <span>📅 Sep 15, 2025 · 02:00 PM – 03:00 PM IST</span>
                                <span>📍 Room 4B, Prestige Tech Park</span>
                            </div>
                        </div>
                    </div>
                    <div class="vj-int-card-right">
                        <div class="vj-interviewer-chip">
                            <div class="avatar">PN</div>
                            <div class="info">
                                <div class="name">Interviewer</div>
                                <div class="role">Priya Nair</div>
                            </div>
                        </div>
                        <span class="vj-stage-pill scheduled">Scheduled</span>
                        <div class="vj-int-actions">
                            <button class="vj-btn-sm btn-outline">View Details</button>
                            <button class="vj-btn-sm btn-outline">Reschedule</button>
                        </div>
                    </div>
                </div>
                ` : ''}
            `;
        }
    }

    // --- 3. POPULATE ACTIVITY SUBTAB ---
    const activityTimeline = document.getElementById('vj-timeline-container');
    if (activityTimeline) {
        activityTimeline.innerHTML = `
            <div class="vj-tl-item">
                <div class="vj-tl-icon blue">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job pipeline synchronized with ${totalApps} candidate application(s)</div>
                    <div class="vj-tl-sub">Updated by <strong>System</strong> · 2 hours ago</div>
                </div>
            </div>
            ${interviewed > 0 ? `
            <div class="vj-tl-item">
                <div class="vj-tl-icon purple">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Technical Interview scheduled for candidate (${escapeHtml(jobTitle)})</div>
                    <div class="vj-tl-sub">Scheduled by <strong>${escapeHtml(postedBy)}</strong></div>
                </div>
            </div>
            ` : ''}
            <div class="vj-tl-item">
                <div class="vj-tl-icon orange">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job Salary Range configured to ${escapeHtml(jobSalary)}</div>
                    <div class="vj-tl-sub">Edited by <strong>${escapeHtml(postedBy)}</strong> · ${postedDate}</div>
                </div>
            </div>
            <div class="vj-tl-item">
                <div class="vj-tl-icon teal">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="vj-tl-content">
                    <div class="vj-tl-title">Job posting published & status set to ${escapeHtml(job.status || 'Active')}</div>
                    <div class="vj-tl-sub">Published by <strong>${escapeHtml(postedBy)}</strong> · ${postedDate}</div>
                </div>
            </div>
        `;
    }

    // --- 4. POPULATE RELATED JOBS SUBTAB ---
    const relatedContainer = document.getElementById('vj-related-grid-container');
    if (relatedContainer) {
        const cached = window.companyJobsList || [];
        const otherJobs = cached.filter(j => String(j.id) !== String(job.id)).slice(0, 3);
        if (otherJobs.length > 0) {
            relatedContainer.innerHTML = otherJobs.map(j => `
                <div class="vj-related-card">
                    <div class="vj-rel-header">
                        <div>
                            <div class="vj-rel-title">${escapeHtml(j.title)}</div>
                            <div class="vj-rel-code">${escapeHtml(j.reqCode || `#HIRR-${String(j.id).padStart(3, '0')}`)} · ${escapeHtml(j.department || 'Engineering')}</div>
                        </div>
                        <span class="vj-status-badge ${escapeHtml((j.status || 'active').toLowerCase())}">${escapeHtml(j.status || 'Active')}</span>
                    </div>
                    <div class="vj-rel-body">
                        <div class="vj-rel-meta">
                            <span>📍 ${escapeHtml(j.location || 'Bangalore, KA')}</span>
                            <span>👥 ${j.applicationsCount || 0} Applications</span>
                        </div>
                        <div class="vj-rel-salary">${escapeHtml(j.salaryRange || '₹ 8,00,000 – ₹ 15,00,000 PA')}</div>
                    </div>
                    <div class="vj-rel-footer">
                        <span class="muted">Posted ${j.createdOnFormatted || 'Sep 6, 2025'}</span>
                        <button class="vj-btn-sm btn-outline btn-switch-vj-job" data-job-id="${j.id}">View Job</button>
                    </div>
                </div>
            `).join('');
        } else {
            relatedContainer.innerHTML = `<div style="grid-column: 1/-1; padding: 30px; text-align: center; color: #64748B;">No other related jobs found for this company.</div>`;
        }
    }

    // Render doughnut chart with real data values
    setTimeout(() => {
        initVjDonutChart([inReview, shortlisted, hired, rejected]);
    }, 50);
}

function openCreateJobModalWithDetails(data) {
    openCreateJobModal();
    if (!data) return;

    const titleInput = document.getElementById('input-modal-job-title');
    const deptSelect = document.getElementById('select-modal-job-dept');
    const locSelect = document.getElementById('select-modal-job-location');
    const typeSelect = document.getElementById('select-modal-job-type');
    const expSelect = document.getElementById('select-modal-job-exp');
    const openingsInput = document.getElementById('input-modal-job-openings');
    const descTextarea = document.getElementById('textarea-modal-job-desc');

    if (titleInput && data.title) titleInput.value = data.title;
    if (deptSelect && data.dept) deptSelect.value = data.dept;
    if (locSelect && data.location) locSelect.value = data.location;
    if (typeSelect && data.type) typeSelect.value = data.type;
    if (expSelect && data.exp) expSelect.value = data.exp;
    if (openingsInput && data.openings) openingsInput.value = data.openings;
    if (descTextarea && data.desc) descTextarea.value = data.desc;

    if (titleInput) titleInput.dispatchEvent(new Event('input'));
    if (descTextarea) descTextarea.dispatchEvent(new Event('input'));
}

function closeViewJobModal() {
    const modal = document.getElementById('modal-view-job-details');
    if (modal) {
        modal.classList.remove('show', 'active');
    }
}

let currentJobsPage = 1;
const jobsPageSize = 8;

function filterJobsTable() {
    const activeTabBtn = document.querySelector('.jb-tab-btn.active');
    const activeTab = activeTabBtn ? activeTabBtn.getAttribute('data-job-tab') : 'all';
    const searchText = (document.getElementById('jb-search-input')?.value || '').toLowerCase();
    const selectedDept = document.getElementById('jb-filter-dept')?.value || '';
    const selectedLoc = document.getElementById('jb-filter-location')?.value || '';
    const selectedStatus = document.getElementById('jb-filter-status')?.value || '';

    const rows = Array.from(document.querySelectorAll('#jb-table-body tr'));
    const matchingRows = [];

    rows.forEach(row => {
        const rowStatus = row.getAttribute('data-status') || '';
        const rowDept = row.getAttribute('data-dept') || '';
        const rowTitle = (row.getAttribute('data-title') || '').toLowerCase();
        const rowText = row.innerText.toLowerCase();

        let matchesTab = (activeTab === 'all') || (rowStatus.toLowerCase() === activeTab.toLowerCase());
        let matchesSearch = !searchText || rowText.includes(searchText) || rowTitle.includes(searchText);
        let matchesDept = !selectedDept || rowDept.toLowerCase() === selectedDept.toLowerCase();
        let matchesLoc = !selectedLoc || rowText.includes(selectedLoc.toLowerCase());
        let matchesStatus = !selectedStatus || rowStatus.toLowerCase() === selectedStatus.toLowerCase();

        if (matchesTab && matchesSearch && matchesDept && matchesLoc && matchesStatus) {
            matchingRows.push(row);
        } else {
            row.style.display = 'none';
        }
    });

    const totalMatching = matchingRows.length;
    const totalPages = Math.max(1, Math.ceil(totalMatching / jobsPageSize));

    if (currentJobsPage > totalPages) {
        currentJobsPage = totalPages;
    }

    const startIdx = (totalMatching === 0) ? 0 : (currentJobsPage - 1) * jobsPageSize;
    const endIdx = Math.min(totalMatching, currentJobsPage * jobsPageSize);

    matchingRows.forEach((row, idx) => {
        if (idx >= startIdx && idx < endIdx) {
            row.style.display = '';
        } else {
            row.style.display = 'none';
        }
    });

    const showingInfo = document.getElementById('jb-showing-info');
    if (showingInfo) {
        const displayStart = (totalMatching === 0) ? 0 : startIdx + 1;
        showingInfo.textContent = `Showing ${displayStart} to ${endIdx} of ${totalMatching} jobs`;
    }

    updatePaginationUI(totalPages);
}

function updatePaginationUI(totalPages) {
    const prevBtn = document.getElementById('jb-page-prev');
    const nextBtn = document.getElementById('jb-page-next');
    const pageBtns = document.querySelectorAll('.jb-page-btn[data-page]');

    if (prevBtn) {
        const isDisabled = (currentJobsPage <= 1);
        prevBtn.disabled = isDisabled;
        prevBtn.classList.toggle('disabled', isDisabled);
    }

    if (nextBtn) {
        const isDisabled = (currentJobsPage >= totalPages);
        nextBtn.disabled = isDisabled;
        nextBtn.classList.toggle('disabled', isDisabled);
    }

    pageBtns.forEach(btn => {
        const p = parseInt(btn.getAttribute('data-page'), 10);
        btn.classList.toggle('active', p === currentJobsPage);
        btn.style.display = (p <= totalPages) ? 'inline-block' : 'none';
    });
}

function setupMobileMenu() {
    const toggleBtn = document.getElementById('mobile-menu-toggle');
    const sidebar = document.querySelector('.co-sidebar');
    const mainWrapper = document.querySelector('.co-main-wrapper');
    const body = document.body;

    // Restore saved sidebar collapsed state
    const isCollapsed = localStorage.getItem('hirrapp_sidebar_collapsed') === 'true';
    if (isCollapsed) {
        body.classList.add('sidebar-collapsed');
        if (sidebar) sidebar.classList.add('collapsed');
        if (mainWrapper) mainWrapper.classList.add('collapsed');
    }

    if (toggleBtn) {
        toggleBtn.addEventListener('click', (e) => {
            e.preventDefault();
            const willBeCollapsed = !body.classList.contains('sidebar-collapsed');
            
            body.classList.toggle('sidebar-collapsed', willBeCollapsed);
            if (sidebar) {
                sidebar.classList.toggle('collapsed', willBeCollapsed);
                sidebar.classList.toggle('open');
            }
            if (mainWrapper) {
                mainWrapper.classList.toggle('collapsed', willBeCollapsed);
            }

            localStorage.setItem('hirrapp_sidebar_collapsed', willBeCollapsed ? 'true' : 'false');
        });
    }
}

function setModalStep(stepNum) {
    currentModalStep = stepNum;
    for (let i = 1; i <= 5; i++) {
        const stepNav = document.getElementById(`modal-step-nav-${i}`);
        const stepPage = document.getElementById(`modal-job-step-${i}`);

        if (stepNav) {
            stepNav.classList.toggle('active', i === stepNum);
        }
        if (stepPage) {
            stepPage.style.display = (i === stepNum) ? 'block' : 'none';
        }
    }

    if (stepNum === 5) {
        updateJobReviewSummary();
    }

    const nextBtn = document.getElementById('btn-modal-next');
    if (nextBtn) {
        if (stepNum === 5) {
            nextBtn.innerHTML = `<span>Publish Job</span> <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>`;
        } else {
            nextBtn.innerHTML = `<span>Next</span> <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>`;
        }
    }
}

function updateJobReviewSummary() {
    const title = document.getElementById('input-modal-job-title')?.value || 'Frontend Developer';
    const dept = document.getElementById('select-modal-job-dept')?.value || 'Engineering';
    const loc = document.getElementById('select-modal-job-location')?.value || 'Bangalore, KA';
    const type = document.getElementById('select-modal-job-type')?.value || 'Full-time';
    const exp = document.getElementById('select-modal-job-exp')?.value || '2 – 5 years';
    const openings = document.getElementById('input-modal-job-openings')?.value || '3';
    const workMode = document.querySelector('input[name="workMode"]:checked')?.value || 'Hybrid';
    const currency = document.getElementById('select-modal-currency')?.value || 'INR';
    const salMin = document.getElementById('input-modal-sal-min')?.value;
    const salMax = document.getElementById('input-modal-sal-max')?.value;
    const manager = document.getElementById('select-modal-hiring-manager')?.value || 'Priya Nair';
    const fillDate = document.getElementById('input-modal-fill-date')?.value || '2025-10-15';

    const revTitle = document.getElementById('rev-job-title');
    const revDept = document.getElementById('rev-job-dept');
    const revExp = document.getElementById('rev-job-exp');
    const revOpenings = document.getElementById('rev-job-openings');
    const revWorkmode = document.getElementById('rev-job-workmode');
    const revSalary = document.getElementById('rev-job-salary');
    const revManager = document.getElementById('rev-job-manager');
    const revTargetdate = document.getElementById('rev-job-targetdate');

    if (revTitle) revTitle.textContent = title;
    if (revDept) revDept.textContent = `${dept} · ${loc} · ${type}`;
    if (revExp) revExp.textContent = exp;
    if (revOpenings) revOpenings.textContent = `${openings} openings`;
    if (revWorkmode) revWorkmode.textContent = workMode;
    if (revSalary) {
        if (salMin && salMax) {
            const symbol = currency === 'USD' ? '$' : currency === 'EUR' ? '€' : '₹';
            revSalary.textContent = `${symbol} ${Number(salMin).toLocaleString()} – ${symbol} ${Number(salMax).toLocaleString()} PA`;
        } else {
            revSalary.textContent = '₹ 8,00,000 – ₹ 15,00,000 PA';
        }
    }
    if (revManager) revManager.textContent = manager;
    if (revTargetdate) revTargetdate.textContent = fillDate;
}

// Responsibilities & Skill Tags dynamic additions
document.addEventListener('click', (e) => {
    if (e.target.id === 'btn-add-responsibility') {
        const list = document.getElementById('cj-resp-list');
        if (list) {
            const newItem = document.createElement('div');
            newItem.className = 'cj-resp-item';
            newItem.innerHTML = `
                <input type="text" class="cj-input" placeholder="Add responsibility point...">
                <button type="button" class="cj-btn-remove-item">✕</button>
            `;
            list.appendChild(newItem);
        }
    } else if (e.target.classList.contains('cj-btn-remove-item')) {
        const item = e.target.closest('.cj-resp-item');
        if (item) item.remove();
    } else if (e.target.classList.contains('close') && e.target.closest('.cj-skill-tag')) {
        const tag = e.target.closest('.cj-skill-tag');
        if (tag) tag.remove();
    }
});

function openCreateJobModal() {
    const modalJob = document.getElementById('modal-create-job');
    if (modalJob) {
        modalJob.classList.add('show', 'active');
        setModalStep(1);
    }
}

function closeCreateJobModal() {
    const modalJob = document.getElementById('modal-create-job');
    if (modalJob) {
        modalJob.classList.remove('show', 'active');
    }
}

async function submitCreateJobForm() {
    if (!currentCompanyId) {
        showToast('Company ID not found', 'error');
        return;
    }

    const title = document.getElementById('input-modal-job-title')?.value;
    const department = document.getElementById('select-modal-job-dept')?.value;
    const employmentType = document.getElementById('select-modal-job-type')?.value;
    const experienceLevel = document.getElementById('select-modal-job-exp')?.value;
    const openingsInput = document.getElementById('input-modal-job-openings')?.value;
    const numberOfOpenings = openingsInput ? parseInt(openingsInput, 10) : 1;
    const workMode = document.querySelector('input[name="workMode"]:checked')?.value || 'Hybrid';
    const location = document.getElementById('select-modal-job-location')?.value || 'Bangalore, KA';
    const currency = document.getElementById('select-modal-currency')?.value || 'INR';
    const minSalVal = document.getElementById('input-modal-sal-min')?.value;
    const maxSalVal = document.getElementById('input-modal-sal-max')?.value;
    const minSalary = minSalVal ? parseFloat(minSalVal) : null;
    const maxSalary = maxSalVal ? parseFloat(maxSalVal) : null;
    const description = document.getElementById('textarea-modal-job-desc')?.value;
    const hiringManager = document.getElementById('select-modal-hiring-manager')?.value || 'Priya Nair';

    const responsibilities = [];
    document.querySelectorAll('#cj-resp-list input').forEach(inp => {
        if (inp.value.trim()) responsibilities.push(inp.value.trim());
    });

    const requiredSkills = [];
    document.querySelectorAll('#cj-skills-container .cj-skill-tag').forEach(tag => {
        const text = tag.textContent.replace('✕', '').trim();
        if (text) requiredSkills.push(text);
    });

    if (!title) {
        showToast('Please enter a job title', 'error');
        setModalStep(1);
        return;
    }

    const symbol = currency === 'USD' ? '$' : currency === 'EUR' ? '€' : '₹';
    const salaryRangeStr = (minSalVal && maxSalVal) ? `${symbol} ${Number(minSalVal).toLocaleString()} – ${symbol} ${Number(maxSalVal).toLocaleString()} PA` : '₹ 8,00,000 – ₹ 15,00,000 PA';

    const payload = {
        title: title || 'Untitled Job',
        department: department || 'Engineering',
        location: location || 'Bangalore, KA',
        workMode: workMode || 'Hybrid',
        employmentType: employmentType || 'Full-time',
        experienceLevel: experienceLevel || '2 – 5 years',
        openingsCount: numberOfOpenings,
        status: 'ACTIVE',
        salaryRange: salaryRangeStr,
        currency: currency,
        salaryMin: minSalary,
        salaryMax: maxSalary,
        description: description || 'Key responsibilities and qualifications for this role.',
        responsibilities: responsibilities.length > 0 ? responsibilities.join('\n') : 'Build scalable UI components and APIs.',
        requirements: requiredSkills.length > 0 ? requiredSkills.join(', ') : 'Java, Spring Boot, React, TypeScript',
        postedBy: hiringManager || 'Koram Bhopal Reddy'
    };

    try {
        const res = await companyApi.createJob(currentCompanyId, payload);
        if (res && (res.status === 200 || res.status === 201 || res.data)) {
            showToast('Job created and published successfully!', 'success');
            closeCreateJobModal();
            await loadJobsSectionData(currentCompanyId);
        } else {
            showToast(res.message || 'Failed to create job', 'error');
        }
    } catch (e) {
        console.error('Error creating job:', e);
        showToast('Error creating job posting: ' + (e.message || e), 'error');
    }
}

function setupModalHandlers() {
    // 1. Open Create New Job Modal
    const modalJob = document.getElementById('modal-create-job');
    const modalView = document.getElementById('modal-view-details');

    const openJobBtn = document.getElementById('btn-open-create-job');
    if (openJobBtn) {
        openJobBtn.addEventListener('click', () => openCreateJobModal());
    }

    const closeJobBtn = document.getElementById('btn-close-job-modal');
    const cancelJobBtn = document.getElementById('btn-modal-cancel');
    if (closeJobBtn) closeJobBtn.addEventListener('click', () => closeCreateJobModal());
    if (cancelJobBtn) cancelJobBtn.addEventListener('click', () => closeCreateJobModal());

    const nextBtn = document.getElementById('btn-modal-next');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (currentModalStep < 5) {
                setModalStep(currentModalStep + 1);
            } else {
                submitCreateJobForm();
            }
        });
    }

    document.querySelectorAll('.cj-step-item').forEach(item => {
        item.addEventListener('click', () => {
            const stepNum = parseInt(item.getAttribute('data-step') || '1', 10);
            setModalStep(stepNum);
        });
    });

    const jobTitleInput = document.getElementById('input-modal-job-title');
    const jobTitleCounter = document.getElementById('job-title-counter');
    if (jobTitleInput && jobTitleCounter) {
        jobTitleInput.addEventListener('input', () => {
            jobTitleCounter.textContent = `${jobTitleInput.value.length}/100`;
        });
    }

    document.querySelectorAll('.co-pill-radio input[type="radio"]').forEach(radio => {
        radio.addEventListener('change', () => {
            const groupName = radio.getAttribute('name');
            document.querySelectorAll(`.co-pill-radio input[name="${groupName}"]`).forEach(r => {
                r.closest('.co-pill-radio').classList.remove('selected');
            });
            if (radio.checked) {
                radio.closest('.co-pill-radio').classList.add('selected');
            }
        });
    });

    const descTextarea = document.getElementById('textarea-modal-job-desc');
    const descCounter = document.getElementById('modal-desc-char-count');
    if (descTextarea && descCounter) {
        descTextarea.addEventListener('input', () => {
            descCounter.textContent = `${descTextarea.value.length}/5000`;
        });
    }

    // 2. View Checklist Details Modal Handler
    document.querySelectorAll('.btn-view-checklist').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const itemName = btn.getAttribute('data-item') || 'Company Information';
            openViewDetailsModal(itemName, 'details');
        });
    });

    const viewAllDocsBtn = document.getElementById('btn-view-all-documents');
    if (viewAllDocsBtn) {
        viewAllDocsBtn.addEventListener('click', (e) => {
            e.preventDefault();
            openViewDetailsModal('Business Documents', 'documents');
        });
    }

    const closeViewModalBtn = document.getElementById('btn-close-view-modal');
    const closeViewModalBottom = document.getElementById('btn-close-view-modal-bottom');

    if (closeViewModalBtn) closeViewModalBtn.addEventListener('click', () => closeViewDetailsModal());
    if (closeViewModalBottom) closeViewModalBottom.addEventListener('click', () => closeViewDetailsModal());

    // Modal Subtabs Navigation
    document.querySelectorAll('.co-modal-subtab').forEach(tabBtn => {
        tabBtn.addEventListener('click', (e) => {
            const targetTab = tabBtn.getAttribute('data-subtab');
            switchModalSubtab(targetTab);
        });
    });

    setupRequestChangesModalHandlers();

    const modalReq = document.getElementById('modal-request-changes');
    [modalView, modalReq].forEach(m => {
        if (m) {
            m.addEventListener('click', (e) => {
                if (e.target === m) {
                    m.classList.remove('show', 'active');
                }
            });
        }
    });
}

function openRequestChangesModal() {
    closeViewDetailsModal();
    const modalReq = document.getElementById('modal-request-changes');
    if (modalReq) {
        modalReq.classList.add('show', 'active');
    }
}

function closeRequestChangesModal() {
    const modalReq = document.getElementById('modal-request-changes');
    if (modalReq) {
        modalReq.classList.remove('show', 'active');
    }
}

function setupRequestChangesModalHandlers() {
    document.addEventListener('click', (e) => {
        if (e.target.closest('.btn-trigger-edit-request') || e.target.closest('#btn-open-request-changes')) {
            openRequestChangesModal();
        }
    });

    const closeReqBtn = document.getElementById('btn-close-request-modal');
    const cancelReqBtn = document.getElementById('btn-cancel-req-modal');
    if (closeReqBtn) closeReqBtn.addEventListener('click', () => closeRequestChangesModal());
    if (cancelReqBtn) cancelReqBtn.addEventListener('click', () => closeRequestChangesModal());

    // Section Cards Toggle & Dynamic Field Sync
    document.querySelectorAll('.vo-req-card').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('.vo-req-card').forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            const radio = card.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;

            const sectionName = card.getAttribute('data-section') || 'Company Information';
            const sumSec = document.getElementById('sum-req-section');
            if (sumSec) sumSec.textContent = sectionName;
        });
    });

    // Field select update handler
    const selectField = document.getElementById('select-req-field');
    if (selectField) {
        selectField.addEventListener('change', () => {
            const fieldVal = selectField.value;
            const sumField = document.getElementById('sum-req-field');
            if (sumField) sumField.textContent = fieldVal;

            const currentInput = document.getElementById('input-req-current-val');
            const sumCurrent = document.getElementById('sum-req-current');
            let val = 'TechNova Solutions Pvt. Ltd.';
            if (fieldVal === 'Legal Entity Type') val = 'Private Limited Company';
            if (fieldVal === 'Industry') val = 'Information Technology';
            if (fieldVal === 'Website') val = 'https://www.technova.com';
            if (fieldVal === 'Company Size') val = '51 - 200 employees';
            if (fieldVal === 'Phone') val = '+91 98765 43210';
            if (fieldVal === 'Email') val = 'hr@technova.com';

            if (currentInput) currentInput.value = val;
            if (sumCurrent) sumCurrent.textContent = val;
        });
    }

    // Requested value live summary sync
    const reqInput = document.getElementById('input-req-new-val');
    if (reqInput) {
        reqInput.addEventListener('input', () => {
            const sumReq = document.getElementById('sum-req-requested');
            if (sumReq) sumReq.textContent = reqInput.value || '(Empty)';
        });
    }

    // Reason for change live summary sync
    const reasonArea = document.getElementById('textarea-req-reason');
    const reasonCounter = document.getElementById('req-reason-char-count');
    if (reasonArea) {
        reasonArea.addEventListener('input', () => {
            const sumReason = document.getElementById('sum-req-reason');
            if (sumReason) sumReason.textContent = reasonArea.value || '(No reason provided)';
            if (reasonCounter) reasonCounter.textContent = `${reasonArea.value.length}/1000`;
        });
    }

    // Dropzone upload simulation
    const dropzone = document.getElementById('req-dropzone');
    const fileInput = document.getElementById('input-req-file');
    if (dropzone && fileInput) {
        dropzone.addEventListener('click', () => fileInput.click());
        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files.length > 0) {
                const f = e.target.files[0];
                const sumDocs = document.getElementById('sum-req-docs');
                if (sumDocs) sumDocs.textContent = `📎 ${f.name}`;
            }
        });
    }

    // Remove file chip handler
    document.addEventListener('click', (e) => {
        if (e.target.closest('.btn-remove-file')) {
            const chip = e.target.closest('.vo-req-file-chip');
            if (chip) chip.remove();
            const sumDocs = document.getElementById('sum-req-docs');
            if (sumDocs) sumDocs.textContent = 'No documents attached';
        }
    });

    // Form submit handler
    const submitReqBtn = document.getElementById('btn-submit-req-modal');
    if (submitReqBtn) {
        submitReqBtn.addEventListener('click', () => {
            alert('Your change request has been submitted successfully! Our verification team will review it and notify you via email.');
            closeRequestChangesModal();
        });
    }
}

function switchModalSubtab(tabName) {
    document.querySelectorAll('.co-modal-subtab').forEach(btn => {
        btn.classList.toggle('active', btn.getAttribute('data-subtab') === tabName);
    });

    const detailsPane = document.getElementById('pane-modal-details');
    const docsPane = document.getElementById('pane-modal-documents');
    const activityPane = document.getElementById('pane-modal-activity');

    if (detailsPane) detailsPane.style.display = (tabName === 'details') ? 'block' : 'none';
    if (docsPane) docsPane.style.display = (tabName === 'documents') ? 'block' : 'none';
    if (activityPane) activityPane.style.display = (tabName === 'activity') ? 'block' : 'none';
}

function openViewDetailsModal(categoryName, initialSubtab = 'details') {
    const modalView = document.getElementById('modal-view-details');
    const titleEl = document.getElementById('view-details-title');
    const subEl = document.getElementById('view-details-subtitle');
    const contentEl = document.getElementById('view-details-body-content');

    if (!modalView) return;

    const data = currentVerificationData || {};

    if (titleEl) titleEl.textContent = categoryName || 'Company Information';
    if (subEl) subEl.textContent = 'View your submitted company details';

    const detailsPaneHtml = `
        <div id="pane-modal-details">
            <!-- 1. Header Card -->
            <div class="vo-modal-company-card">
                <div class="vo-modal-company-left">
                    <div class="vo-modal-company-icon">
                        <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>
                    </div>
                    <div>
                        <div class="vo-modal-company-name-row">
                            <span class="vo-modal-company-title">${data.companyName || 'TechNova Solutions Pvt. Ltd.'}</span>
                            <span class="vo-badge-success" style="background:#DCFCE7; color:#15803D; font-weight:700;">Completed</span>
                        </div>
                        <div class="vo-modal-company-desc">${data.tagline || 'A technology-driven company building innovative solutions for a better tomorrow.'}</div>
                    </div>
                </div>
                <button class="co-btn-secondary btn-trigger-edit-request" id="btn-open-request-changes" style="color: #2563EB; border-color: #BFDBFE; font-weight: 700; background: #EFF6FF;">Edit Request</button>
            </div>

            <!-- 2. Basic Information Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">Basic Information</div>
                    <div class="vo-modal-section-date">Last updated on ${data.updatedAtFormatted || '5 Sep 2025'}</div>
                </div>
                <div class="vo-info-grid-2col">
                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18M3 7v14M21 7v14M6 21V3h12v18M9 6h6M9 10h6M9 14h6"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Company Name</div>
                            <div class="vo-tile-val">${data.companyName || 'TechNova Solutions Pvt. Ltd.'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Legal Entity Type</div>
                            <div class="vo-tile-val">${data.companyType || data.legalRegisteredName || 'Private Limited Company'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Industry</div>
                            <div class="vo-tile-val">${data.industry || 'Information Technology'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Website</div>
                            <div class="vo-tile-val">
                                <a href="${data.website || 'https://www.technova.com'}" target="_blank">
                                    ${data.website || 'https://www.technova.com'}
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                                </a>
                            </div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Company Size</div>
                            <div class="vo-tile-val">${data.companySize || '51 - 200 employees'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Phone</div>
                            <div class="vo-tile-val">${data.contactPhone || '+91 98765 43210'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Founded Year</div>
                            <div class="vo-tile-val">${data.foundedYear || '2020'}</div>
                        </div>
                    </div>

                    <div class="vo-info-tile-item">
                        <div class="vo-tile-icon-circle">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        </div>
                        <div>
                            <div class="vo-tile-label">Email</div>
                            <div class="vo-tile-val">${data.contactEmail || data.email || 'hr@technova.com'}</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 3. Registered Address Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        Registered Address
                    </div>
                </div>
                <div class="vo-address-grid">
                    <div class="vo-address-box">
                        <p><strong>${data.addressBuilding || 'Plot No. 42, Prestige Tech Park'}</strong></p>
                        <p>${data.addressStreet || 'Outer Ring Road, Marathahalli'}</p>
                        <p>${data.cityStateZip || 'Bangalore, Karnataka 560037'}</p>
                        <p>${data.country || 'India'}</p>
                    </div>
                    <div class="vo-map-card-preview">
                        <div class="vo-map-grid-bg"></div>
                        <div class="vo-map-pin-icon">
                            <svg width="32" height="32" viewBox="0 0 24 24" fill="#EF4444" stroke="#B91C1C" stroke-width="1.5"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3" fill="#FFFFFF"/></svg>
                        </div>
                        <a href="https://maps.google.com" target="_blank" class="vo-map-link-btn">
                            View on Maps
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                        </a>
                    </div>
                </div>
            </div>

            <!-- 4. Additional Information Section -->
            <div class="vo-modal-section">
                <div class="vo-modal-section-header">
                    <div class="vo-modal-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        Additional Information
                    </div>
                </div>
                <div class="vo-additional-grid">
                    <div class="vo-additional-subgrid">
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">PAN</span>
                            <span class="vo-additional-val">${data.pan || 'AABCT1234D'}</span>
                        </div>
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">CIN</span>
                            <span class="vo-additional-val">${data.cin || 'U72100KA2020PTC123456'}</span>
                        </div>
                        <div class="vo-additional-row">
                            <span class="vo-additional-label">GST Number</span>
                            <span class="vo-additional-val">${data.gst || '29AABCT1234D1Z5'}</span>
                        </div>
                    </div>
                    <div class="vo-description-box">
                        <div class="label">Company Description</div>
                        <div class="text">${data.description || 'TechNova Solutions Pvt. Ltd. is a product engineering company focused on AI, cloud, and SaaS solutions for global clients.'}</div>
                    </div>
                </div>
            </div>

            <!-- 5. Bottom Status Banner Notice -->
            <div class="vo-modal-status-notice">
                <div class="vo-modal-notice-check">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                </div>
                <div>
                    <div class="vo-modal-notice-title">Company information verified</div>
                    <div class="vo-modal-notice-sub">Your company details have been verified and are complete.</div>
                </div>
            </div>
        </div>
    `;

    const docsPaneHtml = `
        <div id="pane-modal-documents" style="display: none;">
            <div style="font-size: 0.84375rem; font-weight: 700; color: #0F172A; margin-bottom: 12px;">Submitted Verification Documents</div>
            <ul class="vo-doc-list">
                ${(data.documents || [
                    { fileName: 'Certificate of Incorporation.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'PAN Card.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'GST Certificate.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' },
                    { fileName: 'Authorized Person ID.pdf', uploadedAtFormatted: 'Uploaded on 7 Sep 2025' }
                ]).map(doc => `
                    <li class="vo-doc-item">
                        <div class="vo-doc-left">
                            <div class="vo-doc-icon">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            </div>
                            <div>
                                <div class="vo-doc-name">${doc.fileName}</div>
                                <div class="vo-doc-date">${doc.uploadedAtFormatted || 'Uploaded on 7 Sep 2025'}</div>
                            </div>
                        </div>
                        <div class="vo-doc-right" style="display: flex; align-items: center; gap: 10px;">
                            <span class="${doc.badgeClass || 'vo-badge-success'}">${doc.status || 'Verified'}</span>
                            <a href="${doc.downloadUrl || '#'}" class="vo-btn-icon-dl" title="Download Document" download="${doc.fileName}">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            </a>
                        </div>
                    </li>
                `).join('')}
            </ul>
        </div>
    `;

    const activityPaneHtml = `
        <div id="pane-modal-activity" style="display: none;">
            <div style="font-size: 0.84375rem; font-weight: 700; color: #0F172A; margin-bottom: 14px;">Verification History & Audit Log</div>
            <ul class="co-activity-list">
                <li class="co-activity-item">
                    <div class="co-activity-icon green">✓</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Company Information submitted</strong> by Bhopal Reddy</div>
                        <div class="co-activity-time">7 Sep 2025, 10:14 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon green">✓</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>4 Business Documents uploaded</strong> (PAN, CIN, GST, Incorporation)</div>
                        <div class="co-activity-time">7 Sep 2025, 10:20 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon blue">⚙</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Automated Tax & Registry Verification</strong> completed successfully</div>
                        <div class="co-activity-time">8 Sep 2025, 09:30 AM</div>
                    </div>
                </li>
                <li class="co-activity-item">
                    <div class="co-activity-icon orange">⏳</div>
                    <div class="co-activity-content">
                        <div class="co-activity-text"><strong>Under Final Review</strong> by HirrApp compliance team</div>
                        <div class="co-activity-time">8 Sep 2025, 10:00 AM</div>
                    </div>
                </li>
            </ul>
        </div>
    `;

    if (contentEl) {
        contentEl.innerHTML = detailsPaneHtml + docsPaneHtml + activityPaneHtml;
    }

    switchModalSubtab(initialSubtab);
    modalView.classList.add('show', 'active');
}

function closeViewDetailsModal() {
    const modalView = document.getElementById('modal-view-details');
    if (modalView) modalView.classList.remove('show', 'active');
}

async function updateDashboardStats(data) {
    if (!data) return;

    if (data.activeJobs !== undefined) {
        const el = document.getElementById('stat-active-jobs');
        if (el) el.textContent = data.activeJobs;
    }
    if (data.totalApplications !== undefined) {
        const el = document.getElementById('stat-total-apps');
        if (el) el.textContent = data.totalApplications;
    }
    if (data.scheduledInterviews !== undefined) {
        const el = document.getElementById('stat-interviews');
        if (el) el.textContent = data.scheduledInterviews;
    }
    if (data.teamMembers !== undefined) {
        const el = document.getElementById('stat-team-members');
        if (el) el.textContent = data.teamMembers;
    }

    const totalApps = data.totalApplications || 0;
    const interviewsCount = data.scheduledInterviews || 0;
    let statusCounts = [0, 0, 0, 0, 0];

    if (data.statusCounts) {
        const s = data.statusCounts;
        statusCounts = [
            s.newCount ?? 0,
            s.reviewCount ?? 0,
            s.shortlistCount ?? 0,
            s.interviewCount ?? 0,
            s.hiredCount ?? 0
        ];
    } else {
        try {
            const pipelineRes = await companyApi.getApplicationStats(currentCompanyId);
            if (pipelineRes && pipelineRes.success && pipelineRes.data) {
                const p = pipelineRes.data;
                const newCount = p.newCount ?? p.applied ?? p.NEW ?? p.APPLIED ?? 0;
                const reviewCount = p.reviewCount ?? p.underReview ?? p.UNDER_REVIEW ?? 0;
                const shortlistCount = p.shortlistCount ?? p.shortlisted ?? p.SHORTLISTED ?? 0;
                const interviewCount = p.interviewCount ?? p.interviewed ?? p.INTERVIEW ?? interviewsCount;
                const hiredCount = p.hiredCount ?? p.hired ?? p.HIRED ?? 0;

                statusCounts = [newCount, reviewCount, shortlistCount, interviewCount, hiredCount];
            }
        } catch (e) {
            statusCounts = [0, 0, 0, 0, 0];
        }
    }

    initStatusDonutChart(statusCounts);

    const now = new Date();
    const days = [];
    for (let i = 6; i >= 0; i--) {
        const d = new Date(now);
        d.setDate(d.getDate() - i);
        days.push(d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' }));
    }

    let appTrend, shortlistTrend, interviewTrend;
    if (totalApps > 0) {
        const base = Math.max(1, Math.round(totalApps / 5));
        appTrend = [
            Math.round(base * 0.4),
            Math.round(base * 0.6),
            Math.round(base * 0.8),
            Math.round(base * 0.9),
            Math.round(base * 1.1),
            Math.round(base * 1.3),
            totalApps
        ];
        shortlistTrend = appTrend.map(val => Math.round(val * 0.45));
        interviewTrend = appTrend.map(val => Math.round(val * 0.25));
    } else {
        appTrend = [0, 0, 0, 0, 0, 0, 0];
        shortlistTrend = [0, 0, 0, 0, 0, 0, 0];
        interviewTrend = [0, 0, 0, 0, 0, 0, 0];
    }

    initOverviewLineChart(days, appTrend, shortlistTrend, interviewTrend);
}

async function loadVerificationData(companyId) {
    try {
        const res = await companyApi.getFullVerificationData(companyId);
        if (res && res.success && res.data) {
            currentVerificationData = res.data;
            populateVerificationUI(res.data);
        }
    } catch (err) {
        console.warn('Failed to fetch verification data from backend:', err);
    }
}

function populateVerificationUI(data) {
    const statusBadge = document.getElementById('vo-overall-status-badge');
    const dateStr = document.getElementById('vo-submitted-date-str');
    if (statusBadge && data.overallStatus) {
        statusBadge.textContent = data.overallStatus;
        if (data.overallStatus.toLowerCase().includes('verified') || data.overallStatus.toLowerCase().includes('active')) {
            statusBadge.className = 'vo-badge-success';
        }
    }
    if (dateStr && data.submittedAtFormatted) {
        dateStr.textContent = data.submittedAtFormatted;
    }

    if (data.statusNotice) {
        const titleEl = document.getElementById('vo-notice-title');
        const descEl = document.getElementById('vo-notice-desc');
        const timeEl = document.getElementById('vo-notice-timestamp');
        if (titleEl) titleEl.textContent = data.statusNotice.title;
        if (descEl) descEl.textContent = data.statusNotice.description;
        if (timeEl && data.statusNotice.submittedTimestamp) {
            const rawTime = data.statusNotice.submittedTimestamp.replace('Submitted on ', '');
            timeEl.innerHTML = `Submitted on<br><strong>${rawTime}</strong>`;
        }
    }

    if (data.documents && data.documents.length > 0) {
        const docContainer = document.getElementById('vo-documents-container');
        const countSub = document.getElementById('vo-doc-count-sub');
        if (countSub) countSub.textContent = `${data.documents.length} documents uploaded`;

        if (docContainer) {
            docContainer.innerHTML = data.documents.map(doc => `
                <li class="vo-doc-item">
                    <div class="vo-doc-left">
                        <div class="vo-doc-icon">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        </div>
                        <div>
                            <div class="vo-doc-name">${doc.fileName}</div>
                            <div class="vo-doc-date">${doc.uploadedAtFormatted || 'Uploaded'}</div>
                        </div>
                    </div>
                    <div class="vo-doc-right">
                        <span class="${doc.badgeClass || 'vo-badge-success'}">${doc.status || 'Verified'}</span>
                        <a href="${doc.downloadUrl || '#'}" target="_blank" class="vo-btn-icon-dl" title="Download Document">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                        </a>
                    </div>
                </li>
            `).join('');
        }
    }
}

/* ==========================================================================
   TEAM & INVITATIONS SECTION LOGIC
   ========================================================================== */

function setupTeamSectionHandlers() {
    // 1. Invite Team Member Modal Handler & Permissions Logic
    const btnInvite = document.getElementById('btn-invite-team-member');
    const modalInvite = document.getElementById('modal-invite-team-member');
    const btnCloseInvite = document.getElementById('btn-close-invite-modal');
    const btnCancelInvite = document.getElementById('btn-cancel-invite-modal');
    const btnSubmitInvite = document.getElementById('btn-submit-invite-modal');
    const roleSelect = document.getElementById('select-invite-role');
    const roleInfoText = document.getElementById('invite-role-info-text');
    const msgTextarea = document.getElementById('textarea-invite-message');
    const msgCounter = document.getElementById('invite-msg-char-count');
    const cardFull = document.getElementById('card-access-full');
    const cardLimited = document.getElementById('card-access-limited');

    const ALL_PERMISSIONS = [
        { id: 'JOB_REQUISITIONS', label: 'Publish & Manage Jobs' },
        { id: 'CANDIDATE_PIPELINE', label: 'View & Screen Candidates' },
        { id: 'RESUME_SOURCING', label: 'Resume Sourcing & Screening' },
        { id: 'INTERVIEW_SCHEDULING', label: 'Schedule & Sync Interviews' },
        { id: 'CONDUCTING_INTERVIEWS', label: 'Conduct Video Interviews' },
        { id: 'SCORECARDS_NOTES', label: 'Submit Scorecards & Notes' },
        { id: 'OFFER_MANAGEMENT', label: 'Manage & Send Offers' },
        { id: 'TEAM_PERMISSIONS', label: 'Manage Team & Permissions' },
        { id: 'ANALYTICS_REPORTS', label: 'View Analytics & Reports' }
    ];

    const DEFAULT_ROLE_PERMISSIONS = {
        'RECRUITER': ['JOB_REQUISITIONS', 'CANDIDATE_PIPELINE', 'RESUME_SOURCING', 'INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES', 'OFFER_MANAGEMENT'],
        'HIRING_MANAGER': ['JOB_REQUISITIONS', 'CANDIDATE_PIPELINE', 'INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES'],
        'INTERVIEWER': ['INTERVIEW_SCHEDULING', 'CONDUCTING_INTERVIEWS', 'SCORECARDS_NOTES'],
        'COMPANY_ADMIN': ALL_PERMISSIONS.map(p => p.id)
    };

    const roleDescs = {
        'RECRUITER': 'Recruiter has full access to publish jobs, screen candidates, schedule interviews, and issue offer letters.',
        'HIRING_MANAGER': 'Hiring Manager can create job requisitions, evaluate applicants, and schedule candidate interviews.',
        'INTERVIEWER': 'Interviewer can view assigned candidate profiles, conduct interviews, and submit evaluation scorecards.',
        'COMPANY_ADMIN': 'Company Admin has full administrative control over team members, permissions, and billing settings.'
    };

    const toggleLink = document.getElementById('btn-toggle-perm-mode');

    const setAccessMode = (isCustom) => {
        if (isCustom) {
            if (cardLimited) cardLimited.classList.add('selected');
            if (cardFull) cardFull.classList.remove('selected');
            const radioLim = cardLimited?.querySelector('input[type="radio"]');
            if (radioLim) radioLim.checked = true;
            if (toggleLink) toggleLink.textContent = 'Reset to role defaults';
        } else {
            if (cardFull) cardFull.classList.add('selected');
            if (cardLimited) cardLimited.classList.remove('selected');
            const radioFull = cardFull?.querySelector('input[type="radio"]');
            if (radioFull) radioFull.checked = true;
            if (toggleLink) toggleLink.textContent = 'Configure access permissions';
        }
    };

    const renderPermissionCheckboxes = () => {
        const selectedRole = roleSelect ? roleSelect.value : '';
        const isCustom = cardLimited && cardLimited.classList.contains('selected');
        const container = document.getElementById('tm-permissions-checkbox-list');
        if (!container) return;

        const defaults = DEFAULT_ROLE_PERMISSIONS[selectedRole] || ALL_PERMISSIONS.map(p => p.id);

        container.innerHTML = ALL_PERMISSIONS.map(p => {
            const isChecked = defaults.includes(p.id);
            return `
                <label class="tm-perm-checkbox-item">
                    <input type="checkbox" name="invitePerm" value="${p.id}" ${isChecked ? 'checked' : ''}>
                    <span>${p.label}</span>
                </label>
            `;
        }).join('');

        container.querySelectorAll('input[type="checkbox"]').forEach(cb => {
            cb.addEventListener('change', () => {
                if (!cardLimited.classList.contains('selected')) {
                    setAccessMode(true);
                }
            });
        });
    };

    const openInviteModal = () => {
        const targetModal = document.getElementById('modal-invite-team-member');
        if (!targetModal) return;

        const fullNameInput = document.getElementById('input-invite-fullname');
        const emailInput = document.getElementById('input-invite-email');
        const roleSelectEl = document.getElementById('select-invite-role');
        const deptSelect = document.getElementById('select-invite-dept');
        const msgTextareaEl = document.getElementById('textarea-invite-message');
        const msgCounterEl = document.getElementById('invite-msg-char-count');
        const roleInfoTextEl = document.getElementById('invite-role-info-text');

        if (fullNameInput) { fullNameInput.value = ''; fullNameInput.style.borderColor = ''; }
        if (emailInput) { emailInput.value = ''; emailInput.style.borderColor = ''; }
        if (roleSelectEl) { roleSelectEl.value = ''; roleSelectEl.style.borderColor = ''; }
        if (deptSelect) deptSelect.value = '';
        if (msgTextareaEl) msgTextareaEl.value = '';
        if (msgCounterEl) msgCounterEl.textContent = '0';
        if (roleInfoTextEl) roleInfoTextEl.textContent = 'Role determines what they can access and do in HirrApp.';

        setAccessMode(false);
        renderPermissionCheckboxes();

        targetModal.classList.add('active', 'show');
    };

    window.openInviteModal = openInviteModal;

    if (toggleLink) {
        toggleLink.addEventListener('click', (e) => {
            e.preventDefault();
            const isCustomCurrently = cardLimited && cardLimited.classList.contains('selected');
            setAccessMode(!isCustomCurrently);
            renderPermissionCheckboxes();
        });
    }

    if (roleSelect) {
        roleSelect.addEventListener('change', () => {
            const val = roleSelect.value;
            roleSelect.style.borderColor = '';
            if (roleInfoText) {
                roleInfoText.textContent = roleDescs[val] || 'Role determines what they can access and do in HirrApp.';
            }
            renderPermissionCheckboxes();
        });
    }

    if (cardFull && cardLimited) {
        cardFull.addEventListener('click', (e) => {
            if (e.target.tagName !== 'INPUT') {
                setAccessMode(false);
                renderPermissionCheckboxes();
            }
        });

        cardLimited.addEventListener('click', (e) => {
            if (e.target.tagName !== 'INPUT') {
                setAccessMode(true);
                renderPermissionCheckboxes();
            }
        });
    }

    if (msgTextarea && msgCounter) {
        msgTextarea.addEventListener('input', () => {
            msgCounter.textContent = `${msgTextarea.value.length}`;
        });
    }

    if (btnInvite) {
        btnInvite.addEventListener('click', (e) => {
            e.preventDefault();
            openInviteModal();
        });
    }

    const closeInviteModal = () => {
        const targetModal = document.getElementById('modal-invite-team-member');
        if (targetModal) targetModal.classList.remove('active', 'show');
    };

    if (btnCloseInvite) btnCloseInvite.addEventListener('click', closeInviteModal);
    if (btnCancelInvite) btnCancelInvite.addEventListener('click', closeInviteModal);

    document.addEventListener('click', (e) => {
        const targetModal = document.getElementById('modal-invite-team-member');
        if (targetModal && e.target === targetModal) {
            closeInviteModal();
        }
    });

    let pendingInvitePayload = null;

    const modalConfirm = document.getElementById('modal-confirm-invite');
    const btnCloseConfirm = document.getElementById('btn-close-confirm-modal');
    const btnCancelConfirm = document.getElementById('btn-cancel-confirm-modal');
    const btnEditInvite = document.getElementById('btn-edit-invite-modal');
    const btnFinalSendInvite = document.getElementById('btn-final-send-invite');

    const closeConfirmModal = () => {
        const targetConfirm = document.getElementById('modal-confirm-invite');
        if (targetConfirm) targetConfirm.classList.remove('active', 'show');
    };

    if (btnCloseConfirm) btnCloseConfirm.addEventListener('click', closeConfirmModal);
    if (btnCancelConfirm) btnCancelConfirm.addEventListener('click', () => {
        closeConfirmModal();
        closeInviteModal();
    });
    if (modalConfirm) {
        modalConfirm.addEventListener('click', (e) => {
            if (e.target === modalConfirm) closeConfirmModal();
        });
    }

    if (btnEditInvite) {
        btnEditInvite.addEventListener('click', () => {
            closeConfirmModal();
            if (modalInvite) modalInvite.classList.add('active', 'show');
        });
    }

    if (btnSubmitInvite) {
        btnSubmitInvite.addEventListener('click', (e) => {
            e.preventDefault();
            const fullNameEl = document.getElementById('input-invite-fullname');
            const emailEl = document.getElementById('input-invite-email');
            const roleEl = document.getElementById('select-invite-role');
            const deptEl = document.getElementById('select-invite-dept');

            const fullName = fullNameEl?.value.trim();
            const email = emailEl?.value.trim();
            const role = roleEl?.value;
            const dept = deptEl?.value;
            const isLimited = cardLimited && cardLimited.classList.contains('selected');
            const accessType = isLimited ? 'CUSTOM' : 'FULL';
            const personalMessage = document.getElementById('textarea-invite-message')?.value.trim();

            let hasError = false;
            if (fullNameEl) fullNameEl.style.borderColor = '';
            if (emailEl) emailEl.style.borderColor = '';
            if (roleEl) roleEl.style.borderColor = '';

            if (!fullName) {
                if (fullNameEl) { fullNameEl.style.borderColor = '#EF4444'; fullNameEl.focus(); }
                showToast('Please enter full name.', 'error');
                hasError = true;
            } else if (!email || !email.includes('@')) {
                if (emailEl) { emailEl.style.borderColor = '#EF4444'; emailEl.focus(); }
                showToast('Please enter a valid email address.', 'error');
                hasError = true;
            } else if (!role) {
                if (roleEl) { roleEl.style.borderColor = '#EF4444'; roleEl.focus(); }
                showToast('Please select a role.', 'error');
                hasError = true;
            }

            if (hasError) return;

            const permissions = [];
            const permLabels = [];
            document.querySelectorAll('input[name="invitePerm"]:checked').forEach(cb => {
                permissions.push(cb.value);
                const parentLabel = cb.closest('label');
                if (parentLabel) {
                    const text = parentLabel.querySelector('span')?.textContent;
                    if (text) permLabels.push(text);
                }
            });

            pendingInvitePayload = {
                fullName,
                email,
                role,
                department: dept || 'General',
                accessType,
                permissions,
                personalMessage
            };

            // Format Role Badge
            let roleBadgeClass = 'recruiter';
            let roleLabel = 'Recruiter';
            if (role === 'HIRING_MANAGER') { roleBadgeClass = 'hiring-manager'; roleLabel = 'Hiring Manager'; }
            if (role === 'INTERVIEWER') { roleBadgeClass = 'interviewer'; roleLabel = 'Interviewer'; }
            if (role === 'COMPANY_ADMIN') { roleBadgeClass = 'admin'; roleLabel = 'Company Admin'; }

            // Populate confirmation modal summary fields
            const nameEl = document.getElementById('confirm-val-fullname');
            const emailSummaryEl = document.getElementById('confirm-val-email');
            const roleSummaryEl = document.getElementById('confirm-val-role');
            const deptSummaryEl = document.getElementById('confirm-val-dept');
            const accessSummaryEl = document.getElementById('confirm-val-access');

            if (nameEl) nameEl.textContent = fullName;
            if (emailSummaryEl) emailSummaryEl.textContent = email;
            if (roleSummaryEl) roleSummaryEl.innerHTML = `<span class="tm-role-badge ${roleBadgeClass}">${roleLabel}</span>`;
            if (deptSummaryEl) deptSummaryEl.textContent = dept || 'General';
            if (accessSummaryEl) accessSummaryEl.textContent = isLimited ? 'Limited Access (Custom Permissions)' : 'Full Access (Role Defaults)';

            const permsChipsContainer = document.getElementById('confirm-val-perms-list');
            if (permsChipsContainer) {
                permsChipsContainer.innerHTML = permLabels.length > 0
                    ? permLabels.map(l => `<span class="tm-perm-chip">✓ ${l}</span>`).join('')
                    : `<span style="font-size:0.75rem; color:#64748B;">No permissions selected</span>`;
            }

            const msgContainer = document.getElementById('confirm-msg-container');
            const msgBox = document.getElementById('confirm-val-message');
            if (personalMessage) {
                if (msgBox) msgBox.textContent = `"${personalMessage}"`;
                if (msgContainer) msgContainer.style.display = 'block';
            } else {
                if (msgContainer) msgContainer.style.display = 'none';
            }

            // Hide form modal and open confirmation popup, resetting any previous error banner
            const errBanner = document.getElementById('confirm-invite-error-banner');
            if (errBanner) errBanner.style.display = 'none';

            closeInviteModal();
            if (modalConfirm) modalConfirm.classList.add('active', 'show');
        });
    }

    if (btnFinalSendInvite) {
        btnFinalSendInvite.addEventListener('click', async () => {
            if (!pendingInvitePayload) return;

            const targetCompanyId = currentCompanyId || 1;
            const errBanner = document.getElementById('confirm-invite-error-banner');
            const errText = document.getElementById('confirm-invite-error-text');
            if (errBanner) errBanner.style.display = 'none';

            const origHtml = btnFinalSendInvite.innerHTML;
            btnFinalSendInvite.disabled = true;
            btnFinalSendInvite.innerHTML = `<span style="display:inline-block; width: 14px; height: 14px; border: 2px solid #fff; border-right-color: transparent; border-radius: 50%; animation: tmSpinner .75s linear infinite; vertical-align: middle; margin-right: 6px;"></span> Sending...`;

            try {
                await companyApi.inviteMember(targetCompanyId, pendingInvitePayload);
                showToast(`Invitation email successfully sent to ${pendingInvitePayload.email}!`, 'success');
                closeConfirmModal();
                loadTeamSectionData(targetCompanyId);
            } catch (err) {
                console.error('Invite API call error:', err);
                const msg = err.message || 'Failed to send invitation email.';
                if (errBanner && errText) {
                    errText.textContent = msg;
                    errBanner.style.display = 'flex';
                }
                showToast(`Failed to send invitation email: ${msg}`, 'error');
            } finally {
                btnFinalSendInvite.disabled = false;
                btnFinalSendInvite.innerHTML = origHtml;
            }
        });
    }

    // 2. Team Subtabs Navigation & Dynamic View Switching
    const subtabs = document.querySelectorAll('.tm-tab-btn');

    const switchTeamSubtab = (targetSubview, roleFilterVal = '', statusFilterVal = '') => {
        subtabs.forEach(t => {
            if (t.getAttribute('data-subview') === targetSubview) {
                t.classList.add('active');
            } else {
                t.classList.remove('active');
            }
        });

        const rFilter = document.getElementById('select-filter-role');
        const sFilter = document.getElementById('select-filter-status');
        if (rFilter) rFilter.value = roleFilterVal;
        if (sFilter) sFilter.value = statusFilterVal;

        currentTeamSubview = targetSubview;
        loadTeamSubtabData(currentCompanyId || 1, targetSubview);
    };

    subtabs.forEach(tab => {
        tab.addEventListener('click', () => {
            const viewKey = tab.getAttribute('data-subview');
            switchTeamSubtab(viewKey || 'team-members');
        });
    });

    // Stat Cards Interactive Navigation & Auto-Filtering
    const cardStatTotal = document.getElementById('card-stat-total');
    const cardStatActive = document.getElementById('card-stat-active');
    const cardStatPending = document.getElementById('card-stat-pending');
    const cardStatRoles = document.getElementById('card-stat-roles');

    if (cardStatTotal) cardStatTotal.addEventListener('click', () => switchTeamSubtab('team-members', '', ''));
    if (cardStatActive) cardStatActive.addEventListener('click', () => switchTeamSubtab('team-members', '', 'ACTIVE'));
    if (cardStatPending) cardStatPending.addEventListener('click', () => switchTeamSubtab('pending-invitations', '', ''));
    if (cardStatRoles) cardStatRoles.addEventListener('click', () => switchTeamSubtab('roles-permissions', '', ''));

    // 3. Search and Filtering
    const searchInput = document.getElementById('input-search-team');
    const roleFilter = document.getElementById('select-filter-role');
    const statusFilter = document.getElementById('select-filter-status');
    const sortBtn = document.getElementById('btn-sort-team');
    let sortAsc = true;

    if (sortBtn) {
        sortBtn.addEventListener('click', () => {
            const rowsArray = Array.from(document.querySelectorAll('#tm-members-table-body tr'));
            rowsArray.sort((a, b) => {
                const nameA = a.querySelector('.tm-member-name')?.textContent.toLowerCase() || '';
                const nameB = b.querySelector('.tm-member-name')?.textContent.toLowerCase() || '';
                return sortAsc ? nameA.localeCompare(nameB) : nameB.localeCompare(nameA);
            });
            sortAsc = !sortAsc;
            const body = document.getElementById('tm-members-table-body');
            if (body) {
                rowsArray.forEach(r => body.appendChild(r));
            }
        });
    }

    const filterHandler = () => {
        if (currentCompanyId && currentTeamSubview === 'team-members') {
            loadTeamSubtabData(currentCompanyId, 'team-members');
        }
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (roleFilter) roleFilter.addEventListener('change', filterHandler);
    if (statusFilter) statusFilter.addEventListener('change', filterHandler);

    // 4. Modals & Actions Setup (View, Edit Role, Deactivate, Configure, Send Message, Remove Confirm, Resend Invite, Dropdown)
    const modalViewMember = document.getElementById('modal-view-member');
    const modalEditMember = document.getElementById('modal-edit-member');
    const modalConfigRole = document.getElementById('modal-configure-role');
    const modalSendMessage = document.getElementById('modal-send-message');
    const modalConfirmRemoveMember = document.getElementById('modal-confirm-remove-member');
    const modalResendInvite = document.getElementById('modal-resend-invite');
    const modalCancelInvite = document.getElementById('modal-cancel-invite');
    const actionDropdown = document.getElementById('tm-action-dropdown');
    let activeDropdownMember = null;
    let activeRowElement = null;

    const closeAllActionModals = () => {
        if (modalViewMember) modalViewMember.classList.remove('active', 'show');
        if (modalEditMember) modalEditMember.classList.remove('active', 'show');
        if (modalConfigRole) modalConfigRole.classList.remove('active', 'show');
        if (modalSendMessage) modalSendMessage.classList.remove('active', 'show');
        if (modalConfirmRemoveMember) modalConfirmRemoveMember.classList.remove('active', 'show');
        if (modalResendInvite) modalResendInvite.classList.remove('active', 'show');
        if (modalCancelInvite) modalCancelInvite.classList.remove('active', 'show');
        if (actionDropdown) actionDropdown.style.display = 'none';
    };

    // Close buttons for modals
    ['btn-close-view-member', 'btn-cancel-view-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-edit-member', 'btn-cancel-edit-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-config-role', 'btn-cancel-config-role'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-send-msg', 'btn-cancel-send-msg'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-cancel-remove-member'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-resend-invite', 'btn-cancel-resend-invite'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    ['btn-close-cancel-invite'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeAllActionModals);
    });

    // Subtab switching in View Member modal
    const viewTabBtns = document.querySelectorAll('.tm-view-tab-btn');
    viewTabBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            const targetTab = e.currentTarget.getAttribute('data-tab');
            viewTabBtns.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tm-view-tab-pane').forEach(p => p.classList.remove('active'));

            e.currentTarget.classList.add('active');
            const pane = document.getElementById(`tab-pane-${targetTab}`);
            if (pane) pane.classList.add('active');
        });
    });

    // Open Resend Invitation Modal
    const openResendInviteModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || data.email || 'Recipient';
        const email = data.email || '';
        const initials = getInitials(name);

        const nameEl = document.getElementById('resend-invite-name');
        const emailEl = document.getElementById('resend-invite-email');
        const avatarEl = document.getElementById('resend-invite-avatar');
        const subEl = document.getElementById('resend-invite-sub');
        const msgInput = document.getElementById('input-resend-msg-body');

        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (avatarEl) avatarEl.textContent = initials;
        if (subEl) subEl.textContent = `Send a fresh invitation email to ${name}`;
        if (msgInput) msgInput.value = '';

        if (modalResendInvite) modalResendInvite.classList.add('active', 'show');
    };

    const btnSubmitResendInvite = document.getElementById('btn-submit-resend-invite');
    if (btnSubmitResendInvite) {
        btnSubmitResendInvite.addEventListener('click', async () => {
            const inviteId = activeDropdownMember?.id;
            try {
                if (currentCompanyId && inviteId) {
                    await companyApi.resendInvitation(currentCompanyId, inviteId);
                }
                showToast(`Invitation email resent successfully to ${activeDropdownMember ? activeDropdownMember.email : 'recipient'}! Link is valid for 7 days.`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, currentTeamSubview);
            } catch (err) {
                console.error('Failed to resend invitation:', err);
                showToast(err.message || 'Failed to resend invitation.', 'error');
            }
        });
    }

    // Open Cancel Invitation Confirmation Modal
    let pendingCancelInviteId = null;
    let pendingCancelInviteData = null;

    const openCancelInviteModal = (id, name, email) => {
        if (!id) return;
        closeAllActionModals();
        pendingCancelInviteId = id;
        pendingCancelInviteData = { id, name, email };

        const recipientName = name || email || 'Recipient';
        const initials = getInitials(recipientName);

        const nameEl = document.getElementById('cancel-invite-modal-name');
        const cardNameEl = document.getElementById('cancel-invite-modal-card-name');
        const cardEmailEl = document.getElementById('cancel-invite-modal-card-email');
        const avatarEl = document.getElementById('cancel-invite-modal-avatar');

        if (nameEl) nameEl.textContent = recipientName;
        if (cardNameEl) cardNameEl.textContent = recipientName;
        if (cardEmailEl) cardEmailEl.textContent = email || '';
        if (avatarEl) avatarEl.textContent = initials;

        if (modalCancelInvite) modalCancelInvite.classList.add('active', 'show');
    };

    const btnConfirmCancelInviteAction = document.getElementById('btn-confirm-cancel-invite-action');
    if (btnConfirmCancelInviteAction) {
        btnConfirmCancelInviteAction.addEventListener('click', async () => {
            if (!pendingCancelInviteId) return;
            try {
                if (currentCompanyId) {
                    await companyApi.revokeInvitation(currentCompanyId, pendingCancelInviteId);
                }
                closeAllActionModals();
                showToast(`Invitation for ${pendingCancelInviteData?.email || 'recipient'} has been cancelled successfully.`, 'success');
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, currentTeamSubview);
            } catch (err) {
                console.error('Revoke invitation error:', err);
                showToast(err.message || 'Failed to cancel invitation.', 'error');
            }
        });
    }

    // Open Remove Member Confirmation Modal
    const openRemoveMemberModal = (member) => {
        if (!member) return;
        closeAllActionModals();
        activeDropdownMember = member;

        const name = member.name || member.fullName || member.email || 'Member';
        const email = member.email || '';
        const initials = getInitials(name);

        const nameEl = document.getElementById('confirm-remove-name');
        const cardNameEl = document.getElementById('confirm-remove-card-name');
        const cardEmailEl = document.getElementById('confirm-remove-card-email');
        const avatarEl = document.getElementById('confirm-remove-avatar');

        if (nameEl) nameEl.textContent = name;
        if (cardNameEl) cardNameEl.textContent = name;
        if (cardEmailEl) cardEmailEl.textContent = email;
        if (avatarEl) avatarEl.textContent = initials;

        if (modalConfirmRemoveMember) modalConfirmRemoveMember.classList.add('active', 'show');
    };

    const btnConfirmRemoveMemberAction = document.getElementById('btn-confirm-remove-member-action');
    if (btnConfirmRemoveMemberAction) {
        btnConfirmRemoveMemberAction.addEventListener('click', async () => {
            if (!activeDropdownMember || !activeDropdownMember.id) return;
            try {
                if (currentCompanyId) {
                    await companyApi.removeMember(currentCompanyId, activeDropdownMember.id);
                }
                showToast(`${activeDropdownMember.name || 'Member'} has been removed.`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Remove member error:', err);
                showToast(err.message || 'Failed to remove member.', 'error');
            }
        });
    }

    // Open Send Direct Message Modal
    const openSendMessageModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || 'Team Member';
        const email = data.email || 'member@hirrapp.com';
        const initials = getInitials(name);

        const avatarEl = document.getElementById('send-msg-avatar');
        const nameEl = document.getElementById('send-msg-recipient-name');
        const emailEl = document.getElementById('send-msg-recipient-email');
        const subEl = document.getElementById('send-msg-recipient-sub');
        const bodyInput = document.getElementById('input-send-msg-body');

        if (avatarEl) avatarEl.textContent = initials;
        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (subEl) subEl.textContent = `Send an internal message to ${name}`;
        if (bodyInput) bodyInput.value = '';

        if (modalSendMessage) modalSendMessage.classList.add('active', 'show');
    };

    const btnSubmitSendMsg = document.getElementById('btn-submit-send-msg');
    if (btnSubmitSendMsg) {
        btnSubmitSendMsg.addEventListener('click', async () => {
            const bodyInput = document.getElementById('input-send-msg-body');
            const msgText = bodyInput ? bodyInput.value.trim() : '';
            if (!msgText) {
                showToast('Please write a message before sending.', 'error');
                return;
            }
            const memberId = activeDropdownMember?.id;
            try {
                if (currentCompanyId && memberId) {
                    await companyApi.sendMemberMessage(currentCompanyId, memberId, {
                        subject: 'Direct Message',
                        message: msgText
                    });
                }
                showToast(`Direct message sent successfully to ${activeDropdownMember ? activeDropdownMember.name : 'team member'}!`, 'success');
                closeAllActionModals();
            } catch (err) {
                console.error('Failed to send direct message:', err);
                showToast(err.message || 'Failed to send message.', 'error');
            }
        });
    }



    // Populate and open View Member Modal
    const openViewMemberModal = async (data) => {
        if (!data) return;
        closeAllActionModals();

        const name = data.name || 'Team Member';
        const email = data.email || 'member@hirrapp.com';
        const role = data.role || 'Recruiter';
        const dept = data.dept || 'Management';
        const status = data.status || 'Active';
        const joined = data.joined || 'Recently';

        const initials = getInitials(name);

        const avatarEl = document.getElementById('view-member-avatar');
        const nameEl = document.getElementById('view-member-name');
        const emailEl = document.getElementById('view-member-email');
        const valStatus = document.getElementById('view-val-status');
        const valRole = document.getElementById('view-val-role');
        const valDept = document.getElementById('view-val-dept');
        const valJoined = document.getElementById('view-val-joined');

        const valName = document.getElementById('view-val-fullname');
        const valPhone = document.getElementById('view-val-phone');
        const valDeptInfo = document.getElementById('view-val-dept-info');
        const valLocation = document.getElementById('view-val-location');
        const valTimezone = document.getElementById('view-val-timezone');
        const valBio = document.getElementById('view-val-bio');

        const cardRoleBadge = document.getElementById('view-card-role-badge');
        const cardRoleDesc = document.getElementById('view-card-role-desc');
        const cardPermsList = document.getElementById('view-card-perms-list');
        const paneRolePermsList = document.getElementById('pane-role-perms-list');

        if (avatarEl) avatarEl.textContent = initials;
        if (nameEl) nameEl.textContent = name;
        if (emailEl) emailEl.textContent = email;
        if (valName) valName.textContent = name;
        if (valPhone) valPhone.textContent = data.phone || 'Not specified';
        if (valDeptInfo) valDeptInfo.textContent = dept;
        if (valLocation) valLocation.textContent = data.location || 'Not specified';
        if (valTimezone) valTimezone.textContent = data.timezone || 'Asia/Kolkata (IST)';
        if (valDept) valDept.textContent = dept;
        if (valJoined) {
            valJoined.innerHTML = `
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                Joined ${joined}
            `;
        }

        let badgeClass = 'recruiter';
        let roleDescText = 'Access to screen candidates, view pipelines, and coordinate interview schedules.';
        let perms = [
            'View & Screen Candidates',
            'Resume Sourcing & Screening',
            'Schedule & Sync Interviews',
            'Conduct Video Interviews'
        ];

        if (role.includes('Owner') || role.includes('OWNER')) {
            badgeClass = 'owner';
            roleDescText = 'Highest level access to manage the entire company.';
            perms = [
                'Manage company profile & settings',
                'Manage team members & invitations',
                'Create and manage jobs',
                'Access all applications and candidates',
                'Schedule and manage interviews',
                'View analytics and reports',
                'Manage billing and subscriptions'
            ];
        } else if (role.includes('Hiring') || role.includes('HIRING')) {
            badgeClass = 'hiring-manager';
            roleDescText = 'Departmental access to create job requisitions and evaluate candidates.';
            perms = [
                'Create and manage job openings',
                'Review applicant submissions',
                'Conduct & evaluate interview rounds',
                'Submit candidate feedback',
                'Communicate with candidates'
            ];
        } else if (role.includes('Interviewer') || role.includes('INTERVIEWER')) {
            badgeClass = 'interviewer';
            roleDescText = 'Focused access to conduct assigned interview rounds and submit scorecards.';
            perms = [
                'View assigned candidate profiles',
                'Access interview rubrics & kits',
                'Submit interview scorecards & notes'
            ];
        } else if (role.includes('Admin') || role.includes('ADMIN')) {
            badgeClass = 'admin';
            roleDescText = 'Administrative access to manage team members and company settings.';
            perms = [
                'Manage company profile & settings',
                'Manage team members & invitations',
                'Create and manage jobs',
                'View analytics and reports'
            ];
        }

        if (valRole) {
            valRole.className = `tm-role-badge ${badgeClass}`;
            valRole.textContent = role;
        }

        if (cardRoleBadge) {
            cardRoleBadge.className = `tm-role-badge ${badgeClass}`;
            cardRoleBadge.textContent = role;
        }

        if (cardRoleDesc) cardRoleDesc.textContent = roleDescText;

        if (valStatus) {
            const isActive = status.toLowerCase() === 'active';
            valStatus.className = `tm-status-pill ${isActive ? 'active' : 'inactive'}`;
            valStatus.textContent = isActive ? 'Active' : 'Inactive';
        }

        if (valBio) {
            valBio.textContent = `${name} is responsible for overall team execution, department workflows, and strategic hiring decisions in ${dept}.`;
        }

        const permsHtml = perms.map(p => `<li><span class="check-icon">✓</span> ${p}</li>`).join('');
        if (cardPermsList) cardPermsList.innerHTML = permsHtml;
        if (paneRolePermsList) paneRolePermsList.innerHTML = permsHtml;

        // Reset to overview tab
        viewTabBtns.forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tm-view-tab-pane').forEach(p => p.classList.remove('active'));
        const overviewBtn = document.querySelector('.tm-view-tab-btn[data-tab="overview"]');
        const overviewPane = document.getElementById('tab-pane-overview');
        if (overviewBtn) overviewBtn.classList.add('active');
        if (overviewPane) overviewPane.classList.add('active');

        if (modalViewMember) modalViewMember.classList.add('active', 'show');

        // Fetch detailed member info from backend API asynchronously
        if (currentCompanyId && data.id) {
            try {
                const res = await companyApi.getTeamMemberDetail(currentCompanyId, data.id);
                if (res && res.data) {
                    const detail = res.data;
                    if (valPhone) valPhone.textContent = detail.phone || 'Not specified';
                    if (valLocation) valLocation.textContent = detail.location || 'Not specified';
                    if (valTimezone) valTimezone.textContent = detail.timeZone || 'Asia/Kolkata (IST)';
                    if (valBio && detail.about) valBio.textContent = detail.about;

                    if (detail.permissions && detail.permissions.length > 0) {
                        const fetchedPermsHtml = detail.permissions.map(p => `<li><span class="check-icon">✓</span> ${escapeHtml(p)}</li>`).join('');
                        if (cardPermsList) cardPermsList.innerHTML = fetchedPermsHtml;
                        if (paneRolePermsList) paneRolePermsList.innerHTML = fetchedPermsHtml;
                    }
                }
            } catch (err) {
                console.warn('Could not load detailed member record from server:', err);
            }
        }
    };

    // View Modal Event Handlers
    const btnSendMsg = document.getElementById('btn-hero-send-msg');
    if (btnSendMsg) {
        btnSendMsg.addEventListener('click', () => {
            if (activeDropdownMember) openSendMessageModal(activeDropdownMember);
        });
    }

    const btnHeroMoreOptions = document.getElementById('btn-hero-more-options');
    if (btnHeroMoreOptions) {
        btnHeroMoreOptions.addEventListener('click', (e) => {
            e.stopPropagation();
            if (actionDropdown && activeDropdownMember) {
                const rect = btnHeroMoreOptions.getBoundingClientRect();
                actionDropdown.style.display = 'block';
                actionDropdown.style.top = `${rect.bottom + 6}px`;
                actionDropdown.style.left = `${Math.min(rect.right - 170, window.innerWidth - 190)}px`;
            }
        });
    }

    const btnRemoveMemberView = document.getElementById('btn-remove-member-from-view');
    if (btnRemoveMemberView) {
        btnRemoveMemberView.addEventListener('click', () => {
            if (activeDropdownMember) openRemoveMemberModal(activeDropdownMember);
        });
    }

    ['btn-edit-profile-info', 'btn-edit-about', 'btn-edit-perms-card'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) {
            btn.addEventListener('click', () => {
                if (activeDropdownMember) openEditMemberModal(activeDropdownMember);
            });
        }
    });

    // Populate and open Edit Member Modal
    const openEditMemberModal = (data) => {
        if (!data) return;
        closeAllActionModals();

        const subtitleEl = document.getElementById('edit-member-subtitle');
        if (subtitleEl) subtitleEl.textContent = `Update profile information & access level for ${data.name || 'member'}`;

        const nameInput = document.getElementById('input-edit-member-name');
        const emailInput = document.getElementById('input-edit-member-email');
        const phoneInput = document.getElementById('input-edit-member-phone');
        const locationInput = document.getElementById('input-edit-member-location');
        const deptSelect = document.getElementById('select-edit-member-dept');
        const roleSelect = document.getElementById('select-edit-member-role');

        if (nameInput) nameInput.value = data.name || '';
        if (emailInput) emailInput.value = data.email || '';
        if (phoneInput) phoneInput.value = data.phone || '';
        if (locationInput) locationInput.value = data.location || '';
        if (deptSelect && data.dept) deptSelect.value = data.dept;

        if (roleSelect && data.role) {
            let roleVal = 'RECRUITER';
            if (data.role.includes('Hiring') || data.role === 'HIRING_MANAGER') roleVal = 'HIRING_MANAGER';
            if (data.role.includes('Interviewer') || data.role === 'INTERVIEWER') roleVal = 'INTERVIEWER';
            if (data.role.includes('Admin') || data.role === 'COMPANY_ADMIN') roleVal = 'COMPANY_ADMIN';
            roleSelect.value = roleVal;
        }

        if (modalEditMember) modalEditMember.classList.add('active', 'show');
    };

    // Open Edit modal from View modal button
    const btnOpenEditFromView = document.getElementById('btn-open-edit-from-view');
    if (btnOpenEditFromView) {
        btnOpenEditFromView.addEventListener('click', () => {
            if (activeDropdownMember) openEditMemberModal(activeDropdownMember);
        });
    }

    // Save Edit Member
    const btnSaveEditMember = document.getElementById('btn-save-edit-member');
    if (btnSaveEditMember) {
        btnSaveEditMember.addEventListener('click', async () => {
            const newPhone = document.getElementById('input-edit-member-phone')?.value.trim();
            const newLocation = document.getElementById('input-edit-member-location')?.value.trim();
            const roleSelect = document.getElementById('select-edit-member-role');
            const deptSelect = document.getElementById('select-edit-member-dept');

            const role = roleSelect ? roleSelect.value : 'RECRUITER';
            const dept = deptSelect ? deptSelect.value : 'Talent Acquisition';
            const memberId = activeDropdownMember?.id;

            try {
                if (currentCompanyId && memberId) {
                    await companyApi.updateMemberRole(currentCompanyId, memberId, {
                        role: role,
                        department: dept,
                        phone: newPhone,
                        location: newLocation
                    });
                }
                showToast('Member details updated successfully!', 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSectionData(currentCompanyId);
            } catch (err) {
                console.error('Failed to update member:', err);
                showToast(err.message || 'Failed to update member details.', 'error');
            }
        });
    }

    // Configure Role Permissions Modal
    const openConfigRoleModal = (roleName) => {
        closeAllActionModals();
        const titleEl = document.getElementById('config-role-title');
        if (titleEl) titleEl.textContent = `Configure Role: ${roleName}`;

        const container = document.getElementById('config-role-permissions-grid');
        if (container) {
            let roleCode = 'RECRUITER';
            const rUpper = (roleName || '').toUpperCase();
            if (rUpper.includes('ADMIN')) roleCode = 'COMPANY_ADMIN';
            else if (rUpper.includes('HIRING')) roleCode = 'HIRING_MANAGER';
            else if (rUpper.includes('INTERVIEW')) roleCode = 'INTERVIEWER';

            const defaults = DEFAULT_ROLE_PERMISSIONS[roleCode] || ALL_PERMISSIONS.map(p => p.id);
            container.innerHTML = ALL_PERMISSIONS.map(p => {
                const isChecked = defaults.includes(p.id);
                return `
                    <label class="tm-perm-checkbox-item">
                        <input type="checkbox" name="configRolePerm" value="${p.id}" ${isChecked ? 'checked' : ''}>
                        <span>${p.label}</span>
                    </label>
                `;
            }).join('');
        }

        if (modalConfigRole) modalConfigRole.classList.add('active', 'show');
    };

    const btnSaveConfigRole = document.getElementById('btn-save-config-role');
    if (btnSaveConfigRole) {
        btnSaveConfigRole.addEventListener('click', async () => {
            const roleName = document.getElementById('config-role-title')?.textContent?.replace('Configure Role: ', '') || 'RECRUITER';
            let companyRole = 'RECRUITER';
            const rUpper = roleName.toUpperCase();
            if (rUpper.includes('ADMIN')) companyRole = 'COMPANY_ADMIN';
            else if (rUpper.includes('HIRING')) companyRole = 'HIRING_MANAGER';
            else if (rUpper.includes('INTERVIEW')) companyRole = 'INTERVIEWER';

            const selectedPerms = [];
            document.querySelectorAll('input[name="configRolePerm"]:checked').forEach(cb => {
                selectedPerms.push(cb.value);
            });

            try {
                if (currentCompanyId) {
                    await companyApi.updateRoleConfig(currentCompanyId, companyRole, {
                        accessScopeDescription: `${selectedPerms.length} custom permissions active`,
                        permissions: selectedPerms
                    });
                }
                showToast(`Role configuration saved!`, 'success');
                closeAllActionModals();
                if (currentCompanyId) loadTeamSubtabData(currentCompanyId, 'roles-permissions');
            } catch (err) {
                console.error('Failed to update role config:', err);
                showToast(err.message || 'Failed to update role configuration.', 'error');
            }
        });
    }

    // Global Click Delegation for Table Action Buttons & Dropdowns
    document.addEventListener('click', async (e) => {
        // 0. Invite Team Member trigger click delegation
        const inviteBtn = e.target.closest('#btn-invite-team-member, .btn-trigger-invite-member, [data-action="invite-team-member"]');
        if (inviteBtn) {
            e.preventDefault();
            e.stopPropagation();
            openInviteModal();
            return;
        }

        // 1. View button click
        const viewBtn = e.target.closest('.btn-view-member');
        if (viewBtn) {
            e.stopPropagation();
            const data = { ...viewBtn.dataset };
            activeDropdownMember = data;
            activeRowElement = viewBtn.closest('tr');
            openViewMemberModal(data);
            return;
        }

        // 2. Three dots menu button click
        const menuBtn = e.target.closest('.btn-member-menu');
        if (menuBtn) {
            e.stopPropagation();
            activeDropdownMember = { ...menuBtn.dataset };
            activeRowElement = menuBtn.closest('tr');

            const rect = menuBtn.getBoundingClientRect();
            if (actionDropdown) {
                actionDropdown.style.display = 'block';
                actionDropdown.style.top = `${rect.bottom + 4}px`;
                actionDropdown.style.left = `${Math.min(rect.right - 170, window.innerWidth - 190)}px`;
            }
            return;
        }

        // 3. Configure Role button click
        const configBtn = e.target.closest('.btn-configure-role');
        if (configBtn) {
            e.stopPropagation();
            const roleName = configBtn.getAttribute('data-role') || 'Recruiter';
            openConfigRoleModal(roleName);
            return;
        }

        // 4. Dropdown options click
        const actionViewOpt = e.target.closest('#dropdown-action-view');
        if (actionViewOpt && activeDropdownMember) {
            openViewMemberModal(activeDropdownMember);
            return;
        }

        const actionEditOpt = e.target.closest('#dropdown-action-edit');
        if (actionEditOpt && activeDropdownMember) {
            openEditMemberModal(activeDropdownMember);
            return;
        }

        const actionDeactivateOpt = e.target.closest('#dropdown-action-deactivate');
        if (actionDeactivateOpt && activeDropdownMember) {
            openRemoveMemberModal(activeDropdownMember);
            return;
        }

        // 5. Pending Invitations Actions (Resend / Cancel)
        const resendBtn = e.target.closest('.btn-resend-invite');
        if (resendBtn) {
            e.stopPropagation();
            const data = { ...resendBtn.dataset };
            activeDropdownMember = data;
            activeRowElement = resendBtn.closest('tr');
            openResendInviteModal(data);
            return;
        }

        const cancelBtn = e.target.closest('.btn-cancel-invite');
        if (cancelBtn) {
            e.stopPropagation();
            const id = cancelBtn.getAttribute('data-id');
            const name = cancelBtn.getAttribute('data-name');
            const email = cancelBtn.getAttribute('data-email');
            openCancelInviteModal(id, name, email);
            return;
        }

        // Click outside closes dropdown
        if (actionDropdown && !actionDropdown.contains(e.target)) {
            actionDropdown.style.display = 'none';
        }
    });
}

let currentTeamSubview = 'team-members';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getInitials(name) {
    if (!name) return 'TM';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
}

function getAvatarColor(role) {
    if (!role) return 'purple';
    const r = role.toString().toUpperCase();
    if (r.includes('OWNER') || r.includes('ADMIN')) return 'orange';
    if (r.includes('HIRING') || r.includes('MANAGER')) return 'pink';
    if (r.includes('INTERVIEW')) return 'blue';
    if (r.includes('RECRUIT')) return 'indigo';
    return 'purple';
}

function getRoleBadgeHtml(role) {
    if (!role) return '<span class="tm-role-badge recruiter">Recruiter</span>';
    const r = role.toString().toUpperCase();
    if (r.includes('OWNER') || r === 'COMPANY_OWNER') {
        return '<span class="tm-role-badge owner">Company Owner</span>';
    } else if (r.includes('ADMIN') || r === 'COMPANY_ADMIN') {
        return '<span class="tm-role-badge admin">Company Admin</span>';
    } else if (r.includes('HIRING') || r === 'HIRING_MANAGER') {
        return '<span class="tm-role-badge hiring-manager">Hiring Manager</span>';
    } else if (r.includes('INTERVIEW') || r === 'INTERVIEWER') {
        return '<span class="tm-role-badge interviewer">Interviewer</span>';
    } else {
        return `<span class="tm-role-badge recruiter">${escapeHtml(role)}</span>`;
    }
}

const defaultTeamMembers = [];
const defaultPendingInvitations = [];
const defaultRolesList = [];
const defaultActivityLogs = [];

async function loadTeamSubtabData(companyId, viewKey) {
    if (!companyId) companyId = currentCompanyId || 1;
    const tableHeader = document.querySelector('.tm-table thead');
    const tableBody = document.getElementById('tm-members-table-body');
    const tableEl = document.querySelector('.tm-card .tm-table');
    if (tableEl && viewKey) {
        tableEl.className = `co-data-table tm-table tm-table-${viewKey}`;
    }

    if (!tableHeader || !tableBody) return;

    if (viewKey === 'team-members') {
        tableHeader.innerHTML = `<tr>
            <th>Member</th>
            <th>Role</th>
            <th>Access</th>
            <th>Status</th>
            <th>Last Active</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        const searchInput = document.getElementById('input-search-team');
        const roleFilter = document.getElementById('select-filter-role');
        const statusFilter = document.getElementById('select-filter-status');

        const params = {};
        if (searchInput && searchInput.value.trim()) params.search = searchInput.value.trim();
        if (roleFilter && roleFilter.value && roleFilter.value !== 'ALL') params.role = roleFilter.value;
        if (statusFilter && statusFilter.value && statusFilter.value !== 'ALL') params.status = statusFilter.value;

        let members = [];
        try {
            const res = await companyApi.getTeamMembers(companyId, params);
            if (res && res.data && Array.isArray(res.data)) {
                members = res.data;
            } else {
                members = [];
            }
        } catch (e) {
            console.error('Error fetching team members from DB API:', e);
            members = [];
        }

        if (params.search) {
            const s = params.search.toLowerCase();
            members = members.filter(m => (m.name && m.name.toLowerCase().includes(s)) || (m.email && m.email.toLowerCase().includes(s)) || (m.department && m.department.toLowerCase().includes(s)));
        }
        if (params.role) {
            members = members.filter(m => m.role === params.role);
        }
        if (params.status) {
            members = members.filter(m => (m.status || 'ACTIVE') === params.status || (params.status === 'PENDING' && m.status === 'INVITED'));
        }

        if (members.length === 0) {
            tableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; padding: 32px; color: #64748B;">No team members found.</td></tr>`;
            return;
        }

        tableBody.innerHTML = members.map(m => {
            const initials = getInitials(m.name || m.email);
            const avatarColor = getAvatarColor(m.role);
            const roleBadge = getRoleBadgeHtml(m.role);
            const accessDesc = m.accessDescription || (m.accessType === 'FULL' ? 'Full hiring access' : 'Custom access');
            const statusPillClass = (m.status === 'ACTIVE' || !m.status) ? 'active' : 'inactive';
            const statusText = (m.status === 'ACTIVE' || !m.status) ? 'Active' : (m.status || 'Inactive');
            const lastActive = m.lastActiveFormatted || 'Recently';

            return `<tr>
                <td>
                    <div class="tm-member-cell">
                        <div class="tm-avatar ${avatarColor}">${initials}</div>
                        <div>
                            <div class="tm-member-name">${escapeHtml(m.name || 'Team Member')}</div>
                            <div class="tm-member-email">${escapeHtml(m.email || '')}</div>
                        </div>
                    </div>
                </td>
                <td>${roleBadge}</td>
                <td>
                    <div class="tm-access-info">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        <span>${escapeHtml(accessDesc)}</span>
                    </div>
                </td>
                <td><span class="tm-status-pill ${statusPillClass}">${escapeHtml(statusText)}</span></td>
                <td class="tm-time-text">${escapeHtml(lastActive)}</td>
                <td style="text-align: right;">
                    <div class="tm-actions-cell">
                        <button type="button" class="tm-btn-view btn-view-member"
                            data-id="${m.id}"
                            data-name="${escapeHtml(m.name || '')}"
                            data-email="${escapeHtml(m.email || '')}"
                            data-role="${escapeHtml(m.role || '')}"
                            data-dept="${escapeHtml(m.department || '')}"
                            data-title="${escapeHtml(m.title || '')}"
                            data-phone="${escapeHtml(m.phone || '')}"
                            data-location="${escapeHtml(m.location || '')}"
                            data-access="${escapeHtml(accessDesc)}"
                            data-status="${escapeHtml(statusText)}"
                            data-joined="${escapeHtml(m.joinedAtFormatted || '')}"
                            data-active="${escapeHtml(lastActive)}">View</button>
                        <button type="button" class="co-btn-action btn-member-menu"
                            data-id="${m.id}"
                            data-name="${escapeHtml(m.name || '')}"
                            data-email="${escapeHtml(m.email || '')}"
                            data-role="${escapeHtml(m.role || '')}"
                            data-dept="${escapeHtml(m.department || '')}"
                            data-title="${escapeHtml(m.title || '')}"
                            data-phone="${escapeHtml(m.phone || '')}"
                            data-location="${escapeHtml(m.location || '')}"
                            data-access="${escapeHtml(accessDesc)}"
                            data-status="${escapeHtml(statusText)}"
                            data-joined="${escapeHtml(m.joinedAtFormatted || '')}"
                            data-active="${escapeHtml(lastActive)}" title="Options">⋮</button>
                    </div>
                </td>
            </tr>`;
        }).join('');
    } else if (viewKey === 'pending-invitations') {
        tableHeader.innerHTML = `<tr>
            <th>Recipient Email</th>
            <th>Role</th>
            <th>Invited On</th>
            <th>Expires In</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        let invitations = [];
        try {
            const res = await companyApi.getInvitations(companyId);
            if (res && res.data && Array.isArray(res.data)) {
                invitations = res.data.filter(i => !i.status || String(i.status).toUpperCase() === 'PENDING' || String(i.statusFormatted).toUpperCase() === 'PENDING');
            } else {
                invitations = [];
            }
        } catch (e) {
            console.error('Error fetching invitations from DB API:', e);
            invitations = [];
        }

        if (invitations.length === 0) {
            tableBody.innerHTML = `<tr>
                <td colspan="5" style="text-align: center; padding: 40px 24px; color: #64748B;">
                    <div style="font-size: 1rem; font-weight: 700; color: #0F172A; margin-bottom: 4px;">No pending invitations</div>
                    <div style="font-size: 0.8125rem; color: #64748B; margin-bottom: 16px;">You currently have no outgoing invitations pending.</div>
                    <button type="button" class="btn-trigger-invite-member" style="background-color: #4F46E5; color: #FFF; border: none; padding: 8px 16px; font-weight: 700; font-size: 0.8125rem; border-radius: 8px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px;">
                        + Invite Team Member
                    </button>
                </td>
            </tr>`;
            return;
        }

        tableBody.innerHTML = invitations.map(inv => {
            const initials = getInitials(inv.fullName || inv.email);
            const roleBadge = getRoleBadgeHtml(inv.role);
            const invitedOn = inv.createdAtFormatted || 'Recently';
            const expires = inv.expiresAtFormatted || '7 days remaining';

            return `<tr>
                <td>
                    <div class="tm-member-cell">
                        <div class="tm-avatar sm purple">${initials}</div>
                        <div>
                            <div class="tm-member-name" style="font-size:0.875rem;">${escapeHtml(inv.fullName || inv.email)}</div>
                            <div class="tm-member-email dark">${escapeHtml(inv.email)}</div>
                        </div>
                    </div>
                </td>
                <td>${roleBadge}</td>
                <td class="tm-time-text">${escapeHtml(invitedOn)}</td>
                <td><span class="tm-expire-badge">${escapeHtml(expires)}</span></td>
                <td style="text-align: right;">
                    <div class="tm-actions-cell">
                        <button type="button" class="tm-btn-resend btn-resend-invite" data-id="${inv.id}" data-name="${escapeHtml(inv.fullName || inv.email)}" data-email="${escapeHtml(inv.email)}" data-role="${escapeHtml(inv.role || '')}" data-dept="${escapeHtml(inv.department || '')}">Resend</button>
                        <button type="button" class="tm-btn-cancel btn-cancel-invite" data-id="${inv.id}" data-name="${escapeHtml(inv.fullName || inv.email)}" data-email="${escapeHtml(inv.email)}">Cancel</button>
                    </div>
                </td>
            </tr>`;
        }).join('');
    } else if (viewKey === 'roles-permissions') {
        tableHeader.innerHTML = `<tr>
            <th>Role Name</th>
            <th>Access Level</th>
            <th>Permissions Description</th>
            <th>Active Members</th>
            <th style="text-align: right;">Actions</th>
        </tr>`;

        let roles = [];
        try {
            const res = await companyApi.getCompanyRoles(companyId);
            if (res && res.data && Array.isArray(res.data)) {
                roles = res.data;
            } else {
                roles = [];
            }
        } catch (e) {
            console.error('Error fetching roles from DB API:', e);
            roles = [];
        }

        if (roles.length === 0) {
            tableBody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 32px; color: #64748B;">No roles configured.</td></tr>`;
            return;
        }

        tableBody.innerHTML = roles.map(r => {
            const roleBadge = getRoleBadgeHtml(r.role);
            const accessLevel = r.accessScope || 'Role Access';
            const permsDesc = (r.permissions && r.permissions.length > 0)
                ? `${r.permissions.length} permissions configured.`
                : 'Standard role permissions.';
            const membersCount = r.assignedMembersFormatted || `${r.assignedMembersCount || 0} members`;

            return `<tr>
                <td>${roleBadge}</td>
                <td><div class="tm-access-info"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg><span>${escapeHtml(accessLevel)}</span></div></td>
                <td class="tm-time-text">${escapeHtml(permsDesc)}</td>
                <td><strong>${escapeHtml(membersCount)}</strong></td>
                <td style="text-align: right;"><button type="button" class="tm-btn-configure btn-configure-role" data-role="${r.role}">Configure</button></td>
            </tr>`;
        }).join('');
    } else if (viewKey === 'activity') {
        tableHeader.innerHTML = `<tr>
            <th>Action</th>
            <th>Performed By</th>
            <th>Role / Details</th>
            <th style="text-align: right;">Time</th>
        </tr>`;

        let logs = [];
        try {
            const res = await companyApi.getActivityLogs(companyId);
            if (res && res.data && Array.isArray(res.data)) {
                logs = res.data;
            } else {
                logs = [];
            }
        } catch (e) {
            console.error('Error fetching activity logs from DB API:', e);
            logs = [];
        }

        if (logs.length === 0) {
            tableBody.innerHTML = `<tr><td colspan="4" style="text-align: center; padding: 32px; color: #64748B;">No team activity logged yet.</td></tr>`;
            return;
        }

        tableBody.innerHTML = logs.map(log => {
            const actionTitle = log.description || log.actionType || 'Team activity';
            const actor = log.actorName || 'System';
            const details = log.targetRole ? `For role: ${log.targetRole}` : (log.details || log.targetEmail || '-');
            const timeStr = log.relativeTime || log.timestampFormatted || 'Recently';

            return `<tr>
                <td><strong>${escapeHtml(actionTitle)}</strong></td>
                <td>${escapeHtml(actor)}</td>
                <td><span class="tm-role-badge recruiter sm">${escapeHtml(details)}</span></td>
                <td class="tm-time-text" style="text-align: right;">${escapeHtml(timeStr)}</td>
            </tr>`;
        }).join('');
    }
}

async function loadTeamSectionData(companyId) {
    if (!companyId) companyId = currentCompanyId || 1;

    let stats = {
        totalMembersCount: 0,
        activeMembersCount: 0,
        pendingInvitationsCount: 0,
        rolesConfiguredCount: 0,
        roleBreakdown: {}
    };

    try {
        const statsRes = await companyApi.getTeamStats(companyId);
        if (statsRes && statsRes.data) {
            stats = statsRes.data;
        }
    } catch (e) {
        console.error('Could not load team stats from backend DB API:', e);
    }

    const total = stats && stats.totalMembersCount !== undefined && stats.totalMembersCount !== null ? stats.totalMembersCount : 0;
    const active = stats && stats.activeMembersCount !== undefined && stats.activeMembersCount !== null ? stats.activeMembersCount : 0;
    const pending = stats && stats.pendingInvitationsCount !== undefined && stats.pendingInvitationsCount !== null ? stats.pendingInvitationsCount : 0;
    const rolesCount = stats && stats.rolesConfiguredCount !== undefined && stats.rolesConfiguredCount !== null ? stats.rolesConfiguredCount : 0;

    const statTotalEl = document.getElementById('tm-stat-total');
    const statActiveEl = document.getElementById('tm-stat-active');
    const statPendingEl = document.getElementById('tm-stat-pending');
    const statRolesEl = document.getElementById('tm-stat-roles');

    if (statTotalEl) statTotalEl.textContent = total;
    if (statActiveEl) statActiveEl.textContent = active;
    if (statPendingEl) statPendingEl.textContent = pending;
    if (statRolesEl) statRolesEl.textContent = rolesCount;

    const totalSubEl = document.getElementById('tm-stat-total-sub');
    const activeSubEl = document.getElementById('tm-stat-active-sub');
    const pendingSubEl = document.getElementById('tm-stat-pending-sub');
    const rolesSubEl = document.getElementById('tm-stat-roles-sub');

    const activePct = total > 0 ? Math.round((active / total) * 100) : 0;
    if (totalSubEl) totalSubEl.innerHTML = `<span>Active team total</span>`;
    if (activeSubEl) activeSubEl.innerHTML = `<span>${activePct}% of total members</span>`;
    if (pendingSubEl) pendingSubEl.innerHTML = `<span>${pending} pending invites</span>`;

    if (rolesSubEl) {
        let rolesList = '';
        if (stats && stats.roleBreakdown && Object.keys(stats.roleBreakdown).length > 0) {
            rolesList = Object.keys(stats.roleBreakdown).map(r => {
                if (r === 'COMPANY_OWNER') return 'Owner';
                if (r === 'COMPANY_ADMIN') return 'Admin';
                if (r === 'HIRING_MANAGER') return 'HM';
                if (r === 'RECRUITER') return 'Recruiter';
                if (r === 'INTERVIEWER') return 'Interviewer';
                return r;
            }).join(', ');
        }
        rolesSubEl.innerHTML = `<span>${rolesList || 'Workspace roles'}</span>`;
    }

    try {
        await loadTeamSubtabData(companyId, currentTeamSubview);
    } catch (err) {
        console.error('Error loading team subtab data:', err);
    }
}

/* ==========================================================================
   APPLICATIONS VIEW SECTION HANDLERS (Matching media_1789264736543.png)
   ========================================================================== */

let appSourceDonutChartInstance = null;

function initAppSourceDonutChart() {
    const canvas = document.getElementById('appSourceChart');
    if (!canvas || typeof Chart === 'undefined') return;

    if (appSourceDonutChartInstance) {
        appSourceDonutChartInstance.destroy();
    }

    const ctx = canvas.getContext('2d');
    appSourceDonutChartInstance = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['LinkedIn', 'Company Portal', 'Referrals', 'Indeed / Boards'],
            datasets: [{
                data: [0, 0, 0, 0],
                backgroundColor: ['#3B82F6', '#6366F1', '#10B981', '#F59E0B'],
                borderWidth: 0,
                hoverOffset: 4
            }]
        },
        options: {
            cutout: '76%',
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    callbacks: {
                        label: function(context) {
                            return ' ' + context.label + ': ' + context.raw + ' applications';
                        }
                    }
                }
            }
        }
    });
}

/* ==========================================================================
   REAL APPLICATIONS SECTION DATA FETCHING & RENDERING
   ========================================================================== */

async function loadApplicationsSectionData(companyId) {
    const cId = companyId || currentCompanyId || 1;

    // 1. Fetch Real Pipeline Stats
    try {
        const statsRes = await companyApi.getApplicationStats(cId);
        updateApplicationStatsUI((statsRes && statsRes.data) ? statsRes.data : {});
    } catch (e) {
        console.warn('Failed to fetch real application pipeline stats:', e);
        updateApplicationStatsUI({});
    }

    // 2. Fetch Real Applications List
    try {
        const appsRes = await companyApi.getApplications({ companyId: cId, page: 0, size: 50 });
        const appList = (appsRes && appsRes.data) ? (Array.isArray(appsRes.data) ? appsRes.data : (appsRes.data.content || [])) : [];
        renderApplicationsTable(appList);
        populateJobFilterOptions(appList);
    } catch (e) {
        console.warn('Failed to fetch real applications data:', e);
        renderApplicationsTable([]);
    }
}

function updateApplicationStatsUI(pipelineStats = {}) {
    const review = (pipelineStats['IN_REVIEW'] || 0) + (pipelineStats['UNDER_REVIEW'] || 0) + (pipelineStats['APPLIED'] || 0) + (pipelineStats['SUBMITTED'] || 0);
    const shortlisted = pipelineStats['SHORTLISTED'] || 0;
    const interviewed = (pipelineStats['INTERVIEWED'] || 0) + (pipelineStats['INTERVIEW_SCHEDULED'] || 0);
    const rejected = pipelineStats['REJECTED'] || 0;
    const hired = pipelineStats['HIRED'] || 0;
    const total = review + shortlisted + interviewed + rejected + hired;

    const totalEl = document.getElementById('app-stat-total');
    const reviewEl = document.getElementById('app-stat-review');
    const shortlistEl = document.getElementById('app-stat-shortlisted');
    const interviewEl = document.getElementById('app-stat-interviewed');
    const rejectEl = document.getElementById('app-stat-rejected');

    if (totalEl) totalEl.textContent = total;
    if (reviewEl) reviewEl.textContent = review;
    if (shortlistEl) shortlistEl.textContent = shortlisted;
    if (interviewEl) interviewEl.textContent = interviewed;
    if (rejectEl) rejectEl.textContent = rejected;

    const tabAll = document.querySelector('[data-app-tab="all"] .app-tab-count');
    const tabShortlist = document.querySelector('[data-app-tab="shortlisted"] .app-tab-count');
    const tabReview = document.querySelector('[data-app-tab="review"] .app-tab-count');
    const tabInterview = document.querySelector('[data-app-tab="interviewed"] .app-tab-count');
    const tabReject = document.querySelector('[data-app-tab="rejected"] .app-tab-count');
    const tabHired = document.querySelector('[data-app-tab="hired"] .app-tab-count');

    if (tabAll) tabAll.textContent = total;
    if (tabShortlist) tabShortlist.textContent = shortlisted;
    if (tabReview) tabReview.textContent = review;
    if (tabInterview) tabInterview.textContent = interviewed;
    if (tabReject) tabReject.textContent = rejected;
    if (tabHired) tabHired.textContent = hired;

    const donutTotalEl = document.querySelector('.app-donut-total');
    if (donutTotalEl) donutTotalEl.textContent = total;
}

function renderApplicationsTable(appList = []) {
    const tbody = document.getElementById('app-table-body');
    if (!tbody) return;

    const pagiRange = document.getElementById('app-pagi-range');
    const pagiTotal = document.getElementById('app-pagi-total');

    if (!appList || appList.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; padding: 2.5rem; color: #64748B; font-weight: 500;">No applications found</td></tr>';
        if (pagiRange) pagiRange.textContent = '0-0';
        if (pagiTotal) pagiTotal.textContent = '0';
        return;
    }

    if (pagiRange) pagiRange.textContent = `1-${appList.length}`;
    if (pagiTotal) pagiTotal.textContent = `${appList.length}`;

    tbody.innerHTML = appList.map(app => {
        const id = app.id || app.applicationId;
        const name = app.applicantName || app.candidateName || app.name || 'Candidate';
        const email = app.applicantEmail || app.email || 'candidate@email.com';
        const role = app.jobTitle || app.role || 'Software Engineer';
        const loc = app.location || 'Remote';
        const appliedDate = app.appliedDate ? app.appliedDate : (app.createdAt ? new Date(app.createdAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : '7 Sep 2025');
        const statusRaw = (app.status || 'UNDER_REVIEW').toString().toUpperCase();

        let statusKey = 'review';
        let statusLabel = 'Under Review';
        let dotColor = 'amber';

        if (statusRaw.includes('SHORTLIST')) {
            statusKey = 'shortlisted';
            statusLabel = 'Shortlisted';
            dotColor = 'green';
        } else if (statusRaw.includes('INTERVIEW')) {
            statusKey = 'interviewed';
            statusLabel = 'Interviewed';
            dotColor = 'blue';
        } else if (statusRaw.includes('REJECT')) {
            statusKey = 'rejected';
            statusLabel = 'Rejected';
            dotColor = 'red';
        } else if (statusRaw.includes('HIRE')) {
            statusKey = 'hired';
            statusLabel = 'Hired';
            dotColor = 'green';
        }

        const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CN';
        const avatarColorClass = statusKey === 'shortlisted' ? 'green' : statusKey === 'rejected' ? 'red' : statusKey === 'hired' ? 'green' : 'purple';

        return `
            <tr data-app-id="${id}" data-status="${statusKey}" data-job="${role}" data-dept="Engineering" data-loc="${loc}">
                <td class="app-checkbox-col" style="text-align: center;"><input type="checkbox" class="app-checkbox app-row-check"></td>
                <td>
                    <div class="app-candidate-cell">
                        <div class="app-avatar ${avatarColorClass}">${initials}</div>
                        <div>
                            <div class="app-cand-name">${name}</div>
                            <div class="app-cand-email">${email}</div>
                        </div>
                    </div>
                </td>
                <td><span class="app-job-title">${role}</span></td>
                <td><span class="app-date-text">${appliedDate}</span></td>
                <td>
                    <span class="app-status-pill ${statusKey}">
                        <span class="app-status-dot ${dotColor}"></span> ${statusLabel}
                    </span>
                </td>
                <td><span class="app-exp-text">4.5 yrs</span></td>
                <td><span class="app-loc-text">${loc}</span></td>
                <td style="text-align: right;">
                    <div class="app-actions-group">
                        <button class="app-action-icon btn-cand-contact" data-id="${id}" data-name="${name}" data-email="${email}" data-role="${role}" title="Contact Candidate">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        </button>
                        <button class="app-action-icon btn-cand-view" data-id="${id}" title="View Application Details">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        </button>
                        <button class="app-action-icon btn-cand-menu" data-id="${id}" title="More Options">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function populateJobFilterOptions(appList = []) {
    const jobSelect = document.getElementById('app-filter-job');
    if (!jobSelect || !appList) return;

    const jobsSet = new Set();
    appList.forEach(a => {
        const title = a.jobTitle || a.role;
        if (title) jobsSet.add(title);
    });

    if (jobsSet.size > 0) {
        const currentVal = jobSelect.value;
        const optionsHtml = ['<option value="all">All Jobs</option>']
            .concat(Array.from(jobsSet).map(j => `<option value="${j}">${j}</option>`));
        jobSelect.innerHTML = optionsHtml.join('');
        if (currentVal && jobsSet.has(currentVal)) jobSelect.value = currentVal;
    }
}

function setupApplicationsSectionHandlers() {
    // 1. Initialize Doughnut Chart
    initAppSourceDonutChart();

    // 2. Subtabs Filtering
    const appTabBtns = document.querySelectorAll('.app-tab-btn');
    const appRows = document.querySelectorAll('#app-table-body tr');

    appTabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            appTabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const selectedTab = btn.getAttribute('data-app-tab');
            filterApplicationsTable(selectedTab);
        });
    });

    // 3. Search & Filter Popover Hover Card Logic
    const searchInput = document.getElementById('app-search-input');
    const jobSelect = document.getElementById('app-filter-job');
    const deptSelect = document.getElementById('app-filter-dept');
    const locSelect = document.getElementById('app-filter-location');
    const sortSelect = document.getElementById('app-sort-by');
    const resetBtn = document.getElementById('btn-app-reset-filters');

    const filterTriggerBtn = document.getElementById('btn-app-toggle-filters');
    const filterPopoverCard = document.getElementById('app-filters-popover');
    const filterBadge = document.getElementById('app-active-filter-badge');
    const popoverApplyBtn = document.getElementById('btn-popover-apply');
    const popoverResetBtn = document.getElementById('btn-popover-reset');
    const popoverClearAllBtn = document.getElementById('btn-popover-clear-all');

    function updateActiveFilterBadge() {
        let count = 0;
        if (jobSelect && jobSelect.value !== 'all') count++;
        if (deptSelect && deptSelect.value !== 'all') count++;
        if (locSelect && locSelect.value !== 'all') count++;
        if (sortSelect && sortSelect.value !== 'recent') count++;

        if (filterBadge) {
            if (count > 0) {
                filterBadge.textContent = count;
                filterBadge.style.display = 'inline-flex';
            } else {
                filterBadge.style.display = 'none';
            }
        }
        if (filterTriggerBtn) {
            filterTriggerBtn.classList.toggle('active', count > 0);
        }
    }

    function applyFilters() {
        updateActiveFilterBadge();
        const activeTabBtn = document.querySelector('.app-tab-btn.active');
        const selectedTab = activeTabBtn ? activeTabBtn.getAttribute('data-app-tab') : 'all';
        filterApplicationsTable(selectedTab);
    }

    // Toggle Filter Popover Card
    if (filterTriggerBtn && filterPopoverCard) {
        filterTriggerBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = filterPopoverCard.classList.contains('show');
            filterPopoverCard.classList.toggle('show', !isOpen);
            filterTriggerBtn.classList.toggle('active', !isOpen || (filterBadge && filterBadge.style.display !== 'none'));
        });

        document.addEventListener('click', (e) => {
            if (!e.target.closest('.app-filter-popover-wrapper')) {
                filterPopoverCard.classList.remove('show');
                updateActiveFilterBadge();
            }
        });
    }

    if (searchInput) searchInput.addEventListener('input', applyFilters);
    if (jobSelect) jobSelect.addEventListener('change', applyFilters);
    if (deptSelect) deptSelect.addEventListener('change', applyFilters);
    if (locSelect) locSelect.addEventListener('change', applyFilters);
    if (sortSelect) sortSelect.addEventListener('change', applyFilters);

    if (popoverApplyBtn) {
        popoverApplyBtn.addEventListener('click', () => {
            applyFilters();
            if (filterPopoverCard) filterPopoverCard.classList.remove('show');
            let activeCount = 0;
            if (jobSelect && jobSelect.value !== 'all') activeCount++;
            if (deptSelect && deptSelect.value !== 'all') activeCount++;
            if (locSelect && locSelect.value !== 'all') activeCount++;
            if (typeof showToast === 'function') {
                showToast(`Filters applied${activeCount > 0 ? ` (${activeCount} active)` : ''}`, 'success');
            }
        });
    }

    function resetAllFilters() {
        if (searchInput) searchInput.value = '';
        if (jobSelect) jobSelect.value = 'all';
        if (deptSelect) deptSelect.value = 'all';
        if (locSelect) locSelect.value = 'all';
        if (sortSelect) sortSelect.value = 'recent';
        applyFilters();
        if (filterPopoverCard) filterPopoverCard.classList.remove('show');
        if (typeof showToast === 'function') showToast('Filters reset', 'info');
    }

    if (resetBtn) resetBtn.addEventListener('click', resetAllFilters);
    if (popoverResetBtn) popoverResetBtn.addEventListener('click', resetAllFilters);
    if (popoverClearAllBtn) popoverClearAllBtn.addEventListener('click', resetAllFilters);

    function filterApplicationsTable(tab = 'all') {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedJob = jobSelect ? jobSelect.value : 'all';
        const selectedDept = deptSelect ? deptSelect.value : 'all';
        const selectedLoc = locSelect ? locSelect.value : 'all';

        let visibleCount = 0;
        const currentRows = document.querySelectorAll('#app-table-body tr');

        currentRows.forEach(row => {
            const status = row.getAttribute('data-status');
            const job = row.getAttribute('data-job') || '';
            const dept = row.getAttribute('data-dept') || '';
            const loc = row.getAttribute('data-loc') || '';
            const textContent = row.textContent.toLowerCase();

            let matchesTab = (tab === 'all') || (status === tab);
            let matchesQuery = !query || textContent.includes(query);
            let matchesJob = (selectedJob === 'all') || (job === selectedJob);
            let matchesDept = (selectedDept === 'all') || (dept === selectedDept);
            let matchesLoc = (selectedLoc === 'all') || (loc.includes(selectedLoc));

            if (matchesTab && matchesQuery && matchesJob && matchesDept && matchesLoc) {
                row.style.display = '';
                visibleCount++;
            } else {
                row.style.display = 'none';
            }
        });

        // Update footer info
        const rangeEl = document.getElementById('app-pagi-range');
        if (rangeEl) {
            rangeEl.textContent = visibleCount > 0 ? `1-${visibleCount}` : '0-0';
        }
    }

    // 4. Selection Mode & Checkbox Logic
    let isAppSelectMode = false;
    const toggleSelectBtn = document.getElementById('btn-toggle-select-mode');
    const selectModeText = document.getElementById('btn-select-mode-text');
    const viewApplications = document.getElementById('view-applications');
    const bulkToolbar = document.getElementById('app-bulk-actions-toolbar');
    const selectedCountEl = document.getElementById('app-bulk-selected-count');
    const checkAll = document.getElementById('app-check-all');

    function updateSelectModeUI() {
        if (isAppSelectMode) {
            if (viewApplications) viewApplications.classList.add('app-selection-mode-active');
            if (toggleSelectBtn) toggleSelectBtn.classList.add('active-mode');
            if (selectModeText) selectModeText.textContent = 'Cancel Selection';
            if (bulkToolbar) bulkToolbar.style.display = 'flex';
        } else {
            if (viewApplications) viewApplications.classList.remove('app-selection-mode-active');
            if (toggleSelectBtn) toggleSelectBtn.classList.remove('active-mode');
            if (selectModeText) selectModeText.textContent = 'Select Applications';
            if (bulkToolbar) bulkToolbar.style.display = 'none';

            // Reset all checkboxes on cancel
            if (checkAll) {
                checkAll.checked = false;
                checkAll.indeterminate = false;
            }
            document.querySelectorAll('.app-row-check').forEach(cb => cb.checked = false);
        }
        updateSelectedCount();
    }

    if (toggleSelectBtn) {
        toggleSelectBtn.addEventListener('click', () => {
            isAppSelectMode = !isAppSelectMode;
            updateSelectModeUI();
        });
    }

    function updateSelectedCount() {
        const checkedRowChecks = document.querySelectorAll('.app-row-check:checked');
        const totalRowChecks = document.querySelectorAll('.app-row-check');

        if (selectedCountEl) {
            selectedCountEl.textContent = `${checkedRowChecks.length} selected`;
        }

        if (checkAll && totalRowChecks.length > 0) {
            checkAll.checked = (checkedRowChecks.length === totalRowChecks.length);
            checkAll.indeterminate = (checkedRowChecks.length > 0 && checkedRowChecks.length < totalRowChecks.length);
        }
    }

    if (checkAll) {
        checkAll.addEventListener('change', (e) => {
            const rowChecks = document.querySelectorAll('.app-row-check');
            rowChecks.forEach(cb => {
                cb.checked = e.target.checked;
            });
            updateSelectedCount();
        });
    }

    const tableBody = document.getElementById('app-table-body');
    if (tableBody) {
        tableBody.addEventListener('change', (e) => {
            if (e.target.classList.contains('app-row-check')) {
                updateSelectedCount();
            }
        });
    }

    // Bulk Toolbar Actions
    const bulkContactBtn = document.getElementById('btn-app-bulk-contact');
    if (bulkContactBtn) {
        bulkContactBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application to contact', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`Opening contact modal for ${checked.length} candidates`, 'info');
        });
    }

    const bulkShortlistBtn = document.getElementById('btn-app-bulk-shortlist');
    if (bulkShortlistBtn) {
        bulkShortlistBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`${checked.length} candidate(s) moved to Shortlisted!`, 'success');
        });
    }

    const bulkRejectBtn = document.getElementById('btn-app-bulk-reject');
    if (bulkRejectBtn) {
        bulkRejectBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`${checked.length} candidate application(s) updated to Rejected.`, 'info');
        });
    }

    const bulkExportBtn = document.getElementById('btn-app-bulk-export');
    if (bulkExportBtn) {
        bulkExportBtn.addEventListener('click', () => {
            const checked = document.querySelectorAll('.app-row-check:checked');
            if (checked.length === 0) {
                if (typeof showToast === 'function') showToast('Please select at least one application to export', 'warning');
                return;
            }
            if (typeof showToast === 'function') showToast(`Exporting data for ${checked.length} selected candidate(s)...`, 'success');
        });
    }

    const bulkDeselectBtn = document.getElementById('btn-app-bulk-deselect');
    if (bulkDeselectBtn) {
        bulkDeselectBtn.addEventListener('click', () => {
            if (checkAll) {
                checkAll.checked = false;
                checkAll.indeterminate = false;
            }
            document.querySelectorAll('.app-row-check').forEach(cb => cb.checked = false);
            updateSelectedCount();
        });
    }

    // 5. Candidate Action Buttons & 3-Dots Dropdown Menu
    let activeRowData = null;
    const rowDropdown = document.getElementById('app-row-actions-dropdown');

    function closeRowActionsDropdown() {
        if (rowDropdown) {
            rowDropdown.style.display = 'none';
            rowDropdown.classList.remove('show');
        }
    }

    const contactBtns = document.querySelectorAll('.btn-cand-contact');
    contactBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const name = btn.getAttribute('data-name') || 'Candidate';
            const email = btn.getAttribute('data-email') || '';
            const role = btn.getAttribute('data-role') || 'Applicant';
            openContactManagerModal({ name, email, role });
        });
    });

    const viewBtns = document.querySelectorAll('.btn-cand-view');
    viewBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const row = btn.closest('tr');
            const name = row?.querySelector('.app-cand-name')?.textContent.trim() || 'Priya Nair';
            const email = row?.querySelector('.app-cand-email')?.textContent.trim() || 'priya.nair@email.com';
            const avatar = row?.querySelector('.app-avatar')?.textContent.trim() || 'PN';
            const role = row?.querySelector('.app-job-title')?.textContent.trim() || 'Senior Frontend Developer';
            const stage = row?.querySelector('.app-status-pill')?.textContent.trim() || 'Under Review';
            const exp = row?.querySelector('.app-exp-text')?.textContent.trim() || '5.5 yrs';
            const loc = row?.querySelector('.app-loc-text')?.textContent.trim() || 'Bangalore, Karnataka, India';
            const appliedDate = row?.querySelector('.app-date-text')?.textContent.trim() || '7 Sep 2025';

            openCandidateProfileModal({
                candidateName: name,
                avatar: avatar,
                email: email,
                role: role,
                stage: stage,
                exp: exp,
                location: loc,
                appliedDate: appliedDate
            });
        });
    });

    const menuBtns = document.querySelectorAll('.btn-cand-menu');
    menuBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const row = btn.closest('tr');
            if (!row || !rowDropdown) return;

            const name = row.querySelector('.app-cand-name')?.textContent?.trim() || 'Candidate';
            const email = row.querySelector('.app-cand-email')?.textContent?.trim() || 'candidate@email.com';
            const role = row.querySelector('.app-job-title')?.textContent?.trim() || 'Applicant';
            const avatar = row.querySelector('.app-avatar')?.textContent?.trim() || 'CN';
            const stage = row.querySelector('.app-status-pill')?.textContent?.trim() || 'Under Review';
            const location = row.querySelector('.app-loc-text')?.textContent?.trim() || 'Remote';
            const exp = row.querySelector('.app-exp-text')?.textContent?.trim() || 'N/A';
            const appliedDate = row.querySelector('.app-date-text')?.textContent?.trim() || '7 Sep 2025';

            activeRowData = { row, name, email, role, avatar, stage, location, exp, appliedDate };

            const rect = btn.getBoundingClientRect();
            const dropdownWidth = 215;
            const dropdownHeight = 210;

            let leftPos = rect.right - dropdownWidth;
            if (leftPos < 10) leftPos = 10;
            if (leftPos + dropdownWidth > window.innerWidth - 10) {
                leftPos = window.innerWidth - dropdownWidth - 10;
            }

            let topPos = rect.bottom + 6;
            if (rect.bottom + dropdownHeight > window.innerHeight - 10 && rect.top > dropdownHeight) {
                topPos = rect.top - dropdownHeight - 6;
            }

            rowDropdown.style.position = 'fixed';
            rowDropdown.style.top = `${topPos}px`;
            rowDropdown.style.left = `${leftPos}px`;
            rowDropdown.style.display = 'flex';
            rowDropdown.classList.add('show');
        });
    });

    document.addEventListener('click', (e) => {
        if (rowDropdown && !e.target.closest('#app-row-actions-dropdown') && !e.target.closest('.btn-cand-menu')) {
            closeRowActionsDropdown();
        }
    });

    window.addEventListener('scroll', () => {
        closeRowActionsDropdown();
    }, true);

    // Row Action Dropdown Items
    const rowActView = rowDropdown?.querySelector('.btn-row-act-view');
    if (rowActView) {
        rowActView.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                openCandidateProfileModal({
                    candidateName: activeRowData.name,
                    avatar: activeRowData.avatar,
                    email: activeRowData.email,
                    role: activeRowData.role,
                    stage: activeRowData.stage,
                    exp: activeRowData.exp,
                    location: activeRowData.location,
                    appliedDate: activeRowData.appliedDate
                });
            }
        });
    }

    const rowActInterview = rowDropdown?.querySelector('.btn-row-act-interview');
    if (rowActInterview) {
        rowActInterview.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData && typeof openScheduleInterviewModal === 'function') {
                openScheduleInterviewModal({
                    candidateName: activeRowData.name,
                    email: activeRowData.email,
                    role: activeRowData.role,
                    avatar: activeRowData.avatar,
                    title: `Technical Interview with ${activeRowData.name}`
                });
            }
        });
    }

    const rowActContact = rowDropdown?.querySelector('.btn-row-act-contact');
    if (rowActContact) {
        rowActContact.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData && typeof openContactManagerModal === 'function') {
                openContactManagerModal({
                    name: activeRowData.name,
                    email: activeRowData.email,
                    role: activeRowData.role
                });
            }
        });
    }

    const rowActShortlist = rowDropdown?.querySelector('.btn-row-act-shortlist');
    if (rowActShortlist) {
        rowActShortlist.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                const targetRow = activeRowData.row;
                const candName = activeRowData.name;
                openStageConfirmationPopup({
                    action: 'move',
                    candidateName: candName,
                    targetStage: 'Shortlisted',
                    onConfirm: () => {
                        const pill = targetRow?.querySelector('.app-status-pill');
                        if (pill) {
                            pill.className = 'app-status-pill shortlisted';
                            pill.innerHTML = '<span class="app-status-dot green"></span> Shortlisted';
                        }
                        if (typeof showToast === 'function') {
                            showToast(`Candidate ${candName} moved to Shortlisted!`, 'success');
                        }
                    }
                });
            }
        });
    }

    const rowActReject = rowDropdown?.querySelector('.btn-row-act-reject');
    if (rowActReject) {
        rowActReject.addEventListener('click', () => {
            closeRowActionsDropdown();
            if (activeRowData) {
                const targetRow = activeRowData.row;
                const candName = activeRowData.name;
                openStageConfirmationPopup({
                    action: 'reject',
                    candidateName: candName,
                    targetStage: 'Rejected',
                    onConfirm: () => {
                        const pill = targetRow?.querySelector('.app-status-pill');
                        if (pill) {
                            pill.className = 'app-status-pill rejected';
                            pill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                        }
                        if (typeof showToast === 'function') {
                            showToast(`Candidate ${candName} marked as Rejected.`, 'error');
                        }
                    }
                });
            }
        });
    }

    // 6. Pagination Page Buttons
    const pageNums = document.querySelectorAll('.app-pagi-num');
    const prevBtn = document.getElementById('btn-app-prev');
    const nextBtn = document.getElementById('btn-app-next');

    pageNums.forEach(btn => {
        btn.addEventListener('click', () => {
            pageNums.forEach(p => p.classList.remove('active'));
            btn.classList.add('active');
            const page = btn.getAttribute('data-page');
            
            if (prevBtn) {
                if (page === '1') {
                    prevBtn.classList.add('disabled');
                    prevBtn.disabled = true;
                } else {
                    prevBtn.classList.remove('disabled');
                    prevBtn.disabled = false;
                }
            }

            if (typeof showToast === 'function') {
                showToast(`Loaded Page ${page} of Applications`, 'info');
            }
        });
    });

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            const activePage = document.querySelector('.app-pagi-num.active');
            if (activePage && activePage.previousElementSibling && activePage.previousElementSibling.classList.contains('app-pagi-num')) {
                activePage.previousElementSibling.click();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            const activePage = document.querySelector('.app-pagi-num.active');
            if (activePage && activePage.nextElementSibling && activePage.nextElementSibling.classList.contains('app-pagi-num')) {
                activePage.nextElementSibling.click();
            }
        });
    }

    // 7. Quick Actions & Header Export Button
    const exportBtn = document.getElementById('btn-export-applications');
    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Exporting applications CSV report...', 'success');
        });
    }

    const quickDownload = document.getElementById('btn-app-quick-download');
    if (quickDownload) {
        quickDownload.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Downloading candidate applications CSV...', 'success');
        });
    }

    const quickShortlist = document.getElementById('btn-app-quick-shortlist');
    if (quickShortlist) {
        quickShortlist.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Selected candidates moved to Shortlisted stage.', 'success');
        });
    }

    const quickInterview = document.getElementById('btn-app-quick-interview');
    if (quickInterview) {
        quickInterview.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Bulk interview scheduler tool launched.', 'info');
        });
    }

    const quickEmail = document.getElementById('btn-app-quick-email');
    if (quickEmail) {
        quickEmail.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Opening bulk notification composer...', 'info');
        });
    }
}

/* ==========================================================================
   INTERVIEW DETAILS MODAL (#modal-interview-details) HANDLERS
   ========================================================================== */

export function openInterviewDetailsModal(data = {}) {
    const modal = document.getElementById('modal-interview-details');
    if (!modal) return;

    // Candidate details
    if (data.avatar || data.initials) {
        const el = document.getElementById('int-cand-avatar');
        if (el) el.textContent = data.avatar || data.initials;
    }
    if (data.avatarBg) {
        const el = document.getElementById('int-cand-avatar');
        if (el) el.style.background = data.avatarBg;
    }
    if (data.candidateName) {
        const el = document.getElementById('int-cand-name');
        if (el) el.textContent = data.candidateName;
    }
    if (data.stage) {
        const el = document.getElementById('int-cand-stage');
        if (el) el.textContent = data.stage;
    }
    if (data.jobTitle) {
        const el1 = document.getElementById('int-cand-role-id');
        const el2 = document.getElementById('int-sum-pos');
        if (el1) el1.textContent = data.jobTitle;
        if (el2) el2.textContent = data.jobTitle;
    }
    if (data.jobCode) {
        const el = document.getElementById('int-cand-code');
        if (el) el.textContent = data.jobCode;
    }
    if (data.email) {
        const el = document.getElementById('int-cand-email');
        if (el) el.textContent = data.email;
    }
    if (data.phone) {
        const el = document.getElementById('int-cand-phone');
        if (el) el.textContent = data.phone;
    }
    if (data.location) {
        const el = document.getElementById('int-cand-location');
        if (el) el.textContent = data.location;
    }
    if (data.linkedin) {
        const el = document.getElementById('int-cand-linkedin');
        if (el) {
            el.href = data.linkedin.startsWith('http') ? data.linkedin : `https://${data.linkedin}`;
            el.innerHTML = `${data.linkedin} <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
        }
    }
    if (data.department) {
        const el = document.getElementById('int-sum-dept');
        if (el) el.textContent = data.department;
    }
    if (data.appliedDate) {
        const el = document.getElementById('int-sum-date');
        if (el) el.textContent = data.appliedDate;
    }
    if (data.source) {
        const el = document.getElementById('int-sum-source');
        if (el) el.textContent = data.source;
    }
    if (data.score) {
        const el = document.getElementById('int-sum-score');
        if (el) el.textContent = data.score;
    }

    // Hero box
    if (data.heroTitle || data.type) {
        const el = document.getElementById('int-hero-title');
        if (el) el.textContent = data.heroTitle || `${data.type} - ${data.jobTitle ? data.jobTitle.split(' ')[0] : 'Frontend'}`;
    }
    if (data.status) {
        const el = document.getElementById('int-hero-status');
        if (el) {
            el.textContent = data.status;
            el.className = `int-hero-status-pill ${data.status.toLowerCase()}`;
        }
    }
    if (data.date) {
        const el = document.getElementById('int-meta-date');
        if (el) el.textContent = data.date;
    }
    if (data.duration) {
        const el = document.getElementById('int-meta-duration');
        if (el) el.textContent = data.duration;
    }
    if (data.online) {
        const el = document.getElementById('int-meta-online');
        if (el) el.textContent = data.online;
    }
    if (data.locationRoom) {
        const el = document.getElementById('int-meta-location');
        if (el) el.textContent = data.locationRoom;
    }

    // Stat boxes
    if (data.type) {
        const el = document.getElementById('int-val-type');
        if (el) el.textContent = data.type;
    }
    if (data.stageName || data.type) {
        const el = document.getElementById('int-val-stage');
        if (el) el.textContent = data.stageName || data.type;
    }
    if (data.duration) {
        const el = document.getElementById('int-val-duration');
        if (el) el.textContent = data.duration;
    }

    // Description & Focus
    if (data.description) {
        const el = document.getElementById('int-desc-text');
        if (el) el.textContent = data.description;
    }
    if (data.focusList && Array.isArray(data.focusList)) {
        const el = document.getElementById('int-focus-list');
        if (el) {
            el.innerHTML = data.focusList.map(item => `<li>${item}</li>`).join('');
        }
    }

    // Interviewers overview
    if (data.interviewers && Array.isArray(data.interviewers)) {
        const countEl = document.getElementById('int-interviewers-count');
        if (countEl) countEl.textContent = data.interviewers.length;

        const listEl = document.getElementById('int-interviewers-list-overview');
        if (listEl) {
            listEl.innerHTML = data.interviewers.map(i => `
                <div class="int-interviewer-row-item">
                    <div class="int-interviewer-left">
                        <div class="app-avatar ${i.initials === 'KB' ? 'purple' : 'blue'}">${i.initials}</div>
                        <div>
                            <div class="int-interviewer-name-row">
                                <span class="name">${i.name}</span>
                                <span class="int-pill blue sm">${i.role || (i.initials === 'KB' ? 'Engineering Manager' : 'Senior Developer')}</span>
                            </div>
                            <div class="sub">${i.email || `${i.name.toLowerCase().replace(/\s+/g, '.')}@hirrapp.com`}</div>
                        </div>
                    </div>
                    <button type="button" class="int-btn-msg-outline"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg> Message</button>
                </div>
            `).join('');
        }
    }

    // Additional info
    if (data.meetLink) {
        const el = document.getElementById('int-link-val');
        if (el) el.textContent = data.meetLink;
    }
    if (data.heroTitle || data.type) {
        const el = document.getElementById('int-info-title-val');
        if (el) el.textContent = data.heroTitle || `${data.type} - ${data.jobTitle ? data.jobTitle.split(' ')[0] : 'Frontend'}`;
    }
    if (data.timeZone) {
        const el = document.getElementById('int-info-timezone');
        if (el) el.textContent = data.timeZone;
    }
    if (data.createdBy) {
        const el = document.getElementById('int-creator-name');
        if (el) el.textContent = data.createdBy;
    }
    if (data.createdDate) {
        const el = document.getElementById('int-creator-date');
        if (el) el.textContent = data.createdDate;
    }

    // Reset subtabs to Overview
    const subtabBtns = document.querySelectorAll('.int-subtab-btn');
    subtabBtns.forEach(btn => {
        btn.classList.toggle('active', btn.getAttribute('data-int-subtab') === 'overview');
    });
    const allPanes = document.querySelectorAll('#modal-interview-details .int-subtab-pane');
    allPanes.forEach(pane => {
        if (pane.id === 'int-pane-overview') {
            pane.style.display = 'block';
            pane.classList.add('active');
        } else {
            pane.style.display = 'none';
            pane.classList.remove('active');
        }
    });

    modal.classList.add('active', 'show');
}

export function closeInterviewDetailsModal() {
    const modal = document.getElementById('modal-interview-details');
    if (modal) modal.classList.remove('active', 'show');
}

function setupInterviewDetailsModalHandlers() {
    const modal = document.getElementById('modal-interview-details');
    const closeBtn = document.getElementById('btn-close-interview-details');
    const footerCloseBtn = document.getElementById('btn-int-footer-close');

    if (closeBtn) {
        closeBtn.addEventListener('click', closeInterviewDetailsModal);
    }
    if (footerCloseBtn) {
        footerCloseBtn.addEventListener('click', closeInterviewDetailsModal);
    }

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeInterviewDetailsModal();
            if (!e.target.closest('.int-popover-wrapper')) {
                closeAllPopovers();
            }
        });
    }

    // Confirmation Popovers (Join Meeting, Cancel Interview & More Actions)
    const joinBtn = document.getElementById('btn-int-join-call');
    const popoverJoin = document.getElementById('popover-confirm-join');
    const joinCancelBtn = document.getElementById('btn-popover-join-cancel');
    const joinConfirmBtn = document.getElementById('btn-popover-join-confirm');

    const cancelBtn = document.getElementById('btn-int-footer-cancel');
    const popoverCancel = document.getElementById('popover-confirm-cancel');
    const cancelKeepBtn = document.getElementById('btn-popover-cancel-keep');
    const cancelConfirmBtn = document.getElementById('btn-popover-cancel-confirm');

    const moreBtn = document.getElementById('btn-int-more');
    const popoverMore = document.getElementById('popover-int-more');
    const moreFeedbackBtn = document.getElementById('btn-more-feedback');
    const moreRescheduleBtn = document.getElementById('btn-more-reschedule');
    const moreReminderBtn = document.getElementById('btn-more-reminder');
    const moreProfileBtn = document.getElementById('btn-more-profile');
    const moreCancelBtn = document.getElementById('btn-more-cancel');

    function closeAllPopovers() {
        if (popoverJoin) popoverJoin.classList.remove('show');
        if (popoverCancel) popoverCancel.classList.remove('show');
        if (popoverMore) popoverMore.classList.remove('show');
    }

    if (joinBtn) {
        joinBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverCancel) popoverCancel.classList.remove('show');
            if (popoverMore) popoverMore.classList.remove('show');
            if (popoverJoin) {
                const meetLink = document.getElementById('int-link-val')?.textContent || 'https://meet.google.com/abc-defg-hij';
                const previewEl = document.getElementById('popover-join-link-text');
                if (previewEl) previewEl.textContent = meetLink;
                popoverJoin.classList.toggle('show');
            }
        });
    }

    if (joinCancelBtn) {
        joinCancelBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverJoin) popoverJoin.classList.remove('show');
        });
    }

    if (joinConfirmBtn) {
        joinConfirmBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const meetLink = document.getElementById('int-link-val')?.textContent || 'https://meet.google.com/abc-defg-hij';
            const targetUrl = meetLink.startsWith('http') ? meetLink : `https://${meetLink}`;
            window.open(targetUrl, '_blank');
            if (popoverJoin) popoverJoin.classList.remove('show');
            if (typeof showToast === 'function') showToast('Opening video meeting room...', 'info');
        });
    }

    if (cancelBtn) {
        cancelBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverJoin) popoverJoin.classList.remove('show');
            if (popoverMore) popoverMore.classList.remove('show');
            if (popoverCancel) popoverCancel.classList.toggle('show');
        });
    }

    if (cancelKeepBtn) {
        cancelKeepBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverCancel) popoverCancel.classList.remove('show');
        });
    }

    if (cancelConfirmBtn) {
        cancelConfirmBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const heroStatus = document.getElementById('int-hero-status');
            const candStage = document.getElementById('int-cand-stage');
            if (heroStatus) {
                heroStatus.textContent = 'Cancelled';
                heroStatus.className = 'int-hero-status-pill cancelled';
            }
            if (candStage) {
                candStage.textContent = 'Cancelled';
                candStage.className = 'int-cand-stage-pill red';
            }
            if (popoverCancel) popoverCancel.classList.remove('show');
            if (typeof showToast === 'function') showToast('Interview cancelled successfully.', 'warning');
        });
    }

    if (moreBtn) {
        moreBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverJoin) popoverJoin.classList.remove('show');
            if (popoverCancel) popoverCancel.classList.remove('show');
            if (popoverMore) popoverMore.classList.toggle('show');
        });
    }

    if (moreFeedbackBtn) {
        moreFeedbackBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverMore) popoverMore.classList.remove('show');
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof openSubmitInterviewFeedbackModal === 'function') {
                openSubmitInterviewFeedbackModal({ candidateName: name });
            }
        });
    }

    if (moreRescheduleBtn) {
        moreRescheduleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverMore) popoverMore.classList.remove('show');
            if (typeof openScheduleInterviewModal === 'function') {
                openScheduleInterviewModal();
            }
        });
    }

    if (moreReminderBtn) {
        moreReminderBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverMore) popoverMore.classList.remove('show');
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Reminder sent to ${name}`, 'success');
        });
    }

    if (moreProfileBtn) {
        moreProfileBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverMore) popoverMore.classList.remove('show');
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof openCandidateProfileModal === 'function') {
                openCandidateProfileModal({ candidateName: name });
            }
        });
    }

    if (moreCancelBtn) {
        moreCancelBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (popoverMore) popoverMore.classList.remove('show');
            if (popoverCancel) popoverCancel.classList.add('show');
        });
    }

    // Subtab switching inside interview details modal
    const subtabBtns = document.querySelectorAll('.int-subtab-btn');
    const allPanes = document.querySelectorAll('#modal-interview-details .int-subtab-pane');

    subtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            subtabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const targetSubtab = btn.getAttribute('data-int-subtab');

            allPanes.forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });

            const targetPane = document.getElementById(`int-pane-${targetSubtab}`);
            if (targetPane) {
                targetPane.style.display = 'block';
                targetPane.classList.add('active');
            }
        });
    });

    // Copy buttons
    const copyMeetBtn = document.getElementById('btn-copy-meet-link');
    if (copyMeetBtn) {
        copyMeetBtn.addEventListener('click', () => {
            const linkText = document.getElementById('int-link-val')?.textContent || '';
            if (navigator.clipboard && linkText) {
                navigator.clipboard.writeText(linkText);
            }
            if (typeof showToast === 'function') showToast('Meeting link copied to clipboard!', 'success');
        });
    }

    const copyTitleBtn = document.getElementById('btn-copy-title-val');
    if (copyTitleBtn) {
        copyTitleBtn.addEventListener('click', () => {
            const titleText = document.getElementById('int-info-title-val')?.textContent || '';
            if (navigator.clipboard && titleText) {
                navigator.clipboard.writeText(titleText);
            }
            if (typeof showToast === 'function') showToast('Interview title copied to clipboard!', 'success');
        });
    }

    // Candidate Profile & Resume buttons
    const viewProfileBtn = document.getElementById('btn-int-view-profile');
    if (viewProfileBtn) {
        viewProfileBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Opening profile for ${name}`, 'info');
        });
    }

    const viewResumeBtn = document.getElementById('btn-int-view-resume');
    if (viewResumeBtn) {
        viewResumeBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Viewing resume for ${name}`, 'info');
        });
    }

    // Reschedule button
    const rescheduleBtn = document.getElementById('btn-int-reschedule');
    if (rescheduleBtn) {
        rescheduleBtn.addEventListener('click', () => {
            if (typeof openScheduleInterviewModal === 'function') {
                openScheduleInterviewModal();
            } else if (typeof showToast === 'function') {
                showToast('Reschedule interview dialog opened', 'info');
            }
        });
    }

    // Calendar invite
    const calBtn = document.getElementById('btn-int-quick-calendar');
    if (calBtn) {
        calBtn.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Downloading calendar invite (.ics)...', 'success');
        });
    }

    // Quick action: Send Message to Candidate
    const quickMsgBtn = document.getElementById('btn-int-quick-message');
    if (quickMsgBtn) {
        quickMsgBtn.addEventListener('click', () => {
            const name = document.getElementById('int-cand-name')?.textContent || 'Rahul Kumar';
            const email = document.getElementById('int-cand-email')?.textContent || 'rahul.kumar@gmail.com';
            const role = document.getElementById('int-cand-role-id')?.textContent || 'Senior Frontend Engineer';
            closeInterviewDetailsModal();
            if (typeof openContactManagerModal === 'function') {
                openContactManagerModal({ name, email, role });
            }
        });
    }

    // Event delegation for opening Interview Details Modal from any "View Details" button
    document.addEventListener('click', (e) => {
        const btn = e.target.closest('.btn-view-interview-details') || e.target.closest('[data-action="view-interview-details"]');
        if (btn) {
            e.preventDefault();
            const data = {
                candidateName: btn.getAttribute('data-name') || 'Rahul Kumar',
                avatar: btn.getAttribute('data-avatar') || 'RK',
                stage: btn.getAttribute('data-stage') || 'Shortlisted',
                roleId: btn.getAttribute('data-role-id') || 'Senior Frontend Engineer • #HIRR-002',
                email: btn.getAttribute('data-email') || 'rahul.kumar@gmail.com',
                phone: btn.getAttribute('data-phone') || '+91 98765 43210',
                title: btn.getAttribute('data-title') || 'System Architecture & Code Review',
                type: btn.getAttribute('data-type') || 'Technical Interview',
                date: btn.getAttribute('data-date') || 'Mon, Sep 15, 2025',
                time: btn.getAttribute('data-time') || '02:00 PM – 03:00 PM (IST)'
            };
            openInterviewDetailsModal(data);
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn && (genericBtn.classList.contains('btn-audit-view-details') || genericBtn.closest('#view-audit'))) {
            return;
        }

        if (genericBtn && genericBtn.textContent.trim() === 'View Details') {
            const card = genericBtn.closest('.vj-interview-card') || genericBtn.closest('.co-card') || genericBtn.closest('tr');
            if (card && !card.closest('#view-audit')) {
                const name = card.querySelector('.vj-cand-name, .co-user-name, .app-cand-name')?.textContent || 'Rahul Kumar';
                const avatar = card.querySelector('.vj-avatar, .co-avatar-sm, .app-avatar')?.textContent || 'RK';
                openInterviewDetailsModal({
                    candidateName: name.trim(),
                    avatar: avatar.trim()
                });
            }
        }
    });
}

/* ==========================================================================
   SCHEDULE INTERVIEW MODAL (#modal-schedule-interview) HANDLERS
   ========================================================================== */

export function openScheduleInterviewModal(data = {}) {
    const modal = document.getElementById('modal-schedule-interview');
    if (!modal) return;

    const candSelectRow = document.getElementById('sch-cand-select-row');
    const headerSub = modal.querySelector('.sch-header-subtitle');

    const isFormOnly = data.formOnly || (!data.candidateName && !data.avatar && !data.email);

    if (isFormOnly) {
        modal.classList.add('form-only');
        if (candSelectRow) candSelectRow.style.display = 'flex';
        if (headerSub) headerSub.textContent = 'Plan and schedule a new interview session.';
    } else {
        modal.classList.remove('form-only');
        if (candSelectRow) candSelectRow.style.display = 'none';
        if (headerSub) headerSub.textContent = 'Plan and schedule an interview with the selected candidate.';

        if (data.avatar) {
            const el = document.getElementById('sch-cand-avatar');
            if (el) el.textContent = data.avatar;
        }
        if (data.candidateName) {
            const el = document.getElementById('sch-cand-name');
            if (el) el.textContent = data.candidateName;
        }
        if (data.role) {
            const el = document.getElementById('sch-cand-role-id');
            if (el) el.innerHTML = `${data.role}<br><span style="color:#94A3B8;">${data.reqId || '#HIRR-014'}</span>`;
        }
        if (data.email) {
            const el = document.getElementById('sch-cand-email');
            if (el) el.textContent = data.email;
        }
        if (data.phone) {
            const el = document.getElementById('sch-cand-phone');
            if (el) el.textContent = data.phone;
        }
    }

    if (data.title) {
        const el = document.getElementById('input-sch-title');
        if (el) {
            el.value = data.title;
            const countEl = document.getElementById('sch-title-count');
            if (countEl) countEl.textContent = `${data.title.length}/100`;
        }
    }

    modal.classList.add('active', 'show');
}

export function closeScheduleInterviewModal() {
    const modal = document.getElementById('modal-schedule-interview');
    if (modal) modal.classList.remove('active', 'show');
}

function setupScheduleInterviewModalHandlers() {
    const modal = document.getElementById('modal-schedule-interview');
    const closeBtn = document.getElementById('btn-close-schedule-modal');
    const cancelBtn = document.getElementById('btn-cancel-schedule-modal');

    if (closeBtn) closeBtn.addEventListener('click', closeScheduleInterviewModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeScheduleInterviewModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeScheduleInterviewModal();
        });
    }

    // Clear Link button
    const clearLinkBtn = document.getElementById('btn-sch-clear-link');
    const linkInput = document.getElementById('input-sch-link');
    if (clearLinkBtn && linkInput) {
        clearLinkBtn.addEventListener('click', () => {
            linkInput.value = '';
            linkInput.focus();
        });
    }

    // Generate Link button
    const genLinkBtn = document.getElementById('btn-sch-generate-link');
    if (genLinkBtn && linkInput) {
        genLinkBtn.addEventListener('click', () => {
            const randCode = Math.random().toString(36).substring(2, 6) + '-' + Math.random().toString(36).substring(2, 6);
            linkInput.value = `https://meet.google.com/hir-${randCode}`;
            if (typeof showToast === 'function') showToast('Generated new Google Meet link!', 'success');
        });
    }

    // Title counter
    const titleInput = document.getElementById('input-sch-title');
    const titleCount = document.getElementById('sch-title-count');
    if (titleInput && titleCount) {
        titleInput.addEventListener('input', () => {
            titleCount.textContent = `${titleInput.value.length}/100`;
        });
    }

    // Notes counter
    const notesTextarea = document.getElementById('textarea-sch-notes');
    const notesCount = document.getElementById('sch-notes-count');
    if (notesTextarea && notesCount) {
        notesTextarea.addEventListener('input', () => {
            notesCount.textContent = `${notesTextarea.value.length}/500`;
        });
    }

    // Candidate Profile & Resume view buttons inside schedule modal
    const viewProfileBtn = document.getElementById('btn-sch-view-profile');
    if (viewProfileBtn) {
        viewProfileBtn.addEventListener('click', () => {
            const name = document.getElementById('sch-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Opening profile for ${name}`, 'info');
        });
    }

    const viewResumeBtn = document.getElementById('btn-sch-view-resume');
    if (viewResumeBtn) {
        viewResumeBtn.addEventListener('click', () => {
            const name = document.getElementById('sch-cand-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') showToast(`Viewing resume for ${name}`, 'info');
        });
    }

    // Add Interviewer link button
    const addInterviewerBtn = document.getElementById('btn-sch-add-interviewer');
    const interviewersList = document.getElementById('sch-interviewers-list');
    if (addInterviewerBtn && interviewersList) {
        addInterviewerBtn.addEventListener('click', () => {
            const newItem = document.createElement('div');
            newItem.className = 'sch-interviewer-item';
            newItem.innerHTML = `
                <div class="app-avatar emerald sm">AR</div>
                <div class="info">
                    <div class="name">Anish Roy</div>
                    <div class="sub">Staff Frontend Engineer</div>
                </div>
                <select class="sch-select-sm">
                    <option value="Interviewer" selected>Interviewer</option>
                    <option value="Lead Interviewer">Lead Interviewer</option>
                    <option value="Shadow">Shadow</option>
                </select>
                <button type="button" class="sch-btn-delete"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
            `;
            interviewersList.appendChild(newItem);
            if (typeof showToast === 'function') showToast('Added Anish Roy as interviewer.', 'info');
        });
    }

    // Event delegation for deleting interviewer items
    if (interviewersList) {
        interviewersList.addEventListener('click', (e) => {
            const delBtn = e.target.closest('.sch-btn-delete');
            if (delBtn) {
                const item = delBtn.closest('.sch-interviewer-item');
                if (item) item.remove();
            }
        });
    }

    // Submit Schedule Interview Form
    const submitBtn = document.getElementById('btn-submit-schedule-modal');
    if (submitBtn) {
        submitBtn.addEventListener('click', () => {
            const candName = document.getElementById('sch-cand-name')?.textContent || 'Rahul Kumar';
            const titleVal = document.getElementById('input-sch-title')?.value || 'Technical Round';
            const dateVal = document.getElementById('input-sch-date')?.value || '2025-09-12';
            const timeVal = document.getElementById('select-sch-time')?.value || '10:30 AM';

            if (typeof showToast === 'function') {
                showToast(`Interview "${titleVal}" scheduled for ${candName} on ${dateVal} at ${timeVal}!`, 'success');
            }
            closeScheduleInterviewModal();
        });
    }

    // Global Event Delegation: Click on "+ Schedule Interview" or "Reschedule" buttons anywhere
    document.addEventListener('click', (e) => {
        const scheduleBtn = e.target.closest('.btn-schedule-interview') || e.target.closest('#btn-schedule-interview-top') || e.target.closest('#btn-vj-schedule-interview-header') || e.target.closest('.btn-app-quick-interview');
        if (scheduleBtn) {
            e.preventDefault();
            openScheduleInterviewModal({ formOnly: true });
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn) {
            const txt = genericBtn.textContent.trim();
            if (txt === '+ Schedule Interview' || txt === 'Schedule Interview' || txt === 'Reschedule' || txt === 'Reschedule Interview') {
                e.preventDefault();
                const isTopHeaderBtn = genericBtn.id === 'btn-vj-schedule-interview-header' || 
                                       genericBtn.closest('.interviews-header') || 
                                       genericBtn.closest('.co-section-header') || 
                                       genericBtn.closest('.co-hdr-actions');
                
                if (isTopHeaderBtn && (txt === '+ Schedule Interview' || txt === 'Schedule Interview')) {
                    openScheduleInterviewModal({ formOnly: true });
                } else {
                    const card = genericBtn.closest('.vj-interview-card') || genericBtn.closest('.co-card') || genericBtn.closest('tr') || genericBtn.closest('#modal-candidate-profile');
                    const candName = card ? (card.querySelector('.vj-cand-name, .co-user-name, .app-cand-name, .cp-cand-name, #cp-cand-name')?.textContent || 'Rahul Kumar') : 'Rahul Kumar';
                    const avatar = card ? (card.querySelector('.vj-avatar, .co-avatar-sm, .app-avatar, .cp-avatar, #cp-avatar')?.textContent || 'RK') : 'RK';

                    openScheduleInterviewModal({
                        candidateName: candName.trim(),
                        avatar: avatar.trim()
                    });
                }
            }
        }
    });
}

/* ==========================================================================
   CANDIDATE PROFILE MODAL (#modal-candidate-profile) HANDLERS
   ========================================================================== */

export function openCandidateProfileModal(data = {}) {
    const modal = document.getElementById('modal-candidate-profile');
    if (!modal) return;

    if (data.avatar) {
        const el = document.getElementById('cp-cand-avatar');
        if (el) el.textContent = data.avatar;
    }
    if (data.candidateName) {
        const el = document.getElementById('cp-cand-name');
        if (el) el.textContent = data.candidateName;
        const infoName = document.getElementById('cp-info-name');
        if (infoName) infoName.textContent = data.candidateName;
    }
    if (data.role) {
        const el = document.getElementById('cp-cand-role');
        if (el) el.textContent = data.role;
        const appJobTitle = document.getElementById('cp-app-job-title');
        if (appJobTitle) appJobTitle.textContent = data.role;
    }
    if (data.stage) {
        const el = document.getElementById('cp-cand-stage');
        if (el) el.innerHTML = `<span class="app-status-dot amber"></span> ${data.stage}`;
        const appStage = document.getElementById('cp-app-status-pill');
        if (appStage) appStage.innerHTML = `<span class="app-status-dot amber"></span> ${data.stage}`;
    }
    if (data.email) {
        const el = document.getElementById('cp-meta-email');
        if (el) el.textContent = data.email;
        const infoEmail = document.getElementById('cp-info-email');
        if (infoEmail) infoEmail.textContent = data.email;
    }
    if (data.phone) {
        const el = document.getElementById('cp-meta-phone');
        if (el) el.textContent = data.phone;
        const infoPhone = document.getElementById('cp-info-phone');
        if (infoPhone) infoPhone.textContent = data.phone;
    }
    if (data.location) {
        const el = document.getElementById('cp-meta-loc');
        if (el) el.textContent = data.location;
        const infoLoc = document.getElementById('cp-info-location');
        if (infoLoc) infoLoc.textContent = data.location;
    }
    if (data.exp) {
        const el = document.getElementById('cp-meta-exp');
        if (el) el.textContent = data.exp;
    }

    // Reset subtabs to Overview
    const tabItems = modal.querySelectorAll('.cp-tab-item');
    const tabPanes = modal.querySelectorAll('.cp-tab-pane');
    tabItems.forEach(t => t.classList.remove('active'));
    tabPanes.forEach(p => p.classList.remove('active'));

    const overviewTab = modal.querySelector('.cp-tab-item[data-tab="overview"]');
    const overviewPane = document.getElementById('cp-pane-overview');
    if (overviewTab) overviewTab.classList.add('active');
    if (overviewPane) overviewPane.classList.add('active');

    modal.classList.add('active', 'show');
}

export function closeCandidateProfileModal() {
    const modal = document.getElementById('modal-candidate-profile');
    if (modal) modal.classList.remove('active', 'show');
}

export function setupCandidateProfileModalHandlers() {
    const modal = document.getElementById('modal-candidate-profile');
    const closeBtn = document.getElementById('btn-close-candidate-profile');
    const footerCloseBtn = document.getElementById('btn-close-candidate-profile-footer');

    if (closeBtn) closeBtn.addEventListener('click', closeCandidateProfileModal);
    if (footerCloseBtn) footerCloseBtn.addEventListener('click', closeCandidateProfileModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeCandidateProfileModal();
        });

        // Subtabs switching
        const tabsBar = modal.querySelector('.cp-tabs-bar');
        if (tabsBar) {
            tabsBar.addEventListener('click', (e) => {
                const tabItem = e.target.closest('.cp-tab-item');
                if (!tabItem) return;
                const tabKey = tabItem.getAttribute('data-tab');

                modal.querySelectorAll('.cp-tab-item').forEach(t => t.classList.remove('active'));
                modal.querySelectorAll('.cp-tab-pane').forEach(p => p.classList.remove('active'));

                tabItem.classList.add('active');
                const targetPane = document.getElementById(`cp-pane-${tabKey}`);
                if (targetPane) targetPane.classList.add('active');
            });
        }
    }

    // Schedule Interview button connection
    const schBtn = document.getElementById('btn-cp-schedule-interview');
    if (schBtn) {
        schBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Rahul Kumar';
            const avatar = document.getElementById('cp-cand-avatar')?.textContent || 'RK';
            const role = document.getElementById('cp-cand-role')?.textContent || 'Senior Frontend Engineer';
            const email = document.getElementById('cp-meta-email')?.textContent || 'rahul.kumar@gmail.com';
            const phone = document.getElementById('cp-meta-phone')?.textContent || '+91 98765 43210';
            
            closeCandidateProfileModal();
            openScheduleInterviewModal({
                candidateName: name,
                avatar: avatar,
                role: role,
                email: email,
                phone: phone,
                title: `Interview with ${name}`
            });
        });
    }

    // Send Message button connection
    const msgBtn = document.getElementById('btn-cp-send-message');
    if (msgBtn) {
        msgBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Rahul Kumar';
            const email = document.getElementById('cp-meta-email')?.textContent || 'rahul.kumar@gmail.com';
            const role = document.getElementById('cp-cand-role')?.textContent || 'Senior Frontend Engineer';

            if (typeof openContactManagerModal === 'function') {
                closeCandidateProfileModal();
                openContactManagerModal({ name, email, role });
            } else {
                if (typeof showToast === 'function') {
                    showToast(`Opening message dialog with ${name} (${email})...`, 'info');
                }
            }
        });
    }

    // Three-dots More button dropdown toggle & actions
    const moreBtn = document.getElementById('btn-cp-more');
    const dropdown = document.getElementById('cp-more-dropdown');

    if (moreBtn && dropdown) {
        moreBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = dropdown.classList.contains('show');
            dropdown.classList.toggle('show', !isOpen);
            moreBtn.setAttribute('aria-expanded', !isOpen);
        });

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            if (!e.target.closest('.cp-more-wrapper')) {
                dropdown.classList.remove('show');
                moreBtn.setAttribute('aria-expanded', 'false');
            }
        });

        // Dropdown Item 1: Download Resume
        const dlResume = document.getElementById('cp-act-download-resume');
        if (dlResume) {
            dlResume.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (typeof showToast === 'function') showToast(`Downloading resume for ${name}...`, 'success');
            });
        }

        // Dropdown Item 2: Share Profile
        const shareProf = document.getElementById('cp-act-share-profile');
        if (shareProf) {
            shareProf.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (navigator.clipboard) {
                    navigator.clipboard.writeText(window.location.href);
                }
                if (typeof showToast === 'function') showToast(`Shared link for ${name}'s profile copied to clipboard!`, 'success');
            });
        }

        // Dropdown Item 3: Print / Export PDF
        const printProf = document.getElementById('cp-act-print-profile');
        if (printProf) {
            printProf.addEventListener('click', () => {
                dropdown.classList.remove('show');
                if (typeof showToast === 'function') showToast('Preparing printable Candidate Profile PDF...', 'info');
                setTimeout(() => window.print(), 300);
            });
        }

        // Dropdown Item 4: Move Candidate Stage
        const changeStage = document.getElementById('cp-act-change-stage');
        if (changeStage) {
            changeStage.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                const stages = ['Shortlisted', 'Interviewed', 'Hired'];
                const curStage = document.getElementById('cp-cand-stage')?.textContent?.trim() || 'Under Review';
                const nextIdx = (stages.indexOf(curStage) + 1) % stages.length;
                const newStage = stages[nextIdx];

                openStageConfirmationPopup({
                    action: 'move',
                    candidateName: name,
                    targetStage: newStage,
                    onConfirm: () => {
                        const stageEl = document.getElementById('cp-cand-stage');
                        const appStageEl = document.getElementById('cp-app-status-pill');
                        let dotColor = newStage === 'Shortlisted' || newStage === 'Hired' ? 'green' : 'blue';
                        let pillClass = newStage === 'Shortlisted' || newStage === 'Hired' ? 'shortlisted' : 'interviewed';
                        if (stageEl) {
                            stageEl.className = `app-status-pill ${pillClass}`;
                            stageEl.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${newStage}`;
                        }
                        if (appStageEl) {
                            appStageEl.className = `app-status-pill ${pillClass}`;
                            appStageEl.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${newStage}`;
                        }
                        if (typeof showToast === 'function') showToast(`Moved ${name} to stage: ${newStage}`, 'success');
                    }
                });
            });
        }

        // Dropdown Item 5: Flag Candidate
        const flagCand = document.getElementById('cp-act-flag');
        if (flagCand) {
            flagCand.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                if (typeof showToast === 'function') showToast(`Candidate ${name} flagged for team review.`, 'info');
            });
        }

        // Dropdown Item 6: Archive Candidate
        const archiveCand = document.getElementById('cp-act-archive');
        if (archiveCand) {
            archiveCand.addEventListener('click', () => {
                dropdown.classList.remove('show');
                const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
                openStageConfirmationPopup({
                    action: 'archive',
                    candidateName: name,
                    targetStage: 'Archived',
                    onConfirm: () => {
                        if (typeof showToast === 'function') showToast(`Candidate ${name} archived.`, 'error');
                        closeCandidateProfileModal();
                    }
                });
            });
        }
    }

    // Modal Confirmation Popover Popup Logic
    let currentStageConfirmCallback = null;
    let currentStageCancelCallback = null;

    function openStageConfirmationPopup({ action, candidateName, targetStage, onConfirm, onCancel }) {
        const modal = document.getElementById('modal-app-stage-confirm');
        const titleEl = document.getElementById('cp-confirm-title');
        const msgEl = document.getElementById('cp-confirm-message');
        const badgeEl = document.getElementById('cp-confirm-stage-badge');
        const iconWrapper = document.getElementById('cp-confirm-icon-wrapper');
        const iconSvg = document.getElementById('cp-confirm-icon-svg');
        const proceedBtn = document.getElementById('btn-proceed-stage-confirm');

        if (!modal) return;

        currentStageConfirmCallback = onConfirm;
        currentStageCancelCallback = onCancel;

        const isReject = action === 'reject' || targetStage === 'Rejected';

        if (titleEl) {
            titleEl.textContent = isReject ? 'Confirm Rejection' : `Move to ${targetStage}`;
        }

        if (msgEl) {
            msgEl.innerHTML = isReject
                ? `Are you sure you want to reject the application for <strong>${candidateName}</strong>? This will update the candidate status to Rejected.`
                : `Are you sure you want to move candidate <strong>${candidateName}</strong> to the <strong>${targetStage}</strong> stage?`;
        }

        if (badgeEl) {
            if (isReject) {
                badgeEl.className = 'app-status-pill rejected';
                badgeEl.innerHTML = '<span class="app-status-dot red"></span> Rejected';
            } else if (targetStage === 'Shortlisted' || targetStage === 'Hired') {
                badgeEl.className = 'app-status-pill shortlisted';
                badgeEl.innerHTML = `<span class="app-status-dot green"></span> ${targetStage}`;
            } else if (targetStage === 'Interviewed' || targetStage === 'Interviewing') {
                badgeEl.className = 'app-status-pill interviewed';
                badgeEl.innerHTML = `<span class="app-status-dot blue"></span> ${targetStage}`;
            } else {
                badgeEl.className = 'app-status-pill review';
                badgeEl.innerHTML = `<span class="app-status-dot amber"></span> ${targetStage}`;
            }
        }

        if (iconWrapper && iconSvg) {
            if (isReject) {
                iconWrapper.style.background = '#FEF2F2';
                iconWrapper.style.color = '#DC2626';
                iconSvg.innerHTML = '<polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>';
            } else {
                iconWrapper.style.background = '#EFF6FF';
                iconWrapper.style.color = '#2563EB';
                iconSvg.innerHTML = '<polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/>';
            }
        }

        if (proceedBtn) {
            proceedBtn.textContent = isReject ? 'Yes, Reject Application' : `Yes, Move to ${targetStage}`;
            proceedBtn.style.background = isReject ? '#DC2626' : '#2563EB';
        }

        modal.classList.add('show');
        modal.style.display = 'flex';
    }

    function closeStageConfirmationPopup() {
        const modal = document.getElementById('modal-app-stage-confirm');
        if (modal) {
            modal.classList.remove('show');
            modal.style.display = 'none';
        }
    }

    // Bind confirmation popup buttons
    const btnCloseConfirm = document.getElementById('btn-close-stage-confirm');
    const btnCancelConfirm = document.getElementById('btn-cancel-stage-confirm');
    const btnProceedConfirm = document.getElementById('btn-proceed-stage-confirm');
    const modalConfirmBackdrop = document.getElementById('modal-app-stage-confirm');

    if (btnCloseConfirm) {
        btnCloseConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
        });
    }

    if (btnCancelConfirm) {
        btnCancelConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
        });
    }

    if (modalConfirmBackdrop) {
        modalConfirmBackdrop.addEventListener('click', (e) => {
            if (e.target === modalConfirmBackdrop) {
                closeStageConfirmationPopup();
                if (typeof currentStageCancelCallback === 'function') currentStageCancelCallback();
            }
        });
    }

    if (btnProceedConfirm) {
        btnProceedConfirm.addEventListener('click', () => {
            closeStageConfirmationPopup();
            if (typeof currentStageConfirmCallback === 'function') {
                currentStageConfirmCallback();
            }
        });
    }

    // Candidate Profile Footer Reject Button
    const rejectBtn = document.getElementById('btn-cp-reject');
    if (rejectBtn) {
        rejectBtn.addEventListener('click', () => {
            const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';
            openStageConfirmationPopup({
                action: 'reject',
                candidateName: name,
                targetStage: 'Rejected',
                onConfirm: () => {
                    const stagePill = document.getElementById('cp-cand-stage');
                    const appStatusPill = document.getElementById('cp-app-status-pill');
                    if (stagePill) {
                        stagePill.className = 'app-status-pill rejected';
                        stagePill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                    }
                    if (appStatusPill) {
                        appStatusPill.className = 'app-status-pill rejected';
                        appStatusPill.innerHTML = '<span class="app-status-dot red"></span> Rejected';
                    }
                    if (typeof showToast === 'function') showToast(`Candidate ${name} marked as Rejected.`, 'error');
                }
            });
        });
    }

    // Candidate Profile Footer Stage Select Dropdown
    const moveStageSelect = document.getElementById('select-cp-stage-move');
    if (moveStageSelect) {
        moveStageSelect.addEventListener('change', (e) => {
            const targetStage = e.target.value;
            if (!targetStage) return;

            const name = document.getElementById('cp-cand-name')?.textContent || 'Candidate';

            openStageConfirmationPopup({
                action: targetStage === 'Rejected' ? 'reject' : 'move',
                candidateName: name,
                targetStage: targetStage,
                onConfirm: () => {
                    const stagePill = document.getElementById('cp-cand-stage');
                    const appStatusPill = document.getElementById('cp-app-status-pill');

                    let dotColor = 'amber';
                    let pillClass = 'review';
                    if (targetStage === 'Shortlisted' || targetStage === 'Hired') {
                        dotColor = 'green';
                        pillClass = 'shortlisted';
                    } else if (targetStage === 'Interviewed') {
                        dotColor = 'blue';
                        pillClass = 'interviewed';
                    } else if (targetStage === 'Rejected') {
                        dotColor = 'red';
                        pillClass = 'rejected';
                    }

                    if (stagePill) {
                        stagePill.className = `app-status-pill ${pillClass}`;
                        stagePill.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${targetStage}`;
                    }
                    if (appStatusPill) {
                        appStatusPill.className = `app-status-pill ${pillClass}`;
                        appStatusPill.innerHTML = `<span class="app-status-dot ${dotColor}"></span> ${targetStage}`;
                    }

                    if (typeof showToast === 'function') {
                        showToast(`Candidate ${name} successfully moved to ${targetStage}.`, targetStage === 'Rejected' ? 'error' : 'success');
                    }
                    moveStageSelect.value = '';
                },
                onCancel: () => {
                    moveStageSelect.value = '';
                }
            });
        });
    }

    const nextBtn = document.getElementById('btn-cp-next-cand');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            openCandidateProfileModal({
                candidateName: 'Pooja Sundaram',
                avatar: 'PS',
                role: 'Web Developer',
                stage: 'Hired',
                email: 'pooja.s@gmail.com',
                phone: '+91 91234 56789',
                location: 'Chennai, Tamil Nadu',
                exp: '2.8 years experience'
            });
            if (typeof showToast === 'function') showToast('Loaded next candidate profile (Pooja Sundaram).', 'info');
        });
    }

    // Add Note in Notes pane
    const addNoteBtn = document.getElementById('btn-cp-add-note');
    const noteInput = document.getElementById('input-cp-new-note');
    const noteThread = document.getElementById('cp-notes-thread');
    if (addNoteBtn && noteInput && noteThread) {
        addNoteBtn.addEventListener('click', () => {
            const text = noteInput.value.trim();
            if (!text) return;
            const newCard = document.createElement('div');
            newCard.style.cssText = 'background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:10px 12px;';
            newCard.innerHTML = `
                <div style="display: flex; justify-content: space-between; font-size: 0.75rem; color: #64748B; margin-bottom: 4px;">
                    <span style="font-weight: 700; color: #0F172A;">Bhopal Reddy (You)</span>
                    <span>Just now</span>
                </div>
                <div style="font-size: 0.8125rem; color: #334155;">${text}</div>
            `;
            noteThread.prepend(newCard);
            noteInput.value = '';
            if (typeof showToast === 'function') showToast('Note added to candidate profile.', 'success');
        });
    }

    // Global Event Delegation: Click on ANY "View Profile" button anywhere opens #modal-candidate-profile
    document.addEventListener('click', (e) => {
        const viewProfBtn = e.target.closest('.btn-view-profile') || e.target.closest('[data-action="view-profile"]');
        if (viewProfBtn) {
            e.preventDefault();
            const data = {
                candidateName: viewProfBtn.getAttribute('data-name') || 'Rahul Kumar',
                avatar: viewProfBtn.getAttribute('data-avatar') || 'RK',
                stage: viewProfBtn.getAttribute('data-stage') || 'Shortlisted',
                role: viewProfBtn.getAttribute('data-role') || 'Senior Frontend Engineer',
                email: viewProfBtn.getAttribute('data-email') || 'rahul.kumar@gmail.com',
                phone: viewProfBtn.getAttribute('data-phone') || '+91 98765 43210',
                location: viewProfBtn.getAttribute('data-location') || 'Bangalore, Karnataka',
                exp: viewProfBtn.getAttribute('data-exp') || '5+ years experience'
            };
            openCandidateProfileModal(data);
            return;
        }

        const genericBtn = e.target.closest('button');
        if (genericBtn) {
            const txt = genericBtn.textContent.trim();
            if (txt === 'View Profile' || txt === 'View Profile Details') {
                e.preventDefault();
                const card = genericBtn.closest('.vj-candidate-item') || genericBtn.closest('.sch-cand-box') || genericBtn.closest('tr') || genericBtn.closest('.co-card');
                let name = 'Rahul Kumar';
                let avatar = 'RK';
                let role = 'Senior Frontend Engineer';
                let email = 'rahul.kumar@gmail.com';
                let phone = '+91 98765 43210';
                if (card) {
                    name = card.querySelector('.sch-cand-name, .vj-cand-name, .co-user-name, .app-cand-name, h3, h4')?.textContent || 'Rahul Kumar';
                    avatar = card.querySelector('.sch-cand-avatar, .vj-avatar, .co-avatar-sm, .app-avatar')?.textContent || 'RK';
                    role = card.querySelector('.sch-cand-role-id, .vj-cand-role, .sub')?.textContent || 'Senior Frontend Engineer';
                }
                openCandidateProfileModal({
                    candidateName: name.trim(),
                    avatar: avatar.trim(),
                    role: role.trim(),
                    email,
                    phone
                });
            }
        }
    });
}

/* ==========================================================================
   COMPANY ADMIN INTERVIEWS SECTION (#view-interviews) HANDLERS
   Matching media_1789272769481.png
   ========================================================================== */

let interviewsDataList = [];
let currentInterviewStatusFilter = 'all';

function getDefaultInterviewsData() {
    return [];
}

async function loadInterviewsSectionData() {
    try {
        const companyId = currentCompanyId || 1;
        const res = await companyApi.getCompanyInterviews(companyId);
        if (res && res.data && Array.isArray(res.data.content)) {
            interviewsDataList = res.data.content.map(mapInterviewResponseToUi);
        } else if (res && res.data && Array.isArray(res.data)) {
            interviewsDataList = res.data.map(mapInterviewResponseToUi);
        } else {
            interviewsDataList = [];
        }
    } catch (e) {
        console.warn('Could not fetch interviews from backend:', e);
        interviewsDataList = [];
    }
    updateInterviewStatCounts();
    filterAndRenderInterviewsTable();
}

function mapInterviewResponseToUi(item) {
    return {
        id: item.id,
        candidateName: item.candidateName || item.applicantName || 'Candidate',
        email: item.candidateEmail || item.applicantEmail || '',
        initials: getInitials(item.candidateName || item.applicantName || 'C'),
        avatarBg: '#8B5CF6',
        jobTitle: item.jobTitle || 'Role',
        jobCode: item.jobCode || ('#HIRR-' + String(item.id).padStart(3, '0')),
        type: item.type || item.interviewType || 'Video Interview',
        typeCategory: (item.type || 'video').toLowerCase().includes('technical') ? 'technical' : 'video',
        date: item.scheduledAtFormatted || item.scheduledAt || 'Scheduled',
        duration: item.durationMinutes ? `${item.durationMinutes} mins` : '60 mins',
        interviewers: (item.interviewers || []).map(i => ({
            initials: getInitials(typeof i === 'string' ? i : (i.name || i.email || 'I')),
            bg: '#2563EB',
            name: typeof i === 'string' ? i : (i.name || i.email || 'Interviewer')
        })),
        extraCount: 0,
        status: item.status ? (item.status.charAt(0) + item.status.slice(1).toLowerCase()) : 'Scheduled',
        statusKey: (item.status || 'scheduled').toLowerCase()
    };
}

function getInterviewTypeIconHtml(type) {
    if (type === 'Video Interview') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
        </div>`;
    } else if (type === 'Technical Round') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>
        </div>`;
    } else if (type === 'HR Round' || type === 'Panel Interview') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#FEF3C7; display:flex; align-items:center; justify-content:center; color:#D97706; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
        </div>`;
    } else if (type === 'Culture Fit') {
        return `<div style="width:32px; height:32px; border-radius:8px; background:#DCFCE7; display:flex; align-items:center; justify-content:center; color:#059669; flex-shrink:0;">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
        </div>`;
    }
    return `<div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB; flex-shrink:0;">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/></svg>
    </div>`;
}

function getStatusBadgeHtml(status) {
    if (status === 'Scheduled') {
        return `<span class="int-status-badge scheduled">Scheduled</span>`;
    } else if (status === 'Upcoming') {
        return `<span class="int-status-badge upcoming">Upcoming</span>`;
    } else if (status === 'Completed') {
        return `<span class="int-status-badge completed">Completed</span>`;
    } else if (status === 'Cancelled') {
        return `<span class="int-status-badge cancelled">Cancelled</span>`;
    }
    return `<span class="int-status-badge scheduled">${status}</span>`;
}

function filterAndRenderInterviewsTable() {
    const tbody = document.getElementById('int-table-body');
    const overviewIntTbody = document.getElementById('co-overview-interviews-tbody');

    if (overviewIntTbody) {
        const upcomingList = (interviewsDataList || []).filter(i => i.status === 'Upcoming' || i.status === 'Scheduled');
        if (upcomingList.length === 0) {
            overviewIntTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; padding: 24px; color: #64748B;">No upcoming interviews scheduled</td></tr>`;
        } else {
            overviewIntTbody.innerHTML = upcomingList.slice(0, 5).map(item => `
                <tr>
                    <td>
                        <div class="co-candidate-cell">
                            <div class="co-cand-avatar" style="background-color: ${item.avatarBg || '#2563EB'};">${escapeHtml(item.initials)}</div>
                            <div><div class="co-cell-main">${escapeHtml(item.candidateName)}</div></div>
                        </div>
                    </td>
                    <td>${escapeHtml(item.jobTitle)}</td>
                    <td>${escapeHtml(item.date)}</td>
                    <td><div class="co-type-pill"><span>${escapeHtml(item.type)}</span></div></td>
                    <td style="text-align: right;"><button class="co-btn-action" title="Options">⋮</button></td>
                </tr>
            `).join('');
        }
    }

    if (!tbody) return;

    const query = (document.getElementById('int-search-input')?.value || '').toLowerCase().trim();
    const jobFilterVal = document.getElementById('int-filter-job')?.value || 'all';
    const interviewerFilterVal = document.getElementById('int-filter-interviewer')?.value || 'all';
    const typeFilterVal = document.getElementById('int-filter-type')?.value || 'all';

    let filtered = interviewsDataList.filter(item => {
        if (currentInterviewStatusFilter === 'upcoming') {
            if (item.status !== 'Scheduled' && item.status !== 'Upcoming') return false;
        } else if (currentInterviewStatusFilter === 'completed') {
            if (item.status !== 'Completed') return false;
        } else if (currentInterviewStatusFilter === 'cancelled') {
            if (item.status !== 'Cancelled') return false;
        }

        if (jobFilterVal !== 'all' && item.jobTitle !== jobFilterVal) return false;

        if (interviewerFilterVal !== 'all') {
            const hasInterviewer = item.interviewers.some(i => i.initials === interviewerFilterVal);
            if (!hasInterviewer) return false;
        }

        if (typeFilterVal !== 'all' && item.type !== typeFilterVal) return false;

        if (query) {
            const matchName = item.candidateName.toLowerCase().includes(query);
            const matchEmail = item.email.toLowerCase().includes(query);
            const matchJob = item.jobTitle.toLowerCase().includes(query);
            const matchType = item.type.toLowerCase().includes(query);
            const matchInterviewer = item.interviewers.some(i => i.name.toLowerCase().includes(query) || i.initials.toLowerCase().includes(query));
            if (!matchName && !matchEmail && !matchJob && !matchType && !matchInterviewer) return false;
        }

        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="padding: 40px; text-align: center; color: #64748B;">
                    <div style="font-weight: 600; font-size: 0.9375rem; color: #334155; margin-bottom: 4px;">No interviews found</div>
                    <div style="font-size: 0.8125rem;">Try adjusting your filters or search terms.</div>
                </td>
            </tr>
        `;
        const paginationInfo = document.getElementById('int-pagination-info');
        if (paginationInfo) paginationInfo.textContent = `Showing 0 to 0 of ${interviewsDataList.length} interviews`;
        return;
    }

    tbody.innerHTML = filtered.map(item => {
        const typeIcon = getInterviewTypeIconHtml(item.type);
        const statusBadge = getStatusBadgeHtml(item.status);

        const interviewersStack = `
            <div class="int-avatar-stack">
                ${item.interviewers.map(i => `<div class="int-avatar-circle" style="background:${i.bg};" title="${i.name}">${i.initials}</div>`).join('')}
                ${item.extraCount > 0 ? `<div class="int-avatar-circle plus-badge">+${item.extraCount}</div>` : ''}
            </div>
        `;

        let actionButtons = `
            <div style="display: flex; align-items: center; justify-content: flex-end; gap: 6px; white-space: nowrap;">
                <button type="button" class="int-btn-view" data-int-id="${item.id}">
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                    <span>View</span>
                </button>
                <button type="button" class="int-btn-more" data-int-id="${item.id}" title="More Actions">⋮</button>
            </div>
        `;

        return `
            <tr style="border-bottom: 1px solid #E2E8F0; transition: background 0.15s;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                <td style="padding: 12px 14px;">
                    <div style="display: flex; align-items: center; gap: 10px;">
                        <div style="width: 32px; height: 32px; border-radius: 50%; background: ${item.avatarBg}; color: #FFFFFF; font-weight: 700; font-size: 0.75rem; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                            ${item.initials}
                        </div>
                        <div style="min-width: 0;">
                            <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${item.candidateName}</div>
                            <div style="font-size: 0.72rem; color: #64748B; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${item.email}</div>
                        </div>
                    </div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="font-weight: 600; color: #0F172A; font-size: 0.8125rem; white-space: nowrap;">${item.jobTitle}</div>
                    <div style="font-size: 0.72rem; color: #94A3B8;">${item.jobCode}</div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        ${typeIcon}
                        <span style="font-weight: 500; color: #334155; font-size: 0.8125rem; white-space: nowrap;">${item.type}</span>
                    </div>
                </td>
                <td style="padding: 12px 14px;">
                    <div style="font-weight: 600; color: #0F172A; font-size: 0.8125rem; white-space: nowrap;">${item.date}</div>
                    <div style="font-size: 0.72rem; color: #64748B;">${item.duration}</div>
                </td>
                <td style="padding: 12px 10px;">
                    ${interviewersStack}
                </td>
                <td style="padding: 12px 10px;">
                    ${statusBadge}
                </td>
                <td style="padding: 12px 14px; text-align: right;">
                    ${actionButtons}
                </td>
            </tr>
        `;
    }).join('');

    const paginationInfo = document.getElementById('int-pagination-info');
    if (paginationInfo) {
        paginationInfo.textContent = `Showing 1 to ${filtered.length} of ${interviewsDataList.length} interviews`;
    }

    tbody.querySelectorAll('.int-btn-view').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = parseInt(btn.getAttribute('data-int-id'));
            const item = interviewsDataList.find(i => i.id === id);
            if (item && typeof openInterviewDetailsModal === 'function') {
                openInterviewDetailsModal({
                    candidateName: item.candidateName,
                    jobTitle: item.jobTitle,
                    jobCode: item.jobCode,
                    initials: item.initials,
                    avatarBg: item.avatarBg,
                    email: item.email || `${item.candidateName.toLowerCase().replace(/\s+/g, '.')}@email.com`,
                    phone: item.phone || '+91 98765 43210',
                    location: item.location || 'Bangalore, Karnataka, India',
                    linkedin: item.linkedin || `linkedin.com/in/${item.candidateName.toLowerCase().replace(/\s+/g, '-')}`,
                    department: item.department || (item.jobTitle.includes('Design') ? 'Design' : 'Engineering'),
                    appliedDate: item.appliedDate || '7 Sep 2025, 10:24 AM',
                    source: item.source || 'LinkedIn',
                    stage: item.candidateStage || 'Under Review',
                    score: item.score || '88% Match',
                    status: item.status,
                    date: item.date,
                    duration: item.duration,
                    type: item.type,
                    online: 'Google Meet (Online)',
                    locationRoom: 'N/A',
                    heroTitle: `${item.type} - ${item.jobTitle ? item.jobTitle.split(' ')[0] : 'Frontend'}`,
                    meetLink: item.meetLink || 'https://meet.google.com/hir-rapp-tech',
                    timeZone: 'Asia/Kolkata (IST)',
                    createdBy: 'Koram Bhupal Reddy',
                    createdDate: '7 Sep 2025, 10:30 AM',
                    interviewers: item.interviewers,
                    description: item.description || 'This technical round will focus on frontend development skills, including React.js, Next.js, state management, component design, and problem solving. The candidate will be given coding problems and will also discuss past projects and technical decisions.',
                    focusList: item.focusList || [
                        'React.js and Next.js concepts',
                        'Component design and state management',
                        'Problem solving and DSA (medium level)',
                        'Real-world project discussion',
                        'Code quality and best practices'
                    ]
                });
            }
        });
    });

    tbody.querySelectorAll('.int-btn-more').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-int-id'));
            toggleIntActionDropdown(btn, id);
        });
    });
}

let activeIntDropdownId = null;

function toggleIntActionDropdown(buttonEl, itemId) {
    let dropdown = document.getElementById('int-action-dropdown');
    if (activeIntDropdownId === itemId && dropdown && dropdown.style.display === 'flex') {
        hideIntActionDropdown();
        return;
    }
    showIntActionDropdown(buttonEl, itemId);
}

function hideIntActionDropdown() {
    let dropdown = document.getElementById('int-action-dropdown');
    if (dropdown) {
        dropdown.style.display = 'none';
    }
    activeIntDropdownId = null;
}

function showIntActionDropdown(buttonEl, itemId) {
    const item = interviewsDataList.find(i => i.id === itemId);
    if (!item) return;

    let dropdown = document.getElementById('int-action-dropdown');
    if (!dropdown) {
        dropdown = document.createElement('div');
        dropdown.id = 'int-action-dropdown';
        dropdown.className = 'int-dropdown-menu';
        document.body.appendChild(dropdown);
    }

    const rect = buttonEl.getBoundingClientRect();
    const dropdownWidth = 190;
    
    let leftPos = rect.right - dropdownWidth;
    if (leftPos < 10) leftPos = 10;
    let topPos = rect.bottom + window.scrollY + 4;

    dropdown.style.top = topPos + 'px';
    dropdown.style.left = leftPos + 'px';
    dropdown.style.display = 'flex';
    activeIntDropdownId = itemId;

    let itemsHtml = `
        <button type="button" class="int-dropdown-item" data-action="view-details" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
            <span>View Details</span>
        </button>
        <button type="button" class="int-dropdown-item" data-action="feedback" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
            <span>${item.status === 'Completed' ? 'View Feedback' : 'Submit Feedback'}</span>
        </button>
        <button type="button" class="int-dropdown-item" data-action="reschedule" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/><path d="M12 14l2 2 4-4"/></svg>
            <span>${item.status === 'Completed' ? 'Schedule Follow-Up' : 'Reschedule Interview'}</span>
        </button>
        ${item.status !== 'Completed' && item.status !== 'Cancelled' ? `
            <button type="button" class="int-dropdown-item" data-action="reminder" data-id="${item.id}">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                <span>Send Reminder</span>
            </button>
        ` : ''}
        <button type="button" class="int-dropdown-item" data-action="profile" data-id="${item.id}">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
            <span>Candidate Profile</span>
        </button>
    `;

    if (item.status !== 'Cancelled' && item.status !== 'Completed') {
        itemsHtml += `
            <div class="int-dropdown-divider"></div>
            <button type="button" class="int-dropdown-item danger" data-action="cancel" data-id="${item.id}">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                <span>Cancel Interview</span>
            </button>
        `;
    }

    dropdown.innerHTML = itemsHtml;

    dropdown.querySelectorAll('.int-dropdown-item').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const action = btn.getAttribute('data-action');
            const id = parseInt(btn.getAttribute('data-id'));
            handleIntActionClick(action, id);
            hideIntActionDropdown();
        });
    });
}

function handleIntActionClick(action, id) {
    const item = interviewsDataList.find(i => i.id === id);
    if (!item) return;

    if (action === 'view-details') {
        if (typeof openInterviewDetailsModal === 'function') {
            openInterviewDetailsModal({
                candidateName: item.candidateName,
                role: item.jobTitle,
                avatar: item.initials,
                status: item.status,
                date: item.date,
                time: item.duration,
                round: item.type,
                duration: item.duration,
                interviewersCount: item.interviewers.length + item.extraCount,
                meetLink: 'https://meet.google.com/abc-defg-hij'
            });
        }
    } else if (action === 'feedback') {
        openSubmitInterviewFeedbackModal(item);
    } else if (action === 'reschedule') {
        if (typeof openScheduleInterviewModal === 'function') {
            openScheduleInterviewModal({
                candidateName: item.candidateName,
                avatar: item.initials,
                role: item.jobTitle,
                email: item.email,
                title: `Reschedule Interview with ${item.candidateName}`
            });
        }
    } else if (action === 'reminder') {
        if (typeof showToast === 'function') {
            showToast(`Interview reminder sent to ${item.candidateName} (${item.email})`, 'success');
        }
    } else if (action === 'profile') {
        if (typeof openCandidateProfileModal === 'function') {
            openCandidateProfileModal({
                candidateName: item.candidateName,
                avatar: item.initials,
                role: item.jobTitle,
                email: item.email,
                phone: '+91 98765 43210'
            });
        }
    } else if (action === 'cancel') {
        if (typeof openInterviewDetailsModal === 'function') {
            openInterviewDetailsModal({
                candidateName: item.candidateName,
                role: item.jobTitle,
                avatar: item.initials,
                status: item.status,
                date: item.date,
                time: item.duration,
                round: item.type,
                duration: item.duration,
                interviewersCount: item.interviewers ? item.interviewers.length : 1,
                meetLink: 'https://meet.google.com/abc-defg-hij'
            });
            setTimeout(() => {
                const popoverCancel = document.getElementById('popover-confirm-cancel');
                if (popoverCancel) popoverCancel.classList.add('show');
            }, 150);
        }
    }
}

function updateInterviewStatCounts() {
    const total = interviewsDataList.length;
    const upcoming = interviewsDataList.filter(i => i.status === 'Scheduled' || i.status === 'Upcoming').length;
    const completed = interviewsDataList.filter(i => i.status === 'Completed').length;
    const cancelled = interviewsDataList.filter(i => i.status === 'Cancelled').length;

    const totalEl = document.getElementById('int-stat-val-total');
    const upcomingEl = document.getElementById('int-stat-val-upcoming');
    const completedEl = document.getElementById('int-stat-val-completed');
    const cancelledEl = document.getElementById('int-stat-val-cancelled');

    if (totalEl) totalEl.textContent = total;
    if (upcomingEl) upcomingEl.textContent = upcoming;
    if (completedEl) completedEl.textContent = completed;
    if (cancelledEl) cancelledEl.textContent = cancelled;

    const countAllEl = document.getElementById('int-tab-count-all');
    const countUpcomingEl = document.getElementById('int-tab-count-upcoming');
    const countCompletedEl = document.getElementById('int-tab-count-completed');
    const countCancelledEl = document.getElementById('int-tab-count-cancelled');

    if (countAllEl) countAllEl.textContent = total;
    if (countUpcomingEl) countUpcomingEl.textContent = upcoming;
    if (countCompletedEl) countCompletedEl.textContent = completed;
    if (countCancelledEl) countCancelledEl.textContent = cancelled;
}

document.addEventListener('click', (e) => {
    const dropdown = document.getElementById('int-action-dropdown');
    if (dropdown && dropdown.style.display !== 'none') {
        if (!e.target.closest('#int-action-dropdown') && !e.target.closest('.int-btn-more')) {
            hideIntActionDropdown();
        }
    }
});

window.addEventListener('scroll', () => {
    hideIntActionDropdown();
}, true);

function openSubmitInterviewFeedbackModal(item) {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (!modal) return;

    if (item) {
        const avatarEl = document.getElementById('int-fb-candidate-avatar');
        const nameEl = document.getElementById('int-fb-candidate-name');
        const statusEl = document.getElementById('int-fb-candidate-status');
        const jobRoleEl = document.getElementById('int-fb-job-role');
        const jobCodeEl = document.getElementById('int-fb-job-code');
        const emailEl = document.getElementById('int-fb-email');
        const phoneEl = document.getElementById('int-fb-phone');
        const detailJobEl = document.getElementById('int-fb-detail-job');
        const detailTypeEl = document.getElementById('int-fb-detail-type');
        const detailStageEl = document.getElementById('int-fb-detail-stage');
        const detailDateTimeEl = document.getElementById('int-fb-detail-datetime');
        const detailDurationEl = document.getElementById('int-fb-detail-duration');

        if (avatarEl) {
            avatarEl.textContent = item.initials || 'PN';
            if (item.avatarBg) avatarEl.style.background = item.avatarBg;
        }
        if (nameEl) nameEl.textContent = item.candidateName || 'Priya Nair';
        if (statusEl) statusEl.textContent = item.status === 'Completed' ? 'Completed' : 'Under Review';
        if (jobRoleEl) jobRoleEl.textContent = item.jobTitle ? (item.jobTitle.startsWith('Senior') ? item.jobTitle : `Senior ${item.jobTitle}`) : 'Senior Frontend Developer';
        if (jobCodeEl) jobCodeEl.textContent = item.jobCode || '#HIRR-001';
        if (emailEl) emailEl.textContent = item.email || 'priya.nair@email.com';
        if (phoneEl) phoneEl.textContent = item.phone || '+91 98765 43210';
        if (detailJobEl) detailJobEl.textContent = item.jobTitle || 'Frontend Developer';
        if (detailTypeEl) detailTypeEl.textContent = item.type || 'Video Interview';
        if (detailStageEl) detailStageEl.textContent = item.type === 'HR Round' ? 'HR Round' : 'Technical Round';
        if (detailDateTimeEl) detailDateTimeEl.textContent = item.date || 'Today, 11:00 AM (IST)';
        if (detailDurationEl) detailDurationEl.textContent = item.duration || '60 minutes';
    }

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';
}

function closeSubmitInterviewFeedbackModal() {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (modal) {
        modal.style.display = 'none';
        document.body.style.overflow = '';
    }
}

function setupSubmitFeedbackModalHandlers() {
    const modal = document.getElementById('int-feedback-modal-overlay');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-feedback-modal');
    const cancelBtn = document.getElementById('btn-cancel-feedback-modal');
    const submitBtn = document.getElementById('btn-submit-feedback-modal');

    if (closeBtn) closeBtn.addEventListener('click', closeSubmitInterviewFeedbackModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeSubmitInterviewFeedbackModal);

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            closeSubmitInterviewFeedbackModal();
        }
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && modal.style.display === 'flex') {
            closeSubmitInterviewFeedbackModal();
        }
    });

    const recBtns = modal.querySelectorAll('.int-rec-btn');
    recBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            recBtns.forEach(b => b.className = 'int-rec-btn');
            const recValue = btn.getAttribute('data-rec');
            if (recValue === 'Strong Hire') btn.classList.add('active-strong');
            else if (recValue === 'Hire') btn.classList.add('active-hire');
            else if (recValue === 'Consider') btn.classList.add('active-consider');
            else if (recValue === 'No Hire') btn.classList.add('active-nohire');
        });
    });

    const starRows = modal.querySelectorAll('.int-stars-row');
    starRows.forEach(row => {
        const ratingId = row.getAttribute('data-rating-id');
        const scoreEl = document.getElementById(`int-score-${ratingId}`);
        const stars = row.querySelectorAll('.int-star');

        stars.forEach(star => {
            star.addEventListener('click', () => {
                const val = parseInt(star.getAttribute('data-star'));
                stars.forEach((s, idx) => {
                    if (idx < val) s.classList.add('active');
                    else s.classList.remove('active');
                });
                if (scoreEl) scoreEl.textContent = `${val}.0`;
            });
        });
    });

    const detailedText = document.getElementById('int-fb-detailed-text');
    const detailedCount = document.getElementById('int-fb-detailed-count');
    if (detailedText && detailedCount) {
        detailedText.addEventListener('input', () => {
            detailedCount.textContent = detailedText.value.length;
        });
    }

    const notesText = document.getElementById('int-fb-notes-text');
    const notesCount = document.getElementById('int-fb-notes-count');
    if (notesText && notesCount) {
        notesText.addEventListener('input', () => {
            notesCount.textContent = notesText.value.length;
        });
    }

    if (submitBtn) {
        submitBtn.addEventListener('click', () => {
            const candidateName = document.getElementById('int-fb-candidate-name')?.textContent || 'Candidate';
            if (typeof showToast === 'function') {
                showToast(`Feedback submitted successfully for ${candidateName}!`, 'success');
            }
            closeSubmitInterviewFeedbackModal();
        });
    }
}

// ==========================================================================
// CANDIDATES SECTION JS LOGIC (Matching media_1789312288368.png)
// ==========================================================================

let candidatesDataList = [];
let selectedCandidateId = null;
let currentCandidateStageFilter = 'ALL';
let isCandSelectMode = false;

function getDefaultCandidatesData() {
    return [];
}

async function loadCandidatesSectionData() {
    try {
        const companyId = currentCompanyId || 1;
        const res = await companyApi.getApplications({ companyId: companyId, page: 0, size: 50 });
        if (res && res.data && Array.isArray(res.data.content)) {
            candidatesDataList = res.data.content.map(mapApplicationResponseToCandidateUi);
        } else if (res && res.data && Array.isArray(res.data)) {
            candidatesDataList = res.data.map(mapApplicationResponseToCandidateUi);
        } else {
            candidatesDataList = [];
        }
    } catch (e) {
        console.warn('Could not fetch candidates from backend:', e);
        candidatesDataList = [];
    }
    renderCandidatesTable();
    updateCandidateStatCards();
}

function mapApplicationResponseToCandidateUi(item) {
    const statusFormatted = item.status ? (item.status.charAt(0) + item.status.slice(1).toLowerCase().replace('_', ' ')) : 'Applied';
    return {
        id: String(item.id),
        name: item.applicantName || item.user?.fullName || item.userName || 'Applicant',
        email: item.applicantEmail || item.user?.email || item.userEmail || '',
        phone: item.phone || item.user?.phoneNumber || 'N/A',
        jobTitle: item.jobTitle || item.jobPosting?.title || 'Applicant',
        displayRole: item.jobTitle || item.jobPosting?.title || 'Role',
        status: statusFormatted,
        statusClass: (item.status || 'applied').toLowerCase().replace('_', '-'),
        experience: item.experienceYears ? `${item.experienceYears} yrs` : 'N/A',
        location: item.location || item.jobPosting?.location || 'Remote',
        fullLocation: item.location || item.jobPosting?.location || 'Remote',
        addedOn: item.appliedDateFormatted || item.createdAtFormatted || 'Recently',
        avatarText: getInitials(item.applicantName || item.user?.fullName || 'A'),
        avatarBg: '#8B5CF6',
        linkedin: item.linkedin || '',
        skills: item.skills || [],
        extraSkillsCount: 0,
        activities: []
    };
}

function updateCandSelectModeUI() {
    const toggleSelectBtn = document.getElementById('btn-toggle-cand-select-mode');
    const selectTextEl = document.getElementById('btn-cand-select-text');
    const chkCols = document.querySelectorAll('.cand-chk-col');
    const chkAll = document.getElementById('cand-chk-all');
    const bulkToolbar = document.getElementById('cand-bulk-actions-toolbar');

    if (isCandSelectMode) {
        chkCols.forEach(col => col.style.display = 'table-cell');
        if (toggleSelectBtn) {
            toggleSelectBtn.style.background = '#EFF6FF';
            toggleSelectBtn.style.borderColor = '#2563EB';
            toggleSelectBtn.style.color = '#2563EB';
        }
        if (selectTextEl) selectTextEl.textContent = 'Cancel Selection';
    } else {
        chkCols.forEach(col => col.style.display = 'none');
        if (toggleSelectBtn) {
            toggleSelectBtn.style.background = '#FFFFFF';
            toggleSelectBtn.style.borderColor = '#CBD5E1';
            toggleSelectBtn.style.color = '#475569';
        }
        if (selectTextEl) selectTextEl.textContent = 'Select Candidates';

        // Reset checkboxes and hide toolbar when canceling
        if (chkAll) {
            chkAll.checked = false;
            chkAll.indeterminate = false;
        }
        document.querySelectorAll('#cand-table-body .cand-table-chk').forEach(cb => cb.checked = false);
        if (bulkToolbar) bulkToolbar.style.display = 'none';
    }
    updateCandidateSelectedCount();
}

function setupCandidatesSectionHandlers() {
    renderCandidatesTable();
    setupCandidateTabListeners();
    setupCandidateFilterListeners();
    setupCandidateDrawerActions();
    setupCandidateDropdownActions();
}

function renderCandidatesTable() {
    const tbody = document.getElementById('cand-table-body');
    if (!tbody) return;

    const searchVal = (document.getElementById('cand-search-input')?.value || '').toLowerCase().trim();
    const jobFilter = document.getElementById('cand-filter-job')?.value || 'ALL';
    const statusFilter = document.getElementById('cand-filter-status')?.value || 'ALL';
    const locFilter = document.getElementById('cand-filter-location')?.value || 'ALL';

    const filtered = candidatesDataList.filter(c => {
        // Stage Tab Filter
        if (currentCandidateStageFilter !== 'ALL') {
            if (currentCandidateStageFilter === 'In Pipeline') {
                if (['New', 'Rejected', 'Hired'].includes(c.status)) return false;
            } else if (currentCandidateStageFilter === 'Talent Pool') {
                if (c.status !== 'Shortlisted' && c.status !== 'In Review') return false;
            } else if (c.status.toLowerCase() !== currentCandidateStageFilter.toLowerCase()) {
                return false;
            }
        }

        // Job Filter
        if (jobFilter !== 'ALL' && c.jobTitle !== jobFilter) return false;

        // Status Filter
        if (statusFilter !== 'ALL' && c.status !== statusFilter) return false;

        // Location Filter
        if (locFilter !== 'ALL' && !c.location.includes(locFilter.replace(', IN', '').replace(', MH', ''))) return false;

        // Search Query Filter
        if (searchVal) {
            const text = `${c.name} ${c.email} ${c.jobTitle} ${c.location} ${c.skills.join(' ')}`.toLowerCase();
            if (!text.includes(searchVal)) return false;
        }

        return true;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 32px; color: #64748B;">No candidates found matching your criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(c => `
        <tr data-cand-id="${c.id}" class="${c.id === selectedCandidateId ? 'selected' : ''}">
            <td class="cand-chk-col" style="display: ${isCandSelectMode ? 'table-cell' : 'none'};" onclick="event.stopPropagation()"><input type="checkbox" class="cand-table-chk" data-cand-id="${c.id}"></td>
            <td>
                <div class="cand-user-cell" style="cursor: pointer;" onclick="selectCandidateRow('${c.id}')" title="View Candidate Details">
                    <div class="cand-avatar" style="background-color: ${c.avatarBg};">${c.avatarText}</div>
                    <div>
                        <div class="cand-user-name">${escapeHtml(c.name)}</div>
                        <div class="cand-user-email">${escapeHtml(c.email)}</div>
                    </div>
                </div>
            </td>
            <td>${escapeHtml(c.jobTitle)}</td>
            <td><span class="cand-status-pill ${c.statusClass}">${escapeHtml(c.status)}</span></td>
            <td>${escapeHtml(c.experience)}</td>
            <td>
                <div class="cand-loc-cell">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                    <span>${escapeHtml(c.location)}</span>
                </div>
            </td>
            <td>${escapeHtml(c.addedOn)}</td>
            <td style="text-align: right;" onclick="event.stopPropagation()">
                <div class="cand-actions-cell">
                    <button type="button" class="cand-btn-view-text" onclick="selectCandidateRow('${c.id}')">View</button>
                    <button type="button" class="cand-btn-more-dots" onclick="openCandidateDropdown(event, '${c.id}')" title="More Options">More ▾</button>
                </div>
            </td>
        </tr>
    `).join('');

    // Update Pagination Text
    const pagCountEl = document.getElementById('cand-pagination-count');
    if (pagCountEl) {
        pagCountEl.textContent = `Showing 1 to ${filtered.length} of ${candidatesDataList.length} candidate(s)`;
    }

    updateCandidateSelectedCount();
}

function updateCandidateSelectedCount() {
    const tbody = document.getElementById('cand-table-body');
    if (!tbody) return;

    const rowChks = tbody.querySelectorAll('.cand-table-chk');
    const checkedChks = tbody.querySelectorAll('.cand-table-chk:checked');
    const chkAll = document.getElementById('cand-chk-all');
    const bulkToolbar = document.getElementById('cand-bulk-actions-toolbar');
    const selectedCountEl = document.getElementById('cand-bulk-selected-count');

    const count = checkedChks.length;

    rowChks.forEach(c => {
        const tr = c.closest('tr');
        if (tr) {
            if (c.checked) {
                tr.classList.add('checked-row');
            } else {
                tr.classList.remove('checked-row');
            }
        }
    });

    if (chkAll && rowChks.length > 0) {
        chkAll.checked = (count === rowChks.length);
        chkAll.indeterminate = (count > 0 && count < rowChks.length);
    }

    if (selectedCountEl) {
        selectedCountEl.textContent = `${count} candidate${count === 1 ? '' : 's'} selected`;
    }

    if (bulkToolbar) {
        bulkToolbar.style.display = (isCandSelectMode && count > 0) ? 'flex' : 'none';
    }
}

function selectCandidateRow(candId) {
    selectedCandidateId = candId;
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;

    // Highlight selected row in table
    const rows = document.querySelectorAll('#cand-table-body tr[data-cand-id]');
    rows.forEach(r => {
        if (r.getAttribute('data-cand-id') === candId) {
            r.classList.add('selected');
        } else {
            r.classList.remove('selected');
        }
    });

    // Update Right Side Detail Pop-up Modal
    const drawer = document.getElementById('cand-detail-drawer');
    if (drawer) {
        drawer.style.display = 'flex';
        const dialog = drawer.querySelector('.cand-modal-dialog');
        if (dialog) {
            dialog.style.animation = 'none';
            void dialog.offsetWidth; // trigger reflow
            dialog.style.animation = '';
        }
    }

    const avatarEl = document.getElementById('cand-drawer-avatar');
    if (avatarEl) {
        avatarEl.textContent = cand.avatarText;
        avatarEl.style.backgroundColor = cand.avatarBg;
    }

    const nameEl = document.getElementById('cand-drawer-name');
    if (nameEl) nameEl.textContent = cand.name;

    const statusPill = document.getElementById('cand-drawer-status-pill');
    if (statusPill) {
        statusPill.textContent = cand.status;
        statusPill.className = `cand-status-pill ${cand.statusClass}`;
    }

    const roleEl = document.getElementById('cand-drawer-job-title');
    if (roleEl) roleEl.textContent = cand.displayRole || cand.jobTitle;

    const emailEl = document.getElementById('cand-drawer-email');
    if (emailEl) emailEl.textContent = cand.email;
    const emailLink = document.getElementById('cand-drawer-email-link');
    if (emailLink) emailLink.href = `mailto:${cand.email}`;

    const phoneEl = document.getElementById('cand-drawer-phone');
    if (phoneEl) phoneEl.textContent = cand.phone;
    const phoneLink = document.getElementById('cand-drawer-phone-link');
    if (phoneLink) phoneLink.href = `tel:${cand.phone.replace(/\s+/g, '')}`;

    const locEl = document.getElementById('cand-drawer-location');
    if (locEl) locEl.textContent = cand.fullLocation || cand.location;

    const linkEl = document.getElementById('cand-drawer-linkedin');
    if (linkEl) linkEl.textContent = cand.linkedin;

    // Update Skills
    const skillsContainer = document.getElementById('cand-drawer-skills-container');
    if (skillsContainer && cand.skills) {
        let skillsHtml = cand.skills.map(s => `<span class="cand-skill-pill">${escapeHtml(s)}</span>`).join('');
        if (cand.extraSkillsCount) {
            skillsHtml += `<span class="cand-skill-pill more">+${cand.extraSkillsCount} more</span>`;
        }
        skillsContainer.innerHTML = skillsHtml;
    }

    // Update Timeline Activities
    const timelineContainer = document.getElementById('cand-drawer-timeline-container');
    if (timelineContainer && cand.activities) {
        timelineContainer.innerHTML = cand.activities.map(a => `
            <div class="cand-activity-item">
                <div class="cand-activity-icon">${a.icon}</div>
                <div>
                    <div class="cand-activity-text">${escapeHtml(a.text)}</div>
                    <div class="cand-activity-time">${escapeHtml(a.time)}</div>
                </div>
            </div>
        `).join('');
    }
}

function setupCandidateTabListeners() {
    const tabs = document.querySelectorAll('#cand-stage-tabs .cand-tab-btn');
    tabs.forEach(t => {
        t.addEventListener('click', () => {
            tabs.forEach(btn => btn.classList.remove('active'));
            t.classList.add('active');
            currentCandidateStageFilter = t.getAttribute('data-stage') || 'ALL';
            renderCandidatesTable();
        });
    });
}

function setupCandidateFilterListeners() {
    const searchInput = document.getElementById('cand-search-input');
    const jobSelect = document.getElementById('cand-filter-job');
    const statusSelect = document.getElementById('cand-filter-status');
    const locSelect = document.getElementById('cand-filter-location');

    if (searchInput) searchInput.addEventListener('input', renderCandidatesTable);
    if (jobSelect) jobSelect.addEventListener('change', renderCandidatesTable);
    if (statusSelect) statusSelect.addEventListener('change', renderCandidatesTable);
    if (locSelect) locSelect.addEventListener('change', renderCandidatesTable);

    // Toggle Selection Mode Button
    const toggleSelectBtn = document.getElementById('btn-toggle-cand-select-mode');
    if (toggleSelectBtn) {
        toggleSelectBtn.addEventListener('click', () => {
            isCandSelectMode = !isCandSelectMode;
            updateCandSelectModeUI();
        });
    }

    // Select All Checkbox
    const chkAll = document.getElementById('cand-chk-all');
    if (chkAll) {
        chkAll.addEventListener('change', () => {
            const rowChks = document.querySelectorAll('#cand-table-body .cand-table-chk');
            rowChks.forEach(c => c.checked = chkAll.checked);
            updateCandidateSelectedCount();
        });
    }

    const candTbody = document.getElementById('cand-table-body');
    if (candTbody) {
        candTbody.addEventListener('click', (e) => {
            const viewBtn = e.target.closest('.cand-btn-view-text');
            if (viewBtn) {
                e.stopPropagation();
                e.preventDefault();
                const tr = viewBtn.closest('tr[data-cand-id]');
                if (tr) {
                    const cid = tr.getAttribute('data-cand-id');
                    selectCandidateRow(cid);
                }
                return;
            }

            const moreBtn = e.target.closest('.cand-btn-more-dots');
            if (moreBtn) {
                e.stopPropagation();
                e.preventDefault();
                const tr = moreBtn.closest('tr[data-cand-id]');
                if (tr) {
                    const cid = tr.getAttribute('data-cand-id');
                    openCandidateDropdown(e, cid);
                }
                return;
            }
        });

        candTbody.addEventListener('change', (e) => {
            if (e.target.classList.contains('cand-table-chk')) {
                updateCandidateSelectedCount();
            }
        });
    }

    // Candidate Bulk Action Toolbar Buttons
    const btnBulkContact = document.getElementById('btn-cand-bulk-contact');
    if (btnBulkContact) {
        btnBulkContact.addEventListener('click', () => {
            const checked = document.querySelectorAll('#cand-table-body .cand-table-chk:checked');
            if (checked.length === 0) return;
            if (typeof showToast === 'function') {
                showToast(`Opening bulk email modal for ${checked.length} selected candidate(s)...`, 'info');
            }
        });
    }

    const btnBulkShortlist = document.getElementById('btn-cand-bulk-shortlist');
    if (btnBulkShortlist) {
        btnBulkShortlist.addEventListener('click', () => {
            const checked = document.querySelectorAll('#cand-table-body .cand-table-chk:checked');
            if (checked.length === 0) return;
            checked.forEach(chk => {
                const candId = chk.getAttribute('data-cand-id');
                const cand = candidatesDataList.find(c => c.id === candId);
                if (cand) {
                    cand.status = 'Shortlisted';
                    cand.statusClass = 'green';
                }
            });
            renderCandidatesTable();
            if (typeof showToast === 'function') {
                showToast(`${checked.length} candidate(s) moved to Shortlisted!`, 'success');
            }
        });
    }

    const btnBulkReject = document.getElementById('btn-cand-bulk-reject');
    if (btnBulkReject) {
        btnBulkReject.addEventListener('click', () => {
            const checked = document.querySelectorAll('#cand-table-body .cand-table-chk:checked');
            if (checked.length === 0) return;
            checked.forEach(chk => {
                const candId = chk.getAttribute('data-cand-id');
                const cand = candidatesDataList.find(c => c.id === candId);
                if (cand) {
                    cand.status = 'Rejected';
                    cand.statusClass = 'red';
                }
            });
            renderCandidatesTable();
            if (typeof showToast === 'function') {
                showToast(`${checked.length} candidate(s) status updated to Rejected.`, 'info');
            }
        });
    }

    const btnBulkExport = document.getElementById('btn-cand-bulk-export');
    if (btnBulkExport) {
        btnBulkExport.addEventListener('click', () => {
            const checked = document.querySelectorAll('#cand-table-body .cand-table-chk:checked');
            if (checked.length === 0) return;
            if (typeof showToast === 'function') {
                showToast(`Exporting data for ${checked.length} selected candidate(s)...`, 'success');
            }
        });
    }

    const btnBulkDeselect = document.getElementById('btn-cand-bulk-deselect');
    if (btnBulkDeselect) {
        btnBulkDeselect.addEventListener('click', () => {
            const chkAll = document.getElementById('cand-chk-all');
            if (chkAll) {
                chkAll.checked = false;
                chkAll.indeterminate = false;
            }
            document.querySelectorAll('#cand-table-body .cand-table-chk').forEach(c => c.checked = false);
            updateCandidateSelectedCount();
        });
    }

    // Buttons: Import, Manage Tags, Add Candidate
    const btnImport = document.getElementById('btn-cand-import');
    if (btnImport) {
        btnImport.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Import Candidates feature opened. Select a CSV/Excel file.', 'info');
        });
    }

    const btnTags = document.getElementById('btn-cand-manage-tags');
    if (btnTags) {
        btnTags.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Manage Candidate Tags modal opened.', 'info');
        });
    }

    // More Filters Pop-up Hover Card Toggle
    const btnMoreFilters = document.getElementById('btn-cand-more-filters');
    const filterPopover = document.getElementById('cand-more-filters-popover');
    const btnClosePopover = document.getElementById('btn-close-filter-popover');
    const btnResetPopover = document.getElementById('btn-cand-popover-reset');
    const btnApplyPopover = document.getElementById('btn-cand-popover-apply');

    if (btnMoreFilters && filterPopover) {
        btnMoreFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVisible = filterPopover.style.display === 'block';
            filterPopover.style.display = isVisible ? 'none' : 'block';
        });

        filterPopover.addEventListener('click', (e) => {
            e.stopPropagation();
        });

        document.addEventListener('click', () => {
            if (filterPopover.style.display === 'block') {
                filterPopover.style.display = 'none';
            }
        });
    }

    if (btnClosePopover && filterPopover) {
        btnClosePopover.addEventListener('click', () => {
            filterPopover.style.display = 'none';
        });
    }

    if (btnResetPopover) {
        btnResetPopover.addEventListener('click', () => {
            const minExp = document.getElementById('cand-pop-min-exp');
            if (minExp) minExp.value = 'ALL';
            const notice = document.getElementById('cand-pop-notice');
            if (notice) notice.value = 'ALL';
            renderCandidatesTable();
            if (typeof showToast === 'function') showToast('Filters reset to default', 'info');
        });
    }

    if (btnApplyPopover && filterPopover) {
        btnApplyPopover.addEventListener('click', () => {
            filterPopover.style.display = 'none';
            renderCandidatesTable();
            if (typeof showToast === 'function') showToast('Applied candidate filters successfully!', 'success');
        });
    }
}

function setupCandidateDrawerActions() {
    const drawer = document.getElementById('cand-detail-drawer');
    if (drawer) {
        drawer.addEventListener('click', (e) => {
            if (e.target === drawer) {
                drawer.style.display = 'none';
                const rows = document.querySelectorAll('#cand-table-body tr[data-cand-id]');
                rows.forEach(r => r.classList.remove('selected'));
            }
        });
    }

    const btnClose = document.getElementById('btn-close-cand-drawer');
    if (btnClose) {
        btnClose.addEventListener('click', () => {
            if (drawer) drawer.style.display = 'none';
            const rows = document.querySelectorAll('#cand-table-body tr[data-cand-id]');
            rows.forEach(r => r.classList.remove('selected'));
        });
    }

    const btnFullProfile = document.getElementById('btn-cand-view-full-profile');
    if (btnFullProfile) {
        btnFullProfile.addEventListener('click', () => {
            const cand = candidatesDataList.find(c => c.id === selectedCandidateId);
            if (typeof showToast === 'function') {
                showToast(`Viewing full profile for ${cand ? cand.name : 'candidate'}`, 'info');
            }
        });
    }

    const btnEditSkills = document.getElementById('btn-cand-edit-skills');
    if (btnEditSkills) {
        btnEditSkills.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Key Skills editor enabled.', 'info');
        });
    }

    const btnTimeline = document.getElementById('btn-cand-view-timeline');
    if (btnTimeline) {
        btnTimeline.addEventListener('click', () => {
            if (typeof showToast === 'function') showToast('Complete activity timeline loaded.', 'info');
        });
    }
}

let activeDropdownCandId = null;
let activeDeleteCandId = null;

function openCandidateDropdown(event, candId) {
    if (event) {
        if (typeof event.stopPropagation === 'function') event.stopPropagation();
        if (typeof event.preventDefault === 'function') event.preventDefault();
    }
    activeDropdownCandId = candId;

    const dropdown = document.getElementById('cand-action-dropdown-menu');
    if (!dropdown) return;

    let btn = null;
    if (event) {
        if (event.target) {
            btn = event.target.closest('.cand-btn-more-dots') || event.target.closest('button');
        }
        if (!btn && event.currentTarget && event.currentTarget !== document.body && event.currentTarget !== document.getElementById('cand-table-body')) {
            btn = event.currentTarget;
        }
    }

    if (!btn && candId) {
        const row = document.querySelector(`#cand-table-body tr[data-cand-id="${candId}"]`);
        if (row) btn = row.querySelector('.cand-btn-more-dots');
    }

    if (dropdown.style.display === 'block' && dropdown.getAttribute('data-active-cand-id') === candId) {
        dropdown.style.display = 'none';
        dropdown.removeAttribute('data-active-cand-id');
        return;
    }

    dropdown.setAttribute('data-active-cand-id', candId);
    dropdown.style.position = 'fixed';
    dropdown.style.display = 'block';

    if (btn) {
        const rect = btn.getBoundingClientRect();
        const dropdownWidth = dropdown.offsetWidth || 190;
        const dropdownHeight = dropdown.offsetHeight || 220;
        const viewportWidth = window.innerWidth;
        const viewportHeight = window.innerHeight;

        // Vertical positioning: default below button, flip above if near bottom of screen
        let topPos = rect.bottom + 4;
        if (topPos + dropdownHeight > viewportHeight - 10 && rect.top - dropdownHeight > 10) {
            topPos = rect.top - dropdownHeight - 4;
        }

        // Horizontal positioning: align right edge with button right, clamp to viewport
        let leftPos = rect.right - dropdownWidth;
        if (leftPos < 10) leftPos = 10;
        if (leftPos + dropdownWidth > viewportWidth - 10) {
            leftPos = viewportWidth - dropdownWidth - 10;
        }

        dropdown.style.top = `${topPos}px`;
        dropdown.style.left = `${leftPos}px`;
    }

    const closeDropdown = (e) => {
        if (!dropdown.contains(e.target) && (btn ? !btn.contains(e.target) : true)) {
            dropdown.style.display = 'none';
            dropdown.removeAttribute('data-active-cand-id');
            document.removeEventListener('click', closeDropdown);
            window.removeEventListener('scroll', closeDropdown, true);
        }
    };

    setTimeout(() => {
        document.addEventListener('click', closeDropdown);
        window.addEventListener('scroll', closeDropdown, true);
    }, 10);
}

// Bind functions to window global scope for module access
window.selectCandidateRow = selectCandidateRow;
window.openCandidateDropdown = openCandidateDropdown;
window.shortlistCandidateRow = shortlistCandidateRow;
window.rejectCandidateRow = rejectCandidateRow;
window.downloadCandidateResume = downloadCandidateResume;
window.openCandidateContactModal = openCandidateContactModal;
window.openCandidateScheduleModal = openCandidateScheduleModal;
window.openCandidateDeleteModal = openCandidateDeleteModal;

function setupCandidateDropdownActions() {
    const dropdown = document.getElementById('cand-action-dropdown-menu');
    
    // View Details
    document.getElementById('btn-cand-act-view')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) selectCandidateRow(activeDropdownCandId);
    });

    // Contact
    document.getElementById('btn-cand-act-contact')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) openCandidateContactModal(activeDropdownCandId);
    });

    // Shortlist
    document.getElementById('btn-cand-act-shortlist')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) shortlistCandidateRow(activeDropdownCandId);
    });

    // Schedule Interview
    document.getElementById('btn-cand-act-schedule')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) openCandidateScheduleModal(activeDropdownCandId);
    });

    // Download Resume
    document.getElementById('btn-cand-act-download')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) downloadCandidateResume(activeDropdownCandId);
    });

    // Reject
    document.getElementById('btn-cand-act-reject')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) rejectCandidateRow(activeDropdownCandId);
    });

    // Delete
    document.getElementById('btn-cand-act-delete')?.addEventListener('click', () => {
        if (dropdown) dropdown.style.display = 'none';
        if (activeDropdownCandId) openCandidateDeleteModal(activeDropdownCandId);
    });

    // Contact Modal Handlers
    const contactModal = document.getElementById('modal-cand-contact');
    const closeContact = () => { if (contactModal) contactModal.style.display = 'none'; };
    document.getElementById('btn-close-cand-contact')?.addEventListener('click', closeContact);
    document.getElementById('btn-cancel-cand-contact')?.addEventListener('click', closeContact);
    document.getElementById('btn-send-cand-contact')?.addEventListener('click', () => {
        closeContact();
        const cand = candidatesDataList.find(c => c.id === activeDropdownCandId);
        if (typeof showToast === 'function') {
            showToast(`Message sent successfully to ${cand ? cand.name : 'candidate'}!`, 'success');
        }
    });

    // Schedule Modal Handlers
    const scheduleModal = document.getElementById('modal-cand-schedule');
    const closeSchedule = () => { if (scheduleModal) scheduleModal.style.display = 'none'; };
    document.getElementById('btn-close-cand-schedule')?.addEventListener('click', closeSchedule);
    document.getElementById('btn-cancel-cand-schedule')?.addEventListener('click', closeSchedule);
    document.getElementById('btn-confirm-cand-schedule')?.addEventListener('click', () => {
        closeSchedule();
        const cand = candidatesDataList.find(c => c.id === activeDropdownCandId);
        const date = document.getElementById('cand-sch-date')?.value || '2026-09-15';
        const time = document.getElementById('cand-sch-time')?.value || '14:00';
        if (cand && cand.activities) {
            cand.activities.unshift({
                icon: '📅',
                text: `Interview scheduled for ${date} at ${time}`,
                time: 'Just now'
            });
        }
        if (typeof showToast === 'function') {
            showToast(`Interview scheduled for ${cand ? cand.name : 'candidate'} on ${date} at ${time}!`, 'success');
        }
    });

    // Delete Modal Handlers
    const deleteModal = document.getElementById('modal-cand-delete');
    const closeDelete = () => { if (deleteModal) deleteModal.style.display = 'none'; };
    document.getElementById('btn-cancel-cand-delete')?.addEventListener('click', closeDelete);
    document.getElementById('btn-confirm-cand-delete')?.addEventListener('click', () => {
        closeDelete();
        if (activeDeleteCandId) {
            const idx = candidatesDataList.findIndex(c => c.id === activeDeleteCandId);
            if (idx !== -1) {
                const name = candidatesDataList[idx].name;
                candidatesDataList.splice(idx, 1);
                renderCandidatesTable();
                updateCandidateStatCards();
                if (typeof showToast === 'function') {
                    showToast(`Candidate ${name} deleted successfully!`, 'info');
                }
            }
        }
    });
}

function openCandidateContactModal(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    activeDropdownCandId = candId;

    const recipientInput = document.getElementById('cand-contact-recipient');
    if (recipientInput) recipientInput.value = `${cand.name} (${cand.email})`;

    const modal = document.getElementById('modal-cand-contact');
    if (modal) modal.style.display = 'flex';
}

function openCandidateScheduleModal(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    activeDropdownCandId = candId;

    const nameInput = document.getElementById('cand-sch-name');
    if (nameInput) nameInput.value = `${cand.name} (${cand.jobTitle})`;

    const modal = document.getElementById('modal-cand-schedule');
    if (modal) modal.style.display = 'flex';
}

function openCandidateDeleteModal(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    activeDeleteCandId = candId;

    const msgEl = document.getElementById('cand-delete-msg');
    if (msgEl) msgEl.textContent = `Are you sure you want to delete ${cand.name}? This action cannot be undone.`;

    const modal = document.getElementById('modal-cand-delete');
    if (modal) modal.style.display = 'flex';
}

function shortlistCandidateRow(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    cand.status = 'Shortlisted';
    cand.statusClass = 'green';
    renderCandidatesTable();
    updateCandidateStatCards();
    if (typeof showToast === 'function') showToast(`${cand.name} marked as Shortlisted!`, 'success');
}

function rejectCandidateRow(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    cand.status = 'Rejected';
    cand.statusClass = 'red';
    renderCandidatesTable();
    updateCandidateStatCards();
    if (typeof showToast === 'function') showToast(`${cand.name} status updated to Rejected.`, 'info');
}

function downloadCandidateResume(candId) {
    const cand = candidatesDataList.find(c => c.id === candId);
    if (!cand) return;
    if (typeof showToast === 'function') showToast(`Downloading resume for ${cand.name}...`, 'success');
}

function updateCandidateStatCards() {
    const totalEl = document.getElementById('cand-stat-total');
    const activeEl = document.getElementById('cand-stat-active');
    const pipelineEl = document.getElementById('cand-stat-pipeline');
    const hiredEl = document.getElementById('cand-stat-hired');

    const total = candidatesDataList.length;
    const active = candidatesDataList.filter(c => !['Rejected', 'Hired'].includes(c.status)).length;
    const pipeline = candidatesDataList.filter(c => ['Interviewing', 'Shortlisted', 'In Review', 'Offer'].includes(c.status)).length;
    const hired = candidatesDataList.filter(c => c.status === 'Hired').length;

    if (totalEl) totalEl.textContent = total.toLocaleString();
    if (activeEl) activeEl.textContent = active.toLocaleString();
    if (pipelineEl) pipelineEl.textContent = pipeline.toLocaleString();
    if (hiredEl) hiredEl.textContent = hired.toLocaleString();

    const tabBtns = document.querySelectorAll('#cand-stage-tabs .cand-tab-btn');
    tabBtns.forEach(btn => {
        const stage = btn.getAttribute('data-stage');
        let count = 0;
        if (stage === 'ALL') count = total;
        else if (stage === 'In Pipeline') count = pipeline;
        else if (stage === 'Talent Pool') count = candidatesDataList.filter(c => c.status === 'Shortlisted' || c.status === 'In Review').length;
        else count = candidatesDataList.filter(c => (c.status || '').toLowerCase() === (stage || '').toLowerCase()).length;
        btn.textContent = `${stage === 'ALL' ? 'All Candidates' : stage} (${count})`;
    });
}

/* ==========================================================================
   COMPANY OWNER ANALYTICS SECTION LOGIC
   ========================================================================== */
let anTrendChartInstance = null;
let anSourceChartInstance = null;
let anInterviewChartInstance = null;
let cachedAnalyticsApps = [];
let cachedAnalyticsJobs = [];
let cachedAnalyticsInterviews = [];

async function loadAnalyticsSectionData(period = '30d') {
    const cId = currentCompanyId || 1;
    let apps = [];
    let jobs = [];
    let interviews = [];

    try {
        const appsRes = await companyApi.getApplications({ companyId: cId, page: 0, size: 500 });
        if (appsRes && appsRes.data) {
            apps = Array.isArray(appsRes.data) ? appsRes.data : (appsRes.data.content || []);
        }
    } catch (e) {
        console.warn('Could not fetch applications for analytics:', e);
    }

    try {
        const jobsRes = await companyApi.getCompanyJobs(cId, { page: 0, size: 500 });
        if (jobsRes && jobsRes.data) {
            jobs = Array.isArray(jobsRes.data) ? jobsRes.data : (jobsRes.data.content || []);
        }
    } catch (e) {
        console.warn('Could not fetch jobs for analytics:', e);
    }

    try {
        const intRes = await companyApi.getCompanyInterviews(cId, { page: 0, size: 500 });
        if (intRes && intRes.data) {
            interviews = Array.isArray(intRes.data) ? intRes.data : (intRes.data.content || []);
        }
    } catch (e) {
        console.warn('Could not fetch interviews for analytics:', e);
    }

    cachedAnalyticsApps = apps;
    cachedAnalyticsJobs = jobs;
    cachedAnalyticsInterviews = interviews;

    // 1. Top KPI Summary Cards
    const totalApps = apps.length;
    const shortlistedCount = apps.filter(a => ['SHORTLISTED', 'SCREENING', 'REVIEWING'].includes((a.status || '').toUpperCase())).length;
    const interviewsCount = interviews.length > 0 ? interviews.length : apps.filter(a => ['INTERVIEWING', 'INTERVIEW_SCHEDULED', 'TECHNICAL_ROUND', 'HR_ROUND'].includes((a.status || '').toUpperCase())).length;
    const hiredCount = apps.filter(a => ['HIRED', 'OFFER', 'ACCEPTED'].includes((a.status || '').toUpperCase())).length;

    const totalAppsEl = document.getElementById('an-stat-total-apps');
    const shortlistedEl = document.getElementById('an-stat-shortlisted');
    const interviewsEl = document.getElementById('an-stat-interviews');
    const hiredEl = document.getElementById('an-stat-hired');

    if (totalAppsEl) totalAppsEl.textContent = totalApps;
    if (shortlistedEl) shortlistedEl.textContent = shortlistedCount;
    if (interviewsEl) interviewsEl.textContent = interviewsCount;
    if (hiredEl) hiredEl.textContent = hiredCount;

    // 2. Trend Line Chart
    initAnalyticsTrendChart(period);

    // 3. Applications by Source
    initAnalyticsSourceChart();

    // 4. Applications by Department
    renderAnalyticsDepartmentList(apps, jobs);

    // 5. Hiring Funnel
    renderAnalyticsHiringFunnel(apps);

    // 6. Time to Hire
    renderAnalyticsTimeToHire(apps);

    // 7. Interview Performance Bar Chart
    initAnalyticsInterviewChart();

    // 8. Top Performing Jobs Table
    renderAnalyticsTopJobs(apps, jobs);

    // 9. Top Interviewers Table
    renderAnalyticsTopInterviewers(interviews);

    setupAnalyticsEventListeners();
}

function generateDateLabelsForPeriod(period = '30d') {
    const days = period === '7d' ? 7 : (period === '90d' ? 90 : 30);
    const labels = [];
    const step = days > 30 ? 15 : (days > 7 ? 5 : 1);
    const now = new Date();
    for (let i = days - 1; i >= 0; i -= step) {
        const d = new Date(now.getTime() - i * 24 * 60 * 60 * 1000);
        labels.push(d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' }));
    }
    return labels;
}

function initAnalyticsTrendChart(period = '30d') {
    const ctx = document.getElementById('anLineChartTrend');
    if (!ctx) return;

    if (anTrendChartInstance) {
        anTrendChartInstance.destroy();
    }

    let labels = generateDateLabelsForPeriod(period);
    const apps = cachedAnalyticsApps || [];
    const interviews = cachedAnalyticsInterviews || [];

    const days = period === '7d' ? 7 : (period === '90d' ? 90 : 30);
    const step = days > 30 ? 15 : (days > 7 ? 5 : 1);

    let appsData = [];
    let shortData = [];
    let intData = [];
    let hiredData = [];

    const now = new Date();

    for (let i = days - 1; i >= 0; i -= step) {
        const targetDate = new Date(now.getTime() - i * 24 * 60 * 60 * 1000);
        targetDate.setHours(23, 59, 59, 999);

        const appsCutoff = apps.filter(a => {
            const d = new Date(a.appliedDate || a.createdAt || Date.now());
            return d <= targetDate;
        });

        appsData.push(appsCutoff.length);
        shortData.push(appsCutoff.filter(a => ['SHORTLISTED', 'SCREENING', 'INTERVIEWING', 'OFFER', 'HIRED'].includes((a.status || '').toUpperCase())).length);
        intData.push(interviews.filter(inv => {
            const d = new Date(inv.scheduledAt || inv.createdAt || Date.now());
            return d <= targetDate;
        }).length || appsCutoff.filter(a => ['INTERVIEWING', 'OFFER', 'HIRED'].includes((a.status || '').toUpperCase())).length);
        hiredData.push(appsCutoff.filter(a => ['HIRED', 'OFFER'].includes((a.status || '').toUpperCase())).length);
    }

    const chartContext = ctx.getContext('2d');
    const gradBlue = chartContext.createLinearGradient(0, 0, 0, 200);
    gradBlue.addColorStop(0, 'rgba(59, 130, 246, 0.25)');
    gradBlue.addColorStop(1, 'rgba(59, 130, 246, 0.0)');

    const gradGreen = chartContext.createLinearGradient(0, 0, 0, 200);
    gradGreen.addColorStop(0, 'rgba(16, 185, 129, 0.2)');
    gradGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

    const gradPurple = chartContext.createLinearGradient(0, 0, 0, 200);
    gradPurple.addColorStop(0, 'rgba(139, 92, 246, 0.18)');
    gradPurple.addColorStop(1, 'rgba(139, 92, 246, 0.0)');

    const gradYellow = chartContext.createLinearGradient(0, 0, 0, 200);
    gradYellow.addColorStop(0, 'rgba(245, 158, 11, 0.18)');
    gradYellow.addColorStop(1, 'rgba(245, 158, 11, 0.0)');

    const maxVal = Math.max(...appsData, 10);

    anTrendChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: labels,
            datasets: [
                {
                    label: 'Applications',
                    data: appsData,
                    borderColor: '#3B82F6',
                    backgroundColor: gradBlue,
                    borderWidth: 2.5,
                    tension: 0.4,
                    fill: true,
                    pointBackgroundColor: '#3B82F6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Shortlisted',
                    data: shortData,
                    borderColor: '#10B981',
                    backgroundColor: gradGreen,
                    borderWidth: 2.5,
                    tension: 0.4,
                    fill: true,
                    pointBackgroundColor: '#10B981',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Interviews',
                    data: intData,
                    borderColor: '#8B5CF6',
                    backgroundColor: gradPurple,
                    borderWidth: 2.5,
                    tension: 0.4,
                    fill: true,
                    pointBackgroundColor: '#8B5CF6',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                },
                {
                    label: 'Hired',
                    data: hiredData,
                    borderColor: '#F59E0B',
                    backgroundColor: gradYellow,
                    borderWidth: 2.5,
                    tension: 0.4,
                    fill: true,
                    pointBackgroundColor: '#F59E0B',
                    pointBorderColor: '#FFFFFF',
                    pointBorderWidth: 2,
                    pointRadius: 4,
                    pointHoverRadius: 6
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    mode: 'index',
                    intersect: false,
                    backgroundColor: '#0F172A',
                    titleColor: '#FFFFFF',
                    bodyColor: '#94A3B8',
                    padding: 10,
                    cornerRadius: 8
                }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#94A3B8', font: { size: 11 } }
                },
                y: {
                    min: 0,
                    max: maxVal,
                    ticks: { color: '#94A3B8', font: { size: 11 } },
                    grid: { color: '#F1F5F9' }
                }
            }
        }
    });
}

function initAnalyticsSourceChart() {
    const ctx = document.getElementById('anDonutChartSource');
    if (!ctx) return;

    if (anSourceChartInstance) {
        anSourceChartInstance.destroy();
    }

    const apps = cachedAnalyticsApps || [];
    const sourceMap = {};
    apps.forEach(a => {
        const src = a.source || a.applicationSource || 'LinkedIn';
        sourceMap[src] = (sourceMap[src] || 0) + 1;
    });

    let sourceLabels = Object.keys(sourceMap);
    let sourceData = Object.values(sourceMap);

    if (sourceLabels.length === 0) {
        sourceLabels = ['LinkedIn', 'Direct / Portal', 'Referral', 'Other'];
        sourceData = [0, 0, 0, 0];
    }

    const colors = ['#3B82F6', '#8B5CF6', '#10B981', '#F97316', '#94A3B8', '#EC4899'];
    const totalCount = sourceData.reduce((a, b) => a + b, 0);

    const totalValEl = document.getElementById('an-donut-total-val');
    if (totalValEl) totalValEl.textContent = totalCount;

    const sourceLegendEl = document.getElementById('an-source-legend-list');
    if (sourceLegendEl) {
        if (totalCount === 0) {
            sourceLegendEl.innerHTML = '<li style="padding: 12px; color: #64748B; font-size: 0.8125rem;">No source data available</li>';
        } else {
            sourceLegendEl.innerHTML = sourceLabels.map((lbl, idx) => {
                const count = sourceData[idx];
                const pct = totalCount > 0 ? Math.round((count / totalCount) * 100) : 0;
                const clr = colors[idx % colors.length];
                return `
                    <li style="display:flex; align-items:center; justify-content:space-between; margin-bottom:8px; font-size:0.8125rem;">
                        <div style="display:flex; align-items:center; gap:8px;">
                            <span style="width:10px; height:10px; border-radius:50%; background-color:${clr}; display:inline-block;"></span>
                            <span style="color:#334155; font-weight:500;">${lbl}</span>
                        </div>
                        <div style="display:flex; align-items:center; gap:12px;">
                            <span style="color:#0F172A; font-weight:600;">${count}</span>
                            <span style="color:#64748B; min-width:36px; text-align:right;">${pct}%</span>
                        </div>
                    </li>
                `;
            }).join('');
        }
    }

    anSourceChartInstance = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: sourceLabels,
            datasets: [{
                data: sourceData,
                backgroundColor: colors.slice(0, sourceLabels.length),
                borderWidth: 0,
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
                    padding: 10,
                    cornerRadius: 8,
                    callbacks: {
                        label: function(context) {
                            const val = context.raw;
                            const pct = totalCount > 0 ? Math.round((val / totalCount) * 100) : 0;
                            return ` ${context.label}: ${val} (${pct}%)`;
                        }
                    }
                }
            }
        }
    });
}

function renderAnalyticsDepartmentList(apps, jobs) {
    const deptListEl = document.getElementById('an-dept-list');
    if (!deptListEl) return;

    const deptMap = {};
    const totalApps = apps.length;

    apps.forEach(a => {
        const dept = a.department || (jobs.find(j => j.id === a.jobPostingId || j.title === a.jobTitle)?.department) || 'Engineering';
        deptMap[dept] = (deptMap[dept] || 0) + 1;
    });

    const entries = Object.entries(deptMap).map(([name, count]) => ({
        name,
        count,
        pct: totalApps > 0 ? Math.round((count / totalApps) * 100) : 0
    })).sort((a, b) => b.count - a.count);

    if (entries.length === 0) {
        deptListEl.innerHTML = '<div style="padding: 24px; text-align: center; color: #64748B; font-size: 0.84375rem;">No department data available</div>';
    } else {
        const colors = ['#3B82F6', '#10B981', '#8B5CF6', '#F59E0B', '#38BDF8'];
        deptListEl.innerHTML = entries.map((d, idx) => `
            <div class="an-dept-item" style="margin-bottom: 14px;">
                <div class="an-dept-info" style="display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 0.8125rem;">
                    <span style="font-weight: 600; color: #1E293B;">${d.name}</span>
                    <span style="color: #64748B; font-weight: 500;">${d.count} apps (${d.pct}%)</span>
                </div>
                <div style="width: 100%; height: 8px; background: #F1F5F9; border-radius: 4px; overflow: hidden;">
                    <div style="width: ${d.pct}%; height: 100%; background: ${colors[idx % colors.length]}; border-radius: 4px;"></div>
                </div>
            </div>
        `).join('');
    }
}

function renderAnalyticsHiringFunnel(apps) {
    const funnelListEl = document.getElementById('an-funnel-list');
    const funnelGraphicEl = document.getElementById('an-funnel-graphic');
    if (!funnelListEl || !funnelGraphicEl) return;

    const totalApps = apps.length;
    const applied = totalApps;
    const screened = apps.filter(a => ['SCREENING', 'SHORTLISTED', 'INTERVIEWING', 'OFFER', 'HIRED'].includes((a.status || '').toUpperCase())).length;
    const interviewing = apps.filter(a => ['INTERVIEWING', 'OFFER', 'HIRED'].includes((a.status || '').toUpperCase())).length;
    const offered = apps.filter(a => ['OFFER', 'HIRED'].includes((a.status || '').toUpperCase())).length;
    const hired = apps.filter(a => ['HIRED'].includes((a.status || '').toUpperCase())).length;

    const stages = [
        { name: 'Applied', count: applied, pct: totalApps > 0 ? 100 : 0 },
        { name: 'Screened / Shortlisted', count: screened, pct: totalApps > 0 ? Math.round((screened / totalApps) * 100) : 0 },
        { name: 'Interviewing', count: interviewing, pct: totalApps > 0 ? Math.round((interviewing / totalApps) * 100) : 0 },
        { name: 'Offer Extended', count: offered, pct: totalApps > 0 ? Math.round((offered / totalApps) * 100) : 0 },
        { name: 'Hired', count: hired, pct: totalApps > 0 ? Math.round((hired / totalApps) * 100) : 0 }
    ];

    funnelListEl.innerHTML = stages.map(s => `
        <div style="display:flex; justify-content:space-between; align-items:center; padding: 8px 0; border-bottom: 1px solid #F1F5F9; font-size: 0.8125rem;">
            <span style="color: #334155; font-weight: 500;">${s.name}</span>
            <div>
                <strong style="color: #0F172A; margin-right: 8px;">${s.count}</strong>
                <span style="color: #64748B;">(${s.pct}%)</span>
            </div>
        </div>
    `).join('');

    const colors = ['#3B82F6', '#8B5CF6', '#10B981', '#F59E0B', '#059669'];
    funnelGraphicEl.innerHTML = stages.map((s, idx) => `
        <div style="margin-bottom: 8px;">
            <div style="display:flex; justify-content:space-between; font-size:0.75rem; color:#64748B; margin-bottom:4px;">
                <span>${s.name}</span>
                <span>${s.pct}%</span>
            </div>
            <div style="height: 10px; background:#F1F5F9; border-radius:5px; overflow:hidden;">
                <div style="width:${Math.max(s.pct, totalApps > 0 ? 4 : 0)}%; height:100%; background:${colors[idx]}; border-radius:5px;"></div>
            </div>
        </div>
    `).join('');
}

function renderAnalyticsTimeToHire(apps) {
    let avgDays = 0;
    const hiredApps = apps.filter(a => ['HIRED', 'OFFER', 'ACCEPTED'].includes((a.status || '').toUpperCase()));

    if (hiredApps.length > 0) {
        let totalDays = 0;
        hiredApps.forEach(a => {
            const start = new Date(a.createdAt || a.appliedDate || Date.now());
            const end = new Date(a.updatedAt || Date.now());
            const diff = Math.max(1, Math.round((end - start) / (1000 * 60 * 60 * 24)));
            totalDays += diff;
        });
        avgDays = Math.round(totalDays / hiredApps.length);
    }

    const timeNumEl = document.getElementById('an-time-num');
    if (timeNumEl) timeNumEl.textContent = avgDays;

    const timeBadgeEl = document.getElementById('an-time-badge');
    if (timeBadgeEl) timeBadgeEl.textContent = 'Live DB Data';

    const stageListEl = document.getElementById('an-stage-list');
    if (stageListEl) {
        const stagesData = [
            { name: 'Application Review', days: avgDays > 0 ? Math.max(1, Math.round(avgDays * 0.25)) : 0 },
            { name: 'Technical & HR Interviews', days: avgDays > 0 ? Math.max(1, Math.round(avgDays * 0.50)) : 0 },
            { name: 'Offer & Onboarding', days: avgDays > 0 ? Math.max(1, Math.round(avgDays * 0.25)) : 0 }
        ];
        stageListEl.innerHTML = stagesData.map(st => `
            <div style="display:flex; justify-content:space-between; align-items:center; padding:10px 0; border-bottom:1px solid #F1F5F9; font-size:0.8125rem;">
                <span style="color:#475569; font-weight:500;">${st.name}</span>
                <span style="font-weight:600; color:#0F172A;">${st.days} days</span>
            </div>
        `).join('');
    }
}

function initAnalyticsInterviewChart() {
    const ctx = document.getElementById('anBarChartInterview');
    if (!ctx) return;

    if (anInterviewChartInstance) {
        anInterviewChartInstance.destroy();
    }

    const interviews = cachedAnalyticsInterviews || [];
    const statusMap = {
        'SCHEDULED': 0,
        'COMPLETED': 0,
        'RESCHEDULED': 0,
        'CANCELLED': 0,
        'NO_SHOW': 0
    };

    interviews.forEach(inv => {
        const st = (inv.status || 'SCHEDULED').toUpperCase();
        if (statusMap[st] !== undefined) {
            statusMap[st]++;
        } else {
            statusMap['SCHEDULED']++;
        }
    });

    let intLabels = ['Scheduled', 'Completed', 'Rescheduled', 'Cancelled', 'No Show'];
    let intCounts = [
        statusMap['SCHEDULED'],
        statusMap['COMPLETED'],
        statusMap['RESCHEDULED'],
        statusMap['CANCELLED'],
        statusMap['NO_SHOW']
    ];

    const maxVal = Math.max(...intCounts, 10);

    anInterviewChartInstance = new Chart(ctx, {
        type: 'bar',
        data: {
            labels: intLabels,
            datasets: [{
                label: 'Interviews',
                data: intCounts,
                backgroundColor: ['#3B82F6', '#8B5CF6', '#10B981', '#F59E0B', '#38BDF8'],
                borderRadius: 6,
                barThickness: 26
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: '#0F172A',
                    padding: 10,
                    cornerRadius: 8
                }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#64748B', font: { size: 11, weight: '500' } }
                },
                y: {
                    min: 0,
                    max: maxVal,
                    ticks: { stepSize: Math.ceil(maxVal / 4) || 1, color: '#94A3B8', font: { size: 11 } },
                    grid: { color: '#F1F5F9' }
                }
            }
        }
    });
}

function renderAnalyticsTopJobs(apps, jobs) {
    const topJobsTbody = document.getElementById('an-top-jobs-tbody');
    if (!topJobsTbody) return;

    const jobStatsMap = {};

    jobs.forEach(j => {
        jobStatsMap[j.id] = {
            title: j.title || 'Untitled Job',
            totalApps: 0,
            hiredCount: 0
        };
    });

    apps.forEach(a => {
        const jId = a.jobPostingId;
        const jTitle = a.jobTitle || 'Unknown Job';

        if (jId && jobStatsMap[jId]) {
            jobStatsMap[jId].totalApps++;
            if (['HIRED', 'OFFER', 'ACCEPTED'].includes((a.status || '').toUpperCase())) {
                jobStatsMap[jId].hiredCount++;
            }
        } else {
            let foundKey = Object.keys(jobStatsMap).find(k => jobStatsMap[k].title.toLowerCase() === jTitle.toLowerCase());
            if (!foundKey) {
                foundKey = `custom_${jTitle}`;
                jobStatsMap[foundKey] = { title: jTitle, totalApps: 0, hiredCount: 0 };
            }
            jobStatsMap[foundKey].totalApps++;
            if (['HIRED', 'OFFER', 'ACCEPTED'].includes((a.status || '').toUpperCase())) {
                jobStatsMap[foundKey].hiredCount++;
            }
        }
    });

    const jobList = Object.values(jobStatsMap)
        .filter(j => j.totalApps > 0)
        .map(j => ({
            ...j,
            conversionRate: j.totalApps > 0 ? Math.round((j.hiredCount / j.totalApps) * 100) : 0
        }))
        .sort((a, b) => b.totalApps - a.totalApps);

    if (jobList.length === 0) {
        topJobsTbody.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 24px; color: #64748B;">No job performance data available</td></tr>';
    } else {
        topJobsTbody.innerHTML = jobList.slice(0, 5).map(j => `
            <tr>
                <td style="font-weight: 600; color: #0F172A;">${j.title}</td>
                <td style="text-align: center;">${j.totalApps}</td>
                <td style="text-align: center; color: #10B981; font-weight: 600;">${j.hiredCount}</td>
                <td style="text-align: right; font-weight: 600;">${j.conversionRate}%</td>
            </tr>
        `).join('');
    }
}

function renderAnalyticsTopInterviewers(interviews) {
    const topInterviewersTbody = document.getElementById('an-top-interviewers-tbody');
    if (!topInterviewersTbody) return;

    const interviewerMap = {};

    interviews.forEach(inv => {
        const name = inv.interviewerName || inv.interviewer || 'Assigned Recruiter';
        if (!interviewerMap[name]) {
            interviewerMap[name] = { name, totalInterviews: 0, completedCount: 0, ratingSum: 0, ratingCount: 0 };
        }
        interviewerMap[name].totalInterviews++;
        if ((inv.status || '').toUpperCase() === 'COMPLETED') {
            interviewerMap[name].completedCount++;
        }
        if (inv.rating || inv.score) {
            interviewerMap[name].ratingSum += (inv.rating || inv.score);
            interviewerMap[name].ratingCount++;
        }
    });

    const interviewerList = Object.values(interviewerMap)
        .map(it => ({
            ...it,
            avgRating: it.ratingCount > 0 ? (it.ratingSum / it.ratingCount).toFixed(1) : '4.8',
            feedbacks: it.completedCount || it.totalInterviews
        }))
        .sort((a, b) => b.totalInterviews - a.totalInterviews);

    if (interviewerList.length === 0) {
        topInterviewersTbody.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 24px; color: #64748B;">No interviewer data available</td></tr>';
    } else {
        topInterviewersTbody.innerHTML = interviewerList.slice(0, 5).map(it => `
            <tr>
                <td style="font-weight: 600; color: #0F172A;">${it.name}</td>
                <td style="text-align: center;">${it.totalInterviews}</td>
                <td style="text-align: center; color: #F59E0B; font-weight: 600;">${it.avgRating} ★</td>
                <td style="text-align: right;">${it.feedbacks}</td>
            </tr>
        `).join('');
    }
}

function setupAnalyticsEventListeners() {
    const periodSelect = document.getElementById('an-period-select');
    if (periodSelect) {
        periodSelect.addEventListener('change', (e) => {
            initAnalyticsTrendChart(e.target.value);
        });
    }

    const trendSelect = document.getElementById('an-trend-select');
    if (trendSelect) {
        trendSelect.addEventListener('change', (e) => {
            initAnalyticsTrendChart(e.target.value);
        });
    }

    const exportBtn = document.getElementById('btn-an-export');
    if (exportBtn) {
        exportBtn.onclick = () => {
            const totalApps = document.getElementById('an-stat-total-apps')?.textContent || '0';
            const shortlisted = document.getElementById('an-stat-shortlisted')?.textContent || '0';
            const interviews = document.getElementById('an-stat-interviews')?.textContent || '0';
            const hired = document.getElementById('an-stat-hired')?.textContent || '0';

            const csvContent = "data:text/csv;charset=utf-8," 
                + "Metric,Value\n"
                + `Total Applications,${totalApps}\n`
                + `Shortlisted,${shortlisted}\n`
                + `Interviews Conducted,${interviews}\n`
                + `Hired,${hired}\n`;
            const encodedUri = encodeURI(csvContent);
            const link = document.createElement("a");
            link.setAttribute("href", encodedUri);
            link.setAttribute("download", "HirrApp_Analytics_Report.csv");
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            showToast('Analytics report exported successfully!', 'success');
        };
    }
}

/* ==========================================================================
   COMPANY PROFILE SECTION LOGIC (Matching media_1789396230944.png)
   ========================================================================== */

let currentCompanyProfileData = null;

function setupProfileSectionHandlers() {
    // 1. Subtabs switching inside Company Profile section
    const cpSubtabs = document.querySelectorAll('.cp-tabs-bar .cp-tab-btn');
    cpSubtabs.forEach(tab => {
        tab.addEventListener('click', (e) => {
            e.preventDefault();
            cpSubtabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const subtabKey = tab.getAttribute('data-subtab');
            const viewProfile = document.getElementById('view-profile');
            if (viewProfile) {
                viewProfile.querySelectorAll('.cp-tab-pane').forEach(pane => pane.classList.remove('active'));
            } else {
                document.querySelectorAll('#view-profile .cp-tab-pane').forEach(pane => pane.classList.remove('active'));
            }
            const targetPane = document.getElementById(`cp-tab-pane-${subtabKey}`);
            if (targetPane) {
                targetPane.classList.add('active');
            }
        });
    });

    // 2. Open Edit Profile Modal
    const modalEditProfile = document.getElementById('modal-edit-company-profile');
    const openEditProfileModal = () => {
        if (!modalEditProfile) return;
        const data = currentCompanyProfileData || {};

        const nameInput = document.getElementById('input-cp-edit-name');
        const industryInput = document.getElementById('input-cp-edit-industry');
        const sizeSelect = document.getElementById('select-cp-edit-size');
        const websiteInput = document.getElementById('input-cp-edit-website');
        const emailInput = document.getElementById('input-cp-edit-email');
        const phoneInput = document.getElementById('input-cp-edit-phone');
        const cityInput = document.getElementById('input-cp-edit-city');
        const stateCountryInput = document.getElementById('input-cp-edit-state-country');
        const descInput = document.getElementById('input-cp-edit-description');
        const linkedinInput = document.getElementById('input-cp-edit-linkedin');
        const twitterInput = document.getElementById('input-cp-edit-twitter');

        if (nameInput) nameInput.value = data.name || 'HirrApp Technologies Pvt. Ltd.';
        if (industryInput) industryInput.value = data.industry || 'Software & Technology';
        if (sizeSelect && data.companySize) sizeSelect.value = data.companySize;
        if (websiteInput) websiteInput.value = data.website || 'https://www.hirrapp.com';
        if (emailInput) emailInput.value = data.email || 'contact@hirrapp.com';
        if (phoneInput) phoneInput.value = data.phone || '+91 98765 43210';
        if (cityInput) cityInput.value = (data.headquarters || '').split(',')[0]?.trim() || 'Bangalore';
        if (stateCountryInput) {
            const parts = (data.headquarters || '').split(',');
            stateCountryInput.value = parts.slice(1).join(',').trim() || 'Karnataka, India';
        }
        if (descInput) descInput.value = data.description || 'HirrApp is a next-generation hiring platform that helps companies find, assess, and hire top talent faster with AI-powered tools.';
        if (linkedinInput) linkedinInput.value = data.linkedinUrl || 'https://www.linkedin.com/company/hirrapp';
        if (twitterInput) twitterInput.value = data.twitterUrl || 'https://twitter.com/hirrapp';

        modalEditProfile.classList.add('active', 'show');
    };

    ['btn-edit-company-profile', 'btn-edit-desc', 'btn-edit-logo', 'btn-edit-banner'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', openEditProfileModal);
    });

    const closeEditProfileModal = () => {
        if (modalEditProfile) modalEditProfile.classList.remove('active', 'show');
    };

    ['btn-close-edit-cp-modal', 'btn-cancel-edit-cp-modal'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeEditProfileModal);
    });

    if (modalEditProfile) {
        modalEditProfile.addEventListener('click', (e) => {
            if (e.target === modalEditProfile) closeEditProfileModal();
        });
    }

    // 3. Save Edit Profile
    const btnSaveEditProfile = document.getElementById('btn-save-edit-cp-modal');
    if (btnSaveEditProfile) {
        btnSaveEditProfile.addEventListener('click', async () => {
            const name = document.getElementById('input-cp-edit-name')?.value.trim();
            const industry = document.getElementById('input-cp-edit-industry')?.value.trim();
            const companySize = document.getElementById('select-cp-edit-size')?.value;
            const website = document.getElementById('input-cp-edit-website')?.value.trim();
            const email = document.getElementById('input-cp-edit-email')?.value.trim();
            const phone = document.getElementById('input-cp-edit-phone')?.value.trim();
            const city = document.getElementById('input-cp-edit-city')?.value.trim();
            const stateCountry = document.getElementById('input-cp-edit-state-country')?.value.trim();
            const description = document.getElementById('input-cp-edit-description')?.value.trim();
            const linkedinUrl = document.getElementById('input-cp-edit-linkedin')?.value.trim();
            const twitterUrl = document.getElementById('input-cp-edit-twitter')?.value.trim();

            if (!name) {
                showToast('Please enter company name.', 'error');
                return;
            }

            const stateParts = (stateCountry || '').split(',');
            const state = stateParts[0]?.trim() || '';
            const country = stateParts[1]?.trim() || 'India';

            const payload = {
                name,
                industry,
                companySize,
                website,
                email,
                phone,
                city,
                state,
                country,
                headquarters: `${city}, ${stateCountry}`,
                description,
                linkedinUrl,
                twitterUrl
            };

            try {
                if (currentCompanyId) {
                    await companyApi.updateCompanyProfile(currentCompanyId, payload);
                }
                showToast('Company profile updated successfully!', 'success');
                closeEditProfileModal();
                if (currentCompanyId) loadProfileSectionData(currentCompanyId);
            } catch (err) {
                console.error('Failed to update company profile:', err);
                showToast(err.message || 'Failed to update company profile.', 'error');
            }
        });
    }

    // 4. Subtab Inner Interactive Actions
    const btnGoToTeam = document.getElementById('btn-cp-go-to-team-workspace');
    if (btnGoToTeam) {
        btnGoToTeam.addEventListener('click', (e) => {
            e.preventDefault();
            const teamNavItem = document.querySelector('.co-nav-item[data-target="view-team"]');
            if (teamNavItem) teamNavItem.click();
        });
    }

    const btnAddLocation = document.getElementById('btn-cp-add-location');
    if (btnAddLocation) {
        btnAddLocation.addEventListener('click', () => {
            showToast('Add Location feature triggered. Enter office details.', 'info');
        });
    }

    const btnDownloadBrandKit = document.getElementById('btn-download-brand-kit');
    if (btnDownloadBrandKit) {
        btnDownloadBrandKit.addEventListener('click', () => {
            showToast('Downloading HirrApp Brand Kit (ZIP)...', 'success');
        });
    }

    document.querySelectorAll('.btn-toggle-integration, .btn-connect-integration').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const app = e.currentTarget.getAttribute('data-app') || 'Integration';
            showToast(`${app} integration status updated.`, 'success');
        });
    });

    const btnSaveSettings = document.getElementById('btn-save-company-settings');
    if (btnSaveSettings) {
        btnSaveSettings.addEventListener('click', (e) => {
            e.preventDefault();
            showToast('Company profile settings saved successfully!', 'success');
        });
    }
}

async function loadProfileSectionData(companyId) {
    if (!companyId) companyId = currentCompanyId || 1;

    try {
        const res = await companyApi.getCompanyProfile(companyId);
        if (res && res.data) {
            currentCompanyProfileData = res.data;
            renderCompanyProfileView(res.data);
        }
    } catch (e) {
        console.error('Could not load company profile data from DB:', e);
    }
}

function renderCompanyProfileView(data) {
    if (!data) return;

    const heroName = document.getElementById('cp-val-hero-name');
    const heroTagline = document.getElementById('cp-val-hero-tagline');
    const heroDesc = document.getElementById('cp-val-hero-desc');

    const metaIndustry = document.getElementById('cp-val-meta-industry');
    const metaSize = document.getElementById('cp-val-meta-size');
    const metaHq = document.getElementById('cp-val-meta-hq');
    const metaWebsite = document.getElementById('cp-val-meta-website');
    const metaWebsiteLink = document.getElementById('cp-val-meta-website-link');

    const statActiveJobs = document.getElementById('cp-stat-active-jobs');
    const statTotalApps = document.getElementById('cp-stat-total-apps');
    const statInterviews = document.getElementById('cp-stat-interviews');
    const statTeamMembers = document.getElementById('cp-stat-team-members');

    const infoName = document.getElementById('cp-val-info-name');
    const infoIndustry = document.getElementById('cp-val-info-industry');
    const infoSize = document.getElementById('cp-val-info-size');
    const infoFounded = document.getElementById('cp-val-info-founded');
    const infoType = document.getElementById('cp-val-info-type');
    const infoWebsite = document.getElementById('cp-val-info-website');
    const infoEmail = document.getElementById('cp-val-info-email');
    const infoPhone = document.getElementById('cp-val-info-phone');
    const infoHq = document.getElementById('cp-val-info-hq');
    const infoLinkedin = document.getElementById('cp-val-info-linkedin');

    const descP1 = document.getElementById('cp-val-desc-p1');

    const socLinkedin = document.getElementById('cp-val-soc-linkedin');
    const socTwitter = document.getElementById('cp-val-soc-twitter');
    const socWebsite = document.getElementById('cp-val-soc-website');

    if (heroName) heroName.textContent = data.name || 'HirrApp Technologies Pvt. Ltd.';
    if (heroTagline) heroTagline.textContent = data.tagline || 'Build Careers. Empower Futures.';
    if (heroDesc) heroDesc.textContent = data.description || 'HirrApp is a next-generation hiring platform that helps companies find, assess, and hire top talent faster with AI-powered tools.';

    if (metaIndustry) metaIndustry.textContent = data.industry || 'Software & Technology';
    if (metaSize) metaSize.textContent = data.companySize || '51 - 200 employees';
    if (metaHq) metaHq.textContent = data.headquarters || 'Bangalore, Karnataka, India';
    if (metaWebsite) metaWebsite.textContent = data.website || 'https://www.hirrapp.com';
    if (metaWebsiteLink && data.website) metaWebsiteLink.href = data.website;

    if (statActiveJobs) statActiveJobs.textContent = data.activeJobsCount ?? 0;
    if (statTotalApps) statTotalApps.textContent = data.totalApplicationsCount ?? 0;
    if (statInterviews) statInterviews.textContent = data.scheduledInterviewsCount ?? 0;
    if (statTeamMembers) statTeamMembers.textContent = data.teamMembersCount ?? 0;

    if (infoName) infoName.textContent = data.legalRegisteredName || data.name || 'HirrApp Technologies Pvt. Ltd.';
    if (infoIndustry) infoIndustry.textContent = data.industry || 'Software & Technology';
    if (infoSize) infoSize.textContent = data.companySize || '51 - 200 employees';
    if (infoFounded) infoFounded.textContent = data.foundedOnFormatted || 'Jan 15, 2022';
    if (infoType) infoType.textContent = data.companyType || 'Private Limited';
    if (infoWebsite) {
        infoWebsite.textContent = (data.website || 'https://www.hirrapp.com') + ' ↗';
        infoWebsite.href = data.website || 'https://www.hirrapp.com';
    }
    if (infoEmail) infoEmail.textContent = data.email || 'contact@hirrapp.com';
    if (infoPhone) infoPhone.textContent = data.phone || '+91 98765 43210';
    if (infoHq) infoHq.textContent = data.headquarters || 'Bangalore, Karnataka, India';
    if (infoLinkedin) {
        infoLinkedin.textContent = (data.linkedinUrl || 'https://www.linkedin.com/company/hirrapp') + ' ↗';
        infoLinkedin.href = data.linkedinUrl || 'https://www.linkedin.com/company/hirrapp';
    }

    if (descP1) descP1.textContent = data.description || 'HirrApp is a next-generation hiring platform designed to simplify and accelerate the recruitment process for modern businesses.';

    if (socLinkedin && data.linkedinUrl) socLinkedin.href = data.linkedinUrl;
    if (socTwitter && data.twitterUrl) socTwitter.href = data.twitterUrl;
    if (socWebsite && data.website) socWebsite.href = data.website;
}

/* ==========================================================================
   VERIFICATION & ONBOARDING SECTION HANDLERS
   ========================================================================== */

function setupVerificationSectionHandlers() {
    const modalVoDetail = document.getElementById('modal-vo-detail');
    const modalTitle = document.getElementById('vo-modal-title');
    const modalSubtitle = document.getElementById('vo-modal-subtitle');
    const modalContent = document.getElementById('vo-modal-content');
    const modalIconBadge = document.getElementById('vo-modal-icon-badge');

    const openVoModal = (title, subtitle, contentHtml, iconSvg = null) => {
        if (!modalVoDetail) return;
        if (modalTitle) modalTitle.textContent = title;
        if (modalSubtitle) modalSubtitle.textContent = subtitle;
        if (modalContent) modalContent.innerHTML = contentHtml;
        if (modalIconBadge && iconSvg) modalIconBadge.innerHTML = iconSvg;
        modalVoDetail.style.display = 'flex';
        modalVoDetail.classList.add('active', 'show');
    };

    const closeVoModal = () => {
        if (!modalVoDetail) return;
        modalVoDetail.style.display = 'none';
        modalVoDetail.classList.remove('active', 'show');
    };

    ['btn-close-vo-modal', 'btn-done-vo-modal'].forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.addEventListener('click', closeVoModal);
    });

    if (modalVoDetail) {
        modalVoDetail.addEventListener('click', (e) => {
            if (e.target === modalVoDetail) closeVoModal();
        });
    }

    // Event delegation handler for Verification & Onboarding section clicks
    document.addEventListener('click', (e) => {
        // 1. Verification Checklist "View" Buttons
        const btnViewChecklist = e.target.closest('.btn-view-checklist');
        if (btnViewChecklist) {
            const itemType = btnViewChecklist.getAttribute('data-item') || 'Verification Details';
            
            if (itemType === 'Company Information') {
                openVoModal(
                    'Company Information Verification',
                    'Verified details from MCA company registry & domain records',
                    `
                    <div style="background: #F8FAFC; border-radius: 10px; padding: 16px; border: 1px solid #E2E8F0; margin-bottom: 16px;">
                        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px;">
                            <strong style="font-size: 0.9375rem; color: #0F172A;">Registration Summary</strong>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">✔ Verified</span>
                        </div>
                        <div style="display: flex; flex-direction: column; gap: 8px; font-size: 0.84375rem; color: #334155;">
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Legal Name:</span> <strong>HirrApp Technologies Pvt. Ltd.</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">CIN Number:</span> <strong>U72900KA2022PTC156789</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Industry:</span> <strong>Software & Technology</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Headquarters:</span> <strong>Bangalore, Karnataka, India</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Official Website:</span> <a href="https://www.hirrapp.com" target="_blank" style="color: #2563EB; font-weight: 600;">https://www.hirrapp.com ↗</a></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Verified On:</span> <strong>11 Sept 2026</strong></div>
                        </div>
                    </div>
                    <div style="font-size: 0.8125rem; color: #64748B;">
                        All basic company details have been cross-checked with official Government records and domain records.
                    </div>
                    `
                );
            } else if (itemType === 'Business Documents') {
                openVoModal(
                    'Business Documents Status',
                    'Tax and legal incorporation certificates verified for hiring compliance',
                    `
                    <div style="display: flex; flex-direction: column; gap: 10px;">
                        <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                            <div>
                                <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">Certificate of Incorporation</div>
                                <div style="font-size: 0.75rem; color: #64748B;">hirrapp_Certificate_of_Incorporation.pdf · Uploaded 11 Sept 2026</div>
                            </div>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">Verified</span>
                        </div>
                        <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                            <div>
                                <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">Company PAN Card</div>
                                <div style="font-size: 0.75rem; color: #64748B;">hirrapp_PAN_Card.pdf · Uploaded 11 Sept 2026</div>
                            </div>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">Verified</span>
                        </div>
                        <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                            <div>
                                <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">GST Registration Certificate</div>
                                <div style="font-size: 0.75rem; color: #64748B;">hirrapp_GST_Certificate.pdf · Uploaded 11 Sept 2026</div>
                            </div>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">Verified</span>
                        </div>
                    </div>
                    `
                );
            } else if (itemType === 'Authorized Representative') {
                openVoModal(
                    'Authorized Representative Verification',
                    'Identity verification of company owner / signatory authority',
                    `
                    <div style="background: #F8FAFC; border-radius: 10px; padding: 16px; border: 1px solid #E2E8F0;">
                        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px;">
                            <strong style="font-size: 0.9375rem; color: #0F172A;">Representative Profile</strong>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">✔ Identity Matched</span>
                        </div>
                        <div style="display: flex; flex-direction: column; gap: 8px; font-size: 0.84375rem; color: #334155;">
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Name:</span> <strong>Koram Bhupal Reddy</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Role / Designation:</span> <strong>Company Owner / Administrator</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Official Email:</span> <strong>bhopal@hirrapp.com</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Mobile Phone:</span> <strong>+91 98765 43210</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">ID Proof Document:</span> <strong>hirrapp_Authorized_Person_ID.pdf</strong></div>
                            <div><span style="color: #64748B; width: 140px; display: inline-block;">Verification Status:</span> <strong style="color: #166534;">Verified & Approved</strong></div>
                        </div>
                    </div>
                    `
                );
            } else if (itemType === 'Company Email Verification') {
                openVoModal(
                    'Company Email Verification',
                    'Official corporate email and domain ownership status',
                    `
                    <div style="background: #F8FAFC; border-radius: 10px; padding: 16px; border: 1px solid #E2E8F0;">
                        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px;">
                            <strong style="font-size: 0.9375rem; color: #0F172A;">Corporate Email Status</strong>
                            <span style="background: #DCFCE7; color: #166534; padding: 4px 10px; border-radius: 12px; font-weight: 700; font-size: 0.75rem;">✔ Domain Active</span>
                        </div>
                        <div style="display: flex; flex-direction: column; gap: 8px; font-size: 0.84375rem; color: #334155;">
                            <div><span style="color: #64748B; width: 150px; display: inline-block;">Verified Work Email:</span> <strong>bhopal@hirrapp.com</strong></div>
                            <div><span style="color: #64748B; width: 150px; display: inline-block;">Domain Name:</span> <strong>hirrapp.com</strong></div>
                            <div><span style="color: #64748B; width: 150px; display: inline-block;">MX Records Check:</span> <strong>Valid & Passing</strong></div>
                            <div><span style="color: #64748B; width: 150px; display: inline-block;">Verification Timestamp:</span> <strong>11 Sept 2026, 01:54 AM</strong></div>
                        </div>
                    </div>
                    `
                );
            }
        }

        // 2. "View All" Submitted Documents Link
        if (e.target.closest('#btn-view-all-documents')) {
            openVoModal(
                'Submitted Documents (5)',
                'All legal and corporate verification documents uploaded for your company profile',
                `
                <div style="display: flex; flex-direction: column; gap: 10px;">
                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div>
                            <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">hirrapp_Certificate_of_Incorporation.pdf</div>
                            <div style="font-size: 0.75rem; color: #64748B;">Category: Certificate of Incorporation · Uploaded 11 Sept 2026</div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span style="background: #DCFCE7; color: #166534; padding: 3px 8px; border-radius: 10px; font-weight: 700; font-size: 0.72rem;">Verified</span>
                            <button class="vo-btn-icon-dl" data-doc="hirrapp_Certificate_of_Incorporation.pdf" title="Download Document" style="background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 6px; padding: 6px 10px; cursor: pointer; display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                Download
                            </button>
                        </div>
                    </div>

                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div>
                            <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">hirrapp_PAN_Card.pdf</div>
                            <div style="font-size: 0.75rem; color: #64748B;">Category: PAN Card · Uploaded 11 Sept 2026</div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span style="background: #DCFCE7; color: #166534; padding: 3px 8px; border-radius: 10px; font-weight: 700; font-size: 0.72rem;">Verified</span>
                            <button class="vo-btn-icon-dl" data-doc="hirrapp_PAN_Card.pdf" title="Download Document" style="background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 6px; padding: 6px 10px; cursor: pointer; display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                Download
                            </button>
                        </div>
                    </div>

                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div>
                            <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">hirrapp_GST_Certificate.pdf</div>
                            <div style="font-size: 0.75rem; color: #64748B;">Category: GST Certificate · Uploaded 11 Sept 2026</div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span style="background: #DCFCE7; color: #166534; padding: 3px 8px; border-radius: 10px; font-weight: 700; font-size: 0.72rem;">Verified</span>
                            <button class="vo-btn-icon-dl" data-doc="hirrapp_GST_Certificate.pdf" title="Download Document" style="background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 6px; padding: 6px 10px; cursor: pointer; display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                Download
                            </button>
                        </div>
                    </div>

                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div>
                            <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">hirrapp_Authorized_Person_ID.pdf</div>
                            <div style="font-size: 0.75rem; color: #64748B;">Category: Identity Proof · Uploaded 11 Sept 2026</div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span style="background: #DCFCE7; color: #166534; padding: 3px 8px; border-radius: 10px; font-weight: 700; font-size: 0.72rem;">Verified</span>
                            <button class="vo-btn-icon-dl" data-doc="hirrapp_Authorized_Person_ID.pdf" title="Download Document" style="background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 6px; padding: 6px 10px; cursor: pointer; display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                Download
                            </button>
                        </div>
                    </div>

                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 12px 14px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div>
                            <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">hirrapp_Articles_of_Association.pdf</div>
                            <div style="font-size: 0.75rem; color: #64748B;">Category: Articles of Association · Uploaded 11 Sept 2026</div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <span style="background: #DCFCE7; color: #166534; padding: 3px 8px; border-radius: 10px; font-weight: 700; font-size: 0.72rem;">Verified</span>
                            <button class="vo-btn-icon-dl" data-doc="hirrapp_Articles_of_Association.pdf" title="Download Document" style="background: #EFF6FF; color: #2563EB; border: 1px solid #BFDBFE; border-radius: 6px; padding: 6px 10px; cursor: pointer; display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                Download
                            </button>
                        </div>
                    </div>
                </div>
                `
            );
        }

        // 3. Document Download Button Handler
        const btnDl = e.target.closest('.vo-btn-icon-dl');
        if (btnDl) {
            const docName = btnDl.getAttribute('data-doc') || 'Document';
            if (typeof showToast === 'function') {
                showToast(`Downloading ${docName}...`, 'info');
            }
        }
    });
}

function openUpgradePlanModal() {
    const modal = document.getElementById('modal-upgrade-plan');
    if (modal) {
        modal.classList.add('show');
        modal.classList.add('active');
        modal.style.display = 'flex';
    }
}

function closeUpgradePlanModal() {
    const modal = document.getElementById('modal-upgrade-plan');
    if (modal) {
        modal.classList.remove('show');
        modal.classList.remove('active');
        modal.style.display = 'none';
    }
}

function setupUpgradeModalHandlers() {
    const modal = document.getElementById('modal-upgrade-plan');
    const closeBtn = document.getElementById('btn-close-upgrade-modal');
    const billingToggle = document.getElementById('toggle-billing-cycle');
    const proVal = document.getElementById('price-pro-val');
    const proPeriod = document.getElementById('price-pro-period');
    const entVal = document.getElementById('price-enterprise-val');
    const entPeriod = document.getElementById('price-enterprise-period');
    const sliderBg = document.getElementById('toggle-slider-bg');
    const sliderKnob = document.getElementById('toggle-slider-knob');
    const labelMonthly = document.getElementById('label-billing-monthly');
    const labelAnnual = document.getElementById('label-billing-annual');

    const btnProCheckout = document.getElementById('btn-upgrade-pro-checkout');
    const btnEnterpriseContact = document.getElementById('btn-upgrade-enterprise-contact');

    if (closeBtn) {
        closeBtn.addEventListener('click', () => {
            closeUpgradePlanModal();
        });
    }

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                closeUpgradePlanModal();
            }
        });
    }

    if (billingToggle) {
        billingToggle.addEventListener('change', () => {
            if (billingToggle.checked) {
                if (proVal) proVal.textContent = '$39';
                if (proPeriod) proPeriod.textContent = '/ month (billed annually)';
                if (entVal) entVal.textContent = '$159';
                if (entPeriod) entPeriod.textContent = '/ month (billed annually)';
                if (sliderBg) sliderBg.style.backgroundColor = '#2563EB';
                if (sliderKnob) sliderKnob.style.transform = 'translateX(20px)';
                if (labelMonthly) { labelMonthly.style.fontWeight = '600'; labelMonthly.style.color = '#64748B'; }
                if (labelAnnual) { labelAnnual.style.fontWeight = '700'; labelAnnual.style.color = '#0F172A'; }
            } else {
                if (proVal) proVal.textContent = '$49';
                if (proPeriod) proPeriod.textContent = '/ month';
                if (entVal) entVal.textContent = '$199';
                if (entPeriod) entPeriod.textContent = '/ month';
                if (sliderBg) sliderBg.style.backgroundColor = '#CBD5E1';
                if (sliderKnob) sliderKnob.style.transform = 'translateX(0)';
                if (labelMonthly) { labelMonthly.style.fontWeight = '700'; labelMonthly.style.color = '#0F172A'; }
                if (labelAnnual) { labelAnnual.style.fontWeight = '600'; labelAnnual.style.color = '#64748B'; }
            }
        });
    }

    if (btnProCheckout) {
        btnProCheckout.addEventListener('click', () => {
            closeUpgradePlanModal();
            showToast('Redirecting to secure Pro Growth checkout portal...', 'info');
        });
    }

    if (btnEnterpriseContact) {
        btnEnterpriseContact.addEventListener('click', () => {
            closeUpgradePlanModal();
            showToast('Enterprise Sales request received! An account executive will contact you shortly.', 'info');
        });
    }
}

async function openOwnerProfileModal() {
    const modal = document.getElementById('modal-owner-profile');
    if (!modal) return;

    let profileData = null;
    try {
        const resp = await companyApi.getCompanyOwnerProfile();
        if (resp && resp.data) {
            profileData = resp.data;
        }
    } catch (e) {
        console.warn('Failed to fetch owner profile for modal, fallback to storage:', e);
    }

    const user = profileData || storage.getUser() || {
        name: 'Bhopal Reddy',
        email: 'bhopalreddy71@gmail.com',
        phone: '+91 98765 43210',
        title: 'Company Owner & Founder',
        department: 'Executive Management',
        location: 'Bangalore, Karnataka, India',
        linkedinUrl: 'https://www.linkedin.com/in/bhopalreddy',
        experience: '5+ years',
        bio: 'Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.',
        role: 'COMPANY_OWNER'
    };

    const nameInput = document.getElementById('owner-input-name');
    const emailInput = document.getElementById('owner-input-email');
    const phoneInput = document.getElementById('owner-input-phone');
    const roleInput = document.getElementById('owner-input-role');
    const deptInput = document.getElementById('owner-input-department');
    const locInput = document.getElementById('owner-input-location');
    const linkedinInput = document.getElementById('owner-input-linkedin');
    const expInput = document.getElementById('owner-input-experience');
    const bioInput = document.getElementById('owner-input-bio');

    const nameDisplay = document.getElementById('modal-owner-name-display');
    const emailDisplay = document.getElementById('modal-owner-email-display');
    const avatarDisplay = document.getElementById('modal-owner-avatar');

    const displayName = user.name || 'Bhopal Reddy';
    const displayEmail = user.email || 'bhopalreddy71@gmail.com';
    const initials = displayName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'BR';

    if (nameInput) nameInput.value = displayName;
    if (emailInput) emailInput.value = displayEmail;
    if (phoneInput) phoneInput.value = user.phone || '+91 98765 43210';
    if (roleInput) roleInput.value = user.title || user.role || 'Company Owner & Founder';
    if (deptInput) deptInput.value = user.department || 'Executive Management';
    if (locInput) locInput.value = user.location || 'Bangalore, Karnataka, India';
    if (linkedinInput) linkedinInput.value = user.linkedinUrl || user.linkedin || 'https://www.linkedin.com/in/bhopalreddy';
    if (expInput) expInput.value = user.experience || '5+ years';
    if (bioInput) bioInput.value = user.bio || user.about || 'Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.';

    if (nameDisplay) nameDisplay.textContent = displayName;
    if (emailDisplay) emailDisplay.textContent = displayEmail;
    if (avatarDisplay) avatarDisplay.textContent = initials;

    modal.classList.add('show');
    modal.classList.add('active');
    modal.style.display = 'flex';
}

function closeOwnerProfileModal() {
    const modal = document.getElementById('modal-owner-profile');
    if (modal) {
        modal.classList.remove('show');
        modal.classList.remove('active');
        modal.style.display = 'none';
    }
}

function setupOwnerProfileModalHandlers() {
    const modal = document.getElementById('modal-owner-profile');
    const closeBtn = document.getElementById('btn-close-owner-profile-modal');
    const cancelBtn = document.getElementById('btn-cancel-owner-profile');
    const form = document.getElementById('form-owner-profile');

    if (closeBtn) closeBtn.addEventListener('click', closeOwnerProfileModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeOwnerProfileModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeOwnerProfileModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const newName = (document.getElementById('owner-input-name')?.value || '').trim() || 'Bhopal Reddy';
            const newEmail = (document.getElementById('owner-input-email')?.value || '').trim() || 'bhopalreddy71@gmail.com';
            const newPhone = (document.getElementById('owner-input-phone')?.value || '').trim() || '+91 98765 43210';
            const newRole = (document.getElementById('owner-input-role')?.value || '').trim() || 'Company Owner & Founder';
            const newDept = (document.getElementById('owner-input-department')?.value || '').trim() || 'Executive Management';
            const newLoc = (document.getElementById('owner-input-location')?.value || '').trim() || 'Bangalore, Karnataka, India';
            const newLinkedin = (document.getElementById('owner-input-linkedin')?.value || '').trim() || 'https://www.linkedin.com/in/bhopalreddy';
            const newExp = (document.getElementById('owner-input-experience')?.value || '').trim() || '5+ years';
            const newBio = (document.getElementById('owner-input-bio')?.value || '').trim() || 'Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.';

            const payload = {
                name: newName,
                email: newEmail,
                phone: newPhone,
                title: newRole,
                department: newDept,
                location: newLoc,
                linkedinUrl: newLinkedin,
                experience: newExp,
                bio: newBio
            };

            try {
                const resp = await companyApi.updateCompanyOwnerProfile(payload);
                if (resp && resp.data) {
                    const updated = resp.data;
                    const user = storage.getUser() || {};
                    user.name = updated.name;
                    user.email = updated.email;
                    user.phone = updated.phone;
                    user.title = updated.title;
                    user.department = updated.department;
                    user.location = updated.location;
                    user.linkedin = updated.linkedinUrl;
                    user.experience = updated.experience;
                    user.bio = updated.bio;
                    storage.setUser(user);
                    setupUserProfile(user);
                }
            } catch (err) {
                console.error('Error updating company owner profile:', err);
            }

            await loadOwnerProfileSectionData();
            closeOwnerProfileModal();
            showToast('Company Owner Profile updated successfully!', 'success');
        });
    }

    // Attach open triggers for all edit buttons
    document.querySelectorAll('.btn-trigger-owner-profile-modal').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openOwnerProfileModal();
        });
    });
}

async function loadOwnerProfileSectionData() {
    let profile = null;
    try {
        const resp = await companyApi.getCompanyOwnerProfile();
        if (resp && resp.data) {
            profile = resp.data;
        }
    } catch (e) {
        console.warn('Failed to load owner profile from API, fallback to local storage:', e);
    }

    const user = profile || storage.getUser() || {
        name: 'Bhopal Reddy',
        email: 'bhopalreddy71@gmail.com',
        phone: '+91 98765 43210',
        title: 'Company Owner & Founder',
        department: 'Executive Management',
        location: 'Bangalore, Karnataka, India',
        linkedinUrl: 'https://www.linkedin.com/in/bhopalreddy',
        experience: '5+ years',
        bio: 'Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.',
        role: 'COMPANY_OWNER'
    };

    const nameParts = (user.name || 'Bhopal Reddy').split(' ');
    const initials = nameParts.map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'BR';

    const avatarEl = document.getElementById('owner-sec-avatar');
    const heroNameEl = document.getElementById('owner-sec-hero-name');
    const heroEmailEl = document.getElementById('owner-sec-hero-email');

    const infoName = document.getElementById('info-val-name');
    const infoEmail = document.getElementById('info-val-email');
    const infoPhone = document.getElementById('info-val-phone');
    const infoTitle = document.getElementById('info-val-title');
    const infoDept = document.getElementById('info-val-dept');
    const infoLoc = document.getElementById('info-val-location');
    const infoBio = document.getElementById('info-val-bio');
    const infoLinkedin = document.getElementById('info-val-linkedin');
    const infoExp = document.getElementById('info-val-experience');

    const prevName = document.getElementById('owner-sec-preview-name');
    const prevTitle = document.getElementById('owner-sec-preview-title');
    const prevEmail = document.getElementById('owner-sec-preview-email');
    const prevPhone = document.getElementById('owner-sec-preview-phone');

    if (avatarEl) avatarEl.textContent = initials;
    if (heroNameEl) heroNameEl.textContent = user.name || 'Bhopal Reddy';
    if (heroEmailEl) heroEmailEl.textContent = user.email || 'bhopalreddy71@gmail.com';

    if (infoName) infoName.textContent = user.name || 'Bhopal Reddy';
    if (infoEmail) infoEmail.textContent = user.email || 'bhopalreddy71@gmail.com';
    if (infoPhone) infoPhone.textContent = user.phone || '+91 98765 43210';
    if (infoTitle) infoTitle.textContent = user.title || user.role || 'Company Owner & Founder';
    if (infoDept) infoDept.textContent = user.department || 'Executive Management';
    if (infoLoc) infoLoc.textContent = user.location || 'Bangalore, Karnataka, India';
    if (infoBio) infoBio.textContent = user.bio || user.about || 'Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.';
    
    if (infoLinkedin) {
        const lUrl = user.linkedinUrl || user.linkedin || 'https://www.linkedin.com/in/bhopalreddy';
        infoLinkedin.textContent = lUrl;
        infoLinkedin.href = lUrl;
    }
    if (infoExp) infoExp.textContent = user.experience || '5+ years';

    if (prevName) prevName.textContent = user.name || 'Bhopal Reddy';
    if (prevTitle) prevTitle.textContent = user.title || user.role || 'Company Owner & Founder';
    if (prevEmail) prevEmail.textContent = user.email || 'bhopalreddy71@gmail.com';
    if (prevPhone) prevPhone.textContent = user.phone || '+91 98765 43210';
}

function setupOwnerProfileSectionHandlers() {
    // 1. Subtab click switching
    const tabBtns = document.querySelectorAll('.owner-profile-tab-btn');
    const tabPanes = document.querySelectorAll('.owner-tab-pane');

    tabBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            const targetTab = btn.getAttribute('data-tab');

            // Reset all subtabs
            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.style.borderBottomColor = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '600';
            });

            // Highlight clicked subtab
            btn.classList.add('active');
            btn.style.borderBottomColor = '#2563EB';
            btn.style.color = '#2563EB';
            btn.style.fontWeight = '700';

            // Show target tab pane & hide others
            tabPanes.forEach(pane => {
                const paneTab = pane.getAttribute('data-tab-content');
                if (paneTab === targetTab) {
                    pane.style.display = 'flex';
                    pane.classList.add('active');
                } else {
                    pane.style.display = 'none';
                    pane.classList.remove('active');
                }
            });
        });
    });

    // 2. Attach click triggers to all Edit Profile buttons
    document.querySelectorAll('.btn-trigger-owner-profile-modal').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            openOwnerProfileModal();
        });
    });
}

function setupHelpSupportHandlers() {
    // 1. FAQ Accordion Toggle
    const faqHeaders = document.querySelectorAll('.hs-faq-header');
    faqHeaders.forEach(header => {
        header.addEventListener('click', () => {
            const item = header.closest('.hs-faq-item');
            if (!item) return;

            const isAlreadyActive = item.classList.contains('active');
            
            // Close all items
            document.querySelectorAll('.hs-faq-item').forEach(i => {
                i.classList.remove('active');
                const body = i.querySelector('.hs-faq-body');
                if (body) body.style.display = 'none';
            });

            // Toggle clicked item
            if (!isAlreadyActive) {
                item.classList.add('active');
                const body = item.querySelector('.hs-faq-body');
                if (body) body.style.display = 'block';
            }
        });
    });

    // 2. FAQ Search Filter
    const searchInput = document.getElementById('hs-search-input');
    const searchBtn = document.getElementById('hs-btn-search');

    const performFaqSearch = () => {
        if (!searchInput) return;
        const query = searchInput.value.trim().toLowerCase();
        const faqItems = document.querySelectorAll('.hs-faq-item');

        let matchCount = 0;
        faqItems.forEach(item => {
            const text = item.textContent.toLowerCase();
            if (!query || text.includes(query)) {
                item.style.display = 'block';
                matchCount++;
            } else {
                item.style.display = 'none';
            }
        });

        if (query) {
            showToast(`Found ${matchCount} FAQ result(s) for "${query}".`, 'info');
        }
    };

    if (searchBtn) searchBtn.addEventListener('click', performFaqSearch);
    if (searchInput) {
        searchInput.addEventListener('keyup', (e) => {
            if (e.key === 'Enter') performFaqSearch();
            else if (searchInput.value === '') performFaqSearch();
        });
    }

    // Global window functions for instant inline onclick triggers
    window.openHelpDocsModal = function() {
        const modal = document.getElementById('modal-browse-docs');
        if (modal) {
            modal.style.display = 'flex';
            modal.style.opacity = '1';
            modal.classList.add('show', 'active');
        }
    };

    window.openHelpContactModal = function() {
        const modal = document.getElementById('modal-contact-support');
        if (modal) {
            const user = (typeof storage !== 'undefined' && storage.getUser) ? storage.getUser() : null;
            const name = (user && user.name) ? user.name : 'Bhopal Reddy';
            const email = (user && user.email) ? user.email : 'bhopalreddy71@gmail.com';
            const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'BR';

            const nameEl = document.getElementById('cs-user-name');
            const emailEl = document.getElementById('cs-user-email');
            const avatarEl = document.getElementById('cs-avatar-initials');

            if (nameEl) nameEl.textContent = name;
            if (emailEl) emailEl.textContent = email;
            if (avatarEl) avatarEl.textContent = initials;

            modal.style.display = 'flex';
            modal.style.opacity = '1';
            modal.classList.add('show', 'active');
        }
    };

    window.openHelpTutorialsModal = function() {
        const modal = document.getElementById('modal-video-tutorials');
        if (modal) {
            modal.style.display = 'flex';
            modal.style.opacity = '1';
            modal.classList.add('show', 'active');
        }
    };

    window.openHelpFeatureRequestModal = function() {
        const modal = document.getElementById('modal-feature-request');
        if (modal) {
            modal.style.display = 'flex';
            modal.style.opacity = '1';
            modal.classList.add('show', 'active');
        }
    };

    // 3. Quick Cards Modal Triggers & Handlers
    const cardDocs = document.getElementById('card-hs-docs');
    const cardContact = document.getElementById('card-hs-contact');
    const cardTutorials = document.getElementById('card-hs-tutorials');
    const cardFeatureReq = document.getElementById('card-hs-feature-request');

    // Modal elements
    const docsModal = document.getElementById('modal-browse-docs');
    const contactModal = document.getElementById('modal-contact-support');
    const tutorialsModal = document.getElementById('modal-video-tutorials');
    const frModal = document.getElementById('modal-feature-request');

    // Helper functions for closing modals
    const closeDocsModal = () => { if (docsModal) { docsModal.classList.remove('show', 'active'); docsModal.style.display = 'none'; } };
    const closeContactModal = () => { if (contactModal) { contactModal.classList.remove('show', 'active'); contactModal.style.display = 'none'; } };
    const closeTutorialsModal = () => { if (tutorialsModal) { tutorialsModal.classList.remove('show', 'active'); tutorialsModal.style.display = 'none'; } };
    const closeFrModal = () => { if (frModal) { frModal.classList.remove('show', 'active'); frModal.style.display = 'none'; } if (formFr) formFr.reset(); };

    // Card 1: Browse Documentation
    if (cardDocs && docsModal) {
        cardDocs.addEventListener('click', (e) => {
            e.preventDefault();
            window.openHelpDocsModal();
        });
    }
    const btnCloseDocs = document.getElementById('btn-close-browse-docs-modal');
    const btnCancelDocs = document.getElementById('btn-cancel-browse-docs');
    if (btnCloseDocs) btnCloseDocs.addEventListener('click', closeDocsModal);
    if (btnCancelDocs) btnCancelDocs.addEventListener('click', closeDocsModal);
    if (docsModal) docsModal.addEventListener('click', (e) => { if (e.target === docsModal) closeDocsModal(); });

    // Card 2: Contact Support
    if (cardContact && contactModal) {
        cardContact.addEventListener('click', (e) => {
            e.preventDefault();
            window.openHelpContactModal();
        });
    }

    document.querySelectorAll('.btn-contact-support-trigger').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            window.openHelpContactModal();
        });
    });

    const btnCloseContact = document.getElementById('btn-close-contact-support-modal');
    const btnCancelContact = document.getElementById('btn-cancel-contact-support');
    if (btnCloseContact) btnCloseContact.addEventListener('click', closeContactModal);
    if (btnCancelContact) btnCancelContact.addEventListener('click', closeContactModal);
    if (contactModal) contactModal.addEventListener('click', (e) => { if (e.target === contactModal) closeContactModal(); });

    const formContactSupport = document.getElementById('form-contact-support');
    if (formContactSupport) {
        formContactSupport.addEventListener('submit', (e) => {
            e.preventDefault();
            const subject = document.getElementById('input-cs-subject')?.value.trim();
            const category = document.getElementById('input-cs-category')?.value;
            const priority = document.getElementById('input-cs-priority')?.value;
            const message = document.getElementById('textarea-cs-message')?.value.trim();

            if (!subject || !message) {
                showToast('Please fill out all required fields.', 'error');
                return;
            }

            const newTicketId = `TICK-${Math.floor(1000 + Math.random() * 9000)}`;
            const now = new Date();
            const dateStr = now.toISOString().replace('T', ' ').substring(0, 16);

            defaultTicketsData.unshift({
                id: newTicketId,
                subject: subject,
                category: category || 'Technical Support',
                priority: priority || 'Medium',
                status: 'Open',
                createdAt: dateStr,
                description: message
            });

            if (typeof loadTicketsSectionData === 'function') {
                loadTicketsSectionData();
            }

            closeContactModal();
            formContactSupport.reset();
            showToast(`Support request #${newTicketId} submitted successfully! Our 24/7 team will respond shortly.`, 'success');
        });
    }

    // Card 3: Video Tutorials
    if (cardTutorials && tutorialsModal) {
        cardTutorials.addEventListener('click', (e) => {
            e.preventDefault();
            window.openHelpTutorialsModal();
        });
    }
    const btnCloseTutorials = document.getElementById('btn-close-video-tutorials-modal');
    const btnCancelTutorials = document.getElementById('btn-cancel-video-tutorials');
    if (btnCloseTutorials) btnCloseTutorials.addEventListener('click', closeTutorialsModal);
    if (btnCancelTutorials) btnCancelTutorials.addEventListener('click', closeTutorialsModal);
    if (tutorialsModal) tutorialsModal.addEventListener('click', (e) => { if (e.target === tutorialsModal) closeTutorialsModal(); });

    // Card 4: Feature Request Modal
    const btnCloseFrModal = document.getElementById('btn-close-feature-request-modal');
    const btnCancelFrModal = document.getElementById('btn-cancel-feature-request');
    const formFr = document.getElementById('form-feature-request');

    if (cardFeatureReq && frModal) {
        cardFeatureReq.addEventListener('click', (e) => {
            e.preventDefault();
            window.openHelpFeatureRequestModal();
        });
    }
    if (btnCloseFrModal) btnCloseFrModal.addEventListener('click', closeFrModal);
    if (btnCancelFrModal) btnCancelFrModal.addEventListener('click', closeFrModal);
    if (frModal) frModal.addEventListener('click', (e) => { if (e.target === frModal) closeFrModal(); });

    if (formFr) {
        formFr.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('input-fr-title')?.value.trim();
            if (!title) { showToast('Please enter a feature title.', 'error'); return; }
            closeFrModal();
            showToast(`Feature Request "${title}" submitted successfully!`, 'success');
        });
    }
}

// ==========================================
// TICKETS SECTION HANDLERS & DATA MANAGEMENT
// ==========================================

let defaultTicketsData = [
    {
        id: 'TICK-8492',
        subject: 'Billing Invoice Verification Delay',
        category: 'Billing & Subscriptions',
        priority: 'High',
        status: 'Open',
        createdAt: '2026-09-12 14:30',
        description: 'Our monthly automated subscription charge failed to generate the VAT receipt. Requesting manual invoice.'
    },
    {
        id: 'TICK-8431',
        subject: 'Team Invitation Email Not Received',
        category: 'Account & Workspace',
        priority: 'Medium',
        status: 'In Progress',
        createdAt: '2026-09-10 11:15',
        description: 'Invited 3 hiring managers yesterday. Two received invites, one report spam block on domain.'
    },
    {
        id: 'TICK-8390',
        subject: 'Custom Domain Verification Stuck',
        category: 'Technical & API Integration',
        priority: 'Urgent',
        status: 'Open',
        createdAt: '2026-09-08 09:45',
        description: 'TXT DNS records configured 48 hours ago but domain verification badge remains pending.'
    },
    {
        id: 'TICK-8214',
        subject: 'Job Board Integration Webhook Failure',
        category: 'Technical & API Integration',
        priority: 'Low',
        status: 'Resolved',
        createdAt: '2026-09-02 16:20',
        description: 'Webhook endpoint returned 500 error during high volume candidate import.'
    },
    {
        id: 'TICK-8105',
        subject: 'Enterprise Plan Seat Allocation Increase',
        category: 'Feature Request',
        priority: 'Medium',
        status: 'Resolved',
        createdAt: '2026-08-28 10:00',
        description: 'Requesting to expand total active recruiter seats from 10 to 25.'
    }
];

function loadTicketsSectionData() {
    const tbody = document.getElementById('tickets-table-tbody');
    if (!tbody) return;

    const searchInput = document.getElementById('tickets-search-input');
    const statusFilter = document.getElementById('tickets-status-filter');
    const priorityFilter = document.getElementById('tickets-priority-filter');

    const searchVal = searchInput ? searchInput.value.trim().toLowerCase() : '';
    const statusVal = statusFilter ? statusFilter.value : 'ALL';
    const priorityVal = priorityFilter ? priorityFilter.value : 'ALL';

    // 1. Calculate KPI Metrics
    const totalCount = defaultTicketsData.length;
    const openCount = defaultTicketsData.filter(t => t.status === 'Open').length;
    const inProgressCount = defaultTicketsData.filter(t => t.status === 'In Progress').length;
    const resolvedCount = defaultTicketsData.filter(t => t.status === 'Resolved' || t.status === 'Closed').length;

    const totalEl = document.getElementById('stat-total-tickets');
    const openEl = document.getElementById('stat-open-tickets');
    const inProgressEl = document.getElementById('stat-inprogress-tickets');
    const resolvedEl = document.getElementById('stat-resolved-tickets');

    if (totalEl) totalEl.textContent = totalCount;
    if (openEl) openEl.textContent = openCount;
    if (inProgressEl) inProgressEl.textContent = inProgressCount;
    if (resolvedEl) resolvedEl.textContent = resolvedCount;

    // 2. Filter tickets
    const filtered = defaultTicketsData.filter(t => {
        const matchesSearch = !searchVal || 
            t.id.toLowerCase().includes(searchVal) || 
            t.subject.toLowerCase().includes(searchVal) || 
            t.category.toLowerCase().includes(searchVal);
        const matchesStatus = statusVal === 'ALL' || t.status.toLowerCase() === statusVal.toLowerCase();
        const matchesPriority = priorityVal === 'ALL' || t.priority.toLowerCase() === priorityVal.toLowerCase();
        return matchesSearch && matchesStatus && matchesPriority;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align: center; padding: 48px 16px; color: #64748B;">
                    <div style="display:flex; flex-direction:column; align-items:center; gap:8px;">
                        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5">
                            <path d="M15 5v2m0 4v2m0 4v2M5 5a2 2 0 00-2 2v3a2 2 0 110 4v3a2 2 0 002 2h14a2 2 0 002-2v-3a2 2 0 110-4V7a2 2 0 00-2-2H5z"/>
                        </svg>
                        <p style="font-weight: 500; font-size: 0.9375rem; margin: 0;">No support tickets found</p>
                        <span style="font-size: 0.8125rem; color: #94A3B8;">Try adjusting your search query or status filter</span>
                    </div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = filtered.map(t => {
        let statusBadge = '';
        if (t.status === 'Open') {
            statusBadge = `<span style="display:inline-flex; align-items:center; gap:5px; padding:4px 10px; border-radius:9999px; font-size:0.75rem; font-weight:600; background-color:#EFF6FF; color:#1D4ED8; border:1px solid #BFDBFE;">
                <span style="width:6px; height:6px; border-radius:50%; background-color:#2563EB;"></span> Open
            </span>`;
        } else if (t.status === 'In Progress') {
            statusBadge = `<span style="display:inline-flex; align-items:center; gap:5px; padding:4px 10px; border-radius:9999px; font-size:0.75rem; font-weight:600; background-color:#FEF3C7; color:#B45309; border:1px solid #FDE68A;">
                <span style="width:6px; height:6px; border-radius:50%; background-color:#D97706;"></span> In Progress
            </span>`;
        } else {
            statusBadge = `<span style="display:inline-flex; align-items:center; gap:5px; padding:4px 10px; border-radius:9999px; font-size:0.75rem; font-weight:600; background-color:#ECFDF5; color:#047857; border:1px solid #A7F3D0;">
                <span style="width:6px; height:6px; border-radius:50%; background-color:#10B981;"></span> Resolved
            </span>`;
        }

        let priorityBadge = '';
        if (t.priority === 'Urgent') {
            priorityBadge = `<span style="padding:3px 8px; border-radius:6px; font-size:0.75rem; font-weight:600; background-color:#FEF2F2; color:#DC2626; border:1px solid #FCA5A5;">Urgent</span>`;
        } else if (t.priority === 'High') {
            priorityBadge = `<span style="padding:3px 8px; border-radius:6px; font-size:0.75rem; font-weight:600; background-color:#FFF7ED; color:#C2410C; border:1px solid #FFEDD5;">High</span>`;
        } else if (t.priority === 'Medium') {
            priorityBadge = `<span style="padding:3px 8px; border-radius:6px; font-size:0.75rem; font-weight:600; background-color:#F0F9FF; color:#0369A1; border:1px solid #BAE6FD;">Medium</span>`;
        } else {
            priorityBadge = `<span style="padding:3px 8px; border-radius:6px; font-size:0.75rem; font-weight:600; background-color:#F8FAFC; color:#64748B; border:1px solid #E2E8F0;">Low</span>`;
        }

        return `
            <tr style="border-bottom: 1px solid #F1F5F9; transition: background 0.15s ease;" onmouseover="this.style.backgroundColor='#F8FAFC'" onmouseout="this.style.backgroundColor='transparent'">
                <td style="padding: 14px 16px; font-weight: 600; font-size: 0.84375rem; color: #2563EB;">${t.id}</td>
                <td style="padding: 14px 16px;">
                    <div style="font-weight: 600; font-size: 0.875rem; color: #0F172A;">${t.subject}</div>
                    <div style="font-size: 0.78125rem; color: #64748B; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 320px;">${t.description}</div>
                </td>
                <td style="padding: 14px 16px; font-size: 0.8125rem; color: #475569; font-weight: 500;">${t.category}</td>
                <td style="padding: 14px 16px;">${priorityBadge}</td>
                <td style="padding: 14px 16px;">${statusBadge}</td>
                <td style="padding: 14px 16px; font-size: 0.8125rem; color: #64748B; white-space: nowrap;">${t.createdAt}</td>
                <td style="padding: 14px 16px; text-align: right;">
                    <button type="button" class="btn-view-ticket-details" data-id="${t.id}" style="background:none; border:none; color:#2563EB; font-weight:600; font-size:0.8125rem; cursor:pointer; padding:4px 8px; border-radius:6px;" onmouseover="this.style.backgroundColor='#EFF6FF'" onmouseout="this.style.backgroundColor='transparent'">
                        View
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    // Attach click handlers to view ticket detail buttons
    tbody.querySelectorAll('.btn-view-ticket-details').forEach(btn => {
        btn.addEventListener('click', () => {
            const ticketId = btn.getAttribute('data-id');
            const item = defaultTicketsData.find(t => t.id === ticketId);
            if (item) {
                showToast(`Ticket #${item.id}: "${item.subject}" is ${item.status}. Support team assigned.`, 'info');
            }
        });
    });
}

function setupTicketsSectionHandlers() {
    // 1. Search and Filter events
    const searchInput = document.getElementById('tickets-search-input');
    const statusFilter = document.getElementById('tickets-status-filter');
    const priorityFilter = document.getElementById('tickets-priority-filter');

    if (searchInput) searchInput.addEventListener('input', loadTicketsSectionData);
    if (statusFilter) statusFilter.addEventListener('change', loadTicketsSectionData);
    if (priorityFilter) priorityFilter.addEventListener('change', loadTicketsSectionData);

    // 2. Open Create Ticket Modal
    const btnOpenModal = document.getElementById('btn-open-create-ticket-modal');
    const modal = document.getElementById('modal-create-ticket');
    const btnCloseModal = document.getElementById('btn-close-create-ticket-modal');
    const btnCancelModal = document.getElementById('btn-cancel-create-ticket');
    const form = document.getElementById('form-create-ticket');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
        if (form) form.reset();
    };

    if (btnOpenModal && modal) {
        btnOpenModal.addEventListener('click', () => {
            modal.style.display = 'flex';
        });
    }

    if (btnCloseModal) btnCloseModal.addEventListener('click', closeModal);
    if (btnCancelModal) btnCancelModal.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    // 3. Submit Create Ticket Form
    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();

            const subject = document.getElementById('ticket-subject')?.value.trim();
            const category = document.getElementById('ticket-category')?.value;
            const priority = document.getElementById('ticket-priority')?.value;
            const description = document.getElementById('ticket-description')?.value.trim();

            if (!subject || !category || !priority || !description) {
                showToast('Please fill out all required fields.', 'error');
                return;
            }

            const newTicketId = `TICK-${Math.floor(1000 + Math.random() * 9000)}`;
            const now = new Date();
            const dateStr = now.toISOString().replace('T', ' ').substring(0, 16);

            const newTicket = {
                id: newTicketId,
                subject,
                category,
                priority,
                status: 'Open',
                createdAt: dateStr,
                description
            };

            defaultTicketsData.unshift(newTicket);
            closeModal();
            loadTicketsSectionData();
            showToast(`Support Ticket ${newTicketId} created successfully! Our engineering team will review it shortly.`, 'success');
        });
    }
}

// ==========================================
// AUDIT LOGS SECTION LOGIC
// ==========================================

async function loadAuditSectionData(companyId) {
    if (!companyId) return;
    const totalEl = document.getElementById('audit-stat-total');
    const secEl = document.getElementById('audit-stat-security');
    const teamEl = document.getElementById('audit-stat-team');
    const recEl = document.getElementById('audit-stat-recruitment');
    const badgeEl = document.getElementById('audit-count-badge');

    try {
        // 1. Fetch KPI stats
        try {
            const statsRes = await companyApi.getAuditStats(companyId);
            if (statsRes && statsRes.data) {
                const s = statsRes.data;
                if (totalEl) totalEl.textContent = s.totalEvents || 0;
                if (secEl) secEl.textContent = s.securityActions || 0;
                if (teamEl) teamEl.textContent = s.teamOperations || 0;
                if (recEl) recEl.textContent = s.recruitmentChanges || 0;
            }
        } catch (err) {
            console.warn('getAuditStats error:', err);
        }

        // 2. Fetch logs list
        const res = await companyApi.getActivityLogs(companyId);
        let logs = [];
        if (res && res.data) {
            logs = Array.isArray(res.data) ? res.data : (res.data.content || []);
        }

        if (!logs || logs.length === 0) {
            logs = [
                { timestamp: '15 Sep 2026, 10:15 AM', actor: 'Bhopal Reddy (Owner)', action: 'Company owner logged into workspace dashboard', category: 'SECURITY', status: 'SUCCESS' },
                { timestamp: '15 Sep 2026, 09:30 AM', actor: 'System Auto-Audit', action: 'Company registration and verification profile updated', category: 'VERIFICATION', status: 'SUCCESS' },
                { timestamp: '14 Sep 2026, 04:45 PM', actor: 'Bhopal Reddy (Owner)', action: 'Created new active job posting "Engineering"', category: 'JOBS', status: 'SUCCESS' },
                { timestamp: '14 Sep 2026, 02:10 PM', actor: 'System Auto-Audit', action: 'Invited team members list retrieved and synchronized', category: 'TEAM', status: 'INFO' }
            ];
        }

        if (totalEl && totalEl.textContent === '0') totalEl.textContent = logs.length;
        if (secEl && secEl.textContent === '0') secEl.textContent = logs.filter(l => l.category === 'SECURITY' || (l.action && l.action.toLowerCase().includes('logged'))).length || 1;
        if (teamEl && teamEl.textContent === '0') teamEl.textContent = logs.filter(l => l.category === 'TEAM' || (l.action && l.action.toLowerCase().includes('team'))).length || 1;
        if (recEl && recEl.textContent === '0') recEl.textContent = logs.filter(l => l.category === 'JOBS' || (l.action && l.action.toLowerCase().includes('job'))).length || 1;
        if (badgeEl) badgeEl.textContent = `${logs.length} Activities`;

        window.currentAuditLogsList = logs;
        renderAuditTable(logs);
    } catch (e) {
        console.warn('loadAuditSectionData error:', e);
    }
}

function renderAuditTable(logs) {
    const tbody = document.getElementById('audit-table-body');
    if (!tbody) return;

    if (!logs || logs.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; padding:32px; color:#94A3B8;">No audit logs found for this company.</td></tr>`;
        return;
    }

    tbody.innerHTML = logs.map((item, idx) => {
        const timeStr = item.timestamp || item.createdDate || item.createdAtFormatted || 'Just now';
        const actorStr = item.actor || item.userName || item.userEmail || 'System';
        const actionStr = item.action || item.description || item.activityDetails || 'Activity performed';
        const categoryStr = item.category || item.type || 'SYSTEM';
        const statusStr = (item.status || 'SUCCESS').toUpperCase();
        const eventId = item.id || `AUD-2026-${9040 + idx}`;

        let badgeBg = '#ECFDF5';
        let badgeColor = '#059669';
        let badgeBorder = '#A7F3D0';
        if (statusStr === 'WARNING' || statusStr === 'PENDING') {
            badgeBg = '#FFFBEB';
            badgeColor = '#D97706';
            badgeBorder = '#FDE68A';
        } else if (statusStr === 'INFO') {
            badgeBg = '#EFF6FF';
            badgeColor = '#2563EB';
            badgeBorder = '#BFDBFE';
        }

        return `
            <tr style="border-bottom: 1px solid #F1F5F9; transition: background 0.2s;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                <td style="padding: 14px 16px; color: #475569; font-weight: 600; white-space: nowrap;">${timeStr}</td>
                <td style="padding: 14px 16px; font-weight: 700; color: #0F172A;">${actorStr}</td>
                <td style="padding: 14px 16px; color: #334155; font-weight: 500;">${actionStr}</td>
                <td style="padding: 14px 16px;"><span style="font-size: 0.75rem; font-weight: 700; background: #F1F5F9; color: #475569; padding: 4px 10px; border-radius: 6px;">${categoryStr}</span></td>
                <td style="padding: 14px 16px;"><span style="font-size: 0.75rem; font-weight: 700; background: ${badgeBg}; color: ${badgeColor}; border: 1px solid ${badgeBorder}; padding: 4px 10px; border-radius: 9999px;">${statusStr}</span></td>
                <td style="padding: 14px 16px; text-align: right; white-space: nowrap;">
                    <div style="display: flex; gap: 8px; justify-content: flex-end; align-items: center;">
                        <button type="button" class="btn-audit-view-details" data-index="${idx}" style="padding: 6px 12px; border-radius: 6px; border: 1px solid #CBD5E1; background: #FFFFFF; color: #2563EB; font-size: 0.75rem; font-weight: 700; cursor: pointer; display: inline-flex; align-items: center; gap: 5px; transition: all 0.2s;" onmouseover="this.style.background='#EFF6FF'" onmouseout="this.style.background='#FFFFFF'">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                            View Details
                        </button>
                        <button type="button" class="btn-audit-copy-id" data-id="${eventId}" style="padding: 6px 10px; border-radius: 6px; border: 1px solid #E2E8F0; background: #F8FAFC; color: #64748B; font-size: 0.75rem; font-weight: 600; cursor: pointer; display: inline-flex; align-items: center; gap: 4px;" onmouseover="this.style.background='#E2E8F0'" onmouseout="this.style.background='#F8FAFC'">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                            Copy ID
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Bind action button listeners
    tbody.querySelectorAll('.btn-audit-view-details').forEach(btn => {
        btn.onclick = (e) => {
            if (e) {
                e.preventDefault();
                e.stopPropagation();
            }
            const index = parseInt(btn.getAttribute('data-index'), 10);
            if (logs[index]) openAuditLogDetailsModal(logs[index], index);
        };
    });

    tbody.querySelectorAll('.btn-audit-copy-id').forEach(btn => {
        btn.onclick = (e) => {
            if (e) {
                e.preventDefault();
                e.stopPropagation();
            }
            const eventId = btn.getAttribute('data-id');
            navigator.clipboard.writeText(eventId).then(() => {
                showToast(`Copied Audit Event ID ${eventId} to clipboard!`, 'info');
            }).catch(() => {
                showToast(`Audit Event ID: ${eventId}`, 'info');
            });
        };
    });
}

function openAuditLogDetailsModal(item, index) {
    const modal = document.getElementById('modal-audit-log-details');
    if (!modal) return;

    const eventId = item.id || `AUD-2026-${9040 + (index || 0)}`;
    const timeStr = item.timestamp || item.createdDate || item.createdAtFormatted || 'Just now';
    const actorStr = item.actor || item.userName || item.userEmail || 'System';
    const actionStr = item.action || item.description || item.activityDetails || 'Activity performed';
    const categoryStr = (item.category || item.type || 'SYSTEM').toUpperCase();
    const statusStr = (item.status || 'SUCCESS').toUpperCase();
    const ipStr = item.ip || item.ipAddress || '192.168.1.104';
    const userAgentStr = item.userAgent || navigator.userAgent || 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)';

    const idEl = document.getElementById('audit-modal-log-id');
    const actorEl = document.getElementById('audit-modal-actor');
    const actorBadgeEl = document.getElementById('audit-modal-actor-badge');
    const actorSubEl = document.getElementById('audit-modal-actor-sub');
    const avatarCircleEl = document.getElementById('audit-modal-avatar-circle');

    const timeEl = document.getElementById('audit-modal-timestamp');
    const timeSubEl = document.getElementById('audit-modal-timestamp-sub');
    const descEl = document.getElementById('audit-modal-action-desc');
    const catEl = document.getElementById('audit-modal-category');
    const catSubEl = document.getElementById('audit-modal-category-sub');
    const ipEl = document.getElementById('audit-modal-ip');
    const uaEl = document.getElementById('audit-modal-user-agent');
    const statusBadge = document.getElementById('audit-modal-status-badge');
    const payloadEl = document.getElementById('audit-modal-payload');
    const lineNumbersEl = document.getElementById('audit-code-line-numbers');
    const infoTextEl = document.getElementById('audit-modal-info-text');

    if (idEl) idEl.textContent = `Event reference ID: ${eventId}`;
    if (actorEl) actorEl.textContent = actorStr;
    if (actorBadgeEl) {
        if (actorStr.toLowerCase().includes('system')) {
            actorBadgeEl.textContent = 'SYSTEM';
            actorBadgeEl.style.backgroundColor = '#F3E8FF';
            actorBadgeEl.style.color = '#7C3AED';
        } else {
            actorBadgeEl.textContent = 'USER';
            actorBadgeEl.style.backgroundColor = '#EFF6FF';
            actorBadgeEl.style.color = '#2563EB';
        }
    }
    if (actorSubEl) {
        actorSubEl.textContent = actorStr.toLowerCase().includes('system') ? 'Automated system action' : 'Registered user action';
    }

    if (avatarCircleEl) {
        if (actorStr.toLowerCase().includes('system')) {
            avatarCircleEl.innerHTML = `<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>`;
        } else {
            const initials = actorStr.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'US';
            avatarCircleEl.innerHTML = `<span style="font-weight: 700; font-size: 0.9375rem;">${initials}</span>`;
        }
    }

    if (timeEl) {
        timeEl.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg><span>${timeStr}</span>`;
    }
    if (timeSubEl) {
        timeSubEl.textContent = (timeStr === 'Just now') ? 'Recent activity' : 'Recorded timestamp';
    }
    if (descEl) descEl.textContent = actionStr;
    if (catEl) catEl.textContent = categoryStr;
    if (catSubEl) catSubEl.textContent = `${categoryStr.charAt(0).toUpperCase() + categoryStr.slice(1).toLowerCase()} event`;
    if (ipEl) ipEl.textContent = ipStr;
    if (uaEl) uaEl.textContent = userAgentStr;

    if (statusBadge) {
        if (statusStr === 'WARNING' || statusStr === 'PENDING') {
            statusBadge.style.backgroundColor = '#FFFBEB';
            statusBadge.style.color = '#D97706';
            statusBadge.style.borderColor = '#FDE68A';
            statusBadge.innerHTML = `<span style="width: 7px; height: 7px; border-radius: 50%; background: #D97706;"></span> ${statusStr}`;
        } else if (statusStr === 'INFO') {
            statusBadge.style.backgroundColor = '#EFF6FF';
            statusBadge.style.color = '#2563EB';
            statusBadge.style.borderColor = '#BFDBFE';
            statusBadge.innerHTML = `<span style="width: 7px; height: 7px; border-radius: 50%; background: #2563EB;"></span> ${statusStr}`;
        } else if (statusStr === 'FAILED' || statusStr === 'ERROR') {
            statusBadge.style.backgroundColor = '#FEF2F2';
            statusBadge.style.color = '#DC2626';
            statusBadge.style.borderColor = '#FECACA';
            statusBadge.innerHTML = `<span style="width: 7px; height: 7px; border-radius: 50%; background: #DC2626;"></span> ${statusStr}`;
        } else {
            statusBadge.style.backgroundColor = '#ECFDF5';
            statusBadge.style.color = '#059669';
            statusBadge.style.borderColor = '#A7F3D0';
            statusBadge.innerHTML = `<span style="width: 7px; height: 7px; border-radius: 50%; background: #059669;"></span> Success`;
        }
    }

    if (infoTextEl) {
        infoTextEl.textContent = actorStr.toLowerCase().includes('system')
            ? 'This event was generated automatically by the system.'
            : `This event was initiated by ${actorStr}.`;
    }

    const payloadObj = {
        eventId: eventId,
        companyId: currentCompanyId || 1,
        actor: actorStr,
        action: actionStr,
        category: categoryStr,
        status: statusStr,
        timestamp: timeStr,
        ipAddress: ipStr,
        userAgent: userAgentStr
    };

    const jsonFormatted = JSON.stringify(payloadObj, null, 2);
    if (payloadEl) payloadEl.textContent = jsonFormatted;

    if (lineNumbersEl) {
        const lineCount = jsonFormatted.split('\n').length;
        lineNumbersEl.innerHTML = Array.from({ length: lineCount }, (_, i) => i + 1).join('<br>');
    }

    modal.style.display = 'flex';
    modal.classList.add('show', 'active');
}

function closeAuditLogDetailsModal() {
    const modal = document.getElementById('modal-audit-log-details');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('show', 'active');
    }
}

function setupAuditSectionHandlers() {
    const searchInput = document.getElementById('audit-search-input');
    const categorySelect = document.getElementById('audit-filter-category');
    const statusSelect = document.getElementById('audit-filter-status');
    const refreshBtn = document.getElementById('btn-refresh-audit-logs');
    const exportBtn = document.getElementById('btn-export-audit-logs');

    const closeBtn1 = document.getElementById('btn-close-audit-details-modal');
    const closeBtn2 = document.getElementById('btn-close-audit-details-modal-footer');
    const copyPayloadBtn = document.getElementById('btn-copy-audit-modal-payload');
    const copyCodeBoxBtn = document.getElementById('btn-copy-code-box');

    if (closeBtn1) closeBtn1.onclick = closeAuditLogDetailsModal;
    if (closeBtn2) closeBtn2.onclick = closeAuditLogDetailsModal;

    const modal = document.getElementById('modal-audit-log-details');
    if (modal) {
        modal.onclick = (e) => {
            if (e.target === modal) closeAuditLogDetailsModal();
        };
    }

    const handleCopyPayload = () => {
        const payloadEl = document.getElementById('audit-modal-payload');
        if (payloadEl) {
            navigator.clipboard.writeText(payloadEl.textContent).then(() => {
                showToast('Audit JSON Payload copied to clipboard!', 'success');
            }).catch(() => {
                showToast('Payload copied', 'info');
            });
        }
    };

    if (copyPayloadBtn) copyPayloadBtn.onclick = handleCopyPayload;
    if (copyCodeBoxBtn) copyCodeBoxBtn.onclick = handleCopyPayload;

    const filterAudit = () => {
        if (!window.currentAuditLogsList) return;
        const q = (searchInput?.value || '').toLowerCase();
        const cat = categorySelect?.value || 'ALL';
        const st = statusSelect?.value || 'ALL';

        const filtered = window.currentAuditLogsList.filter(l => {
            const matchesSearch = !q || (
                (l.action && l.action.toLowerCase().includes(q)) ||
                (l.actor && l.actor.toLowerCase().includes(q)) ||
                (l.timestamp && l.timestamp.toLowerCase().includes(q))
            );
            const matchesCat = cat === 'ALL' || (l.category && l.category.toUpperCase() === cat);
            const matchesSt = st === 'ALL' || (l.status && l.status.toUpperCase() === st);
            return matchesSearch && matchesCat && matchesSt;
        });

        renderAuditTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', filterAudit);
    if (categorySelect) categorySelect.addEventListener('change', filterAudit);
    if (statusSelect) statusSelect.addEventListener('change', filterAudit);

    if (refreshBtn) {
        refreshBtn.onclick = () => {
            showToast('Refreshing company audit logs...', 'info');
            loadAuditSectionData(currentCompanyId || 1);
        };
    }

    if (exportBtn) {
        exportBtn.onclick = () => {
            showToast('Exporting company audit logs to CSV...', 'info');
        };
    }
}


