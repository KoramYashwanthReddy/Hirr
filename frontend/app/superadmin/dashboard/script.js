/**
 * HYRR Super Admin - Dashboard Script (API Connected)
 * Static Location: static/app/superadmin/dashboard/script.js
 */
let healthGaugeChartInstance = null;
let userGrowthChartInstance = null;
let rawGrowthTrendData = null;

// Access tokens are intentionally memory-only. Restore the session from the
// HttpOnly refresh cookie before loading dashboard APIs; synchronous
// localStorage guards cause a redirect loop after every full-page navigation.
const superAdminSessionReady = import('/js/api/auth-manager.js')
    .then(({ authManager }) => authManager.ensureSession())
    .catch(() => null);

document.addEventListener('DOMContentLoaded', async () => {
    const token = await superAdminSessionReady;
    if (!token) {
        window.location.replace('/auth/login/');
        return;
    }

    initLiveClock();
    loadUserProfile();

    // Load Real API Data from Backend
    await loadMetricsData();
    await loadAuditLogsData();
    await loadTopCompaniesData();
});

function initLiveClock() {
    const clockEl = document.getElementById('live-datetime');
    if (!clockEl) return;
    const update = () => {
        const now = new Date();
        const options = { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true };
        const timeStr = now.toLocaleDateString('en-US', options);
        clockEl.textContent = `${timeStr} (IST)`;
    };
    update();
    setInterval(update, 30000);
}

function loadUserProfile() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const user = JSON.parse(userStr);
            const nameEl = document.querySelector('.sa-user-name');
            const emailEl = document.querySelector('.sa-user-role');
            const avatarEl = document.querySelector('.sa-user-avatar');

            if (nameEl && user.fullName) nameEl.textContent = user.fullName;
            if (emailEl && user.email) emailEl.textContent = user.email;
            if (avatarEl && (user.fullName || user.username)) {
                const initials = (user.fullName || user.username).split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                avatarEl.textContent = initials;
            }
        }
    } catch (e) {
        // Fallback to default System Super Admin
    }
}

// Fetch Metric Statistics from Real Backend REST Endpoints
async function loadMetricsData() {
    let growthTrendData = null;

    try {
        // 1. Fetch Dashboard Main Metrics
        let metricsData = null;
        if (window.DashboardAPI) {
            metricsData = await window.DashboardAPI.fetchDashboardMetrics();
        } else if (window.superAdminApi && typeof window.superAdminApi.getDashboardMetrics === 'function') {
            const res = await window.superAdminApi.getDashboardMetrics();
            metricsData = res?.data || res;
        }

        if (metricsData) {
            const m = metricsData.data || metricsData;
            if (m.totalUsers !== undefined && m.totalUsers !== null) setVal('val-total-users', m.totalUsers);
            if (m.activeUsers !== undefined && m.activeUsers !== null) setVal('val-active-users', m.activeUsers);
            if (m.suspendedUsers !== undefined && m.suspendedUsers !== null) setVal('val-suspended-users', m.suspendedUsers);
            if (m.totalAdmins !== undefined && m.totalAdmins !== null) setVal('val-total-admins', m.totalAdmins);
            if (m.pendingDeletions !== undefined && m.pendingDeletions !== null) setVal('val-pending-deletions', m.pendingDeletions);
            if (m.pendingCorrections !== undefined && m.pendingCorrections !== null) setVal('val-pending-corrections', m.pendingCorrections);
            if (m.averageProfileCompletion !== undefined && m.averageProfileCompletion !== null) setVal('val-avg-profile-completion', m.averageProfileCompletion + '%');
            growthTrendData = m;
        }

        // 2. Fetch Company Stats
        let companyStats = null;
        if (window.DashboardAPI) {
            companyStats = await window.DashboardAPI.fetchCompanyStats();
        } else if (window.superAdminApi && typeof window.superAdminApi.getCompanyStats === 'function') {
            const res = await window.superAdminApi.getCompanyStats();
            companyStats = res?.data || res;
        }

        if (companyStats) {
            const c = companyStats.data || companyStats;
            if (c.verifiedCompanies !== undefined && c.verifiedCompanies !== null) {
                setVal('val-verified-companies', c.verifiedCompanies);
            }
            const pendingVal = c.pendingVerification !== undefined ? c.pendingVerification : c.pendingVerifications;
            if (pendingVal !== undefined && pendingVal !== null) {
                setVal('val-pending-verifications', pendingVal);
            }
        }

        // 3. Fetch System Diagnostics & Health
        let diagnostics = null;
        if (window.DashboardAPI) {
            diagnostics = await window.DashboardAPI.fetchSystemDiagnostics();
        } else if (window.superAdminApi && typeof window.superAdminApi.getSystemDiagnostics === 'function') {
            const res = await window.superAdminApi.getSystemDiagnostics();
            diagnostics = res?.data || res;
        }

        let currentUptimeScore = 99.8;
        if (diagnostics) {
            const d = diagnostics.data || diagnostics;
            const healthScoreRaw = d.uptimePercentage || d.healthScore || d.systemHealthScore || d.overallStatus || d.uptimeScore;
            if (healthScoreRaw !== undefined && healthScoreRaw !== null) {
                const parsedVal = parseFloat(String(healthScoreRaw).replace('%', ''));
                if (!isNaN(parsedVal)) {
                    currentUptimeScore = parsedVal;
                }
            }
            setVal('val-platform-health', `${currentUptimeScore.toFixed(1)}%`);

            if (d.activeIncidentsCount !== undefined) setVal('val-open-issues', d.activeIncidentsCount);
            else if (d.incidents && Array.isArray(d.incidents)) setVal('val-open-issues', d.incidents.length);
            else if (d.openIssues !== undefined) setVal('val-open-issues', d.openIssues);

            if (d.services && Array.isArray(d.services)) {
                updateServiceHealthStatuses(d.services);
            }
            if (d.lastUpdated) {
                const alertSubEl = document.querySelector('.sa-health-alert-sub');
                if (alertSubEl) alertSubEl.textContent = `Last checked: ${d.lastUpdated}`;
            }
        }
        initHealthGauge(currentUptimeScore);

    } catch (e) {
        console.warn('Metrics loading error:', e);
        initHealthGauge(99.8);
    }

    initUserGrowthChart(growthTrendData);
}

