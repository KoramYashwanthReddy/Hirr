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

    tbody.innerHTML = list.map(item => {
        const name = item.name || 'Candidate';
        const email = item.email || '';
        const position = item.position || item.jobTitle || 'Role';
        const exp = item.experience || 'On profile';
        const round = item.round ? String(item.round).replace(/_/g, ' ') : 'Interview';
        const dateStr = item.date || item.scheduledDate || '-';
        const timeStr = item.time || item.scheduledTime || '-';
        const rawStatus = item.status ? String(item.status) : 'SCHEDULED';
        const statusDisplay = rawStatus.charAt(0).toUpperCase() + rawStatus.slice(1).toLowerCase();
        const statusClass = rawStatus.toLowerCase().includes('eval') ? 'in-review' : 'scheduled';
        const ivId = item.interviewId || '';

        return `
            <tr>
                <td>
                    <div>
                        <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.id}" class="cand-profile-link">${name}</a>
                        <span class="cand-sub">${email}</span>
                    </div>
                </td>
                <td>${position}</td>
                <td>${exp}</td>
                <td><span class="iv-tag">${round}</span></td>
                <td><strong>${dateStr}</strong> at ${timeStr}</td>
                <td><span class="status-badge ${statusClass}">${statusDisplay}</span></td>
                <td style="text-align: right;">
                    <div style="display:flex; gap:6px; justify-content:flex-end;">
                        <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.id}" class="iv-btn secondary sm">View Profile</a>
                        ${ivId ? `<a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${ivId}&candidateId=${item.id}" class="iv-btn primary sm">Evaluate</a>` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCandidates);
} else {
    initCandidates();
}
