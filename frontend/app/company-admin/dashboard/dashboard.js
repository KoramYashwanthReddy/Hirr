import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { dashboardApi } from './dashboard.api.js';
import { entitlementUi } from '/js/components/entitlement-ui.js';

let hiringOverviewChartInstance = null;
let applicationsStatusChartInstance = null;

document.addEventListener('DOMContentLoaded', async () => {
    // 1. Initialize Reusable Layout Components
    initSidebar();
    initTopbar();
    initProfileMenu();

    // 2. Setup Dropdown Filter Event Listeners
    setupDropdownListeners();

    // 3. Fetch Initial Dashboard Overview Data
    try {
        const data = await dashboardApi.getDashboardMetrics('30d');
        renderDashboard(data);
    } catch (e) {
        console.error('Failed to load dashboard data:', e);
    }

    // 4. Fetch Workspace Usage & Plan Allocation
    await loadCompanyWorkspaceQuota();
});

async function loadCompanyWorkspaceQuota() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id || user.activeCompanyId;
        }

        const usage = await dashboardApi.getWorkspaceUsage(companyId);
        if (usage) {
            const planBadge = document.getElementById('ca-plan-badge-pill');
            if (planBadge) {
                entitlementUi.renderPlanBadge(usage.planTier, planBadge, {
                    customLabel: (usage.planName || usage.planTier || 'Free') + ' Tier'
                });
            }

            const quotaCard = document.getElementById('ca-quota-card');
            const planLabel = document.getElementById('ca-plan-name-label');
            const quotaList = document.getElementById('ca-quota-list');

            if (quotaCard && quotaList && Array.isArray(usage.quotas) && usage.quotas.length > 0) {
                if (planLabel) {
                    planLabel.textContent = (usage.planName || usage.planTier || 'Free') + ' Tier';
                }
                entitlementUi.renderQuotaList(usage.quotas, quotaList);
                quotaCard.style.display = 'block';
            }
        }
    } catch (e) {
        console.warn('Failed to load company admin workspace quota:', e);
    }
}

function setupDropdownListeners() {
    const btn = document.getElementById('ca-time-range-btn');
    const menu = document.getElementById('ca-date-range-menu');
    const label = document.getElementById('ca-time-range-label');

    if (btn && menu) {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isShown = menu.classList.contains('show');
            menu.classList.toggle('show');
            btn.setAttribute('aria-expanded', !isShown);
        });

        const items = menu.querySelectorAll('.ca-dropdown-item');
        items.forEach(item => {
            item.addEventListener('click', async (e) => {
                e.stopPropagation();
                items.forEach(i => i.classList.remove('active'));
                item.classList.add('active');
                
                if (label) label.textContent = item.textContent.trim();
                menu.classList.remove('show');
                btn.setAttribute('aria-expanded', 'false');

                const range = item.getAttribute('data-range') || '30d';
                try {
                    const data = await dashboardApi.getDashboardMetrics(range);
                    renderKpiStats(data.stats);
                    renderDonutChart(data.applicationsByStatus);
                } catch(err) {
                    console.error('Failed to update stats for range:', range, err);
                }
            });
        });

        // Close when clicking outside
        document.addEventListener('click', () => {
            menu.classList.remove('show');
            btn.setAttribute('aria-expanded', 'false');
        });
    }

    // Select dropdown on Hiring Overview card
    const selectOverview = document.querySelector('.ca-select-sm');
    if (selectOverview) {
        selectOverview.addEventListener('change', async (e) => {
            const val = e.target.value;
            let overviewData = {
                months: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                applications: [120, 140, 135, 175, 150, 160],
                interviews: [45, 55, 50, 65, 58, 62],
                hires: [18, 22, 20, 28, 24, 26]
            };

            if (val.includes('12')) {
                overviewData = {
                    months: ['Oct', 'Nov', 'Dec', 'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                    applications: [95, 110, 105, 130, 145, 120, 140, 135, 175, 150, 160, 180],
                    interviews: [30, 40, 35, 48, 52, 45, 55, 50, 65, 58, 62, 70],
                    hires: [12, 16, 14, 20, 21, 18, 22, 20, 28, 24, 26, 30]
                };
            }

            renderBarChart(overviewData);
        });
    }
}

