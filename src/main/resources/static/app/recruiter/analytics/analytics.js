import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { analyticsApi } from './analytics.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadAnalytics();
    setupEventListeners();
});

async function loadAnalytics() {
    const period = document.getElementById('analytics-period')?.value || '30d';
    const data = await analyticsApi.getAnalytics(period);
    if (!data || !data.metrics) return;

    document.getElementById('an-apps').textContent = data.metrics.applications;
    document.getElementById('an-screened').textContent = data.metrics.screened;
    document.getElementById('an-int').textContent = data.metrics.interviews;
    document.getElementById('an-offers').textContent = data.metrics.offers;
    document.getElementById('an-hires').textContent = data.metrics.hires;

    document.getElementById('an-tts').textContent = data.metrics.avgTimeToScreen;
    document.getElementById('an-tth').textContent = data.metrics.avgTimeToHire;
}

function setupEventListeners() {
    document.getElementById('analytics-period')?.addEventListener('change', loadAnalytics);
}
