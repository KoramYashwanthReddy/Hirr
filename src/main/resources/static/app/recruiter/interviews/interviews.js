import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { interviewsApi } from './interviews.api.js';

let allInterviews = [];
let activeTab = 'ALL';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadInterviews();
    setupEventListeners();
});

async function loadInterviews() {
    allInterviews = await interviewsApi.getInterviews();
    renderInterviews();
}

function renderInterviews() {
    const tbody = document.getElementById('interviews-table-body');
    if (!tbody) return;

    const filtered = allInterviews.filter(i => {
        if (activeTab !== 'ALL' && (i.status || '').toUpperCase() !== activeTab.toUpperCase()) return false;
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#64748B;">No interviews match criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(i => `
        <tr>
            <td><strong>${i.candidate}</strong></td>
            <td>${i.job}</td>
            <td>${i.round}</td>
            <td style="font-size:0.8rem; color:#475569;">${i.interviewer}</td>
            <td style="color:#2563EB; font-weight:600;">${i.date} ${i.time}</td>
            <td><span class="rc-status-pill blue">${i.type}</span></td>
            <td><span class="rc-status-pill ${i.status === 'Completed' ? 'green' : 'amber'}">${i.status}</span></td>
            <td>
                <div style="display:flex; gap:6px;">
                    <a href="/app/recruiter/interview-details/interview-details.html?id=${i.id}" class="rc-btn-sm rc-btn-secondary">View</a>
                    <a href="/app/recruiter/feedback/feedback.html?interviewId=${i.id}" class="rc-btn-sm rc-btn-primary">Feedback</a>
                </div>
            </td>
        </tr>
    `).join('');
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            activeTab = e.target.getAttribute('data-tab');
            renderInterviews();
        });
    });
}
