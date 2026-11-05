import { adminDashboardApi } from './api.js';

let growthChart = null;
let roleChart = null;

document.addEventListener('DOMContentLoaded', async () => {
    await ensureDashboardTemplateLoaded();
    initDashboardCharts();
    loadDashboardData();
});

export async function ensureDashboardTemplateLoaded() {
    const container = document.getElementById('view-dashboard');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('userGrowthChart')) {
        try {
            let res = await fetch('/app/admin/dashboard/index.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/dashboard/dashboard.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('dashboard/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.getElementById('view-dashboard') || doc.querySelector('.admin-view');
                container.innerHTML = viewEl ? viewEl.innerHTML : text;
            }
        } catch (e) {
            console.warn('Could not fetch admin/dashboard/index.html:', e);
        }
    }
}

export function initDashboardCharts() {
    if (typeof Chart === 'undefined') return;
    try {
        // 1. User Growth Line Chart
        const growthCanvas = document.getElementById('userGrowthChart');
        if (growthCanvas) {
            const ctx = growthCanvas.getContext('2d');
            const gradientBlue = ctx.createLinearGradient(0, 0, 0, 220);
            gradientBlue.addColorStop(0, 'rgba(37, 99, 235, 0.25)');
            gradientBlue.addColorStop(1, 'rgba(37, 99, 235, 0.0)');

            const gradientGreen = ctx.createLinearGradient(0, 0, 0, 220);
            gradientGreen.addColorStop(0, 'rgba(16, 185, 129, 0.25)');
            gradientGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

            if (growthChart && typeof growthChart.destroy === 'function') growthChart.destroy();
            growthChart = new Chart(growthCanvas, {
                type: 'line',
                data: {
                    labels: ['17 Mar', '12 Apr', '8 May', '3 Jun', '30 Jun', '26 Jul', '21 Aug', '16 Sept'],
                    datasets: [
                        {
                            label: 'Total Users',
                            data: [2, 2, 3, 3, 3, 3, 3, 18],
                            borderColor: '#2563EB',
                            borderWidth: 2.5,
                            pointBackgroundColor: '#2563EB',
                            pointRadius: 3,
                            pointHoverRadius: 6,
                            backgroundColor: gradientBlue,
                            tension: 0.36,
                            fill: true
                        },
                        {
                            label: 'Active Users',
                            data: [1, 1, 1, 1, 1, 1, 1, 8],
                            borderColor: '#10B981',
                            borderWidth: 2.5,
                            pointBackgroundColor: '#10B981',
                            pointRadius: 3,
                            pointHoverRadius: 6,
                            backgroundColor: gradientGreen,
                            tension: 0.36,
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
                            labels: { boxWidth: 10, usePointStyle: true, font: { size: 11, weight: '500' } }
                        },
                        tooltip: { mode: 'index', intersect: false, padding: 10, cornerRadius: 8 }
                    },
                    scales: {
                        x: { grid: { display: false }, ticks: { font: { size: 11 }, color: '#64748B' } },
                        y: { grid: { color: '#F1F5F9' }, ticks: { font: { size: 11 }, color: '#64748B', precision: 0 }, beginAtZero: true }
                    }
                }
            });
        }

        // 2. Role Breakdown Doughnut Chart
        const roleCanvas = document.getElementById('roleDistributionChart');
        if (roleCanvas) {
            if (roleChart && typeof roleChart.destroy === 'function') roleChart.destroy();
            roleChart = new Chart(roleCanvas, {
                type: 'doughnut',
                data: {
                    labels: ['Admin / Super', 'Users', 'Recruiter', 'Hiring Mgr', 'Interviewer'],
                    datasets: [{
                        data: [2, 12, 2, 1, 1],
                        backgroundColor: ['#EF4444', '#2563EB', '#10B981', '#9333EA', '#F97316'],
                        borderWidth: 2,
                        borderColor: '#FFFFFF',
                        hoverOffset: 4
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    cutout: '72%',
                    plugins: {
                        legend: { display: false },
                        tooltip: {
                            callbacks: {
                                label: function(context) {
                                    const val = context.raw || 0;
                                    const total = 18;
                                    const pct = Math.round((val / total) * 100);
                                    return ` ${context.label}: ${val} (${pct}%)`;
                                }
                            }
                        }
                    }
                }
            });
        }
    } catch (e) {
        console.warn('Chart init warning:', e);
    }
}

export async function loadDashboardData() {
    try {
        const res = await adminDashboardApi.getDashboardOverview();
        const data = (res && res.data) ? res.data : (res || {});

        // 1. STAT KPI CARDS
        if (data.totalUsers !== undefined) setElText('stat-total-users', data.totalUsers);
        if (data.activeUsers !== undefined) setElText('stat-active-users', data.activeUsers);
        if (data.systemApplications !== undefined) setElText('stat-system-apps', data.systemApplications);
        if (data.systemInterviews !== undefined) setElText('stat-system-interviews', data.systemInterviews);
        if (data.automationRules !== undefined) setElText('stat-automation-rules', data.automationRules);

        // Governance metrics
        if (data.pendingVerifications !== undefined) setElText('stat-pending-verifications', data.pendingVerifications);
        const pendingGov = (data.pendingDeletions || 0) + (data.pendingCorrections || 0);
        setElText('stat-pending-governance', pendingGov);
        if (data.averageProfileCompletion !== undefined) setElText('stat-profile-completion', data.averageProfileCompletion + '%');

        // 2. USER GROWTH TREND (LINE CHART)
        if (growthChart && data.userGrowthTrend && Array.isArray(data.userGrowthTrend) && data.userGrowthTrend.length > 0) {
            const labels = data.userGrowthTrend.map(item => item.date || item.label || '');
            const totalUsersData = data.userGrowthTrend.map(item => item.totalUsers ?? item.total ?? 0);
            const activeUsersData = data.userGrowthTrend.map(item => item.activeUsers ?? item.active ?? 0);

            growthChart.data.labels = labels;
            growthChart.data.datasets[0].data = totalUsersData;
            growthChart.data.datasets[1].data = activeUsersData;
            growthChart.update();
        }

        // 3. ROLE DISTRIBUTION (DONUT CHART & LEGEND)
        if (data.roleDistribution) {
            const roles = data.roleDistribution;
            const total = data.totalUsers || 18;
            setElText('donut-total-val', total);

            const adminCount = (roles['SUPER_ADMIN'] || 0) + (roles['ADMIN'] || 0) + (roles['ROLE_ADMIN'] || 0) + (roles['ROLE_SUPER_ADMIN'] || 0);
            const userCount = (roles['USER'] || 0) + (roles['ROLE_USER'] || 0);
            const recruiterCount = (roles['RECRUITER'] || 0) + (roles['ROLE_RECRUITER'] || 0);
            const hiringMgrCount = (roles['HIRING_MANAGER'] || 0) + (roles['ROLE_HIRING_MANAGER'] || 0);
            const interviewerCount = (roles['INTERVIEWER'] || 0) + (roles['ROLE_INTERVIEWER'] || 0);

            setElText('role-legend-admin', `${adminCount} (${total ? Math.round((adminCount / total) * 100) : 0}%)`);
            setElText('role-legend-user', `${userCount} (${total ? Math.round((userCount / total) * 100) : 0}%)`);
            setElText('role-legend-recruiter', `${recruiterCount} (${total ? Math.round((recruiterCount / total) * 100) : 0}%)`);
            setElText('role-legend-hiring-manager', `${hiringMgrCount} (${total ? Math.round((hiringMgrCount / total) * 100) : 0}%)`);
            setElText('role-legend-interviewer', `${interviewerCount} (${total ? Math.round((interviewerCount / total) * 100) : 0}%)`);

            if (roleChart) {
                roleChart.data.datasets[0].data = [adminCount, userCount, recruiterCount, hiringMgrCount, interviewerCount];
                roleChart.update();
            }
        }

        // 4. SYSTEM ACTIVITY
        if (data.systemActivity) {
            const act = data.systemActivity;
            if (act.userLogins !== undefined) setElText('activity-count-logins', act.userLogins);
            if (act.applicationsCreated !== undefined) setElText('activity-count-apps', act.applicationsCreated);
            if (act.interviewsScheduled !== undefined) setElText('activity-count-interviews', act.interviewsScheduled);
            if (act.automationRulesExecuted !== undefined) setElText('activity-count-automations', act.automationRulesExecuted);
            if (act.systemEvents !== undefined) setElText('activity-count-events', act.systemEvents);
        }

        // 5. RECENT USER REGISTRATIONS TABLE
        if (data.recentRegistrations && Array.isArray(data.recentRegistrations) && data.recentRegistrations.length > 0) {
            renderRecentUsersTable(data.recentRegistrations);
        }

        // 6. RECENT SYSTEM EVENTS FEED
        if (data.recentSystemEvents && Array.isArray(data.recentSystemEvents) && data.recentSystemEvents.length > 0) {
            renderRecentSystemEventsFeed(data.recentSystemEvents);
        }

        // 7. INFRASTRUCTURE HEALTH METRICS
        fetchInfrastructureHealthData();

    } catch (err) {
        console.warn('Dashboard stats fetch failed:', err);
    }
}

function setElText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function getInitials(name) {
    if (!name) return 'US';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return parts[0].substring(0, 2).toUpperCase();
}

function getRoleBadgeClass(roleStr) {
    const r = (roleStr || '').toLowerCase();
    if (r.includes('admin')) return 'admin';
    if (r.includes('company') || r.includes('owner')) return 'company';
    return 'user';
}

function formatRoleTitle(roleStr) {
    if (!roleStr) return 'User';
    return roleStr.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function renderRecentUsersTable(users) {
    const tbody = document.getElementById('tbl-recent-users');
    if (!tbody) return;

    if (!users || users.length === 0) {
        tbody.innerHTML = '<tr><td colspan="3" style="text-align:center; color:#94A3B8; padding:24px;">No recent user registrations found.</td></tr>';
        return;
    }

    const colors = ['#2563EB', '#DC2626', '#7C3AED', '#D97706', '#059669', '#4F46E5'];

    tbody.innerHTML = users.map((u, i) => {
        const name = u.fullName || u.name || `${u.firstName || ''} ${u.lastName || ''}`.trim() || 'User';
        const initials = getInitials(name);
        const email = u.email || 'n/a';
        const roleStr = (u.role || u.userRole || 'USER').toString().replace('ROLE_', '');
        const badgeClass = getRoleBadgeClass(roleStr);
        const color = colors[i % colors.length];

        return `
            <tr>
                <td>
                    <div class="user-cell">
                        <div class="user-avatar-sm" style="background:${color};">${initials}</div>
                        <span>${escapeHtml(name)}</span>
                    </div>
                </td>
                <td>${escapeHtml(email)}</td>
                <td><span class="role-badge ${badgeClass}">${escapeHtml(formatRoleTitle(roleStr))}</span></td>
            </tr>
        `;
    }).join('');
}

function renderRecentSystemEventsFeed(events) {
    const container = document.getElementById('timeline-recent-events');
    if (!container) return;

    const badgeStyles = [
        { bg: '#10B981', icon: '✓' },
        { bg: '#2563EB', icon: '+' },
        { bg: '#9333EA', icon: '⚙' },
        { bg: '#F97316', icon: '📅' },
        { bg: '#0D9488', icon: '🛡️' }
    ];

    container.innerHTML = events.map((ev, i) => {
        const title = ev.action || ev.title || 'System Event';
        const desc = ev.details || ev.description || ev.actor || 'Activity registered';
        const time = ev.timeAgo || ev.formattedTime || 'Recently';
        const style = badgeStyles[i % badgeStyles.length];

        return `
            <div class="event-item">
                <div class="event-left">
                    <div class="event-badge" style="background:${style.bg};">${style.icon}</div>
                    <div class="event-details">
                        <h4>${escapeHtml(title)}</h4>
                        <p>${escapeHtml(desc)}</p>
                    </div>
                </div>
                <span class="event-time">${escapeHtml(time)}</span>
            </div>
        `;
    }).join('');
}

async function fetchInfrastructureHealthData() {
    try {
        const healthRes = await adminDashboardApi.getSystemHealthOverview();
        if (healthRes && healthRes.data) {
            const h = healthRes.data;
            if (h.cpuUsagePct !== undefined) {
                const cpuValEl = document.querySelector('.infra-item:nth-child(1) .infra-value');
                const cpuFillEl = document.querySelector('.infra-item:nth-child(1) .infra-progress-fill');
                if (cpuValEl) cpuValEl.innerHTML = `${h.cpuUsagePct}% <span class="infra-tag ${h.cpuUsagePct > 80 ? 'tag-red' : 'tag-green'}">${h.cpuUsagePct > 80 ? 'High' : 'Normal'}</span>`;
                if (cpuFillEl) cpuFillEl.style.width = `${h.cpuUsagePct}%`;
            }
            if (h.memoryUsagePct !== undefined) {
                const memValEl = document.querySelector('.infra-item:nth-child(2) .infra-value');
                const memFillEl = document.querySelector('.infra-item:nth-child(2) .infra-progress-fill');
                if (memValEl) memValEl.textContent = `${h.memoryUsagePct}% used`;
                if (memFillEl) memFillEl.style.width = `${h.memoryUsagePct}%`;
            }
            if (h.avgResponseTime) {
                const latValEl = document.querySelector('.infra-item:nth-child(3) .infra-value');
                if (latValEl) latValEl.innerHTML = `${h.avgResponseTime} <span class="infra-tag tag-green">Optimal</span>`;
            }
        }
    } catch (e) {
        console.warn('System health overview fetch optional:', e);
    }
}

window.updateGrowthChartRange = async function(range) {
    if (!growthChart) return;
    try {
        const res = await adminDashboardApi.getDashboardOverview(range);
        const data = (res && res.data) ? res.data : (res || {});
        if (data.userGrowthTrend && Array.isArray(data.userGrowthTrend) && data.userGrowthTrend.length > 0) {
            const labels = data.userGrowthTrend.map(item => item.date || item.label || '');
            const totalUsersData = data.userGrowthTrend.map(item => item.totalUsers ?? item.total ?? 0);
            const activeUsersData = data.userGrowthTrend.map(item => item.activeUsers ?? item.active ?? 0);

            growthChart.data.labels = labels;
            growthChart.data.datasets[0].data = totalUsersData;
            growthChart.data.datasets[1].data = activeUsersData;
            growthChart.update();
            return;
        }
    } catch (e) {
        console.warn('Failed to fetch user growth trend for range:', range, e);
    }
};

if (typeof window !== 'undefined') {
    window.loadDashboardData = loadDashboardData;
    window.initDashboardCharts = initDashboardCharts;
}

window.ensureDashboardViewLoaded = async function() {
    await ensureDashboardTemplateLoaded();
    initDashboardCharts();
    loadDashboardData();
};