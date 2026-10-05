import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { applicationsApi } from './applications.api.js';

let allApps = [];
let currentStageFilter = 'ALL';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const filterParam = urlParams.get('filter');
    if (filterParam === 'needs_review') {
        currentStageFilter = 'Screening';
    }

    await loadApplications();
    setupEventListeners();
});

async function loadApplications() {
    allApps = await applicationsApi.getApplications();
    renderApplications();
}

function renderApplications() {
    const tbody = document.getElementById('apps-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('apps-search-input')?.value || '').toLowerCase();
    const jobFilter = document.getElementById('apps-job-filter')?.value || '';

    const filtered = allApps.filter(a => {
        if (currentStageFilter !== 'ALL' && a.stage !== currentStageFilter) return false;
        if (jobFilter && a.job !== jobFilter) return false;
        if (searchTerm && !a.candidate.toLowerCase().includes(searchTerm) && !a.id.toLowerCase().includes(searchTerm)) return false;
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#64748B;">No applications found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(a => `
        <tr>
            <td>
                <a href="/app/recruiter/application-details/application-details.html?id=${a.id}" style="font-weight:700; color:#0F172A; text-decoration:none;">${a.candidate}</a>
                <div style="font-size:0.75rem; color:#64748B;">${a.id}</div>
            </td>
            <td>${a.job}</td>
            <td style="color:#64748B;">${a.applied}</td>
            <td><strong>${a.exp}</strong></td>
            <td><span class="rc-status-pill blue">${a.stage}</span></td>
            <td><span class="rc-status-pill green">${a.status}</span></td>
            <td style="font-size:0.8rem; color:#475569;">${a.recruiter}</td>
            <td>
                <div style="display:flex; gap:6px;">
                    <a href="/app/recruiter/application-details/application-details.html?id=${a.id}" class="rc-btn-sm rc-btn-secondary">View</a>
                    <a href="/app/recruiter/screening/screening.html?appId=${a.id}" class="rc-btn-sm rc-btn-primary">Screen</a>
                </div>
            </td>
        </tr>
    `).join('');
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        const stage = tab.getAttribute('data-stage');
        if (stage === currentStageFilter) {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
        }

        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            currentStageFilter = e.target.getAttribute('data-stage');
            renderApplications();
        });
    });

    document.getElementById('apps-search-input')?.addEventListener('input', renderApplications);
    document.getElementById('apps-job-filter')?.addEventListener('change', renderApplications);
}
