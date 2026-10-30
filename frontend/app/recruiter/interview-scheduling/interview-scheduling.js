import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { interviewSchedulingApi } from './interview-scheduling.api.js';

let selectedInterviewerIds = new Set();
let candidateList = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadInitialData();
    setupEventListeners();
});

async function loadInitialData() {
    try {
        candidateList = await interviewSchedulingApi.getSchedulableCandidates();
        const candSelect = document.getElementById('sched-cand');
        if (candSelect && Array.isArray(candidateList) && candidateList.length > 0) {
            candSelect.innerHTML = candidateList.map(c => 
                `<option value="${c.id || c.applicationId}" data-job="${c.jobTitle || ''}">${c.candidateName || c.name} (${c.jobTitle || 'Applicant'})</option>`
            ).join('');
            updateSelectedJobTitle();
        }
    } catch (e) {
        console.warn('Could not fetch schedulable candidates, using defaults');
    }

    try {
        const interviewers = await interviewSchedulingApi.getAvailableInterviewers();
        const container = document.getElementById('interviewer-chip-container');
        if (container && Array.isArray(interviewers) && interviewers.length > 0) {
            container.innerHTML = interviewers.map((i, idx) => `
                <div class="rc-interviewer-chip ${idx === 0 ? 'selected' : ''}" data-id="${i.id}">
                    <span>👤 ${i.name}</span>
                    <small style="opacity:0.8;">(${i.role || 'Panelist'})</small>
                </div>
            `).join('');

            if (interviewers.length > 0) {
                selectedInterviewerIds.add(String(interviewers[0].id));
            }

            container.querySelectorAll('.rc-interviewer-chip').forEach(chip => {
                chip.addEventListener('click', () => {
                    const id = chip.getAttribute('data-id');
                    if (chip.classList.contains('selected')) {
                        if (selectedInterviewerIds.size > 1) {
                            chip.classList.remove('selected');
                            selectedInterviewerIds.delete(id);
                        }
                    } else {
                        chip.classList.add('selected');
                        selectedInterviewerIds.add(id);
                    }
                });
            });
        }
    } catch (e) {
        console.warn('Could not fetch interviewers, using fallback');
    }

    // Set default tomorrow date
    const dateInput = document.getElementById('sched-date');
    if (dateInput) {
        const tomorrow = new Date();
        tomorrow.setDate(tomorrow.getDate() + 1);
        dateInput.value = tomorrow.toISOString().split('T')[0];
    }
}

function updateSelectedJobTitle() {
    const candSelect = document.getElementById('sched-cand');
    const jobInput = document.getElementById('sched-job');
    if (candSelect && jobInput) {
        const selectedOpt = candSelect.options[candSelect.selectedIndex];
        if (selectedOpt && selectedOpt.getAttribute('data-job')) {
            jobInput.value = selectedOpt.getAttribute('data-job');
        }
    }
}