// Fetch Real Audit Activity Logs from REST API
async function loadAuditLogsData() {
    const tbody = document.getElementById('recent-audit-table-body');
    if (!tbody) return;

    try {
        let logs = null;
        if (window.DashboardAPI) {
            logs = await window.DashboardAPI.fetchRecentAuditLogs();
        } else if (window.superAdminApi && typeof window.superAdminApi.getAuditLogs === 'function') {
            const res = await window.superAdminApi.getAuditLogs(0, 5);
            logs = res?.data?.content || res?.data || res?.content || [];
        }

        const logList = Array.isArray(logs) ? logs : (logs?.content || logs?.data || []);
        if (logList && logList.length > 0) {
            tbody.innerHTML = logList.slice(0, 5).map(log => `
                <tr>
                    <td style="font-weight:500; color:#0F172A;">#${log.id || ''}</td>
                    <td style="color:#64748B;">${formatTime(log.timestamp || log.createdAt)}</td>
                    <td>${escapeHtml(log.actor || log.actorName || log.username || 'System')}</td>
                    <td><span class="sa-action-badge">${escapeHtml(log.action || log.actionType || 'ACTIVITY')}</span></td>
                    <td style="color:#64748B; font-size:0.78125rem; max-width:180px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${escapeHtml(log.details || log.target || log.targetEntity || 'System Audit Log')}</td>
                </tr>
            `).join('');
            return;
        }

        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:2rem 1rem; color:#64748B; font-size:0.875rem;">
                    No recent audit activity recorded
                </td>
            </tr>
        `;
    } catch (e) {
        console.warn('Audit log load error:', e);
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:2rem 1rem; color:#64748B; font-size:0.875rem;">
                    No recent audit activity recorded
                </td>
            </tr>
        `;
    }
}

