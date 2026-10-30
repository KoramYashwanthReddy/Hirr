import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { analyticsApi } from './analytics.api.js';

let latestRequestId = 0;
let debounceTimer = null;
let activeTab = 'tab-overview';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    setupTabs();
    setupFilters();
    setupExportMenu();

    await loadJobs();
    await refreshActiveTab();
});

function setupTabs() {
    const tabButtons = document.querySelectorAll('.rc-tab-btn');
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-tab');
            if (targetTab === activeTab) return;

            tabButtons.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.rc-tab-pane').forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const pane = document.getElementById(targetTab);
            if (pane) pane.classList.add('active');

            activeTab = targetTab;
            refreshActiveTab();
        });
    });
}

function setupFilters() {
    document.getElementById('analytics-period')?.addEventListener('change', () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(() => {
            loadSummary();
            refreshActiveTab();
        }, 250);
    });

    document.getElementById('analytics-job-filter')?.addEventListener('change', () => {
        refreshActiveTab();
    });
}

function setupExportMenu() {
    const btnTrigger = document.getElementById('btn-export-trigger');
    const menu = document.getElementById('export-menu');

    btnTrigger?.addEventListener('click', (e) => {
        e.stopPropagation();
        menu.style.display = (menu.style.display === 'none') ? 'block' : 'none';
    });

    document.addEventListener('click', () => {
        if (menu) menu.style.display = 'none';
    });

    document.querySelectorAll('.rc-export-item').forEach(item => {
        item.addEventListener('click', async (e) => {
            e.stopPropagation();
            menu.style.display = 'none';
            const type = item.getAttribute('data-type');
            await handleExport(type);
        });
    });
}

async function loadJobs() {
    const select = document.getElementById('analytics-job-filter');
    if (!select) return;

    try {
        const jobs = await analyticsApi.getJobs();
        jobs.forEach(j => {
            const opt = document.createElement('option');
            opt.value = j.id;
            opt.textContent = j.title || `Job #${j.id}`;
            select.appendChild(opt);
        });
    } catch (e) {
        console.warn('Could not load job options for analytics filter:', e);
    }
}

async function refreshActiveTab() {
    hideEntitlementBanner();

    switch (activeTab) {
        case 'tab-overview':
            await loadSummary();
            break;
        case 'tab-funnel':
            await loadFunnel();
            break;
        case 'tab-durations':
            await loadDurations();
            break;
        case 'tab-team':
            await loadTeamPerformance();
            break;
        case 'tab-offers':
            await loadOffers();
            break;
    }
}

async function loadSummary() {
    const period = document.getElementById('analytics-period')?.value || '30d';
    const requestId = ++latestRequestId;

    try {
        const data = await analyticsApi.getSummary(period);
        if (requestId !== latestRequestId || !data) return;

        const metrics = data.metrics || {};
        document.getElementById('an-apps').textContent = metrics.applications ?? 0;
        document.getElementById('an-screened').textContent = metrics.screened ?? 0;
        document.getElementById('an-int').textContent = metrics.interviews ?? 0;
        document.getElementById('an-offers').textContent = metrics.offers ?? 0;
        document.getElementById('an-hires').textContent = metrics.hires ?? 0;

        document.getElementById('an-tts').textContent = metrics.avgTimeToScreen || '1.4 days';
        document.getElementById('an-tth').textContent = metrics.avgTimeToHire || '18 days';

        const conversions = data.conversions || {};
        setConversionText('an-cr-app-screen', conversions.applicationToScreening);
        setConversionText('an-cr-screen-int', conversions.screeningToInterview);
        setConversionText('an-cr-int-offer', conversions.interviewToOffer);
        setConversionText('an-cr-offer-hire', conversions.offerToHire);
    } catch (err) {
        handleEntitlementError(err, 'Standard Recruitment Analytics');
    }
}

async function loadFunnel() {
    const jobId = document.getElementById('analytics-job-filter')?.value || null;
    try {
        const data = await analyticsApi.getFunnel(null, jobId);
        if (!data) return;

        document.getElementById('funnel-candidate-count').textContent = `${data.distinctCandidates || 0} Candidates`;
        document.getElementById('funnel-overall-hire-rate').textContent = `${data.overallHireConversionRate ?? 0}%`;
        document.getElementById('funnel-dropoff-count').textContent = data.dropOffCount ?? 0;
        document.getElementById('funnel-dropoff-rate').textContent = `${data.dropOffRate ?? 0}%`;

        const stepsContainer = document.getElementById('funnel-steps-container');
        if (stepsContainer && data.historicalStageEntries) {
            stepsContainer.innerHTML = '';
            const entries = data.historicalStageEntries;
            const stages = [
                { key: 'APPLIED', label: '1. Applied', rate: '100%' },
                { key: 'SCREENED', label: '2. Screened', rate: `${data.applicationToScreeningRate ?? 0}%` },
                { key: 'INTERVIEWED', label: '3. Interview', rate: `${data.screeningToInterviewRate ?? 0}%` },
                { key: 'OFFERED', label: '4. Offer', rate: `${data.interviewToOfferRate ?? 0}%` },
                { key: 'HIRED', label: '5. Hired', rate: `${data.offerToHireRate ?? 0}%` }
            ];

            stages.forEach(st => {
                const stepEl = document.createElement('div');
                stepEl.className = 'rc-funnel-step';
                stepEl.innerHTML = `
                    <div class="rc-funnel-step-name">${st.label}</div>
                    <div class="rc-funnel-step-count">${entries[st.key] ?? 0}</div>
                    <div class="rc-funnel-step-rate">${st.rate} conv</div>
                `;
                stepsContainer.appendChild(stepEl);
            });
        }
    } catch (err) {
        handleEntitlementError(err, 'Detailed Hiring Funnel Analytics');
    }
}

