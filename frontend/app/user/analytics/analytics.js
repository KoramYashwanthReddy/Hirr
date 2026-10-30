/**
 * HirrApp Candidate Application Outcome & Career Progress Analytics
 * Module 53: Frontend Controller Logic
 */

import { analyticsApi } from './analytics.api.js';

document.addEventListener('DOMContentLoaded', () => {
    initAnalyticsDashboard();
});

let currentWindow = 'LAST_90_DAYS';
let userEntitlements = null;

async function initAnalyticsDashboard() {
    setupEventListeners();
    await loadEntitlements();
    await loadPreferences();
    await refreshAllAnalytics();
}

function setupEventListeners() {
    const windowSelect = document.getElementById('time-window-select');
    if (windowSelect) {
        windowSelect.addEventListener('change', (e) => {
            currentWindow = e.target.value;
            refreshAllAnalytics();
        });
    }

    const exportBtn = document.getElementById('btn-export-csv');
    if (exportBtn) {
        exportBtn.addEventListener('click', handleExportCsv);
    }

    const prefsBtn = document.getElementById('btn-open-prefs');
    if (prefsBtn) {
        prefsBtn.addEventListener('click', openPrefsModal);
    }

    const savePrefsBtn = document.getElementById('btn-save-prefs');
    if (savePrefsBtn) {
        savePrefsBtn.addEventListener('click', handleSavePrefs);
    }

    const closePrefsBtn = document.getElementById('btn-close-prefs-modal');
    const cancelPrefsBtn = document.getElementById('btn-cancel-prefs');
    [closePrefsBtn, cancelPrefsBtn].forEach(b => {
        if (b) b.addEventListener('click', closePrefsModal);
    });

    const closeDrillBtn = document.getElementById('btn-close-drill-modal');
    const dismissDrillBtn = document.getElementById('btn-dismiss-drill');
    [closeDrillBtn, dismissDrillBtn].forEach(b => {
        if (b) b.addEventListener('click', closeDrillModal);
    });

    // KPI card clicks
    document.querySelectorAll('.kpi-card[data-filter]').forEach(card => {
        card.addEventListener('click', () => {
            const filter = card.getAttribute('data-filter');
            openDrillDown(filter);
        });
    });
}

async function loadEntitlements() {
    try {
        const ent = await analyticsApi.getEntitlements();
        userEntitlements = ent;

        const badge = document.getElementById('plan-badge');
        if (badge && ent?.planCode) {
            badge.textContent = `${ent.planCode} TIER`;
            badge.className = `plan-badge ${ent.planCode.toLowerCase()}`;
        }

        const exportBtn = document.getElementById('btn-export-csv');
        if (exportBtn && !ent?.canExportCsv) {
            exportBtn.title = 'CSV Export requires Pro or Premium';
        }
    } catch (err) {
        console.warn('Could not load entitlements:', err);
    }
}

async function loadPreferences() {
    try {
        const prefs = await analyticsApi.getPreferences();
        if (prefs?.defaultPeriod) {
            currentWindow = prefs.defaultPeriod;
            const sel = document.getElementById('time-window-select');
            if (sel) sel.value = currentWindow;
        }
    } catch (err) {
        console.warn('Could not load preferences:', err);
    }
}

async function refreshAllAnalytics() {
    await Promise.all([
        loadOverview(),
        loadFunnel(),
        loadInterviews(),
        loadResponseTimes(),
        loadTimeSeries(),
        loadComparison()
    ]);
}

async function loadOverview() {
    try {
        const ov = await analyticsApi.getOverview(currentWindow);
        if (!ov) return;

        setText('kpi-total-apps', ov.totalApplications);
        setText('kpi-active-apps', ov.activeApplications);
        setText('kpi-response-rate', `${ov.responseRate}%`);
        setText('kpi-interview-rate', `${ov.interviewRate}%`);
        setText('kpi-total-interviews', ov.totalInterviews);
        setText('kpi-offer-rate', `${ov.offerRate}%`);
        setText('kpi-total-offers', ov.offerApplications);

        setText('kpi-avg-days', ov.avgDaysToFirstResponse != null ? `${ov.avgDaysToFirstResponse}d` : '--');
        setText('kpi-median-days', ov.avgDaysToFirstResponse != null ? ov.avgDaysToFirstResponse : '--');

        setText('kpi-target-progress', `${ov.applicationTargetProgressPct}%`);
        setText('kpi-actual-apps-month', ov.actualApplicationsThisMonth);
        setText('kpi-goal-apps-month', ov.targetApplicationsMonthly);
    } catch (err) {
        console.error('Failed to load overview:', err);
    }
}

