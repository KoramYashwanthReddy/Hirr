// ==================================================
// COMPANY OWNER DASHBOARD JS (STITCH DESIGN SYSTEM)
// Location: company-owner/dashboard/dashboard.js
// ==================================================

import { dashboardApi } from './dashboard.api.js';
import { storage } from '/js/core/storage.js';

window._coDashboardTrends = null;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initDashboard() {
    setupDashboardStatus();
    populateGreeting();
    setupDateRangeFilters();
    setupActionInteractions();
    animateProgressBars();
    animateNumberCounters();
    initOverviewChart();
    await loadDashboardData();
}

function setupDashboardStatus() {
    const retryButton = document.getElementById('co-dashboard-retry');
    retryButton?.addEventListener('click', () => {
        void loadDashboardData();
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboard);
} else {
    initDashboard();
}

// ==================================================
// GREETING & USER CONTEXT
// ==================================================
function populateGreeting() {
    const user = dashboardApi.getCurrentUser();
    const greetingEl = document.getElementById('co-greeting-name');
    const companyDisplayEl = document.getElementById('co-company-display-name');

    if (companyDisplayEl) {
        const storedCompany = localStorage.getItem('hyrr_company_name');
        if (storedCompany) {
            companyDisplayEl.textContent = storedCompany;
        }
    }

    if (!greetingEl) return;

    if (user && (user.fullName || user.name) && user.name !== 'Company Owner' && user.name !== 'COMPANY_OWNER') {
        const fullName = user.fullName || user.name;
        greetingEl.textContent = fullName.split(' ')[0];
    } else {
        const rawUser = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
        if (rawUser) {
            try {
                const parsed = JSON.parse(rawUser);
                const n = parsed.fullName || parsed.name || (parsed.email ? parsed.email.split('@')[0] : 'Workspace Owner');
                greetingEl.textContent = n.split(' ')[0];
                return;
            } catch (e) {}
        }
        greetingEl.textContent = 'Workspace Owner';
    }
}

// ==================================================
// ANIMATE PROGRESS & SEGMENT BARS ON LOAD
// ==================================================
function animateProgressBars() {
    requestAnimationFrame(() => {
        // Funnel & Department bars
        document.querySelectorAll('.anim-bar').forEach(bar => {
            const targetWidth = bar.getAttribute('data-width') || '0%';
            setTimeout(() => {
                bar.style.width = targetWidth;
            }, 100);
        });

        // Sourcing segmented bars
        document.querySelectorAll('.anim-seg').forEach(seg => {
            const targetWidth = seg.getAttribute('data-width') || '0%';
            setTimeout(() => {
                seg.style.width = targetWidth;
            }, 150);
        });
    });
}

// ==================================================
// ANIMATE KPI NUMBER COUNTERS
// ==================================================
function animateNumberCounters() {
    const counters = document.querySelectorAll('.counter-num');
    counters.forEach(counter => {
        const target = parseInt(counter.getAttribute('data-target') || counter.textContent.replace(/,/g, ''), 10);
        if (isNaN(target)) return;

        const duration = 1000;
        const startTime = performance.now();

        function updateCount(currentTime) {
            const elapsed = currentTime - startTime;
            const progress = Math.min(elapsed / duration, 1);
            const easeProgress = 1 - Math.pow(1 - progress, 3);
            const currentVal = Math.floor(easeProgress * target);

            counter.textContent = currentVal.toLocaleString();

            if (progress < 1) {
                requestAnimationFrame(updateCount);
            } else {
                counter.textContent = target.toLocaleString();
            }
        }

        requestAnimationFrame(updateCount);
    });
}

// ==================================================
// DATE RANGE FILTER CONTROLS (HEADER)
// ==================================================
function setupDateRangeFilters() {
    const filterContainer = document.getElementById('co-date-filters');
    if (!filterContainer) return;

    filterContainer.addEventListener('click', (e) => {
        const btn = e.target.closest('.co-filter-btn');
        if (!btn) return;

        filterContainer.querySelectorAll('.co-filter-btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');

        const range = btn.dataset.range;
        handleDateRangeChange(range);
    });
}

function handleDateRangeChange(range) {
    const targets = {
        today: { jobs: 24, apps: 88, candidates: 34, interviews: 3, offers: 2 },
        '7d': { jobs: 24, apps: 312, candidates: 148, interviews: 12, offers: 8 },
        '30d': { jobs: 24, apps: 1248, candidates: 486, interviews: 32, offers: 29 },
        '12m': { jobs: 24, apps: 14890, candidates: 4620, interviews: 412, offers: 184 }
    };

    const cfg = targets[range] || targets['30d'];

    updateCounterValue('stat-active-jobs', cfg.jobs);
    updateCounterValue('stat-total-apps', cfg.apps);
    updateCounterValue('stat-candidates', cfg.candidates);
    updateCounterValue('stat-interviews', cfg.interviews);
    updateCounterValue('stat-offers', cfg.offers);
}

function updateCounterValue(elId, targetNum) {
    const el = document.getElementById(elId);
    if (!el) return;
    el.setAttribute('data-target', targetNum);

    const startVal = parseInt(el.textContent.replace(/,/g, ''), 10) || 0;
    const duration = 600;
    const startTime = performance.now();

    function step(now) {
        const elapsed = now - startTime;
        const p = Math.min(elapsed / duration, 1);
        const ease = 1 - Math.pow(1 - p, 3);
        const val = Math.floor(startVal + (targetNum - startVal) * ease);
        el.textContent = val.toLocaleString();

        if (p < 1) {
            requestAnimationFrame(step);
        } else {
            el.textContent = targetNum.toLocaleString();
        }
    }

    requestAnimationFrame(step);
}

// ==================================================
// DYNAMIC INTERACTIVE CHART.JS LINE GRAPH
// ==================================================
let overviewChartInstance = null;

export function initOverviewChart() {
    const canvas = document.getElementById('coOverviewChartCanvas');
    const fallbackSvg = document.getElementById('coOverviewFallbackSvg');
    if (!canvas) return;

    if (typeof Chart === 'undefined') {
        if (fallbackSvg) fallbackSvg.style.display = 'block';
        canvas.style.display = 'none';
        return;
    }

    try {
        if (fallbackSvg) fallbackSvg.style.display = 'none';
        canvas.style.display = 'block';

        const ctx = canvas.getContext('2d');
        if (overviewChartInstance) {
            overviewChartInstance.destroy();
        }

        let appsData = [0, 0, 0, 0, 0, 0, 0];
        let interviewsData = [0, 0, 0, 0, 0, 0, 0];
        let offersData = [0, 0, 0, 0, 0, 0, 0];
        let hiredData = [0, 0, 0, 0, 0, 0, 0];

        if (window._coDashboardTrends && window._coDashboardTrends.chartData) {
            appsData = window._coDashboardTrends.chartData.applications || appsData;
            interviewsData = window._coDashboardTrends.chartData.interviews || interviewsData;
            offersData = window._coDashboardTrends.chartData.offers || offersData;
            hiredData = window._coDashboardTrends.chartData.hired || hiredData;
        }

        overviewChartInstance = new Chart(ctx, {
            type: 'line',
            data: {
                labels: ['W1', 'W2', 'W3', 'W4', 'W5', 'W6', 'Today'],
                datasets: [
                    {
                        label: 'Applications',
                        data: appsData,
                        borderColor: '#2563EB',
                        backgroundColor: 'rgba(37, 99, 235, 0.08)',
                        fill: true,
                        tension: 0.35,
                        borderWidth: 2.5,
                        pointBackgroundColor: '#2563EB',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    },
                    {
                        label: 'Interviews',
                        data: interviewsData,
                        borderColor: '#10B981',
                        backgroundColor: 'transparent',
                        fill: false,
                        tension: 0.35,
                        borderWidth: 2.5,
                        pointBackgroundColor: '#10B981',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    },
                    {
                        label: 'Offers',
                        data: offersData,
                        borderColor: '#F59E0B',
                        backgroundColor: 'transparent',
                        fill: false,
                        tension: 0.35,
                        borderWidth: 2.5,
                        pointBackgroundColor: '#F59E0B',
                        pointBorderColor: '#FFFFFF',
                        pointBorderWidth: 2,
                        pointRadius: 4,
                        pointHoverRadius: 6
                    },
                    {
                        label: 'Hired',
                        data: hiredData,
                        borderColor: '#8B5CF6',
                        backgroundColor: 'transparent',
                        fill: false,
                        tension: 0.35,
                        borderWidth: 2.5,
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
                interaction: {
                    mode: 'index',
                    intersect: false
                },
                plugins: {
                    legend: { display: false },
                    tooltip: {
                        backgroundColor: '#0F172A',
                        titleFont: { family: 'Inter', size: 12, weight: '600' },
                        bodyFont: { family: 'Inter', size: 12 },
                        padding: 10,
                        cornerRadius: 8,
                        usePointStyle: true
                    }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { display: false }
                    },
                    y: {
                        grid: { display: false },
                        border: { display: false },
                        ticks: { display: false },
                        min: 0,
                        max: 200
                    }
                }
            }
        });
    } catch(err) {
        console.warn('Falling back to native SVG graph rendering:', err);
        if (fallbackSvg) fallbackSvg.style.display = 'block';
        canvas.style.display = 'none';
    }
}

// ==================================================
// ACTION INTERACTIONS (JOIN ROOM, FEED FILTER, ETC.)
// ==================================================
function setupActionInteractions() {
    const feedToggle = document.getElementById('co-header-feed-toggle');
    if (feedToggle) {
        feedToggle.addEventListener('click', (e) => {
            const btn = e.target.closest('.co-header-tab');
            if (!btn) return;
            feedToggle.querySelectorAll('.co-header-tab').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
        });
    }

    const exportBtn = document.getElementById('co-btn-export-report');
    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            window.print();
        });
    }

    const filterFeedBtn = document.getElementById('co-btn-filter-feed');
    if (filterFeedBtn) {
        filterFeedBtn.addEventListener('click', (e) => {
            e.preventDefault();
            const list = document.getElementById('co-activity-list');
            if (list) {
                list.style.opacity = '0.4';
                setTimeout(() => {
                    list.style.opacity = '1';
                }, 200);
            }
        });
    }
}