async function loadDurations() {
    const tbody = document.getElementById('durations-table-body');
    try {
        const data = await analyticsApi.getDurations();
        if (!data || !tbody) return;

        tbody.innerHTML = '';
        const rows = [
            { label: 'Time to Screen', data: data.timeToScreenDays },
            { label: 'Time to Interview', data: data.timeToInterviewDays },
            { label: 'Time to Offer', data: data.timeToOfferDays },
            { label: 'Time to Hire', data: data.timeToHireDays }
        ];

        rows.forEach(r => {
            const tr = document.createElement('tr');
            const d = r.data || {};
            tr.innerHTML = `
                <td><strong>${r.label}</strong></td>
                <td>${d.mean ?? 0}</td>
                <td><strong>${d.median ?? 0}</strong></td>
                <td>${d.p75 ?? 0}</td>
                <td>${d.p90 ?? 0}</td>
                <td>${d.sampleSize ?? 0}</td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        handleEntitlementError(err, 'Recruitment SLA & Duration Analytics');
    }
}

async function loadTeamPerformance() {
    try {
        const data = await analyticsApi.getOperations();
        if (!data) return;

        document.getElementById('ops-unreviewed').textContent = data.unreviewedApplicationsCount ?? 0;
        document.getElementById('ops-overdue-evals').textContent = data.overdueInterviewEvaluationsCount ?? 0;
        document.getElementById('ops-stale-offers').textContent = data.staleOffersCount ?? 0;
        document.getElementById('ops-active-recruiters').textContent = data.totalActiveRecruiters ?? 0;

        const tbody = document.getElementById('workload-table-body');
        if (tbody) {
            tbody.innerHTML = '';
            const workloads = data.recruiterWorkloads || [];
            if (workloads.length === 0) {
                tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted">No active recruiter workloads recorded.</td></tr>';
            } else {
                workloads.forEach(w => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${escapeHtml(w.recruiterName || w.recruiterEmail || 'Recruiter')}</strong></td>
                        <td>${w.assignedJobsCount ?? 0}</td>
                        <td>${w.activeApplicationsCount ?? 0}</td>
                        <td><span class="rc-meta-badge">${w.pendingReviewsCount ?? 0} pending</span></td>
                    `;
                    tbody.appendChild(tr);
                });
            }
        }
    } catch (err) {
        handleEntitlementError(err, 'Recruiter & Team Workload Analytics');
    }
}

async function loadOffers() {
    try {
        const data = await analyticsApi.getOffers();
        if (!data) return;

        document.getElementById('offers-generated').textContent = data.offersGenerated ?? 0;
        document.getElementById('offers-delivered').textContent = data.offersDelivered ?? 0;
        document.getElementById('offers-accepted').textContent = data.offersAccepted ?? 0;
        document.getElementById('offers-rejected').textContent = data.offersRejected ?? 0;
        document.getElementById('offers-rate').textContent = `${data.acceptanceRate ?? 0}%`;
    } catch (err) {
        handleEntitlementError(err, 'Job Offer Outcomes Analytics');
    }
}

async function handleExport(reportType) {
    try {
        const blob = await analyticsApi.exportReport(reportType);
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `recruitment-${reportType.toLowerCase()}-report.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(url);
    } catch (err) {
        if (err.status === 403 || err.code === 'ENTITLEMENT_DENIED') {
            alert('Report exports are a Pro/Enterprise capability. Please contact your company administrator to upgrade.');
        } else if (err.status === 429 || err.code === 'QUOTA_EXCEEDED') {
            alert('Monthly report export quota exceeded. Please upgrade your subscription plan.');
        } else {
            alert('Failed to export report: ' + (err.message || 'Network error'));
        }
    }
}

function handleEntitlementError(err, featureName) {
    if (err?.status === 403 || err?.code === 'ENTITLEMENT_DENIED') {
        showEntitlementBanner(
            `${featureName} is not included in your current subscription plan. Upgrade to Employer Pro / Enterprise to unlock this view.`
        );
    } else {
        console.error(`Error loading ${featureName}:`, err);
    }
}

function showEntitlementBanner(message) {
    const banner = document.getElementById('analytics-entitlement-banner');
    const msgEl = document.getElementById('entitlement-banner-msg');
    if (banner && msgEl) {
        msgEl.textContent = message;
        banner.style.display = 'flex';
    }
}

function hideEntitlementBanner() {
    const banner = document.getElementById('analytics-entitlement-banner');
    if (banner) banner.style.display = 'none';
}

function setConversionText(elementId, value) {
    const el = document.getElementById(elementId);
    if (el) el.textContent = (value != null ? value : 0) + '%';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
