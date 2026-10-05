import { candidatesApi } from './candidates.api.js';

let searchQuery = '';
let selectedJob = '';

export async function initCandidates() {
    setupFilters();
    await loadCandidates();
}

function setupFilters() {
    const searchInput = document.getElementById('cand-search-input');
    const jobSelect = document.getElementById('cand-job-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                searchQuery = e.target.value.trim();
                loadCandidates();
            }, 200);
        });
    }

    if (jobSelect) {
        jobSelect.addEventListener('change', (e) => {
            selectedJob = e.target.value;
            loadCandidates();
        });
    }
}

async function loadCandidates() {
    const tbody = document.getElementById('candidates-tbody');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px;">Loading assigned candidates...</td></tr>';

    try {
        const res = await candidatesApi.getAssignedCandidates(searchQuery, selectedJob);
        if (res && res.success && res.data) {
            renderTable(res.data);
        }
    } catch (e) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px; color:#EF4444;">Failed to load candidates.</td></tr>';
    }
}

function renderTable(list) {
    const tbody = document.getElementById('candidates-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px; color:#64748B;">No assigned candidates found.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(item => `
        <tr>
            <td>
                <div>
                    <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.id}" class="cand-profile-link">${item.name}</a>
                    <span class="cand-sub">${item.email}</span>
                </div>
            </td>
            <td>${item.position}</td>
            <td>${item.experience}</td>
            <td><span class="iv-tag">${item.round}</span></td>
            <td><strong>${item.date}</strong> at ${item.time}</td>
            <td><span class="status-badge scheduled">${item.status}</span></td>
            <td style="text-align: right;">
                <div style="display:flex; gap:6px; justify-content:flex-end;">
                    <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.id}" class="iv-btn secondary sm">View Profile</a>
                    <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.interviewId}&candidateId=${item.id}" class="iv-btn primary sm">Evaluate</a>
                </div>
            </td>
        </tr>
    `).join('');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCandidates);
} else {
    initCandidates();
}
