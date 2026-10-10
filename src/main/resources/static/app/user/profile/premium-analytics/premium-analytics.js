/**
 * Executive Talent Insights & Premium Analytics Controller (Analytics Only - One by One)
 * File: src/main/resources/static/app/user/profile/premium-analytics/premium-analytics.js
 */

let isComponentLoaded = false;
let chartInstances = {};

/**
 * Initialize Premium Analytics component by loading HTML into container and binding events
 */
export async function initPremiumAnalytics() {
    console.log("[Premium Analytics] Initializing module...");
    await ensureAnalyticsHtmlLoaded();
    bindAnalyticsEvents();

    // Support Hash-based page reload persistence (#analytics)
    window.addEventListener('hashchange', () => {
        if (window.location.hash === '#analytics' || window.location.hash === '#premium-analytics') {
            showPremiumAnalyticsView(false);
        } else if (window.location.hash === '' || window.location.hash === '#profile') {
            hidePremiumAnalyticsView(false);
        }
    });

    if (window.location.hash === '#analytics' || window.location.hash === '#premium-analytics') {
        showPremiumAnalyticsView(false);
    }
}

/**
 * Ensure template HTML is fetched and injected into #pf-premium-analytics-container
 */
async function ensureAnalyticsHtmlLoaded() {
    const container = document.getElementById("pf-premium-analytics-container");
    if (!container) return;

    if (container.children.length > 0 && isComponentLoaded) {
        return;
    }

    try {
        const response = await fetch("/app/user/profile/premium-analytics/premium-analytics.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isComponentLoaded = true;
            console.log("[Premium Analytics] HTML template loaded successfully.");
            bindAnalyticsEvents();
        } else {
            console.error("[Premium Analytics] Failed to fetch template:", response.status);
        }
    } catch (err) {
        console.error("[Premium Analytics] Error fetching template:", err);
    }
}

function bindAnalyticsEvents() {
    // Bind Back to Profile button
    const backBtn = document.getElementById("btn-pa-back-to-profile");
    if (backBtn && !backBtn.dataset.bound) {
        backBtn.dataset.bound = "true";
        backBtn.addEventListener("click", () => {
            hidePremiumAnalyticsView();
        });
    }

    // Bind Date Range Pills
    const rangeContainer = document.getElementById("pa-date-range-selector");
    if (rangeContainer && !rangeContainer.dataset.bound) {
        rangeContainer.dataset.bound = "true";
        const pills = rangeContainer.querySelectorAll(".pa-range-pill");
        pills.forEach(pill => {
            pill.addEventListener("click", (e) => {
                pills.forEach(p => p.classList.remove("active"));
                e.currentTarget.classList.add("active");
                const selectedRange = e.currentTarget.getAttribute("data-range");
                handleDateRangeChange(selectedRange);
            });
        });
    }

    // Bind Analytics Tabs Bar (Filter One by One)
    const tabsContainer = document.getElementById("pa-analytics-tabs");
    if (tabsContainer && !tabsContainer.dataset.bound) {
        tabsContainer.dataset.bound = "true";
        const tabBtns = tabsContainer.querySelectorAll(".pa-tab-btn");
        tabBtns.forEach(btn => {
            btn.addEventListener("click", (e) => {
                tabBtns.forEach(b => b.classList.remove("active"));
                e.currentTarget.classList.add("active");
                const selectedTab = e.currentTarget.getAttribute("data-tab");
                filterAnalyticsBlock(selectedTab);
            });
        });
    }

    // Bind Export Report Button
    const exportBtn = document.getElementById("btn-pa-export-report");
    if (exportBtn && !exportBtn.dataset.bound) {
        exportBtn.dataset.bound = "true";
        exportBtn.addEventListener("click", () => {
            alert("Exporting Executive Talent Insights Report (PDF format)...");
        });
    }

    // Bind Paid Card 1: Unlock Salary Benchmark Report
    const salaryBtn = document.getElementById("btn-unlock-salary-report");
    if (salaryBtn && !salaryBtn.dataset.bound) {
        salaryBtn.dataset.bound = "true";
        salaryBtn.addEventListener("click", () => {
            alert("Opening Paid Model Executive Salary & Compensation Benchmark Tool...");
        });
    }

    // Bind Paid Card 2: Boost Spotlight
    const boostBtn = document.getElementById("btn-activate-spotlight");
    if (boostBtn && !boostBtn.dataset.bound) {
        boostBtn.dataset.bound = "true";
        boostBtn.addEventListener("click", () => {
            alert("Activating Featured Candidate 2x Spotlight Boost...");
        });
    }
}

/**
 * Filter which analytics block is displayed ("one by one" or "all")
 */