// ==================================================
// BACKEND DATA SYNC
// ==================================================
async function loadDashboardData() {
    setDashboardStatus('loading', 'Loading workspace metrics…');
    try {
        const contextResponse = await dashboardApi.getActiveContext();
        const context = contextResponse?.data || contextResponse;
        const companyId = Number(context?.companyId);
        if (!context?.hasEligibleMemberships || !Number.isSafeInteger(companyId) || companyId <= 0) {
            throw new Error('No eligible company workspace is available for this account.');
        }
        storage.setActiveCompanyId(companyId);

        const res = await dashboardApi.getDashboardMetrics(companyId);
        if (!res?.data) throw new Error('Workspace metrics were not returned by the server.');
        bindMetrics(res.data);
        setDashboardStatus('success', 'Workspace metrics loaded.');
    } catch (err) {
        const status = Number(err?.status || 0);
        if (status === 401) {
            window.location.replace('/auth/login/?redirect=' + encodeURIComponent(window.location.pathname));
            return;
        }
        const message = status === 403
            ? 'You do not have permission to view this company workspace.'
            : (err instanceof Error ? err.message : 'The dashboard could not be loaded. Please try again.');
        setDashboardStatus('error', message);
        console.warn('[CompanyDashboard] Load failed', { status, message });
    }
}