function setupEventListeners() {
    document.getElementById('sched-cand')?.addEventListener('change', updateSelectedJobTitle);

    document.getElementById('btn-check-conflicts')?.addEventListener('click', async () => {
        const date = document.getElementById('sched-date').value;
        const time = document.getElementById('sched-time').value;
        const tz = document.getElementById('sched-tz').value;
        const duration = parseInt(document.getElementById('sched-duration').value || '60', 10);

        if (!date || !time) {
            alert('Please select both scheduled date and time first.');
            return;
        }

        const conflictBox = document.getElementById('conflict-alert');
        conflictBox.style.display = 'block';
        conflictBox.className = 'rc-conflict-alert';
        conflictBox.innerText = 'Checking availability against panel calendar matrix...';

        const scheduledAt = `${date}T${time}:00`;
        const interviewerIds = Array.from(selectedInterviewerIds).map(id => parseInt(id, 10));

        const res = await interviewSchedulingApi.checkConflicts({
            scheduledAt,
            durationMinutes: duration,
            timezone: tz,
            interviewerIds
        });

        if (res.hasConflict) {
            conflictBox.className = 'rc-conflict-alert warning';
            const details = (res.conflicts || []).map(c => `• ${c.interviewerName || 'Panelist'}: ${c.description || 'Conflict detected'}`).join('\n');
            conflictBox.innerText = `⚠️ Schedule Conflict Detected:\n${details || 'Selected slot is unavailable for one or more panel members.'}`;
        } else {
            conflictBox.className = 'rc-conflict-alert success';
            conflictBox.innerText = `✅ All ${interviewerIds.length} panel member(s) are clear! No scheduling conflicts detected for ${date} at ${time} [${tz}].`;
        }
    });

    document.getElementById('btn-find-slots')?.addEventListener('click', async () => {
        const slotsContainer = document.getElementById('suggested-slots-container');
        slotsContainer.style.display = 'block';
        slotsContainer.innerHTML = '<em>Searching next available slots across interviewer calendars...</em>';

        const candSelect = document.getElementById('sched-cand');
        const interviewId = candSelect ? candSelect.value : 101;
        const tz = document.getElementById('sched-tz').value;
        const interviewerIds = Array.from(selectedInterviewerIds).map(id => parseInt(id, 10));

        const slots = await interviewSchedulingApi.findAvailableSlots(interviewId, {
            durationMinutes: 60,
            timezone: tz,
            interviewerIds
        });

        if (slots && slots.length > 0) {
            slotsContainer.innerHTML = '<strong>Suggested Available Openings:</strong><ul style="margin:6px 0 0 16px;">' +
                slots.slice(0, 4).map(s => `<li>${s}</li>`).join('') +
                '</ul>';
        } else {
            slotsContainer.innerHTML = '<em>Standard business hours (9:00 AM, 11:00 AM, 02:00 PM) are available over the upcoming week.</em>';
        }
    });

    document.getElementById('btn-preview-template')?.addEventListener('click', async () => {
        const previewBox = document.getElementById('template-preview-box');
        const templateKey = document.getElementById('sched-template').value;
        const date = document.getElementById('sched-date').value;
        const time = document.getElementById('sched-time').value;
        const tz = document.getElementById('sched-tz').value;
        const candSelect = document.getElementById('sched-cand');
        const candidateName = candSelect ? candSelect.options[candSelect.selectedIndex]?.text?.split(' (')[0] : 'Candidate';
        const jobTitle = document.getElementById('sched-job').value;

        previewBox.style.display = 'block';
        previewBox.innerText = 'Rendering communication template preview...';

        const preview = await interviewSchedulingApi.previewTemplate({
            templateKey,
            variables: {
                candidateName,
                jobTitle,
                companyName: 'Enterprise Cloud Corp',
                interviewDate: date,
                interviewTime: time,
                interviewTimezone: tz,
                interviewFormat: document.getElementById('sched-type').value,
                interviewLink: document.getElementById('sched-link').value
            }
        });

        if (preview) {
            previewBox.innerText = `Subject: ${preview.subject}\n\n${preview.renderedBody}`;
        } else {
            previewBox.innerText = `Subject: Interview Invitation: ${jobTitle}\n\nDear ${candidateName},\n\nYou are invited to an interview for ${jobTitle} on ${date} at ${time} (${tz}).\nLink: ${document.getElementById('sched-link').value}\n\nBest regards,\nRecruitment Team`;
        }
    });

    document.getElementById('form-schedule-interview')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const candSelect = document.getElementById('sched-cand');
        const interviewId = candSelect ? candSelect.value : 101;
        const date = document.getElementById('sched-date').value;
        const time = document.getElementById('sched-time').value;

        const payload = {
            scheduledAt: `${date}T${time}:00`,
            durationMinutes: parseInt(document.getElementById('sched-duration').value || '60', 10),
            timezone: document.getElementById('sched-tz').value,
            interviewType: document.getElementById('sched-type').value,
            meetingPlatform: 'Google Meet',
            meetingLink: document.getElementById('sched-link').value,
            notes: document.getElementById('sched-notes').value,
            interviewerIds: Array.from(selectedInterviewerIds).map(id => parseInt(id, 10))
        };

        const btn = document.getElementById('btn-submit-schedule');
        if (btn) btn.disabled = true;

        try {
            await interviewSchedulingApi.scheduleInterview(interviewId, payload);
            alert(`Interview successfully scheduled with panel interviewers and candidate invitation dispatched!`);
            window.location.href = '/app/recruiter/interviews/interviews.html';
        } catch (err) {
            alert(`Scheduling error: ${err.message || 'Unable to schedule interview'}`);
        } finally {
            if (btn) btn.disabled = false;
        }
    });
}
