import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { jobDetailsApi } from './job-details.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const jobId = urlParams.get('id') || 'JOB-101';
    
    await loadJobDetails(jobId);
});

async function loadJobDetails(id) {
    const job = await jobDetailsApi.getJobDetails(id);
    if (!job) return;

    document.getElementById('jd-title').textContent = job.title;
    document.getElementById('jd-id').textContent = job.id;
    document.getElementById('jd-dept').textContent = job.department;
    document.getElementById('jd-location').textContent = job.location;
    document.getElementById('jd-type').textContent = job.type;
    document.getElementById('jd-status').textContent = `● ${job.status}`;
    document.getElementById('count-apps').textContent = job.stats.totalApplications;

    document.getElementById('stat-apps').textContent = job.stats.totalApplications;
    document.getElementById('stat-screening').textContent = job.stats.screening;
    document.getElementById('stat-interviews').textContent = job.stats.interviewing;
    document.getElementById('stat-hired').textContent = job.stats.hired;

    document.getElementById('jd-desc').textContent = job.description;

    const reqsEl = document.getElementById('jd-reqs');
    if (reqsEl && job.requirements) {
        reqsEl.innerHTML = job.requirements.map(r => `<li>${r}</li>`).join('');
    }

    const teamEl = document.getElementById('jd-hiring-team');
    if (teamEl && job.hiringTeam) {
        teamEl.innerHTML = job.hiringTeam.map(t => `
            <div class="rc-team-chip">
                <div style="width:32px; height:32px; background:#2563EB; color:#FFF; border-radius:50%; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:0.8rem;">
                    ${t.name.split(' ').map(n=>n[0]).join('')}
                </div>
                <div>
                    <strong style="font-size:0.85rem; color:#0F172A;">${t.name}</strong>
                    <div style="font-size:0.75rem; color:#64748B;">${t.role}</div>
                </div>
            </div>
        `).join('');
    }

    document.getElementById('link-view-apps').href = `/app/recruiter/applications/applications.html?jobId=${job.id}`;
    document.getElementById('link-view-pipeline').href = `/app/recruiter/pipeline/pipeline.html?jobId=${job.id}`;
}
