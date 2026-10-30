import { interviewDetailsApi } from './interview-details.api.js';

let currentInterviewData = null;

export async function initInterviewDetails() {
    const params = new URLSearchParams(window.location.search);
    const id = params.get('id');
    if (!id) {
        const content = document.querySelector('.iv-content');
        if (content) {
            content.innerHTML = '<div class="iv-card" style="padding:32px; text-align:center;"><h3>No interview ID specified.</h3><a href="/app/interviewer/interviews/interviews.html" class="iv-btn primary" style="margin-top:16px; display:inline-block;">Return to My Interviews</a></div>';
        }
        return;
    }
    await loadInterviewDetails(id);
    setupNotesHandler(id);
}

async function loadInterviewDetails(id) {
    try {
        const res = await interviewDetailsApi.getInterviewById(id);
        if (res && res.success && res.data) {
            currentInterviewData = res.data;
            try {
                const [notesRes, jobRes] = await Promise.all([
                    interviewDetailsApi.getInterviewNotes(id),
                    interviewDetailsApi.getJobContext(id)
                ]);
                if (notesRes && notesRes.success) {
                    currentInterviewData.notes = notesRes.data || [];
                }
                if (jobRes && jobRes.success && jobRes.data) {
                    currentInterviewData.jobContext = jobRes.data;
                }
            } catch (err) {
                console.warn('Optional context fetch error:', err);
            }
            renderDetails(currentInterviewData);
        } else {
            const content = document.querySelector('.iv-content');
            if (content) {
                content.innerHTML = `<div class="iv-card" style="padding:32px; text-align:center;"><h3 style="color:#EF4444;">${res?.error || 'Interview not found or unauthorized.'}</h3><a href="/app/interviewer/interviews/interviews.html" class="iv-btn secondary" style="margin-top:16px; display:inline-block;">Back to Interviews</a></div>`;
            }
        }
    } catch (e) {
        console.error('Failed to load interview details:', e);
        const content = document.querySelector('.iv-content');
        if (content) {
            content.innerHTML = `<div class="iv-card" style="padding:32px; text-align:center;"><h3 style="color:#EF4444;">Failed to load interview details.</h3><a href="/app/interviewer/interviews/interviews.html" class="iv-btn secondary" style="margin-top:16px; display:inline-block;">Back to Interviews</a></div>`;
        }
    }
}

function renderDetails(data) {
    const candName = data.candidateName || (data.candidate ? data.candidate.name : 'Candidate');
    const candId = data.candidateId || (data.candidate ? data.candidate.id : '');
    const jobTitle = data.jobTitle || 'Position';
    const roundStr = data.round ? String(data.round).replace(/_/g, ' ') : 'Technical Round';

    let dateStr = data.scheduledDate || '-';
    let timeStr = data.scheduledTime || '-';
    if (data.scheduledAt) {
        try {
            const d = new Date(data.scheduledAt);
            dateStr = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
            timeStr = d.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
        } catch (ignored) {}
    }

    const durationStr = data.durationMinutes ? `${data.durationMinutes} minutes` : (data.duration || '45 minutes');
    const rawStatus = data.status ? String(data.status) : 'SCHEDULED';
    const statusDisplay = rawStatus.charAt(0).toUpperCase() + rawStatus.slice(1).toLowerCase();
    const typeStr = data.interviewType || data.type || 'Technical Video Interview';
    const scheduledBy = data.scheduledBy || (data.jobContext ? data.jobContext.hiringTeam : 'Lead Recruiter');
    const interviewerName = data.interviewer || (data.assignedInterviewers && data.assignedInterviewers.length > 0 ? data.assignedInterviewers.map(i => i.name).join(', ') : 'You');
    const department = data.jobContext?.department || data.department || 'Engineering';

    const candElem = document.getElementById('iv-det-candidate');
    if (candElem) candElem.textContent = candName;
    const jobElem = document.getElementById('iv-det-job');
    if (jobElem) jobElem.textContent = `${jobTitle} — ${roundStr}`;
    const statusElem = document.getElementById('iv-det-status');
    if (statusElem) statusElem.textContent = statusDisplay;
    const dateElem = document.getElementById('iv-det-date');
    if (dateElem) dateElem.textContent = dateStr;
    const timeElem = document.getElementById('iv-det-time');
    if (timeElem) timeElem.textContent = timeStr;
    const durElem = document.getElementById('iv-det-duration');
    if (durElem) durElem.textContent = durationStr;
    const typeElem = document.getElementById('iv-det-type');
    if (typeElem) typeElem.textContent = typeStr;

    const infoRound = document.getElementById('info-round');
    if (infoRound) infoRound.textContent = roundStr;
    const infoType = document.getElementById('info-type');
    if (infoType) infoType.textContent = typeStr;
    const infoSched = document.getElementById('info-scheduled-by');
    if (infoSched) infoSched.textContent = scheduledBy;
    const infoIv = document.getElementById('info-interviewer');
    if (infoIv) infoIv.textContent = interviewerName;
    const infoJob = document.getElementById('info-job');
    if (infoJob) infoJob.textContent = jobTitle;
    const infoDept = document.getElementById('info-dept');
    if (infoDept) infoDept.textContent = department;

    const candSnapName = document.getElementById('cand-snapshot-name');
    if (candSnapName) candSnapName.textContent = candName;
    const candSnapRole = document.getElementById('cand-snapshot-role');
    if (candSnapRole) candSnapRole.textContent = jobTitle;
    const candSnapExp = document.getElementById('cand-snapshot-exp');
    if (candSnapExp) candSnapExp.textContent = data.candidateSnapshot?.experience || 'Experience on profile';
    const candSnapLoc = document.getElementById('cand-snapshot-loc');
    if (candSnapLoc) candSnapLoc.textContent = data.candidateSnapshot?.location || (data.jobContext?.location || 'Remote');
    const candSnapCurr = document.getElementById('cand-snapshot-curr');
    if (candSnapCurr) candSnapCurr.textContent = data.candidateSnapshot?.currentRole || jobTitle;

    const initials = candName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CD';
    const avatarElem = document.getElementById('cand-snapshot-avatar');
    if (avatarElem) avatarElem.textContent = initials;

    const linkProfile = document.getElementById('link-full-candidate-profile');
    if (linkProfile) linkProfile.href = `/app/interviewer/candidate-profile/candidate-profile.html?id=${candId}`;
    const btnEvaluate = document.getElementById('btn-evaluate-direct');
    if (btnEvaluate) btnEvaluate.href = `/app/interviewer/evaluation-form/evaluation-form.html?id=${data.id}&candidateId=${candId}`;

    const agenda = data.agenda || (data.jobContext?.evaluationCriteria ? data.jobContext.evaluationCriteria.map((c, i) => `${i + 1}. Focus: ${c}`) : [
        '1. Introduction & Candidate Overview',
        '2. Technical Competencies & Problem Solving',
        '3. Systems & Architectural Discussion',
        '4. Role & Cultural Fit',
        '5. Candidate Q&A and Next Steps'
    ]);
    const agendaContainer = document.getElementById('iv-agenda-container');
    if (agendaContainer) {
        agendaContainer.innerHTML = agenda.map(item => `<li>${item}</li>`).join('');
    }

    renderNotesList(data.notes || []);

    const btnJoin = document.getElementById('btn-join-session');
    if (btnJoin) {
        btnJoin.onclick = () => openMeetingModal(data, candName, jobTitle, roundStr, dateStr, timeStr);
    }
}

