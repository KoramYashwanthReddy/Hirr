import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { interviewSchedulingApi } from './interview-scheduling.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadInterviewers();
    setupEventListeners();
});

async function loadInterviewers() {
    try {
        const candidates = await interviewSchedulingApi.getSchedulableCandidates();
        const candSelect = document.getElementById('sched-cand');
        if (candSelect && Array.isArray(candidates) && candidates.length > 0) {
            candSelect.innerHTML = candidates.map(c => 
                `<option value="${c.candidateName || c.name || c.id}" data-app-id="${c.applicationId || c.id}" data-job-title="${c.jobTitle || ''}">${c.candidateName || c.name} (${c.jobTitle || 'Applicant'})</option>`
            ).join('');
        }
    } catch (e) {
        // Fallback to default options
    }

    const list = await interviewSchedulingApi.getAvailableInterviewers();
    const select = document.getElementById('sched-interviewer');
    if (select && Array.isArray(list) && list.length > 0) {
        select.innerHTML = list.map(i => `<option value="${i.name || i.email}">${i.name || i.email} (${i.role || 'Interviewer'})</option>`).join('');
    }

    const dateInput = document.getElementById('sched-date');
    if (dateInput) {
        dateInput.value = new Date().toISOString().split('T')[0];
    }
}


function setupEventListeners() {
    document.getElementById('form-schedule-interview')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            candidate: document.getElementById('sched-cand').value,
            job: document.getElementById('sched-job').value,
            round: document.getElementById('sched-round').value,
            interviewer: document.getElementById('sched-interviewer').value,
            date: document.getElementById('sched-date').value,
            time: document.getElementById('sched-time').value,
            type: document.getElementById('sched-type').value,
            link: document.getElementById('sched-link').value,
            msg: document.getElementById('sched-msg').value
        };

        await interviewSchedulingApi.scheduleInterview(payload);
        alert(`Interview successfully scheduled for ${payload.candidate}!`);
        window.location.href = '/app/recruiter/interviews/interviews.html';
    });
}
