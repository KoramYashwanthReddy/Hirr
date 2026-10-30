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
    try {
        const data = await candidateProfileApi.getCandidateProfile(id);
        if (!data) return;

        document.getElementById('cp-name').textContent = data.name || 'Candidate';
        document.getElementById('cp-sub').textContent = `${data.title || 'Professional'} • ${data.exp || 'Experienced'} • ${data.location || 'Flexible'}`;
        document.getElementById('cp-avatar').textContent = (data.name || 'C').split(' ').map(n=>n[0]).join('').substring(0, 2);

        document.getElementById('cp-email').textContent = data.email || '—';
        document.getElementById('cp-phone').textContent = data.phone || '—';
        document.getElementById('cp-loc').textContent = data.location || '—';
        document.getElementById('cp-summary').textContent = data.summary || 'No summary provided.';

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

        await loadSimilarCandidates(id);
    } catch (err) {
        console.warn('Candidate profile load:', err);
        const nameEl = document.getElementById('cp-name');
        if (nameEl) nameEl.textContent = 'Restricted or Inactive Profile';
        const subEl = document.getElementById('cp-sub');
        if (subEl) subEl.textContent = 'This candidate profile is private or not discoverable under current privacy settings.';
        const summaryEl = document.getElementById('cp-summary');
        if (summaryEl) summaryEl.textContent = 'The candidate has chosen to keep their profile details private, or has opted out of recruiter discovery feeds.';
    }
}

async function loadSimilarCandidates(id) {
    const listEl = document.getElementById('cp-similar-list');
    if (!listEl) return;

    try {
        const res = await candidateProfileApi.getSimilarCandidates(id);
        const candidates = (res && res.content) ? res.content : [];

        if (candidates.length === 0) {
            listEl.innerHTML = `
                <div style="color:#64748B; font-size:0.85rem; padding:12px; text-align:center; background:#F8FAFC; border-radius:8px;">
                    No similar eligible professionals found for this candidate yet.
                </div>
            `;
            return;
        }

        listEl.innerHTML = candidates.map(c => {
            const initials = c.fullName ? c.fullName.split(' ').map(n=>n[0]).join('').substring(0, 2) : 'C';
            const badgeClass = c.similarityScore >= 80 ? 'rc-sim-badge-high' : (c.similarityScore >= 65 ? 'rc-sim-badge-mod' : 'rc-sim-badge-low');
            const skillsHtml = (c.sharedSkills && c.sharedSkills.length > 0)
                ? c.sharedSkills.slice(0, 4).map(s => `<span class="rc-sim-skill-chip">${escapeHtml(s)}</span>`).join('')
                : '<span style="font-size:0.72rem; color:#94A3B8;">Adjacent domain profile</span>';

            return `
                <div class="rc-sim-item">
                    <div class="rc-sim-meta">
                        <div class="rc-sim-avatar">${escapeHtml(initials)}</div>
                        <div>
                            <div style="display:flex; align-items:center; gap:8px;">
                                <h4 class="rc-sim-name">${escapeHtml(c.fullName)}</h4>
                                <span class="rc-sim-badge ${badgeClass}">${Math.round(c.similarityScore)}% Similarity</span>
                            </div>
                            <div class="rc-sim-sub">${escapeHtml(c.headline || 'Software Professional')} • ${c.yearsOfExperience || 0} yrs exp • ${escapeHtml(c.location || 'Flexible')}</div>
                            <div class="rc-sim-shared-skills">${skillsHtml}</div>
                        </div>
                    </div>
                    <div>
                        <a href="/app/recruiter/candidate-profile/candidate-profile.html?id=${c.candidateId}" class="rc-btn-sm rc-btn-secondary" style="text-decoration:none;">View Profile</a>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        console.error('Failed loading similar professionals:', err);
        listEl.innerHTML = `
            <div style="color:#EF4444; font-size:0.85rem; padding:12px; text-align:center; background:#FEF2F2; border-radius:8px;">
                Unable to load similar candidates at this moment.
            </div>
        `;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