function renderDashboard(data) {
    if (!data) return;

    // Render 4 KPI Stat Cards
    renderKpiStats(data.stats);

    // Render Bar Chart (Hiring Overview)
    renderBarChart(data.hiringOverview);

    // Render Donut Chart (Applications by Status)
    renderDonutChart(data.applicationsByStatus);

    // Render Top Hiring Departments Progress List
    renderTopDepartments(data.topDepartments);

    // Render Tables & Lists
    renderRecentJobs(data.recentJobs);
    renderUpcomingInterviews(data.upcomingInterviews);
    renderLatestApplications(data.latestApplications);
    renderTeamMembers(data.teamMembers, data.totalTeamMembers);
    renderRecentActivity(data.recentActivity);
}

function renderKpiStats(stats) {
    if (!stats) return;

    // Total Applications
    const elAppVal = document.getElementById('kpi-app-val');
    const elAppTrend = document.getElementById('kpi-app-trend');
    if (elAppVal) elAppVal.textContent = Number(stats.totalApplications).toLocaleString();
    if (elAppTrend) elAppTrend.innerHTML = `↑ ${stats.totalApplicationsTrend}`;

    // Active Jobs
    const elJobsVal = document.getElementById('kpi-jobs-val');
    const elJobsTrend = document.getElementById('kpi-jobs-trend');
    if (elJobsVal) elJobsVal.textContent = stats.activeJobs;
    if (elJobsTrend) elJobsTrend.innerHTML = `↑ ${stats.activeJobsTrend}`;

    // Total Hires
    const elHiresVal = document.getElementById('kpi-hires-val');
    const elHiresTrend = document.getElementById('kpi-hires-trend');
    if (elHiresVal) elHiresVal.textContent = stats.totalHires;
    if (elHiresTrend) elHiresTrend.innerHTML = `↑ ${stats.totalHiresTrend}`;

    // Interviews Scheduled
    const elIntVal = document.getElementById('kpi-int-val');
    const elIntTrend = document.getElementById('kpi-int-trend');
    if (elIntVal) elIntVal.textContent = stats.interviewsScheduled;
    if (elIntTrend) elIntTrend.innerHTML = `↑ ${stats.interviewsScheduledTrend}`;
}

function renderBarChart(hiringOverview) {
    const canvas = document.getElementById('hiring-overview-canvas');
    if (!canvas || !hiringOverview) return;

    if (window.Chart) {
        if (hiringOverviewChartInstance) {
            hiringOverviewChartInstance.destroy();
        }

        const ctx = canvas.getContext('2d');
        hiringOverviewChartInstance = new window.Chart(ctx, {
            type: 'bar',
            data: {
                labels: hiringOverview.months,
                datasets: [
                    {
                        label: 'Applications',
                        data: hiringOverview.applications,
                        backgroundColor: '#3B82F6',
                        borderRadius: 4,
                        barPercentage: 0.65,
                        categoryPercentage: 0.7
                    },
                    {
                        label: 'Interviews',
                        data: hiringOverview.interviews,
                        backgroundColor: '#8B5CF6',
                        borderRadius: 4,
                        barPercentage: 0.65,
                        categoryPercentage: 0.7
                    },
                    {
                        label: 'Hires',
                        data: hiringOverview.hires,
                        backgroundColor: '#10B981',
                        borderRadius: 4,
                        barPercentage: 0.65,
                        categoryPercentage: 0.7
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: {
                        backgroundColor: '#0F172A',
                        titleFont: { family: 'Inter', size: 12, weight: '600' },
                        bodyFont: { family: 'Inter', size: 12 },
                        padding: 10,
                        cornerRadius: 8
                    }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { color: '#94A3B8', font: { family: 'Inter', size: 11, weight: '500' } }
                    },
                    y: {
                        min: 0,
                        max: 200,
                        ticks: {
                            color: '#94A3B8',
                            font: { family: 'Inter', size: 11, weight: '500' },
                            stepSize: 100
                        },
                        grid: {
                            color: '#F1F5F9'
                        }
                    }
                }
            }
        });
    } else {
        renderFallbackBarChart(canvas, hiringOverview);
    }
}

