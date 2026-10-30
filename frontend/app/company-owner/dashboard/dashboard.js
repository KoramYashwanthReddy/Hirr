// ==================================================
// COMPANY OWNER DASHBOARD JS (STITCH DESIGN SYSTEM)
// Location: company-owner/dashboard/dashboard.js
// ==================================================

import { dashboardApi } from './dashboard.api.js';

window._coDashboardTrends = null;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initDashboard() {
    populateGreeting();
    setupDateRangeFilters();
    setupActionInteractions();
    animateProgressBars();
    animateNumberCounters();
    initOverviewChart();
    await loadDashboardData();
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
    if (!greetingEl) return;

    if (user && (user.fullName || user.name) && user.name !== 'Company Owner' && user.name !== 'COMPANY_OWNER') {
        const fullName = user.fullName || user.name;
        greetingEl.textContent = fullName.split(' ')[0];
    } else {
        greetingEl.textContent = 'Koram';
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

        overviewChartInstance = new Chart(ctx, {
            type: 'line',
            data: {
                labels: ['Sep 1', 'Sep 5', 'Sep 10', 'Sep 15', 'Sep 20', 'Sep 25', 'Sep 30'],
                datasets: [
                    {
                        label: 'Applications',
                        data: [40, 65, 70, 115, 125, 155, 185],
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
                        data: [20, 38, 48, 55, 62, 88, 140],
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
                        data: [10, 15, 20, 24, 28, 38, 55],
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
                        data: [2, 4, 8, 11, 14, 18, 24],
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
    try {
        const user = dashboardApi.getCurrentUser();
        let companyId = user ? (user.companyId || user.company_id || 1) : 1;

        const memberships = await dashboardApi.getMyMemberships();
        if (memberships && memberships.data && memberships.data.length > 0) {
            companyId = memberships.data[0].companyId || memberships.data[0].id || companyId;
        }

        const res = await dashboardApi.getDashboardMetrics(companyId);
        if (res && res.data) {
            bindMetrics(res.data);
        }
    } catch (err) {
        console.warn('Dashboard loaded with enterprise defaults:', err);
    }
}

function bindMetrics(data) {
    if (!data) return;

    // Greeting Owner Name
    if (data.ownerName) {
        const greetingEl = document.getElementById('co-greeting-name');
        if (greetingEl) greetingEl.textContent = data.ownerName.split(' ')[0];
    }

    // 1. Top KPI Cards & Meta Subtexts
    if (data.kpis) {
        if (data.kpis.activeJobs && data.kpis.activeJobs.value !== undefined) {
            updateCounterValue('stat-active-jobs', data.kpis.activeJobs.value);
            const activeMeta = document.querySelector('.co-kpi-card[data-card="active-jobs"] .co-kpi-meta');
            if (activeMeta) {
                const onTrack = data.kpis.activeJobs.onTrackCount !== undefined ? data.kpis.activeJobs.onTrackCount : data.kpis.activeJobs.value;
                const paused = data.kpis.activeJobs.pausedCount !== undefined ? data.kpis.activeJobs.pausedCount : 0;
                activeMeta.innerHTML = `<span class="co-status-dot green"></span><span class="co-meta-text">${onTrack} on track</span><span class="co-meta-divider"></span><span class="co-status-dot amber"></span><span class="co-meta-text">${paused} paused</span>`;
            }
        }
        if (data.kpis.totalApplications && data.kpis.totalApplications.value !== undefined) {
            updateCounterValue('stat-total-apps', data.kpis.totalApplications.value);
            const appsMeta = document.querySelector('.co-kpi-card[data-card="total-apps"] .co-kpi-meta');
            if (appsMeta) {
                const n7d = data.kpis.totalApplications.newLast7Days || 0;
                const pday = data.kpis.totalApplications.perDayAvg || 0;
                appsMeta.innerHTML = `<span class="co-meta-text">${n7d.toLocaleString()} new / 7d · ${pday}/day</span>`;
            }
        }
        if (data.kpis.candidates && data.kpis.candidates.value !== undefined) {
            updateCounterValue('stat-candidates', data.kpis.candidates.value);
            const candMeta = document.querySelector('.co-kpi-card[data-card="candidates"] .co-kpi-meta');
            if (candMeta) {
                const inEval = data.kpis.candidates.inEvaluationCount || 0;
                const inEvalPct = data.kpis.candidates.inEvaluationPercent || '37%';
                candMeta.innerHTML = `<span class="co-meta-text">${inEval} in evaluation · ${inEvalPct}</span>`;
            }
        }
        if (data.kpis.scheduledInterviews && data.kpis.scheduledInterviews.value !== undefined) {
            updateCounterValue('stat-interviews', data.kpis.scheduledInterviews.value);
            const intMeta = document.querySelector('.co-kpi-card[data-card="interviews"] .co-kpi-meta');
            if (intMeta) {
                const todayC = data.kpis.scheduledInterviews.todayCount || 0;
                const n48 = data.kpis.scheduledInterviews.next48HoursRounds || 0;
                intMeta.innerHTML = `<span class="co-meta-text">${todayC} today · ${n48} rounds next 48 hrs</span>`;
            }
        }
        if (data.kpis.offersHired && data.kpis.offersHired.value !== undefined) {
            updateCounterValue('stat-offers', data.kpis.offersHired.value);
            const offMeta = document.querySelector('.co-kpi-card[data-card="offers"] .co-kpi-meta');
            if (offMeta) {
                const targetPct = data.kpis.offersHired.targetPercent || '96.6%';
                const pendingOff = data.kpis.offersHired.pendingOffers || 1;
                offMeta.innerHTML = `<span class="co-meta-text">${targetPct} target · ${pendingOff} offer</span>`;
            }
        }
    } else {
        if (data.activeJobs && data.activeJobs > 0) updateCounterValue('stat-active-jobs', data.activeJobs);
        if (data.totalApplications && data.totalApplications > 0) updateCounterValue('stat-total-apps', data.totalApplications);
        if (data.interviewsScheduled && data.interviewsScheduled > 0) updateCounterValue('stat-interviews', data.interviewsScheduled);
        if (data.offers && data.offers > 0) updateCounterValue('stat-offers', data.offers);
    }

    // 2. Action Items (Needs Your Attention)
    if (data.actionItems && Array.isArray(data.actionItems) && data.actionItems.length > 0) {
        const grid = document.querySelector('.co-attention-grid');
        if (grid) {
            grid.innerHTML = data.actionItems.map(item => `
                <div class="co-attention-card border-${item.badgeClass || 'amber'}" onclick="window.location.href='${item.link || '#'}'">
                    <div class="co-attention-card-top">
                        <span class="co-tag ${item.badgeClass || 'amber'}">${item.type}</span>
                        <span class="co-tag-meta">${item.tagMeta}</span>
                    </div>
                    <h3 class="co-attention-card-title">${escapeHtml(item.title)}</h3>
                    <p class="co-attention-card-desc">${escapeHtml(item.description)}</p>
                    <a href="${item.link || '#'}" class="co-attention-link" onclick="event.stopPropagation();">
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
        const conversionPill = document.querySelector('.co-funnel-pill');
        if (conversionPill && data.hiringFunnel.overallConversion) {
            conversionPill.textContent = `Overall: ${data.hiringFunnel.overallConversion} Conversion`;
        }

        if (data.hiringFunnel.stages && Array.isArray(data.hiringFunnel.stages)) {
            const stagesContainer = document.querySelector('.co-funnel-stages');
            if (stagesContainer) {
                stagesContainer.innerHTML = data.hiringFunnel.stages.map(st => `
                    <div class="co-funnel-item">
                        <div class="co-funnel-label-row">
                            <span class="co-stage-name">${escapeHtml(st.name)}</span>
                            <span class="co-stage-metric ${st.highlight ? 'highlight-green' : ''}">${typeof st.count === 'number' ? st.count.toLocaleString() : st.count} (${st.percentage})</span>
                        </div>
                        <div class="co-funnel-bar-track">
                            <div class="co-funnel-bar-fill ${st.color || 'blue'} anim-bar" data-width="${st.barWidth}"></div>
                        </div>
                    </div>
                `).join('');
            }
        }
    }

    // 5. Job Pipeline Performance Table & Footer
    if (data.jobPipeline) {
        const headerLink = document.querySelector('.co-pipeline-table-card .co-card-header-link');
        if (headerLink && data.jobPipeline.totalActive !== undefined) {
            headerLink.textContent = `View all jobs (${data.jobPipeline.totalActive}) →`;
        }

        if (data.jobPipeline.jobs && Array.isArray(data.jobPipeline.jobs) && data.jobPipeline.jobs.length > 0) {
            const tbody = document.getElementById('co-pipeline-tbody');
            if (tbody) {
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
            }

            const footer = document.querySelector('.co-pipeline-table-card .co-table-footer');
            if (footer) {
                footer.innerHTML = `
                    <div>Showing ${data.jobPipeline.jobs.length} of ${data.jobPipeline.totalActive} active job requisitions · Sorted by volume</div>
                    <div class="co-table-footer-legend">
                        <span><span class="co-status-dot green"></span> ${data.jobPipeline.onTrackCount || 0} on track (${data.jobPipeline.onTrackPercent || '100%'})</span>
                        <span><span class="co-status-dot coral"></span> ${data.jobPipeline.attentionCount || 0} attention required (${data.jobPipeline.attentionPercent || '0%'})</span>
                    </div>
                `;
            }
        }
    }

    // 6. Top Leading Candidates
    if (data.topCandidates && Array.isArray(data.topCandidates) && data.topCandidates.length > 0) {
        const candidateList = document.querySelector('.co-candidate-list');
        if (candidateList) {
            candidateList.innerHTML = data.topCandidates.map((c, idx) => `
                <div class="co-candidate-card ${idx === 0 ? 'highlight' : ''}">
                    <div class="co-candidate-top">
                        <div class="co-candidate-profile">
                            <div class="co-candidate-avatar ${c.avatarClass || 'avatar-ps'}">${escapeHtml(c.initials || 'CD')}</div>
                            <div>
                                <div class="co-candidate-name">${escapeHtml(c.name)}</div>
                                <div class="co-candidate-role">${escapeHtml(c.role)}</div>
                            </div>
                        </div>
                        <span class="co-match-badge ${c.badgeClass || 'green'}">${escapeHtml(c.matchPercent)}</span>
                    </div>
                    <div class="co-candidate-details">
                        <span>⭐ Score: <span class="score-val">${escapeHtml(c.score)}</span></span>
                        <span class="co-dot-sep">·</span>
                        <span>${escapeHtml(c.scheduleText)}</span>
                    </div>
                    ${c.hasRoomCta ? `
                        <a href="${c.roomLink || '/app/company-owner/recruitment/interviews/'}" class="co-btn-join-room" id="btn-join-interview">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                            <span>Join Interview Room</span>
                        </a>
                    ` : ''}
                </div>
            `).join('');
        }
    }

    // 7. Sourcing & Demographics
    if (data.sourcing) {
        if (data.sourcing.channels && Array.isArray(data.sourcing.channels)) {
            const segBar = document.querySelector('.co-segmented-bar');
            if (segBar) {
                segBar.innerHTML = data.sourcing.channels.map(ch => `
                    <div class="seg-item ${ch.segClass} anim-seg" data-width="${ch.percentage}%" title="${escapeHtml(ch.name)}: ${ch.percentage}%"></div>
                `).join('');
            }

            const segLegend = document.querySelector('.co-segmented-legend');
            if (segLegend) {
                segLegend.innerHTML = data.sourcing.channels.map(ch => `
                    <div class="seg-leg-col">
                        <span class="co-legend-box ${ch.colorClass}"></span>
                        <span>${escapeHtml(ch.name)}: <span class="leg-val">${ch.percentage}%</span> (${typeof ch.count === 'number' ? ch.count.toLocaleString() : ch.count})</span>
                    </div>
                `).join('');
            }
        }

        if (data.sourcing.departments && Array.isArray(data.sourcing.departments)) {
            const deptList = document.querySelector('.co-dept-list');
            if (deptList) {
                deptList.innerHTML = data.sourcing.departments.map(d => `
                    <div class="co-dept-row">
                        <div class="co-dept-name">${escapeHtml(d.name)}</div>
                        <div class="co-dept-bar-track">
                            <div class="co-dept-bar-fill ${d.color || 'blue'} anim-bar" data-width="${d.barWidth}"></div>
                        </div>
                        <div class="co-dept-val">${d.percentage}% (${typeof d.count === 'number' ? d.count.toLocaleString() : d.count} apps)</div>
                    </div>
                `).join('');
            }
        }
    }

    // 8. Recent Activity Feed
    if (data.recentActivity && Array.isArray(data.recentActivity) && data.recentActivity.length > 0) {
        const actList = document.getElementById('co-activity-list');
        if (actList) {
            actList.innerHTML = data.recentActivity.map(act => `
                <div class="co-activity-item">
                    <div class="co-activity-icon-wrap ${act.iconColor || 'blue'}">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                    </div>
                    <div class="co-activity-content">
                        <div class="co-activity-text">
                            ${act.textPre ? escapeHtml(act.textPre) : ''}
                            ${act.person ? `<span class="act-person">${escapeHtml(act.person)}</span>` : ''}
                            ${act.text ? escapeHtml(act.text) : ''}
                            ${act.targetTitle ? `<a href="${act.targetLink || '#'}">${escapeHtml(act.targetTitle)}</a>` : ''}
                        </div>
                        <div class="co-activity-meta">
                            <span>${escapeHtml(act.timeAgo)}</span>
                            <span class="co-dot-sep">·</span>
                            <span class="co-stage-pill ${act.stageColor || 'blue'}">${escapeHtml(act.stageTag)}</span>
                        </div>
                    </div>
                </div>
            `).join('');
        }
    }

    animateProgressBars();
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
