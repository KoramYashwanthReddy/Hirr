/**
 * HYRR Super Admin - Analytics Script
 * Feature: static/app/superadmin/analytics/
 */

let chartInstances = {};

document.addEventListener('DOMContentLoaded', async () => {
    await loadAnalyticsData();
    initAnalyticsCharts();

    const btnRefresh = document.getElementById('btnRefreshAnalytics');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            btnRefresh.classList.add('loading');
            await loadAnalyticsData();
            setTimeout(() => btnRefresh.classList.remove('loading'), 500);
        });
    }

    const btnResetFilters = document.querySelector('.sa-btn-reset-filters');
    if (btnResetFilters) {
        btnResetFilters.addEventListener('click', () => {
            const selects = document.querySelectorAll('.sa-filter-select');
            selects.forEach(s => s.selectedIndex = 0);
            window.switchAnalyticsTab('all');
        });
    }
});

async function loadAnalyticsData() {
    try {
        const data = await window.AnalyticsAPI.fetchOverview();
        if (data && data.metrics) {
            setVal('an-totalUsers', data.metrics.totalUsers);
            setVal('an-newUsers', data.metrics.newUsers);
            setVal('an-activeUsers', data.metrics.activeUsers);
            setVal('an-totalCompanies', data.metrics.totalCompanies);
            setVal('an-verifiedCompanies', data.metrics.verifiedCompanies);
            setVal('an-activeJobs', data.metrics.activeJobs);
            setVal('an-applications', data.metrics.applications);
            setVal('an-interviews', data.metrics.interviews);
            setVal('an-offers', data.metrics.offers);
            setVal('an-conversion', data.metrics.conversion);
        }
    } catch (err) {
        console.error("Analytics load error:", err);
    }
}

function setVal(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function initAnalyticsCharts() {
    // 1. User Growth & Registration Trend (Multi Line Chart)
    const ctxUserGrowth = document.getElementById('chartUserGrowth');
    if (ctxUserGrowth) {
        chartInstances.userGrowth = new Chart(ctxUserGrowth, {
            type: 'line',
            data: {
                labels: ['Sep 1', 'Sep 5', 'Sep 10', 'Sep 15', 'Sep 20', 'Sep 25', 'Sep 30'],
                datasets: [
                    {
                        label: 'Total Users',
                        data: [650, 920, 1150, 1400, 1620, 1800, 2000],
                        borderColor: '#2563eb',
                        backgroundColor: 'rgba(37, 99, 235, 0.05)',
                        borderWidth: 2,
                        tension: 0.35,
                        fill: true
                    },
                    {
                        label: 'New Users',
                        data: [120, 240, 310, 420, 480, 560, 620],
                        borderColor: '#16a34a',
                        backgroundColor: 'rgba(22, 163, 74, 0.05)',
                        borderWidth: 2,
                        tension: 0.35,
                        fill: true
                    },
                    {
                        label: 'Active Users',
                        data: [320, 450, 600, 720, 850, 980, 1100],
                        borderColor: '#9333ea',
                        backgroundColor: 'rgba(147, 51, 234, 0.05)',
                        borderWidth: 2,
                        tension: 0.35,
                        fill: true
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: true, position: 'top', align: 'start', labels: { boxWidth: 10, font: { family: 'Inter', size: 11 } } }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 10 } } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 10 } }, min: 0 }
                }
            }
        });
    }

    // 2. Job Category Distribution (Doughnut Chart)
    const ctxJobCat = document.getElementById('chartJobCategory');
    if (ctxJobCat) {
        chartInstances.jobCategory = new Chart(ctxJobCat, {
            type: 'doughnut',
            data: {
                labels: ['Engineering', 'Product', 'Design', 'Sales', 'Marketing', 'Operations', 'Others'],
                datasets: [{
                    data: [28.4, 18.7, 12.1, 15.3, 10.6, 8.9, 6.0],
                    backgroundColor: ['#ef4444', '#3b82f6', '#10b981', '#f97316', '#eab308', '#94a3b8', '#cbd5e1'],
                    borderWidth: 2,
                    borderColor: '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                plugins: {
                    legend: { display: false }
                }
            }
        });
    }

    // 3. Company Onboarding Trend (Multi Line Chart)
    const ctxCompanyTrend = document.getElementById('chartCompanyTrend');
    if (ctxCompanyTrend) {
        chartInstances.companyTrend = new Chart(ctxCompanyTrend, {
            type: 'line',
            data: {
                labels: ['Sep 1', 'Sep 5', 'Sep 10', 'Sep 15', 'Sep 20', 'Sep 25', 'Sep 30'],
                datasets: [
                    {
                        label: 'New Companies',
                        data: [22, 36, 45, 58, 67, 78, 88],
                        borderColor: '#2563eb',
                        backgroundColor: 'transparent',
                        borderWidth: 2,
                        tension: 0.35
                    },
                    {
                        label: 'Verified Companies',
                        data: [12, 22, 28, 35, 42, 52, 60],
                        borderColor: '#16a34a',
                        backgroundColor: 'transparent',
                        borderWidth: 2,
                        tension: 0.35
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: true, position: 'top', align: 'start', labels: { boxWidth: 10, font: { family: 'Inter', size: 11 } } }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 10 } } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 10 } }, min: 0 }
                }
            }
        });
    }

    // 4. Application Status Breakdown (Doughnut Chart)
    const ctxAppStatus = document.getElementById('chartAppStatus');
    if (ctxAppStatus) {
        chartInstances.appStatus = new Chart(ctxAppStatus, {
            type: 'doughnut',
            data: {
                labels: ['Submitted', 'Under Review', 'Shortlisted', 'Rejected', 'Withdrawn'],
                datasets: [{
                    data: [42.8, 24.1, 13.6, 14.3, 5.2],
                    backgroundColor: ['#3b82f6', '#06b6d4', '#10b981', '#ef4444', '#8b5cf6'],
                    borderWidth: 2,
                    borderColor: '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                plugins: {
                    legend: { display: false }
                }
            }
        });
    }
}

