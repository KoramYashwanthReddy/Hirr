import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { offersApi } from './offers.api.js';

let allOffers = [];
let activeTab = 'ALL';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.get('tab') === 'pending') {
        activeTab = 'Pending Approval';
    }

    await loadOffers();
    setupEventListeners();
});

async function loadOffers() {
    allOffers = await offersApi.getOffers();
    renderOffers();
}

function renderOffers() {
    const tbody = document.getElementById('offers-table-body');
    if (!tbody) return;

    const filtered = allOffers.filter(o => {
        if (activeTab !== 'ALL' && o.status !== activeTab) return false;
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#64748B;">No offer records match criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(o => `
        <tr>
            <td><strong>${o.candidate}</strong></td>
            <td>${o.job}</td>
            <td style="color:#64748B;">${o.offerDate}</td>
            <td><strong style="color:#16A34A;">${o.salary}</strong></td>
            <td style="color:#64748B;">${o.expiry}</td>
            <td><span class="rc-status-pill ${o.status === 'Accepted' ? 'green' : 'amber'}">${o.status}</span></td>
            <td>
                <a href="/app/recruiter/offer-details/offer-details.html?id=${o.id}" class="rc-btn-sm rc-btn-secondary">View Offer</a>
            </td>
        </tr>
    `).join('');
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        const tVal = tab.getAttribute('data-tab');
        if (tVal === activeTab) {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
        }

        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            activeTab = e.target.getAttribute('data-tab');
            renderOffers();
        });
    });
}
