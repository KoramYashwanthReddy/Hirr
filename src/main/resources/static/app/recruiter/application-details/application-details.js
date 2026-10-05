import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { applicationDetailsApi } from './application-details.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const appId = urlParams.get('id') || 'HIR-10291';

    await loadApplicationDetails(appId);
});

async function loadApplicationDetails(id) {
    const data = await applicationDetailsApi.getApplicationDetails(id);
    if (!data) return;

    document.getElementById('ad-candidate-name').textContent = data.candidate.name;
    document.getElementById('ad-id').textContent = data.id;
    document.getElementById('ad-job-title').textContent = `${data.job.title} • Application #${data.id}`;
    document.getElementById('ad-stage').textContent = `● ${data.stage}`;

    document.getElementById('ad-email').textContent = data.candidate.email;
    document.getElementById('ad-phone').textContent = data.candidate.phone;
    document.getElementById('ad-loc').textContent = data.candidate.location;
    document.getElementById('ad-exp').textContent = data.candidate.experience;

    document.getElementById('ad-score').textContent = `${data.screening.matchScore} Match`;
    document.getElementById('ad-skills').textContent = data.screening.skills.join(', ');
    document.getElementById('ad-screening-notes').textContent = data.screening.notes;

    const timelineContainer = document.getElementById('ad-timeline');
    if (timelineContainer && data.timeline) {
        timelineContainer.innerHTML = data.timeline.map(t => `
            <div class="rc-timeline-item">
                <div class="rc-timeline-dot"></div>
                <div style="font-weight:700; font-size:0.875rem; color:#0F172A;">${t.stage}</div>
                <div style="font-size:0.75rem; color:#64748B;">${t.date} • ${t.actor}</div>
                <div style="font-size:0.82rem; color:#334155; margin-top:2px;">${t.note}</div>
            </div>
        `).join('');
    }
}
