import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { jobDetailsApi } from './job-details.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    const jobId = urlParams.get('id');
    
    if (!jobId) {
        showError('No job requisition ID specified in URL.');
        return;
    }

    await loadJobDetails(jobId);
});

async function loadJobDetails(id) {
    try {
        const job = await jobDetailsApi.getJobDetails(id);
        if (!job) {
            showError(`Job requisition #${id} could not be found or you do not have permission to view it.`);
            return;
        }

        const setTitle = (elId, val) => {
            const el = document.getElementById(elId);
            if (el) el.textContent = val != null ? val : '—';
        };

        setTitle('jd-title', job.title);
        setTitle('jd-id', job.reqCode || job.id);
        setTitle('jd-dept', job.department);
        setTitle('jd-location', `${job.location} (${job.workMode || 'On-site'})`);
        setTitle('jd-type', job.type);
        setTitle('jd-status', `● ${job.status}`);
        setTitle('count-apps', job.stats?.totalApplications || 0);

        setTitle('stat-apps', job.stats?.totalApplications || 0);
        setTitle('stat-screening', job.stats?.screening || 0);
        setTitle('stat-interviews', job.stats?.interviewing || 0);
        setTitle('stat-hired', job.stats?.hired || 0);

        setTitle('jd-desc', job.description);

        const reqsEl = document.getElementById('jd-reqs');
        if (reqsEl) {
            if (job.requirements && job.requirements.length > 0) {
                reqsEl.innerHTML = job.requirements.map(r => `<li>${escapeHtml(r)}</li>`).join('');
            } else {
                reqsEl.innerHTML = `<li>No specific requirements listed.</li>`;
            }
        }

        const teamEl = document.getElementById('jd-hiring-team');
        if (teamEl && job.hiringTeam) {
            teamEl.innerHTML = job.hiringTeam.map(t => {
                const initials = t.name ? t.name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'U';
                return `
                    <div class="rc-team-chip" style="display:flex; align-items:center; gap:8px; margin-bottom:8px;">
                        <div style="width:32px; height:32px; background:#2563EB; color:#FFF; border-radius:50%; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:0.8rem;">
                            ${initials}
                        </div>
                        <div>
                            <strong style="font-size:0.85rem; color:#0F172A;">${escapeHtml(t.name)}</strong>
                            <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(t.role)}</div>
                        </div>
                    </div>
                `;
            }).join('');
        }

        const linkApps = document.getElementById('link-view-apps');
        if (linkApps) linkApps.href = `/app/recruiter/applications/applications.html?jobId=${job.rawId || job.id}`;

        const linkPipeline = document.getElementById('link-view-pipeline');
        if (linkPipeline) linkPipeline.href = `/app/recruiter/pipeline/pipeline.html?jobId=${job.rawId || job.id}`;
    } catch (err) {
        showError(`Failed to load requisition: ${err.message || 'Access denied or requisition not found.'}`);
    }
}

function showError(msg) {
    const main = document.querySelector('.rc-content');
    if (main) {
        main.innerHTML = `
            <div style="text-align:center; padding:64px 20px;">
                <div style="font-size:1.2rem; font-weight:700; color:#DC2626; margin-bottom:8px;">Unable to Load Job Requisition</div>
                <p style="font-size:0.9rem; color:#64748B; margin-bottom:20px;">${escapeHtml(msg)}</p>
                <a href="/app/recruiter/jobs/jobs.html" class="rc-btn-sm rc-btn-primary" style="display:inline-block; padding:8px 16px; text-decoration:none;">Back to Jobs List</a>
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