async function loadFunnel() {
    try {
        const funnel = await analyticsApi.getFunnel(currentWindow);
        const container = document.getElementById('funnel-container');
        if (!container || !funnel?.stages) return;

        const summaryBadge = document.getElementById('funnel-summary-badge');
        if (summaryBadge) {
            summaryBadge.textContent = `Overall Conversion: ${funnel.overallFunnelConversionRate}%`;
        }

        container.innerHTML = funnel.stages.map((st, idx) => {
            const barFillClass = `stage-${Math.min(idx + 1, 5)}`;
            const widthPct = Math.max(5, st.percentageOfTotal);

            return `
                <div class="funnel-stage-row" data-stage="${st.stageKey}" title="Click to view ${st.stageLabel}">
                    <div class="funnel-label-col">
                        <span class="stage-title">${st.stageLabel}</span>
                        <span class="stage-badge">Stage ${st.order} of 5</span>
                    </div>
                    <div class="funnel-bar-col">
                        <div class="funnel-bar-fill ${barFillClass}" style="width: ${widthPct}%;"></div>
                    </div>
                    <div class="funnel-stats-col">
                        <span class="stage-count">${st.count}</span>
                        <span class="stage-conv">${st.conversionFromPrevious}% conv</span>
                        ${st.dropOffCount > 0 ? `<span class="stage-drop">-${st.dropOffCount} drop</span>` : ''}
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.funnel-stage-row').forEach(row => {
            row.addEventListener('click', () => {
                const stage = row.getAttribute('data-stage');
                openDrillDown(stage);
            });
        });
    } catch (err) {
        console.error('Failed to load funnel:', err);
    }
}

async function loadInterviews() {
    try {
        const data = await analyticsApi.getInterviews(currentWindow);
        const container = document.getElementById('interview-analytics-content');
        if (!container || !data) return;

        const rounds = data.roundBreakdown || {};
        const formats = data.formatBreakdown || {};

        container.innerHTML = `
            <div style="display: flex; justify-content: space-between; margin-bottom: 1rem; padding: 0.75rem; background: var(--an-bg-subtle); border-radius: 8px;">
                <div>
                    <div style="font-size: 0.75rem; color: var(--an-text-muted);">Completion Rate</div>
                    <div style="font-size: 1.25rem; font-weight: 700; color: var(--an-success);">${data.completionRate}%</div>
                </div>
                <div>
                    <div style="font-size: 0.75rem; color: var(--an-text-muted);">Avg Duration</div>
                    <div style="font-size: 1.25rem; font-weight: 700;">${data.avgDurationMinutes} min</div>
                </div>
                <div>
                    <div style="font-size: 0.75rem; color: var(--an-text-muted);">Practice Logged</div>
                    <div style="font-size: 1.25rem; font-weight: 700; color: var(--an-primary);">${data.totalPracticeSessionsLogged} ses (${data.totalPracticeMinutesLogged}m)</div>
                </div>
            </div>

            <div style="margin-bottom: 0.75rem; font-weight: 600; font-size: 0.8125rem;">Round Breakdown:</div>
            <div style="display: flex; flex-wrap: wrap; gap: 0.5rem; margin-bottom: 1rem;">
                ${Object.entries(rounds).length ? Object.entries(rounds).map(([r, c]) => `
                    <span style="background: #f1f5f9; padding: 0.25rem 0.5rem; border-radius: 4px; font-size: 0.75rem;">
                        <strong>${r}</strong>: ${c}
                    </span>
                `).join('') : '<span style="font-size: 0.75rem; color: var(--an-text-muted);">No interviews in selected window</span>'}
            </div>

            <div style="margin-bottom: 0.75rem; font-weight: 600; font-size: 0.8125rem;">Delivery Formats:</div>
            <div style="display: flex; flex-wrap: wrap; gap: 0.5rem;">
                ${Object.entries(formats).map(([f, c]) => `
                    <span style="background: #f1f5f9; padding: 0.25rem 0.5rem; border-radius: 4px; font-size: 0.75rem;">
                        <strong>${f}</strong>: ${c}
                    </span>
                `).join('')}
            </div>
        `;
    } catch (err) {
        console.error('Failed to load interviews:', err);
    }
}

async function loadResponseTimes() {
    try {
        const resp = await analyticsApi.getResponseTimes(currentWindow);
        const container = document.getElementById('response-time-distribution-content');
        if (!container || !resp) return;

        const buckets = resp.responseTimeBuckets || {};
        const maxBucketVal = Math.max(1, ...Object.values(buckets));

        const labels = {
            'UNDER_3_DAYS': '< 3 Days',
            'DAYS_3_TO_7': '3 - 7 Days',
            'DAYS_8_TO_14': '8 - 14 Days',
            'DAYS_15_TO_30': '15 - 30 Days',
            'OVER_30_DAYS': '> 30 Days'
        };

        container.innerHTML = `
            <div style="display: flex; justify-content: space-between; margin-bottom: 1rem; font-size: 0.8125rem;">
                <span>Sample Size: <strong>${resp.applicationsWithResponse}</strong></span>
                <span>Awaiting: <strong>${resp.applicationsAwaitingResponse}</strong></span>
                <span>Median: <strong>${resp.medianDaysToFirstResponse != null ? resp.medianDaysToFirstResponse + 'd' : 'N/A'}</strong></span>
            </div>

            <div class="bucket-list">
                ${Object.entries(buckets).map(([k, count]) => {
            const pct = Math.round((count / maxBucketVal) * 100);
            return `
                        <div class="bucket-row">
                            <span class="bucket-label">${labels[k] || k}</span>
                            <div class="bucket-bar-wrapper">
                                <div class="bucket-bar" style="width: ${pct}%;"></div>
                            </div>
                            <span class="bucket-count">${count}</span>
                        </div>
                    `;
        }).join('')}
            </div>
        `;
    } catch (err) {
        console.error('Failed to load response times:', err);
    }
}

async function loadTimeSeries() {
    try {
        const points = await analyticsApi.getTimeSeries(6);
        const container = document.getElementById('monthly-chart-container');
        if (!container || !points?.length) return;

        const maxVal = Math.max(1, ...points.map(p => Math.max(p.applicationsSubmitted, p.interviewsScheduled, p.offersReceived)));

        container.innerHTML = points.map(pt => {
            const hApp = Math.round((pt.applicationsSubmitted / maxVal) * 130);
            const hInt = Math.round((pt.interviewsScheduled / maxVal) * 130);
            const hOff = Math.round((pt.offersReceived / maxVal) * 130);

            return `
                <div class="chart-bar-group">
                    <div class="chart-bars">
                        <div class="bar-app" style="height: ${Math.max(4, hApp)}px;" title="${pt.applicationsSubmitted} Applications"></div>
                        <div class="bar-interview" style="height: ${Math.max(4, hInt)}px;" title="${pt.interviewsScheduled} Interviews"></div>
                        <div class="bar-offer" style="height: ${Math.max(4, hOff)}px;" title="${pt.offersReceived} Offers"></div>
                    </div>
                    <div class="chart-label">${pt.periodLabel}</div>
                </div>
            `;
        }).join('');
    } catch (err) {
        console.error('Failed to load time series:', err);
    }
}

async function loadComparison() {
    const container = document.getElementById('comparison-content');
    if (!container) return;

    if (!userEntitlements?.advancedAnalyticsEnabled) {
        container.innerHTML = `
            <div style="text-align: center; padding: 2rem; background: var(--an-bg-subtle); border-radius: 8px;">
                <i class="fa-solid fa-lock" style="font-size: 1.5rem; color: var(--an-text-muted); margin-bottom: 0.5rem;"></i>
                <div style="font-weight: 600; margin-bottom: 0.25rem;">Pro Entitlement Required</div>
                <div style="font-size: 0.8125rem; color: var(--an-text-muted); max-width: 380px; margin: 0 auto;">
                    Historical period comparisons and velocity analysis are available with HirrApp Pro and Premium.
                </div>
            </div>
        `;
        return;
    }

    try {
        const comp = await analyticsApi.comparePeriods('CURRENT_MONTH', 'PREVIOUS_MONTH');
        if (!comp) return;

        const metrics = [
            { label: 'Applications', data: comp.applicationsSubmitted },
            { label: 'Interviews Conducted', data: comp.interviewsConducted },
            { label: 'Offers Received', data: comp.offersReceived },
            { label: 'Response Rate %', data: comp.responseRatePct },
            { label: 'Interview Rate %', data: comp.interviewRatePct }
        ];

        container.innerHTML = `
            <table class="comparison-table">
                <thead>
                    <tr>
                        <th>Metric</th>
                        <th>Current Month</th>
                        <th>Previous Month</th>
                        <th>Change</th>
                    </tr>
                </thead>
                <tbody>
                    ${metrics.map(m => {
            const d = m.data;
            const dirClass = d.direction ? d.direction.toLowerCase() : 'flat';
            const sign = d.absoluteDelta > 0 ? '+' : '';
            const pctStr = d.percentageDelta != null ? `(${sign}${d.percentageDelta}%)` : '';

            return `
                            <tr>
                                <td><strong>${m.label}</strong></td>
                                <td>${d.currentValue}</td>
                                <td>${d.previousValue}</td>
                                <td>
                                    <span class="delta-badge ${dirClass}">
                                        ${sign}${d.absoluteDelta} ${pctStr}
                                    </span>
                                </td>
                            </tr>
                        `;
        }).join('')}
                </tbody>
            </table>
        `;
    } catch (err) {
        console.warn('Could not load period comparison:', err);
    }
}

async function openDrillDown(stageOrStatus) {
    const modal = document.getElementById('drill-down-modal');
    const title = document.getElementById('drill-modal-title');
    const tbody = document.getElementById('drill-table-body');
    const empty = document.getElementById('drill-empty');

    if (title) title.textContent = `Applications: ${stageOrStatus}`;
    if (tbody) tbody.innerHTML = '<tr><td colspan="6" style="text-align: center;">Loading...</td></tr>';
    if (modal) modal.classList.add('active');

    try {
        const data = await analyticsApi.getDrillDown(stageOrStatus, 0, 50);
        if (!data?.items?.length) {
            if (tbody) tbody.innerHTML = '';
            if (empty) empty.style.display = 'block';
            return;
        }

        if (empty) empty.style.display = 'none';
        tbody.innerHTML = data.items.map(app => `
            <tr>
                <td><strong>${escapeHtml(app.companyName)}</strong></td>
                <td>${escapeHtml(app.jobTitle)}</td>
                <td><span class="drill-status-pill ${app.status}">${app.status}</span></td>
                <td>${app.appliedAt ? app.appliedAt.slice(0, 10) : 'N/A'}</td>
                <td>${app.daysToFirstResponse != null ? `${app.daysToFirstResponse} days` : '<span style="color: var(--an-text-muted);">Awaiting</span>'}</td>
                <td>${app.interviewCount}</td>
            </tr>
        `).join('');
    } catch (err) {
        if (tbody) tbody.innerHTML = `<tr><td colspan="6" style="color: red; text-align: center;">Failed to load applications: ${err.message}</td></tr>`;
    }
}

function closeDrillModal() {
    const modal = document.getElementById('drill-down-modal');
    if (modal) modal.classList.remove('active');
}

async function openPrefsModal() {
    try {
        const prefs = await analyticsApi.getPreferences();
        if (prefs) {
            const sel = document.getElementById('pref-default-window');
            if (sel) sel.value = prefs.defaultPeriod || 'LAST_90_DAYS';

            const appIn = document.getElementById('pref-target-apps');
            if (appIn) appIn.value = prefs.targetApplicationsMonthly ?? 10;

            const intIn = document.getElementById('pref-target-interviews');
            if (intIn) intIn.value = prefs.targetInterviewsMonthly ?? 3;
        }
    } catch (err) {
        console.warn('Could not load preferences for modal:', err);
    }

    const modal = document.getElementById('prefs-modal');
    if (modal) modal.classList.add('active');
}

function closePrefsModal() {
    const modal = document.getElementById('prefs-modal');
    if (modal) modal.classList.remove('active');
}

async function handleSavePrefs() {
    const sel = document.getElementById('pref-default-window');
    const appIn = document.getElementById('pref-target-apps');
    const intIn = document.getElementById('pref-target-interviews');

    const dto = {
        defaultPeriod: sel ? sel.value : 'LAST_90_DAYS',
        targetApplicationsMonthly: appIn ? parseInt(appIn.value, 10) : 10,
        targetInterviewsMonthly: intIn ? parseInt(intIn.value, 10) : 3,
        benchmarkVisibility: true
    };

    try {
        await analyticsApi.updatePreferences(dto);
        closePrefsModal();
        currentWindow = dto.defaultPeriod;
        const mainSel = document.getElementById('time-window-select');
        if (mainSel) mainSel.value = currentWindow;
        await refreshAllAnalytics();
    } catch (err) {
        alert('Failed to save preferences: ' + err.message);
    }
}

async function handleExportCsv() {
    if (!userEntitlements?.canExportCsv) {
        alert('CSV Export is available exclusively to Pro and Premium subscribers. Please upgrade your plan to download raw analytics.');
        return;
    }

    try {
        await analyticsApi.downloadCsv(currentWindow);
    } catch (err) {
        alert('Failed to export CSV: ' + err.message);
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/[&<>'"]/g, tag => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        "'": '&#39;',
        '"': '&quot;'
    }[tag] || tag));
}