function renderNotesList(notes) {
    const container = document.getElementById('iv-notes-container');
    if (!container) return;

    if (!notes || notes.length === 0) {
        container.innerHTML = '<p style="font-size:0.85rem; color:#94A3B8;">No private notes added yet.</p>';
        return;
    }

    container.innerHTML = notes.map(note => {
        const author = note.authorName || note.author || 'Interviewer';
        const dateStr = note.createdAt ? new Date(note.createdAt).toLocaleString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }) : (note.date || 'Recently');
        return `
            <div class="iv-note-card">
                <div class="iv-note-header">
                    <span class="iv-note-author">${author} ${note.isPrivate ? '(Private Note 🔒)' : ''}</span>
                    <span class="iv-note-date">${dateStr}</span>
                </div>
                <p class="iv-note-body">${note.noteText || note.text || ''}</p>
            </div>
        `;
    }).join('');
}

function setupNotesHandler(interviewId) {
    const btnSaveNote = document.getElementById('btn-save-note');
    const txtNote = document.getElementById('new-note-text');
    const chkPrivate = document.getElementById('chk-private');

    if (btnSaveNote && txtNote) {
        btnSaveNote.addEventListener('click', async () => {
            const val = txtNote.value.trim();
            if (!val) return;

            btnSaveNote.disabled = true;
            btnSaveNote.textContent = 'Saving...';

            const res = await interviewDetailsApi.addInterviewNote(interviewId, val, chkPrivate ? chkPrivate.checked : true);
            btnSaveNote.disabled = false;
            btnSaveNote.textContent = 'Add Note';

            if (res && res.success && res.data) {
                if (!currentInterviewData.notes) currentInterviewData.notes = [];
                currentInterviewData.notes.unshift(res.data);
                renderNotesList(currentInterviewData.notes);
                txtNote.value = '';
            } else {
                alert(res?.error || 'Failed to add note');
            }
        });
    }

    const modal = document.getElementById('join-meeting-modal');
    const closeBtn = document.getElementById('close-meeting-modal');
    const cancelBtn = document.getElementById('btn-cancel-meeting');

    if (closeBtn) closeBtn.onclick = () => modal.style.display = 'none';
    if (cancelBtn) cancelBtn.onclick = () => modal.style.display = 'none';
}

function openMeetingModal(interview, candName, jobTitle, roundStr, dateStr, timeStr) {
    const modal = document.getElementById('join-meeting-modal');
    if (!modal) return;
    document.getElementById('modal-candidate-name').textContent = candName;
    document.getElementById('modal-position-title').textContent = `${jobTitle} — ${roundStr}`;
    document.getElementById('modal-time-slot').textContent = `${dateStr} at ${timeStr}`;
    document.getElementById('btn-open-meeting-link').href = interview.meetingLink || interview.meetingUrl || '#';
    modal.style.display = 'flex';
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInterviewDetails);
} else {
    initInterviewDetails();
}
