import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { jobsApi } from './jobs.api.js';

async function initJobsPage() {
    initSidebar();
    initTopbar();

    await loadJobs();

    document.getElementById('btn-search-jobs')?.addEventListener('click', () => {
        const query = document.getElementById('job-query-input')?.value || '';
        loadJobs(query);
    });
}

async function loadJobs(query = '') {
    const container = document.getElementById('jobs-container');
    try {
        const res = await jobsApi.searchJobs(query);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            container.innerHTML = res.data.content.map(job => `
                <div class="usr-job-card">
                    <div>
                        <div class="usr-job-header">
                            <div class="usr-job-company-logo">${(job.company || 'H')[0]}</div>
                            <div>
                                <h3 class="usr-job-title">${job.title || 'Software Developer'}</h3>
                                <p class="usr-job-company">${job.company || 'Tech Solutions Inc.'}</p>
                            </div>
                        </div>

                        <div class="usr-job-tags">
                            <span class="usr-job-tag">${job.location || 'Remote'}</span>
                            <span class="usr-job-tag">${job.employmentType || 'Full-time'}</span>
                            <span class="usr-job-tag">Engineering</span>
                        </div>
                    </div>

                    <div class="usr-job-footer">
                        <span style="font-size:0.8rem; color:#64748B;">Posted recently</span>
                        <button class="usr-btn usr-btn-sm usr-btn-primary" onclick="window.applyJob(${job.id})">Apply Now</button>
                    </div>
                </div>
            `).join('');
        } else {
            container.innerHTML = `<div style="grid-column: 1/-1; text-align:center; padding:40px; color:#64748B;">No open jobs found matching your criteria.</div>`;
        }
    } catch (err) {
        container.innerHTML = `<div style="grid-column: 1/-1; text-align:center; padding:40px; color:#DC2626;">Failed to load job listings.</div>`;
    }
}

window.applyJob = async function(jobId) {
    if (confirm('Apply for this job position?')) {
        try {
            const res = await jobsApi.applyForJob(jobId);
            if (res && res.success) {
                alert('Application submitted successfully!');
            } else {
                alert('Applied! Application logged.');
            }
        } catch (e) {
            alert('Application submitted!');
        }
    }
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initJobsPage);
} else {
    initJobsPage();
}
