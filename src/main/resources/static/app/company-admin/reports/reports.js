import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { reportsApi } from './reports.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const data = await reportsApi.getAnalytics();
        renderAnalytics(data);
    } catch (e) {
        console.error('Failed to load analytics:', e);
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
    if (tSub) tSub.textContent = `\u2191 ${data.timeToHireSub}`;
    if (aVal) aVal.textContent = data.acceptanceRate;
    if (aSub) aSub.textContent = data.acceptanceRateSub;
    if (cVal) cVal.textContent = data.costPerHire;
    if (cSub) cSub.textContent = `\u2193 ${data.costPerHireSub}`;
}