function renderFallbackBarChart(canvas, hiringOverview) {
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const rect = canvas.getBoundingClientRect();
    const width = rect.width || (canvas.parentElement ? canvas.parentElement.clientWidth : 300) || 300;
    const height = rect.height || (canvas.parentElement ? canvas.parentElement.clientHeight : 200) || 200;

    canvas.width = width * 2;
    canvas.height = height * 2;
    ctx.scale(2, 2);

    const padding = { top: 20, right: 10, bottom: 30, left: 35 };

    const chartW = width - padding.left - padding.right;
    const chartH = height - padding.top - padding.bottom;

    const months = hiringOverview.months;
    const apps = hiringOverview.applications;
    const ints = hiringOverview.interviews;
    const hires = hiringOverview.hires;
    const maxVal = 200;

    ctx.clearRect(0, 0, width, height);

    const ySteps = [0, 150, 200];
    ctx.font = '11px Inter, sans-serif';
    ctx.fillStyle = '#94A3B8';
    ctx.textAlign = 'right';

    ySteps.forEach(val => {
        const y = padding.top + chartH - (val / maxVal) * chartH;
        ctx.fillText(val.toString(), padding.left - 8, y + 4);

        ctx.strokeStyle = '#F1F5F9';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(padding.left, y);
        ctx.lineTo(width - padding.right, y);
        ctx.stroke();
    });

    const groupCount = months.length;
    const groupWidth = chartW / groupCount;
    const barWidth = 8;
    const barGap = 4;

    months.forEach((month, i) => {
        const groupX = padding.left + i * groupWidth + (groupWidth - (barWidth * 3 + barGap * 2)) / 2;

        const appH = (apps[i] / maxVal) * chartH;
        ctx.fillStyle = '#3B82F6';
        ctx.beginPath();
        ctx.roundRect(groupX, padding.top + chartH - appH, barWidth, appH, 3);
        ctx.fill();

        const intH = (ints[i] / maxVal) * chartH;
        ctx.fillStyle = '#8B5CF6';
        ctx.beginPath();
        ctx.roundRect(groupX + barWidth + barGap, padding.top + chartH - intH, barWidth, intH, 3);
        ctx.fill();

        const hireH = (hires[i] / maxVal) * chartH;
        ctx.fillStyle = '#10B981';
        ctx.beginPath();
        ctx.roundRect(groupX + (barWidth + barGap) * 2, padding.top + chartH - hireH, barWidth, hireH, 3);
        ctx.fill();

        ctx.fillStyle = '#94A3B8';
        ctx.textAlign = 'center';
        ctx.fillText(month, groupX + barWidth * 1.5 + barGap, height - 10);
    });
}

function renderDonutChart(data) {
    const canvas = document.getElementById('applications-status-canvas');
    if (!canvas || !data) return;

    if (window.Chart) {
        if (applicationsStatusChartInstance) {
            applicationsStatusChartInstance.destroy();
        }

        const ctx = canvas.getContext('2d');
        applicationsStatusChartInstance = new window.Chart(ctx, {
            type: 'doughnut',
            data: {
                labels: data.statuses.map(s => s.name),
                datasets: [{
                    data: data.statuses.map(s => s.count),
                    backgroundColor: data.statuses.map(s => s.color),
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
                        backgroundColor: '#0F172A',
                        padding: 10,
                        cornerRadius: 8,
                        callbacks: {
                            label: function(context) {
                                const status = data.statuses[context.dataIndex];
                                return `${status.name}: ${status.count} (${status.percentage})`;
                            }
                        }
                    }
                }
            }
        });
    } else {
        renderFallbackDonutChart(canvas, data);
    }

    // Donut Legend list rendering
    const legendContainer = document.getElementById('donut-legend-list');
    if (legendContainer) {
        legendContainer.innerHTML = data.statuses.map(s => `
            <div class="ca-status-row">
                <div class="ca-status-left">
                    <span class="ca-legend-dot" style="background-color: ${s.color}"></span>
                    <span>${s.name}</span>
                </div>
                <div class="ca-status-count">${s.count} (${s.percentage})</div>
            </div>
        `).join('');
    }
}

function renderFallbackDonutChart(canvas, data) {
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const rect = canvas.getBoundingClientRect();
    const width = rect.width || (canvas.parentElement ? canvas.parentElement.clientWidth : 150) || 150;
    const height = rect.height || (canvas.parentElement ? canvas.parentElement.clientHeight : 150) || 150;

    canvas.width = width * 2;
    canvas.height = height * 2;
    ctx.scale(2, 2);

    const centerX = width / 2;
    const centerY = height / 2;
    const radius = Math.min(centerX, centerY) - 8;
    const innerRadius = radius - 18;

    let startAngle = -Math.PI / 2;

    const total = data.total;
    data.statuses.forEach(status => {
        const sliceAngle = (status.count / total) * (Math.PI * 2);
        const endAngle = startAngle + sliceAngle;

        ctx.beginPath();
        ctx.arc(centerX, centerY, radius, startAngle, endAngle);
        ctx.arc(centerX, centerY, innerRadius, endAngle, startAngle, true);
        ctx.closePath();
        ctx.fillStyle = status.color;
        ctx.fill();

        startAngle = endAngle;
    });
}