function setDashboardStatus(state, message) {
    const statusEl = document.getElementById('co-dashboard-status');
    if (!statusEl) return;
    statusEl.dataset.state = state;
    statusEl.setAttribute('aria-busy', state === 'loading' ? 'true' : 'false');
    const messageEl = statusEl.querySelector('[data-dashboard-status-message]');
    if (messageEl) messageEl.textContent = message;
    const retryButton = document.getElementById('co-dashboard-retry');
    if (retryButton) retryButton.hidden = state !== 'error';
}

function bindMetrics(data) {
    if (!data) return;

    // Greeting Owner Name & Company Name
    if (data.ownerName) {
        const greetingEl = document.getElementById('co-greeting-name');
        if (greetingEl) greetingEl.textContent = data.ownerName.split(' ')[0];
    }
    if (data.companyName) {
        const compEl = document.getElementById('co-company-display-name');
        if (compEl) compEl.textContent = data.companyName;
    }

    // 1. Top 5 KPI Cards
    if (data.kpis) {
        if (data.kpis.activeJobs && data.kpis.activeJobs.value !== undefined) {
            updateCounterValue('stat-active-jobs', data.kpis.activeJobs.value);
        }
        if (data.kpis.totalApplications && data.kpis.totalApplications.value !== undefined) {
            updateCounterValue('stat-total-apps', data.kpis.totalApplications.value);
        }
        if (data.kpis.candidates && data.kpis.candidates.value !== undefined) {
            updateCounterValue('stat-candidates', data.kpis.candidates.value);
        }
        if (data.kpis.scheduledInterviews && data.kpis.scheduledInterviews.value !== undefined) {
            updateCounterValue('stat-interviews', data.kpis.scheduledInterviews.value);
        }
        if (data.kpis.offersHired && data.kpis.offersHired.value !== undefined) {
            updateCounterValue('stat-offers', data.kpis.offersHired.value);
        }
    } else {
        updateCounterValue('stat-active-jobs', data.activeJobs || 0);
        updateCounterValue('stat-total-apps', data.totalApplications || 0);
        updateCounterValue('stat-candidates', data.candidates || 0);
        updateCounterValue('stat-interviews', data.interviewsScheduled || 0);
        updateCounterValue('stat-offers', data.offers || 0);
    }

    // 2. Action Items
    if (data.actionItems && Array.isArray(data.actionItems) && data.actionItems.length > 0) {
        const grid = document.querySelector('.co-attention-grid');
        if (grid) {
            grid.innerHTML = data.actionItems.map(item => `
                <div class="co-attention-card border-${item.badgeClass || 'amber'}">
                    <div class="co-attention-card-top">
                        <span class="co-tag ${item.badgeClass || 'amber'}">${item.type}</span>
                        <span class="co-tag-meta">${item.tagMeta}</span>
                    </div>
                    <h3 class="co-attention-card-title">${escapeHtml(item.title)}</h3>
                    <p class="co-attention-card-desc">${escapeHtml(item.description)}</p>
                    <a href="${escapeInternalPath(item.link)}" class="co-attention-link">
                        <span>${escapeHtml(item.linkText || 'View')}</span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>
                    </a>
                </div>
            `).join('');
        }
    }

    // 3. Trends Graph
    if (data.trends) {
        window._coDashboardTrends = data.trends;
        initOverviewChart();
    }

    // 4. Hiring Funnel
    if (data.hiringFunnel) {
        const appsCountEl = document.getElementById('funnel-apps-count');
        const appsBarEl = document.getElementById('funnel-apps-bar');
        const scrCountEl = document.getElementById('funnel-screened-count');
        const scrBarEl = document.getElementById('funnel-screened-bar');
        const intCountEl = document.getElementById('funnel-interviewed-count');
        const intBarEl = document.getElementById('funnel-interviewed-bar');
        const offCountEl = document.getElementById('funnel-offers-count');
        const offBarEl = document.getElementById('funnel-offers-bar');
        const hrdCountEl = document.getElementById('funnel-hired-count');
        const hrdBarEl = document.getElementById('funnel-hired-bar');
        const timeToHireEl = document.getElementById('funnel-time-to-hire');
        const offerAccEl = document.getElementById('funnel-offer-acceptance');

        if (timeToHireEl) timeToHireEl.textContent = data.hiringFunnel.avgTimeToHire || '—';
        if (offerAccEl) offerAccEl.textContent = data.hiringFunnel.offerAcceptance || '—';

        if (Array.isArray(data.hiringFunnel.stages)) {
            const stages = data.hiringFunnel.stages;
            if (stages[0] && appsCountEl) {
                appsCountEl.innerHTML = `${Number(stages[0].count || 0).toLocaleString()} <span class="co-funnel-pct">(${stages[0].percentage})</span>`;
                if (appsBarEl) appsBarEl.setAttribute('data-width', stages[0].barWidth || '0%');
            }
            if (stages[1] && scrCountEl) {
                scrCountEl.innerHTML = `${Number(stages[1].count || 0).toLocaleString()} <span class="co-funnel-pct">(${stages[1].percentage})</span>`;
                if (scrBarEl) scrBarEl.setAttribute('data-width', stages[1].barWidth || '0%');
            }
            if (stages[2] && intCountEl) {
                intCountEl.innerHTML = `${Number(stages[2].count || 0).toLocaleString()} <span class="co-funnel-pct">(${stages[2].percentage})</span>`;
                if (intBarEl) intBarEl.setAttribute('data-width', stages[2].barWidth || '0%');
            }
            if (stages[3] && offCountEl) {
                offCountEl.innerHTML = `${Number(stages[3].count || 0).toLocaleString()} <span class="co-funnel-pct">(${stages[3].percentage})</span>`;
                if (offBarEl) offBarEl.setAttribute('data-width', stages[3].barWidth || '0%');
            }
            if (stages[4] && hrdCountEl) {
                hrdCountEl.innerHTML = `${Number(stages[4].count || 0).toLocaleString()} <span class="co-funnel-pct">(${stages[4].percentage})</span>`;
                if (hrdBarEl) hrdBarEl.setAttribute('data-width', stages[4].barWidth || '0%');
            }
        }
    }

    // 5. Job Pipeline Performance Table
    const tbody = document.getElementById('co-pipeline-tbody');
    if (tbody) {
        if (data.jobPipeline && Array.isArray(data.jobPipeline.jobs) && data.jobPipeline.jobs.length > 0) {
            tbody.innerHTML = data.jobPipeline.jobs.map(j => `
                <tr class="table-row-hover" onclick="window.location.href='/app/company-owner/recruitment/jobs/'">
                    <td>
                        <div class="co-job-cell">
                            <div class="co-job-icon-badge ${j.colorClass || ''}">${escapeHtml(j.initials || 'JD')}</div>
                            <div class="co-job-cell-title">${escapeHtml(j.title)}</div>
                        </div>
                    </td>
                    <td><span class="co-dept-name-text">${escapeHtml(j.department)}</span></td>
                    <td class="text-right">${j.apps}</td>
                    <td><span class="co-pill-status ${j.statusClass || 'green'}"><span class="dot"></span>${escapeHtml(j.status || 'Active')}</span></td>
                    <td class="text-center" onclick="event.stopPropagation();"><button class="co-action-dots" title="More options">⋮</button></td>
                </tr>
            `).join('');
        } else {
            tbody.innerHTML = `
                <tr id="co-empty-jobs-row">
                    <td colspan="5" style="text-align:center; padding: 28px 16px; color: var(--co-text-muted, #94a3b8); font-size: 13px;">
                        No active job requisitions published yet. Post your first job to start receiving candidates.
                    </td>
                </tr>
            `;
        }
    }

    // 6. Upcoming Interviews
    const agendaList = document.getElementById('co-agenda-list');
    if (agendaList) {
        if (data.upcomingInterviews && Array.isArray(data.upcomingInterviews) && data.upcomingInterviews.length > 0) {
            agendaList.innerHTML = data.upcomingInterviews.map(inv => `
                <div class="co-agenda-item">
                    <div class="co-agenda-time">${escapeHtml(inv.time || '10:00 AM')}</div>
                    <div class="co-agenda-profile">
                        <div class="co-agenda-avatar ${inv.avatarClass || ''}">${escapeHtml(inv.initials || 'CD')}</div>
                        <div>
                            <div class="co-agenda-name">${escapeHtml(inv.name)}</div>
                            <div class="co-agenda-role">${escapeHtml(inv.role)}</div>
                        </div>
                    </div>
                    <span class="co-agenda-tag ${inv.tagClass || 'blue'}">${escapeHtml(inv.type || 'Interview')}</span>
                </div>
            `).join('');
        } else {
            agendaList.innerHTML = `
                <div style="text-align:center; padding: 24px 16px; color: var(--co-text-muted, #94a3b8); font-size: 13px;">
                    No interviews scheduled for today.
                </div>
            `;
        }
    }

    // 7. Recent Activity Feed
    const actStream = document.getElementById('co-activity-stream') || document.getElementById('co-activity-list');
    if (actStream) {
        if (data.recentActivity && Array.isArray(data.recentActivity) && data.recentActivity.length > 0) {
            actStream.innerHTML = data.recentActivity.map(act => `
                <div class="co-activity-feed-item">
                    <div class="co-feed-icon ${act.iconColor || 'blue'}">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                    </div>
                    <div class="co-feed-body">
                        <div class="co-feed-title"><span class="co-feed-person">${escapeHtml(act.person || 'Candidate')}</span> ${escapeHtml(act.text || 'updated application')} ${act.targetTitle ? `<strong>${escapeHtml(act.targetTitle)}</strong>` : ''}</div>
                        <div class="co-feed-meta">${escapeHtml(act.stageTag || '')} · ${escapeHtml(act.timeAgo || 'Recently')}</div>
                    </div>
                </div>
            `).join('');
        } else {
            actStream.innerHTML = `
                <div style="text-align:center; padding: 24px 16px; color: var(--co-text-muted, #94a3b8); font-size: 13px;">
                    No recent recruitment activity. Activities will appear as candidates apply.
                </div>
            `;
        }
    }

    // 8. Top Leading Candidates
    const candMiniList = document.getElementById('co-candidate-mini-list') || document.querySelector('.co-candidate-list');
    if (candMiniList) {
        if (data.topCandidates && Array.isArray(data.topCandidates) && data.topCandidates.length > 0) {
            candMiniList.innerHTML = data.topCandidates.map(c => `
                <div class="co-cand-item">
                    <div class="co-cand-profile">
                        <div class="co-cand-avatar ${c.avatarClass || 'blue'}">${escapeHtml(c.initials || 'CD')}</div>
                        <div>
                            <div class="co-cand-name">${escapeHtml(c.name)}</div>
                            <div class="co-cand-role">${escapeHtml(c.role)} · ⭐ ${escapeHtml(c.score || 'N/A')}</div>
                        </div>
                    </div>
                    <span class="co-cand-badge ${c.badgeClass || 'green'}">${escapeHtml(c.matchPercent || 'High Match')}</span>
                </div>
            `).join('');
        } else {
            candMiniList.innerHTML = `
                <div style="text-align:center; padding: 24px 16px; color: var(--co-text-muted, #94a3b8); font-size: 13px;">
                    No active candidates in the hiring pipeline yet.
                </div>
            `;
        }
    }

    // 9. Sourcing Channels
    if (data.sourcing && data.sourcing.channels && Array.isArray(data.sourcing.channels)) {
        const segBar = document.getElementById('co-sourcing-bar-track') || document.querySelector('.co-segmented-bar');
        const segLegend = document.getElementById('co-sourcing-legend-grid') || document.querySelector('.co-segmented-legend');
        
        const hasApps = data.sourcing.totalApplications && data.sourcing.totalApplications > 0;
        if (segBar) {
            if (hasApps) {
                segBar.innerHTML = data.sourcing.channels.map(ch => `
                    <div class="co-sourcing-seg ${ch.colorClass || 'blue'}" style="width: ${ch.percentage}%;" title="${escapeHtml(ch.name)}: ${ch.percentage}%"></div>
                `).join('');
            } else {
                segBar.innerHTML = `<div class="co-sourcing-seg gray" style="width: 100%;" title="No sourcing data yet"></div>`;
            }
        }
        if (segLegend) {
            if (hasApps) {
                segLegend.innerHTML = data.sourcing.channels.map(ch => `
                    <div class="co-sourcing-leg-item">
                        <span class="leg-dot ${ch.colorClass || 'blue'}"></span>
                        <span>${escapeHtml(ch.name)}: <strong>${ch.percentage}%</strong> (${typeof ch.count === 'number' ? ch.count.toLocaleString() : ch.count})</span>
                    </div>
                `).join('');
            } else {
                segLegend.innerHTML = `
                    <div class="co-sourcing-leg-item">
                        <span class="leg-dot blue"></span>
                        <span>Direct Applications: <strong>0%</strong> (0)</span>
                    </div>
                    <div class="co-sourcing-leg-item">
                        <span class="leg-dot green"></span>
                        <span>Referrals: <strong>0%</strong> (0)</span>
                    </div>
                `;
            }
        }
    }

    animateProgressBars();
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function escapeInternalPath(path) {
    const value = typeof path === 'string' ? path.trim() : '';
    return escapeHtml(value.startsWith('/') && !value.startsWith('//') ? value : '#');
}