// Fetch Real Top Organizations from REST API
async function loadTopCompaniesData() {
    const tbody = document.querySelector('.sa-org-table tbody');
    if (!tbody) return;

    try {
        let companiesList = [];
        if (window.DashboardAPI) {
            const res = await window.DashboardAPI.fetchTopCompanies();
            if (Array.isArray(res)) companiesList = res;
            else if (res && Array.isArray(res.content)) companiesList = res.content;
            else if (res && Array.isArray(res.data)) companiesList = res.data;
        } else if (window.superAdminApi && typeof window.superAdminApi.getCompanies === 'function') {
            const res = await window.superAdminApi.getCompanies(0, 5);
            const data = res?.data?.content || res?.data || res?.content;
            if (Array.isArray(data)) companiesList = data;
        }

        if (companiesList && companiesList.length > 0) {
            const bgColors = ['#0F172A', '#2563EB', '#7C3AED', '#059669', '#DC2626'];
            tbody.innerHTML = companiesList.slice(0, 5).map((comp, idx) => {
                const isVerified = String(comp.verification || comp.verificationStatus || comp.status).toUpperCase().includes('VERIF') || String(comp.verification || comp.status).toUpperCase().includes('APPROV') || comp.verification === true;
                const statusHtml = isVerified
                    ? `<span class="sa-status-pill-green"><span style="font-size:0.6rem;">●</span> Verified</span>`
                    : `<span class="sa-status-pill-orange"><span style="font-size:0.6rem;">●</span> Pending</span>`;

                const nameStr = comp.name || comp.legalRegisteredName || comp.companyName || `Company #${comp.id || idx + 1}`;
                const cleanAlpha = nameStr.replace(/[^a-zA-Z]/g, '');
                const initial = cleanAlpha ? cleanAlpha.charAt(0).toUpperCase() : 'C';
                const bgColor = bgColors[idx % bgColors.length];
                const userCount = comp.membersCount !== undefined && comp.membersCount !== null ? comp.membersCount : (comp.userCount !== undefined && comp.userCount !== null ? comp.userCount : (comp.totalUsers !== undefined && comp.totalUsers !== null ? comp.totalUsers : 0));

                return `
                    <tr class="sa-org-row">
                        <td style="font-weight:500; color:#64748B;">${idx + 1}</td>
                        <td>
                            <div class="sa-company-cell">
                                <div class="sa-company-logo" style="background:${bgColor};">${initial}</div>
                                <span style="font-weight:500; color:#0F172A;">${escapeHtml(nameStr)}</span>
                            </div>
                        </td>
                        <td style="font-weight:600; color:#0F172A;">${userCount}</td>
                        <td>${statusHtml}</td>
                        <td style="color:#64748B;">${formatDate(comp.createdAt || comp.joinedAt)}</td>
                    </tr>
                `;
            }).join('');
            return;
        }

        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:2rem 1rem; color:#64748B; font-size:0.875rem;">
                    No organizations found in database
                </td>
            </tr>
        `;
    } catch (e) {
        console.warn('Top companies load error:', e);
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:2rem 1rem; color:#64748B; font-size:0.875rem;">
                    No organizations found in database
                </td>
            </tr>
        `;
    }
}

function initUserGrowthChart(growthData) {
    rawGrowthTrendData = growthData;

    const selectEl = document.getElementById('user-growth-range-select');
    if (selectEl && !selectEl.dataset.listenerAttached) {
        selectEl.dataset.listenerAttached = 'true';
        selectEl.addEventListener('change', (e) => {
            renderGrowthChartByRange(e.target.value);
        });
    }

    const defaultRange = selectEl ? selectEl.value : '9m';
    renderGrowthChartByRange(defaultRange);
}

