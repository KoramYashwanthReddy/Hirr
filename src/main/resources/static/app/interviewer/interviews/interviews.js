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
        if (res && res.success && res.data) {
            currentInterviewsList = res.data;
            renderInterviewsTable(res.data);
        }
    } catch (e) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:32px; color:#EF4444;">Failed to load interviews.</td></tr>';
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
        const statusClass = item.status.toLowerCase();
        let actionsHtml = '';

        if (item.status === 'Upcoming' || item.status === 'Today') {
            actionsHtml = `
                <div style="display:flex; gap:8px; justify-content:flex-end;">
                    <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View</a>
                    <button type="button" class="iv-btn primary sm" onclick="window.triggerJoinModal(${item.id})">Join</button>
                </div>
            `;
        } else if (item.status === 'Completed') {
            if (!item.evaluated) {
                actionsHtml = `
                    <div style="display:flex; gap:8px; justify-content:flex-end;">
                        <a href="/app/interviewer/interview-details/interview-details.html?id=${item.id}" class="iv-btn secondary sm">View</a>
                        <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.id}&candidateId=${item.candidateId}" class="iv-btn primary sm">Evaluate</a>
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
                    <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.candidateId}" class="candidate-name-block">
                        ${item.candidateName}
                    </a>
                </td>
                <td>${item.job}</td>
                <td><span class="iv-tag">${item.round}</span></td>
                <td><strong>${item.date}</strong> at ${item.time}</td>
                <td>${item.type}</td>
                <td><span class="status-pill ${statusClass}">${item.status}</span></td>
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
        document.getElementById('modal-candidate-name').textContent = found.candidateName;
        document.getElementById('modal-position-title').textContent = `${found.job} — ${found.round}`;
        document.getElementById('modal-time-slot').textContent = `${found.date} at ${found.time}`;
        document.getElementById('btn-open-meeting-link').href = found.meetingUrl || '#';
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
