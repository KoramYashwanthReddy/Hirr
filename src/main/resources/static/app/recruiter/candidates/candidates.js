import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { candidatesApi } from './candidates.api.js';

let allCandidates = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadCandidates();
    setupEventListeners();
});

async function loadCandidates() {
    allCandidates = await candidatesApi.getCandidates();
    renderCandidates();
}

function renderCandidates() {
    const tbody = document.getElementById('cands-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('cands-search-input')?.value || '').toLowerCase();
    const locFilter = document.getElementById('cands-loc-filter')?.value || '';

    const filtered = allCandidates.filter(c => {
        if (locFilter && c.location !== locFilter) return false;
        if (searchTerm && !c.name.toLowerCase().includes(searchTerm) && !c.position.toLowerCase().includes(searchTerm)) return false;
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:32px; color:#64748B;">No candidates found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(c => `
        <tr>
            <td>
                <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${c.id}" style="font-weight:700; color:#0F172A; text-decoration:none;">${c.name}</a>
            </td>
            <td>${c.position}</td>
            <td><strong>${c.exp}</strong></td>
            <td>${c.location}</td>
            <td><span class="rc-status-pill blue">${c.stage}</span></td>
            <td style="color:#64748B; font-size:0.8rem;">${c.lastActivity}</td>
            <td style="font-size:0.8rem; color:#475569;">${c.recruiter}</td>
            <td><span class="rc-status-pill green">${c.status}</span></td>
            <td>
                <div style="display:flex; gap:6px;">
                    <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${c.id}" class="rc-btn-sm rc-btn-secondary">View Profile</a>
                    <a href="/app/recruiter/interview-scheduling/interview-scheduling.html?candidateId=${c.id}" class="rc-btn-sm rc-btn-primary">Schedule</a>
                </div>
            </td>
        </tr>
    `).join('');
}

function setupEventListeners() {
    document.getElementById('cands-search-input')?.addEventListener('input', renderCandidates);
    document.getElementById('cands-loc-filter')?.addEventListener('change', renderCandidates);
}