function renderTopDepartments(depts) {
    const container = document.getElementById('top-departments-list');
    if (!container || !depts) return;

    container.innerHTML = depts.map(d => `
        <div class="ca-dept-item">
            <div class="ca-dept-meta">
                <span class="ca-dept-name">${d.name}</span>
                <span class="ca-dept-count">${d.count}</span>
            </div>
            <div class="ca-dept-track">
                <div class="ca-dept-fill" style="width: ${d.percentage}%;"></div>
            </div>
        </div>
    `).join('');
}

function renderRecentJobs(jobs) {
    const tbody = document.getElementById('recent-jobs-tbody');
    if (!tbody || !jobs) return;

    tbody.innerHTML = jobs.map(j => `
        <tr>
            <td>
                <div class="ca-job-title-cell">
                    <div class="ca-job-icon" style="background-color: ${j.iconBg}; color: ${j.iconColor};">${j.iconSvg}</div>
                    <span>${j.title}</span>
                </div>
            </td>
            <td>${j.department}</td>
            <td><strong>${j.applications}</strong></td>
            <td><span class="badge badge-active">${j.status}</span></td>
            <td>${j.date}</td>
            <td>
                <button type="button" class="ca-action-btn" title="More options">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                </button>
            </td>
        </tr>
    `).join('');
}

function renderUpcomingInterviews(interviews) {
    const container = document.getElementById('upcoming-interviews-list');
    if (!container || !interviews) return;

    container.innerHTML = interviews.map(i => `
        <div class="ca-interview-item">
            <div class="ca-interview-left">
                <div class="ca-date-box">
                    <span class="ca-date-month">${i.dateMonth}</span>
                    <span class="ca-date-day">${i.dateDay}</span>
                </div>
                <div class="ca-cand-avatar">${i.avatar}</div>
                <div class="ca-cand-info">
                    <span class="ca-cand-name">${i.candidate}</span>
                    <span class="ca-cand-role">${i.role}</span>
                </div>
            </div>
            <div class="ca-interview-right">
                <span class="ca-interview-time">${i.time}</span>
                <span class="badge ${i.stageClass}">${i.stage}</span>
                <button type="button" class="ca-action-btn">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                </button>
            </div>
        </div>
    `).join('');
}

function renderLatestApplications(apps) {
    const tbody = document.getElementById('latest-apps-tbody');
    if (!tbody || !apps) return;

    tbody.innerHTML = apps.map(a => `
        <tr>
            <td>
                <div class="ca-cand-cell">
                    <div class="ca-cand-avatar">${a.avatar}</div>
                    <span>${a.candidate}</span>
                </div>
            </td>
            <td>${a.position}</td>
            <td>${a.appliedOn}</td>
            <td><span class="badge ${a.statusClass}">${a.status}</span></td>
            <td>
                <button type="button" class="ca-action-btn">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                </button>
            </td>
        </tr>
    `).join('');
}

function renderTeamMembers(team, total) {
    const container = document.getElementById('team-members-summary');
    if (!container || !team) return;

    const itemsHtml = team.map(t => `
        <div class="ca-team-summary-item">
            <span class="ca-team-role-label">
                <span class="ca-team-icon-box">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                </span>
                ${t.role}
            </span>
            <span class="ca-team-count-val">${t.count}</span>
        </div>
    `).join('');

    const totalHtml = `
        <div class="ca-team-footer-row">
            <span>Total Members</span>
            <span>${total}</span>
        </div>
    `;

    container.innerHTML = `<div class="ca-team-summary-list">${itemsHtml}</div>${totalHtml}`;
}

function renderRecentActivity(activities) {
    const container = document.getElementById('recent-activity-feed');
    if (!container || !activities) return;

    container.innerHTML = activities.map(act => `
        <div class="ca-activity-item">
            <div class="ca-activity-icon" style="background-color: ${act.bg}; color: ${act.color};">${act.iconSvg}</div>
            <div class="ca-activity-content">
                <span class="ca-activity-title"><strong>${act.title}</strong> ${act.text}</span>
                <span class="ca-activity-time">${act.time}</span>
            </div>
        </div>
    `).join('');
}