function renderGrowthChartByRange(rangeKey) {
    const canvas = document.getElementById('userGrowthChart');
    if (!canvas) return;

    let labels = [];
    let totalUsers = [];
    let activeUsers = [];

    let datasetSource = null;
    if (rawGrowthTrendData) {
        if (rangeKey === '30d') {
            datasetSource = rawGrowthTrendData.userGrowthTrend || rawGrowthTrendData.trend30d || (Array.isArray(rawGrowthTrendData) ? rawGrowthTrendData : null);
        } else if (rangeKey === '6m') {
            datasetSource = rawGrowthTrendData.userGrowthTrend6m || rawGrowthTrendData.trend6m;
        } else {
            datasetSource = rawGrowthTrendData.userGrowthTrend9m || rawGrowthTrendData.trend9m;
        }
    }

    if (datasetSource && Array.isArray(datasetSource) && datasetSource.length > 0) {
        labels = datasetSource.map(d => d.date || d.month || d.label || '');
        totalUsers = datasetSource.map(d => d.totalUsers !== undefined ? d.totalUsers : 0);
        activeUsers = datasetSource.map(d => d.activeUsers !== undefined ? d.activeUsers : 0);
    } else {
        const currentTotal = parseInt(document.getElementById('val-total-users')?.textContent || '0', 10);
        const currentActive = parseInt(document.getElementById('val-active-users')?.textContent || '0', 10);

        if (rangeKey === '30d') {
            labels = ['Day 1', 'Day 5', 'Day 10', 'Day 15', 'Day 20', 'Day 25', 'Today'];
            totalUsers = [0, 0, 0, 0, 0, 0, currentTotal];
            activeUsers = [0, 0, 0, 0, 0, 0, currentActive];
        } else if (rangeKey === '6m') {
            labels = ['M-5', 'M-4', 'M-3', 'M-2', 'M-1', 'Current'];
            totalUsers = [0, 0, 0, 0, 0, currentTotal];
            activeUsers = [0, 0, 0, 0, 0, currentActive];
        } else {
            labels = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
            totalUsers = [0, 0, 0, 0, 0, 0, 0, 0, currentTotal];
            activeUsers = [0, 0, 0, 0, 0, 0, 0, 0, currentActive];
        }
    }

    if (userGrowthChartInstance) {
        userGrowthChartInstance.destroy();
    }

    userGrowthChartInstance = new Chart(canvas, {
        type: 'bar',
        data: {
            labels: labels,
            datasets: [
                {
                    label: 'Total Users',
                    data: totalUsers,
                    backgroundColor: '#CBD5E1',
                    borderRadius: 4,
                    barPercentage: 0.6,
                    categoryPercentage: 0.7
                },
                {
                    label: 'Active Users',
                    data: activeUsers,
                    backgroundColor: '#0F172A',
                    borderRadius: 4,
                    barPercentage: 0.6,
                    categoryPercentage: 0.7
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: {
                    position: 'top',
                    align: 'end',
                    labels: {
                        usePointStyle: true,
                        boxWidth: 8,
                        font: { size: 12, weight: '500' }
                    }
                },
                tooltip: {
                    backgroundColor: '#0F172A',
                    titleFont: { size: 13, weight: '600' },
                    bodyFont: { size: 12 },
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
                    border: { dash: [4, 4] },
                    grid: { color: '#F1F5F9' },
                    ticks: { color: '#64748B', font: { size: 11 }, precision: 0 }
                }
            }
        }
    });
}

// Render Platform Health Donut Ring Gauge
function initHealthGauge(uptimePct = 99.8) {
    const canvas = document.getElementById('healthGaugeChart');
    if (!canvas) return;

    const remaining = Math.max(0, 100 - uptimePct);

    if (healthGaugeChartInstance) {
        healthGaugeChartInstance.destroy();
    }

    healthGaugeChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            datasets: [{
                data: [uptimePct, remaining],
                backgroundColor: ['#10B981', '#E2E8F0'],
                borderWidth: 0
            }]
        },
        options: {
            responsive: false,
            cutout: '80%',
            plugins: {
                tooltip: { enabled: false }
            }
        }
    });

    const valEl = document.querySelector('.sa-gauge-val');
    if (valEl) valEl.textContent = `${uptimePct.toFixed(1)}%`;
}

function updateServiceHealthStatuses(services) {
    if (!Array.isArray(services)) return;
    const serviceItems = document.querySelectorAll('.sa-service-item');
    services.forEach(s => {
        const name = (s.serviceName || s.name || '').toLowerCase();
        serviceItems.forEach(item => {
            const itemText = item.textContent.toLowerCase();
            if (itemText.includes(name) || (name.includes('api') && itemText.includes('api')) || (name.includes('db') && itemText.includes('database')) || (name.includes('storage') && itemText.includes('storage')) || (name.includes('email') && itemText.includes('email')) || (name.includes('job') && itemText.includes('background'))) {
                const statusEl = item.querySelector('.sa-service-status');
                const dotEl = item.querySelector('.sa-service-dot-name span');
                if (statusEl) statusEl.textContent = s.status || 'Operational';
                if (dotEl) {
                    if ((s.status || '').toUpperCase().includes('DEGRADED')) {
                        dotEl.className = 'sa-dot-orange';
                    } else if ((s.status || '').toUpperCase().includes('DOWN') || (s.status || '').toUpperCase().includes('OFFLINE')) {
                        dotEl.className = 'sa-dot-red';
                    } else {
                        dotEl.className = 'sa-dot-green';
                    }
                }
            }
        });
    });
}

function setVal(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function formatTime(isoStr) {
    if (!isoStr) return '--:--:--';
    try {
        const d = new Date(isoStr);
        if (isNaN(d.getTime())) return String(isoStr);
        return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false });
    } catch (e) {
        return String(isoStr);
    }
}

function formatDate(isoStr) {
    if (!isoStr) return 'N/A';
    try {
        const d = new Date(isoStr);
        if (isNaN(d.getTime())) return String(isoStr);
        return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    } catch (e) {
        return String(isoStr);
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