function filterAnalyticsBlock(tab) {
    const blocks = {
        views: document.getElementById("block-profile-views"),
        impressions: document.getElementById("block-post-impressions"),
        search: document.getElementById("block-search-appearances"),
        recruiter: document.getElementById("block-recruiter-intensity"),
        demographics: document.getElementById("block-demographics")
    };

    Object.keys(blocks).forEach(key => {
        if (blocks[key]) {
            if (tab === 'all' || tab === key) {
                blocks[key].style.display = "flex";
            } else {
                blocks[key].style.display = "none";
            }
        }
    });

    // Re-render charts after layout visibility changes
    setTimeout(() => {
        renderAnalyticsCharts();
    }, 50);
}

/**
 * Switch from main Profile View to Premium Analytics View
 */
export async function showPremiumAnalyticsView(updateHash = true) {
    await ensureAnalyticsHtmlLoaded();

    const profileView = document.getElementById("pf-main-profile-view");
    const container = document.getElementById("pf-premium-analytics-container");
    const analyticsInner = document.getElementById("pf-premium-analytics-view");

    if (profileView && container) {
        profileView.style.display = "none";
        container.style.display = "block";
        if (analyticsInner) {
            analyticsInner.style.display = "block";
        }

        if (updateHash && window.location.hash !== '#analytics') {
            window.history.pushState(null, '', '#analytics');
        }

        window.scrollTo({ top: 0, behavior: "smooth" });
        console.log("[Premium Analytics] Switched view to Analytics-Only mode.");

        // Render full size interactive Chart.js graphs
        setTimeout(() => {
            renderAnalyticsCharts();
        }, 50);
    } else {
        console.warn("[Premium Analytics] Views not found in DOM.");
    }
}

/**
 * Switch from Premium Analytics View back to main Profile View
 */
export function hidePremiumAnalyticsView(updateHash = true) {
    const profileView = document.getElementById("pf-main-profile-view");
    const container = document.getElementById("pf-premium-analytics-container");

    if (profileView && container) {
        container.style.display = "none";
        profileView.style.display = "block";

        if (updateHash && window.location.hash === '#analytics') {
            window.history.pushState(null, '', window.location.pathname);
        }

        window.scrollTo({ top: 0, behavior: "smooth" });
        console.log("[Premium Analytics] Returned view to Main Profile.");
    }
}

/**
 * Sync user info from profile state into the header card
 */
export function syncUserProfileHeader(user) {
    if (!user) return;

    const nameEl = document.getElementById("pa-user-name");
    const avatarEl = document.getElementById("pa-user-avatar-el");
    const headlineEl = document.getElementById("pa-user-headline");
    const locationEl = document.getElementById("pa-user-location");

    if (nameEl && user.fullName) nameEl.textContent = user.fullName;
    if (headlineEl && user.headline) headlineEl.textContent = user.headline;
    if (locationEl && user.location) locationEl.textContent = user.location;
    if (avatarEl) {
        if (user.avatarUrl) {
            avatarEl.innerHTML = `<img src="${user.avatarUrl}" alt="${user.fullName || 'User'}">`;
        } else if (user.fullName) {
            const initials = user.fullName.split(" ").map(n => n[0]).join("").substring(0, 2).toUpperCase();
            avatarEl.textContent = initials;
        }
    }
}

function handleDateRangeChange(range) {
    console.log(`[Premium Analytics] Filter updated to: ${range}`);
    renderAnalyticsCharts(range);
}

/**
 * Render real interactive Chart.js graphs for full width analytics blocks
 */
