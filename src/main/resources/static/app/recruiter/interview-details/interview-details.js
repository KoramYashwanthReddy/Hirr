import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { interviewDetailsApi } from './interview-details.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const intId = urlParams.get('id') || 'int-101';

    await loadDetails(intId);
});

async function loadDetails(id) {
    const data = await interviewDetailsApi.getInterviewDetails(id);
    if (!data) return;

    document.getElementById('id-cand').textContent = data.candidate;
    document.getElementById('id-job').textContent = `${data.job} • ${data.round}`;
    document.getElementById('id-status').textContent = `● ${data.status}`;

    document.getElementById('id-date').textContent = data.date;
    document.getElementById('id-time').textContent = data.time;
    document.getElementById('id-interviewer').textContent = data.interviewer;
    document.getElementById('id-type').textContent = data.type;
    document.getElementById('id-agenda').textContent = data.agenda;

    const joinBtn = document.getElementById('id-join-btn');
    if (joinBtn && data.meetingUrl) {
        joinBtn.href = data.meetingUrl;
    }
}
