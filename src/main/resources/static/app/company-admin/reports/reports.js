import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { reportsApi } from './reports.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    const tVal = document.getElementById('ca-rep-tval');
    if (tVal) tVal.textContent = 'Loading...';

    try {
        const data = await reportsApi.getAnalytics();
        renderAnalytics(data);
    } catch (e) {
        console.warn('Analytics API unavailable, showing empty state:', e);
        renderEmptyState();
    }
});

function renderAnalytics(data) {
    if (!data) return;
    const tVal = document.getElementById('ca-rep-tval');
    const tSub = document.getElementById('ca-rep-tsub');
    const aVal = document.getElementById('ca-rep-aval');
    const aSub = document.getElementById('ca-rep-asub');
    const cVal = document.getElementById('ca-rep-cval');
    const cSub = document.getElementById('ca-rep-csub');

    if (tVal) tVal.textContent = data.timeToHire;
    if (tSub) tSub.textContent = data.timeToHireSub;
    if (aVal) aVal.textContent = data.acceptanceRate;
    if (aSub) aSub.textContent = data.acceptanceRateSub;
    if (cVal) cVal.textContent = data.costPerHire;
    if (cSub) cSub.textContent = data.costPerHireSub;
}

function renderEmptyState() {
    const tVal = document.getElementById('ca-rep-tval');
    const tSub = document.getElementById('ca-rep-tsub');
    const aVal = document.getElementById('ca-rep-aval');
    const aSub = document.getElementById('ca-rep-asub');
    const cVal = document.getElementById('ca-rep-cval');
    const cSub = document.getElementById('ca-rep-csub');

    if (tVal) tVal.textContent = '0 Days';
    if (tSub) tSub.textContent = 'No hires recorded in period';
    if (aVal) aVal.textContent = '0.0%';
    if (aSub) aSub.textContent = 'No offers extended yet';
    if (cVal) cVal.textContent = 'Active';
    if (cSub) cSub.textContent = 'Subscription quota intact';
}
