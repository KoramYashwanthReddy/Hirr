import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { candidateProfileApi } from './candidate-profile.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const candId = urlParams.get('id') || 'c1';

    await loadCandidateProfile(candId);
});

async function loadCandidateProfile(id) {
    const data = await candidateProfileApi.getCandidateProfile(id);
    if (!data) return;

    document.getElementById('cp-name').textContent = data.name;
    document.getElementById('cp-sub').textContent = `${data.title} • ${data.exp} • ${data.location}`;
    document.getElementById('cp-avatar').textContent = data.name.split(' ').map(n=>n[0]).join('');

    document.getElementById('cp-email').textContent = data.email;
    document.getElementById('cp-phone').textContent = data.phone;
    document.getElementById('cp-loc').textContent = data.location;
    document.getElementById('cp-summary').textContent = data.summary;

    const skillsContainer = document.getElementById('cp-skills');
    if (skillsContainer && data.skills) {
        skillsContainer.innerHTML = data.skills.map(s => `<span class="rc-skill-tag">${s}</span>`).join('');
    }

    const notesContainer = document.getElementById('cp-notes-list');
    if (notesContainer && data.notes) {
        notesContainer.innerHTML = data.notes.map(n => `
            <div style="background:#F8FAFC; padding:10px; border-radius:8px; margin-bottom:8px; font-size:0.85rem;">
                <div style="font-weight:700; color:#0F172A;">${n.author}</div>
                <div style="font-size:0.75rem; color:#64748B;">${n.date}</div>
                <div style="margin-top:4px; color:#334155;">${n.text}</div>
            </div>
        `).join('');
    }
}
