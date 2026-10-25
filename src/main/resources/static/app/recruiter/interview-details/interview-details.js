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

    const rescheduleBtn = document.getElementById('id-reschedule-btn');
    if (rescheduleBtn) {
        rescheduleBtn.onclick = async () => {
            const newDate = prompt('Enter new date (YYYY-MM-DD):', data.date || new Date().toISOString().split('T')[0]);
            if (!newDate) return;
            const newTime = prompt('Enter new time (HH:mm):', '11:00');
            if (!newTime) return;
            const reason = prompt('Reason for rescheduling:', 'Candidate schedule change');
            try {
                await interviewDetailsApi.rescheduleInterview(id, { date: newDate, time: newTime, reason: reason });
                alert('Interview rescheduled successfully!');
                window.location.reload();
            } catch (err) {
                alert('Failed to reschedule interview: ' + (err.message || err));
            }
        };
    }

    const cancelBtn = document.getElementById('id-cancel-btn');
    if (cancelBtn) {
        cancelBtn.onclick = async () => {
            const reason = prompt('Reason for cancellation:', 'Candidate withdrew / Position closed');
            if (reason === null) return;
            try {
                await interviewDetailsApi.cancelInterview(id, reason);
                alert('Interview cancelled.');
                window.location.reload();
            } catch (err) {
                alert('Failed to cancel interview: ' + (err.message || err));
            }
        };
    }

    const completeBtn = document.getElementById('id-complete-btn');
    if (completeBtn) {
        completeBtn.onclick = async () => {
            const notes = prompt('Enter interview completion summary / feedback notes:', 'Candidate cleared technical round successfully.');
            if (notes === null) return;
            try {
                await interviewDetailsApi.completeInterview(id, notes);
                alert('Interview marked as COMPLETED.');
                window.location.reload();
            } catch (err) {
                alert('Failed to mark interview as completed: ' + (err.message || err));
            }
        };
    }
}

