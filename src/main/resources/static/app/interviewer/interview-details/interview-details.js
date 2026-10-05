import { interviewDetailsApi } from './interview-details.api.js';

let currentInterviewData = null;

export async function initInterviewDetails() {
    const params = new URLSearchParams(window.location.search);
    const id = params.get('id') || '201';
    await loadInterviewDetails(id);
    setupNotesHandler(id);
}

async function loadInterviewDetails(id) {
    try {
        const res = await interviewDetailsApi.getInterviewById(id);
        if (res && res.success && res.data) {
            currentInterviewData = res.data;
            renderDetails(res.data);
        }
    } catch (e) {
        console.error('Failed to load interview details:', e);
    }
}

function renderDetails(data) {
    document.getElementById('iv-det-candidate').textContent = data.candidateName;
    document.getElementById('iv-det-job').textContent = `${data.jobTitle} — ${data.round}`;
    document.getElementById('iv-det-status').textContent = data.status;
    document.getElementById('iv-det-date').textContent = data.scheduledDate;
    document.getElementById('iv-det-time').textContent = data.scheduledTime;
    document.getElementById('iv-det-duration').textContent = data.duration;
    document.getElementById('iv-det-type').textContent = data.interviewType;

    document.getElementById('info-round').textContent = data.round;
    document.getElementById('info-type').textContent = data.interviewType;
    document.getElementById('info-scheduled-by').textContent = data.scheduledBy;
    document.getElementById('info-interviewer').textContent = data.interviewer;
    document.getElementById('info-job').textContent = data.jobTitle;
    document.getElementById('info-dept').textContent = data.department;

    if (data.candidateSnapshot) {
        document.getElementById('cand-snapshot-name').textContent = data.candidateName;
        document.getElementById('cand-snapshot-role').textContent = data.jobTitle;
        document.getElementById('cand-snapshot-exp').textContent = data.candidateSnapshot.experience;
        document.getElementById('cand-snapshot-loc').textContent = data.candidateSnapshot.location;
        document.getElementById('cand-snapshot-curr').textContent = data.candidateSnapshot.currentRole;

        const initials = data.candidateName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
        document.getElementById('cand-snapshot-avatar').textContent = initials;
    }

    document.getElementById('link-full-candidate-profile').href = `/app/interviewer/candidate-profile/candidate-profile.html?id=${data.candidateId}`;
    document.getElementById('btn-evaluate-direct').href = `/app/interviewer/evaluation-form/evaluation-form.html?id=${data.id}&candidateId=${data.candidateId}`;

    if (data.agenda) {
        const agendaContainer = document.getElementById('iv-agenda-container');
        agendaContainer.innerHTML = data.agenda.map(item => `<li>${item}</li>`).join('');
    }

    renderNotesList(data.notes || []);

    const btnJoin = document.getElementById('btn-join-session');
    if (btnJoin) {
        btnJoin.onclick = () => openMeetingModal(data);
    }
}

function renderNotesList(notes) {
    const container = document.getElementById('iv-notes-container');
    if (!container) return;

    if (notes.length === 0) {
        container.innerHTML = '<p style="font-size:0.85rem; color:#94A3B8;">No private notes added yet.</p>';
        return;
    }

    container.innerHTML = notes.map(note => `
        <div class="iv-note-card">
            <div class="iv-note-header">
                <span class="iv-note-author">${note.author} ${note.isPrivate ? '(Private Note 🔒)' : ''}</span>
                <span class="iv-note-date">${note.date}</span>
            </div>
            <p class="iv-note-body">${note.text}</p>
        </div>
    `).join('');
}

function setupNotesHandler(interviewId) {
    const btnSaveNote = document.getElementById('btn-save-note');
    const txtNote = document.getElementById('new-note-text');
    const chkPrivate = document.getElementById('chk-private');

    if (btnSaveNote && txtNote) {
        btnSaveNote.addEventListener('click', async () => {
            const val = txtNote.value.trim();
            if (!val) return;

            const res = await interviewDetailsApi.addInterviewNote(interviewId, val, chkPrivate.checked);
            if (res && res.success && res.data) {
                if (!currentInterviewData.notes) currentInterviewData.notes = [];
                currentInterviewData.notes.unshift(res.data);
                renderNotesList(currentInterviewData.notes);
                txtNote.value = '';
            }
        });
    }

    const modal = document.getElementById('join-meeting-modal');
    const closeBtn = document.getElementById('close-meeting-modal');
    const cancelBtn = document.getElementById('btn-cancel-meeting');

    if (closeBtn) closeBtn.onclick = () => modal.style.display = 'none';
    if (cancelBtn) cancelBtn.onclick = () => modal.style.display = 'none';
}

function openMeetingModal(interview) {
    const modal = document.getElementById('join-meeting-modal');
    if (!modal) return;
    document.getElementById('modal-candidate-name').textContent = interview.candidateName;
    document.getElementById('modal-position-title').textContent = `${interview.jobTitle} — ${interview.round}`;
    document.getElementById('modal-time-slot').textContent = `${interview.scheduledDate} at ${interview.scheduledTime}`;
    document.getElementById('btn-open-meeting-link').href = interview.meetingUrl || '#';
    modal.style.display = 'flex';
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInterviewDetails);
} else {
    initInterviewDetails();
}