/**
 * Category Tab Switch Handler
 * Filters metric cards, charts, widgets, and reports by category.
 */
window.switchAnalyticsTab = function(category, btn) {
    // 1. Update tab button active states
    const tabs = document.querySelectorAll('.sa-analytics-tab-btn');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) {
        btn.classList.add('active');
    } else {
        const matchingBtn = document.querySelector(`.sa-analytics-tab-btn[data-tab="${category}"]`);
        if (matchingBtn) matchingBtn.classList.add('active');
    }

    // 2. Filter Sparkline Metric Cards
    const metricCards = document.querySelectorAll('.sa-metric-card-sm');
    let visibleMetricsCount = 0;
    metricCards.forEach(card => {
        const cat = card.getAttribute('data-category') || '';
        if (category === 'all' || cat.includes(category)) {
            card.style.display = 'flex';
            visibleMetricsCount++;
        } else {
            card.style.display = 'none';
        }
    });

    const metricsGrid = document.querySelector('.sa-analytics-metrics-grid');
    if (metricsGrid) {
        if (category === 'all') {
            metricsGrid.style.gridTemplateColumns = 'repeat(5, minmax(0, 1fr))';
        } else {
            metricsGrid.style.gridTemplateColumns = `repeat(${Math.max(visibleMetricsCount, 1)}, minmax(0, 1fr))`;
        }
    }

    // 3. Filter Chart Cards (Rows 1 and 2)
    const chartCards = document.querySelectorAll('.sa-analytics-card');
    chartCards.forEach(card => {
        const cat = card.getAttribute('data-category') || '';
        if (category === 'all' || cat.includes(category)) {
            card.style.display = 'flex';
        } else {
            card.style.display = 'none';
        }
    });

    const chartRows = document.querySelectorAll('.sa-charts-row');
    chartRows.forEach(row => {
        const visibleCards = Array.from(row.children).filter(c => c.style.display !== 'none');
        if (visibleCards.length === 1) {
            row.style.gridTemplateColumns = '1fr';
            row.style.display = 'grid';
        } else if (visibleCards.length === 2) {
            row.style.gridTemplateColumns = '1fr 1fr';
            row.style.display = 'grid';
        } else if (visibleCards.length === 3) {
            row.style.gridTemplateColumns = '1.25fr 1fr 1fr';
            row.style.display = 'grid';
        } else if (visibleCards.length === 0) {
            row.style.display = 'none';
        } else {
            row.style.display = 'grid';
            row.style.gridTemplateColumns = `repeat(${visibleCards.length}, 1fr)`;
        }
    });

    // 4. Filter Bottom Row Widgets
    const bottomRow = document.querySelector('.sa-bottom-row');
    if (bottomRow) {
        const visibleBottomCards = Array.from(bottomRow.children).filter(c => c.style.display !== 'none');
        if (visibleBottomCards.length === 1) {
            bottomRow.style.gridTemplateColumns = '1fr';
        } else if (visibleBottomCards.length === 2) {
            bottomRow.style.gridTemplateColumns = '1fr 1fr';
        } else {
            bottomRow.style.gridTemplateColumns = '1fr 1fr 1fr';
        }
        bottomRow.style.display = visibleBottomCards.length > 0 ? 'grid' : 'none';
    }

    // 5. Filter Report Items inside Reports card
    const reportItems = document.querySelectorAll('.sa-report-item');
    reportItems.forEach(item => {
        const cat = item.getAttribute('data-category') || '';
        if (category === 'all' || cat.includes(category)) {
            item.style.display = 'flex';
        } else {
            item.style.display = 'none';
        }
    });

    // 6. Trigger Chart.js resize & update for crisp canvas rendering
    setTimeout(() => {
        Object.values(chartInstances).forEach(chart => {
            if (chart && typeof chart.resize === 'function') {
                chart.resize();
                chart.update();
            }
        });
    }, 60);
};

