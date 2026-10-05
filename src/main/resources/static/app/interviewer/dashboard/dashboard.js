import { dashboardApi } from './dashboard.api.js';
import { storage } from '/js/core/storage.js';

let currentDashboardData = null;

export async function initDashboard() {
    populateUserGreeting();
    await loadDashboardData();
    setupEventListeners();
}

function populateUserGreeting() {
    try {
        const user = storage.getUser();
        if (user) {
            const nameEl = document.getElementById('user-greeting-name');
            const firstName = (user.fullName || user.name || 'Koram').split(' ')[0];
            if (nameEl) nameEl.textContent = firstName;
        }
    } catch (e) {}
}

async function loadDashboardData() {
    try {
        const res = await dashboardApi.getDashboardMetrics();
        if (res && res.success && res.data) {
            currentDashboardData = res.data;
            renderKPIs(res.data.kpis);
            renderNextInterview(res.data.nextInterview);
            renderTodayInterviews(res.data.todayInterviewsList);
            renderPendingEvaluations(res.data.pendingEvaluationsList);
        }
    } catch (err) {
        console.error('Failed to load dashboard metrics:', err);
    }
}

function renderKPIs(kpis) {
    if (!kpis) return;
    document.getElementById('kpi-today').textContent = String(kpis.todayInterviews).padStart(2, '0');
    document.getElementById('kpi-upcoming').textContent = String(kpis.upcomingInterviews).padStart(2, '0');
    document.getElementById('kpi-pending').textContent = String(kpis.pendingEvaluations).padStart(2, '0');
    document.getElementById('kpi-completed').textContent = String(kpis.completedInterviews);
}

function renderNextInterview(next) {
    if (!next) return;
    document.getElementById('next-time').textContent = next.time;
    document.getElementById('next-candidate').textContent = next.candidateName;
    document.getElementById('next-position').textContent = next.position;
    document.getElementById('next-round').textContent = next.round;
    document.getElementById('next-duration').textContent = next.duration;

    const btnJoin = document.getElementById('btn-join-next');
    if (btnJoin) {
        btnJoin.onclick = () => openMeetingModal(next);
    }
}

function renderTodayInterviews(list) {
    const tbody = document.getElementById('today-interviews-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align:center; padding:32px; color:#64748B;">
                    🎉 You currently have no more interviews scheduled for today.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = list.map(item => {
        const initials = item.candidateName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        return `
            <tr>
                <td><strong>${item.time}</strong></td>
                <td>
                    <div class="candidate-cell">
                        <div class="candidate-avatar">${initials}</div>
                        <div>
                            <span class="candidate-name">${item.candidateName}</span>
                            <span class="candidate-sub">ID: #${item.candidateId}</span>
                        </div>
                    </div>
                </td>
                <td>${item.position}</td>
                <td><span class="iv-tag">${item.round}</span></td>
                <td><span class="status-badge scheduled">${item.status}</span></td>
                <td style="text-align: right;">
                    <div style="display:flex; gap:8px; justify-content:flex-end;">
                        <a href="/app/interviewer/candidate-profile/candidate-profile.html?id=${item.candidateId}" class="iv-btn secondary sm">View Candidate</a>
                        <button type="button" class="iv-btn primary sm" onclick="window.triggerJoinModal(${item.id})">Join Interview</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPendingEvaluations(list) {
    const tbody = document.getElementById('pending-evaluations-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align:center; padding:32px; color:#059669; font-weight:600;">
                    ✅ All evaluations submitted! You are completely caught up.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = list.map(item => `
        <tr>
            <td><strong>${item.candidateName}</strong></td>
            <td>${item.position}</td>
            <td>${item.round}</td>
            <td>${item.date}</td>
            <td style="text-align: right;">
                <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.id}&candidateId=${item.candidateId}" class="iv-btn primary sm">
                    Evaluate
                </a>
            </td>
        </tr>
    `).join('');
}

function openMeetingModal(interview) {
    const modal = document.getElementById('join-meeting-modal');
    if (!modal) return;
    document.getElementById('modal-candidate-name').textContent = interview.candidateName;
    document.getElementById('modal-position-title').textContent = `${interview.position} — ${interview.round}`;
    document.getElementById('modal-time-slot').textContent = `${interview.time} (${interview.duration || '45 min'})`;
    document.getElementById('btn-open-meeting-link').href = interview.meetingUrl || '#';
    modal.style.display = 'flex';
}

function setupEventListeners() {
    const modal = document.getElementById('join-meeting-modal');
    const closeBtn = document.getElementById('close-meeting-modal');
    const cancelBtn = document.getElementById('btn-cancel-meeting');

    if (closeBtn) closeBtn.onclick = () => modal.style.display = 'none';
    if (cancelBtn) cancelBtn.onclick = () => modal.style.display = 'none';

    window.triggerJoinModal = (interviewId) => {
        if (!currentDashboardData || !currentDashboardData.todayInterviewsList) return;
        const found = currentDashboardData.todayInterviewsList.find(i => i.id === interviewId);
        if (found) openMeetingModal(found);
    };
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboard);
} else {
    initDashboard();
}
