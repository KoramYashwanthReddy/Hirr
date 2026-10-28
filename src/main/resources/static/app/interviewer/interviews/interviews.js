import { interviewsApi } from './interviews.api.js';

let activeTab = 'all';
let searchQuery = '';
let currentInterviewsList = [];

export async function initInterviews() {
    setupTabSwitching();
    setupSearchAndFilter();
    await loadInterviews();
}

function setupTabSwitching() {
    const tabBtns = document.querySelectorAll('.iv-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            activeTab = btn.getAttribute('data-tab');
            loadInterviews();
        });
    });
}

function setupSearchAndFilter() {
    const searchInput = document.getElementById('interviews-search-input');
    const typeSelect = document.getElementById('type-filter-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => {
                searchQuery = e.target.value.trim();
                loadInterviews();
            }, 200);
        });
    }

    if (typeSelect) {
        typeSelect.addEventListener('change', () => {
            loadInterviews();
        });
    }
}

async function loadInterviews() {
    const tbody = document.getElementById('interviews-list-tbody');
    if (!tbody) return;

    tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px;">Loading interviews...</td></tr>';

    try {
        const res = await interviewsApi.getMyInterviews(activeTab, searchQuery);
        if (res && res.success) {
            currentInterviewsList = res.data || [];
            renderInterviewsTable(currentInterviewsList);
            updateBadgeCounts(currentInterviewsList);
        } else {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:32px; color:#EF4444;">${res?.error || 'Failed to load interviews.'}</td></tr>`;
        }
    } catch (e) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px; color:#EF4444;">Failed to load interviews.</td></tr>';
    }
}

function updateBadgeCounts(list) {
    if (!list) return;
    const badgeAll = document.getElementById('badge-all');
    if (badgeAll) {
        badgeAll.textContent = `(${list.length})`;
    }
}

function renderInterviewsTable(list) {
    const tbody = document.getElementById('interviews-list-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px; color:#64748B;">No interviews found matching your criteria.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(item => {
        const candName = item.candidateName || (item.candidate ? item.candidate.name : 'Candidate');
        const candId = item.candidateId || (item.candidate ? item.candidate.id : '');
        const job = item.jobTitle || item.job || 'Position';
        const round = item.round ? String(item.round).replace(/_/g, ' ') : 'Technical Round';

        let dateStr = item.date || '-';
        let timeStr = item.time || '-';
        if (item.scheduledAt) {
            try {
                const d = new Date(item.scheduledAt);
                dateStr = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
                timeStr = d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
            } catch (ignored) {}
        }

        const type = item.interviewType || item.type || 'Video';
        const rawStatus = item.status ? String(item.status) : 'SCHEDULED';
        const statusDisplay = rawStatus.charAt(0).toUpperCase() + rawStatus.slice(1).toLowerCase();
        const statusClass = rawStatus.toLowerCase();
        const meetingUrl = item.meetingLink || item.meetingUrl || '#';
        const isEvaluated = item.hasEvaluation || item.evaluated || false;

        let actionsHtml = '';
        if (rawStatus === 'SCHEDULED' || rawStatus === 'UPCOMING' || rawStatus === 'Upcoming' || rawStatus === 'Today') {
            actionsHtml = `
                <div style="display:flex; gap:8px; justify-content:flex-end;">
                    <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View</a>
                    <button type="button" class="iv-btn primary sm" onclick="window.triggerJoinModal(${item.id})">Join</button>
                </div>
            `;
        } else if (rawStatus === 'COMPLETED' || rawStatus === 'Completed') {
            if (!isEvaluated) {
                actionsHtml = `
                    <div style="display:flex; gap:8px; justify-content:flex-end;">
                        <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View</a>
                        <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.id}&candidateId=${candId}" class="iv-btn primary sm">Evaluate</a>
                    </div>
                `;
            } else {
                actionsHtml = `
                    <div style="display:flex; gap:8px; justify-content:flex-end;">
                        <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View Details</a>
                    </div>
                `;
            }
        } else {
            actionsHtml = `
                <div style="display:flex; gap:8px; justify-content:flex-end;">
                    <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View</a>
                </div>
            `;
        }

        return `
            <tr>
                <td>
                    <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${candId}" class="candidate-name-block">
                        ${candName}
                    </a>
                </td>
                <td>${job}</td>
                <td><span class="iv-tag">${round}</span></td>
                <td><strong>${dateStr}</strong> at ${timeStr}</td>
                <td>${type}</td>
                <td><span class="status-pill ${statusClass}">${statusDisplay}</span></td>
                <td style="text-align: right;">${actionsHtml}</td>
            </tr>
        `;
    }).join('');

    setupModalListeners();
}

function setupModalListeners() {
    window.triggerJoinModal = (id) => {
        const found = currentInterviewsList.find(i => i.id === id);
        if (!found) return;
        const modal = document.getElementById('join-meeting-modal');
        if (!modal) return;

        const candName = found.candidateName || (found.candidate ? found.candidate.name : 'Candidate');
        const job = found.jobTitle || found.job || 'Position';
        const round = found.round ? String(found.round).replace(/_/g, ' ') : 'Technical Round';

        let dateStr = found.date || '-';
        let timeStr = found.time || '-';
        if (found.scheduledAt) {
            try {
                const d = new Date(found.scheduledAt);
                dateStr = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
                timeStr = d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
            } catch (ignored) {}
        }

        document.getElementById('modal-candidate-name').textContent = candName;
        document.getElementById('modal-position-title').textContent = `${job} — ${round}`;
        document.getElementById('modal-time-slot').textContent = `${dateStr} at ${timeStr}`;
        document.getElementById('btn-open-meeting-link').href = found.meetingLink || found.meetingUrl || '#';
        modal.style.display = 'flex';
    };

    const modal = document.getElementById('join-meeting-modal');
    const closeBtn = document.getElementById('close-meeting-modal');
    const cancelBtn = document.getElementById('btn-cancel-meeting');

    if (closeBtn) closeBtn.onclick = () => modal.style.display = 'none';
    if (cancelBtn) cancelBtn.onclick = () => modal.style.display = 'none';
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInterviews);
} else {
    initInterviews();
}