function renderAnalyticsCharts(range = '30d') {
    if (typeof Chart === 'undefined') {
        console.warn("[Premium Analytics] Chart.js library not loaded yet.");
        return;
    }

    // 1. Full Profile Views Chart (Bar)
    const ctxViews = document.getElementById('pa-full-chart-views');
    if (ctxViews && ctxViews.offsetParent !== null) {
        if (chartInstances.fullViews) chartInstances.fullViews.destroy();
        chartInstances.fullViews = new Chart(ctxViews, {
            type: 'bar',
            data: {
                labels: ['Week 1', 'Week 2', 'Week 3', 'Week 4', 'Week 5', 'Week 6', 'Week 7'],
                datasets: [{
                    label: 'Profile Views',
                    data: [35, 48, 40, 65, 52, 90, 70],
                    backgroundColor: ['#93C5FD', '#93C5FD', '#93C5FD', '#60A5FA', '#60A5FA', '#0A66C2', '#2563EB'],
                    borderRadius: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true, mode: 'index', intersect: false }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#6B7280', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#6B7280', font: { size: 11 } } }
                }
            }
        });
    }

    // 2. Full Post Impressions Chart (Area Line)
    const ctxPost = document.getElementById('pa-full-chart-impressions');
    if (ctxPost && ctxPost.offsetParent !== null) {
        if (chartInstances.fullImpressions) chartInstances.fullImpressions.destroy();
        chartInstances.fullImpressions = new Chart(ctxPost, {
            type: 'line',
            data: {
                labels: ['Sep 1', 'Sep 5', 'Sep 10', 'Sep 15', 'Sep 20', 'Sep 25', 'Sep 30'],
                datasets: [{
                    label: 'Post Impressions',
                    data: [120, 240, 180, 410, 320, 680, 1084],
                    borderColor: '#4F46E5',
                    borderWidth: 2.5,
                    fill: true,
                    backgroundColor: 'rgba(79, 70, 229, 0.12)',
                    tension: 0.35,
                    pointRadius: 3,
                    pointHoverRadius: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#6B7280', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#6B7280', font: { size: 11 } } }
                }
            }
        });
    }

    // 3. Full Search Appearances Chart (Bar)
    const ctxSearch = document.getElementById('pa-full-chart-search');
    if (ctxSearch && ctxSearch.offsetParent !== null) {
        if (chartInstances.fullSearch) chartInstances.fullSearch.destroy();
        chartInstances.fullSearch = new Chart(ctxSearch, {
            type: 'bar',
            data: {
                labels: ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'],
                datasets: [{
                    label: 'Search Appearances',
                    data: [8, 14, 12, 19, 15, 7, 11],
                    backgroundColor: '#0891B2',
                    borderRadius: 5
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#6B7280', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#6B7280', font: { size: 11 } } }
                }
            }
        });
    }

    // 4. Full Recruiter Intensity Chart (Area Line)
    const ctxRecruiter = document.getElementById('pa-full-chart-recruiter');
    if (ctxRecruiter && ctxRecruiter.offsetParent !== null) {
        if (chartInstances.fullRecruiter) chartInstances.fullRecruiter.destroy();
        chartInstances.fullRecruiter = new Chart(ctxRecruiter, {
            type: 'line',
            data: {
                labels: ['Week 1', 'Week 2', 'Week 3', 'Week 4'],
                datasets: [{
                    label: 'Recruiter Outreach Views',
                    data: [450, 620, 890, 1200],
                    borderColor: '#9333EA',
                    borderWidth: 2.5,
                    fill: true,
                    backgroundColor: 'rgba(147, 51, 234, 0.12)',
                    tension: 0.35,
                    pointRadius: 4,
                    pointHoverRadius: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true }
                },
                scales: {
                    x: { grid: { display: false }, ticks: { color: '#6B7280', font: { size: 11 } } },
                    y: { grid: { color: '#F1F5F9' }, ticks: { color: '#6B7280', font: { size: 11 } } }
                }
            }
        });
    }

    // 5. Top Organizations Chart (Doughnut)
    const ctxOrgs = document.getElementById('pa-chart-top-orgs');
    if (ctxOrgs && ctxOrgs.offsetParent !== null) {
        if (chartInstances.orgs) chartInstances.orgs.destroy();
        chartInstances.orgs = new Chart(ctxOrgs, {
            type: 'doughnut',
            data: {
                labels: ['Google', 'Stripe', 'Microsoft', 'Amazon', 'Others'],
                datasets: [{
                    data: [38, 24, 19, 12, 7],
                    backgroundColor: ['#2563EB', '#9333EA', '#0891B2', '#D97706', '#9CA3AF'],
                    borderWidth: 2,
                    borderColor: '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '68%',
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true }
                }
            }
        });
    }

    // 6. Geographic Sourcing Origins Chart (Horizontal Bar)
    const ctxGeo = document.getElementById('pa-chart-geo-origins');
    if (ctxGeo && ctxGeo.offsetParent !== null) {
        if (chartInstances.geo) chartInstances.geo.destroy();
        chartInstances.geo = new Chart(ctxGeo, {
            type: 'bar',
            data: {
                labels: ['Bengaluru', 'US / Remote', 'Pune / Hyd'],
                datasets: [{
                    data: [52, 38, 10],
                    backgroundColor: ['#059669', '#2563EB', '#0D9488'],
                    borderRadius: 4
                }]
            },
            options: {
                indexAxis: 'y',
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false },
                    tooltip: { enabled: true }
                },
                scales: {
                    x: { display: false, max: 60 },
                    y: {
                        ticks: { font: { size: 11, weight: '500' }, color: '#4B5563' },
                        grid: { display: false }
                    }
                }
            }
        });
    }
}
