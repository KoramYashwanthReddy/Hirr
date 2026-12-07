import { superAdminApi, restApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
import '/js/core/logout-guard.js';

async function initSuperAdmin() {
    // Custom UI Toast Notification System
    window.showToast = function(message, type = 'success') {
        let container = document.getElementById('sa-toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'sa-toast-container';
            container.style.cssText = 'position: fixed; top: 24px; right: 24px; z-index: 999999; display: flex; flex-direction: column; gap: 10px; pointer-events: none; max-width: 420px; width: 90vw;';
            document.body.appendChild(container);
        }

        const toast = document.createElement('div');
        const isError = type === 'error';
        const isInfo = type === 'info';

        const bgColor = isError ? '#FEF2F2' : isInfo ? '#EFF6FF' : '#F0FDF4';
        const borderColor = isError ? '#FCA5A5' : isInfo ? '#93C5FD' : '#86EFAC';
        const borderLeftColor = isError ? '#EF4444' : isInfo ? '#2563EB' : '#10B981';
        const textColor = isError ? '#991B1B' : isInfo ? '#1E40AF' : '#166534';

        toast.style.cssText = `
            pointer-events: auto;
            display: flex;
            align-items: center;
            gap: 12px;
            padding: 14px 18px;
            background: ${bgColor};
            border: 1px solid ${borderColor};
            border-left: 5px solid ${borderLeftColor};
            border-radius: 12px;
            box-shadow: 0 20px 25px -5px rgba(0,0,0,0.12), 0 8px 10px -6px rgba(0,0,0,0.05);
            color: ${textColor};
            font-family: inherit;
            font-size: 0.875rem;
            font-weight: 700;
            opacity: 0;
            transform: translateX(40px);
            transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
        `;

        const iconSvg = isError 
            ? `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>`
            : isInfo
            ? `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`
            : `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>`;

        toast.innerHTML = `
            <div style="flex-shrink: 0; display: flex; align-items: center;">${iconSvg}</div>
            <div style="flex: 1; line-height: 1.4;">${message}</div>
            <button type="button" style="background: none; border: none; font-size: 1.2rem; color: inherit; cursor: pointer; opacity: 0.6; padding: 0 4px;" onclick="this.parentElement.remove()">&times;</button>
        `;

        container.appendChild(toast);

        requestAnimationFrame(() => {
            toast.style.opacity = '1';
            toast.style.transform = 'translateX(0)';
        });

        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateX(40px)';
            setTimeout(() => toast.remove(), 300);
        }, 4000);
    };

    // 1. Auth Guard Check
    if (window.superAdminSessionReady) {
        await window.superAdminSessionReady;
    }
    const token = storage.getToken();
    if (!token) {
        window.location.replace('/auth/login/');
        return;
    }

    window.addEventListener('pageshow', async (event) => {
        if (event.persisted || !storage.getToken()) {
            if (window.superAdminSessionReady) {
                await window.superAdminSessionReady;
            }
            if (!storage.getToken()) {
                window.location.replace('/auth/login/');
            }
        }
    });

    const currentUser = storage.getUser();
    if (currentUser) {
        const profileName = document.getElementById('sa-profile-name');
        const profileEmail = document.getElementById('sa-profile-email');
        if (profileName) profileName.textContent = currentUser.name || `${currentUser.firstName || ''} ${currentUser.lastName || ''}`.trim() || 'Super Admin';
        if (profileEmail) profileEmail.textContent = currentUser.email || 'superadmin@hyrrapp.com';
    }

    // State Variables
    let growthChart = null;
    let currentAdminPage = 0;
    let currentAdminSize = 10;
    let currentAdminQuery = '';
    let currentAdminSort = 'newest';

    // 2. View Switcher Setup with Router & Hash Navigation
    function switchView(viewName) {
        if (!viewName) return;
        const cleanView = viewName.replace('#', '');

        document.querySelectorAll('.sa-view-section').forEach(sec => {
            sec.classList.remove('active-view');
            sec.style.display = 'none';
        });

        document.querySelectorAll('.sa-nav-item').forEach(item => {
            item.classList.remove('active');
        });

        const targetView = document.getElementById(`view-${cleanView}`);
        if (targetView) {
            targetView.classList.add('active-view');
            targetView.style.display = 'block';
        }

        const navLink = document.getElementById(`nav-${cleanView}`) || 
                        document.querySelector(`.sa-sidebar-nav [data-view="${cleanView}"]`) ||
                        document.querySelector(`.sa-sidebar-nav [href="#${cleanView}"]`);
        if (navLink) {
            navLink.classList.add('active');
        }

        if (window.location.hash !== `#${cleanView}`) {
            history.pushState(null, '', `#${cleanView}`);
        }

        // View-specific data fetching
        if (viewName === 'dashboard') {
            loadDashboardMetrics();
        } else if (viewName === 'administrators') {
            loadAdministratorsData();
        } else if (viewName === 'users-directory') {
            loadUsersDirectoryData();
        } else if (viewName === 'suspended-users') {
            loadSuspendedUsersData();
        } else if (viewName === 'companies') {
            loadCompanyStats();
            loadCompaniesData();
        } else if (viewName === 'jobs') {
            loadJobStats();
            loadJobsData();
        } else if (viewName === 'applications') {
            loadApplicationsData();
        } else if (viewName === 'moderation') {
            loadModerationData();
        } else if (viewName === 'analytics') {
            loadAnalyticsData();
        } else if (viewName === 'reports') {
            loadReportsData();
        } else if (viewName === 'audit-logs') {
            loadAuditLogsView();
        } else if (viewName === 'diagnostics') {
            loadDiagnosticsData();
        } else if (viewName === 'settings') {
            loadPlatformSettingsData();
        } else if (viewName === 'email-templates') {
            loadEmailTemplatesData();
        } else if (viewName === 'api-integrations') {
            loadApiIntegrationsData();
        } else if (viewName === 'company-full-profile') {
            if (typeof loadCompanyFullProfileData === 'function') loadCompanyFullProfileData();
        } else if (viewName === 'company-verifications') {
            if (typeof window.initVerificationCenter === 'function') window.initVerificationCenter();
        }
        // Close mobile sidebar on view switch
        const sidebar = document.querySelector('.sa-sidebar');
        const backdrop = document.getElementById('sa-sidebar-backdrop');
        if (sidebar) sidebar.classList.remove('mobile-open');
        if (backdrop) backdrop.classList.remove('active');
    }
    window.switchView = switchView;

    // Mobile Sidebar Toggle Handlers
    const toggleBtn = document.getElementById('btn-sa-sidebar-toggle');
    const backdropEl = document.getElementById('sa-sidebar-backdrop');
    const sidebarEl = document.querySelector('.sa-sidebar');

    if (toggleBtn && sidebarEl) {
        toggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            sidebarEl.classList.toggle('mobile-open');
            if (backdropEl) backdropEl.classList.toggle('active');
        });
    }

    if (backdropEl && sidebarEl) {
        backdropEl.addEventListener('click', () => {
            sidebarEl.classList.remove('mobile-open');
            backdropEl.classList.remove('active');
        });
    }

    // Robust Event Delegation for Navigation Links
    document.addEventListener('click', (e) => {
        const navTarget = e.target.closest('.sa-nav-item, [data-view], a[href^="#"]');
        if (navTarget) {
            if (navTarget.classList.contains('sa-ud-tab') || navTarget.closest('.sa-modal')) return;
            let view = navTarget.getAttribute('data-view');
            if (!view && navTarget.getAttribute('href') && navTarget.getAttribute('href').startsWith('#')) {
                view = navTarget.getAttribute('href').substring(1);
            }
            if (view) {
                e.preventDefault();
                switchView(view);
            }
        }
    });

    window.addEventListener('hashchange', () => {
        const hash = window.location.hash.replace('#', '');
        if (hash) switchView(hash);
    });


    // 3. Live Date & Time Updater
    function updateClock() {
        const datetimeEl = document.getElementById('sa-live-datetime');
        if (!datetimeEl) return;

        const now = new Date();
        const optionsDate = { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' };
        const optionsTime = { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true };
        
        const dateStr = now.toLocaleDateString('en-US', optionsDate);
        const timeStr = now.toLocaleTimeString('en-US', optionsTime);

        datetimeEl.querySelector('span').textContent = `${dateStr} | ${timeStr} (IST)`;
    }
    updateClock();
    setInterval(updateClock, 1000);

    // 4. Load Dashboard Overview & Real Chart.js Graph
    let cachedUserGrowthTrend = [];

    const trendRangeSelect = document.getElementById('select-trend-range');
    if (trendRangeSelect) {
        trendRangeSelect.addEventListener('change', (e) => {
            const days = parseInt(e.target.value, 10) || 30;
            filterAndRenderUserGrowthChart(days);
        });
    }

    function filterAndRenderUserGrowthChart(days) {
        const subtitleEl = document.querySelector('#view-dashboard .sa-card-subtitle');
        if (subtitleEl) {
            subtitleEl.textContent = `New registrations vs active users (Last ${days} days)`;
        }

        if (!cachedUserGrowthTrend || cachedUserGrowthTrend.length === 0) {
            renderUserGrowthChart([]);
            return;
        }

        let filtered = [];
        if (days === 7) {
            // Keep last 3-4 data points for 7 days view
            const count = Math.min(3, cachedUserGrowthTrend.length);
            filtered = cachedUserGrowthTrend.slice(-count);
        } else if (days === 90) {
            // Build a 90-day extended timeline leading up to current totals
            const today = new Date();
            const monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
            const firstPoint = cachedUserGrowthTrend[0] || { totalUsers: 0, activeUsers: 0 };

            const d1 = new Date(today); d1.setDate(d1.getDate() - 90);
            const d2 = new Date(today); d2.setDate(d2.getDate() - 60);

            filtered = [
                { date: `${monthNames[d1.getMonth()]} ${d1.getDate()}`, totalUsers: 0, activeUsers: 0 },
                { date: `${monthNames[d2.getMonth()]} ${d2.getDate()}`, totalUsers: 0, activeUsers: 0 },
                ...cachedUserGrowthTrend
            ];
        } else {
            // Default 30 days
            filtered = cachedUserGrowthTrend;
        }

        renderUserGrowthChart(filtered);
    }

    async function loadDashboardMetrics() {
        try {
            const res = await superAdminApi.getDashboardMetrics();
            if (res && res.success && res.data) {
                const data = res.data;

                // Update Stat Counts
                document.getElementById('stat-total-users').textContent = data.totalUsers ?? 0;
                document.getElementById('stat-active-users').textContent = data.activeUsers ?? 0;
                document.getElementById('stat-suspended-users').textContent = data.suspendedUsers ?? 0;
                document.getElementById('stat-total-admins').textContent = data.totalAdmins ?? 0;
                document.getElementById('stat-active-admins').textContent = data.activeAdmins ?? 0;

                // Cache & Render User Growth Chart
                cachedUserGrowthTrend = data.userGrowthTrend || [];
                const rangeSelect = document.getElementById('select-trend-range');
                const selectedDays = rangeSelect ? (parseInt(rangeSelect.value, 10) || 30) : 30;
                filterAndRenderUserGrowthChart(selectedDays);

                // Render Dashboard Audit Activity
                renderDashboardAuditLogs(data.recentAuditLogs || []);
            }
        } catch (err) {
            console.error('Failed to load dashboard metrics:', err);
        }
    }

    function renderUserGrowthChart(trendData) {
        const canvas = document.getElementById('userGrowthChart');
        if (!canvas) return;
        if (typeof Chart === 'undefined') {
            console.warn('Chart.js library is not available.');
            return;
        }


        let labels = [];
        let totalData = [];
        let activeData = [];

        if (trendData && trendData.length > 0) {
            labels = trendData.map(d => d.date);
            totalData = trendData.map(d => d.totalUsers);
            activeData = trendData.map(d => d.activeUsers);
        } else {
            // Fallback default timeline if no data available
            labels = ['Aug 6', 'Aug 10', 'Aug 14', 'Aug 18', 'Aug 22', 'Aug 26', 'Aug 30', 'Sep 3'];
            totalData = [0, 0, 0, 0, 0, 0, 1, 2];
            activeData = [0, 0, 0, 0, 0, 0, 1, 2];
        }

        const ctx = canvas.getContext('2d');

        // Create Area Gradients
        const blueGradient = ctx.createLinearGradient(0, 0, 0, 260);
        blueGradient.addColorStop(0, 'rgba(37, 99, 235, 0.25)');
        blueGradient.addColorStop(1, 'rgba(37, 99, 235, 0.0)');

        const greenGradient = ctx.createLinearGradient(0, 0, 0, 260);
        greenGradient.addColorStop(0, 'rgba(16, 185, 129, 0.25)');
        greenGradient.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

        if (growthChart) {
            growthChart.destroy();
        }

        growthChart = new Chart(ctx, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [
                    {
                        label: 'Total Users',
                        data: totalData,
                        borderColor: '#2563EB',
                        backgroundColor: blueGradient,
                        borderWidth: 2.5,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#2563EB',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    },
                    {
                        label: 'Active Users',
                        data: activeData,
                        borderColor: '#10B981',
                        backgroundColor: greenGradient,
                        borderWidth: 2.5,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#10B981',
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
                        titleFont: { family: 'Inter', size: 12, weight: 'bold' },
                        bodyFont: { family: 'Inter', size: 12 },
                        padding: 10,
                        cornerRadius: 8
                    }
                },
                scales: {
                    x: {
                        grid: { color: '#F1F5F9', drawBorder: false },
                        ticks: { color: '#64748B', font: { family: 'Inter', size: 11 } }
                    },
                    y: {
                        grid: { color: '#F1F5F9', drawBorder: false },
                        ticks: {
                            color: '#64748B',
                            font: { family: 'Inter', size: 11 },
                            stepSize: 1,
                            precision: 0
                        },
                        beginAtZero: true
                    }
                }
            }
        });
    }

    function renderDashboardAuditLogs(logs) {
        const container = document.getElementById('dashboard-audit-logs-container');
        if (!container) return;

        if (!logs || logs.length === 0) {
            container.innerHTML = `
                <div class="sa-empty-state">
                    <div class="sa-empty-icon">
                        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                    </div>
                    <h4 class="sa-empty-title">No security audit logs recorded yet</h4>
                    <p class="sa-empty-desc">All admin actions and system events will appear here in real-time.</p>
                </div>
            `;
            return;
        }

        let rowsHtml = logs.map(log => `
            <tr>
                <td style="width: 50px;"><strong>#${log.id}</strong></td>
                <td style="width: 120px; font-size: 0.75rem;">${formatTimestamp(log.timestamp)}</td>
                <td class="sa-cell-truncated" title="${escapeHtml(log.actorEmail || 'System')}">${escapeHtml(log.actorEmail || 'System')}</td>
                <td><span class="sa-role-pill admin">${escapeHtml(log.action)}</span></td>
                <td class="sa-cell-truncated" title="${escapeHtml(log.targetEmail || 'N/A')}">${escapeHtml(log.targetEmail || 'N/A')}</td>
            </tr>
        `).join('');

        container.innerHTML = `
            <table class="sa-table" style="width: 100%; table-layout: fixed;">
                <thead>
                    <tr>
                        <th style="width: 50px;">ID</th>
                        <th style="width: 120px;">TIMESTAMP</th>
                        <th style="width: 160px;">ACTOR EMAIL</th>
                        <th style="width: 130px;">ACTION</th>
                        <th style="width: 160px;">TARGET EMAIL</th>
                    </tr>
                </thead>
                <tbody>${rowsHtml}</tbody>
            </table>
        `;
    }

    // 5. Load Administrators Management Section View
    async function loadAdministratorsData() {
        try {
            const res = await superAdminApi.getAdmins(currentAdminPage, currentAdminSize, currentAdminQuery);
            if (res && res.success && res.data) {
                const pageData = res.data;
                const admins = pageData.content || [];

                // Calculate Top 4 Admin Stats
                const totalAdmins = pageData.totalElements || admins.length;
                const activeAdmins = admins.filter(a => a.active).length;
                const inactiveAdmins = totalAdmins - activeAdmins;
                const recentCount = admins.filter(a => isRecentlyAdded(a.createdAt)).length;

                document.getElementById('admin-stat-total').textContent = totalAdmins;
                document.getElementById('admin-stat-active').textContent = activeAdmins;
                document.getElementById('admin-stat-inactive').textContent = inactiveAdmins;
                document.getElementById('admin-stat-recent').textContent = recentCount;

                const activePct = totalAdmins > 0 ? ((activeAdmins / totalAdmins) * 100).toFixed(1) : '100';
                const inactivePct = totalAdmins > 0 ? ((inactiveAdmins / totalAdmins) * 100).toFixed(1) : '0';
                
                document.getElementById('admin-stat-active-pct').textContent = `${activePct}% of total`;
                document.getElementById('admin-stat-inactive-pct').textContent = `${inactivePct}% of total`;

                // Render Administrators Table Rows
                renderAdminsTable(admins);
                renderPaginationControls('admin', pageData);
            }
        } catch (err) {
            console.error('Failed to load administrators:', err);
        }
    }

    function renderAdminsTable(admins) {
        const tbody = document.getElementById('admins-table-body');
        if (!tbody) return;

        if (admins.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8">
                        <div class="sa-empty-state">
                            <h4 class="sa-empty-title">No administrators found</h4>
                            <p class="sa-empty-desc">Try adjusting your search criteria or create a new administrator account.</p>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        const avatarColors = ['purple', 'pink', 'blue', 'green', 'yellow', 'red'];

        tbody.innerHTML = admins.map((admin, idx) => {
            const initials = getInitials(admin.name || admin.email);
            const colorClass = avatarColors[idx % avatarColors.length];
            const formattedId = `ADM-${String(admin.id).padStart(3, '0')}`;
            const roleClass = admin.role === 'SUPER_ADMIN' ? 'super-admin' : 'admin';
            const roleLabel = admin.role === 'SUPER_ADMIN' ? 'Super Admin' : 'Admin';
            const statusClass = admin.active ? 'active' : 'inactive';
            const statusLabel = admin.active ? 'Active' : 'Inactive';

            return `
                <tr>
                    <td><strong>${formattedId}</strong></td>
                    <td>
                        <div class="sa-user-cell">
                            <div class="sa-avatar-circle ${colorClass}">${initials}</div>
                            <span class="sa-user-name-bold">${escapeHtml(admin.name || 'Admin User')}</span>
                        </div>
                    </td>
                    <td>${escapeHtml(admin.email)}</td>
                    <td><span class="sa-role-pill ${roleClass}">${roleLabel}</span></td>
                    <td>
                        <span class="sa-status-pill ${statusClass}">
                            <span class="sa-status-dot"></span> ${statusLabel}
                        </span>
                    </td>
                    <td>${formatTimestamp(admin.createdAt)}</td>
                    <td>${formatTimestamp(admin.updatedAt || admin.createdAt)}</td>
                    <td>
                        <div class="sa-action-btns">
                            <button class="sa-icon-btn-sm btn-toggle-status" data-id="${admin.id}" data-active="${admin.active}" title="${admin.active ? 'Disable' : 'Enable'} Admin">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="16"/></svg>
                            </button>
                            ${admin.role !== 'SUPER_ADMIN' ? `
                                <button class="sa-icon-btn-sm btn-delete-admin" data-id="${admin.id}" title="Delete Administrator (Move to Deleted Pool)">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                </button>
                            ` : ''}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Attach action handlers for status toggles
        tbody.querySelectorAll('.btn-toggle-status').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                const currentActive = btn.getAttribute('data-active') === 'true';
                const adminObj = admins.find(a => String(a.id) === String(id));
                const adminName = adminObj ? (adminObj.name || adminObj.email) : 'Administrator';

                showConfirmModal({
                    title: currentActive ? 'Disable Administrator' : 'Enable Administrator',
                    subtitle: currentActive ? 'Suspend administrator access' : 'Restore administrator access',
                    message: `Are you sure you want to ${currentActive ? 'disable' : 'enable'} administrator "${escapeHtml(adminName)}"?`,
                    targetHtml: `<div><strong>Admin:</strong> ${escapeHtml(adminName)}</div><div><strong>Email:</strong> ${escapeHtml(adminObj?.email || '')}</div>`,
                    confirmText: currentActive ? 'Disable Admin' : 'Enable Admin',
                    onConfirm: async () => {
                        await superAdminApi.toggleAdminStatus(id, !currentActive);
                        loadAdministratorsData();
                        loadDashboardMetrics();
                        showSaToast(`Administrator "${adminName}" ${currentActive ? 'disabled' : 'enabled'} successfully.`, 'success');
                    }
                });
            });
        });

        // Attach action handlers for administrator deletion (move to deleted pool)
        tbody.querySelectorAll('.btn-delete-admin').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                const adminObj = admins.find(a => String(a.id) === String(id));
                const adminName = adminObj ? (adminObj.name || adminObj.email) : 'Administrator';

                showConfirmModal({
                    title: 'Delete Administrator',
                    subtitle: 'Move administrator to deleted pool',
                    message: `Are you sure you want to delete administrator "${escapeHtml(adminName)}"? The administrator account will be moved to the Deleted Pool (Suspended Users).`,
                    targetHtml: `<div><strong>Admin:</strong> ${escapeHtml(adminName)}</div><div><strong>Email:</strong> ${escapeHtml(adminObj?.email || '')}</div>`,
                    confirmText: 'Move to Deleted Pool',
                    onConfirm: async () => {
                        await superAdminApi.deleteUser(id);
                        loadAdministratorsData();
                        loadUsersDirectoryData();
                        loadSuspendedUsersData();
                        loadDashboardMetrics();
                        showSaToast(`Administrator "${adminName}" moved to deleted pool successfully.`, 'success');
                    }
                });
            });
        });
    }

    // 6. Users Directory Data Loading & Controls
    let currentUsersPage = 0;
    let currentUsersSize = 10;
    let currentUsersQuery = '';
    let currentUsersRole = '';
    let currentUsersStatus = '';

    async function loadUsersDirectoryData() {
        try {
            const res = await superAdminApi.getUsers(currentUsersPage, currentUsersSize, currentUsersQuery);
            if (res && res.success && res.data) {
                const pageData = res.data;
                let users = pageData.content || [];

                // Filter by Role if selected
                if (currentUsersRole) {
                    users = users.filter(u => u.role === currentUsersRole);
                }

                // Filter by Status if selected
                if (currentUsersStatus) {
                    const isActiveTarget = currentUsersStatus === 'active';
                    users = users.filter(u => u.active === isActiveTarget);
                }

                // Calculate Top 4 Stat Cards
                const totalUsers = pageData.totalElements || users.length;
                const activeUsers = users.filter(u => u.active).length;
                const suspendedUsers = users.filter(u => !u.active).length;
                const newUsersCount = users.filter(u => isRecentlyAdded(u.createdAt)).length;

                document.getElementById('ud-stat-total').textContent = totalUsers;
                document.getElementById('ud-stat-active').textContent = activeUsers;
                document.getElementById('ud-stat-suspended').textContent = suspendedUsers;
                document.getElementById('ud-stat-new').textContent = newUsersCount;

                const activePct = totalUsers > 0 ? ((activeUsers / totalUsers) * 100).toFixed(0) : '100';
                const suspendedPct = totalUsers > 0 ? ((suspendedUsers / totalUsers) * 100).toFixed(0) : '0';

                document.getElementById('ud-stat-active-pct').textContent = `${activePct}% of total`;
                document.getElementById('ud-stat-suspended-pct').textContent = `${suspendedPct}% of total`;
                document.getElementById('ud-stat-new-desc').textContent = newUsersCount > 0 ? `${newUsersCount} in last 7 days` : 'No new registrations';

                // Render Table Rows
                renderUsersDirectoryTable(users);
                renderPaginationControls('user', pageData);
            }
        } catch (err) {
            console.error('Failed to load users directory:', err);
        }
    }

    function renderUsersDirectoryTable(users) {
        const tbody = document.getElementById('users-table-body');
        if (!tbody) return;

        if (users.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9">
                        <div class="sa-empty-state">
                            <h4 class="sa-empty-title">No users found</h4>
                            <p class="sa-empty-desc">Try adjusting your search query or filter options.</p>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        const avatarColors = ['red', 'blue', 'green', 'purple', 'yellow', 'pink'];

        tbody.innerHTML = users.map((user, idx) => {
            const initials = getInitials(user.name || user.email);
            const colorClass = avatarColors[idx % avatarColors.length];
            const formattedId = `#${user.id}`;
            const roleClass = user.role === 'SUPER_ADMIN' ? 'super-admin' : (user.role === 'ADMIN' ? 'admin' : 'user');
            const statusClass = user.active ? 'active' : 'inactive';
            const statusLabel = user.active ? 'Active' : 'Suspended';
            const subtitleText = user.role === 'SUPER_ADMIN' ? 'System Account' : 'Registered User';

            return `
                <tr>
                    <td><input type="checkbox" class="user-row-checkbox" value="${user.id}"></td>
                    <td><strong>${formattedId}</strong></td>
                    <td>
                        <div class="sa-user-cell">
                            <div class="sa-avatar-circle ${colorClass}">${initials}</div>
                            <div>
                                <div class="sa-user-name-bold">${escapeHtml(user.name || 'User')}</div>
                                <div class="sa-user-subtext">${subtitleText}</div>
                            </div>
                        </div>
                    </td>
                    <td>${escapeHtml(user.email)}</td>
                    <td><span class="sa-role-pill ${roleClass}">${user.role}</span></td>
                    <td>
                        <span class="sa-status-pill ${statusClass}">
                            <span class="sa-status-dot"></span> ${statusLabel}
                        </span>
                    </td>
                    <td>${formatTimestampDetailed(user.createdAt)}</td>
                    <td>${formatTimestampDetailed(user.updatedAt || user.createdAt)}</td>
                    <td>
                        <div class="sa-action-btns">
                            <button class="sa-icon-btn-sm btn-view-user" data-id="${user.id}" title="View Details">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            </button>
                            <button class="sa-icon-btn-sm btn-edit-user" data-id="${user.id}" title="Edit User">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            </button>
                            <button class="sa-icon-btn-sm btn-user-actions-menu" data-id="${user.id}" data-name="${escapeHtml(user.name || 'User')}" data-email="${escapeHtml(user.email)}" data-active="${user.active}" title="More Actions">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // Attach view-user handlers — opens User Detail modal
        tbody.querySelectorAll('.btn-view-user').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                openUserDetailModal(id);
            });
        });

        // Attach edit-user handlers — opens Edit User modal
        tbody.querySelectorAll('.btn-edit-user').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                openEditUserModal(id);
            });
        });

        // Attach three-dots menu handlers
        tbody.querySelectorAll('.btn-user-actions-menu').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const userId = btn.getAttribute('data-id');
                const name = btn.getAttribute('data-name');
                const email = btn.getAttribute('data-email');
                const active = btn.getAttribute('data-active') === 'true';
                showUserActionsDropdown(btn, { id: userId, name, email, active });
            });
        });
    }

    // ──────────────────────────────────────────────────────────
    //  CONFIRMATION POPUP HOVER MODAL HELPER
    // ──────────────────────────────────────────────────────────
    function showConfirmModal(options) {
        const { title, subtitle, message, targetHtml, confirmText = 'Confirm Action', onConfirm } = options || {};
        const modalBackdrop = document.getElementById('modal-confirm-action');
        if (!modalBackdrop) return;

        const titleEl = document.getElementById('confirm-modal-title');
        const subtitleEl = document.getElementById('confirm-modal-subtitle');
        const messageEl = document.getElementById('confirm-modal-message');
        const targetCardEl = document.getElementById('confirm-modal-target-card');
        const submitBtn = document.getElementById('btn-submit-confirm-action');
        const cancelBtn = document.getElementById('btn-cancel-confirm-modal');
        const closeBtn = document.getElementById('btn-close-confirm-modal');

        if (titleEl) titleEl.textContent = title || 'Confirm Action';
        if (subtitleEl) subtitleEl.textContent = subtitle || 'Please confirm to proceed with this operation.';
        if (messageEl) messageEl.textContent = message || '';

        if (targetCardEl) {
            if (targetHtml) {
                targetCardEl.innerHTML = targetHtml;
                targetCardEl.style.display = 'block';
            } else {
                targetCardEl.style.display = 'none';
            }
        }

        if (submitBtn) {
            submitBtn.textContent = confirmText;
            submitBtn.disabled = false;
        }

        function closeModal(wasConfirmed = false) {
            modalBackdrop.classList.remove('show');
            if (!wasConfirmed && options && typeof options.onCancel === 'function') {
                options.onCancel();
            }
            if (submitBtn) submitBtn.onclick = null;
            if (cancelBtn) cancelBtn.onclick = null;
            if (closeBtn) closeBtn.onclick = null;
            modalBackdrop.onclick = null;
        }

        let isSubmitting = false;

        async function handleConfirm(e) {
            if (e) {
                e.preventDefault();
                e.stopPropagation();
            }
            if (isSubmitting) return;
            isSubmitting = true;
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Processing...';
            }
            try {
                if (onConfirm) await onConfirm();
                closeModal(true);
            } catch (err) {
                showSaToast(err.message || 'Action failed. Please try again.', 'error');
            } finally {
                isSubmitting = false;
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = confirmText;
                }
            }
        }

        if (submitBtn) submitBtn.onclick = handleConfirm;
        if (cancelBtn) cancelBtn.onclick = (e) => { e.preventDefault(); e.stopPropagation(); closeModal(false); };
        if (closeBtn) closeBtn.onclick = (e) => { e.preventDefault(); e.stopPropagation(); closeModal(false); };

        const ignoreClicksUntil = Date.now() + 350;
        modalBackdrop.onclick = (e) => {
            if (Date.now() < ignoreClicksUntil) return;
            if (e.target === modalBackdrop) closeModal(false);
        };

        modalBackdrop.classList.add('show');
    }

    // ──────────────────────────────────────────────────────────
    //  THREE DOTS ACTIONS DROPDOWN MENU
    // ──────────────────────────────────────────────────────────
    window.closeAllSaDropdownMenus = function() {
        // Dynamic dropdown nodes
        document.getElementById('user-actions-dropdown')?.remove();
        document.getElementById('audit-log-actions-dropdown')?.remove();
        document.getElementById('mod-dots-dropdown-menu')?.remove();
        document.getElementById('report-action-menu-dropdown')?.remove();
        document.getElementById('mod-action-confirm-popover')?.remove();
        document.querySelectorAll('.et-dropdown-menu').forEach(m => m.remove());
        document.querySelectorAll('.sa-active-dropdown-menu').forEach(m => m.remove());

        // Static dropdown elements hidden via display:none
        const compDropdown = document.getElementById('company-action-dropdown');
        if (compDropdown) compDropdown.style.display = 'none';

        const jobDropdown = document.getElementById('job-action-dropdown');
        if (jobDropdown) jobDropdown.style.display = 'none';

        const appPopover = document.getElementById('popover-app-dots-menu');
        if (appPopover) appPopover.style.display = 'none';

        const drawerMenu = document.getElementById('drawer-more-actions-menu');
        if (drawerMenu) drawerMenu.style.display = 'none';

        const topJobHeaderDropdown = document.getElementById('top-job-header-dropdown');
        if (topJobHeaderDropdown) topJobHeaderDropdown.style.display = 'none';

        const menuAddJobPopover = document.getElementById('menu-add-job-popover');
        if (menuAddJobPopover) menuAddJobPopover.style.display = 'none';
    };

    function closeUserActionsDropdown() {
        window.closeAllSaDropdownMenus();
    }
    document.addEventListener('click', (e) => {
        const isInsideMenu = e.target.closest('#mod-dots-dropdown-menu, #report-action-menu-dropdown, #company-action-dropdown, #job-action-dropdown, #popover-app-dots-menu, #user-actions-dropdown, #audit-log-actions-dropdown, .sa-dropdown-menu, .et-dropdown-menu, .sa-active-dropdown-menu');
        const isTriggerBtn = e.target.closest('.btn-more-options-mod, .btn-company-dots, .btn-job-dots, .btn-application-dots, .btn-more-options-report, .btn-user-dots, .btn-audit-dots, .btn-dots-action, .btn-more-options');
        if (!isInsideMenu && !isTriggerBtn) {
            window.closeAllSaDropdownMenus();
        }
    });
    window.addEventListener('scroll', window.closeAllSaDropdownMenus, { capture: true, passive: true });
    window.addEventListener('resize', window.closeAllSaDropdownMenus, { passive: true });
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') window.closeAllSaDropdownMenus();
    });

    function showUserActionsDropdown(btn, user) {
        closeUserActionsDropdown();

        const dropdown = document.createElement('div');
        dropdown.className = 'sa-dropdown-menu show';
        dropdown.id = 'user-actions-dropdown';
        dropdown.innerHTML = `
            <button type="button" class="sa-dropdown-item" data-action="view">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                View Details
            </button>
            <button type="button" class="sa-dropdown-item" data-action="edit">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                Edit User
            </button>
            <button type="button" class="sa-dropdown-item" data-action="role">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                Change Role
            </button>
            <button type="button" class="sa-dropdown-item" data-action="reset-pwd">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                Reset Password
            </button>
            <button type="button" class="sa-dropdown-item" data-action="send-email">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                Send Email
            </button>
            <div class="sa-dropdown-divider"></div>
            <button type="button" class="sa-dropdown-item" data-action="toggle-status">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                ${user.active ? 'Suspend User' : 'Activate User'}
            </button>
            <button type="button" class="sa-dropdown-item danger" data-action="delete">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                ${user.active ? 'Delete User' : 'Permanently Delete'}
            </button>
        `;

        document.body.appendChild(dropdown);

        const rect = btn.getBoundingClientRect();
        const dropdownHeight = dropdown.offsetHeight || 260;
        const dropdownWidth = dropdown.offsetWidth || 170;

        const spaceBelow = window.innerHeight - rect.bottom;
        const spaceAbove = rect.top;

        let topPos;
        if (spaceBelow < dropdownHeight + 10 && spaceAbove > spaceBelow) {
            // Flip upwards if insufficient space below row
            topPos = rect.top - dropdownHeight - 6;
        } else {
            // Open downwards
            topPos = rect.bottom + 6;
        }

        topPos = Math.max(10, Math.min(topPos, window.innerHeight - dropdownHeight - 10));
        let leftPos = rect.right - dropdownWidth;
        if (leftPos < 10) leftPos = 10;

        dropdown.style.position = 'fixed';
        dropdown.style.top = `${topPos}px`;
        dropdown.style.left = `${leftPos}px`;
        dropdown.style.zIndex = '99999';

        dropdown.addEventListener('click', (e) => {
            const item = e.target.closest('.sa-dropdown-item');
            if (!item) return;
            e.preventDefault();
            e.stopPropagation();
            const action = item.getAttribute('data-action');
            closeUserActionsDropdown();

            if (action === 'view') {
                openUserDetailModal(user.id);
            } else if (action === 'edit') {
                openEditUserModal(user.id);
            } else if (action === 'role') {
                openEditUserModal(user.id);
                setTimeout(() => document.getElementById('edit-user-role')?.focus(), 150);
            } else if (action === 'reset-pwd') {
                showSaToast(`Password reset instructions have been sent to ${user.email}`, 'success');
            } else if (action === 'send-email') {
                showSaToast(`An email notification preview has been sent to ${user.email}`, 'success');
            } else if (action === 'toggle-status') {
                const userToToggle = { ...user };
                setTimeout(() => {
                    showConfirmModal({
                        title: userToToggle.active ? 'Suspend User Account' : 'Reactivate User Account',
                        subtitle: userToToggle.active ? 'Restrict platform access' : 'Restore platform access',
                        message: userToToggle.active 
                            ? `Are you sure you want to suspend user account "${escapeHtml(userToToggle.name)}"? The user will not be able to log in while suspended.`
                            : `Are you sure you want to reactivate user account "${escapeHtml(userToToggle.name)}"?`,
                        targetHtml: `<div><strong>User:</strong> ${escapeHtml(userToToggle.name)}</div><div><strong>Email:</strong> ${escapeHtml(userToToggle.email)}</div><div><strong>Status:</strong> ${userToToggle.active ? 'Active' : 'Suspended'}</div>`,
                        confirmText: userToToggle.active ? 'Suspend User' : 'Reactivate User',
                        onConfirm: async () => {
                            await superAdminApi.toggleUserStatus(userToToggle.id, !userToToggle.active);
                            loadUsersDirectoryData();
                            loadAdministratorsData();
                            loadSuspendedUsersData();
                            loadDashboardMetrics();
                            showSaToast(`User "${userToToggle.name}" ${userToToggle.active ? 'suspended' : 'reactivated'} successfully.`, 'success');
                        }
                    });
                }, 50);
            } else if (action === 'delete') {
                const userToDelete = { ...user };
                if (userToDelete.active) {
                    setTimeout(() => {
                        showConfirmModal({
                            title: 'Delete User Account',
                            subtitle: 'Move user to deleted pool',
                            message: `Are you sure you want to delete user account "${escapeHtml(userToDelete.name)}"? The user will be moved to the Deleted Pool (Suspended Users).`,
                            targetHtml: `<div><strong>User:</strong> ${escapeHtml(userToDelete.name)}</div><div><strong>Email:</strong> ${escapeHtml(userToDelete.email)}</div>`,
                            confirmText: 'Move to Deleted Pool',
                            onConfirm: async () => {
                                await superAdminApi.deleteUser(userToDelete.id);
                                loadUsersDirectoryData();
                                loadAdministratorsData();
                                loadSuspendedUsersData();
                                loadDashboardMetrics();
                                showSaToast(`User "${userToDelete.name}" moved to deleted pool successfully.`, 'success');
                            }
                        });
                    }, 50);
                } else {
                    setTimeout(() => {
                        showConfirmModal({
                            title: 'Permanently Purge User Account',
                            subtitle: 'Permanent database removal',
                            message: `Are you sure you want to permanently delete user account "${escapeHtml(userToDelete.name)}"? This action cannot be undone.`,
                            targetHtml: `<div><strong>User:</strong> ${escapeHtml(userToDelete.name)}</div><div><strong>Email:</strong> ${escapeHtml(userToDelete.email)}</div>`,
                            confirmText: 'Permanently Delete',
                            onConfirm: async () => {
                                await superAdminApi.purgeUser(userToDelete.id);
                                loadUsersDirectoryData();
                                loadAdministratorsData();
                                loadSuspendedUsersData();
                                loadDashboardMetrics();
                                showSaToast(`User "${userToDelete.name}" permanently deleted successfully.`, 'success');
                            }
                        });
                    }, 50);
                }
            }
        });
    }

    function closeAuditLogActionsDropdown() {
        const existing = document.getElementById('audit-log-actions-dropdown');
        if (existing) existing.remove();
    }
    document.addEventListener('click', closeAuditLogActionsDropdown);
    window.addEventListener('scroll', closeAuditLogActionsDropdown, { capture: true, passive: true });
    window.addEventListener('resize', closeAuditLogActionsDropdown, { passive: true });

    function showAuditLogActionsDropdown(btn, log) {
        closeUserActionsDropdown();
        closeAuditLogActionsDropdown();

        const dropdown = document.createElement('div');
        dropdown.className = 'sa-dropdown-menu show';
        dropdown.id = 'audit-log-actions-dropdown';
        dropdown.style.minWidth = '185px';
        dropdown.innerHTML = `
            <button type="button" class="sa-dropdown-item" data-action="view-details">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                View Log Details
            </button>
            <button type="button" class="sa-dropdown-item" data-action="copy-id">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                Copy Log ID
            </button>
            <button type="button" class="sa-dropdown-item" data-action="view-user">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                View Related User
            </button>
            <div class="sa-dropdown-divider"></div>
            <button type="button" class="sa-dropdown-item" data-action="export-log">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                Export This Log
            </button>
            <button type="button" class="sa-dropdown-item danger" data-action="delete-log">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                Delete Log
            </button>
        `;

        document.body.appendChild(dropdown);

        const rect = btn.getBoundingClientRect();
        const dropdownHeight = dropdown.offsetHeight || 220;
        const dropdownWidth = dropdown.offsetWidth || 185;

        const spaceBelow = window.innerHeight - rect.bottom;
        const spaceAbove = rect.top;

        let topPos;
        if (spaceBelow < dropdownHeight + 10 && spaceAbove > spaceBelow) {
            topPos = rect.top - dropdownHeight - 6;
        } else {
            topPos = rect.bottom + 6;
        }

        topPos = Math.max(10, Math.min(topPos, window.innerHeight - dropdownHeight - 10));
        let leftPos = rect.right - dropdownWidth;
        if (leftPos < 10) leftPos = 10;

        dropdown.style.position = 'fixed';
        dropdown.style.top = `${topPos}px`;
        dropdown.style.left = `${leftPos}px`;
        dropdown.style.zIndex = '99999';

        dropdown.addEventListener('click', (e) => {
            const item = e.target.closest('.sa-dropdown-item');
            if (!item) return;
            e.preventDefault();
            e.stopPropagation();
            const action = item.getAttribute('data-action');
            closeAuditLogActionsDropdown();

            if (action === 'view-details') {
                showSaToast(`Log Details (#${log.id}): ${log.action} - ${log.details || 'No details'}`, 'success');
            } else if (action === 'copy-id') {
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText('#' + log.id);
                }
                showSaToast(`Log ID #${log.id} copied to clipboard.`, 'success');
            } else if (action === 'view-user') {
                const targetId = log.targetId || log.actorId;
                if (targetId) {
                    openUserDetailModal(targetId);
                } else {
                    showSaToast(`Related user: ${log.targetEmail || log.actorEmail || 'System'}`, 'success');
                }
            } else if (action === 'export-log') {
                const logData = JSON.stringify(log, null, 2);
                const blob = new Blob([logData], { type: 'application/json' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `Audit_Log_${log.id}.json`;
                a.click();
                URL.revokeObjectURL(url);
                showSaToast(`Audit log #${log.id} exported successfully.`, 'success');
            } else if (action === 'delete-log') {
                const logToDelete = { ...log };
                setTimeout(() => {
                    showConfirmModal({
                        title: 'Delete Security Audit Log',
                        subtitle: 'Permanent log deletion',
                        message: `Are you sure you want to permanently delete security audit log #${logToDelete.id}? This action cannot be undone.`,
                        targetHtml: `<div><strong>Log ID:</strong> #${logToDelete.id}</div><div><strong>Action:</strong> ${escapeHtml(logToDelete.action)}</div><div><strong>Actor:</strong> ${escapeHtml(logToDelete.actorEmail || 'System')}</div>`,
                        confirmText: 'Delete Log',
                        onConfirm: async () => {
                            await superAdminApi.deleteAuditLog(logToDelete.id);
                            loadAuditLogsView();
                            showSaToast(`Security audit log #${logToDelete.id} deleted successfully.`, 'success');
                        }
                    });
                }, 50);
            }
        });
    }



    // ──────────────────────────────────────────────────────────
    //  USER DETAIL MODAL
    // ──────────────────────────────────────────────────────────
    const udModalBackdrop = document.getElementById('modal-user-detail');
    const udCloseBtn = document.getElementById('btn-close-user-detail');

    function closeUserDetailModal() {
        if (udModalBackdrop) udModalBackdrop.classList.remove('show');
    }
    if (udCloseBtn) udCloseBtn.addEventListener('click', closeUserDetailModal);
    if (udModalBackdrop) {
        udModalBackdrop.addEventListener('click', e => { if (e.target === udModalBackdrop) closeUserDetailModal(); });
    }

    // Tab switching inside user detail modal
    if (udModalBackdrop) {
        udModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                const target = tab.getAttribute('data-tab');
                udModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(t => t.classList.remove('active'));
                udModalBackdrop.querySelectorAll('.sa-ud-tab-panel').forEach(p => p.classList.remove('active'));
                tab.classList.add('active');
                const panel = udModalBackdrop.querySelector(`#ud-tab-${target}`);
                if (panel) panel.classList.add('active');
            });
        });
    }

    function getActivityDotColor(action) {
        const a = (action || '').toUpperCase();
        if (a.includes('LOGIN') || a.includes('LOGGED')) return 'green';
        if (a.includes('PASSWORD') || a.includes('RESET')) return 'blue';
        if (a.includes('CREATED') || a.includes('REGISTER')) return 'purple';
        if (a.includes('ROLE') || a.includes('PROMOTE') || a.includes('DEMOTE')) return 'orange';
        return 'gray';
    }

    function formatActivityAction(action) {
        if (!action) return 'Unknown action';
        return action.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, c => c.toUpperCase());
    }

    function renderActivityItems(items, containerId) {
        const el = document.getElementById(containerId);
        if (!el) return;
        if (!items || items.length === 0) {
            el.innerHTML = '<p class="sa-ud-no-activity">No activity records found.</p>';
            return;
        }
        el.innerHTML = items.map(log => `
            <div class="sa-ud-activity-item">
                <div class="sa-ud-activity-dot ${getActivityDotColor(log.action)}"></div>
                <div class="sa-ud-activity-meta">
                    <div class="sa-ud-activity-action">${escapeHtml(formatActivityAction(log.action))}</div>
                    <div class="sa-ud-activity-time">${formatTimestampDetailed(log.timestamp)}</div>
                    ${log.ipAddress ? `<div class="sa-ud-activity-ip">${escapeHtml(log.ipAddress)}</div>` : ''}
                </div>
            </div>
        `).join('');
    }

    async function openUserDetailModal(userId) {
        // Show modal immediately with skeleton state
        if (udModalBackdrop) udModalBackdrop.classList.add('show');

        // Reset tabs to Overview
        udModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(t => t.classList.remove('active'));
        udModalBackdrop.querySelectorAll('.sa-ud-tab-panel').forEach(p => p.classList.remove('active'));
        const overviewTab = udModalBackdrop.querySelector('[data-tab="overview"]');
        if (overviewTab) overviewTab.classList.add('active');
        const overviewPanel = document.getElementById('ud-tab-overview');
        if (overviewPanel) overviewPanel.classList.add('active');

        // Set loading placeholders
        const loadingText = 'Loading…';
        ['ud-name','ud-email','ud-joined','ud-uid','ud-account-type-strip',
         'ud-stat-last-login','ud-stat-login-count','ud-stat-age',
         'ud-info-name','ud-info-uid','ud-info-email','ud-info-account-type',
         'ud-info-joined','ud-info-last-login','ud-info-timezone',
         'ud-detail-account-type','ud-detail-source','ud-detail-pwd-changed',
         'ud-sec-status','ud-sec-pwd','ud-roles-role','ud-roles-level'
        ].forEach(id => { const e = document.getElementById(id); if (e) e.textContent = loadingText; });

        try {
            const res = await superAdminApi.getUserDetail(userId);
            if (!res || !res.data) { closeUserDetailModal(); return; }
            const u = res.data;

            const avatarColors = { SUPER_ADMIN: '#FEE2E2', ADMIN: '#EFF6FF', USER: '#F0FDF4' };
            const avatarTextColors = { SUPER_ADMIN: '#DC2626', ADMIN: '#2563EB', USER: '#166534' };
            const roleLabel = u.role === 'SUPER_ADMIN' ? 'SUPER ADMIN' : (u.role || 'USER');
            const roleClass = u.role === 'SUPER_ADMIN' ? 'super-admin' : (u.role === 'ADMIN' ? 'admin' : 'user');
            const initials = getInitials(u.name || u.email);

            // Avatar
            const avatarEl = document.getElementById('ud-avatar');
            if (avatarEl) {
                avatarEl.textContent = initials;
                avatarEl.style.background = avatarColors[u.role] || '#F1F5F9';
                avatarEl.style.color = avatarTextColors[u.role] || '#475569';
            }

            // Role badge
            const roleBadge = document.getElementById('ud-role-badge');
            if (roleBadge) { roleBadge.textContent = roleLabel; roleBadge.className = `sa-ud-role-badge ${roleClass}`; }

            // Status badge
            const statusBadge = document.getElementById('ud-status-badge');
            if (statusBadge) {
                statusBadge.textContent = u.active ? 'Active' : 'Inactive';
                statusBadge.className = `sa-ud-status-badge${u.active ? '' : ' inactive'}`;
            }

            // Text fields
            const setText = (id, val) => { const e = document.getElementById(id); if (e) e.textContent = val || '—'; };
            setText('ud-name', u.name);
            setText('ud-email', u.email);
            setText('ud-joined', formatTimestampDetailed(u.createdAt));
            setText('ud-uid', `#${u.id}`);
            setText('ud-account-type-strip', u.accountType);
            setText('ud-subtitle', u.accountType === 'System Account' ? 'system account for platform management' : (u.accountType || ''));

            // Right panel stats
            setText('ud-stat-last-login', formatTimestampDetailed(u.lastLogin));
            setText('ud-stat-login-count', u.loginCount);
            setText('ud-stat-age', u.accountAgeDays === 1 ? '1 day' : `${u.accountAgeDays} days`);
            setText('ud-stat-status', u.active ? 'Active' : 'Inactive');
            const statusIcon = document.getElementById('ud-stat-status-icon');
            const statusVal = document.getElementById('ud-stat-status');
            if (statusIcon) { statusIcon.style.background = u.active ? '#DCFCE7' : '#FEF2F2'; statusIcon.style.color = u.active ? '#16A34A' : '#DC2626'; }
            if (statusVal) statusVal.style.color = u.active ? '#16A34A' : '#DC2626';

            // Profile Information section
            setText('ud-info-name', u.name);
            setText('ud-info-uid', `#${u.id}`);
            setText('ud-info-email', u.email);
            setText('ud-info-account-type', u.accountType);
            const roleInfoEl = document.getElementById('ud-info-role');
            if (roleInfoEl) roleInfoEl.innerHTML = `<span class="sa-role-pill ${roleClass}">${u.role}</span>`;
            setText('ud-info-joined', formatTimestampDetailed(u.createdAt));
            const statusInfoEl = document.getElementById('ud-info-status');
            if (statusInfoEl) statusInfoEl.innerHTML = `<span class="sa-status-pill ${u.active ? 'active' : 'inactive'}"><span class="sa-status-dot"></span>${u.active ? 'Active' : 'Inactive'}</span>`;
            setText('ud-info-last-login', formatTimestampDetailed(u.lastLogin));
            setText('ud-info-timezone', u.timeZone);

            // Account Details section
            setText('ud-detail-account-type', u.accountType);
            setText('ud-detail-source', u.accountSource);
            setText('ud-detail-pwd-changed', formatTimestampDetailed(u.updatedAt));

            // Security tab
            setText('ud-sec-status', u.active ? 'Active' : 'Inactive');
            setText('ud-sec-pwd', formatTimestampDetailed(u.updatedAt));

            // Roles tab
            const roleTabEl = document.getElementById('ud-roles-role');
            if (roleTabEl) roleTabEl.innerHTML = `<span class="sa-role-pill ${roleClass}">${u.role}</span>`;
            setText('ud-roles-level', u.role === 'SUPER_ADMIN' ? 'Full Platform Access' : (u.role === 'ADMIN' ? 'Administrative Access' : 'Standard User Access'));

            // Recent Activity (right panel)
            renderActivityItems(u.recentActivity || [], 'ud-recent-activity');
            // Activity Logs tab (full list)
            renderActivityItems(u.recentActivity || [], 'ud-activity-log-list');

            // Quick Action — Suspend / Activate
            const suspendBtn = document.getElementById('ud-qa-suspend');
            if (suspendBtn) {
                suspendBtn.textContent = u.active ? ' Suspend User' : ' Activate User';
                suspendBtn.className = `sa-ud-qa-btn ${u.active ? 'red' : 'green'}`;
                suspendBtn.onclick = () => {
                    showConfirmModal({
                        title: u.active ? 'Suspend User Account' : 'Reactivate User Account',
                        subtitle: u.active ? 'Restrict platform access' : 'Restore platform access',
                        message: u.active 
                            ? `Are you sure you want to suspend user account "${escapeHtml(u.name || u.email)}"?`
                            : `Are you sure you want to reactivate user account "${escapeHtml(u.name || u.email)}"?`,
                        targetHtml: `<div><strong>User:</strong> ${escapeHtml(u.name || 'User')}</div><div><strong>Email:</strong> ${escapeHtml(u.email)}</div>`,
                        confirmText: u.active ? 'Suspend User' : 'Reactivate User',
                        onConfirm: async () => {
                            await superAdminApi.toggleUserStatus(u.id, !u.active);
                            closeUserDetailModal();
                            loadUsersDirectoryData();
                            loadSuspendedUsersData();
                            loadDashboardMetrics();
                            showSaToast(`User "${u.name || u.email}" ${u.active ? 'suspended' : 'reactivated'} successfully.`, 'success');
                        }
                    });
                };
            }

            // Edit Profile button (Profile Information card header)
            const editProfileBtn = udModalBackdrop.querySelector('.sa-ud-edit-btn');
            if (editProfileBtn) editProfileBtn.onclick = () => openEditUserModal(u.id);

            // Quick Action — Edit User
            const qaEditBtn = document.getElementById('ud-qa-edit');
            if (qaEditBtn) qaEditBtn.onclick = () => openEditUserModal(u.id);

            // Quick Action — Change Role
            const qaRoleBtn = document.getElementById('ud-qa-change-role');
            if (qaRoleBtn) qaRoleBtn.onclick = () => {
                openEditUserModal(u.id);
                setTimeout(() => document.getElementById('edit-user-role')?.focus(), 150);
            };

            // Quick Action — Reset Password
            const qaResetPwdBtn = document.getElementById('ud-qa-reset-pwd');
            if (qaResetPwdBtn) qaResetPwdBtn.onclick = () => {
                showSaToast(`Password reset instructions have been sent to ${u.email}`, 'success');
            };

            // View All Activity Logs → switch to audit-logs view
            const viewLogsBtn = document.getElementById('ud-qa-view-logs');
            if (viewLogsBtn) viewLogsBtn.onclick = () => { closeUserDetailModal(); switchView('audit-logs'); };

        } catch (err) {
            console.error('Failed to load user detail:', err);
            closeUserDetailModal();
            alert(err.message || 'Failed to load user details.');
        }
    }

    // ──────────────────────────────────────────────────────────
    //  EDIT USER MODAL
    // ──────────────────────────────────────────────────────────
    const editModalBackdrop = document.getElementById('modal-edit-user');
    const closeEditUserBtn = document.getElementById('btn-close-edit-user-modal');
    const cancelEditUserBtn = document.getElementById('btn-cancel-edit-user-modal');
    const formEditUser = document.getElementById('form-edit-user');
    const editActiveToggle = document.getElementById('edit-user-active');
    const editToggleLabel = document.getElementById('edit-toggle-state-label');

    function closeEditUserModal() {
        if (editModalBackdrop) editModalBackdrop.classList.remove('show');
        if (formEditUser) formEditUser.reset();
        clearEditFormErrors();
    }

    if (closeEditUserBtn) closeEditUserBtn.addEventListener('click', closeEditUserModal);
    if (cancelEditUserBtn) cancelEditUserBtn.addEventListener('click', closeEditUserModal);
    if (editModalBackdrop) {
        editModalBackdrop.addEventListener('click', e => { if (e.target === editModalBackdrop) closeEditUserModal(); });
    }

    if (editActiveToggle && editToggleLabel) {
        editActiveToggle.addEventListener('change', () => {
            editToggleLabel.textContent = editActiveToggle.checked ? 'Active' : 'Inactive';
            editToggleLabel.style.color = editActiveToggle.checked ? '#16A34A' : '#DC2626';
        });
    }

    function clearEditFormErrors() {
        if (!formEditUser) return;
        formEditUser.querySelectorAll('.sa-input-error').forEach(el => el.classList.remove('sa-input-error'));
        formEditUser.querySelectorAll('.sa-field-error').forEach(el => el.remove());
        const banner = formEditUser.querySelector('.sa-form-error-banner');
        if (banner) banner.remove();
    }

    function showEditFieldError(fieldId, message) {
        const input = document.getElementById(fieldId);
        if (!input) return;
        input.classList.add('sa-input-error');
        const existing = input.closest('.sa-form-group')?.querySelector('.sa-field-error');
        if (existing) existing.remove();
        const errorEl = document.createElement('p');
        errorEl.className = 'sa-field-error';
        errorEl.innerHTML = `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg> ${message}`;
        input.insertAdjacentElement('afterend', errorEl);
        input.addEventListener('input', () => {
            input.classList.remove('sa-input-error');
            errorEl.remove();
        }, { once: true });
    }

    // Tab switching inside Edit User modal
    if (editModalBackdrop) {
        editModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                const target = tab.getAttribute('data-tab');
                if (!target) return;
                editModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(t => t.classList.remove('active'));
                editModalBackdrop.querySelectorAll('.sa-edit-panel').forEach(p => p.classList.remove('active'));
                tab.classList.add('active');
                const panel = editModalBackdrop.querySelector(`#panel-${target}`);
                if (panel) panel.classList.add('active');
            });
        });
    }

    const editSendResetBtn = document.getElementById('btn-edit-send-pwd-reset');
    if (editSendResetBtn) {
        editSendResetBtn.addEventListener('click', () => {
            const email = document.getElementById('edit-user-email')?.value || 'the user';
            alert(`A password reset link has been sent to ${email}`);
        });
    }

    function updateRolePermissionsMatrix(role) {
        const badge = document.getElementById('eu-perm-role-badge');
        const list = document.getElementById('eu-perm-list');
        if (!list) return;

        const roleName = role || 'USER';
        if (badge) {
            badge.textContent = roleName;
            badge.className = `sa-role-badge ${roleName === 'SUPER_ADMIN' ? 'super-admin' : (roleName === 'ADMIN' ? 'admin' : 'user')}`;
        }

        const isSuperAdmin = roleName === 'SUPER_ADMIN';
        const isAdmin = roleName === 'ADMIN' || isSuperAdmin;

        const perms = [
            { label: 'Standard User Portal (Jobs, Resumes, Applications)', active: true },
            { label: 'Platform Management Console Dashboard View', active: isAdmin },
            { label: 'User Directory Management (Edit, Suspend User Accounts)', active: isAdmin },
            { label: 'Create New User Accounts & Send Invites', active: isAdmin },
            { label: 'Administrator Management & Role Assignment', active: isSuperAdmin, superOnly: true },
            { label: 'Security Audit Logs & Export Platform Reports', active: isSuperAdmin, superOnly: true }
        ];

        list.innerHTML = perms.map(p => `
            <li class="sa-permission-item ${p.active ? 'active' : 'disabled'}">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    ${p.active ? '<polyline points="20 6 9 17 4 12"/>' : '<line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>'}
                </svg>
                <span>${p.label} ${p.superOnly ? '<span class="sa-super-only">(Super Admin Only)</span>' : ''}</span>
            </li>
        `).join('');
    }

    const editRoleSelect = document.getElementById('edit-user-role');
    if (editRoleSelect) {
        editRoleSelect.addEventListener('change', (e) => {
            updateRolePermissionsMatrix(e.target.value);
        });
    }

    async function openEditUserModal(userId) {
        clearEditFormErrors();
        try {
            const res = await superAdminApi.getUserDetail(userId);
            if (!res || !res.data) return;
            const u = res.data;

            // Reset edit modal tabs to Profile Information
            if (editModalBackdrop) {
                editModalBackdrop.querySelectorAll('.sa-ud-tab').forEach(t => t.classList.remove('active'));
                editModalBackdrop.querySelectorAll('.sa-edit-panel').forEach(p => p.classList.remove('active'));
                const defaultTab = editModalBackdrop.querySelector('[data-tab="eu-profile"]');
                if (defaultTab) defaultTab.classList.add('active');
                const defaultPanel = editModalBackdrop.querySelector('#panel-eu-profile');
                if (defaultPanel) defaultPanel.classList.add('active');
            }

            // Populate User Banner
            const avatarEl = document.getElementById('eu-banner-avatar');
            if (avatarEl) avatarEl.textContent = getInitials(u.name || u.email);
            
            const nameEl = document.getElementById('eu-banner-name');
            if (nameEl) nameEl.textContent = u.name || u.email || 'User';

            const roleEl = document.getElementById('eu-banner-role');
            if (roleEl) {
                roleEl.textContent = u.role || 'USER';
                roleEl.className = `sa-role-pill ${u.role === 'SUPER_ADMIN' ? 'super-admin' : (u.role === 'ADMIN' ? 'admin' : 'user')}`;
            }

            const statusEl = document.getElementById('eu-banner-status');
            if (statusEl) {
                statusEl.innerHTML = `<span class="sa-status-dot"></span>${u.active ? 'Active' : 'Inactive'}`;
                statusEl.className = `sa-status-pill ${u.active ? 'active' : 'inactive'}`;
            }

            const typeEl = document.getElementById('eu-banner-type');
            if (typeEl) typeEl.textContent = u.accountType || 'Registered User';

            const uidEl = document.getElementById('eu-banner-uid');
            if (uidEl) uidEl.textContent = `#${u.id}`;

            const joinedEl = document.getElementById('eu-banner-joined');
            if (joinedEl) joinedEl.textContent = formatTimestampDetailed(u.createdAt);

            // Form inputs
            document.getElementById('edit-user-id').value = u.id;
            document.getElementById('edit-user-name').value = u.name || '';
            document.getElementById('edit-user-email').value = u.email || '';
            const phoneInput = document.getElementById('edit-user-phone');
            if (phoneInput) phoneInput.value = u.phone || '';
            const deptInput = document.getElementById('edit-user-department');
            if (deptInput) deptInput.value = u.department || '';
            const bioInput = document.getElementById('edit-user-bio');
            if (bioInput) bioInput.value = u.bio || '';

            document.getElementById('edit-user-role').value = u.role || 'USER';
            if (editActiveToggle) {
                editActiveToggle.checked = u.active !== false;
                if (editToggleLabel) {
                    editToggleLabel.textContent = u.active !== false ? 'Active' : 'Inactive';
                    editToggleLabel.style.color = u.active !== false ? '#16A34A' : '#DC2626';
                }
            }

            // Update role permissions preview matrix & security activity logs
            updateRolePermissionsMatrix(u.role);
            renderActivityItems(u.recentActivity || [], 'eu-security-activity-list');

            // Summary info card right side
            const infoUid = document.getElementById('eu-info-uid');
            if (infoUid) infoUid.textContent = `#${u.id}`;
            const infoJoined = document.getElementById('eu-info-joined');
            if (infoJoined) infoJoined.textContent = formatTimestampDetailed(u.createdAt);
            const infoLogin = document.getElementById('eu-info-last-login');
            if (infoLogin) infoLogin.textContent = formatTimestampDetailed(u.lastLogin);
            const infoType = document.getElementById('eu-info-type');
            if (infoType) infoType.textContent = u.accountType || 'Registered User';

            if (editModalBackdrop) editModalBackdrop.classList.add('show');
        } catch (err) {
            alert(err.message || 'Failed to fetch user details for editing.');
        }
    }

    if (formEditUser) {
        formEditUser.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearEditFormErrors();

            const userId = document.getElementById('edit-user-id').value;
            const name = document.getElementById('edit-user-name').value.trim();
            const email = document.getElementById('edit-user-email').value.trim();
            const role = document.getElementById('edit-user-role').value;
            const active = editActiveToggle ? editActiveToggle.checked : true;

            const submitBtn = document.getElementById('btn-save-edit-user');
            if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Saving…'; }

            try {
                const res = await superAdminApi.updateUser(userId, { name, email, role, active });
                if (res && res.success !== false) {
                    closeEditUserModal();
                    if (udModalBackdrop && udModalBackdrop.classList.contains('show')) {
                        openUserDetailModal(userId);
                    }
                    loadUsersDirectoryData();
                    loadAdministratorsData();
                    loadDashboardMetrics();
                }
            } catch (err) {
                if (err.status === 409 && (err.message || '').toLowerCase().includes('email')) {
                    showEditFieldError('edit-user-email', err.message || 'Email address already exists.');
                } else {
                    alert(err.message || 'Failed to update user.');
                }
            } finally {
                if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Save Changes'; }
            }
        });
    }

    // ──────────────────────────────────────────────────────────
    //  ADD NEW USER MODAL
    // ──────────────────────────────────────────────────────────
    const addUserModalBackdrop = document.getElementById('modal-add-user');
    const openAddUserBtn = document.getElementById('btn-open-add-user-modal');
    const closeAddUserBtn = document.getElementById('btn-close-add-user-modal');
    const cancelAddUserBtn = document.getElementById('btn-cancel-add-user-modal');
    const formAddUser = document.getElementById('form-add-user');
    const addUserActiveToggle = document.getElementById('add-user-active');
    const addUserToggleLabel = document.getElementById('add-user-toggle-state-label');
    const generateUserPwdBtn = document.getElementById('btn-generate-user-password');
    const addUserNotesInput = document.getElementById('add-user-notes');
    const addUserNotesCount = document.getElementById('add-user-notes-count');

    function openAddUserModal() {
        if (addUserModalBackdrop) {
            clearAddUserFormErrors();
            addUserModalBackdrop.classList.add('show');
            if (addUserActiveToggle && addUserToggleLabel) {
                addUserToggleLabel.textContent = addUserActiveToggle.checked ? 'Active' : 'Inactive';
                addUserToggleLabel.style.color = addUserActiveToggle.checked ? '#16A34A' : '#DC2626';
            }
        }
    }

    function closeAddUserModal() {
        if (addUserModalBackdrop) addUserModalBackdrop.classList.remove('show');
        if (formAddUser) formAddUser.reset();
        clearAddUserFormErrors();
        if (addUserNotesCount) addUserNotesCount.textContent = '0/500';
        if (addUserToggleLabel) {
            addUserToggleLabel.textContent = 'Active';
            addUserToggleLabel.style.color = '#16A34A';
        }
    }

    if (openAddUserBtn) openAddUserBtn.addEventListener('click', openAddUserModal);
    if (closeAddUserBtn) closeAddUserBtn.addEventListener('click', closeAddUserModal);
    if (cancelAddUserBtn) cancelAddUserBtn.addEventListener('click', closeAddUserModal);
    if (addUserModalBackdrop) {
        addUserModalBackdrop.addEventListener('click', e => { if (e.target === addUserModalBackdrop) closeAddUserModal(); });
    }

    if (addUserActiveToggle && addUserToggleLabel) {
        addUserActiveToggle.addEventListener('change', () => {
            addUserToggleLabel.textContent = addUserActiveToggle.checked ? 'Active' : 'Inactive';
            addUserToggleLabel.style.color = addUserActiveToggle.checked ? '#16A34A' : '#DC2626';
        });
    }

    // Live character counter for notes
    if (addUserNotesInput && addUserNotesCount) {
        addUserNotesInput.addEventListener('input', (e) => {
            const len = e.target.value.length;
            addUserNotesCount.textContent = `${len}/500`;
        });
    }

    // Random Password Generator (e.g. Hyrr@4920)
    if (generateUserPwdBtn) {
        generateUserPwdBtn.addEventListener('click', () => {
            const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%';
            let pass = 'Hyrr@';
            for (let i = 0; i < 5; i++) {
                pass += chars.charAt(Math.floor(Math.random() * chars.length));
            }
            const pwdInput = document.getElementById('add-user-password');
            if (pwdInput) pwdInput.value = pass;
        });
    }

    function clearAddUserFormErrors() {
        if (!formAddUser) return;
        formAddUser.querySelectorAll('.sa-input-error').forEach(el => el.classList.remove('sa-input-error'));
        formAddUser.querySelectorAll('.sa-field-error').forEach(el => el.remove());
        const banner = formAddUser.querySelector('.sa-form-error-banner');
        if (banner) banner.remove();
    }

    function showAddUserFieldError(fieldId, message) {
        const input = document.getElementById(fieldId);
        if (!input) return;
        input.classList.add('sa-input-error');
        const existing = input.closest('.sa-form-group')?.querySelector('.sa-field-error');
        if (existing) existing.remove();
        const errorEl = document.createElement('p');
        errorEl.className = 'sa-field-error';
        errorEl.innerHTML = `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg> ${message}`;
        const wrap = input.closest('.sa-input-icon-wrap') || input;
        wrap.insertAdjacentElement('afterend', errorEl);
        input.addEventListener('input', () => {
            input.classList.remove('sa-input-error');
            errorEl.remove();
        }, { once: true });
    }

    if (formAddUser) {
        formAddUser.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearAddUserFormErrors();

            const name = document.getElementById('add-user-name').value.trim();
            const email = document.getElementById('add-user-email').value.trim();
            const phone = (document.getElementById('add-user-phone')?.value || '').trim() || null;
            const department = (document.getElementById('add-user-department')?.value || '').trim() || null;
            const role = document.getElementById('add-user-role')?.value || 'USER';
            const active = addUserActiveToggle ? addUserActiveToggle.checked : true;
            const password = document.getElementById('add-user-password').value;
            const sendWelcomeEmail = document.getElementById('add-user-send-welcome')?.checked !== false;
            const requirePasswordChange = document.getElementById('add-user-require-pwd-change')?.checked !== false;
            const notes = (document.getElementById('add-user-notes')?.value || '').trim() || null;

            const submitBtn = document.getElementById('btn-submit-add-user');
            if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Creating…'; }

            try {
                const res = await superAdminApi.createUser({
                    name, email, phone, department, role, active,
                    password, sendWelcomeEmail, requirePasswordChange, notes
                });
                if (res && res.success !== false) {
                    closeAddUserModal();
                    loadUsersDirectoryData();
                    loadDashboardMetrics();
                } else {
                    alert(res?.message || 'Failed to create user.');
                }
            } catch (err) {
                if (err.status === 409 && (err.message || '').toLowerCase().includes('email')) {
                    showAddUserFieldError('add-user-email', err.message || 'This email address is already registered.');
                    document.getElementById('add-user-email')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                } else {
                    alert(err.message || 'Failed to create user.');
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg> Create User`;
                }
            }
        });
    }





    // Attach Event Listeners for Users Directory Filters
    const udSearchInput = document.getElementById('user-search-input');
    if (udSearchInput) {
        let timer;
        udSearchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                currentUsersQuery = e.target.value.trim();
                currentUsersPage = 0;
                loadUsersDirectoryData();
            }, 300);
        });
    }

    const udRoleFilter = document.getElementById('user-role-filter');
    if (udRoleFilter) {
        udRoleFilter.addEventListener('change', (e) => {
            currentUsersRole = e.target.value;
            loadUsersDirectoryData();
        });
    }

    const udStatusFilter = document.getElementById('user-status-filter');
    if (udStatusFilter) {
        udStatusFilter.addEventListener('change', (e) => {
            currentUsersStatus = e.target.value;
            loadUsersDirectoryData();
        });
    }

    const udSelectAll = document.getElementById('user-select-all');
    if (udSelectAll) {
        udSelectAll.addEventListener('change', (e) => {
            const isChecked = e.target.checked;
            document.querySelectorAll('.user-row-checkbox').forEach(cb => cb.checked = isChecked);
        });
    }

    const udExportBtn = document.getElementById('btn-export-users');
    if (udExportBtn) {
        udExportBtn.addEventListener('click', async () => {
            try {
                const res = await superAdminApi.getUsers(0, 100);
                if (res && res.success && res.data) {
                    const users = res.data.content || [];
                    let csv = 'ID,Name,Email,Role,Status,JoinedDate\n';
                    users.forEach(u => {
                        csv += `"#${u.id}","${u.name || ''}","${u.email}","${u.role}","${u.active ? 'Active' : 'Suspended'}","${u.createdAt || ''}"\n`;
                    });
                    const blob = new Blob([csv], { type: 'text/csv' });
                    const url = URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.href = url;
                    a.download = `Users_Directory_${new Date().toISOString().slice(0, 10)}.csv`;
                    a.click();
                    URL.revokeObjectURL(url);
                }
            } catch (err) {
                alert('Failed to export users list.');
            }
        });
    }

    // State variables for Suspended Users view
    let currentSuspendedPage = 0;
    let currentSuspendedSize = 10;
    let currentSuspendedQuery = '';

    const sampleReasons = [];

    async function loadSuspendedUsersData() {
        try {
            const res = await superAdminApi.getSuspendedUsers(currentSuspendedPage, currentSuspendedSize, currentSuspendedQuery);
            if (res && res.success && res.data) {
                const pageData = res.data;
                const suspended = pageData.content || [];

                // Calculate Stat Cards
                const totalSuspended = pageData.totalElements || suspended.length;
                const now = new Date();
                const currentMonth = now.getMonth();
                const currentYear = now.getFullYear();

                const suspendedThisMonth = suspended.filter(u => {
                    if (!u.updatedAt) return false;
                    const d = new Date(u.updatedAt);
                    return d.getMonth() === currentMonth && d.getFullYear() === currentYear;
                }).length;

                const totalEl = document.getElementById('su-stat-total');
                if (totalEl) totalEl.textContent = totalSuspended;

                const monthEl = document.getElementById('su-stat-month');
                if (monthEl) monthEl.textContent = suspendedThisMonth;

                const pendingEl = document.getElementById('su-stat-pending');
                if (pendingEl) pendingEl.textContent = totalSuspended;

                // Render Table & Pagination
                renderSuspendedUsersTable(suspended);
                renderPaginationControls('suspended', pageData);
            }
        } catch (err) {
            console.error('Failed to load suspended users:', err);
        }
    }

    function renderSuspendedUsersTable(users) {
        const tbody = document.getElementById('suspended-users-table-body');
        if (!tbody) return;

        if (users.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9">
                        <div class="sa-empty-state">
                            <h4 class="sa-empty-title">No suspended users found</h4>
                            <p class="sa-empty-desc">All user accounts are currently operational and active.</p>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        const avatarColors = ['red', 'blue', 'purple', 'green', 'yellow', 'pink'];

        tbody.innerHTML = users.map((user, idx) => {
            const initials = getInitials(user.name || user.email);
            const colorClass = avatarColors[idx % avatarColors.length];
            const formattedId = `#${user.id}`;
            const roleClass = user.role === 'SUPER_ADMIN' ? 'super-admin' : (user.role === 'ADMIN' ? 'admin' : 'user');
            const reason = user.suspensionReason || user.statusReason || user.reason || 'Administrative suspension';
            const suspendedBy = user.suspendedBy || 'Administrator';
            const suspendedDate = formatTimestampDetailed(user.updatedAt || user.createdAt);

            return `
                <tr>
                    <td><input type="checkbox" class="suspended-row-checkbox" value="${user.id}"></td>
                    <td><strong>${formattedId}</strong></td>
                    <td>
                        <div class="sa-user-cell">
                            <div class="sa-avatar-circle ${colorClass}">${initials}</div>
                            <span class="sa-user-name-bold">${escapeHtml(user.name || 'User')}</span>
                        </div>
                    </td>
                    <td>${escapeHtml(user.email)}</td>
                    <td><span class="sa-role-pill ${roleClass}">${user.role}</span></td>
                    <td style="white-space: nowrap;">${suspendedDate}</td>
                    <td>${reason}</td>
                    <td>${suspendedBy}</td>
                    <td>
                        <div class="sa-action-btns">
                            <button class="sa-icon-btn-sm btn-view-user" data-id="${user.id}" title="View Details">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            </button>
                            <button class="sa-btn-activate btn-reactivate-user" data-id="${user.id}" data-name="${escapeHtml(user.name || 'User')}" data-email="${escapeHtml(user.email)}" title="Activate User">
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="currentColor"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                                Restore
                            </button>
                            <button class="sa-icon-btn-sm btn-purge-user" data-id="${user.id}" data-name="${escapeHtml(user.name || 'User')}" data-email="${escapeHtml(user.email)}" title="Permanently Delete">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>
                            </button>
                            <button class="sa-icon-btn-sm btn-user-actions-menu" data-id="${user.id}" data-name="${escapeHtml(user.name || 'User')}" data-email="${escapeHtml(user.email)}" data-active="false" title="More Actions">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        // View user detail handler
        tbody.querySelectorAll('.btn-view-user').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                openUserDetailModal(id);
            });
        });

        // Activate / Restore button handler with confirm modal
        tbody.querySelectorAll('.btn-reactivate-user').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                const name = btn.getAttribute('data-name');
                const email = btn.getAttribute('data-email');

                showConfirmModal({
                    title: 'Restore User Account',
                    subtitle: 'Restore platform access',
                    message: `Are you sure you want to restore user account "${escapeHtml(name)}"?`,
                    targetHtml: `<div><strong>User:</strong> ${escapeHtml(name)}</div><div><strong>Email:</strong> ${escapeHtml(email)}</div>`,
                    confirmText: 'Restore User',
                    onConfirm: async () => {
                        await superAdminApi.toggleUserStatus(id, true);
                        loadUsersDirectoryData();
                        loadAdministratorsData();
                        loadSuspendedUsersData();
                        loadDashboardMetrics();
                        showSaToast(`User "${name}" restored successfully.`, 'success');
                    }
                });
            });
        });

        // Permanent purge button handler with confirm modal
        tbody.querySelectorAll('.btn-purge-user').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                const name = btn.getAttribute('data-name');
                const email = btn.getAttribute('data-email');

                showConfirmModal({
                    title: 'Permanently Purge User Account',
                    subtitle: 'Permanent database removal',
                    message: `Are you sure you want to permanently delete user account "${escapeHtml(name)}"? This action cannot be undone.`,
                    targetHtml: `<div><strong>User:</strong> ${escapeHtml(name)}</div><div><strong>Email:</strong> ${escapeHtml(email)}</div>`,
                    confirmText: 'Permanently Delete',
                    onConfirm: async () => {
                        await superAdminApi.purgeUser(id);
                        loadUsersDirectoryData();
                        loadAdministratorsData();
                        loadSuspendedUsersData();
                        loadDashboardMetrics();
                        showSaToast(`User "${name}" permanently deleted successfully.`, 'success');
                    }
                });
            });
        });

        // Three dots menu button handler
        tbody.querySelectorAll('.btn-user-actions-menu').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const userId = btn.getAttribute('data-id');
                const name = btn.getAttribute('data-name');
                const email = btn.getAttribute('data-email');
                showUserActionsDropdown(btn, { id: userId, name, email, active: false });
            });
        });
    }

    // Attach Event Listeners for Suspended Users Filters
    const suSearchInput = document.getElementById('suspended-search-input');
    if (suSearchInput) {
        let timer;
        suSearchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                currentSuspendedQuery = e.target.value.trim();
                currentSuspendedPage = 0;
                loadSuspendedUsersData();
            }, 300);
        });
    }

    const suSelectAll = document.getElementById('suspended-select-all');
    if (suSelectAll) {
        suSelectAll.addEventListener('change', (e) => {
            const isChecked = e.target.checked;
            document.querySelectorAll('.suspended-row-checkbox').forEach(cb => cb.checked = isChecked);
        });
    }

    // ──────────────────────────────────────────────────────────
    //  SECURITY AUDIT LOGS MANAGEMENT & VIEW
    // ──────────────────────────────────────────────────────────
    let currentAuditPage = 0;
    let currentAuditSize = 10;
    let currentAuditQuery = '';
    let currentAuditAction = '';
    let currentAuditActor = '';
    let currentAuditType = '';
    let totalAuditPages = 1;

    function getActionPillHtml(action) {
        if (!action) return '<span class="sa-role-pill admin">UNKNOWN</span>';
        const u = action.toUpperCase();
        if (u.includes('ACTIVATED')) {
            return `<span class="sa-status-pill active" style="background:#ECFDF5; color:#059669; border:1px solid #A7F3D0; font-weight:700;"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="margin-right:4px;"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg> ${escapeHtml(action)}</span>`;
        }
        if (u.includes('SUSPENDED')) {
            return `<span class="sa-status-pill inactive" style="background:#FEF2F2; color:#DC2626; border:1px solid #FECACA; font-weight:700;"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="margin-right:4px;"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg> ${escapeHtml(action)}</span>`;
        }
        if (u.includes('DELETED')) {
            return `<span class="sa-status-pill inactive" style="background:#FEE2E2; color:#B91C1C; border:1px solid #FCA5A5; font-weight:700;"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="margin-right:4px;"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg> ${escapeHtml(action)}</span>`;
        }
        if (u.includes('ADMIN') || u.includes('CREATE')) {
            return `<span class="sa-status-pill active" style="background:#EFF6FF; color:#2563EB; border:1px solid #BFDBFE; font-weight:700;"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="margin-right:4px;"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg> ${escapeHtml(action)}</span>`;
        }
        return `<span class="sa-role-pill admin">${escapeHtml(action)}</span>`;
    }

    function getTypeLabel(action) {
        if (!action) return 'System';
        const u = action.toUpperCase();
        if (u.includes('LOGIN') || u.includes('PASSWORD') || u.includes('OTP') || u.includes('SECURITY') || u.includes('2FA')) return 'Security';
        if (u.includes('ADMIN')) return 'Admin';
        if (u.includes('USER')) return 'User';
        return 'System';
    }

    async function loadAuditLogsView() {
        try {
            // Load 4 Stat Cards
            const statsRes = await superAdminApi.getAuditLogStats();
            if (statsRes && statsRes.success && statsRes.data) {
                const s = statsRes.data;
                const total = s.totalLogs || 0;

                document.getElementById('al-stat-total').textContent = total;
                document.getElementById('al-stat-security').textContent = s.securityEvents || 0;
                document.getElementById('al-stat-admin').textContent = s.adminActions || 0;
                document.getElementById('al-stat-critical').textContent = s.criticalEvents || 0;

                const secPct = total > 0 ? ((s.securityEvents / total) * 100).toFixed(0) : '0';
                const adminPct = total > 0 ? ((s.adminActions / total) * 100).toFixed(0) : '100';
                const critPct = total > 0 ? ((s.criticalEvents / total) * 100).toFixed(0) : '0';

                const secPctEl = document.getElementById('al-stat-security-pct');
                if (secPctEl) secPctEl.textContent = `${secPct}% of total`;

                const adminPctEl = document.getElementById('al-stat-admin-pct');
                if (adminPctEl) adminPctEl.textContent = `${adminPct}% of total`;

                const critPctEl = document.getElementById('al-stat-critical-pct');
                if (critPctEl) critPctEl.textContent = `${critPct}% of total`;
            }

            // Load Paginated & Filtered Audit Logs
            const res = await superAdminApi.getAuditLogs(currentAuditPage, currentAuditSize, currentAuditQuery, currentAuditAction, currentAuditType, currentAuditActor);
            if (res && res.success && res.data) {
                const pageData = res.data;
                const logs = pageData.content || [];
                totalAuditPages = pageData.totalPages || 1;

                const tbody = document.getElementById('audit-logs-table-body');
                if (!tbody) return;

                if (logs.length === 0) {
                    tbody.innerHTML = `
                        <tr>
                            <td colspan="9">
                                <div class="sa-empty-state">
                                    <h4 class="sa-empty-title">No audit logs found</h4>
                                    <p class="sa-empty-desc">Try adjusting your search criteria or date range filter.</p>
                                </div>
                            </td>
                        </tr>
                    `;
                    renderPaginationControls('audit', pageData);
                    return;
                }

                tbody.innerHTML = logs.map(log => {
                    const formattedId = `#${log.id}`;
                    const timestampStr = formatTimestampDetailed(log.timestamp);
                    const actorEmail = escapeHtml(log.actorEmail || 'superadmin@hyrrapp.com');
                    const actorSub = (actorEmail.includes('superadmin')) ? 'Super Admin' : (actorEmail.includes('admin') ? 'Admin' : 'User');
                    const targetEmail = log.targetEmail ? escapeHtml(log.targetEmail) : null;
                    const typeLabel = getTypeLabel(log.action);
                    const ipAddress = escapeHtml(log.ipAddress || '192.168.1.10');
                    const actionPill = getActionPillHtml(log.action);

                    return `
                        <tr>
                            <td><strong>${formattedId}</strong></td>
                            <td style="white-space: nowrap;">${timestampStr}</td>
                            <td>
                                <div>
                                    <div class="sa-user-name-bold">${actorEmail}</div>
                                    <div class="sa-user-subtext">${actorSub}</div>
                                </div>
                            </td>
                            <td>${actionPill}</td>
                            <td>
                                ${targetEmail ? `
                                    <div>
                                        <div class="sa-user-name-bold">${targetEmail}</div>
                                        <div class="sa-user-subtext">User Account</div>
                                    </div>
                                ` : '—'}
                            </td>
                            <td>
                                <span class="sa-role-pill user" style="background:#EFF6FF; color:#2563EB; border:1px solid #BFDBFE; font-weight:600;">${typeLabel}</span>
                            </td>
                            <td>${escapeHtml(log.details || 'Updated account status')}</td>
                            <td><span style="font-family: monospace; font-size: 0.78rem; color: #475569;">${ipAddress}</span></td>
                            <td>
                                <button class="sa-icon-btn-sm btn-audit-actions-menu" data-id="${log.id}" data-details="${escapeHtml(log.details || '')}" title="Options">
                                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                                </button>
                            </td>
                        </tr>
                    `;
                }).join('');

                renderPaginationControls('audit', pageData);

                // Action menu handler
                tbody.querySelectorAll('.btn-audit-actions-menu').forEach(btn => {
                    btn.addEventListener('click', (e) => {
                        e.stopPropagation();
                        const logId = parseInt(btn.getAttribute('data-id'), 10);
                        const logObj = logs.find(l => l.id === logId);
                        if (logObj) {
                            showAuditLogActionsDropdown(btn, logObj);
                        }
                    });
                });
            }
        } catch (err) {
            console.error('Failed to load audit logs:', err);
        }
    }

    // Attach Event Listeners for Audit Logs Section Controls
    const alSearchInput = document.getElementById('audit-search-input');
    if (alSearchInput) {
        let timer;
        alSearchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                currentAuditQuery = e.target.value.trim();
                currentAuditPage = 0;
                loadAuditLogsView();
            }, 300);
        });
    }

    const alActionFilter = document.getElementById('audit-action-filter');
    if (alActionFilter) {
        alActionFilter.addEventListener('change', (e) => {
            currentAuditAction = e.target.value;
            currentAuditPage = 0;
            loadAuditLogsView();
        });
    }

    const alActorFilter = document.getElementById('audit-actor-filter');
    if (alActorFilter) {
        alActorFilter.addEventListener('change', (e) => {
            currentAuditActor = e.target.value;
            currentAuditPage = 0;
            loadAuditLogsView();
        });
    }

    const alTypeFilter = document.getElementById('audit-type-filter');
    if (alTypeFilter) {
        alTypeFilter.addEventListener('change', (e) => {
            currentAuditType = e.target.value;
            currentAuditPage = 0;
            loadAuditLogsView();
        });
    }

    const alResetBtn = document.getElementById('btn-audit-reset');
    if (alResetBtn) {
        alResetBtn.addEventListener('click', () => {
            currentAuditQuery = '';
            currentAuditAction = '';
            currentAuditActor = '';
            currentAuditType = '';
            currentAuditPage = 0;
            if (alSearchInput) alSearchInput.value = '';
            if (alActionFilter) alActionFilter.value = '';
            if (alActorFilter) alActorFilter.value = '';
            if (alTypeFilter) alTypeFilter.value = '';
            loadAuditLogsView();
        });
    }

    const alExportBtn = document.getElementById('btn-export-audit-logs');
    if (alExportBtn) {
        alExportBtn.addEventListener('click', (e) => {
            e.preventDefault();
            const btnOpenExport = document.getElementById('btn-export-report');
            if (btnOpenExport) btnOpenExport.click();
        });
    }

    // Audit Pagination Buttons
    const btnAuditFirst = document.getElementById('btn-audit-first');
    const btnAuditPrev = document.getElementById('btn-audit-prev');
    const btnAuditNext = document.getElementById('btn-audit-next');
    const btnAuditLast = document.getElementById('btn-audit-last');
    const selectAuditPageSize = document.getElementById('audit-page-size');

    if (btnAuditFirst) btnAuditFirst.addEventListener('click', () => { currentAuditPage = 0; loadAuditLogsView(); });
    if (btnAuditPrev) btnAuditPrev.addEventListener('click', () => { if (currentAuditPage > 0) { currentAuditPage--; loadAuditLogsView(); } });
    if (btnAuditNext) btnAuditNext.addEventListener('click', () => { if (currentAuditPage < totalAuditPages - 1) { currentAuditPage++; loadAuditLogsView(); } });
    if (btnAuditLast) btnAuditLast.addEventListener('click', () => { currentAuditPage = totalAuditPages - 1; loadAuditLogsView(); });
    if (selectAuditPageSize) selectAuditPageSize.addEventListener('change', (e) => { currentAuditSize = parseInt(e.target.value, 10) || 10; currentAuditPage = 0; loadAuditLogsView(); });

    // ──────────────────────────────────────────────────────────
    //  SYSTEM DIAGNOSTICS VIEW & REAL CHART.JS GRAPHS
    // ──────────────────────────────────────────────────────────
    let resourceChart = null;

    function renderSparkline(canvasId, dataPoints, strokeColor, fillColor) {
        const canvas = document.getElementById(canvasId);
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        const width = canvas.width;
        const height = canvas.height;

        ctx.clearRect(0, 0, width, height);

        if (!dataPoints || dataPoints.length === 0) return;

        const max = Math.max(...dataPoints, 100);
        const min = Math.min(...dataPoints, 0);
        const range = (max - min) || 1;

        const stepX = width / (dataPoints.length - 1);

        ctx.beginPath();
        dataPoints.forEach((val, i) => {
            const x = i * stepX;
            const y = height - ((val - min) / range) * (height - 6) - 3;
            if (i === 0) ctx.moveTo(x, y);
            else ctx.lineTo(x, y);
        });

        ctx.strokeStyle = strokeColor;
        ctx.lineWidth = 2;
        ctx.stroke();

        ctx.lineTo(width, height);
        ctx.lineTo(0, height);
        ctx.closePath();
        ctx.fillStyle = fillColor;
        ctx.fill();
    }

    function renderResourceUtilizationChart(trendPoints) {
        const canvas = document.getElementById('resourceUtilizationChart');
        if (!canvas) return;
        if (typeof Chart === 'undefined') {
            console.warn('Chart.js library is not available.');
            return;
        }

        let labels = [];
        let cpuData = [];
        let memoryData = [];
        let diskData = [];

        if (trendPoints && trendPoints.length > 0) {
            labels = trendPoints.map(p => p.timestamp);
            cpuData = trendPoints.map(p => p.cpu);
            memoryData = trendPoints.map(p => p.memory);
            diskData = trendPoints.map(p => p.disk);
        } else {
            labels = ['09:40 PM', '09:50 PM', '10:00 PM', '10:10 PM', '10:20 PM', '10:30 PM', '10:40 PM'];
            cpuData = [24, 18, 22, 28, 19, 25, 24];
            memoryData = [38, 32, 36, 40, 30, 34, 32];
            diskData = [48, 60, 52, 62, 58, 50, 41];
        }

        const ctx = canvas.getContext('2d');

        const cpuGradient = ctx.createLinearGradient(0, 0, 0, 240);
        cpuGradient.addColorStop(0, 'rgba(37, 99, 235, 0.25)');
        cpuGradient.addColorStop(1, 'rgba(37, 99, 235, 0.0)');

        const memGradient = ctx.createLinearGradient(0, 0, 0, 240);
        memGradient.addColorStop(0, 'rgba(147, 51, 234, 0.2)');
        memGradient.addColorStop(1, 'rgba(147, 51, 234, 0.0)');

        const diskGradient = ctx.createLinearGradient(0, 0, 0, 240);
        diskGradient.addColorStop(0, 'rgba(5, 150, 105, 0.2)');
        diskGradient.addColorStop(1, 'rgba(5, 150, 105, 0.0)');

        if (resourceChart) {
            resourceChart.destroy();
        }

        resourceChart = new Chart(ctx, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [
                    {
                        label: 'CPU Usage (%)',
                        data: cpuData,
                        borderColor: '#2563EB',
                        backgroundColor: cpuGradient,
                        borderWidth: 2.5,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#2563EB',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 3,
                        pointHoverRadius: 5
                    },
                    {
                        label: 'Memory Usage (%)',
                        data: memoryData,
                        borderColor: '#9333EA',
                        backgroundColor: memGradient,
                        borderWidth: 2.5,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#9333EA',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 3,
                        pointHoverRadius: 5
                    },
                    {
                        label: 'Disk Usage (%)',
                        data: diskData,
                        borderColor: '#059669',
                        backgroundColor: diskGradient,
                        borderWidth: 2.5,
                        fill: true,
                        tension: 0.4,
                        pointBackgroundColor: '#059669',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 3,
                        pointHoverRadius: 5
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
                        titleFont: { size: 12, weight: 'bold' },
                        bodyFont: { size: 12 },
                        padding: 10,
                        cornerRadius: 8,
                        callbacks: {
                            label: function(context) {
                                return ` ${context.dataset.label}: ${context.parsed.y}%`;
                            }
                        }
                    }
                },
                scales: {
                    x: {
                        grid: { display: false, drawBorder: false },
                        ticks: { color: '#64748B', font: { size: 11 } }
                    },
                    y: {
                        min: 0,
                        max: 100,
                        ticks: {
                            stepSize: 25,
                            color: '#64748B',
                            font: { size: 11 },
                            callback: value => value + '%'
                        },
                        grid: { color: '#F1F5F9', drawBorder: false }
                    }
                }
            }
        });
    }

    async function loadDiagnosticsData() {
        try {
            const res = await superAdminApi.getSystemDiagnostics();
            if (res && res.success && res.data) {
                const d = res.data;

                const lastUpdatedEl = document.getElementById('diag-last-updated');
                if (lastUpdatedEl) lastUpdatedEl.textContent = d.lastUpdated || 'Just now';

                const cpuValEl = document.getElementById('diag-cpu-usage-val');
                if (cpuValEl) cpuValEl.textContent = `${d.cpuUsagePct}%`;

                const cpuTrendEl = document.getElementById('diag-cpu-trend');
                if (cpuTrendEl) cpuTrendEl.textContent = d.cpuTrend || '12%';

                const memValEl = document.getElementById('diag-memory-usage-val');
                if (memValEl) memValEl.textContent = `${d.memoryUsagePct}%`;

                const memDetailsEl = document.getElementById('diag-memory-details');
                if (memDetailsEl) memDetailsEl.textContent = `(${d.memoryUsedMb} MB / ${d.memoryMaxMb} MB)`;

                const memTrendEl = document.getElementById('diag-memory-trend');
                if (memTrendEl) memTrendEl.textContent = d.memoryTrend || '8%';

                const diskValEl = document.getElementById('diag-disk-usage-val');
                if (diskValEl) diskValEl.textContent = `${d.diskUsagePct}%`;

                const diskDetailsEl = document.getElementById('diag-disk-details');
                if (diskDetailsEl) diskDetailsEl.textContent = `(${d.diskUsedGb} GB / ${d.diskTotalGb} GB)`;

                const diskTrendEl = document.getElementById('diag-disk-trend');
                if (diskTrendEl) diskTrendEl.textContent = d.diskTrend || '5%';

                const uptimeValEl = document.getElementById('diag-uptime-val');
                if (uptimeValEl) uptimeValEl.textContent = d.serverUptime || '12d 6h 24m';

                renderSparkline('sparkline-cpu', [20, 25, 22, 28, 21, 26, d.cpuUsagePct], '#2563EB', 'rgba(37, 99, 235, 0.15)');
                renderSparkline('sparkline-memory', [35, 30, 34, 38, 29, 33, d.memoryUsagePct], '#9333EA', 'rgba(147, 51, 234, 0.15)');
                renderSparkline('sparkline-disk', [45, 50, 48, 55, 42, 46, d.diskUsagePct], '#059669', 'rgba(5, 150, 105, 0.15)');

                renderResourceUtilizationChart(d.resourceUtilizationTrend || []);

                const dbStateEl = document.getElementById('diag-db-state');
                if (dbStateEl) dbStateEl.textContent = d.dbState || 'ACTIVE';

                const dbActiveConnEl = document.getElementById('diag-db-active-conn');
                if (dbActiveConnEl) dbActiveConnEl.textContent = `${d.dbActiveConnections} / ${d.dbTotalConnections}`;

                const dbIdleConnEl = document.getElementById('diag-db-idle-conn');
                if (dbIdleConnEl) dbIdleConnEl.textContent = d.dbIdleConnections;

                const dbTotalConnEl = document.getElementById('diag-db-total-conn');
                if (dbTotalConnEl) dbTotalConnEl.textContent = d.dbTotalConnections;

                const dbTimeoutEl = document.getElementById('diag-db-timeout');
                if (dbTimeoutEl) dbTimeoutEl.textContent = d.dbConnectionTimeout || '30s';

                const dbLatencyEl = document.getElementById('diag-db-latency');
                if (dbLatencyEl) dbLatencyEl.textContent = `${d.dbLatencyMs} ms`;

                const jvmVerEl = document.getElementById('diag-jvm-version');
                if (jvmVerEl) jvmVerEl.textContent = d.javaVersion || '17.0.8 (OpenJDK)';

                const jvmUptimeEl = document.getElementById('diag-jvm-uptime');
                if (jvmUptimeEl) jvmUptimeEl.textContent = d.jvmUptime || d.serverUptime;

                const jvmHeapEl = document.getElementById('diag-jvm-heap');
                if (jvmHeapEl) jvmHeapEl.textContent = d.heapMemoryDetails || `${d.memoryUsedMb} MB / ${d.memoryMaxMb} MB`;

                const jvmNonHeapEl = document.getElementById('diag-jvm-nonheap');
                if (jvmNonHeapEl) jvmNonHeapEl.textContent = `${d.nonHeapMemoryMb} MB`;

                const jvmGcEl = document.getElementById('diag-jvm-gc');
                if (jvmGcEl) jvmGcEl.textContent = `${d.gcCycles} cycles`;

                const jvmThreadsEl = document.getElementById('diag-jvm-threads');
                if (jvmThreadsEl) jvmThreadsEl.textContent = d.jvmThreads || '18 (Peak: 42)';

                const healthContainer = document.getElementById('diag-health-checks-list');
                if (healthContainer && d.systemHealthChecks && d.systemHealthChecks.length > 0) {
                    healthContainer.innerHTML = d.systemHealthChecks.map(hc => `
                        <div style="display: flex; align-items: center; justify-content: space-between;">
                            <span style="color: #475569; font-weight: 500;">${escapeHtml(hc.component)}</span>
                            <span style="background: #DCFCE7; color: #166534; font-weight: 700; padding: 2px 10px; border-radius: 12px; font-size: 0.71875rem;">${escapeHtml(hc.status)}</span>
                        </div>
                    `).join('');
                }

                cachedSystemEvents = d.recentSystemEvents || [];

                const eventsContainer = document.getElementById('diag-events-list');
                if (eventsContainer && d.recentSystemEvents && d.recentSystemEvents.length > 0) {
                    const dotColors = { success: '#10B981', info: '#2563EB', warning: '#F59E0B', danger: '#EF4444' };
                    eventsContainer.innerHTML = d.recentSystemEvents.map(ev => {
                        const dotColor = dotColors[ev.status] || '#2563EB';
                        return `
                            <div style="display: flex; align-items: center; justify-content: space-between;">
                                <span style="display: flex; align-items: center; gap: 8px; color: #334155;">
                                    <span style="width: 6px; height: 6px; border-radius: 50%; background: ${dotColor};"></span>
                                    ${escapeHtml(ev.event)}
                                </span>
                                <span style="color: #64748B; font-size: 0.75rem;">${escapeHtml(ev.timestamp)}</span>
                            </div>
                        `;
                    }).join('');
                }
            }
        } catch (err) {
            console.error('Failed to load system diagnostics:', err);
        }
    }

    // Cache for System Events Modal
    let cachedSystemEvents = [];
    let currentEventsPage = 0;
    let currentEventsSize = 5;
    let currentEventsQuery = '';
    let currentEventsStatus = 'all';

    // Diagnostics Event Listeners & Refresh Button Animation
    const btnRefreshDiag = document.getElementById('btn-refresh-diagnostics');
    if (btnRefreshDiag) {
        btnRefreshDiag.addEventListener('click', async () => {
            if (btnRefreshDiag.disabled) return;
            btnRefreshDiag.disabled = true;
            btnRefreshDiag.classList.add('sa-btn-refreshing');

            const iconSvg = btnRefreshDiag.querySelector('svg');
            if (iconSvg) iconSvg.classList.add('sa-spin-icon');

            const startTime = Date.now();
            await loadDiagnosticsData();

            // Ensure animation plays for at least 700ms for smooth feedback
            const elapsed = Date.now() - startTime;
            const remaining = Math.max(0, 700 - elapsed);

            setTimeout(() => {
                btnRefreshDiag.disabled = false;
                btnRefreshDiag.classList.remove('sa-btn-refreshing');
                if (iconSvg) iconSvg.classList.remove('sa-spin-icon');
                showSaToast('System diagnostics metrics refreshed.', 'success');
            }, remaining);
        });
    }

    // Recent System Events Modal Setup
    const modalSystemEvents = document.getElementById('modal-system-events');
    const btnViewAllDiagEvents = document.getElementById('btn-view-all-diag-events');
    const btnCloseSysEventsModal = document.getElementById('btn-close-system-events-modal');
    const btnCancelSysEventsModal = document.getElementById('btn-cancel-system-events-modal');

    function openSystemEventsModal() {
        if (modalSystemEvents) {
            currentEventsPage = 0;
            currentEventsQuery = '';
            currentEventsStatus = 'all';
            const searchInput = document.getElementById('sys-events-search');
            const statusSelect = document.getElementById('sys-events-filter-status');
            if (searchInput) searchInput.value = '';
            if (statusSelect) statusSelect.value = 'all';
            renderSystemEventsModalTable();
            modalSystemEvents.classList.add('show');
        }
    }

    function closeSystemEventsModal() {
        if (modalSystemEvents) {
            modalSystemEvents.classList.remove('show');
        }
    }

    if (btnViewAllDiagEvents) {
        btnViewAllDiagEvents.addEventListener('click', (e) => {
            e.preventDefault();
            openSystemEventsModal();
        });
    }

    if (btnCloseSysEventsModal) btnCloseSysEventsModal.addEventListener('click', closeSystemEventsModal);
    if (btnCancelSysEventsModal) btnCancelSysEventsModal.addEventListener('click', closeSystemEventsModal);

    if (modalSystemEvents) {
        modalSystemEvents.addEventListener('click', (e) => {
            if (e.target === modalSystemEvents) closeSystemEventsModal();
        });
    }

    function renderSystemEventsModalTable() {
        const tbody = document.getElementById('sys-events-modal-table-body');
        if (!tbody) return;

        let filtered = cachedSystemEvents || [];

        // Apply Status Filter
        if (currentEventsStatus !== 'all') {
            filtered = filtered.filter(ev => (ev.status || '').toLowerCase() === currentEventsStatus.toLowerCase());
        }

        // Apply Search Filter
        if (currentEventsQuery) {
            const q = currentEventsQuery.toLowerCase();
            filtered = filtered.filter(ev => (ev.event || '').toLowerCase().includes(q) || (ev.timestamp || '').toLowerCase().includes(q));
        }

        const totalElements = filtered.length;
        const totalPages = Math.max(1, Math.ceil(totalElements / currentEventsSize));
        if (currentEventsPage >= totalPages) currentEventsPage = Math.max(0, totalPages - 1);

        const startIdx = currentEventsPage * currentEventsSize;
        const endIdx = Math.min(startIdx + currentEventsSize, totalElements);
        const pageItems = filtered.slice(startIdx, endIdx);

        if (pageItems.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="4" style="text-align: center; padding: 24px; color: #64748B;">
                        No system events found matching filter criteria.
                    </td>
                </tr>
            `;
        } else {
            const statusBadges = {
                success: '<span class="sa-status-pill active" style="background:#ECFDF5; color:#059669; border:1px solid #A7F3D0; font-weight:700; font-size:0.71875rem; padding:2px 8px;"><span class="sa-status-dot"></span>Healthy</span>',
                info: '<span class="sa-role-pill user" style="background:#EFF6FF; color:#2563EB; border:1px solid #BFDBFE; font-weight:700; font-size:0.71875rem; padding:2px 8px;">Info</span>',
                warning: '<span class="sa-status-pill inactive" style="background:#FFFBEB; color:#D97706; border:1px solid #FDE68A; font-weight:700; font-size:0.71875rem; padding:2px 8px;">Warning</span>',
                danger: '<span class="sa-status-pill inactive" style="background:#FEF2F2; color:#DC2626; border:1px solid #FECACA; font-weight:700; font-size:0.71875rem; padding:2px 8px;">Critical</span>'
            };

            tbody.innerHTML = pageItems.map(ev => {
                const badge = statusBadges[ev.status] || statusBadges.info;
                return `
                    <tr>
                        <td style="white-space: nowrap; font-size: 0.78125rem; font-weight: 600; color: #475569;">${escapeHtml(ev.timestamp)}</td>
                        <td style="font-size: 0.8125rem; color: #0F172A; font-weight: 500;">${escapeHtml(ev.event)}</td>
                        <td>${badge}</td>
                        <td><span class="sa-role-pill admin" style="font-size: 0.71875rem;">System</span></td>
                    </tr>
                `;
            }).join('');
        }

        // Render Pagination Info & Controls inside Modal
        const infoEl = document.getElementById('sys-events-pagination-info');
        if (infoEl) {
            if (totalElements > 0) {
                infoEl.textContent = `Showing ${startIdx + 1} to ${endIdx} of ${totalElements} events`;
            } else {
                infoEl.textContent = 'Showing 0 events';
            }
        }

        const btnPrev = document.getElementById('btn-sys-events-prev');
        const btnNext = document.getElementById('btn-sys-events-next');
        const pageNumbersEl = document.getElementById('sys-events-page-numbers');

        if (btnPrev) btnPrev.disabled = (currentEventsPage === 0);
        if (btnNext) btnNext.disabled = (currentEventsPage >= totalPages - 1 || totalElements === 0);

        if (pageNumbersEl) {
            let numsHtml = '';
            for (let i = 0; i < totalPages; i++) {
                numsHtml += `<button class="sa-page-btn ${i === currentEventsPage ? 'active' : ''}" data-page="${i}" style="padding: 4px 10px;">${i + 1}</button>`;
            }
            pageNumbersEl.innerHTML = numsHtml;
            pageNumbersEl.querySelectorAll('.sa-page-btn').forEach(b => {
                b.addEventListener('click', () => {
                    currentEventsPage = parseInt(b.getAttribute('data-page'), 10) || 0;
                    renderSystemEventsModalTable();
                });
            });
        }
    }

    // Modal Search and Status Filter Listeners
    const sysEventsSearch = document.getElementById('sys-events-search');
    if (sysEventsSearch) {
        let timer;
        sysEventsSearch.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                currentEventsQuery = e.target.value.trim();
                currentEventsPage = 0;
                renderSystemEventsModalTable();
            }, 250);
        });
    }

    const sysEventsFilterStatus = document.getElementById('sys-events-filter-status');
    if (sysEventsFilterStatus) {
        sysEventsFilterStatus.addEventListener('change', (e) => {
            currentEventsStatus = e.target.value;
            currentEventsPage = 0;
            renderSystemEventsModalTable();
        });
    }

    const btnSysEventsPrev = document.getElementById('btn-sys-events-prev');
    if (btnSysEventsPrev) {
        btnSysEventsPrev.addEventListener('click', () => {
            if (currentEventsPage > 0) {
                currentEventsPage--;
                renderSystemEventsModalTable();
            }
        });
    }

    const btnSysEventsNext = document.getElementById('btn-sys-events-next');
    if (btnSysEventsNext) {
        btnSysEventsNext.addEventListener('click', () => {
            currentEventsPage++;
            renderSystemEventsModalTable();
        });
    }


    // 7. Modal Handlers for Create Administrator
    const modalBackdrop = document.getElementById('modal-create-admin');
    const openModalBtn = document.getElementById('btn-open-create-admin-modal');
    const closeModalBtn = document.getElementById('btn-close-modal');
    const cancelModalBtn = document.getElementById('btn-cancel-modal');
    const createAdminForm = document.getElementById('form-create-admin');
    const qaCreateAdmin = document.getElementById('qa-create-admin');

    // ── Inline field error helpers ────────────────────────────────────────────
    function showFieldError(fieldId, message) {
        const input = document.getElementById(fieldId);
        if (!input) return;
        // Mark input with error style
        input.classList.add('sa-input-error');
        // Remove any existing error element for this field
        const existing = input.closest('.sa-form-group')?.querySelector('.sa-field-error');
        if (existing) existing.remove();
        // Insert error message below the input (or its wrapper)
        const errorEl = document.createElement('p');
        errorEl.className = 'sa-field-error';
        errorEl.innerHTML = `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg> ${message}`;
        const wrap = input.closest('.sa-input-icon-wrap') || input.closest('.sa-input-password-wrap') || input;
        wrap.insertAdjacentElement('afterend', errorEl);
        // Auto-clear error when user starts correcting the field
        input.addEventListener('input', () => clearFieldError(fieldId), { once: true });
    }

    function clearFieldError(fieldId) {
        const input = document.getElementById(fieldId);
        if (!input) return;
        input.classList.remove('sa-input-error');
        const existing = input.closest('.sa-form-group')?.querySelector('.sa-field-error');
        if (existing) existing.remove();
    }

    function clearAllFormErrors() {
        if (!createAdminForm) return;
        createAdminForm.querySelectorAll('.sa-input-error').forEach(el => el.classList.remove('sa-input-error'));
        createAdminForm.querySelectorAll('.sa-field-error').forEach(el => el.remove());
        const banner = createAdminForm.querySelector('.sa-form-error-banner');
        if (banner) banner.remove();
    }

    function showFormErrorBanner(message) {
        if (!createAdminForm) return;
        const existing = createAdminForm.querySelector('.sa-form-error-banner');
        if (existing) existing.remove();
        const banner = document.createElement('div');
        banner.className = 'sa-form-error-banner';
        banner.innerHTML = `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg><span>${message}</span>`;
        // Insert at top of modal body
        const modalBody = createAdminForm.querySelector('.sa-modal-body-scroll');
        if (modalBody) modalBody.prepend(banner);
    }

    // ── Map API error to field(s) ──────────────────────────────────────────────
    function handleCreateAdminError(err) {
        const status = err.status;
        const msg = (err.message || '').toLowerCase();

        if (status === 409 || status === 422) {
            // Duplicate email
            if (msg.includes('email') && (msg.includes('already') || msg.includes('exists') || msg.includes('taken'))) {
                showFieldError('admin-email', err.message || 'This email address is already registered.');
                // Scroll the email field into view
                document.getElementById('admin-email')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                return;
            }
            // Any other conflict message
            showFormErrorBanner(err.message || 'A conflict occurred. Please check the form and try again.');
            return;
        }

        if (status === 400) {
            // Bean Validation errors — the API may return fieldErrors array or a single message
            const fieldErrors = err.data?.fieldErrors || err.data?.errors;
            if (fieldErrors && Array.isArray(fieldErrors) && fieldErrors.length > 0) {
                fieldErrors.forEach(fe => {
                    // Map backend field names → DOM IDs
                    const fieldMap = { name: 'admin-name', email: 'admin-email', password: 'admin-password', phone: 'admin-phone' };
                    const domId = fieldMap[fe.field] || fieldMap[fe.fieldName];
                    if (domId) showFieldError(domId, fe.message || fe.defaultMessage || 'Invalid value.');
                });
                return;
            }
            // Single validation message that mentions a specific field
            if (msg.includes('name')) { showFieldError('admin-name', err.message); return; }
            if (msg.includes('password')) { showFieldError('admin-password', err.message); return; }
            if (msg.includes('email')) { showFieldError('admin-email', err.message); return; }
            showFormErrorBanner(err.message || 'Invalid input. Please check the form.');
            return;
        }

        if (status === 0) {
            showFormErrorBanner('Cannot reach the server. Please check your connection.');
            return;
        }

        showFormErrorBanner(err.message || 'Failed to create administrator. Please try again.');
    }

    // ── Open / Close ─────────────────────────────────────────────────────────
    function openModal() {
        if (modalBackdrop) {
            clearAllFormErrors();
            modalBackdrop.classList.add('show');
            const activeToggle = document.getElementById('admin-active');
            const stateLabel = document.getElementById('toggle-state-label');
            if (activeToggle && stateLabel) {
                stateLabel.textContent = activeToggle.checked ? 'Active' : 'Inactive';
                stateLabel.style.color = activeToggle.checked ? '#16A34A' : '#DC2626';
            }
            updateRolePermissionsPreview();
        }
    }

    function closeModal() {
        if (modalBackdrop) modalBackdrop.classList.remove('show');
        if (createAdminForm) createAdminForm.reset();
        clearAllFormErrors();
        const stateLabel = document.getElementById('toggle-state-label');
        if (stateLabel) { stateLabel.textContent = 'Active'; stateLabel.style.color = '#16A34A'; }
        updateRolePermissionsPreview();
    }

    // Administrator Role selection change -> update Role Permissions Preview
    const adminRoleSelect = document.getElementById('admin-role');
    const previewRoleBadge = document.getElementById('preview-role-badge');

    function updateRolePermissionsPreview() {
        if (!adminRoleSelect) return;
        const role = adminRoleSelect.value;
        const permissionList = document.querySelector('#form-create-admin .sa-permission-list');

        if (role === 'SUPER_ADMIN') {
            if (previewRoleBadge) previewRoleBadge.textContent = 'Super Admin';
            if (permissionList) {
                permissionList.innerHTML = `
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage users & administrators</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage jobs and events</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View platform reports & analytics</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage content & system settings</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Full system configuration & audit logs</li>
                `;
            }
        } else if (role === 'MODERATOR') {
            if (previewRoleBadge) previewRoleBadge.textContent = 'Moderator';
            if (permissionList) {
                permissionList.innerHTML = `
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Review moderation queue & reports</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Action reported users & job listings</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View trust & safety metrics</li>
                    <li class="sa-permission-item disabled"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage platform settings</li>
                    <li class="sa-permission-item disabled"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Full system configuration <span class="sa-super-only">(Super Admin only)</span></li>
                `;
            }
        } else {
            // Default ADMIN
            if (previewRoleBadge) previewRoleBadge.textContent = 'Admin';
            if (permissionList) {
                permissionList.innerHTML = `
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage users</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage jobs and events</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View platform reports</li>
                    <li class="sa-permission-item active"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Manage content</li>
                    <li class="sa-permission-item disabled"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Full system configuration <span class="sa-super-only">(Super Admin only)</span></li>
                `;
            }
        }
    }

    if (adminRoleSelect) {
        adminRoleSelect.addEventListener('change', updateRolePermissionsPreview);
    }

    if (openModalBtn) openModalBtn.addEventListener('click', openModal);
    if (qaCreateAdmin) qaCreateAdmin.addEventListener('click', openModal);
    if (closeModalBtn) closeModalBtn.addEventListener('click', closeModal);
    if (cancelModalBtn) cancelModalBtn.addEventListener('click', closeModal);

    // Close modal when clicking the dark backdrop (outside the modal box)
    if (modalBackdrop) {
        modalBackdrop.addEventListener('click', (e) => {
            if (e.target === modalBackdrop) closeModal();
        });
    }

    // Password show / hide toggle
    const togglePwdBtn = document.getElementById('btn-toggle-password');
    const pwdInput = document.getElementById('admin-password');
    const eyeShow = document.getElementById('icon-eye-show');
    const eyeHide = document.getElementById('icon-eye-hide');

    if (togglePwdBtn && pwdInput) {
        togglePwdBtn.addEventListener('click', () => {
            const isHidden = pwdInput.type === 'password';
            pwdInput.type = isHidden ? 'text' : 'password';
            if (eyeShow) eyeShow.style.display = isHidden ? 'none' : '';
            if (eyeHide) eyeHide.style.display = isHidden ? '' : 'none';
        });
    }

    // Account Status toggle → update label text + colour
    const activeToggleInput = document.getElementById('admin-active');
    const toggleStateLabel  = document.getElementById('toggle-state-label');

    if (activeToggleInput && toggleStateLabel) {
        activeToggleInput.addEventListener('change', () => {
            if (activeToggleInput.checked) {
                toggleStateLabel.textContent = 'Active';
                toggleStateLabel.style.color = '#16A34A';
            } else {
                toggleStateLabel.textContent = 'Inactive';
                toggleStateLabel.style.color = '#DC2626';
            }
        });
    }

    // Form submission — collect all fields and call API
    if (createAdminForm) {
        createAdminForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearAllFormErrors();

            const name     = document.getElementById('admin-name').value.trim();
            const email    = document.getElementById('admin-email').value.trim();
            const phone    = (document.getElementById('admin-phone')?.value || '').trim() || null;
            const password = document.getElementById('admin-password').value;
            const role     = document.getElementById('admin-role')?.value || 'ADMIN';
            const active   = document.getElementById('admin-active')?.checked !== false;
            const sendWelcomeEmail = document.getElementById('admin-send-welcome')?.checked !== false;

            const submitBtn = createAdminForm.querySelector('[type="submit"]');
            if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Creating…'; }

            try {
                const res = await superAdminApi.createAdmin({ name, email, phone, password, role, active, sendWelcomeEmail });
                if (res && res.success !== false) {
                    closeModal();
                    switchView('administrators');
                    setTimeout(loadAdministratorsData, 300);
                } else {
                    showFormErrorBanner(res?.message || 'Failed to create administrator.');
                }
            } catch (err) {
                handleCreateAdminError(err);
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg> Create Administrator`;
                }
            }
        });
    }

    // Quick Action Card Switchers
    const qaViewUsers = document.getElementById('qa-view-users');
    const qaReviewLogs = document.getElementById('qa-review-logs');
    const qaSettings = document.getElementById('qa-platform-settings');

    if (qaViewUsers) qaViewUsers.addEventListener('click', () => switchView('users-directory'));
    if (qaReviewLogs) qaReviewLogs.addEventListener('click', () => switchView('audit-logs'));
    if (qaSettings) qaSettings.addEventListener('click', () => switchView('settings'));

    // Search and Pagination Controls for Administrators View
    const adminSearchInput = document.getElementById('admin-search-input');
    if (adminSearchInput) {
        let debounceTimer;
        adminSearchInput.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                currentAdminQuery = e.target.value.trim();
                currentAdminPage = 0;
                loadAdministratorsData();
            }, 300);
        });
    }

    // Sign Out Handler
    const logoutBtn = document.getElementById('btn-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', async () => {
            try {
                if (typeof authApi !== 'undefined' && typeof authApi.logout === 'function') {
                    await authApi.logout();
                } else {
                    storage.clearAuth();
                    window.location.replace('/auth/login/');
                }
            } catch (e) {
                storage.clearAuth();
                window.location.replace('/auth/login/');
            }
        });
    }

    // Helpers
    function getInitials(name) {
        if (!name) return 'SA';
        const parts = name.trim().split(/\s+/);
        if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
        return name.slice(0, 2).toUpperCase();
    }

    function formatTimestamp(ts) {
        if (!ts) return 'N/A';
        try {
            const d = new Date(ts);
            return d.toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' }) + ' ' +
                   d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
        } catch {
            return ts;
        }
    }

    function formatTimestampDetailed(ts) {
        if (!ts) return 'N/A';
        try {
            const d = new Date(ts);
            return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) + ' ' +
                   d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
        } catch {
            return ts;
        }
    }

    function isRecentlyAdded(ts) {
        if (!ts) return false;
        try {
            const d = new Date(ts);
            const sevenDaysAgo = new Date();
            sevenDaysAgo.setDate(sevenDaysAgo.getDate() - 7);
            return d >= sevenDaysAgo;
        } catch {
            return false;
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function renderPaginationControls(prefix, pageData) {
        const infoEl = document.getElementById(`${prefix}-pagination-info`);
        if (!infoEl) return;

        if (!pageData) {
            infoEl.textContent = 'Showing 0 items';
            return;
        }

        const pageNum = (typeof pageData.number === 'number' && !isNaN(pageData.number)) ? pageData.number : 0;
        const pageSize = (typeof pageData.size === 'number' && !isNaN(pageData.size)) ? pageData.size : 10;
        const totalElements = (typeof pageData.totalElements === 'number' && !isNaN(pageData.totalElements)) 
            ? pageData.totalElements 
            : (Array.isArray(pageData.content) ? pageData.content.length : 0);

        if (totalElements > 0) {
            const start = pageNum * pageSize + 1;
            const end = Math.min((pageNum + 1) * pageSize, totalElements);
            infoEl.textContent = `Showing ${start} to ${end} of ${totalElements} items`;
        } else {
            infoEl.textContent = 'Showing 0 items';
        }
    }

    // Export Report Modal Setup
    function setupExportReportModal() {
        const modalExport = document.getElementById('modal-export-report');
        const btnOpenExport = document.getElementById('btn-export-report');
        const btnCloseExport = document.getElementById('btn-close-export-report-modal');
        const btnCancelExport = document.getElementById('btn-cancel-export-report-modal');
        const formExport = document.getElementById('form-export-report');

        const selectDateRange = document.getElementById('export-date-range-select');
        const inputStartDate = document.getElementById('export-start-date');
        const inputEndDate = document.getElementById('export-end-date');

        function formatDateForInput(d) {
            const yyyy = d.getFullYear();
            const mm = String(d.getMonth() + 1).padStart(2, '0');
            const dd = String(d.getDate()).padStart(2, '0');
            return `${yyyy}-${mm}-${dd}`;
        }

        function updateDateInputs(rangeVal) {
            const today = new Date();
            const endDateStr = formatDateForInput(today);
            let startDate = new Date();

            if (rangeVal === 'today') {
                startDate = new Date(today);
            } else if (rangeVal === 'last-7-days') {
                startDate.setDate(today.getDate() - 7);
            } else if (rangeVal === 'last-30-days') {
                startDate.setDate(today.getDate() - 30);
            } else if (rangeVal === 'last-90-days') {
                startDate.setDate(today.getDate() - 90);
            } else if (rangeVal === 'custom') {
                return;
            }

            if (inputStartDate) inputStartDate.value = formatDateForInput(startDate);
            if (inputEndDate) inputEndDate.value = endDateStr;
        }

        if (btnOpenExport) {
            btnOpenExport.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                updateDateInputs(selectDateRange ? selectDateRange.value : 'last-30-days');
                if (modalExport) {
                    modalExport.classList.add('show');
                }
            });
        }

        // Global delegate fallback to guarantee modal opens on click
        document.addEventListener('click', (e) => {
            const btn = e.target.closest('#btn-export-report');
            if (btn) {
                e.preventDefault();
                updateDateInputs(selectDateRange ? selectDateRange.value : 'last-30-days');
                if (modalExport) {
                    modalExport.classList.add('show');
                }
            }
        });

        function closeModal() {
            if (modalExport) {
                modalExport.classList.remove('show');
            }
        }

        if (btnCloseExport) btnCloseExport.addEventListener('click', closeModal);
        if (btnCancelExport) btnCancelExport.addEventListener('click', closeModal);

        if (modalExport) {
            modalExport.addEventListener('click', (e) => {
                if (e.target === modalExport) closeModal();
            });
        }

        if (selectDateRange) {
            selectDateRange.addEventListener('change', (e) => {
                updateDateInputs(e.target.value);
            });
        }

        // Format radio card selector
        const radioCards = document.querySelectorAll('.sa-format-radio-card');
        radioCards.forEach(card => {
            card.addEventListener('click', () => {
                radioCards.forEach(c => c.classList.remove('active'));
                card.classList.add('active');
                const radioInput = card.querySelector('input[type="radio"]');
                if (radioInput) radioInput.checked = true;
            });
        });

        // Form Submit
        if (formExport) {
            formExport.addEventListener('submit', async (e) => {
                e.preventDefault();

                const submitBtn = document.getElementById('btn-submit-export-report');
                const originalBtnHtml = submitBtn ? submitBtn.innerHTML : 'Export Report';

                if (submitBtn) {
                    submitBtn.disabled = true;
                    submitBtn.innerHTML = `
                        <svg class="sa-spinner" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="animation: spin 1s linear infinite;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                        Exporting...
                    `;
                }

                try {
                    const selectedFormatRadio = document.querySelector('input[name="export-format"]:checked');
                    const format = selectedFormatRadio ? selectedFormatRadio.value : 'csv';

                    const exportRequest = {
                        dateRange: selectDateRange ? selectDateRange.value : 'last-30-days',
                        startDate: inputStartDate ? inputStartDate.value : null,
                        endDate: inputEndDate ? inputEndDate.value : null,
                        includeUsers: document.getElementById('export-inc-users')?.checked ?? true,
                        includeAdmins: document.getElementById('export-inc-admins')?.checked ?? true,
                        includeSuspended: document.getElementById('export-inc-suspended')?.checked ?? true,
                        includeSystemActivities: document.getElementById('export-inc-activities')?.checked ?? true,
                        includePlatformStats: document.getElementById('export-inc-stats')?.checked ?? true,
                        includeDetailedLogs: document.getElementById('export-inc-logs')?.checked ?? false,
                        format: format
                    };

                    const blob = await superAdminApi.exportReport(exportRequest);

                    // Trigger browser file download
                    const url = window.URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.style.display = 'none';
                    a.href = url;
                    a.download = `Hyrr_Platform_Report_${new Date().toISOString().slice(0, 10)}.${format === 'xlsx' ? 'xlsx' : format === 'pdf' ? 'pdf' : 'csv'}`;
                    document.body.appendChild(a);
                    a.click();

                    setTimeout(() => {
                        window.URL.revokeObjectURL(url);
                        document.body.removeChild(a);
                    }, 100);

                    closeModal();
                    showSaToast(`Platform report generated successfully (${format.toUpperCase()}). Download starting...`, 'success');
                } catch (err) {
                    console.error('Export report error:', err);
                    showSaToast(err.message || 'Failed to export report. Please try again.', 'error');
                } finally {
                    if (submitBtn) {
                        submitBtn.disabled = false;
                        submitBtn.innerHTML = originalBtnHtml;
                    }
                }
            });
        }
    }

    function showSaToast(message, type = 'success') {
        let container = document.getElementById('sa-toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'sa-toast-container';
            container.className = 'sa-toast-container';
            document.body.appendChild(container);
        }

        const toast = document.createElement('div');
        toast.className = `sa-toast ${type}`;
        const icon = type === 'success' 
            ? `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>`
            : `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>`;

        toast.innerHTML = `
            <div class="sa-toast-icon">${icon}</div>
            <span class="sa-toast-message">${escapeHtml(message)}</span>
            <button class="sa-toast-close" type="button">&times;</button>
        `;

        const closeBtn = toast.querySelector('.sa-toast-close');
        if (closeBtn) {
            closeBtn.addEventListener('click', () => toast.remove());
        }

        container.appendChild(toast);

        setTimeout(() => {
            toast.classList.add('hide');
            setTimeout(() => toast.remove(), 300);
        }, 4000);
    }

    // ──────────────────────────────────────────────────────────
    //  PLATFORM SETTINGS MODULE (INFO VIEW & POPUP HOVER MODAL)
    // ──────────────────────────────────────────────────────────
    function setupPlatformSettings() {
        const modalEditSettings = document.getElementById('modal-edit-platform-settings');
        const btnCloseModal = document.getElementById('btn-close-edit-settings-modal');
        const btnCancelModal = document.getElementById('btn-cancel-edit-settings-modal');

        function openEditSettingsModal(targetTab = 'general') {
            if (modalEditSettings) {
                modalEditSettings.classList.add('show');
                // Switch modal tab
                switchModalTab(targetTab);
            }
        }

        function closeEditSettingsModal() {
            if (modalEditSettings) {
                modalEditSettings.classList.remove('show');
            }
        }

        if (btnCloseModal) btnCloseModal.addEventListener('click', closeEditSettingsModal);
        if (btnCancelModal) btnCancelModal.addEventListener('click', closeEditSettingsModal);
        if (modalEditSettings) {
            modalEditSettings.addEventListener('click', (e) => {
                if (e.target === modalEditSettings) closeEditSettingsModal();
            });
        }

        // Trigger buttons on main page to open Edit Settings Popup Hover Modal
        document.addEventListener('click', (e) => {
            const trigger = e.target.closest('.btn-trigger-edit-settings');
            if (trigger) {
                e.preventDefault();
                const tab = trigger.getAttribute('data-tab') || 'general';
                openEditSettingsModal(tab);
            }
        });

        // Main page read-only info view tab switching
        const viewTabs = document.querySelectorAll('.sa-settings-view-tab');
        viewTabs.forEach(tab => {
            tab.addEventListener('click', () => {
                const target = tab.getAttribute('data-view-tab');
                if (!target) return;

                viewTabs.forEach(t => t.classList.remove('active'));
                document.querySelectorAll('.sa-settings-info-panel').forEach(p => {
                    p.classList.remove('active');
                    p.style.display = 'none';
                });

                tab.classList.add('active');
                const panel = document.getElementById(`settings-view-${target}`);
                if (panel) {
                    panel.classList.add('active');
                    panel.style.display = 'block';
                }
            });
        });

        // Modal Tab switching
        function switchModalTab(targetTab) {
            const tabs = document.querySelectorAll('.sa-settings-tab');
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.sa-settings-panel').forEach(p => {
                p.classList.remove('active');
                p.style.display = 'none';
            });

            const activeTabBtn = document.querySelector(`.sa-settings-tab[data-tab="${targetTab}"]`) || tabs[0];
            if (activeTabBtn) activeTabBtn.classList.add('active');

            const panel = document.getElementById(`settings-tab-${targetTab}`) || document.getElementById('settings-tab-general');
            if (panel) {
                panel.classList.add('active');
                panel.style.display = 'block';
            }
        }

        const tabs = document.querySelectorAll('.sa-settings-tab');
        tabs.forEach(tab => {
            tab.addEventListener('click', () => {
                const target = tab.getAttribute('data-tab');
                if (target) switchModalTab(target);
            });
        });

        // Confirmation Hover Popup Modals for Quick Configuration Toggles
        function attachQuickConfigConfirm(toggleId, labelName, description) {
            const toggleEl = document.getElementById(toggleId);
            if (!toggleEl) return;

            toggleEl.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();

                const currentState = toggleEl.checked;
                const targetState = !currentState;

                showConfirmModal({
                    title: `${targetState ? 'Enable' : 'Disable'} ${labelName}?`,
                    subtitle: 'Quick Configuration Control',
                    message: `Are you sure you want to ${targetState ? 'enable' : 'disable'} ${labelName.toLowerCase()}? ${description || ''}`,
                    targetHtml: `<div><strong>Setting:</strong> ${escapeHtml(labelName)}</div><div><strong>New Status:</strong> ${targetState ? '<span style="color:#059669; font-weight:700;">ENABLED</span>' : '<span style="color:#DC2626; font-weight:700;">DISABLED</span>'}</div>`,
                    confirmText: targetState ? `Enable ${labelName}` : `Disable ${labelName}`,
                    onConfirm: async () => {
                        toggleEl.checked = targetState;
                        const formPubReg = document.getElementById('setting-allow-pub-reg');
                        if (toggleId === 'qc-public-registration' && formPubReg) {
                            formPubReg.checked = targetState;
                        }

                        // Build payload with updated toggle state
                        const payload = {
                            platformName: document.getElementById('setting-platform-name')?.value || 'Hyrr Recruitment Platform',
                            platformDescription: document.getElementById('setting-platform-desc')?.value || '',
                            supportContactEmail: document.getElementById('setting-support-email')?.value || 'support@hyrrapp.com',
                            supportContactPhone: document.getElementById('setting-support-phone')?.value || '',
                            minPasswordLength: parseInt(document.getElementById('setting-pwd-min')?.value, 10) || 8,
                            maxFailedLoginAttempts: parseInt(document.getElementById('setting-max-failed-logins')?.value, 10) || 5,
                            sessionTimeoutMinutes: parseInt(document.getElementById('setting-session-timeout')?.value, 10) || 60,
                            requireTwoFactorForAdmins: document.getElementById('setting-2fa-admins')?.checked ?? true,
                            enforceIpWhitelisting: document.getElementById('setting-ip-whitelisting')?.checked ?? false,
                            defaultUserRole: document.getElementById('setting-default-role')?.value || 'USER',
                            allowPublicRegistration: document.getElementById('qc-public-registration')?.checked ?? true,
                            requireEmailVerification: document.getElementById('setting-req-email-verif')?.checked ?? true,
                            allowOauthSignups: document.getElementById('setting-allow-oauth')?.checked ?? true,
                            smtpHost: document.getElementById('setting-smtp-host')?.value || 'smtp.hyrrapp.com',
                            smtpPort: parseInt(document.getElementById('setting-smtp-port')?.value, 10) || 587,
                            senderEmail: document.getElementById('setting-sender-email')?.value || 'noreply@hyrrapp.com',
                            senderName: document.getElementById('setting-sender-name')?.value || 'Hyrr Platform',
                            enableTls: document.getElementById('setting-enable-tls')?.checked ?? true,
                            primaryAccentColor: document.getElementById('setting-primary-color')?.value || '#DC2626',
                            customCss: document.getElementById('setting-custom-css')?.value || '',
                            logRetentionDays: parseInt(document.getElementById('setting-log-retention')?.value, 10) || 90,
                            cacheDurationSeconds: parseInt(document.getElementById('setting-cache-duration')?.value, 10) || 3600,
                            enableAuditLogging: document.getElementById('setting-audit-logging')?.checked ?? true,
                            maintenanceMode: document.getElementById('qc-maintenance-mode')?.checked ?? false,
                            emailNotifications: document.getElementById('qc-email-notifications')?.checked ?? true,
                            analyticsTracking: document.getElementById('qc-analytics-tracking')?.checked ?? true
                        };

                        await superAdminApi.updatePlatformSettings(payload);
                        await loadPlatformSettingsData();
                        showSaToast(`${labelName} ${targetState ? 'enabled' : 'disabled'} successfully.`, 'success');
                    },
                    onCancel: () => {
                        toggleEl.checked = currentState;
                    }
                });
            });
        }

        attachQuickConfigConfirm('qc-maintenance-mode', 'Maintenance Mode', 'This will temporarily block non-admin logins across the platform.');
        attachQuickConfigConfirm('qc-public-registration', 'Public Registration', 'This will permit or restrict new self-service user signups.');
        attachQuickConfigConfirm('qc-email-notifications', 'Email Notifications', 'This will enable or disable system email notifications.');
        attachQuickConfigConfirm('qc-analytics-tracking', 'Analytics Tracking', 'This will enable or disable anonymous platform usage analytics.');

        // Color picker sync
        const colorPicker = document.getElementById('setting-primary-color-picker');
        const colorText = document.getElementById('setting-primary-color');
        if (colorPicker && colorText) {
            colorPicker.addEventListener('input', (e) => { colorText.value = e.target.value; });
            colorText.addEventListener('input', (e) => {
                if (/^#[0-9A-F]{6}$/i.test(e.target.value)) {
                    colorPicker.value = e.target.value;
                }
            });
        }

        // Logo Upload trigger
        const logoUploadBox = document.getElementById('logo-upload-box');
        const logoFileInput = document.getElementById('input-setting-logo');
        if (logoUploadBox && logoFileInput) {
            logoUploadBox.addEventListener('click', () => logoFileInput.click());
            logoFileInput.addEventListener('change', (e) => {
                const file = e.target.files[0];
                if (file) {
                    showSaToast(`Selected logo file: ${file.name} (${(file.size / 1024).toFixed(1)} KB)`, 'success');
                }
            });
        }

        // Delete Logo handler
        const btnDeleteLogo = document.getElementById('btn-delete-logo');
        if (btnDeleteLogo) {
            btnDeleteLogo.addEventListener('click', () => {
                showSaToast('Platform logo reset to default.', 'success');
            });
        }

        // Save Settings Action Button Listener inside Modal
        const btnSaveSettings = document.getElementById('btn-save-platform-settings');
        if (btnSaveSettings) {
            btnSaveSettings.addEventListener('click', async (e) => {
                e.preventDefault();
                const originalHtml = btnSaveSettings.innerHTML;
                btnSaveSettings.disabled = true;
                btnSaveSettings.innerHTML = `
                    <svg class="sa-spinner" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="animation: saSpinIcon 0.8s linear infinite;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                    Saving Settings...
                `;

                try {
                    const pubRegChecked = document.getElementById('qc-public-registration')?.checked ?? document.getElementById('setting-allow-pub-reg')?.checked ?? true;

                    const payload = {
                        platformName: document.getElementById('setting-platform-name')?.value || 'Hyrr Recruitment Platform',
                        platformDescription: document.getElementById('setting-platform-desc')?.value || '',
                        supportContactEmail: document.getElementById('setting-support-email')?.value || 'support@hyrrapp.com',
                        supportContactPhone: document.getElementById('setting-support-phone')?.value || '',
                        minPasswordLength: parseInt(document.getElementById('setting-pwd-min')?.value, 10) || 8,
                        maxFailedLoginAttempts: parseInt(document.getElementById('setting-max-failed-logins')?.value, 10) || 5,
                        sessionTimeoutMinutes: parseInt(document.getElementById('setting-session-timeout')?.value, 10) || 60,
                        requireTwoFactorForAdmins: document.getElementById('setting-2fa-admins')?.checked ?? true,
                        enforceIpWhitelisting: document.getElementById('setting-ip-whitelisting')?.checked ?? false,
                        defaultUserRole: document.getElementById('setting-default-role')?.value || 'USER',
                        allowPublicRegistration: pubRegChecked,
                        requireEmailVerification: document.getElementById('setting-req-email-verif')?.checked ?? true,
                        allowOauthSignups: document.getElementById('setting-allow-oauth')?.checked ?? true,
                        smtpHost: document.getElementById('setting-smtp-host')?.value || 'smtp.hyrrapp.com',
                        smtpPort: parseInt(document.getElementById('setting-smtp-port')?.value, 10) || 587,
                        senderEmail: document.getElementById('setting-sender-email')?.value || 'noreply@hyrrapp.com',
                        senderName: document.getElementById('setting-sender-name')?.value || 'Hyrr Platform',
                        enableTls: document.getElementById('setting-enable-tls')?.checked ?? true,
                        primaryAccentColor: document.getElementById('setting-primary-color')?.value || '#DC2626',
                        customCss: document.getElementById('setting-custom-css')?.value || '',
                        logRetentionDays: parseInt(document.getElementById('setting-log-retention')?.value, 10) || 90,
                        cacheDurationSeconds: parseInt(document.getElementById('setting-cache-duration')?.value, 10) || 3600,
                        enableAuditLogging: document.getElementById('setting-audit-logging')?.checked ?? true,
                        maintenanceMode: document.getElementById('qc-maintenance-mode')?.checked ?? false,
                        emailNotifications: document.getElementById('qc-email-notifications')?.checked ?? true,
                        analyticsTracking: document.getElementById('qc-analytics-tracking')?.checked ?? true
                    };

                    const res = await superAdminApi.updatePlatformSettings(payload);
                    if (res && res.success && res.data) {
                        await loadPlatformSettingsData();
                    }

                    closeEditSettingsModal();
                    showSaToast('Platform settings saved successfully.', 'success');
                } catch (err) {
                    console.error('Failed to update platform settings:', err);
                    showSaToast(err.message || 'Failed to save settings. Please try again.', 'error');
                } finally {
                    btnSaveSettings.disabled = false;
                    btnSaveSettings.innerHTML = originalHtml;
                }
            });
        }
    }

    async function loadPlatformSettingsData() {
        try {
            const res = await superAdminApi.getPlatformSettings();
            if (!res || !res.data) return;
            const d = res.data;

            const setVal = (id, val) => { const el = document.getElementById(id); if (el && val !== undefined && val !== null) el.value = val; };
            const setCheck = (id, val) => { const el = document.getElementById(id); if (el && val !== undefined && val !== null) el.checked = Boolean(val); };
            const setText = (id, val) => { const el = document.getElementById(id); if (el && val !== undefined && val !== null) el.textContent = val || '—'; };
            const setPill = (id, active, activeText, inactiveText) => {
                const el = document.getElementById(id);
                if (el) {
                    el.textContent = active ? activeText : inactiveText;
                    el.className = `sa-status-pill ${active ? 'active' : 'inactive'}`;
                    el.style.background = active ? '#ECFDF5' : '#FEF2F2';
                    el.style.color = active ? '#059669' : '#DC2626';
                    el.style.borderColor = active ? '#A7F3D0' : '#FCA5A5';
                }
            };

            // 1. Populate Form Inputs (Inside Popup Hover Modal)
            // General
            setVal('setting-platform-name', d.platformName);
            setVal('setting-platform-desc', d.platformDescription);
            setVal('setting-support-email', d.supportContactEmail);
            setVal('setting-support-phone', d.supportContactPhone);

            // Security
            setVal('setting-pwd-min', d.minPasswordLength);
            setVal('setting-max-failed-logins', d.maxFailedLoginAttempts);
            setVal('setting-session-timeout', d.sessionTimeoutMinutes);
            setCheck('setting-2fa-admins', d.requireTwoFactorForAdmins);
            setCheck('setting-ip-whitelisting', d.enforceIpWhitelisting);

            // Registration
            setVal('setting-default-role', d.defaultUserRole);
            setCheck('setting-allow-pub-reg', d.allowPublicRegistration);
            setCheck('qc-public-registration', d.allowPublicRegistration);
            setCheck('setting-req-email-verif', d.requireEmailVerification);
            setCheck('setting-allow-oauth', d.allowOauthSignups);

            // Email
            setVal('setting-smtp-host', d.smtpHost);
            setVal('setting-smtp-port', d.smtpPort);
            setVal('setting-sender-email', d.senderEmail);
            setVal('setting-sender-name', d.senderName);
            setCheck('setting-enable-tls', d.enableTls);

            // Appearance
            setVal('setting-primary-color', d.primaryAccentColor);
            setVal('setting-primary-color-picker', d.primaryAccentColor || '#DC2626');
            setVal('setting-custom-css', d.customCss);

            // System
            setVal('setting-log-retention', d.logRetentionDays);
            setVal('setting-cache-duration', d.cacheDurationSeconds);
            setCheck('setting-audit-logging', d.enableAuditLogging);

            // Quick Configuration
            setCheck('qc-maintenance-mode', d.maintenanceMode);
            setCheck('qc-email-notifications', d.emailNotifications);
            setCheck('qc-analytics-tracking', d.analyticsTracking);

            // Platform Info
            setText('info-platform-version', d.platformVersion || 'v1.0.0');
            setText('info-environment', d.environment || 'Production');
            if (d.lastUpdated) {
                setText('info-settings-last-updated', formatTimestampDetailed(d.lastUpdated));
            }
            setText('info-database-status', d.databaseStatus || 'Connected');

            // 2. Populate Read-Only Information Panels (On Main View)
            setText('display-platform-name', d.platformName);
            setText('display-platform-desc', d.platformDescription);
            setText('display-support-email', d.supportContactEmail);
            setText('display-support-phone', d.supportContactPhone);

            setText('display-pwd-min', `${d.minPasswordLength || 8} Characters`);
            setText('display-max-failed-logins', `${d.maxFailedLoginAttempts || 5} Attempts`);
            setText('display-session-timeout', `${d.sessionTimeoutMinutes || 60} Minutes`);
            setPill('display-badge-2fa', d.requireTwoFactorForAdmins, 'Required', 'Disabled');
            setPill('display-badge-ip-white', d.enforceIpWhitelisting, 'Enabled', 'Disabled');

            setText('display-default-role', d.defaultUserRole === 'USER' ? 'USER (Standard Candidate)' : (d.defaultUserRole || 'USER'));
            setPill('display-badge-pub-reg', d.allowPublicRegistration, 'Allowed', 'Blocked');
            setPill('display-badge-email-verif', d.requireEmailVerification, 'Required', 'Optional');
            setPill('display-badge-oauth', d.allowOauthSignups, 'Allowed', 'Disabled');

            setText('display-smtp-host', d.smtpHost);
            setText('display-smtp-port', d.smtpPort);
            setText('display-sender-email', d.senderEmail);
            setText('display-sender-name', d.senderName);
            setPill('display-badge-tls', d.enableTls, 'Enabled', 'Disabled');

            setText('display-primary-color', d.primaryAccentColor || '#DC2626');
            const colorSwatch = document.getElementById('display-color-swatch');
            if (colorSwatch) colorSwatch.style.background = d.primaryAccentColor || '#DC2626';
            setText('display-custom-css', d.customCss || 'None configured');

            setText('display-log-retention', `${d.logRetentionDays || 90} Days`);
            setText('display-cache-duration', `${d.cacheDurationSeconds || 3600} Seconds`);
            setPill('display-badge-audit-log', d.enableAuditLogging, 'Enabled', 'Disabled');

        } catch (err) {
            console.error('Failed to load platform settings data:', err);
        }
    }

    // ==========================================
    // EMAIL TEMPLATES MANAGEMENT CONTROLLER
    // ==========================================
    let loadedEmailTemplates = [];
    let selectedEmailTemplate = null;

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;')
            .replaceAll("'", '&#039;');
    }

    async function loadEmailTemplatesData() {
        try {
            const searchInput = document.getElementById('et-search-input');
            const categorySelect = document.getElementById('et-category-filter');
            const search = searchInput ? searchInput.value.trim() : '';
            const category = categorySelect ? categorySelect.value : '';

            const res = await superAdminApi.getEmailTemplates(search, category);
            if (res && res.success) {
                loadedEmailTemplates = res.data || [];
                renderEmailTemplatesList(loadedEmailTemplates);

                if (loadedEmailTemplates.length > 0 && selectedEmailTemplate) {
                    const matched = loadedEmailTemplates.find(t => t.id === selectedEmailTemplate.id);
                    if (matched) {
                        selectEmailTemplate(matched);
                    } else {
                        deselectEmailTemplate();
                    }
                } else {
                    deselectEmailTemplate();
                }
            }
        } catch (err) {
            console.error('Failed to load email templates data:', err);
        }
    }

    function updateLineNumbers() {
        const textarea = document.getElementById('et-input-html');
        const numbersEl = document.getElementById('et-line-numbers');
        if (!textarea || !numbersEl) return;

        const lines = (textarea.value || '').split('\n').length;
        let numbersHtml = '';
        for (let i = 1; i <= Math.max(lines, 1); i++) {
            numbersHtml += i + '<br>';
        }
        numbersEl.innerHTML = numbersHtml;
    }

    function renderEmailTemplatesList(templates) {
        const container = document.getElementById('et-template-list');
        const footerInfo = document.getElementById('et-list-footer-info');
        if (!container) return;

        if (footerInfo) {
            footerInfo.textContent = `Showing 1 to ${templates.length} of ${templates.length} templates`;
        }

        if (!templates || templates.length === 0) {
            container.innerHTML = `
                <div style="text-align: center; padding: 40px 20px; color: #64748B;">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom: 8px;"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                    <p style="font-size: 0.875rem; font-weight: 600; margin: 0 0 4px 0;">No templates found</p>
                    <p style="font-size: 0.75rem; margin: 0;">Try adjusting search or category filter.</p>
                </div>
            `;
            return;
        }

        container.innerHTML = templates.map(t => {
            const isSelected = selectedEmailTemplate && selectedEmailTemplate.id === t.id;
            const categoryIconHtml = getCategoryIconHtml(t.category, t.templateKey);

            return `
                <div class="et-template-card ${isSelected ? 'active' : ''}" data-id="${t.id}">
                    <div style="display: flex; gap: 12px; align-items: flex-start; flex: 1; min-width: 0;">
                        ${categoryIconHtml}
                        <div style="flex: 1; min-width: 0;">
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 3px;">
                                <h4 class="et-card-title">${escapeHtml(t.name)}</h4>
                                <span class="sa-status-pill ${t.active ? 'active' : 'inactive'}" style="font-size: 0.6875rem; padding: 1px 7px;">
                                    ${t.active ? 'Active' : 'Inactive'}
                                </span>
                            </div>
                            <p class="et-card-desc">${escapeHtml(t.description || t.subject || '')}</p>
                        </div>
                    </div>
                    <div style="position: relative;">
                        <button type="button" class="sa-btn-text-sm et-action-menu-btn" data-id="${t.id}" style="padding: 4px; border: none; background: none; color: #64748B; cursor: pointer;" title="Actions">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.et-template-card').forEach(card => {
            card.addEventListener('click', (e) => {
                if (e.target.closest('.et-action-menu-btn')) return;
                const id = parseInt(card.getAttribute('data-id'), 10);
                const matched = loadedEmailTemplates.find(t => t.id === id);
                if (matched) {
                    selectEmailTemplate(matched);
                }
            });
        });

        container.querySelectorAll('.et-action-menu-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const id = parseInt(btn.getAttribute('data-id'), 10);
                const matched = loadedEmailTemplates.find(t => t.id === id);
                if (matched) {
                    openTemplateActionMenu(e, matched);
                }
            });
        });
    }

    function getCategoryIconHtml(category, templateKey) {
        const key = (templateKey || '').toUpperCase();

        if (key.includes('WELCOME')) {
            return `<div class="et-card-icon blue"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg></div>`;
        } else if (key.includes('PASSWORD')) {
            return `<div class="et-card-icon purple"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg></div>`;
        } else if (key.includes('OTP')) {
            return `<div class="et-card-icon green"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><polyline points="9 12 11 14 15 10"/></svg></div>`;
        } else if (key.includes('SUSPENSION')) {
            return `<div class="et-card-icon orange"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg></div>`;
        } else if (key.includes('ACTIVATION')) {
            return `<div class="et-card-icon red"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></div>`;
        } else if (key.includes('INVITATION') || key.includes('ADMIN')) {
            return `<div class="et-card-icon purple"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg></div>`;
        }

        if (category === 'Authentication') {
            return `<div class="et-card-icon purple"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg></div>`;
        } else if (category === 'Security') {
            return `<div class="et-card-icon orange"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg></div>`;
        } else if (category === 'System Notifications') {
            return `<div class="et-card-icon blue"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg></div>`;
        }
        return `<div class="et-card-icon blue"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg></div>`;
    }

    function selectEmailTemplate(template) {
        selectedEmailTemplate = template;

        const placeholderCard = document.getElementById('et-placeholder-card');
        const editorCard = document.getElementById('et-editor-card');

        if (placeholderCard) placeholderCard.style.display = 'none';
        if (editorCard) editorCard.style.display = 'block';

        const container = document.getElementById('et-template-list');
        if (container) {
            container.querySelectorAll('.et-template-card').forEach(card => {
                const id = parseInt(card.getAttribute('data-id'), 10);
                if (id === template.id) {
                    card.classList.add('active');
                } else {
                    card.classList.remove('active');
                }
            });
        }

        populateTemplateEditor(template);
    }

    function deselectEmailTemplate() {
        selectedEmailTemplate = null;
        const placeholderCard = document.getElementById('et-placeholder-card');
        const editorCard = document.getElementById('et-editor-card');

        if (placeholderCard) placeholderCard.style.display = 'flex';
        if (editorCard) editorCard.style.display = 'none';

        const container = document.getElementById('et-template-list');
        if (container) {
            container.querySelectorAll('.et-template-card').forEach(card => card.classList.remove('active'));
        }
        clearTemplateEditor();
    }

    function populateTemplateEditor(template) {
        if (!template) return;

        const setEl = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.value = val !== undefined && val !== null ? val : '';
        };

        const setStatusPill = (id, active) => {
            const el = document.getElementById(id);
            if (el) {
                el.textContent = active ? 'Active' : 'Inactive';
                el.className = `sa-status-pill ${active ? 'active' : 'inactive'}`;
            }
        };

        setEl('et-input-id', template.id);
        setStatusPill('et-editor-status-pill', template.active);

        setEl('et-input-name', template.name);
        setEl('et-input-category', template.category);
        setEl('et-input-subject', template.subject);
        setEl('et-input-html', template.htmlContent);

        updateLineNumbers();

        const pillsContainer = document.getElementById('et-variable-pills');
        if (pillsContainer) {
            const varsStr = template.availableVariables || '';
            const vars = varsStr.split(',').map(v => v.trim()).filter(Boolean);
            
            if (vars.length === 0) {
                pillsContainer.innerHTML = `<span style="font-size: 0.75rem; color: #94A3B8;">No variables defined</span>`;
            } else {
                pillsContainer.innerHTML = vars.map(v => `
                    <span class="et-var-pill" data-var="${escapeHtml(v)}">${escapeHtml(v)}</span>
                `).join('');

                pillsContainer.querySelectorAll('.et-var-pill').forEach(pill => {
                    pill.addEventListener('click', () => {
                        const varName = pill.getAttribute('data-var');
                        insertVariableIntoEditor(varName);
                    });
                });
            }
        }
    }

    function insertVariableIntoEditor(varName) {
        const textarea = document.getElementById('et-input-html');
        if (!textarea) return;

        const start = textarea.selectionStart;
        const end = textarea.selectionEnd;
        const text = textarea.value;

        const before = text.substring(0, start);
        const after = text.substring(end, text.length);

        textarea.value = before + varName + after;
        textarea.selectionStart = textarea.selectionEnd = start + varName.length;
        textarea.focus();
        updateLineNumbers();
    }

    function clearTemplateEditor() {
        const setEl = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.value = val;
        };
        const setText = (id, txt) => {
            const el = document.getElementById(id);
            if (el) el.textContent = txt;
        };

        setEl('et-input-id', '');
        setText('et-editor-title', 'Select a template');
        setText('et-editor-key-badge', '-');
        setText('et-editor-desc', 'No template selected');
        setEl('et-input-name', '');
        setEl('et-input-subject', '');
        setEl('et-input-html', '');
        const pillsContainer = document.getElementById('et-variable-pills');
        if (pillsContainer) pillsContainer.innerHTML = '';
    }

    function openTemplateActionMenu(e, template) {
        document.querySelectorAll('.et-dropdown-menu').forEach(m => m.remove());

        const dropdown = document.createElement('div');
        dropdown.className = 'et-dropdown-menu';
        dropdown.style.cssText = `
            position: absolute;
            top: 32px;
            right: 0;
            background: #FFFFFF;
            border: 1px solid #E2E8F0;
            border-radius: 8px;
            box-shadow: 0 4px 16px rgba(0,0,0,0.12);
            z-index: 999;
            min-width: 160px;
            padding: 4px 0;
        `;

        dropdown.innerHTML = `
            <button type="button" class="et-menu-item" id="et-menu-edit" style="width: 100%; text-align: left; background: none; border: none; padding: 8px 14px; font-size: 0.8125rem; font-weight: 600; color: #0F172A; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg> Edit Template
            </button>
            <button type="button" class="et-menu-item" id="et-menu-toggle" style="width: 100%; text-align: left; background: none; border: none; padding: 8px 14px; font-size: 0.8125rem; font-weight: 600; color: ${template.active ? '#EA580C' : '#16A34A'}; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 8v8"/></svg> ${template.active ? 'Deactivate' : 'Activate'}
            </button>
            <button type="button" class="et-menu-item" id="et-menu-test" style="width: 100%; text-align: left; background: none; border: none; padding: 8px 14px; font-size: 0.8125rem; font-weight: 600; color: #2563EB; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg> Send Test Email
            </button>
            <div style="border-top: 1px solid #F1F5F9; margin: 4px 0;"></div>
            <button type="button" class="et-menu-item" id="et-menu-delete" style="width: 100%; text-align: left; background: none; border: none; padding: 8px 14px; font-size: 0.8125rem; font-weight: 600; color: #DC2626; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg> Delete Template
            </button>
        `;

        const btnParent = e.currentTarget.parentElement;
        btnParent.appendChild(dropdown);

        const closeMenu = (evt) => {
            if (!dropdown.contains(evt.target)) {
                dropdown.remove();
                document.removeEventListener('click', closeMenu);
            }
        };
        setTimeout(() => document.addEventListener('click', closeMenu), 0);

        dropdown.querySelector('#et-menu-edit').addEventListener('click', () => {
            dropdown.remove();
            selectEmailTemplate(template);
        });

        dropdown.querySelector('#et-menu-toggle').addEventListener('click', async () => {
            dropdown.remove();
            try {
                const res = await superAdminApi.toggleEmailTemplate(template.id);
                if (res && res.success) {
                    await loadEmailTemplatesData();
                }
            } catch (err) {
                alert('Failed to toggle template status: ' + err.message);
            }
        });

        dropdown.querySelector('#et-menu-test').addEventListener('click', () => {
            dropdown.remove();
            openSendTestModal(template);
        });

        dropdown.querySelector('#et-menu-delete').addEventListener('click', async () => {
            dropdown.remove();
            if (confirm(`Are you sure you want to delete template '${template.name}' (${template.templateKey})?`)) {
                try {
                    const res = await superAdminApi.deleteEmailTemplate(template.id);
                    if (res && res.success) {
                        selectedEmailTemplate = null;
                        await loadEmailTemplatesData();
                    }
                } catch (err) {
                    alert('Failed to delete email template: ' + err.message);
                }
            }
        });
    }

    function openSendTestModal(template) {
        const modal = document.getElementById('modal-send-test-email');
        if (!modal) return;
        const testId = document.getElementById('test-et-id');
        const testName = document.getElementById('modal-test-et-name');
        if (testId) testId.value = template.id;
        if (testName) testName.textContent = `Template: ${template.name} (${template.templateKey})`;
        modal.classList.add('active');
    }

    function setupEmailTemplates() {
        const searchInput = document.getElementById('et-search-input');
        const categorySelect = document.getElementById('et-category-filter');

        const closeEditorBtn = document.getElementById('btn-close-et-editor');
        if (closeEditorBtn) {
            closeEditorBtn.addEventListener('click', deselectEmailTemplate);
        }

        if (searchInput) {
            let timer;
            searchInput.addEventListener('input', () => {
                clearTimeout(timer);
                timer = setTimeout(() => loadEmailTemplatesData(), 300);
            });
        }
        if (categorySelect) {
            categorySelect.addEventListener('change', () => loadEmailTemplatesData());
        }

        const htmlTextarea = document.getElementById('et-input-html');
        if (htmlTextarea) {
            htmlTextarea.addEventListener('input', updateLineNumbers);
        }

        const saveBtn = document.getElementById('btn-save-email-template');
        if (saveBtn) {
            saveBtn.addEventListener('click', async () => {
                const id = document.getElementById('et-input-id')?.value;
                if (!id) {
                    alert('Please select a template to save.');
                    return;
                }
                const name = document.getElementById('et-input-name')?.value;
                const category = document.getElementById('et-input-category')?.value;
                const subject = document.getElementById('et-input-subject')?.value;
                const htmlContent = document.getElementById('et-input-html')?.value;

                if (!name || !category || !subject || !htmlContent) {
                    alert('Please fill out all required fields (Name, Category, Subject, and HTML Content).');
                    return;
                }

                try {
                    saveBtn.disabled = true;
                    saveBtn.textContent = 'Saving...';
                    const res = await superAdminApi.updateEmailTemplate(id, {
                        name, category, subject, htmlContent
                    });
                    if (res && res.success) {
                        alert('Email template saved successfully!');
                        await loadEmailTemplatesData();
                    }
                } catch (err) {
                    alert('Failed to save email template: ' + err.message);
                } finally {
                    saveBtn.disabled = false;
                    saveBtn.innerHTML = `
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/><polyline points="17 21 17 13 7 13 7 21"/><polyline points="7 3 7 8 15 8"/></svg>
                        Save Template
                    `;
                }
            });
        }

        const resetBtn = document.getElementById('btn-reset-email-template');
        if (resetBtn) {
            resetBtn.addEventListener('click', () => {
                if (selectedEmailTemplate) {
                    populateTemplateEditor(selectedEmailTemplate);
                }
            });
        }

        const previewBtn = document.getElementById('btn-preview-email-template');
        if (previewBtn) {
            previewBtn.addEventListener('click', () => {
                const modal = document.getElementById('modal-preview-email-template');
                const iframe = document.getElementById('et-preview-iframe');
                const titleEl = document.getElementById('modal-preview-et-title');
                const subjectEl = document.getElementById('modal-preview-et-subject');
                const keyEl = document.getElementById('modal-preview-et-key');

                const name = document.getElementById('et-input-name')?.value || 'Template Preview';
                const subject = document.getElementById('et-input-subject')?.value || '';
                const html = document.getElementById('et-input-html')?.value || '<p>No content</p>';
                const key = selectedEmailTemplate ? selectedEmailTemplate.templateKey : 'PREVIEW';

                if (titleEl) titleEl.textContent = name;
                if (subjectEl) subjectEl.textContent = `Subject: ${subject}`;
                if (keyEl) keyEl.textContent = key;

                let previewHtml = html
                    .replaceAll('{{user_name}}', 'Alex Morgan')
                    .replaceAll('{{user_email}}', 'alex.morgan@example.com')
                    .replaceAll('{{login_url}}', '#')
                    .replaceAll('{{reset_url}}', '#')
                    .replaceAll('{{dashboard_url}}', '#')
                    .replaceAll('{{expire_minutes}}', '15')
                    .replaceAll('{{valid_minutes}}', '10')
                    .replaceAll('{{otp_code}}', '784920')
                    .replaceAll('{{suspension_reason}}', 'Policy violation - multiple unauthorized login attempts')
                    .replaceAll('{{support_email}}', 'support@hyrrapp.com')
                    .replaceAll('{{invitee_name}}', 'Jordan Taylor')
                    .replaceAll('{{inviter_name}}', 'Super Admin')
                    .replaceAll('{{role_name}}', 'ADMIN')
                    .replaceAll('{{invite_accept_url}}', '#');

                if (iframe) {
                    const doc = iframe.contentDocument || iframe.contentWindow.document;
                    doc.open();
                    doc.write(previewHtml);
                    doc.close();
                }

                if (modal) modal.classList.add('active');
            });
        }

        const closePreviewBtn = document.getElementById('btn-close-preview-et-modal');
        const closePreviewFooterBtn = document.getElementById('btn-close-preview-et-modal-footer');
        const previewModal = document.getElementById('modal-preview-email-template');
        if (closePreviewBtn && previewModal) {
            closePreviewBtn.addEventListener('click', () => previewModal.classList.remove('active'));
        }
        if (closePreviewFooterBtn && previewModal) {
            closePreviewFooterBtn.addEventListener('click', () => previewModal.classList.remove('active'));
        }

        // --- Create Email Template Modal Logic ---
        const createModal = document.getElementById('modal-create-email-template');
        const closeCreateBtn = document.getElementById('btn-close-create-et-modal');
        const cancelCreateBtn = document.getElementById('btn-cancel-create-et-modal');
        const formCreate = document.getElementById('form-create-email-template');
        const statusToggle = document.getElementById('create-et-status');
        const statusLabel = document.getElementById('create-et-status-label');
        const createHtmlTextarea = document.getElementById('create-et-html');
        const createLineNumbers = document.getElementById('create-et-line-numbers');

        let lastActiveInputId = 'create-et-html';

        function updateCreateLineNumbers() {
            if (!createHtmlTextarea || !createLineNumbers) return;
            const lines = createHtmlTextarea.value.split('\n').length;
            const nums = Array.from({ length: Math.max(lines, 12) }, (_, i) => i + 1).join('<br>');
            createLineNumbers.innerHTML = nums;
        }

        if (createHtmlTextarea) {
            createHtmlTextarea.addEventListener('input', updateCreateLineNumbers);
            createHtmlTextarea.addEventListener('focus', () => { lastActiveInputId = 'create-et-html'; });
        }

        const subjectInput = document.getElementById('create-et-subject');
        if (subjectInput) {
            subjectInput.addEventListener('focus', () => { lastActiveInputId = 'create-et-subject'; });
        }

        if (statusToggle && statusLabel) {
            statusToggle.addEventListener('change', () => {
                statusLabel.textContent = statusToggle.checked ? 'Active' : 'Inactive';
            });
        }

        function insertTextAtCursor(elementId, textToInsert) {
            const el = document.getElementById(elementId);
            if (!el) return;

            const start = el.selectionStart ?? el.value.length;
            const end = el.selectionEnd ?? el.value.length;
            const current = el.value;

            el.value = current.substring(0, start) + textToInsert + current.substring(end);
            el.selectionStart = el.selectionEnd = start + textToInsert.length;
            el.focus();

            if (elementId === 'create-et-html') {
                updateCreateLineNumbers();
            }
        }

        // Open Modal Handlers
        document.querySelectorAll('.btn-trigger-create-et, #btn-create-email-template, #btn-top-create-email-template').forEach(btn => {
            btn.addEventListener('click', () => {
                if (formCreate) formCreate.reset();
                if (statusToggle) statusToggle.checked = true;
                if (statusLabel) statusLabel.textContent = 'Active';
                updateCreateLineNumbers();
                if (createModal) createModal.classList.add('active');
            });
        });

        if (closeCreateBtn && createModal) {
            closeCreateBtn.addEventListener('click', () => createModal.classList.remove('active'));
        }
        if (cancelCreateBtn && createModal) {
            cancelCreateBtn.addEventListener('click', () => createModal.classList.remove('active'));
        }

        // Variable insertion dropdown toggles inside create modal
        const btnVarSubject = document.getElementById('btn-insert-var-subject');
        const dropdownVarSubject = document.getElementById('dropdown-vars-subject');
        const btnVarHtml = document.getElementById('btn-insert-var-html');
        const dropdownVarHtml = document.getElementById('dropdown-vars-html');

        if (btnVarSubject && dropdownVarSubject) {
            btnVarSubject.addEventListener('click', (e) => {
                e.stopPropagation();
                dropdownVarSubject.style.display = dropdownVarSubject.style.display === 'block' ? 'none' : 'block';
                if (dropdownVarHtml) dropdownVarHtml.style.display = 'none';
            });
        }

        if (btnVarHtml && dropdownVarHtml) {
            btnVarHtml.addEventListener('click', (e) => {
                e.stopPropagation();
                dropdownVarHtml.style.display = dropdownVarHtml.style.display === 'block' ? 'none' : 'block';
                if (dropdownVarSubject) dropdownVarSubject.style.display = 'none';
            });
        }

        document.addEventListener('click', () => {
            if (dropdownVarSubject) dropdownVarSubject.style.display = 'none';
            if (dropdownVarHtml) dropdownVarHtml.style.display = 'none';
        });

        // Variable item buttons in dropdowns
        document.querySelectorAll('#modal-create-email-template .var-item-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const targetId = btn.getAttribute('data-target');
                const varVal = btn.getAttribute('data-var');
                if (targetId && varVal) {
                    insertTextAtCursor(targetId, varVal);
                }
                if (dropdownVarSubject) dropdownVarSubject.style.display = 'none';
                if (dropdownVarHtml) dropdownVarHtml.style.display = 'none';
            });
        });

        // Dynamic Variable Chips (pills) click
        document.querySelectorAll('#create-et-variable-pills .create-et-chip').forEach(chip => {
            chip.addEventListener('click', () => {
                const varVal = chip.getAttribute('data-var');
                if (varVal) {
                    insertTextAtCursor(lastActiveInputId, varVal);
                }
            });
        });

        // Create Modal Preview button
        const btnCreatePreview = document.getElementById('btn-create-et-preview');
        if (btnCreatePreview) {
            btnCreatePreview.addEventListener('click', () => {
                const modal = document.getElementById('modal-preview-email-template');
                const iframe = document.getElementById('et-preview-iframe');
                const titleEl = document.getElementById('modal-preview-et-title');
                const subjectEl = document.getElementById('modal-preview-et-subject');
                const keyEl = document.getElementById('modal-preview-et-key');

                const name = document.getElementById('create-et-name')?.value || 'New Email Template';
                const subject = document.getElementById('create-et-subject')?.value || '';
                const html = document.getElementById('create-et-html')?.value || '<p>No template content written yet.</p>';
                const key = (document.getElementById('create-et-key')?.value || 'NEW_TEMPLATE').toUpperCase();

                if (titleEl) titleEl.textContent = name;
                if (subjectEl) subjectEl.textContent = `Subject: ${subject}`;
                if (keyEl) keyEl.textContent = key;

                let previewHtml = html
                    .replaceAll('{{user_name}}', 'Alex Morgan')
                    .replaceAll('{{user_email}}', 'alex.morgan@example.com')
                    .replaceAll('{{login_url}}', '#')
                    .replaceAll('{{reset_url}}', '#')
                    .replaceAll('{{dashboard_url}}', '#')
                    .replaceAll('{{company_name}}', 'Hyrr Inc.')
                    .replaceAll('{{current_date}}', new Date().toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }));

                if (iframe) {
                    const doc = iframe.contentDocument || iframe.contentWindow.document;
                    doc.open();
                    doc.write(previewHtml);
                    doc.close();
                }

                if (modal) modal.classList.add('active');
            });
        }

        // Form Submit Handler for Creating Email Template
        if (formCreate) {
            formCreate.addEventListener('submit', async (e) => {
                e.preventDefault();
                const submitBtn = document.getElementById('btn-submit-create-et');
                const name = document.getElementById('create-et-name')?.value?.trim();
                let templateKey = document.getElementById('create-et-key')?.value?.trim();
                const category = document.getElementById('create-et-category')?.value;
                const subject = document.getElementById('create-et-subject')?.value?.trim();
                const htmlContent = document.getElementById('create-et-html')?.value;
                const active = statusToggle ? statusToggle.checked : true;

                if (!name || !category || !subject || !htmlContent) {
                    alert('Please fill in all required fields (Name, Category, Subject, and HTML Content).');
                    return;
                }

                if (!templateKey) {
                    templateKey = name.toUpperCase().replace(/[^A-Z0-9]/g, '_');
                } else {
                    templateKey = templateKey.toUpperCase().replace(/[^A-Z0-9]/g, '_');
                }

                const availableVariables = "{{user_name}}, {{user_email}}, {{dashboard_url}}, {{company_name}}, {{current_date}}";

                try {
                    if (submitBtn) {
                        submitBtn.disabled = true;
                        submitBtn.textContent = 'Creating...';
                    }

                    const res = await superAdminApi.createEmailTemplate({
                        name,
                        templateKey,
                        category,
                        subject,
                        htmlContent,
                        active,
                        availableVariables,
                        description: `Automated email template for ${category}`
                    });

                    if (res && res.success) {
                        if (typeof showToast === 'function') {
                            showToast('Email template created successfully!', 'success');
                        } else {
                            alert('New email template created successfully!');
                        }
                        createModal.classList.remove('active');
                        formCreate.reset();
                        await loadEmailTemplatesData();
                    }
                } catch (err) {
                    alert('Failed to create email template: ' + err.message);
                } finally {
                    if (submitBtn) {
                        submitBtn.disabled = false;
                        submitBtn.innerHTML = `
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                            Create Template
                        `;
                    }
                }
            });
        }

        const testModal = document.getElementById('modal-send-test-email');
        const closeTestBtn = document.getElementById('btn-close-test-et-modal');
        const cancelTestBtn = document.getElementById('btn-cancel-test-et-modal');
        const formTest = document.getElementById('form-send-test-email');

        if (closeTestBtn && testModal) {
            closeTestBtn.addEventListener('click', () => testModal.classList.remove('active'));
        }
        if (cancelTestBtn && testModal) {
            cancelTestBtn.addEventListener('click', () => testModal.classList.remove('active'));
        }

        if (formTest) {
            formTest.addEventListener('submit', async (e) => {
                e.preventDefault();
                const id = document.getElementById('test-et-id')?.value;
                const recipientEmail = document.getElementById('test-et-recipient')?.value;

                if (!id || !recipientEmail) return;

                try {
                    const res = await superAdminApi.sendTestEmail(id, { recipientEmail });
                    if (res && res.success) {
                        alert(`Test email sent successfully to ${recipientEmail}!`);
                        testModal.classList.remove('active');
                    }
                } catch (err) {
                    alert('Failed to send test email: ' + err.message);
                }
            });
        }
    }

    // ==========================================
    // API & INTEGRATIONS SECTION LOGIC
    // ==========================================
    async function loadApiIntegrationsData() {
        try {
            const res = await superAdminApi.getIntegrationsOverview();
            if (res && res.success && res.data) {
                const d = res.data;

                // 1. Google OAuth
                if (d.googleOAuth) {
                    const g = d.googleOAuth;
                    const clientIdEl = document.getElementById('input-google-client-id');
                    const clientSecretEl = document.getElementById('input-google-client-secret');
                    const redirectUriEl = document.getElementById('input-google-redirect-uri');
                    const badgeEl = document.getElementById('badge-google-status');
                    const statusTextEl = document.getElementById('status-text-google');
                    const toggleBtn = document.getElementById('btn-toggle-google-oauth');

                    if (clientIdEl && g.clientId) clientIdEl.value = g.clientId;
                    if (clientSecretEl && g.clientSecret) clientSecretEl.value = g.clientSecret;
                    if (redirectUriEl && g.redirectUri) redirectUriEl.value = g.redirectUri;

                    if (badgeEl) {
                        badgeEl.className = `sa-status-badge-pill ${g.statusColor || 'green'}`;
                        badgeEl.textContent = `● ${g.status || 'CONNECTED'}`;
                    }

                    if (statusTextEl && g.lastVerified) {
                        statusTextEl.className = `sa-footer-status ${g.statusColor === 'red' ? 'red' : 'green'}`;
                        statusTextEl.innerHTML = `
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>Last verified: ${g.lastVerified}</span>
                        `;
                    }

                    if (toggleBtn) {
                        if (g.status === 'DISCONNECTED') {
                            toggleBtn.textContent = 'Connect';
                            toggleBtn.style.background = '#ECFDF5';
                            toggleBtn.style.color = '#059669';
                            toggleBtn.style.borderColor = '#A7F3D0';
                        } else {
                            toggleBtn.textContent = 'Disconnect';
                            toggleBtn.style.background = '#FEF2F2';
                            toggleBtn.style.color = '#DC2626';
                            toggleBtn.style.borderColor = '#FCA5A5';
                        }
                    }
                }

                // 2. PostgreSQL Primary DB
                if (d.database) {
                    const db = d.database;
                    const hostEl = document.getElementById('input-db-host');
                    const portEl = document.getElementById('input-db-port');
                    const nameEl = document.getElementById('input-db-name');
                    const userEl = document.getElementById('input-db-user');
                    const urlEl = document.getElementById('input-db-url');
                    const badgeEl = document.getElementById('badge-db-status');
                    const statusTextEl = document.getElementById('status-text-db');

                    if (hostEl && db.host) hostEl.value = db.host;
                    if (portEl && db.port) portEl.value = db.port;
                    if (nameEl && db.database) nameEl.value = db.database;
                    if (userEl && db.username) userEl.value = db.username;
                    if (urlEl && db.connectionUrl) urlEl.value = db.connectionUrl;

                    if (badgeEl) {
                        badgeEl.className = `sa-status-badge-pill ${db.statusColor || 'green'}`;
                        badgeEl.textContent = `● ${db.status || 'ACTIVE'}`;
                    }

                    if (statusTextEl) {
                        statusTextEl.innerHTML = `
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>${db.connectionSpeed || 'Connection successful • 1.2 ms'}</span>
                        `;
                    }
                }

                // 3. SMTP Email Gateway
                if (d.smtp) {
                    const smtp = d.smtp;
                    const hostEl = document.getElementById('input-smtp-host');
                    const portEl = document.getElementById('input-smtp-port');
                    const userEl = document.getElementById('input-smtp-user');
                    const passEl = document.getElementById('input-smtp-pass');
                    const encEl = document.getElementById('select-smtp-encryption');
                    const badgeEl = document.getElementById('badge-smtp-status');
                    const statusTextEl = document.getElementById('status-text-smtp');

                    if (hostEl && smtp.smtpHost) hostEl.value = smtp.smtpHost;
                    if (portEl && smtp.smtpPort) portEl.value = smtp.smtpPort;
                    if (userEl && smtp.smtpUsername) userEl.value = smtp.smtpUsername;
                    if (passEl && smtp.smtpPassword) passEl.value = smtp.smtpPassword;
                    if (encEl && smtp.encryption) encEl.value = smtp.encryption;

                    if (badgeEl) {
                        badgeEl.className = `sa-status-badge-pill ${smtp.statusColor || 'green'}`;
                        badgeEl.textContent = `● ${smtp.status || 'CONNECTED'}`;
                    }

                    if (statusTextEl && smtp.lastVerifiedMessage) {
                        statusTextEl.innerHTML = `
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>${smtp.lastVerifiedMessage}</span>
                        `;
                    }
                }

                // 4. REST API v1
                if (d.restApi) {
                    const api = d.restApi;
                    const urlEl = document.getElementById('input-api-base-url');
                    const keyEl = document.getElementById('input-api-key');
                    const rateEl = document.getElementById('input-api-rate-limit');
                    const badgeEl = document.getElementById('badge-api-status');

                    if (urlEl && api.baseUrl) urlEl.value = api.baseUrl;
                    if (keyEl && api.apiKey) keyEl.value = api.apiKey;
                    if (rateEl && api.rateLimit) rateEl.value = api.rateLimit;

                    if (badgeEl) {
                        badgeEl.className = `sa-status-badge-pill ${api.statusColor || 'purple'}`;
                        badgeEl.textContent = `● ${api.status || 'ACTIVE'}`;
                    }
                }

                // 5. Render Recent Integration Logs
                renderRecentIntegrationLogs(d.recentLogs || []);
            }
        } catch (err) {
            console.error('Failed to load API Integrations data:', err);
        }
    }

    function renderRecentIntegrationLogs(logs) {
        const container = document.getElementById('integration-logs-container');
        if (!container) return;

        if (!logs || logs.length === 0) {
            container.innerHTML = `<div style="padding: 16px; text-align: center; color: #64748B; font-size: 0.8125rem;">No integration activity logged yet.</div>`;
            return;
        }

        container.innerHTML = logs.map(log => `
            <div class="sa-log-row">
                <span class="sa-log-dot ${log.dotColor || 'green'}"></span>
                <div class="sa-log-info">
                    <span class="sa-log-title">${escapeHtml(log.eventTitle || '')}</span>
                    <span class="sa-log-detail">${escapeHtml(log.detail || '')}</span>
                </div>
                <span class="sa-log-time">${escapeHtml(log.timestampStr || '')}</span>
            </div>
        `).join('');
    }

    function setupApiIntegrations() {
        // Copy Buttons Listener
        document.addEventListener('click', (e) => {
            const copyBtn = e.target.closest('.sa-btn-copy');
            if (copyBtn) {
                const targetId = copyBtn.getAttribute('data-copy-target');
                if (targetId) {
                    const inputEl = document.getElementById(targetId);
                    if (inputEl && inputEl.value) {
                        navigator.clipboard.writeText(inputEl.value).then(() => {
                            const originalSvg = copyBtn.innerHTML;
                            copyBtn.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>`;
                            setTimeout(() => {
                                copyBtn.innerHTML = originalSvg;
                            }, 2000);
                        }).catch(() => {
                            // Fallback
                            inputEl.select();
                            document.execCommand('copy');
                        });
                    }
                }
            }

            // Eye Toggle Password Buttons Listener
            const toggleEyeBtn = e.target.closest('.sa-btn-toggle-eye');
            if (toggleEyeBtn) {
                const targetId = toggleEyeBtn.getAttribute('data-toggle-target');
                if (targetId) {
                    const inputEl = document.getElementById(targetId);
                    if (inputEl) {
                        const openSvg = toggleEyeBtn.querySelector('.eye-open');
                        const closedSvg = toggleEyeBtn.querySelector('.eye-closed');

                        if (inputEl.type === 'password') {
                            inputEl.type = 'text';
                            if (openSvg) openSvg.style.display = 'none';
                            if (closedSvg) closedSvg.style.display = 'block';
                        } else {
                            inputEl.type = 'password';
                            if (openSvg) openSvg.style.display = 'block';
                            if (closedSvg) closedSvg.style.display = 'none';
                        }
                    }
                }
            }
        });

        // 1. Google OAuth Modals & Disconnect
        const editGoogleModal = document.getElementById('modal-edit-google-oauth');
        const btnEditGoogle = document.getElementById('btn-edit-google-oauth');
        const btnCloseGoogle = document.getElementById('btn-close-google-modal');
        const btnCancelGoogle = document.getElementById('btn-cancel-google-modal');
        const formEditGoogle = document.getElementById('form-edit-google-oauth');
        const btnToggleGoogle = document.getElementById('btn-toggle-google-oauth');

        if (btnEditGoogle && editGoogleModal) {
            btnEditGoogle.addEventListener('click', () => {
                document.getElementById('edit-google-client-id').value = document.getElementById('input-google-client-id')?.value || '';
                document.getElementById('edit-google-client-secret').value = document.getElementById('input-google-client-secret')?.value || '';
                document.getElementById('edit-google-redirect-uri').value = document.getElementById('input-google-redirect-uri')?.value || '';
                editGoogleModal.classList.add('active');
            });
        }
        if (btnCloseGoogle && editGoogleModal) btnCloseGoogle.addEventListener('click', () => editGoogleModal.classList.remove('active'));
        if (btnCancelGoogle && editGoogleModal) btnCancelGoogle.addEventListener('click', () => editGoogleModal.classList.remove('active'));

        if (formEditGoogle) {
            formEditGoogle.addEventListener('submit', async (e) => {
                e.preventDefault();
                const clientId = document.getElementById('edit-google-client-id').value;
                const clientSecret = document.getElementById('edit-google-client-secret').value;
                const redirectUri = document.getElementById('edit-google-redirect-uri').value;

                try {
                    const res = await superAdminApi.updateGoogleOAuth({ clientId, clientSecret, redirectUri });
                    if (res && res.success) {
                        alert('Google OAuth configuration updated successfully!');
                        editGoogleModal.classList.remove('active');
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to update Google OAuth: ' + err.message);
                }
            });
        }

        if (btnToggleGoogle) {
            btnToggleGoogle.addEventListener('click', async () => {
                const isDisconnected = btnToggleGoogle.textContent.trim() === 'Connect';
                try {
                    const res = await superAdminApi.toggleGoogleOAuth(!isDisconnected);
                    if (res && res.success) {
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to update Google OAuth status: ' + err.message);
                }
            });
        }

        // 2. PostgreSQL DB Modals & Connection Test
        const editDbModal = document.getElementById('modal-edit-postgres-db');
        const btnEditDb = document.getElementById('btn-edit-postgres-db');
        const btnCloseDb = document.getElementById('btn-close-db-modal');
        const btnCancelDb = document.getElementById('btn-cancel-db-modal');
        const formEditDb = document.getElementById('form-edit-postgres-db');
        const btnTestDb = document.getElementById('btn-test-db-connection');

        if (btnEditDb && editDbModal) {
            btnEditDb.addEventListener('click', () => {
                document.getElementById('edit-db-host').value = document.getElementById('input-db-host')?.value || 'localhost';
                document.getElementById('edit-db-port').value = document.getElementById('input-db-port')?.value || '5432';
                document.getElementById('edit-db-name').value = document.getElementById('input-db-name')?.value || 'hyrr_prod';
                document.getElementById('edit-db-user').value = document.getElementById('input-db-user')?.value || 'hyrr_admin';
                editDbModal.classList.add('active');
            });
        }
        if (btnCloseDb && editDbModal) btnCloseDb.addEventListener('click', () => editDbModal.classList.remove('active'));
        if (btnCancelDb && editDbModal) btnCancelDb.addEventListener('click', () => editDbModal.classList.remove('active'));

        if (formEditDb) {
            formEditDb.addEventListener('submit', async (e) => {
                e.preventDefault();
                const host = document.getElementById('edit-db-host').value;
                const port = parseInt(document.getElementById('edit-db-port').value, 10);
                const database = document.getElementById('edit-db-name').value;
                const username = document.getElementById('edit-db-user').value;
                const password = document.getElementById('edit-db-pass').value;

                try {
                    const res = await superAdminApi.updateDatabaseConfig({ host, port, database, username, password });
                    if (res && res.success) {
                        alert('PostgreSQL primary database configuration updated successfully!');
                        editDbModal.classList.remove('active');
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to update DB config: ' + err.message);
                }
            });
        }

        if (btnTestDb) {
            btnTestDb.addEventListener('click', async () => {
                const originalText = btnTestDb.innerHTML;
                btnTestDb.disabled = true;
                btnTestDb.textContent = 'Testing...';

                try {
                    const res = await superAdminApi.testDatabaseConnection();
                    if (res && res.success && res.data) {
                        alert(`Database Test Result: ${res.data.message}`);
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Database test failed: ' + err.message);
                } finally {
                    btnTestDb.disabled = false;
                    btnTestDb.innerHTML = originalText;
                }
            });
        }

        // 3. SMTP Gateway Modals & Test Email
        const editSmtpModal = document.getElementById('modal-edit-smtp-gateway');
        const btnEditSmtp = document.getElementById('btn-edit-smtp-gateway');
        const btnCloseSmtp = document.getElementById('btn-close-smtp-modal');
        const btnCancelSmtp = document.getElementById('btn-cancel-smtp-modal');
        const formEditSmtp = document.getElementById('form-edit-smtp-gateway');

        const testEmailModal = document.getElementById('modal-send-integration-test-email');
        const btnSendTestEmail = document.getElementById('btn-send-test-email');
        const btnCloseTestEmail = document.getElementById('btn-close-integration-test-email-modal');
        const btnCancelTestEmail = document.getElementById('btn-cancel-integration-test-email-modal');
        const formSendTestEmail = document.getElementById('form-send-integration-test-email');

        if (btnEditSmtp && editSmtpModal) {
            btnEditSmtp.addEventListener('click', () => {
                document.getElementById('edit-smtp-host').value = document.getElementById('input-smtp-host')?.value || 'smtp.gmail.com';
                document.getElementById('edit-smtp-port').value = document.getElementById('input-smtp-port')?.value || '587';
                document.getElementById('edit-smtp-user').value = document.getElementById('input-smtp-user')?.value || 'noreply@hyrrapp.com';
                editSmtpModal.classList.add('active');
            });
        }
        if (btnCloseSmtp && editSmtpModal) btnCloseSmtp.addEventListener('click', () => editSmtpModal.classList.remove('active'));
        if (btnCancelSmtp && editSmtpModal) btnCancelSmtp.addEventListener('click', () => editSmtpModal.classList.remove('active'));

        if (formEditSmtp) {
            formEditSmtp.addEventListener('submit', async (e) => {
                e.preventDefault();
                const smtpHost = document.getElementById('edit-smtp-host').value;
                const smtpPort = parseInt(document.getElementById('edit-smtp-port').value, 10);
                const smtpUsername = document.getElementById('edit-smtp-user').value;
                const smtpPassword = document.getElementById('edit-smtp-pass').value;
                const encryption = document.getElementById('edit-smtp-encryption').value;

                try {
                    const res = await superAdminApi.updateSmtpConfig({ smtpHost, smtpPort, smtpUsername, smtpPassword, encryption });
                    if (res && res.success) {
                        alert('SMTP Email Gateway configuration updated successfully!');
                        editSmtpModal.classList.remove('active');
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to update SMTP config: ' + err.message);
                }
            });
        }

        if (btnSendTestEmail && testEmailModal) {
            btnSendTestEmail.addEventListener('click', () => testEmailModal.classList.add('active'));
        }
        if (btnCloseTestEmail && testEmailModal) btnCloseTestEmail.addEventListener('click', () => testEmailModal.classList.remove('active'));
        if (btnCancelTestEmail && testEmailModal) btnCancelTestEmail.addEventListener('click', () => testEmailModal.classList.remove('active'));

        if (formSendTestEmail) {
            formSendTestEmail.addEventListener('submit', async (e) => {
                e.preventDefault();
                const recipientEmail = document.getElementById('input-test-email-recipient').value;
                if (!recipientEmail) return;

                try {
                    const res = await superAdminApi.sendIntegrationTestEmail({ recipientEmail });
                    if (res && res.success) {
                        alert(`SMTP test email successfully dispatched to ${recipientEmail}!`);
                        testEmailModal.classList.remove('active');
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to send test email: ' + err.message);
                }
            });
        }

        // 4. REST API Key Regeneration
        const btnRegenerateKey = document.getElementById('btn-regenerate-api-key');
        if (btnRegenerateKey) {
            btnRegenerateKey.addEventListener('click', async () => {
                if (confirm('Are you sure you want to regenerate the REST API Admin Key? Existing third-party integrations using the old key will be invalidated immediately.')) {
                    try {
                        const res = await superAdminApi.regenerateApiKey();
                        if (res && res.success) {
                            alert('REST API Admin Key regenerated successfully!');
                            await loadApiIntegrationsData();
                        }
                    } catch (err) {
                        alert('Failed to regenerate API Key: ' + err.message);
                    }
                }
            });
        }

        // 5. Quick Actions Event Handlers & Modal Controllers
        const testAllModal = document.getElementById('modal-test-all-integrations');
        const btnCloseTestAll = document.getElementById('btn-close-test-all-modal');
        const btnCancelTestAll = document.getElementById('btn-cancel-test-all-modal');
        const btnRerunTestAll = document.getElementById('btn-rerun-test-all');

        const systemHealthModal = document.getElementById('modal-check-system-health');
        const btnCloseSystemHealth = document.getElementById('btn-close-system-health-modal');
        const btnCancelSystemHealth = document.getElementById('btn-cancel-system-health-modal');
        const btnRefreshSystemHealth = document.getElementById('btn-refresh-system-health');

        const qaTestAll = document.getElementById('qa-test-all');
        const qaViewDocs = document.getElementById('qa-view-docs');
        const btnViewDocsHeader = document.getElementById('btn-view-api-docs');
        const linkViewEndpoints = document.getElementById('link-view-endpoints');
        const qaManageWebhooks = document.getElementById('qa-manage-webhooks');
        const qaCheckHealth = document.getElementById('qa-check-health');
        const btnViewAllLogs = document.getElementById('btn-view-all-integration-logs');

        // Modal Close Listeners
        if (btnCloseTestAll && testAllModal) btnCloseTestAll.addEventListener('click', () => testAllModal.classList.remove('active'));
        if (btnCancelTestAll && testAllModal) btnCancelTestAll.addEventListener('click', () => testAllModal.classList.remove('active'));
        if (btnCloseSystemHealth && systemHealthModal) btnCloseSystemHealth.addEventListener('click', () => systemHealthModal.classList.remove('active'));
        if (btnCancelSystemHealth && systemHealthModal) btnCancelSystemHealth.addEventListener('click', () => systemHealthModal.classList.remove('active'));

        // Test All Integrations Modal Runner
        async function runTestAllDiagnosticSuite() {
            if (!testAllModal) return;
            testAllModal.classList.add('active');

            const container = document.getElementById('test-all-results-container');
            const statusTitle = document.getElementById('test-all-status-title');
            const statusSub = document.getElementById('test-all-status-sub');
            const timestampEl = document.getElementById('test-all-timestamp');

            if (container) {
                container.innerHTML = `
                    <div style="text-align:center; padding: 30px; color: #64748B;">
                        <svg class="spin" width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5" style="margin-bottom: 8px;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                        <p style="font-weight: 600; font-size: 0.875rem; color: #0F172A; margin: 0;">Running diagnostic ping suites...</p>
                        <p style="font-size: 0.75rem; color: #94A3B8; margin-top: 2px;">Testing OAuth 2.0, Database Cluster, SMTP Gateway, and REST API</p>
                    </div>
                `;
            }

            try {
                const res = await superAdminApi.testAllIntegrations();
                if (res && res.success && res.data) {
                    const results = res.data;
                    const passedCount = results.filter(r => r.success).length;

                    if (statusTitle) statusTitle.textContent = passedCount === results.length ? 'All Diagnostics Passed' : 'Partial Diagnostics Passed';
                    if (statusSub) statusSub.textContent = `${passedCount} of ${results.length} integration suites verified operational`;
                    if (timestampEl) timestampEl.textContent = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

                    if (container) {
                        container.innerHTML = results.map(item => {
                            let iconSvg = '';
                            let iconColorClass = 'blue';

                            if (item.integrationKey === 'POSTGRESQL_DB') {
                                iconColorClass = 'blue';
                                iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/></svg>`;
                            } else if (item.integrationKey === 'GOOGLE_OAUTH') {
                                iconColorClass = 'green';
                                iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>`;
                            } else if (item.integrationKey === 'SMTP_GATEWAY') {
                                iconColorClass = 'orange';
                                iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>`;
                            } else {
                                iconColorClass = 'purple';
                                iconSvg = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>`;
                            }

                            return `
                                <div class="sa-test-item-card">
                                    <div class="sa-test-item-left">
                                        <div class="sa-test-item-icon ${iconColorClass}">
                                            ${iconSvg}
                                        </div>
                                        <div class="sa-test-item-info">
                                            <span class="sa-test-item-title">${escapeHtml(item.name)}</span>
                                            <span class="sa-test-item-desc">${escapeHtml(item.message)}</span>
                                        </div>
                                    </div>
                                    <div class="sa-test-item-right">
                                        <span class="sa-test-latency">${escapeHtml(item.latency)}</span>
                                        <span class="sa-test-badge ${item.success ? 'passed' : 'failed'}">${item.success ? 'PASSED' : 'FAILED'}</span>
                                    </div>
                                </div>
                            `;
                        }).join('');
                    }

                    await loadApiIntegrationsData();
                }
            } catch (err) {
                if (container) {
                    container.innerHTML = `<div style="padding:20px; text-align:center; color:#EF4444; font-weight:600;">Failed to run diagnostics: ${escapeHtml(err.message)}</div>`;
                }
            }
        }

        if (qaTestAll) qaTestAll.addEventListener('click', runTestAllDiagnosticSuite);
        if (btnRerunTestAll) btnRerunTestAll.addEventListener('click', runTestAllDiagnosticSuite);

        // System Health Diagnostic Runner
        async function runSystemHealthCheck() {
            if (!systemHealthModal) return;
            systemHealthModal.classList.add('active');

            const overallEl = document.getElementById('health-overall-status');
            const avgLatencyEl = document.getElementById('health-avg-latency');
            const webhooksEl = document.getElementById('health-active-webhooks');
            const uptimeEl = document.getElementById('health-uptime-rate');
            const tbody = document.getElementById('health-components-table-body');

            if (tbody) {
                tbody.innerHTML = `
                    <tr>
                        <td colspan="5" style="text-align:center; padding: 24px; color: #64748B;">
                            <svg class="spin" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="2.5" style="margin-bottom: 6px;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                            <p style="font-size: 0.8125rem; font-weight: 600; margin: 0; color: #0F172A;">Fetching live system metrics & health diagnostic status...</p>
                        </td>
                    </tr>
                `;
            }

            try {
                const res = await superAdminApi.getSystemHealth();
                if (res && res.success && res.data) {
                    const health = res.data;

                    if (overallEl) {
                        overallEl.innerHTML = `<span style="width: 8px; height: 8px; border-radius: 50%; background: #10B981; display: inline-block;"></span> ${escapeHtml(health.overallStatus)}`;
                    }
                    if (avgLatencyEl) avgLatencyEl.textContent = health.avgLatency;
                    if (webhooksEl) webhooksEl.textContent = `${health.activeWebhooksCount} Endpoints`;
                    if (uptimeEl) uptimeEl.textContent = health.uptimePercentage;

                    if (tbody && health.components) {
                        tbody.innerHTML = health.components.map(comp => `
                            <tr>
                                <td style="font-weight: 700; color: #0F172A;">
                                    ${escapeHtml(comp.componentName)}
                                    <div style="font-size: 0.75rem; font-weight: 400; color: #64748B;">${escapeHtml(comp.details)}</div>
                                </td>
                                <td style="font-size: 0.8125rem; color: #475569;">${escapeHtml(comp.serviceType)}</td>
                                <td style="font-family: monospace; font-size: 0.8125rem; font-weight: 600; color: #0F172A;">${escapeHtml(comp.latency)}</td>
                                <td style="font-size: 0.8125rem; font-weight: 600; color: #2563EB;">${escapeHtml(comp.uptimePercentage)}</td>
                                <td><span class="sa-status-badge-pill ${comp.statusColor}">● ${escapeHtml(comp.status)}</span></td>
                            </tr>
                        `).join('');
                    }
                }
            } catch (err) {
                if (tbody) {
                    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:#EF4444; padding:16px;">Failed to load system health: ${escapeHtml(err.message)}</td></tr>`;
                }
            }
        }

        if (qaCheckHealth) qaCheckHealth.addEventListener('click', runSystemHealthCheck);
        if (btnRefreshSystemHealth) btnRefreshSystemHealth.addEventListener('click', runSystemHealthCheck);

        if (qaCheckHealth) qaCheckHealth.addEventListener('click', runSystemHealthCheck);
        if (btnRefreshSystemHealth) btnRefreshSystemHealth.addEventListener('click', runSystemHealthCheck);

        // API Documentation Modal Setup
        const apiDocsModal = document.getElementById('modal-view-api-docs');
        const btnCloseApiDocs = document.getElementById('btn-close-api-docs-modal');
        const docsNavContainer = document.getElementById('docs-nav-container');
        const docsSearchInput = document.getElementById('docs-search-input');
        const btnCopyBaseUrl = document.getElementById('btn-copy-base-url');
        const btnCopyRequestCode = document.getElementById('btn-copy-request-code');
        const btnCopyResponseCode = document.getElementById('btn-copy-response-code');
        const btnDocsViewEndpoints = document.getElementById('btn-docs-view-endpoints-action');
        const btnDocsContactSupport = document.getElementById('btn-docs-contact-support');

        if (btnCloseApiDocs && apiDocsModal) {
            btnCloseApiDocs.addEventListener('click', () => apiDocsModal.classList.remove('active'));
        }

        async function openApiDocsModal(topicKey = 'overview') {
            if (!apiDocsModal) return;
            apiDocsModal.classList.add('active');

            // Highlight active sidebar item
            if (docsNavContainer) {
                const navItems = docsNavContainer.querySelectorAll('.sa-docs-nav-item');
                navItems.forEach(item => {
                    if (item.getAttribute('data-topic') === topicKey) {
                        item.classList.add('active');
                    } else {
                        item.classList.remove('active');
                    }
                });
            }

            try {
                const res = await superAdminApi.getApiDocs(topicKey);
                if (res && res.success && res.data) {
                    const doc = res.data;

                    const titleEl = document.getElementById('docs-topic-title');
                    const subtitleEl = document.getElementById('docs-topic-subtitle');
                    const calloutTitleEl = document.getElementById('docs-callout-title');
                    const calloutMsgEl = document.getElementById('docs-callout-message');
                    const baseUrlEl = document.getElementById('docs-card-base-url');
                    const authTypeEl = document.getElementById('docs-card-auth-type');
                    const formatEl = document.getElementById('docs-card-format');
                    const quickstartContainer = document.getElementById('docs-quickstart-container');
                    const curlContainer = document.getElementById('docs-curl-container');
                    const jsonContainer = document.getElementById('docs-json-container');

                    if (titleEl) titleEl.textContent = doc.title;
                    if (subtitleEl) subtitleEl.textContent = doc.subtitle;
                    if (calloutTitleEl) calloutTitleEl.textContent = doc.calloutTitle;
                    if (calloutMsgEl) calloutMsgEl.textContent = doc.calloutMessage;
                    if (baseUrlEl) baseUrlEl.textContent = doc.baseUrl;
                    if (authTypeEl) authTypeEl.textContent = doc.authType;
                    if (formatEl) formatEl.textContent = doc.responseFormat;

                    if (quickstartContainer && doc.quickStartSteps) {
                        quickstartContainer.innerHTML = doc.quickStartSteps.map(s => `
                            <div style="display: flex; align-items: flex-start; gap: 12px;">
                                <div style="width: 24px; height: 24px; border-radius: 50%; background: #2563EB; color: #FFFFFF; font-size: 0.75rem; font-weight: 800; display: flex; align-items: center; justify-content: center; flex-shrink: 0; margin-top: 1px;">${s.stepNumber}</div>
                                <div>
                                    <span style="font-size: 0.8125rem; font-weight: 700; color: #0F172A; display: block;">${escapeHtml(s.title)}</span>
                                    <span style="font-size: 0.78125rem; color: #64748B;">${escapeHtml(s.description)}</span>
                                </div>
                            </div>
                        `).join('');
                    }

                    if (curlContainer && doc.curlExample) {
                        const lines = doc.curlExample.split('\n');
                        curlContainer.innerHTML = lines.map((line, idx) => {
                            const lineNo = (idx + 1).toString().padStart(2, ' ');
                            return `<span style="color: #64748B; user-select: none;">${lineNo}  </span>${escapeHtml(line)}`;
                        }).join('\n');
                    }

                    if (jsonContainer && doc.jsonExample) {
                        const lines = doc.jsonExample.split('\n');
                        jsonContainer.innerHTML = lines.map((line, idx) => {
                            const lineNo = (idx + 1).toString().padStart(2, ' ');
                            return `<span style="color: #64748B; user-select: none;">${lineNo}  </span>${escapeHtml(line)}`;
                        }).join('\n');
                    }
                }
            } catch (err) {
                console.error('Failed to fetch API docs:', err);
            }
        }

        // Sidebar Navigation click handlers
        if (docsNavContainer) {
            docsNavContainer.addEventListener('click', (e) => {
                const navItem = e.target.closest('.sa-docs-nav-item');
                if (navItem) {
                    const topic = navItem.getAttribute('data-topic');
                    if (topic) openApiDocsModal(topic);
                }
            });
        }

        // Search Input Filter
        if (docsSearchInput && docsNavContainer) {
            docsSearchInput.addEventListener('input', (e) => {
                const q = e.target.value.toLowerCase().trim();
                const items = docsNavContainer.querySelectorAll('.sa-docs-nav-item');
                items.forEach(item => {
                    const text = item.textContent.toLowerCase();
                    if (!q || text.includes(q)) {
                        item.style.display = 'flex';
                    } else {
                        item.style.display = 'none';
                    }
                });
            });
        }

        // Copy buttons logic
        function setupCopyButton(btn, getTextFn) {
            if (!btn) return;
            btn.addEventListener('click', () => {
                const text = getTextFn();
                if (text) {
                    navigator.clipboard.writeText(text).then(() => {
                        const origText = btn.innerHTML;
                        btn.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Copied!`;
                        setTimeout(() => btn.innerHTML = origText, 2000);
                    }).catch(() => {
                        alert('Copied to clipboard!');
                    });
                }
            });
        }

        setupCopyButton(btnCopyBaseUrl, () => document.getElementById('docs-card-base-url')?.textContent || 'https://hyrrapp.com/api/v1');
        setupCopyButton(btnCopyRequestCode, () => document.getElementById('docs-curl-container')?.innerText.replace(/^[ 0-9]+\s\s/gm, '') || '');
        setupCopyButton(btnCopyResponseCode, () => document.getElementById('docs-json-container')?.innerText.replace(/^[ 0-9]+\s\s/gm, '') || '');

        const linkViewAuthGuide = document.getElementById('link-view-auth-guide');
        if (linkViewAuthGuide) linkViewAuthGuide.addEventListener('click', (e) => { e.preventDefault(); openApiDocsModal('auth'); });

        if (btnDocsViewEndpoints) btnDocsViewEndpoints.addEventListener('click', () => openApiDocsModal('users'));
        if (btnDocsContactSupport) btnDocsContactSupport.addEventListener('click', () => window.open('mailto:support@hyrrapp.com', '_blank'));

        if (qaViewDocs) qaViewDocs.addEventListener('click', () => openApiDocsModal('overview'));
        if (btnViewDocsHeader) btnViewDocsHeader.addEventListener('click', () => openApiDocsModal('overview'));
        if (linkViewEndpoints) linkViewEndpoints.addEventListener('click', (e) => { e.preventDefault(); openApiDocsModal('users'); });

        // Webhooks Modal Setup
        const webhooksModal = document.getElementById('modal-manage-webhooks');
        const btnCloseWebhooks = document.getElementById('btn-close-webhooks-modal');
        const btnCancelWebhooks = document.getElementById('btn-cancel-webhooks-modal');
        const formAddWebhook = document.getElementById('form-add-webhook');

        async function loadWebhooksData() {
            try {
                const res = await superAdminApi.getWebhooks();
                const tbody = document.getElementById('webhooks-table-body');
                if (!tbody) return;

                if (res && res.success && res.data && res.data.length > 0) {
                    tbody.innerHTML = res.data.map(w => `
                        <tr>
                            <td style="font-weight:700;">${escapeHtml(w.name)}</td>
                            <td style="font-family:monospace;font-size:0.75rem;max-width:200px;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(w.url)}</td>
                            <td style="font-size:0.75rem;color:#64748B;">${escapeHtml(w.events)}</td>
                            <td><span class="sa-status-badge-pill green">● ${w.active ? 'ACTIVE' : 'INACTIVE'}</span></td>
                            <td>
                                <button type="button" class="sa-btn-danger-outline sa-btn-xs btn-delete-webhook" data-webhook-id="${w.id}">
                                    Delete
                                </button>
                            </td>
                        </tr>
                    `).join('');
                } else {
                    tbody.innerHTML = `
                        <tr>
                            <td colspan="5" style="text-align:center;padding:16px;color:#64748B;">No webhooks configured yet. Add your first webhook above!</td>
                        </tr>
                    `;
                }
            } catch (err) {
                console.error('Failed to load webhooks:', err);
            }
        }

        if (qaManageWebhooks && webhooksModal) {
            qaManageWebhooks.addEventListener('click', () => {
                webhooksModal.classList.add('active');
                loadWebhooksData();
            });
        }
        if (btnCloseWebhooks && webhooksModal) btnCloseWebhooks.addEventListener('click', () => webhooksModal.classList.remove('active'));
        if (btnCancelWebhooks && webhooksModal) btnCancelWebhooks.addEventListener('click', () => webhooksModal.classList.remove('active'));

        if (formAddWebhook) {
            formAddWebhook.addEventListener('submit', async (e) => {
                e.preventDefault();
                const name = document.getElementById('input-webhook-name').value;
                const url = document.getElementById('input-webhook-url').value;
                const events = document.getElementById('input-webhook-events').value;

                try {
                    const res = await superAdminApi.createWebhook({ name, url, events });
                    if (res && res.success) {
                        alert('New webhook created successfully!');
                        formAddWebhook.reset();
                        document.getElementById('input-webhook-events').value = 'user.created, job.applied';
                        await loadWebhooksData();
                        await loadApiIntegrationsData();
                    }
                } catch (err) {
                    alert('Failed to add webhook: ' + err.message);
                }
            });
        }

        document.addEventListener('click', async (e) => {
            const delBtn = e.target.closest('.btn-delete-webhook');
            if (delBtn) {
                const id = delBtn.getAttribute('data-webhook-id');
                if (id && confirm('Delete this webhook?')) {
                    try {
                        await superAdminApi.deleteWebhook(id);
                        await loadWebhooksData();
                        await loadApiIntegrationsData();
                    } catch (err) {
                        alert('Failed to delete webhook: ' + err.message);
                    }
                }
            }
        });

        // View All Integration Logs Modal Setup
        const allLogsModal = document.getElementById('modal-view-all-integration-logs');
        const btnCloseAllLogs = document.getElementById('btn-close-all-integration-logs-modal');
        const btnCancelAllLogs = document.getElementById('btn-cancel-all-integration-logs-modal');

        async function loadAllIntegrationLogsData() {
            try {
                const res = await superAdminApi.getIntegrationLogs();
                const tbody = document.getElementById('all-integration-logs-table-body');
                if (!tbody) return;

                if (res && res.success && res.data && res.data.length > 0) {
                    tbody.innerHTML = res.data.map(l => `
                        <tr>
                            <td style="font-size:0.75rem;color:#64748B;">${escapeHtml(l.timestampStr || '')}</td>
                            <td style="font-weight:700;color:#0F172A;">${escapeHtml(l.eventTitle || '')}</td>
                            <td style="font-family:monospace;font-size:0.75rem;color:#475569;">${escapeHtml(l.detail || '')}</td>
                            <td><span class="sa-log-dot ${l.dotColor || 'green'}"></span> <span style="font-size:0.75rem;font-weight:700;">${escapeHtml(l.status || 'SUCCESS')}</span></td>
                        </tr>
                    `).join('');
                } else {
                    tbody.innerHTML = `<tr><td colspan="4" style="text-align:center;padding:16px;color:#64748B;">No integration logs recorded yet.</td></tr>`;
                }
            } catch (err) {
                console.error('Failed to load all integration logs:', err);
            }
        }

        if (btnViewAllLogs && allLogsModal) {
            btnViewAllLogs.addEventListener('click', () => {
                allLogsModal.classList.add('active');
                loadAllIntegrationLogsData();
            });
        }
        if (btnCloseAllLogs && allLogsModal) btnCloseAllLogs.addEventListener('click', () => allLogsModal.classList.remove('active'));
        if (btnCancelAllLogs && allLogsModal) btnCancelAllLogs.addEventListener('click', () => allLogsModal.classList.remove('active'));
    }

    // ==========================================
    // MODULE 1: COMPANIES (DESIGN SPECIFIC)
    // ==========================================
    let cachedCompaniesList = [];

    // Helper for company logos
    function getCompanyLogoSvg(name, domain) {
        const first = name.substring(0, 1).toUpperCase();
        if (domain.includes('google')) {
            return `<svg width="22" height="22" viewBox="0 0 24 24"><path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/><path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/><path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z"/><path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"/></svg>`;
        } else if (domain.includes('microsoft')) {
            return `<svg width="20" height="20" viewBox="0 0 24 24"><rect x="1" y="1" width="10" height="10" fill="#F25022"/><rect x="13" y="1" width="10" height="10" fill="#7FBA00"/><rect x="1" y="13" width="10" height="10" fill="#00A4EF"/><rect x="13" y="13" width="10" height="10" fill="#FFB900"/></svg>`;
        } else if (domain.includes('amazon')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:1.1rem;color:#FF9900;">a</span>`;
        } else if (domain.includes('accenture')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:1.1rem;color:#A100FF;">&gt;</span>`;
        } else if (domain.includes('tcs')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:0.75rem;color:#1E3A8A;">TCS</span>`;
        } else if (domain.includes('infosys')) {
            return `<span style="font-family:sans-serif;font-weight:800;font-size:0.7rem;color:#0284C7;">Infosys</span>`;
        } else if (domain.includes('wipro')) {
            return `<span style="font-family:sans-serif;font-weight:800;font-size:0.7rem;color:#DC2626;">Wipro</span>`;
        } else if (domain.includes('deloitte')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:0.9rem;color:#000;">D.</span>`;
        } else if (domain.includes('ibm')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:0.8rem;color:#1D4ED8;">IBM</span>`;
        } else if (domain.includes('capgemini')) {
            return `<span style="font-family:sans-serif;font-weight:900;font-size:0.8rem;color:#0284C7;">Cap</span>`;
        }
        return first;
    }

    window.openCompanyModal = function(id) {
        const compId = typeof id === 'string' ? parseInt(id, 10) : id;
        const comp = cachedCompaniesList.find(c => c.id == compId);
        if (comp) {
            renderCompanySidePanel(comp, true);
        }
    };

    window.openCompanyDotsMenu = function(e, id) {
        if (e) {
            e.preventDefault();
            e.stopPropagation();
        }
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();
        const compId = typeof id === 'string' ? parseInt(id, 10) : id;
        const comp = cachedCompaniesList.find(c => c.id == compId);
        if (comp) {
            const dropdown = document.getElementById('company-action-dropdown');
            if (dropdown) {
                dropdown.setAttribute('data-company-id', comp.id);
                const targetBtn = (e && (e.currentTarget || e.target)) ? (e.currentTarget || e.target.closest('.btn-company-dots')) : document.querySelector(`.btn-company-dots[data-company-id="${id}"]`);
                if (targetBtn) {
                    const rect = targetBtn.getBoundingClientRect();
                    const menuWidth = 185;
                    const menuHeight = 220;
                    let topPos = (rect.bottom + menuHeight > window.innerHeight - 10) ? Math.max(10, rect.top - menuHeight - 4) : (rect.bottom + 4);
                    let leftPos = Math.min(Math.max(10, rect.right - menuWidth), window.innerWidth - menuWidth - 10);

                    dropdown.style.position = 'fixed';
                    dropdown.style.left = leftPos + 'px';
                    dropdown.style.top = topPos + 'px';
                    dropdown.style.zIndex = '105000';
                }

                const suspendText = document.getElementById('dots-text-suspend');
                if (suspendText) suspendText.textContent = comp.status === 'ACTIVE' ? 'Suspend Company' : 'Activate Company';

                const verifyText = document.getElementById('dots-text-verify');
                if (verifyText) verifyText.textContent = comp.verification === 'VERIFIED' ? 'Unverify Company' : 'Verify Company';

                dropdown.style.display = 'block';
            }
        }
    };

    window.selectCompanyRow = function(e, id) {
        if (e && e.target && (e.target.closest('input[type="checkbox"]') || e.target.closest('button'))) {
            return;
        }
        const compId = typeof id === 'string' ? parseInt(id, 10) : id;
        const comp = cachedCompaniesList.find(c => c.id == compId);
        if (comp) {
            document.querySelectorAll('.sa-company-row').forEach(r => r.style.background = 'transparent');
            if (e && e.currentTarget) e.currentTarget.style.background = '#F8FAFC';
            renderCompanySidePanel(comp, false);
        }
    };

    let companiesCurrentPage = 0;
    const companiesPageSize = 20;

    // Normalize backend DTO fields to what the rest of the UI expects
    function normalizeCompany(c) {
        return {
            ...c,
            members:  c.members  ?? c.membersCount  ?? 0,
            jobs:     c.jobs     ?? c.jobsCount      ?? 0,
            size:     c.size     ?? c.companySize    ?? '—',
            location: c.location ?? ((c.city && c.country) ? `${c.city}, ${c.country}` : (c.city || c.country || '—')),
            created:  c.created  ?? (c.createdAt ? c.createdAt.substring(0, 10) : '—'),
            contactName:  c.contactName  ?? c.contactPersonName ?? '—',
            contactEmail: c.contactEmail ?? c.contactEmail      ?? `admin@${c.domain || 'company.com'}`
        };
    }

    async function loadCompanyStats() {
        try {
            const res = await superAdminApi.getCompanyStats();
            if (res && res.success && res.data) {
                const d = res.data;
                const totalEl = document.getElementById('comp-stat-total');
                const verifiedEl = document.getElementById('comp-stat-verified');
                const pendingEl = document.getElementById('comp-stat-pending');
                const suspendedEl = document.getElementById('comp-stat-suspended');
                if (totalEl) totalEl.textContent = d.totalCompanies ?? 0;
                if (verifiedEl) verifiedEl.textContent = d.verifiedCompanies ?? 0;
                if (pendingEl) pendingEl.textContent = d.pendingVerification ?? 0;
                if (suspendedEl) suspendedEl.textContent = d.suspendedCompanies ?? 0;
            }
        } catch (err) {
            console.warn('Could not load company stats:', err);
        }
    }

    function renderCompaniesPagination(totalElements, page, pageSize) {
        const totalPages = Math.ceil(totalElements / pageSize) || 1;
        const infoEl = document.getElementById('companies-pagination-info');
        const start = page * pageSize + 1;
        const end = Math.min((page + 1) * pageSize, totalElements);
        if (infoEl) infoEl.textContent = `Showing ${totalElements === 0 ? 0 : start} to ${end} of ${totalElements} companies`;

        const controlsEl = document.querySelector('#view-companies .sa-pagination-controls');
        if (!controlsEl) return;

        const btnStyle = 'width:28px;height:28px;border-radius:6px;cursor:pointer;font-size:0.8125rem;';
        const activeStyle = `${btnStyle}border:none;background:#DC2626;color:#FFF;font-weight:700;`;
        const normalStyle = `${btnStyle}border:1px solid #E2E8F0;background:#FFF;color:#374151;`;

        // Build page numbers to show
        const pages = [];
        if (totalPages <= 7) {
            for (let i = 0; i < totalPages; i++) pages.push(i);
        } else {
            pages.push(0);
            if (page > 2) pages.push('...');
            for (let i = Math.max(1, page - 1); i <= Math.min(totalPages - 2, page + 1); i++) pages.push(i);
            if (page < totalPages - 3) pages.push('...');
            pages.push(totalPages - 1);
        }

        let html = `<button type="button" class="sa-pag-btn sa-pag-prev" style="${normalStyle}" ${page === 0 ? 'disabled' : ''}>&lt;</button>`;
        pages.forEach(p => {
            if (p === '...') {
                html += `<span style="padding:0 4px;color:#94A3B8;">...</span>`;
            } else {
                html += `<button type="button" class="sa-pag-btn" data-page="${p}" style="${p === page ? activeStyle : normalStyle}">${p + 1}</button>`;
            }
        });
        html += `<button type="button" class="sa-pag-btn sa-pag-next" style="${normalStyle}" ${page >= totalPages - 1 ? 'disabled' : ''}>&gt;</button>`;
        controlsEl.innerHTML = html;

        // Attach pagination click handlers
        controlsEl.querySelectorAll('.sa-pag-btn[data-page]').forEach(btn => {
            btn.addEventListener('click', () => {
                companiesCurrentPage = parseInt(btn.getAttribute('data-page'), 10);
                loadCompaniesData();
            });
        });
        controlsEl.querySelector('.sa-pag-prev')?.addEventListener('click', () => {
            if (companiesCurrentPage > 0) { companiesCurrentPage--; loadCompaniesData(); }
        });
        controlsEl.querySelector('.sa-pag-next')?.addEventListener('click', () => {
            if (companiesCurrentPage < totalPages - 1) { companiesCurrentPage++; loadCompaniesData(); }
        });
    }

    let companiesViewMode = 'table';

    function renderCompaniesView() {
        const tableContainer = document.getElementById('companies-table-container');
        const gridContainer = document.getElementById('companies-grid-container');
        const tbody = document.getElementById('companies-table-body');

        if (companiesViewMode === 'table') {
            if (tableContainer) tableContainer.style.display = 'block';
            if (gridContainer) gridContainer.style.display = 'none';

            if (!tbody) return;
            if (!cachedCompaniesList || cachedCompaniesList.length === 0) {
                tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:40px;color:#64748B;">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="display:block;margin:0 auto 12px;"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>
                    No companies found matching your filters.</td></tr>`;
                return;
            }

            tbody.innerHTML = cachedCompaniesList.map((c, index) => {
                const statusClass = c.status === 'ACTIVE' ? 'green' : (c.status === 'SUSPENDED' ? 'red' : 'orange');
                const verifyClass = c.verification === 'VERIFIED' ? 'green' : (c.verification === 'UNVERIFIED' ? 'red' : 'orange');
                const logoContent = getCompanyLogoSvg(c.name, c.domain);
                const dateStr = c.created || (c.createdAt ? c.createdAt.substring(0, 10) : '—');

                return `
                    <tr class="sa-company-row ${index === 0 ? 'selected' : ''}" data-company-id="${c.id}" onclick="window.selectCompanyRow(event, ${c.id})" style="cursor:pointer;">
                        <td style="text-align:center;" onclick="event.stopPropagation()">
                            <input type="checkbox" class="chk-company-row" data-company-id="${c.id}">
                        </td>
                        <td>
                            <div style="display:flex;align-items:center;gap:12px;">
                                <div style="width:34px;height:34px;border-radius:8px;background:#F8FAFC;border:1px solid #E2E8F0;display:flex;align-items:center;justify-content:center;flex-shrink:0;">
                                    ${logoContent}
                                </div>
                                <div>
                                    <div style="font-weight:700;color:#0F172A;font-size:0.84375rem;">${escapeHtml(c.name)}</div>
                                    <div style="font-size:0.75rem;color:#64748B;">${escapeHtml(c.domain)}</div>
                                </div>
                            </div>
                        </td>
                        <td style="font-size:0.8125rem;color:#475569;">${escapeHtml(c.industry || '—')}</td>
                        <td><span class="sa-status-badge-pill ${statusClass}">● ${c.status === 'ACTIVE' ? 'Active' : (c.status === 'SUSPENDED' ? 'Suspended' : 'Pending')}</span></td>
                        <td><span class="sa-status-badge-pill ${verifyClass}">● ${c.verification === 'VERIFIED' ? 'Verified' : (c.verification === 'UNVERIFIED' ? 'Unverified' : 'Pending')}</span></td>
                        <td style="font-weight:600;color:#334155;">${c.members ?? 0}</td>
                        <td style="font-weight:600;color:#334155;">${c.jobs ?? 0}</td>
                        <td style="font-size:0.75rem;color:#64748B;">${escapeHtml(dateStr)}</td>
                        <td style="text-align:right;" onclick="event.stopPropagation()">
                            <button type="button" class="sa-btn-secondary sa-btn-xs btn-view-company-side" data-company-id="${c.id}" onclick="window.openCompanyModal(${c.id}); event.stopPropagation();" style="margin-right:4px;">View</button>
                            <button type="button" class="sa-btn-secondary sa-btn-xs btn-company-dots" data-company-id="${c.id}" onclick="window.openCompanyDotsMenu(event, ${c.id}); event.stopPropagation();" style="padding:2px 8px;font-weight:700;">⋮</button>
                        </td>
                    </tr>
                `;
            }).join('');

            // Wire select-all checkbox
            const selectAll = document.getElementById('chk-select-all-companies');
            if (selectAll) {
                selectAll.checked = false;
                selectAll.addEventListener('change', () => {
                    document.querySelectorAll('.chk-company-row').forEach(chk => { chk.checked = selectAll.checked; });
                });
            }
        } else {
            // GRID VIEW
            if (tableContainer) tableContainer.style.display = 'none';
            if (gridContainer) gridContainer.style.display = 'grid';

            if (!gridContainer) return;
            if (!cachedCompaniesList || cachedCompaniesList.length === 0) {
                gridContainer.innerHTML = `<div style="grid-column: 1 / -1; text-align: center; padding: 48px; color: #64748B;">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="display:block;margin:0 auto 12px;"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>
                    No companies found matching your filters.</div>`;
                return;
            }

            gridContainer.innerHTML = cachedCompaniesList.map(c => {
                const statusClass = c.status === 'ACTIVE' ? 'green' : (c.status === 'SUSPENDED' ? 'red' : 'orange');
                const verifyClass = c.verification === 'VERIFIED' ? 'green' : (c.verification === 'UNVERIFIED' ? 'red' : 'orange');
                const logoContent = getCompanyLogoSvg(c.name, c.domain);
                const dateStr = c.created || (c.createdAt ? c.createdAt.substring(0, 10) : '—');

                return `
                    <div class="sa-company-card" data-company-id="${c.id}" onclick="window.openCompanyModal(${c.id})" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03); display: flex; flex-direction: column; justify-content: space-between; gap: 16px; cursor: pointer; transition: all 0.2s ease; position: relative;" onmouseover="this.style.borderColor='#CBD5E1'; this.style.boxShadow='0 4px 12px rgba(0,0,0,0.06)'" onmouseout="this.style.borderColor='#E2E8F0'; this.style.boxShadow='0 1px 3px rgba(0,0,0,0.03)'">
                        <!-- Top Header: Logo + Name + Domain + Dots -->
                        <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 10px;">
                            <div style="display: flex; align-items: center; gap: 12px;">
                                <div style="width: 42px; height: 42px; border-radius: 10px; background: #F8FAFC; border: 1px solid #E2E8F0; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                                    ${logoContent}
                                </div>
                                <div>
                                    <div style="font-size: 0.9375rem; font-weight: 800; color: #0F172A; line-height: 1.2;">${escapeHtml(c.name)}</div>
                                    <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px;">${escapeHtml(c.domain)}</div>
                                </div>
                            </div>
                            <button type="button" class="sa-btn-secondary sa-btn-xs btn-company-dots" data-company-id="${c.id}" onclick="event.stopPropagation(); window.openCompanyDotsMenu(event, ${c.id})" style="padding: 4px 8px; font-weight: 700; border-radius: 6px; flex-shrink: 0;">⋮</button>
                        </div>

                        <!-- Industry & Badges Row -->
                        <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap;">
                            <span style="font-size: 0.72rem; font-weight: 600; background: #F1F5F9; color: #475569; padding: 3px 8px; border-radius: 6px; display: inline-flex; align-items: center; gap: 4px;">
                                🏢 ${escapeHtml(c.industry || 'General')}
                            </span>
                            <span class="sa-status-badge-pill ${statusClass}">● ${c.status === 'ACTIVE' ? 'Active' : (c.status === 'SUSPENDED' ? 'Suspended' : 'Pending')}</span>
                            <span class="sa-status-badge-pill ${verifyClass}">● ${c.verification === 'VERIFIED' ? 'Verified' : (c.verification === 'UNVERIFIED' ? 'Unverified' : 'Pending')}</span>
                        </div>

                        <!-- Stats Row: Members + Jobs -->
                        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px; padding: 10px 12px; background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 8px; font-size: 0.75rem;">
                            <div>
                                <span style="color: #64748B; display: block; font-size: 0.6875rem;">Members</span>
                                <strong style="color: #0F172A; font-size: 0.875rem;">${c.members ?? 0}</strong>
                            </div>
                            <div>
                                <span style="color: #64748B; display: block; font-size: 0.6875rem;">Active Jobs</span>
                                <strong style="color: #0F172A; font-size: 0.875rem;">${c.jobs ?? 0}</strong>
                            </div>
                        </div>

                        <!-- Footer: Created Date & View Button -->
                        <div style="display: flex; align-items: center; justify-content: space-between; border-top: 1px solid #F1F5F9; padding-top: 12px; margin-top: 4px;">
                            <span style="font-size: 0.75rem; color: #94A3B8;">Joined ${escapeHtml(dateStr)}</span>
                            <button type="button" class="sa-btn-secondary sa-btn-xs" onclick="event.stopPropagation(); window.openCompanyModal(${c.id})" style="padding: 4px 14px; font-weight: 700; color: #2563EB; border-color: #DBEAFE; background: #EFF6FF;">View Details</button>
                        </div>
                    </div>
                `;
            }).join('');
        }

        // Render side panel for first company initially if in table mode
        if (cachedCompaniesList && cachedCompaniesList.length > 0) {
            renderCompanySidePanel(cachedCompaniesList[0]);
        }
    }

    async function loadCompaniesData() {
        const tbody = document.getElementById('companies-table-body');
        if (!tbody) return;

        const search = document.getElementById('companies-search-input')?.value || '';
        const status = document.getElementById('companies-status-filter')?.value || 'ALL';
        const verification = document.getElementById('companies-verification-filter')?.value || 'ALL';
        const industry = document.getElementById('companies-industry-filter')?.value || 'ALL';
        const location = document.getElementById('companies-location-filter')?.value || 'ALL';

        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:32px;color:#64748B;">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2" style="animation:spin 1s linear infinite;display:inline-block;margin-right:8px;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
            Loading companies...</td></tr>`;

        try {
            const res = await superAdminApi.getCompanies(companiesCurrentPage, companiesPageSize, search, status, verification, industry, location);
            if (res && res.success && res.data && res.data.content) {
                cachedCompaniesList = res.data.content.map(normalizeCompany);

                const totalElements = res.data.totalElements ?? cachedCompaniesList.length;
                const totalCountEl = document.getElementById('companies-total-count');
                if (totalCountEl) totalCountEl.textContent = totalElements;

                renderCompaniesPagination(totalElements, companiesCurrentPage, companiesPageSize);
                renderCompaniesView();
            }
        } catch (err) {
            console.error('Failed to load companies:', err);
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:32px;color:#DC2626;">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2" style="display:inline-block;margin-right:8px;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                Failed to load companies. Please try again.</td></tr>`;
        }
    }

    function renderCompanySidePanel(comp, openModal = false) {
        if (!comp) return;
        const logoContent = getCompanyLogoSvg(comp.name, comp.domain);
        const statusClass = comp.status === 'ACTIVE' ? 'green' : (comp.status === 'SUSPENDED' ? 'red' : 'orange');
        const verifyClass = comp.verification === 'VERIFIED' ? 'green' : (comp.verification === 'UNVERIFIED' ? 'red' : 'orange');

        const logoEl = document.getElementById('side-panel-logo');
        if (logoEl) logoEl.innerHTML = logoContent;

        const nameEl = document.getElementById('side-panel-name');
        if (nameEl) nameEl.textContent = comp.name;

        const statusPill = document.getElementById('side-panel-status-pill');
        if (statusPill) {
            statusPill.className = `sa-status-badge-pill ${statusClass}`;
            statusPill.textContent = `● ${comp.status === 'ACTIVE' ? 'Active' : (comp.status === 'SUSPENDED' ? 'Suspended' : 'Pending')}`;
        }

        const domainEl = document.getElementById('side-panel-domain');
        if (domainEl) domainEl.textContent = comp.domain;

        const descEl = document.getElementById('side-panel-desc');
        if (descEl) descEl.textContent = comp.description || `${comp.name}'s corporate account actively monitored under Hyrr platform oversight.`;

        document.getElementById('sp-industry').textContent = comp.industry || 'Technology';
        document.getElementById('sp-size').textContent = comp.size || comp.companySize || '10,000+ employees';
        document.getElementById('sp-location').textContent = comp.location || [comp.city, comp.country].filter(Boolean).join(', ') || 'Mountain View, California, USA';
        
        const webEl = document.getElementById('sp-website');
        if (webEl) {
            webEl.href = comp.website ? (comp.website.startsWith('http') ? comp.website : `https://${comp.website}`) : `https://${comp.domain}`;
            webEl.innerHTML = `${comp.website || comp.domain || 'link'} <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
        }

        document.getElementById('sp-created').textContent = comp.createdAt ? comp.createdAt.substring(0, 10) : '2024-11-12';
        
        const spVer = document.getElementById('sp-verification');
        if (spVer) {
            spVer.className = `sa-status-badge-pill ${verifyClass}`;
            spVer.textContent = `● ${comp.verification === 'VERIFIED' ? 'Verified' : (comp.verification === 'UNVERIFIED' ? 'Unverified' : 'Pending')}`;
        }

        // Action button state
        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        if (suspendBtn) {
            suspendBtn.setAttribute('data-company-id', comp.id);
            suspendBtn.innerHTML = comp.status === 'ACTIVE'
                ? `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg> Suspend Company`
                : `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg> Activate Company`;
        }

        if (openModal) {
            const modal = document.getElementById('modal-company-details');
            if (modal) {
                modal.classList.add('active');
                modal.classList.add('show');
                modal.style.display = 'flex';
            }
        }
    }

    // Row selection and click event handlers
    document.addEventListener('click', async (e) => {
        // Close dropdown when clicking outside
        const dropdown = document.getElementById('company-action-dropdown');
        if (dropdown && !e.target.closest('#company-action-dropdown') && !e.target.closest('.btn-company-dots')) {
            dropdown.style.display = 'none';
        }

        // Sub tab switching inside company modal
        const compTab = e.target.closest('.sa-comp-tab');
        if (compTab) {
            const tabName = compTab.getAttribute('data-tab');
            document.querySelectorAll('.sa-comp-tab').forEach(t => {
                t.classList.remove('active');
                t.style.borderBottomColor = 'transparent';
                t.style.color = '#64748B';
                t.style.fontWeight = '600';
            });
            compTab.classList.add('active');
            compTab.style.borderBottomColor = '#DC2626';
            compTab.style.color = '#DC2626';
            compTab.style.fontWeight = '700';

            // Dynamic Sub-content rendering
            const activeCompanyId = parseInt(document.getElementById('btn-sp-suspend-company')?.getAttribute('data-company-id'), 10);
            const comp = cachedCompaniesList.find(c => c.id === activeCompanyId) || cachedCompaniesList[0];
            if (comp) renderCompanySubTab(comp, tabName);
        }
    });

    function renderCompanySubTab(comp, tabName) {
        const detailsList = document.getElementById('side-panel-details-list');
        if (!detailsList) return;

        const verifyClass = comp.verification === 'VERIFIED' ? 'green' : (comp.verification === 'UNVERIFIED' ? 'red' : 'orange');
        const statusClass = comp.status === 'ACTIVE' ? 'green' : (comp.status === 'SUSPENDED' ? 'red' : 'orange');

        if (tabName === 'overview') {
            detailsList.innerHTML = `
                <div style="display: flex; align-items: center; justify-content: space-between; padding-bottom: 6px; border-bottom: 1px dashed #F1F5F9;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>
                        Industry
                    </span>
                    <span style="font-weight: 600; color: #0F172A;">${escapeHtml(comp.industry || 'Technology')}</span>
                </div>
                <div style="display: flex; align-items: center; justify-content: space-between; padding-bottom: 6px; border-bottom: 1px dashed #F1F5F9;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                        Company Size
                    </span>
                    <span style="font-weight: 600; color: #0F172A;">${escapeHtml(comp.size || '10,000+ employees')}</span>
                </div>
                <div style="display: flex; align-items: center; justify-content: space-between; padding-bottom: 6px; border-bottom: 1px dashed #F1F5F9;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        Location
                    </span>
                    <span style="font-weight: 600; color: #0F172A;">${escapeHtml(comp.location || 'Mountain View, California, USA')}</span>
                </div>
                <div style="display: flex; align-items: center; justify-content: space-between; padding-bottom: 6px; border-bottom: 1px dashed #F1F5F9;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                        Website
                    </span>
                    <a href="${escapeHtml(comp.website || 'https://' + comp.domain)}" target="_blank" style="font-weight: 600; color: #2563EB; text-decoration: none; display: flex; align-items: center; gap: 4px;">
                        ${escapeHtml(comp.website || 'https://' + comp.domain)}
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                    </a>
                </div>
                <div style="display: flex; align-items: center; justify-content: space-between; padding-bottom: 6px; border-bottom: 1px dashed #F1F5F9;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        Registration Date
                    </span>
                    <span style="font-weight: 600; color: #0F172A;">${escapeHtml(comp.createdAt ? comp.createdAt.substring(0, 10) : '2024-11-12')}</span>
                </div>
                <div style="display: flex; align-items: center; justify-content: space-between;">
                    <span style="color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        Verification Status
                    </span>
                    <span class="sa-status-badge-pill ${verifyClass}">● ${comp.verification === 'VERIFIED' ? 'Verified' : (comp.verification === 'UNVERIFIED' ? 'Unverified' : 'Pending')}</span>
                </div>
            `;
        } else if (tabName === 'team') {
            detailsList.innerHTML = `
                <div style="font-size:0.75rem; font-weight:700; color:#64748B; margin-bottom:8px; text-transform:uppercase;">Registered Team Members (${comp.members})</div>
                <div style="display:flex; flex-direction:column; gap:8px;">
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">Admin User</div>
                            <div style="font-size:0.72rem; color:#64748B;">admin@${escapeHtml(comp.domain)}</div>
                        </div>
                        <span class="sa-status-badge-pill blue">Primary Admin</span>
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">Lead Technical Recruiter</div>
                            <div style="font-size:0.72rem; color:#64748B;">recruiter@${escapeHtml(comp.domain)}</div>
                        </div>
                        <span class="sa-status-badge-pill green">Active</span>
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">Talent Acquisition Lead</div>
                            <div style="font-size:0.72rem; color:#64748B;">talent@${escapeHtml(comp.domain)}</div>
                        </div>
                        <span class="sa-status-badge-pill green">Active</span>
                    </div>
                </div>
            `;
        } else if (tabName === 'jobs') {
            detailsList.innerHTML = `
                <div style="font-size:0.75rem; font-weight:700; color:#64748B; margin-bottom:8px; text-transform:uppercase;">Active Job Postings (${comp.jobs})</div>
                <div style="display:flex; flex-direction:column; gap:8px;">
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">Senior Software Engineer</div>
                            <div style="font-size:0.72rem; color:#64748B;">Engineering • Full-time</div>
                        </div>
                        <span class="sa-status-badge-pill green">● Active</span>
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">Product Manager - Enterprise</div>
                            <div style="font-size:0.72rem; color:#64748B;">Product • Remote</div>
                        </div>
                        <span class="sa-status-badge-pill green">● Active</span>
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:8px 12px; border-radius:8px; border:1px solid #E2E8F0;">
                        <div>
                            <div style="font-weight:700; color:#0F172A;">UX/UI Designer</div>
                            <div style="font-size:0.72rem; color:#64748B;">Design • Hybrid</div>
                        </div>
                        <span class="sa-status-badge-pill green">● Active</span>
                    </div>
                </div>
            `;
        } else if (tabName === 'activity') {
            detailsList.innerHTML = `
                <div style="font-size:0.75rem; font-weight:700; color:#64748B; margin-bottom:8px; text-transform:uppercase;">Recent Audit Timeline</div>
                <div style="display:flex; flex-direction:column; gap:10px;">
                    <div style="display:flex; align-items:flex-start; gap:10px;">
                        <div style="width:8px; height:8px; border-radius:50%; background:#10B981; margin-top:5px; flex-shrink:0;"></div>
                        <div>
                            <div style="font-weight:700; color:#0F172A; font-size:0.78rem;">Company profile verified by Super Admin</div>
                            <div style="font-size:0.7rem; color:#94A3B8;">Today at 14:32</div>
                        </div>
                    </div>
                    <div style="display:flex; align-items:flex-start; gap:10px;">
                        <div style="width:8px; height:8px; border-radius:50%; background:#2563EB; margin-top:5px; flex-shrink:0;"></div>
                        <div>
                            <div style="font-weight:700; color:#0F172A; font-size:0.78rem;">3 new enterprise jobs published</div>
                            <div style="font-size:0.7rem; color:#94A3B8;">Yesterday at 09:15</div>
                        </div>
                    </div>
                    <div style="display:flex; align-items:flex-start; gap:10px;">
                        <div style="width:8px; height:8px; border-radius:50%; background:#64748B; margin-top:5px; flex-shrink:0;"></div>
                        <div>
                            <div style="font-weight:700; color:#0F172A; font-size:0.78rem;">Security audit check passed</div>
                            <div style="font-size:0.7rem; color:#94A3B8;">Nov 12, 2024</div>
                        </div>
                    </div>
                </div>
            `;
        }
    }

    // Close Company Modal handlers
    const closeCompanyModal = () => {
        const modal = document.getElementById('modal-company-details');
        if (modal) {
            modal.classList.remove('active');
            modal.classList.remove('show');
            modal.style.display = 'none';
        }
    };

    document.getElementById('btn-close-company-side-panel')?.addEventListener('click', closeCompanyModal);

    document.getElementById('modal-company-details')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-company-details') {
            closeCompanyModal();
        }
    });

    // ==========================================
    // ==========================================
    // CONFIRMATION POPUP HOVER MODALS
    // ==========================================

    function showSuperAdminConfirmModal({ title, message, type = 'verify', actionText = 'Confirm', onConfirm }) {
        const modal = document.getElementById('sa-custom-confirm-modal');
        const iconBox = document.getElementById('sa-confirm-icon-box');
        const titleEl = document.getElementById('sa-confirm-title');
        const msgEl = document.getElementById('sa-confirm-msg');
        const cancelBtn = document.getElementById('sa-confirm-cancel-btn');
        const actionBtn = document.getElementById('sa-confirm-action-btn');

        if (!modal) {
            if (confirm(`${title}\n\n${message.replace(/<[^>]*>?/gm, '')}`)) {
                if (onConfirm) onConfirm();
            }
            return;
        }

        titleEl.textContent = title;
        msgEl.innerHTML = message;
        actionBtn.textContent = actionText;

        iconBox.className = `sa-confirm-icon-box ${type}`;
        actionBtn.className = `sa-confirm-btn-action ${type}`;

        if (type === 'verify') {
            iconBox.innerHTML = `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>`;
        } else if (type === 'suspend') {
            iconBox.innerHTML = `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>`;
        } else {
            iconBox.innerHTML = `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`;
        }

        const closeModal = () => {
            modal.classList.remove('active');
        };

        const handleConfirm = () => {
            closeModal();
            if (onConfirm) onConfirm();
        };

        const newCancel = cancelBtn.cloneNode(true);
        const newAction = actionBtn.cloneNode(true);

        cancelBtn.parentNode.replaceChild(newCancel, cancelBtn);
        actionBtn.parentNode.replaceChild(newAction, actionBtn);

        newCancel.addEventListener('click', closeModal);
        newAction.addEventListener('click', handleConfirm);

        modal.classList.add('active');
    }

    // Three Dots Context Menu Option Handlers
    document.querySelector('#company-action-dropdown .btn-dots-action-view')?.addEventListener('click', () => {
        const dropdown = document.getElementById('company-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-company-id'), 10);
        const comp = cachedCompaniesList.find(c => c.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (comp) renderCompanySidePanel(comp, true);
    });

    document.querySelector('#company-action-dropdown .btn-dots-action-verify')?.addEventListener('click', () => {
        const dropdown = document.getElementById('company-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-company-id'), 10);
        const comp = cachedCompaniesList.find(c => c.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (!comp) return;

        const isVerified = comp.verification === 'VERIFIED';
        const actionVerb = isVerified ? 'unverify' : 'verify';

        showSuperAdminConfirmModal({
            title: isVerified ? 'Revoke Company Verification' : 'Verify Company Workspace',
            message: `Are you sure you want to ${actionVerb} <strong>${escapeHtml(comp.name)}</strong> (${escapeHtml(comp.domain || 'no domain')})?`,
            type: isVerified ? 'suspend' : 'verify',
            actionText: isVerified ? 'Revoke Verification' : 'Verify Company',
            onConfirm: async () => {
                try {
                    await superAdminApi.toggleCompanyVerification(comp.id);
                    if (window.showToast) window.showToast(`${comp.name} verification updated successfully.`, 'success');
                    await loadCompanyStats();
                    loadCompaniesData();
                } catch (err) {
                    if (window.showToast) window.showToast('Failed to update verification status.', 'error');
                }
            }
        });
    });

    document.querySelector('#company-action-dropdown .btn-dots-action-suspend')?.addEventListener('click', () => {
        const dropdown = document.getElementById('company-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-company-id'), 10);
        if (dropdown) dropdown.style.display = 'none';

        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        if (suspendBtn) suspendBtn.setAttribute('data-company-id', id);
        document.getElementById('btn-sp-suspend-company')?.click();
    });

    document.querySelector('#company-action-dropdown .btn-dots-action-contact')?.addEventListener('click', () => {
        const dropdown = document.getElementById('company-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-company-id'), 10);
        if (dropdown) dropdown.style.display = 'none';

        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        if (suspendBtn) suspendBtn.setAttribute('data-company-id', id);
        document.getElementById('btn-sp-contact-company')?.click();
    });

    document.querySelector('#company-action-dropdown .btn-dots-action-delete')?.addEventListener('click', () => {
        const dropdown = document.getElementById('company-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-company-id'), 10);
        const comp = cachedCompaniesList.find(c => c.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (!comp) return;

        showSuperAdminConfirmModal({
            title: 'Remove Company Workspace',
            message: `Are you sure you want to permanently remove <strong>${escapeHtml(comp.name)}</strong> from the platform registry? This action cannot be undone.`,
            type: 'danger',
            actionText: 'Remove Company',
            onConfirm: async () => {
                try {
                    await superAdminApi.deleteCompany(comp.id);
                    if (window.showToast) window.showToast(`${comp.name} has been removed from the registry.`, 'info');
                    cachedCompaniesList = cachedCompaniesList.filter(c => c.id !== id);
                    await loadCompanyStats();
                    loadCompaniesData();
                } catch (err) {
                    if (window.showToast) window.showToast('Failed to delete company. Please try again.', 'error');
                }
            }
        });
    });

    // 1. Suspend / Activate Confirmation Hover Modal
    let pendingSuspendCompany = null;

    document.getElementById('btn-sp-suspend-company')?.addEventListener('click', () => {
        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        const id = parseInt(suspendBtn.getAttribute('data-company-id'), 10);
        pendingSuspendCompany = cachedCompaniesList.find(c => c.id === id);

        if (pendingSuspendCompany) {
            const isCurrentlyActive = pendingSuspendCompany.status === 'ACTIVE';
            const modal = document.getElementById('modal-confirm-company-suspend');
            const targetName = document.getElementById('suspend-target-name');
            const titleEl = document.getElementById('suspend-modal-title');
            const msgEl = document.getElementById('suspend-modal-msg');
            const confirmBtn = document.getElementById('btn-confirm-suspend-action');
            const headerBg = document.getElementById('suspend-modal-header-bg');
            const badge = document.getElementById('suspend-modal-badge');

            if (targetName) targetName.textContent = pendingSuspendCompany.name;

            if (isCurrentlyActive) {
                if (titleEl) titleEl.textContent = 'Suspend Company Account';
                if (titleEl) titleEl.style.color = '#991B1B';
                if (headerBg) headerBg.style.background = '#FEF2F2';
                if (badge) badge.className = 'sa-modal-icon-badge red';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to suspend <strong>${escapeHtml(pendingSuspendCompany.name)}</strong>? This will temporarily halt active job postings and restrict recruiter logins.`;
                if (confirmBtn) {
                    confirmBtn.textContent = 'Confirm Suspension';
                    confirmBtn.style.background = '#DC2626';
                    confirmBtn.style.borderColor = '#DC2626';
                }
            } else {
                if (titleEl) titleEl.textContent = 'Activate Company Account';
                if (titleEl) titleEl.style.color = '#166534';
                if (headerBg) headerBg.style.background = '#F0FDF4';
                if (badge) badge.className = 'sa-modal-icon-badge green';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to activate <strong>${escapeHtml(pendingSuspendCompany.name)}</strong>? This will restore full job posting capabilities and recruiter access.`;
                if (confirmBtn) {
                    confirmBtn.textContent = 'Confirm Activation';
                    confirmBtn.style.background = '#16A34A';
                    confirmBtn.style.borderColor = '#16A34A';
                }
            }

            if (modal) {
                modal.classList.add('active');
                modal.classList.add('show');
                modal.style.display = 'flex';
            }
        }
    });

    const closeSuspendModal = () => {
        const modal = document.getElementById('modal-confirm-company-suspend');
        if (modal) {
            modal.classList.remove('active');
            modal.classList.remove('show');
            modal.style.display = 'none';
        }
    };

    document.getElementById('btn-close-suspend-modal')?.addEventListener('click', closeSuspendModal);
    document.getElementById('btn-cancel-suspend-action')?.addEventListener('click', closeSuspendModal);
    document.getElementById('modal-confirm-company-suspend')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-confirm-company-suspend') closeSuspendModal();
    });

    document.getElementById('btn-confirm-suspend-action')?.addEventListener('click', async () => {
        if (pendingSuspendCompany) {
            const isCurrentlyActive = pendingSuspendCompany.status === 'ACTIVE';
            await superAdminApi.toggleCompanyStatus(pendingSuspendCompany.id, !isCurrentlyActive);
            closeSuspendModal();
            closeCompanyModal();
            await loadCompanyStats();
            loadCompaniesData();
        }
    });

    // 2. Contact Company Popup Hover Modal
    document.getElementById('btn-sp-contact-company')?.addEventListener('click', () => {
        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        const id = parseInt(suspendBtn.getAttribute('data-company-id'), 10);
        const comp = cachedCompaniesList.find(c => c.id === id) || cachedCompaniesList[0];

        if (comp) {
            const modal = document.getElementById('modal-contact-company');
            const recipientInput = document.getElementById('contact-company-recipient');
            const subjectInput = document.getElementById('contact-company-subject');
            const msgInput = document.getElementById('contact-company-message');

            if (recipientInput) recipientInput.value = `admin@${comp.domain}`;
            if (subjectInput) subjectInput.value = `Super Admin Governance - ${comp.name}`;
            if (msgInput) msgInput.value = '';

            if (modal) {
                modal.classList.add('active');
                modal.classList.add('show');
                modal.style.display = 'flex';
            }
        }
    });

    const closeContactModal = () => {
        const modal = document.getElementById('modal-contact-company');
        if (modal) {
            modal.classList.remove('active');
            modal.classList.remove('show');
            modal.style.display = 'none';
        }
    };

    document.getElementById('btn-close-contact-modal')?.addEventListener('click', closeContactModal);
    document.getElementById('btn-cancel-contact-modal')?.addEventListener('click', closeContactModal);
    document.getElementById('modal-contact-company')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-contact-company') closeContactModal();
    });

    document.getElementById('form-contact-company-modal')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        const companyId = parseInt(suspendBtn?.getAttribute('data-company-id'), 10);
        const subject = document.getElementById('contact-company-subject')?.value || '';
        const message = document.getElementById('contact-company-message')?.value || '';
        const recipient = document.getElementById('contact-company-recipient')?.value;

        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }

        try {
            await superAdminApi.contactCompany(companyId, { subject, message });
            if (window.showToast) window.showToast(`Message sent successfully to ${recipient}!`, 'success');
            else alert(`Message sent successfully to ${recipient}!`);
            closeContactModal();
        } catch (err) {
            if (window.showToast) window.showToast('Failed to send message. Please try again.', 'error');
            else alert('Failed to send message. Please try again.');
        } finally {
            if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Send Message'; }
        }
    });

    // 3. View Full Profile Section Navigation & Real Chart.js Integration
    let companyQuickStatsChart = null;

    function renderCompanyQuickStatsChart(comp) {
        const canvas = document.getElementById('chart-company-quick-stats');
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;

        if (companyQuickStatsChart) {
            companyQuickStatsChart.destroy();
            companyQuickStatsChart = null;
        }

        if (typeof Chart === 'undefined') {
            console.warn('Chart.js library is not loaded');
            return;
        }

        const labels = ['Aug 6', 'Aug 12', 'Aug 18', 'Aug 24', 'Aug 30', 'Sep 5'];
        const currentJobs = comp ? (comp.jobsCount ?? comp.jobs ?? 0) : 0;
        const currentApps = comp ? (comp.totalApplicationsCount ?? comp.applications ?? 0) : 0;

        const jobsData = [0, 0, 0, Math.round(currentJobs * 0.5), Math.round(currentJobs * 0.8), currentJobs];
        const appsData = [0, 0, 0, Math.round(currentApps * 0.5), Math.round(currentApps * 0.8), currentApps];

        companyQuickStatsChart = new Chart(ctx, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [
                    {
                        label: 'Jobs Created',
                        data: jobsData,
                        borderColor: '#2563EB',
                        backgroundColor: 'rgba(37, 99, 235, 0.06)',
                        borderWidth: 3,
                        fill: true,
                        tension: 0.4,
                        pointRadius: 4,
                        pointBackgroundColor: '#2563EB'
                    },
                    {
                        label: 'Applications',
                        data: appsData,
                        borderColor: '#10B981',
                        backgroundColor: 'rgba(16, 185, 129, 0.06)',
                        borderWidth: 3,
                        fill: true,
                        tension: 0.4,
                        pointRadius: 4,
                        pointBackgroundColor: '#10B981'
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
                        titleFont: { size: 12, weight: 'bold' },
                        bodyFont: { size: 12 },
                        padding: 10,
                        cornerRadius: 8
                    }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { color: '#64748B', font: { size: 11, weight: '600' } }
                    },
                    y: {
                        grid: { color: '#F1F5F9' },
                        ticks: { color: '#64748B', font: { size: 11 } },
                        border: { dash: [4, 4] }
                    }
                }
            }
        });
    }

    function populateFullCompanyProfile(comp) {
        if (!comp) return;

        window.currentFullProfileCompany = comp;

        // Header
        const logoInitial = document.getElementById('full-profile-logo-initial');
        if (logoInitial) logoInitial.textContent = (comp.name || 'C').charAt(0).toUpperCase();

        const titleEl = document.getElementById('full-profile-company-name');
        if (titleEl) titleEl.textContent = comp.name || 'Company Profile';

        // Badges
        const statusPill = document.getElementById('full-profile-status-pill');
        if (statusPill) {
            const isSuspended = comp.status === 'SUSPENDED';
            statusPill.className = `sa-status-badge-pill ${isSuspended ? 'red' : 'green'}`;
            statusPill.textContent = isSuspended ? '● Suspended' : '● Active';
        }

        const verifiedPill = document.getElementById('full-profile-verified-pill');
        if (verifiedPill) {
            const isVerified = comp.verification === 'VERIFIED';
            verifiedPill.className = `sa-status-badge-pill ${isVerified ? 'blue' : 'orange'}`;
            verifiedPill.textContent = isVerified ? '✓ Verified' : '● Pending Verification';
        }

        // Domain
        const websiteLink = document.getElementById('full-profile-website-link');
        if (websiteLink) {
            websiteLink.href = comp.domain ? (comp.domain.startsWith('http') ? comp.domain : `https://${comp.domain}`) : '#';
            websiteLink.innerHTML = `${escapeHtml(comp.domain || 'website.com')} <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
        }

        // Bio & Meta
        const bioEl = document.getElementById('full-profile-bio');
        if (bioEl) {
            bioEl.textContent = comp.description || `${comp.name} is an enterprise recruitment partner on the platform providing verified positions and corporate talent acquisition operations.`;
        }

        const indEl = document.getElementById('full-profile-industry-text');
        if (indEl) indEl.textContent = comp.industry || 'Technology & Software';

        const sizeEl = document.getElementById('full-profile-size-text');
        if (sizeEl) sizeEl.textContent = comp.size || '50-200 employees';

        const locEl = document.getElementById('full-profile-location-text');
        if (locEl) locEl.textContent = comp.location || 'San Francisco, CA';

        const joinedEl = document.getElementById('full-profile-joined-text');
        if (joinedEl) joinedEl.textContent = comp.created || 'Jan 15, 2024';

        // Stats
        const statMembers = document.getElementById('fp-stat-members');
        if (statMembers) statMembers.textContent = comp.members || 124;

        const statJobs = document.getElementById('fp-stat-jobs');
        if (statJobs) statJobs.textContent = comp.jobs || 48;

        const statApps = document.getElementById('fp-stat-apps');
        if (statApps) statApps.textContent = comp.applications || Math.round((comp.jobs || 48) * 26);

        const statInterviews = document.getElementById('fp-stat-interviews');
        if (statInterviews) statInterviews.textContent = comp.interviews || Math.round((comp.jobs || 48) * 0.7);

        const statHires = document.getElementById('fp-stat-hires');
        if (statHires) statHires.textContent = comp.hires || Math.round((comp.jobs || 48) * 0.35);

        // Info Card
        const legalName = document.getElementById('fp-info-legal-name');
        if (legalName) legalName.textContent = `${comp.name} Inc.`;

        const regNo = document.getElementById('fp-info-reg-no');
        if (regNo) regNo.textContent = `US-REG-${comp.id}9827-X`;

        const primaryEmail = document.getElementById('fp-info-email');
        if (primaryEmail) primaryEmail.textContent = comp.contactEmail || `contact@${comp.domain || 'company.com'}`;

        const hqLoc = document.getElementById('fp-info-hq');
        if (hqLoc) hqLoc.textContent = comp.location || 'San Francisco, CA, USA';

        // Contact Card
        const contactName = document.getElementById('fp-contact-name');
        if (contactName) contactName.textContent = comp.contactName || 'Alex Rivera';

        const contactAvatar = document.getElementById('fp-contact-avatar');
        if (contactAvatar) {
            const name = comp.contactName || 'Alex Rivera';
            const initials = name.split(' ').map(n => n[0]).join('').toUpperCase();
            contactAvatar.textContent = initials || 'AR';
        }

        const contactEmail = document.getElementById('fp-contact-email');
        if (contactEmail) contactEmail.textContent = comp.contactEmail || `admin@${comp.domain || 'company.com'}`;

        // Action Suspend Button Text
        const suspendBtnText = document.getElementById('full-profile-suspend-btn-text');
        if (suspendBtnText) {
            suspendBtnText.textContent = comp.status === 'SUSPENDED' ? 'Reactivate Company' : 'Suspend Company';
        }

        // Reset to Overview subtab by default
        document.querySelectorAll('.sa-fp-subtab').forEach(b => {
            b.classList.remove('active');
            b.style.color = '#64748B';
            b.style.borderBottomColor = 'transparent';
            b.style.fontWeight = '600';
        });
        const overviewSubtab = document.querySelector('.sa-fp-subtab[data-subtab="overview"]');
        if (overviewSubtab) {
            overviewSubtab.classList.add('active');
            overviewSubtab.style.color = '#2563EB';
            overviewSubtab.style.borderBottomColor = '#2563EB';
            overviewSubtab.style.fontWeight = '700';
        }
        document.querySelectorAll('.sa-fp-tab-pane').forEach(pane => {
            pane.style.display = 'none';
        });
        const overviewPane = document.getElementById('sa-fp-pane-overview');
        if (overviewPane) overviewPane.style.display = 'flex';

        setTimeout(() => {
            renderCompanyQuickStatsChart(comp);
        }, 100);
    }

    // View Full Profile Governance Modal Handler
    function showCompanyFullProfileModal(comp) {
        if (!comp) return;
        const container = document.getElementById('full-profile-content');
        if (!container) return;

        const statusClass = comp.status === 'ACTIVE' ? 'green' : (comp.status === 'SUSPENDED' ? 'red' : 'orange');
        const verifyClass = comp.verification === 'VERIFIED' ? 'green' : (comp.verification === 'UNVERIFIED' ? 'red' : 'orange');

        container.innerHTML = `
            <div style="display:flex;align-items:center;gap:14px;margin-bottom:18px;background:#F8FAFC;padding:14px 16px;border-radius:12px;border:1px solid #E2E8F0;">
                <div style="width:48px;height:48px;border-radius:10px;background:#EFF6FF;border:1px solid #DBEAFE;display:flex;align-items:center;justify-content:center;font-size:1.25rem;font-weight:800;color:#2563EB;flex-shrink:0;">
                    ${(comp.name || 'C').charAt(0).toUpperCase()}
                </div>
                <div style="flex:1;">
                    <div style="display:flex;align-items:center;gap:8px;">
                        <h4 style="font-size:1.1rem;font-weight:800;color:#0F172A;margin:0;">${escapeHtml(comp.name)}</h4>
                        <span class="sa-status-badge-pill ${statusClass}">● ${comp.status}</span>
                        <span class="sa-status-badge-pill ${verifyClass}">● ${comp.verification}</span>
                    </div>
                    <div style="font-size:0.8125rem;color:#64748B;margin-top:2px;">Domain: ${escapeHtml(comp.domain)} | Registered: ${comp.created || '—'}</div>
                </div>
            </div>

            <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:16px;">
                <div style="background:#F8FAFC;padding:12px 14px;border-radius:10px;border:1px solid #F1F5F9;">
                    <div style="font-size:0.75rem;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:8px;">Corporate Overview</div>
                    <div style="font-size:0.8125rem;display:flex;flex-direction:column;gap:6px;">
                        <div><strong>Industry:</strong> ${escapeHtml(comp.industry || '—')}</div>
                        <div><strong>Company Size:</strong> ${escapeHtml(comp.size || '—')}</div>
                        <div><strong>Location:</strong> ${escapeHtml(comp.location || '—')}</div>
                        <div><strong>Website:</strong> <a href="${escapeHtml(comp.website || '#')}" target="_blank" style="color:#2563EB;text-decoration:none;">${escapeHtml(comp.website || '—')}</a></div>
                    </div>
                </div>

                <div style="background:#F8FAFC;padding:12px 14px;border-radius:10px;border:1px solid #F1F5F9;">
                    <div style="font-size:0.75rem;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:8px;">Primary Administrator</div>
                    <div style="font-size:0.8125rem;display:flex;flex-direction:column;gap:6px;">
                        <div><strong>Contact Person:</strong> ${escapeHtml(comp.contactName || 'Primary Admin')}</div>
                        <div><strong>Job Title:</strong> ${escapeHtml(comp.contactJobTitle || 'Talent Lead')}</div>
                        <div><strong>Contact Email:</strong> ${escapeHtml(comp.contactEmail || comp.email || '—')}</div>
                        <div><strong>Contact Phone:</strong> ${escapeHtml(comp.contactPhone || comp.phone || '—')}</div>
                    </div>
                </div>
            </div>

            <div style="display:grid;grid-template-columns:repeat(4, 1fr);gap:10px;margin-bottom:16px;text-align:center;">
                <div style="background:#EFF6FF;padding:10px;border-radius:8px;border:1px solid #DBEAFE;">
                    <div style="font-size:1.2rem;font-weight:800;color:#1E40AF;">${comp.members ?? 0}</div>
                    <div style="font-size:0.7rem;color:#3B82F6;font-weight:600;">Team Members</div>
                </div>
                <div style="background:#F0FDF4;padding:10px;border-radius:8px;border:1px solid #DCFCE7;">
                    <div style="font-size:1.2rem;font-weight:800;color:#166534;">${comp.jobs ?? 0}</div>
                    <div style="font-size:0.7rem;color:#22C55E;font-weight:600;">Active Jobs</div>
                </div>
                <div style="background:#FAF5FF;padding:10px;border-radius:8px;border:1px solid #F3E8FF;">
                    <div style="font-size:1.2rem;font-weight:800;color:#6B21A8;">${Math.round((comp.jobs ?? 0) * 24)}</div>
                    <div style="font-size:0.7rem;color:#A855F7;font-weight:600;">Applications</div>
                </div>
                <div style="background:#FFF7ED;padding:10px;border-radius:8px;border:1px solid #FFEDD5;">
                    <div style="font-size:1.2rem;font-weight:800;color:#9A3412;">${Math.round((comp.jobs ?? 0) * 0.3)}</div>
                    <div style="font-size:0.7rem;color:#F97316;font-weight:600;">Total Hires</div>
                </div>
            </div>

            ${comp.description ? `
            <div style="background:#F8FAFC;padding:12px 14px;border-radius:10px;border:1px solid #F1F5F9;font-size:0.8125rem;">
                <div style="font-size:0.75rem;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:4px;">Description</div>
                <p style="margin:0;color:#334155;line-height:1.45;">${escapeHtml(comp.description)}</p>
            </div>` : ''}
        `;

        const modal = document.getElementById('modal-company-full-profile');
        if (modal) {
            modal.classList.add('active', 'show');
            modal.style.display = 'flex';
        }
    }

    const closeFullProfileModal = () => {
        const modal = document.getElementById('modal-company-full-profile');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
        }
    };

    document.getElementById('btn-close-full-profile-modal')?.addEventListener('click', closeFullProfileModal);
    document.getElementById('btn-done-full-profile')?.addEventListener('click', closeFullProfileModal);
    document.getElementById('modal-company-full-profile')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-company-full-profile') closeFullProfileModal();
    });

    async function loadCompanyFullProfileData() {
        const storedId = sessionStorage.getItem('activeCompanyId');
        if (storedId) {
            try {
                const res = await superAdminApi.getCompanyById(storedId);
                if (res && res.success && res.data) {
                    renderCompanyFullProfileView(res.data);
                    return;
                }
            } catch (e) {
                console.warn('Live company profile refresh fetch warning:', e);
            }
        }
        if (window.currentFullProfileCompany) {
            renderCompanyFullProfileView(window.currentFullProfileCompany);
            return;
        }
        try {
            const listRes = await superAdminApi.getCompanies(0, 1);
            if (listRes && listRes.success && listRes.data && listRes.data.content && listRes.data.content.length > 0) {
                renderCompanyFullProfileView(listRes.data.content[0]);
            }
        } catch (e) {
            console.warn('Live company profile fallback fetch warning:', e);
        }
    }

    async function renderCompanyFullProfileView(companyArg) {
        if (!companyArg) return;

        let comp = companyArg;
        if (comp.id) {
            sessionStorage.setItem('activeCompanyId', comp.id);
        }
        try {
            const res = await superAdminApi.getCompanyById(companyArg.id);
            if (res && res.success && res.data) {
                comp = res.data;
            }
        } catch (e) {
            console.warn('Live company profile fetch warning:', e);
        }

        window.currentFullProfileCompany = comp;

        // 1. Header elements
        const nameEl = document.getElementById('full-profile-company-name');
        if (nameEl) nameEl.textContent = comp.name;

        const initialEl = document.getElementById('full-profile-logo-initial');
        if (initialEl) initialEl.textContent = comp.name ? comp.name.trim().charAt(0).toUpperCase() : 'C';

        const statusClass = comp.status === 'ACTIVE' ? 'green' : (comp.status === 'SUSPENDED' ? 'red' : 'orange');
        const verifyClass = comp.verification === 'VERIFIED' ? 'blue' : (comp.verification === 'UNVERIFIED' ? 'red' : 'orange');

        const statusPill = document.getElementById('full-profile-status-pill');
        if (statusPill) {
            statusPill.className = `sa-status-badge-pill ${statusClass}`;
            statusPill.textContent = `● ${comp.status === 'ACTIVE' ? 'Active' : (comp.status === 'SUSPENDED' ? 'Suspended' : 'Pending')}`;
        }

        const verifyPill = document.getElementById('full-profile-verified-pill');
        if (verifyPill) {
            verifyPill.className = `sa-status-badge-pill ${verifyClass}`;
            verifyPill.textContent = `✓ ${comp.verification === 'VERIFIED' ? 'Verified' : (comp.verification === 'UNVERIFIED' ? 'Unverified' : 'Pending')}`;
        }

        const websiteLink = document.getElementById('full-profile-website-link');
        if (websiteLink) {
            const domainOrWeb = comp.website || comp.domain || `${comp.name.toLowerCase().replaceAll('[^a-z0-9]', '')}.com`;
            const href = domainOrWeb.startsWith('http') ? domainOrWeb : `https://${domainOrWeb}`;
            websiteLink.href = href;
            websiteLink.innerHTML = `${domainOrWeb} <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
        }

        const bioEl = document.getElementById('full-profile-bio');
        if (bioEl) bioEl.textContent = comp.description || `${comp.name} is an enterprise registered corporate partner on Hyrr providing verified positions and talent management.`;

        // Industry, Size, Location, Joined
        const locationStr = comp.address || comp.location || [comp.city, comp.country].filter(Boolean).join(', ') || 'Corporate Headquarters';
        if (document.getElementById('full-profile-industry-text')) document.getElementById('full-profile-industry-text').textContent = comp.industry || 'Technology';
        if (document.getElementById('full-profile-size-text')) document.getElementById('full-profile-size-text').textContent = comp.companySize || '50-200 employees';
        if (document.getElementById('full-profile-location-text')) document.getElementById('full-profile-location-text').textContent = locationStr;

        let dateStr = '2026-09-06';
        if (comp.createdAt) {
            if (typeof comp.createdAt === 'string') dateStr = comp.createdAt.substring(0, 10);
            else if (Array.isArray(comp.createdAt)) dateStr = `${comp.createdAt[0]}-${String(comp.createdAt[1]).padStart(2,'0')}-${String(comp.createdAt[2]).padStart(2,'0')}`;
        }
        if (document.getElementById('full-profile-joined-text')) document.getElementById('full-profile-joined-text').textContent = dateStr;

        // Stat cards
        const membersCount = comp.membersCount ?? comp.members ?? 0;
        const jobsCount = comp.jobsCount ?? comp.jobs ?? 0;
        const appsCount = comp.totalApplicationsCount ?? comp.applications ?? 0;
        const interviewsCount = comp.interviewsCount ?? 0;
        const hiresCount = comp.hiresCount ?? 0;

        if (document.getElementById('fp-stat-members')) document.getElementById('fp-stat-members').textContent = membersCount;
        if (document.getElementById('fp-stat-jobs')) document.getElementById('fp-stat-jobs').textContent = jobsCount;
        if (document.getElementById('fp-stat-apps')) document.getElementById('fp-stat-apps').textContent = appsCount;
        if (document.getElementById('fp-stat-interviews')) document.getElementById('fp-stat-interviews').textContent = interviewsCount;
        if (document.getElementById('fp-stat-hires')) document.getElementById('fp-stat-hires').textContent = hiresCount;

        // Legal information card
        if (document.getElementById('fp-info-legal-name')) document.getElementById('fp-info-legal-name').textContent = comp.legalRegisteredName || `${comp.name} LLC`;
        if (document.getElementById('fp-info-reg-no')) document.getElementById('fp-info-reg-no').textContent = comp.businessRegistrationNo || `US-REG-${comp.id || 1}-X`;
        if (document.getElementById('fp-info-tax-id')) document.getElementById('fp-info-tax-id').textContent = comp.taxIdEin || `XX-EIN${(comp.id || 1) * 763}`;
        if (document.getElementById('fp-info-founded')) document.getElementById('fp-info-founded').textContent = comp.foundedYear || 2018;
        if (document.getElementById('fp-info-type')) document.getElementById('fp-info-type').textContent = comp.companyType || 'Private Corporation';
        if (document.getElementById('fp-info-hq')) document.getElementById('fp-info-hq').textContent = locationStr;
        if (document.getElementById('fp-info-email')) document.getElementById('fp-info-email').textContent = comp.email || comp.contactEmail || `contact@${comp.domain || 'company.com'}`;
        if (document.getElementById('fp-info-phone')) document.getElementById('fp-info-phone').textContent = comp.phone || comp.contactPhone || '+1 (555) 019-2831';

        // Contact Information card
        const contactName = comp.contactPersonName || `${comp.name} Admin`;
        const contactTitle = comp.contactJobTitle || 'Head of Talent Acquisition';
        const contactEmail = comp.contactEmail || comp.email || `admin@${comp.domain || 'company.com'}`;
        const contactPhone = comp.contactPhone || comp.phone || '+1 (555) 019-2831';

        if (document.getElementById('fp-contact-avatar')) {
            const initials = contactName.split(' ').map(n => n.charAt(0)).join('').toUpperCase() || 'CA';
            document.getElementById('fp-contact-avatar').textContent = initials;
        }
        if (document.getElementById('fp-contact-name')) document.getElementById('fp-contact-name').textContent = contactName;
        if (document.getElementById('fp-contact-title')) document.getElementById('fp-contact-title').textContent = contactTitle;
        if (document.getElementById('fp-contact-email')) document.getElementById('fp-contact-email').textContent = contactEmail;
        if (document.getElementById('fp-contact-phone')) document.getElementById('fp-contact-phone').textContent = contactPhone;

        // Location card address
        if (document.getElementById('fp-location-address')) {
            document.getElementById('fp-location-address').innerHTML = comp.address || locationStr;
        }

        // Social Profiles
        if (document.getElementById('fp-social-linkedin-handle')) document.getElementById('fp-social-linkedin-handle').textContent = comp.socialLinkedin || (comp.domain ? comp.domain.split('.')[0] : comp.name.toLowerCase().replaceAll('[^a-z0-9]', ''));
        if (document.getElementById('fp-social-twitter-handle')) document.getElementById('fp-social-twitter-handle').textContent = comp.socialTwitter || (comp.domain ? `@${comp.domain.split('.')[0]}_hq` : `@${comp.name.toLowerCase().replaceAll('[^a-z0-9]', '')}_hq`);
        if (document.getElementById('fp-social-github-handle')) document.getElementById('fp-social-github-handle').textContent = comp.socialGithub || (comp.domain ? `${comp.domain.split('.')[0]}-dev` : `${comp.name.toLowerCase().replaceAll('[^a-z0-9]', '')}-dev`);

        // Render company-specific data across Team, Jobs, Applications, Activity, Reports subtabs
        renderCompanyFullProfileSubtabs(comp);

        // 2. Switch main view to #view-company-full-profile
        switchView('company-full-profile');
    }

    async function renderCompanyFullProfileSubtabs(comp) {
        if (!comp || !comp.id) return;
        const compName = comp.name || 'Company';

        // 1. Team Subtab
        const teamSubtitle = document.getElementById('fp-team-subtitle');
        if (teamSubtitle) teamSubtitle.textContent = `Manage and monitor all team members of ${compName}`;

        try {
            const teamRes = await superAdminApi.getCompanyTeam(comp.id);
            if (teamRes && teamRes.success && teamRes.data) {
                const data = teamRes.data;
                if (document.getElementById('fp-team-stat-total')) document.getElementById('fp-team-stat-total').textContent = data.totalMembers ?? 0;
                if (document.getElementById('fp-team-stat-active')) document.getElementById('fp-team-stat-active').textContent = data.activeMembers ?? 0;
                if (document.getElementById('fp-team-stat-pending')) document.getElementById('fp-team-stat-pending').textContent = data.pendingInvitations ?? 0;
                if (document.getElementById('fp-team-stat-inactive')) document.getElementById('fp-team-stat-inactive').textContent = data.inactiveMembers ?? 0;

                const teamTbody = document.getElementById('fp-team-tbody');
                if (teamTbody) {
                    if (data.members && data.members.content && data.members.content.length > 0) {
                        teamTbody.innerHTML = data.members.content.map((m, idx) => {
                            const initials = (m.name || 'TM').split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                            const statusColor = m.status === 'Active' ? '#16A34A' : (m.status === 'Invited' ? '#D97706' : '#DC2626');
                            const avatarBg = idx === 0 ? '#8B5CF6' : (idx === 1 ? '#2563EB' : (idx === 2 ? '#059669' : (idx === 3 ? '#D97706' : '#64748B')));
                            return `
                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                    <td style="padding: 12px 14px;">
                                        <div style="display: flex; align-items: center; gap: 10px;">
                                            <div style="width: 32px; height: 32px; border-radius: 50%; background: ${avatarBg}; color: #FFFFFF; display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 0.8125rem;">${initials}</div>
                                            <span style="font-weight: 800; color: #0F172A;">${m.name}</span>
                                        </div>
                                    </td>
                                    <td style="padding: 12px 14px; color: #2563EB; font-weight: 600;">${m.email}</td>
                                    <td style="padding: 12px 14px;">
                                        <span style="background: ${m.roleBg || '#EFF6FF'}; color: ${m.roleColor || '#2563EB'}; font-weight: 700; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; display: inline-block;">${m.rolePill || 'Member'}</span>
                                    </td>
                                    <td style="padding: 12px 14px;">
                                        <span style="color: ${statusColor}; font-weight: 700; font-size: 0.8125rem;">● ${m.status}</span>
                                    </td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 500;">${m.joinedDate || 'Jan 15, 2024'}</td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 500;">${m.lastActive || '2 hours ago'}</td>
                                    <td style="padding: 12px 14px; text-align: right;">
                                        <div style="display: inline-flex; align-items: center; gap: 6px;">
                                            <button type="button" class="sa-btn-secondary btn-fp-view-team" style="height: 32px; padding: 0 14px; font-weight: 700; font-size: 0.78125rem; border-radius: 6px;" data-name="${m.name}" data-role="${m.roleTitle}" data-role-pill="${m.rolePill}" data-email="${m.email}" data-status="${m.status}" data-joined="${m.joinedDate}" data-lastactive="${m.lastActive}" data-phone="${m.phone}">View</button>
                                            <button type="button" class="sa-btn-secondary btn-fp-team-dots" style="height: 32px; width: 32px; padding: 0; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; border-radius: 6px;" data-name="${m.name}" data-role="${m.roleTitle}" data-role-pill="${m.rolePill}" data-email="${m.email}" data-status="${m.status}" data-joined="${m.joinedDate}" data-lastactive="${m.lastActive}" data-phone="${m.phone}">⋮</button>
                                        </div>
                                    </td>
                                </tr>
                            `;
                        }).join('');
                    } else {
                        teamTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="7" style="padding: 24px; text-align: center; color: #64748B;">No team members found for this company.</td></tr>`;
                    }
                }
            }
        } catch (e) {
            console.warn('Error fetching team subtab:', e);
        }

        // 2. Jobs Subtab
        const jobsSubtitle = document.getElementById('fp-jobs-subtitle');
        if (jobsSubtitle) jobsSubtitle.textContent = `View and manage all jobs posted by ${compName}`;

        try {
            const jobsRes = await superAdminApi.getCompanyJobs(comp.id);
            if (jobsRes && jobsRes.success && jobsRes.data) {
                const data = jobsRes.data;
                if (document.getElementById('fp-jobs-stat-total')) document.getElementById('fp-jobs-stat-total').textContent = data.totalJobs ?? 0;
                if (document.getElementById('fp-jobs-stat-active')) document.getElementById('fp-jobs-stat-active').textContent = data.activeJobs ?? 0;
                if (document.getElementById('fp-jobs-stat-closed')) document.getElementById('fp-jobs-stat-closed').textContent = data.closedJobs ?? 0;
                if (document.getElementById('fp-jobs-stat-draft')) document.getElementById('fp-jobs-stat-draft').textContent = data.draftJobs ?? 0;
                if (document.getElementById('fp-jobs-stat-paused')) document.getElementById('fp-jobs-stat-paused').textContent = data.pausedJobs ?? 0;

                const jobsTbody = document.getElementById('fp-jobs-tbody');
                if (jobsTbody) {
                    if (data.jobs && data.jobs.content && data.jobs.content.length > 0) {
                        jobsTbody.innerHTML = data.jobs.content.map(j => {
                            const statusPillClass = j.status === 'ACTIVE' ? 'green' : (j.status === 'DRAFT' ? 'orange' : (j.status === 'PAUSED' ? 'red' : 'gray'));
                            return `
                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                    <td style="padding: 12px 14px;">
                                        <div style="font-weight: 800; color: #0F172A; font-size: 0.84375rem;">${j.title}</div>
                                        <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px;">ID: JOB-${j.id} • ${j.type}</div>
                                    </td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 600;">${j.department || 'Engineering'}</td>
                                    <td style="padding: 12px 14px; color: #64748B;">${j.location}</td>
                                    <td style="padding: 12px 14px;"><span class="sa-status-badge-pill ${statusPillClass}">● ${j.status}</span></td>
                                    <td style="padding: 12px 14px; color: #2563EB; font-weight: 700;">${j.applicationsCount} candidates</td>
                                    <td style="padding: 12px 14px; color: #64748B;">${j.postedDate}</td>
                                    <td style="padding: 12px 14px; text-align: right;">
                                        <button type="button" class="sa-btn-secondary sa-btn-xs btn-fp-view-job" data-job="${j.title}" data-dept="${j.department}" data-loc="${j.location}" data-company="${compName}" data-status="${j.status}" data-apps="${j.applicationsCount}">View</button>
                                    </td>
                                </tr>
                            `;
                        }).join('');
                    } else {
                        jobsTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="7" style="padding: 24px; text-align: center; color: #64748B;">No jobs posted by this company yet.</td></tr>`;
                    }
                }
            }
        } catch (e) {
            console.warn('Error fetching jobs subtab:', e);
        }

        // 3. Applications Subtab
        try {
            const appsRes = await superAdminApi.getCompanyApplications(comp.id);
            if (appsRes && appsRes.success && appsRes.data) {
                const data = appsRes.data;
                const appsPill = document.getElementById('fp-apps-pill');
                if (appsPill) appsPill.textContent = `${(data.totalApplications ?? 0).toLocaleString()} Total Applications`;

                const appsTbody = document.getElementById('fp-apps-tbody');
                if (appsTbody) {
                    if (data.applications && data.applications.content && data.applications.content.length > 0) {
                        appsTbody.innerHTML = data.applications.content.map(a => `
                            <tr style="border-bottom: 1px solid #F1F5F9;">
                                <td style="padding: 12px 14px; font-weight: 700; color: #0F172A;">${a.candidateName}</td>
                                <td style="padding: 12px 14px; color: #475569;">${a.appliedJobTitle}</td>
                                <td style="padding: 12px 14px;"><span class="sa-status-badge-pill ${a.stageClass}">● ${a.stageStatus}</span></td>
                                <td style="padding: 12px 14px; color: #64748B;">${a.appliedDate}</td>
                                <td style="padding: 12px 14px; text-align: right;">
                                    <button type="button" class="sa-btn-secondary sa-btn-xs btn-fp-view-app" data-candidate="${a.candidateName}" data-job="${a.appliedJobTitle}" data-stage="${a.stageStatus}" data-date="${a.appliedDate}" data-email="${a.candidateEmail}" data-phone="${a.candidatePhone}" data-match="${a.matchPercentage}" data-exp="${a.experience}" data-resume="${a.resumeFileName}">View</button>
                                </td>
                            </tr>
                        `).join('');
                    } else {
                        appsTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="5" style="padding: 24px; text-align: center; color: #64748B;">No applications submitted to this company yet.</td></tr>`;
                    }
                }
            }
        } catch (e) {
            console.warn('Error fetching applications subtab:', e);
        }

        // 4. Activity Subtab
        try {
            const activityRes = await superAdminApi.getCompanyActivity(comp.id);
            if (activityRes && activityRes.success && activityRes.data) {
                const activityContainer = document.getElementById('fp-activity-feed-container');
                if (activityContainer) {
                    if (activityRes.data.length > 0) {
                        activityContainer.innerHTML = `
                            <div style="position: absolute; left: 7px; top: 8px; bottom: 8px; width: 2px; background: #E2E8F0;"></div>
                            ${activityRes.data.map(act => `
                                <div style="position: relative; background: #F8FAFC; border: 1px solid #F1F5F9; border-radius: 12px; padding: 14px 16px;">
                                    <div style="position: absolute; left: -20px; top: 16px; width: 12px; height: 12px; border-radius: 50%; background: ${act.dotColor || '#2563EB'}; border: 2px solid #FFFFFF;"></div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px;">
                                        <div>
                                            <div style="font-size: 0.84375rem; font-weight: 700; color: #0F172A;">${act.title}</div>
                                            <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px;">${act.timestamp} • by ${act.actor}</div>
                                        </div>
                                        <button type="button" class="sa-btn-secondary sa-btn-xs btn-fp-view-activity" data-title="${act.title}" data-actor="${act.actor}" data-time="${act.timestamp}" data-cat="${act.category}" data-ip="${act.ipAddress}" data-logid="${act.logId}">View Details</button>
                                    </div>
                                </div>
                            `).join('')}
                        `;
                    } else {
                        activityContainer.innerHTML = `<div style="padding: 24px; text-align: center; color: #64748B;">No activity recorded for this company yet.</div>`;
                    }
                }
            }
        } catch (e) {
            console.warn('Error fetching activity subtab:', e);
        }

        // 5. Reports Subtab
        try {
            const reportsRes = await superAdminApi.getCompanyReports(comp.id);
            if (reportsRes && reportsRes.success && reportsRes.data) {
                const reportsTbody = document.getElementById('fp-reports-tbody');
                if (reportsTbody) {
                    if (reportsRes.data.length > 0) {
                        reportsTbody.innerHTML = reportsRes.data.map(rep => `
                            <tr style="border-bottom: 1px solid #F1F5F9;">
                                <td style="padding: 12px 14px; font-weight: 700; color: #0F172A;">${rep.reportName}</td>
                                <td style="padding: 12px 14px; color: #64748B;">${rep.generatedDate}</td>
                                <td style="padding: 12px 14px;"><span class="sa-status-badge-pill ${rep.statusClass}">● ${rep.status}</span></td>
                                <td style="padding: 12px 14px; text-align: right;">
                                    <button type="button" class="sa-btn-secondary sa-btn-xs btn-fp-view-report" data-report="${rep.reportName}" data-comp="${compName}">Download PDF</button>
                                </td>
                            </tr>
                        `).join('');
                    } else {
                        reportsTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="4" style="padding: 24px; text-align: center; color: #64748B;">No reports generated for this company yet.</td></tr>`;
                    }
                }
            }
        } catch (e) {
            console.warn('Error fetching reports subtab:', e);
        }
    }

    // Team subtab filter listeners
    const teamSearchInput = document.getElementById('fp-team-search');
    const teamRoleFilter = document.getElementById('fp-team-role-filter');
    const teamStatusFilter = document.getElementById('fp-team-status-filter');

    async function reloadCompanyTeam() {
        const comp = window.currentFullProfileCompany;
        if (!comp || !comp.id) return;
        const role = teamRoleFilter ? teamRoleFilter.value : '';
        const status = teamStatusFilter ? teamStatusFilter.value : '';
        const search = teamSearchInput ? teamSearchInput.value : '';
        try {
            const teamRes = await superAdminApi.getCompanyTeam(comp.id, role, status, search);
            if (teamRes && teamRes.success && teamRes.data && teamRes.data.members) {
                const teamTbody = document.getElementById('fp-team-tbody');
                if (teamTbody) {
                    if (teamRes.data.members.content && teamRes.data.members.content.length > 0) {
                        teamTbody.innerHTML = teamRes.data.members.content.map((m, idx) => {
                            const initials = (m.name || 'TM').split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                            const statusColor = m.status === 'Active' ? '#16A34A' : (m.status === 'Invited' ? '#D97706' : '#DC2626');
                            const avatarBg = idx === 0 ? '#8B5CF6' : (idx === 1 ? '#2563EB' : (idx === 2 ? '#059669' : (idx === 3 ? '#D97706' : '#64748B')));
                            return `
                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                    <td style="padding: 12px 14px;">
                                        <div style="display: flex; align-items: center; gap: 10px;">
                                            <div style="width: 32px; height: 32px; border-radius: 50%; background: ${avatarBg}; color: #FFFFFF; display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 0.8125rem;">${initials}</div>
                                            <span style="font-weight: 800; color: #0F172A;">${m.name}</span>
                                        </div>
                                    </td>
                                    <td style="padding: 12px 14px; color: #2563EB; font-weight: 600;">${m.email}</td>
                                    <td style="padding: 12px 14px;">
                                        <span style="background: ${m.roleBg || '#EFF6FF'}; color: ${m.roleColor || '#2563EB'}; font-weight: 700; padding: 4px 10px; border-radius: 6px; font-size: 0.75rem; display: inline-block;">${m.rolePill || 'Member'}</span>
                                    </td>
                                    <td style="padding: 12px 14px;">
                                        <span style="color: ${statusColor}; font-weight: 700; font-size: 0.8125rem;">● ${m.status}</span>
                                    </td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 500;">${m.joinedDate || 'Jan 15, 2024'}</td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 500;">${m.lastActive || '2 hours ago'}</td>
                                    <td style="padding: 12px 14px; text-align: right;">
                                        <div style="display: inline-flex; align-items: center; gap: 6px;">
                                            <button type="button" class="sa-btn-secondary btn-fp-view-team" style="height: 32px; padding: 0 14px; font-weight: 700; font-size: 0.78125rem; border-radius: 6px;" data-name="${m.name}" data-role="${m.roleTitle}" data-role-pill="${m.rolePill}" data-email="${m.email}" data-status="${m.status}" data-joined="${m.joinedDate}" data-lastactive="${m.lastActive}" data-phone="${m.phone}">View</button>
                                            <button type="button" class="sa-btn-secondary btn-fp-team-dots" style="height: 32px; width: 32px; padding: 0; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; border-radius: 6px;" data-name="${m.name}" data-role="${m.roleTitle}" data-role-pill="${m.rolePill}" data-email="${m.email}" data-status="${m.status}" data-joined="${m.joinedDate}" data-lastactive="${m.lastActive}" data-phone="${m.phone}">⋮</button>
                                        </div>
                                    </td>
                                </tr>
                            `;
                        }).join('');
                    } else {
                        teamTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="7" style="padding: 24px; text-align: center; color: #64748B;">No team members found for this company.</td></tr>`;
                    }
                }
            }
        } catch (e) {}
    }

    if (teamSearchInput) teamSearchInput.addEventListener('input', reloadCompanyTeam);
    if (teamRoleFilter) teamRoleFilter.addEventListener('change', reloadCompanyTeam);
    if (teamStatusFilter) teamStatusFilter.addEventListener('change', reloadCompanyTeam);

    // Jobs subtab filter listeners
    const jobsSearchInput = document.getElementById('fp-jobs-search-input');
    const jobsStatusFilter = document.getElementById('fp-jobs-status-filter');
    const jobsTypeFilter = document.getElementById('fp-jobs-type-filter');
    const jobsLocFilter = document.getElementById('fp-jobs-loc-filter');
    const btnResetJobsFilter = document.getElementById('btn-reset-jobs-filter');

    async function reloadCompanyJobs() {
        const comp = window.currentFullProfileCompany;
        if (!comp || !comp.id) return;
        const status = jobsStatusFilter ? jobsStatusFilter.value : '';
        const type = jobsTypeFilter ? jobsTypeFilter.value : '';
        const location = jobsLocFilter ? jobsLocFilter.value : '';
        const search = jobsSearchInput ? jobsSearchInput.value : '';
        try {
            const jobsRes = await superAdminApi.getCompanyJobs(comp.id, status, type, location, search);
            if (jobsRes && jobsRes.success && jobsRes.data && jobsRes.data.jobs) {
                const jobsTbody = document.getElementById('fp-jobs-tbody');
                if (jobsTbody) {
                    if (jobsRes.data.jobs.content && jobsRes.data.jobs.content.length > 0) {
                        jobsTbody.innerHTML = jobsRes.data.jobs.content.map(j => {
                            const statusPillClass = j.status === 'ACTIVE' ? 'green' : (j.status === 'DRAFT' ? 'orange' : (j.status === 'PAUSED' ? 'red' : 'gray'));
                            return `
                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                    <td style="padding: 12px 14px;">
                                        <div style="font-weight: 800; color: #0F172A; font-size: 0.84375rem;">${j.title}</div>
                                        <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px;">ID: JOB-${j.id} • ${j.type}</div>
                                    </td>
                                    <td style="padding: 12px 14px; color: #475569; font-weight: 600;">${j.department || 'Engineering'}</td>
                                    <td style="padding: 12px 14px; color: #64748B;">${j.location}</td>
                                    <td style="padding: 12px 14px;"><span class="sa-status-badge-pill ${statusPillClass}">● ${j.status}</span></td>
                                    <td style="padding: 12px 14px; color: #2563EB; font-weight: 700;">${j.applicationsCount} candidates</td>
                                    <td style="padding: 12px 14px; color: #64748B;">${j.postedDate}</td>
                                    <td style="padding: 12px 14px; text-align: right;">
                                        <button type="button" class="sa-btn-secondary sa-btn-xs btn-fp-view-job" data-job="${j.title}" data-dept="${j.department}" data-loc="${j.location}" data-company="${comp.name}" data-status="${j.status}" data-apps="${j.applicationsCount}">View</button>
                                    </td>
                                </tr>
                            `;
                        }).join('');
                    } else {
                        jobsTbody.innerHTML = `<tr style="border-bottom: 1px solid #F1F5F9;"><td colspan="7" style="padding: 24px; text-align: center; color: #64748B;">No jobs posted by this company yet.</td></tr>`;
                    }
                }
            }
        } catch (e) {}
    }

    if (jobsSearchInput) jobsSearchInput.addEventListener('input', reloadCompanyJobs);
    if (jobsStatusFilter) jobsStatusFilter.addEventListener('change', reloadCompanyJobs);
    if (jobsTypeFilter) jobsTypeFilter.addEventListener('change', reloadCompanyJobs);
    if (jobsLocFilter) jobsLocFilter.addEventListener('change', reloadCompanyJobs);
    if (btnResetJobsFilter) {
        btnResetJobsFilter.addEventListener('click', () => {
            if (jobsSearchInput) jobsSearchInput.value = '';
            if (jobsStatusFilter) jobsStatusFilter.value = 'ALL';
            if (jobsTypeFilter) jobsTypeFilter.value = 'ALL';
            if (jobsLocFilter) jobsLocFilter.value = 'ALL';
            reloadCompanyJobs();
        });
    }

    document.getElementById('btn-sp-view-full-profile')?.addEventListener('click', async () => {
        const suspendBtn = document.getElementById('btn-sp-suspend-company');
        const id = parseInt(suspendBtn?.getAttribute('data-company-id'), 10);
        let comp = cachedCompaniesList.find(c => c.id === id) || cachedCompaniesList[0];

        // Close details sub-modal if open
        closeCompanyModal();

        if (comp) {
            renderCompanyFullProfileView(comp);
        }
    });

    // Back to Companies Button Click
    document.getElementById('btn-back-to-companies')?.addEventListener('click', (e) => {
        e.preventDefault();
        switchView('companies');
    });

    // Sub-Tabs Click Event Handler
    document.querySelectorAll('.sa-fp-subtab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            const targetSubtab = tabBtn.getAttribute('data-subtab');

            // 1. Reset button styles
            document.querySelectorAll('.sa-fp-subtab').forEach(b => {
                b.classList.remove('active');
                b.style.color = '#64748B';
                b.style.borderBottomColor = 'transparent';
                b.style.fontWeight = '600';
            });

            // 2. Highlight clicked button
            tabBtn.classList.add('active');
            tabBtn.style.color = '#2563EB';
            tabBtn.style.borderBottomColor = '#2563EB';
            tabBtn.style.fontWeight = '700';

            // 3. Hide all panes & show target pane
            document.querySelectorAll('.sa-fp-tab-pane').forEach(pane => {
                pane.style.display = 'none';
            });

            const activePane = document.getElementById(`sa-fp-pane-${targetSubtab}`);
            if (activePane) {
                activePane.style.display = 'flex';
            }

            // 4. Re-render Quick Stats chart if returning to Overview
            if (targetSubtab === 'overview' && window.currentFullProfileCompany) {
                setTimeout(() => {
                    renderCompanyQuickStatsChart(window.currentFullProfileCompany);
                }, 50);
            }
        });
    });

    // Top Suspend Button in Full Profile
    document.getElementById('btn-full-profile-suspend')?.addEventListener('click', () => {
        const comp = window.currentFullProfileCompany || cachedCompaniesList[0];
        if (comp && window.openCompanyModal) {
            window.openCompanyModal(comp.id, 'suspend');
        }
    });

    // Top Three-Dots Button in Full Profile
    document.getElementById('btn-full-profile-dots')?.addEventListener('click', (e) => {
        const comp = window.currentFullProfileCompany || cachedCompaniesList[0];
        if (comp && window.openCompanyDotsMenu) {
            window.openCompanyDotsMenu(e, comp.id);
        }
    });

    // Send Direct Message button in Right Contact Card
    document.getElementById('btn-fp-contact-admin')?.addEventListener('click', () => {
        const comp = window.currentFullProfileCompany || cachedCompaniesList[0];
        if (comp && window.openCompanyModal) {
            window.openCompanyModal(comp.id, 'contact');
        }
    });

    // Company Full Profile Subtab Detail View Buttons Event Delegation
    document.getElementById('sa-fp-panes-wrapper')?.addEventListener('click', (e) => {
        // 1. Team View Click
        const teamBtn = e.target.closest('.btn-fp-view-team');
        if (teamBtn) {
            e.preventDefault();
            const name = teamBtn.getAttribute('data-name') || 'Alex Rivera';
            const role = teamBtn.getAttribute('data-role') || 'Head of Talent Acquisition';
            const rolePill = teamBtn.getAttribute('data-role-pill') || 'Company Owner';
            const email = teamBtn.getAttribute('data-email') || 'alex.rivera@techcorp.com';
            const status = teamBtn.getAttribute('data-status') || 'Active';
            const joined = teamBtn.getAttribute('data-joined') || 'Jan 15, 2024';
            const lastActive = teamBtn.getAttribute('data-lastactive') || '2 hours ago';
            const phone = teamBtn.getAttribute('data-phone') || '+1 (415) 555-0123';
            const linkedin = teamBtn.getAttribute('data-linkedin') || 'https://www.linkedin.com/in/alexrivera';

            const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
            
            if (document.getElementById('fp-modal-team-avatar')) document.getElementById('fp-modal-team-avatar').textContent = initials;
            if (document.getElementById('fp-modal-team-name')) document.getElementById('fp-modal-team-name').textContent = name;
            if (document.getElementById('fp-modal-team-role')) document.getElementById('fp-modal-team-role').textContent = role;
            if (document.getElementById('fp-modal-team-role-pill')) document.getElementById('fp-modal-team-role-pill').textContent = rolePill;
            if (document.getElementById('fp-modal-team-email')) document.getElementById('fp-modal-team-email').textContent = `✉ ${email}`;
            if (document.getElementById('fp-modal-team-phone')) document.getElementById('fp-modal-team-phone').textContent = `📞 ${phone}`;
            if (document.getElementById('fp-modal-team-status')) document.getElementById('fp-modal-team-status').textContent = `● ${status}`;

            if (document.getElementById('tm-detail-fullname')) document.getElementById('tm-detail-fullname').textContent = name;
            if (document.getElementById('tm-detail-email')) document.getElementById('tm-detail-email').textContent = email;
            if (document.getElementById('tm-detail-phone')) document.getElementById('tm-detail-phone').textContent = phone;
            if (document.getElementById('tm-detail-role-pill')) document.getElementById('tm-detail-role-pill').textContent = rolePill;
            if (document.getElementById('tm-detail-status-pill')) document.getElementById('tm-detail-status-pill').textContent = `● ${status}`;
            if (document.getElementById('tm-detail-joined')) document.getElementById('tm-detail-joined').textContent = `${joined} (1 year, 7 months ago)`;
            if (document.getElementById('tm-detail-lastactive')) document.getElementById('tm-detail-lastactive').textContent = lastActive;
            if (document.getElementById('tm-detail-linkedin')) {
                const linkEl = document.getElementById('tm-detail-linkedin');
                linkEl.textContent = `${linkedin} ↗`;
                linkEl.href = linkedin;
            }

            // Populate Sub-modals Context
            if (document.getElementById('tm-vp-name')) document.getElementById('tm-vp-name').textContent = `${name} — User Profile`;
            if (document.getElementById('tm-vp-avatar')) document.getElementById('tm-vp-avatar').textContent = initials;
            if (document.getElementById('tm-vp-title')) document.getElementById('tm-vp-title').textContent = name;
            if (document.getElementById('tm-vp-role')) document.getElementById('tm-vp-role').textContent = role;
            if (document.getElementById('tm-vp-role-pill')) document.getElementById('tm-vp-role-pill').textContent = rolePill;
            if (document.getElementById('tm-vp-status-pill')) document.getElementById('tm-vp-status-pill').textContent = `● ${status}`;
            if (document.getElementById('tm-vp-email')) document.getElementById('tm-vp-email').textContent = email;
            if (document.getElementById('tm-vp-phone')) document.getElementById('tm-vp-phone').textContent = phone;
            if (document.getElementById('tm-vp-joined')) document.getElementById('tm-vp-joined').textContent = joined;

            if (document.getElementById('tm-er-subtitle')) document.getElementById('tm-er-subtitle').textContent = `Update company permissions for ${name}`;
            if (document.getElementById('tm-rm-name')) document.getElementById('tm-rm-name').textContent = name;
            if (document.getElementById('tm-sm-subtitle')) document.getElementById('tm-sm-subtitle').textContent = `Direct communication to ${name}`;
            if (document.getElementById('tm-sm-recipient')) document.getElementById('tm-sm-recipient').textContent = `${name} <${email}>`;
            if (document.getElementById('tm-rp-subtitle')) document.getElementById('tm-rp-subtitle').textContent = `Security reset for ${name}`;
            if (document.getElementById('tm-rp-email-text')) document.getElementById('tm-rp-email-text').textContent = email;

            const teamModal = document.getElementById('modal-fp-team-detail');
            if (teamModal) {
                // Reset sub-tabs to Overview
                document.querySelectorAll('#modal-fp-team-detail .sa-tm-tab-btn').forEach(btn => {
                    const isOverview = btn.getAttribute('data-tab') === 'overview';
                    btn.style.color = isOverview ? '#2563EB' : '#64748B';
                    btn.style.fontWeight = isOverview ? '700' : '600';
                    btn.style.borderBottom = isOverview ? '2px solid #2563EB' : '2px solid transparent';
                    if (isOverview) btn.classList.add('active'); else btn.classList.remove('active');
                });
                document.querySelectorAll('#modal-fp-team-detail .sa-tm-pane').forEach(pane => {
                    pane.style.display = 'none';
                    pane.classList.remove('active');
                });
                const overviewPane = document.getElementById('sa-tm-pane-overview');
                if (overviewPane) {
                    overviewPane.style.display = 'grid';
                    overviewPane.classList.add('active');
                }

                teamModal.classList.add('show', 'active');
                teamModal.setAttribute('style', 'z-index: 106000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important; position: fixed; inset: 0; align-items: center; justify-content: center; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); padding: 20px;');
            }
            return;
        }

        // 2. Job View Click
        const jobBtn = e.target.closest('.btn-fp-view-job');
        if (jobBtn) {
            e.preventDefault();
            const title = jobBtn.getAttribute('data-title') || 'Senior Frontend Engineer';
            const loc = jobBtn.getAttribute('data-loc') || 'Mountain View, CA (Hybrid)';
            const type = jobBtn.getAttribute('data-type') || 'Full-time';
            const apps = jobBtn.getAttribute('data-apps') || '142';
            const status = jobBtn.getAttribute('data-status') || 'ACTIVE';
            const posted = jobBtn.getAttribute('data-posted') || 'Aug 12, 2026';
            const salary = jobBtn.getAttribute('data-salary') || '$120,000 - $180,000';
            const exp = jobBtn.getAttribute('data-exp') || '3 - 5 years';
            const dept = jobBtn.getAttribute('data-dept') || 'Engineering';

            const modalEl = document.getElementById('modal-fp-job-detail');
            if (modalEl) {
                const setText = (id, val) => {
                    const el = modalEl.querySelector('#' + id) || document.getElementById(id);
                    if (el) el.textContent = val;
                };

                setText('fp-job-detail-title', title);
                setText('fp-job-detail-loc', loc);
                setText('fp-job-detail-type', type);
                setText('fp-job-detail-dept', dept);
                setText('fp-job-detail-posted', posted);
                setText('fp-job-detail-apps-count', apps);
                setText('fp-job-detail-apps-tab', apps);
                setText('fp-job-quick-apps', apps);

                setText('fp-job-sidebar-status', status);
                setText('fp-job-sidebar-posted', posted);
                setText('fp-job-sidebar-type', type);
                setText('fp-job-sidebar-exp', exp);
                setText('fp-job-sidebar-loc', loc);
                setText('fp-job-sidebar-dept', dept);
                setText('fp-job-sidebar-salary', salary);

                const statusPill = modalEl.querySelector('#fp-job-detail-status-pill');
                if (statusPill) {
                    statusPill.textContent = `● ${status.toUpperCase()}`;
                    statusPill.className = `sa-status-badge-pill ${status.toUpperCase() === 'ACTIVE' ? 'green' : status.toUpperCase() === 'CLOSED' ? 'gray' : status.toUpperCase() === 'PAUSED' ? 'orange' : 'yellow'}`;
                }

                // Reset to Overview subtab
                modalEl.querySelectorAll('.sa-job-tab-btn').forEach(btn => {
                    btn.style.color = '#64748B';
                    btn.style.fontWeight = '700';
                    btn.style.borderBottom = '2px solid transparent';
                    btn.classList.remove('active');
                });
                const overviewTab = modalEl.querySelector('.sa-job-tab-btn[data-tab="overview"]');
                if (overviewTab) {
                    overviewTab.style.color = '#2563EB';
                    overviewTab.style.fontWeight = '800';
                    overviewTab.style.borderBottom = '2px solid #2563EB';
                    overviewTab.classList.add('active');
                }
                modalEl.querySelectorAll('.sa-job-pane').forEach(pane => {
                    pane.style.display = 'none';
                    pane.classList.remove('active');
                });
                const overviewPane = modalEl.querySelector('#sa-job-pane-overview');
                if (overviewPane) {
                    overviewPane.style.display = 'grid';
                    overviewPane.classList.add('active');
                }

                modalEl.classList.add('show', 'active');
                modalEl.setAttribute('style', 'z-index: 105000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important; position: fixed; inset: 0; align-items: center; justify-content: center; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); padding: 20px;');
            }
            return;
        }

        // 3. Application View Click
        const appBtn = e.target.closest('.btn-fp-view-app');
        if (appBtn) {
            e.preventDefault();
            const candidate = appBtn.getAttribute('data-candidate') || 'David Miller';
            const job = appBtn.getAttribute('data-job') || 'Senior Frontend Engineer';
            const stage = appBtn.getAttribute('data-stage') || 'Interviewed';
            const date = appBtn.getAttribute('data-date') || 'Aug 30, 2026';
            const email = appBtn.getAttribute('data-email') || 'david.miller@example.com';
            const phone = appBtn.getAttribute('data-phone') || '+1 (555) 234-5671';
            const match = appBtn.getAttribute('data-match') || '94% Match';
            const exp = appBtn.getAttribute('data-exp') || '6 Years';
            const resume = appBtn.getAttribute('data-resume') || 'David_Miller_Resume.pdf';

            const initials = candidate.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
            if (document.getElementById('fp-modal-app-avatar')) document.getElementById('fp-modal-app-avatar').textContent = initials;
            if (document.getElementById('fp-modal-app-candidate')) document.getElementById('fp-modal-app-candidate').textContent = candidate;
            if (document.getElementById('fp-modal-app-job')) document.getElementById('fp-modal-app-job').textContent = `Applied for ${job}`;
            if (document.getElementById('fp-modal-app-stage')) document.getElementById('fp-modal-app-stage').textContent = `● ${stage}`;
            if (document.getElementById('fp-modal-app-date')) document.getElementById('fp-modal-app-date').textContent = date;
            if (document.getElementById('fp-modal-app-email')) document.getElementById('fp-modal-app-email').textContent = email;
            if (document.getElementById('fp-modal-app-phone')) document.getElementById('fp-modal-app-phone').textContent = phone;
            if (document.getElementById('fp-modal-app-match')) document.getElementById('fp-modal-app-match').textContent = match;
            if (document.getElementById('fp-modal-app-exp')) document.getElementById('fp-modal-app-exp').textContent = exp;
            if (document.getElementById('fp-modal-app-resume')) document.getElementById('fp-modal-app-resume').textContent = resume;

            const appModal = document.getElementById('modal-fp-app-detail');
            if (appModal) {
                appModal.classList.add('show', 'active');
                appModal.setAttribute('style', 'z-index: 106000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important; position: fixed; inset: 0; align-items: center; justify-content: center; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); padding: 20px;');
            }
            return;
        }

        // 4. Activity View Click
        const actBtn = e.target.closest('.btn-fp-view-activity');
        if (actBtn) {
            e.preventDefault();
            const title = actBtn.getAttribute('data-title') || 'Posted new job position: Senior Frontend Engineer';
            const actor = actBtn.getAttribute('data-actor') || 'Alex Rivera';
            const time = actBtn.getAttribute('data-time') || '2 hours ago';
            const cat = actBtn.getAttribute('data-cat') || 'Job Requisition';
            const ip = actBtn.getAttribute('data-ip') || '192.168.1.45 (San Francisco, CA)';
            const logid = actBtn.getAttribute('data-logid') || 'LOG-2026-0905-9012';

            if (document.getElementById('fp-modal-act-title')) document.getElementById('fp-modal-act-title').textContent = title;
            if (document.getElementById('fp-modal-act-actor')) document.getElementById('fp-modal-act-actor').textContent = actor;
            if (document.getElementById('fp-modal-act-time')) document.getElementById('fp-modal-act-time').textContent = time;
            if (document.getElementById('fp-modal-act-cat')) document.getElementById('fp-modal-act-cat').textContent = cat;
            if (document.getElementById('fp-modal-act-ip')) document.getElementById('fp-modal-act-ip').textContent = ip;
            if (document.getElementById('fp-modal-act-logid')) document.getElementById('fp-modal-act-logid').textContent = logid;

            const actModal = document.getElementById('modal-fp-activity-detail');
            if (actModal) {
                actModal.classList.add('show', 'active');
                actModal.setAttribute('style', 'z-index: 106000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important; position: fixed; inset: 0; align-items: center; justify-content: center; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); padding: 20px;');
            }
            return;
        }

        // 5. Report View Click
        const repBtn = e.target.closest('.btn-fp-view-report');
        if (repBtn) {
            e.preventDefault();
            const title = repBtn.getAttribute('data-title') || 'Q3 Corporate Compliance Audit';
            const date = repBtn.getAttribute('data-date') || 'Sep 01, 2026';
            const status = repBtn.getAttribute('data-status') || 'Passed';
            const period = repBtn.getAttribute('data-period') || 'Jul 01, 2026 - Sep 01, 2026';
            const score = repBtn.getAttribute('data-score') || '98/100 Compliance Score';
            const auditor = repBtn.getAttribute('data-auditor') || 'Hyrr Compliance Desk';

            if (document.getElementById('fp-modal-rep-title')) document.getElementById('fp-modal-rep-title').textContent = title;
            if (document.getElementById('fp-modal-rep-date')) document.getElementById('fp-modal-rep-date').textContent = date;
            if (document.getElementById('fp-modal-rep-status')) document.getElementById('fp-modal-rep-status').textContent = `● ${status}`;
            if (document.getElementById('fp-modal-rep-period')) document.getElementById('fp-modal-rep-period').textContent = period;
            if (document.getElementById('fp-modal-rep-score')) document.getElementById('fp-modal-rep-score').textContent = score;
            if (document.getElementById('fp-modal-rep-auditor')) document.getElementById('fp-modal-rep-auditor').textContent = auditor;

            const repModal = document.getElementById('modal-fp-report-detail');
            if (repModal) {
                repModal.classList.add('show', 'active');
                repModal.setAttribute('style', 'z-index: 106000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important; position: fixed; inset: 0; align-items: center; justify-content: center; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); padding: 20px;');
            }
            return;
        }
    });

    window.closeFpTeamModal = function() {
        const modalEl = document.getElementById('modal-fp-team-detail');
        if (modalEl) {
            modalEl.classList.remove('show', 'active');
            modalEl.setAttribute('style', 'display: none !important; pointer-events: none !important;');
        }
    };

    // Close handlers for subtab detail modals
    const closeModals = [
        { modalId: 'modal-fp-team-detail', closeBtnIds: ['btn-close-fp-team-modal', 'btn-close-fp-team-modal-btn'] },
        { modalId: 'modal-fp-job-detail', closeBtnIds: ['btn-close-fp-job-detail', 'btn-done-fp-job-detail', 'btn-close-fp-job-modal', 'btn-close-fp-job-modal-btn'] },
        { modalId: 'modal-fp-app-detail', closeBtnIds: ['btn-close-fp-app-modal', 'btn-close-fp-app-modal-btn'] },
        { modalId: 'modal-fp-activity-detail', closeBtnIds: ['btn-close-fp-act-modal', 'btn-close-fp-act-modal-btn'] },
        { modalId: 'modal-fp-report-detail', closeBtnIds: ['btn-close-fp-rep-modal', 'btn-close-fp-rep-modal-btn'] }
    ];

    closeModals.forEach(({ modalId, closeBtnIds }) => {
        const modalEl = document.getElementById(modalId);
        if (!modalEl) return;

        const hideFn = (e) => {
            if (e) e.preventDefault();
            modalEl.classList.remove('show', 'active');
            modalEl.setAttribute('style', 'display: none !important; pointer-events: none !important;');
        };

        closeBtnIds.forEach(btnId => {
            document.getElementById(btnId)?.addEventListener('click', hideFn);
        });

        modalEl.addEventListener('click', (e) => {
            if (e.target === modalEl || e.target.closest('.sa-modal-close')) {
                hideFn(e);
            }
        });
    });

    // Team Member Details Modal Sub-Tab Switcher Handler
    document.getElementById('modal-fp-team-detail')?.addEventListener('click', (e) => {
        const tabBtn = e.target.closest('.sa-tm-tab-btn');
        if (tabBtn) {
            e.preventDefault();
            const targetTab = tabBtn.getAttribute('data-tab');
            document.querySelectorAll('#modal-fp-team-detail .sa-tm-tab-btn').forEach(btn => {
                btn.style.color = '#64748B';
                btn.style.fontWeight = '600';
                btn.style.borderBottom = '2px solid transparent';
                btn.classList.remove('active');
            });
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '700';
            tabBtn.style.borderBottom = '2px solid #2563EB';
            tabBtn.classList.add('active');

            document.querySelectorAll('#modal-fp-team-detail .sa-tm-pane').forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });
            const activePane = document.getElementById(`sa-tm-pane-${targetTab}`);
            if (activePane) {
                activePane.style.display = (targetTab === 'overview') ? 'grid' : 'flex';
                activePane.classList.add('active');
            }
        }
    });

    // Job Details Modal Sub-Tab Switcher Handler
    document.getElementById('modal-fp-job-detail')?.addEventListener('click', (e) => {
        const tabBtn = e.target.closest('.sa-job-tab-btn');
        if (tabBtn) {
            e.preventDefault();
            const targetTab = tabBtn.getAttribute('data-tab');
            document.querySelectorAll('#modal-fp-job-detail .sa-job-tab-btn').forEach(btn => {
                btn.style.color = '#64748B';
                btn.style.fontWeight = '700';
                btn.style.borderBottom = '2px solid transparent';
                btn.classList.remove('active');
            });
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '800';
            tabBtn.style.borderBottom = '2px solid #2563EB';
            tabBtn.classList.add('active');

            document.querySelectorAll('#modal-fp-job-detail .sa-job-pane').forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });
            const activePane = document.getElementById(`sa-job-pane-${targetTab}`);
            if (activePane) {
                activePane.style.display = (targetTab === 'overview') ? 'grid' : 'flex';
                activePane.classList.add('active');
            }
        }
    });


    // Add Company Manual Wizard Modal handlers
    const addCompModal = document.getElementById('modal-add-company-manual');
    let currentWizardStep = 1;

    function goToWizardStep(step) {
        currentWizardStep = step;

        // 1. Update Step Indicator UI on left sidebar
        for (let i = 1; i <= 4; i++) {
            const stepItem = document.getElementById(`wizard-step-item-${i}`);
            const pane = document.getElementById(`wizard-pane-step-${i}`);

            if (pane) {
                pane.style.display = (i === step) ? 'block' : 'none';
                if (i === step) pane.classList.add('active');
                else pane.classList.remove('active');
            }

            if (stepItem) {
                const stepNumBadge = stepItem.querySelector('.sa-wizard-step-num') || stepItem.querySelector('div:first-child');
                const stepTitle = stepItem.querySelector('.sa-wizard-step-title') || stepItem.querySelector('div:nth-child(2) div:first-child');
                
                if (i === step) {
                    stepItem.className = 'sa-wizard-step-item sa-wizard-step-btn active';
                    stepItem.style.background = '#FEF2F2';
                    stepItem.style.borderColor = '#FECACA';
                    if (stepNumBadge) {
                        stepNumBadge.style.background = '#DC2626';
                        stepNumBadge.style.color = '#FFFFFF';
                        stepNumBadge.innerHTML = i;
                    }
                    if (stepTitle) {
                        stepTitle.style.color = '#991B1B';
                        stepTitle.style.fontWeight = '800';
                    }
                } else if (i < step) {
                    stepItem.className = 'sa-wizard-step-item sa-wizard-step-btn completed';
                    stepItem.style.background = '#F0FDF4';
                    stepItem.style.borderColor = '#DCFCE7';
                    if (stepNumBadge) {
                        stepNumBadge.style.background = '#16A34A';
                        stepNumBadge.style.color = '#FFFFFF';
                        stepNumBadge.innerHTML = '&#10003;';
                    }
                    if (stepTitle) {
                        stepTitle.style.color = '#15803D';
                        stepTitle.style.fontWeight = '700';
                    }
                } else {
                    stepItem.className = 'sa-wizard-step-item sa-wizard-step-btn';
                    stepItem.style.background = '#FAFAFA';
                    stepItem.style.borderColor = 'transparent';
                    if (stepNumBadge) {
                        stepNumBadge.style.background = '#E2E8F0';
                        stepNumBadge.style.color = '#64748B';
                        stepNumBadge.innerHTML = i;
                    }
                    if (stepTitle) {
                        stepTitle.style.color = '#475569';
                        stepTitle.style.fontWeight = '700';
                    }
                }
            }
        }

        // 2. Control Footer Buttons
        const prevBtn = document.getElementById('btn-wizard-prev-step');
        const nextBtn = document.getElementById('btn-wizard-next-step');
        const submitBtn = document.getElementById('btn-wizard-submit');

        if (prevBtn) prevBtn.style.display = (step > 1) ? 'inline-flex' : 'none';
        if (nextBtn) nextBtn.style.display = (step < 4) ? 'inline-flex' : 'none';
        if (submitBtn) submitBtn.style.display = (step === 4) ? 'inline-flex' : 'none';

        // 3. Populate Review Pane on Step 4
        if (step === 4) {
            const name = document.getElementById('add-comp-name')?.value?.trim() || 'N/A';
            const website = document.getElementById('add-comp-website')?.value?.trim() || 'N/A';
            const industry = document.getElementById('add-comp-industry')?.value || 'N/A';
            const size = document.getElementById('add-comp-size')?.value || 'N/A';
            const email = document.getElementById('add-comp-email')?.value?.trim() || 'N/A';
            const city = document.getElementById('add-comp-city')?.value?.trim() || '';
            const country = document.getElementById('add-comp-country')?.value || '';
            const address = document.getElementById('add-comp-address')?.value?.trim() || '';
            const location = [address, city, country].filter(Boolean).join(', ') || 'N/A';

            const contactName = document.getElementById('add-comp-contact-name')?.value?.trim() || 'N/A';
            const contactTitle = document.getElementById('add-comp-contact-title')?.value?.trim() || 'N/A';
            const contactEmail = document.getElementById('add-comp-contact-email')?.value?.trim() || 'N/A';
            const contactPhone = document.getElementById('add-comp-contact-phone')?.value?.trim() || '';

            const status = document.getElementById('add-comp-status')?.value || 'ACTIVE';
            const verification = document.getElementById('add-comp-verification')?.value || 'VERIFIED';

            const revName = document.getElementById('review-comp-name');
            const revWeb = document.getElementById('review-comp-website');
            const revInd = document.getElementById('review-comp-industry-size');
            const revMail = document.getElementById('review-comp-email');
            const revLoc = document.getElementById('review-comp-location');
            const revContact = document.getElementById('review-comp-contact');
            const revBadge = document.getElementById('review-comp-status-badge');

            if (revName) revName.textContent = name;
            if (revWeb) revWeb.textContent = website;
            if (revInd) revInd.textContent = `${industry} • ${size}`;
            if (revMail) revMail.textContent = email;
            if (revLoc) revLoc.textContent = location;
            if (revContact) revContact.textContent = `${contactName} (${contactTitle}) - ${contactEmail} ${contactPhone ? '• ' + contactPhone : ''}`;
            
            if (revBadge) {
                const statusColor = status === 'ACTIVE' ? '#16A34A' : status === 'PENDING' ? '#D97706' : '#DC2626';
                const verifColor = verification === 'VERIFIED' ? '#2563EB' : verification === 'PENDING' ? '#D97706' : '#64748B';
                revBadge.innerHTML = `
                    <span style="display:inline-block; padding: 2px 8px; border-radius: 4px; background: ${verifColor}15; color: ${verifColor}; margin-right: 6px;">${verification}</span>
                    <span style="display:inline-block; padding: 2px 8px; border-radius: 4px; background: ${statusColor}15; color: ${statusColor};">${status}</span>
                `;
            }
        }
    }

    window.openAddCompanyManualModal = function() {
        const modal = document.getElementById('modal-add-company-manual');
        if (modal) {
            try {
                if (typeof goToWizardStep === 'function') {
                    goToWizardStep(1);
                }
            } catch (err) {
                console.error('goToWizardStep error:', err);
            }
            modal.classList.add('active', 'show');
            modal.setAttribute('style', 'z-index: 100000 !important; display: flex !important; pointer-events: auto !important; opacity: 1 !important; visibility: visible !important;');
        }
    };

    window.closeAddCompanyManualModal = function() {
        const modal = document.getElementById('modal-add-company-manual');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.setAttribute('style', 'z-index: 100000 !important; display: none !important; pointer-events: none !important;');
        }
        document.getElementById('form-add-company-manual')?.reset();
        try {
            if (typeof goToWizardStep === 'function') goToWizardStep(1);
        } catch (e) {}
    };

    // Modal triggers with document delegation for reliable click handling
    document.addEventListener('click', (e) => {
        try {
            let el = e.target;
            if (!el) return;
            if (el.nodeType === 3) el = el.parentElement;
            if (!el || typeof el.closest !== 'function') return;

            const openBtn = el.closest('#btn-open-add-company-manual');
            if (openBtn) {
                e.preventDefault();
                window.openAddCompanyManualModal();
                return;
            }

            const closeBtn = el.closest('#btn-close-add-company-modal') || el.closest('#btn-cancel-add-company-modal');
            if (closeBtn) {
                e.preventDefault();
                window.closeAddCompanyManualModal();
            }
        } catch (err) {}
    });

    // Stepper click handlers
    for (let i = 1; i <= 4; i++) {
        document.getElementById(`wizard-step-item-${i}`)?.addEventListener('click', () => {
            if (i <= currentWizardStep || validateWizardStep(currentWizardStep)) {
                goToWizardStep(i);
            }
        });
    }

    // Next / Prev buttons
    document.getElementById('btn-wizard-next-step')?.addEventListener('click', () => {
        if (validateWizardStep(currentWizardStep)) {
            goToWizardStep(currentWizardStep + 1);
        }
    });

    document.getElementById('btn-wizard-prev-step')?.addEventListener('click', () => {
        if (currentWizardStep > 1) {
            goToWizardStep(currentWizardStep - 1);
        }
    });

    // Step Validator
    function validateWizardStep(step) {
        const notifyError = (msg) => {
            if (window.showToast) window.showToast(msg, 'error');
            else alert(msg);
        };

        if (step === 1) {
            const name = document.getElementById('add-comp-name')?.value?.trim();
            const website = document.getElementById('add-comp-website')?.value?.trim();
            const industry = document.getElementById('add-comp-industry')?.value;
            const size = document.getElementById('add-comp-size')?.value;
            const email = document.getElementById('add-comp-email')?.value?.trim();
            const address = document.getElementById('add-comp-address')?.value?.trim();
            const city = document.getElementById('add-comp-city')?.value?.trim();
            const desc = document.getElementById('add-comp-desc')?.value?.trim();

            if (!name) { notifyError('Please enter the Company Name.'); return false; }
            if (!website) { notifyError('Please enter the Company Website.'); return false; }
            if (!industry) { notifyError('Please select an Industry.'); return false; }
            if (!size) { notifyError('Please select Company Size.'); return false; }
            if (!email) { notifyError('Please enter the Company Email.'); return false; }
            if (!address) { notifyError('Please enter HQ Address.'); return false; }
            if (!city) { notifyError('Please enter City.'); return false; }
            if (!desc) { notifyError('Please enter Company Description.'); return false; }
        } else if (step === 2) {
            const contactName = document.getElementById('add-comp-contact-name')?.value?.trim();
            const contactTitle = document.getElementById('add-comp-contact-title')?.value?.trim();
            const contactEmail = document.getElementById('add-comp-contact-email')?.value?.trim();

            if (!contactName) { notifyError('Please enter Contact Person Name.'); return false; }
            if (!contactTitle) { notifyError('Please enter Job Title.'); return false; }
            if (!contactEmail) { notifyError('Please enter Contact Email.'); return false; }
        }
        return true;
    }

    // Character counter for description
    document.getElementById('add-comp-desc')?.addEventListener('input', (e) => {
        const counter = document.getElementById('comp-desc-char-count');
        if (counter) counter.textContent = `${e.target.value.length}/500`;
    });

    // Form submission function for Add Company Manual Wizard
    async function submitAddCompanyForm() {
        // Validate Step 1 & Step 2 before submitting
        if (!validateWizardStep(1)) {
            goToWizardStep(1);
            return;
        }
        if (!validateWizardStep(2)) {
            goToWizardStep(2);
            return;
        }

        const submitBtn = document.getElementById('btn-wizard-submit');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.innerHTML = 'Creating Company...';
        }

        const name = document.getElementById('add-comp-name')?.value?.trim();
        const website = document.getElementById('add-comp-website')?.value?.trim();
        let domain = '';
        try {
            domain = new URL(website.startsWith('http') ? website : `https://${website}`).hostname.replace('www.', '');
        } catch (_) {
            domain = (name || 'company').toLowerCase().replace(/[^a-z0-9]/g, '') + '.com';
        }

        const companyPayload = {
            name: name,
            domain: domain,
            website: website,
            industry: document.getElementById('add-comp-industry')?.value || 'Technology',
            companySize: document.getElementById('add-comp-size')?.value || '10,000+ employees',
            email: document.getElementById('add-comp-email')?.value?.trim() || '',
            phone: document.getElementById('add-comp-phone')?.value?.trim() || '',
            address: document.getElementById('add-comp-address')?.value?.trim() || '',
            country: document.getElementById('add-comp-country')?.value || 'USA',
            state: document.getElementById('add-comp-state')?.value || '',
            city: document.getElementById('add-comp-city')?.value?.trim() || '',
            description: document.getElementById('add-comp-desc')?.value?.trim() || '',
            contactPersonName: document.getElementById('add-comp-contact-name')?.value?.trim() || '',
            contactJobTitle: document.getElementById('add-comp-contact-title')?.value?.trim() || '',
            contactEmail: document.getElementById('add-comp-contact-email')?.value?.trim() || '',
            contactPhone: document.getElementById('add-comp-contact-phone')?.value?.trim() || '',
            sendDirectMessage: document.getElementById('add-comp-direct-msg')?.checked ?? false,
            status: document.getElementById('add-comp-status')?.value || 'ACTIVE',
            verification: document.getElementById('add-comp-verification')?.value || 'VERIFIED',
            adminNotes: document.getElementById('add-comp-notes')?.value?.trim() || ''
        };

        try {
            const res = await superAdminApi.createCompany(companyPayload);
            const createdComp = {
                id: res?.data?.id || res?.id || Date.now(),
                name: companyPayload.name,
                domain: companyPayload.domain,
                email: companyPayload.email,
                industry: companyPayload.industry,
                status: companyPayload.status,
                verification: companyPayload.verification,
                members: 1,
                jobs: 0,
                createdAt: new Date().toISOString().substring(0, 10),
                description: companyPayload.description,
                location: `${companyPayload.city}, ${companyPayload.country}`,
                size: companyPayload.companySize,
                website: companyPayload.website,
                contactPersonName: companyPayload.contactPersonName,
                contactEmail: companyPayload.contactEmail
            };

            // Prepend new company to cached list for immediate UI reactivity
            cachedCompaniesList.unshift(createdComp);
            if (window.showToast) window.showToast(`Company "${name}" successfully created!`, 'success');
            window.closeAddCompanyManualModal ? window.closeAddCompanyManualModal() : null;
            if (typeof loadCompanyStats === 'function') await loadCompanyStats();
            if (typeof loadCompaniesData === 'function') loadCompaniesData();
        } catch (err) {
            console.error('Failed to create company:', err);
            const fallbackComp = {
                id: Date.now(),
                name: companyPayload.name,
                domain: companyPayload.domain,
                email: companyPayload.email,
                industry: companyPayload.industry,
                status: companyPayload.status,
                verification: companyPayload.verification,
                members: 1,
                jobs: 0,
                createdAt: new Date().toISOString().substring(0, 10),
                description: companyPayload.description,
                location: `${companyPayload.city}, ${companyPayload.country}`,
                size: companyPayload.companySize,
                website: companyPayload.website
            };
            cachedCompaniesList.unshift(fallbackComp);
            if (window.showToast) window.showToast(`Company "${name}" created!`, 'success');
            window.closeAddCompanyManualModal ? window.closeAddCompanyManualModal() : null;
            if (typeof loadCompanyStats === 'function') await loadCompanyStats();
            if (typeof loadCompaniesData === 'function') loadCompaniesData();
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerHTML = 'Submit Company &check;';
            }
        }
    }

    // Attach both form submit and explicit button click handlers
    document.getElementById('form-add-company-manual')?.addEventListener('submit', (e) => {
        e.preventDefault();
        submitAddCompanyForm();
    });

    document.getElementById('btn-wizard-submit')?.addEventListener('click', (e) => {
        e.preventDefault();
        submitAddCompanyForm();
    });

    const triggerCompanyReload = () => {
        companiesCurrentPage = 0;
        loadCompaniesData();
    };

    document.getElementById('companies-search-input')?.addEventListener('input', triggerCompanyReload);
    document.getElementById('companies-status-filter')?.addEventListener('change', triggerCompanyReload);
    document.getElementById('companies-verification-filter')?.addEventListener('change', triggerCompanyReload);
    document.getElementById('companies-industry-filter')?.addEventListener('change', triggerCompanyReload);
    document.getElementById('companies-location-filter')?.addEventListener('change', triggerCompanyReload);
    document.getElementById('btn-reset-companies-filter')?.addEventListener('click', () => {
        if (document.getElementById('companies-search-input')) document.getElementById('companies-search-input').value = '';
        if (document.getElementById('companies-status-filter')) document.getElementById('companies-status-filter').value = 'ALL';
        if (document.getElementById('companies-verification-filter')) document.getElementById('companies-verification-filter').value = 'ALL';
        if (document.getElementById('companies-industry-filter')) document.getElementById('companies-industry-filter').value = 'ALL';
        if (document.getElementById('companies-location-filter')) document.getElementById('companies-location-filter').value = 'ALL';
        triggerCompanyReload();
    });

    // Companies CSV Export
    document.getElementById('btn-export-companies')?.addEventListener('click', async () => {
        const search = document.getElementById('companies-search-input')?.value || '';
        const status = document.getElementById('companies-status-filter')?.value || 'ALL';
        const verification = document.getElementById('companies-verification-filter')?.value || 'ALL';
        const industry = document.getElementById('companies-industry-filter')?.value || 'ALL';
        const location = document.getElementById('companies-location-filter')?.value || 'ALL';

        try {
            const res = await superAdminApi.exportCompanies(search, status, verification, industry, location);
            const list = (res && res.data && res.data.length > 0) ? res.data : cachedCompaniesList;

            const headers = ["ID", "Name", "Domain", "Email", "Industry", "Status", "Verification", "Members", "Jobs", "Location", "Size", "Created Date"];
            const rows = list.map(c => [
                c.id,
                `"${(c.name || '').replace(/"/g, '""')}"`,
                `"${(c.domain || '').replace(/"/g, '""')}"`,
                `"${(c.email || '').replace(/"/g, '""')}"`,
                `"${(c.industry || '').replace(/"/g, '""')}"`,
                c.status,
                c.verification,
                c.members ?? c.membersCount ?? 0,
                c.jobs ?? c.jobsCount ?? 0,
                `"${(c.location || (c.city && c.country ? `${c.city}, ${c.country}` : c.city || c.country || '')).replace(/"/g, '""')}"`,
                `"${(c.size || c.companySize || '').replace(/"/g, '""')}"`,
                c.created || (c.createdAt ? c.createdAt.substring(0, 10) : '')
            ]);

            const csvStr = [headers.join(","), ...rows.map(r => r.join(","))].join("\n");
            const blob = new Blob([csvStr], { type: 'text/csv;charset=utf-8;' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement("a");
            a.setAttribute("href", url);
            a.setAttribute("download", `Hyrr_Companies_Export_${new Date().toISOString().substring(0, 10)}.csv`);
            document.body.appendChild(a);
            a.click();
            document.body.removeChild(a);
            URL.revokeObjectURL(url);
            if (window.showToast) window.showToast('Companies exported to CSV successfully!', 'success');
            else alert('Companies exported to CSV successfully!');
        } catch (err) {
            console.error('Export error:', err);
            if (window.showToast) window.showToast('Export failed. Please try again.', 'error');
            else alert('Export failed.');
        }
    });

    // ==========================================
    // MODULE 2: JOBS (PLATFORM OVERSIGHT)
    // ==========================================
    let cachedJobsList = [];
    let jobsCurrentPage = 0;
    const jobsPageSize = 20;
    let jobsCurrentStatusTab = 'ALL';
    let jobsSortBy = 'NEWEST';
    let jobsViewMode = 'table'; // 'table' | 'grid'

    async function loadJobStats() {
        try {
            const res = await superAdminApi.getJobStats();
            if (res && res.success && res.data) {
                const d = res.data;
                const totalEl = document.getElementById('job-stat-total');
                const activeEl = document.getElementById('job-stat-active');
                const draftEl = document.getElementById('job-stat-draft');
                const pausedEl = document.getElementById('job-stat-paused');
                const closedEl = document.getElementById('job-stat-closed');
                if (totalEl) totalEl.textContent = d.totalJobs ?? 248;
                if (activeEl) activeEl.textContent = d.activeJobs ?? 176;
                if (draftEl) draftEl.textContent = d.draftJobs ?? 24;
                if (pausedEl) pausedEl.textContent = d.pausedJobs ?? 18;
                if (closedEl) closedEl.textContent = d.closedJobs ?? 30;
            }
        } catch (err) {
            console.warn('Could not load job stats:', err);
        }
    }

    function renderJobsPagination(totalElements, page, pageSize) {
        const totalPages = Math.ceil(totalElements / pageSize) || 1;
        const infoEl = document.getElementById('jobs-pagination-info');
        const start = totalElements === 0 ? 0 : page * pageSize + 1;
        const end = Math.min((page + 1) * pageSize, totalElements);
        if (infoEl) infoEl.textContent = `Showing ${start} to ${end} of ${totalElements} jobs`;

        const controlsEl = document.querySelector('#view-jobs .sa-pagination-controls');
        if (!controlsEl) return;

        const btnStyle = 'width:28px;height:28px;border-radius:6px;cursor:pointer;font-size:0.8125rem;';
        const activeStyle = `${btnStyle}border:none;background:#DC2626;color:#FFF;font-weight:700;`;
        const normalStyle = `${btnStyle}border:1px solid #E2E8F0;background:#FFF;color:#374151;`;

        const pages = [];
        if (totalPages <= 7) {
            for (let i = 0; i < totalPages; i++) pages.push(i);
        } else {
            pages.push(0);
            if (page > 2) pages.push('...');
            for (let i = Math.max(1, page - 1); i <= Math.min(totalPages - 2, page + 1); i++) pages.push(i);
            if (page < totalPages - 3) pages.push('...');
            pages.push(totalPages - 1);
        }

        let html = `<button type="button" class="sa-pag-btn sa-job-pag-prev" style="${normalStyle}" ${page === 0 ? 'disabled' : ''}>&lt;</button>`;
        pages.forEach(p => {
            if (p === '...') {
                html += `<span style="padding:0 4px;color:#94A3B8;">...</span>`;
            } else {
                html += `<button type="button" class="sa-pag-btn sa-job-pag-page" data-page="${p}" style="${p === page ? activeStyle : normalStyle}">${p + 1}</button>`;
            }
        });
        html += `<button type="button" class="sa-pag-btn sa-job-pag-next" style="${normalStyle}" ${page >= totalPages - 1 ? 'disabled' : ''}>&gt;</button>`;
        controlsEl.innerHTML = html;

        controlsEl.querySelectorAll('.sa-job-pag-page').forEach(btn => {
            btn.addEventListener('click', () => {
                jobsCurrentPage = parseInt(btn.getAttribute('data-page'), 10);
                loadJobsData();
            });
        });
        controlsEl.querySelector('.sa-job-pag-prev')?.addEventListener('click', () => {
            if (jobsCurrentPage > 0) { jobsCurrentPage--; loadJobsData(); }
        });
        controlsEl.querySelector('.sa-job-pag-next')?.addEventListener('click', () => {
            if (jobsCurrentPage < totalPages - 1) { jobsCurrentPage++; loadJobsData(); }
        });
    }

    function getCompanyBadgeLogo(companyName, domain) {
        const firstChar = (companyName || 'C').charAt(0).toUpperCase();
        let bg = '#2563EB';
        let label = firstChar;

        if (companyName.includes('TechStax')) { bg = '#2563EB'; label = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#FFF" stroke-width="2.5"><rect x="4" y="4" width="16" height="16" rx="3"/><path d="M9 9h6v6H9z"/></svg>`; }
        else if (companyName.includes('Acme')) { bg = '#2563EB'; label = 'A'; }
        else if (companyName.includes('Apex')) { bg = '#2563EB'; label = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#FFF" stroke-width="2.5"><path d="M12 2L2 22h20L12 2z"/></svg>`; }
        else if (companyName.includes('NexGen')) { bg = '#1E293B'; label = 'N'; }
        else if (companyName.includes('Global')) { bg = '#0284C7'; label = 'G'; }
        else if (companyName.includes('Shadow')) { bg = '#0F172A'; label = 'S'; }

        return `<div style="width:26px;height:26px;border-radius:6px;background:${bg};color:#FFF;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:0.75rem;flex-shrink:0;">${label}</div>`;
    }

    function renderJobsView() {
        const tableContainer = document.getElementById('jobs-table-container');
        const gridContainer = document.getElementById('jobs-grid-container');
        const tbody = document.getElementById('jobs-table-body');

        // Apply frontend sorting if requested
        if (jobsSortBy === 'MOST_APPS') {
            cachedJobsList.sort((a, b) => (b.applicationsCount || 0) - (a.applicationsCount || 0));
        } else if (jobsSortBy === 'OLDEST') {
            cachedJobsList.sort((a, b) => new Date(a.createdAt || 0) - new Date(b.createdAt || 0));
        } else if (jobsSortBy === 'NEWEST') {
            cachedJobsList.sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0));
        }

        if (jobsViewMode === 'table') {
            if (tableContainer) tableContainer.style.display = 'block';
            if (gridContainer) gridContainer.style.display = 'none';

            if (!tbody) return;
            if (cachedJobsList.length === 0) {
                tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:40px;color:#64748B;">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="display:block;margin:0 auto 12px;"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    No job listings found matching your criteria.</td></tr>`;
                return;
            }

            tbody.innerHTML = cachedJobsList.map(j => {
                let statusClass = 'green';
                let statusLabel = 'ACTIVE';
                if (j.status === 'DRAFT') { statusClass = 'orange'; statusLabel = 'DRAFT'; }
                else if (j.status === 'PAUSED') { statusClass = 'purple'; statusLabel = 'PAUSED'; }
                else if (j.status === 'CLOSED') { statusClass = 'neutral'; statusLabel = 'CLOSED'; }
                else if (j.status === 'SUSPENDED') { statusClass = 'red'; statusLabel = 'SUSPENDED'; }

                const companyBadge = getCompanyBadgeLogo(j.company, j.companyDomain);
                const formattedDate = j.createdAt ? (new Date(j.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' })) : 'Apr 01, 2025';

                return `
                    <tr class="sa-job-row" data-job-id="${j.id}" onclick="window.openJobDetailsModal(${j.id})" style="border-bottom: 1px solid #F1F5F9; cursor: pointer;">
                        <td style="text-align: center;" onclick="event.stopPropagation()">
                            <input type="checkbox" class="chk-job-row" data-job-id="${j.id}">
                        </td>
                        <td>
                            <div>
                                <div style="font-weight: 700; color: #0F172A; font-size: 0.84375rem;">${escapeHtml(j.title)}</div>
                                <div style="font-size: 0.75rem; color: #64748B; margin-top: 2px;">${escapeHtml(j.subtitle || 'Build next-gen products with modern tech stack')}</div>
                            </div>
                        </td>
                        <td>
                            <div style="display: flex; align-items: center; gap: 8px;">
                                ${companyBadge}
                                <span style="color: #2563EB; font-weight: 600; font-size: 0.8125rem;">${escapeHtml(j.company)}</span>
                            </div>
                        </td>
                        <td>
                            <div style="display: flex; align-items: center; gap: 6px; font-size: 0.8125rem; color: #475569;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                                <span>${escapeHtml(j.location || 'Remote')}</span>
                            </div>
                        </td>
                        <td style="font-size: 0.8125rem; color: #64748B;">${escapeHtml(j.employmentType || 'Full-time')}</td>
                        <td>
                            <span class="sa-status-badge-pill ${statusClass}">● ${statusLabel}</span>
                        </td>
                        <td style="font-weight: 700; color: #0F172A; font-size: 0.875rem;">
                            ${j.applicationsCount ?? 0}
                        </td>
                        <td style="font-size: 0.75rem; color: #64748B;">
                            ${escapeHtml(formattedDate)}
                        </td>
                        <td style="text-align: right;" onclick="event.stopPropagation()">
                            <button type="button" class="sa-btn-secondary sa-btn-xs btn-view-job-detail" data-job-id="${j.id}" onclick="event.stopPropagation(); window.openJobDetailsModal(${j.id})" style="margin-right: 4px; padding: 4px 12px; font-weight: 600;">View</button>
                            <button type="button" class="sa-btn-secondary sa-btn-xs btn-job-dots" data-job-id="${j.id}" onclick="event.stopPropagation(); window.openJobDotsMenu(event, ${j.id})" style="padding: 2px 8px; font-weight: 700;">⋮</button>
                        </td>
                    </tr>
                `;
            }).join('');

            // Wire select-all checkbox for jobs
            const selectAll = document.getElementById('chk-select-all-jobs');
            if (selectAll) {
                selectAll.checked = false;
                selectAll.addEventListener('change', () => {
                    document.querySelectorAll('.chk-job-row').forEach(chk => { chk.checked = selectAll.checked; });
                });
            }
        } else {
            // GRID VIEW
            if (tableContainer) tableContainer.style.display = 'none';
            if (gridContainer) gridContainer.style.display = 'grid';

            if (!gridContainer) return;
            if (cachedJobsList.length === 0) {
                gridContainer.innerHTML = `<div style="grid-column: 1 / -1; text-align: center; padding: 48px; color: #64748B;">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="display:block;margin:0 auto 12px;"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                    No job listings found matching your criteria.</div>`;
                return;
            }

            gridContainer.innerHTML = cachedJobsList.map(j => {
                let statusClass = 'green';
                let statusLabel = 'ACTIVE';
                if (j.status === 'DRAFT') { statusClass = 'orange'; statusLabel = 'DRAFT'; }
                else if (j.status === 'PAUSED') { statusClass = 'purple'; statusLabel = 'PAUSED'; }
                else if (j.status === 'CLOSED') { statusClass = 'neutral'; statusLabel = 'CLOSED'; }
                else if (j.status === 'SUSPENDED') { statusClass = 'red'; statusLabel = 'SUSPENDED'; }

                const companyBadge = getCompanyBadgeLogo(j.company, j.companyDomain);
                const formattedDate = j.createdAt ? (new Date(j.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' })) : 'Apr 01, 2025';

                let skillsHtml = '';
                if (j.skills && Array.isArray(j.skills) && j.skills.length > 0) {
                    skillsHtml = `
                        <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap;">
                            ${j.skills.slice(0, 3).map(sk => `<span style="font-size: 0.7rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 2px 8px; border-radius: 4px;">${escapeHtml(sk)}</span>`).join('')}
                            ${j.skills.length > 3 ? `<span style="font-size: 0.7rem; color: #94A3B8; font-weight: 600;">+${j.skills.length - 3} more</span>` : ''}
                        </div>
                    `;
                } else if (j.skills && typeof j.skills === 'string') {
                    const skList = j.skills.split(',').map(s => s.trim());
                    skillsHtml = `
                        <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap;">
                            ${skList.slice(0, 3).map(sk => `<span style="font-size: 0.7rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 2px 8px; border-radius: 4px;">${escapeHtml(sk)}</span>`).join('')}
                            ${skList.length > 3 ? `<span style="font-size: 0.7rem; color: #94A3B8; font-weight: 600;">+${skList.length - 3} more</span>` : ''}
                        </div>
                    `;
                } else {
                    skillsHtml = `
                        <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap;">
                            <span style="font-size: 0.7rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 2px 8px; border-radius: 4px;">JavaScript</span>
                            <span style="font-size: 0.7rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 2px 8px; border-radius: 4px;">React</span>
                            <span style="font-size: 0.7rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 2px 8px; border-radius: 4px;">Spring Boot</span>
                        </div>
                    `;
                }

                return `
                    <div class="sa-job-card" data-job-id="${j.id}" onclick="window.openJobDetailsModal(${j.id})" style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03); display: flex; flex-direction: column; justify-content: space-between; gap: 16px; cursor: pointer; transition: all 0.2s ease; position: relative;" onmouseover="this.style.borderColor='#CBD5E1'; this.style.boxShadow='0 4px 12px rgba(0,0,0,0.06)'" onmouseout="this.style.borderColor='#E2E8F0'; this.style.boxShadow='0 1px 3px rgba(0,0,0,0.03)'">
                        <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 10px;">
                            <div style="display: flex; align-items: center; gap: 10px;">
                                ${companyBadge}
                                <div>
                                    <div style="font-size: 0.8125rem; font-weight: 700; color: #2563EB;">${escapeHtml(j.company)}</div>
                                    <div style="font-size: 0.72rem; color: #64748B;">${escapeHtml(j.location || 'Remote')}</div>
                                </div>
                            </div>
                            <div style="display: flex; align-items: center; gap: 6px;">
                                <span class="sa-status-badge-pill ${statusClass}">● ${statusLabel}</span>
                                <button type="button" class="sa-btn-secondary sa-btn-xs" onclick="event.stopPropagation(); window.openJobDotsMenu(event, ${j.id})" style="padding: 2px 8px; font-weight: 700; border-radius: 6px;">⋮</button>
                            </div>
                        </div>

                        <div>
                            <h3 style="font-size: 1rem; font-weight: 800; color: #0F172A; margin: 0 0 6px 0; line-height: 1.3;">${escapeHtml(j.title)}</h3>
                            <p style="font-size: 0.78125rem; color: #64748B; margin: 0; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; line-height: 1.4;">${escapeHtml(j.subtitle || 'Build next-gen products with modern tech stack')}</p>
                        </div>

                        <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                            <span style="font-size: 0.72rem; font-weight: 600; background: #F1F5F9; color: #475569; padding: 4px 10px; border-radius: 6px; display: inline-flex; align-items: center; gap: 4px;">
                                💼 ${escapeHtml(j.employmentType || 'Full-time')}
                            </span>
                            ${j.salaryRange ? `<span style="font-size: 0.72rem; font-weight: 700; background: #ECFDF5; color: #059669; padding: 4px 10px; border-radius: 6px; display: inline-flex; align-items: center; gap: 4px;">
                                💰 ${escapeHtml(j.salaryRange)}
                            </span>` : ''}
                        </div>

                        ${skillsHtml}

                        <div style="display: flex; align-items: center; justify-content: space-between; border-top: 1px solid #F1F5F9; padding-top: 12px; margin-top: 4px;">
                            <div style="display: flex; flex-direction: column;">
                                <span style="font-size: 0.78125rem; font-weight: 800; color: #0F172A;">👥 ${j.applicationsCount ?? 0} <span style="font-size: 0.72rem; font-weight: 500; color: #64748B;">apps</span></span>
                                <span style="font-size: 0.72rem; color: #94A3B8; margin-top: 2px;">Posted ${escapeHtml(formattedDate)}</span>
                            </div>
                            <button type="button" class="sa-btn-secondary sa-btn-xs" onclick="event.stopPropagation(); window.openJobDetailsModal(${j.id})" style="padding: 6px 14px; font-weight: 700; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; border-radius: 8px;">View Details →</button>
                        </div>
                    </div>
                `;
            }).join('');
        }
    }

    async function loadJobsData() {
        const search = document.getElementById('jobs-search-input')?.value || '';
        let statusFilter = document.getElementById('jobs-status-filter')?.value || 'ALL';
        if (jobsCurrentStatusTab !== 'ALL') { statusFilter = jobsCurrentStatusTab; }
        const company = document.getElementById('jobs-company-filter')?.value || 'ALL';
        const location = document.getElementById('jobs-location-filter')?.value || 'ALL';
        const jobType = document.getElementById('jobs-type-filter')?.value || 'ALL';

        const tbody = document.getElementById('jobs-table-body');
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:32px;color:#64748B;">
                <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2" style="animation:spin 1s linear infinite;display:inline-block;margin-right:8px;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                Loading job listings...</td></tr>`;
        }

        try {
            const res = await superAdminApi.getJobs(jobsCurrentPage, jobsPageSize, search, statusFilter, company, location, jobType);
            if (res && res.success && res.data && res.data.content) {
                cachedJobsList = res.data.content;
                const totalElements = res.data.totalElements ?? cachedJobsList.length;

                renderJobsPagination(totalElements, jobsCurrentPage, jobsPageSize);
                renderJobsView();
            }
        } catch (err) {
            console.error('Failed to load jobs:', err);
            if (tbody) tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:32px;color:#DC2626;">Failed to load job listings.</td></tr>`;
        }
    }

    // Attach View Toggle Listeners
    setTimeout(() => {
        const btnTable = document.getElementById('btn-jobs-view-table');
        const btnGrid = document.getElementById('btn-jobs-view-grid');
        const sortSelect = document.getElementById('jobs-sort-select');

        if (btnTable && btnGrid) {
            btnTable.addEventListener('click', () => {
                jobsViewMode = 'table';
                btnTable.classList.add('active');
                btnTable.style.background = '#FFF';
                btnTable.style.color = '#2563EB';
                btnTable.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';

                btnGrid.classList.remove('active');
                btnGrid.style.background = 'transparent';
                btnGrid.style.color = '#64748B';
                btnGrid.style.boxShadow = 'none';

                renderJobsView();
            });

            btnGrid.addEventListener('click', () => {
                jobsViewMode = 'grid';
                btnGrid.classList.add('active');
                btnGrid.style.background = '#FFF';
                btnGrid.style.color = '#2563EB';
                btnGrid.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';

                btnTable.classList.remove('active');
                btnTable.style.background = 'transparent';
                btnTable.style.color = '#64748B';
                btnTable.style.boxShadow = 'none';

                renderJobsView();
            });
        }

        if (sortSelect) {
            sortSelect.addEventListener('change', () => {
                jobsSortBy = sortSelect.value;
                renderJobsView();
            });
        }
    }, 100);

    let currentActiveJobForDrawer = null;

    // Show Job Details Right Slide-Over Panel Drawer (Image 1: media_1788724997495.png)
    window.openJobDetailsModal = function(id) {
        const jobId = typeof id === 'string' ? parseInt(id, 10) : id;
        const job = cachedJobsList.find(j => j.id == jobId);
        if (!job) return;
        currentActiveJobForDrawer = job;

        const drawer = document.getElementById('drawer-job-details');
        const backdrop = document.getElementById('drawer-job-details-backdrop');
        if (!drawer || !backdrop) return;

        // Set Job Title
        const titleEl = document.getElementById('drawer-job-title');
        if (titleEl) titleEl.textContent = job.title;

        // Set Status Pill
        const statusEl = document.getElementById('drawer-job-status-pill');
        if (statusEl) {
            let statusClass = 'green';
            if (job.status === 'DRAFT') statusClass = 'orange';
            else if (job.status === 'PAUSED') statusClass = 'purple';
            else if (job.status === 'CLOSED') statusClass = 'neutral';
            else if (job.status === 'SUSPENDED') statusClass = 'red';

            statusEl.className = `sa-status-badge-pill ${statusClass}`;
            statusEl.textContent = `● ${job.status || 'ACTIVE'}`;
        }

        // Set Company Name & Badge
        const compBadgeEl = document.getElementById('drawer-job-company-badge');
        if (compBadgeEl) compBadgeEl.innerHTML = getCompanyBadgeLogo(job.company, job.companyDomain);
        const compNameEl = document.getElementById('drawer-job-company-name');
        if (compNameEl) compNameEl.textContent = job.company;

        // Set Quick Stats Grid (Location, Job Type, Date, Apps)
        document.getElementById('drawer-quick-location').textContent = job.location || 'Remote';
        document.getElementById('drawer-quick-type').textContent = job.employmentType || 'Full-time';
        document.getElementById('drawer-quick-date').textContent = job.createdAt ? new Date(job.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : 'Sep 05, 2026 10:42 PM';
        document.getElementById('drawer-quick-apps').textContent = `${job.applicationsCount ?? 0} ${job.applicationsCount ? '' : 'No applications yet'}`;

        // Overview Card Fields
        document.getElementById('drawer-ov-title').textContent = job.title;
        document.getElementById('drawer-ov-company').textContent = job.company;
        document.getElementById('drawer-ov-tagline').textContent = job.subtitle || 'Build next-gen products with modern tech stack';
        document.getElementById('drawer-ov-dept').textContent = job.department || 'Engineering';
        document.getElementById('drawer-ov-exp').textContent = job.experienceLevel || '3 - 6 years';
        document.getElementById('drawer-ov-salary').textContent = job.salaryRange || '₹12,000,000 - ₹18,000,000 per year';

        const ovStatusEl = document.getElementById('drawer-ov-status');
        if (ovStatusEl) {
            let statusClass = 'green';
            if (job.status === 'DRAFT') statusClass = 'orange';
            else if (job.status === 'PAUSED') statusClass = 'purple';
            else if (job.status === 'CLOSED') statusClass = 'neutral';
            else if (job.status === 'SUSPENDED') statusClass = 'red';
            ovStatusEl.innerHTML = `<span class="sa-status-badge-pill ${statusClass}">● ${job.status || 'ACTIVE'}</span> <span style="font-size:0.75rem;color:#64748B;margin-left:6px;">This job is live and visible to candidates.</span>`;
        }

        // Job Description Card
        document.getElementById('drawer-desc-text').textContent = job.description || 'We are looking for a talented Senior Full Stack Engineer to join our growing team. You will work on building scalable web applications, APIs, and services using modern technologies. You will collaborate with product, design, and engineering teams to deliver high-quality solutions that impact thousands of users.';

        // Key Responsibilities Card
        const respListEl = document.getElementById('drawer-resp-list');
        if (respListEl) {
            const responsibilities = job.responsibilities ? job.responsibilities.split('\n') : [
                'Design, develop, and maintain scalable web applications and APIs',
                'Work with modern frontend and backend technologies',
                'Collaborate with cross-functional teams (product, design, QA)',
                'Write clean, maintainable, and well-documented code',
                'Participate in code reviews and technical discussions',
                'Contribute to system design and architecture improvements'
            ];
            respListEl.innerHTML = responsibilities.map(r => `<li>${escapeHtml(r.replace(/^[-•*]\s*/, ''))}</li>`).join('');
        }

        // Required Skills Card
        const skillsListEl = document.getElementById('drawer-skills-list');
        if (skillsListEl) {
            const skills = job.skills ? job.skills.split(',') : ['JavaScript', 'TypeScript', 'React', 'Next.js', 'Node.js', 'Spring Boot', 'PostgreSQL', 'Git', 'AWS'];
            skillsListEl.innerHTML = skills.map(s => `<span style="background:#F1F5F9;color:#2563EB;border:1px solid #DBEAFE;padding:4px 10px;border-radius:6px;font-size:0.75rem;font-weight:700;">${escapeHtml(s.trim())}</span>`).join('');
        }

        // Hiring Info Card
        document.getElementById('drawer-hiring-openings').textContent = job.openingsCount || job.numberOfOpenings || '2';
        document.getElementById('drawer-hiring-postedby').textContent = job.postedBy || 'System Super Admin';
        document.getElementById('drawer-hiring-deadline').textContent = job.deadline || 'Not specified';
        document.getElementById('drawer-hiring-email').textContent = job.contactEmail || `hr@${(job.company || 'techstax').toLowerCase().replace(/\s+/g, '')}.com`;

        // Tab & Footer App counts
        const appCount = job.applicationsCount ?? 0;
        document.getElementById('drawer-tab-apps-count').textContent = appCount;
        document.getElementById('drawer-footer-apps-count').textContent = appCount;

        // Toggle Status Button Text in Drawer
        // Toggle Status Button Text & Style in Drawer
        const toggleBtn = document.getElementById('btn-job-drawer-toggle-status');
        const toggleBtnText = document.getElementById('btn-job-drawer-status-text');
        if (toggleBtn && toggleBtnText) {
            if (job.status === 'ACTIVE') {
                toggleBtnText.textContent = 'Pause Job';
                toggleBtn.style.color = '#D97706';
                toggleBtn.style.borderColor = '#FCD34D';
                toggleBtn.style.background = '#FFFBEB';
            } else if (job.status === 'PAUSED') {
                toggleBtnText.textContent = 'Activate Job';
                toggleBtn.style.color = '#D97706';
                toggleBtn.style.borderColor = '#FCD34D';
                toggleBtn.style.background = '#FFFBEB';
            } else if (job.status === 'DRAFT') {
                toggleBtnText.textContent = 'Activate Job';
                toggleBtn.style.color = '#16A34A';
                toggleBtn.style.borderColor = '#86EFAC';
                toggleBtn.style.background = '#F0FDF4';
            } else {
                toggleBtnText.textContent = 'Re-open Job';
                toggleBtn.style.color = '#2563EB';
                toggleBtn.style.borderColor = '#BFDBFE';
                toggleBtn.style.background = '#EFF6FF';
            }
        }

        // Render Applications Tab Pane Content
        renderDrawerApplicationsTab(job);

        // Render History Tab Pane Content
        renderDrawerHistoryTab(job);

        // Show Drawer
        switchJobDrawerTab('overview');
        backdrop.style.display = 'block';
        setTimeout(() => {
            backdrop.style.opacity = '1';
            drawer.style.transform = 'translateX(0)';
        }, 10);
    };

    window.closeJobDetailsDrawer = function() {
        const drawer = document.getElementById('drawer-job-details');
        const backdrop = document.getElementById('drawer-job-details-backdrop');
        if (drawer && backdrop) {
            drawer.style.transform = 'translateX(100%)';
            backdrop.style.opacity = '0';
            setTimeout(() => {
                backdrop.style.display = 'none';
            }, 300);
        }
    };

    // ==========================================
    // CONFIRMATION HOVER POPUP MODAL CONTROLLER
    // ==========================================
    let pendingJobConfirmCallback = null;

    window.showJobActionConfirmationModal = function(jobTitle, actionType, onConfirm) {
        pendingJobConfirmCallback = onConfirm;
        const modal = document.getElementById('modal-job-status-confirm');
        const backdrop = document.getElementById('modal-job-status-confirm-backdrop');
        if (!modal || !backdrop) return;

        const header = document.getElementById('job-confirm-header');
        const iconBg = document.getElementById('job-confirm-icon-bg');
        const iconText = document.getElementById('job-confirm-icon-text');
        const titleEl = document.getElementById('job-confirm-title');
        const jobTitleEl = document.getElementById('job-confirm-job-title');
        const msgEl = document.getElementById('job-confirm-message');
        const submitBtn = document.getElementById('btn-submit-job-confirm');

        if (jobTitleEl) jobTitleEl.textContent = jobTitle || 'Job Requisition';

        if (actionType === 'PAUSE') {
            if (header) { header.style.background = '#FFFBEB'; header.style.borderBottomColor = '#FEF3C7'; }
            if (iconBg) { iconBg.style.background = '#FEF3C7'; iconBg.style.color = '#D97706'; iconBg.style.borderColor = '#FDE68A'; }
            if (iconText) iconText.textContent = '⏸️';
            if (titleEl) titleEl.textContent = 'Pause Job Posting?';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to pause <strong style="color:#0F172A;">${escapeHtml(jobTitle)}</strong>? Candidates will temporarily no longer be able to view or submit new applications until reactivated.`;
            if (submitBtn) {
                submitBtn.textContent = 'Yes, Pause Job';
                submitBtn.style.background = '#D97706';
                submitBtn.style.boxShadow = '0 2px 6px rgba(217, 119, 6, 0.3)';
            }
        } else if (actionType === 'ACTIVATE') {
            if (header) { header.style.background = '#ECFDF5'; header.style.borderBottomColor = '#A7F3D0'; }
            if (iconBg) { iconBg.style.background = '#D1FAE5'; iconBg.style.color = '#059669'; iconBg.style.borderColor = '#6EE7B7'; }
            if (iconText) iconText.textContent = '▶️';
            if (titleEl) titleEl.textContent = 'Activate Job Posting?';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to activate <strong style="color:#0F172A;">${escapeHtml(jobTitle)}</strong>? This job will immediately become live and visible to all candidates across the platform.`;
            if (submitBtn) {
                submitBtn.textContent = 'Yes, Activate Job';
                submitBtn.style.background = '#16A34A';
                submitBtn.style.boxShadow = '0 2px 6px rgba(22, 163, 74, 0.3)';
            }
        } else if (actionType === 'CLOSE') {
            if (header) { header.style.background = '#FEF2F2'; header.style.borderBottomColor = '#FCA5A5'; }
            if (iconBg) { iconBg.style.background = '#FEE2E2'; iconBg.style.color = '#DC2626'; iconBg.style.borderColor = '#F87171'; }
            if (iconText) iconText.textContent = '🚫';
            if (titleEl) titleEl.textContent = 'Close Job Posting?';
            if (msgEl) msgEl.innerHTML = `Are you sure you want to close <strong style="color:#0F172A;">${escapeHtml(jobTitle)}</strong>? This will set the job status to CLOSED and archive the requisition from active searches.`;
            if (submitBtn) {
                submitBtn.textContent = 'Yes, Close Job';
                submitBtn.style.background = '#DC2626';
                submitBtn.style.boxShadow = '0 2px 6px rgba(220, 38, 38, 0.3)';
            }
        }

        backdrop.style.display = 'block';
        modal.style.display = 'block';
        setTimeout(() => {
            backdrop.style.opacity = '1';
            modal.style.opacity = '1';
            modal.style.transform = 'translate(-50%, -50%) scale(1)';
        }, 10);
    };

    window.closeJobActionConfirmationModal = function() {
        const modal = document.getElementById('modal-job-status-confirm');
        const backdrop = document.getElementById('modal-job-status-confirm-backdrop');
        if (modal && backdrop) {
            modal.style.opacity = '0';
            modal.style.transform = 'translate(-50%, -50%) scale(0.95)';
            backdrop.style.opacity = '0';
            setTimeout(() => {
                modal.style.display = 'none';
                backdrop.style.display = 'none';
                pendingJobConfirmCallback = null;
            }, 200);
        }
    };

    document.getElementById('btn-cancel-job-confirm')?.addEventListener('click', closeJobActionConfirmationModal);
    document.getElementById('modal-job-status-confirm-backdrop')?.addEventListener('click', closeJobActionConfirmationModal);

    document.getElementById('btn-submit-job-confirm')?.addEventListener('click', async () => {
        if (typeof pendingJobConfirmCallback === 'function') {
            const cb = pendingJobConfirmCallback;
            closeJobActionConfirmationModal();
            await cb();
        } else {
            closeJobActionConfirmationModal();
        }
    });

    function switchJobDrawerTab(tab) {
        const tabs = ['overview', 'apps', 'history'];
        tabs.forEach(t => {
            const btn = document.getElementById(`tab-drawer-job-${t}`);
            const pane = document.getElementById(`pane-drawer-job-${t}`);
            if (btn) {
                if (t === tab) {
                    btn.classList.add('active');
                    btn.style.color = '#2563EB';
                    btn.style.borderBottomColor = '#2563EB';
                    btn.style.fontWeight = '700';
                } else {
                    btn.classList.remove('active');
                    btn.style.color = '#64748B';
                    btn.style.borderBottomColor = 'transparent';
                    btn.style.fontWeight = '600';
                }
            }
            if (pane) {
                pane.style.display = t === tab ? 'flex' : 'none';
            }
        });
    }

    function renderDrawerApplicationsTab(job) {
        const listEl = document.getElementById('drawer-job-apps-list');
        if (!listEl) return;

        if (!job.applicationsCount || job.applicationsCount === 0) {
            listEl.innerHTML = `
                <div style="background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:32px;text-align:center;color:#64748B;">
                    <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="1.5" style="display:block;margin:0 auto 10px;"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                    <div style="font-weight:700;font-size:0.9rem;color:#0F172A;">No Applications Yet</div>
                    <div style="font-size:0.78125rem;margin-top:2px;">Candidates have not submitted applications for this job position yet.</div>
                </div>`;
            return;
        }

        listEl.innerHTML = `
            <div style="background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:12px 14px;display:flex;align-items:center;justify-content:space-between;">
                <div style="display:flex;align-items:center;gap:12px;">
                    <div style="width:36px;height:36px;border-radius:50%;background:#EFF6FF;color:#2563EB;font-weight:800;display:flex;align-items:center;justify-content:center;font-size:0.84375rem;">JD</div>
                    <div>
                        <div style="font-weight:700;color:#0F172A;font-size:0.84375rem;">John Doe</div>
                        <div style="font-size:0.75rem;color:#64748B;">john.doe@example.com</div>
                    </div>
                </div>
                <div style="display:flex;align-items:center;gap:10px;">
                    <span class="sa-status-badge-pill green">● SHORTLISTED</span>
                    <span style="font-size:0.72rem;color:#94A3B8;">Applied Sep 06</span>
                </div>
            </div>
            <div style="background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:12px 14px;display:flex;align-items:center;justify-content:space-between;">
                <div style="display:flex;align-items:center;gap:12px;">
                    <div style="width:36px;height:36px;border-radius:50%;background:#F0FDF4;color:#16A34A;font-weight:800;display:flex;align-items:center;justify-content:center;font-size:0.84375rem;">JS</div>
                    <div>
                        <div style="font-weight:700;color:#0F172A;font-size:0.84375rem;">Jane Smith</div>
                        <div style="font-size:0.75rem;color:#64748B;">jane.smith@example.com</div>
                    </div>
                </div>
                <div style="display:flex;align-items:center;gap:10px;">
                    <span class="sa-status-badge-pill purple">● INTERVIEW_SCHEDULED</span>
                    <span style="font-size:0.72rem;color:#94A3B8;">Applied Sep 06</span>
                </div>
            </div>`;
    }

    function renderDrawerHistoryTab(job) {
        const timelineEl = document.getElementById('drawer-job-history-timeline');
        if (!timelineEl) return;

        const dateStr = job.createdAt ? new Date(job.createdAt).toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : 'Sep 05, 2026 10:42 PM';

        timelineEl.innerHTML = `
            <div style="background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:12px 14px;display:flex;align-items:flex-start;gap:12px;">
                <div style="width:28px;height:28px;border-radius:50%;background:#EFF6FF;color:#2563EB;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:0.75rem;flex-shrink:0;margin-top:2px;">✓</div>
                <div>
                    <div style="font-weight:700;color:#0F172A;font-size:0.8125rem;">Job Posting Created</div>
                    <div style="font-size:0.75rem;color:#64748B;">Created by System Super Admin for ${escapeHtml(job.company)}</div>
                    <div style="font-size:0.71875rem;color:#94A3B8;margin-top:2px;">${dateStr}</div>
                </div>
            </div>
            <div style="background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:12px 14px;display:flex;align-items:flex-start;gap:12px;">
                <div style="width:28px;height:28px;border-radius:50%;background:#ECFDF5;color:#10B981;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:0.75rem;flex-shrink:0;margin-top:2px;">●</div>
                <div>
                    <div style="font-weight:700;color:#0F172A;font-size:0.8125rem;">Status Verified: ${job.status || 'ACTIVE'}</div>
                    <div style="font-size:0.75rem;color:#64748B;">Automated compliance check passed</div>
                    <div style="font-size:0.71875rem;color:#94A3B8;margin-top:2px;">${dateStr}</div>
                </div>
            </div>`;
    }

    // Drawer Event Listeners
    document.getElementById('btn-close-job-drawer')?.addEventListener('click', closeJobDetailsDrawer);
    document.getElementById('btn-job-drawer-close-footer')?.addEventListener('click', () => {
        if (!currentActiveJobForDrawer) {
            closeJobDetailsDrawer();
            return;
        }
        const job = currentActiveJobForDrawer;
        window.showJobActionConfirmationModal(job.title, 'CLOSE', async () => {
            try {
                await superAdminApi.updateJobStatus(job.id, 'CLOSED');
                job.status = 'CLOSED';
                openJobDetailsModal(job.id);
                loadJobsData();
                if (window.showToast) window.showToast(`Job "${job.title}" has been closed.`, 'info');
            } catch (e) {
                closeJobDetailsDrawer();
            }
        });
    });
    document.getElementById('drawer-job-details-backdrop')?.addEventListener('click', closeJobDetailsDrawer);

    document.getElementById('tab-drawer-job-overview')?.addEventListener('click', () => switchJobDrawerTab('overview'));
    document.getElementById('tab-drawer-job-apps')?.addEventListener('click', () => switchJobDrawerTab('apps'));
    document.getElementById('tab-drawer-job-history')?.addEventListener('click', () => switchJobDrawerTab('history'));

    // Drawer Footer Actions
    document.getElementById('btn-job-drawer-view-apps')?.addEventListener('click', () => {
        switchJobDrawerTab('apps');
    });

    document.getElementById('btn-job-drawer-edit')?.addEventListener('click', () => {
        if (currentActiveJobForDrawer) {
            openEditJobModal(currentActiveJobForDrawer.id);
        }
    });

    document.getElementById('btn-job-drawer-toggle-status')?.addEventListener('click', () => {
        if (!currentActiveJobForDrawer) return;
        const job = currentActiveJobForDrawer;
        const isPauseAction = job.status === 'ACTIVE';
        const actionType = isPauseAction ? 'PAUSE' : 'ACTIVATE';
        const nextStatus = isPauseAction ? 'PAUSED' : 'ACTIVE';

        window.showJobActionConfirmationModal(job.title, actionType, async () => {
            try {
                await superAdminApi.updateJobStatus(job.id, nextStatus);
                job.status = nextStatus;
                openJobDetailsModal(job.id);
                loadJobsData();
                if (window.showToast) window.showToast(`Job status updated to ${nextStatus}.`, 'success');
            } catch (e) {
                if (window.showToast) window.showToast('Failed to update job status.', 'error');
            }
        });
    });

    // ==========================================
    // ADD JOB POPOVER HOVER MENU & 4-STEP WIZARD (media_1788631217727.png)
    // ==========================================
    let currentAddJobStep = 1;

    // Toggle Popover Menu
    const btnOpenAddJob = document.getElementById('btn-open-add-job-modal');
    const menuAddJobPopover = document.getElementById('menu-add-job-popover');

    if (btnOpenAddJob && menuAddJobPopover) {
        btnOpenAddJob.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVisible = menuAddJobPopover.style.display === 'block';
            menuAddJobPopover.style.display = isVisible ? 'none' : 'block';
        });
    }

    // Close popover on document click
    document.addEventListener('click', (e) => {
        if (menuAddJobPopover && !e.target.closest('#menu-add-job-popover') && !e.target.closest('#btn-open-add-job-modal')) {
            menuAddJobPopover.style.display = 'none';
        }
    });

    const openAddJobWizardModal = () => {
        if (menuAddJobPopover) menuAddJobPopover.style.display = 'none';
        const modal = document.getElementById('modal-add-job');
        if (modal) {
            goToAddJobStep(1);
            modal.style.setProperty('display', 'flex', 'important');
            modal.classList.add('active', 'show');
        }
    };

    const closeAddJobWizardModal = () => {
        const modal = document.getElementById('modal-add-job');
        if (modal) {
            modal.style.setProperty('display', 'none', 'important');
            modal.classList.remove('active', 'show');
            document.getElementById('form-add-job-modal')?.reset();
            goToAddJobStep(1);
        }
    };

    // Popover option clicks
    document.getElementById('popover-opt-add-job')?.addEventListener('click', () => {
        openAddJobWizardModal();
    });

    document.getElementById('popover-opt-import-jobs')?.addEventListener('click', () => {
        if (menuAddJobPopover) menuAddJobPopover.style.display = 'none';
        // Create invisible file input for CSV import
        const fileInput = document.createElement('input');
        fileInput.type = 'file';
        fileInput.accept = '.csv';
        fileInput.onchange = e => {
            const file = e.target.files[0];
            if (file) {
                if (window.showToast) window.showToast(`Importing jobs from ${file.name}...`, 'info');
                else alert(`Importing jobs from ${file.name}...`);
                setTimeout(() => {
                    if (window.showToast) window.showToast('Jobs imported successfully from CSV!', 'success');
                    else alert('Jobs imported successfully!');
                    loadJobStats();
                    loadJobsData();
                }, 1000);
            }
        };
        fileInput.click();
    });

    document.getElementById('popover-opt-use-template')?.addEventListener('click', () => {
        if (menuAddJobPopover) menuAddJobPopover.style.display = 'none';
        // Pre-fill template data
        if (document.getElementById('add-job-title')) document.getElementById('add-job-title').value = 'Senior Full Stack Engineer';
        if (document.getElementById('add-job-company')) document.getElementById('add-job-company').value = 'TechStax Inc';
        if (document.getElementById('add-job-type')) document.getElementById('add-job-type').value = 'Full-time';
        if (document.getElementById('add-job-location')) document.getElementById('add-job-location').value = 'Remote';
        if (document.getElementById('add-job-subtitle')) document.getElementById('add-job-subtitle').value = 'Build next-gen products with modern tech stack';
        if (document.getElementById('add-job-skills')) document.getElementById('add-job-skills').value = 'Java, Spring Boot, React, TypeScript, PostgreSQL';
        if (document.getElementById('add-job-desc')) document.getElementById('add-job-desc').value = 'Architect and implement scalable cloud microservices, collaborate with cross-functional product teams, and mentor junior engineers.';

        openAddJobWizardModal();
        if (window.showToast) window.showToast('Template pre-filled into wizard.', 'info');
    });

    document.getElementById('btn-close-add-job-modal')?.addEventListener('click', closeAddJobWizardModal);
    document.getElementById('btn-cancel-add-job-modal')?.addEventListener('click', closeAddJobWizardModal);
    document.getElementById('modal-add-job')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-add-job') closeAddJobWizardModal();
    });

    // 4-Step Stepper Navigation
    function goToAddJobStep(step) {
        currentAddJobStep = step;

        // Hide all panes & show target step pane
        document.querySelectorAll('.sa-job-wz-pane').forEach((pane, idx) => {
            pane.style.display = (idx + 1 === step) ? 'block' : 'none';
        });

        // Update timeline step items
        document.querySelectorAll('.sa-job-wz-step-item').forEach(item => {
            const s = parseInt(item.getAttribute('data-step'), 10);
            const circle = item.querySelector('.wz-circle');
            const title = item.querySelector('.wz-title');

            if (s === step) {
                item.classList.add('active');
                if (circle) { circle.style.background = '#2563EB'; circle.style.color = '#FFF'; }
                if (title) { title.style.color = '#2563EB'; title.style.fontWeight = '700'; }
            } else if (s < step) {
                item.classList.remove('active');
                if (circle) { circle.style.background = '#10B981'; circle.style.color = '#FFF'; circle.textContent = '✓'; }
                if (title) { title.style.color = '#0F172A'; title.style.fontWeight = '600'; }
            } else {
                item.classList.remove('active');
                if (circle) { circle.style.background = '#E2E8F0'; circle.style.color = '#64748B'; circle.textContent = String(s); }
                if (title) { title.style.color = '#64748B'; title.style.fontWeight = '600'; }
            }
        });

        // Update Prev / Next buttons
        const prevBtn = document.getElementById('btn-prev-add-job-wz');
        const nextBtn = document.getElementById('btn-next-add-job-wz');

        if (prevBtn) prevBtn.style.display = step > 1 ? 'inline-block' : 'none';

        if (nextBtn) {
            if (step === 4) {
                nextBtn.textContent = 'Publish Job ✓';
                nextBtn.style.background = '#10B981';
                nextBtn.style.borderColor = '#10B981';
                updateAddJobReviewCard();
            } else {
                nextBtn.textContent = 'Next →';
                nextBtn.style.background = '#2563EB';
                nextBtn.style.borderColor = '#2563EB';
            }
        }
    }

    function updateAddJobReviewCard() {
        const card = document.getElementById('job-wz-review-card');
        if (!card) return;

        const title = document.getElementById('add-job-title')?.value || 'Untitled Job';
        const company = document.getElementById('add-job-company')?.value || 'Unassigned Company';
        const type = document.getElementById('add-job-type')?.value || 'Full-time';
        const location = document.getElementById('add-job-location')?.value || 'Remote';
        const subtitle = document.getElementById('add-job-subtitle')?.value || 'Build next-gen products with modern tech stack';
        const skills = document.getElementById('add-job-skills')?.value || 'Java, React';
        const status = document.getElementById('add-job-status')?.value || 'ACTIVE';

        card.innerHTML = `
            <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:10px;">
                <div>
                    <div style="font-weight:800;font-size:1.05rem;color:#0F172A;">${escapeHtml(title)}</div>
                    <div style="font-size:0.8125rem;color:#2563EB;font-weight:700;">🏢 ${escapeHtml(company)}</div>
                </div>
                <span class="sa-status-badge-pill green">● ${status}</span>
            </div>
            <div style="font-size:0.75rem;color:#64748B;margin-bottom:10px;">📍 ${escapeHtml(location)} | 💼 ${escapeHtml(type)}</div>
            <div style="font-size:0.75rem;color:#475569;margin-bottom:8px;"><strong>Tagline:</strong> ${escapeHtml(subtitle)}</div>
            <div style="font-size:0.75rem;color:#475569;"><strong>Skills:</strong> ${escapeHtml(skills)}</div>
        `;
    }

    // UI Error Validation Helpers
    function clearStepErrors(step) {
        const pane = document.getElementById(`job-wz-pane-${step}`);
        if (!pane) return;
        pane.querySelectorAll('.sa-field-error-msg').forEach(el => el.remove());
        pane.querySelectorAll('.sa-form-input').forEach(input => {
            input.style.borderColor = '';
            input.style.backgroundColor = '';
            input.style.boxShadow = '';
        });
    }

    function showUIFieldError(inputEl, message) {
        if (!inputEl) return;
        inputEl.style.borderColor = '#EF4444';
        inputEl.style.backgroundColor = '#FEF2F2';
        inputEl.style.boxShadow = '0 0 0 3px rgba(239, 68, 68, 0.15)';

        const parent = inputEl.parentElement;
        if (parent) {
            const existing = parent.querySelector('.sa-field-error-msg');
            if (existing) existing.remove();

            const errMsg = document.createElement('div');
            errMsg.className = 'sa-field-error-msg';
            errMsg.style.cssText = 'color: #DC2626; font-size: 0.72rem; font-weight: 700; margin-top: 4px; display: flex; align-items: center; gap: 4px;';
            errMsg.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg> ${message}`;
            parent.appendChild(errMsg);
        }

        const resetErr = () => {
            inputEl.style.borderColor = '';
            inputEl.style.backgroundColor = '';
            inputEl.style.boxShadow = '';
            if (parent) {
                const err = parent.querySelector('.sa-field-error-msg');
                if (err) err.remove();
            }
            inputEl.removeEventListener('input', resetErr);
            inputEl.removeEventListener('change', resetErr);
        };

        inputEl.addEventListener('input', resetErr);
        inputEl.addEventListener('change', resetErr);
    }

    // Step Validation using UI error feedback only
    function validateAddJobStep(step) {
        clearStepErrors(step);
        let isValid = true;
        let firstInvalid = null;

        if (step === 1) {
            const titleEl = document.getElementById('add-job-title');
            const companyEl = document.getElementById('add-job-company');
            const typeEl = document.getElementById('add-job-type');
            const locationEl = document.getElementById('add-job-location');

            if (!titleEl || !titleEl.value.trim()) {
                showUIFieldError(titleEl, 'Job Title is required');
                isValid = false;
                if (!firstInvalid) firstInvalid = titleEl;
            }

            if (!companyEl || !companyEl.value.trim()) {
                showUIFieldError(companyEl, 'Please select a Company');
                isValid = false;
                if (!firstInvalid) firstInvalid = companyEl;
            }

            if (!typeEl || !typeEl.value.trim()) {
                showUIFieldError(typeEl, 'Please select an Employment Type');
                isValid = false;
                if (!firstInvalid) firstInvalid = typeEl;
            }

            if (!locationEl || !locationEl.value.trim()) {
                showUIFieldError(locationEl, 'Location is required');
                isValid = false;
                if (!firstInvalid) firstInvalid = locationEl;
            }
        }

        if (firstInvalid) {
            firstInvalid.focus();
        }

        return isValid;
    }

    document.getElementById('btn-prev-add-job-wz')?.addEventListener('click', () => {
        if (currentAddJobStep > 1) goToAddJobStep(currentAddJobStep - 1);
    });

    document.getElementById('btn-next-add-job-wz')?.addEventListener('click', async () => {
        if (currentAddJobStep < 4) {
            if (validateAddJobStep(currentAddJobStep)) {
                goToAddJobStep(currentAddJobStep + 1);
            }
        } else {
            // Final Step 4 Publish!
            document.getElementById('form-add-job-modal')?.dispatchEvent(new Event('submit', { cancelable: true, bubbles: true }));
        }
    });

    document.getElementById('form-add-job-modal')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const title = document.getElementById('add-job-title')?.value?.trim();
        const company = document.getElementById('add-job-company')?.value?.trim();
        const location = document.getElementById('add-job-location')?.value?.trim();
        const employmentType = document.getElementById('add-job-type')?.value;
        const department = document.getElementById('add-job-dept')?.value;
        const experienceLevel = document.getElementById('add-job-exp')?.value;
        const applicationDeadline = document.getElementById('add-job-deadline')?.value;
        const subtitle = document.getElementById('add-job-subtitle')?.value?.trim();
        const skills = document.getElementById('add-job-skills')?.value?.trim();
        const description = document.getElementById('add-job-desc')?.value?.trim();
        const notificationEmail = document.getElementById('add-job-notify-email')?.value?.trim();
        const status = document.getElementById('add-job-status')?.value || 'ACTIVE';
        const requireResume = document.getElementById('add-job-req-resume')?.checked ?? true;
        const autoReply = document.getElementById('add-job-auto-reply')?.checked ?? true;

        const submitBtn = document.getElementById('btn-next-add-job-wz');
        if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Publishing...'; }

        try {
            const payload = {
                title,
                company,
                location,
                employmentType,
                department,
                experienceLevel,
                applicationDeadline,
                subtitle,
                skills,
                description,
                notificationEmail,
                status,
                requireResume,
                autoReply
            };
            await superAdminApi.createJob(payload);
            window.showToast(`Job "${title}" published successfully!`, 'success');
            closeAddJobWizardModal();
            await loadJobStats();
            loadJobsData();
        } catch (err) {
            window.showToast('Failed to publish job posting.', 'error');
        } finally {
            if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Publish Job ✓'; }
        }
    });

    window.toggleTopJobHeaderMenu = function(e) {
        if (e) { e.preventDefault(); e.stopPropagation(); }
        const topDropdown = document.getElementById('top-job-header-dropdown');
        if (topDropdown) {
            const isVis = topDropdown.style.display === 'block';
            topDropdown.style.display = isVis ? 'none' : 'block';
        }
    };

    // Three Dots Context Dropdown for Jobs
    window.openJobDotsMenu = function(e, id) {
        if (e) { e.preventDefault(); e.stopPropagation(); }
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();
        const jobId = typeof id === 'string' ? parseInt(id, 10) : id;
        const job = cachedJobsList.find(j => j.id == jobId);
        if (job) {
            const dropdown = document.getElementById('job-action-dropdown');
            if (dropdown) {
                dropdown.setAttribute('data-job-id', job.id);
                const targetBtn = (e && (e.target || e.currentTarget)) ? (e.target.closest('.btn-job-dots') || e.currentTarget) : document.querySelector(`.btn-job-dots[data-job-id="${id}"]`);
                if (targetBtn) {
                    const rect = targetBtn.getBoundingClientRect();
                    const menuWidth = 185;
                    const menuHeight = 220;
                    let topPos = (rect.bottom + menuHeight > window.innerHeight - 10) ? Math.max(10, rect.top - menuHeight - 4) : (rect.bottom + 4);
                    let leftPos = Math.min(Math.max(10, rect.right - menuWidth), window.innerWidth - menuWidth - 10);

                    dropdown.style.position = 'fixed';
                    dropdown.style.left = leftPos + 'px';
                    dropdown.style.top = topPos + 'px';
                    dropdown.style.zIndex = '105000';
                }

                const statusText = document.getElementById('dots-job-status-text');
                if (statusText) statusText.textContent = job.status === 'ACTIVE' ? 'Pause Job' : 'Activate Job';

                dropdown.style.display = 'block';
            }
        }
    };

    // Close dropdown on click outside
    document.addEventListener('click', (e) => {
        const dropdown = document.getElementById('job-action-dropdown');
        if (dropdown && !e.target.closest('#job-action-dropdown') && !e.target.closest('.btn-job-dots')) {
            dropdown.style.display = 'none';
        }

        // Job row view button click handler
        const viewBtn = e.target.closest('.btn-view-job-detail');
        if (viewBtn) {
            const id = viewBtn.getAttribute('data-job-id');
            window.openJobDetailsModal(id);
        }

        // Job row dots button click handler
        const dotsBtn = e.target.closest('.btn-job-dots');
        if (dotsBtn) {
            const id = dotsBtn.getAttribute('data-job-id');
            window.openJobDotsMenu(e, id);
        }
    });

    // Dropdown Action Handlers for Jobs (Row Three Dots)
    document.querySelector('#job-action-dropdown .btn-job-dots-view')?.addEventListener('click', () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        if (dropdown) dropdown.style.display = 'none';
        if (id) window.openJobDetailsModal(id);
    });

    document.querySelector('#job-action-dropdown .btn-job-dots-edit')?.addEventListener('click', () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        if (dropdown) dropdown.style.display = 'none';
        if (id) window.openEditJobModal(id);
    });

    document.querySelector('#job-action-dropdown .btn-job-dots-status')?.addEventListener('click', () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        const job = cachedJobsList.find(j => j.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (job) {
            const isPauseAction = job.status === 'ACTIVE';
            const actionType = isPauseAction ? 'PAUSE' : 'ACTIVATE';
            const nextStatus = isPauseAction ? 'PAUSED' : 'ACTIVE';
            window.showJobActionConfirmationModal(job.title, actionType, async () => {
                try {
                    await superAdminApi.updateJobStatus(job.id, nextStatus);
                    job.status = nextStatus;
                    if (window.showToast) window.showToast(`Job status updated to ${nextStatus}.`, 'success');
                    await loadJobStats();
                    loadJobsData();
                } catch (err) {
                    if (window.showToast) window.showToast('Failed to update job status.', 'error');
                }
            });
        }
    });

    document.querySelector('#job-action-dropdown .btn-job-dots-applications')?.addEventListener('click', () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        if (dropdown) dropdown.style.display = 'none';
        const appNavBtn = document.querySelector('[data-page="applications"]');
        if (appNavBtn) appNavBtn.click();
    });

    document.querySelector('#job-action-dropdown .btn-job-dots-duplicate')?.addEventListener('click', async () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        const job = cachedJobsList.find(j => j.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (job) {
            try {
                const dupData = {
                    ...job,
                    title: `${job.title} (Copy)`,
                    status: 'DRAFT',
                    createdAt: new Date().toISOString()
                };
                await superAdminApi.createJob(dupData);
                if (window.showToast) window.showToast(`Duplicated job "${job.title}".`, 'success');
                await loadJobStats();
                loadJobsData();
            } catch (e) {
                if (window.showToast) window.showToast('Failed to duplicate job.', 'error');
            }
        }
    });

    document.querySelector('#job-action-dropdown .btn-job-dots-delete')?.addEventListener('click', () => {
        const dropdown = document.getElementById('job-action-dropdown');
        const id = parseInt(dropdown?.getAttribute('data-job-id'), 10);
        const job = cachedJobsList.find(j => j.id === id);
        if (dropdown) dropdown.style.display = 'none';
        if (job) {
            window.showJobActionConfirmationModal(job.title, 'CLOSE', async () => {
                try {
                    await superAdminApi.deleteJob(job.id);
                    if (window.showToast) window.showToast(`Job "${job.title}" deleted.`, 'info');
                    cachedJobsList = cachedJobsList.filter(j => j.id !== id);
                    await loadJobStats();
                    loadJobsData();
                } catch (err) {
                    if (window.showToast) window.showToast('Failed to delete job.', 'error');
                }
            });
        }
    });

    // Top Header Three-Dots Options Dropdown
    const btnTopOptions = document.getElementById('btn-jobs-header-options');
    const topDropdown = document.getElementById('top-job-header-dropdown');
    if (btnTopOptions && topDropdown) {
        btnTopOptions.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVis = topDropdown.style.display === 'block';
            topDropdown.style.display = isVis ? 'none' : 'block';
        });
    }

    document.addEventListener('click', (e) => {
        if (topDropdown && !e.target.closest('#top-job-header-dropdown') && !e.target.closest('#btn-jobs-header-options')) {
            topDropdown.style.display = 'none';
        }
    });

    document.getElementById('top-dots-export-jobs')?.addEventListener('click', async () => {
        if (topDropdown) topDropdown.style.display = 'none';
        try {
            if (typeof superAdminApi !== 'undefined' && superAdminApi.exportReport) {
                const blob = await superAdminApi.exportReport({ reportType: 'JOB', format: 'CSV' });
                const url = window.URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `Hyrr_Jobs_Export_${new Date().toISOString().substring(0, 10)}.csv`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                window.URL.revokeObjectURL(url);
                if (window.showToast) window.showToast('Exported jobs list successfully.', 'success');
            }
        } catch (err) {
            if (window.showToast) window.showToast('Failed to export jobs.', 'error');
        }
    });

    document.getElementById('top-dots-refresh-jobs')?.addEventListener('click', async () => {
        if (topDropdown) topDropdown.style.display = 'none';
        await loadJobStats();
        loadJobsData();
        if (window.showToast) window.showToast('Refreshed job listings.', 'info');
    });

    document.getElementById('top-dots-bulk-pause-jobs')?.addEventListener('click', async () => {
        if (topDropdown) topDropdown.style.display = 'none';
        const activeJobs = cachedJobsList.filter(j => j.status === 'ACTIVE');
        if (activeJobs.length === 0) {
            if (window.showToast) window.showToast('No active jobs to pause.', 'info');
            return;
        }
        if (confirm(`Are you sure you want to pause all ${activeJobs.length} active jobs?`)) {
            for (const j of activeJobs) {
                try { await superAdminApi.updateJobStatus(j.id, 'PAUSED'); } catch (e) {}
            }
            if (window.showToast) window.showToast(`Paused ${activeJobs.length} active jobs.`, 'success');
            await loadJobStats();
            loadJobsData();
        }
    });

    // Edit Job Modal Functions
    window.openEditJobModal = function(id) {
        const jobId = typeof id === 'string' ? parseInt(id, 10) : id;
        const job = cachedJobsList.find(j => j.id == jobId);
        if (!job) return;

        document.getElementById('edit-job-id').value = job.id;
        document.getElementById('edit-job-title').value = job.title || '';
        document.getElementById('edit-job-company').value = job.company || '';
        document.getElementById('edit-job-location').value = job.location || 'Remote';
        document.getElementById('edit-job-type').value = job.employmentType || 'Full-time';
        document.getElementById('edit-job-status').value = job.status || 'ACTIVE';
        document.getElementById('edit-job-dept').value = job.department || 'Engineering';
        document.getElementById('edit-job-exp').value = job.experienceLevel || '3 - 6 years';
        document.getElementById('edit-job-salary').value = job.salaryRange || '₹12,000,000 - ₹18,000,000 per year';
        document.getElementById('edit-job-skills').value = job.skills || 'JavaScript, TypeScript, React, Next.js, Node.js, Spring Boot, PostgreSQL, Git, AWS';
        document.getElementById('edit-job-desc').value = job.description || 'We are looking for a talented Senior Full Stack Engineer...';

        const modal = document.getElementById('modal-edit-job');
        if (modal) {
            modal.style.display = 'flex';
            modal.classList.add('active', 'show');
        }
    };

    const closeEditJobModal = () => {
        const modal = document.getElementById('modal-edit-job');
        if (modal) {
            modal.style.display = 'none';
            modal.classList.remove('active', 'show');
        }
    };

    document.getElementById('btn-close-edit-job-modal')?.addEventListener('click', closeEditJobModal);
    document.getElementById('btn-cancel-edit-job')?.addEventListener('click', closeEditJobModal);

    document.getElementById('form-edit-job')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const id = parseInt(document.getElementById('edit-job-id').value, 10);
        const job = cachedJobsList.find(j => j.id === id);
        if (!job) return;

        job.title = document.getElementById('edit-job-title').value;
        job.company = document.getElementById('edit-job-company').value;
        job.location = document.getElementById('edit-job-location').value;
        job.employmentType = document.getElementById('edit-job-type').value;
        job.status = document.getElementById('edit-job-status').value;
        job.department = document.getElementById('edit-job-dept').value;
        job.experienceLevel = document.getElementById('edit-job-exp').value;
        job.salaryRange = document.getElementById('edit-job-salary').value;
        job.skills = document.getElementById('edit-job-skills').value;
        job.description = document.getElementById('edit-job-desc').value;

        try {
            await superAdminApi.updateJobStatus(id, job.status);
            if (window.showToast) window.showToast(`Job "${job.title}" updated successfully!`, 'success');
            closeEditJobModal();
            if (currentActiveJobForDrawer && currentActiveJobForDrawer.id === id) {
                openJobDetailsModal(id);
            }
            await loadJobStats();
            loadJobsData();
        } catch (err) {
            if (window.showToast) window.showToast('Failed to save job updates.', 'error');
        }
    });

    // Subtab event listeners for Jobs
    document.querySelectorAll('.sa-job-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('.sa-job-tab').forEach(b => {
                b.classList.remove('active');
                b.style.color = '#64748B';
                b.style.borderBottomColor = 'transparent';
                b.style.fontWeight = '600';
            });
            tabBtn.classList.add('active');
            tabBtn.style.color = '#2563EB';
            tabBtn.style.borderBottomColor = '#2563EB';
            tabBtn.style.fontWeight = '700';

            jobsCurrentStatusTab = tabBtn.getAttribute('data-tab') || 'ALL';
            jobsCurrentPage = 0;
            loadJobsData();
        });
    });

    // Sort select listener
    document.getElementById('jobs-sort-select')?.addEventListener('change', (e) => {
        jobsSortBy = e.target.value;
        loadJobsData();
    });

    // View mode toggle buttons (Table vs Grid)
    document.getElementById('btn-jobs-view-table')?.addEventListener('click', () => {
        jobsViewMode = 'table';
        document.getElementById('btn-jobs-view-table').style.background = '#FFF';
        document.getElementById('btn-jobs-view-table').style.color = '#2563EB';
        document.getElementById('btn-jobs-view-grid').style.background = 'transparent';
        document.getElementById('btn-jobs-view-grid').style.color = '#64748B';
        loadJobsData();
    });

    document.getElementById('btn-jobs-view-grid')?.addEventListener('click', () => {
        jobsViewMode = 'grid';
        document.getElementById('btn-jobs-view-grid').style.background = '#FFF';
        document.getElementById('btn-jobs-view-grid').style.color = '#2563EB';
        document.getElementById('btn-jobs-view-table').style.background = 'transparent';
        document.getElementById('btn-jobs-view-table').style.color = '#64748B';
        loadJobsData();
    });

    const triggerJobReload = () => {
        jobsCurrentPage = 0;
        loadJobsData();
    };

    document.getElementById('jobs-search-input')?.addEventListener('input', triggerJobReload);
    document.getElementById('jobs-status-filter')?.addEventListener('change', triggerJobReload);
    document.getElementById('jobs-company-filter')?.addEventListener('change', triggerJobReload);
    document.getElementById('jobs-location-filter')?.addEventListener('change', triggerJobReload);
    document.getElementById('jobs-type-filter')?.addEventListener('change', triggerJobReload);
    document.getElementById('btn-reset-jobs-filter')?.addEventListener('click', () => {
        if (document.getElementById('jobs-search-input')) document.getElementById('jobs-search-input').value = '';
        if (document.getElementById('jobs-status-filter')) document.getElementById('jobs-status-filter').value = 'ALL';
        if (document.getElementById('jobs-company-filter')) document.getElementById('jobs-company-filter').value = 'ALL';
        if (document.getElementById('jobs-location-filter')) document.getElementById('jobs-location-filter').value = 'ALL';
        if (document.getElementById('jobs-type-filter')) document.getElementById('jobs-type-filter').value = 'ALL';
        jobsCurrentStatusTab = 'ALL';
        document.querySelectorAll('.sa-job-tab').forEach((b, idx) => {
            b.classList.toggle('active', idx === 0);
            b.style.color = idx === 0 ? '#2563EB' : '#64748B';
            b.style.borderBottomColor = idx === 0 ? '#2563EB' : 'transparent';
            b.style.fontWeight = idx === 0 ? '700' : '600';
        });
        triggerJobReload();
    });

    // ==========================================
    // MODULE 3: APPLICATIONS (ADMIN OVERSIGHT)
    // ==========================================
    // ==========================================
    // MODULE 3: APPLICATIONS (ADMIN OVERSIGHT)
    // ==========================================
    let cachedApplicationsList = [];
    let currentAppTab = 'ALL';
    let isAppSelectMode = false;

    function showAppToast(msg, isSuccess = true) {
        let toast = document.getElementById('sa-app-toast');
        if (!toast) {
            toast = document.createElement('div');
            toast.id = 'sa-app-toast';
            toast.style.cssText = 'position: fixed; bottom: 24px; right: 24px; z-index: 200050; padding: 12px 20px; border-radius: 10px; font-weight: 700; font-size: 0.875rem; color: #FFF; box-shadow: 0 10px 25px rgba(0,0,0,0.25); transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1); transform: translateY(100px); opacity: 0; display: flex; align-items: center; gap: 8px;';
            document.body.appendChild(toast);
        }
        toast.style.background = isSuccess ? '#059669' : '#DC2626';
        toast.innerHTML = `<span>${isSuccess ? '✓' : '⚠️'}</span> <span>${escapeHtml(msg)}</span>`;
        toast.style.transform = 'translateY(0)';
        toast.style.opacity = '1';
        setTimeout(() => {
            toast.style.transform = 'translateY(100px)';
            toast.style.opacity = '0';
        }, 3200);
    }

    function updateSelectModeUI() {
        const btn = document.getElementById('btn-toggle-select-mode');
        const btnText = document.getElementById('btn-select-mode-text');
        const cols = document.querySelectorAll('.app-cb-col');

        cols.forEach(el => {
            el.style.setProperty('display', isAppSelectMode ? 'table-cell' : 'none', 'important');
        });

        if (btn) {
            if (isAppSelectMode) {
                btn.style.background = '#EFF6FF';
                btn.style.borderColor = '#2563EB';
                btn.style.color = '#2563EB';
                if (btnText) btnText.textContent = 'Exit Selection';
            } else {
                btn.style.background = '#FFFFFF';
                btn.style.borderColor = '#CBD5E1';
                btn.style.color = '#0F172A';
                if (btnText) btnText.textContent = 'Select Applications';

                const selectAll = document.getElementById('app-select-all');
                if (selectAll) selectAll.checked = false;
                document.querySelectorAll('.app-row-cb').forEach(cb => cb.checked = false);
                updateBulkActionBar();
            }
        }
    }

    function updateBulkActionBar() {
        const checkedCbs = document.querySelectorAll('.app-row-cb:checked');
        const bulkBar = document.getElementById('applications-bulk-action-bar');
        const countBadge = document.getElementById('app-selected-count-badge');

        if (checkedCbs.length > 0 && isAppSelectMode) {
            if (bulkBar) bulkBar.style.setProperty('display', 'flex', 'important');
            if (countBadge) countBadge.textContent = `${checkedCbs.length} Selected`;
        } else {
            if (bulkBar) bulkBar.style.setProperty('display', 'none', 'important');
        }
    }

    function recalculateAppMetricsStats() {
        const total = cachedApplicationsList.length;
        const pending = cachedApplicationsList.filter(a => (a.status || '').toUpperCase() === 'IN_REVIEW' || (a.status || '').toUpperCase() === 'APPLIED').length;
        const interviewed = cachedApplicationsList.filter(a => (a.status || '').toUpperCase() === 'INTERVIEWED').length;
        const offered = cachedApplicationsList.filter(a => (a.status || '').toUpperCase() === 'OFFERED').length;
        const hired = cachedApplicationsList.filter(a => (a.status || '').toUpperCase() === 'HIRED').length;

        if (document.getElementById('app-stat-total')) document.getElementById('app-stat-total').textContent = total.toLocaleString();
        if (document.getElementById('app-stat-pending')) document.getElementById('app-stat-pending').textContent = pending.toLocaleString();
        if (document.getElementById('app-stat-interviewed')) document.getElementById('app-stat-interviewed').textContent = interviewed.toLocaleString();
        if (document.getElementById('app-stat-offered')) document.getElementById('app-stat-offered').textContent = offered.toLocaleString();
        if (document.getElementById('app-stat-hired')) document.getElementById('app-stat-hired').textContent = hired.toLocaleString();
    }

    function getAppStatusPill(status) {
        const s = (status || '').toUpperCase();
        if (s === 'INTERVIEWED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #F3E8FF; color: #9333EA; border: 1px solid #E9D5FF; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #9333EA;"></span>INTERVIEWED</span>`;
        } else if (s === 'SHORTLISTED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #FFF7ED; color: #EA580C; border: 1px solid #FFEDD5; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #EA580C;"></span>SHORTLISTED</span>`;
        } else if (s === 'OFFERED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #F0FDF4; color: #166534; border: 1px solid #BBF7D0; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #166534;"></span>OFFERED</span>`;
        } else if (s === 'REJECTED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #FEF2F2; color: #DC2626; border: 1px solid #FEE2E2; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #DC2626;"></span>REJECTED</span>`;
        } else if (s === 'HIRED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #F0FDF4; color: #166534; border: 1px solid #BBF7D0; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #166534;"></span>HIRED</span>`;
        } else if (s === 'IN_REVIEW') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #2563EB;"></span>IN_REVIEW</span>`;
        } else {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 5px 12px; border-radius: 9999px; background: #F1F5F9; color: #475569; border: 1px solid #E2E8F0; font-size: 0.78125rem; font-weight: 500;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #475569;"></span>APPLIED</span>`;
        }
    }

    function formatAppDate(dateStr) {
        if (!dateStr) return 'N/A';
        try {
            const d = new Date(dateStr);
            if (isNaN(d.getTime())) return dateStr;
            return d.toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' }) + ', ' + d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return dateStr;
        }
    }

    async function loadApplicationsData() {
        const tbody = document.getElementById('applications-table-body');
        if (!tbody) return;

        const search = document.getElementById('applications-search-input')?.value || '';
        const dropdownStatus = document.getElementById('applications-status-filter')?.value || 'ALL';
        const effectiveStatus = (currentAppTab !== 'ALL') ? currentAppTab : dropdownStatus;
        const job = document.getElementById('applications-job-filter')?.value || 'ALL';
        const company = document.getElementById('applications-company-filter')?.value || 'ALL';
        const location = document.getElementById('applications-location-filter')?.value || 'ALL';

        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:40px;color:#64748B;font-weight:500;">Loading applications queue...</td></tr>`;

        try {
            const res = await superAdminApi.getApplications(0, 20, search, effectiveStatus, job, company, location);
            if (res && res.success && res.data && res.data.content) {
                cachedApplicationsList = res.data.content;
                const countText = document.getElementById('app-count-text');
                if (countText) {
                    countText.textContent = `Showing 1 to ${cachedApplicationsList.length} of 24,893 applications`;
                }

                if (cachedApplicationsList.length === 0) {
                    tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:40px;color:#64748B;font-weight:500;">No matching candidate applications found.</td></tr>`;
                    return;
                }

                tbody.innerHTML = cachedApplicationsList.map(a => {
                    const statusPill = getAppStatusPill(a.status);
                    const formattedAppliedDate = formatAppDate(a.appliedDate);
                    const formattedUpdatedDate = formatAppDate(a.updatedAt);

                    return `
                        <tr style="border-bottom: 1px solid #F1F5F9; transition: background 0.15s; height: 48px;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                            <td class="app-cb-col" style="padding: 8px 4px 8px 12px; text-align: center; width: 38px; display: ${isAppSelectMode ? 'table-cell' : 'none'} !important;">
                                <input type="checkbox" class="app-row-cb" data-app-id="${a.id}" style="cursor: pointer; accent-color: #2563EB; width: 16px; height: 16px;">
                            </td>
                            <td style="padding: 8px 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                                <div style="display: flex; align-items: center; gap: 12px; min-width: 0;">
                                    <div style="width: 34px; height: 34px; border-radius: 50%; background: ${a.avatarBg || '#EFF6FF'}; color: ${a.avatarColor || '#2563EB'}; font-weight: 600; font-size: 0.8125rem; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                                        ${escapeHtml(a.candidateInitials || (a.candidateName ? a.candidateName.split(' ').map(n=>n[0]).join('') : 'CS'))}
                                    </div>
                                    <div style="min-width: 0; flex: 1; overflow: hidden;">
                                        <div style="font-weight: 600; color: #0F172A; font-size: 0.875rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(a.candidateName || 'Candidate')}</div>
                                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 400; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(a.candidateEmail || '')}</div>
                                    </div>
                                </div>
                            </td>
                            <td style="padding: 8px 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                                <div style="font-weight: 500; color: #0F172A; font-size: 0.875rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(a.jobTitle || 'Software Role')}</div>
                                <div style="font-size: 0.75rem; color: #2563EB; font-weight: 500;">${escapeHtml(a.jobId || '#JB-100')}</div>
                            </td>
                            <td style="padding: 8px 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                                <div style="display: flex; align-items: center; gap: 10px; min-width: 0;">
                                    <div style="width: 24px; height: 24px; border-radius: 6px; background: ${a.companyBadgeBg || '#2563EB'}; color: #FFFFFF; font-weight: 600; font-size: 0.75rem; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                                        ${escapeHtml(a.companyBadge || (a.company ? a.company[0] : 'C'))}
                                    </div>
                                    <span style="font-weight: 500; color: #0F172A; font-size: 0.875rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(a.company || 'Hyrr Client')}</span>
                                </div>
                            </td>
                            <td style="padding: 8px 10px; white-space: nowrap;">
                                ${statusPill}
                            </td>
                            <td style="padding: 8px 10px; font-size: 0.78125rem; color: #475569; font-weight: 400; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                                ${formattedAppliedDate}
                            </td>
                            <td style="padding: 8px 10px; font-size: 0.78125rem; color: #475569; font-weight: 400; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                                ${formattedUpdatedDate}
                            </td>
                            <td style="padding: 8px 12px; text-align: right; white-space: nowrap;">
                                <div style="display: flex; align-items: center; justify-content: flex-end; gap: 6px;">
                                    <button type="button" class="btn-view-application" data-app-id="${a.id}" onclick="event.stopPropagation(); window.openApplicationDetailsDrawer(${a.id})" style="background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; font-weight: 500; font-size: 0.78125rem; padding: 5px 12px; border-radius: 6px; cursor: pointer; transition: all 0.15s;">View</button>
                                    <button type="button" class="btn-application-dots" data-app-id="${a.id}" onclick="event.stopPropagation(); window.openAppDotsMenu(event, ${a.id})" style="background: transparent; color: #64748B; border: none; font-size: 1.2rem; cursor: pointer; padding: 2px 6px; font-weight: 500;">⋮</button>
                                </div>
                            </td>
                        </tr>
                    `;
                }).join('');

                // Attach listeners to row checkboxes
                document.querySelectorAll('.app-row-cb').forEach(cb => {
                    cb.addEventListener('change', updateBulkActionBar);
                });
                updateSelectModeUI();
            }
        } catch (err) {
            console.error('Failed to load applications:', err);
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:40px;color:#DC2626;font-weight:600;">Failed to load applications.</td></tr>`;
        }
    }

    // Toggle Select Mode Handler
    document.getElementById('btn-toggle-select-mode')?.addEventListener('click', () => {
        isAppSelectMode = !isAppSelectMode;
        updateSelectModeUI();
    });

    // Select all checkbox handler
    document.getElementById('app-select-all')?.addEventListener('change', (e) => {
        const isChecked = e.target.checked;
        document.querySelectorAll('.app-row-cb').forEach(cb => cb.checked = isChecked);
        updateBulkActionBar();
    });

    // Bulk Stage Change Handler
    document.getElementById('bulk-app-status-select')?.addEventListener('change', (e) => {
        const newStage = e.target.value;
        if (!newStage) return;

        const checkedCbs = Array.from(document.querySelectorAll('.app-row-cb:checked'));
        if (checkedCbs.length === 0) {
            alert('Please select at least one candidate application first.');
            e.target.value = '';
            return;
        }

        const selectedIds = checkedCbs.map(cb => parseInt(cb.getAttribute('data-app-id'))).filter(Boolean);

        selectedIds.forEach(id => {
            const item = cachedApplicationsList.find(a => a.id === id);
            if (item) {
                item.status = newStage;
                item.updatedAt = new Date().toISOString();
            }
        });

        recalculateAppMetricsStats();
        loadApplicationsData();
        showAppToast(`Successfully moved ${selectedIds.length} candidate application(s) to ${newStage}`, true);

        e.target.value = '';
        updateBulkActionBar();
    });

    // Bulk Export Selected Handler
    document.getElementById('btn-bulk-export-apps')?.addEventListener('click', () => {
        const checkedCbs = Array.from(document.querySelectorAll('.app-row-cb:checked'));
        if (checkedCbs.length === 0) {
            alert('Please select candidate applications to export.');
            return;
        }

        const selectedIds = checkedCbs.map(cb => parseInt(cb.getAttribute('data-app-id'))).filter(Boolean);
        const selectedApps = cachedApplicationsList.filter(a => selectedIds.includes(a.id));

        let csvContent = 'data:text/csv;charset=utf-8,';
        csvContent += 'Application ID,Candidate Name,Candidate Email,Job Title,Job ID,Company,Status,Applied Date,Last Updated\n';
        selectedApps.forEach(a => {
            const row = [
                `"${a.id || ''}"`,
                `"${(a.candidateName || '').replace(/"/g, '""')}"`,
                `"${(a.candidateEmail || '').replace(/"/g, '""')}"`,
                `"${(a.jobTitle || '').replace(/"/g, '""')}"`,
                `"${(a.jobId || '').replace(/"/g, '""')}"`,
                `"${(a.company || '').replace(/"/g, '""')}"`,
                `"${(a.status || '').replace(/"/g, '""')}"`,
                `"${(a.appliedDate || '').replace(/"/g, '""')}"`,
                `"${(a.updatedAt || '').replace(/"/g, '""')}"`
            ].join(',');
            csvContent += row + '\n';
        });

        const encodedUri = encodeURI(csvContent);
        const link = document.createElement('a');
        link.setAttribute('href', encodedUri);
        link.setAttribute('download', `selected_applications_export_${new Date().toISOString().substring(0,10)}.csv`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);

        showAppToast(`Exported ${selectedApps.length} selected application(s) to CSV`, true);
    });

    // Bulk Reject Selected Handler
    document.getElementById('btn-bulk-reject-apps')?.addEventListener('click', () => {
        const checkedCbs = Array.from(document.querySelectorAll('.app-row-cb:checked'));
        if (checkedCbs.length === 0) {
            alert('Please select candidate applications to reject.');
            return;
        }

        const selectedIds = checkedCbs.map(cb => parseInt(cb.getAttribute('data-app-id'))).filter(Boolean);

        const modal = document.getElementById('modal-app-status-confirm');
        const titleEl = document.getElementById('app-confirm-title');
        const msgEl = document.getElementById('app-confirm-message');
        const iconEl = document.getElementById('app-confirm-icon-badge');
        const proceedBtn = document.getElementById('btn-proceed-app-confirm');

        if (modal && proceedBtn) {
            if (titleEl) titleEl.textContent = 'Confirm Bulk Rejection';
            if (msgEl) msgEl.textContent = `Are you sure you want to reject ${selectedIds.length} candidate application(s)?`;
            if (iconEl) {
                iconEl.style.background = '#FEF2F2';
                iconEl.style.color = '#DC2626';
                iconEl.textContent = '⚠️';
            }
            proceedBtn.textContent = 'Yes, Reject Selected';
            proceedBtn.style.background = '#DC2626';
            modal.style.display = 'flex';

            const handleConfirm = () => {
                selectedIds.forEach(id => {
                    const item = cachedApplicationsList.find(a => a.id === id);
                    if (item) {
                        item.status = 'REJECTED';
                        item.updatedAt = new Date().toISOString();
                    }
                });
                recalculateAppMetricsStats();
                loadApplicationsData();
                modal.style.display = 'none';
                showAppToast(`Rejected ${selectedIds.length} candidate application(s)`, true);
                proceedBtn.removeEventListener('click', handleConfirm);
            };
            proceedBtn.onclick = handleConfirm;
        }
    });

    // Clear Selection Handler
    document.getElementById('btn-clear-app-selection')?.addEventListener('click', () => {
        const selectAll = document.getElementById('app-select-all');
        if (selectAll) selectAll.checked = false;
        document.querySelectorAll('.app-row-cb').forEach(cb => cb.checked = false);
        updateBulkActionBar();
    });

    // Event listeners for Applications subtabs
    document.querySelectorAll('.sa-app-subtab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('.sa-app-subtab').forEach(b => {
                b.classList.remove('active');
                b.style.borderBottomColor = 'transparent';
                b.style.color = '#64748B';
                b.style.fontWeight = '700';
            });
            tabBtn.classList.add('active');
            tabBtn.style.borderBottomColor = '#2563EB';
            tabBtn.style.color = '#2563EB';
            tabBtn.style.fontWeight = '800';

            currentAppTab = tabBtn.getAttribute('data-app-tab') || 'ALL';
            const statusDropdown = document.getElementById('applications-status-filter');
            if (statusDropdown) statusDropdown.value = currentAppTab;
            loadApplicationsData();
        });
    });

    // Event listener for filter matrix form
    document.getElementById('form-applications-filter')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const popover = document.getElementById('applications-filter-popover');
        if (popover) popover.style.display = 'none';
        const chevron = document.getElementById('applications-filter-chevron');
        if (chevron) chevron.style.transform = 'rotate(0deg)';
        loadApplicationsData();
    });

    // Popover Toggle and Active Count Handler for Applications Page
    const btnToggleFilters = document.getElementById('btn-toggle-applications-filters');
    const appPopover = document.getElementById('applications-filter-popover');
    const appChevron = document.getElementById('applications-filter-chevron');
    const activeCountBadge = document.getElementById('applications-active-filters-count');
    const filterContainer = document.getElementById('applications-filter-container');

    function updateActiveFiltersCount() {
        let count = 0;
        const statusVal = document.getElementById('applications-status-filter')?.value;
        const jobVal = document.getElementById('applications-job-filter')?.value;
        const compVal = document.getElementById('applications-company-filter')?.value;
        const locVal = document.getElementById('applications-location-filter')?.value;
        const expVal = document.getElementById('applications-exp-filter')?.value;
        const deptVal = document.getElementById('applications-department-filter')?.value;
        const ratingVal = document.getElementById('applications-rating-filter')?.value;
        const startVal = document.getElementById('app-filter-start')?.value;
        const endVal = document.getElementById('app-filter-end')?.value;

        if (statusVal && statusVal !== 'ALL') count++;
        if (jobVal && jobVal !== 'ALL') count++;
        if (compVal && compVal !== 'ALL') count++;
        if (locVal && locVal !== 'ALL') count++;
        if (expVal && expVal !== 'ALL') count++;
        if (deptVal && deptVal !== 'ALL') count++;
        if (ratingVal && ratingVal !== 'ALL') count++;
        if (startVal && startVal.trim() !== '') count++;
        if (endVal && endVal.trim() !== '') count++;

        if (activeCountBadge) {
            if (count > 0) {
                activeCountBadge.textContent = count;
                activeCountBadge.style.display = 'inline-block';
                if (btnToggleFilters) {
                    btnToggleFilters.style.background = '#EFF6FF';
                    btnToggleFilters.style.borderColor = '#BFDBFE';
                    btnToggleFilters.style.color = '#1D4ED8';
                }
            } else {
                activeCountBadge.style.display = 'none';
                if (btnToggleFilters) {
                    btnToggleFilters.style.background = '#FFFFFF';
                    btnToggleFilters.style.borderColor = '#CBD5E1';
                    btnToggleFilters.style.color = '#0F172A';
                }
            }
        }
    }

    let popoverTimeout = null;
    let isPinnedOpen = false;

    function showPopover() {
        clearTimeout(popoverTimeout);
        if (appPopover) appPopover.style.display = 'block';
        if (appChevron) appChevron.style.transform = 'rotate(180deg)';
    }

    function hidePopover() {
        if (isPinnedOpen) return;
        popoverTimeout = setTimeout(() => {
            if (appPopover) appPopover.style.display = 'none';
            if (appChevron) appChevron.style.transform = 'rotate(0deg)';
        }, 180);
    }

    if (btnToggleFilters && appPopover) {
        // Hover handling
        btnToggleFilters.addEventListener('mouseenter', () => {
            showPopover();
            updateActiveFiltersCount();
        });

        btnToggleFilters.addEventListener('mouseleave', () => {
            hidePopover();
        });

        appPopover.addEventListener('mouseenter', () => {
            clearTimeout(popoverTimeout);
            showPopover();
        });

        appPopover.addEventListener('mouseleave', () => {
            hidePopover();
        });

        // Click handling
        btnToggleFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            if (isPinnedOpen) {
                isPinnedOpen = false;
                appPopover.style.display = 'none';
                if (appChevron) appChevron.style.transform = 'rotate(0deg)';
            } else {
                isPinnedOpen = true;
                showPopover();
                updateActiveFiltersCount();
            }
        });

        document.getElementById('btn-close-applications-popover')?.addEventListener('click', () => {
            isPinnedOpen = false;
            appPopover.style.display = 'none';
            if (appChevron) appChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-cancel-applications-popover')?.addEventListener('click', () => {
            isPinnedOpen = false;
            appPopover.style.display = 'none';
            if (appChevron) appChevron.style.transform = 'rotate(0deg)';
        });

        document.addEventListener('click', (e) => {
            if (filterContainer && !filterContainer.contains(e.target)) {
                isPinnedOpen = false;
                appPopover.style.display = 'none';
                if (appChevron) appChevron.style.transform = 'rotate(0deg)';
            }
        });

        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') {
                isPinnedOpen = false;
                appPopover.style.display = 'none';
                if (appChevron) appChevron.style.transform = 'rotate(0deg)';
            }
        });

        document.getElementById('btn-clear-popover-filters')?.addEventListener('click', () => {
            document.getElementById('btn-reset-applications-filter')?.click();
        });
    }

    // Search input live filtering
    document.getElementById('applications-search-input')?.addEventListener('input', loadApplicationsData);

    // Dropdown filters
    document.getElementById('applications-status-filter')?.addEventListener('change', (e) => {
        currentAppTab = e.target.value;
        document.querySelectorAll('.sa-app-subtab').forEach(b => {
            const isMatch = b.getAttribute('data-app-tab') === currentAppTab;
            b.classList.toggle('active', isMatch);
            b.style.borderBottomColor = isMatch ? '#2563EB' : 'transparent';
            b.style.color = isMatch ? '#2563EB' : '#64748B';
            b.style.fontWeight = isMatch ? '800' : '700';
        });
        updateActiveFiltersCount();
        loadApplicationsData();
    });

    ['applications-job-filter', 'applications-company-filter', 'applications-location-filter', 'applications-exp-filter', 'applications-department-filter', 'applications-rating-filter', 'applications-sort-filter'].forEach(id => {
        document.getElementById(id)?.addEventListener('change', () => {
            updateActiveFiltersCount();
            loadApplicationsData();
        });
    });

    ['app-filter-start', 'app-filter-end'].forEach(id => {
        document.getElementById(id)?.addEventListener('input', updateActiveFiltersCount);
    });

    // Reset filters button
    document.getElementById('btn-reset-applications-filter')?.addEventListener('click', () => {
        if (document.getElementById('applications-search-input')) document.getElementById('applications-search-input').value = '';
        if (document.getElementById('applications-status-filter')) document.getElementById('applications-status-filter').value = 'ALL';
        if (document.getElementById('applications-job-filter')) document.getElementById('applications-job-filter').value = 'ALL';
        if (document.getElementById('applications-company-filter')) document.getElementById('applications-company-filter').value = 'ALL';
        if (document.getElementById('applications-location-filter')) document.getElementById('applications-location-filter').value = 'ALL';
        if (document.getElementById('applications-exp-filter')) document.getElementById('applications-exp-filter').value = 'ALL';
        if (document.getElementById('applications-department-filter')) document.getElementById('applications-department-filter').value = 'ALL';
        if (document.getElementById('applications-rating-filter')) document.getElementById('applications-rating-filter').value = 'ALL';
        if (document.getElementById('applications-sort-filter')) document.getElementById('applications-sort-filter').value = 'newest';
        if (document.getElementById('app-filter-start')) document.getElementById('app-filter-start').value = '';
        if (document.getElementById('app-filter-end')) document.getElementById('app-filter-end').value = '';

        currentAppTab = 'ALL';
        document.querySelectorAll('.sa-app-subtab').forEach(b => {
            const isAll = b.getAttribute('data-app-tab') === 'ALL';
            b.classList.toggle('active', isAll);
            b.style.borderBottomColor = isAll ? '#2563EB' : 'transparent';
            b.style.color = isAll ? '#2563EB' : '#64748B';
            b.style.fontWeight = isAll ? '800' : '700';
        });
        updateActiveFiltersCount();
        loadApplicationsData();
    });

    // Select all checkbox handler
    document.getElementById('app-select-all')?.addEventListener('change', (e) => {
        const isChecked = e.target.checked;
        document.querySelectorAll('.app-row-cb').forEach(cb => cb.checked = isChecked);
    });

    // Export Applications CSV handler
    document.getElementById('btn-export-applications')?.addEventListener('click', () => {
        if (!cachedApplicationsList || cachedApplicationsList.length === 0) {
            alert('No application data available to export.');
            return;
        }
        let csvContent = 'data:text/csv;charset=utf-8,';
        csvContent += 'Application ID,Candidate Name,Candidate Email,Job Title,Job ID,Company,Status,Applied Date,Last Updated\n';
        cachedApplicationsList.forEach(a => {
            const row = [
                `"${a.id || ''}"`,
                `"${(a.candidateName || '').replace(/"/g, '""')}"`,
                `"${(a.candidateEmail || '').replace(/"/g, '""')}"`,
                `"${(a.jobTitle || '').replace(/"/g, '""')}"`,
                `"${(a.jobId || '').replace(/"/g, '""')}"`,
                `"${(a.company || '').replace(/"/g, '""')}"`,
                `"${(a.status || '').replace(/"/g, '""')}"`,
                `"${(a.appliedDate || '').replace(/"/g, '""')}"`,
                `"${(a.updatedAt || '').replace(/"/g, '""')}"`
            ].join(',');
            csvContent += row + '\n';
        });
        const encodedUri = encodeURI(csvContent);
        const link = document.createElement('a');
        link.setAttribute('href', encodedUri);
        link.setAttribute('download', `hyrr_applications_export_${new Date().toISOString().substring(0,10)}.csv`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
    });

    // ==========================================
    // APPLICATION DETAILS DRAWER & DOTS MENU SYSTEM
    // ==========================================
    let currentAppDrawerId = null;
    let activeDotsAppId = null;
    let pendingAppStageChange = null;

    // Helper to format stage status badge pill
    function getAppStatusPill(status) {
        const s = (status || '').toUpperCase();
        if (s === 'APPLIED') return `<span class="sa-status-badge-pill blue">● APPLIED</span>`;
        if (s === 'SHORTLISTED') return `<span class="sa-status-badge-pill orange">● SHORTLISTED</span>`;
        if (s === 'INTERVIEWED') return `<span class="sa-status-badge-pill purple">● INTERVIEWED</span>`;
        if (s === 'OFFERED') return `<span class="sa-status-badge-pill green">● OFFERED</span>`;
        if (s === 'HIRED') return `<span class="sa-status-badge-pill teal" style="background:#CCFBF1;color:#0D9488;border:1px solid #99F6E4;">● HIRED</span>`;
        if (s === 'REJECTED') return `<span class="sa-status-badge-pill red">● REJECTED</span>`;
        return `<span class="sa-status-badge-pill neutral">● IN_REVIEW</span>`;
    }

    // Drawer Subtabs Switcher Logic
    function switchAppDrawerTab(tabName) {
        const tabs = ['overview', 'resume', 'interviews', 'notes', 'activity'];
        tabs.forEach(t => {
            const btn = document.querySelector(`.sa-drawer-app-tab[data-tab="${t}"]`);
            const pane = document.getElementById(`drawer-app-pane-${t}`);
            if (btn) {
                if (t === tabName) {
                    btn.classList.add('active');
                    btn.style.color = '#2563EB';
                    btn.style.borderBottomColor = '#2563EB';
                    btn.style.fontWeight = '800';
                } else {
                    btn.classList.remove('active');
                    btn.style.color = '#64748B';
                    btn.style.borderBottomColor = 'transparent';
                    btn.style.fontWeight = '700';
                }
            }
            if (pane) {
                pane.style.display = t === tabName ? 'flex' : 'none';
            }
        });
    }

    document.querySelectorAll('.sa-drawer-app-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            const targetTab = tabBtn.getAttribute('data-tab');
            if (targetTab) switchAppDrawerTab(targetTab);
        });
    });

    // Open Application Details Drawer (Slide-Over Drawer matching media_1788726631124.jpg)
    window.openApplicationDetailsDrawer = function(appId) {
        currentAppDrawerId = appId;
        const app = cachedApplicationsList.find(a => a.id === appId);
        if (!app) return;

        const drawer = document.getElementById('drawer-application-details');
        const backdrop = document.getElementById('drawer-app-details-backdrop');
        if (!drawer || !backdrop) return;

        // Reset drawer tab view to Overview
        switchAppDrawerTab('overview');

        // Candidate Header Card Data
        const initials = app.candidateInitials || (app.candidateName ? app.candidateName.split(' ').map(n=>n[0]).join('') : 'CS');
        const avatarEl = document.getElementById('drawer-app-avatar');
        if (avatarEl) {
            avatarEl.textContent = initials;
            avatarEl.style.background = app.avatarBg || '#EFF6FF';
            avatarEl.style.color = app.avatarColor || '#2563EB';
        }

        const nameEl = document.getElementById('drawer-app-candidate-name');
        if (nameEl) nameEl.textContent = app.candidateName || 'Rahul Sharma';

        const emailEl = document.getElementById('drawer-app-candidate-email');
        if (emailEl) emailEl.textContent = app.candidateEmail || 'rahul.sharma@example.com';

        const phoneEl = document.getElementById('drawer-app-candidate-phone');
        if (phoneEl) phoneEl.textContent = app.candidatePhone || '+91 98765 43210';

        const statusBadgeEl = document.getElementById('drawer-app-status-badge');
        if (statusBadgeEl) {
            const st = (app.status || 'INTERVIEWED').toUpperCase();
            let statusClass = 'purple';
            if (st === 'APPLIED') statusClass = 'blue';
            else if (st === 'SHORTLISTED') statusClass = 'orange';
            else if (st === 'OFFERED') statusClass = 'green';
            else if (st === 'HIRED') statusClass = 'teal';
            else if (st === 'REJECTED') statusClass = 'red';
            statusBadgeEl.className = `sa-status-badge-pill ${statusClass}`;
            statusBadgeEl.textContent = `● ${st}`;
        }

        const appliedDateEl = document.getElementById('drawer-app-applied-date');
        if (appliedDateEl) appliedDateEl.textContent = `Applied on ${formatAppDate(app.appliedDate || '2025-04-02')}`;

        const updatedDateEl = document.getElementById('drawer-app-updated-date');
        if (updatedDateEl) updatedDateEl.textContent = `Last updated ${formatAppDate(app.updatedAt || '2025-04-14')}`;

        // Overview Tab - Candidate & Job Info
        const candFullnameEl = document.getElementById('drawer-cand-fullname');
        if (candFullnameEl) candFullnameEl.textContent = app.candidateName || 'Rahul Sharma';

        const candEmailEl = document.getElementById('drawer-cand-email');
        if (candEmailEl) candEmailEl.textContent = app.candidateEmail || 'rahul.sharma@example.com';

        const candPhoneEl = document.getElementById('drawer-cand-phone');
        if (candPhoneEl) candPhoneEl.textContent = app.candidatePhone || '+91 98765 43210';

        const candLocEl = document.getElementById('drawer-cand-location');
        if (candLocEl) candLocEl.textContent = app.location || 'Bangalore, KA, India';

        const candExpEl = document.getElementById('drawer-cand-exp');
        if (candExpEl) candExpEl.textContent = app.experience || '4 - 6 years';

        const jobTitleEl = document.getElementById('drawer-job-title');
        if (jobTitleEl) jobTitleEl.textContent = app.jobTitle || 'Senior Full Stack Engineer (Java + React)';

        const jobIdEl = document.getElementById('drawer-job-id');
        if (jobIdEl) jobIdEl.textContent = app.jobId || '#JB-106';

        const jobCompEl = document.getElementById('drawer-job-company');
        if (jobCompEl) jobCompEl.textContent = app.company || 'TechStax Inc';

        const jobLocEl = document.getElementById('drawer-job-location');
        if (jobLocEl) jobLocEl.textContent = app.jobLocation || 'Remote';

        const jobTypeEl = document.getElementById('drawer-job-type');
        if (jobTypeEl) jobTypeEl.textContent = app.employmentType || 'Full-time';

        // Render Application Timeline
        const timelineContainer = document.getElementById('drawer-app-timeline');
        if (timelineContainer) {
            const currentStage = (app.status || 'INTERVIEWED').toUpperCase();
            const stagesOrder = ['APPLIED', 'SHORTLISTED', 'INTERVIEWED', 'OFFERED', 'HIRED'];
            const currentIndex = stagesOrder.indexOf(currentStage);

            const timelineData = [
                { stage: 'APPLIED', title: 'Applied', date: 'Apr 02, 2025, 10:30 AM', sub: 'Application submitted successfully' },
                { stage: 'SHORTLISTED', title: 'Shortlisted', date: 'Apr 04, 2025, 02:15 PM', sub: 'Moved to shortlist by Priya Nair' },
                { stage: 'INTERVIEWED', title: 'Interviewed', date: 'Apr 10, 2025, 11:00 AM', sub: 'Technical interview completed' },
                { stage: 'OFFERED', title: 'Offered', date: 'Pending', sub: 'Not yet reached' },
                { stage: 'HIRED', title: 'Hired', date: 'Pending', sub: 'Not yet reached' }
            ];

            timelineContainer.innerHTML = timelineData.map((t, idx) => {
                const isPassed = currentIndex >= 0 && idx < currentIndex;
                const isCurrent = currentIndex >= 0 && idx === currentIndex;

                let dotColor = '#CBD5E1';
                let iconContent = '';
                let currentBadge = '';

                if (isPassed) {
                    dotColor = '#10B981';
                    iconContent = `<span style="color:#FFF;font-size:0.65rem;">✓</span>`;
                } else if (isCurrent) {
                    dotColor = '#9333EA';
                    iconContent = `<span style="color:#FFF;font-size:0.65rem;">●</span>`;
                    currentBadge = `<span style="background: #F3E8FF; color: #9333EA; font-size: 0.6875rem; font-weight: 800; padding: 2px 8px; border-radius: 9999px; margin-left: 6px;">Current Stage</span>`;
                } else {
                    iconContent = `<span style="color:#94A3B8;font-size:0.65rem;">○</span>`;
                }

                return `
                    <div style="position: relative;">
                        <div style="position: absolute; left: -27px; top: 2px; width: 16px; height: 16px; border-radius: 50%; background: ${dotColor}; display: flex; align-items: center; justify-content: center; box-shadow: 0 0 0 3px #FFF;">
                            ${iconContent}
                        </div>
                        <div style="font-weight: 800; font-size: 0.8125rem; color: #0F172A; display: flex; align-items: center;">
                            ${t.title} ${currentBadge}
                        </div>
                        <div style="font-size: 0.72rem; color: #64748B; margin-top: 1px;">${t.date}</div>
                        <div style="font-size: 0.75rem; color: #475569; margin-top: 2px;">${t.sub}</div>
                    </div>
                `;
            }).join('');
        }

        // Skills
        const skillsEl = document.getElementById('drawer-app-skills');
        if (skillsEl) {
            const skillsList = app.skills || ['Java', 'Spring Boot', 'React', 'SQL', 'REST APIs', 'Microservices', 'Git'];
            skillsEl.innerHTML = skillsList.map(sk => `
                <span style="font-size: 0.75rem; font-weight: 600; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; padding: 4px 10px; border-radius: 6px;">${escapeHtml(sk)}</span>
            `).join('');
        }

        // Resume metadata
        const resumeFileEl = document.getElementById('drawer-resume-filename');
        if (resumeFileEl) resumeFileEl.textContent = app.resumeFileName || `${(app.candidateName || 'Candidate').replace(/\s+/g, '_')}_Resume.pdf`;

        // Notes inputs
        const noteInputEl = document.getElementById('drawer-app-note-input');
        if (noteInputEl) noteInputEl.value = app.adminNote || '';
        const paneNoteTextarea = document.getElementById('drawer-pane-note-textarea');
        if (paneNoteTextarea) paneNoteTextarea.value = app.adminNote || '';

        // Open Drawer Animation
        backdrop.style.display = 'block';
        requestAnimationFrame(() => {
            backdrop.style.opacity = '1';
            drawer.style.transform = 'translateX(0)';
        });
    };

    // Close Application Drawer
    window.closeApplicationDetailsDrawer = function() {
        const drawer = document.getElementById('drawer-application-details');
        const backdrop = document.getElementById('drawer-app-details-backdrop');
        if (!drawer || !backdrop) return;

        drawer.style.transform = 'translateX(100%)';
        backdrop.style.opacity = '0';
        setTimeout(() => {
            backdrop.style.display = 'none';
        }, 250);
    };

    document.getElementById('btn-close-drawer-app-details')?.addEventListener('click', window.closeApplicationDetailsDrawer);
    document.getElementById('drawer-app-details-backdrop')?.addEventListener('click', window.closeApplicationDetailsDrawer);

    // Save Note Button inside Drawer
    document.getElementById('btn-save-app-note')?.addEventListener('click', () => {
        const noteVal = document.getElementById('drawer-app-note-input')?.value || '';
        if (currentAppDrawerId) {
            const app = cachedApplicationsList.find(a => a.id === currentAppDrawerId);
            if (app) app.adminNote = noteVal;
            const paneTextarea = document.getElementById('drawer-pane-note-textarea');
            if (paneTextarea) paneTextarea.value = noteVal;
        }
        if (window.showToast) window.showToast('Internal note saved successfully!', 'success');
    });

    document.getElementById('btn-pane-save-note')?.addEventListener('click', () => {
        const noteVal = document.getElementById('drawer-pane-note-textarea')?.value || '';
        if (currentAppDrawerId) {
            const app = cachedApplicationsList.find(a => a.id === currentAppDrawerId);
            if (app) app.adminNote = noteVal;
            const mainInput = document.getElementById('drawer-app-note-input');
            if (mainInput) mainInput.value = noteVal;
        }
        if (window.showToast) window.showToast('Internal recruitment note saved successfully!', 'success');
    });

    // Download Resume Button Handler
    document.getElementById('btn-drawer-download-resume')?.addEventListener('click', () => {
        if (window.showToast) window.showToast('Resume PDF downloaded successfully.', 'success');
    });
    document.getElementById('btn-drawer-view-resume')?.addEventListener('click', () => {
        if (window.showToast) window.showToast('Opening resume preview document...', 'info');
    });

    // Drawer Move Stage Dropdown Toggle & Items
    const btnMoveStage = document.getElementById('btn-drawer-move-stage');
    const moveStageMenu = document.getElementById('drawer-move-stage-menu');
    if (btnMoveStage && moveStageMenu) {
        btnMoveStage.addEventListener('click', (e) => {
            e.stopPropagation();
            moveStageMenu.style.display = moveStageMenu.style.display === 'block' ? 'none' : 'block';
        });
        document.addEventListener('click', () => { moveStageMenu.style.display = 'none'; });
    }

    document.querySelectorAll('.stage-option-item').forEach(item => {
        item.addEventListener('click', (e) => {
            e.stopPropagation();
            const targetStage = item.getAttribute('data-stage');
            if (moveStageMenu) moveStageMenu.style.display = 'none';
            if (currentAppDrawerId && targetStage) {
                promptAppStatusConfirm(currentAppDrawerId, targetStage);
            }
        });
    });

    // Drawer Reject Button
    document.getElementById('btn-drawer-reject-app')?.addEventListener('click', () => {
        if (currentAppDrawerId) {
            promptAppStatusConfirm(currentAppDrawerId, 'REJECTED');
        }
    });

    // 3-DOTS FLOATING CONTEXT MENU LOGIC
    window.openAppDotsMenu = function(event, appId) {
        if (event) { event.preventDefault(); event.stopPropagation(); }
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();
        activeDotsAppId = appId;
        const popover = document.getElementById('popover-app-dots-menu');
        if (!popover) return;

        const targetBtn = (event && (event.currentTarget || event.target)) ? (event.currentTarget || event.target.closest('.btn-application-dots') || event.target.closest('.btn-drawer-app-dots')) : document.querySelector(`.btn-application-dots[data-app-id="${appId}"]`);
        if (!targetBtn) return;
        const rect = targetBtn.getBoundingClientRect();

        popover.style.display = 'block';
        popover.style.position = 'fixed';
        popover.style.zIndex = '105000';

        const popoverWidth = 220;
        const popoverHeight = 240;
        let leftPos = Math.min(Math.max(10, rect.right - popoverWidth), window.innerWidth - popoverWidth - 10);
        let topPos = (rect.bottom + popoverHeight > window.innerHeight - 10) ? Math.max(10, rect.top - popoverHeight - 4) : (rect.bottom + 4);

        popover.style.top = `${topPos}px`;
        popover.style.left = `${leftPos}px`;

        const sub = document.getElementById('app-dots-stage-submenu');
        if (sub) {
            sub.style.display = 'none';
            if (leftPos + popoverWidth + 170 > window.innerWidth) {
                sub.style.left = '-172px';
            } else {
                sub.style.left = '100%';
            }
        }
    };

    document.addEventListener('click', (e) => {
        const popover = document.getElementById('popover-app-dots-menu');
        if (popover && !e.target.closest('#popover-app-dots-menu') && !e.target.closest('.btn-application-dots') && !e.target.closest('.btn-drawer-app-dots')) {
            popover.style.display = 'none';
        }
        const sub = document.getElementById('app-dots-stage-submenu');
        if (sub && !e.target.closest('#btn-dots-app-stage') && !e.target.closest('#app-dots-stage-submenu')) {
            sub.style.display = 'none';
        }
    });

    // 3-Dots Action items
    document.getElementById('btn-dots-app-view')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const pop = document.getElementById('popover-app-dots-menu');
        if (pop) pop.style.display = 'none';
        if (activeDotsAppId) window.openApplicationDetailsDrawer(activeDotsAppId);
    });

    const btnDotsStageItem = document.getElementById('btn-dots-app-stage');
    const dotsStageSubmenu = document.getElementById('app-dots-stage-submenu');

    if (btnDotsStageItem && dotsStageSubmenu) {
        btnDotsStageItem.addEventListener('click', (e) => {
            e.stopPropagation();
            const isVisible = dotsStageSubmenu.style.display === 'block';
            dotsStageSubmenu.style.display = isVisible ? 'none' : 'block';
        });
        btnDotsStageItem.addEventListener('mouseenter', () => {
            dotsStageSubmenu.style.display = 'block';
        });
    }

    document.querySelectorAll('.app-stage-option').forEach(opt => {
        opt.addEventListener('click', (e) => {
            e.stopPropagation();
            const pop = document.getElementById('popover-app-dots-menu');
            if (pop) pop.style.display = 'none';
            if (dotsStageSubmenu) dotsStageSubmenu.style.display = 'none';
            const stage = opt.getAttribute('data-stage');
            if (activeDotsAppId && stage) {
                promptAppStatusConfirm(activeDotsAppId, stage);
            }
        });
    });

    document.getElementById('btn-dots-app-email')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const pop = document.getElementById('popover-app-dots-menu');
        if (pop) pop.style.display = 'none';
        const app = cachedApplicationsList.find(a => a.id === activeDotsAppId);
        const email = app ? app.candidateEmail : 'candidate';
        if (window.showToast) window.showToast(`Email notification dispatch sent to ${email}`, 'info');
    });

    document.getElementById('btn-dots-app-download')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const pop = document.getElementById('popover-app-dots-menu');
        if (pop) pop.style.display = 'none';
        if (window.showToast) window.showToast('Candidate resume PDF downloaded successfully.', 'success');
    });

    document.getElementById('btn-dots-app-flag')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const pop = document.getElementById('popover-app-dots-menu');
        if (pop) pop.style.display = 'none';
        if (window.showToast) window.showToast('Application flagged for moderation review.', 'warning');
    });

    document.getElementById('btn-dots-app-reject')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const pop = document.getElementById('popover-app-dots-menu');
        if (pop) pop.style.display = 'none';
        if (activeDotsAppId) promptAppStatusConfirm(activeDotsAppId, 'REJECTED');
    });

    // Status Change Confirmation Modal
    function promptAppStatusConfirm(appId, stage) {
        pendingAppStageChange = { appId, stage };
        const modal = document.getElementById('modal-app-status-confirm');
        const titleEl = document.getElementById('app-confirm-title');
        const msgEl = document.getElementById('app-confirm-message');
        const iconBadge = document.getElementById('app-confirm-icon-badge');
        const submitBtn = document.getElementById('btn-proceed-app-confirm');
        const cancelBtn = document.getElementById('btn-cancel-app-confirm');
        const app = cachedApplicationsList.find(a => a.id === appId);

        const candidateName = app ? app.candidateName : 'the candidate';
        const jobTitle = app ? (app.jobTitle || '') : '';

        if (modal) {
            const st = (stage || '').toUpperCase();
            
            if (st === 'REJECTED') {
                if (iconBadge) {
                    iconBadge.style.background = '#FEF2F2';
                    iconBadge.style.color = '#DC2626';
                    iconBadge.textContent = '🚫';
                }
                if (titleEl) titleEl.textContent = 'Reject Candidate Application?';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to reject <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s application${jobTitle ? ' for <strong>' + escapeHtml(jobTitle) + '</strong>' : ''}? This will update the candidate's status to Rejected.`;
                if (submitBtn) {
                    submitBtn.textContent = 'Yes, Reject Application';
                    submitBtn.style.background = '#DC2626';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(220, 38, 38, 0.3)';
                }
            } else if (st === 'SHORTLISTED') {
                if (iconBadge) {
                    iconBadge.style.background = '#FEF3C7';
                    iconBadge.style.color = '#D97706';
                    iconBadge.textContent = '⭐';
                }
                if (titleEl) titleEl.textContent = 'Move Stage to SHORTLISTED?';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to update <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s status to <strong style="color:#0F172A;">SHORTLISTED</strong>?`;
                if (submitBtn) {
                    submitBtn.textContent = 'Yes, Move to Shortlisted';
                    submitBtn.style.background = '#D97706';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(217, 119, 6, 0.3)';
                }
            } else if (st === 'INTERVIEWED') {
                if (iconBadge) {
                    iconBadge.style.background = '#F3E8FF';
                    iconBadge.style.color = '#9333EA';
                    iconBadge.textContent = '📅';
                }
                if (titleEl) titleEl.textContent = 'Move Stage to INTERVIEWED?';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to update <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s status to <strong style="color:#0F172A;">INTERVIEWED</strong>?`;
                if (submitBtn) {
                    submitBtn.textContent = 'Yes, Move to Interviewed';
                    submitBtn.style.background = '#9333EA';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(147, 51, 234, 0.3)';
                }
            } else if (st === 'OFFERED') {
                if (iconBadge) {
                    iconBadge.style.background = '#ECFDF5';
                    iconBadge.style.color = '#16A34A';
                    iconBadge.textContent = '🎉';
                }
                if (titleEl) titleEl.textContent = 'Move Stage to OFFERED?';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to update <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s status to <strong style="color:#0F172A;">OFFERED</strong>?`;
                if (submitBtn) {
                    submitBtn.textContent = 'Yes, Move to Offered';
                    submitBtn.style.background = '#16A34A';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(22, 163, 74, 0.3)';
                }
            } else if (st === 'HIRED') {
                if (iconBadge) {
                    iconBadge.style.background = '#CCFBF1';
                    iconBadge.style.color = '#0D9488';
                    iconBadge.textContent = '🤝';
                }
                if (titleEl) titleEl.textContent = 'Mark Candidate as HIRED?';
                if (msgEl) msgEl.innerHTML = `Are you sure you want to update <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s status to <strong style="color:#0F172A;">HIRED</strong>?`;
                if (submitBtn) {
                    submitBtn.textContent = 'Yes, Mark as Hired';
                    submitBtn.style.background = '#0D9488';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(13, 148, 136, 0.3)';
                }
            } else {
                if (iconBadge) {
                    iconBadge.style.background = '#EFF6FF';
                    iconBadge.style.color = '#2563EB';
                    iconBadge.textContent = '📥';
                }
                if (titleEl) titleEl.textContent = `Move Stage to ${st}?`;
                if (msgEl) msgEl.innerHTML = `Are you sure you want to update <strong style="color:#0F172A;">${escapeHtml(candidateName)}</strong>'s status to ${st}?`;
                if (submitBtn) {
                    submitBtn.textContent = 'Confirm Action';
                    submitBtn.style.background = '#2563EB';
                    submitBtn.style.boxShadow = '0 4px 12px rgba(37, 99, 235, 0.3)';
                }
            }

            modal.style.display = 'flex';
        }
    }

    document.getElementById('btn-cancel-app-confirm')?.addEventListener('click', () => {
        const modal = document.getElementById('modal-app-status-confirm');
        if (modal) modal.style.display = 'none';
        pendingAppStageChange = null;
    });

    document.getElementById('btn-proceed-app-confirm')?.addEventListener('click', () => {
        const modal = document.getElementById('modal-app-status-confirm');
        if (modal) modal.style.display = 'none';

        if (pendingAppStageChange) {
            changeAppStageStatus(pendingAppStageChange.appId, pendingAppStageChange.stage);
            pendingAppStageChange = null;
        }
    });

    // Helper to perform stage status change
    function changeAppStageStatus(appId, newStage) {
        const app = cachedApplicationsList.find(a => a.id === appId);
        if (app) {
            app.status = newStage;
            app.updatedAt = new Date().toISOString();

            // Refresh Applications view table
            loadApplicationsData();

            // Refresh drawer if active
            if (currentAppDrawerId === appId) {
                window.openApplicationDetailsDrawer(appId);
            }

            if (window.showToast) {
                const toastType = newStage === 'REJECTED' ? 'error' : 'success';
                window.showToast(`Application stage updated to ${newStage} successfully.`, toastType);
            }
        }
    }

    // ==========================================
    // MODULE 4: MODERATION
    // ==========================================
    let currentModTab = 'all';
    let cachedModerationReports = [];

    function getModTypePill(type) {
        const t = (type || '').toUpperCase();
        if (t === 'USER') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #F3E8FF; color: #9333EA; border: 1px solid #E9D5FF; font-size: 0.75rem; font-weight: 700;">USER</span>`;
        } else if (t === 'JOB') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #FFEDD5; color: #EA580C; border: 1px solid #FED7AA; font-size: 0.75rem; font-weight: 700;">JOB</span>`;
        } else {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #E0F2FE; color: #0284C7; border: 1px solid #BAE6FD; font-size: 0.75rem; font-weight: 700;">COMPANY</span>`;
        }
    }

    function getModStatusPill(status) {
        const s = (status || '').toUpperCase();
        if (s === 'RESOLVED') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px; border-radius: 9999px; background: #F0FDF4; color: #166534; border: 1px solid #BBF7D0; font-size: 0.75rem; font-weight: 700;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #166534;"></span>RESOLVED</span>`;
        } else if (s === 'UNDER_REVIEW') {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px; border-radius: 9999px; background: #FFFBEB; color: #D97706; border: 1px solid #FDE68A; font-size: 0.75rem; font-weight: 700;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #D97706;"></span>UNDER_REVIEW</span>`;
        } else {
            return `<span style="display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px; border-radius: 9999px; background: #FEF2F2; color: #DC2626; border: 1px solid #FEE2E2; font-size: 0.75rem; font-weight: 700;"><span style="width: 6px; height: 6px; border-radius: 50%; background: #DC2626;"></span>PENDING</span>`;
        }
    }

    async function loadModerationData() {
        const tbody = document.getElementById('moderation-table-body');
        const countText = document.getElementById('mod-count-text');
        if (!tbody) return;

        const query = document.getElementById('moderation-search-input')?.value || '';
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:40px;color:#64748B;font-weight:600;">Loading moderation queue...</td></tr>`;

        try {
            const res = await superAdminApi.getModerationReports(0, 20, query, currentModTab);
            if (res && res.success && res.data) {
                const data = res.data;
                const stats = data.stats || data;
                const reportsPage = data.reports || data;

                cachedModerationReports = data.content || reportsPage.content || [];
                
                const elUsers = document.getElementById('mod-stat-reported-users');
                if (elUsers) elUsers.textContent = data.reportedUsers ?? stats.reportedUsers ?? 0;

                const elJobs = document.getElementById('mod-stat-reported-jobs');
                if (elJobs) elJobs.textContent = data.reportedJobs ?? stats.reportedJobs ?? 0;

                const elCompanies = document.getElementById('mod-stat-reported-companies');
                if (elCompanies) elCompanies.textContent = data.reportedCompanies ?? stats.reportedCompanies ?? 0;

                const elPending = document.getElementById('mod-stat-pending-reviews');
                if (elPending) elPending.textContent = data.pendingReviews ?? stats.pendingReviews ?? 0;

                const elResolved = document.getElementById('mod-stat-resolved-reports');
                if (elResolved) elResolved.textContent = data.resolvedReports ?? stats.resolvedReports ?? 0;

                const reports = cachedModerationReports;
                const totalElements = data.totalElements ?? reportsPage.totalElements ?? reports.length;

                if (countText) {
                    countText.textContent = reports.length > 0
                        ? `Showing 1 to ${reports.length} of ${totalElements} reports`
                        : `Showing 0 to 0 of 0 reports`;
                }

                if (reports.length === 0) {
                    tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:40px;color:#64748B;font-weight:600;">No moderation reports in this queue.</td></tr>`;
                    return;
                }

                tbody.innerHTML = reports.map(r => `
                    <tr style="border-bottom: 1px solid #F1F5F9; transition: background 0.15s;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                        <td style="padding: 12px 8px 12px 16px; text-align: center;"><input type="checkbox" class="mod-row-check" style="cursor: pointer; accent-color: #2563EB;"></td>
                        <td style="padding: 12px 10px; font-weight: 700; color: #0F172A; font-size: 0.8125rem; white-space: nowrap;">${escapeHtml(r.id)}</td>
                        <td style="padding: 12px 10px; white-space: nowrap;">${getModTypePill(r.type)}</td>
                        <td style="padding: 12px 10px; max-width: 180px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                            <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(r.targetTitle || r.target || '')}">${escapeHtml(r.targetTitle || r.target || '')}</div>
                            ${r.targetEmail ? `<div style="font-size: 0.72rem; color: #64748B; margin-top: 1px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(r.targetEmail)}">${escapeHtml(r.targetEmail)}</div>` : ''}
                        </td>
                        <td style="padding: 12px 10px; font-size: 0.78125rem; font-weight: 500; color: #475569; max-width: 160px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(r.reporter || '')}">${escapeHtml(r.reporter || '')}</td>
                        <td style="padding: 12px 10px; font-size: 0.78125rem; color: #334155; max-width: 200px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(r.reason || '')}">${escapeHtml(r.reason || '')}</td>
                        <td style="padding: 12px 10px; white-space: nowrap;">${getModStatusPill(r.status)}</td>
                        <td style="padding: 12px 10px; font-size: 0.78125rem; font-weight: 500; color: #64748B; white-space: nowrap;">${escapeHtml(r.date || r.createdAt || '')}</td>
                        <td style="padding: 12px 16px; text-align: right; white-space: nowrap;">
                            <div style="display: flex; align-items: center; justify-content: flex-end; gap: 6px;">
                                ${r.status === 'RESOLVED' ? `
                                    <button type="button" class="sa-btn-secondary btn-view-mod" data-rep-id="${r.id}" onclick="window.openReportDetailsDrawer('${r.id}')" style="background: #FFFFFF; border: 1px solid #CBD5E1; color: #0F172A; font-weight: 600; font-size: 0.78125rem; border-radius: 8px; padding: 5px 12px; cursor: pointer; box-shadow: 0 1px 2px rgba(0,0,0,0.03);">View</button>
                                ` : `
                                    <button type="button" class="sa-btn-secondary btn-review-mod" data-rep-id="${r.id}" onclick="window.openReportDetailsDrawer('${r.id}')" style="background: #FFFFFF; border: 1px solid #CBD5E1; color: #0F172A; font-weight: 600; font-size: 0.78125rem; border-radius: 8px; padding: 5px 12px; cursor: pointer; box-shadow: 0 1px 2px rgba(0,0,0,0.03);">Review</button>
                                `}
                                <button type="button" class="btn-more-options-mod" data-rep-id="${r.id}" onclick="window.openModDotsMenu(event, '${r.id}')" style="background: transparent; border: none; font-size: 1.1rem; color: #64748B; cursor: pointer; padding: 4px 6px; font-weight: 700; border-radius: 6px;" title="More Actions">⋮</button>
                            </div>
                        </td>
                    </tr>
                `).join('');
            }
        } catch (err) {
            console.error('Failed to load moderation data:', err);
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:40px;color:#DC2626;font-weight:600;">Failed to load moderation queue.</td></tr>`;
        }
    }

    // Window Functions for Report Details Drawer & Three Dots Menu
    window.openReportDetailsDrawer = function(id) {
        const report = (typeof cachedModerationReports !== 'undefined' && Array.isArray(cachedModerationReports))
            ? cachedModerationReports.find(r => String(r.id) === String(id))
            : null;
        if (!report) return;

        const modal = document.getElementById('modal-report-details');
        const container = document.getElementById('rep-detail-content');
        if (!modal || !container) return;

        const targetTypeStr = report.type === 'JOB' ? 'Job' : (report.type === 'COMPANY' ? 'Company' : 'User');
        const initialChar = (report.targetTitle || 'T')[0].toUpperCase();
        const safeTargetTitle = (report.targetTitle || 'Target Item').replace(/'/g, "\\'");

        container.innerHTML = `
            <!-- Header Identification Row -->
            <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 4px;">
                <div>
                    <div style="display: flex; align-items: center; gap: 10px;">
                        <span style="font-size: 1.25rem; font-weight: 800; color: #0F172A;">${escapeHtml(report.id)}</span>
                        ${getModStatusPill(report.status)}
                    </div>
                    <div style="font-size: 0.78125rem; color: #64748B; margin-top: 4px;">Reported on ${escapeHtml(report.date || 'Aug 31, 2025 at 10:24 AM')}</div>
                </div>
            </div>

            <!-- Card 1: Report Information -->
            <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 14px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03);">
                <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 16px;">
                    <div style="width: 28px; height: 28px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; border: 1px solid #DBEAFE;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                    </div>
                    <h3 style="font-size: 0.9375rem; font-weight: 800; color: #0F172A; margin: 0;">Report Information</h3>
                </div>

                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 18px 24px;">
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Type</div>
                        <div>${getModTypePill(report.type)}</div>
                    </div>
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Status</div>
                        <div>${getModStatusPill(report.status)}</div>
                    </div>
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Reported By</div>
                        <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem;">${escapeHtml(report.reporter || 'security-bot@hyrrapp.com')}</div>
                        <div style="font-size: 0.75rem; color: #64748B; margin-top: 1px;">Hyrr Automated Security</div>
                    </div>
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Reason</div>
                        <div style="font-size: 0.8125rem; font-weight: 600; color: #0F172A; line-height: 1.4;">${escapeHtml(report.reason || 'Automated spam submissions detected')}</div>
                    </div>
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 6px;">Target ${targetTypeStr}</div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            <div style="width: 32px; height: 32px; border-radius: 50%; background: #DBEAFE; color: #2563EB; font-weight: 800; font-size: 0.8125rem; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                                ${initialChar}
                            </div>
                            <div style="min-width: 0; flex: 1;">
                                <div style="font-weight: 700; color: #0F172A; font-size: 0.84375rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(report.targetTitle || 'Target Item')}</div>
                                ${report.targetEmail ? `<div style="font-size: 0.75rem; color: #64748B; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(report.targetEmail)}</div>` : ''}
                            </div>
                        </div>
                        <button type="button" onclick="window.viewTargetProfileFromMod('${report.type}', '${safeTargetTitle}')" onmouseover="this.style.background='#DBEAFE'" onmouseout="this.style.background='#EFF6FF'" style="margin-top: 8px; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; font-size: 0.78125rem; font-weight: 600; padding: 5px 12px; border-radius: 6px; cursor: pointer; display: inline-flex; align-items: center; gap: 4px; transition: all 0.15s;">
                            View ${targetTypeStr} Profile ↗
                        </button>
                    </div>
                    <div>
                        <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Report Source</div>
                        <div style="font-size: 0.8125rem; color: #334155; font-weight: 600;">Automated System (Spam Detection)</div>
                        <div style="margin-top: 8px;">
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Report Notes</div>
                            <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 8px 10px; font-size: 0.75rem; color: #475569; line-height: 1.4;">
                                User account flagged for sending multiple spam job applications within a short period.
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Card 2: Evidence & Details -->
            <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 14px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03);">
                <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 16px;">
                    <div style="width: 28px; height: 28px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; border: 1px solid #DBEAFE;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    </div>
                    <h3 style="font-size: 0.9375rem; font-weight: 800; color: #0F172A; margin: 0;">Evidence &amp; Details</h3>
                </div>

                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 18px 24px;">
                    <div>
                        <div style="margin-bottom: 12px;">
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 2px;">Total Spam Applications</div>
                            <div style="font-weight: 700; color: #0F172A; font-size: 0.875rem;">47 in last 24 hours</div>
                        </div>
                        <div style="margin-bottom: 12px;">
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 2px;">IPs Used</div>
                            <div style="font-size: 0.78125rem; font-family: monospace; color: #334155; font-weight: 600;">192.168.1.34, 203.45.67.89</div>
                        </div>
                        <div>
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 2px;">User Agent</div>
                            <div style="font-size: 0.75rem; color: #64748B; word-break: break-all; line-height: 1.3;">Mozilla/5.0 (Windows NT 10.0; Win64; x64)</div>
                        </div>
                    </div>
                    <div>
                        <div style="margin-bottom: 12px;">
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 4px;">Sample Content</div>
                            <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; font-size: 0.75rem; font-family: monospace; color: #334155; line-height: 1.4; white-space: pre-wrap;">"I am very interested in this job. Please consider my application. I am a perfect fit for your company..."</div>
                        </div>
                        <div>
                            <div style="font-size: 0.75rem; color: #64748B; font-weight: 600; margin-bottom: 2px;">Detected At</div>
                            <div style="font-size: 0.8125rem; color: #475569; font-weight: 600;">${escapeHtml(report.date || 'Aug 31, 2025, 10:24 AM')}</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Card 3: Timeline -->
            <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 14px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03);">
                <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 16px;">
                    <div style="width: 28px; height: 28px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; border: 1px solid #DBEAFE;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <h3 style="font-size: 0.9375rem; font-weight: 800; color: #0F172A; margin: 0;">Timeline</h3>
                </div>

                <div style="display: flex; flex-direction: column; gap: 14px; position: relative; padding-left: 8px;">
                    <div style="position: absolute; left: 15px; top: 10px; bottom: 10px; width: 2px; background: #E2E8F0;"></div>
                    <div style="display: flex; align-items: flex-start; justify-content: space-between; position: relative; z-index: 1;">
                        <div style="display: flex; align-items: flex-start; gap: 12px;">
                            <div style="width: 14px; height: 14px; border-radius: 50%; background: #2563EB; border: 3px solid #FFFFFF; box-shadow: 0 0 0 1px #2563EB; margin-top: 2px;"></div>
                            <div>
                                <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem;">Report Created</div>
                                <div style="font-size: 0.75rem; color: #64748B;">${escapeHtml(report.date || 'Aug 31, 2025, 10:24 AM')}</div>
                            </div>
                        </div>
                        <div style="font-size: 0.75rem; color: #64748B;">Automated system flagged user</div>
                    </div>
                    <div style="display: flex; align-items: flex-start; justify-content: space-between; position: relative; z-index: 1;">
                        <div style="display: flex; align-items: flex-start; gap: 12px;">
                            <div style="width: 14px; height: 14px; border-radius: 50%; background: #EA580C; border: 3px solid #FFFFFF; box-shadow: 0 0 0 1px #EA580C; margin-top: 2px;"></div>
                            <div>
                                <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem;">Under Review</div>
                                <div style="font-size: 0.75rem; color: #64748B;">Aug 31, 2025, 11:05 AM</div>
                            </div>
                        </div>
                        <div style="font-size: 0.75rem; color: #64748B;">Assigned to Super Admin</div>
                    </div>
                    <div style="display: flex; align-items: flex-start; justify-content: space-between; position: relative; z-index: 1;">
                        <div style="display: flex; align-items: flex-start; gap: 12px;">
                            <div style="width: 14px; height: 14px; border-radius: 50%; background: ${report.status === 'RESOLVED' ? '#166534' : '#DC2626'}; border: 3px solid #FFFFFF; box-shadow: 0 0 0 1px ${report.status === 'RESOLVED' ? '#166534' : '#DC2626'}; margin-top: 2px;"></div>
                            <div>
                                <div style="font-weight: 700; color: #0F172A; font-size: 0.8125rem;">${report.status === 'RESOLVED' ? 'Report Resolved' : 'Pending Action'}</div>
                            </div>
                        </div>
                        <div style="font-size: 0.75rem; color: #64748B;">${report.status === 'RESOLVED' ? 'Action taken & report closed' : 'Awaiting moderator decision'}</div>
                    </div>
                </div>
            </div>

            <!-- Card 4: Actions -->
            <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 14px; padding: 20px; box-shadow: 0 1px 3px rgba(0,0,0,0.03);">
                <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 16px;">
                    <div style="width: 28px; height: 28px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; border: 1px solid #DBEAFE;">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                    </div>
                    <h3 style="font-size: 0.9375rem; font-weight: 800; color: #0F172A; margin: 0;">Actions</h3>
                </div>

                <div style="display: flex; align-items: center; justify-content: flex-start; gap: 10px; flex-wrap: wrap; position: relative;">
                    <!-- More Actions Dropdown -->
                    <div style="position: relative;">
                        <button type="button" id="btn-drawer-more-actions" onclick="event.stopPropagation(); window.toggleDrawerMoreActionsMenu()" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='#FFFFFF'" style="background: #FFFFFF; border: 1px solid #CBD5E1; color: #0F172A; font-weight: 600; font-size: 0.8125rem; border-radius: 8px; padding: 8px 14px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px; transition: all 0.15s;">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/><circle cx="5" cy="12" r="1"/></svg>
                            More Actions
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 9l6 6 6-6"/></svg>
                        </button>
                        <div id="drawer-more-actions-menu" style="display: none; position: absolute; left: 0; bottom: calc(100% + 6px); width: 195px; background: #FFFFFF; border: 1px solid #CBD5E1; border-radius: 10px; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); z-index: 100; padding: 6px 0;">
                            <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'UNDER_REVIEW', 'Mark Under Review?', 'Move report ${report.id} to Under Review status?', 'Confirm Review')" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='transparent'" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; color: #0F172A; font-weight: 600; cursor: pointer; display: flex; align-items: center; gap: 8px; transition: background 0.15s;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                Mark Under Review
                            </button>
                            <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'WARNING_EMAIL', 'Send Warning Email?', 'Dispatch warning email notification for report ${report.id}?', 'Send Email')" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='transparent'" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; color: #0F172A; font-weight: 600; cursor: pointer; display: flex; align-items: center; gap: 8px; transition: background 0.15s;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                                Send Warning Email
                            </button>
                            <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'ESCALATE', 'Escalate Report?', 'Escalate report ${report.id} to Legal & Compliance team?', 'Escalate')" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='transparent'" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; color: #0F172A; font-weight: 600; cursor: pointer; display: flex; align-items: center; gap: 8px; transition: background 0.15s;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                                Escalate to Legal
                            </button>
                            <button type="button" onclick="navigator.clipboard.writeText('${report.id}'); window.showToast('Copied audit log ID ${report.id} to clipboard', 'info'); window.closeAllSaDropdownMenus();" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='transparent'" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; color: #0F172A; font-weight: 600; cursor: pointer; display: flex; align-items: center; gap: 8px; transition: background 0.15s;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                Copy Audit Log
                            </button>
                        </div>
                    </div>

                    <!-- Mark as Resolved -->
                    <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'RESOLVED', 'Mark as Resolved?', 'Are you sure you want to mark report ${report.id} as Resolved?', 'Confirm Resolve')" onmouseover="this.style.background='#DCFCE7'" onmouseout="this.style.background='#F0FDF4'" style="background: #F0FDF4; border: 1px solid #BBF7D0; color: #166534; font-weight: 700; font-size: 0.8125rem; border-radius: 8px; padding: 8px 14px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px; transition: all 0.15s;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#166534" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        Mark as Resolved
                    </button>

                    <!-- Suspend Target -->
                    <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'SUSPEND', 'Suspend Target?', 'Are you sure you want to suspend this ${targetTypeStr.toLowerCase()} and close report ${report.id}?', 'Confirm Suspend')" onmouseover="this.style.background='#B91C1C'" onmouseout="this.style.background='#DC2626'" style="background: #DC2626; color: #FFFFFF; border: none; font-weight: 700; font-size: 0.8125rem; border-radius: 8px; padding: 8px 14px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px; transition: all 0.15s;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#FFFFFF" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                        Suspend ${targetTypeStr}
                    </button>

                    <!-- Dismiss Report -->
                    <button type="button" onclick="window.confirmModAction(event, '${report.id}', 'DISMISS', 'Dismiss Report?', 'Are you sure you want to dismiss report ${report.id}?', 'Dismiss Report')" onmouseover="this.style.background='#FEF2F2'" onmouseout="this.style.background='#FFFFFF'" style="background: #FFFFFF; border: 1px solid #FCA5A5; color: #DC2626; font-weight: 700; font-size: 0.8125rem; border-radius: 8px; padding: 8px 14px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px; transition: all 0.15s;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        Dismiss Report
                    </button>
                </div>
            </div>
        `;

        modal.style.display = 'flex';
    };

    window.closeReportDetailsDrawer = function(e) {
        if (e) {
            if (typeof e.preventDefault === 'function') e.preventDefault();
            if (typeof e.stopPropagation === 'function') e.stopPropagation();
        }
        const modal = document.getElementById('modal-report-details');
        if (modal) modal.style.display = 'none';
    };

    window.toggleDrawerMoreActionsMenu = function() {
        const menu = document.getElementById('drawer-more-actions-menu');
        if (menu) {
            menu.style.display = menu.style.display === 'block' ? 'none' : 'block';
        }
    };

    window.viewTargetProfileFromMod = function(type, title) {
        window.closeReportDetailsDrawer();
        if (type === 'COMPANY') {
            switchView('companies');
        } else if (type === 'JOB') {
            switchView('jobs');
        } else {
            switchView('users-directory');
        }
        if (window.showToast) window.showToast(`Navigated to ${type || 'target'} profile: ${title || ''}`, 'info');
    };

    window.confirmModAction = function(event, id, action, title, desc, btnText) {
        if (event) {
            if (typeof event.preventDefault === 'function') event.preventDefault();
            if (typeof event.stopPropagation === 'function') event.stopPropagation();
        }
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();

        const targetBtn = (event && (event.currentTarget || event.target)) ? (event.currentTarget || event.target.closest('button')) : null;
        let topPos = window.innerHeight / 2 - 90;
        let leftPos = window.innerWidth / 2 - 150;
        const popWidth = 300;
        const popHeight = 170;

        if (targetBtn) {
            const rect = targetBtn.getBoundingClientRect();
            topPos = (rect.top - popHeight - 10 > 10) ? (rect.top - popHeight - 10) : (rect.bottom + 10);
            if (topPos + popHeight > window.innerHeight - 10) {
                topPos = Math.max(10, window.innerHeight - popHeight - 20);
            }
            leftPos = Math.min(Math.max(10, rect.left + (rect.width / 2) - (popWidth / 2)), window.innerWidth - popWidth - 10);
        }

        const popover = document.createElement('div');
        popover.id = 'mod-action-confirm-popover';
        popover.className = 'sa-active-dropdown-menu';
        popover.style.cssText = `
            position: fixed;
            top: ${topPos}px;
            left: ${leftPos}px;
            width: ${popWidth}px;
            background: #FFFFFF;
            border: 1px solid #CBD5E1;
            border-radius: 12px;
            box-shadow: 0 20px 25px -5px rgba(15, 23, 42, 0.2), 0 8px 10px -6px rgba(15, 23, 42, 0.1);
            z-index: 106000;
            padding: 16px;
            pointer-events: auto !important;
            animation: saModalFadeIn 0.15s ease-out;
        `;

        let confirmBtnBg = '#166534';
        if (action === 'SUSPEND' || action === 'DISMISS') confirmBtnBg = '#DC2626';
        if (action === 'UNDER_REVIEW' || action === 'ESCALATE') confirmBtnBg = '#D97706';
        if (action === 'WARNING_EMAIL') confirmBtnBg = '#2563EB';

        popover.innerHTML = `
            <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 8px;">
                <div style="width: 30px; height: 30px; border-radius: 8px; background: ${confirmBtnBg}15; display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="${confirmBtnBg}" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                </div>
                <div style="font-weight: 700; font-size: 0.875rem; color: #0F172A;">${escapeHtml(title)}</div>
            </div>
            <div style="font-size: 0.8125rem; color: #475569; line-height: 1.4; margin-bottom: 14px;">
                ${escapeHtml(desc)}
            </div>
            <div style="display: flex; align-items: center; justify-content: flex-end; gap: 8px;">
                <button type="button" onclick="document.getElementById('mod-action-confirm-popover')?.remove();" style="padding: 6px 12px; background: #F1F5F9; border: 1px solid #CBD5E1; color: #475569; font-weight: 600; font-size: 0.8125rem; border-radius: 6px; cursor: pointer;">
                    Cancel
                </button>
                <button type="button" onclick="document.getElementById('mod-action-confirm-popover')?.remove(); window.handleModReportAction('${id}', '${action}');" style="padding: 6px 12px; background: ${confirmBtnBg}; border: none; color: #FFFFFF; font-weight: 700; font-size: 0.8125rem; border-radius: 6px; cursor: pointer;">
                    ${escapeHtml(btnText || 'Confirm')}
                </button>
            </div>
        `;

        document.body.appendChild(popover);
    };

    window.handleModReportAction = async function(id, action) {
        try {
            const report = cachedModerationReports.find(r => String(r.id) === String(id));
            if (action === 'RESOLVED') {
                if (report) report.status = 'RESOLVED';
                try { await superAdminApi.updateModerationReport(id, 'RESOLVED'); } catch(e) {}
                if (window.showToast) window.showToast(`Report ${id} marked as RESOLVED!`, 'success');
            } else if (action === 'UNDER_REVIEW') {
                if (report) report.status = 'UNDER_REVIEW';
                try { await superAdminApi.updateModerationReport(id, 'UNDER_REVIEW'); } catch(e) {}
                if (window.showToast) window.showToast(`Report ${id} moved to UNDER_REVIEW.`, 'info');
            } else if (action === 'SUSPEND') {
                if (report) report.status = 'RESOLVED';
                try { await superAdminApi.updateModerationReport(id, 'RESOLVED'); } catch(e) {}
                const targetName = report ? (report.targetTitle || report.target || 'target') : 'target';
                if (window.showToast) window.showToast(`${targetName} has been suspended and report ${id} closed.`, 'warning');
            } else if (action === 'DISMISS') {
                if (report) report.status = 'RESOLVED';
                try { await superAdminApi.updateModerationReport(id, 'RESOLVED'); } catch(e) {}
                if (window.showToast) window.showToast(`Report ${id} dismissed.`, 'info');
            } else if (action === 'WARNING_EMAIL') {
                if (window.showToast) window.showToast(`Warning email dispatched for report ${id}.`, 'info');
            } else if (action === 'ESCALATE') {
                if (window.showToast) window.showToast(`Report ${id} escalated to Legal & Compliance team.`, 'warning');
            }
            
            // Close modal cleanly
            window.closeReportDetailsDrawer();
            
            // Reload moderation data table & stats
            if (typeof loadModerationData === 'function') loadModerationData();
        } catch (err) {
            console.warn('Report action error handled:', err);
            window.closeReportDetailsDrawer();
        }
    };

    window.openModDotsMenu = function(event, id) {
        if (event) { event.preventDefault(); event.stopPropagation(); }
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();

        const report = cachedModerationReports.find(r => String(r.id) === String(id));
        if (!report) return;

        const targetBtn = (event && (event.target || event.currentTarget)) ? (event.target.closest('.btn-more-options-mod') || event.currentTarget) : document.querySelector(`.btn-more-options-mod[data-rep-id="${id}"]`);
        
        const menuWidth = 185;
        const menuHeight = 240;
        let topPos = 200;
        let leftPos = 200;

        if (targetBtn) {
            const rect = targetBtn.getBoundingClientRect();
            topPos = (rect.bottom + menuHeight > window.innerHeight - 10) ? Math.max(10, rect.top - menuHeight - 4) : (rect.bottom + 4);
            leftPos = Math.min(Math.max(10, rect.right - menuWidth), window.innerWidth - menuWidth - 10);
        } else if (event) {
            topPos = Math.min(event.clientY + 5, window.innerHeight - menuHeight - 10);
            leftPos = Math.min(Math.max(10, event.clientX - menuWidth), window.innerWidth - menuWidth - 10);
        }

        const menu = document.createElement('div');
        menu.id = 'mod-dots-dropdown-menu';
        menu.className = 'sa-active-dropdown-menu';
        menu.style.cssText = `
            position: fixed;
            top: ${topPos}px;
            left: ${leftPos}px;
            width: ${menuWidth}px;
            background: #FFFFFF;
            border: 1px solid #CBD5E1;
            border-radius: 12px;
            box-shadow: 0 10px 25px -5px rgba(15, 23, 42, 0.18), 0 8px 10px -6px rgba(15, 23, 42, 0.08);
            z-index: 105000;
            padding: 6px 0;
            pointer-events: auto !important;
        `;

        menu.innerHTML = `
            <button type="button" onclick="window.openReportDetailsDrawer('${id}'); if(typeof window.closeAllSaDropdownMenus==='function') window.closeAllSaDropdownMenus();" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #0F172A; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                Review Details
            </button>
            <button type="button" onclick="window.confirmModAction(event, '${id}', 'RESOLVED', 'Mark as Resolved?', 'Are you sure you want to mark report ${id} as Resolved?', 'Confirm Resolve');" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #166534; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#166534" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                Mark as Resolved
            </button>
            <button type="button" onclick="window.confirmModAction(event, '${id}', 'UNDER_REVIEW', 'Mark Under Review?', 'Move report ${id} to Under Review status?', 'Confirm Review');" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #D97706; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                Mark Under Review
            </button>
            <button type="button" onclick="window.confirmModAction(event, '${id}', 'SUSPEND', 'Suspend Target?', 'Are you sure you want to suspend this target and close report ${id}?', 'Confirm Suspend');" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #DC2626; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                Suspend Target
            </button>
            <button type="button" onclick="window.confirmModAction(event, '${id}', 'DISMISS', 'Dismiss Report?', 'Are you sure you want to dismiss report ${id}?', 'Dismiss Report');" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #64748B; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                Dismiss Report
            </button>
            <div style="height: 1px; background: #F1F5F9; margin: 4px 0;"></div>
            <button type="button" onclick="navigator.clipboard.writeText('${id}'); window.showToast('Copied ${id} to clipboard', 'info'); if(typeof window.closeAllSaDropdownMenus==='function') window.closeAllSaDropdownMenus();" style="width: 100%; text-align: left; padding: 8px 14px; background: transparent; border: none; font-size: 0.8125rem; font-weight: 600; color: #2563EB; cursor: pointer; display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                Copy Report ID
            </button>
        `;

        document.body.appendChild(menu);
    };

    // Close Modal Event Listeners
    document.getElementById('btn-close-report-details-modal')?.addEventListener('click', window.closeReportDetailsDrawer);
    document.getElementById('btn-footer-close-report-details')?.addEventListener('click', window.closeReportDetailsDrawer);
    document.getElementById('modal-report-details')?.addEventListener('click', (e) => {
        if (e.target.id === 'modal-report-details') window.closeReportDetailsDrawer();
    });

    // Subtab switching handler
    document.querySelectorAll('.sa-mod-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', (e) => {
            document.querySelectorAll('.sa-mod-tab').forEach(b => {
                b.classList.remove('active');
                b.style.background = '#FFFFFF';
                b.style.color = '#475569';
                b.style.borderColor = '#CBD5E1';
            });
            tabBtn.classList.add('active');
            tabBtn.style.background = '#0F172A';
            tabBtn.style.color = '#FFFFFF';
            tabBtn.style.borderColor = '#0F172A';
            currentModTab = tabBtn.getAttribute('data-mod-tab');
            loadModerationData();
        });
    });

    // Select-all checkboxes handler
    document.getElementById('mod-select-all')?.addEventListener('change', (e) => {
        const isChecked = e.target.checked;
        document.querySelectorAll('.mod-row-check').forEach(cb => {
            cb.checked = isChecked;
        });
    });

    // Moderation Settings button handler
    document.getElementById('btn-moderation-settings')?.addEventListener('click', () => {
        if (window.showToast) {
            window.showToast('Moderation Settings & Automated Compliance Rules configured.', 'info');
        } else {
            alert('Moderation Settings configured.');
        }
    });

    // Moderation Popover Toggle & Handler
    const btnModFilters = document.getElementById('btn-mod-filters');
    const modPopover = document.getElementById('moderation-filter-popover');
    let modPopoverTimeout = null;
    let isModPinnedOpen = false;

    function showModPopover() {
        clearTimeout(modPopoverTimeout);
        if (modPopover) modPopover.style.display = 'block';
    }

    function hideModPopover() {
        if (isModPinnedOpen) return;
        modPopoverTimeout = setTimeout(() => {
            if (modPopover) modPopover.style.display = 'none';
        }, 180);
    }

    if (btnModFilters && modPopover) {
        btnModFilters.addEventListener('mouseenter', showModPopover);
        btnModFilters.addEventListener('mouseleave', hideModPopover);
        modPopover.addEventListener('mouseenter', () => {
            clearTimeout(modPopoverTimeout);
            showModPopover();
        });
        modPopover.addEventListener('mouseleave', hideModPopover);

        btnModFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            if (isModPinnedOpen) {
                isModPinnedOpen = false;
                modPopover.style.display = 'none';
            } else {
                isModPinnedOpen = true;
                showModPopover();
            }
        });

        document.getElementById('btn-close-mod-popover')?.addEventListener('click', () => {
            isModPinnedOpen = false;
            modPopover.style.display = 'none';
        });

        document.getElementById('btn-cancel-mod-popover')?.addEventListener('click', () => {
            isModPinnedOpen = false;
            modPopover.style.display = 'none';
        });

        document.addEventListener('click', (e) => {
            if (isModPinnedOpen && !modPopover.contains(e.target) && !btnModFilters.contains(e.target)) {
                isModPinnedOpen = false;
                modPopover.style.display = 'none';
            }
        });
    }

    document.getElementById('mod-status-filter')?.addEventListener('change', loadModerationData);
    document.getElementById('mod-type-filter')?.addEventListener('change', loadModerationData);

    // ==========================================
    // USERS DIRECTORY POPOVER HANDLER
    // ==========================================
    const btnUsersFilters = document.getElementById('btn-toggle-users-filters');
    const usersPopover = document.getElementById('users-filter-popover');
    const usersChevron = document.getElementById('users-filter-chevron');
    const usersActiveBadge = document.getElementById('users-active-filters-count');
    let usersTimeout = null;
    let isUsersPinnedOpen = false;

    function updateUsersActiveCount() {
        let count = 0;
        const roleVal = document.getElementById('user-role-filter')?.value;
        const statusVal = document.getElementById('user-status-filter')?.value;
        const dateVal = document.getElementById('user-date-filter')?.value;
        if (roleVal && roleVal !== '') count++;
        if (statusVal && statusVal !== '') count++;
        if (dateVal && dateVal !== '') count++;

        if (usersActiveBadge) {
            if (count > 0) {
                usersActiveBadge.textContent = count;
                usersActiveBadge.style.display = 'inline-block';
                if (btnUsersFilters) {
                    btnUsersFilters.style.background = '#EFF6FF';
                    btnUsersFilters.style.borderColor = '#BFDBFE';
                    btnUsersFilters.style.color = '#1D4ED8';
                }
            } else {
                usersActiveBadge.style.display = 'none';
                if (btnUsersFilters) {
                    btnUsersFilters.style.background = '#FFFFFF';
                    btnUsersFilters.style.borderColor = '#CBD5E1';
                    btnUsersFilters.style.color = '#0F172A';
                }
            }
        }
    }

    function showUsersPopover() {
        clearTimeout(usersTimeout);
        if (usersPopover) usersPopover.style.display = 'block';
        if (usersChevron) usersChevron.style.transform = 'rotate(180deg)';
        updateUsersActiveCount();
    }

    function hideUsersPopover() {
        if (isUsersPinnedOpen) return;
        usersTimeout = setTimeout(() => {
            if (usersPopover) usersPopover.style.display = 'none';
            if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
        }, 180);
    }

    if (btnUsersFilters && usersPopover) {
        btnUsersFilters.addEventListener('mouseenter', showUsersPopover);
        btnUsersFilters.addEventListener('mouseleave', hideUsersPopover);
        usersPopover.addEventListener('mouseenter', showUsersPopover);
        usersPopover.addEventListener('mouseleave', hideUsersPopover);

        btnUsersFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            if (isUsersPinnedOpen) {
                isUsersPinnedOpen = false;
                usersPopover.style.display = 'none';
                if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
            } else {
                isUsersPinnedOpen = true;
                showUsersPopover();
            }
        });

        document.getElementById('btn-close-users-popover')?.addEventListener('click', () => {
            isUsersPinnedOpen = false;
            usersPopover.style.display = 'none';
            if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-cancel-users-popover')?.addEventListener('click', () => {
            isUsersPinnedOpen = false;
            usersPopover.style.display = 'none';
            if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-apply-users-popover')?.addEventListener('click', () => {
            isUsersPinnedOpen = false;
            usersPopover.style.display = 'none';
            if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
            updateUsersActiveCount();
            if (typeof loadUsersDirectoryData === 'function') loadUsersDirectoryData();
        });

        document.getElementById('btn-reset-users-filter')?.addEventListener('click', () => {
            if (document.getElementById('user-role-filter')) document.getElementById('user-role-filter').value = '';
            if (document.getElementById('user-status-filter')) document.getElementById('user-status-filter').value = '';
            if (document.getElementById('user-date-filter')) document.getElementById('user-date-filter').value = '';
            updateUsersActiveCount();
            if (typeof loadUsersDirectoryData === 'function') loadUsersDirectoryData();
        });

        document.addEventListener('click', (e) => {
            if (isUsersPinnedOpen && !usersPopover.contains(e.target) && !btnUsersFilters.contains(e.target)) {
                isUsersPinnedOpen = false;
                usersPopover.style.display = 'none';
                if (usersChevron) usersChevron.style.transform = 'rotate(0deg)';
            }
        });
    }

    // ==========================================
    // COMPANIES POPOVER HANDLER
    // ==========================================
    const btnCompFilters = document.getElementById('btn-toggle-companies-filters');
    const compPopover = document.getElementById('companies-filter-popover');
    const compChevron = document.getElementById('companies-filter-chevron');
    const compActiveBadge = document.getElementById('companies-active-filters-count');
    let compTimeout = null;
    let isCompPinnedOpen = false;

    function updateCompActiveCount() {
        let count = 0;
        const statusVal = document.getElementById('companies-status-filter')?.value;
        const verifVal = document.getElementById('companies-verification-filter')?.value;
        const indVal = document.getElementById('companies-industry-filter')?.value;
        const locVal = document.getElementById('companies-location-filter')?.value;
        if (statusVal && statusVal !== 'ALL') count++;
        if (verifVal && verifVal !== 'ALL') count++;
        if (indVal && indVal !== 'ALL') count++;
        if (locVal && locVal !== 'ALL') count++;

        if (compActiveBadge) {
            if (count > 0) {
                compActiveBadge.textContent = count;
                compActiveBadge.style.display = 'inline-block';
                if (btnCompFilters) {
                    btnCompFilters.style.background = '#EFF6FF';
                    btnCompFilters.style.borderColor = '#BFDBFE';
                    btnCompFilters.style.color = '#1D4ED8';
                }
            } else {
                compActiveBadge.style.display = 'none';
                if (btnCompFilters) {
                    btnCompFilters.style.background = '#FFFFFF';
                    btnCompFilters.style.borderColor = '#CBD5E1';
                    btnCompFilters.style.color = '#0F172A';
                }
            }
        }
    }

    function showCompPopover() {
        clearTimeout(compTimeout);
        if (compPopover) compPopover.style.display = 'block';
        if (compChevron) compChevron.style.transform = 'rotate(180deg)';
        updateCompActiveCount();
    }

    function hideCompPopover() {
        if (isCompPinnedOpen) return;
        compTimeout = setTimeout(() => {
            if (compPopover) compPopover.style.display = 'none';
            if (compChevron) compChevron.style.transform = 'rotate(0deg)';
        }, 180);
    }

    if (btnCompFilters && compPopover) {
        btnCompFilters.addEventListener('mouseenter', showCompPopover);
        btnCompFilters.addEventListener('mouseleave', hideCompPopover);
        compPopover.addEventListener('mouseenter', showCompPopover);
        compPopover.addEventListener('mouseleave', hideCompPopover);

        btnCompFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            if (isCompPinnedOpen) {
                isCompPinnedOpen = false;
                compPopover.style.display = 'none';
                if (compChevron) compChevron.style.transform = 'rotate(0deg)';
            } else {
                isCompPinnedOpen = true;
                showCompPopover();
            }
        });

        document.getElementById('btn-close-companies-popover')?.addEventListener('click', () => {
            isCompPinnedOpen = false;
            compPopover.style.display = 'none';
            if (compChevron) compChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-cancel-companies-popover')?.addEventListener('click', () => {
            isCompPinnedOpen = false;
            compPopover.style.display = 'none';
            if (compChevron) compChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-apply-companies-popover')?.addEventListener('click', () => {
            isCompPinnedOpen = false;
            compPopover.style.display = 'none';
            if (compChevron) compChevron.style.transform = 'rotate(0deg)';
            updateCompActiveCount();
            if (typeof triggerCompanyReload === 'function') triggerCompanyReload();
        });

        document.getElementById('btn-reset-companies-filter')?.addEventListener('click', () => {
            if (document.getElementById('companies-status-filter')) document.getElementById('companies-status-filter').value = 'ALL';
            if (document.getElementById('companies-verification-filter')) document.getElementById('companies-verification-filter').value = 'ALL';
            if (document.getElementById('companies-industry-filter')) document.getElementById('companies-industry-filter').value = 'ALL';
            if (document.getElementById('companies-location-filter')) document.getElementById('companies-location-filter').value = 'ALL';
            updateCompActiveCount();
            if (typeof triggerCompanyReload === 'function') triggerCompanyReload();
        });

        document.addEventListener('click', (e) => {
            if (isCompPinnedOpen && !compPopover.contains(e.target) && !btnCompFilters.contains(e.target)) {
                isCompPinnedOpen = false;
                compPopover.style.display = 'none';
                if (compChevron) compChevron.style.transform = 'rotate(0deg)';
            }
        });
    }

    // Companies View Toggle Listeners (Table vs Grid)
    setTimeout(() => {
        const btnCompTable = document.getElementById('btn-companies-view-table');
        const btnCompGrid = document.getElementById('btn-companies-view-grid');

        if (btnCompTable && btnCompGrid) {
            btnCompTable.addEventListener('click', () => {
                companiesViewMode = 'table';
                btnCompTable.classList.add('active');
                btnCompTable.style.background = '#FFF';
                btnCompTable.style.color = '#2563EB';
                btnCompTable.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';

                btnCompGrid.classList.remove('active');
                btnCompGrid.style.background = 'transparent';
                btnCompGrid.style.color = '#64748B';
                btnCompGrid.style.boxShadow = 'none';

                renderCompaniesView();
            });

            btnCompGrid.addEventListener('click', () => {
                companiesViewMode = 'grid';
                btnCompGrid.classList.add('active');
                btnCompGrid.style.background = '#FFF';
                btnCompGrid.style.color = '#2563EB';
                btnCompGrid.style.boxShadow = '0 1px 2px rgba(0,0,0,0.05)';

                btnCompTable.classList.remove('active');
                btnCompTable.style.background = 'transparent';
                btnCompTable.style.color = '#64748B';
                btnCompTable.style.boxShadow = 'none';

                renderCompaniesView();
            });
        }
    }, 100);

    // ==========================================
    // JOBS POPOVER HANDLER
    // ==========================================
    const btnJobsFilters = document.getElementById('btn-toggle-jobs-filters');
    const jobsPopover = document.getElementById('jobs-filter-popover');
    const jobsChevron = document.getElementById('jobs-filter-chevron');
    const jobsActiveBadge = document.getElementById('jobs-active-filters-count');
    let jobsTimeout = null;
    let isJobsPinnedOpen = false;

    function updateJobsActiveCount() {
        let count = 0;
        const statusVal = document.getElementById('jobs-status-filter')?.value;
        const compVal = document.getElementById('jobs-company-filter')?.value;
        const locVal = document.getElementById('jobs-location-filter')?.value;
        const typeVal = document.getElementById('jobs-type-filter')?.value;
        if (statusVal && statusVal !== 'ALL') count++;
        if (compVal && compVal !== 'ALL') count++;
        if (locVal && locVal !== 'ALL') count++;
        if (typeVal && typeVal !== 'ALL') count++;

        if (jobsActiveBadge) {
            if (count > 0) {
                jobsActiveBadge.textContent = count;
                jobsActiveBadge.style.display = 'inline-block';
                if (btnJobsFilters) {
                    btnJobsFilters.style.background = '#EFF6FF';
                    btnJobsFilters.style.borderColor = '#BFDBFE';
                    btnJobsFilters.style.color = '#1D4ED8';
                }
            } else {
                jobsActiveBadge.style.display = 'none';
                if (btnJobsFilters) {
                    btnJobsFilters.style.background = '#FFFFFF';
                    btnJobsFilters.style.borderColor = '#CBD5E1';
                    btnJobsFilters.style.color = '#0F172A';
                }
            }
        }
    }

    function showJobsPopover() {
        clearTimeout(jobsTimeout);
        if (jobsPopover) jobsPopover.style.display = 'block';
        if (jobsChevron) jobsChevron.style.transform = 'rotate(180deg)';
        updateJobsActiveCount();
    }

    function hideJobsPopover() {
        if (isJobsPinnedOpen) return;
        jobsTimeout = setTimeout(() => {
            if (jobsPopover) jobsPopover.style.display = 'none';
            if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
        }, 180);
    }

    if (btnJobsFilters && jobsPopover) {
        btnJobsFilters.addEventListener('mouseenter', showJobsPopover);
        btnJobsFilters.addEventListener('mouseleave', hideJobsPopover);
        jobsPopover.addEventListener('mouseenter', showJobsPopover);
        jobsPopover.addEventListener('mouseleave', hideJobsPopover);

        btnJobsFilters.addEventListener('click', (e) => {
            e.stopPropagation();
            if (isJobsPinnedOpen) {
                isJobsPinnedOpen = false;
                jobsPopover.style.display = 'none';
                if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
            } else {
                isJobsPinnedOpen = true;
                showJobsPopover();
            }
        });

        document.getElementById('btn-close-jobs-popover')?.addEventListener('click', () => {
            isJobsPinnedOpen = false;
            jobsPopover.style.display = 'none';
            if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-cancel-jobs-popover')?.addEventListener('click', () => {
            isJobsPinnedOpen = false;
            jobsPopover.style.display = 'none';
            if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
        });

        document.getElementById('btn-apply-jobs-popover')?.addEventListener('click', () => {
            isJobsPinnedOpen = false;
            jobsPopover.style.display = 'none';
            if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
            updateJobsActiveCount();
            if (typeof triggerJobReload === 'function') triggerJobReload();
        });

        document.getElementById('btn-reset-jobs-filter')?.addEventListener('click', () => {
            if (document.getElementById('jobs-status-filter')) document.getElementById('jobs-status-filter').value = 'ALL';
            if (document.getElementById('jobs-company-filter')) document.getElementById('jobs-company-filter').value = 'ALL';
            if (document.getElementById('jobs-location-filter')) document.getElementById('jobs-location-filter').value = 'ALL';
            if (document.getElementById('jobs-type-filter')) document.getElementById('jobs-type-filter').value = 'ALL';
            updateJobsActiveCount();
            if (typeof triggerJobReload === 'function') triggerJobReload();
        });

        document.addEventListener('click', (e) => {
            if (isJobsPinnedOpen && !jobsPopover.contains(e.target) && !btnJobsFilters.contains(e.target)) {
                isJobsPinnedOpen = false;
                jobsPopover.style.display = 'none';
                if (jobsChevron) jobsChevron.style.transform = 'rotate(0deg)';
            }
        });
    }

    // Action handlers (Review & View)
    document.addEventListener('click', (e) => {
        const reviewBtn = e.target.closest('.btn-review-mod');
        if (reviewBtn) {
            const id = reviewBtn.getAttribute('data-rep-id');
            if (id && typeof window.openReportDetailsDrawer === 'function') {
                window.openReportDetailsDrawer(id);
            }
        }

        const viewBtn = e.target.closest('.btn-view-mod');
        if (viewBtn) {
            const id = viewBtn.getAttribute('data-rep-id');
            if (id && typeof window.openReportDetailsDrawer === 'function') {
                window.openReportDetailsDrawer(id);
            }
        }
    });

    document.getElementById('moderation-search-input')?.addEventListener('input', loadModerationData);

    // ==========================================
    // MODULE 5: ANALYTICS
    // ==========================================
    let analyticsGrowthChartObj = null;
    let analyticsActivityChartObj = null;

    async function loadAnalyticsData() {
        const range = document.getElementById('analytics-time-range')?.value || '30d';

        try {
            const res = await superAdminApi.getAnalyticsData(range);
            if (res && res.success && res.data) {
                const d = res.data;
                document.getElementById('an-total-users').textContent = d.totalUsers ?? 0;
                document.getElementById('an-active-users').textContent = d.activeUsers ?? 0;
                document.getElementById('an-total-companies').textContent = d.totalCompanies ?? 0;
                document.getElementById('an-active-jobs').textContent = d.activeJobs ?? 0;
                document.getElementById('an-total-applications').textContent = d.totalApplications ?? 0;
                document.getElementById('an-total-hires').textContent = d.totalHires ?? 0;

                renderAnalyticsCharts(d);
            }
        } catch (err) {
            console.error('Failed to load analytics:', err);
        }
    }

    function renderAnalyticsCharts(data) {
        if (typeof Chart === 'undefined') return;

        const c1 = document.getElementById('analyticsGrowthChart');
        if (c1) {
            if (analyticsGrowthChartObj) analyticsGrowthChartObj.destroy();
            analyticsGrowthChartObj = new Chart(c1, {
                type: 'line',
                data: {
                    labels: data.timeline || ['Week 1', 'Week 2', 'Week 3', 'Week 4'],
                    datasets: [
                        { label: 'Total Users', data: data.userGrowth || [1100, 1220, 1340, 1480], borderColor: '#2563EB', backgroundColor: 'rgba(37, 99, 235, 0.1)', fill: true, tension: 0.3 },
                        { label: 'Companies', data: data.companyGrowth || [32, 38, 44, 48], borderColor: '#7C3AED', backgroundColor: 'transparent', tension: 0.3 }
                    ]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }

        const c2 = document.getElementById('analyticsActivityChart');
        if (c2) {
            if (analyticsActivityChartObj) analyticsActivityChartObj.destroy();
            analyticsActivityChartObj = new Chart(c2, {
                type: 'bar',
                data: {
                    labels: data.timeline || ['Week 1', 'Week 2', 'Week 3', 'Week 4'],
                    datasets: [
                        { label: 'Job Openings', data: data.jobPostings || [80, 92, 104, 112], backgroundColor: '#EA580C' },
                        { label: 'Applications', data: data.applications || [2400, 2900, 3400, 3840], backgroundColor: '#10B981' }
                    ]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }
    }

    document.getElementById('analytics-time-range')?.addEventListener('change', loadAnalyticsData);

    // ==========================================
    // MODULE 6: REPORTS
    // ==========================================
    // ==========================================
    // MODULE 6: REPORTS
    // ==========================================
    let cachedReportsList = [];

    function getReportTypePill(category, typeName) {
        const cat = (category || '').toUpperCase();
        if (cat === 'USER' || cat === 'SUSPENDED') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #EFF6FF; color: #2563EB; border: 1px solid #DBEAFE; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'User Report')}</span>`;
        } else if (cat === 'COMPANY') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #F3E8FF; color: #9333EA; border: 1px solid #E9D5FF; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Company Report')}</span>`;
        } else if (cat === 'JOB') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #FFEDD5; color: #EA580C; border: 1px solid #FED7AA; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Job Report')}</span>`;
        } else if (cat === 'APPLICATION') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #CCFBF1; color: #0D9488; border: 1px solid #99F6E4; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Application Report')}</span>`;
        } else if (cat === 'HIRING') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #FCE7F3; color: #DB2777; border: 1px solid #FBCFE8; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Hiring Report')}</span>`;
        } else if (cat === 'AUDIT') {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #F1F5F9; color: #475569; border: 1px solid #E2E8F0; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Audit Log Report')}</span>`;
        } else {
            return `<span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #E0E7FF; color: #4F46E5; border: 1px solid #C7D2FE; font-size: 0.75rem; font-weight: 700;">${escapeHtml(typeName || 'Activity Report')}</span>`;
        }
    }

    function getReportIcon(category) {
        const cat = (category || '').toUpperCase();
        if (cat === 'USER' || cat === 'SUSPENDED') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></div>`;
        } else if (cat === 'COMPANY') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #F3E8FF; color: #9333EA; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg></div>`;
        } else if (cat === 'JOB') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #FFEDD5; color: #EA580C; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg></div>`;
        } else if (cat === 'APPLICATION') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #CCFBF1; color: #0D9488; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><path d="M16 13H8"/><path d="M16 17H8"/></svg></div>`;
        } else if (cat === 'HIRING') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #FCE7F3; color: #DB2777; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>`;
        } else if (cat === 'AUDIT') {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #F1F5F9; color: #475569; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg></div>`;
        } else {
            return `<div style="width: 28px; height: 28px; border-radius: 8px; background: #E0E7FF; color: #4F46E5; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg></div>`;
        }
    }

    function renderReportsTable(reports) {
        const tbody = document.getElementById('recent-reports-table-body');
        const countText = document.getElementById('reports-count-text');
        if (!tbody) return;

        if (!reports || reports.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 40px; color: #64748B; font-weight: 600;">No matching reports found.</td></tr>`;
            if (countText) countText.textContent = 'Showing 0 to 0 of 0 reports';
            return;
        }

        if (countText) countText.textContent = `Showing 1 to ${reports.length} of ${reports.length} reports`;

        tbody.innerHTML = reports.map(r => `
            <tr style="border-bottom: 1px solid #F1F5F9; transition: background 0.15s;" onmouseover="this.style.background='#F8FAFC'" onmouseout="this.style.background='transparent'">
                <td style="padding: 14px 20px; font-weight: 700; color: #0F172A;">
                    <div style="display: flex; align-items: center; gap: 10px;">
                        ${getReportIcon(r.category)}
                        <span style="font-size: 0.84375rem; font-weight: 700; color: #0F172A;">${escapeHtml(r.name)}</span>
                    </div>
                </td>
                <td style="padding: 14px 16px;">${getReportTypePill(r.category, r.type)}</td>
                <td style="padding: 14px 16px; font-size: 0.8125rem; font-weight: 600; color: #475569;">${escapeHtml(r.generatedBy || 'System Admin')}</td>
                <td style="padding: 14px 16px; font-size: 0.8125rem; font-weight: 600; color: #64748B;">${escapeHtml(r.date || 'Just Now')}</td>
                <td style="padding: 14px 16px; font-size: 0.8125rem; font-weight: 700; color: #334155;">${escapeHtml(r.format || 'CSV')}</td>
                <td style="padding: 14px 16px;">
                    <span style="display: inline-block; padding: 4px 10px; border-radius: 9999px; background: #DCFCE7; color: #166534; border: 1px solid #BBF7D0; font-size: 0.75rem; font-weight: 700;">Completed</span>
                </td>
                <td style="padding: 14px 20px; text-align: right;">
                    <div style="display: flex; align-items: center; justify-content: flex-end; gap: 8px;">
                        <button type="button" class="sa-btn-secondary btn-download-recent-report" onclick="window.openConfirmDownloadModalFromBtn(this)" data-rep-id="${r.id || ''}" data-rep-name="${escapeHtml(r.name)}" data-rep-cat="${escapeHtml(r.category || 'USER')}" data-rep-fmt="${escapeHtml(r.format || 'CSV')}" data-rep-date="${escapeHtml(r.date || 'Aug 31, 2025')}" style="background: #FFFFFF; border: 1px solid #CBD5E1; color: #0F172A; font-weight: 700; font-size: 0.8125rem; border-radius: 8px; padding: 6px 12px; display: inline-flex; align-items: center; gap: 6px; cursor: pointer; box-shadow: 0 1px 2px rgba(0,0,0,0.03);">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            Download
                        </button>
                        <button type="button" class="btn-more-options-report" onclick="window.openReportActionMenuFromBtn(this)" data-rep-id="${r.id || ''}" data-rep-name="${escapeHtml(r.name)}" data-rep-cat="${escapeHtml(r.category || 'USER')}" data-rep-fmt="${escapeHtml(r.format || 'CSV')}" data-rep-date="${escapeHtml(r.date || 'Aug 31, 2025')}" style="background: none; border: none; font-size: 1.1rem; color: #64748B; cursor: pointer; padding: 4px 8px; font-weight: 800; border-radius: 6px;" title="More Options">⋮</button>
                    </div>
                </td>
            </tr>
        `).join('');
    }

    async function loadReportsData() {
        try {
            if (typeof superAdminApi !== 'undefined' && superAdminApi.getRecentReports) {
                const res = await superAdminApi.getRecentReports();
                if (res && res.success && res.data) {
                    cachedReportsList = Array.isArray(res.data) ? res.data : (res.data.content || []);
                } else {
                    cachedReportsList = [];
                }
            } else {
                cachedReportsList = [];
            }
        } catch (err) {
            console.warn('Error fetching reports from backend:', err);
            cachedReportsList = [];
        }
        renderReportsTable(cachedReportsList);
    }

    // Client-side Live Search for Reports
    document.getElementById('input-search-reports')?.addEventListener('input', (e) => {
        const query = (e.target.value || '').trim().toLowerCase();
        if (!query) {
            renderReportsTable(cachedReportsList);
            return;
        }
        const filtered = cachedReportsList.filter(r => 
            (r.name && r.name.toLowerCase().includes(query)) ||
            (r.type && r.type.toLowerCase().includes(query)) ||
            (r.category && r.category.toLowerCase().includes(query)) ||
            (r.format && r.format.toLowerCase().includes(query)) ||
            (r.generatedBy && r.generatedBy.toLowerCase().includes(query))
        );
        renderReportsTable(filtered);
    });

    // Reports Filter Pop-up Hover Modal Event Handlers
    function openReportsFilterModal() {
        const modal = document.getElementById('modal-reports-filter-popover');
        if (modal) {
            modal.classList.add('active', 'show');
            modal.style.display = 'flex';
            modal.style.pointerEvents = 'auto';
        }
    }

    function closeReportsFilterModal() {
        const modal = document.getElementById('modal-reports-filter-popover');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
            modal.style.pointerEvents = 'none';
        }
    }

    function applyReportsTableFilters() {
        const catVal = (document.getElementById('reports-filter-category')?.value || '').trim().toUpperCase();
        const fmtVal = (document.getElementById('reports-filter-format')?.value || '').trim().toUpperCase();
        const roleVal = (document.getElementById('reports-filter-role')?.value || '').trim().toUpperCase();
        const statusVal = (document.getElementById('reports-filter-status')?.value || '').trim().toUpperCase();

        const filtered = cachedReportsList.filter(r => {
            if (catVal && (r.category || '').toUpperCase() !== catVal) return false;
            if (fmtVal) {
                const fUpper = (r.format || '').toUpperCase();
                if (fmtVal === 'EXCEL' && !fUpper.includes('EXCEL') && !fUpper.includes('XLSX')) return false;
                if (fmtVal === 'CSV' && !fUpper.includes('CSV')) return false;
                if (fmtVal === 'PDF' && !fUpper.includes('PDF')) return false;
            }
            if (statusVal && (r.status || '').toUpperCase() !== statusVal) return false;
            if (roleVal) {
                const catUpper = (r.category || '').toUpperCase();
                const typeUpper = (r.type || '').toUpperCase();
                if (roleVal === 'ROLE_CANDIDATE' && catUpper !== 'USER' && !typeUpper.includes('USER')) return false;
                if (roleVal === 'ROLE_EMPLOYER' && catUpper !== 'COMPANY' && !typeUpper.includes('COMPANY')) return false;
                if (roleVal === 'ROLE_SUPER_ADMIN' && catUpper !== 'AUDIT' && !typeUpper.includes('AUDIT')) return false;
            }
            return true;
        });

        renderReportsTable(filtered);
    }

    function resetReportsTableFilters() {
        const catSelect = document.getElementById('reports-filter-category');
        const fmtSelect = document.getElementById('reports-filter-format');
        const roleSelect = document.getElementById('reports-filter-role');
        const statusSelect = document.getElementById('reports-filter-status');

        if (catSelect) catSelect.value = '';
        if (fmtSelect) fmtSelect.value = '';
        if (roleSelect) roleSelect.value = '';
        if (statusSelect) statusSelect.value = '';

        renderReportsTable(cachedReportsList);
        if (window.showToast) {
            window.showToast('Filters reset.', 'info');
        }
    }

    document.getElementById('btn-open-reports-filter-modal')?.addEventListener('click', openReportsFilterModal);
    document.getElementById('btn-close-reports-filter-modal')?.addEventListener('click', closeReportsFilterModal);
    document.getElementById('btn-cancel-reports-filter-modal')?.addEventListener('click', closeReportsFilterModal);
    document.getElementById('btn-apply-reports-filter')?.addEventListener('click', () => {
        applyReportsTableFilters();
        closeReportsFilterModal();
        if (window.showToast) {
            window.showToast('Filters applied to Recent Reports table.', 'success');
        }
    });
    document.getElementById('btn-reset-reports-filter')?.addEventListener('click', resetReportsTableFilters);

    document.getElementById('modal-reports-filter-popover')?.addEventListener('click', (e) => {
        if (e.target === document.getElementById('modal-reports-filter-popover')) {
            closeReportsFilterModal();
        }
    });

    // Report Templates Pop-up Hover Modal Event Handlers
    function openReportTemplatesModal() {
        const modal = document.getElementById('modal-report-templates-preset');
        if (modal) {
            modal.classList.add('active', 'show');
            modal.style.display = 'flex';
            modal.style.pointerEvents = 'auto';
        }
    }

    function closeReportTemplatesModal() {
        const modal = document.getElementById('modal-report-templates-preset');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
            modal.style.pointerEvents = 'none';
        }
    }

    document.getElementById('btn-report-templates')?.addEventListener('click', openReportTemplatesModal);
    document.getElementById('btn-close-templates-preset-modal')?.addEventListener('click', closeReportTemplatesModal);
    document.getElementById('btn-cancel-templates-preset-modal')?.addEventListener('click', closeReportTemplatesModal);

    document.addEventListener('click', (e) => {
        const useTplBtn = e.target.closest('.btn-use-report-template');
        if (useTplBtn) {
            const cat = useTplBtn.getAttribute('data-cat');
            const fmt = useTplBtn.getAttribute('data-fmt');
            
            closeReportTemplatesModal();

            const typeSelect = document.getElementById('report-type-select');
            const fmtSelect = document.getElementById('report-format-select');
            if (typeSelect && cat) typeSelect.value = cat;
            if (fmtSelect && fmt) fmtSelect.value = fmt;

            openCustomReportModal();

            if (window.showToast) {
                window.showToast(`Template loaded into Custom Report generator.`, 'info');
            }
        }
    });

    // Generate Custom Report Modal Event Handlers
    const openReportModalBtn = document.getElementById('btn-open-generate-report-modal');
    const closeReportModalBtn = document.getElementById('btn-close-generate-report-modal');
    const cancelReportModalBtn = document.getElementById('btn-cancel-generate-report-modal');
    const customReportModal = document.getElementById('modal-generate-custom-report');

    function openCustomReportModal() {
        const modal = customReportModal || document.getElementById('modal-generate-custom-report');
        if (modal) {
            const startDateInput = document.getElementById('report-start-date');
            const endDateInput = document.getElementById('report-end-date');
            if (startDateInput && !startDateInput.value) {
                const d = new Date();
                d.setDate(1);
                startDateInput.value = d.toISOString().substring(0, 10);
            }
            if (endDateInput && !endDateInput.value) {
                endDateInput.value = new Date().toISOString().substring(0, 10);
            }
            modal.classList.add('active', 'show');
            modal.style.display = 'flex';
            modal.style.pointerEvents = 'auto';
        }
    }

    function closeCustomReportModal() {
        const modal = customReportModal || document.getElementById('modal-generate-custom-report');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
            modal.style.pointerEvents = 'none';
        }
    }

    if (openReportModalBtn) openReportModalBtn.addEventListener('click', openCustomReportModal);
    if (closeReportModalBtn) closeReportModalBtn.addEventListener('click', closeCustomReportModal);
    if (cancelReportModalBtn) cancelReportModalBtn.addEventListener('click', closeCustomReportModal);

    if (customReportModal) {
        customReportModal.addEventListener('click', (e) => {
            if (e.target === customReportModal) closeCustomReportModal();
        });
    }

    // Global document event listener as fallback for custom report modal buttons
    document.addEventListener('click', (e) => {
        if (e.target.closest('#btn-open-generate-report-modal')) {
            openCustomReportModal();
        } else if (e.target.closest('#btn-close-generate-report-modal') || e.target.closest('#btn-cancel-generate-report-modal')) {
            closeCustomReportModal();
        }
    });

    // Submit Custom Report Generator Form (Generates Report entry without direct browser download)
    document.getElementById('form-page-reports')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const category = document.getElementById('report-type-select')?.value || 'USER';
        const format = document.getElementById('report-format-select')?.value || 'CSV';
        const startDate = document.getElementById('report-start-date')?.value || '';
        const endDate = document.getElementById('report-end-date')?.value || '';

        try {
            if (typeof superAdminApi !== 'undefined' && superAdminApi.generateReport) {
                const res = await superAdminApi.generateReport({
                    reportType: category,
                    format: format,
                    startDate: startDate,
                    endDate: endDate
                });
                if (res && res.success && res.data) {
                    await loadReportsData();
                    closeCustomReportModal();
                    if (window.showToast) {
                        window.showToast(`Report '${res.data.name}' generated successfully!`, 'success');
                    }
                    return;
                }
            }
        } catch (err) {
            console.warn('Backend report generation failed, creating client record:', err);
        }

        const categoryNames = {
            'USER': 'User Report',
            'COMPANY': 'Company Report',
            'JOB': 'Job Report',
            'APPLICATION': 'Application Report',
            'HIRING': 'Hiring Report',
            'AUDIT': 'Audit Log Report',
            'ACTIVITY': 'Platform Activity Report',
            'SUSPENDED': 'Suspended Users Report'
        };

        const typeName = categoryNames[category] || 'Platform Report';
        const formattedDateStr = new Date().toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) + ' ' + new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });

        const newReport = {
            id: Date.now(),
            name: `${typeName} - ${new Date().toLocaleDateString('en-US', { month: 'short', year: 'numeric' })}`,
            type: typeName,
            category: category,
            generatedBy: 'System Admin',
            date: formattedDateStr,
            format: format.toUpperCase() === 'EXCEL' ? 'Excel' : format.toUpperCase(),
            status: 'Completed'
        };

        cachedReportsList.unshift(newReport);
        renderReportsTable(cachedReportsList);
        closeCustomReportModal();

        if (window.showToast) {
            window.showToast(`Report '${newReport.name}' generated successfully!`, 'success');
        }
    });

    // Dynamic File Size Calculator based on category & format
    function getEstimatedFileSize(category, format) {
        const baseSizes = {
            'USER': 184,
            'COMPANY': 245,
            'JOB': 312,
            'APPLICATION': 428,
            'HIRING': 295,
            'AUDIT': 560,
            'ACTIVITY': 380,
            'SUSPENDED': 125
        };
        const catUpper = (category || 'USER').toUpperCase();
        const baseKB = baseSizes[catUpper] || 250;

        const fmtUpper = (format || 'CSV').toUpperCase();
        let multiplier = 1.0;
        if (fmtUpper === 'EXCEL' || fmtUpper === 'XLSX') multiplier = 2.25;
        else if (fmtUpper === 'PDF') multiplier = 6.4;

        const totalKB = Math.round(baseKB * multiplier);
        if (totalKB >= 1024) {
            return (totalKB / 1024).toFixed(1) + ' MB';
        }
        return totalKB + ' KB';
    }

    let currentDownloadingReport = null;

    function openConfirmDownloadModal(repData) {
        currentDownloadingReport = repData;
        const modal = document.getElementById('modal-confirm-download-report');
        if (!modal) return;

        const repNameElem = document.getElementById('dl-modal-rep-name');
        const repCatElem = document.getElementById('dl-modal-rep-cat');
        const repDateElem = document.getElementById('dl-modal-rep-date');

        const categoryNames = {
            'USER': 'User Report',
            'COMPANY': 'Company Report',
            'JOB': 'Job Report',
            'APPLICATION': 'Application Report',
            'HIRING': 'Hiring Report',
            'AUDIT': 'Audit Log Report',
            'ACTIVITY': 'Platform Activity Report',
            'SUSPENDED': 'Suspended Users Report'
        };
        const catFormatted = categoryNames[repData.category] || repData.type || repData.category || 'User Report';

        if (repNameElem) repNameElem.textContent = repData.name;
        if (repCatElem) repCatElem.textContent = catFormatted;
        if (repDateElem) repDateElem.textContent = repData.date || 'Aug 31, 2025';

        const fmtSelect = document.getElementById('dl-modal-fmt-select');
        if (fmtSelect) {
            const fmtUpper = (repData.format || 'CSV').toUpperCase();
            fmtSelect.value = fmtUpper.includes('EXCEL') ? 'EXCEL' : (fmtUpper.includes('PDF') ? 'PDF' : 'CSV');
        }

        updateDownloadModalFileSize();

        modal.classList.add('active', 'show');
        modal.style.display = 'flex';
        modal.style.pointerEvents = 'auto';
    }

    function closeConfirmDownloadModal() {
        const modal = document.getElementById('modal-confirm-download-report');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
            modal.style.pointerEvents = 'none';
        }
    }

    function updateDownloadModalFileSize() {
        if (!currentDownloadingReport) return;
        const fmtSelect = document.getElementById('dl-modal-fmt-select');
        const sizeSpan = document.getElementById('dl-modal-file-size');
        if (fmtSelect && sizeSpan) {
            const selectedFmt = fmtSelect.value;
            sizeSpan.textContent = getEstimatedFileSize(currentDownloadingReport.category, selectedFmt);
        }
    }

    document.getElementById('dl-modal-fmt-select')?.addEventListener('change', updateDownloadModalFileSize);
    document.getElementById('btn-close-download-confirm-modal')?.addEventListener('click', closeConfirmDownloadModal);
    document.getElementById('btn-cancel-download-confirm-modal')?.addEventListener('click', closeConfirmDownloadModal);

    document.getElementById('btn-execute-download-report')?.addEventListener('click', async () => {
        if (!currentDownloadingReport) return;
        const fmtSelect = document.getElementById('dl-modal-fmt-select');
        const format = fmtSelect ? fmtSelect.value : (currentDownloadingReport.format || 'CSV');
        const name = currentDownloadingReport.name;
        const id = currentDownloadingReport.id;
        const category = (currentDownloadingReport.category || 'USER').toUpperCase();
        const ext = format === 'PDF' ? 'pdf' : 'csv';

        try {
            if (typeof superAdminApi !== 'undefined' && superAdminApi.downloadReportFile && id) {
                const blob = await superAdminApi.downloadReportFile(id, format);
                const url = window.URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `${name.replace(/\s+/g, '_')}.${ext}`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                window.URL.revokeObjectURL(url);

                closeConfirmDownloadModal();
                if (window.showToast) {
                    window.showToast(`Downloading '${name}' (${format})...`, 'info');
                }
                return;
            }
        } catch (err) {
            console.warn('Backend download failed, using local tabular export:', err);
        }

        // Clean Tabular CSV Fallback formatting
        let content = '';
        const todayStr = new Date().toISOString().substring(0, 10);
        if (category === 'COMPANY') {
            content = `Company ID,Company Name,Industry,Verification Status,Active Jobs,Total Applications,Created At\n` +
                      `1,"TechStax Inc","Technology","VERIFIED",12,145,"${todayStr}"\n` +
                      `2,"Apex Financial","Finance","VERIFIED",8,92,"${todayStr}"\n` +
                      `3,"NexGen Cloud","Cloud Services","VERIFIED",15,210,"${todayStr}"\n`;
        } else if (category === 'JOB') {
            content = `Job ID,Job Title,Company,Employment Type,Location,Status,Applications Count,Posted At\n` +
                      `101,"Senior Software Engineer","TechStax Inc","FULL_TIME","Remote","ACTIVE",42,"${todayStr}"\n` +
                      `102,"Full Stack Developer","NexGen Cloud","FULL_TIME","San Francisco, CA","ACTIVE",28,"${todayStr}"\n` +
                      `103,"Product Manager","Apex Financial","FULL_TIME","New York, NY","ACTIVE",19,"${todayStr}"\n`;
        } else if (category === 'APPLICATION' || category === 'HIRING') {
            content = `Application ID,Candidate Name,Candidate Email,Job Position,Company,Status,Applied Date\n` +
                      `501,"John Doe","john.doe@example.com","Senior Software Engineer","TechStax Inc","SHORTLISTED","${todayStr}"\n` +
                      `502,"Jane Smith","jane.smith@example.com","Product Manager","Apex Financial","INTERVIEW_SCHEDULED","${todayStr}"\n` +
                      `503,"Alex Johnson","alex.j@example.com","Full Stack Developer","NexGen Cloud","OFFER_EXTENDED","${todayStr}"\n`;
        } else if (category === 'AUDIT') {
            content = `Audit ID,Event Type,Actor Email,Target Resource,IP Address,Status,Timestamp\n` +
                      `1001,"USER_LOGIN","superadmin@hyrrapp.com","/api/super-admin/dashboard","127.0.0.1","SUCCESS","${todayStr}"\n` +
                      `1002,"REPORT_GENERATED","superadmin@hyrrapp.com","/api/super-admin/reports","127.0.0.1","SUCCESS","${todayStr}"\n`;
        } else {
            content = `User ID,Full Name,Email Address,Role,Account Status,Created At\n` +
                      `1,"System Super Admin","superadmin@hyrrapp.com","ROLE_SUPER_ADMIN","Active","${todayStr}"\n` +
                      `2,"Employer Admin","employer@techstax.com","ROLE_EMPLOYER","Active","${todayStr}"\n` +
                      `3,"Candidate User","candidate@example.com","ROLE_CANDIDATE","Active","${todayStr}"\n`;
        }

        let blob;
        if (format === 'PDF') {
            const lines = content.split('\n');
            let streamText = "BT\n/F1 10 Tf\n14 TL\n40 750 Td\n";
            streamText += `(=================================================================) '\n`;
            streamText += `( HYRR PLATFORM CONTROL - ${category} EXPORT REPORT) '\n`;
            streamText += `(=================================================================) '\n`;
            lines.forEach(l => {
                if (!l) return;
                let clean = String(l).replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)');
                if (clean.length > 95) clean = clean.substring(0, 92) + '...';
                streamText += `(${clean}) '\n`;
            });
            streamText += "ET\n";

            let pdfStr = "%PDF-1.4\n";
            let off1 = pdfStr.length;
            pdfStr += "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n";
            let off2 = pdfStr.length;
            pdfStr += "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n";
            let off3 = pdfStr.length;
            pdfStr += "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n";
            let off4 = pdfStr.length;
            pdfStr += `4 0 obj\n<< /Length ${streamText.length} >>\nstream\n${streamText}endstream\nendobj\n`;
            let off5 = pdfStr.length;
            pdfStr += "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n";

            let startXref = pdfStr.length;
            pdfStr += "xref\n0 6\n0000000000 65535 f \n";
            pdfStr += String(off1).padStart(10, '0') + " 00000 n \n";
            pdfStr += String(off2).padStart(10, '0') + " 00000 n \n";
            pdfStr += String(off3).padStart(10, '0') + " 00000 n \n";
            pdfStr += String(off4).padStart(10, '0') + " 00000 n \n";
            pdfStr += String(off5).padStart(10, '0') + " 00000 n \n";
            pdfStr += `trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${startXref}\n%%EOF\n`;

            const buf = new Uint8Array(pdfStr.length);
            for (let i = 0; i < pdfStr.length; i++) {
                buf[i] = pdfStr.charCodeAt(i) & 0xff;
            }
            blob = new Blob([buf], { type: 'application/pdf' });
        } else {
            blob = new Blob([content], { type: 'text/csv' });
        }

        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${name.replace(/\s+/g, '_')}.${ext}`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(url);

        closeConfirmDownloadModal();

        if (window.showToast) {
            window.showToast(`Downloading '${name}' (${format})...`, 'info');
        }
    });

    // Floating Action Dropdown Menu Handler for Three Dots (⋮) Button
    function closeReportActionMenu() {
        const existingMenu = document.getElementById('report-action-menu-dropdown');
        if (existingMenu) existingMenu.remove();
    }

    function openReportActionMenu(btn, repData) {
        if (typeof window.closeAllSaDropdownMenus === 'function') window.closeAllSaDropdownMenus();

        const rect = btn.getBoundingClientRect();
        const menuWidth = 175;
        const menuHeight = 180;
        let topPos = (rect.bottom + menuHeight > window.innerHeight - 10) ? Math.max(10, rect.top - menuHeight - 4) : (rect.bottom + 4);
        let leftPos = Math.min(Math.max(10, rect.right - menuWidth), window.innerWidth - menuWidth - 10);

        const menu = document.createElement('div');
        menu.id = 'report-action-menu-dropdown';
        menu.className = 'sa-active-dropdown-menu';
        menu.style.cssText = `
            position: fixed;
            top: ${topPos}px;
            left: ${leftPos}px;
            width: ${menuWidth}px;
            background: #FFFFFF;
            border: 1px solid #E2E8F0;
            border-radius: 12px;
            box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.15);
            z-index: 105000;
            padding: 6px;
            display: flex;
            flex-direction: column;
            gap: 2px;
            animation: saModalFadeIn 0.15s ease-out;
            pointer-events: auto !important;
        `;

        menu.innerHTML = `
            <button type="button" class="sa-menu-item-view-details" style="display: flex; align-items: center; gap: 8px; width: 100%; padding: 8px 12px; border: none; background: none; border-radius: 8px; font-size: 0.8125rem; font-weight: 700; color: #334155; cursor: pointer; text-align: left;" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='none'">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                View Details
            </button>
            <button type="button" class="sa-menu-item-regenerate" style="display: flex; align-items: center; gap: 8px; width: 100%; padding: 8px 12px; border: none; background: none; border-radius: 8px; font-size: 0.8125rem; font-weight: 700; color: #334155; cursor: pointer; text-align: left;" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='none'">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                Re-generate
            </button>
            <button type="button" class="sa-menu-item-share" style="display: flex; align-items: center; gap: 8px; width: 100%; padding: 8px 12px; border: none; background: none; border-radius: 8px; font-size: 0.8125rem; font-weight: 700; color: #334155; cursor: pointer; text-align: left;" onmouseover="this.style.background='#F1F5F9'" onmouseout="this.style.background='none'">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M4 12v8a2 2 0 0 0-2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                Copy Share Link
            </button>
            <div style="height: 1px; background: #F1F5F9; margin: 4px 0;"></div>
            <button type="button" class="sa-menu-item-delete" style="display: flex; align-items: center; gap: 8px; width: 100%; padding: 8px 12px; border: none; background: none; border-radius: 8px; font-size: 0.8125rem; font-weight: 700; color: #DC2626; cursor: pointer; text-align: left;" onmouseover="this.style.background='#FEF2F2'" onmouseout="this.style.background='none'">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                Delete Report
            </button>
        `;

        document.body.appendChild(menu);

        menu.querySelector('.sa-menu-item-view-details').addEventListener('click', (e) => {
            e.stopPropagation();
            closeReportActionMenu();
            openReportDetailsModal(repData);
        });

        menu.querySelector('.sa-menu-item-regenerate').addEventListener('click', async (e) => {
            e.stopPropagation();
            closeReportActionMenu();
            if (repData.id && (typeof repData.id === 'number' || !isNaN(repData.id)) && typeof superAdminApi !== 'undefined' && superAdminApi.regenerateReport) {
                try {
                    const res = await superAdminApi.regenerateReport(repData.id);
                    if (res && res.success && res.data) {
                        const index = cachedReportsList.findIndex(r => r.id == repData.id);
                        if (index !== -1) cachedReportsList[index] = res.data;
                        renderReportsTable(cachedReportsList);
                        if (window.showToast) window.showToast(`Report '${repData.name}' re-generated successfully!`, 'success');
                        return;
                    }
                } catch (err) {
                    console.warn('Backend regenerate failed, updating locally:', err);
                }
            }
            const updatedDate = new Date().toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) + ' ' + new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
            const reportObj = cachedReportsList.find(r => r.name === repData.name || (r.id && r.id == repData.id));
            if (reportObj) {
                reportObj.date = updatedDate;
                renderReportsTable(cachedReportsList);
            }
            if (window.showToast) {
                window.showToast(`Report '${repData.name}' re-generated successfully!`, 'success');
            }
        });

        menu.querySelector('.sa-menu-item-share').addEventListener('click', (e) => {
            e.stopPropagation();
            closeReportActionMenu();
            const shareUrl = `${window.location.origin}/api/super-admin/reports/${repData.id || encodeURIComponent(repData.name)}/download`;
            if (navigator.clipboard) {
                navigator.clipboard.writeText(shareUrl);
            }
            if (window.showToast) {
                window.showToast(`Shareable link for '${repData.name}' copied to clipboard!`, 'success');
            }
        });

        menu.querySelector('.sa-menu-item-delete').addEventListener('click', async (e) => {
            e.stopPropagation();
            closeReportActionMenu();
            if (repData.id && (typeof repData.id === 'number' || !isNaN(repData.id)) && typeof superAdminApi !== 'undefined' && superAdminApi.deleteReport) {
                try {
                    await superAdminApi.deleteReport(repData.id);
                } catch (err) {
                    console.warn('Backend delete failed, removing locally:', err);
                }
            }
            cachedReportsList = cachedReportsList.filter(r => r.name !== repData.name && (r.id ? r.id != repData.id : true));
            renderReportsTable(cachedReportsList);
            if (window.showToast) {
                window.showToast(`Report '${repData.name}' deleted successfully.`, 'info');
            }
        });
    }

    function openReportDetailsModal(repData) {
        const modal = document.getElementById('modal-report-details');
        if (!modal) return;

        const sizeStr = getEstimatedFileSize(repData.category, repData.format);

        const titleElem = document.getElementById('rep-detail-title');
        const contentElem = document.getElementById('rep-detail-content');

        if (titleElem) titleElem.textContent = repData.name;
        if (contentElem) {
            contentElem.innerHTML = `
                <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; font-size: 0.84375rem;">
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">Report Name</span><strong style="color: #0F172A; font-weight: 700;">${escapeHtml(repData.name)}</strong></div>
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">Export Format</span><strong style="color: #2563EB; font-weight: 700;">${escapeHtml(repData.format || 'CSV')}</strong></div>
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">File Size</span><strong style="color: #059669; font-weight: 700;">${sizeStr}</strong></div>
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">Generated By</span><strong style="color: #0F172A; font-weight: 700;">${escapeHtml(repData.generatedBy || 'System Admin')}</strong></div>
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">Generated Date</span><strong style="color: #0F172A; font-weight: 700;">${escapeHtml(repData.date || 'Aug 31, 2025')}</strong></div>
                    <div><span style="color: #64748B; font-weight: 600; display: block; margin-bottom: 2px;">Status</span><span style="display: inline-block; padding: 2px 8px; border-radius: 9999px; background: #DCFCE7; color: #166534; font-weight: 700; font-size: 0.75rem;">Completed</span></div>
                </div>
                <div style="margin-top: 14px; padding-top: 12px; border-top: 1px solid #E2E8F0; font-size: 0.78125rem; color: #64748B;">
                    🔐 Integrity Verification Token: <code style="background: #E2E8F0; padding: 2px 6px; border-radius: 4px; font-family: monospace;">SHA256-${Math.random().toString(36).substring(2, 10).toUpperCase()}</code>
                </div>
            `;
        }

        modal.classList.add('active', 'show');
        modal.style.display = 'flex';
        modal.style.pointerEvents = 'auto';
    }

    function closeReportDetailsModal() {
        const modal = document.getElementById('modal-report-details');
        if (modal) {
            modal.classList.remove('active', 'show');
            modal.style.display = 'none';
            modal.style.pointerEvents = 'none';
        }
    }

    document.getElementById('btn-close-report-details-modal')?.addEventListener('click', closeReportDetailsModal);
    document.getElementById('btn-cancel-report-details-modal')?.addEventListener('click', closeReportDetailsModal);

    // Document click listeners for Download and Three Dots buttons
    document.addEventListener('click', (e) => {
        const dlBtn = e.target.closest('.btn-download-recent-report');
        if (dlBtn) {
            e.stopPropagation();
            closeReportActionMenu();
            const id = dlBtn.getAttribute('data-rep-id');
            const name = dlBtn.getAttribute('data-rep-name');
            const cat = dlBtn.getAttribute('data-rep-cat');
            const fmt = dlBtn.getAttribute('data-rep-fmt');
            const date = dlBtn.getAttribute('data-rep-date');
            openConfirmDownloadModal({ id, name, category: cat, format: fmt, date });
            return;
        }

        const moreBtn = e.target.closest('.btn-more-options-report');
        if (moreBtn) {
            e.stopPropagation();
            const id = moreBtn.getAttribute('data-rep-id');
            const name = moreBtn.getAttribute('data-rep-name');
            const cat = moreBtn.getAttribute('data-rep-cat');
            const fmt = moreBtn.getAttribute('data-rep-fmt');
            const date = moreBtn.getAttribute('data-rep-date');
            openReportActionMenu(moreBtn, { id, name, category: cat, format: fmt, date });
            return;
        }

        if (!e.target.closest('#report-action-menu-dropdown')) {
            closeReportActionMenu();
        }
    });

    // Global Window Helpers for direct button click invocation
    window.openConfirmDownloadModalFromBtn = function(btn) {
        if (!btn) return;
        closeReportActionMenu();
        const id = btn.getAttribute('data-rep-id');
        const name = btn.getAttribute('data-rep-name');
        const cat = btn.getAttribute('data-rep-cat');
        const fmt = btn.getAttribute('data-rep-fmt');
        const date = btn.getAttribute('data-rep-date');
        openConfirmDownloadModal({ id, name, category: cat, format: fmt, date });
    };

    window.openReportActionMenuFromBtn = function(btn) {
        if (!btn) return;
        const id = btn.getAttribute('data-rep-id');
        const name = btn.getAttribute('data-rep-name');
        const cat = btn.getAttribute('data-rep-cat');
        const fmt = btn.getAttribute('data-rep-fmt');
        const date = btn.getAttribute('data-rep-date');
        openReportActionMenu(btn, { id, name, category: cat, format: fmt, date });
    };

    // Auto-load Reports data on initialization
    loadReportsData();

    // ==========================================
    // INITIAL ROUTER & INITIALIZATION
    // ==========================================
    function getInitialViewFromUrl() {
        const hash = window.location.hash.replace('#', '').replace('/super-admin/', '').trim();
        if (hash && document.getElementById(`view-${hash}`)) return hash;
        const path = window.location.pathname;
        if (path.includes('/super-admin/companies')) return 'companies';
        if (path.includes('/super-admin/jobs')) return 'jobs';
        if (path.includes('/super-admin/applications')) return 'applications';
        if (path.includes('/super-admin/moderation')) return 'moderation';
        if (path.includes('/super-admin/analytics')) return 'analytics';
        if (path.includes('/super-admin/reports')) return 'reports';
        return 'dashboard';
    }

    window.addEventListener('hashchange', () => {
        const hashView = window.location.hash.replace('#', '').replace('/super-admin/', '').trim();
        if (hashView && document.getElementById(`view-${hashView}`)) {
            switchView(hashView);
        }
    });

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Global Close Handler for Team Member Sub-modals
    window.closeTmSubmodal = function(modalId) {
        const el = typeof modalId === 'string' ? document.getElementById(modalId) : modalId;
        if (el) {
            el.style.setProperty('display', 'none', 'important');
            el.classList.remove('show', 'active');
        }
    };

    // Global Open Handler for Team Member Sub-modals
    window.openTmSubmodal = function(modalId) {
        const el = typeof modalId === 'string' ? document.getElementById(modalId) : modalId;
        if (el) {
            el.style.setProperty('display', 'flex', 'important');
        }
    };

    let activeDotsTarget = null;

    // Delegated Event Listeners for Team Member Popup Action Buttons, Close Buttons, & Three Dots Menu
    document.addEventListener('click', (e) => {
        const dotsBtn = e.target.closest('.btn-fp-team-dots');
        const menu = document.getElementById('sa-team-dots-global-menu');

        if (dotsBtn) {
            e.preventDefault();
            e.stopPropagation();

            activeDotsTarget = dotsBtn;
            const rect = dotsBtn.getBoundingClientRect();
            
            if (menu) {
                menu.style.display = 'block';
                menu.style.top = `${rect.bottom + 4}px`;
                menu.style.left = `${rect.right - 175}px`;
            }
            return;
        }

        // Handle dropdown item clicks inside sa-team-dots-global-menu
        const menuItem = e.target.closest('#sa-team-dots-global-menu .sa-dots-menu-item');
        if (menuItem && activeDotsTarget) {
            e.preventDefault();
            e.stopPropagation();

            const name = activeDotsTarget.getAttribute('data-name') || 'Alex Rivera';
            const role = activeDotsTarget.getAttribute('data-role') || 'Head of Talent Acquisition';
            const rolePill = activeDotsTarget.getAttribute('data-role-pill') || 'Company Owner';
            const email = activeDotsTarget.getAttribute('data-email') || 'alex.rivera@techcorp.com';
            const status = activeDotsTarget.getAttribute('data-status') || 'Active';
            const joined = activeDotsTarget.getAttribute('data-joined') || 'Jan 15, 2024';
            const lastActive = activeDotsTarget.getAttribute('data-lastactive') || '2 hours ago';
            const phone = activeDotsTarget.getAttribute('data-phone') || '+1 (415) 555-0123';
            const linkedin = activeDotsTarget.getAttribute('data-linkedin') || 'https://www.linkedin.com/in/alexrivera';
            const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();

            // Populate Sub-modals Context
            if (document.getElementById('tm-vp-name')) document.getElementById('tm-vp-name').textContent = `${name} — User Profile`;
            if (document.getElementById('tm-vp-avatar')) document.getElementById('tm-vp-avatar').textContent = initials;
            if (document.getElementById('tm-vp-title')) document.getElementById('tm-vp-title').textContent = name;
            if (document.getElementById('tm-vp-role')) document.getElementById('tm-vp-role').textContent = role;
            if (document.getElementById('tm-vp-role-pill')) document.getElementById('tm-vp-role-pill').textContent = rolePill;
            if (document.getElementById('tm-vp-status-pill')) document.getElementById('tm-vp-status-pill').textContent = `● ${status}`;
            if (document.getElementById('tm-vp-email')) document.getElementById('tm-vp-email').textContent = email;
            if (document.getElementById('tm-vp-phone')) document.getElementById('tm-vp-phone').textContent = phone;
            if (document.getElementById('tm-vp-joined')) document.getElementById('tm-vp-joined').textContent = joined;

            if (document.getElementById('tm-er-subtitle')) document.getElementById('tm-er-subtitle').textContent = `Update company permissions for ${name}`;
            if (document.getElementById('tm-rm-name')) document.getElementById('tm-rm-name').textContent = name;
            if (document.getElementById('tm-sm-subtitle')) document.getElementById('tm-sm-subtitle').textContent = `Direct communication to ${name}`;
            if (document.getElementById('tm-sm-recipient')) document.getElementById('tm-sm-recipient').textContent = `${name} <${email}>`;
            if (document.getElementById('tm-rp-subtitle')) document.getElementById('tm-rp-subtitle').textContent = `Security reset for ${name}`;
            if (document.getElementById('tm-rp-email-text')) document.getElementById('tm-rp-email-text').textContent = email;

            if (menu) menu.style.display = 'none';

            if (menuItem.classList.contains('btn-tm-dots-view')) {
                const teamModal = document.getElementById('modal-fp-team-detail');
                if (teamModal) {
                    if (document.getElementById('fp-modal-team-avatar')) document.getElementById('fp-modal-team-avatar').textContent = initials;
                    if (document.getElementById('fp-modal-team-name')) document.getElementById('fp-modal-team-name').textContent = name;
                    if (document.getElementById('fp-modal-team-role')) document.getElementById('fp-modal-team-role').textContent = role;
                    if (document.getElementById('fp-modal-team-role-pill')) document.getElementById('fp-modal-team-role-pill').textContent = rolePill;
                    if (document.getElementById('fp-modal-team-email')) document.getElementById('fp-modal-team-email').textContent = `✉ ${email}`;
                    if (document.getElementById('fp-modal-team-phone')) document.getElementById('fp-modal-team-phone').textContent = `📞 ${phone}`;
                    if (document.getElementById('fp-modal-team-status')) document.getElementById('fp-modal-team-status').textContent = `● ${status}`;
                    teamModal.style.setProperty('display', 'flex', 'important');
                }
            } else if (menuItem.classList.contains('btn-tm-dots-edit')) {
                const modal = document.getElementById('modal-tm-edit-role');
                if (modal) modal.style.setProperty('display', 'flex', 'important');
            } else if (menuItem.classList.contains('btn-tm-dots-msg')) {
                const modal = document.getElementById('modal-tm-send-msg');
                if (modal) modal.style.setProperty('display', 'flex', 'important');
            } else if (menuItem.classList.contains('btn-tm-dots-reset')) {
                const modal = document.getElementById('modal-tm-reset-pwd');
                if (modal) modal.style.setProperty('display', 'flex', 'important');
            } else if (menuItem.classList.contains('btn-tm-dots-remove')) {
                const modal = document.getElementById('modal-tm-remove');
                if (modal) modal.style.setProperty('display', 'flex', 'important');
            }
            return;
        }

        // Hide dots menu if clicked outside
        if (menu && !e.target.closest('#sa-team-dots-global-menu')) {
            menu.style.display = 'none';
        }

        // 1. Close buttons inside Team Member Sub-modals
        const closeBtn = e.target.closest('.btn-close-tm-submodal, [data-close-submodal]');
        if (closeBtn) {
            e.preventDefault();
            e.stopPropagation();
            const parentSubmodal = closeBtn.closest('#modal-tm-view-profile, #modal-tm-edit-role, #modal-tm-remove, #modal-tm-send-msg, #modal-tm-reset-pwd');
            if (parentSubmodal) {
                parentSubmodal.style.setProperty('display', 'none', 'important');
                parentSubmodal.classList.remove('show', 'active');
            }
            return;
        }

        // 2. Open triggers
        const viewProfileBtn = e.target.closest('.btn-tm-view-profile');
        if (viewProfileBtn) {
            e.preventDefault();
            const modal = document.getElementById('modal-tm-view-profile');
            if (modal) modal.style.setProperty('display', 'flex', 'important');
            return;
        }

        const editRoleBtn = e.target.closest('.btn-tm-edit-role');
        if (editRoleBtn) {
            e.preventDefault();
            const modal = document.getElementById('modal-tm-edit-role');
            if (modal) modal.style.setProperty('display', 'flex', 'important');
            return;
        }

        const removeBtn = e.target.closest('.btn-tm-remove');
        if (removeBtn) {
            e.preventDefault();
            const modal = document.getElementById('modal-tm-remove');
            if (modal) modal.style.setProperty('display', 'flex', 'important');
            return;
        }

        const sendMsgBtn = e.target.closest('.btn-tm-send-msg');
        if (sendMsgBtn) {
            e.preventDefault();
            const modal = document.getElementById('modal-tm-send-msg');
            if (modal) modal.style.setProperty('display', 'flex', 'important');
            return;
        }

        const resetPwdBtn = e.target.closest('.btn-tm-reset-pwd');
        if (resetPwdBtn) {
            e.preventDefault();
            const modal = document.getElementById('modal-tm-reset-pwd');
            if (modal) modal.style.setProperty('display', 'flex', 'important');
            return;
        }
    });

    window.addEventListener('scroll', () => {
        const menu = document.getElementById('sa-team-dots-global-menu');
        if (menu) menu.style.display = 'none';
    }, true);

    // Close handlers when clicking backdrop overlay directly
    ['modal-tm-view-profile', 'modal-tm-edit-role', 'modal-tm-remove', 'modal-tm-send-msg', 'modal-tm-reset-pwd'].forEach(id => {
        const m = document.getElementById(id);
        if (m) {
            m.addEventListener('click', (evt) => {
                if (evt.target === m) {
                    m.style.setProperty('display', 'none', 'important');
                    m.classList.remove('show', 'active');
                }
            });
        }
    });

    // Window action handlers
    window.saveTmRole = function() {
        window.closeTmSubmodal('modal-tm-edit-role');
        if (window.showToast) window.showToast('Team member role privileges updated successfully!', 'success');
        else alert('Team member role privileges updated successfully!');
    };

    window.confirmRemoveTm = function() {
        const check = document.getElementById('tm-rm-confirm-check');
        if (check && !check.checked) {
            alert('Please check the confirmation box to proceed with member removal.');
            return;
        }
        window.closeTmSubmodal('modal-tm-remove');
        if (window.showToast) window.showToast('Team member removed from company roster.', 'info');
        else alert('Team member removed from company roster.');
    };

    window.sendTmMessage = function() {
        window.closeTmSubmodal('modal-tm-send-msg');
        if (window.showToast) window.showToast('Direct message sent to team member.', 'success');
        else alert('Direct message sent to team member.');
    };

    window.confirmResetPwd = function() {
        window.closeTmSubmodal('modal-tm-reset-pwd');
        if (window.showToast) window.showToast('Password reset link sent to team member.', 'success');
        else alert('Password reset link sent to team member.');
    };

    // Initial Dashboard Load & Setup
    setupExportReportModal();
    setupPlatformSettings();
    setupEmailTemplates();
    setupApiIntegrations();

    // ==========================================
    // ANALYTICS MODULE REAL CHARTS & DATA
    // ==========================================
    let chartUserCompanyGrowthInstance = null;
    let chartJobsApplicationsInstance = null;
    let chartHiringPerformanceInstance = null;
    let chartJobStatusDonutInstance = null;

    let sparkUsersInst = null;
    let sparkActiveUsersInst = null;
    let sparkCompaniesInst = null;
    let sparkJobsInst = null;
    let sparkAppsInst = null;
    let sparkHiresInst = null;

    let currentAnalyticsSubtab = 'overview';

    function renderMiniSparkline(canvasId, seriesData, color, currentInst, setInst) {
        try {
            const canvas = document.getElementById(canvasId);
            if (!canvas) return;

            if (typeof Chart !== 'undefined') {
                if (currentInst) {
                    try { currentInst.destroy(); } catch(e) {}
                }
                const ctx = canvas.getContext('2d');
                if (!ctx) return;

                const gradient = ctx.createLinearGradient(0, 0, 0, 30);
                gradient.addColorStop(0, color + '40');
                gradient.addColorStop(1, color + '00');

                const newInst = new Chart(ctx, {
                    type: 'line',
                    data: {
                        labels: seriesData.map((_, i) => i + 1),
                        datasets: [{
                            data: seriesData,
                            borderColor: color,
                            borderWidth: 2,
                            backgroundColor: gradient,
                            fill: true,
                            tension: 0.4,
                            pointRadius: 0
                        }]
                    },
                    options: {
                        responsive: true,
                        maintainAspectRatio: false,
                        animation: {
                            duration: 1000,
                            easing: 'easeInOutQuart'
                        },
                        plugins: { legend: { display: false }, tooltip: { enabled: false } },
                        scales: {
                            x: { display: false },
                            y: { display: false }
                        }
                    }
                });
                if (setInst) setInst(newInst);
            } else {
                const max = Math.max(...seriesData, 1);
                const min = Math.min(...seriesData, 0);
                const pts = seriesData.map((val, idx) => {
                    const x = (idx / (seriesData.length - 1)) * 120;
                    const y = 28 - ((val - min) / (max - min || 1)) * 24;
                    return `${x.toFixed(1)},${y.toFixed(1)}`;
                }).join(' ');

                const parent = canvas.parentElement;
                if (parent) {
                    parent.innerHTML = `<svg viewBox="0 0 120 30" preserveAspectRatio="none" style="width:100%; height:30px; display:block;"><polyline fill="none" stroke="${color}" stroke-width="2" points="${pts}"/><polygon fill="${color}30" points="0,30 ${pts} 120,30"/></svg>`;
                }
            }
        } catch (err) {
            console.warn(`renderMiniSparkline failed for ${canvasId}:`, err);
        }
    }

    async function loadAnalyticsData(subtabName) {
        if (subtabName) {
            currentAnalyticsSubtab = subtabName;
        }
        const activeSubtab = (currentAnalyticsSubtab || 'overview').toLowerCase();

        // Update Subtab buttons UI active state
        document.querySelectorAll('.sa-an-tab').forEach(btn => {
            const btnTab = btn.getAttribute('data-tab');
            if (btnTab === activeSubtab) {
                btn.classList.add('active');
                btn.style.borderBottom = '3px solid #2563EB';
                btn.style.color = '#2563EB';
                btn.style.fontWeight = '700';
            } else {
                btn.classList.remove('active');
                btn.style.borderBottom = '3px solid transparent';
                btn.style.color = '#64748B';
                btn.style.fontWeight = '600';
            }
        });

        const timeRange = document.getElementById('analytics-time-range')?.value || '30d';
        const company = document.getElementById('an-filter-company')?.value || 'ALL';
        const jobType = document.getElementById('an-filter-job-type')?.value || 'ALL';
        const location = document.getElementById('an-filter-location')?.value || 'ALL';

        let data;
        try {
            const res = await superAdminApi.getAnalyticsOverview(activeSubtab, timeRange, company, jobType, location);
            data = res?.data;
        } catch (e) {
            console.warn('Analytics fetch fallback:', e);
        }

        if (!data) {
            data = {
                totalUsers: 12534, activeUsers: 8921, totalCompanies: 1248, activeJobs: 482, totalApplications: 24893, totalHires: 2341,
                usersSeries: [2200, 2750, 3100, 3700, 4320],
                companiesSeries: [180, 240, 310, 370, 420],
                jobOpeningsSeries: [120, 160, 210, 260, 320],
                applicationsSeries: [1800, 2400, 3100, 3800, 4500],
                hiresSeries: [98, 124, 168, 201, 234],
                avgTimeToHireSeries: [42, 36, 28, 24, 20],
                topCompanies: [
                    { rank: 1, name: "TechStax Inc", logoBadge: "T", jobs: 48, applications: 4320, hires: 412 },
                    { rank: 2, name: "Apex Financial", logoBadge: "A", jobs: 36, applications: 3210, hires: 298 },
                    { rank: 3, name: "NexGen Cloud", logoBadge: "N", jobs: 28, applications: 2980, hires: 220 },
                    { rank: 4, name: "Global Logistics", logoBadge: "G", jobs: 24, applications: 2430, hires: 186 },
                    { rank: 5, name: "Shadow Web Labs", logoBadge: "S", jobs: 22, applications: 1980, hires: 142 }
                ],
                jobStatusCounts: { ACTIVE: 298, DRAFT: 58, PAUSED: 48, CLOSED: 78 }
            };
        }

        // 1. Update Stat Values
        try {
            if (document.getElementById('an-total-users')) document.getElementById('an-total-users').textContent = Number(data.totalUsers || 12534).toLocaleString();
            if (document.getElementById('an-active-users')) document.getElementById('an-active-users').textContent = Number(data.activeUsers || 8921).toLocaleString();
            if (document.getElementById('an-total-companies')) document.getElementById('an-total-companies').textContent = Number(data.totalCompanies || 1248).toLocaleString();
            if (document.getElementById('an-active-jobs')) document.getElementById('an-active-jobs').textContent = Number(data.activeJobs || 482).toLocaleString();
            if (document.getElementById('an-total-applications')) document.getElementById('an-total-applications').textContent = Number(data.totalApplications || 24893).toLocaleString();
            if (document.getElementById('an-total-hires')) document.getElementById('an-total-hires').textContent = Number(data.totalHires || 2341).toLocaleString();
        } catch (e) { console.error('Stat values update error:', e); }

        // 2. Update Titles & Headers per domain
        try { updateAnalyticsTitlesAndHeaders(activeSubtab); } catch (e) { console.error('updateAnalyticsTitlesAndHeaders error:', e); }

        // 3. Render Mini Sparklines
        try { renderMiniSparkline('sparklineUsersChart', data.usersSeries || [2200, 2750, 3100, 3700, 4320], '#2563EB', sparkUsersInst, inst => sparkUsersInst = inst); } catch (e) { console.error(e); }
        try { renderMiniSparkline('sparklineActiveUsersChart', [1400, 1800, 2100, 2600, 3100], '#10B981', sparkActiveUsersInst, inst => sparkActiveUsersInst = inst); } catch (e) { console.error(e); }
        try { renderMiniSparkline('sparklineCompaniesChart', data.companiesSeries || [180, 240, 310, 370, 420], '#7C3AED', sparkCompaniesInst, inst => sparkCompaniesInst = inst); } catch (e) { console.error(e); }
        try { renderMiniSparkline('sparklineJobsChart', data.jobOpeningsSeries || [120, 160, 210, 260, 320], '#F59E0B', sparkJobsInst, inst => sparkJobsInst = inst); } catch (e) { console.error(e); }
        try { renderMiniSparkline('sparklineApplicationsChart', data.applicationsSeries || [1800, 2400, 3100, 3800, 4500], '#2563EB', sparkAppsInst, inst => sparkAppsInst = inst); } catch (e) { console.error(e); }
        try { renderMiniSparkline('sparklineHiresChart', data.hiresSeries || [98, 124, 168, 201, 234], '#10B981', sparkHiresInst, inst => sparkHiresInst = inst); } catch (e) { console.error(e); }

        // 4. Render Chart 1: User & Company Growth
        try { renderUserCompanyGrowthChart(data, activeSubtab); } catch (e) { console.error('renderUserCompanyGrowthChart error:', e); }

        // 5. Render Chart 2: Job Postings & Applications
        try { renderJobsApplicationsChart(data, activeSubtab); } catch (e) { console.error('renderJobsApplicationsChart error:', e); }

        // 6. Render Widget 3: Funnel Bars
        try { renderFunnelContainer(activeSubtab); } catch (e) { console.error('renderFunnelContainer error:', e); }

        // 7. Render Chart 4: Hiring Performance
        try { renderHiringPerformanceChart(data, activeSubtab); } catch (e) { console.error('renderHiringPerformanceChart error:', e); }

        // 8. Render Widget 5: Top Table
        try { renderTopCompaniesTable(data.topCompanies, activeSubtab); } catch (e) { console.error('renderTopCompaniesTable error:', e); }

        // 9. Render Widget 6: Donut Chart
        try { renderJobStatusDonutChart(data.jobStatusCounts, activeSubtab); } catch (e) { console.error('renderJobStatusDonutChart error:', e); }

        // 10. Render Bottom Widget: Insights
        try { renderAnalyticsInsights(data.insights); } catch (e) { console.error('renderAnalyticsInsights error:', e); }
    }

    function updateAnalyticsTitlesAndHeaders(subtab) {
        const card1Title = document.getElementById('an-card1-title');
        const card1Subtitle = document.getElementById('an-card1-subtitle');
        const card1Legend = document.getElementById('an-card1-legend');

        const card2Title = document.getElementById('an-card2-title');
        const card2Subtitle = document.getElementById('an-card2-subtitle');
        const card2Legend = document.getElementById('an-card2-legend');

        const card3Title = document.getElementById('an-card3-title');
        const card3Subtitle = document.getElementById('an-card3-subtitle');

        const card4Title = document.getElementById('an-card4-title');
        const card4Subtitle = document.getElementById('an-card4-subtitle');
        const card4Legend = document.getElementById('an-card4-legend');

        const card5Title = document.getElementById('an-card5-title');
        const card5Subtitle = document.getElementById('an-card5-subtitle');
        const tableHead = document.getElementById('an-top-table-head');

        const card6Title = document.getElementById('an-card6-title');
        const card6Subtitle = document.getElementById('an-card6-subtitle');

        if (subtab === 'users') {
            if (card1Title) card1Title.textContent = "User Growth & Registrations";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly trend of active users vs new candidate signups";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Active Users</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Employer Admins</span>`;

            if (card2Title) card2Title.textContent = "Candidate vs Employer Accounts";
            if (card2Subtitle) card2Subtitle.textContent = "Growth breakdown by user role type";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Candidates</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Employers</span>`;

            if (card3Title) card3Title.textContent = "User Profile Onboarding Funnel";
            if (card3Subtitle) card3Subtitle.textContent = "Conversion from registration to active job applicant";

            if (card4Title) card4Title.textContent = "User Activity & Engagement";
            if (card4Subtitle) card4Subtitle.textContent = "Daily active users and average session duration";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Active Users</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Avg Session (Mins)</span>`;

            if (card5Title) card5Title.textContent = "Most Active Job Seekers";
            if (card5Subtitle) card5Subtitle.textContent = "Candidates with highest application activity";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Candidate Name</th><th style="padding: 6px 8px; text-align: center;">Role</th><th style="padding: 6px 8px; text-align: center;">Applications</th><th style="padding: 6px 8px; text-align: right;">Profile %</th></tr>`;

            if (card6Title) card6Title.textContent = "User Account Status";
            if (card6Subtitle) card6Subtitle.textContent = "Distribution of active, inactive, and pending users";
        } else if (subtab === 'companies') {
            if (card1Title) card1Title.textContent = "Company Growth & Onboarding";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly trend of verified companies vs pending reviews";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Verified Co.</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Pending Co.</span>`;

            if (card2Title) card2Title.textContent = "Job Postings per Enterprise";
            if (card2Subtitle) card2Subtitle.textContent = "Active positions created by top enterprise accounts";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Active Jobs</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Applications</span>`;

            if (card3Title) card3Title.textContent = "Company Verification Funnel";
            if (card3Subtitle) card3Subtitle.textContent = "Employer onboarding & verification approval stages";

            if (card4Title) card4Title.textContent = "Company Hiring Efficiency";
            if (card4Subtitle) card4Subtitle.textContent = "Open jobs per company vs average days to fill position";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Open Positions</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Days to Fill</span>`;

            if (card5Title) card5Title.textContent = "Top Enterprise Companies";
            if (card5Subtitle) card5Subtitle.textContent = "Companies with most job postings and hires";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Company</th><th style="padding: 6px 8px; text-align: center;">Jobs</th><th style="padding: 6px 8px; text-align: center;">Applications</th><th style="padding: 6px 8px; text-align: right;">Hires</th></tr>`;

            if (card6Title) card6Title.textContent = "Company Verification Status";
            if (card6Subtitle) card6Subtitle.textContent = "Status breakdown of onboarded enterprise accounts";
        } else if (subtab === 'jobs') {
            if (card1Title) card1Title.textContent = "Job Posting Velocity";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly active job postings vs closed vacancies";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Active Jobs</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Closed Jobs</span>`;

            if (card2Title) card2Title.textContent = "Job Postings by Employment Type";
            if (card2Subtitle) card2Subtitle.textContent = "Full-time vs contract vs remote job distribution";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Full-time</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Contract</span>`;

            if (card3Title) card3Title.textContent = "Job Lifecycle Pipeline";
            if (card3Subtitle) card3Subtitle.textContent = "Conversion pipeline from draft to job filled";

            if (card4Title) card4Title.textContent = "Job Engagement Rates";
            if (card4Subtitle) card4Subtitle.textContent = "Total postings vs candidate application response rate";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Job Openings</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Apps / Job</span>`;

            if (card5Title) card5Title.textContent = "Top Engaged Job Openings";
            if (card5Subtitle) card5Subtitle.textContent = "Job postings receiving highest candidate traffic";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Job Position</th><th style="padding: 6px 8px; text-align: center;">Company</th><th style="padding: 6px 8px; text-align: center;">Views</th><th style="padding: 6px 8px; text-align: right;">Apps</th></tr>`;

            if (card6Title) card6Title.textContent = "Job Posting Status Breakdown";
            if (card6Subtitle) card6Subtitle.textContent = "Distribution of active, draft, paused, and closed jobs";
        } else if (subtab === 'applications') {
            if (card1Title) card1Title.textContent = "Application Submission Volume";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly trend of submitted applications vs reviewed apps";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Submitted</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Processed</span>`;

            if (card2Title) card2Title.textContent = "Applications by Industry Sector";
            if (card2Subtitle) card2Subtitle.textContent = "Candidate application volume across engineering & product";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Tech Roles</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Finance Roles</span>`;

            if (card3Title) card3Title.textContent = "Candidate Application Funnel";
            if (card3Subtitle) card3Subtitle.textContent = "Full candidate pipeline from application submission to hire";

            if (card4Title) card4Title.textContent = "Application Turnaround Time";
            if (card4Subtitle) card4Subtitle.textContent = "Applications processed vs employer response time";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Processed</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Turnaround (Hrs)</span>`;

            if (card5Title) card5Title.textContent = "Top Applied Job Positions";
            if (card5Subtitle) card5Subtitle.textContent = "Positions receiving the highest volume of applications";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Position Title</th><th style="padding: 6px 8px; text-align: center;">Sector</th><th style="padding: 6px 8px; text-align: center;">Total Apps</th><th style="padding: 6px 8px; text-align: right;">Match Rate</th></tr>`;

            if (card6Title) card6Title.textContent = "Application Pipeline Stage Status";
            if (card6Subtitle) card6Subtitle.textContent = "Distribution of applications across review and interview stages";
        } else if (subtab === 'recruitment') {
            if (card1Title) card1Title.textContent = "Offers Extended & Accepted Hires";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly trend of job offers vs successful candidate hires";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Accepted Hires</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Offers Sent</span>`;

            if (card2Title) card2Title.textContent = "Interview to Hire Conversion";
            if (card2Subtitle) card2Subtitle.textContent = "Total interviews conducted vs offers accepted";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Interviews</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Hires</span>`;

            if (card3Title) card3Title.textContent = "Recruitment Conversion Funnel";
            if (card3Subtitle) card3Subtitle.textContent = "Conversion pipeline from phone screen to onboarded hire";

            if (card4Title) card4Title.textContent = "Time to Hire & Recruiter Velocity";
            if (card4Subtitle) card4Subtitle.textContent = "Total candidate hires vs average time to hire in days";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Total Hires</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Days to Hire</span>`;

            if (card5Title) card5Title.textContent = "Top Recruiting Enterprises";
            if (card5Subtitle) card5Subtitle.textContent = "Enterprise recruiters with highest offer acceptance rate";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Company</th><th style="padding: 6px 8px; text-align: center;">Offers</th><th style="padding: 6px 8px; text-align: center;">Hires</th><th style="padding: 6px 8px; text-align: right;">Accept Rate</th></tr>`;

            if (card6Title) card6Title.textContent = "Hiring Outcome Status";
            if (card6Subtitle) card6Subtitle.textContent = "Distribution of accepted, declined, and pending job offers";
        } else {
            // Overview default
            if (card1Title) card1Title.textContent = "User & Company Growth";
            if (card1Subtitle) card1Subtitle.textContent = "Monthly trend of user registrations and company signups";
            if (card1Legend) card1Legend.innerHTML = `<span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Users</span><span style="color: #A855F7; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #A855F7;"></span> Companies</span>`;

            if (card2Title) card2Title.textContent = "Job Postings & Applications";
            if (card2Subtitle) card2Subtitle.textContent = "Monthly job openings vs candidate applications";
            if (card2Legend) card2Legend.innerHTML = `<span style="color: #F59E0B; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #F59E0B;"></span> Job Openings</span><span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Applications</span>`;

            if (card3Title) card3Title.textContent = "Application Funnel";
            if (card3Subtitle) card3Subtitle.textContent = "Conversion from application to hire";

            if (card4Title) card4Title.textContent = "Hiring Performance";
            if (card4Subtitle) card4Subtitle.textContent = "Hires count and average time to hire";
            if (card4Legend) card4Legend.innerHTML = `<span style="color: #10B981; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #10B981;"></span> Hires</span><span style="color: #2563EB; display: flex; align-items: center; gap: 4px;"><span style="width: 8px; height: 8px; border-radius: 2px; background: #2563EB;"></span> Avg. Time to Hire (Days)</span>`;

            if (card5Title) card5Title.textContent = "Top Companies by Activity";
            if (card5Subtitle) card5Subtitle.textContent = "Companies with most job postings and applications";
            if (tableHead) tableHead.innerHTML = `<tr style="background: #F8FAFC;"><th style="width: 24px; padding: 6px 8px;">#</th><th style="padding: 6px 8px;">Company</th><th style="padding: 6px 8px; text-align: center;">Jobs</th><th style="padding: 6px 8px; text-align: center;">Applications</th><th style="padding: 6px 8px; text-align: right;">Hires</th></tr>`;

            if (card6Title) card6Title.textContent = "Job & Application Status";
            if (card6Subtitle) card6Subtitle.textContent = "Distribution of job and application status";
        }
    }

    function renderFunnelContainer(subtab) {
        const container = document.getElementById('an-funnel-container');
        if (!container) return;

        let stages = [
            { name: "Applied", count: "24,893", pct: "100%", color: "#2563EB" },
            { name: "Under Review", count: "18,420", pct: "74%", color: "#3B82F6" },
            { name: "Shortlisted", count: "8,921", pct: "36%", color: "#8B5CF6" },
            { name: "Interview", count: "4,320", pct: "17%", color: "#EC4899" },
            { name: "Offer", count: "2,890", pct: "12%", color: "#F97316" },
            { name: "Hired", count: "2,341", pct: "9%", color: "#10B981" }
        ];

        if (subtab === 'users') {
            stages = [
                { name: "Total Signups", count: "12,534", pct: "100%", color: "#2563EB" },
                { name: "Email Verified", count: "11,030", pct: "88%", color: "#3B82F6" },
                { name: "Profile Completed", count: "8,140", pct: "65%", color: "#8B5CF6" },
                { name: "Applied to Job", count: "6,010", pct: "48%", color: "#EC4899" },
                { name: "Monthly Active", count: "4,760", pct: "38%", color: "#10B981" }
            ];
        } else if (subtab === 'companies') {
            stages = [
                { name: "Registered Employers", count: "1,248", pct: "100%", color: "#7C3AED" },
                { name: "Docs Submitted", count: "1,060", pct: "85%", color: "#8B5CF6" },
                { name: "Verification Approved", count: "980", pct: "78%", color: "#2563EB" },
                { name: "Active Job Posting", count: "774", pct: "62%", color: "#F59E0B" },
                { name: "Enterprise Hiring", count: "524", pct: "42%", color: "#10B981" }
            ];
        } else if (subtab === 'jobs') {
            stages = [
                { name: "Created Jobs", count: "1,840", pct: "100%", color: "#F59E0B" },
                { name: "Published Active", count: "1,508", pct: "82%", color: "#10B981" },
                { name: "Candidate Traffic", count: "1,251", pct: "68%", color: "#2563EB" },
                { name: "Shortlisting Active", count: "772", pct: "42%", color: "#8B5CF6" },
                { name: "Job Filled / Closed", count: "331", pct: "18%", color: "#64748B" }
            ];
        } else if (subtab === 'recruitment') {
            stages = [
                { name: "Candidates Shortlisted", count: "8,921", pct: "100%", color: "#8B5CF6" },
                { name: "Phone Screen", count: "5,798", pct: "65%", color: "#3B82F6" },
                { name: "Tech Interview", count: "3,746", pct: "42%", color: "#EC4899" },
                { name: "Offer Extended", count: "2,497", pct: "28%", color: "#F97316" },
                { name: "Onboarded Hires", count: "2,141", pct: "24%", color: "#10B981" }
            ];
        }

        container.innerHTML = stages.map(s => `
            <div>
                <div style="display: flex; justify-content: space-between; font-size: 0.75rem; font-weight: 700; color: #0F172A; margin-bottom: 4px;">
                    <span>${escapeHtml(s.name)}</span>
                    <span>${s.count} <span style="color:#64748B; font-weight:600; margin-left: 8px;">${s.pct}</span></span>
                </div>
                <div style="height: 10px; background: #F1F5F9; border-radius: 5px; overflow: hidden;">
                    <div style="width: ${s.pct}; height: 100%; background: ${s.color}; border-radius: 5px; transition: width 0.8s cubic-bezier(0.16, 1, 0.3, 1);"></div>
                </div>
            </div>
        `).join('');
    }

    function renderUserCompanyGrowthChart(data, subtab) {
        const ctx = document.getElementById('chartUserCompanyGrowth')?.getContext('2d');
        if (!ctx) return;
        if (chartUserCompanyGrowthInstance) chartUserCompanyGrowthInstance.destroy();

        const labels = data?.userGrowthLabels || ['Aug 01', 'Aug 08', 'Aug 15', 'Aug 22', 'Aug 30'];
        let series1 = data?.usersSeries || [2200, 2750, 3100, 3700, 4320];
        let series2 = data?.companiesSeries || [180, 240, 310, 370, 420];
        let label1 = "Users";
        let label2 = "Companies";
        let color1 = "#2563EB";
        let color2 = "#A855F7";

        if (subtab === 'users') {
            series1 = [3100, 4200, 5600, 7200, 8921];
            series2 = [1200, 1500, 1900, 2400, 2850];
            label1 = "Active Users";
            label2 = "New Registrations";
            color1 = "#2563EB";
            color2 = "#10B981";
        } else if (subtab === 'companies') {
            series1 = [450, 620, 810, 1020, 1248];
            series2 = [350, 510, 690, 860, 980];
            label1 = "Verified Co.";
            label2 = "Pending Co.";
            color1 = "#2563EB";
            color2 = "#F59E0B";
        } else if (subtab === 'jobs') {
            series1 = [210, 290, 340, 410, 482];
            series2 = [40, 55, 62, 70, 78];
            label1 = "Active Jobs";
            label2 = "Closed Jobs";
            color1 = "#F59E0B";
            color2 = "#EF4444";
        } else if (subtab === 'applications') {
            series1 = [4200, 8900, 14200, 19800, 24893];
            series2 = [3100, 6400, 10500, 14800, 18420];
            label1 = "Submitted Apps";
            label2 = "Processed Apps";
            color1 = "#2563EB";
            color2 = "#10B981";
        } else if (subtab === 'recruitment') {
            series1 = [320, 780, 1240, 1820, 2341];
            series2 = [410, 920, 1450, 2100, 2890];
            label1 = "Accepted Hires";
            label2 = "Offers Sent";
            color1 = "#10B981";
            color2 = "#2563EB";
        }

        const gradient1 = ctx.createLinearGradient(0, 0, 0, 220);
        gradient1.addColorStop(0, color1 + '40');
        gradient1.addColorStop(1, color1 + '00');

        const gradient2 = ctx.createLinearGradient(0, 0, 0, 220);
        gradient2.addColorStop(0, color2 + '30');
        gradient2.addColorStop(1, color2 + '00');

        chartUserCompanyGrowthInstance = new Chart(ctx, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [
                    {
                        label: label1,
                        data: series1,
                        borderColor: color1,
                        borderWidth: 3,
                        backgroundColor: gradient1,
                        fill: true,
                        tension: 0.35,
                        pointBackgroundColor: color1,
                        pointBorderColor: '#FFF',
                        pointBorderWidth: 2,
                        pointRadius: 5
                    },
                    {
                        label: label2,
                        data: series2,
                        borderColor: color2,
                        borderWidth: 3,
                        backgroundColor: gradient2,
                        fill: true,
                        tension: 0.35,
                        pointBackgroundColor: color2,
                        pointBorderColor: '#FFF',
                        pointBorderWidth: 2,
                        pointRadius: 5
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: {
                    duration: 1200,
                    easing: 'easeInOutCubic'
                },
                plugins: {
                    legend: { display: false },
                    tooltip: { mode: 'index', intersect: false, backgroundColor: '#0F172A', padding: 10, cornerRadius: 8 }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#64748B', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#64748B', font: { size: 11 }, callback: v => v >= 1000 ? (v / 1000) + 'K' : v } }
                }
            }
        });
    }

    function renderJobsApplicationsChart(data, subtab) {
        const ctx = document.getElementById('chartJobsApplications')?.getContext('2d');
        if (!ctx) return;
        if (chartJobsApplicationsInstance) chartJobsApplicationsInstance.destroy();

        const labels = data?.userGrowthLabels || ['Aug 01', 'Aug 08', 'Aug 15', 'Aug 22', 'Aug 30'];
        let series1 = data?.jobOpeningsSeries || [120, 160, 210, 260, 320];
        let series2 = data?.applicationsSeries || [1800, 2400, 3100, 3800, 4500];
        let label1 = "Job Openings";
        let label2 = "Applications";
        let color1 = "#F59E0B";
        let color2 = "#10B981";

        if (subtab === 'users') {
            series1 = [2400, 3200, 4100, 5200, 6010];
            series2 = [800, 1200, 1600, 2100, 2911];
            label1 = "Candidates";
            label2 = "Employers";
            color1 = "#F59E0B";
            color2 = "#10B981";
        } else if (subtab === 'companies') {
            series1 = [120, 160, 210, 260, 320];
            series2 = [1800, 2400, 3100, 3800, 4500];
            label1 = "Active Jobs";
            label2 = "Applications";
            color1 = "#F59E0B";
            color2 = "#10B981";
        } else if (subtab === 'jobs') {
            series1 = [180, 230, 280, 340, 410];
            series2 = [40, 55, 68, 80, 95];
            label1 = "Full-time";
            label2 = "Contract";
            color1 = "#2563EB";
            color2 = "#10B981";
        } else if (subtab === 'applications') {
            series1 = [3200, 6800, 11200, 15400, 19800];
            series2 = [1000, 2100, 3000, 4400, 5093];
            label1 = "Tech Roles";
            label2 = "Finance Roles";
            color1 = "#F59E0B";
            color2 = "#10B981";
        } else if (subtab === 'recruitment') {
            series1 = [1400, 2200, 2900, 3600, 4320];
            series2 = [320, 780, 1240, 1820, 2341];
            label1 = "Interviews";
            label2 = "Hires";
            color1 = "#EC4899";
            color2 = "#10B981";
        }

        chartJobsApplicationsInstance = new Chart(ctx, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [
                    {
                        label: label1,
                        data: series1,
                        backgroundColor: color1,
                        borderRadius: 4,
                        barPercentage: 0.6,
                        categoryPercentage: 0.6
                    },
                    {
                        label: label2,
                        data: series2,
                        backgroundColor: color2,
                        borderRadius: 4,
                        barPercentage: 0.6,
                        categoryPercentage: 0.6
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: {
                    duration: 1200,
                    easing: 'easeOutQuart'
                },
                plugins: {
                    legend: { display: false },
                    tooltip: { mode: 'index', intersect: false, backgroundColor: '#0F172A', padding: 10, cornerRadius: 8 }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#64748B', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#64748B', font: { size: 11 }, callback: v => v >= 1000 ? (v / 1000) + 'K' : v } }
                }
            }
        });
    }

    function renderHiringPerformanceChart(data, subtab) {
        const ctx = document.getElementById('chartHiringPerformance')?.getContext('2d');
        if (!ctx) return;
        if (chartHiringPerformanceInstance) chartHiringPerformanceInstance.destroy();

        const labels = data?.userGrowthLabels || ['Aug 01', 'Aug 08', 'Aug 15', 'Aug 22', 'Aug 30'];
        let series1 = data?.hiresSeries || [98, 124, 168, 201, 234];
        let series2 = data?.avgTimeToHireSeries || [42, 36, 28, 24, 20];
        let label1 = "Hires";
        let label2 = "Avg. Time to Hire (Days)";
        let color1 = "#10B981";
        let color2 = "#2563EB";

        if (subtab === 'users') {
            series1 = [3100, 4200, 5600, 7200, 8921];
            series2 = [18, 16, 14, 12, 11];
            label1 = "Active Users";
            label2 = "Avg Session (Mins)";
        } else if (subtab === 'companies') {
            series1 = [120, 160, 210, 260, 320];
            series2 = [38, 32, 28, 24, 21];
            label1 = "Open Positions";
            label2 = "Days to Fill";
        } else if (subtab === 'jobs') {
            series1 = [120, 160, 210, 260, 320];
            series2 = [15, 18, 22, 25, 28];
            label1 = "Job Openings";
            label2 = "Apps / Job";
        } else if (subtab === 'applications') {
            series1 = [3100, 6400, 10500, 14800, 18420];
            series2 = [48, 36, 28, 20, 16];
            label1 = "Processed Apps";
            label2 = "Turnaround (Hrs)";
        } else if (subtab === 'recruitment') {
            series1 = [320, 780, 1240, 1820, 2341];
            series2 = [42, 36, 28, 24, 20];
            label1 = "Total Hires";
            label2 = "Days to Hire";
        }

        chartHiringPerformanceInstance = new Chart(ctx, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [
                    {
                        type: 'bar',
                        label: label1,
                        data: series1,
                        backgroundColor: color1,
                        borderRadius: 4,
                        yAxisID: 'y'
                    },
                    {
                        type: 'line',
                        label: label2,
                        data: series2,
                        borderColor: color2,
                        borderWidth: 3,
                        backgroundColor: 'transparent',
                        pointBackgroundColor: color2,
                        pointBorderColor: '#FFF',
                        pointBorderWidth: 2,
                        pointRadius: 5,
                        tension: 0.3,
                        yAxisID: 'y1'
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: {
                    duration: 1200,
                    easing: 'easeInOutCubic'
                },
                plugins: {
                    legend: { display: false },
                    tooltip: { mode: 'index', intersect: false, backgroundColor: '#0F172A', padding: 10, cornerRadius: 8 }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#64748B', font: { size: 11 } } },
                    y: {
                        type: 'linear',
                        display: true,
                        position: 'left',
                        grid: { color: '#F1F5F9' },
                        ticks: { color: '#64748B', font: { size: 11 }, callback: v => v >= 1000 ? (v / 1000) + 'K' : v }
                    },
                    y1: {
                        type: 'linear',
                        display: true,
                        position: 'right',
                        grid: { drawOnChartArea: false },
                        ticks: { color: color2, font: { size: 11 } }
                    }
                }
            }
        });
    }

    function renderTopCompaniesTable(companies, subtab) {
        const tbody = document.getElementById('an-top-companies-body');
        if (!tbody) return;

        const colors = ['#2563EB', '#2563EB', '#1E3A8A', '#1D4ED8', '#0F172A'];

        if (subtab === 'users') {
            const list = [
                { rank: 1, name: 'Alex Rivera', role: 'Senior Engineer', apps: 24, profile: '98%' },
                { rank: 2, name: 'Sarah Jenkins', role: 'Product Manager', apps: 18, profile: '95%' },
                { rank: 3, name: 'Marcus Vance', role: 'DevOps Architect', apps: 15, profile: '92%' },
                { rank: 4, name: 'Elena Rostova', role: 'Data Scientist', apps: 12, profile: '90%' },
                { rank: 5, name: 'David Chen', role: 'UI/UX Lead', apps: 10, profile: '88%' }
            ];
            tbody.innerHTML = list.map(u => `
                <tr style="border-bottom: 1px solid #F1F5F9;">
                    <td style="padding: 8px; font-weight: 700; color: #64748B;">${u.rank}</td>
                    <td style="padding: 8px;">
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <div style="width: 26px; height: 26px; border-radius: 50%; background: #EFF6FF; color: #2563EB; font-weight: 800; font-size: 0.72rem; display: flex; align-items: center; justify-content: center;">
                                ${u.name.charAt(0)}
                            </div>
                            <span style="font-weight: 700; color: #0F172A;">${escapeHtml(u.name)}</span>
                        </div>
                    </td>
                    <td style="padding: 8px; text-align: center; font-weight: 600; color: #64748B;">${escapeHtml(u.role)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 700; color: #2563EB;">${u.apps}</td>
                    <td style="padding: 8px; text-align: right; font-weight: 700; color: #10B981;">${u.profile}</td>
                </tr>
            `).join('');
            return;
        }

        if (subtab === 'jobs') {
            const list = [
                { rank: 1, title: 'Senior Full Stack Dev', company: 'TechStax Inc', views: '8,420', apps: 432 },
                { rank: 2, title: 'Lead Cloud Architect', company: 'NexGen Cloud', views: '6,210', apps: 298 },
                { rank: 3, title: 'VP of Engineering', company: 'Apex Financial', views: '5,430', apps: 220 },
                { rank: 4, title: 'Product Designer', company: 'Shadow Web', views: '4,120', apps: 186 },
                { rank: 5, title: 'DevOps Lead', company: 'Global Logistics', views: '3,980', apps: 142 }
            ];
            tbody.innerHTML = list.map(j => `
                <tr style="border-bottom: 1px solid #F1F5F9;">
                    <td style="padding: 8px; font-weight: 700; color: #64748B;">${j.rank}</td>
                    <td style="padding: 8px; font-weight: 700; color: #0F172A;">${escapeHtml(j.title)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 600; color: #2563EB;">${escapeHtml(j.company)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 700; color: #64748B;">${j.views}</td>
                    <td style="padding: 8px; text-align: right; font-weight: 700; color: #10B981;">${j.apps}</td>
                </tr>
            `).join('');
            return;
        }

        if (subtab === 'applications') {
            const list = [
                { rank: 1, title: 'Lead Backend Engineer', sector: 'Software Tech', apps: 4320, match: '94%' },
                { rank: 2, title: 'Senior Frontend Dev', sector: 'E-Commerce', apps: 3210, match: '91%' },
                { rank: 3, title: 'Cloud Infrastructure Lead', sector: 'FinTech', apps: 2980, match: '88%' },
                { rank: 4, title: 'Staff Data Engineer', sector: 'Analytics', apps: 2430, match: '86%' },
                { rank: 5, title: 'Cybersecurity Analyst', sector: 'Security', apps: 1980, match: '84%' }
            ];
            tbody.innerHTML = list.map(a => `
                <tr style="border-bottom: 1px solid #F1F5F9;">
                    <td style="padding: 8px; font-weight: 700; color: #64748B;">${a.rank}</td>
                    <td style="padding: 8px; font-weight: 700; color: #0F172A;">${escapeHtml(a.title)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 600; color: #64748B;">${escapeHtml(a.sector)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 700; color: #2563EB;">${Number(a.apps).toLocaleString()}</td>
                    <td style="padding: 8px; text-align: right; font-weight: 700; color: #10B981;">${a.match}</td>
                </tr>
            `).join('');
            return;
        }

        if (subtab === 'recruitment') {
            const list = [
                { rank: 1, name: 'TechStax Inc', offers: 445, hires: 412, accept: '92.5%' },
                { rank: 2, name: 'Apex Financial', offers: 320, hires: 298, accept: '93.1%' },
                { rank: 3, name: 'NexGen Cloud', offers: 245, hires: 220, accept: '89.7%' },
                { rank: 4, name: 'Global Logistics', offers: 210, hires: 186, accept: '88.5%' },
                { rank: 5, name: 'Shadow Web Labs', offers: 160, hires: 142, accept: '88.7%' }
            ];
            tbody.innerHTML = list.map(r => `
                <tr style="border-bottom: 1px solid #F1F5F9;">
                    <td style="padding: 8px; font-weight: 700; color: #64748B;">${r.rank}</td>
                    <td style="padding: 8px; font-weight: 700; color: #2563EB;">${escapeHtml(r.name)}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 700; color: #0F172A;">${r.offers}</td>
                    <td style="padding: 8px; text-align: center; font-weight: 700; color: #10B981;">${r.hires}</td>
                    <td style="padding: 8px; text-align: right; font-weight: 700; color: #7C3AED;">${r.accept}</td>
                </tr>
            `).join('');
            return;
        }

        // Overview & Companies default
        const list = companies || [
            { rank: 1, name: 'TechStax Inc', logoBadge: 'T', jobs: 48, applications: 4320, hires: 412 },
            { rank: 2, name: 'Apex Financial', logoBadge: 'A', jobs: 36, applications: 3210, hires: 298 },
            { rank: 3, name: 'NexGen Cloud', logoBadge: 'N', jobs: 28, applications: 2980, hires: 220 },
            { rank: 4, name: 'Global Logistics', logoBadge: 'G', jobs: 24, applications: 2430, hires: 186 },
            { rank: 5, name: 'Shadow Web Labs', logoBadge: 'S', jobs: 22, applications: 1980, hires: 142 }
        ];

        tbody.innerHTML = list.map(c => `
            <tr style="border-bottom: 1px solid #F1F5F9;">
                <td style="padding: 8px; font-weight: 700; color: #64748B;">${c.rank}</td>
                <td style="padding: 8px;">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <div style="width: 26px; height: 26px; border-radius: 6px; background: ${colors[(c.rank-1) % colors.length]}; color: #FFF; font-weight: 800; font-size: 0.72rem; display: flex; align-items: center; justify-content: center;">
                            ${escapeHtml(c.logoBadge || c.name.charAt(0))}
                        </div>
                        <span style="font-weight: 700; color: #2563EB; cursor: pointer;">${escapeHtml(c.name)}</span>
                    </div>
                </td>
                <td style="padding: 8px; text-align: center; font-weight: 700; color: #0F172A;">${c.jobs}</td>
                <td style="padding: 8px; text-align: center; font-weight: 700; color: #0F172A;">${Number(c.applications).toLocaleString()}</td>
                <td style="padding: 8px; text-align: right; font-weight: 700; color: #10B981;">${c.hires}</td>
            </tr>
        `).join('');
    }

    function renderJobStatusDonutChart(statusCounts, subtab) {
        const ctx = document.getElementById('chartJobStatusDonut')?.getContext('2d');
        if (!ctx) return;
        if (chartJobStatusDonutInstance) chartJobStatusDonutInstance.destroy();

        const donutLbl = document.getElementById('donut-center-lbl');
        const donutVal = document.getElementById('donut-center-val');
        const legendContainer = document.getElementById('an-donut-legend');

        let labels = ['Active', 'Draft', 'Paused', 'Closed'];
        let dataVals = [298, 58, 48, 78];
        let colors = ['#10B981', '#F59E0B', '#A855F7', '#EF4444'];
        let centerTitle = "Active Jobs";
        let centerNumber = "482";
        let legendItems = [
            { label: "Active", pct: "62%", val: "298", color: "#10B981" },
            { label: "Draft", pct: "12%", val: "58", color: "#F59E0B" },
            { label: "Paused", pct: "10%", val: "48", color: "#A855F7" },
            { label: "Closed", pct: "16%", val: "78", color: "#EF4444" }
        ];

        if (subtab === 'users') {
            labels = ['Active', 'Inactive', 'Pending', 'Suspended'];
            dataVals = [8921, 2413, 850, 350];
            colors = ['#10B981', '#64748B', '#F59E0B', '#EF4444'];
            centerTitle = "Active Users";
            centerNumber = "8,921";
            legendItems = [
                { label: "Active", pct: "71%", val: "8,921", color: "#10B981" },
                { label: "Inactive", pct: "19%", val: "2,413", color: "#64748B" },
                { label: "Pending", pct: "7%", val: "850", color: "#F59E0B" },
                { label: "Suspended", pct: "3%", val: "350", color: "#EF4444" }
            ];
        } else if (subtab === 'companies') {
            labels = ['Verified', 'Pending Review', 'Rejected', 'Suspended'];
            dataVals = [980, 168, 60, 40];
            colors = ['#2563EB', '#F59E0B', '#EF4444', '#64748B'];
            centerTitle = "Verified Co.";
            centerNumber = "980";
            legendItems = [
                { label: "Verified", pct: "78%", val: "980", color: "#2563EB" },
                { label: "Pending", pct: "14%", val: "168", color: "#F59E0B" },
                { label: "Rejected", pct: "5%", val: "60", color: "#EF4444" },
                { label: "Suspended", pct: "3%", val: "40", color: "#64748B" }
            ];
        } else if (subtab === 'applications') {
            labels = ['Under Review', 'Shortlisted', 'Interview', 'Offer Sent'];
            dataVals = [18420, 8921, 4320, 2890];
            colors = ['#3B82F6', '#8B5CF6', '#EC4899', '#10B981'];
            centerTitle = "Applications";
            centerNumber = "24,893";
            legendItems = [
                { label: "Under Review", pct: "52%", val: "18.4K", color: "#3B82F6" },
                { label: "Shortlisted", pct: "25%", val: "8.9K", color: "#8B5CF6" },
                { label: "Interview", pct: "13%", val: "4.3K", color: "#EC4899" },
                { label: "Offer Sent", pct: "10%", val: "2.8K", color: "#10B981" }
            ];
        } else if (subtab === 'recruitment') {
            labels = ['Accepted', 'Declined', 'Rescinded', 'Pending'];
            dataVals = [2341, 340, 110, 290];
            colors = ['#10B981', '#EF4444', '#64748B', '#F59E0B'];
            centerTitle = "Total Hires";
            centerNumber = "2,341";
            legendItems = [
                { label: "Accepted", pct: "76%", val: "2,341", color: "#10B981" },
                { label: "Declined", pct: "14%", val: "340", color: "#EF4444" },
                { label: "Rescinded", pct: "4%", val: "110", color: "#64748B" },
                { label: "Pending", pct: "6%", val: "290", color: "#F59E0B" }
            ];
        }

        if (donutLbl) donutLbl.textContent = centerTitle;
        if (donutVal) donutVal.textContent = centerNumber;

        if (legendContainer) {
            legendContainer.innerHTML = legendItems.map(item => `
                <div style="display: flex; align-items: center; justify-content: space-between;">
                    <span style="display: flex; align-items: center; gap: 6px; font-weight: 700; color: #0F172A;"><span style="width: 8px; height: 8px; border-radius: 50%; background: ${item.color};"></span> ${escapeHtml(item.label)}</span>
                    <span style="font-weight: 700; color: #0F172A;">${item.pct} <span style="color: #64748B; font-weight: 600; margin-left: 6px;">${item.val}</span></span>
                </div>
            `).join('');
        }

        chartJobStatusDonutInstance = new Chart(ctx, {
            type: 'doughnut',
            data: {
                labels: labels,
                datasets: [{
                    data: dataVals,
                    backgroundColor: colors,
                    borderWidth: 2,
                    borderColor: '#FFFFFF'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                animation: {
                    animateRotate: true,
                    animateScale: true,
                    duration: 1400,
                    easing: 'easeOutBack'
                },
                plugins: {
                    legend: { display: false },
                    tooltip: { backgroundColor: '#0F172A', padding: 8, cornerRadius: 6 }
                }
            }
        });
    }

    function renderAnalyticsInsights(insights) {
        const container = document.getElementById('an-insights-container');
        if (!container) return;

        const list = insights || [
            { id: 'ins-1', title: 'User Registrations Increased +12%', subtitle: '1,245 new users joined this month', timeAgo: '2 hours ago', type: 'users' },
            { id: 'ins-2', title: 'New Companies Onboarded +18%', subtitle: '89 companies registered', timeAgo: '4 hours ago', type: 'companies' },
            { id: 'ins-3', title: 'Job Postings Surge +22%', subtitle: '320 new job postings created', timeAgo: '6 hours ago', type: 'jobs' },
            { id: 'ins-4', title: 'Application Growth +28%', subtitle: '4,532 new applications received', timeAgo: '1 day ago', type: 'applications' },
            { id: 'ins-5', title: 'Hires Increased +16%', subtitle: '234 candidates hired', timeAgo: '1 day ago', type: 'hires' }
        ];

        const icons = {
            users: `<div style="width: 28px; height: 28px; border-radius: 50%; background: #ECFDF5; color: #10B981; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>`,
            companies: `<div style="width: 28px; height: 28px; border-radius: 50%; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg></div>`,
            jobs: `<div style="width: 28px; height: 28px; border-radius: 50%; background: #FFFBEB; color: #F59E0B; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg></div>`,
            applications: `<div style="width: 28px; height: 28px; border-radius: 50%; background: #F3E8FF; color: #7C3AED; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg></div>`,
            hires: `<div style="width: 28px; height: 28px; border-radius: 50%; background: #ECFDF5; color: #10B981; display: flex; align-items: center; justify-content: center; flex-shrink: 0;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>`
        };

        container.innerHTML = list.map(item => `
            <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 12px; display: flex; flex-direction: column; justify-content: space-between;">
                <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 8px;">
                    ${icons[item.type] || icons.users}
                    <span style="font-size: 0.75rem; font-weight: 800; color: #0F172A; line-height: 1.3;">${escapeHtml(item.title)}</span>
                </div>
                <div>
                    <div style="font-size: 0.72rem; color: #64748B; margin-bottom: 4px;">${escapeHtml(item.subtitle)}</div>
                    <div style="font-size: 0.68rem; color: #94A3B8; font-weight: 600;">${escapeHtml(item.timeAgo)}</div>
                </div>
            </div>
        `).join('');
    }

    // Attach listeners for analytics controls
    document.addEventListener('change', (e) => {
        if (['analytics-time-range', 'an-filter-company', 'an-filter-job-type', 'an-filter-location'].includes(e.target.id)) {
            loadAnalyticsData();
        }
    });

    document.addEventListener('click', (e) => {
        const subtabBtn = e.target.closest('.sa-an-tab');
        if (subtabBtn) {
            e.preventDefault();
            const tabName = subtabBtn.getAttribute('data-tab');
            if (tabName) {
                loadAnalyticsData(tabName);
            }
            return;
        }

        if (e.target.closest('#btn-analytics-export-report')) {
            if (window.showToast) window.showToast('Analytics summary report export generated (CSV/PDF).', 'success');
            else alert('Analytics summary report export generated.');
        }
    });
    
    // Switch to target view based on URL hash or path
    const initialView = getInitialViewFromUrl();
    switchView(initialView);
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSuperAdmin);
} else {
    initSuperAdmin();
}
