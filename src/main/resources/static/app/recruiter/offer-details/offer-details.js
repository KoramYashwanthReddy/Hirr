import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { offerDetailsApi } from './offer-details.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const offerId = urlParams.get('id') || 'off-101';

    await loadOffer(offerId);
});

async function loadOffer(id) {
    const data = await offerDetailsApi.getOfferDetails(id);
    if (!data) return;

    document.getElementById('od-cand').textContent = data.candidate;
    document.getElementById('od-job').textContent = data.job;
    document.getElementById('od-status').textContent = `● ${data.status}`;
    document.getElementById('od-salary').textContent = data.salary;
    document.getElementById('od-date').textContent = data.joiningDate;
    document.getElementById('od-approval').textContent = data.approvalChain;

    const benEl = document.getElementById('od-benefits');
    if (benEl && data.benefits) {
        benEl.innerHTML = data.benefits.map(b => `<li>${b}</li>`).join('');
    }
}
